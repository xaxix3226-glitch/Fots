package com.example

import com.example.domain.model.AcademyLeague
import com.example.domain.model.AcademyTier
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.DrillGrade
import com.example.domain.model.DrillProgressState
import com.example.domain.model.DrillSlotState
import com.example.domain.model.FamilyWealth
import com.example.domain.model.LeagueFixture
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.StrikerDrillType
import com.example.ui.screens.firstUnplayedStrikerDrill
import com.example.ui.screens.formDisplayFor
import com.example.ui.screens.latestUnreadPreviewFor
import com.example.ui.screens.leagueWindowFor
import com.example.ui.screens.moraleLabelFor
import com.example.ui.screens.nextMatchSummaryFor
import com.example.ui.screens.thisMonthSummaryFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSummaryBuilderTest {
  private fun attrs(): PlayerAttributes {
    val v = AttributeValue(10, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(v, v, v, v),
      passingAndSetPieces = PassingAndSetPiecesAttributes(v, v, v, v, v, v),
      attacking = AttackingAttributes(v, v),
      defending = DefendingAttributes(v, v, v, v),
      speed = SpeedAttributes(v, v, v, v),
      powerAndFitness = PowerAndFitnessAttributes(v, v, v, v),
      mentality = MentalityAttributes(v, v, v, v, v, v, v, v),
      goalkeeping = null,
    )
  }

  private fun baseSave(
    position: Position = Position.ST,
    plan: MonthlyPlan = MonthlyPlan(drill1Points = 5, drill2Points = 5, restPoints = 5),
    drillProgress: DrillProgressState = DrillProgressState(),
    ratings: List<Double> = emptyList(),
  ): SaveGame =
    SaveGame(
      savedAtIso = "2027-08-01T00:00:00Z",
      player =
        Player(
          firstName = "Sam",
          lastName = "Dube",
          nationalityId = "south_africa",
          hometown = "Cape Town",
          position = position,
          archetypeId = "poacher",
          specialSkills = emptyList(),
          age = 12,
          gameDate = "2027-08-01",
          attributes = attrs(),
          hiddenGrowthRate = 1.0,
          energy = 75,
          happiness = 65,
          school = 70,
          reputation = 15,
          hiddenScoutVisibility = 10,
          money = 10L,
          familyWealth = FamilyWealth.COMFORTABLE,
          academyTier = AcademyTier.MID,
        ),
      trainingPlan = plan,
      drillProgress = drillProgress,
      recentMatchRatings = ratings,
      clubId = "club_b",
    )

  @Test
  fun moraleAndFormLabels_useRealSaveData() {
    assertEquals("Great", moraleLabelFor(80))
    assertEquals("Good", moraleLabelFor(60))
    assertEquals("Okay", moraleLabelFor(40))
    assertEquals("Low", moraleLabelFor(20))

    assertEquals("-", formDisplayFor(baseSave(ratings = emptyList())))
    assertEquals("7.1", formDisplayFor(baseSave(ratings = listOf(7.0, 7.2))))
  }

  @Test
  fun leagueWindowFor_showsSurroundingTeamsAndHandlesEdges() {
    val table =
      listOf(
        LeagueTableEntry("c1", "Northgate", points = 15),
        LeagueTableEntry("c2", "Riverside", points = 13),
        LeagueTableEntry("c3", "United", points = 11),
        LeagueTableEntry("c4", "Athletic", points = 8),
      )

    val top = leagueWindowFor(table, "c1")
    assertEquals(listOf(1, 2, 3), top.map { it.rank })
    assertTrue(top.first().isMe)

    val mid = leagueWindowFor(table, "c2")
    assertEquals(listOf("Northgate", "Riverside", "United"), mid.map { it.clubName })
    assertTrue(mid[1].isMe)

    val bottom = leagueWindowFor(table, "c4")
    assertEquals(listOf(2, 3, 4), bottom.map { it.rank })
    assertTrue(bottom.last().isMe)

    assertTrue(leagueWindowFor(emptyList(), "c1").isEmpty())
    assertTrue(leagueWindowFor(table, null).isEmpty())
  }

  @Test
  fun thisMonthAndNextMatch_reflectRealDrillsAndFixtures() {
    val strikerSave =
      baseSave(
        position = Position.ST,
        plan = MonthlyPlan(drill1Points = 5, drill2Points = 5, restPoints = 5),
        drillProgress =
          DrillProgressState(
            monthlySlots =
              listOf(
                DrillSlotState(StrikerDrillType.FINISHING, level = 2),
                DrillSlotState(StrikerDrillType.CONES, level = 1, grade = DrillGrade.SKIP),
              )
          ),
      )
    val strikerSummary = thisMonthSummaryFor(strikerSave)
    assertEquals("Finishing · Cones", strikerSummary.title)
    assertEquals("15 of 15 points set", strikerSummary.subtitle)

    val midSave =
      baseSave(
        position = Position.CM,
        plan =
          MonthlyPlan(
            drill1Points = 5,
            drill1Group = AttributeGroup.PASSING_AND_SET_PIECES,
            restPoints = 10,
          ),
      )
    val midSummary = thisMonthSummaryFor(midSave)
    assertEquals(AttributeGroup.PASSING_AND_SET_PIECES.displayName, midSummary.title)
    assertEquals("15 of 15 points set", midSummary.subtitle)

    val club = ClubDefinition("club_b", "Riverside", "south_africa", ClubTier.B)
    val season =
      LeagueSeasonRecord(
        seasonLabel = "2027/28",
        clubIds = listOf("club_a", "club_b"),
        clubNames = mapOf("club_a" to "United", "club_b" to "Riverside"),
        fixtures =
          listOf(
            LeagueFixture("m1", monthDate = "2027-08-01", homeClubId = "club_b", awayClubId = "club_a", played = false)
          ),
        table =
          listOf(
            LeagueTableEntry("club_b", "Riverside", points = 13, lastFive = listOf("W", "W", "W", "D", "D"))
          ),
        playerStats = RivalPlayer("p1", "Sam Dube", "club_b", Position.ST, age = 12, strength = 10, isUser = true),
      )
    val league = AcademyLeague("club_b", 2027, season.table)
    val next = nextMatchSummaryFor(strikerSave.copy(leagueSeason = season), club, league)
    assertEquals("United (H)", next.headline)
    assertEquals("Academy League", next.competition)
    assertEquals("WWWDD", next.lastFive)
    assertNull(latestUnreadPreviewFor(strikerSave))
  }

  @Test
  fun firstUnplayedStrikerDrill_detectsOnlyUnplayedAssignedSlots() {
    val unplayedSave =
      baseSave(
        position = Position.ST,
        plan = MonthlyPlan(drill1Points = 5, drill2Points = 4, restPoints = 6),
        drillProgress =
          DrillProgressState(
            monthlySlots =
              listOf(
                DrillSlotState(StrikerDrillType.FINISHING, level = 2, grade = DrillGrade.A),
                DrillSlotState(StrikerDrillType.CONES, level = 1, grade = null),
              )
          ),
      )
    val prompt = firstUnplayedStrikerDrill(unplayedSave)
    assertNotNull(prompt)
    assertEquals(1, prompt!!.slotIndex)
    assertEquals(StrikerDrillType.CONES, prompt.drillType)
    assertEquals(1, prompt.allUnplayedSlots.size)

    // 0 points on an unplayed drill must not prompt.
    val zeroPts = unplayedSave.copy(trainingPlan = MonthlyPlan(drill1Points = 5, drill2Points = 0, restPoints = 10))
    assertNull(firstUnplayedStrikerDrill(zeroPts))

    // Non-striker must not prompt.
    val cmSave = unplayedSave.copy(player = unplayedSave.player.copy(position = Position.CM))
    assertNull(firstUnplayedStrikerDrill(cmSave))
  }
}
