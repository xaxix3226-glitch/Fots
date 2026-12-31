package com.example.domain.model

import com.squareup.moshi.JsonClass

/** Running match totals for a month, a season or a whole career. */
@JsonClass(generateAdapter = true)
data class PlayerTally(
  val appearances: Int = 0,
  val goals: Int = 0,
  val assists: Int = 0,
  val tackles: Int = 0,
  val saves: Int = 0,
  val ratingSum: Double = 0.0,
) {
  val averageRating: Double
    get() = if (appearances == 0) 0.0 else ratingSum / appearances

  fun plus(match: ActiveMatchState): PlayerTally =
    PlayerTally(
      appearances = appearances + 1,
      goals = goals + match.goalsScored,
      assists = assists + match.assists,
      tackles = tackles + match.tacklesWon,
      saves = saves + match.savesMade,
      ratingSum = ratingSum + match.rating,
    )
}

@JsonClass(generateAdapter = true)
data class SeasonRecord(
  val label: String,
  val age: Int,
  val team: String,
  val tally: PlayerTally,
  val awards: List<String> = emptyList(),
)
