package com.example.domain.model

data class Nation(
  val id: String,
  val name: String,
  val countryCode: String,
  val flagEmoji: String = "",
  val hometowns: List<String> = emptyList(),
) {
  init {
    require(id.isNotBlank()) { "Nation id must not be blank" }
    require(name.isNotBlank()) { "Nation name must not be blank" }
    require(countryCode.isNotBlank()) { "Nation countryCode must not be blank" }
  }

  val displayWithFlag: String
    get() = if (flagEmoji.isNotBlank()) "$flagEmoji $name" else name
}

/**
 * Canonical hometown lists matching nations.json.
 * Used by save migration and fallback lookups where asset loading is unavailable.
 */
object NationHometowns {
  val byNationId: Map<String, List<String>> =
    mapOf(
      "south_africa" to listOf("Johannesburg", "Cape Town", "Durban", "Pretoria", "Gqeberha", "Bloemfontein"),
      "england" to listOf("London", "Manchester", "Liverpool", "Birmingham", "Newcastle", "Leeds"),
      "spain" to listOf("Madrid", "Barcelona", "Valencia", "Seville", "Bilbao"),
      "germany" to listOf("Berlin", "Munich", "Hamburg", "Cologne", "Dortmund"),
      "france" to listOf("Paris", "Marseille", "Lyon", "Lille", "Nantes"),
      "italy" to listOf("Rome", "Milan", "Turin", "Naples", "Florence"),
      "brazil" to listOf("Sao Paulo", "Rio de Janeiro", "Belo Horizonte", "Porto Alegre", "Salvador"),
      "argentina" to listOf("Buenos Aires", "Rosario", "Cordoba", "La Plata", "Mendoza"),
      "portugal" to listOf("Lisbon", "Porto", "Braga", "Coimbra", "Faro"),
      "netherlands" to listOf("Amsterdam", "Rotterdam", "Eindhoven", "Utrecht", "Groningen"),
      "nigeria" to listOf("Lagos", "Abuja", "Kano", "Enugu", "Port Harcourt"),
      "ghana" to listOf("Accra", "Kumasi", "Takoradi", "Tamale", "Cape Coast"),
    )

  fun forNation(nationId: String): List<String> = byNationId[nationId].orEmpty()
}
