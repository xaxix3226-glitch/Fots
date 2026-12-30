package com.example.domain.logic

import com.example.domain.model.AcademyTier
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.ClubWheelOption
import kotlin.random.Random

object ClubWheel {
  const val MAX_WHEEL_SLICES: Int = 8
  const val LOCAL_CLUB_WEIGHT: Int = 4
  const val NON_LOCAL_CLUB_WEIGHT: Int = 1
  const val ENGLAND_MID_GROUP_1_PROBABILITY: Double = 0.65

  val HOME_TEAM_SUFFIXES: List<String> = listOf("Rovers", "United", "Athletic", "Youth")

  fun normalizeAngle(deg: Float): Float {
    val modded = deg % 360f
    return if (modded < 0f) modded + 360f else modded
  }

  /**
   * Returns the eligible active (non-legacy) club pool for the club wheel.
   * For England MID, rolls 65% Championship (group 1) / 35% League One (group 2).
   */
  fun pickPool(
    clubs: List<ClubDefinition>,
    nationId: String,
    academyTier: AcademyTier,
    rng: Random,
  ): List<ClubDefinition> {
    val activeNationClubs = clubs.filter { !it.legacy && it.nationId == nationId }
    return when (academyTier) {
      AcademyTier.HIGH -> activeNationClubs.filter { it.tier == ClubTier.A }
      AcademyTier.MID -> {
        if (nationId == "england") {
          val group = if (rng.nextDouble() < ENGLAND_MID_GROUP_1_PROBABILITY) 1 else 2
          activeNationClubs.filter { it.tier == ClubTier.B && it.midGroup == group }
        } else {
          activeNationClubs.filter { it.tier == ClubTier.B }
        }
      }
      AcademyTier.HOME_TEAM, AcademyTier.NONE -> emptyList()
    }
  }

  /**
   * Draws up to [maxCount] distinct clubs from [pool] without replacement, weighting
   * clubs matching [hometown] as [LOCAL_CLUB_WEIGHT] (4) and others as [NON_LOCAL_CLUB_WEIGHT] (1).
   * Slice angles are proportional to those same weights and sum to 360 degrees.
   */
  fun drawWheelOptions(
    pool: List<ClubDefinition>,
    hometown: String,
    maxCount: Int = MAX_WHEEL_SLICES,
    rng: Random,
  ): List<ClubWheelOption> {
    val remaining = pool.distinctBy { it.id }.toMutableList()
    if (remaining.isEmpty() || maxCount <= 0) return emptyList()

    val drawn = mutableListOf<Pair<ClubDefinition, Int>>()
    val targetCount = minOf(maxCount, remaining.size)
    while (drawn.size < targetCount && remaining.isNotEmpty()) {
      val weights =
        remaining.map { club ->
          if (isLocalTo(club, hometown)) LOCAL_CLUB_WEIGHT else NON_LOCAL_CLUB_WEIGHT
        }
      val total = weights.sum()
      var roll = rng.nextInt(total)
      var chosenIdx = 0
      for (i in weights.indices) {
        roll -= weights[i]
        if (roll < 0) {
          chosenIdx = i
          break
        }
      }
      val club = remaining.removeAt(chosenIdx)
      drawn.add(club to weights[chosenIdx])
    }

    val totalWeight = drawn.sumOf { it.second }.toFloat()
    var cursor = 0f
    return drawn.mapIndexed { index, (club, weight) ->
      val sweep =
        if (index == drawn.lastIndex) {
          (360f - cursor).coerceAtLeast(0f)
        } else {
          (weight.toFloat() / totalWeight) * 360f
        }
      val option =
        ClubWheelOption(
          clubId = club.id,
          clubName = club.name,
          nationId = club.nationId,
          tier = club.tier,
          weight = weight,
          isLocal = weight == LOCAL_CLUB_WEIGHT,
          startAngleDeg = cursor,
          sweepAngleDeg = sweep,
        )
      cursor += sweep
      option
    }
  }

  /** Picks the winning club from [options] using the exact slice weights. */
  fun rollWinningClub(options: List<ClubWheelOption>, rng: Random): ClubWheelOption {
    require(options.isNotEmpty()) { "Club wheel options must not be empty" }
    val totalWeight = options.sumOf { it.weight }
    var roll = rng.nextInt(totalWeight)
    for (option in options) {
      roll -= option.weight
      if (roll < 0) return option
    }
    return options.last()
  }

  fun isLocalTo(club: ClubDefinition, hometown: String): Boolean {
    val city = club.localCity ?: return false
    return hometown.isNotBlank() && city.equals(hometown.trim(), ignoreCase = true)
  }

  const val POINTER_ANGLE_DEG: Float = 270f // Top (12 o'clock) in Compose Canvas coordinates.

  /**
   * Computes a clockwise target rotation angle so the top pointer ([POINTER_ANGLE_DEG]) lands inside [clubId].
   */
  fun targetRotationFor(
    currentRotationDeg: Float,
    options: List<ClubWheelOption>,
    clubId: String,
    sliceInteriorFraction: Float = 0.5f,
    extraFullSpins: Int = 5,
  ): Float {
    val target = options.firstOrNull { it.clubId == clubId } ?: options.first()
    val clampedFraction = sliceInteriorFraction.coerceIn(0.2f, 0.8f)
    val wheelAngle = target.startAngleDeg + target.sweepAngleDeg * clampedFraction
    val desiredMod = normalizeAngle(POINTER_ANGLE_DEG - wheelAngle)
    val currentMod = normalizeAngle(currentRotationDeg)
    val delta = normalizeAngle(desiredMod - currentMod)
    return currentRotationDeg + extraFullSpins.coerceAtLeast(0) * 360f + delta
  }

  /** Returns the club slice currently under the fixed top pointer ([POINTER_ANGLE_DEG]). */
  fun clubAtPointer(rotationDeg: Float, options: List<ClubWheelOption>): ClubWheelOption {
    val pointerAngle = normalizeAngle(POINTER_ANGLE_DEG - rotationDeg)
    return options.firstOrNull { option ->
      pointerAngle >= option.startAngleDeg && pointerAngle < option.startAngleDeg + option.sweepAngleDeg
    } ?: options.last()
  }

  /** Generates the player's hometown C-tier club when the first wheel lands on HOME_TEAM. */
  fun generateHomeTeamClub(
    hometown: String,
    nationId: String,
    rng: Random,
  ): ClubDefinition {
    val cleanHometown = hometown.trim().ifBlank { "Local" }
    val suffix = HOME_TEAM_SUFFIXES[rng.nextInt(HOME_TEAM_SUFFIXES.size)]
    val name = "$cleanHometown $suffix"
    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    return ClubDefinition(
      id = "home_${nationId}_$slug",
      name = name,
      nationId = nationId,
      tier = ClubTier.C,
      localCity = cleanHometown,
      legacy = false,
    )
  }
}
