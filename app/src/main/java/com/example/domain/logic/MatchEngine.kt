package com.example.domain.logic

import com.example.domain.model.ActiveMatchState
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.ChoiceRisk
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
  ): ActiveMatchState {
    val rng = Random(seed)
    val metaRng = Random(seed xor 0x4E414D45L)
    val group = MomentGroup.fromPosition(player.position)
    val baseStrength = 3.0 + (player.age - 12) * 1.2
    val teamStrength = (teamStrengthOverride ?: (baseStrength + rng.nextInt(-2, 3)).roundToInt()).coerceIn(1, 25)
    val oppStrength = (opponentStrengthOverride ?: (baseStrength + rng.nextInt(-2, 3)).roundToInt()).coerceIn(1, 25)
    val energyBand = EnergyBand.fromEnergy(player.energy)

    val resolvedTeamName =
      teamName?.takeIf { it.isNotBlank() }
        ?: if (player.hometown.isNotBlank()) "${player.hometown} Street XI" else "Street XI"
    val resolvedOpponentName =
      opponentName?.takeIf { it.isNotBlank() }
        ?: REGIONAL_OPPONENTS[metaRng.nextInt(REGIONAL_OPPONENTS.size)]
    val resolvedCompetition = competitionName.ifBlank { title }

    val resolvedAgeGroup = ageGroup ?: AgeGroup.forAge(player.age)
    val rollingSubsAllowed =
      resolvedAgeGroup == AgeGroup.U13 || resolvedAgeGroup == AgeGroup.U15 || resolvedAgeGroup == AgeGroup.U16
    val maxTeamSubs = if (rollingSubsAllowed) 99 else MAX_SENIOR_SUBS

    // Rule 7: Never cap cameo moments to 1-2. Draw random moments across the full match;
    // moments only fire while onPitch == true, so cameos naturally get random moments scaled by minutes played.
    val drawnCount =
      if (randomMoments && !group.isDefensive) {
        val moments = attackingMoments(teamStrength, oppStrength, MatchSituation.KICK_OFF)
        if (energyBand == EnergyBand.RED) (moments * 0.6).roundToInt().coerceAtLeast(1) else moments
      } else {
        val expectedMoments =
          computeExpectedMomentCount(
            group = group,
            positioning = player.attributes.defending.positioning.value,
            anticipation = player.attributes.defending.anticipation.value,
            workRate = player.attributes.mentality.workRate.value,
            teamStrength = teamStrength,
            opponentStrength = oppStrength,
            form = form,
            energyBand = energyBand,
          )
        val drawn = drawPoisson(expectedMoments, rng)
        if (randomMoments && energyBand != EnergyBand.RED) drawn.coerceAtLeast(MIN_STARTER_MOMENTS) else drawn
      }
    val schedule = buildMomentSchedule(group = group, targetCount = drawnCount, isFinal = isFinal, rng = rng)

    // Background goals: average 1.2 +/- 0.15 per strength point difference, min 0.2.
    val diff = teamStrength - oppStrength
    val ownGoalShare = 1.0
    val totalBgFor = drawPoisson(max(0.2, 1.2 + 0.15 * diff) * ownGoalShare, rng)
    val totalBgAgainst = drawPoisson(max(0.2, 1.2 - 0.15 * diff), rng)
    val bgForHalf = if (totalBgFor > 0) rng.nextInt(0, totalBgFor + 1) else 0
    val bgAgainstHalf = if (totalBgAgainst > 0) rng.nextInt(0, totalBgAgainst + 1) else 0
    val bgForFull = totalBgFor - bgForHalf
    val bgAgainstFull = totalBgAgainst - bgAgainstHalf

    val effectiveSquad =
      if (squad.isNotEmpty()) {
        squad
      } else {
        LeagueAndRivalsEngine.generateRivalSquad(
          teamId = "team",
          teamLevel = teamStrength,
          age = player.age,
          seed = seed xor 0x51A0D1L,
          excludeUserPosition = player.position,
          userPlayer = player,
        )
      }
    val effectiveOppSquad =
      effectiveOpponents(opponentSquad, oppStrength, player.age, seed)
    val teammates = effectiveTeammates(effectiveSquad, player, teamStrength, seed)

    fun scheduleTeamBgGoal(minute: Int): ScheduledBgGoal {
      val (scorer, assister) = pickGoalAndAssist(teammates, metaRng)
      return ScheduledBgGoal(
        minute = minute,
        isFor = true,
        scorerName = scorer?.name,
        assisterName = assister?.name,
      )
    }

    fun scheduleOppBgGoal(minute: Int): ScheduledBgGoal {
      val (scorer, assister) = pickGoalAndAssist(effectiveOppSquad, metaRng)
      return ScheduledBgGoal(
        minute = minute,
        isFor = false,
        scorerName = scorer?.name,
        assisterName = assister?.name,
      )
    }

    val scheduledBgGoals =
      buildList {
        repeat(bgForHalf) { add(scheduleTeamBgGoal(metaRng.nextInt(4, 45))) }
        repeat(bgAgainstHalf) { add(scheduleOppBgGoal(metaRng.nextInt(4, 45))) }
        repeat(bgForFull) { add(scheduleTeamBgGoal(metaRng.nextInt(46, 89))) }
        repeat(bgAgainstFull) { add(scheduleOppBgGoal(metaRng.nextInt(46, 89))) }
      }.sortedBy { it.minute }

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
      bgGoalsForAtHalf = bgForHalf,
      bgGoalsAgainstAtHalf = bgAgainstHalf,
      bgGoalsForAtFull = bgForFull,
      bgGoalsAgainstAtFull = bgAgainstFull,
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
      scheduledBgGoals = scheduledBgGoals,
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
    val logs = state.commentaryLog.toMutableList()
    var teamGoals = state.teamGoals
    var oppGoals = state.oppGoals
    val teamScorers = state.teamScorers.toMutableList()
    val teamAssisters = state.teamAssisters.toMutableList()
    val oppScorers = state.oppScorers.toMutableList()
    val oppAssisters = state.oppAssisters.toMutableList()
    val updatedBg = state.scheduledBgGoals.toMutableList()

    // Apply scheduled background goals up to nextMinute (do not leak 2nd-half goals before HT).
    val bgCutoff = if (!state.halfTimeAnnounced && nextMinute >= 45) 45 else nextMinute
    for (i in updatedBg.indices) {
      val bg = updatedBg[i]
      if (!bg.applied && bg.minute <= bgCutoff) {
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

    // Track minutes played and run substitution / injury checks.
    var onPitch = state.onPitch
    var hasBeenSubbedOff = state.hasBeenSubbedOff
    var teamSubsUsed = state.teamSubsUsed
    var injuredDuringMatch = state.injuredDuringMatch
    var majorLossDuringMatch = state.majorLossDuringMatch
    var lastSubCheckMinute = state.lastSubCheckMinute
    val subEvents = state.subEvents.toMutableList()
    val nextMinutesPlayed = if (onPitch) (state.minutesPlayed + 1).coerceAtMost(90) else state.minutesPlayed

    // Immediate injury sub-off check (Rule 1).
    val preInjury = preRolledInjury(state, player)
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
    } else if (nextMinute in 20..85 && nextMinute != 45 && nextMinute - lastSubCheckMinute >= SUB_CHECK_INTERVAL) {
      lastSubCheckMinute = nextMinute
      val subRng = Random(state.seed xor (nextMinute.toLong() * 0x51B5EEDL) xor 0x50B01L)
      if (onPitch) {
        val reason =
          evaluateSubOffReason(
            state = state.copy(teamGoals = teamGoals, oppGoals = oppGoals, minutesPlayed = nextMinutesPlayed, teamSubsUsed = teamSubsUsed),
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
        }
      } else if (injuredDuringMatch == null) {
        val reason =
          evaluateSubOnReason(
            state = state.copy(
              teamGoals = teamGoals,
              oppGoals = oppGoals,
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
        }
      }
    }

    // Rule 6: Skip scheduled moments that occur while the player is off the pitch.
    var nextIndex = state.currentIndex
    if (!onPitch) {
      while (nextIndex < state.schedule.size && state.schedule[nextIndex].minute <= nextMinute) {
        nextIndex += 1
      }
    }

    // Half time pause at 45' once all first-half moments (< 45) are resolved.
    if (!state.halfTimeAnnounced && nextMinute >= 45 && (!onPitch || nextScheduled == null || nextScheduled.minute > 45)) {
      if (updatedBg.isEmpty()) {
        // Legacy migrated v10 match fallback
        val pair = applyBackgroundGoals(teamGoals, oppGoals, state.bgGoalsForAtHalf, state.bgGoalsAgainstAtHalf, 45, logs)
        teamGoals = pair.first
        oppGoals = pair.second
      }
      logs.add(MatchLogEntry(45, commentary.halfTime))
      return state.copy(
        displayMinute = 45,
        currentIndex = nextIndex,
        halfTimeAnnounced = true,
        phase = MatchPhase.HALF_TIME,
        teamGoals = teamGoals,
        oppGoals = oppGoals,
        commentaryLog = logs,
        scheduledBgGoals = updatedBg,
        teamScorers = teamScorers,
        teamAssisters = teamAssisters,
        oppScorers = oppScorers,
        oppAssisters = oppAssisters,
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
    if (nextMinute >= 90 && (!onPitch || nextIndex >= state.schedule.size)) {
      val preFull =
        state.copy(
          displayMinute = 90,
          currentIndex = nextIndex,
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          commentaryLog = logs,
          scheduledBgGoals = updatedBg,
          teamScorers = teamScorers,
          teamAssisters = teamAssisters,
          oppScorers = oppScorers,
          oppAssisters = oppAssisters,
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
    val activeSched = state.schedule.getOrNull(nextIndex)
    if (onPitch && activeSched != null && activeSched.minute <= nextMinute) {
      return state.copy(
        displayMinute = nextMinute,
        currentIndex = nextIndex,
        teamGoals = teamGoals,
        oppGoals = oppGoals,
        commentaryLog = logs,
        scheduledBgGoals = updatedBg,
        teamScorers = teamScorers,
        teamAssisters = teamAssisters,
        oppScorers = oppScorers,
        oppAssisters = oppAssisters,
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
    var lastFeedMin = state.lastFeedMinute
    var nextInterval = state.nextFeedInterval
    val usedLines = state.usedFeedLines.toMutableList()
    if (nextMinute in 2..88 && nextMinute != 45 && (nextMinute - lastFeedMin) >= nextInterval) {
      val feedRng = Random(state.seed xor (nextMinute.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor 0xFEED1234L)
      val picked =
        pickFeedLine(
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          teamStrength = state.teamStrength,
          opponentStrength = state.opponentStrength,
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

    return state.copy(
      displayMinute = nextMinute,
      currentIndex = nextIndex,
      teamGoals = teamGoals,
      oppGoals = oppGoals,
      commentaryLog = logs,
      scheduledBgGoals = updatedBg,
      teamScorers = teamScorers,
      teamAssisters = teamAssisters,
      oppScorers = oppScorers,
      oppAssisters = oppAssisters,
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

    val raw =
      50 +
        2 * (attrValue - state.opponentStrength) +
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
    val workingState = if (state.phase == MatchPhase.PRE_MATCH) kickOff(state) else state
    val scheduled = workingState.schedule[workingState.currentIndex]
    val moment =
      getMomentById(scheduled.momentId)
        ?: return workingState.copy(currentIndex = workingState.currentIndex + 1)
    val safeChoiceIndex = choiceIndex.coerceIn(0, moment.choices.lastIndex)
    val choice = moment.choices[safeChoiceIndex]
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

    // Trigger half-time commentary + background goals once we cross minute 45 in headless/fast paths.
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
    val costlyMistake = (scheduled.isBig && !succeeded) || roundedDelta <= -0.8 || redCard
    val lastOnMin = subEvents.lastOrNull { it.cameOn }?.minute
    val justCameOn = lastOnMin != null && (scheduled.minute - lastOnMin) < 5
    if (onPitch && !redCard && !justCameOn && costlyMistake && scheduled.minute >= 30) {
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
        if (!workingState.rollingSubsAllowed) {
          while (updatedSchedule.size > workingState.currentIndex + 1) updatedSchedule.removeAt(updatedSchedule.lastIndex)
        }
      }
    }

    val nextState =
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
    state: ActiveMatchState,
    player: Player,
  ): ActiveMatchState {
    val logs = state.commentaryLog.toMutableList()
    var teamGoals = state.teamGoals
    var oppGoals = state.oppGoals
    val teamScorers = state.teamScorers.toMutableList()
    val teamAssisters = state.teamAssisters.toMutableList()
    val oppScorers = state.oppScorers.toMutableList()
    val oppAssisters = state.oppAssisters.toMutableList()
    var halfTimeAnnounced = state.halfTimeAnnounced
    val updatedBg = state.scheduledBgGoals.toMutableList()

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
