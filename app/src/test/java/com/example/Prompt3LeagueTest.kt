package com.example

import com.example.data.json.MigrationResult
import com.example.data.json.defaultSaveMigrator
import com.example.domain.logic.LeagueAndRivalsEngine
import com.example.domain.model.AgeGroup
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.Player
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Prompt3LeagueTest {

  private fun makeSampleClubs(count: Int = 24): List<ClubDefinition> =
    (1..count).map { idx ->
      ClubDefinition(
        id = "eng_club_$idx",
        name = "Club $idx FC",
        nationId = "england",
        tier = ClubTier.A,
        legacy = false,
      )
    }

  private fun v(x: Int) = com.example.domain.model.AttributeValue(x, 0.0)

  private fun makeSampleSave(age: Int = 15): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-01-01T00:00:00Z",
      player = Player(
        firstName = "Test",
        lastName = "Striker",
        nationalityId = "england",
        hometown = "London",
        position = Position.ST,
        archetypeId = "st_poacher",
        specialSkills = emptyList(),
        age = age,
        gameDate = "2027-08-01",
        attributes = com.example.domain.model.PlayerAttributes(
          ballControl = com.example.domain.model.BallControlAttributes(v(8), v(8), v(8), v(8)),
          passingAndSetPieces = com.example.domain.model.PassingAndSetPiecesAttributes(v(8), v(8), v(8), v(8), v(8), v(8)),
          attacking = com.example.domain.model.AttackingAttributes(v(8), v(8)),
          defending = com.example.domain.model.DefendingAttributes(v(8), v(8), v(8), v(8)),
          speed = com.example.domain.model.SpeedAttributes(v(8), v(8), v(8), v(8)),
          powerAndFitness = com.example.domain.model.PowerAndFitnessAttributes(v(8), v(8), v(8), v(8)),
          mentality = com.example.domain.model.MentalityAttributes(v(8), v(8), v(8), v(8), v(8), v(8), v(8), v(8)),
          goalkeeping = null,
        ),
        hiddenGrowthRate = 1.0,
        energy = 90,
        happiness = 75,
        school = 80,
        reputation = 30,
        hiddenScoutVisibility = 40,
        money = 2000L,
        familyWealth = com.example.domain.model.FamilyWealth.COMFORTABLE,
        academyTier = com.example.domain.model.AcademyTier.MID,
        injuries = emptyList(),
      ),
      clubId = "eng_club_1",
    )

  @Test
  fun leagueSizesAndMatchCounts_matchSpecification() {
    val clubs = makeSampleClubs(24)
    val save = makeSampleSave(15)
    val playerClub = clubs.first()

    // 1. U13, U15, U16 -> 12 teams, 22 matches each
    listOf(AgeGroup.U13, AgeGroup.U15, AgeGroup.U16).forEach { group ->
      val season = LeagueAndRivalsEngine.createLeagueSeason(
        save = save,
        allClubs = clubs,
        playerClub = playerClub,
        startYear = 2027,
        seed = 42L,
        ageGroup = group,
        useAgeGroupLeagueSize = true,
      )
      assertEquals("12 teams expected for ${group.name}", 12, season.clubIds.size)
      // Double round robin: 12 teams * 11 opponents = 132 fixtures, 22 matches per team
      assertEquals(132, season.fixtures.size)
      for (clubId in season.clubIds) {
        val clubMatches = season.fixtures.filter { it.homeClubId == clubId || it.awayClubId == clubId }
        assertEquals("Each club must play 22 matches in ${group.name}", 22, clubMatches.size)
        for (oppId in season.clubIds.filter { it != clubId }) {
          val homeGames = clubMatches.count { it.homeClubId == clubId && it.awayClubId == oppId }
          val awayGames = clubMatches.count { it.homeClubId == oppId && it.awayClubId == clubId }
          assertEquals("Exactly 1 home game against $oppId", 1, homeGames)
          assertEquals("Exactly 1 away game against $oppId", 1, awayGames)
        }
      }
    }

    // 2. U19 -> 16 teams, 30 matches each (16 * 15 = 240 fixtures)
    val u19Season = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = clubs,
      playerClub = playerClub,
      startYear = 2027,
      seed = 43L,
      ageGroup = AgeGroup.U19,
      useAgeGroupLeagueSize = true,
    )
    assertEquals(16, u19Season.clubIds.size)
    assertEquals(240, u19Season.fixtures.size)
    val u19ClubMatches = u19Season.fixtures.filter { it.homeClubId == playerClub.id || it.awayClubId == playerClub.id }
    assertEquals(30, u19ClubMatches.size)

    // 3. U21 -> 20 teams, 38 matches each (20 * 19 = 380 fixtures)
    val u21Season = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = clubs,
      playerClub = playerClub,
      startYear = 2027,
      seed = 44L,
      ageGroup = AgeGroup.U21,
      useAgeGroupLeagueSize = true,
    )
    assertEquals(20, u21Season.clubIds.size)
    assertEquals(380, u21Season.fixtures.size)
    val u21ClubMatches = u21Season.fixtures.filter { it.homeClubId == playerClub.id || it.awayClubId == playerClub.id }
    assertEquals(38, u21ClubMatches.size)

    // 4. Senior -> 20 teams (e.g. Premier League), 38 matches each
    val seniorClubs = makeSampleClubs(20)
    val seniorSeason = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = seniorClubs,
      playerClub = seniorClubs.first(),
      startYear = 2027,
      seed = 45L,
      isSenior = true,
    )
    assertEquals(20, seniorSeason.clubIds.size)
    assertEquals(380, seniorSeason.fixtures.size)
    val seniorClubMatches = seniorSeason.fixtures.filter { it.homeClubId == seniorClubs.first().id || it.awayClubId == seniorClubs.first().id }
    assertEquals(38, seniorClubMatches.size)
  }

  @Test
  fun tableCalculationAndSorting_areAccurate() {
    val clubs = makeSampleClubs(12)
    val save = makeSampleSave(15)
    var season = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = clubs,
      playerClub = clubs.first(),
      startYear = 2027,
      seed = 101L,
      ageGroup = AgeGroup.U15,
      useAgeGroupLeagueSize = true,
    )

    // Simulate 5 rounds
    for (round in 0 until 5) {
      val roundFx = season.fixtures.filter { it.roundIndex == round }
      for (fx in roundFx) {
        season = LeagueAndRivalsEngine.recordLeagueFixtureResult(season, fx.matchId, seed = 200L + round)
      }
    }

    val table = season.table
    assertEquals(12, table.size)
    for (entry in table) {
      assertEquals(entry.won + entry.drawn + entry.lost, entry.played)
      assertEquals(entry.won * 3 + entry.drawn, entry.points)
      assertEquals(entry.goalsFor - entry.goalsAgainst, entry.goalDifference)
    }

    // Verify sorted: points DESC, then goalDifference DESC, then goalsFor DESC
    for (i in 0 until table.size - 1) {
      val a = table[i]
      val b = table[i + 1]
      val sortedCorrectly = a.points > b.points ||
        (a.points == b.points && a.goalDifference > b.goalDifference) ||
        (a.points == b.points && a.goalDifference == b.goalDifference && a.goalsFor >= b.goalsFor)
      assertTrue("Table must be sorted descending: $a vs $b", sortedCorrectly)
    }
  }

  @Test
  fun saveGameLeagueSeasonsMap_preservesMultiTeamSchedules() {
    val clubs = makeSampleClubs(20)
    var save = makeSampleSave(14)
    val u15Season = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = clubs,
      playerClub = clubs.first(),
      startYear = 2027,
      seed = 1L,
      ageGroup = AgeGroup.U15,
      useAgeGroupLeagueSize = true,
    )
    val seniorSeason = LeagueAndRivalsEngine.createLeagueSeason(
      save = save,
      allClubs = clubs,
      playerClub = clubs.first(),
      startYear = 2027,
      seed = 2L,
      isSenior = true,
    )

    save = save.setLeagueSeasonFor("U15", u15Season)
    save = save.setLeagueSeasonFor("SENIOR", seniorSeason)

    assertNotNull(save.leagueSeasonFor("U15"))
    assertEquals(12, save.leagueSeasonFor("U15")!!.clubIds.size)
    assertNotNull(save.leagueSeasonFor("SENIOR"))
    assertEquals(20, save.leagueSeasonFor("SENIOR")!!.clubIds.size)
    assertEquals(save.leagueSeasonFor("U15"), save.leagueSeason)
  }

  @Test
  fun migrationV23ToV24_upgradesSaveWithLeagueSeasons() {
    val v23Json =
      """
      {
        "schemaVersion": 23,
        "savedAtIso": "2027-01-01T00:00:00Z",
        "player": {
          "firstName": "Alex",
          "lastName": "Hunter",
          "nationalityId": "england",
          "hometown": "London",
          "position": "ST",
          "age": 15,
          "gameDate": "2027-08-01"
        }
      }
      """.trimIndent()

    val result = defaultSaveMigrator().migrateToLatest(v23Json)
    assertTrue("Migration should succeed, got $result", result is MigrationResult.Ready)
    val migratedJson = (result as MigrationResult.Ready).json
    assertTrue(migratedJson.contains("\"schemaVersion\":24"))
    assertTrue(migratedJson.contains("\"leagueSeasons\":{}"))
  }
}
