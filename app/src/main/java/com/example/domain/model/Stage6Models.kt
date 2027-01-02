package com.example.domain.model

import com.example.domain.logic.FormationStyle
import com.example.domain.logic.MatchLineupPlayer
import com.squareup.moshi.JsonClass

const val SCHOOL_END_AGE: Int = 18
const val JOB_MIN_AGE: Int = 15
const val FORM_DECAY_DAYS: Int = 90
const val BIG_MOMENT_TIMER_SECONDS: Int = 8

enum class MomentGroup(val positionFactor: Double) {
  GK(0.7),
  DEF(0.9),
  MID(1.2),
  WIDE(1.0),
  ATT(0.9);

  val isDefensive: Boolean
    get() = this == GK || this == DEF

  companion object {
    fun fromPosition(position: Position): MomentGroup =
      when (position) {
        Position.GK -> GK
        Position.CB, Position.LB, Position.RB -> DEF
        Position.CDM, Position.CM, Position.CAM -> MID
        Position.LM, Position.RM, Position.LW, Position.RW -> WIDE
        Position.ST -> ATT
      }
  }
}

enum class MomentSize { S, B }

enum class ChoiceRisk(val successOffset: Int) {
  L(10),
  M(0),
  H(-10),
}

enum class FormLevel(
  val displayName: String,
  val countMultiplier: Double,
  val successBonus: Int,
) {
  POOR("Poor", 0.8, -6),
  AVERAGE("Average", 1.0, 0),
  GOOD("Good", 1.1, 3),
  EXCELLENT("Excellent", 1.2, 6);

  companion object {
    fun fromRatings(recentRatingsNewestFirst: List<Double>): FormLevel {
      if (recentRatingsNewestFirst.isEmpty()) return AVERAGE
      val weights = listOf(5.0, 4.0, 3.0, 2.0, 1.0)
      var weightedSum = 0.0
      var weightTotal = 0.0
      recentRatingsNewestFirst.take(5).forEachIndexed { idx, rating ->
        val w = weights[idx]
        weightedSum += rating * w
        weightTotal += w
      }
      val avg = weightedSum / weightTotal
      return when {
        avg < 5.5 -> POOR
        avg < 6.8 -> AVERAGE
        avg < 7.8 -> GOOD
        else -> EXCELLENT
      }
    }
  }
}

data class MomentChoice(
  val label: String,
  val attribute: AttributeKey,
  val risk: ChoiceRisk,
)

data class MatchMoment(
  val id: String,
  val group: MomentGroup,
  val size: MomentSize,
  val situation: String,
  val choices: List<MomentChoice>,
  val successText: String,
  val failureText: String,
)

data class TournamentCommentary(
  val kickoff: String,
  val goalFor: String,
  val goalAgainst: String,
  val halfTime: String,
  val fullTime: String,
)

data class TournamentCatalog(
  val names: List<String>,
  val commentary: TournamentCommentary,
)

data class JobDefinition(
  val id: String,
  val name: String,
  val slots: Int,
  val monthlyPay: Long,
  val energyPerSlot: Int,
  val minSchool: Int = 0,
  val monthlyLeadershipGain: Double = 0.0,
) {
  init {
    require(id.isNotBlank())
    require(name.isNotBlank())
    require(slots in 1..MONTHLY_SLOT_COUNT)
    require(monthlyPay >= 0L)
    require(energyPerSlot >= 0)
  }
}

enum class MatchContextType {
  STREET_MATCH,
  TOURNAMENT_MATCH,
  LEAGUE_MATCH,
  TRIAL_MATCH,
  PRO_LEAGUE_MATCH,
}

enum class TournamentDayMode(
  val displayName: String,
  val energyDelta: Int,
  val riskIntensity: TrainingIntensity?,
  val successOffset: Int,
) {
  PLAY_FULLY("Play fully", -14, TrainingIntensity.NORMAL, 0),
  PLAY_CAREFULLY("Play carefully", -8, TrainingIntensity.LIGHT, -5),
  REST("Rest", 15, null, 0),
}

data class TournamentOffer(
  val id: String,
  val name: String,
  val totalDays: Int,
  val entryFee: Long,
) {
  val winnerPrize: Long get() = entryFee * 3L
  val runnerUpPrize: Long get() = entryFee
}

enum class TrophyKind {
  TROPHY,
  MEDAL,
  AWARD,
}

data class TrophyEntry(
  val id: String,
  val kind: TrophyKind,
  val tournamentName: String,
  val monthYear: String,
  val age: Int,
  val team: String,
  val averageRating: Double? = null,
  val awardLabel: String? = null,
) {
  init {
    require(id.isNotBlank()) { "id must not be blank" }
    require(tournamentName.isNotBlank()) { "tournamentName must not be blank" }
    require(monthYear.isNotBlank()) { "monthYear must not be blank" }
    require(team.isNotBlank()) { "team must not be blank" }
    require(age >= 12) { "age must be >= 12, got $age" }
  }
}

data class ActiveTournamentState(
  val id: String,
  val name: String,
  val totalDays: Int,
  val currentDay: Int,
  val entryFee: Long,
  val paidByCoach: Boolean,
  val seed: Long,
  val matchRatings: List<Double> = emptyList(),
  val eliminated: Boolean = false,
  val wonTrophy: Boolean = false,
  val finished: Boolean = false,
  val lastDaySummary: String? = null,
  val teamName: String = "",
  // Prompt 16-17 persisted tournament rivals, bracket & stats
  val teams: List<TournamentRivalTeam> = emptyList(),
  val remainingTeamIds: List<String> = emptyList(),
  val completedMatches: List<TournamentMatchRecord> = emptyList(),
  val userStats: TournamentPlayerStats = TournamentPlayerStats(),
  val finalAwards: Map<String, String> = emptyMap(),
  val finalAwardStandings: List<LeagueAwardStanding> = emptyList(),
  val championName: String = "",
  val finalScore: String = "",
  val finalPosition: String = "",
) {
  val isFinal: Boolean get() = currentDay >= totalDays
}

enum class MatchPhase {
  PRE_MATCH,
  LIVE,
  HALF_TIME,
  FINISHED,
}

enum class HalfTimeChoice(val displayName: String) {
  TAKE_RISKS("Take risks"),
  PLAY_SAFE("Play safe"),
  WORK_HARDER("Work harder"),
}

enum class OpponentStrengthLabel(val displayName: String) {
  STRONGER("Stronger opponent"),
  EVEN("Even opponent"),
  WEAKER("Weaker opponent"),
}

data class ScheduledMatchMoment(
  val momentId: String,
  val minute: Int,
  val isBig: Boolean,
  val isChained: Boolean = false,
)

data class ScheduledBgGoal(
  val minute: Int,
  val isFor: Boolean,
  val applied: Boolean = false,
  val scorerName: String? = null,
  val assisterName: String? = null,
)

data class MomentRatingEntry(
  val minute: Int,
  val situation: String,
  val choiceLabel: String,
  val succeeded: Boolean,
  val isBig: Boolean,
  val isChained: Boolean = false,
  val ratingDelta: Double,
  val action: String = "",
)

data class MatchLogEntry(
  val minute: Int,
  val text: String,
  /** 1 when your decision went well, -1 when it went badly, 0 for everything else. */
  val tone: Int = 0,
)

data class ActiveMatchState(
  val matchId: String,
  val context: MatchContextType,
  val title: String,
  val isFinal: Boolean,
  val dayMode: TournamentDayMode?,
  val seed: Long,
  val positionGroup: MomentGroup,
  val teamStrength: Int,
  val opponentStrength: Int,
  val energyBandAtStart: EnergyBand,
  val schedule: List<ScheduledMatchMoment>,
  val currentIndex: Int,
  val teamGoals: Int,
  val oppGoals: Int,
  val halfTimeAnnounced: Boolean,
  val bgGoalsForAtHalf: Int,
  val bgGoalsAgainstAtHalf: Int,
  val bgGoalsForAtFull: Int,
  val bgGoalsAgainstAtFull: Int,
  val rating: Double,
  val commentaryLog: List<MatchLogEntry>,
  val attributeGains: Map<AttributeKey, Double>,
  val finished: Boolean = false,
  val wonByShootout: Boolean? = null,
  val injuredDuringMatch: Injury? = null,
  val majorLossDuringMatch: AttributeKey? = null,
  val bigMomentSuccesses: Int = 0,
  val scenarioSuccessModifier: Int = 0,
  val bootsSuccessModifier: Int = 0,
  // Prompt 12 match experience state
  val phase: MatchPhase = MatchPhase.PRE_MATCH,
  val displayMinute: Int = 0,
  val competitionName: String = "",
  val teamName: String = "Your XI",
  val opponentName: String = "Opponent XI",
  val isStarterRole: Boolean = true,
  val formAtStart: FormLevel = FormLevel.AVERAGE,
  val energyAtStart: Int = 100,
  val lastFeedMinute: Int = 0,
  val nextFeedInterval: Int = 7,
  val usedFeedLines: List<String> = emptyList(),
  val halfTimeChoice: HalfTimeChoice? = null,
  val extraEnergyCost: Int = 0,
  val shots: Int = 0,
  val passesAttempted: Int = 0,
  val passesCompleted: Int = 0,
  val expectedGoals: Double = 0.0,
  val expectedAssists: Double = 0.0,
  val goalsScored: Int = 0,
  val assists: Int = 0,
  val tacklesWon: Int = 0,
  val savesMade: Int = 0,
  val momentRatingDeltas: List<MomentRatingEntry> = emptyList(),
  val scheduledBgGoals: List<ScheduledBgGoal> = emptyList(),
  val teamScorers: List<String> = emptyList(),
  val teamAssisters: List<String> = emptyList(),
  val oppScorers: List<String> = emptyList(),
  val oppAssisters: List<String> = emptyList(),
  val squad: List<RivalPlayer> = emptyList(),
  val opponentSquad: List<RivalPlayer> = emptyList(),
  val tightlyMarked: Boolean = false,
  // Prompt 6: Substitutions & minutes played
  val ageGroupAtStart: AgeGroup? = null,
  val rollingSubsAllowed: Boolean = false,
  val maxTeamSubs: Int = 5,
  val teamSubsUsed: Int = 0,
  val coachTrustAtStart: Int = 50,
  val bigMatchNext: Boolean = false,
  val baseEnergyCost: Int = 0,
  val onPitch: Boolean = true,
  val minutesPlayed: Int = 0,
  val hasBeenSubbedOff: Boolean = false,
  val lastSubCheckMinute: Int = 0,
  val subEvents: List<SubEvent> = emptyList(),
  val energyRefund: Int = 0,
  // Prompts 4 & 5: Starting-11 ratings, team colours, formation IDs, live active lineups & chance engine
  val teamAttack: Double = 0.0,
  val teamDefence: Double = 0.0,
  val oppAttack: Double = 0.0,
  val oppDefence: Double = 0.0,
  val teamPrimaryColorArgb: Long = 0xFF1D4ED8L,
  val teamSecondaryColorArgb: Long = 0xFFFFFFFFL,
  val oppPrimaryColorArgb: Long = 0xFFB91C1CL,
  val oppSecondaryColorArgb: Long = 0xFFFFFFFFL,
  val isHomeMatch: Boolean? = null,
  val teamFormationId: String = FormationStyle.F_433.id,
  val oppFormationId: String = FormationStyle.F_433.id,
  val teamFormMod: Double = 0.0,
  val oppFormMod: Double = 0.0,
  val teamTired: Boolean = false,
  val oppTired: Boolean = false,
  val oppDefQuality: Double = 12.0,
  val oppGkQuality: Double = 12.0,
  val teamDefQuality: Double = 12.0,
  val teamGkQuality: Double = 12.0,
  val keeperBaseline: Double = 12.0,
  val teamLineup: List<MatchLineupPlayer> = emptyList(),
  val oppLineup: List<MatchLineupPlayer> = emptyList(),
  val oppSubsUsed: Int = 0,
  val useLiveStrengthSimulation: Boolean = false,
  val teamXgCarry: Double = 0.0,
  val oppXgCarry: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class SubEvent(
  val minute: Int,
  val cameOn: Boolean,
  val reason: String,
)

data class ActiveChallengeState(
  val challengeId: String,
  val attribute: AttributeKey,
  val attributeValue: Int,
  val successChancePercent: Int,
  val succeeded: Boolean,
  val progressGain: Double,
  val reputationGain: Int,
  val energyCost: Int,
  val injuryTriggered: Injury? = null,
  val majorLossAttribute: AttributeKey? = null,
)

/**
 * Persisted mid-month execution cursor so closing the app mid-month
 * or mid-match resumes at the exact slot and moment with zero rerolls.
 */
data class ActiveMonthRun(
  val startDate: String,
  val monthLabel: String,
  val orderedSlots: List<PlanSlot> = emptyList(),
  val nextSlotIndex: Int = 0,
  val startEnergyAfterRecovery: Int,
  val executedTrainingSlots: Map<AttributeGroup, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<Injury> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: AttributeKey? = null,
  val startAttributesSnapshot: Map<AttributeKey, Int> = emptyMap(),
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val seed: Long = 0L,
  val stepCounter: Int = 0,
  val pendingChallenge: ActiveChallengeState? = null,
  val pendingMatch: ActiveMatchState? = null,
  val schoolBefore: Int = 70,
  val happinessBefore: Int = 70,
  val moneyBefore: Long = 0L,
  // Stage 7 month run tracking
  val leagueMatchesRemaining: Int = 0,
  val leagueMatchesAttempted: Int = 0,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val pendingLeagueMatchId: String? = null,
  val pendingLeagueRoundIndex: Int? = null,
  val monthBigSuccesses: Int = 0,
  val monthFriendsSlots: Int = 0,
  val monthRestSlots: Int = 0,
  val monthSpentTimeIds: List<String> = emptyList(),
  val skippedTrainingAllRest: Boolean = false,
  val scoutEventsThisMonth: List<String> = emptyList(),
  val trophyWonThisMonth: Boolean = false,
  val bestRatingThisMonth: Double = 0.0,
  // Effort-point runner tracking (Prompt 14)
  val effortPassiveApplied: Boolean = false,
  val streetMatchesRemaining: Int = 0,
  val challengesRemaining: Int = 0,
)
