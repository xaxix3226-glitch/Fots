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
import com.example.domain.logic.InboxEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MonthSimulator
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.logic.SchoolRules
import com.example.domain.logic.ShopEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.InboxCategory
import com.example.domain.model.InboxChoice
import com.example.domain.model.InboxChoiceType
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxTab
import com.example.domain.model.Injury
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessage
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.ShopItemId
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WiringAndSimulationTest {

  @get:Rule
  val tempDir = TemporaryFolder()

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun buildCoordinator(): Triple<Stage6MonthCoordinator, Stage7Engine, ProCareerEngine> {
    val clubs = moshi.adapter<List<ClubDefinitionDto>>(
      Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
    ).fromJson(readAsset("clubs.json"))!!.map { it.toDomain() }
    val archetypes = moshi.adapter<List<ArchetypeDto>>(
      Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
    ).fromJson(readAsset("archetypes.json"))!!.map { it.toDomain() }
    val skills = moshi.adapter<List<SpecialSkillDto>>(
      Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
    ).fromJson(readAsset("special_skills.json"))!!.map { it.toDomain() }
    val injuries = moshi.adapter<List<InjuryDefinitionDto>>(
      Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
    ).fromJson(readAsset("injuries.json"))!!.map { it.toDomain() }
    val comments = moshi.adapter<List<MonthCommentTemplateDto>>(
      Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java)
    ).fromJson(readAsset("comments.json"))!!.map { it.toDomain() }
    val moments = moshi.adapter<List<MatchMomentDto>>(
      Types.newParameterizedType(List::class.java, MatchMomentDto::class.java)
    ).fromJson(readAsset("moments.json"))!!.map { it.toDomain() }
    val jobs = moshi.adapter<List<JobDefinitionDto>>(
      Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java)
    ).fromJson(readAsset("jobs.json"))!!.map { it.toDomain() }
    val catalog = moshi.adapter(TournamentCatalogDto::class.java)
      .fromJson(readAsset("tournaments.json"))!!.toDomain()

    val stage7 = Stage7Engine(clubs = clubs, archetypes = archetypes, specialSkills = skills)
    val matchEngine = MatchEngine(
      moments = moments,
      commentary = catalog.commentary,
      specialSkills = skills,
      injuryDefinitions = injuries,
      randomMoments = true,
    )
    val simulator = MonthSimulator(
      specialSkills = skills,
      injuryDefinitions = injuries,
      commentTemplates = comments,
    )
    val coordinator = Stage6MonthCoordinator(
      matchEngine = matchEngine,
      jobs = jobs,
      tournamentCatalog = catalog,
      injuryDefinitions = injuries,
      commentTemplates = comments,
      specialSkills = skills,
      stage7Engine = stage7,
    )
    val proEngine = ProCareerEngine(
      specialSkills = skills,
      injuryDefinitions = injuries,
      commentTemplates = comments,
      matchEngine = matchEngine,
      stage7Engine = stage7,
    )
    return Triple(coordinator, stage7, proEngine)
  }

  private fun v(value: Int) = AttributeValue(value, 0.0)

  private fun makePlayer(
    age: Int = 16,
    date: String = "2027-08-01",
    money: Long = 5000L,
    energy: Int = 80,
    reputation: Int = 35,
    academyTier: AcademyTier = AcademyTier.NONE,
    injuries: List<Injury> = emptyList(),
  ): Player = Player(
    firstName = "Test",
    lastName = "Striker",
    nationalityId = "south_africa",
    hometown = "Soweto",
    position = Position.ST,
    archetypeId = "poacher",
    specialSkills = emptyList(),
    age = age,
    gameDate = date,
    attributes = PlayerAttributes(
      ballControl = BallControlAttributes(v(9), v(9), v(9), v(9)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(v(8), v(8), v(7), v(7), v(7), v(7)),
      attacking = AttackingAttributes(v(10), v(9)),
      defending = DefendingAttributes(v(4), v(4), v(4), v(4)),
      speed = SpeedAttributes(v(10), v(10), v(9), v(9)),
      powerAndFitness = PowerAndFitnessAttributes(v(9), v(9), v(9), v(9)),
      mentality = MentalityAttributes(v(8), v(8), v(8), v(8), v(8), v(8), v(8), v(8)),
      goalkeeping = null,
    ),
    hiddenGrowthRate = 1.0,
    energy = energy,
    happiness = 75,
    school = 70,
    reputation = reputation,
    hiddenScoutVisibility = 35,
    money = money,
    familyWealth = FamilyWealth.COMFORTABLE,
    academyTier = academyTier,
    injuries = injuries,
  )

  private fun makeSave(
    player: Player = makePlayer(),
    clubId: String? = null,
    proCareer: ProCareerState? = null,
  ): SaveGame = SaveGame(
    schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
    savedAtIso = "2027-08-01T00:00:00Z",
    player = player,
    clubId = clubId,
    proCareer = proCareer,
  )

  @Test
  fun shopPurchase_enforcesMoneyAndLimits_andPersists() = runTest {
    val (_, stage7, _) = buildCoordinator()
    val repo = JsonFileSaveRepository(tempDir.newFolder())
    val poor = makeSave(player = makePlayer(money = 4L))
    assertFalse(ShopEngine.itemStatus(poor, ShopItemId.EQUIPMENT_BALL, stage7).canBuy)
    assertTrue(ShopEngine.purchase(poor, ShopItemId.EQUIPMENT_BALL, stage7, "2027-08-01T00:00:00Z").isFailure)

    val rich = makeSave(player = makePlayer(money = 10000L, energy = 50))
    val ballResult = ShopEngine.purchase(rich, ShopItemId.EQUIPMENT_BALL, stage7, "2027-08-01T00:00:00Z")
    assertTrue(ballResult.isSuccess)
    val (afterBall, _) = ballResult.getOrThrow()
    assertTrue(afterBall.shopState.hasBall)
    assertEquals(10000L - ShopItemId.EQUIPMENT_BALL.price, afterBall.player.money)
    assertFalse(ShopEngine.itemStatus(afterBall, ShopItemId.EQUIPMENT_BALL, stage7).canBuy)
    assertTrue(ShopEngine.purchase(afterBall, ShopItemId.EQUIPMENT_BALL, stage7, "2027-08-01T00:00:00Z").isFailure)

    val drink1 = ShopEngine.purchase(afterBall, ShopItemId.ENERGY_SURGE_DRINK, stage7, "2027-08-01T00:00:00Z")
    assertTrue(drink1.isSuccess)
    val (afterDrink, _) = drink1.getOrThrow()
    assertFalse(ShopEngine.itemStatus(afterDrink, ShopItemId.ENERGY_SURGE_DRINK, stage7).canBuy)

    assertTrue(repo.writeSave(afterDrink) is SaveWriteResult.Success)
    val loaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertTrue(loaded.shopState.hasBall)
    assertEquals(afterDrink.player.money, loaded.player.money)
    assertEquals(afterDrink.shopState.lastEnergyDrinkPeriodKey, loaded.shopState.lastEnergyDrinkPeriodKey)
  }

  @Test
  fun inbox_schoolVsAcademyRules_senders_oncePerMonth_tabReadAndSavedReply() = runTest {
    SchoolRules.frozen = true
    val (_, stage7, _) = buildCoordinator()
    val club = stage7.getAllClubs().first()
    val repo = JsonFileSaveRepository(tempDir.newFolder())

    // School/non-academy player
    val schoolPlayer = makePlayer(
      age = 15,
      date = "2027-08-01",
      energy = 20,
      reputation = 35,
      academyTier = AcademyTier.NONE,
      injuries = listOf(Injury("inj_1", "Ankle sprain", InjurySeverity.MINOR, 10, 0)),
    )
    var schoolSave = RelationshipsEngine.ensureRelationships(makeSave(player = schoolPlayer), Random(42))
    schoolSave = schoolSave.copy(
      relationships = schoolSave.relationships.copy(headCoachNoticed = true),
    )
    val schoolGen = InboxEngine.generateMonthlyMessages(
      save = schoolSave,
      teamNewsLine = "Should not appear for school",
      coachSelected = true,
      schoolReportSummary = "Grades: B+",
      rng = Random(42),
    )
    val msgs = schoolGen.inbox.messages
    assertEquals("Doctor", msgs.first { it.category == InboxCategory.DOCTOR }.sender)
    assertEquals("Fitness", msgs.first { it.category == InboxCategory.FITNESS }.sender)
    assertTrue(msgs.none { it.category == InboxCategory.COACH })
    assertTrue(msgs.none { it.category == InboxCategory.TEAM_NEWS })
    assertTrue(msgs.none { it.category == InboxCategory.SCHOOL })
    assertTrue(msgs.none { it.category == InboxCategory.OFFER_AGENT })
    assertTrue(msgs.any { it.category == InboxCategory.OFFER_SPONSOR }) // free boots 15+/rep 30+

    // Calling again in same month must NOT reroll or duplicate
    val schoolGenAgain = InboxEngine.generateMonthlyMessages(schoolGen, rng = Random(999))
    assertEquals(schoolGen.inbox.messages, schoolGenAgain.inbox.messages)

    // Academy player
    val acadPlayer = schoolPlayer.copy(academyTier = AcademyTier.MID)
    var acadSave = RelationshipsEngine.ensureRelationships(makeSave(player = acadPlayer, clubId = club.id), Random(42))
    acadSave = acadSave.copy(relationships = acadSave.relationships.copy(headCoachNoticed = true))
    val acadGen = InboxEngine.generateMonthlyMessages(
      save = acadSave,
      teamNewsLine = "${club.name} won 2–1.",
      coachSelected = true,
      schoolReportSummary = "Grades: A",
      rng = Random(42),
    )
    assertEquals("Club Doctor", acadGen.inbox.messages.first { it.category == InboxCategory.DOCTOR }.sender)
    assertEquals("Fitness Coach", acadGen.inbox.messages.first { it.category == InboxCategory.FITNESS }.sender)
    assertTrue(acadGen.inbox.messages.any { it.category == InboxCategory.COACH })
    assertTrue(acadGen.inbox.messages.any { it.category == InboxCategory.TEAM_NEWS })
    assertTrue(acadGen.inbox.messages.none { it.category == InboxCategory.SCHOOL })

    // Reply persists and cannot be changed after save/reload
    val friendMsg = InboxMessage(
      id = "friend_reply_test",
      tab = InboxTab.PERSONAL,
      category = InboxCategory.SOCIAL,
      sender = "Sam",
      title = "Friend",
      body = "Hang out?",
      dateIso = "2027-08-01",
      monthLabel = "August 2027",
      unread = true,
      choices = listOf(
        InboxChoice("yes", "Yes", InboxChoiceType.FRIEND_YES),
        InboxChoice("no", "Not now", InboxChoiceType.FRIEND_NOT_NOW),
      ),
      sequenceNumber = 999L,
    )
    val withBothTabsUnread = acadGen.copy(
      inbox = acadGen.inbox.copy(messages = listOf(friendMsg) + acadGen.inbox.messages),
    )
    // Mark only PROFESSIONAL read -> PERSONAL message stays unread
    val afterProRead = InboxEngine.markAllNonOffersRead(withBothTabsUnread, InboxTab.PROFESSIONAL)
    assertTrue(afterProRead.inbox.messages.first { it.id == "friend_reply_test" }.unread)
    assertTrue(afterProRead.inbox.messages.filter { it.tab == InboxTab.PROFESSIONAL && !it.isOffer }.none { it.unread })

    val replied = InboxEngine.applyChoice(afterProRead, "friend_reply_test", "yes", Random(1))
    assertTrue(repo.writeSave(replied) is SaveWriteResult.Success)
    val reloaded = (repo.loadSave() as SaveLoadResult.Valid).save
    val reloadedReply = reloaded.inbox.messages.first { it.id == "friend_reply_test" }
    assertEquals("yes", reloadedReply.selectedChoiceId)
    val retry = InboxEngine.applyChoice(reloaded, "friend_reply_test", "no", Random(1))
    assertEquals("yes", retry.inbox.messages.first { it.id == "friend_reply_test" }.selectedChoiceId)

    // totalUnreadCount includes pro messages when in pro mode
    val proSave = withBothTabsUnread.copy(
      proCareer = ProCareerState(
        activeClubId = club.id,
        role = ProRole.ROTATION,
        monthlyWage = 1000L,
        contractEndYear = 2029,
        messages = listOf(
          ProMessage("pm_1", "Bonus", "Nice win", ProMessageType.INFO, "Aug 2027", unread = true),
        ),
      ),
    )
    assertTrue(InboxEngine.totalUnreadCount(proSave) >= 2)
  }

  @Test
  fun simulateMultipleTournamentsAndLeagues_recordsHistoryAndTeamNews() = runTest {
    val (coordinator, stage7, _) = buildCoordinator()
    val repo = JsonFileSaveRepository(tempDir.newFolder())
    val club = stage7.getAllClubs().first()

    // --- 1. Simulate 12 tournaments across 1, 2, and 3-day formats (mix of played & rested) ---
    var save = makeSave(player = makePlayer(age = 16, date = "2027-08-01", money = 20000L, energy = 90))
    var expectedPlayed = 0
    var expectedWins = 0
    var expectedRunnersUp = 0

    for (t in 1..12) {
      val days = when (t % 3) {
        0 -> 3
        1 -> 1
        else -> 2
      }
      val offer = TournamentOffer(
        id = "sim_tourney_$t",
        name = "Sim Cup #$t",
        totalDays = days,
        entryFee = 100L,
      )
      val entered = coordinator.enterTournament(
        save = save.copy(player = save.player.copy(energy = 90, injuries = emptyList())),
        offer = offer,
        savedAtIso = "2027-08-01T00:00:00Z",
        rng = Random(1000L + t),
      )
      assertTrue("Tournament $t should enter cleanly", entered is Stage6MonthCoordinator.EnterTournamentResult.Entered)
      save = (entered as Stage6MonthCoordinator.EnterTournamentResult.Entered).updatedSave
      assertTrue("Bracket teams must be initialized", save.activeTournament!!.teams.size == (1 shl days))

      var safety = 0
      while (save.activeTournament != null && !save.activeTournament!!.finished && safety < 10) {
        safety++
        val mode = if (t % 4 == 0) TournamentDayMode.REST else TournamentDayMode.PLAY_FULLY
        save = coordinator.startTournamentDay(save, mode, "2027-08-01T00:00:00Z")
        if (save.activeTournamentMatch != null && !save.activeTournamentMatch!!.finished) {
          save = save.copy(
            activeTournamentMatch = coordinator.matchEngine.simRest(save.player, save.activeTournamentMatch!!, save.currentForm),
          )
          save = coordinator.finalizeTournamentMatch(save, "2027-08-01T00:00:00Z")
        }
      }
      val finished = save.activeTournament!!
      assertTrue("Tournament $t must finish", finished.finished)
      expectedPlayed++
      if (finished.wonTrophy) expectedWins++
      if (finished.finalPosition == "Runner-up") expectedRunnersUp++

      val latestRecord = save.tournamentHistory.first()
      assertEquals("Sim Cup #$t", latestRecord.name)
      assertTrue("Matches must be recorded", latestRecord.matches.isNotEmpty())
      assertTrue("Champion must be crowned", latestRecord.championName.isNotBlank())
      assertTrue("Final score must be recorded", latestRecord.finalScore.isNotBlank())
      assertTrue("My team players must be recorded", latestRecord.myTeamPlayers.isNotEmpty())
      if (days >= 2) {
        assertTrue("Awards must be computed for $days-day tournament", latestRecord.awardWinners.isNotEmpty())
      }
      if (days == 3) {
        assertTrue("3-day bracket must record all 7 matches", latestRecord.matches.size == 7)
      }
      assertEquals(expectedPlayed, save.tournamentHistoryTotals.played)
      save = save.copy(activeTournament = null, activeTournamentMatch = null)
    }

    assertEquals(12, save.tournamentHistory.size)
    assertEquals(expectedPlayed, save.tournamentHistoryTotals.played)
    assertEquals(expectedWins, save.tournamentHistoryTotals.won)
    assertEquals(expectedRunnersUp, save.tournamentHistoryTotals.runnersUp)
    val sumGoals = save.tournamentHistory.sumOf { it.playerStats.goals }
    val sumAssists = save.tournamentHistory.sumOf { it.playerStats.assists }
    assertEquals(sumGoals, save.tournamentHistoryTotals.totalGoals)
    assertEquals(sumAssists, save.tournamentHistoryTotals.totalAssists)

    assertTrue(repo.writeSave(save) is SaveWriteResult.Success)
    val reloaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertEquals(12, reloaded.tournamentHistory.size)
    assertEquals(save.tournamentHistoryTotals, reloaded.tournamentHistoryTotals)

    // --- 2. Simulate 3 academy weekly months (league matches + monthly inbox generation) ---
    var acadSave = makeSave(
      player = makePlayer(age = 16, date = "2027-08-01", money = 500L, energy = 90, academyTier = AcademyTier.MID),
      clubId = club.id,
    )
    var leagueMatchesPlayedInSeason = 0
    for (weekStep in 1..12) {
      acadSave = AcademyWeeklyEngine.startOrResumeWeek(acadSave, coordinator, "2027-08-01T00:00:00Z", seed = 500L + weekStep)
      var guard = 0
      while (acadSave.activeAcademyWeekRun != null && guard < 20) {
        guard++
        val run = acadSave.activeAcademyWeekRun!!
        if (run.pendingChallenge != null) {
          acadSave = AcademyWeeklyEngine.acknowledgePendingChallengeAndContinue(acadSave, coordinator, "2027-08-01T00:00:00Z")
        } else if (run.pendingMatch != null) {
          val m = coordinator.matchEngine.simRest(acadSave.player, run.pendingMatch!!, acadSave.currentForm)
          acadSave = acadSave.copy(activeAcademyWeekRun = run.copy(pendingMatch = m))
          acadSave = AcademyWeeklyEngine.acknowledgePendingMatchAndContinue(acadSave, coordinator, "2027-08-01T00:00:00Z")
        } else {
          break
        }
      }
      leagueMatchesPlayedInSeason = acadSave.leagueSeason?.fixtures?.count { it.played } ?: 0
    }
    assertTrue("League fixtures must be played", leagueMatchesPlayedInSeason > 0)
    assertTrue(
      "Team news messages must be added after league matches",
      acadSave.inbox.messages.any { it.category == InboxCategory.TEAM_NEWS },
    )
    assertTrue(
      "Monthly inbox generation must have recorded a month key",
      !acadSave.inbox.lastGeneratedMonthKey.isNullOrBlank(),
    )
    println(
      "SIM_SUMMARY: tournaments=${save.tournamentHistoryTotals.played}, wins=${save.tournamentHistoryTotals.won}, " +
        "runnersUp=${save.tournamentHistoryTotals.runnersUp}, goals=${save.tournamentHistoryTotals.totalGoals}, " +
        "assists=${save.tournamentHistoryTotals.totalAssists}, leagueFixturesPlayed=$leagueMatchesPlayedInSeason, " +
        "teamNewsMsgs=${acadSave.inbox.messages.count { it.category == InboxCategory.TEAM_NEWS }}",
    )
  }
}
