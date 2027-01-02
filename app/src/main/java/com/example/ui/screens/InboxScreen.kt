package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.domain.logic.GameCalendar
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubOffer
import com.example.domain.model.InboxMessage
import com.example.domain.model.InboxTab
import com.example.domain.model.ProMessage
import com.example.domain.model.SaveGame
import com.example.domain.model.TrialOpportunity
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.TealPrimary

/**
 * Prompt 22 Inbox screen:
 * - Two tabs: Personal & Professional, newest first.
 * - Shows existing trial invites, academy offers, pro contract/transfer/loan offers inline
 *   with zero duplicates and preserves their existing rules.
 * - Displays expiry labels, saved replies (never reroll), sponsor status, and agent dismissal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
  save: SaveGame,
  activeClub: ClubDefinition?,
  parentClub: ClubDefinition?,
  isTransferWindow: Boolean,
  canRequestLoan: Boolean,
  canRequestTransfer: Boolean,
  canRefuseToPlay: Boolean,
  feedbackMessage: String?,
  isBusy: Boolean,
  onInboxChoiceSelected: (messageId: String, choiceId: String) -> Unit,
  onDismissAgent: () -> Unit,
  onRequestLoan: () -> Unit,
  onRequestTransfer: () -> Unit,
  onRefuseToPlay: () -> Unit,
  onAcceptProOffer: (messageId: String) -> Unit,
  onDeclineProOffer: (messageId: String) -> Unit,
  onOpenOpportunities: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  onTabOpened: (InboxTab) -> Unit = {},
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableStateOf(InboxTab.PROFESSIONAL) }
  LaunchedEffect(selectedTab) {
    onTabOpened(selectedTab)
  }
  val isPro = save.proCareer != null
  val signedAgent = save.relationships.agent
  val activeSponsor = save.inbox.activeSponsor

  val personalMessages = remember(save.inbox.messages) {
    save.inbox.messages
      .filter { it.tab == InboxTab.PERSONAL }
      .sortedByDescending { it.sequenceNumber }
  }
  val professionalMessages = remember(save.inbox.messages) {
    save.inbox.messages
      .filter { it.tab == InboxTab.PROFESSIONAL }
      .sortedByDescending { it.sequenceNumber }
  }

  val proOffers = save.proCareer?.messages?.filter { it.isOffer }.orEmpty()
  val proInfo = save.proCareer?.messages?.filterNot { it.isOffer }.orEmpty()
  val youthTrialInvites = if (!isPro) save.trialInvites else emptyList()
  val youthAcademyOffers = if (!isPro) save.academyOffers else emptyList()
  val youthProOffer = if (!isPro) save.proContractOffer else null

  val personalUnread = personalMessages.count { it.unread || it.isPendingOffer }
  val proUnread =
    professionalMessages.count { it.unread || it.isPendingOffer } +
      proOffers.size +
      proInfo.count { it.unread } +
      youthTrialInvites.size +
      youthAcademyOffers.size +
      (if (youthProOffer != null) 1 else 0)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_inbox_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("inbox_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TabRow(
        selectedTabIndex = selectedTab.ordinal,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.primary,
        indicator = { tabPositions ->
          TabRowDefaults.SecondaryIndicator(
            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
            color = MaterialTheme.colorScheme.primary,
          )
        },
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp),
      ) {
        Tab(
          selected = selectedTab == InboxTab.PERSONAL,
          onClick = { selectedTab = InboxTab.PERSONAL },
          text = {
            val label = stringResource(id = R.string.tab_inbox_personal)
            Text(
              text = if (personalUnread > 0) "$label ($personalUnread)" else label,
              maxLines = 1,
            )
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("inbox_tab_personal"),
        )
        Tab(
          selected = selectedTab == InboxTab.PROFESSIONAL,
          onClick = { selectedTab = InboxTab.PROFESSIONAL },
          text = {
            val label = stringResource(id = R.string.tab_inbox_professional)
            Text(
              text = if (proUnread > 0) "$label ($proUnread)" else label,
              maxLines = 1,
            )
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("inbox_tab_professional"),
        )
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (!feedbackMessage.isNullOrBlank()) {
            item(key = "inbox_feedback") {
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = feedbackMessage,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(14.dp),
                )
              }
            }
          }

          if (selectedTab == InboxTab.PERSONAL) {
            if (personalMessages.isEmpty()) {
              item(key = "personal_empty") {
                EmptyInboxText()
              }
            } else {
              items(personalMessages, key = { it.id }) { msg ->
                InboxMessageCard(
                  message = msg,
                  isBusy = isBusy,
                  onChoiceSelected = { choiceId -> onInboxChoiceSelected(msg.id, choiceId) },
                )
              }
            }
          } else {
            // Active sponsor & signed agent status cards (answer #6: dismissible agent)
            if (activeSponsor != null) {
              item(key = "active_sponsor_card") {
                Surface(
                  color = MaterialTheme.colorScheme.surface,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutlineSubtle),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "Active Sponsor",
                      style = MaterialTheme.typography.labelMedium,
                      color = TealPrimary,
                    )
                    Text(
                      text = "€${activeSponsor.monthlyPay}/month · ${activeSponsor.monthsRemaining} months left",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }

            if (signedAgent != null) {
              item(key = "signed_agent_card") {
                Surface(
                  color = MaterialTheme.colorScheme.surface,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutlineSubtle),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Agent: ${signedAgent.name}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = "5% wage cut · ${if (signedAgent.bond >= 70) "+10%" else "+5%"} offer bonus",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    OutlinedButton(
                      onClick = onDismissAgent,
                      enabled = !isBusy,
                      border = BorderStroke(1.dp, NavyOutline),
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("inbox_dismiss_agent_button"),
                    ) {
                      Text(text = stringResource(id = R.string.action_dismiss_agent))
                    }
                  }
                }
              }
            }

            // Pro career club actions (loan, transfer, refuse to play)
            if (isPro) {
              item(key = "pro_actions_card") {
                Surface(
                  color = MaterialTheme.colorScheme.surface,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutlineSubtle),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    val clubLabel =
                      when {
                        save.proCareer?.isFreeAgent == true -> "Free agent"
                        activeClub != null -> activeClub.name + (parentClub?.let { " (on loan from ${it.name})" } ?: "")
                        else -> "No club"
                      }
                    Text(
                      text = if (isTransferWindow) "$clubLabel · Transfer window open" else clubLabel,
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    save.proCareer?.let { pro ->
                      if (!pro.isFreeAgent) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          Text(
                            text = "${stringResource(id = R.string.label_coach_trust)}: ${save.coachTrust}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("inbox_coach_trust"),
                          )
                          Text(
                            text = stringResource(id = R.string.label_pro_role_format, pro.role.displayName),
                            style = MaterialTheme.typography.bodySmall,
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
                      }
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      OutlinedButton(
                        onClick = onRequestLoan,
                        enabled = !isBusy && canRequestLoan,
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("inbox_request_loan"),
                      ) { Text("Loan", maxLines = 1) }
                      OutlinedButton(
                        onClick = onRequestTransfer,
                        enabled = !isBusy && canRequestTransfer,
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("inbox_request_transfer"),
                      ) { Text("Transfer", maxLines = 1) }
                      OutlinedButton(
                        onClick = onRefuseToPlay,
                        enabled = !isBusy && canRefuseToPlay,
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("inbox_refuse_play"),
                      ) { Text("Sit out", maxLines = 1) }
                    }
                  }
                }
              }
            }

            // Existing pro offers (no duplicates, keep rules)
            items(proOffers, key = { "pro_offer_${it.id}" }) { offer ->
              ProOfferInboxCard(
                message = offer,
                isBusy = isBusy,
                onAccept = { onAcceptProOffer(offer.id) },
                onDecline = { onDeclineProOffer(offer.id) },
              )
            }

            // Existing youth offers / trial invites (linked to Opportunities screen so rules stay intact)
            if (youthProOffer != null) {
              item(key = "youth_pro_offer_${youthProOffer.id}") {
                YouthOfferSummaryCard(
                  title = "Pro contract offer: ${youthProOffer.clubName}",
                  body = "€${youthProOffer.monthlyWage}/month senior contract waiting.",
                  onReview = onOpenOpportunities,
                )
              }
            }
            items(youthAcademyOffers, key = { "acad_offer_${it.id}" }) { offer ->
              YouthAcademyOfferCard(offer = offer, onReview = onOpenOpportunities)
            }
            items(youthTrialInvites, key = { "trial_inv_${it.id}" }) { invite ->
              TrialInviteInboxCard(invite = invite, onReview = onOpenOpportunities)
            }

            // Prompt 22 Professional messages (doctor, fitness, coach, team news, sponsors, agent offers)
            items(professionalMessages, key = { it.id }) { msg ->
              InboxMessageCard(
                message = msg,
                isBusy = isBusy,
                onChoiceSelected = { choiceId -> onInboxChoiceSelected(msg.id, choiceId) },
              )
            }

            // Legacy pro info notices
            items(proInfo, key = { "pro_info_${it.id}" }) { msg ->
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = msg.title,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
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

            val hasAnything =
              activeSponsor != null ||
                signedAgent != null ||
                isPro ||
                proOffers.isNotEmpty() ||
                youthProOffer != null ||
                youthAcademyOffers.isNotEmpty() ||
                youthTrialInvites.isNotEmpty() ||
                professionalMessages.isNotEmpty() ||
                proInfo.isNotEmpty()
            if (!hasAnything) {
              item(key = "pro_empty") { EmptyInboxText() }
            }
          }

          item(key = "inbox_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
      }
    }
  }
}

@Composable
private fun EmptyInboxText() {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 48.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(id = R.string.label_inbox_empty),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun InboxMessageCard(
  message: InboxMessage,
  isBusy: Boolean,
  onChoiceSelected: (choiceId: String) -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, if (message.unread || message.isPendingOffer) MaterialTheme.colorScheme.primary else NavyOutlineSubtle),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("inbox_msg_${message.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${message.sender} · ${message.category.label}",
          style = MaterialTheme.typography.labelMedium,
          color = if (message.unread || message.isPendingOffer) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = message.monthLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Text(
        text = message.body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )

      if (message.isOffer && !message.expiresDateIso.isNullOrBlank() && !message.isAnswered) {
        Text(
          text = "Expires ${GameCalendar.formatMonthYear(message.expiresDateIso)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (!message.replyOutcomeText.isNullOrBlank()) {
        Text(
          text = message.replyOutcomeText,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = DeltaPositive,
        )
      }

      if (!message.isAnswered && message.choices.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          message.choices.forEachIndexed { idx, choice ->
            if (idx == 0) {
              Button(
                onClick = { onChoiceSelected(choice.id) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("inbox_choice_${message.id}_${choice.id}"),
              ) {
                Text(text = choice.label, maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = { onChoiceSelected(choice.id) },
                enabled = !isBusy,
                border = BorderStroke(1.dp, NavyOutline),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("inbox_choice_${message.id}_${choice.id}"),
              ) {
                Text(text = choice.label, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProOfferInboxCard(
  message: ProMessage,
  isBusy: Boolean,
  onAccept: () -> Unit,
  onDecline: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    modifier = Modifier.fillMaxWidth().testTag("inbox_pro_offer_${message.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = message.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (message.expiresAtWindowClose) "Window close" else message.dateLabel,
          style = MaterialTheme.typography.bodySmall,
          color = TealPrimary,
        )
      }
      Text(
        text = message.body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onAccept,
          enabled = !isBusy,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) { Text(stringResource(id = R.string.action_accept)) }
        OutlinedButton(
          onClick = onDecline,
          enabled = !isBusy,
          border = BorderStroke(1.dp, NavyOutline),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) { Text(stringResource(id = R.string.action_decline)) }
      }
    }
  }
}

@Composable
private fun YouthOfferSummaryCard(
  title: String,
  body: String,
  onReview: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
      Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      OutlinedButton(onClick = onReview, border = BorderStroke(1.dp, NavyOutline), modifier = Modifier.heightIn(min = 48.dp)) {
        Text("Review offer")
      }
    }
  }
}

@Composable
private fun YouthAcademyOfferCard(offer: ClubOffer, onReview: () -> Unit) {
  YouthOfferSummaryCard(
    title = "Academy offer: ${offer.clubName}",
    body = "Tier ${offer.tier.name} · June window offer.",
    onReview = onReview,
  )
}

@Composable
private fun TrialInviteInboxCard(invite: TrialOpportunity, onReview: () -> Unit) {
  YouthOfferSummaryCard(
    title = "Trial invite: ${invite.clubName}",
    body = "Expires ${GameCalendar.formatMonthYear(invite.expiresDate)} · Fee €${invite.cost}.",
    onReview = onReview,
  )
}

/**
 * One-time expiring offer dialog before playing on (Answer #7):
 * Accept, Decline, or Later.
 */
@Composable
fun ExpiringOfferDialog(
  offer: InboxMessage,
  onAccept: () -> Unit,
  onDecline: () -> Unit,
  onLater: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onLater,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(
        text = stringResource(id = R.string.title_expiring_offer),
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = offer.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = TealPrimary,
        )
        Text(
          text = offer.body,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        offer.expiresDateIso?.let { exp ->
          Text(
            text = "Expires ${GameCalendar.formatMonthYear(exp)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onAccept,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("expiring_offer_accept"),
      ) {
        Text(stringResource(id = R.string.action_accept))
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
          onClick = onDecline,
          modifier = Modifier.heightIn(min = 48.dp).testTag("expiring_offer_decline"),
        ) {
          Text(stringResource(id = R.string.action_decline), color = MaterialTheme.colorScheme.error)
        }
        TextButton(
          onClick = onLater,
          modifier = Modifier.heightIn(min = 48.dp).testTag("expiring_offer_later"),
        ) {
          Text(stringResource(id = R.string.action_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    },
  )
}
