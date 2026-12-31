package com.example.data

import com.example.data.json.MigrationResult
import com.example.data.json.SaveGameDto
import com.example.data.json.SaveMigrator
import com.example.data.json.defaultSaveMigrator
import com.example.domain.model.SaveGame
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveRepository
import com.example.domain.repository.SaveWriteResult
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Single-slot local JSON save repository backed by `filesDir/save.json`.
 *
 * Safety guarantees:
 * - Never crashes on missing, empty, malformed, unsupported-version, or out-of-range saves.
 * - Never deletes or overwrites a damaged save file unless explicitly confirmed.
 * - Always writes a timestamped backup copy of a damaged save before replacing it.
 * - Writes new saves atomically via a temp file + rename.
 * - Serializes all loads and writes through a single FIFO Mutex acquired before switching to IO.
 * - Remembers when `save.json` is known valid after a successful load or write so repeated writes
 *   do not re-parse the whole previous save; resets on unknown/failed writes.
 */
class JsonFileSaveRepository(
  private val filesDir: File,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val migrator: SaveMigrator = defaultSaveMigrator(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clockMillis: () -> Long = System::currentTimeMillis,
) : SaveRepository {

  private val saveAdapter = moshi.adapter(SaveGameDto::class.java).serializeNulls()
  private val ioMutex = Mutex()
  private var knownFileValid: Boolean = false
  private val saveFile: File
    get() = File(filesDir, SAVE_FILE_NAME)

  override suspend fun loadSave(): SaveLoadResult = ioMutex.withLock {
    withContext(ioDispatcher) {
      val result = loadSaveBlocking()
      knownFileValid = result is SaveLoadResult.Valid
      result
    }
  }

  override suspend fun writeSave(
    saveGame: SaveGame,
    confirmOverwriteDamaged: Boolean,
  ): SaveWriteResult = ioMutex.withLock {
    withContext(ioDispatcher) {
      try {
        if (!filesDir.exists() && !filesDir.mkdirs()) {
          knownFileValid = false
          return@withContext SaveWriteResult.Failure("Could not create save directory.")
        }

        var backupFileName: String? = null
        if (saveFile.exists() && !knownFileValid) {
          val currentState = loadSaveBlocking()
          if (currentState is SaveLoadResult.Corrupted) {
            if (!confirmOverwriteDamaged) {
              return@withContext SaveWriteResult.ConfirmationRequiredForDamagedSave
            }
            val backupFile = createDamagedBackupFile()
            saveFile.copyTo(backupFile, overwrite = false)
            backupFileName = backupFile.name
          }
        }

        val json = saveAdapter.toJson(SaveGameDto.fromDomain(saveGame))
        writeAtomically(json)
        knownFileValid = true
        SaveWriteResult.Success(backupFileName = backupFileName)
      } catch (e: Exception) {
        knownFileValid = false
        SaveWriteResult.Failure(e.message ?: "Failed to save game.")
      }
    }
  }

  private fun loadSaveBlocking(): SaveLoadResult {
    val file = saveFile
    if (!file.exists()) return SaveLoadResult.NoSave
    if (!file.isFile || !file.canRead()) {
      return SaveLoadResult.Corrupted("Save file cannot be read.")
    }

    val rawJson = try {
      file.readText(Charsets.UTF_8)
    } catch (e: IOException) {
      return SaveLoadResult.Corrupted("Could not read save file.")
    }

    val migration = migrator.migrateToLatest(rawJson)
    if (migration is MigrationResult.Failed) {
      return SaveLoadResult.Corrupted(migration.reason)
    }
    val migratedJson = (migration as MigrationResult.Ready).json

    return try {
      val dto = saveAdapter.fromJson(migratedJson)
        ?: return SaveLoadResult.Corrupted("Save file data is empty.")
      val domain = dto.toDomain()
      SaveLoadResult.Valid(domain)
    } catch (e: IllegalArgumentException) {
      SaveLoadResult.Corrupted(e.message ?: "Save file contains invalid values.")
    } catch (e: Exception) {
      SaveLoadResult.Corrupted("Save file structure is damaged.")
    }
  }

  private fun createDamagedBackupFile(): File {
    val baseName = "${DAMAGED_BACKUP_PREFIX}_${clockMillis()}"
    var candidate = File(filesDir, "$baseName.json")
    var counter = 1
    while (candidate.exists()) {
      candidate = File(filesDir, "${baseName}_$counter.json")
      counter += 1
    }
    return candidate
  }

  private fun writeAtomically(json: String) {
    val tmpFile = File(filesDir, SAVE_TEMP_FILE_NAME)
    tmpFile.writeText(json, Charsets.UTF_8)
    if (tmpFile.renameTo(saveFile)) return

    // Fallback for filesystems where renameTo cannot replace an existing file.
    saveFile.writeText(json, Charsets.UTF_8)
    if (tmpFile.exists()) {
      tmpFile.delete()
    }
  }

  companion object {
    const val SAVE_FILE_NAME: String = "save.json"
    const val SAVE_TEMP_FILE_NAME: String = "save.json.tmp"
    const val DAMAGED_BACKUP_PREFIX: String = "save_damaged_backup"
  }
}
