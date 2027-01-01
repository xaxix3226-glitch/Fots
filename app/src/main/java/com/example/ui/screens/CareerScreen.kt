package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.GameCalendar
import com.example.domain.logic.StartingWheel
import com.example.domain.model.AgeGroup
import com.example.domain.model.ClubDefinition
import com.example.domain.model.EnergyBand
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SaveGame
import com.example.ui.theme.EnergyGreen
import com.example.ui.theme.EnergyRed
import com.example.ui.theme.EnergyTrack
import com.example.ui.theme.EnergyYellow
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareerScreen(
  save: SaveGame,
  currentClub: ClubDefinition?,
  isBusy: Boolean,
  errorMessage: String?,
  onPlanClicked: () -> Unit,
  onAttributesClicked: () -> Unit,
  onTournamentsClicked: () -> Unit,
  onJobsClicked: () -> Unit,
  onOpportunitiesClicked: () -> Unit,
  onViewSummaryClicked: () -> Unit,
  onPlayMonthClicked: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  parentClub: ClubDefinition? = null,
  onMessagesClicked: () -> Unit = {},
  onTrophiesClicked: () -> Unit = {},
  onLeagueTableClicked: () -> Unit = {},
  onRelationshipsClicked: () -> Unit = {},
) {
  BackHandler(onBack = onBack)

  val player = save.player
  val pro = save.proCareer
  val isPro = pro != null
  val startingPlace =
    player.academyTier?.let { StartingWheel.sliceFor(it).fullLabel } ?: ""
  val monthYear = GameCalendar.formatMonthYear(player.gameDate)
  val activeInjuries = player.injuries.filter { it.daysRemaining > 0 }
  val inSchool = !isPro && player.age < SCHOOL_END_AGE
  val canSeeJobs = !isPro && player.age >= JOB_MIN_AGE
  val hasPendingMonthMatch =
    save.activeMonthRun?.pendingMatch != null ||
      save.activeAcademyWeekRun?.pendingMatch != null ||
      pro?.activeWeekRun?.pendingMatch != null
  val hasActiveMonthRun =
    save.activeMonthRun != null ||
      save.activeAcademyWeekRun != null ||
      pro?.activeWeekRun != null
  val hasActiveTournamentMatch = save.activeTournamentMatch != null
  val hasActiveTournament = !isPro && save.activeTournament != null && !save.activeTournament.finished
  val monthNum = com.example.domain.logic.Stage7Engine.parseMonth(player.gameDate)
  val isProOffSeason = isPro && (monthNum == 6 || monthNum == 7 || pro?.currentWeek == 0)

  val primaryLabel =
    when {
      pro?.careerCompletedAt23 == true -> stringResource(id = R.string.action_career_summary)
      !isPro && save.activeScenario != null -> stringResource(id = R.string.action_resume_scenario)
      hasActiveTournamentMatch || hasPendingMonthMatch -> stringResource(id = R.string.action_resume_match)
      isPro && hasActiveMonthRun -> stringResource(id = R.string.action_resume_week)
      isPro && isProOffSeason -> stringResource(id = R.string.action_play_offseason)
      isPro -> stringResource(id = R.string.action_play_week)
      save.activeAcademyWeekRun != null -> stringResource(id = R.string.action_resume_week)
      hasActiveMonthRun -> stringResource(id = R.string.action_resume_month)
      else -> stringResource(id = R.string.action_play_month)
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_continue_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("career_back_button"),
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
    bottomBar = {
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
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onPlanClicked,
                enabled = !isBusy && pro?.careerCompletedAt23 != true,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onBackground,
                  ),
                modifier =
                  Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("career_plan_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_plan),
                  style = MaterialTheme.typography.labelLarge,
                )
              }

              OutlinedButton(
                onClick = onAttributesClicked,
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onBackground,
                  ),
                modifier =
                  Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("career_attributes_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_attributes),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }

            if (!isPro && currentClub != null) {
              OutlinedButton(
                onClick = onLeagueTableClicked,
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("career_league_button"),
              ) {
                Text(text = "League table", style = MaterialTheme.typography.labelLarge)
              }
              OutlinedButton(
                onClick = onRelationshipsClicked,
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("career_relationships_button"),
              ) {
                Text(text = "Relationships", style = MaterialTheme.typography.labelLarge)
              }
            }

            if (isPro && pro != null) {
              val unreadCount = pro.unreadCount
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onMessagesClicked,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, if (unreadCount > 0) MaterialTheme.colorScheme.primary else NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("career_messages_button"),
                ) {
                  Text(
                    text =
                      if (unreadCount > 0) {
                        stringResource(id = R.string.action_messages_unread_format, unreadCount)
                      } else {
                        stringResource(id = R.string.action_messages)
                      },
                    style = MaterialTheme.typography.labelLarge,
                  )
                }

                OutlinedButton(
                  onClick = onTrophiesClicked,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.primary,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("career_trophies_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_trophies),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onTournamentsClicked,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.primary,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("career_tournaments_button"),
                ) {
                  Text(
                    text =
                      if (hasActiveTournament) {
                        stringResource(id = R.string.action_resume_tournament)
                      } else {
                        stringResource(id = R.string.action_tournaments)
                      },
                    style = MaterialTheme.typography.labelLarge,
                  )
                }

                if (canSeeJobs) {
                  OutlinedButton(
                    onClick = onJobsClicked,
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, NavyOutline),
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                      ),
                    modifier =
                      Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("career_jobs_button"),
                  ) {
                    Text(
                      text = stringResource(id = R.string.action_jobs),
                      style = MaterialTheme.typography.labelLarge,
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onOpportunitiesClicked,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, if (save.proContractOffer != null || save.trialInvites.isNotEmpty()) MaterialTheme.colorScheme.primary else NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.primary,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("career_opportunities_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_opportunities),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }

                OutlinedButton(
                  onClick = onTrophiesClicked,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.primary,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("career_trophies_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_trophies),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }

              if (save.signedProContract != null) {
                OutlinedButton(
                  onClick = onViewSummaryClicked,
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
                      .testTag("career_view_summary_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_view_summary),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
            }

            Button(
              onClick = if (pro?.careerCompletedAt23 == true) onViewSummaryClicked else onPlayMonthClicked,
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
                  .heightIn(min = 52.dp)
                  .testTag("career_play_month_button"),
            ) {
              Text(
                text = primaryLabel,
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

        HomeHeader(save = save, onAllAttributes = onAttributesClicked, enabled = !isBusy)

        // Player identity & calendar card
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = player.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("career_player_name"),
              )
              if (isPro && pro != null) {
                val proClubLine =
                  when {
                    pro.isFreeAgent -> stringResource(id = R.string.label_pro_free_agent)
                    currentClub != null -> {
                      val div = com.example.domain.logic.Stage7Engine.divisionLabel(currentClub)
                      val loanPart =
                        parentClub?.let { " · " + stringResource(id = R.string.label_pro_on_loan_format, it.name) }
                          ?: ""
                      "${currentClub.name} · $div$loanPart"
                    }
                    else -> stringResource(id = R.string.label_pro_free_agent)
                  }
                Text(
                  text = proClubLine,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("career_starting_place"),
                )
                if (!pro.isFreeAgent) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                  ) {
                    Text(
                      text = stringResource(id = R.string.label_pro_role_format, pro.role.displayName),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.testTag("career_pro_role"),
                    )
                    Text(
                      text = stringResource(id = R.string.label_pro_contract_until_format, pro.contractEndYear),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.testTag("career_pro_contract_end"),
                    )
                  }
                }
              } else {
                Text(
                  text =
                    if (currentClub != null) {
                      "${currentClub.name} · ${currentClub.tier.name} · ${save.effectivePlayingAgeGroup.displayName}"
                    } else {
                      startingPlace.ifBlank { stringResource(id = R.string.label_club_none) }
                    },
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("career_starting_place"),
                )
                if (currentClub != null) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                  ) {
                    Text(
                      text = "${stringResource(id = R.string.label_coach_trust)}: ${save.coachTrust}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.testTag("career_coach_trust"),
                    )
                    Text(
                      text = "${stringResource(id = R.string.label_teammate_harmony)}: ${save.teammateHarmony}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.testTag("career_teammate_harmony"),
                    )
                  }
                }
                if (save.academyWarningActive) {
                  Text(
                    text = stringResource(id = R.string.label_academy_warning_badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("career_academy_warning"),
                  )
                }
                if (save.proPromiseClubId != null && save.signedProContract == null) {
                  Text(
                    text = stringResource(id = R.string.label_promise_badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("career_pro_promise"),
                  )
                }
              }
            }

            HorizontalDivider(color = NavyOutlineSubtle)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  if (isPro && pro != null) {
                    com.example.domain.logic.ProCareerEngine.periodLabel(player.gameDate, pro.currentWeek)
                  } else {
                    monthYear
                  },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("career_month_year"),
              )
              Text(
                text = stringResource(id = R.string.label_age_format, player.age),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("career_player_age"),
              )
            }
          }
        }

        // Energy bar card (green 60-100, yellow 30-59, red 0-29)
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(id = R.string.label_energy),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(id = R.string.label_energy_value_format, player.energy),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = energyColorFor(player.energy),
                modifier = Modifier.testTag("career_energy_value"),
              )
            }
            EnergyBar(
              energy = player.energy,
              modifier = Modifier.testTag("career_energy_bar"),
            )
          }
        }

        // Stage 6 status card: Form (word only), Money, Happiness, and School (hidden at 18+)
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("career_status_card"),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              StatusMetric(
                label = stringResource(id = R.string.label_form),
                value = save.currentForm.displayName,
                testTag = "career_form_value",
                modifier = Modifier.weight(1f),
              )
              StatusMetric(
                label = stringResource(id = R.string.label_money),
                value = stringResource(id = R.string.label_money_format, player.money),
                testTag = "career_money_value",
                modifier = Modifier.weight(1f),
              )
            }

            HorizontalDivider(color = NavyOutlineSubtle)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              StatusMetric(
                label = stringResource(id = R.string.label_happiness),
                value = "${player.happiness}",
                testTag = "career_happiness_value",
                modifier = Modifier.weight(1f),
              )
              if (inSchool) {
                StatusMetric(
                  label = stringResource(id = R.string.label_school),
                  value = "${player.school}",
                  testTag = "career_school_value",
                  modifier = Modifier.weight(1f),
                )
              } else {
                Box(modifier = Modifier.weight(1f))
              }
            }

            if (inSchool && save.tournamentsBlockedBySchool) {
              Text(
                text = stringResource(id = R.string.label_school_blocked_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("career_school_blocked_note"),
              )
            }
          }
        }

        // Active injury card (hidden when healthy)
        if (activeInjuries.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, RoseErrorBorder),
            modifier = Modifier.fillMaxWidth().testTag("career_injury_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_injury_status_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              activeInjuries.forEach { injury ->
                Text(
                  text =
                    stringResource(
                      id = R.string.label_injury_days_format,
                      injury.name,
                      injury.daysRemaining,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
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
private fun StatusMetric(
  label: String,
  value: String,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.testTag(testTag),
    )
  }
}

fun energyColorFor(energy: Int): Color =
  when (EnergyBand.fromEnergy(energy)) {
    EnergyBand.GREEN -> EnergyGreen
    EnergyBand.YELLOW -> EnergyYellow
    EnergyBand.RED -> EnergyRed
  }

@Composable
fun EnergyBar(
  energy: Int,
  modifier: Modifier = Modifier,
) {
  val fraction = (energy.coerceIn(0, 100) / 100f)
  val fillColor = energyColorFor(energy)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(14.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(EnergyTrack),
  ) {
    if (fraction > 0f) {
      Box(
        modifier =
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(fraction)
            .clip(RoundedCornerShape(7.dp))
            .background(fillColor),
      )
    }
  }
}
