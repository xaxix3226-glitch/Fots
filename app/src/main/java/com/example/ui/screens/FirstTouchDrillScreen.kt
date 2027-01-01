package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.logic.ExtraStrikerDrillSpecs
import com.example.domain.model.PlayerAttributes
import com.example.ui.theme.EnergyGreen
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private enum class FirstTouchStep {
  INCOMING,
  FLICK,
}

@Composable
fun FirstTouchDrillScreen(
  level: Int,
  attributes: PlayerAttributes,
  highestUnlockedLevel: Int,
  onFinished: (hits: Int, total: Int) -> Unit,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val spec = remember(level) { ExtraStrikerDrillSpecs.firstTouchSpecFor(level) }
  val tolerance = remember(level, attributes) { ExtraStrikerDrillSpecs.firstTouchTolerance(level, attributes) }
  var seed by remember { mutableLongStateOf(System.nanoTime()) }
  var phase by remember { mutableStateOf(SimpleDrillPhase.READY) }
  var step by remember { mutableStateOf(FirstTouchStep.INCOMING) }
  var ballIndex by remember { mutableIntStateOf(0) }
  var hits by remember { mutableIntStateOf(0) }
  var stepElapsedMs by remember { mutableLongStateOf(0L) }
  var passFromLeft by remember { mutableStateOf(true) }
  var tapsOnBall by remember { mutableIntStateOf(0) }
  var def1Angle by remember { mutableFloatStateOf(2.4f) }
  var def2Angle by remember { mutableFloatStateOf(-0.6f) }
  var dragVector by remember { mutableStateOf(Offset.Zero) }
  var awaitingNext by remember { mutableStateOf(false) }
  var feedbackText by remember { mutableStateOf<String?>(null) }
  var feedbackColor by remember { mutableStateOf(EnergyGreen) }

  val density = LocalDensity.current
  val labelPx = with(density) { 12.sp.toPx() }
  val defLabelPaint = remember(labelPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = labelPx
      color = RoseError.toArgb()
    }
  }
  val flickLabelPaint = remember(labelPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = labelPx
      color = EnergyGreen.toArgb()
    }
  }

  fun setupBall(idx: Int) {
    val rng = Random(seed xor (idx * 1301L))
    passFromLeft = rng.nextBoolean()
    def1Angle = if (passFromLeft) 2.35f else 0.78f
    def2Angle = if (passFromLeft) -0.45f else 3.55f
    tapsOnBall = 0
    dragVector = Offset.Zero
    stepElapsedMs = 0L
    step = FirstTouchStep.INCOMING
    awaitingNext = false
    feedbackText = null
  }

  fun startRun() {
    seed += 1L
    ballIndex = 0
    hits = 0
    setupBall(0)
    phase = SimpleDrillPhase.PLAYING
  }

  fun openSpaceDirection(): Offset {
    // Choose a direction pointing away from active defenders
    if (spec.defenderCount == 0) return Offset(0.86f, 0.45f)
    val d1 = Offset(cos(def1Angle), sin(def1Angle))
    val away1 = Offset(-d1.x, -d1.y)
    if (spec.defenderCount == 1) {
      val len = hypot(away1.x, away1.y).coerceAtLeast(0.01f)
      return Offset(away1.x / len, away1.y / len)
    }
    val d2 = Offset(cos(def2Angle), sin(def2Angle))
    val sum = Offset(-(d1.x + d2.x), -(d1.y + d2.y))
    val len = hypot(sum.x, sum.y).coerceAtLeast(0.01f)
    return Offset(sum.x / len, sum.y / len)
  }

  fun resolveFlick(vec: Offset) {
    if (phase != SimpleDrillPhase.PLAYING || step != FirstTouchStep.FLICK || awaitingNext) return
    awaitingNext = true
    val len = hypot(vec.x, vec.y)
    if (len < 24f) {
      feedbackText = "FLICK STRONGER"
      feedbackColor = RoseError
      return
    }
    if (spec.defenderCount == 0) {
      hits += 1
      feedbackText = "CLEAN TOUCH!"
      feedbackColor = EnergyGreen
      return
    }
    val dir = Offset(vec.x / len, vec.y / len)
    val d1 = Offset(cos(def1Angle), sin(def1Angle))
    val dot1 = dir.x * d1.x + dir.y * d1.y
    val dot2 =
      if (spec.defenderCount >= 2) {
        val d2 = Offset(cos(def2Angle), sin(def2Angle))
        dir.x * d2.x + dir.y * d2.y
      } else {
        -1f
      }
    if (dot1 > 0.45f || dot2 > 0.45f) {
      feedbackText = "INTO DEFENDER!"
      feedbackColor = RoseError
    } else {
      hits += 1
      feedbackText = "INTO SPACE!"
      feedbackColor = EnergyGreen
    }
  }

  LaunchedEffect(phase, ballIndex, step, awaitingNext) {
    if (phase != SimpleDrillPhase.PLAYING || awaitingNext) return@LaunchedEffect
    var lastFrame = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtMs = ((now - lastFrame) / 1_000_000L).coerceIn(0L, 64L)
      lastFrame = now
      stepElapsedMs += dtMs

      if (step == FirstTouchStep.INCOMING && stepElapsedMs > spec.passDurationMs + 280L) {
        awaitingNext = true
        feedbackText = "MISSED PASS"
        feedbackColor = RoseError
        break
      }
      if (step == FirstTouchStep.FLICK && stepElapsedMs > spec.flickWindowMs) {
        awaitingNext = true
        feedbackText = "TOO SLOW"
        feedbackColor = RoseError
        break
      }
    }
  }

  LaunchedEffect(awaitingNext) {
    if (!awaitingNext || phase != SimpleDrillPhase.PLAYING) return@LaunchedEffect
    delay(460L)
    if (ballIndex + 1 < spec.totalBalls) {
      ballIndex += 1
      setupBall(ballIndex)
    } else {
      phase = SimpleDrillPhase.FINISHED
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = NavyBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      StrikerDrillTopBar(
        level = level,
        rightText = "${(ballIndex + if (awaitingNext) 1 else 0).coerceAtMost(spec.totalBalls)} / ${spec.totalBalls}",
        showSkip = phase != SimpleDrillPhase.FINISHED,
        onSkip = onSkip,
        onBack = onBack,
        tagPrefix = "first_touch",
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      when (phase) {
        SimpleDrillPhase.READY ->
          StrikerDrillReadyCard(
            drillName = "First touch",
            level = level,
            description = "Tap as the ball reaches your ring, then flick toward open space away from the red defender. 10 balls.",
            speedLabel = spec.speedLabel,
            twistSummary = spec.twistSummary,
            gainMultiplier = spec.gainMultiplier,
            onStart = ::startRun,
            onSkip = onSkip,
            tagPrefix = "first_touch",
            extraTip = if (spec.bouncingTwoTap) "Bouncing balls need two quick taps to settle!" else null,
          )

        SimpleDrillPhase.PLAYING ->
          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .widthIn(max = 520.dp)
                  .pointerInput(phase, ballIndex, step, awaitingNext) {
                    detectTapGestures {
                      if (awaitingNext || step != FirstTouchStep.INCOMING) return@detectTapGestures
                      val frac = (stepElapsedMs.toFloat() / spec.passDurationMs.toFloat()).coerceIn(0f, 1.4f)
                      if (abs(frac - 1.0f) <= tolerance) {
                        tapsOnBall += 1
                        val needed = if (spec.bouncingTwoTap) 2 else 1
                        if (tapsOnBall >= needed) {
                          step = FirstTouchStep.FLICK
                          stepElapsedMs = 0L
                          feedbackText = "FLICK!"
                          feedbackColor = EnergyGreen
                        } else {
                          feedbackText = "TAP AGAIN!"
                          feedbackColor = EnergyGreen
                        }
                      } else {
                        awaitingNext = true
                        feedbackText = if (frac < 1.0f) "TOO EARLY" else "TOO LATE"
                        feedbackColor = RoseError
                      }
                    }
                  }
                  .pointerInput(phase, ballIndex, step, awaitingNext) {
                    detectDragGestures(
                      onDrag = { _, dragAmount ->
                        if (step == FirstTouchStep.FLICK && !awaitingNext) {
                          dragVector += dragAmount
                        }
                      },
                      onDragEnd = {
                        if (step == FirstTouchStep.FLICK && !awaitingNext) {
                          resolveFlick(dragVector)
                        }
                      },
                    )
                  }
                  .testTag("first_touch_canvas"),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                  color = NavySurface,
                  size = size,
                  cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )

                val center = Offset(w * 0.50f, h * 0.50f)
                val start = Offset(if (passFromLeft) w * 0.14f else w * 0.86f, h * 0.14f)
                val ringR = 54.dp.toPx()

                // Dashed incoming pass line
                drawLine(
                  color = TextSecondary,
                  start = start,
                  end = center,
                  strokeWidth = 2.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                )

                // Player target ring
                drawCircle(
                  color = Color.White,
                  radius = ringR,
                  center = center,
                  style = Stroke(width = 3.dp.toPx()),
                )
                drawCircle(
                  color = EnergyGreen,
                  radius = 28.dp.toPx(),
                  center = center,
                )

                // Red defenders
                val closeFraction =
                  if (spec.defendersClosing) {
                    val elapsedFrac =
                      if (step == FirstTouchStep.FLICK) (stepElapsedMs.toFloat() / spec.flickWindowMs.toFloat()) else 0.25f
                    (1f - elapsedFrac * 0.35f).coerceIn(0.55f, 1f)
                  } else {
                    1f
                  }
                val defRadius = 22.dp.toPx()
                if (spec.defenderCount >= 1) {
                  val dDist = w * 0.36f * closeFraction
                  val d1 = Offset(center.x + cos(def1Angle) * dDist, center.y + sin(def1Angle) * dDist)
                  drawCircle(color = RoseError, radius = defRadius, center = d1)
                  drawContext.canvas.nativeCanvas.drawText("defender", d1.x, d1.y + defRadius + 16.dp.toPx(), defLabelPaint)
                }
                if (spec.defenderCount >= 2) {
                  val dDist = w * 0.38f * closeFraction
                  val d2 = Offset(center.x + cos(def2Angle) * dDist, center.y + sin(def2Angle) * dDist)
                  drawCircle(color = RoseError, radius = defRadius, center = d2)
                  drawContext.canvas.nativeCanvas.drawText("defender", d2.x, d2.y + defRadius + 16.dp.toPx(), defLabelPaint)
                }

                // Incoming white ball or green flick arrow
                if (step == FirstTouchStep.INCOMING) {
                  val frac = (stepElapsedMs.toFloat() / spec.passDurationMs.toFloat()).coerceIn(0f, 1.2f)
                  val bounceOffset = if (spec.bouncingTwoTap) abs(sin(frac * Math.PI * 3.0)).toFloat() * 14.dp.toPx() else 0f
                  val bx = start.x + (center.x - start.x) * frac
                  val by = start.y + (center.y - start.y) * frac - bounceOffset
                  drawCircle(color = Color.White, radius = 14.dp.toPx(), center = Offset(bx, by))
                } else {
                  val hintDir = openSpaceDirection()
                  val arrowEnd =
                    if (hypot(dragVector.x, dragVector.y) > 12f) {
                      center + Offset(dragVector.x.coerceIn(-120f, 120f), dragVector.y.coerceIn(-120f, 120f))
                    } else {
                      center + Offset(hintDir.x * 92.dp.toPx(), hintDir.y * 92.dp.toPx())
                    }
                  drawLine(
                    color = EnergyGreen,
                    start = center,
                    end = arrowEnd,
                    strokeWidth = 4.dp.toPx(),
                  )
                  drawContext.canvas.nativeCanvas.drawText("flick", arrowEnd.x, arrowEnd.y + 18.dp.toPx(), flickLabelPaint)
                }
              }

              feedbackText?.let { msg ->
                Text(
                  text = msg,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = feedbackColor,
                  modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                if (step == FirstTouchStep.INCOMING) "Hits: $hits · Tap when the ball enters your ring."
                else "Hits: $hits · Drag/flick away from the red defender!",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(6.dp),
            )
          }

        SimpleDrillPhase.FINISHED ->
          StrikerDrillResultCard(
            drillName = "First touch",
            level = level,
            hits = hits,
            total = spec.totalBalls,
            detailLine = "$hits / ${spec.totalBalls} clean touches",
            highestUnlockedLevel = highestUnlockedLevel,
            onReplay = ::startRun,
            onDone = { onFinished(hits, spec.totalBalls) },
            tagPrefix = "first_touch",
          )
      }
    }
  }
}
