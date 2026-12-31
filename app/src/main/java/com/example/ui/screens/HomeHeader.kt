package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.logic.KeyAttributes
import com.example.domain.model.SaveGame

private val PitchDark = Color(0xFF0E2A08)
private val PitchGreen = Color(0xFF143D0B)
private val RowGreen = Color(0xFF1C3D0F)
private val Gold = Color(0xFFFFD21F)
private val Chalk = Color(0xFFEAF3E4)
private val ValueBlue = Color(0xFF55A8EE)

/** Top of the home screen: player card, energy, happiness and coach tiles, and key attributes. */
@Composable
fun HomeHeader(save: SaveGame, onAllAttributes: () -> Unit, enabled: Boolean) {
  val player = save.player
  Column(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PitchGreen).testTag("home_header"),
  ) {
    Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Canvas(modifier = Modifier.padding(start = 12.dp).size(width = 92.dp, height = 112.dp)) { avatar() }
      Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "${player.position.name} · " + prettyId(player.archetypeId),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color(0xFF6DB7FF),
        )
        Text("Age ${player.age}", color = Chalk, style = MaterialTheme.typography.bodyMedium)
        val skills = player.specialSkills.size
        Text(
          text = "★ $skills special " + if (skills == 1) "skill" else "skills",
          color = Color(0xFF8FE08F),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
      Column(modifier = Modifier.width(112.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Tile("Energy", player.energy, Color(0xFF26A69A))
        Tile("Happiness", player.happiness, Color(0xFFA9D9A9))
        Tile("Coach", save.coachTrust, Color(0xFFA9D9A9))
      }
    }
    SectionTitle("Key attributes")
    KeyAttributes.headline(player.position).forEach { core ->
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp).background(RowGreen),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(core.displayName, color = Chalk, modifier = Modifier.weight(1f).padding(12.dp))
        Box(modifier = Modifier.width(56.dp).background(ValueBlue).padding(12.dp), contentAlignment = Alignment.Center) {
          Text(core.level(player.attributes).toString(), color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }
    Text(
      text = "All attributes ›",
      color = Gold,
      fontWeight = FontWeight.Bold,
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .background(PitchDark)
          .clickable(enabled = enabled, onClick = onAllAttributes)
          .padding(14.dp)
          .testTag("home_all_attributes"),
    )
  }
}

@Composable
private fun Tile(label: String, value: Int, color: Color) {
  Text(
    text = "$label $value",
    color = Color(0xFF0C2A0C),
    textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.fillMaxWidth().background(color).padding(vertical = 8.dp),
  )
}

@Composable
private fun SectionTitle(text: String) {
  Text(
    text = text,
    color = Gold,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(PitchDark).padding(14.dp),
  )
}

/** A simple original player figure. */
private fun DrawScope.avatar() {
  val w = size.width
  val h = size.height
  val skin = Color(0xFFA06A4C)
  val hair = Color(0xFF1D1714)
  drawRoundRect(Color(0xFF2F6FB8), Offset(0f, h * 0.70f), Size(w, h * 0.45f), CornerRadius(w * 0.35f))
  drawRect(skin, Offset(w * 0.39f, h * 0.55f), Size(w * 0.22f, h * 0.20f))
  drawOval(skin, Offset(w * 0.22f, h * 0.10f), Size(w * 0.56f, h * 0.55f))
  drawRoundRect(hair, Offset(w * 0.20f, h * 0.04f), Size(w * 0.60f, h * 0.20f), CornerRadius(w * 0.2f))
  drawRect(hair, Offset(w * 0.34f, h * 0.34f), Size(w * 0.11f, h * 0.025f))
  drawRect(hair, Offset(w * 0.55f, h * 0.34f), Size(w * 0.11f, h * 0.025f))
  drawRect(hair, Offset(w * 0.40f, h * 0.50f), Size(w * 0.20f, h * 0.025f))
}
