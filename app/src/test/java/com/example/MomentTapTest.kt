package com.example

import org.robolectric.annotation.Config
import com.example.domain.logic.LeagueSelectionOutcome
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import com.example.domain.logic.MomentGenerator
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
import com.example.ui.screens.MatchScreen
import com.example.ui.theme.RoadToProTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Choices must always move a match on, both in the engine and when tapped on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h960dp")
class MomentTapTest {
  @get:Rule val compose = createComposeRule()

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
    return MatchEngine(moments, tournaments.commentary, skills, injuries, randomMoments = true)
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

  private fun match(engine: MatchEngine, position: Position, seed: Long, energy: Int = 85) =
    engine.startMatch(
      matchId = "m_$seed",
      player = samplePlayer(position = position, energy = energy),
      form = FormLevel.AVERAGE,
      context = MatchContextType.LEAGUE_MATCH,
      title = "League",
      isFinal = false,
      dayMode = null,
      seed = seed,
    )

  @Test
  fun `every choice in many matches moves the match forward`() {
    val engine = createMatchEngine()
    val rng = Random(3)
    listOf(Position.ST, Position.LW, Position.CM, Position.CB, Position.GK).forEach { position ->
      val player = samplePlayer(position = position)
      repeat(200) { n ->
        var state = engine.kickOff(match(engine, position, n.toLong()))
        var guard = 0
        while (!state.finished && guard++ < 500) {
          if (state.phase == MatchPhase.HALF_TIME) {
            state = engine.applyHalfTimeChoice(player, state, HalfTimeChoice.entries.random(rng))
          }
          val moment = engine.activeMomentAtCurrentMinute(state)
          val next =
            if (moment != null) {
              engine.resolveCurrentMoment(player, state, rng.nextInt(moment.choices.size), FormLevel.AVERAGE)
            } else {
              engine.tickLiveMinute(player, state)
            }
          assertTrue("stuck at ${state.displayMinute} on ${moment?.id}", next != state)
          state = next
        }
        assertTrue(state.finished)
      }
    }
  }

  @Test
  fun `tapping a corner choice on screen resolves it`() {
    val engine = createMatchEngine()
    val player = samplePlayer()
    val rng = Random(5)
    var id = ""
    while (MomentGenerator.sceneOf(id) != "corner") id = MomentGenerator.opening(MomentGroup.ATT, true, rng)
    val start =
      match(engine, Position.ST, 9L).copy(
        phase = MatchPhase.LIVE,
        displayMinute = 61,
        halfTimeAnnounced = true,
        schedule = listOf(ScheduledMatchMoment(id, 61, true)),
      )
    var state by mutableStateOf(start)

    compose.setContent {
      RoadToProTheme {
        val moment = engine.activeMomentAtCurrentMinute(state)
        MatchScreen(
          match = state,
          currentMoment = moment,
          contextLine = null,
          choicePercents = moment?.choices?.map { 50 } ?: emptyList(),
          choiceStats = moment?.choices?.map { 8 } ?: emptyList(),
          feedSpeed = 1,
          timerEnabled = false,
          isBusy = false,
          onKickOff = {},
          onLiveTick = {},
          onHalfTimeChoiceSelected = {},
          onChoiceSelected = { state = engine.resolveCurrentMoment(player, state, it, FormLevel.AVERAGE) },
          onToggleSpeed = {},
          onSimRest = {},
          onTimerToggled = {},
          onTimerExpired = {},
          onContinueAfterMatch = {},
          onBack = {},
        )
      }
    }
    compose.onNodeWithTag("match_choice_0").performClick()
    compose.waitForIdle()
    assertEquals(1, state.currentIndex)
  }

  @Test
  fun `exhausted players are rested and tired ones never start`() {
    val engine = createMatchEngine()
    val tired = match(engine, Position.ST, 1L, energy = 0)
    assertTrue(tired.schedule.size < 30)
    val s7Outcomes = mutableSetOf<LeagueSelectionOutcome>()
    val clubs =
      moshi.adapter<List<ClubDefinitionDto>>(
        Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
      ).fromJson(readAsset("clubs.json"))!!.map { it.toDomain() }
    val s7 = Stage7Engine(clubs, emptyList(), emptyList())
    repeat(100) {
      assertEquals(
        LeagueSelectionOutcome.COACH_RESTED,
        s7.selectForLeagueMatch(samplePlayer(energy = 0), clubs.first(), 100, FormLevel.EXCELLENT, Random(it)),
      )
      s7Outcomes += s7.selectForLeagueMatch(samplePlayer(energy = 20), clubs.first(), 100, FormLevel.EXCELLENT, Random(it))
    }
    assertTrue(LeagueSelectionOutcome.START !in s7Outcomes)
  }
}
