package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AssetArchetypeRepository
import com.example.data.AssetClubRepository
import com.example.data.AssetNationRepository
import com.example.data.JsonFileSaveRepository
import com.example.data.json.MigrationResult
import com.example.data.json.MigrationV8ToV9
import com.example.data.json.SaveMigrator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.ClubTier
import com.example.domain.model.NameValidationResult
import com.example.domain.model.PlayerNameValidator
import com.example.domain.repository.SaveLoadResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Prompt9And10Test {

  @get:Rule val tempDir = TemporaryFolder()

  @Test
  fun `all 12 nations have flag emoji and displayWithFlag includes flag`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nations = AssetNationRepository(context.assets).getNations()
    assertEquals(12, nations.size)
    nations.forEach { nation ->
      assertTrue("Missing flag for ${nation.id}", nation.flagEmoji.isNotBlank())
      assertEquals("${nation.flagEmoji} ${nation.name}", nation.displayWithFlag)
    }
  }

  @Test
  fun `new nations have exact clubs in 2A 2B 2C order`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val clubs = AssetClubRepository(context.assets).getClubs()

    val expected =
      mapOf(
        "portugal" to listOf("Mar Alto", "Sete Colinas", "Vale Verde", "Ribeira", "Pedra FC", "Faro Norte"),
        "netherlands" to listOf("Havenstad", "De Molen", "Oosterveld", "Waterkant", "Dijkzicht", "VV Linde"),
        "nigeria" to listOf("Lagoon City", "Niger Stars", "Plateau United", "Coal City", "Palm Rovers", "Unity Boys"),
        "ghana" to listOf("Gold Coast FC", "Ashanti Lions", "Volta Waves", "Northern Stars", "Cocoa Town", "Harbour Youth"),
      )

    expected.forEach { (nationId, expectedNames) ->
      val nationClubs = clubs.filter { it.nationId == nationId }
      assertEquals(expectedNames, nationClubs.map { it.name })
      assertEquals(
        listOf(ClubTier.A, ClubTier.A, ClubTier.B, ClubTier.B, ClubTier.C, ClubTier.C),
        nationClubs.map { it.tier },
      )
    }
  }

  @Test
  fun `new neighbour rules are symmetrical and south africa stays empty`() {
    assertTrue("spain" in Stage7Engine.neighboursFor("portugal"))
    assertTrue("portugal" in Stage7Engine.neighboursFor("spain"))

    val nlNeighbours = Stage7Engine.neighboursFor("netherlands")
    assertTrue("england" in nlNeighbours)
    assertTrue("germany" in nlNeighbours)
    assertTrue("france" in nlNeighbours)
    assertTrue("netherlands" in Stage7Engine.neighboursFor("england"))
    assertTrue("netherlands" in Stage7Engine.neighboursFor("germany"))
    assertTrue("netherlands" in Stage7Engine.neighboursFor("france"))

    assertEquals(setOf("ghana"), Stage7Engine.neighboursFor("nigeria").toSet())
    assertEquals(setOf("nigeria"), Stage7Engine.neighboursFor("ghana").toSet())

    assertTrue(Stage7Engine.neighboursFor("south_africa").isEmpty())
  }

  @Test
  fun `all 29 archetypes have non-blank description containing Boosts`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()
    assertEquals(29, archetypes.size)
    archetypes.forEach { archetype ->
      assertTrue("Missing description on ${archetype.id}", archetype.description.isNotBlank())
      assertTrue(
        "Description on ${archetype.id} missing Boosts: ${archetype.description}",
        archetype.description.contains("Boosts "),
      )
    }
    val targetMan = archetypes.first { it.id == "st_target_man" }
    assertEquals(
      "A strong striker who wins headers and holds up the ball. Boosts heading, strength, jumping and first touch.",
      targetMan.description,
    )
  }

  @Test
  fun `first and last name validator enforces 1 to 20 chars and allowed characters`() {
    assertTrue(PlayerNameValidator.validatePart("") is NameValidationResult.TooShort)
    assertTrue(PlayerNameValidator.validatePart("   ") is NameValidationResult.TooShort)
    assertEquals(NameValidationResult.Valid("J"), PlayerNameValidator.validatePart("J"))
    assertEquals(NameValidationResult.Valid("a".repeat(20)), PlayerNameValidator.validatePart("a".repeat(20)))
    assertTrue(PlayerNameValidator.validatePart("a".repeat(21)) is NameValidationResult.TooLong)
    assertTrue(PlayerNameValidator.validatePart("Alex9") is NameValidationResult.InvalidCharacters)
    assertTrue(PlayerNameValidator.validatePart("--") is NameValidationResult.MissingLetter)
    assertEquals(NameValidationResult.Valid("O'Connor-Silva"), PlayerNameValidator.validatePart(" O'Connor-Silva "))
  }

  @Test
  fun `v8 to v9 migration splits two-part multi-word and single names`() {
    val migrator = SaveMigrator(targetVersion = 9, steps = listOf(MigrationV8ToV9))

    fun legacyV8(name: String): String =
      """{"schemaVersion":8,"savedAtIso":"2027-01-01T00:00:00Z","player":{"name":"$name","age":14}}"""

    val twoPart = (migrator.migrateToLatest(legacyV8("Liam Carter")) as MigrationResult.Ready).json
    assertTrue(twoPart.contains("\"schemaVersion\":9"))
    assertTrue(twoPart.contains("\"firstName\":\"Liam\""))
    assertTrue(twoPart.contains("\"lastName\":\"Carter\""))

    val multiWord = (migrator.migrateToLatest(legacyV8("Jean Luc Picard")) as MigrationResult.Ready).json
    assertTrue(multiWord.contains("\"firstName\":\"Jean\""))
    assertTrue(multiWord.contains("\"lastName\":\"Luc Picard\""))

    val singleName = (migrator.migrateToLatest(legacyV8("Mbappe")) as MigrationResult.Ready).json
    assertTrue(singleName.contains("\"firstName\":\"Mbappe\""))
    assertTrue(singleName.contains("\"lastName\":\"\""))
  }

  @Test
  fun `legacy v8 save file loads through repository as v9 with split names`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v8Json =
      """
      {
        "schemaVersion": 8,
        "savedAtIso": "2027-06-01T10:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": {
          "slots": [
            {"type":"REST"},{"type":"REST"},{"type":"REST"},{"type":"REST"},
            {"type":"REST"},{"type":"REST"},{"type":"REST"},{"type":"REST"},
            {"type":"REST"},{"type":"REST"},{"type":"REST"},{"type":"REST"},
            {"type":"REST"},{"type":"REST"},{"type":"REST"},{"type":"REST"}
          ],
          "groupIntensities": {},
          "specialisedGroup": null
        },
        "neglectStreaks": {},
        "player": {
          "name": "Cristiano Ronaldo Santos",
          "nationalityId": "portugal",
          "position": "ST",
          "archetypeId": "st_complete_forward",
          "specialSkills": [],
          "age": 14,
          "gameDate": "2029-06-01",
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
          "school": 70,
          "reputation": 10,
          "hiddenScoutVisibility": 10,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "HIGH",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v8Json)

    val loaded = repo.loadSave()
    assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
    val save = (loaded as SaveLoadResult.Valid).save
    assertEquals(com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals("Cristiano", save.player.firstName)
    assertEquals("Ronaldo Santos", save.player.lastName)
    assertEquals("Cristiano Ronaldo Santos", save.player.name)
  }
}
