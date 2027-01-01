package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.DrillGrade
import com.example.domain.model.FINISHING_TOTAL_SHOTS
import com.example.domain.model.PlayerAttributes
import com.example.ui.theme.EnergyGreen
import com.example.ui.theme.EnergyYellow
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay

private enum class FinishingDrillPhase {
  READY,
  PLAYING,
  FINISHED,
}

private data class LiveTargetState(
  val spec: StrikerDrillEngine.FinishingTargetSpec,
  var resolved: Boolean = false,
)

private data class ShotFeedback(
  val text: String,
  val color: Color,
  val ballTarget: Offset? = null,
)

private const val RING_END_SCALE = 0.62f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishingDrillScreen(
  level: Int,
  attributes: PlayerAttributes,
  highestUnlockedLevel: Int,
  onFinished: (hits: Int, totalShots: Int) -> Unit,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val spec = remember(level) { StrikerDrillEngine.levelSpecFor(level) }
  var seedCounter by remember { mutableLongStateOf(System.nanoTime()) }
  var phase by remember { mutableStateOf(FinishingDrillPhase.READY) }
  var rounds by remember(level, seedCounter) {
    mutableStateOf(StrikerDrillEngine.generateFinishingRounds(level, seedCounter))
  }
  var roundIndex by remember { mutableIntStateOf(0) }
  var roundElapsedMs by remember { mutableLongStateOf(0L) }
  var shotsResolved by remember { mutableIntStateOf(0) }
  var hits by remember { mutableIntStateOf(0) }
  var feedback by remember { mutableStateOf<ShotFeedback?>(null) }
  var awaitingNextRound by remember { mutableStateOf(false) }
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  val liveTargets = remember { mutableStateListOf<LiveTargetState>() }

  val density = LocalDensity.current
  val minTouchRadiusPx = with(density) { 36.dp.toPx() }
  val labelTextSizePx = with(density) { 12.sp.toPx() }
  val keeperLabelPaint = remember(labelTextSizePx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = labelTextSizePx
      color = TextSecondary.toArgb()
    }
  }
  val weakFootLabelPaint = remember(labelTextSizePx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = labelTextSizePx
      color = EnergyYellow.toArgb()
    }
  }

  fun startRun() {
    seedCounter += 1L
    rounds = StrikerDrillEngine.generateFinishingRounds(level, seedCounter)
    roundIndex = 0
    roundElapsedMs = 0L
    shotsResolved = 0
    hits = 0
    feedback = null
    awaitingNextRound = false
    liveTargets.clear()
    phase = FinishingDrillPhase.PLAYING
  }

  // Initialize targets whenever roundIndex changes during PLAYING
  LaunchedEffect(phase, roundIndex, rounds) {
    if (phase == FinishingDrillPhase.PLAYING && roundIndex in rounds.indices) {
      liveTargets.clear()
      rounds[roundIndex].targets.forEach { t ->
        liveTargets.add(LiveTargetState(spec = t, resolved = false))
      }
      roundElapsedMs = 0L
      awaitingNextRound = false
    }
  }

  // Frame-driven animation clock for shrinking rings, sliding targets, and keeper movement
  LaunchedEffect(phase, roundIndex, awaitingNextRound) {
    if (phase != FinishingDrillPhase.PLAYING || awaitingNextRound) return@LaunchedEffect
    var lastFrame = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtMs = ((now - lastFrame) / 1_000_000L).coerceIn(0L, 64L)
      lastFrame = now
      roundElapsedMs += dtMs

      // Expire any unresolved real target whose ring finished shrinking past the late window
      for (i in liveTargets.indices) {
        val targetState = liveTargets[i]
        if (targetState.resolved) continue
        val localElapsed = roundElapsedMs - targetState.spec.startDelayMs
        if (localElapsed < 0L) continue
        val frac = localElapsed.toFloat() / targetState.spec.durationMs.toFloat()
        val ringScale = spec.ringStartScale + (RING_END_SCALE - spec.ringStartScale) * frac
        val halfWin =
          if (targetState.spec.isFake) 0f
          else StrikerDrillEngine.timingHalfWindow(level, attributes, targetState.spec.isWeakFoot)
        val expireScale =
          if (targetState.spec.isFake) RING_END_SCALE
          else (1.0f - halfWin - 0.08f).coerceAtLeast(RING_END_SCALE)
        if (ringScale <= expireScale) {
          liveTargets[i] = targetState.copy(resolved = true)
          if (!targetState.spec.isFake) {
            shotsResolved = (shotsResolved + 1).coerceAtMost(FINISHING_TOTAL_SHOTS)
            feedback = ShotFeedback("WIDE", RoseError)
          }
        }
      }

      val allDone = liveTargets.isNotEmpty() && liveTargets.all { it.resolved }
      if (allDone) {
        awaitingNextRound = true
        break
      }
    }
  }

  // Brief pause after a round ends before advancing to next round or finish screen
  LaunchedEffect(awaitingNextRound) {
    if (!awaitingNextRound || phase != FinishingDrillPhase.PLAYING) return@LaunchedEffect
    delay(420L)
    if (roundIndex + 1 < rounds.size && shotsResolved < FINISHING_TOTAL_SHOTS) {
      roundIndex += 1
      feedback = null
    } else {
      phase = FinishingDrillPhase.FINISHED
    }
  }

  // Clear feedback toast quickly if another target is still live
  LaunchedEffect(feedback) {
    if (feedback != null && !awaitingNextRound) {
      delay(450L)
      if (!awaitingNextRound) feedback = null
    }
  }

  fun computeGoalRect(size: IntSize): Triple<Float, Float, Pair<Float, Float>> {
    val w = size.width.toFloat()
    val h = size.height.toFloat()
    val goalLeft = w * 0.10f
    val goalRight = w * 0.90f
    val goalTop = h * 0.14f
    val goalBottom = h * 0.56f
    return Triple(goalLeft, goalRight - goalLeft, goalTop to (goalBottom - goalTop))
  }

  fun targetCenter(
    size: IntSize,
    t: StrikerDrillEngine.FinishingTargetSpec,
    elapsedMs: Long,
  ): Offset {
    val (goalLeft, goalW, topHeight) = computeGoalRect(size)
    val (goalTop, goalH) = topHeight
    val ax = StrikerDrillEngine.currentAnchorX(t, spec, elapsedMs)
    return Offset(
      x = goalLeft + ax * goalW,
      y = goalTop + t.anchorY * goalH,
    )
  }

  fun keeperCenter(size: IntSize, round: StrikerDrillEngine.FinishingRoundSpec?, elapsedMs: Long): Offset {
    val (goalLeft, goalW, topHeight) = computeGoalRect(size)
    val (goalTop, goalH) = topHeight
    val baseY = goalTop + goalH * 0.92f
    if (!spec.keeperCoversOne || round == null || round.keeperTargetIndex == null) {
      return Offset(goalLeft + goalW * 0.5f, baseY)
    }
    val realTargets = round.targets.filter { !it.isFake }
    val tracked = realTargets.getOrNull(round.keeperTargetIndex) ?: realTargets.firstOrNull()
    if (tracked == null) {
      return Offset(goalLeft + goalW * 0.5f, baseY)
    }
    val tCenter = targetCenter(size, tracked, elapsedMs)
    // Keeper patrols across the tracked target zone so timing the open window matters.
    val sway = sin((elapsedMs / 1000.0) * (1.2 + (level - 16).coerceAtLeast(0) * 0.18)).toFloat()
    val patrolX = (tCenter.x + sway * (goalW * 0.18f)).coerceIn(goalLeft + 32f, goalLeft + goalW - 32f)
    val patrolY = goalTop + goalH * 0.72f + (tCenter.y - (goalTop + goalH * 0.72f)) * 0.45f
    return Offset(patrolX, patrolY)
  }

  fun handlePitchTap(tap: Offset) {
    if (phase != FinishingDrillPhase.PLAYING || awaitingNextRound || canvasSize == IntSize.Zero) return
    val currentRound = rounds.getOrNull(roundIndex) ?: return
    val targetRadiusPx = canvasSize.width.toFloat() * spec.targetRadiusFraction
    val hitRadiusPx = max(targetRadiusPx * 1.55f, minTouchRadiusPx)

    // Pick closest unresolved active target within generous touch slop
    var bestIdx = -1
    var bestDist = Float.MAX_VALUE
    var bestCenter = Offset.Zero
    for (i in liveTargets.indices) {
      val ts = liveTargets[i]
      if (ts.resolved) continue
      val localElapsed = roundElapsedMs - ts.spec.startDelayMs
      if (localElapsed < 0L) continue
      val center = targetCenter(canvasSize, ts.spec, roundElapsedMs)
      val d = hypot(tap.x - center.x, tap.y - center.y)
      if (d <= hitRadiusPx && d < bestDist) {
        bestDist = d
        bestIdx = i
        bestCenter = center
      }
    }
    if (bestIdx < 0) return

    val chosen = liveTargets[bestIdx]
    liveTargets[bestIdx] = chosen.copy(resolved = true)

    if (chosen.spec.isFake) {
      // Tapping a fake red target counts as a wasted shot (miss) and resolves one remaining real target if needed.
      shotsResolved = (shotsResolved + 1).coerceAtMost(FINISHING_TOTAL_SHOTS)
      val remainingRealIdx = liveTargets.indexOfFirst { !it.resolved && !it.spec.isFake }
      if (remainingRealIdx >= 0) {
        liveTargets[remainingRealIdx] = liveTargets[remainingRealIdx].copy(resolved = true)
      }
      feedback = ShotFeedback("FAKE!", RoseError, bestCenter)
      return
    }

    val localElapsed = roundElapsedMs - chosen.spec.startDelayMs
    val frac = (localElapsed.toFloat() / chosen.spec.durationMs.toFloat()).coerceIn(0f, 1.5f)
    val ringScale = spec.ringStartScale + (RING_END_SCALE - spec.ringStartScale) * frac
    val halfWin = StrikerDrillEngine.timingHalfWindow(level, attributes, chosen.spec.isWeakFoot)

    // Check if keeper is directly covering the target
    val keeperPos = keeperCenter(canvasSize, currentRound, roundElapsedMs)
    val keeperRadius = canvasSize.width.toFloat() * 0.068f
    val blockedByKeeper =
      spec.keeperCoversOne && hypot(bestCenter.x - keeperPos.x, bestCenter.y - keeperPos.y) < (keeperRadius + targetRadiusPx * 0.55f)

    shotsResolved = (shotsResolved + 1).coerceAtMost(FINISHING_TOTAL_SHOTS)

    when {
      blockedByKeeper -> {
        feedback = ShotFeedback("SAVED", RoseError, bestCenter)
      }
      abs(ringScale - 1.0f) <= halfWin -> {
        hits += 1
        feedback =
          ShotFeedback(
            text = if (chosen.spec.isWeakFoot) "WEAK FOOT GOAL!" else "GOAL!",
            color = if (chosen.spec.isWeakFoot) EnergyYellow else EnergyGreen,
            ballTarget = bestCenter,
          )
      }
      ringScale > 1.0f -> {
        feedback = ShotFeedback("SAVED (EARLY)", RoseError, bestCenter)
      }
      else -> {
        feedback = ShotFeedback("WIDE (LATE)", RoseError, bestCenter)
      }
    }

    // If all real targets are resolved, mark remaining fake targets done so round closes cleanly.
    if (liveTargets.none { !it.resolved && !it.spec.isFake }) {
      for (i in liveTargets.indices) {
        if (!liveTargets[i].resolved) liveTargets[i] = liveTargets[i].copy(resolved = true)
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = NavyBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Row(
            modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Level $level",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = EnergyGreen,
              modifier = Modifier.testTag("finishing_level_title"),
            )
            Text(
              text = "${shotsResolved.coerceAtMost(FINISHING_TOTAL_SHOTS)} / $FINISHING_TOTAL_SHOTS",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = TextPrimary,
              modifier = Modifier.testTag("finishing_shot_counter"),
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("finishing_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = TextPrimary,
            )
          }
        },
        actions = {
          if (phase != FinishingDrillPhase.FINISHED) {
            TextButton(
              onClick = onSkip,
              modifier = Modifier.heightIn(min = 48.dp).testTag("finishing_skip_action"),
            ) {
              Text(text = "Skip", color = TextSecondary)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBackground),
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      when (phase) {
        FinishingDrillPhase.READY -> {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = NavySurface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.padding(24.dp).fillMaxWidth().widthIn(max = 460.dp),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "Finishing · Level $level",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
              )
              Text(
                text = "Tap each target as its shrinking ring meets the circle. 10 shots.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
              )
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = NavyBackground,
                border = BorderStroke(1.dp, NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "${spec.speedLabel} · ${spec.targetSizeLabel} targets · x${String.format(Locale.US, "%.2f", spec.gainMultiplier)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TealPrimary,
                  )
                  Text(
                    text = spec.twistSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                  )
                  if (spec.hasFakeTargets) {
                    Text(
                      text = "Avoid red fake targets!",
                      style = MaterialTheme.typography.bodySmall,
                      color = RoseError,
                    )
                  }
                  if (spec.hasWeakFootTargets) {
                    Text(
                      text = "Yellow targets are weak-foot shots.",
                      style = MaterialTheme.typography.bodySmall,
                      color = EnergyYellow,
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Button(
                onClick = ::startRun,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = TealPrimary,
                    contentColor = Color(0xFF062422),
                  ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("finishing_start_button"),
              ) {
                Text(text = "Start drill", style = MaterialTheme.typography.labelLarge)
              }
              TextButton(
                onClick = onSkip,
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Text(text = "Skip (100% gain, no unlock)", color = TextSecondary)
              }
            }
          }
        }

        FinishingDrillPhase.PLAYING -> {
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
                  .onSizeChanged { canvasSize = it }
                  .pointerInput(phase, roundIndex, awaitingNextRound) {
                    detectTapGestures { offset -> handlePitchTap(offset) }
                  }
                  .testTag("finishing_pitch_canvas"),
            ) {
              val currentRound = rounds.getOrNull(roundIndex)
              Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val goalLeft = w * 0.10f
                val goalRight = w * 0.90f
                val goalTop = h * 0.14f
                val goalBottom = h * 0.56f
                val goalW = goalRight - goalLeft
                val goalH = goalBottom - goalTop
                val ballPos = Offset(w * 0.5f, h * 0.86f)
                val targetRadius = w * spec.targetRadiusFraction

                // Pitch background card
                drawRoundRect(
                  color = NavySurface,
                  size = size,
                  cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )

                // Goal frame (crisp white lines)
                val postStroke = 5.dp.toPx()
                drawLine(Color.White, Offset(goalLeft, goalTop), Offset(goalRight, goalTop), strokeWidth = postStroke)
                drawLine(Color.White, Offset(goalLeft, goalTop), Offset(goalLeft, goalBottom), strokeWidth = postStroke)
                drawLine(Color.White, Offset(goalRight, goalTop), Offset(goalRight, goalBottom), strokeWidth = postStroke)

                // Keeper circle outline
                val keeperPos = keeperCenter(IntSize(w.toInt(), h.toInt()), currentRound, roundElapsedMs)
                val keeperRadius = w * 0.068f
                drawCircle(
                  color = TextSecondary,
                  radius = keeperRadius,
                  center = keeperPos,
                  style = Stroke(width = 3.5.dp.toPx()),
                )
                drawContext.canvas.nativeCanvas.drawText(
                  "keeper",
                  keeperPos.x,
                  keeperPos.y + keeperRadius + labelTextSizePx + 4.dp.toPx(),
                  keeperLabelPaint,
                )

                // Active targets + shrinking rings
                liveTargets.forEach { ts ->
                  if (ts.resolved) return@forEach
                  val localElapsed = roundElapsedMs - ts.spec.startDelayMs
                  if (localElapsed < 0L) return@forEach
                  val frac = (localElapsed.toFloat() / ts.spec.durationMs.toFloat()).coerceIn(0f, 1.4f)
                  val ringScale = (spec.ringStartScale + (RING_END_SCALE - spec.ringStartScale) * frac).coerceAtLeast(RING_END_SCALE)
                  val ax = StrikerDrillEngine.currentAnchorX(ts.spec, spec, roundElapsedMs)
                  val center = Offset(goalLeft + ax * goalW, goalTop + ts.spec.anchorY * goalH)

                  val fillColor =
                    when {
                      ts.spec.isFake -> RoseError
                      ts.spec.isWeakFoot -> EnergyYellow
                      else -> EnergyGreen
                    }
                  val ringColor =
                    when {
                      ts.spec.isFake -> RoseError
                      ts.spec.isWeakFoot -> EnergyYellow
                      else -> Color.White
                    }

                  // Shrinking outer ring
                  drawCircle(
                    color = ringColor,
                    radius = targetRadius * ringScale,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx()),
                  )
                  // Target circle
                  drawCircle(
                    color = fillColor,
                    radius = targetRadius,
                    center = center,
                  )
                  if (ts.spec.isWeakFoot) {
                    drawContext.canvas.nativeCanvas.drawText(
                      "weak foot",
                      center.x,
                      center.y + targetRadius + labelTextSizePx + 6.dp.toPx(),
                      weakFootLabelPaint,
                    )
                  }
                }

                // Brief shot line from ball to tapped target
                feedback?.ballTarget?.let { target ->
                  drawLine(
                    color = feedback?.color ?: Color.White,
                    start = ballPos,
                    end = target,
                    strokeWidth = 2.dp.toPx(),
                  )
                }

                // Ball at bottom
                drawCircle(
                  color = Color.White,
                  radius = 12.dp.toPx(),
                  center = ballPos,
                )
              }

              // Floating lightweight labels for keeper, weak foot, and feedback
              feedback?.let { fb ->
                Text(
                  text = fb.text,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = fb.color,
                  modifier =
                    Modifier
                      .align(Alignment.BottomCenter)
                      .padding(bottom = 110.dp)
                      .testTag("finishing_feedback_text"),
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text =
                buildString {
                  append("Hits: $hits · Tap as the ring meets the circle.")
                  if (spec.hasWeakFootTargets) append(" Yellow = weak foot.")
                  if (spec.hasFakeTargets) append(" Red = don't tap.")
                  if (spec.keeperCoversOne) append(" Dodge the keeper ring.")
                },
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }
        }

        FinishingDrillPhase.FINISHED -> {
          val grade = StrikerDrillEngine.gradeFor(hits, FINISHING_TOTAL_SHOTS)
          val pct = (hits * 100) / FINISHING_TOTAL_SHOTS
          val willUnlock =
            grade.canUnlockNext && level == highestUnlockedLevel && highestUnlockedLevel < DRILL_MAX_LEVEL
          Surface(
            shape = MaterialTheme.shapes.large,
            color = NavySurface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.padding(24.dp).fillMaxWidth().widthIn(max = 460.dp).testTag("finishing_result_card"),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "Finishing · Level $level",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
              )
              Text(
                text = "Grade ${grade.label}",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color =
                  when (grade) {
                    DrillGrade.S, DrillGrade.A -> EnergyGreen
                    DrillGrade.B -> EnergyYellow
                    else -> RoseError
                  },
                modifier = Modifier.testTag("finishing_result_grade"),
              )
              Text(
                text = "$hits / $FINISHING_TOTAL_SHOTS hits ($pct%)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Text(
                text = "Gain: ${(grade.gainMultiplier * 100).toInt()}% × ${String.format(Locale.US, "%.2f", spec.gainMultiplier)}",
                style = MaterialTheme.typography.bodyMedium,
                color = TealPrimary,
              )
              if (willUnlock) {
                Text(
                  text = "Level ${level + 1} unlocked!",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = EnergyGreen,
                  modifier = Modifier.testTag("finishing_unlocked_banner"),
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                OutlinedButton(
                  onClick = ::startRun,
                  modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("finishing_replay_button"),
                ) {
                  Text(text = "Replay", color = TextPrimary)
                }
                Button(
                  onClick = { onFinished(hits, FINISHING_TOTAL_SHOTS) },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = TealPrimary,
                      contentColor = Color(0xFF062422),
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("finishing_done_button"),
                ) {
                  Text(text = "Done", style = MaterialTheme.typography.labelLarge)
                }
              }
            }
          }
        }
      }
    }
  }
}
