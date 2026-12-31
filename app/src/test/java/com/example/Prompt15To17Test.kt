package com.example

import com.example.data.JsonFileSaveRepository
import com.example.domain.logic.LeagueAndRivalsEngine
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.MAX_TOURNAMENT_HISTORY
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.RIVAL_FIRST_NAMES
import com.example.domain.model.RIVAL_LAST_NAMES
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentHistoryRecord
import com.example.domain.model.TournamentHistoryTotals
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class Prompt15To17Test {

  private fun v(x: Int) = AttributeValue(x, 0.0)

  private fun testPlayer(
    position: Position = Position.ST,
    age: Int = 15,
    gameDate: String = "2027-01-01",
  ): Player =
    Player(
      firstName = "Luka",
      lastName = "Mokoena",
      nationalityId = "za",
      hometown = "Soweto",
      position = position,
      archetypeId = "st_poacher",
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(8), v(8), v(8), v(8)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(v(8), v(8), v(8), v(8), v(8), v(8)),
          attacking = AttackingAttributes(v(8), v(8)),
          defending = DefendingAttributes(v(8), v(8), v(8), v(8)),
          speed = SpeedAttributes(v(8), v(8), v(8), v(8)),
          powerAndFitness = PowerAndFitnessAttributes(v(8), v(8), v(8), v(8)),
          mentality = MentalityAttributes(v(8), v(8), v(8), v(8), v(8), v(8), v(8), v(8)),
          goalkeeping = null,
        ),
      hiddenGrowthRate = 1.0,
      energy = 90,
      happiness = 75,
      school = 80,
      reputation = 30,
      hiddenScoutVisibility = 40,
      money = 2000L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
      injuries = emptyList(),
    )

  private fun testClubs(): List<ClubDefinition> =
    listOf(
      ClubDefinition("c_home", "Soweto Stars", "za", ClubTier.C),
      ClubDefinition("c_b1", "Rand Rovers", "za", ClubTier.B),
      ClubDefinition("c_b2", "Cape Bay", "za", ClubTier.B),
      ClubDefinition("c_c1", "Durban City", "za", ClubTier.C),
      ClubDefinition("c_c2", "Pretoria Youth", "za", ClubTier.C),
      ClubDefinition("c_c3", "Tshwane XI", "za", ClubTier.C),
      ClubDefinition("c_c4", "Gqeberha FC", "za", ClubTier.C),
      ClubDefinition("c_c_legacy", "Old Legacy FC", "za", ClubTier.C, legacy = true),
      ClubDefinition("c_a1", "Jozi Chiefs", "za", ClubTier.A),
      ClubDefinition("c_other", "London FC", "eng", ClubTier.C),
    )

  private fun testSave(player: Player = testPlayer()): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-01-01T00:00:00Z",
      player = player,
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = true,
      clubId = "c_home",
    )

  @Test
  fun leagueSchedule_eightClubs_sameDivisionSyntheticPad_28Matches_2H2A_noJunJul() {
    val clubs = testClubs()
    val playerClub = clubs.first()
    val picked = LeagueAndRivalsEngine.pickLeagueClubs(clubs, playerClub, seed = 42L)
    assertEquals(8, picked.size)
    assertEquals("c_home", picked.first().id)
    assertTrue("Should exclude other nations", picked.none { it.nationId != "za" })
    assertTrue("Should exclude legacy clubs", picked.none { it.legacy })
    assertTrue("Should only use same tier", picked.all { it.tier == ClubTier.C })
    // Real same-division clubs included plus 3 synthetic academy teams to reach 8.
    assertTrue(picked.map { it.id }.containsAll(listOf("c_c1", "c_c2", "c_c3", "c_c4")))

    val season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = testSave(),
        allClubs = clubs,
        playerClub = playerClub,
        startYear = 2027,
        isMidSeasonJanJoin = false,
        seed = 42L,
      )
    assertEquals(112, season.fixtures.size) // 28 rounds * 4 matches
    assertTrue("No June or July matches allowed", season.fixtures.none { it.monthNumber == 6 || it.monthNumber == 7 })

    val byMonth = season.fixtures.filter { it.homeClubId == "c_home" || it.awayClubId == "c_home" }.groupBy { it.monthNumber }
    assertEquals(listOf(1, 2, 3, 4, 5, 8, 9, 10, 11, 12), byMonth.keys.sorted())
    assertEquals(2, byMonth[8]?.size)
    assertEquals(2, byMonth[5]?.size)
    listOf(9, 10, 11, 12, 1, 2, 3, 4).forEach { m -> assertEquals("Month $m should have 3 matches", 3, byMonth[m]?.size) }

    // Verify 28 matches per club and exact 2 home + 2 away per opponent.
    for (id in season.clubIds) {
      val clubFx = season.fixtures.filter { it.homeClubId == id || it.awayClubId == id }
      assertEquals(28, clubFx.size)
      for (opp in season.clubIds.filter { it != id }) {
        val hCount = clubFx.count { it.homeClubId == id && it.awayClubId == opp }
        val aCount = clubFx.count { it.homeClubId == opp && it.awayClubId == id }
        assertEquals("Home count vs $opp", 2, hCount)
        assertEquals("Away count vs $opp", 2, aCount)
      }
    }
  }

  @Test
  fun rivalNames_comeStrictlyFromPromptLists() {
    val squad = LeagueAndRivalsEngine.generateRivalSquad("team_x", teamLevel = 10, age = 15, seed = 99L)
    assertEquals(11, squad.size)
    for (p in squad) {
      val parts = p.name.split(" ", limit = 2)
      assertEquals(2, parts.size)
      assertTrue("First name invalid: ${parts[0]}", parts[0] in RIVAL_FIRST_NAMES)
      assertTrue("Last name invalid: ${parts[1]}", parts[1] in RIVAL_LAST_NAMES)
      assertTrue("Strength out of range [8..13]: ${p.strength}", p.strength in 8..13)
    }
  }

  @Test
  fun tableMath_sorting_andNoRerolls() {
    val clubs = testClubs()
    var season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = testSave(),
        allClubs = clubs,
        playerClub = clubs.first(),
        startYear = 2027,
        isMidSeasonJanJoin = false,
        seed = 123L,
      )
    assertTrue(season.fixtures.all { it.monthNumber in listOf(8, 9, 10, 11, 12, 1, 2, 3, 4, 5) })

    val fx0 = season.fixtures.first()
    val userLine =
      MatchPlayerStatLine(
        playerId = LeagueAndRivalsEngine.USER_PLAYER_ID,
        playerName = "Luka Mokoena",
        teamId = fx0.homeClubId,
        position = Position.ST,
        goals = 2,
        assists = 1,
        rating = 8.4,
        started = true,
        isUser = true,
      )
    season =
      LeagueAndRivalsEngine.recordLeagueFixtureResult(
        season = season,
        matchId = fx0.matchId,
        homeGoalsOverride = 3,
        awayGoalsOverride = 1,
        userStatLine = userLine,
        userIsHome = fx0.homeClubId == "c_home",
        seed = 123L,
      )
    val playedFx = season.fixtures.first { it.matchId == fx0.matchId }
    assertTrue(playedFx.played)
    assertEquals(3, playedFx.homeScorers.size)
    assertEquals(1, playedFx.awayScorers.size)

    // Recording again must NOT reroll or alter anything.
    val secondCall =
      LeagueAndRivalsEngine.recordLeagueFixtureResult(
        season = season,
        matchId = fx0.matchId,
        homeGoalsOverride = 0,
        awayGoalsOverride = 5,
        seed = 999L,
      )
    val stillSame = secondCall.fixtures.first { it.matchId == fx0.matchId }
    assertEquals(3, stillSame.homeGoals)
    assertEquals(1, stillSame.awayGoals)
    assertEquals(playedFx.homeScorers, stillSame.homeScorers)

    // Simulate the whole season and verify total GF == total GA and points == 3W + D.
    for (fx in season.fixtures.filter { !it.played }) {
      season = LeagueAndRivalsEngine.recordLeagueFixtureResult(season, fx.matchId, seed = 123L)
    }
    val totalGF = season.table.sumOf { it.goalsFor }
    val totalGA = season.table.sumOf { it.goalsAgainst }
    assertEquals(totalGF, totalGA)
    season.table.forEach { row ->
      assertEquals(28, row.played)
      assertEquals(row.won * 3 + row.drawn, row.points)
      assertEquals(row.goalsFor - row.goalsAgainst, row.goalDifference)
      assertEquals(5, row.lastFive.size)
    }
    // Verify goal totals add up across all fixtures.
    season.fixtures.forEach { fx ->
      assertEquals(fx.homeGoals, fx.homeScorers.size)
      assertEquals(fx.awayGoals, fx.awayScorers.size)
    }
    // Verify strict sort order.
    for (i in 0 until season.table.lastIndex) {
      val a = season.table[i]
      val b = season.table[i + 1]
      val ok =
        a.points > b.points ||
          (a.points == b.points && a.goalDifference > b.goalDifference) ||
          (a.points == b.points && a.goalDifference == b.goalDifference && a.goalsFor > b.goalsFor) ||
          (a.points == b.points && a.goalDifference == b.goalDifference && a.goalsFor == b.goalsFor && a.clubName <= b.clubName)
      assertTrue("Table not sorted between ${a.clubName} and ${b.clubName}", ok)
    }
  }

  @Test
  fun awardsRanking_minMatches_andTieBreakers() {
    val players =
      listOf(
        // Ineligible (only 1 match in tournament)
        RivalPlayer("p0", "One Match", "t1", Position.ST, 15, 10, appearances = 1, goals = 10, ratingSum = 9.5, ratingCount = 1),
        // Tied on 4 goals: fewer matches wins!
        RivalPlayer("p1", "Alice Few", "t1", Position.ST, 15, 10, appearances = 2, goals = 4, ratingSum = 14.0, ratingCount = 2),
        RivalPlayer("p2", "Bob Many", "t1", Position.ST, 15, 10, appearances = 3, goals = 4, ratingSum = 27.0, ratingCount = 3),
        // Tied on 4 goals AND 2 matches: higher avg rating wins!
        RivalPlayer("p3", "Cara High", "t1", Position.ST, 15, 10, appearances = 2, goals = 4, ratingSum = 17.0, ratingCount = 2, isUser = true),
      )
    val standings =
      LeagueAndRivalsEngine.computeAwardStandings(
        players = players,
        teamNames = mapOf("t1" to "Team 1"),
        isTournament = true,
      )
    val goldenBoot = standings.first { it.category == "Golden Boot" }.entries
    assertEquals(3, goldenBoot.size) // p0 excluded (< 2 matches)
    assertEquals("p3", goldenBoot[0].playerId) // 4G, 2m, 8.50
    assertEquals("p1", goldenBoot[1].playerId) // 4G, 2m, 7.00
    assertEquals("p2", goldenBoot[2].playerId) // 4G, 3m, 9.00
  }

  @Test
  fun tournamentKnockout_simulatesRemainingRounds_andCappedAt100HistoryPreservesTotals() {
    val player = testPlayer()
    val (teams, rem) =
      LeagueAndRivalsEngine.initializeTournamentBracket(
        userTeamName = "Soweto Street XI",
        player = player,
        totalDays = 3, // 8-team bracket
        seed = 77L,
      )
    val state =
      ActiveTournamentState(
        id = "cup_1",
        name = "Soweto Cup",
        totalDays = 3,
        currentDay = 1,
        entryFee = 100L,
        paidByCoach = false,
        seed = 77L,
        teamName = "Soweto Street XI",
        teams = teams,
        remainingTeamIds = rem,
      )
    val userLine =
      MatchPlayerStatLine(
        playerId = LeagueAndRivalsEngine.USER_PLAYER_ID,
        playerName = player.name,
        teamId = "t_team_0",
        position = player.position,
        goals = 1,
        assists = 1,
        rating = 7.4,
        started = true,
        isUser = true,
      )
    // User loses Quarter-final -> engine must simulate remaining semis & final!
    val after =
      LeagueAndRivalsEngine.advanceTournamentRoundAndMaybeFinish(
        state = state,
        userWonMatch = false,
        userHomeGoals = 1,
        userAwayGoals = 2,
        userShootoutWin = null,
        userStatLine = userLine,
        userWithdrewInjured = false,
        seed = 77L,
      )
    assertEquals(1, after.remainingTeamIds.size)
    assertTrue(after.championName.isNotBlank())
    assertTrue(after.finalScore.isNotBlank())
    assertEquals(7, after.completedMatches.size) // 4 QF + 2 SF + 1 Final
    assertEquals("Quarter-final", after.finalPosition)

    // Test cap at 100 while preserving totals.
    var list = emptyList<TournamentHistoryRecord>()
    var totals = TournamentHistoryTotals()
    repeat(105) { idx ->
      val rec =
        LeagueAndRivalsEngine.buildHistoryRecord(
          state = after.copy(seed = idx.toLong(), finalPosition = if (idx == 0) "Winner" else "Quarter-final"),
          monthYear = "Jan 2027",
          age = 15,
        )
      val (nextL, nextT) = LeagueAndRivalsEngine.appendTournamentHistory(list, totals, rec)
      list = nextL
      totals = nextT
    }
    assertEquals(MAX_TOURNAMENT_HISTORY, list.size)
    assertEquals(105, totals.played)
    assertEquals(1, totals.won)
    assertEquals(105, totals.totalGoals)
    assertEquals(105, totals.totalAssists)
  }

  @Test
  fun migrationV13ToV14_andMoshiRoundTrip_succeedsWithoutKotlinPairErrors() = runTest {
    val dir = Files.createTempDirectory("p15_17_test").toFile()
    val repo = JsonFileSaveRepository(dir)
    val v13Json =
      """
      {
        "schemaVersion": 13,
        "savedAtIso": "2027-03-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "totalTrophiesWon": 1,
        "trophies": [],
        "player": {
          "firstName": "Luka",
          "lastName": "Mokoena",
          "nationalityId": "za",
          "hometown": "Soweto",
          "position": "ST",
          "archetypeId": "st_poacher",
          "specialSkills": [],
          "age": 15,
          "gameDate": "2027-03-01",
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
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v13Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val migrated = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
    assertTrue("Never invent past tournament history", migrated.tournamentHistory.isEmpty())
    assertEquals(0, migrated.tournamentHistoryTotals.played)

    // Save a league season + history record and verify round-trip serialization.
    val clubs = testClubs()
    val season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = migrated,
        allClubs = clubs,
        playerClub = clubs.first(),
        startYear = 2027,
        isMidSeasonJanJoin = false,
        seed = 55L,
      )
    val playedSeason =
      LeagueAndRivalsEngine.recordLeagueFixtureResult(season, season.fixtures.first().matchId, seed = 55L)
    val withData = migrated.copy(leagueSeason = playedSeason, clubId = "c_home")
    val writeRes = repo.writeSave(withData)
    assertTrue("Expected write success, got $writeRes", writeRes is SaveWriteResult.Success)
    val reloaded = repo.loadSave()
    assertTrue("Expected Valid reloaded save, got $reloaded", reloaded is SaveLoadResult.Valid)
    val reloadedSave = (reloaded as SaveLoadResult.Valid).save
    assertNotNull(reloadedSave.leagueSeason)
    assertEquals(112, reloadedSave.leagueSeason!!.fixtures.size)
    assertFalse(reloadedSave.leagueSeason!!.fixtures.first { it.played }.homeScorers.isEmpty() && reloadedSave.leagueSeason!!.fixtures.first { it.played }.homeGoals > 0)
  }

  @Test
  fun migrationV13WithTallies_toLatest_preservesTalliesAndAddsEmptyLeagueHistory() = runTest {
    val dir = Files.createTempDirectory("p15_v13_tallies").toFile()
    val repo = JsonFileSaveRepository(dir)
    val v13TalliesJson =
      """
      {
        "schemaVersion": 13,
        "savedAtIso": "2027-06-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "totalTrophiesWon": 0,
        "trophies": [],
        "monthTally": {"appearances":2,"starts":2,"goals":3,"assists":1,"tackles":2,"saves":0,"ratingSum":15.4,"ratingCount":2},
        "seasonTally": {"appearances":8,"starts":7,"goals":10,"assists":4,"tackles":6,"saves":0,"ratingSum":59.2,"ratingCount":8},
        "careerTally": {"appearances":15,"starts":12,"goals":18,"assists":7,"tackles":10,"saves":0,"ratingSum":110.0,"ratingCount":15},
        "seasonHistory": [
          {"label":"2026/27","age":14,"team":"Soweto Stars","tally":{"appearances":7,"starts":5,"goals":8,"assists":3,"tackles":4,"saves":0,"ratingSum":50.8,"ratingCount":7},"awards":["Academy Golden Boot"]}
        ],
        "player": {
          "firstName": "Luka",
          "lastName": "Mokoena",
          "nationalityId": "za",
          "hometown": "Soweto",
          "position": "ST",
          "archetypeId": "st_poacher",
          "specialSkills": [],
          "age": 15,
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
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v13TalliesJson)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val migrated = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
    assertEquals(2, migrated.monthTally.appearances)
    assertEquals(10, migrated.seasonTally.goals)
    assertEquals(18, migrated.careerTally.goals)
    assertEquals(1, migrated.seasonHistory.size)
    assertEquals("2026/27", migrated.seasonHistory.first().label)
    assertTrue(migrated.tournamentHistory.isEmpty())
    assertEquals(0, migrated.tournamentHistoryTotals.played)
  }

  @Test
  fun migrationV14WithLeagueHistory_toLatest_preservesHistoryAndAddsEmptyTallies() = runTest {
    val dir = Files.createTempDirectory("p15_v14_league").toFile()
    val repo = JsonFileSaveRepository(dir)
    val v14Json =
      """
      {
        "schemaVersion": 14,
        "savedAtIso": "2027-04-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "totalTrophiesWon": 1,
        "trophies": [],
        "tournamentHistory": [],
        "tournamentHistoryTotals": {"played":3,"won":1,"runnersUp":1,"totalGoals":5,"totalAssists":2},
        "player": {
          "firstName": "Luka",
          "lastName": "Mokoena",
          "nationalityId": "za",
          "hometown": "Soweto",
          "position": "ST",
          "archetypeId": "st_poacher",
          "specialSkills": [],
          "age": 15,
          "gameDate": "2027-04-01",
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
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v14Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val migrated = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
    assertEquals(3, migrated.tournamentHistoryTotals.played)
    assertEquals(1, migrated.tournamentHistoryTotals.won)
    assertEquals(5, migrated.tournamentHistoryTotals.totalGoals)
    assertEquals(0, migrated.monthTally.appearances)
    assertEquals(0, migrated.seasonTally.appearances)
    assertEquals(0, migrated.careerTally.appearances)
    assertTrue(migrated.seasonHistory.isEmpty())
  }
}
