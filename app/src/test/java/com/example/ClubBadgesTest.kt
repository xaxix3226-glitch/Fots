package com.example

import com.example.ui.screens.ClubBadges
import org.junit.Assert.assertEquals
import org.junit.Test

class ClubBadgesTest {
  @Test
  fun initialsSkipPrefixAndStayShort() {
    assertEquals("WBA", ClubBadges.initials("West Bromwich Albion"))
    assertEquals("W", ClubBadges.initials("AFC Wimbledon").take(1))
    assertEquals("ARS", ClubBadges.initials("Arsenal"))
  }
}
