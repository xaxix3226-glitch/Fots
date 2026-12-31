package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademyLeague

private val COLUMNS = listOf("P", "W", "D", "L", "GD", "Pts")

@Composable
fun LeagueTableScreen(league: AcademyLeague, onBack: () -> Unit) {
  BackHandler(onBack = onBack)
  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier =
        Modifier
          .safeDrawingPadding()
          .verticalScroll(rememberScrollState())
          .padding(16.dp)
          .testTag("league_table_screen"),
    ) {
      TextButton(onClick = onBack) { Text("Back") }
      Text("Academy League", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      Text(
        "${league.season - 1}/${(league.season % 100).toString().padStart(2, '0')}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 12.dp),
      )
      TableRow("#", "Club", COLUMNS, bold = true)
      league.table.forEachIndexed { index, row ->
        val gd = if (row.goalDifference > 0) "+${row.goalDifference}" else "${row.goalDifference}"
        TableRow(
          position = "${index + 1}",
          club = row.clubName,
          values = listOf("${row.played}", "${row.won}", "${row.drawn}", "${row.lost}", gd, "${row.points}"),
          bold = row.clubId == league.clubId,
          highlighted = row.clubId == league.clubId,
        )
      }
    }
  }
}

@Composable
private fun TableRow(
  position: String,
  club: String,
  values: List<String>,
  bold: Boolean,
  highlighted: Boolean = false,
) {
  val weight = if (bold) FontWeight.Bold else FontWeight.Normal
  val background = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background
  val color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground
  val style = MaterialTheme.typography.bodySmall
  Row(modifier = Modifier.fillMaxWidth().background(background).padding(vertical = 6.dp)) {
    Text(position, Modifier.width(24.dp), color = color, style = style, fontWeight = weight)
    Text(club, Modifier.weight(1f), color = color, style = style, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
    values.forEachIndexed { index, value ->
      Text(
        value,
        Modifier.width(if (index >= 4) 34.dp else 24.dp),
        color = color,
        style = style,
        fontWeight = weight,
        textAlign = TextAlign.End,
      )
    }
  }
}
