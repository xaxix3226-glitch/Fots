package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "world_players",
  indices = [
    Index(value = ["clubId"]),
    Index(value = ["clubId", "clubLevel"]),
    Index(value = ["nationalityId"]),
    Index(value = ["isFreeAgent", "isRetired"]),
  ],
)
data class WorldPlayerEntity(
  @PrimaryKey val id: String,
  val clubId: String?,
  val clubLevel: String,
  val firstName: String,
  val lastName: String,
  val nationalityId: String,
  val position: String,
  val age: Int,
  val archetypeId: String,
  val shirtNumber: Int,
  val attributesJson: String,
  val seasonBaselineJson: String,
  val marketValue: Long,
  val marketValueHistoryJson: String,
  val appearances: Int,
  val goals: Int,
  val assists: Int,
  val tackles: Int,
  val saves: Int,
  val cleanSheets: Int,
  val ratingSum: Double,
  val potential: Int,
  val isWonderkid: Boolean,
  val isFreeAgent: Boolean,
  val isRetired: Boolean,
  val joinedSeasonYear: Int,
  val heightCm: Int = 0,
)

@Entity(
  tableName = "world_coaches",
  indices = [Index(value = ["clubId"])],
)
data class WorldCoachEntity(
  @PrimaryKey val id: String,
  val clubId: String,
  val firstName: String,
  val lastName: String,
  val age: Int,
  val nationalityId: String,
  val level: String,
  val style: String,
  val won: Int,
  val drawn: Int,
  val lost: Int,
)

@Entity(tableName = "world_meta")
data class WorldMetaEntity(
  @PrimaryKey val key: String,
  val value: String,
)
