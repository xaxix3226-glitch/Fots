package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.logic.CoreAttribute
import com.example.domain.logic.KeyAttributes
import com.example.domain.logic.Squad
import com.example.domain.logic.Teammate
import java.util.Locale

@Composable
fun RelationshipsScreen(squad: Squad, coachTrust: Int, harmony: Int, onBack: () -> Unit) {
  BackHandler(onBack = onBack)
  var openNumber by rememberSaveable { mutableStateOf(-1) }
  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier =
        Modifier
          .safeDrawingPadding()
          .verticalScroll(rememberScrollState())
          .padding(16.dp)
          .testTag("relationships_screen"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      TextButton(onClick = onBack) { Text("Back") }
      Title("Relationships")
      Text(squad.clubName, color = MaterialTheme.colorScheme.onSurfaceVariant)

      val coach = squad.coach
      ProfileCard {
        Heading("Coach · ${coach.name}")
        Meter("Trust in you", coachTrust)
        StatLine("Age", coach.age.toString())
        StatLine("Style", coach.style)
        StatLine("This season (W-D-L)", "${coach.won}-${coach.drawn}-${coach.lost}")
      }
      ProfileCard { Meter("Dressing room harmony", harmony) }

      Heading("Teammates")
      squad.teammates.forEach { mate ->
        val open = openNumber == mate.number
        ProfileCard {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { openNumber = if (open) -1 else mate.number },
          ) {
            Text(
              "#${mate.number} ${mate.name}",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              "${mate.position.name} · ${mate.appearances} apps · ${mate.goals}G ${mate.assists}A" +
                if (mate.appearances > 0) " · " + String.format(Locale.US, "%.1f", mate.averageRating) else "",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (open) MateId(mate)
        }
      }
    }
  }
}

@Composable
private fun MateId(mate: Teammate) {
  StatLine("Age", mate.age.toString())
  val key = KeyAttributes.forPosition(mate.position).map { CoreAttribute.of(it) }.toSet()
  CoreAttribute.entries.forEach { core ->
    val values = core.members.mapNotNull { mate.attributes[it] }
    if (values.isNotEmpty()) {
      val value = values.sum() / values.size
      StatLine(core.displayName, value.toString(), valueColor = attributeColor(value), marked = core in key)
    }
  }
}

@Composable
private fun Title(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.headlineSmall,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onBackground,
  )
}

@Composable
private fun Heading(text: String) {
  Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Meter(label: String, value: Int) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, color = MaterialTheme.colorScheme.onSurface)
    Text("$value / 100", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
  }
  LinearProgressIndicator(progress = { value / 100f }, modifier = Modifier.fillMaxWidth())
}
