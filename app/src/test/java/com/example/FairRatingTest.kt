package com.example

import com.example.domain.logic.MatchEngine
import org.junit.Assert.assertTrue
import org.junit.Test

class FairRatingTest {
  @Test
  fun easySuccessIsWorthLessThanAHardOne() {
    val easy = MatchEngine.momentRatingDelta(isBig = true, succeeded = true, successPercent = 90)
    val hard = MatchEngine.momentRatingDelta(isBig = true, succeeded = true, successPercent = 30)
    assertTrue(easy <= 0.31)
    assertTrue(hard >= 1.0)
  }

  @Test
  fun failingAnEasyOneCostsMore() {
    val easy = MatchEngine.momentRatingDelta(isBig = false, succeeded = false, successPercent = 90)
    val hard = MatchEngine.momentRatingDelta(isBig = false, succeeded = false, successPercent = 30)
    assertTrue(easy < hard)
  }
}
