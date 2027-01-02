package com.example.domain.logic

import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.PlayerBounds
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import kotlin.random.Random

/**
 * Pure Kotlin player generation engine (zero UI or Android dependencies).
 * Follows Stage 2 rules recorded in DESIGN.md.
 */
class PlayerGenerator(
  private val archetypes: List<Archetype>,
  private val specialSkills: List<SpecialSkill>,
  private val random: Random = Random.Default,
) {

  fun generateNewPlayer(
    firstName: String,
    lastName: String,
    nationalityId: String,
    position: Position,
    hometown: String = "",
  ): Player {
    val wealth = rollFamilyWealth()
    val rolled = rollIdentityAndAttributes(position)

    return Player(
      firstName = firstName,
      lastName = lastName,
      nationalityId = nationalityId,
      hometown = hometown,
      position = position,
      archetypeId = rolled.archetype.id,
      specialSkills = rolled.skills.map { it.id },
      age = PlayerBounds.STARTING_AGE,
      gameDate = PlayerBounds.STARTING_GAME_DATE,
      attributes = rolled.attributes,
      hiddenGrowthRate = rollHiddenGrowthRate(),
      energy = STARTING_ENERGY,
      happiness = STARTING_HAPPINESS,
      school = STARTING_SCHOOL,
      reputation = STARTING_REPUTATION,
      hiddenScoutVisibility = STARTING_SCOUT_VISIBILITY,
      money = startingMoneyFor(wealth),
      familyWealth = wealth,
      academyTier = null,
      injuries = emptyList(),
      heightCm = MatchStrengthEngine.rollHeightCm(position, random),
    )
  }

  /**
   * Regenerates archetype, special skills, and attributes only.
   * All other fields (name, nation, position, family wealth, money, growth rate, meters) stay unchanged.
   */
  fun rerollPlayer(existing: Player): Player {
    val rolled = rollIdentityAndAttributes(existing.position)
    return existing.copy(
      archetypeId = rolled.archetype.id,
      specialSkills = rolled.skills.map { it.id },
      attributes = rolled.attributes,
    )
  }

  private fun rollIdentityAndAttributes(position: Position): RolledBuild {
    val matchingArchetypes = archetypes.filter { position in it.positions }
    require(matchingArchetypes.isNotEmpty()) {
      "No archetypes configured for position ${position.name}"
    }
    val archetype = matchingArchetypes[random.nextInt(matchingArchetypes.size)]
    val skills = rollSpecialSkills(position = position, archetype = archetype)
    val attributes = rollAttributes(position = position, archetype = archetype, skills = skills)
    return RolledBuild(archetype = archetype, skills = skills, attributes = attributes)
  }

  private fun rollSpecialSkills(
    position: Position,
    archetype: Archetype,
  ): List<SpecialSkill> {
    val countRoll = random.nextInt(100)
    val count =
      when {
        countRoll < SKILL_COUNT_ZERO_PERCENT -> 0
        countRoll < SKILL_COUNT_ZERO_PERCENT + SKILL_COUNT_ONE_PERCENT -> 1
        else -> 2
      }
    if (count == 0) return emptyList()

    val archetypeKeys = archetype.keyAttributes.toSet()
    val pool = specialSkills.filter { position !in it.excludedPositions }.toMutableList()
    val selected = mutableListOf<SpecialSkill>()

    repeat(count) {
      if (pool.isEmpty()) return@repeat
      val weights =
        pool.map { skill ->
          val baseWeight = skill.rarity.baseWeight
          if (skill.bonuses.keys.any { it in archetypeKeys }) {
            baseWeight * MATCHING_SKILL_MULTIPLIER
          } else {
            baseWeight
          }
        }
      val totalWeight = weights.sum()
      var pick = random.nextInt(totalWeight)
      var chosenIndex = pool.lastIndex
      for (i in pool.indices) {
        if (pick < weights[i]) {
          chosenIndex = i
          break
        }
        pick -= weights[i]
      }
      selected.add(pool.removeAt(chosenIndex))
    }

    return selected
  }

  private fun rollAttributes(
    position: Position,
    archetype: Archetype,
    skills: List<SpecialSkill>,
  ): PlayerAttributes {
    val activeKeys =
      if (position.isGoalkeeper) {
        AttributeKey.entries
      } else {
        AttributeKey.outfieldKeys
      }

    // Step 1: Every attribute starts at 2..8, middle values more common (symmetric triangular, peak 5).
    val values = mutableMapOf<AttributeKey, Int>()
    for (key in activeKeys) {
      values[key] = rollBaseAttribute()
    }

    // Step 2: Apply archetype +2..+4 bonuses (unchanged), then fixed skill bonuses. Cap at 12 after each addition.
    for (attr in archetype.keyAttributes) {
      val current = values[attr] ?: continue
      val bonus = random.nextInt(BONUS_MIN, BONUS_MAX_INCLUSIVE + 1)
      values[attr] = minOf(BONUS_CAP, current + bonus)
    }
    for (skill in skills) {
      for ((attr, bonus) in skill.bonuses) {
        val current = values[attr] ?: continue
        values[attr] = minOf(BONUS_CAP, current + bonus)
      }
    }

    // Step 3: Rare rolls applied once per attribute afterwards.
    val boostedSet = buildSet {
      addAll(archetype.keyAttributes)
      skills.forEach { addAll(it.bonuses.keys) }
    }
    for (key in activeKeys) {
      val roll = random.nextDouble()
      if (key in boostedSet) {
        when {
          roll < RARE_BOOSTED_16_25_CHANCE -> values[key] = rollRare16To25()
          roll < RARE_BOOSTED_16_25_CHANCE + RARE_BOOSTED_13_15_CHANCE -> {
            values[key] = random.nextInt(13, 16)
          }
        }
      } else {
        if (roll < RARE_OTHER_13_15_CHANCE) {
          values[key] = random.nextInt(13, 16)
        }
      }
    }

    fun attr(key: AttributeKey): AttributeValue = AttributeValue(value = values.getValue(key), progress = 0.0)

    val goalkeeping =
      if (position.isGoalkeeper) {
        GoalkeeperAttributes(
          handling = attr(AttributeKey.HANDLING),
          reflexes = attr(AttributeKey.REFLEXES),
          oneOnOnes = attr(AttributeKey.ONE_ON_ONES),
          distribution = attr(AttributeKey.DISTRIBUTION),
        )
      } else {
        null
      }

    return PlayerAttributes(
      ballControl =
        BallControlAttributes(
          firstTouch = attr(AttributeKey.FIRST_TOUCH),
          dribbling = attr(AttributeKey.DRIBBLING),
          weakFoot = attr(AttributeKey.WEAK_FOOT),
          flair = attr(AttributeKey.FLAIR),
        ),
      passingAndSetPieces =
        PassingAndSetPiecesAttributes(
          passing = attr(AttributeKey.PASSING),
          vision = attr(AttributeKey.VISION),
          crossing = attr(AttributeKey.CROSSING),
          corners = attr(AttributeKey.CORNERS),
          freeKicks = attr(AttributeKey.FREE_KICKS),
          penalties = attr(AttributeKey.PENALTIES),
        ),
      attacking =
        AttackingAttributes(
          shooting = attr(AttributeKey.SHOOTING),
          heading = attr(AttributeKey.HEADING),
        ),
      defending =
        DefendingAttributes(
          tackling = attr(AttributeKey.TACKLING),
          marking = attr(AttributeKey.MARKING),
          positioning = attr(AttributeKey.POSITIONING),
          anticipation = attr(AttributeKey.ANTICIPATION),
        ),
      speed =
        SpeedAttributes(
          pace = attr(AttributeKey.PACE),
          acceleration = attr(AttributeKey.ACCELERATION),
          agility = attr(AttributeKey.AGILITY),
          balance = attr(AttributeKey.BALANCE),
        ),
      powerAndFitness =
        PowerAndFitnessAttributes(
          strength = attr(AttributeKey.STRENGTH),
          stamina = attr(AttributeKey.STAMINA),
          jumping = attr(AttributeKey.JUMPING),
          naturalFitness = attr(AttributeKey.NATURAL_FITNESS),
        ),
      mentality =
        MentalityAttributes(
          composure = attr(AttributeKey.COMPOSURE),
          concentration = attr(AttributeKey.CONCENTRATION),
          decisions = attr(AttributeKey.DECISIONS),
          aggression = attr(AttributeKey.AGGRESSION),
          workRate = attr(AttributeKey.WORK_RATE),
          teamwork = attr(AttributeKey.TEAMWORK),
          determination = attr(AttributeKey.DETERMINATION),
          leadership = attr(AttributeKey.LEADERSHIP),
        ),
      goalkeeping = goalkeeping,
    )
  }

  /**
   * Symmetric triangular distribution over 2..8 (weights 1, 2, 3, 4, 3, 2, 1; mean/mode = 5).
   */
  private fun rollBaseAttribute(): Int =
    random.nextInt(4) + random.nextInt(4) + 2

  /**
   * Exponentially decaying weights over 16..25 so higher values are much rarer.
   * Weights: 16->512, 17->256, 18->128, ..., 24->2, 25->1 (sum = 1023).
   */
  private fun rollRare16To25(): Int {
    var pick = random.nextInt(RARE_16_25_TOTAL_WEIGHT)
    for (offset in 0..9) {
      val weight = 1 shl (9 - offset)
      if (pick < weight) {
        return 16 + offset
      }
      pick -= weight
    }
    return 16
  }

  private fun rollFamilyWealth(): FamilyWealth {
    val roll = random.nextDouble()
    return when {
      roll < WEALTH_STRUGGLING_CHANCE -> FamilyWealth.STRUGGLING
      roll < WEALTH_STRUGGLING_CHANCE + WEALTH_COMFORTABLE_CHANCE -> FamilyWealth.COMFORTABLE
      else -> FamilyWealth.WEALTHY
    }
  }

  private fun rollHiddenGrowthRate(): Double {
    val triangularUnit = (random.nextDouble() + random.nextDouble()) / 2.0
    val raw =
      PlayerBounds.MIN_HIDDEN_GROWTH_RATE +
        triangularUnit * (PlayerBounds.MAX_HIDDEN_GROWTH_RATE - PlayerBounds.MIN_HIDDEN_GROWTH_RATE)
    return raw.coerceIn(PlayerBounds.MIN_HIDDEN_GROWTH_RATE, PlayerBounds.MAX_HIDDEN_GROWTH_RATE)
  }

  private data class RolledBuild(
    val archetype: Archetype,
    val skills: List<SpecialSkill>,
    val attributes: PlayerAttributes,
  )

  companion object {
    const val STARTING_ENERGY: Int = 100
    const val STARTING_HAPPINESS: Int = 70
    const val STARTING_SCHOOL: Int = 70
    const val STARTING_REPUTATION: Int = 0
    const val STARTING_SCOUT_VISIBILITY: Int = 0

    const val WEALTH_STRUGGLING_CHANCE: Double = 0.35
    const val WEALTH_COMFORTABLE_CHANCE: Double = 0.50
    const val STRUGGLING_MONEY: Long = 3L
    const val COMFORTABLE_MONEY: Long = 10L
    const val WEALTHY_MONEY: Long = 30L

    const val SKILL_COUNT_ZERO_PERCENT: Int = 40
    const val SKILL_COUNT_ONE_PERCENT: Int = 45
    const val MATCHING_SKILL_MULTIPLIER: Int = 5

    const val BONUS_MIN: Int = 2
    const val BONUS_MAX_INCLUSIVE: Int = 4
    const val BONUS_CAP: Int = 12

    const val RARE_BOOSTED_16_25_CHANCE: Double = 0.001
    const val RARE_BOOSTED_13_15_CHANCE: Double = 0.03
    const val RARE_OTHER_13_15_CHANCE: Double = 0.002
    private const val RARE_16_25_TOTAL_WEIGHT: Int = 1023

    fun startingMoneyFor(wealth: FamilyWealth): Long =
      when (wealth) {
        FamilyWealth.STRUGGLING -> STRUGGLING_MONEY
        FamilyWealth.COMFORTABLE -> COMFORTABLE_MONEY
        FamilyWealth.WEALTHY -> WEALTHY_MONEY
      }
  }
}
