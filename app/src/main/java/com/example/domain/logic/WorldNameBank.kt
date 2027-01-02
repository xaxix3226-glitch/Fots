package com.example.domain.logic

import kotlin.random.Random

/**
 * Shared player & coach name lists:
 * - Attached lists for England, Spain, France, and Italy (preserving accents).
 * - Existing lists kept for the remaining 8 nations.
 * - ~5% of generated players receive a surname from another nationality.
 * - Guarantees no duplicate full names within a club when a used-set is provided.
 */
object WorldNameBank {
  const val CROSS_SURNAME_CHANCE: Double = 0.05

  data class NationNamePool(
    val firstNames: List<String>,
    val surnames: List<String>,
  )

  val POOLS: Map<String, NationNamePool> =
    mapOf(
      "england" to
        NationNamePool(
          firstNames =
            listOf(
              "Jack", "Harry", "Oliver", "George", "Charlie", "Jacob", "Alfie", "Freddie", "Oscar", "Thomas",
              "James", "William", "Joshua", "Ethan", "Mason", "Lewis", "Callum", "Liam", "Ryan", "Connor",
              "Kyle", "Reece", "Jordan", "Tyler", "Luke", "Adam", "Ben", "Sam", "Joe", "Max",
              "Archie", "Harvey", "Marcus", "Declan", "Kieran",
            ),
          surnames =
            listOf(
              "Smith", "Jones", "Taylor", "Brown", "Williams", "Wilson", "Johnson", "Davies", "Robinson", "Wright",
              "Thompson", "Evans", "Walker", "White", "Roberts", "Green", "Hall", "Wood", "Jackson", "Clarke",
              "Harris", "Lewis", "Turner", "Hill", "Cooper", "Ward", "Morris", "Moore", "King", "Watson",
              "Baker", "Harrison", "Morgan", "Patel", "Bennett",
            ),
        ),
      "spain" to
        NationNamePool(
          firstNames =
            listOf(
              "Alejandro", "Pablo", "Daniel", "Adrián", "Álvaro", "Hugo", "Mario", "David", "Diego", "Javier",
              "Sergio", "Carlos", "Marcos", "Iván", "Rubén", "Jorge", "Raúl", "Víctor", "Mateo", "Lucas",
              "Martín", "Nicolás", "Iker", "Gonzalo", "Rodrigo", "Jesús", "Miguel", "Ángel", "Óscar", "Manuel",
              "Fernando", "Unai", "Aitor", "Samuel", "Izan",
            ),
          surnames =
            listOf(
              "García", "Rodríguez", "González", "Fernández", "López", "Martínez", "Sánchez", "Pérez", "Gómez", "Martín",
              "Jiménez", "Ruiz", "Hernández", "Díaz", "Moreno", "Muñoz", "Álvarez", "Romero", "Alonso", "Gutiérrez",
              "Navarro", "Torres", "Domínguez", "Vázquez", "Ramos", "Gil", "Ramírez", "Serrano", "Blanco", "Molina",
              "Morales", "Suárez", "Ortega", "Delgado", "Castro",
            ),
        ),
      "france" to
        NationNamePool(
          firstNames =
            listOf(
              "Lucas", "Hugo", "Théo", "Nathan", "Enzo", "Louis", "Gabriel", "Jules", "Léo", "Mathis",
              "Antoine", "Maxime", "Clément", "Baptiste", "Julien", "Alexandre", "Romain", "Florian", "Quentin", "Adrien",
              "Thomas", "Nicolas", "Kylian", "Yanis", "Noah", "Arthur", "Paul", "Victor", "Bastien", "Kevin",
              "Mathieu", "Rayan", "Axel", "Valentin", "Corentin",
            ),
          surnames =
            listOf(
              "Martin", "Bernard", "Dubois", "Thomas", "Robert", "Richard", "Petit", "Durand", "Leroy", "Moreau",
              "Simon", "Laurent", "Lefebvre", "Michel", "Garcia", "David", "Bertrand", "Roux", "Vincent", "Fournier",
              "Morel", "Girard", "André", "Lefèvre", "Mercier", "Dupont", "Lambert", "Bonnet", "François", "Martinez",
              "Legrand", "Garnier", "Faure", "Rousseau", "Blanc",
            ),
        ),
      "italy" to
        NationNamePool(
          firstNames =
            listOf(
              "Francesco", "Alessandro", "Lorenzo", "Leonardo", "Mattia", "Andrea", "Gabriele", "Riccardo", "Tommaso", "Edoardo",
              "Matteo", "Giuseppe", "Antonio", "Davide", "Federico", "Marco", "Luca", "Giovanni", "Simone", "Nicolò",
              "Filippo", "Pietro", "Samuele", "Christian", "Michele", "Stefano", "Emanuele", "Salvatore", "Daniele", "Fabio",
              "Roberto", "Giacomo", "Diego", "Manuel", "Vincenzo",
            ),
          surnames =
            listOf(
              "Rossi", "Russo", "Ferrari", "Esposito", "Bianchi", "Romano", "Colombo", "Ricci", "Marino", "Greco",
              "Bruno", "Gallo", "Conti", "De Luca", "Mancini", "Costa", "Giordano", "Rizzo", "Lombardi", "Moretti",
              "Barbieri", "Fontana", "Santoro", "Mariani", "Rinaldi", "Caruso", "Ferrara", "Galli", "Martini", "Leone",
              "Longo", "Gentile", "Martinelli", "Vitale", "Serra",
            ),
        ),
      // Existing lists preserved verbatim for other nations.
      "south_africa" to
        NationNamePool(
          firstNames = listOf("Thabo", "Sipho", "Lwazi", "Kagiso", "Bongani", "Ayanda", "Tshepo", "Mandla", "Keagan", "Ruan", "Sibusiso", "Neo"),
          surnames = listOf("Dlamini", "Nkosi", "Mokoena", "Khumalo", "Ndlovu", "Botha", "Naidoo", "Zulu", "Mahlangu", "Petersen", "Sithole", "Van Wyk"),
        ),
      "germany" to
        NationNamePool(
          firstNames = listOf("Lukas", "Leon", "Finn", "Jonas", "Felix", "Paul", "Niklas", "Tim", "Moritz", "Jan", "Elias", "Max"),
          surnames = listOf("Muller", "Schmidt", "Weber", "Wagner", "Becker", "Hoffmann", "Koch", "Richter", "Klein", "Wolf", "Braun", "Vogel"),
        ),
      "brazil" to
        NationNamePool(
          firstNames = listOf("Gabriel", "Lucas", "Matheus", "Pedro", "Joao", "Rafael", "Vinicius", "Caio", "Bruno", "Thiago", "Igor", "Davi"),
          surnames = listOf("Silva", "Santos", "Oliveira", "Souza", "Lima", "Pereira", "Costa", "Alves", "Ribeiro", "Gomes", "Rocha", "Barbosa"),
        ),
      "argentina" to
        NationNamePool(
          firstNames = listOf("Mateo", "Santiago", "Lautaro", "Julian", "Franco", "Tomas", "Facundo", "Agustin", "Nahuel", "Bruno", "Thiago", "Lucio"),
          surnames = listOf("Gonzalez", "Fernandez", "Rodriguez", "Alvarez", "Acosta", "Benitez", "Medina", "Sosa", "Herrera", "Aguirre", "Molina", "Paz"),
        ),
      "portugal" to
        NationNamePool(
          firstNames = listOf("Joao", "Diogo", "Tiago", "Rui", "Goncalo", "Afonso", "Duarte", "Martim", "Rafael", "Nuno", "Andre", "Vasco"),
          surnames = listOf("Silva", "Santos", "Ferreira", "Pereira", "Costa", "Carvalho", "Gomes", "Lopes", "Marques", "Neves", "Pinto", "Moura"),
        ),
      "netherlands" to
        NationNamePool(
          firstNames = listOf("Daan", "Sem", "Luuk", "Milan", "Bram", "Thijs", "Jesse", "Ruben", "Stijn", "Noud", "Sven", "Teun"),
          surnames = listOf("De Jong", "Jansen", "De Vries", "Bakker", "Visser", "Smit", "Meijer", "Bos", "Mulder", "Kuipers", "Hendriks", "Dekker"),
        ),
      "nigeria" to
        NationNamePool(
          firstNames = listOf("Chidi", "Emeka", "Tunde", "Femi", "Ifeanyi", "Kelechi", "Musa", "Segun", "Obinna", "Ahmed", "Uche", "Victor"),
          surnames = listOf("Okafor", "Adeyemi", "Balogun", "Eze", "Okonkwo", "Ibrahim", "Ogunleye", "Nwosu", "Abubakar", "Onyeka", "Adebayo", "Umar"),
        ),
      "ghana" to
        NationNamePool(
          firstNames = listOf("Kwame", "Kofi", "Yaw", "Kwabena", "Kojo", "Akwasi", "Ebo", "Fiifi", "Nana", "Kwadwo", "Yoofi", "Paa"),
          surnames = listOf("Mensah", "Owusu", "Boateng", "Asante", "Appiah", "Osei", "Agyeman", "Addo", "Sarpong", "Amoah", "Frimpong", "Tetteh"),
        ),
    )

  val ALL_NATIONS: List<String> = POOLS.keys.toList()

  /** Other nations excluding the big 4 (England, France, Spain, Italy). */
  val OTHER_THAN_BIG_FOUR: List<String> =
    ALL_NATIONS.filterNot { it == "england" || it == "france" || it == "spain" || it == "italy" }

  /**
   * Generates a unique full name for [nationId] avoiding collisions in [usedNames].
   * Roughly 5% of names borrow a surname from a different nationality.
   */
  fun pickUniqueName(
    nationId: String,
    usedNames: MutableSet<String>,
    rng: Random,
    crossSurnameChance: Double = CROSS_SURNAME_CHANCE,
  ): Pair<String, String> {
    val primary = POOLS[nationId] ?: POOLS.getValue("england")
    val otherNationIds = ALL_NATIONS.filter { it != nationId }
    val useCrossSurname = otherNationIds.isNotEmpty() && rng.nextDouble() < crossSurnameChance

    repeat(60) {
      val first = primary.firstNames[rng.nextInt(primary.firstNames.size)]
      val surnamePool =
        if (useCrossSurname) {
          POOLS.getValue(otherNationIds[rng.nextInt(otherNationIds.size)]).surnames
        } else {
          primary.surnames
        }
      val last = surnamePool[rng.nextInt(surnamePool.size)]
      val full = "$first $last"
      if (usedNames.add(full)) return first to last
    }

    // Fallback exhaustive scan across primary + other surnames to guarantee zero duplicates in a club.
    for (first in primary.firstNames) {
      for (last in primary.surnames) {
        val full = "$first $last"
        if (usedNames.add(full)) return first to last
      }
    }
    for (otherId in otherNationIds) {
      val otherPool = POOLS.getValue(otherId)
      for (first in primary.firstNames) {
        for (last in otherPool.surnames) {
          val full = "$first $last"
          if (usedNames.add(full)) return first to last
        }
      }
    }
    val f = primary.firstNames[rng.nextInt(primary.firstNames.size)]
    val l = primary.surnames[rng.nextInt(primary.surnames.size)]
    return f to l
  }
}
