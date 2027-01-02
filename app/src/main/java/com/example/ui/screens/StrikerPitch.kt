package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.logic.MomentGenerator
import com.example.ui.theme.PitchBall
import com.example.ui.theme.PitchDefender
import com.example.ui.theme.PitchKeeper
import com.example.ui.theme.PitchLine
import com.example.ui.theme.PitchTeammate
import com.example.ui.theme.PitchTurf
import com.example.ui.theme.TealPrimary

data class PitchDot(val x: Float, val y: Float)

data class PitchLayout(
  val sceneKey: String,
  val you: PitchDot,
  val keeper: PitchDot,
  val ball: PitchDot,
  val teammates: List<PitchDot> = emptyList(),
  val defenders: List<PitchDot> = emptyList(),
)

/**
 * Static Canvas pitch layouts for all 20 striker scenes in [MomentGenerator]
 * plus closest-scene mappings for legacy striker moments in moments.json.
 */
object StrikerPitchLayouts {
  val SCENE_LAYOUTS: Map<String, PitchLayout> =
    listOf(
      PitchLayout(
        sceneKey = "backpost",
        you = PitchDot(0.70f, 0.24f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.35f, 0.16f),
        teammates = listOf(PitchDot(0.24f, 0.30f)),
        defenders = listOf(PitchDot(0.49f, 0.25f), PitchDot(0.61f, 0.24f)),
      ),
      PitchLayout(
        sceneKey = "nearpost",
        you = PitchDot(0.46f, 0.24f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.29f, 0.24f),
        teammates = listOf(PitchDot(0.18f, 0.28f), PitchDot(0.63f, 0.29f)),
        defenders = listOf(PitchDot(0.59f, 0.21f), PitchDot(0.52f, 0.27f)),
      ),
      PitchLayout(
        sceneKey = "rebound",
        you = PitchDot(0.57f, 0.23f),
        keeper = PitchDot(0.49f, 0.17f),
        ball = PitchDot(0.51f, 0.21f),
        teammates = listOf(PitchDot(0.39f, 0.35f)),
        defenders = listOf(PitchDot(0.44f, 0.23f), PitchDot(0.64f, 0.26f)),
      ),
      PitchLayout(
        sceneKey = "oneonone",
        you = PitchDot(0.49f, 0.37f),
        keeper = PitchDot(0.49f, 0.17f),
        ball = PitchDot(0.49f, 0.31f),
        teammates = listOf(PitchDot(0.71f, 0.50f)),
        defenders = listOf(PitchDot(0.38f, 0.52f), PitchDot(0.59f, 0.55f)),
      ),
      PitchLayout(
        sceneKey = "edge",
        you = PitchDot(0.49f, 0.56f),
        keeper = PitchDot(0.50f, 0.13f),
        ball = PitchDot(0.52f, 0.51f),
        teammates = listOf(PitchDot(0.74f, 0.42f)),
        defenders = listOf(PitchDot(0.39f, 0.43f), PitchDot(0.58f, 0.44f)),
      ),
      PitchLayout(
        sceneKey = "angle",
        you = PitchDot(0.26f, 0.22f),
        keeper = PitchDot(0.46f, 0.14f),
        ball = PitchDot(0.30f, 0.19f),
        teammates = listOf(PitchDot(0.51f, 0.35f)),
        defenders = listOf(PitchDot(0.35f, 0.26f), PitchDot(0.49f, 0.22f)),
      ),
      PitchLayout(
        sceneKey = "loose",
        you = PitchDot(0.49f, 0.31f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.48f, 0.25f),
        teammates = listOf(PitchDot(0.34f, 0.28f), PitchDot(0.65f, 0.34f)),
        defenders = listOf(PitchDot(0.44f, 0.24f), PitchDot(0.56f, 0.24f), PitchDot(0.42f, 0.34f)),
      ),
      PitchLayout(
        sceneKey = "offline",
        you = PitchDot(0.50f, 0.78f),
        keeper = PitchDot(0.49f, 0.43f),
        ball = PitchDot(0.53f, 0.73f),
        teammates = listOf(PitchDot(0.72f, 0.64f)),
        defenders = listOf(PitchDot(0.37f, 0.61f), PitchDot(0.61f, 0.59f)),
      ),
      PitchLayout(
        sceneKey = "penalty",
        you = PitchDot(0.49f, 0.44f),
        keeper = PitchDot(0.50f, 0.13f),
        ball = PitchDot(0.50f, 0.37f),
        teammates = listOf(PitchDot(0.23f, 0.57f), PitchDot(0.75f, 0.57f)),
        defenders = listOf(PitchDot(0.34f, 0.57f), PitchDot(0.64f, 0.57f)),
      ),
      PitchLayout(
        sceneKey = "freekick",
        you = PitchDot(0.44f, 0.63f),
        keeper = PitchDot(0.54f, 0.15f),
        ball = PitchDot(0.46f, 0.57f),
        teammates = listOf(PitchDot(0.58f, 0.64f)),
        defenders = listOf(
          PitchDot(0.43f, 0.45f),
          PitchDot(0.47f, 0.45f),
          PitchDot(0.51f, 0.45f),
          PitchDot(0.55f, 0.45f),
          PitchDot(0.59f, 0.45f),
        ),
      ),
      PitchLayout(
        sceneKey = "corner",
        you = PitchDot(0.49f, 0.34f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.05f, 0.10f),
        teammates = listOf(PitchDot(0.37f, 0.38f), PitchDot(0.53f, 0.30f), PitchDot(0.62f, 0.25f)),
        defenders = listOf(
          PitchDot(0.42f, 0.22f),
          PitchDot(0.45f, 0.28f),
          PitchDot(0.55f, 0.22f),
          PitchDot(0.60f, 0.21f),
        ),
      ),
      PitchLayout(
        sceneKey = "backtogoal",
        you = PitchDot(0.49f, 0.53f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.49f, 0.59f),
        teammates = listOf(PitchDot(0.49f, 0.79f), PitchDot(0.74f, 0.43f)),
        defenders = listOf(PitchDot(0.49f, 0.46f), PitchDot(0.64f, 0.38f)),
      ),
      PitchLayout(
        sceneKey = "longball",
        you = PitchDot(0.49f, 0.57f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.35f, 0.72f),
        teammates = listOf(PitchDot(0.69f, 0.46f)),
        defenders = listOf(PitchDot(0.59f, 0.38f), PitchDot(0.51f, 0.47f)),
      ),
      PitchLayout(
        sceneKey = "dropdeep",
        you = PitchDot(0.49f, 0.76f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.53f, 0.73f),
        teammates = listOf(PitchDot(0.16f, 0.55f), PitchDot(0.82f, 0.55f), PitchDot(0.49f, 0.90f)),
        defenders = listOf(PitchDot(0.39f, 0.43f), PitchDot(0.62f, 0.56f), PitchDot(0.48f, 0.62f)),
      ),
      PitchLayout(
        sceneKey = "channel",
        you = PitchDot(0.80f, 0.40f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.84f, 0.34f),
        teammates = listOf(PitchDot(0.52f, 0.36f)),
        defenders = listOf(PitchDot(0.53f, 0.24f), PitchDot(0.69f, 0.41f)),
      ),
      PitchLayout(
        sceneKey = "counter",
        you = PitchDot(0.49f, 0.82f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.49f, 0.75f),
        teammates = listOf(PitchDot(0.20f, 0.64f), PitchDot(0.76f, 0.60f)),
        defenders = listOf(PitchDot(0.41f, 0.50f), PitchDot(0.60f, 0.52f)),
      ),
      PitchLayout(
        sceneKey = "lastman",
        you = PitchDot(0.49f, 0.69f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.49f, 0.62f),
        teammates = listOf(PitchDot(0.72f, 0.84f)),
        defenders = listOf(PitchDot(0.49f, 0.50f)),
      ),
      PitchLayout(
        sceneKey = "keepertouch",
        you = PitchDot(0.49f, 0.41f),
        keeper = PitchDot(0.50f, 0.24f),
        ball = PitchDot(0.49f, 0.31f),
        teammates = listOf(PitchDot(0.69f, 0.52f)),
        defenders = listOf(PitchDot(0.27f, 0.36f), PitchDot(0.71f, 0.34f)),
      ),
      PitchLayout(
        sceneKey = "backpass",
        you = PitchDot(0.49f, 0.54f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.46f, 0.36f),
        teammates = listOf(PitchDot(0.67f, 0.64f)),
        defenders = listOf(PitchDot(0.37f, 0.29f), PitchDot(0.65f, 0.27f)),
      ),
      PitchLayout(
        sceneKey = "throughball",
        you = PitchDot(0.56f, 0.60f),
        keeper = PitchDot(0.50f, 0.14f),
        ball = PitchDot(0.51f, 0.66f),
        teammates = listOf(PitchDot(0.50f, 0.84f)),
        defenders = listOf(PitchDot(0.39f, 0.51f), PitchDot(0.50f, 0.48f)),
      ),
    ).associateBy { it.sceneKey }

  /** Closest scene mappings for legacy striker moments in moments.json that carry no scene key. */
  val LEGACY_MOMENT_TO_SCENE: Map<String, String> =
    mapOf(
      "att_s_1" to "backtogoal",
      "att_s_2" to "longball",
      "att_s_3" to "backpass",
      "att_s_4" to "backpost",
      "att_s_5" to "lastman",
      "att_s_6" to "throughball",
      "att_b_1" to "oneonone",
      "att_b_2" to "penalty",
      "att_b_3" to "backpost",
      "att_b_4" to "offline",
    )

  fun sceneForMoment(momentId: String): String? =
    MomentGenerator.sceneOf(momentId) ?: LEGACY_MOMENT_TO_SCENE[momentId]

  fun layoutFor(momentId: String): PitchLayout? =
    sceneForMoment(momentId)?.let { SCENE_LAYOUTS[it] }
}

/**
 * Pure Compose Canvas drawing of the attacking penalty area for striker choices.
 * Dots are kept completely static (no animation).
 */
@Composable
fun StrikerPitchView(
  layout: PitchLayout,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      modifier
        .fillMaxWidth()
        .aspectRatio(1.12f)
        .background(PitchTurf)
        .testTag("match_striker_pitch"),
  ) {
    val w = size.width
    val h = size.height
    val lineWidth = 2.dp.toPx()
    val stroke = Stroke(width = lineWidth)

    val goalLineY = h * 0.08f
    val padX = w * 0.04f

    // Goal line
    drawLine(
      color = PitchLine,
      start = Offset(padX, goalLineY),
      end = Offset(w - padX, goalLineY),
      strokeWidth = lineWidth,
    )

    // Goal frame above goal line
    val goalW = w * 0.16f
    val goalH = h * 0.04f
    drawRect(
      color = PitchLine,
      topLeft = Offset((w - goalW) / 2f, goalLineY - goalH),
      size = Size(goalW, goalH),
      style = stroke,
    )

    // 18-yard penalty box
    val boxW = w * 0.56f
    val boxH = h * 0.42f
    val boxLeft = (w - boxW) / 2f
    drawRect(
      color = PitchLine,
      topLeft = Offset(boxLeft, goalLineY),
      size = Size(boxW, boxH),
      style = stroke,
    )

    // 6-yard goal box
    val sixW = w * 0.28f
    val sixH = h * 0.14f
    drawRect(
      color = PitchLine,
      topLeft = Offset((w - sixW) / 2f, goalLineY),
      size = Size(sixW, sixH),
      style = stroke,
    )

    // Penalty arc (D)
    val arcW = w * 0.20f
    val arcH = h * 0.14f
    drawArc(
      color = PitchLine,
      startAngle = 0f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset((w - arcW) / 2f, goalLineY + boxH - arcH / 2f),
      size = Size(arcW, arcH),
      style = stroke,
    )

    // Static dots: teammates (blue), defenders (red), keeper (yellow), ball (white), you (teal + white ring)
    val playerRadius = (w * 0.024f).coerceIn(5.dp.toPx(), 10.dp.toPx())
    val youRadius = playerRadius * 1.38f
    val ballRadius = playerRadius * 0.52f

    layout.teammates.forEach { dot ->
      drawCircle(color = PitchTeammate, radius = playerRadius, center = Offset(w * dot.x, h * dot.y))
    }
    layout.defenders.forEach { dot ->
      drawCircle(color = PitchDefender, radius = playerRadius, center = Offset(w * dot.x, h * dot.y))
    }
    drawCircle(
      color = PitchKeeper,
      radius = playerRadius * 1.08f,
      center = Offset(w * layout.keeper.x, h * layout.keeper.y),
    )
    drawCircle(
      color = PitchBall,
      radius = ballRadius,
      center = Offset(w * layout.ball.x, h * layout.ball.y),
    )
    val youCenter = Offset(w * layout.you.x, h * layout.you.y)
    drawCircle(color = TealPrimary, radius = youRadius, center = youCenter)
    drawCircle(color = PitchBall, radius = youRadius, center = youCenter, style = Stroke(width = 2.dp.toPx()))
  }
}
