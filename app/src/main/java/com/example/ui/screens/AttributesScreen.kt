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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.domain.logic.MonthSimulator
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.Player
import com.example.domain.model.valueOf
import com.example.ui.theme.NavyOutlineSubtle

/**
 * Read-only attributes view showing whole numbers only.
 * Groups stay collapsed by default until tapped.
 * Never shows hidden progress, growth rate, scout visibility, or overall rating.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttributesScreen(
  player: Player,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val visibleGroups =
    remember(player.position) {
      MonthSimulator.eligibleGroupsFor(player.position.isGoalkeeper)
    }
  var expandedGroups by remember { mutableStateOf(emptySet<AttributeGroup>()) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_attributes_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("attributes_back_button"),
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
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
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
                    .testTag("career_attr_group_${group.name.lowercase()}"),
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
                  for (key in keys) {
                    val attr = player.attributes.valueOf(key) ?: continue
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = key.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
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
      }
    }
  }
}
