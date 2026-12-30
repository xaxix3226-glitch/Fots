package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.NationDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.defaultSaveMigrator
import com.example.domain.logic.ClubWheel
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.NationHometowns
import com.example.domain.model.Player
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.repository.SaveLoadResult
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Prompt11Test {

  private val moshi: Moshi = Moshi.Builder().build()

  private fun readAsset(name: String): String {
    val path = File("src/main/assets/$name")
    val resolved = if (path.exists()) path else File("app/src/main/assets/$name")
    return resolved.readText()
  }

  private fun loadNations(): List<NationDto> {
    val type = Types.newParameterizedType(List::class.java, NationDto::class.java)
    return moshi.adapter<List<NationDto>>(type).fromJson(readAsset("nations.json"))!!
  }

  private fun loadClubs(): List<ClubDefinition> {
    val type = Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java)
    return moshi.adapter<List<ClubDefinitionDto>>(type).fromJson(readAsset("clubs.json"))!!
      .map { it.toDomain() }
  }

  private fun loadStage7Engine(): Stage7Engine {
    val archType = Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
    val skillType = Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
    val archetypes = moshi.adapter<List<ArchetypeDto>>(archType).fromJson(readAsset("archetypes.json"))!!.map { it.toDomain() }
    val skills = moshi.adapter<List<SpecialSkillDto>>(skillType).fromJson(readAsset("special_skills.json"))!!.map { it.toDomain() }
    return Stage7Engine(loadClubs(), archetypes, skills)
  }

  @Test
  fun `nations json hometowns match canonical NationHometowns for all 12 nations`() {
    val nations = loadNations()
    assertEquals(12, nations.size)
    nations.forEach { dto ->
      val expected = NationHometowns.forNation(dto.id)
      assertTrue("Missing hometowns for ${dto.id}", expected.isNotEmpty())
      assertEquals("Mismatch for ${dto.id}", expected, dto.hometowns)
    }
    assertEquals(
      listOf("Johannesburg", "Cape Town", "Durban", "Pretoria", "Gqeberha", "Bloemfontein"),
      nations.first { it.id == "south_africa" }.hometowns,
    )
    assertEquals(
      listOf("London", "Manchester", "Liverpool", "Birmingham", "Newcastle", "Leeds"),
      nations.first { it.id == "england" }.hometowns,
    )
  }

  @Test
  fun `english clubs include 20 A, 24 B1, 24 B2 with exact local tags and league one offset`() {
    val clubs = loadClubs()
    val engActive = clubs.filter { !it.legacy && it.nationId == "england" }
    val engHigh = engActive.filter { it.tier == ClubTier.A }
    val engMid1 = engActive.filter { it.tier == ClubTier.B && it.midGroup == 1 }
    val engMid2 = engActive.filter { it.tier == ClubTier.B && it.midGroup == 2 }
    val engC = engActive.filter { it.tier == ClubTier.C }

    assertEquals(20, engHigh.size)
    assertEquals(24, engMid1.size)
    assertEquals(24, engMid2.size)
    assertEquals(2, engC.size)
    assertTrue(engMid2.all { it.effectiveLevelOffset == 1.0 })
    assertTrue(engMid1.all { it.effectiveLevelOffset == 1.5 })
    assertEquals("London", engHigh.first { it.name == "Arsenal" }.localCity)
    assertEquals("Birmingham", engHigh.first { it.name == "Aston Villa" }.localCity)
    assertEquals("Leeds", engHigh.first { it.name == "Leeds United" }.localCity)
    assertEquals("Liverpool", engHigh.first { it.name == "Everton" }.localCity)
    assertEquals("Manchester", engHigh.first { it.name == "Manchester United" }.localCity)
    assertEquals("Newcastle", engHigh.first { it.name == "Sunderland" }.localCity)
    assertNull(engHigh.first { it.name == "Bournemouth" }.localCity)
    assertEquals("London", engMid2.first { it.name == "AFC Wimbledon" }.localCity)
    assertEquals("Manchester", engMid2.first { it.name == "Wigan Athletic" }.localCity)
    assertEquals("Leeds", engMid2.first { it.name == "Huddersfield Town" }.localCity)

    // Other nations have zero localCity tags and zero legacy clubs.
    val others = clubs.filter { it.nationId != "england" }
    assertTrue(others.all { it.localCity == null && !it.legacy })

    // Legacy fictional English clubs remain hidden from active pools but resolvable by ID.
    val legacy = clubs.filter { it.legacy }
    assertEquals(setOf("eng_kingsbridge", "eng_northgate_city", "eng_millford", "eng_ashby_town"), legacy.map { it.id }.toSet())
    val s7 = loadStage7Engine()
    assertEquals("Kingsbridge", s7.getClub("eng_kingsbridge")?.name)
    assertFalse(s7.getActiveClubs().any { it.legacy })
  }

  @Test
  fun `england MID club pool rolls 65 percent group 1 and 35 percent group 2`() {
    val clubs = loadClubs()
    val rng = Random(42)
    val trials = 10_000
    var group1Count = 0
    repeat(trials) {
      val pool = ClubWheel.pickPool(clubs, "england", AcademyTier.MID, rng)
      assertEquals(24, pool.size)
      if (pool.first().midGroup == 1) group1Count++
    }
    val pct = group1Count.toDouble() / trials
    assertTrue("Expected ~0.65 group 1 rate, got $pct", abs(pct - 0.65) < 0.025)
  }

  @Test
  fun `local weighting gives 4x draw and spin weight and pointer math hits winning slice`() {
    val clubs = loadClubs()
    val pool = clubs.filter { !it.legacy && it.nationId == "england" && it.tier == ClubTier.A }
    val rng = Random(123)
    val trials = 8_000
    var localSlots = 0
    var nonLocalSlots = 0
    repeat(trials) {
      val opts = ClubWheel.drawWheelOptions(pool, "London", maxCount = 8, rng = rng)
      assertEquals(8, opts.size)
      assertEquals(8, opts.map { it.clubId }.toSet().size)
      assertTrue(abs(opts.sumOf { it.sweepAngleDeg.toDouble() } - 360.0) < 0.01)
      localSlots += opts.count { it.isLocal }
      nonLocalSlots += opts.count { !it.isLocal }
    }
    // With 6 local (w=4) and 14 non-local (w=1), local clubs appear far more often than uniform 6/20.
    val localShare = localSlots.toDouble() / (localSlots + nonLocalSlots)
    assertTrue("Expected local share noticeably above uniform 0.30, got $localShare", localShare > 0.45)

    // Verify rollWinningClub respects 4:1 slice weights directly.
    val fixedOpts =
      ClubWheel.drawWheelOptions(
        pool = listOf(
          pool.first { it.localCity == "London" },
          pool.first { it.localCity == null },
        ),
        hometown = "London",
        maxCount = 8,
        rng = rng,
      )
    assertEquals(2, fixedOpts.size)
    assertEquals(4, fixedOpts.first { it.isLocal }.weight)
    assertEquals(1, fixedOpts.first { !it.isLocal }.weight)
    var localWins = 0
    repeat(10_000) {
      if (ClubWheel.rollWinningClub(fixedOpts, rng).isLocal) localWins++
    }
    val winShare = localWins / 10_000.0
    assertTrue("Expected ~0.80 local win share, got $winShare", abs(winShare - 0.80) < 0.025)

    // Verify targetRotationFor aligns pointer inside winning slice for every slice.
    for (opt in fixedOpts) {
      val rot = ClubWheel.targetRotationFor(currentRotationDeg = 0f, options = fixedOpts, clubId = opt.clubId, sliceInteriorFraction = 0.5f)
      assertEquals(opt.clubId, ClubWheel.clubAtPointer(rot, fixedOpts).clubId)
    }
  }

  @Test
  fun `home team generator builds valid C-tier club resolved by Stage7Engine`() {
    val s7 = loadStage7Engine()
    val rng = Random(99)
    val seen = mutableSetOf<String>()
    repeat(40) {
      val club = ClubWheel.generateHomeTeamClub("Cape Town", "south_africa", rng)
      assertEquals(ClubTier.C, club.tier)
      assertEquals("south_africa", club.nationId)
      assertEquals("Cape Town", club.localCity)
      assertTrue(club.name.startsWith("Cape Town "))
      seen.add(club.name.removePrefix("Cape Town "))
      val save =
        SaveGame(
          savedAtIso = "2027-01-01T00:00:00Z",
          player = samplePlayer(nationalityId = "south_africa", hometown = "Cape Town", tier = AcademyTier.HOME_TEAM),
          wheelAccepted = true,
          clubWheelCompleted = true,
          clubId = club.id,
          customClub = club,
        )
      assertEquals(club, s7.getClub(save))
    }
    assertEquals(ClubWheel.HOME_TEAM_SUFFIXES.toSet(), seen)
  }

  @Test
  fun `pre-club-wheel save is not backfilled with random club`() {
    val s7 = loadStage7Engine()
    val pendingWheelSave =
      SaveGame(
        savedAtIso = "2027-01-01T00:00:00Z",
        player = samplePlayer(nationalityId = "england", hometown = "London", tier = AcademyTier.HIGH),
        wheelAccepted = true,
        clubWheelCompleted = false,
        clubId = null,
      )
    val after = s7.backfillClubIfNeeded(pendingWheelSave, "2027-01-01T00:00:00Z", Random(7))
    assertNull(after.clubId)
  }

  @Test
  fun `migration v9 to v10 assigns random hometown and preserves old club skipping club wheel`() = runTest {
    val dir = Files.createTempDirectory("p11_mig").toFile()
    val repo = JsonFileSaveRepository(filesDir = dir, migrator = defaultSaveMigrator())
    val v9Json =
      """
      {
        "schemaVersion": 9,
        "savedAtIso": "2027-02-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "clubId": "eng_kingsbridge",
        "player": {
          "firstName": "Harry",
          "lastName": "Kane",
          "nationalityId": "england",
          "position": "ST",
          "archetypeId": "st_complete_forward",
          "specialSkills": [],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":5,"progress":0.0},"dribbling":{"value":5,"progress":0.0},"weakFoot":{"value":5,"progress":0.0},"flair":{"value":5,"progress":0.0}},
            "passingAndSetPieces": {"passing":{"value":5,"progress":0.0},"vision":{"value":5,"progress":0.0},"crossing":{"value":5,"progress":0.0},"corners":{"value":5,"progress":0.0},"freeKicks":{"value":5,"progress":0.0},"penalties":{"value":5,"progress":0.0}},
            "attacking": {"shooting":{"value":5,"progress":0.0},"heading":{"value":5,"progress":0.0}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.0},"positioning":{"value":5,"progress":0.0},"anticipation":{"value":5,"progress":0.0}},
            "speed": {"pace":{"value":5,"progress":0.0},"acceleration":{"value":5,"progress":0.0},"agility":{"value":5,"progress":0.0},"balance":{"value":5,"progress":0.0}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.0},"stamina":{"value":5,"progress":0.0},"jumping":{"value":5,"progress":0.0},"naturalFitness":{"value":5,"progress":0.0}},
            "mentality": {"composure":{"value":5,"progress":0.0},"concentration":{"value":5,"progress":0.0},"decisions":{"value":5,"progress":0.0},"aggression":{"value":5,"progress":0.0},"workRate":{"value":5,"progress":0.0},"teamwork":{"value":5,"progress":0.0},"determination":{"value":5,"progress":0.0},"leadership":{"value":5,"progress":0.0}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.0,
          "energy": 100,
          "happiness": 70,
          "school": 75,
          "reputation": 10,
          "hiddenScoutVisibility": 10,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "HIGH",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v9Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val save = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(12, save.schemaVersion)
    assertEquals("eng_kingsbridge", save.clubId)
    assertTrue(save.clubWheelCompleted)
    assertTrue(save.player.hometown in NationHometowns.forNation("england"))
    assertNull(save.customClub)
    assertTrue(save.clubWheelOptions.isEmpty())

    // Legacy club still resolves name & tier accurately.
    val s7 = loadStage7Engine()
    assertEquals("Kingsbridge", s7.getClub(save)?.name)
  }

  private fun samplePlayer(nationalityId: String, hometown: String, tier: AcademyTier?): Player {
    val attr = com.example.domain.model.AttributeValue(5, 0.0)
    val attrs =
      com.example.domain.model.PlayerAttributes(
        attacking = com.example.domain.model.AttackingAttributes(attr, attr),
        passingAndSetPieces = com.example.domain.model.PassingAndSetPiecesAttributes(attr, attr, attr, attr, attr, attr),
        ballControl = com.example.domain.model.BallControlAttributes(attr, attr, attr, attr),
        defending = com.example.domain.model.DefendingAttributes(attr, attr, attr, attr),
        speed = com.example.domain.model.SpeedAttributes(attr, attr, attr, attr),
        powerAndFitness = com.example.domain.model.PowerAndFitnessAttributes(attr, attr, attr, attr),
        mentality = com.example.domain.model.MentalityAttributes(attr, attr, attr, attr, attr, attr, attr, attr),
        goalkeeping = null,
      )
    return Player(
      firstName = "Test",
      lastName = "Player",
      nationalityId = nationalityId,
      hometown = hometown,
      position = Position.ST,
      archetypeId = "st_complete_forward",
      specialSkills = emptyList(),
      attributes = attrs,
      hiddenGrowthRate = 1.0,
      energy = 100,
      happiness = 70,
      school = 75,
      reputation = 10,
      hiddenScoutVisibility = 10,
      money = 200,
      familyWealth = com.example.domain.model.FamilyWealth.COMFORTABLE,
      academyTier = tier,
    )
  }
}
