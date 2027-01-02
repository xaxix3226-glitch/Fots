package com.example.data.json

import com.example.domain.logic.FormationStyle
import com.example.domain.logic.MatchLineupPlayer
import com.example.domain.logic.MatchStrengthEngine
import com.example.domain.model.AcademyGameEntry
import com.example.domain.model.AcademyLeague
import com.example.domain.model.AttributeBaseline
import com.example.domain.model.AcademyWeeklyState
import com.example.domain.model.AcademyMonthAccumulator
import com.example.domain.model.ActiveAcademyWeekRun
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.StrikerDrillType
import com.example.domain.model.InboxState
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.PlayerTally
import com.example.domain.model.RelationshipState
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SeasonRecord
import com.example.domain.model.ShopState
import com.example.domain.model.TournamentHistoryRecord
import com.example.domain.model.TournamentHistoryTotals
import com.example.domain.model.AcademyTier
import com.example.domain.model.ClubCoach
import com.example.domain.model.ClubPlayer
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubSquadState
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.SquadLevel
import com.example.domain.model.ActiveChallengeState
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.ActiveMonthRun
import com.example.domain.model.ActiveProWeekRun
import com.example.domain.model.ActiveScenarioState
import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.ActiveTrialState
import com.example.domain.model.QueuedFollowUp
import com.example.domain.model.ScenarioChoice
import com.example.domain.model.ScenarioCondition
import com.example.domain.model.ScenarioDefinition
import com.example.domain.model.ScenarioEffect
import com.example.domain.model.ScenarioOutcome
import com.example.domain.model.AgeGroup
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeChange
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.ClubTier
import com.example.domain.model.ClubWheelOption
import com.example.domain.model.CoachTrainingIntensity
import com.example.domain.model.CommentContext
import com.example.domain.model.CommentSpeaker
import com.example.domain.model.ContractSummary
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.EnergyBand
import com.example.domain.model.FamilyWealth
import com.example.domain.model.ForeignWatchEntry
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.HalfTimeChoice
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchLogEntry
import com.example.domain.model.MatchMoment
import com.example.domain.model.MatchPhase
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentChoice
import com.example.domain.model.MomentGroup
import com.example.domain.model.MomentRatingEntry
import com.example.domain.model.MomentSize
import com.example.domain.model.ScheduledBgGoal
import com.example.domain.model.SubEvent
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthReport
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.Nation
import com.example.domain.model.PRO_WEEKLY_SLOT_COUNT
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProMessage
import com.example.domain.model.ProMessageType
import com.example.domain.model.ProRole
import com.example.domain.model.ReportCardSummary
import com.example.domain.model.SaveGame
import com.example.domain.model.ScheduledMatchMoment
import com.example.domain.model.SkillRarity
import com.example.domain.model.SlotActivityType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TournamentCommentary
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.TrialOpportunity
import com.example.domain.model.TrophyEntry
import com.example.domain.model.TrophyKind
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class NationDto(
  val id: String,
  val name: String,
  val countryCode: String,
  val flagEmoji: String = "",
  val hometowns: List<String> = emptyList(),
) {
  fun toDomain(): Nation =
    Nation(
      id = id,
      name = name,
      countryCode = countryCode,
      flagEmoji = flagEmoji,
      hometowns = hometowns,
    )
}

@JsonClass(generateAdapter = true)
data class ArchetypeDto(
  val id: String,
  val name: String,
  val positions: List<String>,
  val keyAttributes: List<String>,
  val description: String = "",
) {
  fun toDomain(): Archetype =
    Archetype(
      id = id,
      name = name,
      positions = positions.map { Position.valueOf(it) },
      keyAttributes = keyAttributes.map { AttributeKey.fromJsonKey(it) },
      description = description,
    )
}

@JsonClass(generateAdapter = true)
data class SpecialSkillDto(
  val id: String,
  val name: String,
  val rarity: String,
  val description: String,
  val bonuses: Map<String, Int> = emptyMap(),
  val effectId: String? = null,
  val excludedPositions: List<String> = emptyList(),
) {
  fun toDomain(): SpecialSkill =
    SpecialSkill(
      id = id,
      name = name,
      rarity = SkillRarity.fromCode(rarity),
      description = description,
      bonuses = bonuses.entries.associate { (k, v) -> AttributeKey.fromJsonKey(k) to v },
      effectId = effectId,
      excludedPositions = excludedPositions.map { Position.valueOf(it) },
    )
}

@JsonClass(generateAdapter = true)
data class AttributeValueDto(
  val value: Int,
  val progress: Double,
) {
  fun toDomain(): AttributeValue = AttributeValue(value = value, progress = progress)

  companion object {
    fun fromDomain(domain: AttributeValue): AttributeValueDto =
      AttributeValueDto(value = domain.value, progress = domain.progress)
  }
}

@JsonClass(generateAdapter = true)
data class BallControlAttributesDto(
  val firstTouch: AttributeValueDto,
  val dribbling: AttributeValueDto,
  val weakFoot: AttributeValueDto,
  val flair: AttributeValueDto,
) {
  fun toDomain(): BallControlAttributes =
    BallControlAttributes(
      firstTouch = firstTouch.toDomain(),
      dribbling = dribbling.toDomain(),
      weakFoot = weakFoot.toDomain(),
      flair = flair.toDomain(),
    )

  companion object {
    fun fromDomain(domain: BallControlAttributes): BallControlAttributesDto =
      BallControlAttributesDto(
        firstTouch = AttributeValueDto.fromDomain(domain.firstTouch),
        dribbling = AttributeValueDto.fromDomain(domain.dribbling),
        weakFoot = AttributeValueDto.fromDomain(domain.weakFoot),
        flair = AttributeValueDto.fromDomain(domain.flair),
      )
  }
}

@JsonClass(generateAdapter = true)
data class PassingAndSetPiecesAttributesDto(
  val passing: AttributeValueDto,
  val vision: AttributeValueDto,
  val crossing: AttributeValueDto,
  val corners: AttributeValueDto,
  val freeKicks: AttributeValueDto,
  val penalties: AttributeValueDto,
) {
  fun toDomain(): PassingAndSetPiecesAttributes =
    PassingAndSetPiecesAttributes(
      passing = passing.toDomain(),
      vision = vision.toDomain(),
      crossing = crossing.toDomain(),
      corners = corners.toDomain(),
      freeKicks = freeKicks.toDomain(),
      penalties = penalties.toDomain(),
    )

  companion object {
    fun fromDomain(domain: PassingAndSetPiecesAttributes): PassingAndSetPiecesAttributesDto =
      PassingAndSetPiecesAttributesDto(
        passing = AttributeValueDto.fromDomain(domain.passing),
        vision = AttributeValueDto.fromDomain(domain.vision),
        crossing = AttributeValueDto.fromDomain(domain.crossing),
        corners = AttributeValueDto.fromDomain(domain.corners),
        freeKicks = AttributeValueDto.fromDomain(domain.freeKicks),
        penalties = AttributeValueDto.fromDomain(domain.penalties),
      )
  }
}

@JsonClass(generateAdapter = true)
data class AttackingAttributesDto(
  val shooting: AttributeValueDto,
  val heading: AttributeValueDto,
) {
  fun toDomain(): AttackingAttributes =
    AttackingAttributes(
      shooting = shooting.toDomain(),
      heading = heading.toDomain(),
    )

  companion object {
    fun fromDomain(domain: AttackingAttributes): AttackingAttributesDto =
      AttackingAttributesDto(
        shooting = AttributeValueDto.fromDomain(domain.shooting),
        heading = AttributeValueDto.fromDomain(domain.heading),
      )
  }
}

@JsonClass(generateAdapter = true)
data class DefendingAttributesDto(
  val tackling: AttributeValueDto,
  val marking: AttributeValueDto,
  val positioning: AttributeValueDto,
  val anticipation: AttributeValueDto,
) {
  fun toDomain(): DefendingAttributes =
    DefendingAttributes(
      tackling = tackling.toDomain(),
      marking = marking.toDomain(),
      positioning = positioning.toDomain(),
      anticipation = anticipation.toDomain(),
    )

  companion object {
    fun fromDomain(domain: DefendingAttributes): DefendingAttributesDto =
      DefendingAttributesDto(
        tackling = AttributeValueDto.fromDomain(domain.tackling),
        marking = AttributeValueDto.fromDomain(domain.marking),
        positioning = AttributeValueDto.fromDomain(domain.positioning),
        anticipation = AttributeValueDto.fromDomain(domain.anticipation),
      )
  }
}

@JsonClass(generateAdapter = true)
data class SpeedAttributesDto(
  val pace: AttributeValueDto,
  val acceleration: AttributeValueDto,
  val agility: AttributeValueDto,
  val balance: AttributeValueDto,
) {
  fun toDomain(): SpeedAttributes =
    SpeedAttributes(
      pace = pace.toDomain(),
      acceleration = acceleration.toDomain(),
      agility = agility.toDomain(),
      balance = balance.toDomain(),
    )

  companion object {
    fun fromDomain(domain: SpeedAttributes): SpeedAttributesDto =
      SpeedAttributesDto(
        pace = AttributeValueDto.fromDomain(domain.pace),
        acceleration = AttributeValueDto.fromDomain(domain.acceleration),
        agility = AttributeValueDto.fromDomain(domain.agility),
        balance = AttributeValueDto.fromDomain(domain.balance),
      )
  }
}

@JsonClass(generateAdapter = true)
data class PowerAndFitnessAttributesDto(
  val strength: AttributeValueDto,
  val stamina: AttributeValueDto,
  val jumping: AttributeValueDto,
  val naturalFitness: AttributeValueDto,
) {
  fun toDomain(): PowerAndFitnessAttributes =
    PowerAndFitnessAttributes(
      strength = strength.toDomain(),
      stamina = stamina.toDomain(),
      jumping = jumping.toDomain(),
      naturalFitness = naturalFitness.toDomain(),
    )

  companion object {
    fun fromDomain(domain: PowerAndFitnessAttributes): PowerAndFitnessAttributesDto =
      PowerAndFitnessAttributesDto(
        strength = AttributeValueDto.fromDomain(domain.strength),
        stamina = AttributeValueDto.fromDomain(domain.stamina),
        jumping = AttributeValueDto.fromDomain(domain.jumping),
        naturalFitness = AttributeValueDto.fromDomain(domain.naturalFitness),
      )
  }
}

@JsonClass(generateAdapter = true)
data class MentalityAttributesDto(
  val composure: AttributeValueDto,
  val concentration: AttributeValueDto,
  val decisions: AttributeValueDto,
  val aggression: AttributeValueDto,
  val workRate: AttributeValueDto,
  val teamwork: AttributeValueDto,
  val determination: AttributeValueDto,
  val leadership: AttributeValueDto,
) {
  fun toDomain(): MentalityAttributes =
    MentalityAttributes(
      composure = composure.toDomain(),
      concentration = concentration.toDomain(),
      decisions = decisions.toDomain(),
      aggression = aggression.toDomain(),
      workRate = workRate.toDomain(),
      teamwork = teamwork.toDomain(),
      determination = determination.toDomain(),
      leadership = leadership.toDomain(),
    )

  companion object {
    fun fromDomain(domain: MentalityAttributes): MentalityAttributesDto =
      MentalityAttributesDto(
        composure = AttributeValueDto.fromDomain(domain.composure),
        concentration = AttributeValueDto.fromDomain(domain.concentration),
        decisions = AttributeValueDto.fromDomain(domain.decisions),
        aggression = AttributeValueDto.fromDomain(domain.aggression),
        workRate = AttributeValueDto.fromDomain(domain.workRate),
        teamwork = AttributeValueDto.fromDomain(domain.teamwork),
        determination = AttributeValueDto.fromDomain(domain.determination),
        leadership = AttributeValueDto.fromDomain(domain.leadership),
      )
  }
}

@JsonClass(generateAdapter = true)
data class GoalkeeperAttributesDto(
  val handling: AttributeValueDto,
  val reflexes: AttributeValueDto,
  val oneOnOnes: AttributeValueDto,
  val distribution: AttributeValueDto,
) {
  fun toDomain(): GoalkeeperAttributes =
    GoalkeeperAttributes(
      handling = handling.toDomain(),
      reflexes = reflexes.toDomain(),
      oneOnOnes = oneOnOnes.toDomain(),
      distribution = distribution.toDomain(),
    )

  companion object {
    fun fromDomain(domain: GoalkeeperAttributes): GoalkeeperAttributesDto =
      GoalkeeperAttributesDto(
        handling = AttributeValueDto.fromDomain(domain.handling),
        reflexes = AttributeValueDto.fromDomain(domain.reflexes),
        oneOnOnes = AttributeValueDto.fromDomain(domain.oneOnOnes),
        distribution = AttributeValueDto.fromDomain(domain.distribution),
      )
  }
}

@JsonClass(generateAdapter = true)
data class PlayerAttributesDto(
  val ballControl: BallControlAttributesDto,
  val passingAndSetPieces: PassingAndSetPiecesAttributesDto,
  val attacking: AttackingAttributesDto,
  val defending: DefendingAttributesDto,
  val speed: SpeedAttributesDto,
  val powerAndFitness: PowerAndFitnessAttributesDto,
  val mentality: MentalityAttributesDto,
  val goalkeeping: GoalkeeperAttributesDto? = null,
) {
  fun toDomain(): PlayerAttributes =
    PlayerAttributes(
      ballControl = ballControl.toDomain(),
      passingAndSetPieces = passingAndSetPieces.toDomain(),
      attacking = attacking.toDomain(),
      defending = defending.toDomain(),
      speed = speed.toDomain(),
      powerAndFitness = powerAndFitness.toDomain(),
      mentality = mentality.toDomain(),
      goalkeeping = goalkeeping?.toDomain(),
    )

  companion object {
    fun fromDomain(domain: PlayerAttributes): PlayerAttributesDto =
      PlayerAttributesDto(
        ballControl = BallControlAttributesDto.fromDomain(domain.ballControl),
        passingAndSetPieces = PassingAndSetPiecesAttributesDto.fromDomain(domain.passingAndSetPieces),
        attacking = AttackingAttributesDto.fromDomain(domain.attacking),
        defending = DefendingAttributesDto.fromDomain(domain.defending),
        speed = SpeedAttributesDto.fromDomain(domain.speed),
        powerAndFitness = PowerAndFitnessAttributesDto.fromDomain(domain.powerAndFitness),
        mentality = MentalityAttributesDto.fromDomain(domain.mentality),
        goalkeeping = domain.goalkeeping?.let { GoalkeeperAttributesDto.fromDomain(it) },
      )
  }
}

@JsonClass(generateAdapter = true)
data class InjuryDto(
  val id: String,
  val name: String,
  val severity: String,
  val daysRemaining: Int,
  val recurrenceCount: Int,
  val physioUsed: Boolean = false,
) {
  fun toDomain(): Injury =
    Injury(
      id = id,
      name = name,
      severity = InjurySeverity.valueOf(severity),
      daysRemaining = daysRemaining,
      recurrenceCount = recurrenceCount,
      physioUsed = physioUsed,
    )

  companion object {
    fun fromDomain(domain: Injury): InjuryDto =
      InjuryDto(
        id = domain.id,
        name = domain.name,
        severity = domain.severity.name,
        daysRemaining = domain.daysRemaining,
        recurrenceCount = domain.recurrenceCount,
        physioUsed = domain.physioUsed,
      )
  }
}

@JsonClass(generateAdapter = true)
data class PlayerDto(
  val firstName: String,
  val lastName: String = "",
  val nationalityId: String,
  val hometown: String = "",
  val position: String,
  val archetypeId: String,
  val specialSkills: List<String>,
  val age: Int,
  val gameDate: String,
  val attributes: PlayerAttributesDto,
  val hiddenGrowthRate: Double,
  val energy: Int,
  val happiness: Int,
  val school: Int,
  val reputation: Int,
  val hiddenScoutVisibility: Int,
  val money: Long,
  val familyWealth: String,
  val academyTier: String? = null,
  val injuries: List<InjuryDto>,
  val heightCm: Int = 0,
) {
  fun toDomain(): Player {
    val pos = Position.valueOf(position)
    return Player(
      firstName = firstName,
      lastName = lastName,
      nationalityId = nationalityId,
      hometown = hometown,
      position = pos,
      archetypeId = archetypeId,
      specialSkills = specialSkills,
      age = age,
      gameDate = gameDate,
      attributes = attributes.toDomain(),
      hiddenGrowthRate = hiddenGrowthRate,
      energy = energy,
      happiness = happiness,
      school = school,
      reputation = reputation,
      hiddenScoutVisibility = hiddenScoutVisibility,
      money = money,
      familyWealth = FamilyWealth.valueOf(familyWealth),
      academyTier = academyTier?.let { AcademyTier.valueOf(it) },
      injuries = injuries.map { it.toDomain() },
      heightCm = heightCm,
    )
  }

  companion object {
    fun fromDomain(domain: Player): PlayerDto =
      PlayerDto(
        firstName = domain.firstName,
        lastName = domain.lastName,
        nationalityId = domain.nationalityId,
        hometown = domain.hometown,
        position = domain.position.name,
        archetypeId = domain.archetypeId,
        specialSkills = domain.specialSkills,
        age = domain.age,
        gameDate = domain.gameDate,
        attributes = PlayerAttributesDto.fromDomain(domain.attributes),
        hiddenGrowthRate = domain.hiddenGrowthRate,
        energy = domain.energy,
        happiness = domain.happiness,
        school = domain.school,
        reputation = domain.reputation,
        hiddenScoutVisibility = domain.hiddenScoutVisibility,
        money = domain.money,
        familyWealth = domain.familyWealth.name,
        academyTier = domain.academyTier?.name,
        injuries = domain.injuries.map { InjuryDto.fromDomain(it) },
        heightCm = domain.heightCm,
      )
  }
}

@JsonClass(generateAdapter = true)
data class InjuryDefinitionDto(
  val id: String,
  val name: String,
  val severity: String,
) {
  fun toDomain(): InjuryDefinition =
    InjuryDefinition(
      id = id,
      name = name,
      severity = InjurySeverity.valueOf(severity),
    )
}

@JsonClass(generateAdapter = true)
data class MonthCommentTemplateDto(
  val id: String,
  val speaker: String,
  val context: String,
  val text: String,
) {
  fun toDomain(): MonthCommentTemplate =
    MonthCommentTemplate(
      id = id,
      speaker = CommentSpeaker.valueOf(speaker),
      context = CommentContext.valueOf(context),
      text = text,
    )
}

@JsonClass(generateAdapter = true)
data class PlanSlotDto(
  val type: String,
  val group: String? = null,
  val targetPersonId: String? = null,
  val targetPersonName: String? = null,
) {
  fun toDomain(): PlanSlot =
    PlanSlot(
      type = SlotActivityType.valueOf(type),
      group = group?.let { AttributeGroup.valueOf(it) },
      targetPersonId = targetPersonId,
      targetPersonName = targetPersonName,
    )

  companion object {
    fun fromDomain(domain: PlanSlot): PlanSlotDto =
      PlanSlotDto(
        type = domain.type.name,
        group = domain.group?.name,
        targetPersonId = domain.targetPersonId,
        targetPersonName = domain.targetPersonName,
      )
  }
}

@JsonClass(generateAdapter = true)
data class AcademyMonthAccumulatorDto(
  val startDate: String = "",
  val monthLabel: String = "",
  val seed: Long = 0L,
  val startAttributesSnapshot: Map<String, Int> = emptyMap(),
  val startEnergy: Int = 100,
  val executedTrainingSlots: Map<String, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<InjuryDto> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: String? = null,
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val leagueMatchesAttempted: Int = 0,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val monthBigSuccesses: Int = 0,
  val monthFriendsSlots: Int = 0,
  val monthRestSlots: Int = 0,
  val monthSpentTimeIds: List<String> = emptyList(),
  val scoutEventsThisMonth: List<String> = emptyList(),
  val bestRatingThisMonth: Double = 0.0,
  val monthStartApplied: Boolean = false,
) {
  fun toDomain(): AcademyMonthAccumulator =
    AcademyMonthAccumulator(
      startDate = startDate,
      monthLabel = monthLabel,
      seed = seed,
      startAttributesSnapshot =
        startAttributesSnapshot.entries.associate { (k, v) -> AttributeKey.valueOf(k) to v },
      startEnergy = startEnergy,
      executedTrainingSlots =
        executedTrainingSlots.entries.associate { (k, v) -> AttributeGroup.valueOf(k) to v },
      hadAnyInjuredDays = hadAnyInjuredDays,
      newInjuries = newInjuries.map { it.toDomain() },
      recoveredInjuryNames = recoveredInjuryNames,
      majorInjuryLossAttribute = majorInjuryLossAttribute?.let { AttributeKey.valueOf(it) },
      reputationDelta = reputationDelta,
      matchesPlayed = matchesPlayed,
      challengesPlayed = challengesPlayed,
      leagueMatchesAttempted = leagueMatchesAttempted,
      leagueMatchesPlayed = leagueMatchesPlayed,
      leagueMatchSummaries = leagueMatchSummaries,
      monthBigSuccesses = monthBigSuccesses,
      monthFriendsSlots = monthFriendsSlots,
      monthRestSlots = monthRestSlots,
      monthSpentTimeIds = monthSpentTimeIds,
      scoutEventsThisMonth = scoutEventsThisMonth,
      bestRatingThisMonth = bestRatingThisMonth,
      monthStartApplied = monthStartApplied,
    )

  companion object {
    fun fromDomain(domain: AcademyMonthAccumulator): AcademyMonthAccumulatorDto =
      AcademyMonthAccumulatorDto(
        startDate = domain.startDate,
        monthLabel = domain.monthLabel,
        seed = domain.seed,
        startAttributesSnapshot =
          domain.startAttributesSnapshot.entries.associate { (k, v) -> k.name to v },
        startEnergy = domain.startEnergy,
        executedTrainingSlots =
          domain.executedTrainingSlots.entries.associate { (k, v) -> k.name to v },
        hadAnyInjuredDays = domain.hadAnyInjuredDays,
        newInjuries = domain.newInjuries.map { InjuryDto.fromDomain(it) },
        recoveredInjuryNames = domain.recoveredInjuryNames,
        majorInjuryLossAttribute = domain.majorInjuryLossAttribute?.name,
        reputationDelta = domain.reputationDelta,
        matchesPlayed = domain.matchesPlayed,
        challengesPlayed = domain.challengesPlayed,
        leagueMatchesAttempted = domain.leagueMatchesAttempted,
        leagueMatchesPlayed = domain.leagueMatchesPlayed,
        leagueMatchSummaries = domain.leagueMatchSummaries,
        monthBigSuccesses = domain.monthBigSuccesses,
        monthFriendsSlots = domain.monthFriendsSlots,
        monthRestSlots = domain.monthRestSlots,
        monthSpentTimeIds = domain.monthSpentTimeIds,
        scoutEventsThisMonth = domain.scoutEventsThisMonth,
        bestRatingThisMonth = domain.bestRatingThisMonth,
        monthStartApplied = domain.monthStartApplied,
      )
  }
}

@JsonClass(generateAdapter = true)
data class AcademyWeeklyStateDto(
  val currentWeek: Int = 1,
  val mondaySlot: PlanSlotDto = PlanSlotDto.fromDomain(PlanSlot.REST),
  val wednesdaySlot: PlanSlotDto = PlanSlotDto.fromDomain(PlanSlot.REST),
  val sundaySlot: PlanSlotDto = PlanSlotDto.fromDomain(PlanSlot.REST),
  val sitOutTeamTraining: Boolean = false,
  val hasReachedFirstAugust: Boolean = false,
  val awaitingNextAugustLeague: Boolean = false,
  val monthAccumulator: AcademyMonthAccumulatorDto? = null,
) {
  fun toDomain(): AcademyWeeklyState =
    AcademyWeeklyState(
      currentWeek = currentWeek,
      mondaySlot = mondaySlot.toDomain(),
      wednesdaySlot = wednesdaySlot.toDomain(),
      sundaySlot = sundaySlot.toDomain(),
      sitOutTeamTraining = sitOutTeamTraining,
      hasReachedFirstAugust = hasReachedFirstAugust,
      awaitingNextAugustLeague = awaitingNextAugustLeague,
      monthAccumulator = monthAccumulator?.toDomain(),
    )

  companion object {
    fun fromDomain(domain: AcademyWeeklyState): AcademyWeeklyStateDto =
      AcademyWeeklyStateDto(
        currentWeek = domain.currentWeek,
        mondaySlot = PlanSlotDto.fromDomain(domain.mondaySlot),
        wednesdaySlot = PlanSlotDto.fromDomain(domain.wednesdaySlot),
        sundaySlot = PlanSlotDto.fromDomain(domain.sundaySlot),
        sitOutTeamTraining = domain.sitOutTeamTraining,
        hasReachedFirstAugust = domain.hasReachedFirstAugust,
        awaitingNextAugustLeague = domain.awaitingNextAugustLeague,
        monthAccumulator =
          domain.monthAccumulator?.let { AcademyMonthAccumulatorDto.fromDomain(it) },
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveAcademyWeekRunDto(
  val startDate: String,
  val monthNumber: Int,
  val weekNumber: Int,
  val nextDayIndex: Int = 0,
  val weekSeed: Long = 0L,
  val stepCounter: Int = 0,
  val coachIntensity: String = "NORMAL",
  val satOutTeamTraining: Boolean = false,
  val teamSessionsCompleted: Int = 0,
  val teamSessionsScheduled: Int = 2,
  val hadInjuredDayThisWeek: Boolean = false,
  val pendingChallenge: ActiveChallengeStateDto? = null,
  val pendingMatch: ActiveMatchStateDto? = null,
  val pendingLeagueMatchId: String? = null,
  val pendingLeagueRoundIndex: Int? = null,
  val accumulator: AcademyMonthAccumulatorDto,
  val effortWeeklyApplied: Boolean = false,
  val streetMatchesRemaining: Int = 0,
  val challengesRemaining: Int = 0,
) {
  fun toDomain(): ActiveAcademyWeekRun =
    ActiveAcademyWeekRun(
      startDate = startDate,
      monthNumber = monthNumber,
      weekNumber = weekNumber,
      nextDayIndex = nextDayIndex,
      weekSeed = weekSeed,
      stepCounter = stepCounter,
      coachIntensity = CoachTrainingIntensity.valueOf(coachIntensity),
      satOutTeamTraining = satOutTeamTraining,
      teamSessionsCompleted = teamSessionsCompleted,
      teamSessionsScheduled = teamSessionsScheduled,
      hadInjuredDayThisWeek = hadInjuredDayThisWeek,
      pendingChallenge = pendingChallenge?.toDomain(),
      pendingMatch = pendingMatch?.toDomain(),
      pendingLeagueMatchId = pendingLeagueMatchId,
      pendingLeagueRoundIndex = pendingLeagueRoundIndex,
      accumulator = accumulator.toDomain(),
      effortWeeklyApplied = effortWeeklyApplied,
      streetMatchesRemaining = streetMatchesRemaining,
      challengesRemaining = challengesRemaining,
    )

  companion object {
    fun fromDomain(domain: ActiveAcademyWeekRun): ActiveAcademyWeekRunDto =
      ActiveAcademyWeekRunDto(
        startDate = domain.startDate,
        monthNumber = domain.monthNumber,
        weekNumber = domain.weekNumber,
        nextDayIndex = domain.nextDayIndex,
        weekSeed = domain.weekSeed,
        stepCounter = domain.stepCounter,
        coachIntensity = domain.coachIntensity.name,
        satOutTeamTraining = domain.satOutTeamTraining,
        teamSessionsCompleted = domain.teamSessionsCompleted,
        teamSessionsScheduled = domain.teamSessionsScheduled,
        hadInjuredDayThisWeek = domain.hadInjuredDayThisWeek,
        pendingChallenge =
          domain.pendingChallenge?.let { ActiveChallengeStateDto.fromDomain(it) },
        pendingMatch = domain.pendingMatch?.let { ActiveMatchStateDto.fromDomain(it) },
        pendingLeagueMatchId = domain.pendingLeagueMatchId,
        pendingLeagueRoundIndex = domain.pendingLeagueRoundIndex,
        accumulator = AcademyMonthAccumulatorDto.fromDomain(domain.accumulator),
        effortWeeklyApplied = domain.effortWeeklyApplied,
        streetMatchesRemaining = domain.streetMatchesRemaining,
        challengesRemaining = domain.challengesRemaining,
      )
  }
}

@JsonClass(generateAdapter = true)
data class MonthlyPlanDto(
  val drill1Points: Int = 0,
  val drill2Points: Int = 0,
  val drill1Group: String? = null,
  val drill2Group: String? = null,
  val restPoints: Int = 0,
  val friendsAndFamilyPoints: Int = 0,
  val jobPoints: Int = 0,
  val streetMatchPoints: Int = 0,
  val informalChallengePoints: Int = 0,
  // Legacy optional field for backward compatibility if parsed directly:
  val slots: List<PlanSlotDto>? = null,
) {
  fun toDomain(): MonthlyPlan {
    val hasEffortData =
      drill1Points > 0 ||
        drill2Points > 0 ||
        drill1Group != null ||
        drill2Group != null ||
        restPoints > 0 ||
        friendsAndFamilyPoints > 0 ||
        jobPoints > 0 ||
        streetMatchPoints > 0 ||
        informalChallengePoints > 0
    if (!hasEffortData && !slots.isNullOrEmpty()) {
      return MonthlyPlan.fromLegacySlots(
        slots = slots.map { it.toDomain() },
        position = Position.ST,
        hasActiveJob = slots.any { it.type == SlotActivityType.JOB.name },
        age = 15,
        isProMode = false,
      )
    }
    return MonthlyPlan(
      drill1Points = drill1Points.coerceIn(0, com.example.domain.model.DRILL_EFFORT_MAX),
      drill2Points = drill2Points.coerceIn(0, com.example.domain.model.DRILL_EFFORT_MAX),
      drill1Group = drill1Group?.let { runCatching { AttributeGroup.valueOf(it) }.getOrNull() },
      drill2Group = drill2Group?.let { runCatching { AttributeGroup.valueOf(it) }.getOrNull() },
      restPoints = restPoints.coerceIn(0, com.example.domain.model.MONTHLY_EFFORT_BUDGET),
      friendsAndFamilyPoints = friendsAndFamilyPoints.coerceIn(0, com.example.domain.model.MONTHLY_EFFORT_BUDGET),
      jobPoints = jobPoints.coerceIn(0, com.example.domain.model.JOB_EFFORT_MAX),
      streetMatchPoints = (streetMatchPoints.coerceIn(0, com.example.domain.model.MONTHLY_EFFORT_BUDGET) / 2) * 2,
      informalChallengePoints = (informalChallengePoints.coerceIn(0, com.example.domain.model.MONTHLY_EFFORT_BUDGET) / 2) * 2,
    )
  }

  companion object {
    fun fromDomain(domain: MonthlyPlan): MonthlyPlanDto =
      MonthlyPlanDto(
        drill1Points = domain.drill1Points,
        drill2Points = domain.drill2Points,
        drill1Group = domain.drill1Group?.name,
        drill2Group = domain.drill2Group?.name,
        restPoints = domain.restPoints,
        friendsAndFamilyPoints = domain.friendsAndFamilyPoints,
        jobPoints = domain.jobPoints,
        streetMatchPoints = domain.streetMatchPoints,
        informalChallengePoints = domain.informalChallengePoints,
      )
  }
}

@JsonClass(generateAdapter = true)
data class AttributeChangeDto(
  val attribute: String,
  val oldValue: Int,
  val newValue: Int,
) {
  fun toDomain(): AttributeChange =
    AttributeChange(
      attribute = AttributeKey.valueOf(attribute),
      oldValue = oldValue,
      newValue = newValue,
    )

  companion object {
    fun fromDomain(domain: AttributeChange): AttributeChangeDto =
      AttributeChangeDto(
        attribute = domain.attribute.name,
        oldValue = domain.oldValue,
        newValue = domain.newValue,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ReportCardSummaryDto(
  val monthName: String,
  val score: Int,
  val band: String,
  val tournamentsBlocked: Boolean,
) {
  fun toDomain(): ReportCardSummary =
    ReportCardSummary(
      monthName = monthName,
      score = score,
      band = band,
      tournamentsBlocked = tournamentsBlocked,
    )

  companion object {
    fun fromDomain(domain: ReportCardSummary): ReportCardSummaryDto =
      ReportCardSummaryDto(
        monthName = domain.monthName,
        score = domain.score,
        band = domain.band,
        tournamentsBlocked = domain.tournamentsBlocked,
      )
  }
}

@JsonClass(generateAdapter = true)
data class MonthReportDto(
  val monthLabel: String,
  val previousDate: String,
  val newDate: String,
  val ageAfter: Int,
  val startEnergy: Int,
  val endEnergy: Int,
  val attributeChanges: List<AttributeChangeDto>,
  val newInjuries: List<InjuryDto>,
  val recoveredInjuryNames: List<String>,
  val majorInjuryLossAttribute: String? = null,
  val comment: String,
  val isSelfComment: Boolean,
  val moneyDelta: Long = 0L,
  val allowanceEarned: Long = 0L,
  val jobPayEarned: Long = 0L,
  val schoolAfter: Int? = null,
  val happinessAfter: Int? = null,
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val reportCard: ReportCardSummaryDto? = null,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val stage7Notices: List<String> = emptyList(),
  val isProReport: Boolean = false,
  val tally: PlayerTally = PlayerTally(),
  val season: SeasonRecord? = null,
  val drillSummaries: List<String> = emptyList(),
) {
  fun toDomain(): MonthReport =
    MonthReport(
      monthLabel = monthLabel,
      previousDate = previousDate,
      newDate = newDate,
      ageAfter = ageAfter,
      startEnergy = startEnergy,
      endEnergy = endEnergy,
      attributeChanges = attributeChanges.map { it.toDomain() },
      newInjuries = newInjuries.map { it.toDomain() },
      recoveredInjuryNames = recoveredInjuryNames,
      majorInjuryLossAttribute = majorInjuryLossAttribute?.let { AttributeKey.valueOf(it) },
      comment = comment,
      isSelfComment = isSelfComment,
      moneyDelta = moneyDelta,
      allowanceEarned = allowanceEarned,
      jobPayEarned = jobPayEarned,
      schoolAfter = schoolAfter,
      happinessAfter = happinessAfter,
      reputationDelta = reputationDelta,
      matchesPlayed = matchesPlayed,
      challengesPlayed = challengesPlayed,
      reportCard = reportCard?.toDomain(),
      leagueMatchesPlayed = leagueMatchesPlayed,
      leagueMatchSummaries = leagueMatchSummaries,
      stage7Notices = stage7Notices,
      isProReport = isProReport,
      tally = tally,
      season = season,
      drillSummaries = drillSummaries,
    )

  companion object {
    fun fromDomain(domain: MonthReport): MonthReportDto =
      MonthReportDto(
        monthLabel = domain.monthLabel,
        previousDate = domain.previousDate,
        newDate = domain.newDate,
        ageAfter = domain.ageAfter,
        startEnergy = domain.startEnergy,
        endEnergy = domain.endEnergy,
        attributeChanges = domain.attributeChanges.map { AttributeChangeDto.fromDomain(it) },
        newInjuries = domain.newInjuries.map { InjuryDto.fromDomain(it) },
        recoveredInjuryNames = domain.recoveredInjuryNames,
        majorInjuryLossAttribute = domain.majorInjuryLossAttribute?.name,
        comment = domain.comment,
        isSelfComment = domain.isSelfComment,
        moneyDelta = domain.moneyDelta,
        allowanceEarned = domain.allowanceEarned,
        jobPayEarned = domain.jobPayEarned,
        schoolAfter = domain.schoolAfter,
        happinessAfter = domain.happinessAfter,
        reputationDelta = domain.reputationDelta,
        matchesPlayed = domain.matchesPlayed,
        challengesPlayed = domain.challengesPlayed,
        reportCard = domain.reportCard?.let { ReportCardSummaryDto.fromDomain(it) },
        leagueMatchesPlayed = domain.leagueMatchesPlayed,
        leagueMatchSummaries = domain.leagueMatchSummaries,
        stage7Notices = domain.stage7Notices,
        isProReport = domain.isProReport,
        tally = domain.tally,
        season = domain.season,
        drillSummaries = domain.drillSummaries,
      )
  }
}

@JsonClass(generateAdapter = true)
data class MomentChoiceDto(
  val label: String,
  val attribute: String,
  val risk: String,
) {
  fun toDomain(): MomentChoice =
    MomentChoice(
      label = label,
      attribute = AttributeKey.fromJsonKey(attribute),
      risk = ChoiceRisk.valueOf(risk),
    )
}

@JsonClass(generateAdapter = true)
data class MatchMomentDto(
  val id: String,
  val group: String,
  val size: String,
  val situation: String,
  val choices: List<MomentChoiceDto>,
  val successText: String,
  val failureText: String,
) {
  fun toDomain(): MatchMoment =
    MatchMoment(
      id = id,
      group = MomentGroup.valueOf(group),
      size = MomentSize.valueOf(size),
      situation = situation,
      choices = choices.map { it.toDomain() },
      successText = successText,
      failureText = failureText,
    )
}

@JsonClass(generateAdapter = true)
data class TournamentCommentaryDto(
  val kickoff: String,
  val goalFor: String,
  val goalAgainst: String,
  val halfTime: String,
  val fullTime: String,
) {
  fun toDomain(): TournamentCommentary =
    TournamentCommentary(
      kickoff = kickoff,
      goalFor = goalFor,
      goalAgainst = goalAgainst,
      halfTime = halfTime,
      fullTime = fullTime,
    )
}

@JsonClass(generateAdapter = true)
data class TournamentCatalogDto(
  val names: List<String>,
  val commentary: TournamentCommentaryDto,
) {
  fun toDomain(): TournamentCatalog =
    TournamentCatalog(
      names = names,
      commentary = commentary.toDomain(),
    )
}

@JsonClass(generateAdapter = true)
data class JobDefinitionDto(
  val id: String,
  val name: String,
  val slots: Int,
  val monthlyPay: Long,
  val energyPerSlot: Int,
  val minSchool: Int = 0,
  val monthlyLeadershipGain: Double = 0.0,
) {
  fun toDomain(): JobDefinition =
    JobDefinition(
      id = id,
      name = name,
      slots = slots,
      monthlyPay = monthlyPay,
      energyPerSlot = energyPerSlot,
      minSchool = minSchool,
      monthlyLeadershipGain = monthlyLeadershipGain,
    )
}

@JsonClass(generateAdapter = true)
data class TournamentOfferDto(
  val id: String,
  val name: String,
  val totalDays: Int,
  val entryFee: Long,
) {
  fun toDomain(): TournamentOffer =
    TournamentOffer(
      id = id,
      name = name,
      totalDays = totalDays,
      entryFee = entryFee,
    )

  companion object {
    fun fromDomain(domain: TournamentOffer): TournamentOfferDto =
      TournamentOfferDto(
        id = domain.id,
        name = domain.name,
        totalDays = domain.totalDays,
        entryFee = domain.entryFee,
      )
  }
}

@JsonClass(generateAdapter = true)
data class TrophyEntryDto(
  val id: String,
  val kind: String,
  val tournamentName: String,
  val monthYear: String,
  val age: Int,
  val team: String,
  val averageRating: Double? = null,
) {
  fun toDomain(): TrophyEntry =
    TrophyEntry(
      id = id,
      kind = TrophyKind.valueOf(kind),
      tournamentName = tournamentName,
      monthYear = monthYear,
      age = age,
      team = team,
      averageRating = averageRating,
    )

  companion object {
    fun fromDomain(domain: TrophyEntry): TrophyEntryDto =
      TrophyEntryDto(
        id = domain.id,
        kind = domain.kind.name,
        tournamentName = domain.tournamentName,
        monthYear = domain.monthYear,
        age = domain.age,
        team = domain.team,
        averageRating = domain.averageRating,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveTournamentStateDto(
  val id: String,
  val name: String,
  val totalDays: Int,
  val currentDay: Int,
  val entryFee: Long,
  val paidByCoach: Boolean,
  val seed: Long,
  val matchRatings: List<Double> = emptyList(),
  val eliminated: Boolean = false,
  val wonTrophy: Boolean = false,
  val finished: Boolean = false,
  val lastDaySummary: String? = null,
  val teamName: String = "",
) {
  fun toDomain(): ActiveTournamentState =
    ActiveTournamentState(
      id = id,
      name = name,
      totalDays = totalDays,
      currentDay = currentDay,
      entryFee = entryFee,
      paidByCoach = paidByCoach,
      seed = seed,
      matchRatings = matchRatings,
      eliminated = eliminated,
      wonTrophy = wonTrophy,
      finished = finished,
      lastDaySummary = lastDaySummary,
      teamName = teamName,
    )

  companion object {
    fun fromDomain(domain: ActiveTournamentState): ActiveTournamentStateDto =
      ActiveTournamentStateDto(
        id = domain.id,
        name = domain.name,
        totalDays = domain.totalDays,
        currentDay = domain.currentDay,
        entryFee = domain.entryFee,
        paidByCoach = domain.paidByCoach,
        seed = domain.seed,
        matchRatings = domain.matchRatings,
        eliminated = domain.eliminated,
        wonTrophy = domain.wonTrophy,
        finished = domain.finished,
        lastDaySummary = domain.lastDaySummary,
        teamName = domain.teamName,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ScheduledMatchMomentDto(
  val momentId: String,
  val minute: Int,
  val isBig: Boolean,
  val isChained: Boolean = false,
) {
  fun toDomain(): ScheduledMatchMoment =
    ScheduledMatchMoment(momentId = momentId, minute = minute, isBig = isBig, isChained = isChained)

  companion object {
    fun fromDomain(domain: ScheduledMatchMoment): ScheduledMatchMomentDto =
      ScheduledMatchMomentDto(
        momentId = domain.momentId,
        minute = domain.minute,
        isBig = domain.isBig,
        isChained = domain.isChained,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ScheduledBgGoalDto(
  val minute: Int,
  val isFor: Boolean,
  val applied: Boolean = false,
  val scorerName: String? = null,
  val assisterName: String? = null,
) {
  fun toDomain(): ScheduledBgGoal =
    ScheduledBgGoal(
      minute = minute,
      isFor = isFor,
      applied = applied,
      scorerName = scorerName,
      assisterName = assisterName,
    )

  companion object {
    fun fromDomain(domain: ScheduledBgGoal): ScheduledBgGoalDto =
      ScheduledBgGoalDto(
        minute = domain.minute,
        isFor = domain.isFor,
        applied = domain.applied,
        scorerName = domain.scorerName,
        assisterName = domain.assisterName,
      )
  }
}

@JsonClass(generateAdapter = true)
data class MomentRatingEntryDto(
  val minute: Int,
  val situation: String,
  val choiceLabel: String,
  val succeeded: Boolean,
  val isBig: Boolean,
  val isChained: Boolean = false,
  val ratingDelta: Double,
  val action: String = "",
) {
  fun toDomain(): MomentRatingEntry =
    MomentRatingEntry(
      minute = minute,
      situation = situation,
      choiceLabel = choiceLabel,
      succeeded = succeeded,
      isBig = isBig,
      isChained = isChained,
      ratingDelta = ratingDelta,
      action = action,
    )

  companion object {
    fun fromDomain(domain: MomentRatingEntry): MomentRatingEntryDto =
      MomentRatingEntryDto(
        minute = domain.minute,
        situation = domain.situation,
        choiceLabel = domain.choiceLabel,
        succeeded = domain.succeeded,
        isBig = domain.isBig,
        isChained = domain.isChained,
        ratingDelta = domain.ratingDelta,
        action = domain.action,
      )
  }
}

@JsonClass(generateAdapter = true)
data class MatchLogEntryDto(
  val minute: Int,
  val text: String,
  val tone: Int = 0,
) {
  fun toDomain(): MatchLogEntry = MatchLogEntry(minute = minute, text = text, tone = tone)

  companion object {
    fun fromDomain(domain: MatchLogEntry): MatchLogEntryDto =
      MatchLogEntryDto(minute = domain.minute, text = domain.text, tone = domain.tone)
  }
}

@JsonClass(generateAdapter = true)
data class ActiveMatchStateDto(
  val matchId: String,
  val context: String,
  val title: String,
  val isFinal: Boolean,
  val dayMode: String? = null,
  val seed: Long,
  val positionGroup: String,
  val teamStrength: Int,
  val opponentStrength: Int,
  val energyBandAtStart: String,
  val schedule: List<ScheduledMatchMomentDto>,
  val currentIndex: Int,
  val teamGoals: Int,
  val oppGoals: Int,
  val halfTimeAnnounced: Boolean,
  val bgGoalsForAtHalf: Int,
  val bgGoalsAgainstAtHalf: Int,
  val bgGoalsForAtFull: Int,
  val bgGoalsAgainstAtFull: Int,
  val rating: Double,
  val commentaryLog: List<MatchLogEntryDto>,
  val attributeGains: Map<String, Double>,
  val finished: Boolean = false,
  val wonByShootout: Boolean? = null,
  val injuredDuringMatch: InjuryDto? = null,
  val majorLossDuringMatch: String? = null,
  val bigMomentSuccesses: Int = 0,
  val scenarioSuccessModifier: Int = 0,
  val phase: String = MatchPhase.PRE_MATCH.name,
  val displayMinute: Int = 0,
  val competitionName: String = "",
  val teamName: String = "Your XI",
  val opponentName: String = "Opponent XI",
  val isStarterRole: Boolean = true,
  val formAtStart: String = FormLevel.AVERAGE.name,
  val energyAtStart: Int = 100,
  val lastFeedMinute: Int = 0,
  val nextFeedInterval: Int = 7,
  val usedFeedLines: List<String> = emptyList(),
  val halfTimeChoice: String? = null,
  val extraEnergyCost: Int = 0,
  val shots: Int = 0,
  val passesAttempted: Int = 0,
  val passesCompleted: Int = 0,
  val expectedGoals: Double = 0.0,
  val expectedAssists: Double = 0.0,
  val goalsScored: Int = 0,
  val assists: Int = 0,
  val tacklesWon: Int = 0,
  val savesMade: Int = 0,
  val momentRatingDeltas: List<MomentRatingEntryDto> = emptyList(),
  val scheduledBgGoals: List<ScheduledBgGoalDto> = emptyList(),
  val teamScorers: List<String> = emptyList(),
  val teamAssisters: List<String> = emptyList(),
  val oppScorers: List<String> = emptyList(),
  val oppAssisters: List<String> = emptyList(),
  val squad: List<RivalPlayer> = emptyList(),
  val opponentSquad: List<RivalPlayer> = emptyList(),
  val tightlyMarked: Boolean = false,
  val ageGroupAtStart: String? = null,
  val rollingSubsAllowed: Boolean = false,
  val maxTeamSubs: Int = 5,
  val teamSubsUsed: Int = 0,
  val coachTrustAtStart: Int = 50,
  val bigMatchNext: Boolean = false,
  val baseEnergyCost: Int = 0,
  val onPitch: Boolean = true,
  val minutesPlayed: Int = 0,
  val hasBeenSubbedOff: Boolean = false,
  val lastSubCheckMinute: Int = 0,
  val subEvents: List<SubEvent> = emptyList(),
  val energyRefund: Int = 0,
  val teamAttack: Double = 0.0,
  val teamDefence: Double = 0.0,
  val oppAttack: Double = 0.0,
  val oppDefence: Double = 0.0,
  val teamPrimaryColorArgb: Long = 0xFF1D4ED8L,
  val teamSecondaryColorArgb: Long = 0xFFFFFFFFL,
  val oppPrimaryColorArgb: Long = 0xFFB91C1CL,
  val oppSecondaryColorArgb: Long = 0xFFFFFFFFL,
  val isHomeMatch: Boolean? = null,
  val teamFormationId: String = FormationStyle.F_433.id,
  val oppFormationId: String = FormationStyle.F_433.id,
  val teamFormMod: Double = 0.0,
  val oppFormMod: Double = 0.0,
  val teamTired: Boolean = false,
  val oppTired: Boolean = false,
  val oppDefQuality: Double = 12.0,
  val oppGkQuality: Double = 12.0,
  val teamDefQuality: Double = 12.0,
  val teamGkQuality: Double = 12.0,
  val keeperBaseline: Double = 12.0,
  val teamLineup: List<MatchLineupPlayer> = emptyList(),
  val oppLineup: List<MatchLineupPlayer> = emptyList(),
  val oppSubsUsed: Int = 0,
  val useLiveStrengthSimulation: Boolean = false,
  val teamXgCarry: Double = 0.0,
  val oppXgCarry: Double = 0.0,
) {
  fun toDomain(): ActiveMatchState =
    ActiveMatchState(
      matchId = matchId,
      context = MatchContextType.valueOf(context),
      title = title,
      isFinal = isFinal,
      dayMode = dayMode?.let { TournamentDayMode.valueOf(it) },
      seed = seed,
      positionGroup = MomentGroup.valueOf(positionGroup),
      teamStrength = teamStrength,
      opponentStrength = opponentStrength,
      energyBandAtStart = EnergyBand.valueOf(energyBandAtStart),
      schedule = schedule.map { it.toDomain() },
      currentIndex = currentIndex,
      teamGoals = teamGoals,
      oppGoals = oppGoals,
      halfTimeAnnounced = halfTimeAnnounced,
      bgGoalsForAtHalf = bgGoalsForAtHalf,
      bgGoalsAgainstAtHalf = bgGoalsAgainstAtHalf,
      bgGoalsForAtFull = bgGoalsForAtFull,
      bgGoalsAgainstAtFull = bgGoalsAgainstAtFull,
      rating = rating,
      commentaryLog = commentaryLog.map { it.toDomain() },
      attributeGains = attributeGains.entries.associate { (k, v) -> AttributeKey.valueOf(k) to v },
      finished = finished,
      wonByShootout = wonByShootout,
      injuredDuringMatch = injuredDuringMatch?.toDomain(),
      majorLossDuringMatch = majorLossDuringMatch?.let { AttributeKey.valueOf(it) },
      bigMomentSuccesses = bigMomentSuccesses,
      scenarioSuccessModifier = scenarioSuccessModifier,
      phase = MatchPhase.valueOf(phase),
      displayMinute = displayMinute,
      competitionName = competitionName.ifBlank { title },
      teamName = teamName,
      opponentName = opponentName,
      isStarterRole = isStarterRole,
      formAtStart = FormLevel.valueOf(formAtStart),
      energyAtStart = energyAtStart,
      lastFeedMinute = lastFeedMinute,
      nextFeedInterval = nextFeedInterval,
      usedFeedLines = usedFeedLines,
      halfTimeChoice = halfTimeChoice?.let { HalfTimeChoice.valueOf(it) },
      extraEnergyCost = extraEnergyCost,
      shots = shots,
      passesAttempted = passesAttempted,
      passesCompleted = passesCompleted,
      expectedGoals = expectedGoals,
      expectedAssists = expectedAssists,
      goalsScored = goalsScored,
      assists = assists,
      tacklesWon = tacklesWon,
      savesMade = savesMade,
      momentRatingDeltas = momentRatingDeltas.map { it.toDomain() },
      scheduledBgGoals = scheduledBgGoals.map { it.toDomain() },
      teamScorers = teamScorers,
      teamAssisters = teamAssisters,
      oppScorers = oppScorers,
      oppAssisters = oppAssisters,
      squad = squad,
      opponentSquad = opponentSquad,
      tightlyMarked = tightlyMarked,
      ageGroupAtStart = ageGroupAtStart?.let { runCatching { AgeGroup.valueOf(it) }.getOrNull() },
      rollingSubsAllowed = rollingSubsAllowed,
      maxTeamSubs = maxTeamSubs,
      teamSubsUsed = teamSubsUsed,
      coachTrustAtStart = coachTrustAtStart,
      bigMatchNext = bigMatchNext,
      baseEnergyCost = baseEnergyCost,
      onPitch = onPitch,
      minutesPlayed = minutesPlayed,
      hasBeenSubbedOff = hasBeenSubbedOff,
      lastSubCheckMinute = lastSubCheckMinute,
      subEvents = subEvents,
      energyRefund = energyRefund,
      teamAttack = teamAttack,
      teamDefence = teamDefence,
      oppAttack = oppAttack,
      oppDefence = oppDefence,
      teamPrimaryColorArgb = teamPrimaryColorArgb,
      teamSecondaryColorArgb = teamSecondaryColorArgb,
      oppPrimaryColorArgb = oppPrimaryColorArgb,
      oppSecondaryColorArgb = oppSecondaryColorArgb,
      isHomeMatch = isHomeMatch,
      teamFormationId = teamFormationId,
      oppFormationId = oppFormationId,
      teamFormMod = teamFormMod,
      oppFormMod = oppFormMod,
      teamTired = teamTired,
      oppTired = oppTired,
      oppDefQuality = oppDefQuality,
      oppGkQuality = oppGkQuality,
      teamDefQuality = teamDefQuality,
      teamGkQuality = teamGkQuality,
      keeperBaseline = keeperBaseline,
      teamLineup = teamLineup,
      oppLineup = oppLineup,
      oppSubsUsed = oppSubsUsed,
      useLiveStrengthSimulation = useLiveStrengthSimulation,
      teamXgCarry = teamXgCarry,
      oppXgCarry = oppXgCarry,
    )

  companion object {
    fun fromDomain(domain: ActiveMatchState): ActiveMatchStateDto =
      ActiveMatchStateDto(
        matchId = domain.matchId,
        context = domain.context.name,
        title = domain.title,
        isFinal = domain.isFinal,
        dayMode = domain.dayMode?.name,
        seed = domain.seed,
        positionGroup = domain.positionGroup.name,
        teamStrength = domain.teamStrength,
        opponentStrength = domain.opponentStrength,
        energyBandAtStart = domain.energyBandAtStart.name,
        schedule = domain.schedule.map { ScheduledMatchMomentDto.fromDomain(it) },
        currentIndex = domain.currentIndex,
        teamGoals = domain.teamGoals,
        oppGoals = domain.oppGoals,
        halfTimeAnnounced = domain.halfTimeAnnounced,
        bgGoalsForAtHalf = domain.bgGoalsForAtHalf,
        bgGoalsAgainstAtHalf = domain.bgGoalsAgainstAtHalf,
        bgGoalsForAtFull = domain.bgGoalsForAtFull,
        bgGoalsAgainstAtFull = domain.bgGoalsAgainstAtFull,
        rating = domain.rating,
        commentaryLog = domain.commentaryLog.map { MatchLogEntryDto.fromDomain(it) },
        attributeGains = domain.attributeGains.entries.associate { (k, v) -> k.name to v },
        finished = domain.finished,
        wonByShootout = domain.wonByShootout,
        injuredDuringMatch = domain.injuredDuringMatch?.let { InjuryDto.fromDomain(it) },
        majorLossDuringMatch = domain.majorLossDuringMatch?.name,
        bigMomentSuccesses = domain.bigMomentSuccesses,
        scenarioSuccessModifier = domain.scenarioSuccessModifier,
        phase = domain.phase.name,
        displayMinute = domain.displayMinute,
        competitionName = domain.competitionName,
        teamName = domain.teamName,
        opponentName = domain.opponentName,
        isStarterRole = domain.isStarterRole,
        formAtStart = domain.formAtStart.name,
        energyAtStart = domain.energyAtStart,
        lastFeedMinute = domain.lastFeedMinute,
        nextFeedInterval = domain.nextFeedInterval,
        usedFeedLines = domain.usedFeedLines,
        halfTimeChoice = domain.halfTimeChoice?.name,
        extraEnergyCost = domain.extraEnergyCost,
        shots = domain.shots,
        passesAttempted = domain.passesAttempted,
        passesCompleted = domain.passesCompleted,
        expectedGoals = domain.expectedGoals,
        expectedAssists = domain.expectedAssists,
        goalsScored = domain.goalsScored,
        assists = domain.assists,
        tacklesWon = domain.tacklesWon,
        savesMade = domain.savesMade,
        momentRatingDeltas = domain.momentRatingDeltas.map { MomentRatingEntryDto.fromDomain(it) },
        scheduledBgGoals = domain.scheduledBgGoals.map { ScheduledBgGoalDto.fromDomain(it) },
        teamScorers = domain.teamScorers,
        teamAssisters = domain.teamAssisters,
        oppScorers = domain.oppScorers,
        oppAssisters = domain.oppAssisters,
        squad = domain.squad,
        opponentSquad = domain.opponentSquad,
        tightlyMarked = domain.tightlyMarked,
        ageGroupAtStart = domain.ageGroupAtStart?.name,
        rollingSubsAllowed = domain.rollingSubsAllowed,
        maxTeamSubs = domain.maxTeamSubs,
        teamSubsUsed = domain.teamSubsUsed,
        coachTrustAtStart = domain.coachTrustAtStart,
        bigMatchNext = domain.bigMatchNext,
        baseEnergyCost = domain.baseEnergyCost,
        onPitch = domain.onPitch,
        minutesPlayed = domain.minutesPlayed,
        hasBeenSubbedOff = domain.hasBeenSubbedOff,
        lastSubCheckMinute = domain.lastSubCheckMinute,
        subEvents = domain.subEvents,
        energyRefund = domain.energyRefund,
        teamAttack = domain.teamAttack,
        teamDefence = domain.teamDefence,
        oppAttack = domain.oppAttack,
        oppDefence = domain.oppDefence,
        teamPrimaryColorArgb = domain.teamPrimaryColorArgb,
        teamSecondaryColorArgb = domain.teamSecondaryColorArgb,
        oppPrimaryColorArgb = domain.oppPrimaryColorArgb,
        oppSecondaryColorArgb = domain.oppSecondaryColorArgb,
        isHomeMatch = domain.isHomeMatch,
        teamFormationId = domain.teamFormationId,
        oppFormationId = domain.oppFormationId,
        teamFormMod = domain.teamFormMod,
        oppFormMod = domain.oppFormMod,
        teamTired = domain.teamTired,
        oppTired = domain.oppTired,
        oppDefQuality = domain.oppDefQuality,
        oppGkQuality = domain.oppGkQuality,
        teamDefQuality = domain.teamDefQuality,
        teamGkQuality = domain.teamGkQuality,
        keeperBaseline = domain.keeperBaseline,
        teamLineup = domain.teamLineup,
        oppLineup = domain.oppLineup,
        oppSubsUsed = domain.oppSubsUsed,
        useLiveStrengthSimulation = domain.useLiveStrengthSimulation,
        teamXgCarry = domain.teamXgCarry,
        oppXgCarry = domain.oppXgCarry,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveChallengeStateDto(
  val challengeId: String,
  val attribute: String,
  val attributeValue: Int,
  val successChancePercent: Int,
  val succeeded: Boolean,
  val progressGain: Double,
  val reputationGain: Int,
  val energyCost: Int,
  val injuryTriggered: InjuryDto? = null,
  val majorLossAttribute: String? = null,
) {
  fun toDomain(): ActiveChallengeState =
    ActiveChallengeState(
      challengeId = challengeId,
      attribute = AttributeKey.valueOf(attribute),
      attributeValue = attributeValue,
      successChancePercent = successChancePercent,
      succeeded = succeeded,
      progressGain = progressGain,
      reputationGain = reputationGain,
      energyCost = energyCost,
      injuryTriggered = injuryTriggered?.toDomain(),
      majorLossAttribute = majorLossAttribute?.let { AttributeKey.valueOf(it) },
    )

  companion object {
    fun fromDomain(domain: ActiveChallengeState): ActiveChallengeStateDto =
      ActiveChallengeStateDto(
        challengeId = domain.challengeId,
        attribute = domain.attribute.name,
        attributeValue = domain.attributeValue,
        successChancePercent = domain.successChancePercent,
        succeeded = domain.succeeded,
        progressGain = domain.progressGain,
        reputationGain = domain.reputationGain,
        energyCost = domain.energyCost,
        injuryTriggered = domain.injuryTriggered?.let { InjuryDto.fromDomain(it) },
        majorLossAttribute = domain.majorLossAttribute?.name,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveMonthRunDto(
  val startDate: String,
  val monthLabel: String,
  val orderedSlots: List<PlanSlotDto> = emptyList(),
  val nextSlotIndex: Int = 0,
  val startEnergyAfterRecovery: Int,
  val executedTrainingSlots: Map<String, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<InjuryDto> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: String? = null,
  val startAttributesSnapshot: Map<String, Int> = emptyMap(),
  val reputationDelta: Int = 0,
  val matchesPlayed: Int = 0,
  val challengesPlayed: Int = 0,
  val seed: Long = 0L,
  val stepCounter: Int = 0,
  val pendingChallenge: ActiveChallengeStateDto? = null,
  val pendingMatch: ActiveMatchStateDto? = null,
  val schoolBefore: Int = 70,
  val happinessBefore: Int = 70,
  val moneyBefore: Long = 0L,
  val leagueMatchesRemaining: Int = 0,
  val leagueMatchesAttempted: Int = 0,
  val leagueMatchesPlayed: Int = 0,
  val leagueMatchSummaries: List<String> = emptyList(),
  val monthBigSuccesses: Int = 0,
  val monthFriendsSlots: Int = 0,
  val skippedTrainingAllRest: Boolean = false,
  val scoutEventsThisMonth: List<String> = emptyList(),
  val trophyWonThisMonth: Boolean = false,
  val bestRatingThisMonth: Double = 0.0,
  val effortPassiveApplied: Boolean = false,
  val streetMatchesRemaining: Int = 0,
  val challengesRemaining: Int = 0,
) {
  fun toDomain(): ActiveMonthRun =
    ActiveMonthRun(
      startDate = startDate,
      monthLabel = monthLabel,
      orderedSlots = orderedSlots.map { it.toDomain() },
      nextSlotIndex = nextSlotIndex,
      startEnergyAfterRecovery = startEnergyAfterRecovery,
      executedTrainingSlots =
        executedTrainingSlots.entries.associate { (k, v) -> AttributeGroup.valueOf(k) to v },
      hadAnyInjuredDays = hadAnyInjuredDays,
      newInjuries = newInjuries.map { it.toDomain() },
      recoveredInjuryNames = recoveredInjuryNames,
      majorInjuryLossAttribute = majorInjuryLossAttribute?.let { AttributeKey.valueOf(it) },
      startAttributesSnapshot =
        startAttributesSnapshot.entries.associate { (k, v) -> AttributeKey.valueOf(k) to v },
      reputationDelta = reputationDelta,
      matchesPlayed = matchesPlayed,
      challengesPlayed = challengesPlayed,
      seed = seed,
      stepCounter = stepCounter,
      pendingChallenge = pendingChallenge?.toDomain(),
      pendingMatch = pendingMatch?.toDomain(),
      schoolBefore = schoolBefore,
      happinessBefore = happinessBefore,
      moneyBefore = moneyBefore,
      leagueMatchesRemaining = leagueMatchesRemaining,
      leagueMatchesAttempted = leagueMatchesAttempted,
      leagueMatchesPlayed = leagueMatchesPlayed,
      leagueMatchSummaries = leagueMatchSummaries,
      monthBigSuccesses = monthBigSuccesses,
      monthFriendsSlots = monthFriendsSlots,
      skippedTrainingAllRest = skippedTrainingAllRest,
      scoutEventsThisMonth = scoutEventsThisMonth,
      trophyWonThisMonth = trophyWonThisMonth,
      bestRatingThisMonth = bestRatingThisMonth,
      effortPassiveApplied = effortPassiveApplied,
      streetMatchesRemaining = streetMatchesRemaining,
      challengesRemaining = challengesRemaining,
    )

  companion object {
    fun fromDomain(domain: ActiveMonthRun): ActiveMonthRunDto =
      ActiveMonthRunDto(
        startDate = domain.startDate,
        monthLabel = domain.monthLabel,
        orderedSlots = domain.orderedSlots.map { PlanSlotDto.fromDomain(it) },
        nextSlotIndex = domain.nextSlotIndex,
        startEnergyAfterRecovery = domain.startEnergyAfterRecovery,
        executedTrainingSlots =
          domain.executedTrainingSlots.entries.associate { (k, v) -> k.name to v },
        hadAnyInjuredDays = domain.hadAnyInjuredDays,
        newInjuries = domain.newInjuries.map { InjuryDto.fromDomain(it) },
        recoveredInjuryNames = domain.recoveredInjuryNames,
        majorInjuryLossAttribute = domain.majorInjuryLossAttribute?.name,
        startAttributesSnapshot =
          domain.startAttributesSnapshot.entries.associate { (k, v) -> k.name to v },
        reputationDelta = domain.reputationDelta,
        matchesPlayed = domain.matchesPlayed,
        challengesPlayed = domain.challengesPlayed,
        seed = domain.seed,
        stepCounter = domain.stepCounter,
        pendingChallenge = domain.pendingChallenge?.let { ActiveChallengeStateDto.fromDomain(it) },
        pendingMatch = domain.pendingMatch?.let { ActiveMatchStateDto.fromDomain(it) },
        schoolBefore = domain.schoolBefore,
        happinessBefore = domain.happinessBefore,
        moneyBefore = domain.moneyBefore,
        leagueMatchesRemaining = domain.leagueMatchesRemaining,
        leagueMatchesAttempted = domain.leagueMatchesAttempted,
        leagueMatchesPlayed = domain.leagueMatchesPlayed,
        leagueMatchSummaries = domain.leagueMatchSummaries,
        monthBigSuccesses = domain.monthBigSuccesses,
        monthFriendsSlots = domain.monthFriendsSlots,
        skippedTrainingAllRest = domain.skippedTrainingAllRest,
        scoutEventsThisMonth = domain.scoutEventsThisMonth,
        trophyWonThisMonth = domain.trophyWonThisMonth,
        bestRatingThisMonth = domain.bestRatingThisMonth,
        effortPassiveApplied = domain.effortPassiveApplied,
        streetMatchesRemaining = domain.streetMatchesRemaining,
        challengesRemaining = domain.challengesRemaining,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ClubDefinitionDto(
  val id: String,
  val name: String,
  val nationId: String,
  val tier: String,
  val localCity: String? = null,
  val midGroup: Int? = null,
  val levelOffset: Double? = null,
  val legacy: Boolean = false,
) {
  fun toDomain(): ClubDefinition =
    ClubDefinition(
      id = id,
      name = name,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      localCity = localCity,
      midGroup = midGroup,
      levelOffset = levelOffset,
      legacy = legacy,
    )

  companion object {
    fun fromDomain(domain: ClubDefinition): ClubDefinitionDto =
      ClubDefinitionDto(
        id = domain.id,
        name = domain.name,
        nationId = domain.nationId,
        tier = domain.tier.name,
        localCity = domain.localCity,
        midGroup = domain.midGroup,
        levelOffset = domain.levelOffset,
        legacy = domain.legacy,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ClubWheelOptionDto(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val weight: Int,
  val isLocal: Boolean,
  val startAngleDeg: Float,
  val sweepAngleDeg: Float,
) {
  fun toDomain(): ClubWheelOption =
    ClubWheelOption(
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      weight = weight,
      isLocal = isLocal,
      startAngleDeg = startAngleDeg,
      sweepAngleDeg = sweepAngleDeg,
    )

  companion object {
    fun fromDomain(domain: ClubWheelOption): ClubWheelOptionDto =
      ClubWheelOptionDto(
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        weight = domain.weight,
        isLocal = domain.isLocal,
        startAngleDeg = domain.startAngleDeg,
        sweepAngleDeg = domain.sweepAngleDeg,
      )
  }
}

@JsonClass(generateAdapter = true)
data class TrialOpportunityDto(
  val id: String,
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val monthDate: String,
  val expiresDate: String,
  val cost: Long,
  val ageGroup: String,
  val isInvite: Boolean,
  val isForeign: Boolean,
) {
  fun toDomain(): TrialOpportunity =
    TrialOpportunity(
      id = id,
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      monthDate = monthDate,
      expiresDate = expiresDate,
      cost = cost,
      ageGroup = AgeGroup.valueOf(ageGroup),
      isInvite = isInvite,
      isForeign = isForeign,
    )

  companion object {
    fun fromDomain(domain: TrialOpportunity): TrialOpportunityDto =
      TrialOpportunityDto(
        id = domain.id,
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        monthDate = domain.monthDate,
        expiresDate = domain.expiresDate,
        cost = domain.cost,
        ageGroup = domain.ageGroup.name,
        isInvite = domain.isInvite,
        isForeign = domain.isForeign,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ClubOfferDto(
  val id: String,
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val isProContract: Boolean,
  val monthlyWage: Long = 0L,
  val askedForMore: Boolean = false,
  val isPromiseHonoured: Boolean = false,
  val offeredDate: String = "2027-01-01",
) {
  fun toDomain(): ClubOffer =
    ClubOffer(
      id = id,
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      isProContract = isProContract,
      monthlyWage = monthlyWage,
      askedForMore = askedForMore,
      isPromiseHonoured = isPromiseHonoured,
      offeredDate = offeredDate,
    )

  companion object {
    fun fromDomain(domain: ClubOffer): ClubOfferDto =
      ClubOfferDto(
        id = domain.id,
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        isProContract = domain.isProContract,
        monthlyWage = domain.monthlyWage,
        askedForMore = domain.askedForMore,
        isPromiseHonoured = domain.isPromiseHonoured,
        offeredDate = domain.offeredDate,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ForeignWatchEntryDto(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val addedAtAge: Int,
) {
  fun toDomain(): ForeignWatchEntry =
    ForeignWatchEntry(
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      addedAtAge = addedAtAge,
    )

  companion object {
    fun fromDomain(domain: ForeignWatchEntry): ForeignWatchEntryDto =
      ForeignWatchEntryDto(
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        addedAtAge = domain.addedAtAge,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveTrialStateDto(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val ageGroup: String,
  val currentDay: Int = 1,
  val dayRatings: List<Double> = emptyList(),
  val seed: Long,
  val pendingMatch: ActiveMatchStateDto? = null,
  val pendingChallenge: ActiveChallengeStateDto? = null,
  val finished: Boolean = false,
  val accepted: Boolean = false,
  val rejectionReason: String? = null,
  val lastDaySummary: String? = null,
) {
  fun toDomain(): ActiveTrialState =
    ActiveTrialState(
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      ageGroup = AgeGroup.valueOf(ageGroup),
      currentDay = currentDay,
      dayRatings = dayRatings,
      seed = seed,
      pendingMatch = pendingMatch?.toDomain(),
      pendingChallenge = pendingChallenge?.toDomain(),
      finished = finished,
      accepted = accepted,
      rejectionReason = rejectionReason,
      lastDaySummary = lastDaySummary,
    )

  companion object {
    fun fromDomain(domain: ActiveTrialState): ActiveTrialStateDto =
      ActiveTrialStateDto(
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        ageGroup = domain.ageGroup.name,
        currentDay = domain.currentDay,
        dayRatings = domain.dayRatings,
        seed = domain.seed,
        pendingMatch = domain.pendingMatch?.let { ActiveMatchStateDto.fromDomain(it) },
        pendingChallenge = domain.pendingChallenge?.let { ActiveChallengeStateDto.fromDomain(it) },
        finished = domain.finished,
        accepted = domain.accepted,
        rejectionReason = domain.rejectionReason,
        lastDaySummary = domain.lastDaySummary,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ContractSummaryDto(
  val clubId: String,
  val clubName: String,
  val nationId: String,
  val tier: String,
  val monthlyWage: Long,
  val signedAge: Int,
  val signedDate: String,
  val totalMatchesPlayed: Int,
  val totalTrophiesWon: Int,
  val bestRating: Double,
  val reputation: Int,
  val finalSchool: Int,
  val finalHappiness: Int,
) {
  fun toDomain(): ContractSummary =
    ContractSummary(
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = ClubTier.valueOf(tier),
      monthlyWage = monthlyWage,
      signedAge = signedAge,
      signedDate = signedDate,
      totalMatchesPlayed = totalMatchesPlayed,
      totalTrophiesWon = totalTrophiesWon,
      bestRating = bestRating,
      reputation = reputation,
      finalSchool = finalSchool,
      finalHappiness = finalHappiness,
    )

  companion object {
    fun fromDomain(domain: ContractSummary): ContractSummaryDto =
      ContractSummaryDto(
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier.name,
        monthlyWage = domain.monthlyWage,
        signedAge = domain.signedAge,
        signedDate = domain.signedDate,
        totalMatchesPlayed = domain.totalMatchesPlayed,
        totalTrophiesWon = domain.totalTrophiesWon,
        bestRating = domain.bestRating,
        reputation = domain.reputation,
        finalSchool = domain.finalSchool,
        finalHappiness = domain.finalHappiness,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ScenarioOutcomeDto(
  val percent: Int,
  val effects: List<String>,
) {
  fun toDomain(): ScenarioOutcome =
    ScenarioOutcome(
      percent = percent,
      effects = effects.map { ScenarioEffect.parse(it) },
    )
}

@JsonClass(generateAdapter = true)
data class ScenarioChoiceDto(
  val label: String,
  val outcomes: List<ScenarioOutcomeDto>,
) {
  fun toDomain(): ScenarioChoice =
    ScenarioChoice(
      label = label,
      outcomes = outcomes.map { it.toDomain() },
    )
}

@JsonClass(generateAdapter = true)
data class ScenarioDefinitionDto(
  val id: String,
  val condition: String,
  val situation: String,
  val isFollowUp: Boolean = false,
  val choices: List<ScenarioChoiceDto>,
) {
  fun toDomain(): ScenarioDefinition =
    ScenarioDefinition(
      id = id,
      condition = ScenarioCondition.valueOf(condition),
      situation = situation,
      isFollowUp = isFollowUp,
      choices = choices.map { it.toDomain() },
    )
}

@JsonClass(generateAdapter = true)
data class QueuedFollowUpDto(
  val scenarioId: String,
  val dueDate: String,
) {
  fun toDomain(): QueuedFollowUp =
    QueuedFollowUp(scenarioId = scenarioId, dueDate = dueDate)

  companion object {
    fun fromDomain(domain: QueuedFollowUp): QueuedFollowUpDto =
      QueuedFollowUpDto(scenarioId = domain.scenarioId, dueDate = domain.dueDate)
  }
}

@JsonClass(generateAdapter = true)
data class ActiveScenarioStateDto(
  val scenarioId: String,
  val seed: Long,
  val chosenChoiceIndex: Int? = null,
  val chosenOutcomeIndex: Int? = null,
  val resultSummary: String? = null,
) {
  fun toDomain(): ActiveScenarioState =
    ActiveScenarioState(
      scenarioId = scenarioId,
      seed = seed,
      chosenChoiceIndex = chosenChoiceIndex,
      chosenOutcomeIndex = chosenOutcomeIndex,
      resultSummary = resultSummary,
    )

  companion object {
    fun fromDomain(domain: ActiveScenarioState): ActiveScenarioStateDto =
      ActiveScenarioStateDto(
        scenarioId = domain.scenarioId,
        seed = domain.seed,
        chosenChoiceIndex = domain.chosenChoiceIndex,
        chosenOutcomeIndex = domain.chosenOutcomeIndex,
        resultSummary = domain.resultSummary,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ProMessageDto(
  val id: String,
  val title: String,
  val body: String,
  val type: String,
  val dateLabel: String,
  val unread: Boolean = true,
  val clubId: String? = null,
  val clubName: String? = null,
  val nationId: String? = null,
  val tier: String? = null,
  val midGroup: Int? = null,
  val monthlyWage: Long = 0L,
  val contractYears: Int = 0,
  val expiresAtWindowClose: Boolean = false,
  val actionSeed: Long = 0L,
) {
  fun toDomain(): ProMessage =
    ProMessage(
      id = id,
      title = title,
      body = body,
      type = ProMessageType.valueOf(type),
      dateLabel = dateLabel,
      unread = unread,
      clubId = clubId,
      clubName = clubName,
      nationId = nationId,
      tier = tier?.let { ClubTier.valueOf(it) },
      midGroup = midGroup,
      monthlyWage = monthlyWage,
      contractYears = contractYears,
      expiresAtWindowClose = expiresAtWindowClose,
      actionSeed = actionSeed,
    )

  companion object {
    fun fromDomain(domain: ProMessage): ProMessageDto =
      ProMessageDto(
        id = domain.id,
        title = domain.title,
        body = domain.body,
        type = domain.type.name,
        dateLabel = domain.dateLabel,
        unread = domain.unread,
        clubId = domain.clubId,
        clubName = domain.clubName,
        nationId = domain.nationId,
        tier = domain.tier?.name,
        midGroup = domain.midGroup,
        monthlyWage = domain.monthlyWage,
        contractYears = domain.contractYears,
        expiresAtWindowClose = domain.expiresAtWindowClose,
        actionSeed = domain.actionSeed,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ActiveProWeekRunDto(
  val startDate: String,
  val weekNumber: Int,
  val periodLabel: String,
  val isOffSeason: Boolean,
  val orderedSlots: List<PlanSlotDto> = emptyList(),
  val nextSlotIndex: Int = 0,
  val startEnergyAfterRecovery: Int,
  val executedTrainingSlots: Map<String, Int> = emptyMap(),
  val hadAnyInjuredDays: Boolean = false,
  val newInjuries: List<InjuryDto> = emptyList(),
  val recoveredInjuryNames: List<String> = emptyList(),
  val majorInjuryLossAttribute: String? = null,
  val startAttributesSnapshot: Map<String, Int> = emptyMap(),
  val seed: Long = 0L,
  val stepCounter: Int = 0,
  val pendingChallenge: ActiveChallengeStateDto? = null,
  val pendingMatch: ActiveMatchStateDto? = null,
  val leagueMatchEvaluated: Boolean = false,
  val leagueMatchPlayed: Boolean = false,
  val didStartMatch: Boolean = false,
  val wasFitForSelection: Boolean = false,
  val matchSummaryLine: String? = null,
  val monthFriendsSlots: Int = 0,
  val monthBigSuccesses: Int = 0,
  val reputationDelta: Int = 0,
  val challengesPlayed: Int = 0,
  val effortWeeklyApplied: Boolean = false,
  val challengesRemaining: Int = 0,
) {
  fun toDomain(): ActiveProWeekRun =
    ActiveProWeekRun(
      startDate = startDate,
      weekNumber = weekNumber,
      periodLabel = periodLabel,
      isOffSeason = isOffSeason,
      orderedSlots = orderedSlots.map { it.toDomain() },
      nextSlotIndex = nextSlotIndex,
      startEnergyAfterRecovery = startEnergyAfterRecovery,
      executedTrainingSlots =
        executedTrainingSlots.entries.associate { (k, v) -> AttributeGroup.valueOf(k) to v },
      hadAnyInjuredDays = hadAnyInjuredDays,
      newInjuries = newInjuries.map { it.toDomain() },
      recoveredInjuryNames = recoveredInjuryNames,
      majorInjuryLossAttribute = majorInjuryLossAttribute?.let { AttributeKey.valueOf(it) },
      startAttributesSnapshot =
        startAttributesSnapshot.entries.associate { (k, v) -> AttributeKey.valueOf(k) to v },
      seed = seed,
      stepCounter = stepCounter,
      pendingChallenge = pendingChallenge?.toDomain(),
      pendingMatch = pendingMatch?.toDomain(),
      leagueMatchEvaluated = leagueMatchEvaluated,
      leagueMatchPlayed = leagueMatchPlayed,
      didStartMatch = didStartMatch,
      wasFitForSelection = wasFitForSelection,
      matchSummaryLine = matchSummaryLine,
      monthFriendsSlots = monthFriendsSlots,
      monthBigSuccesses = monthBigSuccesses,
      reputationDelta = reputationDelta,
      challengesPlayed = challengesPlayed,
      effortWeeklyApplied = effortWeeklyApplied,
      challengesRemaining = challengesRemaining,
    )

  companion object {
    fun fromDomain(domain: ActiveProWeekRun): ActiveProWeekRunDto =
      ActiveProWeekRunDto(
        startDate = domain.startDate,
        weekNumber = domain.weekNumber,
        periodLabel = domain.periodLabel,
        isOffSeason = domain.isOffSeason,
        orderedSlots = domain.orderedSlots.map { PlanSlotDto.fromDomain(it) },
        nextSlotIndex = domain.nextSlotIndex,
        startEnergyAfterRecovery = domain.startEnergyAfterRecovery,
        executedTrainingSlots =
          domain.executedTrainingSlots.entries.associate { (k, v) -> k.name to v },
        hadAnyInjuredDays = domain.hadAnyInjuredDays,
        newInjuries = domain.newInjuries.map { InjuryDto.fromDomain(it) },
        recoveredInjuryNames = domain.recoveredInjuryNames,
        majorInjuryLossAttribute = domain.majorInjuryLossAttribute?.name,
        startAttributesSnapshot =
          domain.startAttributesSnapshot.entries.associate { (k, v) -> k.name to v },
        seed = domain.seed,
        stepCounter = domain.stepCounter,
        pendingChallenge = domain.pendingChallenge?.let { ActiveChallengeStateDto.fromDomain(it) },
        pendingMatch = domain.pendingMatch?.let { ActiveMatchStateDto.fromDomain(it) },
        leagueMatchEvaluated = domain.leagueMatchEvaluated,
        leagueMatchPlayed = domain.leagueMatchPlayed,
        didStartMatch = domain.didStartMatch,
        wasFitForSelection = domain.wasFitForSelection,
        matchSummaryLine = domain.matchSummaryLine,
        monthFriendsSlots = domain.monthFriendsSlots,
        monthBigSuccesses = domain.monthBigSuccesses,
        reputationDelta = domain.reputationDelta,
        challengesPlayed = domain.challengesPlayed,
        effortWeeklyApplied = domain.effortWeeklyApplied,
        challengesRemaining = domain.challengesRemaining,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ProCareerStateDto(
  val activeClubId: String? = null,
  val parentClubId: String? = null,
  val loanEndMonth: Int? = null,
  val parentCoachTrust: Int = 50,
  val monthlyWage: Long = 0L,
  val contractEndYear: Int,
  val role: String = ProRole.YOUTH.name,
  val currentWeek: Int = 1,
  val introCompleted: Boolean = false,
  val careerCompletedAt23: Boolean = false,
  val weeklySlots: List<PlanSlotDto> = List(PRO_WEEKLY_SLOT_COUNT) { PlanSlotDto.fromDomain(PlanSlot.REST) },
  val groupIntensities: Map<String, String> = emptyMap(),
  val specialisedGroup: String? = null,
  val neglectWeekStreaks: Map<String, Int> = emptyMap(),
  val fitWeekStarts: List<Boolean> = emptyList(),
  val loanMatchRatings: List<Double> = emptyList(),
  val teenFirstTeamRatings: List<Double> = emptyList(),
  val rivalInjuryWeeksLeft: Int = 0,
  val trustLostToInjury: Int = 0,
  val refusingToPlay: Boolean = false,
  val transferRequested: Boolean = false,
  val loanRequestedThisWindow: Boolean = false,
  val frozenOutNotified: Boolean = false,
  val offSeasonCoachRolledYear: Int? = null,
  val windowOffersGeneratedForDate: String? = null,
  val freeAgentOffersGeneratedForDate: String? = null,
  val renewalOfferedForContractEndYear: Int? = null,
  val lastMatchMonthCount: Int = 0,
  val messages: List<ProMessageDto> = emptyList(),
  val clubsPlayedFor: List<String> = emptyList(),
  val rolesHeld: List<String> = listOf(ProRole.YOUTH.name),
  val highestTierReached: String? = null,
  val highestLevelReached: Int = 0,
  val proMatchesPlayed: Int = 0,
  val proStarts: Int = 0,
  val proGoals: Int = 0,
  val proAssists: Int = 0,
  val happinessFractionCarry: Double = 0.0,
  val activeWeekRun: ActiveProWeekRunDto? = null,
) {
  fun toDomain(): ProCareerState =
    ProCareerState(
      activeClubId = activeClubId,
      parentClubId = parentClubId,
      loanEndMonth = loanEndMonth,
      parentCoachTrust = parentCoachTrust,
      monthlyWage = monthlyWage,
      contractEndYear = contractEndYear,
      role = ProRole.valueOf(role),
      currentWeek = currentWeek,
      introCompleted = introCompleted,
      careerCompletedAt23 = careerCompletedAt23,
      weeklySlots = weeklySlots.map { it.toDomain() },
      groupIntensities =
        AttributeGroup.entries.associateWith { group ->
          groupIntensities[group.name]?.let { TrainingIntensity.valueOf(it) } ?: TrainingIntensity.NORMAL
        },
      specialisedGroup = specialisedGroup?.let { AttributeGroup.valueOf(it) },
      neglectWeekStreaks =
        neglectWeekStreaks.entries.associate { (k, v) -> AttributeGroup.valueOf(k) to v },
      fitWeekStarts = fitWeekStarts,
      loanMatchRatings = loanMatchRatings,
      teenFirstTeamRatings = teenFirstTeamRatings,
      rivalInjuryWeeksLeft = rivalInjuryWeeksLeft,
      trustLostToInjury = trustLostToInjury,
      refusingToPlay = refusingToPlay,
      transferRequested = transferRequested,
      loanRequestedThisWindow = loanRequestedThisWindow,
      frozenOutNotified = frozenOutNotified,
      offSeasonCoachRolledYear = offSeasonCoachRolledYear,
      windowOffersGeneratedForDate = windowOffersGeneratedForDate,
      freeAgentOffersGeneratedForDate = freeAgentOffersGeneratedForDate,
      renewalOfferedForContractEndYear = renewalOfferedForContractEndYear,
      lastMatchMonthCount = lastMatchMonthCount,
      messages = messages.map { it.toDomain() },
      clubsPlayedFor = clubsPlayedFor,
      rolesHeld = rolesHeld.map { ProRole.valueOf(it) },
      highestTierReached = highestTierReached?.let { ClubTier.valueOf(it) },
      highestLevelReached = highestLevelReached,
      proMatchesPlayed = proMatchesPlayed,
      proStarts = proStarts,
      proGoals = proGoals,
      proAssists = proAssists,
      happinessFractionCarry = happinessFractionCarry,
      activeWeekRun = activeWeekRun?.toDomain(),
    )

  companion object {
    fun fromDomain(domain: ProCareerState): ProCareerStateDto =
      ProCareerStateDto(
        activeClubId = domain.activeClubId,
        parentClubId = domain.parentClubId,
        loanEndMonth = domain.loanEndMonth,
        parentCoachTrust = domain.parentCoachTrust,
        monthlyWage = domain.monthlyWage,
        contractEndYear = domain.contractEndYear,
        role = domain.role.name,
        currentWeek = domain.currentWeek,
        introCompleted = domain.introCompleted,
        careerCompletedAt23 = domain.careerCompletedAt23,
        weeklySlots = domain.weeklySlots.map { PlanSlotDto.fromDomain(it) },
        groupIntensities = domain.groupIntensities.entries.associate { (k, v) -> k.name to v.name },
        specialisedGroup = domain.specialisedGroup?.name,
        neglectWeekStreaks = domain.neglectWeekStreaks.entries.associate { (k, v) -> k.name to v },
        fitWeekStarts = domain.fitWeekStarts,
        loanMatchRatings = domain.loanMatchRatings,
        teenFirstTeamRatings = domain.teenFirstTeamRatings,
        rivalInjuryWeeksLeft = domain.rivalInjuryWeeksLeft,
        trustLostToInjury = domain.trustLostToInjury,
        refusingToPlay = domain.refusingToPlay,
        transferRequested = domain.transferRequested,
        loanRequestedThisWindow = domain.loanRequestedThisWindow,
        frozenOutNotified = domain.frozenOutNotified,
        offSeasonCoachRolledYear = domain.offSeasonCoachRolledYear,
        windowOffersGeneratedForDate = domain.windowOffersGeneratedForDate,
        freeAgentOffersGeneratedForDate = domain.freeAgentOffersGeneratedForDate,
        renewalOfferedForContractEndYear = domain.renewalOfferedForContractEndYear,
        lastMatchMonthCount = domain.lastMatchMonthCount,
        messages = domain.messages.map { ProMessageDto.fromDomain(it) },
        clubsPlayedFor = domain.clubsPlayedFor,
        rolesHeld = domain.rolesHeld.map { it.name },
        highestTierReached = domain.highestTierReached?.name,
        highestLevelReached = domain.highestLevelReached,
        proMatchesPlayed = domain.proMatchesPlayed,
        proStarts = domain.proStarts,
        proGoals = domain.proGoals,
        proAssists = domain.proAssists,
        happinessFractionCarry = domain.happinessFractionCarry,
        activeWeekRun = domain.activeWeekRun?.let { ActiveProWeekRunDto.fromDomain(it) },
      )
  }
}

@JsonClass(generateAdapter = true)
data class DrillSlotStateDto(
  val drillType: String? = null,
  val level: Int = 1,
  val grade: String? = null,
  val hits: Int? = null,
  val totalShots: Int? = null,
) {
  fun toDomain(): DrillSlotState =
    DrillSlotState(
      drillType = drillType?.let { runCatching { StrikerDrillType.valueOf(it) }.getOrNull() },
      level = level.coerceIn(1, com.example.domain.model.DRILL_MAX_LEVEL),
      grade = grade?.let { runCatching { DrillGrade.valueOf(it) }.getOrNull() },
      hits = hits,
      totalShots = totalShots,
    )

  companion object {
    fun fromDomain(domain: DrillSlotState): DrillSlotStateDto =
      DrillSlotStateDto(
        drillType = domain.drillType?.name,
        level = domain.level,
        grade = domain.grade?.name,
        hits = domain.hits,
        totalShots = domain.totalShots,
      )
  }
}

@JsonClass(generateAdapter = true)
data class DrillProgressStateDto(
  val unlockedLevels: Map<String, Int> = emptyMap(),
  val monthlySlots: List<DrillSlotStateDto> = emptyList(),
) {
  fun toDomain(): DrillProgressState {
    val parsedUnlocked = mutableMapOf<StrikerDrillType, Int>()
    unlockedLevels.forEach { (k, v) ->
      val type = runCatching { StrikerDrillType.valueOf(k) }.getOrNull()
      if (type != null) parsedUnlocked[type] = v.coerceIn(1, com.example.domain.model.DRILL_MAX_LEVEL)
    }
    return DrillProgressState(
      unlockedLevels = parsedUnlocked,
      monthlySlots = monthlySlots.map { it.toDomain() },
    )
  }

  companion object {
    fun fromDomain(domain: DrillProgressState): DrillProgressStateDto =
      DrillProgressStateDto(
        unlockedLevels = domain.unlockedLevels.entries.associate { (k, v) -> k.name to v },
        monthlySlots = domain.monthlySlots.map { DrillSlotStateDto.fromDomain(it) },
      )
  }
}

@JsonClass(generateAdapter = true)
data class SaveGameDto(
  val schemaVersion: Int,
  val savedAtIso: String,
  val player: PlayerDto,
  val rerollUsed: Boolean,
  val revealCompleted: Boolean,
  val respinUsed: Boolean,
  val wheelAccepted: Boolean,
  val trainingPlan: MonthlyPlanDto = MonthlyPlanDto.fromDomain(MonthlyPlan.defaultRest()),
  val neglectStreaks: Map<String, Int> = emptyMap(),
  val lastMonthReport: MonthReportDto? = null,
  val showingMonthReport: Boolean = false,
  val recentMatchRatings: List<Double> = emptyList(),
  val daysSinceLastMatch: Int = 0,
  val schoolFractionCarry: Double = 0.0,
  val tournamentsBlockedBySchool: Boolean = false,
  val activeJobId: String? = null,
  val jobOffers: List<String> = emptyList(),
  val tournamentOffers: List<TournamentOfferDto> = emptyList(),
  val activeTournament: ActiveTournamentStateDto? = null,
  val activeTournamentMatch: ActiveMatchStateDto? = null,
  val activeMonthRun: ActiveMonthRunDto? = null,
  val bigMomentTimerEnabled: Boolean = false,
  val offersInitializedForDate: String? = null,
  // Stage 7
  val clubId: String? = null,
  val coachTrust: Int = 50,
  val teammateHarmony: Int = 50,
  val academyWarningActive: Boolean = false,
  val lastClubAgeGroup: String? = null,
  val openTrials: List<TrialOpportunityDto> = emptyList(),
  val trialInvites: List<TrialOpportunityDto> = emptyList(),
  val trialCooldowns: Map<String, String> = emptyMap(),
  val academyOffers: List<ClubOfferDto> = emptyList(),
  val proContractOffer: ClubOfferDto? = null,
  val proPromiseClubId: String? = null,
  val foreignWatchlist: List<ForeignWatchEntryDto> = emptyList(),
  val age15OpenTrialGranted: Boolean = false,
  val activeTrial: ActiveTrialStateDto? = null,
  val signedProContract: ContractSummaryDto? = null,
  val totalMatchesPlayed: Int = 0,
  val totalTrophiesWon: Int = 0,
  val bestMatchRating: Double = 0.0,
  val scoutNotices: List<String> = emptyList(),
  val lastSeasonYearChecked: Int? = null,
  val offersV7InitializedForDate: String? = null,
  // Stage 8
  val seenScenarioIds: List<String> = emptyList(),
  val followUpQueue: List<QueuedFollowUpDto> = emptyList(),
  val activeScenario: ActiveScenarioStateDto? = null,
  val nextMatchSuccessMod: Int = 0,
  val scenarioRolledForDate: String? = null,
  // Prompt 11
  val customClub: ClubDefinitionDto? = null,
  val clubWheelOptions: List<ClubWheelOptionDto> = emptyList(),
  val clubWheelCompleted: Boolean = false,
  // Prompt 12
  val matchFeedSpeed: Int = 1,
  // Prompt 13
  val proCareer: ProCareerStateDto? = null,
  // Prompt 14
  val trophies: List<TrophyEntryDto> = emptyList(),
  val monthTally: PlayerTally = PlayerTally(),
  val seasonTally: PlayerTally = PlayerTally(),
  val careerTally: PlayerTally = PlayerTally(),
  val seasonHistory: List<SeasonRecord> = emptyList(),
  val academyLeague: AcademyLeague? = null,
  val attributeBaseline: AttributeBaseline? = null,
  val shopState: ShopState = ShopState(),
  val relationships: RelationshipState = RelationshipState(),
  val inbox: InboxState = InboxState(),
  val academyWeeklyState: AcademyWeeklyStateDto = AcademyWeeklyStateDto(),
  val leagueSeason: LeagueSeasonRecord? = null,
  val lastCompletedLeagueSeason: LeagueSeasonRecord? = null,
  val tournamentHistory: List<TournamentHistoryRecord> = emptyList(),
  val tournamentHistoryTotals: TournamentHistoryTotals = TournamentHistoryTotals(),
  val activeAcademyWeekRun: ActiveAcademyWeekRunDto? = null,
  val playingAgeGroup: String? = null,
  val recentAcademyGames: List<AcademyGameEntry> = emptyList(),
  val promotionInviteGroup: String? = null,
  val promotionQualifyingMonths: Int = 0,
  val drillProgress: DrillProgressStateDto = DrillProgressStateDto(),
  val clubSquad: ClubSquadStateDto? = null,
  val marketValue: Long = 0L,
  val marketValueHistory: List<MarketValueEntry> = emptyList(),
  val lastMarketValuePeriod: String = "",
  val worldSeeded: Boolean = false,
  val lastOffSeasonBatchKey: String = "",
  val leagueSeasons: Map<String, LeagueSeasonRecord> = emptyMap(),
) {
  fun toDomain(): SaveGame =
    SaveGame(
      schemaVersion = schemaVersion,
      savedAtIso = savedAtIso,
      player = player.toDomain(),
      rerollUsed = rerollUsed,
      revealCompleted = revealCompleted,
      respinUsed = respinUsed,
      wheelAccepted = wheelAccepted,
      trainingPlan = trainingPlan.toDomain(),
      neglectStreaks =
        neglectStreaks.entries.associate { (k, v) -> AttributeGroup.valueOf(k) to v },
      lastMonthReport = lastMonthReport?.toDomain(),
      showingMonthReport = showingMonthReport,
      recentMatchRatings = recentMatchRatings,
      daysSinceLastMatch = daysSinceLastMatch,
      schoolFractionCarry = schoolFractionCarry,
      tournamentsBlockedBySchool = tournamentsBlockedBySchool,
      activeJobId = activeJobId,
      jobOffers = jobOffers,
      tournamentOffers = tournamentOffers.map { it.toDomain() },
      activeTournament = activeTournament?.toDomain(),
      activeTournamentMatch = activeTournamentMatch?.toDomain(),
      activeMonthRun = activeMonthRun?.toDomain(),
      bigMomentTimerEnabled = bigMomentTimerEnabled,
      offersInitializedForDate = offersInitializedForDate,
      clubId = clubId,
      coachTrust = coachTrust,
      teammateHarmony = teammateHarmony,
      academyWarningActive = academyWarningActive,
      lastClubAgeGroup = lastClubAgeGroup?.let { AgeGroup.valueOf(it) },
      openTrials = openTrials.map { it.toDomain() },
      trialInvites = trialInvites.map { it.toDomain() },
      trialCooldowns = trialCooldowns,
      academyOffers = academyOffers.map { it.toDomain() },
      proContractOffer = proContractOffer?.toDomain(),
      proPromiseClubId = proPromiseClubId,
      foreignWatchlist = foreignWatchlist.map { it.toDomain() },
      age15OpenTrialGranted = age15OpenTrialGranted,
      activeTrial = activeTrial?.toDomain(),
      signedProContract = signedProContract?.toDomain(),
      totalMatchesPlayed = totalMatchesPlayed,
      totalTrophiesWon = totalTrophiesWon,
      bestMatchRating = bestMatchRating,
      scoutNotices = scoutNotices,
      lastSeasonYearChecked = lastSeasonYearChecked,
      offersV7InitializedForDate = offersV7InitializedForDate,
      seenScenarioIds = seenScenarioIds,
      followUpQueue = followUpQueue.map { it.toDomain() },
      activeScenario = activeScenario?.toDomain(),
      nextMatchSuccessMod = nextMatchSuccessMod,
      scenarioRolledForDate = scenarioRolledForDate,
      customClub = customClub?.toDomain(),
      clubWheelOptions = clubWheelOptions.map { it.toDomain() },
      clubWheelCompleted = clubWheelCompleted,
      matchFeedSpeed = matchFeedSpeed,
      proCareer = proCareer?.toDomain(),
      trophies = trophies.map { it.toDomain() },
      monthTally = monthTally,
      seasonTally = seasonTally,
      careerTally = careerTally,
      seasonHistory = seasonHistory,
      academyLeague = academyLeague,
      attributeBaseline = attributeBaseline,
      shopState = shopState,
      relationships = relationships,
      inbox = inbox,
      academyWeeklyState = academyWeeklyState.toDomain(),
      leagueSeason = leagueSeason,
      lastCompletedLeagueSeason = lastCompletedLeagueSeason,
      tournamentHistory = tournamentHistory,
      tournamentHistoryTotals = tournamentHistoryTotals,
      activeAcademyWeekRun = activeAcademyWeekRun?.toDomain(),
      playingAgeGroup = playingAgeGroup?.let { runCatching { AgeGroup.valueOf(it) }.getOrNull() },
      recentAcademyGames = recentAcademyGames,
      promotionInviteGroup = promotionInviteGroup?.let { runCatching { AgeGroup.valueOf(it) }.getOrNull() },
      promotionQualifyingMonths = promotionQualifyingMonths,
      drillProgress = drillProgress.toDomain(),
      clubSquad = clubSquad?.toDomain(),
      marketValue = marketValue,
      marketValueHistory = marketValueHistory,
      lastMarketValuePeriod = lastMarketValuePeriod,
      worldSeeded = worldSeeded,
      lastOffSeasonBatchKey = lastOffSeasonBatchKey,
      leagueSeasons = leagueSeasons,
    )

  companion object {
    fun fromDomain(domain: SaveGame): SaveGameDto =
      SaveGameDto(
        schemaVersion = domain.schemaVersion,
        savedAtIso = domain.savedAtIso,
        player = PlayerDto.fromDomain(domain.player),
        rerollUsed = domain.rerollUsed,
        revealCompleted = domain.revealCompleted,
        respinUsed = domain.respinUsed,
        wheelAccepted = domain.wheelAccepted,
        trainingPlan = MonthlyPlanDto.fromDomain(domain.trainingPlan),
        neglectStreaks = domain.neglectStreaks.entries.associate { (k, v) -> k.name to v },
        lastMonthReport = domain.lastMonthReport?.let { MonthReportDto.fromDomain(it) },
        showingMonthReport = domain.showingMonthReport,
        recentMatchRatings = domain.recentMatchRatings,
        daysSinceLastMatch = domain.daysSinceLastMatch,
        schoolFractionCarry = domain.schoolFractionCarry,
        tournamentsBlockedBySchool = domain.tournamentsBlockedBySchool,
        activeJobId = domain.activeJobId,
        jobOffers = domain.jobOffers,
        tournamentOffers = domain.tournamentOffers.map { TournamentOfferDto.fromDomain(it) },
        activeTournament = domain.activeTournament?.let { ActiveTournamentStateDto.fromDomain(it) },
        activeTournamentMatch = domain.activeTournamentMatch?.let { ActiveMatchStateDto.fromDomain(it) },
        activeMonthRun = domain.activeMonthRun?.let { ActiveMonthRunDto.fromDomain(it) },
        bigMomentTimerEnabled = domain.bigMomentTimerEnabled,
        offersInitializedForDate = domain.offersInitializedForDate,
        clubId = domain.clubId,
        coachTrust = domain.coachTrust,
        teammateHarmony = domain.teammateHarmony,
        academyWarningActive = domain.academyWarningActive,
        lastClubAgeGroup = domain.lastClubAgeGroup?.name,
        openTrials = domain.openTrials.map { TrialOpportunityDto.fromDomain(it) },
        trialInvites = domain.trialInvites.map { TrialOpportunityDto.fromDomain(it) },
        trialCooldowns = domain.trialCooldowns,
        academyOffers = domain.academyOffers.map { ClubOfferDto.fromDomain(it) },
        proContractOffer = domain.proContractOffer?.let { ClubOfferDto.fromDomain(it) },
        proPromiseClubId = domain.proPromiseClubId,
        foreignWatchlist = domain.foreignWatchlist.map { ForeignWatchEntryDto.fromDomain(it) },
        age15OpenTrialGranted = domain.age15OpenTrialGranted,
        activeTrial = domain.activeTrial?.let { ActiveTrialStateDto.fromDomain(it) },
        signedProContract = domain.signedProContract?.let { ContractSummaryDto.fromDomain(it) },
        totalMatchesPlayed = domain.totalMatchesPlayed,
        totalTrophiesWon = domain.totalTrophiesWon,
        bestMatchRating = domain.bestMatchRating,
        scoutNotices = domain.scoutNotices,
        lastSeasonYearChecked = domain.lastSeasonYearChecked,
        offersV7InitializedForDate = domain.offersV7InitializedForDate,
        seenScenarioIds = domain.seenScenarioIds,
        followUpQueue = domain.followUpQueue.map { QueuedFollowUpDto.fromDomain(it) },
        activeScenario = domain.activeScenario?.let { ActiveScenarioStateDto.fromDomain(it) },
        nextMatchSuccessMod = domain.nextMatchSuccessMod,
        scenarioRolledForDate = domain.scenarioRolledForDate,
        customClub = domain.customClub?.let { ClubDefinitionDto.fromDomain(it) },
        clubWheelOptions = domain.clubWheelOptions.map { ClubWheelOptionDto.fromDomain(it) },
        clubWheelCompleted = domain.clubWheelCompleted,
        matchFeedSpeed = domain.matchFeedSpeed,
        proCareer = domain.proCareer?.let { ProCareerStateDto.fromDomain(it) },
        trophies = domain.trophies.map { TrophyEntryDto.fromDomain(it) },
        monthTally = domain.monthTally,
        seasonTally = domain.seasonTally,
        careerTally = domain.careerTally,
        seasonHistory = domain.seasonHistory,
        academyLeague = domain.academyLeague,
        attributeBaseline = domain.attributeBaseline,
        shopState = domain.shopState,
        relationships = domain.relationships,
        inbox = domain.inbox,
        academyWeeklyState = AcademyWeeklyStateDto.fromDomain(domain.academyWeeklyState),
        leagueSeason = domain.leagueSeason,
        lastCompletedLeagueSeason = domain.lastCompletedLeagueSeason,
        tournamentHistory = domain.tournamentHistory,
        tournamentHistoryTotals = domain.tournamentHistoryTotals,
        activeAcademyWeekRun =
          domain.activeAcademyWeekRun?.let { ActiveAcademyWeekRunDto.fromDomain(it) },
        playingAgeGroup = domain.playingAgeGroup?.name,
        recentAcademyGames = domain.recentAcademyGames,
        promotionInviteGroup = domain.promotionInviteGroup?.name,
        promotionQualifyingMonths = domain.promotionQualifyingMonths,
        drillProgress = DrillProgressStateDto.fromDomain(domain.drillProgress),
        clubSquad = domain.clubSquad?.let { ClubSquadStateDto.fromDomain(it) },
        marketValue = domain.marketValue,
        marketValueHistory = domain.marketValueHistory,
        lastMarketValuePeriod = domain.lastMarketValuePeriod,
        worldSeeded = domain.worldSeeded,
        lastOffSeasonBatchKey = domain.lastOffSeasonBatchKey,
        leagueSeasons = domain.leagueSeasons,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ClubPlayerDto(
  val id: String,
  val firstName: String,
  val lastName: String,
  val nationalityId: String,
  val position: String,
  val age: Int,
  val level: String,
  val archetypeId: String = "",
  val shirtNumber: Int = 0,
  val attributes: PlayerAttributesDto,
  val seasonBaseline: Map<String, Double> = emptyMap(),
  val seasonStats: ClubPlayerStats = ClubPlayerStats(),
  val marketValue: Long = 0L,
  val marketValueHistory: List<MarketValueEntry> = emptyList(),
  val potential: Int = 0,
  val isWonderkid: Boolean = false,
  val heightCm: Int = 0,
) {
  fun toDomain(): ClubPlayer {
    val pos = Position.valueOf(position)
    return ClubPlayer(
      id = id,
      firstName = firstName,
      lastName = lastName,
      nationalityId = nationalityId,
      position = pos,
      age = age,
      level = SquadLevel.valueOf(level),
      archetypeId = archetypeId,
      shirtNumber = shirtNumber,
      attributes = attributes.toDomain(),
      seasonBaseline = seasonBaseline,
      seasonStats = seasonStats,
      marketValue = marketValue,
      marketValueHistory = marketValueHistory,
      potential = potential,
      isWonderkid = isWonderkid,
      heightCm = heightCm,
    )
  }

  companion object {
    fun fromDomain(domain: ClubPlayer): ClubPlayerDto =
      ClubPlayerDto(
        id = domain.id,
        firstName = domain.firstName,
        lastName = domain.lastName,
        nationalityId = domain.nationalityId,
        position = domain.position.name,
        age = domain.age,
        level = domain.level.name,
        archetypeId = domain.archetypeId,
        shirtNumber = domain.shirtNumber,
        attributes = PlayerAttributesDto.fromDomain(domain.attributes),
        seasonBaseline = domain.seasonBaseline,
        seasonStats = domain.seasonStats,
        marketValue = domain.marketValue,
        marketValueHistory = domain.marketValueHistory,
        potential = domain.potential,
        isWonderkid = domain.isWonderkid,
        heightCm = domain.heightCm,
      )
  }
}

@JsonClass(generateAdapter = true)
data class ClubSquadStateDto(
  val clubId: String,
  val lastValuedPeriod: String = "",
  val coaches: List<ClubCoach> = emptyList(),
  val players: List<ClubPlayerDto> = emptyList(),
) {
  fun toDomain(): ClubSquadState =
    ClubSquadState(
      clubId = clubId,
      lastValuedPeriod = lastValuedPeriod,
      coaches = coaches,
      players = players.map { it.toDomain() },
    )

  companion object {
    fun fromDomain(domain: ClubSquadState): ClubSquadStateDto =
      ClubSquadStateDto(
        clubId = domain.clubId,
        lastValuedPeriod = domain.lastValuedPeriod,
        coaches = domain.coaches,
        players = domain.players.map { ClubPlayerDto.fromDomain(it) },
      )
  }
}
