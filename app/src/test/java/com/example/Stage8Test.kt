package com.example

import com.example.data.json.ClubDefinitionDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.ScenarioDefinitionDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.logic.Stage8Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveScenarioState
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.ContractSummary
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.QueuedFollowUp
import com.example.domain.model.SaveGame
import com.example.domain.model.ScenarioCondition
import com.example.domain.model.ScenarioDefinition
import com.example.domain.model.ScenarioEffectType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.valueOf
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class Stage8Test {

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String =
    File("src/main/assets/$name").readText(Charsets.UTF_8)

  private fun loadScenarios(): List<ScenarioDefinition> {
    val type = Types.newParameterizedType(List::class.java, ScenarioDefinitionDto::class.java)
    return moshi.adapter<List<ScenarioDefinitionDto>>(type)
      .fromJson(readAsset("scenarios.json"))!!
      .map { it.toDomain() }
  }

  private fun loadClubs(): List<ClubDefinition> {
    val type = Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
    return moshi.adapter<List<ClubDefinitionDto>>(type)
      .fromJson(readAsset("clubs.json"))!!
      .map { it.toDomain() }
  }

  private fun loadInjuries(): List<InjuryDefinition> {
    val type = Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
    return moshi.adapter<List<InjuryDefinitionDto>>(type)
      .fromJson(readAsset("injuries.json"))!!
      .map { it.toDomain() }
  }

  private fun loadSkills(): List<SpecialSkill> {
    val type = Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
    return moshi.adapter<List<SpecialSkillDto>>(type)
      .fromJson(readAsset("special_skills.json"))!!
      .map { it.toDomain() }
  }

  private fun loadMoments(): List<MatchMoment> {
    val type = Types.newParameterizedType(List::class.java, MatchMomentDto::class.java)
    return moshi.adapter<List<MatchMomentDto>>(type)
      .fromJson(readAsset("moments.json"))!!
      .map { it.toDomain() }
  }

  private fun loadCatalog(): TournamentCatalog =
    moshi.adapter(TournamentCatalogDto::class.java)
      .fromJson(readAsset("tournaments.json"))!!
      .toDomain()

  private fun loadComments(): List<MonthCommentTemplate> {
    val type = Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java)
    return moshi.adapter<List<MonthCommentTemplateDto>>(type)
      .fromJson(readAsset("comments.json"))!!
      .map { it.toDomain() }
  }

  private fun samplePlayer(
    age: Int = 14,
    date: String = "2029-01-01",
    money: Long = 200L,
    nationId: String = "england",
    attrValue: Int = 10,
    specialSkills: List<String> = emptyList(),
  ): Player =
    Player(
      firstName = "Liam",
      lastName = "Carter",
      nationalityId = nationId,
      position = Position.CM,
      archetypeId = "box_to_box",
      specialSkills = specialSkills,
      age = age,
      gameDate = date,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          attacking = AttackingAttributes(AttributeValue(attrValue), AttributeValue(attrValue)),
          defending = DefendingAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          speed = SpeedAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          powerAndFitness = PowerAndFitnessAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          mentality = MentalityAttributes(AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue), AttributeValue(attrValue)),
          goalkeeping = null,
        ),
      hiddenGrowthRate = 1.0,
      energy = 80,
      happiness = 70,
      school = 70,
      reputation = 10,
      hiddenScoutVisibility = 10,
      money = money,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.NONE,
      injuries = emptyList(),
    )

  private fun engine(): Stage8Engine {
    val s7 = Stage7Engine(loadClubs(), emptyList(), loadSkills())
    return Stage8Engine(loadScenarios(), loadInjuries(), loadSkills(), s7)
  }

  @Test
  fun `scenarios json has 45 scenarios and 10 follow-ups with every choice totaling 100 percent`() {
    val all = loadScenarios()
    val mains = all.filter { !it.isFollowUp }
    val followUps = all.filter { it.isFollowUp }
    assertEquals(45, mains.size)
    assertEquals(10, followUps.size)
    assertEquals((1..45).map { "s%02d".format(it) }, mains.map { it.id })
    assertEquals((1..10).map { "f%02d".format(it) }, followUps.map { it.id })

    val followUpIds = followUps.map { it.id }.toSet()
    for (scenario in all) {
      assertTrue("Scenario ${scenario.id} has no choices", scenario.choices.isNotEmpty())
      for (choice in scenario.choices) {
        val sum = choice.outcomes.sumOf { it.percent }
        assertEquals("Choice '${choice.label}' in ${scenario.id} sums to $sum", 100, sum)
        for (outcome in choice.outcomes) {
          for (effect in outcome.effects) {
            if (effect.type == ScenarioEffectType.FOLLOW_UP) {
              assertTrue("Missing follow-up ${effect.followUpId}", effect.followUpId in followUpIds)
            }
          }
        }
      }
    }
  }

  @Test
  fun `conditions check club, no club, job with activeJobId and age 15+, and school under 18`() {
    val eng = engine()
    val baseNoClub14 = SaveGame(savedAtIso = "2029-01-01T00:00:00Z", player = samplePlayer(age = 14), clubId = null, activeJobId = null)
    assertTrue(eng.isConditionMet(ScenarioCondition.ANY, baseNoClub14))
    assertTrue(eng.isConditionMet(ScenarioCondition.NO_CLUB, baseNoClub14))
    assertFalse(eng.isConditionMet(ScenarioCondition.CLUB, baseNoClub14))
    assertFalse(eng.isConditionMet(ScenarioCondition.JOB, baseNoClub14))
    assertTrue(eng.isConditionMet(ScenarioCondition.SCHOOL, baseNoClub14))

    val age15NoJob = baseNoClub14.copy(player = baseNoClub14.player.copy(age = 15), activeJobId = null)
    assertFalse(eng.isConditionMet(ScenarioCondition.JOB, age15NoJob))

    val age15WithJob = age15NoJob.copy(activeJobId = "paper_round")
    assertTrue(eng.isConditionMet(ScenarioCondition.JOB, age15WithJob))

    val age18WithClub = baseNoClub14.copy(player = baseNoClub14.player.copy(age = 18), clubId = "eng_c_1")
    assertFalse(eng.isConditionMet(ScenarioCondition.NO_CLUB, age18WithClub))
    assertTrue(eng.isConditionMet(ScenarioCondition.CLUB, age18WithClub))
    assertFalse(eng.isConditionMet(ScenarioCondition.SCHOOL, age18WithClub))
  }

  @Test
  fun `once-only use prevents any seen scenario from appearing again`() {
    val eng = engine()
    val allMainIds = eng.getAllScenarios().filter { !it.isFollowUp }.map { it.id }
    val saveAllSeen =
      SaveGame(
        savedAtIso = "2029-01-01T00:00:00Z",
        player = samplePlayer(age = 14),
        seenScenarioIds = allMainIds,
      )
    val rolled = eng.rollScenarioForMonth(saveAllSeen, "2029-01-01T00:00:00Z", rng = Random(1))
    assertNull(rolled.activeScenario)
    assertEquals("2029-01-01", rolled.scenarioRolledForDate)
  }

  @Test
  fun `follow-up queue prioritizes earliest eligible due entry, ignores 25 percent chance, and leaves ineligible waiting`() {
    val eng = engine()
    val save =
      SaveGame(
        savedAtIso = "2029-06-01T00:00:00Z",
        player = samplePlayer(age = 14, date = "2029-06-01"),
        clubId = null, // f03 requires CLUB so it must wait!
        followUpQueue =
          listOf(
            QueuedFollowUp(scenarioId = "f03", dueDate = "2029-04-01"), // ineligible (CLUB)
            QueuedFollowUp(scenarioId = "f02", dueDate = "2029-06-01"), // eligible (ANY)
            QueuedFollowUp(scenarioId = "f01", dueDate = "2029-05-01"), // earliest eligible (ANY)
          ),
      )
    // Use RNG that would normally fail the 25% roll (always >= 0.25)
    val rolled = eng.rollScenarioForMonth(save, "2029-06-01T00:00:00Z", rng = AlwaysHighRandom())
    assertNotNull(rolled.activeScenario)
    assertEquals("f01", rolled.activeScenario?.scenarioId)
    assertTrue("f01" in rolled.seenScenarioIds)
    // f03 stays queued waiting for a club; f02 stays queued for next month!
    assertEquals(listOf("f03", "f02"), rolled.followUpQueue.map { it.scenarioId })
  }

  @Test
  fun `no rerolls when rolling twice in same month, resolving twice, or after pro contract signed`() {
    val eng = engine()
    val initial = SaveGame(savedAtIso = "2029-01-01T00:00:00Z", player = samplePlayer(age = 14))
    val rolled = eng.rollScenarioForMonth(initial, "2029-01-01T00:00:00Z", rng = AlwaysHighRandom())
    assertNull(rolled.activeScenario)
    assertEquals("2029-01-01", rolled.scenarioRolledForDate)

    // Calling again same month must NOT reroll even with a low RNG.
    val secondAttempt = eng.rollScenarioForMonth(rolled, "2029-01-01T00:00:00Z", rng = AlwaysLowRandom())
    assertNull(secondAttempt.activeScenario)

    // Resolving a scenario twice keeps identical outcome and summary.
    val withActive =
      initial.copy(activeScenario = ActiveScenarioState(scenarioId = "s01", seed = 42L), seenScenarioIds = listOf("s01"))
    val resolvedOnce = eng.resolveChoice(withActive, choiceIndex = 0, savedAtIso = "2029-01-01T00:00:00Z")
    assertTrue(resolvedOnce.activeScenario!!.isResolved)
    val resolvedTwice = eng.resolveChoice(resolvedOnce, choiceIndex = 2, savedAtIso = "2029-01-01T00:00:00Z")
    assertEquals(resolvedOnce, resolvedTwice)

    // Pro contract signed stops scenarios completely.
    val signed =
      initial.copy(
        signedProContract =
          ContractSummary("eng_a_1", "Club", "england", ClubTier.A, 40_000L, 17, "2032-01-01", 20, 1, 8.2, 50, 70, 80)
      )
    val afterSigned = eng.rollScenarioForMonth(signed, "2032-02-01T00:00:00Z", rng = AlwaysLowRandom())
    assertNull(afterSigned.activeScenario)
    assertNull(afterSigned.scenarioRolledForDate)
  }

  @Test
  fun `guaranteed money cost disables choice when unaffordable while partial cost stays enabled and clamps at zero`() {
    val eng = engine()
    val s05 = eng.getScenario("s05")!! // Boots (M-100 all), Bus fare (M-60 all), Borrow boots (0), Walk (0)
    val poor = samplePlayer(money = 50L)
    assertFalse(eng.isChoiceEnabled(s05.choices[0], poor)) // Boots needs 100
    assertFalse(eng.isChoiceEnabled(s05.choices[1], poor)) // Bus fare needs 60
    assertTrue(eng.isChoiceEnabled(s05.choices[2], poor))
    assertEquals("Not enough money", eng.disabledReason(s05.choices[0], poor))

    val wealthy = samplePlayer(money = 100L)
    assertTrue(eng.isChoiceEnabled(s05.choices[0], wealthy))
    assertTrue(eng.isChoiceEnabled(s05.choices[1], wealthy))

    // s04 "Ask your parents to help" only costs M-100 in 1 of 2 outcomes -> enabled even at R0.
    val s04 = eng.getScenario("s04")!!
    val broke = samplePlayer(money = 0L)
    assertTrue(eng.isChoiceEnabled(s04.choices[2], broke))
  }

  @Test
  fun `club effects omitted without club, F clamps and clears on next match, and attribute progress carries whole points`() {
    val eng = engine()
    // s01 choice 1 "Show off" can give V-2,A-3. Without a club, A must do nothing and be omitted from summary.
    val noClubSave =
      SaveGame(
        savedAtIso = "2029-01-01T00:00:00Z",
        player = samplePlayer(age = 14, attrValue = 10),
        clubId = null,
        teammateHarmony = 50,
        activeScenario = ActiveScenarioState(scenarioId = "s01", seed = 1L),
        seenScenarioIds = listOf("s01"),
      )
    var foundHarmonyOutcome = false
    for (seed in 0L..50L) {
      val s = noClubSave.copy(activeScenario = ActiveScenarioState("s01", seed))
      val res = eng.resolveChoice(s, choiceIndex = 1, savedAtIso = "2029-01-01T00:00:00Z")
      if (res.activeScenario?.chosenOutcomeIndex == 1) {
        assertEquals(50, res.teammateHarmony)
        assertFalse(res.activeScenario!!.resultSummary!!.contains("Harmony"))
        foundHarmonyOutcome = true
        break
      }
    }
    assertTrue(foundHarmonyOutcome)

    // F clamps to -15..+15 and applies to every moment of next match, then clears.
    val matchEngine = MatchEngine(loadMoments(), loadCatalog().commentary, loadSkills(), loadInjuries())
    val baseMatch = matchEngine.startMatch("m1", samplePlayer(), FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "Street", false, null, seed = 99L, scenarioSuccessModifier = 0)
    val boostedMatch = matchEngine.startMatch("m1", samplePlayer(), FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "Street", false, null, seed = 99L, scenarioSuccessModifier = 12)
    val moment = matchEngine.currentMoment(baseMatch)!!
    val basePct = matchEngine.computeSuccessPercent(samplePlayer(), baseMatch, moment.choices[0], FormLevel.AVERAGE)
    val boostedPct = matchEngine.computeSuccessPercent(samplePlayer(), boostedMatch, moment.choices[0], FormLevel.AVERAGE)
    assertEquals((basePct + 12).coerceIn(5, 95), boostedPct)

    // Direct attribute progress carries whole point cleanly (0.8 + 0.4 -> value+1, progress 0.2).
    val pWithProgress = samplePlayer(attrValue = 10).let { p ->
      p.copy(attributes = p.attributes.copy(mentality = p.attributes.mentality.copy(composure = AttributeValue(10, 0.8))))
    }
    val progSave = SaveGame(savedAtIso = "2029-01-01T00:00:00Z", player = pWithProgress, clubId = "eng_c_1")
    var carried = false
    for (seed in 0L..20L) {
      val res = eng.resolveChoice(progSave.copy(activeScenario = ActiveScenarioState("s08", seed)), 0, "2029-01-01T00:00:00Z")
      if (res.activeScenario?.chosenOutcomeIndex == 0) {
        val comp = res.player.attributes.valueOf(AttributeKey.COMPOSURE)!!
        assertEquals(11, comp.value)
        assertEquals(0.2, comp.progress, 0.001)
        assertTrue(res.activeScenario!!.resultSummary!!.contains("Composure +1"))
        carried = true
        break
      }
    }
    assertTrue(carried)
  }

  @Test
  fun `coordinator pauses at start of month before energy or decay when scenario triggers`() {
    val s7 = Stage7Engine(loadClubs(), emptyList(), loadSkills())
    val s8 = engine()
    val matchEngine = MatchEngine(loadMoments(), loadCatalog().commentary, loadSkills(), loadInjuries())
    val coordinator =
      Stage6MonthCoordinator(
        specialSkills = loadSkills(),
        injuryDefinitions = loadInjuries(),
        commentTemplates = loadComments(),
        jobs = emptyList(),
        tournamentCatalog = loadCatalog(),
        matchEngine = matchEngine,
        stage7Engine = s7,
        stage8Engine = s8,
      )
    val initial = SaveGame(savedAtIso = "2029-01-01T00:00:00Z", player = samplePlayer(age = 14).copy(energy = 40, school = 70))
    // Find a seed that triggers a scenario on month start.
    var triggered: SaveGame? = null
    for (seed in 0L..100L) {
      val out = coordinator.startOrResumeMonth(initial, "2029-01-01T00:00:00Z", seed = seed)
      if (out.activeScenario != null) {
        triggered = out
        break
      }
    }
    assertNotNull(triggered)
    assertNull(triggered!!.activeMonthRun)
    assertEquals(40, triggered.player.energy) // No recovery yet
    assertEquals(70, triggered.player.school) // No decay yet
  }

  private class AlwaysHighRandom : Random() {
    override fun nextBits(bitCount: Int): Int = (1 shl bitCount) - 1
    override fun nextDouble(): Double = 0.99
    override fun nextInt(until: Int): Int = until - 1
  }

  private class AlwaysLowRandom : Random() {
    override fun nextBits(bitCount: Int): Int = 0
    override fun nextDouble(): Double = 0.0
    override fun nextInt(until: Int): Int = 0
  }
}
