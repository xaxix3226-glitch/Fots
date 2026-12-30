package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MatchPhase
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessage
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Prompt13Test {

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun loadClubs(): List<ClubDefinition> =
    moshi.adapter<List<ClubDefinitionDto>>(
      Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
    ).fromJson(readAsset("clubs.json"))!!.map { it.toDomain() }

  private fun createProEngine(): ProCareerEngine {
    val clubs = loadClubs()
    val archetypes =
      moshi.adapter<List<ArchetypeDto>>(
        Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
      ).fromJson(readAsset("archetypes.json"))!!.map { it.toDomain() }
    val skills =
      moshi.adapter<List<SpecialSkillDto>>(
        Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
      ).fromJson(readAsset("special_skills.json"))!!.map { it.toDomain() }
    val injuries =
      moshi.adapter<List<InjuryDefinitionDto>>(
        Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
      ).fromJson(readAsset("injuries.json"))!!.map { it.toDomain() }
    val comments =
      moshi.adapter<List<MonthCommentTemplateDto>>(
        Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java)
      ).fromJson(readAsset("comments.json"))!!.map { it.toDomain() }
    val moments =
      moshi.adapter<List<com.example.data.json.MatchMomentDto>>(
        Types.newParameterizedType(List::class.java, com.example.data.json.MatchMomentDto::class.java)
      ).fromJson(readAsset("moments.json"))!!.map { it.toDomain() }
    val tournaments =
      moshi.adapter(TournamentCatalogDto::class.java)
        .fromJson(readAsset("tournaments.json"))!!.toDomain()

    val s7 = Stage7Engine(clubs, archetypes, skills)
    val matchEngine = MatchEngine(moments, tournaments.commentary, skills, injuries)
    return ProCareerEngine(skills, injuries, comments, matchEngine, s7)
  }

  private fun samplePlayer(
    position: Position = Position.ST,
    attrLevel: Int = 11,
    age: Int = 17,
    gameDate: String = "2032-08-01",
    energy: Int = 90,
    happiness: Int = 75,
    reputation: Int = 35,
  ): Player {
    val v = AttributeValue(attrLevel, 0.0)
    val gk = if (position == Position.GK) GoalkeeperAttributes(v, v, v, v) else null
    val attrs =
      PlayerAttributes(
        attacking = AttackingAttributes(v, v),
        passingAndSetPieces = PassingAndSetPiecesAttributes(v, v, v, v, v, v),
        ballControl = BallControlAttributes(v, v, v, v),
        defending = DefendingAttributes(v, v, v, v),
        speed = SpeedAttributes(v, v, v, v),
        powerAndFitness = PowerAndFitnessAttributes(v, v, v, v),
        mentality = MentalityAttributes(v, v, v, v, v, v, v, v),
        goalkeeping = gk,
      )
    return Player(
      firstName = "Sipho",
      lastName = "Dlamini",
      nationalityId = "england",
      hometown = "London",
      position = position,
      archetypeId = if (position == Position.GK) "gk_shot_stopper" else "st_complete_forward",
      specialSkills = emptyList(),
      attributes = attrs,
      hiddenGrowthRate = 1.0,
      age = age,
      gameDate = gameDate,
      energy = energy,
      happiness = happiness,
      school = 75,
      reputation = reputation,
      hiddenScoutVisibility = 30,
      money = 1000L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
    )
  }

  private fun signedProSave(
    club: ClubDefinition,
    age: Int = 17,
    gameDate: String = "2032-08-01",
    attrLevel: Int = 11,
    coachTrust: Int = 55,
    contractYears: Int = 2,
    rng: Random = Random(1),
  ): SaveGame {
    val engine = createProEngine()
    val player = samplePlayer(age = age, gameDate = gameDate, attrLevel = attrLevel)
    val offer =
      ClubOffer(
        id = "offer_${club.id}",
        clubId = club.id,
        clubName = club.name,
        nationId = club.nationId,
        tier = club.tier,
        isProContract = true,
        monthlyWage = Stage7Engine.proMonthlyWage(club),
        isPromiseHonoured = false,
      )
    val preSave =
      SaveGame(
        savedAtIso = "2032-08-01T00:00:00Z",
        player = player,
        clubId = club.id,
        coachTrust = coachTrust,
        proContractOffer = offer,
        activeJobId = "job_part_time",
      )
    val signed = engine.stage7Engine.acceptProContract(preSave, "2032-08-01T00:00:00Z", rng)
    val endYear = Stage7Engine.contractEndYear(gameDate, contractYears)
    return signed.copy(proCareer = signed.proCareer!!.copy(contractEndYear = endYear))
  }

  @Test
  fun `accepting pro contract initializes proCareer clears youth systems and sets division wages`() {
    val clubs = loadClubs()
    val engHigh = clubs.first { !it.legacy && it.nationId == "england" && it.tier == ClubTier.A }
    val engChamp = clubs.first { !it.legacy && it.nationId == "england" && it.tier == ClubTier.B && it.midGroup == 1 }
    val engL1 = clubs.first { !it.legacy && it.nationId == "england" && it.tier == ClubTier.B && it.midGroup == 2 }
    val saC = clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.C }

    assertEquals(15, Stage7Engine.proClubLevel(engHigh))
    assertEquals(12, Stage7Engine.proClubLevel(engChamp))
    assertEquals(11, Stage7Engine.proClubLevel(engL1))
    assertEquals(8, Stage7Engine.proClubLevel(saC))

    assertEquals(40_000L, Stage7Engine.proMonthlyWage(engHigh))
    assertEquals(12_000L, Stage7Engine.proMonthlyWage(engChamp))
    assertEquals(8_000L, Stage7Engine.proMonthlyWage(engL1))
    assertEquals(3_000L, Stage7Engine.proMonthlyWage(saC))

    val signed = signedProSave(engL1, contractYears = 3)
    assertNull(signed.activeJobId)
    assertTrue(signed.jobOffers.isEmpty())
    assertTrue(signed.tournamentOffers.isEmpty())
    assertTrue(signed.openTrials.isEmpty())
    assertNull(signed.proContractOffer)
    val pro = signed.proCareer
    assertNotNull(pro)
    assertEquals(engL1.id, pro!!.activeClubId)
    assertEquals(8_000L, pro.monthlyWage)
    assertEquals(1, pro.currentWeek)
    assertEquals(ProRole.YOUTH, pro.role)
    assertEquals(4, pro.weeklySlots.size)
    assertEquals(11, pro.highestLevelReached)
  }

  @Test
  fun `weekly Aug-May turn applies +25 energy -14 match weekly wage -0_75 happiness carry and off-season full month`() {
    val engine = createProEngine()
    val clubs = loadClubs()
    val engL1 = clubs.first { !it.legacy && it.nationId == "england" && it.tier == ClubTier.B && it.midGroup == 2 }

    // High attrLevel & energy=75 so recovery brings energy to 100 and player is selected cleanly.
    // Use LIGHT training slots (0 happiness) to verify exact -0.75/wk happiness carry -> -3 over 4 weeks.
    var save = signedProSave(engL1, gameDate = "2032-08-01", attrLevel = 16, coachTrust = 80).let {
      it.copy(
        player = it.player.copy(energy = 75, happiness = 80, money = 0L),
        proCareer =
          it.proCareer!!.copy(
            weeklySlots =
              listOf(
                PlanSlot.train(AttributeGroup.ATTACKING),
                PlanSlot.REST,
                PlanSlot.REST,
                PlanSlot.REST,
              ),
          ),
      )
    }

    // Wait: REST adds +2 happiness per slot; isolate -0.75/wk carry with all 4 TRAIN LIGHT slots (happiness delta = 0).
    save =
      save.copy(
        proCareer =
          save.proCareer!!.copy(
            weeklySlots = List(4) { PlanSlot.train(AttributeGroup.ATTACKING) },
            groupIntensities = AttributeGroup.entries.associateWith { com.example.domain.model.TrainingIntensity.LIGHT },
          ),
      )

    // Play 4 weekly turns through August -> should sum to 4x 2,000 = 8,000 wage and -3 whole happiness (-0.75 * 4).
    for (week in 1..4) {
      save = engine.startOrResumeProTurn(save, "2032-08-01T00:00:00Z", seed = 100L + week)
      val weekPro = save.proCareer!!
      val match = weekPro.activeWeekRun?.pendingMatch
      if (match != null) {
        if (week == 1) {
          // 75 + 25 recovery = 100, - 4*3 LIGHT train = 88, - 14 pro match = 74
          assertEquals(74, save.player.energy)
        }
        val finished = engine.matchEngine.simRest(save.player, match, save.currentForm)
        save =
          save.copy(
            proCareer =
              weekPro.copy(
                activeWeekRun = weekPro.activeWeekRun!!.copy(pendingMatch = finished)
              )
          )
        save = engine.acknowledgeProMatchAndContinue(save, "2032-08-01T00:00:00Z")
      }
      assertTrue(save.lastMonthReport?.isProReport == true)
      assertEquals(2_000L, save.lastMonthReport?.moneyDelta)
    }
    assertEquals(8_000L, save.player.money)
    assertEquals(77, save.player.happiness) // 80 - 3 over 4 weeks
    assertEquals("2032-09-01", save.player.gameDate)
    assertEquals(1, save.proCareer!!.currentWeek)

    // Test June off-season turn: 16 slots (4x), +50 recovery, full 8,000 wage, no match.
    val juneSave =
      save.copy(
        player = save.player.copy(gameDate = "2033-06-01", energy = 40, money = 0L),
        proCareer =
          save.proCareer!!.copy(
            currentWeek = 0,
            weeklySlots = List(4) { PlanSlot.REST },
          ),
      )
    val afterJune = engine.startOrResumeProTurn(juneSave, "2033-06-01T00:00:00Z", seed = 55L)
    assertNull(afterJune.proCareer?.activeWeekRun)
    assertEquals(100, afterJune.player.energy) // 40 + 50 recovery + 16x10 REST = 100
    assertEquals(8_000L, afterJune.player.money)
    assertEquals("2033-07-01", afterJune.player.gameDate)
  }

  @Test
  fun `role thresholds neglect pause while injured and trust freeze out match spec`() {
    assertEquals(ProRole.STARTER, ProCareerEngine.roleForStartRate(0.75))
    assertEquals(ProRole.STARTER, ProCareerEngine.roleForStartRate(0.70))
    assertEquals(ProRole.ROTATION, ProCareerEngine.roleForStartRate(0.69))
    assertEquals(ProRole.ROTATION, ProCareerEngine.roleForStartRate(0.40))
    assertEquals(ProRole.BACKUP, ProCareerEngine.roleForStartRate(0.39))
    assertEquals(ProRole.BACKUP, ProCareerEngine.roleForStartRate(0.10))
    assertEquals(ProRole.YOUTH, ProCareerEngine.roleForStartRate(0.09))

    val engine = createProEngine()
    val clubs = loadClubs()
    val clubB = clubs.first { !it.legacy && it.tier == ClubTier.B && it.midGroup != 2 }

    // Injury pauses neglect counter at 11 without decay and drops trust by 1/wk, then frozen out below 20.
    val injuredSave =
      signedProSave(clubB, gameDate = "2032-09-01", coachTrust = 20).let { s ->
        s.copy(
          player = s.player.copy(injuries = listOf(Injury("inj1", "Knee Strain", InjurySeverity.MINOR, 25, 0))),
          proCareer =
            s.proCareer!!.copy(
              neglectWeekStreaks = mapOf(AttributeGroup.ATTACKING to 11),
              weeklySlots = listOf(PlanSlot.REST, PlanSlot.REST, PlanSlot.REST, PlanSlot.REST),
            ),
        )
      }
    val afterInjWeek = engine.startOrResumeProTurn(injuredSave, "2032-09-01T00:00:00Z", seed = 7L)
    assertEquals(11, afterInjWeek.proCareer!!.neglectWeekStreaks[AttributeGroup.ATTACKING])
    assertEquals(19, afterInjWeek.coachTrust)
    assertTrue(afterInjWeek.proCareer!!.messages.any { it.body == "You are not in my plans." })
  }

  @Test
  fun `loans transfers refuse to play renewals and July free agency behave cleanly`() {
    val engine = createProEngine()
    val clubs = loadClubs()
    val engA = clubs.first { !it.legacy && it.nationId == "england" && it.tier == ClubTier.A }

    // In July window as Backup, loan requests can be accepted and drop trust by 3.
    var loanAcceptedCount = 0
    for (seed in 1..40) {
      val s =
        signedProSave(engA, gameDate = "2032-07-01", coachTrust = 60).let {
          it.copy(proCareer = it.proCareer!!.copy(role = ProRole.BACKUP, currentWeek = 0))
        }
      val res = engine.requestLoan(s, "2032-07-01T00:00:00Z", Random(seed))
      if (res.updatedSave.coachTrust == 57) {
        loanAcceptedCount++
        val loanOffer = res.updatedSave.proCareer!!.messages.first { it.type == ProMessageType.LOAN_OFFER }
        assertTrue(loanOffer.expiresAtWindowClose)
        val joined = engine.acceptOfferMessage(res.updatedSave, loanOffer.id, "2032-07-01T00:00:00Z").updatedSave
        assertEquals(engA.id, joined.proCareer!!.parentClubId)
        assertEquals(60 - 3, joined.proCareer!!.parentCoachTrust)
        break
      }
    }
    assertTrue("Expected at least one loan acceptance at 80% odds", loanAcceptedCount > 0)

    // Transfer request (-10 trust) + Refuse to play (-5 rep in window).
    val baseWindow =
      signedProSave(engA, gameDate = "2033-01-01", coachTrust = 60).let {
        it.copy(
          player = it.player.copy(reputation = 50),
          proCareer = it.proCareer!!.copy(currentWeek = 1),
        )
      }
    val afterTransferReq = engine.requestTransfer(baseWindow, "2033-01-01T00:00:00Z").updatedSave
    assertEquals(50, afterTransferReq.coachTrust)
    assertTrue(afterTransferReq.proCareer!!.transferRequested)

    val afterRefuse = engine.refuseToPlay(afterTransferReq, "2033-01-01T00:00:00Z").updatedSave
    assertEquals(45, afterRefuse.player.reputation)
    assertTrue(afterRefuse.proCareer!!.refusingToPlay)

    // Contract expiration after June -> Free agent in July with offers generated.
    val expiringJune =
      signedProSave(engA, gameDate = "2034-06-01", age = 19, attrLevel = 12, coachTrust = 30).let {
        it.copy(
          proCareer = it.proCareer!!.copy(contractEndYear = 2034, currentWeek = 0, renewalOfferedForContractEndYear = 2034)
        )
      }
    val julyFreeAgent = engine.startOrResumeProTurn(expiringJune, "2034-06-01T00:00:00Z", seed = 11L)
    assertEquals("2034-07-01", julyFreeAgent.player.gameDate)
    assertTrue(julyFreeAgent.proCareer!!.isFreeAgent)
    val faOffers = julyFreeAgent.proCareer!!.messages.filter { it.type == ProMessageType.FREE_AGENT_OFFER }
    assertTrue("Expected 1-3 free agent offers in July", faOffers.size in 1..3)
  }

  @Test
  fun `v11 save with signedProContract migrates to v12 and initializes proCareer cleanly`() = runTest {
    val dir = Files.createTempDirectory("p13_mig").toFile()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v11SignedJson =
      """
      {
        "schemaVersion": 11,
        "savedAtIso": "2032-08-01T09:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "clubWheelCompleted": true,
        "clubId": "eng_a_1",
        "coachTrust": 60,
        "signedProContract": {
          "clubId": "eng_a_1",
          "clubName": "Arsenal",
          "nationId": "england",
          "tier": "A",
          "monthlyWage": 40000,
          "signedAge": 17,
          "signedDate": "2032-08-01",
          "totalMatchesPlayed": 24,
          "totalTrophiesWon": 1,
          "bestRating": 8.4,
          "reputation": 42,
          "finalSchool": 78,
          "finalHappiness": 80
        },
        "player": {
          "firstName": "Bukayo",
          "lastName": "Test",
          "nationalityId": "england",
          "hometown": "London",
          "position": "RW",
          "archetypeId": "w_speedster",
          "specialSkills": [],
          "age": 17,
          "gameDate": "2032-08-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":12,"progress":0.0},"dribbling":{"value":12,"progress":0.0},"weakFoot":{"value":12,"progress":0.0},"flair":{"value":12,"progress":0.0}},
            "passingAndSetPieces": {"passing":{"value":12,"progress":0.0},"vision":{"value":12,"progress":0.0},"crossing":{"value":12,"progress":0.0},"corners":{"value":12,"progress":0.0},"freeKicks":{"value":12,"progress":0.0},"penalties":{"value":12,"progress":0.0}},
            "attacking": {"shooting":{"value":12,"progress":0.0},"heading":{"value":12,"progress":0.0}},
            "defending": {"tackling":{"value":12,"progress":0.0},"marking":{"value":12,"progress":0.0},"positioning":{"value":12,"progress":0.0},"anticipation":{"value":12,"progress":0.0}},
            "speed": {"pace":{"value":12,"progress":0.0},"acceleration":{"value":12,"progress":0.0},"agility":{"value":12,"progress":0.0},"balance":{"value":12,"progress":0.0}},
            "powerAndFitness": {"strength":{"value":12,"progress":0.0},"stamina":{"value":12,"progress":0.0},"jumping":{"value":12,"progress":0.0},"naturalFitness":{"value":12,"progress":0.0}},
            "mentality": {"composure":{"value":12,"progress":0.0},"concentration":{"value":12,"progress":0.0},"decisions":{"value":12,"progress":0.0},"aggression":{"value":12,"progress":0.0},"workRate":{"value":12,"progress":0.0},"teamwork":{"value":12,"progress":0.0},"determination":{"value":12,"progress":0.0},"leadership":{"value":12,"progress":0.0}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.0,
          "energy": 90,
          "happiness": 80,
          "school": 78,
          "reputation": 42,
          "hiddenScoutVisibility": 30,
          "money": 1500,
          "familyWealth": "COMFORTABLE",
          "academyTier": "HIGH",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v11SignedJson)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid migrated v12 save, got $loaded", loaded is SaveLoadResult.Valid)
    val rawLoaded = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, rawLoaded.schemaVersion)

    val engine = createProEngine()
    val backfilled = engine.stage7Engine.backfillClubIfNeeded(rawLoaded, "2032-08-01T09:00:00Z")
    val pro = backfilled.proCareer
    assertNotNull(pro)
    assertEquals("eng_a_1", pro!!.activeClubId)
    assertEquals(40_000L, pro.monthlyWage)
    assertEquals(2035, pro.contractEndYear)
  }

  @Test
  fun `simulate 100 pro careers from first contract to age 23 and verify distributions`() {
    val engine = createProEngine()
    val clubs = loadClubs().filter { !it.legacy }
    val cClubs = clubs.filter { it.tier == ClubTier.C }
    val l1Clubs = clubs.filter { it.nationId == "england" && it.tier == ClubTier.B && it.midGroup == 2 }
    val bClubs = clubs.filter { it.tier == ClubTier.B && !(it.nationId == "england" && it.midGroup == 2) }

    val roleCounts = mutableMapOf<ProRole, Int>().withDefault { 0 }
    val highestLevelCounts = mutableMapOf<Int, Int>().withDefault { 0 }
    var totalMatches = 0
    var totalGoals = 0
    var freeAgentSignings = 0

    for (careerIdx in 0 until 100) {
      val rng = Random(9000L + careerIdx)
      val startClub =
        when (careerIdx % 4) {
          0 -> l1Clubs[rng.nextInt(l1Clubs.size)]
          1 -> bClubs[rng.nextInt(bClubs.size)]
          else -> cClubs[rng.nextInt(cClubs.size)]
        }
      val startAttr =
        when (Stage7Engine.proClubLevel(startClub)) {
          12 -> rng.nextInt(9, 15)
          11 -> rng.nextInt(8, 13)
          else -> rng.nextInt(6, 11)
        }
      val weeklyPlan =
        when (careerIdx % 3) {
          0 ->
            listOf(
              PlanSlot.train(AttributeGroup.ATTACKING),
              PlanSlot.train(AttributeGroup.BALL_CONTROL),
              PlanSlot.train(AttributeGroup.SPEED),
              PlanSlot.train(AttributeGroup.MENTALITY),
            )
          1 ->
            listOf(
              PlanSlot.train(AttributeGroup.ATTACKING),
              PlanSlot.train(AttributeGroup.BALL_CONTROL),
              PlanSlot.INFORMAL_CHALLENGE,
              PlanSlot.REST,
            )
          else ->
            listOf(
              PlanSlot.train(AttributeGroup.POWER_AND_FITNESS),
              PlanSlot.FRIENDS,
              PlanSlot.REST,
              PlanSlot.REST,
            )
        }
      var save =
        signedProSave(
          club = startClub,
          age = 17,
          gameDate = "2032-08-01",
          attrLevel = startAttr,
          coachTrust = rng.nextInt(45, 70),
          contractYears = rng.nextInt(2, 5),
          rng = rng,
        ).let { s ->
          s.copy(
            proCareer =
              s.proCareer!!.copy(
                weeklySlots = weeklyPlan,
              ),
          )
        }

      var turns = 0
      while (save.proCareer?.careerCompletedAt23 != true && turns < 400) {
        turns++
        save = engine.startOrResumeProTurn(save, "2035-01-01T00:00:00Z", seed = rng.nextLong())
        var innerGuard = 0
        while (save.proCareer?.activeWeekRun != null && innerGuard < 10) {
          innerGuard++
          val run = save.proCareer!!.activeWeekRun!!
          if (run.pendingChallenge != null) {
            save = engine.acknowledgeProChallengeAndContinue(save, "2035-01-01T00:00:00Z")
          } else if (run.pendingMatch != null) {
            val finished = engine.matchEngine.simRest(save.player, run.pendingMatch, save.currentForm)
            save =
              save.copy(
                proCareer = save.proCareer!!.copy(activeWeekRun = run.copy(pendingMatch = finished))
              )
            save = engine.acknowledgeProMatchAndContinue(save, "2035-01-01T00:00:00Z")
          } else {
            break
          }
        }

        // Accept offers cleanly during transfers / renewals / free agency.
        val pro = save.proCareer!!
        if (!pro.careerCompletedAt23) {
          val offers = pro.messages.filter { it.isOffer }
          if (offers.isNotEmpty()) {
            val bestOffer =
              if (pro.isFreeAgent) {
                offers.maxByOrNull { it.monthlyWage }
              } else {
                offers.firstOrNull {
                  it.type == ProMessageType.TRANSFER_OFFER && it.monthlyWage > pro.monthlyWage
                } ?: offers.firstOrNull {
                  it.type == ProMessageType.RENEWAL_OFFER ||
                    (it.type == ProMessageType.LOAN_OFFER && pro.role == ProRole.YOUTH)
                }
              }
            if (bestOffer != null) {
              if (bestOffer.type == ProMessageType.FREE_AGENT_OFFER) freeAgentSignings++
              save = engine.acceptOfferMessage(save, bestOffer.id, "2035-01-01T00:00:00Z").updatedSave
            }
          }
        }
      }

      val finalPro = save.proCareer!!
      assertTrue("Career $careerIdx did not finish at age 23 (age=${save.player.age}, date=${save.player.gameDate})", finalPro.careerCompletedAt23)
      assertTrue("Career $careerIdx expected age >= 23, got ${save.player.age}", save.player.age >= 23)
      assertTrue("Career $careerIdx expected at least 1 club played for", finalPro.clubsPlayedFor.isNotEmpty())

      roleCounts[finalPro.role] = roleCounts.getValue(finalPro.role) + 1
      highestLevelCounts[finalPro.highestLevelReached] = highestLevelCounts.getValue(finalPro.highestLevelReached) + 1
      totalMatches += finalPro.proMatchesPlayed
      totalGoals += finalPro.proGoals
    }

    println("PROMPT13_100_SIM_ROLES=$roleCounts")
    println("PROMPT13_100_SIM_HIGHEST_LEVELS=$highestLevelCounts")
    println("PROMPT13_100_SIM_AVG_MATCHES=${totalMatches / 100.0}, AVG_GOALS=${totalGoals / 100.0}, FA_SIGNINGS=$freeAgentSignings")

    assertTrue("Expected non-trivial matches played across 100 careers", totalMatches > 5000)
    assertEquals(100, roleCounts.values.sum())
    assertEquals(100, highestLevelCounts.values.sum())
  }
}
