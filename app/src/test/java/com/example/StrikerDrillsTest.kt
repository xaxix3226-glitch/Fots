package com.example

import com.example.data.json.DrillProgressStateDto
import com.example.data.json.MonthReportDto
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.FINISHING_TOTAL_SHOTS
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.valueOf
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrikerDrillsTest {

  private fun attrsWith(level: Int): PlayerAttributes {
    val v = AttributeValue(level, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(v, v, v, v),
      passingAndSetPieces = PassingAndSetPiecesAttributes(v, v, v, v, v, v),
      attacking = AttackingAttributes(v, v),
      defending = DefendingAttributes(v, v, v, v),
      speed = SpeedAttributes(v, v, v, v),
      powerAndFitness = PowerAndFitnessAttributes(v, v, v, v),
      mentality = MentalityAttributes(v, v, v, v, v, v, v, v),
      goalkeeping = null,
    )
  }

  @Test
  fun `grading matches exact percentage bands and multipliers`() {
    assertEquals(DrillGrade.S, StrikerDrillEngine.gradeFor(10, 10))
    assertEquals(DrillGrade.S, StrikerDrillEngine.gradeFor(9, 10))
    assertEquals(DrillGrade.A, StrikerDrillEngine.gradeFor(8, 10))
    assertEquals(DrillGrade.B, StrikerDrillEngine.gradeFor(7, 10))
    assertEquals(DrillGrade.B, StrikerDrillEngine.gradeFor(6, 10))
    assertEquals(DrillGrade.C, StrikerDrillEngine.gradeFor(5, 10))
    assertEquals(DrillGrade.C, StrikerDrillEngine.gradeFor(0, 10))

    // Boundary percentage checks (75% = A, 55% = B)
    assertEquals(DrillGrade.A, StrikerDrillEngine.gradeFor(75, 100))
    assertEquals(DrillGrade.B, StrikerDrillEngine.gradeFor(74, 100))
    assertEquals(DrillGrade.B, StrikerDrillEngine.gradeFor(55, 100))
    assertEquals(DrillGrade.C, StrikerDrillEngine.gradeFor(54, 100))

    assertEquals(1.50, DrillGrade.S.gainMultiplier, 1e-9)
    assertEquals(1.25, DrillGrade.A.gainMultiplier, 1e-9)
    assertEquals(1.00, DrillGrade.B.gainMultiplier, 1e-9)
    assertEquals(0.60, DrillGrade.C.gainMultiplier, 1e-9)
    assertEquals(1.00, DrillGrade.SKIP.gainMultiplier, 1e-9)
    assertFalse(DrillGrade.SKIP.canUnlockNext)
  }

  @Test
  fun `unlocking requires A or S on highest unlocked level and Skip never unlocks`() {
    val start = DrillProgressState()
    assertEquals(1, start.unlockedLevelFor(StrikerDrillType.FINISHING))

    // Skip on highest level never unlocks
    val skipped =
      StrikerDrillEngine.recordDrillResult(
        progress = start,
        slotIndex = 0,
        drillType = StrikerDrillType.FINISHING,
        level = 1,
        hits = null,
        totalShots = null,
        skipped = true,
      )
    assertEquals(DrillGrade.SKIP, skipped.slot.grade)
    assertNull(skipped.unlockedNextLevel)
    assertEquals(1, skipped.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))

    // B on highest level never unlocks
    val gradeB =
      StrikerDrillEngine.recordDrillResult(
        progress = start,
        slotIndex = 0,
        drillType = StrikerDrillType.FINISHING,
        level = 1,
        hits = 7,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertEquals(DrillGrade.B, gradeB.slot.grade)
    assertNull(gradeB.unlockedNextLevel)
    assertEquals(1, gradeB.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))

    // C on highest level never unlocks
    val gradeC =
      StrikerDrillEngine.recordDrillResult(
        progress = start,
        slotIndex = 0,
        drillType = StrikerDrillType.FINISHING,
        level = 1,
        hits = 4,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertEquals(DrillGrade.C, gradeC.slot.grade)
    assertNull(gradeC.unlockedNextLevel)

    // A on highest level (1) unlocks 2
    val gradeA =
      StrikerDrillEngine.recordDrillResult(
        progress = start,
        slotIndex = 0,
        drillType = StrikerDrillType.FINISHING,
        level = 1,
        hits = 8,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertEquals(DrillGrade.A, gradeA.slot.grade)
    assertEquals(2, gradeA.unlockedNextLevel)
    assertEquals(2, gradeA.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))

    // Replaying lower level (1) with S does NOT unlock level 3
    val replayLower =
      StrikerDrillEngine.recordDrillResult(
        progress = gradeA.updatedProgress,
        slotIndex = 1,
        drillType = StrikerDrillType.FINISHING,
        level = 1,
        hits = 10,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertEquals(DrillGrade.S, replayLower.slot.grade)
    assertNull(replayLower.unlockedNextLevel)
    assertEquals(2, replayLower.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))

    // S on highest level (2) unlocks 3
    val gradeS =
      StrikerDrillEngine.recordDrillResult(
        progress = gradeA.updatedProgress,
        slotIndex = 1,
        drillType = StrikerDrillType.FINISHING,
        level = 2,
        hits = 9,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertEquals(DrillGrade.S, gradeS.slot.grade)
    assertEquals(3, gradeS.unlockedNextLevel)
    assertEquals(3, gradeS.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))

    // Max level 25 stays capped at 25
    val atMax = DrillProgressState().withUnlockedLevel(StrikerDrillType.FINISHING, DRILL_MAX_LEVEL)
    val maxRes =
      StrikerDrillEngine.recordDrillResult(
        progress = atMax,
        slotIndex = 0,
        drillType = StrikerDrillType.FINISHING,
        level = DRILL_MAX_LEVEL,
        hits = 10,
        totalShots = FINISHING_TOTAL_SHOTS,
        skipped = false,
      )
    assertNull(maxRes.unlockedNextLevel)
    assertEquals(DRILL_MAX_LEVEL, maxRes.updatedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))
  }

  @Test
  fun `all 25 finishing levels follow PDF progression and gain multipliers`() {
    for (lv in 1..DRILL_MAX_LEVEL) {
      val spec = StrikerDrillEngine.levelSpecFor(lv)
      when (lv) {
        in 1..5 -> {
          assertEquals(1.00, spec.gainMultiplier, 1e-9)
          assertFalse(spec.twoTargetsAtOnce)
          assertFalse(spec.hasWeakFootTargets)
          assertFalse(spec.hasFakeTargets)
          assertFalse(spec.targetsSlide)
          assertFalse(spec.keeperCoversOne)
        }
        in 6..10 -> {
          assertEquals(1.10, spec.gainMultiplier, 1e-9)
          assertTrue(spec.twoTargetsAtOnce)
          assertTrue(spec.hasWeakFootTargets)
          assertFalse(spec.hasFakeTargets)
        }
        in 11..15 -> {
          assertEquals(1.20, spec.gainMultiplier, 1e-9)
          assertTrue(spec.hasFakeTargets)
          assertFalse(spec.targetsSlide)
        }
        in 16..20 -> {
          assertEquals(1.30, spec.gainMultiplier, 1e-9)
          assertTrue(spec.targetsSlide)
          assertTrue(spec.keeperCoversOne)
        }
        in 21..25 -> {
          assertEquals(1.40, spec.gainMultiplier, 1e-9)
          assertTrue(spec.twoTargetsAtOnce)
          assertTrue(spec.hasWeakFootTargets)
          assertTrue(spec.hasFakeTargets)
          assertTrue(spec.targetsSlide)
          assertTrue(spec.keeperCoversOne)
        }
      }
      if (lv > 1) {
        val prev = StrikerDrillEngine.levelSpecFor(lv - 1)
        assertTrue("Level $lv should be faster than ${lv - 1}", spec.ringDurationMs < prev.ringDurationMs)
      }
      // Every level generates exactly 10 real shots
      val rounds = StrikerDrillEngine.generateFinishingRounds(lv, seed = 42L + lv)
      assertEquals(FINISHING_TOTAL_SHOTS, rounds.sumOf { it.countsTowardTotal })
    }
  }

  @Test
  fun `higher attributes widen timing window slightly`() {
    val lowAttrs = attrsWith(2)
    val highAttrs = attrsWith(22)
    val lowNormal = StrikerDrillEngine.timingHalfWindow(10, lowAttrs, isWeakFootTarget = false)
    val highNormal = StrikerDrillEngine.timingHalfWindow(10, highAttrs, isWeakFootTarget = false)
    assertTrue(highNormal > lowNormal)
    assertTrue((highNormal - lowNormal) < 0.05f)

    val lowWf = StrikerDrillEngine.timingHalfWindow(10, lowAttrs, isWeakFootTarget = true)
    val highWf = StrikerDrillEngine.timingHalfWindow(10, highAttrs, isWeakFootTarget = true)
    assertTrue(highWf > lowWf)
  }

  @Test
  fun `monthly drill gains apply only to ST scale by value obey monthly cap and preserve unlocks`() {
    val progress =
      DrillProgressState(
        unlockedLevels = mapOf(StrikerDrillType.FINISHING to 25),
        monthlySlots =
          listOf(
            DrillSlotState(StrikerDrillType.FINISHING, level = 25, grade = DrillGrade.S, hits = 10, totalShots = 10),
            DrillSlotState(StrikerDrillType.FINISHING, level = 25, grade = DrillGrade.S, hits = 10, totalShots = 10),
          ),
      )

    // Non-striker gets no gains
    val cmRes = StrikerDrillEngine.applyMonthlyDrills(Position.CM, attrsWith(8), progress)
    assertEquals(8.0, cmRes.updatedAttributes.valueOf(AttributeKey.SHOOTING)!!.value.toDouble(), 1e-9)
    assertTrue(cmRes.summaries.isEmpty())

    // Low-rated ST hits the monthly cap cleanly, shooting gains most, slots cleared, unlock kept
    val lowRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, attrsWith(5), progress)
    val shootLow = lowRes.updatedAttributes.valueOf(AttributeKey.SHOOTING)!!.progress
    val compLow = lowRes.updatedAttributes.valueOf(AttributeKey.COMPOSURE)!!.progress
    val wfLow = lowRes.updatedAttributes.valueOf(AttributeKey.WEAK_FOOT)!!.progress
    assertEquals(StrikerDrillEngine.MONTHLY_CAP_SHOOTING, shootLow, 1e-6)
    assertEquals(StrikerDrillEngine.MONTHLY_CAP_COMPOSURE, compLow, 1e-6)
    assertEquals(StrikerDrillEngine.MONTHLY_CAP_WEAK_FOOT, wfLow, 1e-6)
    assertTrue(shootLow > compLow && compLow > wfLow)
    assertEquals(2, lowRes.summaries.size)
    assertEquals(25, lowRes.clearedProgress.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertTrue(lowRes.clearedProgress.normalizedSlots().all { !it.isCompleted })

    // High-rated ST grows noticeably slower than low-rated ST
    val highRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, attrsWith(22), progress)
    val shootHigh = highRes.updatedAttributes.valueOf(AttributeKey.SHOOTING)!!.progress
    assertTrue(shootHigh > 0.0 && shootHigh < shootLow)
  }

  @Test
  fun `old drill DTO JSON defaults cleanly and round trips unlocked levels`() {
    val moshi = Moshi.Builder().build()
    val progressAdapter = moshi.adapter(DrillProgressStateDto::class.java)
    val oldProgress = progressAdapter.fromJson("{}")?.toDomain()
    assertNotNull(oldProgress)
    assertEquals(1, oldProgress!!.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertEquals(2, oldProgress.normalizedSlots().size)

    val saved =
      DrillProgressState(
        unlockedLevels = mapOf(StrikerDrillType.FINISHING to 9),
        monthlySlots =
          listOf(
            DrillSlotState(StrikerDrillType.FINISHING, level = 8, grade = DrillGrade.A, hits = 8, totalShots = 10),
          ),
      )
    val json = progressAdapter.toJson(DrillProgressStateDto.fromDomain(saved))
    val restored = progressAdapter.fromJson(json)!!.toDomain()
    assertEquals(9, restored.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertEquals(DrillGrade.A, restored.normalizedSlots()[0].grade)
    assertEquals(8, restored.normalizedSlots()[0].hits)

    val reportAdapter = moshi.adapter(MonthReportDto::class.java)
    val oldReportJson =
      """{"monthLabel":"Jan 2027","previousDate":"2027-01-01","newDate":"2027-02-01","ageAfter":15,"startEnergy":90,"endEnergy":70,"attributeChanges":[],"newInjuries":[],"recoveredInjuryNames":[],"comment":"Keep going.","isSelfComment":true}"""
    val oldReport = reportAdapter.fromJson(oldReportJson)?.toDomain()
    assertNotNull(oldReport)
    assertTrue(oldReport!!.drillSummaries.isEmpty())
  }
}
