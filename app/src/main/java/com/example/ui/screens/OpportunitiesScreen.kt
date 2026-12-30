package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.ClubOffer
import com.example.domain.model.SaveGame
import com.example.domain.model.TrialOpportunity
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpportunitiesScreen(
  save: SaveGame,
  message: String?,
  isBusy: Boolean,
  onAcceptProContract: () -> Unit,
  onAskForMoreWage: () -> Unit,
  onAcceptAcademyOffer: (ClubOffer) -> Unit,
  onStartTrial: (TrialOpportunity) -> Unit,
  onPlayTrialDay: () -> Unit,
  onAcknowledgeTrialChallenge: () -> Unit,
  onDismissFinishedTrial: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  var pendingSwitchOffer by remember { mutableStateOf<ClubOffer?>(null) }
  val isJune = Stage7Engine.parseMonth(save.player.gameDate) == 6
  val activeTrial = save.activeTrial
  val trialChallenge = activeTrial?.pendingChallenge

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_opportunities_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("opportunities_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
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
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (message != null) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth().testTag("opportunities_message_banner"),
          ) {
            Text(
              text = message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(16.dp),
            )
          }
        }

        // Pro Contract Offer Card
        save.proContractOffer?.let { offer ->
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().testTag("pro_contract_offer_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_pro_offer_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "${offer.clubName} (${offer.tier.displayName})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(id = R.string.label_pro_offer_wage_format, offer.monthlyWage),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DeltaPositive,
                modifier = Modifier.testTag("pro_contract_wage_text"),
              )
              if (offer.isPromiseHonoured) {
                Text(
                  text = stringResource(id = R.string.label_pro_promise_honoured),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              if (offer.askedForMore) {
                Text(
                  text = stringResource(id = R.string.label_asked_once_note),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = onAcceptProContract,
                  enabled = !isBusy,
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pro_accept_button"),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                ) {
                  Text(text = stringResource(id = R.string.action_accept))
                }
                OutlinedButton(
                  onClick = onAskForMoreWage,
                  enabled = !isBusy && !offer.askedForMore,
                  border = BorderStroke(1.dp, NavyOutline),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pro_ask_more_button"),
                ) {
                  Text(text = stringResource(id = R.string.action_ask_for_more))
                }
              }
              OutlinedButton(
                onClick = onBack,
                enabled = !isBusy,
                border = BorderStroke(1.dp, NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pro_wait_button"),
              ) {
                Text(text = stringResource(id = R.string.action_wait))
              }
            }
          }
        }

        // Active Trial Card
        if (activeTrial != null) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().testTag("active_trial_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_active_trial_title, activeTrial.clubName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!activeTrial.finished) {
                Text(
                  text = stringResource(id = R.string.label_trial_day_format, activeTrial.currentDay),
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              if (activeTrial.dayRatings.isNotEmpty()) {
                Text(
                  text = stringResource(id = R.string.label_trial_avg_format, activeTrial.averageRating),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              activeTrial.lastDaySummary?.let { summary ->
                Text(
                  text = summary,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (activeTrial.finished) {
                Text(
                  text =
                    if (activeTrial.accepted) {
                      stringResource(id = R.string.label_trial_accepted)
                    } else {
                      "${stringResource(id = R.string.label_trial_declined)}: ${activeTrial.rejectionReason.orEmpty()}"
                    },
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                  color = if (activeTrial.accepted) DeltaPositive else MaterialTheme.colorScheme.error,
                  modifier = Modifier.testTag("trial_result_text"),
                )
                Button(
                  onClick = onDismissFinishedTrial,
                  enabled = !isBusy,
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("trial_done_button"),
                ) {
                  Text(text = stringResource(id = R.string.action_done))
                }
              } else {
                Button(
                  onClick = onPlayTrialDay,
                  enabled = !isBusy,
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("trial_play_day_button"),
                ) {
                  Text(text = stringResource(id = R.string.action_play_trial_day, activeTrial.currentDay))
                }
              }
            }
          }
        }

        // Academy Offers (switchable in June only with "Parents agreed")
        if (save.academyOffers.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("academy_offers_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_academy_offers_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!isJune) {
                Text(
                  text = stringResource(id = R.string.label_academy_switch_june_only),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              save.academyOffers.forEachIndexed { idx, offer ->
                if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = offer.clubName,
                      style = MaterialTheme.typography.bodyLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = offer.tier.displayName,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Button(
                    onClick = { pendingSwitchOffer = offer },
                    enabled = !isBusy && isJune,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("academy_switch_button_$idx"),
                  ) {
                    Text(text = stringResource(id = R.string.action_switch_academy))
                  }
                }
              }
            }
          }
        }

        // Scout Invites
        if (save.trialInvites.isNotEmpty()) {
          TrialListCard(
            title = stringResource(id = R.string.label_trial_invites_header),
            items = save.trialInvites,
            isBusy = isBusy || activeTrial != null,
            tagPrefix = "invite",
            onAttend = onStartTrial,
          )
        }

        // Open Trials
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("open_trials_card"),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(id = R.string.label_open_trials_header),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (save.openTrials.isEmpty()) {
              Text(
                text = stringResource(id = R.string.label_no_open_trials),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              save.openTrials.forEachIndexed { idx, trial ->
                if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                TrialRow(
                  trial = trial,
                  enabled = !isBusy && activeTrial == null,
                  testTag = "open_trial_attend_$idx",
                  onAttend = { onStartTrial(trial) },
                )
              }
            }
          }
        }

        // Recent Scout & Club Updates
        if (save.scoutNotices.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("scout_notices_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_scout_notices_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              save.scoutNotices.asReversed().take(6).forEach { notice ->
                Text(
                  text = "• $notice",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  // Parents Agreed confirmation dialog for June academy switch
  pendingSwitchOffer?.let { offer ->
    AlertDialog(
      onDismissRequest = { pendingSwitchOffer = null },
      title = { Text(text = stringResource(id = R.string.dialog_parents_agreed_title)) },
      text = {
        Text(
          text = stringResource(
            id = R.string.dialog_parents_agreed_body,
            offer.clubName,
            offer.tier.displayName,
          )
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingSwitchOffer = null
            onAcceptAcademyOffer(offer)
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("parents_agreed_confirm_button"),
        ) {
          Text(text = stringResource(id = R.string.action_parents_agreed))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingSwitchOffer = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(text = stringResource(id = R.string.action_cancel))
        }
      },
    )
  }

  // Day 2 Trial Challenge Result Dialog
  if (trialChallenge != null) {
    AlertDialog(
      onDismissRequest = onAcknowledgeTrialChallenge,
      title = { Text(text = stringResource(id = R.string.label_trial_challenge_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(
              id = R.string.label_challenge_test_format,
              trialChallenge.attribute.displayName,
              trialChallenge.attributeValue,
            )
          )
          Text(
            text =
              stringResource(
                id =
                  if (trialChallenge.succeeded) {
                    R.string.label_trial_challenge_pass_rating
                  } else {
                    R.string.label_trial_challenge_fail_rating
                  }
              ),
            color = if (trialChallenge.succeeded) DeltaPositive else MaterialTheme.colorScheme.error,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = onAcknowledgeTrialChallenge,
          modifier = Modifier.heightIn(min = 48.dp).testTag("trial_challenge_continue_button"),
        ) {
          Text(text = stringResource(id = R.string.action_continue))
        }
      },
    )
  }
}

@Composable
private fun TrialListCard(
  title: String,
  items: List<TrialOpportunity>,
  isBusy: Boolean,
  tagPrefix: String,
  onAttend: (TrialOpportunity) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      items.forEachIndexed { idx, trial ->
        if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
        TrialRow(
          trial = trial,
          enabled = !isBusy,
          testTag = "${tagPrefix}_attend_$idx",
          onAttend = { onAttend(trial) },
        )
      }
    }
  }
}

@Composable
private fun TrialRow(
  trial: TrialOpportunity,
  enabled: Boolean,
  testTag: String,
  onAttend: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f).padding(end = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = trial.clubName,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text =
          stringResource(
            id = R.string.label_trial_meta_format,
            trial.tier.displayName,
            trial.ageGroup.displayName,
            trial.cost,
          ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (trial.isInvite) {
        Text(
          text = stringResource(id = R.string.label_trial_valid_until_format, trial.expiresDate),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
    OutlinedButton(
      onClick = onAttend,
      enabled = enabled,
      border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.primary else RoseErrorBorder),
      modifier = Modifier.heightIn(min = 48.dp).testTag(testTag),
    ) {
      Text(text = stringResource(id = R.string.action_attend_trial))
    }
  }
}
