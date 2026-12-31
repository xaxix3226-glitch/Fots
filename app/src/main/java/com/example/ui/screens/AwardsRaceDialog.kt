package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.domain.model.LeagueAwardStanding
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary

@Composable
fun AwardsRaceDialog(
  title: String,
  standings: List<LeagueAwardStanding>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NavyOutline),
      modifier = modifier.fillMaxWidth().testTag("awards_race_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(max = 420.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (standings.isEmpty() || standings.all { it.entries.isEmpty() }) {
            Text(
              text = stringResource(id = R.string.label_awards_no_eligible),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            standings.forEach { standing ->
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = NavySurfaceElevated,
                border = BorderStroke(1.dp, NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = standing.category,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TealPrimary,
                  )
                  if (standing.entries.isEmpty()) {
                    Text(
                      text = stringResource(id = R.string.label_awards_none_yet),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    standing.entries.forEachIndexed { idx, candidate ->
                      val rowBg = if (candidate.isUser) TealContainer else MaterialTheme.colorScheme.surface
                      val rowBorder = if (candidate.isUser) TealPrimary else NavyOutlineSubtle
                      val nameColor = if (candidate.isUser) TealOnContainer else MaterialTheme.colorScheme.onSurface
                      Surface(
                        shape = MaterialTheme.shapes.small,
                        color = rowBg,
                        border = BorderStroke(1.dp, rowBorder),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                              text = "${idx + 1}. ${candidate.playerName}",
                              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (candidate.isUser) FontWeight.Bold else FontWeight.Medium),
                              color = nameColor,
                            )
                            Text(
                              text = "${candidate.teamName} · ${candidate.matchesPlayed}m · %.2f".format(candidate.averageRating),
                              style = MaterialTheme.typography.labelSmall,
                              color = if (candidate.isUser) TealOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                          }
                          Text(
                            text = candidate.valueLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (candidate.isUser) TealOnContainer else TealPrimary,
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

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = TealPrimary),
            modifier = Modifier.heightIn(min = 48.dp).testTag("awards_race_close_button"),
          ) {
            Text(text = stringResource(id = R.string.action_close))
          }
        }
      }
    }
  }
}
