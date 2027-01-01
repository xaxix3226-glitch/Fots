package com.example.domain.model

const val MONTHLY_SLOT_COUNT: Int = 16
const val MONTH_DURATION_DAYS: Int = 30
const val DAYS_PER_SLOT: Double = MONTH_DURATION_DAYS.toDouble() / MONTHLY_SLOT_COUNT.toDouble()
const val MONTHLY_ENERGY_RECOVERY: Int = 50
const val REST_ENERGY_RESTORE: Int = 6
const val NEGLECT_THRESHOLD_MONTHS: Int = 3

const val MONTHLY_EFFORT_BUDGET: Int = 15
const val DRILL_EFFORT_MIN: Int = 0
const val DRILL_EFFORT_MAX: Int = 6
const val JOB_EFFORT_MAX: Int = 5
const val STREET_MATCH_EFFORT_COST: Int = 2
const val INFORMAL_CHALLENGE_EFFORT_COST: Int = 2
const val EFFORT_DRILL_ENERGY_COST: Int = 8
const val EFFORT_REST_ENERGY_RESTORE: Int = 15
const val EFFORT_FRIENDS_HAPPINESS_PER_POINT: Int = 4
const val EFFORT_FRIENDS_BOND_PER_POINT: Int = 2
const val EFFORT_DRILL_INJURY_THRESHOLD: Int = 3
const val EFFORT_DRILL_INJURY_RISK_PER_EXTRA_POINT: Double = 0.01

enum class TrainingIntensity(
  val displayName: String,
  val gainMultiplier: Double,
  val energyCost: Int,
  val baseInjuryChance: Double,
) {
  LIGHT("Light", 0.7, 3, 0.0005),
  NORMAL("Normal", 1.0, 5, 0.0015),
  INTENSE("Intense", 1.35, 8, 0.005),
}

enum class SlotActivityType(val displayName: String) {
  REST("Rest"),
  TRAIN("Train"),
  STREET_MATCH("Street match"),
  INFORMAL_CHALLENGE("Informal challenge"),
  STUDY("Study"),
  FRIENDS("Friends"),
  SPEND_TIME("Spend time"),
  JOB("Job"),
}

data class PlanSlot(
  val type: SlotActivityType,
  val group: AttributeGroup? = null,
  val targetPersonId: String? = null,
  val targetPersonName: String? = null,
) {
  init {
    if (type == SlotActivityType.TRAIN) {
      require(group != null) { "TRAIN slot must specify an AttributeGroup" }
    } else {
      require(group == null) { "Non-TRAIN slot ($type) must not specify an AttributeGroup" }
    }
  }

  val displayLabel: String
    get() =
      when {
        type == SlotActivityType.TRAIN -> group!!.displayName
        type == SlotActivityType.SPEND_TIME && !targetPersonName.isNullOrBlank() -> "Time: $targetPersonName"
        else -> type.displayName
      }

  companion object {
    val REST = PlanSlot(SlotActivityType.REST)
    val STREET_MATCH = PlanSlot(SlotActivityType.STREET_MATCH)
    val INFORMAL_CHALLENGE = PlanSlot(SlotActivityType.INFORMAL_CHALLENGE)
    val STUDY = PlanSlot(SlotActivityType.STUDY)
    val FRIENDS = PlanSlot(SlotActivityType.FRIENDS)
    val JOB = PlanSlot(SlotActivityType.JOB)

    fun train(group: AttributeGroup): PlanSlot = PlanSlot(SlotActivityType.TRAIN, group)
    fun spendTime(personId: String, personName: String): PlanSlot =
      PlanSlot(SlotActivityType.SPEND_TIME, group = null, targetPersonId = personId, targetPersonName = personName)
  }
}

enum class EnergyBand(
  val label: String,
  val injuryMultiplier: Double,
  val gainMultiplier: Double,
) {
  GREEN("Good", 1.0, 1.0),
  YELLOW("Tired", 2.0, 1.0),
  RED("Exhausted", 4.0, 0.7);

  companion object {
    /** Below this a player is too exhausted to take any part in a league match. */
    const val EXHAUSTED_BELOW: Int = 10

    fun fromEnergy(energy: Int): EnergyBand =
      when {
        energy >= 60 -> GREEN
        energy >= 30 -> YELLOW
        else -> RED
      }
  }
}

enum class CommentSpeaker {
  COACH,
  SELF,
}

enum class CommentContext {
  INJURED,
  TIRED,
  PROGRESS,
  NO_PROGRESS,
}

data class InjuryDefinition(
  val id: String,
  val name: String,
  val severity: InjurySeverity,
) {
  init {
    require(id.isNotBlank()) { "InjuryDefinition id must not be blank" }
    require(name.isNotBlank()) { "InjuryDefinition name must not be blank" }
  }
}

data class MonthCommentTemplate(
  val id: String,
  val speaker: CommentSpeaker,
  val context: CommentContext,
  val text: String,
) {
  init {
    require(id.isNotBlank()) { "Comment id must not be blank" }
    require(text.isNotBlank()) { "Comment text must not be blank" }
  }
}

/**
 * Repeatable monthly plan powered by a 15-point effort budget.
 */
data class MonthlyPlan(
  val drill1Points: Int = 0,
  val drill2Points: Int = 0,
  val drill1Group: AttributeGroup? = null,
  val drill2Group: AttributeGroup? = null,
  val restPoints: Int = 0,
  val friendsAndFamilyPoints: Int = 0,
  val jobPoints: Int = 0,
  val streetMatchPoints: Int = 0,
  val informalChallengePoints: Int = 0,
) {
  init {
    require(drill1Points in DRILL_EFFORT_MIN..DRILL_EFFORT_MAX) {
      "drill1Points must be $DRILL_EFFORT_MIN..$DRILL_EFFORT_MAX, got $drill1Points"
    }
    require(drill2Points in DRILL_EFFORT_MIN..DRILL_EFFORT_MAX) {
      "drill2Points must be $DRILL_EFFORT_MIN..$DRILL_EFFORT_MAX, got $drill2Points"
    }
    require(restPoints in 0..MONTHLY_EFFORT_BUDGET) {
      "restPoints must be 0..$MONTHLY_EFFORT_BUDGET, got $restPoints"
    }
    require(friendsAndFamilyPoints in 0..MONTHLY_EFFORT_BUDGET) {
      "friendsAndFamilyPoints must be 0..$MONTHLY_EFFORT_BUDGET, got $friendsAndFamilyPoints"
    }
    require(jobPoints in 0..JOB_EFFORT_MAX) {
      "jobPoints must be 0..$JOB_EFFORT_MAX, got $jobPoints"
    }
    require(streetMatchPoints in 0..MONTHLY_EFFORT_BUDGET && streetMatchPoints % STREET_MATCH_EFFORT_COST == 0) {
      "streetMatchPoints must be even and 0..$MONTHLY_EFFORT_BUDGET, got $streetMatchPoints"
    }
    require(
      informalChallengePoints in 0..MONTHLY_EFFORT_BUDGET &&
        informalChallengePoints % INFORMAL_CHALLENGE_EFFORT_COST == 0
    ) {
      "informalChallengePoints must be even and 0..$MONTHLY_EFFORT_BUDGET, got $informalChallengePoints"
    }
    require(totalAllocatedPoints <= MONTHLY_EFFORT_BUDGET) {
      "Total effort points ($totalAllocatedPoints) exceeds budget $MONTHLY_EFFORT_BUDGET"
    }
  }

  val totalAllocatedPoints: Int
    get() =
      drill1Points +
        drill2Points +
        restPoints +
        friendsAndFamilyPoints +
        jobPoints +
        streetMatchPoints +
        informalChallengePoints

  val pointsLeft: Int
    get() = (MONTHLY_EFFORT_BUDGET - totalAllocatedPoints).coerceAtLeast(0)

  val streetMatchesCount: Int
    get() = streetMatchPoints / STREET_MATCH_EFFORT_COST

  val informalChallengesCount: Int
    get() = informalChallengePoints / INFORMAL_CHALLENGE_EFFORT_COST

  fun sanitizedForPosition(
    position: Position,
    hasActiveJob: Boolean = false,
    age: Int = PlayerBounds.STARTING_AGE,
    isProMode: Boolean = false,
  ): MonthlyPlan {
    val d1 = drill1Points.coerceIn(DRILL_EFFORT_MIN, DRILL_EFFORT_MAX)
    val d2 = drill2Points.coerceIn(DRILL_EFFORT_MIN, DRILL_EFFORT_MAX)
    val g1 =
      if (position == Position.ST) {
        null
      } else {
        val suitable = suitableDrillGroupsForPosition(position)
        drill1Group?.takeIf { it in suitable } ?: suitable.first()
      }
    val g2 =
      if (position == Position.ST) {
        null
      } else {
        val suitable = suitableDrillGroupsForPosition(position)
        drill2Group?.takeIf { it in suitable } ?: suitable.getOrElse(1) { suitable.first() }
      }
    val jobPts =
      if (!isProMode && age >= JOB_MIN_AGE && hasActiveJob) {
        jobPoints.coerceIn(0, JOB_EFFORT_MAX)
      } else {
        0
      }
    val streetPts =
      if (!isProMode) {
        (streetMatchPoints.coerceIn(0, MONTHLY_EFFORT_BUDGET) / STREET_MATCH_EFFORT_COST) * STREET_MATCH_EFFORT_COST
      } else {
        0
      }
    val challengePts =
      (informalChallengePoints.coerceIn(0, MONTHLY_EFFORT_BUDGET) / INFORMAL_CHALLENGE_EFFORT_COST) *
        INFORMAL_CHALLENGE_EFFORT_COST
    var rest = restPoints.coerceIn(0, MONTHLY_EFFORT_BUDGET)
    var friends = friendsAndFamilyPoints.coerceIn(0, MONTHLY_EFFORT_BUDGET)

    // Trim cleanly within the 15-point budget if job/other values pushed over.
    fun currentTotal() = d1 + d2 + rest + friends + jobPts + streetPts + challengePts
    var d1Final = d1
    var d2Final = d2
    var streetFinal = streetPts
    var challengeFinal = challengePts
    var jobFinal = jobPts

    fun trimExcess(excess: Int, cur: Int, step: Int = 1): Pair<Int, Int> {
      if (excess <= 0 || cur <= 0) return excess to cur
      val maxSteps = minOf(excess / step, cur / step)
      val take = maxSteps * step
      return (excess - take) to (cur - take)
    }

    var excess = (currentTotal() - MONTHLY_EFFORT_BUDGET).coerceAtLeast(0)
    if (excess > 0) {
      val r1 = trimExcess(excess, rest)
      excess = r1.first
      rest = r1.second
      val r2 = trimExcess(excess, friends)
      excess = r2.first
      friends = r2.second
      val r3 = trimExcess(excess, d2Final)
      excess = r3.first
      d2Final = r3.second
      val r4 = trimExcess(excess, d1Final)
      excess = r4.first
      d1Final = r4.second
      val r5 = trimExcess(excess, challengeFinal, INFORMAL_CHALLENGE_EFFORT_COST)
      excess = r5.first
      challengeFinal = r5.second
      val r6 = trimExcess(excess, streetFinal, STREET_MATCH_EFFORT_COST)
      excess = r6.first
      streetFinal = r6.second
      val r7 = trimExcess(excess, jobFinal)
      excess = r7.first
      jobFinal = r7.second
      if (excess > 0) {
        if (challengeFinal >= INFORMAL_CHALLENGE_EFFORT_COST) {
          challengeFinal -= INFORMAL_CHALLENGE_EFFORT_COST
        } else if (streetFinal >= STREET_MATCH_EFFORT_COST) {
          streetFinal -= STREET_MATCH_EFFORT_COST
        }
      }
    }

    return MonthlyPlan(
      drill1Points = d1Final,
      drill2Points = d2Final,
      drill1Group = g1,
      drill2Group = g2,
      restPoints = rest,
      friendsAndFamilyPoints = friends,
      jobPoints = jobFinal,
      streetMatchPoints = streetFinal,
      informalChallengePoints = challengeFinal,
    )
  }

  companion object {
    fun suitableDrillGroupsForPosition(position: Position): List<AttributeGroup> =
      when (MomentGroup.fromPosition(position)) {
        MomentGroup.GK ->
          listOf(
            AttributeGroup.GOALKEEPING,
            AttributeGroup.POWER_AND_FITNESS,
            AttributeGroup.MENTALITY,
            AttributeGroup.PASSING_AND_SET_PIECES,
          )
        MomentGroup.DEF ->
          listOf(
            AttributeGroup.DEFENDING,
            AttributeGroup.POWER_AND_FITNESS,
            AttributeGroup.SPEED,
            AttributeGroup.MENTALITY,
            AttributeGroup.PASSING_AND_SET_PIECES,
          )
        MomentGroup.MID ->
          listOf(
            AttributeGroup.PASSING_AND_SET_PIECES,
            AttributeGroup.BALL_CONTROL,
            AttributeGroup.MENTALITY,
            AttributeGroup.SPEED,
            AttributeGroup.DEFENDING,
          )
        MomentGroup.WIDE ->
          listOf(
            AttributeGroup.SPEED,
            AttributeGroup.BALL_CONTROL,
            AttributeGroup.PASSING_AND_SET_PIECES,
            AttributeGroup.ATTACKING,
            AttributeGroup.MENTALITY,
          )
        MomentGroup.ATT ->
          listOf(
            AttributeGroup.ATTACKING,
            AttributeGroup.BALL_CONTROL,
            AttributeGroup.SPEED,
            AttributeGroup.MENTALITY,
            AttributeGroup.POWER_AND_FITNESS,
          )
      }

    fun defaultRest(): MonthlyPlan = MonthlyPlan(restPoints = MONTHLY_EFFORT_BUDGET)

    /**
     * Converts legacy 16-slot (or 4-slot weekly pro / 3-slot academy weekly) plans
     * into the 15-point effort plan, preserving priorities and trimming cleanly to 15.
     */
    fun fromLegacySlots(
      slots: List<PlanSlot>,
      position: Position,
      hasActiveJob: Boolean,
      age: Int,
      isProMode: Boolean,
    ): MonthlyPlan {
      if (slots.isEmpty()) return defaultRest().sanitizedForPosition(position, hasActiveJob, age, isProMode)

      // Scale factor so a 4-slot weekly pro plan maps to monthly effort (~x3.75 / ~x4)
      val scale = if (slots.size <= 4) 4 else 1

      val groupCounts = linkedMapOf<AttributeGroup, Int>()
      var totalTrainSlots = 0
      var friendsCount = 0
      var streetCount = 0
      var challengeCount = 0
      var jobCount = 0
      var restCount = 0

      for (slot in slots) {
        when (slot.type) {
          SlotActivityType.TRAIN -> {
            val grp = slot.group
            if (grp != null && (grp != AttributeGroup.GOALKEEPING || position.isGoalkeeper)) {
              groupCounts[grp] = (groupCounts[grp] ?: 0) + scale
              totalTrainSlots += scale
            } else {
              restCount += scale
            }
          }
          SlotActivityType.FRIENDS,
          SlotActivityType.SPEND_TIME -> friendsCount += scale
          SlotActivityType.STREET_MATCH -> streetCount += 1
          SlotActivityType.INFORMAL_CHALLENGE -> challengeCount += 1
          SlotActivityType.JOB -> jobCount += scale
          SlotActivityType.REST,
          SlotActivityType.STUDY -> restCount += scale
        }
      }

      val sortedGroups = groupCounts.entries.sortedByDescending { it.value }.map { it.key }
      val suitable = suitableDrillGroupsForPosition(position)
      val d1Group =
        if (position == Position.ST) null
        else sortedGroups.firstOrNull { it in suitable } ?: suitable.first()
      val d2Group =
        if (position == Position.ST) null
        else sortedGroups.drop(1).firstOrNull { it in suitable } ?: suitable.getOrElse(1) { suitable.first() }

      // Map total train slots (0..16) -> 0..12 effort points split across Drill 1 & Drill 2 (0..6 each)
      val targetDrillTotal = ((totalTrainSlots * 12.0) / 16.0).toInt().coerceIn(0, DRILL_EFFORT_MAX * 2)
      val d1Pts = minOf(DRILL_EFFORT_MAX, (targetDrillTotal + 1) / 2)
      val d2Pts = minOf(DRILL_EFFORT_MAX, targetDrillTotal - d1Pts)

      val streetPts =
        if (isProMode) 0
        else (streetCount * STREET_MATCH_EFFORT_COST).coerceIn(0, 6)
      val challengePts = (challengeCount * INFORMAL_CHALLENGE_EFFORT_COST).coerceIn(0, 4)
      val jobPts =
        if (!isProMode && hasActiveJob && age >= JOB_MIN_AGE) {
          jobCount.coerceIn(1, JOB_EFFORT_MAX)
        } else {
          0
        }
      val friendsPts = friendsCount.coerceIn(0, 6)
      val usedSoFar = d1Pts + d2Pts + streetPts + challengePts + jobPts + friendsPts
      val remainingBudget = (MONTHLY_EFFORT_BUDGET - usedSoFar).coerceAtLeast(0)
      val desiredRest = if (restCount > 0 || usedSoFar == 0) remainingBudget else 0

      return MonthlyPlan(
        drill1Points = d1Pts,
        drill2Points = d2Pts,
        drill1Group = d1Group,
        drill2Group = d2Group,
        restPoints = desiredRest.coerceIn(0, remainingBudget),
        friendsAndFamilyPoints = friendsPts.coerceIn(0, MONTHLY_EFFORT_BUDGET),
        jobPoints = jobPts,
        streetMatchPoints = streetPts,
        informalChallengePoints = challengePts,
      ).sanitizedForPosition(
        position = position,
        hasActiveJob = hasActiveJob,
        age = age,
        isProMode = isProMode,
      )
    }
  }
}

data class AttributeChange(
  val attribute: AttributeKey,
  val oldValue: Int,
  val newValue: Int,
) {
  val delta: Int get() = newValue - oldValue

  init {
    require(oldValue in AttributeBounds.MIN_VALUE..AttributeBounds.MAX_VALUE)
    require(newValue in AttributeBounds.MIN_VALUE..AttributeBounds.MAX_VALUE)
    require(oldValue != newValue) { "AttributeChange must represent a whole-point change" }
  }
}

data class ReportCardSummary(
  val monthName: String,
  val score: Int,
  val band: String,
  val tournamentsBlocked: Boolean,
)

data class MonthReport(
  val monthLabel: String,
  val previousDate: String,
  val newDate: String,
  val ageAfter: Int,
  val startEnergy: Int,
  val endEnergy: Int,
  val attributeChanges: List<AttributeChange>,
  val newInjuries: List<Injury>,
  val recoveredInjuryNames: List<String>,
  val majorInjuryLossAttribute: AttributeKey?,
  val comment: String,
  val isSelfComment: Boolean,
  val moneyDelta: Long = 0L,
  val allowanceEarned: Long = 0L,
  val jobPayEarned: Long = 0L,
  val schoolAfter: Int? = null,
  val happinessAfter: Int? = null,
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val reportCard: ReportCardSummary? = null,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val stage7Notices: List<String> = emptyList(),
  val isProReport: Boolean = false,
  val tally: PlayerTally = PlayerTally(),
  val season: SeasonRecord? = null,
  val drillSummaries: List<String> = emptyList(),
) {
  init {
    require(monthLabel.isNotBlank())
    require(PlayerBounds.isValidIsoDate(previousDate))
    require(PlayerBounds.isValidIsoDate(newDate))
    require(ageAfter >= PlayerBounds.STARTING_AGE)
    require(startEnergy in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER)
    require(endEnergy in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER)
    require(comment.isNotBlank())
  }
}
