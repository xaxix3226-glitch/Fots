package com.example

import com.example.data.JsonFileSaveRepository
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.BondStatus
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.RelationshipRole
import com.example.domain.model.SPEND_TIME_ENERGY_COST
import com.example.domain.model.SaveGame
import com.example.domain.model.SlotActivityType
import com.example.domain.model.SpeedAttributes
import com.example.domain.repository.SaveLoadResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

class Prompt21Test {

  private fun v(x: Int) = AttributeValue(x, 0.0)

  private fun testPlayer(
    age: Int = 15,
    gameDate: String = "2027-06-01",
    reputation: Int = 25,
    happiness: Int = 70,
  ): Player =
    Player(
      firstName = "Luka",
      lastName = "Mokoena",
      nationalityId = "za",
      hometown = "Soweto",
      position = Position.ST,
      archetypeId = "st_poacher",
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(8), v(8), v(8), v(8)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(v(8), v(8), v(8), v(8), v(8), v(8)),
          attacking = AttackingAttributes(v(8), v(8)),
          defending = DefendingAttributes(v(8), v(8), v(8), v(8)),
          speed = SpeedAttributes(v(8), v(8), v(8), v(8)),
          powerAndFitness = PowerAndFitnessAttributes(v(8), v(8), v(8), v(8)),
          mentality = MentalityAttributes(v(8), v(8), v(8), v(8), v(8), v(8), v(8), v(8)),
          goalkeeping = null,
        ),
      hiddenGrowthRate = 1.0,
      energy = 90,
      happiness = happiness,
      school = 80,
      reputation = reputation,
      hiddenScoutVisibility = 40,
      money = 2000L,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
      injuries = emptyList(),
    )

  private fun testSave(
    age: Int = 15,
    clubId: String? = "c_home",
    coachTrust: Int = 55,
    gameDate: String = "2027-06-01",
    reputation: Int = 25,
  ): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-06-01T00:00:00Z",
      player = testPlayer(age = age, gameDate = gameDate, reputation = reputation),
      clubId = clubId,
      coachTrust = coachTrust,
      revealCompleted = true,
      wheelAccepted = true,
      clubWheelCompleted = true,
    )

  @Test
  fun rollFamily_distributionMatchesPrompt21Odds_andUsesRolesOnly() {
    val rng = Random(42)
    var momAndDad = 0
    var oneParent = 0
    var grandparent = 0
    var auntOrUncle = 0
    var guardian = 0
    val n = 10000
    val allowedRoles = setOf("Mom", "Dad", "Granny", "Grandpa", "Aunt", "Uncle", "Guardian")

    repeat(n) {
      val (members, summary) = RelationshipsEngine.rollFamily(rng)
      assertTrue("All relatives must start at 60", members.all { it.bond == 60 })
      assertTrue("Relatives must show by role only", members.all { it.name in allowedRoles && it.name == it.roleLabel })
      when (summary) {
        "Mom & Dad" -> momAndDad++
        "Mom", "Dad" -> oneParent++
        "Granny", "Grandpa" -> grandparent++
        "Aunt", "Uncle" -> auntOrUncle++
        "Guardian" -> guardian++
        else -> throw AssertionError("Unexpected family summary: $summary")
      }
    }

    assertTrue("Mom & Dad ~55%, got $momAndDad/$n", momAndDad in 5200..5800)
    assertTrue("One parent ~25%, got $oneParent/$n", oneParent in 2250..2750)
    assertTrue("Grandparent ~10%, got $grandparent/$n", grandparent in 850..1150)
    assertTrue("Aunt/Uncle ~8%, got $auntOrUncle/$n", auntOrUncle in 650..950)
    assertTrue("Guardian ~2%, got $guardian/$n", guardian in 100..300)
  }

  @Test
  fun bondStatusThresholds_matchPrompt21Bars() {
    assertEquals(BondStatus.CLOSE, BondStatus.fromBond(70))
    assertEquals(BondStatus.CLOSE, BondStatus.fromBond(100))
    assertEquals(BondStatus.GOOD, BondStatus.fromBond(69))
    assertEquals(BondStatus.GOOD, BondStatus.fromBond(50))
    assertEquals(BondStatus.NEUTRAL, BondStatus.fromBond(49))
    assertEquals(BondStatus.NEUTRAL, BondStatus.fromBond(30))
    assertEquals(BondStatus.STRAINED, BondStatus.fromBond(29))
    assertEquals(BondStatus.STRAINED, BondStatus.fromBond(0))
  }

  @Test
  fun ensureRelationships_startingBonds_andBestFriendPersistsAcrossClubSwitch() {
    val initial = RelationshipsEngine.ensureRelationships(testSave(age = 15, clubId = "club_a", coachTrust = 42), Random(1))
    val rels = initial.relationships
    assertTrue(rels.familyMembers.all { it.bond == 60 })
    assertEquals(60, rels.people.first { it.role == RelationshipRole.BEST_FRIEND }.bond)
    assertEquals(60, rels.people.first { it.role == RelationshipRole.SCHOOL_FRIEND }.bond)
    assertEquals(60, rels.headCoach?.bond)
    assertEquals(42, rels.people.first { it.role == RelationshipRole.ACADEMY_COACH }.bond)
    assertEquals(50, rels.mentor?.bond)
    assertEquals(50, rels.people.first { it.role == RelationshipRole.POSITION_RIVAL }.bond)

    val bfBefore = rels.people.first { it.role == RelationshipRole.BEST_FRIEND }
    val boosted = RelationshipsEngine.adjustBond(initial, bfBefore.id, 18) // 78
    val switched = RelationshipsEngine.ensureRelationships(boosted.copy(clubId = "club_b", coachTrust = 50), Random(2))

    val bfAfter = switched.relationships.people.first { it.role == RelationshipRole.BEST_FRIEND }
    assertEquals(bfBefore.name, bfAfter.name)
    assertEquals(78, bfAfter.bond)
    assertEquals(50, switched.relationships.mentor?.bond)
    assertEquals(50, switched.relationships.people.first { it.role == RelationshipRole.POSITION_RIVAL }.bond)
  }

  @Test
  fun spendTimeSlot_gives6BondAndCosts2Energy() {
    val slot = PlanSlot.spendTime("rel_best_friend", "Thabo Dlamini")
    assertEquals(SlotActivityType.SPEND_TIME, slot.type)
    assertEquals("rel_best_friend", slot.targetPersonId)
    assertEquals(2, SPEND_TIME_ENERGY_COST)

    val save = RelationshipsEngine.ensureRelationships(testSave(), Random(1))
    val before = save.relationships.people.first { it.id == RelationshipsEngine.ID_BEST_FRIEND }.bond
    val after = RelationshipsEngine.applySpendTime(save, RelationshipsEngine.ID_BEST_FRIEND)
    assertEquals(before + 6, after.relationships.people.first { it.id == RelationshipsEngine.ID_BEST_FRIEND }.bond)
  }

  @Test
  fun monthlyDecay_andPartnerBreakup_applyProperly() {
    var save = RelationshipsEngine.ensureRelationships(testSave(age = 19, reputation = 40), Random(1))
    // Add partner at bond 17
    val partner =
      com.example.domain.model.RelationshipPerson(
        id = RelationshipsEngine.ID_PARTNER,
        name = "Luca Rossi",
        role = RelationshipRole.PARTNER,
        roleLabel = "Partner",
        bond = 17,
      )
    save = save.copy(relationships = save.relationships.copy(people = save.relationships.people + partner))

    val (after, notices) =
      RelationshipsEngine.applyMonthlyDecayAndChecks(
        save = save,
        hadRest = false,
        hadFriends = false,
        spentTimeIds = emptySet(),
        lastMonthForm = FormLevel.AVERAGE,
        keyAttributeAverage = 8.0,
        clubLevelNeeded = 6.0,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.99 // avoid random new partner / tournament fee
        },
      )

    assertTrue("Family should decay by -1 without Rest/Spend time", after.relationships.familyMembers.all { it.bond == 59 })
    assertEquals(58, after.relationships.people.first { it.id == RelationshipsEngine.ID_BEST_FRIEND }.bond)
    assertNull("Partner dropping below 15 (17-3=14) must leave", after.relationships.partner)
    assertTrue(notices.any { it.contains("ended the relationship") })
  }

  @Test
  fun familyBlockUnder18_removesOnlyThatOffer() {
    val clubA = ClubDefinition("club_a", "Club A", "za", ClubTier.B)
    val clubB = ClubDefinition("club_b", "Club B", "za", ClubTier.A)
    val engine = Stage7Engine(clubs = listOf(clubA, clubB), archetypes = emptyList(), specialSkills = emptyList())
    val offer1 = ClubOffer("off_1", "club_a", "Club A", "za", ClubTier.B, isProContract = false, offeredDate = "2027-06-01")
    val offer2 = ClubOffer("off_2", "club_b", "Club B", "za", ClubTier.A, isProContract = false, offeredDate = "2027-06-01")
    val save =
      RelationshipsEngine.ensureRelationships(
        testSave(age = 16, clubId = "c_home", gameDate = "2027-06-01").copy(academyOffers = listOf(offer1, offer2)),
        Random(1),
      )

    val (resultSave, error) =
      engine.acceptAcademyOffer(
        save = save,
        offer = offer1,
        savedAtIso = "2027-06-01T00:00:00Z",
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01 // always triggers block
        },
      )

    assertNotNull("Blocked move must return updated save removing only that offer", resultSave)
    assertNotNull("Blocked move must include reason message", error)
    assertEquals("c_home", resultSave!!.clubId)
    assertEquals(listOf("off_2"), resultSave.academyOffers.map { it.id })
  }

  @Test
  fun headCoach_noticesAndFirstTeamTraining_andTransfersBondToManagerTrustOnProSign() {
    val games = List(10) {
      com.example.domain.model.AcademyGameEntry(
        goals = 1,
        assists = 0,
        rating = 7.8,
        ageGroup = com.example.domain.model.AgeGroup.U19,
      )
    }
    val base = testSave(age = 16, clubId = "club_x", coachTrust = 50).copy(
      playingAgeGroup = com.example.domain.model.AgeGroup.U19,
      recentAcademyGames = games,
    )
    val save0 = RelationshipsEngine.ensureRelationships(base, Random(1))
    val hc = save0.relationships.headCoach!!
    val saveWithBond = RelationshipsEngine.adjustBond(save0, hc.id, 15) // 75

    val (noticedSave, _) =
      RelationshipsEngine.applyMonthlyDecayAndChecks(
        save = saveWithBond,
        hadRest = true,
        hadFriends = true,
        spentTimeIds = emptySet(),
        lastMonthForm = FormLevel.GOOD,
        keyAttributeAverage = 9.0,
        clubLevelNeeded = 6.0,
        rng = object : Random() {
          override fun nextBits(bitCount: Int): Int = 0
          override fun nextDouble(): Double = 0.01 // triggers 15% notice
        },
      )

    assertTrue(noticedSave.relationships.headCoachNoticed)
    assertTrue(noticedSave.relationships.headCoachFirstTeamTraining)
    assertTrue(noticedSave.relationships.headCoachBenchFlavor)
    assertNull("No pro career before signing", noticedSave.proCareer)

    val signedSameClub = RelationshipsEngine.onSignProContract(noticedSave, "club_x")
    assertEquals(75, signedSameClub.coachTrust)
    val signedOtherClub = RelationshipsEngine.onSignProContract(noticedSave, "club_y")
    assertEquals(50, signedOtherClub.coachTrust)
  }

  @Test
  fun agentWageBonus_stacksTo10PercentWhenSignedAndClose() {
    val base = RelationshipsEngine.ensureRelationships(testSave(age = 19), Random(1))
    assertEquals(0.0, RelationshipsEngine.agentWageBonusFraction(base), 0.0001)

    val signed = RelationshipsEngine.signAgent(base, "Marco Silva")
    assertEquals(0.05, RelationshipsEngine.agentWageBonusFraction(signed), 0.0001)

    val close = RelationshipsEngine.adjustBond(signed, RelationshipsEngine.ID_AGENT, 25) // 75
    assertEquals(0.10, RelationshipsEngine.agentWageBonusFraction(close), 0.0001)

    val dismissed = RelationshipsEngine.dismissAgent(close)
    assertNull(dismissed.relationships.agent)
    assertEquals(0.0, RelationshipsEngine.agentWageBonusFraction(dismissed), 0.0001)
  }

  @Test
  fun migrationV15ToV16_addsEmptyRelationshipsWithFamilyUnrolled() = runTest {
    val dir = Files.createTempDirectory("p21_mig").toFile()
    try {
      val saveFile = File(dir, "save.json")
      saveFile.writeText(
        """
        {
          "schemaVersion": 15,
          "savedAtIso": "2027-01-01T00:00:00Z",
          "rerollUsed": false,
          "revealCompleted": true,
          "respinUsed": false,
          "wheelAccepted": true,
          "totalTrophiesWon": 0,
          "trophies": [],
          "tournamentHistory": [],
          "tournamentHistoryTotals": {"played":0,"won":0,"runnersUp":0,"totalGoals":0,"totalAssists":0},
          "player": {
            "firstName": "Luka",
            "lastName": "Mokoena",
            "nationalityId": "za",
            "hometown": "Soweto",
            "position": "ST",
            "archetypeId": "st_poacher",
            "specialSkills": [],
            "age": 15,
            "gameDate": "2027-01-01",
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
            "happiness": 75,
            "school": 80,
            "reputation": 30,
            "hiddenScoutVisibility": 40,
            "money": 2000,
            "familyWealth": "COMFORTABLE",
            "academyTier": "MID",
            "injuries": []
          }
        }
        """.trimIndent(),
      )
      val repo = JsonFileSaveRepository(filesDir = dir)
      val loaded = repo.loadSave()
      assertTrue("Expected Valid load result, got $loaded", loaded is SaveLoadResult.Valid)
      val save = (loaded as SaveLoadResult.Valid).save
      assertEquals(CURRENT_SAVE_SCHEMA_VERSION, save.schemaVersion)
      assertFalse(save.relationships.familyRolled)
      val ensured = RelationshipsEngine.ensureRelationships(save, Random(7))
      assertTrue(ensured.relationships.familyRolled)
      assertTrue(ensured.relationships.familyMembers.isNotEmpty())
    } finally {
      dir.deleteRecursively()
    }
  }
}
