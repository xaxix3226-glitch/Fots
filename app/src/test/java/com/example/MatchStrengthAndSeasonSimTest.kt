package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AssetArchetypeRepository
import com.example.data.AssetClubRepository
import com.example.data.db.WorldDatabase
import com.example.data.json.MigrationResult
import com.example.data.json.SaveGameDto
import com.example.data.json.defaultSaveMigrator
import com.squareup.moshi.Moshi
import com.example.domain.logic.FormationStyle
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MatchLineupPlayer
import com.example.domain.logic.MatchStrengthEngine
import com.example.domain.logic.PlayerGenerator
import com.example.domain.logic.TeamColorsCatalog
import com.example.domain.logic.WorldPlayerGenerator
import com.example.domain.model.AcademyTier
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayer
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.MatchContextType
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentChoice
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SquadLevel
import com.example.domain.model.TournamentCommentary
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MatchStrengthAndSeasonSimTest {

  private fun uniformAttrs(
    v: Int,
    overrides: Map<AttributeKey, Int> = emptyMap(),
    includeGk: Boolean = true,
  ): PlayerAttributes {
    fun av(key: AttributeKey) = AttributeValue(overrides[key] ?: v, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(av(AttributeKey.FIRST_TOUCH), av(AttributeKey.DRIBBLING), av(AttributeKey.WEAK_FOOT), av(AttributeKey.FLAIR)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(av(AttributeKey.PASSING), av(AttributeKey.VISION), av(AttributeKey.CROSSING), av(AttributeKey.CORNERS), av(AttributeKey.FREE_KICKS), av(AttributeKey.PENALTIES)),
      attacking = AttackingAttributes(av(AttributeKey.SHOOTING), av(AttributeKey.HEADING)),
      defending = DefendingAttributes(av(AttributeKey.TACKLING), av(AttributeKey.MARKING), av(AttributeKey.POSITIONING), av(AttributeKey.ANTICIPATION)),
      speed = SpeedAttributes(av(AttributeKey.PACE), av(AttributeKey.ACCELERATION), av(AttributeKey.AGILITY), av(AttributeKey.BALANCE)),
      powerAndFitness = PowerAndFitnessAttributes(av(AttributeKey.STRENGTH), av(AttributeKey.STAMINA), av(AttributeKey.JUMPING), av(AttributeKey.NATURAL_FITNESS)),
      mentality = MentalityAttributes(av(AttributeKey.COMPOSURE), av(AttributeKey.CONCENTRATION), av(AttributeKey.DECISIONS), av(AttributeKey.AGGRESSION), av(AttributeKey.WORK_RATE), av(AttributeKey.TEAMWORK), av(AttributeKey.DETERMINATION), av(AttributeKey.LEADERSHIP)),
      goalkeeping =
        if (includeGk) GoalkeeperAttributes(av(AttributeKey.HANDLING), av(AttributeKey.REFLEXES), av(AttributeKey.ONE_ON_ONES), av(AttributeKey.DISTRIBUTION))
        else null,
    )
  }

  @Test
  fun positionWeightedScores_andTwentyCap_followExactPrompt5Formulas() {
    // CB defence: tackling 3, marking 3, positioning 3, heading 2, strength 2, anticipation 2, jumping 1, pace 1 (total 17)
    // CB attack: heading 3, passing 1 (total 4)
    val cbAttrs =
      uniformAttrs(
        v = 10,
        overrides = mapOf(
          AttributeKey.TACKLING to 24, // capped to 20!
          AttributeKey.MARKING to 18,
          AttributeKey.POSITIONING to 16,
          AttributeKey.HEADING to 14,
          AttributeKey.STRENGTH to 12,
          AttributeKey.ANTICIPATION to 15,
          AttributeKey.JUMPING to 11,
          AttributeKey.PACE to 9,
          AttributeKey.PASSING to 6,
        ),
      )
    val (cbAtt, cbDef) = MatchStrengthEngine.playerScores(Position.CB, cbAttrs)
    val expectedCbAtt = (14 * 3.0 + 6 * 1.0) / 4.0
    val expectedCbDef = (20 * 3.0 + 18 * 3.0 + 16 * 3.0 + 14 * 2.0 + 12 * 2.0 + 15 * 2.0 + 11 * 1.0 + 9 * 1.0) / 17.0
    assertEquals(expectedCbAtt, cbAtt, 0.0001)
    assertEquals(expectedCbDef, cbDef, 0.0001)

    // Balanced central/wide midfield weights (user clarified CM/LM/RM are 1.75 / 1.75)
    assertEquals(1.75 to 1.75, MatchStrengthEngine.teamWeights(Position.CM))
    assertEquals(1.75 to 1.75, MatchStrengthEngine.teamWeights(Position.LM))
    assertEquals(1.75 to 1.75, MatchStrengthEngine.teamWeights(Position.RM))
    assertEquals(2.5 to 0.5, MatchStrengthEngine.teamWeights(Position.CAM))
    assertEquals(2.5 to 0.5, MatchStrengthEngine.teamWeights(Position.LW))
    assertEquals(2.5 to 0.5, MatchStrengthEngine.teamWeights(Position.RW))
    assertEquals(1.0 to 2.5, MatchStrengthEngine.teamWeights(Position.CDM))
    assertEquals(3.0 to 0.3, MatchStrengthEngine.teamWeights(Position.ST))
    assertEquals(0.3 to 3.0, MatchStrengthEngine.teamWeights(Position.CB))
    assertEquals(0.0 to 3.5, MatchStrengthEngine.teamWeights(Position.GK))
  }

  @Test
  fun keeperHeightBonus_appliesPlusMinusOneCapAndBackfillsMissingHeight() {
    val gkAttrs = uniformAttrs(14)
    val (_, avgDef) = MatchStrengthEngine.playerScores(Position.GK, gkAttrs, heightCm = 188)
    val (_, tallDef) = MatchStrengthEngine.playerScores(Position.GK, gkAttrs, heightCm = 198)
    val (_, giantDef) = MatchStrengthEngine.playerScores(Position.GK, gkAttrs, heightCm = 205)
    val (_, shortDef) = MatchStrengthEngine.playerScores(Position.GK, gkAttrs, heightCm = 178)
    val (_, tinyDef) = MatchStrengthEngine.playerScores(Position.GK, gkAttrs, heightCm = 170)

    assertEquals(14.0, avgDef, 0.0001)
    assertEquals(15.0, tallDef, 0.0001)
    assertEquals(15.0, giantDef, 0.0001)
    assertEquals(13.0, shortDef, 0.0001)
    assertEquals(13.0, tinyDef, 0.0001)

    val resolvedMissing = MatchStrengthEngine.defaultHeightCm(Position.GK, "legacy_gk_id")
    assertTrue("Missing GK height should backfill into realistic 176..203cm range", resolvedMissing in 176..203)
  }

  @Test
  fun elevenFormationStyles_haveUniqueIdsAndElevenStarters() {
    assertEquals(11, FormationStyle.entries.size)
    assertEquals(11, FormationStyle.entries.map { it.id }.toSet().size)
    FormationStyle.entries.forEach { f ->
      assertEquals("${f.id} must have 11 slots", 11, f.slots.size)
      assertEquals("${f.id} starts with GK", Position.GK, f.slots.first())
    }
    val colors = setOf(
      TeamColorsCatalog.colorsFor("Arsenal"),
      TeamColorsCatalog.colorsFor("Chelsea"),
      TeamColorsCatalog.colorsFor("Liverpool"),
      TeamColorsCatalog.colorsFor("Leeds United"),
    )
    assertTrue(colors.size >= 2)
  }

  @Test
  fun startingElevenOnly_andDynamicRecalculationOnSubInMatchEngine() {
    fun makeClubPlayer(id: String, pos: Position, v: Int): ClubPlayer =
      ClubPlayer(
        id = id,
        firstName = id,
        lastName = "Test",
        nationalityId = "england",
        position = pos,
        age = 24,
        level = SquadLevel.FIRST_TEAM,
        archetypeId = "test",
        shirtNumber = 1,
        attributes = uniformAttrs(v, includeGk = pos == Position.GK),
        heightCm = if (pos == Position.GK) 188 else 180,
      )

    val lineupWithBench =
      FormationStyle.F_433.slots.mapIndexed { i, pos ->
        MatchStrengthEngine.toMatchLineupPlayer(makeClubPlayer("s_$i", pos, 10), slotPosition = pos, onPitch = true, isBench = false)
      } + listOf(
        MatchStrengthEngine.toMatchLineupPlayer(makeClubPlayer("b_st", Position.ST, 20), slotPosition = Position.ST, onPitch = false, isBench = true),
        MatchStrengthEngine.toMatchLineupPlayer(makeClubPlayer("b_lw", Position.LW, 20), slotPosition = Position.LW, onPitch = false, isBench = true),
        MatchStrengthEngine.toMatchLineupPlayer(makeClubPlayer("b_cb", Position.CB, 20), slotPosition = Position.CB, onPitch = false, isBench = true),
      )
    val baseRatings = MatchStrengthEngine.teamRatings(lineupWithBench)
    assertEquals(10.0, baseRatings.attack, 0.05)
    assertEquals(10.0, baseRatings.defence, 0.05)

    // Subbing an elite striker on from the bench must raise live team attack!
    val lowThenEliteSquad =
      FormationStyle.F_433.slots.mapIndexed { i, pos ->
        val p = makeClubPlayer("start_$i", pos, 10)
        val mp = MatchStrengthEngine.toMatchLineupPlayer(p, slotPosition = pos, onPitch = true, isBench = false)
        if (pos == Position.ST) mp.copy(stamina = 1) else mp.copy(stamina = 20)
      } + listOf(
        MatchStrengthEngine.toMatchLineupPlayer(makeClubPlayer("bench_elite", Position.ST, 20), slotPosition = Position.ST, onPitch = false, isBench = true),
      )
    val (afterSub, desc) = MatchStrengthEngine.executeAiSubstitution(lowThenEliteSquad, isInjury = false, rng = Random(42))
    assertNotNull(desc)
    val afterRatings = MatchStrengthEngine.teamRatings(afterSub)
    assertTrue(
      "Bringing on 20-rated ST must lift team attack (${baseRatings.attack} -> ${afterRatings.attack})",
      afterRatings.attack > baseRatings.attack + 0.5,
    )

    // Opposing strong defender lowers MatchEngine shot choice success percentage vs weak defender
    val engine =
      MatchEngine(
        moments = emptyList(),
        commentary = TournamentCommentary("Kickoff", "Goal for", "Goal against", "Half time", "Full time"),
        specialSkills = emptyList(),
        injuryDefinitions = emptyList(),
        randomMoments = true,
      )
    val user =
      Player(
        firstName = "Star",
        lastName = "Striker",
        nationalityId = "england",
        hometown = "London",
        position = Position.ST,
        archetypeId = "st_poacher",
        specialSkills = emptyList(),
        age = 22,
        gameDate = "2027-08-01",
        attributes = uniformAttrs(16, includeGk = false),
        hiddenGrowthRate = 1.0,
        energy = 90,
        happiness = 80,
        school = 75,
        reputation = 50,
        hiddenScoutVisibility = 40,
        money = PlayerGenerator.startingMoneyFor(FamilyWealth.COMFORTABLE),
        familyWealth = FamilyWealth.COMFORTABLE,
        academyTier = AcademyTier.HIGH,
      )
    val weakOpp = FormationStyle.F_433.slots.mapIndexed { i, pos -> makeClubPlayer("wo_$i", pos, 8) }
    val strongOpp = FormationStyle.F_433.slots.mapIndexed { i, pos -> makeClubPlayer("so_$i", pos, 18) }
    val stateWeak = engine.startMatch("m_weak", user, FormLevel.AVERAGE, MatchContextType.PRO_LEAGUE_MATCH, "PL", false, null, 77L, oppClubPlayers = weakOpp)
    val stateStrong = engine.startMatch("m_strong", user, FormLevel.AVERAGE, MatchContextType.PRO_LEAGUE_MATCH, "PL", false, null, 77L, oppClubPlayers = strongOpp)

    assertTrue(stateStrong.oppDefence > stateWeak.oppDefence)
    assertTrue(stateStrong.oppDefQuality > stateWeak.oppDefQuality)

    val shotChoice = MomentChoice("Shoot", AttributeKey.SHOOTING, ChoiceRisk.M)
    val pctVsWeak = engine.computeSuccessPercent(user, stateWeak, shotChoice, FormLevel.AVERAGE)
    val pctVsStrong = engine.computeSuccessPercent(user, stateStrong, shotChoice, FormLevel.AVERAGE)
    assertTrue(
      "Strong defender/GK must reduce user shot success % ($pctVsStrong vs $pctVsWeak)",
      pctVsStrong < pctVsWeak,
    )
  }

  @Test
  fun prompt5Required_strongDefenderLowersStarStrikerScoring() {
    fun lineupWithStarStrikerAndDef(strikerVal: Int, defenderVal: Int): Pair<List<MatchLineupPlayer>, List<MatchLineupPlayer>> {
      val home =
        FormationStyle.F_433.slots.mapIndexed { i, pos ->
          val v = if (pos == Position.ST) strikerVal else 12
          val cp =
            ClubPlayer(
              id = "h_$i",
              firstName = "H$i",
              lastName = pos.name,
              nationalityId = "england",
              position = pos,
              age = 24,
              level = SquadLevel.FIRST_TEAM,
              archetypeId = "a",
              shirtNumber = i + 1,
              attributes = uniformAttrs(v),
              heightCm = 188,
            )
          MatchStrengthEngine.toMatchLineupPlayer(cp, slotPosition = pos, onPitch = true)
        }
      val away =
        FormationStyle.F_433.slots.mapIndexed { i, pos ->
          val v = if (pos == Position.CB || pos == Position.LB || pos == Position.RB) defenderVal else 12
          val cp =
            ClubPlayer(
              id = "a_$i",
              firstName = "A$i",
              lastName = pos.name,
              nationalityId = "england",
              position = pos,
              age = 24,
              level = SquadLevel.FIRST_TEAM,
              archetypeId = "a",
              shirtNumber = i + 1,
              attributes = uniformAttrs(v),
              heightCm = 188,
            )
          MatchStrengthEngine.toMatchLineupPlayer(cp, slotPosition = pos, onPitch = true)
        }
      return home to away
    }

    val (homeWeakDef, awayWeakDef) = lineupWithStarStrikerAndDef(strikerVal = 19, defenderVal = 6)
    val (homeStrongDef, awayStrongDef) = lineupWithStarStrikerAndDef(strikerVal = 19, defenderVal = 19)

    var strikerGoalsVsWeak = 0
    var strikerGoalsVsStrong = 0
    val matches = 200
    repeat(matches) { idx ->
      val resWeak =
        MatchStrengthEngine.simulateFullMatch(
          homeClubId = "home",
          awayClubId = "away_weak",
          initialHomeLineup = homeWeakDef,
          initialAwayLineup = awayWeakDef,
          rng = Random(1000L + idx),
          maxSubs = 0, // isolate striker vs defender matchup cleanly
        )
      val resStrong =
        MatchStrengthEngine.simulateFullMatch(
          homeClubId = "home",
          awayClubId = "away_strong",
          initialHomeLineup = homeStrongDef,
          initialAwayLineup = awayStrongDef,
          rng = Random(1000L + idx),
          maxSubs = 0,
        )
      strikerGoalsVsWeak += resWeak.playerLines.first { it.playerId == "h_9" }.goals
      strikerGoalsVsStrong += resStrong.playerLines.first { it.playerId == "h_9" }.goals
    }

    println("Star striker (19) goals in $matches matches: vs Weak Def (6) = $strikerGoalsVsWeak, vs Strong Def (19) = $strikerGoalsVsStrong")
    assertTrue(
      "Strong defender ($strikerGoalsVsStrong goals) must significantly lower star striker scoring vs weak defender ($strikerGoalsVsWeak goals)",
      strikerGoalsVsStrong < strikerGoalsVsWeak * 0.70,
    )
  }

  @Test
  fun saveMigrationV22ToV23_andRoomMigration1To2_preserveExistingData() = runTest {
    val mig12 = WorldDatabase.MIGRATION_1_2
    assertEquals(1, mig12.startVersion)
    assertEquals(2, mig12.endVersion)

    val moshi = Moshi.Builder().build()
    val adapter = moshi.adapter(SaveGameDto::class.java).serializeNulls()
    val gkSample =
      com.example.domain.model.SaveGame(
        schemaVersion = 22,
        savedAtIso = "2027-08-01T00:00:00Z",
        player =
          Player(
            firstName = "Alex",
            lastName = "Cole",
            nationalityId = "england",
            hometown = "London",
            position = Position.GK,
            archetypeId = "gk_shot_stopper",
            specialSkills = emptyList(),
            age = 16,
            gameDate = "2027-08-01",
            attributes = uniformAttrs(12, includeGk = true),
            hiddenGrowthRate = 1.0,
            energy = 85,
            happiness = 75,
            school = 70,
            reputation = 10,
            hiddenScoutVisibility = 5,
            money = 100,
            familyWealth = FamilyWealth.COMFORTABLE,
            academyTier = AcademyTier.HIGH,
            heightCm = 0,
          ),
      )
    val v22Json =
      adapter.toJson(SaveGameDto.fromDomain(gkSample))
        .replace(",\"heightCm\":0", "")

    val res = defaultSaveMigrator().migrateToLatest(v22Json)
    assertTrue("Expected v22 save to migrate cleanly", res is MigrationResult.Ready)
    val migratedJson = (res as MigrationResult.Ready).json
    val save = adapter.fromJson(migratedJson)!!.toDomain()
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertTrue("Legacy GK height must be backfilled > 0 on v22->v23", save.player.heightCm in 176..203)
  }

  private fun buildRoundRobinFixtures(clubIds: List<String>, cycles: Int): List<Pair<String, String>> {
    val list = if (clubIds.size % 2 == 0) clubIds else clubIds + "BYE"
    val n = list.size
    val half = n / 2
    val baseRounds = mutableListOf<List<Pair<String, String>>>()
    var order = list
    for (r in 0 until n - 1) {
      val pairs = mutableListOf<Pair<String, String>>()
      for (i in 0 until half) {
        val a = order[i]
        val b = order[n - 1 - i]
        if (a != "BYE" && b != "BYE") {
          pairs.add(if ((r + i) % 2 == 0) a to b else b to a)
        }
      }
      baseRounds.add(pairs)
      order = listOf(order[0], order.last()) + order.subList(1, n - 1)
    }
    val allFixtures = mutableListOf<Pair<String, String>>()
    repeat(cycles) { cycle ->
      val flip = cycle % 2 == 1
      for (round in baseRounds) {
        for ((h, a) in round) {
          allFixtures.add(if (flip) a to h else h to a)
        }
      }
    }
    return allFixtures
  }

  private data class CompSimSummary(
    val label: String,
    val seasons: Int,
    val totalMatches: Int,
    val avgGoalsPerMatch: Double,
    val avgTopScorer: Double,
    val minTopScorer: Int,
    val maxTopScorer: Int,
  )

  private fun runLeagueSeasonsSim(
    label: String,
    clubs: List<ClubDefinition>,
    level: SquadLevel,
    cycles: Int,
    seasons: Int,
    archetypes: List<Archetype>,
    baseSeed: Long,
    keeperBaseline: Double? = null,
  ): CompSimSummary {
    var totalGoalsAll = 0
    var totalMatchesAll = 0
    val topScorersPerSeason = mutableListOf<Int>()
    val fixturesTemplate = buildRoundRobinFixtures(clubs.map { it.id }, cycles)
    val maxSubs = if (level in setOf(SquadLevel.U13, SquadLevel.U15, SquadLevel.U16)) 9 else 5

    for (s in 0 until seasons) {
      val rng = Random(baseSeed + s * 7919L)
      val rosters =
        clubs.associate { club ->
          val used = mutableSetOf<String>()
          val (_, squad) = WorldPlayerGenerator.generateSquad(club, level, used, "2027-08-01", archetypes, rng)
          club.id to squad
        }
      val resolvedKeeperBaseline =
        keeperBaseline ?: MatchStrengthEngine.leagueStarterKeeperBaseline(rosters)

      val lastFive = clubs.associate { it.id to ArrayDeque<String>() }
      val goalsByPlayer = mutableMapOf<String, Int>()
      var seasonGoals = 0
      var sumAtt = 0.0
      var sumDef = 0.0
      var sumDefQ = 0.0
      var sumGkQ = 0.0
      var teamSamples = 0

      for ((fxIdx, pair) in fixturesTemplate.withIndex()) {
        val (homeId, awayId) = pair
        val homeSquad = rosters.getValue(homeId)
        val awaySquad = rosters.getValue(awayId)
        val homeLineup =
          MatchStrengthEngine.selectMatchdaySquadFromClubPlayers(homeSquad, FormationStyle.forClub(homeId))
        val awayLineup =
          MatchStrengthEngine.selectMatchdaySquadFromClubPlayers(awaySquad, FormationStyle.forClub(awayId))
        if (s == 0 && fxIdx < 20) {
          val hr = MatchStrengthEngine.teamRatings(homeLineup)
          val ar = MatchStrengthEngine.teamRatings(awayLineup)
          sumAtt += hr.attack + ar.attack
          sumDef += hr.defence + ar.defence
          sumDefQ += hr.defenderQuality + ar.defenderQuality
          sumGkQ += hr.gkQuality + ar.gkQuality
          teamSamples += 2
        }

        fun formMod(id: String): Double {
          val dq = lastFive.getValue(id)
          if (dq.isEmpty()) return 0.0
          val score = dq.sumOf { if (it == "W") 1.0 else if (it == "L") -1.0 else 0.0 } / dq.size
          return (score * MatchStrengthEngine.FORM_MOD_LIMIT)
            .coerceIn(-MatchStrengthEngine.FORM_MOD_LIMIT, MatchStrengthEngine.FORM_MOD_LIMIT)
        }

        val sim =
          MatchStrengthEngine.simulateFullMatch(
            homeClubId = homeId,
            awayClubId = awayId,
            initialHomeLineup = homeLineup,
            initialAwayLineup = awayLineup,
            rng = Random(rng.nextLong() xor fxIdx.toLong()),
            isNeutralVenue = false,
            homeFormMod = formMod(homeId),
            awayFormMod = formMod(awayId),
            homeTired = fxIdx >= fixturesTemplate.size / 2 && rng.nextDouble() < 0.10,
            awayTired = fxIdx >= fixturesTemplate.size / 2 && rng.nextDouble() < 0.10,
            keeperBaseline = resolvedKeeperBaseline,
            maxSubs = maxSubs,
          )
        seasonGoals += sim.homeGoals + sim.awayGoals
        totalMatchesAll++
        for (line in sim.playerLines) {
          if (line.goals > 0) {
            goalsByPlayer[line.playerId] = (goalsByPlayer[line.playerId] ?: 0) + line.goals
          }
        }
        val hRes = when {
          sim.homeGoals > sim.awayGoals -> "W"
          sim.homeGoals == sim.awayGoals -> "D"
          else -> "L"
        }
        val aRes = when {
          sim.awayGoals > sim.homeGoals -> "W"
          sim.awayGoals == sim.homeGoals -> "D"
          else -> "L"
        }
        lastFive.getValue(homeId).apply { addLast(hRes); if (size > 5) removeFirst() }
        lastFive.getValue(awayId).apply { addLast(aRes); if (size > 5) removeFirst() }
      }
      totalGoalsAll += seasonGoals
      topScorersPerSeason.add(goalsByPlayer.values.maxOrNull() ?: 0)
      if (s == 0 && teamSamples > 0) {
        println(
          "[DIAG] $label s0: avgTeamAtt=${"%.2f".format(sumAtt / teamSamples)}, avgTeamDef=${"%.2f".format(sumDef / teamSamples)}, " +
            "avgDefQ=${"%.2f".format(sumDefQ / teamSamples)}, avgGkQ=${"%.2f".format(sumGkQ / teamSamples)}, baseline=${"%.2f".format(resolvedKeeperBaseline)}"
        )
      }
    }

    val summary =
      CompSimSummary(
        label = label,
        seasons = seasons,
        totalMatches = totalMatchesAll,
        avgGoalsPerMatch = totalGoalsAll.toDouble() / totalMatchesAll.coerceAtLeast(1),
        avgTopScorer = topScorersPerSeason.average(),
        minTopScorer = topScorersPerSeason.minOrNull() ?: 0,
        maxTopScorer = topScorersPerSeason.maxOrNull() ?: 0,
      )
    println(
      "[SIM] ${summary.label} (${summary.seasons} seasons, ${summary.totalMatches} matches): " +
        "goals/match = ${"%.3f".format(summary.avgGoalsPerMatch)}, " +
        "avg top scorer = ${"%.2f".format(summary.avgTopScorer)} (range ${summary.minTopScorer}..${summary.maxTopScorer})"
    )
    return summary
  }

  @Test
  fun simulateSeasons_pl50_championship50_academy20AllStages() = runTest {
    val context: Context = ApplicationProvider.getApplicationContext()
    val allClubs = AssetClubRepository(context.assets).getClubs()
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()

    val plClubs = allClubs.filter { WorldPlayerGenerator.isPremierLeagueClub(it) }
    val champClubs = allClubs.filter { WorldPlayerGenerator.isChampionshipClub(it) }
    val acadClubs = plClubs.take(8)
    assertEquals(20, plClubs.size)
    assertEquals(24, champClubs.size)

    val pl = runLeagueSeasonsSim("Premier League", plClubs, SquadLevel.FIRST_TEAM, cycles = 2, seasons = 50, archetypes = archetypes, baseSeed = 101L)
    val champ = runLeagueSeasonsSim("Championship", champClubs, SquadLevel.FIRST_TEAM, cycles = 2, seasons = 50, archetypes = archetypes, baseSeed = 202L)

    // 20 Academy seasons across all 5 youth stages (U13, U15, U16, U19, U21 -> 4 seasons per stage = 20 seasons total, 8 clubs, 28 rounds)
    val academyStages = listOf(SquadLevel.U13, SquadLevel.U15, SquadLevel.U16, SquadLevel.U19, SquadLevel.U21)
    val acadSummaries =
      academyStages.mapIndexed { idx, lvl ->
        runLeagueSeasonsSim("Academy ${lvl.displayName}", acadClubs, lvl, cycles = 4, seasons = 4, archetypes = archetypes, baseSeed = 303L + idx * 100L)
      }

    // Check PL & Championship targets (~2.7 goals/match, ~20-30 top scorers)
    assertTrue("PL goals/match should be near 2.7 (was ${pl.avgGoalsPerMatch})", pl.avgGoalsPerMatch in 2.35..3.05)
    assertTrue("Championship goals/match should be near 2.7 (was ${champ.avgGoalsPerMatch})", champ.avgGoalsPerMatch in 2.35..3.05)
    assertTrue("PL avg top scorer should be realistic ~18..34 (was ${pl.avgTopScorer})", pl.avgTopScorer in 18.0..34.0)
    assertTrue("Championship avg top scorer should be realistic ~20..36 (was ${champ.avgTopScorer})", champ.avgTopScorer in 20.0..36.0)
    acadSummaries.forEach { a ->
      assertTrue("${a.label} goals/match should be near 2.7 (was ${a.avgGoalsPerMatch})", a.avgGoalsPerMatch in 2.30..3.15)
    }
  }
}
