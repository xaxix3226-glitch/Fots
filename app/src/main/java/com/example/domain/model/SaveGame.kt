package com.example.domain.model

const val CURRENT_SAVE_SCHEMA_VERSION: Int = 24

data class SaveGame(
  val schemaVersion: Int = CURRENT_SAVE_SCHEMA_VERSION,
  val savedAtIso: String,
  val player: Player,
  val rerollUsed: Boolean = false,
  val revealCompleted: Boolean = true,
  val respinUsed: Boolean = false,
  val wheelAccepted: Boolean = false,
  val trainingPlan: MonthlyPlan = MonthlyPlan.defaultRest(),
  val neglectStreaks: Map<AttributeGroup, Int> = emptyMap(),
  val lastMonthReport: MonthReport? = null,
  val showingMonthReport: Boolean = false,
  // Stage 6 persisted state
  val recentMatchRatings: List<Double> = emptyList(),
  val daysSinceLastMatch: Int = 0,
  val schoolFractionCarry: Double = 0.0,
  val tournamentsBlockedBySchool: Boolean = false,
  val activeJobId: String? = null,
  val jobOffers: List<String> = emptyList(),
  val tournamentOffers: List<TournamentOffer> = emptyList(),
  val activeTournament: ActiveTournamentState? = null,
  val activeTournamentMatch: ActiveMatchState? = null,
  val activeMonthRun: ActiveMonthRun? = null,
  val bigMomentTimerEnabled: Boolean = false,
  val offersInitializedForDate: String? = null,
  // Stage 7 persisted state
  val clubId: String? = null,
  val coachTrust: Int = 50,
  val teammateHarmony: Int = 50,
  val academyWarningActive: Boolean = false,
  val lastClubAgeGroup: AgeGroup? = null,
  val openTrials: List<TrialOpportunity> = emptyList(),
  val trialInvites: List<TrialOpportunity> = emptyList(),
  val trialCooldowns: Map<String, String> = emptyMap(),
  val academyOffers: List<ClubOffer> = emptyList(),
  val proContractOffer: ClubOffer? = null,
  val proPromiseClubId: String? = null,
  val foreignWatchlist: List<ForeignWatchEntry> = emptyList(),
  val age15OpenTrialGranted: Boolean = false,
  val activeTrial: ActiveTrialState? = null,
  val signedProContract: ContractSummary? = null,
  val totalMatchesPlayed: Int = 0,
  val totalTrophiesWon: Int = 0,
  val bestMatchRating: Double = 0.0,
  val scoutNotices: List<String> = emptyList(),
  val lastSeasonYearChecked: Int? = null,
  val offersV7InitializedForDate: String? = null,
  // Stage 8 persisted state
  val seenScenarioIds: List<String> = emptyList(),
  val followUpQueue: List<QueuedFollowUp> = emptyList(),
  val activeScenario: ActiveScenarioState? = null,
  val nextMatchSuccessMod: Int = 0,
  val scenarioRolledForDate: String? = null,
  // Prompt 11 persisted state
  val customClub: ClubDefinition? = null,
  val clubWheelOptions: List<ClubWheelOption> = emptyList(),
  val clubWheelCompleted: Boolean = false,
  // Prompt 12 persisted state
  val matchFeedSpeed: Int = 1,
  // Prompt 13 persisted state
  val proCareer: ProCareerState? = null,
  // Prompt 14 persisted state
  val trophies: List<TrophyEntry> = emptyList(),
  val monthTally: PlayerTally = PlayerTally(),
  val seasonTally: PlayerTally = PlayerTally(),
  val careerTally: PlayerTally = PlayerTally(),
  val seasonHistory: List<SeasonRecord> = emptyList(),
  val academyLeague: AcademyLeague? = null,
  val attributeBaseline: AttributeBaseline? = null,
  val shopState: ShopState = ShopState(),
  val relationships: RelationshipState = RelationshipState(),
  val inbox: InboxState = InboxState(),
  val academyWeeklyState: AcademyWeeklyState = AcademyWeeklyState(),
  val leagueSeason: LeagueSeasonRecord? = null,
  val lastCompletedLeagueSeason: LeagueSeasonRecord? = null,
  val tournamentHistory: List<TournamentHistoryRecord> = emptyList(),
  val tournamentHistoryTotals: TournamentHistoryTotals = TournamentHistoryTotals(),
  val activeAcademyWeekRun: ActiveAcademyWeekRun? = null,
  val playingAgeGroup: AgeGroup? = null,
  val recentAcademyGames: List<AcademyGameEntry> = emptyList(),
  val promotionInviteGroup: AgeGroup? = null,
  val promotionQualifyingMonths: Int = 0,
  val drillProgress: DrillProgressState = DrillProgressState(),
  val clubSquad: ClubSquadState? = null,
  val marketValue: Long = 0L,
  val marketValueHistory: List<MarketValueEntry> = emptyList(),
  val lastMarketValuePeriod: String = "",
  val worldSeeded: Boolean = false,
  val lastOffSeasonBatchKey: String = "",
  val leagueSeasons: Map<String, LeagueSeasonRecord> = emptyMap(),
) {
  init {
    require(schemaVersion >= 1) { "schemaVersion must be >= 1, got $schemaVersion" }
    require(savedAtIso.isNotBlank()) { "savedAtIso must not be blank" }
    require(neglectStreaks.values.all { it >= 0 }) { "neglectStreaks values must be >= 0" }
    require(daysSinceLastMatch >= 0) { "daysSinceLastMatch must be >= 0" }
    require(coachTrust in 0..100) { "coachTrust must be 0..100, got $coachTrust" }
    require(teammateHarmony in 0..100) { "teammateHarmony must be 0..100, got $teammateHarmony" }
    require(nextMatchSuccessMod in NEXT_MATCH_MOD_MIN..NEXT_MATCH_MOD_MAX) {
      "nextMatchSuccessMod must be $NEXT_MATCH_MOD_MIN..$NEXT_MATCH_MOD_MAX, got $nextMatchSuccessMod"
    }
    require(matchFeedSpeed == 1 || matchFeedSpeed == 2) {
      "matchFeedSpeed must be 1 or 2, got $matchFeedSpeed"
    }
  }

  val currentForm: FormLevel
    get() =
      if (daysSinceLastMatch >= FORM_DECAY_DAYS) {
        FormLevel.AVERAGE
      } else {
        FormLevel.fromRatings(recentMatchRatings)
      }

  val effectivePlayingAgeGroup: AgeGroup
    get() = maxOf(playingAgeGroup ?: lastClubAgeGroup ?: AgeGroup.forAge(player.age), AgeGroup.forAge(player.age))

  fun leagueSeasonFor(teamKey: String): LeagueSeasonRecord? =
    leagueSeasons[teamKey] ?: if (teamKey == effectivePlayingAgeGroup.name || (teamKey == "SENIOR" && (proCareer != null || signedProContract != null))) leagueSeason else null

  fun setLeagueSeasonFor(teamKey: String, season: LeagueSeasonRecord): SaveGame {
    val isUserTeam = teamKey == effectivePlayingAgeGroup.name || (teamKey == "SENIOR" && (proCareer != null || signedProContract != null))
    return copy(
      leagueSeasons = leagueSeasons + (teamKey to season),
      leagueSeason = if (isUserTeam) season else leagueSeason,
    )
  }
}
