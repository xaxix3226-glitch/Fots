package com.example.domain.model

import com.squareup.moshi.JsonClass

const val MAX_NON_OFFER_MESSAGES_PER_MONTH: Int = 6
const val INBOX_NON_OFFER_RETENTION_MONTHS: Int = 6

enum class InboxTab(val label: String) {
  PERSONAL("Personal"),
  PROFESSIONAL("Professional"),
}

/**
 * Exact Prompt 22 priority order (lower priorityRank = higher priority):
 * 1. Doctor, 2. Fitness, 3. Coach, 4. School, 5. Team news, 6. Social.
 * Offers do not consume the 6 non-offer monthly message cap.
 */
enum class InboxCategory(val tab: InboxTab, val priorityRank: Int, val label: String) {
  OFFER_SPONSOR(InboxTab.PROFESSIONAL, 0, "Sponsor"),
  OFFER_AGENT(InboxTab.PROFESSIONAL, 0, "Agent"),
  DOCTOR(InboxTab.PROFESSIONAL, 1, "Doctor"),
  FITNESS(InboxTab.PROFESSIONAL, 2, "Fitness"),
  COACH(InboxTab.PROFESSIONAL, 3, "Coach"),
  SCHOOL(InboxTab.PERSONAL, 4, "School"),
  TEAM_NEWS(InboxTab.PROFESSIONAL, 5, "Team news"),
  SOCIAL(InboxTab.PERSONAL, 6, "Social"),
}

enum class InboxChoiceType {
  FRIEND_YES,
  FRIEND_NOT_NOW,
  PARTNER_MAKE_TIME,
  PARTNER_BUSY,
  TEAMMATE_JOIN,
  TEAMMATE_SKIP,
  HEAD_COACH_THANK,
  HEAD_COACH_READY,
  BOOTS_ACCEPT,
  BOOTS_DECLINE,
  SPONSOR_ACCEPT,
  SPONSOR_NEGOTIATE,
  SPONSOR_DECLINE,
  AGENT_ACCEPT,
  AGENT_DECLINE,
}

@JsonClass(generateAdapter = true)
data class InboxChoice(
  val id: String,
  val label: String,
  val type: InboxChoiceType,
)

@JsonClass(generateAdapter = true)
data class InboxMessage(
  val id: String,
  val tab: InboxTab,
  val category: InboxCategory,
  val sender: String,
  val title: String,
  val body: String,
  val dateIso: String,
  val monthLabel: String,
  val unread: Boolean = true,
  val isOffer: Boolean = false,
  val expiresDateIso: String? = null,
  val expiryPopupShown: Boolean = false,
  val choices: List<InboxChoice> = emptyList(),
  val selectedChoiceId: String? = null,
  val replyOutcomeText: String? = null,
  val sponsorMonthlyPay: Long = 0L,
  val sponsorNegotiated: Boolean = false,
  val agentName: String? = null,
  val targetPersonId: String? = null,
  val sequenceNumber: Long = 0L,
) {
  val isAnswered: Boolean
    get() = selectedChoiceId != null

  val isPendingOffer: Boolean
    get() = isOffer && !isAnswered
}

@JsonClass(generateAdapter = true)
data class ActiveSponsorContract(
  val monthlyPay: Long,
  val monthsRemaining: Int,
  val signedDateIso: String,
)

@JsonClass(generateAdapter = true)
data class InboxState(
  val messages: List<InboxMessage> = emptyList(),
  val freeBootsOffered: Boolean = false,
  val freeBootsAccepted: Boolean = false,
  val activeSponsor: ActiveSponsorContract? = null,
  val lastGeneratedMonthKey: String? = null,
  val nextSequenceNumber: Long = 1L,
  val knownActiveInjuryIds: List<String> = emptyList(),
  val shownExpiringRefIds: List<String> = emptyList(),
)
