package com.example.domain.logic

import com.example.domain.model.ActiveScenarioState
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubTier
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.NEXT_MATCH_MOD_MAX
import com.example.domain.model.NEXT_MATCH_MOD_MIN
import com.example.domain.model.Player
import com.example.domain.model.QueuedFollowUp
import com.example.domain.model.SCENARIO_FOLLOW_UP_MAX_MONTHS
import com.example.domain.model.SCENARIO_FOLLOW_UP_MIN_MONTHS
import com.example.domain.model.SCENARIO_MONTHLY_CHANCE
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SaveGame
import com.example.domain.model.ScenarioChoice
import com.example.domain.model.ScenarioCondition
import com.example.domain.model.ScenarioDefinition
import com.example.domain.model.ScenarioEffectType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.valueOf
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin Stage 8 engine for career scenarios and the follow-up queue.
 * Outcomes are rolled deterministically from [ActiveScenarioState.seed] and
 * persisted immediately before displaying so closing the app can never reroll.
 */
class Stage8Engine(
  private val scenarios: List<ScenarioDefinition>,
  private val injuryDefinitions: List<InjuryDefinition>,
  private val specialSkills: List<SpecialSkill>,
  private val stage7Engine: Stage7Engine? = null,
) {
  private val byId: Map<String, ScenarioDefinition> = scenarios.associateBy { it.id }
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }

  fun getAllScenarios(): List<ScenarioDefinition> = scenarios

  fun getScenario(id: String): ScenarioDefinition? = byId[id]

  fun isConditionMet(condition: ScenarioCondition, save: SaveGame): Boolean =
    when (condition) {
      ScenarioCondition.ANY -> true
      ScenarioCondition.NO_CLUB -> save.clubId == null
      ScenarioCondition.CLUB -> save.clubId != null
      ScenarioCondition.JOB -> save.player.age >= JOB_MIN_AGE && save.activeJobId != null
      ScenarioCondition.SCHOOL -> save.player.age < SCHOOL_END_AGE
    }

  /**
   * Returns true if [choice] is selectable for [player].
   * Rule: If every outcome of a choice costs money, disable it unless the player
   * can afford the largest cost.
   */
  fun isChoiceEnabled(choice: ScenarioChoice, player: Player): Boolean {
    val required = choice.guaranteedMoneyCost() ?: return true
    return player.money >= required
  }

  fun disabledReason(choice: ScenarioChoice, player: Player): String? =
    if (isChoiceEnabled(choice, player)) null else "Not enough money"

  /**
   * Rolls at the start of Play month before slots or league matches run.
   * - Stops completely once a pro contract is signed.
   * - Never rerolls if an activeScenario is already open or if already rolled this month.
   * - At most one scenario per month: earliest eligible due follow-up beats the 25% roll.
   * - Ineligible follow-ups stay queued until their condition is met.
   */
  fun rollScenarioForMonth(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    if (save.signedProContract != null) return save
    if (save.activeScenario != null) return save
    if (save.scenarioRolledForDate == save.player.gameDate) return save

    val seenSet = save.seenScenarioIds.toSet()
    val currentDate = save.player.gameDate

    // 1. Check due follow-ups first (earliest dueDate whose condition is met wins).
    val dueEligible =
      save.followUpQueue
        .withIndex()
        .filter { (_, entry) ->
          entry.dueDate <= currentDate &&
            entry.scenarioId !in seenSet &&
            byId[entry.scenarioId]?.let { isConditionMet(it.condition, save) } == true
        }
        .sortedBy { it.value.dueDate }
        .firstOrNull()

    if (dueEligible != null) {
      val pickedEntry = dueEligible.value
      val remainingQueue = save.followUpQueue.toMutableList().apply { removeAt(dueEligible.index) }
      return save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        followUpQueue = remainingQueue,
        seenScenarioIds = (save.seenScenarioIds + pickedEntry.scenarioId).distinct(),
        activeScenario = ActiveScenarioState(
          scenarioId = pickedEntry.scenarioId,
          seed = rng.nextLong(),
        ),
        scenarioRolledForDate = currentDate,
      )
    }

    // 2. Otherwise roll the 25% monthly chance among unseen, eligible non-follow-up scenarios.
    val rolled = rng.nextDouble() < SCENARIO_MONTHLY_CHANCE
    if (!rolled) {
      return save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        scenarioRolledForDate = currentDate,
      )
    }

    val eligible =
      scenarios.filter { def ->
        !def.isFollowUp && def.id !in seenSet && isConditionMet(def.condition, save)
      }
    if (eligible.isEmpty()) {
      return save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        scenarioRolledForDate = currentDate,
      )
    }

    val picked = eligible[rng.nextInt(eligible.size)]
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      seenScenarioIds = (save.seenScenarioIds + picked.id).distinct(),
      activeScenario = ActiveScenarioState(
        scenarioId = picked.id,
        seed = rng.nextLong(),
      ),
      scenarioRolledForDate = currentDate,
    )
  }

  /**
   * Resolves the chosen option deterministically from [ActiveScenarioState.seed],
   * applies all effects, schedules any follow-ups, and stores a plain factual summary.
   * Calling this again on an already-resolved scenario is a safe no-op (no rerolls).
   */
  fun resolveChoice(
    save: SaveGame,
    choiceIndex: Int,
    savedAtIso: String,
  ): SaveGame {
    val active = save.activeScenario ?: return save
    if (active.isResolved) return save
    val def = byId[active.scenarioId] ?: return save
    if (choiceIndex !in def.choices.indices) return save
    val choice = def.choices[choiceIndex]
    if (!isChoiceEnabled(choice, save.player)) return save

    val outcomeRng = Random(active.seed xor ((choiceIndex + 1L) * 0x9E3779B97F4A7C15UL.toLong()))
    val outcomeIndex = rollOutcomeIndex(choice, outcomeRng)
    val outcome = choice.outcomes[outcomeIndex]

    val hasClub = save.clubId != null
    var player = save.player
    var attrs = player.attributes
    var coachTrust = save.coachTrust
    var harmony = save.teammateHarmony
    var nextMatchMod = save.nextMatchSuccessMod
    var trialInvites = save.trialInvites
    val followUpQueue = save.followUpQueue.toMutableList()
    val seenSet = save.seenScenarioIds.toSet()
    val notices = save.scoutNotices.toMutableList()
    val summaryParts = mutableListOf<String>()

    for (effect in outcome.effects) {
      when (effect.type) {
        ScenarioEffectType.ENERGY -> {
          val delta = effect.amount.roundToInt()
          val updated = (player.energy + delta).coerceIn(0, 100)
          val actual = updated - player.energy
          player = player.copy(energy = updated)
          if (actual != 0) summaryParts.add("Energy ${signed(actual)}")
        }
        ScenarioEffectType.HAPPINESS -> {
          val delta = effect.amount.roundToInt()
          val updated = (player.happiness + delta).coerceIn(0, 100)
          val actual = updated - player.happiness
          player = player.copy(happiness = updated)
          if (actual != 0) summaryParts.add("Happiness ${signed(actual)}")
        }
        ScenarioEffectType.SCHOOL -> {
          val delta = effect.amount.roundToInt()
          val updated = SchoolRules.next(player.school, (player.school + delta).coerceIn(0, 100))
          val actual = updated - player.school
          player = player.copy(school = updated)
          if (actual != 0) summaryParts.add("School ${signed(actual)}")
        }
        ScenarioEffectType.REPUTATION -> {
          val delta = effect.amount.roundToInt()
          val updated = (player.reputation + delta).coerceIn(0, 100)
          val actual = updated - player.reputation
          player = player.copy(reputation = updated)
          if (actual != 0) summaryParts.add("Reputation ${signed(actual)}")
        }
        ScenarioEffectType.SCOUT_VISIBILITY -> {
          val delta = effect.amount.roundToInt()
          val updated = (player.hiddenScoutVisibility + delta).coerceIn(0, 100)
          player = player.copy(hiddenScoutVisibility = updated)
          if (delta > 0) summaryParts.add("Scout notice up")
          else if (delta < 0) summaryParts.add("Scout notice down")
        }
        ScenarioEffectType.MONEY -> {
          val delta = effect.amount.toLong()
          val updated = (player.money + delta).coerceAtLeast(0L)
          val actual = updated - player.money
          player = player.copy(money = updated)
          if (actual > 0L) summaryParts.add("+€$actual")
          else if (actual < 0L) summaryParts.add("-€${-actual}")
        }
        ScenarioEffectType.COACH_TRUST -> {
          if (hasClub) {
            val delta = effect.amount.roundToInt()
            val updated = (coachTrust + delta).coerceIn(0, 100)
            val actual = updated - coachTrust
            coachTrust = updated
            if (actual != 0) summaryParts.add("Coach trust ${signed(actual)}")
          }
        }
        ScenarioEffectType.HARMONY -> {
          if (hasClub) {
            val delta = effect.amount.roundToInt()
            val updated = (harmony + delta).coerceIn(0, 100)
            val actual = updated - harmony
            harmony = updated
            if (actual != 0) summaryParts.add("Harmony ${signed(actual)}")
          }
        }
        ScenarioEffectType.NEXT_MATCH_SUCCESS -> {
          val delta = effect.amount.roundToInt()
          val updated = (nextMatchMod + delta).coerceIn(NEXT_MATCH_MOD_MIN, NEXT_MATCH_MOD_MAX)
          val actual = updated - nextMatchMod
          nextMatchMod = updated
          if (actual != 0) summaryParts.add("Next match ${signed(actual)}%")
        }
        ScenarioEffectType.ATTRIBUTE_PROGRESS -> {
          val key = effect.attribute ?: continue
          val cur = attrs.valueOf(key) ?: continue
          val nextVal = MonthSimulator.applyPositiveProgress(cur, effect.amount)
          attrs = attrs.withAttribute(key, nextVal)
          if (nextVal.value > cur.value) {
            summaryParts.add("${key.displayName} +${nextVal.value - cur.value}")
          } else if (cur.value < 25 && effect.amount > 0.0) {
            summaryParts.add("${key.displayName} progress gained")
          }
        }
        ScenarioEffectType.MINOR_INJURY -> {
          val hasQuickHealer = hasSkillEffect(player, MonthSimulator.EFFECT_SHORTER_INJURIES)
          val injury = rollMinorInjury(hasQuickHealer, outcomeRng)
          player = player.copy(injuries = player.injuries + injury)
          summaryParts.add("Minor injury: ${injury.name} (${injury.daysRemaining} days)")
        }
        ScenarioEffectType.TRIAL_A -> {
          val invite = stage7Engine?.createScenarioTrialInvite(player, save.clubId, save.trialCooldowns, ClubTier.A, outcomeRng)
          if (invite != null) {
            trialInvites = (trialInvites + invite).distinctBy { it.clubId }
            val note = "Trial invite: ${invite.clubName} (A)."
            notices.add(note)
            summaryParts.add(note)
          }
        }
        ScenarioEffectType.TRIAL_B -> {
          val invite = stage7Engine?.createScenarioTrialInvite(player, save.clubId, save.trialCooldowns, ClubTier.B, outcomeRng)
          if (invite != null) {
            trialInvites = (trialInvites + invite).distinctBy { it.clubId }
            val note = "Trial invite: ${invite.clubName} (B)."
            notices.add(note)
            summaryParts.add(note)
          }
        }
        ScenarioEffectType.TRIAL_C -> {
          val invite = stage7Engine?.createScenarioTrialInvite(player, save.clubId, save.trialCooldowns, ClubTier.C, outcomeRng)
          if (invite != null) {
            trialInvites = (trialInvites + invite).distinctBy { it.clubId }
            val note = "Trial invite: ${invite.clubName} (C)."
            notices.add(note)
            summaryParts.add(note)
          }
        }
        ScenarioEffectType.FOLLOW_UP -> {
          val followUpId = effect.followUpId ?: continue
          if (followUpId !in seenSet && followUpQueue.none { it.scenarioId == followUpId }) {
            val delayMonths = outcomeRng.nextInt(SCENARIO_FOLLOW_UP_MIN_MONTHS, SCENARIO_FOLLOW_UP_MAX_MONTHS + 1)
            val dueDate = Stage7Engine.addMonths(player.gameDate, delayMonths)
            followUpQueue.add(QueuedFollowUp(scenarioId = followUpId, dueDate = dueDate))
          }
        }
      }
    }

    player = player.copy(attributes = attrs)
    val summary =
      if (summaryParts.isEmpty()) "Nothing changed."
      else summaryParts.joinToString(". ") + "."

    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      player = player,
      coachTrust = coachTrust,
      teammateHarmony = harmony,
      nextMatchSuccessMod = nextMatchMod,
      trialInvites = trialInvites,
      followUpQueue = followUpQueue,
      scoutNotices = notices.takeLast(12),
      activeScenario = active.copy(
        chosenChoiceIndex = choiceIndex,
        chosenOutcomeIndex = outcomeIndex,
        resultSummary = summary,
      ),
    )
  }

  /** Clears the resolved scenario so the month run can proceed. */
  fun dismissResolvedScenario(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val active = save.activeScenario ?: return save
    if (!active.isResolved) return save
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      activeScenario = null,
    )
  }

  private fun rollOutcomeIndex(choice: ScenarioChoice, rng: Random): Int {
    val roll = rng.nextInt(100)
    var cumulative = 0
    choice.outcomes.forEachIndexed { idx, outcome ->
      cumulative += outcome.percent
      if (roll < cumulative) return idx
    }
    return choice.outcomes.lastIndex
  }

  private fun rollMinorInjury(hasQuickHealer: Boolean, rng: Random): Injury {
    val rawDays = rng.nextInt(7, 31)
    val finalDays = if (hasQuickHealer) (rawDays * 0.75).roundToInt().coerceAtLeast(1) else rawDays
    val pool = injuryDefinitions.filter { it.severity == InjurySeverity.MINOR }
    val def =
      if (pool.isNotEmpty()) pool[rng.nextInt(pool.size)]
      else InjuryDefinition(id = "twisted_ankle", name = "Twisted ankle", severity = InjurySeverity.MINOR)
    return Injury(
      id = def.id,
      name = def.name,
      severity = InjurySeverity.MINOR,
      daysRemaining = finalDays,
      recurrenceCount = 0,
    )
  }

  private fun hasSkillEffect(player: Player, effectId: String): Boolean =
    player.specialSkills.any { skillById[it]?.effectId == effectId }

  private fun signed(value: Int): String = if (value > 0) "+$value" else "$value"
}
