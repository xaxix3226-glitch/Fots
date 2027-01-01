package com.example

import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.SaveGameDto
import com.example.data.json.SpecialSkillDto
import com.example.domain.logic.LeagueAndRivalsEngine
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
import com.example.domain.model.ContractSummary
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.InboxCategory
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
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

class AgeGroupProgressionTest {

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

  private fun createEngine(assets: Assets): Stage7Engine =
    Stage7Engine(
      clubs = assets.clubs,
      archetypes = assets.archetypes,
      specialSkills = assets.skills,
    )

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

  private fun makePlayer(
    age: Int = 13,
    position: Position = Position.ST,
    gameDate: String = "2027-09-01",
    reputation: Int = 25,
    academyTier: AcademyTier = AcademyTier.MID,
  ): Player =
    Player(
      firstName = "Test",
      lastName = "Prospect",
      nationalityId = "south_africa",
      position = position,
      archetypeId =
        when (position) {
          Position.GK -> "gk_shot_stopper"
          Position.CB -> "cb_stopper"
          else -> "st_finisher"
        },
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes = attrs(value = 8, isGk = position.isGoalkeeper),
      hiddenGrowthRate = 1.0,
      energy = 90,
      happiness = 75,
      school = 75,
      reputation = reputation,
      hiddenScoutVisibility = 40,
      money = 300L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = academyTier,
      injuries = emptyList(),
    )

  private fun makeSave(
    clubs: List<ClubDefinition>,
    age: Int = 13,
    position: Position = Position.ST,
    gameDate: String = "2027-09-01",
    playingAgeGroup: AgeGroup? = AgeGroup.forAge(age),
    recentGames: List<AcademyGameEntry> = emptyList(),
    coachTrust: Int = 70,
    reputation: Int = 25,
    signedProContract: ContractSummary? = null,
    promotionInviteGroup: AgeGroup? = null,
    promotionQualifyingMonths: Int = 0,
  ): Pair<SaveGame, ClubDefinition> {
    val club = clubs.first { it.nationId == "south_africa" && it.tier == ClubTier.B }
    val player = makePlayer(age = age, position = position, gameDate = gameDate, reputation = reputation)
    val base =
      SaveGame(
        player = player,
        savedAtIso = "2027-09-01T12:00:00Z",
        clubId = club.id,
        coachTrust = coachTrust,
        lastClubAgeGroup = playingAgeGroup,
        playingAgeGroup = playingAgeGroup,
        recentAcademyGames = recentGames,
        promotionInviteGroup = promotionInviteGroup,
        promotionQualifyingMonths = promotionQualifyingMonths,
        signedProContract = signedProContract,
      )
    val league =
      LeagueAndRivalsEngine.createLeagueSeason(
        save = base,
        allClubs = clubs,
        playerClub = club,
        startYear = 2027,
        seed = 42L,
        ageGroup = playingAgeGroup ?: AgeGroup.forAge(age),
      )
    return base.copy(leagueSeason = league) to club
  }

  private fun runMonth(
    engine: Stage7Engine,
    save: SaveGame,
    nextAge: Int = save.player.age,
    nextIsoDate: String,
    monthBeforeNumber: Int = 9,
    seed: Long = 100L,
  ): SaveGame =
    engine
      .applyEndOfMonthLifecycle(
        save = save,
        monthBeforeNumber = monthBeforeNumber,
        nextAge = nextAge,
        nextIsoDate = nextIsoDate,
        enteredJanuary = false,
        matchesPlayedThisMonth = 3,
        skippedTrainingAllRest = false,
        endedInjured = false,
        recoveredFromInjuryThisMonth = false,
        friendsSlots = 0,
        bigSuccesses = 0,
        rng = Random(seed),
      ).first

  @Test
  fun ageGroupMappingCoversU13ThroughU21() {
    assertEquals(AgeGroup.U13, AgeGroup.forAge(12))
    assertEquals(AgeGroup.U15, AgeGroup.forAge(13))
    assertEquals(AgeGroup.U15, AgeGroup.forAge(14))
    assertEquals(AgeGroup.U16, AgeGroup.forAge(15))
    assertEquals(AgeGroup.U19, AgeGroup.forAge(16))
    assertEquals(AgeGroup.U19, AgeGroup.forAge(17))
    assertEquals(AgeGroup.U19, AgeGroup.forAge(18))
    assertEquals(AgeGroup.U21, AgeGroup.forAge(19))
    assertEquals(AgeGroup.U21, AgeGroup.forAge(20))
    assertEquals(AgeGroup.U21, AgeGroup.forAge(21))
  }

  @Test
  fun canPlayU21RespectsProContractRule() {
    assertTrue(AgeGroup.canPlayU21(age = 19, hasProContract = false))
    assertFalse(AgeGroup.canPlayU21(age = 20, hasProContract = false))
    assertTrue(AgeGroup.canPlayU21(age = 20, hasProContract = true))
    assertTrue(AgeGroup.canPlayU21(age = 21, hasProContract = true))
    assertFalse(AgeGroup.canPlayU21(age = 22, hasProContract = true))
  }

  @Test
  fun monthlyAgeCheckNeverMovesPromotedPlayerBackDown() {
    val assets = loadAssets()
    val engine = createEngine(assets)
    val (save, _) = makeSave(assets.clubs, age = 13, playingAgeGroup = AgeGroup.U16)

    // Turns 14, whose natural age group is U15, but playingAgeGroup is U16.
    val updated = runMonth(engine, save, nextAge = 14, nextIsoDate = "2027-10-01")
    assertEquals(AgeGroup.U16, updated.playingAgeGroup)
    assertEquals(AgeGroup.U16, updated.effectivePlayingAgeGroup)
  }

  @Test
  fun age12DoesNotTriggerPerformancePromotionInvite() {
    val assets = loadAssets()
    val engine = createEngine(assets)
    val hotGames = List(8) { AcademyGameEntry(goals = 2, assists = 1, rating = 8.5, ageGroup = AgeGroup.U13) }
    val (save, _) = makeSave(assets.clubs, age = 12, playingAgeGroup = AgeGroup.U13, recentGames = hotGames)

    val updated = runMonth(engine, save, nextAge = 12, nextIsoDate = "2027-10-01")
    assertNull(updated.promotionInviteGroup)
    assertEquals(AgeGroup.U13, updated.playingAgeGroup)
    assertTrue(updated.inbox.messages.isEmpty())
  }

  @Test
  fun outfielderFullPromotionFlowRebuildsStrongerLeagueAndSendsCoachMessages() {
    val assets = loadAssets()
    val engine = createEngine(assets)
    val hotGames = List(8) { AcademyGameEntry(goals = 1, assists = 0, rating = 7.4, ageGroup = AgeGroup.U15) }
    val (save0, club) =
      makeSave(
        clubs = assets.clubs,
        age = 13,
        position = Position.ST,
        playingAgeGroup = AgeGroup.U15,
        recentGames = hotGames,
        coachTrust = 80,
        reputation = 25,
      )
    val oldLeague = save0.leagueSeason!!
    val oldTeammatesAvg = oldLeague.allPlayers.filter { !it.isUser && it.teamId == club.id }.map { it.strength }.average()
    val oldOpponentsAvg = oldLeague.allPlayers.filter { it.teamId != club.id }.map { it.strength }.average()

    // Month 1: training invite
    val m1 = runMonth(engine, save0, nextIsoDate = "2027-10-01", monthBeforeNumber = 9)
    assertEquals(AgeGroup.U16, m1.promotionInviteGroup)
    assertEquals(0, m1.promotionQualifyingMonths)
    assertEquals(AgeGroup.U15, m1.playingAgeGroup)
    assertEquals(1, m1.inbox.messages.size)
    assertEquals(InboxCategory.COACH, m1.inbox.messages.first().category)
    assertTrue(m1.inbox.messages.first().title.contains("U16"))
    assertTrue(m1.inbox.messages.first().title.contains("invite", ignoreCase = true))

    // Month 2: 1 month sustained -> trial update
    val m2 = runMonth(engine, m1, nextIsoDate = "2027-11-01", monthBeforeNumber = 10)
    assertEquals(AgeGroup.U16, m2.promotionInviteGroup)
    assertEquals(1, m2.promotionQualifyingMonths)
    assertEquals(AgeGroup.U15, m2.playingAgeGroup)
    assertEquals(2, m2.inbox.messages.size)
    assertTrue(m2.inbox.messages.first().title.contains("update", ignoreCase = true))

    // Month 3: 2nd month sustained -> promoted to U16 with new coach & stronger league
    val m3 = runMonth(engine, m2, nextIsoDate = "2027-12-01", monthBeforeNumber = 11)
    assertEquals(AgeGroup.U16, m3.playingAgeGroup)
    assertEquals(AgeGroup.U16, m3.lastClubAgeGroup)
    assertNull(m3.promotionInviteGroup)
    assertEquals(0, m3.promotionQualifyingMonths)
    assertTrue(m3.recentAcademyGames.isEmpty())
    assertEquals(Stage7Engine.newCoachTrust(25), m3.coachTrust)
    assertEquals(3, m3.inbox.messages.size)
    assertTrue(m3.inbox.messages.first().title.contains("Moved up to U16"))

    val newLeague = m3.leagueSeason!!
    assertEquals(AgeGroup.U16, newLeague.ageGroup)
    val newTeammatesAvg = newLeague.allPlayers.filter { !it.isUser && it.teamId == club.id }.map { it.strength }.average()
    val newOpponentsAvg = newLeague.allPlayers.filter { it.teamId != club.id }.map { it.strength }.average()
    assertTrue("Expected stronger teammates ($newTeammatesAvg > $oldTeammatesAvg)", newTeammatesAvg > oldTeammatesAvg)
    assertTrue("Expected stronger opponents ($newOpponentsAvg > $oldOpponentsAvg)", newOpponentsAvg > oldOpponentsAvg)
  }

  @Test
  fun defendersAndKeepersQualifyByRatingThreshold() {
    val assets = loadAssets()
    val engine = createEngine(assets)

    val belowThreshold = List(8) { AcademyGameEntry(goals = 0, assists = 0, rating = 7.4, ageGroup = AgeGroup.U15) }
    val (cbLow, _) = makeSave(assets.clubs, age = 13, position = Position.CB, playingAgeGroup = AgeGroup.U15, recentGames = belowThreshold)
    val lowRes = runMonth(engine, cbLow, nextIsoDate = "2027-10-01")
    assertNull(lowRes.promotionInviteGroup)

    val atThreshold = List(8) { AcademyGameEntry(goals = 0, assists = 0, rating = 7.5, ageGroup = AgeGroup.U15) }
    val (gkHigh, _) = makeSave(assets.clubs, age = 13, position = Position.GK, playingAgeGroup = AgeGroup.U15, recentGames = atThreshold)
    val highRes = runMonth(engine, gkHigh, nextIsoDate = "2027-10-01")
    assertEquals(AgeGroup.U16, highRes.promotionInviteGroup)
    assertEquals(1, highRes.inbox.messages.size)
  }

  @Test
  fun dipInFormPausesActiveInviteAndSendsInboxMessage() {
    val assets = loadAssets()
    val engine = createEngine(assets)
    val coldGames = List(8) { AcademyGameEntry(goals = 0, assists = 0, rating = 6.5, ageGroup = AgeGroup.U15) }
    val (save, _) =
      makeSave(
        clubs = assets.clubs,
        age = 13,
        position = Position.ST,
        playingAgeGroup = AgeGroup.U15,
        recentGames = coldGames,
        promotionInviteGroup = AgeGroup.U16,
        promotionQualifyingMonths = 1,
      )

    val updated = runMonth(engine, save, nextIsoDate = "2027-10-01")
    assertNull(updated.promotionInviteGroup)
    assertEquals(0, updated.promotionQualifyingMonths)
    assertEquals(1, updated.inbox.messages.size)
    assertTrue(updated.inbox.messages.first().title.contains("paused", ignoreCase = true))
  }

  @Test
  fun poorFormUpAGroupSendsPlayerBackNeverBelowNaturalAgeGroup() {
    val assets = loadAssets()
    val engine = createEngine(assets)

    // Exactly 6.5 over 8 games holds the spot in the higher group (Prompt 4).
    val borderlineGames = List(8) { AcademyGameEntry(goals = 0, assists = 0, rating = 6.5, ageGroup = AgeGroup.U16) }
    val (borderlineSave, _) =
      makeSave(
        clubs = assets.clubs,
        age = 13,
        position = Position.ST,
        playingAgeGroup = AgeGroup.U16,
        recentGames = borderlineGames,
        coachTrust = 75,
        reputation = 20,
      )
    val stayedBorderline = runMonth(engine, borderlineSave, nextIsoDate = "2027-10-01")
    assertEquals(AgeGroup.U16, stayedBorderline.playingAgeGroup)

    // 6.4 over 8 games sends the player back down one group (Prompt 4 raised from 6.0 to 6.5).
    val poorGames = List(8) { AcademyGameEntry(goals = 0, assists = 0, rating = 6.4, ageGroup = AgeGroup.U16) }
    val (save, _) =
      makeSave(
        clubs = assets.clubs,
        age = 13,
        position = Position.ST,
        playingAgeGroup = AgeGroup.U16,
        recentGames = poorGames,
        coachTrust = 75,
        reputation = 20,
      )

    val demoted = runMonth(engine, save, nextIsoDate = "2027-10-01")
    assertEquals(AgeGroup.U15, demoted.playingAgeGroup)
    assertEquals(AgeGroup.U15, demoted.leagueSeason?.ageGroup)
    assertTrue(demoted.recentAcademyGames.isEmpty())
    assertEquals(Stage7Engine.newCoachTrust(20), demoted.coachTrust)
    assertEquals(1, demoted.inbox.messages.size)
    assertTrue(demoted.inbox.messages.first().title.contains("Back to U15"))
    assertTrue(demoted.inbox.messages.first().body.contains("6.5"))

    // If now already at natural age group (e.g. age 15 -> U16), bad games do not demote below U16.
    val (saveAtNatural, _) =
      makeSave(
        clubs = assets.clubs,
        age = 15,
        position = Position.ST,
        playingAgeGroup = AgeGroup.U16,
        recentGames = poorGames,
      )
    val stayed = runMonth(engine, saveAtNatural, nextIsoDate = "2027-10-01")
    assertEquals(AgeGroup.U16, stayed.playingAgeGroup)
  }

  @Test
  fun releaseAt20WithoutProContractStaysAndWithProContractIsRetained() {
    val assets = loadAssets()
    val engine = createEngine(assets)

    val (noPro, club) = makeSave(assets.clubs, age = 19, playingAgeGroup = AgeGroup.U21)
    val released = runMonth(engine, noPro, nextAge = 20, nextIsoDate = "2027-10-01")
    assertNull(released.clubId)

    val proSummary =
      ContractSummary(
        clubId = club.id,
        clubName = club.name,
        nationId = club.nationId,
        tier = club.tier,
        monthlyWage = 5000L,
        signedAge = 18,
        signedDate = "2025-08-01",
        totalMatchesPlayed = 30,
        totalTrophiesWon = 1,
        bestRating = 8.8,
        reputation = 40,
        finalSchool = 70,
        finalHappiness = 80,
      )
    val (withPro, _) = makeSave(assets.clubs, age = 19, playingAgeGroup = AgeGroup.U21, signedProContract = proSummary)
    val kept = runMonth(engine, withPro, nextAge = 20, nextIsoDate = "2027-10-01")
    assertEquals(club.id, kept.clubId)
    assertEquals(AgeGroup.U21, kept.playingAgeGroup)
  }

  @Test
  fun oldSaveJsonWithoutNewAgeGroupFieldsDeserializesSafely() {
    val assets = loadAssets()
    val (save, _) = makeSave(assets.clubs, age = 13, playingAgeGroup = null)
    val dto = SaveGameDto.fromDomain(save)
    val saveAdapter = moshi.adapter(SaveGameDto::class.java)
    val rawJson = saveAdapter.toJson(dto)
    // Strip the 4 new SaveGame fields to mimic an old save.
    val stripped =
      rawJson
        .replace(Regex(""""playingAgeGroup":[^,}]+,?"""), "")
        .replace(Regex(""""recentAcademyGames":\[[^\]]*\],?"""), "")
        .replace(Regex(""""promotionInviteGroup":[^,}]+,?"""), "")
        .replace(Regex(""""promotionQualifyingMonths":[0-9]+,?"""), "")
        .replace(Regex(""",(?=[}\]])"""), "")

    val loaded = saveAdapter.fromJson(stripped)?.toDomain()
    assertNotNull(loaded)
    assertNull(loaded!!.playingAgeGroup)
    assertTrue(loaded.recentAcademyGames.isEmpty())
    assertNull(loaded.promotionInviteGroup)
    assertEquals(0, loaded.promotionQualifyingMonths)
    assertEquals(AgeGroup.U15, loaded.effectivePlayingAgeGroup)

    // LeagueSeasonRecord without ageGroup
    val leagueAdapter = moshi.adapter(LeagueSeasonRecord::class.java)
    val leagueJson = leagueAdapter.toJson(save.leagueSeason!!)
    val strippedLeague =
      leagueJson
        .replace(Regex(""""ageGroup":[^,}]+,?"""), "")
        .replace(Regex(""",(?=[}\]])"""), "")
    val loadedLeague = leagueAdapter.fromJson(strippedLeague)
    assertNotNull(loadedLeague)
    assertNull(loadedLeague!!.ageGroup)
  }
}
