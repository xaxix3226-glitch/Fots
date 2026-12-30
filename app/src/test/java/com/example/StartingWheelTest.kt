package com.example

import com.example.domain.logic.StartingWheel
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StartingWheelTest {

  private fun baseSave(): SaveGame {
    val attr = AttributeValue(6, 0.0)
    val player =
      Player(
        firstName = "Luka",
        lastName = "Modise",
        nationalityId = "south_africa",
        position = Position.CM,
        archetypeId = "cm_playmaker",
        specialSkills = emptyList(),
        attributes =
          PlayerAttributes(
            ballControl = BallControlAttributes(attr, attr, attr, attr),
            passingAndSetPieces = PassingAndSetPiecesAttributes(attr, attr, attr, attr, attr, attr),
            attacking = AttackingAttributes(attr, attr),
            defending = DefendingAttributes(attr, attr, attr, attr),
            speed = SpeedAttributes(attr, attr, attr, attr),
            powerAndFitness = PowerAndFitnessAttributes(attr, attr, attr, attr),
            mentality = MentalityAttributes(attr, attr, attr, attr, attr, attr, attr, attr),
            goalkeeping = null,
          ),
        hiddenGrowthRate = 1.0,
        energy = 100,
        happiness = 70,
        school = 70,
        reputation = 0,
        hiddenScoutVisibility = 0,
        money = 200L,
        familyWealth = FamilyWealth.COMFORTABLE,
        academyTier = null,
        injuries = emptyList(),
      )
    return SaveGame(
      savedAtIso = "2027-01-01T08:00:00Z",
      player = player,
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = false,
    )
  }

  @Test
  fun `wheel slices sum to 100 percent and 360 degrees`() {
    assertEquals(4, StartingWheel.slices.size)
    assertEquals(100, StartingWheel.slices.sumOf { it.percent })
    assertEquals(360f, StartingWheel.slices.sumOf { it.sweepAngleDeg.toDouble() }.toFloat(), 0.001f)
  }

  @Test
  fun `10000 spins match odds and pointer always lands on chosen result`() {
    val random = Random(seed = 20270404L)
    val totalSpins = 10_000
    val counts = mutableMapOf<AcademyTier, Int>().withDefault { 0 }
    var currentRotation = 0f

    repeat(totalSpins) {
      val result = StartingWheel.rollTier(random)
      counts[result] = counts.getValue(result) + 1

      val targetRotation =
        StartingWheel.targetRotationFor(
          currentRotationDeg = currentRotation,
          tier = result,
          sliceInteriorFraction = random.nextFloat(),
        )
      assertTrue("Wheel must rotate forward", targetRotation > currentRotation)
      assertEquals(
        "Pointer must match rolled tier $result at angle $targetRotation",
        result,
        StartingWheel.tierAtPointer(targetRotation),
      )
      currentRotation = targetRotation
    }

    assertEquals(0.10, counts.getValue(AcademyTier.HIGH) / totalSpins.toDouble(), 0.015)
    assertEquals(0.25, counts.getValue(AcademyTier.MID) / totalSpins.toDouble(), 0.02)
    assertEquals(0.35, counts.getValue(AcademyTier.HOME_TEAM) / totalSpins.toDouble(), 0.02)
    assertEquals(0.30, counts.getValue(AcademyTier.NONE) / totalSpins.toDouble(), 0.02)
  }

  @Test
  fun `only one respin is possible and state guards block extras`() {
    val initial = baseSave()
    assertTrue(StartingWheel.canSpinInitial(initial))
    assertFalse(StartingWheel.canRespin(initial))

    val afterFirstSpin = StartingWheel.applyInitialSpin(initial, AcademyTier.NONE, "2027-01-01T08:01:00Z")
    assertEquals(AcademyTier.NONE, afterFirstSpin.player.academyTier)
    assertFalse(afterFirstSpin.respinUsed)
    assertFalse(afterFirstSpin.wheelAccepted)
    assertFalse(StartingWheel.canSpinInitial(afterFirstSpin))
    assertTrue(StartingWheel.canRespin(afterFirstSpin))

    val afterRespin = StartingWheel.applyRespin(afterFirstSpin, AcademyTier.MID, "2027-01-01T08:02:00Z")
    assertEquals(AcademyTier.MID, afterRespin.player.academyTier)
    assertTrue(afterRespin.respinUsed)
    assertFalse(afterRespin.wheelAccepted)
    assertFalse(StartingWheel.canRespin(afterRespin))

    val secondRespinFailed =
      runCatching {
        StartingWheel.applyRespin(afterRespin, AcademyTier.HIGH, "2027-01-01T08:03:00Z")
      }.isFailure
    assertTrue("Second respin must be rejected", secondRespinFailed)

    val accepted = StartingWheel.acceptResult(afterRespin, "2027-01-01T08:04:00Z")
    assertTrue(accepted.wheelAccepted)
    assertFalse(StartingWheel.canRespin(accepted))
  }
}
