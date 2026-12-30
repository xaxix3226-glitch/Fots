package com.example.domain.repository

import com.example.domain.model.Archetype
import com.example.domain.model.ClubDefinition
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchMoment
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.Nation
import com.example.domain.model.SaveGame
import com.example.domain.model.ScenarioDefinition
import com.example.domain.model.SpecialSkill
import com.example.domain.model.TournamentCatalog

sealed interface SaveLoadResult {
  data object NoSave : SaveLoadResult
  data class Valid(val save: SaveGame) : SaveLoadResult
  data class Corrupted(val reason: String) : SaveLoadResult
}

sealed interface SaveWriteResult {
  data class Success(val backupFileName: String? = null) : SaveWriteResult
  data object ConfirmationRequiredForDamagedSave : SaveWriteResult
  data class Failure(val reason: String) : SaveWriteResult
}

interface NationRepository {
  suspend fun getNations(): List<Nation>
}

interface ArchetypeRepository {
  suspend fun getArchetypes(): List<Archetype>
}

interface SpecialSkillRepository {
  suspend fun getSpecialSkills(): List<SpecialSkill>
}

interface InjuryDefinitionRepository {
  suspend fun getInjuryDefinitions(): List<InjuryDefinition>
}

interface MonthCommentRepository {
  suspend fun getCommentTemplates(): List<MonthCommentTemplate>
}

interface MomentRepository {
  suspend fun getMoments(): List<MatchMoment>
}

interface JobRepository {
  suspend fun getJobs(): List<JobDefinition>
}

interface TournamentCatalogRepository {
  suspend fun getTournamentCatalog(): TournamentCatalog
}

interface ClubRepository {
  suspend fun getClubs(): List<ClubDefinition>
}

interface ScenarioRepository {
  suspend fun getScenarios(): List<ScenarioDefinition>
}

interface SaveRepository {
  suspend fun loadSave(): SaveLoadResult

  /**
   * Saves [saveGame] to the single local slot.
   * If an existing save file is damaged/unreadable, it will NOT be overwritten
   * unless [confirmOverwriteDamaged] is true, in which case a backup copy is created first.
   */
  suspend fun writeSave(
    saveGame: SaveGame,
    confirmOverwriteDamaged: Boolean = false,
  ): SaveWriteResult
}
