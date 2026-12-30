package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.SaveUiStatus
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyBackgroundTop
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealPitchLine
import com.example.ui.theme.TealPrimary

@Composable
fun StartScreen(
  saveStatus: SaveUiStatus,
  onNewCareer: () -> Unit,
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(NavyBackgroundTop, NavyBackground),
          )
        ),
  ) {
    // Lightweight static geometric pitch lines — zero animation, safe on 4 GB RAM tablets.
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stroke = Stroke(width = 1.5.dp.toPx())
      val centerX = size.width / 2f
      val centerY = size.height * 0.44f
      val circleRadius = size.minDimension * 0.28f

      drawLine(
        color = TealPitchLine,
        start = Offset(0f, centerY),
        end = Offset(size.width, centerY),
        strokeWidth = stroke.width,
      )
      drawCircle(
        color = TealPitchLine,
        radius = circleRadius,
        center = Offset(centerX, centerY),
        style = stroke,
      )
      drawCircle(
        color = TealPitchLine,
        radius = 4.dp.toPx(),
        center = Offset(centerX, centerY),
      )

      val boxWidth = size.width * 0.62f
      val boxHeight = size.height * 0.14f
      drawRect(
        color = TealPitchLine,
        topLeft = Offset(centerX - boxWidth / 2f, size.height - boxHeight),
        size = Size(boxWidth, boxHeight),
        style = stroke,
      )
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Spacer(modifier = Modifier.height(24.dp))

      // Center identity block
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_road_to_pro_fg_1798600281213),
          contentDescription = stringResource(id = R.string.content_desc_app_emblem),
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .size(96.dp)
              .clip(RoundedCornerShape(24.dp))
              .border(
                width = 1.dp,
                color = TealPrimary.copy(alpha = 0.35f),
                shape = RoundedCornerShape(24.dp),
              ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
          text = stringResource(id = R.string.app_name),
          style = MaterialTheme.typography.displayMedium,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("app_title"),
        )
      }

      // Bottom action area
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 380.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (saveStatus is SaveUiStatus.Damaged) {
          DamagedSaveBanner(
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("corrupted_save_message"),
          )
        }

        if (saveStatus is SaveUiStatus.Available) {
          Button(
            onClick = onContinue,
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
                .testTag("continue_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_continue),
              style = MaterialTheme.typography.labelLarge,
            )
          }

          OutlinedButton(
            onClick = onNewCareer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, NavyOutline),
            colors =
              ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground,
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("new_career_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_new_career),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        } else if (saveStatus !is SaveUiStatus.Loading) {
          Button(
            onClick = onNewCareer,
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
                .testTag("new_career_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_new_career),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        } else {
          Spacer(modifier = Modifier.height(52.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun DamagedSaveBanner(
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.errorContainer,
    border = BorderStroke(1.dp, RoseErrorBorder),
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = Icons.Default.Warning,
        contentDescription = stringResource(id = R.string.content_desc_damaged_save_icon),
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(20.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(id = R.string.error_damaged_save_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(
          text = stringResource(id = R.string.error_damaged_save_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f),
        )
      }
    }
  }
}
