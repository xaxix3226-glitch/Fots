package com.example.domain.logic

import com.example.domain.model.AcademyTier
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.MomentGroup
import com.example.domain.model.PlayerTally
import com.example.domain.model.SaveGame
import com.example.domain.model.SeasonRecord
import com.example.domain.model.TrophyEntry
import com.example.domain.model.TrophyKind

/** Adds a finished match to the month, season and career totals. */
fun SaveGame.recordMatch(match: ActiveMatchState): SaveGame =
  copy(
    monthTally = monthTally.plus(match),
    seasonTally = seasonTally.plus(match),
    careerTally = careerTally.plus(match),
  )

object SeasonAwards {
  const val SEASON_END_MONTH: Int = 6

  fun awardsFor(tally: PlayerTally, group: MomentGroup): List<String> =
    buildList {
      if (tally.appearances >= 15 && tally.averageRating >= 7.5) add("Academy Player of the Season")
      if (tally.goals >= 20) add("Academy Golden Boot")
      if (tally.assists >= 15) add("Academy Playmaker Award")
      if (group == MomentGroup.DEF && tally.tackles >= 50) add("Academy Defender of the Season")
      if (group == MomentGroup.GK && tally.saves >= 60) add("Academy Golden Glove")
    }

  /**
   * Archives the season that ends in June of [year]. Academy players who earned awards get them in
   * the trophy cabinet. Returns the updated save and the record, or null if no match was played.
   */
  fun closeSeason(save: SaveGame, year: Int, teamName: String, isPro: Boolean): Pair<SaveGame, SeasonRecord?> {
    val tally = save.seasonTally
    if (tally.appearances == 0) return save to null
    val player = save.player
    val inAcademy = !isPro && player.academyTier != null && player.academyTier != AcademyTier.NONE
    val awards = if (inAcademy) awardsFor(tally, MomentGroup.fromPosition(player.position)) else emptyList()
    val record =
      SeasonRecord(
        label = "${year - 1}/${(year % 100).toString().padStart(2, '0')}",
        age = player.age,
        team = teamName,
        tally = tally,
        awards = awards,
      )
    val trophies =
      awards.mapIndexed { index, award ->
        TrophyEntry(
          id = "season_${year}_$index",
          kind = TrophyKind.TROPHY,
          tournamentName = award,
          monthYear = "June $year",
          age = player.age,
          team = teamName,
          averageRating = tally.averageRating,
        )
      }
    return save.copy(
      seasonTally = PlayerTally(),
      seasonHistory = listOf(record) + save.seasonHistory,
      trophies = trophies + save.trophies,
      totalTrophiesWon = save.totalTrophiesWon + trophies.size,
    ) to record
  }
}
