package com.example.domain.logic

import com.example.domain.model.AttributeGroup
import com.example.domain.model.Position

object KeyAttributes {
  fun forPosition(position: Position): List<AttributeGroup> {
    return when (position) {
      Position.GK -> listOf(AttributeGroup.GOALKEEPING, AttributeGroup.MENTALITY)
      Position.CB, Position.LB, Position.RB, Position.CDM -> listOf(AttributeGroup.DEFENDING, AttributeGroup.POWER_AND_FITNESS)
      Position.CM, Position.CAM -> listOf(AttributeGroup.PASSING_AND_SET_PIECES, AttributeGroup.BALL_CONTROL, AttributeGroup.MENTALITY)
      Position.LM, Position.RM, Position.LW, Position.RW -> listOf(AttributeGroup.SPEED, AttributeGroup.BALL_CONTROL)
      Position.ST -> listOf(AttributeGroup.ATTACKING, AttributeGroup.BALL_CONTROL, AttributeGroup.SPEED)
    }
  }
}
