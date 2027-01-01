package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.logic.ExtraStrikerDrillSpecs
import com.example.domain.model.PlayerAttributes
import com.example.ui.theme.EnergyGreen
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoseError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ConesDrillScreen(
  level: Int,
  attributes: PlayerAttributes,
  highestUnlockedLevel: Int,
  onFinished: (hits: Int, total: Int) -> Unit,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val spec = remember(level) { ExtraStrikerDrillSpecs.conesSpecFor(level) }
  val totalTimeMs = remember(level, attributes) {
    ((spec.timeLimitSeconds + ExtraStrikerDrillSpecs.conesTimeBonusSeconds(attributes)) * 1000f).toLong()
  }
  var seed by remember { mutableLongStateOf(System.nanoTime()) }
  var phase by remember { mutableStateOf(SimpleDrillPhase.READY) }
  var nodes by remember(level, seed) { mutableStateOf(ExtraStrikerDrillSpecs.generateConeNodes(spec.circleCount, seed)) }
  var defenders by remember(level, seed, nodes) {
    mutableStateOf(ExtraStrikerDrillSpecs.generateConeDefenders(nodes, spec.defenderCount, seed))
  }
  var elapsedMs by remember { mutableLongStateOf(0L) }
  var nextNodeIdx by remember { mutableIntStateOf(0) }
  var dragging by remember { mutableStateOf(false) }
  var fingerPos by remember { mutableStateOf<Offset?>(null) }
  var resultScore by remember { mutableIntStateOf(0) }
  var resultDetail by remember { mutableStateOf("") }
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }

  val density = LocalDensity.current
  val nodeNumPx = with(density) { 16.sp.toPx() }
  val nodeRadiusPx = with(density) { 22.dp.toPx() }
  val defRadiusPx = with(density) { 18.dp.toPx() }
  val darkNumPaint = remember(nodeNumPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      isFakeBoldText = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = nodeNumPx
      color = Color(0xFF062422).toArgb()
    }
  }
  val lightNumPaint = remember(nodeNumPx) {
    android.graphics.Paint().apply {
      isAntiAlias = true
      isFakeBoldText = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = nodeNumPx
      color = TextPrimary.toArgb()
    }
  }

  fun startRun() {
    seed += 1L
    nodes = ExtraStrikerDrillSpecs.generateConeNodes(spec.circleCount, seed)
    defenders = ExtraStrikerDrillSpecs.generateConeDefenders(nodes, spec.defenderCount, seed)
    elapsedMs = 0L
    nextNodeIdx = 0
    dragging = false
    fingerPos = null
    resultScore = 0
    resultDetail = ""
    phase = SimpleDrillPhase.PLAYING
  }

  fun nodeCenter(pair: Pair<Float, Float>, sz: IntSize): Offset =
    Offset(pair.first * sz.width.toFloat(), pair.second * sz.height.toFloat())

  fun defenderCenter(idx: Int, pair: Pair<Float, Float>, sz: IntSize, tMs: Long): Offset {
    val baseX = pair.first
    val x =
      if (spec.defendersMove) {
        val sec = tMs / 1000f
        (baseX + sin(sec * spec.defenderSpeed * Math.PI.toFloat() * 1.4f + idx * 1.7f) * 0.16f).coerceIn(0.10f, 0.90f)
      } else {
        baseX
      }
    return Offset(x * sz.width.toFloat(), pair.second * sz.height.toFloat())
  }

  fun finishRun(clearedAll: Boolean, reason: String) {
    if (phase != SimpleDrillPhase.PLAYING) return
    val remainingFrac = ((totalTimeMs - elapsedMs).toFloat() / totalTimeMs.toFloat()).coerceIn(0f, 1f)
    resultScore =
      if (clearedAll) {
        // Finishing very close to zero at level 21-25 makes S genuinely challenging.
        val timeBonus = if (level >= 21 && remainingFrac < 0.12f) 8 else 10
        ((timeBonus * spec.circleCount) / 10).coerceIn(0, spec.circleCount)
      } else {
        nextNodeIdx.coerceIn(0, spec.circleCount - 1)
      }
    resultDetail = "$nextNodeIdx / ${spec.circleCount} cones · $reason"
    phase = SimpleDrillPhase.FINISHED
  }

  LaunchedEffect(phase) {
    if (phase != SimpleDrillPhase.PLAYING) return@LaunchedEffect
    var lastFrame = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtMs = ((now - lastFrame) / 1_000_000L).coerceIn(0L, 64L)
      lastFrame = now
      elapsedMs += dtMs

      // Also check moving defender colliding with currently held finger
      val fp = fingerPos
      if (dragging && fp != null && canvasSize != IntSize.Zero) {
        defenders.forEachIndexed { idx, def ->
          val dp = defenderCenter(idx, def, canvasSize, elapsedMs)
          if (hypot(fp.x - dp.x, fp.y - dp.y) < defRadiusPx + 6f) {
            finishRun(false, "Hit defender")
            return@LaunchedEffect
          }
        }
      }

      if (elapsedMs >= totalTimeMs) {
        finishRun(false, "Time up")
        break
      }
    }
  }

  val secsLeft = ceil(((totalTimeMs - elapsedMs).coerceAtLeast(0L)) / 1000.0).toInt()
  val timerText = String.format(Locale.US, "0:%02d", secsLeft)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = NavyBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      StrikerDrillTopBar(
        level = level,
        rightText = timerText,
        showSkip = phase != SimpleDrillPhase.FINISHED,
        onSkip = onSkip,
        onBack = onBack,
        tagPrefix = "cones",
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
            drillName = "Cones",
            level = level,
            description = "Drag through the numbered circles in order without lifting or touching a red defender, before time runs out.",
            speedLabel = spec.speedLabel,
            twistSummary = spec.twistSummary,
            gainMultiplier = spec.gainMultiplier,
            onStart = ::startRun,
            onSkip = onSkip,
            tagPrefix = "cones",
            extraTip = if (spec.numbersFade) "Memorize the order before the numbers fade!" else null,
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
                  .onSizeChanged { canvasSize = it }
                  .pointerInput(phase, nodes, defenders) {
                    detectDragGestures(
                      onDragStart = { startOffset ->
                        if (canvasSize == IntSize.Zero) return@detectDragGestures
                        val first = nodeCenter(nodes[0], canvasSize)
                        if (nextNodeIdx == 0 && hypot(startOffset.x - first.x, startOffset.y - first.y) <= nodeRadiusPx * 1.9f) {
                          dragging = true
                          nextNodeIdx = 1
                          fingerPos = startOffset
                        }
                      },
                      onDrag = { change, _ ->
                        if (!dragging || canvasSize == IntSize.Zero) return@detectDragGestures
                        val pos = change.position
                        fingerPos = pos
                        // Defender hit check
                        defenders.forEachIndexed { idx, def ->
                          val dp = defenderCenter(idx, def, canvasSize, elapsedMs)
                          if (hypot(pos.x - dp.x, pos.y - dp.y) < defRadiusPx + 6f) {
                            finishRun(false, "Hit defender")
                            return@detectDragGestures
                          }
                        }
                        // Next cone hit check
                        if (nextNodeIdx < nodes.size) {
                          val nc = nodeCenter(nodes[nextNodeIdx], canvasSize)
                          if (hypot(pos.x - nc.x, pos.y - nc.y) <= nodeRadiusPx * 1.65f) {
                            nextNodeIdx += 1
                            if (nextNodeIdx >= nodes.size) {
                              finishRun(true, "Finished")
                            }
                          }
                        }
                      },
                      onDragEnd = {
                        if (dragging && phase == SimpleDrillPhase.PLAYING && nextNodeIdx < nodes.size) {
                          finishRun(false, "Lifted finger")
                        }
                        dragging = false
                        fingerPos = null
                      },
                      onDragCancel = {
                        dragging = false
                        fingerPos = null
                      },
                    )
                  }
                  .testTag("cones_canvas"),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val sz = IntSize(size.width.toInt(), size.height.toInt())
                drawRoundRect(
                  color = NavySurface,
                  size = size,
                  cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )

                // Connecting lines: solid green for completed, dashed ahead
                for (i in 0 until nodes.size - 1) {
                  val a = nodeCenter(nodes[i], sz)
                  val b = nodeCenter(nodes[i + 1], sz)
                  if (i < nextNodeIdx - 1) {
                    drawLine(EnergyGreen, a, b, strokeWidth = 4.dp.toPx())
                  } else {
                    drawLine(
                      color = TextSecondary,
                      start = a,
                      end = b,
                      strokeWidth = 2.dp.toPx(),
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                    )
                  }
                }

                // Active drag trail line
                val fp = fingerPos
                if (dragging && fp != null && nextNodeIdx > 0) {
                  val lastNode = nodeCenter(nodes[nextNodeIdx - 1], sz)
                  drawLine(EnergyGreen, lastNode, fp, strokeWidth = 4.dp.toPx())
                }

                // Defenders
                defenders.forEachIndexed { idx, def ->
                  val dp = defenderCenter(idx, def, sz, elapsedMs)
                  drawCircle(color = RoseError, radius = defRadiusPx, center = dp)
                }

                // Fade numbers after glance on levels 16+
                val showNumbers = !spec.numbersFade || elapsedMs <= spec.fadeAfterMs

                // Cone circles
                nodes.forEachIndexed { idx, node ->
                  val c = nodeCenter(node, sz)
                  val completed = idx < nextNodeIdx
                  if (completed) {
                    drawCircle(color = EnergyGreen, radius = nodeRadiusPx, center = c)
                    drawContext.canvas.nativeCanvas.drawText(
                      "${idx + 1}",
                      c.x,
                      c.y + nodeNumPx * 0.35f,
                      darkNumPaint,
                    )
                  } else {
                    drawCircle(color = NavySurface, radius = nodeRadiusPx, center = c)
                    drawCircle(
                      color = EnergyGreen,
                      radius = nodeRadiusPx,
                      center = c,
                      style = Stroke(width = 3.dp.toPx()),
                    )
                    if (showNumbers || idx == 0) {
                      drawContext.canvas.nativeCanvas.drawText(
                        "${idx + 1}",
                        c.x,
                        c.y + nodeNumPx * 0.35f,
                        lightNumPaint,
                      )
                    }
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Cone $nextNodeIdx / ${spec.circleCount} · Press on 1 and drag in order without lifting.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(6.dp),
            )
          }

        SimpleDrillPhase.FINISHED ->
          StrikerDrillResultCard(
            drillName = "Cones",
            level = level,
            hits = resultScore,
            total = spec.circleCount,
            detailLine = resultDetail,
            highestUnlockedLevel = highestUnlockedLevel,
            onReplay = ::startRun,
            onDone = { onFinished(resultScore, spec.circleCount) },
            tagPrefix = "cones",
          )
      }
    }
  }
}
