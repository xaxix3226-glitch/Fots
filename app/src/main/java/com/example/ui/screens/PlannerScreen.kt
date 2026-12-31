package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.domain.logic.MonthSimulator
import com.example.domain.model.AttributeGroup
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.PlanSlot
import com.example.domain.model.Position
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SlotActivityType
import com.example.domain.model.TrainingIntensity
import com.example.domain.model.RelationshipPerson
import com.example.ui.theme.NavyOutlineSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
  position: Position,
  age: Int,
  lockedJobSlots: Int,
  plan: MonthlyPlan,
  onSlotChanged: (index: Int, slot: PlanSlot) -> Unit,
  onGroupIntensityChanged: (group: AttributeGroup, intensity: TrainingIntensity) -> Unit,
  onSpecialiseChanged: (group: AttributeGroup?) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  isProMode: Boolean = false,
  availablePeople: List<RelationshipPerson> = emptyList(),
) {
  BackHandler(onBack = onBack)

  val eligibleGroups =
    remember(position) { MonthSimulator.eligibleGroupsFor(position.isGoalkeeper) }
  var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
  var pickingSpendTimeSlotIndex by remember { mutableStateOf<Int?>(null) }
  var editingIntensityGroup by remember { mutableStateOf<AttributeGroup?>(null) }
  var showSpecialiseDialog by remember { mutableStateOf(false) }
  var intensitiesExpanded by remember { mutableStateOf(false) }

  val restLabel = stringResource(id = R.string.label_rest)
  val noneLabel = stringResource(id = R.string.label_none)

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
                id = if (isProMode) R.string.screen_pro_planner_title else R.string.screen_planner_title,
              ),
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
            onClick = onBack,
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
                .heightIn(min = 50.dp)
                .testTag("planner_done_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_done),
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
      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Text(
            text =
              stringResource(
                id = if (isProMode) R.string.label_pro_plan_repeats_note else R.string.label_plan_repeats_note,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Optional specialisation chooser (hidden until tapped)
        item {
          PlannerChooserRow(
            label = stringResource(id = R.string.label_specialise),
            value = plan.specialisedGroup?.displayName ?: noneLabel,
            onClick = { showSpecialiseDialog = true },
            testTag = "planner_specialise_chooser",
          )
        }

        // Collapsible group intensities section (stays closed until tapped)
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { intensitiesExpanded = !intensitiesExpanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("planner_intensities_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(id = R.string.label_group_intensities),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                  imageVector =
                    if (intensitiesExpanded) {
                      Icons.Default.KeyboardArrowUp
                    } else {
                      Icons.Default.KeyboardArrowDown
                    },
                  contentDescription = stringResource(id = R.string.content_desc_open_chooser),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              if (intensitiesExpanded) {
                HorizontalDivider(color = NavyOutlineSubtle)
                eligibleGroups.forEachIndexed { idx, group ->
                  if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clickable { editingIntensityGroup = group }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("planner_intensity_${group.name.lowercase()}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = group.displayName,
                      style = MaterialTheme.typography.bodyLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = plan.intensityFor(group).displayName,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          }
        }

        // Slots heading
        item {
          Text(
            text = stringResource(id = if (isProMode) R.string.label_pro_slots else R.string.label_slots),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
          )
        }

        val displayedSlots = if (isProMode) plan.slots.take(4) else plan.slots
        itemsIndexed(displayedSlots) { index, slot ->
          val isLocked =
            !isProMode && (plan.isSlotLockedByJob(index, lockedJobSlots) || slot.type == SlotActivityType.JOB)
          val valueLabel =
            if (isLocked) {
              stringResource(id = R.string.label_locked_job_suffix)
            } else {
              slot.displayLabel
            }
          PlannerChooserRow(
            label = stringResource(id = R.string.label_slot_format, index + 1),
            value = valueLabel,
            enabled = !isLocked,
            onClick = { if (!isLocked) editingSlotIndex = index },
            testTag = "planner_slot_${index + 1}",
          )
        }

        item {
          Row(modifier = Modifier.padding(bottom = 12.dp)) {}
        }
      }
    }
  }

  // Slot activity chooser dialog
  editingSlotIndex?.let { slotIdx ->
    val currentSelection = plan.slots[slotIdx]
    val inSchool = !isProMode && age < SCHOOL_END_AGE
    AlertDialog(
      onDismissRequest = { editingSlotIndex = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_choose_slot_title, slotIdx + 1),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        LazyColumn {
          item {
            ChooserOptionRow(
              label = restLabel,
              isSelected = currentSelection == PlanSlot.REST,
              onClick = {
                onSlotChanged(slotIdx, PlanSlot.REST)
                editingSlotIndex = null
              },
              testTag = "slot_option_rest",
            )
          }
          if (!isProMode) {
            item {
              ChooserOptionRow(
                label = SlotActivityType.STREET_MATCH.displayName,
                isSelected = currentSelection == PlanSlot.STREET_MATCH,
                onClick = {
                  onSlotChanged(slotIdx, PlanSlot.STREET_MATCH)
                  editingSlotIndex = null
                },
                testTag = "slot_option_street_match",
              )
            }
          }
          item {
            ChooserOptionRow(
              label = SlotActivityType.INFORMAL_CHALLENGE.displayName,
              isSelected = currentSelection == PlanSlot.INFORMAL_CHALLENGE,
              onClick = {
                onSlotChanged(slotIdx, PlanSlot.INFORMAL_CHALLENGE)
                editingSlotIndex = null
              },
              testTag = "slot_option_informal_challenge",
            )
          }
          if (inSchool) {
            item {
              ChooserOptionRow(
                label = SlotActivityType.STUDY.displayName,
                isSelected = currentSelection == PlanSlot.STUDY,
                onClick = {
                  onSlotChanged(slotIdx, PlanSlot.STUDY)
                  editingSlotIndex = null
                },
                testTag = "slot_option_study",
              )
            }
          }
          item {
            ChooserOptionRow(
              label = SlotActivityType.FRIENDS.displayName,
              isSelected = currentSelection == PlanSlot.FRIENDS,
              onClick = {
                onSlotChanged(slotIdx, PlanSlot.FRIENDS)
                editingSlotIndex = null
              },
              testTag = "slot_option_friends",
            )
          }
          if (availablePeople.isNotEmpty()) {
            item {
              ChooserOptionRow(
                label = "${SlotActivityType.SPEND_TIME.displayName} (2 energy)",
                isSelected = currentSelection.type == SlotActivityType.SPEND_TIME,
                onClick = {
                  pickingSpendTimeSlotIndex = slotIdx
                  editingSlotIndex = null
                },
                testTag = "slot_option_spend_time",
              )
            }
          }
          items(eligibleGroups, key = { it.name }) { group ->
            val trainSlot = PlanSlot.train(group)
            ChooserOptionRow(
              label = group.displayName,
              isSelected = currentSelection == trainSlot,
              onClick = {
                onSlotChanged(slotIdx, trainSlot)
                editingSlotIndex = null
              },
              testTag = "slot_option_${group.name.lowercase()}",
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { editingSlotIndex = null }) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }

  // Spend time person chooser dialog (youth & pro)
  pickingSpendTimeSlotIndex?.let { slotIdx ->
    val currentSelection = plan.slots[slotIdx]
    AlertDialog(
      onDismissRequest = { pickingSpendTimeSlotIndex = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_spend_time_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        LazyColumn {
          items(availablePeople, key = { it.id }) { person ->
            val label =
              if (person.isFamily) "${person.name} · ${person.status.label} (${person.bond})"
              else "${person.name} (${person.roleLabel}) · ${person.status.label}"
            ChooserOptionRow(
              label = label,
              isSelected = currentSelection.type == SlotActivityType.SPEND_TIME && currentSelection.targetPersonId == person.id,
              onClick = {
                onSlotChanged(slotIdx, PlanSlot.spendTime(person.id, person.name))
                pickingSpendTimeSlotIndex = null
              },
              testTag = "spend_time_person_${person.id}",
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { pickingSpendTimeSlotIndex = null }) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }

  // Group intensity chooser dialog
  editingIntensityGroup?.let { group ->
    val currentIntensity = plan.intensityFor(group)
    AlertDialog(
      onDismissRequest = { editingIntensityGroup = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_choose_intensity_title, group.displayName),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Column {
          TrainingIntensity.entries.forEach { intensity ->
            ChooserOptionRow(
              label = intensity.displayName,
              isSelected = currentIntensity == intensity,
              onClick = {
                onGroupIntensityChanged(group, intensity)
                editingIntensityGroup = null
              },
              testTag = "intensity_option_${intensity.name.lowercase()}",
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { editingIntensityGroup = null }) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }

  // Specialisation chooser dialog
  if (showSpecialiseDialog) {
    AlertDialog(
      onDismissRequest = { showSpecialiseDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_choose_specialise_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        LazyColumn {
          item {
            ChooserOptionRow(
              label = noneLabel,
              isSelected = plan.specialisedGroup == null,
              onClick = {
                onSpecialiseChanged(null)
                showSpecialiseDialog = false
              },
              testTag = "specialise_option_none",
            )
          }
          items(eligibleGroups, key = { it.name }) { group ->
            ChooserOptionRow(
              label = group.displayName,
              isSelected = plan.specialisedGroup == group,
              onClick = {
                onSpecialiseChanged(group)
                showSpecialiseDialog = false
              },
              testTag = "specialise_option_${group.name.lowercase()}",
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showSpecialiseDialog = false }) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }
}

@Composable
private fun PlannerChooserRow(
  label: String,
  value: String,
  onClick: () -> Unit,
  testTag: String,
  enabled: Boolean = true,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .clickable(enabled = enabled, onClick = onClick)
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag(testTag),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color =
          if (enabled) {
            MaterialTheme.colorScheme.onSurface
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
      )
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
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 12.dp)
        .testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color =
        if (isSelected) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurface
        },
    )
  }
}
