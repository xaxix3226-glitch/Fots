package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.SaveGame
import com.example.domain.model.SkillRarity
import com.example.domain.model.SpecialSkill
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RarityCommonBg
import com.example.ui.theme.RarityCommonBorder
import com.example.ui.theme.RarityCommonText
import com.example.ui.theme.RarityLegendaryBg
import com.example.ui.theme.RarityLegendaryBorder
import com.example.ui.theme.RarityLegendaryText
import com.example.ui.theme.RarityRareBg
import com.example.ui.theme.RarityRareBorder
import com.example.ui.theme.RarityRareText
import com.example.ui.theme.TealPrimary
import kotlinx.coroutines.delay

/**
 * Animated reveal of the player's already-saved special skills (0, 1, or 2).
 * Purely presentational: never rolls or mutates the save state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillRevealScreen(
  revealId: Int,
  save: SaveGame,
  specialSkills: List<SpecialSkill>,
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onFinished)

  val player = save.player
  val savedSkills =
    remember(revealId, player.specialSkills, specialSkills) {
      player.specialSkills.mapNotNull { id -> specialSkills.firstOrNull { it.id == id } }
    }
  val eligibleSkillNames =
    remember(player.position, specialSkills) {
      val list = specialSkills.filter { player.position !in it.excludedPositions }.map { it.name }
      if (list.isNotEmpty()) list else savedSkills.map { it.name }.ifEmpty { listOf("—") }
    }

  val targetCount = savedSkills.size

  var displayedCount by remember(revealId) { mutableIntStateOf(0) }
  var countLanded by remember(revealId) { mutableStateOf(false) }
  // Index of card currently spinning (0..savedSkills.size-1). Equals savedSkills.size when all done.
  var activeCardIndex by remember(revealId) { mutableIntStateOf(-1) }
  var reelDisplayNames by remember(revealId, savedSkills.size) {
    mutableStateOf(List(savedSkills.size) { "" })
  }
  var landedCards by remember(revealId, savedSkills.size) {
    mutableStateOf(List(savedSkills.size) { false })
  }
  var allDone by remember(revealId) { mutableStateOf(false) }

  LaunchedEffect(revealId) {
    // Phase 1: "0, 1 or 2 skills" reel landing on already-saved count (~1.2s).
    val countSteps = 12
    val targetSlot = targetCount.coerceIn(0, 2)
    val countSequence =
      buildList {
        for (i in 0 until countSteps) {
          add((i + revealId) % 3)
        }
        add(targetSlot)
      }
    var elapsed = 0L
    val totalCountMs = 1200L
    for (i in countSequence.indices) {
      displayedCount = countSequence[i]
      if (i < countSequence.lastIndex) {
        val progress = (i + 1).toFloat() / countSequence.size
        val stepDelay = (50L + (150L * progress * progress)).toLong()
        elapsed += stepDelay
        delay(stepDelay)
      } else if (elapsed < totalCountMs) {
        delay(minOf(180L, totalCountMs - elapsed))
      }
    }
    countLanded = true

    if (savedSkills.isEmpty()) {
      allDone = true
      return@LaunchedEffect
    }

    delay(320L)

    // Phase 2: One card reel per saved skill, slowing smoothly over 2 seconds each.
    for (cardIdx in savedSkills.indices) {
      activeCardIndex = cardIdx
      val targetSkill = savedSkills[cardIdx]
      val spinDurationMs = 2000L
      val startDelayMs = 45L
      val endDelayMs = 260L
      var spentMs = 0L
      var step = (cardIdx * 5 + revealId * 3) % eligibleSkillNames.size

      while (spentMs < spinDurationMs) {
        val fraction = (spentMs.toFloat() / spinDurationMs.toFloat()).coerceIn(0f, 1f)
        // Ease-in delay curve slows the card reel smoothly over 2 seconds.
        val eased = fraction * fraction
        val currentDelay = (startDelayMs + (endDelayMs - startDelayMs) * eased).toLong()
        val candidateName = eligibleSkillNames[step % eligibleSkillNames.size]
        reelDisplayNames = reelDisplayNames.toMutableList().apply { this[cardIdx] = candidateName }
        step += 1
        val remaining = spinDurationMs - spentMs
        val sleepMs = minOf(currentDelay, remaining)
        delay(sleepMs)
        spentMs += sleepMs
      }

      // Snap strictly to the already-saved skill name & mark landed.
      reelDisplayNames = reelDisplayNames.toMutableList().apply { this[cardIdx] = targetSkill.name }
      landedCards = landedCards.toMutableList().apply { this[cardIdx] = true }
      if (cardIdx < savedSkills.lastIndex) {
        delay(300L)
      }
    }
    activeCardIndex = savedSkills.size
    allDone = true
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_skill_reveal_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        actions = {
          TextButton(
            onClick = onFinished,
            modifier =
              Modifier
                .heightIn(min = 48.dp)
                .testTag("skill_reveal_skip_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_skip),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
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
          if (allDone) {
            Button(
              onClick = onFinished,
              shape = MaterialTheme.shapes.medium,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .widthIn(max = 520.dp)
                  .heightIn(min = 52.dp)
                  .testTag("skill_reveal_continue_button"),
            ) {
              Text(
                text = stringResource(id = R.string.action_continue),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          } else {
            Spacer(modifier = Modifier.height(52.dp))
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
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // Phase 1: Count reel ("0, 1 or 2 skills")
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border =
            BorderStroke(
              width = if (countLanded) 1.5.dp else 1.dp,
              color = if (countLanded) TealPrimary else NavyOutlineSubtle,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .testTag("skill_reveal_count_card"),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(id = R.string.skill_reveal_count_label),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              listOf(0, 1, 2).forEach { value ->
                val isActive = displayedCount == value
                Surface(
                  shape = CircleShape,
                  color =
                    if (isActive) {
                      if (countLanded && value > 0) TealPrimary else NavySurfaceElevated
                    } else {
                      MaterialTheme.colorScheme.background
                    },
                  border =
                    BorderStroke(
                      width = if (isActive) 2.dp else 1.dp,
                      color = if (isActive) TealPrimary else NavyOutline,
                    ),
                  modifier = Modifier.size(64.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = value.toString(),
                      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                      color =
                        if (isActive && countLanded && value > 0) {
                          MaterialTheme.colorScheme.onPrimary
                        } else if (isActive) {
                          MaterialTheme.colorScheme.onSurface
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                  }
                }
              }
            }
          }
        }

        // Zero-skill outcome message
        AnimatedVisibility(
          visible = countLanded && savedSkills.isEmpty(),
          enter = fadeIn(tween(300)),
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("skill_reveal_zero_card"),
          ) {
            Text(
              text = stringResource(id = R.string.skill_reveal_zero_message),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            )
          }
        }

        // Phase 2: One card reel per saved skill
        if (countLanded && savedSkills.isNotEmpty()) {
          savedSkills.forEachIndexed { index, skill ->
            val hasStarted = index <= activeCardIndex
            val isLanded = landedCards.getOrElse(index) { false }
            val shownName =
              if (hasStarted) reelDisplayNames.getOrElse(index) { "" } else "—"
            val borderColor =
              if (isLanded) {
                when (skill.rarity) {
                  SkillRarity.COMMON -> RarityCommonBorder
                  SkillRarity.RARE -> RarityRareBorder
                  SkillRarity.LEGENDARY -> RarityLegendaryBorder
                }
              } else if (index == activeCardIndex) {
                TealPrimary
              } else {
                NavyOutlineSubtle
              }

            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(if (isLanded || index == activeCardIndex) 1.5.dp else 1.dp, borderColor),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("skill_reveal_card_$index"),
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
                    text =
                      stringResource(
                        id = R.string.skill_reveal_card_header,
                        index + 1,
                        savedSkills.size,
                      ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (isLanded) {
                    SkillRevealRarityBadge(rarity = skill.rarity)
                  }
                }

                Box(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.medium)
                      .padding(horizontal = 16.dp, vertical = 20.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = shownName,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color =
                      if (isLanded) {
                        MaterialTheme.colorScheme.onBackground
                      } else {
                        TealPrimary
                      },
                    textAlign = TextAlign.Center,
                  )
                }

                if (isLanded) {
                  HorizontalDivider(color = NavyOutlineSubtle)
                  Text(
                    text = formatSkillBonusSummary(skill),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

private fun formatSkillBonusSummary(skill: SpecialSkill): String {
  if (skill.bonuses.isEmpty()) return skill.description
  val bonusText =
    skill.bonuses.entries.joinToString(", ") { (key, value) ->
      "+$value ${key.displayName}"
    }
  return "${skill.description} ($bonusText)"
}

@Composable
private fun SkillRevealRarityBadge(rarity: SkillRarity) {
  val (bg, text, border, labelRes) =
    when (rarity) {
      SkillRarity.COMMON -> TriplePlus(RarityCommonBg, RarityCommonText, RarityCommonBorder, R.string.rarity_common)
      SkillRarity.RARE -> TriplePlus(RarityRareBg, RarityRareText, RarityRareBorder, R.string.rarity_rare)
      SkillRarity.LEGENDARY -> TriplePlus(RarityLegendaryBg, RarityLegendaryText, RarityLegendaryBorder, R.string.rarity_legendary)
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

private data class TriplePlus<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
