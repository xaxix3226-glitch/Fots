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
import com.example.domain.logic.LeagueAndRivalsEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AcademyWeeklyState
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.CoachTrainingIntensity
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JobDefinition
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
import com.example.domain.model.SaveGame
import com.example.domain.model.SlotActivityType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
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

class AcademyOverhaulTest {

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

  private fun v(value: Int, progress: Double = 0.0) = AttributeValue(value, progress)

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
    position: Position = Position.CM,
    age: Int = 15,
    gameDate: String = "2027-09-01",
    tier: AcademyTier = AcademyTier.MID,
    energy: Int = 80,
    attrVal: Int = 6,
    nationalityId: String = "south_africa",
  ): Player =
    Player(
      firstName = "Thabo",
      lastName = "Ndlovu",
      nationalityId = nationalityId,
      hometown = "Johannesburg",
      position = position,
      archetypeId = if (position.isGoalkeeper) "gk_shot_stopper" else "mid_box_to_box",
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          attacking = AttackingAttributes(v(attrVal), v(attrVal)),
          defending = DefendingAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          speed = SpeedAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          powerAndFitness = PowerAndFitnessAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          mentality = MentalityAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          goalkeeping = if (position.isGoalkeeper) GoalkeeperAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)) else null,
        ),
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = 70,
      school = 75,
      reputation = 30,
      hiddenScoutVisibility = 35,
      money = 1000L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = tier,
      injuries = emptyList(),
    )

  private fun runWeekToCompletion(
    save: SaveGame,
    coord: Stage6MonthCoordinator,
    engine: MatchEngine,
    seed: Long = 100L,
  ): SaveGame {
    var cur = coord.startOrResumeMonth(save, "2027-01-01T00:00:00Z", seed = seed)
    var guard = 0
    while (cur.activeAcademyWeekRun != null && guard++ < 10) {
      val run = cur.activeAcademyWeekRun!!
      cur =
        when {
          run.pendingMatch != null -> {
            val doneMatch = engine.simRest(cur.player, run.pendingMatch!!, cur.currentForm)
            coord.acknowledgePendingMatchAndContinue(
              cur.copy(activeAcademyWeekRun = run.copy(pendingMatch = doneMatch)),
              "2027-01-01T00:00:00Z",
            )
          }
          run.pendingChallenge != null ->
            coord.acknowledgePendingChallengeAndContinue(cur, "2027-01-01T00:00:00Z")
          else -> cur
        }
    }
    return cur
  }

  @Test
  fun `pickLeagueClubs picks 8 same-division clubs, excludes legacy, and pads small divisions`() {
    val engB1 = ClubDefinition("eng_b1_1", "North Town", "england", ClubTier.B, midGroup = 1)
    val engB1Legacy = ClubDefinition("eng_b1_old", "Old Town", "england", ClubTier.B, midGroup = 1, legacy = true)
    val engB2 = ClubDefinition("eng_b2_1", "South Town", "england", ClubTier.B, midGroup = 2)
    val engA = ClubDefinition("eng_a_1", "Top London", "england", ClubTier.A)
    val rsaC = ClubDefinition("rsa_c_1", "Cape Youth", "south_africa", ClubTier.C)
    val clubs = listOf(engB1, engB1Legacy, engB2, engA, rsaC)

    val picked = LeagueAndRivalsEngine.pickLeagueClubs(clubs, engB1, seed = 7L)
    assertEquals(8, picked.size)
    assertEquals("eng_b1_1", picked.first().id)
    assertTrue("No legacy clubs permitted", picked.none { it.legacy })
    assertTrue("All opponents must match nation, tier, and midGroup", picked.all { it.nationId == "england" && it.tier == ClubTier.B && it.midGroup == 1 })
    assertEquals(7, picked.count { it.id.startsWith("acad_gen_") })
  }

  @Test
  fun `january new career joins Aug-May season mid-way with 14 remaining games and Normal free week`() {
    val assets = loadAssets()
    val playerClub = assets.clubs.first { !it.legacy && it.tier == ClubTier.C }
    val janSave =
      SaveGame(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = "2027-01-01T00:00:00Z",
        player = makePlayer(gameDate = "2027-01-01", tier = AcademyTier.HOME_TEAM, nationalityId = playerClub.nationId),
        clubId = playerClub.id,
        academyWeeklyState = AcademyWeeklyState(currentWeek = 1, hasReachedFirstAugust = false),
      )

    val startYear = LeagueAndRivalsEngine.seasonStartYearForDate(2027, 1)
    assertEquals(2026, startYear)

    val season =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = janSave,
        allClubs = assets.clubs,
        playerClub = playerClub,
        startYear = startYear,
        isMidSeasonJanJoin = true,
        seed = 99L,
      )
    assertEquals("2026/27", season.seasonLabel)
    assertEquals(8, season.clubIds.size)
    assertEquals(112, season.fixtures.size)

    val preJanPlayed = season.fixtures.filter { it.monthNumber in 8..12 }
    val janMayRemaining = season.fixtures.filter { it.monthNumber in 1..5 }
    assertEquals(56, preJanPlayed.size) // 14 rounds * 4 fixtures
    assertEquals(56, janMayRemaining.size) // 14 rounds * 4 fixtures
    assertTrue("Aug-Dec rounds must already be simulated", preJanPlayed.all { it.played })
    assertTrue("Jan-May rounds must remain unplayed", janMayRemaining.none { it.played })
    assertEquals(14, janMayRemaining.count { it.homeClubId == playerClub.id || it.awayClubId == playerClub.id })
    assertEquals("No fabricated user appearances before Jan", 0, season.playerStats.appearances)

    // Intensity rules: Year 1 Jan W4 free week = Normal; post-August Sep W4 free week = Hard; Sep W3 = Light; May W3 = Normal
    assertEquals(
      CoachTrainingIntensity.NORMAL,
      AcademyWeeklyEngine.coachIntensityFor(janSave, monthNumber = 1, weekNumber = 4),
    )
    val postAugSave = janSave.copy(academyWeeklyState = AcademyWeeklyState(hasReachedFirstAugust = true))
    assertEquals(
      CoachTrainingIntensity.HARD,
      AcademyWeeklyEngine.coachIntensityFor(postAugSave, monthNumber = 9, weekNumber = 4),
    )
    assertEquals(
      CoachTrainingIntensity.LIGHT,
      AcademyWeeklyEngine.coachIntensityFor(postAugSave, monthNumber = 9, weekNumber = 3),
    )
    assertEquals(
      CoachTrainingIntensity.NORMAL,
      AcademyWeeklyEngine.coachIntensityFor(postAugSave, monthNumber = 5, weekNumber = 3),
    )
    assertEquals(0.002, CoachTrainingIntensity.HARD.baseInjuryChance, 1e-9)
    assertEquals(0.001, CoachTrainingIntensity.NORMAL.baseInjuryChance, 1e-9)
  }

  @Test
  fun `migration V17 to V18 drops unfinished league, keeps history and trophies, starts next August`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(dir)
    val v17Json =
      """
      {
        "schemaVersion": 17,
        "savedAtIso": "2027-03-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "clubWheelCompleted": true,
        "clubId": "rsa_coastal_stars",
        "totalTrophiesWon": 1,
        "trophies": [
          {"id":"tr_1","kind":"TROPHY","tournamentName":"Soweto Cup","monthYear":"Feb 2027","age":15,"team":"Coastal Stars"}
        ],
        "seasonHistory": [
          {"label":"2026","age":14,"team":"Coastal Stars","tally":{"appearances":10,"starts":9,"goals":6,"assists":3,"tackles":2,"saves":0,"ratingSum":74.0,"ratingCount":10},"awards":[]}
        ],
        "leagueSeason": {
          "seasonId": "2027_1",
          "seasonLabel": "2027 (Jan-May)",
          "startYear": 2027,
          "isFirstHalf": true,
          "clubIds": ["rsa_coastal_stars","c2","c3","c4","c5","c6"],
          "clubNames": {"rsa_coastal_stars":"Coastal Stars"},
          "clubTiers": {"rsa_coastal_stars":"B"},
          "fixtures": [],
          "table": [],
          "playerStats": {"id":"user_player","name":"Thabo Ndlovu","teamId":"rsa_coastal_stars","position":"CM","age":15,"strength":7,"isUser":true},
          "completed": false
        },
        "lastCompletedLeagueSeason": {
          "seasonId": "2026_2",
          "seasonLabel": "2026 (Jul-Nov)",
          "startYear": 2026,
          "isFirstHalf": false,
          "clubIds": ["rsa_coastal_stars","c2","c3","c4","c5","c6"],
          "clubNames": {"rsa_coastal_stars":"Coastal Stars"},
          "clubTiers": {"rsa_coastal_stars":"B"},
          "fixtures": [],
          "table": [],
          "playerStats": {"id":"user_player","name":"Thabo Ndlovu","teamId":"rsa_coastal_stars","position":"CM","age":15,"strength":7,"isUser":true},
          "completed": true
        },
        "player": {
          "firstName": "Thabo",
          "lastName": "Ndlovu",
          "nationalityId": "south_africa",
          "hometown": "Johannesburg",
          "position": "CM",
          "archetypeId": "mid_box_to_box",
          "specialSkills": [],
          "age": 15,
          "gameDate": "2027-03-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":6,"progress":0.0},"dribbling":{"value":6,"progress":0.0},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":6,"progress":0.0}},
            "passingAndSetPieces": {"passing":{"value":6,"progress":0.0},"vision":{"value":6,"progress":0.0},"crossing":{"value":6,"progress":0.0},"corners":{"value":6,"progress":0.0},"freeKicks":{"value":6,"progress":0.0},"penalties":{"value":6,"progress":0.0}},
            "attacking": {"shooting":{"value":6,"progress":0.0},"heading":{"value":6,"progress":0.0}},
            "defending": {"tackling":{"value":6,"progress":0.0},"marking":{"value":6,"progress":0.0},"positioning":{"value":6,"progress":0.0},"anticipation":{"value":6,"progress":0.0}},
            "speed": {"pace":{"value":6,"progress":0.0},"acceleration":{"value":6,"progress":0.0},"agility":{"value":6,"progress":0.0},"balance":{"value":6,"progress":0.0}},
            "powerAndFitness": {"strength":{"value":6,"progress":0.0},"stamina":{"value":6,"progress":0.0},"jumping":{"value":6,"progress":0.0},"naturalFitness":{"value":6,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.0},"concentration":{"value":6,"progress":0.0},"decisions":{"value":6,"progress":0.0},"aggression":{"value":6,"progress":0.0},"workRate":{"value":6,"progress":0.0},"teamwork":{"value":6,"progress":0.0},"determination":{"value":6,"progress":0.0},"leadership":{"value":6,"progress":0.0}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.0,
          "energy": 80,
          "happiness": 70,
          "school": 75,
          "reputation": 30,
          "hiddenScoutVisibility": 35,
          "money": 1000,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v17Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val migrated = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
    assertNull("Unfinished old league must be cleared", migrated.leagueSeason)
    assertNotNull("Completed league history must be preserved", migrated.lastCompletedLeagueSeason)
    assertEquals("2026 (Jul-Nov)", migrated.lastCompletedLeagueSeason!!.seasonLabel)
    assertEquals(1, migrated.trophies.size)
    assertEquals(1, migrated.seasonHistory.size)
    assertTrue(migrated.academyWeeklyState.awaitingNextAugustLeague)

    // In March while awaitingNextAugustLeague, playing a week must NOT start an unfinished season yet.
    val assets = loadAssets()
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val afterMarchW1 = runWeekToCompletion(migrated, coord, matchEngine, seed = 10L)
    assertNull(afterMarchW1.leagueSeason)
    assertTrue(afterMarchW1.academyWeeklyState.awaitingNextAugustLeague)

    // When July advances to August and August Week 1 starts, the new 8-team Aug-May season begins.
    val julyPreAugust =
      afterMarchW1.copy(
        player = afterMarchW1.player.copy(gameDate = "2027-07-01"),
        academyWeeklyState = afterMarchW1.academyWeeklyState.copy(currentWeek = 1),
      )
    var inAugust = coord.startOrResumeMonth(julyPreAugust, "2027-07-01T00:00:00Z", seed = 11L)
    var guard = 0
    while (inAugust.activeMonthRun != null && guard++ < 10) {
      val mRun = inAugust.activeMonthRun!!
      inAugust =
        when {
          mRun.pendingMatch != null -> {
            val doneMatch = matchEngine.simRest(inAugust.player, mRun.pendingMatch!!, inAugust.currentForm)
            coord.acknowledgePendingMatchAndContinue(
              inAugust.copy(activeMonthRun = mRun.copy(pendingMatch = doneMatch)),
              "2027-07-01T00:00:00Z",
            )
          }
          mRun.pendingChallenge != null ->
            coord.acknowledgePendingChallengeAndContinue(inAugust, "2027-07-01T00:00:00Z")
          else -> inAugust
        }
    }
    inAugust = inAugust.copy(showingMonthReport = false)
    assertEquals("2027-08-01", inAugust.player.gameDate)
    val afterAugW1 = runWeekToCompletion(inAugust, coord, matchEngine, seed = 12L)
    assertFalse(afterAugW1.academyWeeklyState.awaitingNextAugustLeague)
    assertNotNull(afterAugW1.leagueSeason)
    assertEquals("2027/28", afterAugW1.leagueSeason!!.seasonLabel)
    assertEquals(8, afterAugW1.leagueSeason!!.clubIds.size)
    assertEquals(112, afterAugW1.leagueSeason!!.fixtures.size)
  }

  @Test
  fun `focus rotation by position and sit-out below 30 energy behave accurately`() {
    assertEquals(
      listOf(AttributeGroup.GOALKEEPING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.MENTALITY),
      AcademyWeeklyEngine.teamFocusGroupsFor(Position.GK),
    )
    assertEquals(
      listOf(AttributeGroup.DEFENDING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.SPEED),
      AcademyWeeklyEngine.teamFocusGroupsFor(Position.CB),
    )
    assertEquals(
      listOf(AttributeGroup.PASSING_AND_SET_PIECES, AttributeGroup.BALL_CONTROL, AttributeGroup.MENTALITY),
      AcademyWeeklyEngine.teamFocusGroupsFor(Position.CM),
    )
    assertEquals(
      listOf(AttributeGroup.SPEED, AttributeGroup.BALL_CONTROL, AttributeGroup.PASSING_AND_SET_PIECES),
      AcademyWeeklyEngine.teamFocusGroupsFor(Position.LW),
    )
    assertEquals(
      listOf(AttributeGroup.ATTACKING, AttributeGroup.BALL_CONTROL, AttributeGroup.SPEED),
      AcademyWeeklyEngine.teamFocusGroupsFor(Position.ST),
    )

    // Week 1 vs Week 2 Thursday swap for ST
    assertEquals(AttributeGroup.ATTACKING, AcademyWeeklyEngine.teamTrainingFocusForDay(Position.ST, weekNumber = 1, dayIndex = 1))
    assertEquals(AttributeGroup.BALL_CONTROL, AcademyWeeklyEngine.teamTrainingFocusForDay(Position.ST, weekNumber = 1, dayIndex = 3))
    assertEquals(AttributeGroup.ATTACKING, AcademyWeeklyEngine.teamTrainingFocusForDay(Position.ST, weekNumber = 2, dayIndex = 1))
    assertEquals(AttributeGroup.SPEED, AcademyWeeklyEngine.teamTrainingFocusForDay(Position.ST, weekNumber = 2, dayIndex = 3))

    val assets = loadAssets()
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val club = assets.clubs.first { !it.legacy && it.nationId == "south_africa" && it.tier == ClubTier.B }

    // Energy below 30 with sitOutTeamTraining = true -> 0 gains, trust -2, Fri rest +15, NO +50 top-up.
    val lowEnergySave =
      SaveGame(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = "2027-09-01T00:00:00Z",
        player = makePlayer(position = Position.ST, gameDate = "2027-09-01", tier = AcademyTier.MID, energy = 25),
        clubId = club.id,
        coachTrust = 50,
        academyWeeklyState = AcademyWeeklyState(currentWeek = 4, sitOutTeamTraining = true, hasReachedFirstAugust = true),
      )
    val afterSitOut = runWeekToCompletion(lowEnergySave, coord, matchEngine, seed = 21L)
    assertEquals(48, afterSitOut.coachTrust)
    assertEquals("No attacking progress from sit-out week", 0.0, afterSitOut.player.attributes.attacking.shooting.progress, 1e-9)
    // Start of week 4 has 25 energy + 4 rest points (+60) + Fri (+20) -> 100 energy (no +50 top-up)
    assertEquals(100, afterSitOut.player.energy)

    // Injured player misses training & match cleanly and heals across week days.
    val injuredSave =
      SaveGame(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = "2027-09-01T00:00:00Z",
        player =
          makePlayer(position = Position.ST, gameDate = "2027-09-01", tier = AcademyTier.MID, energy = 80)
            .copy(injuries = listOf(Injury("hamstring", "Hamstring strain", InjurySeverity.MINOR, daysRemaining = 14, recurrenceCount = 0))),
        clubId = club.id,
        coachTrust = 50,
        academyWeeklyState = AcademyWeeklyState(currentWeek = 1, hasReachedFirstAugust = true),
      )
    val afterInjuredWeek = runWeekToCompletion(injuredSave, coord, matchEngine, seed = 22L)
    assertEquals("Injured player must not gain or lose training trust", 50, afterInjuredWeek.coachTrust)
    assertTrue("Injury must heal over 7 days", afterInjuredWeek.player.injuries.first().daysRemaining < 14)
    assertEquals(2, afterInjuredWeek.academyWeeklyState.currentWeek)
  }

  @Test
  fun `own day choices persist, family stays separate from friends, job locks Wednesday, Week 4 runs monthly events once`() {
    val assets = loadAssets()
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val club = assets.clubs.first { !it.legacy && it.nationId == "south_africa" && it.tier == ClubTier.C }
    val job: JobDefinition = assets.jobs.first()

    val base =
      RelationshipsEngine.ensureRelationships(
        SaveGame(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = "2027-09-01T00:00:00Z",
          player = makePlayer(position = Position.CM, age = 16, gameDate = "2027-09-01", tier = AcademyTier.HOME_TEAM, energy = 90),
          clubId = club.id,
          activeJobId = job.id,
          coachTrust = 50,
          trainingPlan = MonthlyPlan(jobPoints = 3, friendsAndFamilyPoints = 4, restPoints = 8),
          academyWeeklyState =
            AcademyWeeklyState(
              currentWeek = 1,
              mondaySlot = PlanSlot(SlotActivityType.STUDY),
              wednesdaySlot = PlanSlot(SlotActivityType.FRIENDS), // overridden by activeJobId
              hasReachedFirstAugust = true,
            ),
        ),
      )
    val familyPerson = base.relationships.familyMembers.first()
    val withFamilySun =
      base.copy(
        academyWeeklyState =
          base.academyWeeklyState.copy(
            sundaySlot = PlanSlot(SlotActivityType.SPEND_TIME, targetPersonId = familyPerson.id, targetPersonName = familyPerson.name),
          ),
      )

    // Play 4 weeks of September
    var cur = withFamilySun
    var reportCount = 0
    for (w in 1..4) {
      val prevTrust = cur.coachTrust
      cur = runWeekToCompletion(cur, coord, matchEngine, seed = 50L + w)
      if (w < 4) {
        assertFalse("Monthly report must not appear before Week 4", cur.showingMonthReport)
        assertEquals(w + 1, cur.academyWeeklyState.currentWeek)
        assertEquals("Own-day choice must carry forward", SlotActivityType.STUDY, cur.academyWeeklyState.mondaySlot.type)
      } else {
        assertTrue("Week 4 must finalize MonthReport", cur.showingMonthReport)
        assertNotNull(cur.lastMonthReport)
        assertEquals("2027-10-01", cur.player.gameDate)
        assertEquals(1, cur.academyWeeklyState.currentWeek)
        assertEquals(job.monthlyPay, cur.lastMonthReport!!.jobPayEarned)
        reportCount++
      }
      assertTrue(cur.coachTrust >= prevTrust)
    }
    assertEquals(1, reportCount)
    val updatedFam = cur.relationships.people.first { it.id == familyPerson.id }
    assertTrue("Family bond should gain from Sunday Family time", updatedFam.bond > familyPerson.bond)

    // Verify June, NONE (clubless), and Pro remain untouched
    val juneSave = cur.copy(player = cur.player.copy(gameDate = "2027-06-01"))
    assertFalse(AcademyWeeklyEngine.isAcademyWeeklyMode(juneSave, s7))
    val noneSave = cur.copy(clubId = null, player = cur.player.copy(gameDate = "2027-09-01", academyTier = AcademyTier.NONE))
    assertFalse(AcademyWeeklyEngine.isAcademyWeeklyMode(noneSave, s7))
    val proSave = cur.copy(proCareer = ProCareerState(activeClubId = club.id, monthlyWage = 1000L, contractEndYear = 2029, role = ProRole.ROTATION))
    assertFalse(AcademyWeeklyEngine.isAcademyWeeklyMode(proSave, s7))
  }
}
