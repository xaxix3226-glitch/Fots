package com.example.domain.model

import com.squareup.moshi.JsonClass

const val BOOTS_DURABILITY_MONTHS: Int = 12
const val SURGE_DRINK_ENERGY_GAIN: Int = 10
const val RECOVERY_KIT_REST_ENERGY_BONUS: Int = 3

enum class ShopCategory(val displayName: String) {
  BOOTS("Boots"),
  ENERGY("Energy"),
  EQUIPMENT("Equipment"),
}

enum class ShopItemId(
  val category: ShopCategory,
  val displayName: String,
  val price: Long,
  val description: String,
  val bootsBonusPercent: Int = 0,
  val isConsumable: Boolean = false,
) {
  // Boots
  BOOTS_VELDRA_STREET_FOX(
    category = ShopCategory.BOOTS,
    displayName = "Veldra Street Fox",
    price = 150L,
    description = "+1% match choice success",
    bootsBonusPercent = 1,
  ),
  BOOTS_KORO_DUST_DEVIL(
    category = ShopCategory.BOOTS,
    displayName = "Koro Dust Devil",
    price = 150L,
    description = "+1% match choice success",
    bootsBonusPercent = 1,
  ),
  BOOTS_ZENTAK_NIGHT_VIPER(
    category = ShopCategory.BOOTS,
    displayName = "Zentak Night Viper",
    price = 600L,
    description = "+2% match choice success",
    bootsBonusPercent = 2,
  ),
  BOOTS_AERO9_FALCON_STRIKE(
    category = ShopCategory.BOOTS,
    displayName = "Aero9 Falcon Strike",
    price = 600L,
    description = "+2% match choice success",
    bootsBonusPercent = 2,
  ),
  BOOTS_KINGSFORD_PHANTOM_CROWN(
    category = ShopCategory.BOOTS,
    displayName = "Kingsford Phantom Crown",
    price = 2000L,
    description = "+3% match choice success",
    bootsBonusPercent = 3,
  ),
  BOOTS_VOLCREST_THUNDER_X(
    category = ShopCategory.BOOTS,
    displayName = "Volcrest Thunder X",
    price = 2000L,
    description = "+3% match choice success",
    bootsBonusPercent = 3,
  ),

  // Energy
  ENERGY_SURGE_DRINK(
    category = ShopCategory.ENERGY,
    displayName = "Surge drink",
    price = 15L,
    description = "+10 energy, max once per period",
    isConsumable = true,
  ),

  // Equipment
  EQUIPMENT_BALL(
    category = ShopCategory.EQUIPMENT,
    displayName = "Ball",
    price = 100L,
    description = "+5% progress from Train yourself",
  ),
  EQUIPMENT_CONES_AND_LADDER(
    category = ShopCategory.EQUIPMENT,
    displayName = "Cones and ladder",
    price = 250L,
    description = "+10% progress when training speed yourself",
  ),
  EQUIPMENT_RECOVERY_KIT(
    category = ShopCategory.EQUIPMENT,
    displayName = "Recovery kit",
    price = 300L,
    description = "+3 energy on each rest day",
  ),
  EQUIPMENT_PHYSIO_VISIT(
    category = ShopCategory.EQUIPMENT,
    displayName = "Physio visit",
    price = 400L,
    description = "Cuts remaining injury time by 25%, once per injury",
    isConsumable = true,
  );

  companion object {
    fun itemsIn(category: ShopCategory): List<ShopItemId> =
      entries.filter { it.category == category }
  }
}

@JsonClass(generateAdapter = true)
data class OwnedBoots(
  val itemId: ShopItemId,
  val monthsRemaining: Int,
) {
  init {
    require(itemId.category == ShopCategory.BOOTS) { "OwnedBoots itemId must be in BOOTS category" }
    require(monthsRemaining >= 0) { "OwnedBoots monthsRemaining must be >= 0" }
  }

  val successBonusPercent: Int
    get() = if (monthsRemaining > 0) itemId.bootsBonusPercent else 0
}

@JsonClass(generateAdapter = true)
data class ShopState(
  val ownedBoots: List<OwnedBoots> = emptyList(),
  val hasBall: Boolean = false,
  val hasConesAndLadder: Boolean = false,
  val hasRecoveryKit: Boolean = false,
  val lastEnergyDrinkPeriodKey: String? = null,
)
