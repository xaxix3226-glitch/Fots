package com.example.data

import android.content.res.AssetManager
import com.example.data.json.NationDto
import com.example.domain.model.Nation
import com.example.domain.repository.NationRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetNationRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = NATIONS_ASSET_FILE,
) : NationRepository {

  private val adapter =
    moshi.adapter<List<NationDto>>(
      Types.newParameterizedType(List::class.java, NationDto::class.java)
    )

  override suspend fun getNations(): List<Nation> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val NATIONS_ASSET_FILE: String = "nations.json"
  }
}
