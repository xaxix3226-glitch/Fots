package com.example.domain.model

const val PRO_WEEKLY_SLOT_COUNT: Int = 4
const val PRO_WEEKLY_ENERGY_RECOVERY: Int = 25
const val PRO_MATCH_ENERGY_COST: Int = 14
const val PRO_AUTOMATIC_TEAM_TRAIN_ENERGY: Int = 11
const val PRO_NEGLECT_THRESHOLD_WEEKS: Int = 12
const val PRO_CAREER_END_AGE: Int = 23

enum class ProRole(val displayName: String) {
  YOUTH("Youth"),
  BACKUP("Backup"),
  ROTATION("Rotation"),
  STARTER("Starter"),
}

enum class ProMessageType {
  INFO,
  TRANSFER_OFFER,
  LOAN_OFFER,
  RENEWAL_OFFER,
  FREE_AGENT_OFFER,
}

data class ProMessage(
  val id: String,
  val title: String,
  val body: String,
  val type: ProMessageType,
  val dateLabel: String,
  val unread: Boolean = true,
  val clubId: String? = null,
  val clubName: String? = null,
  val nationId: String? = null,
  val tier: ClubTier? = null,
  val midGroup: Int? = null,
  val monthlyWage: Long = 0L,
  val contractYears: Int = 0,
  val expiresAtWindowClose: Boolean = false,
  val actionSeed: Long = 0L,
) {
  val isOffer: Boolean
    get() = type != ProMessageType.INFO
}

data class ActiveProWeekRun(
  val startDate: String,
  val weekNumber: Int,
  val periodLabel: String,
  val isOffSeason: Boolean,
  val orderedSlots: List<PlanSlot> = emptyList(),
  val nextSlotIndex: Int = 0,
  val startEnergyAfterRecovery: Int,
  val executedTrainingSlots: Map<AttributeGroup, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<Injury> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: AttributeKey? = null,
  val startAttributesSnapshot: Map<AttributeKey, Int> = emptyMap(),
  val seed: Long = 0L,
  val stepCounter: Int = 0,
  val pendingChallenge: ActiveChallengeState? = null,
  val pendingMatch: ActiveMatchState? = null,
  val leagueMatchEvaluated: Boolean = false,
  val leagueMatchPlayed: Boolean = false,
  val didStartMatch: Boolean = false,
  val wasFitForSelection: Boolean = false,
  val matchSummaryLine: String? = null,
  val monthFriendsSlots: Int = 0,
  val monthBigSuccesses: Int = 0,
  val reputationDelta: Int = 0,
  val challengesPlayed: Int = 0,
  val effortWeeklyApplied: Boolean = false,
  val challengesRemaining: Int = 0,
)

data class ProCareerState(
  val activeClubId: String? = null,
  val parentClubId: String? = null,
  val loanEndMonth: Int? = null,
  val parentCoachTrust: Int = 50,
  val monthlyWage: Long = 0L,
  val contractEndYear: Int,
  val role: ProRole = ProRole.YOUTH,
  val currentWeek: Int = 1,
  val introCompleted: Boolean = false,
  val careerCompletedAt23: Boolean = false,
  val weeklySlots: List<PlanSlot> = List(PRO_WEEKLY_SLOT_COUNT) { PlanSlot.REST },
  val groupIntensities: Map<AttributeGroup, TrainingIntensity> = AttributeGroup.entries.associateWith { TrainingIntensity.NORMAL },
  val specialisedGroup: AttributeGroup? = null,
  val neglectWeekStreaks: Map<AttributeGroup, Int> = emptyMap(),
  val fitWeekStarts: List<Boolean> = emptyList(),
  val loanMatchRatings: List<Double> = emptyList(),
  val teenFirstTeamRatings: List<Double> = emptyList(),
  val rivalInjuryWeeksLeft: Int = 0,
  val trustLostToInjury: Int = 0,
  val refusingToPlay: Boolean = false,
  val transferRequested: Boolean = false,
  val loanRequestedThisWindow: Boolean = false,
  val frozenOutNotified: Boolean = false,
  val offSeasonCoachRolledYear: Int? = null,
  val windowOffersGeneratedForDate: String? = null,
  val freeAgentOffersGeneratedForDate: String? = null,
  val renewalOfferedForContractEndYear: Int? = null,
  val lastMatchMonthCount: Int = 0,
  val messages: List<ProMessage> = emptyList(),
  val clubsPlayedFor: List<String> = emptyList(),
  val rolesHeld: List<ProRole> = listOf(ProRole.YOUTH),
  val highestTierReached: ClubTier? = null,
  val highestLevelReached: Int = 0,
  val proMatchesPlayed: Int = 0,
  val proStarts: Int = 0,
  val proGoals: Int = 0,
  val proAssists: Int = 0,
  val happinessFractionCarry: Double = 0.0,
  val activeWeekRun: ActiveProWeekRun? = null,
) {
  init {
    require(monthlyWage >= 0L) { "monthlyWage must be >= 0, got $monthlyWage" }
    require(currentWeek in 0..4) { "currentWeek must be 0..4, got $currentWeek" }
    require(rivalInjuryWeeksLeft >= 0) { "rivalInjuryWeeksLeft must be >= 0" }
    require(trustLostToInjury >= 0) { "trustLostToInjury must be >= 0" }
  }

  val unreadCount: Int
    get() = messages.count { it.unread }

  val isOnLoan: Boolean
    get() = parentClubId != null

  val isFreeAgent: Boolean
    get() = activeClubId == null

  val contractClubId: String?
    get() = parentClubId ?: activeClubId

  fun intensityFor(group: AttributeGroup): TrainingIntensity =
    groupIntensities[group] ?: TrainingIntensity.NORMAL

  fun sanitizedForPosition(position: Position): ProCareerState {
    val cleanSlots =
      weeklySlots.map { slot ->
        when {
          slot.type == SlotActivityType.TRAIN && slot.group == AttributeGroup.GOALKEEPING && !position.isGoalkeeper ->
            PlanSlot.REST
          slot.type == SlotActivityType.STUDY ||
            slot.type == SlotActivityType.JOB ||
            slot.type == SlotActivityType.STREET_MATCH ->
            PlanSlot.REST
          else -> slot
        }
      }
    val cleanSpec =
      if (specialisedGroup == AttributeGroup.GOALKEEPING && !position.isGoalkeeper) null
      else specialisedGroup
    val fullIntensities =
      AttributeGroup.entries.associateWith { group ->
        groupIntensities[group] ?: TrainingIntensity.NORMAL
      }
    return copy(
      weeklySlots = cleanSlots,
      groupIntensities = fullIntensities,
      specialisedGroup = cleanSpec,
    )
  }
}
