package com.example.domain.model

const val SCENARIO_MONTHLY_CHANCE: Double = 0.25
const val SCENARIO_FOLLOW_UP_MIN_MONTHS: Int = 3
const val SCENARIO_FOLLOW_UP_MAX_MONTHS: Int = 9
const val NEXT_MATCH_MOD_MIN: Int = -15
const val NEXT_MATCH_MOD_MAX: Int = 15

enum class ScenarioCondition {
  ANY,
  NO_CLUB,
  CLUB,
  JOB,
  SCHOOL,
}

enum class ScenarioEffectType {
  ENERGY,
  HAPPINESS,
  SCHOOL,
  REPUTATION,
  COACH_TRUST,
  HARMONY,
  SCOUT_VISIBILITY,
  MONEY,
  NEXT_MATCH_SUCCESS,
  ATTRIBUTE_PROGRESS,
  MINOR_INJURY,
  TRIAL_A,
  TRIAL_B,
  TRIAL_C,
  FOLLOW_UP,
}

data class ScenarioEffect(
  val type: ScenarioEffectType,
  val amount: Double = 0.0,
  val attribute: AttributeKey? = null,
  val followUpId: String? = null,
) {
  companion object {
    private val ATTRIBUTE_TOKEN_MAP: Map<String, AttributeKey> =
      AttributeKey.entries.associateBy { it.displayName.lowercase() } +
        AttributeKey.entries.associateBy { it.jsonKey.lowercase() }

    /**
     * Parses a compact effect token from Prompt_8_v2 (e.g. "V+8", "M-100",
     * "first touch+.4", ">f01", "injury", "trialA").
     */
    fun parse(rawToken: String): ScenarioEffect {
      val token = rawToken.trim()
      require(token.isNotEmpty()) { "Scenario effect token must not be blank" }
      if (token.startsWith(">")) {
        val followUpId = token.removePrefix(">").trim()
        require(followUpId.isNotEmpty()) { "Follow-up ID missing in '$rawToken'" }
        return ScenarioEffect(type = ScenarioEffectType.FOLLOW_UP, followUpId = followUpId)
      }
      when (token) {
        "injury" -> return ScenarioEffect(type = ScenarioEffectType.MINOR_INJURY)
        "trialA" -> return ScenarioEffect(type = ScenarioEffectType.TRIAL_A)
        "trialB" -> return ScenarioEffect(type = ScenarioEffectType.TRIAL_B)
        "trialC" -> return ScenarioEffect(type = ScenarioEffectType.TRIAL_C)
      }
      val signIndex = token.indexOfFirst { it == '+' || it == '-' }
      require(signIndex > 0) { "Unrecognized scenario effect token: '$rawToken'" }
      val key = token.substring(0, signIndex).trim()
      val deltaStr = token.substring(signIndex).trim()
      val delta = deltaStr.toDoubleOrNull()
        ?: throw IllegalArgumentException("Invalid numeric delta in scenario effect token: '$rawToken'")

      return when (key) {
        "E" -> ScenarioEffect(type = ScenarioEffectType.ENERGY, amount = delta)
        "H" -> ScenarioEffect(type = ScenarioEffectType.HAPPINESS, amount = delta)
        "S" -> ScenarioEffect(type = ScenarioEffectType.SCHOOL, amount = delta)
        "R" -> ScenarioEffect(type = ScenarioEffectType.REPUTATION, amount = delta)
        "T" -> ScenarioEffect(type = ScenarioEffectType.COACH_TRUST, amount = delta)
        "A" -> ScenarioEffect(type = ScenarioEffectType.HARMONY, amount = delta)
        "V" -> ScenarioEffect(type = ScenarioEffectType.SCOUT_VISIBILITY, amount = delta)
        "M" -> ScenarioEffect(type = ScenarioEffectType.MONEY, amount = delta)
        "F" -> ScenarioEffect(type = ScenarioEffectType.NEXT_MATCH_SUCCESS, amount = delta)
        else -> {
          val attrKey = ATTRIBUTE_TOKEN_MAP[key.lowercase()]
            ?: throw IllegalArgumentException("Unknown attribute in scenario effect token: '$rawToken'")
          ScenarioEffect(
            type = ScenarioEffectType.ATTRIBUTE_PROGRESS,
            amount = delta,
            attribute = attrKey,
          )
        }
      }
    }
  }
}

data class ScenarioOutcome(
  val percent: Int,
  val effects: List<ScenarioEffect>,
)

data class ScenarioChoice(
  val label: String,
  val outcomes: List<ScenarioOutcome>,
) {
  /**
   * Returns the maximum required money if EVERY outcome of this choice reduces money,
   * or null if at least one outcome does not cost money.
   */
  fun guaranteedMoneyCost(): Long? {
    if (outcomes.isEmpty()) return null
    var maxCost = 0L
    for (outcome in outcomes) {
      val netMoney = outcome.effects
        .filter { it.type == ScenarioEffectType.MONEY }
        .sumOf { it.amount.toLong() }
      if (netMoney >= 0L) return null
      val cost = -netMoney
      if (cost > maxCost) maxCost = cost
    }
    return if (maxCost > 0L) maxCost else null
  }
}

data class ScenarioDefinition(
  val id: String,
  val condition: ScenarioCondition,
  val situation: String,
  val isFollowUp: Boolean,
  val choices: List<ScenarioChoice>,
)

data class QueuedFollowUp(
  val scenarioId: String,
  val dueDate: String,
)

data class ActiveScenarioState(
  val scenarioId: String,
  val seed: Long,
  val chosenChoiceIndex: Int? = null,
  val chosenOutcomeIndex: Int? = null,
  val resultSummary: String? = null,
) {
  val isResolved: Boolean
    get() = chosenChoiceIndex != null && chosenOutcomeIndex != null && resultSummary != null
}
