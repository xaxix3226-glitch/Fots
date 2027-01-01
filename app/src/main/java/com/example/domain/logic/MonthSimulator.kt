package com.example.domain.logic

import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeBounds
import com.example.domain.model.AttributeChange
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.CommentContext
import com.example.domain.model.CommentSpeaker
import com.example.domain.model.DAYS_PER_SLOT
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MONTHLY_ENERGY_RECOVERY
import com.example.domain.model.MONTHLY_SLOT_COUNT
import com.example.domain.model.MONTH_DURATION_DAYS
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthReport
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.NEGLECT_THRESHOLD_MONTHS
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.PlayerBounds
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.REST_ENERGY_RESTORE
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.valueOf
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin monthly calendar, training, neglect decay, energy, and injury engine.
 * Safe on minSdk 24 (no java.time usage).
 */
class MonthSimulator(
  private val specialSkills: List<SpecialSkill>,
  private val injuryDefinitions: List<InjuryDefinition>,
  private val commentTemplates: List<MonthCommentTemplate>,
) {
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }

  data class SimulationOutput(
    val updatedSave: SaveGame,
    val report: MonthReport,
  )

  private data class ActiveInjuryState(
    val injury: Injury,
    var remainingDays: Double,
  )

  fun simulateMonth(
    save: SaveGame,
    savedAtIso: String,
    random: Random = Random.Default,
  ): SimulationOutput {
    val player = save.player
    val plan =
      save.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = false,
        age = player.age,
        isProMode = false,
      )
    val startAttributes = player.attributes
    val startDate = player.gameDate
    val monthLabel = GameCalendar.formatMonthYear(startDate)

    val ownedSkills = player.specialSkills.mapNotNull { skillById[it] }
    val hasIronJoints = ownedSkills.any { it.effectId == EFFECT_FEWER_INJURIES }
    val hasQuickHealer = ownedSkills.any { it.effectId == EFFECT_SHORTER_INJURIES }

    val activeInjuries =
      player.injuries
        .filter { it.daysRemaining > 0 }
        .map { ActiveInjuryState(injury = it, remainingDays = it.daysRemaining.toDouble()) }
        .toMutableList()
    var hadAnyInjuredDaysThisMonth = activeInjuries.isNotEmpty()
    val recoveredInjuryNames = mutableListOf<String>()

    var energy = min(PlayerBounds.MAX_METER, player.energy + MONTHLY_ENERGY_RECOVERY)
    val startEnergyAfterRecovery = energy
    val restBonusPerPoint = ShopEngine.restDayEnergyBonus(save)
    val executedSlotsByGroup = mutableMapOf<AttributeGroup, Int>()
    val newInjuries = mutableListOf<Injury>()
    var majorLossAttribute: AttributeKey? = null
    val placeTier = player.academyTier ?: AcademyTier.NONE
    var workingAttrs = startAttributes
    var happiness = player.happiness

    if (hadAnyInjuredDaysThisMonth) {
      // Injured months heal 30 days and restore Rest effort without training/injury rolls.
      val totalRest = plan.restPoints * (com.example.domain.model.EFFORT_REST_ENERGY_RESTORE + restBonusPerPoint)
      energy = (energy + totalRest).coerceIn(PlayerBounds.MIN_METER, PlayerBounds.MAX_METER)
      val iterator = activeInjuries.iterator()
      while (iterator.hasNext()) {
        val state = iterator.next()
        state.remainingDays -= MONTH_DURATION_DAYS.toDouble()
        if (state.remainingDays <= EPSILON) {
          recoveredInjuryNames.add(state.injury.name)
          iterator.remove()
        }
      }
    } else {
      fun executeDrillEffort(slotIndex: Int, points: Int, chosenGroup: AttributeGroup?) {
        if (points <= 0) return
        val currentlyInjured = activeInjuries.any { it.remainingDays > EPSILON }
        if (currentlyInjured) {
          hadAnyInjuredDaysThisMonth = true
          return
        }
        val preEnergy = energy
        val energyBand = EnergyBand.fromEnergy(preEnergy)
        if (!StrikerDrillEngine.isEligible(player.position)) {
          val group = chosenGroup ?: EffortPlannerEngine.defaultDrillGroupFor(player.position, slotIndex)
          workingAttrs =
            EffortPlannerEngine.applyNonStrikerDrill(
              attributes = workingAttrs,
              group = group,
              points = points,
              placeTier = placeTier,
              hiddenGrowthRate = player.hiddenGrowthRate,
              energyBand = energyBand,
              happiness = happiness,
              save = save,
              skillById = skillById,
            )
          executedSlotsByGroup[group] = (executedSlotsByGroup[group] ?: 0) + 1
        } else {
          val stSlot = save.drillProgress.normalizedSlots()[slotIndex]
          for (grp in StrikerDrillEngine.trainedGroupsForSlot(stSlot)) {
            executedSlotsByGroup[grp] = (executedSlotsByGroup[grp] ?: 0) + 1
          }
        }
        val injChance = EffortPlannerEngine.drillInjuryChance(points, preEnergy, hasIronJoints)
        if (random.nextDouble() < injChance) {
          val rolledInjury = rollInjury(hasQuickHealer = hasQuickHealer, random = random)
          newInjuries.add(rolledInjury)
          activeInjuries.add(
            ActiveInjuryState(
              injury = rolledInjury,
              remainingDays = rolledInjury.daysRemaining.toDouble(),
            )
          )
          hadAnyInjuredDaysThisMonth = true
          if (rolledInjury.severity == InjurySeverity.MAJOR) {
            val eligible = PHYSICAL_ATTRIBUTES.filter { (workingAttrs.valueOf(it)?.value ?: 1) > 1 }
            if (eligible.isNotEmpty()) {
              val chosen = eligible[random.nextInt(eligible.size)]
              majorLossAttribute = chosen
              val c = workingAttrs.valueOf(chosen)!!
              workingAttrs = workingAttrs.withAttribute(chosen, AttributeValue(c.value - 1, c.progress))
            }
          }
        }
        energy = (energy - points * com.example.domain.model.EFFORT_DRILL_ENERGY_COST)
          .coerceIn(PlayerBounds.MIN_METER, PlayerBounds.MAX_METER)
      }

      val firstHalfRest = (plan.restPoints + 1) / 2
      val secondHalfRest = plan.restPoints - firstHalfRest
      executeDrillEffort(0, plan.drill1Points, plan.drill1Group)
      energy = (energy + firstHalfRest * (com.example.domain.model.EFFORT_REST_ENERGY_RESTORE + restBonusPerPoint))
        .coerceIn(PlayerBounds.MIN_METER, PlayerBounds.MAX_METER)
      executeDrillEffort(1, plan.drill2Points, plan.drill2Group)
      energy = (energy + secondHalfRest * (com.example.domain.model.EFFORT_REST_ENERGY_RESTORE + restBonusPerPoint))
        .coerceIn(PlayerBounds.MIN_METER, PlayerBounds.MAX_METER)
    }

    if (plan.friendsAndFamilyPoints > 0) {
      happiness = (happiness + plan.friendsAndFamilyPoints * com.example.domain.model.EFFORT_FRIENDS_HAPPINESS_PER_POINT)
        .coerceIn(PlayerBounds.MIN_METER, PlayerBounds.MAX_METER)
    }

    // Apply striker drills (no gain on 0 effort; skipped if already injured before drilling).
    val drillResult =
      StrikerDrillEngine.applyMonthlyDrills(
        position = player.position,
        attributes = workingAttrs,
        progress = save.drillProgress,
        drill1Points = if (activeInjuries.isNotEmpty() && plan.drill1Points == 0) 0 else plan.drill1Points,
        drill2Points = if (activeInjuries.isNotEmpty() && plan.drill2Points == 0) 0 else plan.drill2Points,
      )
    workingAttrs = drillResult.updatedAttributes

    // Update neglect streaks and apply decay (paused with NO decay on any injured month).
    val updatedNeglect = mutableMapOf<AttributeGroup, Int>()
    val eligibleGroups = eligibleGroupsFor(player.position.isGoalkeeper)
    for (group in eligibleGroups) {
      val prevStreak = save.neglectStreaks[group] ?: 0
      if (hadAnyInjuredDaysThisMonth) {
        updatedNeglect[group] = prevStreak
      } else {
        val trainedCount = executedSlotsByGroup[group] ?: 0
        val nextStreak = if (trainedCount > 0) 0 else prevStreak + 1
        updatedNeglect[group] = nextStreak
        if (nextStreak >= NEGLECT_THRESHOLD_MONTHS) {
          val decay = neglectDecayFor(group)
          for (key in AttributeKey.entries.filter { it.group == group }) {
            val current = workingAttrs.valueOf(key) ?: continue
            workingAttrs = workingAttrs.withAttribute(key, applyNegativeProgress(current, decay))
          }
        }
      }
    }

    val updatedInjuries =
      activeInjuries
        .filter { it.remainingDays > EPSILON }
        .map { state ->
          state.injury.copy(
            daysRemaining = ceil(state.remainingDays - EPSILON).toInt().coerceAtLeast(1),
            recurrenceCount = 0,
          )
        }

    val changes = mutableListOf<AttributeChange>()
    for (key in eligibleKeysFor(player.position.isGoalkeeper)) {
      val oldVal = startAttributes.valueOf(key)!!.value
      val newVal = workingAttrs.valueOf(key)!!.value
      if (oldVal != newVal) {
        changes.add(AttributeChange(attribute = key, oldValue = oldVal, newValue = newVal))
      }
    }

    val dateAdvance = GameCalendar.advanceOneMonth(startDate)
    val nextAge = if (dateAdvance.enteredJanuary) player.age + 1 else player.age

    val speaker = if (placeTier == AcademyTier.NONE) CommentSpeaker.SELF else CommentSpeaker.COACH
    val context =
      chooseCommentContext(
        hasInjury = hadAnyInjuredDaysThisMonth,
        endEnergy = energy,
        changes = changes,
      )
    val commentText = pickComment(speaker = speaker, context = context, random = random)

    val updatedPlayer =
      player.copy(
        age = nextAge,
        gameDate = dateAdvance.nextIsoDate,
        attributes = workingAttrs,
        energy = energy,
        happiness = happiness,
        injuries = updatedInjuries,
      )

    val report =
      MonthReport(
        monthLabel = monthLabel,
        previousDate = startDate,
        newDate = dateAdvance.nextIsoDate,
        ageAfter = nextAge,
        startEnergy = startEnergyAfterRecovery,
        endEnergy = energy,
        attributeChanges = changes,
        newInjuries = newInjuries,
        recoveredInjuryNames = recoveredInjuryNames,
        majorInjuryLossAttribute = majorLossAttribute,
        comment = commentText,
        isSelfComment = speaker == CommentSpeaker.SELF,
        happinessAfter = happiness,
        drillSummaries = drillResult.summaries,
      )

    val (nextShopState, bootNotices) = ShopEngine.advanceMonthBootsWear(save.shopState)
    val reportWithBoots =
      if (bootNotices.isEmpty()) report
      else report.copy(stage7Notices = report.stage7Notices + bootNotices)

    val updatedSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = updatedPlayer,
        trainingPlan = plan,
        neglectStreaks = updatedNeglect,
        lastMonthReport = reportWithBoots,
        showingMonthReport = true,
        shopState = nextShopState,
        drillProgress = drillResult.clearedProgress,
      )

    return SimulationOutput(updatedSave = updatedSave, report = reportWithBoots)
  }

  private fun rollInjury(
    hasQuickHealer: Boolean,
    random: Random,
  ): Injury {
    val isMajor = random.nextDouble() >= 0.85
    val severity = if (isMajor) InjurySeverity.MAJOR else InjurySeverity.MINOR
    val rawDays =
      if (isMajor) {
        random.nextInt(from = 60, until = 241)
      } else {
        random.nextInt(from = 7, until = 31)
      }
    val finalDays =
      if (hasQuickHealer) {
        (rawDays * 0.75).roundToInt().coerceAtLeast(1)
      } else {
        rawDays
      }
    val pool = injuryDefinitions.filter { it.severity == severity }
    val def =
      if (pool.isNotEmpty()) {
        pool[random.nextInt(pool.size)]
      } else {
        InjuryDefinition(
          id = if (isMajor) "major_injury" else "minor_injury",
          name = if (isMajor) "Muscle tear" else "Minor strain",
          severity = severity,
        )
      }
    return Injury(
      id = "${def.id}_${random.nextInt(1000, 9999)}",
      name = def.name,
      severity = severity,
      daysRemaining = finalDays,
      recurrenceCount = 0,
    )
  }

  private fun chooseCommentContext(
    hasInjury: Boolean,
    endEnergy: Int,
    changes: List<AttributeChange>,
  ): CommentContext =
    when {
      hasInjury -> CommentContext.INJURED
      endEnergy < 30 -> CommentContext.TIRED
      changes.any { it.delta > 0 } -> CommentContext.PROGRESS
      else -> CommentContext.NO_PROGRESS
    }

  private fun pickComment(
    speaker: CommentSpeaker,
    context: CommentContext,
    random: Random,
  ): String {
    val exact = commentTemplates.filter { it.speaker == speaker && it.context == context }
    if (exact.isNotEmpty()) return exact[random.nextInt(exact.size)].text
    val fallbackSpeaker = commentTemplates.filter { it.speaker == speaker }
    if (fallbackSpeaker.isNotEmpty()) return fallbackSpeaker[random.nextInt(fallbackSpeaker.size)].text
    return if (speaker == CommentSpeaker.SELF) {
      "Nothing new yet. Keep going."
    } else {
      "Keep at it. Progress takes time."
    }
  }

  companion object {
    const val EPSILON: Double = 1e-9
    const val BASE_GAIN_PER_SLOT: Double = 0.04
    const val SPECIAL_SKILL_MULTIPLIER: Double = 1.25
    const val SPECIALISED_GROUP_MULTIPLIER: Double = 1.25
    const val NON_SPECIALISED_GROUP_MULTIPLIER: Double = 0.85
    const val IRON_JOINTS_MULTIPLIER: Double = 0.6

    const val EFFECT_FEWER_INJURIES: String = "fewer_injuries"
    const val EFFECT_SHORTER_INJURIES: String = "shorter_injuries"

    val PHYSICAL_ATTRIBUTES: List<AttributeKey> =
      listOf(
        AttributeKey.PACE,
        AttributeKey.ACCELERATION,
        AttributeKey.AGILITY,
        AttributeKey.BALANCE,
        AttributeKey.STRENGTH,
        AttributeKey.STAMINA,
        AttributeKey.JUMPING,
        AttributeKey.NATURAL_FITNESS,
      )

    fun eligibleGroupsFor(isGoalkeeper: Boolean): List<AttributeGroup> =
      if (isGoalkeeper) {
        AttributeGroup.entries
      } else {
        AttributeGroup.entries.filter { it != AttributeGroup.GOALKEEPING }
      }

    fun eligibleKeysFor(isGoalkeeper: Boolean): List<AttributeKey> =
      if (isGoalkeeper) {
        AttributeKey.entries
      } else {
        AttributeKey.outfieldKeys
      }

    fun placeMultiplierFor(tier: AcademyTier): Double =
      when (tier) {
        AcademyTier.HIGH -> 1.5
        AcademyTier.MID -> 1.25
        AcademyTier.HOME_TEAM -> 1.0
        AcademyTier.NONE -> 0.85
      }

    fun placeGroupLimitFor(
      tier: AcademyTier,
      group: AttributeGroup,
    ): Double {
      val isLimitedGroup =
        group == AttributeGroup.DEFENDING ||
          group == AttributeGroup.POWER_AND_FITNESS ||
          group == AttributeGroup.MENTALITY
      if (!isLimitedGroup) return 1.0
      return when (tier) {
        AcademyTier.NONE ->
          if (group == AttributeGroup.POWER_AND_FITNESS) 0.6 else 0.4
        AcademyTier.HOME_TEAM -> 0.8
        AcademyTier.MID, AcademyTier.HIGH -> 1.0
      }
    }

    fun levelMultiplierFor(value: Int): Double =
      when (value) {
        in 1..8 -> 1.0
        in 9..12 -> 0.8
        in 13..16 -> 0.5
        in 17..20 -> 0.3
        in 21..24 -> 0.12
        else -> 0.0
      }

    fun repetitionMultiplierFor(groupSlotNumber: Int): Double =
      when {
        groupSlotNumber <= 4 -> 1.0
        groupSlotNumber <= 8 -> 0.7
        else -> 0.4
      }

    fun neglectDecayFor(group: AttributeGroup): Double =
      when (group) {
        AttributeGroup.SPEED, AttributeGroup.POWER_AND_FITNESS -> 0.06
        AttributeGroup.PASSING_AND_SET_PIECES,
        AttributeGroup.ATTACKING,
        AttributeGroup.DEFENDING,
        -> 0.03
        AttributeGroup.BALL_CONTROL -> 0.015
        AttributeGroup.MENTALITY, AttributeGroup.GOALKEEPING -> 0.02
      }

    fun computeSlotGain(
      currentValue: Int,
      group: AttributeGroup,
      intensityMultiplier: Double,
      placeTier: AcademyTier,
      hiddenGrowthRate: Double,
      randomFactor: Double,
      groupSlotNumber: Int,
      hasSkillBoost: Boolean,
      energyBand: EnergyBand,
      specialisedGroup: AttributeGroup?,
    ): Double {
      if (currentValue >= AttributeBounds.MAX_VALUE) return 0.0
      val skillMult = if (hasSkillBoost) SPECIAL_SKILL_MULTIPLIER else 1.0
      val specMult =
        when {
          specialisedGroup == null -> 1.0
          specialisedGroup == group -> SPECIALISED_GROUP_MULTIPLIER
          else -> NON_SPECIALISED_GROUP_MULTIPLIER
        }
      return BASE_GAIN_PER_SLOT *
        intensityMultiplier *
        placeMultiplierFor(placeTier) *
        hiddenGrowthRate *
        randomFactor *
        levelMultiplierFor(currentValue) *
        repetitionMultiplierFor(groupSlotNumber) *
        skillMult *
        energyBand.gainMultiplier *
        specMult *
        placeGroupLimitFor(placeTier, group)
    }

    fun computeInjuryChance(
      baseChance: Double,
      energyBand: EnergyBand,
      hasIronJoints: Boolean,
    ): Double {
      val ironMult = if (hasIronJoints) IRON_JOINTS_MULTIPLIER else 1.0
      return baseChance * energyBand.injuryMultiplier * ironMult
    }

    fun applyPositiveProgress(current: AttributeValue, gain: Double): AttributeValue {
      if (current.value >= AttributeBounds.MAX_VALUE) {
        return AttributeValue(AttributeBounds.MAX_VALUE, 0.0)
      }
      var newValue = current.value
      var newProgress = current.progress + gain
      while (newProgress >= 1.0 && newValue < AttributeBounds.MAX_VALUE) {
        newValue += 1
        newProgress -= 1.0
      }
      if (newValue >= AttributeBounds.MAX_VALUE) {
        newValue = AttributeBounds.MAX_VALUE
        newProgress = 0.0
      } else {
        newProgress = newProgress.coerceIn(0.0, 0.999999999999)
      }
      return AttributeValue(newValue, newProgress)
    }

    fun applyNegativeProgress(current: AttributeValue, decay: Double): AttributeValue {
      var newValue = current.value
      var newProgress = current.progress - decay
      while (newProgress < 0.0 && newValue > AttributeBounds.MIN_VALUE) {
        newValue -= 1
        newProgress += 1.0
      }
      if (newValue <= AttributeBounds.MIN_VALUE && newProgress < 0.0) {
        newValue = AttributeBounds.MIN_VALUE
        newProgress = 0.0
      } else {
        newProgress = newProgress.coerceIn(0.0, 0.999999999999)
      }
      return AttributeValue(newValue, newProgress)
    }

    /**
     * Distributes activities evenly across the 16 monthly slots (deficit-weighted interleaving)
     * while preserving exact counts of every activity.
     */
    fun interleaveSlots(slots: List<AttributeGroup?>): List<AttributeGroup?> {
      require(slots.size == MONTHLY_SLOT_COUNT) {
        "Expected $MONTHLY_SLOT_COUNT slots, got ${slots.size}"
      }
      val total = slots.size
      val remaining = linkedMapOf<AttributeGroup?, Int>()
      val target = linkedMapOf<AttributeGroup?, Int>()
      val placed = linkedMapOf<AttributeGroup?, Int>()
      for (slot in slots) {
        remaining[slot] = (remaining[slot] ?: 0) + 1
        target[slot] = (target[slot] ?: 0) + 1
        placed.putIfAbsent(slot, 0)
      }
      if (remaining.size <= 1) return slots.toList()

      val result = ArrayList<AttributeGroup?>(total)
      for (step in 1..total) {
        var bestKey: AttributeGroup? = null
        var bestDeficit = Double.NEGATIVE_INFINITY
        for ((key, rem) in remaining) {
          if (rem <= 0) continue
          val desiredByNow = (target[key]!! * step.toDouble()) / total.toDouble()
          val deficit = desiredByNow - placed[key]!!
          if (deficit > bestDeficit) {
            bestDeficit = deficit
            bestKey = key
          }
        }
        result.add(bestKey)
        remaining[bestKey] = remaining[bestKey]!! - 1
        placed[bestKey] = placed[bestKey]!! + 1
      }
      return result
    }

    private fun buildAttributes(
      values: Map<AttributeKey, AttributeValue>,
      isGoalkeeper: Boolean,
    ): PlayerAttributes =
      PlayerAttributes(
        ballControl =
          BallControlAttributes(
            firstTouch = values.getValue(AttributeKey.FIRST_TOUCH),
            dribbling = values.getValue(AttributeKey.DRIBBLING),
            weakFoot = values.getValue(AttributeKey.WEAK_FOOT),
            flair = values.getValue(AttributeKey.FLAIR),
          ),
        passingAndSetPieces =
          PassingAndSetPiecesAttributes(
            passing = values.getValue(AttributeKey.PASSING),
            vision = values.getValue(AttributeKey.VISION),
            crossing = values.getValue(AttributeKey.CROSSING),
            corners = values.getValue(AttributeKey.CORNERS),
            freeKicks = values.getValue(AttributeKey.FREE_KICKS),
            penalties = values.getValue(AttributeKey.PENALTIES),
          ),
        attacking =
          AttackingAttributes(
            shooting = values.getValue(AttributeKey.SHOOTING),
            heading = values.getValue(AttributeKey.HEADING),
          ),
        defending =
          DefendingAttributes(
            tackling = values.getValue(AttributeKey.TACKLING),
            marking = values.getValue(AttributeKey.MARKING),
            positioning = values.getValue(AttributeKey.POSITIONING),
            anticipation = values.getValue(AttributeKey.ANTICIPATION),
          ),
        speed =
          SpeedAttributes(
            pace = values.getValue(AttributeKey.PACE),
            acceleration = values.getValue(AttributeKey.ACCELERATION),
            agility = values.getValue(AttributeKey.AGILITY),
            balance = values.getValue(AttributeKey.BALANCE),
          ),
        powerAndFitness =
          PowerAndFitnessAttributes(
            strength = values.getValue(AttributeKey.STRENGTH),
            stamina = values.getValue(AttributeKey.STAMINA),
            jumping = values.getValue(AttributeKey.JUMPING),
            naturalFitness = values.getValue(AttributeKey.NATURAL_FITNESS),
          ),
        mentality =
          MentalityAttributes(
            composure = values.getValue(AttributeKey.COMPOSURE),
            concentration = values.getValue(AttributeKey.CONCENTRATION),
            decisions = values.getValue(AttributeKey.DECISIONS),
            aggression = values.getValue(AttributeKey.AGGRESSION),
            workRate = values.getValue(AttributeKey.WORK_RATE),
            teamwork = values.getValue(AttributeKey.TEAMWORK),
            determination = values.getValue(AttributeKey.DETERMINATION),
            leadership = values.getValue(AttributeKey.LEADERSHIP),
          ),
        goalkeeping =
          if (isGoalkeeper) {
            GoalkeeperAttributes(
              handling = values.getValue(AttributeKey.HANDLING),
              reflexes = values.getValue(AttributeKey.REFLEXES),
              oneOnOnes = values.getValue(AttributeKey.ONE_ON_ONES),
              distribution = values.getValue(AttributeKey.DISTRIBUTION),
            )
          } else {
            null
          },
      )
  }
}

object GameCalendar {
  private val MONTH_NAMES =
    listOf(
      "January",
      "February",
      "March",
      "April",
      "May",
      "June",
      "July",
      "August",
      "September",
      "October",
      "November",
      "December",
    )

  data class DateAdvance(
    val nextIsoDate: String,
    val enteredJanuary: Boolean,
  )

  fun formatMonthYear(isoDate: String): String {
    val parts = isoDate.split('-')
    val year = parts[0].toInt()
    val month = parts[1].toInt()
    return "${MONTH_NAMES[(month - 1).coerceIn(0, 11)]} $year"
  }

  fun advanceOneMonth(isoDate: String): DateAdvance {
    val parts = isoDate.split('-')
    val year = parts[0].toInt()
    val month = parts[1].toInt()
    val nextMonth = if (month == 12) 1 else month + 1
    val nextYear = if (month == 12) year + 1 else year
    val nextIso = "%04d-%02d-01".format(nextYear, nextMonth)
    return DateAdvance(nextIsoDate = nextIso, enteredJanuary = nextMonth == 1)
  }
}
