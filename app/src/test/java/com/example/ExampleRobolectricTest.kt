package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AssetArchetypeRepository
import com.example.data.AssetNationRepository
import com.example.data.AssetSpecialSkillRepository
import com.example.domain.model.Position
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Road to Pro`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Road to Pro", context.getString(R.string.app_name))
  }

  @Test
  fun `nations asset loads all 12 expected nations with flags`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nations = AssetNationRepository(context.assets).getNations()
    assertEquals(12, nations.size)
    assertTrue(nations.all { it.flagEmoji.isNotBlank() })
    assertTrue(nations.any { it.id == "south_africa" && it.name == "South Africa" && it.countryCode == "RSA" })
    assertTrue(nations.any { it.id == "england" && it.name == "England" && it.countryCode == "ENG" })
    assertTrue(nations.any { it.id == "spain" && it.name == "Spain" && it.countryCode == "ESP" })
    assertTrue(nations.any { it.id == "germany" && it.name == "Germany" && it.countryCode == "GER" })
    assertTrue(nations.any { it.id == "france" && it.name == "France" && it.countryCode == "FRA" })
    assertTrue(nations.any { it.id == "italy" && it.name == "Italy" && it.countryCode == "ITA" })
    assertTrue(nations.any { it.id == "brazil" && it.name == "Brazil" && it.countryCode == "BRA" })
    assertTrue(nations.any { it.id == "argentina" && it.name == "Argentina" && it.countryCode == "ARG" })
    assertTrue(nations.any { it.id == "portugal" && it.name == "Portugal" && it.countryCode == "POR" })
    assertTrue(nations.any { it.id == "netherlands" && it.name == "Netherlands" && it.countryCode == "NED" })
    assertTrue(nations.any { it.id == "nigeria" && it.name == "Nigeria" && it.countryCode == "NGA" })
    assertTrue(nations.any { it.id == "ghana" && it.name == "Ghana" && it.countryCode == "GHA" })
  }

  @Test
  fun `archetypes and all 35 special skills load with exact GK and outfield eligibility`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val archetypes = AssetArchetypeRepository(context.assets).getArchetypes()
    val skills = AssetSpecialSkillRepository(context.assets).getSpecialSkills()

    assertTrue(archetypes.isNotEmpty())
    for (position in Position.entries) {
      assertTrue(
        "Missing archetype for ${position.name}",
        archetypes.any { position in it.positions }
      )
    }

    assertEquals(35, skills.size)
    assertEquals(20, skills.count { Position.GK !in it.excludedPositions })
    assertEquals(31, skills.count { Position.ST !in it.excludedPositions })
  }
}
