package com.example.ui

import com.example.domain.logic.AcademyLeagueTable
import com.example.domain.model.AcademyLeague
import com.example.domain.logic.Squad
import com.example.domain.logic.CoreAttribute
import com.example.domain.logic.withSeasonBaseline
import com.example.domain.logic.SquadBuilder
import com.example.ui.screens.UnplayedDrillPrompt
import com.example.ui.screens.WorldGenProgressState
import com.example.ui.screens.firstUnplayedStrikerDrill
import com.example.data.db.WorldPlayerRepository
import com.example.domain.logic.WorldPlayerGenerator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.valueOf
import com.example.domain.logic.AcademyWeeklyEngine
import com.example.domain.logic.ClubWheel
import com.example.domain.logic.EffortPlannerEngine
import com.example.domain.logic.InboxEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MonthSimulator
import com.example.domain.logic.PlayerGenerator
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.ShopEngine
import com.example.domain.logic.ShopItemStatus
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.logic.LeagueAndRivalsEngine
import com.example.domain.logic.Stage8Engine
import com.example.domain.logic.StartingWheel
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.AcademyTier
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxTab
import com.example.domain.model.ShopItemId
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.AgeGroup
import com.example.domain.model.Archetype
import com.example.domain.model.AttributeGroup
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.DRILL_EFFORT_MAX
import com.example.domain.model.HalfTimeChoice
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.JOB_EFFORT_MAX
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.JobDefinition
import com.example.domain.model.MONTHLY_EFFORT_BUDGET
import com.example.domain.model.MatchMoment
import com.example.domain.model.MatchPhase
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.NameValidationResult
import com.example.domain.model.Nation
import com.example.domain.model.PlayerNameValidator
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.ScenarioDefinition
import com.example.domain.model.SpecialSkill
import com.example.domain.model.STREET_MATCH_EFFORT_COST
import com.example.domain.model.INFORMAL_CHALLENGE_EFFORT_COST
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.domain.model.TrialOpportunity
import com.example.domain.repository.ArchetypeRepository
import com.example.domain.repository.ClubRepository
import com.example.domain.repository.InjuryDefinitionRepository
import com.example.domain.repository.JobRepository
import com.example.domain.repository.MomentRepository
import com.example.domain.repository.MonthCommentRepository
import com.example.domain.repository.NationRepository
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveRepository
import com.example.domain.repository.SaveWriteResult
import com.example.domain.repository.ScenarioRepository
import com.example.domain.repository.SpecialSkillRepository
import com.example.domain.repository.TournamentCatalogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

enum class AppRoute {
  START,
  CREATE_PLAYER,
  SKILL_REVEAL,
  REVEAL,
  WHEEL,
  CLUB_WHEEL,
  CONTINUE,
  PLANNER,
  ATTRIBUTES,
  MONTH_REPORT,
  MATCH,
  TOURNAMENTS,
  JOBS,
  OPPORTUNITIES,
  CONTRACT_SUMMARY,
  SCENARIO,
  INBOX,
  SHOP,
  TOURNAMENT_HISTORY,
  TROPHIES,
  LEAGUE_TABLE,
  RELATIONSHIPS,
  PLAYERS,
  PLAYER_PROFILE,
  FINISHING_DRILL,
  STRIKER_DRILL,
}

sealed interface SaveUiStatus {
  data object Loading : SaveUiStatus
  data object Absent : SaveUiStatus
  data object Available : SaveUiStatus
  data class Damaged(val reason: String) : SaveUiStatus
}

data class CreatePlayerFormState(
  val firstNameInput: String = "",
  val firstNameTouched: Boolean = false,
  val lastNameInput: String = "",
  val lastNameTouched: Boolean = false,
  val selectedNationId: String? = null,
  val selectedHometown: String? = null,
  val selectedPosition: Position? = null,
  val showOverwriteDialog: Boolean = false,
  val isSaving: Boolean = false,
  val saveError: String? = null,
) {
  val firstNameValidation: NameValidationResult
    get() = PlayerNameValidator.validatePart(firstNameInput)

  val lastNameValidation: NameValidationResult
    get() = PlayerNameValidator.validatePart(lastNameInput)

  val isFormValid: Boolean
    get() =
      firstNameValidation is NameValidationResult.Valid &&
        lastNameValidation is NameValidationResult.Valid &&
        selectedNationId != null &&
        !selectedHometown.isNullOrBlank() &&
        selectedPosition != null
}

data class WheelUiState(
  val isSaving: Boolean = false,
  val isSpinning: Boolean = false,
  val targetRotationDeg: Float = 0f,
  val spinRequestId: Int = 0,
  val showResult: Boolean = false,
  val showRespinDialog: Boolean = false,
  val error: String? = null,
)

data class ClubWheelUiState(
  val isSaving: Boolean = false,
  val isSpinning: Boolean = false,
  val targetRotationDeg: Float = 0f,
  val spinRequestId: Int = 0,
  val showResult: Boolean = false,
  val error: String? = null,
)

data class MainUiState(
  val currentRoute: AppRoute = AppRoute.START,
  val saveStatus: SaveUiStatus = SaveUiStatus.Loading,
  val activeSave: SaveGame? = null,
  val nations: List<Nation> = emptyList(),
  val archetypes: List<Archetype> = emptyList(),
  val specialSkills: List<SpecialSkill> = emptyList(),
  val allJobs: List<JobDefinition> = emptyList(),
  val allClubs: List<ClubDefinition> = emptyList(),
  val createForm: CreatePlayerFormState = CreatePlayerFormState(),
  val showRerollDialog: Boolean = false,
  val revealSaveError: String? = null,
  val isRerollingOrContinuing: Boolean = false,
  val skillRevealId: Int = 0,
  val wheelState: WheelUiState = WheelUiState(),
  val clubWheelState: ClubWheelUiState = ClubWheelUiState(),
  val isSimulatingMonth: Boolean = false,
  val careerError: String? = null,
  val tournamentError: String? = null,
  val opportunitiesMessage: String? = null,
  val messagesFeedback: String? = null,
  val shopFeedback: String? = null,
  val isBuyingShopItem: Boolean = false,
  val isProcessingInboxAction: Boolean = false,
  val activeDrillSlotIndex: Int = 0,
  val activeDrillType: StrikerDrillType = StrikerDrillType.FINISHING,
  val activeDrillLevel: Int = 1,
  val selectedClubPlayerId: String? = null,
  val openedProfileFromPlayers: Boolean = false,
  val profileInitialTab: Int = 0,
  val unplayedDrillPrompt: UnplayedDrillPrompt? = null,
  val drillPromptDismissedMonthKey: String? = null,
  val worldGenState: WorldGenProgressState = WorldGenProgressState(),
  val selectedLeagueTeamKey: String = "U15",
)

class MainViewModel(
  private val saveRepository: SaveRepository,
  private val nationRepository: NationRepository,
  private val archetypeRepository: ArchetypeRepository,
  private val specialSkillRepository: SpecialSkillRepository,
  private val injuryDefinitionRepository: InjuryDefinitionRepository,
  private val monthCommentRepository: MonthCommentRepository,
  private val momentRepository: MomentRepository,
  private val jobRepository: JobRepository,
  private val tournamentCatalogRepository: TournamentCatalogRepository,
  private val clubRepository: ClubRepository,
  private val scenarioRepository: ScenarioRepository,
  private val worldPlayerRepository: WorldPlayerRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private var generator: PlayerGenerator? = null
  private var monthSimulator: MonthSimulator? = null
  private var stage6Coordinator: Stage6MonthCoordinator? = null
  private var stage7Engine: Stage7Engine? = null
  private var stage8Engine: Stage8Engine? = null
  private var proCareerEngine: ProCareerEngine? = null
  private var matchEngine: MatchEngine? = null

  init {
    loadInitialData()
  }

  private fun loadInitialData() {
    viewModelScope.launch {
      val nations = nationRepository.getNations()
      val archetypes = archetypeRepository.getArchetypes()
      val skills = specialSkillRepository.getSpecialSkills()
      val injuryDefinitions: List<InjuryDefinition> = injuryDefinitionRepository.getInjuryDefinitions()
      val commentTemplates: List<MonthCommentTemplate> = monthCommentRepository.getCommentTemplates()
      val moments = momentRepository.getMoments()
      val jobs = jobRepository.getJobs()
      val tournamentCatalog = tournamentCatalogRepository.getTournamentCatalog()
      val clubs = clubRepository.getClubs()
      val scenarios = scenarioRepository.getScenarios()
      generator = PlayerGenerator(archetypes = archetypes, specialSkills = skills)
      monthSimulator =
        MonthSimulator(
          specialSkills = skills,
          injuryDefinitions = injuryDefinitions,
          commentTemplates = commentTemplates,
        )
      val engine =
        MatchEngine(
          moments = moments,
          commentary = tournamentCatalog.commentary,
          specialSkills = skills,
          injuryDefinitions = injuryDefinitions,
          randomMoments = true,
        )
      matchEngine = engine
      val s7 =
        Stage7Engine(
          clubs = clubs,
          archetypes = archetypes,
          specialSkills = skills,
        )
      stage7Engine = s7
      val s8 =
        Stage8Engine(
          scenarios = scenarios,
          injuryDefinitions = injuryDefinitions,
          specialSkills = skills,
          stage7Engine = s7,
        )
      stage8Engine = s8
      proCareerEngine =
        ProCareerEngine(
          specialSkills = skills,
          injuryDefinitions = injuryDefinitions,
          commentTemplates = commentTemplates,
          matchEngine = engine,
          stage7Engine = s7,
        )
      stage6Coordinator =
        Stage6MonthCoordinator(
          specialSkills = skills,
          injuryDefinitions = injuryDefinitions,
          commentTemplates = commentTemplates,
          jobs = jobs,
          tournamentCatalog = tournamentCatalog,
          matchEngine = engine,
          stage7Engine = s7,
          stage8Engine = s8,
        )
      _uiState.update {
        it.copy(
          nations = nations,
          archetypes = archetypes,
          specialSkills = skills,
          allJobs = jobs,
          allClubs = clubs,
        )
      }
      refreshSaveStatusInternal()
    }
  }

  fun refreshSaveStatus() {
    viewModelScope.launch {
      refreshSaveStatusInternal()
    }
  }

  private suspend fun refreshSaveStatusInternal() {
    when (val result = saveRepository.loadSave()) {
      is SaveLoadResult.NoSave ->
        _uiState.update {
          it.copy(
            saveStatus = SaveUiStatus.Absent,
            activeSave = null,
          )
        }
      is SaveLoadResult.Valid -> {
        val loaded = result.save
        val s7 = stage7Engine
        val backfilled =
          if (s7 != null) s7.backfillClubIfNeeded(loaded, currentUtcIsoTimestamp()) else loaded
        val migrated = migrateOrSeedWorldForSave(backfilled, preserveExistingClub = true)
        if (migrated !== loaded) {
          saveRepository.writeSave(migrated)
        }
        _uiState.update {
          it.copy(
            saveStatus = SaveUiStatus.Available,
            activeSave = migrated,
          )
        }
      }
      is SaveLoadResult.Corrupted ->
        _uiState.update {
          it.copy(
            saveStatus = SaveUiStatus.Damaged(result.reason),
            activeSave = null,
          )
        }
    }
  }

  fun onNewCareerClicked() {
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.CREATE_PLAYER,
        createForm = CreatePlayerFormState(),
      )
    }
  }

  fun onContinueClicked() {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.saveStatus !is SaveUiStatus.Available) return

    when {
      !save.revealCompleted ->
        _uiState.update {
          it.copy(
            currentRoute = AppRoute.REVEAL,
            showRerollDialog = false,
            revealSaveError = null,
          )
        }
      !save.wheelAccepted ->
        openWheelFromSavedState(save)
      !save.clubWheelCompleted ->
        openClubWheelFromSavedState(save)
      save.activeTournamentMatch != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      save.activeTrial?.pendingMatch != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      save.activeTrial != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.OPPORTUNITIES, opportunitiesMessage = null) }
      save.proCareer?.activeWeekRun?.pendingMatch != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      save.proCareer?.activeWeekRun?.pendingChallenge != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.CONTINUE, careerError = null) }
      save.proCareer?.activeWeekRun != null ->
        resumeProRun(save)
      save.proCareer == null && save.activeScenario != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.SCENARIO, careerError = null) }
      save.proCareer == null && save.activeAcademyWeekRun?.pendingMatch != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      save.proCareer == null && save.activeAcademyWeekRun?.pendingChallenge != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.CONTINUE, careerError = null) }
      save.proCareer == null && save.activeAcademyWeekRun != null ->
        resumeMonthRun(save)
      save.proCareer == null && save.activeMonthRun?.pendingMatch != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      save.proCareer == null && save.activeMonthRun?.pendingChallenge != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.CONTINUE, careerError = null) }
      save.proCareer == null && save.activeMonthRun != null ->
        resumeMonthRun(save)
      save.showingMonthReport && save.lastMonthReport != null ->
        _uiState.update { it.copy(currentRoute = AppRoute.MONTH_REPORT, careerError = null) }
      save.proCareer?.careerCompletedAt23 == true ->
        _uiState.update { it.copy(currentRoute = AppRoute.CONTRACT_SUMMARY, careerError = null) }
      save.signedProContract != null && save.proCareer?.introCompleted != true ->
        _uiState.update { it.copy(currentRoute = AppRoute.CONTRACT_SUMMARY, careerError = null) }
      else ->
        openCareerEnsuringOffers(save)
    }
  }

  private fun syncClubSquad(save: SaveGame): SaveGame {
    val club = stage7Engine?.getClub(save)
    val withSquad = com.example.domain.logic.ClubSquadEngine.ensureClubSquad(save, club, _uiState.value.archetypes)
    val updated = com.example.domain.logic.ClubSquadEngine.updateMarketValuesIfDue(withSquad, club)
    val squad = updated.clubSquad
    val repo = worldPlayerRepository
    if (repo != null && squad != null && updated !== save) {
      val seasonYear = updated.player.gameDate.take(4).toIntOrNull() ?: 2027
      viewModelScope.launch { repo.syncClubSquad(squad, seasonYear) }
    }
    return updated
  }

  fun onDismissWorldGenReport() {
    _uiState.update { it.copy(worldGenState = it.worldGenState.copy(reportMessage = null)) }
  }

  private suspend fun migrateOrSeedWorldForSave(
    save: SaveGame,
    preserveExistingClub: Boolean,
  ): SaveGame {
    val repo = worldPlayerRepository ?: return save
    if (!save.clubWheelCompleted && !save.wheelAccepted) return save
    val seeded = repo.isWorldSeeded()
    val userClub = stage7Engine?.getClub(save)
    if (!seeded || !save.worldSeeded) {
      val allClubs = _uiState.value.allClubs
      val archetypes = _uiState.value.archetypes
      _uiState.update {
        it.copy(worldGenState = WorldGenProgressState(isRunning = true, progress = 0f, stageLabel = "Starting…"))
      }
      val result =
        repo.generateAndSeedWorld(
          save = save,
          allClubs = allClubs,
          userClub = userClub,
          archetypes = archetypes,
          preserveExistingUserClubSquad = preserveExistingClub,
          onProgress = { progress, label ->
            _uiState.update {
              it.copy(worldGenState = WorldGenProgressState(isRunning = true, progress = progress, stageLabel = label))
            }
          },
        )
      val loadedSquad =
        if (userClub != null) {
          repo.loadClubSquadState(userClub.id, save.clubSquad?.lastValuedPeriod.orEmpty())
        } else {
          null
        }
      val formattedSeconds = String.format(Locale.US, "%.2f", result.elapsedMs / 1000.0)
      val note =
        if (result.migratedExistingClub) {
          "Migrated your club and saved ${result.playerCount} world players (${result.freeAgentCount} free agents) in ${formattedSeconds}s."
        } else {
          "Saved ${result.playerCount} world players (${result.freeAgentCount} free agents) in ${formattedSeconds}s."
        }
      _uiState.update {
        it.copy(
          worldGenState = WorldGenProgressState(isRunning = false, progress = 1f, stageLabel = "", reportMessage = note),
        )
      }
      val merged =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          clubSquad = loadedSquad ?: save.clubSquad,
          worldSeeded = true,
          lastOffSeasonBatchKey = repo.getLastOffSeasonBatchKey(),
        )
      return com.example.domain.logic.ClubSquadEngine.updateMarketValuesIfDue(merged, userClub)
    }

    // Already seeded: make sure user's clubSquad is synced from Room if missing.
    if (userClub != null && (save.clubSquad == null || save.clubSquad.clubId != userClub.id)) {
      val fromDb = repo.loadClubSquadState(userClub.id, save.lastMarketValuePeriod)
      if (fromDb != null) {
        return save.copy(clubSquad = fromDb, worldSeeded = true)
      }
    }
    return if (!save.worldSeeded) save.copy(worldSeeded = true) else save
  }

  private suspend fun runDueOffSeasonBatches(previousSave: SaveGame?, nextSave: SaveGame): SaveGame {
    val repo = worldPlayerRepository ?: return nextSave
    if (!repo.isWorldSeeded()) return nextSave
    val prevMonth = previousSave?.player?.gameDate?.substring(5, 7)?.toIntOrNull()
    val month = nextSave.player.gameDate.substring(5, 7).toIntOrNull() ?: return nextSave
    val year = nextSave.player.gameDate.take(4).toIntOrNull() ?: return nextSave
    val week =
      nextSave.proCareer?.currentWeek
        ?: nextSave.academyWeeklyState.currentWeek.coerceIn(1, 4)

    // Keep Room ages in sync when rolling into January.
    if (prevMonth != null && prevMonth != 1 && month == 1) {
      repo.incrementAllAges()
    }

    val targetBatch: Int? =
      when {
        month == 6 || month == 7 -> {
          if (nextSave.proCareer != null || nextSave.clubId == null) {
            // Pro off-season & clubless monthly loop step a month at a time: finish June batches (1..4) in June, July batches (5..8) in July.
            if (month == 6) 4 else WorldPlayerGenerator.OFF_SEASON_TOTAL_BATCHES
          } else {
            WorldPlayerGenerator.offSeasonBatchIndex(month, week)
          }
        }
        prevMonth == 7 && month == 8 -> WorldPlayerGenerator.OFF_SEASON_TOTAL_BATCHES
        else -> null
      }

    var updated = nextSave
    val userClub = stage7Engine?.getClub(updated)
    if (targetBatch != null) {
      val allClubsById = _uiState.value.allClubs.associateBy { it.id }
      val result =
        repo.runOffSeasonBatches(
          year = year,
          upToBatchInclusive = targetBatch,
          gameDate = updated.player.gameDate,
          allClubsById = allClubsById,
          archetypes = _uiState.value.archetypes,
        )
      if (result.batchesExecuted > 0) {
        val refreshedSquad =
          if (userClub != null) {
            repo.loadClubSquadState(userClub.id, updated.clubSquad?.lastValuedPeriod.orEmpty())
          } else {
            null
          }
        updated =
          updated.copy(
            clubSquad = refreshedSquad ?: updated.clubSquad,
            lastOffSeasonBatchKey = result.lastBatchKey,
          )
      }
    } else if (updated.clubSquad != null && updated.clubSquad != previousSave?.clubSquad) {
      repo.syncClubSquad(updated.clubSquad!!, year)
    }
    return updated
  }

  private fun openCareerEnsuringOffers(save: SaveGame) {
    val base =
      if (save.proCareer != null) {
        proCareerEngine?.ensureProOffers(save, currentUtcIsoTimestamp()) ?: save
      } else {
        stage6Coordinator?.ensureMonthlyOffers(save, currentUtcIsoTimestamp()) ?: save
      }
    val prepared = syncClubSquad(base)
    if (prepared !== save) {
      _uiState.update {
        it.copy(
          activeSave = prepared,
          currentRoute = AppRoute.CONTINUE,
          careerError = null,
          tournamentError = null,
          messagesFeedback = null,
        )
      }
      viewModelScope.launch {
        saveRepository.writeSave(prepared)
      }
    } else {
      _uiState.update {
        it.copy(
          currentRoute = AppRoute.CONTINUE,
          careerError = null,
          tournamentError = null,
          messagesFeedback = null,
        )
      }
    }
  }

  private fun openWheelFromSavedState(save: SaveGame) {
    val savedTier = save.player.academyTier
    val staticRotation =
      if (savedTier != null) {
        StartingWheel.targetRotationFor(
          currentRotationDeg = 0f,
          tier = savedTier,
          sliceInteriorFraction = 0.5f,
          extraFullSpins = 0,
        )
      } else {
        0f
      }
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.WHEEL,
        wheelState =
          WheelUiState(
            isSaving = false,
            isSpinning = false,
            targetRotationDeg = staticRotation,
            spinRequestId = 0,
            showResult = savedTier != null,
            showRespinDialog = false,
            error = null,
          ),
      )
    }
  }

  fun onFirstNameChanged(newValue: String) {
    _uiState.update {
      it.copy(
        createForm =
          it.createForm.copy(
            firstNameInput = newValue,
            firstNameTouched = true,
            saveError = null,
          )
      )
    }
  }

  fun onLastNameChanged(newValue: String) {
    _uiState.update {
      it.copy(
        createForm =
          it.createForm.copy(
            lastNameInput = newValue,
            lastNameTouched = true,
            saveError = null,
          )
      )
    }
  }

  fun onNationSelected(nationId: String) {
    _uiState.update {
      val clearedHometown =
        if (it.createForm.selectedNationId != nationId) null else it.createForm.selectedHometown
      it.copy(
        createForm =
          it.createForm.copy(
            selectedNationId = nationId,
            selectedHometown = clearedHometown,
            saveError = null,
          )
      )
    }
  }

  fun onHometownSelected(hometown: String) {
    _uiState.update {
      it.copy(
        createForm = it.createForm.copy(selectedHometown = hometown, saveError = null)
      )
    }
  }

  fun onPositionSelected(position: Position) {
    _uiState.update {
      it.copy(
        createForm = it.createForm.copy(selectedPosition = position, saveError = null)
      )
    }
  }

  fun onCreateClicked() {
    val state = _uiState.value
    val form = state.createForm
    if (!form.isFormValid || form.isSaving) return

    when (state.saveStatus) {
      is SaveUiStatus.Available, is SaveUiStatus.Damaged -> {
        _uiState.update { it.copy(createForm = it.createForm.copy(showOverwriteDialog = true)) }
      }
      is SaveUiStatus.Absent -> {
        createAndPersistPlayer(confirmOverwriteDamaged = false)
      }
      is SaveUiStatus.Loading -> Unit
    }
  }

  fun onDismissOverwriteDialog() {
    _uiState.update { it.copy(createForm = it.createForm.copy(showOverwriteDialog = false)) }
  }

  fun onConfirmOverwriteAndCreate() {
    val confirmDamaged = _uiState.value.saveStatus is SaveUiStatus.Damaged
    _uiState.update { it.copy(createForm = it.createForm.copy(showOverwriteDialog = false)) }
    createAndPersistPlayer(confirmOverwriteDamaged = confirmDamaged)
  }

  private fun createAndPersistPlayer(confirmOverwriteDamaged: Boolean) {
    val state = _uiState.value
    val form = state.createForm
    val validFirst = form.firstNameValidation as? NameValidationResult.Valid ?: return
    val validLast = form.lastNameValidation as? NameValidationResult.Valid ?: return
    val nationId = form.selectedNationId ?: return
    val hometown = form.selectedHometown?.takeIf { it.isNotBlank() } ?: return
    val position = form.selectedPosition ?: return
    val playerGen = generator ?: return

    viewModelScope.launch {
      _uiState.update { it.copy(createForm = it.createForm.copy(isSaving = true, saveError = null)) }
      val player =
        playerGen.generateNewPlayer(
          firstName = validFirst.trimmedName,
          lastName = validLast.trimmedName,
          nationalityId = nationId,
          position = position,
          hometown = hometown,
        )
      val save =
        SaveGame(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = currentUtcIsoTimestamp(),
          player = player,
          rerollUsed = false,
          revealCompleted = false,
          respinUsed = false,
          wheelAccepted = false,
        )
      when (val result = saveRepository.writeSave(save, confirmOverwriteDamaged = confirmOverwriteDamaged)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              currentRoute = AppRoute.SKILL_REVEAL,
              skillRevealId = it.skillRevealId + 1,
              saveStatus = SaveUiStatus.Available,
              activeSave = save,
              createForm = CreatePlayerFormState(),
              showRerollDialog = false,
              revealSaveError = null,
            )
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(
              saveStatus = SaveUiStatus.Damaged("Damaged save requires confirmation."),
              createForm = it.createForm.copy(isSaving = false, showOverwriteDialog = true),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(
              createForm = it.createForm.copy(isSaving = false, saveError = result.reason)
            )
          }
      }
    }
  }

  fun onRerollClicked() {
    val save = _uiState.value.activeSave ?: return
    if (save.rerollUsed || _uiState.value.isRerollingOrContinuing) return
    _uiState.update { it.copy(showRerollDialog = true, revealSaveError = null) }
  }

  fun onDismissRerollDialog() {
    _uiState.update { it.copy(showRerollDialog = false) }
  }

  fun onConfirmReroll() {
    val currentSave = _uiState.value.activeSave ?: return
    val playerGen = generator ?: return
    if (currentSave.rerollUsed || _uiState.value.isRerollingOrContinuing) return

    viewModelScope.launch {
      _uiState.update { it.copy(showRerollDialog = false, isRerollingOrContinuing = true, revealSaveError = null) }
      val rerolledPlayer = playerGen.rerollPlayer(currentSave.player)
      val updatedSave =
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = currentUtcIsoTimestamp(),
          player = rerolledPlayer,
          rerollUsed = true,
          revealCompleted = false,
        )
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              currentRoute = AppRoute.SKILL_REVEAL,
              skillRevealId = it.skillRevealId + 1,
              activeSave = updatedSave,
              saveStatus = SaveUiStatus.Available,
              isRerollingOrContinuing = false,
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(isRerollingOrContinuing = false, revealSaveError = result.reason)
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(
              isRerollingOrContinuing = false,
              revealSaveError = "Could not update save file.",
            )
          }
      }
    }
  }

  fun onSkillRevealFinished() {
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.REVEAL,
        showRerollDialog = false,
        revealSaveError = null,
      )
    }
  }

  fun onRevealContinueClicked() {
    val currentSave = _uiState.value.activeSave ?: return
    if (_uiState.value.isRerollingOrContinuing) return

    viewModelScope.launch {
      _uiState.update { it.copy(isRerollingOrContinuing = true, revealSaveError = null) }
      val completedSave =
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = currentUtcIsoTimestamp(),
          revealCompleted = true,
        )
      when (val result = saveRepository.writeSave(completedSave)) {
        is SaveWriteResult.Success -> {
          _uiState.update {
            it.copy(
              activeSave = completedSave,
              saveStatus = SaveUiStatus.Available,
              isRerollingOrContinuing = false,
            )
          }
          openWheelFromSavedState(completedSave)
        }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(isRerollingOrContinuing = false, revealSaveError = result.reason)
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(
              isRerollingOrContinuing = false,
              revealSaveError = "Could not update save file.",
            )
          }
      }
    }
  }

  fun onWheelSpinClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    if (!StartingWheel.canSpinInitial(currentSave) || state.wheelState.isSaving || state.wheelState.isSpinning) {
      return
    }

    val pickedTier = StartingWheel.rollTier()
    val updatedSave = StartingWheel.applyInitialSpin(currentSave, pickedTier, currentUtcIsoTimestamp())
    val targetAngle =
      StartingWheel.targetRotationFor(
        currentRotationDeg = state.wheelState.targetRotationDeg,
        tier = pickedTier,
        sliceInteriorFraction = Random.nextFloat(),
      )

    viewModelScope.launch {
      _uiState.update { it.copy(wheelState = it.wheelState.copy(isSaving = true, error = null)) }
      // CRITICAL: Persist result BEFORE starting the spin animation.
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = updatedSave,
              saveStatus = SaveUiStatus.Available,
              wheelState =
                it.wheelState.copy(
                  isSaving = false,
                  isSpinning = true,
                  targetRotationDeg = targetAngle,
                  spinRequestId = it.wheelState.spinRequestId + 1,
                  showResult = false,
                  error = null,
                ),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = result.reason))
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = "Could not update save file."))
          }
      }
    }
  }

  fun onWheelRespinClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    if (!StartingWheel.canRespin(currentSave) || state.wheelState.isSaving || state.wheelState.isSpinning) {
      return
    }
    _uiState.update {
      it.copy(wheelState = it.wheelState.copy(showRespinDialog = true, error = null))
    }
  }

  fun onDismissRespinDialog() {
    _uiState.update {
      it.copy(wheelState = it.wheelState.copy(showRespinDialog = false))
    }
  }

  fun onConfirmRespin() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    if (!StartingWheel.canRespin(currentSave) || state.wheelState.isSaving || state.wheelState.isSpinning) {
      return
    }

    val pickedTier = StartingWheel.rollTier()
    val updatedSave = StartingWheel.applyRespin(currentSave, pickedTier, currentUtcIsoTimestamp())
    val targetAngle =
      StartingWheel.targetRotationFor(
        currentRotationDeg = state.wheelState.targetRotationDeg,
        tier = pickedTier,
        sliceInteriorFraction = Random.nextFloat(),
      )

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          wheelState =
            it.wheelState.copy(
              showRespinDialog = false,
              isSaving = true,
              error = null,
            )
        )
      }
      // CRITICAL: Persist new result and respinUsed=true BEFORE starting animation.
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = updatedSave,
              saveStatus = SaveUiStatus.Available,
              wheelState =
                it.wheelState.copy(
                  isSaving = false,
                  isSpinning = true,
                  targetRotationDeg = targetAngle,
                  spinRequestId = it.wheelState.spinRequestId + 1,
                  showResult = false,
                  error = null,
                ),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = result.reason))
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = "Could not update save file."))
          }
      }
    }
  }

  fun onWheelAnimationFinished() {
    _uiState.update {
      it.copy(
        wheelState =
          it.wheelState.copy(
            isSpinning = false,
            showResult = it.activeSave?.player?.academyTier != null,
          )
      )
    }
  }

  fun onAcceptWheelResultClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val tier = currentSave.player.academyTier ?: return
    if (state.wheelState.isSaving || state.wheelState.isSpinning) {
      return
    }

    val timestamp = currentUtcIsoTimestamp()
    val baseAccepted = StartingWheel.acceptResult(currentSave, timestamp)

    if (tier == AcademyTier.NONE) {
      val noClubSave =
        baseAccepted.copy(
          clubId = null,
          customClub = null,
          clubWheelOptions = emptyList(),
          clubWheelCompleted = true,
        )
      val prepared = stage6Coordinator?.ensureMonthlyOffers(noClubSave, timestamp) ?: noClubSave
      viewModelScope.launch {
        _uiState.update { it.copy(wheelState = it.wheelState.copy(isSaving = true, error = null)) }
        val seeded = migrateOrSeedWorldForSave(prepared, preserveExistingClub = false)
        when (val result = saveRepository.writeSave(seeded)) {
          is SaveWriteResult.Success ->
            _uiState.update {
              it.copy(
                activeSave = seeded,
                saveStatus = SaveUiStatus.Available,
                currentRoute = AppRoute.CONTINUE,
                wheelState = WheelUiState(),
                clubWheelState = ClubWheelUiState(),
              )
            }
          is SaveWriteResult.Failure ->
            _uiState.update {
              it.copy(wheelState = it.wheelState.copy(isSaving = false, error = result.reason))
            }
          is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
            _uiState.update {
              it.copy(wheelState = it.wheelState.copy(isSaving = false, error = "Could not update save file."))
            }
        }
      }
      return
    }

    val nextSave = prepareClubWheelState(baseAccepted, tier, timestamp)
    viewModelScope.launch {
      _uiState.update { it.copy(wheelState = it.wheelState.copy(isSaving = true, error = null)) }
      when (val result = saveRepository.writeSave(nextSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = nextSave,
              saveStatus = SaveUiStatus.Available,
              currentRoute = AppRoute.CLUB_WHEEL,
              wheelState = WheelUiState(),
              clubWheelState = ClubWheelUiState(showResult = nextSave.clubId != null),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = result.reason))
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(wheelState = it.wheelState.copy(isSaving = false, error = "Could not update save file."))
          }
      }
    }
  }

  private fun prepareClubWheelState(
    save: SaveGame,
    tier: AcademyTier,
    timestamp: String,
  ): SaveGame {
    return when (tier) {
      AcademyTier.NONE ->
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          clubId = null,
          customClub = null,
          clubWheelOptions = emptyList(),
          clubWheelCompleted = true,
        )
      AcademyTier.HOME_TEAM -> {
        val custom =
          save.customClub
            ?: ClubWheel.generateHomeTeamClub(
              hometown = save.player.hometown,
              nationId = save.player.nationalityId,
              rng = Random.Default,
            )
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          clubId = custom.id,
          customClub = custom,
          lastClubAgeGroup = AgeGroup.forAge(save.player.age),
          playingAgeGroup = AgeGroup.forAge(save.player.age),
          clubWheelOptions = emptyList(),
          clubWheelCompleted = false,
        )
      }
      AcademyTier.HIGH, AcademyTier.MID -> {
        val options =
          if (save.clubWheelOptions.isNotEmpty()) {
            save.clubWheelOptions
          } else {
            val pool =
              ClubWheel.pickPool(
                clubs = _uiState.value.allClubs,
                nationId = save.player.nationalityId,
                academyTier = tier,
                rng = Random.Default,
              )
            ClubWheel.drawWheelOptions(
              pool = pool,
              hometown = save.player.hometown,
              rng = Random.Default,
            )
          }
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          customClub = null,
          clubWheelOptions = options,
          clubWheelCompleted = false,
        )
      }
    }
  }

  private fun openClubWheelFromSavedState(save: SaveGame) {
    val tier = save.player.academyTier
    if (tier == null || tier == AcademyTier.NONE) {
      val completed = save.copy(clubWheelCompleted = true, savedAtIso = currentUtcIsoTimestamp())
      openCareerEnsuringOffers(completed)
      return
    }
    val prepared =
      if (
        (tier == AcademyTier.HOME_TEAM && save.customClub == null) ||
        ((tier == AcademyTier.HIGH || tier == AcademyTier.MID) && save.clubWheelOptions.isEmpty())
      ) {
        prepareClubWheelState(save, tier, currentUtcIsoTimestamp())
      } else {
        save
      }
    val staticRotation =
      if (prepared.clubId != null && prepared.clubWheelOptions.isNotEmpty()) {
        ClubWheel.targetRotationFor(
          currentRotationDeg = 0f,
          options = prepared.clubWheelOptions,
          clubId = prepared.clubId,
          sliceInteriorFraction = 0.5f,
          extraFullSpins = 0,
        )
      } else {
        0f
      }
    _uiState.update {
      it.copy(
        activeSave = prepared,
        currentRoute = AppRoute.CLUB_WHEEL,
        clubWheelState =
          ClubWheelUiState(
            isSaving = false,
            isSpinning = false,
            targetRotationDeg = staticRotation,
            spinRequestId = 0,
            showResult = prepared.clubId != null,
            error = null,
          ),
      )
    }
    if (prepared !== save) {
      viewModelScope.launch {
        saveRepository.writeSave(prepared)
      }
    }
  }

  fun onClubWheelSpinClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    if (
      currentSave.clubWheelCompleted ||
      currentSave.clubId != null ||
      currentSave.clubWheelOptions.isEmpty() ||
      state.clubWheelState.isSaving ||
      state.clubWheelState.isSpinning
    ) {
      return
    }

    val winner = ClubWheel.rollWinningClub(currentSave.clubWheelOptions, Random.Default)
    val targetAngle =
      ClubWheel.targetRotationFor(
        currentRotationDeg = state.clubWheelState.targetRotationDeg,
        options = currentSave.clubWheelOptions,
        clubId = winner.clubId,
        sliceInteriorFraction = Random.nextFloat(),
      )
    val updatedSave =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        clubId = winner.clubId,
        lastClubAgeGroup = AgeGroup.forAge(currentSave.player.age),
        playingAgeGroup = AgeGroup.forAge(currentSave.player.age),
        clubWheelCompleted = false,
      )

    viewModelScope.launch {
      _uiState.update { it.copy(clubWheelState = it.clubWheelState.copy(isSaving = true, error = null)) }
      // CRITICAL: Persist chosen club & wheel options BEFORE starting animation.
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = updatedSave,
              saveStatus = SaveUiStatus.Available,
              clubWheelState =
                it.clubWheelState.copy(
                  isSaving = false,
                  isSpinning = true,
                  targetRotationDeg = targetAngle,
                  spinRequestId = it.clubWheelState.spinRequestId + 1,
                  showResult = false,
                  error = null,
                ),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(clubWheelState = it.clubWheelState.copy(isSaving = false, error = result.reason))
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(clubWheelState = it.clubWheelState.copy(isSaving = false, error = "Could not update save file."))
          }
      }
    }
  }

  fun onClubWheelAnimationFinished() {
    _uiState.update {
      it.copy(
        clubWheelState =
          it.clubWheelState.copy(
            isSpinning = false,
            showResult = it.activeSave?.clubId != null,
          )
      )
    }
  }

  fun onClubWheelContinueClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    if (state.clubWheelState.isSaving || state.clubWheelState.isSpinning) return
    if (currentSave.clubId == null && currentSave.player.academyTier != AcademyTier.NONE) return

    val timestamp = currentUtcIsoTimestamp()
    val completed =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = timestamp,
        clubWheelCompleted = true,
      )
    val prepared = stage6Coordinator?.ensureMonthlyOffers(completed, timestamp) ?: completed
    viewModelScope.launch {
      _uiState.update { it.copy(clubWheelState = it.clubWheelState.copy(isSaving = true, error = null)) }
      val seeded = migrateOrSeedWorldForSave(prepared, preserveExistingClub = false)
      when (val result = saveRepository.writeSave(seeded)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = seeded,
              saveStatus = SaveUiStatus.Available,
              currentRoute = AppRoute.CONTINUE,
              clubWheelState = ClubWheelUiState(),
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update {
            it.copy(clubWheelState = it.clubWheelState.copy(isSaving = false, error = result.reason))
          }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update {
            it.copy(clubWheelState = it.clubWheelState.copy(isSaving = false, error = "Could not update save file."))
          }
      }
    }
  }

  fun onOpenPlanner() {
    if (_uiState.value.activeSave == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.PLANNER, careerError = null) }
  }

  fun onOpenAttributes(initialTab: Int = 0) {
    val save = _uiState.value.activeSave ?: return
    val prepared = syncClubSquad(save.withSeasonBaseline())
    _uiState.update {
      it.copy(
        activeSave = prepared,
        currentRoute = AppRoute.ATTRIBUTES,
        selectedClubPlayerId = null,
        openedProfileFromPlayers = false,
        profileInitialTab = initialTab,
        careerError = null,
      )
    }
    if (prepared !== save) viewModelScope.launch { saveRepository.writeSave(prepared) }
  }

  fun onOpenPlayers() {
    val save = _uiState.value.activeSave ?: return
    val club = stage7Engine?.getClub(save) ?: return
    val prepared = syncClubSquad(save)
    if (prepared.clubSquad?.clubId != club.id) return
    _uiState.update {
      it.copy(
        activeSave = prepared,
        currentRoute = AppRoute.PLAYERS,
        selectedClubPlayerId = null,
        openedProfileFromPlayers = false,
        careerError = null,
      )
    }
    if (prepared !== save) viewModelScope.launch { saveRepository.writeSave(prepared) }
  }

  fun onOpenClubPlayerProfile(playerId: String?) {
    val save = _uiState.value.activeSave ?: return
    if (playerId == null) {
      val prepared = syncClubSquad(save.withSeasonBaseline())
      _uiState.update {
        it.copy(
          activeSave = prepared,
          currentRoute = AppRoute.ATTRIBUTES,
          selectedClubPlayerId = null,
          openedProfileFromPlayers = true,
          careerError = null,
        )
      }
      if (prepared !== save) viewModelScope.launch { saveRepository.writeSave(prepared) }
    } else {
      val exists = save.clubSquad?.players?.any { it.id == playerId } == true
      if (!exists) return
      _uiState.update {
        it.copy(
          currentRoute = AppRoute.PLAYER_PROFILE,
          selectedClubPlayerId = playerId,
          openedProfileFromPlayers = true,
          careerError = null,
        )
      }
    }
  }

  fun onReturnFromPlayerProfile() {
    val fromPlayers = _uiState.value.openedProfileFromPlayers
    if (fromPlayers && _uiState.value.activeSave?.clubSquad != null) {
      _uiState.update {
        it.copy(
          currentRoute = AppRoute.PLAYERS,
          selectedClubPlayerId = null,
          openedProfileFromPlayers = false,
        )
      }
    } else {
      onReturnToCareer()
    }
  }

  fun onOpenTournaments() {
    val save = _uiState.value.activeSave ?: return
    val coordinator = stage6Coordinator
    if (coordinator != null) {
      val prepared = coordinator.ensureMonthlyOffers(save, currentUtcIsoTimestamp())
      if (prepared !== save) {
        _uiState.update { it.copy(activeSave = prepared, currentRoute = AppRoute.TOURNAMENTS, tournamentError = null) }
        viewModelScope.launch { saveRepository.writeSave(prepared) }
        return
      }
    }
    _uiState.update { it.copy(currentRoute = AppRoute.TOURNAMENTS, tournamentError = null) }
  }

  fun onOpenJobs() {
    val save = _uiState.value.activeSave ?: return
    val coordinator = stage6Coordinator
    if (coordinator != null) {
      val prepared = coordinator.ensureMonthlyOffers(save, currentUtcIsoTimestamp())
      if (prepared !== save) {
        _uiState.update { it.copy(activeSave = prepared, currentRoute = AppRoute.JOBS, careerError = null) }
        viewModelScope.launch { saveRepository.writeSave(prepared) }
        return
      }
    }
    _uiState.update { it.copy(currentRoute = AppRoute.JOBS, careerError = null) }
  }

  fun onOpenOpportunities() {
    val save = _uiState.value.activeSave ?: return
    val coordinator = stage6Coordinator
    if (coordinator != null) {
      val prepared = coordinator.ensureMonthlyOffers(save, currentUtcIsoTimestamp())
      if (prepared !== save) {
        _uiState.update {
          it.copy(
            activeSave = prepared,
            currentRoute = AppRoute.OPPORTUNITIES,
            opportunitiesMessage = null,
          )
        }
        viewModelScope.launch { saveRepository.writeSave(prepared) }
        return
      }
    }
    _uiState.update { it.copy(currentRoute = AppRoute.OPPORTUNITIES, opportunitiesMessage = null) }
  }

  fun onOpenContractSummary() {
    if (_uiState.value.activeSave?.signedProContract == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.CONTRACT_SUMMARY) }
  }

  fun onOpenTrophies() {
    if (_uiState.value.activeSave == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.TROPHIES, careerError = null) }
  }

  fun onSelectLeagueTeam(teamKey: String) {
    _uiState.update { it.copy(selectedLeagueTeamKey = teamKey) }
  }

  fun leagueSeasonForTeam(save: SaveGame, teamKey: String): LeagueSeasonRecord? {
    val existing = save.leagueSeasonFor(teamKey)
    if (existing != null) return existing
    val engine = stage7Engine ?: return null
    val club = engine.getClub(save) ?: return null
    val startYear = AcademyLeagueTable.seasonOf(save.player.gameDate)
    val isSenior = teamKey == "SENIOR"
    val ageGroup = when (teamKey) {
      "U13" -> AgeGroup.U13
      "U15" -> AgeGroup.U15
      "U16" -> AgeGroup.U16
      "U19" -> AgeGroup.U19
      "U21" -> AgeGroup.U21
      else -> save.effectivePlayingAgeGroup
    }
    val newSeason = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = engine.getActiveClubs(),
      playerClub = club,
      startYear = startYear,
      isMidSeasonJanJoin = false,
      seed = save.player.name.hashCode().toLong() xor teamKey.hashCode().toLong(),
      ageGroup = if (isSenior) null else ageGroup,
      isSenior = isSenior,
      useAgeGroupLeagueSize = true,
    )
    val updatedSave = save.setLeagueSeasonFor(teamKey, newSeason)
    _uiState.update { it.copy(activeSave = updatedSave) }
    viewModelScope.launch { saveRepository.writeSave(updatedSave) }
    return newSeason
  }

  fun onOpenLeagueTable() {
    val save = _uiState.value.activeSave ?: return
    val defaultKey = if (save.proCareer != null || save.signedProContract != null) "SENIOR" else save.effectivePlayingAgeGroup.name
    _uiState.update { it.copy(currentRoute = AppRoute.LEAGUE_TABLE, selectedLeagueTeamKey = defaultKey, careerError = null) }
  }

  /** The academy table for the current season, on zero points before the first match. */
  fun leagueTableFor(save: SaveGame): AcademyLeague? {
    val engine = stage7Engine ?: return null
    val club = engine.getClub(save) ?: return null
    val season = AcademyLeagueTable.seasonOf(save.player.gameDate)
    val stored = save.academyLeague
    // Keep last season's final table on screen until the new season's first round.
    if (stored != null && stored.clubId == club.id) return stored
    return AcademyLeagueTable.current(save, club, engine.getActiveClubs(), season)
  }

  fun onOpenRelationships() {
    if (_uiState.value.activeSave == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.RELATIONSHIPS, careerError = null) }
  }

  fun squadFor(save: SaveGame): Squad? {
    val club = stage7Engine?.getClub(save) ?: return null
    val league = leagueTableFor(save) ?: return null
    return SquadBuilder.build(save, club, league)
  }

  fun onContinueProCareerClicked() {
    val save = _uiState.value.activeSave ?: return
    val pro = save.proCareer
    if (pro == null) {
      onReturnToCareer()
      return
    }
    val updated =
      if (!pro.introCompleted) {
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = currentUtcIsoTimestamp(),
          proCareer = pro.copy(introCompleted = true),
        )
      } else {
        save
      }
    if (updated !== save) {
      _uiState.update { it.copy(activeSave = updated) }
      viewModelScope.launch { saveRepository.writeSave(updated) }
    }
    openCareerEnsuringOffers(updated)
  }

  fun onOpenInbox() {
    val save = _uiState.value.activeSave ?: return
    val engine = proCareerEngine
    val prepared =
      if (engine != null && save.proCareer != null) {
        engine.ensureProOffers(save, currentUtcIsoTimestamp())
      } else {
        save
      }
    if (prepared !== save) {
      _uiState.update {
        it.copy(
          activeSave = prepared,
          currentRoute = AppRoute.INBOX,
          careerError = null,
          messagesFeedback = null,
        )
      }
      viewModelScope.launch { saveRepository.writeSave(prepared) }
    } else {
      _uiState.update {
        it.copy(
          currentRoute = AppRoute.INBOX,
          careerError = null,
          messagesFeedback = null,
        )
      }
    }
  }

  fun onInboxTabOpened(tab: InboxTab) {
    val save = _uiState.value.activeSave ?: return
    val afterInbox = InboxEngine.markAllNonOffersRead(save, tab)
    val prepared =
      if (tab == InboxTab.PROFESSIONAL && afterInbox.proCareer != null && proCareerEngine != null) {
        proCareerEngine!!.markInfoMessagesRead(afterInbox, currentUtcIsoTimestamp())
      } else {
        afterInbox
      }
    if (prepared !== save) {
      _uiState.update { it.copy(activeSave = prepared) }
      viewModelScope.launch { saveRepository.writeSave(prepared) }
    }
  }

  fun onInboxChoiceSelected(messageId: String, choiceId: String) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val updated = InboxEngine.applyChoice(save, messageId, choiceId)
    if (updated === save) return
    val saved = updated.copy(schemaVersion = CURRENT_SAVE_SCHEMA_VERSION, savedAtIso = currentUtcIsoTimestamp())
    val feedback = saved.inbox.messages.firstOrNull { it.id == messageId }?.replyOutcomeText
    _uiState.update { it.copy(activeSave = saved, isProcessingInboxAction = true, messagesFeedback = feedback) }
    viewModelScope.launch {
      saveRepository.writeSave(saved)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onDismissAgent() {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction || save.relationships.agent == null) return
    val dismissed = InboxEngine.dismissAgent(save)
      .copy(schemaVersion = CURRENT_SAVE_SCHEMA_VERSION, savedAtIso = currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = dismissed, isProcessingInboxAction = true, messagesFeedback = "Agent dismissed.") }
    viewModelScope.launch {
      saveRepository.writeSave(dismissed)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun expiringOfferFor(save: SaveGame): InboxMessage? = InboxEngine.nextExpiringOfferPopup(save)

  fun onExpiringOfferAccept(offer: InboxMessage) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isProcessingInboxAction) return
    val acceptChoice = offer.choices.firstOrNull { it.id == "accept" } ?: return
    val applied = InboxEngine.applyChoice(save, offer.id, acceptChoice.id)
    val marked = InboxEngine.markExpiringPopupShown(applied, offer.id)
      .copy(schemaVersion = CURRENT_SAVE_SCHEMA_VERSION, savedAtIso = currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = marked, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(marked)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onExpiringOfferDecline(offer: InboxMessage) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isProcessingInboxAction) return
    val declineChoice = offer.choices.firstOrNull { it.id == "decline" } ?: return
    val applied = InboxEngine.applyChoice(save, offer.id, declineChoice.id)
    val marked = InboxEngine.markExpiringPopupShown(applied, offer.id)
      .copy(schemaVersion = CURRENT_SAVE_SCHEMA_VERSION, savedAtIso = currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = marked, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(marked)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onExpiringOfferLater(offer: InboxMessage) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isProcessingInboxAction) return
    val marked = InboxEngine.markExpiringPopupShown(save, offer.id)
      .copy(schemaVersion = CURRENT_SAVE_SCHEMA_VERSION, savedAtIso = currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = marked, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(marked)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onOpenShop() {
    if (_uiState.value.activeSave == null) return
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.SHOP,
        careerError = null,
        shopFeedback = null,
      )
    }
  }

  fun shopItemStatus(save: SaveGame, item: ShopItemId): ShopItemStatus =
    ShopEngine.itemStatus(save, item, stage7Engine)

  fun onBuyShopItem(item: ShopItemId) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    if (state.isSimulatingMonth || state.isBuyingShopItem) return
    val timestamp = currentUtcIsoTimestamp()
    val purchaseResult = ShopEngine.purchase(save, item, stage7Engine, timestamp)
    purchaseResult.fold(
      onSuccess = { (updatedSave, feedback) ->
        _uiState.update {
          it.copy(
            activeSave = updatedSave,
            shopFeedback = feedback,
            isBuyingShopItem = true,
          )
        }
        viewModelScope.launch {
          saveRepository.writeSave(updatedSave)
          _uiState.update { it.copy(isBuyingShopItem = false) }
        }
      },
      onFailure = { err ->
        _uiState.update { it.copy(shopFeedback = err.message ?: "Cannot buy ${item.displayName}.") }
      },
    )
  }

  fun onOpenTournamentHistory() {
    if (_uiState.value.activeSave == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.TOURNAMENT_HISTORY, tournamentError = null) }
  }

  fun onReturnToTournaments() {
    if (_uiState.value.activeSave == null) return
    _uiState.update { it.copy(currentRoute = AppRoute.TOURNAMENTS, tournamentError = null) }
  }

  fun onRequestLoan() {
    val state = _uiState.value
    val save = state.activeSave ?: return
    val engine = proCareerEngine ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val result = engine.requestLoan(save, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = result.updatedSave, messagesFeedback = result.feedback, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(result.updatedSave)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onRequestTransfer() {
    val state = _uiState.value
    val save = state.activeSave ?: return
    val engine = proCareerEngine ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val result = engine.requestTransfer(save, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = result.updatedSave, messagesFeedback = result.feedback, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(result.updatedSave)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onRefuseToPlay() {
    val state = _uiState.value
    val save = state.activeSave ?: return
    val engine = proCareerEngine ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val result = engine.refuseToPlay(save, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = result.updatedSave, messagesFeedback = result.feedback, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(result.updatedSave)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onAcceptProOffer(messageId: String) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    val engine = proCareerEngine ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val result = engine.acceptOfferMessage(save, messageId, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = result.updatedSave, messagesFeedback = result.feedback, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(result.updatedSave)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun onDeclineProOffer(messageId: String) {
    val state = _uiState.value
    val save = state.activeSave ?: return
    val engine = proCareerEngine ?: return
    if (state.isSimulatingMonth || state.isProcessingInboxAction) return
    val updated = engine.declineOfferMessage(save, messageId, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = updated, messagesFeedback = null, isProcessingInboxAction = true) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
      _uiState.update { it.copy(isProcessingInboxAction = false) }
    }
  }

  fun clubFor(save: SaveGame): ClubDefinition? =
    if (save.proCareer != null) proCareerEngine?.getActiveClub(save) else stage7Engine?.getClub(save)

  fun parentClubFor(save: SaveGame): ClubDefinition? =
    save.proCareer?.parentClubId?.let { proCareerEngine?.getClubById(save, it) }

  fun isProTransferWindow(save: SaveGame): Boolean =
    proCareerEngine?.isTransferWindow(save.player.gameDate) == true

  fun canRequestLoan(save: SaveGame): Boolean =
    proCareerEngine?.canRequestLoan(save) == true

  fun canRequestTransfer(save: SaveGame): Boolean =
    proCareerEngine?.canRequestTransfer(save) == true

  fun canRefuseToPlay(save: SaveGame): Boolean =
    proCareerEngine?.canRefuseToPlay(save) == true

  fun activeJobFor(save: SaveGame): JobDefinition? =
    stage6Coordinator?.getJob(save.activeJobId)

  fun plannerPlanFor(save: SaveGame): MonthlyPlan {
    val isPro = save.proCareer != null
    val hasJob = !isPro && activeJobFor(save) != null
    return save.trainingPlan.sanitizedForPosition(
      position = save.player.position,
      hasActiveJob = hasJob,
      age = save.player.age,
      isProMode = isPro,
    )
  }

  fun expectedEndEnergyFor(save: SaveGame): Int {
    val isPro = save.proCareer != null
    val plan = plannerPlanFor(save)
    val isAcademyWeekly = !isPro && AcademyWeeklyEngine.isAcademyWeeklyMode(save, stage7Engine)
    return EffortPlannerEngine.estimateExpectedEndEnergy(
      save = save,
      plan = plan,
      activeJob = if (isPro) null else activeJobFor(save),
      isProMode = isPro,
      isAcademyWeeklyMode = isAcademyWeekly,
    )
  }

  fun onReturnToCareer() {
    val currentSave = _uiState.value.activeSave
    if (currentSave != null &&
      _uiState.value.currentRoute == AppRoute.MATCH &&
      getActiveMatch(currentSave) != null
    ) {
      viewModelScope.launch { saveRepository.writeSave(currentSave) }
    }
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.CONTINUE,
        careerError = null,
        tournamentError = null,
        opportunitiesMessage = null,
        messagesFeedback = null,
        shopFeedback = null,
        selectedClubPlayerId = null,
        openedProfileFromPlayers = false,
      )
    }
  }

  fun lockedJobSlotsFor(save: SaveGame): Int = 0

  fun evaluateTournamentOfferEligibility(
    save: SaveGame,
    offer: TournamentOffer,
  ): Stage6MonthCoordinator.TournamentEligibility =
    stage6Coordinator?.evaluateTournamentEligibility(save, offer)
      ?: Stage6MonthCoordinator.TournamentEligibility(false, false, "Unavailable.")

  fun canEnterTournamentOffer(save: SaveGame, offer: TournamentOffer): Pair<Boolean, String?> =
    stage6Coordinator?.canEnterTournament(save, offer) ?: (false to "Unavailable.")

  fun getActiveMatch(save: SaveGame): ActiveMatchState? =
    save.activeTournamentMatch
      ?: save.activeTrial?.pendingMatch
      ?: save.proCareer?.activeWeekRun?.pendingMatch
      ?: save.activeAcademyWeekRun?.pendingMatch
      ?: save.activeMonthRun?.pendingMatch

  fun getCurrentMoment(match: ActiveMatchState): MatchMoment? =
    matchEngine?.activeMomentAtCurrentMinute(match)

  fun getMomentContextLine(match: ActiveMatchState): String? {
    if (match.phase != MatchPhase.LIVE || match.finished) return null
    val scheduled = match.schedule.getOrNull(match.currentIndex) ?: return null
    if (scheduled.minute > match.displayMinute) return null
    return MatchEngine.contextLineFor(match, scheduled.minute)
  }

  fun getChoicePercents(save: SaveGame, match: ActiveMatchState, moment: MatchMoment): List<Int> {
    val engine = matchEngine ?: return List(moment.choices.size) { 50 }
    return moment.choices.map { choice ->
      engine.computeSuccessPercent(save.player, match, choice, save.currentForm)
    }
  }

  fun getChoiceStats(save: SaveGame, moment: MatchMoment): List<Int> =
    moment.choices.map { CoreAttribute.of(it.attribute).level(save.player.attributes) }

  fun onSetDrillPoints(slotIndex: Int, points: Int) {
    updateEffortPlan { plan ->
      val currentOther = plan.totalAllocatedPoints - (if (slotIndex == 0) plan.drill1Points else plan.drill2Points)
      val maxAllowed = (MONTHLY_EFFORT_BUDGET - currentOther).coerceIn(0, DRILL_EFFORT_MAX)
      val clamped = points.coerceIn(0, maxAllowed)
      if (slotIndex == 0) plan.copy(drill1Points = clamped) else plan.copy(drill2Points = clamped)
    }
  }

  fun onSetDrillGroup(slotIndex: Int, group: AttributeGroup) {
    updateEffortPlan { plan ->
      if (slotIndex == 0) plan.copy(drill1Group = group) else plan.copy(drill2Group = group)
    }
  }

  fun onSetRestPoints(points: Int) {
    updateEffortPlan { plan ->
      val other = plan.totalAllocatedPoints - plan.restPoints
      val clamped = points.coerceIn(0, (MONTHLY_EFFORT_BUDGET - other).coerceAtLeast(0))
      plan.copy(restPoints = clamped)
    }
  }

  fun onSetFriendsAndFamilyPoints(points: Int) {
    updateEffortPlan { plan ->
      val other = plan.totalAllocatedPoints - plan.friendsAndFamilyPoints
      val clamped = points.coerceIn(0, (MONTHLY_EFFORT_BUDGET - other).coerceAtLeast(0))
      plan.copy(friendsAndFamilyPoints = clamped)
    }
  }

  fun onSetJobPoints(points: Int) {
    updateEffortPlan { plan ->
      val other = plan.totalAllocatedPoints - plan.jobPoints
      val maxAllowed = (MONTHLY_EFFORT_BUDGET - other).coerceIn(0, JOB_EFFORT_MAX)
      plan.copy(jobPoints = points.coerceIn(0, maxAllowed))
    }
  }

  fun onSetStreetMatchCount(matches: Int) {
    updateEffortPlan { plan ->
      val other = plan.totalAllocatedPoints - plan.streetMatchPoints
      val maxMatches = ((MONTHLY_EFFORT_BUDGET - other).coerceAtLeast(0)) / STREET_MATCH_EFFORT_COST
      val clamped = matches.coerceIn(0, maxMatches)
      plan.copy(streetMatchPoints = clamped * STREET_MATCH_EFFORT_COST)
    }
  }

  fun onSetInformalChallengeCount(challenges: Int) {
    updateEffortPlan { plan ->
      val other = plan.totalAllocatedPoints - plan.informalChallengePoints
      val maxChallenges = ((MONTHLY_EFFORT_BUDGET - other).coerceAtLeast(0)) / INFORMAL_CHALLENGE_EFFORT_COST
      val clamped = challenges.coerceIn(0, maxChallenges)
      plan.copy(informalChallengePoints = clamped * INFORMAL_CHALLENGE_EFFORT_COST)
    }
  }

  private fun updateEffortPlan(transform: (MonthlyPlan) -> MonthlyPlan) {
    val currentSave = _uiState.value.activeSave ?: return
    val isPro = currentSave.proCareer != null
    val hasJob = !isPro && activeJobFor(currentSave) != null
    val cleanCurrent = plannerPlanFor(currentSave)
    val updatedPlan =
      transform(cleanCurrent).sanitizedForPosition(
        position = currentSave.player.position,
        hasActiveJob = hasJob,
        age = currentSave.player.age,
        isProMode = isPro,
      )
    persistPlan(currentSave, updatedPlan)
  }

  private fun persistPlan(
    currentSave: SaveGame,
    updatedPlan: MonthlyPlan,
  ) {
    val updatedSave =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        trainingPlan = updatedPlan,
      )
    _uiState.update { it.copy(activeSave = updatedSave) }
    viewModelScope.launch {
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update { it.copy(saveStatus = SaveUiStatus.Available, careerError = null) }
        is SaveWriteResult.Failure ->
          _uiState.update { it.copy(careerError = result.reason) }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update { it.copy(careerError = "Could not update save file.") }
      }
    }
  }

  fun onPlayFinishingDrill(slotIndex: Int, level: Int) {
    val currentSave = _uiState.value.activeSave ?: return
    if (!StrikerDrillEngine.isEligible(currentSave.player.position)) return
    val unlocked = currentSave.drillProgress.unlockedLevelFor(StrikerDrillType.FINISHING)
    val clampedLevel = level.coerceIn(1, unlocked)
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.FINISHING_DRILL,
        activeDrillSlotIndex = slotIndex,
        activeDrillLevel = clampedLevel,
      )
    }
  }

  fun onSkipFinishingDrill(slotIndex: Int, level: Int) {
    val currentSave = _uiState.value.activeSave ?: return
    if (!StrikerDrillEngine.isEligible(currentSave.player.position)) return
    val completion =
      StrikerDrillEngine.recordDrillResult(
        progress = currentSave.drillProgress,
        slotIndex = slotIndex,
        drillType = StrikerDrillType.FINISHING,
        level = level,
        hits = null,
        totalShots = null,
        skipped = true,
      )
    persistDrillProgress(currentSave, completion.updatedProgress, returnToPlanner = true)
  }

  fun onFinishFinishingDrill(hits: Int, totalShots: Int) {
    val currentSave = _uiState.value.activeSave ?: return
    val slotIndex = _uiState.value.activeDrillSlotIndex
    val level = _uiState.value.activeDrillLevel
    val completion =
      StrikerDrillEngine.recordDrillResult(
        progress = currentSave.drillProgress,
        slotIndex = slotIndex,
        drillType = StrikerDrillType.FINISHING,
        level = level,
        hits = hits,
        totalShots = totalShots,
        skipped = false,
      )
    persistDrillProgress(currentSave, completion.updatedProgress, returnToPlanner = true)
  }

  fun onSkipActiveFinishingDrill() {
    val slotIndex = _uiState.value.activeDrillSlotIndex
    val level = _uiState.value.activeDrillLevel
    onSkipFinishingDrill(slotIndex, level)
  }

  fun onExitFinishingDrill() {
    _uiState.update { it.copy(currentRoute = AppRoute.PLANNER) }
  }

  fun onPlayDrill(slotIndex: Int, type: StrikerDrillType, level: Int) {
    if (type == StrikerDrillType.FINISHING) {
      onPlayFinishingDrill(slotIndex, level)
      return
    }
    val currentSave = _uiState.value.activeSave ?: return
    if (!StrikerDrillEngine.isEligible(currentSave.player.position)) return
    val unlocked = currentSave.drillProgress.unlockedLevelFor(type)
    val clampedLevel = level.coerceIn(1, unlocked)
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.STRIKER_DRILL,
        activeDrillSlotIndex = slotIndex,
        activeDrillType = type,
        activeDrillLevel = clampedLevel,
      )
    }
  }

  fun onSkipDrill(slotIndex: Int, type: StrikerDrillType, level: Int) {
    if (type == StrikerDrillType.FINISHING) {
      onSkipFinishingDrill(slotIndex, level)
      return
    }
    val currentSave = _uiState.value.activeSave ?: return
    if (!StrikerDrillEngine.isEligible(currentSave.player.position)) return
    val completion =
      StrikerDrillEngine.recordDrillResult(
        progress = currentSave.drillProgress,
        slotIndex = slotIndex,
        drillType = type,
        level = level,
        hits = null,
        totalShots = null,
        skipped = true,
      )
    persistDrillProgress(currentSave, completion.updatedProgress, returnToPlanner = true)
  }

  fun onFinishActiveDrill(hits: Int, total: Int) {
    val currentSave = _uiState.value.activeSave ?: return
    val slotIndex = _uiState.value.activeDrillSlotIndex
    val type = _uiState.value.activeDrillType
    val level = _uiState.value.activeDrillLevel
    val completion =
      StrikerDrillEngine.recordDrillResult(
        progress = currentSave.drillProgress,
        slotIndex = slotIndex,
        drillType = type,
        level = level,
        hits = hits,
        totalShots = total,
        skipped = false,
      )
    persistDrillProgress(currentSave, completion.updatedProgress, returnToPlanner = true)
  }

  fun onSkipActiveDrill() {
    val slotIndex = _uiState.value.activeDrillSlotIndex
    val type = _uiState.value.activeDrillType
    val level = _uiState.value.activeDrillLevel
    onSkipDrill(slotIndex, type, level)
  }

  private fun persistDrillProgress(
    currentSave: SaveGame,
    updatedProgress: com.example.domain.model.DrillProgressState,
    returnToPlanner: Boolean,
  ) {
    val updatedSave =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        drillProgress = updatedProgress,
      )
    _uiState.update { state ->
      state.copy(
        activeSave = updatedSave,
        currentRoute = if (returnToPlanner) AppRoute.PLANNER else state.currentRoute,
      )
    }
    viewModelScope.launch {
      when (val result = saveRepository.writeSave(updatedSave)) {
        is SaveWriteResult.Success ->
          _uiState.update { it.copy(saveStatus = SaveUiStatus.Available, careerError = null) }
        is SaveWriteResult.Failure ->
          _uiState.update { it.copy(careerError = result.reason) }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update { it.copy(careerError = "Could not update save file.") }
      }
    }
  }

  fun onPlayMonthClicked() {
    val state = _uiState.value
    val currentSave = state.activeSave?.withSeasonBaseline() ?: return
    if (state.isSimulatingMonth) return
    _uiState.update { it.copy(activeSave = currentSave) }
    val pro = currentSave.proCareer
    if (pro != null) {
      when {
        pro.careerCompletedAt23 ->
          _uiState.update { it.copy(currentRoute = AppRoute.CONTRACT_SUMMARY, careerError = null) }
        pro.activeWeekRun?.pendingMatch != null ->
          _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
        pro.activeWeekRun?.pendingChallenge != null ->
          _uiState.update { it.copy(currentRoute = AppRoute.CONTINUE, careerError = null) }
        else -> {
          val monthKey = currentSave.player.gameDate.take(7)
          val unplayed =
            if (pro.activeWeekRun == null && state.drillPromptDismissedMonthKey != monthKey) {
              firstUnplayedStrikerDrill(currentSave)
            } else {
              null
            }
          if (unplayed != null) {
            _uiState.update {
              it.copy(
                unplayedDrillPrompt = unplayed,
                drillPromptDismissedMonthKey = monthKey,
              )
            }
          } else {
            resumeProRun(currentSave)
          }
        }
      }
      return
    }
    if (currentSave.activeScenario != null) {
      _uiState.update { it.copy(currentRoute = AppRoute.SCENARIO, careerError = null) }
      return
    }
    if (
      currentSave.activeTournamentMatch != null ||
      currentSave.activeAcademyWeekRun?.pendingMatch != null ||
      currentSave.activeMonthRun?.pendingMatch != null
    ) {
      _uiState.update { it.copy(currentRoute = AppRoute.MATCH, careerError = null) }
      return
    }
    if (
      currentSave.activeAcademyWeekRun?.pendingChallenge != null ||
      currentSave.activeMonthRun?.pendingChallenge != null
    ) {
      _uiState.update { it.copy(currentRoute = AppRoute.CONTINUE, careerError = null) }
      return
    }
    val monthKey = currentSave.player.gameDate.take(7)
    val unplayed =
      if (
        currentSave.activeAcademyWeekRun == null &&
        currentSave.activeMonthRun == null &&
        state.drillPromptDismissedMonthKey != monthKey
      ) {
        firstUnplayedStrikerDrill(currentSave)
      } else {
        null
      }
    if (unplayed != null) {
      _uiState.update {
        it.copy(
          unplayedDrillPrompt = unplayed,
          drillPromptDismissedMonthKey = monthKey,
        )
      }
      return
    }
    resumeMonthRun(currentSave)
  }

  fun onDismissUnplayedDrillPrompt() {
    _uiState.update { it.copy(unplayedDrillPrompt = null) }
  }

  fun onPlayPromptedDrill() {
    val prompt = _uiState.value.unplayedDrillPrompt ?: return
    _uiState.update { it.copy(unplayedDrillPrompt = null) }
    onPlayDrill(prompt.slotIndex, prompt.drillType, prompt.level)
  }

  fun onSkipPromptedDrillAndContinue() {
    val state = _uiState.value
    val prompt = state.unplayedDrillPrompt ?: return
    val currentSave = state.activeSave?.withSeasonBaseline() ?: return
    val monthKey = currentSave.player.gameDate.take(7)
    var updatedProgress = currentSave.drillProgress
    prompt.allUnplayedSlots.forEach { (slotIdx, drillType, level) ->
      updatedProgress =
        StrikerDrillEngine.recordDrillResult(
          progress = updatedProgress,
          slotIndex = slotIdx,
          drillType = drillType,
          level = level,
          hits = null,
          totalShots = null,
          skipped = true,
        ).updatedProgress
    }
    val updatedSave =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        drillProgress = updatedProgress,
      )
    _uiState.update {
      it.copy(
        activeSave = updatedSave,
        unplayedDrillPrompt = null,
        drillPromptDismissedMonthKey = monthKey,
      )
    }
    viewModelScope.launch { saveRepository.writeSave(updatedSave) }
    if (updatedSave.proCareer != null) {
      resumeProRun(updatedSave)
    } else {
      resumeMonthRun(updatedSave)
    }
  }

  private fun resumeProRun(currentSave: SaveGame) {
    val engine = proCareerEngine ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      val nextSave =
        engine.startOrResumeProTurn(
          save = currentSave,
          savedAtIso = currentUtcIsoTimestamp(),
        )
      persistAndRouteAfterProStep(nextSave)
    }
  }

  private fun resumeMonthRun(currentSave: SaveGame) {
    val coordinator = stage6Coordinator ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      val nextSave =
        coordinator.startOrResumeMonth(
          save = currentSave,
          savedAtIso = currentUtcIsoTimestamp(),
        )
      persistAndRouteAfterMonthStep(nextSave)
    }
  }

  fun onAcknowledgeChallengeClicked() {
    val currentSave = _uiState.value.activeSave ?: return
    if (_uiState.value.isSimulatingMonth) return
    if (currentSave.proCareer != null) {
      val engine = proCareerEngine ?: return
      viewModelScope.launch {
        _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
        val nextSave =
          engine.acknowledgeProChallengeAndContinue(
            save = currentSave,
            savedAtIso = currentUtcIsoTimestamp(),
          )
        persistAndRouteAfterProStep(nextSave)
      }
      return
    }
    val coordinator = stage6Coordinator ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      val nextSave =
        coordinator.acknowledgePendingChallengeAndContinue(
          save = currentSave,
          savedAtIso = currentUtcIsoTimestamp(),
        )
      persistAndRouteAfterMonthStep(nextSave)
    }
  }

  private suspend fun persistAndRouteAfterProStep(nextSave: SaveGame) {
    val nextRoute =
      when {
        nextSave.proCareer?.careerCompletedAt23 == true -> AppRoute.CONTRACT_SUMMARY
        nextSave.proCareer?.activeWeekRun?.pendingMatch != null -> AppRoute.MATCH
        nextSave.proCareer?.activeWeekRun?.pendingChallenge != null -> AppRoute.CONTINUE
        nextSave.showingMonthReport && nextSave.lastMonthReport != null -> AppRoute.MONTH_REPORT
        else -> AppRoute.CONTINUE
      }
    val syncedSave = runDueOffSeasonBatches(_uiState.value.activeSave, nextSave)
    when (val result = saveRepository.writeSave(syncedSave)) {
      is SaveWriteResult.Success ->
        _uiState.update {
          it.copy(
            activeSave = syncedSave,
            saveStatus = SaveUiStatus.Available,
            isSimulatingMonth = false,
            currentRoute = nextRoute,
            careerError = null,
          )
        }
      is SaveWriteResult.Failure ->
        _uiState.update { it.copy(isSimulatingMonth = false, careerError = result.reason) }
      is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
        _uiState.update { it.copy(isSimulatingMonth = false, careerError = "Could not update save file.") }
    }
  }

  private suspend fun persistAndRouteAfterMonthStep(nextSave: SaveGame) {
    val nextRoute =
      when {
        nextSave.activeScenario != null -> AppRoute.SCENARIO
        nextSave.activeAcademyWeekRun?.pendingMatch != null -> AppRoute.MATCH
        nextSave.activeAcademyWeekRun?.pendingChallenge != null -> AppRoute.CONTINUE
        nextSave.activeMonthRun?.pendingMatch != null -> AppRoute.MATCH
        nextSave.activeMonthRun?.pendingChallenge != null -> AppRoute.CONTINUE
        nextSave.showingMonthReport && nextSave.lastMonthReport != null -> AppRoute.MONTH_REPORT
        else -> AppRoute.CONTINUE
      }
    val syncedSave = runDueOffSeasonBatches(_uiState.value.activeSave, nextSave)
    when (val result = saveRepository.writeSave(syncedSave)) {
      is SaveWriteResult.Success ->
        _uiState.update {
          it.copy(
            activeSave = syncedSave,
            saveStatus = SaveUiStatus.Available,
            isSimulatingMonth = false,
            currentRoute = nextRoute,
            careerError = null,
          )
        }
      is SaveWriteResult.Failure ->
        _uiState.update { it.copy(isSimulatingMonth = false, careerError = result.reason) }
      is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
        _uiState.update { it.copy(isSimulatingMonth = false, careerError = "Could not update save file.") }
    }
  }

  fun onKickOffMatch() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    if (activeMatch.finished || activeMatch.phase != MatchPhase.PRE_MATCH) return

    val updatedMatch = engine.kickOff(activeMatch)
    persistUpdatedMatch(currentSave, updatedMatch)
  }

  fun onMatchLiveTick() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    if (activeMatch.finished || activeMatch.phase != MatchPhase.LIVE) return

    val nextMatch = engine.tickLiveMinute(currentSave.player, activeMatch)
    if (nextMatch == activeMatch) return

    val updatedSave = withUpdatedMatch(currentSave, nextMatch) ?: return
    _uiState.update { it.copy(activeSave = updatedSave) }

    // Write only on phase changes, paused moments, or feed/goal updates to keep tablet I/O light.
    val shouldPersist =
      nextMatch.phase != activeMatch.phase ||
        nextMatch.commentaryLog.size != activeMatch.commentaryLog.size ||
        engine.activeMomentAtCurrentMinute(nextMatch) != null
    if (shouldPersist) {
      viewModelScope.launch {
        saveRepository.writeSave(updatedSave)
      }
    }
  }

  fun onHalfTimeChoiceSelected(choice: HalfTimeChoice) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    if (activeMatch.finished || activeMatch.phase != MatchPhase.HALF_TIME) return

    val nextMatch = engine.applyHalfTimeChoice(currentSave.player, activeMatch, choice)
    persistUpdatedMatch(currentSave, nextMatch)
  }

  fun onToggleMatchSpeed() {
    val currentSave = _uiState.value.activeSave ?: return
    val nextSpeed = if (currentSave.matchFeedSpeed == 2) 1 else 2
    val updated =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        matchFeedSpeed = nextSpeed,
      )
    _uiState.update { it.copy(activeSave = updated) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
    }
  }

  fun onMatchChoiceSelected(choiceIndex: Int) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    if (activeMatch.finished) return

    val updatedMatch =
      engine.resolveCurrentMoment(
        player = currentSave.player,
        state = activeMatch,
        choiceIndex = choiceIndex,
        form = currentSave.currentForm,
      )
    persistUpdatedMatch(currentSave, updatedMatch)
  }

  fun onMatchSimRest() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    if (activeMatch.finished) return

    val finishedMatch =
      engine.simRest(
        player = currentSave.player,
        state = activeMatch,
        form = currentSave.currentForm,
      )
    persistUpdatedMatch(currentSave, finishedMatch)
  }

  fun onMatchTimerExpired() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = matchEngine ?: return
    if (state.isSimulatingMonth) return
    val activeMatch = getActiveMatch(currentSave) ?: return
    val moment = engine.activeMomentAtCurrentMinute(activeMatch) ?: return
    val safeIndex = engine.bestChoiceIndex(currentSave.player, activeMatch, moment, currentSave.currentForm)
    onMatchChoiceSelected(safeIndex)
  }

  fun onMatchTimerToggled(enabled: Boolean) {
    val currentSave = _uiState.value.activeSave ?: return
    val updated =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        bigMomentTimerEnabled = enabled,
      )
    _uiState.update { it.copy(activeSave = updated) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
    }
  }

  private fun withUpdatedMatch(currentSave: SaveGame, updatedMatch: ActiveMatchState): SaveGame? {
    val timestamp = currentUtcIsoTimestamp()
    return when {
      currentSave.activeTournamentMatch != null ->
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          activeTournamentMatch = updatedMatch,
        )
      currentSave.activeTrial?.pendingMatch != null ->
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          activeTrial = currentSave.activeTrial.copy(pendingMatch = updatedMatch),
        )
      currentSave.proCareer?.activeWeekRun?.pendingMatch != null -> {
        val pro = currentSave.proCareer
        val weekRun = pro.activeWeekRun!!
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          proCareer = pro.copy(activeWeekRun = weekRun.copy(pendingMatch = updatedMatch)),
        )
      }
      currentSave.activeAcademyWeekRun?.pendingMatch != null -> {
        val weekRun = currentSave.activeAcademyWeekRun
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          activeAcademyWeekRun = weekRun.copy(pendingMatch = updatedMatch),
        )
      }
      else -> {
        val run = currentSave.activeMonthRun ?: return null
        currentSave.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = timestamp,
          activeMonthRun = run.copy(pendingMatch = updatedMatch),
        )
      }
    }
  }

  private fun persistUpdatedMatch(currentSave: SaveGame, updatedMatch: ActiveMatchState) {
    val updatedSave = withUpdatedMatch(currentSave, updatedMatch) ?: return
    _uiState.update { it.copy(activeSave = updatedSave) }
    viewModelScope.launch {
      // CRITICAL: Persist immediately after key transitions/moments so closing the app never rerolls.
      saveRepository.writeSave(updatedSave)
    }
  }

  fun onContinueAfterMatch() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val coordinator = stage6Coordinator ?: return
    val s7 = stage7Engine
    val proEngine = proCareerEngine
    if (state.isSimulatingMonth) return

    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      when {
        currentSave.activeTournamentMatch != null -> {
          val nextSave = coordinator.finalizeTournamentMatch(currentSave, currentUtcIsoTimestamp())
          when (val result = saveRepository.writeSave(nextSave)) {
            is SaveWriteResult.Success ->
              _uiState.update {
                it.copy(
                  activeSave = nextSave,
                  saveStatus = SaveUiStatus.Available,
                  isSimulatingMonth = false,
                  currentRoute = AppRoute.TOURNAMENTS,
                )
              }
            is SaveWriteResult.Failure ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = result.reason) }
            is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = "Could not update save file.") }
          }
        }
        currentSave.activeTrial?.pendingMatch != null && s7 != null -> {
          val nextSave = s7.finalizeTrialMatch(currentSave, currentUtcIsoTimestamp())
          when (val result = saveRepository.writeSave(nextSave)) {
            is SaveWriteResult.Success ->
              _uiState.update {
                it.copy(
                  activeSave = nextSave,
                  saveStatus = SaveUiStatus.Available,
                  isSimulatingMonth = false,
                  currentRoute = AppRoute.OPPORTUNITIES,
                )
              }
            is SaveWriteResult.Failure ->
              _uiState.update { it.copy(isSimulatingMonth = false, opportunitiesMessage = result.reason) }
            is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
              _uiState.update { it.copy(isSimulatingMonth = false, opportunitiesMessage = "Could not update save file.") }
          }
        }
        currentSave.proCareer?.activeWeekRun?.pendingMatch != null && proEngine != null -> {
          val nextSave = proEngine.acknowledgeProMatchAndContinue(currentSave, currentUtcIsoTimestamp())
          persistAndRouteAfterProStep(nextSave)
        }
        else -> {
          val nextSave = coordinator.acknowledgePendingMatchAndContinue(currentSave, currentUtcIsoTimestamp())
          persistAndRouteAfterMonthStep(nextSave)
        }
      }
    }
  }

  fun onEnterTournament(offer: TournamentOffer) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val coordinator = stage6Coordinator ?: return
    if (state.isSimulatingMonth) return

    when (val res = coordinator.enterTournament(currentSave, offer, currentUtcIsoTimestamp())) {
      is Stage6MonthCoordinator.EnterTournamentResult.Blocked ->
        _uiState.update { it.copy(tournamentError = res.reason) }
      is Stage6MonthCoordinator.EnterTournamentResult.Entered -> {
        viewModelScope.launch {
          _uiState.update { it.copy(isSimulatingMonth = true, tournamentError = null) }
          when (val wr = saveRepository.writeSave(res.updatedSave)) {
            is SaveWriteResult.Success ->
              _uiState.update {
                it.copy(
                  activeSave = res.updatedSave,
                  saveStatus = SaveUiStatus.Available,
                  isSimulatingMonth = false,
                  tournamentError = null,
                )
              }
            is SaveWriteResult.Failure ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = wr.reason) }
            is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = "Could not update save file.") }
          }
        }
      }
    }
  }

  fun onSneakIntoTournament(offer: TournamentOffer) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val coordinator = stage6Coordinator ?: return
    if (state.isSimulatingMonth) return

    when (val res = coordinator.sneakIntoTournament(currentSave, offer, currentUtcIsoTimestamp())) {
      is Stage6MonthCoordinator.SneakTournamentResult.Blocked ->
        _uiState.update { it.copy(tournamentError = res.reason) }
      is Stage6MonthCoordinator.SneakTournamentResult.Caught -> {
        viewModelScope.launch {
          _uiState.update { it.copy(isSimulatingMonth = true, tournamentError = null) }
          when (val wr = saveRepository.writeSave(res.updatedSave)) {
            is SaveWriteResult.Success ->
              _uiState.update {
                it.copy(
                  activeSave = res.updatedSave,
                  saveStatus = SaveUiStatus.Available,
                  isSimulatingMonth = false,
                  tournamentError = res.message,
                )
              }
            is SaveWriteResult.Failure ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = wr.reason) }
            is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = "Could not update save file.") }
          }
        }
      }
      is Stage6MonthCoordinator.SneakTournamentResult.Entered -> {
        viewModelScope.launch {
          _uiState.update { it.copy(isSimulatingMonth = true, tournamentError = null) }
          when (val wr = saveRepository.writeSave(res.updatedSave)) {
            is SaveWriteResult.Success ->
              _uiState.update {
                it.copy(
                  activeSave = res.updatedSave,
                  saveStatus = SaveUiStatus.Available,
                  isSimulatingMonth = false,
                  tournamentError = null,
                )
              }
            is SaveWriteResult.Failure ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = wr.reason) }
            is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
              _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = "Could not update save file.") }
          }
        }
      }
    }
  }

  fun onSelectTournamentDayMode(mode: TournamentDayMode) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val coordinator = stage6Coordinator ?: return
    if (state.isSimulatingMonth) return

    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, tournamentError = null) }
      val nextSave = coordinator.startTournamentDay(currentSave, mode, currentUtcIsoTimestamp())
      val nextRoute = if (nextSave.activeTournamentMatch != null) AppRoute.MATCH else AppRoute.TOURNAMENTS
      when (val wr = saveRepository.writeSave(nextSave)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = nextSave,
              saveStatus = SaveUiStatus.Available,
              isSimulatingMonth = false,
              currentRoute = nextRoute,
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = wr.reason) }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update { it.copy(isSimulatingMonth = false, tournamentError = "Could not update save file.") }
      }
    }
  }

  fun onLeaveFinishedTournament() {
    val currentSave = _uiState.value.activeSave ?: return
    val updated =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        activeTournament = null,
        activeTournamentMatch = null,
      )
    _uiState.update { it.copy(activeSave = updated, tournamentError = null) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
    }
  }

  fun onAcceptJob(job: JobDefinition) {
    val currentSave = _uiState.value.activeSave ?: return
    val base = plannerPlanFor(currentSave)
    val isPro = currentSave.proCareer != null
    val rawWithJob =
      if (!isPro && currentSave.player.age >= JOB_MIN_AGE) {
        val targetJobPts = 3
        val excess = (base.totalAllocatedPoints - base.jobPoints + targetJobPts - MONTHLY_EFFORT_BUDGET).coerceAtLeast(0)
        var r = base.restPoints
        var f = base.friendsAndFamilyPoints
        var c = base.informalChallengePoints
        var s = base.streetMatchPoints
        var d2 = base.drill2Points
        var d1 = base.drill1Points
        var rem = excess
        if (rem > 0) { val take = minOf(r, rem); r -= take; rem -= take }
        if (rem > 0) { val take = minOf(f, rem); f -= take; rem -= take }
        if (rem > 0) { val take = minOf(c, rem); c -= take; rem -= take }
        if (rem > 0) { val take = minOf(s, rem); s -= take; rem -= take }
        if (rem > 0) { val take = minOf(d2, rem); d2 -= take; rem -= take }
        if (rem > 0) { val take = minOf(d1, rem); d1 -= take; rem -= take }
        base.copy(
          drill1Points = d1,
          drill2Points = d2,
          restPoints = r,
          friendsAndFamilyPoints = f,
          jobPoints = targetJobPts,
          streetMatchPoints = s,
          informalChallengePoints = c,
        )
      } else {
        base
      }
    val updatedPlan =
      rawWithJob.sanitizedForPosition(
        position = currentSave.player.position,
        hasActiveJob = !isPro,
        age = currentSave.player.age,
        isProMode = isPro,
      )
    val updated =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        activeJobId = job.id,
        trainingPlan = updatedPlan,
      )
    _uiState.update { it.copy(activeSave = updated, careerError = null) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
    }
  }

  fun onQuitJob() {
    val currentSave = _uiState.value.activeSave ?: return
    val isPro = currentSave.proCareer != null
    val updatedPlan =
      currentSave.trainingPlan.sanitizedForPosition(
        position = currentSave.player.position,
        hasActiveJob = false,
        age = currentSave.player.age,
        isProMode = isPro,
      )
    val updated =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        activeJobId = null,
        trainingPlan = updatedPlan,
      )
    _uiState.update { it.copy(activeSave = updated, careerError = null) }
    viewModelScope.launch {
      saveRepository.writeSave(updated)
    }
  }

  fun onDismissMonthReport() {
    val currentSave = _uiState.value.activeSave ?: return
    val updatedSave =
      currentSave.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = currentUtcIsoTimestamp(),
        showingMonthReport = false,
      )
    _uiState.update {
      it.copy(
        activeSave = updatedSave,
        currentRoute = AppRoute.CONTINUE,
        careerError = null,
      )
    }
    viewModelScope.launch {
      saveRepository.writeSave(updatedSave)
    }
  }

  fun onStartTrial(opportunity: TrialOpportunity) {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val (updated, error) = s7.startTrial(currentSave, opportunity, currentUtcIsoTimestamp())
    if (updated == null) {
      _uiState.update { it.copy(opportunitiesMessage = error) }
      return
    }
    _uiState.update { it.copy(activeSave = updated, opportunitiesMessage = null) }
    viewModelScope.launch { saveRepository.writeSave(updated) }
  }

  fun onPlayTrialDay() {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val engine = matchEngine ?: return
    val nextSave = s7.startNextTrialDay(currentSave, engine, currentUtcIsoTimestamp())
    val nextRoute = if (nextSave.activeTrial?.pendingMatch != null) AppRoute.MATCH else AppRoute.OPPORTUNITIES
    _uiState.update { it.copy(activeSave = nextSave, currentRoute = nextRoute, opportunitiesMessage = null) }
    viewModelScope.launch { saveRepository.writeSave(nextSave) }
  }

  fun onAcknowledgeTrialChallenge() {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val nextSave = s7.finalizeTrialChallenge(currentSave, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = nextSave) }
    viewModelScope.launch { saveRepository.writeSave(nextSave) }
  }

  fun onDismissFinishedTrial() {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val nextSave = s7.dismissFinishedTrial(currentSave, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = nextSave) }
    viewModelScope.launch { saveRepository.writeSave(nextSave) }
  }

  fun onAcceptAcademyOffer(offer: ClubOffer) {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val (updated, error) = s7.acceptAcademyOffer(currentSave, offer, currentUtcIsoTimestamp())
    if (updated == null) {
      _uiState.update { it.copy(opportunitiesMessage = error) }
      return
    }
    _uiState.update {
      it.copy(
        activeSave = updated,
        opportunitiesMessage = "Joined ${offer.clubName} (${offer.tier.name}).",
      )
    }
    viewModelScope.launch { saveRepository.writeSave(updated) }
  }

  fun onAskForMoreWage() {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val result = s7.askForMoreWage(currentSave, currentUtcIsoTimestamp())
    _uiState.update { it.copy(activeSave = result.updatedSave, opportunitiesMessage = result.message) }
    viewModelScope.launch { saveRepository.writeSave(result.updatedSave) }
  }

  fun onAcceptProContract() {
    val currentSave = _uiState.value.activeSave ?: return
    val s7 = stage7Engine ?: return
    val updated = s7.acceptProContract(currentSave, currentUtcIsoTimestamp())
    _uiState.update {
      it.copy(
        activeSave = updated,
        currentRoute = AppRoute.CONTRACT_SUMMARY,
        opportunitiesMessage = null,
      )
    }
    viewModelScope.launch { saveRepository.writeSave(updated) }
  }

  fun getActiveScenarioDefinition(save: SaveGame): ScenarioDefinition? =
    save.activeScenario?.let { stage8Engine?.getScenario(it.scenarioId) }

  fun isScenarioChoiceEnabled(save: SaveGame, choiceIndex: Int): Boolean {
    val engine = stage8Engine ?: return false
    val def = getActiveScenarioDefinition(save) ?: return false
    val choice = def.choices.getOrNull(choiceIndex) ?: return false
    return engine.isChoiceEnabled(choice, save.player)
  }

  fun onScenarioChoiceSelected(choiceIndex: Int) {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = stage8Engine ?: return
    if (state.isSimulatingMonth) return
    val updated = engine.resolveChoice(currentSave, choiceIndex, currentUtcIsoTimestamp())
    if (updated === currentSave) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      when (val result = saveRepository.writeSave(updated)) {
        is SaveWriteResult.Success ->
          _uiState.update {
            it.copy(
              activeSave = updated,
              saveStatus = SaveUiStatus.Available,
              isSimulatingMonth = false,
              currentRoute = AppRoute.SCENARIO,
              careerError = null,
            )
          }
        is SaveWriteResult.Failure ->
          _uiState.update { it.copy(isSimulatingMonth = false, careerError = result.reason) }
        is SaveWriteResult.ConfirmationRequiredForDamagedSave ->
          _uiState.update { it.copy(isSimulatingMonth = false, careerError = "Could not update save file.") }
      }
    }
  }

  fun onContinueAfterScenario() {
    val state = _uiState.value
    val currentSave = state.activeSave ?: return
    val engine = stage8Engine ?: return
    val coordinator = stage6Coordinator ?: return
    if (state.isSimulatingMonth) return
    val timestamp = currentUtcIsoTimestamp()
    val cleared = engine.dismissResolvedScenario(currentSave, timestamp)
    if (cleared.activeScenario != null) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSimulatingMonth = true, careerError = null) }
      val nextSave = coordinator.startOrResumeMonth(cleared, timestamp)
      persistAndRouteAfterMonthStep(nextSave)
    }
  }

  fun onNavigateBack() {
    _uiState.update {
      it.copy(
        currentRoute = AppRoute.START,
        createForm = CreatePlayerFormState(),
        showRerollDialog = false,
        revealSaveError = null,
        wheelState = WheelUiState(),
        clubWheelState = ClubWheelUiState(),
        isSimulatingMonth = false,
        careerError = null,
        tournamentError = null,
        opportunitiesMessage = null,
        messagesFeedback = null,
        shopFeedback = null,
        isBuyingShopItem = false,
        isProcessingInboxAction = false,
      )
    }
    refreshSaveStatus()
  }

  private fun currentUtcIsoTimestamp(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date())
  }

  class Factory(
    private val saveRepository: SaveRepository,
    private val nationRepository: NationRepository,
    private val archetypeRepository: ArchetypeRepository,
    private val specialSkillRepository: SpecialSkillRepository,
    private val injuryDefinitionRepository: InjuryDefinitionRepository,
    private val monthCommentRepository: MonthCommentRepository,
    private val momentRepository: MomentRepository,
    private val jobRepository: JobRepository,
    private val tournamentCatalogRepository: TournamentCatalogRepository,
    private val clubRepository: ClubRepository,
    private val scenarioRepository: ScenarioRepository,
    private val worldPlayerRepository: WorldPlayerRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
        return MainViewModel(
          saveRepository = saveRepository,
          nationRepository = nationRepository,
          archetypeRepository = archetypeRepository,
          specialSkillRepository = specialSkillRepository,
          injuryDefinitionRepository = injuryDefinitionRepository,
          monthCommentRepository = monthCommentRepository,
          momentRepository = momentRepository,
          jobRepository = jobRepository,
          tournamentCatalogRepository = tournamentCatalogRepository,
          clubRepository = clubRepository,
          scenarioRepository = scenarioRepository,
          worldPlayerRepository = worldPlayerRepository,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
