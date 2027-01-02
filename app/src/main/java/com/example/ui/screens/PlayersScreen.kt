package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.Currency
import com.example.domain.model.ClubCoach
import com.example.domain.model.ClubSquadState
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.SquadLevel
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private enum class PlayersSort(val label: String) {
  VALUE("Value"),
  AGE("Age"),
  GOALS("Goals"),
}

private data class ClubPlayerListRow(
  val id: String,
  val isUser: Boolean,
  val initials: String,
  val name: String,
  val nationalityId: String,
  val position: Position,
  val age: Int,
  val level: SquadLevel,
  val appearances: Int,
  val goals: Int,
  val assists: Int,
  val averageRating: Double,
  val marketValue: Long,
)

/**
 * Transfermarkt-style flat Players screen for the player's current club:
 * - Current level's coach at the top (name, age, nationality).
 * - One flat list of all players at the club including the user (no team headings or tabs).
 * - Filter button for team level, position, and sort (Value default DESC, Age, Goals).
 * - Tapping any row opens that single player's Player ID screen.
 * - Never displays an overall rating.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayersScreen(
  save: SaveGame,
  clubName: String,
  squad: ClubSquadState,
  onPlayerClick: (playerId: String?) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val userLevel = remember(save.proCareer, save.signedProContract, save.playingAgeGroup, save.lastClubAgeGroup, save.player.age) {
    SquadLevel.forSave(save)
  }
  val coach: ClubCoach? = remember(squad, userLevel) { squad.coachAt(userLevel) }

  var selectedLevel by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedPosition by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedSort by rememberSaveable { mutableStateOf(PlayersSort.VALUE) }
  var showFilterDialog by rememberSaveable { mutableStateOf(false) }

  val allRows =
    remember(save, squad, userLevel) {
      val me =
        ClubPlayerListRow(
          id = "__me__",
          isUser = true,
          initials = (save.player.firstName.take(1) + save.player.lastName.take(1)).uppercase(Locale.US),
          name = save.player.name,
          nationalityId = save.player.nationalityId,
          position = save.player.position,
          age = save.player.age,
          level = userLevel,
          appearances = save.seasonTally.appearances,
          goals = save.seasonTally.goals,
          assists = save.seasonTally.assists,
          averageRating = if (save.seasonTally.appearances > 0) save.seasonTally.averageRating else 0.0,
          marketValue = save.marketValue,
        )
      val others =
        squad.players.map { p ->
          ClubPlayerListRow(
            id = p.id,
            isUser = false,
            initials = p.initials,
            name = p.name,
            nationalityId = p.nationalityId,
            position = p.position,
            age = p.age,
            level = p.level,
            appearances = p.seasonStats.appearances,
            goals = p.seasonStats.goals,
            assists = p.seasonStats.assists,
            averageRating = p.seasonStats.averageRating,
            marketValue = p.marketValue,
          )
        }
      listOf(me) + others
    }

  val filteredRows =
    remember(allRows, selectedLevel, selectedPosition, selectedSort) {
      val filtered =
        allRows.filter { row ->
          (selectedLevel == null || row.level.name == selectedLevel) &&
            (selectedPosition == null || row.position.name == selectedPosition)
        }
      when (selectedSort) {
        PlayersSort.VALUE -> filtered.sortedWith(compareByDescending<ClubPlayerListRow> { it.marketValue }.thenBy { it.name })
        PlayersSort.AGE -> filtered.sortedWith(compareBy<ClubPlayerListRow> { it.age }.thenByDescending { it.marketValue })
        PlayersSort.GOALS -> filtered.sortedWith(compareByDescending<ClubPlayerListRow> { it.goals }.thenByDescending { it.assists }.thenByDescending { it.marketValue })
      }
    }

  val activeFilterCount = (if (selectedLevel != null) 1 else 0) + (if (selectedPosition != null) 1 else 0)

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("players_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "Players",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "$clubName · ${filteredRows.size} players",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("players_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        actions = {
          TextButton(
            onClick = { showFilterDialog = true },
            modifier = Modifier.heightIn(min = 48.dp).testTag("players_filter_button"),
          ) {
            Text(
              text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
              color = TealPrimary,
              style = MaterialTheme.typography.labelLarge,
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).testTag("players_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (coach != null) {
          item(key = "coach_${coach.id}") {
            CoachHeaderCard(coach = coach)
          }
        }
        items(items = filteredRows, key = { it.id }) { row ->
          PlayerListRowCard(
            row = row,
            onClick = { onPlayerClick(if (row.isUser) null else row.id) },
          )
        }
      }
    }
  }

  if (showFilterDialog) {
    AlertDialog(
      onDismissRequest = { showFilterDialog = false },
      modifier = Modifier.testTag("players_filter_dialog"),
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text("Filter & sort", color = MaterialTheme.colorScheme.onSurface)
      },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Team", style = MaterialTheme.typography.labelLarge, color = TealPrimary)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedLevel == null,
              onClick = { selectedLevel = null },
              label = { Text("All") },
            )
            SquadLevel.entries.forEach { lvl ->
              FilterChip(
                selected = selectedLevel == lvl.name,
                onClick = { selectedLevel = lvl.name },
                label = { Text(lvl.displayName) },
                modifier = Modifier.testTag("players_filter_team_${lvl.name.lowercase()}"),
              )
            }
          }

          Text("Position", style = MaterialTheme.typography.labelLarge, color = TealPrimary)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedPosition == null,
              onClick = { selectedPosition = null },
              label = { Text("All") },
            )
            Position.entries.forEach { pos ->
              FilterChip(
                selected = selectedPosition == pos.name,
                onClick = { selectedPosition = pos.name },
                label = { Text(pos.name) },
                modifier = Modifier.testTag("players_filter_pos_${pos.name.lowercase()}"),
              )
            }
          }

          Text("Sort by", style = MaterialTheme.typography.labelLarge, color = TealPrimary)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            PlayersSort.entries.forEach { sort ->
              FilterChip(
                selected = selectedSort == sort,
                onClick = { selectedSort = sort },
                label = { Text(sort.label) },
                modifier = Modifier.testTag("players_sort_${sort.name.lowercase()}"),
              )
            }
          }
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            selectedLevel = null
            selectedPosition = null
            selectedSort = PlayersSort.VALUE
          },
        ) {
          Text("Reset", color = TextSecondary)
        }
      },
      confirmButton = {
        TextButton(onClick = { showFilterDialog = false }) {
          Text("Done", color = TealPrimary)
        }
      },
    )
  }
}

@Composable
private fun CoachHeaderCard(coach: ClubCoach) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.5f)),
    modifier = Modifier.fillMaxWidth().testTag("players_coach_card"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(44.dp).background(TealContainer, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = (coach.firstName.take(1) + coach.lastName.take(1)).uppercase(Locale.US),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = TealOnContainer,
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "${coach.level.displayName} coach",
          style = MaterialTheme.typography.labelSmall,
          color = TealPrimary,
        )
        Text(
          text = coach.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Age ${coach.age} · ${prettyId(coach.nationalityId)} · ${coach.style}",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
    }
  }
}

@Composable
private fun PlayerListRowCard(
  row: ClubPlayerListRow,
  onClick: () -> Unit,
) {
  val borderColor = if (row.isUser) TealPrimary else NavyOutlineSubtle
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (row.isUser) 1.5.dp else 1.dp, borderColor),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .clickable(onClick = onClick)
        .testTag(if (row.isUser) "players_row_me" else "players_row_${row.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(40.dp)
            .background(if (row.isUser) TealContainer else MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .border(1.dp, if (row.isUser) TealPrimary else NavyOutlineSubtle, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = row.initials,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = if (row.isUser) TealOnContainer else MaterialTheme.colorScheme.onSurface,
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (row.isUser) "${row.name} (You)" else row.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = if (row.isUser) TealPrimary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${prettyId(row.nationalityId)} · ${row.position.name} · Age ${row.age}",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val ratingText =
          if (row.appearances > 0) String.format(Locale.US, "%.1f", row.averageRating) else "-"
        Text(
          text = "${row.appearances} apps · ${row.goals}G ${row.assists}A · Avg $ratingText",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Text(
        text = Currency.formatMarketValue(row.marketValue),
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = DeltaPositive,
      )
    }
  }
}
