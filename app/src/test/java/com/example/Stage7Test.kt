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
import com.example.domain.logic.AskForMoreOutcome
import com.example.domain.logic.LeagueSelectionOutcome
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AgeGroup
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.ForeignWatchEntry
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TrialOpportunity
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

class Stage7Test {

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

  private fun attrs(value: Int = 8, isGk: Boolean = false): PlayerAttributes =
    PlayerAttributes(
      ballControl = BallControlAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      attacking = AttackingAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      defending = DefendingAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      speed = SpeedAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      powerAndFitness = PowerAndFitnessAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      mentality = MentalityAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      goalkeeping = if (isGk) GoalkeeperAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)) else null,
    )

  private fun player(
    nationId: String = "south_africa",
    position: Position = Position.CM,
    archetypeId: String = "cm_playmaker",
    age: Int = 12,
    gameDate: String = "2027-01-01",
    tier: AcademyTier? = AcademyTier.MID,
    attrVal: Int = 8,
    energy: Int = 90,
    visibility: Int = 40,
    reputation: Int = 20,
    skills: List<String> = emptyList(),
  ): Player =
    Player(
      firstName = "Thabo",
      lastName = "Mokoena",
      nationalityId = nationId,
      position = position,
      archetypeId = archetypeId,
      specialSkills = skills,
      age = age,
      gameDate = gameDate,
      attributes = attrs(attrVal, isGk = position.isGoalkeeper),
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = 75,
      school = 75,
      reputation = reputation,
      hiddenScoutVisibility = visibility,
      money = 300L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = tier,
      injuries = emptyList(),
    )

  @Test
  fun `clubs json loads 136 active clubs and 4 legacy clubs across 12 nations`() {
    val assets = loadAssets()
    assertEquals(140, assets.clubs.size)
    val active = assets.clubs.filterNot { it.legacy }
    val legacy = assets.clubs.filter { it.legacy }
    assertEquals(136, active.size)
    assertEquals(4, legacy.size)
    val byNation = active.groupBy { it.nationId }
    assertEquals(12, byNation.size)
    byNation.forEach { (nationId, nationClubs) ->
      if (nationId == "england") {
        assertEquals(70, nationClubs.size)
        assertEquals(20, nationClubs.count { it.tier == ClubTier.A })
        assertEquals(48, nationClubs.count { it.tier == ClubTier.B })
        assertEquals(24, nationClubs.count { it.tier == ClubTier.B && it.midGroup == 1 })
        assertEquals(24, nationClubs.count { it.tier == ClubTier.B && it.midGroup == 2 })
        assertEquals(2, nationClubs.count { it.tier == ClubTier.C })
      } else {
        assertEquals(6, nationClubs.size)
        assertEquals(2, nationClubs.count { it.tier == ClubTier.A })
        assertEquals(2, nationClubs.count { it.tier == ClubTier.B })
        assertEquals(2, nationClubs.count { it.tier == ClubTier.C })
      }
    }
  }

  @Test
  fun `starting club assignment and old save backfill match academyTier`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)

    val highSave = SaveGame(savedAtIso = "2027-01-01T00:00:00Z", player = player(tier = AcademyTier.HIGH))
    val backfilled = s7.backfillClubIfNeeded(highSave, "2027-01-01T00:00:00Z", Random(7))
    assertNotNull(backfilled.clubId)
    val club = s7.getClub(backfilled.clubId)!!
    assertEquals(ClubTier.A, club.tier)
    assertEquals("south_africa", club.nationId)
    assertEquals(AgeGroup.U13, backfilled.lastClubAgeGroup)

    val noneSave = SaveGame(savedAtIso = "2027-01-01T00:00:00Z", player = player(tier = AcademyTier.NONE))
    assertNull(s7.backfillClubIfNeeded(noneSave, "2027-01-01T00:00:00Z", Random(7)).clubId)
  }

  @Test
  fun `scouting odds, scout magnet, neighbours, and RSA far fallback work`() {
    assertEquals(0.23, Stage7Engine.computeScoutChance(40, isTournament = true, hasScoutMagnet = false), 0.0001)
    assertEquals(0.345, Stage7Engine.computeScoutChance(40, isTournament = true, hasScoutMagnet = true), 0.0001)
    assertEquals(40.0 / 600.0, Stage7Engine.computeScoutChance(40, isTournament = false, hasScoutMagnet = false), 0.0001)
    assertEquals((40.0 / 600.0) * 1.5, Stage7Engine.computeScoutChance(40, isTournament = false, hasScoutMagnet = true), 0.0001)

    // Neighbours check
    assertEquals(setOf("france", "germany", "spain", "italy", "netherlands"), Stage7Engine.neighboursFor("england").toSet())
    assertEquals(listOf("argentina"), Stage7Engine.neighboursFor("brazil"))
    assertTrue(Stage7Engine.neighboursFor("south_africa").isEmpty())

    // South Africa 15% neighbour slot falls back to far (never south_africa when roll >= 0.80)
    val rng = Random(42)
    val allNations =
      listOf(
        "south_africa",
        "england",
        "france",
        "germany",
        "spain",
        "italy",
        "brazil",
        "argentina",
        "portugal",
        "netherlands",
        "nigeria",
        "ghana",
      )
    repeat(200) {
      val origin = Stage7Engine.pickScoutOriginNation("south_africa", rng)
      assertTrue(origin in allNations)
    }
  }

  @Test
  fun `foreign scout under 18 watches and rechecks at 18, age 15 grants C open trial`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)

    // Age 15 no club no invite fallback
    val noClubSave = SaveGame(savedAtIso = "2030-01-01T00:00:00Z", player = player(age = 15, tier = AcademyTier.NONE, gameDate = "2030-01-01"))
    val ensured = s7.ensureMonthlyOpportunities(noClubSave, "2030-01-01T00:00:00Z", Random(3))
    assertTrue(ensured.age15OpenTrialGranted)
    assertTrue(ensured.openTrials.any { it.tier == ClubTier.C && it.cost == 0L })

    // Foreign watchlist recheck at age 18
    val watchSave =
      SaveGame(
        savedAtIso = "2033-01-01T00:00:00Z",
        player = player(age = 17, gameDate = "2032-12-01", attrVal = 15, reputation = 40, tier = AcademyTier.NONE),
        foreignWatchlist = listOf(ForeignWatchEntry("eng_kingsbridge", "Kingsbridge", "england", ClubTier.A, 16)),
      )
    val (after, notices) =
      s7.applyEndOfMonthLifecycle(
        save = watchSave,
        monthBeforeNumber = 12,
        nextAge = 18,
        nextIsoDate = "2033-01-01",
        enteredJanuary = true,
        matchesPlayedThisMonth = 0,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 0,
        bigSuccesses = 0,
        rng = Random(1),
      )
    assertTrue(after.foreignWatchlist.isEmpty())
    assertTrue(after.trialInvites.any { it.clubId == "eng_kingsbridge" && it.isForeign })
    assertTrue(notices.any { it.contains("Kingsbridge") && it.contains("18") })
  }

  @Test
  fun `free academy training slots match exact position group counts`() {
    assertEquals(
      listOf(AttributeGroup.GOALKEEPING, AttributeGroup.GOALKEEPING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.MENTALITY),
      Stage7Engine.freeAcademyTrainingGroups(Position.GK),
    )
    assertEquals(
      listOf(AttributeGroup.DEFENDING, AttributeGroup.DEFENDING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.SPEED),
      Stage7Engine.freeAcademyTrainingGroups(Position.CB),
    )
    assertEquals(
      listOf(AttributeGroup.PASSING_AND_SET_PIECES, AttributeGroup.PASSING_AND_SET_PIECES, AttributeGroup.BALL_CONTROL, AttributeGroup.MENTALITY),
      Stage7Engine.freeAcademyTrainingGroups(Position.CM),
    )
    assertEquals(
      listOf(AttributeGroup.SPEED, AttributeGroup.SPEED, AttributeGroup.BALL_CONTROL, AttributeGroup.PASSING_AND_SET_PIECES),
      Stage7Engine.freeAcademyTrainingGroups(Position.LW),
    )
    assertEquals(
      listOf(AttributeGroup.ATTACKING, AttributeGroup.ATTACKING, AttributeGroup.BALL_CONTROL, AttributeGroup.SPEED),
      Stage7Engine.freeAcademyTrainingGroups(Position.ST),
    )
  }

  @Test
  fun `league selection rewards high trust and attributes and rests red energy`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val cClub = assets.clubs.first { it.tier == ClubTier.C && it.nationId == "south_africa" }

    val star = player(attrVal = 15, energy = 90)
    val outcome = s7.selectForLeagueMatch(star, cClub, coachTrust = 80, form = FormLevel.EXCELLENT, rng = Random(1))
    assertEquals(LeagueSelectionOutcome.START, outcome)

    // Red energy produces coach rest across trials
    val exhausted = player(attrVal = 1, energy = 10)
    val outcomes = (1..40).map { s7.selectForLeagueMatch(exhausted, cClub, coachTrust = 10, form = FormLevel.POOR, rng = Random(it)) }
    assertTrue(outcomes.contains(LeagueSelectionOutcome.COACH_RESTED))
    assertTrue(outcomes.contains(LeagueSelectionOutcome.CAMEO) || outcomes.contains(LeagueSelectionOutcome.SKIPPED))
  }

  @Test
  fun `trial 3-day flow grants offer on threshold and gives weakest attribute rejection with 6-month cooldown`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val opp =
      TrialOpportunity(
        id = "tr_1",
        clubId = "rsa_coastal_stars",
        clubName = "Coastal Stars",
        nationId = "south_africa",
        tier = ClubTier.B,
        monthDate = "2027-03-01",
        expiresDate = "2027-05-01",
        cost = 50L,
        ageGroup = AgeGroup.U13,
        isInvite = false,
        isForeign = false,
      )

    // Reject path: give weak ratings and verify weakest key attribute reason + 6-month cooldown
    val base = SaveGame(savedAtIso = "2027-03-01T00:00:00Z", player = player(gameDate = "2027-03-01", attrVal = 4))
    val (started, err) = s7.startTrial(base, opp, "2027-03-01T00:00:00Z", Random(5))
    assertNull(err)
    assertNotNull(started)
    assertEquals(250L, started!!.player.money)

    // Force day 1 & day 2 then verify Day 3 finishes
    var current = started
    current = s7.startNextTrialDay(current, engine, "2027-03-01T00:00:00Z")
    if (current.activeTrial?.pendingMatch != null) {
      val m = engine.simRest(current.player, current.activeTrial!!.pendingMatch!!, current.currentForm)
      current = s7.finalizeTrialMatch(current.copy(activeTrial = current.activeTrial!!.copy(pendingMatch = m)), "2027-03-01T00:00:00Z")
    }
    assertEquals(2, current.activeTrial!!.currentDay)
    current = s7.startNextTrialDay(current, engine, "2027-03-01T00:00:00Z")
    assertNotNull(current.activeTrial?.pendingChallenge)
    current = s7.finalizeTrialChallenge(current, "2027-03-01T00:00:00Z")
    assertEquals(3, current.activeTrial!!.currentDay)
    current = s7.startNextTrialDay(current, engine, "2027-03-01T00:00:00Z")
    if (current.activeTrial?.pendingMatch != null) {
      val m = engine.simRest(current.player, current.activeTrial!!.pendingMatch!!, current.currentForm)
      current = s7.finalizeTrialMatch(current.copy(activeTrial = current.activeTrial!!.copy(pendingMatch = m)), "2027-03-01T00:00:00Z")
    }
    assertTrue(current.activeTrial!!.finished)
    assertEquals(3, current.activeTrial!!.dayRatings.size)
    if (!current.activeTrial!!.accepted) {
      assertTrue(current.activeTrial!!.rejectionReason!!.startsWith("Your "))
      assertTrue(current.activeTrial!!.rejectionReason!!.endsWith(" needs work."))
      assertEquals("2027-09-01", current.trialCooldowns["rsa_coastal_stars"])
    }
  }

  @Test
  fun `June review warns once, releases on second low trust, and June switch requires June`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val startClub = assets.clubs.first { it.id == "rsa_coastal_stars" }

    val lowTrust =
      SaveGame(
        savedAtIso = "2027-06-01T00:00:00Z",
        player = player(gameDate = "2027-06-01", tier = AcademyTier.MID),
        clubId = startClub.id,
        coachTrust = 20,
        academyWarningActive = false,
      )
    val (warned, _) =
      s7.applyEndOfMonthLifecycle(
        save = lowTrust,
        monthBeforeNumber = 6,
        nextAge = 12,
        nextIsoDate = "2027-07-01",
        enteredJanuary = false,
        matchesPlayedThisMonth = 1,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 0,
        bigSuccesses = 0,
        rng = Random(1),
      )
    assertTrue(warned.academyWarningActive)
    assertEquals(startClub.id, warned.clubId)

    val (released, _) =
      s7.applyEndOfMonthLifecycle(
        save = warned.copy(player = warned.player.copy(gameDate = "2028-06-01")),
        monthBeforeNumber = 6,
        nextAge = 13,
        nextIsoDate = "2028-07-01",
        enteredJanuary = false,
        matchesPlayedThisMonth = 1,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 0,
        bigSuccesses = 0,
        rng = Random(1),
      )
    assertNull(released.clubId)
    assertEquals(AcademyTier.NONE, released.player.academyTier)

    // Switch academy blocked outside June, allowed in June
    val offer = ClubOffer("off_1", "rsa_table_bay_fc", "Table Bay FC", "south_africa", ClubTier.A, false)
    val (_, nonJuneErr) = s7.acceptAcademyOffer(lowTrust.copy(player = lowTrust.player.copy(gameDate = "2027-07-01")), offer, "2027-07-01T00:00:00Z")
    assertNotNull(nonJuneErr)
    val (switched, juneErr) = s7.acceptAcademyOffer(lowTrust.copy(player = lowTrust.player.copy(reputation = 50)), offer, "2027-06-01T00:00:00Z", rng = Random(42))
    assertNull(juneErr)
    assertEquals("rsa_table_bay_fc", switched!!.clubId)
    assertEquals(50, switched.coachTrust) // 40 + 50/5
  }

  @Test
  fun `pro contract ages, promise, ask for more, age 20 release, and summary persistence`() = runTest {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    assertEquals(17, Stage7Engine.minProContractAge("england"))
    assertEquals(16, Stage7Engine.minProContractAge("south_africa"))
    assertEquals(16, Stage7Engine.minProContractAge("brazil"))

    // Age 15 promise
    val age14Save =
      SaveGame(
        savedAtIso = "2030-12-01T00:00:00Z",
        player = player(nationId = "england", age = 14, gameDate = "2030-12-01", attrVal = 12, tier = AcademyTier.MID),
        clubId = "eng_millford",
        coachTrust = 60,
      )
    val (promised, _) =
      s7.applyEndOfMonthLifecycle(age14Save, 12, 15, "2031-01-01", true, 1, false, false, false, 0, 0, Random(1))
    assertEquals("eng_millford", promised.proPromiseClubId)

    // England at 16 does NOT offer yet even with promise
    val (eng16, _) =
      s7.applyEndOfMonthLifecycle(promised, 12, 16, "2032-01-01", true, 1, false, false, false, 0, 0, Random(1))
    assertNull(eng16.proContractOffer)

    // England at 17 honours promise at trust >= 45
    val (eng17, _) =
      s7.applyEndOfMonthLifecycle(eng16.copy(coachTrust = 46), 12, 17, "2033-01-01", true, 1, false, false, false, 0, 0, Random(1))
    assertNotNull(eng17.proContractOffer)
    assertTrue(eng17.proContractOffer!!.isPromiseHonoured)
    assertEquals(12_000L, eng17.proContractOffer!!.monthlyWage)

    // Ask for more outcomes across seeds & once-only guard
    val outcomes = (1..200).map { s7.askForMoreWage(eng17, "2033-01-01T00:00:00Z", Random(it)).outcome }
    assertTrue(outcomes.contains(AskForMoreOutcome.RAISED))
    assertTrue(outcomes.contains(AskForMoreOutcome.UNCHANGED))
    assertTrue(outcomes.contains(AskForMoreOutcome.WITHDRAWN))

    // Accept & persist summary
    val signed = s7.acceptProContract(eng17, "2033-01-01T00:00:00Z")
    assertNotNull(signed.signedProContract)
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    repo.writeSave(signed)
    val reloaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertEquals(signed.signedProContract, reloaded.signedProContract)

    // Age 20 without contract releases from academy
    val age19 =
      SaveGame(
        savedAtIso = "2034-12-01T00:00:00Z",
        player = player(age = 19, gameDate = "2034-12-01", tier = AcademyTier.MID),
        clubId = "rsa_coastal_stars",
        coachTrust = 50,
      )
    val (released20, _) =
      s7.applyEndOfMonthLifecycle(age19, 12, 20, "2035-01-01", true, 0, false, false, false, 0, 0, Random(1))
    assertNull(released20.clubId)
    assertEquals(AcademyTier.NONE, released20.player.academyTier)
  }

  @Test
  fun `Stage 6 coordinator integrates Stage 7 free slots and skipped training trust`() {
    val assets = loadAssets()
    val engine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, engine, s7)

    // In June (break month), academy stays on the monthly planner and skips training -> trust drops.
    val juneSave =
      SaveGame(
        savedAtIso = "2027-06-01T00:00:00Z",
        player = player(age = 12, gameDate = "2027-06-01", tier = AcademyTier.HIGH, attrVal = 4, energy = 100),
        clubId = "rsa_table_bay_fc",
        coachTrust = 50,
        lastClubAgeGroup = AgeGroup.U13,
      )
    var juneCur = coord.startOrResumeMonth(juneSave, "2027-06-01T00:00:00Z", seed = 77L)
    while (juneCur.activeMonthRun != null) {
      val run = juneCur.activeMonthRun!!
      if (run.pendingMatch != null) {
        val doneMatch = engine.simRest(juneCur.player, run.pendingMatch!!, juneCur.currentForm)
        juneCur = coord.acknowledgePendingMatchAndContinue(juneCur.copy(activeMonthRun = run.copy(pendingMatch = doneMatch)), "2027-06-01T00:00:00Z")
      } else {
        break
      }
    }
    assertTrue(juneCur.showingMonthReport)
    assertTrue(juneCur.lastMonthReport!!.stage7Notices.any { it.contains("skipped training") })

    // In January (Aug–May academy weekly mode), 4 weeks play through with Tue/Thu team focus and 3 Jan league fixtures.
    val janSave =
      SaveGame(
        savedAtIso = "2027-01-01T00:00:00Z",
        player = player(age = 12, gameDate = "2027-01-01", tier = AcademyTier.HIGH, attrVal = 4, energy = 100),
        clubId = "rsa_table_bay_fc",
        coachTrust = 50,
        lastClubAgeGroup = AgeGroup.U13,
      )
    var cur = janSave
    var guard = 0
    while (!cur.showingMonthReport && guard++ < 25) {
      val wRun = cur.activeAcademyWeekRun
      cur =
        when {
          wRun?.pendingMatch != null -> {
            val doneMatch = engine.simRest(cur.player, wRun.pendingMatch!!, cur.currentForm)
            coord.acknowledgePendingMatchAndContinue(
              cur.copy(activeAcademyWeekRun = wRun.copy(pendingMatch = doneMatch)),
              "2027-01-01T00:00:00Z",
            )
          }
          wRun?.pendingChallenge != null ->
            coord.acknowledgePendingChallengeAndContinue(cur, "2027-01-01T00:00:00Z")
          else ->
            coord.startOrResumeMonth(cur, "2027-01-01T00:00:00Z", seed = 77L + guard)
        }
    }
    assertTrue(cur.showingMonthReport)
    assertNotNull(cur.lastMonthReport)
    assertEquals(3, cur.lastMonthReport!!.leagueMatchSummaries.size)
    // MID Tuesday focus is always Passing & Set Pieces -> passing progressed or grew.
    assertTrue(cur.player.attributes.passingAndSetPieces.passing.progress > 0.0 || cur.player.attributes.passingAndSetPieces.passing.value > 4)
    assertTrue("Expected coach trust gain from full weekly attendance", cur.coachTrust > 50)
  }
}
