package com.example.domain.logic

import com.example.domain.model.AttributeKey
import com.example.domain.model.HalfTimeChoice

/** The S in M = B × A × D × S: score, time left and mentality. */
data class MatchSituation(
  val goalDifference: Int = 0,
  val secondHalf: Boolean = false,
  val tactic: HalfTimeChoice? = null,
) {
  val scoreFactor: Double
    get() =
      when {
        goalDifference < 0 -> 1.15
        goalDifference == 0 -> 1.00
        goalDifference == 1 -> 0.95
        else -> 0.90
      }

  val timeFactor: Double
    get() = if (secondHalf) 1.05 else 1.00

  val tacticFactor: Double
    get() =
      when (tactic) {
        HalfTimeChoice.TAKE_RISKS -> 1.10
        HalfTimeChoice.PLAY_SAFE -> 0.90
        HalfTimeChoice.WORK_HARDER, null -> 1.00
      }

  val multiplier: Double
    get() = scoreFactor * timeFactor * tacticFactor

  companion object {
    val KICK_OFF = MatchSituation()
  }
}

/** Things that move your match rating. Repeating a small one is worth less each time. */
enum class MatchAction(val base: Double, val fadesWithRepeats: Boolean = false) {
  GOAL(1.0),
  ASSIST(0.8),
  BIG_CHANCE_CREATED(0.4, true),
  KEY_PASS(0.3, true),
  TACKLE(0.2, true),
  INTERCEPTION(0.2, true),
  DRIBBLE(0.15, true),
  MISSED_BIG_CHANCE(-0.4),
  POSSESSION_LOST(-0.1),
  ERROR_LEADING_TO_GOAL(-1.0);

  fun points(timesBefore: Int): Double =
    if (fadesWithRepeats) base * (1.0 - 0.25 * timesBefore).coerceAtLeast(0.25) else base

  companion object {
    /** [kind] is PASS, CARRY, SHOOT or STOP. Returns null when nothing rating-worthy happened. */
    fun of(
      kind: String,
      succeeded: Boolean,
      isBig: Boolean,
      attacking: Boolean,
      attribute: AttributeKey,
      createsChance: Boolean,
    ): MatchAction? =
      if (!succeeded) {
        when {
          !isBig -> POSSESSION_LOST
          attacking -> MISSED_BIG_CHANCE
          else -> ERROR_LEADING_TO_GOAL
        }
      } else if (isBig && attacking) {
        if (kind == "PASS") ASSIST else GOAL
      } else {
        when (kind) {
          "STOP" -> if (attribute == AttributeKey.TACKLING) TACKLE else INTERCEPTION
          "PASS" -> if (createsChance) BIG_CHANCE_CREATED else KEY_PASS
          "CARRY" -> DRIBBLE
          else -> null
        }
      }
  }
}
