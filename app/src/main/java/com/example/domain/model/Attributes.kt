package com.example.domain.model

object AttributeBounds {
  const val MIN_VALUE: Int = 1
  const val MAX_VALUE: Int = 25
  const val MIN_PROGRESS: Double = 0.0
  const val MAX_PROGRESS_EXCLUSIVE: Double = 1.0
}

/**
 * Single player attribute storing a whole-number rating (1..25)
 * and hidden fractional progress toward the next point (0.0 until 1.0).
 */
data class AttributeValue(
  val value: Int,
  val progress: Double = 0.0,
) {
  init {
    require(value in AttributeBounds.MIN_VALUE..AttributeBounds.MAX_VALUE) {
      "Attribute value must be in ${AttributeBounds.MIN_VALUE}..${AttributeBounds.MAX_VALUE}, got $value"
    }
    require(progress.isFinite() && progress >= AttributeBounds.MIN_PROGRESS && progress < AttributeBounds.MAX_PROGRESS_EXCLUSIVE) {
      "Attribute progress must be in [0.0, 1.0), got $progress"
    }
  }
}

data class BallControlAttributes(
  val firstTouch: AttributeValue,
  val dribbling: AttributeValue,
  val weakFoot: AttributeValue,
  val flair: AttributeValue,
)

data class PassingAndSetPiecesAttributes(
  val passing: AttributeValue,
  val vision: AttributeValue,
  val crossing: AttributeValue,
  val corners: AttributeValue,
  val freeKicks: AttributeValue,
  val penalties: AttributeValue,
)

data class AttackingAttributes(
  val shooting: AttributeValue,
  val heading: AttributeValue,
)

data class DefendingAttributes(
  val tackling: AttributeValue,
  val marking: AttributeValue,
  val positioning: AttributeValue,
  val anticipation: AttributeValue,
)

data class SpeedAttributes(
  val pace: AttributeValue,
  val acceleration: AttributeValue,
  val agility: AttributeValue,
  val balance: AttributeValue,
)

data class PowerAndFitnessAttributes(
  val strength: AttributeValue,
  val stamina: AttributeValue,
  val jumping: AttributeValue,
  val naturalFitness: AttributeValue,
)

data class MentalityAttributes(
  val composure: AttributeValue,
  val concentration: AttributeValue,
  val decisions: AttributeValue,
  val aggression: AttributeValue,
  val workRate: AttributeValue,
  val teamwork: AttributeValue,
  val determination: AttributeValue,
  val leadership: AttributeValue,
)

data class GoalkeeperAttributes(
  val handling: AttributeValue,
  val reflexes: AttributeValue,
  val oneOnOnes: AttributeValue,
  val distribution: AttributeValue,
)

/**
 * Full attribute container.
 * [goalkeeping] must be null for outfield players and non-null for [Position.GK].
 * Intentionally contains no overall rating and no potential value.
 */
data class PlayerAttributes(
  val ballControl: BallControlAttributes,
  val passingAndSetPieces: PassingAndSetPiecesAttributes,
  val attacking: AttackingAttributes,
  val defending: DefendingAttributes,
  val speed: SpeedAttributes,
  val powerAndFitness: PowerAndFitnessAttributes,
  val mentality: MentalityAttributes,
  val goalkeeping: GoalkeeperAttributes? = null,
)
