package com.example.domain.model

object PlayerBounds {
  const val STARTING_AGE: Int = 12
  const val STARTING_GAME_DATE: String = "2027-01-01"
  const val MIN_METER: Int = 0
  const val MAX_METER: Int = 100
  const val MIN_HIDDEN_GROWTH_RATE: Double = 0.85
  const val MAX_HIDDEN_GROWTH_RATE: Double = 1.15
  const val MIN_MONEY: Long = 0L

  val ISO_DATE_REGEX: Regex = Regex("""^\d{4}-\d{2}-\d{2}$""")

  fun isValidIsoDate(value: String): Boolean {
    if (!ISO_DATE_REGEX.matches(value)) return false
    val parts = value.split('-')
    val year = parts[0].toIntOrNull() ?: return false
    val month = parts[1].toIntOrNull() ?: return false
    val day = parts[2].toIntOrNull() ?: return false
    if (year < 1 || month !in 1..12) return false
    val maxDay =
      when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
        else -> return false
      }
    return day in 1..maxDay
  }
}

/**
 * Core player record.
 * Deliberately excludes overall rating and potential value.
 * [money] is stored in whole euros for all nationalities.
 */
data class Player(
  val firstName: String,
  val lastName: String = "",
  val nationalityId: String,
  val hometown: String = "",
  val position: Position,
  val archetypeId: String,
  val specialSkills: List<String>,
  val age: Int = PlayerBounds.STARTING_AGE,
  val gameDate: String = PlayerBounds.STARTING_GAME_DATE,
  val attributes: PlayerAttributes,
  val hiddenGrowthRate: Double,
  val energy: Int,
  val happiness: Int,
  val school: Int,
  val reputation: Int,
  val hiddenScoutVisibility: Int,
  val money: Long,
  val familyWealth: FamilyWealth,
  val academyTier: AcademyTier? = null,
  val injuries: List<Injury> = emptyList(),
  val heightCm: Int = 0,
) {
  /** Combined display name used across all screens. */
  val name: String
    get() = if (lastName.isBlank()) firstName else "$firstName $lastName"

  init {
    require(firstName.isNotBlank()) { "Player firstName must not be blank" }
    require(nationalityId.isNotBlank()) { "Player nationalityId must not be blank" }
    require(archetypeId.isNotBlank()) { "Player archetypeId must not be blank" }
    require(specialSkills.all { it.isNotBlank() }) { "Special skill IDs must not be blank" }
    require(age >= PlayerBounds.STARTING_AGE) {
      "Player age must be >= ${PlayerBounds.STARTING_AGE}, got $age"
    }
    require(PlayerBounds.isValidIsoDate(gameDate)) {
      "Player gameDate must be valid ISO YYYY-MM-DD, got '$gameDate'"
    }
    if (position.isGoalkeeper) {
      require(attributes.goalkeeping != null) {
        "Goalkeeper must have goalkeeping attributes"
      }
    } else {
      require(attributes.goalkeeping == null) {
        "Outfield player (${position.name}) must not have goalkeeping attributes"
      }
    }
    require(
      hiddenGrowthRate.isFinite() &&
        hiddenGrowthRate in PlayerBounds.MIN_HIDDEN_GROWTH_RATE..PlayerBounds.MAX_HIDDEN_GROWTH_RATE
    ) {
      "hiddenGrowthRate must be in ${PlayerBounds.MIN_HIDDEN_GROWTH_RATE}..${PlayerBounds.MAX_HIDDEN_GROWTH_RATE}, got $hiddenGrowthRate"
    }
    require(energy in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER) { "energy out of bounds: $energy" }
    require(happiness in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER) { "happiness out of bounds: $happiness" }
    require(school in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER) { "school out of bounds: $school" }
    require(reputation in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER) { "reputation out of bounds: $reputation" }
    require(hiddenScoutVisibility in PlayerBounds.MIN_METER..PlayerBounds.MAX_METER) {
      "hiddenScoutVisibility out of bounds: $hiddenScoutVisibility"
    }
    require(money >= PlayerBounds.MIN_MONEY) { "money must be >= 0, got $money" }
  }
}
