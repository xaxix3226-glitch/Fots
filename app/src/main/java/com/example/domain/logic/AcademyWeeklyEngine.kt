package com.example.domain.logic

import com.example.domain.model.ACADEMY_DAYS_PER_WEEK
import com.example.domain.model.ACADEMY_LIGHT_INJURY_CHANCE
import com.example.domain.model.ACADEMY_NORMAL_INJURY_CHANCE
import com.example.domain.model.ACADEMY_WEEKLY_INJURY_HEAL_PER_DAY
import com.example.domain.model.ACADEMY_WEEKLY_REST_ENERGY_RESTORE
import com.example.domain.model.ACADEMY_WEEKLY_TRAIN_ENERGY_COST
import com.example.domain.model.ACADEMY_WEEKS_PER_MONTH
import com.example.domain.model.AcademyCalendarDayPreview
import com.example.domain.model.AcademyDayKind
import com.example.domain.model.AcademyDayOfWeek
import com.example.domain.model.AcademyGameEntry
import com.example.domain.model.AcademyMonthAccumulator
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveAcademyWeekRun
import com.example.domain.model.ActiveChallengeState
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BondStatus
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.CoachTrainingIntensity
import com.example.domain.model.EFFORT_DRILL_ENERGY_COST
import com.example.domain.model.EFFORT_FRIENDS_HAPPINESS_PER_POINT
import com.example.domain.model.EFFORT_REST_ENERGY_RESTORE
import com.example.domain.model.EnergyBand
import com.example.domain.model.FormLevel
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.LEAGUE_MATCH_ENERGY_COST
import com.example.domain.model.LeagueFixture
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MomentGroup
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SquadLevel
import com.example.domain.model.valueOf
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin weekly calendar engine for academy players (all academy tiers, August–May).
 * June, July, clubless (NONE), and Pro players continue using their existing flows.
 */
object AcademyWeeklyEngine {

  fun isAcademyWeeklyMode(save: SaveGame, stage7Engine: Stage7Engine?): Boolean {
    if (save.proCareer != null || save.signedProContract != null) return false
    val club = stage7Engine?.getClub(save) ?: return false
    val month = Stage7Engine.parseMonth(save.player.gameDate)
    if (LeagueAndRivalsEngine.isBreakMonth(month)) return false
    return club.id == save.clubId
  }

  /**
   * Fixed 3 focus groups per position:
   * - Tuesday always trains groups[0]
   * - Thursday swaps between groups[1] (odd weeks 1, 3) and groups[2] (even weeks 2, 4)
   */
  fun teamFocusGroupsFor(position: Position): List<AttributeGroup> =
    when (MomentGroup.fromPosition(position)) {
      MomentGroup.GK ->
        listOf(AttributeGroup.GOALKEEPING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.MENTALITY)
      MomentGroup.DEF ->
        listOf(AttributeGroup.DEFENDING, AttributeGroup.POWER_AND_FITNESS, AttributeGroup.SPEED)
      MomentGroup.MID ->
        listOf(AttributeGroup.PASSING_AND_SET_PIECES, AttributeGroup.BALL_CONTROL, AttributeGroup.MENTALITY)
      MomentGroup.WIDE ->
        listOf(AttributeGroup.SPEED, AttributeGroup.BALL_CONTROL, AttributeGroup.PASSING_AND_SET_PIECES)
      MomentGroup.ATT ->
        listOf(AttributeGroup.ATTACKING, AttributeGroup.BALL_CONTROL, AttributeGroup.SPEED)
    }

  fun tuesdayFocusGroup(position: Position): AttributeGroup = teamFocusGroupsFor(position)[0]

  fun thursdayFocusGroup(position: Position, weekNumber: Int): AttributeGroup {
    val groups = teamFocusGroupsFor(position)
    return if (weekNumber % 2 == 1) groups[1] else groups[2]
  }

  fun teamTrainingFocusForDay(position: Position, weekNumber: Int, dayIndex: Int): AttributeGroup =
    if (dayIndex == 1) tuesdayFocusGroup(position) else thursdayFocusGroup(position, weekNumber)

  fun coachIntensityFor(
    save: SaveGame,
    monthNumber: Int,
    weekNumber: Int,
  ): CoachTrainingIntensity {
    val weekly = save.academyWeeklyState
    if (weekly.awaitingNextAugustLeague && monthNumber != 8) {
      return CoachTrainingIntensity.NORMAL
    }
    val hasMatch = LeagueAndRivalsEngine.hasScheduledMatch(monthNumber, weekNumber)
    val isThirdMatchInRow = (monthNumber !in listOf(8, 5)) && weekNumber == 3 && hasMatch
    if (isThirdMatchInRow) return CoachTrainingIntensity.LIGHT
    val pastFirstAugust = weekly.hasReachedFirstAugust || monthNumber == 8
    return if (!hasMatch && pastFirstAugust) {
      CoachTrainingIntensity.HARD
    } else {
      CoachTrainingIntensity.NORMAL
    }
  }

  fun findWeekFixture(
    season: LeagueSeasonRecord?,
    clubId: String?,
    monthNumber: Int,
    weekNumber: Int,
  ): LeagueFixture? {
    if (season == null || clubId == null) return null
    return season.fixtures.firstOrNull {
      it.monthNumber == monthNumber &&
        it.weekNumber == weekNumber &&
        !it.played &&
        (it.homeClubId == clubId || it.awayClubId == clubId)
    }
  }

  fun buildWeekPreview(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
  ): List<AcademyCalendarDayPreview> {
    val stage7 = coordinator.stage7Engine
    val club = stage7?.getClub(save)
    val monthNumber = Stage7Engine.parseMonth(save.player.gameDate)
    val weekState = save.academyWeeklyState.sanitizedFor(save.player.position, save.player.age)
    val weekNumber = weekState.currentWeek
    val intensity = coachIntensityFor(save, monthNumber, weekNumber)
    val activeJob = coordinator.getJob(save.activeJobId)
    val tueFocus = tuesdayFocusGroup(save.player.position)
    val thuFocus = thursdayFocusGroup(save.player.position, weekNumber)
    val plan =
      save.trainingPlan.sanitizedForPosition(
        position = save.player.position,
        hasActiveJob = activeJob != null,
        age = save.player.age,
        isProMode = false,
      )
    val restBonus = ShopEngine.restDayEnergyBonus(save)
    val weekFixture =
      if (!weekState.awaitingNextAugustLeague) {
        findWeekFixture(save.leagueSeason, club?.id, monthNumber, weekNumber)
      } else {
        null
      }
    val hasScheduledMatch =
      !weekState.awaitingNextAugustLeague &&
        (weekFixture != null || (save.leagueSeason == null && LeagueAndRivalsEngine.hasScheduledMatch(monthNumber, weekNumber)))

    return AcademyDayOfWeek.entries.map { day ->
      when (day) {
        AcademyDayOfWeek.MON -> {
          val drillPts = if (weekNumber == 1) plan.drill1Points else if (weekNumber == 3) plan.drill2Points else 0
          val title = if (drillPts > 0) "Effort drill (${drillPts} pts)" else "Personal plan"
          val subtitle =
            if (drillPts > 0) "-${drillPts * EFFORT_DRILL_ENERGY_COST} energy"
            else "15-pt monthly plan"
          AcademyCalendarDayPreview(
            dayIndex = day.dayIndex,
            shortLabel = day.shortLabel,
            fullName = day.fullName,
            kind = AcademyDayKind.OWN_DAY,
            title = title,
            subtitle = subtitle,
          )
        }
        AcademyDayOfWeek.SUN -> {
          val wkRest = EffortPlannerEngine.countForWeek(plan.restPoints, weekNumber)
          val wkFriends = EffortPlannerEngine.countForWeek(plan.friendsAndFamilyPoints, weekNumber)
          val title =
            when {
              wkFriends > 0 -> "Friends & family"
              wkRest > 0 -> "Personal rest"
              else -> "Personal plan"
            }
          val subtitle =
            when {
              wkFriends > 0 -> "Happiness & bonds"
              wkRest > 0 -> "+${wkRest * (EFFORT_REST_ENERGY_RESTORE + restBonus)} energy"
              else -> "Weekly effort"
            }
          AcademyCalendarDayPreview(
            dayIndex = day.dayIndex,
            shortLabel = day.shortLabel,
            fullName = day.fullName,
            kind = AcademyDayKind.OWN_DAY,
            title = title,
            subtitle = subtitle,
          )
        }
        AcademyDayOfWeek.WED -> {
          if (activeJob != null && save.player.age >= JOB_MIN_AGE && plan.jobPoints > 0) {
            val wkJob = EffortPlannerEngine.countForWeek(plan.jobPoints, weekNumber)
            AcademyCalendarDayPreview(
              dayIndex = day.dayIndex,
              shortLabel = day.shortLabel,
              fullName = day.fullName,
              kind = AcademyDayKind.JOB_LOCKED,
              title = "Job: ${activeJob.name}",
              subtitle = "${plan.jobPoints} pts/mo · -${wkJob * activeJob.energyPerSlot} energy",
              chosenSlot = PlanSlot.JOB,
            )
          } else {
            val wkRest = EffortPlannerEngine.countForWeek(plan.restPoints, weekNumber)
            AcademyCalendarDayPreview(
              dayIndex = day.dayIndex,
              shortLabel = day.shortLabel,
              fullName = day.fullName,
              kind = AcademyDayKind.OWN_DAY,
              title = if (wkRest > 0) "Rest" else "Personal plan",
              subtitle = if (wkRest > 0) "+${wkRest * (EFFORT_REST_ENERGY_RESTORE + restBonus)} energy" else "0 energy",
            )
          }
        }
        AcademyDayOfWeek.TUE -> {
          val sitOut = weekState.sitOutTeamTraining && save.player.energy < 30
          AcademyCalendarDayPreview(
            dayIndex = day.dayIndex,
            shortLabel = day.shortLabel,
            fullName = day.fullName,
            kind = AcademyDayKind.TEAM_TRAINING,
            title = if (sitOut) "Sit out · ${tueFocus.displayName}" else "Team: ${tueFocus.displayName}",
            subtitle = if (sitOut) "Skipped (low energy) · Trust -2" else "${intensity.displayName} · -${intensity.energyCost} energy",
          )
        }
        AcademyDayOfWeek.THU -> {
          val sitOut = weekState.sitOutTeamTraining && save.player.energy < 30
          AcademyCalendarDayPreview(
            dayIndex = day.dayIndex,
            shortLabel = day.shortLabel,
            fullName = day.fullName,
            kind = AcademyDayKind.TEAM_TRAINING,
            title = if (sitOut) "Sit out · ${thuFocus.displayName}" else "Team: ${thuFocus.displayName}",
            subtitle = if (sitOut) "Skipped (low energy) · Trust -2" else "${intensity.displayName} · -${intensity.energyCost} energy",
          )
        }
        AcademyDayOfWeek.FRI ->
          AcademyCalendarDayPreview(
            dayIndex = day.dayIndex,
            shortLabel = day.shortLabel,
            fullName = day.fullName,
            kind = AcademyDayKind.REST_DAY,
            title = "Team rest day",
            subtitle = "+${ACADEMY_WEEKLY_REST_ENERGY_RESTORE + restBonus} energy",
          )
        AcademyDayOfWeek.SAT -> {
          if (hasScheduledMatch) {
            val oppName =
              if (weekFixture != null && club != null && save.leagueSeason != null) {
                val oppId = if (weekFixture.homeClubId == club.id) weekFixture.awayClubId else weekFixture.homeClubId
                save.leagueSeason.clubNames[oppId] ?: "League Opponent"
              } else {
                "League Match"
              }
            val title = if (oppName == "League Match") "League match" else "Match vs $oppName"
            AcademyCalendarDayPreview(
              dayIndex = day.dayIndex,
              shortLabel = day.shortLabel,
              fullName = day.fullName,
              kind = AcademyDayKind.MATCH_DAY,
              title = title,
              subtitle = "-$LEAGUE_MATCH_ENERGY_COST energy if selected",
            )
          } else {
            AcademyCalendarDayPreview(
              dayIndex = day.dayIndex,
              shortLabel = day.shortLabel,
              fullName = day.fullName,
              kind = AcademyDayKind.FREE_DAY,
              title = "Free day",
              subtitle = "No match scheduled",
            )
          }
        }
      }
    }
  }

  fun startOrResumeWeek(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
    savedAtIso: String,
    seed: Long,
  ): SaveGame {
    if (save.activeScenario != null) return save
    val stage7 = coordinator.stage7Engine ?: return save
    val club = stage7.getClub(save) ?: return save

    // Roll monthly scenario once per month at Week 1 start if not yet rolled for gameDate.
    val afterScenarioCheck =
      if (save.activeAcademyWeekRun == null && coordinator.stage8Engine != null) {
        val rolled =
          coordinator.stage8Engine.rollScenarioForMonth(
            save = save,
            savedAtIso = savedAtIso,
            rng = Random(seed xor 0x243F6A8885A308D3UL.toLong()),
          )
        if (rolled.activeScenario != null) return rolled
        rolled
      } else {
        save
      }

    val prepared =
      if (afterScenarioCheck.activeAcademyWeekRun != null) {
        afterScenarioCheck
      } else {
        initializeNewWeekRun(
          save = afterScenarioCheck,
          club = club,
          stage7Engine = stage7,
          hasActiveJob = coordinator.getJob(afterScenarioCheck.activeJobId) != null,
          savedAtIso = savedAtIso,
          seed = seed,
        )
      }

    return advanceWeekRun(prepared, coordinator, savedAtIso)
  }

  private fun initializeNewWeekRun(
    save: SaveGame,
    club: ClubDefinition,
    stage7Engine: Stage7Engine,
    hasActiveJob: Boolean,
    savedAtIso: String,
    seed: Long,
  ): SaveGame {
    val player0 = save.player
    val dateParts = player0.gameDate.split('-')
    val year = dateParts.getOrNull(0)?.toIntOrNull() ?: 2027
    val month = dateParts.getOrNull(1)?.toIntOrNull() ?: 1
    var weeklyState = save.academyWeeklyState.sanitizedFor(player0.position, player0.age)
    val weekNum = weeklyState.currentWeek.coerceIn(1, ACADEMY_WEEKS_PER_MONTH)
    val plan =
      save.trainingPlan.sanitizedForPosition(
        position = player0.position,
        hasActiveJob = hasActiveJob,
        age = player0.age,
        isProMode = false,
      )

    if (month == 8) {
      weeklyState =
        weeklyState.copy(
          hasReachedFirstAugust = true,
          awaitingNextAugustLeague = false,
        )
    }

    // Initialize accumulator & apply start-of-month happiness decay once in Week 1 (school frozen; NO +50 energy).
    val relEnsuredSave =
      RelationshipsEngine.ensureRelationships(save, Random(seed xor 0x517CC1B727220A95L))
    val baseAccumulator =
      weeklyState.monthAccumulator?.takeIf { it.startDate == player0.gameDate }
        ?: AcademyMonthAccumulator(
          startDate = player0.gameDate,
          monthLabel = GameCalendar.formatMonthYear(player0.gameDate),
          seed = seed,
          startAttributesSnapshot =
            MonthSimulator.eligibleKeysFor(player0.position.isGoalkeeper)
              .associateWith { key -> player0.attributes.valueOf(key)!!.value },
          startEnergy = player0.energy,
          hadAnyInjuredDays = player0.injuries.any { it.daysRemaining > 0 },
          monthStartApplied = false,
        )

    var playerAfterMonthStart = relEnsuredSave.player
    val finalAccumulator =
      if (!baseAccumulator.monthStartApplied) {
        val happinessDecay = if (relEnsuredSave.relationships.familyStatus == BondStatus.CLOSE) 2 else 3
        val nextHappiness = (playerAfterMonthStart.happiness - happinessDecay).coerceIn(0, 100)
        playerAfterMonthStart = playerAfterMonthStart.copy(happiness = nextHappiness)
        baseAccumulator.copy(monthStartApplied = true)
      } else {
        baseAccumulator
      }

    // Ensure Aug-May 8-team league unless awaiting next August after v17->v18 migration.
    val ensuredLeague: LeagueSeasonRecord? =
      if (weeklyState.awaitingNextAugustLeague) {
        null
      } else {
        val existing = relEnsuredSave.leagueSeason
        val validExisting =
          existing != null &&
            !existing.completed &&
            club.id in existing.clubIds &&
            existing.fixtures.any { !it.played }
        if (validExisting) {
          existing
        } else {
          val startYear = LeagueAndRivalsEngine.seasonStartYearForDate(year, month)
          LeagueAndRivalsEngine.createLeagueSeason(
            save = relEnsuredSave,
            allClubs = stage7Engine.getAllClubs(),
            playerClub = club,
            startYear = startYear,
            isMidSeasonJanJoin = month in 1..5,
            seed = seed xor 0x1F3D5B79L,
            ageGroup = relEnsuredSave.effectivePlayingAgeGroup,
          )
        }
      }

    val saveForIntensity = relEnsuredSave.copy(academyWeeklyState = weeklyState, leagueSeason = ensuredLeague)
    val intensity = coachIntensityFor(saveForIntensity, month, weekNum)
    val satOut = weeklyState.sitOutTeamTraining && playerAfterMonthStart.energy < 30

    val weekRun =
      ActiveAcademyWeekRun(
        startDate = playerAfterMonthStart.gameDate,
        monthNumber = month,
        weekNumber = weekNum,
        nextDayIndex = 0,
        weekSeed = seed,
        stepCounter = 0,
        coachIntensity = intensity,
        satOutTeamTraining = satOut,
        teamSessionsCompleted = 0,
        teamSessionsScheduled = 2,
        hadInjuredDayThisWeek = playerAfterMonthStart.injuries.any { it.daysRemaining > 0 },
        accumulator = finalAccumulator,
        effortWeeklyApplied = false,
        streetMatchesRemaining = EffortPlannerEngine.countForWeek(plan.streetMatchesCount, weekNum),
        challengesRemaining = EffortPlannerEngine.countForWeek(plan.informalChallengesCount, weekNum),
      )

    return relEnsuredSave.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      player = playerAfterMonthStart,
      trainingPlan = plan,
      leagueSeason = ensuredLeague,
      academyWeeklyState = weeklyState,
      activeAcademyWeekRun = weekRun,
    )
  }

  fun advanceWeekRun(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    val stage7 = coordinator.stage7Engine ?: return currentSave
    val club = stage7.getClub(currentSave) ?: return currentSave
    val matchEngine = coordinator.matchEngine

    while (true) {
      val run = currentSave.activeAcademyWeekRun ?: return currentSave
      if (run.pendingChallenge != null || run.pendingMatch != null) return currentSave

      // Step 0: Apply weekly passive effort (Rest, Drill 1 in Wk1 / Drill 2 in Wk3, Job, Friends & family) once per week.
      if (!run.effortWeeklyApplied) {
        currentSave = applyWeeklyPassiveEffort(currentSave, run, coordinator, club, savedAtIso)
        continue
      }

      if (run.nextDayIndex >= ACADEMY_DAYS_PER_WEEK) {
        return finalizeWeekRun(currentSave, coordinator, savedAtIso)
      }

      val player = currentSave.player
      val dayIdx = run.nextDayIndex
      val stepRng = Random(run.weekSeed xor ((run.stepCounter + 1L) * 0xBF58476D1CE4E5B9UL.toLong()))
      val isInjured = player.injuries.any { it.daysRemaining > 0 }

      // Queued Street matches (2 effort pts each, skipped if injured).
      if (run.streetMatchesRemaining > 0 && !isInjured) {
        val energyAfterCost = (player.energy - EffortPlannerEngine.STREET_MATCH_ENERGY_COST).coerceIn(0, 100)
        val matchSeed = run.weekSeed xor ((run.stepCounter + 1L) * 0x94D049BB133111EBUL.toLong())
        val match =
          coordinator.matchEngine.startMatch(
            matchId = "wk_${run.weekNumber}_street_${run.streetMatchesRemaining}_${run.stepCounter}",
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
            activeAcademyWeekRun =
              run.copy(
                stepCounter = run.stepCounter + 1,
                pendingMatch = match,
                streetMatchesRemaining = run.streetMatchesRemaining - 1,
              ),
          )
        return if (match.finished) acknowledgePendingMatchAndContinue(pausedSave, coordinator, savedAtIso) else pausedSave
      }

      // Queued Informal challenges (2 effort pts each, skipped if injured).
      if (run.challengesRemaining > 0 && !isInjured) {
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
        val hasIronJoints = coordinator.hasSkillEffectPublic(player, MonthSimulator.EFFECT_FEWER_INJURIES)
        val hasQuickHealer = coordinator.hasSkillEffectPublic(player, MonthSimulator.EFFECT_SHORTER_INJURIES)
        val injChance =
          MonthSimulator.computeInjuryChance(
            ACADEMY_LIGHT_INJURY_CHANCE,
            energyBand,
            hasIronJoints,
          )
        var inj: Injury? = null
        var majorLoss: AttributeKey? = null
        if (stepRng.nextDouble() < injChance) {
          inj = coordinator.rollInjuryPublic(hasQuickHealer, stepRng)
          if (inj.severity == InjurySeverity.MAJOR) {
            val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (player.attributes.valueOf(it)?.value ?: 1) > 1 }
            if (eligible.isNotEmpty()) majorLoss = eligible[stepRng.nextInt(eligible.size)]
          }
        }

        val challenge =
          ActiveChallengeState(
            challengeId = "wk_${run.weekNumber}_chal_${run.challengesRemaining}_${stepRng.nextInt(1000, 9999)}",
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
          activeAcademyWeekRun =
            run.copy(
              stepCounter = run.stepCounter + 1,
              pendingChallenge = challenge,
              challengesRemaining = run.challengesRemaining - 1,
            ),
        )
      }

      if (isInjured) {
        // Injured players miss training, own activities, and Saturday league matches, while healing each day.
        var updatedLeague = currentSave.leagueSeason
        var acc = run.accumulator.copy(hadAnyInjuredDays = true)
        var leagueSummaryAdd: String? = null
        if (dayIdx == AcademyDayOfWeek.SAT.dayIndex && !currentSave.academyWeeklyState.awaitingNextAugustLeague) {
          val fixture = findWeekFixture(updatedLeague, club.id, run.monthNumber, run.weekNumber)
          if (fixture != null && updatedLeague != null) {
            val matchNum = acc.leagueMatchesAttempted + 1
            val afterUser =
              LeagueAndRivalsEngine.recordLeagueFixtureResult(
                season = updatedLeague,
                matchId = fixture.matchId,
                userStatLine = null,
                seed = run.weekSeed xor (matchNum.toLong() * 31L),
              )
            updatedLeague =
              LeagueAndRivalsEngine.simulateRoundOtherMatches(
                season = afterUser,
                roundIndex = fixture.roundIndex,
                skipMatchId = fixture.matchId,
                seed = run.weekSeed xor (fixture.roundIndex.toLong() * 97L),
              )
            val playedFx = updatedLeague.fixtures.first { it.matchId == fixture.matchId }
            val userIsHome = playedFx.homeClubId == club.id
            val oppId = if (userIsHome) playedFx.awayClubId else playedFx.homeClubId
            val oppName = updatedLeague.clubNames[oppId] ?: "opponent"
            val teamGoals = if (userIsHome) playedFx.homeGoals else playedFx.awayGoals
            val oppGoals = if (userIsHome) playedFx.awayGoals else playedFx.homeGoals
            currentSave = InboxEngine.addLeagueMatchTeamNews(currentSave, club.name, oppName, teamGoals, oppGoals)
            leagueSummaryAdd = "W${run.weekNumber} (injured): ${playedFx.homeGoals}–${playedFx.awayGoals}."
            acc =
              acc.copy(
                leagueMatchesAttempted = matchNum,
                leagueMatchSummaries = acc.leagueMatchSummaries + leagueSummaryAdd,
              )
          }
        }

        val healRate =
          if (currentSave.relationships.familyStatus == BondStatus.CLOSE) ACADEMY_WEEKLY_INJURY_HEAL_PER_DAY * 1.1
          else ACADEMY_WEEKLY_INJURY_HEAL_PER_DAY
        val updatedInjuries = mutableListOf<Injury>()
        val recovered = acc.recoveredInjuryNames.toMutableList()
        for (inj in player.injuries) {
          val remaining = inj.daysRemaining - healRate
          if (remaining <= MonthSimulator.EPSILON) {
            recovered.add(inj.name)
          } else {
            updatedInjuries.add(
              inj.copy(daysRemaining = ceil(remaining - MonthSimulator.EPSILON).toInt().coerceAtLeast(1))
            )
          }
        }
        val nextEnergy = (player.energy + ACADEMY_WEEKLY_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(currentSave)).coerceIn(0, 100)
        val nextHappiness = (player.happiness + 2).coerceIn(0, 100)
        acc =
          acc.copy(
            recoveredInjuryNames = recovered,
            monthRestSlots = acc.monthRestSlots + 1,
          )
        currentSave =
          RelationshipsEngine.applyRestSlot(
            currentSave.copy(
              savedAtIso = savedAtIso,
              player = player.copy(energy = nextEnergy, happiness = nextHappiness, injuries = updatedInjuries),
              leagueSeason = updatedLeague,
              activeAcademyWeekRun =
                run.copy(
                  nextDayIndex = dayIdx + 1,
                  stepCounter = run.stepCounter + 1,
                  hadInjuredDayThisWeek = true,
                  accumulator = acc,
                ),
            )
          )
        continue
      }

      when (AcademyDayOfWeek.fromIndex(dayIdx)) {
        AcademyDayOfWeek.MON,
        AcademyDayOfWeek.WED,
        AcademyDayOfWeek.SUN -> {
          currentSave =
            currentSave.copy(
              savedAtIso = savedAtIso,
              activeAcademyWeekRun =
                run.copy(
                  nextDayIndex = dayIdx + 1,
                  stepCounter = run.stepCounter + 1,
                ),
            )
        }

        AcademyDayOfWeek.TUE,
        AcademyDayOfWeek.THU -> {
          if (run.satOutTeamTraining) {
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                activeAcademyWeekRun =
                  run.copy(
                    nextDayIndex = dayIdx + 1,
                    stepCounter = run.stepCounter + 1,
                  ),
              )
            continue
          }
          val focusGroup = teamTrainingFocusForDay(player.position, run.weekNumber, dayIdx)
          val intensity = run.coachIntensity
          val result =
            applyTrainingSession(
              save = currentSave,
              group = focusGroup,
              gainMultiplier = intensity.gainMultiplier,
              energyCost = intensity.energyCost,
              baseInjuryChance = intensity.baseInjuryChance,
              club = club,
              coordinator = coordinator,
              accumulator = run.accumulator,
              rng = stepRng,
            )
          currentSave =
            currentSave.copy(
              savedAtIso = savedAtIso,
              player = result.updatedPlayer,
              activeAcademyWeekRun =
                run.copy(
                  nextDayIndex = dayIdx + 1,
                  stepCounter = run.stepCounter + 1,
                  teamSessionsCompleted = run.teamSessionsCompleted + 1,
                  hadInjuredDayThisWeek = run.hadInjuredDayThisWeek || result.injuredThisStep,
                  accumulator = result.updatedAccumulator,
                ),
            )
        }

        AcademyDayOfWeek.FRI -> {
          currentSave =
            RelationshipsEngine.applyRestSlot(
              currentSave.copy(
                savedAtIso = savedAtIso,
                player =
                  player.copy(
                    energy = (player.energy + ACADEMY_WEEKLY_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(currentSave)).coerceIn(0, 100),
                    happiness = (player.happiness + 2).coerceIn(0, 100),
                  ),
                activeAcademyWeekRun =
                  run.copy(
                    nextDayIndex = dayIdx + 1,
                    stepCounter = run.stepCounter + 1,
                    accumulator = run.accumulator.copy(monthRestSlots = run.accumulator.monthRestSlots + 1),
                  ),
              )
            )
        }

        AcademyDayOfWeek.SAT -> {
          val fixture =
            if (!currentSave.academyWeeklyState.awaitingNextAugustLeague) {
              findWeekFixture(currentSave.leagueSeason, club.id, run.monthNumber, run.weekNumber)
            } else {
              null
            }
          if (fixture == null || currentSave.leagueSeason == null) {
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                activeAcademyWeekRun =
                  run.copy(
                    nextDayIndex = dayIdx + 1,
                    stepCounter = run.stepCounter + 1,
                  ),
              )
            continue
          }

          val acc = run.accumulator
          val matchNum = acc.leagueMatchesAttempted + 1
          val leagueRng = Random(run.weekSeed xor (matchNum.toLong() * 0xD6E8FEB86659FD93UL.toLong()))
          val outcome = stage7.selectForLeagueMatch(player, club, currentSave.coachTrust, currentSave.currentForm, leagueRng)
          when (outcome) {
            LeagueSelectionOutcome.COACH_RESTED,
            LeagueSelectionOutcome.SKIPPED -> {
              val afterUser =
                LeagueAndRivalsEngine.recordLeagueFixtureResult(
                  season = currentSave.leagueSeason,
                  matchId = fixture.matchId,
                  userStatLine = null,
                  seed = run.weekSeed xor (matchNum.toLong() * 31L),
                )
              val updatedLeague =
                LeagueAndRivalsEngine.simulateRoundOtherMatches(
                  season = afterUser,
                  roundIndex = fixture.roundIndex,
                  skipMatchId = fixture.matchId,
                  seed = run.weekSeed xor (fixture.roundIndex.toLong() * 97L),
                )
              val playedFx = updatedLeague.fixtures.first { it.matchId == fixture.matchId }
              val userIsHome = playedFx.homeClubId == club.id
              val oppId = if (userIsHome) playedFx.awayClubId else playedFx.homeClubId
              val oppName = updatedLeague.clubNames[oppId] ?: "opponent"
              val teamGoals = if (userIsHome) playedFx.homeGoals else playedFx.awayGoals
              val oppGoals = if (userIsHome) playedFx.awayGoals else playedFx.homeGoals
              val labelReason =
                if (outcome == LeagueSelectionOutcome.COACH_RESTED) "rested by coach" else "unselected"
              currentSave =
                InboxEngine.addLeagueMatchTeamNews(
                  currentSave.copy(
                    savedAtIso = savedAtIso,
                    leagueSeason = updatedLeague,
                    activeAcademyWeekRun =
                      run.copy(
                        nextDayIndex = dayIdx + 1,
                        stepCounter = run.stepCounter + 1,
                        accumulator =
                          acc.copy(
                            leagueMatchesAttempted = matchNum,
                            leagueMatchSummaries =
                              acc.leagueMatchSummaries +
                                "W${run.weekNumber} ($labelReason): ${playedFx.homeGoals}–${playedFx.awayGoals}.",
                          ),
                      ),
                  ),
                  clubName = club.name,
                  opponentName = oppName,
                  teamGoals = teamGoals,
                  oppGoals = oppGoals,
                )
            }
            LeagueSelectionOutcome.CAMEO,
            LeagueSelectionOutcome.START -> {
              val isCameo = outcome == LeagueSelectionOutcome.CAMEO
              val energyAfter = (player.energy - LEAGUE_MATCH_ENERGY_COST).coerceIn(0, 100)
              val label =
                if (isCameo) "W${run.weekNumber} League Match (Sub)"
                else "W${run.weekNumber} League Match"
              val opponentClubId = if (fixture.homeClubId == club.id) fixture.awayClubId else fixture.homeClubId
              val opponentClubName =
                currentSave.leagueSeason.clubNames[opponentClubId] ?: stage7.pickOpponentClubName(club, leagueRng)
              val oppClubObj =
                stage7.findClubByName(opponentClubName)
                  ?: club
              val playingGroup = currentSave.effectivePlayingAgeGroup
              val strengthAge = AgeGroup.effectiveStrengthAge(player.age, playingGroup)
              val maxRound = currentSave.leagueSeason.fixtures.maxOfOrNull { it.roundIndex } ?: 27
              val oppLastFive = currentSave.leagueSeason.table.firstOrNull { it.clubId == opponentClubId }?.lastFive.orEmpty()
              val oppFormLevel =
                when {
                  oppLastFive.isEmpty() -> FormLevel.AVERAGE
                  oppLastFive.count { it == "W" } >= 3 -> FormLevel.EXCELLENT
                  oppLastFive.count { it == "W" } >= 2 -> FormLevel.GOOD
                  oppLastFive.count { it == "L" } >= 3 -> FormLevel.POOR
                  else -> FormLevel.AVERAGE
                }
              val teamSquadLevel = SquadLevel.forSave(currentSave)
              val userClubPlayers = currentSave.clubSquad?.playersAt(teamSquadLevel).orEmpty()
              val match =
                matchEngine.startMatch(
                  matchId = fixture.matchId,
                  player = player,
                  form = currentSave.currentForm,
                  context = MatchContextType.LEAGUE_MATCH,
                  title = "${club.name} · $label",
                  isFinal = false,
                  dayMode = null,
                  seed = leagueRng.nextLong(),
                  isStarter = !isCameo,
                  ageGroup = playingGroup,
                  coachTrust = currentSave.coachTrust,
                  bigMatchNext = fixture.roundIndex >= maxRound - 2,
                  baseEnergyCost = LEAGUE_MATCH_ENERGY_COST,
                  scenarioSuccessModifier = currentSave.nextMatchSuccessMod,
                  competitionName = currentSave.leagueSeason.seasonLabel,
                  teamName = club.name,
                  opponentName = opponentClubName,
                  teamStrengthOverride = stage7.matchStrength(strengthAge, club, leagueRng),
                  opponentStrengthOverride = stage7.matchStrength(strengthAge, oppClubObj, leagueRng),
                  bootsSuccessModifier = ShopEngine.bestBootsBonus(currentSave),
                  squad = currentSave.leagueSeason.allPlayers.filter { it.teamId == club.id },
                  opponentSquad = currentSave.leagueSeason.allPlayers.filter { it.teamId == opponentClubId },
                  tightlyMarked = LeagueAndRivalsEngine.isUserTightlyMarked(currentSave.leagueSeason, club.id),
                  teamClubPlayers = userClubPlayers,
                  teamFormationId = FormationStyle.forClub(club.id).id,
                  oppFormationId = FormationStyle.forClub(opponentClubId).id,
                  isHomeMatch = fixture.homeClubId == club.id,
                  oppForm = oppFormLevel,
                )
              val pausedSave =
                currentSave.copy(
                  savedAtIso = savedAtIso,
                  player = player.copy(energy = energyAfter),
                  nextMatchSuccessMod = 0,
                  activeAcademyWeekRun =
                    run.copy(
                      stepCounter = run.stepCounter + 1,
                      pendingMatch = match,
                      pendingLeagueMatchId = fixture.matchId,
                      pendingLeagueRoundIndex = fixture.roundIndex,
                      accumulator = acc.copy(leagueMatchesAttempted = matchNum),
                    ),
                )
              return if (match.finished) acknowledgePendingMatchAndContinue(pausedSave, coordinator, savedAtIso) else pausedSave
            }
          }
        }
      }
    }
  }

  private fun applyWeeklyPassiveEffort(
    save: SaveGame,
    run: ActiveAcademyWeekRun,
    coordinator: Stage6MonthCoordinator,
    club: ClubDefinition,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    val player = currentSave.player
    val job = coordinator.getJob(currentSave.activeJobId)
    val plan =
      currentSave.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = job != null,
        age = player.age,
        isProMode = false,
      )
    val wkRest = EffortPlannerEngine.countForWeek(plan.restPoints, run.weekNumber)
    val wkFriends = EffortPlannerEngine.countForWeek(plan.friendsAndFamilyPoints, run.weekNumber)
    val wkJob =
      if (job != null && player.age >= JOB_MIN_AGE) EffortPlannerEngine.countForWeek(plan.jobPoints, run.weekNumber)
      else 0
    val restRestore = EFFORT_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(currentSave)

    var energy = player.energy
    var happiness = player.happiness
    var attrs = player.attributes
    var injuries = player.injuries
    val newInjuries = run.accumulator.newInjuries.toMutableList()
    var hadInjured = run.accumulator.hadAnyInjuredDays
    var injuredWeek = run.hadInjuredDayThisWeek
    var majorLoss = run.accumulator.majorInjuryLossAttribute
    val executedMap = run.accumulator.executedTrainingSlots.toMutableMap()

    if (wkRest > 0) {
      energy = (energy + wkRest * restRestore).coerceIn(0, 100)
      currentSave = RelationshipsEngine.applyRestSlot(currentSave)
    }

    val isInjuredNow = injuries.any { it.daysRemaining > 0 }
    if (!isInjuredNow) {
      val drillSlotIdx =
        when (run.weekNumber) {
          1 -> 0
          3 -> 1
          else -> -1
        }
      if (drillSlotIdx >= 0) {
        val pts = if (drillSlotIdx == 0) plan.drill1Points else plan.drill2Points
        val chosenGrp = if (drillSlotIdx == 0) plan.drill1Group else plan.drill2Group
        if (pts > 0) {
          val preEnergy = energy
          val band = EnergyBand.fromEnergy(preEnergy)
          val ownedSkills = coordinator.ownedSkillsFor(player)
          val hasIronJoints = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_FEWER_INJURIES }
          val hasQuickHealer = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_SHORTER_INJURIES }
          if (!StrikerDrillEngine.isEligible(player.position)) {
            val group = chosenGrp ?: EffortPlannerEngine.defaultDrillGroupFor(player.position, drillSlotIdx)
            attrs =
              EffortPlannerEngine.applyNonStrikerDrill(
                attributes = attrs,
                group = group,
                points = pts,
                placeTier = club.tier.toAcademyTier(),
                hiddenGrowthRate = player.hiddenGrowthRate,
                energyBand = band,
                happiness = happiness,
                save = currentSave,
                skillById = coordinator.skillByIdPublic,
                firstTeamBonus = currentSave.relationships.headCoachFirstTeamTraining,
              )
            executedMap[group] = (executedMap[group] ?: 0) + 1
          } else {
            val stSlot = currentSave.drillProgress.normalizedSlots()[drillSlotIdx]
            for (grp in StrikerDrillEngine.trainedGroupsForSlot(stSlot)) {
              executedMap[grp] = (executedMap[grp] ?: 0) + 1
            }
          }
          val injChance = EffortPlannerEngine.drillInjuryChance(pts, preEnergy, hasIronJoints)
          val drillRng = Random(run.weekSeed xor ((drillSlotIdx + 17L) * 0xBF58476D1CE4E5B9UL.toLong()))
          if (drillRng.nextDouble() < injChance) {
            val inj = coordinator.rollInjuryPublic(hasQuickHealer, drillRng)
            injuries = injuries + inj
            newInjuries.add(inj)
            hadInjured = true
            injuredWeek = true
            if (inj.severity == InjurySeverity.MAJOR) {
              val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (attrs.valueOf(it)?.value ?: 1) > 1 }
              if (eligible.isNotEmpty()) {
                val chosen = eligible[drillRng.nextInt(eligible.size)]
                majorLoss = chosen
                val c = attrs.valueOf(chosen)!!
                attrs = attrs.withAttribute(chosen, AttributeValue(c.value - 1, c.progress))
              }
            }
          }
          energy = (energy - pts * EFFORT_DRILL_ENERGY_COST).coerceIn(0, 100)
        }
      }

      if (wkJob > 0 && job != null) {
        energy = (energy - wkJob * job.energyPerSlot).coerceIn(0, 100)
      }
    }

    if (wkFriends > 0) {
      happiness = (happiness + wkFriends * EFFORT_FRIENDS_HAPPINESS_PER_POINT).coerceIn(0, 100)
    }

    val acc =
      run.accumulator.copy(
        executedTrainingSlots = executedMap,
        hadAnyInjuredDays = hadInjured,
        newInjuries = newInjuries,
        majorInjuryLossAttribute = majorLoss,
        monthRestSlots = run.accumulator.monthRestSlots + wkRest + if (wkFriends > 0) 1 else 0,
        monthFriendsSlots = run.accumulator.monthFriendsSlots + wkFriends,
      )

    currentSave =
      currentSave.copy(
        savedAtIso = savedAtIso,
        player = player.copy(attributes = attrs, energy = energy, happiness = happiness, injuries = injuries),
        activeAcademyWeekRun =
          run.copy(
            effortWeeklyApplied = true,
            hadInjuredDayThisWeek = injuredWeek,
            accumulator = acc,
          ),
      )

    if (wkFriends > 0) {
      currentSave = RelationshipsEngine.applyFriendsAndFamilyEffort(currentSave, wkFriends)
    }
    return currentSave
  }

  private data class TrainingStepResult(
    val updatedPlayer: Player,
    val updatedAccumulator: AcademyMonthAccumulator,
    val injuredThisStep: Boolean,
  )

  private fun applyTrainingSession(
    save: SaveGame,
    group: AttributeGroup,
    gainMultiplier: Double,
    energyCost: Int,
    baseInjuryChance: Double,
    club: ClubDefinition,
    coordinator: Stage6MonthCoordinator,
    accumulator: AcademyMonthAccumulator,
    rng: Random,
    isSelfTraining: Boolean = false,
  ): TrainingStepResult {
    val player = save.player
    val energyBand = EnergyBand.fromEnergy(player.energy)
    val prevCount = accumulator.executedTrainingSlots[group] ?: 0
    val slotNumber = prevCount + 1
    val ownedSkills = coordinator.ownedSkillsFor(player)
    val boosted = ownedSkills.flatMapTo(mutableSetOf()) { it.bonuses.keys }
    val hasIronJoints = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_FEWER_INJURIES }
    val hasQuickHealer = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_SHORTER_INJURIES }
    val happinessMult = if (player.happiness < 40) 0.8 else 1.0
    val placeTier = club.tier.toAcademyTier()
    val mentorMult =
      if (group == AttributeGroup.MENTALITY && save.relationships.mentor?.status == BondStatus.CLOSE) 1.10 else 1.0
    val firstTeamMult = if (save.relationships.headCoachFirstTeamTraining) 1.05 else 1.0
    val equipmentMult = if (isSelfTraining) ShopEngine.trainYourselfMultiplier(save, group) else 1.0

    var updatedAttrs = player.attributes
    for (key in AttributeKey.entries.filter { it.group == group }) {
      val cur = updatedAttrs.valueOf(key) ?: continue
      val gain =
        MonthSimulator.computeSlotGain(
          currentValue = cur.value,
          group = group,
          intensityMultiplier = gainMultiplier,
          placeTier = placeTier,
          hiddenGrowthRate = player.hiddenGrowthRate,
          randomFactor = rng.nextDouble() * 0.4 + 0.8,
          groupSlotNumber = slotNumber,
          hasSkillBoost = key in boosted,
          energyBand = energyBand,
          specialisedGroup = null,
        ) * happinessMult * mentorMult * firstTeamMult * equipmentMult
      updatedAttrs = updatedAttrs.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
    }

    var injuries = player.injuries
    val newInjuries = accumulator.newInjuries.toMutableList()
    var hadInjured = accumulator.hadAnyInjuredDays
    var injuredStep = false
    var majorLoss = accumulator.majorInjuryLossAttribute
    val injuryChance = MonthSimulator.computeInjuryChance(baseInjuryChance, energyBand, hasIronJoints)
    if (rng.nextDouble() < injuryChance) {
      val injury = coordinator.rollInjuryPublic(hasQuickHealer, rng)
      injuries = injuries + injury
      newInjuries.add(injury)
      hadInjured = true
      injuredStep = true
      if (injury.severity == InjurySeverity.MAJOR) {
        val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (updatedAttrs.valueOf(it)?.value ?: 1) > 1 }
        if (eligible.isNotEmpty()) {
          val chosen = eligible[rng.nextInt(eligible.size)]
          majorLoss = chosen
          val c = updatedAttrs.valueOf(chosen)!!
          updatedAttrs = updatedAttrs.withAttribute(chosen, AttributeValue(c.value - 1, c.progress))
        }
      }
    }

    val executedMap = accumulator.executedTrainingSlots.toMutableMap()
    executedMap[group] = slotNumber

    val updatedPlayer =
      player.copy(
        attributes = updatedAttrs,
        energy = (player.energy - energyCost).coerceIn(0, 100),
        injuries = injuries,
      )
    val updatedAcc =
      accumulator.copy(
        executedTrainingSlots = executedMap,
        hadAnyInjuredDays = hadInjured,
        newInjuries = newInjuries,
        majorInjuryLossAttribute = majorLoss,
      )
    return TrainingStepResult(updatedPlayer, updatedAcc, injuredStep)
  }

  fun acknowledgePendingChallengeAndContinue(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
    savedAtIso: String,
  ): SaveGame {
    val run = save.activeAcademyWeekRun ?: return save
    val challenge = run.pendingChallenge ?: return save
    var player = save.player
    var attrs = player.attributes
    val cur = attrs.valueOf(challenge.attribute)!!
    attrs = attrs.withAttribute(challenge.attribute, MonthSimulator.applyPositiveProgress(cur, challenge.progressGain))

    var injuries = player.injuries
    val newInjuries = run.accumulator.newInjuries.toMutableList()
    var hadInjured = run.accumulator.hadAnyInjuredDays
    var injuredThisWeek = run.hadInjuredDayThisWeek
    var majorLoss = run.accumulator.majorInjuryLossAttribute
    challenge.injuryTriggered?.let { inj ->
      injuries = injuries + inj
      newInjuries.add(inj)
      hadInjured = true
      injuredThisWeek = true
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
        activeAcademyWeekRun =
          run.copy(
            pendingChallenge = null,
            hadInjuredDayThisWeek = injuredThisWeek,
            accumulator =
              run.accumulator.copy(
                reputationDelta = run.accumulator.reputationDelta + challenge.reputationGain,
                challengesPlayed = run.accumulator.challengesPlayed + 1,
                newInjuries = newInjuries,
                hadAnyInjuredDays = hadInjured,
                majorInjuryLossAttribute = majorLoss,
              ),
          ),
      )
    return advanceWeekRun(updated, coordinator, savedAtIso)
  }

  fun acknowledgePendingMatchAndContinue(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
    savedAtIso: String,
  ): SaveGame {
    val run = save.activeAcademyWeekRun ?: return save
    val match = run.pendingMatch ?: return save
    if (!match.finished) return save

    val updatedPlayer = coordinator.applyMatchEffectsToPlayerPublic(save.player, match)
    val newRatings = (listOf(match.rating) + save.recentMatchRatings).take(5)
    val newInjuries = run.accumulator.newInjuries.toMutableList()
    var hadInjured = run.accumulator.hadAnyInjuredDays
    var injuredThisWeek = run.hadInjuredDayThisWeek
    var majorLoss = run.accumulator.majorInjuryLossAttribute
    match.injuredDuringMatch?.let {
      newInjuries.add(it)
      hadInjured = true
      injuredThisWeek = true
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

    val updatedLeagueSeason: LeagueSeasonRecord? =
      if (isLeagueMatch && save.leagueSeason != null && run.pendingLeagueMatchId != null) {
        val ls = save.leagueSeason
        val fx = ls.fixtures.firstOrNull { it.matchId == run.pendingLeagueMatchId }
        val userClubId = save.clubId
        val userIsHome = fx?.homeClubId == userClubId
        val homeGoals = if (userIsHome) match.teamGoals else match.oppGoals
        val awayGoals = if (userIsHome) match.oppGoals else match.teamGoals
        val userLine =
          MatchPlayerStatLine(
            playerId = LeagueAndRivalsEngine.USER_PLAYER_ID,
            playerName = save.player.name,
            teamId = userClubId ?: "",
            position = save.player.position,
            goals = match.goalsScored,
            assists = match.assists,
            tackles = match.tacklesWon,
            saves = match.savesMade,
            rating = match.rating,
            started = match.isStarterRole,
            isUser = true,
          )
        val knownTeamScorers =
          if (match.teamGoals == 0 || match.teamScorers.size == match.teamGoals) match.teamScorers else null
        val knownTeamAssisters = if (knownTeamScorers != null) match.teamAssisters else null
        val knownOppScorers =
          if (match.oppGoals == 0 || match.oppScorers.size == match.oppGoals) match.oppScorers else null
        val knownOppAssisters = if (knownOppScorers != null) match.oppAssisters else null
        val afterUser =
          LeagueAndRivalsEngine.recordLeagueFixtureResult(
            season = ls,
            matchId = run.pendingLeagueMatchId,
            homeGoalsOverride = homeGoals,
            awayGoalsOverride = awayGoals,
            userStatLine = userLine,
            userIsHome = userIsHome,
            seed = match.seed,
            knownHomeScorers = if (userIsHome) knownTeamScorers else knownOppScorers,
            knownHomeAssisters = if (userIsHome) knownTeamAssisters else knownOppAssisters,
            knownAwayScorers = if (userIsHome) knownOppScorers else knownTeamScorers,
            knownAwayAssisters = if (userIsHome) knownOppAssisters else knownTeamAssisters,
          )
        val rIdx = run.pendingLeagueRoundIndex ?: fx?.roundIndex ?: 0
        LeagueAndRivalsEngine.simulateRoundOtherMatches(
          season = afterUser,
          roundIndex = rIdx,
          skipMatchId = run.pendingLeagueMatchId,
          seed = match.seed xor rIdx.toLong(),
        )
      } else {
        save.leagueSeason
      }

    var acc =
      run.accumulator.copy(
        matchesPlayed = if (isLeagueMatch) run.accumulator.matchesPlayed else run.accumulator.matchesPlayed + 1,
        leagueMatchesPlayed = if (isLeagueMatch) run.accumulator.leagueMatchesPlayed + 1 else run.accumulator.leagueMatchesPlayed,
        leagueMatchSummaries = run.accumulator.leagueMatchSummaries + leagueSummary,
        monthBigSuccesses = run.accumulator.monthBigSuccesses + match.bigMomentSuccesses,
        bestRatingThisMonth = maxOf(run.accumulator.bestRatingThisMonth, match.rating),
        newInjuries = newInjuries,
        hadAnyInjuredDays = hadInjured,
        majorInjuryLossAttribute = majorLoss,
      )

    val nextRecentAcademyGames =
      if (isLeagueMatch) {
        (save.recentAcademyGames +
          AcademyGameEntry(
            goals = match.goalsScored,
            assists = match.assists,
            rating = match.rating,
            ageGroup = save.effectivePlayingAgeGroup,
          )).takeLast(10)
      } else {
        save.recentAcademyGames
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
        leagueSeason = updatedLeagueSeason,
        recentAcademyGames = nextRecentAcademyGames,
      ).recordMatch(match)

    if (isLeagueMatch) {
      updated =
        ClubSquadEngine.recordLeagueMatchStats(
          save = updated,
          level = com.example.domain.model.SquadLevel.fromAgeGroup(save.effectivePlayingAgeGroup),
          clubWon = match.teamGoals > match.oppGoals,
          clubDrawn = match.teamGoals == match.oppGoals,
          goalsFor = match.teamGoals,
          goalsAgainst = match.oppGoals,
          userPlayed = true,
          userGoals = match.goalsScored,
          userAssists = match.assists,
          seed = match.seed,
        )
      val clubName = coordinator.stage7Engine?.getClub(updated)?.name ?: match.teamName.ifBlank { "Club" }
      updated = InboxEngine.addLeagueMatchTeamNews(updated, clubName, match.opponentName, match.teamGoals, match.oppGoals)
    }

    if (!isLeagueMatch && coordinator.stage7Engine != null) {
      val scoutRng = Random(match.seed xor 0x9E3779B97F4A7C15UL.toLong())
      val scout = coordinator.stage7Engine.rollScoutEncounter(updated, isTournament = false, lastFormRating = match.rating, rng = scoutRng)
      updated = coordinator.applyScoutOutcomeToSavePublic(updated, scout)
      scout.notice?.let { notice ->
        acc = acc.copy(scoutEventsThisMonth = acc.scoutEventsThisMonth + notice)
      }
    }

    updated =
      updated.copy(
        activeAcademyWeekRun =
          run.copy(
            nextDayIndex = if (isLeagueMatch) run.nextDayIndex + 1 else run.nextDayIndex,
            pendingMatch = null,
            pendingLeagueMatchId = null,
            pendingLeagueRoundIndex = null,
            hadInjuredDayThisWeek = injuredThisWeek,
            accumulator = acc,
          ),
      )
    return advanceWeekRun(updated, coordinator, savedAtIso)
  }

  private fun finalizeWeekRun(
    save: SaveGame,
    coordinator: Stage6MonthCoordinator,
    savedAtIso: String,
  ): SaveGame {
    val run = save.activeAcademyWeekRun ?: return save

    // Apply coach trust update for the week's team training attendance.
    var nextTrust = save.coachTrust
    var notices = save.scoutNotices
    var acc = run.accumulator
    if (run.satOutTeamTraining) {
      nextTrust = (nextTrust - 2).coerceIn(0, 100)
      val note = "Week ${run.weekNumber}: Sat out team training (-2 coach trust)."
      notices = (notices + note).takeLast(12)
      acc = acc.copy(scoutEventsThisMonth = acc.scoutEventsThisMonth + note)
    } else if (!run.hadInjuredDayThisWeek && run.teamSessionsCompleted >= run.teamSessionsScheduled) {
      nextTrust = (nextTrust + 1).coerceIn(0, 100)
    }

    val trustSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        coachTrust = nextTrust,
        scoutNotices = notices,
      )

    if (run.weekNumber < ACADEMY_WEEKS_PER_MONTH) {
      val nextWeeklyState =
        trustSave.academyWeeklyState
          .copy(
            currentWeek = run.weekNumber + 1,
            sitOutTeamTraining = false,
            monthAccumulator = acc,
          )
          .sanitizedFor(trustSave.player.position, trustSave.player.age)
      return trustSave.copy(
        academyWeeklyState = nextWeeklyState,
        activeAcademyWeekRun = null,
      )
    }

    // Week 4 completed: clear weekly run, reset week cursor to 1, and trigger monthly events once!
    val clearedForMonthEnd =
      trustSave.copy(
        academyWeeklyState =
          trustSave.academyWeeklyState
            .copy(
              currentWeek = 1,
              sitOutTeamTraining = false,
              monthAccumulator = null,
            )
            .sanitizedFor(trustSave.player.position, trustSave.player.age),
        activeAcademyWeekRun = null,
      )

    return coordinator.finalizeCompletedMonth(
      save = clearedForMonthEnd,
      startDate = acc.startDate,
      monthLabel = acc.monthLabel,
      seed = acc.seed,
      startEnergy = acc.startEnergy,
      startAttributesSnapshot = acc.startAttributesSnapshot,
      executedTrainingSlots = acc.executedTrainingSlots,
      hadAnyInjuredDays = acc.hadAnyInjuredDays,
      newInjuries = acc.newInjuries,
      recoveredInjuryNames = acc.recoveredInjuryNames,
      majorInjuryLossAttribute = acc.majorInjuryLossAttribute,
      reputationDelta = acc.reputationDelta,
      matchesPlayed = acc.matchesPlayed,
      challengesPlayed = acc.challengesPlayed,
      leagueMatchesAttempted = acc.leagueMatchesAttempted,
      leagueMatchesPlayed = acc.leagueMatchesPlayed,
      leagueMatchSummaries = acc.leagueMatchSummaries,
      monthBigSuccesses = acc.monthBigSuccesses,
      monthFriendsSlots = acc.monthFriendsSlots,
      monthRestSlots = acc.monthRestSlots,
      monthSpentTimeIds = acc.monthSpentTimeIds,
      skippedTrainingAllRest = false, // Weekly team training handles attendance via +1/-2 trust.
      scoutEventsThisMonth = acc.scoutEventsThisMonth,
      bestRatingThisMonth = acc.bestRatingThisMonth,
      savedAtIso = savedAtIso,
    )
  }
}
