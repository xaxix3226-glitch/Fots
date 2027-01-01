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
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.ActiveTrialState
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.HalfTimeChoice
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchLogEntry
import com.example.domain.model.MatchMoment
import com.example.domain.model.MatchPhase
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentChoice
import com.example.domain.model.MomentGroup
import com.example.domain.model.OpponentStrengthLabel
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.ScheduledMatchMoment
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentDayMode
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.math.roundToInt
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
class Prompt12Test {

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun createMatchEngine(): MatchEngine {
    val moments =
      moshi.adapter<List<MatchMomentDto>>(
        Types.newParameterizedType(List::class.java, MatchMomentDto::class.java)
      ).fromJson(readAsset("moments.json"))!!.map { it.toDomain() }
    val tournaments =
      moshi.adapter(TournamentCatalogDto::class.java)
        .fromJson(readAsset("tournaments.json"))!!.toDomain()
    val skills =
      moshi.adapter<List<SpecialSkillDto>>(
        Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
      ).fromJson(readAsset("special_skills.json"))!!.map { it.toDomain() }
    val injuries =
      moshi.adapter<List<InjuryDefinitionDto>>(
        Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java)
      ).fromJson(readAsset("injuries.json"))!!.map { it.toDomain() }
    return MatchEngine(moments, tournaments.commentary, skills, injuries)
  }

  private fun createCoordinator(engine: MatchEngine): Stage6MonthCoordinator {
    val clubs =
      moshi.adapter<List<ClubDefinitionDto>>(
        Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
      ).fromJson(readAsset("clubs.json"))!!.map { it.toDomain() }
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
    val jobs =
      moshi.adapter<List<JobDefinitionDto>>(
        Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java)
      ).fromJson(readAsset("jobs.json"))!!.map { it.toDomain() }
    val tournaments =
      moshi.adapter(TournamentCatalogDto::class.java)
        .fromJson(readAsset("tournaments.json"))!!.toDomain()
    val s7 = Stage7Engine(clubs, archetypes, skills)
    return Stage6MonthCoordinator(
      specialSkills = skills,
      injuryDefinitions = injuries,
      commentTemplates = comments,
      jobs = jobs,
      tournamentCatalog = tournaments,
      matchEngine = engine,
      stage7Engine = s7,
    )
  }

  private fun samplePlayer(
    position: Position = Position.ST,
    attrLevel: Int = 10,
    energy: Int = 85,
  ): Player {
    val v = AttributeValue(attrLevel, 0.0)
    val gk =
      if (position == Position.GK) GoalkeeperAttributes(v, v, v, v) else null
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
      firstName = "Lebo",
      lastName = "Mokoena",
      nationalityId = "south_africa",
      hometown = "Soweto",
      position = position,
      archetypeId = if (position == Position.GK) "gk_shot_stopper" else "st_complete_forward",
      specialSkills = emptyList(),
      attributes = attrs,
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = 75,
      school = 80,
      reputation = 20,
      hiddenScoutVisibility = 20,
      money = 500,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
    )
  }

  @Test
  fun `pre-match populates team names role form energy and opponent strength label`() {
    val engine = createMatchEngine()
    val player = samplePlayer(position = Position.ST, energy = 78)

    val street =
      engine.startMatch(
        matchId = "m_street",
        player = player,
        form = FormLevel.GOOD,
        context = MatchContextType.STREET_MATCH,
        title = "Street match",
        isFinal = false,
        dayMode = null,
        seed = 42L,
      )
    assertEquals(MatchPhase.PRE_MATCH, street.phase)
    assertEquals(0, street.displayMinute)
    assertEquals("Soweto Street XI", street.teamName)
    assertTrue(street.opponentName in MatchEngine.REGIONAL_OPPONENTS)
    assertEquals("Street match", street.competitionName)
    assertTrue(street.isStarterRole)
    assertEquals(FormLevel.GOOD, street.formAtStart)
    assertEquals(78, street.energyAtStart)

    val cameo =
      engine.startMatch(
        matchId = "m_league",
        player = player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "Academy League",
        isFinal = false,
        dayMode = null,
        seed = 99L,
        isStarter = false,
        teamName = "Kaizer Chiefs Youth",
        opponentName = "Orlando Pirates Youth",
      )
    assertFalse(cameo.isStarterRole)
    assertEquals("Kaizer Chiefs Youth", cameo.teamName)
    assertEquals("Orlando Pirates Youth", cameo.opponentName)

    assertEquals(OpponentStrengthLabel.EVEN, MatchEngine.opponentStrengthLabel(8, 8))
    assertEquals(OpponentStrengthLabel.EVEN, MatchEngine.opponentStrengthLabel(8, 9))
    assertEquals(OpponentStrengthLabel.EVEN, MatchEngine.opponentStrengthLabel(9, 8))
    assertEquals(OpponentStrengthLabel.STRONGER, MatchEngine.opponentStrengthLabel(8, 10))
    assertEquals(OpponentStrengthLabel.WEAKER, MatchEngine.opponentStrengthLabel(10, 8))
  }

  @Test
  fun `live feed ticks 6 to 10 min intervals with no repeats and pauses at half time`() {
    val engine = createMatchEngine()
    val player = samplePlayer(position = Position.CM, attrLevel = 10)
    var match =
      engine.startMatch(
        matchId = "m_live",
        player = player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.STREET_MATCH,
        title = "Street match",
        isFinal = false,
        dayMode = null,
        seed = 777L,
      )
    match = engine.kickOff(match)
    assertEquals(MatchPhase.LIVE, match.phase)
    assertEquals(1, match.displayMinute)

    val allFeedPool =
      (MatchEngine.FEED_EVEN + MatchEngine.FEED_TEAM_ON_TOP + MatchEngine.FEED_UNDER_PRESSURE).toSet()

    var guard = 0
    while (match.phase == MatchPhase.LIVE && guard < 120) {
      guard++
      val activeMoment = engine.activeMomentAtCurrentMinute(match)
      if (activeMoment != null) {
        match = engine.resolveCurrentMoment(player, match, 0, FormLevel.AVERAGE)
      } else {
        match = engine.tickLiveMinute(player, match)
      }
    }
    assertEquals(MatchPhase.HALF_TIME, match.phase)
    assertEquals(45, match.displayMinute)
    assertTrue(match.halfTimeAnnounced)

    match = engine.applyHalfTimeChoice(player, match, HalfTimeChoice.PLAY_SAFE)
    assertEquals(MatchPhase.LIVE, match.phase)
    assertEquals(46, match.displayMinute)

    while (!match.finished && guard < 300) {
      guard++
      val activeMoment = engine.activeMomentAtCurrentMinute(match)
      if (activeMoment != null) {
        match = engine.resolveCurrentMoment(player, match, 0, FormLevel.AVERAGE)
      } else {
        match = engine.tickLiveMinute(player, match)
      }
    }
    assertTrue(match.finished)
    assertEquals(MatchPhase.FINISHED, match.phase)
    assertEquals(90, match.displayMinute)

    // Zero repeated live feed lines in a match, and every used feed line comes from exact Prompt 12 pools.
    assertEquals(match.usedFeedLines.size, match.usedFeedLines.distinct().size)
    assertTrue(match.usedFeedLines.all { it in allFeedPool })
    assertTrue(match.usedFeedLines.isNotEmpty())
  }

  @Test
  fun `context line priority respects minute 75 and final order`() {
    val engine = createMatchEngine()
    val player = samplePlayer()
    val base =
      engine.startMatch(
        matchId = "m_ctx",
        player = player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.TOURNAMENT_MATCH,
        title = "Cup",
        isFinal = false,
        dayMode = TournamentDayMode.PLAY_FULLY,
        seed = 10L,
      )

    // Before 75 in non-final -> null even when losing/level/1 ahead
    assertNull(MatchEngine.contextLineFor(base.copy(teamGoals = 0, oppGoals = 2), 74))
    assertNull(MatchEngine.contextLineFor(base.copy(teamGoals = 1, oppGoals = 1), 74))
    assertNull(MatchEngine.contextLineFor(base.copy(teamGoals = 2, oppGoals = 1), 74))

    // Minute 75+ priority checks
    assertEquals(
      "Your side needs you.",
      MatchEngine.contextLineFor(base.copy(teamGoals = 1, oppGoals = 2), 75),
    )
    assertEquals(
      "All level, time running out.",
      MatchEngine.contextLineFor(base.copy(teamGoals = 1, oppGoals = 1), 75),
    )
    assertEquals(
      "Hold your nerve.",
      MatchEngine.contextLineFor(base.copy(teamGoals = 2, oppGoals = 1), 75),
    )
    assertNull(MatchEngine.contextLineFor(base.copy(teamGoals = 3, oppGoals = 1), 85))

    // Final overrides everything regardless of minute or score
    val finalMatch = base.copy(isFinal = true, teamGoals = 0, oppGoals = 2)
    assertEquals("A final. Everyone is watching.", MatchEngine.contextLineFor(finalMatch, 88))
    assertEquals("A final. Everyone is watching.", MatchEngine.contextLineFor(finalMatch, 20))
  }

  @Test
  fun `moment chains trigger around 30pct for small attacking success and small defensive fail only`() {
    val engine = createMatchEngine()
    val smallAttMoment = engine.getMomentById("att_s_1")!!
    val smallDefMoment = engine.getMomentById("def_s_1")!!

    // High attribute -> guarantees success on small ATT moment
    val strongAtt = samplePlayer(position = Position.ST, attrLevel = 25)
    var attChainHits = 0
    val trials = 600
    for (s in 1L..trials) {
      val st =
        ActiveMatchState(
          matchId = "c_att_$s",
          context = MatchContextType.STREET_MATCH,
          title = "Street match",
          isFinal = false,
          dayMode = null,
          seed = s * 31L,
          positionGroup = MomentGroup.ATT,
          teamStrength = 10,
          opponentStrength = 1,
          energyBandAtStart = EnergyBand.GREEN,
          schedule = listOf(ScheduledMatchMoment(smallAttMoment.id, minute = 20, isBig = false)),
          currentIndex = 0,
          teamGoals = 0,
          oppGoals = 0,
          halfTimeAnnounced = false,
          bgGoalsForAtHalf = 0,
          bgGoalsAgainstAtHalf = 0,
          bgGoalsForAtFull = 0,
          bgGoalsAgainstAtFull = 0,
          rating = 6.0,
          commentaryLog = emptyList(),
          attributeGains = emptyMap(),
          phase = MatchPhase.LIVE,
          displayMinute = 20,
        )
      val after = engine.resolveCurrentMoment(strongAtt, st, 0, FormLevel.EXCELLENT)
      if (after.momentRatingDeltas.first().succeeded && after.schedule.size == 2) {
        attChainHits++
        val chained = after.schedule[1]
        assertTrue(chained.isBig)
        assertTrue(chained.isChained)
        assertEquals(20, chained.minute)
        val chainedDef = engine.getMomentById(chained.momentId)!!
        assertEquals(MomentGroup.ATT, chainedDef.group)
        assertTrue(chained.momentId != smallAttMoment.id)
      }
    }
    val attRate = attChainHits.toDouble() / trials
    assertTrue("Expected ~0.30 ATT chain rate on success, got $attRate", abs(attRate - 0.30) < 0.08)

    // Weak DEF -> fails small DEF moment -> ~30% chain
    val weakDef = samplePlayer(position = Position.CB, attrLevel = 1)
    var defFailTotal = 0
    var defFailChains = 0
    for (s in 1L..trials) {
      val st =
        ActiveMatchState(
          matchId = "c_def_$s",
          context = MatchContextType.STREET_MATCH,
          title = "Street match",
          isFinal = false,
          dayMode = null,
          seed = s * 97L,
          positionGroup = MomentGroup.DEF,
          teamStrength = 5,
          opponentStrength = 25,
          energyBandAtStart = EnergyBand.GREEN,
          schedule = listOf(ScheduledMatchMoment(smallDefMoment.id, minute = 25, isBig = false)),
          currentIndex = 0,
          teamGoals = 0,
          oppGoals = 0,
          halfTimeAnnounced = false,
          bgGoalsForAtHalf = 0,
          bgGoalsAgainstAtHalf = 0,
          bgGoalsForAtFull = 0,
          bgGoalsAgainstAtFull = 0,
          rating = 6.0,
          commentaryLog = emptyList(),
          attributeGains = emptyMap(),
          phase = MatchPhase.LIVE,
          displayMinute = 25,
        )
      val after = engine.resolveCurrentMoment(weakDef, st, 0, FormLevel.POOR)
      if (!after.momentRatingDeltas.first().succeeded) {
        defFailTotal++
        if (after.schedule.size == 2) {
          defFailChains++
          assertTrue(after.schedule[1].isBig)
          assertTrue(after.schedule[1].isChained)
        }
      } else {
        assertEquals(1, after.schedule.size) // DEF success never chains
      }
    }
    val defRate = defFailChains.toDouble() / defFailTotal
    assertTrue("Expected ~0.30 DEF fail chain rate, got $defRate", abs(defRate - 0.30) < 0.08)
  }

  @Test
  fun `half time choices modify second half odds add moments and subtract extra energy on finish`() = runTest {
    val engine = createMatchEngine()
    val coordinator = createCoordinator(engine)
    val clubs =
      moshi.adapter<List<ClubDefinitionDto>>(
        Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
      ).fromJson(readAsset("clubs.json"))!!.map { it.toDomain() }
    val archetypes =
      moshi.adapter<List<ArchetypeDto>>(
        Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
      ).fromJson(readAsset("archetypes.json"))!!.map { it.toDomain() }
    val skills =
      moshi.adapter<List<SpecialSkillDto>>(
        Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
      ).fromJson(readAsset("special_skills.json"))!!.map { it.toDomain() }
    val s7 = Stage7Engine(clubs, archetypes, skills)

    val player = samplePlayer(position = Position.ST, attrLevel = 10, energy = 90)
    val highChoice = MomentChoice("High", AttributeKey.SHOOTING, ChoiceRisk.H)
    val lowChoice = MomentChoice("Low", AttributeKey.SHOOTING, ChoiceRisk.L)

    val firstHalfState =
      engine.startMatch(
        matchId = "m_ht",
        player = player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.STREET_MATCH,
        title = "Street match",
        isFinal = false,
        dayMode = null,
        seed = 55L,
      ).copy(
        opponentStrength = 10,
        halfTimeAnnounced = true,
        phase = MatchPhase.HALF_TIME,
        displayMinute = 45,
      )

    val riskState = engine.applyHalfTimeChoice(player, firstHalfState, HalfTimeChoice.TAKE_RISKS)
    val safeState = engine.applyHalfTimeChoice(player, firstHalfState, HalfTimeChoice.PLAY_SAFE)

    val baseH = engine.computeSuccessPercent(player, firstHalfState, highChoice, FormLevel.AVERAGE)
    val baseL = engine.computeSuccessPercent(player, firstHalfState, lowChoice, FormLevel.AVERAGE)

    assertEquals(baseH + 5, engine.computeSuccessPercent(player, riskState, highChoice, FormLevel.AVERAGE))
    assertEquals(baseL - 5, engine.computeSuccessPercent(player, riskState, lowChoice, FormLevel.AVERAGE))

    assertEquals(baseL + 5, engine.computeSuccessPercent(player, safeState, lowChoice, FormLevel.AVERAGE))
    assertEquals(baseH - 5, engine.computeSuccessPercent(player, safeState, highChoice, FormLevel.AVERAGE))

    // Work harder adds ~20% extra unused 2nd-half moments and sets extraEnergyCost = 5
    var baseTotal = 0
    var addedTotal = 0
    repeat(200) { idx ->
      val m =
        engine.startMatch(
          matchId = "wh_$idx",
          player = player,
          form = FormLevel.AVERAGE,
          context = MatchContextType.STREET_MATCH,
          title = "Street match",
          isFinal = false,
          dayMode = null,
          seed = idx + 1000L,
        ).copy(phase = MatchPhase.HALF_TIME, halfTimeAnnounced = true, displayMinute = 45)
      baseTotal += m.schedule.size
      val after = engine.applyHalfTimeChoice(player, m, HalfTimeChoice.WORK_HARDER)
      assertEquals(5, after.extraEnergyCost)
      addedTotal += (after.schedule.size - m.schedule.size)
      assertEquals(after.schedule.size, after.schedule.map { it.momentId }.distinct().size)
    }
    assertTrue("Expected Work harder to add second-half moments", addedTotal > 0)
    val avgRatio = addedTotal.toDouble() / baseTotal
    assertTrue("Expected ~20% extra moments ratio, got $avgRatio", avgRatio in 0.10..0.35)

    // Verify Trial match finalization deducts the minutes-scaled extra energy from Work harder (on top of startTrialDay's 10)
    val workMatch =
      engine.applyHalfTimeChoice(player, firstHalfState, HalfTimeChoice.WORK_HARDER)
        .let { engine.simRest(player, it, FormLevel.AVERAGE) }
    val expectedScaledExtra = ((5 * workMatch.minutesPlayed) / 90.0).roundToInt().coerceAtLeast(0)
    assertTrue("Expected Work harder extra energy to be positive", workMatch.extraEnergyCost > 0)
    assertEquals(expectedScaledExtra, workMatch.extraEnergyCost)
    val saveWithTrial =
      SaveGame(
        savedAtIso = "2027-03-01T00:00:00Z",
        player = player.copy(energy = 80), // energy after startTrialDay deducted 10
        activeTrial =
          ActiveTrialState(
            clubId = "rsa_a_1",
            clubName = "Mamelodi Sundowns",
            nationId = "south_africa",
            tier = ClubTier.A,
            ageGroup = AgeGroup.U15,
            currentDay = 1,
            dayRatings = emptyList(),
            seed = 1L,
            pendingMatch = workMatch,
          ),
      )
    val afterTrial = s7.finalizeTrialMatch(saveWithTrial, "2027-03-01T00:00:00Z")
    assertEquals(80 - workMatch.extraEnergyCost, afterTrial.player.energy)

    // Verify Coordinator tournament match finalization also deducts the minutes-scaled extra energy
    val saveWithTournament =
      SaveGame(
        savedAtIso = "2027-03-01T00:00:00Z",
        player = player,
        activeTournament =
          ActiveTournamentState(
            id = "cup_1",
            name = "Local Cup",
            totalDays = 2,
            currentDay = 1,
            entryFee = 100L,
            paidByCoach = true,
            seed = 2L,
          ),
        activeTournamentMatch = workMatch.copy(context = MatchContextType.TOURNAMENT_MATCH),
      )
    val afterTournament = coordinator.finalizeTournamentMatch(saveWithTournament, "2027-03-01T00:00:00Z")
    assertEquals(90 - workMatch.extraEnergyCost, afterTournament.player.energy)
  }

  @Test
  fun `full time stats distinguish assists from goals count tackles saves and record moment rating deltas`() {
    val engine = createMatchEngine()
    val strongMid = samplePlayer(position = Position.CM, attrLevel = 25)

    // Build deterministic MID match with:
    // 1. big moment with "Square it" (mid_b_3) -> assist
    // 2. big moment without assist label (mid_b_1) -> goal
    // 3. small defending/tackling moment "mid_s_3" -> tackle won
    val squareBig = engine.getMomentById("mid_b_3")!!
    val goalBig = engine.getMomentById("mid_b_1")!!
    val tackleSmall = engine.getMomentById("mid_s_3")!!
    val squareIdx = squareBig.choices.indexOfFirst { it.label == "Square it" }
    assertTrue(squareIdx >= 0)
    val nonAssistIdx = goalBig.choices.indexOfFirst { it.label !in MatchEngine.ASSIST_BIG_CHOICE_LABELS }
    assertTrue(nonAssistIdx >= 0)

    var state =
      ActiveMatchState(
        matchId = "m_stats",
        context = MatchContextType.STREET_MATCH,
        title = "Street match",
        isFinal = false,
        dayMode = null,
        seed = 1234L,
        positionGroup = MomentGroup.MID,
        teamStrength = 15,
        opponentStrength = 1,
        energyBandAtStart = EnergyBand.GREEN,
        schedule =
          listOf(
            ScheduledMatchMoment(squareBig.id, 18, isBig = true),
            ScheduledMatchMoment(goalBig.id, 40, isBig = true),
            ScheduledMatchMoment(tackleSmall.id, 65, isBig = false),
          ),
        currentIndex = 0,
        teamGoals = 0,
        oppGoals = 0,
        halfTimeAnnounced = false,
        bgGoalsForAtHalf = 0,
        bgGoalsAgainstAtHalf = 0,
        bgGoalsForAtFull = 0,
        bgGoalsAgainstAtFull = 0,
        rating = 6.0,
        commentaryLog = listOf(MatchLogEntry(1, "Kick-off!")),
        attributeGains = emptyMap(),
        phase = MatchPhase.LIVE,
        displayMinute = 18,
      )

    state = engine.resolveCurrentMoment(strongMid, state, squareIdx, FormLevel.EXCELLENT)
    state = engine.resolveCurrentMoment(strongMid, state, nonAssistIdx, FormLevel.EXCELLENT)
    state = engine.resolveCurrentMoment(strongMid, state, 0, FormLevel.EXCELLENT)
    state = engine.simRest(strongMid, state, FormLevel.EXCELLENT)

    assertTrue(state.finished)
    assertEquals(1, state.assists)
    assertEquals(1, state.goalsScored)
    assertEquals(2, state.teamGoals)
    assertEquals(1, state.tacklesWon)
    assertEquals(0, state.savesMade)
    // These are near-certain chances, so they lift the rating without farming a top score.
    assertTrue(state.rating > 7.0)
    assertEquals(3, state.momentRatingDeltas.size)

    // GK saves count check
    val strongGk = samplePlayer(position = Position.GK, attrLevel = 25)
    val gkSaveMoment = engine.getMomentById("gk_b_1")!!
    var gkState =
      state.copy(
        matchId = "m_gk_stats",
        positionGroup = MomentGroup.GK,
        schedule = listOf(ScheduledMatchMoment(gkSaveMoment.id, 30, isBig = true)),
        currentIndex = 0,
        teamGoals = 0,
        oppGoals = 0,
        rating = 6.0,
        finished = false,
        phase = MatchPhase.LIVE,
        displayMinute = 30,
        goalsScored = 0,
        assists = 0,
        tacklesWon = 0,
        savesMade = 0,
        momentRatingDeltas = emptyList(),
        scheduledBgGoals = emptyList(),
      )
    gkState = engine.resolveCurrentMoment(strongGk, gkState, 0, FormLevel.EXCELLENT)
    assertEquals(1, gkState.savesMade)
    assertEquals(0, gkState.tacklesWon)
  }

  @Test
  fun `mid match save and reload preserves displayMinute halfTimeChoice and final outcome without reroll`() = runTest {
    val dir = Files.createTempDirectory("p12_resume").toFile()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val engine = createMatchEngine()
    val player = samplePlayer(position = Position.ST, attrLevel = 12)

    val match =
      engine.startMatch(
        matchId = "m_resume",
        player = player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.TOURNAMENT_MATCH,
        title = "City Cup",
        isFinal = true,
        dayMode = TournamentDayMode.PLAY_FULLY,
        seed = 8080L,
      ).let { engine.kickOff(it) }
        .let { m ->
          var cur = m
          repeat(15) {
            cur =
              if (engine.activeMomentAtCurrentMinute(cur) != null) {
                engine.resolveCurrentMoment(player, cur, 0, FormLevel.AVERAGE)
              } else {
                engine.tickLiveMinute(player, cur)
              }
          }
          cur
        }

    val save =
      SaveGame(
        savedAtIso = "2027-04-01T12:00:00Z",
        player = player,
        activeTournamentMatch = match,
        matchFeedSpeed = 2,
      )
    assertTrue(repo.writeSave(save) is SaveWriteResult.Success)
    val loaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertEquals(2, loaded.matchFeedSpeed)
    assertEquals(match, loaded.activeTournamentMatch)

    val simUninterrupted = engine.simRest(player, match, FormLevel.AVERAGE)
    val simAfterReload = engine.simRest(loaded.player, loaded.activeTournamentMatch!!, FormLevel.AVERAGE)
    assertEquals(simUninterrupted, simAfterReload)
  }

  @Test
  fun `v10 save with active v10 match migrates cleanly to v11`() = runTest {
    val dir = Files.createTempDirectory("p12_mig").toFile()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v10Json =
      """
      {
        "schemaVersion": 10,
        "savedAtIso": "2027-05-01T09:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "clubWheelCompleted": true,
        "player": {
          "firstName": "Bongani",
          "lastName": "Zungu",
          "nationalityId": "south_africa",
          "hometown": "Johannesburg",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": [],
          "age": 14,
          "gameDate": "2027-05-01",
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
          "happiness": 70,
          "school": 75,
          "reputation": 10,
          "hiddenScoutVisibility": 10,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        },
        "activeTournamentMatch": {
          "matchId": "legacy_m_1",
          "context": "TOURNAMENT_MATCH",
          "title": "Township Cup",
          "isFinal": false,
          "dayMode": "PLAY_FULLY",
          "seed": 12345,
          "positionGroup": "MID",
          "teamStrength": 8,
          "opponentStrength": 8,
          "energyBandAtStart": "GREEN",
          "schedule": [
            {"momentId": "mid_s_1", "minute": 33, "isBig": false}
          ],
          "currentIndex": 0,
          "teamGoals": 1,
          "oppGoals": 0,
          "halfTimeAnnounced": false,
          "bgGoalsForAtHalf": 1,
          "bgGoalsAgainstAtHalf": 0,
          "bgGoalsForAtFull": 0,
          "bgGoalsAgainstAtFull": 1,
          "rating": 6.3,
          "commentaryLog": [{"minute": 1, "text": "Kick-off!"}],
          "attributeGains": {},
          "finished": false,
          "bigMomentSuccesses": 0,
          "scenarioSuccessModifier": 0
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v10Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid v11 save, got $loaded", loaded is SaveLoadResult.Valid)
    val save = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(1, save.matchFeedSpeed)
    val migratedMatch = save.activeTournamentMatch
    assertNotNull(migratedMatch)
    assertEquals(MatchPhase.LIVE, migratedMatch!!.phase)
    assertEquals(1, migratedMatch.displayMinute)
    assertEquals("Township Cup", migratedMatch.competitionName)
    assertEquals(1, migratedMatch.teamGoals)
  }
}
