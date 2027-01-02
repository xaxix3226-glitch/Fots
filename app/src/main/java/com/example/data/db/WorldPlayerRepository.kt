package com.example.data.db

import androidx.room.withTransaction
import com.example.data.json.PlayerAttributesDto
import com.example.domain.logic.WorldCoachRecord
import com.example.domain.logic.WorldPlayerGenerator
import com.example.domain.logic.WorldPlayerRecord
import com.example.domain.model.Archetype
import com.example.domain.model.ClubCoach
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayer
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubSquadState
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.SquadLevel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class WorldSeedResult(
  val playerCount: Int,
  val coachCount: Int,
  val freeAgentCount: Int,
  val elapsedMs: Long,
  val migratedExistingClub: Boolean,
)

data class OffSeasonRunResult(
  val batchesExecuted: Int,
  val retiredCount: Int,
  val addedCount: Int,
  val lastBatchKey: String,
  val elapsedMs: Long,
)

/**
 * Repository wrapping [WorldDatabase] / [WorldPlayerDao].
 * All bulk writes execute inside a single Room transaction off the main thread.
 */
class WorldPlayerRepository(
  private val database: WorldDatabase,
  private val moshi: Moshi = Moshi.Builder().build(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  private val dao: WorldPlayerDao = database.worldPlayerDao()
  private val attrsAdapter = moshi.adapter(PlayerAttributesDto::class.java)
  private val baselineAdapter =
    moshi.adapter<Map<String, Double>>(
      Types.newParameterizedType(Map::class.java, String::class.java, Double::class.javaObjectType),
    )
  private val historyAdapter =
    moshi.adapter<List<MarketValueEntry>>(
      Types.newParameterizedType(List::class.java, MarketValueEntry::class.java),
    )

  fun observeClubPlayers(clubId: String): Flow<List<ClubPlayer>> =
    dao.observeClubPlayers(clubId).map { list -> list.map { it.toDomainPlayer() } }

  fun observeFreeAgents(): Flow<List<ClubPlayer>> =
    dao.observeFreeAgents().map { list -> list.map { it.toDomainPlayer() } }

  suspend fun isWorldSeeded(): Boolean =
    withContext(ioDispatcher) {
      dao.countActivePlayers() > 0 && dao.getMeta(META_WORLD_SEEDED)?.value == "true"
    }

  suspend fun countActivePlayers(): Int = withContext(ioDispatcher) { dao.countActivePlayers() }

  suspend fun countFreeAgents(): Int = withContext(ioDispatcher) { dao.countFreeAgents() }

  suspend fun getLastSeedDurationMs(): Long =
    withContext(ioDispatcher) {
      dao.getMeta(META_LAST_SEED_MS)?.value?.toLongOrNull() ?: 0L
    }

  suspend fun getLastOffSeasonBatchKey(): String =
    withContext(ioDispatcher) {
      dao.getMeta(META_LAST_OFFSEASON_BATCH)?.value.orEmpty()
    }

  suspend fun getClubPlayers(clubId: String): List<WorldPlayerRecord> =
    withContext(ioDispatcher) {
      dao.getClubPlayers(clubId).map { it.toRecord() }
    }

  suspend fun loadClubSquadState(clubId: String, lastValuedPeriod: String = ""): ClubSquadState? =
    withContext(ioDispatcher) {
      val players = dao.getClubPlayers(clubId).map { it.toDomainPlayer() }
      val coaches = dao.getClubCoaches(clubId).map { it.toDomainCoach() }
      if (players.isEmpty() && coaches.isEmpty()) return@withContext null
      ClubSquadState(
        clubId = clubId,
        lastValuedPeriod = lastValuedPeriod,
        coaches = coaches,
        players = players,
      )
    }

  /**
   * Generates the full world (PL 25-man, Championship 25-man, user's youth league,
   * user's full club, ~300 free agents) and saves everything in ONE Room transaction.
   */
  suspend fun generateAndSeedWorld(
    save: SaveGame,
    allClubs: List<ClubDefinition>,
    userClub: ClubDefinition?,
    archetypes: List<Archetype>,
    preserveExistingUserClubSquad: Boolean,
    onProgress: (progress: Float, stageLabel: String) -> Unit = { _, _ -> },
  ): WorldSeedResult =
    withContext(ioDispatcher) {
      val startNanos = System.nanoTime()
      val generated =
        WorldPlayerGenerator.generateNewGameWorld(
          save = save,
          allClubs = allClubs,
          userClub = userClub,
          archetypes = archetypes,
          preserveExistingUserClubSquad = preserveExistingUserClubSquad,
          onProgress = { p, label -> onProgress((p * 0.72f).coerceIn(0f, 0.72f), label) },
        )

      onProgress(0.75f, "Saving ${generated.players.size} players to database…")
      val playerEntities = generated.players.map { it.toEntity() }
      val coachEntities = generated.coaches.map { it.toEntity() }

      val preSaveMs = (System.nanoTime() - startNanos) / 1_000_000L
      val meta =
        listOf(
          WorldMetaEntity(META_WORLD_SEEDED, "true"),
          WorldMetaEntity(META_SEED_CLUB_ID, userClub?.id.orEmpty()),
          WorldMetaEntity(META_LAST_SEED_MS, preSaveMs.toString()),
        )

      database.withTransaction {
        dao.replaceAllWorld(
          players = playerEntities,
          coaches = coachEntities,
          meta = meta,
        )
      }

      val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
      dao.upsertMeta(WorldMetaEntity(META_LAST_SEED_MS, elapsedMs.toString()))
      onProgress(1f, "World ready")

      WorldSeedResult(
        playerCount = playerEntities.size,
        coachCount = coachEntities.size,
        freeAgentCount = generated.freeAgentCount,
        elapsedMs = elapsedMs,
        migratedExistingClub = preserveExistingUserClubSquad && save.clubSquad != null,
      )
    }

  /** Persists updates to the user's club squad (match stats, market values, club change) inside a transaction. */
  suspend fun syncClubSquad(
    squad: ClubSquadState,
    seasonYear: Int,
  ) = withContext(ioDispatcher) {
    val playerEntities =
      squad.players.map { p ->
        WorldPlayerRecord(
          clubId = squad.clubId,
          player = p,
          isFreeAgent = false,
          isRetired = false,
          joinedSeasonYear = seasonYear,
        ).toEntity()
      }
    val coachEntities =
      squad.coaches.map { c ->
        WorldCoachRecord(clubId = squad.clubId, coach = c).toEntity()
      }
    database.withTransaction {
      dao.replaceClubSquad(squad.clubId, playerEntities, coachEntities)
    }
  }

  /** Ages every active player and coach in the Room DB by +1 (called in January). */
  suspend fun incrementAllAges() =
    withContext(ioDispatcher) {
      database.withTransaction {
        dao.incrementAllAges()
        dao.incrementAllCoachAges()
      }
    }

  /**
   * Executes one or more due June-July weekly retirement & youngster intake batches.
   * Ensures all 8 batches for the year are completed before August begins.
   */
  suspend fun runOffSeasonBatches(
    year: Int,
    upToBatchInclusive: Int,
    gameDate: String,
    allClubsById: Map<String, ClubDefinition>,
    archetypes: List<Archetype>,
  ): OffSeasonRunResult =
    withContext(ioDispatcher) {
      val startNanos = System.nanoTime()
      val target = upToBatchInclusive.coerceIn(1, WorldPlayerGenerator.OFF_SEASON_TOTAL_BATCHES)
      val lastKey = dao.getMeta(META_LAST_OFFSEASON_BATCH)?.value.orEmpty()
      val lastYear = lastKey.substringBefore("_batch_").toIntOrNull()
      val lastBatch =
        if (lastYear == year) lastKey.substringAfter("_batch_", "0").toIntOrNull() ?: 0 else 0

      if (lastBatch >= target) {
        return@withContext OffSeasonRunResult(0, 0, 0, lastKey, 0L)
      }

      var batchesRun = 0
      var totalRetired = 0
      var totalAdded = 0
      var currentKey = lastKey

      val workingPlayers = dao.getActivePlayers().map { it.toRecord() }.toMutableList()
      for (batchIdx in (lastBatch + 1)..target) {
        val result =
          WorldPlayerGenerator.runOffSeasonBatch(
            year = year,
            batchIndex = batchIdx,
            gameDate = gameDate,
            activePlayers = workingPlayers,
            allClubsById = allClubsById,
            archetypes = archetypes,
          )
        dao.applyOffSeasonBatch(
          retiredIds = result.retiredIds,
          addedPlayers = result.addedPlayers.map { it.toEntity() },
          batchKey = result.batchKey,
        )
        val retiredSet = result.retiredIds.toSet()
        if (retiredSet.isNotEmpty()) {
          workingPlayers.removeAll { it.player.id in retiredSet }
        }
        workingPlayers.addAll(result.addedPlayers)
        batchesRun++
        totalRetired += result.retiredIds.size
        totalAdded += result.addedPlayers.size
        currentKey = result.batchKey
      }

      val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
      OffSeasonRunResult(
        batchesExecuted = batchesRun,
        retiredCount = totalRetired,
        addedCount = totalAdded,
        lastBatchKey = currentKey,
        elapsedMs = elapsedMs,
      )
    }

  private fun WorldPlayerRecord.toEntity(): WorldPlayerEntity =
    WorldPlayerEntity(
      id = player.id,
      clubId = clubId,
      clubLevel = player.level.name,
      firstName = player.firstName,
      lastName = player.lastName,
      nationalityId = player.nationalityId,
      position = player.position.name,
      age = player.age,
      archetypeId = player.archetypeId,
      shirtNumber = player.shirtNumber,
      attributesJson = attrsAdapter.toJson(PlayerAttributesDto.fromDomain(player.attributes)),
      seasonBaselineJson = baselineAdapter.toJson(player.seasonBaseline),
      marketValue = player.marketValue,
      marketValueHistoryJson = historyAdapter.toJson(player.marketValueHistory),
      appearances = player.seasonStats.appearances,
      goals = player.seasonStats.goals,
      assists = player.seasonStats.assists,
      tackles = player.seasonStats.tackles,
      saves = player.seasonStats.saves,
      cleanSheets = player.seasonStats.cleanSheets,
      ratingSum = player.seasonStats.ratingSum,
      potential = player.potential,
      isWonderkid = player.isWonderkid,
      isFreeAgent = isFreeAgent,
      isRetired = isRetired,
      joinedSeasonYear = joinedSeasonYear,
      heightCm = if (player.heightCm > 0) player.heightCm else com.example.domain.logic.MatchStrengthEngine.defaultHeightCm(player.position, player.id),
    )

  private fun WorldPlayerEntity.toDomainPlayer(): ClubPlayer {
    val attrs = attrsAdapter.fromJson(attributesJson)!!.toDomain()
    val baseline = baselineAdapter.fromJson(seasonBaselineJson).orEmpty()
    val history = historyAdapter.fromJson(marketValueHistoryJson).orEmpty()
    return ClubPlayer(
      id = id,
      firstName = firstName,
      lastName = lastName,
      nationalityId = nationalityId,
      position = Position.valueOf(position),
      age = age,
      level = SquadLevel.valueOf(clubLevel),
      archetypeId = archetypeId,
      shirtNumber = shirtNumber,
      attributes = attrs,
      seasonBaseline = baseline,
      seasonStats =
        ClubPlayerStats(
          appearances = appearances,
          goals = goals,
          assists = assists,
          tackles = tackles,
          saves = saves,
          cleanSheets = cleanSheets,
          ratingSum = ratingSum,
        ),
      marketValue = marketValue,
      marketValueHistory = history,
      potential = potential,
      isWonderkid = isWonderkid,
      heightCm =
        if (heightCm > 0) heightCm
        else com.example.domain.logic.MatchStrengthEngine.defaultHeightCm(Position.valueOf(position), id),
    )
  }

  private fun WorldPlayerEntity.toRecord(): WorldPlayerRecord =
    WorldPlayerRecord(
      clubId = clubId,
      player = toDomainPlayer(),
      isFreeAgent = isFreeAgent,
      isRetired = isRetired,
      joinedSeasonYear = joinedSeasonYear,
    )

  private fun WorldCoachRecord.toEntity(): WorldCoachEntity =
    WorldCoachEntity(
      id = coach.id,
      clubId = clubId,
      firstName = coach.firstName,
      lastName = coach.lastName,
      age = coach.age,
      nationalityId = coach.nationalityId,
      level = coach.level.name,
      style = coach.style,
      won = coach.won,
      drawn = coach.drawn,
      lost = coach.lost,
    )

  private fun WorldCoachEntity.toDomainCoach(): ClubCoach =
    ClubCoach(
      id = id,
      firstName = firstName,
      lastName = lastName,
      age = age,
      nationalityId = nationalityId,
      level = SquadLevel.valueOf(level),
      style = style,
      won = won,
      drawn = drawn,
      lost = lost,
    )

  companion object {
    const val META_WORLD_SEEDED: String = "world_seeded"
    const val META_SEED_CLUB_ID: String = "seed_club_id"
    const val META_LAST_SEED_MS: String = "last_seed_ms"
    const val META_LAST_OFFSEASON_BATCH: String = "last_offseason_batch"
  }
}
