package com.example.ui.screens

import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.model.AcademyTier
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubTier
import com.example.domain.model.ClubWheelOption
import com.example.domain.model.SaveGame
import com.example.ui.ClubWheelUiState
import com.example.ui.theme.NavyBackgroundTop
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WheelDivider
import com.example.ui.theme.WheelPointer
import com.example.ui.theme.WheelRing
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val ClubSpinEasing = CubicBezierEasing(0.12f, 0.85f, 0.20f, 1.0f)

// Contrasting dark navy and teal slice palette (no orange, no pure black).
private val ClubSliceColors =
  listOf(
    Color(0xFF1A5E72),
    Color(0xFF288D96),
    Color(0xFF1D3E5E),
    Color(0xFF19B6AE),
    Color(0xFF265A7C),
    Color(0xFF14767C),
    Color(0xFF334E6E),
    Color(0xFF2D9FA6),
  )

private val ClubSliceTextColors =
  listOf(
    Color(0xFFF0F6FA),
    Color(0xFF0A1E2B),
    Color(0xFFF0F6FA),
    Color(0xFF072326),
    Color(0xFFF0F6FA),
    Color(0xFFF0F6FA),
    Color(0xFFF0F6FA),
    Color(0xFF0A1E2B),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubWheelScreen(
  save: SaveGame,
  assignedClub: ClubDefinition?,
  wheelState: ClubWheelUiState,
  onSpinClicked: () -> Unit,
  onContinueClicked: () -> Unit,
  onAnimationFinished: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val england = save.player.nationalityId == "england"
  // Bumped after picking or removing an image so badges are reloaded.
  var badgeVersion by remember { mutableStateOf(0) }
  var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
      val clubId = pickingFor
      if (uri != null && clubId != null && ClubBadges.saveCustom(context, clubId, uri)) badgeVersion++
      pickingFor = null
    }
  val pickBadge = { clubId: String ->
    pickingFor = clubId
    picker.launch("image/*")
  }
  val badges =
    remember(save.clubWheelOptions, badgeVersion, england) {
      save.clubWheelOptions
        .mapNotNull { option ->
          ClubBadges.load(context, option.clubId, option.clubName, england)?.let { option.clubId to it.asImageBitmap() }
        }
        .toMap()
    }

  val isHomeTeam = save.player.academyTier == AcademyTier.HOME_TEAM
  val options = save.clubWheelOptions
  val totalWeight = options.sumOf { it.weight }.coerceAtLeast(1)
  val rotation = remember { Animatable(wheelState.targetRotationDeg) }

  LaunchedEffect(wheelState.spinRequestId, wheelState.targetRotationDeg) {
    if (wheelState.spinRequestId > 0 && wheelState.isSpinning) {
      rotation.animateTo(
        targetValue = wheelState.targetRotationDeg,
        animationSpec = tween(durationMillis = 3000, easing = ClubSpinEasing),
      )
      onAnimationFinished()
    } else if (!wheelState.isSpinning) {
      rotation.snapTo(wheelState.targetRotationDeg)
    }
  }

  val hasRolledClub = save.clubId != null
  val winningOption = options.firstOrNull { it.clubId == save.clubId }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_club_wheel_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("club_wheel_back_button"),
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
              isHomeTeam || (hasRolledClub && !wheelState.isSpinning) -> {
                Button(
                  onClick = onContinueClicked,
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
                      .testTag("club_wheel_continue_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_continue),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
              else -> {
                Button(
                  onClick = onSpinClicked,
                  enabled = !hasRolledClub && options.isNotEmpty() && !wheelState.isSaving && !wheelState.isSpinning,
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
                      .testTag("club_wheel_spin_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_spin),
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

        if (isHomeTeam) {
          HomeTeamCard(
            club = assignedClub ?: save.customClub,
            hometown = save.player.hometown,
          )
          (assignedClub ?: save.customClub)?.let { club ->
            val badge =
              remember(club.id, badgeVersion) { ClubBadges.load(context, club.id, club.name, england)?.asImageBitmap() }
            BadgeEditor(
              badge = badge,
              hasCustom = remember(club.id, badgeVersion) { ClubBadges.hasCustom(context, club.id) },
              onPick = { pickBadge(club.id) },
              onReset = {
                ClubBadges.removeCustom(context, club.id)
                badgeVersion++
              },
            )
          }
        } else {
          if (!hasRolledClub && !wheelState.isSpinning) {
            Text(
              text = stringResource(id = R.string.club_wheel_prompt),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }

          if (options.isNotEmpty()) {
            ClubSpinningWheelGraphic(
              options = options,
              rotationDeg = rotation.value,
              badges = badges,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .widthIn(max = 310.dp)
                  .aspectRatio(1f),
            )
          }

          if (wheelState.showResult && hasRolledClub && !wheelState.isSpinning) {
            val resultClubName = assignedClub?.name ?: winningOption?.clubName ?: ""
            val leagueLabel = clubLeagueSubtitle(assignedClub)
            val isLocalWin = winningOption?.isLocal == true

            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.75f)),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("club_wheel_result_card"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = stringResource(id = R.string.club_wheel_result_label),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = resultClubName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TealPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (isLocalWin) {
                    LocalBadge()
                  }
                }
                save.clubId?.let { clubId ->
                  BadgeEditor(
                    badge = badges[clubId],
                    hasCustom = remember(clubId, badgeVersion) { ClubBadges.hasCustom(context, clubId) },
                    onPick = { pickBadge(clubId) },
                    onReset = {
                      ClubBadges.removeCustom(context, clubId)
                      badgeVersion++
                    },
                  )
                }
                Text(
                  text = leagueLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (options.isNotEmpty()) {
            ClubWheelLegend(
              options = options,
              totalWeight = totalWeight,
              badges = badges,
              onPickBadge = pickBadge,
              winningClubId = if (wheelState.showResult && !wheelState.isSpinning) save.clubId else null,
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }
}

@Composable
private fun HomeTeamCard(
  club: ClubDefinition?,
  hometown: String,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.75f)),
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(top = 24.dp)
        .testTag("home_team_card"),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(id = R.string.club_wheel_home_team_title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = club?.name ?: hometown,
        style = MaterialTheme.typography.headlineMedium,
        color = TealPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(id = R.string.club_wheel_local_tier_c),
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = stringResource(id = R.string.club_wheel_home_team_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun ClubWheelLegend(
  options: List<ClubWheelOption>,
  totalWeight: Int,
  badges: Map<String, ImageBitmap>,
  onPickBadge: (String) -> Unit,
  winningClubId: String?,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(id = R.string.club_wheel_legend_header),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "Tap a badge to use your own image.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      options.forEachIndexed { index, option ->
        val sliceColor = ClubSliceColors[index % ClubSliceColors.size]
        val textColor = ClubSliceTextColors[index % ClubSliceTextColors.size]
        val pct = ((option.weight.toFloat() / totalWeight.toFloat()) * 100f).roundToInt()
        val isWinner = option.clubId == winningClubId
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier
                  .size(24.dp)
                  .background(sliceColor, CircleShape)
                  .border(1.dp, if (isWinner) TealPrimary else WheelDivider, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
            }
            Box(
              modifier = Modifier.size(40.dp).clickable { onPickBadge(option.clubId) }.testTag("club_badge_${option.clubId}"),
              contentAlignment = Alignment.Center,
            ) {
              val badge = badges[option.clubId]
              if (badge != null) {
                Image(bitmap = badge, contentDescription = "Change badge for ${option.clubName}", modifier = Modifier.size(36.dp))
              } else {
                Text("+", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Text(
              text = option.clubName,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
                ),
              color = if (isWinner) TealPrimary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (option.isLocal) {
              LocalBadge()
            }
          }
          Text(
            text = "$pct%",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isWinner) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun LocalBadge() {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = TealPrimary.copy(alpha = 0.16f),
    border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.55f)),
  ) {
    Text(
      text = stringResource(id = R.string.club_wheel_local_badge),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = TealPrimary,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun ClubSpinningWheelGraphic(
  options: List<ClubWheelOption>,
  rotationDeg: Float,
  badges: Map<String, ImageBitmap>,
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
        options.forEachIndexed { index, option ->
          drawArc(
            color = ClubSliceColors[index % ClubSliceColors.size],
            startAngle = option.startAngleDeg,
            sweepAngle = option.sweepAngleDeg,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
          )
          drawArc(
            color = WheelDivider,
            startAngle = option.startAngleDeg,
            sweepAngle = option.sweepAngleDeg,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
      }

      // Draw upright slice numbers (1..N) outside the rotation transform.
      val textOffsetY = -(labelPaint.descent() + labelPaint.ascent()) / 2f
      options.forEachIndexed { index, option ->
        val midAngleDeg = option.startAngleDeg + option.sweepAngleDeg / 2f + rotationDeg
        val midAngleRad = Math.toRadians(midAngleDeg.toDouble())
        val labelRadius = if (option.sweepAngleDeg < 28f) radius * 0.72f else radius * 0.62f
        val lx = center.x + (labelRadius * cos(midAngleRad)).toFloat()
        val ly = center.y + (labelRadius * sin(midAngleRad)).toFloat()

        val badge = badges[option.clubId]
        if (badge != null) {
          // Narrow slices get a smaller badge so neighbours don't overlap.
          val wide = (if (option.sweepAngleDeg < 28f) 28.dp else 44.dp).toPx()
          val scale = wide / maxOf(badge.width, badge.height)
          val width = (badge.width * scale).roundToInt()
          val height = (badge.height * scale).roundToInt()
          drawImage(
            image = badge,
            dstOffset = IntOffset((lx - width / 2f).roundToInt(), (ly - height / 2f).roundToInt()),
            dstSize = IntSize(width, height),
          )
          return@forEachIndexed
        }

        labelPaint.color = ClubSliceTextColors[index % ClubSliceTextColors.size].toArgb()
        drawContext.canvas.nativeCanvas.drawText(
          "${index + 1}",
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

      // Fixed top pointer pointing straight down onto the wheel edge.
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

@Composable
private fun clubLeagueSubtitle(club: ClubDefinition?): String {
  if (club == null) return ""
  return when {
    club.nationId == "england" && club.tier == ClubTier.A ->
      stringResource(id = R.string.club_wheel_premier_league)
    club.nationId == "england" && club.tier == ClubTier.B && club.midGroup == 1 ->
      stringResource(id = R.string.club_wheel_championship)
    club.nationId == "england" && club.tier == ClubTier.B && club.midGroup == 2 ->
      stringResource(id = R.string.club_wheel_league_one)
    else -> club.tier.displayName
  }
}

@Composable
private fun BadgeEditor(badge: ImageBitmap?, hasCustom: Boolean, onPick: () -> Unit, onReset: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (badge != null) {
      Image(bitmap = badge, contentDescription = "Club badge", modifier = Modifier.size(64.dp))
    }
    TextButton(onClick = onPick) { Text("Use my own image") }
    if (hasCustom) {
      TextButton(onClick = onReset) { Text("Reset") }
    }
  }
}
