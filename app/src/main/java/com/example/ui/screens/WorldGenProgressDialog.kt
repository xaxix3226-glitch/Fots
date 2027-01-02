package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary

data class WorldGenProgressState(
  val isRunning: Boolean = false,
  val progress: Float = 0f,
  val stageLabel: String = "",
  val reportMessage: String? = null,
)

@Composable
fun WorldGenProgressOverlay(
  state: WorldGenProgressState,
  onDismissReport: () -> Unit,
) {
  if (state.isRunning) {
    Dialog(
      onDismissRequest = {},
      properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth().testTag("world_gen_progress_dialog"),
        shape = MaterialTheme.shapes.large,
        color = NavySurface,
        border = BorderStroke(1.dp, NavyOutlineSubtle),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Building world database",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          LinearProgressIndicator(
            progress = { state.progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().testTag("world_gen_progress_bar"),
            color = TealPrimary,
          )
          Text(
            text = "${state.stageLabel} (${(state.progress.coerceIn(0f, 1f) * 100).toInt()}%)",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }
  } else if (state.reportMessage != null) {
    AlertDialog(
      onDismissRequest = onDismissReport,
      containerColor = NavySurface,
      title = {
        Text(
          text = "World ready",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = state.reportMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          modifier = Modifier.testTag("world_gen_report_text"),
        )
      },
      confirmButton = {
        TextButton(
          onClick = onDismissReport,
          modifier = Modifier.heightIn(min = 48.dp).testTag("world_gen_report_ok"),
        ) {
          Text("OK", color = TealPrimary)
        }
      },
    )
  }
}
