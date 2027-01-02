package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.MatchEngine
import com.example.domain.model.ActiveMatchState
import com.example.domain.model.BIG_MOMENT_TIMER_SECONDS
import com.example.domain.model.ChoiceRisk
import com.example.domain.model.HalfTimeChoice
import com.example.domain.model.MatchMoment
import com.example.domain.model.MatchPhase
import com.example.domain.model.MomentGroup
import com.example.ui.theme.DeltaNegative
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Lightweight, text-only match screen supporting Pre-Match, Live Feed (1x/2x),
 * Context Banner, Half-Time tactical choice, Moments, and Full-Time summary.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchScreen(
  match: ActiveMatchState,
  currentMoment: MatchMoment?,
  contextLine: String?,
  choicePercents: List<Int>,
  choiceStats: List<Int>,
  feedSpeed: Int,
  timerEnabled: Boolean,
  isBusy: Boolean,
  onKickOff: () -> Unit,
  onLiveTick: () -> Unit,
  onHalfTimeChoiceSelected: (HalfTimeChoice) -> Unit,
  onChoiceSelected: (Int) -> Unit,
  onToggleSpeed: () -> Unit,
  onSimRest: () -> Unit,
  onTimerToggled: (Boolean) -> Unit,
  onTimerExpired: () -> Unit,
  onContinueAfterMatch: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val scheduled = match.schedule.getOrNull(match.currentIndex)
  val isBigActive =
    !match.finished &&
      match.phase == MatchPhase.LIVE &&
      scheduled?.isBig == true &&
      currentMoment != null
  val currentMinute =
    when {
      match.finished || match.phase == MatchPhase.FINISHED -> 90
      match.phase == MatchPhase.HALF_TIME -> 45
      match.phase == MatchPhase.PRE_MATCH -> 0
      else -> match.displayMinute.coerceIn(1, 90)
    }

  var secondsLeft by remember(match.matchId, match.currentIndex, timerEnabled) {
    mutableIntStateOf(BIG_MOMENT_TIMER_SECONDS)
  }

  // Live minute ticker: 1x = 250 ms/min, 2x = 125 ms/min; pauses at moments & half time.
  LaunchedEffect(
    match.matchId,
    match.phase,
    currentMoment != null,
    feedSpeed,
    isBusy,
  ) {
    if (match.phase == MatchPhase.LIVE && !match.finished && currentMoment == null && !isBusy) {
      val delayMs = if (feedSpeed == 2) 125L else 250L
      while (true) {
        delay(delayMs)
        onLiveTick()
      }
    }
  }

  // Optional 8-second countdown for big moments.
  LaunchedEffect(match.matchId, match.currentIndex, timerEnabled, isBigActive, isBusy) {
    if (timerEnabled && isBigActive && !isBusy) {
      secondsLeft = BIG_MOMENT_TIMER_SECONDS
      while (secondsLeft > 0) {
        delay(1000L)
        secondsLeft -= 1
      }
      onTimerExpired()
    }
  }

  val liveLogListState = rememberLazyListState()
  LaunchedEffect(match.commentaryLog.size, match.phase) {
    if (match.phase == MatchPhase.LIVE && match.commentaryLog.isNotEmpty()) {
      liveLogListState.scrollToItem(match.commentaryLog.lastIndex)
    }
  }

  val headerTitle = match.competitionName.ifBlank { match.title }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("match_back_button"),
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
              .padding(horizontal = 24.dp, vertical = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (match.finished || match.phase == MatchPhase.FINISHED) {
              Button(
                onClick = onContinueAfterMatch,
                enabled = !isBusy,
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
                    .testTag("match_continue_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_continue),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = onToggleSpeed,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border =
                    BorderStroke(
                      1.dp,
                      if (feedSpeed == 2) MaterialTheme.colorScheme.primary else NavyOutline,
                    ),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      containerColor = MaterialTheme.colorScheme.background,
                      contentColor =
                        if (feedSpeed == 2) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("match_speed_button"),
                ) {
                  Text(
                    text =
                      if (feedSpeed == 2) stringResource(id = R.string.label_match_speed_2x)
                      else stringResource(id = R.string.label_match_speed_1x),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
                OutlinedButton(
                  onClick = onSimRest,
                  enabled = !isBusy,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, NavyOutline),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      containerColor = MaterialTheme.colorScheme.background,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("match_sim_rest_button"),
                ) {
                  Text(
                    text = stringResource(id = R.string.action_sim_rest),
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
      when {
        match.finished || match.phase == MatchPhase.FINISHED -> {
          FullTimeContent(
            match = match,
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp),
          )
        }
        match.phase == MatchPhase.PRE_MATCH -> {
          PreMatchContent(
            match = match,
            timerEnabled = timerEnabled,
            isBusy = isBusy,
            onKickOff = onKickOff,
            onTimerToggled = onTimerToggled,
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp, vertical = 8.dp),
          )
        }
        else -> {
          val strikerLayout =
            if (
              match.phase == MatchPhase.LIVE &&
              currentMoment != null &&
              match.positionGroup == MomentGroup.ATT
            ) {
              StrikerPitchLayouts.layoutFor(currentMoment.id)
            } else {
              null
            }

          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
              ScoreboardHeaderCard(
                match = match,
                displayMinute = currentMinute,
                timerEnabled = timerEnabled,
                showTimerSwitch = match.phase == MatchPhase.LIVE && isBigActive,
                onTimerToggled = onTimerToggled,
              )
            }

            if (match.phase == MatchPhase.HALF_TIME) {
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                HalfTimeCard(
                  match = match,
                  isBusy = isBusy,
                  onHalfTimeChoiceSelected = onHalfTimeChoiceSelected,
                )
              }
            } else if (strikerLayout != null && currentMoment != null) {
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                StrikerPitchView(layout = strikerLayout)
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (contextLine != null) {
                    Surface(
                      shape = MaterialTheme.shapes.small,
                      color = TealContainer,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = contextLine,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = TealOnContainer,
                        modifier =
                          Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("match_context_line"),
                      )
                    }
                  }
                  if (scheduled?.isChained == true && match.momentRatingDeltas.isNotEmpty()) {
                    val lastResult = match.momentRatingDeltas.last()
                    Text(
                      text =
                        stringResource(
                          id = if (lastResult.succeeded) R.string.label_match_last_good else R.string.label_match_last_bad,
                          lastResult.choiceLabel,
                        ),
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = if (lastResult.succeeded) DeltaPositive else DeltaNegative,
                      modifier = Modifier.testTag("match_last_result"),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = currentMoment.situation,
                      style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                      color = MaterialTheme.colorScheme.onBackground,
                      modifier = Modifier.weight(1f).testTag("match_moment_situation"),
                    )
                    if (isBigActive && timerEnabled) {
                      Text(
                        text = stringResource(id = R.string.label_match_timer_countdown_format, secondsLeft),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (secondsLeft <= 3) DeltaNegative else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp).testTag("match_timer_countdown"),
                      )
                    }
                  }
                  StrikerChoiceList(
                    currentMoment = currentMoment,
                    choicePercents = choicePercents,
                    choiceStats = choiceStats,
                    isBusy = isBusy,
                    onChoiceSelected = onChoiceSelected,
                  )
                }
              }
            } else {
              // Non-striker moments keep their existing card; between moments, the match feed takes the pitch's place.
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (currentMoment != null) {
                  MomentDecisionCard(
                    currentMinute = currentMinute,
                    scheduled = scheduled,
                    currentMoment = currentMoment,
                    contextLine = contextLine,
                    choicePercents = choicePercents,
                    choiceStats = choiceStats,
                    lastResult = match.momentRatingDeltas.lastOrNull(),
                    isBigActive = isBigActive,
                    timerEnabled = timerEnabled,
                    secondsLeft = secondsLeft,
                    isBusy = isBusy,
                    onChoiceSelected = onChoiceSelected,
                  )
                }
                Text(
                  text = stringResource(id = R.string.label_match_commentary),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, NavyOutlineSubtle),
                  modifier = Modifier.fillMaxWidth().weight(1f).testTag("match_live_feed"),
                ) {
                  LazyColumn(
                    state = liveLogListState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    itemsIndexed(match.commentaryLog) { idx, entry ->
                      if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
                      val isSubOn = entry.text.startsWith("Subbed on", ignoreCase = true)
                      val isSubOff = entry.text.startsWith("Subbed off", ignoreCase = true)
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(top = if (idx > 0) 6.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                      ) {
                        Text(
                          text = stringResource(id = R.string.label_match_minute_format, entry.minute),
                          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                          if (isSubOn || isSubOff) {
                            Text(
                              text = if (isSubOn) "SUB ON" else "SUB OFF",
                              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                              color = if (isSubOn) DeltaPositive else DeltaNegative,
                            )
                          }
                          Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = logColor(entry.tone),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PreMatchContent(
  match: ActiveMatchState,
  timerEnabled: Boolean,
  isBusy: Boolean,
  onKickOff: () -> Unit,
  onTimerToggled: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strengthLabel =
    MatchEngine.opponentStrengthLabel(match.teamStrength, match.opponentStrength).displayName
  val roleText =
    if (match.isStarterRole) stringResource(id = R.string.label_match_role_starter)
    else stringResource(id = R.string.label_match_role_cameo)

  Column(
    modifier = modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, NavyOutlineSubtle),
      modifier = Modifier.fillMaxWidth().testTag("match_prematch_card"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = match.competitionName.ifBlank { match.title },
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("match_competition_text"),
        )
        Text(
          text =
            stringResource(
              id = R.string.label_match_vs_format,
              match.teamName,
              match.opponentName,
            ),
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("match_teams_text"),
        )
        Surface(
          shape = MaterialTheme.shapes.small,
          color = NavySurfaceElevated,
          border = BorderStroke(1.dp, NavyOutline),
        ) {
          Text(
            text = strengthLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
              Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("match_opponent_label"),
          )
        }
        if (match.tightlyMarked) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = NavySurfaceElevated,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().testTag("match_tightly_marked_banner"),
          ) {
            Text(
              text = stringResource(id = R.string.label_match_tightly_marked),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
        PreMatchStrengthBars(match = match)
        HorizontalDivider(color = NavyOutlineSubtle)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          PreMatchStatColumn(
            label = stringResource(id = R.string.label_match_role),
            value = roleText,
            tag = "match_role_text",
          )
          PreMatchStatColumn(
            label = stringResource(id = R.string.label_form),
            value = match.formAtStart.displayName,
            tag = "match_form_text",
          )
          PreMatchStatColumn(
            label = stringResource(id = R.string.label_energy),
            value = stringResource(id = R.string.label_energy_value_format, match.energyAtStart),
            tag = "match_energy_text",
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(id = R.string.label_match_timer_toggle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Switch(
            checked = timerEnabled,
            onCheckedChange = onTimerToggled,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
              ),
            modifier = Modifier.testTag("match_timer_switch"),
          )
        }
        Button(
          onClick = onKickOff,
          enabled = !isBusy,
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
              .testTag("match_kick_off_button"),
        ) {
          Text(
            text = stringResource(id = R.string.action_kick_off),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }
      }
    }
  }
}

@Composable
private fun PreMatchStrengthBars(match: ActiveMatchState) {
  val teamFill =
    if (match.teamPrimaryColorArgb != 0L) Color(match.teamPrimaryColorArgb.toInt())
    else MaterialTheme.colorScheme.primary
  val oppFill =
    if (match.oppPrimaryColorArgb != 0L) Color(match.oppPrimaryColorArgb.toInt())
    else MaterialTheme.colorScheme.secondary

  Column(
    modifier = Modifier.fillMaxWidth().testTag("match_strength_bars_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    TeamComparisonBarPair(
      metricLabel = stringResource(id = R.string.label_match_attack),
      teamName = match.teamName,
      oppName = match.opponentName,
      teamRating = match.teamAttack,
      oppRating = match.oppAttack,
      teamColor = teamFill,
      oppColor = oppFill,
      teamBarTag = "match_team_attack_bar",
      oppBarTag = "match_opp_attack_bar",
    )
    TeamComparisonBarPair(
      metricLabel = stringResource(id = R.string.label_match_defence),
      teamName = match.teamName,
      oppName = match.opponentName,
      teamRating = match.teamDefence,
      oppRating = match.oppDefence,
      teamColor = teamFill,
      oppColor = oppFill,
      teamBarTag = "match_team_defence_bar",
      oppBarTag = "match_opp_defence_bar",
    )
  }
}

@Composable
private fun TeamComparisonBarPair(
  metricLabel: String,
  teamName: String,
  oppName: String,
  teamRating: Double,
  oppRating: Double,
  teamColor: Color,
  oppColor: Color,
  teamBarTag: String,
  oppBarTag: String,
) {
  val teamFraction = ((teamRating - 1.0) / 19.0).toFloat().coerceIn(0.08f, 1.0f)
  val oppFraction = ((oppRating - 1.0) / 19.0).toFloat().coerceIn(0.08f, 1.0f)
  val trackShape = RoundedCornerShape(6.dp)

  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(
      text = metricLabel,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TeamMetricBarRow(
      clubName = teamName,
      fraction = teamFraction,
      fillColor = teamColor,
      trackShape = trackShape,
      barTag = teamBarTag,
    )
    TeamMetricBarRow(
      clubName = oppName,
      fraction = oppFraction,
      fillColor = oppColor,
      trackShape = trackShape,
      barTag = oppBarTag,
    )
  }
}

@Composable
private fun TeamMetricBarRow(
  clubName: String,
  fraction: Float,
  fillColor: Color,
  trackShape: RoundedCornerShape,
  barTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = clubName,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.38f),
    )
    Box(
      modifier =
        Modifier
          .weight(0.62f)
          .height(10.dp)
          .clip(trackShape)
          .background(NavySurfaceElevated)
          .border(1.dp, NavyOutlineSubtle, trackShape)
          .testTag(barTag),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(fraction)
            .clip(trackShape)
            .background(fillColor),
      )
    }
  }
}

@Composable
private fun PreMatchStatColumn(
  label: String,
  value: String,
  tag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.testTag(tag),
    )
  }
}

@Composable
private fun ScoreboardHeaderCard(
  match: ActiveMatchState,
  displayMinute: Int,
  timerEnabled: Boolean,
  showTimerSwitch: Boolean,
  onTimerToggled: (Boolean) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = match.teamName,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = "${match.teamGoals}  –  ${match.oppGoals}",
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.testTag("match_score_text"),
      )
      Text(
        text = match.opponentName,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
        modifier = Modifier.weight(1f),
      )
    }
    Text(
      text = stringResource(id = R.string.label_match_minute_format, displayMinute),
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.testTag("match_minute_text"),
    )
    val competition = match.competitionName.ifBlank { match.title }
    Text(
      text = "$competition · ${stringResource(id = R.string.label_match_rating_format, match.rating)}",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.testTag("match_rating_text"),
    )
    if (showTimerSwitch) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(id = R.string.label_match_timer_toggle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Switch(
          checked = timerEnabled,
          onCheckedChange = onTimerToggled,
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
              checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
          modifier = Modifier.testTag("match_timer_switch"),
        )
      }
    }
  }
}

@Composable
private fun HalfTimeCard(
  match: ActiveMatchState,
  isBusy: Boolean,
  onHalfTimeChoiceSelected: (HalfTimeChoice) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    modifier = Modifier.fillMaxWidth().testTag("match_half_time_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(id = R.string.label_match_half_time),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text =
          "${stringResource(id = R.string.label_match_score_format, match.teamGoals, match.oppGoals)} · " +
            stringResource(id = R.string.label_match_rating_format, match.rating),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = stringResource(id = R.string.label_match_half_time_prompt),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      HalfTimeOptionButton(
        title = stringResource(id = R.string.label_ht_take_risks),
        subtitle = stringResource(id = R.string.label_ht_take_risks_sub),
        enabled = !isBusy,
        testTag = "match_ht_take_risks",
        onClick = { onHalfTimeChoiceSelected(HalfTimeChoice.TAKE_RISKS) },
      )
      HalfTimeOptionButton(
        title = stringResource(id = R.string.label_ht_play_safe),
        subtitle = stringResource(id = R.string.label_ht_play_safe_sub),
        enabled = !isBusy,
        testTag = "match_ht_play_safe",
        onClick = { onHalfTimeChoiceSelected(HalfTimeChoice.PLAY_SAFE) },
      )
      HalfTimeOptionButton(
        title = stringResource(id = R.string.label_ht_work_harder),
        subtitle = stringResource(id = R.string.label_ht_work_harder_sub),
        enabled = !isBusy,
        testTag = "match_ht_work_harder",
        onClick = { onHalfTimeChoiceSelected(HalfTimeChoice.WORK_HARDER) },
      )
    }
  }
}

@Composable
private fun HalfTimeOptionButton(
  title: String,
  subtitle: String,
  enabled: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, NavyOutline),
    colors =
      ButtonDefaults.outlinedButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StrikerChoiceList(
  currentMoment: MatchMoment,
  choicePercents: List<Int>,
  choiceStats: List<Int>,
  isBusy: Boolean,
  onChoiceSelected: (Int) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    currentMoment.choices.forEachIndexed { idx, choice ->
      val pct = choicePercents.getOrElse(idx) { 50 }
      val riskLabel =
        when (choice.risk) {
          ChoiceRisk.L -> stringResource(id = R.string.label_risk_low)
          ChoiceRisk.M -> stringResource(id = R.string.label_risk_med)
          ChoiceRisk.H -> stringResource(id = R.string.label_risk_high)
        }
      val statValue = choiceStats.getOrNull(idx)?.toString() ?: "-"
      OutlinedButton(
        onClick = { onChoiceSelected(idx) },
        enabled = !isBusy,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, NavyOutlineSubtle),
        colors =
          ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("match_choice_$idx"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = choice.label,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${com.example.domain.logic.CoreAttribute.of(choice.attribute).displayName} $statValue · $riskLabel",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = stringResource(id = R.string.label_match_success_pct_format, pct),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
private fun MomentDecisionCard(
  currentMinute: Int,
  scheduled: com.example.domain.model.ScheduledMatchMoment?,
  currentMoment: MatchMoment,
  contextLine: String?,
  choicePercents: List<Int>,
  choiceStats: List<Int>,
  lastResult: com.example.domain.model.MomentRatingEntry?,
  isBigActive: Boolean,
  timerEnabled: Boolean,
  secondsLeft: Int,
  isBusy: Boolean,
  onChoiceSelected: (Int) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isBigActive) MaterialTheme.colorScheme.primary
          else NavyOutlineSubtle,
      ),
    modifier = Modifier.fillMaxWidth().testTag("match_moment_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (contextLine != null) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = TealContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = contextLine,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = TealOnContainer,
            modifier =
              Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("match_context_line"),
          )
        }
      }
      if (scheduled?.isChained == true && lastResult != null) {
        Text(
          text =
            stringResource(
              id = if (lastResult.succeeded) R.string.label_match_last_good else R.string.label_match_last_bad,
              lastResult.choiceLabel,
            ),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (lastResult.succeeded) DeltaPositive else DeltaNegative,
          modifier = Modifier.testTag("match_last_result"),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val headerLabel =
          when {
            scheduled?.isChained == true && !isBigActive -> stringResource(id = R.string.label_match_follow_up)
            scheduled?.isChained == true -> stringResource(id = R.string.label_match_chained_moment)
            isBigActive -> stringResource(id = R.string.label_match_big_moment)
            else -> stringResource(id = R.string.label_match_minute_format, currentMinute)
          }
        Text(
          text = headerLabel,
          style = MaterialTheme.typography.labelLarge,
          color =
            if (isBigActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isBigActive && timerEnabled) {
          Text(
            text = stringResource(id = R.string.label_match_timer_countdown_format, secondsLeft),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (secondsLeft <= 3) DeltaNegative else MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("match_timer_countdown"),
          )
        }
      }
      Text(
        text = currentMoment.situation,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("match_moment_situation"),
      )
      currentMoment.choices.forEachIndexed { idx, choice ->
        val pct = choicePercents.getOrElse(idx) { 50 }
        val riskLabel =
          when (choice.risk) {
            ChoiceRisk.L -> stringResource(id = R.string.label_risk_low)
            ChoiceRisk.M -> stringResource(id = R.string.label_risk_med)
            ChoiceRisk.H -> stringResource(id = R.string.label_risk_high)
          }
        OutlinedButton(
          onClick = { onChoiceSelected(idx) },
          enabled = !isBusy,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, NavyOutline),
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 50.dp)
              .testTag("match_choice_$idx"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = choice.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${com.example.domain.logic.CoreAttribute.of(choice.attribute).displayName} ${choiceStats.getOrNull(idx) ?: "-"}/25 · $riskLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = stringResource(id = R.string.label_match_success_pct_format, pct),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FullTimeContent(
  match: ActiveMatchState,
  modifier: Modifier = Modifier,
) {
  val isPotm = match.rating >= MatchEngine.POTM_RATING_THRESHOLD
  val isGk = match.positionGroup == MomentGroup.GK

  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ScoreboardHeaderCard(
        match = match,
        displayMinute = 90,
        timerEnabled = false,
        showTimerSwitch = false,
        onTimerToggled = {},
      )
    }
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth().testTag("match_summary_card"),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(id = R.string.label_match_full_time),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            if (isPotm) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = TealContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("match_potm_badge"),
              ) {
                Text(
                  text = stringResource(id = R.string.label_match_potm),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = TealOnContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }
          }

          match.wonByShootout?.let { won ->
            Text(
              text =
                stringResource(
                  id =
                    if (won) R.string.label_match_shootout_win
                    else R.string.label_match_shootout_loss,
                ),
              style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
              color = if (won) DeltaPositive else DeltaNegative,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            PreMatchStatColumn(
              label = stringResource(id = R.string.label_match_stat_goals),
              value = match.goalsScored.toString(),
              tag = "match_stat_goals",
            )
            PreMatchStatColumn(
              label = stringResource(id = R.string.label_match_stat_assists),
              value = match.assists.toString(),
              tag = "match_stat_assists",
            )
            PreMatchStatColumn(
              label =
                if (isGk) stringResource(id = R.string.label_match_stat_saves)
                else stringResource(id = R.string.label_match_stat_tackles),
              value = if (isGk) match.savesMade.toString() else match.tacklesWon.toString(),
              tag = "match_stat_defense",
            )
          }

          Text(
            text =
              "Shots ${match.shots}" +
                " · xA ${String.format(java.util.Locale.US, "%.2f", match.expectedAssists)}" +
                " · Passes ${match.passesCompleted}/${match.passesAttempted}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("match_stat_advanced"),
          )

          Text(
            text = stringResource(id = R.string.label_match_gain_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (match.extraEnergyCost > 0) {
            Text(
              text = stringResource(id = R.string.label_match_work_harder_cost),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          match.injuredDuringMatch?.let { inj ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, RoseErrorBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  stringResource(
                    id = R.string.label_match_injury_format,
                    inj.name,
                    inj.daysRemaining,
                  ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }

    if (match.momentRatingDeltas.isNotEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, NavyOutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("match_moment_ratings_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(id = R.string.label_match_moment_ratings),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            match.momentRatingDeltas.forEachIndexed { idx, entry ->
              if (idx > 0) HorizontalDivider(color = NavyOutlineSubtle)
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (idx > 0) 6.dp else 0.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                  Text(
                    text = "${entry.minute}' · ${entry.situation}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.choiceLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val deltaText = String.format(Locale.US, "%+.2f", entry.ratingDelta)
                Text(
                  text = deltaText,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (entry.ratingDelta >= 0.0) DeltaPositive else DeltaNegative,
                )
              }
            }
          }
        }
      }
    }

    item {
      Text(
        text = stringResource(id = R.string.label_match_commentary),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    itemsIndexed(match.commentaryLog) { idx, entry ->
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, NavyOutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(id = R.string.label_match_minute_format, entry.minute),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = entry.text,
            style = MaterialTheme.typography.bodyMedium,
            color = logColor(entry.tone),
          )
        }
      }
    }
  }
}

@Composable
private fun logColor(tone: Int) =
  when {
    tone > 0 -> DeltaPositive
    tone < 0 -> DeltaNegative
    else -> MaterialTheme.colorScheme.onSurface
  }
