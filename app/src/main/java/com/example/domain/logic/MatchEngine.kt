package com.example.domain.logic

import com.example.domain.model.ActiveMatchState
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.ClubPlayer
import com.example.domain.model.EnergyBand
import com.example.domain.model.FormLevel
import com.example.domain.model.HalfTimeChoice
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchLogEntry
import com.example.domain.model.MatchMoment
import com.example.domain.model.MatchPhase
import com.example.domain.model.MomentChoice
import com.example.domain.model.MomentGroup
import com.example.domain.model.MomentRatingEntry
import com.example.domain.model.MomentSize
import com.example.domain.model.OpponentStrengthLabel
import com.example.domain.model.Player
import com.example.domain.model.RivalPlayer
import com.example.domain.model.ScheduledBgGoal
import com.example.domain.model.ScheduledMatchMoment
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SubEvent
import com.example.domain.model.TournamentCommentary
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.valueOf
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin deterministic match engine implementing Stage 6 and Prompt 12 rules.
 * All randomness is driven by stored [ActiveMatchState.seed] + deterministic indices so
 * closing the app never rerolls outcomes.
 */
class MatchEngine(
  private val moments: List<MatchMoment>,
  private val commentary: TournamentCommentary,
  private val specialSkills: List<SpecialSkill>,
  private val injuryDefinitions: List<InjuryDefinition>,
  /** Generate moments randomly and let them flow on, instead of drawing from [moments]. */
  private val randomMoments: Boolean = false,
) {
  private val momentById: Map<String, MatchMoment> = moments.associateBy { it.id }
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }

  fun getMomentById(id: String): MatchMoment? = momentById[id] ?: MomentGenerator.moment(id)

  fun startMatch(
    matchId: String,
    player: Player,
    form: FormLevel,
    context: MatchContextType,
    title: String,
    isFinal: Boolean,
    dayMode: TournamentDayMode?,
    seed: Long,
    isStarter: Boolean = true,
    ageGroup: AgeGroup? = null,
    coachTrust: Int = 50,
    bigMatchNext: Boolean = false,
    baseEnergyCost: Int = 0,
    scenarioSuccessModifier: Int = 0,
    competitionName: String = title,
    teamName: String? = null,
    opponentName: String? = null,
    teamStrengthOverride: Int? = null,
    opponentStrengthOverride: Int? = null,
    bootsSuccessModifier: Int = 0,
    squad: List<RivalPlayer> = emptyList(),
    opponentSquad: List<RivalPlayer> = emptyList(),
    tightlyMarked: Boolean = false,
    teamClubPlayers: List<ClubPlayer> = emptyList(),
    oppClubPlayers: List<ClubPlayer> = emptyList(),
    teamFormationId: String? = null,
    oppFormationId: String? = null,
    isHomeMatch: Boolean? = null,
    oppForm: FormLevel = FormLevel.AVERAGE,
    oppTired: Boolean = false,
    keeperBaseline: Double? = null,
  ): ActiveMatchState {
    val rng = Random(seed)
    val metaRng = Random(seed xor 0x4E414D45L)
    val group = MomentGroup.fromPosition(player.position)
    val baseStrength = 3.0 + (player.age - 12) * 1.2
    val fallbackTeamStr = (teamStrengthOverride ?: (baseStrength + rng.nextInt(-2, 3)).roundToInt()).coerceIn(1, 25)
    val fallbackOppStr = (opponentStrengthOverride ?: (baseStrength + rng.nextInt(-2, 3)).roundToInt()).coerceIn(1, 25)
    val energyBand = EnergyBand.fromEnergy(player.energy)

    val resolvedTeamName =
      teamName?.takeIf { it.isNotBlank() }
        ?: if (player.hometown.isNotBlank()) "${player.hometown} Street XI" else "Street XI"
    val resolvedOpponentName =
      opponentName?.takeIf { it.isNotBlank() }
        ?: REGIONAL_OPPONENTS[metaRng.nextInt(REGIONAL_OPPONENTS.size)]
    val resolvedCompetition = competitionName.ifBlank { title }

    val resolvedIsHome: Boolean? =
      when {
        isHomeMatch != null -> isHomeMatch
        context == MatchContextType.PRO_LEAGUE_MATCH || context == MatchContextType.TRIAL_MATCH -> metaRng.nextBoolean()
        else -> null
      }

    val resolvedTeamFormation = FormationStyle.fromId(teamFormationId ?: FormationStyle.forClub(resolvedTeamName).id)
    val resolvedOppFormation = FormationStyle.fromId(oppFormationId ?: FormationStyle.forClub(resolvedOpponentName).id)
    val (teamPrimaryColor, teamSecondaryColor) = TeamColorsCatalog.colorsFor(resolvedTeamName)
    val (oppPrimaryColor, oppSecondaryColor) = TeamColorsCatalog.colorsFor(resolvedOpponentName)

    val effectiveSquad =
      if (squad.isNotEmpty()) {
        squad
      } else {
        LeagueAndRivalsEngine.generateRivalSquad(
          teamId = "team",
          teamLevel = fallbackTeamStr.coerceIn(1, 20),
          age = player.age,
          seed = seed xor 0x51A0D1L,
          excludeUserPosition = player.position,
          userPlayer = player,
        )
      }
    val effectiveOppSquad =
      effectiveOpponents(opponentSquad, fallbackOppStr.coerceIn(1, 20), player.age, seed)

    val teamLineup =
      if (teamClubPlayers.isNotEmpty()) {
        MatchStrengthEngine.selectMatchdaySquadFromClubPlayers(
          clubPlayers = teamClubPlayers,
          formation = resolvedTeamFormation,
          userPlayer = player,
          userIsStarter = isStarter,
        )
      } else {
        MatchStrengthEngine.selectMatchdaySquadFromRivals(
          rivals = effectiveSquad,
          formation = resolvedTeamFormation,
          userPlayer = player,
          userIsStarter = isStarter,
          fallbackTargetStrength = fallbackTeamStr.coerceIn(1, 20),
          age = player.age,
          teamId = "team",
        )
      }

    val oppLineup =
      if (oppClubPlayers.isNotEmpty()) {
        MatchStrengthEngine.selectMatchdaySquadFromClubPlayers(
          clubPlayers = oppClubPlayers,
          formation = resolvedOppFormation,
          userPlayer = null,
        )
      } else {
        MatchStrengthEngine.selectMatchdaySquadFromRivals(
          rivals = effectiveOppSquad,
          formation = resolvedOppFormation,
          userPlayer = null,
          fallbackTargetStrength = fallbackOppStr.coerceIn(1, 20),
          age = player.age,
          teamId = "opp",
        )
      }

    val teamRatings = MatchStrengthEngine.teamRatings(teamLineup)
    val oppRatings = MatchStrengthEngine.teamRatings(oppLineup)

    val teamStrength =
      (teamStrengthOverride ?: ((teamRatings.attack + teamRatings.defence) / 2.0).roundToInt()).coerceIn(1, 25)
    val oppStrength =
      (opponentStrengthOverride ?: ((oppRatings.attack + oppRatings.defence) / 2.0).roundToInt()).coerceIn(1, 25)

    val resolvedAgeGroup = ageGroup ?: AgeGroup.forAge(player.age)
    val rollingSubsAllowed =
      resolvedAgeGroup == AgeGroup.U13 || resolvedAgeGroup == AgeGroup.U15 || resolvedAgeGroup == AgeGroup.U16
    val maxTeamSubs = if (rollingSubsAllowed) 99 else MAX_SENIOR_SUBS

    // Rule 7: Never cap cameo moments to 1-2. Draw random moments across the full match;
    // moments only fire while onPitch == true, so cameos naturally get random moments scaled by minutes played.
    val scheduleAttackRef = teamRatings.attack.roundToInt().coerceIn(1, 25)
    val scheduleOppDefRef = oppRatings.defence.roundToInt().coerceIn(1, 25)
    val drawnCount =
      if (randomMoments && !group.isDefensive) {
        val moments = attackingMoments(scheduleAttackRef, scheduleOppDefRef, MatchSituation.KICK_OFF)
        if (energyBand == EnergyBand.RED) (moments * 0.6).roundToInt().coerceAtLeast(1) else moments
      } else {
        val expectedMoments =
          computeExpectedMomentCount(
            group = group,
            positioning = player.attributes.defending.positioning.value,
            anticipation = player.attributes.defending.anticipation.value,
            workRate = player.attributes.mentality.workRate.value,
            teamStrength = scheduleAttackRef,
            opponentStrength = scheduleOppDefRef,
            form = form,
            energyBand = energyBand,
          )
        val drawn = drawPoisson(expectedMoments, rng)
        if (randomMoments && energyBand != EnergyBand.RED) drawn.coerceAtLeast(MIN_STARTER_MOMENTS) else drawn
      }
    val schedule = buildMomentSchedule(group = group, targetCount = drawnCount, isFinal = isFinal, rng = rng)

    val firstFeedInterval = metaRng.nextInt(6, 11)

    return ActiveMatchState(
      matchId = matchId,
      context = context,
      title = title,
      isFinal = isFinal,
      dayMode = dayMode,
      seed = seed,
      positionGroup = group,
      teamStrength = teamStrength,
      opponentStrength = oppStrength,
      energyBandAtStart = energyBand,
      schedule = schedule,
      currentIndex = 0,
      teamGoals = 0,
      oppGoals = 0,
      halfTimeAnnounced = false,
      bgGoalsForAtHalf = 0,
      bgGoalsAgainstAtHalf = 0,
      bgGoalsForAtFull = 0,
      bgGoalsAgainstAtFull = 0,
      rating = 6.0,
      commentaryLog =
        if (isStarter) listOf(MatchLogEntry(1, commentary.kickoff))
        else listOf(MatchLogEntry(1, commentary.kickoff), MatchLogEntry(1, "You start on the bench today.")),
      attributeGains = emptyMap(),
      finished = false,
      bigMomentSuccesses = 0,
      scenarioSuccessModifier = scenarioSuccessModifier,
      bootsSuccessModifier = bootsSuccessModifier,
      phase = MatchPhase.PRE_MATCH,
      displayMinute = 0,
      competitionName = resolvedCompetition,
      teamName = resolvedTeamName,
      opponentName = resolvedOpponentName,
      isStarterRole = isStarter,
      formAtStart = form,
      energyAtStart = player.energy,
      lastFeedMinute = 0,
      nextFeedInterval = firstFeedInterval,
      usedFeedLines = emptyList(),
      halfTimeChoice = null,
      extraEnergyCost = 0,
      goalsScored = 0,
      assists = 0,
      tacklesWon = 0,
      savesMade = 0,
      momentRatingDeltas = emptyList(),
      scheduledBgGoals = emptyList(),
      squad = effectiveSquad,
      opponentSquad = effectiveOppSquad,
      tightlyMarked = tightlyMarked,
      ageGroupAtStart = resolvedAgeGroup,
      rollingSubsAllowed = rollingSubsAllowed,
      maxTeamSubs = maxTeamSubs,
      teamSubsUsed = 0,
      coachTrustAtStart = coachTrust.coerceIn(0, 100),
      bigMatchNext = bigMatchNext,
      baseEnergyCost = baseEnergyCost.coerceAtLeast(0),
      onPitch = isStarter,
      minutesPlayed = 0,
      hasBeenSubbedOff = false,
      lastSubCheckMinute = 0,
      subEvents = emptyList(),
      energyRefund = 0,
      teamAttack = teamRatings.attack,
      teamDefence = teamRatings.defence,
      oppAttack = oppRatings.attack,
      oppDefence = oppRatings.defence,
      teamPrimaryColorArgb = teamPrimaryColor,
      teamSecondaryColorArgb = teamSecondaryColor,
      oppPrimaryColorArgb = oppPrimaryColor,
      oppSecondaryColorArgb = oppSecondaryColor,
      isHomeMatch = resolvedIsHome,
      teamFormationId = resolvedTeamFormation.id,
      oppFormationId = resolvedOppFormation.id,
      teamFormMod = MatchStrengthEngine.formModifier(form),
      oppFormMod = MatchStrengthEngine.formModifier(oppForm),
      teamTired = energyBand == EnergyBand.RED,
      oppTired = oppTired,
      oppDefQuality = oppRatings.defenderQuality,
      oppGkQuality = oppRatings.gkQuality,
      teamDefQuality = teamRatings.defenderQuality,
      teamGkQuality = teamRatings.gkQuality,
      keeperBaseline = keeperBaseline ?: ((teamRatings.gkQuality + oppRatings.gkQuality) / 2.0),
      teamLineup = teamLineup,
      oppLineup = oppLineup,
      oppSubsUsed = 0,
      useLiveStrengthSimulation = true,
    )
  }

  fun kickOff(state: ActiveMatchState): ActiveMatchState {
    if (state.finished || state.phase != MatchPhase.PRE_MATCH) return state
    return state.copy(phase = MatchPhase.LIVE, displayMinute = 1)
  }

  fun currentMoment(state: ActiveMatchState): MatchMoment? {
    if (state.finished || state.currentIndex !in state.schedule.indices) return null
    return getMomentById(state.schedule[state.currentIndex].momentId)
  }

  /**
   * Returns the current moment only when the live clock has reached its minute during LIVE phase.
   */
  fun activeMomentAtCurrentMinute(state: ActiveMatchState): MatchMoment? {
    if (state.finished || state.phase != MatchPhase.LIVE || !state.onPitch) return null
    val scheduled = state.schedule.getOrNull(state.currentIndex) ?: return null
    if (scheduled.minute > state.displayMinute) return null
    return getMomentById(scheduled.momentId)
  }

  /**
   * Advances the live clock by 1 match minute, applying background goals, substitutions,
   * live commentary lines every 6-10 minutes (without repeats), pausing at scheduled moments
   * only while on the pitch, pausing at half time (45'), and finalizing at full time (90').
   */
  fun tickLiveMinute(
    player: Player,
    state: ActiveMatchState,
  ): ActiveMatchState {
    if (state.finished || state.phase != MatchPhase.LIVE) return state
    val nextScheduled = state.schedule.getOrNull(state.currentIndex)
    if (state.onPitch && nextScheduled != null && nextScheduled.minute <= state.displayMinute) {
      // Waiting on player choice for the active moment.
      return state
    }

    val nextMinute = (state.displayMinute + 1).coerceAtMost(90)
    val baseLogs = state.commentaryLog.toMutableList()
    var workingForStep = state

    // Apply live strength simulation (background chances, AI subs & injuries) or legacy scheduledBgGoals
    val halfStop = if (!state.halfTimeAnnounced && nextMinute >= 45) 45 else nextMinute
    if (workingForStep.useLiveStrengthSimulation) {
      workingForStep = advanceLiveStrengthMinutes(workingForStep, fromExclusive = workingForStep.displayMinute, toInclusive = halfStop)
    } else {
      val updatedBg = workingForStep.scheduledBgGoals.toMutableList()
      var teamGoals = workingForStep.teamGoals
      var oppGoals = workingForStep.oppGoals
      val teamScorers = workingForStep.teamScorers.toMutableList()
      val teamAssisters = workingForStep.teamAssisters.toMutableList()
      val oppScorers = workingForStep.oppScorers.toMutableList()
      val oppAssisters = workingForStep.oppAssisters.toMutableList()
      for (i in updatedBg.indices) {
        val bg = updatedBg[i]
        if (!bg.applied && bg.minute <= halfStop) {
          if (bg.isFor) {
            teamGoals += 1
            baseLogs.add(MatchLogEntry(bg.minute, formatTeamGoalLog(bg.scorerName, bg.assisterName)))
            if (bg.scorerName != null) teamScorers.add(bg.scorerName)
            if (bg.assisterName != null) teamAssisters.add(bg.assisterName)
          } else {
            oppGoals += 1
            baseLogs.add(MatchLogEntry(bg.minute, formatOppGoalLog(workingForStep.opponentName, bg.scorerName, bg.assisterName)))
            if (bg.scorerName != null) oppScorers.add(bg.scorerName)
            if (bg.assisterName != null) oppAssisters.add(bg.assisterName)
          }
          updatedBg[i] = bg.copy(applied = true)
        }
      }
      workingForStep =
        workingForStep.copy(
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          commentaryLog = baseLogs,
          scheduledBgGoals = updatedBg,
          teamScorers = teamScorers,
          teamAssisters = teamAssisters,
          oppScorers = oppScorers,
          oppAssisters = oppAssisters,
        )
    }

    val logs = workingForStep.commentaryLog.toMutableList()
    var onPitch = workingForStep.onPitch
    var hasBeenSubbedOff = workingForStep.hasBeenSubbedOff
    var teamSubsUsed = workingForStep.teamSubsUsed
    var injuredDuringMatch = workingForStep.injuredDuringMatch
    var majorLossDuringMatch = workingForStep.majorLossDuringMatch
    var lastSubCheckMinute = workingForStep.lastSubCheckMinute
    val subEvents = workingForStep.subEvents.toMutableList()
    val nextMinutesPlayed = if (onPitch) (workingForStep.minutesPlayed + 1).coerceAtMost(90) else workingForStep.minutesPlayed
    var updatedTeamLineup = workingForStep.teamLineup

    // Immediate injury sub-off check (Rule 1).
    val preInjury = preRolledInjury(workingForStep, player)
    if (onPitch && injuredDuringMatch == null && preInjury != null && nextMinute >= preInjury.minute) {
      injuredDuringMatch = preInjury.injury
      majorLossDuringMatch = preInjury.majorLossAttr
      val reason = "injured (${preInjury.injury.name})"
      logs.add(MatchLogEntry(nextMinute, "Subbed off — $reason.", tone = -1))
      subEvents.add(SubEvent(nextMinute, cameOn = false, reason = reason))
      onPitch = false
      hasBeenSubbedOff = true
      teamSubsUsed += 1
      lastSubCheckMinute = nextMinute
      updatedTeamLineup = syncUserSubInLineup(updatedTeamLineup, cameOn = false, injured = true, redCarded = false)
    } else if (nextMinute in 20..85 && nextMinute != 45 && nextMinute - lastSubCheckMinute >= SUB_CHECK_INTERVAL) {
      lastSubCheckMinute = nextMinute
      val subRng = Random(workingForStep.seed xor (nextMinute.toLong() * 0x51B5EEDL) xor 0x50B01L)
      if (onPitch) {
        val reason =
          evaluateSubOffReason(
            state = workingForStep.copy(minutesPlayed = nextMinutesPlayed, teamSubsUsed = teamSubsUsed),
            minute = nextMinute,
            lastMomentCostlyMistake = false,
            rng = subRng,
          )
        if (reason != null) {
          logs.add(MatchLogEntry(nextMinute, "Subbed off — $reason."))
          subEvents.add(SubEvent(nextMinute, cameOn = false, reason = reason))
          onPitch = false
          hasBeenSubbedOff = true
          teamSubsUsed += 1
          updatedTeamLineup = syncUserSubInLineup(updatedTeamLineup, cameOn = false, injured = false, redCarded = false)
        }
      } else if (injuredDuringMatch == null) {
        val reason =
          evaluateSubOnReason(
            state = workingForStep.copy(
              teamSubsUsed = teamSubsUsed,
              hasBeenSubbedOff = hasBeenSubbedOff,
              subEvents = subEvents,
            ),
            minute = nextMinute,
            rng = subRng,
          )
        if (reason != null) {
          logs.add(MatchLogEntry(nextMinute, "Subbed on — $reason.", tone = 1))
          subEvents.add(SubEvent(nextMinute, cameOn = true, reason = reason))
          onPitch = true
          teamSubsUsed += 1
          updatedTeamLineup = syncUserSubInLineup(updatedTeamLineup, cameOn = true, injured = false, redCarded = false)
        }
      }
    }

    workingForStep = recalculateRatingsOnState(workingForStep.copy(teamLineup = updatedTeamLineup))

    // Rule 6: Skip scheduled moments that occur while the player is off the pitch.
    var nextIndex = workingForStep.currentIndex
    if (!onPitch) {
      while (nextIndex < workingForStep.schedule.size && workingForStep.schedule[nextIndex].minute <= nextMinute) {
        nextIndex += 1
      }
    }

    // Half time pause at 45' once all first-half moments (< 45) are resolved.
    if (!workingForStep.halfTimeAnnounced && nextMinute >= 45 && (!onPitch || nextScheduled == null || nextScheduled.minute > 45)) {
      if (!workingForStep.useLiveStrengthSimulation && workingForStep.scheduledBgGoals.isEmpty()) {
        val pair = applyBackgroundGoals(workingForStep.teamGoals, workingForStep.oppGoals, workingForStep.bgGoalsForAtHalf, workingForStep.bgGoalsAgainstAtHalf, 45, logs)
        workingForStep = workingForStep.copy(teamGoals = pair.first, oppGoals = pair.second)
      }
      logs.add(MatchLogEntry(45, commentary.halfTime))
      return workingForStep.copy(
        displayMinute = 45,
        currentIndex = nextIndex,
        halfTimeAnnounced = true,
        phase = MatchPhase.HALF_TIME,
        commentaryLog = logs,
        onPitch = onPitch,
        minutesPlayed = nextMinutesPlayed,
        hasBeenSubbedOff = hasBeenSubbedOff,
        teamSubsUsed = teamSubsUsed,
        lastSubCheckMinute = lastSubCheckMinute,
        subEvents = subEvents,
        injuredDuringMatch = injuredDuringMatch,
        majorLossDuringMatch = majorLossDuringMatch,
      )
    }

    // Full time at 90' once all moments are resolved (or if off the pitch at 90').
    if (nextMinute >= 90 && (!onPitch || nextIndex >= workingForStep.schedule.size)) {
      val preFull =
        workingForStep.copy(
          displayMinute = 90,
          currentIndex = nextIndex,
          commentaryLog = logs,
          onPitch = onPitch,
          minutesPlayed = nextMinutesPlayed,
          hasBeenSubbedOff = hasBeenSubbedOff,
          teamSubsUsed = teamSubsUsed,
          lastSubCheckMinute = lastSubCheckMinute,
          subEvents = subEvents,
          injuredDuringMatch = injuredDuringMatch,
          majorLossDuringMatch = majorLossDuringMatch,
        )
      return finalizeMatch(preFull, player)
    }

    // If a moment sits at nextMinute while on the pitch, pause immediately on it.
    val activeSched = workingForStep.schedule.getOrNull(nextIndex)
    if (onPitch && activeSched != null && activeSched.minute <= nextMinute) {
      return workingForStep.copy(
        displayMinute = nextMinute,
        currentIndex = nextIndex,
        commentaryLog = logs,
        onPitch = onPitch,
        minutesPlayed = nextMinutesPlayed,
        hasBeenSubbedOff = hasBeenSubbedOff,
        teamSubsUsed = teamSubsUsed,
        lastSubCheckMinute = lastSubCheckMinute,
        subEvents = subEvents,
        injuredDuringMatch = injuredDuringMatch,
        majorLossDuringMatch = majorLossDuringMatch,
      )
    }

    // Live feed line every 6-10 minutes, no repeats in a match.
    var lastFeedMin = workingForStep.lastFeedMinute
    var nextInterval = workingForStep.nextFeedInterval
    val usedLines = workingForStep.usedFeedLines.toMutableList()
    if (nextMinute in 2..88 && nextMinute != 45 && (nextMinute - lastFeedMin) >= nextInterval) {
      val feedRng = Random(workingForStep.seed xor (nextMinute.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor 0xFEED1234L)
      val picked =
        pickFeedLine(
          teamGoals = workingForStep.teamGoals,
          oppGoals = workingForStep.oppGoals,
          teamStrength = workingForStep.teamAttack.roundToInt().coerceAtLeast(1),
          opponentStrength = workingForStep.oppDefence.roundToInt().coerceAtLeast(1),
          usedLines = usedLines,
          rng = feedRng,
        )
      if (picked != null) {
        logs.add(MatchLogEntry(nextMinute, picked))
        usedLines.add(picked)
        lastFeedMin = nextMinute
        nextInterval = feedRng.nextInt(6, 11)
      }
    }

    return workingForStep.copy(
      displayMinute = nextMinute,
      currentIndex = nextIndex,
      commentaryLog = logs,
      lastFeedMinute = lastFeedMin,
      nextFeedInterval = nextInterval,
      usedFeedLines = usedLines,
      onPitch = onPitch,
      minutesPlayed = nextMinutesPlayed,
      hasBeenSubbedOff = hasBeenSubbedOff,
      teamSubsUsed = teamSubsUsed,
      lastSubCheckMinute = lastSubCheckMinute,
      subEvents = subEvents,
      injuredDuringMatch = injuredDuringMatch,
      majorLossDuringMatch = majorLossDuringMatch,
    )
  }

  fun applyHalfTimeChoice(
    player: Player,
    state: ActiveMatchState,
    choice: HalfTimeChoice,
  ): ActiveMatchState {
    if (state.finished || state.phase != MatchPhase.HALF_TIME || state.halfTimeChoice != null) return state

    val logs = state.commentaryLog.toMutableList()
    logs.add(MatchLogEntry(46, "Second half — ${choice.displayName}."))

    val updatedSchedule = state.schedule.toMutableList()
    val extraEnergy = if (choice == HalfTimeChoice.WORK_HARDER) 5 else 0

    if (randomMoments && !state.positionGroup.isDefensive && state.isStarterRole) {
      rescheduleSecondHalf(state, choice, updatedSchedule)
    } else if (choice == HalfTimeChoice.WORK_HARDER) {
      val workRng = Random(state.seed xor 0x574F524B48415244L)
      val extraCount = drawPoisson(max(0.35, state.schedule.size * 0.20), workRng)
      if (extraCount > 0) {
        val usedIds = updatedSchedule.mapTo(mutableSetOf()) { it.momentId }
        val smallPool = moments.filter { it.group == state.positionGroup && it.size == MomentSize.S && it.id !in usedIds }.toMutableList()
        val bigPool = moments.filter { it.group == state.positionGroup && it.size == MomentSize.B && it.id !in usedIds }.toMutableList()
        smallPool.shuffle(workRng)
        bigPool.shuffle(workRng)
        val bigChance =
          if (randomMoments && state.positionGroup == MomentGroup.ATT) FORWARD_BIG_CHANCE else if (state.isFinal) 0.30 else 0.15
        val added = mutableListOf<ScheduledMatchMoment>()
        repeat(extraCount) {
          val wantBig = workRng.nextDouble() < bigChance
          val chosen =
            when {
              randomMoments ->
                getMomentById(
                  MomentGenerator.opening(
                    state.positionGroup,
                    wantBig,
                    workRng,
                    (updatedSchedule.map { it.momentId } + added.map { it.momentId }).mapNotNullTo(mutableSetOf()) { MomentGenerator.sceneOf(it) },
                  )
                )!! to wantBig
              wantBig && bigPool.isNotEmpty() -> bigPool.removeAt(bigPool.lastIndex) to true
              smallPool.isNotEmpty() -> smallPool.removeAt(smallPool.lastIndex) to false
              bigPool.isNotEmpty() -> bigPool.removeAt(bigPool.lastIndex) to true
              else -> null
            }
          if (chosen != null) {
            added.add(
              ScheduledMatchMoment(
                momentId = chosen.first.id,
                minute = workRng.nextInt(46, 89),
                isBig = chosen.second,
              )
            )
          }
        }
        if (added.isNotEmpty()) {
          val prefix = updatedSchedule.take(state.currentIndex)
          val remaining = (updatedSchedule.drop(state.currentIndex) + added).sortedBy { it.minute }
          updatedSchedule.clear()
          updatedSchedule.addAll(prefix)
          updatedSchedule.addAll(remaining)
        }
      }
    }

    return state.copy(
      phase = MatchPhase.LIVE,
      displayMinute = 46,
      halfTimeChoice = choice,
      extraEnergyCost = extraEnergy,
      schedule = updatedSchedule,
      commentaryLog = logs,
    )
  }

  private fun createsChance(state: ActiveMatchState, momentId: String, choiceLabel: String, succeeded: Boolean): Boolean {
    val rng = Random(state.seed xor ((state.currentIndex + 1L) * 0xBF58476D1CE4E5B9UL.toLong()) xor 0x434841494EL)
    return succeeded && MomentGenerator.followUp(momentId, choiceLabel, succeeded, rng)?.isBig == true
  }

  private fun rescheduleSecondHalf(
    state: ActiveMatchState,
    choice: HalfTimeChoice,
    schedule: MutableList<ScheduledMatchMoment>,
  ) {
    val situation = MatchSituation(state.teamGoals - state.oppGoals, secondHalf = true, tactic = choice)
    var target = (attackingMoments(state.teamStrength, state.opponentStrength, situation) / 2.0).roundToInt()
    if (state.energyBandAtStart == EnergyBand.RED) target = (target * 0.6).roundToInt()
    val remaining = schedule.size - state.currentIndex
    val rng = Random(state.seed xor 0x574F524B48415244L)
    if (target < remaining) {
      repeat(remaining - target.coerceAtLeast(0)) { schedule.removeAt(schedule.lastIndex) }
    } else {
      val added =
        List(target - remaining) {
          val isBig = rng.nextDouble() < FORWARD_BIG_CHANCE
          val used = schedule.mapNotNullTo(mutableSetOf()) { MomentGenerator.sceneOf(it.momentId) }
          ScheduledMatchMoment(
            momentId = MomentGenerator.opening(state.positionGroup, isBig, rng, used),
            minute = rng.nextInt(46, 89),
            isBig = isBig,
          )
        }
      val later = (schedule.drop(state.currentIndex) + added).sortedBy { it.minute }
      while (schedule.size > state.currentIndex) schedule.removeAt(schedule.lastIndex)
      schedule.addAll(later)
    }
  }

  fun computeSuccessPercent(
    player: Player,
    state: ActiveMatchState,
    choice: MomentChoice,
    form: FormLevel,
  ): Int {
    val moment = state.schedule.getOrNull(state.currentIndex)
    val attrValue =
      if (moment != null && moment.momentId !in momentById) CoreAttribute.of(choice.attribute).level(player.attributes)
      else player.attributes.valueOf(choice.attribute)?.value ?: 1
    val modeOffset = state.dayMode?.successOffset ?: 0
    val hasBigGame = hasSkillEffect(player, EFFECT_BIG_GAME)
    val bigGameBonus = if (state.isFinal && hasBigGame) 8 else 0
    val scheduled = state.schedule.getOrNull(state.currentIndex)
    val inSecondHalf = state.halfTimeAnnounced || ((scheduled?.minute ?: state.displayMinute) >= 46)
    val halfTimeMod =
      if (inSecondHalf) {
        when (state.halfTimeChoice) {
          HalfTimeChoice.TAKE_RISKS ->
            when (choice.risk) {
              ChoiceRisk.H -> 5
              ChoiceRisk.L -> -5
              ChoiceRisk.M -> 0
            }
          HalfTimeChoice.PLAY_SAFE ->
            when (choice.risk) {
              ChoiceRisk.L -> 5
              ChoiceRisk.H -> -5
              ChoiceRisk.M -> 0
            }
          HalfTimeChoice.WORK_HARDER, null -> 0
        }
      } else {
        0
      }

    val isShot =
      if (moment != null) {
        if (moment.momentId !in momentById) MomentGenerator.isShot(moment.momentId, choice.label)
        else choice.attribute in LEGACY_SHOT_ATTRIBUTES || choice.label in LEGACY_SHOT_LABELS
      } else {
        false
      }
    val isPass =
      if (moment != null) {
        if (moment.momentId !in momentById) MomentGenerator.isPass(moment.momentId, choice.label)
        else choice.label in ASSIST_BIG_CHOICE_LABELS || choice.attribute in LEGACY_PASS_ATTRIBUTES
      } else {
        false
      }
    val goalFatiguePenalty = if (isShot) (state.goalsScored * GOAL_FATIGUE_PER_GOAL).coerceAtMost(GOAL_FATIGUE_MAX) else 0
    val markingMod =
      if (state.tightlyMarked) {
        when {
          isShot -> -TIGHTLY_MARKED_MOD
          isPass -> TIGHTLY_MARKED_MOD
          else -> 0
        }
      } else {
        0
      }

    val oppQuality: Double =
      if (state.useLiveStrengthSimulation && state.oppDefQuality > 0.0) {
        when {
          isShot -> (state.oppDefQuality * 0.7 + state.oppGkQuality * 0.3)
          state.positionGroup.isDefensive -> state.oppAttack
          else -> state.oppDefQuality
        }
      } else {
        state.opponentStrength.toDouble()
      }

    val raw =
      (
        50.0 +
          2.0 * (attrValue - oppQuality) +
          choice.risk.successOffset +
          form.successBonus +
          modeOffset +
          bigGameBonus +
          state.scenarioSuccessModifier +
          state.bootsSuccessModifier +
          halfTimeMod +
          markingMod -
          goalFatiguePenalty -
          (if (state.energyBandAtStart == EnergyBand.RED) TIRED_PENALTY else 0)
        ).roundToInt()
    return raw.coerceIn(5, 95)
  }

  fun bestChoiceIndex(
    player: Player,
    state: ActiveMatchState,
    moment: MatchMoment,
    form: FormLevel,
  ): Int {
    var bestIdx = 0
    var bestPct = -1
    moment.choices.forEachIndexed { idx, choice ->
      val pct = computeSuccessPercent(player, state, choice, form)
      if (pct > bestPct) {
        bestPct = pct
        bestIdx = idx
      }
    }
    return bestIdx
  }

  fun resolveCurrentMoment(
    player: Player,
    state: ActiveMatchState,
    choiceIndex: Int,
    form: FormLevel,
  ): ActiveMatchState {
    if (state.finished || state.currentIndex !in state.schedule.indices) return state
    var workingState = if (state.phase == MatchPhase.PRE_MATCH) kickOff(state) else state
    val scheduled = workingState.schedule[workingState.currentIndex]
    val moment =
      getMomentById(scheduled.momentId)
        ?: return workingState.copy(currentIndex = workingState.currentIndex + 1)
    val safeChoiceIndex = choiceIndex.coerceIn(0, moment.choices.lastIndex)
    val choice = moment.choices[safeChoiceIndex]

    if (workingState.useLiveStrengthSimulation && scheduled.minute > workingState.displayMinute) {
      if (!workingState.halfTimeAnnounced && scheduled.minute >= 45) {
        workingState = advanceLiveStrengthMinutes(workingState, fromExclusive = workingState.displayMinute, toInclusive = 45)
        val htLogs = workingState.commentaryLog + MatchLogEntry(45, commentary.halfTime)
        workingState = workingState.copy(halfTimeAnnounced = true, commentaryLog = htLogs)
      }
      workingState = advanceLiveStrengthMinutes(workingState, fromExclusive = workingState.displayMinute, toInclusive = scheduled.minute)
    }

    val successPct = computeSuccessPercent(player, workingState, choice, form)

    // Deterministic per-moment RNG derived purely from saved seed and currentIndex.
    val momentRng = Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0x9E3779B97F4A7C15UL.toLong()))
    val succeeded = momentRng.nextInt(100) < successPct

    val newLogs = workingState.commentaryLog.toMutableList()
    var teamGoals = workingState.teamGoals
    var oppGoals = workingState.oppGoals
    val teamScorers = workingState.teamScorers.toMutableList()
    val teamAssisters = workingState.teamAssisters.toMutableList()
    val oppScorers = workingState.oppScorers.toMutableList()
    val oppAssisters = workingState.oppAssisters.toMutableList()
    var halfTimeAnnounced = workingState.halfTimeAnnounced
    val updatedBg = workingState.scheduledBgGoals.toMutableList()

    if (!workingState.useLiveStrengthSimulation) {
      // Legacy trigger half-time commentary + background goals once we cross minute 45 in headless/fast paths.
      if (!halfTimeAnnounced && scheduled.minute >= 45) {
        if (updatedBg.isEmpty()) {
          val halfGoals = applyBackgroundGoals(teamGoals, oppGoals, workingState.bgGoalsForAtHalf, workingState.bgGoalsAgainstAtHalf, 45, newLogs)
          teamGoals = halfGoals.first
          oppGoals = halfGoals.second
        } else {
          for (i in updatedBg.indices) {
            val bg = updatedBg[i]
            if (!bg.applied && bg.minute <= 45) {
              if (bg.isFor) {
                teamGoals += 1
                newLogs.add(MatchLogEntry(bg.minute, formatTeamGoalLog(bg.scorerName, bg.assisterName)))
                if (bg.scorerName != null) teamScorers.add(bg.scorerName)
                if (bg.assisterName != null) teamAssisters.add(bg.assisterName)
              } else {
                oppGoals += 1
                newLogs.add(MatchLogEntry(bg.minute, formatOppGoalLog(workingState.opponentName, bg.scorerName, bg.assisterName)))
                if (bg.scorerName != null) oppScorers.add(bg.scorerName)
                if (bg.assisterName != null) oppAssisters.add(bg.assisterName)
              }
              updatedBg[i] = bg.copy(applied = true)
            }
          }
        }
        newLogs.add(MatchLogEntry(45, commentary.halfTime))
        halfTimeAnnounced = true
      }

      // Apply any scheduled background goals that occurred up to this moment's minute.
      for (i in updatedBg.indices) {
        val bg = updatedBg[i]
        if (!bg.applied && bg.minute <= scheduled.minute) {
          if (bg.isFor) {
            teamGoals += 1
            newLogs.add(MatchLogEntry(bg.minute, formatTeamGoalLog(bg.scorerName, bg.assisterName)))
            if (bg.scorerName != null) teamScorers.add(bg.scorerName)
            if (bg.assisterName != null) teamAssisters.add(bg.assisterName)
          } else {
            oppGoals += 1
            newLogs.add(MatchLogEntry(bg.minute, formatOppGoalLog(workingState.opponentName, bg.scorerName, bg.assisterName)))
            if (bg.scorerName != null) oppScorers.add(bg.scorerName)
            if (bg.assisterName != null) oppAssisters.add(bg.assisterName)
          }
          updatedBg[i] = bg.copy(applied = true)
        }
      }
    }

    val outcomeText = if (succeeded) moment.successText else moment.failureText
    newLogs.add(MatchLogEntry(scheduled.minute, "${moment.situation} — ${choice.label}: $outcomeText", tone = if (succeeded) 1 else -1))

    // Your pass creates the chance; a teammate still has to score it.
    val teammateMissed =
      randomMoments && succeeded && scheduled.isBig && !workingState.positionGroup.isDefensive &&
        moment.id !in momentById && MomentGenerator.isAssist(moment.id, choice.label) &&
        Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0x46494E49L)).nextDouble() >=
          (0.55 + 0.02 * (workingState.teamStrength - workingState.opponentStrength)).coerceIn(0.35, 0.75)
    if (teammateMissed) newLogs.add(MatchLogEntry(scheduled.minute, "Lovely ball, but your teammate misses."))

    // Rating: generated moments score by what you actually did, older ones by difficulty.
    var action: MatchAction? = null
    var redCard = false
    var ratingDelta: Double
    val kind = MomentGenerator.kindName(moment.id, choice.label)
    if (moment.id !in momentById && kind != null) {
      val attacking = !workingState.positionGroup.isDefensive
      redCard =
        !succeeded && choice.attribute == AttributeKey.TACKLING &&
          Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0x52454443L)).nextDouble() < RED_CARD_CHANCE
      action =
        MatchAction.of(
          kind = kind,
          succeeded = succeeded,
          isBig = scheduled.isBig,
          attacking = attacking,
          attribute = choice.attribute,
          createsChance = createsChance(workingState, moment.id, choice.label, succeeded),
        )
      if (teammateMissed) action = MatchAction.BIG_CHANCE_CREATED
      val before = workingState.momentRatingDeltas.count { it.action == action?.name }
      ratingDelta = action?.points(before) ?: 0.0
      if (redCard) ratingDelta += RED_CARD_POINTS
    } else {
      ratingDelta = momentRatingDelta(scheduled.isBig, succeeded, successPct)
      if (succeeded && choice.risk == ChoiceRisk.H) ratingDelta += 0.2
    }
    val roundedDelta = (ratingDelta * 100.0).roundToInt() / 100.0
    val newRating = (workingState.rating + roundedDelta).coerceIn(1.0, 10.0)
    val ratingEntry =
      MomentRatingEntry(
        minute = scheduled.minute,
        situation = moment.situation,
        choiceLabel = choice.label,
        succeeded = succeeded,
        isBig = scheduled.isBig,
        isChained = scheduled.isChained,
        ratingDelta = roundedDelta,
        action = action?.name.orEmpty(),
      )

    // Match stats: shots and passes, with expected goals and assists from the odds of each attempt.
    var shots = workingState.shots
    var passesAttempted = workingState.passesAttempted
    var passesCompleted = workingState.passesCompleted
    var xg = workingState.expectedGoals
    var xa = workingState.expectedAssists
    if (moment.id !in momentById) {
      val isBigAttack = scheduled.isBig && !workingState.positionGroup.isDefensive
      if (MomentGenerator.isPass(moment.id, choice.label)) {
        passesAttempted += 1
        if (succeeded) passesCompleted += 1
        if (isBigAttack) xa += successPct / 100.0
      } else if (MomentGenerator.isShot(moment.id, choice.label)) {
        shots += 1
        if (isBigAttack) xg += successPct / 100.0
      }
    }

    var goalsScored = workingState.goalsScored
    var assists = workingState.assists
    var tacklesWon = workingState.tacklesWon
    var savesMade = workingState.savesMade

    // Goal & assist impact for big moments
    if (scheduled.isBig) {
      val goalMetaRng =
        Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0x51A0D9E3L) xor 0x60A15L)
      if (succeeded && !workingState.positionGroup.isDefensive && !teammateMissed) {
        teamGoals += 1
        val teammates = effectiveTeammates(workingState.squad, player, workingState.teamStrength, workingState.seed)
        val isGenerated = moment.id !in momentById
        val isAssist =
          if (isGenerated) MomentGenerator.isAssist(moment.id, choice.label)
          else choice.label in ASSIST_BIG_CHOICE_LABELS
        if (isAssist) {
          assists += 1
          val finisher =
            if (teammates.isNotEmpty()) {
              LeagueAndRivalsEngine.pickWeighted(teammates, LeagueAndRivalsEngine::goalWeight, goalMetaRng)
            } else {
              null
            }
          val finisherName = finisher?.name
          if (finisherName != null) teamScorers.add(finisherName)
          teamAssisters.add(player.name)
          newLogs.add(MatchLogEntry(scheduled.minute, formatTeamGoalLog(finisherName, player.name), tone = 1))
        } else {
          goalsScored += 1
          teamScorers.add(player.name)
          val assister =
            if (teammates.isNotEmpty() && goalMetaRng.nextDouble() < 0.78) {
              LeagueAndRivalsEngine.pickWeighted(teammates, LeagueAndRivalsEngine::assistWeight, goalMetaRng)
            } else {
              null
            }
          val assisterName = assister?.name
          if (assisterName != null) teamAssisters.add(assisterName)
          newLogs.add(MatchLogEntry(scheduled.minute, formatTeamGoalLog(player.name, assisterName), tone = 1))
        }
      } else if (!succeeded && workingState.positionGroup.isDefensive) {
        oppGoals += 1
        val opponents =
          effectiveOpponents(workingState.opponentSquad, workingState.opponentStrength, player.age, workingState.seed)
        val (oppScorer, oppAssister) = pickGoalAndAssist(opponents, goalMetaRng)
        if (oppScorer != null) oppScorers.add(oppScorer.name)
        if (oppAssister != null) oppAssisters.add(oppAssister.name)
        newLogs.add(
          MatchLogEntry(
            scheduled.minute,
            formatOppGoalLog(workingState.opponentName, oppScorer?.name, oppAssister?.name),
            tone = -1,
          )
        )
      }
    }

    // Tackles won (outfield) / Saves (GK)
    if (succeeded) {
      if (workingState.positionGroup == MomentGroup.GK && (moment.id in GK_SAVE_MOMENT_IDS || MomentGenerator.isStop(moment.id))) {
        savesMade += 1
      } else if (workingState.positionGroup != MomentGroup.GK && (moment.id in DEFENDING_TACKLING_MOMENT_IDS || MomentGenerator.isStop(moment.id))) {
        tacklesWon += 1
      }
    }

    // Chains (Rule 4):
    // Small attacking success (ATT, WIDE, MID) -> 30% unused big moment from same group.
    // Small defensive/GK failure (DEF, GK) -> 30% unused big moment from same group.
    val updatedSchedule = workingState.schedule.toMutableList()
    if (moment.id !in momentById) {
      val chainRng = Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0xBF58476D1CE4E5B9UL.toLong()) xor 0x434841494EL)
      MomentGenerator.followUp(moment.id, choice.label, succeeded, chainRng)?.let { next ->
        if (randomMoments && !workingState.positionGroup.isDefensive) {
          val spare = updatedSchedule.indexOfLast { !it.isChained }
          if (spare > workingState.currentIndex) updatedSchedule.removeAt(spare)
        }
        updatedSchedule.add(
          workingState.currentIndex + 1,
          ScheduledMatchMoment(momentId = next.id, minute = scheduled.minute, isBig = next.isBig, isChained = true),
        )
      }
    } else if (!scheduled.isBig && moment.size == MomentSize.S) {
      val chainEligible =
        if (workingState.positionGroup in ATTACKING_CHAIN_GROUPS) succeeded
        else !succeeded
      if (chainEligible) {
        val chainRng = Random(workingState.seed xor ((workingState.currentIndex + 1L) * 0xBF58476D1CE4E5B9UL.toLong()) xor 0x434841494EL)
        if (chainRng.nextDouble() < CHAIN_CHANCE) {
          val usedIds = updatedSchedule.mapTo(mutableSetOf()) { it.momentId }
          val unusedBig =
            moments.filter {
              it.group == workingState.positionGroup &&
                it.size == MomentSize.B &&
                it.id !in usedIds
            }
          if (unusedBig.isNotEmpty()) {
            val chosenBig = unusedBig[chainRng.nextInt(unusedBig.size)]
            updatedSchedule.add(
              workingState.currentIndex + 1,
              ScheduledMatchMoment(
                momentId = chosenBig.id,
                minute = scheduled.minute,
                isBig = true,
                isChained = true,
              ),
            )
          }
        }
      }
    }

    if (redCard) {
      newLogs.add(MatchLogEntry(scheduled.minute, "Red card! You're sent off.", tone = -1))
      while (updatedSchedule.size > workingState.currentIndex + 1) updatedSchedule.removeAt(updatedSchedule.lastIndex)
    }

    // Gains: successful moment gives +0.02 to used attribute (happiness < 40 applies x0.8).
    val updatedGains = workingState.attributeGains.toMutableMap()
    if (succeeded) {
      val happinessMult = if (player.happiness < 40) 0.8 else 1.0
      val add = 0.02 * happinessMult
      updatedGains[choice.attribute] = (updatedGains[choice.attribute] ?: 0.0) + add
    }

    val nextBigSuccesses =
      if (scheduled.isBig && succeeded) workingState.bigMomentSuccesses + 1 else workingState.bigMomentSuccesses

    val nextIndex = workingState.currentIndex + 1
    val nextMinute = maxOf(workingState.displayMinute, scheduled.minute)

    var onPitch = workingState.onPitch
    var hasBeenSubbedOff = workingState.hasBeenSubbedOff
    var teamSubsUsed = workingState.teamSubsUsed
    val subEvents = workingState.subEvents.toMutableList()
    val costlyMistake = !succeeded && scheduled.isBig
    val justCameOn = subEvents.any { it.cameOn && abs(scheduled.minute - it.minute) <= 10 }
    var updatedLineupForMoment = workingState.teamLineup
    if (redCard) {
      onPitch = false
      updatedLineupForMoment = syncUserSubInLineup(updatedLineupForMoment, cameOn = false, injured = false, redCarded = true)
    } else if (onPitch && costlyMistake && !justCameOn && scheduled.minute >= 30) {
      val subRng = Random(workingState.seed xor (scheduled.minute.toLong() * 0xC05717L) xor workingState.currentIndex.toLong())
      val reason =
        evaluateSubOffReason(
          state = workingState.copy(
            rating = newRating,
            teamGoals = teamGoals,
            oppGoals = oppGoals,
            teamSubsUsed = teamSubsUsed,
            hasBeenSubbedOff = hasBeenSubbedOff,
            subEvents = subEvents,
          ),
          minute = scheduled.minute,
          lastMomentCostlyMistake = true,
          rng = subRng,
        )
      if (reason != null) {
        newLogs.add(MatchLogEntry(scheduled.minute, "Subbed off — $reason."))
        subEvents.add(SubEvent(scheduled.minute, cameOn = false, reason = reason))
        onPitch = false
        hasBeenSubbedOff = true
        teamSubsUsed += 1
        updatedLineupForMoment = syncUserSubInLineup(updatedLineupForMoment, cameOn = false, injured = false, redCarded = false)
        if (!workingState.rollingSubsAllowed) {
          while (updatedSchedule.size > workingState.currentIndex + 1) updatedSchedule.removeAt(updatedSchedule.lastIndex)
        }
      }
    }

    val nextState =
      recalculateRatingsOnState(
        workingState.copy(
          schedule = updatedSchedule,
          currentIndex = nextIndex,
          displayMinute = nextMinute,
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          halfTimeAnnounced = halfTimeAnnounced,
          rating = newRating,
          commentaryLog = newLogs,
          attributeGains = updatedGains,
          bigMomentSuccesses = nextBigSuccesses,
          goalsScored = goalsScored,
          assists = assists,
          tacklesWon = tacklesWon,
          savesMade = savesMade,
          shots = shots,
          passesAttempted = passesAttempted,
          passesCompleted = passesCompleted,
          expectedGoals = xg,
          expectedAssists = xa,
          momentRatingDeltas = workingState.momentRatingDeltas + ratingEntry,
          scheduledBgGoals = updatedBg,
          teamScorers = teamScorers,
          teamAssisters = teamAssisters,
          oppScorers = oppScorers,
          oppAssisters = oppAssisters,
          onPitch = onPitch,
          hasBeenSubbedOff = hasBeenSubbedOff,
          teamSubsUsed = teamSubsUsed,
          subEvents = subEvents,
          teamLineup = updatedLineupForMoment,
        )
      )

    return if (nextState.displayMinute >= 90 && (!nextState.onPitch || nextIndex >= updatedSchedule.size)) {
      finalizeMatch(nextState, player)
    } else {
      nextState
    }
  }

  /**
   * Simulates the remainder of the match through minute 90 using the exact same live-clock
   * substitution, injury, background-goal, and moment gating rules as played matches.
   */
  fun simRest(
    player: Player,
    state: ActiveMatchState,
    form: FormLevel,
  ): ActiveMatchState {
    var current = if (state.phase == MatchPhase.PRE_MATCH) kickOff(state) else state
    while (!current.finished) {
      if (current.phase == MatchPhase.HALF_TIME) {
        current = current.copy(phase = MatchPhase.LIVE, displayMinute = maxOf(current.displayMinute, 45))
      }
      val moment = activeMomentAtCurrentMinute(current)
      if (moment != null) {
        val bestIdx = bestChoiceIndex(player, current, moment, form)
        current = resolveCurrentMoment(player, current, bestIdx, form)
      } else {
        current = tickLiveMinute(player, current)
      }
    }
    return current
  }

  private fun finalizeMatch(
    rawState: ActiveMatchState,
    player: Player,
  ): ActiveMatchState {
    var state = rawState
    if (state.useLiveStrengthSimulation) {
      if (!state.halfTimeAnnounced && state.displayMinute < 45) {
        state = advanceLiveStrengthMinutes(state, fromExclusive = state.displayMinute, toInclusive = 45)
        state = state.copy(
          halfTimeAnnounced = true,
          commentaryLog = state.commentaryLog + MatchLogEntry(45, commentary.halfTime),
        )
      }
      if (state.displayMinute < 90) {
        state = advanceLiveStrengthMinutes(state, fromExclusive = state.displayMinute, toInclusive = 90)
      }
    }

    val logs = state.commentaryLog.toMutableList()
    var teamGoals = state.teamGoals
    var oppGoals = state.oppGoals
    val teamScorers = state.teamScorers.toMutableList()
    val teamAssisters = state.teamAssisters.toMutableList()
    val oppScorers = state.oppScorers.toMutableList()
    val oppAssisters = state.oppAssisters.toMutableList()
    var halfTimeAnnounced = state.halfTimeAnnounced
    val updatedBg = state.scheduledBgGoals.toMutableList()

    if (!state.useLiveStrengthSimulation) {
      if (updatedBg.isNotEmpty()) {
        for (i in updatedBg.indices) {
          val bg = updatedBg[i]
          if (!bg.applied && bg.minute <= 45) {
            if (bg.isFor) {
              teamGoals += 1
              logs.add(MatchLogEntry(bg.minute, formatTeamGoalLog(bg.scorerName, bg.assisterName)))
              if (bg.scorerName != null) teamScorers.add(bg.scorerName)
              if (bg.assisterName != null) teamAssisters.add(bg.assisterName)
            } else {
              oppGoals += 1
              logs.add(MatchLogEntry(bg.minute, formatOppGoalLog(state.opponentName, bg.scorerName, bg.assisterName)))
              if (bg.scorerName != null) oppScorers.add(bg.scorerName)
              if (bg.assisterName != null) oppAssisters.add(bg.assisterName)
            }
            updatedBg[i] = bg.copy(applied = true)
          }
        }
        if (!halfTimeAnnounced) {
          logs.add(MatchLogEntry(45, commentary.halfTime))
          halfTimeAnnounced = true
        }
        for (i in updatedBg.indices) {
          val bg = updatedBg[i]
          if (!bg.applied) {
            if (bg.isFor) {
              teamGoals += 1
              logs.add(MatchLogEntry(bg.minute, formatTeamGoalLog(bg.scorerName, bg.assisterName)))
              if (bg.scorerName != null) teamScorers.add(bg.scorerName)
              if (bg.assisterName != null) teamAssisters.add(bg.assisterName)
            } else {
              oppGoals += 1
              logs.add(MatchLogEntry(bg.minute, formatOppGoalLog(state.opponentName, bg.scorerName, bg.assisterName)))
              if (bg.scorerName != null) oppScorers.add(bg.scorerName)
              if (bg.assisterName != null) oppAssisters.add(bg.assisterName)
            }
            updatedBg[i] = bg.copy(applied = true)
          }
        }
      } else {
        if (!halfTimeAnnounced) {
          val halfGoals = applyBackgroundGoals(
            teamGoals = teamGoals,
            oppGoals = oppGoals,
            addFor = state.bgGoalsForAtHalf,
            addAgainst = state.bgGoalsAgainstAtHalf,
            minute = 45,
            logs = logs,
          )
          teamGoals = halfGoals.first
          oppGoals = halfGoals.second
          logs.add(MatchLogEntry(45, commentary.halfTime))
          halfTimeAnnounced = true
        }

        val fullGoals = applyBackgroundGoals(
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          addFor = state.bgGoalsForAtFull,
          addAgainst = state.bgGoalsAgainstAtFull,
          minute = 89,
          logs = logs,
        )
        teamGoals = fullGoals.first
        oppGoals = fullGoals.second
      }
    } else if (!halfTimeAnnounced) {
      logs.add(MatchLogEntry(45, commentary.halfTime))
      halfTimeAnnounced = true
    }

    val finalMinutes = computeMinutesPlayed(state.isStarterRole, state.subEvents, state.minutesPlayed)
    val minuteFraction = (finalMinutes / 90.0).coerceIn(0.0, 1.0)

    var rating = state.rating
    if (finalMinutes == 0) {
      rating = 6.0
    } else if (randomMoments) {
      rating += (teamGoals - oppGoals) * TEAM_GOAL_POINTS * minuteFraction
    } else {
      rating +=
        when {
          teamGoals > oppGoals -> 0.2 * minuteFraction
          teamGoals < oppGoals -> -0.2 * minuteFraction
          else -> 0.0
        }
      if (state.opponentStrength > state.teamStrength) rating += 0.3 * minuteFraction
    }
    rating = ((rating.coerceIn(1.0, 10.0)) * 10.0).roundToInt() / 10.0

    var shootoutWin: Boolean? = null
    if (state.context == MatchContextType.TOURNAMENT_MATCH && teamGoals == oppGoals) {
      val shootoutRng = Random(state.seed xor 0x517CC1B727220A95UL.toLong())
      shootoutWin = shootoutRng.nextBoolean()
      logs.add(
        MatchLogEntry(
          90,
          if (shootoutWin) "Shootout win! Your team goes through." else "Shootout loss. You are knocked out.",
        )
      )
    }

    logs.add(MatchLogEntry(90, commentary.fullTime))

    // Each match gives +0.015 to decisions, composure, and concentration scaled by minutes played.
    val happinessMult = if (player.happiness < 40) 0.8 else 1.0
    val mentalGain = 0.015 * happinessMult * minuteFraction
    val updatedGains = state.attributeGains.toMutableMap()
    if (finalMinutes > 0) {
      listOf(AttributeKey.DECISIONS, AttributeKey.COMPOSURE, AttributeKey.CONCENTRATION).forEach { key ->
        updatedGains[key] = (updatedGains[key] ?: 0.0) + mentalGain
      }
    }

    // Use injury rolled during live play if present; otherwise keep zero injury if never on pitch.
    val rolledInjury = state.injuredDuringMatch
    val majorLossAttr = state.majorLossDuringMatch

    // Rule 8: Scale energy cost to minutes played by refunding unused upfront baseEnergyCost.
    val scaledBaseCost =
      if (state.baseEnergyCost > 0) {
        ((state.baseEnergyCost * finalMinutes) / 90.0).roundToInt()
          .coerceIn(if (finalMinutes > 0) 1 else 0, state.baseEnergyCost)
      } else {
        0
      }
    val scaledExtraEnergy = ((state.extraEnergyCost * finalMinutes) / 90.0).roundToInt().coerceAtLeast(0)
    val energyRefund = (state.baseEnergyCost - scaledBaseCost).coerceAtLeast(0)

    return state.copy(
      phase = MatchPhase.FINISHED,
      displayMinute = 90,
      teamGoals = teamGoals,
      oppGoals = oppGoals,
      halfTimeAnnounced = halfTimeAnnounced,
      rating = rating,
      commentaryLog = logs,
      attributeGains = updatedGains,
      finished = true,
      wonByShootout = shootoutWin,
      injuredDuringMatch = rolledInjury,
      majorLossDuringMatch = majorLossAttr,
      scheduledBgGoals = updatedBg,
      teamScorers = teamScorers,
      teamAssisters = teamAssisters,
      oppScorers = oppScorers,
      oppAssisters = oppAssisters,
      minutesPlayed = finalMinutes,
      extraEnergyCost = scaledExtraEnergy,
      energyRefund = energyRefund,
    )
  }

  private fun recalculateRatingsOnState(state: ActiveMatchState): ActiveMatchState {
    if (state.teamLineup.isEmpty() && state.oppLineup.isEmpty()) return state
    val tRatings = if (state.teamLineup.isNotEmpty()) MatchStrengthEngine.teamRatings(state.teamLineup) else null
    val oRatings = if (state.oppLineup.isNotEmpty()) MatchStrengthEngine.teamRatings(state.oppLineup) else null
    return state.copy(
      teamAttack = tRatings?.attack ?: state.teamAttack,
      teamDefence = tRatings?.defence ?: state.teamDefence,
      teamDefQuality = tRatings?.defenderQuality ?: state.teamDefQuality,
      teamGkQuality = tRatings?.gkQuality ?: state.teamGkQuality,
      oppAttack = oRatings?.attack ?: state.oppAttack,
      oppDefence = oRatings?.defence ?: state.oppDefence,
      oppDefQuality = oRatings?.defenderQuality ?: state.oppDefQuality,
      oppGkQuality = oRatings?.gkQuality ?: state.oppGkQuality,
    )
  }

  private fun syncUserSubInLineup(
    lineup: List<MatchLineupPlayer>,
    cameOn: Boolean,
    injured: Boolean,
    redCarded: Boolean,
  ): List<MatchLineupPlayer> {
    if (lineup.isEmpty()) return lineup
    val userIdx = lineup.indexOfFirst { it.isUser }
    if (userIdx < 0) return lineup
    val user = lineup[userIdx]
    val mutable = lineup.toMutableList()
    if (!cameOn) {
      mutable[userIdx] = user.copy(onPitch = false, subbedOff = !redCarded, injured = injured, redCarded = redCarded)
      if (!redCarded) {
        // Bring on best non-user bench player into user's vacated slot
        val subIdx =
          mutable.indices.filter { idx ->
            val p = mutable[idx]
            !p.isUser && !p.onPitch && p.isBench && !p.subbedOff && !p.injured && !p.redCarded &&
              (user.slotPosition.isGoalkeeper == p.position.isGoalkeeper)
          }.maxByOrNull { mutable[it].attackScore + mutable[it].defenceScore }
        if (subIdx != null) {
          val replacement = mutable[subIdx]
          mutable[subIdx] = replacement.copy(onPitch = true, isBench = false, slotPosition = user.slotPosition)
        }
      }
    } else {
      mutable[userIdx] = user.copy(onPitch = true, isBench = false, injured = false, redCarded = false)
      // Sub off weakest non-user outfield teammate so active players stays 11
      val activeCount = mutable.count { it.onPitch && !it.redCarded && !it.injured }
      if (activeCount > 11) {
        val outIdx =
          mutable.indices.filter { idx ->
            val p = mutable[idx]
            !p.isUser && p.onPitch && !p.redCarded && !p.injured && (user.slotPosition.isGoalkeeper == p.position.isGoalkeeper)
          }.minByOrNull { mutable[it].attackScore + mutable[it].defenceScore }
        if (outIdx != null) {
          mutable[outIdx] = mutable[outIdx].copy(onPitch = false, subbedOff = true)
        }
      }
    }
    return mutable
  }

  private fun advanceLiveStrengthMinutes(
    initialState: ActiveMatchState,
    fromExclusive: Int,
    toInclusive: Int,
  ): ActiveMatchState {
    if (toInclusive <= fromExclusive) return initialState
    var teamLineup = initialState.teamLineup
    var oppLineup = initialState.oppLineup
    var teamGoals = initialState.teamGoals
    var oppGoals = initialState.oppGoals
    val logs = initialState.commentaryLog.toMutableList()
    val teamScorers = initialState.teamScorers.toMutableList()
    val teamAssisters = initialState.teamAssisters.toMutableList()
    val oppScorers = initialState.oppScorers.toMutableList()
    val oppAssisters = initialState.oppAssisters.toMutableList()
    var teamSubsUsed = initialState.teamSubsUsed
    var oppSubsUsed = initialState.oppSubsUsed

    var tRatings = MatchStrengthEngine.teamRatings(teamLineup)
    var oRatings = MatchStrengthEngine.teamRatings(oppLineup)

    for (m in (fromExclusive + 1)..toInclusive.coerceAtMost(90)) {
      if (m == 45) continue
      val mRng = Random(initialState.seed xor (m.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor 0x4C495645L)

      // 1. Evaluate AI substitutions & rare injuries for both sides (recalculating ratings immediately after each!)
      if (m in 15..85) {
        val teamInjuryRoll = mRng.nextDouble() < 0.0018
        if (teamInjuryRoll && (initialState.rollingSubsAllowed || teamSubsUsed < initialState.maxTeamSubs)) {
          val (nextL, desc) = MatchStrengthEngine.executeAiSubstitution(teamLineup, isInjury = true, rng = mRng)
          if (desc != null) {
            teamLineup = nextL
            teamSubsUsed++
            logs.add(MatchLogEntry(m, "Sub (${initialState.teamName}): $desc."))
            tRatings = MatchStrengthEngine.teamRatings(teamLineup)
          }
        }
        val oppInjuryRoll = mRng.nextDouble() < 0.0018
        if (oppInjuryRoll && (initialState.rollingSubsAllowed || oppSubsUsed < initialState.maxTeamSubs)) {
          val (nextO, desc) = MatchStrengthEngine.executeAiSubstitution(oppLineup, isInjury = true, rng = mRng)
          if (desc != null) {
            oppLineup = nextO
            oppSubsUsed++
            logs.add(MatchLogEntry(m, "Sub (${initialState.opponentName}): $desc."))
            oRatings = MatchStrengthEngine.teamRatings(oppLineup)
          }
        }
      }

      if (m in listOf(58, 66, 74, 82)) {
        if (initialState.rollingSubsAllowed || teamSubsUsed < initialState.maxTeamSubs) {
          val (nextL, desc) = MatchStrengthEngine.executeAiSubstitution(teamLineup, isInjury = false, rng = mRng)
          if (desc != null) {
            teamLineup = nextL
            teamSubsUsed++
            logs.add(MatchLogEntry(m, "Sub (${initialState.teamName}): $desc."))
            tRatings = MatchStrengthEngine.teamRatings(teamLineup)
          }
        }
      }
      if (m in listOf(57, 65, 73, 81)) {
        if (initialState.rollingSubsAllowed || oppSubsUsed < initialState.maxTeamSubs) {
          val (nextO, desc) = MatchStrengthEngine.executeAiSubstitution(oppLineup, isInjury = false, rng = mRng)
          if (desc != null) {
            oppLineup = nextO
            oppSubsUsed++
            logs.add(MatchLogEntry(m, "Sub (${initialState.opponentName}): $desc."))
            oRatings = MatchStrengthEngine.teamRatings(oppLineup)
          }
        }
      }

      // 2. Compute minute expected goals & chances from current active 11 on pitch
      val activeTeam = teamLineup.filter { it.onPitch && !it.redCarded && !it.injured }
      val activeOpp = oppLineup.filter { it.onPitch && !it.redCarded && !it.injured }
      val userActiveShare =
        if (initialState.onPitch && activeTeam.any { it.isUser } && initialState.schedule.isNotEmpty()) {
          val totalW = activeTeam.filter { it.slotPosition != com.example.domain.model.Position.GK }.sumOf { it.involvementWeight }.coerceAtLeast(1.0)
          val userW = activeTeam.firstOrNull { it.isUser }?.involvementWeight ?: 0.0
          (userW / totalW).coerceIn(0.0, 0.35)
        } else {
          0.0
        }

      val teamMinuteXg =
        MatchStrengthEngine.computeTeamXg(
          teamAttack = tRatings.attack,
          oppDefence = oRatings.defence,
          isHome = initialState.isHomeMatch,
          formModifier = initialState.teamFormMod,
          isTired = initialState.teamTired,
        ) / 89.0 * (1.0 - userActiveShare)

      val oppMinuteXg =
        MatchStrengthEngine.computeTeamXg(
          teamAttack = oRatings.attack,
          oppDefence = tRatings.defence,
          isHome = initialState.isHomeMatch?.let { !it },
          formModifier = initialState.oppFormMod,
          isTired = initialState.oppTired,
        ) / 89.0

      val teamChances = MatchStrengthEngine.drawPoisson(teamMinuteXg / MatchStrengthEngine.XG_PER_CHANCE, mRng)
      repeat(teamChances) {
        val attacker = MatchStrengthEngine.pickChanceAttacker(activeTeam, mRng, excludeUser = initialState.onPitch) ?: return@repeat
        val defender = MatchStrengthEngine.pickDefenderForChance(activeOpp, mRng)
        val defScore = defender?.defenceScore ?: oRatings.defenderQuality
        val conv = MatchStrengthEngine.chanceConversionRate(attacker.attackScore, defScore, oRatings.gkQuality, initialState.keeperBaseline)
        if (mRng.nextDouble() < conv) {
          teamGoals += 1
          teamScorers.add(attacker.name)
          val assister = MatchStrengthEngine.pickAssister(activeTeam, attacker.id, mRng, excludeUser = initialState.onPitch)
          if (assister != null) teamAssisters.add(assister.name)
          logs.add(MatchLogEntry(m, formatTeamGoalLog(attacker.name, assister?.name)))
        }
      }

      val oppChances = MatchStrengthEngine.drawPoisson(oppMinuteXg / MatchStrengthEngine.XG_PER_CHANCE, mRng)
      repeat(oppChances) {
        val attacker = MatchStrengthEngine.pickChanceAttacker(activeOpp, mRng, excludeUser = false) ?: return@repeat
        val defender = MatchStrengthEngine.pickDefenderForChance(activeTeam, mRng)
        val defScore = defender?.defenceScore ?: tRatings.defenderQuality
        val conv = MatchStrengthEngine.chanceConversionRate(attacker.attackScore, defScore, tRatings.gkQuality, initialState.keeperBaseline)
        if (mRng.nextDouble() < conv) {
          oppGoals += 1
          oppScorers.add(attacker.name)
          val assister = MatchStrengthEngine.pickAssister(activeOpp, attacker.id, mRng)
          if (assister != null) oppAssisters.add(assister.name)
          logs.add(MatchLogEntry(m, formatOppGoalLog(initialState.opponentName, attacker.name, assister?.name)))
        }
      }
    }

    return initialState.copy(
      displayMinute = toInclusive.coerceAtMost(90),
      teamGoals = teamGoals,
      oppGoals = oppGoals,
      commentaryLog = logs,
      teamScorers = teamScorers,
      teamAssisters = teamAssisters,
      oppScorers = oppScorers,
      oppAssisters = oppAssisters,
      teamLineup = teamLineup,
      oppLineup = oppLineup,
      teamSubsUsed = teamSubsUsed,
      oppSubsUsed = oppSubsUsed,
      teamAttack = tRatings.attack,
      teamDefence = tRatings.defence,
      teamDefQuality = tRatings.defenderQuality,
      teamGkQuality = tRatings.gkQuality,
      oppAttack = oRatings.attack,
      oppDefence = oRatings.defence,
      oppDefQuality = oRatings.defenderQuality,
      oppGkQuality = oRatings.gkQuality,
    )
  }

  private data class PreRolledInjury(
    val minute: Int,
    val injury: Injury,
    val majorLossAttr: AttributeKey?,
  )

  private fun preRolledInjury(state: ActiveMatchState, player: Player): PreRolledInjury? {
    val injuryRng = Random(state.seed xor 0x3C6EF372FE94F82BUL.toLong())
    val riskIntensity =
      when (state.context) {
        MatchContextType.STREET_MATCH,
        MatchContextType.LEAGUE_MATCH,
        MatchContextType.PRO_LEAGUE_MATCH,
        MatchContextType.TRIAL_MATCH -> TrainingIntensity.NORMAL
        MatchContextType.TOURNAMENT_MATCH -> state.dayMode?.riskIntensity ?: TrainingIntensity.NORMAL
      }
    val hasIronJoints = hasSkillEffect(player, MonthSimulator.EFFECT_FEWER_INJURIES)
    val hasQuickHealer = hasSkillEffect(player, MonthSimulator.EFFECT_SHORTER_INJURIES)
    val chance =
      MonthSimulator.computeInjuryChance(
        baseChance = riskIntensity.baseInjuryChance,
        energyBand = state.energyBandAtStart,
        hasIronJoints = hasIronJoints,
      )
    if (injuryRng.nextDouble() >= chance) return null
    val injury = rollInjury(hasQuickHealer, injuryRng)
    val majorLossAttr =
      if (injury.severity == InjurySeverity.MAJOR) {
        val eligible =
          MonthSimulator.PHYSICAL_ATTRIBUTES.filter { key ->
            (player.attributes.valueOf(key)?.value ?: 1) > 1
          }
        if (eligible.isNotEmpty()) eligible[injuryRng.nextInt(eligible.size)] else null
      } else {
        null
      }
    val minute = injuryRng.nextInt(12, 86).let { if (it == 45) 46 else it }
    return PreRolledInjury(minute = minute, injury = injury, majorLossAttr = majorLossAttr)
  }

  /**
   * Prompt 6 rules 1, 3, and 4: determines whether the player should be subbed off right now.
   */
  private fun evaluateSubOffReason(
    state: ActiveMatchState,
    minute: Int,
    lastMomentCostlyMistake: Boolean,
    rng: Random,
  ): String? {
    if (!state.rollingSubsAllowed && state.teamSubsUsed >= state.maxTeamSubs) return null
    val diff = state.teamGoals - state.oppGoals
    val estEnergy = (state.energyAtStart - (state.minutesPlayed * 0.25)).roundToInt()

    // Rule 3: Great performance or high coach trust makes being taken off much less likely.
    val perfProtection =
      when {
        state.rating >= 8.2 -> 0.10
        state.rating >= 7.5 -> 0.20
        else -> 1.0
      }
    val trustProtection =
      when {
        state.coachTrustAtStart >= 85 -> 0.30
        state.coachTrustAtStart >= 75 -> 0.45
        else -> 1.0
      }
    val protection = perfProtection * trustProtection

    // Rule 1 candidate triggers with base probability per check window:
    val candidates = mutableListOf<Pair<Double, String>>()
    if (lastMomentCostlyMistake) {
      candidates.add((0.35 * protection) to "costly mistake")
    }
    if (minute >= 60 && estEnergy < 40) {
      val fatigueBase = if (estEnergy < 25) 0.45 else 0.25
      candidates.add((fatigueBase * protection) to "low energy")
    }
    if (minute >= 45 && state.rating < 5.5) {
      val poorBase = if (state.rating < 5.0) 0.45 else 0.25
      candidates.add((poorBase * protection) to "poor performance")
    }
    if (minute >= 60 && diff >= 3) {
      candidates.add((0.28 * perfProtection.coerceAtLeast(0.5)) to "rested with the game won")
    }
    if (minute >= 65 && state.bigMatchNext && diff >= 1) {
      candidates.add((0.30 * perfProtection.coerceAtLeast(0.5)) to "saved for the next big match")
    }
    if (minute >= 60 && diff in -2..-1) {
      candidates.add((0.18 * protection) to "tactical change chasing a goal")
    }
    if (minute >= 70 && diff == 1) {
      candidates.add((0.15 * protection) to "tactical change to protect the lead")
    }

    for ((prob, reason) in candidates) {
      if (rng.nextDouble() < prob.coerceIn(0.0, 0.95)) return reason
    }
    return null
  }

  /**
   * Prompt 6 rules 2 and 4: determines whether the player should come on from the bench.
   */
  private fun evaluateSubOnReason(
    state: ActiveMatchState,
    minute: Int,
    rng: Random,
  ): String? {
    if (!state.rollingSubsAllowed && state.hasBeenSubbedOff) return null
    if (state.teamSubsUsed >= state.maxTeamSubs) return null
    if (state.hasBeenSubbedOff && state.rollingSubsAllowed) {
      val lastOut = state.subEvents.lastOrNull { !it.cameOn }?.minute ?: return null
      if (minute - lastOut < 10) return null
    }
    val diff = state.teamGoals - state.oppGoals

    val candidates = mutableListOf<Pair<Double, String>>()
    if (minute >= 20) {
      candidates.add(0.04 to "teammate injured")
    }
    if (minute >= 45) {
      candidates.add(0.10 to "teammate playing poorly")
    }
    if (minute >= 55 && diff < 0) {
      candidates.add(0.28 to "team chasing a goal")
    }
    if (minute >= 60) {
      candidates.add(0.22 to "replacing a tired teammate")
    }
    if (minute >= 65 && diff >= 3) {
      candidates.add(0.30 to "game is safe")
    }
    if (minute >= 70 && diff == 1) {
      candidates.add(0.22 to "protecting the lead")
    }
    for ((prob, reason) in candidates) {
      if (rng.nextDouble() < prob) return reason
    }
    return null
  }

  private fun effectiveTeammates(
    squad: List<RivalPlayer>,
    player: Player,
    teamStrength: Int,
    seed: Long,
  ): List<RivalPlayer> {
    val fromSquad =
      squad.filterNot {
        it.isUser || (player.name.isNotBlank() && it.name.equals(player.name, ignoreCase = true))
      }
    if (fromSquad.isNotEmpty()) return fromSquad
    return LeagueAndRivalsEngine
      .generateRivalSquad(
        teamId = "team",
        teamLevel = teamStrength,
        age = player.age,
        seed = seed xor 0x51A0D1L,
        excludeUserPosition = player.position,
        userPlayer = player,
      ).filterNot {
        it.isUser || (player.name.isNotBlank() && it.name.equals(player.name, ignoreCase = true))
      }
  }

  private fun effectiveOpponents(
    opponentSquad: List<RivalPlayer>,
    oppStrength: Int,
    age: Int,
    seed: Long,
  ): List<RivalPlayer> {
    if (opponentSquad.isNotEmpty()) return opponentSquad
    return LeagueAndRivalsEngine.generateRivalSquad(
      teamId = "opp",
      teamLevel = oppStrength,
      age = age,
      seed = seed xor 0x0FF51A0L,
    )
  }

  private fun pickGoalAndAssist(
    pool: List<RivalPlayer>,
    rng: Random,
  ): Pair<RivalPlayer?, RivalPlayer?> {
    if (pool.isEmpty()) return null to null
    val scorer = LeagueAndRivalsEngine.pickWeighted(pool, LeagueAndRivalsEngine::goalWeight, rng)
    val assister =
      if (pool.size > 1 && rng.nextDouble() < 0.78) {
        val assistPool = pool.filterNot { it.id == scorer.id }
        LeagueAndRivalsEngine.pickWeighted(assistPool, LeagueAndRivalsEngine::assistWeight, rng)
      } else {
        null
      }
    return scorer to assister
  }

  private fun formatTeamGoalLog(scorerName: String?, assisterName: String?): String =
    when {
      scorerName != null && assisterName != null -> "GOAL! $scorerName scores! (Assist: $assisterName)"
      scorerName != null -> "GOAL! $scorerName scores!"
      else -> commentary.goalFor
    }

  private fun formatOppGoalLog(opponentName: String, scorerName: String?, assisterName: String?): String =
    when {
      scorerName != null && assisterName != null -> "GOAL ($opponentName)! $scorerName scores! (Assist: $assisterName)"
      scorerName != null -> "GOAL ($opponentName)! $scorerName scores!"
      else -> commentary.goalAgainst
    }

  private fun applyBackgroundGoals(
    teamGoals: Int,
    oppGoals: Int,
    addFor: Int,
    addAgainst: Int,
    minute: Int,
    logs: MutableList<MatchLogEntry>,
  ): Pair<Int, Int> {
    var tf = teamGoals
    var ta = oppGoals
    repeat(addFor) {
      tf += 1
      logs.add(MatchLogEntry(minute, commentary.goalFor))
    }
    repeat(addAgainst) {
      ta += 1
      logs.add(MatchLogEntry(minute, commentary.goalAgainst))
    }
    return tf to ta
  }

  private fun buildMomentSchedule(
    group: MomentGroup,
    targetCount: Int,
    isFinal: Boolean,
    rng: Random,
  ): List<ScheduledMatchMoment> {
    if (targetCount <= 0) return emptyList()
    val smallPool = moments.filter { it.group == group && it.size == MomentSize.S }.toMutableList()
    val bigPool = moments.filter { it.group == group && it.size == MomentSize.B }.toMutableList()
    smallPool.shuffle(rng)
    bigPool.shuffle(rng)
    val bigChance =
      if (randomMoments && group == MomentGroup.ATT) FORWARD_BIG_CHANCE else if (isFinal) 0.30 else 0.15

    val picked = mutableListOf<Pair<MatchMoment, Boolean>>()
    repeat(targetCount) {
      val wantBig = rng.nextDouble() < bigChance
      val chosen =
        when {
          randomMoments -> {
            val used = picked.mapNotNullTo(mutableSetOf()) { MomentGenerator.sceneOf(it.first.id) }
            getMomentById(MomentGenerator.opening(group, wantBig, rng, used))!! to wantBig
          }
          wantBig && bigPool.isNotEmpty() -> bigPool.removeAt(bigPool.lastIndex) to true
          smallPool.isNotEmpty() -> smallPool.removeAt(smallPool.lastIndex) to false
          bigPool.isNotEmpty() -> bigPool.removeAt(bigPool.lastIndex) to true
          else -> null // List exhausted: stop adding, never repeat.
        }
      if (chosen != null) picked.add(chosen) else return@repeat
    }

    val total = picked.size
    if (total == 0) return emptyList()
    val minutes =
      List(total) { idx ->
        val slotStart = 4 + (84 * idx) / total
        val slotEnd = 4 + (84 * (idx + 1)) / total
        val rawMin = if (slotEnd > slotStart) rng.nextInt(slotStart, slotEnd) else slotStart
        val safeMin = if (rawMin == 45) 44 else rawMin
        safeMin.coerceIn(1, 89)
      }.sorted()

    return picked.mapIndexed { idx, (moment, isBig) ->
      ScheduledMatchMoment(
        momentId = moment.id,
        minute = minutes[idx],
        isBig = isBig,
      )
    }
  }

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

  private fun hasSkillEffect(player: Player, effectId: String): Boolean =
    player.specialSkills.any { skillById[it]?.effectId == effectId }

  companion object {
    const val EFFECT_BIG_GAME: String = "better_in_finals"
    const val CHAIN_CHANCE: Double = 0.30
    const val MIN_STARTER_MOMENTS: Int = 3
    const val MAX_SENIOR_SUBS: Int = 5
    const val SUB_CHECK_INTERVAL: Int = 5
    const val BASE_ATTACKING_MOMENTS: Double = 8.0
    const val TEAM_GOAL_POINTS: Double = 0.1
    const val RED_CARD_POINTS: Double = -1.5
    const val RED_CARD_CHANCE: Double = 0.03

    fun computeMinutesPlayed(
      isStarterRole: Boolean,
      subEvents: List<SubEvent>,
      fallbackMinutes: Int = 0,
    ): Int {
      if (subEvents.isEmpty()) {
        return if (isStarterRole) 90 else 0
      }
      var onField = isStarterRole
      var lastOnMinute = if (isStarterRole) 0 else -1
      var total = 0
      for (ev in subEvents.sortedBy { it.minute }) {
        val min = ev.minute.coerceIn(0, 90)
        if (ev.cameOn && !onField) {
          onField = true
          lastOnMinute = min
        } else if (!ev.cameOn && onField) {
          if (lastOnMinute >= 0) total += (min - lastOnMinute).coerceAtLeast(0)
          onField = false
          lastOnMinute = -1
        }
      }
      if (onField && lastOnMinute >= 0) {
        total += (90 - lastOnMinute).coerceAtLeast(0)
      }
      return total.coerceIn(0, 90)
    }

    /** M = B × A × D × S. Club strength (1–25) is read as a rating out of 100. */
    fun attackingMoments(teamStrength: Int, opponentStrength: Int, situation: MatchSituation): Int {
      val attack = 0.85 + ratingOutOf100(teamStrength) / 100.0 * 0.4
      val defence = 1.25 - ratingOutOf100(opponentStrength) / 100.0 * 0.5
      return (BASE_ATTACKING_MOMENTS * attack * defence * situation.multiplier).roundToInt()
    }

    private fun ratingOutOf100(strength: Int): Int = (strength * 4).coerceIn(0, 100)

    /**
     * Rating change for one decision. An easy success is worth little and failing it costs more;
     * pulling off something hard is worth more, so safe choices can't be farmed.
     */
    fun momentRatingDelta(isBig: Boolean, succeeded: Boolean, successPercent: Int): Double {
      val base = if (isBig) 1.0 else 0.3
      return if (succeeded) {
        // Big moments decide goals, so even an easy one keeps some value.
        base * ((100 - successPercent) / 50.0).coerceIn(if (isBig) 0.6 else 0.3, 1.4)
      } else {
        -base * (successPercent / 70.0).coerceIn(0.6, 1.3)
      }
    }
    const val TIRED_PENALTY: Int = 10
    const val FORWARD_BIG_CHANCE: Double = 0.35
    const val POTM_RATING_THRESHOLD: Double = 8.0
    const val GOAL_FATIGUE_PER_GOAL: Int = 8
    const val GOAL_FATIGUE_MAX: Int = 20
    const val TIGHTLY_MARKED_MOD: Int = 6

    val LEGACY_SHOT_ATTRIBUTES: Set<AttributeKey> = setOf(
      AttributeKey.SHOOTING,
      AttributeKey.HEADING,
      AttributeKey.PENALTIES,
      AttributeKey.FREE_KICKS,
    )

    val LEGACY_SHOT_LABELS: Set<String> = setOf(
      "Chip him",
      "Near post",
    )

    val LEGACY_PASS_ATTRIBUTES: Set<AttributeKey> = setOf(
      AttributeKey.PASSING,
      AttributeKey.CROSSING,
      AttributeKey.VISION,
    )

    val REGIONAL_OPPONENTS: List<String> = listOf(
      "Northside XI",
      "Eastside XI",
      "Southside XI",
      "Westside XI",
    )

    val ASSIST_BIG_CHOICE_LABELS: Set<String> = setOf(
      "Square it",
      "Thread it",
      "Pull back",
      "Whip it",
    )

    val ATTACKING_CHAIN_GROUPS: Set<MomentGroup> = setOf(
      MomentGroup.ATT,
      MomentGroup.WIDE,
      MomentGroup.MID,
    )

    val DEFENDING_TACKLING_MOMENT_IDS: Set<String> = setOf(
      "att_s_3",
      "def_s_1",
      "def_s_2",
      "def_s_3",
      "def_s_4",
      "def_s_5",
      "def_s_6",
      "def_b_1",
      "def_b_2",
      "def_b_3",
      "mid_s_3",
      "mid_s_4",
      "wide_s_4",
    )

    val GK_SAVE_MOMENT_IDS: Set<String> = setOf(
      "gk_s_2",
      "gk_s_7",
      "gk_b_1",
      "gk_b_2",
      "gk_b_3",
    )

    val FEED_EVEN: List<String> = listOf(
      "A scrappy spell in midfield.",
      "Both sides probing.",
      "A throw-in deep in their half.",
      "The tempo drops.",
      "Bodies flying into tackles.",
      "The crowd wants more.",
    )

    val FEED_TEAM_ON_TOP: List<String> = listOf(
      "Your side keeps the ball well.",
      "Wave after wave of attacks.",
      "A corner comes to nothing.",
      "Their keeper is busy.",
    )

    val FEED_UNDER_PRESSURE: List<String> = listOf(
      "They pin your side back.",
      "A shot flies just wide.",
      "Your defence holds, just.",
      "Your keeper shouts for help.",
    )

    fun opponentStrengthLabel(
      teamStrength: Int,
      opponentStrength: Int,
    ): OpponentStrengthLabel {
      val diff = opponentStrength - teamStrength
      return when {
        abs(diff) <= 1 -> OpponentStrengthLabel.EVEN
        diff > 1 -> OpponentStrengthLabel.STRONGER
        else -> OpponentStrengthLabel.WEAKER
      }
    }

    fun contextLineFor(
      state: ActiveMatchState,
      minute: Int,
    ): String? =
      when {
        state.isFinal -> "A final. Everyone is watching."
        minute >= 75 && state.teamGoals < state.oppGoals -> "Your side needs you."
        minute >= 75 && state.teamGoals == state.oppGoals -> "All level, time running out."
        minute >= 75 && (state.teamGoals - state.oppGoals) == 1 -> "Hold your nerve."
        else -> null
      }

    fun pickFeedLine(
      teamGoals: Int,
      oppGoals: Int,
      teamStrength: Int,
      opponentStrength: Int,
      usedLines: List<String>,
      rng: Random,
    ): String? {
      val primaryPool =
        when {
          teamGoals > oppGoals || (teamGoals == oppGoals && teamStrength - opponentStrength > 1) -> FEED_TEAM_ON_TOP
          teamGoals < oppGoals || (teamGoals == oppGoals && opponentStrength - teamStrength > 1) -> FEED_UNDER_PRESSURE
          else -> FEED_EVEN
        }
      val primaryUnused = primaryPool.filterNot { it in usedLines }
      if (primaryUnused.isNotEmpty()) {
        return primaryUnused[rng.nextInt(primaryUnused.size)]
      }
      val evenUnused = FEED_EVEN.filterNot { it in usedLines }
      if (evenUnused.isNotEmpty()) {
        return evenUnused[rng.nextInt(evenUnused.size)]
      }
      val allUnused = (FEED_EVEN + FEED_TEAM_ON_TOP + FEED_UNDER_PRESSURE).filterNot { it in usedLines }
      if (allUnused.isNotEmpty()) {
        return allUnused[rng.nextInt(allUnused.size)]
      }
      return null
    }

    fun computeExpectedMomentCount(
      group: MomentGroup,
      positioning: Int,
      anticipation: Int,
      workRate: Int,
      teamStrength: Int,
      opponentStrength: Int,
      form: FormLevel,
      energyBand: EnergyBand,
    ): Double {
      val avgMental = (positioning + anticipation + workRate) / 3.0
      val rawDiff = if (group.isDefensive) opponentStrength - teamStrength else teamStrength - opponentStrength
      val teamFactor = (1.0 + 0.05 * rawDiff).coerceIn(0.6, 1.4)
      val energyMult = if (energyBand == EnergyBand.RED) 0.6 else 1.0
      return 6.0 *
        group.positionFactor *
        (0.5 + avgMental / 25.0) *
        teamFactor *
        form.countMultiplier *
        energyMult
    }

    /**
     * Knuth Poisson draw: natural unbounded integer count centered on [lambda].
     */
    fun drawPoisson(lambda: Double, rng: Random): Int {
      if (lambda <= 0.0) return 0
      val limit = exp(-lambda)
      var k = 0
      var p = 1.0
      do {
        k += 1
        p *= rng.nextDouble()
      } while (p > limit && k < 100)
      return (k - 1).coerceAtLeast(0)
    }

    fun isMatchWon(state: ActiveMatchState): Boolean =
      when {
        state.teamGoals > state.oppGoals -> true
        state.teamGoals < state.oppGoals -> false
        else -> state.wonByShootout == true
      }
  }
}
