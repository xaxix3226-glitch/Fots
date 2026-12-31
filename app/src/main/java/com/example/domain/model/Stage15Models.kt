package com.example.domain.model

import com.squareup.moshi.JsonClass

val RIVAL_FIRST_NAMES = listOf(
  "Thabo", "Liam", "Mateo", "Jonas", "Lucas", "Marco", "Pedro", "Diego",
  "Tiago", "Daan", "Chidi", "Kwame", "Sipho", "Jack", "Hugo", "Luca"
)

val RIVAL_LAST_NAMES = listOf(
  "Dlamini", "Smith", "Garcia", "Weber", "Martin", "Rossi", "Silva", "Gomez",
  "Costa", "De Vries", "Okafor", "Mensah", "Nkosi", "Taylor", "Moreau", "Romano"
)

@JsonClass(generateAdapter = true)
data class StatEntry(
  val name: String,
  val value: Int,
)

data class RivalPlayer(
  val id: String,
  val name: String,
  val teamId: String,
  val position: Position,
  val age: Int,
  val strength: Int,
  val appearances: Int = 0,
  val starts: Int = 0,
  val goals: Int = 0,
  val assists: Int = 0,
  val tackles: Int = 0,
  val saves: Int = 0,
  val ratingSum: Double = 0.0,
  val ratingCount: Int = 0,
  val cleanSheets: Int = 0,
) {
  val averageRating: Double
    get() = if (ratingCount == 0) 0.0 else ratingSum / ratingCount

  val form: FormLevel
    get() = FormLevel.AVERAGE
}

data class LeagueFixture(
  val matchId: String,
  val monthDate: String,
  val homeClubId: String,
  val awayClubId: String,
  val homeGoals: Int = 0,
  val awayGoals: Int = 0,
  val played: Boolean = false,
  val homeScorers: List<String> = emptyList(),
  val homeAssisters: List<String> = emptyList(),
  val awayScorers: List<String> = emptyList(),
  val awayAssisters: List<String> = emptyList(),
  val playerRating: Double? = null,
  val playerGoals: Int = 0,
  val playerAssists: Int = 0,
  val playerTackles: Int = 0,
  val playerSaves: Int = 0,
  val playerStarted: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class LeagueTableEntry(
  val clubId: String,
  val clubName: String,
  val played: Int = 0,
  val won: Int = 0,
  val drawn: Int = 0,
  val lost: Int = 0,
  val goalsFor: Int = 0,
  val goalsAgainst: Int = 0,
  val goalDifference: Int = 0,
  val points: Int = 0,
  val lastFive: List<String> = emptyList(),
)

data class LeagueSeasonRecord(
  val seasonLabel: String,
  val clubIds: List<String>,
  val fixtures: List<LeagueFixture>,
  val table: List<LeagueTableEntry>,
  val playerStats: RivalPlayer,
  val allPlayers: List<RivalPlayer> = emptyList(),
  val awardWinners: Map<String, String> = emptyMap(),
  val completed: Boolean = false,
)

data class TournamentMatchRecord(
  val roundName: String,
  val homeTeam: String,
  val awayTeam: String,
  val homeGoals: Int,
  val awayGoals: Int,
  val shootoutHome: Int? = null,
  val shootoutAway: Int? = null,
  val scorers: List<String> = emptyList(),
  val assisters: List<String> = emptyList(),
  val playerRating: Double? = null,
  val playerGoals: Int = 0,
  val playerAssists: Int = 0,
  val playerTackles: Int = 0,
  val playerSaves: Int = 0,
  val playerStarted: Boolean = false,
)

data class TournamentPlayerStats(
  val appearances: Int = 0,
  val starts: Int = 0,
  val goals: Int = 0,
  val assists: Int = 0,
  val tackles: Int = 0,
  val saves: Int = 0,
  val ratingSum: Double = 0.0,
  val ratingCount: Int = 0,
) {
  val averageRating: Double
    get() = if (ratingCount == 0) 0.0 else ratingSum / ratingCount
}

data class TournamentHistoryRecord(
  val id: String,
  val name: String,
  val monthYear: String,
  val age: Int,
  val team: String,
  val finalPosition: String,
  val entryFee: Long,
  val prize: Long,
  val matches: List<TournamentMatchRecord>,
  val playerStats: TournamentPlayerStats,
  val championName: String,
  val finalScore: String,
  val awardWinners: Map<String, String>,
  val topScorers: List<StatEntry>,
  val topAssisters: List<StatEntry>,
)
