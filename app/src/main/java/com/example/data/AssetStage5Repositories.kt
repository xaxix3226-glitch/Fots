package com.example.data

import android.content.res.AssetManager
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.repository.InjuryDefinitionRepository
import com.example.domain.repository.MonthCommentRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetInjuryDefinitionRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = INJURIES_ASSET_FILE,
) : InjuryDefinitionRepository {

  private val adapter =
    moshi.adapter<List<InjuryDefinitionDto>>(
      Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
    )

  override suspend fun getInjuryDefinitions(): List<InjuryDefinition> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val INJURIES_ASSET_FILE: String = "injuries.json"
  }
}

class AssetMonthCommentRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = COMMENTS_ASSET_FILE,
) : MonthCommentRepository {

  private val adapter =
    moshi.adapter<List<MonthCommentTemplateDto>>(
      Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java)
    )

  override suspend fun getCommentTemplates(): List<MonthCommentTemplate> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val COMMENTS_ASSET_FILE: String = "comments.json"
  }
}
