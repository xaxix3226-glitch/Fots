package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.MigrationResult
import com.example.data.json.SaveMigrationStep
import com.example.data.json.SaveMigrator
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DomainAndSaveTest {

  @get:Rule
  val tempDir = TemporaryFolder()

  private fun baseAttributes(goalkeeping: GoalkeeperAttributes? = null): PlayerAttributes =
    PlayerAttributes(
      ballControl =
        BallControlAttributes(
          firstTouch = AttributeValue(8, 0.25),
          dribbling = AttributeValue(7, 0.5),
          weakFoot = AttributeValue(6, 0.0),
          flair = AttributeValue(9, 0.99),
        ),
      passingAndSetPieces =
        PassingAndSetPiecesAttributes(
          passing = AttributeValue(7, 0.1),
          vision = AttributeValue(6, 0.2),
          crossing = AttributeValue(5, 0.3),
          corners = AttributeValue(4, 0.4),
          freeKicks = AttributeValue(5, 0.5),
          penalties = AttributeValue(6, 0.6),
        ),
      attacking =
        AttackingAttributes(
          shooting = AttributeValue(7, 0.2),
          heading = AttributeValue(6, 0.1),
        ),
      defending =
        DefendingAttributes(
          tackling = AttributeValue(5, 0.0),
          marking = AttributeValue(5, 0.1),
          positioning = AttributeValue(6, 0.3),
          anticipation = AttributeValue(7, 0.4),
        ),
      speed =
        SpeedAttributes(
          pace = AttributeValue(9, 0.2),
          acceleration = AttributeValue(9, 0.4),
          agility = AttributeValue(8, 0.6),
          balance = AttributeValue(7, 0.1),
        ),
      powerAndFitness =
        PowerAndFitnessAttributes(
          strength = AttributeValue(5, 0.2),
          stamina = AttributeValue(8, 0.7),
          jumping = AttributeValue(6, 0.3),
          naturalFitness = AttributeValue(10, 0.0),
        ),
      mentality =
        MentalityAttributes(
          composure = AttributeValue(6, 0.1),
          concentration = AttributeValue(6, 0.2),
          decisions = AttributeValue(7, 0.3),
          aggression = AttributeValue(5, 0.4),
          workRate = AttributeValue(9, 0.5),
          teamwork = AttributeValue(8, 0.6),
          determination = AttributeValue(11, 0.7),
          leadership = AttributeValue(5, 0.8),
        ),
      goalkeeping = goalkeeping,
    )

  private fun gkAttrs(): GoalkeeperAttributes =
    GoalkeeperAttributes(
      handling = AttributeValue(8, 0.2),
      reflexes = AttributeValue(9, 0.5),
      oneOnOnes = AttributeValue(7, 0.1),
      distribution = AttributeValue(6, 0.9),
    )

  private fun sampleOutfieldPlayer(): Player =
    Player(
      firstName = "Sipho",
      lastName = "Dlamini",
      nationalityId = "south_africa",
      position = Position.CM,
      archetypeId = "cm_playmaker",
      specialSkills = emptyList(),
      attributes = baseAttributes(goalkeeping = null),
      hiddenGrowthRate = 1.02,
      energy = 100,
      happiness = 70,
      school = 70,
      reputation = 0,
      hiddenScoutVisibility = 0,
      money = 200L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = null,
      injuries = emptyList(),
    )

  @Test
  fun `missing save returns NoSave`() = runTest {
    val repo = JsonFileSaveRepository(filesDir = tempDir.newFolder())
    assertEquals(SaveLoadResult.NoSave, repo.loadSave())
  }

  @Test
  fun `outfield player save v4 round trips cleanly with wheel flags`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val save =
      SaveGame(
        savedAtIso = "2027-01-01T08:00:00Z",
        player = sampleOutfieldPlayer(),
        rerollUsed = false,
        revealCompleted = false,
        respinUsed = false,
        wheelAccepted = false,
      )

    val writeResult = repo.writeSave(save)
    assertTrue(writeResult is SaveWriteResult.Success)
    assertNull((writeResult as SaveWriteResult.Success).backupFileName)

    val loaded = repo.loadSave()
    assertTrue(loaded is SaveLoadResult.Valid)
    val loadedSave = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedSave.schemaVersion)
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, loadedSave.schemaVersion)
    assertEquals(save, loadedSave)
    assertFalse(loadedSave.rerollUsed)
    assertFalse(loadedSave.revealCompleted)
    assertFalse(loadedSave.respinUsed)
    assertFalse(loadedSave.wheelAccepted)
    assertNull(loadedSave.player.attributes.goalkeeping)
    assertNull(loadedSave.player.academyTier)
  }

  @Test
  fun `goalkeeper player with injury and academy tier round trips cleanly`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val player =
      sampleOutfieldPlayer().copy(
        position = Position.GK,
        archetypeId = "gk_shot_stopper",
        attributes = baseAttributes(goalkeeping = gkAttrs()),
        academyTier = AcademyTier.HOME_TEAM,
        injuries = listOf(Injury("inj_1", "Sprained Ankle", InjurySeverity.MINOR, 10, 0)),
      )
    val save =
      SaveGame(
        savedAtIso = "2027-01-12T10:00:00Z",
        player = player,
        rerollUsed = true,
        revealCompleted = true,
        respinUsed = true,
        wheelAccepted = true,
      )

    assertTrue(repo.writeSave(save) is SaveWriteResult.Success)
    val loaded = repo.loadSave() as SaveLoadResult.Valid
    assertEquals(save, loaded.save)
  }

  @Test
  fun `v1 save migrates automatically through v2 v3 v4 to v5`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v1Json =
      """
      {
        "schemaVersion": 1,
        "savedAtIso": "2027-01-01T08:00:00Z",
        "player": {
          "name": "Sipho Dlamini",
          "nationalityId": "south_africa",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": ["natural_finisher", "aerial_predator", "visionary"],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.25},"dribbling":{"value":7,"progress":0.5},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":9,"progress":0.99}},
            "passingAndSetPieces": {"passing":{"value":7,"progress":0.1},"vision":{"value":6,"progress":0.2},"crossing":{"value":5,"progress":0.3},"corners":{"value":4,"progress":0.4},"freeKicks":{"value":5,"progress":0.5},"penalties":{"value":6,"progress":0.6}},
            "attacking": {"shooting":{"value":7,"progress":0.2},"heading":{"value":6,"progress":0.1}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.1},"positioning":{"value":6,"progress":0.3},"anticipation":{"value":7,"progress":0.4}},
            "speed": {"pace":{"value":9,"progress":0.2},"acceleration":{"value":9,"progress":0.4},"agility":{"value":8,"progress":0.6},"balance":{"value":7,"progress":0.1}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.2},"stamina":{"value":8,"progress":0.7},"jumping":{"value":6,"progress":0.3},"naturalFitness":{"value":10,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.1},"concentration":{"value":6,"progress":0.2},"decisions":{"value":7,"progress":0.3},"aggression":{"value":5,"progress":0.4},"workRate":{"value":9,"progress":0.5},"teamwork":{"value":8,"progress":0.6},"determination":{"value":11,"progress":0.7},"leadership":{"value":5,"progress":0.8}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.02,
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 0,
          "hiddenScoutVisibility": 0,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": null,
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v1Json)

    val loaded = repo.loadSave()
    assertTrue("Expected migrated v7 save, got $loaded", loaded is SaveLoadResult.Valid)
    val save = (loaded as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertFalse(save.rerollUsed)
    assertTrue(save.revealCompleted)
    assertFalse(save.respinUsed)
    assertFalse(save.wheelAccepted)
    assertEquals(16, save.trainingPlan.restSlotCount())
    assertNull(save.lastMonthReport)
    assertFalse(save.showingMonthReport)
    assertEquals(listOf("clinical", "sky_king", "visionary"), save.player.specialSkills)
    assertEquals(baseAttributes(goalkeeping = null), save.player.attributes)
  }

  @Test
  fun `v3 save with assigned academyTier migrates to v4 with wheelAccepted true`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v3Json =
      """
      {
        "schemaVersion": 3,
        "savedAtIso": "2027-01-01T08:00:00Z",
        "rerollUsed": true,
        "revealCompleted": true,
        "player": {
          "name": "Sipho Dlamini",
          "nationalityId": "south_africa",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": ["clinical"],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.25},"dribbling":{"value":7,"progress":0.5},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":9,"progress":0.99}},
            "passingAndSetPieces": {"passing":{"value":7,"progress":0.1},"vision":{"value":6,"progress":0.2},"crossing":{"value":5,"progress":0.3},"corners":{"value":4,"progress":0.4},"freeKicks":{"value":5,"progress":0.5},"penalties":{"value":6,"progress":0.6}},
            "attacking": {"shooting":{"value":7,"progress":0.2},"heading":{"value":6,"progress":0.1}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.1},"positioning":{"value":6,"progress":0.3},"anticipation":{"value":7,"progress":0.4}},
            "speed": {"pace":{"value":9,"progress":0.2},"acceleration":{"value":9,"progress":0.4},"agility":{"value":8,"progress":0.6},"balance":{"value":7,"progress":0.1}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.2},"stamina":{"value":8,"progress":0.7},"jumping":{"value":6,"progress":0.3},"naturalFitness":{"value":10,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.1},"concentration":{"value":6,"progress":0.2},"decisions":{"value":7,"progress":0.3},"aggression":{"value":5,"progress":0.4},"workRate":{"value":9,"progress":0.5},"teamwork":{"value":8,"progress":0.6},"determination":{"value":11,"progress":0.7},"leadership":{"value":5,"progress":0.8}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.02,
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 0,
          "hiddenScoutVisibility": 0,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v3Json)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    val save = loaded.save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(AcademyTier.MID, save.player.academyTier)
    assertFalse(save.respinUsed)
    assertTrue(save.wheelAccepted)
    assertEquals(16, save.trainingPlan.restSlotCount())
    assertFalse(save.showingMonthReport)
  }

  @Test
  fun `v4 save migrates cleanly to v5 preserving wheel flags`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v4Json =
      """
      {
        "schemaVersion": 4,
        "savedAtIso": "2027-01-01T08:00:00Z",
        "rerollUsed": true,
        "revealCompleted": true,
        "respinUsed": true,
        "wheelAccepted": true,
        "player": {
          "name": "Sipho Dlamini",
          "nationalityId": "south_africa",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": ["clinical"],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.25},"dribbling":{"value":7,"progress":0.5},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":9,"progress":0.99}},
            "passingAndSetPieces": {"passing":{"value":7,"progress":0.1},"vision":{"value":6,"progress":0.2},"crossing":{"value":5,"progress":0.3},"corners":{"value":4,"progress":0.4},"freeKicks":{"value":5,"progress":0.5},"penalties":{"value":6,"progress":0.6}},
            "attacking": {"shooting":{"value":7,"progress":0.2},"heading":{"value":6,"progress":0.1}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.1},"positioning":{"value":6,"progress":0.3},"anticipation":{"value":7,"progress":0.4}},
            "speed": {"pace":{"value":9,"progress":0.2},"acceleration":{"value":9,"progress":0.4},"agility":{"value":8,"progress":0.6},"balance":{"value":7,"progress":0.1}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.2},"stamina":{"value":8,"progress":0.7},"jumping":{"value":6,"progress":0.3},"naturalFitness":{"value":10,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.1},"concentration":{"value":6,"progress":0.2},"decisions":{"value":7,"progress":0.3},"aggression":{"value":5,"progress":0.4},"workRate":{"value":9,"progress":0.5},"teamwork":{"value":8,"progress":0.6},"determination":{"value":11,"progress":0.7},"leadership":{"value":5,"progress":0.8}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.02,
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 0,
          "hiddenScoutVisibility": 0,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "HIGH",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v4Json)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    val save = loaded.save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(AcademyTier.HIGH, save.player.academyTier)
    assertTrue(save.respinUsed)
    assertTrue(save.wheelAccepted)
    assertEquals(16, save.trainingPlan.slots.size)
    assertNull(save.trainingPlan.specialisedGroup)
    assertNull(save.lastMonthReport)
    assertFalse(save.showingMonthReport)
  }

  @Test
  fun `v5 save migrates cleanly to v6 converting legacy training slots`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v5Json =
      """
      {
        "schemaVersion": 5,
        "savedAtIso": "2027-01-01T08:00:00Z",
        "rerollUsed": true,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": {
          "slots": ["ATTACKING", null, "SPEED", null, null, null, null, null, null, null, null, null, null, null, null, null],
          "groupIntensities": {"ATTACKING": "INTENSE"},
          "specialisedGroup": "ATTACKING"
        },
        "neglectStreaks": {"DEFENDING": 2},
        "lastMonthReport": null,
        "showingMonthReport": false,
        "player": {
          "name": "Sipho Dlamini",
          "nationalityId": "south_africa",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": ["clinical"],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.25},"dribbling":{"value":7,"progress":0.5},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":9,"progress":0.99}},
            "passingAndSetPieces": {"passing":{"value":7,"progress":0.1},"vision":{"value":6,"progress":0.2},"crossing":{"value":5,"progress":0.3},"corners":{"value":4,"progress":0.4},"freeKicks":{"value":5,"progress":0.5},"penalties":{"value":6,"progress":0.6}},
            "attacking": {"shooting":{"value":7,"progress":0.2},"heading":{"value":6,"progress":0.1}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.1},"positioning":{"value":6,"progress":0.3},"anticipation":{"value":7,"progress":0.4}},
            "speed": {"pace":{"value":9,"progress":0.2},"acceleration":{"value":9,"progress":0.4},"agility":{"value":8,"progress":0.6},"balance":{"value":7,"progress":0.1}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.2},"stamina":{"value":8,"progress":0.7},"jumping":{"value":6,"progress":0.3},"naturalFitness":{"value":10,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.1},"concentration":{"value":6,"progress":0.2},"decisions":{"value":7,"progress":0.3},"aggression":{"value":5,"progress":0.4},"workRate":{"value":9,"progress":0.5},"teamwork":{"value":8,"progress":0.6},"determination":{"value":11,"progress":0.7},"leadership":{"value":5,"progress":0.8}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.02,
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 0,
          "hiddenScoutVisibility": 0,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "HIGH",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v5Json)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    val save = loaded.save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals(com.example.domain.model.SlotActivityType.TRAIN, save.trainingPlan.slots[0].type)
    assertEquals(com.example.domain.model.AttributeGroup.ATTACKING, save.trainingPlan.slots[0].group)
    assertEquals(com.example.domain.model.SlotActivityType.REST, save.trainingPlan.slots[1].type)
    assertEquals(com.example.domain.model.SlotActivityType.TRAIN, save.trainingPlan.slots[2].type)
    assertEquals(com.example.domain.model.AttributeGroup.SPEED, save.trainingPlan.slots[2].group)
    assertEquals(com.example.domain.model.TrainingIntensity.INTENSE, save.trainingPlan.intensityFor(com.example.domain.model.AttributeGroup.ATTACKING))
    assertEquals(com.example.domain.model.AttributeGroup.ATTACKING, save.trainingPlan.specialisedGroup)
    assertEquals(2, save.neglectStreaks[com.example.domain.model.AttributeGroup.DEFENDING])
    assertTrue(save.recentMatchRatings.isEmpty())
    assertEquals(0, save.daysSinceLastMatch)
    assertFalse(save.tournamentsBlockedBySchool)
    assertFalse(save.bigMomentTimerEnabled)
    assertNull(save.activeJobId)
  }

  @Test
  fun `v6 save migrates cleanly to v7 with default Stage 7 fields`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v6Json =
      """
      {
        "schemaVersion": 6,
        "savedAtIso": "2027-01-01T08:00:00Z",
        "rerollUsed": true,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "trainingPlan": {
          "slots": [
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null},
            {"type": "REST", "group": null}
          ],
          "groupIntensities": {},
          "specialisedGroup": null
        },
        "neglectStreaks": {},
        "recentMatchRatings": [7.5],
        "daysSinceLastMatch": 0,
        "schoolFractionCarry": 0.0,
        "tournamentsBlockedBySchool": false,
        "activeJobId": null,
        "jobOffers": [],
        "tournamentOffers": [],
        "activeTournament": null,
        "activeTournamentMatch": null,
        "activeMonthRun": null,
        "bigMomentTimerEnabled": false,
        "offersInitializedForDate": "2027-01-01",
        "player": {
          "name": "Sipho Dlamini",
          "nationalityId": "south_africa",
          "position": "CM",
          "archetypeId": "cm_playmaker",
          "specialSkills": ["clinical"],
          "age": 12,
          "gameDate": "2027-01-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.25},"dribbling":{"value":7,"progress":0.5},"weakFoot":{"value":6,"progress":0.0},"flair":{"value":9,"progress":0.99}},
            "passingAndSetPieces": {"passing":{"value":7,"progress":0.1},"vision":{"value":6,"progress":0.2},"crossing":{"value":5,"progress":0.3},"corners":{"value":4,"progress":0.4},"freeKicks":{"value":5,"progress":0.5},"penalties":{"value":6,"progress":0.6}},
            "attacking": {"shooting":{"value":7,"progress":0.2},"heading":{"value":6,"progress":0.1}},
            "defending": {"tackling":{"value":5,"progress":0.0},"marking":{"value":5,"progress":0.1},"positioning":{"value":6,"progress":0.3},"anticipation":{"value":7,"progress":0.4}},
            "speed": {"pace":{"value":9,"progress":0.2},"acceleration":{"value":9,"progress":0.4},"agility":{"value":8,"progress":0.6},"balance":{"value":7,"progress":0.1}},
            "powerAndFitness": {"strength":{"value":5,"progress":0.2},"stamina":{"value":8,"progress":0.7},"jumping":{"value":6,"progress":0.3},"naturalFitness":{"value":10,"progress":0.0}},
            "mentality": {"composure":{"value":6,"progress":0.1},"concentration":{"value":6,"progress":0.2},"decisions":{"value":7,"progress":0.3},"aggression":{"value":5,"progress":0.4},"workRate":{"value":9,"progress":0.5},"teamwork":{"value":8,"progress":0.6},"determination":{"value":11,"progress":0.7},"leadership":{"value":5,"progress":0.8}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.02,
          "energy": 100,
          "happiness": 70,
          "school": 70,
          "reputation": 10,
          "hiddenScoutVisibility": 15,
          "money": 200,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": []
        }
      }
      """.trimIndent()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v6Json)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    val save = loaded.save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertNull(save.clubId)
    assertEquals(50, save.coachTrust)
    assertEquals(50, save.teammateHarmony)
    assertFalse(save.academyWarningActive)
    assertTrue(save.openTrials.isEmpty())
    assertTrue(save.trialInvites.isEmpty())
    assertTrue(save.foreignWatchlist.isEmpty())
    assertNull(save.signedProContract)
    assertEquals(listOf(7.5), save.recentMatchRatings)
    assertTrue(save.seenScenarioIds.isEmpty())
    assertTrue(save.followUpQueue.isEmpty())
    assertNull(save.activeScenario)
    assertEquals(0, save.nextMatchSuccessMod)
    assertNull(save.scenarioRolledForDate)
  }

  @Test
  fun `v7 save migrates cleanly to v8 with default Stage 8 fields`() = runTest {
    val dir = tempDir.newFolder()
    val repo = JsonFileSaveRepository(filesDir = dir)
    val v7Save = SaveGame(schemaVersion = 7, savedAtIso = "2027-06-01T10:00:00Z", player = sampleOutfieldPlayer(), clubId = "rsa_a_1", coachTrust = 62)
    val moshi = com.squareup.moshi.Moshi.Builder().build()
    val dtoJson = moshi.adapter(com.example.data.json.SaveGameDto::class.java)
      .toJson(com.example.data.json.SaveGameDto.fromDomain(v7Save))
      .replace("\"seenScenarioIds\":[]", "\"_old\":true")
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(dtoJson)

    val loaded = repo.loadSave() as SaveLoadResult.Valid
    val save = loaded.save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
    assertEquals("rsa_a_1", save.clubId)
    assertEquals(62, save.coachTrust)
    assertTrue(save.seenScenarioIds.isEmpty())
    assertTrue(save.followUpQueue.isEmpty())
    assertNull(save.activeScenario)
    assertEquals(0, save.nextMatchSuccessMod)
    assertNull(save.scenarioRolledForDate)
  }

  @Test
  fun `damaged save is not overwritten without confirmation and creates backup when confirmed`() = runTest {
    val dir = tempDir.newFolder()
    val damagedContent = "{broken json"
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(damagedContent)

    val repo = JsonFileSaveRepository(filesDir = dir, clockMillis = { 123456789L })
    assertTrue(repo.loadSave() is SaveLoadResult.Corrupted)

    val newSave = SaveGame(savedAtIso = "2027-01-01T08:00:00Z", player = sampleOutfieldPlayer())

    val blocked = repo.writeSave(newSave, confirmOverwriteDamaged = false)
    assertEquals(SaveWriteResult.ConfirmationRequiredForDamagedSave, blocked)
    assertEquals(damagedContent, File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).readText())

    val confirmed = repo.writeSave(newSave, confirmOverwriteDamaged = true)
    assertTrue(confirmed is SaveWriteResult.Success)
    val backupName = (confirmed as SaveWriteResult.Success).backupFileName
    assertEquals("save_damaged_backup_123456789.json", backupName)
    assertEquals(damagedContent, File(dir, backupName!!).readText())
    assertEquals(newSave, (repo.loadSave() as SaveLoadResult.Valid).save)
  }

  @Test
  fun `save with future or missing schemaVersion returns Corrupted`() = runTest {
    val dir = tempDir.newFolder()
    val saveFile = File(dir, JsonFileSaveRepository.SAVE_FILE_NAME)
    val repo = JsonFileSaveRepository(filesDir = dir)

    saveFile.writeText("""{"schemaVersion": 99}""")
    assertTrue(repo.loadSave() is SaveLoadResult.Corrupted)

    saveFile.writeText("""{"savedAtIso": "2027-01-01"}""")
    assertTrue(repo.loadSave() is SaveLoadResult.Corrupted)
  }

  @Test
  fun `migrator runs sequential custom schema upgrade steps`() {
    val stepV4ToV5 =
      SaveMigrationStep(fromVersion = 4) { raw ->
        raw.replace("\"schemaVersion\":4", "\"schemaVersion\":5")
      }
    val migrator = SaveMigrator(targetVersion = 5, steps = listOf(stepV4ToV5))
    val result = migrator.migrateToLatest("""{"schemaVersion":4,"data":"ok"}""")
    assertTrue(result is MigrationResult.Ready)
    val ready = result as MigrationResult.Ready
    assertEquals(4, ready.originalVersion)
    assertEquals("""{"schemaVersion":5,"data":"ok"}""", ready.json)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `attribute value rejects out of bounds score`() {
    AttributeValue(value = 26, progress = 0.0)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `attribute progress rejects 1_0`() {
    AttributeValue(value = 10, progress = 1.0)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `outfield player rejects goalkeeping attributes`() {
    sampleOutfieldPlayer().copy(attributes = baseAttributes(goalkeeping = gkAttrs()))
  }

  @Test(expected = IllegalArgumentException::class)
  fun `goalkeeper rejects null goalkeeping attributes`() {
    sampleOutfieldPlayer().copy(position = Position.GK, attributes = baseAttributes(goalkeeping = null))
  }

  @Test(expected = IllegalArgumentException::class)
  fun `player rejects negative money`() {
    sampleOutfieldPlayer().copy(money = -1L)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `player rejects hiddenGrowthRate above 1_15`() {
    sampleOutfieldPlayer().copy(hiddenGrowthRate = 1.16)
  }
}
