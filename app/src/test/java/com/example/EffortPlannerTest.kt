package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.JobDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.AcademyWeeklyEngine
import com.example.domain.logic.EffortPlannerEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MonthSimulator
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.logic.SchoolRules
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AcademyWeeklyState
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.EFFORT_DRILL_ENERGY_COST
import com.example.domain.model.EFFORT_REST_ENERGY_RESTORE
import com.example.domain.model.EnergyBand
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.JobDefinition
import com.example.domain.model.MONTHLY_EFFORT_BUDGET
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProRole
import com.example.domain.model.RelationshipRole
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.TournamentCatalog
import com.example.domain.repository.SaveLoadResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class EffortPlannerTest {

  @get:Rule
  val tempDir = TemporaryFolder()

  private data class Assets(
    val clubs: List<ClubDefinition>,
    val archetypes: List<Archetype>,
    val skills: List<SpecialSkill>,
    val moments: List<MatchMoment>,
    val jobs: List<JobDefinition>,
    val tournaments: TournamentCatalog,
    val injuries: List<InjuryDefinition>,
    val comments: List<MonthCommentTemplate>,
  )

  private fun v(value: Int = 8, progress: Double = 0.0) = AttributeValue(value, progress)

  private fun loadAssets(): Assets {
    val moshi = Moshi.Builder().build()
    val clubs =
      moshi.adapter<List<ClubDefinitionDto>>(Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java))
        .fromJson(File("src/main/assets/clubs.json").readText())!!.map { it.toDomain() }
    val archetypes =
      moshi.adapter<List<ArchetypeDto>>(Types.newParameterizedType(List::class.java, ArchetypeDto::class.java))
        .fromJson(File("src/main/assets/archetypes.json").readText())!!.map { it.toDomain() }
    val skills =
      moshi.adapter<List<SpecialSkillDto>>(Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java))
        .fromJson(File("src/main/assets/special_skills.json").readText())!!.map { it.toDomain() }
    val moments =
      moshi.adapter<List<MatchMomentDto>>(Types.newParameterizedType(List::class.java, MatchMomentDto::class.java))
        .fromJson(File("src/main/assets/moments.json").readText())!!.map { it.toDomain() }
    val jobs =
      moshi.adapter<List<JobDefinitionDto>>(Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java))
        .fromJson(File("src/main/assets/jobs.json").readText())!!.map { it.toDomain() }
    val tournaments =
      moshi.adapter(TournamentCatalogDto::class.java)
        .fromJson(File("src/main/assets/tournaments.json").readText())!!.toDomain()
    val injuries =
      moshi.adapter<List<InjuryDefinitionDto>>(Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java))
        .fromJson(File("src/main/assets/injuries.json").readText())!!.map { it.toDomain() }
    val comments =
      moshi.adapter<List<MonthCommentTemplateDto>>(Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java))
        .fromJson(File("src/main/assets/comments.json").readText())!!.map { it.toDomain() }
    return Assets(clubs, archetypes, skills, moments, jobs, tournaments, injuries, comments)
  }

  private fun makePlayer(
    position: Position = Position.ST,
    age: Int = 15,
    gameDate: String = "2027-06-01",
    tier: AcademyTier? = AcademyTier.MID,
    energy: Int = 75,
    happiness: Int = 70,
    money: Long = 200L,
    attrValue: Int = 8,
  ): Player =
    Player(
      firstName = "Lunga",
      lastName = "Khumalo",
      nationalityId = "south_africa",
      hometown = "Durban",
      position = position,
      archetypeId = if (position.isGoalkeeper) "gk_shot_stopper" else if (position == Position.ST) "st_poacher" else "mid_box_to_box",
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          attacking = AttackingAttributes(v(attrValue), v(attrValue)),
          defending = DefendingAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          speed = SpeedAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          powerAndFitness = PowerAndFitnessAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          mentality = MentalityAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue), v(attrValue)),
          goalkeeping = if (position.isGoalkeeper) GoalkeeperAttributes(v(attrValue), v(attrValue), v(attrValue), v(attrValue)) else null,
        ),
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = happiness,
      school = 70,
      reputation = 20,
      hiddenScoutVisibility = 10,
      money = money,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = tier,
      injuries = emptyList(),
    )

  private fun finishPendingMatch(save: SaveGame, matchEngine: MatchEngine): SaveGame {
    val activeRun = save.activeAcademyWeekRun
    if (activeRun?.pendingMatch != null) {
      val finished = matchEngine.simRest(save.player, activeRun.pendingMatch!!, save.currentForm)
      return save.copy(activeAcademyWeekRun = activeRun.copy(pendingMatch = finished))
    }
    val proRun = save.proCareer?.activeWeekRun
    if (proRun?.pendingMatch != null) {
      val finished = matchEngine.simRest(save.player, proRun.pendingMatch!!, save.currentForm)
      return save.copy(proCareer = save.proCareer!!.copy(activeWeekRun = proRun.copy(pendingMatch = finished)))
    }
    return save
  }

  private fun runAcademyWeek(
    save: SaveGame,
    coord: Stage6MonthCoordinator,
    matchEngine: MatchEngine,
    seed: Long,
  ): SaveGame {
    var cur = AcademyWeeklyEngine.startOrResumeWeek(save, coord, "2027-09-01T00:00:00Z", seed)
    repeat(10) {
      val run = cur.activeAcademyWeekRun ?: return cur
      if (run.pendingMatch != null) {
        cur = finishPendingMatch(cur, matchEngine)
        cur = AcademyWeeklyEngine.acknowledgePendingMatchAndContinue(cur, coord, "2027-09-01T00:00:00Z")
      } else {
        return cur
      }
    }
    return cur
  }

  private fun runProWeek(
    save: SaveGame,
    proEngine: ProCareerEngine,
    matchEngine: MatchEngine,
    seed: Long,
  ): SaveGame {
    var cur = proEngine.startOrResumeProTurn(save, "2032-08-01T00:00:00Z", seed)
    repeat(10) {
      val run = cur.proCareer?.activeWeekRun ?: return cur
      if (run.pendingMatch != null) {
        cur = finishPendingMatch(cur, matchEngine)
        cur = proEngine.acknowledgeProMatchAndContinue(cur, "2032-08-01T00:00:00Z")
      } else {
        return cur
      }
    }
    return cur
  }

  @Test
  fun `budget is 15 points and sanitizedForPosition gates job street and non-striker groups`() {
    assertEquals(15, MONTHLY_EFFORT_BUDGET)
    assertEquals(8, EFFORT_DRILL_ENERGY_COST)
    assertEquals(15, EFFORT_REST_ENERGY_RESTORE)
    assertTrue("School must remain frozen per Answer 1", SchoolRules.frozen)

    val under15JobPlan =
      MonthlyPlan(
        drill1Points = 5,
        drill2Points = 5,
        jobPoints = 3,
        streetMatchPoints = 2,
      )
    val sanitizedUnder15 =
      under15JobPlan.sanitizedForPosition(
        position = Position.GK,
        hasActiveJob = true,
        age = 14,
        isProMode = false,
      )
    assertEquals("Under 15 cannot hold job effort points", 0, sanitizedUnder15.jobPoints)
    assertEquals(AttributeGroup.GOALKEEPING, sanitizedUnder15.drill1Group)
    assertEquals(AttributeGroup.POWER_AND_FITNESS, sanitizedUnder15.drill2Group)

    val proSanitized =
      MonthlyPlan(
        drill1Points = 5,
        drill2Points = 5,
        jobPoints = 3,
        streetMatchPoints = 2,
      ).sanitizedForPosition(
        position = Position.CM,
        hasActiveJob = true,
        age = 18,
        isProMode = true,
      )
    assertEquals("Pro mode hides/strips job points", 0, proSanitized.jobPoints)
    assertEquals("Pro mode hides/strips street match points", 0, proSanitized.streetMatchPoints)
    assertEquals(AttributeGroup.PASSING_AND_SET_PIECES, proSanitized.drill1Group)

    val overBudgetRejected =
      runCatching {
        MonthlyPlan(drill1Points = 6, drill2Points = 6, restPoints = 4)
      }.isFailure
    assertTrue("Budget > 15 must fail invariant", overBudgetRejected)
  }

  @Test
  fun `drill injury risk is zero up to 3 pts then 1 percent per extra pt doubled on red energy`() {
    assertEquals(0.0, EffortPlannerEngine.drillInjuryChance(0, preDrillEnergy = 10, hasIronJoints = false), 1e-9)
    assertEquals(0.0, EffortPlannerEngine.drillInjuryChance(3, preDrillEnergy = 10, hasIronJoints = false), 1e-9)
    assertEquals(0.01, EffortPlannerEngine.drillInjuryChance(4, preDrillEnergy = 60, hasIronJoints = false), 1e-9)
    assertEquals(0.03, EffortPlannerEngine.drillInjuryChance(6, preDrillEnergy = 60, hasIronJoints = false), 1e-9)
    assertEquals(0.06, EffortPlannerEngine.drillInjuryChance(6, preDrillEnergy = 20, hasIronJoints = false), 1e-9)
    assertEquals(0.036, EffortPlannerEngine.drillInjuryChance(6, preDrillEnergy = 20, hasIronJoints = true), 1e-9)
  }

  @Test
  fun `5 plus 5 drills with 0 rest ends in RED and with 3 rest stays NOT RED across all modes`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries, randomMoments = false)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val proEngine = ProCareerEngine(assets.skills, assets.injuries, assets.comments, matchEngine, s7)
    val noInjRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.999999
    }

    val noRestPlan = MonthlyPlan(drill1Points = 5, drill2Points = 5, restPoints = 0)
    val with3RestPlan = MonthlyPlan(drill1Points = 5, drill2Points = 5, restPoints = 3)

    // 1. Monthly mode (June off-season / clubless from energy 50)
    val sim = MonthSimulator(assets.skills, assets.injuries, assets.comments)
    val mBase = SaveGame(savedAtIso = "2027-06-01T00:00:00Z", player = makePlayer(tier = AcademyTier.NONE, energy = 50))
    val mNoRest = sim.simulateMonth(mBase.copy(trainingPlan = noRestPlan), "2027-06-01T00:00:00Z", noInjRng).updatedSave.player.energy
    val mWith3Rest = sim.simulateMonth(mBase.copy(trainingPlan = with3RestPlan), "2027-06-01T00:00:00Z", noInjRng).updatedSave.player.energy
    assertTrue("Monthly 5+5 no rest ($mNoRest) must end in RED (<30)", EnergyBand.fromEnergy(mNoRest) == EnergyBand.RED)
    assertTrue("Monthly 5+5 with 3 rest ($mWith3Rest) must NOT end in RED (>=30)", EnergyBand.fromEnergy(mWith3Rest) != EnergyBand.RED)
    assertEquals(mNoRest, EffortPlannerEngine.estimateExpectedEndEnergy(mBase, noRestPlan, null, isProMode = false, isAcademyWeeklyMode = false))
    assertEquals(mWith3Rest, EffortPlannerEngine.estimateExpectedEndEnergy(mBase, with3RestPlan, null, isProMode = false, isAcademyWeeklyMode = false))

    // 2. Academy weekly mode (September, 4 weeks)
    val club = assets.clubs.first { !it.legacy && it.tier == ClubTier.B }
    val acBase =
      SaveGame(
        savedAtIso = "2027-09-01T00:00:00Z",
        player = makePlayer(gameDate = "2027-09-01", tier = AcademyTier.MID, energy = 50),
        clubId = club.id,
        coachTrust = 55,
        academyWeeklyState = AcademyWeeklyState(currentWeek = 1, hasReachedFirstAugust = true),
      )
    var acNoRestCur = acBase.copy(trainingPlan = noRestPlan)
    repeat(4) { w -> acNoRestCur = runAcademyWeek(acNoRestCur, coord, matchEngine, 10L + w) }
    var acRestCur = acBase.copy(trainingPlan = with3RestPlan)
    repeat(4) { w -> acRestCur = runAcademyWeek(acRestCur, coord, matchEngine, 20L + w) }
    assertTrue("Academy weekly 5+5 no rest (${acNoRestCur.player.energy}) must end in RED (<30)", EnergyBand.fromEnergy(acNoRestCur.player.energy) == EnergyBand.RED)
    assertTrue("Academy weekly 5+5 with 3 rest (${acRestCur.player.energy}) must NOT end in RED (>=30)", EnergyBand.fromEnergy(acRestCur.player.energy) != EnergyBand.RED)

    // 3. Pro weekly mode (August, 4 weeks)
    val proClub = assets.clubs.first { !it.legacy && it.tier == ClubTier.B }
    val proBase =
      SaveGame(
        savedAtIso = "2032-08-01T00:00:00Z",
        player = makePlayer(age = 19, gameDate = "2032-08-01", tier = AcademyTier.NONE, energy = 50),
        clubId = proClub.id,
        proCareer = ProCareerState(activeClubId = proClub.id, monthlyWage = 8000L, contractEndYear = 2035, currentWeek = 1, role = ProRole.ROTATION),
      )
    var proNoRestCur = proBase.copy(trainingPlan = noRestPlan)
    repeat(4) { w -> proNoRestCur = runProWeek(proNoRestCur, proEngine, matchEngine, 30L + w) }
    var proRestCur = proBase.copy(trainingPlan = with3RestPlan)
    repeat(4) { w -> proRestCur = runProWeek(proRestCur, proEngine, matchEngine, 40L + w) }
    assertTrue("Pro weekly 5+5 no rest (${proNoRestCur.player.energy}) must end in RED (<30)", EnergyBand.fromEnergy(proNoRestCur.player.energy) == EnergyBand.RED)
    assertTrue("Pro weekly 5+5 with 3 rest (${proRestCur.player.energy}) must NOT end in RED (>=30)", EnergyBand.fromEnergy(proRestCur.player.energy) != EnergyBand.RED)
  }

  @Test
  fun `striker drills scale by points div 5, zero points gives nothing, non-striker uses Skip 100`() {
    val player = makePlayer(position = Position.ST, attrValue = 6)
    val twoBSlots =
      DrillProgressState(
        monthlySlots =
          listOf(
            DrillSlotState(StrikerDrillType.FINISHING, level = 1, grade = DrillGrade.B),
            DrillSlotState(StrikerDrillType.FINISHING, level = 1, grade = DrillGrade.B),
          ),
      )

    val zeroResult = StrikerDrillEngine.applyMonthlyDrills(Position.ST, player.attributes, twoBSlots, drill1Points = 0, drill2Points = 0)
    assertEquals(0.0, zeroResult.updatedAttributes.attacking.shooting.progress, 1e-9)

    val threePtResult = StrikerDrillEngine.applyMonthlyDrills(Position.ST, player.attributes, twoBSlots, drill1Points = 3, drill2Points = 0)
    val fivePtResult = StrikerDrillEngine.applyMonthlyDrills(Position.ST, player.attributes, twoBSlots, drill1Points = 5, drill2Points = 0)
    assertEquals(
      3.0 / 5.0,
      threePtResult.updatedAttributes.attacking.shooting.progress / fivePtResult.updatedAttributes.attacking.shooting.progress,
      1e-9,
    )

    val fivePlusFive = StrikerDrillEngine.applyMonthlyDrills(Position.ST, player.attributes, twoBSlots, drill1Points = 5, drill2Points = 5)
    assertTrue(fivePlusFive.updatedAttributes.attacking.shooting.progress > 0.25)

    // Non-striker automatic Skip (100%)
    val assets = loadAssets()
    val sim = MonthSimulator(assets.skills, assets.injuries, assets.comments)
    val noInjRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.999999
    }
    val gkSave =
      SaveGame(
        savedAtIso = "2027-06-01T00:00:00Z",
        player = makePlayer(position = Position.GK, tier = AcademyTier.NONE, energy = 80),
        trainingPlan = MonthlyPlan(drill1Points = 5, drill1Group = AttributeGroup.GOALKEEPING, restPoints = 10),
      )
    val gkOut = sim.simulateMonth(gkSave, "2027-06-01T00:00:00Z", noInjRng).updatedSave
    assertTrue(gkOut.player.attributes.goalkeeping!!.reflexes.progress > 0.0)
  }

  @Test
  fun `friends and family raises happiness and all active personal bonds together`() {
    val base =
      RelationshipsEngine.ensureRelationships(
        SaveGame(
          savedAtIso = "2027-06-01T00:00:00Z",
          player = makePlayer(age = 18, happiness = 50),
        ),
        Random(123L),
      )
    val activePersonal =
      base.relationships.people.filter {
        it.role in setOf(RelationshipRole.FAMILY, RelationshipRole.BEST_FRIEND, RelationshipRole.SCHOOL_FRIEND, RelationshipRole.PARTNER)
      }
    assertTrue(activePersonal.isNotEmpty())

    val updated = RelationshipsEngine.applyFriendsAndFamilyEffort(base, points = 3)
    for (before in activePersonal) {
      val after = updated.relationships.people.first { it.id == before.id }
      assertTrue("Expected bond for ${before.role} to increase", after.bond > before.bond)
    }
  }

  @Test
  fun `job pay scales by monthlyPay times points div 3 up to 5 pts and plan repeats monthly`() {
    val assets = loadAssets()
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val job = assets.jobs.first { it.id == "kids_coach" } // monthlyPay = 200

    val initialPlan = MonthlyPlan(jobPoints = 5, friendsAndFamilyPoints = 2, restPoints = 8)
    val save =
      SaveGame(
        savedAtIso = "2027-06-01T00:00:00Z",
        player = makePlayer(age = 15, gameDate = "2027-06-01", tier = AcademyTier.NONE, money = 0L),
        activeJobId = job.id,
        trainingPlan = initialPlan,
      )
    val afterM1 = coord.startOrResumeMonth(save, "2027-06-01T00:00:00Z", seed = 77L)
    assertEquals((job.monthlyPay * 5L) / 3L, afterM1.lastMonthReport?.jobPayEarned)
    assertEquals(initialPlan, afterM1.trainingPlan)

    val afterM2 = coord.startOrResumeMonth(afterM1, "2027-07-01T00:00:00Z", seed = 78L)
    assertEquals((job.monthlyPay * 5L) / 3L, afterM2.lastMonthReport?.jobPayEarned)
    assertEquals(initialPlan, afterM2.trainingPlan)
  }

  @Test
  fun `v19 saves with monthly academyWeekly and pro weekly slots migrate cleanly to v20`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val basePlayerJson =
      """
        "player": {
          "firstName": "Lunga",
          "lastName": "Khumalo",
          "nationalityId": "south_africa",
          "hometown": "Durban",
          "position": "ST",
          "archetypeId": "st_poacher",
          "specialSkills": [],
          "age": 16,
          "gameDate": "2027-06-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.0},"dribbling":{"value":8,"progress":0.0},"weakFoot":{"value":8,"progress":0.0},"flair":{"value":8,"progress":0.0}},
            "passingAndSetPieces": {"passing":{"value":8,"progress":0.0},"vision":{"value":8,"progress":0.0},"crossing":{"value":8,"progress":0.0},"corners":{"value":8,"progress":0.0},"freeKicks":{"value":8,"progress":0.0},"penalties":{"value":8,"progress":0.0}},
            "attacking": {"shooting":{"value":8,"progress":0.0},"heading":{"value":8,"progress":0.0}},
            "defending": {"tackling":{"value":8,"progress":0.0},"marking":{"value":8,"progress":0.0},"positioning":{"value":8,"progress":0.0},"anticipation":{"value":8,"progress":0.0}},
            "speed": {"pace":{"value":8,"progress":0.0},"acceleration":{"value":8,"progress":0.0},"agility":{"value":8,"progress":0.0},"balance":{"value":8,"progress":0.0}},
            "powerAndFitness": {"strength":{"value":8,"progress":0.0},"stamina":{"value":8,"progress":0.0},"jumping":{"value":8,"progress":0.0},"naturalFitness":{"value":8,"progress":0.0}},
            "mentality": {"composure":{"value":8,"progress":0.0},"concentration":{"value":8,"progress":0.0},"decisions":{"value":8,"progress":0.0},"aggression":{"value":8,"progress":0.0},"workRate":{"value":8,"progress":0.0},"teamwork":{"value":8,"progress":0.0},"determination":{"value":8,"progress":0.0},"leadership":{"value":8,"progress":0.0}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.0,
          "energy": 80,
          "happiness": 70,
          "school": 70,
          "reputation": 20,
          "hiddenScoutVisibility": 10,
          "money": 100,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        }
      """.trimIndent()
    val v19Monthly =
      """
      {
        "schemaVersion": 19,
        "savedAtIso": "2027-06-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": {
          "slots": [
            {"type":"TRAIN","group":"ATTACKING"},{"type":"TRAIN","group":"ATTACKING"},
            {"type":"TRAIN","group":"ATTACKING"},{"type":"TRAIN","group":"ATTACKING"},
            {"type":"TRAIN","group":"SPEED"},{"type":"TRAIN","group":"SPEED"},
            {"type":"TRAIN","group":"SPEED"},{"type":"TRAIN","group":"SPEED"},
            {"type":"FRIENDS","group":null},{"type":"STREET_MATCH","group":null},
            {"type":"JOB","group":null},{"type":"JOB","group":null},
            {"type":"JOB","group":null},{"type":"REST","group":null},
            {"type":"REST","group":null},{"type":"REST","group":null}
          ]
        },
        "activeJobId": "kids_coach",
        $basePlayerJson
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v19Monthly)
    val resMonthly = repo.loadSave()
    assertTrue("Expected Valid monthly migration, got $resMonthly", resMonthly is SaveLoadResult.Valid)
    val loadedMonthly = (resMonthly as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedMonthly.schemaVersion)
    assertTrue(loadedMonthly.trainingPlan.drill1Points > 0)
    assertTrue(loadedMonthly.trainingPlan.jobPoints > 0)
    assertEquals(2, loadedMonthly.trainingPlan.streetMatchPoints)
    assertTrue(loadedMonthly.trainingPlan.totalAllocatedPoints <= MONTHLY_EFFORT_BUDGET)

    // Academy weekly own slots migration when monthly slots were all REST
    val v19Weekly =
      """
      {
        "schemaVersion": 19,
        "savedAtIso": "2027-09-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": { "slots": [] },
        "activeJobId": "kids_coach",
        "academyWeeklyState": {
          "currentWeek": 2,
          "mondaySlot": {"type":"TRAIN","group":"SPEED"},
          "wednesdaySlot": {"type":"JOB","group":null},
          "sundaySlot": {"type":"FRIENDS","group":null},
          "hasReachedFirstAugust": true
        },
        $basePlayerJson
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v19Weekly)
    val resWeekly = repo.loadSave()
    assertTrue("Expected Valid weekly migration, got $resWeekly", resWeekly is SaveLoadResult.Valid)
    val loadedWeekly = (resWeekly as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedWeekly.schemaVersion)
    assertTrue(loadedWeekly.trainingPlan.drill1Points > 0)
    assertTrue(loadedWeekly.trainingPlan.jobPoints > 0)
    assertTrue(loadedWeekly.trainingPlan.friendsAndFamilyPoints > 0)

    // Pro slots migration
    val v19Pro =
      """
      {
        "schemaVersion": 19,
        "savedAtIso": "2032-08-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": { "slots": [] },
        "activeJobId": null,
        "proCareer": {
          "activeClubId": "eng_kingsbridge",
          "monthlyWage": 5000,
          "contractEndYear": 2033,
          "currentWeek": 1,
          "weeklySlots": [
            {"type":"TRAIN","group":"ATTACKING"},
            {"type":"TRAIN","group":"SPEED"},
            {"type":"FRIENDS","group":null},
            {"type":"INFORMAL_CHALLENGE","group":null}
          ]
        },
        $basePlayerJson
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v19Pro)
    val resPro = repo.loadSave()
    assertTrue("Expected Valid pro migration, got $resPro", resPro is SaveLoadResult.Valid)
    val loadedPro = (resPro as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedPro.schemaVersion)
    assertEquals(0, loadedPro.trainingPlan.streetMatchPoints)
    assertEquals(0, loadedPro.trainingPlan.jobPoints)
    assertEquals(2, loadedPro.trainingPlan.informalChallengePoints)
    assertTrue(loadedPro.trainingPlan.drill1Points > 0)
  }
}
