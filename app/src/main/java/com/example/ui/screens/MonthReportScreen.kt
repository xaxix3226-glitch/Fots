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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.model.InjurySeverity
import com.example.domain.model.MonthReport
import com.example.ui.theme.DeltaNegative
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder

/**
 * Displays only whole-point attribute changes, injuries, energy,
 * and one short coach or self comment for the completed month.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthReportScreen(
  report: MonthReport,
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onContinue)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_month_report_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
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
              .padding(horizontal = 24.dp, vertical = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Button(
            onClick = onContinue,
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
                .testTag("report_continue_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_continue),
              style = MaterialTheme.typography.labelLarge,
            )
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
        // Month header card
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = report.monthLabel,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("report_month_label"),
            )
            Text(
              text = stringResource(id = R.string.label_age_after_format, report.ageAfter),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (report.tally.appearances > 0) {
          ReviewStatsCard(title = "Your month", tally = report.tally, awards = emptyList(), tag = "report_month_stats")
        }
        report.season?.let { season ->
          ReviewStatsCard(
            title = "Season ${season.label} review · ${season.team}",
            tally = season.tally,
            awards = season.awards,
            tag = "report_season_review",
          )
        }

        // Coach or self comment
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text =
                stringResource(
                  id =
                    if (report.isSelfComment) {
                      R.string.label_speaker_self
                    } else {
                      R.string.label_speaker_coach
                    }
                ),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = report.comment,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("report_comment_text"),
            )
          }
        }

        // Energy summary
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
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
                text =
                  stringResource(
                    id = R.string.label_energy_change_format,
                    report.startEnergy,
                    report.endEnergy,
                  ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = energyColorFor(report.endEnergy),
                modifier = Modifier.testTag("report_energy_change"),
              )
            }
            EnergyBar(energy = report.endEnergy)
          }
        }

        // Report card (June / November while under 18)
        report.reportCard?.let { card ->
          Surface(
            shape = MaterialTheme.shapes.large,
            color =
              if (card.tournamentsBlocked) {
                MaterialTheme.colorScheme.errorContainer
              } else {
                MaterialTheme.colorScheme.surface
              },
            border =
              BorderStroke(
                1.dp,
                if (card.tournamentsBlocked) RoseErrorBorder else NavyOutlineSubtle,
              ),
            modifier = Modifier.fillMaxWidth().testTag("report_card_summary"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_report_card_title, card.monthName),
                style = MaterialTheme.typography.titleMedium,
                color =
                  if (card.tournamentsBlocked) {
                    MaterialTheme.colorScheme.onErrorContainer
                  } else {
                    MaterialTheme.colorScheme.primary
                  },
              )
              Text(
                text =
                  stringResource(
                    id = R.string.label_report_card_score_format,
                    card.score,
                    card.band,
                  ),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color =
                  if (card.tournamentsBlocked) {
                    MaterialTheme.colorScheme.onErrorContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
              )
              if (card.tournamentsBlocked) {
                Text(
                  text = stringResource(id = R.string.label_school_blocked_note),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
        }

        // Stage 6 finances, school, happiness, reputation, and match counts
        if (
          report.moneyDelta != 0L ||
          report.reputationDelta != 0 ||
          report.matchesPlayed > 0 ||
          report.challengesPlayed > 0 ||
          report.schoolAfter != null ||
          report.happinessAfter != null
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("report_finances_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_report_finances),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (report.moneyDelta > 0L) {
                Text(
                  text =
                    if (report.isProReport) {
                      stringResource(
                        id = R.string.label_report_pro_wage_format,
                        report.moneyDelta,
                      )
                    } else {
                      stringResource(
                        id = R.string.label_report_money_delta_format,
                        report.moneyDelta,
                        report.allowanceEarned,
                        report.jobPayEarned,
                      )
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = DeltaPositive,
                )
              }
              if (report.matchesPlayed > 0 || report.challengesPlayed > 0) {
                Text(
                  text =
                    stringResource(
                      id = R.string.label_report_activity_format,
                      report.matchesPlayed,
                      report.challengesPlayed,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (report.reputationDelta != 0) {
                val sign = if (report.reputationDelta > 0) "+" else ""
                Text(
                  text =
                    stringResource(
                      id = R.string.label_report_reputation_format,
                      sign,
                      report.reputationDelta,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (report.reputationDelta > 0) {
                      DeltaPositive
                    } else {
                      DeltaNegative
                    },
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                report.happinessAfter?.let { happiness ->
                  Text(
                    text = "${stringResource(id = R.string.label_happiness)}: $happiness",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                report.schoolAfter?.let { school ->
                  Text(
                    text = "${stringResource(id = R.string.label_school)}: $school",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Whole-point attribute changes
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(id = R.string.label_report_changes),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (report.attributeChanges.isEmpty()) {
              Text(
                text = stringResource(id = R.string.label_report_no_changes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              report.attributeChanges.forEachIndexed { idx, change ->
                if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = change.attribute.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  val sign = if (change.delta > 0) "+" else ""
                  Text(
                    text = "${change.oldValue} → ${change.newValue} ($sign${change.delta})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (change.delta > 0) DeltaPositive else DeltaNegative,
                  )
                }
              }
            }
          }
        }

        // Striker training drills summary
        if (report.drillSummaries.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("report_striker_drills_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Striker drills",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              report.drillSummaries.forEachIndexed { idx, line ->
                if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                Text(
                  text = line,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Injuries (only shown if any occurred or recovered)
        if (
          report.newInjuries.isNotEmpty() ||
          report.recoveredInjuryNames.isNotEmpty() ||
          report.majorInjuryLossAttribute != null
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color =
              if (report.newInjuries.isNotEmpty()) {
                MaterialTheme.colorScheme.errorContainer
              } else {
                MaterialTheme.colorScheme.surface
              },
            border =
              BorderStroke(
                1.dp,
                if (report.newInjuries.isNotEmpty()) RoseErrorBorder else NavyOutlineSubtle,
              ),
            modifier = Modifier.fillMaxWidth().testTag("report_injuries_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_report_injuries),
                style = MaterialTheme.typography.titleMedium,
                color =
                  if (report.newInjuries.isNotEmpty()) {
                    MaterialTheme.colorScheme.onErrorContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
              )
              report.newInjuries.forEach { injury ->
                val severityLabel =
                  stringResource(
                    id =
                      if (injury.severity == InjurySeverity.MAJOR) {
                        R.string.severity_major
                      } else {
                        R.string.severity_minor
                      }
                  )
                Text(
                  text =
                    stringResource(
                      id = R.string.label_report_new_injury_format,
                      injury.name,
                      severityLabel,
                      injury.daysRemaining,
                    ),
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
              report.majorInjuryLossAttribute?.let { lostAttr ->
                Text(
                  text =
                    stringResource(
                      id = R.string.label_report_major_loss_format,
                      lostAttr.displayName,
                    ),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
              report.recoveredInjuryNames.forEach { name ->
                Text(
                  text = stringResource(id = R.string.label_report_recovered_format, name),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Stage 7: League match summaries
        if (report.leagueMatchSummaries.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("report_league_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_report_league_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              report.leagueMatchSummaries.forEach { line ->
                Text(
                  text = "• $line",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Stage 7: Scouting & club lifecycle notices
        if (report.stage7Notices.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().testTag("report_stage7_notices_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(id = R.string.label_report_stage7_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              report.stage7Notices.forEach { line ->
                Text(
                  text = "• $line",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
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
private fun ReviewStatsCard(
  title: String,
  tally: com.example.domain.model.PlayerTally,
  awards: List<String>,
  tag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth().testTag(tag),
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
      listOf(
          "Appearances: ${tally.appearances}",
          "Goals: ${tally.goals} · Assists: ${tally.assists}",
          "Tackles: ${tally.tackles} · Saves: ${tally.saves}",
          "Average rating: " + String.format(java.util.Locale.US, "%.1f", tally.averageRating),
        )
        .forEach { line ->
          Text(line, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
      awards.forEach { award ->
        Text(
          text = "🏆 $award",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = DeltaPositive,
        )
      }
    }
  }
}
