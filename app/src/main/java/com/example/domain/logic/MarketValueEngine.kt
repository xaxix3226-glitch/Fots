package com.example.domain.logic

import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubTier
import com.example.domain.model.MARKET_VALUE_MAX_EURO
import com.example.domain.model.MARKET_VALUE_MIN_EURO
import com.example.domain.model.MAX_MARKET_VALUE_HISTORY
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.SquadLevel
import com.example.domain.model.valueOf
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Market value formula and update calendar (Transfermarkt-style, euros).
 * Computes key-attribute average internally for valuation only; never stores or exposes an overall rating.
 */
object MarketValueEngine {
  /** Period key for semi-annual valuation windows: "YYYY-01" (Jan) or "YYYY-07" (Jul). */
  fun periodKey(isoDate: String): String {
    val year = isoDate.take(4)
    val month = isoDate.substring(5, 7).toIntOrNull() ?: 1
    val windowMonth = if (month >= 7) "07" else "01"
    return "$year-$windowMonth"
  }

  /** True when the given ISO date is in a market value update month (January or July). */
  fun isUpdateMonth(isoDate: String): Boolean {
    val month = isoDate.substring(5, 7).toIntOrNull() ?: return false
    return month == 1 || month == 7
  }

  fun periodLabel(isoDate: String): String = GameCalendar.formatMonthYear(isoDate)

  /** Internal key-attribute average for pricing (never stored or displayed). */
  fun internalKeyAverage(position: Position, attributes: PlayerAttributes): Double {
    val keys = KeyAttributes.forPosition(position)
    val values = keys.mapNotNull { key -> attributes.valueOf(key)?.let { it.value + it.progress } }
    return if (values.isEmpty()) 5.0 else values.average()
  }

  fun ageMultiplier(age: Int): Double =
    when {
      age <= 13 -> 0.50
      age == 14 -> 0.60
      age == 15 -> 0.75
      age == 16 -> 0.90
      age == 17 || age == 18 -> 1.10
      age in 19..23 -> 1.20
      age in 24..26 -> 1.10
      age == 27 -> 1.00
      age == 28 -> 0.85
      age == 29 -> 0.70
      age == 30 -> 0.50
      age == 31 -> 0.38
      age == 32 -> 0.28
      age == 33 -> 0.20
      else -> 0.12
    }

  fun levelMultiplier(level: SquadLevel, club: ClubDefinition?): Double =
    when (level) {
      SquadLevel.U13 -> 0.05
      SquadLevel.U15 -> 0.10
      SquadLevel.U16 -> 0.20
      SquadLevel.U19 -> 0.50
      SquadLevel.U21 -> 1.00
      SquadLevel.FIRST_TEAM ->
        when (club?.tier) {
          ClubTier.A -> 20.0
          ClubTier.B -> if (club.nationId == "england" && club.midGroup == 2) 4.0 else 8.0
          ClubTier.C, null -> 1.5
        }
    }

  fun formMultiplier(appearances: Int, averageRating: Double): Double =
    if (appearances <= 0) 1.0
    else (1.0 + (averageRating - 7.0) * 0.15).coerceIn(0.85, 1.25)

  fun statsMultiplier(position: Position, stats: ClubPlayerStats): Double {
    if (stats.appearances <= 0) return 1.0
    val apps = stats.appearances.toDouble()
    val bonus =
      when (position) {
        Position.GK -> ((stats.cleanSheets * 0.8) + (stats.saves * 0.06)) / apps * 0.20
        Position.CB, Position.LB, Position.RB -> ((stats.cleanSheets * 0.6) + (stats.tackles * 0.08)) / apps * 0.20
        else -> ((stats.goals + stats.assists * 0.7) / apps) * 0.15
      }
    return (1.0 + bonus).coerceIn(1.0, 1.20)
  }

  /**
   * Computes market value in whole euros using:
   * value = roundNice(base * age * level * form * stats)
   * where base = 1,000,000 * 1.5^(keyAvg - 12).
   */
  fun calculate(
    keyAvg: Double,
    age: Int,
    level: SquadLevel,
    club: ClubDefinition?,
    position: Position,
    stats: ClubPlayerStats,
  ): Long {
    val base = 1_000_000.0 * 1.5.pow(keyAvg - 12.0)
    val raw =
      base *
        ageMultiplier(age) *
        levelMultiplier(level, club) *
        formMultiplier(stats.appearances, stats.averageRating) *
        statsMultiplier(position, stats)
    return roundValue(raw)
  }

  fun calculate(
    attributes: PlayerAttributes,
    age: Int,
    level: SquadLevel,
    club: ClubDefinition?,
    position: Position,
    stats: ClubPlayerStats,
  ): Long =
    calculate(
      keyAvg = internalKeyAverage(position, attributes),
      age = age,
      level = level,
      club = club,
      position = position,
      stats = stats,
    )

  fun roundValue(raw: Double): Long {
    val clamped = raw.coerceIn(MARKET_VALUE_MIN_EURO.toDouble(), MARKET_VALUE_MAX_EURO.toDouble())
    val step =
      when {
        clamped < 100_000.0 -> 5_000.0
        clamped < 1_000_000.0 -> 25_000.0
        clamped < 10_000_000.0 -> 100_000.0
        else -> 500_000.0
      }
    val rounded = (clamped / step).roundToLong() * step.toLong()
    return rounded.coerceIn(MARKET_VALUE_MIN_EURO, MARKET_VALUE_MAX_EURO)
  }

  fun appendHistory(
    existing: List<MarketValueEntry>,
    dateIso: String,
    newValue: Long,
    previousValue: Long,
  ): List<MarketValueEntry> {
    val delta = if (existing.isEmpty() && previousValue == 0L) 0L else newValue - previousValue
    val entry =
      MarketValueEntry(
        dateIso = dateIso,
        label = periodLabel(dateIso),
        value = newValue,
        delta = delta,
      )
    return (existing + entry).takeLast(MAX_MARKET_VALUE_HISTORY)
  }
}
