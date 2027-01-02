package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.domain.logic.Currency
import com.example.domain.logic.GameCalendar
import com.example.domain.logic.InboxEngine
import com.example.domain.logic.ProCareerEngine
import com.example.domain.logic.Stage7Engine
import com.example.domain.logic.StartingWheel
import com.example.domain.model.AcademyLeague
import com.example.domain.model.ClubDefinition
import com.example.domain.model.EnergyBand
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.SCHOOL_END_AGE
import com.example.domain.model.SaveGame
import com.example.ui.theme.EnergyGreen
import com.example.ui.theme.EnergyRed
import com.example.ui.theme.EnergyTrack
import com.example.ui.theme.EnergyYellow
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.RoseErrorBorder
import com.example.ui.theme.TealRowHighlight
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun CareerScreen(
  save: SaveGame,
  currentClub: ClubDefinition?,
  isBusy: Boolean,
  errorMessage: String?,
  onPlanClicked: () -> Unit,
  onAttributesClicked: () -> Unit,
  onTournamentsClicked: () -> Unit,
  onJobsClicked: () -> Unit,
  onOpportunitiesClicked: () -> Unit,
  onViewSummaryClicked: () -> Unit,
  onPlayMonthClicked: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  parentClub: ClubDefinition? = null,
  league: AcademyLeague? = null,
  unplayedDrillPrompt: UnplayedDrillPrompt? = null,
  onSeasonClicked: () -> Unit = onAttributesClicked,
  onMessagesClicked: () -> Unit = {},
  onShopClicked: () -> Unit = {},
  onTrophiesClicked: () -> Unit = {},
  onLeagueTableClicked: () -> Unit = {},
  onRelationshipsClicked: () -> Unit = {},
  onPlayersClicked: () -> Unit = {},
  onPlayPromptedDrill: () -> Unit = {},
  onSkipPromptedDrill: () -> Unit = {},
  onDismissDrillPrompt: () -> Unit = {},
) {
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  BackHandler(enabled = drawerState.isOpen) {
    scope.launch { drawerState.close() }
  }
  BackHandler(enabled = !drawerState.isOpen, onBack = onBack)

  val player = save.player
  val pro = save.proCareer
  val isPro = pro != null
  val startingPlace = player.academyTier?.let { StartingWheel.sliceFor(it).fullLabel }.orEmpty()
  val monthYear =
    if (pro != null) ProCareerEngine.periodLabel(player.gameDate, pro.currentWeek)
    else GameCalendar.formatMonthYear(player.gameDate)
  val teamLabel =
    when {
      pro != null ->
        when {
          pro.isFreeAgent -> stringResource(id = R.string.label_pro_free_agent)
          currentClub != null -> currentClub.name
          else -> stringResource(id = R.string.label_pro_free_agent)
        }
      currentClub != null -> "${currentClub.name} ${save.effectivePlayingAgeGroup.displayName}"
      else -> startingPlace.ifBlank { stringResource(id = R.string.label_club_none) }
    }
  val activeInjuries = player.injuries.filter { it.daysRemaining > 0 }
  val inSchool = !isPro && player.age < SCHOOL_END_AGE
  val canSeeJobs = !isPro && player.age >= JOB_MIN_AGE
  val hasActiveTournament = !isPro && save.activeTournament != null && !save.activeTournament.finished
  val hasOpenTrials =
    !isPro &&
      (save.openTrials.isNotEmpty() ||
        save.trialInvites.isNotEmpty() ||
        save.activeTrial != null ||
        save.proContractOffer != null)
  val hasOpenTournaments = !isPro && (save.tournamentOffers.isNotEmpty() || hasActiveTournament)
  val unreadCount = InboxEngine.totalUnreadCount(save)
  val unreadPreview = remember(save) { latestUnreadPreviewFor(save) }
  val thisMonth = remember(save) { thisMonthSummaryFor(save) }
  val nextMatch = remember(save, currentClub, league) { nextMatchSummaryFor(save, currentClub, league) }
  val tableRows =
    remember(league, save.leagueSeason, currentClub) {
      val source = league?.table?.takeIf { it.isNotEmpty() } ?: save.leagueSeason?.table.orEmpty()
      leagueWindowFor(source, currentClub?.id)
    }

  val hasPendingPlay =
    save.activeScenario != null ||
      save.activeTournamentMatch != null ||
      save.activeAcademyWeekRun?.pendingMatch != null ||
      save.activeMonthRun?.pendingMatch != null ||
      pro?.activeWeekRun?.pendingMatch != null
  val primaryLabel =
    when {
      pro?.careerCompletedAt23 == true -> "Summary"
      hasPendingPlay -> "Resume"
      else -> "Continue"
    }

  ModalNavigationDrawer(
    drawerState = drawerState,
    modifier = modifier.fillMaxSize(),
    drawerContent = {
      HomeDrawerContent(
        save = save,
        currentClub = currentClub,
        parentClub = parentClub,
        teamLabel = teamLabel,
        unreadCount = unreadCount,
        inSchool = inSchool,
        canSeeJobs = canSeeJobs,
        hasActiveTournament = hasActiveTournament,
        isBusy = isBusy,
        onNavigate = { action ->
          scope.launch { drawerState.close() }
          action()
        },
        onAttributesClicked = onAttributesClicked,
        onPlanClicked = onPlanClicked,
        onMessagesClicked = onMessagesClicked,
        onShopClicked = onShopClicked,
        onPlayersClicked = onPlayersClicked,
        onLeagueTableClicked = onLeagueTableClicked,
        onRelationshipsClicked = onRelationshipsClicked,
        onTournamentsClicked = onTournamentsClicked,
        onJobsClicked = onJobsClicked,
        onOpportunitiesClicked = onOpportunitiesClicked,
        onTrophiesClicked = onTrophiesClicked,
        onViewSummaryClicked = onViewSummaryClicked,
        onBack = onBack,
      )
    },
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize().testTag("career_home_screen"),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 560.dp)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Top compact header: menu, name, position/age/team, month, Continue
          Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IconButton(
              onClick = { scope.launch { drawerState.open() } },
              modifier = Modifier.testTag("career_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Open menu",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
              Text(
                text = player.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("career_player_name"),
              )
              Text(
                text = "${player.position.name} · ${player.age} · $teamLabel",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("career_starting_place"),
              )
              Text(
                text = monthYear,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("career_month_year"),
              )
            }

            Button(
              onClick = if (pro?.careerCompletedAt23 == true) onViewSummaryClicked else onPlayMonthClicked,
              enabled = !isBusy,
              shape = RoundedCornerShape(10.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("career_play_month_button"),
            ) {
              Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
              )
            }
          }

          if (errorMessage != null) {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, RoseErrorBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          // 1. Status card: Energy, Morale, Form, Coach trust
          CompactHomeCard(
            onClick = onAttributesClicked,
            enabled = !isBusy,
            testTag = "career_status_card",
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              CompactStatColumn(
                label = "Energy",
                value = "${player.energy}",
                valueColor = energyColorFor(player.energy),
                testTag = "career_energy_value",
                modifier = Modifier.weight(1f),
              )
              CompactStatColumn(
                label = "Morale",
                value = moraleLabelFor(player.happiness),
                testTag = "career_morale_value",
                modifier = Modifier.weight(1f),
              )
              CompactStatColumn(
                label = "Form",
                value = formDisplayFor(save),
                testTag = "career_form_value",
                modifier = Modifier.weight(1f),
              )
              CompactStatColumn(
                label = "Coach trust",
                value = if (currentClub != null) "${save.coachTrust}" else "-",
                testTag = "career_coach_trust",
                modifier = Modifier.weight(1f),
              )
            }
          }

          // 2. This month card -> opens Planner
          CompactHomeCard(
            onClick = onPlanClicked,
            enabled = !isBusy && pro?.careerCompletedAt23 != true,
            testTag = "career_this_month_card",
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                CardEyebrow("This month")
                Text(
                  text = thisMonth.title,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = thisMonth.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open planner",
                tint = TextSecondary,
              )
            }
          }

          // 3. Next match card -> resumes pending match or opens League table
          CompactHomeCard(
            onClick = {
              when {
                nextMatch.isPendingPlay -> onPlayMonthClicked()
                currentClub != null && !isPro -> onLeagueTableClicked()
                hasOpenTournaments -> onTournamentsClicked()
                else -> onPlanClicked()
              }
            },
            enabled = !isBusy,
            testTag = "career_next_match_card",
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                CardEyebrow("Next match")
                Text(
                  text = nextMatch.headline,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = nextMatch.competition,
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (nextMatch.lastFive.isNotEmpty()) {
                Text(
                  text = nextMatch.lastFive.toCharArray().joinToString(" "),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          // 4. Inbox card (ONLY when unread)
          if (unreadCount > 0) {
            CompactHomeCard(
              onClick = onMessagesClicked,
              enabled = !isBusy,
              testTag = "career_messages_button",
            ) {
              CardEyebrow("Inbox · $unreadCount unread")
              Text(
                text = unreadPreview ?: "$unreadCount new message(s)",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // 5. League card (me and the teams around me)
          if (tableRows.isNotEmpty()) {
            CompactHomeCard(
              onClick = onLeagueTableClicked,
              enabled = !isBusy,
              testTag = "career_league_card",
            ) {
              CardEyebrow("League")
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                tableRows.forEach { row ->
                  val rowBg = if (row.isMe) TealRowHighlight else Color.Transparent
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(rowBg)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "${row.rank}. ${row.clubName}",
                      style =
                        MaterialTheme.typography.bodySmall.copy(
                          fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Normal,
                        ),
                      color = if (row.isMe) MaterialTheme.colorScheme.onSurface else TextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "${row.points}",
                      style =
                        MaterialTheme.typography.bodySmall.copy(
                          fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Medium,
                        ),
                      color = if (row.isMe) MaterialTheme.colorScheme.onSurface else TextSecondary,
                    )
                  }
                }
              }
            }
          }

          // 6. Season card (Apps, Goals, Assists) -> opens Player ID Career tab
          CompactHomeCard(
            onClick = onSeasonClicked,
            enabled = !isBusy,
            testTag = "career_season_card",
          ) {
            CardEyebrow("Season")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              CompactStatColumn(
                label = "Apps",
                value = "${save.seasonTally.appearances}",
                testTag = "career_season_apps",
                modifier = Modifier.weight(1f),
              )
              CompactStatColumn(
                label = "Goals",
                value = "${save.seasonTally.goals}",
                testTag = "career_season_goals",
                modifier = Modifier.weight(1f),
              )
              CompactStatColumn(
                label = "Assists",
                value = "${save.seasonTally.assists}",
                testTag = "career_season_assists",
                modifier = Modifier.weight(1f),
              )
            }
          }

          // 7. Trials card (only when open)
          if (hasOpenTrials) {
            val trialsLine =
              when {
                save.proContractOffer != null -> "Pro contract offer: ${save.proContractOffer.clubName}"
                save.activeTrial != null -> "Trial in progress: ${save.activeTrial.clubName}"
                save.trialInvites.isNotEmpty() -> "${save.trialInvites.size} trial invite(s) waiting"
                else -> "${save.openTrials.size} open trial(s) available"
              }
            CompactHomeCard(
              onClick = onOpportunitiesClicked,
              enabled = !isBusy,
              testTag = "career_trials_card",
            ) {
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  CardEyebrow("Trials")
                  Text(
                    text = trialsLine,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Open trials",
                  tint = TextSecondary,
                )
              }
            }
          }

          // 8. Tournaments card (only when open)
          if (hasOpenTournaments) {
            val tournamentLine =
              if (hasActiveTournament) {
                "Resume ${save.activeTournament.name}"
              } else {
                "${save.tournamentOffers.size} open tournament(s)"
              }
            CompactHomeCard(
              onClick = onTournamentsClicked,
              enabled = !isBusy,
              testTag = "career_tournaments_card",
            ) {
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  CardEyebrow("Tournaments")
                  Text(
                    text = tournamentLine,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Open tournaments",
                  tint = TextSecondary,
                )
              }
            }
          }

          // Active injury warning (hidden when healthy)
          if (activeInjuries.isNotEmpty()) {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, RoseErrorBorder),
              modifier = Modifier.fillMaxWidth().testTag("career_injury_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(id = R.string.label_injury_status_header),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                activeInjuries.forEach { injury ->
                  Text(
                    text = stringResource(id = R.string.label_injury_days_format, injury.name, injury.daysRemaining),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (unplayedDrillPrompt != null) {
    AlertDialog(
      onDismissRequest = onDismissDrillPrompt,
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = "Unplayed drill",
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        val count = unplayedDrillPrompt.allUnplayedSlots.size
        val body =
          if (count > 1) {
            "You haven't played ${unplayedDrillPrompt.drillType.displayName} (and ${count - 1} more drill) this month. Play now or skip to continue?"
          } else {
            "You haven't played ${unplayedDrillPrompt.drillType.displayName} Lv ${unplayedDrillPrompt.level} this month. Play now or skip to continue?"
          }
        Text(
          text = body,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      dismissButton = {
        TextButton(
          onClick = onSkipPromptedDrill,
          modifier = Modifier.testTag("drill_prompt_skip_button"),
        ) {
          Text("Skip", color = TextSecondary)
        }
      },
      confirmButton = {
        Button(
          onClick = onPlayPromptedDrill,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.testTag("drill_prompt_play_button"),
        ) {
          Text("Play")
        }
      },
    )
  }
}

@Composable
private fun HomeDrawerContent(
  save: SaveGame,
  currentClub: ClubDefinition?,
  parentClub: ClubDefinition?,
  teamLabel: String,
  unreadCount: Int,
  inSchool: Boolean,
  canSeeJobs: Boolean,
  hasActiveTournament: Boolean,
  isBusy: Boolean,
  onNavigate: (() -> Unit) -> Unit,
  onAttributesClicked: () -> Unit,
  onPlanClicked: () -> Unit,
  onMessagesClicked: () -> Unit,
  onShopClicked: () -> Unit,
  onPlayersClicked: () -> Unit,
  onLeagueTableClicked: () -> Unit,
  onRelationshipsClicked: () -> Unit,
  onTournamentsClicked: () -> Unit,
  onJobsClicked: () -> Unit,
  onOpportunitiesClicked: () -> Unit,
  onTrophiesClicked: () -> Unit,
  onViewSummaryClicked: () -> Unit,
  onBack: () -> Unit,
) {
  val player = save.player
  val pro = save.proCareer
  val isPro = pro != null
  val itemColors =
    NavigationDrawerItemDefaults.colors(
      unselectedContainerColor = Color.Transparent,
      unselectedTextColor = MaterialTheme.colorScheme.onSurface,
    )

  ModalDrawerSheet(
    drawerContainerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.width(292.dp).testTag("career_drawer"),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxHeight()
          .statusBarsPadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = player.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        val sub =
          if (isPro && currentClub != null) {
            "${currentClub.name} · ${Stage7Engine.divisionLabel(currentClub)}"
          } else {
            teamLabel
          }
        Text(text = sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Text(
          text =
            "Money ${Currency.formatEuro(player.money)}" +
              (if (inSchool) " · School ${player.school}" else "") +
              (if (!isPro && currentClub != null) " · Harmony ${save.teammateHarmony}" else ""),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
        if (pro != null && !pro.isFreeAgent) {
          val loanText = parentClub?.let { " · Loan from ${it.name}" }.orEmpty()
          Text(
            text = "${pro.role.displayName} · Until ${pro.contractEndYear}$loanText",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
        if (save.academyWarningActive) {
          Text(
            text = stringResource(id = R.string.label_academy_warning_badge),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        if (save.proPromiseClubId != null && save.signedProContract == null) {
          Text(
            text = stringResource(id = R.string.label_promise_badge),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      HorizontalDivider(color = NavyOutlineSubtle, modifier = Modifier.padding(vertical = 6.dp))

      DrawerLink("Player ID", !isBusy, "drawer_attributes", itemColors) { onNavigate(onAttributesClicked) }
      DrawerLink(
        label = "Planner",
        enabled = !isBusy && pro?.careerCompletedAt23 != true,
        tag = "drawer_planner",
        colors = itemColors,
      ) { onNavigate(onPlanClicked) }
      DrawerLink(
        label = if (unreadCount > 0) "Inbox ($unreadCount)" else "Inbox",
        enabled = !isBusy,
        tag = "drawer_inbox",
        colors = itemColors,
      ) { onNavigate(onMessagesClicked) }
      DrawerLink(
        label = "Shop · ${Currency.formatEuro(player.money)}",
        enabled = !isBusy,
        tag = "drawer_shop",
        colors = itemColors,
      ) { onNavigate(onShopClicked) }

      if (currentClub != null) {
        DrawerLink("Players", !isBusy, "career_players_button", itemColors) { onNavigate(onPlayersClicked) }
      }
      if (!isPro && currentClub != null) {
        DrawerLink("League table", !isBusy, "drawer_league", itemColors) { onNavigate(onLeagueTableClicked) }
        DrawerLink("Relationships", !isBusy, "drawer_relationships", itemColors) { onNavigate(onRelationshipsClicked) }
      }
      if (!isPro) {
        DrawerLink(
          label = if (hasActiveTournament) "Resume tournament" else "Tournaments",
          enabled = !isBusy,
          tag = "drawer_tournaments",
          colors = itemColors,
        ) { onNavigate(onTournamentsClicked) }
        if (canSeeJobs) {
          DrawerLink("Jobs", !isBusy, "drawer_jobs", itemColors) { onNavigate(onJobsClicked) }
        }
        DrawerLink("Trials & opportunities", !isBusy, "drawer_opportunities", itemColors) { onNavigate(onOpportunitiesClicked) }
      }
      DrawerLink("Trophies", !isBusy, "drawer_trophies", itemColors) { onNavigate(onTrophiesClicked) }
      if (save.signedProContract != null) {
        DrawerLink("Contract summary", !isBusy, "drawer_summary", itemColors) { onNavigate(onViewSummaryClicked) }
      }

      Spacer(modifier = Modifier.height(6.dp))
      HorizontalDivider(color = NavyOutlineSubtle, modifier = Modifier.padding(vertical = 4.dp))
      DrawerLink("Title screen", true, "career_back_button", itemColors) { onNavigate(onBack) }
    }
  }
}

@Composable
private fun DrawerLink(
  label: String,
  enabled: Boolean,
  tag: String,
  colors: androidx.compose.material3.NavigationDrawerItemColors,
  onClick: () -> Unit,
) {
  NavigationDrawerItem(
    label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
    selected = false,
    onClick = { if (enabled) onClick() },
    colors = colors,
    modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
  )
}

@Composable
private fun CompactHomeCard(
  onClick: () -> Unit,
  enabled: Boolean,
  testTag: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      content = content,
    )
  }
}

@Composable
private fun CardEyebrow(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
private fun CompactStatColumn(
  label: String,
  value: String,
  testTag: String,
  modifier: Modifier = Modifier,
  valueColor: Color = Color.Unspecified,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = TextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = if (valueColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.testTag(testTag),
    )
  }
}

fun energyColorFor(energy: Int): Color =
  when (EnergyBand.fromEnergy(energy)) {
    EnergyBand.GREEN -> EnergyGreen
    EnergyBand.YELLOW -> EnergyYellow
    EnergyBand.RED -> EnergyRed
  }

@Composable
fun EnergyBar(
  energy: Int,
  modifier: Modifier = Modifier,
) {
  val fraction = (energy.coerceIn(0, 100) / 100f)
  val fillColor = energyColorFor(energy)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(14.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(EnergyTrack),
  ) {
    if (fraction > 0f) {
      Box(
        modifier =
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(fraction)
            .clip(RoundedCornerShape(7.dp))
            .background(fillColor),
      )
    }
  }
}
