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
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.ContractSummary
import com.example.domain.model.ProCareerState
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutlineSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractSummaryScreen(
  playerName: String,
  summary: ContractSummary,
  onBackToCareer: () -> Unit,
  modifier: Modifier = Modifier,
  proCareer: ProCareerState? = null,
  currentClub: ClubDefinition? = null,
  playerMoney: Long = 0L,
  playerHappiness: Int = 70,
  onContinueCareer: () -> Unit = onBackToCareer,
) {
  val isCompletedAt23 = proCareer?.careerCompletedAt23 == true
  val primaryAction = if (isCompletedAt23) onBackToCareer else onContinueCareer
  BackHandler(onBack = onBackToCareer)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text =
              stringResource(
                id = if (isCompletedAt23) R.string.screen_career_summary_title else R.string.label_contract_signed_hero,
              ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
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
            onClick = primaryAction,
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
                .testTag("contract_summary_career_button"),
          ) {
            Text(
              text =
                stringResource(
                  id = if (isCompletedAt23) R.string.action_back_to_career else R.string.action_continue_career,
                ),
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
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
          modifier = Modifier.fillMaxWidth().testTag("contract_summary_hero_card"),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = playerName,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                stringResource(
                  id = if (isCompletedAt23) R.string.label_career_completed_subtitle else R.string.label_contract_v1_subtitle,
                ),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = NavyOutlineSubtle)
            if (isCompletedAt23 && proCareer != null) {
              val finalClubText =
                when {
                  proCareer.isFreeAgent -> stringResource(id = R.string.label_pro_free_agent)
                  currentClub != null -> "${currentClub.name} · ${Stage7Engine.divisionLabel(currentClub)}"
                  else -> summary.clubName
                }
              Text(
                text = finalClubText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(id = R.string.label_money_format, playerMoney),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DeltaPositive,
              )
            } else {
              Text(
                text = "${summary.clubName} · ${summary.tier.displayName}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(id = R.string.label_pro_offer_wage_format, summary.monthlyWage),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DeltaPositive,
              )
            }
          }
        }

        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("contract_summary_stats_card"),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isCompletedAt23 && proCareer != null) {
              val clubsText = proCareer.clubsPlayedFor.ifEmpty { listOf(summary.clubName) }.joinToString(", ")
              val rolesText = proCareer.rolesHeld.joinToString(", ") { it.displayName }
              val highestText =
                when (proCareer.highestLevelReached) {
                  15 -> ClubTier.A.displayName
                  12 -> ClubTier.B.displayName
                  11 -> "League One (B)"
                  8 -> ClubTier.C.displayName
                  else -> proCareer.highestTierReached?.displayName ?: summary.tier.displayName
                }
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_clubs), clubsText)
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_roles), rolesText)
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_highest_level), highestText)
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_pro_matches), "${proCareer.proMatchesPlayed}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_starts), "${proCareer.proStarts}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_goals), "${proCareer.proGoals}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_pro_summary_assists), "${proCareer.proAssists}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_contract_trophies), "${summary.totalTrophiesWon}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_happiness), "$playerHappiness")
            } else {
              SummaryStatRow(stringResource(id = R.string.label_contract_signed_age), "${summary.signedAge}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_contract_matches), "${summary.totalMatchesPlayed}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_contract_trophies), "${summary.totalTrophiesWon}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(
                stringResource(id = R.string.label_contract_best_rating),
                if (summary.bestRating > 0.0) String.format("%.1f", summary.bestRating) else "—",
              )
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_contract_reputation), "${summary.reputation}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_school), "${summary.finalSchool}")
              HorizontalDivider(color = NavyOutlineSubtle)
              SummaryStatRow(stringResource(id = R.string.label_happiness), "${summary.finalHappiness}")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryStatRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
