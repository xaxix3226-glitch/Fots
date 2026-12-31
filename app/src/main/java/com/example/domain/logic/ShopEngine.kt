package com.example.domain.logic

import com.example.domain.model.AttributeGroup
import com.example.domain.model.BOOTS_DURABILITY_MONTHS
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.OwnedBoots
import com.example.domain.model.RECOVERY_KIT_REST_ENERGY_BONUS
import com.example.domain.model.SURGE_DRINK_ENERGY_GAIN
import com.example.domain.model.SaveGame
import com.example.domain.model.ShopCategory
import com.example.domain.model.ShopItemId
import com.example.domain.model.ShopState
import kotlin.math.roundToInt

data class ShopItemStatus(
  val item: ShopItemId,
  val canBuy: Boolean,
  val isOwned: Boolean = false,
  val monthsLeft: Int? = null,
  val disabledReason: String? = null,
)

object ShopEngine {

  fun bestBootsBonus(save: SaveGame): Int =
    save.shopState.ownedBoots
      .filter { it.monthsRemaining > 0 }
      .maxOfOrNull { it.successBonusPercent }
      ?: 0

  fun activeBoots(save: SaveGame): List<OwnedBoots> =
    save.shopState.ownedBoots.filter { it.monthsRemaining > 0 }

  fun trainYourselfMultiplier(save: SaveGame, group: AttributeGroup): Double {
    var mult = 1.0
    if (save.shopState.hasBall) mult += 0.05
    if (save.shopState.hasConesAndLadder && group == AttributeGroup.SPEED) mult += 0.10
    return mult
  }

  fun restDayEnergyBonus(save: SaveGame): Int =
    if (save.shopState.hasRecoveryKit) RECOVERY_KIT_REST_ENERGY_BONUS else 0

  fun isMonthlyPlay(save: SaveGame, stage7Engine: Stage7Engine?): Boolean {
    val pro = save.proCareer
    val month = Stage7Engine.parseMonth(save.player.gameDate)
    if (pro != null) {
      return month == 6 || month == 7 || pro.currentWeek == 0
    }
    return !AcademyWeeklyEngine.isAcademyWeeklyMode(save, stage7Engine)
  }

  fun currentEnergyPeriodKey(save: SaveGame, stage7Engine: Stage7Engine?): String {
    val pro = save.proCareer
    val date = save.player.gameDate
    if (pro != null) {
      return if (isMonthlyPlay(save, stage7Engine)) "PRO_${date}_M" else "PRO_${date}_W${pro.currentWeek}"
    }
    return if (AcademyWeeklyEngine.isAcademyWeeklyMode(save, stage7Engine)) {
      "ACAD_${date}_W${save.academyWeeklyState.currentWeek}"
    } else {
      "MONTH_${date}_M"
    }
  }

  fun itemStatus(
    save: SaveGame,
    item: ShopItemId,
    stage7Engine: Stage7Engine?,
  ): ShopItemStatus {
    val shop = save.shopState
    val canAfford = save.player.money >= item.price
    return when (item) {
      ShopItemId.BOOTS_VELDRA_STREET_FOX,
      ShopItemId.BOOTS_KORO_DUST_DEVIL,
      ShopItemId.BOOTS_ZENTAK_NIGHT_VIPER,
      ShopItemId.BOOTS_AERO9_FALCON_STRIKE,
      ShopItemId.BOOTS_KINGSFORD_PHANTOM_CROWN,
      ShopItemId.BOOTS_VOLCREST_THUNDER_X -> {
        val active = shop.ownedBoots.firstOrNull { it.itemId == item && it.monthsRemaining > 0 }
        if (active != null) {
          ShopItemStatus(
            item = item,
            canBuy = false,
            isOwned = true,
            monthsLeft = active.monthsRemaining,
            disabledReason = "Owned (${active.monthsRemaining} mo left)",
          )
        } else if (!canAfford) {
          ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
        } else {
          ShopItemStatus(item = item, canBuy = true)
        }
      }

      ShopItemId.ENERGY_SURGE_DRINK -> {
        val periodKey = currentEnergyPeriodKey(save, stage7Engine)
        val monthly = isMonthlyPlay(save, stage7Engine)
        if (shop.lastEnergyDrinkPeriodKey == periodKey) {
          ShopItemStatus(
            item = item,
            canBuy = false,
            disabledReason = if (monthly) "Already bought this month" else "Already bought this week",
          )
        } else if (!canAfford) {
          ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
        } else {
          ShopItemStatus(item = item, canBuy = true)
        }
      }

      ShopItemId.EQUIPMENT_BALL ->
        if (shop.hasBall) {
          ShopItemStatus(item = item, canBuy = false, isOwned = true, disabledReason = "Owned")
        } else if (!canAfford) {
          ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
        } else {
          ShopItemStatus(item = item, canBuy = true)
        }

      ShopItemId.EQUIPMENT_CONES_AND_LADDER ->
        if (shop.hasConesAndLadder) {
          ShopItemStatus(item = item, canBuy = false, isOwned = true, disabledReason = "Owned")
        } else if (!canAfford) {
          ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
        } else {
          ShopItemStatus(item = item, canBuy = true)
        }

      ShopItemId.EQUIPMENT_RECOVERY_KIT ->
        if (shop.hasRecoveryKit) {
          ShopItemStatus(item = item, canBuy = false, isOwned = true, disabledReason = "Owned")
        } else if (!canAfford) {
          ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
        } else {
          ShopItemStatus(item = item, canBuy = true)
        }

      ShopItemId.EQUIPMENT_PHYSIO_VISIT -> {
        val activeInjuries = save.player.injuries.filter { it.daysRemaining > 0 }
        when {
          activeInjuries.isEmpty() ->
            ShopItemStatus(item = item, canBuy = false, disabledReason = "No active injury")
          activeInjuries.none { !it.physioUsed } ->
            ShopItemStatus(item = item, canBuy = false, disabledReason = "Already used for current injury")
          !canAfford ->
            ShopItemStatus(item = item, canBuy = false, disabledReason = "Not enough money")
          else ->
            ShopItemStatus(item = item, canBuy = true)
        }
      }
    }
  }

  fun purchase(
    save: SaveGame,
    item: ShopItemId,
    stage7Engine: Stage7Engine?,
    savedAtIso: String,
  ): Result<Pair<SaveGame, String>> {
    val status = itemStatus(save, item, stage7Engine)
    if (!status.canBuy) {
      return Result.failure(IllegalStateException(status.disabledReason ?: "Cannot buy ${item.displayName}."))
    }
    val nextMoney = (save.player.money - item.price).coerceAtLeast(0L)
    var updatedPlayer = save.player.copy(money = nextMoney)
    var updatedShop = save.shopState
    val feedback: String

    when (item.category) {
      ShopCategory.BOOTS -> {
        val kept = updatedShop.ownedBoots.filter { it.itemId != item && it.monthsRemaining > 0 }
        updatedShop =
          updatedShop.copy(
            ownedBoots = kept + OwnedBoots(itemId = item, monthsRemaining = BOOTS_DURABILITY_MONTHS),
          )
        feedback = "Bought ${item.displayName} (+${item.bootsBonusPercent}% match success, 12 months)."
      }

      ShopCategory.ENERGY -> {
        val periodKey = currentEnergyPeriodKey(save, stage7Engine)
        val nextEnergy = (updatedPlayer.energy + SURGE_DRINK_ENERGY_GAIN).coerceIn(0, 100)
        updatedPlayer = updatedPlayer.copy(energy = nextEnergy)
        updatedShop = updatedShop.copy(lastEnergyDrinkPeriodKey = periodKey)
        feedback = "Drank ${item.displayName}: energy is now $nextEnergy/100."
      }

      ShopCategory.EQUIPMENT -> {
        when (item) {
          ShopItemId.EQUIPMENT_BALL -> {
            updatedShop = updatedShop.copy(hasBall = true)
            feedback = "Bought Ball (+5% Train yourself progress)."
          }
          ShopItemId.EQUIPMENT_CONES_AND_LADDER -> {
            updatedShop = updatedShop.copy(hasConesAndLadder = true)
            feedback = "Bought Cones and ladder (+10% speed Train yourself progress)."
          }
          ShopItemId.EQUIPMENT_RECOVERY_KIT -> {
            updatedShop = updatedShop.copy(hasRecoveryKit = true)
            feedback = "Bought Recovery kit (+3 energy on each rest day)."
          }
          ShopItemId.EQUIPMENT_PHYSIO_VISIT -> {
            val nextInjuries =
              updatedPlayer.injuries.map { inj ->
                if (inj.daysRemaining > 0 && !inj.physioUsed) {
                  val cutDays = (inj.daysRemaining * 0.75).roundToInt().coerceAtLeast(1)
                  inj.copy(daysRemaining = cutDays, physioUsed = true)
                } else {
                  inj
                }
              }
            updatedPlayer = updatedPlayer.copy(injuries = nextInjuries)
            val maxDays = nextInjuries.maxOfOrNull { it.daysRemaining } ?: 0
            feedback = "Physio visit done. Injury recovery reduced ($maxDays days left)."
          }
          else -> error("Unexpected equipment item: $item")
        }
      }
    }

    val updatedSave =
      save.copy(
        schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
        savedAtIso = savedAtIso,
        player = updatedPlayer,
        shopState = updatedShop,
      )
    return Result.success(updatedSave to feedback)
  }

  fun advanceMonthBootsWear(shopState: ShopState): Pair<ShopState, List<String>> {
    if (shopState.ownedBoots.isEmpty()) return shopState to emptyList()
    val remaining = mutableListOf<OwnedBoots>()
    val notices = mutableListOf<String>()
    for (pair in shopState.ownedBoots) {
      val next = pair.monthsRemaining - 1
      if (next > 0) {
        remaining.add(pair.copy(monthsRemaining = next))
      } else {
        notices.add("${pair.itemId.displayName} wore out after 12 months.")
      }
    }
    return shopState.copy(ownedBoots = remaining) to notices
  }
}
