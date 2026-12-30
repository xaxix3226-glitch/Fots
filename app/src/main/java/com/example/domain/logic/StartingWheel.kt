package com.example.domain.logic

import com.example.domain.model.AcademyTier
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.SaveGame
import kotlin.math.abs
import kotlin.random.Random

data class WheelSlice(
  val tier: AcademyTier,
  val fullLabel: String,
  val shortLabel: String,
  val description: String,
  val percent: Int,
  val startAngleDeg: Float,
  val sweepAngleDeg: Float,
) {
  val endAngleDeg: Float
    get() = startAngleDeg + sweepAngleDeg
}

/**
 * Pure Kotlin starting-wheel odds, slice geometry, pointer math, and respin rules.
 * Slices sum to exactly 100% and 360 degrees.
 */
object StartingWheel {
  const val POINTER_ANGLE_DEG: Float = 270f // Top (12 o'clock) in Compose Canvas coordinates.
  const val FULL_SPINS_COUNT: Int = 5

  val slices: List<WheelSlice> =
    listOf(
      WheelSlice(
        tier = AcademyTier.HIGH,
        fullLabel = "High-tier academy",
        shortLabel = "High · 10%",
        description = "Top coaches and facilities. Fastest development, tough competition.",
        percent = 10,
        startAngleDeg = 0f,
        sweepAngleDeg = 36f,
      ),
      WheelSlice(
        tier = AcademyTier.MID,
        fullLabel = "Mid-tier academy",
        shortLabel = "Mid · 25%",
        description = "Good coaching and regular organised football.",
        percent = 25,
        startAngleDeg = 36f,
        sweepAngleDeg = 90f,
      ),
      WheelSlice(
        tier = AcademyTier.HOME_TEAM,
        fullLabel = "Home-based team",
        shortLabel = "Home · 35%",
        description = "Local football with basic coaching.",
        percent = 35,
        startAngleDeg = 126f,
        sweepAngleDeg = 126f,
      ),
      WheelSlice(
        tier = AcademyTier.NONE,
        fullLabel = "No academy",
        shortLabel = "None · 30%",
        description = "No coach yet. Practise, play street football and earn trials.",
        percent = 30,
        startAngleDeg = 252f,
        sweepAngleDeg = 108f,
      ),
    )

  fun sliceFor(tier: AcademyTier): WheelSlice =
    slices.first { it.tier == tier }

  /**
   * Picks the outcome first strictly using the configured odds:
   * HIGH 10%, MID 25%, HOME_TEAM 35%, NONE 30%.
   */
  fun rollTier(random: Random = Random.Default): AcademyTier {
    val roll = random.nextInt(100)
    return when {
      roll < 10 -> AcademyTier.HIGH
      roll < 35 -> AcademyTier.MID
      roll < 70 -> AcademyTier.HOME_TEAM
      else -> AcademyTier.NONE
    }
  }

  /**
   * Computes a clockwise target rotation angle so the given [tier]'s slice lands
   * squarely under the fixed top pointer ([POINTER_ANGLE_DEG]), safely inside the
   * middle 60% of the slice away from border lines.
   */
  fun targetRotationFor(
    currentRotationDeg: Float,
    tier: AcademyTier,
    sliceInteriorFraction: Float = 0.5f,
    extraFullSpins: Int = FULL_SPINS_COUNT,
  ): Float {
    val clampedFraction = sliceInteriorFraction.coerceIn(0.2f, 0.8f)
    val slice = sliceFor(tier)
    val localTargetAngle = slice.startAngleDeg + slice.sweepAngleDeg * clampedFraction
    val desiredMod = normalizeAngle(POINTER_ANGLE_DEG - localTargetAngle)
    val currentMod = normalizeAngle(currentRotationDeg)
    val delta = normalizeAngle(desiredMod - currentMod)
    return currentRotationDeg + extraFullSpins * 360f + delta
  }

  /**
   * Inverse mapping: returns which slice currently sits under the fixed top pointer
   * for a wheel rotated clockwise by [rotationDeg].
   */
  fun tierAtPointer(rotationDeg: Float): AcademyTier {
    val localAngle = normalizeAngle(POINTER_ANGLE_DEG - rotationDeg)
    return slices.firstOrNull { localAngle >= it.startAngleDeg && localAngle < it.endAngleDeg }?.tier
      ?: slices.last().tier
  }

  fun normalizeAngle(angleDeg: Float): Float {
    val mod = angleDeg % 360f
    return if (mod < 0f) mod + 360f else if (abs(mod) == 0f) 0f else mod
  }

  fun canSpinInitial(save: SaveGame): Boolean =
    save.player.academyTier == null && !save.wheelAccepted

  fun canRespin(save: SaveGame): Boolean =
    save.player.academyTier != null && !save.respinUsed && !save.wheelAccepted

  fun applyInitialSpin(
    save: SaveGame,
    tier: AcademyTier,
    savedAtIso: String,
  ): SaveGame {
    require(canSpinInitial(save)) { "Initial spin is not allowed in the current save state." }
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      player = save.player.copy(academyTier = tier),
      respinUsed = false,
      wheelAccepted = false,
    )
  }

  fun applyRespin(
    save: SaveGame,
    tier: AcademyTier,
    savedAtIso: String,
  ): SaveGame {
    require(canRespin(save)) { "Only one respin is allowed per career." }
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      player = save.player.copy(academyTier = tier),
      respinUsed = true,
      wheelAccepted = false,
    )
  }

  fun acceptResult(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    require(save.player.academyTier != null) { "Cannot accept a wheel result before spinning." }
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      wheelAccepted = true,
    )
  }
}
