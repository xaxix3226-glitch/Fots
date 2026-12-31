package com.example

import com.example.domain.logic.AcademyLeagueTable
import com.example.domain.logic.LeagueResult
import com.example.domain.model.AcademyLeague
import com.example.domain.model.LeagueTableEntry
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class AcademyLeagueTest {
  private fun empty() =
    AcademyLeague("c0", 2027, (0..7).map { LeagueTableEntry(clubId = "c$it", clubName = "Club $it") })

  @Test
  fun roundUsesYourRealResultAndEveryClubPlays() {
    val league =
      AcademyLeagueTable.playRound(empty(), emptyList(), 15, Random(1), LeagueResult("Club 3", 4, 1))
    val mine = league.table.first { it.clubId == "c0" }
    val opponent = league.table.first { it.clubId == "c3" }
    assertEquals(3, mine.points)
    assertEquals(3, mine.goalDifference)
    assertEquals(1, opponent.lost)
    assertEquals(List(8) { 1 }, league.table.map { it.played })
    assertEquals(league.table.sumOf { it.goalsFor }, league.table.sumOf { it.goalsAgainst })
  }

  @Test
  fun seasonTurnsOverInJuly() {
    assertEquals(2027, AcademyLeagueTable.seasonOf("2026-07-01"))
    assertEquals(2027, AcademyLeagueTable.seasonOf("2027-06-01"))
  }
}
