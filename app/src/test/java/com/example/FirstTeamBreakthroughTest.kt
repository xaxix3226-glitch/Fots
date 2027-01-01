package com.example

import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.ProCareerStateDto
import com.example.data.json.SpecialSkillDto
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyGameEntry
import com.example.domain.model.AcademyTier
import com.example.domain.model.AgeGroup
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstTeamBreakthroughTest {

  private val moshi = Moshi.Builder().build()

  private data class Assets(
    val clubs: List<ClubDefinition>,
    val archetypes: List<Archetype>,
    val skills: List<SpecialSkill>,
  )

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun loadAssets(): Assets {
    val clubs =
      moshi
        .adapter<List<ClubDefinitionDto>>(
          Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
        ).fromJson(readAsset("clubs.json"))!!
        .map { it.toDomain() }
    val archetypes =
      moshi
        .adapter<List<ArchetypeDto>>(
          Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
        ).fromJson(readAsset("archetypes.json"))!!
        .map { it.toDomain() }
    val skills =
      moshi
        .adapter<List<SpecialSkillDto>>(
          Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
        ).fromJson(readAsset("special_skills.json"))!!
        .map { it.toDomain() }
    return Assets(clubs, archetypes, skills)
  }

  private fun attrs(value: Int): PlayerAttributes =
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

  private fun makeSave(
    club: ClubDefinition,
    age: Int,
    attrVal: Int,
    playingGroup: AgeGroup,
    recentGames: List<AcademyGameEntry>,
    coachTrust: Int = 80,
    nationId: String = club.nationId,
  ): SaveGame {
    val player =
      Player(
        firstName = "Luka",
        lastName = "Ndlovu",
        nationalityId = nationId,
        position = Position.ST,
        archetypeId = "st_finisher",
        specialSkills = emptyList(),
        age = age,
        gameDate = "2028-09-01",
        attributes = attrs(attrVal),
        hiddenGrowthRate = 1.0,
        energy = 90,
        happiness = 75,
        school = 75,
        reputation = 30,
        hiddenScoutVisibility = 45,
        money = 300L,
        familyWealth = FamilyWealth.COMFORTABLE,
        academyTier = club.tier.toAcademyTier(),
        injuries = emptyList(),
      )
    return SaveGame(
      savedAtIso = "2028-09-01T12:00:00Z",
      player = player,
      clubId = club.id,
      coachTrust = coachTrust,
      lastClubAgeGroup = playingGroup,
      playingAgeGroup = playingGroup,
      recentAcademyGames = recentGames,
      recentMatchRatings = recentGames.takeLast(5).map { it.rating }.reversed(),
    )
  }

  @Test
  fun academyMonthlyLifecycleCallsRelationshipsEngineWithRealAttributesAndClubLevel() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val club = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.B }
    val tenHotGames = List(10) { AcademyGameEntry(goals = 1, assists = 0, rating = 7.7, ageGroup = AgeGroup.U19) }

    // Below club level: should NOT get first-team training.
    val lowSave = makeSave(club, age = 16, attrVal = 4, playingGroup = AgeGroup.U19, recentGames = tenHotGames)
    val (lowOut, _) =
      s7.applyEndOfMonthLifecycle(
        save = lowSave,
        monthBeforeNumber = 9,
        nextAge = 16,
        nextIsoDate = "2028-10-01",
        enteredJanuary = false,
        matchesPlayedThisMonth = 3,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 1,
        bigSuccesses = 0,
        rng = Random(1),
        restSlots = 1,
      )
    assertFalse(lowOut.relationships.headCoachFirstTeamTraining)

    // At/above club level with U19, 10 games avg 7.7, bond 60+: MUST get noticed & first-team training.
    val highSave = makeSave(club, age = 16, attrVal = 12, playingGroup = AgeGroup.U19, recentGames = tenHotGames)
    val (highOut, _) =
      s7.applyEndOfMonthLifecycle(
        save = highSave,
        monthBeforeNumber = 9,
        nextAge = 16,
        nextIsoDate = "2028-10-01",
        enteredJanuary = false,
        matchesPlayedThisMonth = 3,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 1,
        bigSuccesses = 0,
        rng = Random(1),
        restSlots = 1,
      )
    assertTrue(highOut.relationships.headCoachNoticed)
    assertTrue(highOut.relationships.headCoachFirstTeamTraining)
    assertTrue(highOut.relationships.headCoachBenchFlavor)
  }

  @Test
  fun firstTeamTrainingEnforcesAllRule2Boundaries() {
    val assets = loadAssets()
    val club = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.B }
    val tenAt75 = List(10) { AcademyGameEntry(goals = 1, assists = 0, rating = 7.5, ageGroup = AgeGroup.U19) }
    val tenAt74 = List(10) { AcademyGameEntry(goals = 1, assists = 0, rating = 7.4, ageGroup = AgeGroup.U19) }
    val nineAt80 = List(9) { AcademyGameEntry(goals = 1, assists = 0, rating = 8.0, ageGroup = AgeGroup.U19) }

    fun check(save: SaveGame, keyAvg: Double = 12.0, needed: Double = 8.0): Boolean {
      val (out, _) =
        RelationshipsEngine.applyMonthlyDecayAndChecks(
          save = save,
          hadRest = true,
          hadFriends = true,
          spentTimeIds = emptySet(),
          lastMonthForm = FormLevel.GOOD,
          keyAttributeAverage = keyAvg,
          clubLevelNeeded = needed,
          rng = Random(7),
        )
      return out.relationships.headCoachFirstTeamTraining
    }

    assertFalse("Age 14 must fail", check(makeSave(club, 14, 12, AgeGroup.U19, tenAt75)))
    assertFalse("Playing U16 must fail", check(makeSave(club, 15, 12, AgeGroup.U16, tenAt75)))
    assertFalse("Only 9 games must fail", check(makeSave(club, 15, 12, AgeGroup.U19, nineAt80)))
    assertFalse("7.4 avg must fail", check(makeSave(club, 15, 12, AgeGroup.U19, tenAt74)))
    assertFalse("Attrs below club level must fail", check(makeSave(club, 15, 12, AgeGroup.U19, tenAt75), keyAvg = 7.9, needed = 8.0))

    val lowBondBase = RelationshipsEngine.ensureRelationships(makeSave(club, 15, 12, AgeGroup.U19, tenAt75), Random(1))
    val lowBond = RelationshipsEngine.adjustBond(lowBondBase, lowBondBase.relationships.headCoach!!.id, -11) // 49
    assertFalse("Bond 49 must fail", check(lowBond))

    assertTrue("All criteria met must pass", check(makeSave(club, 15, 12, AgeGroup.U19, tenAt75)))
  }

  @Test
  fun debutOfferRespectsRatingTrustOpeningAndCountryAgeRules() {
    val tenAt78 = List(10) { AcademyGameEntry(goals = 1, assists = 1, rating = 7.8, ageGroup = AgeGroup.U19) }
    val tenAt77 = List(10) { AcademyGameEntry(goals = 1, assists = 1, rating = 7.7, ageGroup = AgeGroup.U19) }

    // England 16 is blocked by country rule even with new manager opening.
    assertNull(
      Stage7Engine.evaluateDebutOfferOpening(
        age = 16,
        nationId = "england",
        clubTier = ClubTier.C,
        recentGames = tenAt78,
        coachTrust = 95,
        keyAttributeAverage = 14.0,
        clubLevelNeeded = 8.0,
        newManagerThisMonth = true,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01
        },
      )
    )

    // 7.7 avg is blocked even with ideal conditions.
    assertNull(
      Stage7Engine.evaluateDebutOfferOpening(
        age = 18,
        nationId = "south_africa",
        clubTier = ClubTier.C,
        recentGames = tenAt77,
        coachTrust = 95,
        keyAttributeAverage = 14.0,
        clubLevelNeeded = 8.0,
        newManagerThisMonth = true,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01
        },
      )
    )

    // High trust required at top club (80 needed, 75 fails).
    assertNull(
      Stage7Engine.evaluateDebutOfferOpening(
        age = 18,
        nationId = "south_africa",
        clubTier = ClubTier.A,
        recentGames = tenAt78,
        coachTrust = 75,
        keyAttributeAverage = 15.0,
        clubLevelNeeded = 12.0,
        newManagerThisMonth = true,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01
        },
      )
    )

    // With all conditions met and new manager opening, South Africa 16 can receive a debut offer.
    val reason =
      Stage7Engine.evaluateDebutOfferOpening(
        age = 16,
        nationId = "south_africa",
        clubTier = ClubTier.C,
        recentGames = tenAt78,
        coachTrust = 85,
        keyAttributeAverage = 10.0,
        clubLevelNeeded = 7.4,
        newManagerThisMonth = true,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01
        },
      )
    assertEquals(Stage7Engine.OpeningReason.NEW_MANAGER, reason)
  }

  @Test
  fun oldProCareerStateJsonWithoutTeenFirstTeamRatingsDeserializesSafely() {
    val state =
      ProCareerState(
        activeClubId = "club_a",
        monthlyWage = 5000L,
        contractEndYear = 2030,
        role = ProRole.BACKUP,
        teenFirstTeamRatings = listOf(6.2, 6.4),
      )
    val adapter = moshi.adapter(ProCareerStateDto::class.java)
    val json = adapter.toJson(ProCareerStateDto.fromDomain(state))
    val stripped = json.replace(Regex(""""teenFirstTeamRatings":\[[^\]]*\],?"""), "").replace(Regex(""",(?=[}\]])"""), "")
    val loaded = adapter.fromJson(stripped)?.toDomain()
    assertNotNull(loaded)
    assertTrue(loaded!!.teenFirstTeamRatings.isEmpty())
  }

  @Test
  fun teenFirstTeamUnder68Over8GamesDropsToU21OrOffersLoan() {
    val assets = loadAssets()
    val div3Club = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.C }
    val topClub = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.A }
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val tournaments =
      moshi
        .adapter(com.example.data.json.TournamentCatalogDto::class.java)
        .fromJson(readAsset("tournaments.json"))!!
        .toDomain()
    val matchEngine =
      com.example.domain.logic.MatchEngine(
        moments = emptyList(),
        commentary = tournaments.commentary,
        specialSkills = assets.skills,
        injuryDefinitions = emptyList(),
      )
    val proEngine =
      com.example.domain.logic.ProCareerEngine(
        specialSkills = assets.skills,
        injuryDefinitions = emptyList(),
        commentTemplates = emptyList(),
        matchEngine = matchEngine,
        stage7Engine = s7,
      )

    fun makeMatch(rating: Double) =
      com.example.domain.model.ActiveMatchState(
        matchId = "m_teen",
        context = com.example.domain.model.MatchContextType.LEAGUE_MATCH,
        title = "First-team match",
        isFinal = false,
        dayMode = null,
        seed = 10L,
        positionGroup = com.example.domain.model.MomentGroup.ATT,
        teamStrength = 10,
        opponentStrength = 10,
        energyBandAtStart = com.example.domain.model.EnergyBand.GREEN,
        schedule = emptyList(),
        currentIndex = 0,
        teamGoals = 1,
        oppGoals = 2,
        halfTimeAnnounced = true,
        bgGoalsForAtHalf = 0,
        bgGoalsAgainstAtHalf = 0,
        bgGoalsForAtFull = 0,
        bgGoalsAgainstAtFull = 0,
        rating = rating,
        commentaryLog = emptyList(),
        attributeGains = emptyMap(),
        finished = true,
      )

    fun makeProSave(club: ClubDefinition, priorRatings: List<Double>, matchRating: Double, seed: Long = 10L): SaveGame {
      val base = makeSave(club, age = 18, attrVal = 11, playingGroup = AgeGroup.U21, recentGames = emptyList())
      val run =
        com.example.domain.model.ActiveProWeekRun(
          startDate = "2029-10-01",
          weekNumber = 1,
          periodLabel = "Oct 2029 · Wk 1",
          isOffSeason = false,
          orderedSlots = List(4) { com.example.domain.model.PlanSlot.REST },
          nextSlotIndex = 4,
          startEnergyAfterRecovery = 90,
          seed = seed,
          pendingMatch = makeMatch(matchRating),
        )
      return base.copy(
        signedProContract =
          com.example.domain.model.ContractSummary(
            clubId = club.id,
            clubName = club.name,
            nationId = club.nationId,
            tier = club.tier,
            monthlyWage = 5000L,
            signedAge = 18,
            signedDate = "2029-08-01",
            totalMatchesPlayed = 10,
            totalTrophiesWon = 0,
            bestRating = 8.0,
            reputation = 30,
            finalSchool = 75,
            finalHappiness = 75,
          ),
        proCareer =
          ProCareerState(
            activeClubId = club.id,
            monthlyWage = 5000L,
            contractEndYear = 2032,
            role = ProRole.BACKUP,
            teenFirstTeamRatings = priorRatings,
            activeWeekRun = run,
          ),
      )
    }

    // 7 games at 6.5 + 8th game at 6.5 -> avg 6.5 < 6.8 at div3 club (no lower tier) => drops to U21.
    val div3Out =
      proEngine.acknowledgeProMatchAndContinue(
        save = makeProSave(div3Club, List(7) { 6.5 }, 6.5),
        savedAtIso = "2029-10-08T12:00:00Z",
      )
    assertEquals(ProRole.YOUTH, div3Out.proCareer?.role)
    assertEquals(AgeGroup.U21, div3Out.playingAgeGroup)
    assertTrue(div3Out.proCareer!!.teenFirstTeamRatings.isEmpty())
    assertTrue(div3Out.inbox.messages.any { it.title.contains("U21") })

    // At top club (has lower divisions), across seeds we see BOTH U21 drop-back and loan offers.
    val outcomes =
      (1L..20L).map { s ->
        proEngine.acknowledgeProMatchAndContinue(
          save = makeProSave(topClub, List(7) { 6.4 }, 6.4, seed = s),
          savedAtIso = "2029-10-08T12:00:00Z",
        )
      }
    assertTrue("Expected at least one U21 drop-back", outcomes.any { it.proCareer?.role == ProRole.YOUTH })
    assertTrue(
      "Expected at least one loan offer",
      outcomes.any { it.proCareer?.messages?.any { m -> m.type == ProMessageType.LOAN_OFFER } == true },
    )
  }

  @Test
  fun simulate200CareersAtTopClubAndThirdDivisionClubAndReportDebutAges() {
    val assets = loadAssets()
    val topClub = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.A }
    val div3Club = assets.clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.C }

    fun simulate(club: ClubDefinition, careers: Int, baseSeed: Long): Map<Int?, Int> {
      val counts = linkedMapOf<Int?, Int>(16 to 0, 17 to 0, 18 to 0, 19 to 0, 20 to 0, null to 0)
      for (i in 0 until careers) {
        val rng = Random(baseSeed + i * 997L)
        var debutAge: Int? = null
        // Realistic talent/form/trust variation across academy prospects aged 16..20
        val playerQualityOffset = rng.nextDouble(-1.2, 1.8)
        val baseTrust = (60 + rng.nextInt(0, 32)).coerceIn(0, 100)
        for (age in 16..20) {
          if (debutAge != null) break
          val monthsInAge = if (age == 20) 6 else 10 // active academy months per year
          for (m in 1..monthsInAge) {
            val needed = Stage7Engine.clubLevel(age, club)
            val keyAvg = needed + playerQualityOffset + (age - 16) * 0.15 + rng.nextDouble(-0.2, 0.2)
            val avgRating = (7.6 + playerQualityOffset * 0.35 + rng.nextDouble(-0.25, 0.45)).coerceIn(5.8, 9.2)
            val games = List(10) { AcademyGameEntry(goals = 1, assists = 0, rating = avgRating, ageGroup = AgeGroup.forAge(age)) }
            val trust = (baseTrust + (age - 16) * 3 + rng.nextInt(-3, 5)).coerceIn(0, 100)
            val newManager = m == 1 && rng.nextDouble() < 0.10
            val opening =
              Stage7Engine.evaluateDebutOfferOpening(
                age = age,
                nationId = club.nationId,
                clubTier = club.tier,
                recentGames = games,
                coachTrust = trust,
                keyAttributeAverage = keyAvg,
                clubLevelNeeded = needed,
                newManagerThisMonth = newManager,
                rng = rng,
              )
            if (opening != null) {
              debutAge = age
              break
            }
          }
        }
        counts[debutAge] = (counts[debutAge] ?: 0) + 1
      }
      return counts
    }

    val topCounts = simulate(topClub, careers = 200, baseSeed = 10_000L)
    val div3Counts = simulate(div3Club, careers = 200, baseSeed = 50_000L)

    val topDebuts = topCounts.filterKeys { it != null }.values.sum()
    val div3Debuts = div3Counts.filterKeys { it != null }.values.sum()
    println("TOP CLUB (Tier A, ${topClub.name}) 200 careers -> debuts=$topDebuts/200, breakdown=$topCounts")
    println("DIV 3 CLUB (Tier C, ${div3Club.name}) 200 careers -> debuts=$div3Debuts/200, breakdown=$div3Counts")

    // Verify core Prompt 5 rule 5 invariants:
    assertTrue("Never guaranteed at top club ($topDebuts < 200)", topDebuts < 200)
    assertTrue("Bigger club must be harder ($topDebuts < $div3Debuts)", topDebuts < div3Debuts)
    val div3At16 = div3Counts[16] ?: 0
    val div3At17 = div3Counts[17] ?: 0
    val div3At1819 = (div3Counts[18] ?: 0) + (div3Counts[19] ?: 0)
    assertTrue("Div3 debuts at 18-19 ($div3At1819) > 17 ($div3At17) > 16 ($div3At16)", div3At1819 > div3At17 && div3At17 >= div3At16)
  }
}
