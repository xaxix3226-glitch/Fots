package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.TrophyEntry
import com.example.domain.model.TrophyKind
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrophyCabinetScreen(
  trophies: List<TrophyEntry>,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_trophies_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("trophies_back_button"),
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
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (trophies.isEmpty()) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 560.dp)
              .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, NavyOutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("trophies_empty_state"),
          ) {
            Row(
              modifier = Modifier.padding(24.dp),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = NavySurfaceElevated,
                border = BorderStroke(1.dp, NavyOutline),
                modifier = Modifier.size(52.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  TrophyCupIcon(modifier = Modifier.size(32.dp))
                }
              }
              Text(
                text = stringResource(id = R.string.label_no_trophies_yet),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 560.dp)
              .testTag("trophies_list"),
          contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          itemsIndexed(trophies, key = { _, entry -> entry.id }) { index, entry ->
            TrophyCard(
              entry = entry,
              modifier = Modifier.testTag("trophy_card_$index"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TrophyCard(
  entry: TrophyEntry,
  modifier: Modifier = Modifier,
) {
  val isTrophy = entry.kind == TrophyKind.TROPHY
  val isAward = entry.kind == TrophyKind.AWARD
  val badgeBg = if (isTrophy || isAward) TealContainer else NavySurfaceElevated
  val badgeFg = if (isTrophy || isAward) TealOnContainer else TextSecondary
  val badgeBorder = if (isTrophy || isAward) TealPrimary else NavyOutline
  val badgeText =
    when (entry.kind) {
      TrophyKind.TROPHY -> stringResource(id = R.string.label_trophy_champion)
      TrophyKind.MEDAL -> stringResource(id = R.string.label_trophy_runner_up)
      TrophyKind.AWARD -> stringResource(id = R.string.label_trophy_award)
    }

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, if (isTrophy || isAward) NavyOutline else NavyOutlineSubtle),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(18.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, if (isTrophy || isAward) TealContainer else NavyOutline),
        modifier = Modifier.size(54.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          when (entry.kind) {
            TrophyKind.TROPHY -> TrophyCupIcon(modifier = Modifier.size(34.dp))
            TrophyKind.MEDAL -> RunnerUpMedalIcon(modifier = Modifier.size(34.dp))
            TrophyKind.AWARD -> IndividualAwardStarIcon(modifier = Modifier.size(32.dp))
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isAward && !entry.awardLabel.isNullOrBlank()) entry.awardLabel else entry.tournamentName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Surface(
            shape = MaterialTheme.shapes.small,
            color = badgeBg,
            border = BorderStroke(1.dp, badgeBorder),
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = badgeFg,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }

        if (isAward && !entry.awardLabel.isNullOrBlank()) {
          Text(
            text = entry.tournamentName,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = TealPrimary,
          )
        }

        Text(
          text =
            stringResource(
              id = R.string.label_trophy_meta_format,
              entry.monthYear,
              entry.age,
              entry.team,
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text =
            if (entry.averageRating != null) {
              stringResource(id = R.string.label_trophy_avg_rating_format, entry.averageRating)
            } else {
              stringResource(id = R.string.label_trophy_avg_rating_none)
            },
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = if (isTrophy || isAward) MaterialTheme.colorScheme.primary else TextSecondary,
        )
      }
    }
  }
}

@Composable
fun TrophyCupIcon(modifier: Modifier = Modifier) {
  val desc = stringResource(id = R.string.content_desc_trophy_cup)
  Canvas(
    modifier =
      modifier.semantics {
        contentDescription = desc
      },
  ) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.08f

    // Left and right cup handles
    val leftHandle =
      Path().apply {
        moveTo(w * 0.28f, h * 0.22f)
        cubicTo(w * 0.08f, h * 0.22f, w * 0.08f, h * 0.46f, w * 0.28f, h * 0.46f)
      }
    val rightHandle =
      Path().apply {
        moveTo(w * 0.72f, h * 0.22f)
        cubicTo(w * 0.92f, h * 0.22f, w * 0.92f, h * 0.46f, w * 0.72f, h * 0.46f)
      }
    drawPath(
      path = leftHandle,
      color = TealPrimary,
      style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = rightHandle,
      color = TealPrimary,
      style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Cup bowl
    val cupBowl =
      Path().apply {
        moveTo(w * 0.26f, h * 0.14f)
        lineTo(w * 0.74f, h * 0.14f)
        lineTo(w * 0.68f, h * 0.46f)
        cubicTo(w * 0.64f, h * 0.60f, w * 0.36f, h * 0.60f, w * 0.32f, h * 0.46f)
        close()
      }
    drawPath(path = cupBowl, color = TealPrimary)
    drawPath(
      path = cupBowl,
      color = NavyBackground,
      style = Stroke(width = w * 0.03f, join = StrokeJoin.Round),
    )

    // Stem
    drawRect(
      color = TealContainer,
      topLeft = Offset(w * 0.44f, h * 0.56f),
      size = Size(w * 0.12f, h * 0.18f),
    )

    // Pedestal base
    drawRoundRect(
      color = TealPrimary,
      topLeft = Offset(w * 0.30f, h * 0.74f),
      size = Size(w * 0.40f, h * 0.12f),
      cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
    )
    drawRoundRect(
      color = NavyOutline,
      topLeft = Offset(w * 0.30f, h * 0.74f),
      size = Size(w * 0.40f, h * 0.12f),
      cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
      style = Stroke(width = w * 0.03f),
    )
  }
}

@Composable
fun RunnerUpMedalIcon(modifier: Modifier = Modifier) {
  val desc = stringResource(id = R.string.content_desc_runner_up_medal)
  Canvas(
    modifier =
      modifier.semantics {
        contentDescription = desc
      },
  ) {
    val w = size.width
    val h = size.height

    // Ribbon straps
    val leftRibbon =
      Path().apply {
        moveTo(w * 0.28f, h * 0.10f)
        lineTo(w * 0.44f, h * 0.10f)
        lineTo(w * 0.52f, h * 0.38f)
        lineTo(w * 0.38f, h * 0.38f)
        close()
      }
    val rightRibbon =
      Path().apply {
        moveTo(w * 0.72f, h * 0.10f)
        lineTo(w * 0.56f, h * 0.10f)
        lineTo(w * 0.48f, h * 0.38f)
        lineTo(w * 0.62f, h * 0.38f)
        close()
      }
    drawPath(path = leftRibbon, color = TealContainer)
    drawPath(path = rightRibbon, color = NavyOutline)

    // Medal circle
    val center = Offset(w * 0.50f, h * 0.62f)
    val radius = w * 0.26f
    drawCircle(
      color = NavySurfaceElevated,
      radius = radius,
      center = center,
    )
    drawCircle(
      color = TealPrimary,
      radius = radius,
      center = center,
      style = Stroke(width = w * 0.08f),
    )
    drawCircle(
      color = TextSecondary,
      radius = radius * 0.48f,
      center = center,
      style = Stroke(width = w * 0.04f),
    )
  }
}

@Composable
fun IndividualAwardStarIcon(modifier: Modifier = Modifier) {
  val desc = stringResource(id = R.string.content_desc_award_star)
  Canvas(
    modifier =
      modifier.semantics {
        contentDescription = desc
      },
  ) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val outer = size.minDimension * 0.42f
    val inner = outer * 0.45f
    val path = Path()
    for (i in 0 until 10) {
      val r = if (i % 2 == 0) outer else inner
      val angle = Math.toRadians((-90 + i * 36).toDouble())
      val x = cx + (r * kotlin.math.cos(angle)).toFloat()
      val y = cy + (r * kotlin.math.sin(angle)).toFloat()
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = TealPrimary)
    drawPath(path = path, color = TealContainer, style = Stroke(width = size.minDimension * 0.05f, join = StrokeJoin.Round))
  }
}
