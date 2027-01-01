package com.example.domain.model

import com.squareup.moshi.JsonClass

const val ENGLAND_MIN_PRO_AGE: Int = 17
const val DEFAULT_MIN_PRO_AGE: Int = 16
const val PROMISE_AGE: Int = 15
const val ACADEMY_RELEASE_AGE: Int = 20
const val U21_PRO_MAX_AGE: Int = 22
const val TRIAL_RETRY_MONTHS: Int = 6
const val INVITE_VALID_MONTHS: Int = 2
const val LEAGUE_MATCHES_PER_MONTH: Int = 4
const val LEAGUE_MATCH_ENERGY_COST: Int = 14
const val TRIAL_DAY_ENERGY_COST: Int = 10

enum class ClubTier(
  val displayName: String,
  val levelOffset: Double,
  val trialRatingThreshold: Double,
  val baseMonthlyWage: Long,
  val academyTrainingMultiplier: Double,
) {
  C("Local (C)", 0.0, 6.3, 3_000L, 1.0),
  B("Mid-tier (B)", 1.5, 6.8, 12_000L, 1.25),
  A("High-tier (A)", 3.0, 7.3, 40_000L, 1.5);

  fun toAcademyTier(): AcademyTier =
    when (this) {
      A -> AcademyTier.HIGH
      B -> AcademyTier.MID
      C -> AcademyTier.HOME_TEAM
    }

  companion object {
    fun fromAcademyTier(tier: AcademyTier?): ClubTier? =
      when (tier) {
        AcademyTier.HIGH -> A
        AcademyTier.MID -> B
        AcademyTier.HOME_TEAM -> C
        AcademyTier.NONE, null -> null
      }
  }
}

data class ClubDefinition(
  val id: String,
  val name: String,
  val nationId: String,
  val tier: ClubTier,
  val localCity: String? = null,
  val midGroup: Int? = null,
  val levelOffset: Double? = null,
  val legacy: Boolean = false,
) {
  val effectiveLevelOffset: Double
    get() = levelOffset ?: tier.levelOffset
}

data class ClubWheelOption(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val weight: Int,
  val isLocal: Boolean,
  val startAngleDeg: Float,
  val sweepAngleDeg: Float,
)

enum class AgeGroup(val displayName: String, val minAge: Int) {
  U13("U13", 12),
  U15("U15", 13),
  U16("U16", 15),
  U19("U19", 16),
  U21("U21", 19);

  fun nextGroup(): AgeGroup? =
    when (this) {
      U13 -> U15
      U15 -> U16
      U16 -> U19
      U19 -> U21
      U21 -> null
    }

  fun previousGroup(): AgeGroup? =
    when (this) {
      U13 -> null
      U15 -> U13
      U16 -> U15
      U19 -> U16
      U21 -> U19
    }

  companion object {
    fun forAge(age: Int): AgeGroup =
      when {
        age <= 12 -> U13
        age <= 14 -> U15
        age == 15 -> U16
        age <= 18 -> U19
        else -> U21
      }

    fun effectiveStrengthAge(playerAge: Int, playingGroup: AgeGroup): Int =
      maxOf(playerAge, playingGroup.minAge)

    fun canPlayU21(age: Int, hasProContract: Boolean): Boolean =
      if (hasProContract) age < U21_PRO_MAX_AGE else age < ACADEMY_RELEASE_AGE
  }
}

@JsonClass(generateAdapter = true)
data class AcademyGameEntry(
  val goals: Int = 0,
  val assists: Int = 0,
  val rating: Double = 6.0,
  val ageGroup: AgeGroup = AgeGroup.U13,
)

data class TrialOpportunity(
  val id: String,
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val monthDate: String,
  val expiresDate: String,
  val cost: Long,
  val ageGroup: AgeGroup,
  val isInvite: Boolean,
  val isForeign: Boolean,
)

data class ClubOffer(
  val id: String,
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val isProContract: Boolean,
  val monthlyWage: Long = 0L,
  val askedForMore: Boolean = false,
  val isPromiseHonoured: Boolean = false,
  val offeredDate: String = "2027-01-01",
)

data class ForeignWatchEntry(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val addedAtAge: Int,
)

data class ActiveTrialState(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val ageGroup: AgeGroup,
  val currentDay: Int = 1,
  val dayRatings: List<Double> = emptyList(),
  val seed: Long,
  val pendingMatch: ActiveMatchState? = null,
  val pendingChallenge: ActiveChallengeState? = null,
  val finished: Boolean = false,
  val accepted: Boolean = false,
  val rejectionReason: String? = null,
  val lastDaySummary: String? = null,
) {
  val averageRating: Double
    get() = if (dayRatings.isEmpty()) 0.0 else dayRatings.average()
}

data class ContractSummary(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: ClubTier,
  val monthlyWage: Long,
  val signedAge: Int,
  val signedDate: String,
  val totalMatchesPlayed: Int,
  val totalTrophiesWon: Int,
  val bestRating: Double,
  val reputation: Int,
  val finalSchool: Int,
  val finalHappiness: Int,
)
