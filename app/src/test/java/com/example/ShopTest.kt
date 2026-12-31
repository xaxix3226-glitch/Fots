package com.example

import com.example.data.JsonFileSaveRepository
import com.example.data.json.ArchetypeDto
import com.example.data.json.ClubDefinitionDto
import com.example.data.json.InjuryDefinitionDto
import com.example.data.json.JobDefinitionDto
import com.example.data.json.MatchMomentDto
import com.example.data.json.MonthCommentTemplateDto
import com.example.data.json.SpecialSkillDto
import com.example.data.json.TournamentCatalogDto
import com.example.domain.logic.AcademyWeeklyEngine
import com.example.domain.logic.MatchEngine
import com.example.domain.logic.MonthSimulator
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.ShopEngine
import com.example.domain.logic.Stage6MonthCoordinator
import com.example.domain.logic.Stage7Engine
import com.example.domain.model.AcademyTier
import com.example.domain.model.AcademyWeeklyState
import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeGroup
import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeValue
import com.example.domain.model.BOOTS_DURABILITY_MONTHS
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.ClubDefinition
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.FormLevel
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.Injury
import com.example.domain.model.InjuryDefinition
import com.example.domain.model.InjurySeverity
import com.example.domain.model.JobDefinition
import com.example.domain.model.MatchContextType
import com.example.domain.model.MatchMoment
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.MomentChoice
import com.example.domain.model.MonthCommentTemplate
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.OwnedBoots
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlanSlot
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.ProCareerState
import com.example.domain.model.ProRole
import com.example.domain.model.SaveGame
import com.example.domain.model.ShopCategory
import com.example.domain.model.ShopItemId
import com.example.domain.model.ShopState
import com.example.domain.model.SlotActivityType
import com.example.domain.model.SpecialSkill
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.TournamentCatalog
import com.example.domain.model.TrainingIntensity
import com.example.domain.repository.SaveLoadResult
import com.example.domain.repository.SaveWriteResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class ShopTest {

  @get:Rule
  val tempDir = TemporaryFolder()

  private data class Assets(
    val clubs: List<ClubDefinition>,
    val archetypes: List<Archetype>,
    val skills: List<SpecialSkill>,
    val moments: List<MatchMoment>,
    val jobs: List<JobDefinition>,
    val tournaments: TournamentCatalog,
    val injuries: List<InjuryDefinition>,
    val comments: List<MonthCommentTemplate>,
  )

  private fun v(value: Int, progress: Double = 0.0) = AttributeValue(value, progress)

  private fun loadAssets(): Assets {
    val moshi = Moshi.Builder().build()
    val clubs =
      moshi.adapter<List<ClubDefinitionDto>>(Types.newParameterizedType(List::class.java, ClubDefinitionDto::class.java))
        .fromJson(File("src/main/assets/clubs.json").readText())!!.map { it.toDomain() }
    val archetypes =
      moshi.adapter<List<ArchetypeDto>>(Types.newParameterizedType(List::class.java, ArchetypeDto::class.java))
        .fromJson(File("src/main/assets/archetypes.json").readText())!!.map { it.toDomain() }
    val skills =
      moshi.adapter<List<SpecialSkillDto>>(Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java))
        .fromJson(File("src/main/assets/special_skills.json").readText())!!.map { it.toDomain() }
    val moments =
      moshi.adapter<List<MatchMomentDto>>(Types.newParameterizedType(List::class.java, MatchMomentDto::class.java))
        .fromJson(File("src/main/assets/moments.json").readText())!!.map { it.toDomain() }
    val jobs =
      moshi.adapter<List<JobDefinitionDto>>(Types.newParameterizedType(List::class.java, JobDefinitionDto::class.java))
        .fromJson(File("src/main/assets/jobs.json").readText())!!.map { it.toDomain() }
    val tournaments =
      moshi.adapter(TournamentCatalogDto::class.java)
        .fromJson(File("src/main/assets/tournaments.json").readText())!!.toDomain()
    val injuries =
      moshi.adapter<List<InjuryDefinitionDto>>(Types.newParameterizedType(List::class.java, InjuryDefinitionDto::class.java))
        .fromJson(File("src/main/assets/injuries.json").readText())!!.map { it.toDomain() }
    val comments =
      moshi.adapter<List<MonthCommentTemplateDto>>(Types.newParameterizedType(List::class.java, MonthCommentTemplateDto::class.java))
        .fromJson(File("src/main/assets/comments.json").readText())!!.map { it.toDomain() }
    return Assets(clubs, archetypes, skills, moments, jobs, tournaments, injuries, comments)
  }

  private fun makePlayer(
    position: Position = Position.CM,
    age: Int = 15,
    gameDate: String = "2027-09-01",
    tier: AcademyTier? = AcademyTier.MID,
    energy: Int = 80,
    money: Long = 5000L,
    attrVal: Int = 8,
    injuries: List<Injury> = emptyList(),
  ): Player =
    Player(
      firstName = "Sipho",
      lastName = "Dlamini",
      nationalityId = "south_africa",
      hometown = "Soweto",
      position = position,
      archetypeId = if (position.isGoalkeeper) "gk_shot_stopper" else "mid_box_to_box",
      specialSkills = emptyList(),
      age = age,
      gameDate = gameDate,
      attributes =
        PlayerAttributes(
          ballControl = BallControlAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          passingAndSetPieces = PassingAndSetPiecesAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          attacking = AttackingAttributes(v(attrVal), v(attrVal)),
          defending = DefendingAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          speed = SpeedAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          powerAndFitness = PowerAndFitnessAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          mentality = MentalityAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal), v(attrVal)),
          goalkeeping = if (position.isGoalkeeper) GoalkeeperAttributes(v(attrVal), v(attrVal), v(attrVal), v(attrVal)) else null,
        ),
      hiddenGrowthRate = 1.0,
      energy = energy,
      happiness = 65,
      school = 70,
      reputation = 30,
      hiddenScoutVisibility = 35,
      money = money,
      familyWealth = FamilyWealth.COMFORTABLE,
      academyTier = tier,
      injuries = injuries,
    )

  private fun makeSave(
    player: Player = makePlayer(),
    clubId: String? = "rsa_table_bay_fc",
    proCareer: ProCareerState? = null,
    shopState: ShopState = ShopState(),
    trainingPlan: MonthlyPlan = MonthlyPlan.defaultRest(),
  ): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-09-01T00:00:00Z",
      player = player,
      clubId = clubId,
      proCareer = proCareer,
      shopState = shopState,
      trainingPlan = trainingPlan,
    )

  @Test
  fun `catalog defines exact 6 boots, Surge drink, and 4 equipment items with correct prices`() {
    assertEquals(6, ShopItemId.itemsIn(ShopCategory.BOOTS).size)
    assertEquals(1, ShopItemId.itemsIn(ShopCategory.ENERGY).size)
    assertEquals(4, ShopItemId.itemsIn(ShopCategory.EQUIPMENT).size)

    assertEquals("Veldra Street Fox" to 150L, ShopItemId.BOOTS_VELDRA_STREET_FOX.displayName to ShopItemId.BOOTS_VELDRA_STREET_FOX.price)
    assertEquals("Koro Dust Devil" to 150L, ShopItemId.BOOTS_KORO_DUST_DEVIL.displayName to ShopItemId.BOOTS_KORO_DUST_DEVIL.price)
    assertEquals("Zentak Night Viper" to 600L, ShopItemId.BOOTS_ZENTAK_NIGHT_VIPER.displayName to ShopItemId.BOOTS_ZENTAK_NIGHT_VIPER.price)
    assertEquals("Aero9 Falcon Strike" to 600L, ShopItemId.BOOTS_AERO9_FALCON_STRIKE.displayName to ShopItemId.BOOTS_AERO9_FALCON_STRIKE.price)
    assertEquals("Kingsford Phantom Crown" to 2000L, ShopItemId.BOOTS_KINGSFORD_PHANTOM_CROWN.displayName to ShopItemId.BOOTS_KINGSFORD_PHANTOM_CROWN.price)
    assertEquals("Volcrest Thunder X" to 2000L, ShopItemId.BOOTS_VOLCREST_THUNDER_X.displayName to ShopItemId.BOOTS_VOLCREST_THUNDER_X.price)
    assertEquals("Surge drink" to 15L, ShopItemId.ENERGY_SURGE_DRINK.displayName to ShopItemId.ENERGY_SURGE_DRINK.price)
    assertEquals("Ball" to 100L, ShopItemId.EQUIPMENT_BALL.displayName to ShopItemId.EQUIPMENT_BALL.price)
    assertEquals("Cones and ladder" to 250L, ShopItemId.EQUIPMENT_CONES_AND_LADDER.displayName to ShopItemId.EQUIPMENT_CONES_AND_LADDER.price)
    assertEquals("Recovery kit" to 300L, ShopItemId.EQUIPMENT_RECOVERY_KIT.displayName to ShopItemId.EQUIPMENT_RECOVERY_KIT.price)
    assertEquals("Physio visit" to 400L, ShopItemId.EQUIPMENT_PHYSIO_VISIT.displayName to ShopItemId.EQUIPMENT_PHYSIO_VISIT.price)
  }

  @Test
  fun `boots best-only bonus applies to match choice success and wears out after 12 months`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries)

    val initial = makeSave(player = makePlayer(money = 3000L))
    // Buy R150 (+1%) and R2000 (+3%) -> total spent 2150, best bonus must be +3 (not +4).
    val (afterFirst, _) = ShopEngine.purchase(initial, ShopItemId.BOOTS_VELDRA_STREET_FOX, s7, "2027-09-01T00:00:00Z").getOrThrow()
    val (afterSecond, _) = ShopEngine.purchase(afterFirst, ShopItemId.BOOTS_KINGSFORD_PHANTOM_CROWN, s7, "2027-09-01T00:00:00Z").getOrThrow()

    assertEquals(850L, afterSecond.player.money)
    assertEquals(3, ShopEngine.bestBootsBonus(afterSecond))
    assertFalse(ShopEngine.itemStatus(afterSecond, ShopItemId.BOOTS_KINGSFORD_PHANTOM_CROWN, s7).canBuy)
    assertTrue(ShopEngine.itemStatus(afterSecond, ShopItemId.BOOTS_VELDRA_STREET_FOX, s7).isOwned)

    // MatchEngine adds bootsSuccessModifier (+3%) to choice success percent.
    val matchNoBoots =
      matchEngine.startMatch(
        matchId = "m_base",
        player = initial.player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "League Match",
        isFinal = false,
        dayMode = null,
        seed = 42L,
        opponentStrengthOverride = 8,
        bootsSuccessModifier = 0,
      )
    val matchWithBoots =
      matchEngine.startMatch(
        matchId = "m_boots",
        player = afterSecond.player,
        form = FormLevel.AVERAGE,
        context = MatchContextType.LEAGUE_MATCH,
        title = "League Match",
        isFinal = false,
        dayMode = null,
        seed = 42L,
        opponentStrengthOverride = 8,
        bootsSuccessModifier = ShopEngine.bestBootsBonus(afterSecond),
      )
    val choice = MomentChoice(label = "Shoot", attribute = AttributeKey.SHOOTING, risk = ChoiceRisk.M)
    val pctBase = matchEngine.computeSuccessPercent(afterSecond.player, matchNoBoots, choice, FormLevel.AVERAGE)
    val pctBoots = matchEngine.computeSuccessPercent(afterSecond.player, matchWithBoots, choice, FormLevel.AVERAGE)
    assertEquals(pctBase + 3, pctBoots)

    // Advance 11 months -> still 1 month remaining, still +3%.
    var wornState = afterSecond.shopState
    repeat(BOOTS_DURABILITY_MONTHS - 1) {
      val (next, notices) = ShopEngine.advanceMonthBootsWear(wornState)
      wornState = next
      assertTrue(notices.isEmpty())
    }
    assertEquals(2, wornState.ownedBoots.size)
    assertEquals(1, wornState.ownedBoots.first().monthsRemaining)
    assertEquals(3, ShopEngine.bestBootsBonus(afterSecond.copy(shopState = wornState)))

    // 12th month -> both pairs wear out and bonus returns to 0; can rebuy.
    val (expiredState, expireNotices) = ShopEngine.advanceMonthBootsWear(wornState)
    assertTrue(expiredState.ownedBoots.isEmpty())
    assertEquals(2, expireNotices.size)
    val saveAfterWear = afterSecond.copy(shopState = expiredState)
    assertEquals(0, ShopEngine.bestBootsBonus(saveAfterWear))
    assertTrue(ShopEngine.itemStatus(saveAfterWear, ShopItemId.BOOTS_VELDRA_STREET_FOX, s7).canBuy)
  }

  @Test
  fun `surge drink caps at 100 and enforces weekly vs monthly limits`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)

    // Unaffordable check.
    val broke = makeSave(player = makePlayer(energy = 50, money = 10L))
    assertFalse(ShopEngine.itemStatus(broke, ShopItemId.ENERGY_SURGE_DRINK, s7).canBuy)
    assertTrue(ShopEngine.purchase(broke, ShopItemId.ENERGY_SURGE_DRINK, s7, "2027-09-01T00:00:00Z").isFailure)

    // Weekly mode (Academy September week 1): +10 capped at 100, blocked same week, allowed week 2.
    val academyWeekly = makeSave(player = makePlayer(gameDate = "2027-09-01", tier = AcademyTier.MID, energy = 95, money = 100L))
    val (afterDrinkW1, _) = ShopEngine.purchase(academyWeekly, ShopItemId.ENERGY_SURGE_DRINK, s7, "2027-09-01T00:00:00Z").getOrThrow()
    assertEquals(100, afterDrinkW1.player.energy)
    assertEquals(85L, afterDrinkW1.player.money)
    assertFalse(ShopEngine.itemStatus(afterDrinkW1, ShopItemId.ENERGY_SURGE_DRINK, s7).canBuy)

    val week2Save = afterDrinkW1.copy(academyWeeklyState = AcademyWeeklyState(currentWeek = 2))
    assertTrue(ShopEngine.itemStatus(week2Save, ShopItemId.ENERGY_SURGE_DRINK, s7).canBuy)

    // Monthly mode (Clubless NONE tier): blocked in same month, allowed next month.
    val clubless = makeSave(player = makePlayer(gameDate = "2027-09-01", tier = AcademyTier.NONE, energy = 50, money = 100L), clubId = null)
    val (afterMonthlyDrink, _) = ShopEngine.purchase(clubless, ShopItemId.ENERGY_SURGE_DRINK, s7, "2027-09-01T00:00:00Z").getOrThrow()
    assertEquals(60, afterMonthlyDrink.player.energy)
    val statusRepeat = ShopEngine.itemStatus(afterMonthlyDrink, ShopItemId.ENERGY_SURGE_DRINK, s7)
    assertFalse(statusRepeat.canBuy)
    assertEquals("Already bought this month", statusRepeat.disabledReason)

    val nextMonthSave = afterMonthlyDrink.copy(player = afterMonthlyDrink.player.copy(gameDate = "2027-10-01"))
    assertTrue(ShopEngine.itemStatus(nextMonthSave, ShopItemId.ENERGY_SURGE_DRINK, s7).canBuy)
  }

  @Test
  fun `ball and cones add up on Train yourself SPEED and leave team training untouched`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)

    val baseSave = makeSave(player = makePlayer(gameDate = "2027-08-01", tier = AcademyTier.MID, money = 1000L))
    assertEquals(1.0, ShopEngine.trainYourselfMultiplier(baseSave, AttributeGroup.SPEED), 1e-6)
    assertEquals(1.0, ShopEngine.trainYourselfMultiplier(baseSave, AttributeGroup.PASSING_AND_SET_PIECES), 1e-6)

    val (withBall, _) = ShopEngine.purchase(baseSave, ShopItemId.EQUIPMENT_BALL, s7, "2027-08-01T00:00:00Z").getOrThrow()
    assertEquals(1.05, ShopEngine.trainYourselfMultiplier(withBall, AttributeGroup.SPEED), 1e-6)
    assertEquals(1.05, ShopEngine.trainYourselfMultiplier(withBall, AttributeGroup.PASSING_AND_SET_PIECES), 1e-6)

    val (withBoth, _) = ShopEngine.purchase(withBall, ShopItemId.EQUIPMENT_CONES_AND_LADDER, s7, "2027-08-01T00:00:00Z").getOrThrow()
    // 1.0 + 0.05 + 0.10 = 1.15 for SPEED, 1.05 for other groups.
    assertEquals(1.15, ShopEngine.trainYourselfMultiplier(withBoth, AttributeGroup.SPEED), 1e-6)
    assertEquals(1.05, ShopEngine.trainYourselfMultiplier(withBoth, AttributeGroup.PASSING_AND_SET_PIECES), 1e-6)

    // Verify Train yourself (SPEED) gains +15% more progress in MonthSimulator than baseline.
    val sim = MonthSimulator(assets.skills, assets.injuries, assets.comments)
    val speedPlan =
      MonthlyPlan(
        slots = List(16) { PlanSlot(SlotActivityType.TRAIN, AttributeGroup.SPEED) },
        groupIntensities = MonthlyPlan.defaultGroupIntensities() + (AttributeGroup.SPEED to TrainingIntensity.NORMAL),
      )
    val baseClubless = baseSave.copy(player = baseSave.player.copy(gameDate = "2027-06-01", academyTier = AcademyTier.NONE), clubId = null, trainingPlan = speedPlan)
    val boostedClubless = withBoth.copy(player = withBoth.player.copy(gameDate = "2027-06-01", academyTier = AcademyTier.NONE), clubId = null, trainingPlan = speedPlan)

    val baseResult = sim.simulateMonth(baseClubless, "2027-06-01T00:00:00Z", Random(42))
    val boostedResult = sim.simulateMonth(boostedClubless, "2027-06-01T00:00:00Z", Random(42))

    val baseSpeedProgress = baseResult.updatedSave.player.attributes.speed.pace.progress
    val boostedSpeedProgress = boostedResult.updatedSave.player.attributes.speed.pace.progress
    assertTrue("Expected boosted ($boostedSpeedProgress) > base ($baseSpeedProgress)", boostedSpeedProgress > baseSpeedProgress)
    assertEquals(baseSpeedProgress * 1.15, boostedSpeedProgress, 1e-5)

    // Verify Tue/Thu team training in AcademyWeeklyEngine ignores Ball + Cones (same gains with vs without equipment).
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries, randomMoments = false)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val weekPrepBase =
      AcademyWeeklyEngine.startOrResumeWeek(
        save = baseSave.copy(academyWeeklyState = AcademyWeeklyState(currentWeek = 2)),
        coordinator = coord,
        savedAtIso = "2027-08-08T00:00:00Z",
        seed = 7L,
      )
    val weekPrepBoosted =
      AcademyWeeklyEngine.startOrResumeWeek(
        save = withBoth.copy(academyWeeklyState = AcademyWeeklyState(currentWeek = 2)),
        coordinator = coord,
        savedAtIso = "2027-08-08T00:00:00Z",
        seed = 7L,
      )
    // Default own days in week 2 are REST, so only Tue/Thu team training runs -> identical attribute gains.
    assertEquals(
      weekPrepBase.player.attributes.passingAndSetPieces.passing,
      weekPrepBoosted.player.attributes.passingAndSetPieces.passing,
    )
    assertEquals(
      weekPrepBase.player.attributes.speed.pace,
      weekPrepBoosted.player.attributes.speed.pace,
    )
  }

  @Test
  fun `recovery kit adds +3 energy on rest days in monthly, academy weekly, and pro`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)
    val restPlan = MonthlyPlan.defaultRest()
    val kitSave = makeSave(player = makePlayer(gameDate = "2027-06-01", tier = AcademyTier.NONE, energy = 0, money = 1000L), clubId = null, trainingPlan = restPlan)
    val (withKit, _) = ShopEngine.purchase(kitSave, ShopItemId.EQUIPMENT_RECOVERY_KIT, s7, "2027-06-01T00:00:00Z").getOrThrow()
    assertEquals(3, ShopEngine.restDayEnergyBonus(withKit))

    // Monthly rest: 10 TRAIN (NORMAL, -5 each = -50) + 6 REST (+6 base vs +9 with kit) starting from 0 (+50 start recovery).
    val sim = MonthSimulator(assets.skills, assets.injuries, assets.comments)
    val trainPlusRest =
      MonthlyPlan(
        slots = List(10) { PlanSlot.train(AttributeGroup.PASSING_AND_SET_PIECES) } + List(6) { PlanSlot.REST },
      )
    val resNoKit = sim.simulateMonth(kitSave.copy(trainingPlan = trainPlusRest), "2027-06-01T00:00:00Z", Random(11))
    val resWithKit = sim.simulateMonth(withKit.copy(trainingPlan = trainPlusRest), "2027-06-01T00:00:00Z", Random(11))
    // 6 REST slots * 3 = +18 energy delta (below 100 cap).
    assertEquals(resNoKit.updatedSave.player.energy + 18, resWithKit.updatedSave.player.energy)

    // Academy weekly rest preview includes +3 energy on FRI team rest day (+15 base + 3 kit = +18).
    val matchEngine = MatchEngine(assets.moments, assets.tournaments.commentary, assets.skills, assets.injuries, randomMoments = false)
    val coord = Stage6MonthCoordinator(assets.skills, assets.injuries, assets.comments, assets.jobs, assets.tournaments, matchEngine, s7)
    val academySave = withKit.copy(player = withKit.player.copy(gameDate = "2027-08-01", academyTier = AcademyTier.MID), clubId = "rsa_table_bay_fc")
    val preview = AcademyWeeklyEngine.buildWeekPreview(academySave, coord)
    val friday = preview.first { it.dayIndex == 4 }
    assertTrue("Expected +18 energy in Friday subtitle, got ${friday.subtitle}", friday.subtitle.contains("+18"))

    // Pro off-season / weekly rest slots gain +3 extra energy with Recovery kit.
    val proEngine = ProCareerEngine(assets.skills, assets.injuries, assets.comments, matchEngine, s7)
    val proNoKit =
      makeSave(
        player = makePlayer(age = 18, gameDate = "2027-08-01", energy = 10, money = 1000L),
        proCareer =
          ProCareerState(
            activeClubId = null, // Free agent -> no match pending, completes week in 1 turn
            contractEndYear = 2030,
            currentWeek = 1,
            role = ProRole.ROTATION,
            weeklySlots = List(4) { PlanSlot.REST },
          ),
      )
    val proWithKit = proNoKit.copy(shopState = ShopState(hasRecoveryKit = true))
    val proResNoKit = proEngine.startOrResumeProTurn(proNoKit, "2027-08-01T00:00:00Z", seed = 3L)
    val proResWithKit = proEngine.startOrResumeProTurn(proWithKit, "2027-08-01T00:00:00Z", seed = 3L)
    assertEquals(proResNoKit.player.energy + 12, proResWithKit.player.energy)
  }

  @Test
  fun `physio visit cuts remaining injury days by 25 percent once per injury`() {
    val assets = loadAssets()
    val s7 = Stage7Engine(assets.clubs, assets.archetypes, assets.skills)

    // Healthy player cannot buy Physio visit.
    val healthy = makeSave(player = makePlayer(money = 1000L, injuries = emptyList()))
    assertFalse(ShopEngine.itemStatus(healthy, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7).canBuy)

    // Injured player (20 days remaining) cuts to 15 days remaining, cannot reuse on same injury.
    val injury1 = Injury(id = "hamstring", name = "Hamstring Strain", severity = InjurySeverity.MAJOR, daysRemaining = 20, recurrenceCount = 0)
    val injured = makeSave(player = makePlayer(money = 1000L, injuries = listOf(injury1)))
    assertTrue(ShopEngine.itemStatus(injured, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7).canBuy)

    val (afterPhysio, _) = ShopEngine.purchase(injured, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7, "2027-09-01T00:00:00Z").getOrThrow()
    assertEquals(600L, afterPhysio.player.money)
    assertEquals(15, afterPhysio.player.injuries.single().daysRemaining)
    assertTrue(afterPhysio.player.injuries.single().physioUsed)
    assertFalse(ShopEngine.itemStatus(afterPhysio, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7).canBuy)

    // Subsequent new injury (even same catalog id) can use Physio visit again.
    val injury2 = Injury(id = "hamstring", name = "Hamstring Strain", severity = InjurySeverity.MINOR, daysRemaining = 8, recurrenceCount = 1)
    val newInjurySave = afterPhysio.copy(player = afterPhysio.player.copy(injuries = listOf(injury2)))
    assertTrue(ShopEngine.itemStatus(newInjurySave, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7).canBuy)
    val (afterSecondPhysio, _) = ShopEngine.purchase(newInjurySave, ShopItemId.EQUIPMENT_PHYSIO_VISIT, s7, "2027-10-01T00:00:00Z").getOrThrow()
    assertEquals(6, afterSecondPhysio.player.injuries.single().daysRemaining)
  }

  @Test
  fun `schema v18 migrates cleanly to v19 and shop state round-trips through repository`() = runTest {
    val v18Json =
      """
      {
        "schemaVersion": 18,
        "savedAtIso": "2027-09-01T00:00:00Z",
        "rerollUsed": false,
        "revealCompleted": true,
        "respinUsed": false,
        "wheelAccepted": true,
        "clubWheelCompleted": true,
        "clubId": "rsa_table_bay_fc",
        "player": {
          "firstName": "Sipho",
          "lastName": "Dlamini",
          "nationalityId": "south_africa",
          "hometown": "Soweto",
          "position": "CM",
          "archetypeId": "mid_box_to_box",
          "specialSkills": [],
          "age": 15,
          "gameDate": "2027-09-01",
          "attributes": {
            "ballControl": {"firstTouch":{"value":8,"progress":0.0},"dribbling":{"value":8,"progress":0.0},"weakFoot":{"value":8,"progress":0.0},"flair":{"value":8,"progress":0.0}},
            "passingAndSetPieces": {"passing":{"value":8,"progress":0.0},"vision":{"value":8,"progress":0.0},"crossing":{"value":8,"progress":0.0},"corners":{"value":8,"progress":0.0},"freeKicks":{"value":8,"progress":0.0},"penalties":{"value":8,"progress":0.0}},
            "attacking": {"shooting":{"value":8,"progress":0.0},"heading":{"value":8,"progress":0.0}},
            "defending": {"tackling":{"value":8,"progress":0.0},"marking":{"value":8,"progress":0.0},"positioning":{"value":8,"progress":0.0},"anticipation":{"value":8,"progress":0.0}},
            "speed": {"pace":{"value":8,"progress":0.0},"acceleration":{"value":8,"progress":0.0},"agility":{"value":8,"progress":0.0},"balance":{"value":8,"progress":0.0}},
            "powerAndFitness": {"strength":{"value":8,"progress":0.0},"stamina":{"value":8,"progress":0.0},"jumping":{"value":8,"progress":0.0},"naturalFitness":{"value":8,"progress":0.0}},
            "mentality": {"composure":{"value":8,"progress":0.0},"concentration":{"value":8,"progress":0.0},"decisions":{"value":8,"progress":0.0},"aggression":{"value":8,"progress":0.0},"workRate":{"value":8,"progress":0.0},"teamwork":{"value":8,"progress":0.0},"determination":{"value":8,"progress":0.0},"leadership":{"value":8,"progress":0.0}},
            "goalkeeping": null
          },
          "hiddenGrowthRate": 1.0,
          "energy": 80,
          "happiness": 70,
          "school": 75,
          "reputation": 30,
          "hiddenScoutVisibility": 35,
          "money": 2500,
          "familyWealth": "COMFORTABLE",
          "academyTier": "MID",
          "injuries": [
            {"id": "ankle", "name": "Ankle Sprain", "severity": "MINOR", "daysRemaining": 10, "recurrenceCount": 0}
          ]
        }
      }
      """.trimIndent()

    val dir = tempDir.newFolder()
    File(dir, JsonFileSaveRepository.SAVE_FILE_NAME).writeText(v18Json)
    val repo = JsonFileSaveRepository(dir)

    val loadResult = repo.loadSave()
    assertTrue("Expected Valid save, got $loadResult", loadResult is SaveLoadResult.Valid)
    val migrated = (loadResult as SaveLoadResult.Valid).save
    assertEquals(CURRENT_SAVE_SCHEMA_VERSION, migrated.schemaVersion)
    assertEquals(ShopState(), migrated.shopState)
    assertFalse(migrated.player.injuries.single().physioUsed)

    val modified =
      migrated.copy(
        shopState =
          ShopState(
            ownedBoots = listOf(OwnedBoots(ShopItemId.BOOTS_AERO9_FALCON_STRIKE, 9)),
            hasBall = true,
            hasConesAndLadder = true,
            hasRecoveryKit = true,
            lastEnergyDrinkPeriodKey = "ACAD_2027-09-01_W1",
          ),
        player =
          migrated.player.copy(
            injuries = listOf(migrated.player.injuries.single().copy(physioUsed = true)),
          ),
      )
    assertTrue(repo.writeSave(modified) is SaveWriteResult.Success)
    val reloaded = (repo.loadSave() as SaveLoadResult.Valid).save
    assertEquals(modified.shopState, reloaded.shopState)
    assertTrue(reloaded.player.injuries.single().physioUsed)
  }
}
