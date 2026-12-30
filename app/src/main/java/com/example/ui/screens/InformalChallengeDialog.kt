package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ActiveChallengeState
import com.example.ui.theme.DeltaNegative
import com.example.ui.theme.DeltaPositive

@Composable
fun InformalChallengeDialog(
  challenge: ActiveChallengeState,
  onContinue: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = {},
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(
        text = stringResource(id = R.string.dialog_challenge_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text =
            stringResource(
              id = R.string.label_challenge_test_format,
              challenge.attribute.displayName,
              challenge.attributeValue,
            ),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            if (challenge.succeeded) stringResource(id = R.string.label_challenge_pass)
            else stringResource(id = R.string.label_challenge_fail),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = if (challenge.succeeded) DeltaPositive else DeltaNegative,
        )
        if (challenge.reputationGain > 0) {
          Text(
            text = stringResource(id = R.string.label_challenge_rep_gain),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        challenge.injuryTriggered?.let { inj ->
          Text(
            text =
              stringResource(
                id = R.string.label_match_injury_format,
                inj.name,
                inj.daysRemaining,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onContinue,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.testTag("challenge_continue_button"),
      ) {
        Text(text = stringResource(id = R.string.action_continue))
      }
    },
  )
}
