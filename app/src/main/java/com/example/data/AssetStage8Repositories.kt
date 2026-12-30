package com.example.data

import android.content.res.AssetManager
import com.example.data.json.ScenarioDefinitionDto
import com.example.domain.model.ScenarioDefinition
import com.example.domain.repository.ScenarioRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetScenarioRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = SCENARIOS_ASSET_FILE,
) : ScenarioRepository {

  private val adapter =
    moshi.adapter<List<ScenarioDefinitionDto>>(
      Types.newParameterizedType(List::class.java, ScenarioDefinitionDto::class.java)
    )

  override suspend fun getScenarios(): List<ScenarioDefinition> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val SCENARIOS_ASSET_FILE: String = "scenarios.json"
  }
}
