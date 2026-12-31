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
import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubTier
import com.example.domain.model.ContractSummary
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.domain.model.TrophyEntry
import com.example.domain.model.TrophyKind
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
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

class Prompt14Test {

  @get:Rule
  val tempDir = TemporaryFolder()

  private fun makeCoordinator(): Stage6MonthCoordinator {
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
    val engine = MatchEngine(moments, tournaments.commentary, skills, injuries)
    return Stage6MonthCoordinator(
      specialSkills = skills,
      injuryDefinitions = injuries,
      commentTemplates = comments,
      jobs = jobs,
      tournamentCatalog = tournaments,
      matchEngine = engine,
    )
  }

  private fun baseAttrs(value: Int = 8): PlayerAttributes {
    val a = AttributeValue(value, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(a, a, a, a),
      passingAndSetPieces = PassingAndSetPiecesAttributes(a, a, a, a, a, a),
      attacking = AttackingAttributes(a, a),
      defending = DefendingAttributes(a, a, a, a),
      speed = SpeedAttributes(a, a, a, a),
      powerAndFitness = PowerAndFitnessAttributes(a, a, a, a),
      mentality = MentalityAttributes(a, a, a, a, a, a, a, a),
      goalkeeping = null,
    )
  }

  private fun sampleSave(
    academyTier: AcademyTier? = AcademyTier.NONE,
    coachTrust: Int = 50,
    energy: Int = 100,
    money: Long = 300L,
    hometown: String = "Soweto",
    gameDate: String = "2027-06-01",
    age: Int = 15,
    wealth: FamilyWealth = FamilyWealth.COMFORTABLE,
    reputation: Int = 0,
    injuries: List<Injury> = emptyList(),
    tournamentsBlocked: Boolean = false,
    signedProContract: ContractSummary? = null,
    proCareer: ProCareerState? = null,
    tournamentOffers: List<TournamentOffer> = listOf(TournamentOffer("t1", "Township Cup", 3, 100L)),
  ): SaveGame =
    SaveGame(
      savedAtIso = "2027-06-01T00:00:00Z",
      player =
        Player(
          firstName = "Thabo",
          lastName = "Mokoena",
          nationalityId = "south_africa",
          hometown = hometown,
          position = Position.ST,
          archetypeId = "st_poacher",
          specialSkills = emptyList(),
          age = age,
          gameDate = gameDate,
          attributes = baseAttrs(),
          hiddenGrowthRate = 1.0,
          energy = energy,
          happiness = 70,
          school = 70,
          reputation = reputation,
          hiddenScoutVisibility = 0,
          money = money,
          familyWealth = wealth,
          academyTier = academyTier,
          injuries = injuries,
        ),
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = true,
      trainingPlan = MonthlyPlan.defaultRest(),
      coachTrust = coachTrust,
      tournamentsBlockedBySchool = tournamentsBlocked,
      signedProContract = signedProContract,
      proCareer = proCareer,
      tournamentOffers = tournamentOffers,
    )

  private fun makeFinishedFinalMatch(
    coordinator: Stage6MonthCoordinator,
    save: SaveGame,
    rating: Double,
    win: Boolean,
  ) =
    coordinator.matchEngine.startMatch(
      matchId = "final_match",
      player = save.player,
      form = save.currentForm,
      context = MatchContextType.TOURNAMENT_MATCH,
      title = "Final",
      isFinal = true,
      dayMode = TournamentDayMode.PLAY_FULLY,
      seed = 99L,
      competitionName = save.activeTournament!!.name,
    ).copy(
      finished = true,
      teamGoals = if (win) 2 else 1,
      oppGoals = if (win) 1 else 2,
      wonByShootout = null,
      rating = rating,
    )

  @Test
  fun `winning and losing tournament finals record trophy and medal newest first and persist`() = runTest {
    val coordinator = makeCoordinator()
    val repo = JsonFileSaveRepository(tempDir.newFolder("trophies"))

    // 1. Win first tournament final (with earlier rating 7.0 + final rating 8.2 => avg 7.6)
    val offer1 = TournamentOffer("cup_1", "Winter Plate", 3, 60L)
    val initial = sampleSave(hometown = "Soweto", gameDate = "2027-06-01", age = 15, tournamentOffers = listOf(offer1))
    val entered1 = coordinator.enterTournament(initial, offer1, "2027-06-01T00:00:00Z", Random(1L))
    assertTrue(entered1 is Stage6MonthCoordinator.EnterTournamentResult.Entered)
    val inFinal1 =
      (entered1 as Stage6MonthCoordinator.EnterTournamentResult.Entered).updatedSave.let { s ->
        s.copy(
          activeTournament = s.activeTournament!!.copy(currentDay = 3, matchRatings = listOf(7.0)),
        )
      }
    assertEquals("Soweto Street XI", inFinal1.activeTournament!!.teamName)
    val finalWinMatch = makeFinishedFinalMatch(coordinator, inFinal1, rating = 8.2, win = true)
    val afterWin = coordinator.finalizeTournamentMatch(inFinal1.copy(activeTournamentMatch = finalWinMatch), "2027-06-02T00:00:00Z")

    assertEquals(1, afterWin.totalTrophiesWon)
    assertEquals(1, afterWin.trophies.size)
    val trophy = afterWin.trophies.first()
    assertEquals(TrophyKind.TROPHY, trophy.kind)
    assertEquals("Winter Plate", trophy.tournamentName)
    assertEquals("June 2027", trophy.monthYear)
    assertEquals(15, trophy.age)
    assertEquals("Soweto Street XI", trophy.team)
    assertEquals(7.6, trophy.averageRating!!, 0.001)

    // 2. Lose second tournament final (runner-up medal, newer date -> appears first)
    val offer2 = TournamentOffer("cup_2", "Summer Shield", 4, 100L)
    val beforeCup2 =
      afterWin.copy(
        activeTournament = null,
        player = afterWin.player.copy(gameDate = "2028-02-01", age = 16),
        tournamentOffers = listOf(offer2),
      )
    val entered2 = coordinator.enterTournament(beforeCup2, offer2, "2028-02-01T00:00:00Z", Random(2L))
    val inFinal2 =
      (entered2 as Stage6MonthCoordinator.EnterTournamentResult.Entered).updatedSave.let { s ->
        s.copy(
          activeTournament = s.activeTournament!!.copy(currentDay = 4, matchRatings = listOf(6.4)),
        )
      }
    val finalLossMatch = makeFinishedFinalMatch(coordinator, inFinal2, rating = 6.8, win = false)
    val afterLoss = coordinator.finalizeTournamentMatch(inFinal2.copy(activeTournamentMatch = finalLossMatch), "2028-02-02T00:00:00Z")

    assertEquals(1, afterLoss.totalTrophiesWon) // runner-up does NOT increment totalTrophiesWon
    assertEquals(2, afterLoss.trophies.size)
    assertEquals(TrophyKind.MEDAL, afterLoss.trophies[0].kind)
    assertEquals("Summer Shield", afterLoss.trophies[0].tournamentName)
    assertEquals("February 2028", afterLoss.trophies[0].monthYear)
    assertEquals(16, afterLoss.trophies[0].age)
    assertEquals("Soweto Street XI", afterLoss.trophies[0].team)
    assertEquals(6.6, afterLoss.trophies[0].averageRating!!, 0.001)
    assertEquals(TrophyKind.TROPHY, afterLoss.trophies[1].kind)
    assertEquals("Winter Plate", afterLoss.trophies[1].tournamentName)

    // 3. Preserved across save/reload and after signing pro
    val writeRes = repo.writeSave(afterLoss)
    assertTrue(writeRes is SaveWriteResult.Success)
    val loaded = repo.loadSave()
    assertTrue(loaded is SaveLoadResult.Valid)
    assertEquals(afterLoss.trophies, (loaded as SaveLoadResult.Valid).save.trophies)
  }

  @Test
  fun `resting every day in final leaves averageRating null and early knockout adds no trophy`() {
    val coordinator = makeCoordinator()
    val offer = TournamentOffer("cup_rest", "Street Classic", 3, 50L)
    val base = sampleSave(tournamentOffers = listOf(offer))

    // Day 3 final rested -> if won or lost on final with 0 played matches, averageRating is null.
    val inFinal =
      base.copy(
        tournamentOffers = emptyList(),
        activeTournament =
          ActiveTournamentState(
            id = "cup_rest",
            name = "Street Classic",
            totalDays = 3,
            currentDay = 3,
            entryFee = 50L,
            paidByCoach = false,
            seed = 123L,
            teamName = "Soweto Street XI",
          ),
      )
    val afterRestFinal = coordinator.startTournamentDay(inFinal, TournamentDayMode.REST, "2027-06-03T00:00:00Z")
    assertEquals(1, afterRestFinal.trophies.size)
    assertNull(afterRestFinal.trophies.first().averageRating)

    // Early round loss (day 1 of 3) records neither trophy nor medal.
    val inDay1 =
      base.copy(
        tournamentOffers = emptyList(),
        activeTournament =
          ActiveTournamentState(
            id = "cup_early",
            name = "Early Knockout Cup",
            totalDays = 3,
            currentDay = 1,
            entryFee = 50L,
            paidByCoach = false,
            seed = 123L,
            teamName = "Soweto Street XI",
          ),
      )
    val day1LossMatch =
      makeFinishedFinalMatch(coordinator, inDay1, rating = 6.2, win = false).copy(isFinal = false)
    val afterDay1Loss = coordinator.finalizeTournamentMatch(inDay1.copy(activeTournamentMatch = day1LossMatch), "2027-06-01T00:00:00Z")
    assertTrue(afterDay1Loss.trophies.isEmpty())
    assertTrue(afterDay1Loss.activeTournament!!.finished)
  }

  @Test
  fun `academy eligibility allows free entry for NONE and HOME_TEAM and enforces trust and energy for MID and HIGH`() {
    val coordinator = makeCoordinator()
    val offer = TournamentOffer("t1", "Township Cup", 3, 100L)

    // NONE and HOME_TEAM enter freely even with low trust and red energy.
    for (tier in listOf(AcademyTier.NONE, AcademyTier.HOME_TEAM)) {
      val s = sampleSave(academyTier = tier, coachTrust = 10, energy = 15)
      val eval = coordinator.evaluateTournamentEligibility(s, offer)
      assertTrue(eval.canEnterFreely)
      assertFalse(eval.canSneakIn)
      assertNull(eval.reason)
    }

    // MID and HIGH allowed when trust >= 40 and energy not red (>= 30).
    for (tier in listOf(AcademyTier.MID, AcademyTier.HIGH)) {
      val ok = sampleSave(academyTier = tier, coachTrust = 40, energy = 30)
      val okEval = coordinator.evaluateTournamentEligibility(ok, offer)
      assertTrue(okEval.canEnterFreely)
      assertFalse(okEval.canSneakIn)

      // Low trust -> refused, can sneak in.
      val lowTrust = sampleSave(academyTier = tier, coachTrust = 39, energy = 80)
      val lowTrustEval = coordinator.evaluateTournamentEligibility(lowTrust, offer)
      assertFalse(lowTrustEval.canEnterFreely)
      assertTrue(lowTrustEval.canSneakIn)
      assertEquals("Coach refused: trust must be 40 or higher.", lowTrustEval.reason)

      // Red energy -> refused, can sneak in.
      val redEnergy = sampleSave(academyTier = tier, coachTrust = 60, energy = 29)
      val redEnergyEval = coordinator.evaluateTournamentEligibility(redEnergy, offer)
      assertFalse(redEnergyEval.canEnterFreely)
      assertTrue(redEnergyEval.canSneakIn)
      assertEquals("Coach refused: energy is red.", redEnergyEval.reason)

      // Both low trust and red energy -> combined reason, can sneak in.
      val both = sampleSave(academyTier = tier, coachTrust = 25, energy = 10)
      val bothEval = coordinator.evaluateTournamentEligibility(both, offer)
      assertFalse(bothEval.canEnterFreely)
      assertTrue(bothEval.canSneakIn)
      assertEquals("Coach refused: trust is below 40 and energy is red.", bothEval.reason)
    }
  }

  @Test
  fun `sneaking in charges no fee and drops trust 12 on 35 pct catch or enters with red energy when not caught`() {
    val coordinator = makeCoordinator()
    val offer = TournamentOffer("t1", "Township Cup", 3, 100L)
    val otherOffer = TournamentOffer("t2", "District Plate", 4, 60L)
    val refusedSave =
      sampleSave(
        academyTier = AcademyTier.HIGH,
        coachTrust = 30,
        energy = 15, // red energy
        money = 200L,
        tournamentOffers = listOf(offer, otherOffer),
      )

    // Caught (rng < 0.35): offer removed/blocked, trust -12 (30 -> 18), money unchanged (200).
    val caughtRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.20
    }
    val caughtRes = coordinator.sneakIntoTournament(refusedSave, offer, "2027-06-01T00:00:00Z", caughtRng)
    assertTrue(caughtRes is Stage6MonthCoordinator.SneakTournamentResult.Caught)
    val caughtSave = (caughtRes as Stage6MonthCoordinator.SneakTournamentResult.Caught).updatedSave
    assertEquals(18, caughtSave.coachTrust)
    assertEquals(200L, caughtSave.player.money)
    assertNull(caughtSave.activeTournament)
    assertEquals(listOf(otherOffer), caughtSave.tournamentOffers)

    // Not caught (rng >= 0.35): pays fee (200 -> 100) and starts tournament with red energy still intact.
    val safeRng = object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = 0.50
    }
    val enteredRes = coordinator.sneakIntoTournament(refusedSave, offer, "2027-06-01T00:00:00Z", safeRng)
    assertTrue(enteredRes is Stage6MonthCoordinator.SneakTournamentResult.Entered)
    val enteredSave = (enteredRes as Stage6MonthCoordinator.SneakTournamentResult.Entered).updatedSave
    assertEquals(30, enteredSave.coachTrust)
    assertEquals(100L, enteredSave.player.money)
    assertNotNull(enteredSave.activeTournament)
    assertEquals(15, enteredSave.player.energy)
  }

  @Test
  fun `hard blocks and pro contract prevent entering or sneaking and pro stops new tournament offers`() {
    val coordinator = makeCoordinator()
    val offer = TournamentOffer("t1", "Township Cup", 3, 100L)

    val injured = sampleSave(academyTier = AcademyTier.HIGH, coachTrust = 20, injuries = listOf(Injury("i1", "Ankle", InjurySeverity.MINOR, 10, 0)))
    assertFalse(coordinator.evaluateTournamentEligibility(injured, offer).canSneakIn)

    val schoolBlocked = sampleSave(academyTier = AcademyTier.HIGH, coachTrust = 20, tournamentsBlocked = true)
    assertFalse(coordinator.evaluateTournamentEligibility(schoolBlocked, offer).canSneakIn)

    val broke = sampleSave(academyTier = AcademyTier.HIGH, coachTrust = 20, money = 20L)
    assertFalse(coordinator.evaluateTournamentEligibility(broke, offer).canSneakIn)

    val proSave =
      sampleSave(
        academyTier = AcademyTier.NONE,
        age = 18,
        signedProContract = ContractSummary("eng_kingsbridge", "Kingsbridge", "england", ClubTier.A, 15000L, 18, "2030-06-01", 10, 1, 7.5, 60, 80, 70),
        proCareer = ProCareerState(activeClubId = "eng_kingsbridge", monthlyWage = 15000L, contractEndYear = 2033),
        tournamentOffers = listOf(offer),
      )
    val proEligibility = coordinator.evaluateTournamentEligibility(proSave, offer)
    assertFalse(proEligibility.canEnterFreely)
    assertFalse(proEligibility.canSneakIn)

    val refreshedPro = coordinator.ensureMonthlyOffers(proSave, "2030-06-01T00:00:00Z", Random(42L))
    assertTrue(refreshedPro.tournamentOffers.isEmpty())
  }

  @Test
  fun `v12 to v13 migration adds empty trophies list and never invents legacy trophies`() = runTest {
    val dir = tempDir.newFolder("migration_v12_v13")
    val repo = JsonFileSaveRepository(dir)
    val v12Json =
      """
      {
        "schemaVersion": 12,
        "savedAtIso": "2030-06-01T00:00:00Z",
        "rerollUsed": true,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "totalMatchesPlayed": 12,
        "totalTrophiesWon": 3,
        "player": {
          "firstName": "Thabo",
          "lastName": "Mokoena",
          "nationalityId": "south_africa",
          "hometown": "Soweto",
          "position": "ST",
          "archetypeId": "st_poacher",
          "specialSkills": [],
          "age": 18,
          "gameDate": "2030-06-01",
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
          "energy": 90,
          "happiness": 75,
          "school": 80,
          "reputation": 35,
          "hiddenScoutVisibility": 40,
          "money": 1500,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v12Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val save = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(13, save.schemaVersion)
    assertEquals(3, save.totalTrophiesWon)
    assertTrue("Legacy wins must never invent TrophyEntry rows", save.trophies.isEmpty())
  }
}
