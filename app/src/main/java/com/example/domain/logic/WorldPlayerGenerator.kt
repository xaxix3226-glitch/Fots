package com.example.domain.logic

import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubCoach
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayer
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SquadLevel
import kotlin.math.roundToInt
import kotlin.random.Random

/** A single world player stored in Room (clubId == null means free agent). */
data class WorldPlayerRecord(
  val clubId: String?,
  val player: ClubPlayer,
  val isFreeAgent: Boolean,
  val isRetired: Boolean = false,
  val joinedSeasonYear: Int = 2027,
)

/** A single world coach stored in Room. */
data class WorldCoachRecord(
  val clubId: String,
  val coach: ClubCoach,
)

/** Result of generating the full initial game world in memory before single-transaction persistence. */
data class GeneratedWorldData(
  val players: List<WorldPlayerRecord>,
  val coaches: List<WorldCoachRecord>,
  val premierLeagueClubs: Int,
  val championshipClubs: Int,
  val youthLeagueClubs: Int,
  val freeAgentCount: Int,
)

/** Result of a single June-July weekly retirement & youngster intake batch. */
data class OffSeasonBatchResult(
  val batchKey: String,
  val batchIndex: Int,
  val retiredIds: List<String>,
  val addedPlayers: List<WorldPlayerRecord>,
)

/**
 * Shared pure-Kotlin world player generator reused for:
 * - New-game world population (PL 25-man, Championship 25-man, youth age league, ~300 free agents)
 * - Player's own club squads (Players screen + Relationships/SquadBuilder)
 * - June-July weekly retirement & youngster intake batches (finished before August)
 */
object WorldPlayerGenerator {
  const val SENIOR_PL_CHAMP_SQUAD_SIZE: Int = 25
  const val DEFAULT_SQUAD_SIZE: Int = 18
  const val FREE_AGENT_TARGET_COUNT: Int = 300
  const val OFF_SEASON_TOTAL_BATCHES: Int = 8 // June weeks 1..4 + July weeks 1..4
  const val WONDERKID_CHANCE_YOUTH: Double = 0.02
  const val WONDERKID_CHANCE_YOUNG_PRO: Double = 0.015

  private val COACH_STYLES =
    listOf("Attacking", "Possession", "Counter-attack", "High press", "Defensive", "Direct")

  private val SQUAD_18_POSITIONS: List<Position> =
    listOf(
      Position.GK, Position.GK,
      Position.RB, Position.CB, Position.CB, Position.CB, Position.LB,
      Position.CDM, Position.CM, Position.CM, Position.CAM,
      Position.RM, Position.LM, Position.RW, Position.LW,
      Position.ST, Position.ST, Position.CM,
    )

  private val SQUAD_25_POSITIONS: List<Position> =
    listOf(
      Position.GK, Position.GK, Position.GK,
      Position.RB, Position.RB, Position.CB, Position.CB, Position.CB, Position.CB, Position.LB, Position.LB,
      Position.CDM, Position.CDM, Position.CM, Position.CM, Position.CM, Position.CAM, Position.CAM,
      Position.RM, Position.LM, Position.RW, Position.LW,
      Position.ST, Position.ST, Position.ST,
    )

  fun isPremierLeagueClub(club: ClubDefinition): Boolean =
    club.nationId == "england" && !club.legacy && club.tier == ClubTier.A

  fun isChampionshipClub(club: ClubDefinition): Boolean =
    club.nationId == "england" && !club.legacy && club.tier == ClubTier.B && club.midGroup == 1

  fun squadSizeFor(club: ClubDefinition, level: SquadLevel): Int =
    if (level == SquadLevel.FIRST_TEAM && (isPremierLeagueClub(club) || isChampionshipClub(club))) {
      SENIOR_PL_CHAMP_SQUAD_SIZE
    } else {
      DEFAULT_SQUAD_SIZE
    }

  fun positionsForSize(size: Int): List<Position> =
    when {
      size == SENIOR_PL_CHAMP_SQUAD_SIZE -> SQUAD_25_POSITIONS
      size == DEFAULT_SQUAD_SIZE -> SQUAD_18_POSITIONS
      else -> List(size) { idx -> SQUAD_25_POSITIONS[idx % SQUAD_25_POSITIONS.size] }
    }

  /**
   * Nationality distribution rules:
   * - Premier League First Team: 40% English, 15% French, 15% Spanish, 15% Italian, 15% other.
   * - Championship First Team: 65% English, 35% other nations.
   * - English youth squads: mostly English (U13/U15/U16 100%, U19/U21 85%).
   * - Other English & non-English clubs: preserve existing domestic rules.
   */
  fun pickNationality(club: ClubDefinition, level: SquadLevel, rng: Random): String {
    if (club.nationId == "england") {
      if (level == SquadLevel.FIRST_TEAM) {
        if (isPremierLeagueClub(club)) {
          val roll = rng.nextDouble()
          return when {
            roll < 0.40 -> "england"
            roll < 0.55 -> "france"
            roll < 0.70 -> "spain"
            roll < 0.85 -> "italy"
            else -> WorldNameBank.OTHER_THAN_BIG_FOUR[rng.nextInt(WorldNameBank.OTHER_THAN_BIG_FOUR.size)]
          }
        }
        if (isChampionshipClub(club)) {
          return if (rng.nextDouble() < 0.65) {
            "england"
          } else {
            val nonEnglish = WorldNameBank.ALL_NATIONS.filter { it != "england" }
            nonEnglish[rng.nextInt(nonEnglish.size)]
          }
        }
      } else {
        return when (level) {
          SquadLevel.U13, SquadLevel.U15, SquadLevel.U16 -> "england"
          else -> {
            if (rng.nextDouble() < 0.85) "england"
            else {
              val nonEnglish = WorldNameBank.ALL_NATIONS.filter { it != "england" }
              nonEnglish[rng.nextInt(nonEnglish.size)]
            }
          }
        }
      }
    }

    val foreignNations = WorldNameBank.ALL_NATIONS.filter { it != club.nationId }
    return when (level) {
      SquadLevel.U13, SquadLevel.U15, SquadLevel.U16 -> club.nationId
      SquadLevel.U19, SquadLevel.U21, SquadLevel.FIRST_TEAM ->
        if (foreignNations.isEmpty() || rng.nextDouble() < 0.85) club.nationId
        else foreignNations[rng.nextInt(foreignNations.size)]
    }
  }

  /** Nationality picker for free agents (skewed English + European mix). */
  fun pickFreeAgentNationality(rng: Random): String {
    val roll = rng.nextDouble()
    return when {
      roll < 0.45 -> "england"
      roll < 0.58 -> "france"
      roll < 0.70 -> "spain"
      roll < 0.82 -> "italy"
      else -> WorldNameBank.OTHER_THAN_BIG_FOUR[rng.nextInt(WorldNameBank.OTHER_THAN_BIG_FOUR.size)]
    }
  }

  /** Generates a single coach for [club] at [level]. */
  fun generateCoach(
    club: ClubDefinition,
    level: SquadLevel,
    usedNames: MutableSet<String>,
    rng: Random,
  ): ClubCoach {
    val coachNation = pickNationality(club, level, rng)
    val (cFirst, cLast) = WorldNameBank.pickUniqueName(coachNation, usedNames, rng)
    return ClubCoach(
      id = "coach_${club.id}_${level.name.lowercase()}",
      firstName = cFirst,
      lastName = cLast,
      age = rng.nextInt(34, 63),
      nationalityId = coachNation,
      level = level,
      style = COACH_STYLES[rng.nextInt(COACH_STYLES.size)],
    )
  }

  /** Generates a single player with archetype, archetype/age/club-suited attributes, and hidden potential. */
  fun generatePlayer(
    id: String,
    club: ClubDefinition?,
    level: SquadLevel,
    position: Position,
    age: Int,
    shirtNumber: Int,
    archetypes: List<Archetype>,
    usedNames: MutableSet<String>,
    gameDate: String,
    rng: Random,
    nationalityOverride: String? = null,
    targetLevelOverride: Double? = null,
  ): ClubPlayer {
    val natId = nationalityOverride ?: club?.let { pickNationality(it, level, rng) } ?: pickFreeAgentNationality(rng)
    val (firstName, lastName) = WorldNameBank.pickUniqueName(natId, usedNames, rng)
    val archetype = pickArchetype(position, archetypes, rng)
    val archetypeKeys = archetype?.keyAttributes?.toSet() ?: emptySet()
    val archetypeId = archetype?.id ?: fallbackArchetypeId(position)

    val baseTarget = targetLevelOverride ?: targetAttributeLevel(level, age, club)
    val talent = rng.nextInt(-2, 3)
    val attributes = generateAttributes(position, baseTarget + talent, archetypeKeys, age, rng)
    val (potential, isWonderkid) = rollHiddenPotential(baseTarget + talent, age, level, rng)
    val baseline = ClubSquadEngine.buildBaseline(position, attributes)
    val periodLabel = MarketValueEngine.periodLabel(gameDate)
    val initialValue =
      MarketValueEngine.calculate(
        attributes = attributes,
        age = age,
        level = level,
        club = club,
        position = position,
        stats = ClubPlayerStats(),
      )

    return ClubPlayer(
      id = id,
      firstName = firstName,
      lastName = lastName,
      nationalityId = natId,
      position = position,
      age = age,
      level = level,
      archetypeId = archetypeId,
      shirtNumber = shirtNumber,
      attributes = attributes,
      seasonBaseline = baseline,
      seasonStats = ClubPlayerStats(),
      marketValue = initialValue,
      marketValueHistory = listOf(MarketValueEntry(gameDate, periodLabel, initialValue, 0L)),
      potential = potential,
      isWonderkid = isWonderkid,
      heightCm = MatchStrengthEngine.rollHeightCm(position, rng),
    )
  }

  /**
   * Generates a complete squad for [club] at [level], keeping names unique against [usedNames].
   * When [excludeUserPosition] != null, generates one fewer teammate so the user takes their spot.
   */
  fun generateSquad(
    club: ClubDefinition,
    level: SquadLevel,
    usedNames: MutableSet<String>,
    gameDate: String,
    archetypes: List<Archetype>,
    rng: Random,
    excludeUserPosition: Position? = null,
    idPrefix: String = "cp_${club.id}_${level.name.lowercase()}",
  ): Pair<ClubCoach, List<ClubPlayer>> {
    val coach = generateCoach(club, level, usedNames, rng)
    val targetSize = squadSizeFor(club, level)
    val rosterPositions = positionsForSize(targetSize).toMutableList()
    if (excludeUserPosition != null) {
      val removeIdx = rosterPositions.indexOfFirst { it == excludeUserPosition }
      if (removeIdx >= 0) rosterPositions.removeAt(removeIdx) else rosterPositions.removeAt(rosterPositions.lastIndex)
    }

    var shirtNum = 1
    val players =
      rosterPositions.mapIndexed { idx, position ->
        if (excludeUserPosition != null && shirtNum == 9) shirtNum++
        val age = rollAgeForLevel(level, rng)
        generatePlayer(
          id = "${idPrefix}_$idx",
          club = club,
          level = level,
          position = position,
          age = age,
          shirtNumber = shirtNum++,
          archetypes = archetypes,
          usedNames = usedNames,
          gameDate = gameDate,
          rng = rng,
        )
      }
    return coach to players
  }

  /**
   * Generates the full initial world for a new game:
   * - All Premier League senior squads (25 each)
   * - All Championship senior squads (25 each)
   * - Youth squads for the user's age league
   * - All 6 levels for the user's own club (reusing already-generated squads so nothing duplicates)
   * - ~300 free agents
   * Leaves other countries' clubs untouched unless the user is currently at one.
   */
  fun generateNewGameWorld(
    save: SaveGame,
    allClubs: List<ClubDefinition>,
    userClub: ClubDefinition?,
    archetypes: List<Archetype>,
    preserveExistingUserClubSquad: Boolean = false,
    seed: Long = "${save.player.name}:${save.player.gameDate}:${userClub?.id ?: "free"}".hashCode().toLong() xor 0x5DEECE66DL,
    onProgress: (progress: Float, stageLabel: String) -> Unit = { _, _ -> },
  ): GeneratedWorldData {
    val rng = Random(seed)
    val gameDate = save.player.gameDate
    val seasonYear = gameDate.take(4).toIntOrNull() ?: 2027
    val userLevel = SquadLevel.forSave(save)

    val players = mutableListOf<WorldPlayerRecord>()
    val coaches = mutableListOf<WorldCoachRecord>()
    val clubUsedNames = mutableMapOf<String, MutableSet<String>>()
    val generatedClubLevels = mutableSetOf<Pair<String, SquadLevel>>()

    fun namesFor(clubId: String): MutableSet<String> =
      clubUsedNames.getOrPut(clubId) {
        if (clubId == userClub?.id) mutableSetOf(save.player.name) else mutableSetOf()
      }

    // Preserve user's existing club squad when migrating an old save!
    val existingUserSquad = save.clubSquad
    if (preserveExistingUserClubSquad && userClub != null && existingUserSquad != null && existingUserSquad.clubId == userClub.id) {
      val used = namesFor(userClub.id)
      existingUserSquad.coaches.forEach { c ->
        used.add(c.name)
        coaches.add(WorldCoachRecord(userClub.id, c))
      }
      existingUserSquad.players.forEach { p ->
        used.add(p.name)
        generatedClubLevels.add(userClub.id to p.level)
        players.add(WorldPlayerRecord(userClub.id, p, isFreeAgent = false, joinedSeasonYear = seasonYear))
      }
    }

    val plClubs = allClubs.filter { isPremierLeagueClub(it) }.sortedBy { it.name }
    val champClubs = allClubs.filter { isChampionshipClub(it) }.sortedBy { it.name }
    val youthLeagueClubs =
      if (userClub != null) {
        AcademyLeagueTable.clubsFor(userClub, allClubs.filterNot { it.legacy })
      } else {
        // Free-agent start: seed youth squads for PL U13/U15/U16/etc. matching player's age group
        plClubs
      }

    val totalWork = plClubs.size + champClubs.size + youthLeagueClubs.size + 6 + FREE_AGENT_TARGET_COUNT
    var done = 0

    // 1. Premier League senior squads (25 each)
    onProgress(0.02f, "Generating Premier League squads…")
    for (club in plClubs) {
      val key = club.id to SquadLevel.FIRST_TEAM
      if (generatedClubLevels.add(key)) {
        val excludePos = if (club.id == userClub?.id && userLevel == SquadLevel.FIRST_TEAM) save.player.position else null
        val (coach, squad) = generateSquad(club, SquadLevel.FIRST_TEAM, namesFor(club.id), gameDate, archetypes, rng, excludePos)
        coaches.add(WorldCoachRecord(club.id, coach))
        squad.forEach { players.add(WorldPlayerRecord(club.id, it, isFreeAgent = false, joinedSeasonYear = seasonYear)) }
      }
      done++
      if (done % 4 == 0) onProgress(done.toFloat() / totalWork, "Generating Premier League squads…")
    }

    // 2. Championship senior squads (25 each)
    onProgress(done.toFloat() / totalWork, "Generating Championship squads…")
    for (club in champClubs) {
      val key = club.id to SquadLevel.FIRST_TEAM
      if (generatedClubLevels.add(key)) {
        val excludePos = if (club.id == userClub?.id && userLevel == SquadLevel.FIRST_TEAM) save.player.position else null
        val (coach, squad) = generateSquad(club, SquadLevel.FIRST_TEAM, namesFor(club.id), gameDate, archetypes, rng, excludePos)
        coaches.add(WorldCoachRecord(club.id, coach))
        squad.forEach { players.add(WorldPlayerRecord(club.id, it, isFreeAgent = false, joinedSeasonYear = seasonYear)) }
      }
      done++
      if (done % 4 == 0) onProgress(done.toFloat() / totalWork, "Generating Championship squads…")
    }

    // 3. Youth squads for the user's age league
    val youthLevel = if (userLevel == SquadLevel.FIRST_TEAM) SquadLevel.U21 else userLevel
    onProgress(done.toFloat() / totalWork, "Generating ${youthLevel.displayName} league squads…")
    for (club in youthLeagueClubs) {
      val key = club.id to youthLevel
      if (generatedClubLevels.add(key)) {
        val excludePos = if (club.id == userClub?.id && userLevel == youthLevel) save.player.position else null
        val (coach, squad) = generateSquad(club, youthLevel, namesFor(club.id), gameDate, archetypes, rng, excludePos)
        coaches.add(WorldCoachRecord(club.id, coach))
        squad.forEach { players.add(WorldPlayerRecord(club.id, it, isFreeAgent = false, joinedSeasonYear = seasonYear)) }
      }
      done++
    }

    // 4. Fill remaining levels at the user's club so the Players screen always has all 6 levels
    if (userClub != null) {
      onProgress(done.toFloat() / totalWork, "Completing ${userClub.name} squads…")
      for (level in SquadLevel.entries) {
        val key = userClub.id to level
        if (generatedClubLevels.add(key)) {
          val excludePos = if (level == userLevel) save.player.position else null
          val (coach, squad) = generateSquad(userClub, level, namesFor(userClub.id), gameDate, archetypes, rng, excludePos)
          coaches.add(WorldCoachRecord(userClub.id, coach))
          squad.forEach { players.add(WorldPlayerRecord(userClub.id, it, isFreeAgent = false, joinedSeasonYear = seasonYear)) }
        }
        done++
      }
    } else {
      done += 6
    }

    // 5. ~300 Free agents
    onProgress(done.toFloat() / totalWork, "Generating free agents…")
    val freeAgentNames = mutableSetOf<String>()
    val allPositions = Position.entries
    repeat(FREE_AGENT_TARGET_COUNT) { idx ->
      val position = allPositions[rng.nextInt(allPositions.size)]
      val age = rng.nextInt(17, 35)
      val level = if (age <= 18) SquadLevel.U19 else SquadLevel.FIRST_TEAM
      val targetAttr = (6.0 + rng.nextDouble() * 8.0).coerceIn(4.0, 15.0)
      val p =
        generatePlayer(
          id = "fa_${seasonYear}_$idx",
          club = null,
          level = level,
          position = position,
          age = age,
          shirtNumber = 0,
          archetypes = archetypes,
          usedNames = freeAgentNames,
          gameDate = gameDate,
          rng = rng,
          targetLevelOverride = targetAttr,
        )
      players.add(WorldPlayerRecord(null, p, isFreeAgent = true, joinedSeasonYear = seasonYear))
      done++
      if (idx % 60 == 0) onProgress((done.toFloat() / totalWork).coerceAtMost(0.95f), "Generating free agents…")
    }

    return GeneratedWorldData(
      players = players,
      coaches = coaches,
      premierLeagueClubs = plClubs.size,
      championshipClubs = champClubs.size,
      youthLeagueClubs = youthLeagueClubs.size,
      freeAgentCount = FREE_AGENT_TARGET_COUNT,
    )
  }

  /**
   * Computes which June-July weekly batch index (1..8) applies to a date/week.
   * June weeks 1..4 -> 1..4; July weeks 1..4 -> 5..8. Returns null outside June-July.
   */
  fun offSeasonBatchIndex(monthNumber: Int, weekNumber: Int): Int? =
    when (monthNumber) {
      6 -> weekNumber.coerceIn(1, 4)
      7 -> 4 + weekNumber.coerceIn(1, 4)
      else -> null
    }

  fun offSeasonBatchKey(year: Int, batchIndex: Int): String =
    "${year}_batch_${batchIndex.coerceIn(1, OFF_SEASON_TOTAL_BATCHES)}"

  /**
   * Runs one June-July weekly batch (1..8): retires older players in this slice of clubs and adds
   * young replacements (no transfers). Guaranteed finished before August.
   */
  fun runOffSeasonBatch(
    year: Int,
    batchIndex: Int,
    gameDate: String,
    activePlayers: List<WorldPlayerRecord>,
    allClubsById: Map<String, ClubDefinition>,
    archetypes: List<Archetype>,
    seed: Long = year * 31L + batchIndex * 997L,
  ): OffSeasonBatchResult {
    val idx = batchIndex.coerceIn(1, OFF_SEASON_TOTAL_BATCHES)
    val rng = Random(seed)
    val batchKey = offSeasonBatchKey(year, idx)

    val byClub = activePlayers.filter { !it.isRetired && it.clubId != null }.groupBy { it.clubId!! }
    val clubIdsSorted = byClub.keys.sorted()
    val assignedClubs =
      clubIdsSorted.filterIndexed { i, _ -> (i % OFF_SEASON_TOTAL_BATCHES) + 1 == idx }

    val retiredIds = mutableListOf<String>()
    val addedPlayers = mutableListOf<WorldPlayerRecord>()

    for (clubId in assignedClubs) {
      val club = allClubsById[clubId] ?: continue
      val clubRoster = byClub[clubId].orEmpty()
      val usedNames = clubRoster.map { it.player.name }.toMutableSet()

      val byLevel = clubRoster.groupBy { it.player.level }
      for ((level, squad) in byLevel) {
        val retiring =
          squad.filter { rec ->
            shouldRetire(rec.player.age, level, rng)
          }
        for (ret in retiring) {
          retiredIds.add(ret.player.id)
          val youthAge = replacementAgeFor(level, rng)
          val targetLevel =
            if (level == SquadLevel.FIRST_TEAM) SquadLevel.FIRST_TEAM else level
          val newPlayer =
            generatePlayer(
              id = "regen_${year}_${idx}_${clubId}_${level.name.lowercase()}_${ret.player.position.name}_${rng.nextInt(10000, 99999)}",
              club = club,
              level = targetLevel,
              position = ret.player.position,
              age = youthAge,
              shirtNumber = ret.player.shirtNumber,
              archetypes = archetypes,
              usedNames = usedNames,
              gameDate = gameDate,
              rng = rng,
            )
          addedPlayers.add(
            WorldPlayerRecord(
              clubId = clubId,
              player = newPlayer,
              isFreeAgent = false,
              isRetired = false,
              joinedSeasonYear = year,
            )
          )
        }
      }
    }

    // Retire older free agents in this batch too and add young free agents to stay near ~300.
    val freeAgents = activePlayers.filter { !it.isRetired && it.isFreeAgent }
    val faSlice = freeAgents.filterIndexed { i, _ -> (i % OFF_SEASON_TOTAL_BATCHES) + 1 == idx }
    val faUsedNames = freeAgents.map { it.player.name }.toMutableSet()
    val allPositions = Position.entries
    for (fa in faSlice) {
      if (shouldRetire(fa.player.age, SquadLevel.FIRST_TEAM, rng)) {
        retiredIds.add(fa.player.id)
        val pos = allPositions[rng.nextInt(allPositions.size)]
        val age = rng.nextInt(17, 21)
        val newFa =
          generatePlayer(
            id = "regen_fa_${year}_${idx}_${rng.nextInt(100000, 999999)}",
            club = null,
            level = SquadLevel.U19,
            position = pos,
            age = age,
            shirtNumber = 0,
            archetypes = archetypes,
            usedNames = faUsedNames,
            gameDate = gameDate,
            rng = rng,
            targetLevelOverride = (5.5 + rng.nextDouble() * 6.0).coerceIn(4.0, 13.0),
          )
        addedPlayers.add(
          WorldPlayerRecord(
            clubId = null,
            player = newFa,
            isFreeAgent = true,
            isRetired = false,
            joinedSeasonYear = year,
          )
        )
      }
    }

    return OffSeasonBatchResult(
      batchKey = batchKey,
      batchIndex = idx,
      retiredIds = retiredIds,
      addedPlayers = addedPlayers,
    )
  }

  private fun shouldRetire(age: Int, level: SquadLevel, rng: Random): Boolean =
    when {
      level == SquadLevel.FIRST_TEAM ->
        when {
          age >= 37 -> true
          age == 36 -> rng.nextDouble() < 0.70
          age == 35 -> rng.nextDouble() < 0.45
          age == 34 -> rng.nextDouble() < 0.25
          age == 33 -> rng.nextDouble() < 0.12
          else -> false
        }
      else -> age > level.maxAge && rng.nextDouble() < 0.35
    }

  private fun replacementAgeFor(level: SquadLevel, rng: Random): Int =
    when (level) {
      SquadLevel.FIRST_TEAM -> rng.nextInt(17, 20)
      else -> level.minAge
    }

  private fun rollAgeForLevel(level: SquadLevel, rng: Random): Int =
    when {
      level == SquadLevel.FIRST_TEAM -> {
        // Realistic senior squad age curve (17..35 with peak density 22..29)
        val roll = rng.nextDouble()
        when {
          roll < 0.15 -> rng.nextInt(17, 21)
          roll < 0.72 -> rng.nextInt(21, 29)
          roll < 0.92 -> rng.nextInt(29, 33)
          else -> rng.nextInt(33, 36)
        }
      }
      level.minAge == level.maxAge -> level.minAge
      else -> rng.nextInt(level.minAge, level.maxAge + 1)
    }

  private fun pickArchetype(position: Position, archetypes: List<Archetype>, rng: Random): Archetype? {
    val candidates = archetypes.filter { position in it.positions }
    return if (candidates.isNotEmpty()) candidates[rng.nextInt(candidates.size)] else null
  }

  private fun fallbackArchetypeId(position: Position): String =
    when (position) {
      Position.GK -> "gk_shot_stopper"
      Position.CB -> "cb_dominant"
      Position.LB, Position.RB -> "fb_overlapping"
      Position.CDM -> "cdm_anchor"
      Position.CM -> "cm_box_to_box"
      Position.CAM -> "cam_creator"
      Position.LM, Position.RM -> "wm_crosser"
      Position.LW, Position.RW -> "w_inside_forward"
      Position.ST -> "st_poacher"
    }

  private fun targetAttributeLevel(level: SquadLevel, age: Int, club: ClubDefinition?): Double =
    when (level) {
      SquadLevel.FIRST_TEAM -> {
        val base =
          when (club?.tier) {
            ClubTier.A -> 15.0
            ClubTier.B -> if (club.nationId == "england" && club.midGroup == 2) 11.0 else 12.0
            ClubTier.C -> 8.0
            null -> 10.0
          }
        val ageMod =
          when {
            age <= 18 -> -3.0
            age <= 20 -> -1.5
            age <= 22 -> -0.5
            age >= 33 -> -1.5
            age >= 30 -> -0.5
            else -> 0.0
          }
        (base + ageMod).coerceIn(4.0, 20.0)
      }
      else ->
        if (club != null) Stage7Engine.clubLevel(age, club).coerceIn(3.0, 18.0)
        else (3.5 + (age - 12) * 0.9).coerceIn(3.0, 15.0)
    }

  private fun generateAttributes(
    position: Position,
    target: Double,
    archetypeKeys: Set<AttributeKey>,
    age: Int,
    rng: Random,
  ): PlayerAttributes {
    val posKeys = KeyAttributes.forPosition(position)
    val physicalKeys = setOf(AttributeKey.PACE, AttributeKey.ACCELERATION, AttributeKey.STAMINA, AttributeKey.AGILITY)
    val mentalKeys = setOf(AttributeKey.COMPOSURE, AttributeKey.DECISIONS, AttributeKey.POSITIONING, AttributeKey.LEADERSHIP)

    fun v(key: AttributeKey): AttributeValue {
      val roleBonus =
        when {
          key in archetypeKeys -> 1.5
          key in posKeys -> 0.0
          else -> -2.0
        }
      val ageAdjustment =
        when {
          age >= 31 && key in physicalKeys -> -1.5
          age >= 31 && key in mentalKeys -> 1.0
          age <= 19 && key in mentalKeys -> -1.0
          else -> 0.0
        }
      val raw = (target + roleBonus + ageAdjustment + rng.nextInt(-2, 3)).roundToInt().coerceIn(1, 20)
      return AttributeValue(value = raw, progress = 0.0)
    }

    return PlayerAttributes(
      ballControl = BallControlAttributes(v(AttributeKey.FIRST_TOUCH), v(AttributeKey.DRIBBLING), v(AttributeKey.WEAK_FOOT), v(AttributeKey.FLAIR)),
      passingAndSetPieces = PassingAndSetPiecesAttributes(v(AttributeKey.PASSING), v(AttributeKey.VISION), v(AttributeKey.CROSSING), v(AttributeKey.CORNERS), v(AttributeKey.FREE_KICKS), v(AttributeKey.PENALTIES)),
      attacking = AttackingAttributes(v(AttributeKey.SHOOTING), v(AttributeKey.HEADING)),
      defending = DefendingAttributes(v(AttributeKey.TACKLING), v(AttributeKey.MARKING), v(AttributeKey.POSITIONING), v(AttributeKey.ANTICIPATION)),
      speed = SpeedAttributes(v(AttributeKey.PACE), v(AttributeKey.ACCELERATION), v(AttributeKey.AGILITY), v(AttributeKey.BALANCE)),
      powerAndFitness = PowerAndFitnessAttributes(v(AttributeKey.STRENGTH), v(AttributeKey.STAMINA), v(AttributeKey.JUMPING), v(AttributeKey.NATURAL_FITNESS)),
      mentality = MentalityAttributes(v(AttributeKey.COMPOSURE), v(AttributeKey.CONCENTRATION), v(AttributeKey.DECISIONS), v(AttributeKey.AGGRESSION), v(AttributeKey.WORK_RATE), v(AttributeKey.TEAMWORK), v(AttributeKey.DETERMINATION), v(AttributeKey.LEADERSHIP)),
      goalkeeping =
        if (position == Position.GK) {
          GoalkeeperAttributes(
            v(AttributeKey.HANDLING),
            v(AttributeKey.REFLEXES),
            v(AttributeKey.ONE_ON_ONES),
            v(AttributeKey.DISTRIBUTION),
          )
        } else null,
    )
  }

  /** Rolls hidden potential (1..20 scale). Wonderkids are rare (~2% of youth, ~1.5% of young seniors). */
  private fun rollHiddenPotential(
    currentTarget: Double,
    age: Int,
    level: SquadLevel,
    rng: Random,
  ): Pair<Int, Boolean> {
    val wonderkidChance =
      when {
        age <= 18 -> WONDERKID_CHANCE_YOUTH
        age <= 21 -> WONDERKID_CHANCE_YOUNG_PRO
        else -> 0.0
      }
    val isWonderkid = rng.nextDouble() < wonderkidChance
    val potential =
      when {
        isWonderkid -> rng.nextInt(17, 21)
        age <= 17 -> (currentTarget + rng.nextInt(2, 6)).roundToInt().coerceIn(8, 19)
        age <= 21 -> (currentTarget + rng.nextInt(1, 5)).roundToInt().coerceIn(7, 19)
        age <= 25 -> (currentTarget + rng.nextInt(0, 3)).roundToInt().coerceIn(6, 20)
        level == SquadLevel.FIRST_TEAM -> currentTarget.roundToInt().coerceIn(5, 20)
        else -> (currentTarget + rng.nextInt(1, 4)).roundToInt().coerceIn(6, 18)
      }
    return potential to isWonderkid
  }
}
