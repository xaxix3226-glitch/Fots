package com.example

import com.example.data.json.DrillProgressStateDto
import com.example.domain.logic.ExtraStrikerDrillSpecs
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.AERIAL_TOTAL_CROSSES
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.FIRST_TOUCH_TOTAL_BALLS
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
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtraStrikerDrillsTest {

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
  fun `each drill unlocks levels separately and Skip never unlocks`() {
    var progress = DrillProgressState()
    val aerialUnlock =
      StrikerDrillEngine.recordDrillResult(
        progress = progress,
        slotIndex = 0,
        drillType = StrikerDrillType.AERIAL,
        level = 1,
        hits = 8,
        totalShots = AERIAL_TOTAL_CROSSES,
        skipped = false,
      )
    progress = aerialUnlock.updatedProgress
    assertEquals(2, progress.unlockedLevelFor(StrikerDrillType.AERIAL))
    assertEquals(1, progress.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertEquals(1, progress.unlockedLevelFor(StrikerDrillType.FIRST_TOUCH))
    assertEquals(1, progress.unlockedLevelFor(StrikerDrillType.CONES))
    assertEquals(1, progress.unlockedLevelFor(StrikerDrillType.SPRINTS))

    val conesSkip =
      StrikerDrillEngine.recordDrillResult(
        progress = progress,
        slotIndex = 1,
        drillType = StrikerDrillType.CONES,
        level = 1,
        hits = null,
        totalShots = null,
        skipped = true,
      )
    assertEquals(DrillGrade.SKIP, conesSkip.slot.grade)
    assertEquals(1, conesSkip.updatedProgress.unlockedLevelFor(StrikerDrillType.CONES))

    val ftUnlock =
      StrikerDrillEngine.recordDrillResult(
        progress = progress,
        slotIndex = 1,
        drillType = StrikerDrillType.FIRST_TOUCH,
        level = 1,
        hits = 8,
        totalShots = FIRST_TOUCH_TOTAL_BALLS,
        skipped = false,
      )
    assertEquals(2, ftUnlock.updatedProgress.unlockedLevelFor(StrikerDrillType.FIRST_TOUCH))
    assertEquals(2, ftUnlock.updatedProgress.unlockedLevelFor(StrikerDrillType.AERIAL))
    assertEquals(1, ftUnlock.updatedProgress.unlockedLevelFor(StrikerDrillType.SPRINTS))
  }

  @Test
  fun `all 25 levels follow PDF progression across Aerial FirstTouch Cones and Sprints`() {
    for (lv in 1..DRILL_MAX_LEVEL) {
      val mult = StrikerDrillEngine.levelGainMultiplier(lv)
      val aerial = ExtraStrikerDrillSpecs.aerialSpecFor(lv)
      val ft = ExtraStrikerDrillSpecs.firstTouchSpecFor(lv)
      val cones = ExtraStrikerDrillSpecs.conesSpecFor(lv)
      val sprints = ExtraStrikerDrillSpecs.sprintsSpecFor(lv)

      assertEquals(mult, aerial.gainMultiplier, 1e-9)
      assertEquals(mult, ft.gainMultiplier, 1e-9)
      assertEquals(mult, cones.gainMultiplier, 1e-9)
      assertEquals(mult, sprints.gainMultiplier, 1e-9)
      assertEquals(AERIAL_TOTAL_CROSSES, aerial.totalCrosses)
      assertEquals(FIRST_TOUCH_TOTAL_BALLS, ft.totalBalls)

      when (lv) {
        in 1..5 -> {
          assertFalse(aerial.bothSides)
          assertEquals(0, ft.defenderCount)
          assertEquals(5, cones.circleCount)
          assertEquals(0, cones.defenderCount)
          assertFalse(sprints.waitForStartSignal)
        }
        in 6..10 -> {
          assertTrue(aerial.bothSides)
          assertFalse(aerial.defenderJumpsFirst)
          assertEquals(1, ft.defenderCount)
          assertEquals(7, cones.circleCount)
          assertTrue(cones.defenderCount > 0 && !cones.defendersMove)
          assertTrue(sprints.distanceMeters >= 45)
        }
        in 11..15 -> {
          assertTrue(aerial.defenderJumpsFirst)
          assertFalse(aerial.windBendsBall)
          assertTrue(ft.bouncingTwoTap)
          assertTrue(cones.defendersMove)
          assertFalse(cones.numbersFade)
          assertTrue(sprints.waitForStartSignal)
          assertFalse(sprints.rhythmChangesMidRace)
        }
        in 16..20 -> {
          assertTrue(aerial.windBendsBall)
          assertFalse(aerial.curlingLateCross)
          assertEquals(2, ft.defenderCount)
          assertTrue(ft.defendersClosing)
          assertTrue(cones.numbersFade)
          assertTrue(sprints.rhythmChangesMidRace)
        }
        in 21..25 -> {
          assertTrue(aerial.curlingLateCross)
          assertTrue(ft.drivenPass)
          assertEquals(10, cones.circleCount)
          assertTrue(cones.numbersFade && cones.defendersMove)
          assertEquals(0, sprints.maxStumblesAllowed)
        }
      }

      if (lv > 1) {
        assertTrue(aerial.flightDurationMs < ExtraStrikerDrillSpecs.aerialSpecFor(lv - 1).flightDurationMs)
        assertTrue(ft.passDurationMs < ExtraStrikerDrillSpecs.firstTouchSpecFor(lv - 1).passDurationMs)
        assertTrue(sprints.rivalSpeedMps > ExtraStrikerDrillSpecs.sprintsSpecFor(lv - 1).rivalSpeedMps)
      }
    }
  }

  @Test
  fun `higher attributes widen timing help for all four new drills`() {
    val low = attrsWith(2)
    val high = attrsWith(22)
    assertTrue(ExtraStrikerDrillSpecs.aerialTolerance(10, high) > ExtraStrikerDrillSpecs.aerialTolerance(10, low))
    assertTrue(ExtraStrikerDrillSpecs.firstTouchTolerance(10, high) > ExtraStrikerDrillSpecs.firstTouchTolerance(10, low))
    assertTrue(ExtraStrikerDrillSpecs.conesTimeBonusSeconds(high) > ExtraStrikerDrillSpecs.conesTimeBonusSeconds(low))
    assertTrue(
      ExtraStrikerDrillSpecs.sprintsRhythmToleranceMs(10, high) >
        ExtraStrikerDrillSpecs.sprintsRhythmToleranceMs(10, low)
    )
  }

  @Test
  fun `monthly gains map to exact attributes with first growing most and monthly cap`() {
    val baseAttrs = attrsWith(5)

    // Aerial: heading > jumping > strength
    val aerialProg =
      DrillProgressState(
        unlockedLevels = mapOf(StrikerDrillType.AERIAL to 10),
        monthlySlots = listOf(DrillSlotState(StrikerDrillType.AERIAL, 10, DrillGrade.A, 8, 8)),
      )
    val aRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, baseAttrs, aerialProg)
    val heading = aRes.updatedAttributes.valueOf(AttributeKey.HEADING)!!.progress
    val jumping = aRes.updatedAttributes.valueOf(AttributeKey.JUMPING)!!.progress
    val strength = aRes.updatedAttributes.valueOf(AttributeKey.STRENGTH)!!.progress
    assertTrue(heading > jumping && jumping > strength && strength > 0.0)
    assertEquals(10, aRes.clearedProgress.unlockedLevelFor(StrikerDrillType.AERIAL))

    // First touch: first touch > balance > concentration
    val ftProg =
      DrillProgressState(
        monthlySlots = listOf(DrillSlotState(StrikerDrillType.FIRST_TOUCH, 5, DrillGrade.B, 7, 10)),
      )
    val ftRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, baseAttrs, ftProg)
    val ft = ftRes.updatedAttributes.valueOf(AttributeKey.FIRST_TOUCH)!!.progress
    val bal = ftRes.updatedAttributes.valueOf(AttributeKey.BALANCE)!!.progress
    val con = ftRes.updatedAttributes.valueOf(AttributeKey.CONCENTRATION)!!.progress
    assertTrue(ft > bal && bal > con && con > 0.0)

    // Cones: dribbling > agility > flair
    val conesProg =
      DrillProgressState(
        monthlySlots = listOf(DrillSlotState(StrikerDrillType.CONES, 12, DrillGrade.S, 7, 7)),
      )
    val cRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, baseAttrs, conesProg)
    val drib = cRes.updatedAttributes.valueOf(AttributeKey.DRIBBLING)!!.progress
    val agi = cRes.updatedAttributes.valueOf(AttributeKey.AGILITY)!!.progress
    val flair = cRes.updatedAttributes.valueOf(AttributeKey.FLAIR)!!.progress
    assertTrue(drib > agi && agi > flair && flair > 0.0)

    // Sprints: pace > acceleration (capped across two max-level S slots)
    val sprintProg =
      DrillProgressState(
        unlockedLevels = mapOf(StrikerDrillType.SPRINTS to 25),
        monthlySlots =
          listOf(
            DrillSlotState(StrikerDrillType.SPRINTS, 25, DrillGrade.S, 96, 100),
            DrillSlotState(StrikerDrillType.SPRINTS, 25, DrillGrade.S, 96, 100),
          ),
      )
    val sRes = StrikerDrillEngine.applyMonthlyDrills(Position.ST, baseAttrs, sprintProg)
    val pace = sRes.updatedAttributes.valueOf(AttributeKey.PACE)!!.progress
    val acc = sRes.updatedAttributes.valueOf(AttributeKey.ACCELERATION)!!.progress
    assertEquals(ExtraStrikerDrillSpecs.MONTHLY_CAP_PRIMARY, pace, 1e-6)
    assertEquals(ExtraStrikerDrillSpecs.MONTHLY_CAP_SECONDARY, acc, 1e-6)
    assertTrue(pace > acc)
    assertEquals(25, sRes.clearedProgress.unlockedLevelFor(StrikerDrillType.SPRINTS))

    // Non-striker gets zero gains
    val nonSt = StrikerDrillEngine.applyMonthlyDrills(Position.CB, baseAttrs, aerialProg)
    assertEquals(0.0, nonSt.updatedAttributes.valueOf(AttributeKey.HEADING)!!.progress, 1e-9)
  }

  @Test
  fun `old save with only Finishing unlocks loads new drills at level 1 and round trips`() {
    val moshi = Moshi.Builder().build()
    val adapter = moshi.adapter(DrillProgressStateDto::class.java)
    val oldJson = """{"unlockedLevels":{"FINISHING":7},"monthlySlots":[]}"""
    val loaded = adapter.fromJson(oldJson)!!.toDomain()
    assertEquals(7, loaded.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertEquals(1, loaded.unlockedLevelFor(StrikerDrillType.AERIAL))
    assertEquals(1, loaded.unlockedLevelFor(StrikerDrillType.FIRST_TOUCH))
    assertEquals(1, loaded.unlockedLevelFor(StrikerDrillType.CONES))
    assertEquals(1, loaded.unlockedLevelFor(StrikerDrillType.SPRINTS))

    val full =
      loaded
        .withUnlockedLevel(StrikerDrillType.AERIAL, 4)
        .withUnlockedLevel(StrikerDrillType.FIRST_TOUCH, 6)
        .withUnlockedLevel(StrikerDrillType.CONES, 9)
        .withUnlockedLevel(StrikerDrillType.SPRINTS, 12)
    val roundTripped = adapter.fromJson(adapter.toJson(DrillProgressStateDto.fromDomain(full)))!!.toDomain()
    assertEquals(7, roundTripped.unlockedLevelFor(StrikerDrillType.FINISHING))
    assertEquals(4, roundTripped.unlockedLevelFor(StrikerDrillType.AERIAL))
    assertEquals(6, roundTripped.unlockedLevelFor(StrikerDrillType.FIRST_TOUCH))
    assertEquals(9, roundTripped.unlockedLevelFor(StrikerDrillType.CONES))
    assertEquals(12, roundTripped.unlockedLevelFor(StrikerDrillType.SPRINTS))
  }
}
