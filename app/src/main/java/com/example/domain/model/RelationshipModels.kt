package com.example.domain.model

import com.squareup.moshi.JsonClass

const val SPEND_TIME_ENERGY_COST: Int = 2
const val SPEND_TIME_BOND_GAIN: Int = 6
const val FRIENDS_SLOT_BOND_GAIN: Int = 3
const val REST_SLOT_FAMILY_BOND_GAIN: Int = 1

enum class RelationshipRole(val displayName: String, val groupLabel: String) {
  FAMILY("Family", "Family"),
  BEST_FRIEND("Best friend", "Friends & Partner"),
  SCHOOL_FRIEND("School friend", "Friends & Partner"),
  PARTNER("Partner", "Friends & Partner"),
  ACADEMY_COACH("Academy coach", "Club & Career"),
  HEAD_COACH("Head coach", "Club & Career"),
  TEAMMATE_MENTOR("Teammate mentor", "Club & Career"),
  POSITION_RIVAL("Position rival", "Club & Career"),
  AGENT("Agent", "Club & Career"),
}

enum class BondStatus(val label: String) {
  CLOSE("Close"),
  GOOD("Good"),
  NEUTRAL("Neutral"),
  STRAINED("Strained");

  companion object {
    fun fromBond(bond: Int): BondStatus =
      when {
        bond >= 70 -> CLOSE
        bond >= 50 -> GOOD
        bond >= 30 -> NEUTRAL
        else -> STRAINED
      }
  }
}

@JsonClass(generateAdapter = true)
data class RelationshipPerson(
  val id: String,
  val name: String,
  val role: RelationshipRole,
  val roleLabel: String = role.displayName,
  val bond: Int = 60,
  val clubId: String? = null,
  val detailNote: String = "",
) {
  val status: BondStatus
    get() = BondStatus.fromBond(bond)

  val isFamily: Boolean
    get() = role == RelationshipRole.FAMILY
}

@JsonClass(generateAdapter = true)
data class RelationshipState(
  val familyRolled: Boolean = false,
  val people: List<RelationshipPerson> = emptyList(),
  val headCoachNoticed: Boolean = false,
  val headCoachNoticedMessageSent: Boolean = false,
  val headCoachFirstTeamTraining: Boolean = false,
  val headCoachBenchFlavor: Boolean = false,
  val headCoachClubId: String? = null,
  val familyPaysTournamentFeeThisMonth: Boolean = false,
  val familySummary: String = "",
  // Monthly decay tracking for pro weekly loop (applied once per calendar month)
  val proMonthHadRest: Boolean = false,
  val proMonthHadFriends: Boolean = false,
  val proMonthSpentTimeIds: List<String> = emptyList(),
  val proLastDecayMonthKey: String? = null,
) {
  val familyMembers: List<RelationshipPerson>
    get() = people.filter { it.role == RelationshipRole.FAMILY }

  val familyAverageBond: Int
    get() {
      val fam = familyMembers
      return if (fam.isEmpty()) 60 else (fam.sumOf { it.bond }.toDouble() / fam.size).toInt().coerceIn(0, 100)
    }

  val familyStatus: BondStatus
    get() = BondStatus.fromBond(familyAverageBond)

  val partner: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.PARTNER }

  val mentor: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.TEAMMATE_MENTOR }

  val agent: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.AGENT }

  val headCoach: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.HEAD_COACH }

  val academyCoach: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.ACADEMY_COACH }

  val bestFriend: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.BEST_FRIEND }

  val schoolFriend: RelationshipPerson?
    get() = people.firstOrNull { it.role == RelationshipRole.SCHOOL_FRIEND }
}
