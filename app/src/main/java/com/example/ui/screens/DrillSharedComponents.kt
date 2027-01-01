package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.StrikerDrillEngine
import com.example.domain.model.DRILL_MAX_LEVEL
import com.example.domain.model.DrillGrade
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

enum class SimpleDrillPhase {
  READY,
  PLAYING,
  FINISHED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrikerDrillTopBar(
  level: Int,
  rightText: String,
  showSkip: Boolean,
  onSkip: () -> Unit,
  onBack: () -> Unit,
  tagPrefix: String,
) {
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
          modifier = Modifier.testTag("${tagPrefix}_level_title"),
        )
        Text(
          text = rightText,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = TextPrimary,
          modifier = Modifier.testTag("${tagPrefix}_counter"),
        )
      }
    },
    navigationIcon = {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("${tagPrefix}_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(id = R.string.action_back),
          tint = TextPrimary,
        )
      }
    },
    actions = {
      if (showSkip) {
        TextButton(
          onClick = onSkip,
          modifier = Modifier.heightIn(min = 48.dp).testTag("${tagPrefix}_skip_action"),
        ) {
          Text(text = "Skip", color = TextSecondary)
        }
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBackground),
  )
}

@Composable
fun StrikerDrillReadyCard(
  drillName: String,
  level: Int,
  description: String,
  speedLabel: String,
  twistSummary: String,
  gainMultiplier: Double,
  onStart: () -> Unit,
  onSkip: () -> Unit,
  tagPrefix: String,
  extraTip: String? = null,
) {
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
        text = "$drillName · Level $level",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
      Text(
        text = description,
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
            text = "$speedLabel · x${String.format(Locale.US, "%.2f", gainMultiplier)}",
            style = MaterialTheme.typography.titleSmall,
            color = TealPrimary,
          )
          Text(
            text = twistSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
          )
          extraTip?.let {
            Text(
              text = it,
              style = MaterialTheme.typography.bodySmall,
              color = EnergyYellow,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onStart,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = TealPrimary,
            contentColor = Color(0xFF062422),
          ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("${tagPrefix}_start_button"),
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

@Composable
fun StrikerDrillResultCard(
  drillName: String,
  level: Int,
  hits: Int,
  total: Int,
  detailLine: String,
  highestUnlockedLevel: Int,
  onReplay: () -> Unit,
  onDone: () -> Unit,
  tagPrefix: String,
) {
  val grade = StrikerDrillEngine.gradeFor(hits, total)
  val pct = if (total > 0) (hits * 100) / total else 0
  val gainMult = StrikerDrillEngine.levelGainMultiplier(level)
  val willUnlock =
    grade.canUnlockNext && level == highestUnlockedLevel && highestUnlockedLevel < DRILL_MAX_LEVEL
  Surface(
    shape = MaterialTheme.shapes.large,
    color = NavySurface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.padding(24.dp).fillMaxWidth().widthIn(max = 460.dp).testTag("${tagPrefix}_result_card"),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "$drillName · Level $level",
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
        modifier = Modifier.testTag("${tagPrefix}_result_grade"),
      )
      Text(
        text = "$detailLine ($pct%)",
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
      Text(
        text = "Gain: ${(grade.gainMultiplier * 100).toInt()}% × ${String.format(Locale.US, "%.2f", gainMult)}",
        style = MaterialTheme.typography.bodyMedium,
        color = TealPrimary,
      )
      if (willUnlock) {
        Text(
          text = "Level ${level + 1} unlocked!",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = EnergyGreen,
          modifier = Modifier.testTag("${tagPrefix}_unlocked_banner"),
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onReplay,
          modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("${tagPrefix}_replay_button"),
        ) {
          Text(text = "Replay", color = TextPrimary)
        }
        Button(
          onClick = onDone,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = TealPrimary,
              contentColor = Color(0xFF062422),
            ),
          modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("${tagPrefix}_done_button"),
        ) {
          Text(text = "Done", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}
