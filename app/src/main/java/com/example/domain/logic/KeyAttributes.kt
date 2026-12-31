package com.example.domain.logic

import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeKey.*
import com.example.domain.model.Position

/** The attributes that matter most for each position. */
object KeyAttributes {
  fun forPosition(position: Position): Set<AttributeKey> =
    when (position) {
      Position.GK -> AttributeKey.entries.filter { it.group.name == "GOALKEEPING" }.toSet() + setOf(CONCENTRATION, COMPOSURE)
      Position.CB -> setOf(TACKLING, MARKING, HEADING, POSITIONING, STRENGTH, JUMPING, CONCENTRATION, ANTICIPATION)
      Position.LB, Position.RB -> setOf(TACKLING, MARKING, CROSSING, PACE, STAMINA, POSITIONING, WORK_RATE)
      Position.CDM -> setOf(TACKLING, MARKING, POSITIONING, PASSING, STRENGTH, STAMINA, DECISIONS, ANTICIPATION)
      Position.CM -> setOf(PASSING, VISION, FIRST_TOUCH, DECISIONS, STAMINA, TEAMWORK, WORK_RATE)
      Position.CAM -> setOf(PASSING, VISION, FIRST_TOUCH, DRIBBLING, FLAIR, DECISIONS, COMPOSURE)
      Position.LM, Position.RM -> setOf(CROSSING, PASSING, DRIBBLING, PACE, STAMINA, WORK_RATE, FIRST_TOUCH)
      Position.LW, Position.RW -> setOf(DRIBBLING, PACE, ACCELERATION, CROSSING, AGILITY, FLAIR, FIRST_TOUCH)
      Position.ST -> setOf(SHOOTING, HEADING, FIRST_TOUCH, COMPOSURE, ANTICIPATION, PACE, ACCELERATION, STRENGTH)
    }
}
