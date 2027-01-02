package com.example.domain.logic

import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubPlayer
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.valueOf
import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 11 distinct formation styles used across clubs. Every club deterministically gets one ID.
 */
enum class FormationStyle(
  val id: String,
  val displayName: String,
  val slots: List<Position>,
) {
  F_433(
    id = "4-3-3",
    displayName = "4-3-3",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CDM, Position.CM, Position.CM, Position.LW, Position.ST, Position.RW,
    ),
  ),
  F_4231(
    id = "4-2-3-1",
    displayName = "4-2-3-1",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CDM, Position.CDM, Position.LW, Position.CAM, Position.RW, Position.ST,
    ),
  ),
  F_442(
    id = "4-4-2",
    displayName = "4-4-2",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.LM, Position.CM, Position.CM, Position.RM, Position.ST, Position.ST,
    ),
  ),
  F_442_DIAMOND(
    id = "4-4-2-diamond",
    displayName = "4-4-2 Diamond",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CDM, Position.CM, Position.CM, Position.CAM, Position.ST, Position.ST,
    ),
  ),
  F_4141(
    id = "4-1-4-1",
    displayName = "4-1-4-1",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CDM, Position.LM, Position.CM, Position.CM, Position.RM, Position.ST,
    ),
  ),
  F_4321(
    id = "4-3-2-1",
    displayName = "4-3-2-1",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CM, Position.CM, Position.CM, Position.CAM, Position.CAM, Position.ST,
    ),
  ),
  F_4222(
    id = "4-2-2-2",
    displayName = "4-2-2-2",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.RB,
      Position.CDM, Position.CM, Position.CAM, Position.CAM, Position.ST, Position.ST,
    ),
  ),
  F_352(
    id = "3-5-2",
    displayName = "3-5-2",
    slots = listOf(
      Position.GK, Position.CB, Position.CB, Position.CB,
      Position.LM, Position.CDM, Position.CM, Position.CAM, Position.RM,
      Position.ST, Position.ST,
    ),
  ),
  F_343(
    id = "3-4-3",
    displayName = "3-4-3",
    slots = listOf(
      Position.GK, Position.CB, Position.CB, Position.CB,
      Position.LM, Position.CM, Position.CM, Position.RM,
      Position.LW, Position.ST, Position.RW,
    ),
  ),
  F_532(
    id = "5-3-2",
    displayName = "5-3-2",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.CB, Position.RB,
      Position.CM, Position.CM, Position.CM, Position.ST, Position.ST,
    ),
  ),
  F_541(
    id = "5-4-1",
    displayName = "5-4-1",
    slots = listOf(
      Position.GK, Position.LB, Position.CB, Position.CB, Position.CB, Position.RB,
      Position.LM, Position.CM, Position.CM, Position.RM, Position.ST,
    ),
  );

  companion object {
    fun fromId(id: String?): FormationStyle =
      entries.firstOrNull { it.id == id } ?: F_433

    fun forClub(clubId: String): FormationStyle {
      if (clubId.isBlank()) return F_433
      val idx = (clubId.hashCode() and 0x7FFFFFFF) % entries.size
      return entries[idx]
    }
  }
}

/**
 * Deterministic team colours matching ClubBadges.kt shields, reused on match bars.
 */
object TeamColorsCatalog {
  val FILLS: IntArray = intArrayOf(
    0xFF1D4ED8.toInt(),
    0xFFB91C1C.toInt(),
    0xFF15803D.toInt(),
    0xFF6D28D9.toInt(),
    0xFF0F766E.toInt(),
    0xFFC2410C.toInt(),
    0xFF1F2937.toInt(),
    0xFF9D174D.toInt(),
  )
  val TRIMS: IntArray = intArrayOf(
    0xFFFFFFFF.toInt(),
    0xFFFACC15.toInt(),
    0xFF7DD3FC.toInt(),
    0xFFFDBA74.toInt(),
    0xFFA7F3D0.toInt(),
  )

  fun colorsFor(clubName: String): Pair<Long, Long> {
    val seed = clubName.ifBlank { "Team" }.hashCode() and 0x7FFFFFFF
    val primary = FILLS[seed % FILLS.size].toLong() and 0xFFFFFFFFL
    val secondary = TRIMS[(seed / FILLS.size) % TRIMS.size].toLong() and 0xFFFFFFFFL
    return primary to secondary
  }
}

@JsonClass(generateAdapter = true)
data class MatchLineupPlayer(
  val id: String,
  val name: String,
  val position: Position,
  val slotPosition: Position,
  val age: Int,
  val heightCm: Int,
  val attackScore: Double,
  val defenceScore: Double,
  val involvementWeight: Double,
  val assistWeight: Double,
  val stamina: Int = 10,
  val isUser: Boolean = false,
  val onPitch: Boolean = true,
  val isBench: Boolean = false,
  val subbedOff: Boolean = false,
  val redCarded: Boolean = false,
  val injured: Boolean = false,
  val goals: Int = 0,
  val assists: Int = 0,
  val minutesPlayed: Int = 0,
)

data class TeamMatchRatings(
  val attack: Double,
  val defence: Double,
  val defenderQuality: Double,
  val gkQuality: Double,
)

data class FullFixtureSimResult(
  val homeGoals: Int,
  val awayGoals: Int,
  val homeScorers: List<String>,
  val homeAssisters: List<String>,
  val awayScorers: List<String>,
  val awayAssisters: List<String>,
  val playerLines: List<MatchPlayerStatLine>,
  val homeSubLogs: List<Pair<Int, String>>,
  val awaySubLogs: List<Pair<Int, String>>,
)

/**
 * Pure Kotlin match strength & simulation engine implementing Prompts 4 & 5:
 * - Position-weighted player attack & defence scores (1..20 scale, never exposed in UI)
 * - Hidden keeper height modifier (+0.1/cm above 188, -0.1/cm below 188, max ±1)
 * - Starting 11 only team ratings with balanced CM/LM/RM, CDM defensive mid, CAM/Wingers attack
 * - Dynamic recalculation after every substitution or injury
 * - Expected goals = base * 1.15^(attack - oppDefence) * formMod * fatigueMod
 * - Chances = xG / 0.12; attacker vs defender & GK conversion clamped 3%..30%
 */
object MatchStrengthEngine {
  const val BASE_XG_HOME: Double = 1.5
  const val BASE_XG_AWAY: Double = 1.2
  const val BASE_XG_NEUTRAL: Double = 1.35
  const val XG_STRENGTH_FACTOR: Double = 1.15
  const val XG_PER_CHANCE: Double = 0.12
  const val BASE_CONVERSION: Double = 0.12
  const val MIN_CONVERSION: Double = 0.03
  const val MAX_CONVERSION: Double = 0.30
  const val DEFAULT_KEEPER_BASELINE: Double = 12.0
  const val IDEAL_KEEPER_HEIGHT_CM: Int = 188
  const val MAX_KEEPER_HEIGHT_BONUS: Double = 1.0
  const val FORM_MOD_LIMIT: Double = 0.07
  const val TIRED_XG_MULTIPLIER: Double = 0.95

  /** Default deterministic height in cm when a legacy entity/player has heightCm <= 0. */
  fun defaultHeightCm(position: Position, seedKey: String): Int {
    val h = (seedKey.hashCode() and 0x7FFFFFFF)
    val spread = (h % 13) - 6 + ((h / 13) % 11) - 5 // -11..+11 triangular around 0
    return if (position.isGoalkeeper) {
      (IDEAL_KEEPER_HEIGHT_CM + spread).coerceIn(176, 203)
    } else {
      (180 + spread).coerceIn(168, 195)
    }
  }

  /** Rolls hidden physical height in cm on player generation. */
  fun rollHeightCm(position: Position, rng: Random): Int {
    val spread = rng.nextInt(-6, 7) + rng.nextInt(-5, 6)
    return if (position.isGoalkeeper) {
      (IDEAL_KEEPER_HEIGHT_CM + spread).coerceIn(176, 203)
    } else {
      (180 + spread).coerceIn(168, 195)
    }
  }

  fun keeperHeightBonus(heightCm: Int, seedKey: String = ""): Double {
    val resolved = if (heightCm > 0) heightCm else defaultHeightCm(Position.GK, seedKey)
    return ((resolved - IDEAL_KEEPER_HEIGHT_CM) * 0.1).coerceIn(-MAX_KEEPER_HEIGHT_BONUS, MAX_KEEPER_HEIGHT_BONUS)
  }

  /**
   * Computes a player's internal (attackScore, defenceScore) on the 1..20 scale
   * using Prompt 5 exact weighted averages (including hidden GK height).
   */
  fun playerScores(
    position: Position,
    attributes: PlayerAttributes,
    heightCm: Int = 0,
    seedKey: String = "",
  ): Pair<Double, Double> {
    fun v(key: AttributeKey): Double = (attributes.valueOf(key)?.value ?: 1).coerceIn(1, 20).toDouble()

    if (position == Position.GK) {
      val gkRaw =
        if (attributes.goalkeeping != null) {
          (
            v(AttributeKey.REFLEXES) * 3.0 +
              v(AttributeKey.HANDLING) * 3.0 +
              v(AttributeKey.POSITIONING) * 2.0 +
              v(AttributeKey.ONE_ON_ONES) * 2.0 +
              v(AttributeKey.CONCENTRATION) * 1.0
            ) / 11.0
        } else {
          // Outfielder emergency keeper fallback
          ((v(AttributeKey.POSITIONING) + v(AttributeKey.ANTICIPATION) + v(AttributeKey.AGILITY)) / 3.0)
            .coerceAtMost(8.0)
        }
      val def = (gkRaw + keeperHeightBonus(heightCm, seedKey)).coerceIn(1.0, 20.0)
      return 0.0 to def
    }

    val (att, def) =
      when (position) {
        Position.CB -> {
          val a = (v(AttributeKey.HEADING) * 3.0 + v(AttributeKey.PASSING) * 1.0) / 4.0
          val d =
            (
              v(AttributeKey.TACKLING) * 3.0 +
                v(AttributeKey.MARKING) * 3.0 +
                v(AttributeKey.POSITIONING) * 3.0 +
                v(AttributeKey.HEADING) * 2.0 +
                v(AttributeKey.STRENGTH) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 2.0 +
                v(AttributeKey.JUMPING) * 1.0 +
                v(AttributeKey.PACE) * 1.0
              ) / 17.0
          a to d
        }
        Position.LB, Position.RB -> {
          val a =
            (
              v(AttributeKey.CROSSING) * 3.0 +
                v(AttributeKey.PACE) * 2.0 +
                v(AttributeKey.DRIBBLING) * 1.0 +
                v(AttributeKey.PASSING) * 1.0
              ) / 7.0
          val d =
            (
              v(AttributeKey.TACKLING) * 3.0 +
                v(AttributeKey.PACE) * 3.0 +
                v(AttributeKey.MARKING) * 2.0 +
                v(AttributeKey.POSITIONING) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 2.0 +
                v(AttributeKey.STAMINA) * 2.0
              ) / 14.0
          a to d
        }
        Position.CDM -> {
          val a =
            (
              v(AttributeKey.PASSING) * 3.0 +
                v(AttributeKey.VISION) * 2.0 +
                v(AttributeKey.DECISIONS) * 2.0 +
                v(AttributeKey.FIRST_TOUCH) * 2.0 +
                v(AttributeKey.SHOOTING) * 1.0
              ) / 10.0
          val d =
            (
              v(AttributeKey.TACKLING) * 3.0 +
                v(AttributeKey.POSITIONING) * 3.0 +
                v(AttributeKey.MARKING) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 2.0 +
                v(AttributeKey.STAMINA) * 2.0
              ) / 12.0
          a to d
        }
        Position.CM, Position.LM, Position.RM -> {
          // Balanced midfielders (user clarified CM/LM/RM do not lean attack or defence)
          val a =
            (
              v(AttributeKey.PASSING) * 3.0 +
                v(AttributeKey.VISION) * 3.0 +
                v(AttributeKey.DECISIONS) * 2.0 +
                v(AttributeKey.FIRST_TOUCH) * 2.0 +
                v(AttributeKey.SHOOTING) * 1.0
              ) / 11.0
          val d =
            (
              v(AttributeKey.TACKLING) * 2.0 +
                v(AttributeKey.POSITIONING) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 2.0 +
                v(AttributeKey.STAMINA) * 2.0
              ) / 8.0
          a to d
        }
        Position.LW, Position.RW, Position.CAM -> {
          val a =
            (
              v(AttributeKey.DRIBBLING) * 3.0 +
                v(AttributeKey.PACE) * 3.0 +
                v(AttributeKey.CROSSING) * 2.0 +
                v(AttributeKey.VISION) * 2.0 +
                v(AttributeKey.SHOOTING) * 2.0
              ) / 12.0
          val d =
            (
              v(AttributeKey.WORK_RATE) * 2.0 +
                v(AttributeKey.POSITIONING) * 1.0 +
                v(AttributeKey.TACKLING) * 1.0
              ) / 4.0
          a to d
        }
        Position.ST -> {
          val a =
            (
              v(AttributeKey.SHOOTING) * 3.0 +
                v(AttributeKey.COMPOSURE) * 3.0 +
                v(AttributeKey.PACE) * 2.0 +
                v(AttributeKey.FIRST_TOUCH) * 2.0 +
                v(AttributeKey.HEADING) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 2.0
              ) / 14.0
          val d =
            (
              v(AttributeKey.WORK_RATE) * 2.0 +
                v(AttributeKey.ANTICIPATION) * 1.0
              ) / 3.0
          a to d
        }
        Position.GK -> 0.0 to 1.0
      }

    return att.coerceIn(1.0, 20.0) to def.coerceIn(1.0, 20.0)
  }

  /**
   * Prompt 4 + user midfield clarification team-level weights:
   * - ST: 3.0 / 0.3
   * - LW, RW, CAM: 2.5 / 0.5
   * - CM, LM, RM: 1.75 / 1.75 (balanced)
   * - CDM, LB, RB: 1.0 / 2.5
   * - CB: 0.3 / 3.0
   * - GK: 0.0 / 3.5
   */
  fun teamWeights(position: Position): Pair<Double, Double> =
    when (position) {
      Position.ST -> 3.0 to 0.3
      Position.LW, Position.RW, Position.CAM -> 2.5 to 0.5
      Position.CM, Position.LM, Position.RM -> 1.75 to 1.75
      Position.CDM, Position.LB, Position.RB -> 1.0 to 2.5
      Position.CB -> 0.3 to 3.0
      Position.GK -> 0.0 to 3.5
    }

  /**
   * Calculates Starting-11 / active-on-pitch Attack, Defence, DefenderQuality, and GkQuality.
   * Only players currently on the pitch (`onPitch && !redCarded && !injured`) count.
   */
  fun teamRatings(lineup: List<MatchLineupPlayer>): TeamMatchRatings {
    val active = lineup.filter { it.onPitch && !it.redCarded && !it.injured }
    if (active.isEmpty()) {
      return TeamMatchRatings(attack = 10.0, defence = 10.0, defenderQuality = 10.0, gkQuality = 10.0)
    }

    var attNum = 0.0
    var attDen = 0.0
    var defNum = 0.0
    var defDen = 0.0

    for (p in active) {
      val (wAtt, wDef) = teamWeights(p.slotPosition)
      attNum += p.attackScore * wAtt
      attDen += wAtt
      defNum += p.defenceScore * wDef
      defDen += wDef
    }

    val attack = if (attDen > 0.0) (attNum / attDen).coerceIn(1.0, 20.0) else 10.0
    val defence = if (defDen > 0.0) (defNum / defDen).coerceIn(1.0, 20.0) else 10.0

    val defenders =
      active.filter {
        it.slotPosition == Position.CB ||
          it.slotPosition == Position.LB ||
          it.slotPosition == Position.RB ||
          it.slotPosition == Position.CDM
      }
    val defQ =
      if (defenders.isNotEmpty()) {
        val weights = defenders.map { if (it.slotPosition == Position.CB) 2.0 else 1.2 }
        val wSum = weights.sum()
        defenders.zip(weights).sumOf { (d, w) -> d.defenceScore * w } / wSum
      } else {
        defence
      }

    val gk = active.firstOrNull { it.slotPosition == Position.GK } ?: active.firstOrNull { it.position == Position.GK }
    val gkQ = gk?.defenceScore ?: (defence * 0.8).coerceIn(1.0, 20.0)

    return TeamMatchRatings(
      attack = attack,
      defence = defence,
      defenderQuality = defQ.coerceIn(1.0, 20.0),
      gkQuality = gkQ.coerceIn(1.0, 20.0),
    )
  }

  /** Synthesizes plausible attributes from an overall strength integer when only RivalPlayer or strength is known. */
  fun synthesizeAttributes(position: Position, targetStrength: Int, seedKey: String): PlayerAttributes {
    val base = targetStrength.coerceIn(1, 20)
    val posKeys = KeyAttributes.forPosition(position)
    val rng = Random(seedKey.hashCode().toLong() xor 0x51A7A77BL)

    fun attr(key: AttributeKey): AttributeValue {
      val boost = if (key in posKeys) 1 else -1
      val jitter = rng.nextInt(-1, 2)
      return AttributeValue(value = (base + boost + jitter).coerceIn(1, 20), progress = 0.0)
    }

    return PlayerAttributes(
      ballControl = BallControlAttributes(attr(AttributeKey.FIRST_TOUCH), attr(AttributeKey.DRIBBLING), attr(AttributeKey.WEAK_FOOT), attr(AttributeKey.FLAIR)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(attr(AttributeKey.PASSING), attr(AttributeKey.VISION), attr(AttributeKey.CROSSING), attr(AttributeKey.CORNERS), attr(AttributeKey.FREE_KICKS), attr(AttributeKey.PENALTIES)),
      attacking = AttackingAttributes(attr(AttributeKey.SHOOTING), attr(AttributeKey.HEADING)),
      defending = DefendingAttributes(attr(AttributeKey.TACKLING), attr(AttributeKey.MARKING), attr(AttributeKey.POSITIONING), attr(AttributeKey.ANTICIPATION)),
      speed = SpeedAttributes(attr(AttributeKey.PACE), attr(AttributeKey.ACCELERATION), attr(AttributeKey.AGILITY), attr(AttributeKey.BALANCE)),
      powerAndFitness = PowerAndSetFitnessSafe(attr(AttributeKey.STRENGTH), attr(AttributeKey.STAMINA), attr(AttributeKey.JUMPING), attr(AttributeKey.NATURAL_FITNESS)),
      mentality = MentalityAttributes(attr(AttributeKey.COMPOSURE), attr(AttributeKey.CONCENTRATION), attr(AttributeKey.DECISIONS), attr(AttributeKey.AGGRESSION), attr(AttributeKey.WORK_RATE), attr(AttributeKey.TEAMWORK), attr(AttributeKey.DETERMINATION), attr(AttributeKey.LEADERSHIP)),
      goalkeeping =
        if (position.isGoalkeeper) {
          GoalkeeperAttributes(
            attr(AttributeKey.HANDLING),
            attr(AttributeKey.REFLEXES),
            attr(AttributeKey.ONE_ON_ONES),
            attr(AttributeKey.DISTRIBUTION),
          )
        } else null,
    )
  }

  private fun PowerAndSetFitnessSafe(
    strength: AttributeValue,
    stamina: AttributeValue,
    jumping: AttributeValue,
    naturalFitness: AttributeValue,
  ): PowerAndFitnessAttributes = PowerAndFitnessAttributes(strength, stamina, jumping, naturalFitness)

  fun toMatchLineupPlayer(
    player: Player,
    slotPosition: Position = player.position,
    id: String = "user_${player.name}",
    onPitch: Boolean = true,
    isBench: Boolean = false,
  ): MatchLineupPlayer {
    val resolvedHeight = if (player.heightCm > 0) player.heightCm else defaultHeightCm(player.position, id)
    val (att, def) = playerScores(slotPosition, player.attributes, resolvedHeight, id)
    val attWithForm = att
    return MatchLineupPlayer(
      id = id,
      name = player.name,
      position = player.position,
      slotPosition = slotPosition,
      age = player.age,
      heightCm = resolvedHeight,
      attackScore = attWithForm,
      defenceScore = def,
      involvementWeight = involvementWeightFor(slotPosition, att, player.attributes.mentality.offTheBallOrWorkRate()),
      assistWeight = assistWeightFor(slotPosition, att, player.attributes.passingAndSetPieces.passing.value.coerceIn(1, 20).toDouble()),
      stamina = player.attributes.powerAndFitness.stamina.value.coerceIn(1, 20),
      isUser = true,
      onPitch = onPitch,
      isBench = isBench,
    )
  }

  fun toMatchLineupPlayer(
    clubPlayer: ClubPlayer,
    slotPosition: Position = clubPlayer.position,
    onPitch: Boolean = true,
    isBench: Boolean = false,
  ): MatchLineupPlayer {
    val resolvedHeight =
      if (clubPlayer.heightCm > 0) clubPlayer.heightCm else defaultHeightCm(clubPlayer.position, clubPlayer.id)
    val evalPos = if (slotPosition == Position.GK && !clubPlayer.position.isGoalkeeper) clubPlayer.position else slotPosition
    val (rawAtt, rawDef) = playerScores(evalPos, clubPlayer.attributes, resolvedHeight, clubPlayer.id)
    val fitMult = positionalFitMultiplier(clubPlayer.position, slotPosition)
    val att = (rawAtt * fitMult).coerceIn(if (slotPosition == Position.GK) 0.0 else 1.0, 20.0)
    val def = (rawDef * fitMult).coerceIn(1.0, 20.0)
    return MatchLineupPlayer(
      id = clubPlayer.id,
      name = clubPlayer.name,
      position = clubPlayer.position,
      slotPosition = slotPosition,
      age = clubPlayer.age,
      heightCm = resolvedHeight,
      attackScore = att,
      defenceScore = def,
      involvementWeight = involvementWeightFor(slotPosition, att, clubPlayer.attributes.mentality.workRate.value.coerceIn(1, 20).toDouble()),
      assistWeight = assistWeightFor(slotPosition, att, clubPlayer.attributes.passingAndSetPieces.passing.value.coerceIn(1, 20).toDouble()),
      stamina = clubPlayer.attributes.powerAndFitness.stamina.value.coerceIn(1, 20),
      isUser = false,
      onPitch = onPitch,
      isBench = isBench,
    )
  }

  fun toMatchLineupPlayer(
    rival: RivalPlayer,
    slotPosition: Position = rival.position,
    onPitch: Boolean = true,
    isBench: Boolean = false,
  ): MatchLineupPlayer {
    val attrs = synthesizeAttributes(rival.position, rival.strength, rival.id)
    val resolvedHeight = defaultHeightCm(rival.position, rival.id)
    val evalPos = if (slotPosition == Position.GK && !rival.position.isGoalkeeper) rival.position else slotPosition
    val (rawAtt, rawDef) = playerScores(evalPos, attrs, resolvedHeight, rival.id)
    val fitMult = positionalFitMultiplier(rival.position, slotPosition)
    val att = (rawAtt * fitMult).coerceIn(if (slotPosition == Position.GK) 0.0 else 1.0, 20.0)
    val def = (rawDef * fitMult).coerceIn(1.0, 20.0)
    return MatchLineupPlayer(
      id = rival.id,
      name = rival.name,
      position = rival.position,
      slotPosition = slotPosition,
      age = rival.age,
      heightCm = resolvedHeight,
      attackScore = att,
      defenceScore = def,
      involvementWeight = involvementWeightFor(slotPosition, att, rival.strength.toDouble()),
      assistWeight = assistWeightFor(slotPosition, att, rival.strength.toDouble()),
      stamina = attrs.powerAndFitness.stamina.value.coerceIn(1, 20),
      isUser = rival.isUser,
      onPitch = onPitch,
      isBench = isBench,
    )
  }

  private fun MentalityAttributes.offTheBallOrWorkRate(): Double =
    workRate.value.coerceIn(1, 20).toDouble()

  private fun involvementWeightFor(slotPosition: Position, attackScore: Double, workRate: Double): Double {
    val posBase =
      when (slotPosition) {
        Position.ST -> 4.3
        Position.LW, Position.RW -> 3.6
        Position.CAM -> 3.3
        Position.CM, Position.LM, Position.RM -> 2.3
        Position.CDM -> 1.1
        Position.LB, Position.RB -> 0.90
        Position.CB -> 0.75
        Position.GK -> 0.02
      }
    // Better players are involved noticeably more, while keeping 38-46 game top scorers around 20-30
    val qualityScale = exp((attackScore - 11.0) * 0.075).coerceIn(0.65, 1.80)
    val workScale = (0.88 + workRate * 0.012).coerceIn(0.88, 1.12)
    return posBase * qualityScale * workScale
  }

  private fun assistWeightFor(slotPosition: Position, attackScore: Double, passing: Double): Double {
    val posBase =
      when (slotPosition) {
        Position.CAM -> 4.6
        Position.LW, Position.RW -> 3.8
        Position.CM, Position.LM, Position.RM -> 3.5
        Position.LB, Position.RB -> 2.3
        Position.ST -> 2.1
        Position.CDM -> 1.5
        Position.CB -> 0.6
        Position.GK -> 0.05
      }
    val qualityScale = (0.65 + (attackScore + passing) * 0.03).coerceIn(0.5, 2.2)
    return posBase * qualityScale
  }

  private fun positionalFitMultiplier(natural: Position, slot: Position): Double {
    if (natural == slot) return 1.0
    if (natural.isGoalkeeper != slot.isGoalkeeper) return 0.55
    val natGroup = positionalTier(natural)
    val slotGroup = positionalTier(slot)
    return when {
      // Similar family (e.g. CB/LB/RB or CM/CDM or LW/RW/ST/CAM)
      natGroup == slotGroup -> 0.95
      abs(natGroup - slotGroup) == 1 -> 0.88
      else -> 0.78
    }
  }

  private fun positionalTier(pos: Position): Int =
    when (pos) {
      Position.GK -> 0
      Position.CB, Position.LB, Position.RB -> 1
      Position.CDM, Position.CM, Position.LM, Position.RM -> 2
      Position.CAM, Position.LW, Position.RW -> 3
      Position.ST -> 4
    }

  /**
   * Picks Starting 11 + up to 7 bench players from [clubPlayers] using [formation].
   * If [userPlayer] is provided, guarantees user is placed in Starting 11 if [userIsStarter]
   * or on the bench if not starting.
   */
  fun selectMatchdaySquadFromClubPlayers(
    clubPlayers: List<ClubPlayer>,
    formation: FormationStyle,
    userPlayer: Player? = null,
    userIsStarter: Boolean = true,
  ): List<MatchLineupPlayer> {
    if (clubPlayers.isEmpty() && userPlayer == null) return emptyList()
    val pool = clubPlayers.toMutableList()
    val selected = MutableList<MatchLineupPlayer?>(11) { null }

    if (userPlayer != null && userIsStarter) {
      val exactSlotIdx = formation.slots.indexOfFirst { it == userPlayer.position }
      val fallbackIdx =
        if (exactSlotIdx >= 0) exactSlotIdx
        else formation.slots.indices.filter { it != 0 || userPlayer.position.isGoalkeeper }
          .maxByOrNull { positionalFitMultiplier(userPlayer.position, formation.slots[it]) } ?: 10
      selected[fallbackIdx] =
        toMatchLineupPlayer(
          player = userPlayer,
          slotPosition = formation.slots[fallbackIdx],
          onPitch = true,
          isBench = false,
        )
      pool.removeAll { it.name.equals(userPlayer.name, ignoreCase = true) }
    } else if (userPlayer != null) {
      pool.removeAll { it.name.equals(userPlayer.name, ignoreCase = true) }
    }

    // Fill GK slot first, then best-fit remaining 10 outfield slots
    for (slotIdx in formation.slots.indices) {
      if (selected[slotIdx] != null) continue
      val slotPos = formation.slots[slotIdx]
      if (pool.isEmpty()) break
      val bestIdx =
        pool.indices.maxByOrNull { i ->
          val cp = pool[i]
          val (att, def) = playerScores(cp.position, cp.attributes, cp.heightCm, cp.id)
          val fit = positionalFitMultiplier(cp.position, slotPos)
          val overallProxy =
            when (slotPos) {
              Position.GK -> if (cp.position.isGoalkeeper) def * 2.0 else def * 0.4
              Position.CB, Position.LB, Position.RB, Position.CDM -> (def * 0.72 + att * 0.28) * fit
              Position.CM, Position.LM, Position.RM -> (att * 0.5 + def * 0.5) * fit
              Position.CAM, Position.LW, Position.RW, Position.ST -> (att * 0.78 + def * 0.22) * fit
            }
          overallProxy
        } ?: break
      val picked = pool.removeAt(bestIdx)
      selected[slotIdx] = toMatchLineupPlayer(picked, slotPosition = slotPos, onPitch = true, isBench = false)
    }

    val starters = selected.filterNotNull().toMutableList()
    val bench = mutableListOf<MatchLineupPlayer>()
    if (userPlayer != null && !userIsStarter) {
      bench.add(
        toMatchLineupPlayer(
          player = userPlayer,
          slotPosition = userPlayer.position,
          onPitch = false,
          isBench = true,
        )
      )
    }
    pool.take(7 - bench.size).forEach { cp ->
      bench.add(toMatchLineupPlayer(cp, slotPosition = cp.position, onPitch = false, isBench = true))
    }
    return starters + bench
  }

  /**
   * Picks Starting 11 + up to 7 bench players from [rivals] (e.g. Tournament or legacy RivalPlayer squads).
   */
  fun selectMatchdaySquadFromRivals(
    rivals: List<RivalPlayer>,
    formation: FormationStyle,
    userPlayer: Player? = null,
    userIsStarter: Boolean = true,
    fallbackTargetStrength: Int = 10,
    age: Int = 22,
    teamId: String = "team",
  ): List<MatchLineupPlayer> {
    val nonUserPool = rivals.filterNot { it.isUser }.toMutableList()
    val neededNonUserStarters = if (userPlayer != null && userIsStarter) 10 else 11
    // Only synthesize missing slots when pool cannot even field the starting 11.
    if (nonUserPool.size < neededNonUserStarters) {
      val needed = formation.slots
      needed.forEachIndexed { idx, pos ->
        if (nonUserPool.size >= neededNonUserStarters) return@forEachIndexed
        nonUserPool.add(
          RivalPlayer(
            id = "${teamId}_syn_${idx}_${pos.name}",
            name = "Reserve ${idx + 1}",
            teamId = teamId,
            position = pos,
            age = age,
            strength = fallbackTargetStrength.coerceIn(1, 20),
          )
        )
      }
    }

    val selected = MutableList<MatchLineupPlayer?>(11) { null }
    if (userPlayer != null && userIsStarter) {
      val exactSlotIdx = formation.slots.indexOfFirst { it == userPlayer.position }
      val fallbackIdx =
        if (exactSlotIdx >= 0) exactSlotIdx
        else formation.slots.indices.filter { it != 0 || userPlayer.position.isGoalkeeper }
          .maxByOrNull { positionalFitMultiplier(userPlayer.position, formation.slots[it]) } ?: 10
      selected[fallbackIdx] =
        toMatchLineupPlayer(
          player = userPlayer,
          slotPosition = formation.slots[fallbackIdx],
          onPitch = true,
          isBench = false,
        )
      nonUserPool.removeAll { it.name.equals(userPlayer.name, ignoreCase = true) }
    } else if (userPlayer != null) {
      nonUserPool.removeAll { it.name.equals(userPlayer.name, ignoreCase = true) }
    }

    for (slotIdx in formation.slots.indices) {
      if (selected[slotIdx] != null) continue
      val slotPos = formation.slots[slotIdx]
      if (nonUserPool.isEmpty()) break
      val bestIdx =
        nonUserPool.indices.maxByOrNull { i ->
          val rp = nonUserPool[i]
          val fit = positionalFitMultiplier(rp.position, slotPos)
          val gkBonus = if (slotPos == Position.GK && !rp.position.isGoalkeeper) 0.4 else 1.0
          rp.strength * fit * gkBonus
        } ?: break
      val picked = nonUserPool.removeAt(bestIdx)
      selected[slotIdx] = toMatchLineupPlayer(picked, slotPosition = slotPos, onPitch = true, isBench = false)
    }

    val starters = selected.filterNotNull()
    val bench = mutableListOf<MatchLineupPlayer>()
    if (userPlayer != null && !userIsStarter) {
      bench.add(toMatchLineupPlayer(userPlayer, slotPosition = userPlayer.position, onPitch = false, isBench = true))
    }
    nonUserPool.take(7 - bench.size).forEach { rp ->
      bench.add(toMatchLineupPlayer(rp, slotPosition = rp.position, onPitch = false, isBench = true))
    }
    return starters + bench
  }

  /** Computes Expected Goals per team using Prompt 4 formula: base * 1.15^(attack - oppDefence) * form * fatigue. */
  fun computeTeamXg(
    teamAttack: Double,
    oppDefence: Double,
    isHome: Boolean?,
    formModifier: Double = 0.0,
    isTired: Boolean = false,
  ): Double {
    val base =
      when (isHome) {
        true -> BASE_XG_HOME
        false -> BASE_XG_AWAY
        null -> BASE_XG_NEUTRAL
      }
    val diff = (teamAttack - oppDefence).coerceIn(-12.0, 12.0)
    val clampedForm = 1.0 + formModifier.coerceIn(-FORM_MOD_LIMIT, FORM_MOD_LIMIT)
    val fatigueMult = if (isTired) TIRED_XG_MULTIPLIER else 1.0
    return (base * XG_STRENGTH_FACTOR.pow(diff) * clampedForm * fatigueMult).coerceIn(0.15, 6.5)
  }

  /** Prompt 4 form modifier mapping (up to ±7%). */
  fun formModifier(form: FormLevel): Double =
    when (form) {
      FormLevel.POOR -> -0.07
      FormLevel.AVERAGE -> 0.0
      FormLevel.GOOD -> 0.04
      FormLevel.EXCELLENT -> 0.07
    }

  /** Computes chance conversion probability: 12% + 2%*(att - def) ± 1%*(gk - keeperBaseline), clamped 3%..30%. */
  fun chanceConversionRate(
    attackerAttack: Double,
    defenderDefence: Double,
    keeperDefence: Double,
    keeperBaseline: Double = DEFAULT_KEEPER_BASELINE,
  ): Double {
    val raw =
      BASE_CONVERSION +
        0.02 * (attackerAttack - defenderDefence) -
        0.01 * (keeperDefence - keeperBaseline)
    return raw.coerceIn(MIN_CONVERSION, MAX_CONVERSION)
  }

  fun drawPoisson(lambda: Double, rng: Random): Int {
    if (lambda <= 0.0) return 0
    val l = exp(-lambda)
    var k = 0
    var p = 1.0
    do {
      k++
      p *= rng.nextDouble()
    } while (p > l && k < 100)
    return (k - 1).coerceAtLeast(0)
  }

  fun pickChanceAttacker(
    activeOnPitch: List<MatchLineupPlayer>,
    rng: Random,
    excludeUser: Boolean = false,
  ): MatchLineupPlayer? {
    val outfieldAll =
      activeOnPitch.filter {
        it.onPitch && !it.redCarded && !it.injured &&
          it.slotPosition != Position.GK && (!excludeUser || !it.isUser)
      }
    if (outfieldAll.isEmpty()) return null
    val realOutfield = outfieldAll.filterNot { it.id.contains("_syn_") }
    val outfield = if (realOutfield.isNotEmpty()) realOutfield else outfieldAll
    val total = outfield.sumOf { it.involvementWeight.coerceAtLeast(0.01) }
    var roll = rng.nextDouble() * total
    for (p in outfield) {
      roll -= p.involvementWeight.coerceAtLeast(0.01)
      if (roll <= 0.0) return p
    }
    return outfield.last()
  }

  fun pickDefenderForChance(
    oppActiveOnPitch: List<MatchLineupPlayer>,
    rng: Random,
  ): MatchLineupPlayer? {
    val defenders =
      oppActiveOnPitch.filter {
        it.onPitch && !it.redCarded && !it.injured && it.slotPosition != Position.GK
      }
    if (defenders.isEmpty()) return null
    val weights =
      defenders.map {
        when (it.slotPosition) {
          Position.CB -> 2.6
          Position.LB, Position.RB -> 2.3
          Position.CDM -> 2.1
          Position.CM, Position.LM, Position.RM -> 1.8
          Position.CAM, Position.LW, Position.RW, Position.ST -> 0.5
          Position.GK -> 0.0
        }
      }
    val total = weights.sum()
    if (total <= 0.0) return defenders.first()
    var roll = rng.nextDouble() * total
    for (i in defenders.indices) {
      roll -= weights[i]
      if (roll <= 0.0) return defenders[i]
    }
    return defenders.last()
  }

  /** Computes the competition-average starting keeper defence score so league goal rates stay near 2.7/match across tiers/ages. */
  fun leagueStarterKeeperBaseline(
    rostersByClub: Map<String, List<ClubPlayer>>,
    formationForClub: (String) -> FormationStyle = { FormationStyle.forClub(it) },
  ): Double {
    val starterGks =
      rostersByClub.mapNotNull { (clubId, squad) ->
        val lineup = selectMatchdaySquadFromClubPlayers(squad, formationForClub(clubId))
        lineup.firstOrNull { it.onPitch && it.slotPosition == Position.GK }?.defenceScore
      }
    return if (starterGks.isEmpty()) DEFAULT_KEEPER_BASELINE else starterGks.average()
  }

  fun leagueStarterKeeperBaselineFromRivals(
    playersByClub: Map<String, List<RivalPlayer>>,
    formationForClub: (String) -> FormationStyle = { FormationStyle.forClub(it) },
  ): Double {
    val starterGks =
      playersByClub.mapNotNull { (clubId, squad) ->
        if (squad.isEmpty()) return@mapNotNull null
        val lineup =
          selectMatchdaySquadFromRivals(
            rivals = squad,
            formation = formationForClub(clubId),
            fallbackTargetStrength = squad.map { it.strength }.average().roundToInt(),
            teamId = clubId,
          )
        lineup.firstOrNull { it.onPitch && it.slotPosition == Position.GK }?.defenceScore
      }
    return if (starterGks.isEmpty()) DEFAULT_KEEPER_BASELINE else starterGks.average()
  }

  fun pickAssister(
    activeOnPitch: List<MatchLineupPlayer>,
    scorerId: String,
    rng: Random,
    excludeUser: Boolean = false,
  ): MatchLineupPlayer? {
    val candidatesAll =
      activeOnPitch.filter {
        it.onPitch && !it.redCarded && !it.injured && it.id != scorerId && (!excludeUser || !it.isUser)
      }
    val realCandidates = candidatesAll.filterNot { it.id.contains("_syn_") }
    val candidates = if (realCandidates.isNotEmpty()) realCandidates else candidatesAll
    if (candidates.isEmpty() || rng.nextDouble() >= 0.78) return null
    val total = candidates.sumOf { it.assistWeight.coerceAtLeast(0.01) }
    var roll = rng.nextDouble() * total
    for (p in candidates) {
      roll -= p.assistWeight.coerceAtLeast(0.01)
      if (roll <= 0.0) return p
    }
    return candidates.last()
  }

  /**
   * Executes an AI substitution (replacing one non-user active outfielder with a matching/best bench player)
   * or AI injury replacement, returning the updated lineup plus a human-readable sub log description.
   */
  fun executeAiSubstitution(
    lineup: List<MatchLineupPlayer>,
    isInjury: Boolean,
    rng: Random,
  ): Pair<List<MatchLineupPlayer>, String?> {
    val active =
      lineup.mapIndexedNotNull { idx, p ->
        if (p.onPitch && !p.isUser && !p.redCarded && !p.injured && (isInjury || p.slotPosition != Position.GK)) {
          idx to p
        } else null
      }
    val bench =
      lineup.mapIndexedNotNull { idx, p ->
        if (!p.onPitch && p.isBench && !p.isUser && !p.subbedOff && !p.injured && !p.redCarded) {
          idx to p
        } else null
      }
    if (active.isEmpty() || bench.isEmpty()) return lineup to null

    // Prefer tiring/weaker non-user outfielders (or matching GK if injured GK)
    val (outIdx, outPlayer) =
      if (isInjury) {
        active[rng.nextInt(active.size)]
      } else {
        active.minByOrNull { (_, p) -> p.stamina + rng.nextInt(0, 6) } ?: active.first()
      }

    val (inIdx, inPlayer) =
      if (outPlayer.slotPosition == Position.GK) {
        bench.firstOrNull { (_, b) -> b.position.isGoalkeeper } ?: bench.first()
      } else {
        val outfieldBench = bench.filter { (_, b) -> !b.position.isGoalkeeper }
        if (outfieldBench.isEmpty()) return lineup to null
        outfieldBench.maxByOrNull { (_, b) ->
          positionalFitMultiplier(b.position, outPlayer.slotPosition) * 10.0 + b.attackScore + b.defenceScore
        } ?: outfieldBench.first()
      }

    val updated = lineup.toMutableList()
    updated[outIdx] = outPlayer.copy(onPitch = false, subbedOff = true, injured = isInjury)
    val fitMult = positionalFitMultiplier(inPlayer.position, outPlayer.slotPosition)
    val adjAttack =
      if (outPlayer.slotPosition == Position.GK) 0.0
      else (inPlayer.attackScore * fitMult).coerceIn(1.0, 20.0)
    val adjDef = (inPlayer.defenceScore * fitMult).coerceIn(1.0, 20.0)
    updated[inIdx] =
      inPlayer.copy(
        onPitch = true,
        isBench = false,
        slotPosition = outPlayer.slotPosition,
        attackScore = adjAttack,
        defenceScore = adjDef,
      )
    val tag = if (isInjury) "${inPlayer.name} replaces injured ${outPlayer.name}" else "${inPlayer.name} on for ${outPlayer.name}"
    return updated to tag
  }

  /**
   * Simulates a full 90-minute match between two lineups using Starting 11 ratings,
   * segment-by-segment AI substitutions (recalculating Attack/Defence after every sub or injury),
   * xG = base * 1.15^(att - oppDef) * form * fatigue, chances = xG / 0.12,
   * and attacker vs defender + keeper conversion (clamped 3%..30%).
   */
  fun simulateFullMatch(
    homeClubId: String,
    awayClubId: String,
    initialHomeLineup: List<MatchLineupPlayer>,
    initialAwayLineup: List<MatchLineupPlayer>,
    rng: Random,
    isNeutralVenue: Boolean = false,
    homeFormMod: Double = 0.0,
    awayFormMod: Double = 0.0,
    homeTired: Boolean = false,
    awayTired: Boolean = false,
    keeperBaseline: Double = DEFAULT_KEEPER_BASELINE,
    maxSubs: Int = 5,
    userStatLine: MatchPlayerStatLine? = null,
    userIsHome: Boolean = true,
  ): FullFixtureSimResult {
    var homeLineup = initialHomeLineup.toMutableList()
    var awayLineup = initialAwayLineup.toMutableList()
    val minuteBuckets = listOf(0..29, 30..59, 60..74, 75..89)
    val segmentWeights = listOf(0.32, 0.34, 0.17, 0.17)

    var homeGoals = 0
    var awayGoals = 0
    val homeScorers = mutableListOf<String>()
    val homeAssisters = mutableListOf<String>()
    val awayScorers = mutableListOf<String>()
    val awayAssisters = mutableListOf<String>()
    val homeSubLogs = mutableListOf<Pair<Int, String>>()
    val awaySubLogs = mutableListOf<Pair<Int, String>>()
    var homeSubsUsed = 0
    var awaySubsUsed = 0
    val goalsByPlayer = mutableMapOf<String, Int>()
    val assistsByPlayer = mutableMapOf<String, Int>()
    val minutesPlayedMap = mutableMapOf<String, Int>()
    val startedIds =
      (homeLineup.filter { it.onPitch }.map { it.id } + awayLineup.filter { it.onPitch }.map { it.id }).toSet()

    for (segIdx in minuteBuckets.indices) {
      val range = minuteBuckets[segIdx]
      val segDuration = range.last - range.first + 1
      // Credit minutes for active players
      homeLineup.filter { it.onPitch && !it.redCarded && !it.injured }.forEach {
        minutesPlayedMap[it.id] = (minutesPlayedMap[it.id] ?: 0) + segDuration
      }
      awayLineup.filter { it.onPitch && !it.redCarded && !it.injured }.forEach {
        minutesPlayedMap[it.id] = (minutesPlayedMap[it.id] ?: 0) + segDuration
      }

      // Dynamic recalculation from active 11 before every segment (after any subs/injuries)
      val hRatings = teamRatings(homeLineup)
      val aRatings = teamRatings(awayLineup)

      val homeSegXg =
        computeTeamXg(
          teamAttack = hRatings.attack,
          oppDefence = aRatings.defence,
          isHome = if (isNeutralVenue) null else true,
          formModifier = homeFormMod,
          isTired = homeTired,
        ) * segmentWeights[segIdx]

      val awaySegXg =
        computeTeamXg(
          teamAttack = aRatings.attack,
          oppDefence = hRatings.defence,
          isHome = if (isNeutralVenue) null else false,
          formModifier = awayFormMod,
          isTired = awayTired,
        ) * segmentWeights[segIdx]

      val homeChances = drawPoisson(homeSegXg / XG_PER_CHANCE, rng)
      val awayChances = drawPoisson(awaySegXg / XG_PER_CHANCE, rng)

      repeat(homeChances) {
        val activeHome = homeLineup.filter { it.onPitch && !it.redCarded && !it.injured }
        val activeAway = awayLineup.filter { it.onPitch && !it.redCarded && !it.injured }
        val attacker = pickChanceAttacker(activeHome, rng) ?: return@repeat
        val defender = pickDefenderForChance(activeAway, rng)
        val defScore = defender?.defenceScore ?: aRatings.defenderQuality
        val conv = chanceConversionRate(attacker.attackScore, defScore, aRatings.gkQuality, keeperBaseline)
        if (rng.nextDouble() < conv) {
          homeGoals++
          homeScorers.add(attacker.name)
          goalsByPlayer[attacker.id] = (goalsByPlayer[attacker.id] ?: 0) + 1
          val assister = pickAssister(activeHome, attacker.id, rng)
          if (assister != null) {
            homeAssisters.add(assister.name)
            assistsByPlayer[assister.id] = (assistsByPlayer[assister.id] ?: 0) + 1
          }
        }
      }

      repeat(awayChances) {
        val activeHome = homeLineup.filter { it.onPitch && !it.redCarded && !it.injured }
        val activeAway = awayLineup.filter { it.onPitch && !it.redCarded && !it.injured }
        val attacker = pickChanceAttacker(activeAway, rng) ?: return@repeat
        val defender = pickDefenderForChance(activeHome, rng)
        val defScore = defender?.defenceScore ?: hRatings.defenderQuality
        val conv = chanceConversionRate(attacker.attackScore, defScore, hRatings.gkQuality, keeperBaseline)
        if (rng.nextDouble() < conv) {
          awayGoals++
          awayScorers.add(attacker.name)
          goalsByPlayer[attacker.id] = (goalsByPlayer[attacker.id] ?: 0) + 1
          val assister = pickAssister(activeAway, attacker.id, rng)
          if (assister != null) {
            awayAssisters.add(assister.name)
            assistsByPlayer[assister.id] = (assistsByPlayer[assister.id] ?: 0) + 1
          }
        }
      }

      // Perform AI substitutions & rare injuries after segments 1..2 (minutes ~58, ~74)
      if (segIdx in 0..2) {
        val subMin = range.last.coerceIn(25, 86)
        // Rare injury (~1.5% per segment)
        if (rng.nextDouble() < 0.015 && homeSubsUsed < maxSubs) {
          val (nextH, desc) = executeAiSubstitution(homeLineup, isInjury = true, rng = rng)
          if (desc != null) {
            homeLineup = nextH.toMutableList()
            homeSubsUsed++
            homeSubLogs.add(subMin to desc)
          }
        }
        if (rng.nextDouble() < 0.015 && awaySubsUsed < maxSubs) {
          val (nextA, desc) = executeAiSubstitution(awayLineup, isInjury = true, rng = rng)
          if (desc != null) {
            awayLineup = nextA.toMutableList()
            awaySubsUsed++
            awaySubLogs.add(subMin to desc)
          }
        }
        // Planned tactical subs in second half
        if (segIdx >= 1) {
          val hTargetSubs = if (segIdx == 1) rng.nextInt(1, 3) else rng.nextInt(1, 3)
          repeat(hTargetSubs) {
            if (homeSubsUsed < maxSubs) {
              val (nextH, desc) = executeAiSubstitution(homeLineup, isInjury = false, rng = rng)
              if (desc != null) {
                homeLineup = nextH.toMutableList()
                homeSubsUsed++
                homeSubLogs.add(subMin to desc)
              }
            }
          }
          val aTargetSubs = if (segIdx == 1) rng.nextInt(1, 3) else rng.nextInt(1, 3)
          repeat(aTargetSubs) {
            if (awaySubsUsed < maxSubs) {
              val (nextA, desc) = executeAiSubstitution(awayLineup, isInjury = false, rng = rng)
              if (desc != null) {
                awayLineup = nextA.toMutableList()
                awaySubsUsed++
                awaySubLogs.add(subMin to desc)
              }
            }
          }
        }
      }
    }

    // Override user stats cleanly if the match was user-played
    fun buildLines(lineup: List<MatchLineupPlayer>, teamId: String, gf: Int, ga: Int, isHomeSide: Boolean): List<MatchPlayerStatLine> {
      val avgStr = if (lineup.isEmpty()) 10.0 else lineup.map { (it.attackScore + it.defenceScore) / 2.0 }.average()
      return lineup.mapNotNull { p ->
        val mins = minutesPlayedMap[p.id] ?: 0
        if (p.isUser && userStatLine != null && isHomeSide == userIsHome) {
          return@mapNotNull userStatLine
        }
        if (p.isUser) {
          return@mapNotNull null
        }
        if (mins <= 0) return@mapNotNull null
        val g = goalsByPlayer[p.id] ?: 0
        val a = assistsByPlayer[p.id] ?: 0
        val isGk = p.slotPosition == Position.GK
        val isDef = p.slotPosition == Position.CB || p.slotPosition == Position.LB || p.slotPosition == Position.RB
        val tackles =
          when {
            isDef -> rng.nextInt(1, 5) + (if (p.defenceScore > avgStr + 1.0) 1 else 0)
            p.slotPosition == Position.CDM || p.slotPosition == Position.CM -> rng.nextInt(0, 4)
            isGk -> 0
            else -> rng.nextInt(0, 2)
          }
        val saves =
          if (isGk) (rng.nextInt(1, 6) + (ga / 2) + (if (p.defenceScore > avgStr) 1 else 0)).coerceAtLeast(0)
          else 0
        val rawRating =
          6.0 +
            (gf - ga) * 0.25 +
            g * 0.65 +
            a * 0.45 +
            tackles * 0.08 +
            saves * 0.12 +
            (if ((isDef || isGk) && ga == 0) 0.4 else 0.0) +
            ((p.attackScore + p.defenceScore) / 2.0 - avgStr) * 0.06 +
            (rng.nextDouble() * 1.0 - 0.5)
        val rounded = ((rawRating.coerceIn(4.0, 9.8)) * 10.0).roundToInt() / 10.0
        MatchPlayerStatLine(
          playerId = p.id,
          playerName = p.name,
          teamId = teamId,
          position = p.position,
          goals = g,
          assists = a,
          tackles = tackles,
          saves = saves,
          rating = rounded,
          started = p.id in startedIds,
          isUser = false,
        )
      }
    }

    val lines =
      buildLines(homeLineup, homeClubId, homeGoals, awayGoals, true) +
        buildLines(awayLineup, awayClubId, awayGoals, homeGoals, false)

    return FullFixtureSimResult(
      homeGoals = homeGoals,
      awayGoals = awayGoals,
      homeScorers = homeScorers,
      homeAssisters = homeAssisters,
      awayScorers = awayScorers,
      awayAssisters = awayAssisters,
      playerLines = lines,
      homeSubLogs = homeSubLogs,
      awaySubLogs = awaySubLogs,
    )
  }
}
