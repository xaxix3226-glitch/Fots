package com.example.data

import android.content.res.AssetManager
import com.example.data.json.JobDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchMoment
import com.example.domain.model.TournamentCatalog
import com.example.domain.repository.JobRepository
import com.example.domain.repository.MomentRepository
import com.example.domain.repository.TournamentCatalogRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AssetMomentRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = MOMENTS_ASSET_FILE,
) : MomentRepository {

  private val adapter =
    moshi.adapter<List<MatchMomentDto>>(
      Types.newParameterizedType(List::class.java, MatchMomentDto::class.java)
    )

  override suspend fun getMoments(): List<MatchMoment> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val MOMENTS_ASSET_FILE: String = "moments.json"
  }
}

class AssetJobRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = JOBS_ASSET_FILE,
) : JobRepository {

  private val adapter =
    moshi.adapter<List<JobDefinitionDto>>(
      Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java)
    )

  override suspend fun getJobs(): List<JobDefinition> = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.map { it.toDomain() }
  }

  companion object {
    const val JOBS_ASSET_FILE: String = "jobs.json"
  }
}

class AssetTournamentCatalogRepository(
  private val assetManager: AssetManager,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val assetFileName: String = TOURNAMENTS_ASSET_FILE,
) : TournamentCatalogRepository {

  private val adapter = moshi.adapter(TournamentCatalogDto::class.java)

  override suspend fun getTournamentCatalog(): TournamentCatalog = withContext(ioDispatcher) {
    val json = assetManager.open(assetFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val parsed = adapter.fromJson(json)
      ?: throw IllegalStateException("Failed to parse $assetFileName")
    parsed.toDomain()
  }

  companion object {
    const val TOURNAMENTS_ASSET_FILE: String = "tournaments.json"
  }
}
