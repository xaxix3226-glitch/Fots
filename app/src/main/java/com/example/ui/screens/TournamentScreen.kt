package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.model.AcademyTier
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SaveGame
import com.example.domain.model.TournamentDayMode
import com.example.domain.model.TournamentOffer
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentScreen(
  save: SaveGame,
  isBusy: Boolean,
  errorMessage: String?,
  eligibilityChecker: (TournamentOffer) -> Stage6MonthCoordinator.TournamentEligibility,
  onEnterOffer: (TournamentOffer) -> Unit,
  onSneakIntoOffer: (TournamentOffer) -> Unit,
  onSelectDayMode: (TournamentDayMode) -> Unit,
  onLeaveFinishedTournament: () -> Unit,
  onHistoryClicked: () -> Unit = {},
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val active = save.activeTournament
  var showAwardsDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_tournaments_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("tournaments_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        actions = {
          OutlinedButton(
            onClick = onHistoryClicked,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, NavyOutline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp).testTag("tournaments_history_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_history),
              style = MaterialTheme.typography.labelLarge,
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
    bottomBar = {
      if (active?.finished == true) {
        Surface(
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Button(
              onClick = onLeaveFinishedTournament,
              enabled = !isBusy,
              shape = MaterialTheme.shapes.medium,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .widthIn(max = 560.dp)
                  .heightIn(min = 52.dp)
                  .testTag("tournament_leave_button"),
            ) {
              Text(
                text = stringResource(id = R.string.action_leave_tournament),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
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
        if (errorMessage != null) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, RoseErrorBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
        }

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text =
                "${stringResource(id = R.string.label_money)}: " +
                  stringResource(id = R.string.label_money_format, save.player.money),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "${stringResource(id = R.string.label_energy)}: " +
                  stringResource(id = R.string.label_energy_value_format, save.player.energy),
              style = MaterialTheme.typography.bodyMedium,
              color = energyColorFor(save.player.energy),
            )
            if (save.player.academyTier == AcademyTier.MID || save.player.academyTier == AcademyTier.HIGH) {
              Text(
                text = "${stringResource(id = R.string.label_coach_trust)}: ${save.coachTrust}",
                style = MaterialTheme.typography.bodyMedium,
                color =
                  if (save.coachTrust < 40) {
                    MaterialTheme.colorScheme.error
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                modifier = Modifier.testTag("tournaments_coach_trust"),
              )
            }
            if (save.player.age < SCHOOL_END_AGE && save.tournamentsBlockedBySchool) {
              Text(
                text = stringResource(id = R.string.label_school_blocked_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        if (active != null) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border =
              BorderStroke(
                1.dp,
                if (active.wonTrophy) DeltaPositive else MaterialTheme.colorScheme.primary,
              ),
            modifier = Modifier.fillMaxWidth().testTag("active_tournament_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = active.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (active.paidByCoach) {
                Text(
                  text = stringResource(id = R.string.label_tournament_coach_paid),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Text(
                text =
                  when {
                    active.wonTrophy -> stringResource(id = R.string.label_tournament_champion)
                    active.finished -> stringResource(id = R.string.label_tournament_eliminated)
                    active.isFinal -> stringResource(id = R.string.label_tournament_final)
                    else ->
                      stringResource(
                        id = R.string.label_tournament_day_format,
                        active.currentDay,
                        active.totalDays,
                      )
                  },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (active.wonTrophy) DeltaPositive else MaterialTheme.colorScheme.primary,
              )
              active.lastDaySummary?.let { summary ->
                Text(
                  text = summary,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (active.finished && active.championName.isNotBlank()) {
                Text(
                  text = "Champion: ${active.championName}",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = TealPrimary,
                )
                if (active.finalScore.isNotBlank()) {
                  Text(
                    text = "Final: ${active.finalScore}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (active.finished && active.finalAwards.isNotEmpty()) {
                active.finalAwards.forEach { (cat, winner) ->
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(cat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(winner, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                  }
                }
              }
              if (active.finalAwardStandings.isNotEmpty()) {
                OutlinedButton(
                  onClick = { showAwardsDialog = true },
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, TealPrimary),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("tournament_awards_race_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_awards_race),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
              if (!active.finished) {
                TournamentDayMode.entries.forEach { mode ->
                  val energyLabel =
                    if (mode.energyDelta >= 0) "+${mode.energyDelta} energy"
                    else "${mode.energyDelta} energy"
                  val modifierTag = "tournament_mode_${mode.name.lowercase()}"
                  if (mode == TournamentDayMode.PLAY_FULLY) {
                    Button(
                      onClick = { onSelectDayMode(mode) },
                      enabled = !isBusy,
                      shape = MaterialTheme.shapes.medium,
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = MaterialTheme.colorScheme.primary,
                          contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag(modifierTag),
                    ) {
                      Text(
                        text = "${mode.displayName} ($energyLabel)",
                        style = MaterialTheme.typography.labelLarge,
                      )
                    }
                  } else {
                    OutlinedButton(
                      onClick = { onSelectDayMode(mode) },
                      enabled = !isBusy,
                      shape = MaterialTheme.shapes.medium,
                      border = BorderStroke(1.dp, NavyOutline),
                      colors =
                        ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag(modifierTag),
                    ) {
                      Text(
                        text = "${mode.displayName} ($energyLabel)",
                        style = MaterialTheme.typography.labelLarge,
                      )
                    }
                  }
                }
              }
            }
          }
        } else if (save.tournamentOffers.isEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(id = R.string.label_tournament_no_offers),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(20.dp),
            )
          }
        } else {
          save.tournamentOffers.forEachIndexed { idx, offer ->
            val eligibility = eligibilityChecker(offer)
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth().testTag("tournament_offer_$idx"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = offer.name,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    stringResource(
                      id = R.string.label_tournament_offer_meta_format,
                      offer.totalDays,
                      offer.entryFee,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text =
                    stringResource(
                      id = R.string.label_tournament_prizes_format,
                      offer.winnerPrize,
                      offer.runnerUpPrize,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                if (!eligibility.canEnterFreely && eligibility.reason != null) {
                  Text(
                    text = eligibility.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("tournament_block_reason_$idx"),
                  )
                }
                if (eligibility.canSneakIn) {
                  Text(
                    text = stringResource(id = R.string.label_tournament_sneak_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  OutlinedButton(
                    onClick = { onSneakIntoOffer(offer) },
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tournament_sneak_$idx"),
                  ) {
                    Text(
                      text = stringResource(id = R.string.action_sneak_in),
                      style = MaterialTheme.typography.labelLarge,
                    )
                  }
                } else {
                  Button(
                    onClick = { onEnterOffer(offer) },
                    enabled = eligibility.canEnterFreely && !isBusy,
                    shape = MaterialTheme.shapes.medium,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tournament_enter_$idx"),
                  ) {
                    Text(
                      text = stringResource(id = R.string.action_enter),
                      style = MaterialTheme.typography.labelLarge,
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

  if (showAwardsDialog && active != null) {
    AwardsRaceDialog(
      title = "${active.name} · Awards",
      standings = active.finalAwardStandings,
      onDismiss = { showAwardsDialog = false },
    )
  }
}
