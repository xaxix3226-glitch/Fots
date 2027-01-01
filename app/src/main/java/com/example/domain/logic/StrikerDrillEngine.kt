package com.example.domain.logic

import com.example.domain.model.AttributeBounds
import com.example.domain.model.AttributeKey
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.FINISHING_TOTAL_SHOTS
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.valueOf
import java.util.Locale
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin rules for Striker training drills (Finishing levels 1..25, grading, unlocking,
 * attribute-widened timing windows, and monthly attribute gain application).
 */
object StrikerDrillEngine {

  // Per-slot base gains for Finishing (first grows most: shooting > composure > weak foot).
  const val FINISHING_BASE_SHOOTING: Double = 0.22
  const val FINISHING_BASE_COMPOSURE: Double = 0.11
  const val FINISHING_BASE_WEAK_FOOT: Double = 0.09

  // Monthly caps across all drill slots in a single month.
  const val MONTHLY_CAP_SHOOTING: Double = 0.60
  const val MONTHLY_CAP_COMPOSURE: Double = 0.30
  const val MONTHLY_CAP_WEAK_FOOT: Double = 0.25

  data class FinishingLevelSpec(
    val level: Int,
    val bandName: String,
    val speedLabel: String,
    val targetSizeLabel: String,
    val twistSummary: String,
    val gainMultiplier: Double,
    val targetRadiusFraction: Float, // Fraction of pitch width
    val ringStartScale: Float,
    val ringDurationMs: Long,
    val twoTargetsAtOnce: Boolean,
    val hasWeakFootTargets: Boolean,
    val hasFakeTargets: Boolean,
    val targetsSlide: Boolean,
    val keeperCoversOne: Boolean,
    val baseHitHalfWindow: Float, // Tolerance around ringScale == 1.0f
    val slideSpeedHz: Float,
    val slideAmplitudeFraction: Float,
  )

  data class FinishingTargetSpec(
    val id: Int,
    val isWeakFoot: Boolean,
    val isFake: Boolean,
    val anchorX: Float, // 0..1 across goal interior
    val anchorY: Float, // 0..1 within goal frame
    val startDelayMs: Long,
    val durationMs: Long,
    val slidePhase: Float,
  )

  data class FinishingRoundSpec(
    val targets: List<FinishingTargetSpec>,
    val countsTowardTotal: Int,
    val keeperTargetIndex: Int?, // Which anchor index the keeper shifts toward, if enabled
  )

  data class DrillCompletionResult(
    val updatedProgress: DrillProgressState,
    val slot: DrillSlotState,
    val unlockedNextLevel: Int?, // Non-null when A/S on highest unlocked level unlocked level+1
  )

  data class MonthlyDrillApplyResult(
    val updatedAttributes: PlayerAttributes,
    val clearedProgress: DrillProgressState,
    val summaries: List<String>,
  )

  fun isEligible(position: Position): Boolean = position == Position.ST

  fun levelGainMultiplier(level: Int): Double =
    when (level.coerceIn(1, DRILL_MAX_LEVEL)) {
      in 1..5 -> 1.00
      in 6..10 -> 1.10
      in 11..15 -> 1.20
      in 16..20 -> 1.30
      else -> 1.40
    }

  fun gradeFor(hits: Int, totalShots: Int = FINISHING_TOTAL_SHOTS): DrillGrade {
    if (totalShots <= 0) return DrillGrade.C
    val percent = (hits.coerceIn(0, totalShots) * 100.0) / totalShots.toDouble()
    return when {
      percent >= 90.0 -> DrillGrade.S
      percent >= 75.0 -> DrillGrade.A
      percent >= 55.0 -> DrillGrade.B
      else -> DrillGrade.C
    }
  }

  fun levelSpecFor(level: Int): FinishingLevelSpec {
    val lv = level.coerceIn(1, DRILL_MAX_LEVEL)
    val bandOffset = (lv - 1) % 5 // 0..4 inside each 5-level band
    return when (lv) {
      in 1..5 ->
        FinishingLevelSpec(
          level = lv,
          bandName = "1-5",
          speedLabel = "Slow",
          targetSizeLabel = "Large",
          twistSummary = "One target, slow ring",
          gainMultiplier = 1.00,
          targetRadiusFraction = 0.082f,
          ringStartScale = 2.15f,
          ringDurationMs = 2200L - (bandOffset * 65L),
          twoTargetsAtOnce = false,
          hasWeakFootTargets = false,
          hasFakeTargets = false,
          targetsSlide = false,
          keeperCoversOne = false,
          baseHitHalfWindow = 0.24f - (bandOffset * 0.008f),
          slideSpeedHz = 0f,
          slideAmplitudeFraction = 0f,
        )
      in 6..10 ->
        FinishingLevelSpec(
          level = lv,
          bandName = "6-10",
          speedLabel = "Medium",
          targetSizeLabel = "Medium",
          twistSummary = "Two targets, some weak foot",
          gainMultiplier = 1.10,
          targetRadiusFraction = 0.068f,
          ringStartScale = 2.20f,
          ringDurationMs = 1900L - (bandOffset * 55L),
          twoTargetsAtOnce = true,
          hasWeakFootTargets = true,
          hasFakeTargets = false,
          targetsSlide = false,
          keeperCoversOne = false,
          baseHitHalfWindow = 0.20f - (bandOffset * 0.008f),
          slideSpeedHz = 0f,
          slideAmplitudeFraction = 0f,
        )
      in 11..15 ->
        FinishingLevelSpec(
          level = lv,
          bandName = "11-15",
          speedLabel = "Fast",
          targetSizeLabel = "Medium",
          twistSummary = "Fake red targets: don't tap",
          gainMultiplier = 1.20,
          targetRadiusFraction = 0.065f,
          ringStartScale = 2.25f,
          ringDurationMs = 1600L - (bandOffset * 50L),
          twoTargetsAtOnce = false,
          hasWeakFootTargets = false,
          hasFakeTargets = true,
          targetsSlide = false,
          keeperCoversOne = false,
          baseHitHalfWindow = 0.17f - (bandOffset * 0.007f),
          slideSpeedHz = 0f,
          slideAmplitudeFraction = 0f,
        )
      in 16..20 ->
        FinishingLevelSpec(
          level = lv,
          bandName = "16-20",
          speedLabel = "Faster",
          targetSizeLabel = "Small",
          twistSummary = "Targets slide, keeper covers one",
          gainMultiplier = 1.30,
          targetRadiusFraction = 0.056f,
          ringStartScale = 2.30f,
          ringDurationMs = 1320L - (bandOffset * 45L),
          twoTargetsAtOnce = false,
          hasWeakFootTargets = false,
          hasFakeTargets = false,
          targetsSlide = true,
          keeperCoversOne = true,
          baseHitHalfWindow = 0.145f - (bandOffset * 0.007f),
          slideSpeedHz = 0.55f + (bandOffset * 0.06f),
          slideAmplitudeFraction = 0.16f,
        )
      else ->
        FinishingLevelSpec(
          level = lv,
          bandName = "21-25",
          speedLabel = "Very fast",
          targetSizeLabel = "Tiny",
          twistSummary = "All combined, very small window",
          gainMultiplier = 1.40,
          targetRadiusFraction = 0.048f,
          ringStartScale = 2.35f,
          ringDurationMs = 1040L - (bandOffset * 45L), // Lv 25: 860ms
          twoTargetsAtOnce = true,
          hasWeakFootTargets = true,
          hasFakeTargets = true,
          targetsSlide = true,
          keeperCoversOne = true,
          baseHitHalfWindow = 0.115f - (bandOffset * 0.0075f), // Lv 25: 0.085f
          slideSpeedHz = 0.78f + (bandOffset * 0.08f),
          slideAmplitudeFraction = 0.20f,
        )
    }
  }

  /**
   * Computes the effective half-window tolerance around ringScale == 1.0f.
   * Better attributes widen the timing window slightly (up to +0.045 at max 25).
   */
  fun timingHalfWindow(
    level: Int,
    attributes: PlayerAttributes,
    isWeakFootTarget: Boolean,
  ): Float {
    val spec = levelSpecFor(level)
    val shooting = (attributes.valueOf(AttributeKey.SHOOTING)?.value ?: 10).toFloat()
    val composure = (attributes.valueOf(AttributeKey.COMPOSURE)?.value ?: 10).toFloat()
    val weakFoot = (attributes.valueOf(AttributeKey.WEAK_FOOT)?.value ?: 10).toFloat()
    val weightedAttr =
      if (isWeakFootTarget) {
        weakFoot * 0.50f + shooting * 0.30f + composure * 0.20f
      } else {
        shooting * 0.60f + composure * 0.40f
      }
    val normalized = ((weightedAttr - 1f) / (AttributeBounds.MAX_VALUE - 1f)).coerceIn(0f, 1f)
    val bonus = normalized * 0.045f
    return spec.baseHitHalfWindow + bonus
  }

  /**
   * Generates the sequence of rounds for a 10-shot Finishing drill.
   * For levels with two targets at once, generates 5 pairs = 10 real targets.
   */
  fun generateFinishingRounds(
    level: Int,
    seed: Long,
  ): List<FinishingRoundSpec> {
    val spec = levelSpecFor(level)
    val rng = Random(seed xor (level * 31337L))
    val rounds = mutableListOf<FinishingRoundSpec>()
    var nextId = 1
    var realCount = 0

    while (realCount < FINISHING_TOTAL_SHOTS) {
      val remaining = FINISHING_TOTAL_SHOTS - realCount
      val usePair = spec.twoTargetsAtOnce && remaining >= 2
      val targets = mutableListOf<FinishingTargetSpec>()

      if (usePair) {
        val leftX = rng.nextDouble(0.16, 0.34).toFloat()
        val rightX = rng.nextDouble(0.66, 0.84).toFloat()
        val leftY = rng.nextDouble(0.24, 0.72).toFloat()
        val rightY = rng.nextDouble(0.24, 0.72).toFloat()
        val firstShorter = rng.nextBoolean()
        val fasterDur = (spec.ringDurationMs * 0.88).toLong().coerceAtLeast(620L)
        val slowerDur = (spec.ringDurationMs * 1.18).toLong()
        val weakFootLeft = spec.hasWeakFootTargets && rng.nextDouble() < 0.45
        val weakFootRight = spec.hasWeakFootTargets && !weakFootLeft && rng.nextDouble() < 0.55

        targets.add(
          FinishingTargetSpec(
            id = nextId++,
            isWeakFoot = weakFootLeft,
            isFake = false,
            anchorX = leftX,
            anchorY = leftY,
            startDelayMs = 0L,
            durationMs = if (firstShorter) fasterDur else slowerDur,
            slidePhase = rng.nextFloat() * 6.28f,
          )
        )
        targets.add(
          FinishingTargetSpec(
            id = nextId++,
            isWeakFoot = weakFootRight,
            isFake = false,
            anchorX = rightX,
            anchorY = rightY,
            startDelayMs = 0L,
            durationMs = if (firstShorter) slowerDur else fasterDur,
            slidePhase = rng.nextFloat() * 6.28f,
          )
        )
        if (spec.hasFakeTargets && rng.nextDouble() < 0.65) {
          val midX = rng.nextDouble(0.42, 0.58).toFloat()
          val midY = rng.nextDouble(0.26, 0.68).toFloat()
          targets.add(
            FinishingTargetSpec(
              id = nextId++,
              isWeakFoot = false,
              isFake = true,
              anchorX = midX,
              anchorY = midY,
              startDelayMs = 40L,
              durationMs = spec.ringDurationMs,
              slidePhase = rng.nextFloat() * 6.28f,
            )
          )
        }
        val keeperIdx =
          if (spec.keeperCoversOne) {
            if (rng.nextBoolean()) 0 else 1
          } else {
            null
          }
        rounds.add(
          FinishingRoundSpec(
            targets = targets,
            countsTowardTotal = 2,
            keeperTargetIndex = keeperIdx,
          )
        )
        realCount += 2
      } else {
        val mainX = rng.nextDouble(0.18, 0.82).toFloat()
        val mainY = rng.nextDouble(0.22, 0.72).toFloat()
        targets.add(
          FinishingTargetSpec(
            id = nextId++,
            isWeakFoot = spec.hasWeakFootTargets && rng.nextDouble() < 0.4,
            isFake = false,
            anchorX = mainX,
            anchorY = mainY,
            startDelayMs = 0L,
            durationMs = spec.ringDurationMs,
            slidePhase = rng.nextFloat() * 6.28f,
          )
        )
        if (spec.hasFakeTargets && rng.nextDouble() < 0.65) {
          val fakeX = if (mainX < 0.5f) rng.nextDouble(0.62, 0.84).toFloat() else rng.nextDouble(0.16, 0.38).toFloat()
          val fakeY = rng.nextDouble(0.24, 0.72).toFloat()
          targets.add(
            FinishingTargetSpec(
              id = nextId++,
              isWeakFoot = false,
              isFake = true,
              anchorX = fakeX,
              anchorY = fakeY,
              startDelayMs = 60L,
              durationMs = (spec.ringDurationMs * 1.05).toLong(),
              slidePhase = rng.nextFloat() * 6.28f,
            )
          )
        }
        rounds.add(
          FinishingRoundSpec(
            targets = targets,
            countsTowardTotal = 1,
            keeperTargetIndex = if (spec.keeperCoversOne) 0 else null,
          )
        )
        realCount += 1
      }
    }
    return rounds
  }

  /**
   * Computes current X position (0..1) inside the goal frame for a target at elapsed ms.
   */
  fun currentAnchorX(
    target: FinishingTargetSpec,
    spec: FinishingLevelSpec,
    elapsedMs: Long,
  ): Float {
    if (!spec.targetsSlide || spec.slideSpeedHz <= 0f) return target.anchorX
    val sec = elapsedMs / 1000f
    val offset = sin((sec * spec.slideSpeedHz * Math.PI * 2.0) + target.slidePhase).toFloat() * spec.slideAmplitudeFraction
    return (target.anchorX + offset).coerceIn(0.12f, 0.88f)
  }

  /**
   * Evaluates a completed Finishing drill run (or Skip), updates slot state, and unlocks the
   * next level if the player earned A or S on their highest unlocked level.
   */
  fun recordDrillResult(
    progress: DrillProgressState,
    slotIndex: Int,
    drillType: StrikerDrillType,
    level: Int,
    hits: Int?,
    totalShots: Int?,
    skipped: Boolean,
  ): DrillCompletionResult {
    val highestBefore = progress.unlockedLevelFor(drillType)
    val clampedLevel = level.coerceIn(1, highestBefore)
    val grade =
      if (skipped || hits == null || totalShots == null) {
        DrillGrade.SKIP
      } else {
        gradeFor(hits, totalShots)
      }
    val slot =
      DrillSlotState(
        drillType = drillType,
        level = clampedLevel,
        grade = grade,
        hits = if (skipped) null else hits,
        totalShots = if (skipped) null else totalShots,
      )
    var updated = progress.withSlot(slotIndex, slot)
    val unlockedNext =
      if (!skipped && grade.canUnlockNext && clampedLevel == highestBefore && highestBefore < DRILL_MAX_LEVEL) {
        val next = highestBefore + 1
        updated = updated.withUnlockedLevel(drillType, next)
        next
      } else {
        null
      }
    return DrillCompletionResult(
      updatedProgress = updated,
      slot = slot,
      unlockedNextLevel = unlockedNext,
    )
  }

  fun trainedGroupsForSlot(slot: DrillSlotState): Set<com.example.domain.model.AttributeGroup> {
    val type = slot.drillType ?: return emptySet()
    return setOfNotNull(
      type.primaryAttribute.group,
      type.secondaryAttribute.group,
      type.tertiaryAttribute?.group,
    )
  }

  /**
   * Applies completed striker drill slots for the month.
   * Effort scales gains as `(points / 5.0)`; 0 points gives nothing.
   * Respects slower growth at high attribute values (`MonthSimulator.levelMultiplierFor`)
   * and enforces a monthly cap per attribute. Always clears monthly slots while preserving unlocked levels.
   */
  fun applyMonthlyDrills(
    position: Position,
    attributes: PlayerAttributes,
    progress: DrillProgressState,
    drill1Points: Int = 5,
    drill2Points: Int = 5,
  ): MonthlyDrillApplyResult {
    if (!isEligible(position)) {
      return MonthlyDrillApplyResult(
        updatedAttributes = attributes,
        clearedProgress = progress,
        summaries = emptyList(),
      )
    }

    val slots = progress.normalizedSlots()
    val pointBySlot = listOf(drill1Points.coerceAtLeast(0), drill2Points.coerceAtLeast(0))
    val completedWithPoints =
      slots.mapIndexedNotNull { idx, slot ->
        val pts = pointBySlot.getOrElse(idx) { 0 }
        if (slot.isCompleted && pts > 0) slot to pts else null
      }
    if (completedWithPoints.isEmpty()) {
      return MonthlyDrillApplyResult(
        updatedAttributes = attributes,
        clearedProgress = progress.clearMonthlySlots(),
        summaries = emptyList(),
      )
    }

    var workingAttrs = attributes
    var totalShootingApplied = 0.0
    var totalComposureApplied = 0.0
    var totalWeakFootApplied = 0.0
    val usedByAttr = mutableMapOf<AttributeKey, Double>()
    val summaries = mutableListOf<String>()

    for ((slot, slotPoints) in completedWithPoints) {
      val type = slot.drillType ?: continue
      val grade = slot.grade ?: continue
      val effortScale = EffortPlannerEngine.effortGainScale(slotPoints)
      val mult = effortScale * grade.gainMultiplier * levelGainMultiplier(slot.level)

      when (type) {
        StrikerDrillType.FINISHING -> {
          val shootCur = workingAttrs.valueOf(AttributeKey.SHOOTING)?.value ?: 1
          val compCur = workingAttrs.valueOf(AttributeKey.COMPOSURE)?.value ?: 1
          val wfCur = workingAttrs.valueOf(AttributeKey.WEAK_FOOT)?.value ?: 1

          val rawShoot = FINISHING_BASE_SHOOTING * mult * MonthSimulator.levelMultiplierFor(shootCur)
          val rawComp = FINISHING_BASE_COMPOSURE * mult * MonthSimulator.levelMultiplierFor(compCur)
          val rawWf = FINISHING_BASE_WEAK_FOOT * mult * MonthSimulator.levelMultiplierFor(wfCur)

          val shootGain = min(rawShoot, (MONTHLY_CAP_SHOOTING - totalShootingApplied).coerceAtLeast(0.0))
          val compGain = min(rawComp, (MONTHLY_CAP_COMPOSURE - totalComposureApplied).coerceAtLeast(0.0))
          val wfGain = min(rawWf, (MONTHLY_CAP_WEAK_FOOT - totalWeakFootApplied).coerceAtLeast(0.0))

          totalShootingApplied += shootGain
          totalComposureApplied += compGain
          totalWeakFootApplied += wfGain

          if (shootGain > 0.0) {
            workingAttrs =
              workingAttrs.withAttribute(
                AttributeKey.SHOOTING,
                MonthSimulator.applyPositiveProgress(workingAttrs.valueOf(AttributeKey.SHOOTING)!!, shootGain),
              )
          }
          if (compGain > 0.0) {
            workingAttrs =
              workingAttrs.withAttribute(
                AttributeKey.COMPOSURE,
                MonthSimulator.applyPositiveProgress(workingAttrs.valueOf(AttributeKey.COMPOSURE)!!, compGain),
              )
          }
          if (wfGain > 0.0) {
            workingAttrs =
              workingAttrs.withAttribute(
                AttributeKey.WEAK_FOOT,
                MonthSimulator.applyPositiveProgress(workingAttrs.valueOf(AttributeKey.WEAK_FOOT)!!, wfGain),
              )
          }

          val scoreText =
            if (grade == DrillGrade.SKIP) {
              "Skipped"
            } else {
              "${grade.label} · ${slot.hits ?: 0}/${slot.totalShots ?: FINISHING_TOTAL_SHOTS}"
            }
          val gainText =
            String.format(
              Locale.US,
              "Shooting +%.2f, Composure +%.2f, Weak foot +%.2f",
              shootGain,
              compGain,
              wfGain,
            )
          summaries.add("${type.displayName} Lv ${slot.level} ($scoreText, ${slotPoints} pts) — $gainText")
        }
        StrikerDrillType.AERIAL,
        StrikerDrillType.FIRST_TOUCH,
        StrikerDrillType.CONES,
        -> {
          val (a1, g1) =
            ExtraStrikerDrillSpecs.applyCappedGain(
              workingAttrs,
              type.primaryAttribute,
              ExtraStrikerDrillSpecs.BASE_PRIMARY,
              mult,
              ExtraStrikerDrillSpecs.MONTHLY_CAP_PRIMARY,
              usedByAttr,
            )
          workingAttrs = a1
          val (a2, g2) =
            ExtraStrikerDrillSpecs.applyCappedGain(
              workingAttrs,
              type.secondaryAttribute,
              ExtraStrikerDrillSpecs.BASE_SECONDARY,
              mult,
              ExtraStrikerDrillSpecs.MONTHLY_CAP_SECONDARY,
              usedByAttr,
            )
          workingAttrs = a2
          val tertiary = type.tertiaryAttribute!!
          val (a3, g3) =
            ExtraStrikerDrillSpecs.applyCappedGain(
              workingAttrs,
              tertiary,
              ExtraStrikerDrillSpecs.BASE_TERTIARY,
              mult,
              ExtraStrikerDrillSpecs.MONTHLY_CAP_TERTIARY,
              usedByAttr,
            )
          workingAttrs = a3

          val scoreText =
            if (grade == DrillGrade.SKIP) {
              "Skipped"
            } else {
              "${grade.label} · ${slot.hits ?: 0}/${slot.totalShots ?: 0}"
            }
          val gainText =
            String.format(
              Locale.US,
              "%s +%.2f, %s +%.2f, %s +%.2f",
              type.primaryAttribute.displayName,
              g1,
              type.secondaryAttribute.displayName,
              g2,
              tertiary.displayName,
              g3,
            )
          summaries.add("${type.displayName} Lv ${slot.level} ($scoreText, ${slotPoints} pts) — $gainText")
        }
        StrikerDrillType.SPRINTS -> {
          val (a1, g1) =
            ExtraStrikerDrillSpecs.applyCappedGain(
              workingAttrs,
              AttributeKey.PACE,
              ExtraStrikerDrillSpecs.SPRINTS_BASE_PACE,
              mult,
              ExtraStrikerDrillSpecs.MONTHLY_CAP_PRIMARY,
              usedByAttr,
            )
          workingAttrs = a1
          val (a2, g2) =
            ExtraStrikerDrillSpecs.applyCappedGain(
              workingAttrs,
              AttributeKey.ACCELERATION,
              ExtraStrikerDrillSpecs.SPRINTS_BASE_ACCELERATION,
              mult,
              ExtraStrikerDrillSpecs.MONTHLY_CAP_SECONDARY,
              usedByAttr,
            )
          workingAttrs = a2

          val scoreText =
            if (grade == DrillGrade.SKIP) {
              "Skipped"
            } else {
              "${grade.label} · ${slot.hits ?: 0}/${slot.totalShots ?: 100}"
            }
          val gainText =
            String.format(
              Locale.US,
              "Pace +%.2f, Acceleration +%.2f",
              g1,
              g2,
            )
          summaries.add("${type.displayName} Lv ${slot.level} ($scoreText, ${slotPoints} pts) — $gainText")
        }
      }
    }

    return MonthlyDrillApplyResult(
      updatedAttributes = workingAttrs,
      clearedProgress = progress.clearMonthlySlots(),
      summaries = summaries,
    )
  }
}
