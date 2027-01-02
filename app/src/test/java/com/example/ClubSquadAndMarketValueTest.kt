package com.example

import com.example.data.JsonFileSaveRepository
import com.example.domain.repository.SaveLoadResult
import com.example.data.json.defaultSaveMigrator
import com.example.domain.logic.ClubSquadEngine
import com.example.domain.logic.Currency
import com.example.domain.logic.MarketValueEngine
import com.example.domain.logic.PlayerGenerator
import com.example.domain.logic.SquadBuilder
import com.example.domain.model.AcademyLeague
import com.example.domain.model.AcademyTier
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.MARKET_VALUE_MAX_EURO
import com.example.domain.model.MARKET_VALUE_MIN_EURO
import com.example.domain.model.MAX_MARKET_VALUE_HISTORY
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.ShopItemId
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SquadLevel
import com.example.domain.model.valueOf
import java.nio.file.Files
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubSquadAndMarketValueTest {

  private fun attrsOf(v: Int): PlayerAttributes {
    val av = AttributeValue(v, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(av, av, av, av),
      passingAndSetPieces = PassingAndSetPiecesAttributes(av, av, av, av, av, av),
      attacking = AttackingAttributes(av, av),
      defending = DefendingAttributes(av, av, av, av),
      speed = SpeedAttributes(av, av, av, av),
      powerAndFitness = PowerAndFitnessAttributes(av, av, av, av),
      mentality = MentalityAttributes(av, av, av, av, av, av, av, av),
      goalkeeping = null,
    )
  }

  private fun sampleSave(
    age: Int = 14,
    clubId: String = "eng_top_fc",
    dateIso: String = "2027-01-01",
    tier: AcademyTier = AcademyTier.HIGH,
  ): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-01-01T00:00:00Z",
      player =
        Player(
          firstName = "Alex",
          lastName = "Smith",
          nationalityId = "england",
          hometown = "London",
          position = Position.ST,
          archetypeId = "poacher",
          specialSkills = emptyList(),
          age = age,
          gameDate = dateIso,
          attributes = attrsOf(10),
          hiddenGrowthRate = 1.0,
          energy = 90,
          happiness = 75,
          school = 75,
          reputation = 20,
          hiddenScoutVisibility = 10,
          money = PlayerGenerator.startingMoneyFor(FamilyWealth.COMFORTABLE),
          familyWealth = FamilyWealth.COMFORTABLE,
          academyTier = tier,
        ),
      clubId = clubId,
      lastClubAgeGroup = AgeGroup.forAge(age),
      playingAgeGroup = AgeGroup.forAge(age),
      wheelAccepted = true,
      clubWheelCompleted = true,
    )

  private val topClub = ClubDefinition("eng_top_fc", "North London FC", "england", ClubTier.A)
  private val otherClub = ClubDefinition("esp_other_fc", "Madrid CF", "spain", ClubTier.B)

  @Test
  fun marketValueFormula_matchesUserCalibrationAndBounds() {
    // User check: age 24, keyAvg 17, top club (A), average form (7.0), no bonus stats -> ~€167m.
    val avgValue =
      MarketValueEngine.calculate(
        keyAvg = 17.0,
        age = 24,
        level = SquadLevel.FIRST_TEAM,
        club = topClub,
        position = Position.ST,
        stats = ClubPlayerStats(appearances = 10, goals = 0, assists = 0, ratingSum = 70.0),
      )
    assertEquals(167_000_000L, avgValue)

    // Great form passes €200m.
    val greatFormValue =
      MarketValueEngine.calculate(
        keyAvg = 17.0,
        age = 24,
        level = SquadLevel.FIRST_TEAM,
        club = topClub,
        position = Position.ST,
        stats = ClubPlayerStats(appearances = 10, goals = 0, assists = 0, ratingSum = 90.0),
      )
    assertTrue("Expected great form > €200m, got $greatFormValue", greatFormValue > 200_000_000L)

    // Floor and ceiling checks.
    val minVal = MarketValueEngine.calculate(1.0, 35, SquadLevel.U13, topClub, Position.CM, ClubPlayerStats())
    assertEquals(MARKET_VALUE_MIN_EURO, minVal)

    val maxVal =
      MarketValueEngine.calculate(
        25.0,
        22,
        SquadLevel.FIRST_TEAM,
        topClub,
        Position.ST,
        ClubPlayerStats(appearances = 20, goals = 40, assists = 20, ratingSum = 190.0),
      )
    assertEquals(MARKET_VALUE_MAX_EURO, maxVal)

    // Rounding steps.
    assertEquals(15_000L, MarketValueEngine.roundValue(13_000.0))
    assertEquals(125_000L, MarketValueEngine.roundValue(120_000.0))
    assertEquals(1_200_000L, MarketValueEngine.roundValue(1_240_000.0))
    assertEquals(12_500_000L, MarketValueEngine.roundValue(12_400_000.0))

    // Currency formatting & rand conversion.
    assertEquals(3L, Currency.randToEuro(50L))
    assertEquals(10L, Currency.randToEuro(200L))
    assertEquals(30L, Currency.randToEuro(600L))
    assertEquals(1L, Currency.randToEuro(15L))
    assertEquals("€167m", Currency.formatMarketValue(167_000_000L))
    assertEquals("€25k", Currency.formatMarketValue(25_000L))
    assertEquals("€8", Currency.formatEuro(ShopItemId.BOOTS_VELDRA_STREET_FOX.price))
    assertEquals("Signed deal at €100/month (+€5).", Currency.rewriteRandTextToEuro("Signed deal at R2,000/month (+R100)."))
  }

  @Test
  fun clubSquadGeneration_allSixLevels_sizesAgesNationalities_noReroll_andReuse() = runTest {
    val initial = sampleSave(age = 14, clubId = topClub.id)
    val generated = ClubSquadEngine.ensureClubSquad(initial, topClub)
    val squad = generated.clubSquad
    assertNotNull(squad)
    squad!!

    assertEquals(6, squad.coaches.size)
    // User is in U15 -> 17 teammates in U15 + 18 in U13/U16/U19/U21 + 25 in PL First Team = 114.
    assertEquals(114, squad.players.size)
    SquadLevel.entries.forEach { level ->
      val expectedCount =
        when (level) {
          SquadLevel.U15 -> 17
          SquadLevel.FIRST_TEAM -> 25
          else -> 18
        }
      assertEquals("Wrong count for $level", expectedCount, squad.playersAt(level).size)
      val maxAllowedAge = if (level == SquadLevel.FIRST_TEAM) 35 else level.maxAge
      squad.playersAt(level).forEach { p ->
        assertTrue("Age ${p.age} out of range for $level", p.age in level.minAge..maxAllowedAge)
        assertTrue("Market value missing for ${p.name}", p.marketValue >= MARKET_VALUE_MIN_EURO)
        assertTrue("Season baseline missing for ${p.name}", p.seasonBaseline.isNotEmpty())
        assertEquals(1, p.marketValueHistory.size)
        if (level == SquadLevel.U13 || level == SquadLevel.U15 || level == SquadLevel.U16) {
          assertEquals("Youth level $level must be 100% domestic", topClub.nationId, p.nationalityId)
        }
        // GK has GK attrs; outfield does not.
        if (p.position == Position.GK) {
          assertNotNull(p.attributes.goalkeeping)
        } else {
          assertNull(p.attributes.goalkeeping)
        }
      }
    }

    // Re-calling ensureClubSquad on the same club NEVER rerolls.
    val secondCall = ClubSquadEngine.ensureClubSquad(generated, topClub)
    assertEquals(squad.players.map { it.name }, secondCall.clubSquad!!.players.map { it.name })
    assertEquals(squad.coaches.map { it.name }, secondCall.clubSquad!!.coaches.map { it.name })

    // SquadBuilder reuses the exact saved coach and teammates for RelationshipsScreen.
    val league = AcademyLeague(topClub.id, 2027, listOf(LeagueTableEntry(topClub.id, topClub.name)))
    val builtSquad = SquadBuilder.build(generated, topClub, league)
    assertEquals(squad.coachAt(SquadLevel.U15)!!.name, builtSquad.coach.name)
    assertEquals(squad.playersAt(SquadLevel.U15).map { it.name }, builtSquad.teammates.map { it.name })

    // Changing clubs discards old squad and generates a new one once.
    val moved = ClubSquadEngine.ensureClubSquad(generated.copy(clubId = otherClub.id), otherClub)
    assertEquals(otherClub.id, moved.clubSquad!!.clubId)
    assertNotEquals(squad.players.first().id, moved.clubSquad!!.players.first().id)

    // No club discards clubSquad.
    val clubless = ClubSquadEngine.ensureClubSquad(moved.copy(clubId = null), null)
    assertNull(clubless.clubSquad)

    // January & July updates append history and cap at 20 entries.
    var evolving = generated
    var year = 2027
    repeat(12) { idx ->
      val month = if (idx % 2 == 0) "07" else "01"
      if (month == "01") year++
      val iso = "$year-$month-01"
      evolving = evolving.copy(player = evolving.player.copy(gameDate = iso))
      evolving = ClubSquadEngine.updateMarketValuesIfDue(evolving, topClub)
      // Repeating in the same window must not duplicate entries.
      val sizeAfter = evolving.marketValueHistory.size
      evolving = ClubSquadEngine.updateMarketValuesIfDue(evolving, topClub)
      assertEquals(sizeAfter, evolving.marketValueHistory.size)
    }
    assertTrue(evolving.marketValueHistory.size <= MAX_MARKET_VALUE_HISTORY)
    assertTrue(evolving.clubSquad!!.players.all { it.marketValueHistory.size <= MAX_MARKET_VALUE_HISTORY })

    // Verify full save/reload persistence via JsonFileSaveRepository.
    val tempDir = Files.createTempDirectory("squad_save_test").toFile()
    val repo = JsonFileSaveRepository(tempDir)
    repo.writeSave(evolving)
    val loaded = repo.loadSave()
    assertTrue("Expected Valid save load, got $loaded", loaded is SaveLoadResult.Valid)
    val loadedSave = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedSave.schemaVersion)
    assertEquals(evolving.clubSquad!!.players.size, loadedSave.clubSquad!!.players.size)
    assertEquals(evolving.marketValue, loadedSave.marketValue)
    assertEquals(evolving.marketValueHistory.size, loadedSave.marketValueHistory.size)
    tempDir.deleteRecursively()
  }

  @Test
  fun migrationV20ToV21_convertsRandFieldsAndMessagesToEuros() {
    val v20Json =
      """
      {
        "schemaVersion": 20,
        "savedAtIso": "2027-01-01T00:00:00Z",
        "player": {
          "firstName": "Alex",
          "lastName": "Smith",
          "nationalityId": "england",
          "hometown": "London",
          "position": "ST",
          "archetypeId": "poacher",
          "specialSkills": [],
          "age": 15,
          "gameDate": "2027-01-01",
          "money": 600,
          "familyWealth": "WEALTHY",
          "academyTier": "HIGH",
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 10,
          "hiddenGrowthRate": 1.0,
          "hiddenScoutVisibility": 10,
          "injuries": [],
          "attributes": {}
        },
        "lastMonthReport": {
          "moneyDelta": 300,
          "allowanceEarned": 250,
          "jobEarned": 50
        },
        "tournamentHistory": [
          { "id": "t1", "entryFee": 100, "prize": 300 }
        ],
        "inbox": {
          "messages": [
            { "id": "m1", "sponsorMonthlyPay": 2000, "body": "Paid deal: R2,000/month (+R100 bonus)." }
          ]
        },
        "notices": ["Sponsor deal paid R2000."]
      }
      """.trimIndent()

    val migrated = defaultSaveMigrator().migrateToLatest(v20Json)
    assertTrue(migrated is com.example.data.json.MigrationResult.Ready)
    val json = (migrated as com.example.data.json.MigrationResult.Ready).json
    assertTrue(json.contains("\"schemaVersion\":24"))
    assertTrue(json.contains("\"money\":30"))
    assertTrue(json.contains("\"moneyDelta\":15"))
    assertTrue(json.contains("\"allowanceEarned\":13"))
    assertTrue(json.contains("\"jobEarned\":3"))
    assertTrue(json.contains("\"entryFee\":5"))
    assertTrue(json.contains("\"prize\":15"))
    assertTrue(json.contains("\"sponsorMonthlyPay\":100"))
    assertTrue(json.contains("€100/month (+€5 bonus)."))
    assertTrue(json.contains("Sponsor deal paid €100."))
    assertTrue(json.contains("\"clubSquad\":null"))
    assertTrue(json.contains("\"marketValue\":0"))
  }
}
