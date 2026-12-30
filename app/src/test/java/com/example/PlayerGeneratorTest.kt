package com.example

import com.example.data.json.ArchetypeDto
import com.example.data.json.SpecialSkillDto
import com.example.domain.logic.PlayerGenerator
import com.example.domain.model.Archetype
import com.example.domain.model.AttributeKey
import com.example.domain.model.FamilyWealth
import com.example.domain.model.NameValidationResult
import com.example.domain.model.PlayerNameValidator
import com.example.domain.model.Position
import com.example.domain.model.SkillRarity
import com.example.domain.model.SpecialSkill
import com.example.domain.model.valueOf
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class PlayerGeneratorTest {

  private val gkOnlySkillIds = setOf("cat_reflexes", "safe_hands", "penalty_stopper", "sweeper")
  private val expectedGkEligibleIds =
    setOf(
      "cat_reflexes",
      "safe_hands",
      "penalty_stopper",
      "sweeper",
      "visionary",
      "press_resistant",
      "silk_touch",
      "ankle_breaker",
      "two_footed",
      "rapid_pace",
      "tank",
      "cat_balance",
      "quick_healer",
      "iron_joints",
      "ageless",
      "born_leader",
      "fast_learner",
      "big_game",
      "super_sub",
      "scout_magnet",
    )

  private fun loadAssetArchetypes(): List<Archetype> {
    val file = File("src/main/assets/archetypes.json")
    val moshi = Moshi.Builder().build()
    val adapter =
      moshi.adapter<List<ArchetypeDto>>(
        Types.newParameterizedType(List::class.java, ArchetypeDto::class.java)
      )
    return adapter.fromJson(file.readText(Charsets.UTF_8))!!.map { it.toDomain() }
  }

  private fun loadAssetSpecialSkills(): List<SpecialSkill> {
    val file = File("src/main/assets/special_skills.json")
    val moshi = Moshi.Builder().build()
    val adapter =
      moshi.adapter<List<SpecialSkillDto>>(
        Types.newParameterizedType(List::class.java, SpecialSkillDto::class.java)
      )
    return adapter.fromJson(file.readText(Charsets.UTF_8))!!.map { it.toDomain() }
  }

  @Test
  fun `generate 10000 players matches eligibility rarity weights caps and distributions`() {
    val archetypes = loadAssetArchetypes()
    val skills = loadAssetSpecialSkills()
    assertEquals(35, skills.size)
    assertEquals(23, skills.count { it.rarity == SkillRarity.COMMON })
    assertEquals(10, skills.count { it.rarity == SkillRarity.RARE })
    assertEquals(2, skills.count { it.rarity == SkillRarity.LEGENDARY })

    val archetypesById = archetypes.associateBy { it.id }
    val skillsById = skills.associateBy { it.id }

    val generator =
      PlayerGenerator(
        archetypes = archetypes,
        specialSkills = skills,
        random = Random(seed = 20270303L),
      )

    val positions = Position.entries
    val totalPlayers = 10_000

    var skillCount0 = 0
    var skillCount1 = 0
    var skillCount2 = 0

    var wealthStruggling = 0
    var wealthComfortable = 0
    var wealthWealthy = 0

    var growthSum = 0.0
    var growthCenterCount = 0
    var growthOuterCount = 0

    var boostedTotal = 0
    var boosted13To15 = 0
    var boosted16To25 = 0
    var boosted16To18 = 0
    var boosted19To25 = 0

    var otherTotal = 0
    var other13To15 = 0
    var other16To25 = 0

    // Rarity weight tracking on single-skill non-matching picks
    var commonNonMatchPicks = 0
    var commonNonMatchOpps = 0
    var rareNonMatchPicks = 0
    var rareNonMatchOpps = 0
    var legendaryNonMatchPicks = 0
    var legendaryNonMatchOpps = 0

    // Matching x5 multiplier tracking for COMMON skills on single-skill picks
    var commonMatchPicks = 0
    var commonMatchOpps = 0

    val gkSkillsSeen = mutableSetOf<String>()
    val outfieldSkillsSeen = mutableSetOf<String>()

    repeat(totalPlayers) { index ->
      val position = positions[index % positions.size]
      val player =
        generator.generateNewPlayer(
          firstName = "Thabo",
          lastName = "Mokoena",
          nationalityId = "south_africa",
          position = position,
        )

      assertEquals(12, player.age)
      assertEquals("2027-01-01", player.gameDate)
      assertEquals(100, player.energy)
      assertEquals(70, player.happiness)
      assertEquals(70, player.school)
      assertEquals(0, player.reputation)
      assertEquals(0, player.hiddenScoutVisibility)
      assertNull(player.academyTier)
      assertTrue(player.injuries.isEmpty())

      assertTrue(player.hiddenGrowthRate in 0.85..1.15)
      growthSum += player.hiddenGrowthRate
      if (player.hiddenGrowthRate in 0.95..1.05) growthCenterCount++ else growthOuterCount++

      when (player.familyWealth) {
        FamilyWealth.STRUGGLING -> {
          wealthStruggling++
          assertEquals(50L, player.money)
        }
        FamilyWealth.COMFORTABLE -> {
          wealthComfortable++
          assertEquals(200L, player.money)
        }
        FamilyWealth.WEALTHY -> {
          wealthWealthy++
          assertEquals(600L, player.money)
        }
      }

      val archetype = archetypesById.getValue(player.archetypeId)
      assertTrue(position in archetype.positions)

      assertEquals(player.specialSkills.size, player.specialSkills.toSet().size)
      when (player.specialSkills.size) {
        0 -> skillCount0++
        1 -> skillCount1++
        2 -> skillCount2++
        else -> throw AssertionError("Unexpected skill count: ${player.specialSkills.size}")
      }

      if (position.isGoalkeeper) {
        assertNotNull(player.attributes.goalkeeping)
        for (skillId in player.specialSkills) {
          assertTrue("GK received ineligible skill: $skillId", skillId in expectedGkEligibleIds)
        }
        gkSkillsSeen.addAll(player.specialSkills)
      } else {
        assertNull(player.attributes.goalkeeping)
        for (skillId in player.specialSkills) {
          assertTrue("Outfield player received GK-only skill: $skillId", skillId !in gkOnlySkillIds)
        }
        outfieldSkillsSeen.addAll(player.specialSkills)
      }

      // Single-skill tracking for rarity and x5 archetype match multiplier
      if (player.specialSkills.size == 1) {
        val archKeys = archetype.keyAttributes.toSet()
        val eligible = skills.filter { position !in it.excludedPositions }
        for (candidate in eligible) {
          val matchesArch = candidate.bonuses.keys.any { it in archKeys }
          when (candidate.rarity) {
            SkillRarity.COMMON -> if (matchesArch) commonMatchOpps++ else commonNonMatchOpps++
            SkillRarity.RARE -> if (!matchesArch) rareNonMatchOpps++
            SkillRarity.LEGENDARY -> if (!matchesArch) legendaryNonMatchOpps++
          }
        }
        val picked = skillsById.getValue(player.specialSkills.first())
        val pickedMatches = picked.bonuses.keys.any { it in archKeys }
        when (picked.rarity) {
          SkillRarity.COMMON -> if (pickedMatches) commonMatchPicks++ else commonNonMatchPicks++
          SkillRarity.RARE -> if (!pickedMatches) rareNonMatchPicks++
          SkillRarity.LEGENDARY -> if (!pickedMatches) legendaryNonMatchPicks++
        }
      }

      val boostedKeys = buildSet {
        addAll(archetype.keyAttributes)
        player.specialSkills.forEach { addAll(skillsById.getValue(it).bonuses.keys) }
      }
      val activeKeys = if (position.isGoalkeeper) AttributeKey.entries else AttributeKey.outfieldKeys
      for (key in activeKeys) {
        val attr = player.attributes.valueOf(key)!!
        assertTrue("Attribute $key value out of 2..25: ${attr.value}", attr.value in 2..25)
        assertEquals(0.0, attr.progress, 0.0)

        if (key in boostedKeys) {
          boostedTotal++
          if (attr.value in 13..15) boosted13To15++
          if (attr.value in 16..25) {
            boosted16To25++
            if (attr.value <= 18) boosted16To18++ else boosted19To25++
          }
        } else {
          otherTotal++
          if (attr.value in 13..15) other13To15++
          if (attr.value in 16..25) other16To25++
        }
      }
    }

    // Skill count percentages: 40% / 45% / 15% (+/- 2.5%)
    assertEquals(0.40, skillCount0 / totalPlayers.toDouble(), 0.025)
    assertEquals(0.45, skillCount1 / totalPlayers.toDouble(), 0.025)
    assertEquals(0.15, skillCount2 / totalPlayers.toDouble(), 0.025)

    // Eligibility sanity checks
    assertTrue("Expected outfield to see most of the 31 eligible skills, saw ${outfieldSkillsSeen.size}", outfieldSkillsSeen.size >= 30)
    assertTrue("Expected GK to see most of the 20 eligible skills, saw ${gkSkillsSeen.size}", gkSkillsSeen.size >= 18)

    // Rarity weights: C=10, R=3, L=1 (non-matching per-skill rates)
    val cNonRate = commonNonMatchPicks.toDouble() / commonNonMatchOpps.toDouble()
    val rNonRate = rareNonMatchPicks.toDouble() / rareNonMatchOpps.toDouble()
    val lNonRate = legendaryNonMatchPicks.toDouble() / legendaryNonMatchOpps.toDouble()
    val cToRRatio = cNonRate / rNonRate
    assertTrue("Expected C:R weight ratio ~3.33, got $cToRRatio", cToRRatio in 2.4..4.5)
    assertTrue("Expected R rate > L rate ($rNonRate vs $lNonRate)", rNonRate > lNonRate)
    assertTrue("Expected L rate > 0 in 10k players", lNonRate > 0.0)

    // Matching multiplier x5 for COMMON skills
    val cMatchRate = commonMatchPicks.toDouble() / commonMatchOpps.toDouble()
    val matchRatio = cMatchRate / cNonRate
    assertTrue("Expected ~5x archetype match multiplier on COMMON skills, got $matchRatio", matchRatio in 4.0..6.2)

    // Family wealth percentages: 35% / 50% / 15%
    assertEquals(0.35, wealthStruggling / totalPlayers.toDouble(), 0.025)
    assertEquals(0.50, wealthComfortable / totalPlayers.toDouble(), 0.025)
    assertEquals(0.15, wealthWealthy / totalPlayers.toDouble(), 0.025)

    // Growth rate peaked near 1.0
    assertEquals(1.0, growthSum / totalPlayers.toDouble(), 0.01)
    assertTrue(growthCenterCount > growthOuterCount)

    // Rare roll percentages
    assertEquals(0.03, boosted13To15.toDouble() / boostedTotal.toDouble(), 0.008)
    assertEquals(0.001, boosted16To25.toDouble() / boostedTotal.toDouble(), 0.001)
    assertTrue(boosted16To18 >= boosted19To25)
    assertEquals(0.002, other13To15.toDouble() / otherTotal.toDouble(), 0.0015)
    assertEquals(0, other16To25)
  }

  @Test
  fun `fixed skill bonuses cap at 12 before rare rolls`() {
    val archetype =
      Archetype(
        id = "test_st",
        name = "Test Striker",
        positions = listOf(Position.ST),
        keyAttributes = listOf(AttributeKey.SHOOTING, AttributeKey.PENALTIES),
      )
    val iceVeins =
      SpecialSkill(
        id = "ice_veins",
        name = "Ice Veins",
        rarity = SkillRarity.RARE,
        description = "Cool under pressure.",
        bonuses = mapOf(AttributeKey.PENALTIES to 2, AttributeKey.COMPOSURE to 1),
      )
    // Deterministic Random:
    // - wealth roll = 0.5
    // - growth rolls = 0.5, 0.5
    // - archetype pick = 0
    // - skill count roll = 50 (1 skill)
    // - skill pick = 0 (ice_veins)
    // - base attribute rolls: max (nextInt(4) = 3 => 3 + 3 + 2 = 8)
    // - archetype bonus: nextInt(2, 5) => 4 (8 + 4 = 12)
    // - ice_veins adds penalties +2 => capped at 12 (NOT 14!), composure +1 => 9
    // - rare rolls: 0.99 (no rare roll fires)
    val deterministicRandom =
      object : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int =
          when (until) {
            100 -> 50 // 1 skill
            4 -> 3 // max base 8
            else -> 0
          }
        override fun nextInt(from: Int, until: Int): Int = until - 1 // max archetype bonus (+4)
        override fun nextDouble(): Double = 0.99 // no rare roll
      }

    val player =
      PlayerGenerator(
        archetypes = listOf(archetype),
        specialSkills = listOf(iceVeins),
        random = deterministicRandom,
      ).generateNewPlayer(
        firstName = "Test",
        lastName = "Player",
        nationalityId = "england",
        position = Position.ST,
      )

    assertEquals(12, player.attributes.passingAndSetPieces.penalties.value)
    assertEquals(12, player.attributes.attacking.shooting.value)
    assertEquals(9, player.attributes.mentality.composure.value)
    assertEquals(8, player.attributes.passingAndSetPieces.passing.value)
  }

  @Test
  fun `reroll preserves identity wealth money growth rate and starting meters`() {
    val generator =
      PlayerGenerator(
        archetypes = loadAssetArchetypes(),
        specialSkills = loadAssetSpecialSkills(),
        random = Random(seed = 42L),
      )
    val original =
      generator.generateNewPlayer(
        firstName = "André",
        lastName = "O'Connor-Silva",
        nationalityId = "brazil",
        position = Position.ST,
      )
    val rerolled = generator.rerollPlayer(original)

    assertEquals(original.name, rerolled.name)
    assertEquals(original.nationalityId, rerolled.nationalityId)
    assertEquals(original.position, rerolled.position)
    assertEquals(original.age, rerolled.age)
    assertEquals(original.gameDate, rerolled.gameDate)
    assertEquals(original.hiddenGrowthRate, rerolled.hiddenGrowthRate, 0.0)
    assertEquals(original.energy, rerolled.energy)
    assertEquals(original.happiness, rerolled.happiness)
    assertEquals(original.school, rerolled.school)
    assertEquals(original.reputation, rerolled.reputation)
    assertEquals(original.hiddenScoutVisibility, rerolled.hiddenScoutVisibility)
    assertEquals(original.money, rerolled.money)
    assertEquals(original.familyWealth, rerolled.familyWealth)
    assertEquals(original.academyTier, rerolled.academyTier)
    assertEquals(original.injuries, rerolled.injuries)
  }

  @Test
  fun `name validator enforces Prompt 2 Answer 6 rules`() {
    assertEquals(NameValidationResult.Valid("José O'Brien-Mokoena"), PlayerNameValidator.validate("  José O'Brien-Mokoena  "))
    assertEquals(NameValidationResult.TooShort, PlayerNameValidator.validate(" A "))
    assertEquals(NameValidationResult.TooLong, PlayerNameValidator.validate("A".repeat(31)))
    assertEquals(NameValidationResult.InvalidCharacters, PlayerNameValidator.validate("Player 10"))
    assertEquals(NameValidationResult.MissingLetter, PlayerNameValidator.validate("--''"))
  }
}
