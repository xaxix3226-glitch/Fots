package com.example.domain.logic

import com.example.domain.model.AcademyLeague
import com.example.domain.model.ClubDefinition
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.SaveGame
import kotlin.random.Random

/** The academy league table: every club plays each round, whether or not you were picked. */
object AcademyLeagueTable {
  private const val MIN_CLUBS = 6
  private const val MAX_CLUBS = 20

  /** A season runs July to June and is named after the year it ends in. */
  fun seasonOf(isoDate: String): Int {
    val year = isoDate.substring(0, 4).toInt()
    return if (isoDate.substring(5, 7).toInt() > SeasonAwards.SEASON_END_MONTH) year + 1 else year
  }

  /** Your club plus its rivals: same nation and level, widened to the whole nation if too few. */
  fun clubsFor(club: ClubDefinition, all: List<ClubDefinition>): List<ClubDefinition> {
    val nation = all.filter { it.nationId == club.nationId && it.id != club.id }
    val sameLevel = nation.filter { it.tier == club.tier && it.midGroup == club.midGroup }
    val rivals = if (sameLevel.size + 1 >= MIN_CLUBS) sameLevel else nation
    return listOf(club) + rivals.sortedBy { it.name }.take(MAX_CLUBS - 1)
  }

  /** The stored table if it is for this club and season, otherwise a new one on zero points. */
  fun current(save: SaveGame, club: ClubDefinition, all: List<ClubDefinition>, season: Int): AcademyLeague {
    val stored = save.academyLeague
    if (stored != null && stored.clubId == club.id && stored.season == season) return stored
    return AcademyLeague(
      clubId = club.id,
      season = season,
      table = clubsFor(club, all).map { LeagueTableEntry(clubId = it.id, clubName = it.name) },
    )
  }

  /**
   * Plays one round. [result] is your club's real score and opponent when you played the match;
   * without it your club's game is simulated like everyone else's.
   */
  fun playRound(
    league: AcademyLeague,
    all: List<ClubDefinition>,
    age: Int,
    rng: Random,
    result: LeagueResult? = null,
  ): AcademyLeague {
    val rows = league.table.associateBy { it.clubId }.toMutableMap()
    val byId = all.associateBy { it.id }
    fun strength(id: String) = byId[id]?.let { Stage7Engine.clubLevel(age, it) } ?: 0.0
    fun add(homeId: String, awayId: String, home: Int, away: Int) {
      rows[homeId]?.let { rows[homeId] = it.plus(home, away) }
      rows[awayId]?.let { rows[awayId] = it.plus(away, home) }
    }

    val waiting = rows.keys.toMutableList()
    if (result != null) {
      val opponent = league.table.firstOrNull { it.clubName == result.opponentName && it.clubId != league.clubId }
      if (opponent != null) {
        add(league.clubId, opponent.clubId, result.goalsFor, result.goalsAgainst)
        waiting.remove(opponent.clubId)
      } else {
        // Opponent from outside the division: only your own row moves.
        rows[league.clubId]?.let { rows[league.clubId] = it.plus(result.goalsFor, result.goalsAgainst) }
      }
      waiting.remove(league.clubId)
    }
    waiting.shuffle(rng)
    waiting.chunked(2).filter { it.size == 2 }.forEach { (home, away) ->
      val edge = strength(home) - strength(away)
      add(home, away, goals(edge, rng), goals(-edge, rng))
    }

    val table =
      rows.values.sortedWith(
        compareByDescending<LeagueTableEntry> { it.points }
          .thenByDescending { it.goalDifference }
          .thenByDescending { it.goalsFor }
          .thenBy { it.clubName },
      )
    return league.copy(table = table)
  }

  private fun goals(edge: Double, rng: Random): Int {
    val chance = (0.26 + 0.04 * edge).coerceIn(0.06, 0.6)
    return (1..5).count { rng.nextDouble() < chance }
  }

  private fun LeagueTableEntry.plus(scored: Int, conceded: Int): LeagueTableEntry {
    val win = scored > conceded
    val draw = scored == conceded
    return copy(
      played = played + 1,
      won = won + if (win) 1 else 0,
      drawn = drawn + if (draw) 1 else 0,
      lost = lost + if (!win && !draw) 1 else 0,
      goalsFor = goalsFor + scored,
      goalsAgainst = goalsAgainst + conceded,
      goalDifference = goalDifference + scored - conceded,
      points = points + if (win) 3 else if (draw) 1 else 0,
      lastFive = (lastFive + if (win) "W" else if (draw) "D" else "L").takeLast(5),
    )
  }
}

data class LeagueResult(val opponentName: String, val goalsFor: Int, val goalsAgainst: Int)
