package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.domain.model.LeagueFixture
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.MIN_STATS_AVG_RATING_MATCHES
import com.example.domain.model.RivalPlayer
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueScreen(
  season: LeagueSeasonRecord?,
  userClubId: String?,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedFixture by remember { mutableStateOf<LeagueFixture?>(null) }
  var selectedPlayer by remember { mutableStateOf<RivalPlayer?>(null) }
  var showAwardsDialog by remember { mutableStateOf(false) }

  val tabs =
    listOf(
      stringResource(id = R.string.tab_league_table),
      stringResource(id = R.string.tab_league_fixtures),
      stringResource(id = R.string.tab_league_stats),
      stringResource(id = R.string.tab_league_my_stats),
    )

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = stringResource(id = R.string.screen_league_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            if (season != null) {
              Text(
                text = season.seasonLabel + if (season.completed) " · Final" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("league_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        actions = {
          if (season != null) {
            OutlinedButton(
              onClick = { showAwardsDialog = true },
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, TealPrimary),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp).testTag("league_awards_race_button"),
            ) {
              Text(
                text = stringResource(id = R.string.action_awards_race),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (season == null) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .padding(24.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("league_empty_state"),
          ) {
            Text(
              text = stringResource(id = R.string.label_league_no_season),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      } else {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .widthIn(max = 600.dp),
        ) {
          TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = TealPrimary,
            indicator = { tabPositions ->
              TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                color = TealPrimary,
              )
            },
          ) {
            tabs.forEachIndexed { idx, label ->
              Tab(
                selected = selectedTab == idx,
                onClick = { selectedTab = idx },
                modifier = Modifier.heightIn(min = 48.dp).testTag("league_tab_$idx"),
                text = {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selectedTab == idx) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
              )
            }
          }

          when (selectedTab) {
            0 -> LeagueTableTab(season = season, userClubId = userClubId)
            1 -> LeagueFixturesTab(season = season, userClubId = userClubId, onFixtureClick = { selectedFixture = it })
            2 -> LeagueStatsTab(season = season, onPlayerClick = { selectedPlayer = it })
            3 -> LeagueMyStatsTab(season = season, userClubId = userClubId)
          }
        }
      }
    }
  }

  selectedFixture?.let { fx ->
    season?.let { s ->
      FixtureDetailDialog(
        fixture = fx,
        season = s,
        onDismiss = { selectedFixture = null },
      )
    }
  }

  selectedPlayer?.let { p ->
    season?.let { s ->
      PlayerSeasonDialog(
        player = p,
        clubName = s.clubNames[p.teamId] ?: p.teamId,
        onDismiss = { selectedPlayer = null },
      )
    }
  }

  if (showAwardsDialog && season != null) {
    AwardsRaceDialog(
      title = stringResource(id = R.string.title_league_awards_race),
      standings = season.awardStandings,
      onDismiss = { showAwardsDialog = false },
    )
  }
}

@Composable
private fun LeagueTableTab(
  season: LeagueSeasonRecord,
  userClubId: String?,
) {
  val tableScroll = rememberScrollState()
  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("league_table_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, NavyOutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.horizontalScroll(tableScroll).padding(12.dp)) {
          Row(
            modifier = Modifier.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TableCell("#", 28.dp, true, TextAlign.Center, TextSecondary)
            TableCell("Club", 136.dp, true, TextAlign.Start, TextSecondary)
            TableCell("P", 28.dp, true, TextAlign.Center, TextSecondary)
            TableCell("W", 28.dp, true, TextAlign.Center, TextSecondary)
            TableCell("D", 28.dp, true, TextAlign.Center, TextSecondary)
            TableCell("L", 28.dp, true, TextAlign.Center, TextSecondary)
            TableCell("GF", 32.dp, true, TextAlign.Center, TextSecondary)
            TableCell("GA", 32.dp, true, TextAlign.Center, TextSecondary)
            TableCell("GD", 36.dp, true, TextAlign.Center, TextSecondary)
            TableCell("Pts", 36.dp, true, TextAlign.Center, TealPrimary)
            TableCell("Last 5", 88.dp, true, TextAlign.Center, TextSecondary)
          }
          HorizontalDivider(color = NavyOutlineSubtle)
          season.table.forEachIndexed { idx, row ->
            val isMine = row.clubId == userClubId
            Surface(
              color = if (isMine) TealContainer else MaterialTheme.colorScheme.surface,
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.padding(vertical = 2.dp),
            ) {
              Row(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val fg = if (isMine) TealOnContainer else MaterialTheme.colorScheme.onSurface
                TableCell("${idx + 1}", 28.dp, isMine, TextAlign.Center, fg)
                TableCell(row.clubName, 136.dp, isMine, TextAlign.Start, fg)
                TableCell("${row.played}", 28.dp, false, TextAlign.Center, fg)
                TableCell("${row.won}", 28.dp, false, TextAlign.Center, fg)
                TableCell("${row.drawn}", 28.dp, false, TextAlign.Center, fg)
                TableCell("${row.lost}", 28.dp, false, TextAlign.Center, fg)
                TableCell("${row.goalsFor}", 32.dp, false, TextAlign.Center, fg)
                TableCell("${row.goalsAgainst}", 32.dp, false, TextAlign.Center, fg)
                val gdLabel = if (row.goalDifference > 0) "+${row.goalDifference}" else "${row.goalDifference}"
                TableCell(gdLabel, 36.dp, false, TextAlign.Center, fg)
                TableCell("${row.points}", 36.dp, true, TextAlign.Center, if (isMine) TealOnContainer else TealPrimary)
                Row(
                  modifier = Modifier.width(88.dp),
                  horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                ) {
                  if (row.lastFive.isEmpty()) {
                    Text("—", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  } else {
                    row.lastFive.forEach { res ->
                      val resColor =
                        when (res) {
                          "W" -> DeltaPositive
                          "L" -> RoseError
                          else -> TextSecondary
                        }
                      Text(
                        text = res,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = resColor,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    if (season.completed && season.awardWinners.isNotEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, TealPrimary),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(id = R.string.label_season_award_winners),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = TealPrimary,
            )
            season.awardWinners.forEach { (cat, winner) ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(cat, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(winner, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TableCell(
  text: String,
  width: androidx.compose.ui.unit.Dp,
  bold: Boolean,
  align: TextAlign,
  color: androidx.compose.ui.graphics.Color,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
    color = color,
    textAlign = align,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.width(width).padding(horizontal = 2.dp),
  )
}

@Composable
private fun LeagueFixturesTab(
  season: LeagueSeasonRecord,
  userClubId: String?,
  onFixtureClick: (LeagueFixture) -> Unit,
) {
  val grouped =
    remember(season.fixtures) {
      season.fixtures
        .groupBy { it.monthNumber to it.weekNumber }
        .toSortedMap(
          compareBy<Pair<Int, Int>>(
            { (month, _) -> if (month < 8) month + 12 else month },
            { (_, week) -> week },
          ),
        )
    }
  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("league_fixtures_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    grouped.forEach { (monthWeek, fixtures) ->
      val (monthNum, weekNum) = monthWeek
      item(key = "hdr_${monthNum}_$weekNum") {
        Text(
          text = "${monthFullName(monthNum)} · Week $weekNum",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = TealPrimary,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      items(fixtures, key = { it.matchId }) { fx ->
        val homeName = season.clubNames[fx.homeClubId] ?: fx.homeClubId
        val awayName = season.clubNames[fx.awayClubId] ?: fx.awayClubId
        val involvesUser = fx.homeClubId == userClubId || fx.awayClubId == userClubId
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, if (involvesUser) TealPrimary else NavyOutlineSubtle),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .then(
                if (fx.played) Modifier.clickable(role = Role.Button) { onFixtureClick(fx) } else Modifier
              ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = homeName,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (fx.homeClubId == userClubId) FontWeight.Bold else FontWeight.Normal),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Surface(
              shape = MaterialTheme.shapes.small,
              color = if (fx.played) NavySurfaceElevated else MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.padding(horizontal = 8.dp),
            ) {
              Text(
                text = if (fx.played) "${fx.homeGoals} – ${fx.awayGoals}" else "vs",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (fx.played) TealPrimary else TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Text(
              text = awayName,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (fx.awayClubId == userClubId) FontWeight.Bold else FontWeight.Normal),
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.End,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LeagueStatsTab(
  season: LeagueSeasonRecord,
  onPlayerClick: (RivalPlayer) -> Unit,
) {
  val topScorers = remember(season.allPlayers) { season.allPlayers.filter { it.goals > 0 }.sortedWith(compareByDescending<RivalPlayer> { it.goals }.thenBy { it.appearances }).take(10) }
  val topAssists = remember(season.allPlayers) { season.allPlayers.filter { it.assists > 0 }.sortedWith(compareByDescending<RivalPlayer> { it.assists }.thenBy { it.appearances }).take(10) }
  val topRatings = remember(season.allPlayers) { season.allPlayers.filter { it.appearances >= MIN_STATS_AVG_RATING_MATCHES }.sortedByDescending { it.averageRating }.take(10) }
  val topTackles = remember(season.allPlayers) { season.allPlayers.filter { it.tackles > 0 }.sortedByDescending { it.tackles }.take(10) }
  val topSaves = remember(season.allPlayers) { season.allPlayers.filter { it.saves > 0 }.sortedByDescending { it.saves }.take(10) }
  val topCleanSheets = remember(season.allPlayers) { season.allPlayers.filter { it.cleanSheets > 0 }.sortedByDescending { it.cleanSheets }.take(10) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("league_stats_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { StatsSectionCard("Top Scorers", topScorers, season.clubNames, { "${it.goals}" }, onPlayerClick) }
    item { StatsSectionCard("Top Assists", topAssists, season.clubNames, { "${it.assists}" }, onPlayerClick) }
    item { StatsSectionCard("Average Rating (5+ matches)", topRatings, season.clubNames, { "%.2f".format(it.averageRating) }, onPlayerClick) }
    item { StatsSectionCard("Tackles", topTackles, season.clubNames, { "${it.tackles}" }, onPlayerClick) }
    item { StatsSectionCard("Saves", topSaves, season.clubNames, { "${it.saves}" }, onPlayerClick) }
    item { StatsSectionCard("Clean Sheets", topCleanSheets, season.clubNames, { "${it.cleanSheets}" }, onPlayerClick) }
  }
}

@Composable
private fun StatsSectionCard(
  title: String,
  players: List<RivalPlayer>,
  clubNames: Map<String, String>,
  valueFn: (RivalPlayer) -> String,
  onPlayerClick: (RivalPlayer) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = TealPrimary,
      )
      if (players.isEmpty()) {
        Text(
          text = stringResource(id = R.string.label_stats_none_yet),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      } else {
        players.forEachIndexed { idx, p ->
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { onPlayerClick(p) }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "${idx + 1}. ${p.name}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (p.isUser) FontWeight.Bold else FontWeight.Medium),
                color = if (p.isUser) TealPrimary else MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${clubNames[p.teamId] ?: p.teamId} · ${p.position.name} · ${p.appearances}m",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
            Text(
              text = valueFn(p),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = if (p.isUser) TealPrimary else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LeagueMyStatsTab(
  season: LeagueSeasonRecord,
  userClubId: String?,
) {
  val me = season.playerStats
  val clubName = userClubId?.let { season.clubNames[it] } ?: season.clubNames[me.teamId] ?: ""
  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("league_my_stats"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, TealPrimary),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = me.name,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "$clubName · ${me.position.name}",
            style = MaterialTheme.typography.bodyMedium,
            color = TealPrimary,
          )
          HorizontalDivider(color = NavyOutlineSubtle)
          StatLineRow("Appearances", "${me.appearances}")
          StatLineRow("Starts", "${me.starts}")
          StatLineRow("Goals", "${me.goals}")
          StatLineRow("Assists", "${me.assists}")
          StatLineRow("Tackles", "${me.tackles}")
          StatLineRow("Saves", "${me.saves}")
          StatLineRow("Average rating", if (me.ratingCount == 0) "—" else "%.2f".format(me.averageRating))
          StatLineRow("Form", me.form.displayName)
        }
      }
    }
  }
}

@Composable
private fun StatLineRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
  }
}

@Composable
private fun FixtureDetailDialog(
  fixture: LeagueFixture,
  season: LeagueSeasonRecord,
  onDismiss: () -> Unit,
) {
  val homeName = season.clubNames[fixture.homeClubId] ?: fixture.homeClubId
  val awayName = season.clubNames[fixture.awayClubId] ?: fixture.awayClubId
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NavyOutline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "$homeName ${fixture.homeGoals} – ${fixture.awayGoals} $awayName",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = TealPrimary,
        )
        Column(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Scorers", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
          Text(
            text = (fixture.homeScorers + fixture.awayScorers).takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "No goals",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text("Assists", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
          Text(
            text = (fixture.homeAssisters + fixture.awayAssisters).takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "None",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (fixture.playerStatLines.isNotEmpty()) {
            Text("Ratings", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            fixture.playerStatLines.sortedByDescending { it.rating }.forEach { line ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                  text = "${line.playerName} (${line.position.name})",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (line.isUser) FontWeight.Bold else FontWeight.Normal),
                  color = if (line.isUser) TealPrimary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "%.1f".format(line.rating),
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = if (line.isUser) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = TealPrimary),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(id = R.string.action_close))
          }
        }
      }
    }
  }
}

@Composable
private fun PlayerSeasonDialog(
  player: RivalPlayer,
  clubName: String,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NavyOutline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(player.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
        Text("$clubName · ${player.position.name} · Age ${player.age}", style = MaterialTheme.typography.bodyMedium, color = TealPrimary)
        HorizontalDivider(color = NavyOutlineSubtle)
        StatLineRow("Appearances", "${player.appearances}")
        StatLineRow("Starts", "${player.starts}")
        StatLineRow("Goals", "${player.goals}")
        StatLineRow("Assists", "${player.assists}")
        StatLineRow("Tackles", "${player.tackles}")
        StatLineRow("Saves", "${player.saves}")
        StatLineRow("Clean sheets", "${player.cleanSheets}")
        StatLineRow("Average rating", if (player.ratingCount == 0) "—" else "%.2f".format(player.averageRating))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = TealPrimary),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(id = R.string.action_close))
          }
        }
      }
    }
  }
}

private fun monthFullName(month: Int): String =
  when (month) {
    1 -> "January"
    2 -> "February"
    3 -> "March"
    4 -> "April"
    5 -> "May"
    6 -> "June"
    7 -> "July"
    8 -> "August"
    9 -> "September"
    10 -> "October"
    11 -> "November"
    12 -> "December"
    else -> "Month $month"
  }
