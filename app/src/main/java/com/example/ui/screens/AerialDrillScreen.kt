package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.example.ui.theme.EnergyYellow
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

@Composable
fun AerialDrillScreen(
  level: Int,
  attributes: PlayerAttributes,
  highestUnlockedLevel: Int,
  onFinished: (hits: Int, total: Int) -> Unit,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val spec = remember(level) { ExtraStrikerDrillSpecs.aerialSpecFor(level) }
  val tolerance = remember(level, attributes) { ExtraStrikerDrillSpecs.aerialTolerance(level, attributes) }
  var seed by remember { mutableLongStateOf(System.nanoTime()) }
  var phase by remember { mutableStateOf(SimpleDrillPhase.READY) }
  var crossIndex by remember { mutableIntStateOf(0) }
  var hits by remember { mutableIntStateOf(0) }
  var crossElapsedMs by remember { mutableLongStateOf(0L) }
  var holding by remember { mutableStateOf(false) }
  var barFill by remember { mutableFloatStateOf(0f) }
  var crossFromRight by remember { mutableStateOf(false) }
  var windStrength by remember { mutableFloatStateOf(0f) }
  var awaitingNext by remember { mutableStateOf(false) }
  var feedbackText by remember { mutableStateOf<String?>(null) }
  var feedbackColor by remember { mutableStateOf(EnergyGreen) }

  val density = LocalDensity.current
  val holdLabelPx = with(density) { 15.sp.toPx() }
  val smallLabelPx = with(density) { 12.sp.toPx() }
  val holdTextPaint = remember(holdLabelPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      isFakeBoldText = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = holdLabelPx
      color = Color(0xFF062422).toArgb()
    }
  }
  val cueTextPaint = remember(smallLabelPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = smallLabelPx
      color = TextSecondary.toArgb()
    }
  }

  fun setupCross(idx: Int) {
    val rng = Random(seed xor (idx * 919L))
    crossFromRight = spec.bothSides && rng.nextBoolean()
    windStrength =
      if (spec.windBendsBall) {
        val mag = if (spec.curlingLateCross) rng.nextDouble(0.14, 0.24) else rng.nextDouble(0.08, 0.16)
        (if (rng.nextBoolean()) 1f else -1f) * mag.toFloat()
      } else {
        0f
      }
    crossElapsedMs = 0L
    barFill = 0f
    holding = false
    awaitingNext = false
    feedbackText = null
  }

  fun startRun() {
    seed += 1L
    crossIndex = 0
    hits = 0
    setupCross(0)
    phase = SimpleDrillPhase.PLAYING
  }

  fun resolveRelease() {
    if (phase != SimpleDrillPhase.PLAYING || awaitingNext) return
    holding = false
    awaitingNext = true
    val ballT = (crossElapsedMs.toFloat() / spec.flightDurationMs.toFloat()).coerceIn(0f, 1.5f)
    val barErr = abs(barFill - spec.targetLineFraction)
    val timingErr = abs(ballT - 0.86f)
    val barOk = barErr <= tolerance
    val timingOk = timingErr <= (if (spec.curlingLateCross) 0.16f else 0.22f)
    when {
      barOk && timingOk -> {
        hits += 1
        feedbackText = "HEADER ON TARGET!"
        feedbackColor = EnergyGreen
      }
      !barOk && barFill < spec.targetLineFraction -> {
        feedbackText = "TOO LOW"
        feedbackColor = RoseError
      }
      !barOk -> {
        feedbackText = "OVER-JUMPED"
        feedbackColor = RoseError
      }
      ballT < 0.86f -> {
        feedbackText = "TOO EARLY"
        feedbackColor = RoseError
      }
      else -> {
        feedbackText = "TOO LATE"
        feedbackColor = RoseError
      }
    }
  }

  LaunchedEffect(phase, crossIndex, awaitingNext) {
    if (phase != SimpleDrillPhase.PLAYING || awaitingNext) return@LaunchedEffect
    var lastFrame = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtMs = ((now - lastFrame) / 1_000_000L).coerceIn(0L, 64L)
      lastFrame = now
      crossElapsedMs += dtMs

      if (holding) {
        val fillSpeed = 1.0f / (spec.flightDurationMs * 0.88f)
        barFill = (barFill + dtMs * fillSpeed).coerceAtMost(1.0f)
      }

      if (crossElapsedMs >= spec.flightDurationMs + 220L) {
        awaitingNext = true
        feedbackText = "MISSED CROSS"
        feedbackColor = RoseError
        break
      }
    }
  }

  LaunchedEffect(awaitingNext) {
    if (!awaitingNext || phase != SimpleDrillPhase.PLAYING) return@LaunchedEffect
    delay(480L)
    if (crossIndex + 1 < spec.totalCrosses) {
      crossIndex += 1
      setupCross(crossIndex)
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
        rightText = "${(crossIndex + if (awaitingNext) 1 else 0).coerceAtMost(spec.totalCrosses)} / ${spec.totalCrosses}",
        showSkip = phase != SimpleDrillPhase.FINISHED,
        onSkip = onSkip,
        onBack = onBack,
        tagPrefix = "aerial",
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
            drillName = "Aerial",
            level = level,
            description = "Hold to load your jump and release as the ball arrives. Stop the bar at the yellow line. 8 crosses.",
            speedLabel = spec.speedLabel,
            twistSummary = spec.twistSummary,
            gainMultiplier = spec.gainMultiplier,
            onStart = ::startRun,
            onSkip = onSkip,
            tagPrefix = "aerial",
            extraTip = if (spec.windBendsBall) "Watch the wind arrow bending the cross." else null,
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
                  .pointerInput(phase, crossIndex, awaitingNext) {
                    detectTapGestures(
                      onPress = {
                        if (!awaitingNext) {
                          holding = true
                          tryAwaitRelease()
                          if (holding) resolveRelease()
                        }
                      },
                    )
                  }
                  .testTag("aerial_canvas"),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                  color = NavySurface,
                  size = size,
                  cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )

                // Cross curve (dashed)
                val startX = if (crossFromRight) w * 0.84f else w * 0.14f
                val startY = h * 0.44f
                val endX = w * 0.50f
                val endY = h * 0.36f
                val ctrlX = w * 0.50f + windStrength * w * 0.65f
                val ctrlY = h * 0.06f

                val arcPath = Path().apply {
                  moveTo(startX, startY)
                  quadraticTo(ctrlX, ctrlY, endX, endY)
                }
                drawPath(
                  path = arcPath,
                  color = TextSecondary,
                  style =
                    Stroke(
                      width = 2.dp.toPx(),
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                    ),
                )

                // Ball position along quadratic bezier
                val rawT = (crossElapsedMs.toFloat() / spec.flightDurationMs.toFloat()).coerceIn(0f, 1.0f)
                val t = if (spec.curlingLateCross) rawT * rawT * (3f - 2f * rawT) else rawT
                val inv = 1f - t
                val ballX = inv * inv * startX + 2f * inv * t * ctrlX + t * t * endX
                val ballY = inv * inv * startY + 2f * inv * t * ctrlY + t * t * endY

                // Defender jumps first (levels 11+)
                if (spec.defenderJumpsFirst) {
                  val defJump = sin((rawT * Math.PI).coerceIn(0.0, Math.PI)).toFloat() * h * 0.08f
                  val defX = endX + (if (crossFromRight) -w * 0.10f else w * 0.10f)
                  val defY = h * 0.44f - defJump
                  drawCircle(color = RoseError, radius = 14.dp.toPx(), center = Offset(defX, defY))
                  drawContext.canvas.nativeCanvas.drawText("def", defX, defY + 26.dp.toPx(), cueTextPaint)
                }

                // Wind label (levels 16+)
                if (spec.windBendsBall) {
                  val arrow = if (windStrength > 0f) "wind →" else "← wind"
                  drawContext.canvas.nativeCanvas.drawText(arrow, w * 0.50f, h * 0.08f, cueTextPaint)
                }

                // Ball
                drawCircle(color = Color.White, radius = 16.dp.toPx(), center = Offset(ballX, ballY))

                // Vertical jump bar on right with yellow line
                val barW = 16.dp.toPx()
                val barH = h * 0.34f
                val barLeft = w * 0.80f
                val barTop = h * 0.40f
                drawRoundRect(
                  color = Color(0xFF0A1422),
                  topLeft = Offset(barLeft, barTop),
                  size = Size(barW, barH),
                  cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                val fillH = barH * barFill.coerceIn(0f, 1f)
                drawRoundRect(
                  color = EnergyGreen,
                  topLeft = Offset(barLeft, barTop + barH - fillH),
                  size = Size(barW, fillH),
                  cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                val targetY = barTop + barH * (1f - spec.targetLineFraction)
                drawLine(
                  color = EnergyYellow,
                  start = Offset(barLeft - 6.dp.toPx(), targetY),
                  end = Offset(barLeft + barW + 6.dp.toPx(), targetY),
                  strokeWidth = 4.dp.toPx(),
                )

                // Centered HOLD button ring
                val btnCenter = Offset(w * 0.46f, h * 0.68f)
                val outerR = 54.dp.toPx()
                val innerR = if (holding) 44.dp.toPx() else 38.dp.toPx()
                drawCircle(
                  color = EnergyGreen,
                  radius = outerR,
                  center = btnCenter,
                  style = Stroke(width = 4.dp.toPx()),
                )
                drawCircle(color = EnergyGreen, radius = innerR, center = btnCenter)
                drawContext.canvas.nativeCanvas.drawText(
                  "HOLD",
                  btnCenter.x,
                  btnCenter.y + holdLabelPx * 0.35f,
                  holdTextPaint,
                )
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
              text = "Hits: $hits · Press & hold anywhere, release at the yellow line.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(6.dp),
            )
          }

        SimpleDrillPhase.FINISHED ->
          StrikerDrillResultCard(
            drillName = "Aerial",
            level = level,
            hits = hits,
            total = spec.totalCrosses,
            detailLine = "$hits / ${spec.totalCrosses} headers",
            highestUnlockedLevel = highestUnlockedLevel,
            onReplay = ::startRun,
            onDone = { onFinished(hits, spec.totalCrosses) },
            tagPrefix = "aerial",
          )
      }
    }
  }
}
