package com.example

import com.example.data.json.ActiveMatchStateDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.LeagueAndRivalsEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MomentGenerator
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchPhase
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentGroup
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SaveGame
import com.example.domain.model.ScheduledMatchMoment
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.HalfTimeChoice
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeammateScoringTest {

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun createMatchEngine(randomMoments: Boolean = true): MatchEngine {
    val moments =
      moshi
        .adapter<List<MatchMomentDto>>(
          Types.newParameterizedType(List::class.java, MatchMomentDto::class.java)
        ).fromJson(readAsset("moments.json"))!!
        .map { it.toDomain() }
    val tournaments =
      moshi
        .adapter(TournamentCatalogDto::class.java)
        .fromJson(readAsset("tournaments.json"))!!
        .toDomain()
    val skills =
      moshi
        .adapter<List<SpecialSkillDto>>(
          Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
        ).fromJson(readAsset("special_skills.json"))!!
        .map { it.toDomain() }
    val injuries =
      moshi
        .adapter<List<InjuryDefinitionDto>>(
          Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
        ).fromJson(readAsset("injuries.json"))!!
        .map { it.toDomain() }
    return MatchEngine(
      moments = moments,
      commentary = tournaments.commentary,
      specialSkills = skills,
      injuryDefinitions = injuries,
      randomMoments = randomMoments,
    )
  }

  private fun v(x: Int) = AttributeValue(x, 0.0)

  private fun makePlayer(
    position: Position = Position.ST,
    firstName: String = "Luka",
    lastName: String = "Mokoena",
    statLevel: Int = 10,
  ): Player =
    Player(
      firstName = firstName,
      lastName = lastName,
      nationalityId = "za",
      hometown = "Soweto",
      position = position,
      archetypeId = "st_poacher",
      specialSkills = emptyList(),
      age = 16,
      gameDate = "2027-08-01",
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(statLevel), v(statLevel), v(statLevel), v(statLevel)),
          passingAndSetPieces =
            PassingAndSetPiecesAttributes(
              v(statLevel), v(statLevel), v(statLevel), v(statLevel), v(statLevel), v(statLevel)
            ),
          attacking = AttackingAttributes(v(statLevel), v(statLevel)),
          defending = DefendingAttributes(v(statLevel), v(statLevel), v(statLevel), v(statLevel)),
          speed = SpeedAttributes(v(statLevel), v(statLevel), v(statLevel), v(statLevel)),
          powerAndFitness = PowerAndFitnessAttributes(v(statLevel), v(statLevel), v(statLevel), v(statLevel)),
          mentality =
            MentalityAttributes(
              v(statLevel), v(statLevel), v(statLevel), v(statLevel),
              v(statLevel), v(statLevel), v(statLevel), v(statLevel),
            ),
          goalkeeping = null,
        ),
      hiddenGrowthRate = 1.0,
      energy = 95,
      happiness = 80,
      school = 80,
      reputation = 30,
      hiddenScoutVisibility = 40,
      money = 1000L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
      injuries = emptyList(),
    )

  private fun makeSave(player: Player): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-08-01T00:00:00Z",
      player = player,
      rerollUsed = false,
      revealCompleted = true,
      respinUsed = false,
      wheelAccepted = true,
      clubId = "c_home",
    )

  private fun testClubs(): List<ClubDefinition> =
    listOf(
      ClubDefinition("c_home", "Soweto Stars", "za", ClubTier.C),
      ClubDefinition("c_1", "Rand Rovers", "za", ClubTier.C),
      ClubDefinition("c_2", "Cape Bay", "za", ClubTier.C),
      ClubDefinition("c_3", "Durban City", "za", ClubTier.C),
      ClubDefinition("c_4", "Pretoria Youth", "za", ClubTier.C),
      ClubDefinition("c_5", "Tshwane XI", "za", ClubTier.C),
      ClubDefinition("c_6", "Gqeberha FC", "za", ClubTier.C),
      ClubDefinition("c_7", "Jozi United", "za", ClubTier.C),
    )

  private fun parseGoalLines(logs: List<String>, isOpponent: Boolean): List<Pair<String, String?>> {
    val teamRegex = Regex("""^GOAL! (.+?) scores!(?: \(Assist: (.+?)\))?$""")
    val oppRegex = Regex("""^GOAL \(.+?\)! (.+?) scores!(?: \(Assist: (.+?)\))?$""")
    val regex = if (isOpponent) oppRegex else teamRegex
    return logs.mapNotNull { line ->
      regex.matchEntire(line)?.let { m ->
        m.groupValues[1] to m.groupValues[2].takeIf { it.isNotBlank() }
      }
    }
  }

  @Test
  fun attackersGetNormalBackgroundGoalRateWithOwnGoalShareOne() {
    val engine = createMatchEngine(randomMoments = true)
    val striker = makePlayer(position = Position.ST, statLevel = 12)
    val samples = 250
    var totalBgFor = 0
    for (s in 1..samples) {
      val state =
        engine.startMatch(
          matchId = "rate_$s",
          player = striker,
          form = FormLevel.AVERAGE,
          context = MatchContextType.LEAGUE_MATCH,
          title = "League Match",
          isFinal = false,
          dayMode = null,
          seed = s.toLong() * 7919L,
          teamStrengthOverride = 12,
          opponentStrengthOverride = 12,
        )
      val finished = engine.simRest(striker, state, FormLevel.AVERAGE)
      totalBgFor += finished.teamGoals
    }
    val average = totalBgFor.toDouble() / samples
    // Even match (12 vs 12) team goals with normal striker participation should average realistic ~1.1–1.6 goals/match.
    assertTrue("Expected average team goals near 1.25, got $average", average > 0.9 && average < 1.85)
  }

  @Test
  fun backgroundGoalsNameTeammatesWeightedByPositionAndNeverPickPlayer() {
    val engine = createMatchEngine(randomMoments = true)
    val player = makePlayer(position = Position.CAM, statLevel = 12)
    val squad =
      LeagueAndRivalsEngine.generateRivalSquad(
        teamId = "c_home",
        teamLevel = 15,
        age = player.age,
        seed = 42L,
        excludeUserPosition = player.position,
        userPlayer = player,
      )
    val teammateNames = squad.filterNot { it.isUser }.map { it.name }.toSet()
    val positionByName = squad.associate { it.name to it.position }

    var stGoals = 0
    var gkGoals = 0
    var totalBgFor = 0

    for (s in 1..200) {
      val state =
        engine.startMatch(
          matchId = "bg_$s",
          player = player,
          form = FormLevel.AVERAGE,
          context = MatchContextType.LEAGUE_MATCH,
          title = "League Match",
          isFinal = false,
          dayMode = null,
          seed = s.toLong() * 1009L,
          teamStrengthOverride = 15,
          opponentStrengthOverride = 10,
          squad = squad,
        )
      // Advance full live match with empty user moments so only teammate background chances score.
      // Note: give at least 1 off-minute or check excludeUser in sim? Even better: schedule = emptyList triggers excludeUser via activeMoment? No: advanceLiveStrengthMinutes checks `initialState.onPitch`!
      val finished = engine.simRest(player, state.copy(schedule = emptyList()), FormLevel.AVERAGE)
      val feedGoals = parseGoalLines(finished.commentaryLog.map { it.text }, isOpponent = false)
      totalBgFor += feedGoals.size
      for ((scorerName, assisterName) in feedGoals) {
        assertTrue("Background scorer must be a real squad teammate ($scorerName)", scorerName in teammateNames)
        assertFalse("Background scorer must never be the player", scorerName == player.name)
        if (assisterName != null) {
          assertTrue("Background assister must be a real squad teammate ($assisterName)", assisterName in teammateNames)
          assertFalse("Background assister must never be the player", assisterName == player.name)
          assertFalse("Player cannot assist their own goal", assisterName == scorerName)
        }
        when (positionByName[scorerName]) {
          Position.ST -> stGoals += 1
          Position.GK -> gkGoals += 1
          else -> {}
        }
      }
    }

    assertTrue("Expected enough background goals in sample, got $totalBgFor", totalBgFor > 150)
    assertTrue("Striker should score far more background goals than GK ($stGoals vs $gkGoals)", stGoals > gkGoals * 5)
  }

  @Test
  fun passCreatesChanceShowsTeammateNameAndGivesPlayerAssist() {
    val engine = createMatchEngine(randomMoments = true)
    val player = makePlayer(position = Position.CAM, statLevel = 20)
    val squad =
      LeagueAndRivalsEngine.generateRivalSquad(
        teamId = "c_home",
        teamLevel = 16,
        age = player.age,
        seed = 99L,
        excludeUserPosition = player.position,
        userPlayer = player,
      )
    val teammateNames = squad.filterNot { it.isUser }.map { it.name }.toSet()

    // Find a generated CHANCE moment with a PASS choice (which is an assist opportunity).
    var assistMomentId: String? = null
    var passChoiceIdx = -1
    var passChoiceLabel = ""
    for (s in 1L..500L) {
      val id = MomentGenerator.opening(MomentGroup.MID, true, Random(s))
      val m = MomentGenerator.moment(id) ?: continue
      val idx = m.choices.indexOfFirst { MomentGenerator.isAssist(id, it.label) }
      if (idx >= 0) {
        assistMomentId = id
        passChoiceIdx = idx
        passChoiceLabel = m.choices[idx].label
        break
      }
    }
    assertNotNull("Could not find a generated pass-assist big moment", assistMomentId)
    assertTrue(MomentGenerator.isAssist(assistMomentId!!, passChoiceLabel))

    var verifiedAssistGoal = false
    for (seed in 1L..100L) {
      val base =
        engine.startMatch(
          matchId = "assist_$seed",
          player = player,
          form = FormLevel.EXCELLENT,
          context = MatchContextType.LEAGUE_MATCH,
          title = "League Match",
          isFinal = false,
          dayMode = null,
          seed = seed * 31337L,
          teamStrengthOverride = 20,
          opponentStrengthOverride = 8,
          squad = squad,
        )
      val forced =
        base.copy(
          phase = MatchPhase.LIVE,
          displayMinute = 30,
          schedule = listOf(ScheduledMatchMoment(momentId = assistMomentId, minute = 30, isBig = true)),
          currentIndex = 0,
          scheduledBgGoals = emptyList(),
        )
      val after = engine.resolveCurrentMoment(player, forced, passChoiceIdx, FormLevel.EXCELLENT)
      if (after.assists == 1 && after.teamGoals == 1) {
        assertEquals(0, after.goalsScored)
        assertEquals(1, after.teamScorers.size)
        assertEquals(1, after.teamAssisters.size)
        val finisherName = after.teamScorers.single()
        assertTrue("Finisher must be a real squad teammate", finisherName in teammateNames)
        assertFalse("Finisher must never be the player", finisherName == player.name)
        assertEquals(player.name, after.teamAssisters.single())
        val feedGoals = parseGoalLines(after.commentaryLog.map { it.text }, isOpponent = false)
        assertEquals(listOf(finisherName to player.name), feedGoals)
        verifiedAssistGoal = true
        break
      }
    }
    assertTrue("Expected at least one successful pass-assist goal finished by a teammate", verifiedAssistGoal)
  }

  @Test
  fun feedScoreFixtureAndStatsTablesAlwaysMatchWithoutRepicking() {
    val engine = createMatchEngine(randomMoments = true)
    val player = makePlayer(position = Position.ST, statLevel = 12)
    val clubs = testClubs()
    val homeClub = clubs.first()

    var season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = makeSave(player),
        allClubs = clubs,
        playerClub = homeClub,
        startYear = 2027,
        seed = 12345L,
      )

    // Pick both a home fixture and an away fixture for the user.
    val userFixtures =
      listOfNotNull(
        season.fixtures.firstOrNull { it.homeClubId == homeClub.id },
        season.fixtures.firstOrNull { it.awayClubId == homeClub.id },
      )
    assertEquals(2, userFixtures.size)

    for ((idx, fx) in userFixtures.withIndex()) {
      val userIsHome = fx.homeClubId == homeClub.id
      val oppId = if (userIsHome) fx.awayClubId else fx.homeClubId
      val userSquad = season.allPlayers.filter { it.teamId == homeClub.id }
      val oppSquad = season.allPlayers.filter { it.teamId == oppId }

      val started =
        engine.startMatch(
          matchId = fx.matchId,
          player = player,
          form = FormLevel.GOOD,
          context = MatchContextType.LEAGUE_MATCH,
          title = "Match ${idx + 1}",
          isFinal = false,
          dayMode = null,
          seed = 5000L + idx * 997L,
          teamStrengthOverride = 14,
          opponentStrengthOverride = 11,
          squad = userSquad,
          opponentSquad = oppSquad,
        )

      // Test both live tickLiveMinute path (first fixture) and simRest path (second fixture).
      val finished =
        if (idx == 0) {
          var s = engine.kickOff(started)
          var guard = 0
          while (!s.finished && guard < 400) {
            guard++
            s =
              when (s.phase) {
                MatchPhase.HALF_TIME -> engine.applyHalfTimeChoice(player, s, HalfTimeChoice.PLAY_SAFE)
                MatchPhase.LIVE -> {
                  val m = engine.activeMomentAtCurrentMinute(s)
                  if (m != null) engine.resolveCurrentMoment(player, s, 0, FormLevel.GOOD)
                  else engine.tickLiveMinute(player, s)
                }
                else -> engine.simRest(player, s, FormLevel.GOOD)
              }
          }
          assertTrue(s.finished)
          s
        } else {
          engine.simRest(player, started, FormLevel.GOOD)
        }

      // Verify feed vs ActiveMatchState score & lists.
      val feedTeamGoals = parseGoalLines(finished.commentaryLog.map { it.text }, isOpponent = false)
      val feedOppGoals = parseGoalLines(finished.commentaryLog.map { it.text }, isOpponent = true)
      assertEquals(finished.teamGoals, finished.teamScorers.size)
      assertEquals(finished.oppGoals, finished.oppScorers.size)
      assertEquals(finished.teamScorers, feedTeamGoals.map { it.first })
      assertEquals(finished.teamAssisters, feedTeamGoals.mapNotNull { it.second })
      assertEquals(finished.oppScorers, feedOppGoals.map { it.first })
      assertEquals(finished.oppAssisters, feedOppGoals.mapNotNull { it.second })

      val beforeById = season.allPlayers.associateBy { it.id }
      val userLine =
        MatchPlayerStatLine(
          playerId = LeagueAndRivalsEngine.USER_PLAYER_ID,
          playerName = player.name,
          teamId = homeClub.id,
          position = player.position,
          goals = finished.goalsScored,
          assists = finished.assists,
          tackles = finished.tacklesWon,
          saves = finished.savesMade,
          rating = finished.rating,
          started = finished.isStarterRole,
          isUser = true,
        )

      season =
        LeagueAndRivalsEngine.recordLeagueFixtureResult(
          season = season,
          matchId = fx.matchId,
          homeGoalsOverride = if (userIsHome) finished.teamGoals else finished.oppGoals,
          awayGoalsOverride = if (userIsHome) finished.oppGoals else finished.teamGoals,
          userStatLine = userLine,
          userIsHome = userIsHome,
          seed = finished.seed,
          knownHomeScorers = if (userIsHome) finished.teamScorers else finished.oppScorers,
          knownHomeAssisters = if (userIsHome) finished.teamAssisters else finished.oppAssisters,
          knownAwayScorers = if (userIsHome) finished.oppScorers else finished.teamScorers,
          knownAwayAssisters = if (userIsHome) finished.oppAssisters else finished.teamAssisters,
        )

      val savedFx = season.fixtures.first { it.matchId == fx.matchId }
      val savedHomeScorers = if (userIsHome) finished.teamScorers else finished.oppScorers
      val savedHomeAssisters = if (userIsHome) finished.teamAssisters else finished.oppAssisters
      val savedAwayScorers = if (userIsHome) finished.oppScorers else finished.teamScorers
      val savedAwayAssisters = if (userIsHome) finished.oppAssisters else finished.teamAssisters

      // Exact match between feed and saved fixture (no re-picking).
      assertEquals(savedHomeScorers, savedFx.homeScorers)
      assertEquals(savedHomeAssisters, savedFx.homeAssisters)
      assertEquals(savedAwayScorers, savedFx.awayScorers)
      assertEquals(savedAwayAssisters, savedFx.awayAssisters)

      // Exact match between feed and updated season.allPlayers stats tables (Top Scorers / Top Assisters).
      val expectedGoalDeltas = (savedHomeScorers + savedAwayScorers).groupingBy { it }.eachCount()
      val expectedAssistDeltas = (savedHomeAssisters + savedAwayAssisters).groupingBy { it }.eachCount()
      val actualGoalDeltas =
        season.allPlayers
          .mapNotNull { p ->
            val delta = p.goals - (beforeById[p.id]?.goals ?: 0)
            if (delta > 0) p.name to delta else null
          }.toMap()
      val actualAssistDeltas =
        season.allPlayers
          .mapNotNull { p ->
            val delta = p.assists - (beforeById[p.id]?.assists ?: 0)
            if (delta > 0) p.name to delta else null
          }.toMap()

      assertEquals(expectedGoalDeltas, actualGoalDeltas)
      assertEquals(expectedAssistDeltas, actualAssistDeltas)
    }
  }

  @Test
  fun simulatedMatchesExcludeUserAndKeepScoresAndStatsConsistent() {
    val player = makePlayer(position = Position.ST, statLevel = 12)
    val clubs = testClubs()
    val homeClub = clubs.first()

    var season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = makeSave(player),
        allClubs = clubs,
        playerClub = homeClub,
        startYear = 2027,
        seed = 777L,
      )

    // Simulate every fixture with userStatLine = null (unselected/AI matches).
    for (fx in season.fixtures) {
      season =
        LeagueAndRivalsEngine.recordLeagueFixtureResult(
          season = season,
          matchId = fx.matchId,
          userStatLine = null,
          seed = 888L + fx.roundIndex.toLong(),
        )
    }

    val userPlayer = season.allPlayers.first { it.isUser }
    assertEquals(0, userPlayer.appearances)
    assertEquals(0, userPlayer.goals)
    assertEquals(0, userPlayer.assists)

    var totalHomeGoals = 0
    var totalAwayGoals = 0
    for (fx in season.fixtures) {
      assertEquals(fx.homeGoals, fx.homeScorers.size)
      assertEquals(fx.awayGoals, fx.awayScorers.size)
      assertFalse(player.name in fx.homeScorers)
      assertFalse(player.name in fx.awayScorers)
      assertFalse(player.name in fx.homeAssisters)
      assertFalse(player.name in fx.awayAssisters)
      totalHomeGoals += fx.homeGoals
      totalAwayGoals += fx.awayGoals
    }

    val totalGoalsInTable = season.allPlayers.sumOf { it.goals }
    assertEquals(totalHomeGoals + totalAwayGoals, totalGoalsInTable)
    val totalAssistsInFixtures = season.fixtures.sumOf { it.homeAssisters.size + it.awayAssisters.size }
    assertEquals(totalAssistsInFixtures, season.allPlayers.sumOf { it.assists })
  }

  @Test
  fun oldActiveMatchStateJsonWithoutScorerFieldsDeserializesSafely() {
    val legacyJson =
      """
      {
        "matchId": "legacy_1",
        "context": "LEAGUE_MATCH",
        "title": "Legacy Match",
        "isFinal": false,
        "seed": 42,
        "positionGroup": "ATT",
        "teamStrength": 10,
        "opponentStrength": 10,
        "energyBandAtStart": "GREEN",
        "schedule": [],
        "currentIndex": 0,
        "teamGoals": 1,
        "oppGoals": 0,
        "halfTimeAnnounced": false,
        "bgGoalsForAtHalf": 1,
        "bgGoalsAgainstAtHalf": 0,
        "bgGoalsForAtFull": 0,
        "bgGoalsAgainstAtFull": 0,
        "rating": 6.5,
        "commentaryLog": [],
        "attributeGains": {},
        "scheduledBgGoals": [{"minute": 12, "isFor": true, "applied": true}]
      }
      """.trimIndent()
    val dto = moshi.adapter(ActiveMatchStateDto::class.java).fromJson(legacyJson)
    assertNotNull(dto)
    val domain = dto!!.toDomain()
    assertTrue(domain.teamScorers.isEmpty())
    assertTrue(domain.teamAssisters.isEmpty())
    assertTrue(domain.oppScorers.isEmpty())
    assertTrue(domain.oppAssisters.isEmpty())
    assertTrue(domain.squad.isEmpty())
    assertTrue(domain.opponentSquad.isEmpty())
    assertEquals(1, domain.scheduledBgGoals.size)
    assertEquals(null, domain.scheduledBgGoals.first().scorerName)
    assertEquals(null, domain.scheduledBgGoals.first().assisterName)
  }
}
