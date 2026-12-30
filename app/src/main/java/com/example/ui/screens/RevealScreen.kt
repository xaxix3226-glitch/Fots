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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Info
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
import com.example.domain.model.Archetype
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.FamilyWealth
import com.example.domain.model.Nation
import com.example.domain.model.SaveGame
import com.example.domain.model.SkillRarity
import com.example.domain.model.SpecialSkill
import com.example.domain.model.valueOf
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RarityCommonBg
import com.example.ui.theme.RarityCommonBorder
import com.example.ui.theme.RarityCommonText
import com.example.ui.theme.RarityLegendaryBg
import com.example.ui.theme.RarityLegendaryBorder
import com.example.ui.theme.RarityLegendaryText
import com.example.ui.theme.RarityRareBg
import com.example.ui.theme.RarityRareBorder
import com.example.ui.theme.RarityRareText
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevealScreen(
  save: SaveGame,
  nations: List<Nation>,
  archetypes: List<Archetype>,
  specialSkills: List<SpecialSkill>,
  showRerollDialog: Boolean,
  saveError: String?,
  isBusy: Boolean,
  onRerollClicked: () -> Unit,
  onDismissRerollDialog: () -> Unit,
  onConfirmReroll: () -> Unit,
  onContinueClicked: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val player = save.player
  val nation = nations.firstOrNull { it.id == player.nationalityId }
  val nationLabel = nation?.displayWithFlag ?: player.nationalityId
  val archetype = archetypes.firstOrNull { it.id == player.archetypeId }
  val archetypeName = archetype?.name ?: player.archetypeId
  val resolvedSkills =
    player.specialSkills.mapNotNull { skillId -> specialSkills.firstOrNull { it.id == skillId } }
  val archetypeBoostedKeys = remember(archetype) { archetype?.keyAttributes?.toSet().orEmpty() }
  val skillBoostedKeys =
    remember(resolvedSkills) { resolvedSkills.flatMap { it.bonuses.keys }.toSet() }

  val visibleGroups =
    remember(player.position) {
      if (player.position.isGoalkeeper) {
        AttributeGroup.entries
      } else {
        AttributeGroup.entries.filter { it != AttributeGroup.GOALKEEPING }
      }
    }

  // Group sections stay collapsed by default until tapped.
  var expandedGroups by remember { mutableStateOf(emptySet<AttributeGroup>()) }
  var showArchetypeDialog by remember { mutableStateOf(false) }

  val wealthLabel =
    when (player.familyWealth) {
      FamilyWealth.STRUGGLING -> stringResource(id = R.string.wealth_struggling)
      FamilyWealth.COMFORTABLE -> stringResource(id = R.string.wealth_comfortable)
      FamilyWealth.WEALTHY -> stringResource(id = R.string.wealth_wealthy)
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_reveal_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("reveal_back_button"),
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
              .padding(horizontal = 24.dp, vertical = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (!save.rerollUsed) {
              OutlinedButton(
                onClick = onRerollClicked,
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onBackground,
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("reroll_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_reroll),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }

            Button(
              onClick = onContinueClicked,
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
                  .testTag("reveal_continue_button"),
            ) {
              Text(
                text = stringResource(id = R.string.action_continue),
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
      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (saveError != null) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, RoseErrorBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = saveError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }

        // Player identity card (strictly no growth rate, scout visibility, or overall rating)
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = player.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = nationLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = player.position.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  )
                }
              }

              HorizontalDivider(color = NavyOutlineSubtle)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(id = R.string.label_archetype),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = archetypeName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  IconButton(
                    onClick = { showArchetypeDialog = true },
                    modifier = Modifier.testTag("archetype_info_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Info,
                      contentDescription = stringResource(id = R.string.content_desc_archetype_info),
                      tint = TealPrimary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
              SummaryDetailRow(
                label = stringResource(id = R.string.label_family_wealth),
                value = "$wealthLabel · R${player.money}",
              )
            }
          }
        }

        // Special skills
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(id = R.string.label_special_skills),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (resolvedSkills.isEmpty()) {
                Text(
                  text = stringResource(id = R.string.label_special_skills_none),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(20.dp),
                )
              } else {
                Column(
                  modifier = Modifier.padding(20.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  resolvedSkills.forEachIndexed { index, skill ->
                    if (index > 0) {
                      HorizontalDivider(color = NavyOutlineSubtle)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = skill.name,
                          style = MaterialTheme.typography.titleMedium,
                          color = MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.weight(1f),
                        )
                        SkillRarityBadge(rarity = skill.rarity)
                      }
                      Text(
                        text = skill.description,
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

        // Attributes heading
        item {
          Text(
            text = stringResource(id = R.string.label_attributes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        // Collapsible attribute groups (collapsed by default)
        items(visibleGroups, key = { it.name }) { group ->
          val isExpanded = group in expandedGroups
          val keys = AttributeKey.entries.filter { it.group == group }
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
                    .clickable {
                      expandedGroups =
                        if (isExpanded) expandedGroups - group else expandedGroups + group
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("attr_group_${group.name.lowercase()}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = group.displayName,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                  imageVector =
                    if (isExpanded) {
                      Icons.Default.KeyboardArrowUp
                    } else {
                      Icons.Default.KeyboardArrowDown
                    },
                  contentDescription =
                    stringResource(
                      id =
                        if (isExpanded) {
                          R.string.content_desc_collapse_group
                        } else {
                          R.string.content_desc_expand_group
                        }
                    ),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              if (isExpanded) {
                HorizontalDivider(color = NavyOutlineSubtle)
                Column(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  // Small key shown only inside opened attribute groups.
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .size(8.dp)
                            .background(TealPrimary, CircleShape),
                      )
                      Text(
                        text = stringResource(id = R.string.legend_boost_archetype),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = RarityLegendaryText,
                        modifier = Modifier.size(12.dp),
                      )
                      Text(
                        text = stringResource(id = R.string.legend_boost_skill),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  HorizontalDivider(color = NavyOutlineSubtle)
                  for (key in keys) {
                    val attr = player.attributes.valueOf(key) ?: continue
                    val fromArchetype = key in archetypeBoostedKeys
                    val fromSkill = key in skillBoostedKeys
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = key.displayName,
                          style = MaterialTheme.typography.bodyLarge,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (fromArchetype) {
                          Box(
                            modifier =
                              Modifier
                                .size(8.dp)
                                .background(TealPrimary, CircleShape),
                          )
                        }
                        if (fromSkill) {
                          Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = stringResource(id = R.string.legend_boost_skill),
                            tint = RarityLegendaryText,
                            modifier = Modifier.size(14.dp),
                          )
                        }
                      }
                      Text(
                        text = attr.value.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color =
                          if (attr.value >= 13) {
                            MaterialTheme.colorScheme.primary
                          } else {
                            MaterialTheme.colorScheme.onSurface
                          },
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Bottom spacing inside LazyColumn
        item {
          Row(modifier = Modifier.padding(bottom = 12.dp)) {}
        }
      }
    }
  }

  if (showArchetypeDialog) {
    val descriptionText =
      archetype?.description?.takeIf { it.isNotBlank() }
        ?: archetype?.keyAttributes?.joinToString(", ") { it.displayName.lowercase() }
          ?.let { "Boosts $it." }
          .orEmpty()
    AlertDialog(
      onDismissRequest = { showArchetypeDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = archetypeName,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = descriptionText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        TextButton(
          onClick = { showArchetypeDialog = false },
          modifier = Modifier.testTag("archetype_info_ok_button"),
        ) {
          Text(
            text = stringResource(id = R.string.dialog_archetype_ok),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      },
    )
  }

  if (showRerollDialog) {
    AlertDialog(
      onDismissRequest = onDismissRerollDialog,
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_reroll_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = stringResource(id = R.string.dialog_reroll_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      dismissButton = {
        TextButton(onClick = onDismissRerollDialog) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = onConfirmReroll,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.testTag("confirm_reroll_button"),
        ) {
          Text(text = stringResource(id = R.string.action_confirm_reroll))
        }
      },
    )
  }
}

@Composable
private fun SummaryDetailRow(
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun SkillRarityBadge(rarity: SkillRarity) {
  val (bg, text, border, labelRes) =
    when (rarity) {
      SkillRarity.COMMON -> Quad(RarityCommonBg, RarityCommonText, RarityCommonBorder, R.string.rarity_common)
      SkillRarity.RARE -> Quad(RarityRareBg, RarityRareText, RarityRareBorder, R.string.rarity_rare)
      SkillRarity.LEGENDARY -> Quad(RarityLegendaryBg, RarityLegendaryText, RarityLegendaryBorder, R.string.rarity_legendary)
    }
  Surface(
    shape = MaterialTheme.shapes.small,
    color = bg,
    border = BorderStroke(1.dp, border.copy(alpha = 0.7f)),
  ) {
    Text(
      text = stringResource(id = labelRes),
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
      color = text,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
