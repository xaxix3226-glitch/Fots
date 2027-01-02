package com.example.domain.logic

import com.example.domain.model.AcademyLeague
import com.example.domain.model.AttributeKey
import com.example.domain.model.ClubDefinition
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.valueOf
import kotlin.math.roundToInt
import kotlin.random.Random

data class Coach(val name: String, val age: Int, val style: String, val won: Int, val drawn: Int, val lost: Int)

data class Teammate(
  val number: Int,
  val name: String,
  val position: Position,
  val age: Int,
  val attributes: Map<AttributeKey, Int>,
  val appearances: Int,
  val goals: Int,
  val assists: Int,
  val averageRating: Double,
)

data class Squad(val clubName: String, val coach: Coach, val teammates: List<Teammate>)

/**
 * Your coach and teammates. Nothing is stored: names come from the club and your player, and season
 * stats are shared out from the club's league results, so they stay the same between visits.
 */
object SquadBuilder {
  private val positions =
    listOf(
      Position.GK, Position.GK, Position.RB, Position.CB, Position.CB, Position.CB, Position.LB,
      Position.CDM, Position.CM, Position.CM, Position.CAM, Position.RM, Position.LM,
      Position.RW, Position.LW, Position.ST, Position.ST,
    )

  private val styles = listOf("Attacking", "Possession", "Counter-attack", "High press", "Defensive", "Direct")

  fun build(save: SaveGame, club: ClubDefinition, league: AcademyLeague): Squad {
    val savedSquad = save.clubSquad
    if (savedSquad != null && savedSquad.clubId == club.id && savedSquad.players.isNotEmpty()) {
      val level = com.example.domain.model.SquadLevel.forSave(save)
      val savedCoach = savedSquad.coachAt(level)
      val row = league.table.firstOrNull { it.clubId == club.id }
      val levelPlayers = savedSquad.playersAt(level)
      if (savedCoach != null && levelPlayers.isNotEmpty()) {
        val goalkeeping = AttributeKey.entries.filter { it.group.name == "GOALKEEPING" }.toSet()
        return Squad(
          clubName = club.name,
          coach =
            Coach(
              name = savedCoach.name,
              age = savedCoach.age,
              style = savedCoach.style,
              won = if (savedCoach.won + savedCoach.drawn + savedCoach.lost > 0) savedCoach.won else row?.won ?: 0,
              drawn = if (savedCoach.won + savedCoach.drawn + savedCoach.lost > 0) savedCoach.drawn else row?.drawn ?: 0,
              lost = if (savedCoach.won + savedCoach.drawn + savedCoach.lost > 0) savedCoach.lost else row?.lost ?: 0,
            ),
          teammates =
            levelPlayers.mapIndexed { idx, p ->
              val attrMap =
                AttributeKey.entries
                  .filter { p.position == Position.GK || it !in goalkeeping }
                  .mapNotNull { key ->
                    p.attributes.valueOf(key)?.let { key to it.value }
                  }.toMap()
              Teammate(
                number = if (p.shirtNumber > 0) p.shirtNumber else idx + 2,
                name = p.name,
                position = p.position,
                age = p.age,
                attributes = attrMap,
                appearances = p.seasonStats.appearances,
                goals = p.seasonStats.goals,
                assists = p.seasonStats.assists,
                averageRating = p.seasonStats.averageRating,
              )
            },
        )
      }
    }
    val player = save.player
    val rng = Random("${player.name}:${club.id}".hashCode().toLong())
    val used = mutableSetOf(player.name)
    fun newName(): String {
      val (f, l) = WorldNameBank.pickUniqueName(club.nationId, used, rng)
      return "$f $l"
    }

    val row = league.table.firstOrNull { it.clubId == club.id }
    val coach =
      Coach(
        name = newName(),
        age = rng.nextInt(34, 63),
        style = styles[rng.nextInt(styles.size)],
        won = row?.won ?: 0,
        drawn = row?.drawn ?: 0,
        lost = row?.lost ?: 0,
      )

    val level = Stage7Engine.clubLevel(player.age, club)
    val goalkeeping = AttributeKey.entries.filter { it.group.name == "GOALKEEPING" }.toSet()
    val squad =
      positions.mapIndexed { index, position ->
        val name = newName()
        val talent = rng.nextInt(-2, 3)
        val key = KeyAttributes.forPosition(position)
        val attributes =
          AttributeKey.entries
            .filter { position == Position.GK || it !in goalkeeping }
            .associateWith { (level + talent + rng.nextInt(-2, 3) - if (it in key) 0 else 2).roundToInt().coerceIn(1, 20) }
        Teammate(index + 2, name, position, player.age, attributes, 0, 0, 0, 0.0)
      }

    val played = row?.played ?: 0
    val apps = IntArray(squad.size)
    val season = Random("${club.id}:${league.season}".hashCode().toLong())
    // You take one of the eleven places, so ten teammates start alongside you.
    val playerInGoal = player.position == Position.GK
    repeat(played) {
      if (!playerInGoal) apps[if (season.nextDouble() < 0.8) 0 else 1] += 1
      (2 until squad.size).shuffled(season).take(if (playerInGoal) 10 else 9).forEach { apps[it] += 1 }
    }

    val goals = IntArray(squad.size)
    val assists = IntArray(squad.size)
    val teamGoals = ((row?.goalsFor ?: 0) - save.seasonTally.goals).coerceAtLeast(0)
    repeat(teamGoals) { goal ->
      val pick = Random("${club.id}:${league.season}:$goal".hashCode().toLong())
      val scorer = weighted(squad.indices.filter { apps[it] > 0 }, pick) { scoringWeight(squad[it].position) } ?: return@repeat
      goals[scorer] += 1
      if (pick.nextDouble() < 0.75) {
        weighted(squad.indices.filter { apps[it] > 0 && it != scorer }, pick) { assistWeight(squad[it].position) }
          ?.let { assists[it] += 1 }
      }
    }

    return Squad(
      clubName = club.name,
      coach = coach,
      teammates =
        squad.mapIndexed { index, mate ->
          val quality = mate.attributes.filterKeys { it in KeyAttributes.forPosition(mate.position) }.values.average()
          val rating =
            if (apps[index] == 0) 0.0
            else (6.4 + (quality - level) * 0.25 + (goals[index] + assists[index]) * 0.8 / apps[index]).coerceIn(4.0, 9.5)
          mate.copy(appearances = apps[index], goals = goals[index], assists = assists[index], averageRating = rating)
        },
    )
  }

  private fun weighted(candidates: List<Int>, rng: Random, weight: (Int) -> Int): Int? {
    var roll = rng.nextInt(candidates.sumOf(weight).coerceAtLeast(1))
    return candidates.firstOrNull { roll -= weight(it); roll < 0 }
  }

  private fun scoringWeight(position: Position): Int =
    when (position) {
      Position.ST -> 10
      Position.LW, Position.RW -> 6
      Position.CAM -> 5
      Position.LM, Position.RM, Position.CM -> 3
      Position.CB, Position.CDM -> 2
      Position.LB, Position.RB -> 1
      Position.GK -> 0
    }

  private fun assistWeight(position: Position): Int =
    when (position) {
      Position.CAM, Position.LM, Position.RM, Position.LW, Position.RW -> 6
      Position.CM -> 5
      Position.ST, Position.LB, Position.RB -> 3
      Position.CDM -> 2
      Position.CB -> 1
      Position.GK -> 0
    }
}
