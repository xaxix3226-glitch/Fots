package com.example.domain.logic

import com.example.domain.model.AcademyLeague
import com.example.domain.model.AttributeKey
import com.example.domain.model.ClubDefinition
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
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

  private val names: Map<String, Pair<String, String>> =
    mapOf(
      "south_africa" to ("Thabo Sipho Lwazi Kagiso Bongani Ayanda Tshepo Mandla Keagan Ruan Sibusiso Neo" to
        "Dlamini Nkosi Mokoena Khumalo Ndlovu Botha Naidoo Zulu Mahlangu Petersen Sithole Van Wyk"),
      "england" to ("Jack Harry Oliver Callum Jordan Mason Reece Kyle Lewis Ethan Tyler Aaron" to
        "Smith Walker Taylor Brown Hughes Carter Bennett Shaw Palmer Foster Ward Cole"),
      "spain" to ("Pablo Alvaro Sergio Iker Hugo Marcos Javi Dani Adrian Nico Ruben Mario" to
        "Garcia Lopez Martinez Sanchez Romero Navarro Torres Ramos Gil Serrano Molina Ortega"),
      "germany" to ("Lukas Leon Finn Jonas Felix Paul Niklas Tim Moritz Jan Elias Max" to
        "Muller Schmidt Weber Wagner Becker Hoffmann Koch Richter Klein Wolf Braun Vogel"),
      "france" to ("Lucas Hugo Theo Enzo Mathis Kylian Antoine Yanis Noah Adrien Bastien Ismael" to
        "Martin Bernard Dubois Moreau Laurent Girard Diallo Fontaine Mercier Blanc Faure Traore"),
      "italy" to ("Marco Luca Matteo Alessandro Lorenzo Davide Simone Andrea Federico Nicolo Giulio Pietro" to
        "Rossi Bianchi Romano Ricci Marino Greco Conti Gallo Costa Ferrari Esposito Fontana"),
      "brazil" to ("Gabriel Lucas Matheus Pedro Joao Rafael Vinicius Caio Bruno Thiago Igor Davi" to
        "Silva Santos Oliveira Souza Lima Pereira Costa Alves Ribeiro Gomes Rocha Barbosa"),
      "argentina" to ("Mateo Santiago Lautaro Julian Franco Tomas Facundo Agustin Nahuel Bruno Thiago Lucio" to
        "Gonzalez Fernandez Rodriguez Alvarez Acosta Benitez Medina Sosa Herrera Aguirre Molina Paz"),
      "portugal" to ("Joao Diogo Tiago Rui Goncalo Afonso Duarte Martim Rafael Nuno Andre Vasco" to
        "Silva Santos Ferreira Pereira Costa Carvalho Gomes Lopes Marques Neves Pinto Moura"),
      "netherlands" to ("Daan Sem Luuk Milan Bram Thijs Jesse Ruben Stijn Noud Sven Teun" to
        "De Jong Jansen De Vries Bakker Visser Smit Meijer Bos Mulder Kuipers Hendriks Dekker"),
      "nigeria" to ("Chidi Emeka Tunde Femi Ifeanyi Kelechi Musa Segun Obinna Ahmed Uche Victor" to
        "Okafor Adeyemi Balogun Eze Okonkwo Ibrahim Ogunleye Nwosu Abubakar Onyeka Adebayo Umar"),
      "ghana" to ("Kwame Kofi Yaw Kwabena Kojo Akwasi Ebo Fiifi Nana Kwadwo Yoofi Paa" to
        "Mensah Owusu Boateng Asante Appiah Osei Agyeman Addo Sarpong Amoah Frimpong Tetteh"),
    )

  private val styles = listOf("Attacking", "Possession", "Counter-attack", "High press", "Defensive", "Direct")

  fun build(save: SaveGame, club: ClubDefinition, league: AcademyLeague): Squad {
    val player = save.player
    val rng = Random("${player.name}:${club.id}".hashCode().toLong())
    val (firsts, lasts) = names[club.nationId] ?: names.getValue("england")
    val firstNames = firsts.split(' ')
    // Two-word surnames such as "Van Wyk" and "De Jong" stay together.
    val lastNames = lasts.replace("Van ", "Van_").replace("De ", "De_").split(' ').map { it.replace('_', ' ') }
    val used = mutableSetOf(player.name)
    fun newName(): String {
      var name: String
      do {
        name = "${firstNames[rng.nextInt(firstNames.size)]} ${lastNames[rng.nextInt(lastNames.size)]}"
      } while (!used.add(name))
      return name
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
