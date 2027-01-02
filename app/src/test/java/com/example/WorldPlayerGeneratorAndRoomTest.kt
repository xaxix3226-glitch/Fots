package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AssetArchetypeRepository
import com.example.data.AssetClubRepository
import com.example.data.db.WorldDatabase
import com.example.data.db.WorldPlayerRepository
import com.example.data.json.MigrationResult
import com.example.data.json.defaultSaveMigrator
import com.example.domain.logic.ClubSquadEngine
import com.example.domain.logic.PlayerGenerator
import com.example.domain.logic.WorldNameBank
import com.example.domain.logic.WorldPlayerGenerator
import com.example.domain.model.AcademyTier
import com.example.domain.model.AgeGroup
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.FamilyWealth
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.Player
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SquadLevel
import com.example.domain.model.valueOf
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorldPlayerGeneratorAndRoomTest {

  private lateinit var context: Context
  private lateinit var database: WorldDatabase
  private lateinit var repository: WorldPlayerRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database =
      Room.inMemoryDatabaseBuilder(context, WorldDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = WorldPlayerRepository(database = database, ioDispatcher = Dispatchers.Unconfined)
  }

  @After
  fun tearDown() {
    database.close()
  }

  private fun sampleAttributes(v: Int = 8): PlayerAttributes {
    val av = AttributeValue(v, 0.0)
    return PlayerAttributes(
      ballControl = BallControlAttributes(av, av, av, av),
      passingAndSetPieces = PassingAndSetPiecesAttributes(av, av, av, av, av, av),
      attacking = AttackingAttributes(av, av),
      defending = DefendingAttributes(av, av, av, av),
      speed = SpeedAttributes(av, av, av, av),
      powerAndFitness = PowerAndFitnessAttributes(av, av, av, av),
      mentality = MentalityAttributes(av, av, av, av, av, av, av, av),
      goalkeeping = null,
    )
  }

  private fun sampleSave(clubId: String = "eng_arsenal", age: Int = 14): SaveGame =
    SaveGame(
      schemaVersion = CURRENT_SAVE_SCHEMA_VERSION,
      savedAtIso = "2027-01-01T00:00:00Z",
      player =
        Player(
          firstName = "Sam",
          lastName = "Dube",
          nationalityId = "england",
          hometown = "London",
          position = Position.ST,
          archetypeId = "st_poacher",
          specialSkills = emptyList(),
          age = age,
          gameDate = "2027-08-01",
          attributes = sampleAttributes(9),
          hiddenGrowthRate = 1.0,
          energy = 95,
          happiness = 75,
          school = 75,
          reputation = 20,
          hiddenScoutVisibility = 10,
          money = PlayerGenerator.startingMoneyFor(FamilyWealth.COMFORTABLE),
          familyWealth = FamilyWealth.COMFORTABLE,
          academyTier = AcademyTier.HIGH,
        ),
      clubId = clubId,
      lastClubAgeGroup = AgeGroup.forAge(age),
      playingAgeGroup = AgeGroup.forAge(age),
      wheelAccepted = true,
      clubWheelCompleted = true,
    )

  @Test
  fun nameBank_usesAttachedBigFourNamesPreservesOthersAndMixesFivePercentSurnames() {
    // Exact counts from attached player_names.txt (35 first names, 35 surnames for England, Spain, France, Italy)
    listOf("england", "spain", "france", "italy").forEach { nation ->
      val pool = WorldNameBank.POOLS.getValue(nation)
      assertEquals("$nation first names count", 35, pool.firstNames.size)
      assertEquals("$nation surnames count", 35, pool.surnames.size)
    }
    assertTrue("Adrián" in WorldNameBank.POOLS.getValue("spain").firstNames)
    assertTrue("Théo" in WorldNameBank.POOLS.getValue("france").firstNames)
    assertTrue("De Luca" in WorldNameBank.POOLS.getValue("italy").surnames)
    assertTrue("De Jong" in WorldNameBank.POOLS.getValue("netherlands").surnames)
    assertTrue("Thabo" in WorldNameBank.POOLS.getValue("south_africa").firstNames)

    // ~5% cross-nationality surname rate and strict uniqueness
    val rng = Random(1234L)
    val used = mutableSetOf<String>()
    val engFirsts = WorldNameBank.POOLS.getValue("england").firstNames.toSet()
    val engSurnames = WorldNameBank.POOLS.getValue("england").surnames.toSet()
    var foreignSurnameCount = 0
    val samples = 600
    repeat(samples) {
      val (f, l) = WorldNameBank.pickUniqueName("england", used, rng)
      assertTrue(f in engFirsts)
      if (l !in engSurnames) foreignSurnameCount++
    }
    assertEquals(samples, used.size)
    // Expect roughly 30 +/- 18 around 5%
    assertTrue("Expected ~5% cross-nationality surnames, got $foreignSurnameCount/$samples", foreignSurnameCount in 12..55)
  }

  @Test
  fun worldGeneration_seedsPlChampYouthFreeAgentsInOneTransactionWithExpectedNationalityMix() = runTest {
    val clubs = AssetClubRepository(context.assets).getClubs()
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()
    val save = sampleSave(clubId = "eng_arsenal", age = 14)
    val userClub = clubs.first { it.id == "eng_arsenal" }

    val progressUpdates = mutableListOf<Float>()
    val seedResult =
      repository.generateAndSeedWorld(
        save = save,
        allClubs = clubs,
        userClub = userClub,
        archetypes = archetypes,
        preserveExistingUserClubSquad = false,
        onProgress = { p, _ -> progressUpdates.add(p) },
      )

    assertTrue(progressUpdates.isNotEmpty())
    assertTrue(seedResult.elapsedMs >= 1L)
    assertTrue(repository.isWorldSeeded())
    assertEquals(WorldPlayerGenerator.FREE_AGENT_TARGET_COUNT, repository.countFreeAgents())

    val allActive = database.worldPlayerDao().getActivePlayers()
    assertEquals(seedResult.playerCount, allActive.size)

    // All 20 PL clubs have 25 senior players
    val plClubs = clubs.filter { WorldPlayerGenerator.isPremierLeagueClub(it) }
    assertEquals(20, plClubs.size)
    plClubs.forEach { c ->
      val ft = allActive.filter { it.clubId == c.id && it.clubLevel == SquadLevel.FIRST_TEAM.name }
      assertEquals("PL senior size for ${c.id}", 25, ft.size)
    }

    // All 24 Championship clubs have 25 senior players
    val champClubs = clubs.filter { WorldPlayerGenerator.isChampionshipClub(it) }
    assertEquals(24, champClubs.size)
    champClubs.forEach { c ->
      val ft = allActive.filter { it.clubId == c.id && it.clubLevel == SquadLevel.FIRST_TEAM.name }
      assertEquals("Championship senior size for ${c.id}", 25, ft.size)
    }

    // Non-English foreign clubs (e.g. Spain, Brazil) are NOT seeded unless the user is at one
    val foreignPlayers = allActive.filter { it.clubId?.startsWith("esp_") == true || it.clubId?.startsWith("bra_") == true }
    assertTrue("Other countries' clubs should be left untouched", foreignPlayers.isEmpty())

    // No duplicate full names within any club
    allActive.filter { it.clubId != null }.groupBy { it.clubId!! }.forEach { (clubId, roster) ->
      val names = roster.map { "${it.firstName} ${it.lastName}" }
      assertEquals("Duplicate full name in $clubId", names.size, names.toSet().size)
    }

    // Verify PL nationality distribution (~40% ENG, ~15% FRA, ~15% ESP, ~15% ITA, ~15% other across 550 players)
    val plPlayers = allActive.filter { it.clubId in plClubs.map { c -> c.id } && it.clubLevel == SquadLevel.FIRST_TEAM.name }
    val plTotal = plPlayers.size.toDouble()
    val plEngShare = plPlayers.count { it.nationalityId == "england" } / plTotal
    val plFraShare = plPlayers.count { it.nationalityId == "france" } / plTotal
    val plEspShare = plPlayers.count { it.nationalityId == "spain" } / plTotal
    val plItaShare = plPlayers.count { it.nationalityId == "italy" } / plTotal
    assertTrue("PL ENG share expected ~0.40, got $plEngShare", plEngShare in 0.30..0.50)
    assertTrue("PL FRA share expected ~0.15, got $plFraShare", plFraShare in 0.08..0.24)
    assertTrue("PL ESP share expected ~0.15, got $plEspShare", plEspShare in 0.08..0.24)
    assertTrue("PL ITA share expected ~0.15, got $plItaShare", plItaShare in 0.08..0.24)

    // Verify Championship nationality distribution (~65% ENG across 600 players)
    val champPlayers = allActive.filter { it.clubId in champClubs.map { c -> c.id } && it.clubLevel == SquadLevel.FIRST_TEAM.name }
    val champEngShare = champPlayers.count { it.nationalityId == "england" } / champPlayers.size.toDouble()
    assertTrue("Championship ENG share expected ~0.65, got $champEngShare", champEngShare in 0.55..0.75)

    // Youth squads mostly English (100% for U15)
    val u15Players = allActive.filter { it.clubLevel == SquadLevel.U15.name }
    assertTrue(u15Players.isNotEmpty())
    assertTrue(u15Players.all { it.nationalityId == "england" })

    // Wonderkids are rare (< 5% of all players) and every player has archetype & potential > 0
    val wonderkidShare = allActive.count { it.isWonderkid } / allActive.size.toDouble()
    assertTrue("Wonderkids should be rare, got $wonderkidShare", wonderkidShare < 0.05)
    assertTrue(allActive.all { it.archetypeId.isNotBlank() && it.potential in 5..20 })
  }

  @Test
  fun migrationAndOffSeasonBatches_preserveOldClubSquadAndRetireAddWeeklyBeforeAugust() = runTest {
    val clubs = AssetClubRepository(context.assets).getClubs()
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()
    val allClubsById = clubs.associateBy { it.id }

    // 1. Old v21 save migrates to v22 with worldSeeded=false and existing clubSquad intact.
    val legacySave = ClubSquadEngine.ensureClubSquad(sampleSave(clubId = "eng_arsenal", age = 15), allClubsById["eng_arsenal"], archetypes)
    val existingTeammateIds = legacySave.clubSquad!!.players.map { it.id }.toSet()

    repository.generateAndSeedWorld(
      save = legacySave,
      allClubs = clubs,
      userClub = allClubsById["eng_arsenal"],
      archetypes = archetypes,
      preserveExistingUserClubSquad = true,
    )

    val loadedArsenal = repository.loadClubSquadState("eng_arsenal")
    assertNotNull(loadedArsenal)
    assertTrue(existingTeammateIds.all { id -> loadedArsenal!!.players.any { it.id == id } })

    // 2. Weekly batches in June (1..4) and July (5..8) retire older players & add young replacements cleanly before August.
    var totalRetired = 0
    var totalAdded = 0
    for (batch in 1..8) {
      val month = if (batch <= 4) "06" else "07"
      val res =
        repository.runOffSeasonBatches(
          year = 2028,
          upToBatchInclusive = batch,
          gameDate = "2028-$month-01",
          allClubsById = allClubsById,
          archetypes = archetypes,
        )
      assertEquals(1, res.batchesExecuted)
      totalRetired += res.retiredCount
      totalAdded += res.addedCount
    }
    assertEquals("2028_batch_8", repository.getLastOffSeasonBatchKey())
    assertTrue("Expected at least some older players retired across 8 batches", totalRetired > 0)
    assertEquals("Every retired player gets a young replacement", totalRetired, totalAdded)

    // Re-running before August must be idempotent (no double execution)
    val noop = repository.runOffSeasonBatches(2028, 8, "2028-07-01", allClubsById, archetypes)
    assertEquals(0, noop.batchesExecuted)

    // Verify Migrator v21 -> v22
    val v21Json = """{"schemaVersion":21,"savedAtIso":"2027-01-01T00:00:00Z"}"""
    val mig = defaultSaveMigrator().migrateToLatest(v21Json)
    assertTrue(mig is MigrationResult.Ready)
    val outJson = (mig as MigrationResult.Ready).json
    assertTrue(outJson.contains("\"schemaVersion\":24"))
    assertTrue(outJson.contains("\"worldSeeded\":false"))
  }

  @Test
  fun archetypeAttributes_favorArchetypeKeyAttributesOverUnrelatedKeys() = runTest {
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()
    val poacher = archetypes.first { it.id == "st_poacher" }
    val club = AssetClubRepository(context.assets).getClubs().first { it.id == "eng_arsenal" }
    val rng = Random(77)
    var keySum = 0.0
    var otherSum = 0.0
    val count = 80
    val sampleKey = poacher.keyAttributes.first()
    val unrelatedKey = com.example.domain.model.AttributeKey.MARKING

    repeat(count) { i ->
      val p =
        WorldPlayerGenerator.generatePlayer(
          id = "attr_test_$i",
          club = club,
          level = SquadLevel.FIRST_TEAM,
          position = Position.ST,
          age = 24,
          shirtNumber = 9,
          archetypes = listOf(poacher),
          usedNames = mutableSetOf(),
          gameDate = "2027-08-01",
          rng = rng,
        )
      keySum += p.attributes.valueOf(sampleKey)!!.value
      otherSum += p.attributes.valueOf(unrelatedKey)!!.value
    }
    assertTrue("Archetype key attribute (${keySum / count}) should exceed non-key (${otherSum / count})", keySum > otherSum + 100)
  }
}
