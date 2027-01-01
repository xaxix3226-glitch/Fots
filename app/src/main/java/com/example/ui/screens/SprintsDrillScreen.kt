package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.ceil

@Composable
fun SprintsDrillScreen(
  level: Int,
  attributes: PlayerAttributes,
  highestUnlockedLevel: Int,
  onFinished: (hits: Int, total: Int) -> Unit,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val spec = remember(level) { ExtraStrikerDrillSpecs.sprintsSpecFor(level) }
  val rhythmTolMs = remember(level, attributes) {
    ExtraStrikerDrillSpecs.sprintsRhythmToleranceMs(level, attributes)
  }
  var phase by remember { mutableStateOf(SimpleDrillPhase.READY) }
  var raceStarted by remember { mutableStateOf(false) }
  var signalElapsedMs by remember { mutableLongStateOf(0L) }
  var startSignalDelayMs by remember { mutableLongStateOf(1600L) }
  var playerMeters by remember { mutableFloatStateOf(0f) }
  var rivalMeters by remember { mutableFloatStateOf(0f) }
  var expectLeft by remember { mutableStateOf(true) }
  var lastTapMs by remember { mutableLongStateOf(0L) }
  var prevIntervalMs by remember { mutableLongStateOf(0L) }
  var raceElapsedMs by remember { mutableLongStateOf(0L) }
  var stumbles by remember { mutableIntStateOf(0) }
  var feedbackText by remember { mutableStateOf<String?>(null) }
  var feedbackColor by remember { mutableStateOf(EnergyGreen) }
  var resultPct by remember { mutableIntStateOf(0) }
  var resultDetail by remember { mutableStateOf("") }

  val density = LocalDensity.current
  val rivalLabelPx = with(density) { 12.sp.toPx() }
  val rivalPaint = remember(rivalLabelPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = rivalLabelPx
      color = EnergyYellow.toArgb()
    }
  }

  fun startRun() {
    raceStarted = !spec.waitForStartSignal
    signalElapsedMs = 0L
    startSignalDelayMs = 1300L + (level % 5) * 180L
    playerMeters = 0f
    rivalMeters = 0f
    expectLeft = true
    lastTapMs = 0L
    prevIntervalMs = 0L
    raceElapsedMs = 0L
    stumbles = 0
    feedbackText = if (spec.waitForStartSignal) "WAIT..." else null
    feedbackColor = EnergyYellow
    resultPct = 0
    resultDetail = ""
    phase = SimpleDrillPhase.PLAYING
  }

  fun finishRace(won: Boolean) {
    if (phase != SimpleDrillPhase.PLAYING) return
    val distRatio = (playerMeters / spec.distanceMeters.toFloat()).coerceIn(0f, 1f)
    resultPct =
      when {
        won && stumbles <= 0 -> 96 // S
        won && stumbles <= spec.maxStumblesAllowed -> 86 // A
        won -> 78 // A (narrow win with extra stumbles)
        distRatio >= 0.88f -> 68 // B
        distRatio >= 0.72f -> 58 // B
        else -> (distRatio * 65f).toInt().coerceIn(10, 52) // C
      }
    val outcome = if (won) "Won" else "Rival won"
    resultDetail = "$outcome · $stumbles stumble${if (stumbles == 1) "" else "s"}"
    phase = SimpleDrillPhase.FINISHED
  }

  fun onFootTap(isLeft: Boolean) {
    if (phase != SimpleDrillPhase.PLAYING) return
    if (!raceStarted) {
      // False start before GO!
      stumbles += 1
      feedbackText = "FALSE START!"
      feedbackColor = RoseError
      raceStarted = true
      return
    }
    if (isLeft != expectLeft) {
      stumbles += 1
      feedbackText = "STUMBLE!"
      feedbackColor = RoseError
      playerMeters = (playerMeters - 1.2f).coerceAtLeast(0f)
      return
    }
    val now = raceElapsedMs
    var stride = 1.65f + (level / 25f) * 0.45f
    if (lastTapMs > 0L) {
      val interval = (now - lastTapMs).coerceAtLeast(40L)
      val rhythmShiftPhase = spec.rhythmChangesMidRace && playerMeters >= spec.distanceMeters * 0.5f
      val effectiveTol = if (rhythmShiftPhase) (rhythmTolMs * 0.85f).toLong() else rhythmTolMs
      if (prevIntervalMs > 0L && abs(interval - prevIntervalMs) > effectiveTol) {
        stumbles += 1
        stride *= 0.45f
        feedbackText = "UNEVEN!"
        feedbackColor = RoseError
      } else {
        stride *= if (rhythmShiftPhase) 1.08f else 1.0f
        feedbackText = if (rhythmShiftPhase) "FAST CADENCE!" else null
        feedbackColor = EnergyGreen
      }
      prevIntervalMs = interval
    }
    lastTapMs = now
    expectLeft = !expectLeft
    playerMeters = (playerMeters + stride).coerceAtMost(spec.distanceMeters.toFloat())
    if (playerMeters >= spec.distanceMeters.toFloat()) {
      finishRace(won = true)
    }
  }

  LaunchedEffect(phase) {
    if (phase != SimpleDrillPhase.PLAYING) return@LaunchedEffect
    var lastFrame = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtMs = ((now - lastFrame) / 1_000_000L).coerceIn(0L, 64L)
      lastFrame = now

      if (!raceStarted) {
        signalElapsedMs += dtMs
        if (signalElapsedMs >= startSignalDelayMs) {
          raceStarted = true
          feedbackText = "GO!"
          feedbackColor = EnergyGreen
        }
      } else {
        raceElapsedMs += dtMs
        rivalMeters = (rivalMeters + spec.rivalSpeedMps * (dtMs / 1000f)).coerceAtMost(spec.distanceMeters.toFloat())
        if (rivalMeters >= spec.distanceMeters.toFloat()) {
          finishRace(won = false)
          break
        }
      }
    }
  }

  val metersLeft = ceil((spec.distanceMeters - playerMeters).coerceAtLeast(0f)).toInt()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = NavyBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      StrikerDrillTopBar(
        level = level,
        rightText = "$metersLeft m",
        showSkip = phase != SimpleDrillPhase.FINISHED,
        onSkip = onSkip,
        onBack = onBack,
        tagPrefix = "sprints",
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
            drillName = "Sprints",
            level = level,
            description = "Tap left and right in turn, as fast and evenly as you can. Uneven taps make you stumble. Beat the rival.",
            speedLabel = spec.speedLabel,
            twistSummary = "${spec.distanceMeters}m · ${spec.twistSummary}",
            gainMultiplier = spec.gainMultiplier,
            onStart = ::startRun,
            onSkip = onSkip,
            tagPrefix = "sprints",
            extraTip = if (spec.waitForStartSignal) "Wait for GO! before tapping." else null,
          )

        SimpleDrillPhase.PLAYING ->
          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            // Race progress bar + rival dot (PDF Page 7)
            Canvas(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .widthIn(max = 520.dp)
                  .height(140.dp)
                  .testTag("sprints_track_canvas"),
            ) {
              val w = size.width
              val trackY = 42.dp.toPx()
              val trackH = 18.dp.toPx()
              drawRoundRect(
                color = NavySurface,
                topLeft = Offset(0f, trackY),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
              )
              val playerFrac = (playerMeters / spec.distanceMeters.toFloat()).coerceIn(0f, 1f)
              drawRoundRect(
                color = EnergyGreen,
                topLeft = Offset(0f, trackY),
                size = Size(w * playerFrac, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
              )
              val rivalFrac = (rivalMeters / spec.distanceMeters.toFloat()).coerceIn(0f, 1f)
              val rivalX = (w * rivalFrac).coerceIn(10.dp.toPx(), w - 10.dp.toPx())
              val rivalY = trackY + trackH + 26.dp.toPx()
              drawCircle(color = EnergyYellow, radius = 10.dp.toPx(), center = Offset(rivalX, rivalY))
              drawContext.canvas.nativeCanvas.drawText(
                "rival",
                rivalX,
                rivalY + 24.dp.toPx(),
                rivalPaint,
              )
            }

            feedbackText?.let { msg ->
              Text(
                text = msg,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = feedbackColor,
                textAlign = TextAlign.Center,
              )
            } ?: Spacer(modifier = Modifier.height(32.dp))

            // Alternating L and R circular tap buttons
            Row(
              modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp).padding(bottom = 24.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SprintFootButton(
                label = "L",
                active = expectLeft && raceStarted,
                onClick = { onFootTap(true) },
                testTag = "sprints_left_button",
              )
              SprintFootButton(
                label = "R",
                active = !expectLeft && raceStarted,
                onClick = { onFootTap(false) },
                testTag = "sprints_right_button",
              )
            }
          }

        SimpleDrillPhase.FINISHED ->
          StrikerDrillResultCard(
            drillName = "Sprints",
            level = level,
            hits = resultPct,
            total = 100,
            detailLine = resultDetail,
            highestUnlockedLevel = highestUnlockedLevel,
            onReplay = ::startRun,
            onDone = { onFinished(resultPct, 100) },
            tagPrefix = "sprints",
          )
      }
    }
  }
}

@Composable
private fun SprintFootButton(
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = CircleShape,
    color = if (active) EnergyGreen else Color.Transparent,
    border = androidx.compose.foundation.BorderStroke(3.dp, EnergyGreen),
    modifier =
      Modifier
        .size(124.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = if (active) Color(0xFF062422) else EnergyGreen,
      )
    }
  }
}
