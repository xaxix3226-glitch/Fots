package com.example

import com.example.domain.logic.MomentGenerator
import com.example.domain.model.MomentGroup
import com.example.ui.screens.StrikerPitchLayouts
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrikerPitchLayoutsTest {
  private val expectedBoardScenes =
    listOf(
      "backpost", "nearpost", "rebound", "oneonone",
      "edge", "angle", "loose", "offline",
      "penalty", "freekick", "corner", "backtogoal",
      "longball", "dropdeep", "channel", "counter",
      "lastman", "keepertouch", "backpass", "throughball",
    )

  @Test
  fun allTwentyBoardScenes_haveValidPitchLayoutsInBounds() {
    assertEquals(20, StrikerPitchLayouts.SCENE_LAYOUTS.size)
    expectedBoardScenes.forEach { scene ->
      val layout = StrikerPitchLayouts.SCENE_LAYOUTS[scene]
      assertNotNull("Missing pitch layout for scene '$scene'", layout)
      layout!!
      val allDots = listOf(layout.you, layout.keeper, layout.ball) + layout.teammates + layout.defenders
      allDots.forEach { dot ->
        assertTrue("Dot x out of range for $scene: ${dot.x}", dot.x in 0f..1f)
        assertTrue("Dot y out of range for $scene: ${dot.y}", dot.y in 0f..1f)
      }
    }
  }

  @Test
  fun everyGeneratedStrikerScene_resolvesToItsOwnPitchLayout() {
    val rng = Random(42)
    val seenScenes = mutableSetOf<String>()
    repeat(600) { idx ->
      val isBig = idx % 2 == 0
      val momentId = MomentGenerator.opening(MomentGroup.ATT, isBig, rng, emptySet())
      val scene = MomentGenerator.sceneOf(momentId)
      assertNotNull("Generated ATT moment missing scene: $momentId", scene)
      seenScenes += scene!!
      val layout = StrikerPitchLayouts.layoutFor(momentId)
      assertNotNull("No layout for generated scene '$scene'", layout)
      assertEquals(scene, layout!!.sceneKey)
    }
    assertEquals(
      "Expected all 20 striker scenes to be generated and mapped",
      expectedBoardScenes.toSet(),
      seenScenes,
    )
  }

  @Test
  fun everyLegacyStrikerMomentInMomentsJson_hasPitchLayoutMapping() {
    val file = File("src/main/assets/moments.json").takeIf { it.exists() }
      ?: File("app/src/main/assets/moments.json")
    assertTrue("moments.json not found", file.exists())
    val pattern = Regex(""""id"\s*:\s*"([^"]+)"\s*,\s*"group"\s*:\s*"([^"]+)"""")
    val matches = pattern.findAll(file.readText()).filter { it.groupValues[2] == "ATT" }.toList()
    assertEquals(10, matches.size)
    matches.forEach { m ->
      val id = m.groupValues[1]
      val layout = StrikerPitchLayouts.layoutFor(id)
      assertNotNull("Missing pitch layout mapping for legacy ATT moment '$id'", layout)
    }
  }
}
