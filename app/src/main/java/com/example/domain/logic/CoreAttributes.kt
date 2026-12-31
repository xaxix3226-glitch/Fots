package com.example.domain.logic

import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeKey.*
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.valueOf

/**
 * The attributes you see: 18 outfield plus 4 goalkeeping. Each is the average of the detailed values
 * underneath it, so training and older saves carry over unchanged.
 */
enum class CoreAttribute(val displayName: String, val category: String, val members: List<AttributeKey>) {
  FIRST_TOUCH_CORE("First touch", "Technical", listOf(FIRST_TOUCH)),
  DRIBBLING_CORE("Dribbling", "Technical", listOf(DRIBBLING, FLAIR)),
  PASSING_CORE("Passing", "Technical", listOf(PASSING, WEAK_FOOT)),
  CROSSING_CORE("Crossing", "Technical", listOf(CROSSING, CORNERS)),
  SHOOTING_CORE("Shooting", "Technical", listOf(SHOOTING, FREE_KICKS, PENALTIES)),
  HEADING_CORE("Heading", "Technical", listOf(HEADING, JUMPING)),
  TACKLING_CORE("Tackling", "Technical", listOf(TACKLING, MARKING)),
  COMPOSURE_CORE("Composure", "Mental", listOf(COMPOSURE, CONCENTRATION)),
  ANTICIPATION_CORE("Anticipation", "Mental", listOf(ANTICIPATION, DECISIONS)),
  VISION_CORE("Vision", "Mental", listOf(VISION)),
  POSITIONING_CORE("Positioning", "Mental", listOf(POSITIONING)),
  WORK_RATE_CORE("Work rate", "Mental", listOf(WORK_RATE, AGGRESSION, DETERMINATION)),
  TEAMWORK_CORE("Teamwork", "Mental", listOf(TEAMWORK, LEADERSHIP)),
  PACE_CORE("Pace", "Physical", listOf(PACE)),
  ACCELERATION_CORE("Acceleration", "Physical", listOf(ACCELERATION)),
  AGILITY_CORE("Agility", "Physical", listOf(AGILITY, BALANCE)),
  STRENGTH_CORE("Strength", "Physical", listOf(STRENGTH)),
  STAMINA_CORE("Stamina", "Physical", listOf(STAMINA, NATURAL_FITNESS)),
  HANDLING_CORE("Handling", "Goalkeeping", listOf(HANDLING)),
  REFLEXES_CORE("Reflexes", "Goalkeeping", listOf(REFLEXES)),
  ONE_ON_ONES_CORE("One on ones", "Goalkeeping", listOf(ONE_ON_ONES)),
  DISTRIBUTION_CORE("Distribution", "Goalkeeping", listOf(DISTRIBUTION));

  /** Value including training progress, or null if this player has none of these. */
  fun exact(attributes: PlayerAttributes): Double? {
    val values = members.mapNotNull { attributes.valueOf(it) }
    return if (values.isEmpty()) null else values.sumOf { it.value + it.progress } / values.size
  }

  fun level(attributes: PlayerAttributes): Int = exact(attributes)?.toInt()?.coerceAtLeast(1) ?: 1

  companion object {
    fun of(key: AttributeKey): CoreAttribute = entries.first { key in it.members }
  }
}
