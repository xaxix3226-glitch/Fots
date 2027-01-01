package com.example.domain.logic

import com.example.domain.model.ACADEMY_WEEKLY_REST_ENERGY_RESTORE
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttributeBounds
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.BondStatus
import com.example.domain.model.EFFORT_DRILL_ENERGY_COST
import com.example.domain.model.EFFORT_DRILL_INJURY_RISK_PER_EXTRA_POINT
import com.example.domain.model.EFFORT_DRILL_INJURY_THRESHOLD
import com.example.domain.model.EFFORT_REST_ENERGY_RESTORE
import com.example.domain.model.EnergyBand
import com.example.domain.model.JobDefinition
import com.example.domain.model.LEAGUE_MATCH_ENERGY_COST
import com.example.domain.model.MONTHLY_ENERGY_RECOVERY
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PRO_AUTOMATIC_TEAM_TRAIN_ENERGY
import com.example.domain.model.PRO_MATCH_ENERGY_COST
import com.example.domain.model.PRO_WEEKLY_ENERGY_RECOVERY
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.PlayerBounds
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.valueOf
import kotlin.math.ceil

/**
 * Pure Kotlin helpers for the 15-effort-point planner (Prompt 14):
 * - Suitable drill groups per position
 * - Non-striker Skip (100%) drill attribute gains scaled as (points / 5)
 * - Drill injury risk (> 3 points => +1% per extra point, doubled when energy is RED)
 * - Deterministic weekly allocation across weeks 1..4
 * - Expected end-of-month energy projection for PlannerScreen
 */
object EffortPlannerEngine {

  const val NON_STRIKER_DRILL_BASE_GAIN: Double = 0.20
  const val STREET_MATCH_ENERGY_COST: Int = 10
  const val CHALLENGE_ENERGY_COST: Int = 6

  fun suitableDrillGroupsFor(position: Position): List<AttributeGroup> =
    MonthlyPlan.suitableDrillGroupsForPosition(position)

  fun defaultDrillGroupFor(position: Position, slotIndex: Int): AttributeGroup {
    val list = suitableDrillGroupsFor(position)
    return if (slotIndex == 0) list.first() else list.getOrElse(1) { list.first() }
  }

  /**
   * Scales attribute gains as `points / 5.0`. Zero points yields 0.0.
   */
  fun effortGainScale(points: Int): Double =
    if (points <= 0) 0.0 else points.toDouble() / 5.0

  /**
   * Injury risk per drill slot:
   * - 0..3 points: 0%
   * - > 3 points: +1% per point above 3, doubled when [preDrillEnergy] is RED (< 30).
   */
  fun drillInjuryChance(
    points: Int,
    preDrillEnergy: Int,
    hasIronJoints: Boolean,
  ): Double {
    if (points <= EFFORT_DRILL_INJURY_THRESHOLD) return 0.0
    val extra = points - EFFORT_DRILL_INJURY_THRESHOLD
    val redMult = if (EnergyBand.fromEnergy(preDrillEnergy) == EnergyBand.RED) 2.0 else 1.0
    val ironMult = if (hasIronJoints) MonthSimulator.IRON_JOINTS_MULTIPLIER else 1.0
    return (extra * EFFORT_DRILL_INJURY_RISK_PER_EXTRA_POINT * redMult * ironMult).coerceIn(0.0, 1.0)
  }

  /**
   * Distributes a monthly integer count [total] deterministically across Weeks 1..4
   * so the sum over weeks 1..4 equals [total].
   */
  fun countForWeek(total: Int, weekNumber: Int): Int {
    if (total <= 0) return 0
    val wk = weekNumber.coerceIn(1, 4)
    return (wk * total) / 4 - ((wk - 1) * total) / 4
  }

  /**
   * Applies one non-striker drill (using Skip = 100% grade and Level 1.0 multiplier),
   * scaled by `points / 5.0`. Returns updated attributes.
   */
  fun applyNonStrikerDrill(
    attributes: PlayerAttributes,
    group: AttributeGroup,
    points: Int,
    placeTier: AcademyTier,
    hiddenGrowthRate: Double,
    energyBand: EnergyBand,
    happiness: Int,
    save: SaveGame,
    skillById: Map<String, SpecialSkill>,
    firstTeamBonus: Boolean = false,
  ): PlayerAttributes {
    if (points <= 0) return attributes
    val effortScale = effortGainScale(points)
    val ownedSkills = save.player.specialSkills.mapNotNull { skillById[it] }
    val boosted = ownedSkills.flatMapTo(mutableSetOf()) { it.bonuses.keys }
    val happinessMult = if (happiness < 40) 0.8 else 1.0
    val mentorMult =
      if (group == AttributeGroup.MENTALITY && save.relationships.mentor?.status == BondStatus.CLOSE) 1.10 else 1.0
    val firstTeamMult = if (firstTeamBonus) 1.05 else 1.0
    val equipMult = ShopEngine.trainYourselfMultiplier(save, group)

    var updated = attributes
    for (key in AttributeKey.entries.filter { it.group == group }) {
      val cur = updated.valueOf(key) ?: continue
      if (cur.value >= AttributeBounds.MAX_VALUE) continue
      val skillMult = if (key in boosted) MonthSimulator.SPECIAL_SKILL_MULTIPLIER else 1.0
      val gain =
        NON_STRIKER_DRILL_BASE_GAIN *
          effortScale *
          MonthSimulator.placeMultiplierFor(placeTier) *
          hiddenGrowthRate *
          MonthSimulator.levelMultiplierFor(cur.value) *
          skillMult *
          energyBand.gainMultiplier *
          MonthSimulator.placeGroupLimitFor(placeTier, group) *
          happinessMult *
          mentorMult *
          firstTeamMult *
          equipMult
      updated = updated.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
    }
    return updated
  }

  /**
   * Projects expected end-of-month energy under the current [plan], used in PlannerScreen.
   * Simulates the same interleaved Rest & Drill ordering used by Monthly, Academy Weekly, and Pro engines.
   */
  fun estimateExpectedEndEnergy(
    save: SaveGame,
    plan: MonthlyPlan,
    activeJob: JobDefinition?,
    isProMode: Boolean,
    isAcademyWeeklyMode: Boolean,
  ): Int {
    val cleanPlan =
      plan.sanitizedForPosition(
        position = save.player.position,
        hasActiveJob = activeJob != null,
        age = save.player.age,
        isProMode = isProMode,
      )
    val restRestorePerPoint = EFFORT_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(save)
    val jobEnergyCost = if (!isProMode && activeJob != null) activeJob.energyPerSlot else 0
    val month = Stage7Engine.parseMonth(save.player.gameDate)
    var energy = save.player.energy

    if (isProMode) {
      val isOffSeason = month == 6 || month == 7 || (save.proCareer?.currentWeek ?: 1) == 0
      if (isOffSeason) {
        energy = (energy + MONTHLY_ENERGY_RECOVERY).coerceIn(0, PlayerBounds.MAX_METER)
        val firstRest = (cleanPlan.restPoints + 1) / 2
        val secondRest = cleanPlan.restPoints - firstRest
        energy = (energy - cleanPlan.drill1Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        energy = (energy + firstRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
        energy = (energy - cleanPlan.drill2Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        energy = (energy + secondRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
        energy = (energy - cleanPlan.informalChallengesCount * CHALLENGE_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
      } else {
        val startWeek = (save.proCareer?.currentWeek ?: 1).coerceIn(1, 4)
        val hasClub = save.proCareer?.activeClubId != null
        for (wk in startWeek..4) {
          energy = (energy + PRO_WEEKLY_ENERGY_RECOVERY).coerceIn(0, PlayerBounds.MAX_METER)
          val wkRest = countForWeek(cleanPlan.restPoints, wk)
          energy = (energy + wkRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
          if (wk == 1 && cleanPlan.drill1Points > 0) {
            energy = (energy - cleanPlan.drill1Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
          }
          if (wk == 3 && cleanPlan.drill2Points > 0) {
            energy = (energy - cleanPlan.drill2Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
          }
          val wkChal = countForWeek(cleanPlan.informalChallengesCount, wk)
          energy = (energy - wkChal * CHALLENGE_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
          if (hasClub) {
            energy = (energy - PRO_AUTOMATIC_TEAM_TRAIN_ENERGY - PRO_MATCH_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
          }
        }
      }
      return energy.coerceIn(0, PlayerBounds.MAX_METER)
    }

    if (isAcademyWeeklyMode) {
      val startWeek = save.academyWeeklyState.currentWeek.coerceIn(1, 4)
      val friRest = ACADEMY_WEEKLY_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(save)
      for (wk in startWeek..4) {
        val intensity = AcademyWeeklyEngine.coachIntensityFor(save, month, wk)
        val hasMatch =
          !save.academyWeeklyState.awaitingNextAugustLeague &&
            LeagueAndRivalsEngine.hasScheduledMatch(month, wk)
        val wkRest = countForWeek(cleanPlan.restPoints, wk)
        energy = (energy + wkRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
        if (wk == 1 && cleanPlan.drill1Points > 0) {
          energy = (energy - cleanPlan.drill1Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        }
        if (wk == 3 && cleanPlan.drill2Points > 0) {
          energy = (energy - cleanPlan.drill2Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        }
        val wkJob = countForWeek(cleanPlan.jobPoints, wk)
        energy = (energy - wkJob * jobEnergyCost).coerceIn(0, PlayerBounds.MAX_METER)
        val wkStreet = countForWeek(cleanPlan.streetMatchesCount, wk)
        energy = (energy - wkStreet * STREET_MATCH_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        val wkChal = countForWeek(cleanPlan.informalChallengesCount, wk)
        energy = (energy - wkChal * CHALLENGE_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        // Tue + Thu automatic team training + Fri club rest + Sat league match
        energy = (energy - intensity.energyCost * 2).coerceIn(0, PlayerBounds.MAX_METER)
        energy = (energy + friRest).coerceIn(0, PlayerBounds.MAX_METER)
        if (hasMatch) {
          energy = (energy - LEAGUE_MATCH_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
        }
      }
      return energy.coerceIn(0, PlayerBounds.MAX_METER)
    }

    // Monthly mode (off-season Jun/Jul or clubless): +50 recovery at start
    energy = (energy + MONTHLY_ENERGY_RECOVERY).coerceIn(0, PlayerBounds.MAX_METER)
    val firstRest = ceil(cleanPlan.restPoints / 2.0).toInt()
    val secondRest = cleanPlan.restPoints - firstRest
    energy = (energy - cleanPlan.drill1Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy + firstRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy - cleanPlan.drill2Points * EFFORT_DRILL_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy + secondRest * restRestorePerPoint).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy - cleanPlan.jobPoints * jobEnergyCost).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy - cleanPlan.streetMatchesCount * STREET_MATCH_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
    energy = (energy - cleanPlan.informalChallengesCount * CHALLENGE_ENERGY_COST).coerceIn(0, PlayerBounds.MAX_METER)
    if (save.clubId != null) {
      energy = (energy - LEAGUE_MATCH_ENERGY_COST * com.example.domain.model.LEAGUE_MATCHES_PER_MONTH).coerceIn(0, PlayerBounds.MAX_METER)
    }
    return energy.coerceIn(0, PlayerBounds.MAX_METER)
  }
}
