package com.example.data

import android.content.res.AssetManager
import com.example.data.json.ClubDefinitionDto
import com.example.domain.model.ClubDefinition
import com.example.domain.repository.ClubRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetClubRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = CLUBS_ASSET_FILE,
) : ClubRepository {

  private val adapter =
    moshi.adapter<List<ClubDefinitionDto>>(
      Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
    )

  override suspend fun getClubs(): List<ClubDefinition> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val CLUBS_ASSET_FILE: String = "clubs.json"
  }
}
