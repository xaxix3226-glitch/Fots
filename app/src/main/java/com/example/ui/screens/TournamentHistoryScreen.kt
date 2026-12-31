package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.TournamentHistoryRecord
import com.example.domain.model.TournamentHistoryTotals
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentHistoryScreen(
  history: List<TournamentHistoryRecord>,
  totals: TournamentHistoryTotals,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedRecord by remember { mutableStateOf<TournamentHistoryRecord?>(null) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAwardsDialog by remember { mutableStateOf(false) }

  BackHandler {
    if (selectedRecord != null) {
      selectedRecord = null
      selectedTab = 0
    } else {
      onBack()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = selectedRecord?.name ?: stringResource(id = R.string.screen_tournament_history_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = {
              if (selectedRecord != null) {
                selectedRecord = null
                selectedTab = 0
              } else {
                onBack()
              }
            },
            modifier = Modifier.testTag("tournament_history_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        actions = {
          selectedRecord?.let { rec ->
            if (rec.awardStandings.isNotEmpty()) {
              OutlinedButton(
                onClick = { showAwardsDialog = true },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, TealPrimary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp).testTag("history_awards_race_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_awards_race),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                )
              }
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
      val current = selectedRecord
      if (current == null) {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .widthIn(max = 600.dp),
        ) {
          // Summary bar
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("history_summary_line"),
          ) {
            Text(
              text =
                stringResource(
                  id = R.string.label_history_summary_format,
                  totals.played,
                  totals.won,
                  totals.runnersUp,
                  totals.totalGoals,
                  totals.totalAssists,
                ),
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = TealPrimary,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }

          if (history.isEmpty()) {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("history_empty_state"),
            ) {
              Text(
                text = stringResource(id = R.string.label_no_tournament_history),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().testTag("history_list"),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              itemsIndexed(history, key = { _, rec -> rec.id }) { idx, rec ->
                val isWin = rec.finalPosition == "Winner"
                Surface(
                  shape = MaterialTheme.shapes.large,
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, if (isWin) TealPrimary else NavyOutlineSubtle),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 56.dp)
                      .clickable(role = Role.Button) {
                        selectedRecord = rec
                        selectedTab = 0
                      }
                      .testTag("history_item_$idx"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                      Text(
                        text = rec.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = rec.monthYear,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Surface(
                      shape = MaterialTheme.shapes.small,
                      color = if (isWin) TealContainer else NavySurfaceElevated,
                      border = BorderStroke(1.dp, if (isWin) TealPrimary else NavyOutline),
                    ) {
                      Text(
                        text = rec.finalPosition,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isWin) TealOnContainer else TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        TournamentHistoryDetailContent(
          record = current,
          selectedTab = selectedTab,
          onSelectTab = { selectedTab = it },
        )
      }
    }
  }

  if (showAwardsDialog && selectedRecord != null) {
    AwardsRaceDialog(
      title = "${selectedRecord!!.name} · Awards",
      standings = selectedRecord!!.awardStandings,
      onDismiss = { showAwardsDialog = false },
    )
  }
}

@Composable
private fun TournamentHistoryDetailContent(
  record: TournamentHistoryRecord,
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
) {
  val tabs =
    listOf(
      stringResource(id = R.string.tab_history_results),
      stringResource(id = R.string.tab_history_my_team),
      stringResource(id = R.string.tab_history_top_players),
      stringResource(id = R.string.tab_history_my_stats),
    )

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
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
          onClick = { onSelectTab(idx) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("history_detail_tab_$idx"),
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

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (selectedTab) {
        0 -> {
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, TealPrimary),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${record.monthYear} · Age ${record.age} · ${record.team}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Finish: ${record.finalPosition}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                if (record.championName.isNotBlank()) {
                  Text("Champion: ${record.championName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                if (record.finalScore.isNotBlank()) {
                  Text("Final: ${record.finalScore}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Entry R${record.entryFee} · Prize R${record.prize}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          itemsIndexed(record.matches) { _, m ->
            val pen = if (m.shootoutHome != null && m.shootoutAway != null) " (${m.shootoutHome}–${m.shootoutAway} pen)" else ""
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.roundName, style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                Text(
                  text = "${m.homeTeam} ${m.homeGoals} – ${m.awayGoals} ${m.awayTeam}$pen",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
        1 -> {
          if (record.myTeamPlayers.isEmpty()) {
            item {
              Text(stringResource(id = R.string.label_stats_none_yet), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          } else {
            itemsIndexed(record.myTeamPlayers, key = { _, p -> p.id }) { _, p ->
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (p.isUser) TealContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (p.isUser) TealPrimary else NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(
                      text = "${p.name} (${p.position.name})",
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (p.isUser) FontWeight.Bold else FontWeight.Medium),
                      color = if (p.isUser) TealOnContainer else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "${p.appearances}m · ${p.goals}G ${p.assists}A · ${p.tackles}T ${p.saves}S",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (p.isUser) TealOnContainer else TextSecondary,
                    )
                  }
                  Text(
                    text = if (p.ratingCount == 0) "—" else "%.2f".format(p.averageRating),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (p.isUser) TealOnContainer else TealPrimary,
                  )
                }
              }
            }
          }
        }
        2 -> {
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Awards", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                if (record.awardWinners.isEmpty()) {
                  Text(stringResource(id = R.string.label_awards_none_yet), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                  record.awardWinners.forEach { (cat, winner) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(cat, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                      Text(winner, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    }
                  }
                }
                HorizontalDivider(color = NavyOutlineSubtle)
                Text("Top Scorers", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                if (record.topScorers.isEmpty()) {
                  Text(stringResource(id = R.string.label_stats_none_yet), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                  record.topScorers.forEachIndexed { idx, entry ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${idx + 1}. ${entry.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                      Text("${entry.value}G", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                    }
                  }
                }
                HorizontalDivider(color = NavyOutlineSubtle)
                Text("Top Assisters", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                if (record.topAssisters.isEmpty()) {
                  Text(stringResource(id = R.string.label_stats_none_yet), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                  record.topAssisters.forEachIndexed { idx, entry ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${idx + 1}. ${entry.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                      Text("${entry.value}A", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = TealPrimary)
                    }
                  }
                }
              }
            }
          }
        }
        3 -> {
          val s = record.playerStats
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, TealPrimary),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Appearances", "${s.appearances}")
                DetailRow("Starts", "${s.starts}")
                DetailRow("Goals", "${s.goals}")
                DetailRow("Assists", "${s.assists}")
                DetailRow("Tackles", "${s.tackles}")
                DetailRow("Saves", "${s.saves}")
                DetailRow("Average rating", if (s.ratingCount == 0) "—" else "%.2f".format(s.averageRating))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
  }
}
