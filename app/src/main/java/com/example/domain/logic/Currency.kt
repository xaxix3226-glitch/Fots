package com.example.domain.logic

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Currency conversion and formatting helpers. Entire game economy uses euros (€). */
object Currency {
  const val RAND_PER_EURO: Long = 20L
  private val randAmountRegex = Regex("""([+-]?)R([0-9][0-9,]*)""")

  /** Converts a legacy South African rand amount to euros at R20 = €1 (rounded half-up). */
  fun randToEuro(rand: Long): Long {
    if (rand == 0L) return 0L
    val absRand = abs(rand)
    val converted = (absRand + RAND_PER_EURO / 2L) / RAND_PER_EURO
    return if (rand < 0L) -converted else converted
  }

  /** Formats a whole euro amount like "€1,250" or "-€5". */
  fun formatEuro(amount: Long): String {
    val formatted = NumberFormat.getIntegerInstance(Locale.US).format(abs(amount))
    return if (amount < 0L) "-€$formatted" else "€$formatted"
  }

  /** Formats a Transfermarkt-style market value like "€5k", "€625k", "€16.5m", or "€167m". */
  fun formatMarketValue(value: Long): String {
    val safe = value.coerceAtLeast(0L)
    return when {
      safe >= 1_000_000L -> {
        val m = safe / 1_000_000.0
        val roundedTwo = ((m * 100.0).toLong()) / 100.0
        val text =
          if (safe % 1_000_000L == 0L) {
            (safe / 1_000_000L).toString()
          } else if (safe % 100_000L == 0L) {
            String.format(Locale.US, "%.1f", m)
          } else {
            String.format(Locale.US, "%.2f", roundedTwo).trimEnd('0').trimEnd('.')
          }
        "€${text}m"
      }
      safe >= 1_000L -> {
        val k = safe / 1_000L
        if (safe % 1_000L == 0L) "€${k}k"
        else "€${String.format(Locale.US, "%.1f", safe / 1_000.0)}k"
      }
      else -> "€$safe"
    }
  }

  /** Rewrites legacy "R123" / "+R1,200" / "-R50" tokens inside saved message bodies to euros. */
  fun rewriteRandTextToEuro(text: String): String =
    randAmountRegex.replace(text) { match ->
      val sign = match.groupValues[1]
      val digits = match.groupValues[2].replace(",", "")
      val randVal = digits.toLongOrNull() ?: return@replace match.value
      val euro = randToEuro(randVal)
      "$sign€$euro"
    }
}
