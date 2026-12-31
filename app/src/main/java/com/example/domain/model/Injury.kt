package com.example.domain.model

data class Injury(
  val id: String,
  val name: String,
  val severity: InjurySeverity,
  val daysRemaining: Int,
  val recurrenceCount: Int,
  val physioUsed: Boolean = false,
) {
  init {
    require(id.isNotBlank()) { "Injury id must not be blank" }
    require(name.isNotBlank()) { "Injury name must not be blank" }
    require(daysRemaining >= 0) { "Injury daysRemaining must be >= 0" }
    require(recurrenceCount >= 0) { "Injury recurrenceCount must be >= 0" }
  }
}
