package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.EffortPlannerEngine
import com.example.domain.logic.ExtraStrikerDrillSpecs
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.AttributeGroup
import com.example.domain.model.DRILL_EFFORT_MAX
import com.example.domain.model.DrillProgressState
import com.example.domain.model.EFFORT_DRILL_ENERGY_COST
import com.example.domain.model.EFFORT_DRILL_INJURY_THRESHOLD
import com.example.domain.model.EFFORT_REST_ENERGY_RESTORE
import com.example.domain.model.EnergyBand
import com.example.domain.model.INFORMAL_CHALLENGE_EFFORT_COST
import com.example.domain.model.JOB_EFFORT_MAX
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.JobDefinition
import com.example.domain.model.MONTHLY_EFFORT_BUDGET
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.Position
import com.example.domain.model.STREET_MATCH_EFFORT_COST
import com.example.domain.model.StrikerDrillType
import com.example.ui.theme.NavyOutlineSubtle
import java.util.Locale

private enum class NumberDialogKind {
  REST,
  FRIENDS_FAMILY,
  JOB,
  STREET_MATCH,
  INFORMAL_CHALLENGE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
  position: Position,
  age: Int,
  plan: MonthlyPlan,
  expectedEndEnergy: Int,
  activeJob: JobDefinition?,
  restBonus: Int,
  onSetDrillPoints: (slotIndex: Int, points: Int) -> Unit,
  onSetDrillGroup: (slotIndex: Int, group: AttributeGroup) -> Unit,
  onSetRestPoints: (points: Int) -> Unit,
  onSetFriendsAndFamilyPoints: (points: Int) -> Unit,
  onSetJobPoints: (points: Int) -> Unit,
  onSetStreetMatchCount: (matches: Int) -> Unit,
  onSetInformalChallengeCount: (challenges: Int) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  isProMode: Boolean = false,
  drillProgress: DrillProgressState = DrillProgressState(),
  onPlayDrill: (slotIndex: Int, type: StrikerDrillType, level: Int) -> Unit = { _, _, _ -> },
  onSkipDrill: (slotIndex: Int, type: StrikerDrillType, level: Int) -> Unit = { _, _, _ -> },
) {
  BackHandler(onBack = onBack)

  val isStriker = remember(position) { StrikerDrillEngine.isEligible(position) }
  val suitableGroups = remember(position) { EffortPlannerEngine.suitableDrillGroupsFor(position) }
  var editingDrillIndex by remember { mutableStateOf<Int?>(null) }
  var pickingDrillLevelIndex by remember { mutableStateOf<Int?>(null) }
  var selectedDrillType by remember { mutableStateOf(StrikerDrillType.FINISHING) }
  var selectedDrillLevel by remember { mutableStateOf(1) }
  var numberDialogKind by remember { mutableStateOf<NumberDialogKind?>(null) }

  val pointsLeft = plan.pointsLeft
  val energyColor =
    when (EnergyBand.fromEnergy(expectedEndEnergy)) {
      EnergyBand.RED -> MaterialTheme.colorScheme.error
      EnergyBand.YELLOW -> MaterialTheme.colorScheme.tertiary
      EnergyBand.GREEN -> MaterialTheme.colorScheme.primary
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = if (isProMode) R.string.screen_pro_planner_title else R.string.screen_planner_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("planner_back_button"),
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
      Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          Button(
            onClick = onBack,
            shape = MaterialTheme.shapes.medium,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp).heightIn(min = 50.dp).testTag("planner_done_button"),
          ) {
            Text(text = stringResource(id = R.string.action_done), style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 560.dp).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(id = R.string.label_effort_points_left_format, pointsLeft, MONTHLY_EFFORT_BUDGET),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("planner_points_left"),
                )
                Text(
                  text = stringResource(id = R.string.label_effort_expected_energy_format, expectedEndEnergy),
                  style = MaterialTheme.typography.titleMedium,
                  color = energyColor,
                  modifier = Modifier.testTag("planner_expected_energy"),
                )
              }
              Text(
                text = stringResource(id = R.string.label_effort_team_auto_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        val drillSlots = drillProgress.normalizedSlots()
        items(2) { idx ->
          val pts = if (idx == 0) plan.drill1Points else plan.drill2Points
          val label = stringResource(id = if (idx == 0) R.string.label_effort_drill_one else R.string.label_effort_drill_two)
          val riskExtra = (pts - EFFORT_DRILL_INJURY_THRESHOLD).coerceAtLeast(0)
          val focusDetail =
            if (isStriker) {
              drillSlots[idx].displaySummary
            } else {
              val group =
                (if (idx == 0) plan.drill1Group else plan.drill2Group)
                  ?: EffortPlannerEngine.defaultDrillGroupFor(position, idx)
              "${group.displayName} · 100%"
            }
          val energyNote = if (pts > 0) "-${pts * EFFORT_DRILL_ENERGY_COST} energy" else "No gain"
          val riskNote = if (riskExtra > 0) " · +$riskExtra% injury risk" else ""
          EffortRow(
            label = label,
            value = stringResource(id = R.string.label_effort_points_value_format, pts),
            subtitle = "$focusDetail · $energyNote$riskNote",
            onClick = { editingDrillIndex = idx },
            testTag = "planner_row_drill_${idx + 1}",
          )
        }

        item {
          EffortRow(
            label = stringResource(id = R.string.label_rest),
            value = stringResource(id = R.string.label_effort_points_value_format, plan.restPoints),
            subtitle = stringResource(id = R.string.label_effort_rest_sub_format, EFFORT_REST_ENERGY_RESTORE + restBonus),
            onClick = { numberDialogKind = NumberDialogKind.REST },
            testTag = "planner_row_rest",
          )
        }

        item {
          EffortRow(
            label = stringResource(id = R.string.label_effort_friends_family),
            value = stringResource(id = R.string.label_effort_points_value_format, plan.friendsAndFamilyPoints),
            subtitle = stringResource(id = R.string.label_effort_friends_sub),
            onClick = { numberDialogKind = NumberDialogKind.FRIENDS_FAMILY },
            testTag = "planner_row_friends_family",
          )
        }

        if (!isProMode && age >= JOB_MIN_AGE && activeJob != null) {
          item {
            val expectedPay = (activeJob.monthlyPay * plan.jobPoints) / 3L
            EffortRow(
              label = stringResource(id = R.string.label_effort_job),
              value = stringResource(id = R.string.label_effort_points_value_format, plan.jobPoints),
              subtitle = "${activeJob.name} · €${expectedPay}/mo · max $JOB_EFFORT_MAX pts",
              onClick = { numberDialogKind = NumberDialogKind.JOB },
              testTag = "planner_row_job",
            )
          }
        }

        if (!isProMode) {
          item {
            EffortRow(
              label = stringResource(id = R.string.label_effort_street_match),
              value = "${plan.streetMatchesCount} (${plan.streetMatchPoints} pts)",
              subtitle = stringResource(id = R.string.label_effort_match_cost_sub),
              onClick = { numberDialogKind = NumberDialogKind.STREET_MATCH },
              testTag = "planner_row_street_match",
            )
          }
        }

        item {
          EffortRow(
            label = stringResource(id = R.string.label_effort_informal_challenge),
            value = "${plan.informalChallengesCount} (${plan.informalChallengePoints} pts)",
            subtitle = stringResource(id = R.string.label_effort_challenge_cost_sub),
            onClick = { numberDialogKind = NumberDialogKind.INFORMAL_CHALLENGE },
            testTag = "planner_row_informal_challenge",
          )
        }

        item { Box(modifier = Modifier.padding(bottom = 12.dp)) }
      }
    }
  }

  editingDrillIndex?.let { drillIdx ->
    val currentPts = if (drillIdx == 0) plan.drill1Points else plan.drill2Points
    val maxPts = (currentPts + pointsLeft).coerceIn(0, DRILL_EFFORT_MAX)
    val currentGroup =
      (if (drillIdx == 0) plan.drill1Group else plan.drill2Group)
        ?: EffortPlannerEngine.defaultDrillGroupFor(position, drillIdx)
    val currentSlot = drillProgress.normalizedSlots()[drillIdx]
    AlertDialog(
      onDismissRequest = { editingDrillIndex = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = if (drillIdx == 0) R.string.label_effort_drill_one else R.string.label_effort_drill_two),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "${stringResource(id = R.string.label_effort_choose_points)} (0–$maxPts)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            (0..DRILL_EFFORT_MAX).forEach { pts ->
              FilterChip(
                selected = currentPts == pts,
                enabled = pts <= maxPts,
                onClick = { onSetDrillPoints(drillIdx, pts) },
                label = { Text(text = "$pts") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("drill_points_option_$pts"),
              )
            }
          }
          Text(
            text = stringResource(
              id = if (isStriker) R.string.label_effort_striker_drill_actions else R.string.label_effort_choose_focus,
            ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
            if (isStriker) {
              items(StrikerDrillType.entries, key = { it.name }) { drillType ->
                val unlocked = drillProgress.unlockedLevelFor(drillType)
                ChooserOptionRow(
                  label = "${drillType.displayName} (Lv $unlocked)",
                  isSelected = currentSlot.drillType == drillType,
                  onClick = {
                    selectedDrillType = drillType
                    selectedDrillLevel =
                      if (currentSlot.drillType == drillType) currentSlot.level.coerceIn(1, unlocked)
                      else unlocked
                    editingDrillIndex = null
                    pickingDrillLevelIndex = drillIdx
                  },
                  testTag = "drill_option_${drillType.name.lowercase()}",
                )
              }
            } else {
              items(suitableGroups, key = { it.name }) { group ->
                ChooserOptionRow(
                  label = "${group.displayName} · ${stringResource(id = R.string.label_effort_auto_skip_note)}",
                  isSelected = currentGroup == group,
                  onClick = { onSetDrillGroup(drillIdx, group) },
                  testTag = "drill_group_option_${group.name.lowercase()}",
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { editingDrillIndex = null }) {
          Text(text = stringResource(id = R.string.action_done), color = MaterialTheme.colorScheme.primary)
        }
      },
    )
  }

  pickingDrillLevelIndex?.let { drillIdx ->
    val drillType = selectedDrillType
    val unlocked = drillProgress.unlockedLevelFor(drillType)
    val levels = (unlocked downTo 1).toList()
    val gainMult = StrikerDrillEngine.levelGainMultiplier(selectedDrillLevel)
    val summaryLine =
      when (drillType) {
        StrikerDrillType.FINISHING -> StrikerDrillEngine.levelSpecFor(selectedDrillLevel).twistSummary
        StrikerDrillType.AERIAL -> ExtraStrikerDrillSpecs.aerialSpecFor(selectedDrillLevel).twistSummary
        StrikerDrillType.FIRST_TOUCH -> ExtraStrikerDrillSpecs.firstTouchSpecFor(selectedDrillLevel).twistSummary
        StrikerDrillType.CONES -> ExtraStrikerDrillSpecs.conesSpecFor(selectedDrillLevel).twistSummary
        StrikerDrillType.SPRINTS -> ExtraStrikerDrillSpecs.sprintsSpecFor(selectedDrillLevel).twistSummary
      }
    AlertDialog(
      onDismissRequest = { pickingDrillLevelIndex = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(text = "${drillType.displayName} — Choose level", style = MaterialTheme.typography.titleLarge)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Level $selectedDrillLevel: $summaryLine · x${String.format(Locale.US, "%.2f", gainMult)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
            items(levels, key = { it }) { lv ->
              ChooserOptionRow(
                label = "Level $lv",
                isSelected = selectedDrillLevel == lv,
                onClick = { selectedDrillLevel = lv },
                testTag = "${drillType.name.lowercase()}_level_option_$lv",
              )
            }
          }
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            onSkipDrill(drillIdx, drillType, selectedDrillLevel)
            pickingDrillLevelIndex = null
          },
          modifier = Modifier.testTag("drill_skip_button"),
        ) {
          Text(text = "Skip (100%)", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onPlayDrill(drillIdx, drillType, selectedDrillLevel)
            pickingDrillLevelIndex = null
          },
          modifier = Modifier.testTag("drill_play_button"),
        ) {
          Text(text = "Play")
        }
      },
    )
  }

  numberDialogKind?.let { kind ->
    val title: String
    val maxCount: Int
    val currentCount: Int
    val labelForValue: (Int) -> String
    val onPicked: (Int) -> Unit
    when (kind) {
      NumberDialogKind.REST -> {
        title = stringResource(id = R.string.label_rest)
        currentCount = plan.restPoints
        maxCount = (plan.restPoints + pointsLeft).coerceIn(0, MONTHLY_EFFORT_BUDGET)
        labelForValue = { pts -> "$pts pts (+${pts * (EFFORT_REST_ENERGY_RESTORE + restBonus)} energy)" }
        onPicked = onSetRestPoints
      }
      NumberDialogKind.FRIENDS_FAMILY -> {
        title = stringResource(id = R.string.label_effort_friends_family)
        currentCount = plan.friendsAndFamilyPoints
        maxCount = (plan.friendsAndFamilyPoints + pointsLeft).coerceIn(0, MONTHLY_EFFORT_BUDGET)
        labelForValue = { pts -> "$pts pts" }
        onPicked = onSetFriendsAndFamilyPoints
      }
      NumberDialogKind.JOB -> {
        title = stringResource(id = R.string.label_effort_job)
        currentCount = plan.jobPoints
        maxCount = (plan.jobPoints + pointsLeft).coerceIn(0, JOB_EFFORT_MAX)
        val basePay = activeJob?.monthlyPay ?: 0L
        labelForValue = { pts -> "$pts pts (€${(basePay * pts) / 3L}/mo)" }
        onPicked = onSetJobPoints
      }
      NumberDialogKind.STREET_MATCH -> {
        title = stringResource(id = R.string.label_effort_street_match)
        currentCount = plan.streetMatchesCount
        maxCount = (plan.streetMatchPoints + pointsLeft) / STREET_MATCH_EFFORT_COST
        labelForValue = { m -> "$m (${m * STREET_MATCH_EFFORT_COST} pts)" }
        onPicked = onSetStreetMatchCount
      }
      NumberDialogKind.INFORMAL_CHALLENGE -> {
        title = stringResource(id = R.string.label_effort_informal_challenge)
        currentCount = plan.informalChallengesCount
        maxCount = (plan.informalChallengePoints + pointsLeft) / INFORMAL_CHALLENGE_EFFORT_COST
        labelForValue = { c -> "$c (${c * INFORMAL_CHALLENGE_EFFORT_COST} pts)" }
        onPicked = onSetInformalChallengeCount
      }
    }
    AlertDialog(
      onDismissRequest = { numberDialogKind = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
      text = {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
          items((0..maxCount).toList(), key = { it }) { v ->
            ChooserOptionRow(
              label = labelForValue(v),
              isSelected = currentCount == v,
              onClick = {
                onPicked(v)
                numberDialogKind = null
              },
              testTag = "effort_option_$v",
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { numberDialogKind = null }) {
          Text(text = stringResource(id = R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      },
    )
  }
}

@Composable
private fun EffortRow(
  label: String,
  value: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).testTag(testTag),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Text(text = value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
  }
}

@Composable
private fun ChooserOptionRow(
  label: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp).testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
  }
}
