package com.example.domain.model

enum class Position {
  GK,
  CB,
  LB,
  RB,
  CDM,
  CM,
  CAM,
  LM,
  RM,
  LW,
  RW,
  ST;

  val isGoalkeeper: Boolean
    get() = this == GK
}

enum class FamilyWealth {
  STRUGGLING,
  COMFORTABLE,
  WEALTHY,
}

enum class AcademyTier {
  NONE,
  HOME_TEAM,
  MID,
  HIGH,
}

enum class InjurySeverity {
  MINOR,
  MAJOR,
}
