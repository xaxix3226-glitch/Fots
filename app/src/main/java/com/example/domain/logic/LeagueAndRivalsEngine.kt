package com.example.domain.logic

import com.example.domain.model.ActiveTournamentState
import com.example.domain.model.AgeGroup
import com.example.domain.model.AwardCandidate
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.LeagueAwardStanding
import com.example.domain.model.LeagueFixture
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.MAX_TOURNAMENT_HISTORY
import com.example.domain.model.MIN_SEASON_AWARD_MATCHES
import com.example.domain.model.MIN_TOURNAMENT_AWARD_MATCHES
import com.example.domain.model.MatchPlayerStatLine
import com.example.domain.model.MomentGroup
import com.example.domain.model.Player
import com.example.domain.model.Position
import com.example.domain.model.RIVAL_FIRST_NAMES
import com.example.domain.model.RIVAL_LAST_NAMES
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SaveGame
import com.example.domain.model.StatEntry
import com.example.domain.model.TournamentHistoryRecord
import com.example.domain.model.TournamentHistoryTotals
import com.example.domain.model.TournamentMatchRecord
import com.example.domain.model.TournamentPlayerStats
import com.example.domain.model.TournamentRivalTeam
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin engine for Prompts 15, 16, and 17:
 * - Named rival players (strength team level -2..+3) and deterministic match stat generation
 * - 6-club academy league hub (20 matches, 4/month, 2H/2A per opponent, Jan-May & Jul-Nov)
 * - Knockout tournament rival brackets, remaining-round simulation, and history (max 100)
 * - Individual tournament & season awards with tie-breaking (fewer matches, then higher rating)
 */
object LeagueAndRivalsEngine {

  const val USER_PLAYER_ID: String = "user_player"
  const val TIGHTLY_MARKED_MIN_GAMES: Int = 5

  /**
   * After 5 league games, returns true when the user is inside the league's top 3 scorers.
   */
  fun isUserTightlyMarked(season: LeagueSeasonRecord?, clubId: String): Boolean {
    if (season == null) return false
    val clubPlayed = season.fixtures.count { it.played && (it.homeClubId == clubId || it.awayClubId == clubId) }
    if (clubPlayed < TIGHTLY_MARKED_MIN_GAMES) return false
    val topThree =
      season.allPlayers
        .filter { it.goals > 0 }
        .sortedWith(
          compareByDescending<RivalPlayer> { it.goals }
            .thenBy { it.appearances }
            .thenByDescending { it.averageRating }
            .thenBy { it.name }
        )
        .take(3)
    return topThree.any { it.isUser }
  }

  private val SQUAD_POSITIONS: List<Position> = listOf(
    Position.GK, Position.CB, Position.CB, Position.LB, Position.RB,
    Position.CDM, Position.CM, Position.CAM, Position.LM, Position.RM, Position.ST,
  )

  private val RIVAL_TOURNAMENT_NAMES: List<String> = listOf(
    "Northside XI", "Eastside XI", "Southside XI", "Westside XI",
    "Harbour XI", "Valley XI", "Park Rovers", "Hilltop XI",
    "Riverside XI", "Station XI", "Town Youth XI", "Bridge XI",
    "Market XI", "Oakwood XI", "Canal XI", "Heights XI",
  )

  private fun monthName(month: Int): String =
    when (month) {
      1 -> "Jan"
      2 -> "Feb"
      3 -> "Mar"
      4 -> "Apr"
      5 -> "May"
      6 -> "Jun"
      7 -> "Jul"
      8 -> "Aug"
      9 -> "Sep"
      10 -> "Oct"
      11 -> "Nov"
      12 -> "Dec"
      else -> "Jan"
    }

  private val SYNTHETIC_CLUB_NAMES: List<String> = listOf(
    "Northbridge Youth", "Harbour Academy", "Valley Wanderers", "Oakridge United",
    "Riverbend Rovers", "Crestwood Athletic", "Eastgate Juniors", "Westview Town",
    "Hillside Academy", "Metro Stars", "Parkland Rovers", "Bridgewater FC",
  )

  data class LeagueWeekSlot(
    val monthNumber: Int,
    val weekNumber: Int,
  )

  /**
   * 28-round academy league calendar (August to May, 4 weeks/month, none in June or July):
   * - August (8): weeks 1, 3 (2 matches)
   * - Sep–Apr (9..12, 1..4): weeks 1, 2, 3 (3 matches/month = 24 matches)
   * - May (5): weeks 1, 3 (2 matches)
   */
  val SEASON_ROUND_SLOTS: List<LeagueWeekSlot> = listOf(
    LeagueWeekSlot(8, 1), LeagueWeekSlot(8, 3),
    LeagueWeekSlot(9, 1), LeagueWeekSlot(9, 2), LeagueWeekSlot(9, 3),
    LeagueWeekSlot(10, 1), LeagueWeekSlot(10, 2), LeagueWeekSlot(10, 3),
    LeagueWeekSlot(11, 1), LeagueWeekSlot(11, 2), LeagueWeekSlot(11, 3),
    LeagueWeekSlot(12, 1), LeagueWeekSlot(12, 2), LeagueWeekSlot(12, 3),
    LeagueWeekSlot(1, 1), LeagueWeekSlot(1, 2), LeagueWeekSlot(1, 3),
    LeagueWeekSlot(2, 1), LeagueWeekSlot(2, 2), LeagueWeekSlot(2, 3),
    LeagueWeekSlot(3, 1), LeagueWeekSlot(3, 2), LeagueWeekSlot(3, 3),
    LeagueWeekSlot(4, 1), LeagueWeekSlot(4, 2), LeagueWeekSlot(4, 3),
    LeagueWeekSlot(5, 1), LeagueWeekSlot(5, 3),
  )

  fun isBreakMonth(monthNumber: Int): Boolean = monthNumber == 6 || monthNumber == 7

  fun hasScheduledMatch(monthNumber: Int, weekNumber: Int): Boolean =
    SEASON_ROUND_SLOTS.any { it.monthNumber == monthNumber && it.weekNumber == weekNumber }

  fun seasonStartYearForDate(currentYear: Int, currentMonth: Int): Int =
    when (currentMonth) {
      in 1..5 -> currentYear - 1
      else -> currentYear
    }

  fun seasonWindowForStart(currentYear: Int, currentMonth: Int): Pair<Int, Boolean> =
    seasonStartYearForDate(currentYear, currentMonth) to (currentMonth in 1..5)

  fun seasonIdFor(startYear: Int, @Suppress("UNUSED_PARAMETER") isFirstHalf: Boolean = true): String =
    "${startYear}_${startYear + 1}"

  fun seasonLabelFor(startYear: Int, @Suppress("UNUSED_PARAMETER") isFirstHalf: Boolean = true): String =
    "$startYear/${((startYear + 1) % 100).toString().padStart(2, '0')}"

  fun leagueMonthsFor(@Suppress("UNUSED_PARAMETER") isFirstHalf: Boolean = true): List<Int> =
    listOf(8, 9, 10, 11, 12, 1, 2, 3, 4, 5)

  fun baseTeamLevelForClub(age: Int, club: ClubDefinition): Int =
    (3.0 + (age - 12) * 1.1 + club.effectiveLevelOffset).roundToInt().coerceIn(1, 25)

  fun generateRivalSquad(
    teamId: String,
    teamLevel: Int,
    age: Int,
    seed: Long,
    excludeUserPosition: Position? = null,
    userPlayer: Player? = null,
  ): List<RivalPlayer> {
    val rng = Random(seed xor (teamId.hashCode().toLong() * 0x9E3779B97F4A7C15UL.toLong()))
    val result = mutableListOf<RivalPlayer>()
    var userInserted = false
    SQUAD_POSITIONS.forEachIndexed { idx, pos ->
      if (userPlayer != null && !userInserted && (pos == excludeUserPosition || (idx == SQUAD_POSITIONS.lastIndex))) {
        result.add(
          RivalPlayer(
            id = USER_PLAYER_ID,
            name = userPlayer.name,
            teamId = teamId,
            position = userPlayer.position,
            age = userPlayer.age,
            strength = teamLevel.coerceIn(1, 25),
            isUser = true,
          )
        )
        userInserted = true
      } else {
        val first = RIVAL_FIRST_NAMES[rng.nextInt(RIVAL_FIRST_NAMES.size)]
        val last = RIVAL_LAST_NAMES[rng.nextInt(RIVAL_LAST_NAMES.size)]
        val strength = (teamLevel + rng.nextInt(-2, 4)).coerceIn(1, 25)
        result.add(
          RivalPlayer(
            id = "${teamId}_p_$idx",
            name = "$first $last",
            teamId = teamId,
            position = pos,
            age = age,
            strength = strength,
            isUser = false,
          )
        )
      }
    }
    return result
  }

  /**
   * Picks player's club + 7 other clubs from the SAME nation and SAME division
   * (zero legacy clubs). For England Tier B, matches the same midGroup
   * (Championship vs League One). If fewer than 8 clubs exist in the division,
   * generates deterministic made-up academy teams in that division.
   */
  fun pickLeagueClubs(
    allClubs: List<ClubDefinition>,
    playerClub: ClubDefinition,
    targetTeamCount: Int = 8,
    seed: Long,
  ): List<ClubDefinition> {
    val rng = Random(seed xor 0x517CC1B727220A95UL.toLong())
    val opponentsNeeded = targetTeamCount - 1
    val sameDivisionOpponents =
      allClubs
        .filter { club ->
          !club.legacy &&
            club.id != playerClub.id &&
            club.nationId == playerClub.nationId &&
            club.tier == playerClub.tier &&
            (playerClub.nationId != "england" || playerClub.tier != ClubTier.B || club.midGroup == playerClub.midGroup)
        }
        .distinctBy { it.id }
        .shuffled(rng)
        .take(opponentsNeeded)
        .toMutableList()

    if (sameDivisionOpponents.size < opponentsNeeded) {
      val usedNames = (allClubs.map { it.name } + playerClub.name).toMutableSet()
      val divTag =
        if (playerClub.nationId == "england" && playerClub.tier == ClubTier.B) {
          "${playerClub.tier.name}_${playerClub.midGroup ?: 1}"
        } else {
          playerClub.tier.name
        }
      var syntheticIdx = 1
      for (candidateName in SYNTHETIC_CLUB_NAMES) {
        if (sameDivisionOpponents.size >= opponentsNeeded) break
        val finalName =
          if (candidateName !in usedNames) {
            candidateName
          } else {
            "$candidateName Academy"
          }
        if (finalName in usedNames) continue
        usedNames.add(finalName)
        sameDivisionOpponents.add(
          ClubDefinition(
            id = "acad_gen_${playerClub.nationId}_${divTag}_${syntheticIdx++}",
            name = finalName,
            nationId = playerClub.nationId,
            tier = playerClub.tier,
            midGroup = playerClub.midGroup,
            levelOffset = playerClub.levelOffset,
            legacy = false,
          )
        )
      }
      while (sameDivisionOpponents.size < opponentsNeeded) {
        val fallbackName = "${playerClub.tier.name} Academy $syntheticIdx"
        sameDivisionOpponents.add(
          ClubDefinition(
            id = "acad_gen_${playerClub.nationId}_${divTag}_${syntheticIdx++}",
            name = fallbackName,
            nationId = playerClub.nationId,
            tier = playerClub.tier,
            midGroup = playerClub.midGroup,
            levelOffset = playerClub.levelOffset,
            legacy = false,
          )
        )
      }
    }

    return listOf(playerClub) + sameDivisionOpponents.take(opponentsNeeded)
  }

  fun generateRoundSlots(totalRounds: Int): List<LeagueWeekSlot> {
    val months = listOf(8, 9, 10, 11, 12, 1, 2, 3, 4, 5)
    val weeks = listOf(1, 2, 3, 4)
    val allSlots = mutableListOf<LeagueWeekSlot>()
    for (m in months) {
      for (w in weeks) {
        allSlots.add(LeagueWeekSlot(m, w))
      }
    }
    if (totalRounds <= allSlots.size) {
      val step = allSlots.size.toDouble() / totalRounds.toDouble()
      return (0 until totalRounds).map { idx -> allSlots[(idx * step).toInt().coerceIn(0, allSlots.lastIndex)] }
    } else {
      val result = mutableListOf<LeagueWeekSlot>()
      var idx = 0
      while (result.size < totalRounds) {
        result.add(allSlots[idx % allSlots.size])
        idx++
      }
      return result
    }
  }

  /**
   * Builds an academy or senior league season using the circle round-robin algorithm.
   * When [useAgeGroupLeagueSize] or [isSenior] is true:
   * U13, U15, U16: 12 clubs, double round-robin (22 matches).
   * U19: 16 clubs, double round-robin (30 matches).
   * U21 & Senior: 20 clubs, double round-robin (38 matches).
   * Otherwise (legacy): 8 clubs, 28 matches (112 fixtures).
   */
  fun createLeagueSeason(
    save: SaveGame,
    allClubs: List<ClubDefinition>,
    playerClub: ClubDefinition,
    startYear: Int,
    isMidSeasonJanJoin: Boolean = false,
    seed: Long,
    ageGroup: AgeGroup? = null,
    isSenior: Boolean = false,
    customTargetTeamCount: Int? = null,
    useAgeGroupLeagueSize: Boolean = false,
  ): LeagueSeasonRecord {
    val isLegacy = !useAgeGroupLeagueSize && !isSenior && customTargetTeamCount == null
    val targetGroup = ageGroup ?: save.effectivePlayingAgeGroup
    val strengthAge = if (isSenior) 24 else AgeGroup.effectiveStrengthAge(save.player.age, targetGroup)
    val targetTeamCount =
      customTargetTeamCount ?: if (isLegacy) {
        8
      } else if (isSenior) {
        val divCount = allClubs.count { !it.legacy && it.nationId == playerClub.nationId && it.tier == playerClub.tier }
        if (divCount >= 12) divCount else 20
      } else {
        when (targetGroup) {
          AgeGroup.U13, AgeGroup.U15, AgeGroup.U16 -> 12
          AgeGroup.U19 -> 16
          AgeGroup.U21 -> 20
        }
      }

    val clubs = pickLeagueClubs(allClubs, playerClub, targetTeamCount = targetTeamCount, seed = seed)
    val clubIds = clubs.map { it.id }
    val clubNames = clubs.associate { it.id to it.name }
    val clubTiers = clubs.associate { it.id to it.tier }

    // Circle method round-robin.
    val rotatingIds = if (clubIds.size % 2 == 0) clubIds else clubIds + "BYE"
    val n = rotatingIds.size
    val half = n / 2
    val baseRounds = mutableListOf<List<Pair<String, String>>>()
    var order = rotatingIds
    for (r in 0 until n - 1) {
      val pairings = mutableListOf<Pair<String, String>>()
      for (i in 0 until half) {
        val a = order[i]
        val b = order[n - 1 - i]
        if (a != "BYE" && b != "BYE") {
          val pair = if ((r + i) % 2 == 0) a to b else b to a
          pairings.add(pair)
        }
      }
      baseRounds.add(pairings)
      order = listOf(order[0], order.last()) + order.subList(1, n - 1)
    }

    val totalCycles = if (isLegacy) 4 else 2
    val totalRoundsCount = (clubIds.size - 1) * totalCycles
    val roundSlots = if (isLegacy) SEASON_ROUND_SLOTS else generateRoundSlots(totalRoundsCount)

    val fixtures = mutableListOf<LeagueFixture>()
    var matchCounter = 1
    val seasonId = seasonIdFor(startYear)
    var roundIndex = 0
    repeat(totalCycles) { cycle ->
      val flip = cycle % 2 == 1
      for (round in baseRounds) {
        if (roundIndex >= roundSlots.size) break
        val slot = roundSlots[roundIndex]
        val calYear = if (slot.monthNumber >= 8) startYear else startYear + 1
        val monthDate = "%04d-%02d-01".format(calYear, slot.monthNumber)
        for ((h, a) in round) {
          val homeId = if (flip) a else h
          val awayId = if (flip) h else a
          fixtures.add(
            LeagueFixture(
              matchId = "${seasonId}_m_${matchCounter++}",
              roundIndex = roundIndex,
              monthNumber = slot.monthNumber,
              weekNumber = slot.weekNumber,
              monthDate = monthDate,
              homeClubId = homeId,
              awayClubId = awayId,
            )
          )
        }
        roundIndex++
      }
    }

    val allPlayers =
      clubs.flatMap { club ->
        val level = baseTeamLevelForClub(strengthAge, club)
        val isPlayerClub = club.id == playerClub.id
        generateRivalSquad(
          teamId = club.id,
          teamLevel = level,
          age = strengthAge,
          seed = seed,
          excludeUserPosition = if (isPlayerClub) save.player.position else null,
          userPlayer = if (isPlayerClub) save.player else null,
        )
      }
    val userStats = allPlayers.firstOrNull { it.isUser } ?: RivalPlayer(
      id = USER_PLAYER_ID,
      name = save.player.name,
      teamId = playerClub.id,
      position = save.player.position,
      age = save.player.age,
      strength = baseTeamLevelForClub(strengthAge, playerClub),
      isUser = true,
    )

    val initialTable =
      computeTable(clubIds = clubIds, clubNames = clubNames, fixtures = fixtures)

    var season = LeagueSeasonRecord(
      seasonId = seasonId,
      seasonLabel = seasonLabelFor(startYear),
      startYear = startYear,
      isFirstHalf = !isMidSeasonJanJoin,
      isMidSeasonJanJoin = isMidSeasonJanJoin,
      clubIds = clubIds,
      clubNames = clubNames,
      clubTiers = clubTiers,
      fixtures = fixtures,
      table = initialTable,
      playerStats = userStats,
      allPlayers = allPlayers,
      awardWinners = emptyMap(),
      awardStandings = emptyList(),
      completed = false,
      ageGroup = if (isSenior) null else targetGroup,
    )

    if (isMidSeasonJanJoin) {
      val preJanFixtures = season.fixtures.filter { it.monthNumber in 8..12 }
      for (fx in preJanFixtures) {
        season =
          recordLeagueFixtureResult(
            season = season,
            matchId = fx.matchId,
            userStatLine = null,
            seed = seed xor fx.roundIndex.toLong(),
          )
      }
    }

    return season
  }

  /**
   * Computes sorted league table directly from played fixtures.
   * Sort: points DESC, goalDifference DESC, goalsFor DESC, clubName ASC.
   */
  fun computeTable(
    clubIds: List<String>,
    clubNames: Map<String, String>,
    fixtures: List<LeagueFixture>,
  ): List<LeagueTableEntry> {
    data class Acc(
      var played: Int = 0,
      var won: Int = 0,
      var drawn: Int = 0,
      var lost: Int = 0,
      var gf: Int = 0,
      var ga: Int = 0,
      val results: MutableList<String> = mutableListOf(),
    )
    val accs = clubIds.associateWith { Acc() }
    val playedFixtures = fixtures.filter { it.played }.sortedBy { it.roundIndex }
    for (fx in playedFixtures) {
      val home = accs[fx.homeClubId]
      val away = accs[fx.awayClubId]
      if (home != null) {
        home.played++
        home.gf += fx.homeGoals
        home.ga += fx.awayGoals
        when {
          fx.homeGoals > fx.awayGoals -> { home.won++; home.results.add("W") }
          fx.homeGoals == fx.awayGoals -> { home.drawn++; home.results.add("D") }
          else -> { home.lost++; home.results.add("L") }
        }
      }
      if (away != null) {
        away.played++
        away.gf += fx.awayGoals
        away.ga += fx.homeGoals
        when {
          fx.awayGoals > fx.homeGoals -> { away.won++; away.results.add("W") }
          fx.awayGoals == fx.homeGoals -> { away.drawn++; away.results.add("D") }
          else -> { away.lost++; away.results.add("L") }
        }
      }
    }

    return clubIds.map { id ->
      val a = accs[id] ?: Acc()
      LeagueTableEntry(
        clubId = id,
        clubName = clubNames[id] ?: id,
        played = a.played,
        won = a.won,
        drawn = a.drawn,
        lost = a.lost,
        goalsFor = a.gf,
        goalsAgainst = a.ga,
        goalDifference = a.gf - a.ga,
        points = a.won * 3 + a.drawn,
        lastFive = a.results.takeLast(5),
      )
    }.sortedWith(
      compareByDescending<LeagueTableEntry> { it.points }
        .thenByDescending { it.goalDifference }
        .thenByDescending { it.goalsFor }
        .thenBy { it.clubName }
    )
  }

  /**
   * Generates a Poisson-distributed goal count for simulated matches, matching MatchEngine's feel.
   */
  fun sampleGoals(expected: Double, rng: Random): Int {
    val lambda = expected.coerceIn(0.25, 4.2)
    val l = exp(-lambda)
    var k = 0
    var p = 1.0
    do {
      k++
      p *= rng.nextDouble()
    } while (p > l && k < 9)
    return (k - 1).coerceIn(0, 8)
  }

  internal fun goalWeight(player: RivalPlayer): Double {
    val posW =
      when (MomentGroup.fromPosition(player.position)) {
        MomentGroup.ATT -> 5.0
        MomentGroup.WIDE -> 3.0
        MomentGroup.MID -> if (player.position == Position.CAM) 3.0 else 1.5
        MomentGroup.DEF -> 0.7
        MomentGroup.GK -> 0.05
      }
    return posW * (0.5 + player.strength / 14.0)
  }

  internal fun assistWeight(player: RivalPlayer): Double {
    val posW =
      when (player.position) {
        Position.CAM, Position.CM -> 4.0
        Position.LM, Position.RM, Position.LW, Position.RW -> 3.6
        Position.ST -> 2.2
        Position.LB, Position.RB -> 2.0
        Position.CDM -> 1.6
        Position.CB -> 0.7
        Position.GK -> 0.1
      }
    return posW * (0.5 + player.strength / 14.0)
  }

  internal fun pickWeighted(pool: List<RivalPlayer>, weightFn: (RivalPlayer) -> Double, rng: Random): RivalPlayer {
    val total = pool.sumOf(weightFn)
    if (total <= 0.0) return pool[rng.nextInt(pool.size)]
    var r = rng.nextDouble() * total
    for (p in pool) {
      r -= weightFn(p)
      if (r <= 0.0) return p
    }
    return pool.last()
  }

  data class SimulatedMatchOutcome(
    val homeGoals: Int,
    val awayGoals: Int,
    val homeScorers: List<String>,
    val homeAssisters: List<String>,
    val awayScorers: List<String>,
    val awayAssisters: List<String>,
    val playerLines: List<MatchPlayerStatLine>,
  )

  /**
   * Simulates detailed player stats for a match given its exact score.
   * Guarantees: homeScorers.size == homeGoals and awayScorers.size == awayGoals.
   * When [userStatLine] is provided, user stats come strictly from their played/simmed match.
   */
  fun simulateMatchDetails(
    homeSquad: List<RivalPlayer>,
    awaySquad: List<RivalPlayer>,
    homeGoals: Int,
    awayGoals: Int,
    rng: Random,
    userStatLine: MatchPlayerStatLine? = null,
    userIsHome: Boolean = true,
    knownHomeScorers: List<String>? = null,
    knownHomeAssisters: List<String>? = null,
    knownAwayScorers: List<String>? = null,
    knownAwayAssisters: List<String>? = null,
  ): SimulatedMatchOutcome {
    fun buildTeamLines(
      squad: List<RivalPlayer>,
      teamGoals: Int,
      oppGoals: Int,
      withUser: Boolean,
      knownScorers: List<String>?,
      knownAssisters: List<String>?,
    ): Triple<List<String>, List<String>, List<MatchPlayerStatLine>> {
      val rivals = squad.filterNot { it.isUser }
      val scorers = mutableListOf<String>()
      val assisters = mutableListOf<String>()
      val goalCount = mutableMapOf<String, Int>()
      val assistCount = mutableMapOf<String, Int>()

      val userGoalsUsed = if (withUser && userStatLine != null) userStatLine.goals.coerceIn(0, teamGoals) else 0
      val userAssistsUsed = if (withUser && userStatLine != null) userStatLine.assists.coerceIn(0, teamGoals) else 0
      var userGoalsCredited = userGoalsUsed
      var userAssistsCredited = userAssistsUsed

      if (knownScorers != null) {
        userGoalsCredited = 0
        for (name in knownScorers) {
          scorers.add(name)
          if (withUser && userStatLine != null && name == userStatLine.playerName && userGoalsCredited < userGoalsUsed) {
            userGoalsCredited += 1
            goalCount[userStatLine.playerId] = (goalCount[userStatLine.playerId] ?: 0) + 1
          } else {
            val teammate = rivals.firstOrNull { it.name == name }
            if (teammate != null) {
              goalCount[teammate.id] = (goalCount[teammate.id] ?: 0) + 1
            }
          }
        }
      } else {
        if (withUser && userStatLine != null && userGoalsUsed > 0) {
          repeat(userGoalsUsed) { scorers.add(userStatLine.playerName) }
          goalCount[userStatLine.playerId] = userGoalsUsed
        }

        val remainingGoals = (teamGoals - userGoalsUsed).coerceAtLeast(0)
        val pickedNonUserScorers = mutableListOf<RivalPlayer>()
        repeat(remainingGoals) {
          val scorer = if (rivals.isNotEmpty()) pickWeighted(rivals, ::goalWeight, rng) else squad.first()
          scorers.add(scorer.name)
          pickedNonUserScorers.add(scorer)
          goalCount[scorer.id] = (goalCount[scorer.id] ?: 0) + 1
        }

        if (knownAssisters == null) {
          if (withUser && userStatLine != null && userAssistsUsed > 0) {
            repeat(userAssistsUsed) { assisters.add(userStatLine.playerName) }
            assistCount[userStatLine.playerId] = userAssistsUsed
          }

          val remainingAssistsCap = (teamGoals - userAssistsUsed).coerceAtLeast(0)
          for (idx in 0 until remainingAssistsCap) {
            if (rng.nextDouble() < 0.78 && rivals.isNotEmpty()) {
              val scorerForGoal = pickedNonUserScorers.getOrNull(idx)
              val pool =
                if (scorerForGoal != null && rivals.size > 1) {
                  rivals.filterNot { it.id == scorerForGoal.id }
                } else {
                  rivals
                }
              val assist = pickWeighted(pool, ::assistWeight, rng)
              assisters.add(assist.name)
              assistCount[assist.id] = (assistCount[assist.id] ?: 0) + 1
            }
          }
        }
      }

      if (knownAssisters != null) {
        userAssistsCredited = 0
        for (name in knownAssisters) {
          assisters.add(name)
          if (withUser && userStatLine != null && name == userStatLine.playerName && userAssistsCredited < userAssistsUsed) {
            userAssistsCredited += 1
            assistCount[userStatLine.playerId] = (assistCount[userStatLine.playerId] ?: 0) + 1
          } else {
            val teammate = rivals.firstOrNull { it.name == name }
            if (teammate != null) {
              assistCount[teammate.id] = (assistCount[teammate.id] ?: 0) + 1
            }
          }
        }
      } else if (knownScorers != null) {
        if (withUser && userStatLine != null && userAssistsUsed > 0) {
          repeat(userAssistsUsed) { assisters.add(userStatLine.playerName) }
          assistCount[userStatLine.playerId] = userAssistsUsed
        }
      }

      val avgStr = if (squad.isEmpty()) 10.0 else squad.map { it.strength }.average()
      val lines =
        squad.map { p ->
          if (withUser && p.isUser && userStatLine != null) {
            userStatLine.copy(goals = userGoalsCredited, assists = userAssistsCredited)
          } else if (p.isUser) {
            // Unselected / rested user does NOT receive fabricated stats!
            MatchPlayerStatLine(
              playerId = p.id,
              playerName = p.name,
              teamId = p.teamId,
              position = p.position,
              rating = 0.0,
              started = false,
              isUser = true,
            )
          } else {
            val g = goalCount[p.id] ?: 0
            val a = assistCount[p.id] ?: 0
            val group = MomentGroup.fromPosition(p.position)
            val tackles =
              when (group) {
                MomentGroup.DEF -> rng.nextInt(1, 5) + (if (p.strength > avgStr + 1) 1 else 0)
                MomentGroup.MID -> rng.nextInt(0, 4)
                MomentGroup.WIDE, MomentGroup.ATT -> rng.nextInt(0, 2)
                MomentGroup.GK -> 0
              }
            val saves =
              if (group == MomentGroup.GK) {
                (rng.nextInt(1, 6) + (oppGoals / 2) + (if (p.strength > avgStr) 1 else 0)).coerceAtLeast(0)
              } else {
                0
              }
            val rawRating =
              6.0 +
                (teamGoals - oppGoals) * 0.25 +
                g * 0.65 +
                a * 0.45 +
                tackles * 0.08 +
                saves * 0.12 +
                (if (group.isDefensive && oppGoals == 0) 0.4 else 0.0) +
                (p.strength - avgStr) * 0.08 +
                (rng.nextDouble() * 1.1 - 0.55)
            val rounded = ((rawRating.coerceIn(4.0, 9.8)) * 10.0).roundToInt() / 10.0
            MatchPlayerStatLine(
              playerId = p.id,
              playerName = p.name,
              teamId = p.teamId,
              position = p.position,
              goals = g,
              assists = a,
              tackles = tackles,
              saves = saves,
              rating = rounded,
              started = true,
              isUser = false,
            )
          }
        }

      return Triple(scorers, assisters, lines)
    }

    val (hScorers, hAssisters, hLines) =
      buildTeamLines(
        squad = homeSquad,
        teamGoals = homeGoals,
        oppGoals = awayGoals,
        withUser = userIsHome && userStatLine != null,
        knownScorers = knownHomeScorers,
        knownAssisters = knownHomeAssisters,
      )
    val (aScorers, aAssisters, aLines) =
      buildTeamLines(
        squad = awaySquad,
        teamGoals = awayGoals,
        oppGoals = homeGoals,
        withUser = !userIsHome && userStatLine != null,
        knownScorers = knownAwayScorers,
        knownAssisters = knownAwayAssisters,
      )

    return SimulatedMatchOutcome(
      homeGoals = homeGoals,
      awayGoals = awayGoals,
      homeScorers = hScorers,
      homeAssisters = hAssisters,
      awayScorers = aScorers,
      awayAssisters = aAssisters,
      playerLines = hLines + aLines,
    )
  }

  private fun applyMatchLinesToPlayers(
    players: List<RivalPlayer>,
    lines: List<MatchPlayerStatLine>,
    cleanSheetTeamIds: Set<String>,
  ): List<RivalPlayer> {
    val lineById = lines.associateBy { it.playerId }
    return players.map { p ->
      val line = lineById[p.id] ?: return@map p
      if (p.isUser && line.rating <= 0.0) return@map p // Unselected user did not play
      val isDefOrGk = MomentGroup.fromPosition(p.position).isDefensive
      val csAdd = if (isDefOrGk && p.teamId in cleanSheetTeamIds) 1 else 0
      p.copy(
        appearances = p.appearances + 1,
        starts = p.starts + if (line.started) 1 else 0,
        goals = p.goals + line.goals,
        assists = p.assists + line.assists,
        tackles = p.tackles + line.tackles,
        saves = p.saves + line.saves,
        ratingSum = p.ratingSum + line.rating,
        ratingCount = p.ratingCount + 1,
        cleanSheets = p.cleanSheets + csAdd,
      )
    }
  }

  /**
   * Simulates a single league fixture (either user-played with exact user stats,
   * unselected where user gets no stats and team still plays, or AI vs AI).
   */
  fun recordLeagueFixtureResult(
    season: LeagueSeasonRecord,
    matchId: String,
    homeGoalsOverride: Int? = null,
    awayGoalsOverride: Int? = null,
    userStatLine: MatchPlayerStatLine? = null,
    userIsHome: Boolean = true,
    seed: Long,
    knownHomeScorers: List<String>? = null,
    knownHomeAssisters: List<String>? = null,
    knownAwayScorers: List<String>? = null,
    knownAwayAssisters: List<String>? = null,
  ): LeagueSeasonRecord {
    val idx = season.fixtures.indexOfFirst { it.matchId == matchId }
    if (idx < 0) return season
    val fx = season.fixtures[idx]
    if (fx.played) return season // Never reroll!

    val rng = Random(seed xor (matchId.hashCode().toLong() * 0xBF58476D1CE4E5B9UL.toLong()))
    val homeSquad = season.allPlayers.filter { it.teamId == fx.homeClubId }
    val awaySquad = season.allPlayers.filter { it.teamId == fx.awayClubId }

    fun formModFor(clubId: String): Double {
      val last5 = season.table.firstOrNull { it.clubId == clubId }?.lastFive.orEmpty()
      if (last5.isEmpty()) return 0.0
      val pts = last5.sumOf { if (it == "W") 1.0 else if (it == "L") -1.0 else 0.0 } / last5.size
      return (pts * MatchStrengthEngine.FORM_MOD_LIMIT).coerceIn(-MatchStrengthEngine.FORM_MOD_LIMIT, MatchStrengthEngine.FORM_MOD_LIMIT)
    }

    val outcome: SimulatedMatchOutcome =
      if (homeGoalsOverride == null && awayGoalsOverride == null) {
        val homeLineup =
          MatchStrengthEngine.selectMatchdaySquadFromRivals(
            rivals = homeSquad,
            formation = FormationStyle.forClub(fx.homeClubId),
            fallbackTargetStrength = if (homeSquad.isEmpty()) 10 else homeSquad.map { it.strength }.average().roundToInt(),
            teamId = fx.homeClubId,
          )
        val awayLineup =
          MatchStrengthEngine.selectMatchdaySquadFromRivals(
            rivals = awaySquad,
            formation = FormationStyle.forClub(fx.awayClubId),
            fallbackTargetStrength = if (awaySquad.isEmpty()) 10 else awaySquad.map { it.strength }.average().roundToInt(),
            teamId = fx.awayClubId,
          )
        val leagueKeeperBaseline =
          MatchStrengthEngine.leagueStarterKeeperBaselineFromRivals(
            season.allPlayers.groupBy { it.teamId }
          )
        val fullRes =
          MatchStrengthEngine.simulateFullMatch(
            homeClubId = fx.homeClubId,
            awayClubId = fx.awayClubId,
            initialHomeLineup = homeLineup,
            initialAwayLineup = awayLineup,
            rng = rng,
            isNeutralVenue = false,
            homeFormMod = formModFor(fx.homeClubId),
            awayFormMod = formModFor(fx.awayClubId),
            homeTired = fx.roundIndex >= 20 && rng.nextDouble() < 0.12,
            awayTired = fx.roundIndex >= 20 && rng.nextDouble() < 0.12,
            keeperBaseline = leagueKeeperBaseline,
            maxSubs = if (season.ageGroup in setOf(AgeGroup.U13, AgeGroup.U15, AgeGroup.U16)) 9 else 5,
            userStatLine = userStatLine,
            userIsHome = userIsHome,
          )
        SimulatedMatchOutcome(
          homeGoals = fullRes.homeGoals,
          awayGoals = fullRes.awayGoals,
          homeScorers = fullRes.homeScorers,
          homeAssisters = fullRes.homeAssisters,
          awayScorers = fullRes.awayScorers,
          awayAssisters = fullRes.awayAssisters,
          playerLines = fullRes.playerLines,
        )
      } else {
        val homeStr = if (homeSquad.isEmpty()) 10.0 else homeSquad.map { it.strength }.average()
        val awayStr = if (awaySquad.isEmpty()) 10.0 else awaySquad.map { it.strength }.average()
        val hGoals = homeGoalsOverride ?: sampleGoals(1.35 + (homeStr - awayStr) * 0.14, rng)
        val aGoals = awayGoalsOverride ?: sampleGoals(1.15 + (awayStr - homeStr) * 0.14, rng)
        simulateMatchDetails(
          homeSquad = homeSquad,
          awaySquad = awaySquad,
          homeGoals = hGoals,
          awayGoals = aGoals,
          rng = rng,
          userStatLine = userStatLine,
          userIsHome = userIsHome,
          knownHomeScorers = knownHomeScorers,
          knownHomeAssisters = knownHomeAssisters,
          knownAwayScorers = knownAwayScorers,
          knownAwayAssisters = knownAwayAssisters,
        )
      }

    val cleanSheets = mutableSetOf<String>()
    if (outcome.awayGoals == 0) cleanSheets.add(fx.homeClubId)
    if (outcome.homeGoals == 0) cleanSheets.add(fx.awayClubId)

    val updatedPlayers = applyMatchLinesToPlayers(season.allPlayers, outcome.playerLines, cleanSheets)
    val updatedUser = updatedPlayers.firstOrNull { it.isUser } ?: season.playerStats

    val updatedFixture =
      fx.copy(
        homeGoals = outcome.homeGoals,
        awayGoals = outcome.awayGoals,
        played = true,
        homeScorers = outcome.homeScorers,
        homeAssisters = outcome.homeAssisters,
        awayScorers = outcome.awayScorers,
        awayAssisters = outcome.awayAssisters,
        playerStatLines = outcome.playerLines.filterNot { it.isUser && it.rating <= 0.0 },
        playerRating = userStatLine?.rating,
        playerGoals = userStatLine?.goals ?: 0,
        playerAssists = userStatLine?.assists ?: 0,
        playerTackles = userStatLine?.tackles ?: 0,
        playerSaves = userStatLine?.saves ?: 0,
        playerStarted = userStatLine?.started ?: false,
        userPlayed = userStatLine != null,
      )
    val updatedFixtures = season.fixtures.toMutableList().also { it[idx] = updatedFixture }
    val updatedTable = computeTable(season.clubIds, season.clubNames, updatedFixtures)
    val standings =
      computeAwardStandings(
        players = updatedPlayers,
        teamNames = season.clubNames,
        isTournament = false,
        isPro = false,
      )
    val winners = standings.associateNotNull { s -> s.entries.firstOrNull()?.let { s.category to it.playerName } }

    return season.copy(
      fixtures = updatedFixtures,
      table = updatedTable,
      allPlayers = updatedPlayers,
      playerStats = updatedUser,
      awardStandings = standings,
      awardWinners = if (updatedFixtures.all { it.played }) winners else season.awardWinners,
      completed = updatedFixtures.all { it.played },
    )
  }

  private fun <T, K, V> List<T>.associateNotNull(transform: (T) -> Pair<K, V>?): Map<K, V> {
    val map = LinkedHashMap<K, V>()
    for (item in this) {
      val pair = transform(item) ?: continue
      map[pair.first] = pair.second
    }
    return map
  }

  /**
   * Simulates all unplayed fixtures in [roundIndex] except the optional [skipMatchId]
   * (used after the user's fixture resolves so the whole league round stays in sync).
   */
  fun simulateRoundOtherMatches(
    season: LeagueSeasonRecord,
    roundIndex: Int,
    skipMatchId: String? = null,
    seed: Long,
  ): LeagueSeasonRecord {
    var current = season
    val targets = current.fixtures.filter { it.roundIndex == roundIndex && !it.played && it.matchId != skipMatchId }
    for (fx in targets) {
      current = recordLeagueFixtureResult(current, fx.matchId, seed = seed xor fx.roundIndex.toLong())
    }
    return current
  }

  fun finalizeLeagueSeason(season: LeagueSeasonRecord): LeagueSeasonRecord {
    val standings =
      computeAwardStandings(
        players = season.allPlayers,
        teamNames = season.clubNames,
        isTournament = false,
        isPro = false,
      )
    val winners = standings.associateNotNull { s -> s.entries.firstOrNull()?.let { s.category to it.playerName } }
    return season.copy(
      table = computeTable(season.clubIds, season.clubNames, season.fixtures),
      awardStandings = standings,
      awardWinners = winners,
      completed = true,
    )
  }

  /**
   * Computes ranked top-5 award standings with strict tie-breakers:
   * 1. primaryValue DESC
   * 2. matchesPlayed ASC (fewer matches played wins tie)
   * 3. averageRating DESC (higher rating wins tie)
   * 4. playerName ASC (deterministic)
   */
  fun computeAwardStandings(
    players: List<RivalPlayer>,
    teamNames: Map<String, String>,
    isTournament: Boolean,
    isPro: Boolean = false,
  ): List<LeagueAwardStanding> {
    val minMatches = if (isTournament) MIN_TOURNAMENT_AWARD_MATCHES else MIN_SEASON_AWARD_MATCHES
    val eligible = players.filter { it.appearances >= minMatches }

    fun rank(
      pool: List<RivalPlayer>,
      metric: (RivalPlayer) -> Double,
      format: (RivalPlayer) -> String,
    ): List<AwardCandidate> =
      pool
        .sortedWith(
          compareByDescending<RivalPlayer> { metric(it) }
            .thenBy { it.appearances }
            .thenByDescending { it.averageRating }
            .thenBy { it.name }
        )
        .take(5)
        .map { p ->
          AwardCandidate(
            playerId = p.id,
            playerName = p.name,
            teamName = teamNames[p.teamId] ?: p.teamId,
            valueLabel = format(p),
            primaryValue = metric(p),
            matchesPlayed = p.appearances,
            averageRating = p.averageRating,
            isUser = p.isUser,
          )
        }

    val gks = eligible.filter { it.position == Position.GK }
    val defs = eligible.filter { MomentGroup.fromPosition(it.position) == MomentGroup.DEF }

    return if (isTournament) {
      listOf(
        LeagueAwardStanding("Golden Boot", rank(eligible, { it.goals.toDouble() }, { "${it.goals} goals" })),
        LeagueAwardStanding("Playmaker", rank(eligible, { it.assists.toDouble() }, { "${it.assists} assists" })),
        LeagueAwardStanding("Golden Glove", rank(gks, { it.saves.toDouble() }, { "${it.saves} saves" })),
        LeagueAwardStanding("Best Defender", rank(defs, { it.tackles.toDouble() }, { "${it.tackles} tackles" })),
        LeagueAwardStanding("Player of the Tournament", rank(eligible, { it.averageRating }, { "%.2f".format(it.averageRating) })),
      )
    } else {
      val base = mutableListOf(
        LeagueAwardStanding("Top Scorer", rank(eligible, { it.goals.toDouble() }, { "${it.goals} goals" })),
        LeagueAwardStanding("Top Assists", rank(eligible, { it.assists.toDouble() }, { "${it.assists} assists" })),
        LeagueAwardStanding("Golden Glove", rank(gks, { it.saves.toDouble() }, { "${it.saves} saves" })),
        LeagueAwardStanding("Player of the Season", rank(eligible, { it.averageRating }, { "%.2f".format(it.averageRating) })),
      )
      if (isPro) {
        val young = eligible.filter { it.age < 21 }
        base.add(
          LeagueAwardStanding("Young Player", rank(young, { it.averageRating }, { "%.2f".format(it.averageRating) }))
        )
      }
      base
    }
  }

  // ---------- Tournament Rivals, Bracket & History (Prompts 16 & 17) ----------

  fun roundNameForTeamCount(teamCount: Int): String =
    when {
      teamCount <= 2 -> "Final"
      teamCount <= 4 -> "Semi-final"
      teamCount <= 8 -> "Quarter-final"
      else -> "Round of 16"
    }

  fun initializeTournamentBracket(
    userTeamName: String,
    player: Player,
    totalDays: Int,
    seed: Long,
  ): Pair<List<TournamentRivalTeam>, List<String>> {
    val rng = Random(seed xor 0x3C6EF372FE94F82BUL.toLong())
    val bracketSize = (1 shl totalDays.coerceIn(1, 3)).coerceAtLeast(2) // 2, 4, or 8 teams
    val baseLevel = (3.0 + (player.age - 12) * 1.15).roundToInt().coerceIn(2, 22)

    val userTeam =
      TournamentRivalTeam(
        id = "t_team_0",
        name = userTeamName,
        strength = baseLevel,
        players = generateRivalSquad(
          teamId = "t_team_0",
          teamLevel = baseLevel,
          age = player.age,
          seed = seed,
          excludeUserPosition = player.position,
          userPlayer = player,
        ),
      )

    val shuffledNames = RIVAL_TOURNAMENT_NAMES.shuffled(rng)
    val rivalTeams =
      (1 until bracketSize).map { idx ->
        val tid = "t_team_$idx"
        val str = (baseLevel + rng.nextInt(-2, 3)).coerceIn(1, 25)
        TournamentRivalTeam(
          id = tid,
          name = shuffledNames[(idx - 1) % shuffledNames.size],
          strength = str,
          players = generateRivalSquad(
            teamId = tid,
            teamLevel = str,
            age = player.age,
            seed = seed + idx * 31L,
          ),
        )
      }

    val allTeams = listOf(userTeam) + rivalTeams
    return allTeams to allTeams.map { it.id }
  }

  private fun rollShootout(teamAWin: Boolean, rng: Random): Pair<Int, Int> {
    val winScore = rng.nextInt(4, 7)
    val loseScore = (winScore - rng.nextInt(1, 3)).coerceAtLeast(2)
    return if (teamAWin) winScore to loseScore else loseScore to winScore
  }

  /**
   * Resolves the current tournament round:
   * - Updates user's match with exact user stats and rival teammate/opponent stats.
   * - Simulates all other ties in the round.
   * - If the user is eliminated (or withdrew via injury), simulates all remaining rounds
   *   until a champion is crowned so there is always a champion and award winners!
   */
  fun advanceTournamentRoundAndMaybeFinish(
    state: ActiveTournamentState,
    userWonMatch: Boolean,
    userHomeGoals: Int,
    userAwayGoals: Int,
    userShootoutWin: Boolean?,
    userStatLine: MatchPlayerStatLine?,
    userWithdrewInjured: Boolean,
    seed: Long,
  ): ActiveTournamentState {
    if (state.teams.isEmpty() || state.remainingTeamIds.isEmpty()) return state

    val rng = Random(seed xor (state.currentDay.toLong() * 0xD6E8FEB86659FD93UL.toLong()))
    val teamById = state.teams.associateBy { it.id }.toMutableMap()
    val allMatches = state.completedMatches.toMutableList()
    var remaining = state.remainingTeamIds
    var userStats = state.userStats

    fun applyTeamStats(teamId: String, lines: List<MatchPlayerStatLine>, cleanSheet: Boolean) {
      val team = teamById[teamId] ?: return
      val updatedPlayers = applyMatchLinesToPlayers(team.players, lines, if (cleanSheet) setOf(teamId) else emptySet())
      teamById[teamId] = team.copy(players = updatedPlayers)
    }

    fun playPair(
      idA: String,
      idB: String,
      roundName: String,
      overrideWinA: Boolean? = null,
      overrideGoalsA: Int? = null,
      overrideGoalsB: Int? = null,
      overrideShootoutWinA: Boolean? = null,
      overrideUserLine: MatchPlayerStatLine? = null,
    ): String {
      val teamA = teamById[idA] ?: return idB
      val teamB = teamById[idB] ?: return idA
      val gA = overrideGoalsA ?: sampleGoals(1.3 + (teamA.strength - teamB.strength) * 0.14, rng)
      val gB = overrideGoalsB ?: sampleGoals(1.2 + (teamB.strength - teamA.strength) * 0.14, rng)

      val outcome =
        simulateMatchDetails(
          homeSquad = teamA.players,
          awaySquad = teamB.players,
          homeGoals = gA,
          awayGoals = gB,
          rng = rng,
          userStatLine = overrideUserLine,
          userIsHome = true,
        )

      val winnerIsA: Boolean
      var penA: Int? = null
      var penB: Int? = null
      if (outcome.homeGoals > outcome.awayGoals) {
        winnerIsA = overrideWinA ?: true
      } else if (outcome.awayGoals > outcome.homeGoals) {
        winnerIsA = overrideWinA ?: false
      } else {
        winnerIsA = overrideWinA ?: overrideShootoutWinA ?: rng.nextBoolean()
        val (sA, sB) = rollShootout(winnerIsA, rng)
        penA = sA
        penB = sB
      }

      applyTeamStats(idA, outcome.playerLines.filter { it.teamId == idA }, cleanSheet = outcome.awayGoals == 0)
      applyTeamStats(idB, outcome.playerLines.filter { it.teamId == idB }, cleanSheet = outcome.homeGoals == 0)

      allMatches.add(
        TournamentMatchRecord(
          roundName = roundName,
          homeTeam = teamA.name,
          awayTeam = teamB.name,
          homeGoals = outcome.homeGoals,
          awayGoals = outcome.awayGoals,
          shootoutHome = penA,
          shootoutAway = penB,
          scorers = outcome.homeScorers + outcome.awayScorers,
          assisters = outcome.homeAssisters + outcome.awayAssisters,
          playerRating = overrideUserLine?.rating,
          playerGoals = overrideUserLine?.goals ?: 0,
          playerAssists = overrideUserLine?.assists ?: 0,
          playerTackles = overrideUserLine?.tackles ?: 0,
          playerSaves = overrideUserLine?.saves ?: 0,
          playerStarted = overrideUserLine?.started ?: false,
        )
      )
      return if (winnerIsA) idA else idB
    }

    val currentRoundName = roundNameForTeamCount(remaining.size)
    val userTeamId = "t_team_0"
    val nextRoundWinners = mutableListOf<String>()

    var i = 0
    while (i + 1 < remaining.size) {
      val a = remaining[i]
      val b = remaining[i + 1]
      if (a == userTeamId || b == userTeamId) {
        val opponent = if (a == userTeamId) b else a
        val winId =
          playPair(
            idA = userTeamId,
            idB = opponent,
            roundName = currentRoundName,
            overrideWinA = userWonMatch,
            overrideGoalsA = userHomeGoals,
            overrideGoalsB = userAwayGoals,
            overrideShootoutWinA = userShootoutWin,
            overrideUserLine = userStatLine,
          )
        if (userStatLine != null) {
          userStats =
            userStats.copy(
              appearances = userStats.appearances + 1,
              starts = userStats.starts + if (userStatLine.started) 1 else 0,
              goals = userStats.goals + userStatLine.goals,
              assists = userStats.assists + userStatLine.assists,
              tackles = userStats.tackles + userStatLine.tackles,
              saves = userStats.saves + userStatLine.saves,
              ratingSum = userStats.ratingSum + userStatLine.rating,
              ratingCount = userStats.ratingCount + 1,
            )
        }
        nextRoundWinners.add(winId)
      } else {
        nextRoundWinners.add(playPair(a, b, currentRoundName))
      }
      i += 2
    }
    if (remaining.size % 2 == 1) nextRoundWinners.add(remaining.last())

    var finalPos = state.finalPosition
    if (!userWonMatch && remaining.size <= 2) {
      finalPos = "Runner-up"
    } else if (userWonMatch && remaining.size <= 2) {
      finalPos = "Winner"
    } else if (!userWonMatch || userWithdrewInjured) {
      finalPos = currentRoundName
    }

    remaining = nextRoundWinners

    // If user is knocked out or withdrew, simulate all remaining rounds until a champion is crowned!
    val tournamentEndedForUser = !userWonMatch || userWithdrewInjured || remaining.size <= 1
    if (tournamentEndedForUser) {
      while (remaining.size > 1) {
        val rName = roundNameForTeamCount(remaining.size)
        val winners = mutableListOf<String>()
        var j = 0
        while (j + 1 < remaining.size) {
          winners.add(playPair(remaining[j], remaining[j + 1], rName))
          j += 2
        }
        if (remaining.size % 2 == 1) winners.add(remaining.last())
        remaining = winners
      }
    }

    val updatedTeams = state.teams.map { teamById[it.id] ?: it }
    val finalMatch = allMatches.lastOrNull()
    val champName = remaining.firstOrNull()?.let { teamById[it]?.name } ?: state.championName
    val finalScoreText =
      if (finalMatch != null && remaining.size <= 1) {
        val penText =
          if (finalMatch.shootoutHome != null && finalMatch.shootoutAway != null) {
            " (${finalMatch.shootoutHome}–${finalMatch.shootoutAway} pen)"
          } else {
            ""
          }
        "${finalMatch.homeTeam} ${finalMatch.homeGoals}–${finalMatch.awayGoals} ${finalMatch.awayTeam}$penText"
      } else {
        state.finalScore
      }

    val teamNameMap = updatedTeams.associate { it.id to it.name }
    val allPlayers = updatedTeams.flatMap { it.players }
    val standings =
      computeAwardStandings(
        players = allPlayers,
        teamNames = teamNameMap,
        isTournament = true,
      )
    val winnersMap =
      if (remaining.size <= 1) {
        standings.associateNotNull { s -> s.entries.firstOrNull()?.let { s.category to it.playerName } }
      } else {
        emptyMap()
      }

    return state.copy(
      teams = updatedTeams,
      remainingTeamIds = remaining,
      completedMatches = allMatches,
      userStats = userStats,
      finalAwards = winnersMap,
      finalAwardStandings = standings,
      championName = if (remaining.size <= 1) champName else "",
      finalScore = finalScoreText,
      finalPosition = finalPos,
    )
  }

  fun buildHistoryRecord(
    state: ActiveTournamentState,
    monthYear: String,
    age: Int,
  ): TournamentHistoryRecord {
    val allPlayers = state.teams.flatMap { it.players }
    val myTeam = state.teams.firstOrNull { it.id == "t_team_0" }?.players.orEmpty()
    val topScorers =
      allPlayers
        .filter { it.goals > 0 }
        .sortedWith(compareByDescending<RivalPlayer> { it.goals }.thenBy { it.appearances }.thenBy { it.name })
        .take(5)
        .map { StatEntry(it.name, it.goals) }
    val topAssisters =
      allPlayers
        .filter { it.assists > 0 }
        .sortedWith(compareByDescending<RivalPlayer> { it.assists }.thenBy { it.appearances }.thenBy { it.name })
        .take(5)
        .map { StatEntry(it.name, it.assists) }
    val prize =
      when {
        state.wonTrophy -> state.entryFee * 3L
        state.finalPosition == "Runner-up" -> state.entryFee
        else -> 0L
      }
    return TournamentHistoryRecord(
      id = "${state.id}_${state.seed}",
      name = state.name,
      monthYear = monthYear,
      age = age,
      team = state.teamName,
      finalPosition = state.finalPosition.ifBlank { if (state.wonTrophy) "Winner" else "Knocked out" },
      entryFee = state.entryFee,
      prize = prize,
      matches = state.completedMatches,
      myTeamPlayers = myTeam,
      playerStats = state.userStats,
      championName = state.championName,
      finalScore = state.finalScore,
      awardWinners = state.finalAwards,
      awardStandings = state.finalAwardStandings,
      topScorers = topScorers,
      topAssisters = topAssisters,
    )
  }

  fun appendTournamentHistory(
    existing: List<TournamentHistoryRecord>,
    existingTotals: TournamentHistoryTotals,
    record: TournamentHistoryRecord,
  ): Pair<List<TournamentHistoryRecord>, TournamentHistoryTotals> {
    val nextTotals =
      TournamentHistoryTotals(
        played = existingTotals.played + 1,
        won = existingTotals.won + if (record.finalPosition == "Winner") 1 else 0,
        runnersUp = existingTotals.runnersUp + if (record.finalPosition == "Runner-up") 1 else 0,
        totalGoals = existingTotals.totalGoals + record.playerStats.goals,
        totalAssists = existingTotals.totalAssists + record.playerStats.assists,
      )
    val nextList = (listOf(record) + existing).take(MAX_TOURNAMENT_HISTORY)
    return nextList to nextTotals
  }
}
