package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AssetArchetypeRepository
import com.example.data.AssetClubRepository
import com.example.data.AssetInjuryDefinitionRepository
import com.example.data.AssetJobRepository
import com.example.data.AssetMomentRepository
import com.example.data.AssetMonthCommentRepository
import com.example.data.AssetNationRepository
import com.example.data.AssetScenarioRepository
import com.example.data.AssetSpecialSkillRepository
import com.example.data.AssetTournamentCatalogRepository
import com.example.data.JsonFileSaveRepository
import com.example.data.db.WorldDatabase
import com.example.data.db.WorldPlayerRepository
import com.example.ui.AppRoute
import com.example.ui.MainViewModel
import com.example.ui.SaveUiStatus
import com.example.ui.screens.LeagueScreen
import com.example.ui.screens.RelationshipsScreen
import com.example.ui.screens.AttributesScreen
import com.example.ui.screens.CareerScreen
import com.example.ui.screens.ClubWheelScreen
import com.example.ui.screens.ContractSummaryScreen
import com.example.ui.screens.CreatePlayerScreen
import com.example.ui.screens.ExpiringOfferDialog
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.InformalChallengeDialog
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.MatchScreen
import com.example.ui.screens.MonthReportScreen
import com.example.ui.screens.OpportunitiesScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.RevealScreen
import com.example.ui.screens.ScenarioScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.screens.SkillRevealScreen
import com.example.ui.screens.StartScreen
import com.example.ui.screens.TournamentHistoryScreen
import com.example.ui.screens.TournamentScreen
import com.example.ui.screens.AerialDrillScreen
import com.example.ui.screens.ConesDrillScreen
import com.example.ui.screens.FinishingDrillScreen
import com.example.ui.screens.FirstTouchDrillScreen
import com.example.ui.screens.SprintsDrillScreen
import com.example.ui.screens.TrophyCabinetScreen
import com.example.ui.screens.WheelScreen
import com.example.ui.screens.WorldGenProgressOverlay
import com.example.domain.model.StrikerDrillType
import com.example.ui.theme.RoadToProTheme

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels {
    val worldDb = WorldDatabase.getInstance(applicationContext)
    MainViewModel.Factory(
      saveRepository = JsonFileSaveRepository(filesDir = applicationContext.filesDir),
      nationRepository = AssetNationRepository(assetManager = applicationContext.assets),
      archetypeRepository = AssetArchetypeRepository(assetManager = applicationContext.assets),
      specialSkillRepository = AssetSpecialSkillRepository(assetManager = applicationContext.assets),
      injuryDefinitionRepository = AssetInjuryDefinitionRepository(assetManager = applicationContext.assets),
      monthCommentRepository = AssetMonthCommentRepository(assetManager = applicationContext.assets),
      momentRepository = AssetMomentRepository(assetManager = applicationContext.assets),
      jobRepository = AssetJobRepository(assetManager = applicationContext.assets),
      tournamentCatalogRepository = AssetTournamentCatalogRepository(assetManager = applicationContext.assets),
      clubRepository = AssetClubRepository(assetManager = applicationContext.assets),
      scenarioRepository = AssetScenarioRepository(assetManager = applicationContext.assets),
      worldPlayerRepository = WorldPlayerRepository(database = worldDb),
    )
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // The school number is held still until its rules are reworked.
    com.example.domain.logic.SchoolRules.frozen = true
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      RoadToProTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        when (uiState.currentRoute) {
          AppRoute.START ->
            StartScreen(
              saveStatus = uiState.saveStatus,
              onNewCareer = viewModel::onNewCareerClicked,
              onContinue = viewModel::onContinueClicked,
            )
          AppRoute.CREATE_PLAYER ->
            CreatePlayerScreen(
              form = uiState.createForm,
              nations = uiState.nations,
              isExistingSaveDamaged = uiState.saveStatus is SaveUiStatus.Damaged,
              onFirstNameChanged = viewModel::onFirstNameChanged,
              onLastNameChanged = viewModel::onLastNameChanged,
              onNationSelected = viewModel::onNationSelected,
              onHometownSelected = viewModel::onHometownSelected,
              onPositionSelected = viewModel::onPositionSelected,
              onCreateClicked = viewModel::onCreateClicked,
              onDismissOverwriteDialog = viewModel::onDismissOverwriteDialog,
              onConfirmOverwrite = viewModel::onConfirmOverwriteAndCreate,
              onBack = viewModel::onNavigateBack,
            )
          AppRoute.SKILL_REVEAL -> {
            val save = uiState.activeSave
            if (save != null) {
              SkillRevealScreen(
                revealId = uiState.skillRevealId,
                save = save,
                specialSkills = uiState.specialSkills,
                onFinished = viewModel::onSkillRevealFinished,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.REVEAL -> {
            val save = uiState.activeSave
            if (save != null) {
              RevealScreen(
                save = save,
                nations = uiState.nations,
                archetypes = uiState.archetypes,
                specialSkills = uiState.specialSkills,
                showRerollDialog = uiState.showRerollDialog,
                saveError = uiState.revealSaveError,
                isBusy = uiState.isRerollingOrContinuing,
                onRerollClicked = viewModel::onRerollClicked,
                onDismissRerollDialog = viewModel::onDismissRerollDialog,
                onConfirmReroll = viewModel::onConfirmReroll,
                onContinueClicked = viewModel::onRevealContinueClicked,
                onBack = viewModel::onNavigateBack,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.WHEEL -> {
            val save = uiState.activeSave
            if (save != null) {
              WheelScreen(
                save = save,
                wheelState = uiState.wheelState,
                onSpinClicked = viewModel::onWheelSpinClicked,
                onRespinClicked = viewModel::onWheelRespinClicked,
                onDismissRespinDialog = viewModel::onDismissRespinDialog,
                onConfirmRespin = viewModel::onConfirmRespin,
                onAcceptClicked = viewModel::onAcceptWheelResultClicked,
                onAnimationFinished = viewModel::onWheelAnimationFinished,
                onBack = viewModel::onNavigateBack,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.CLUB_WHEEL -> {
            val save = uiState.activeSave
            if (save != null) {
              ClubWheelScreen(
                save = save,
                assignedClub = viewModel.clubFor(save),
                wheelState = uiState.clubWheelState,
                onSpinClicked = viewModel::onClubWheelSpinClicked,
                onContinueClicked = viewModel::onClubWheelContinueClicked,
                onAnimationFinished = viewModel::onClubWheelAnimationFinished,
                onBack = viewModel::onNavigateBack,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.CONTINUE -> {
            val save = uiState.activeSave
            if (save != null) {
              CareerScreen(
                save = save,
                currentClub = viewModel.clubFor(save),
                parentClub = viewModel.parentClubFor(save),
                league = viewModel.leagueTableFor(save),
                isBusy = uiState.isSimulatingMonth,
                errorMessage = uiState.careerError,
                unplayedDrillPrompt = uiState.unplayedDrillPrompt,
                onPlanClicked = viewModel::onOpenPlanner,
                onAttributesClicked = { viewModel.onOpenAttributes(initialTab = 0) },
                onSeasonClicked = { viewModel.onOpenAttributes(initialTab = 1) },
                onTournamentsClicked = viewModel::onOpenTournaments,
                onJobsClicked = viewModel::onOpenJobs,
                onOpportunitiesClicked = viewModel::onOpenOpportunities,
                onMessagesClicked = viewModel::onOpenInbox,
                onShopClicked = viewModel::onOpenShop,
                onTrophiesClicked = viewModel::onOpenTrophies,
                onLeagueTableClicked = viewModel::onOpenLeagueTable,
                onRelationshipsClicked = viewModel::onOpenRelationships,
                onPlayersClicked = viewModel::onOpenPlayers,
                onViewSummaryClicked = viewModel::onOpenContractSummary,
                onPlayMonthClicked = viewModel::onPlayMonthClicked,
                onPlayPromptedDrill = viewModel::onPlayPromptedDrill,
                onSkipPromptedDrill = viewModel::onSkipPromptedDrillAndContinue,
                onDismissDrillPrompt = viewModel::onDismissUnplayedDrillPrompt,
                onBack = viewModel::onNavigateBack,
              )
              val pendingChallenge =
                save.proCareer?.activeWeekRun?.pendingChallenge ?: save.activeMonthRun?.pendingChallenge
              if (pendingChallenge != null) {
                InformalChallengeDialog(
                  challenge = pendingChallenge,
                  onContinue = viewModel::onAcknowledgeChallengeClicked,
                )
              } else {
                val expiringOffer = viewModel.expiringOfferFor(save)
                if (expiringOffer != null) {
                  ExpiringOfferDialog(
                    offer = expiringOffer,
                    onAccept = { viewModel.onExpiringOfferAccept(expiringOffer) },
                    onDecline = { viewModel.onExpiringOfferDecline(expiringOffer) },
                    onLater = { viewModel.onExpiringOfferLater(expiringOffer) },
                  )
                }
              }
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.PLANNER -> {
            val save = uiState.activeSave
            if (save != null) {
              PlannerScreen(
                position = save.player.position,
                age = save.player.age,
                plan = viewModel.plannerPlanFor(save),
                expectedEndEnergy = viewModel.expectedEndEnergyFor(save),
                activeJob = viewModel.activeJobFor(save),
                restBonus = com.example.domain.logic.ShopEngine.restDayEnergyBonus(save),
                isProMode = save.proCareer != null,
                drillProgress = save.drillProgress,
                onSetDrillPoints = viewModel::onSetDrillPoints,
                onSetDrillGroup = viewModel::onSetDrillGroup,
                onSetRestPoints = viewModel::onSetRestPoints,
                onSetFriendsAndFamilyPoints = viewModel::onSetFriendsAndFamilyPoints,
                onSetJobPoints = viewModel::onSetJobPoints,
                onSetStreetMatchCount = viewModel::onSetStreetMatchCount,
                onSetInformalChallengeCount = viewModel::onSetInformalChallengeCount,
                onPlayDrill = viewModel::onPlayDrill,
                onSkipDrill = viewModel::onSkipDrill,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.ATTRIBUTES -> {
            val save = uiState.activeSave
            if (save != null) {
              AttributesScreen(
                player = save.player,
                save = save,
                initialTabIndex = uiState.profileInitialTab,
                onBack = viewModel::onReturnFromPlayerProfile,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.MONTH_REPORT -> {
            val report = uiState.activeSave?.lastMonthReport
            if (report != null) {
              MonthReportScreen(
                report = report,
                onContinue = viewModel::onDismissMonthReport,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.MATCH -> {
            val save = uiState.activeSave
            val activeMatch = save?.let { viewModel.getActiveMatch(it) }
            if (save != null && activeMatch != null) {
              val moment = viewModel.getCurrentMoment(activeMatch)
              val contextLine = viewModel.getMomentContextLine(activeMatch)
              val percents =
                if (moment != null) viewModel.getChoicePercents(save, activeMatch, moment)
                else emptyList()
              MatchScreen(
                match = activeMatch,
                currentMoment = moment,
                contextLine = contextLine,
                choicePercents = percents,
                choiceStats = if (moment != null) viewModel.getChoiceStats(save, moment) else emptyList(),
                feedSpeed = save.matchFeedSpeed,
                timerEnabled = save.bigMomentTimerEnabled,
                isBusy = uiState.isSimulatingMonth,
                onKickOff = viewModel::onKickOffMatch,
                onLiveTick = viewModel::onMatchLiveTick,
                onHalfTimeChoiceSelected = viewModel::onHalfTimeChoiceSelected,
                onChoiceSelected = viewModel::onMatchChoiceSelected,
                onToggleSpeed = viewModel::onToggleMatchSpeed,
                onSimRest = viewModel::onMatchSimRest,
                onTimerToggled = viewModel::onMatchTimerToggled,
                onTimerExpired = viewModel::onMatchTimerExpired,
                onContinueAfterMatch = viewModel::onContinueAfterMatch,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.TOURNAMENTS -> {
            val save = uiState.activeSave
            if (save != null) {
              TournamentScreen(
                save = save,
                isBusy = uiState.isSimulatingMonth,
                errorMessage = uiState.tournamentError,
                eligibilityChecker = { offer -> viewModel.evaluateTournamentOfferEligibility(save, offer) },
                onEnterOffer = viewModel::onEnterTournament,
                onSneakIntoOffer = viewModel::onSneakIntoTournament,
                onSelectDayMode = viewModel::onSelectTournamentDayMode,
                onLeaveFinishedTournament = viewModel::onLeaveFinishedTournament,
                onHistoryClicked = viewModel::onOpenTournamentHistory,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.JOBS -> {
            val save = uiState.activeSave
            if (save != null) {
              JobsScreen(
                save = save,
                allJobs = uiState.allJobs,
                isBusy = uiState.isSimulatingMonth,
                onAcceptJob = viewModel::onAcceptJob,
                onQuitJob = viewModel::onQuitJob,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.OPPORTUNITIES -> {
            val save = uiState.activeSave
            if (save != null) {
              OpportunitiesScreen(
                save = save,
                message = uiState.opportunitiesMessage,
                isBusy = uiState.isSimulatingMonth,
                onAcceptProContract = viewModel::onAcceptProContract,
                onAskForMoreWage = viewModel::onAskForMoreWage,
                onAcceptAcademyOffer = viewModel::onAcceptAcademyOffer,
                onStartTrial = viewModel::onStartTrial,
                onPlayTrialDay = viewModel::onPlayTrialDay,
                onAcknowledgeTrialChallenge = viewModel::onAcknowledgeTrialChallenge,
                onDismissFinishedTrial = viewModel::onDismissFinishedTrial,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.CONTRACT_SUMMARY -> {
            val save = uiState.activeSave
            val summary = save?.signedProContract
            if (save != null && summary != null) {
              ContractSummaryScreen(
                playerName = save.player.name,
                summary = summary,
                proCareer = save.proCareer,
                currentClub = viewModel.clubFor(save),
                playerMoney = save.player.money,
                playerHappiness = save.player.happiness,
                onContinueCareer = viewModel::onContinueProCareerClicked,
                onBackToCareer = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.SCENARIO -> {
            val save = uiState.activeSave
            val active = save?.activeScenario
            val definition = save?.let { viewModel.getActiveScenarioDefinition(it) }
            if (save != null && active != null && definition != null) {
              ScenarioScreen(
                scenario = definition,
                activeState = active,
                isChoiceEnabled = { idx -> viewModel.isScenarioChoiceEnabled(save, idx) },
                isBusy = uiState.isSimulatingMonth,
                onChoiceSelected = viewModel::onScenarioChoiceSelected,
                onContinueAfterScenario = viewModel::onContinueAfterScenario,
                onBack = viewModel::onNavigateBack,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.INBOX -> {
            val save = uiState.activeSave
            if (save != null) {
              InboxScreen(
                save = save,
                activeClub = viewModel.clubFor(save),
                parentClub = viewModel.parentClubFor(save),
                isTransferWindow = viewModel.isProTransferWindow(save),
                canRequestLoan = viewModel.canRequestLoan(save),
                canRequestTransfer = viewModel.canRequestTransfer(save),
                canRefuseToPlay = viewModel.canRefuseToPlay(save),
                feedbackMessage = uiState.messagesFeedback,
                isBusy = uiState.isSimulatingMonth || uiState.isProcessingInboxAction,
                onInboxChoiceSelected = viewModel::onInboxChoiceSelected,
                onDismissAgent = viewModel::onDismissAgent,
                onRequestLoan = viewModel::onRequestLoan,
                onRequestTransfer = viewModel::onRequestTransfer,
                onRefuseToPlay = viewModel::onRefuseToPlay,
                onAcceptProOffer = viewModel::onAcceptProOffer,
                onDeclineProOffer = viewModel::onDeclineProOffer,
                onOpenOpportunities = viewModel::onOpenOpportunities,
                onTabOpened = viewModel::onInboxTabOpened,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.SHOP -> {
            val save = uiState.activeSave
            if (save != null) {
              ShopScreen(
                save = save,
                itemStatusProvider = { item -> viewModel.shopItemStatus(save, item) },
                feedbackMessage = uiState.shopFeedback,
                isBusy = uiState.isSimulatingMonth || uiState.isBuyingShopItem,
                onBuyItem = viewModel::onBuyShopItem,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.TOURNAMENT_HISTORY -> {
            val save = uiState.activeSave
            if (save != null) {
              TournamentHistoryScreen(
                history = save.tournamentHistory,
                totals = save.tournamentHistoryTotals,
                onBack = viewModel::onReturnToTournaments,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.LEAGUE_TABLE -> {
            val save = uiState.activeSave
            if (save != null) {
              // The league hub: table, fixtures, top players and your own stats, updated after each match.
              val teamKey = uiState.selectedLeagueTeamKey
              LeagueScreen(
                save = save,
                selectedTeamKey = teamKey,
                onSelectTeam = viewModel::onSelectLeagueTeam,
                season = viewModel.leagueSeasonForTeam(save, teamKey),
                userClubId = save.clubId,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.RELATIONSHIPS -> {
            val save = uiState.activeSave
            val squad = save?.let { viewModel.squadFor(it) }
            if (save != null && squad != null) {
              RelationshipsScreen(
                squad = squad,
                coachTrust = save.coachTrust,
                harmony = save.teammateHarmony,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.PLAYERS -> {
            val save = uiState.activeSave
            val club = save?.let { viewModel.clubFor(it) }
            val squad = save?.clubSquad
            if (save != null && club != null && squad != null) {
              PlayersScreen(
                save = save,
                clubName = club.name,
                squad = squad,
                onPlayerClick = viewModel::onOpenClubPlayerProfile,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.PLAYER_PROFILE -> {
            val save = uiState.activeSave
            val clubPlayer =
              uiState.selectedClubPlayerId?.let { id ->
                save?.clubSquad?.players?.firstOrNull { it.id == id }
              }
            if (save != null && clubPlayer != null) {
              AttributesScreen(
                player = save.player,
                save = null,
                clubPlayer = clubPlayer,
                onBack = viewModel::onReturnFromPlayerProfile,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.TROPHIES -> {
            val save = uiState.activeSave
            if (save != null) {
              TrophyCabinetScreen(
                trophies = save.trophies,
                onBack = viewModel::onReturnToCareer,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.FINISHING_DRILL -> {
            val save = uiState.activeSave
            if (save != null) {
              FinishingDrillScreen(
                level = uiState.activeDrillLevel,
                attributes = save.player.attributes,
                highestUnlockedLevel = save.drillProgress.unlockedLevelFor(StrikerDrillType.FINISHING),
                onFinished = viewModel::onFinishFinishingDrill,
                onSkip = viewModel::onSkipActiveFinishingDrill,
                onBack = viewModel::onExitFinishingDrill,
              )
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
          AppRoute.STRIKER_DRILL -> {
            val save = uiState.activeSave
            if (save != null) {
              val drillType = uiState.activeDrillType
              val unlocked = save.drillProgress.unlockedLevelFor(drillType)
              when (drillType) {
                StrikerDrillType.AERIAL ->
                  AerialDrillScreen(
                    level = uiState.activeDrillLevel,
                    attributes = save.player.attributes,
                    highestUnlockedLevel = unlocked,
                    onFinished = viewModel::onFinishActiveDrill,
                    onSkip = viewModel::onSkipActiveDrill,
                    onBack = viewModel::onExitFinishingDrill,
                  )
                StrikerDrillType.FIRST_TOUCH ->
                  FirstTouchDrillScreen(
                    level = uiState.activeDrillLevel,
                    attributes = save.player.attributes,
                    highestUnlockedLevel = unlocked,
                    onFinished = viewModel::onFinishActiveDrill,
                    onSkip = viewModel::onSkipActiveDrill,
                    onBack = viewModel::onExitFinishingDrill,
                  )
                StrikerDrillType.CONES ->
                  ConesDrillScreen(
                    level = uiState.activeDrillLevel,
                    attributes = save.player.attributes,
                    highestUnlockedLevel = unlocked,
                    onFinished = viewModel::onFinishActiveDrill,
                    onSkip = viewModel::onSkipActiveDrill,
                    onBack = viewModel::onExitFinishingDrill,
                  )
                StrikerDrillType.SPRINTS ->
                  SprintsDrillScreen(
                    level = uiState.activeDrillLevel,
                    attributes = save.player.attributes,
                    highestUnlockedLevel = unlocked,
                    onFinished = viewModel::onFinishActiveDrill,
                    onSkip = viewModel::onSkipActiveDrill,
                    onBack = viewModel::onExitFinishingDrill,
                  )
                StrikerDrillType.FINISHING ->
                  FinishingDrillScreen(
                    level = uiState.activeDrillLevel,
                    attributes = save.player.attributes,
                    highestUnlockedLevel = unlocked,
                    onFinished = viewModel::onFinishFinishingDrill,
                    onSkip = viewModel::onSkipActiveFinishingDrill,
                    onBack = viewModel::onExitFinishingDrill,
                  )
              }
            } else {
              StartScreen(
                saveStatus = uiState.saveStatus,
                onNewCareer = viewModel::onNewCareerClicked,
                onContinue = viewModel::onContinueClicked,
              )
            }
          }
        }
        WorldGenProgressOverlay(
          state = uiState.worldGenState,
          onDismissReport = viewModel::onDismissWorldGenReport,
        )
      }
    }
  }
}
