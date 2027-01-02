package com.example.ui.screens

import com.example.domain.logic.Stage7Engine
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.AcademyLeague
import com.example.domain.model.ClubDefinition
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.MONTHLY_EFFORT_BUDGET
import com.example.domain.model.SaveGame
import com.example.domain.model.StrikerDrillType
import java.util.Locale

data class ThisMonthSummary(
  val title: String,
  val subtitle: String,
)

data class NextMatchSummary(
  val headline: String,
  val competition: String,
  val lastFive: String,
  val isPendingPlay: Boolean,
)

data class LeagueWindowRow(
  val rank: Int,
  val clubId: String,
  val clubName: String,
  val points: Int,
  val isMe: Boolean,
)

data class UnplayedDrillPrompt(
  val slotIndex: Int,
  val drillType: StrikerDrillType,
  val level: Int,
  val allUnplayedSlots: List<Triple<Int, StrikerDrillType, Int>>,
)

/** Maps happiness (0..100) to a compact morale word for the Home status card. */
fun moraleLabelFor(happiness: Int): String =
  when {
    happiness >= 75 -> "Great"
    happiness >= 55 -> "Good"
    happiness >= 35 -> "Okay"
    else -> "Low"
  }

/** Shows numeric recent average rating when matches have been played, otherwise "-". */
fun formDisplayFor(save: SaveGame): String =
  if (save.recentMatchRatings.isNotEmpty()) {
    String.format(Locale.US, "%.1f", save.recentMatchRatings.average())
  } else {
    "-"
  }

/** Summarises the active monthly plan's chosen drills/groups and points used. */
fun thisMonthSummaryFor(save: SaveGame): ThisMonthSummary {
  val plan = save.trainingPlan
  val isStriker = StrikerDrillEngine.isEligible(save.player.position)
  val drillLabels = mutableListOf<String>()

  if (isStriker) {
    val slots = save.drillProgress.normalizedSlots()
    if (plan.drill1Points > 0) {
      drillLabels += slots.getOrNull(0)?.drillType?.displayName ?: "Drill 1"
    }
    if (plan.drill2Points > 0) {
      drillLabels += slots.getOrNull(1)?.drillType?.displayName ?: "Drill 2"
    }
  } else {
    if (plan.drill1Points > 0) {
      drillLabels += plan.drill1Group?.displayName ?: "Drill 1"
    }
    if (plan.drill2Points > 0) {
      drillLabels += plan.drill2Group?.displayName ?: "Drill 2"
    }
  }

  val title =
    when {
      drillLabels.isNotEmpty() -> drillLabels.joinToString(" · ")
      plan.totalAllocatedPoints > 0 -> "Rest & recovery"
      else -> "No drills set"
    }
  val used = plan.totalAllocatedPoints
  return ThisMonthSummary(
    title = title,
    subtitle = "$used of $MONTHLY_EFFORT_BUDGET points set",
  )
}

/** Builds the Next Match card from real fixtures/pending match and the team's last-5 form. */
fun nextMatchSummaryFor(
  save: SaveGame,
  currentClub: ClubDefinition?,
  league: AcademyLeague?,
): NextMatchSummary {
  val pro = save.proCareer
  val isPro = pro != null
  val competition =
    when {
      isPro && currentClub != null -> Stage7Engine.divisionLabel(currentClub)
      currentClub != null -> "Academy League"
      else -> "Street & Cups"
    }
  val pendingMatch =
    save.activeTournamentMatch
      ?: save.activeAcademyWeekRun?.pendingMatch
      ?: save.activeMonthRun?.pendingMatch
      ?: pro?.activeWeekRun?.pendingMatch

  val tableEntry =
    league?.table?.firstOrNull { it.clubId == currentClub?.id }
      ?: save.leagueSeason?.table?.firstOrNull { it.clubId == currentClub?.id }
  val lastFive = tableEntry?.lastFive?.takeLast(5)?.joinToString("").orEmpty()

  if (pendingMatch != null) {
    return NextMatchSummary(
      headline = pendingMatch.title.ifBlank { "Match ready" },
      competition = competition,
      lastFive = lastFive,
      isPendingPlay = true,
    )
  }

  val season = save.leagueSeason
  val clubId = currentClub?.id
  if (season != null && clubId != null) {
    val nextFixture =
      season.fixtures.firstOrNull { !it.played && (it.homeClubId == clubId || it.awayClubId == clubId) }
    if (nextFixture != null) {
      val isHome = nextFixture.homeClubId == clubId
      val oppId = if (isHome) nextFixture.awayClubId else nextFixture.homeClubId
      val oppName = season.clubNames[oppId] ?: prettyId(oppId)
      val venue = if (isHome) "(H)" else "(A)"
      return NextMatchSummary(
        headline = "$oppName $venue",
        competition = competition,
        lastFive = lastFive,
        isPendingPlay = false,
      )
    }
  }

  return NextMatchSummary(
    headline = if (currentClub == null) "No club yet" else "No fixture scheduled",
    competition = competition,
    lastFive = lastFive,
    isPendingPlay = false,
  )
}

/** Returns a short single-line preview for the newest unread inbox/offer item. */
fun latestUnreadPreviewFor(save: SaveGame): String? {
  val unreadInbox = save.inbox.messages.lastOrNull { it.unread || it.isPendingOffer }
  if (unreadInbox != null) {
    return "${unreadInbox.sender}: ${unreadInbox.title}"
  }
  val unreadPro = save.proCareer?.messages?.lastOrNull { it.unread || it.isOffer }
  if (unreadPro != null) {
    return unreadPro.title
  }
  if (save.proCareer == null) {
    if (save.proContractOffer != null) return "Pro contract offer available"
    val invite = save.trialInvites.firstOrNull()
    if (invite != null) return "Trial invite: ${invite.clubName}"
    val offer = save.academyOffers.firstOrNull()
    if (offer != null) return "Academy offer: ${offer.clubName}"
  }
  return null
}

/** Returns a 3-row window of the league table centered around [clubId] (or top/bottom 3 at edges). */
fun leagueWindowFor(table: List<LeagueTableEntry>, clubId: String?): List<LeagueWindowRow> {
  if (table.isEmpty() || clubId == null) return emptyList()
  val myIndex = table.indexOfFirst { it.clubId == clubId }
  if (myIndex < 0) return emptyList()
  val size = table.size
  val windowSize = minOf(3, size)
  val start =
    when {
      myIndex == 0 -> 0
      myIndex == size - 1 -> (size - windowSize).coerceAtLeast(0)
      else -> (myIndex - 1).coerceIn(0, (size - windowSize).coerceAtLeast(0))
    }
  val endExclusive = (start + windowSize).coerceAtMost(size)
  return (start until endExclusive).map { idx ->
    val entry = table[idx]
    LeagueWindowRow(
      rank = idx + 1,
      clubId = entry.clubId,
      clubName = entry.clubName,
      points = entry.points,
      isMe = entry.clubId == clubId,
    )
  }
}

/** Finds assigned striker drill(s) with points > 0 that haven't been played or skipped yet this month. */
fun firstUnplayedStrikerDrill(save: SaveGame): UnplayedDrillPrompt? {
  if (!StrikerDrillEngine.isEligible(save.player.position)) return null
  val slots = save.drillProgress.normalizedSlots()
  val unplayed = mutableListOf<Triple<Int, StrikerDrillType, Int>>()
  val pointsList = listOf(save.trainingPlan.drill1Points, save.trainingPlan.drill2Points)
  for (i in 0..1) {
    val pts = pointsList[i]
    val slot = slots[i]
    val type = slot.drillType
    if (pts > 0 && type != null && !slot.isCompleted) {
      unplayed += Triple(i, type, slot.level)
    }
  }
  val first = unplayed.firstOrNull() ?: return null
  return UnplayedDrillPrompt(
    slotIndex = first.first,
    drillType = first.second,
    level = first.third,
    allUnplayedSlots = unplayed,
  )
}
