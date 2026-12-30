package com.example.domain.model

enum class AttributeGroup(val displayName: String) {
  BALL_CONTROL("Ball control"),
  PASSING_AND_SET_PIECES("Passing and set pieces"),
  ATTACKING("Attacking"),
  DEFENDING("Defending"),
  SPEED("Speed"),
  POWER_AND_FITNESS("Power and fitness"),
  MENTALITY("Mentality"),
  GOALKEEPING("Goalkeeping"),
}

enum class AttributeKey(
  val jsonKey: String,
  val displayName: String,
  val group: AttributeGroup,
  val isGoalkeeperOnly: Boolean = false,
) {
  // Ball control
  FIRST_TOUCH("firstTouch", "First touch", AttributeGroup.BALL_CONTROL),
  DRIBBLING("dribbling", "Dribbling", AttributeGroup.BALL_CONTROL),
  WEAK_FOOT("weakFoot", "Weak foot", AttributeGroup.BALL_CONTROL),
  FLAIR("flair", "Flair", AttributeGroup.BALL_CONTROL),

  // Passing and set pieces
  PASSING("passing", "Passing", AttributeGroup.PASSING_AND_SET_PIECES),
  VISION("vision", "Vision", AttributeGroup.PASSING_AND_SET_PIECES),
  CROSSING("crossing", "Crossing", AttributeGroup.PASSING_AND_SET_PIECES),
  CORNERS("corners", "Corners", AttributeGroup.PASSING_AND_SET_PIECES),
  FREE_KICKS("freeKicks", "Free kicks", AttributeGroup.PASSING_AND_SET_PIECES),
  PENALTIES("penalties", "Penalties", AttributeGroup.PASSING_AND_SET_PIECES),

  // Attacking
  SHOOTING("shooting", "Shooting", AttributeGroup.ATTACKING),
  HEADING("heading", "Heading", AttributeGroup.ATTACKING),

  // Defending
  TACKLING("tackling", "Tackling", AttributeGroup.DEFENDING),
  MARKING("marking", "Marking", AttributeGroup.DEFENDING),
  POSITIONING("positioning", "Positioning", AttributeGroup.DEFENDING),
  ANTICIPATION("anticipation", "Anticipation", AttributeGroup.DEFENDING),

  // Speed
  PACE("pace", "Pace", AttributeGroup.SPEED),
  ACCELERATION("acceleration", "Acceleration", AttributeGroup.SPEED),
  AGILITY("agility", "Agility", AttributeGroup.SPEED),
  BALANCE("balance", "Balance", AttributeGroup.SPEED),

  // Power and fitness
  STRENGTH("strength", "Strength", AttributeGroup.POWER_AND_FITNESS),
  STAMINA("stamina", "Stamina", AttributeGroup.POWER_AND_FITNESS),
  JUMPING("jumping", "Jumping", AttributeGroup.POWER_AND_FITNESS),
  NATURAL_FITNESS("naturalFitness", "Natural fitness", AttributeGroup.POWER_AND_FITNESS),

  // Mentality
  COMPOSURE("composure", "Composure", AttributeGroup.MENTALITY),
  CONCENTRATION("concentration", "Concentration", AttributeGroup.MENTALITY),
  DECISIONS("decisions", "Decisions", AttributeGroup.MENTALITY),
  AGGRESSION("aggression", "Aggression", AttributeGroup.MENTALITY),
  WORK_RATE("workRate", "Work rate", AttributeGroup.MENTALITY),
  TEAMWORK("teamwork", "Teamwork", AttributeGroup.MENTALITY),
  DETERMINATION("determination", "Determination", AttributeGroup.MENTALITY),
  LEADERSHIP("leadership", "Leadership", AttributeGroup.MENTALITY),

  // Goalkeeping
  HANDLING("handling", "Handling", AttributeGroup.GOALKEEPING, isGoalkeeperOnly = true),
  REFLEXES("reflexes", "Reflexes", AttributeGroup.GOALKEEPING, isGoalkeeperOnly = true),
  ONE_ON_ONES("oneOnOnes", "One-on-ones", AttributeGroup.GOALKEEPING, isGoalkeeperOnly = true),
  DISTRIBUTION("distribution", "Distribution", AttributeGroup.GOALKEEPING, isGoalkeeperOnly = true);

  companion object {
    private val byJsonKey: Map<String, AttributeKey> = entries.associateBy { it.jsonKey }

    fun fromJsonKey(key: String): AttributeKey =
      byJsonKey[key] ?: throw IllegalArgumentException("Unknown attribute key: '$key'")

    val outfieldKeys: List<AttributeKey> = entries.filter { !it.isGoalkeeperOnly }
    val goalkeeperKeys: List<AttributeKey> = entries.filter { it.isGoalkeeperOnly }
  }
}

data class Archetype(
  val id: String,
  val name: String,
  val positions: List<Position>,
  val keyAttributes: List<AttributeKey>,
  val description: String = "",
) {
  init {
    require(id.isNotBlank()) { "Archetype id must not be blank" }
    require(name.isNotBlank()) { "Archetype name must not be blank" }
    require(positions.isNotEmpty()) { "Archetype must apply to at least one position" }
    require(keyAttributes.isNotEmpty()) { "Archetype must have at least one key attribute" }
  }
}

enum class SkillRarity(
  val code: String,
  val displayName: String,
  val baseWeight: Int,
) {
  COMMON("C", "Common", 10),
  RARE("R", "Rare", 3),
  LEGENDARY("L", "Legendary", 1);

  companion object {
    fun fromCode(code: String): SkillRarity =
      entries.firstOrNull { it.code == code }
        ?: throw IllegalArgumentException("Unknown skill rarity code: '$code'")
  }
}

data class SpecialSkill(
  val id: String,
  val name: String,
  val rarity: SkillRarity,
  val description: String,
  val bonuses: Map<AttributeKey, Int> = emptyMap(),
  val effectId: String? = null,
  val excludedPositions: List<Position> = emptyList(),
) {
  init {
    require(id.isNotBlank()) { "SpecialSkill id must not be blank" }
    require(name.isNotBlank()) { "SpecialSkill name must not be blank" }
    require(description.isNotBlank()) { "SpecialSkill description must not be blank" }
    require(bonuses.isNotEmpty() || !effectId.isNullOrBlank()) {
      "SpecialSkill must have at least one bonus or an effectId"
    }
    require(bonuses.values.all { it > 0 }) { "SpecialSkill bonus values must be positive" }
  }
}

fun PlayerAttributes.valueOf(key: AttributeKey): AttributeValue? =
  when (key) {
    AttributeKey.FIRST_TOUCH -> ballControl.firstTouch
    AttributeKey.DRIBBLING -> ballControl.dribbling
    AttributeKey.WEAK_FOOT -> ballControl.weakFoot
    AttributeKey.FLAIR -> ballControl.flair
    AttributeKey.PASSING -> passingAndSetPieces.passing
    AttributeKey.VISION -> passingAndSetPieces.vision
    AttributeKey.CROSSING -> passingAndSetPieces.crossing
    AttributeKey.CORNERS -> passingAndSetPieces.corners
    AttributeKey.FREE_KICKS -> passingAndSetPieces.freeKicks
    AttributeKey.PENALTIES -> passingAndSetPieces.penalties
    AttributeKey.SHOOTING -> attacking.shooting
    AttributeKey.HEADING -> attacking.heading
    AttributeKey.TACKLING -> defending.tackling
    AttributeKey.MARKING -> defending.marking
    AttributeKey.POSITIONING -> defending.positioning
    AttributeKey.ANTICIPATION -> defending.anticipation
    AttributeKey.PACE -> speed.pace
    AttributeKey.ACCELERATION -> speed.acceleration
    AttributeKey.AGILITY -> speed.agility
    AttributeKey.BALANCE -> speed.balance
    AttributeKey.STRENGTH -> powerAndFitness.strength
    AttributeKey.STAMINA -> powerAndFitness.stamina
    AttributeKey.JUMPING -> powerAndFitness.jumping
    AttributeKey.NATURAL_FITNESS -> powerAndFitness.naturalFitness
    AttributeKey.COMPOSURE -> mentality.composure
    AttributeKey.CONCENTRATION -> mentality.concentration
    AttributeKey.DECISIONS -> mentality.decisions
    AttributeKey.AGGRESSION -> mentality.aggression
    AttributeKey.WORK_RATE -> mentality.workRate
    AttributeKey.TEAMWORK -> mentality.teamwork
    AttributeKey.DETERMINATION -> mentality.determination
    AttributeKey.LEADERSHIP -> mentality.leadership
    AttributeKey.HANDLING -> goalkeeping?.handling
    AttributeKey.REFLEXES -> goalkeeping?.reflexes
    AttributeKey.ONE_ON_ONES -> goalkeeping?.oneOnOnes
    AttributeKey.DISTRIBUTION -> goalkeeping?.distribution
  }
