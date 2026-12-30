package com.example.data

import android.content.res.AssetManager
import com.example.data.json.ArchetypeDto
import com.example.data.json.SpecialSkillDto
import com.example.domain.model.Archetype
import com.example.domain.model.SpecialSkill
import com.example.domain.repository.ArchetypeRepository
import com.example.domain.repository.SpecialSkillRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetArchetypeRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = ARCHETYPES_ASSET_FILE,
) : ArchetypeRepository {

  private val adapter =
    moshi.adapter<List<ArchetypeDto>>(
      Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
    )

  override suspend fun getArchetypes(): List<Archetype> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val ARCHETYPES_ASSET_FILE: String = "archetypes.json"
  }
}

class AssetSpecialSkillRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = SPECIAL_SKILLS_ASSET_FILE,
) : SpecialSkillRepository {

  private val adapter =
    moshi.adapter<List<SpecialSkillDto>>(
      Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
    )

  override suspend fun getSpecialSkills(): List<SpecialSkill> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val SPECIAL_SKILLS_ASSET_FILE: String = "special_skills.json"
  }
}
