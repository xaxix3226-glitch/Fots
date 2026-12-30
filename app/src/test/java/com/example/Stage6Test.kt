package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.JobDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentChoice
import com.example.domain.model.MomentGroup
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TournamentOffer
import com.example.domain.repository.SaveLoadResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class Stage6Test {

  @get:Rule
  val tempDir = TemporaryFolder()

  private data class LoadedAssets(
    val moments: List<MatchMoment>,
    val jobs: List<JobDefinition>,
    val tournaments: TournamentCatalog,
    val skills: List<SpecialSkill>,
    val injuries: List<InjuryDefinition>,
    val comments: List<MonthCommentTemplate>,
  )

  private fun loadAssets(): LoadedAssets {
    val moshi = Moshi.Builder().build()
    val moments =
      moshi
        .adapter<List<MatchMomentDto>>(Types.newParameterizedType(List::class.java, MatchMomentDto::class.java))
        .fromJson(File("src/main/assets/moments.json").readText())!!
        .map { it.toDomain() }
    val jobs =
      moshi
        .adapter<List<JobDefinitionDto>>(Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java))
        .fromJson(File("src/main/assets/jobs.json").readText())!!
        .map { it.toDomain() }
    val tournaments =
      moshi
        .adapter(TournamentCatalogDto::class.java)
        .fromJson(File("src/main/assets/tournaments.json").readText())!!
        .toDomain()
    val skills =
      moshi
        .adapter<List<SpecialSkillDto>>(Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java))
        .fromJson(File("src/main/assets/special_skills.json").readText())!!
        .map { it.toDomain() }
    val injuries =
      moshi
        .adapter<List<InjuryDefinitionDto>>(Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java))
        .fromJson(File("src/main/assets/injuries.json").readText())!!
        .map { it.toDomain() }
    val comments =
      moshi
        .adapter<List<MonthCommentTemplateDto>>(Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java))
        .fromJson(File("src/main/assets/comments.json").readText())!!
        .map { it.toDomain() }
    return LoadedAssets(moments, jobs, tournaments, skills, injuries, comments)
  }

  private fun makeCoordinator(assets: LoadedAssets = loadAssets()): Stage6MonthCoordinator {
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    return Stage6MonthCoordinator(
      specialSkills = assets.skills,
      injuryDefinitions = assets.injuries,
      commentTemplates = assets.comments,
      jobs = assets.jobs,
      tournamentCatalog = assets.tournaments,
      matchEngine = engine,
    )
  }

  private fun baseAttrs(value: Int = 8, progress: Double = 0.0, isGk: Boolean = false): PlayerAttributes =
    PlayerAttributes(
      ballControl = BallControlAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      attacking = AttackingAttributes(AttributeValue(value, progress), AttributeValue(value, progress)),
      defending = DefendingAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      speed = SpeedAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      powerAndFitness = PowerAndFitnessAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      mentality = MentalityAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress)),
      goalkeeping =
        if (isGk) GoalkeeperAttributes(AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress), AttributeValue(value, progress))
        else null,
    )

  private fun sampleSave(
    position: Position = Position.ST,
    age: Int = 15,
    gameDate: String = "2027-06-01",
    energy: Int = 100,
    happiness: Int = 70,
    school: Int = 70,
    money: Long = 200L,
    wealth: FamilyWealth = FamilyWealth.COMFORTABLE,
    reputation: Int = 0,
    skills: List<String> = emptyList(),
    attrValue: Int = 8,
    plan: MonthlyPlan = MonthlyPlan.defaultRest(),
    activeJobId: String? = null,
    tournamentsBlocked: Boolean = false,
  ): SaveGame =
    SaveGame(
      savedAtIso = "2027-06-01T00:00:00Z",
      player =
        Player(
          firstName = "Thabo",
          lastName = "Mokoena",
          nationalityId = "south_africa",
          position = position,
          archetypeId = "st_poacher",
          specialSkills = skills,
          age = age,
          gameDate = gameDate,
          attributes = baseAttrs(value = attrValue, isGk = position.isGoalkeeper),
          hiddenGrowthRate = 1.0,
          energy = energy,
          happiness = happiness,
          school = school,
          reputation = reputation,
          hiddenScoutVisibility = 0,
          money = money,
          familyWealth = wealth,
          academyTier = AcademyTier.MID,
          injuries = emptyList(),
        ),
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = true,
      trainingPlan = plan,
      activeJobId = activeJobId,
      tournamentsBlockedBySchool = tournamentsBlocked,
    )

  @Test
  fun `stage 6 json assets match exact counts and strings`() {
    val assets = loadAssets()
    assertEquals(54, assets.moments.size)
    assertEquals(10, assets.moments.count { it.group == MomentGroup.ATT })
    assertEquals(11, assets.moments.count { it.group == MomentGroup.DEF })
    assertEquals(11, assets.moments.count { it.group == MomentGroup.MID })
    assertEquals(11, assets.moments.count { it.group == MomentGroup.WIDE })
    assertEquals(11, assets.moments.count { it.group == MomentGroup.GK })

    assertEquals(14, assets.jobs.size)
    val tutor = assets.jobs.first { it.id == "tutor" }
    assertEquals(70, tutor.minSchool)
    val kidsCoach = assets.jobs.first { it.id == "kids_coach" }
    assertEquals(0.05, kidsCoach.monthlyLeadershipGain, 1e-9)

    assertEquals(
      listOf("Township Cup", "Street Kings", "Sunday Fives", "Neighbourhood Shield", "Holiday Challenge"),
      assets.tournaments.names,
    )
    assertEquals("We're under way.", assets.tournaments.commentary.kickoff)
    assertEquals("Your side scores!", assets.tournaments.commentary.goalFor)
    assertEquals("They've scored.", assets.tournaments.commentary.goalAgainst)
    assertEquals("Half time.", assets.tournaments.commentary.halfTime)
    assertEquals("Full time.", assets.tournaments.commentary.fullTime)
  }

  @Test
  fun `form calculation uses 5-4-3-2-1 weights exact thresholds and 90-day reset`() {
    assertEquals(FormLevel.AVERAGE, FormLevel.fromRatings(emptyList()))
    assertEquals(FormLevel.POOR, FormLevel.fromRatings(listOf(5.0, 5.0, 5.0, 5.0, 5.0)))
    assertEquals(FormLevel.AVERAGE, FormLevel.fromRatings(listOf(6.0, 6.0)))
    assertEquals(FormLevel.GOOD, FormLevel.fromRatings(listOf(7.0, 7.0)))
    assertEquals(FormLevel.EXCELLENT, FormLevel.fromRatings(listOf(8.0, 8.0)))

    // Weighted check: newest 8.0 (w=5), older 4.0 (w=4) -> (40+16)/9 = 6.22 -> AVERAGE
    assertEquals(FormLevel.AVERAGE, FormLevel.fromRatings(listOf(8.0, 4.0)))
    // Reverse: newest 4.0 (w=5), older 8.0 (w=4) -> (20+32)/9 = 5.77 -> AVERAGE
    assertEquals(FormLevel.AVERAGE, FormLevel.fromRatings(listOf(4.0, 8.0)))

    val saveRecent = sampleSave().copy(recentMatchRatings = listOf(9.0, 9.0), daysSinceLastMatch = 60)
    assertEquals(FormLevel.EXCELLENT, saveRecent.currentForm)
    val saveReset = saveRecent.copy(daysSinceLastMatch = 90)
    assertEquals(FormLevel.AVERAGE, saveReset.currentForm)
  }

  @Test
  fun `expected moment counts respect position factor reversed defense diff and red energy`() {
    val midCount =
      MatchEngine.computeExpectedMomentCount(
        group = MomentGroup.MID,
        positioning = 10,
        anticipation = 10,
        workRate = 10,
        teamStrength = 10,
        opponentStrength = 10,
        form = FormLevel.AVERAGE,
        energyBand = EnergyBand.GREEN,
      )
    val gkCount =
      MatchEngine.computeExpectedMomentCount(
        group = MomentGroup.GK,
        positioning = 10,
        anticipation = 10,
        workRate = 10,
        teamStrength = 10,
        opponentStrength = 10,
        form = FormLevel.AVERAGE,
        energyBand = EnergyBand.GREEN,
      )
    assertTrue(midCount > gkCount)
    assertEquals(0.7 / 1.2, gkCount / midCount, 1e-6)

    val redCount =
      MatchEngine.computeExpectedMomentCount(
        group = MomentGroup.MID,
        positioning = 10,
        anticipation = 10,
        workRate = 10,
        teamStrength = 10,
        opponentStrength = 10,
        form = FormLevel.AVERAGE,
        energyBand = EnergyBand.RED,
      )
    assertEquals(0.6, redCount / midCount, 1e-6)

    // Defenders face MORE moments when opponent is stronger.
    val defVsStrong =
      MatchEngine.computeExpectedMomentCount(MomentGroup.DEF, 10, 10, 10, 6, 12, FormLevel.AVERAGE, EnergyBand.GREEN)
    val defVsWeak =
      MatchEngine.computeExpectedMomentCount(MomentGroup.DEF, 10, 10, 10, 12, 6, FormLevel.AVERAGE, EnergyBand.GREEN)
    assertTrue(defVsStrong > defVsWeak)

    // Attackers face MORE moments when their own team is stronger.
    val attWithStrongTeam =
      MatchEngine.computeExpectedMomentCount(MomentGroup.ATT, 10, 10, 10, 12, 6, FormLevel.AVERAGE, EnergyBand.GREEN)
    val attWithWeakTeam =
      MatchEngine.computeExpectedMomentCount(MomentGroup.ATT, 10, 10, 10, 6, 12, FormLevel.AVERAGE, EnergyBand.GREEN)
    assertTrue(attWithStrongTeam > attWithWeakTeam)
  }

  @Test
  fun `match moments never repeat and Big Game gives +8 in finals only`() {
    val assets = loadAssets()
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val save = sampleSave(skills = listOf("big_game"), attrValue = 10)

    val normalMatch = engine.startMatch("m1", save.player, FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "Street", false, null, 123L)
    val finalMatch = engine.startMatch("m2", save.player, FormLevel.AVERAGE, MatchContextType.TOURNAMENT_MATCH, "Final", true, null, 123L)

    // No repeated moment IDs in any match.
    val ids = normalMatch.schedule.map { it.momentId }
    assertEquals(ids.size, ids.toSet().size)

    val sampleChoice = MomentChoice("Shoot", AttributeKey.SHOOTING, ChoiceRisk.M)
    val normalPct = engine.computeSuccessPercent(save.player, normalMatch, sampleChoice, FormLevel.AVERAGE)
    val finalPct = engine.computeSuccessPercent(save.player, finalMatch, sampleChoice, FormLevel.AVERAGE)
    assertEquals(normalPct + 8, finalPct)
  }

  @Test
  fun `saving mid-match and reloading resumes identically with zero rerolls`() = runTest {
    val assets = loadAssets()
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val base = sampleSave(attrValue = 9)

    val started = engine.startMatch("street_1", base.player, FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "Street match", false, null, 999888777L)
    assertTrue(started.schedule.size >= 2)

    val afterOneContinuous = engine.resolveCurrentMoment(base.player, started, 0, FormLevel.AVERAGE)
    val savedMidMatch = base.copy(activeTournamentMatch = afterOneContinuous)
    repo.writeSave(savedMidMatch)

    val reloaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertNotNull(reloaded.activeTournamentMatch)
    assertEquals(afterOneContinuous, reloaded.activeTournamentMatch)

    val restFromContinuous = engine.simRest(base.player, afterOneContinuous, FormLevel.AVERAGE)
    val restFromReloaded = engine.simRest(reloaded.player, reloaded.activeTournamentMatch!!, FormLevel.AVERAGE)
    assertEquals(restFromContinuous, restFromReloaded)
    assertEquals(restFromContinuous.rating, restFromReloaded.rating, 1e-9)
    assertEquals(restFromContinuous.teamGoals, restFromReloaded.teamGoals)
    assertEquals(restFromContinuous.oppGoals, restFromReloaded.oppGoals)
  }

  @Test
  fun `money allowances job pay and coach sponsorship work accurately`() {
    val coordinator = makeCoordinator()
    assertEquals(20L, Stage6MonthCoordinator.allowanceFor(FamilyWealth.STRUGGLING))
    assertEquals(80L, Stage6MonthCoordinator.allowanceFor(FamilyWealth.COMFORTABLE))
    assertEquals(250L, Stage6MonthCoordinator.allowanceFor(FamilyWealth.WEALTHY))

    val job = coordinator.getJob("kids_coach")!!
    val saveWithJob =
      sampleSave(
        wealth = FamilyWealth.STRUGGLING,
        money = 10L,
        activeJobId = job.id,
        plan = MonthlyPlan.defaultRest().sanitizedForPosition(Position.ST, job.slots, 15),
      )
    val afterMonth = coordinator.startOrResumeMonth(saveWithJob, "2027-07-01T00:00:00Z", seed = 77L)
    // Allowance (20) + Kids' coach pay (200) = 220 -> 10 + 220 = 230
    assertEquals(230L, afterMonth.player.money)
    assertEquals(220L, afterMonth.lastMonthReport?.moneyDelta)
    assertEquals(0.05, afterMonth.player.attributes.mentality.leadership.progress, 1e-6)

    // Struggling player with rep >= 10 can enter tournament even with money < entryFee (20% coach pays).
    val offer = TournamentOffer("t1", "Township Cup", 3, 100L)
    val poorRep = sampleSave(wealth = FamilyWealth.STRUGGLING, money = 0L, reputation = 10)
    assertTrue(coordinator.canEnterTournament(poorRep, offer).first)
    val poorNoRep = sampleSave(wealth = FamilyWealth.STRUGGLING, money = 0L, reputation = 5)
    assertFalse(coordinator.canEnterTournament(poorNoRep, offer).first)

    val forceCoachRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.10 // < 0.20
    }
    val entered = coordinator.enterTournament(poorRep, offer, "2027-06-01T00:00:00Z", forceCoachRng)
    assertTrue(entered is Stage6MonthCoordinator.EnterTournamentResult.Entered)
    val state = (entered as Stage6MonthCoordinator.EnterTournamentResult.Entered)
    assertTrue(state.paidByCoach)
    assertEquals(0L, state.updatedSave.player.money)
  }

  @Test
  fun `school report card Fast Learner block hysteresis and age 18 stop work`() {
    val coordinator = makeCoordinator()

    // June report card with Fast Learner (4.5/study slot -> 2 slots = +9, minus 4 monthly decay = +5 -> 75)
    val studyPlan = MonthlyPlan(slots = List(2) { PlanSlot.STUDY } + List(14) { PlanSlot.REST })
    val juneSave = sampleSave(age = 15, gameDate = "2027-06-01", school = 70, skills = listOf("fast_learner"), plan = studyPlan)
    val afterJune = coordinator.startOrResumeMonth(juneSave, "2027-07-01T00:00:00Z", seed = 42L)
    assertEquals(75, afterJune.player.school)
    assertNotNull(afterJune.lastMonthReport?.reportCard)
    assertEquals("June", afterJune.lastMonthReport!!.reportCard!!.monthName)
    assertEquals(75, afterJune.lastMonthReport?.reportCard?.score)
    assertEquals("Good", afterJune.lastMonthReport?.reportCard?.band)
    assertFalse(afterJune.tournamentsBlockedBySchool)

    // School < 40 blocks tournaments; stays blocked at 42; clears at >= 45.
    val lowSchool = sampleSave(age = 15, gameDate = "2027-11-01", school = 40)
    val afterLow = coordinator.startOrResumeMonth(lowSchool, "2027-12-01T00:00:00Z", seed = 42L)
    assertEquals(36, afterLow.player.school)
    assertTrue(afterLow.tournamentsBlockedBySchool)
    assertEquals("Struggling", afterLow.lastMonthReport!!.reportCard!!.band)

    // Recover to 42 (still blocked because threshold to unblock is 45).
    val study3 = MonthlyPlan(slots = List(3) { PlanSlot.STUDY } + List(13) { PlanSlot.REST })
    val stillBlocked = coordinator.startOrResumeMonth(afterLow.copy(trainingPlan = study3), "2028-01-01T00:00:00Z", seed = 42L)
    assertEquals(41, stillBlocked.player.school)
    assertTrue(stillBlocked.tournamentsBlockedBySchool)

    // Recover to 46 -> unblocked!
    val unblocked = coordinator.startOrResumeMonth(stillBlocked.copy(trainingPlan = study3), "2028-02-01T00:00:00Z", seed = 42L)
    assertEquals(46, unblocked.player.school)
    assertFalse(unblocked.tournamentsBlockedBySchool)

    // At age 18, school decay, report cards, and tournament blocks stop permanently.
    val adult = sampleSave(age = 18, gameDate = "2030-06-01", school = 20, tournamentsBlocked = true)
    val afterAdult = coordinator.startOrResumeMonth(adult, "2030-07-01T00:00:00Z", seed = 42L)
    assertEquals(20, afterAdult.player.school)
    assertNull(afterAdult.lastMonthReport?.reportCard)
    assertNull(afterAdult.lastMonthReport?.schoolAfter)
    assertFalse(afterAdult.tournamentsBlockedBySchool)
  }

  @Test
  fun `happiness below 40 applies 0_8 multiplier to all gains`() {
    val assets = loadAssets()
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)

    val happy = sampleSave(happiness = 70)
    val sad = sampleSave(happiness = 30)
    val mHappy = engine.startMatch("h1", happy.player, FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "S", false, null, 111L)
    val mSad = engine.startMatch("h2", sad.player, FormLevel.AVERAGE, MatchContextType.STREET_MATCH, "S", false, null, 111L)
    val fHappy = engine.simRest(happy.player, mHappy, FormLevel.AVERAGE)
    val fSad = engine.simRest(sad.player, mSad, FormLevel.AVERAGE)

    val happyDec = fHappy.attributeGains.getValue(AttributeKey.DECISIONS)
    val sadDec = fSad.attributeGains.getValue(AttributeKey.DECISIONS)
    assertEquals(0.8, sadDec / happyDec, 1e-6)

    // Training gain check via Stage6MonthCoordinator (1 Attacking slot, same seed, no injury).
    val coordinator = makeCoordinator(assets)
    val trainOne = MonthlyPlan(slots = listOf(PlanSlot.train(AttributeGroup.ATTACKING)) + List(15) { PlanSlot.REST })
    // Start sad player at happiness=10 so after -3 decay and interleaved Rest slots (+2 each) it is still < 40.
    val afterHappyTrain = coordinator.startOrResumeMonth(sampleSave(happiness = 80, plan = trainOne), "2027-07-01T00:00:00Z", seed = 555L)
    val afterSadTrain = coordinator.startOrResumeMonth(sampleSave(happiness = 10, plan = trainOne), "2027-07-01T00:00:00Z", seed = 555L)
    val happyGain = afterHappyTrain.player.attributes.attacking.shooting.progress
    val sadGain = afterSadTrain.player.attributes.attacking.shooting.progress
    assertTrue(happyGain > 0.0)
    assertEquals(0.8, sadGain / happyGain, 1e-6)
  }
}
