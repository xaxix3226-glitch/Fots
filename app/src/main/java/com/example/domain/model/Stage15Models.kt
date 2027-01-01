package com.example.domain.model

import com.squareup.moshi.JsonClass

val RIVAL_FIRST_NAMES: List<String> = listOf(
  "Thabo", "Liam", "Mateo", "Jonas", "Lucas", "Marco", "Pedro", "Diego",
  "Tiago", "Daan", "Chidi", "Kwame", "Sipho", "Jack", "Hugo", "Luca",
)

val RIVAL_LAST_NAMES: List<String> = listOf(
  "Dlamini", "Smith", "Garcia", "Weber", "Martin", "Rossi", "Silva", "Gomez",
  "Costa", "De Vries", "Okafor", "Mensah", "Nkosi", "Taylor", "Moreau", "Romano",
)

const val MAX_TOURNAMENT_HISTORY: Int = 100
const val MIN_TOURNAMENT_AWARD_MATCHES: Int = 2
const val MIN_SEASON_AWARD_MATCHES: Int = 10
const val MIN_STATS_AVG_RATING_MATCHES: Int = 5

@JsonClass(generateAdapter = true)
data class StatEntry(
  val name: String,
  val value: Int,
)

@JsonClass(generateAdapter = true)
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
  val isUser: Boolean = false,
) {
  val averageRating: Double
    get() = if (ratingCount == 0) 0.0 else ratingSum / ratingCount

  val form: FormLevel
    get() =
      when {
        ratingCount == 0 -> FormLevel.AVERAGE
        averageRating < 5.5 -> FormLevel.POOR
        averageRating < 6.8 -> FormLevel.AVERAGE
        averageRating < 7.8 -> FormLevel.GOOD
        else -> FormLevel.EXCELLENT
      }
}

@JsonClass(generateAdapter = true)
data class MatchPlayerStatLine(
  val playerId: String,
  val playerName: String,
  val teamId: String,
  val position: Position,
  val goals: Int = 0,
  val assists: Int = 0,
  val tackles: Int = 0,
  val saves: Int = 0,
  val rating: Double = 6.0,
  val started: Boolean = true,
  val isUser: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class LeagueFixture(
  val matchId: String,
  val roundIndex: Int = 0,
  val monthNumber: Int = 1,
  val weekNumber: Int = 1,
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
  val playerStatLines: List<MatchPlayerStatLine> = emptyList(),
  val playerRating: Double? = null,
  val playerGoals: Int = 0,
  val playerAssists: Int = 0,
  val playerTackles: Int = 0,
  val playerSaves: Int = 0,
  val playerStarted: Boolean = false,
  val userPlayed: Boolean = false,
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

@JsonClass(generateAdapter = true)
data class AwardCandidate(
  val playerId: String,
  val playerName: String,
  val teamName: String,
  val valueLabel: String,
  val primaryValue: Double,
  val matchesPlayed: Int,
  val averageRating: Double,
  val isUser: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class LeagueAwardStanding(
  val category: String,
  val entries: List<AwardCandidate> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class LeagueSeasonRecord(
  val seasonId: String = "",
  val seasonLabel: String,
  val startYear: Int = 2027,
  val isFirstHalf: Boolean = true,
  val isMidSeasonJanJoin: Boolean = false,
  val clubIds: List<String>,
  val clubNames: Map<String, String> = emptyMap(),
  val clubTiers: Map<String, ClubTier> = emptyMap(),
  val fixtures: List<LeagueFixture>,
  val table: List<LeagueTableEntry>,
  val playerStats: RivalPlayer,
  val allPlayers: List<RivalPlayer> = emptyList(),
  val awardWinners: Map<String, String> = emptyMap(),
  val awardStandings: List<LeagueAwardStanding> = emptyList(),
  val completed: Boolean = false,
  val ageGroup: AgeGroup? = null,
)

@JsonClass(generateAdapter = true)
data class TournamentRivalTeam(
  val id: String,
  val name: String,
  val strength: Int,
  val players: List<RivalPlayer> = emptyList(),
)

@JsonClass(generateAdapter = true)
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

@JsonClass(generateAdapter = true)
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

@JsonClass(generateAdapter = true)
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
  val myTeamPlayers: List<RivalPlayer> = emptyList(),
  val playerStats: TournamentPlayerStats,
  val championName: String,
  val finalScore: String,
  val awardWinners: Map<String, String>,
  val awardStandings: List<LeagueAwardStanding> = emptyList(),
  val topScorers: List<StatEntry>,
  val topAssisters: List<StatEntry>,
)

@JsonClass(generateAdapter = true)
data class TournamentHistoryTotals(
  val played: Int = 0,
  val won: Int = 0,
  val runnersUp: Int = 0,
  val totalGoals: Int = 0,
  val totalAssists: Int = 0,
)
