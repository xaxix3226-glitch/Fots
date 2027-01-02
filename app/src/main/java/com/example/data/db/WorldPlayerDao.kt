package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WorldPlayerDao {
  @Query("SELECT * FROM world_players WHERE isRetired = 0")
  fun observeActivePlayers(): Flow<List<WorldPlayerEntity>>

  @Query("SELECT * FROM world_players WHERE clubId = :clubId AND isRetired = 0")
  fun observeClubPlayers(clubId: String): Flow<List<WorldPlayerEntity>>

  @Query("SELECT * FROM world_players WHERE isFreeAgent = 1 AND isRetired = 0")
  fun observeFreeAgents(): Flow<List<WorldPlayerEntity>>

  @Query("SELECT * FROM world_players WHERE isRetired = 0")
  suspend fun getActivePlayers(): List<WorldPlayerEntity>

  @Query("SELECT * FROM world_players WHERE clubId = :clubId AND isRetired = 0")
  suspend fun getClubPlayers(clubId: String): List<WorldPlayerEntity>

  @Query("SELECT * FROM world_players WHERE clubId = :clubId AND clubLevel = :level AND isRetired = 0")
  suspend fun getSquadPlayers(clubId: String, level: String): List<WorldPlayerEntity>

  @Query("SELECT * FROM world_players WHERE isFreeAgent = 1 AND isRetired = 0")
  suspend fun getFreeAgents(): List<WorldPlayerEntity>

  @Query("SELECT COUNT(*) FROM world_players WHERE isRetired = 0")
  suspend fun countActivePlayers(): Int

  @Query("SELECT COUNT(*) FROM world_players WHERE isFreeAgent = 1 AND isRetired = 0")
  suspend fun countFreeAgents(): Int

  @Query("SELECT COUNT(*) FROM world_coaches")
  suspend fun countCoaches(): Int

  @Query("SELECT * FROM world_coaches WHERE clubId = :clubId")
  suspend fun getClubCoaches(clubId: String): List<WorldCoachEntity>

  @Query("SELECT * FROM world_meta WHERE `key` = :key")
  suspend fun getMeta(key: String): WorldMetaEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMeta(meta: WorldMetaEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlayers(players: List<WorldPlayerEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCoaches(coaches: List<WorldCoachEntity>)

  @Query("UPDATE world_players SET isRetired = 1 WHERE id IN (:ids)")
  suspend fun markRetired(ids: List<String>)

  @Query("UPDATE world_players SET age = age + 1 WHERE isRetired = 0")
  suspend fun incrementAllAges()

  @Query("UPDATE world_coaches SET age = age + 1")
  suspend fun incrementAllCoachAges()

  @Query("DELETE FROM world_players WHERE clubId = :clubId")
  suspend fun deleteClubPlayers(clubId: String)

  @Query("DELETE FROM world_coaches WHERE clubId = :clubId")
  suspend fun deleteClubCoaches(clubId: String)

  @Query("DELETE FROM world_players")
  suspend fun clearPlayers()

  @Query("DELETE FROM world_coaches")
  suspend fun clearCoaches()

  @Query("DELETE FROM world_meta")
  suspend fun clearMeta()

  @Transaction
  suspend fun replaceAllWorld(
    players: List<WorldPlayerEntity>,
    coaches: List<WorldCoachEntity>,
    meta: List<WorldMetaEntity>,
  ) {
    clearPlayers()
    clearCoaches()
    clearMeta()
    if (players.isNotEmpty()) upsertPlayers(players)
    if (coaches.isNotEmpty()) upsertCoaches(coaches)
    meta.forEach { upsertMeta(it) }
  }

  @Transaction
  suspend fun applyOffSeasonBatch(
    retiredIds: List<String>,
    addedPlayers: List<WorldPlayerEntity>,
    batchKey: String,
  ) {
    if (retiredIds.isNotEmpty()) {
      retiredIds.chunked(500).forEach { markRetired(it) }
    }
    if (addedPlayers.isNotEmpty()) upsertPlayers(addedPlayers)
    upsertMeta(WorldMetaEntity("last_offseason_batch", batchKey))
  }

  @Transaction
  suspend fun replaceClubSquad(
    clubId: String,
    players: List<WorldPlayerEntity>,
    coaches: List<WorldCoachEntity>,
  ) {
    deleteClubPlayers(clubId)
    deleteClubCoaches(clubId)
    if (players.isNotEmpty()) upsertPlayers(players)
    if (coaches.isNotEmpty()) upsertCoaches(coaches)
  }
}
