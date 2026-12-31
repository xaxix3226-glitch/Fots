package com.example.domain.model

const val MONTHLY_SLOT_COUNT: Int = 16
const val MONTH_DURATION_DAYS: Int = 30
const val DAYS_PER_SLOT: Double = MONTH_DURATION_DAYS.toDouble() / MONTHLY_SLOT_COUNT.toDouble()
const val MONTHLY_ENERGY_RECOVERY: Int = 50
const val REST_ENERGY_RESTORE: Int = 6
const val NEGLECT_THRESHOLD_MONTHS: Int = 3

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
 * Repeatable monthly plan of 16 slots.
 * Job slots are automatically locked to the active job's slot count until quitting.
 */
data class MonthlyPlan(
  val slots: List<PlanSlot> = List(MONTHLY_SLOT_COUNT) { PlanSlot.REST },
  val groupIntensities: Map<AttributeGroup, TrainingIntensity> = defaultGroupIntensities(),
  val specialisedGroup: AttributeGroup? = null,
) {
  init {
    require(slots.size == MONTHLY_SLOT_COUNT) {
      "Monthly plan must have exactly $MONTHLY_SLOT_COUNT slots, got ${slots.size}"
    }
  }

  fun intensityFor(group: AttributeGroup): TrainingIntensity =
    groupIntensities[group] ?: TrainingIntensity.NORMAL

  fun slotCountFor(group: AttributeGroup): Int =
    slots.count { it.type == SlotActivityType.TRAIN && it.group == group }

  fun restSlotCount(): Int =
    slots.count { it.type == SlotActivityType.REST }

  fun sanitizedForPosition(
    position: Position,
    lockedJobSlots: Int = 0,
    age: Int = PlayerBounds.STARTING_AGE,
  ): MonthlyPlan {
    val base =
      slots.map { slot ->
        when {
          slot.type == SlotActivityType.TRAIN && slot.group == AttributeGroup.GOALKEEPING && !position.isGoalkeeper ->
            PlanSlot.REST
          slot.type == SlotActivityType.STUDY && age >= SCHOOL_END_AGE ->
            PlanSlot.REST
          slot.type == SlotActivityType.JOB ->
            PlanSlot.REST
          else -> slot
        }
      }.toMutableList()

    // Re-apply locked job slots at the end of the list so they cannot be edited away.
    val clampedJobSlots = lockedJobSlots.coerceIn(0, MONTHLY_SLOT_COUNT)
    if (clampedJobSlots > 0) {
      // Clear from end, or preserve user's non-job slots first and fill tail with JOB.
      for (i in (MONTHLY_SLOT_COUNT - clampedJobSlots) until MONTHLY_SLOT_COUNT) {
        base[i] = PlanSlot.JOB
      }
    }

    val sanitizedSpec =
      if (specialisedGroup == AttributeGroup.GOALKEEPING && !position.isGoalkeeper) {
        null
      } else {
        specialisedGroup
      }
    val fullIntensities =
      AttributeGroup.entries.associateWith { group ->
        groupIntensities[group] ?: TrainingIntensity.NORMAL
      }
    return MonthlyPlan(
      slots = base,
      groupIntensities = fullIntensities,
      specialisedGroup = sanitizedSpec,
    )
  }

  fun isSlotLockedByJob(index: Int, lockedJobSlots: Int): Boolean {
    val clamped = lockedJobSlots.coerceIn(0, MONTHLY_SLOT_COUNT)
    return clamped > 0 && index >= MONTHLY_SLOT_COUNT - clamped
  }

  companion object {
    fun defaultGroupIntensities(): Map<AttributeGroup, TrainingIntensity> =
      AttributeGroup.entries.associateWith { TrainingIntensity.NORMAL }

    fun defaultRest(): MonthlyPlan =
      MonthlyPlan(
        slots = List(MONTHLY_SLOT_COUNT) { PlanSlot.REST },
        groupIntensities = defaultGroupIntensities(),
        specialisedGroup = null,
      )

    fun fromGroups(
      groups: List<AttributeGroup?>,
      groupIntensities: Map<AttributeGroup, TrainingIntensity> = defaultGroupIntensities(),
      specialisedGroup: AttributeGroup? = null,
    ): MonthlyPlan =
      MonthlyPlan(
        slots = groups.map { if (it == null) PlanSlot.REST else PlanSlot.train(it) },
        groupIntensities = groupIntensities,
        specialisedGroup = specialisedGroup,
      )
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
