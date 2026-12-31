package com.example

import com.example.data.JsonFileSaveRepository
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JsonFileSaveRepositoryTest {

  @get:Rule
  val tempDir = TemporaryFolder()

  private fun sampleSave(money: Long): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-01-01T08:00:00Z",
      player =
        Player(
          firstName = "Sipho",
          lastName = "Dlamini",
          nationalityId = "south_africa",
          hometown = "Johannesburg",
          position = Position.CM,
          archetypeId = "cm_playmaker",
          specialSkills = listOf("visionary"),
          age = 12,
          gameDate = "2027-01-01",
          attributes =
            PlayerAttributes(
              ballControl =
                BallControlAttributes(
                  firstTouch = AttributeValue(8, 0.2),
                  dribbling = AttributeValue(7, 0.5),
                  weakFoot = AttributeValue(6, 0.0),
                  flair = AttributeValue(9, 0.1),
                ),
              passingAndSetPieces =
                PassingAndSetPiecesAttributes(
                  passing = AttributeValue(7, 0.1),
                  vision = AttributeValue(6, 0.2),
                  crossing = AttributeValue(5, 0.3),
                  corners = AttributeValue(4, 0.4),
                  freeKicks = AttributeValue(5, 0.5),
                  penalties = AttributeValue(6, 0.6),
                ),
              attacking =
                AttackingAttributes(
                  shooting = AttributeValue(7, 0.2),
                  heading = AttributeValue(6, 0.1),
                ),
              defending =
                DefendingAttributes(
                  tackling = AttributeValue(5, 0.0),
                  marking = AttributeValue(5, 0.1),
                  positioning = AttributeValue(6, 0.3),
                  anticipation = AttributeValue(7, 0.4),
                ),
              speed =
                SpeedAttributes(
                  pace = AttributeValue(9, 0.2),
                  acceleration = AttributeValue(9, 0.4),
                  agility = AttributeValue(8, 0.6),
                  balance = AttributeValue(7, 0.1),
                ),
              powerAndFitness =
                PowerAndFitnessAttributes(
                  strength = AttributeValue(5, 0.2),
                  stamina = AttributeValue(8, 0.7),
                  jumping = AttributeValue(6, 0.3),
                  naturalFitness = AttributeValue(10, 0.0),
                ),
              mentality =
                MentalityAttributes(
                  composure = AttributeValue(6, 0.1),
                  concentration = AttributeValue(6, 0.2),
                  decisions = AttributeValue(7, 0.3),
                  aggression = AttributeValue(5, 0.4),
                  workRate = AttributeValue(9, 0.5),
                  teamwork = AttributeValue(8, 0.6),
                  determination = AttributeValue(11, 0.7),
                  leadership = AttributeValue(5, 0.8),
                ),
              goalkeeping = null,
            ),
          hiddenGrowthRate = 1.0,
          energy = 100,
          happiness = 70,
          school = 70,
          reputation = 0,
          hiddenScoutVisibility = 0,
          money = money,
          familyWealth = FamilyWealth.COMFORTABLE,
          academyTier = null,
          injuries = emptyList(),
        ),
    )

  @Test
  fun `many quick writes run in call order and end with the last one loaded`() = runBlocking {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir, ioDispatcher = Dispatchers.IO)

    val writes =
      (0 until 40).map { idx ->
        async(start = CoroutineStart.UNDISPATCHED) {
          repo.writeSave(sampleSave(money = idx.toLong()))
        }
      }
    val results = writes.awaitAll()
    assertTrue(results.all { it is SaveWriteResult.Success })

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    assertEquals(39L, (loaded as SaveLoadResult.Valid).save.player.money)
    assertFalse(File(dir, JsonFileSaveRepository.SAVE_TEMP_FILE_NAME).exists())
  }

  @Test
  fun `unknown state with damaged save requires confirmation and creates backup`() = runBlocking {
    val dir = tempDir.newFolder()
    val saveFile = File(dir, JsonFileSaveRepository.SAVE_FILE_NAME)
    saveFile.writeText("{ broken json")
    val repo =
      JsonFileSaveRepository(
        filesDir = dir,
        ioDispatcher = Dispatchers.IO,
        clockMillis = { 123456L },
      )

    val unconfirmed = repo.writeSave(sampleSave(money = 200L), confirmOverwriteDamaged = false)
    assertEquals(SaveWriteResult.ConfirmationRequiredForDamagedSave, unconfirmed)
    assertEquals("{ broken json", saveFile.readText())

    val confirmed = repo.writeSave(sampleSave(money = 350L), confirmOverwriteDamaged = true)
    assertTrue("Expected Success, got $confirmed", confirmed is SaveWriteResult.Success)
    val backupName = (confirmed as SaveWriteResult.Success).backupFileName
    assertNotNull(backupName)
    assertEquals("{ broken json", File(dir, backupName!!).readText())

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    assertEquals(350L, loaded.save.player.money)
  }

  @Test
  fun `successful load caches valid state so next write skips re-checking old save`() = runBlocking {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir, ioDispatcher = Dispatchers.IO)
    assertTrue(repo.writeSave(sampleSave(money = 100L)) is SaveWriteResult.Success)

    // Fresh repository learns validity from loadSave().
    val readerRepo = JsonFileSaveRepository(filesDir = dir, ioDispatcher = Dispatchers.IO)
    assertTrue(readerRepo.loadSave() is SaveLoadResult.Valid)

    // Corrupt the file externally; because readerRepo cached valid state, writeSave skips re-check.
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText("{ corrupted externally")
    val result = readerRepo.writeSave(sampleSave(money = 500L), confirmOverwriteDamaged = false)
    assertTrue("Expected Success without re-checking, got $result", result is SaveWriteResult.Success)
    assertNull((result as SaveWriteResult.Success).backupFileName)

    val loaded = readerRepo.loadSave() as SaveLoadResult.Valid
    assertEquals(500L, loaded.save.player.money)
  }

  @Test
  fun `successful write caches valid state so next write skips re-checking old save`() = runBlocking {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir, ioDispatcher = Dispatchers.IO)
    assertTrue(repo.writeSave(sampleSave(money = 100L)) is SaveWriteResult.Success)

    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText("{ corrupted externally")
    val result = repo.writeSave(sampleSave(money = 250L), confirmOverwriteDamaged = false)
    assertTrue("Expected Success without re-checking, got $result", result is SaveWriteResult.Success)
    assertNull((result as SaveWriteResult.Success).backupFileName)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    assertEquals(250L, loaded.save.player.money)
  }

  @Test
  fun `failed write resets cached state so next write re-checks and backs up damaged save`() = runBlocking {
    val dir = tempDir.newFolder()
    val repo =
      JsonFileSaveRepository(
        filesDir = dir,
        ioDispatcher = Dispatchers.IO,
        clockMillis = { 999000L },
      )
    assertTrue(repo.writeSave(sampleSave(money = 100L)) is SaveWriteResult.Success)

    // Force writeAtomically to fail by turning save.json.tmp into a directory.
    val tmpBlocker = File(dir, JsonFileSaveRepository.SAVE_TEMP_FILE_NAME)
    assertTrue(tmpBlocker.mkdir())
    val failedWrite = repo.writeSave(sampleSave(money = 200L))
    assertTrue("Expected Failure when temp file is blocked, got $failedWrite", failedWrite is SaveWriteResult.Failure)

    // Remove the blocker and leave damaged JSON in save.json.
    assertTrue(tmpBlocker.delete())
    val saveFile = File(dir, JsonFileSaveRepository.SAVE_FILE_NAME)
    saveFile.writeText("{ broken after failure")

    val unconfirmed = repo.writeSave(sampleSave(money = 300L), confirmOverwriteDamaged = false)
    assertEquals(SaveWriteResult.ConfirmationRequiredForDamagedSave, unconfirmed)
    assertEquals("{ broken after failure", saveFile.readText())

    val confirmed = repo.writeSave(sampleSave(money = 400L), confirmOverwriteDamaged = true)
    assertTrue(confirmed is SaveWriteResult.Success)
    val backupName = (confirmed as SaveWriteResult.Success).backupFileName
    assertNotNull(backupName)
    assertEquals("{ broken after failure", File(dir, backupName!!).readText())

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    assertEquals(400L, loaded.save.player.money)
  }
}
