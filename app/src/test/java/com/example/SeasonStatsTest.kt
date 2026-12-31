package com.example

import com.example.domain.logic.SeasonAwards
import com.example.domain.model.MomentGroup
import com.example.domain.model.PlayerTally
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonStatsTest {
  @Test
  fun `awards follow the season totals`() {
    val strong = PlayerTally(appearances = 20, goals = 25, assists = 3, ratingSum = 160.0)
    assertEquals(
      listOf("Academy Player of the Season", "Academy Golden Boot"),
      SeasonAwards.awardsFor(strong, MomentGroup.ATT),
    )
    assertTrue(SeasonAwards.awardsFor(PlayerTally(appearances = 3, ratingSum = 27.0), MomentGroup.ATT).isEmpty())
  }
}
