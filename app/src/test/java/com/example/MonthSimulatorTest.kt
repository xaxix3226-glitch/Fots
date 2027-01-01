package com.example

import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.SpecialSkillDto
import com.example.domain.logic.GameCalendar
import com.example.domain.logic.MonthSimulator
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.FamilyWealth
import com.example.domain.model.Injury
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.valueOf
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

class MonthSimulatorTest {

  private fun loadSimulator(): MonthSimulator {
    val moshi = Moshi.Builder().build()
    val skillsJson = File("src/main/assets/special_skills.json").readText()
    val injuriesJson = File("src/main/assets/injuries.json").readText()
    val commentsJson = File("src/main/assets/comments.json").readText()

    val skills =
      moshi
        .adapter<List<SpecialSkillDto>>(
          Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
        )
        .fromJson(skillsJson)!!
        .map { it.toDomain() }
    val injuries =
      moshi
        .adapter<List<InjuryDefinitionDto>>(
          Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
        )
        .fromJson(injuriesJson)!!
        .map { it.toDomain() }
    val comments =
      moshi
        .adapter<List<MonthCommentTemplateDto>>(
          Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java)
        )
        .fromJson(commentsJson)!!
        .map { it.toDomain() }

    return MonthSimulator(
      specialSkills = skills,
      injuryDefinitions = injuries,
      commentTemplates = comments,
    )
  }

  private fun uniformAttributes(value: Int = 6, progress: Double = 0.0): PlayerAttributes =
    PlayerAttributes(
      ballControl =
        BallControlAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      passingAndSetPieces =
        PassingAndSetPiecesAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      attacking =
        AttackingAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      defending =
        DefendingAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      speed =
        SpeedAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      powerAndFitness =
        PowerAndFitnessAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      mentality =
        MentalityAttributes(
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
          AttributeValue(value, progress),
        ),
      goalkeeping = null,
    )

  private fun baseSave(
    tier: AcademyTier = AcademyTier.HIGH,
    energy: Int = 100,
    skills: List<String> = emptyList(),
    attrValue: Int = 6,
    attrProgress: Double = 0.0,
    gameDate: String = "2027-01-01",
    age: Int = 12,
    plan: MonthlyPlan = MonthlyPlan.defaultRest(),
    injuries: List<Injury> = emptyList(),
  ): SaveGame =
    SaveGame(
      savedAtIso = "2027-01-01T00:00:00Z",
      player =
        Player(
          firstName = "Test",
          lastName = "Player",
          nationalityId = "south_africa",
          position = Position.CM,
          archetypeId = "cm_box_to_box",
          specialSkills = skills,
          age = age,
          gameDate = gameDate,
          attributes = uniformAttributes(attrValue, attrProgress),
          hiddenGrowthRate = 1.0,
          energy = energy,
          happiness = 70,
          school = 70,
          reputation = 0,
          hiddenScoutVisibility = 0,
          money = 200L,
          familyWealth = FamilyWealth.COMFORTABLE,
          academyTier = tier,
          injuries = injuries,
        ),
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = true,
      trainingPlan = plan,
    )

  @Test
  fun `place limits match exact Stage 5 multipliers`() {
    assertEquals(0.4, MonthSimulator.placeGroupLimitFor(AcademyTier.NONE, AttributeGroup.DEFENDING), 1e-9)
    assertEquals(0.6, MonthSimulator.placeGroupLimitFor(AcademyTier.NONE, AttributeGroup.POWER_AND_FITNESS), 1e-9)
    assertEquals(0.4, MonthSimulator.placeGroupLimitFor(AcademyTier.NONE, AttributeGroup.MENTALITY), 1e-9)
    assertEquals(1.0, MonthSimulator.placeGroupLimitFor(AcademyTier.NONE, AttributeGroup.ATTACKING), 1e-9)

    assertEquals(0.8, MonthSimulator.placeGroupLimitFor(AcademyTier.HOME_TEAM, AttributeGroup.DEFENDING), 1e-9)
    assertEquals(0.8, MonthSimulator.placeGroupLimitFor(AcademyTier.HOME_TEAM, AttributeGroup.POWER_AND_FITNESS), 1e-9)
    assertEquals(0.8, MonthSimulator.placeGroupLimitFor(AcademyTier.HOME_TEAM, AttributeGroup.MENTALITY), 1e-9)
    assertEquals(1.0, MonthSimulator.placeGroupLimitFor(AcademyTier.HOME_TEAM, AttributeGroup.PASSING_AND_SET_PIECES), 1e-9)

    assertEquals(1.0, MonthSimulator.placeGroupLimitFor(AcademyTier.MID, AttributeGroup.DEFENDING), 1e-9)
    assertEquals(1.0, MonthSimulator.placeGroupLimitFor(AcademyTier.HIGH, AttributeGroup.MENTALITY), 1e-9)

    val noneDef =
      MonthSimulator.computeSlotGain(
        currentValue = 6,
        group = AttributeGroup.DEFENDING,
        intensityMultiplier = 1.0,
        placeTier = AcademyTier.NONE,
        hiddenGrowthRate = 1.0,
        randomFactor = 1.0,
        groupSlotNumber = 1,
        hasSkillBoost = false,
        energyBand = EnergyBand.GREEN,
        specialisedGroup = null,
      )
    val noneAtt =
      MonthSimulator.computeSlotGain(
        currentValue = 6,
        group = AttributeGroup.ATTACKING,
        intensityMultiplier = 1.0,
        placeTier = AcademyTier.NONE,
        hiddenGrowthRate = 1.0,
        randomFactor = 1.0,
        groupSlotNumber = 1,
        hasSkillBoost = false,
        energyBand = EnergyBand.GREEN,
        specialisedGroup = null,
      )
    assertEquals(0.4, noneDef / noneAtt, 1e-9)

    // Verify specialisation (+25% / -15%), red energy (x0.7), skill boost (x1.25), level 25 cap (0.0)
    val boosted =
      MonthSimulator.computeSlotGain(
        currentValue = 6,
        group = AttributeGroup.ATTACKING,
        intensityMultiplier = 1.0,
        placeTier = AcademyTier.HIGH,
        hiddenGrowthRate = 1.0,
        randomFactor = 1.0,
        groupSlotNumber = 1,
        hasSkillBoost = true,
        energyBand = EnergyBand.RED,
        specialisedGroup = AttributeGroup.ATTACKING,
      )
    val expected = 0.04 * 1.0 * 1.5 * 1.0 * 1.0 * 1.0 * 1.0 * 1.25 * 0.7 * 1.25 * 1.0
    assertEquals(expected, boosted, 1e-9)
    assertEquals(
      0.0,
      MonthSimulator.computeSlotGain(25, AttributeGroup.ATTACKING, 1.35, AcademyTier.HIGH, 1.15, 1.2, 1, true, EnergyBand.GREEN, AttributeGroup.ATTACKING),
      1e-9,
    )
  }

  @Test
  fun `energy recovers 50 capped at 100 and interleaves effort rest cleanly`() {
    val simulator = loadSimulator()
    val alternatingSlots = List(8) { AttributeGroup.PASSING_AND_SET_PIECES } + List(8) { null }
    val interleaved = MonthSimulator.interleaveSlots(alternatingSlots)
    assertEquals(8, interleaved.count { it == AttributeGroup.PASSING_AND_SET_PIECES })
    assertEquals(8, interleaved.count { it == null })
    // Verify no long consecutive blocks of the same activity.
    var maxRun = 1
    var run = 1
    for (i in 1 until interleaved.size) {
      if (interleaved[i] == interleaved[i - 1]) {
        run += 1
        if (run > maxRun) maxRun = run
      } else {
        run = 1
      }
    }
    assertEquals(1, maxRun)

    // Starting energy 30 + 50 recovery = 80; 4+4 drills (-8 each = -64) + 4 rest (+15 each = +60) interleaved -> 76.
    val effortPlan =
      MonthlyPlan(
        drill1Points = 4,
        drill2Points = 4,
        drill1Group = AttributeGroup.PASSING_AND_SET_PIECES,
        drill2Group = AttributeGroup.BALL_CONTROL,
        restPoints = 4,
      )
    val save = baseSave(energy = 30, plan = effortPlan)
    val output = simulator.simulateMonth(save, "2027-02-01T00:00:00Z", object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.999999 // never triggers injury
    })
    assertEquals(80, output.report.startEnergy)
    assertEquals(76, output.report.endEnergy)
    assertEquals("2027-02-01", output.updatedSave.player.gameDate)
    assertEquals(12, output.updatedSave.player.age)
  }

  @Test
  fun `age increments every January`() {
    val simulator = loadSimulator()
    val decSave = baseSave(gameDate = "2027-12-01", age = 12)
    val janResult = simulator.simulateMonth(decSave, "2028-01-01T00:00:00Z", Random(42))
    assertEquals("2028-01-01", janResult.updatedSave.player.gameDate)
    assertEquals(13, janResult.updatedSave.player.age)
    assertEquals("January 2028", GameCalendar.formatMonthYear(janResult.updatedSave.player.gameDate))

    val febResult = simulator.simulateMonth(janResult.updatedSave, "2028-02-01T00:00:00Z", Random(42))
    assertEquals("2028-02-01", febResult.updatedSave.player.gameDate)
    assertEquals(13, febResult.updatedSave.player.age)
  }

  @Test
  fun `neglect decay starts on 3rd consecutive skipped month and floors at 1`() {
    val simulator = loadSimulator()
    var save = baseSave(attrValue = 1, attrProgress = 0.02, plan = MonthlyPlan.defaultRest())
    val noInjuryRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.999999
    }

    // Month 1: streak = 1 -> no decay
    save = simulator.simulateMonth(save, "2027-02-01T00:00:00Z", noInjuryRng).updatedSave
    assertEquals(0.02, save.player.attributes.speed.pace.progress, 1e-9)

    // Month 2: streak = 2 -> no decay
    save = simulator.simulateMonth(save, "2027-03-01T00:00:00Z", noInjuryRng).updatedSave
    assertEquals(0.02, save.player.attributes.speed.pace.progress, 1e-9)

    // Month 3: streak = 3 -> decay applies; Speed 0.06 floors (1, 0.02) to (1, 0.0); Ball control 0.015 leaves 0.005
    save = simulator.simulateMonth(save, "2027-04-01T00:00:00Z", noInjuryRng).updatedSave
    assertEquals(1, save.player.attributes.speed.pace.value)
    assertEquals(0.0, save.player.attributes.speed.pace.progress, 1e-9)
    assertEquals(1, save.player.attributes.ballControl.firstTouch.value)
    assertEquals(0.005, save.player.attributes.ballControl.firstTouch.progress, 1e-9)

    // Borrow whole point when value > 1 and progress drops below 0.0
    val borrowed = MonthSimulator.applyNegativeProgress(AttributeValue(5, 0.01), 0.06)
    assertEquals(4, borrowed.value)
    assertEquals(0.95, borrowed.progress, 1e-9)
  }

  @Test
  fun `injury odds match yellow red and iron joints multipliers`() {
    assertEquals(0.0005, MonthSimulator.computeInjuryChance(TrainingIntensity.LIGHT.baseInjuryChance, EnergyBand.GREEN, false), 1e-12)
    assertEquals(0.003, MonthSimulator.computeInjuryChance(TrainingIntensity.NORMAL.baseInjuryChance, EnergyBand.YELLOW, false), 1e-12)
    assertEquals(0.02, MonthSimulator.computeInjuryChance(TrainingIntensity.INTENSE.baseInjuryChance, EnergyBand.RED, false), 1e-12)
    assertEquals(0.012, MonthSimulator.computeInjuryChance(TrainingIntensity.INTENSE.baseInjuryChance, EnergyBand.RED, true), 1e-12)
  }

  @Test
  fun `injured player heals 30 days skips drills and pauses neglect`() {
    val simulator = loadSimulator()
    val trainAll =
      MonthlyPlan(
        drill1Points = 6,
        drill2Points = 6,
        drill1Group = AttributeGroup.ATTACKING,
        drill2Group = AttributeGroup.PASSING_AND_SET_PIECES,
        restPoints = 3,
      )
    val noInjuryRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.999999
    }
    val save =
      baseSave(
        energy = 20,
        attrValue = 6,
        attrProgress = 0.2,
        plan = trainAll,
        injuries = listOf(Injury("inj_1", "Twisted ankle", InjurySeverity.MINOR, 25, 0)),
      ).copy(neglectStreaks = mapOf(AttributeGroup.SPEED to 3, AttributeGroup.ATTACKING to 2))

    val output = simulator.simulateMonth(save, "2027-02-01T00:00:00Z", noInjuryRng)
    assertTrue(output.updatedSave.player.injuries.isEmpty())
    assertEquals(listOf("Twisted ankle"), output.report.recoveredInjuryNames)
    // Injured month restores energy via Rest effort without drilling.
    assertEquals(0.2, output.updatedSave.player.attributes.attacking.shooting.progress, 1e-9)
    // Month had injured days -> neglect streak paused and NO decay on Speed (streak stayed 3, progress stayed 0.2).
    assertEquals(3, output.updatedSave.neglectStreaks[AttributeGroup.SPEED])
    assertEquals(0.2, output.updatedSave.player.attributes.speed.pace.progress, 1e-9)
    assertEquals("Take your recovery seriously.", output.report.comment)
  }

  @Test
  fun `major injury picks only physical attribute above 1 quick healer shortens and exact comments apply`() {
    val simulator = loadSimulator()
    val plan =
      MonthlyPlan(
        drill1Points = 6,
        drill2Points = 6,
        drill1Group = AttributeGroup.ATTACKING,
        drill2Group = AttributeGroup.PASSING_AND_SET_PIECES,
        restPoints = 0,
      )
    // Script RNG: call 1 = 0.0 (drill 1 injury check), call 2 = 0.92 (major >= 0.85), rawDays = 100.
    fun makeForceMajorRng(): Random = object : Random() {
      private var call = 0
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double {
        call += 1
        return when (call) {
          1 -> 0.0 // injury triggers on Drill 1
          2 -> 0.92 // major injury (>= 0.85)
          else -> 0.5
        }
      }
      override fun nextInt(from: Int, until: Int): Int = if (from == 60 && until == 241) 100 else from
    }

    val outputNoHealer = simulator.simulateMonth(baseSave(attrValue = 8, plan = plan), "2027-02-01T00:00:00Z", makeForceMajorRng())
    assertEquals(1, outputNoHealer.report.newInjuries.size)
    val injNoHealer = outputNoHealer.report.newInjuries.first()
    assertEquals(InjurySeverity.MAJOR, injNoHealer.severity)
    assertEquals(100, injNoHealer.daysRemaining)
    assertEquals(100, outputNoHealer.updatedSave.player.injuries.first().daysRemaining)
    assertEquals(0, outputNoHealer.updatedSave.player.injuries.first().recurrenceCount)
    assertNotNull(outputNoHealer.report.majorInjuryLossAttribute)
    assertEquals(7, outputNoHealer.updatedSave.player.attributes.valueOf(outputNoHealer.report.majorInjuryLossAttribute!!)!!.value)

    // Quick Healer: 100 * 0.75 = 75 rolled.
    val outputQuick = simulator.simulateMonth(baseSave(attrValue = 8, skills = listOf("quick_healer"), plan = plan), "2027-02-01T00:00:00Z", makeForceMajorRng())
    assertEquals(75, outputQuick.report.newInjuries.first().daysRemaining)
    assertEquals(75, outputQuick.updatedSave.player.injuries.first().daysRemaining)
    assertFalse(outputQuick.report.isSelfComment)
    assertEquals("Take your recovery seriously.", outputQuick.report.comment)

    // All physical attributes at 1 -> no physical attribute lost.
    val allOnes = baseSave(attrValue = 1, plan = plan)
    val onesOutput = simulator.simulateMonth(allOnes, "2027-02-01T00:00:00Z", makeForceMajorRng())
    assertEquals(null, onesOutput.report.majorInjuryLossAttribute)

    // Verify self comments priority & exact strings.
    val selfRest = simulator.simulateMonth(baseSave(tier = AcademyTier.NONE), "2027-02-01T00:00:00Z", Random(7))
    assertTrue(selfRest.report.isSelfComment)
    assertEquals("Nothing new yet. Keep going.", selfRest.report.comment)
    val coachTired =
      simulator.simulateMonth(
        baseSave(tier = AcademyTier.HIGH, attrValue = 6, attrProgress = 0.99, plan = plan),
        "2027-02-01T00:00:00Z",
        object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.999999
        },
      )
    assertEquals("You look tired. Rest matters.", coachTired.report.comment)
    val lightPlan =
      MonthlyPlan(
        drill1Points = 3,
        drill1Group = AttributeGroup.ATTACKING,
        restPoints = 12,
      )
    val coachProgress =
      simulator.simulateMonth(
        baseSave(tier = AcademyTier.HIGH, attrValue = 6, attrProgress = 0.99, plan = lightPlan),
        "2027-02-01T00:00:00Z",
        object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.999999
        },
      )
    assertEquals("Good work. It is starting to show.", coachProgress.report.comment)
    val selfInjured = simulator.simulateMonth(baseSave(tier = AcademyTier.NONE, injuries = listOf(Injury("i1", "Sore back", InjurySeverity.MINOR, 10, 0))), "2027-02-01T00:00:00Z", Random(1))
    assertEquals("I need to let this heal.", selfInjured.report.comment)
  }

  @Test
  fun `injuries json contains exact Stage 5 minor and major names`() {
    val moshi = Moshi.Builder().build()
    val injuriesJson = File("src/main/assets/injuries.json").readText()
    val parsed =
      moshi
        .adapter<List<InjuryDefinitionDto>>(
          Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
        )
        .fromJson(injuriesJson)!!
        .map { it.toDomain() }
    assertEquals(
      setOf("Twisted ankle", "Bruised knee", "Tight hamstring", "Sore back", "Bruised foot"),
      parsed.filter { it.severity == InjurySeverity.MINOR }.map { it.name }.toSet(),
    )
    assertEquals(
      setOf("Torn hamstring", "Broken foot", "Knee ligament injury"),
      parsed.filter { it.severity == InjurySeverity.MAJOR }.map { it.name }.toSet(),
    )
  }

  @Test
  fun `simulate 36 months for each starting place and report average attributes`() {
    val simulator = loadSimulator()
    val balancedPlan =
      MonthlyPlan(
        drill1Points = 6,
        drill2Points = 6,
        drill1Group = AttributeGroup.PASSING_AND_SET_PIECES,
        drill2Group = AttributeGroup.DEFENDING,
        restPoints = 3,
      )
    val runsPerTier = 200
    val outfieldKeys = AttributeKey.outfieldKeys
    val limitedGroups = setOf(AttributeGroup.DEFENDING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.MENTALITY)
    val avgByTier = mutableMapOf<AcademyTier, Double>()

    println("=== 36-Month Balanced Training Simulation (start avg=6.00, $runsPerTier careers/tier) ===")
    for (tier in listOf(AcademyTier.HIGH, AcademyTier.MID, AcademyTier.HOME_TEAM, AcademyTier.NONE)) {
      val rng = Random(2027L + tier.ordinal)
      var totalAvg = 0.0
      var totalLimitedAvg = 0.0
      var totalUnlimitedAvg = 0.0
      var totalInjuries = 0

      repeat(runsPerTier) {
        var save = baseSave(tier = tier, attrValue = 6, attrProgress = 0.0, plan = balancedPlan)
        repeat(36) {
          val out = simulator.simulateMonth(save, "2027-01-01T00:00:00Z", rng)
          save = out.updatedSave
          totalInjuries += out.report.newInjuries.size
        }
        val attrs = save.player.attributes
        val allVals = outfieldKeys.map { attrs.valueOf(it)!!.value }
        val limVals = outfieldKeys.filter { it.group in limitedGroups }.map { attrs.valueOf(it)!!.value }
        val unlimVals = outfieldKeys.filter { it.group !in limitedGroups }.map { attrs.valueOf(it)!!.value }
        totalAvg += allVals.average()
        totalLimitedAvg += limVals.average()
        totalUnlimitedAvg += unlimVals.average()
      }

      val meanAll = totalAvg / runsPerTier
      val meanLim = totalLimitedAvg / runsPerTier
      val meanUnlim = totalUnlimitedAvg / runsPerTier
      val meanInj = totalInjuries.toDouble() / runsPerTier
      avgByTier[tier] = meanAll
      println(
        "Tier=${tier.name.padEnd(9)} | avgAll=${"%.2f".format(meanAll)} | avgLimited=${"%.2f".format(meanLim)} | avgUnlimited=${"%.2f".format(meanUnlim)} | avgInjuries=${"%.2f".format(meanInj)}"
      )
    }

    // Verify expected ordering: HIGH > MID > HOME_TEAM > NONE
    assertTrue(avgByTier.getValue(AcademyTier.HIGH) > avgByTier.getValue(AcademyTier.MID))
    assertTrue(avgByTier.getValue(AcademyTier.MID) > avgByTier.getValue(AcademyTier.HOME_TEAM))
    assertTrue(avgByTier.getValue(AcademyTier.HOME_TEAM) > avgByTier.getValue(AcademyTier.NONE))
    assertTrue(abs(avgByTier.getValue(AcademyTier.HIGH) - 6.0) > 1.0)
  }
}
