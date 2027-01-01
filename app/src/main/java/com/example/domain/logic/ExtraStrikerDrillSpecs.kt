package com.example.domain.logic

import com.example.domain.model.AERIAL_TOTAL_CROSSES
import com.example.domain.model.AttributeBounds
import com.example.domain.model.AttributeKey
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.FIRST_TOUCH_TOTAL_BALLS
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.valueOf
import kotlin.math.min
import kotlin.random.Random

/**
 * Level specifications, attribute-widened timing helpers, and monthly gain rules
 * for Aerial, First touch, Cones, and Sprints.
 * Keeps Finishing logic untouched in StrikerDrillEngine.
 */
object ExtraStrikerDrillSpecs {

  // Base per-slot gains (first grows most) matching Finishing's balance.
  const val BASE_PRIMARY: Double = 0.22
  const val BASE_SECONDARY: Double = 0.11
  const val BASE_TERTIARY: Double = 0.09

  // Monthly caps across all drill slots in a single month (matching Finishing caps).
  const val MONTHLY_CAP_PRIMARY: Double = 0.60
  const val MONTHLY_CAP_SECONDARY: Double = 0.30
  const val MONTHLY_CAP_TERTIARY: Double = 0.25

  // Slightly higher base gains for 2-attribute drill (Sprints) while keeping Pace > Acceleration.
  const val SPRINTS_BASE_PACE: Double = 0.24
  const val SPRINTS_BASE_ACCELERATION: Double = 0.14

  data class AerialLevelSpec(
    val level: Int,
    val bandName: String,
    val speedLabel: String,
    val twistSummary: String,
    val gainMultiplier: Double,
    val totalCrosses: Int,
    val bothSides: Boolean,
    val defenderJumpsFirst: Boolean,
    val windBendsBall: Boolean,
    val curlingLateCross: Boolean,
    val flightDurationMs: Long,
    val targetLineFraction: Float, // Yellow line position on bar (0..1)
    val baseTolerance: Float, // Release tolerance around yellow line
  )

  data class FirstTouchLevelSpec(
    val level: Int,
    val bandName: String,
    val speedLabel: String,
    val twistSummary: String,
    val gainMultiplier: Double,
    val totalBalls: Int,
    val defenderCount: Int,
    val bouncingTwoTap: Boolean,
    val defendersClosing: Boolean,
    val drivenPass: Boolean,
    val passDurationMs: Long,
    val flickWindowMs: Long,
    val baseRingTolerance: Float,
  )

  data class ConesLevelSpec(
    val level: Int,
    val bandName: String,
    val speedLabel: String,
    val twistSummary: String,
    val gainMultiplier: Double,
    val circleCount: Int,
    val defenderCount: Int,
    val defendersMove: Boolean,
    val numbersFade: Boolean,
    val fadeAfterMs: Long,
    val defenderSpeed: Float,
    val timeLimitSeconds: Int,
  )

  data class SprintsLevelSpec(
    val level: Int,
    val bandName: String,
    val speedLabel: String,
    val twistSummary: String,
    val gainMultiplier: Double,
    val distanceMeters: Int,
    val rivalSpeedMps: Float,
    val waitForStartSignal: Boolean,
    val rhythmChangesMidRace: Boolean,
    val maxStumblesAllowed: Int,
    val baseRhythmToleranceMs: Long,
  )

  fun attributeBonusFraction(attributes: PlayerAttributes, type: StrikerDrillType): Float {
    val p = (attributes.valueOf(type.primaryAttribute)?.value ?: 10).toFloat()
    val s = (attributes.valueOf(type.secondaryAttribute)?.value ?: 10).toFloat()
    val t = type.tertiaryAttribute?.let { (attributes.valueOf(it)?.value ?: 10).toFloat() }
    val weighted =
      if (t != null) {
        p * 0.55f + s * 0.25f + t * 0.20f
      } else {
        p * 0.60f + s * 0.40f
      }
    return ((weighted - 1f) / (AttributeBounds.MAX_VALUE - 1f)).coerceIn(0f, 1f)
  }

  fun aerialSpecFor(level: Int): AerialLevelSpec {
    val lv = level.coerceIn(1, DRILL_MAX_LEVEL)
    val offset = (lv - 1) % 5
    return when (lv) {
      in 1..5 ->
        AerialLevelSpec(
          level = lv,
          bandName = "1-5",
          speedLabel = "Slow",
          twistSummary = "Same cross each time",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalCrosses = AERIAL_TOTAL_CROSSES,
          bothSides = false,
          defenderJumpsFirst = false,
          windBendsBall = false,
          curlingLateCross = false,
          flightDurationMs = 2300L - offset * 65L,
          targetLineFraction = 0.72f,
          baseTolerance = 0.14f - offset * 0.005f,
        )
      in 6..10 ->
        AerialLevelSpec(
          level = lv,
          bandName = "6-10",
          speedLabel = "Medium",
          twistSummary = "Crosses from both sides",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalCrosses = AERIAL_TOTAL_CROSSES,
          bothSides = true,
          defenderJumpsFirst = false,
          windBendsBall = false,
          curlingLateCross = false,
          flightDurationMs = 1980L - offset * 55L,
          targetLineFraction = 0.74f,
          baseTolerance = 0.115f - offset * 0.004f,
        )
      in 11..15 ->
        AerialLevelSpec(
          level = lv,
          bandName = "11-15",
          speedLabel = "Fast",
          twistSummary = "A defender jumps first",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalCrosses = AERIAL_TOTAL_CROSSES,
          bothSides = true,
          defenderJumpsFirst = true,
          windBendsBall = false,
          curlingLateCross = false,
          flightDurationMs = 1680L - offset * 50L,
          targetLineFraction = 0.76f,
          baseTolerance = 0.095f - offset * 0.004f,
        )
      in 16..20 ->
        AerialLevelSpec(
          level = lv,
          bandName = "16-20",
          speedLabel = "Faster",
          twistSummary = "Wind bends the ball",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalCrosses = AERIAL_TOTAL_CROSSES,
          bothSides = true,
          defenderJumpsFirst = true,
          windBendsBall = true,
          curlingLateCross = false,
          flightDurationMs = 1400L - offset * 45L,
          targetLineFraction = 0.78f,
          baseTolerance = 0.080f - offset * 0.003f,
        )
      else ->
        AerialLevelSpec(
          level = lv,
          bandName = "21-25",
          speedLabel = "Very fast",
          twistSummary = "Fast, curling, late crosses",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalCrosses = AERIAL_TOTAL_CROSSES,
          bothSides = true,
          defenderJumpsFirst = true,
          windBendsBall = true,
          curlingLateCross = true,
          flightDurationMs = 1140L - offset * 45L,
          targetLineFraction = 0.80f,
          baseTolerance = 0.068f - offset * 0.0035f,
        )
    }
  }

  fun aerialTolerance(level: Int, attributes: PlayerAttributes): Float =
    aerialSpecFor(level).baseTolerance + attributeBonusFraction(attributes, StrikerDrillType.AERIAL) * 0.030f

  fun firstTouchSpecFor(level: Int): FirstTouchLevelSpec {
    val lv = level.coerceIn(1, DRILL_MAX_LEVEL)
    val offset = (lv - 1) % 5
    return when (lv) {
      in 1..5 ->
        FirstTouchLevelSpec(
          level = lv,
          bandName = "1-5",
          speedLabel = "Slow",
          twistSummary = "Slow passes, no defender",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalBalls = FIRST_TOUCH_TOTAL_BALLS,
          defenderCount = 0,
          bouncingTwoTap = false,
          defendersClosing = false,
          drivenPass = false,
          passDurationMs = 1950L - offset * 60L,
          flickWindowMs = 1500L - offset * 40L,
          baseRingTolerance = 0.24f - offset * 0.007f,
        )
      in 6..10 ->
        FirstTouchLevelSpec(
          level = lv,
          bandName = "6-10",
          speedLabel = "Medium",
          twistSummary = "One defender",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalBalls = FIRST_TOUCH_TOTAL_BALLS,
          defenderCount = 1,
          bouncingTwoTap = false,
          defendersClosing = false,
          drivenPass = false,
          passDurationMs = 1650L - offset * 50L,
          flickWindowMs = 1280L - offset * 40L,
          baseRingTolerance = 0.20f - offset * 0.006f,
        )
      in 11..15 ->
        FirstTouchLevelSpec(
          level = lv,
          bandName = "11-15",
          speedLabel = "Fast",
          twistSummary = "Bouncing balls, two taps",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalBalls = FIRST_TOUCH_TOTAL_BALLS,
          defenderCount = 1,
          bouncingTwoTap = true,
          defendersClosing = false,
          drivenPass = false,
          passDurationMs = 1400L - offset * 45L,
          flickWindowMs = 1100L - offset * 35L,
          baseRingTolerance = 0.175f - offset * 0.006f,
        )
      in 16..20 ->
        FirstTouchLevelSpec(
          level = lv,
          bandName = "16-20",
          speedLabel = "Faster",
          twistSummary = "Two defenders closing",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalBalls = FIRST_TOUCH_TOTAL_BALLS,
          defenderCount = 2,
          bouncingTwoTap = true,
          defendersClosing = true,
          drivenPass = false,
          passDurationMs = 1180L - offset * 40L,
          flickWindowMs = 950L - offset * 30L,
          baseRingTolerance = 0.145f - offset * 0.005f,
        )
      else ->
        FirstTouchLevelSpec(
          level = lv,
          bandName = "21-25",
          speedLabel = "Very fast",
          twistSummary = "Driven passes, split-second flick",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          totalBalls = FIRST_TOUCH_TOTAL_BALLS,
          defenderCount = 2,
          bouncingTwoTap = true,
          defendersClosing = true,
          drivenPass = true,
          passDurationMs = 940L - offset * 35L,
          flickWindowMs = 760L - offset * 35L,
          baseRingTolerance = 0.12f - offset * 0.0055f,
        )
    }
  }

  fun firstTouchTolerance(level: Int, attributes: PlayerAttributes): Float =
    firstTouchSpecFor(level).baseRingTolerance +
      attributeBonusFraction(attributes, StrikerDrillType.FIRST_TOUCH) * 0.045f

  fun conesSpecFor(level: Int): ConesLevelSpec {
    val lv = level.coerceIn(1, DRILL_MAX_LEVEL)
    val offset = (lv - 1) % 5
    return when (lv) {
      in 1..5 ->
        ConesLevelSpec(
          level = lv,
          bandName = "1-5",
          speedLabel = "Slow",
          twistSummary = "5 circles, no defenders",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          circleCount = 5,
          defenderCount = 0,
          defendersMove = false,
          numbersFade = false,
          fadeAfterMs = 0L,
          defenderSpeed = 0f,
          timeLimitSeconds = 15 - offset,
        )
      in 6..10 ->
        ConesLevelSpec(
          level = lv,
          bandName = "6-10",
          speedLabel = "Medium",
          twistSummary = "7 circles, still defenders",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          circleCount = 7,
          defenderCount = if (offset < 2) 2 else 3,
          defendersMove = false,
          numbersFade = false,
          fadeAfterMs = 0L,
          defenderSpeed = 0f,
          timeLimitSeconds = 16 - offset,
        )
      in 11..15 ->
        ConesLevelSpec(
          level = lv,
          bandName = "11-15",
          speedLabel = "Fast",
          twistSummary = "Moving defenders",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          circleCount = 7,
          defenderCount = 3,
          defendersMove = true,
          numbersFade = false,
          fadeAfterMs = 0L,
          defenderSpeed = 0.55f + offset * 0.09f,
          timeLimitSeconds = 15 - offset,
        )
      in 16..20 ->
        ConesLevelSpec(
          level = lv,
          bandName = "16-20",
          speedLabel = "Faster",
          twistSummary = "Numbers fade after a glance",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          circleCount = 8,
          defenderCount = 3,
          defendersMove = true,
          numbersFade = true,
          fadeAfterMs = 2000L - offset * 180L,
          defenderSpeed = 0.85f + offset * 0.10f,
          timeLimitSeconds = 14 - offset / 2,
        )
      else ->
        ConesLevelSpec(
          level = lv,
          bandName = "21-25",
          speedLabel = "Very fast",
          twistSummary = "10 circles, fast defenders",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          circleCount = 10,
          defenderCount = 4,
          defendersMove = true,
          numbersFade = true,
          fadeAfterMs = 1500L - offset * 140L,
          defenderSpeed = 1.25f + offset * 0.14f,
          timeLimitSeconds = 13 - offset / 2,
        )
    }
  }

  fun conesTimeBonusSeconds(attributes: PlayerAttributes): Float =
    attributeBonusFraction(attributes, StrikerDrillType.CONES) * 2.0f

  fun sprintsSpecFor(level: Int): SprintsLevelSpec {
    val lv = level.coerceIn(1, DRILL_MAX_LEVEL)
    val offset = (lv - 1) % 5
    return when (lv) {
      in 1..5 ->
        SprintsLevelSpec(
          level = lv,
          bandName = "1-5",
          speedLabel = "Slow",
          twistSummary = "Short, slow rival",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          distanceMeters = 30,
          rivalSpeedMps = 4.0f + offset * 0.25f,
          waitForStartSignal = false,
          rhythmChangesMidRace = false,
          maxStumblesAllowed = 4,
          baseRhythmToleranceMs = 260L - offset * 10L,
        )
      in 6..10 ->
        SprintsLevelSpec(
          level = lv,
          bandName = "6-10",
          speedLabel = "Medium",
          twistSummary = "Longer race",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          distanceMeters = 45 + offset * 3,
          rivalSpeedMps = 5.3f + offset * 0.26f,
          waitForStartSignal = false,
          rhythmChangesMidRace = false,
          maxStumblesAllowed = 3,
          baseRhythmToleranceMs = 220L - offset * 8L,
        )
      in 11..15 ->
        SprintsLevelSpec(
          level = lv,
          bandName = "11-15",
          speedLabel = "Fast",
          twistSummary = "Wait for the start signal",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          distanceMeters = 55 + offset * 4,
          rivalSpeedMps = 6.6f + offset * 0.28f,
          waitForStartSignal = true,
          rhythmChangesMidRace = false,
          maxStumblesAllowed = 2,
          baseRhythmToleranceMs = 190L - offset * 8L,
        )
      in 16..20 ->
        SprintsLevelSpec(
          level = lv,
          bandName = "16-20",
          speedLabel = "Faster",
          twistSummary = "Rhythm changes mid-race",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          distanceMeters = 70 + offset * 4,
          rivalSpeedMps = 8.0f + offset * 0.30f,
          waitForStartSignal = true,
          rhythmChangesMidRace = true,
          maxStumblesAllowed = 1,
          baseRhythmToleranceMs = 165L - offset * 7L,
        )
      else ->
        SprintsLevelSpec(
          level = lv,
          bandName = "21-25",
          speedLabel = "Very fast",
          twistSummary = "Elite rival, no stumbles allowed",
          gainMultiplier = StrikerDrillEngine.levelGainMultiplier(lv),
          distanceMeters = 85 + offset * 4,
          rivalSpeedMps = 9.5f + offset * 0.32f,
          waitForStartSignal = true,
          rhythmChangesMidRace = true,
          maxStumblesAllowed = 0,
          baseRhythmToleranceMs = 140L - offset * 7L,
        )
    }
  }

  fun sprintsRhythmToleranceMs(level: Int, attributes: PlayerAttributes): Long =
    sprintsSpecFor(level).baseRhythmToleranceMs +
      (attributeBonusFraction(attributes, StrikerDrillType.SPRINTS) * 35f).toLong()

  /**
   * Computes normalized cone positions (0..1) spaced apart cleanly so dragging through
   * 1..N is always reachable and readable on phones.
   */
  fun generateConeNodes(count: Int, seed: Long): List<Pair<Float, Float>> {
    val rng = Random(seed xor (count * 7919L))
    val nodes = mutableListOf<Pair<Float, Float>>()
    val yStep = 0.78f / (count - 1).coerceAtLeast(1)
    for (i in 0 until count) {
      val y = (0.88f - i * yStep + rng.nextDouble(-0.025, 0.025).toFloat()).coerceIn(0.09f, 0.90f)
      val x =
        if (i % 2 == 0) {
          rng.nextDouble(0.16, 0.42).toFloat()
        } else {
          rng.nextDouble(0.58, 0.84).toFloat()
        }
      nodes.add(x to y)
    }
    return nodes
  }

  /**
   * Generates defender anchors (x, y) placed between cone segments, never overlapping node centers.
   */
  fun generateConeDefenders(
    nodes: List<Pair<Float, Float>>,
    defenderCount: Int,
    seed: Long,
  ): List<Pair<Float, Float>> {
    if (defenderCount <= 0 || nodes.size < 2) return emptyList()
    val rng = Random(seed xor 0x51A7L)
    val defenders = mutableListOf<Pair<Float, Float>>()
    val step = (nodes.size - 1).toFloat() / defenderCount.toFloat()
    for (i in 0 until defenderCount) {
      val segIdx = ((i + 0.5f) * step).toInt().coerceIn(0, nodes.size - 2)
      val a = nodes[segIdx]
      val b = nodes[segIdx + 1]
      val midY = (a.second + b.second) * 0.5f
      val sideX =
        if ((a.first + b.first) * 0.5f < 0.5f) {
          rng.nextDouble(0.62, 0.80).toFloat()
        } else {
          rng.nextDouble(0.20, 0.38).toFloat()
        }
      defenders.add(sideX to midY)
    }
    return defenders
  }

  /**
   * Applies capped per-attribute gain using MonthSimulator.levelMultiplierFor and returns actual applied amount.
   */
  fun applyCappedGain(
    attrs: PlayerAttributes,
    key: AttributeKey,
    rawBase: Double,
    multiplier: Double,
    cap: Double,
    usedByAttr: MutableMap<AttributeKey, Double>,
  ): Pair<PlayerAttributes, Double> {
    val curVal = attrs.valueOf(key)?.value ?: 1
    val used = usedByAttr[key] ?: 0.0
    val raw = rawBase * multiplier * MonthSimulator.levelMultiplierFor(curVal)
    val applied = min(raw, (cap - used).coerceAtLeast(0.0))
    usedByAttr[key] = used + applied
    val nextAttrs =
      if (applied > 0.0) {
        attrs.withAttribute(
          key,
          MonthSimulator.applyPositiveProgress(attrs.valueOf(key)!!, applied),
        )
      } else {
        attrs
      }
    return nextAttrs to applied
  }
}
