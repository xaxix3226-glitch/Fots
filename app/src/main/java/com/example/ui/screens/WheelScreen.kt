package com.example.ui.screens

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.StartingWheel
import com.example.domain.model.AcademyTier
import com.example.domain.model.SaveGame
import com.example.ui.WheelUiState
import com.example.ui.theme.NavyBackgroundTop
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WheelDivider
import com.example.ui.theme.WheelHighBg
import com.example.ui.theme.WheelHighText
import com.example.ui.theme.WheelHomeBg
import com.example.ui.theme.WheelHomeText
import com.example.ui.theme.WheelMidBg
import com.example.ui.theme.WheelMidText
import com.example.ui.theme.WheelNoneBg
import com.example.ui.theme.WheelNoneText
import com.example.ui.theme.WheelPointer
import com.example.ui.theme.WheelRing
import kotlin.math.cos
import kotlin.math.sin

private val SpinDecelerationEasing = CubicBezierEasing(0.12f, 0.85f, 0.20f, 1.0f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WheelScreen(
  save: SaveGame,
  wheelState: WheelUiState,
  onSpinClicked: () -> Unit,
  onRespinClicked: () -> Unit,
  onDismissRespinDialog: () -> Unit,
  onConfirmRespin: () -> Unit,
  onAcceptClicked: () -> Unit,
  onAnimationFinished: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val rotation = remember { Animatable(wheelState.targetRotationDeg) }

  LaunchedEffect(wheelState.spinRequestId, wheelState.targetRotationDeg) {
    if (wheelState.spinRequestId > 0 && wheelState.isSpinning) {
      rotation.animateTo(
        targetValue = wheelState.targetRotationDeg,
        animationSpec = tween(durationMillis = 3000, easing = SpinDecelerationEasing),
      )
      onAnimationFinished()
    } else if (!wheelState.isSpinning) {
      rotation.snapTo(wheelState.targetRotationDeg)
    }
  }

  val academyTier = save.player.academyTier
  val currentSlice = academyTier?.let { StartingWheel.sliceFor(it) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_wheel_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("wheel_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
          ),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 24.dp, vertical = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            when {
              academyTier == null || wheelState.isSpinning -> {
                Button(
                  onClick = onSpinClicked,
                  enabled = academyTier == null && !wheelState.isSaving && !wheelState.isSpinning,
                  shape = MaterialTheme.shapes.medium,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.primary,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                      disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                      disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .testTag("wheel_spin_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_spin),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
              save.respinUsed -> {
                Button(
                  onClick = onAcceptClicked,
                  enabled = !wheelState.isSaving,
                  shape = MaterialTheme.shapes.medium,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.primary,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .testTag("wheel_continue_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_continue),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
              else -> {
                OutlinedButton(
                  onClick = onRespinClicked,
                  enabled = !wheelState.isSaving,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 50.dp)
                      .testTag("wheel_respin_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_respin),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }

                Button(
                  onClick = onAcceptClicked,
                  enabled = !wheelState.isSaving,
                  shape = MaterialTheme.shapes.medium,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.primary,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .testTag("wheel_keep_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_keep),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        if (wheelState.error != null) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, RoseErrorBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = wheelState.error,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
        }

        if (academyTier == null && !wheelState.isSpinning) {
          Text(
            text = stringResource(id = R.string.wheel_prompt),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        SpinningWheelGraphic(
          rotationDeg = rotation.value,
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 310.dp)
              .aspectRatio(1f),
        )

        if (wheelState.showResult && currentSlice != null && !wheelState.isSpinning) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sliceColor(currentSlice.tier).copy(alpha = 0.7f)),
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("wheel_result_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = currentSlice.fullLabel,
                style = MaterialTheme.typography.headlineSmall,
                color =
                  if (currentSlice.tier == AcademyTier.HIGH) {
                    TealPrimary
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
              )
              Text(
                text = currentSlice.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Compact legend so even the narrow 10% slice label is always effortless to read.
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            for (slice in StartingWheel.slices) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(12.dp)
                        .background(sliceColor(slice.tier), CircleShape)
                        .border(1.dp, sliceTextColor(slice.tier).copy(alpha = 0.45f), CircleShape),
                  )
                  Text(
                    text = slice.fullLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = "${slice.percent}%",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }

  if (wheelState.showRespinDialog) {
    AlertDialog(
      onDismissRequest = onDismissRespinDialog,
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(id = R.string.dialog_respin_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = stringResource(id = R.string.dialog_respin_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      dismissButton = {
        TextButton(onClick = onDismissRespinDialog) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = onConfirmRespin,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.testTag("confirm_respin_button"),
        ) {
          Text(text = stringResource(id = R.string.action_confirm_respin))
        }
      },
    )
  }
}

@Composable
private fun SpinningWheelGraphic(
  rotationDeg: Float,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val labelPaint =
    remember(density) {
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = with(density) { 16.dp.toPx() }
        isFakeBoldText = true
      }
    }

  Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
    Canvas(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(top = 12.dp),
    ) {
      val diameter = size.minDimension
      val radius = diameter / 2f
      val center = Offset(size.width / 2f, size.height / 2f)
      val topLeft = Offset(center.x - radius, center.y - radius)
      val arcSize = Size(diameter, diameter)

      rotate(degrees = rotationDeg, pivot = center) {
        for (slice in StartingWheel.slices) {
          drawArc(
            color = sliceColor(slice.tier),
            startAngle = slice.startAngleDeg,
            sweepAngle = slice.sweepAngleDeg,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
          )
          drawArc(
            color = WheelDivider,
            startAngle = slice.startAngleDeg,
            sweepAngle = slice.sweepAngleDeg,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
      }

      // Draw upright slice percentage labels outside the rotation transform.
      val textOffsetY = -(labelPaint.descent() + labelPaint.ascent()) / 2f
      for (slice in StartingWheel.slices) {
        val midAngleDeg = slice.startAngleDeg + slice.sweepAngleDeg / 2f + rotationDeg
        val midAngleRad = Math.toRadians(midAngleDeg.toDouble())
        val labelRadius = radius * 0.62f
        val lx = center.x + (labelRadius * cos(midAngleRad)).toFloat()
        val ly = center.y + (labelRadius * sin(midAngleRad)).toFloat()

        labelPaint.color = sliceTextColor(slice.tier).toArgb()
        drawContext.canvas.nativeCanvas.drawText(
          "${slice.percent}%",
          lx,
          ly + textOffsetY,
          labelPaint,
        )
      }

      // Outer border ring
      drawCircle(
        color = WheelRing,
        radius = radius,
        center = center,
        style = Stroke(width = 3.dp.toPx()),
      )

      // Center hub
      drawCircle(
        color = NavyBackgroundTop,
        radius = radius * 0.14f,
        center = center,
      )
      drawCircle(
        color = TealPrimary,
        radius = radius * 0.14f,
        center = center,
        style = Stroke(width = 2.dp.toPx()),
      )
      drawCircle(
        color = TealPrimary,
        radius = radius * 0.045f,
        center = center,
      )

      // Fixed top pointer pointing straight down onto the wheel edge (270 degrees)
      val pointerWidth = 22.dp.toPx()
      val pointerHeight = 20.dp.toPx()
      val tipY = center.y - radius + 8.dp.toPx()
      val baseY = tipY - pointerHeight
      val pointerPath =
        Path().apply {
          moveTo(center.x, tipY)
          lineTo(center.x - pointerWidth / 2f, baseY)
          lineTo(center.x + pointerWidth / 2f, baseY)
          close()
        }
      drawPath(path = pointerPath, color = WheelPointer)
      drawPath(
        path = pointerPath,
        color = TealPrimary,
        style = Stroke(width = 1.5.dp.toPx()),
      )
    }
  }
}

private fun sliceColor(tier: AcademyTier): Color =
  when (tier) {
    AcademyTier.HIGH -> WheelHighBg
    AcademyTier.MID -> WheelMidBg
    AcademyTier.HOME_TEAM -> WheelHomeBg
    AcademyTier.NONE -> WheelNoneBg
  }

private fun sliceTextColor(tier: AcademyTier): Color =
  when (tier) {
    AcademyTier.HIGH -> WheelHighText
    AcademyTier.MID -> WheelMidText
    AcademyTier.HOME_TEAM -> WheelHomeText
    AcademyTier.NONE -> WheelNoneText
  }
