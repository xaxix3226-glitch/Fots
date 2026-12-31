package com.example

import com.example.data.JsonFileSaveRepository
import com.example.domain.logic.InboxEngine
import com.example.domain.logic.RelationshipsEngine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.InboxCategory
import com.example.domain.model.InboxChoice
import com.example.domain.model.InboxChoiceType
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxState
import com.example.domain.model.InboxTab
import com.example.domain.model.Injury
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MAX_NON_OFFER_MESSAGES_PER_MONTH
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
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

class Prompt22Test {

  private fun v(x: Int) = AttributeValue(x, 0.0)

  private fun testPlayer(
    age: Int = 18,
    gameDate: String = "2027-06-01",
    energy: Int = 80,
    happiness: Int = 70,
    reputation: Int = 45,
    money: Long = 1000L,
    injuries: List<Injury> = emptyList(),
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
      energy = energy,
      happiness = happiness,
      school = 80,
      reputation = reputation,
      hiddenScoutVisibility = 40,
      money = money,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = AcademyTier.MID,
      injuries = injuries,
    )

  private fun fixedRandom(value: Double): Random =
    object : Random() {
      override fun nextBits(bitCount: Int): Int = 0
      override fun nextDouble(): Double = value
      override fun nextInt(until: Int): Int = 0
    }

  private fun baseSave(
    age: Int = 18,
    gameDate: String = "2027-06-01",
    energy: Int = 80,
    reputation: Int = 45,
    injuries: List<Injury> = emptyList(),
  ): SaveGame =
    RelationshipsEngine.ensureRelationships(
      SaveGame(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = "2027-06-01T00:00:00Z",
        player = testPlayer(age = age, gameDate = gameDate, energy = energy, reputation = reputation, injuries = injuries),
        clubId = "club_a",
        revealCompleted = true,
        wheelAccepted = true,
        clubWheelCompleted = true,
      ),
      Random(1),
    )

  @Test
  fun capMonthlyNonOffers_keepsExactPriorityOrderAndNeverDropsOffers() {
    val candidates =
      listOf(
        InboxMessage("soc1", InboxTab.PERSONAL, InboxCategory.SOCIAL, "Mom", "S1", "s1", "2027-06-01", "Jun 2027"),
        InboxMessage("soc2", InboxTab.PERSONAL, InboxCategory.SOCIAL, "Dad", "S2", "s2", "2027-06-01", "Jun 2027"),
        InboxMessage("soc3", InboxTab.PERSONAL, InboxCategory.SOCIAL, "Friend", "S3", "s3", "2027-06-01", "Jun 2027"),
        InboxMessage("news1", InboxTab.PROFESSIONAL, InboxCategory.TEAM_NEWS, "Team", "N", "n", "2027-06-01", "Jun 2027"),
        InboxMessage("sch1", InboxTab.PERSONAL, InboxCategory.SCHOOL, "School", "Sc", "sc", "2027-06-01", "Jun 2027"),
        InboxMessage("coach1", InboxTab.PROFESSIONAL, InboxCategory.COACH, "Coach", "C", "c", "2027-06-01", "Jun 2027"),
        InboxMessage("fit1", InboxTab.PROFESSIONAL, InboxCategory.FITNESS, "Fitness", "F", "f", "2027-06-01", "Jun 2027"),
        InboxMessage("doc1", InboxTab.PROFESSIONAL, InboxCategory.DOCTOR, "Doctor", "D", "d", "2027-06-01", "Jun 2027"),
        InboxMessage("offer1", InboxTab.PROFESSIONAL, InboxCategory.OFFER_SPONSOR, "Sponsor", "O", "o", "2027-06-01", "Jun 2027", isOffer = true),
      )

    val result = InboxEngine.capMonthlyNonOffers(candidates)
    val nonOffers = result.filterNot { it.isOffer }
    assertEquals(MAX_NON_OFFER_MESSAGES_PER_MONTH, nonOffers.size)
    assertEquals(listOf("doc1", "fit1", "coach1", "sch1", "news1", "soc1"), nonOffers.map { it.id })
    assertTrue("Offers must never be dropped by non-offer cap", result.any { it.id == "offer1" })
  }

  @Test
  fun pruneMessages_clearsNonOffersAfter6Months_keepsUnansweredOffersUntilExpiry() {
    val state =
      InboxState(
        messages =
          listOf(
            InboxMessage("old_info", InboxTab.PERSONAL, InboxCategory.SOCIAL, "Mom", "Old", "old", "2027-01-01", "Jan 2027"),
            InboxMessage("recent_info", InboxTab.PERSONAL, InboxCategory.SOCIAL, "Mom", "Recent", "rec", "2027-03-01", "Mar 2027"),
            InboxMessage(
              "open_offer", InboxTab.PROFESSIONAL, InboxCategory.OFFER_SPONSOR, "Sponsor", "Open", "open",
              "2026-12-01", "Dec 2026", isOffer = true, expiresDateIso = "2027-09-01",
            ),
            InboxMessage(
              "expired_offer", InboxTab.PROFESSIONAL, InboxCategory.OFFER_SPONSOR, "Sponsor", "Exp", "exp",
              "2027-05-01", "May 2027", isOffer = true, expiresDateIso = "2027-06-01",
            ),
          )
      )

    val pruned = InboxEngine.pruneMessages(state, "2027-07-01")
    val ids = pruned.messages.map { it.id }.toSet()
    assertFalse("6-month-old non-offer should be cleared", "old_info" in ids)
    assertTrue("4-month-old non-offer should remain", "recent_info" in ids)
    assertTrue("Unanswered non-expired offer must stay even if older than 6 months", "open_offer" in ids)
    assertFalse("Expired offer should be removed", "expired_offer" in ids)
  }

  @Test
  fun expiringOfferPopup_showsOnceWithinOneMonthAndNotAgainAfterLater() {
    val offer =
      InboxMessage(
        id = "exp_1",
        tab = InboxTab.PROFESSIONAL,
        category = InboxCategory.OFFER_SPONSOR,
        sender = "Kit Sponsor",
        title = "Sponsorship offer",
        body = "Paid deal: R2250/month for 12 months.",
        dateIso = "2027-05-01",
        monthLabel = "May 2027",
        isOffer = true,
        expiresDateIso = "2027-07-01",
        choices = listOf(InboxChoice("accept", "Accept", InboxChoiceType.SPONSOR_ACCEPT)),
      )
    val save = baseSave(gameDate = "2027-06-01").copy(inbox = InboxState(messages = listOf(offer)))

    val firstPopup = InboxEngine.nextExpiringOfferPopup(save)
    assertNotNull("Offer expiring in 1 month must trigger popup", firstPopup)
    assertEquals("exp_1", firstPopup!!.id)

    val markedLater = InboxEngine.markExpiringPopupShown(save, "exp_1")
    assertNull("Popup must only appear once", InboxEngine.nextExpiringOfferPopup(markedLater))
  }

  @Test
  fun savedReplies_neverReroll_andApplyExactStatEffects() {
    val friendMsg =
      InboxMessage(
        id = "friend_1",
        tab = InboxTab.PERSONAL,
        category = InboxCategory.SOCIAL,
        sender = "Thabo",
        title = "Best friend",
        body = "Hang out this weekend?",
        dateIso = "2027-06-01",
        monthLabel = "Jun 2027",
        choices =
          listOf(
            InboxChoice("yes", "Yes", InboxChoiceType.FRIEND_YES),
            InboxChoice("no", "Not now", InboxChoiceType.FRIEND_NOT_NOW),
          ),
        targetPersonId = RelationshipsEngine.ID_BEST_FRIEND,
      )
    val save = baseSave().copy(inbox = InboxState(messages = listOf(friendMsg)))
    val afterYes = InboxEngine.applyChoice(save, "friend_1", "yes", Random(1))
    assertEquals(65, afterYes.relationships.bestFriend?.bond)
    assertEquals(75, afterYes.player.energy)
    assertEquals("yes", afterYes.inbox.messages.first().selectedChoiceId)

    // Trying to pick "no" afterwards must be ignored so replies never reroll.
    val afterRetry = InboxEngine.applyChoice(afterYes, "friend_1", "no", Random(1))
    assertEquals(65, afterRetry.relationships.bestFriend?.bond)
    assertEquals("yes", afterRetry.inbox.messages.first().selectedChoiceId)
  }

  @Test
  fun paidSponsorFormula_roundsToWholeRand_andNegotiateWorks() {
    assertEquals(2000L, InboxEngine.paidSponsorMonthlyPay(40))
    assertEquals(2250L, InboxEngine.paidSponsorMonthlyPay(45))
    assertEquals(2500L, InboxEngine.paidSponsorMonthlyPay(50))
    assertEquals(2050L, InboxEngine.paidSponsorMonthlyPay(41))

    val sponsorMsg =
      InboxMessage(
        id = "sp_1",
        tab = InboxTab.PROFESSIONAL,
        category = InboxCategory.OFFER_SPONSOR,
        sender = "Kit Sponsor",
        title = "Sponsorship offer",
        body = "Paid deal: R2000/month for 12 months.",
        dateIso = "2027-06-01",
        monthLabel = "Jun 2027",
        isOffer = true,
        expiresDateIso = "2027-08-01",
        sponsorMonthlyPay = 2000L,
        choices =
          listOf(
            InboxChoice("accept", "Accept", InboxChoiceType.SPONSOR_ACCEPT),
            InboxChoice("negotiate", "Negotiate", InboxChoiceType.SPONSOR_NEGOTIATE),
            InboxChoice("decline", "Decline", InboxChoiceType.SPONSOR_DECLINE),
          ),
      )
    val save = baseSave().copy(inbox = InboxState(messages = listOf(sponsorMsg)))

    // Negotiate +20% (roll < 0.50)
    val negotiated = InboxEngine.applyChoice(save, "sp_1", "negotiate", fixedRandom(0.10))
    assertEquals(2400L, negotiated.inbox.messages.first().sponsorMonthlyPay)
    assertFalse(negotiated.inbox.messages.first().isAnswered)

    // Accept revised deal -> 12 months active sponsor
    val accepted = InboxEngine.applyChoice(negotiated, "sp_1", "accept", fixedRandom(0.10))
    assertEquals(2400L, accepted.inbox.activeSponsor?.monthlyPay)
    assertEquals(12, accepted.inbox.activeSponsor?.monthsRemaining)

    // Pay monthly sponsor decrements monthsRemaining
    val (paid, earned) = InboxEngine.payMonthlySponsor(accepted)
    assertEquals(2400L, earned)
    assertEquals(11, paid.inbox.activeSponsor?.monthsRemaining)
    assertEquals(accepted.player.money + 2400L, paid.player.money)

    // Negotiate withdrawn (roll >= 0.90)
    val withdrawn = InboxEngine.applyChoice(save, "sp_1", "negotiate", fixedRandom(0.95))
    assertTrue(withdrawn.inbox.messages.first().isAnswered)
    assertTrue(withdrawn.inbox.messages.first().replyOutcomeText!!.contains("withdrew"))
  }

  @Test
  fun freeBootsSponsor_offeredOnceAtAge15Rep30Plus_andNoNationalCallups() {
    val eligible = baseSave(age = 15, reputation = 30, energy = 25, injuries = listOf(Injury("i1", "Ankle", InjurySeverity.MINOR, 10, 0)))
    val generated = InboxEngine.generateMonthlyMessages(eligible, teamNewsLine = "Club A won 2-1.", rng = fixedRandom(0.99))
    assertTrue(generated.inbox.freeBootsOffered)
    assertTrue(generated.inbox.messages.any { it.body == "We'd like to send you free boots." })
    assertTrue(generated.inbox.messages.any { it.body == "You're running on empty. Rest." })
    assertTrue(generated.inbox.messages.any { it.body.contains("Ankle") && it.body.contains("10 days out") })
    assertTrue("No national call-up messages allowed", generated.inbox.messages.none { it.title.contains("National", ignoreCase = true) })

    // Running again next month must NOT offer free boots a second time.
    val nextMonth = generated.copy(player = generated.player.copy(gameDate = "2027-07-01"))
    val generated2 = InboxEngine.generateMonthlyMessages(nextMonth, rng = fixedRandom(0.99))
    assertEquals(1, generated2.inbox.messages.count { it.body == "We'd like to send you free boots." })
  }

  @Test
  fun migrationV16ToV17_addsEmptyInboxWithoutLosingRelationships() = runTest {
    val dir = Files.createTempDirectory("p22_mig").toFile()
    try {
      val saveFile = File(dir, JsonFileSaveRepository.SAVE_FILE_NAME)
      saveFile.writeText(
        """
        {
          "schemaVersion": 16,
          "savedAtIso": "2027-01-01T00:00:00Z",
          "rerollUsed": false,
          "revealCompleted": true,
          "respinUsed": false,
          "wheelAccepted": true,
          "totalTrophiesWon": 0,
          "trophies": [],
          "tournamentHistory": [],
          "tournamentHistoryTotals": {"played":0,"won":0,"runnersUp":0,"totalGoals":0,"totalAssists":0},
          "relationships": {
            "familyRolled": true,
            "familySummary": "Mom",
            "people": [{"id":"rel_family_mom","name":"Mom","role":"FAMILY","roleLabel":"Mom","bond":72,"detailNote":""}]
          },
          "player": {
            "firstName": "Luka",
            "lastName": "Mokoena",
            "nationalityId": "za",
            "hometown": "Soweto",
            "position": "ST",
            "archetypeId": "st_poacher",
            "specialSkills": [],
            "age": 18,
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
            "reputation": 40,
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
      assertTrue("Expected Valid save, got $loaded", loaded is SaveLoadResult.Valid)
      val migrated = (loaded as SaveLoadResult.Valid).save
      assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
      assertTrue(migrated.relationships.familyRolled)
      assertEquals(72, migrated.relationships.familyMembers.first().bond)
      assertTrue(migrated.inbox.messages.isEmpty())
    } finally {
      dir.deleteRecursively()
    }
  }
}
