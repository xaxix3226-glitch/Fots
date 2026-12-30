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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ProMessage
import com.example.domain.model.SaveGame
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
  save: SaveGame,
  activeClub: ClubDefinition?,
  parentClub: ClubDefinition?,
  isTransferWindow: Boolean,
  canRequestLoan: Boolean,
  canRequestTransfer: Boolean,
  canRefuseToPlay: Boolean,
  feedbackMessage: String?,
  isBusy: Boolean,
  onRequestLoan: () -> Unit,
  onRequestTransfer: () -> Unit,
  onRefuseToPlay: () -> Unit,
  onAcceptOffer: (messageId: String) -> Unit,
  onDeclineOffer: (messageId: String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val pro = save.proCareer
  val offers = pro?.messages?.filter { it.isOffer }.orEmpty()
  val inbox = pro?.messages?.filterNot { it.isOffer }.orEmpty()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_messages_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("messages_back_button"),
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
      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (feedbackMessage != null) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().testTag("messages_feedback_banner"),
            ) {
              Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }

        if (pro != null) {
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth().testTag("messages_club_status_card"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = stringResource(id = R.string.label_pro_club_actions_header),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                val statusSummary =
                  when {
                    pro.isFreeAgent -> stringResource(id = R.string.label_pro_free_agent)
                    activeClub != null -> {
                      val div = Stage7Engine.divisionLabel(activeClub)
                      val loanNote =
                        parentClub?.let { " · " + stringResource(id = R.string.label_pro_on_loan_format, it.name) }
                          ?: ""
                      "${activeClub.name} · $div$loanNote"
                    }
                    else -> stringResource(id = R.string.label_club_none)
                  }
                Text(
                  text = statusSummary,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                if (!pro.isFreeAgent) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "${stringResource(id = R.string.label_coach_trust)}: ${save.coachTrust}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.testTag("messages_coach_trust"),
                    )
                    Text(
                      text = stringResource(id = R.string.label_pro_role_format, pro.role.displayName),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (save.coachTrust < 20) {
                    Text(
                      text = stringResource(id = R.string.label_pro_frozen_out),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }
                  if (pro.refusingToPlay) {
                    Text(
                      text = stringResource(id = R.string.label_pro_refusing_play),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }
                  if (isTransferWindow) {
                    Text(
                      text = stringResource(id = R.string.label_pro_transfer_window_open),
                      style = MaterialTheme.typography.bodySmall,
                      color = DeltaPositive,
                    )
                  }
                  HorizontalDivider(color = NavyOutlineSubtle)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedButton(
                      onClick = onRequestLoan,
                      enabled = !isBusy && canRequestLoan,
                      shape = MaterialTheme.shapes.medium,
                      border = BorderStroke(1.dp, NavyOutline),
                      modifier =
                        Modifier
                          .weight(1f)
                          .heightIn(min = 48.dp)
                          .testTag("messages_request_loan_button"),
                    ) {
                      Text(
                        text = stringResource(id = R.string.action_request_loan),
                        style = MaterialTheme.typography.labelMedium,
                      )
                    }
                    OutlinedButton(
                      onClick = onRequestTransfer,
                      enabled = !isBusy && canRequestTransfer,
                      shape = MaterialTheme.shapes.medium,
                      border = BorderStroke(1.dp, NavyOutline),
                      modifier =
                        Modifier
                          .weight(1f)
                          .heightIn(min = 48.dp)
                          .testTag("messages_request_transfer_button"),
                    ) {
                      Text(
                        text = stringResource(id = R.string.action_request_transfer),
                        style = MaterialTheme.typography.labelMedium,
                      )
                    }
                  }
                  if (isTransferWindow) {
                    OutlinedButton(
                      onClick = onRefuseToPlay,
                      enabled = !isBusy && canRefuseToPlay,
                      shape = MaterialTheme.shapes.medium,
                      border = BorderStroke(1.dp, NavyOutline),
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .testTag("messages_refuse_play_button"),
                    ) {
                      Text(
                        text = stringResource(id = R.string.action_refuse_to_play),
                        style = MaterialTheme.typography.labelLarge,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (offers.isNotEmpty()) {
          item {
            Text(
              text = stringResource(id = R.string.label_pro_offers_header),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          items(offers, key = { it.id }) { offer ->
            ProOfferMessageCard(
              message = offer,
              isBusy = isBusy,
              onAccept = { onAcceptOffer(offer.id) },
              onDecline = { onDeclineOffer(offer.id) },
            )
          }
        }

        item {
          Text(
            text = stringResource(id = R.string.label_pro_messages_header),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (inbox.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(id = R.string.label_pro_no_messages),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
              )
            }
          }
        } else {
          items(inbox, key = { it.id }) { msg ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth().testTag("message_card_${msg.id}"),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = msg.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = msg.dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = msg.body,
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
}

@Composable
private fun ProOfferMessageCard(
  message: ProMessage,
  isBusy: Boolean,
  onAccept: () -> Unit,
  onDecline: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    modifier = Modifier.fillMaxWidth().testTag("offer_card_${message.id}"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = message.title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = message.dateLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = message.body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onAccept,
          enabled = !isBusy,
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("offer_accept_${message.id}"),
        ) {
          Text(
            text = stringResource(id = R.string.action_accept),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        OutlinedButton(
          onClick = onDecline,
          enabled = !isBusy,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, NavyOutline),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("offer_decline_${message.id}"),
        ) {
          Text(
            text = stringResource(id = R.string.action_decline),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}
