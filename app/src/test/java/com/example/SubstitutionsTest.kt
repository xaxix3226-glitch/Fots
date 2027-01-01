package com.example

import com.example.data.json.ActiveMatchStateDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.MatchEngine
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.LEAGUE_MATCH_ENERGY_COST
import com.example.domain.model.MatchContextType
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SubEvent
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubstitutionsTest {

  private val moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun createEngine(randomMoments: Boolean = true): MatchEngine {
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

  private fun attrs(value: Int = 9): PlayerAttributes =
    PlayerAttributes(
      ballControl = BallControlAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      attacking = AttackingAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      defending = DefendingAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      speed = SpeedAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      powerAndFitness = PowerAndFitnessAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      mentality = MentalityAttributes(AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0), AttributeValue(value, 0.0)),
      goalkeeping = null,
    )

  private fun makePlayer(age: Int = 18, energy: Int = 90, attrVal: Int = 9): Player =
    Player(
      firstName = "Sipho",
      lastName = "Dlamini",
      nationalityId = "south_africa",
      position = Position.ST,
      archetypeId = "st_finisher",
      specialSkills = emptyList(),
      age = age,
      gameDate = "2028-10-01",
      attributes = attrs(attrVal),
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = 75,
      school = 75,
      reputation = 30,
      hiddenScoutVisibility = 45,
      money = 200L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = com.example.domain.model.AcademyTier.MID,
      injuries = emptyList(),
    )

  private fun onPitchIntervals(isStarter: Boolean, events: List<SubEvent>): List<IntRange> {
    val intervals = mutableListOf<IntRange>()
    var onField = isStarter
    var start = if (isStarter) 0 else -1
    for (ev in events.sortedBy { it.minute }) {
      if (ev.cameOn && !onField) {
        onField = true
        start = ev.minute
      } else if (!ev.cameOn && onField) {
        if (start >= 0) intervals.add(start..ev.minute)
        onField = false
        start = -1
      }
    }
    if (onField && start >= 0) intervals.add(start..90)
    return intervals
  }

  @Test
  fun ageGroupControlsRollingSubsAndSeniorMaxFiveSubs() {
    val engine = createEngine()
    val u15 =
      engine.startMatch(
        matchId = "u15_m",
        player = makePlayer(age = 14),
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "U15 League",
        isFinal = false,
        dayMode = null,
        seed = 10L,
        isStarter = true,
        ageGroup = AgeGroup.U15,
      )
    assertTrue(u15.rollingSubsAllowed)

    val u19 =
      engine.startMatch(
        matchId = "u19_m",
        player = makePlayer(age = 17),
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "U19 League",
        isFinal = false,
        dayMode = null,
        seed = 10L,
        isStarter = true,
        ageGroup = AgeGroup.U19,
      )
    assertFalse(u19.rollingSubsAllowed)
    assertEquals(5, u19.maxTeamSubs)

    // Simulate 150 U19+ matches: once off, player must never come back on.
    var u19SubbedOffCount = 0
    for (seed in 1L..150L) {
      val started =
        engine.startMatch(
          matchId = "u19_$seed",
          player = makePlayer(age = 17, energy = 32),
          form = FormLevel.POOR,
          context = MatchContextType.LEAGUE_MATCH,
          title = "U19",
          isFinal = false,
          dayMode = null,
          seed = seed,
          isStarter = true,
          ageGroup = AgeGroup.U19,
          coachTrust = 35,
          bigMatchNext = true,
          baseEnergyCost = LEAGUE_MATCH_ENERGY_COST,
        )
      val done = engine.simRest(makePlayer(age = 17, energy = 32), started, FormLevel.POOR)
      if (done.subEvents.isNotEmpty()) {
        u19SubbedOffCount++
        assertEquals("U19+ starter must stay off once subbed off", 1, done.subEvents.size)
        assertFalse(done.subEvents.first().cameOn)
        assertTrue(done.commentaryLog.any { it.text.contains("Subbed off") && it.minute == done.subEvents.first().minute })
      }
    }
    assertTrue("Expected many sub-offs in low-energy poor-form U19 matches (got $u19SubbedOffCount)", u19SubbedOffCount > 30)

    // Simulate 250 U13-U16 matches: rolling subs allow returning to the pitch after going off.
    var returnedCount = 0
    for (seed in 1L..250L) {
      val started =
        engine.startMatch(
          matchId = "u15_$seed",
          player = makePlayer(age = 14, energy = 35),
          form = FormLevel.POOR,
          context = MatchContextType.LEAGUE_MATCH,
          title = "U15",
          isFinal = false,
          dayMode = null,
          seed = seed,
          isStarter = true,
          ageGroup = AgeGroup.U15,
          coachTrust = 35,
          bigMatchNext = true,
        )
      val done = engine.simRest(makePlayer(age = 14, energy = 35), started, FormLevel.POOR)
      if (done.subEvents.size >= 2 && !done.subEvents[0].cameOn && done.subEvents[1].cameOn) {
        returnedCount++
        assertTrue(done.subEvents[1].minute - done.subEvents[0].minute >= 10)
      }
    }
    assertTrue("Expected at least one rolling sub return in U15 (got $returnedCount)", returnedCount > 0)
  }

  @Test
  fun highTrustReducesSubOffLikelihood() {
    val engine = createEngine()
    val lowEnergyPlayer = makePlayer(age = 18, energy = 32, attrVal = 9)
    var lowTrustSubs = 0
    var highTrustSubs = 0
    for (seed in 1L..200L) {
      val sLow =
        engine.startMatch(
          matchId = "lt_$seed",
          player = lowEnergyPlayer,
          form = FormLevel.AVERAGE,
          context = MatchContextType.LEAGUE_MATCH,
          title = "Test",
          isFinal = false,
          dayMode = null,
          seed = seed,
          isStarter = true,
          ageGroup = AgeGroup.U19,
          coachTrust = 40,
        )
      val sHigh =
        engine.startMatch(
          matchId = "ht_$seed",
          player = lowEnergyPlayer,
          form = FormLevel.AVERAGE,
          context = MatchContextType.LEAGUE_MATCH,
          title = "Test",
          isFinal = false,
          dayMode = null,
          seed = seed,
          isStarter = true,
          ageGroup = AgeGroup.U19,
          coachTrust = 92,
        )
      if (engine.simRest(lowEnergyPlayer, sLow, FormLevel.AVERAGE).hasBeenSubbedOff) lowTrustSubs++
      if (engine.simRest(lowEnergyPlayer, sHigh, FormLevel.AVERAGE).hasBeenSubbedOff) highTrustSubs++
    }
    assertTrue("High trust ($highTrustSubs) should be subbed off less than low trust ($lowTrustSubs)", highTrustSubs < lowTrustSubs)
  }

  @Test
  fun cameoHasNoFixedOneTwoCapAndOnlyGetsMomentsWhileOnPitchAndScalesEnergy() {
    val engine = createEngine(randomMoments = true)
    val player = makePlayer(age = 18, energy = 90, attrVal = 11)
    var gotZero = false
    var gotThreeOrMore = false
    var gotPartialEnergyRefund = false

    for (seed in 1L..250L) {
      val cameo =
        engine.startMatch(
          matchId = "cam_$seed",
          player = player,
          form = FormLevel.GOOD,
          context = MatchContextType.LEAGUE_MATCH,
          title = "League (Sub)",
          isFinal = false,
          dayMode = null,
          seed = seed,
          isStarter = false,
          ageGroup = AgeGroup.U19,
          baseEnergyCost = LEAGUE_MATCH_ENERGY_COST,
        )
      assertFalse(cameo.isStarterRole)
      assertFalse(cameo.onPitch)
      val done = engine.simRest(player, cameo, FormLevel.GOOD)

      // Exact minutes played match interval sum.
      val intervals = onPitchIntervals(isStarter = false, events = done.subEvents)
      assertEquals(MatchEngine.computeMinutesPlayed(false, done.subEvents), done.minutesPlayed)

      // Every resolved moment happened strictly while on the pitch (Rule 6).
      for (entry in done.momentRatingDeltas) {
        assertTrue(
          "Moment at ${entry.minute}' occurred outside on-pitch intervals $intervals",
          intervals.any { entry.minute in it },
        )
      }

      if (done.subEvents.isNotEmpty()) {
        assertTrue(done.commentaryLog.any { it.text.contains("Subbed on") })
      }
      if (done.minutesPlayed == 0) {
        assertEquals(0, done.momentRatingDeltas.size)
        assertEquals(6.0, done.rating, 0.001)
        assertEquals(LEAGUE_MATCH_ENERGY_COST, done.energyRefund)
      } else if (done.minutesPlayed < 90) {
        assertTrue("Expected positive refund for ${done.minutesPlayed}' cameo", done.energyRefund > 0)
        gotPartialEnergyRefund = true
      }

      if (done.momentRatingDeltas.isEmpty()) gotZero = true
      if (done.momentRatingDeltas.size >= 3) gotThreeOrMore = true
    }

    assertTrue("Expected at least one cameo with 0 moments", gotZero)
    assertTrue("Expected at least one cameo with 3+ moments (no fixed 1-2 cap!)", gotThreeOrMore)
    assertTrue("Expected energy refunds proportional to minutes played", gotPartialEnergyRefund)
  }

  @Test
  fun oldActiveMatchStateJsonWithoutSubFieldsDeserializesSafely() {
    val engine = createEngine()
    val state =
      engine.startMatch(
        matchId = "old_m",
        player = makePlayer(age = 17),
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "Old Match",
        isFinal = false,
        dayMode = null,
        seed = 77L,
      )
    val adapter = moshi.adapter(ActiveMatchStateDto::class.java)
    val json = adapter.toJson(ActiveMatchStateDto.fromDomain(state))
    val stripped =
      json
        .replace(Regex(""""ageGroupAtStart":[^,}]+,?"""), "")
        .replace(Regex(""""rollingSubsAllowed":[^,}]+,?"""), "")
        .replace(Regex(""""maxTeamSubs":[0-9]+,?"""), "")
        .replace(Regex(""""teamSubsUsed":[0-9]+,?"""), "")
        .replace(Regex(""""coachTrustAtStart":[0-9]+,?"""), "")
        .replace(Regex(""""bigMatchNext":[^,}]+,?"""), "")
        .replace(Regex(""""baseEnergyCost":[0-9]+,?"""), "")
        .replace(Regex(""""onPitch":[^,}]+,?"""), "")
        .replace(Regex(""""minutesPlayed":[0-9]+,?"""), "")
        .replace(Regex(""""hasBeenSubbedOff":[^,}]+,?"""), "")
        .replace(Regex(""""lastSubCheckMinute":[0-9]+,?"""), "")
        .replace(Regex(""""subEvents":\[[^\]]*\],?"""), "")
        .replace(Regex(""""energyRefund":[0-9]+,?"""), "")
        .replace(Regex(""",(?=[}\]])"""), "")

    val loaded = adapter.fromJson(stripped)?.toDomain()
    assertNotNull(loaded)
    assertNull(loaded!!.ageGroupAtStart)
    assertFalse(loaded.rollingSubsAllowed)
    assertEquals(5, loaded.maxTeamSubs)
    assertTrue(loaded.onPitch)
    assertTrue(loaded.subEvents.isEmpty())
    assertEquals(0, loaded.energyRefund)
  }
}
