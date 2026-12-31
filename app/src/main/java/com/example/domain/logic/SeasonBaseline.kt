package com.example.domain.logic

import com.example.domain.model.AttributeBaseline
import com.example.domain.model.SaveGame

/** Records this season's starting attributes the first time the season is seen. */
fun SaveGame.withSeasonBaseline(): SaveGame {
  val season = AcademyLeagueTable.seasonOf(player.gameDate)
  if (attributeBaseline?.season == season) return this
  val values =
    CoreAttribute.entries.mapNotNull { core -> core.exact(player.attributes)?.let { core.name to it } }.toMap()
  return copy(attributeBaseline = AttributeBaseline(season, values))
}
