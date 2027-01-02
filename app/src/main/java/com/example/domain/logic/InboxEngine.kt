package com.example.domain.logic

import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveSponsorContract
import com.example.domain.model.BondStatus
import com.example.domain.model.INBOX_NON_OFFER_RETENTION_MONTHS
import com.example.domain.model.InboxCategory
import com.example.domain.model.InboxChoice
import com.example.domain.model.InboxChoiceType
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxState
import com.example.domain.model.InboxTab
import com.example.domain.model.MAX_NON_OFFER_MESSAGES_PER_MONTH
import com.example.domain.model.RelationshipRole
import com.example.domain.model.SaveGame
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Pure Kotlin engine for Prompt 22 (Inbox):
 * - Tabs: Personal & Professional, newest first.
 * - Max 6 non-offer messages/month; priority: doctor, fitness, coach, school, team news, social.
 * - Non-offers clear after 6 months; unanswered offers stay until expiry.
 * - Expiring offers within 1 month of expiry pop up once (Accept / Decline / Later).
 * - Replies are saved so nothing ever rerolls.
 * - No national call-up messages are generated.
 */
object InboxEngine {

  /** Exact Prompt 22 paid sponsor formula converted to whole euros (R20 = €1). */
  fun paidSponsorMonthlyPay(reputation: Int): Long =
    ((100.0 * reputation.toDouble()) / 40.0).roundToLong().coerceAtLeast(0L)

  fun addMonthsIso(dateIso: String, monthsToAdd: Int): String =
    Stage7Engine.addMonths(dateIso, monthsToAdd)

  fun monthsBetween(fromDateIso: String, toDateIso: String): Int {
    val (fy, fm) = parseYearMonth(fromDateIso)
    val (ty, tm) = parseYearMonth(toDateIso)
    return (ty - fy) * 12 + (tm - fm)
  }

  private fun parseYearMonth(dateIso: String): Pair<Int, Int> {
    val parts = dateIso.split('-')
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 1
    return y to m
  }

  fun isExpired(expiresDateIso: String?, currentDateIso: String): Boolean {
    if (expiresDateIso.isNullOrBlank()) return false
    return currentDateIso > expiresDateIso
  }

  fun isWithinOneMonthOfExpiry(expiresDateIso: String?, currentDateIso: String): Boolean {
    if (expiresDateIso.isNullOrBlank()) return false
    if (isExpired(expiresDateIso, currentDateIso)) return false
    return monthsBetween(currentDateIso, expiresDateIso) <= 1
  }

  /**
   * Prunes non-offer messages older than 6 months and expired unanswered offers.
   * Unanswered non-expired offers always stay until expiry.
   */
  fun pruneMessages(state: InboxState, currentDateIso: String): InboxState {
    val kept =
      state.messages.filter { msg ->
        if (msg.isPendingOffer) {
          !isExpired(msg.expiresDateIso, currentDateIso)
        } else {
          monthsBetween(msg.dateIso, currentDateIso) < INBOX_NON_OFFER_RETENTION_MONTHS
        }
      }
    return if (kept.size == state.messages.size) state else state.copy(messages = kept)
  }

  /**
   * Caps non-offer messages to [MAX_NON_OFFER_MESSAGES_PER_MONTH] keeping highest priority first:
   * doctor (1) > fitness (2) > coach (3) > school (4) > team news (5) > social (6).
   * Offers are never dropped by the non-offer monthly cap.
   */
  fun capMonthlyNonOffers(candidates: List<InboxMessage>): List<InboxMessage> {
    val offers = candidates.filter { it.isOffer }
    val nonOffers =
      candidates
        .filterNot { it.isOffer }
        .sortedBy { it.category.priorityRank }
        .take(MAX_NON_OFFER_MESSAGES_PER_MONTH)
    return offers + nonOffers
  }

  /**
   * Generates all eligible monthly inbox messages, applies the 6 non-offer cap by priority,
   * prunes expired/old messages, and updates known injury ids + head coach message flag.
   */
  fun generateMonthlyMessages(
    save: SaveGame,
    teamNewsLine: String? = null,
    coachSelected: Boolean? = null,
    schoolReportSummary: String? = null,
    recoveredInjuryNames: List<String> = emptyList(),
    rng: Random = Random.Default,
  ): SaveGame {
    val ensured = RelationshipsEngine.ensureRelationships(save, rng)
    val player = ensured.player
    val dateIso = player.gameDate
    val monthKey = dateIso.take(7)
    val monthLabel = GameCalendar.formatMonthYear(dateIso)
    val isPro = ensured.signedProContract != null || ensured.proCareer != null
    val isAcademy =
      !isPro && (ensured.clubId != null || ensured.player.academyTier == AcademyTier.MID || ensured.player.academyTier == AcademyTier.HIGH)
    val hasClubStaff = isPro || isAcademy
    val doctorSender = if (hasClubStaff) "Club Doctor" else "Doctor"
    val fitnessSender = if (hasClubStaff) "Fitness Coach" else "Fitness"
    val inbox = pruneMessages(ensured.inbox, dateIso)

    // Generate once per calendar month and never reroll on reopen.
    if (inbox.lastGeneratedMonthKey == monthKey) {
      return ensured.copy(inbox = inbox)
    }

    var seq = inbox.nextSequenceNumber
    fun nextSeq(): Long = seq++

    val candidates = mutableListOf<InboxMessage>()
    var hcMsgSent = ensured.relationships.headCoachNoticedMessageSent
    var freeBootsOffered = inbox.freeBootsOffered

    // 1. DOCTOR (priority 1)
    val activeInjuries = player.injuries.filter { it.daysRemaining > 0 }
    val prevInjIds = inbox.knownActiveInjuryIds.toSet()
    val currentInjIds = activeInjuries.map { it.id }
    activeInjuries.filter { it.id !in prevInjIds }.forEach { inj ->
      candidates.add(
        InboxMessage(
          id = "doc_inj_${inj.id}_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.DOCTOR,
          sender = doctorSender,
          title = "Injury update",
          body = "You have a ${inj.name}. About ${inj.daysRemaining} days out.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }
    recoveredInjuryNames.forEachIndexed { idx, _ ->
      candidates.add(
        InboxMessage(
          id = "doc_clear_${monthKey}_$idx",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.DOCTOR,
          sender = doctorSender,
          title = "Medical clearance",
          body = "You're cleared to train.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // 2. FITNESS (priority 2): energy below 30
    if (player.energy < 30) {
      candidates.add(
        InboxMessage(
          id = "fit_tired_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.FITNESS,
          sender = fitnessSender,
          title = "Fatigue warning",
          body = "You're running on empty. Rest.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // 3. COACH (priority 3) — academy only
    if (isAcademy && ensured.relationships.headCoachNoticed && !hcMsgSent && ensured.relationships.headCoach != null) {
      val hc = ensured.relationships.headCoach!!
      hcMsgSent = true
      candidates.add(
        InboxMessage(
          id = "hc_notice_${hc.clubId ?: "club"}_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.COACH,
          sender = hc.name,
          title = "Head coach",
          body = "I've been watching you. Come train with us.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          choices =
            listOf(
              InboxChoice("thank", "Thank you, coach", InboxChoiceType.HEAD_COACH_THANK),
              InboxChoice("ready", "I'm ready to start", InboxChoiceType.HEAD_COACH_READY),
            ),
          targetPersonId = hc.id,
          sequenceNumber = nextSeq(),
        )
      )
    }
    if (isAcademy && coachSelected != null && ensured.relationships.academyCoach != null) {
      val coach = ensured.relationships.academyCoach!!
      candidates.add(
        InboxMessage(
          id = "ac_sel_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.COACH,
          sender = coach.name,
          title = "Squad selection",
          body = if (coachSelected) "You're starting. Be ready." else "Not this week. Keep working.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // 4. SCHOOL (priority 4): report cards go in Personal (skipped while SchoolRules.frozen)
    if (!isPro && !SchoolRules.frozen && schoolReportSummary != null) {
      candidates.add(
        InboxMessage(
          id = "school_report_$monthKey",
          tab = InboxTab.PERSONAL,
          category = InboxCategory.SCHOOL,
          sender = "School",
          title = "School report card",
          body = schoolReportSummary,
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // 5. TEAM NEWS (priority 5) — academy only inside monthly generation
    if (isAcademy && !teamNewsLine.isNullOrBlank()) {
      candidates.add(
        InboxMessage(
          id = "team_news_${monthKey}_${nextSeq()}",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.TEAM_NEWS,
          sender = "Team news",
          title = "Match result",
          body = teamNewsLine,
          dateIso = dateIso,
          monthLabel = monthLabel,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // 6. SOCIAL (priority 6)
    val family = ensured.relationships.familyMembers
    if (family.isNotEmpty()) {
      val primaryFamily = family.first()
      if (ensured.relationships.familyStatus == BondStatus.STRAINED) {
        candidates.add(
          InboxMessage(
            id = "fam_strained_$monthKey",
            tab = InboxTab.PERSONAL,
            category = InboxCategory.SOCIAL,
            sender = primaryFamily.name,
            title = "Family check-in",
            body = "We hardly see you lately.",
            dateIso = dateIso,
            monthLabel = monthLabel,
            sequenceNumber = nextSeq(),
          )
        )
      } else if (rng.nextDouble() < 0.20) {
        val options =
          if (player.age < 18) {
            listOf(
              "How are you doing, really? Call me.",
              "I'm proud of you.",
              "Don't forget your school work.",
            )
          } else {
            listOf(
              "How are you doing, really? Call me.",
              "I'm proud of you.",
            )
          }
        candidates.add(
          InboxMessage(
            id = "fam_msg_$monthKey",
            tab = InboxTab.PERSONAL,
            category = InboxCategory.SOCIAL,
            sender = primaryFamily.name,
            title = "From home",
            body = options[rng.nextInt(options.size)],
            dateIso = dateIso,
            monthLabel = monthLabel,
            sequenceNumber = nextSeq(),
          )
        )
      }
    }

    val bestFriend = ensured.relationships.bestFriend
    if (bestFriend != null && rng.nextDouble() < 0.20) {
      candidates.add(
        InboxMessage(
          id = "friend_hang_$monthKey",
          tab = InboxTab.PERSONAL,
          category = InboxCategory.SOCIAL,
          sender = bestFriend.name,
          title = bestFriend.roleLabel,
          body = "Hang out this weekend?",
          dateIso = dateIso,
          monthLabel = monthLabel,
          choices =
            listOf(
              InboxChoice("yes", "Yes", InboxChoiceType.FRIEND_YES),
              InboxChoice("no", "Not now", InboxChoiceType.FRIEND_NOT_NOW),
            ),
          targetPersonId = bestFriend.id,
          sequenceNumber = nextSeq(),
        )
      )
    }

    val partner = ensured.relationships.partner
    if (partner != null && rng.nextDouble() < 0.25) {
      candidates.add(
        InboxMessage(
          id = "partner_msg_$monthKey",
          tab = InboxTab.PERSONAL,
          category = InboxCategory.SOCIAL,
          sender = partner.name,
          title = "Partner",
          body = "I miss you. Free this week?",
          dateIso = dateIso,
          monthLabel = monthLabel,
          choices =
            listOf(
              InboxChoice("make_time", "Make time", InboxChoiceType.PARTNER_MAKE_TIME),
              InboxChoice("busy", "Busy", InboxChoiceType.PARTNER_BUSY),
            ),
          targetPersonId = partner.id,
          sequenceNumber = nextSeq(),
        )
      )
    }

    val mentor = ensured.relationships.mentor
    if (mentor != null && rng.nextDouble() < 0.20) {
      candidates.add(
        InboxMessage(
          id = "teammate_extra_$monthKey",
          tab = InboxTab.PERSONAL,
          category = InboxCategory.SOCIAL,
          sender = mentor.name,
          title = "Teammate",
          body = "Extra session after training?",
          dateIso = dateIso,
          monthLabel = monthLabel,
          choices =
            listOf(
              InboxChoice("join", "Join", InboxChoiceType.TEAMMATE_JOIN),
              InboxChoice("skip", "Skip", InboxChoiceType.TEAMMATE_SKIP),
            ),
          targetPersonId = mentor.id,
          sequenceNumber = nextSeq(),
        )
      )
    }

    // --- OFFERS (do not count against 6 non-offer cap) ---
    // Free boots sponsor: once from age 15 at reputation 30+
    if (!freeBootsOffered && player.age >= 15 && player.reputation >= 30) {
      freeBootsOffered = true
      candidates.add(
        InboxMessage(
          id = "offer_free_boots_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.OFFER_SPONSOR,
          sender = "Boot Sponsor",
          title = "Free boots offer",
          body = "We'd like to send you free boots.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          isOffer = true,
          expiresDateIso = addMonthsIso(dateIso, 2),
          choices =
            listOf(
              InboxChoice("accept", "Accept", InboxChoiceType.BOOTS_ACCEPT),
              InboxChoice("decline", "Decline", InboxChoiceType.BOOTS_DECLINE),
            ),
          sequenceNumber = nextSeq(),
        )
      )
    }

    // Paid sponsor: from age 18, reputation 40+, one at a time, 10% monthly, 12 months
    val hasPendingSponsor = inbox.messages.any { it.category == InboxCategory.OFFER_SPONSOR && it.isPendingOffer && it.sponsorMonthlyPay > 0L }
    if (player.age >= 18 && player.reputation >= 40 && inbox.activeSponsor == null && !hasPendingSponsor && rng.nextDouble() < 0.10) {
      val pay = paidSponsorMonthlyPay(player.reputation)
      candidates.add(
        InboxMessage(
          id = "offer_sponsor_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.OFFER_SPONSOR,
          sender = "Kit Sponsor",
          title = "Sponsorship offer",
          body = "Paid deal: €$pay/month for 12 months.",
          dateIso = dateIso,
          monthLabel = monthLabel,
          isOffer = true,
          expiresDateIso = addMonthsIso(dateIso, 2),
          sponsorMonthlyPay = pay,
          choices =
            listOf(
              InboxChoice("accept", "Accept", InboxChoiceType.SPONSOR_ACCEPT),
              InboxChoice("negotiate", "Negotiate", InboxChoiceType.SPONSOR_NEGOTIATE),
              InboxChoice("decline", "Decline", InboxChoiceType.SPONSOR_DECLINE),
            ),
          sequenceNumber = nextSeq(),
        )
      )
    }

    // Agent offer: pro only, no agent currently signed, 10% monthly
    val hasPendingAgent = inbox.messages.any { it.category == InboxCategory.OFFER_AGENT && it.isPendingOffer }
    if (isPro && ensured.relationships.agent == null && !hasPendingAgent && rng.nextDouble() < 0.10) {
      val agentName = RelationshipsEngine.randomName(rng)
      candidates.add(
        InboxMessage(
          id = "offer_agent_$monthKey",
          tab = InboxTab.PROFESSIONAL,
          category = InboxCategory.OFFER_AGENT,
          sender = agentName,
          title = "Agent representation",
          body = "$agentName wants to represent you. Takes 5% of wages; boosts offers +5% (+10% total when Close).",
          dateIso = dateIso,
          monthLabel = monthLabel,
          isOffer = true,
          expiresDateIso = addMonthsIso(dateIso, 2),
          agentName = agentName,
          choices =
            listOf(
              InboxChoice("accept", "Accept", InboxChoiceType.AGENT_ACCEPT),
              InboxChoice("decline", "Decline", InboxChoiceType.AGENT_DECLINE),
            ),
          sequenceNumber = nextSeq(),
        )
      )
    }

    // Deduplicate by id against existing messages
    val existingIds = inbox.messages.map { it.id }.toSet()
    val fresh = candidates.filter { it.id !in existingIds }
    val capped = capMonthlyNonOffers(fresh)
    val merged = (capped + inbox.messages).sortedByDescending { it.sequenceNumber }

    return ensured.copy(
      inbox =
        inbox.copy(
          messages = merged,
          freeBootsOffered = freeBootsOffered,
          lastGeneratedMonthKey = monthKey,
          nextSequenceNumber = seq,
          knownActiveInjuryIds = currentInjIds,
        ),
      relationships = ensured.relationships.copy(headCoachNoticedMessageSent = hcMsgSent),
    )
  }

  /**
   * Appends a single weekly/monthly team news message without re-rolling social/sponsor offers.
   */
  fun addTeamNewsMessage(save: SaveGame, clubName: String, resultWord: String, scoreText: String): SaveGame {
    val dateIso = save.player.gameDate
    val monthKey = dateIso.take(7)
    val inbox = pruneMessages(save.inbox, dateIso)
    val nonOffersThisMonth = inbox.messages.count { !it.isOffer && it.dateIso.startsWith(monthKey) }
    val line = "$clubName $resultWord $scoreText."
    val msg =
      InboxMessage(
        id = "team_news_${monthKey}_${inbox.nextSequenceNumber}",
        tab = InboxTab.PROFESSIONAL,
        category = InboxCategory.TEAM_NEWS,
        sender = "Team news",
        title = "Match result",
        body = line,
        dateIso = dateIso,
        monthLabel = GameCalendar.formatMonthYear(dateIso),
        sequenceNumber = inbox.nextSequenceNumber,
      )
    if (nonOffersThisMonth >= MAX_NON_OFFER_MESSAGES_PER_MONTH) {
      // Only replace if a lower-priority (SOCIAL) message exists this month.
      val replaceable =
        inbox.messages
          .filter { !it.isOffer && it.dateIso.startsWith(monthKey) && it.category.priorityRank > msg.category.priorityRank }
          .minByOrNull { it.sequenceNumber }
          ?: return save.copy(inbox = inbox)
      return save.copy(
        inbox = inbox.copy(
          messages = (listOf(msg) + inbox.messages.filterNot { it.id == replaceable.id }).sortedByDescending { it.sequenceNumber },
          nextSequenceNumber = inbox.nextSequenceNumber + 1L,
        )
      )
    }
    return save.copy(
      inbox = inbox.copy(
        messages = (listOf(msg) + inbox.messages).sortedByDescending { it.sequenceNumber },
        nextSequenceNumber = inbox.nextSequenceNumber + 1L,
      )
    )
  }

  /**
   * Formats resultWord and scoreText and appends a team news message after a league match.
   */
  fun addLeagueMatchTeamNews(
    save: SaveGame,
    clubName: String,
    opponentName: String,
    teamGoals: Int,
    oppGoals: Int,
  ): SaveGame {
    val resultWord =
      when {
        teamGoals > oppGoals -> "beat $opponentName"
        teamGoals < oppGoals -> "lost to $opponentName"
        else -> "drew with $opponentName"
      }
    return addTeamNewsMessage(
      save = save,
      clubName = clubName,
      resultWord = resultWord,
      scoreText = "$teamGoals–$oppGoals",
    )
  }

  /** Pays active sponsor monthly and decrements remaining months. */
  fun payMonthlySponsor(save: SaveGame): Pair<SaveGame, Long> {
    val sponsor = save.inbox.activeSponsor ?: return save to 0L
    val earned = sponsor.monthlyPay
    val nextRemaining = sponsor.monthsRemaining - 1
    val nextSponsor = if (nextRemaining > 0) sponsor.copy(monthsRemaining = nextRemaining) else null
    val updated =
      save.copy(
        player = save.player.copy(money = save.player.money + earned),
        inbox = save.inbox.copy(activeSponsor = nextSponsor),
      )
    return updated to earned
  }

  /**
   * Resolves a player choice on an Inbox message and persists the outcome so it never rerolls.
   */
  fun applyChoice(
    save: SaveGame,
    messageId: String,
    choiceId: String,
    rng: Random = Random.Default,
  ): SaveGame {
    val messages = save.inbox.messages.toMutableList()
    val idx = messages.indexOfFirst { it.id == messageId }
    if (idx < 0) return save
    val msg = messages[idx]
    if (msg.isAnswered) return save // Saved reply — never reroll!
    val choice = msg.choices.firstOrNull { it.id == choiceId } ?: return save

    var updated = save
    var outcome = ""
    var nextMsg = msg

    when (choice.type) {
      InboxChoiceType.FRIEND_YES -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_BEST_FRIEND
        updated = RelationshipsEngine.adjustBond(updated, targetId, 5)
        updated = updated.copy(player = updated.player.copy(energy = (updated.player.energy - 5).coerceIn(0, 100)))
        outcome = "You hung out together (+5 bond, -5 energy)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.FRIEND_NOT_NOW -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_BEST_FRIEND
        updated = RelationshipsEngine.adjustBond(updated, targetId, -2)
        outcome = "You passed this time (-2 bond)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.PARTNER_MAKE_TIME -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_PARTNER
        updated = RelationshipsEngine.adjustBond(updated, targetId, 6)
        updated = updated.copy(player = updated.player.copy(energy = (updated.player.energy - 5).coerceIn(0, 100)))
        outcome = "You spent quality time together (+6 bond, -5 energy)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.PARTNER_BUSY -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_PARTNER
        updated = RelationshipsEngine.adjustBond(updated, targetId, -4)
        outcome = "Too busy this week (-4 bond)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.TEAMMATE_JOIN -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_MENTOR
        updated = RelationshipsEngine.adjustBond(updated, targetId, 4)
        val passing = updated.player.attributes.passingAndSetPieces.passing
        val nextTotal = passing.progress + 0.2
        val inc = nextTotal.toInt()
        val nextPassing = passing.copy(value = (passing.value + inc).coerceAtMost(20), progress = nextTotal - inc)
        updated = updated.copy(
          player = updated.player.copy(
            energy = (updated.player.energy - 8).coerceIn(0, 100),
            attributes = updated.player.attributes.copy(
              passingAndSetPieces = updated.player.attributes.passingAndSetPieces.copy(passing = nextPassing)
            ),
          )
        )
        outcome = "Extra session done (+4 bond, -8 energy, +0.2 passing)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.TEAMMATE_SKIP -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_MENTOR
        updated = RelationshipsEngine.adjustBond(updated, targetId, -1)
        outcome = "Skipped extra session (-1 bond)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.HEAD_COACH_THANK -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_HEAD_COACH
        updated = RelationshipsEngine.adjustBond(updated, targetId, 5)
        outcome = "Head coach liked your humility (+5 bond)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.HEAD_COACH_READY -> {
        val targetId = msg.targetPersonId ?: RelationshipsEngine.ID_HEAD_COACH
        val impressed = rng.nextDouble() < 0.50
        updated = RelationshipsEngine.adjustBond(updated, targetId, if (impressed) 8 else -8)
        outcome =
          if (impressed) "He admired your confidence (+8 bond)."
          else "He thought you sounded impatient (-8 bond)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.BOOTS_ACCEPT -> {
        updated = updated.copy(
          player = updated.player.copy(happiness = (updated.player.happiness + 5).coerceIn(0, 100)),
          inbox = updated.inbox.copy(freeBootsAccepted = true),
        )
        outcome = "Accepted free boots (+5 happiness)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.BOOTS_DECLINE -> {
        outcome = "Declined free boots offer."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.SPONSOR_ACCEPT -> {
        val pay = msg.sponsorMonthlyPay
        updated = updated.copy(
          inbox = updated.inbox.copy(
            activeSponsor = ActiveSponsorContract(
              monthlyPay = pay,
              monthsRemaining = 12,
              signedDateIso = updated.player.gameDate,
            )
          )
        )
        outcome = "Signed sponsorship deal: €$pay/month for 12 months."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.SPONSOR_NEGOTIATE -> {
        if (msg.sponsorNegotiated) return save
        val roll = rng.nextDouble()
        when {
          roll < 0.50 -> {
            val boosted = (msg.sponsorMonthlyPay * 1.20).roundToLong()
            outcome = "Sponsor improved the offer to €$boosted/month!"
            nextMsg = msg.copy(
              sponsorMonthlyPay = boosted,
              sponsorNegotiated = true,
              body = "Revised deal: €$boosted/month for 12 months.",
              choices = msg.choices.filterNot { it.type == InboxChoiceType.SPONSOR_NEGOTIATE },
              replyOutcomeText = outcome,
              unread = false,
            )
          }
          roll < 0.90 -> {
            outcome = "Sponsor kept the offer at €${msg.sponsorMonthlyPay}/month."
            nextMsg = msg.copy(
              sponsorNegotiated = true,
              choices = msg.choices.filterNot { it.type == InboxChoiceType.SPONSOR_NEGOTIATE },
              replyOutcomeText = outcome,
              unread = false,
            )
          }
          else -> {
            outcome = "Sponsor withdrew the offer."
            nextMsg = msg.copy(
              sponsorNegotiated = true,
              selectedChoiceId = choiceId,
              replyOutcomeText = outcome,
              unread = false,
            )
          }
        }
      }
      InboxChoiceType.SPONSOR_DECLINE -> {
        outcome = "Declined sponsorship offer."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.AGENT_ACCEPT -> {
        val agentName = msg.agentName ?: "Agent"
        updated = RelationshipsEngine.signAgent(updated, agentName)
        outcome = "Signed $agentName (5% wage cut, +5% offer bonus; +10% when Close)."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
      InboxChoiceType.AGENT_DECLINE -> {
        outcome = "Declined agent offer."
        nextMsg = msg.copy(selectedChoiceId = choiceId, replyOutcomeText = outcome, unread = false)
      }
    }

    messages[idx] = nextMsg
    return updated.copy(inbox = updated.inbox.copy(messages = messages))
  }

  /** Returns the first unanswered offer expiring within 1 month whose popup has not yet been shown. */
  fun nextExpiringOfferPopup(save: SaveGame): InboxMessage? {
    val dateIso = save.player.gameDate
    return save.inbox.messages.firstOrNull { msg ->
      msg.isPendingOffer &&
        !msg.expiryPopupShown &&
        isWithinOneMonthOfExpiry(msg.expiresDateIso, dateIso)
    }
  }

  /** Marks an expiring offer's popup as shown so it never pops up twice (even after Later). */
  fun markExpiringPopupShown(save: SaveGame, messageId: String): SaveGame {
    val updated =
      save.inbox.messages.map { msg ->
        if (msg.id == messageId) msg.copy(expiryPopupShown = true) else msg
      }
    return save.copy(inbox = save.inbox.copy(messages = updated))
  }

  /** Marks all non-offer messages read when opening the Inbox tab. */
  fun markAllNonOffersRead(save: SaveGame, tab: InboxTab? = null): SaveGame {
    var changed = false
    val next =
      save.inbox.messages.map { msg ->
        if (msg.unread && !msg.isOffer && (tab == null || msg.tab == tab)) {
          changed = true
          msg.copy(unread = false)
        } else {
          msg
        }
      }
    return if (!changed) save else save.copy(inbox = save.inbox.copy(messages = next))
  }

  /** Total unread count shown on the single "Inbox" button (youth & pro). */
  fun totalUnreadCount(save: SaveGame): Int {
    val inboxUnread = save.inbox.messages.count { it.unread || it.isPendingOffer }
    val proUnread = save.proCareer?.messages?.count { it.unread || it.isOffer } ?: 0
    val youthOfferCount =
      if (save.proCareer == null) {
        save.trialInvites.size + save.academyOffers.size + (if (save.proContractOffer != null) 1 else 0)
      } else 0
    return inboxUnread + proUnread + youthOfferCount
  }

  fun dismissAgent(save: SaveGame): SaveGame = RelationshipsEngine.dismissAgent(save)
}
