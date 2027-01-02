package com.example.domain.logic

import com.example.domain.model.PlayerTally
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveChallengeState
import com.example.domain.model.ActiveProWeekRun
import com.example.domain.model.AttributeChange
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BondStatus
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.CommentContext
import com.example.domain.model.CommentSpeaker
import com.example.domain.model.DAYS_PER_SLOT
import com.example.domain.model.EFFORT_DRILL_ENERGY_COST
import com.example.domain.model.EFFORT_FRIENDS_HAPPINESS_PER_POINT
import com.example.domain.model.EFFORT_REST_ENERGY_RESTORE
import com.example.domain.model.EnergyBand
import com.example.domain.model.FORM_DECAY_DAYS
import com.example.domain.model.FormLevel
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MatchContextType
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthReport
import com.example.domain.model.PRO_AUTOMATIC_TEAM_TRAIN_ENERGY
import com.example.domain.model.PRO_CAREER_END_AGE
import com.example.domain.model.PRO_MATCH_ENERGY_COST
import com.example.domain.model.PRO_NEGLECT_THRESHOLD_WEEKS
import com.example.domain.model.PRO_WEEKLY_ENERGY_RECOVERY
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerBounds
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessage
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.valueOf
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin engine driving Prompt 13: Senior Pro Career after the first contract
 * through the end of the season in which the player turns 23.
 *
 * Aug-May: 1 turn = 1 week (4 planner slots, +25 energy, weekly wages, rival/selection + match).
 * June-July: 1 turn = 1 off-season month (16 slots = 4x weekly plan, +50 energy, full wage, no match).
 */
class ProCareerEngine(
  private val specialSkills: List<SpecialSkill>,
  private val injuryDefinitions: List<InjuryDefinition>,
  private val commentTemplates: List<MonthCommentTemplate>,
  val matchEngine: MatchEngine,
  val stage7Engine: Stage7Engine,
) {
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }

  fun getClubById(save: SaveGame, clubId: String?): ClubDefinition? {
    if (clubId == null) return null
    return save.customClub?.takeIf { it.id == clubId } ?: stage7Engine.getClub(clubId)
  }

  fun getActiveClub(save: SaveGame): ClubDefinition? =
    getClubById(save, save.proCareer?.activeClubId)

  fun getContractClub(save: SaveGame): ClubDefinition? =
    getClubById(save, save.proCareer?.contractClubId)

  fun isTransferWindow(isoDate: String): Boolean {
    val month = Stage7Engine.parseMonth(isoDate)
    return month == 1 || month == 7
  }

  fun canRequestLoan(save: SaveGame): Boolean {
    val pro = save.proCareer ?: return false
    if (pro.careerCompletedAt23 || pro.isFreeAgent || pro.isOnLoan || pro.loanRequestedThisWindow) return false
    if (!isTransferWindow(save.player.gameDate)) return false
    val contractClub = getContractClub(save) ?: return false
    return lowerDivisionClubs(contractClub).isNotEmpty()
  }

  fun canRequestTransfer(save: SaveGame): Boolean {
    val pro = save.proCareer ?: return false
    return !pro.careerCompletedAt23 && !pro.isFreeAgent && !pro.transferRequested
  }

  fun canRefuseToPlay(save: SaveGame): Boolean {
    val pro = save.proCareer ?: return false
    return !pro.careerCompletedAt23 && !pro.isFreeAgent && isTransferWindow(save.player.gameDate) && !pro.refusingToPlay
  }

  /**
   * Generates window transfer offers (Jan/Jul) or monthly free agent offers (while without a club)
   * without duplicating for the current [Player.gameDate].
   */
  fun ensureProOffers(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    val pro = save.proCareer ?: return save
    if (pro.careerCompletedAt23) return save
    val date = save.player.gameDate
    val month = Stage7Engine.parseMonth(date)
    var updatedPro = pro
    val keyAvg = stage7Engine.archetypeKeyAverage(save.player)

    if (pro.isFreeAgent) {
      if (pro.freeAgentOffersGeneratedForDate != date) {
        val eligible =
          stage7Engine.getActiveClubs().filter { club ->
            Stage7Engine.proClubLevel(club) <= keyAvg
          }
        val pool =
          if (eligible.isNotEmpty()) {
            val maxLvl = eligible.maxOf { Stage7Engine.proClubLevel(it) }
            val topBand = eligible.filter { Stage7Engine.proClubLevel(it) >= maxLvl - 4 }
            if (topBand.isNotEmpty()) topBand else eligible
          } else {
            stage7Engine.getActiveClubs().filter { it.tier == ClubTier.C }
          }
        val existingClubs = pro.messages.filter { it.isOffer }.mapNotNull { it.clubId }.toSet()
        val filteredPool = pool.filterNot { it.id in existingClubs }
        val offerCount = rng.nextInt(1, 4).coerceAtMost(filteredPool.size)
        val offers =
          filteredPool.shuffled(rng).take(offerCount).mapIndexed { idx, club ->
            val years = rng.nextInt(2, 5)
            val baseWage = Stage7Engine.proMonthlyWage(club)
            val agentBonus = RelationshipsEngine.agentWageBonusFraction(save)
            val wage = (baseWage * (1.0 + agentBonus)).toLong()
            ProMessage(
              id = "fa_${club.id}_${date}_$idx",
              title = "Contract offer: ${club.name}",
              body = "${club.name} (${Stage7Engine.divisionLabel(club)}) offered a $years-year deal at €$wage/month.",
              type = ProMessageType.FREE_AGENT_OFFER,
              dateLabel = GameCalendar.formatMonthYear(date),
              unread = true,
              clubId = club.id,
              clubName = club.name,
              nationId = club.nationId,
              tier = club.tier,
              midGroup = club.midGroup,
              monthlyWage = wage,
              contractYears = years,
              expiresAtWindowClose = false,
              actionSeed = rng.nextLong(),
            )
          }
        updatedPro =
          updatedPro.copy(
            messages = (offers + updatedPro.messages).take(40),
            freeAgentOffersGeneratedForDate = date,
          )
      }
    } else if (isTransferWindow(date) && pro.windowOffersGeneratedForDate != date) {
      val qualifies = save.currentForm >= FormLevel.GOOD || save.player.reputation >= 40
      if (qualifies) {
        val contractClub = getClubById(save, pro.contractClubId)
        val currentLevel = contractClub?.let { Stage7Engine.proClubLevel(it) } ?: 8
        val excluded = setOfNotNull(pro.activeClubId, pro.parentClubId)
        val candidates =
          stage7Engine.getActiveClubs().filter { club ->
            if (club.id in excluded) return@filter false
            val targetLevel = Stage7Engine.proClubLevel(club)
            when {
              targetLevel == currentLevel -> true
              isOneStepUp(currentLevel, targetLevel) -> keyAvg >= targetLevel
              else -> false
            }
          }
        val count = rng.nextInt(1, 4).coerceAtMost(candidates.size)
        val offers =
          candidates.shuffled(rng).take(count).mapIndexed { idx, club ->
            val years = rng.nextInt(2, 5)
            val baseWage = Stage7Engine.proMonthlyWage(club)
            val agentBonus = RelationshipsEngine.agentWageBonusFraction(save)
            val wage = (baseWage * (1.0 + agentBonus)).toLong()
            ProMessage(
              id = "xfer_${club.id}_${date}_$idx",
              title = "Transfer offer: ${club.name}",
              body = "${club.name} (${Stage7Engine.divisionLabel(club)}) want to sign you for $years years on €$wage/month.",
              type = ProMessageType.TRANSFER_OFFER,
              dateLabel = GameCalendar.formatMonthYear(date),
              unread = true,
              clubId = club.id,
              clubName = club.name,
              nationId = club.nationId,
              tier = club.tier,
              midGroup = club.midGroup,
              monthlyWage = wage,
              contractYears = years,
              expiresAtWindowClose = true,
              actionSeed = rng.nextLong(),
            )
          }
        updatedPro = updatedPro.copy(messages = (offers + updatedPro.messages).take(40))
      }
      updatedPro = updatedPro.copy(windowOffersGeneratedForDate = date)
    }

    if (updatedPro == pro) return save
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      proCareer = updatedPro,
    )
  }

  fun startOrResumeProTurn(
    save: SaveGame,
    savedAtIso: String,
    seed: Long = Random.Default.nextLong(),
  ): SaveGame {
    val withOffers = ensureProOffers(save, savedAtIso, Random(seed xor 0x0F4E25L))
    val pro = withOffers.proCareer ?: return withOffers
    if (pro.careerCompletedAt23) return withOffers

    val prepared =
      if (pro.activeWeekRun != null) {
        withOffers
      } else {
        val player = withOffers.player
        val cleanPlan =
          withOffers.trainingPlan.sanitizedForPosition(
            position = player.position,
            hasActiveJob = false,
            age = player.age,
            isProMode = true,
          )
        val month = Stage7Engine.parseMonth(player.gameDate)
        val isOffSeason = month == 6 || month == 7 || pro.currentWeek == 0
        val recovery =
          if (isOffSeason) com.example.domain.model.MONTHLY_ENERGY_RECOVERY
          else PRO_WEEKLY_ENERGY_RECOVERY
        val recoveredEnergy = (player.energy + recovery).coerceIn(0, 100)
        val snapshot =
          MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)
            .associateWith { key -> player.attributes.valueOf(key)!!.value }
        val weekNum = if (isOffSeason) 0 else pro.currentWeek
        val challengesCount =
          if (isOffSeason) cleanPlan.informalChallengesCount
          else EffortPlannerEngine.countForWeek(cleanPlan.informalChallengesCount, weekNum)
        val label = periodLabel(player.gameDate, weekNum)

        val run =
          ActiveProWeekRun(
            startDate = player.gameDate,
            weekNumber = weekNum,
            periodLabel = label,
            isOffSeason = isOffSeason,
            orderedSlots = emptyList(),
            nextSlotIndex = 0,
            startEnergyAfterRecovery = recoveredEnergy,
            hadAnyInjuredDays = player.injuries.any { it.daysRemaining > 0 },
            startAttributesSnapshot = snapshot,
            seed = seed,
            effortWeeklyApplied = false,
            challengesRemaining = challengesCount,
          )
        withOffers.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          player = player.copy(energy = recoveredEnergy),
          trainingPlan = cleanPlan,
          proCareer = pro.copy(activeWeekRun = run),
        )
      }

    return advanceProRun(prepared, savedAtIso)
  }

  fun advanceProRun(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    while (true) {
      val pro = currentSave.proCareer ?: return currentSave
      val run = pro.activeWeekRun ?: return currentSave
      if (run.pendingChallenge != null || run.pendingMatch != null) return currentSave

      // Step 1: Apply weekly / off-season passive effort and automatic pro club training once per turn.
      if (!run.effortWeeklyApplied) {
        currentSave = applyProEffortStep(currentSave, pro, run, savedAtIso)
        continue
      }

      // Step 2: Launch queued Informal challenges (2 effort pts each, skipped if injured).
      val currentPlayer = currentSave.player
      if (run.challengesRemaining > 0 && currentPlayer.injuries.none { it.daysRemaining > 0 }) {
        val stepRng = Random(run.seed xor ((run.stepCounter + 1L) * 0xBF58476D1CE4E5B9UL.toLong()))
        val keys = MonthSimulator.eligibleKeysFor(currentPlayer.position.isGoalkeeper)
        val attrKey = keys[stepRng.nextInt(keys.size)]
        val attrValue = currentPlayer.attributes.valueOf(attrKey)!!.value
        val target = 3.0 + (currentPlayer.age - 12) * 1.2
        val chance = (50.0 + 4.0 * (attrValue - target)).roundToInt().coerceIn(5, 95)
        val succeeded = stepRng.nextInt(100) < chance
        val happinessMult = if (currentPlayer.happiness < 40) 0.8 else 1.0
        val gain = (if (succeeded) 0.08 else 0.02) * happinessMult
        val repGain = if (succeeded) 1 else 0

        val energyBand = EnergyBand.fromEnergy(currentPlayer.energy)
        val hasIronJoints = hasSkillEffect(currentPlayer, MonthSimulator.EFFECT_FEWER_INJURIES)
        val hasQuickHealer = hasSkillEffect(currentPlayer, MonthSimulator.EFFECT_SHORTER_INJURIES)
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
            val eligible = MonthSimulator.PHYSICAL_ATTRIBUTES.filter { (currentPlayer.attributes.valueOf(it)?.value ?: 1) > 1 }
            if (eligible.isNotEmpty()) majorLoss = eligible[stepRng.nextInt(eligible.size)]
          }
        }

        val challenge =
          ActiveChallengeState(
            challengeId = "pro_chal_${run.weekNumber}_${run.challengesRemaining}_${stepRng.nextInt(1000, 9999)}",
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
          proCareer =
            pro.copy(
              activeWeekRun =
                run.copy(
                  stepCounter = run.stepCounter + 1,
                  pendingChallenge = challenge,
                  challengesRemaining = run.challengesRemaining - 1,
                ),
            ),
        )
      }

      if (run.effortWeeklyApplied) {
        if (!run.isOffSeason && !run.leagueMatchEvaluated) {
          val player = currentSave.player
          val activeClub = getActiveClub(currentSave)
          val matchRng = Random(run.seed xor 0xD6E8FEB86659FD93UL.toLong())

          if (activeClub == null) {
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                proCareer =
                  pro.copy(
                    activeWeekRun =
                      run.copy(
                        leagueMatchEvaluated = true,
                        wasFitForSelection = false,
                        matchSummaryLine = "Free agent: no club match.",
                      ),
                  ),
              )
            continue
          }

          val injured = player.injuries.any { it.daysRemaining > 0 }

          // Advance rival injury state each league week while under contract.
          var rivalBonusActive = false
          var nextRivalWeeks = pro.rivalInjuryWeeksLeft
          val newMsgs = mutableListOf<ProMessage>()
          if (pro.rivalInjuryWeeksLeft > 0) {
            rivalBonusActive = true
            nextRivalWeeks = (pro.rivalInjuryWeeksLeft - 1).coerceAtLeast(0)
          } else if (matchRng.nextDouble() < 0.04) {
            val injWeeks = matchRng.nextInt(2, 9) // 2..8 weeks
            rivalBonusActive = true
            nextRivalWeeks = injWeeks - 1
            newMsgs.add(
              ProMessage(
                id = "rival_inj_${run.startDate}_${run.weekNumber}_${run.stepCounter}",
                title = "Squad news",
                body = "Your rival at ${activeClub.name} picked up an injury and is out for $injWeeks weeks.",
                type = ProMessageType.INFO,
                dateLabel = run.periodLabel,
                unread = true,
              )
            )
          }

          if (injured) {
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                proCareer =
                  pro.copy(
                    rivalInjuryWeeksLeft = nextRivalWeeks,
                    messages = (newMsgs + pro.messages).take(40),
                    activeWeekRun =
                      run.copy(
                        leagueMatchEvaluated = true,
                        wasFitForSelection = false,
                        matchSummaryLine = "Missed match (injured).",
                      ),
                  ),
              )
            continue
          }

          if (pro.refusingToPlay) {
            val updatedFitStarts = (pro.fitWeekStarts + false).takeLast(8)
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                proCareer =
                  pro.copy(
                    rivalInjuryWeeksLeft = nextRivalWeeks,
                    fitWeekStarts = updatedFitStarts,
                    messages = (newMsgs + pro.messages).take(40),
                    activeWeekRun =
                      run.copy(
                        leagueMatchEvaluated = true,
                        wasFitForSelection = true,
                        didStartMatch = false,
                        matchSummaryLine = "Unused: you are refusing to play.",
                      ),
                  ),
              )
            continue
          }

          if (currentSave.coachTrust < 20) {
            val frozenMsgs =
              if (!pro.frozenOutNotified) {
                newMsgs +
                  ProMessage(
                    id = "frozen_${activeClub.id}_${run.startDate}_${run.weekNumber}",
                    title = "Manager notice",
                    body = "You are not in my plans.",
                    type = ProMessageType.INFO,
                    dateLabel = run.periodLabel,
                    unread = true,
                  )
              } else {
                newMsgs
              }
            val updatedFitStarts = (pro.fitWeekStarts + false).takeLast(8)
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                proCareer =
                  pro.copy(
                    rivalInjuryWeeksLeft = nextRivalWeeks,
                    frozenOutNotified = true,
                    fitWeekStarts = updatedFitStarts,
                    messages = (frozenMsgs + pro.messages).take(40),
                    activeWeekRun =
                      run.copy(
                        leagueMatchEvaluated = true,
                        wasFitForSelection = true,
                        didStartMatch = false,
                        matchSummaryLine = "Frozen out by the manager.",
                      ),
                  ),
              )
            continue
          }

          // Selection formula:
          // yourScore = keyAvg + trust/20 + form(-1..+2) - (2 if red energy) + (3 if rival injured)
          // rivalLevel = proClubLevel + (+1..+4)
          val keyAvg = stage7Engine.archetypeKeyAverage(player)
          val formBonus =
            when (currentSave.currentForm) {
              FormLevel.POOR -> -1.0
              FormLevel.AVERAGE -> 0.0
              FormLevel.GOOD -> 1.0
              FormLevel.EXCELLENT -> 2.0
            }
          val energyBand = EnergyBand.fromEnergy(player.energy)
          val energyPenalty = if (energyBand == EnergyBand.RED) 2.0 else 0.0
          val rivalBonus = if (rivalBonusActive) 3.0 else 0.0
          val yourScore = keyAvg + (currentSave.coachTrust / 20.0) + formBonus - energyPenalty + rivalBonus
          val clubLvl = Stage7Engine.proClubLevel(activeClub)
          val rivalLevel = clubLvl + matchRng.nextInt(1, 5)

          val exhausted = player.energy < EnergyBand.EXHAUSTED_BELOW
          val didStart = energyBand != EnergyBand.RED && yourScore >= rivalLevel
          // Prompt 6 rule 5: more cameos if nobody in position is world class or clearly better.
          val rivalWorldClass = rivalLevel >= 15
          val rivalClearlyBetter = rivalLevel - yourScore > 2.0
          val cameoChance =
            when {
              !rivalWorldClass && !rivalClearlyBetter -> 0.65
              !rivalClearlyBetter -> 0.35
              rivalLevel - yourScore <= 3.0 -> 0.15
              else -> 0.0
            }
          val didCameo = !exhausted && !didStart && matchRng.nextDouble() < cameoChance

          if (!didStart && !didCameo) {
            val updatedFitStarts = (pro.fitWeekStarts + false).takeLast(8)
            currentSave =
              currentSave.copy(
                savedAtIso = savedAtIso,
                proCareer =
                  pro.copy(
                    rivalInjuryWeeksLeft = nextRivalWeeks,
                    fitWeekStarts = updatedFitStarts,
                    messages = (newMsgs + pro.messages).take(40),
                    activeWeekRun =
                      run.copy(
                        leagueMatchEvaluated = true,
                        wasFitForSelection = true,
                        didStartMatch = false,
                        matchSummaryLine = "Unused substitute.",
                      ),
                  ),
              )
            continue
          }

          val updatedFitStarts = (pro.fitWeekStarts + didStart).takeLast(8)
          val energyAfter = (player.energy - PRO_MATCH_ENERGY_COST).coerceIn(0, 100)
          val teamStrength = (clubLvl + matchRng.nextInt(-1, 2)).coerceIn(1, 25)
          val oppStrength = (clubLvl + matchRng.nextInt(-1, 2)).coerceIn(1, 25)
          val oppName = stage7Engine.pickOpponentClubName(activeClub, matchRng)
          val matchTitle =
            if (didStart) "${activeClub.name} · Week ${run.weekNumber}"
            else "${activeClub.name} · Week ${run.weekNumber} (Sub)"

          val firstTeamPlayers = currentSave.clubSquad?.playersAt(com.example.domain.model.SquadLevel.FIRST_TEAM).orEmpty()
          val match =
            matchEngine.startMatch(
              matchId = "pro_${run.startDate}_w${run.weekNumber}",
              player = player,
              form = currentSave.currentForm,
              context = MatchContextType.PRO_LEAGUE_MATCH,
              title = matchTitle,
              isFinal = false,
              dayMode = null,
              seed = matchRng.nextLong(),
              isStarter = didStart,
              ageGroup = com.example.domain.model.AgeGroup.U21, // Senior/U21: no rolling subs, max 5.
              coachTrust = currentSave.coachTrust,
              baseEnergyCost = PRO_MATCH_ENERGY_COST,
              scenarioSuccessModifier = currentSave.nextMatchSuccessMod,
              competitionName = Stage7Engine.divisionLabel(activeClub),
              teamName = activeClub.name,
              opponentName = oppName,
              teamStrengthOverride = teamStrength,
              opponentStrengthOverride = oppStrength,
              bootsSuccessModifier = ShopEngine.bestBootsBonus(currentSave),
              teamClubPlayers = firstTeamPlayers,
              teamFormationId = FormationStyle.forClub(activeClub.id).id,
            )

          val paused =
            currentSave.copy(
              savedAtIso = savedAtIso,
              player = player.copy(energy = energyAfter),
              nextMatchSuccessMod = 0,
              proCareer =
                pro.copy(
                  rivalInjuryWeeksLeft = nextRivalWeeks,
                  fitWeekStarts = updatedFitStarts,
                  messages = (newMsgs + pro.messages).take(40),
                  activeWeekRun =
                    run.copy(
                      leagueMatchEvaluated = true,
                      wasFitForSelection = true,
                      didStartMatch = didStart,
                      pendingMatch = match,
                    ),
                ),
            )
          return if (match.finished) acknowledgeProMatchAndContinue(paused, savedAtIso) else paused
        }

        return finalizeProRun(currentSave, savedAtIso)
      }
    }
  }

  private fun applyProEffortStep(
    save: SaveGame,
    pro: ProCareerState,
    run: ActiveProWeekRun,
    savedAtIso: String,
  ): SaveGame {
    var currentSave = save
    val player = currentSave.player
    val plan =
      currentSave.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = false,
        age = player.age,
        isProMode = true,
      )
    val activeClub = getActiveClub(currentSave)
    val placeTier =
      if (activeClub != null) activeClub.tier.toAcademyTier() else AcademyTier.NONE
    val restRestore = EFFORT_REST_ENERGY_RESTORE + ShopEngine.restDayEnergyBonus(currentSave)
    val stepRng = Random(run.seed xor ((run.stepCounter + 1L) * 0xBF58476D1CE4E5B9UL.toLong()))

    val ownedSkills = player.specialSkills.mapNotNull { skillById[it] }
    val boosted = ownedSkills.flatMapTo(mutableSetOf()) { it.bonuses.keys }
    val hasIronJoints = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_FEWER_INJURIES }
    val hasQuickHealer = ownedSkills.any { it.effectId == MonthSimulator.EFFECT_SHORTER_INJURIES }

    var energy = player.energy
    var happiness = player.happiness
    var attrs = player.attributes
    var injuries = player.injuries
    val newInjuries = run.newInjuries.toMutableList()
    val recovered = run.recoveredInjuryNames.toMutableList()
    var hadInjured = run.hadAnyInjuredDays || injuries.any { it.daysRemaining > 0 }
    var majorLoss = run.majorInjuryLossAttribute
    val executedMap = run.executedTrainingSlots.toMutableMap()

    val periodRest =
      if (run.isOffSeason) plan.restPoints
      else EffortPlannerEngine.countForWeek(plan.restPoints, run.weekNumber)
    val periodFriends =
      if (run.isOffSeason) plan.friendsAndFamilyPoints
      else EffortPlannerEngine.countForWeek(plan.friendsAndFamilyPoints, run.weekNumber)

    if (injuries.any { it.daysRemaining > 0 }) {
      hadInjured = true
      energy = (energy + periodRest * restRestore).coerceIn(0, 100)
      happiness = (happiness + (periodRest.coerceAtMost(4) * 2)).coerceIn(0, 100)
      val slotCount = if (run.isOffSeason) 16 else 4
      val closeMult = if (currentSave.relationships.familyStatus == BondStatus.CLOSE) 1.1 else 1.0
      val healRate = DAYS_PER_SLOT * slotCount * closeMult
      val updatedInjuries = mutableListOf<Injury>()
      for (inj in injuries) {
        val remaining = inj.daysRemaining - healRate
        if (remaining <= MonthSimulator.EPSILON) {
          recovered.add(inj.name)
        } else {
          updatedInjuries.add(
            inj.copy(daysRemaining = ceil(remaining - MonthSimulator.EPSILON).toInt().coerceAtLeast(1))
          )
        }
      }
      injuries = updatedInjuries
    } else {
      fun runDrillStep(slotIdx: Int, pts: Int, chosenGrp: AttributeGroup?) {
        if (pts <= 0 || injuries.any { it.daysRemaining > 0 }) return
        val preEnergy = energy
        val band = EnergyBand.fromEnergy(preEnergy)
        if (!StrikerDrillEngine.isEligible(player.position)) {
          val group = chosenGrp ?: EffortPlannerEngine.defaultDrillGroupFor(player.position, slotIdx)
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
        energy = (energy - pts * EFFORT_DRILL_ENERGY_COST).coerceIn(0, 100)
      }

      if (run.isOffSeason) {
        val firstRest = (plan.restPoints + 1) / 2
        val secondRest = plan.restPoints - firstRest
        runDrillStep(0, plan.drill1Points, plan.drill1Group)
        energy = (energy + firstRest * restRestore).coerceIn(0, 100)
        runDrillStep(1, plan.drill2Points, plan.drill2Group)
        energy = (energy + secondRest * restRestore).coerceIn(0, 100)
      } else {
        if (periodRest > 0) {
          energy = (energy + periodRest * restRestore).coerceIn(0, 100)
        }
        val drillSlotIdx =
          when (run.weekNumber) {
            1 -> 0
            3 -> 1
            else -> -1
          }
        if (drillSlotIdx >= 0) {
          val pts = if (drillSlotIdx == 0) plan.drill1Points else plan.drill2Points
          val grp = if (drillSlotIdx == 0) plan.drill1Group else plan.drill2Group
          runDrillStep(drillSlotIdx, pts, grp)
        }
        // Automatic pro club team training (Aug-May, while under contract & healthy).
        if (!pro.isFreeAgent && injuries.none { it.daysRemaining > 0 }) {
          val autoGroups =
            listOf(
              AcademyWeeklyEngine.tuesdayFocusGroup(player.position),
              AcademyWeeklyEngine.thursdayFocusGroup(player.position, run.weekNumber),
            )
          val happinessMult = if (happiness < 40) 0.8 else 1.0
          val band = EnergyBand.fromEnergy(energy)
          for (group in autoGroups) {
            val slotNumber = (executedMap[group] ?: 0) + 1
            executedMap[group] = slotNumber
            val mentorMult =
              if (group == AttributeGroup.MENTALITY && currentSave.relationships.mentor?.status == BondStatus.CLOSE) 1.10
              else 1.0
            for (key in AttributeKey.entries.filter { it.group == group }) {
              val cur = attrs.valueOf(key) ?: continue
              val gain =
                MonthSimulator.computeSlotGain(
                  currentValue = cur.value,
                  group = group,
                  intensityMultiplier = TrainingIntensity.NORMAL.gainMultiplier * 0.35,
                  placeTier = placeTier,
                  hiddenGrowthRate = player.hiddenGrowthRate,
                  randomFactor = stepRng.nextDouble() * 0.4 + 0.8,
                  groupSlotNumber = slotNumber,
                  hasSkillBoost = key in boosted,
                  energyBand = band,
                  specialisedGroup = null,
                ) * happinessMult * mentorMult
              attrs = attrs.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
            }
          }
          energy = (energy - PRO_AUTOMATIC_TEAM_TRAIN_ENERGY).coerceIn(0, 100)
        }
      }
    }

    if (periodFriends > 0) {
      happiness = (happiness + periodFriends * EFFORT_FRIENDS_HAPPINESS_PER_POINT).coerceIn(0, 100)
    }

    currentSave =
      currentSave.copy(
        savedAtIso = savedAtIso,
        player = player.copy(attributes = attrs, energy = energy, happiness = happiness, injuries = injuries),
        relationships =
          currentSave.relationships.copy(
            proMonthHadFriends = currentSave.relationships.proMonthHadFriends || periodFriends > 0,
            proMonthHadRest = currentSave.relationships.proMonthHadRest || periodRest > 0 || periodFriends > 0,
          ),
        proCareer =
          pro.copy(
            activeWeekRun =
              run.copy(
                effortWeeklyApplied = true,
                stepCounter = run.stepCounter + 1,
                executedTrainingSlots = executedMap,
                hadAnyInjuredDays = hadInjured,
                newInjuries = newInjuries,
                recoveredInjuryNames = recovered,
                majorInjuryLossAttribute = majorLoss,
                monthFriendsSlots = run.monthFriendsSlots + periodFriends,
              ),
          ),
      )

    if (periodRest > 0) {
      currentSave = RelationshipsEngine.applyRestSlot(currentSave)
    }
    if (periodFriends > 0) {
      currentSave = RelationshipsEngine.applyFriendsAndFamilyEffort(currentSave, periodFriends)
    }
    return currentSave
  }

  fun acknowledgeProChallengeAndContinue(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val pro = save.proCareer ?: return save
    val run = pro.activeWeekRun ?: return save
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
        proCareer =
          pro.copy(
            activeWeekRun =
              run.copy(
                pendingChallenge = null,
                reputationDelta = run.reputationDelta + challenge.reputationGain,
                challengesPlayed = run.challengesPlayed + 1,
                newInjuries = newInjuries,
                hadAnyInjuredDays = hadInjured,
                majorInjuryLossAttribute = majorLoss,
              ),
          ),
      )
    return advanceProRun(updated, savedAtIso)
  }

  fun acknowledgeProMatchAndContinue(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val pro = save.proCareer ?: return save
    val run = pro.activeWeekRun ?: return save
    val match = run.pendingMatch ?: return save
    if (!match.finished) return save

    var player = save.player
    var attrs = player.attributes
    match.attributeGains.forEach { (key, gain) ->
      val cur = attrs.valueOf(key) ?: return@forEach
      attrs = attrs.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
    }
    var injuries = player.injuries
    val newInjuries = run.newInjuries.toMutableList()
    var hadInjured = run.hadAnyInjuredDays
    var majorLoss = run.majorInjuryLossAttribute
    match.injuredDuringMatch?.let { inj ->
      injuries = injuries + inj
      newInjuries.add(inj)
      hadInjured = true
    }
    match.majorLossDuringMatch?.let { key ->
      val c = attrs.valueOf(key)
      if (c != null && c.value > 1) {
        attrs = attrs.withAttribute(key, AttributeValue(c.value - 1, c.progress))
        majorLoss = key
      }
    }
    val nextEnergy = (player.energy - match.extraEnergyCost + match.energyRefund).coerceIn(0, 100)
    player = player.copy(attributes = attrs, injuries = injuries, energy = nextEnergy)

    val trustDelta = Stage7Engine.trustDeltaForMatchRating(match.rating)
    var nextTrust = (save.coachTrust + trustDelta).coerceIn(0, 100)
    var nextPro =
      pro.copy(
        proMatchesPlayed = pro.proMatchesPlayed + 1,
        proStarts = pro.proStarts + if (run.didStartMatch) 1 else 0,
        proGoals = pro.proGoals + match.goalsScored,
        proAssists = pro.proAssists + match.assists,
        loanMatchRatings = if (pro.isOnLoan) pro.loanMatchRatings + match.rating else pro.loanMatchRatings,
      )
    var nextClubId = save.clubId
    var nextAcademyTier = player.academyTier
    var nextCustomClub = save.customClub
    val summaryPrefix = if (run.didStartMatch) "Started" else "Sub"
    var summaryLine = "$summaryPrefix vs ${match.opponentName}: ${match.teamGoals}–${match.oppGoals} · Rating ${match.rating}"

    // Parent recalls on injury during loan.
    if (nextPro.isOnLoan && match.injuredDuringMatch != null) {
      val parentClub = getClubById(save, nextPro.parentClubId)
      val parentId = nextPro.parentClubId!!
      val parentTier = parentClub?.tier ?: ClubTier.C
      nextPro =
        nextPro.copy(
          activeClubId = parentId,
          parentClubId = null,
          loanEndMonth = null,
          role = ProRole.YOUTH,
          fitWeekStarts = emptyList(),
          loanMatchRatings = emptyList(),
          rivalInjuryWeeksLeft = 0,
          trustLostToInjury = 0,
          frozenOutNotified = false,
          messages =
            (listOf(
              ProMessage(
                id = "recall_inj_${run.startDate}_${run.weekNumber}",
                title = "Loan ended early",
                body = "${parentClub?.name ?: "Your parent club"} recalled you after your injury.",
                type = ProMessageType.INFO,
                dateLabel = run.periodLabel,
                unread = true,
              )
            ) + nextPro.messages).take(40),
        )
      nextTrust = nextPro.parentCoachTrust
      nextClubId = parentId
      nextAcademyTier = parentTier.toAcademyTier()
      nextCustomClub = if (save.customClub?.id == parentId) save.customClub else null
      summaryLine += " · Recalled by ${parentClub?.name ?: "parent club"}"
    }

    var nextTeenRatings = nextPro.teenFirstTeamRatings
    var nextPlayingAgeGroup = save.playingAgeGroup
    var nextInbox = save.inbox
    if (!nextPro.isOnLoan && player.age < 20 && nextPro.activeClubId != null) {
      nextTeenRatings = (nextTeenRatings + match.rating).takeLast(8)
      if (nextTeenRatings.size >= 8 && nextTeenRatings.average() < 6.8 - 1e-9) {
        val avgText = "%.1f".format(nextTeenRatings.average())
        nextTeenRatings = emptyList()
        val club = getClubById(save, nextPro.activeClubId)
        val lowerPool = club?.let { lowerDivisionClubs(it) }.orEmpty()
        val offerLoan = lowerPool.isNotEmpty() && Random(run.seed xor nextPro.proMatchesPlayed.toLong()).nextBoolean()
        if (offerLoan) {
          val loanClub = lowerPool[Random(run.seed xor 0x5A5AL).nextInt(lowerPool.size)]
          val loanOffer =
            ProMessage(
              id = "teen_loan_${loanClub.id}_${run.startDate}_${run.weekNumber}",
              title = "Loan offer: ${loanClub.name}",
              body = "After averaging $avgText over 8 first-team games, ${club?.name ?: "Your club"} are open to sending you on loan to ${loanClub.name} (${Stage7Engine.divisionLabel(loanClub)}) until May.",
              type = ProMessageType.LOAN_OFFER,
              dateLabel = run.periodLabel,
              unread = true,
              clubId = loanClub.id,
              clubName = loanClub.name,
              nationId = loanClub.nationId,
              tier = loanClub.tier,
              midGroup = loanClub.midGroup,
              monthlyWage = nextPro.monthlyWage,
              contractYears = 0,
              expiresAtWindowClose = true,
              actionSeed = run.seed xor 0x3333L,
            )
          nextPro = nextPro.copy(messages = (listOf(loanOffer) + nextPro.messages).take(40))
          summaryLine += " · Offered loan to ${loanClub.name}"
          val seq = nextInbox.nextSequenceNumber
          nextInbox =
            nextInbox.copy(
              messages =
                listOf(
                  com.example.domain.model.InboxMessage(
                    id = "teen_loan_${run.startDate}_$seq",
                    tab = com.example.domain.model.InboxTab.PROFESSIONAL,
                    category = com.example.domain.model.InboxCategory.COACH,
                    sender = "Manager",
                    title = "Loan option after tough run",
                    body = loanOffer.body,
                    dateIso = run.startDate,
                    monthLabel = run.startDate.take(7),
                    unread = true,
                    sequenceNumber = seq,
                  )
                ) + nextInbox.messages,
              nextSequenceNumber = seq + 1L,
            )
        } else {
          nextPlayingAgeGroup = com.example.domain.model.AgeGroup.U21
          val body = "You averaged $avgText over your last 8 first-team games. You're moving back to the U21 squad to regain confidence and rhythm."
          val dropMsg =
            ProMessage(
              id = "teen_u21_${run.startDate}_${run.weekNumber}",
              title = "Moved back to U21 squad",
              body = body,
              type = ProMessageType.INFO,
              dateLabel = run.periodLabel,
              unread = true,
            )
          nextPro =
            nextPro.copy(
              role = ProRole.YOUTH,
              messages = (listOf(dropMsg) + nextPro.messages).take(40),
            )
          summaryLine += " · Dropped back to U21"
          val seq = nextInbox.nextSequenceNumber
          nextInbox =
            nextInbox.copy(
              messages =
                listOf(
                  com.example.domain.model.InboxMessage(
                    id = "teen_u21_${run.startDate}_$seq",
                    tab = com.example.domain.model.InboxTab.PROFESSIONAL,
                    category = com.example.domain.model.InboxCategory.COACH,
                    sender = "Manager",
                    title = "Back to U21 squad",
                    body = body,
                    dateIso = run.startDate,
                    monthLabel = run.startDate.take(7),
                    unread = true,
                    sequenceNumber = seq,
                  )
                ) + nextInbox.messages,
              nextSequenceNumber = seq + 1L,
            )
        }
      }
    }
    nextPro = nextPro.copy(teenFirstTeamRatings = nextTeenRatings)

    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = player.copy(academyTier = nextAcademyTier),
        clubId = nextClubId,
        customClub = nextCustomClub,
        playingAgeGroup = nextPlayingAgeGroup,
        inbox = nextInbox,
        recentMatchRatings = (listOf(match.rating) + save.recentMatchRatings).take(5),
        daysSinceLastMatch = 0,
        coachTrust = nextTrust,
        teammateHarmony = (save.teammateHarmony + match.bigMomentSuccesses).coerceIn(0, 100),
        totalMatchesPlayed = save.totalMatchesPlayed + 1,
        bestMatchRating = maxOf(save.bestMatchRating, match.rating),
        proCareer =
          nextPro.copy(
            activeWeekRun =
              run.copy(
                pendingMatch = null,
                leagueMatchPlayed = true,
                matchSummaryLine = summaryLine,
                monthBigSuccesses = run.monthBigSuccesses + match.bigMomentSuccesses,
                newInjuries = newInjuries,
                hadAnyInjuredDays = hadInjured,
                majorInjuryLossAttribute = majorLoss,
              ),
          ),
      ).recordMatch(match)

    val clubName = getClubById(updated, nextClubId)?.name ?: match.teamName.ifBlank { "Club" }
    val withSquadStats =
      ClubSquadEngine.recordLeagueMatchStats(
        save = updated,
        level = com.example.domain.model.SquadLevel.FIRST_TEAM,
        clubWon = match.teamGoals > match.oppGoals,
        clubDrawn = match.teamGoals == match.oppGoals,
        goalsFor = match.teamGoals,
        goalsAgainst = match.oppGoals,
        userPlayed = true,
        userGoals = match.goalsScored,
        userAssists = match.assists,
        seed = match.seed,
      )
    val withTeamNews =
      InboxEngine.addLeagueMatchTeamNews(
        save = withSquadStats,
        clubName = clubName,
        opponentName = match.opponentName,
        teamGoals = match.teamGoals,
        oppGoals = match.oppGoals,
      )
    return advanceProRun(withTeamNews, savedAtIso)
  }

  private fun finalizeProRun(
    save: SaveGame,
    savedAtIso: String,
  ): SaveGame {
    val pro = save.proCareer ?: return save
    val run = pro.activeWeekRun ?: return save
    var player = save.player
    var attrs = player.attributes
    val rng = Random(run.seed xor 0x2545F4914F6CDD1DUL.toLong())

    // Wages: weekly = monthlyWage / 4 (Aug-May), off-season = monthlyWage (June/July). 0 if free agent.
    // Signed agent takes 5% of wages.
    val grossWage =
      when {
        pro.isFreeAgent -> 0L
        run.isOffSeason -> pro.monthlyWage
        else -> pro.monthlyWage / 4L
      }
    val agentCut = if (save.relationships.agent != null) (grossWage * 5L) / 100L else 0L
    val wageEarned = (grossWage - agentCut).coerceAtLeast(0L)
    val nextMoney = (player.money + wageEarned).coerceAtLeast(0L)

    // Happiness decay: -0.75/week (carry) in Aug-May, -3/month in off-season (-2 if Family Close).
    val decayAmount =
      if (run.isOffSeason) {
        if (save.relationships.familyStatus == BondStatus.CLOSE) 2.0 else 3.0
      } else {
        if (save.relationships.familyStatus == BondStatus.CLOSE) 0.5 else 0.75
      }
    val totalHap = player.happiness + pro.happinessFractionCarry - decayAmount
    val wholeHap = floor(totalHap).toInt().coerceIn(0, 100)
    val nextHapCarry = if (wholeHap <= 0 || wholeHap >= 100) 0.0 else (totalHap - wholeHap)

    // Injury trust adjustment (-1/wk injured, +2/wk fit up to trustLostToInjury).
    var nextTrust = save.coachTrust
    var nextTrustLost = pro.trustLostToInjury
    val currentlyInjured = player.injuries.any { it.daysRemaining > 0 }
    if (!pro.isFreeAgent) {
      if (run.isOffSeason) {
        if (currentlyInjured) {
          nextTrust = (nextTrust - 4).coerceIn(0, 100)
          nextTrustLost += 4
        } else if (!run.hadAnyInjuredDays && nextTrustLost > 0) {
          val rec = minOf(8, nextTrustLost)
          nextTrust = (nextTrust + rec).coerceIn(0, 100)
          nextTrustLost -= rec
        }
      } else {
        if (currentlyInjured) {
          nextTrust = (nextTrust - 1).coerceIn(0, 100)
          nextTrustLost += 1
        } else if (nextTrustLost > 0) {
          val rec = minOf(2, nextTrustLost)
          nextTrust = (nextTrust + rec).coerceIn(0, 100)
          nextTrustLost -= rec
        }
      }
    }

    // Weekly neglect threshold (12 weeks; off-season counts 4 weeks, paused with NO decay if injured).
    val stepWeeks = if (run.isOffSeason) 4 else 1
    val decayScale = if (run.isOffSeason) 1.0 else 0.25
    val updatedNeglect = mutableMapOf<AttributeGroup, Int>()
    for (group in MonthSimulator.eligibleGroupsFor(player.position.isGoalkeeper)) {
      val prevStreak = pro.neglectWeekStreaks[group] ?: 0
      if (run.hadAnyInjuredDays) {
        updatedNeglect[group] = prevStreak
      } else {
        val trainedCount = run.executedTrainingSlots[group] ?: 0
        val nextStreak = if (trainedCount > 0) 0 else prevStreak + stepWeeks
        updatedNeglect[group] = nextStreak
        if (nextStreak >= PRO_NEGLECT_THRESHOLD_WEEKS) {
          val decay = MonthSimulator.neglectDecayFor(group) * decayScale
          for (key in AttributeKey.entries.filter { it.group == group }) {
            val cur = attrs.valueOf(key) ?: continue
            attrs = attrs.withAttribute(key, MonthSimulator.applyNegativeProgress(cur, decay))
          }
        }
      }
    }

    // 90-day inactivity form reset.
    val addDays =
      when {
        run.leagueMatchPlayed -> 0
        run.isOffSeason -> 30
        run.weekNumber % 2 == 0 -> 8
        else -> 7
      }
    val nextDaysSinceMatch = if (run.leagueMatchPlayed) 0 else save.daysSinceLastMatch + addDays
    val nextRecentRatings =
      if (nextDaysSinceMatch >= FORM_DECAY_DAYS) emptyList() else save.recentMatchRatings

    val advancesMonth = run.isOffSeason || run.weekNumber >= 4
    val cleanPlan =
      save.trainingPlan.sanitizedForPosition(
        position = player.position,
        hasActiveJob = false,
        age = player.age,
        isProMode = true,
      )
    val drillResult =
      if (advancesMonth) {
        StrikerDrillEngine.applyMonthlyDrills(
          position = player.position,
          attributes = attrs,
          progress = save.drillProgress,
          drill1Points = cleanPlan.drill1Points,
          drill2Points = cleanPlan.drill2Points,
        )
      } else {
        null
      }
    if (drillResult != null) {
      attrs = drillResult.updatedAttributes
    }

    // Whole-point attribute changes vs start of turn.
    val changes = mutableListOf<AttributeChange>()
    for (key in MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)) {
      val oldVal = run.startAttributesSnapshot[key] ?: continue
      val newVal = attrs.valueOf(key)!!.value
      if (oldVal != newVal) changes.add(AttributeChange(key, oldVal, newVal))
    }

    val notices = mutableListOf<String>()
    var messages = pro.messages.toMutableList()
    var frozenNotified = pro.frozenOutNotified

    val activeClubBeforeAdvance = getClubById(save, pro.activeClubId)
    if (activeClubBeforeAdvance != null && nextTrust < 20 && !frozenNotified) {
      frozenNotified = true
      messages.add(
        0,
        ProMessage(
          id = "frozen_end_${activeClubBeforeAdvance.id}_${run.startDate}_${run.weekNumber}",
          title = "Manager notice",
          body = "You are not in my plans.",
          type = ProMessageType.INFO,
          dateLabel = run.periodLabel,
          unread = true,
        )
      )
    }

    // Calendar step
    var nextIsoDate = run.startDate
    var nextAge = player.age
    var nextWeek = run.weekNumber + 1
    var nextRole = pro.role
    var nextRolesHeld = pro.rolesHeld
    var nextFitStarts = pro.fitWeekStarts
    var nextActiveClubId = pro.activeClubId
    var nextParentClubId = pro.parentClubId
    var nextLoanEndMonth = pro.loanEndMonth
    var nextMonthlyWage = pro.monthlyWage
    var nextLoanRatings = pro.loanMatchRatings
    var nextRivalInjuryWeeks = pro.rivalInjuryWeeksLeft
    var nextRefusing = pro.refusingToPlay
    var nextTransferReq = pro.transferRequested
    var nextLoanReq = pro.loanRequestedThisWindow
    var nextOffSeasonCoachYear = pro.offSeasonCoachRolledYear
    var nextRenewalYear = pro.renewalOfferedForContractEndYear
    var nextSaveClubId = save.clubId
    var nextAcademyTier = player.academyTier
    var nextCustomClub = save.customClub
    var careerDoneAt23 = pro.careerCompletedAt23

    if (advancesMonth) {
      val dateAdvance = GameCalendar.advanceOneMonth(run.startDate)
      nextIsoDate = dateAdvance.nextIsoDate
      nextAge = if (dateAdvance.enteredJanuary) player.age + 1 else player.age
      val monthBefore = Stage7Engine.parseMonth(run.startDate)
      val nextMonth = Stage7Engine.parseMonth(nextIsoDate)
      val nextYear = nextIsoDate.substring(0, 4).toInt()

      // Monthly role update from last 8 fit weeks' start rate.
      if (!run.isOffSeason && nextActiveClubId != null && nextFitStarts.isNotEmpty()) {
        val startRate = nextFitStarts.count { it }.toDouble() / nextFitStarts.size.toDouble()
        val computedRole = roleForStartRate(startRate)
        if (computedRole != nextRole) {
          notices.add("Squad role updated: ${computedRole.displayName}.")
        }
        nextRole = computedRole
        if (computedRole !in nextRolesHeld) {
          nextRolesHeld = nextRolesHeld + computedRole
        }
      }

      // Check end of season in which the player turns 23 (end of May when age >= 23).
      if (monthBefore == 5 && nextAge >= PRO_CAREER_END_AGE) {
        careerDoneAt23 = true
      }

      if (!careerDoneAt23) {
        // End of May: loans end, renewal offers for expiring contracts.
        if (monthBefore == 5) {
          if (nextParentClubId != null) {
            val parentClub = getClubById(save, nextParentClubId)
            val parentId = nextParentClubId!!
            nextActiveClubId = parentId
            nextParentClubId = null
            nextLoanEndMonth = null
            nextTrust = pro.parentCoachTrust
            nextRole = ProRole.YOUTH
            nextFitStarts = emptyList()
            nextLoanRatings = emptyList()
            nextRivalInjuryWeeks = 0
            nextTrustLost = 0
            frozenNotified = false
            nextSaveClubId = parentId
            nextAcademyTier = (parentClub?.tier ?: ClubTier.C).toAcademyTier()
            nextCustomClub = if (save.customClub?.id == parentId) save.customClub else null
            val note = "Loan ended — returned to ${parentClub?.name ?: "parent club"}."
            notices.add(note)
            messages.add(
              0,
              ProMessage(
                id = "loan_end_${parentId}_$nextIsoDate",
                title = "Loan spell ended",
                body = note,
                type = ProMessageType.INFO,
                dateLabel = GameCalendar.formatMonthYear(nextIsoDate),
                unread = true,
              )
            )
          }

          // Final-year renewal offer (contractEndYear <= nextYear and trust >= 45).
          val contractClub = getClubById(save, nextActiveClubId)
          if (contractClub != null && pro.contractEndYear <= nextYear && nextRenewalYear != pro.contractEndYear) {
            nextRenewalYear = pro.contractEndYear
            if (nextTrust >= 45) {
              val years = rng.nextInt(2, 5)
              val baseWage = Stage7Engine.proMonthlyWage(contractClub)
              val agentBonus = RelationshipsEngine.agentWageBonusFraction(save)
              val wage = (baseWage * (1.0 + agentBonus)).toLong()
              messages.add(
                0,
                ProMessage(
                  id = "renew_${contractClub.id}_$nextYear",
                  title = "Contract renewal offer",
                  body = "${contractClub.name} offered a $years-year extension on €$wage/month.",
                  type = ProMessageType.RENEWAL_OFFER,
                  dateLabel = GameCalendar.formatMonthYear(nextIsoDate),
                  unread = true,
                  clubId = contractClub.id,
                  clubName = contractClub.name,
                  nationId = contractClub.nationId,
                  tier = contractClub.tier,
                  midGroup = contractClub.midGroup,
                  monthlyWage = wage,
                  contractYears = years,
                  expiresAtWindowClose = false,
                  actionSeed = rng.nextLong(),
                )
              )
              notices.add("${contractClub.name} offered you a contract renewal.")
            } else {
              notices.add("${contractClub.name} did not offer a contract renewal.")
            }
          }
        }

        // Entering June or finishing June -> Off-season 25% new manager roll (once per year).
        if ((nextMonth == 6 || monthBefore == 6) && nextOffSeasonCoachYear != nextYear && nextActiveClubId != null) {
          nextOffSeasonCoachYear = nextYear
          if (rng.nextDouble() < 0.25) {
            val club = getClubById(save, nextActiveClubId)
            nextTrust = Stage7Engine.newCoachTrust(player.reputation)
            nextTrustLost = 0
            frozenNotified = false
            val msg = "${club?.name ?: "Your club"} appointed a new manager."
            notices.add(msg)
            messages.add(
              0,
              ProMessage(
                id = "new_mgr_${nextActiveClubId}_$nextYear",
                title = "Managerial change",
                body = msg,
                type = ProMessageType.INFO,
                dateLabel = GameCalendar.formatMonthYear(nextIsoDate),
                unread = true,
              )
            )
          }
        }

        // End of June -> entering July: Contracts expire if contractEndYear <= nextYear.
        if (monthBefore == 6 && nextActiveClubId != null && pro.contractEndYear <= nextYear) {
          val expiredClub = getClubById(save, nextActiveClubId)
          nextActiveClubId = null
          nextParentClubId = null
          nextLoanEndMonth = null
          nextMonthlyWage = 0L
          nextRole = ProRole.YOUTH
          nextFitStarts = emptyList()
          nextLoanRatings = emptyList()
          nextRivalInjuryWeeks = 0
          nextTrustLost = 0
          nextRefusing = false
          nextTransferReq = false
          nextLoanReq = false
          frozenNotified = false
          nextSaveClubId = null
          nextAcademyTier = AcademyTier.NONE
          nextCustomClub = null
          messages.removeAll { it.isOffer }
          val note = "Your contract with ${expiredClub?.name ?: "your club"} expired. You are now a free agent."
          notices.add(note)
          messages.add(
            0,
            ProMessage(
              id = "expired_$nextIsoDate",
              title = "Contract expired",
              body = note,
              type = ProMessageType.INFO,
              dateLabel = GameCalendar.formatMonthYear(nextIsoDate),
              unread = true,
            )
          )
        }

        // Entering January while on loan -> 50% recall if rating avg >= 7.3.
        if (dateAdvance.enteredJanuary && nextParentClubId != null && nextLoanRatings.isNotEmpty() && nextLoanRatings.average() >= 7.3) {
          if (rng.nextDouble() < 0.50) {
            val parentClub = getClubById(save, nextParentClubId)
            val parentId = nextParentClubId!!
            nextActiveClubId = parentId
            nextParentClubId = null
            nextLoanEndMonth = null
            nextTrust = pro.parentCoachTrust
            nextRole = ProRole.YOUTH
            nextFitStarts = emptyList()
            nextLoanRatings = emptyList()
            nextRivalInjuryWeeks = 0
            nextTrustLost = 0
            frozenNotified = false
            nextSaveClubId = parentId
            nextAcademyTier = (parentClub?.tier ?: ClubTier.C).toAcademyTier()
            nextCustomClub = if (save.customClub?.id == parentId) save.customClub else null
            val note = "${parentClub?.name ?: "Parent club"} recalled you from loan after strong performances."
            notices.add(note)
            messages.add(
              0,
              ProMessage(
                id = "recall_jan_${parentId}_$nextIsoDate",
                title = "Loan recall",
                body = note,
                type = ProMessageType.INFO,
                dateLabel = GameCalendar.formatMonthYear(nextIsoDate),
                unread = true,
              )
            )
          }
        }

        // Transfer window close (leaving Jan or July).
        if (monthBefore == 1 || monthBefore == 7) {
          messages.removeAll { it.expiresAtWindowClose }
          nextRefusing = false
          nextTransferReq = false
          nextLoanReq = false
        }
      }

      nextWeek = if (nextMonth == 6 || nextMonth == 7) 0 else 1
    }

    val speaker = if (nextActiveClubId == null) CommentSpeaker.SELF else CommentSpeaker.COACH
    val context =
      when {
        run.hadAnyInjuredDays -> CommentContext.INJURED
        player.energy < 30 -> CommentContext.TIRED
        changes.any { it.delta > 0 } -> CommentContext.PROGRESS
        else -> CommentContext.NO_PROGRESS
      }
    val commentText = pickComment(speaker, context, rng)

    val updatedPlayer =
      player.copy(
        age = nextAge,
        gameDate = nextIsoDate,
        attributes = attrs,
        money = nextMoney,
        happiness = wholeHap,
        academyTier = nextAcademyTier,
      )

    val updatedPro =
      pro.copy(
        activeClubId = nextActiveClubId,
        parentClubId = nextParentClubId,
        loanEndMonth = nextLoanEndMonth,
        monthlyWage = nextMonthlyWage,
        role = nextRole,
        currentWeek = nextWeek,
        introCompleted = true,
        careerCompletedAt23 = careerDoneAt23,
        neglectWeekStreaks = updatedNeglect,
        fitWeekStarts = nextFitStarts,
        loanMatchRatings = nextLoanRatings,
        rivalInjuryWeeksLeft = nextRivalInjuryWeeks,
        trustLostToInjury = nextTrustLost,
        refusingToPlay = nextRefusing,
        transferRequested = nextTransferReq,
        loanRequestedThisWindow = nextLoanReq,
        frozenOutNotified = frozenNotified,
        offSeasonCoachRolledYear = nextOffSeasonCoachYear,
        renewalOfferedForContractEndYear = nextRenewalYear,
        messages = messages.take(40),
        rolesHeld = nextRolesHeld,
        happinessFractionCarry = nextHapCarry,
        activeWeekRun = null,
      )

    val matchSummaries = listOfNotNull(run.matchSummaryLine)
    val report =
      MonthReport(
        monthLabel = run.periodLabel,
        previousDate = run.startDate,
        newDate = nextIsoDate,
        ageAfter = nextAge,
        startEnergy = run.startEnergyAfterRecovery,
        endEnergy = updatedPlayer.energy,
        attributeChanges = changes,
        newInjuries = run.newInjuries,
        recoveredInjuryNames = run.recoveredInjuryNames,
        majorInjuryLossAttribute = run.majorInjuryLossAttribute,
        comment = commentText,
        isSelfComment = speaker == CommentSpeaker.SELF,
        moneyDelta = wageEarned,
        allowanceEarned = 0L,
        jobPayEarned = wageEarned,
        schoolAfter = null,
        happinessAfter = updatedPlayer.happiness,
        reputationDelta = run.reputationDelta,
        matchesPlayed = 0,
        challengesPlayed = run.challengesPlayed,
        reportCard = null,
        leagueMatchesPlayed = if (run.leagueMatchPlayed) 1 else 0,
        leagueMatchSummaries = matchSummaries,
        stage7Notices = notices,
        isProReport = true,
        tally = save.monthTally,
        drillSummaries = drillResult?.summaries ?: emptyList(),
      )

    val (nextShopState, bootNotices) =
      if (advancesMonth) ShopEngine.advanceMonthBootsWear(save.shopState)
      else save.shopState to emptyList()
    val finalReport =
      if (careerDoneAt23) null
      else report.copy(stage7Notices = report.stage7Notices + bootNotices)

    val baseSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = updatedPlayer,
        clubId = nextSaveClubId,
        customClub = nextCustomClub,
        coachTrust = nextTrust,
        recentMatchRatings = nextRecentRatings,
        daysSinceLastMatch = nextDaysSinceMatch,
        lastMonthReport = finalReport,
        showingMonthReport = !careerDoneAt23,
        proCareer = updatedPro,
        shopState = nextShopState,
        drillProgress = drillResult?.clearedProgress ?: save.drillProgress,
      ).let { closed ->
        // A week run only closes the month (and maybe the season) when the calendar month changes.
        if (!advancesMonth) {
          closed
        } else {
          val month = run.startDate.split('-')[1].toInt()
          val monthKey = run.startDate.take(7)
          val relHandled =
            if (closed.relationships.proLastDecayMonthKey != monthKey) {
              val (afterRel, relNotices) =
                RelationshipsEngine.applyMonthlyDecayAndChecks(
                  save = closed,
                  hadRest = closed.relationships.proMonthHadRest,
                  hadFriends = closed.relationships.proMonthHadFriends,
                  spentTimeIds = closed.relationships.proMonthSpentTimeIds.toSet(),
                  lastMonthForm = closed.currentForm,
                  keyAttributeAverage = 0.0,
                  clubLevelNeeded = 99.0,
                  rng = rng,
                )
              afterRel.copy(
                relationships =
                  afterRel.relationships.copy(
                    proMonthHadRest = false,
                    proMonthHadFriends = false,
                    proMonthSpentTimeIds = emptyList(),
                    proLastDecayMonthKey = monthKey,
                  ),
                lastMonthReport = afterRel.lastMonthReport?.copy(stage7Notices = afterRel.lastMonthReport.stage7Notices + relNotices),
              )
            } else {
              closed
            }
          val (withSponsor, sponsorEarned) = InboxEngine.payMonthlySponsor(relHandled)
          val sponsorNotices =
            if (sponsorEarned > 0L) listOf("Sponsor deal paid €$sponsorEarned.") else emptyList()
          val withInbox =
            InboxEngine.generateMonthlyMessages(
              save = withSponsor.copy(
                lastMonthReport = withSponsor.lastMonthReport?.copy(
                  stage7Notices = withSponsor.lastMonthReport.stage7Notices + sponsorNotices,
                  moneyDelta = (withSponsor.lastMonthReport.moneyDelta) + sponsorEarned,
                )
              ),
              teamNewsLine = null,
              recoveredInjuryNames = run.recoveredInjuryNames,
              rng = rng,
            )
          val rolledSquad =
            if (month != SeasonAwards.SEASON_END_MONTH) {
              withInbox.copy(monthTally = PlayerTally())
            } else {
              val (archived, record) =
                SeasonAwards.closeSeason(withInbox, run.startDate.substringBefore('-').toInt(), "Senior football", isPro = true)
              ClubSquadEngine.startNewSeasonForSquad(
                archived.copy(monthTally = PlayerTally(), lastMonthReport = archived.lastMonthReport?.copy(season = record))
              )
            }
          val nextMonthNum = rolledSquad.player.gameDate.substring(5, 7).toIntOrNull()
          val clubNow = getClubById(rolledSquad, rolledSquad.proCareer?.activeClubId ?: rolledSquad.clubId)
          val aged = if (nextMonthNum == 1) ClubSquadEngine.ageSquadForNewYear(rolledSquad) else rolledSquad
          val ensured = ClubSquadEngine.ensureClubSquad(aged, clubNow)
          ClubSquadEngine.updateMarketValuesIfDue(ensured, clubNow)
        }
      }

    return if (careerDoneAt23) {
      baseSave
    } else if (advancesMonth) {
      ensureProOffers(baseSave, savedAtIso, rng)
    } else {
      baseSave
    }
  }

  fun markInfoMessagesRead(save: SaveGame, savedAtIso: String): SaveGame {
    val pro = save.proCareer ?: return save
    if (pro.messages.none { !it.isOffer && it.unread }) return save
    val updated = pro.messages.map { if (!it.isOffer) it.copy(unread = false) else it }
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      proCareer = pro.copy(messages = updated),
    )
  }

  fun declineOfferMessage(save: SaveGame, messageId: String, savedAtIso: String): SaveGame {
    val pro = save.proCareer ?: return save
    val target = pro.messages.firstOrNull { it.id == messageId } ?: return save
    if (!target.isOffer) return save
    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      proCareer = pro.copy(messages = pro.messages.filterNot { it.id == messageId }),
    )
  }

  data class ProActionResult(
    val updatedSave: SaveGame,
    val feedback: String,
  )

  fun requestLoan(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): ProActionResult {
    val pro = save.proCareer ?: return ProActionResult(save, "Not in pro career.")
    if (!isTransferWindow(save.player.gameDate)) {
      return ProActionResult(save, "Loans can only be requested during January or July.")
    }
    if (pro.isFreeAgent || pro.isOnLoan) {
      return ProActionResult(save, "Loan request is unavailable right now.")
    }
    if (pro.loanRequestedThisWindow) {
      return ProActionResult(save, "You already asked for a loan this window.")
    }
    val club = getContractClub(save) ?: return ProActionResult(save, "No contract club.")
    val lowerPool = lowerDivisionClubs(club)
    if (lowerPool.isEmpty()) {
      return ProActionResult(save, "There is no lower division available for a loan.")
    }

    val acceptChance =
      when (pro.role) {
        ProRole.YOUTH, ProRole.BACKUP -> 0.80
        ProRole.ROTATION -> 0.30
        ProRole.STARTER -> 0.0
      }
    val accepted = rng.nextDouble() < acceptChance
    val trustCost = if (accepted) 3 else 8 // -3 on ask, -5 more if refused
    val nextTrust = (save.coachTrust - trustCost).coerceIn(0, 100)
    var frozen = pro.frozenOutNotified
    val msgs = pro.messages.toMutableList()
    val dateLabel = GameCalendar.formatMonthYear(save.player.gameDate)

    if (accepted) {
      val count = rng.nextInt(1, 4).coerceAtMost(lowerPool.size)
      val offers =
        lowerPool.shuffled(rng).take(count).mapIndexed { idx, loanClub ->
          ProMessage(
            id = "loan_${loanClub.id}_${save.player.gameDate}_$idx",
            title = "Loan offer: ${loanClub.name}",
            body = "${loanClub.name} (${Stage7Engine.divisionLabel(loanClub)}) want you on loan until May.",
            type = ProMessageType.LOAN_OFFER,
            dateLabel = dateLabel,
            unread = true,
            clubId = loanClub.id,
            clubName = loanClub.name,
            nationId = loanClub.nationId,
            tier = loanClub.tier,
            midGroup = loanClub.midGroup,
            monthlyWage = pro.monthlyWage,
            contractYears = 0,
            expiresAtWindowClose = true,
            actionSeed = rng.nextLong(),
          )
        }
      msgs.addAll(0, offers)
    } else {
      msgs.add(
        0,
        ProMessage(
          id = "loan_refused_${save.player.gameDate}",
          title = "Loan request refused",
          body = "${club.name} refused your loan request (-8 coach trust).",
          type = ProMessageType.INFO,
          dateLabel = dateLabel,
          unread = true,
        )
      )
    }

    if (nextTrust < 20 && !frozen) {
      frozen = true
      msgs.add(
        0,
        ProMessage(
          id = "frozen_loan_${club.id}_${save.player.gameDate}",
          title = "Manager notice",
          body = "You are not in my plans.",
          type = ProMessageType.INFO,
          dateLabel = dateLabel,
          unread = true,
        )
      )
    }

    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        coachTrust = nextTrust,
        proCareer =
          pro.copy(
            loanRequestedThisWindow = true,
            frozenOutNotified = frozen,
            messages = msgs.take(40),
          ),
      )
    val feedback =
      if (accepted) "Manager approved a loan move (-3 trust). Check your offers."
      else "Manager turned down your loan request (-8 trust)."
    return ProActionResult(updated, feedback)
  }

  fun requestTransfer(save: SaveGame, savedAtIso: String): ProActionResult {
    val pro = save.proCareer ?: return ProActionResult(save, "Not in pro career.")
    if (pro.isFreeAgent || pro.transferRequested) {
      return ProActionResult(save, "Transfer request unavailable.")
    }
    val nextTrust = (save.coachTrust - 10).coerceIn(0, 100)
    val msgs = pro.messages.toMutableList()
    var frozen = pro.frozenOutNotified
    val dateLabel = GameCalendar.formatMonthYear(save.player.gameDate)
    msgs.add(
      0,
      ProMessage(
        id = "xfer_req_${save.player.gameDate}",
        title = "Transfer request logged",
        body = "You handed in a transfer request (-10 trust, +30% chance club approves an exit).",
        type = ProMessageType.INFO,
        dateLabel = dateLabel,
        unread = true,
      )
    )
    if (nextTrust < 20 && !frozen) {
      frozen = true
      msgs.add(
        0,
        ProMessage(
          id = "frozen_xfer_${save.player.gameDate}",
          title = "Manager notice",
          body = "You are not in my plans.",
          type = ProMessageType.INFO,
          dateLabel = dateLabel,
          unread = true,
        )
      )
    }
    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        coachTrust = nextTrust,
        proCareer =
          pro.copy(
            transferRequested = true,
            frozenOutNotified = frozen,
            messages = msgs.take(40),
          ),
      )
    return ProActionResult(updated, "Transfer request submitted (-10 coach trust).")
  }

  fun refuseToPlay(save: SaveGame, savedAtIso: String): ProActionResult {
    val pro = save.proCareer ?: return ProActionResult(save, "Not in pro career.")
    if (!isTransferWindow(save.player.gameDate) || pro.isFreeAgent || pro.refusingToPlay) {
      return ProActionResult(save, "Refusing to play is only available during an active window while under contract.")
    }
    val nextRep = (save.player.reputation - 5).coerceIn(0, 100)
    val dateLabel = GameCalendar.formatMonthYear(save.player.gameDate)
    val msg =
      ProMessage(
        id = "refuse_${save.player.gameDate}",
        title = "Refusing to play",
        body = "You refused to play until the window closes (-5 reputation, +20% club transfer approval).",
        type = ProMessageType.INFO,
        dateLabel = dateLabel,
        unread = true,
      )
    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = save.player.copy(reputation = nextRep),
        proCareer =
          pro.copy(
            refusingToPlay = true,
            messages = (listOf(msg) + pro.messages).take(40),
          ),
      )
    return ProActionResult(updated, "Refusing to play until window closes (-5 reputation).")
  }

  fun acceptOfferMessage(
    save: SaveGame,
    messageId: String,
    savedAtIso: String,
  ): ProActionResult {
    val pro = save.proCareer ?: return ProActionResult(save, "Not in pro career.")
    val msg = pro.messages.firstOrNull { it.id == messageId } ?: return ProActionResult(save, "Offer no longer exists.")
    if (!msg.isOffer) return ProActionResult(save, "This message is not an offer.")

    val targetClubId = msg.clubId ?: return ProActionResult(save, "Invalid club offer.")
    val targetClub = getClubById(save, targetClubId)
    val targetName = msg.clubName ?: targetClub?.name ?: "Club"
    val targetTier = msg.tier ?: targetClub?.tier ?: ClubTier.C
    val targetLevel =
      targetClub?.let { Stage7Engine.proClubLevel(it) }
        ?: Stage7Engine.proLevelForTier(targetTier, msg.midGroup.takeIf { msg.nationId == "england" })
    val dateLabel = GameCalendar.formatMonthYear(save.player.gameDate)

    when (msg.type) {
      ProMessageType.INFO -> return ProActionResult(save, "")
      ProMessageType.RENEWAL_OFFER -> {
        val years = msg.contractYears.coerceIn(2, 4)
        val newEndYear = maxOf(pro.contractEndYear + years, Stage7Engine.contractEndYear(save.player.gameDate, years))
        val remaining = pro.messages.filterNot { it.type == ProMessageType.RENEWAL_OFFER }
        val info =
          ProMessage(
            id = "renewed_${targetClubId}_${save.player.gameDate}",
            title = "Contract extended",
            body = "Signed a $years-year renewal with $targetName until June $newEndYear (€${msg.monthlyWage}/month).",
            type = ProMessageType.INFO,
            dateLabel = dateLabel,
            unread = false,
          )
        val updated =
          save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            proCareer =
              pro.copy(
                monthlyWage = msg.monthlyWage,
                contractEndYear = newEndYear,
                messages = (listOf(info) + remaining).take(40),
              ),
          )
        return ProActionResult(updated, "Signed renewal with $targetName until June $newEndYear.")
      }
      ProMessageType.LOAN_OFFER -> {
        val parentId = pro.contractClubId ?: return ProActionResult(save, "No parent club.")
        val updatedClubs =
          if (targetName in pro.clubsPlayedFor) pro.clubsPlayedFor else pro.clubsPlayedFor + targetName
        val remaining = pro.messages.filterNot { it.isOffer }
        val info =
          ProMessage(
            id = "loan_joined_${targetClubId}_${save.player.gameDate}",
            title = "Joined $targetName on loan",
            body = "Moved on loan to $targetName until end of May.",
            type = ProMessageType.INFO,
            dateLabel = dateLabel,
            unread = false,
          )
        val newTrust = Stage7Engine.newCoachTrust(save.player.reputation)
        val updated =
          save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            clubId = targetClubId,
            customClub = null,
            coachTrust = newTrust,
            player = save.player.copy(academyTier = targetTier.toAcademyTier()),
            proCareer =
              pro.copy(
                activeClubId = targetClubId,
                parentClubId = parentId,
                loanEndMonth = 5,
                parentCoachTrust = save.coachTrust,
                role = ProRole.YOUTH,
                fitWeekStarts = emptyList(),
                loanMatchRatings = emptyList(),
                rivalInjuryWeeksLeft = 0,
                trustLostToInjury = 0,
                frozenOutNotified = false,
                clubsPlayedFor = updatedClubs,
                messages = (listOf(info) + remaining).take(40),
              ),
          )
        return ProActionResult(updated, "Joined $targetName on loan until May.")
      }
      ProMessageType.TRANSFER_OFFER -> {
        // Parent/current club acceptance roll.
        val contractClub = getContractClub(save)
        val baseChance =
          when (pro.role) {
            ProRole.YOUTH, ProRole.BACKUP -> 0.80
            ProRole.ROTATION, ProRole.STARTER -> 0.30
          }
        val bonus = (if (pro.transferRequested) 0.30 else 0.0) + (if (pro.refusingToPlay) 0.20 else 0.0)
        val acceptProb = (baseChance + bonus).coerceIn(0.0, 1.0)
        val rollSeed =
          msg.actionSeed xor
            (if (pro.transferRequested) 0x1111L else 0L) xor
            (if (pro.refusingToPlay) 0x2222L else 0L)
        val accepted = Random(rollSeed).nextDouble() < acceptProb
        if (!accepted) {
          val blockedMsg =
            ProMessage(
              id = "xfer_blocked_${targetClubId}_${save.player.gameDate}",
              title = "Transfer blocked",
              body = "${contractClub?.name ?: "Your club"} refused to sell you to $targetName.",
              type = ProMessageType.INFO,
              dateLabel = dateLabel,
              unread = true,
            )
          val updated =
            save.copy(
              schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
              savedAtIso = savedAtIso,
              proCareer =
                pro.copy(
                  messages = (listOf(blockedMsg) + pro.messages.filterNot { it.id == msg.id }).take(40),
                ),
            )
          return ProActionResult(updated, "${contractClub?.name ?: "Your club"} blocked the transfer to $targetName.")
        }

        return completePermanentSigning(
          save = save,
          pro = pro,
          targetClubId = targetClubId,
          targetName = targetName,
          targetTier = targetTier,
          targetLevel = targetLevel,
          monthlyWage = msg.monthlyWage,
          contractYears = msg.contractYears,
          dateLabel = dateLabel,
          savedAtIso = savedAtIso,
        )
      }
      ProMessageType.FREE_AGENT_OFFER -> {
        return completePermanentSigning(
          save = save,
          pro = pro,
          targetClubId = targetClubId,
          targetName = targetName,
          targetTier = targetTier,
          targetLevel = targetLevel,
          monthlyWage = msg.monthlyWage,
          contractYears = msg.contractYears,
          dateLabel = dateLabel,
          savedAtIso = savedAtIso,
        )
      }
    }
  }

  private fun completePermanentSigning(
    save: SaveGame,
    pro: ProCareerState,
    targetClubId: String,
    targetName: String,
    targetTier: ClubTier,
    targetLevel: Int,
    monthlyWage: Long,
    contractYears: Int,
    dateLabel: String,
    savedAtIso: String,
  ): ProActionResult {
    val years = contractYears.coerceIn(2, 4)
    val endYear = Stage7Engine.contractEndYear(save.player.gameDate, years)
    val updatedClubs =
      if (targetName in pro.clubsPlayedFor) pro.clubsPlayedFor else pro.clubsPlayedFor + targetName
    val newHighestTier =
      if (pro.highestTierReached == null || targetTier.levelOffset > pro.highestTierReached.levelOffset) {
        targetTier
      } else {
        pro.highestTierReached
      }
    val newHighestLevel = maxOf(pro.highestLevelReached, targetLevel)
    val newTrust = Stage7Engine.newCoachTrust(save.player.reputation)
    val remaining = pro.messages.filterNot { it.isOffer }
    val signedNotice =
      ProMessage(
        id = "signed_${targetClubId}_${save.player.gameDate}",
        title = "Signed for $targetName",
        body = "Signed a $years-year contract at $targetName on €$monthlyWage/month until June $endYear.",
        type = ProMessageType.INFO,
        dateLabel = dateLabel,
        unread = false,
      )
    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        clubId = targetClubId,
        customClub = null,
        coachTrust = newTrust,
        player = save.player.copy(academyTier = targetTier.toAcademyTier()),
        proCareer =
          pro.copy(
            activeClubId = targetClubId,
            parentClubId = null,
            loanEndMonth = null,
            monthlyWage = monthlyWage,
            contractEndYear = endYear,
            role = ProRole.YOUTH,
            fitWeekStarts = emptyList(),
            loanMatchRatings = emptyList(),
            rivalInjuryWeeksLeft = 0,
            trustLostToInjury = 0,
            refusingToPlay = false,
            transferRequested = false,
            loanRequestedThisWindow = false,
            frozenOutNotified = false,
            clubsPlayedFor = updatedClubs,
            highestTierReached = newHighestTier,
            highestLevelReached = newHighestLevel,
            messages = (listOf(signedNotice) + remaining).take(40),
          ),
      )
    return ProActionResult(updated, "Signed for $targetName until June $endYear.")
  }

  private fun lowerDivisionClubs(club: ClubDefinition): List<ClubDefinition> {
    val active = stage7Engine.getActiveClubs()
    val currentLevel = Stage7Engine.proClubLevel(club)
    val targetLevel =
      when (currentLevel) {
        15 -> if (club.nationId == "england") 12 else 12
        12 -> if (club.nationId == "england") 11 else 8
        11 -> 8
        else -> return emptyList()
      }
    // Prefer same-nation lower division clubs; fall back to any active club at target level.
    val sameNation =
      active.filter {
        it.id != club.id &&
          it.nationId == club.nationId &&
          Stage7Engine.proClubLevel(it) == targetLevel
      }
    if (sameNation.isNotEmpty()) return sameNation
    return active.filter {
      it.id != club.id && Stage7Engine.proClubLevel(it) == targetLevel
    }
  }

  private fun isOneStepUp(currentLevel: Int, candidateLevel: Int): Boolean =
    when (currentLevel) {
      8 -> candidateLevel == 11 || candidateLevel == 12
      11 -> candidateLevel == 12
      12 -> candidateLevel == 15
      else -> false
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
    fun roleForStartRate(rateFraction: Double): ProRole {
      val pct = (rateFraction * 100.0).roundToInt()
      return when {
        pct >= 70 -> ProRole.STARTER
        pct >= 40 -> ProRole.ROTATION
        pct >= 10 -> ProRole.BACKUP
        else -> ProRole.YOUTH
      }
    }

    fun periodLabel(isoDate: String, currentWeek: Int): String {
      val month = Stage7Engine.parseMonth(isoDate)
      val base = GameCalendar.formatMonthYear(isoDate)
      return if (month == 6 || month == 7 || currentWeek == 0) {
        "$base · Off-season"
      } else {
        "$base · Week $currentWeek/4"
      }
    }

    fun interleavePlanSlotsN(slots: List<PlanSlot>): List<PlanSlot> {
      val total = slots.size
      if (total <= 1) return slots.toList()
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
