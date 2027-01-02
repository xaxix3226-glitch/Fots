package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.CoreAttribute
import com.example.domain.logic.Currency
import com.example.domain.logic.KeyAttributes
import com.example.domain.model.ClubPlayer
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.Player
import com.example.domain.model.PlayerTally
import com.example.domain.model.Position
import com.example.domain.model.SaveGame
import com.example.domain.model.TrophyKind
import com.example.ui.theme.DeltaPositive
import com.example.ui.theme.NavyOutlineSubtle
import java.util.Locale

private enum class ProfileTab(val title: String) {
  OVERVIEW("Overview"),
  CAREER("Career"),
  HONOURS("Honours"),
}

private val SECTION_COLORS =
  mapOf(
    "Goalkeeping" to Color(0xFF2DD4BF),
    "Technical" to Color(0xFFF28B82),
    "Mental" to Color(0xFFA78BFA),
    "Physical" to Color(0xFF60A5FA),
  )

/**
 * Player ID: identity card with attribute, career and honours tabs.
 * Never shows hidden progress, growth rate, scout visibility, or overall rating.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttributesScreen(
  player: Player,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  save: SaveGame? = null,
  clubPlayer: ClubPlayer? = null,
  initialTabIndex: Int = 0,
) {
  BackHandler(onBack = onBack)

  val defaultTab = ProfileTab.entries.getOrElse(initialTabIndex) { ProfileTab.OVERVIEW }
  var tab by rememberSaveable(clubPlayer?.id, initialTabIndex) { mutableStateOf(defaultTab) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Player ID",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("attributes_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (clubPlayer != null) {
          IdentityCard(
            initials = clubPlayer.initials,
            fullName = clubPlayer.name,
            nationalityId = clubPlayer.nationalityId,
            age = clubPlayer.age,
            position = clubPlayer.position,
            archetypeId = clubPlayer.archetypeId,
            marketValue = clubPlayer.marketValue,
            familySummary = "",
          )
        } else {
          IdentityCard(
            initials = (player.firstName.take(1) + player.lastName.take(1)).uppercase(Locale.US),
            fullName = player.name,
            nationalityId = player.nationalityId,
            age = player.age,
            position = player.position,
            archetypeId = player.archetypeId,
            marketValue = save?.marketValue ?: 0L,
            familySummary = save?.relationships?.familySummary.orEmpty(),
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProfileTab.entries.forEach { entry ->
            val selected = entry == tab
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { tab = entry }.testTag("profile_tab_${entry.name.lowercase()}"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        when (tab) {
          ProfileTab.OVERVIEW ->
            if (clubPlayer != null) {
              OverviewAttributes(
                position = clubPlayer.position,
                attributes = clubPlayer.attributes,
                baseline = clubPlayer.seasonBaseline,
              )
            } else {
              OverviewAttributes(
                position = player.position,
                attributes = player.attributes,
                baseline = save?.attributeBaseline?.values.orEmpty(),
              )
            }
          ProfileTab.CAREER ->
            if (clubPlayer != null) {
              ClubPlayerCareer(clubPlayer)
            } else {
              Career(save)
            }
          ProfileTab.HONOURS ->
            if (clubPlayer != null) {
              Honours(null)
            } else {
              Honours(save)
            }
        }
      }
    }
  }
}

internal fun prettyId(id: String): String =
  id.split('_', '-').joinToString(" ") { part -> part.replaceFirstChar { it.uppercase(Locale.US) } }

@Composable
internal fun ProfileCard(content: @Composable ColumnScope.() -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyOutlineSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
  }
}

@Composable
private fun IdentityCard(
  initials: String,
  fullName: String,
  nationalityId: String,
  age: Int,
  position: Position,
  archetypeId: String,
  marketValue: Long,
  familySummary: String = "",
) {
  ProfileCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Box(
        modifier = Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initials,
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = fullName,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${prettyId(nationalityId)} · Age $age",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val roleLine =
          if (archetypeId.isNotBlank()) "${position.name} · ${prettyId(archetypeId)}"
          else position.name
        Text(
          text = roleLine,
          style = MaterialTheme.typography.titleMedium,
          color = DeltaPositive,
        )
        if (marketValue > 0L) {
          Text(
            text = "Market value: ${Currency.formatMarketValue(marketValue)}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("profile_market_value"),
          )
        }
        if (familySummary.isNotBlank()) {
          Text(
            text = "Family: $familySummary",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

/** Where a position sits on an upright pitch: x from the left, y from the opponents' goal line. */
private fun pitchSpot(position: Position): Pair<Float, Float> =
  when (position) {
    Position.GK -> 0.5f to 0.93f
    Position.CB -> 0.5f to 0.77f
    Position.LB -> 0.15f to 0.74f
    Position.RB -> 0.85f to 0.74f
    Position.CDM -> 0.5f to 0.64f
    Position.CM -> 0.5f to 0.5f
    Position.CAM -> 0.5f to 0.36f
    Position.LM -> 0.15f to 0.5f
    Position.RM -> 0.85f to 0.5f
    Position.LW -> 0.18f to 0.24f
    Position.RW -> 0.82f to 0.24f
    Position.ST -> 0.5f to 0.15f
  }

@Composable
private fun PositionPitch(position: Position) {
  ProfileCard {
    Text("Position", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      Canvas(modifier = Modifier.width(150.dp).height(200.dp)) {
        val line = Stroke(width = 2.dp.toPx())
        val color = Color(0xFF52708F)
        drawRoundRect(color = color, cornerRadius = CornerRadius(8.dp.toPx()), style = line)
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), line.width)
        drawCircle(color, radius = size.width * 0.14f, style = line)
        val box = Size(size.width * 0.55f, size.height * 0.16f)
        drawRect(color, Offset((size.width - box.width) / 2, 0f), box, style = line)
        drawRect(color, Offset((size.width - box.width) / 2, size.height - box.height), box, style = line)
        val (x, y) = pitchSpot(position)
        val spot = Offset(size.width * x, size.height * y)
        drawCircle(DeltaPositive.copy(alpha = 0.3f), radius = 16.dp.toPx(), center = spot)
        drawCircle(DeltaPositive, radius = 9.dp.toPx(), center = spot)
      }
    }
  }
}

@Composable
private fun OverviewAttributes(
  position: Position,
  attributes: com.example.domain.model.PlayerAttributes,
  baseline: Map<String, Double>,
) {
  PositionPitch(position)
  val headlineKeys = KeyAttributes.headline(position)
  if (headlineKeys.isNotEmpty()) {
    ProfileCard {
      CardTitle("Key attributes")
      headlineKeys.forEach { core ->
        val level = core.level(attributes)
        StatLine(
          label = core.displayName,
          value = level.toString(),
          valueColor = attributeColor(level),
        )
      }
    }
  }
  var collapsed by remember { mutableStateOf(emptySet<String>()) }
  var highlightKeys by rememberSaveable { mutableStateOf(false) }
  val keyAttributes = KeyAttributes.forPosition(position).map { CoreAttribute.of(it) }.toSet()
  OutlinedButton(
    onClick = { highlightKeys = !highlightKeys },
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_highlight_button"),
  ) {
    Text(if (highlightKeys) "Hide key attributes" else "Highlight key attributes for ${position.name}")
  }
  Text(
    "Small numbers show the change since the season began.",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  SECTION_COLORS.forEach { (title, accent) ->
    val cores =
      CoreAttribute.entries.filter {
        it.category == title &&
          (position.isGoalkeeper || title != "Goalkeeping") &&
          it.exact(attributes) != null
      }
    if (cores.isEmpty()) return@forEach
    val open = title !in collapsed
    ProfileCard {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clickable { collapsed = if (open) collapsed + title else collapsed - title }
            .testTag("career_attr_group_${title.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(modifier = Modifier.width(4.dp).height(22.dp).background(accent))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
          contentDescription =
            stringResource(id = if (open) R.string.content_desc_collapse_group else R.string.content_desc_expand_group),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (open) {
        cores.forEach { core ->
          val exact = core.exact(attributes) ?: 1.0
          val change = baseline[core.name]?.let { exact - it } ?: 0.0
          val changeText =
            when {
              change >= 0.005 -> "▲" + String.format(Locale.US, "%.2f", change) + "  "
              change <= -0.005 -> "▼" + String.format(Locale.US, "%.2f", -change) + "  "
              else -> ""
            }
          StatLine(
            core.displayName,
            String.format(Locale.US, "%.2f", exact),
            valueColor = attributeColor(exact.toInt()),
            marked = highlightKeys && core in keyAttributes,
            change = changeText,
            changeColor = if (change < 0) Color(0xFFF87171) else DeltaPositive,
          )
        }
      }
    }
  }
}

@Composable
internal fun StatLine(
  label: String,
  value: String,
  valueColor: Color? = null,
  marked: Boolean = false,
  change: String = "",
  changeColor: Color = Color.Unspecified,
) {
  val background = if (marked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
  Row(
    modifier = Modifier.fillMaxWidth().background(background).padding(horizontal = if (marked) 6.dp else 0.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = if (marked) "★ $label" else label,
      style = MaterialTheme.typography.bodyLarge,
      color = if (marked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    if (change.isNotEmpty()) {
      Text(text = change, style = MaterialTheme.typography.bodySmall, color = changeColor)
    }
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color =
        valueColor
          ?: if (marked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun TallyLines(tally: PlayerTally) {
  StatLine("Appearances", tally.appearances.toString())
  StatLine("Goals / Assists", "${tally.goals} / ${tally.assists}")
  StatLine("Tackles / Saves", "${tally.tackles} / ${tally.saves}")
  StatLine("Expected assists (xA)", String.format(Locale.US, "%.1f", tally.expectedAssists))
  StatLine("Shots", tally.shots.toString())
  StatLine("Passes completed", "${tally.passesCompleted} / ${tally.passesAttempted}")
  if (tally.appearances > 0) {
    StatLine("Average rating", String.format(Locale.US, "%.1f", tally.averageRating))
  }
}

@Composable
private fun CardTitle(text: String) {
  Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Career(save: SaveGame?) {
  if (save == null) return
  var selected by rememberSaveable { mutableStateOf("All time") }
  val options = listOf("All time", "This season") + save.seasonHistory.map { it.label }.distinct()
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    options.forEach { option ->
      FilterChip(
        selected = option == selected,
        onClick = { selected = option },
        label = { Text(option) },
        modifier = Modifier.testTag("career_filter_${option.replace(' ', '_')}"),
      )
    }
  }
  when (selected) {
    "All time" -> {
      ProfileCard {
        CardTitle("Career summary")
        TallyLines(save.careerTally)
        if (save.bestMatchRating > 0.0) {
          StatLine("Best match rating", String.format(Locale.US, "%.1f", save.bestMatchRating))
        }
      }
      if (save.marketValueHistory.isNotEmpty()) {
        MarketValueHistoryCard(save.marketValueHistory)
      }
      if (save.seasonHistory.isNotEmpty()) {
        ProfileCard {
          CardTitle("Career history")
          save.seasonHistory.forEach { season ->
            StatLine(
              "${season.label} · ${season.team}",
              "${season.tally.appearances} apps · ${season.tally.goals}G ${season.tally.assists}A",
            )
          }
        }
      }
    }
    "This season" ->
      ProfileCard {
        CardTitle("This season")
        TallyLines(save.seasonTally)
      }
    else ->
      save.seasonHistory.filter { it.label == selected }.forEach { season ->
        ProfileCard {
          CardTitle("${season.label} · ${season.team} · Age ${season.age}")
          TallyLines(season.tally)
          season.awards.forEach { Text("Award: $it", style = MaterialTheme.typography.bodyMedium, color = DeltaPositive) }
        }
      }
  }
}

@Composable
private fun ClubPlayerCareer(clubPlayer: ClubPlayer) {
  ProfileCard {
    CardTitle("This season")
    val stats = clubPlayer.seasonStats
    StatLine("Appearances", stats.appearances.toString())
    StatLine("Goals / Assists", "${stats.goals} / ${stats.assists}")
    StatLine("Tackles / Saves", "${stats.tackles} / ${stats.saves}")
    StatLine("Clean sheets", stats.cleanSheets.toString())
    if (stats.appearances > 0) {
      StatLine("Average rating", String.format(Locale.US, "%.1f", stats.averageRating))
    }
  }
  MarketValueHistoryCard(clubPlayer.marketValueHistory)
}

@Composable
private fun MarketValueHistoryCard(history: List<MarketValueEntry>) {
  ProfileCard {
    CardTitle("Market value history")
    if (history.isEmpty()) {
      Text(
        text = "No value updates yet.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      history.reversed().forEach { entry ->
        val changeText =
          when {
            entry.delta > 0L -> "▲${Currency.formatMarketValue(entry.delta)}  "
            entry.delta < 0L -> "▼${Currency.formatMarketValue(-entry.delta)}  "
            else -> ""
          }
        StatLine(
          label = entry.label,
          value = Currency.formatMarketValue(entry.value),
          change = changeText,
          changeColor = if (entry.delta < 0L) Color(0xFFF87171) else DeltaPositive,
        )
      }
    }
  }
}

@Composable
private fun Honours(save: SaveGame?) {
  val trophies = save?.trophies.orEmpty()
  if (trophies.isEmpty()) {
    ProfileCard {
      Text(
        text = "No trophies or awards yet.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }
  trophies.forEach { trophy ->
    ProfileCard {
      CardTitle(trophy.tournamentName)
      Text(
        text = "${if (trophy.kind == TrophyKind.MEDAL) "Medal" else "Trophy"} · ${trophy.monthYear} · ${trophy.team}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Red up to 7, plain from 8 to 15, then green that deepens from 16 to 20. */
@Composable
internal fun attributeColor(value: Int): Color =
  when {
    value <= 7 -> Color(0xFFF87171)
    value < 16 -> MaterialTheme.colorScheme.onSurface
    else -> lerp(Color(0xFFBBF7D0), Color(0xFF22C55E), ((value - 16) / 4f).coerceIn(0f, 1f))
  }
