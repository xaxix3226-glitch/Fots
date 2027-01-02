package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.domain.model.AgeGroup
import com.example.domain.model.LeagueFixture
import com.example.domain.model.LeagueSeasonRecord
import com.example.domain.model.LeagueTableEntry
import com.example.domain.model.MIN_STATS_AVG_RATING_MATCHES
import com.example.domain.model.RivalPlayer
import com.example.domain.model.SaveGame
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutlineSubtle
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val NavyBackground = Color(0xFF0F172A)
private val NavySurface = Color(0xFF131D31)
private val NavySurfaceCard = Color(0xFF1E293B)
private val NavyBorder = Color(0xFF243048)
private val TealAccent = Color(0xFF14B8A6)
private val GreenZone = Color(0xFF10B981)
private val RedZone = Color(0xFFEF4444)
private val AmberDraw = Color(0xFFF59E0B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueScreen(
  save: SaveGame,
  selectedTeamKey: String,
  onSelectTeam: (String) -> Unit,
  season: LeagueSeasonRecord?,
  userClubId: String?,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedFixture by remember { mutableStateOf<LeagueFixture?>(null) }
  var selectedPlayer by remember { mutableStateOf<RivalPlayer?>(null) }
  var selectedClubEntry by remember { mutableStateOf<LeagueTableEntry?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }

  val tabs = listOf("Table", "Fixtures", "Player Stats")
  val teamKeys = listOf("U13", "U15", "U16", "U19", "U21", "SENIOR")

  fun teamDisplayName(key: String): String =
    when (key) {
      "SENIOR" -> "Senior"
      else -> key
    }

  fun ordinal(n: Int): String {
    val mod100 = n % 100
    if (mod100 in 11..13) return "${n}th"
    return when (n % 10) {
      1 -> "${n}st"
      2 -> "${n}nd"
      3 -> "${n}rd"
      else -> "${n}th"
    }
  }

  val myTeamKey =
    if (save.proCareer != null || save.signedProContract != null) "SENIOR"
    else save.effectivePlayingAgeGroup.name

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = NavyBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_league_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("league_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = Color.White,
            )
          }
        },
        actions = {
          Box {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.testTag("league_teams_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Club Teams",
                tint = Color.White,
              )
            }
            DropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false },
              modifier = Modifier.background(NavySurfaceCard),
            ) {
              teamKeys.forEach { key ->
                val teamSeason = save.leagueSeasonFor(key)
                val posStr =
                  if (teamSeason != null && userClubId != null) {
                    val idx = teamSeason.table.indexOfFirst { it.clubId == userClubId }
                    if (idx >= 0) ordinal(idx + 1) else "-"
                  } else {
                    "-"
                  }
                val isCurrent = key == selectedTeamKey
                val isMyTeam = key == myTeamKey

                DropdownMenuItem(
                  text = {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column {
                        Text(
                          text = teamDisplayName(key) + if (isMyTeam) " (You)" else "",
                          style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                          ),
                          color = if (isCurrent) TealAccent else Color.White,
                        )
                        Text(
                          text = "Position: $posStr",
                          style = MaterialTheme.typography.labelSmall,
                          color = Color(0xFF94A3B8),
                        )
                      }
                    }
                  },
                  onClick = {
                    onSelectTeam(key)
                    menuExpanded = false
                  },
                )
              }
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBackground),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (season == null) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(24.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier.fillMaxWidth().testTag("league_empty_state"),
          ) {
            Text(
              text = stringResource(id = R.string.label_league_no_season),
              style = MaterialTheme.typography.bodyLarge,
              color = Color(0xFF94A3B8),
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        ) {
          // League Header (e.g. "U15 Academy League", "Matchday 5 of 22")
          val leagueTitle =
            when (selectedTeamKey) {
              "SENIOR" -> season.seasonLabel + " Senior League"
              else -> "$selectedTeamKey Academy League"
            }
          val totalMatchdays =
            if (season.fixtures.isNotEmpty()) season.fixtures.maxOf { it.roundIndex } + 1
            else 22
          val currentMatchday =
            season.fixtures.filter { it.played }.maxOfOrNull { it.roundIndex }?.plus(1) ?: 1

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Text(
              text = leagueTitle,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Matchday $currentMatchday of $totalMatchdays",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF94A3B8),
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Segmented Tabs: Table | Fixtures | Player Stats
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(NavySurface)
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            tabs.forEachIndexed { idx, label ->
              val isSelected = selectedTab == idx
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(38.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (isSelected) Color(0xFF0D9488) else Color.Transparent)
                  .clickable { selectedTab = idx }
                  .testTag("league_tab_$idx"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (isSelected) Color.White else Color(0xFF94A3B8),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          when (selectedTab) {
            0 ->
              LeagueTableTab(
                season = season,
                userClubId = userClubId,
                onClubClick = { selectedClubEntry = it },
              )
            1 ->
              LeagueFixturesTab(
                season = season,
                userClubId = userClubId,
                onFixtureClick = { selectedFixture = it },
              )
            2 ->
              LeagueStatsTab(
                season = season,
                onPlayerClick = { selectedPlayer = it },
              )
          }
        }
      }
    }
  }

  selectedClubEntry?.let { entry ->
    season?.let { s ->
      ClubGoalsDialog(
        entry = entry,
        season = s,
        onDismiss = { selectedClubEntry = null },
      )
    }
  }

  selectedFixture?.let { fx ->
    season?.let { s ->
      FixtureDetailDialog(
        fixture = fx,
        season = s,
        onDismiss = { selectedFixture = null },
      )
    }
  }

  selectedPlayer?.let { p ->
    season?.let { s ->
      PlayerSeasonDialog(
        player = p,
        clubName = s.clubNames[p.teamId] ?: p.teamId,
        onDismiss = { selectedPlayer = null },
      )
    }
  }
}

/**
 * Draws a clean, original shield badge on Compose Canvas.
 */
@Composable
fun ClubShieldBadge(
  clubName: String,
  modifier: Modifier = Modifier,
  badgeColor: Color? = null,
) {
  val initial = clubInitial(clubName)
  val color = badgeColor ?: clubBadgeColor(clubName)

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    val path = Path().apply {
      moveTo(w * 0.12f, h * 0.08f)
      lineTo(w * 0.88f, h * 0.08f)
      lineTo(w * 0.88f, h * 0.55f)
      quadraticTo(w * 0.84f, h * 0.82f, w * 0.50f, h * 0.96f)
      quadraticTo(w * 0.16f, h * 0.82f, w * 0.12f, h * 0.55f)
      close()
    }

    // Shield background fill
    drawPath(path = path, color = color.copy(alpha = 0.22f))
    // Shield border
    drawPath(path = path, color = color, style = Stroke(width = w * 0.08f))

    // Draw initial letter
    val paint = android.graphics.Paint().apply {
      isAntiAlias = true
      textAlign = android.graphics.Paint.Align.CENTER
      textSize = h * 0.44f
      typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
      this.color = android.graphics.Color.WHITE
    }
    val yPos = (h * 0.58f)
    drawContext.canvas.nativeCanvas.drawText(initial, w * 0.5f, yPos, paint)
  }
}

private fun clubInitial(name: String): String {
  val clean = name.trim().removePrefix("AFC ").removePrefix("FC ")
  return clean.firstOrNull()?.uppercase() ?: "C"
}

private fun clubAbbreviation(name: String): String {
  val words = name.split(" ").filter { it.isNotBlank() && it !in setOf("AFC", "FC", "The", "Academy", "Youth") }
  if (words.size >= 3) {
    return words.take(3).joinToString("") { it.take(1) }.uppercase()
  }
  if (words.size == 2) {
    val a = words[0].take(1).uppercase()
    val b = words[1].take(2).uppercase()
    return "$a$b"
  }
  return name.filter { it.isLetter() }.take(3).uppercase().padEnd(3, 'C')
}

private fun shortClubName(name: String): String {
  val words = name.split(" ")
  if (words.size > 1 && words.last() in setOf("Town", "City", "United", "Rovers", "Athletic", "Academy", "Harriers", "Kings", "Wanderers", "Stars")) {
    return words.first()
  }
  return name
}

private fun clubBadgeColor(clubName: String): Color {
  val palette = listOf(
    Color(0xFFE11D48), // Rose Red
    Color(0xFF2563EB), // Royal Blue
    Color(0xFF7C3AED), // Purple
    Color(0xFF059669), // Emerald
    Color(0xFFD97706), // Amber
    Color(0xFF0891B2), // Cyan
    Color(0xFFEA580C), // Orange
    Color(0xFF4F46E5), // Indigo
  )
  val idx = kotlin.math.abs(clubName.hashCode()) % palette.size
  return palette[idx]
}

@Composable
private fun FormPill(result: String) {
  val bg = when (result) {
    "W" -> GreenZone
    "D" -> AmberDraw
    "L" -> RedZone
    else -> Color(0xFF64748B)
  }
  Box(
    modifier = Modifier
      .size(17.dp)
      .clip(CircleShape)
      .background(bg),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = result,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = Color.White,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun NextOpponentBadge(opponentName: String) {
  val letter = opponentName.firstOrNull()?.uppercase() ?: "H"
  val color = clubBadgeColor(opponentName)
  Box(
    modifier = Modifier
      .size(19.dp)
      .clip(CircleShape)
      .background(color.copy(alpha = 0.25f)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = letter,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = color,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun LeagueTableTab(
  season: LeagueSeasonRecord,
  userClubId: String?,
  onClubClick: (LeagueTableEntry) -> Unit,
) {
  val tableScroll = rememberScrollState()
  val totalTeams = season.table.size

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("league_table_list"),
    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    item {
      // Table Header Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(tableScroll)
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TableCell("Pos", 28.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("Club", 120.dp, true, TextAlign.Start, Color(0xFF94A3B8))
        TableCell("Pl", 24.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("W", 22.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("D", 22.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("L", 22.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("GD", 32.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("Pts", 28.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("Form", 104.dp, true, TextAlign.Center, Color(0xFF94A3B8))
        TableCell("Next", 30.dp, true, TextAlign.Center, Color(0xFF94A3B8))
      }
    }

    items(season.table) { row ->
      val pos = season.table.indexOf(row) + 1
      val isTopThree = pos <= 3
      val isBottomTwo = pos >= (totalTeams - 1).coerceAtLeast(1)
      val isUserClub = row.clubId == userClubId

      // Find next opponent for this club
      val nextFixture = season.fixtures.firstOrNull { !it.played && (it.homeClubId == row.clubId || it.awayClubId == row.clubId) }
      val nextOpponentId = nextFixture?.let { if (it.homeClubId == row.clubId) it.awayClubId else it.homeClubId }
      val nextOpponentName = nextOpponentId?.let { season.clubNames[it] } ?: "-"

      val rowBg = when {
        isUserClub -> Color(0xFF162544)
        isTopThree -> Color(0xFF10272B)
        isBottomTwo -> Color(0xFF2B1622)
        else -> NavySurface
      }

      Surface(
        shape = RoundedCornerShape(8.dp),
        color = rowBg,
        border = BorderStroke(
          width = if (isUserClub) 1.dp else 0.5.dp,
          color = if (isUserClub) TealAccent.copy(alpha = 0.6f) else NavyBorder,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onClubClick(row) }
          .testTag("league_table_row_$pos"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Left indicator bar (green top three, red bottom two)
          Box(
            modifier = Modifier
              .width(4.dp)
              .fillMaxHeight()
              .background(
                when {
                  isTopThree -> GreenZone
                  isBottomTwo -> RedZone
                  else -> Color.Transparent
                }
              ),
          )

          Row(
            modifier = Modifier
              .horizontalScroll(tableScroll)
              .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Pos
            TableCell(pos.toString(), 28.dp, false, TextAlign.Center, Color.White)

            // Club (Badge + Abbr + Short Name)
            Row(
              modifier = Modifier
                .width(120.dp)
                .padding(horizontal = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ClubShieldBadge(
                clubName = row.clubName,
                modifier = Modifier.size(24.dp, 28.dp),
              )
              Column(verticalArrangement = Arrangement.Center) {
                Text(
                  text = clubAbbreviation(row.clubName),
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                  ),
                  color = if (isUserClub) TealAccent else Color.White,
                  maxLines = 1,
                )
                Text(
                  text = shortClubName(row.clubName),
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = Color(0xFF94A3B8),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            // Pl, W, D, L
            TableCell(row.played.toString(), 24.dp, false, TextAlign.Center, Color.White)
            TableCell(row.won.toString(), 22.dp, false, TextAlign.Center, Color(0xFFCBD5E1))
            TableCell(row.drawn.toString(), 22.dp, false, TextAlign.Center, Color(0xFFCBD5E1))
            TableCell(row.lost.toString(), 22.dp, false, TextAlign.Center, Color(0xFFCBD5E1))

            // GD
            val gdStr = if (row.goalDifference > 0) "+${row.goalDifference}" else row.goalDifference.toString()
            val gdColor = when {
              row.goalDifference > 0 -> Color(0xFF34D399)
              row.goalDifference < 0 -> Color(0xFFF87171)
              else -> Color(0xFF94A3B8)
            }
            TableCell(gdStr, 32.dp, false, TextAlign.Center, gdColor)

            // Pts
            TableCell(row.points.toString(), 28.dp, true, TextAlign.Center, Color.White)

            // Form (up to 5 pills)
            Row(
              modifier = Modifier
                .width(104.dp)
                .padding(horizontal = 2.dp),
              horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              row.lastFive.forEach { res ->
                FormPill(result = res)
              }
            }

            // Next Opponent Badge
            Box(
              modifier = Modifier.width(30.dp),
              contentAlignment = Alignment.Center,
            ) {
              if (nextOpponentName != "-") {
                NextOpponentBadge(opponentName = nextOpponentName)
              } else {
                Text(
                  text = "-",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF64748B),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TableCell(
  text: String,
  width: androidx.compose.ui.unit.Dp,
  isHeaderOrBold: Boolean,
  align: TextAlign,
  color: Color,
) {
  Text(
    text = text,
    modifier = Modifier.width(width),
    style = if (isHeaderOrBold) {
      MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp)
    } else {
      MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp)
    },
    textAlign = align,
    color = color,
    maxLines = 1,
  )
}

/**
 * Dialog shown when tapping a club row in the table.
 * Displays goals for (GF), goals against (GA), goal difference, and record.
 */
@Composable
private fun ClubGoalsDialog(
  entry: LeagueTableEntry,
  season: LeagueSeasonRecord,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = NavySurfaceCard,
      border = BorderStroke(1.dp, NavyBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        ClubShieldBadge(
          clubName = entry.clubName,
          modifier = Modifier.size(54.dp, 62.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = entry.clubName,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Position: #${season.table.indexOf(entry) + 1} · ${entry.points} Points",
          style = MaterialTheme.typography.bodyMedium,
          color = TealAccent,
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = NavyBorder)
        Spacer(modifier = Modifier.height(16.dp))

        // Goals Breakdown
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Goals For", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = entry.goalsFor.toString(),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFF34D399),
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Goals Against", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = entry.goalsAgainst.toString(),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFFF87171),
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Goal Diff", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            val gdStr = if (entry.goalDifference > 0) "+${entry.goalDifference}" else "${entry.goalDifference}"
            Text(
              text = gdStr,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = NavyBorder)
        Spacer(modifier = Modifier.height(16.dp))

        // Record
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          Text("Played: ${entry.played}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
          Text("Won: ${entry.won}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
          Text("Drawn: ${entry.drawn}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
          Text("Lost: ${entry.lost}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
        }

        Spacer(modifier = Modifier.height(20.dp))
        TextButton(
          onClick = onDismiss,
          colors = ButtonDefaults.textButtonColors(contentColor = TealAccent),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Close", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      }
    }
  }
}

@Composable
private fun LeagueFixturesTab(
  season: LeagueSeasonRecord,
  userClubId: String?,
  onFixtureClick: (LeagueFixture) -> Unit,
) {
  val grouped = remember(season.fixtures) {
    season.fixtures.groupBy { it.roundIndex }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("league_fixtures_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    items(grouped.entries.toList(), key = { it.key }) { (roundIdx, fixtures) ->
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = NavySurface,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          val firstFx = fixtures.first()
          val monthName = monthLabel(firstFx.monthNumber)
          Text(
            text = "Matchday ${roundIdx + 1} · $monthName",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = TealAccent,
            modifier = Modifier.padding(bottom = 8.dp),
          )
          fixtures.forEach { fx ->
            val isUser = fx.homeClubId == userClubId || fx.awayClubId == userClubId
            val homeName = season.clubNames[fx.homeClubId] ?: fx.homeClubId
            val awayName = season.clubNames[fx.awayClubId] ?: fx.awayClubId

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (isUser) Color(0xFF162544) else NavySurfaceCard,
              border = BorderStroke(
                width = if (isUser) 1.dp else 0.5.dp,
                color = if (isUser) TealAccent.copy(alpha = 0.5f) else NavyBorder,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clickable { onFixtureClick(fx) },
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    ClubShieldBadge(clubName = homeName, modifier = Modifier.size(20.dp, 24.dp))
                    Text(
                      text = homeName,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isUser && fx.homeClubId == userClubId) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = if (isUser && fx.homeClubId == userClubId) TealAccent else Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  Text(
                    text = if (fx.played) "${fx.homeGoals} - ${fx.awayGoals}" else "vs",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (fx.played) Color.White else Color(0xFF94A3B8),
                    modifier = Modifier.padding(horizontal = 8.dp),
                  )

                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                  ) {
                    Text(
                      text = awayName,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isUser && fx.awayClubId == userClubId) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = if (isUser && fx.awayClubId == userClubId) TealAccent else Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      textAlign = TextAlign.End,
                    )
                    ClubShieldBadge(clubName = awayName, modifier = Modifier.size(20.dp, 24.dp))
                  }
                }

                if (fx.played && (fx.homeScorers.isNotEmpty() || fx.awayScorers.isNotEmpty())) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = (fx.homeScorers + fx.awayScorers).joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

private fun monthLabel(monthNumber: Int): String =
  when (monthNumber) {
    8 -> "August"
    9 -> "September"
    10 -> "October"
    11 -> "November"
    12 -> "December"
    1 -> "January"
    2 -> "February"
    3 -> "March"
    4 -> "April"
    5 -> "May"
    else -> "Month $monthNumber"
  }

@Composable
private fun LeagueStatsTab(
  season: LeagueSeasonRecord,
  onPlayerClick: (RivalPlayer) -> Unit,
) {
  val topScorers = remember(season.allPlayers) {
    season.allPlayers.filter { it.goals > 0 }.sortedByDescending { it.goals }.take(5)
  }
  val topAssists = remember(season.allPlayers) {
    season.allPlayers.filter { it.assists > 0 }.sortedByDescending { it.assists }.take(5)
  }
  val topRatings = remember(season.allPlayers) {
    season.allPlayers.filter { it.appearances >= MIN_STATS_AVG_RATING_MATCHES }
      .sortedByDescending { it.averageRating }.take(5)
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("league_stats_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      StatsCategoryCard(
        title = "Top Goalscorers",
        metricLabel = "Goals",
        players = topScorers,
        metricValue = { "${it.goals}" },
        clubNames = season.clubNames,
        onPlayerClick = onPlayerClick,
      )
    }
    item {
      StatsCategoryCard(
        title = "Top Playmakers",
        metricLabel = "Assists",
        players = topAssists,
        metricValue = { "${it.assists}" },
        clubNames = season.clubNames,
        onPlayerClick = onPlayerClick,
      )
    }
    item {
      StatsCategoryCard(
        title = "Highest Rated",
        metricLabel = "Avg Rating",
        players = topRatings,
        metricValue = { String.format(Locale.US, "%.2f", it.averageRating) },
        clubNames = season.clubNames,
        onPlayerClick = onPlayerClick,
      )
    }
  }
}

@Composable
private fun StatsCategoryCard(
  title: String,
  metricLabel: String,
  players: List<RivalPlayer>,
  metricValue: (RivalPlayer) -> String,
  clubNames: Map<String, String>,
  onPlayerClick: (RivalPlayer) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = NavySurface,
    border = BorderStroke(1.dp, NavyBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
        Text(
          text = metricLabel,
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF94A3B8),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      if (players.isEmpty()) {
        Text(
          text = "No stats recorded yet.",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF64748B),
          modifier = Modifier.padding(vertical = 8.dp),
        )
      } else {
        players.forEachIndexed { idx, p ->
          val clubName = clubNames[p.teamId] ?: p.teamId
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onPlayerClick(p) }
              .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${idx + 1}.",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = if (idx == 0) TealAccent else Color(0xFF94A3B8),
              modifier = Modifier.width(24.dp),
            )
            ClubShieldBadge(clubName = clubName, modifier = Modifier.size(20.dp, 24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = p.name + if (p.isUser) " (You)" else "",
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = if (p.isUser) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (p.isUser) TealAccent else Color.White,
                maxLines = 1,
              )
              Text(
                text = clubName,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
                maxLines = 1,
              )
            }
            Text(
              text = metricValue(p),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }
          if (idx < players.lastIndex) {
            HorizontalDivider(color = NavyBorder.copy(alpha = 0.5f))
          }
        }
      }
    }
  }
}

@Composable
private fun FixtureDetailDialog(
  fixture: LeagueFixture,
  season: LeagueSeasonRecord,
  onDismiss: () -> Unit,
) {
  val homeName = season.clubNames[fixture.homeClubId] ?: fixture.homeClubId
  val awayName = season.clubNames[fixture.awayClubId] ?: fixture.awayClubId

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = NavySurfaceCard,
      border = BorderStroke(1.dp, NavyBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "Matchday ${fixture.roundIndex + 1}",
          style = MaterialTheme.typography.labelLarge,
          color = TealAccent,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ClubShieldBadge(clubName = homeName, modifier = Modifier.size(44.dp, 50.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = homeName,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              textAlign = TextAlign.Center,
              modifier = Modifier.width(100.dp),
              maxLines = 2,
            )
          }

          Text(
            text = if (fixture.played) "${fixture.homeGoals} - ${fixture.awayGoals}" else "vs",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ClubShieldBadge(clubName = awayName, modifier = Modifier.size(44.dp, 50.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = awayName,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              textAlign = TextAlign.Center,
              modifier = Modifier.width(100.dp),
              maxLines = 2,
            )
          }
        }

        if (fixture.played) {
          Spacer(modifier = Modifier.height(16.dp))
          HorizontalDivider(color = NavyBorder)
          Spacer(modifier = Modifier.height(12.dp))

          if (fixture.homeScorers.isNotEmpty()) {
            Text(
              text = "$homeName goals: " + fixture.homeScorers.joinToString(", "),
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFCBD5E1),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          if (fixture.awayScorers.isNotEmpty()) {
            Text(
              text = "$awayName goals: " + fixture.awayScorers.joinToString(", "),
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFCBD5E1),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        Spacer(modifier = Modifier.height(20.dp))
        TextButton(
          onClick = onDismiss,
          colors = ButtonDefaults.textButtonColors(contentColor = TealAccent),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Close", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      }
    }
  }
}

@Composable
private fun PlayerSeasonDialog(
  player: RivalPlayer,
  clubName: String,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = NavySurfaceCard,
      border = BorderStroke(1.dp, NavyBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        ClubShieldBadge(clubName = clubName, modifier = Modifier.size(44.dp, 50.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = player.name + if (player.isUser) " (You)" else "",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "${player.position.name} · $clubName",
          style = MaterialTheme.typography.bodyMedium,
          color = TealAccent,
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = NavyBorder)
        Spacer(modifier = Modifier.height(16.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          StatColumn("Appearances", "${player.appearances}")
          StatColumn("Goals", "${player.goals}")
          StatColumn("Assists", "${player.assists}")
          StatColumn("Avg Rating", String.format(Locale.US, "%.2f", player.averageRating))
        }

        Spacer(modifier = Modifier.height(20.dp))
        TextButton(
          onClick = onDismiss,
          colors = ButtonDefaults.textButtonColors(contentColor = TealAccent),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Close", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      }
    }
  }
}

@Composable
private fun StatColumn(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
    Spacer(modifier = Modifier.height(4.dp))
    Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
  }
}
