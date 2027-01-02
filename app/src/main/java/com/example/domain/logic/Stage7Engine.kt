package com.example.domain.logic

import com.example.domain.model.ACADEMY_RELEASE_AGE
import com.example.domain.model.AcademyGameEntry
import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveChallengeState
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.ActiveTrialState
import com.example.domain.model.AgeGroup
import com.example.domain.model.Archetype
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.ClubTier
import com.example.domain.model.ContractSummary
import com.example.domain.model.DEFAULT_MIN_PRO_AGE
import com.example.domain.model.ENGLAND_MIN_PRO_AGE
import com.example.domain.model.EnergyBand
import com.example.domain.model.ForeignWatchEntry
import com.example.domain.model.FormLevel
import com.example.domain.model.INVITE_VALID_MONTHS
import com.example.domain.model.InboxCategory
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxState
import com.example.domain.model.InboxTab
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.MomentGroup
import com.example.domain.model.PROMISE_AGE
import com.example.domain.model.Player
import com.example.domain.model.Position
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessage
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.SpecialSkill
import com.example.domain.model.TRIAL_DAY_ENERGY_COST
import com.example.domain.model.TRIAL_RETRY_MONTHS
import com.example.domain.model.TrialOpportunity
import com.example.domain.model.valueOf
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

data class ScoutRollOutcome(
  val scouted: Boolean,
  val passed: Boolean,
  val club: ClubDefinition? = null,
  val invite: TrialOpportunity? = null,
  val foreignWatch: ForeignWatchEntry? = null,
  val notice: String? = null,
)

enum class LeagueSelectionOutcome {
  START,
  CAMEO,
  SKIPPED,
  COACH_RESTED,
}

enum class AskForMoreOutcome {
  RAISED,
  UNCHANGED,
  WITHDRAWN,
}

data class AskForMoreResult(
  val outcome: AskForMoreOutcome,
  val updatedSave: SaveGame,
  val message: String,
)

/**
 * Pure Kotlin Stage 7 engine covering clubs, scouting, trials, academy training,
 * league selection, coach trust, teammate harmony, June reviews/switches,
 * written promises, and first pro contracts.
 */
class Stage7Engine(
  private val clubs: List<ClubDefinition>,
  private val archetypes: List<Archetype>,
  private val specialSkills: List<SpecialSkill>,
) {
  private val clubById: Map<String, ClubDefinition> = clubs.associateBy { it.id }
  private val archetypeById: Map<String, Archetype> = archetypes.associateBy { it.id }
  private val skillById: Map<String, SpecialSkill> = specialSkills.associateBy { it.id }

  private val activeClubs: List<ClubDefinition> = clubs.filterNot { it.legacy }

  fun getAllClubs(): List<ClubDefinition> = clubs

  fun getActiveClubs(): List<ClubDefinition> = activeClubs

  fun getClub(id: String?): ClubDefinition? = id?.let { clubById[it] }

  fun getClub(save: SaveGame): ClubDefinition? {
    val id = save.clubId ?: return null
    val custom = save.customClub
    return if (custom != null && custom.id == id) custom else clubById[id]
  }

  fun assignStartingClub(
    nationId: String,
    academyTier: AcademyTier?,
    rng: Random = Random.Default,
  ): ClubDefinition? {
    val tier = ClubTier.fromAcademyTier(academyTier) ?: return null
    val pool =
      if (nationId == "england" && tier == ClubTier.B) {
        val group = if (rng.nextDouble() < ClubWheel.ENGLAND_MID_GROUP_1_PROBABILITY) 1 else 2
        activeClubs.filter { it.nationId == nationId && it.tier == tier && it.midGroup == group }
      } else {
        activeClubs.filter { it.nationId == nationId && it.tier == tier }
      }
    if (pool.isEmpty()) return null
    return pool[rng.nextInt(pool.size)]
  }

  /**
   * Creates a free (€0), 2-month trial invite for a random active club in the player's
   * nation of [tier], excluding current club and clubs on 6-month cooldown
   * (falling back to any active club of that tier in their nation if all are excluded).
   */
  fun createScenarioTrialInvite(
    player: Player,
    currentClubId: String?,
    cooldowns: Map<String, String>,
    tier: ClubTier,
    rng: Random = Random.Default,
  ): TrialOpportunity? {
    val tierClubs = activeClubs.filter { it.nationId == player.nationalityId && it.tier == tier }
    if (tierClubs.isEmpty()) return null
    val eligible = tierClubs.filter {
      it.id != currentClubId && !isOnCooldown(it.id, player.gameDate, cooldowns)
    }
    val pool = if (eligible.isNotEmpty()) eligible else tierClubs
    val club = pool[rng.nextInt(pool.size)]
    return TrialOpportunity(
      id = "scen_${club.id}_${player.gameDate}_${rng.nextInt(1000, 9999)}",
      clubId = club.id,
      clubName = club.name,
      nationId = club.nationId,
      tier = club.tier,
      monthDate = player.gameDate,
      expiresDate = addMonths(player.gameDate, INVITE_VALID_MONTHS),
      cost = 0L,
      ageGroup = AgeGroup.forAge(player.age),
      isInvite = true,
      isForeign = false,
    )
  }

  /**
   * Ensures saves created before Stage 7 receive a random club matching their
   * nation and academyTier, and initializes lastClubAgeGroup.
   * Skips saves that are still waiting for the Prompt 11 club wheel.
   */
  fun backfillClubIfNeeded(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    if (save.wheelAccepted && !save.clubWheelCompleted) {
      return save
    }
    var updated = save
    val player = save.player
    val desiredTier = ClubTier.fromAcademyTier(player.academyTier)
    if (updated.clubId == null && desiredTier != null) {
      val assigned = assignStartingClub(player.nationalityId, player.academyTier, rng)
      if (assigned != null) {
        val group = AgeGroup.forAge(player.age)
        updated = updated.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          clubId = assigned.id,
          lastClubAgeGroup = group,
          playingAgeGroup = updated.playingAgeGroup ?: group,
        )
      }
    } else if (updated.clubId != null && (updated.lastClubAgeGroup == null || updated.playingAgeGroup == null)) {
      val natural = AgeGroup.forAge(player.age)
      val kept = maxOf(updated.playingAgeGroup ?: updated.lastClubAgeGroup ?: natural, natural)
      updated = updated.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        lastClubAgeGroup = kept,
        playingAgeGroup = kept,
      )
    }
    val signed = updated.signedProContract
    if (signed != null && updated.proCareer == null) {
      val club = clubById[signed.clubId]
      val month = parseMonth(updated.player.gameDate)
      val endYear = contractEndYear(signed.signedDate, years = 3)
      val level = club?.let { proClubLevel(it) } ?: proLevelForTier(signed.tier, null)
      val activeId = club?.id ?: signed.clubId
      updated = updated.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        activeJobId = null,
        jobOffers = emptyList(),
        tournamentOffers = emptyList(),
        tournamentsBlockedBySchool = false,
        openTrials = emptyList(),
        trialInvites = emptyList(),
        academyOffers = emptyList(),
        proCareer = ProCareerState(
          activeClubId = activeId,
          monthlyWage = signed.monthlyWage,
          contractEndYear = endYear,
          role = ProRole.YOUTH,
          currentWeek = if (month == 6 || month == 7) 0 else 1,
          introCompleted = false,
          clubsPlayedFor = listOf(signed.clubName),
          rolesHeld = listOf(ProRole.YOUTH),
          highestTierReached = signed.tier,
          highestLevelReached = level,
        ),
      )
    }
    return updated
  }

  fun keyAttributesFor(player: Player): List<AttributeKey> {
    val arch = archetypeById[player.archetypeId]
    if (arch != null && arch.keyAttributes.isNotEmpty()) {
      return arch.keyAttributes
    }
    return MonthSimulator.eligibleKeysFor(player.position.isGoalkeeper)
  }

  fun archetypeKeyAverage(player: Player): Double {
    val keys = keyAttributesFor(player)
    if (keys.isEmpty()) return 1.0
    return keys.mapNotNull { player.attributes.valueOf(it)?.value }.average()
  }

  fun weakestKeyAttribute(player: Player): AttributeKey {
    val keys = keyAttributesFor(player)
    return keys.minByOrNull { player.attributes.valueOf(it)?.value ?: Int.MAX_VALUE }
      ?: AttributeKey.FIRST_TOUCH
  }

  fun hasScoutMagnet(player: Player): Boolean =
    player.specialSkills.any { skillById[it]?.effectId == EFFECT_SCOUT_MAGNET }

  private val SCOUT_RARITY = 0.4

  fun rollScoutEncounter(
    save: SaveGame,
    isTournament: Boolean,
    lastFormRating: Double,
    rng: Random = Random.Default,
  ): ScoutRollOutcome {
    val player = save.player
    val chance =
      computeScoutChance(
        visibility = player.hiddenScoutVisibility,
        isTournament = isTournament,
        hasScoutMagnet = hasScoutMagnet(player),
      )
    // Scouts turn up less often than the visibility odds alone would give.
    if (rng.nextDouble() >= chance * SCOUT_RARITY) {
      return ScoutRollOutcome(scouted = false, passed = false)
    }

    val originNationId =
      if (isTournament) pickScoutOriginNation(player.nationalityId, rng) else player.nationalityId

    val candidates =
      activeClubs.filter { club ->
        club.nationId == originNationId &&
          club.id != save.clubId &&
          !isOnCooldown(club.id, player.gameDate, save.trialCooldowns) &&
          save.trialInvites.none { it.clubId == club.id }
      }
    if (candidates.isEmpty()) {
      return ScoutRollOutcome(scouted = false, passed = false)
    }

    val club = candidates[rng.nextInt(candidates.size)]
    val keyAvg = archetypeKeyAverage(player)
    val score = keyAvg + (lastFormRating - 6.0) + (player.reputation / 20.0) + rng.nextInt(-2, 3)
    val needed = clubLevel(player.age, club)
    val passed = score >= needed

    if (!passed) {
      return ScoutRollOutcome(
        scouted = true,
        passed = false,
        club = club,
        notice = "A scout from ${club.name} watched you play.",
      )
    }

    val isForeign = club.nationId != player.nationalityId
    if (isForeign && player.age < 18) {
      val watchEntry =
        ForeignWatchEntry(
          clubId = club.id,
          clubName = club.name,
          nationId = club.nationId,
          tier = club.tier,
          addedAtAge = player.age,
        )
      return ScoutRollOutcome(
        scouted = true,
        passed = true,
        club = club,
        foreignWatch = watchEntry,
        notice = "${club.name} scout: \"We'll keep watching you\"",
      )
    }

    val invite =
      TrialOpportunity(
        id = "inv_${club.id}_${player.gameDate}_${rng.nextInt(100, 999)}",
        clubId = club.id,
        clubName = club.name,
        nationId = club.nationId,
        tier = club.tier,
        monthDate = player.gameDate,
        expiresDate = addMonths(player.gameDate, INVITE_VALID_MONTHS),
        cost = 0L,
        ageGroup = AgeGroup.forAge(player.age),
        isInvite = true,
        isForeign = isForeign,
      )
    return ScoutRollOutcome(
      scouted = true,
      passed = true,
      club = club,
      invite = invite,
      notice = "Trial invite from ${club.name} (${club.tier.name})! Valid 2 months.",
    )
  }

  fun ensureMonthlyOpportunities(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    val player = save.player
    // Filter out expired invites and expired cooldowns.
    val validInvites =
      save.trialInvites.filter { compareIsoDates(it.expiresDate, player.gameDate) >= 0 }
    val validCooldowns =
      save.trialCooldowns.filterValues { compareIsoDates(it, player.gameDate) > 0 }

    val needsRefresh = save.offersV7InitializedForDate != player.gameDate
    val openTrials =
      if (needsRefresh) {
        rollMonthlyOpenTrials(
          player = player,
          currentClubId = save.clubId,
          cooldowns = validCooldowns,
          rng = rng,
        )
      } else {
        save.openTrials
      }

    val monthNumber = parseMonth(player.gameDate)
    val academyOffers = if (monthNumber == 6) save.academyOffers else emptyList()

    var updatedInvites = validInvites
    var updatedOpenTrials = openTrials
    var age15Granted = save.age15OpenTrialGranted
    val notices = save.scoutNotices.toMutableList()

    // Age 15 fallback: if no club and no invite yet, grant one open trial at a C club.
    if (player.age == PROMISE_AGE && save.clubId == null && updatedInvites.isEmpty() && !age15Granted) {
      val cClub =
        clubs.filter {
          it.nationId == player.nationalityId &&
            it.tier == ClubTier.C &&
            !isOnCooldown(it.id, player.gameDate, validCooldowns)
        }.randomOrNull(rng)
          ?: clubs.filter { it.nationId == player.nationalityId && it.tier == ClubTier.C }.randomOrNull(rng)
      if (cClub != null) {
        val fallbackTrial =
          TrialOpportunity(
            id = "age15_${cClub.id}_${player.gameDate}",
            clubId = cClub.id,
            clubName = cClub.name,
            nationId = cClub.nationId,
            tier = cClub.tier,
            monthDate = player.gameDate,
            expiresDate = addMonths(player.gameDate, INVITE_VALID_MONTHS),
            cost = 0L,
            ageGroup = AgeGroup.forAge(player.age),
            isInvite = false,
            isForeign = false,
          )
        updatedOpenTrials = (listOf(fallbackTrial) + updatedOpenTrials.filterNot { it.clubId == cClub.id }).take(4)
        age15Granted = true
        notices.add("Open trial opportunity at ${cClub.name} (C).")
      }
    }

    if (
      !needsRefresh &&
      validInvites == save.trialInvites &&
      validCooldowns == save.trialCooldowns &&
      academyOffers == save.academyOffers &&
      age15Granted == save.age15OpenTrialGranted &&
      updatedOpenTrials == save.openTrials
    ) {
      return save
    }

    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      trialInvites = updatedInvites,
      trialCooldowns = validCooldowns,
      openTrials = updatedOpenTrials,
      academyOffers = academyOffers,
      age15OpenTrialGranted = age15Granted,
      scoutNotices = notices.takeLast(12),
      offersV7InitializedForDate = player.gameDate,
    )
  }

  fun rollMonthlyOpenTrials(
    player: Player,
    currentClubId: String?,
    cooldowns: Map<String, String>,
    rng: Random = Random.Default,
  ): List<TrialOpportunity> {
    val eligible =
      activeClubs.filter {
        it.nationId == player.nationalityId &&
          it.id != currentClubId &&
          !isOnCooldown(it.id, player.gameDate, cooldowns)
      }
    if (eligible.isEmpty()) return emptyList()
    // Most months have no open trial; now and then one, rarely two.
    val roll = rng.nextInt(100)
    val count = (if (roll < 75) 0 else if (roll < 95) 1 else 2).coerceAtMost(eligible.size)
    val costOptions = listOf(0L, 1L, 3L, 4L, 5L)
    return eligible.shuffled(rng).take(count).mapIndexed { idx, club ->
      TrialOpportunity(
        id = "open_${club.id}_${player.gameDate}_$idx",
        clubId = club.id,
        clubName = club.name,
        nationId = club.nationId,
        tier = club.tier,
        monthDate = player.gameDate,
        expiresDate = addMonths(player.gameDate, 1),
        cost = costOptions[rng.nextInt(costOptions.size)],
        ageGroup = AgeGroup.forAge(player.age),
        isInvite = false,
        isForeign = false,
      )
    }
  }

  fun selectForLeagueMatch(
    player: Player,
    club: ClubDefinition,
    coachTrust: Int,
    form: FormLevel,
    rng: Random = Random.Default,
  ): LeagueSelectionOutcome {
    val energyBand = EnergyBand.fromEnergy(player.energy)
    if (player.energy < EnergyBand.EXHAUSTED_BELOW) return LeagueSelectionOutcome.COACH_RESTED
    if (energyBand == EnergyBand.RED) {
      // Too tired to start: rested, or at best a short spell off the bench.
      return when {
        rng.nextDouble() < 0.50 -> LeagueSelectionOutcome.COACH_RESTED
        rng.nextDouble() < 0.50 -> LeagueSelectionOutcome.CAMEO
        else -> LeagueSelectionOutcome.SKIPPED
      }
    }
    val keyAvg = archetypeKeyAverage(player)
    val formBonus =
      when (form) {
        FormLevel.POOR -> -1.0
        FormLevel.AVERAGE -> 0.0
        FormLevel.GOOD -> 1.0
        FormLevel.EXCELLENT -> 2.0
      }
    val energyPenalty = if (energyBand == EnergyBand.RED) 2.0 else 0.0
    val selectionScore = keyAvg + (coachTrust / 20.0) + formBonus - energyPenalty
    val rivalStrength = clubLevel(player.age, club) + rng.nextInt(-1, 3)

    return when {
      selectionScore >= rivalStrength -> LeagueSelectionOutcome.START
      rng.nextDouble() < 0.30 -> LeagueSelectionOutcome.CAMEO
      else -> LeagueSelectionOutcome.SKIPPED
    }
  }

  fun startTrial(
    save: SaveGame,
    opportunity: TrialOpportunity,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): Pair<SaveGame?, String?> {
    if (save.activeTrial != null) return null to "Finish your current trial first."
    if (save.player.injuries.any { it.daysRemaining > 0 }) return null to "Cannot attend a trial while injured."
    if (save.player.money < opportunity.cost) return null to "Not enough money for trial fee."
    if (isOnCooldown(opportunity.clubId, save.player.gameDate, save.trialCooldowns)) {
      return null to "You must wait 6 months before retrying ${opportunity.clubName}."
    }

    val trialState =
      ActiveTrialState(
        clubId = opportunity.clubId,
        clubName = opportunity.clubName,
        nationId = opportunity.nationId,
        tier = opportunity.tier,
        ageGroup = opportunity.ageGroup,
        currentDay = 1,
        dayRatings = emptyList(),
        seed = rng.nextLong(),
      )
    val updated =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = save.player.copy(money = (save.player.money - opportunity.cost).coerceAtLeast(0L)),
        openTrials = save.openTrials.filterNot { it.id == opportunity.id },
        trialInvites = save.trialInvites.filterNot { it.id == opportunity.id },
        activeTrial = trialState,
      )
    return updated to null
  }

  fun startNextTrialDay(
    save: SaveGame,
    matchEngine: MatchEngine,
    savedAtIso: String,
  ): SaveGame {
    val trial = save.activeTrial ?: return save
    if (trial.finished || trial.pendingMatch != null || trial.pendingChallenge != null) return save
    val player = save.player
    val energyAfter = (player.energy - TRIAL_DAY_ENERGY_COST).coerceIn(0, 100)
    val daySeed = trial.seed xor (trial.currentDay.toLong() * 1000003L)

    return if (trial.currentDay == 2) {
      // Day 2: skill challenge (pass 7.5, fail 5.0)
      val rng = Random(daySeed)
      val keys = keyAttributesFor(player)
      val attrKey = keys[rng.nextInt(keys.size)]
      val attrVal = player.attributes.valueOf(attrKey)?.value ?: 1
      val target =
        clubById[trial.clubId]?.let { clubLevel(player.age, it) }
          ?: clubLevel(player.age, trial.tier)
      val chance = (50.0 + 4.0 * (attrVal - target)).roundToInt().coerceIn(5, 95)
      val succeeded = rng.nextInt(100) < chance
      val happinessMult = if (player.happiness < 40) 0.8 else 1.0
      val gain = (if (succeeded) 0.08 else 0.02) * happinessMult
      val challenge =
        ActiveChallengeState(
          challengeId = "trial_chal_${trial.clubId}_${daySeed.and(0xFFFF)}",
          attribute = attrKey,
          attributeValue = attrVal,
          successChancePercent = chance,
          succeeded = succeeded,
          progressGain = gain,
          reputationGain = if (succeeded) 1 else 0,
          energyCost = 0, // energy already paid for trial day
        )
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = player.copy(energy = energyAfter),
        activeTrial = trial.copy(pendingChallenge = challenge),
      )
    } else {
      // Day 1 or Day 3: trial match
      val trialOppName = pickOpponentClubName(clubById[trial.clubId], Random(daySeed xor 0x3333L))
      val match =
        matchEngine.startMatch(
          matchId = "trial_${trial.clubId}_day_${trial.currentDay}",
          player = player.copy(energy = energyAfter),
          form = save.currentForm,
          context = com.example.domain.model.MatchContextType.TRIAL_MATCH,
          title = "${trial.clubName} Trial · Day ${trial.currentDay}",
          isFinal = false,
          dayMode = null,
          seed = daySeed,
          scenarioSuccessModifier = save.nextMatchSuccessMod,
          competitionName = "Trial · Day ${trial.currentDay}",
          teamName = "${trial.clubName} Trial XI",
          opponentName = trialOppName,
          bootsSuccessModifier = ShopEngine.bestBootsBonus(save),
          teamFormationId = FormationStyle.forClub(trial.clubId).id,
        )
      val updated =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          player = player.copy(energy = energyAfter),
          nextMatchSuccessMod = 0,
          activeTrial = trial.copy(pendingMatch = match),
        )
      if (match.finished) finalizeTrialMatch(updated, savedAtIso) else updated
    }
  }

  fun finalizeTrialChallenge(save: SaveGame, savedAtIso: String): SaveGame {
    val trial = save.activeTrial ?: return save
    val challenge = trial.pendingChallenge ?: return save
    val dayRating = if (challenge.succeeded) TRIAL_CHALLENGE_PASS_RATING else TRIAL_CHALLENGE_FAIL_RATING
    var attrs = save.player.attributes
    val cur = attrs.valueOf(challenge.attribute)
    if (cur != null) {
      attrs = attrs.withAttribute(challenge.attribute, MonthSimulator.applyPositiveProgress(cur, challenge.progressGain))
    }
    val nextPlayer =
      save.player.copy(
        attributes = attrs,
        reputation = (save.player.reputation + challenge.reputationGain).coerceIn(0, 100),
      )
    val summary =
      if (challenge.succeeded) "Day 2 Challenge passed (${challenge.attribute.displayName}) · Rating $dayRating"
      else "Day 2 Challenge missed (${challenge.attribute.displayName}) · Rating $dayRating"
    return advanceTrialDay(
      save = save.copy(player = nextPlayer),
      trial = trial.copy(pendingChallenge = null),
      dayRating = dayRating,
      daySummary = summary,
      savedAtIso = savedAtIso,
    )
  }

  fun finalizeTrialMatch(save: SaveGame, savedAtIso: String): SaveGame {
    val trial = save.activeTrial ?: return save
    val match = trial.pendingMatch ?: return save
    if (!match.finished) return save

    var attrs = save.player.attributes
    match.attributeGains.forEach { (key, gain) ->
      val cur = attrs.valueOf(key) ?: return@forEach
      attrs = attrs.withAttribute(key, MonthSimulator.applyPositiveProgress(cur, gain))
    }
    var injuries = save.player.injuries
    match.injuredDuringMatch?.let { injuries = injuries + it }
    match.majorLossDuringMatch?.let { key ->
      val c = attrs.valueOf(key)
      if (c != null && c.value > 1) {
        attrs = attrs.withAttribute(key, com.example.domain.model.AttributeValue(c.value - 1, c.progress))
      }
    }
    val nextHarmony = (save.teammateHarmony + match.bigMomentSuccesses).coerceIn(0, 100)
    val nextEnergy = (save.player.energy - match.extraEnergyCost).coerceIn(0, 100)
    val nextPlayer = save.player.copy(attributes = attrs, injuries = injuries, energy = nextEnergy)
    val newBest = maxOf(save.bestMatchRating, match.rating)
    val newRatings = (listOf(match.rating) + save.recentMatchRatings).take(5)
    val summary = "Day ${trial.currentDay} Match: ${match.teamGoals}–${match.oppGoals} · Rating ${match.rating}"
    val intermediate =
      save.copy(
        player = nextPlayer,
        recentMatchRatings = newRatings,
        daysSinceLastMatch = 0,
        teammateHarmony = nextHarmony,
        totalMatchesPlayed = save.totalMatchesPlayed + 1,
        bestMatchRating = newBest,
      ).recordMatch(match)
    return advanceTrialDay(
      save = intermediate,
      trial = trial.copy(pendingMatch = null),
      dayRating = match.rating,
      daySummary = summary,
      savedAtIso = savedAtIso,
    )
  }

  fun findClubByName(name: String): ClubDefinition? = activeClubs.firstOrNull { it.name == name }

  /** How strong a club's side is for this age group, with a little match-day variation. */
  fun matchStrength(age: Int, club: ClubDefinition, rng: Random): Int =
    (clubLevel(age, club) + rng.nextInt(-1, 2)).roundToInt().coerceIn(1, 25)

  fun pickOpponentClubName(
    club: ClubDefinition?,
    rng: Random = Random.Default,
  ): String {
    if (club != null) {
      val sameTier = activeClubs.filter { it.nationId == club.nationId && it.tier == club.tier && it.id != club.id }
      if (sameTier.isNotEmpty()) return sameTier[rng.nextInt(sameTier.size)].name
      val sameNation = activeClubs.filter { it.nationId == club.nationId && it.id != club.id }
      if (sameNation.isNotEmpty()) return sameNation[rng.nextInt(sameNation.size)].name
    }
    return MatchEngine.REGIONAL_OPPONENTS[rng.nextInt(MatchEngine.REGIONAL_OPPONENTS.size)]
  }

  private fun advanceTrialDay(
    save: SaveGame,
    trial: ActiveTrialState,
    dayRating: Double,
    daySummary: String,
    savedAtIso: String,
  ): SaveGame {
    val updatedRatings = trial.dayRatings + dayRating
    if (updatedRatings.size < 3) {
      return save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        activeTrial =
          trial.copy(
            currentDay = trial.currentDay + 1,
            dayRatings = updatedRatings,
            lastDaySummary = daySummary,
          ),
      )
    }

    val avg = updatedRatings.average()
    val accepted = avg >= trial.tier.trialRatingThreshold
    val avgText = String.format("%.2f", avg)
    val reason =
      if (accepted) null
      else "Your ${weakestKeyAttribute(save.player).displayName} needs work."

    val updatedCooldowns =
      if (accepted) save.trialCooldowns
      else save.trialCooldowns + (trial.clubId to addMonths(save.player.gameDate, TRIAL_RETRY_MONTHS))

    val updatedOffers =
      if (accepted) {
        val offer =
          ClubOffer(
            id = "off_${trial.clubId}_${save.player.gameDate}",
            clubId = trial.clubId,
            clubName = trial.clubName,
            nationId = trial.nationId,
            tier = trial.tier,
            isProContract = false,
            monthlyWage = 0L,
            offeredDate = save.player.gameDate,
          )
        save.academyOffers.filterNot { it.clubId == trial.clubId } + offer
      } else {
        save.academyOffers
      }

    val notice =
      if (accepted) "${trial.clubName} offered you an academy place! (Avg $avgText) Switch available in June."
      else "${trial.clubName} trial declined (Avg $avgText). $reason"

    return save.copy(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = savedAtIso,
      trialCooldowns = updatedCooldowns,
      academyOffers = updatedOffers,
      scoutNotices = (save.scoutNotices + notice).takeLast(12),
      activeTrial =
        trial.copy(
          dayRatings = updatedRatings,
          finished = true,
          accepted = accepted,
          rejectionReason = reason,
          lastDaySummary = daySummary,
        ),
    )
  }

  fun dismissFinishedTrial(save: SaveGame, savedAtIso: String): SaveGame =
    if (save.activeTrial?.finished == true) {
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        activeTrial = null,
      )
    } else {
      save
    }

  /**
   * Switches academy club in June only (after player confirms "Parents agreed").
   */
  fun acceptAcademyOffer(
    save: SaveGame,
    offer: ClubOffer,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): Pair<SaveGame?, String?> {
    if (offer.isProContract) return null to "Use pro contract accept flow."
    if (parseMonth(save.player.gameDate) != 6) {
      return null to "You may switch academy only in June."
    }
    // Prompt 21: under-18 family can block a club switch (5% Close, 15% Good/Neutral, 50% Strained).
    // Removes THAT offer only; other offers can arrive next window.
    if (RelationshipsEngine.familyBlocksUnder18Move(save, rng)) {
      val blockedSave =
        save.copy(
          schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
          savedAtIso = savedAtIso,
          academyOffers = save.academyOffers.filterNot { it.id == offer.id },
          scoutNotices = (save.scoutNotices + "Your family blocked the move to ${offer.clubName}.").takeLast(12),
        )
      return blockedSave to "Your family said no to ${offer.clubName}. That offer is gone; others may come next window."
    }
    val newTrust = newCoachTrust(save.player.reputation)
    val nextPlayer = save.player.copy(academyTier = offer.tier.toAcademyTier())
    val updatedPromise = if (save.proPromiseClubId == offer.clubId) save.proPromiseClubId else null
    val nextCustomClub = if (save.customClub?.id == offer.clubId) save.customClub else null
    val switched =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = nextPlayer,
        clubId = offer.clubId,
        customClub = nextCustomClub,
        coachTrust = newTrust,
        academyWarningActive = false,
        lastClubAgeGroup = AgeGroup.forAge(nextPlayer.age),
        playingAgeGroup = AgeGroup.forAge(nextPlayer.age),
        recentAcademyGames = emptyList(),
        promotionInviteGroup = null,
        promotionQualifyingMonths = 0,
        proPromiseClubId = updatedPromise,
        academyOffers = save.academyOffers.filterNot { it.id == offer.id },
        leagueSeason = null,
        activeAcademyWeekRun = null,
        academyWeeklyState =
          save.academyWeeklyState.copy(
            currentWeek = 1,
            sitOutTeamTraining = false,
            monthAccumulator = null,
            awaitingNextAugustLeague = false,
          ),
        scoutNotices = (save.scoutNotices + "Joined ${offer.clubName} (${offer.tier.name}). Parents agreed.").takeLast(12),
      )
    return RelationshipsEngine.ensureRelationships(switched, rng) to null
  }

  fun askForMoreWage(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): AskForMoreResult {
    val offer = save.proContractOffer
      ?: return AskForMoreResult(AskForMoreOutcome.UNCHANGED, save, "No active contract offer.")
    if (offer.askedForMore) {
      return AskForMoreResult(AskForMoreOutcome.UNCHANGED, save, "You already asked once for this offer.")
    }
    val roll = rng.nextDouble()
    return when {
      roll < 0.50 -> {
        val raised = (offer.monthlyWage * 1.15).roundToLong()
        val updatedOffer = offer.copy(monthlyWage = raised, askedForMore = true)
        AskForMoreResult(
          outcome = AskForMoreOutcome.RAISED,
          updatedSave = save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            proContractOffer = updatedOffer,
          ),
          message = "${offer.clubName} agreed! Wage raised to €$raised / month.",
        )
      }
      roll < 0.90 -> {
        val updatedOffer = offer.copy(askedForMore = true)
        AskForMoreResult(
          outcome = AskForMoreOutcome.UNCHANGED,
          updatedSave = save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            proContractOffer = updatedOffer,
          ),
          message = "${offer.clubName} kept the offer unchanged at €${offer.monthlyWage} / month.",
        )
      }
      else -> {
        AskForMoreResult(
          outcome = AskForMoreOutcome.WITHDRAWN,
          updatedSave = save.copy(
            schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
            savedAtIso = savedAtIso,
            proContractOffer = null,
            scoutNotices = (save.scoutNotices + "${offer.clubName} withdrew the pro contract offer.").takeLast(12),
          ),
          message = "${offer.clubName} withdrew the offer.",
        )
      }
    }
  }

  fun acceptProContract(
    save: SaveGame,
    savedAtIso: String,
    rng: Random = Random.Default,
  ): SaveGame {
    val offer = save.proContractOffer ?: return save
    val club = getClub(offer.clubId) ?: save.customClub?.takeIf { it.id == offer.clubId }
    val contractYears = rng.nextInt(2, 5) // 2-4 years
    val endYear = contractEndYear(save.player.gameDate, contractYears)
    val currentMonth = parseMonth(save.player.gameDate)
    val startWeek = if (currentMonth == 6 || currentMonth == 7) 0 else 1
    val proLevel = club?.let { proClubLevel(it) } ?: proLevelForTier(offer.tier, null)

    val summary =
      ContractSummary(
        clubId = offer.clubId,
        clubName = offer.clubName,
        nationId = offer.nationId,
        tier = offer.tier,
        monthlyWage = offer.monthlyWage,
        signedAge = save.player.age,
        signedDate = save.player.gameDate,
        totalMatchesPlayed = save.totalMatchesPlayed,
        totalTrophiesWon = save.totalTrophiesWon,
        bestRating = save.bestMatchRating,
        reputation = save.player.reputation,
        finalSchool = save.player.school,
        finalHappiness = save.player.happiness,
      )
    val welcomeMessage =
      ProMessage(
        id = "msg_pro_signed_${offer.clubId}_${save.player.gameDate}",
        title = "First pro contract signed",
        body = "${offer.clubName} promoted you to the first-team squad on €${offer.monthlyWage}/month until June $endYear.",
        type = ProMessageType.INFO,
        dateLabel = GameCalendar.formatMonthYear(save.player.gameDate),
        unread = true,
      )
    val nextCustomClub = if (save.customClub?.id == offer.clubId) save.customClub else null
    val initialProCareer =
      ProCareerState(
        activeClubId = offer.clubId,
        monthlyWage = offer.monthlyWage,
        contractEndYear = endYear,
        role = ProRole.YOUTH,
        currentWeek = startWeek,
        introCompleted = false,
        careerCompletedAt23 = false,
        messages = listOf(welcomeMessage),
        clubsPlayedFor = listOf(offer.clubName),
        rolesHeld = listOf(ProRole.YOUTH),
        highestTierReached = offer.tier,
        highestLevelReached = proLevel,
      ).sanitizedForPosition(save.player.position)

    val signed =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        clubId = offer.clubId,
        customClub = nextCustomClub,
        player = save.player.copy(academyTier = offer.tier.toAcademyTier()),
        trainingPlan =
          save.trainingPlan.sanitizedForPosition(
            position = save.player.position,
            hasActiveJob = false,
            age = save.player.age,
            isProMode = true,
          ),
        proContractOffer = null,
        signedProContract = summary,
        proCareer = initialProCareer,
        // Stop youth systems immediately once a pro contract is signed.
        activeJobId = null,
        jobOffers = emptyList(),
        tournamentOffers = emptyList(),
        activeTournament = null,
        activeTournamentMatch = null,
        tournamentsBlockedBySchool = false,
        openTrials = emptyList(),
        trialInvites = emptyList(),
        academyOffers = emptyList(),
        proPromiseClubId = null,
        academyWarningActive = false,
        foreignWatchlist = emptyList(),
        activeScenario = null,
        followUpQueue = emptyList(),
        leagueSeason = null,
        activeAcademyWeekRun = null,
        academyWeeklyState = com.example.domain.model.AcademyWeeklyState(hasReachedFirstAugust = save.academyWeeklyState.hasReachedFirstAugust),
        scoutNotices = (save.scoutNotices + "Signed first pro contract with ${offer.clubName}!").takeLast(12),
      )
    return RelationshipsEngine.onSignProContract(signed, offer.clubId)
  }

  /**
   * Monthly lifecycle checks executed at month-end after advancing calendar & age:
   * - Visibility decay (-2 if no match played this month)
   * - Coach trust updates (skipped all-Rest -5, injured -2, recovered fit +3)
   * - Harmony updates (Friends +2, big successes +1)
   * - June academy review (<30 warning, 2nd consecutive <30 release)
   * - Age group coach change & 10% yearly coach change (trust = 40 + rep/5)
   * - Age 15 written promise
   * - Age 16/17 first pro contract offer (England 17, others 16)
   * - Age 18 foreign watchlist recheck
   * - Age 20 academy release without contract
   */
  fun applyEndOfMonthLifecycle(
    save: SaveGame,
    monthBeforeNumber: Int,
    nextAge: Int,
    nextIsoDate: String,
    enteredJanuary: Boolean,
    matchesPlayedThisMonth: Int,
    skippedTrainingAllRest: Boolean,
    endedInjured: Boolean,
    recoveredFromInjuryThisMonth: Boolean,
    friendsSlots: Int,
    bigSuccesses: Int,
    rng: Random = Random.Default,
    restSlots: Int = 0,
    spentTimeIds: Set<String> = emptySet(),
  ): Pair<SaveGame, List<String>> {
    val notices = mutableListOf<String>()
    var player = save.player
    var clubId = save.clubId
    var trust = save.coachTrust
    var harmony = save.teammateHarmony
    var warning = save.academyWarningActive
    var lastAgeGroup = save.lastClubAgeGroup
    var playingGroup = save.playingAgeGroup ?: lastAgeGroup
    var recentGames = save.recentAcademyGames
    var inviteGroup = save.promotionInviteGroup
    var qualMonths = save.promotionQualifyingMonths
    var updatedInbox = save.inbox
    var updatedRelationships = save.relationships
    var updatedLeagueSeason = save.leagueSeason
    var archivedLeagueSeason = save.lastCompletedLeagueSeason
    var promiseClubId = save.proPromiseClubId
    var proOffer = save.proContractOffer
    var watchlist = save.foreignWatchlist
    var invites = save.trialInvites
    var lastSeasonYear = save.lastSeasonYearChecked
    var academyTier = player.academyTier
    var newManagerThisMonth = false

    // Visibility -2 in a month with no match.
    var vis = player.hiddenScoutVisibility
    if (matchesPlayedThisMonth == 0) {
      vis = (vis - 2).coerceIn(0, 100)
    }

    // Teammate harmony updates.
    harmony = (harmony + friendsSlots * 2 + bigSuccesses).coerceIn(0, 100)

    val currentClub = getClub(save.copy(clubId = clubId))
    if (currentClub != null) {
      if (skippedTrainingAllRest) {
        trust = (trust - 5).coerceIn(0, 100)
        notices.add("Coach noticed you skipped training (-5 trust).")
      }
      if (endedInjured) {
        trust = (trust - 2).coerceIn(0, 100)
      } else if (recoveredFromInjuryThisMonth) {
        trust = (trust + 3).coerceIn(0, 100)
        notices.add("Back fit with the squad (+3 coach trust).")
      }

      // June academy review.
      if (monthBeforeNumber == 6) {
        if (trust < 30) {
          if (warning) {
            notices.add("June review: released from ${currentClub.name} due to low coach trust.")
            clubId = null
            academyTier = AcademyTier.NONE
            warning = false
            promiseClubId = null
            lastAgeGroup = null
            playingGroup = null
            recentGames = emptyList()
            inviteGroup = null
            qualMonths = 0
            proOffer = null
          } else {
            warning = true
            notices.add("June review warning: coach trust is low. Improve before next June.")
          }
        } else if (warning) {
          warning = false
          notices.add("June review passed. Academy warning cleared.")
        }
      }

      // Check age group transition & 10% yearly coach change (only if still at a club).
      val activeClub = getClub(save.copy(clubId = clubId))
      if (activeClub != null) {
        val naturalGroup = AgeGroup.forAge(nextAge)
        val prevPlaying = playingGroup ?: lastAgeGroup ?: naturalGroup
        // Never move a player back down due to the monthly age check!
        val effectiveGroup = maxOf(prevPlaying, naturalGroup)
        val yearNum = nextIsoDate.substring(0, 4).toInt()
        val monthNum = nextIsoDate.substring(5, 7).toIntOrNull() ?: 8
        val monthLabel = nextIsoDate.substring(0, 7)

        if (playingGroup != null && effectiveGroup > prevPlaying) {
          trust = newCoachTrust(player.reputation)
          val msg = "Moved up to ${effectiveGroup.displayName} with a new coach."
          notices.add(msg)
          updatedInbox =
            appendCoachInboxMessage(
              inbox = updatedInbox,
              dateIso = nextIsoDate,
              monthLabel = monthLabel,
              title = "Moved up to ${effectiveGroup.displayName}",
              body = "You've aged into ${effectiveGroup.displayName} at ${activeClub.name}. A new coach is now watching your progress.",
            )
          if (inviteGroup != null && inviteGroup <= effectiveGroup) {
            inviteGroup = null
            qualMonths = 0
          }
          playingGroup = effectiveGroup
          lastAgeGroup = effectiveGroup
        } else {
          if (playingGroup == null) playingGroup = effectiveGroup
          if (lastAgeGroup == null) lastAgeGroup = effectiveGroup
          if (enteredJanuary && lastSeasonYear != yearNum) {
            lastSeasonYear = yearNum
            if (rng.nextDouble() < 0.10) {
              trust = newCoachTrust(player.reputation)
              newManagerThisMonth = true
              notices.add("${activeClub.name} appointed a new youth coach.")
            }
          }
        }

        // Performance-based academy age-group progression (from age 13, no pro contract).
        if (nextAge >= 13 && save.signedProContract == null) {
          val curGroup = playingGroup ?: effectiveGroup
          var demotedThisMonth = false

          // Prompt 4: If averaging under 6.5 over 8 games up there, send back (never below age group).
          if (curGroup > naturalGroup) {
            val gamesUpThere = recentGames.filter { it.ageGroup == curGroup }.takeLast(8)
            if (gamesUpThere.size >= 8 && gamesUpThere.map { it.rating }.average() < 6.5 - 1e-9) {
              val targetGroup = maxOf(naturalGroup, curGroup.previousGroup() ?: curGroup)
              if (targetGroup < curGroup) {
                demotedThisMonth = true
                playingGroup = targetGroup
                lastAgeGroup = targetGroup
                inviteGroup = null
                qualMonths = 0
                recentGames = emptyList()
                trust = newCoachTrust(player.reputation)
                archivedLeagueSeason = updatedLeagueSeason ?: archivedLeagueSeason
                updatedLeagueSeason =
                  LeagueAndRivalsEngine.createLeagueSeason(
                    save = save.copy(player = player.copy(age = nextAge), clubId = activeClub.id, playingAgeGroup = targetGroup),
                    allClubs = clubs,
                    playerClub = activeClub,
                    startYear = LeagueAndRivalsEngine.seasonStartYearForDate(yearNum, monthNum),
                    isMidSeasonJanJoin = monthNum in 1..5,
                    seed = rng.nextLong(),
                    ageGroup = targetGroup,
                  )
                val msg = "Moved back to ${targetGroup.displayName} to rebuild form."
                notices.add(msg)
                updatedInbox =
                  appendCoachInboxMessage(
                    inbox = updatedInbox,
                    dateIso = nextIsoDate,
                    monthLabel = monthLabel,
                    title = "Back to ${targetGroup.displayName}",
                    body = "Your last 8 games in ${curGroup.displayName} averaged under 6.5. You're moving back to ${targetGroup.displayName} to rebuild your form and confidence.",
                  )
              }
            }
          }

          // Steps 3 & 4: Check last 8 academy games monthly for invite + 2 more months to move up.
          val nextGroup = (playingGroup ?: curGroup).nextGroup()
          if (!demotedThisMonth && nextGroup != null) {
            val last8 = recentGames.takeLast(8)
            val qualifies =
              if (last8.size >= 8) {
                if (MomentGroup.fromPosition(player.position).isDefensive) {
                  last8.map { it.rating }.average() >= 7.5
                } else {
                  last8.map { (it.goals + it.assists).toDouble() }.average() >= 1.0
                }
              } else {
                false
              }

            if (qualifies) {
              if (inviteGroup != nextGroup) {
                inviteGroup = nextGroup
                qualMonths = 0
                val msg = "Invited to train with ${nextGroup.displayName}!"
                notices.add(msg)
                updatedInbox =
                  appendCoachInboxMessage(
                    inbox = updatedInbox,
                    dateIso = nextIsoDate,
                    monthLabel = monthLabel,
                    title = "${nextGroup.displayName} training invite",
                    body = "The coaches have noticed your form over the last 8 academy games. You're invited to train with ${nextGroup.displayName}. Keep this level for 2 more months to earn the move up.",
                  )
              } else {
                qualMonths += 1
                if (qualMonths >= 2) {
                  playingGroup = nextGroup
                  lastAgeGroup = nextGroup
                  inviteGroup = null
                  qualMonths = 0
                  recentGames = emptyList()
                  trust = newCoachTrust(player.reputation)
                  archivedLeagueSeason = updatedLeagueSeason ?: archivedLeagueSeason
                  updatedLeagueSeason =
                    LeagueAndRivalsEngine.createLeagueSeason(
                      save = save.copy(player = player.copy(age = nextAge), clubId = activeClub.id, playingAgeGroup = nextGroup),
                      allClubs = clubs,
                      playerClub = activeClub,
                      startYear = LeagueAndRivalsEngine.seasonStartYearForDate(yearNum, monthNum),
                      isMidSeasonJanJoin = monthNum in 1..5,
                      seed = rng.nextLong(),
                      ageGroup = nextGroup,
                    )
                  val msg = "Promoted to ${nextGroup.displayName} with a new coach and league!"
                  notices.add(msg)
                  updatedInbox =
                    appendCoachInboxMessage(
                      inbox = updatedInbox,
                      dateIso = nextIsoDate,
                      monthLabel = monthLabel,
                      title = "Moved up to ${nextGroup.displayName}",
                      body = "You kept your level for 2 months after the invite. You're officially moving up to ${nextGroup.displayName} with a new coach, stronger teammates and opponents, and a new league table.",
                    )
                } else {
                  val msg = "Strong form with ${nextGroup.displayName} — 1 more month to earn promotion."
                  notices.add(msg)
                  updatedInbox =
                    appendCoachInboxMessage(
                      inbox = updatedInbox,
                      dateIso = nextIsoDate,
                      monthLabel = monthLabel,
                      title = "${nextGroup.displayName} trial update",
                      body = "You kept your level this month while training with ${nextGroup.displayName}. One more strong month earns your permanent move up.",
                    )
                }
              }
            } else if (inviteGroup != null) {
              val oldInvite = inviteGroup
              inviteGroup = null
              qualMonths = 0
              val msg = "${oldInvite.displayName} training invite paused after a dip in form."
              notices.add(msg)
              updatedInbox =
                appendCoachInboxMessage(
                  inbox = updatedInbox,
                  dateIso = nextIsoDate,
                  monthLabel = monthLabel,
                  title = "${oldInvite.displayName} invite paused",
                  body = "Your last 8 games dipped below the ${oldInvite.displayName} standard. Hit that level again to earn another invite.",
                )
            }
          }
        }

        // Age 20 release without contract.
        if (nextAge >= ACADEMY_RELEASE_AGE && save.signedProContract == null) {
          notices.add("Released from ${activeClub.name} academy at age $ACADEMY_RELEASE_AGE without a pro contract.")
          clubId = null
          academyTier = AcademyTier.NONE
          warning = false
          promiseClubId = null
          lastAgeGroup = null
          playingGroup = null
          recentGames = emptyList()
          inviteGroup = null
          qualMonths = 0
          proOffer = null
        }
      }
    }

    // Age 18 foreign watchlist recheck.
    if (nextAge >= 18 && watchlist.isNotEmpty()) {
      val stillWatching = mutableListOf<ForeignWatchEntry>()
      val tempPlayer = player.copy(age = nextAge, hiddenScoutVisibility = vis)
      for (entry in watchlist) {
        val keyAvg = archetypeKeyAverage(tempPlayer)
        val needed =
          clubById[entry.clubId]?.let { clubLevel(nextAge, it) }
            ?: clubLevel(nextAge, entry.tier)
        if (keyAvg + (player.reputation / 20.0) >= needed) {
          val inv =
            TrialOpportunity(
              id = "finv_${entry.clubId}_$nextIsoDate",
              clubId = entry.clubId,
              clubName = entry.clubName,
              nationId = entry.nationId,
              tier = entry.tier,
              monthDate = nextIsoDate,
              expiresDate = addMonths(nextIsoDate, INVITE_VALID_MONTHS),
              cost = 0L,
              ageGroup = AgeGroup.forAge(nextAge),
              isInvite = true,
              isForeign = true,
            )
          invites = invites.filterNot { it.clubId == entry.clubId } + inv
          notices.add("${entry.clubName} followed up at age 18 with a trial invite!")
        } else {
          // Recheck complete; no longer watching if ineligible.
          notices.add("${entry.clubName} decided not to invite you at age 18.")
        }
      }
      watchlist = stillWatching
    }

    // Age 15 written promise & Age 16/17 first pro contract offer.
    val activeClubForContract = getClub(save.copy(clubId = clubId))
    if (activeClubForContract != null && save.signedProContract == null) {
      val keyAvg = archetypeKeyAverage(player.copy(age = nextAge))
      val needed = clubLevel(nextAge, activeClubForContract)
      val minProAge = minProContractAge(player.nationalityId)

      if (nextAge == PROMISE_AGE && promiseClubId == null) {
        if (keyAvg >= needed + 1.0 && trust >= 55) {
          promiseClubId = activeClubForContract.id
          notices.add("${activeClubForContract.name} gave you a written promise of a pro contract!")
        }
      }

      if (nextAge >= minProAge && proOffer == null) {
        val promiseHonoured = promiseClubId == activeClubForContract.id && trust >= 45
        val openingReason =
          if (!promiseHonoured) {
            evaluateDebutOfferOpening(
              age = nextAge,
              nationId = player.nationalityId,
              clubTier = activeClubForContract.tier,
              recentGames = recentGames,
              coachTrust = trust,
              keyAttributeAverage = keyAvg,
              clubLevelNeeded = needed,
              newManagerThisMonth = newManagerThisMonth,
              rng = rng,
            )
          } else {
            null
          }
        if (promiseHonoured || openingReason != null) {
          proOffer =
            ClubOffer(
              id = "pro_${activeClubForContract.id}_$nextIsoDate",
              clubId = activeClubForContract.id,
              clubName = activeClubForContract.name,
              nationId = activeClubForContract.nationId,
              tier = activeClubForContract.tier,
              isProContract = true,
              monthlyWage = proMonthlyWage(activeClubForContract),
              askedForMore = false,
              isPromiseHonoured = promiseHonoured,
              offeredDate = nextIsoDate,
            )
          val msgText =
            when {
              promiseHonoured ->
                "${activeClubForContract.name} honoured their written promise with a pro contract offer!"
              openingReason == OpeningReason.INJURY ->
                "An injury in the first team opened a spot! ${activeClubForContract.name} offered you a pro contract."
              openingReason == OpeningReason.POOR_FORM ->
                "Poor form ahead of you opened a spot! ${activeClubForContract.name} offered you a pro contract."
              else ->
                "The new manager wants to give you a chance! ${activeClubForContract.name} offered you a pro contract."
            }
          notices.add(msgText)
          updatedInbox =
            appendCoachInboxMessage(
              inbox = updatedInbox,
              dateIso = nextIsoDate,
              monthLabel = nextIsoDate.substring(0, 7),
              title = "First-team debut & pro contract offer",
              body = msgText,
            )
        }
      }
    }

    val nextCustomClub = if (clubId != null && save.customClub?.id == clubId) save.customClub else null
    val nextPlayer = player.copy(hiddenScoutVisibility = vis, academyTier = academyTier)
    val nextSave =
      save.copy(
        player = nextPlayer,
        clubId = clubId,
        customClub = nextCustomClub,
        coachTrust = trust,
        teammateHarmony = harmony,
        academyWarningActive = warning,
        lastClubAgeGroup = lastAgeGroup,
        playingAgeGroup = playingGroup,
        recentAcademyGames = recentGames,
        promotionInviteGroup = inviteGroup,
        promotionQualifyingMonths = qualMonths,
        inbox = updatedInbox,
        proPromiseClubId = promiseClubId,
        proContractOffer = proOffer,
        foreignWatchlist = watchlist,
        trialInvites = invites,
        lastSeasonYearChecked = lastSeasonYear,
        leagueSeason = if (clubId != save.clubId) null else updatedLeagueSeason,
        lastCompletedLeagueSeason = archivedLeagueSeason,
        activeAcademyWeekRun = if (clubId != save.clubId) null else save.activeAcademyWeekRun,
        academyWeeklyState =
          if (clubId != save.clubId) {
            save.academyWeeklyState.copy(
              currentWeek = 1,
              sitOutTeamTraining = false,
              monthAccumulator = null,
              awaitingNextAugustLeague = false,
            )
          } else {
            save.academyWeeklyState
          },
        scoutNotices = (save.scoutNotices + notices).takeLast(12),
      )

    // Prompt 5 rule 1: call RelationshipsEngine.applyMonthlyDecayAndChecks monthly in the academy
    // with the player's real key attribute average and club level needed.
    val activeAcademyClub = getClub(nextSave)
    val finalSave =
      if (save.signedProContract == null && save.proCareer == null && activeAcademyClub != null) {
        val realKeyAvg = archetypeKeyAverage(nextSave.player.copy(age = nextAge))
        val realClubLevel = clubLevel(nextAge, activeAcademyClub)
        val (afterRel, relNotices) =
          RelationshipsEngine.applyMonthlyDecayAndChecks(
            save = nextSave.copy(player = nextSave.player.copy(age = nextAge)),
            hadRest = restSlots > 0,
            hadFriends = friendsSlots > 0,
            spentTimeIds = spentTimeIds,
            lastMonthForm = nextSave.currentForm,
            keyAttributeAverage = realKeyAvg,
            clubLevelNeeded = realClubLevel,
            rng = rng,
          )
        updatedRelationships = afterRel.relationships
        notices.addAll(relNotices)
        afterRel.copy(
          player = afterRel.player.copy(age = nextSave.player.age),
          relationships = updatedRelationships,
          scoutNotices = (afterRel.scoutNotices + relNotices).takeLast(12),
        )
      } else {
        nextSave
      }
    return finalSave to notices
  }

  private fun appendCoachInboxMessage(
    inbox: InboxState,
    dateIso: String,
    monthLabel: String,
    title: String,
    body: String,
  ): InboxState {
    val seq = inbox.nextSequenceNumber
    val msg =
      InboxMessage(
        id = "age_group_${dateIso}_$seq",
        tab = InboxTab.PROFESSIONAL,
        category = InboxCategory.COACH,
        sender = "Head Coach",
        title = title,
        body = body,
        dateIso = dateIso,
        monthLabel = monthLabel,
        unread = true,
        sequenceNumber = seq,
      )
    return inbox.copy(
      messages = listOf(msg) + inbox.messages,
      nextSequenceNumber = seq + 1L,
    )
  }

  enum class OpeningReason {
    INJURY,
    POOR_FORM,
    NEW_MANAGER,
  }

  companion object {
    const val EFFECT_SCOUT_MAGNET: String = "noticed_more"
    const val TRIAL_CHALLENGE_PASS_RATING: Double = 7.5
    const val TRIAL_CHALLENGE_FAIL_RATING: Double = 5.0
    const val DEBUT_MIN_AVG_RATING: Double = 7.8
    const val DEBUT_GAMES_REQUIRED: Int = 10

    fun debutTrustRequired(tier: ClubTier): Int =
      when (tier) {
        ClubTier.C -> 68
        ClubTier.B -> 74
        ClubTier.A -> 80
      }

    fun debutAttributeOffset(tier: ClubTier): Double =
      when (tier) {
        ClubTier.C -> -0.5
        ClubTier.B -> 0.0
        ClubTier.A -> 0.5
      }

    fun debutOpeningChance(tier: ClubTier): Double =
      when (tier) {
        ClubTier.C -> 0.16
        ClubTier.B -> 0.10
        ClubTier.A -> 0.05
      }

    fun debutBreakthroughChance(age: Int, tier: ClubTier): Double =
      when {
        age <= 15 -> 0.0
        age == 16 -> when (tier) {
          ClubTier.C -> 0.04
          ClubTier.B -> 0.02
          ClubTier.A -> 0.01
        }
        age == 17 -> when (tier) {
          ClubTier.C -> 0.16
          ClubTier.B -> 0.09
          ClubTier.A -> 0.05
        }
        age == 18 -> when (tier) {
          ClubTier.C -> 0.55
          ClubTier.B -> 0.38
          ClubTier.A -> 0.24
        }
        age == 19 -> when (tier) {
          ClubTier.C -> 0.72
          ClubTier.B -> 0.54
          ClubTier.A -> 0.36
        }
        else -> when (tier) {
          ClubTier.C -> 0.75
          ClubTier.B -> 0.60
          ClubTier.A -> 0.40
        }
      }

    /**
     * Prompt 5 rules 3 & 5: evaluates whether a youth player earns a first-team debut / pro offer
     * this month. Returns the opening reason when offered, or null otherwise.
     */
    fun evaluateDebutOfferOpening(
      age: Int,
      nationId: String,
      clubTier: ClubTier,
      recentGames: List<AcademyGameEntry>,
      coachTrust: Int,
      keyAttributeAverage: Double,
      clubLevelNeeded: Double,
      newManagerThisMonth: Boolean,
      rng: Random,
    ): OpeningReason? {
      if (age < 16 || age < minProContractAge(nationId)) return null
      val last10 = recentGames.takeLast(DEBUT_GAMES_REQUIRED)
      if (last10.size < DEBUT_GAMES_REQUIRED) return null
      if (last10.map { it.rating }.average() < DEBUT_MIN_AVG_RATING - 1e-9) return null
      if (coachTrust < debutTrustRequired(clubTier)) return null
      if (keyAttributeAverage < clubLevelNeeded + debutAttributeOffset(clubTier)) return null

      val opening =
        if (newManagerThisMonth) {
          OpeningReason.NEW_MANAGER
        } else {
          val roll = rng.nextDouble()
          val chance = debutOpeningChance(clubTier)
          when {
            roll < chance * 0.625 -> OpeningReason.INJURY
            roll < chance -> OpeningReason.POOR_FORM
            else -> null
          }
        } ?: return null

      return if (rng.nextDouble() < debutBreakthroughChance(age, clubTier)) opening else null
    }

    fun clubLevel(age: Int, tier: ClubTier): Double {
      val baseC = 3.0 + (age - 12) * 1.1
      return baseC + tier.levelOffset
    }

    fun clubLevel(age: Int, club: ClubDefinition): Double {
      val baseC = 3.0 + (age - 12) * 1.1
      return baseC + club.effectiveLevelOffset
    }

    fun proClubLevel(club: ClubDefinition): Int =
      proLevelForTier(club.tier, club.midGroup.takeIf { club.nationId == "england" })

    fun proLevelForTier(tier: ClubTier, englandMidGroup: Int?): Int =
      when (tier) {
        ClubTier.A -> 15
        ClubTier.B -> if (englandMidGroup == 2) 11 else 12
        ClubTier.C -> 8
      }

    fun proMonthlyWage(club: ClubDefinition): Long =
      when (club.tier) {
        ClubTier.A -> 2_000L
        ClubTier.B -> if (club.nationId == "england" && club.midGroup == 2) 400L else 600L
        ClubTier.C -> 150L
      }

    fun divisionLabel(club: ClubDefinition): String =
      when {
        club.nationId == "england" && club.tier == ClubTier.B && club.midGroup == 2 -> "League One"
        club.nationId == "england" && club.tier == ClubTier.B -> "Championship"
        club.tier == ClubTier.A -> "Top Division (A)"
        club.tier == ClubTier.B -> "Second Division (B)"
        else -> "Third Division (C)"
      }

    fun contractEndYear(isoDate: String, years: Int): Int {
      val parts = isoDate.split('-')
      val year = parts[0].toInt()
      val month = parts[1].toInt()
      // Contracts expire after June. Aug-May contracts count that finishing season as Year 1.
      return if (month <= 5) year + years - 1 else year + years
    }

    fun minProContractAge(nationalityId: String): Int =
      if (nationalityId == "england") ENGLAND_MIN_PRO_AGE else DEFAULT_MIN_PRO_AGE

    fun newCoachTrust(reputation: Int): Int =
      (40 + reputation / 5).coerceIn(0, 100)

    fun trustDeltaForMatchRating(rating: Double): Int =
      when {
        rating >= 7.0 -> 3
        rating < 5.5 -> -3
        else -> 0
      }

    fun computeScoutChance(
      visibility: Int,
      isTournament: Boolean,
      hasScoutMagnet: Boolean,
    ): Double {
      val v = visibility.coerceIn(0, 100)
      val base = if (isTournament) (v / 200.0) + 0.03 else (v / 600.0)
      val mult = if (hasScoutMagnet) 1.5 else 1.0
      return (base * mult).coerceIn(0.0, 1.0)
    }

    private val ALL_NATIONS =
      listOf(
        "south_africa",
        "england",
        "spain",
        "germany",
        "france",
        "italy",
        "brazil",
        "argentina",
        "portugal",
        "netherlands",
        "nigeria",
        "ghana",
      )

    fun neighboursFor(nationId: String): List<String> =
      when (nationId) {
        "england" -> listOf("france", "germany", "spain", "italy", "netherlands")
        "france" -> listOf("england", "germany", "spain", "italy", "netherlands")
        "germany" -> listOf("england", "france", "spain", "italy", "netherlands")
        "spain" -> listOf("england", "france", "germany", "italy", "portugal")
        "italy" -> listOf("england", "france", "germany", "spain")
        "portugal" -> listOf("spain")
        "netherlands" -> listOf("england", "germany", "france")
        "brazil" -> listOf("argentina")
        "argentina" -> listOf("brazil")
        "nigeria" -> listOf("ghana")
        "ghana" -> listOf("nigeria")
        else -> emptyList() // South Africa has none -> falls back to far
      }

    fun farNationsFor(nationId: String): List<String> {
      val neighbours = neighboursFor(nationId).toSet()
      return ALL_NATIONS.filter { it != nationId && it !in neighbours }
    }

    fun pickScoutOriginNation(playerNationId: String, rng: Random): String {
      val roll = rng.nextDouble()
      val neighbours = neighboursFor(playerNationId)
      val far = farNationsFor(playerNationId)
      return when {
        roll < 0.80 -> playerNationId
        roll < 0.95 -> {
          if (neighbours.isNotEmpty()) neighbours[rng.nextInt(neighbours.size)]
          else far[rng.nextInt(far.size)]
        }
        else -> far[rng.nextInt(far.size)]
      }
    }

    /**
     * Exact 4 free Normal academy training slots per position group (answer #3).
     */
    fun freeAcademyTrainingGroups(position: Position): List<AttributeGroup> =
      when (MomentGroup.fromPosition(position)) {
        MomentGroup.GK -> listOf(
          AttributeGroup.GOALKEEPING,
          AttributeGroup.GOALKEEPING,
          AttributeGroup.POWER_AND_FITNESS,
          AttributeGroup.MENTALITY,
        )
        MomentGroup.DEF -> listOf(
          AttributeGroup.DEFENDING,
          AttributeGroup.DEFENDING,
          AttributeGroup.POWER_AND_FITNESS,
          AttributeGroup.SPEED,
        )
        MomentGroup.MID -> listOf(
          AttributeGroup.PASSING_AND_SET_PIECES,
          AttributeGroup.PASSING_AND_SET_PIECES,
          AttributeGroup.BALL_CONTROL,
          AttributeGroup.MENTALITY,
        )
        MomentGroup.WIDE -> listOf(
          AttributeGroup.SPEED,
          AttributeGroup.SPEED,
          AttributeGroup.BALL_CONTROL,
          AttributeGroup.PASSING_AND_SET_PIECES,
        )
        MomentGroup.ATT -> listOf(
          AttributeGroup.ATTACKING,
          AttributeGroup.ATTACKING,
          AttributeGroup.BALL_CONTROL,
          AttributeGroup.SPEED,
        )
      }

    fun isOnCooldown(clubId: String, currentIsoDate: String, cooldowns: Map<String, String>): Boolean {
      val until = cooldowns[clubId] ?: return false
      return compareIsoDates(until, currentIsoDate) > 0
    }

    fun parseMonth(isoDate: String): Int = isoDate.split('-')[1].toInt()

    fun addMonths(isoDate: String, months: Int): String {
      val parts = isoDate.split('-')
      var year = parts[0].toInt()
      var month = parts[1].toInt() + months
      while (month > 12) {
        month -= 12
        year += 1
      }
      while (month < 1) {
        month += 12
        year -= 1
      }
      return "%04d-%02d-%02d".format(year, month, parts[2].toInt())
    }

    fun compareIsoDates(a: String, b: String): Int = a.compareTo(b)
  }
}
