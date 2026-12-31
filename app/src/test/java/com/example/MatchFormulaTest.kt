package com.example

import com.example.domain.logic.MatchAction
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MatchSituation
import com.example.domain.model.HalfTimeChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFormulaTest {
  @Test
  fun momentsFollowTheFormula() {
    // Team rating 76 (strength 19), defence 60 (strength 15), losing and attacking at kick-off time.
    val situation = MatchSituation(goalDifference = -1, tactic = HalfTimeChoice.TAKE_RISKS)
    assertEquals(11, MatchEngine.attackingMoments(19, 15, situation))
    assertTrue(
      MatchEngine.attackingMoments(20, 8, MatchSituation.KICK_OFF) >
        MatchEngine.attackingMoments(8, 20, MatchSituation.KICK_OFF)
    )
  }

  @Test
  fun repeatedSmallActionsFadeButGoalsDoNot() {
    assertEquals(0.15, MatchAction.DRIBBLE.points(0), 1e-9)
    assertEquals(0.0375, MatchAction.DRIBBLE.points(9), 1e-9)
    assertEquals(1.0, MatchAction.GOAL.points(4), 1e-9)
  }
}
