package com.example.domain.model

const val STRIKER_DRILL_SLOT_COUNT: Int = 2
const val DRILL_MAX_LEVEL: Int = 25
const val FINISHING_TOTAL_SHOTS: Int = 10

const val AERIAL_TOTAL_CROSSES: Int = 8
const val FIRST_TOUCH_TOTAL_BALLS: Int = 10

enum class StrikerDrillType(
  val displayName: String,
  val primaryAttribute: AttributeKey,
  val secondaryAttribute: AttributeKey,
  val tertiaryAttribute: AttributeKey?,
) {
  FINISHING(
    displayName = "Finishing",
    primaryAttribute = AttributeKey.SHOOTING,
    secondaryAttribute = AttributeKey.COMPOSURE,
    tertiaryAttribute = AttributeKey.WEAK_FOOT,
  ),
  AERIAL(
    displayName = "Aerial",
    primaryAttribute = AttributeKey.HEADING,
    secondaryAttribute = AttributeKey.JUMPING,
    tertiaryAttribute = AttributeKey.STRENGTH,
  ),
  FIRST_TOUCH(
    displayName = "First touch",
    primaryAttribute = AttributeKey.FIRST_TOUCH,
    secondaryAttribute = AttributeKey.BALANCE,
    tertiaryAttribute = AttributeKey.CONCENTRATION,
  ),
  CONES(
    displayName = "Cones",
    primaryAttribute = AttributeKey.DRIBBLING,
    secondaryAttribute = AttributeKey.AGILITY,
    tertiaryAttribute = AttributeKey.FLAIR,
  ),
  SPRINTS(
    displayName = "Sprints",
    primaryAttribute = AttributeKey.PACE,
    secondaryAttribute = AttributeKey.ACCELERATION,
    tertiaryAttribute = null,
  ),
}

enum class DrillGrade(
  val label: String,
  val gainMultiplier: Double,
  val canUnlockNext: Boolean,
) {
  S("S", 1.50, true),
  A("A", 1.25, true),
  B("B", 1.00, false),
  C("C", 0.60, false),
  SKIP("Skip", 1.00, false),
}

data class DrillSlotState(
  val drillType: StrikerDrillType? = null,
  val level: Int = 1,
  val grade: DrillGrade? = null,
  val hits: Int? = null,
  val totalShots: Int? = null,
) {
  val isCompleted: Boolean
    get() = drillType != null && grade != null

  val displaySummary: String
    get() {
      val type = drillType ?: return "Empty"
      val g = grade ?: return "${type.displayName} Lv $level (Not played)"
      return if (g == DrillGrade.SKIP) {
        "${type.displayName} Lv $level · Skipped"
      } else {
        "${type.displayName} Lv $level · ${g.label}"
      }
    }
}

data class DrillProgressState(
  val unlockedLevels: Map<StrikerDrillType, Int> = emptyMap(),
  val monthlySlots: List<DrillSlotState> = emptyList(),
) {
  fun unlockedLevelFor(type: StrikerDrillType): Int =
    (unlockedLevels[type] ?: 1).coerceIn(1, DRILL_MAX_LEVEL)

  fun normalizedSlots(): List<DrillSlotState> =
    List(STRIKER_DRILL_SLOT_COUNT) { idx ->
      monthlySlots.getOrNull(idx) ?: DrillSlotState()
    }

  fun withSlot(index: Int, slot: DrillSlotState): DrillProgressState {
    if (index !in 0 until STRIKER_DRILL_SLOT_COUNT) return this
    val next = normalizedSlots().toMutableList()
    next[index] = slot
    return copy(monthlySlots = next)
  }

  fun withUnlockedLevel(type: StrikerDrillType, level: Int): DrillProgressState {
    val clamped = level.coerceIn(1, DRILL_MAX_LEVEL)
    val current = unlockedLevelFor(type)
    if (clamped <= current) return this
    val next = unlockedLevels.toMutableMap()
    next[type] = clamped
    return copy(unlockedLevels = next)
  }

  fun clearMonthlySlots(): DrillProgressState =
    copy(monthlySlots = List(STRIKER_DRILL_SLOT_COUNT) { DrillSlotState() })
}
