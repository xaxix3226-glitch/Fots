package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.ShopEngine
import com.example.domain.logic.ShopItemStatus
import com.example.domain.model.SaveGame
import com.example.domain.model.ShopCategory
import com.example.domain.model.ShopItemId
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
  save: SaveGame,
  itemStatusProvider: (ShopItemId) -> ShopItemStatus,
  feedbackMessage: String?,
  isBusy: Boolean,
  onBuyItem: (ShopItemId) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedCategory by remember { mutableStateOf<ShopCategory?>(null) }
  var selectedItem by remember { mutableStateOf<ShopItemId?>(null) }
  var confirmingItem by remember { mutableStateOf<ShopItemId?>(null) }

  BackHandler {
    if (confirmingItem != null) {
      confirmingItem = null
    } else {
      onBack()
    }
  }

  val activeBootsBonus = ShopEngine.bestBootsBonus(save)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_shop_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("shop_back_button"),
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
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Surface(
            color = NavySurfaceElevated,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, NavyOutline),
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("shop_summary_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Money: ${formatRand(save.player.money)}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = TealPrimary,
                )
                Text(
                  text = "Energy: ${save.player.energy}/100",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (activeBootsBonus > 0) {
                Text(
                  text = stringResource(id = R.string.label_shop_boots_bonus_active, activeBootsBonus),
                  style = MaterialTheme.typography.bodySmall,
                  color = TealOnContainer,
                )
              }
              Text(
                text = stringResource(id = R.string.label_shop_category_hint),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }

        if (!feedbackMessage.isNullOrBlank()) {
          item {
            Surface(
              color = TealContainer,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.dp, TealPrimary),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("shop_feedback_banner"),
            ) {
              Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = TealOnContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
              )
            }
          }
        }

        items(ShopCategory.entries, key = { it.name }) { category ->
          val isCategoryExpanded = selectedCategory == category
          val categoryItems = remember(category) { ShopItemId.itemsIn(category) }

          Surface(
            color = if (isCategoryExpanded) NavySurfaceElevated else NavySurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, if (isCategoryExpanded) TealPrimary else NavyOutline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Surface(
                onClick = {
                  if (isCategoryExpanded) {
                    selectedCategory = null
                    selectedItem = null
                  } else {
                    selectedCategory = category
                    selectedItem = null
                  }
                },
                color = if (isCategoryExpanded) NavySurfaceElevated else NavySurface,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("shop_category_${category.name.lowercase()}"),
              ) {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCategoryExpanded) TealPrimary else MaterialTheme.colorScheme.onSurface,
                  )
                  Icon(
                    imageVector =
                      if (isCategoryExpanded) {
                        Icons.Filled.KeyboardArrowUp
                      } else {
                        Icons.Filled.KeyboardArrowDown
                      },
                    contentDescription =
                      if (isCategoryExpanded) {
                        "Collapse ${category.displayName}"
                      } else {
                        "Expand ${category.displayName}"
                      },
                    tint = if (isCategoryExpanded) TealPrimary else TextSecondary,
                  )
                }
              }

              if (isCategoryExpanded) {
                HorizontalDivider(color = NavyOutlineSubtle)
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  categoryItems.forEach { item ->
                    val isItemExpanded = selectedItem == item
                    val status = itemStatusProvider(item)

                    Surface(
                      color = if (isItemExpanded) MaterialTheme.colorScheme.background else NavySurfaceElevated,
                      shape = MaterialTheme.shapes.medium,
                      border =
                        BorderStroke(
                          width = 1.dp,
                          color = if (isItemExpanded) TealPrimary else NavyOutlineSubtle,
                        ),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                          onClick = {
                            selectedItem = if (isItemExpanded) null else item
                          },
                          color = if (isItemExpanded) MaterialTheme.colorScheme.background else NavySurfaceElevated,
                          modifier =
                            Modifier
                              .fillMaxWidth()
                              .heightIn(min = 48.dp)
                              .testTag("shop_item_${item.name.lowercase()}"),
                        ) {
                          Row(
                            modifier =
                              Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Text(
                              text = item.displayName,
                              style = MaterialTheme.typography.bodyLarge,
                              fontWeight = FontWeight.Medium,
                              color = MaterialTheme.colorScheme.onSurface,
                              modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            Text(
                              text = formatRand(item.price),
                              style = MaterialTheme.typography.labelLarge,
                              fontWeight = FontWeight.SemiBold,
                              color = TealPrimary,
                            )
                          }
                        }

                        if (isItemExpanded) {
                          HorizontalDivider(color = NavyOutlineSubtle)
                          Column(
                            modifier =
                              Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                          ) {
                            Text(
                              text = item.description,
                              style = MaterialTheme.typography.bodyMedium,
                              color = MaterialTheme.colorScheme.onSurface,
                            )

                            val statusLine =
                              when {
                                status.isOwned && status.monthsLeft != null ->
                                  "Owned (${status.monthsLeft} mo left)"
                                status.isOwned ->
                                  "Owned"
                                status.disabledReason != null ->
                                  status.disabledReason
                                else -> null
                              }
                            if (statusLine != null) {
                              Text(
                                text = statusLine,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (status.isOwned) TealPrimary else TextSecondary,
                              )
                            }

                            Button(
                              onClick = { confirmingItem = item },
                              enabled = status.canBuy && !isBusy,
                              shape = MaterialTheme.shapes.medium,
                              colors =
                                ButtonDefaults.buttonColors(
                                  containerColor = TealPrimary,
                                  contentColor = MaterialTheme.colorScheme.onPrimary,
                                  disabledContainerColor = NavySurfaceElevated,
                                  disabledContentColor = TextSecondary,
                                ),
                              modifier =
                                Modifier
                                  .fillMaxWidth()
                                  .heightIn(min = 48.dp)
                                  .testTag("shop_buy_${item.name.lowercase()}"),
                            ) {
                              Text(
                                text = stringResource(id = R.string.action_buy),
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
          }
        }
      }
    }
  }

  val pendingConfirm = confirmingItem
  if (pendingConfirm != null) {
    AlertDialog(
      onDismissRequest = { confirmingItem = null },
      containerColor = NavySurfaceElevated,
      titleContentColor = MaterialTheme.colorScheme.onSurface,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_shop_confirm_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      },
      text = {
        Text(
          text =
            stringResource(
              id = R.string.dialog_shop_confirm_message,
              pendingConfirm.displayName,
              formatRand(pendingConfirm.price),
            ),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            confirmingItem = null
            onBuyItem(pendingConfirm)
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = TealPrimary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier
              .heightIn(min = 48.dp)
              .testTag("shop_confirm_buy_button"),
        ) {
          Text(text = stringResource(id = R.string.action_buy))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { confirmingItem = null },
          modifier =
            Modifier
              .heightIn(min = 48.dp)
              .testTag("shop_cancel_buy_button"),
        ) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = TextSecondary,
          )
        }
      },
    )
  }
}

private fun formatRand(amount: Long): String =
  "R" + NumberFormat.getIntegerInstance(Locale.US).format(amount)
