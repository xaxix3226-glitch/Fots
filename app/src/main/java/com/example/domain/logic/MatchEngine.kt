package com.example.domain.logic

import com.example.domain.model.ActiveMatchState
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
import com.example.domain.model.ScheduledBgGoal
import com.example.domain.model.ScheduledMatchMoment
import com.example.domain.model.SpecialSkill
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
    cameoMaxMoments: Int? = null,
    scenarioSuccessModifier: Int = 0,
    competitionName: String = title,
    teamName: String? = null,
    opponentName: String? = null,
    teamStrengthOverride: Int? = null,
    opponentStrengthOverride: Int? = null,
    bootsSuccessModifier: Int = 0,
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

    val drawnCount =
      if (cameoMaxMoments != null) {
        cameoMaxMoments.coerceAtLeast(1)
      } else if (randomMoments && !group.isDefensive) {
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
    val ownGoalShare = if (randomMoments && !group.isDefensive) 0.4 else 1.0
    val totalBgFor = drawPoisson(max(0.2, 1.2 + 0.15 * diff) * ownGoalShare, rng)
    val totalBgAgainst = drawPoisson(max(0.2, 1.2 - 0.15 * diff), rng)
    val bgForHalf = if (totalBgFor > 0) rng.nextInt(0, totalBgFor + 1) else 0
    val bgAgainstHalf = if (totalBgAgainst > 0) rng.nextInt(0, totalBgAgainst + 1) else 0
    val bgForFull = totalBgFor - bgForHalf
    val bgAgainstFull = totalBgAgainst - bgAgainstHalf

    val scheduledBgGoals =
      buildList {
        repeat(bgForHalf) { add(ScheduledBgGoal(minute = metaRng.nextInt(4, 45), isFor = true)) }
        repeat(bgAgainstHalf) { add(ScheduledBgGoal(minute = metaRng.nextInt(4, 45), isFor = false)) }
        repeat(bgForFull) { add(ScheduledBgGoal(minute = metaRng.nextInt(46, 89), isFor = true)) }
        repeat(bgAgainstFull) { add(ScheduledBgGoal(minute = metaRng.nextInt(46, 89), isFor = false)) }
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
      commentaryLog = listOf(MatchLogEntry(1, commentary.kickoff)),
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
      isStarterRole = cameoMaxMoments == null,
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
    if (state.finished || state.phase != MatchPhase.LIVE) return null
    val scheduled = state.schedule.getOrNull(state.currentIndex) ?: return null
    if (scheduled.minute > state.displayMinute) return null
    return getMomentById(scheduled.momentId)
  }

  /**
   * Advances the live clock by 1 match minute, applying background goals, live commentary lines
   * every 6-10 minutes (without repeats), pausing at scheduled moments, pausing at half time (45'),
   * and finalizing at full time (90').
   */
  fun tickLiveMinute(
    player: Player,
    state: ActiveMatchState,
  ): ActiveMatchState {
    if (state.finished || state.phase != MatchPhase.LIVE) return state
    val nextScheduled = state.schedule.getOrNull(state.currentIndex)
    if (nextScheduled != null && nextScheduled.minute <= state.displayMinute) {
      // Waiting on player choice for the active moment.
      return state
    }

    val nextMinute = (state.displayMinute + 1).coerceAtMost(90)
    val logs = state.commentaryLog.toMutableList()
    var teamGoals = state.teamGoals
    var oppGoals = state.oppGoals
    val updatedBg = state.scheduledBgGoals.toMutableList()

    // Apply scheduled background goals up to nextMinute (do not leak 2nd-half goals before HT).
    val bgCutoff = if (!state.halfTimeAnnounced && nextMinute >= 45) 45 else nextMinute
    for (i in updatedBg.indices) {
      val bg = updatedBg[i]
      if (!bg.applied && bg.minute <= bgCutoff) {
        if (bg.isFor) {
          teamGoals += 1
          logs.add(MatchLogEntry(bg.minute, commentary.goalFor))
        } else {
          oppGoals += 1
          logs.add(MatchLogEntry(bg.minute, commentary.goalAgainst))
        }
        updatedBg[i] = bg.copy(applied = true)
      }
    }

    // Half time pause at 45' once all first-half moments (< 45) are resolved.
    if (!state.halfTimeAnnounced && nextMinute >= 45 && (nextScheduled == null || nextScheduled.minute > 45)) {
      if (updatedBg.isEmpty()) {
        // Legacy migrated v10 match fallback
        val pair = applyBackgroundGoals(teamGoals, oppGoals, state.bgGoalsForAtHalf, state.bgGoalsAgainstAtHalf, 45, logs)
        teamGoals = pair.first
        oppGoals = pair.second
      }
      logs.add(MatchLogEntry(45, commentary.halfTime))
      return state.copy(
        displayMinute = 45,
        halfTimeAnnounced = true,
        phase = MatchPhase.HALF_TIME,
        teamGoals = teamGoals,
        oppGoals = oppGoals,
        commentaryLog = logs,
        scheduledBgGoals = updatedBg,
      )
    }

    // Full time at 90' once all moments are resolved.
    if (nextMinute >= 90 && state.currentIndex >= state.schedule.size) {
      val preFull =
        state.copy(
          displayMinute = 90,
          teamGoals = teamGoals,
          oppGoals = oppGoals,
          commentaryLog = logs,
          scheduledBgGoals = updatedBg,
        )
      return finalizeMatch(preFull, player)
    }

    // If a moment sits at nextMinute, pause immediately on it without adding filler text on top of it.
    if (nextScheduled != null && nextScheduled.minute <= nextMinute) {
      return state.copy(
        displayMinute = nextMinute,
        teamGoals = teamGoals,
        oppGoals = oppGoals,
        commentaryLog = logs,
        scheduledBgGoals = updatedBg,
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
      teamGoals = teamGoals,
      oppGoals = oppGoals,
      commentaryLog = logs,
      scheduledBgGoals = updatedBg,
      lastFeedMinute = lastFeedMin,
      nextFeedInterval = nextInterval,
      usedFeedLines = usedLines,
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

    val raw =
      50 +
        2 * (attrValue - state.opponentStrength) +
        choice.risk.successOffset +
        form.successBonus +
        modeOffset +
        bigGameBonus +
        state.scenarioSuccessModifier +
        state.bootsSuccessModifier +
        halfTimeMod -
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
              newLogs.add(MatchLogEntry(bg.minute, commentary.goalFor))
            } else {
              oppGoals += 1
              newLogs.add(MatchLogEntry(bg.minute, commentary.goalAgainst))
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
          newLogs.add(MatchLogEntry(bg.minute, commentary.goalFor))
        } else {
          oppGoals += 1
          newLogs.add(MatchLogEntry(bg.minute, commentary.goalAgainst))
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
      if (succeeded && !workingState.positionGroup.isDefensive && !teammateMissed) {
        teamGoals += 1
        newLogs.add(MatchLogEntry(scheduled.minute, commentary.goalFor, tone = 1))
        val isGenerated = moment.id !in momentById
        val isAssist =
          if (isGenerated) MomentGenerator.isAssist(moment.id, choice.label)
          else choice.label in ASSIST_BIG_CHOICE_LABELS
        if (isAssist) {
          assists += 1
        } else {
          goalsScored += 1
        }
      } else if (!succeeded && workingState.positionGroup.isDefensive) {
        oppGoals += 1
        newLogs.add(MatchLogEntry(scheduled.minute, commentary.goalAgainst, tone = -1))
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
      )

    return if (nextState.displayMinute >= 90 && nextIndex >= updatedSchedule.size) {
      finalizeMatch(nextState, player)
    } else {
      nextState
    }
  }

  fun simRest(
    player: Player,
    state: ActiveMatchState,
    form: FormLevel,
  ): ActiveMatchState {
    var current = if (state.phase == MatchPhase.PRE_MATCH) kickOff(state) else state
    while (!current.finished) {
      if (current.phase == MatchPhase.HALF_TIME) {
        current = current.copy(phase = MatchPhase.LIVE, displayMinute = maxOf(current.displayMinute, 46))
      }
      val scheduled = current.schedule.getOrNull(current.currentIndex)
      if (scheduled != null) {
        val moment = currentMoment(current)
        if (moment != null) {
          val bestIdx = bestChoiceIndex(player, current, moment, form)
          current = resolveCurrentMoment(player, current, bestIdx, form)
        } else {
          current = current.copy(currentIndex = current.currentIndex + 1)
        }
      } else {
        current = finalizeMatch(current, player)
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
    var halfTimeAnnounced = state.halfTimeAnnounced
    val updatedBg = state.scheduledBgGoals.toMutableList()

    if (updatedBg.isNotEmpty()) {
      for (i in updatedBg.indices) {
        val bg = updatedBg[i]
        if (!bg.applied && bg.minute <= 45) {
          if (bg.isFor) {
            teamGoals += 1
            logs.add(MatchLogEntry(bg.minute, commentary.goalFor))
          } else {
            oppGoals += 1
            logs.add(MatchLogEntry(bg.minute, commentary.goalAgainst))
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
            logs.add(MatchLogEntry(bg.minute, commentary.goalFor))
          } else {
            oppGoals += 1
            logs.add(MatchLogEntry(bg.minute, commentary.goalAgainst))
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

    var rating = state.rating
    if (randomMoments) {
      rating += (teamGoals - oppGoals) * TEAM_GOAL_POINTS
    } else {
      rating +=
        when {
          teamGoals > oppGoals -> 0.2
          teamGoals < oppGoals -> -0.2
          else -> 0.0
        }
      if (state.opponentStrength > state.teamStrength) rating += 0.3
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

    // Each match gives +0.015 to decisions, composure, and concentration (x0.8 if happiness < 40).
    val happinessMult = if (player.happiness < 40) 0.8 else 1.0
    val mentalGain = 0.015 * happinessMult
    val updatedGains = state.attributeGains.toMutableMap()
    listOf(AttributeKey.DECISIONS, AttributeKey.COMPOSURE, AttributeKey.CONCENTRATION).forEach { key ->
      updatedGains[key] = (updatedGains[key] ?: 0.0) + mentalGain
    }

    // Roll match injury using exact Stage 5 rules.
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
    var rolledInjury: Injury? = null
    var majorLossAttr: AttributeKey? = null
    if (injuryRng.nextDouble() < chance) {
      rolledInjury = rollInjury(hasQuickHealer, injuryRng)
      if (rolledInjury.severity == InjurySeverity.MAJOR) {
        val eligible =
          MonthSimulator.PHYSICAL_ATTRIBUTES.filter { key ->
            (player.attributes.valueOf(key)?.value ?: 1) > 1
          }
        if (eligible.isNotEmpty()) {
          majorLossAttr = eligible[injuryRng.nextInt(eligible.size)]
        }
      }
    }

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
    )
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
    const val BASE_ATTACKING_MOMENTS: Double = 8.0
    const val TEAM_GOAL_POINTS: Double = 0.1
    const val RED_CARD_POINTS: Double = -1.5
    const val RED_CARD_CHANCE: Double = 0.03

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
