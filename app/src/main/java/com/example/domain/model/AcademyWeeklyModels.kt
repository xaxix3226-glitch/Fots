package com.example.domain.model

import com.squareup.moshi.JsonClass

const val ACADEMY_WEEKS_PER_MONTH: Int = 4
const val ACADEMY_DAYS_PER_WEEK: Int = 7
const val ACADEMY_WEEKLY_TRAIN_ENERGY_COST: Int = 8
const val ACADEMY_WEEKLY_REST_ENERGY_RESTORE: Int = 20
const val ACADEMY_WEEKLY_INJURY_HEAL_PER_DAY: Double = MONTH_DURATION_DAYS.toDouble() / (ACADEMY_WEEKS_PER_MONTH * ACADEMY_DAYS_PER_WEEK).toDouble()
const val ACADEMY_LIGHT_INJURY_CHANCE: Double = 0.0005
const val ACADEMY_NORMAL_INJURY_CHANCE: Double = 0.001
const val ACADEMY_HARD_INJURY_CHANCE: Double = 0.002

enum class CoachTrainingIntensity(
  val displayName: String,
  val gainMultiplier: Double,
  val energyCost: Int,
  val baseInjuryChance: Double,
) {
  LIGHT("Light", 0.7, 3, ACADEMY_LIGHT_INJURY_CHANCE),
  NORMAL("Normal", 1.0, 5, ACADEMY_NORMAL_INJURY_CHANCE),
  HARD("Hard", 1.3, 7, ACADEMY_HARD_INJURY_CHANCE),
}

enum class AcademyDayOfWeek(
  val dayIndex: Int,
  val shortLabel: String,
  val fullName: String,
) {
  MON(0, "Mon", "Monday"),
  TUE(1, "Tue", "Tuesday"),
  WED(2, "Wed", "Wednesday"),
  THU(3, "Thu", "Thursday"),
  FRI(4, "Fri", "Friday"),
  SAT(5, "Sat", "Saturday"),
  SUN(6, "Sun", "Sunday");

  companion object {
    fun fromIndex(index: Int): AcademyDayOfWeek =
      entries.firstOrNull { it.dayIndex == index }
        ?: throw IllegalArgumentException("Invalid academy day index: $index")
  }
}

enum class AcademyDayKind(val displayName: String) {
  OWN_DAY("Own Day"),
  JOB_LOCKED("Job"),
  TEAM_TRAINING("Team Training"),
  REST("Rest"),
  REST_DAY("Rest Day"),
  MATCH("Match"),
  MATCH_DAY("Match Day"),
  FREE_DAY("Free Day"),
}

data class AcademyCalendarDayPreview(
  val dayIndex: Int,
  val shortLabel: String,
  val fullName: String,
  val kind: AcademyDayKind,
  val title: String,
  val subtitle: String,
  val chosenSlot: PlanSlot? = null,
) {
  val isEditableOwnDay: Boolean get() = kind == AcademyDayKind.OWN_DAY
}

@JsonClass(generateAdapter = true)
data class AcademyMonthAccumulator(
  val startDate: String = "",
  val monthLabel: String = "",
  val seed: Long = 0L,
  val startAttributesSnapshot: Map<AttributeKey, Int> = emptyMap(),
  val startEnergy: Int = 100,
  val executedTrainingSlots: Map<AttributeGroup, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<Injury> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: AttributeKey? = null,
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val leagueMatchesAttempted: Int = 0,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val monthBigSuccesses: Int = 0,
  val monthFriendsSlots: Int = 0,
  val monthRestSlots: Int = 0,
  val monthSpentTimeIds: List<String> = emptyList(),
  val scoutEventsThisMonth: List<String> = emptyList(),
  val bestRatingThisMonth: Double = 0.0,
  val monthStartApplied: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class AcademyWeeklyState(
  val currentWeek: Int = 1,
  val mondaySlot: PlanSlot = PlanSlot.REST,
  val wednesdaySlot: PlanSlot = PlanSlot.REST,
  val sundaySlot: PlanSlot = PlanSlot.REST,
  val sitOutTeamTraining: Boolean = false,
  val hasReachedFirstAugust: Boolean = false,
  val awaitingNextAugustLeague: Boolean = false,
  val monthAccumulator: AcademyMonthAccumulator? = null,
) {
  init {
    require(currentWeek in 1..ACADEMY_WEEKS_PER_MONTH) {
      "currentWeek must be 1..$ACADEMY_WEEKS_PER_MONTH, got $currentWeek"
    }
  }

  fun slotForOwnDay(dayIndex: Int): PlanSlot =
    when (dayIndex) {
      0 -> mondaySlot
      2 -> wednesdaySlot
      6 -> sundaySlot
      else -> PlanSlot.REST
    }

  fun withOwnDaySlot(dayIndex: Int, slot: PlanSlot): AcademyWeeklyState =
    when (dayIndex) {
      0 -> copy(mondaySlot = slot)
      2 -> copy(wednesdaySlot = slot)
      6 -> copy(sundaySlot = slot)
      else -> this
    }

  fun sanitizedFor(position: Position, age: Int): AcademyWeeklyState {
    fun sanitize(slot: PlanSlot): PlanSlot =
      when {
        slot.type == SlotActivityType.TRAIN && slot.group == AttributeGroup.GOALKEEPING && !position.isGoalkeeper ->
          PlanSlot.REST
        slot.type == SlotActivityType.STUDY && age >= SCHOOL_END_AGE ->
          PlanSlot.REST
        slot.type == SlotActivityType.JOB ->
          PlanSlot.REST
        else -> slot
      }
    return copy(
      mondaySlot = sanitize(mondaySlot),
      wednesdaySlot = sanitize(wednesdaySlot),
      sundaySlot = sanitize(sundaySlot),
    )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveAcademyWeekRun(
  val startDate: String,
  val monthNumber: Int,
  val weekNumber: Int,
  val nextDayIndex: Int = 0,
  val weekSeed: Long = 0L,
  val stepCounter: Int = 0,
  val coachIntensity: CoachTrainingIntensity = CoachTrainingIntensity.NORMAL,
  val satOutTeamTraining: Boolean = false,
  val teamSessionsCompleted: Int = 0,
  val teamSessionsScheduled: Int = 2,
  val hadInjuredDayThisWeek: Boolean = false,
  val pendingChallenge: ActiveChallengeState? = null,
  val pendingMatch: ActiveMatchState? = null,
  val pendingLeagueMatchId: String? = null,
  val pendingLeagueRoundIndex: Int? = null,
  val accumulator: AcademyMonthAccumulator,
  val effortWeeklyApplied: Boolean = false,
  val streetMatchesRemaining: Int = 0,
  val challengesRemaining: Int = 0,
)
