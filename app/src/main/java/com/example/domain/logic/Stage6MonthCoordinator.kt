package com.example.domain.logic

import com.example.domain.model.PlayerTally
import com.example.domain.model.SeasonRecord
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveChallengeState
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.ActiveMonthRun
import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeBounds
import com.example.domain.model.AttributeChange
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.CommentContext
import com.example.domain.model.CommentSpeaker
import com.example.domain.model.DAYS_PER_SLOT
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.FORM_DECAY_DAYS
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.JobDefinition
import com.example.domain.model.LEAGUE_MATCHES_PER_MONTH
import com.example.domain.model.LEAGUE_MATCH_ENERGY_COST
import com.example.domain.model.MONTHLY_ENERGY_RECOVERY
import com.example.domain.model.MONTHLY_SLOT_COUNT
import com.example.domain.model.MONTH_DURATION_DAYS
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthReport
import com.example.domain.model.NEGLECT_THRESHOLD_MONTHS
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.PlayerBounds
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.REST_ENERGY_RESTORE
import com.example.domain.model.ReportCardSummary
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SPEND_TIME_ENERGY_COST
import com.example.domain.model.SaveGame
import com.example.domain.model.SlotActivityType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.TrophyEntry
import com.example.domain.model.TrophyKind
import com.example.domain.model.valueOf
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin coordinator for Stage 6: interactive month runner (pausing cleanly
 * on Street matches and Informal challenges), tournaments, school, happiness,
 * allowances, and jobs.
 */
class Stage6MonthCoordinator(
  private val specialSkills: List<SpecialSkill>,
  private val injuryDefinitions: List<InjuryDefinition>,
  private val commentTemplates: List<MonthCommentTemplate>,
  private val jobs: List<JobDefinition>,
  private val tournamentCatalog: TournamentCatalog,
  val matchEngine: MatchEngine,
  val stage7Engine: Stage7Engine? = null,
  val stage8Engine: Stage8Engine? = null,
) {
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }
  val skillByIdPublic: Map<String, SpecialSkill> get() = skillById
  private val jobById: Map<String, JobDefinition> = jobs.associateBy { it.id }

  fun getJob(id: String?): JobDefinition? = id?.let { jobById[it] }

  fun getAllJobs(): List<JobDefinition> = jobs

  fun ensureMonthlyOffers(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    val isPro = save.signedProContract != null || save.proCareer != null
    var updated =
      if (save.offersInitializedForDate == save.player.gameDate) {
        if (isPro && save.tournamentOffers.isNotEmpty()) {
          save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            tournamentOffers = emptyList(),
          )
        } else {
          save
        }
      } else {
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          tournamentOffers = if (isPro) emptyList() else rollTournamentOffers(rng),
          jobOffers = if (isPro) emptyList() else rollJobOffers(save.player, rng),
          offersInitializedForDate = save.player.gameDate,
        )
      }
    if (stage7Engine != null) {
      updated = stage7Engine.ensureMonthlyOpportunities(updated, savedAtIso, rng)
    }
    return updated
  }

  fun rollTournamentOffers(rng: Random = Random.Default): List<TournamentOffer> {
    val count = rng.nextInt(0, 3) // 0-2 monthly
    val entryOptions = listOf(2L, 3L, 5L, 8L)
    val names = tournamentCatalog.names.shuffled(rng)
    return List(count) { idx ->
      val name = names.getOrElse(idx) { tournamentCatalog.names[rng.nextInt(tournamentCatalog.names.size)] }
      TournamentOffer(
        id = "tourn_${idx}_${rng.nextInt(1000, 9999)}",
        name = name,
        totalDays = rng.nextInt(3, 6), // 3-5 days
        entryFee = entryOptions[rng.nextInt(entryOptions.size)],
      )
    }
  }

  fun rollJobOffers(player: Player, rng: Random = Random.Default): List<String> {
    if (player.age < JOB_MIN_AGE) return emptyList()
    val eligible = jobs.filter { player.school >= it.minSchool }
    if (eligible.isEmpty()) return emptyList()
    val count = rng.nextInt(3, 6).coerceAtMost(eligible.size) // 3-5 offers
    return eligible.shuffled(rng).take(count).map { it.id }
  }

  data class TournamentEligibility(
    val canEnterFreely: Boolean,
    val canSneakIn: Boolean,
    val reason: String? = null,
  )

  fun evaluateTournamentEligibility(save: SaveGame, offer: TournamentOffer): TournamentEligibility {
    if (save.signedProContract != null || save.proCareer != null) {
      return TournamentEligibility(
        canEnterFreely = false,
        canSneakIn = false,
        reason = "No new tournaments after signing a pro contract.",
      )
    }
    val player = save.player
    if (player.injuries.any { it.daysRemaining > 0 }) {
      return TournamentEligibility(false, false, "Cannot enter while injured.")
    }
    if (save.tournamentsBlockedBySchool) {
      return TournamentEligibility(false, false, "Coach refused: school grades are too low.")
    }
    if (save.activeTournament != null) {
      return TournamentEligibility(false, false, "Finish your current tournament first.")
    }
    val canPay = player.money >= offer.entryFee
    val strugglingSponsorEligible = player.familyWealth == FamilyWealth.STRUGGLING && player.reputation >= 10
    if (!canPay && !strugglingSponsorEligible) {
      return TournamentEligibility(false, false, "Not enough money for entry fee.")
    }

    val effectiveTier =
      stage7Engine?.getClub(save)?.tier?.toAcademyTier()
        ?: player.academyTier
        ?: AcademyTier.NONE
    if (effectiveTier == AcademyTier.NONE || effectiveTier == AcademyTier.HOME_TEAM) {
      return TournamentEligibility(canEnterFreely = true, canSneakIn = false, reason = null)
    }

    val trustTooLow = save.coachTrust < 40
    val redEnergy = EnergyBand.fromEnergy(player.energy) == EnergyBand.RED
    if (!trustTooLow && !redEnergy) {
      return TournamentEligibility(canEnterFreely = true, canSneakIn = false, reason = null)
    }
    val reason =
      when {
        trustTooLow && redEnergy -> "Coach refused: trust is below 40 and energy is red."
        trustTooLow -> "Coach refused: trust must be 40 or higher."
        else -> "Coach refused: energy is red."
      }
    return TournamentEligibility(canEnterFreely = false, canSneakIn = true, reason = reason)
  }

  fun canEnterTournament(save: SaveGame, offer: TournamentOffer): Pair<Boolean, String?> {
    val eligibility = evaluateTournamentEligibility(save, offer)
    return eligibility.canEnterFreely to eligibility.reason
  }

  sealed interface EnterTournamentResult {
    data class Entered(val updatedSave: SaveGame, val paidByCoach: Boolean) : EnterTournamentResult
    data class Blocked(val reason: String) : EnterTournamentResult
  }

  sealed interface SneakTournamentResult {
    data class Entered(val updatedSave: SaveGame, val paidByCoach: Boolean) : SneakTournamentResult
    data class Caught(val updatedSave: SaveGame, val message: String) : SneakTournamentResult
    data class Blocked(val reason: String) : SneakTournamentResult
  }

  fun enterTournament(
    save: SaveGame,
    offer: TournamentOffer,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): EnterTournamentResult {
    val eligibility = evaluateTournamentEligibility(save, offer)
    if (!eligibility.canEnterFreely) {
      return EnterTournamentResult.Blocked(eligibility.reason ?: "Cannot enter tournament.")
    }
    return enterTournamentInternal(save, offer, savedAtIso, rng)
  }

  fun sneakIntoTournament(
    save: SaveGame,
    offer: TournamentOffer,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SneakTournamentResult {
    val eligibility = evaluateTournamentEligibility(save, offer)
    if (!eligibility.canSneakIn) {
      return if (eligibility.canEnterFreely) {
        when (val res = enterTournamentInternal(save, offer, savedAtIso, rng)) {
          is EnterTournamentResult.Entered -> SneakTournamentResult.Entered(res.updatedSave, res.paidByCoach)
          is EnterTournamentResult.Blocked -> SneakTournamentResult.Blocked(res.reason)
        }
      } else {
        SneakTournamentResult.Blocked(eligibility.reason ?: "Cannot sneak into tournament.")
      }
    }

    if (rng.nextDouble() < SNEAK_CAUGHT_CHANCE) {
      val nextTrust = (save.coachTrust - SNEAK_TRUST_PENALTY).coerceIn(0, 100)
      val message = "Caught sneaking into ${offer.name}! Entry blocked and coach trust -$SNEAK_TRUST_PENALTY."
      val updatedSave =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          coachTrust = nextTrust,
          tournamentOffers = save.tournamentOffers.filterNot { it.id == offer.id },
          scoutNotices = (save.scoutNotices + message).takeLast(12),
        )
      return SneakTournamentResult.Caught(updatedSave, message)
    }

    return when (val res = enterTournamentInternal(save, offer, savedAtIso, rng)) {
      is EnterTournamentResult.Entered -> SneakTournamentResult.Entered(res.updatedSave, res.paidByCoach)
      is EnterTournamentResult.Blocked -> SneakTournamentResult.Blocked(res.reason)
    }
  }

  private fun enterTournamentInternal(
    save: SaveGame,
    offer: TournamentOffer,
    savedAtIso: String,
    rng: Random,
  ): EnterTournamentResult {
    val player = save.player
    val coachEligible = player.familyWealth == FamilyWealth.STRUGGLING && player.reputation >= 10
    val coachPays = coachEligible && rng.nextDouble() < 0.20
    if (!coachPays && player.money < offer.entryFee) {
      return EnterTournamentResult.Blocked("Not enough money for entry fee.")
    }

    val teamName = tournamentTeamName(player)
    val tournamentSeed = rng.nextLong()
    val (teams, remainingIds) =
      LeagueAndRivalsEngine.initializeTournamentBracket(
        userTeamName = teamName,
        player = player,
        totalDays = offer.totalDays,
        seed = tournamentSeed,
      )
    val newMoney = if (coachPays) player.money else (player.money - offer.entryFee).coerceAtLeast(0L)
    val tournament =
      ActiveTournamentState(
        id = offer.id,
        name = offer.name,
        totalDays = offer.totalDays,
        currentDay = 1,
        entryFee = offer.entryFee,
        paidByCoach = coachPays,
        seed = tournamentSeed,
        teamName = teamName,
        teams = teams,
        remainingTeamIds = remainingIds,
      )
    return EnterTournamentResult.Entered(
      updatedSave =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          player = player.copy(money = newMoney),
          tournamentOffers = save.tournamentOffers.filterNot { it.id == offer.id },
          activeTournament = tournament,
          activeTournamentMatch = null,
        ),
      paidByCoach = coachPays,
    )
  }

  fun startTournamentDay(
    save: SaveGame,
    mode: TournamentDayMode,
    savedAtIso: String,
  ): SaveGame {
    val tournament = save.activeTournament ?: return save
    if (tournament.finished || save.activeTournamentMatch != null) return save
    val player = save.player

    val pairIdx = tournament.remainingTeamIds.indexOf("t_team_0")
    val oppId =
      if (pairIdx >= 0) {
        val partnerIdx = if (pairIdx % 2 == 0) pairIdx + 1 else pairIdx - 1
        tournament.remainingTeamIds.getOrNull(partnerIdx)
      } else {
        null
      }
    val oppTeam = oppId?.let { id -> tournament.teams.firstOrNull { it.id == id } }
    val userTeam = tournament.teams.firstOrNull { it.id == "t_team_0" }

    val newEnergy = (player.energy + mode.energyDelta).coerceIn(0, 100)
    if (mode == TournamentDayMode.REST) {
      // Team plays without you; result decided by strength.
      val rng = Random(tournament.seed xor (tournament.currentDay.toLong() * 7919L))
      val base = 3.0 + (player.age - 12) * 1.2
      val teamStr = userTeam?.strength ?: (base + rng.nextInt(-2, 3)).roundToInt().coerceIn(1, 25)
      val oppStr = oppTeam?.strength ?: (base + rng.nextInt(-2, 3)).roundToInt().coerceIn(1, 25)
      val winChance = (0.5 + (teamStr - oppStr) * 0.08).coerceIn(0.15, 0.85)
      val won = rng.nextDouble() < winChance
      val homeGoals = if (won) rng.nextInt(1, 4) else rng.nextInt(0, 2)
      val awayGoals = if (won) rng.nextInt(0, homeGoals) else rng.nextInt(homeGoals + 1, homeGoals + 3)
      val nextSave =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          player = player.copy(energy = newEnergy),
        )
      return finishTournamentDay(
        save = nextSave,
        won = won,
        matchRating = null,
        summaryText =
          if (won) "You rested. Your team won without you ($homeGoals–$awayGoals)."
          else "You rested. Your team was knocked out ($homeGoals–$awayGoals).",
        savedAtIso = savedAtIso,
        userHomeGoals = homeGoals,
        userAwayGoals = awayGoals,
        userShootoutWin = null,
        userStatLine = null,
      )
    }

    val matchSeed = tournament.seed xor (tournament.currentDay.toLong() * 104729L)
    val oppStrength = oppTeam?.strength ?: tournamentOpponentStrength(player.age, tournament.currentDay, matchSeed)
    val oppName = oppTeam?.name ?: "Opponent"
    val match =
      matchEngine.startMatch(
        matchId = "${tournament.id}_day_${tournament.currentDay}",
        player = player.copy(energy = newEnergy),
        form = save.currentForm,
        context = MatchContextType.TOURNAMENT_MATCH,
        title = if (tournament.isFinal) "${tournament.name} · Final" else "${tournament.name} · Day ${tournament.currentDay}",
        isFinal = tournament.isFinal,
        dayMode = mode,
        seed = matchSeed,
        scenarioSuccessModifier = save.nextMatchSuccessMod,
        competitionName = tournament.name,
        teamName = tournament.teamName.ifBlank { tournamentTeamName(player) },
        opponentName = oppName,
        opponentStrengthOverride = oppStrength,
        squad = userTeam?.players.orEmpty(),
        opponentSquad = oppTeam?.players.orEmpty(),
      )

    val updatedSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = player.copy(energy = newEnergy),
        activeTournamentMatch = match,
        nextMatchSuccessMod = 0,
      )
    return if (match.finished) finalizeTournamentMatch(updatedSave, savedAtIso) else updatedSave
  }

  fun finalizeTournamentMatch(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val match = save.activeTournamentMatch ?: return save
    if (!match.finished) return save
    val won = MatchEngine.isMatchWon(match)
    val updatedPlayer = applyMatchEffectsToPlayer(save.player, match)
    val newRatings = (listOf(match.rating) + save.recentMatchRatings).take(5)
    val nextHarmony = (save.teammateHarmony + match.bigMomentSuccesses).coerceIn(0, 100)
    val nextBest = maxOf(save.bestMatchRating, match.rating)
    val summary =
      "${match.teamGoals}–${match.oppGoals} · Rating ${match.rating}" +
        (if (match.wonByShootout == true) " (Shootout win)" else if (match.wonByShootout == false) " (Shootout loss)" else "")
    var intermediate =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = updatedPlayer,
        recentMatchRatings = newRatings,
        daysSinceLastMatch = 0,
        activeTournamentMatch = null,
        teammateHarmony = nextHarmony,
        totalMatchesPlayed = save.totalMatchesPlayed + 1,
        bestMatchRating = nextBest,
      ).recordMatch(match)
    if (stage7Engine != null) {
      val scoutRng = Random(match.seed xor 0x7F4A7C159E3779B9UL.toLong())
      val scout = stage7Engine.rollScoutEncounter(intermediate, isTournament = true, lastFormRating = match.rating, rng = scoutRng)
      intermediate = applyScoutOutcomeToSave(intermediate, scout)
    }
    val userLine =
      MatchPlayerStatLine(
        playerId = LeagueAndRivalsEngine.USER_PLAYER_ID,
        playerName = updatedPlayer.name,
        teamId = "t_team_0",
        position = updatedPlayer.position,
        goals = match.goalsScored,
        assists = match.assists,
        tackles = match.tacklesWon,
        saves = match.savesMade,
        rating = match.rating,
        started = match.isStarterRole,
        isUser = true,
      )
    return finishTournamentDay(
      save = intermediate,
      won = won,
      matchRating = match.rating,
      summaryText = summary,
      savedAtIso = savedAtIso,
      userHomeGoals = match.teamGoals,
      userAwayGoals = match.oppGoals,
      userShootoutWin = match.wonByShootout,
      userStatLine = userLine,
    )
  }

  /** Each round of a tournament brings a tougher opponent. */
  private fun tournamentOpponentStrength(age: Int, day: Int, seed: Long): Int {
    val base = 3.0 + (age - 12) * 1.2
    return (base + (day - 1) + Random(seed xor 0x524F554E44L).nextInt(-1, 2)).roundToInt().coerceIn(1, 25)
  }

  private fun finishTournamentDay(
    save: SaveGame,
    won: Boolean,
    matchRating: Double?,
    summaryText: String,
    savedAtIso: String,
    userHomeGoals: Int = if (won) 1 else 0,
    userAwayGoals: Int = if (won) 0 else 1,
    userShootoutWin: Boolean? = null,
    userStatLine: MatchPlayerStatLine? = null,
  ): SaveGame {
    val tournament = save.activeTournament ?: return save
    if (tournament.finished) return save
    var player = save.player
    var rep = player.reputation
    var vis = player.hiddenScoutVisibility
    var money = player.money

    if (matchRating != null && matchRating >= 7.0) {
      rep += 1
      vis += 2
    }
    if (won) {
      rep += 1
      vis += 2
    }

    val injured = player.injuries.any { it.daysRemaining > 0 }
    val progressedTournament =
      LeagueAndRivalsEngine.advanceTournamentRoundAndMaybeFinish(
        state = tournament,
        userWonMatch = won,
        userHomeGoals = userHomeGoals,
        userAwayGoals = userAwayGoals,
        userShootoutWin = userShootoutWin,
        userStatLine = userStatLine,
        userWithdrewInjured = injured && won && !tournament.isFinal,
        seed = tournament.seed,
      )

    val updatedRatings = if (matchRating != null) progressedTournament.matchRatings + matchRating else progressedTournament.matchRatings
    val updatedTournament =
      when {
        won && tournament.isFinal -> {
          // Trophy win: 3x entry prize, +5 rep, +10 visibility.
          money += tournament.entryFee * 3L
          rep += 5
          vis += 10
          progressedTournament.copy(
            matchRatings = updatedRatings,
            wonTrophy = true,
            finished = true,
            lastDaySummary = "$summaryText · Champion! +€${tournament.entryFee * 3L}",
          )
        }
        !won && tournament.isFinal -> {
          // Runner-up: 1x entry prize.
          money += tournament.entryFee
          progressedTournament.copy(
            matchRatings = updatedRatings,
            eliminated = true,
            finished = true,
            lastDaySummary = "$summaryText · Runner-up +€${tournament.entryFee}",
          )
        }
        !won || injured -> {
          progressedTournament.copy(
            matchRatings = updatedRatings,
            eliminated = true,
            finished = true,
            lastDaySummary = if (injured && won) "$summaryText · Withdrew due to injury." else summaryText,
          )
        }
        else -> {
          progressedTournament.copy(
            currentDay = tournament.currentDay + 1,
            matchRatings = updatedRatings,
            lastDaySummary = summaryText,
          )
        }
      }

    player =
      player.copy(
        reputation = rep.coerceIn(0, 100),
        hiddenScoutVisibility = vis.coerceIn(0, 100),
        money = money.coerceAtLeast(0L),
      )

    val trophyEarned = if (won && tournament.isFinal) 1 else 0
    val monthYearLabel = GameCalendar.formatMonthYear(player.gameDate)
    val newTrophyEntry =
      when {
        won && tournament.isFinal ->
          TrophyEntry(
            id = "${tournament.id}_${tournament.seed}_${player.gameDate}_${save.trophies.size}",
            kind = TrophyKind.TROPHY,
            tournamentName = tournament.name,
            monthYear = monthYearLabel,
            age = player.age,
            team = tournament.teamName.ifBlank { tournamentTeamName(player) },
            averageRating = updatedRatings.takeIf { it.isNotEmpty() }?.average(),
          )
        !won && tournament.isFinal ->
          TrophyEntry(
            id = "${tournament.id}_${tournament.seed}_${player.gameDate}_${save.trophies.size}",
            kind = TrophyKind.MEDAL,
            tournamentName = tournament.name,
            monthYear = monthYearLabel,
            age = player.age,
            team = tournament.teamName.ifBlank { tournamentTeamName(player) },
            averageRating = updatedRatings.takeIf { it.isNotEmpty() }?.average(),
          )
        else -> null
      }
    val updatedTrophies =
      if (newTrophyEntry != null) listOf(newTrophyEntry) + save.trophies else save.trophies

    val (updatedHistory, updatedTotals) =
      if (updatedTournament.finished) {
        val record =
          LeagueAndRivalsEngine.buildHistoryRecord(
            state = updatedTournament,
            monthYear = monthYearLabel,
            age = player.age,
          )
        if (save.tournamentHistory.none { it.id == record.id }) {
          LeagueAndRivalsEngine.appendTournamentHistory(
            existing = save.tournamentHistory,
            existingTotals = save.tournamentHistoryTotals,
            record = record,
          )
        } else {
          save.tournamentHistory to save.tournamentHistoryTotals
        }
      } else {
        save.tournamentHistory to save.tournamentHistoryTotals
      }

    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      player = player,
      activeTournament = updatedTournament,
      totalTrophiesWon = save.totalTrophiesWon + trophyEarned,
      trophies = updatedTrophies,
      tournamentHistory = updatedHistory,
      tournamentHistoryTotals = updatedTotals,
    )
  }

  /**
   * Starts (or resumes) the monthly simulation. Advances automatically through
   * automatic slots and stops at the first interactive Street match / Challenge
   * or when the month finishes.
   */
  fun startOrResumeMonth(
    save: SaveGame,
    savedAtIso: String,
    seed: Long = Random.Default.nextLong(),
  ): SaveGame {
    if (AcademyWeeklyEngine.isAcademyWeeklyMode(save, stage7Engine)) {
      return AcademyWeeklyEngine.startOrResumeWeek(
        save = save,
        coordinator = this,
        savedAtIso = savedAtIso,
        seed = seed,
      )
    }

    if (save.activeScenario != null) {
      return save
    }
    val afterScenarioCheck =
      if (save.activeMonthRun == null && stage8Engine != null) {
        val rolled =
          stage8Engine.rollScenarioForMonth(
            save = save,
            savedAtIso = savedAtIso,
            rng = Random(seed xor 0x243F6A8885A308D3UL.toLong()),
          )
        if (rolled.activeScenario != null) {
          return rolled
        }
        rolled
      } else {
        save
      }

    val prepared =
      if (afterScenarioCheck.activeMonthRun != null) {
        afterScenarioCheck
      } else {
        val player = afterScenarioCheck.player
        val job = getJob(afterScenarioCheck.activeJobId)
        val plan =
          afterScenarioCheck.trainingPlan.sanitizedForPosition(
            position = player.position,
            hasActiveJob = job != null,
            age = player.age,
            isProMode = false,
          )
        val recoveredEnergy = min(PlayerBounds.MAX_METER, player.energy + MONTHLY_ENERGY_RECOVERY)
        val snapshot =
          MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)
            .associateWith { key -> player.attributes.valueOf(key)!!.value }

        // Happiness decays by -3/month; school is frozen (no grade decay or benching).
        val nextHappiness = (player.happiness - 3).coerceIn(0, 100)
        val skippedTraining =
          plan.drill1Points == 0 &&
            plan.drill2Points == 0 &&
            plan.streetMatchPoints == 0 &&
            plan.informalChallengePoints == 0 &&
            plan.jobPoints == 0

        // Stage 7: Automatic free academy training sessions (zero energy / zero injury cost).
        val club = stage7Engine?.getClub(save)
        var attrsAfterAcademy = player.attributes
        val initialExecuted = mutableMapOf<AttributeGroup, Int>()
        if (club != null) {
          val academyRng = Random(seed xor 0x6A09E667F3BCC908UL.toLong())
          val ownedSkills = player.specialSkills.mapNotNull { skillById[it] }
          val boosted = ownedSkills.flatMapTo(mutableSetOf()) { it.bonuses.keys }
          val happinessMult = if (nextHappiness < 40) 0.8 else 1.0
          val academyPlaceTier = club.tier.toAcademyTier()
          for (group in Stage7Engine.freeAcademyTrainingGroups(player.position)) {
            val slotNum = (initialExecuted[group] ?: 0) + 1
            initialExecuted[group] = slotNum
            for (key in AttributeKey.entries.filter { it.group == group }) {
              val cur = attrsAfterAcademy.valueOf(key) ?: continue
              val gain =
                MonthSimulator.computeSlotGain(
                  currentValue = cur.value,
                  group = group,
                  intensityMultiplier = TrainingIntensity.NORMAL.gainMultiplier,
                  placeTier = academyPlaceTier,
                  hiddenGrowthRate = player.hiddenGrowthRate,
                  randomFactor = academyRng.nextDouble() * 0.4 + 0.8,
                  groupSlotNumber = slotNum,
                  hasSkillBoost = key in boosted,
                  energyBand = EnergyBand.GREEN,
                  specialisedGroup = null,
                ) * happinessMult
              attrsAfterAcademy = attrsAfterAcademy.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
            }
          }
        }

        val run =
          ActiveMonthRun(
            startDate = player.gameDate,
            monthLabel = GameCalendar.formatMonthYear(player.gameDate),
            orderedSlots = emptyList(),
            nextSlotIndex = 0,
            startEnergyAfterRecovery = recoveredEnergy,
            executedTrainingSlots = initialExecuted,
            hadAnyInjuredDays = player.injuries.any { it.daysRemaining > 0 },
            startAttributesSnapshot = snapshot,
            seed = seed,
            schoolBefore = player.school,
            happinessBefore = player.happiness,
            moneyBefore = player.money,
            leagueMatchesRemaining = if (club != null) LEAGUE_MATCHES_PER_MONTH else 0,
            skippedTrainingAllRest = skippedTraining,
            effortPassiveApplied = false,
            streetMatchesRemaining = plan.streetMatchesCount,
            challengesRemaining = plan.informalChallengesCount,
          )
        afterScenarioCheck.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          player =
            player.copy(
              attributes = attrsAfterAcademy,
              energy = recoveredEnergy,
              happiness = nextHappiness,
            ),
          trainingPlan = plan,
          activeMonthRun = run,
        )
      }

    return advanceMonthRun(prepared, savedAtIso)
  }

  fun advanceMonthRun(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    while (true) {
      val run = currentSave.activeMonthRun ?: return currentSave
      if (run.pendingChallenge != null || run.pendingMatch != null) return currentSave

      // Step 1: Execute passive effort items (Drills, Rest, Job, Friends & family) once.
      if (!run.effortPassiveApplied) {
        currentSave = applyMonthlyPassiveEffort(currentSave, run, savedAtIso)
        continue
      }

      val player = currentSave.player
      val isInjuredNow = player.injuries.any { it.daysRemaining > 0 }

      // Step 2: Play queued Street matches (skipped if injured mid-month).
      if (run.streetMatchesRemaining > 0 && !isInjuredNow) {
        val energyAfterCost = (player.energy - EffortPlannerEngine.STREET_MATCH_ENERGY_COST).coerceIn(0, 100)
        val matchSeed = run.seed xor ((run.stepCounter + 1L) * 0x94D049BB133111EBUL.toLong())
        val match =
          matchEngine.startMatch(
            matchId = "street_${run.matchesPlayed}_${run.stepCounter}",
            player = player,
            form = currentSave.currentForm,
            context = MatchContextType.STREET_MATCH,
            title = "Street match",
            isFinal = false,
            dayMode = null,
            seed = matchSeed,
            scenarioSuccessModifier = currentSave.nextMatchSuccessMod,
            competitionName = "Street match",
            bootsSuccessModifier = ShopEngine.bestBootsBonus(currentSave),
          )
        val pausedSave =
          currentSave.copy(
            savedAtIso = savedAtIso,
            player = player.copy(energy = energyAfterCost),
            nextMatchSuccessMod = 0,
            activeMonthRun =
              run.copy(
                stepCounter = run.stepCounter + 1,
                pendingMatch = match,
                streetMatchesRemaining = run.streetMatchesRemaining - 1,
              ),
          )
        return if (match.finished) acknowledgePendingMatchAndContinue(pausedSave, savedAtIso) else pausedSave
      }

      // Step 3: Play queued Informal challenges (skipped if injured mid-month).
      if (run.challengesRemaining > 0 && !isInjuredNow) {
        val stepRng = Random(run.seed xor ((run.stepCounter + 1L) * 0xBF58476D1CE4E5B9UL.toLong()))
        val keys = MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)
        val attrKey = keys[stepRng.nextInt(keys.size)]
        val attrValue = player.attributes.valueOf(attrKey)!!.value
        val target = 3.0 + (player.age - 12) * 1.2
        val chance = (50.0 + 4.0 * (attrValue - target)).roundToInt().coerceIn(5, 95)
        val succeeded = stepRng.nextInt(100) < chance
        val happinessMult = if (player.happiness < 40) 0.8 else 1.0
        val gain = (if (succeeded) 0.08 else 0.02) * happinessMult
        val repGain = if (succeeded) 1 else 0

        val energyBand = EnergyBand.fromEnergy(player.energy)
        val hasIronJoints = hasSkillEffect(player, MonthSimulator.EFFECT_FEWER_INJURIES)
        val hasQuickHealer = hasSkillEffect(player, MonthSimulator.EFFECT_SHORTER_INJURIES)
        val injChance =
          MonthSimulator.computeInjuryChance(
            TrainingIntensity.LIGHT.baseInjuryChance,
            energyBand,
            hasIronJoints,
          )
        var inj: Injury? = null
        var majorLoss: AttributeKey? = null
        if (stepRng.nextDouble() < injChance) {
          inj = rollInjury(hasQuickHealer, stepRng)
          if (inj.severity == InjurySeverity.MAJOR) {
            val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (player.attributes.valueOf(it)?.value ?: 1) > 1 }
            if (eligible.isNotEmpty()) majorLoss = eligible[stepRng.nextInt(eligible.size)]
          }
        }

        val challenge =
          ActiveChallengeState(
            challengeId = "chal_${run.challengesPlayed}_${stepRng.nextInt(1000, 9999)}",
            attribute = attrKey,
            attributeValue = attrValue,
            successChancePercent = chance,
            succeeded = succeeded,
            progressGain = gain,
            reputationGain = repGain,
            energyCost = EffortPlannerEngine.CHALLENGE_ENERGY_COST,
            injuryTriggered = inj,
            majorLossAttribute = majorLoss,
          )
        return currentSave.copy(
          savedAtIso = savedAtIso,
          activeMonthRun =
            run.copy(
              stepCounter = run.stepCounter + 1,
              pendingChallenge = challenge,
              challengesRemaining = run.challengesRemaining - 1,
            ),
        )
      }

      // Step 4: Play League matches (if in club) or finalize.
      val club = stage7Engine?.getClub(currentSave)
        if (
          run.leagueMatchesRemaining > 0 &&
          stage7Engine != null &&
          club != null &&
          player.injuries.none { it.daysRemaining > 0 }
        ) {
          val matchNum = run.leagueMatchesAttempted + 1
          val leagueRng = Random(run.seed xor (matchNum.toLong() * 0xD6E8FEB86659FD93UL.toLong()))
          val outcome = stage7Engine.selectForLeagueMatch(player, club, currentSave.coachTrust, currentSave.currentForm, leagueRng)
          when (outcome) {
            LeagueSelectionOutcome.COACH_RESTED -> {
              currentSave =
                currentSave.copy(
                  savedAtIso = savedAtIso,
                  activeMonthRun =
                    run.copy(
                      leagueMatchesRemaining = run.leagueMatchesRemaining - 1,
                      leagueMatchesAttempted = matchNum,
                      leagueMatchSummaries = run.leagueMatchSummaries + "Match $matchNum: rested by coach.",
                    ),
                )
              currentSave = playLeagueRounds(currentSave, run.startDate, matchNum, 1)
              continue
            }
            LeagueSelectionOutcome.SKIPPED -> {
              currentSave =
                currentSave.copy(
                  savedAtIso = savedAtIso,
                  activeMonthRun =
                    run.copy(
                      leagueMatchesRemaining = run.leagueMatchesRemaining - 1,
                      leagueMatchesAttempted = matchNum,
                      leagueMatchSummaries = run.leagueMatchSummaries + "Match $matchNum: unselected.",
                    ),
                )
              currentSave = playLeagueRounds(currentSave, run.startDate, matchNum, 1)
              continue
            }
            LeagueSelectionOutcome.CAMEO,
            LeagueSelectionOutcome.START -> {
              val isCameo = outcome == LeagueSelectionOutcome.CAMEO
              val energyAfter = (player.energy - LEAGUE_MATCH_ENERGY_COST).coerceIn(0, 100)
              val label = if (isCameo) "League Match $matchNum (Sub)" else "League Match $matchNum"
              val opponentClubName = stage7Engine.pickOpponentClubName(club, leagueRng)
              val match =
                matchEngine.startMatch(
                  matchId = "league_${run.startDate}_$matchNum",
                  player = player,
                  form = currentSave.currentForm,
                  context = MatchContextType.LEAGUE_MATCH,
                  title = "${club.name} · $label",
                  isFinal = false,
                  dayMode = null,
                  seed = leagueRng.nextLong(),
                  isStarter = !isCameo,
                  ageGroup = currentSave.effectivePlayingAgeGroup,
                  coachTrust = currentSave.coachTrust,
                  baseEnergyCost = LEAGUE_MATCH_ENERGY_COST,
                  scenarioSuccessModifier = currentSave.nextMatchSuccessMod,
                  competitionName = "Academy League",
                  teamName = club.name,
                  opponentName = opponentClubName,
                  teamStrengthOverride = stage7Engine.matchStrength(player.age, club, leagueRng),
                  opponentStrengthOverride =
                    stage7Engine.matchStrength(player.age, stage7Engine.findClubByName(opponentClubName) ?: club, leagueRng),
                  teamClubPlayers = currentSave.clubSquad?.playersAt(com.example.domain.model.SquadLevel.forSave(currentSave)).orEmpty(),
                  teamFormationId = FormationStyle.forClub(club.id).id,
                  oppFormationId = FormationStyle.forClub((stage7Engine.findClubByName(opponentClubName) ?: club).id).id,
                )
              val pausedSave =
                currentSave.copy(
                  savedAtIso = savedAtIso,
                  player = player.copy(energy = energyAfter),
                  nextMatchSuccessMod = 0,
                  activeMonthRun =
                    run.copy(
                      leagueMatchesRemaining = run.leagueMatchesRemaining - 1,
                      leagueMatchesAttempted = matchNum,
                      pendingMatch = match,
                    ),
                )
              return if (match.finished) acknowledgePendingMatchAndContinue(pausedSave, savedAtIso) else pausedSave
            }
          }
        }

      return finalizeMonthRun(currentSave, savedAtIso)
    }
  }

  private fun applyMonthlyPassiveEffort(
    save: SaveGame,
    run: ActiveMonthRun,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    var player = currentSave.player
    val job = getJob(currentSave.activeJobId)
    val plan =
      currentSave.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = job != null,
        age = player.age,
        isProMode = false,
      )
    val restRestorePerPoint = com.example.domain.model.EFFORT_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(currentSave)
    val stepRng = Random(run.seed xor 0x9B05688C2B3E6C1FUL.toLong())
    val ownedSkills = player.specialSkills.mapNotNull { skillById[it] }
    val hasIronJoints = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_FEWER_INJURIES }
    val hasQuickHealer = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_SHORTER_INJURIES }

    var energy = player.energy
    var happiness = player.happiness
    var attrs = player.attributes
    var injuries = player.injuries
    val newInjuries = run.newInjuries.toMutableList()
    val recoveredNames = run.recoveredInjuryNames.toMutableList()
    var hadInjured = run.hadAnyInjuredDays || injuries.any { it.daysRemaining > 0 }
    var majorLoss = run.majorInjuryLossAttribute
    val executedMap = run.executedTrainingSlots.toMutableMap()

    if (injuries.any { it.daysRemaining > 0 }) {
      hadInjured = true
      energy = (energy + plan.restPoints * restRestorePerPoint).coerceIn(0, 100)
      happiness = (happiness + (plan.restPoints.coerceAtMost(4) * 2)).coerceIn(0, 100)
      val remainingInjuries = mutableListOf<Injury>()
      for (inj in injuries) {
        val rem = inj.daysRemaining - MONTH_DURATION_DAYS
        if (rem <= 0) recoveredNames.add(inj.name)
        else remainingInjuries.add(inj.copy(daysRemaining = rem))
      }
      injuries = remainingInjuries
    } else {
      val placeTier = player.academyTier ?: AcademyTier.NONE
      fun runDrillStep(slotIdx: Int, pts: Int, chosenGroup: AttributeGroup?) {
        if (pts <= 0 || injuries.any { it.daysRemaining > 0 }) return
        val preEnergy = energy
        val band = EnergyBand.fromEnergy(preEnergy)
        if (!StrikerDrillEngine.isEligible(player.position)) {
          val group = chosenGroup ?: EffortPlannerEngine.defaultDrillGroupFor(player.position, slotIdx)
          attrs =
            EffortPlannerEngine.applyNonStrikerDrill(
              attributes = attrs,
              group = group,
              points = pts,
              placeTier = placeTier,
              hiddenGrowthRate = player.hiddenGrowthRate,
              energyBand = band,
              happiness = happiness,
              save = currentSave,
              skillById = skillById,
            )
          executedMap[group] = (executedMap[group] ?: 0) + 1
        } else {
          val stSlot = currentSave.drillProgress.normalizedSlots()[slotIdx]
          for (grp in StrikerDrillEngine.trainedGroupsForSlot(stSlot)) {
            executedMap[grp] = (executedMap[grp] ?: 0) + 1
          }
        }
        val injChance = EffortPlannerEngine.drillInjuryChance(pts, preEnergy, hasIronJoints)
        if (stepRng.nextDouble() < injChance) {
          val injury = rollInjury(hasQuickHealer, stepRng)
          injuries = injuries + injury
          newInjuries.add(injury)
          hadInjured = true
          if (injury.severity == InjurySeverity.MAJOR) {
            val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (attrs.valueOf(it)?.value ?: 1) > 1 }
            if (eligible.isNotEmpty()) {
              val chosen = eligible[stepRng.nextInt(eligible.size)]
              majorLoss = chosen
              val c = attrs.valueOf(chosen)!!
              attrs = attrs.withAttribute(chosen, AttributeValue(c.value - 1, c.progress))
            }
          }
        }
        energy = (energy - pts * com.example.domain.model.EFFORT_DRILL_ENERGY_COST).coerceIn(0, 100)
      }

      val firstRest = (plan.restPoints + 1) / 2
      val secondRest = plan.restPoints - firstRest
      runDrillStep(0, plan.drill1Points, plan.drill1Group)
      energy = (energy + firstRest * restRestorePerPoint).coerceIn(0, 100)
      runDrillStep(1, plan.drill2Points, plan.drill2Group)
      energy = (energy + secondRest * restRestorePerPoint).coerceIn(0, 100)

      if (job != null && player.age >= JOB_MIN_AGE && plan.jobPoints > 0) {
        energy = (energy - job.energyPerSlot * plan.jobPoints).coerceIn(0, 100)
      }
    }

    if (plan.friendsAndFamilyPoints > 0) {
      happiness = (happiness + plan.friendsAndFamilyPoints * com.example.domain.model.EFFORT_FRIENDS_HAPPINESS_PER_POINT)
        .coerceIn(0, 100)
    }

    currentSave =
      currentSave.copy(
        savedAtIso = savedAtIso,
        player = player.copy(attributes = attrs, energy = energy, happiness = happiness, injuries = injuries),
        activeMonthRun =
          run.copy(
            effortPassiveApplied = true,
            executedTrainingSlots = executedMap,
            hadAnyInjuredDays = hadInjured,
            newInjuries = newInjuries,
            recoveredInjuryNames = recoveredNames,
            majorInjuryLossAttribute = majorLoss,
            monthRestSlots = run.monthRestSlots + plan.restPoints + if (plan.friendsAndFamilyPoints > 0) 1 else 0,
            monthFriendsSlots = run.monthFriendsSlots + plan.friendsAndFamilyPoints,
          ),
      )

    if (plan.friendsAndFamilyPoints > 0) {
      currentSave = RelationshipsEngine.applyFriendsAndFamilyEffort(currentSave, plan.friendsAndFamilyPoints)
    }
    return currentSave
  }

  fun acknowledgePendingChallengeAndContinue(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    if (save.activeAcademyWeekRun != null) {
      return AcademyWeeklyEngine.acknowledgePendingChallengeAndContinue(
        save = save,
        coordinator = this,
        savedAtIso = savedAtIso,
      )
    }

    val run = save.activeMonthRun ?: return save
    val challenge = run.pendingChallenge ?: return save
    var player = save.player
    var attrs = player.attributes
    val cur = attrs.valueOf(challenge.attribute)!!
    attrs = attrs.withAttribute(challenge.attribute, MonthSimulator.applyPositiveProgress(cur, challenge.progressGain))

    var injuries = player.injuries
    val newInjuries = run.newInjuries.toMutableList()
    var hadInjured = run.hadAnyInjuredDays
    var majorLoss = run.majorInjuryLossAttribute
    challenge.injuryTriggered?.let { inj ->
      injuries = injuries + inj
      newInjuries.add(inj)
      hadInjured = true
    }
    challenge.majorLossAttribute?.let { key ->
      val c = attrs.valueOf(key)!!
      if (c.value > 1) {
        attrs = attrs.withAttribute(key, AttributeValue(c.value - 1, c.progress))
        majorLoss = key
      }
    }

    player =
      player.copy(
        attributes = attrs,
        energy = (player.energy - challenge.energyCost).coerceIn(0, 100),
        reputation = (player.reputation + challenge.reputationGain).coerceIn(0, 100),
        injuries = injuries,
      )

    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = player,
        activeMonthRun =
          run.copy(
            nextSlotIndex = run.nextSlotIndex + 1,
            pendingChallenge = null,
            reputationDelta = run.reputationDelta + challenge.reputationGain,
            challengesPlayed = run.challengesPlayed + 1,
            newInjuries = newInjuries,
            hadAnyInjuredDays = hadInjured,
            majorInjuryLossAttribute = majorLoss,
          ),
      )
    return advanceMonthRun(updated, savedAtIso)
  }

  fun acknowledgePendingMatchAndContinue(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    if (save.activeAcademyWeekRun != null) {
      return AcademyWeeklyEngine.acknowledgePendingMatchAndContinue(
        save = save,
        coordinator = this,
        savedAtIso = savedAtIso,
      )
    }

    val run = save.activeMonthRun ?: return save
    val match = run.pendingMatch ?: return save
    if (!match.finished) return save

    val updatedPlayer = applyMatchEffectsToPlayer(save.player, match)
    val newRatings = (listOf(match.rating) + save.recentMatchRatings).take(5)
    val newInjuries = run.newInjuries.toMutableList()
    var hadInjured = run.hadAnyInjuredDays
    var majorLoss = run.majorInjuryLossAttribute
    match.injuredDuringMatch?.let {
      newInjuries.add(it)
      hadInjured = true
    }
    if (match.majorLossDuringMatch != null) majorLoss = match.majorLossDuringMatch

    val isLeagueMatch = match.context == MatchContextType.LEAGUE_MATCH
    val trustDelta = if (isLeagueMatch) Stage7Engine.trustDeltaForMatchRating(match.rating) else 0
    val nextTrust = (save.coachTrust + trustDelta).coerceIn(0, 100)
    val nextBest = maxOf(save.bestMatchRating, match.rating)
    val leagueSummary =
      if (isLeagueMatch) {
        listOf("${match.title.substringAfter("· ").trim()}: ${match.teamGoals}–${match.oppGoals} · Rating ${match.rating}")
      } else {
        emptyList()
      }

    var updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = updatedPlayer,
        recentMatchRatings = newRatings,
        daysSinceLastMatch = 0,
        coachTrust = nextTrust,
        totalMatchesPlayed = save.totalMatchesPlayed + 1,
        bestMatchRating = nextBest,
        activeMonthRun =
          run.copy(
            nextSlotIndex = if (isLeagueMatch) run.nextSlotIndex else run.nextSlotIndex + 1,
            pendingMatch = null,
            matchesPlayed = if (isLeagueMatch) run.matchesPlayed else run.matchesPlayed + 1,
            leagueMatchesPlayed = if (isLeagueMatch) run.leagueMatchesPlayed + 1 else run.leagueMatchesPlayed,
            leagueMatchSummaries = run.leagueMatchSummaries + leagueSummary,
            monthBigSuccesses = run.monthBigSuccesses + match.bigMomentSuccesses,
            bestRatingThisMonth = maxOf(run.bestRatingThisMonth, match.rating),
            newInjuries = newInjuries,
            hadAnyInjuredDays = hadInjured,
            majorInjuryLossAttribute = majorLoss,
          ),
      ).recordMatch(match)

    if (isLeagueMatch) {
      val result = LeagueResult(match.opponentName, match.teamGoals, match.oppGoals)
      updated = playLeagueRounds(updated, run.startDate, run.leagueMatchesAttempted, 1, result)
      val clubName = stage7Engine?.getClub(updated)?.name ?: match.teamName.ifBlank { "Club" }
      updated = InboxEngine.addLeagueMatchTeamNews(updated, clubName, match.opponentName, match.teamGoals, match.oppGoals)
    }

    if (!isLeagueMatch && stage7Engine != null) {
      val scoutRng = Random(match.seed xor 0x9E3779B97F4A7C15UL.toLong())
      val scout = stage7Engine.rollScoutEncounter(updated, isTournament = false, lastFormRating = match.rating, rng = scoutRng)
      updated = applyScoutOutcomeToSave(updated, scout)
      scout.notice?.let { notice ->
        updated.activeMonthRun?.let { r ->
          updated = updated.copy(activeMonthRun = r.copy(scoutEventsThisMonth = r.scoutEventsThisMonth + notice))
        }
      }
    }
    return advanceMonthRun(updated, savedAtIso)
  }

  fun applyScoutOutcomeToSavePublic(
    save: SaveGame,
    outcome: ScoutRollOutcome,
  ): SaveGame = applyScoutOutcomeToSave(save, outcome)

  private fun applyScoutOutcomeToSave(
    save: SaveGame,
    outcome: ScoutRollOutcome,
  ): SaveGame {
    if (!outcome.scouted) return save
    var invites = save.trialInvites
    var watchlist = save.foreignWatchlist
    var notices = save.scoutNotices
    outcome.invite?.let { inv ->
      invites = invites.filterNot { it.clubId == inv.clubId } + inv
    }
    outcome.foreignWatch?.let { fw ->
      if (watchlist.none { it.clubId == fw.clubId }) {
        watchlist = watchlist + fw
      }
    }
    outcome.notice?.let { n ->
      notices = (notices + n).takeLast(12)
    }
    return save.copy(
      trialInvites = invites,
      foreignWatchlist = watchlist,
      scoutNotices = notices,
    )
  }

  private fun playLeagueRounds(
    save: SaveGame,
    monthStart: String,
    firstRound: Int,
    rounds: Int,
    result: LeagueResult? = null,
  ): SaveGame {
    val engine = stage7Engine ?: return save
    val club = engine.getClub(save) ?: return save
    val clubs = engine.getActiveClubs()
    var league = AcademyLeagueTable.current(save, club, clubs, AcademyLeagueTable.seasonOf(monthStart))
    var updatedSave = save
    repeat(rounds) { offset ->
      val beforeRow = league.table.firstOrNull { it.clubId == club.id }
      val rng = Random("${save.activeMonthRun?.seed}:$monthStart:${firstRound + offset}".hashCode().toLong())
      league = AcademyLeagueTable.playRound(league, clubs, save.player.age, rng, result)
      if (result == null && beforeRow != null) {
        val afterRow = league.table.firstOrNull { it.clubId == club.id }
        if (afterRow != null && afterRow.played > beforeRow.played) {
          val gf = afterRow.goalsFor - beforeRow.goalsFor
          val ga = afterRow.goalsAgainst - beforeRow.goalsAgainst
          val word = when {
            gf > ga -> "won"
            gf < ga -> "lost"
            else -> "drew"
          }
          updatedSave = InboxEngine.addTeamNewsMessage(updatedSave, club.name, word, "$gf–$ga")
        }
      }
    }
    return updatedSave.copy(academyLeague = league)
  }

  private fun finalizeMonthRun(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val run = save.activeMonthRun ?: return save
    return finalizeCompletedMonth(
      save = save,
      startDate = run.startDate,
      monthLabel = run.monthLabel,
      seed = run.seed,
      startEnergy = run.startEnergyAfterRecovery,
      startAttributesSnapshot = run.startAttributesSnapshot,
      executedTrainingSlots = run.executedTrainingSlots,
      hadAnyInjuredDays = run.hadAnyInjuredDays,
      newInjuries = run.newInjuries,
      recoveredInjuryNames = run.recoveredInjuryNames,
      majorInjuryLossAttribute = run.majorInjuryLossAttribute,
      reputationDelta = run.reputationDelta,
      matchesPlayed = run.matchesPlayed,
      challengesPlayed = run.challengesPlayed,
      leagueMatchesAttempted = run.leagueMatchesAttempted,
      leagueMatchesPlayed = run.leagueMatchesPlayed,
      leagueMatchSummaries = run.leagueMatchSummaries,
      monthBigSuccesses = run.monthBigSuccesses,
      monthFriendsSlots = run.monthFriendsSlots,
      monthRestSlots = run.monthRestSlots,
      monthSpentTimeIds = run.monthSpentTimeIds,
      skippedTrainingAllRest = run.skippedTrainingAllRest,
      scoutEventsThisMonth = run.scoutEventsThisMonth,
      bestRatingThisMonth = run.bestRatingThisMonth,
      savedAtIso = savedAtIso,
    )
  }

  fun finalizeCompletedMonth(
    save: SaveGame,
    startDate: String,
    monthLabel: String,
    seed: Long,
    startEnergy: Int,
    startAttributesSnapshot: Map<AttributeKey, Int>,
    executedTrainingSlots: Map<AttributeGroup, Int>,
    hadAnyInjuredDays: Boolean,
    newInjuries: List<Injury>,
    recoveredInjuryNames: List<String>,
    majorInjuryLossAttribute: AttributeKey?,
    reputationDelta: Int,
    matchesPlayed: Int,
    challengesPlayed: Int,
    leagueMatchesAttempted: Int,
    leagueMatchesPlayed: Int,
    leagueMatchSummaries: List<String>,
    monthBigSuccesses: Int,
    monthFriendsSlots: Int,
    monthRestSlots: Int,
    monthSpentTimeIds: List<String>,
    skippedTrainingAllRest: Boolean,
    scoutEventsThisMonth: List<String>,
    bestRatingThisMonth: Double,
    savedAtIso: String,
  ): SaveGame {
    var player = save.player
    var attrs = player.attributes

    // Neglect streaks & decay (paused with NO decay if ANY injured days happened this month).
    val updatedNeglect = mutableMapOf<AttributeGroup, Int>()
    for (group in MonthSimulator.eligibleGroupsFor(player.position.isGoalkeeper)) {
      val prevStreak = save.neglectStreaks[group] ?: 0
      if (hadAnyInjuredDays) {
        updatedNeglect[group] = prevStreak
      } else {
        val trainedCount = executedTrainingSlots[group] ?: 0
        val nextStreak = if (trainedCount > 0) 0 else prevStreak + 1
        updatedNeglect[group] = nextStreak
        if (nextStreak >= NEGLECT_THRESHOLD_MONTHS) {
          val decay = MonthSimulator.neglectDecayFor(group)
          for (key in AttributeKey.entries.filter { it.group == group }) {
            val cur = attrs.valueOf(key) ?: continue
            attrs = attrs.withAttribute(key, MonthSimulator.applyNegativeProgress(cur, decay))
          }
        }
      }
    }

    // Monthly allowance & job pay (monthlyPay * points / 3) + Kids' coach leadership gain.
    val allowance = allowanceFor(player.familyWealth)
    val isProCheck = save.signedProContract != null || save.proCareer != null
    val job = getJob(save.activeJobId)
    val planClean =
      save.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = job != null,
        age = player.age,
        isProMode = isProCheck,
      )
    val jobPay =
      if (!isProCheck && job != null && player.age >= JOB_MIN_AGE) {
        (job.monthlyPay * planClean.jobPoints) / 3L
      } else {
        0L
      }
    if (!isProCheck && job != null && player.age >= JOB_MIN_AGE && job.monthlyLeadershipGain > 0.0 && planClean.jobPoints > 0) {
      val happinessMult = if (player.happiness < 40) 0.8 else 1.0
      val cur = attrs.valueOf(AttributeKey.LEADERSHIP)!!
      val leadGain = job.monthlyLeadershipGain * (planClean.jobPoints.toDouble() / 3.0) * happinessMult
      attrs = attrs.withAttribute(AttributeKey.LEADERSHIP, MonthSimulator.applyPositiveProgress(cur, leadGain))
    }
    val nextMoney = (player.money + allowance + jobPay).coerceAtLeast(0L)

    // School is frozen (no grade changes or benching).
    val monthNumber = startDate.split('-')[1].toInt()
    val inSchool = player.age < SCHOOL_END_AGE
    val nextBlocked = false
    val reportCard: ReportCardSummary? = null

    // Form 90-day inactivity reset.
    val totalMatchesThisMonth = matchesPlayed + leagueMatchesPlayed
    val nextDaysSinceMatch =
      if (totalMatchesThisMonth > 0) 0 else save.daysSinceLastMatch + MONTH_DURATION_DAYS
    val nextRecentRatings =
      if (nextDaysSinceMatch >= FORM_DECAY_DAYS) emptyList() else save.recentMatchRatings

    // Apply completed striker drills (scaled by drill1Points / drill2Points; 0 pts -> no gain).
    val drillResult =
      StrikerDrillEngine.applyMonthlyDrills(
        position = player.position,
        attributes = attrs,
        progress = save.drillProgress,
        drill1Points = planClean.drill1Points,
        drill2Points = planClean.drill2Points,
      )
    attrs = drillResult.updatedAttributes

    // Whole-point attribute changes vs start-of-month snapshot.
    val changes = mutableListOf<AttributeChange>()
    for (key in MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)) {
      val oldVal = startAttributesSnapshot[key] ?: continue
      val newVal = attrs.valueOf(key)!!.value
      if (oldVal != newVal) changes.add(AttributeChange(key, oldVal, newVal))
    }

    // Calendar advance & January age increment.
    val advance = GameCalendar.advanceOneMonth(startDate)
    val nextAge = if (advance.enteredJanuary) player.age + 1 else player.age
    val speaker = if ((player.academyTier ?: AcademyTier.NONE) == AcademyTier.NONE) CommentSpeaker.SELF else CommentSpeaker.COACH
    val context =
      when {
        hadAnyInjuredDays -> CommentContext.INJURED
        player.energy < 30 -> CommentContext.TIRED
        changes.any { it.delta > 0 } -> CommentContext.PROGRESS
        else -> CommentContext.NO_PROGRESS
      }
    val rng = Random(seed xor 0x2545F4914F6CDD1DUL.toLong())
    val commentText = pickComment(speaker, context, rng)

    player =
      player.copy(
        age = nextAge,
        gameDate = advance.nextIsoDate,
        attributes = attrs,
        money = nextMoney,
      )

    val isPro = save.signedProContract != null || save.proCareer != null
    var endSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = player,
        neglectStreaks = updatedNeglect,
        recentMatchRatings = nextRecentRatings,
        daysSinceLastMatch = nextDaysSinceMatch,
        tournamentsBlockedBySchool = nextBlocked,
        tournamentOffers = if (isPro) emptyList() else rollTournamentOffers(rng),
        jobOffers = if (isPro) emptyList() else rollJobOffers(player, rng),
        offersInitializedForDate = advance.nextIsoDate,
        activeMonthRun = null,
        drillProgress = drillResult.clearedProgress,
      )

    val lifecycleNotices =
      if (stage7Engine != null) {
        val (afterLifecycle, notices) =
          stage7Engine.applyEndOfMonthLifecycle(
            save = endSave,
            monthBeforeNumber = monthNumber,
            nextAge = nextAge,
            nextIsoDate = advance.nextIsoDate,
            enteredJanuary = advance.enteredJanuary,
            matchesPlayedThisMonth = totalMatchesThisMonth,
            skippedTrainingAllRest = skippedTrainingAllRest,
            endedInjured = player.injuries.any { it.daysRemaining > 0 },
            recoveredFromInjuryThisMonth = recoveredInjuryNames.isNotEmpty(),
            friendsSlots = monthFriendsSlots,
            bigSuccesses = monthBigSuccesses,
            rng = rng,
            restSlots = monthRestSlots,
            spentTimeIds = monthSpentTimeIds.toSet(),
          )
        endSave = stage7Engine.ensureMonthlyOpportunities(afterLifecycle, savedAtIso, rng)
        notices
      } else {
        emptyList()
      }

    val monthTally = endSave.monthTally
    var seasonRecord: SeasonRecord? = null
      if (monthNumber == SeasonAwards.SEASON_END_MONTH) {
      val teamName = stage7Engine?.getClub(save)?.name ?: tournamentTeamName(save.player)
      val (closed, record) =
        SeasonAwards.closeSeason(endSave, startDate.substringBefore('-').toInt(), teamName, isPro)
      endSave = ClubSquadEngine.startNewSeasonForSquad(closed)
      seasonRecord = record
    }
    // Rounds you missed altogether (for example through injury) are still played by the clubs.
    val missed = LEAGUE_MATCHES_PER_MONTH - leagueMatchesAttempted
    if (!isPro && missed > 0) {
      endSave = playLeagueRounds(endSave, startDate, leagueMatchesAttempted + 1, missed)
    }
    endSave = endSave.copy(monthTally = PlayerTally())

    // Pay active sponsor & generate monthly inbox messages once per new calendar month (never weekly, never on reopen).
    val (afterSponsor, sponsorEarned) =
      if (!isPro) InboxEngine.payMonthlySponsor(endSave) else endSave to 0L
    val sponsorNotices = if (sponsorEarned > 0L) listOf("Sponsor deal paid €${sponsorEarned}.") else emptyList()
    endSave =
      if (!isPro) {
        InboxEngine.generateMonthlyMessages(
          save = afterSponsor,
          teamNewsLine = null,
          coachSelected = if (afterSponsor.clubId != null && leagueMatchesAttempted > 0) leagueMatchesPlayed > 0 else null,
          schoolReportSummary = null,
          recoveredInjuryNames = recoveredInjuryNames,
          rng = rng,
        )
      } else {
        afterSponsor
      }

    val nextMonth = advance.nextIsoDate.substring(5, 7).toIntOrNull()
    val clubNow = stage7Engine?.getClub(endSave)
    if (nextMonth == 1) {
      endSave = ClubSquadEngine.ageSquadForNewYear(endSave)
    }
    endSave = ClubSquadEngine.ensureClubSquad(endSave, clubNow)
    endSave = ClubSquadEngine.updateMarketValuesIfDue(endSave, clubNow)

    val report =
      MonthReport(
        monthLabel = monthLabel,
        previousDate = startDate,
        newDate = advance.nextIsoDate,
        ageAfter = nextAge,
        startEnergy = startEnergy,
        endEnergy = endSave.player.energy,
        attributeChanges = changes,
        newInjuries = newInjuries,
        recoveredInjuryNames = recoveredInjuryNames,
        majorInjuryLossAttribute = majorInjuryLossAttribute,
        comment = commentText,
        isSelfComment = speaker == CommentSpeaker.SELF,
        moneyDelta = allowance + jobPay + sponsorEarned,
        allowanceEarned = allowance,
        jobPayEarned = jobPay,
        schoolAfter = if (inSchool) endSave.player.school else null,
        happinessAfter = endSave.player.happiness,
        reputationDelta = reputationDelta,
        matchesPlayed = matchesPlayed,
        challengesPlayed = challengesPlayed,
        reportCard = reportCard,
        leagueMatchesPlayed = leagueMatchesPlayed,
        leagueMatchSummaries = leagueMatchSummaries,
        stage7Notices = scoutEventsThisMonth + lifecycleNotices + sponsorNotices,
        tally = monthTally,
        season = seasonRecord,
        drillSummaries = drillResult.summaries,
      )

    val sanitizedPlan =
      save.trainingPlan.sanitizedForPosition(
        position = endSave.player.position,
        hasActiveJob = job != null,
        age = nextAge,
        isProMode = isPro,
      )

    return endSave.copy(
      trainingPlan = sanitizedPlan,
      lastMonthReport = report,
      showingMonthReport = true,
    )
  }

  fun applyMatchEffectsToPlayerPublic(
    player: Player,
    match: ActiveMatchState,
  ): Player = applyMatchEffectsToPlayer(player, match)

  private fun applyMatchEffectsToPlayer(
    player: Player,
    match: ActiveMatchState,
  ): Player {
    var attrs = player.attributes
    match.attributeGains.forEach { (key, gain) ->
      val cur = attrs.valueOf(key) ?: return@forEach
      attrs = attrs.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
    }
    var injuries = player.injuries
    match.injuredDuringMatch?.let { injuries = injuries + it }
    match.majorLossDuringMatch?.let { key ->
      val c = attrs.valueOf(key)
      if (c != null && c.value > 1) {
        attrs = attrs.withAttribute(key, AttributeValue(c.value - 1, c.progress))
      }
    }
    val nextEnergy = (player.energy - match.extraEnergyCost + match.energyRefund).coerceIn(0, 100)
    return player.copy(attributes = attrs, injuries = injuries, energy = nextEnergy)
  }

  private fun pickComment(
    speaker: CommentSpeaker,
    context: CommentContext,
    rng: Random,
  ): String {
    val exact = commentTemplates.filter { it.speaker == speaker && it.context == context }
    if (exact.isNotEmpty()) return exact[rng.nextInt(exact.size)].text
    val fallback = commentTemplates.filter { it.speaker == speaker }
    if (fallback.isNotEmpty()) return fallback[rng.nextInt(fallback.size)].text
    return if (speaker == CommentSpeaker.SELF) "Nothing new yet. Keep going." else "Keep at it. Progress takes time."
  }

  fun rollInjuryPublic(hasQuickHealer: Boolean, rng: Random): Injury = rollInjury(hasQuickHealer, rng)

  private fun rollInjury(hasQuickHealer: Boolean, rng: Random): Injury {
    val isMajor = rng.nextDouble() >= 0.85
    val severity = if (isMajor) InjurySeverity.MAJOR else InjurySeverity.MINOR
    val rawDays = if (isMajor) rng.nextInt(60, 241) else rng.nextInt(7, 31)
    val finalDays = if (hasQuickHealer) (rawDays * 0.75).roundToInt().coerceAtLeast(1) else rawDays
    val pool = injuryDefinitions.filter { it.severity == severity }
    val def =
      if (pool.isNotEmpty()) pool[rng.nextInt(pool.size)]
      else InjuryDefinition(
        id = if (isMajor) "torn_hamstring" else "twisted_ankle",
        name = if (isMajor) "Torn hamstring" else "Twisted ankle",
        severity = severity,
      )
    return Injury(
      id = "${def.id}_${rng.nextInt(1000, 9999)}",
      name = def.name,
      severity = severity,
      daysRemaining = finalDays,
      recurrenceCount = 0,
    )
  }

  fun ownedSkillsFor(player: Player): List<SpecialSkill> =
    player.specialSkills.mapNotNull { skillById[it] }

  fun hasSkillEffectPublic(player: Player, effectId: String): Boolean =
    hasSkillEffect(player, effectId)

  private fun hasSkillEffect(player: Player, effectId: String): Boolean =
    player.specialSkills.any { skillById[it]?.effectId == effectId }

  companion object {
    const val EFFECT_FAST_LEARNER: String = "better_school_progress"
    const val SNEAK_CAUGHT_CHANCE: Double = 0.35
    const val SNEAK_TRUST_PENALTY: Int = 12

    fun tournamentTeamName(player: Player): String =
      if (player.hometown.isNotBlank()) "${player.hometown} Street XI" else "Street XI"

    fun allowanceFor(wealth: FamilyWealth): Long =
      when (wealth) {
        FamilyWealth.STRUGGLING -> 1L
        FamilyWealth.COMFORTABLE -> 4L
        FamilyWealth.WEALTHY -> 13L
      }

    fun interleavePlanSlots(slots: List<PlanSlot>): List<PlanSlot> {
      require(slots.size == MONTHLY_SLOT_COUNT) {
        "Expected $MONTHLY_SLOT_COUNT slots, got ${slots.size}"
      }
      val total = slots.size
      val remaining = linkedMapOf<PlanSlot, Int>()
      val target = linkedMapOf<PlanSlot, Int>()
      val placed = linkedMapOf<PlanSlot, Int>()
      for (slot in slots) {
        remaining[slot] = (remaining[slot] ?: 0) + 1
        target[slot] = (target[slot] ?: 0) + 1
        placed.putIfAbsent(slot, 0)
      }
      if (remaining.size <= 1) return slots.toList()
      val result = ArrayList<PlanSlot>(total)
      for (step in 1..total) {
        var bestKey: PlanSlot? = null
        var bestDeficit = Double.NEGATIVE_INFINITY
        for ((key, rem) in remaining) {
          if (rem <= 0) continue
          val desired = (target[key]!! * step.toDouble()) / total.toDouble()
          val deficit = desired - placed[key]!!
          if (deficit > bestDeficit) {
            bestDeficit = deficit
            bestKey = key
          }
        }
        val chosen = bestKey!!
        result.add(chosen)
        remaining[chosen] = remaining[chosen]!! - 1
        placed[chosen] = placed[chosen]!! + 1
      }
      return result
    }
  }
}

fun PlayerAttributes.withAttribute(key: AttributeKey, newValue: AttributeValue): PlayerAttributes =
  when (key) {
    AttributeKey.FIRST_TOUCH -> copy(ballControl = ballControl.copy(firstTouch = newValue))
    AttributeKey.DRIBBLING -> copy(ballControl = ballControl.copy(dribbling = newValue))
    AttributeKey.WEAK_FOOT -> copy(ballControl = ballControl.copy(weakFoot = newValue))
    AttributeKey.FLAIR -> copy(ballControl = ballControl.copy(flair = newValue))
    AttributeKey.PASSING -> copy(passingAndSetPieces = passingAndSetPieces.copy(passing = newValue))
    AttributeKey.VISION -> copy(passingAndSetPieces = passingAndSetPieces.copy(vision = newValue))
    AttributeKey.CROSSING -> copy(passingAndSetPieces = passingAndSetPieces.copy(crossing = newValue))
    AttributeKey.CORNERS -> copy(passingAndSetPieces = passingAndSetPieces.copy(corners = newValue))
    AttributeKey.FREE_KICKS -> copy(passingAndSetPieces = passingAndSetPieces.copy(freeKicks = newValue))
    AttributeKey.PENALTIES -> copy(passingAndSetPieces = passingAndSetPieces.copy(penalties = newValue))
    AttributeKey.SHOOTING -> copy(attacking = attacking.copy(shooting = newValue))
    AttributeKey.HEADING -> copy(attacking = attacking.copy(heading = newValue))
    AttributeKey.TACKLING -> copy(defending = defending.copy(tackling = newValue))
    AttributeKey.MARKING -> copy(defending = defending.copy(marking = newValue))
    AttributeKey.POSITIONING -> copy(defending = defending.copy(positioning = newValue))
    AttributeKey.ANTICIPATION -> copy(defending = defending.copy(anticipation = newValue))
    AttributeKey.PACE -> copy(speed = speed.copy(pace = newValue))
    AttributeKey.ACCELERATION -> copy(speed = speed.copy(acceleration = newValue))
    AttributeKey.AGILITY -> copy(speed = speed.copy(agility = newValue))
    AttributeKey.BALANCE -> copy(speed = speed.copy(balance = newValue))
    AttributeKey.STRENGTH -> copy(powerAndFitness = powerAndFitness.copy(strength = newValue))
    AttributeKey.STAMINA -> copy(powerAndFitness = powerAndFitness.copy(stamina = newValue))
    AttributeKey.JUMPING -> copy(powerAndFitness = powerAndFitness.copy(jumping = newValue))
    AttributeKey.NATURAL_FITNESS -> copy(powerAndFitness = powerAndFitness.copy(naturalFitness = newValue))
    AttributeKey.COMPOSURE -> copy(mentality = mentality.copy(composure = newValue))
    AttributeKey.CONCENTRATION -> copy(mentality = mentality.copy(concentration = newValue))
    AttributeKey.DECISIONS -> copy(mentality = mentality.copy(decisions = newValue))
    AttributeKey.AGGRESSION -> copy(mentality = mentality.copy(aggression = newValue))
    AttributeKey.WORK_RATE -> copy(mentality = mentality.copy(workRate = newValue))
    AttributeKey.TEAMWORK -> copy(mentality = mentality.copy(teamwork = newValue))
    AttributeKey.DETERMINATION -> copy(mentality = mentality.copy(determination = newValue))
    AttributeKey.LEADERSHIP -> copy(mentality = mentality.copy(leadership = newValue))
    AttributeKey.HANDLING -> copy(goalkeeping = goalkeeping?.copy(handling = newValue))
    AttributeKey.REFLEXES -> copy(goalkeeping = goalkeeping?.copy(reflexes = newValue))
    AttributeKey.ONE_ON_ONES -> copy(goalkeeping = goalkeeping?.copy(oneOnOnes = newValue))
    AttributeKey.DISTRIBUTION -> copy(goalkeeping = goalkeeping?.copy(distribution = newValue))
  }
