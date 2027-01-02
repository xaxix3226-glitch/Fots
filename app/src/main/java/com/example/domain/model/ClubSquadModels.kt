package com.example.domain.model

import com.squareup.moshi.JsonClass
import java.util.Locale

const val MAX_MARKET_VALUE_HISTORY: Int = 20
const val MARKET_VALUE_MIN_EURO: Long = 5_000L
const val MARKET_VALUE_MAX_EURO: Long = 300_000_000L

enum class SquadLevel(
  val displayName: String,
  val minAge: Int,
  val maxAge: Int,
) {
  U13("U13", 12, 12),
  U15("U15", 13, 14),
  U16("U16", 15, 15),
  U19("U19", 16, 18),
  U21("U21", 19, 21),
  FIRST_TEAM("First team", 17, 33);

  fun toAgeGroup(): AgeGroup? =
    when (this) {
      U13 -> AgeGroup.U13
      U15 -> AgeGroup.U15
      U16 -> AgeGroup.U16
      U19 -> AgeGroup.U19
      U21 -> AgeGroup.U21
      FIRST_TEAM -> null
    }

  companion object {
    fun fromAgeGroup(group: AgeGroup): SquadLevel =
      when (group) {
        AgeGroup.U13 -> U13
        AgeGroup.U15 -> U15
        AgeGroup.U16 -> U16
        AgeGroup.U19 -> U19
        AgeGroup.U21 -> U21
      }

    fun forSave(save: SaveGame): SquadLevel =
      if (save.proCareer != null || save.signedProContract != null) {
        FIRST_TEAM
      } else {
        fromAgeGroup(save.effectivePlayingAgeGroup)
      }
  }
}

@JsonClass(generateAdapter = true)
data class MarketValueEntry(
  val dateIso: String,
  val label: String,
  val value: Long,
  val delta: Long,
)

@JsonClass(generateAdapter = true)
data class ClubCoach(
  val id: String,
  val firstName: String,
  val lastName: String,
  val age: Int,
  val nationalityId: String,
  val level: SquadLevel,
  val style: String,
  val won: Int = 0,
  val drawn: Int = 0,
  val lost: Int = 0,
) {
  val name: String
    get() = if (lastName.isBlank()) firstName else "$firstName $lastName"
}

@JsonClass(generateAdapter = true)
data class ClubPlayerStats(
  val appearances: Int = 0,
  val goals: Int = 0,
  val assists: Int = 0,
  val tackles: Int = 0,
  val saves: Int = 0,
  val cleanSheets: Int = 0,
  val ratingSum: Double = 0.0,
) {
  val averageRating: Double
    get() = if (appearances <= 0) 0.0 else ratingSum / appearances
}

/**
 * Saved club player across any of the 6 club levels (U13, U15, U16, U19, U21, First team).
 * Never stores or exposes an overall rating.
 */
data class ClubPlayer(
  val id: String,
  val firstName: String,
  val lastName: String,
  val nationalityId: String,
  val position: Position,
  val age: Int,
  val level: SquadLevel,
  val archetypeId: String = "",
  val shirtNumber: Int = 0,
  val attributes: PlayerAttributes,
  val seasonBaseline: Map<String, Double> = emptyMap(),
  val seasonStats: ClubPlayerStats = ClubPlayerStats(),
  val marketValue: Long = 0L,
  val marketValueHistory: List<MarketValueEntry> = emptyList(),
  val potential: Int = 0,
  val isWonderkid: Boolean = false,
  val heightCm: Int = 0,
) {
  val name: String
    get() = if (lastName.isBlank()) firstName else "$firstName $lastName"

  val initials: String
    get() = (firstName.take(1) + lastName.take(1)).uppercase(Locale.US)
}

/**
 * Persisted squads for the player's current club across all 6 levels.
 * Discarded and regenerated once when changing clubs; never rerolled while at the same club.
 */
data class ClubSquadState(
  val clubId: String,
  val lastValuedPeriod: String = "",
  val coaches: List<ClubCoach> = emptyList(),
  val players: List<ClubPlayer> = emptyList(),
) {
  fun coachAt(level: SquadLevel): ClubCoach? =
    coaches.firstOrNull { it.level == level } ?: coaches.firstOrNull()

  fun playersAt(level: SquadLevel): List<ClubPlayer> =
    players.filter { it.level == level }
}
