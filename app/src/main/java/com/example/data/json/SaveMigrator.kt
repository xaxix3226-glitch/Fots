package com.example.data.json

import com.example.domain.logic.Currency
import com.example.domain.logic.MatchStrengthEngine
import com.example.domain.model.AttributeGroup
import com.example.domain.model.CURRENT_SAVE_SCHEMA_VERSION
import com.example.domain.model.MonthlyPlan
import com.example.domain.model.NationHometowns
import com.example.domain.model.PlanSlot
import com.example.domain.model.Position
import com.example.domain.model.SlotActivityType
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer

sealed interface MigrationResult {
  data class Ready(val json: String, val originalVersion: Int) : MigrationResult
  data class Failed(val reason: String) : MigrationResult
}

/**
 * Sequential migration step that upgrades a raw JSON object from [fromVersion]
 * to [fromVersion + 1]. Future stages append steps here.
 */
interface SaveMigrationStep {
  val fromVersion: Int
  fun migrate(rawJson: String): String

  companion object {
    operator fun invoke(
      fromVersion: Int,
      block: (String) -> String,
    ): SaveMigrationStep = object : SaveMigrationStep {
      override val fromVersion: Int = fromVersion
      override fun migrate(rawJson: String): String = block(rawJson)
    }
  }
}

/**
 * Default v1 -> v2 migration:
 * - Updates schemaVersion to 2.
 * - Adds rerollUsed = false (Stage 1 saves predated the Reveal/Reroll flow).
 * - Adds revealCompleted = true (existing Stage 1 saves go straight to the Stage 3 screen).
 */
val MigrationV1ToV2: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 1) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    reader.use { r ->
      writer.use { w ->
        var hasRerollUsed = false
        var hasRevealCompleted = false
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(2)
            }
            "rerollUsed" -> {
              hasRerollUsed = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "revealCompleted" -> {
              hasRevealCompleted = true
              w.name(name)
              copyJsonValue(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if (!hasRerollUsed) {
          w.name("rerollUsed").value(false)
        }
        if (!hasRevealCompleted) {
          w.name("revealCompleted").value(true)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun copyJsonValue(reader: JsonReader, writer: JsonWriter) {
  when (reader.peek()) {
    JsonReader.Token.BEGIN_ARRAY -> {
      reader.beginArray()
      writer.beginArray()
      while (reader.hasNext()) copyJsonValue(reader, writer)
      writer.endArray()
      reader.endArray()
    }
    JsonReader.Token.BEGIN_OBJECT -> {
      reader.beginObject()
      writer.beginObject()
      while (reader.hasNext()) {
        writer.name(reader.nextName())
        copyJsonValue(reader, writer)
      }
      writer.endObject()
      reader.endObject()
    }
    JsonReader.Token.STRING -> writer.value(reader.nextString())
    JsonReader.Token.NUMBER -> {
      val raw = reader.nextString()
      val asLong = raw.toLongOrNull()
      if (asLong != null) {
        writer.value(asLong)
      } else {
        writer.value(raw.toDouble())
      }
    }
    JsonReader.Token.BOOLEAN -> writer.value(reader.nextBoolean())
    JsonReader.Token.NULL -> {
      reader.nextNull<Unit>()
      writer.nullValue()
    }
    else -> throw JsonDataException("Unexpected JSON token: ${reader.peek()}")
  }
}

private val LEGACY_SKILL_ID_RENAMES: Map<String, String> =
  mapOf(
    "natural_finisher" to "clinical",
    "aerial_predator" to "sky_king",
    "elasticity" to "ankle_breaker",
    "natural_leader" to "born_leader",
    "defensive_instinct" to "mind_reader",
  )

/**
 * v2 -> v3 migration:
 * - Updates schemaVersion to 3.
 * - Renames legacy specialSkill IDs inside player.specialSkills without changing attributes.
 */
val MigrationV2ToV3: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 2) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(3)
            }
            "player" -> {
              w.name("player")
              copyPlayerWithRenamedSkills(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun copyPlayerWithRenamedSkills(reader: JsonReader, writer: JsonWriter) {
  reader.beginObject()
  writer.beginObject()
  while (reader.hasNext()) {
    val fieldName = reader.nextName()
    writer.name(fieldName)
    if (fieldName == "specialSkills" && reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
      reader.beginArray()
      writer.beginArray()
      while (reader.hasNext()) {
        if (reader.peek() == JsonReader.Token.STRING) {
          val oldId = reader.nextString()
          writer.value(LEGACY_SKILL_ID_RENAMES[oldId] ?: oldId)
        } else {
          copyJsonValue(reader, writer)
        }
      }
      writer.endArray()
      reader.endArray()
    } else {
      copyJsonValue(reader, writer)
    }
  }
  writer.endObject()
  reader.endObject()
}

/**
 * v3 -> v4 migration:
 * - Updates schemaVersion to 4.
 * - Adds respinUsed = false.
 * - Adds wheelAccepted = (player.academyTier != null) so existing saves with an academy go straight
 *   to the Career screen while saves without one go to the starting spin wheel.
 */
val MigrationV3ToV4: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 3) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    var hasRespinUsed = false
    var hasWheelAccepted = false
    var hasAssignedAcademy = false

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(4)
            }
            "respinUsed" -> {
              hasRespinUsed = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "wheelAccepted" -> {
              hasWheelAccepted = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "player" -> {
              w.name("player")
              hasAssignedAcademy = copyPlayerInspectingAcademy(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if (!hasRespinUsed) {
          w.name("respinUsed").value(false)
        }
        if (!hasWheelAccepted) {
          w.name("wheelAccepted").value(hasAssignedAcademy)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun copyPlayerInspectingAcademy(reader: JsonReader, writer: JsonWriter): Boolean {
  var assigned = false
  reader.beginObject()
  writer.beginObject()
  while (reader.hasNext()) {
    val fieldName = reader.nextName()
    writer.name(fieldName)
    if (fieldName == "academyTier") {
      assigned = reader.peek() != JsonReader.Token.NULL
    }
    copyJsonValue(reader, writer)
  }
  writer.endObject()
  reader.endObject()
  return assigned
}

/**
 * v4 -> v5 migration:
 * - Updates schemaVersion to 5.
 * - Adds default trainingPlan (16 Rest slots, Normal intensities, no specialisation).
 * - Adds empty neglectStreaks, null lastMonthReport, and showingMonthReport = false.
 */
val MigrationV4ToV5: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 4) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    var hasTrainingPlan = false
    var hasNeglectStreaks = false
    var hasLastMonthReport = false
    var hasShowingMonthReport = false

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(5)
            }
            "trainingPlan" -> {
              hasTrainingPlan = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "neglectStreaks" -> {
              hasNeglectStreaks = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "lastMonthReport" -> {
              hasLastMonthReport = true
              w.name(name)
              copyJsonValue(r, w)
            }
            "showingMonthReport" -> {
              hasShowingMonthReport = true
              w.name(name)
              copyJsonValue(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if (!hasTrainingPlan) {
          w.name("trainingPlan").beginObject()
          w.name("slots").beginArray()
          repeat(16) { w.nullValue() }
          w.endArray()
          w.name("groupIntensities").beginObject().endObject()
          w.name("specialisedGroup").nullValue()
          w.endObject()
        }
        if (!hasNeglectStreaks) {
          w.name("neglectStreaks").beginObject().endObject()
        }
        if (!hasLastMonthReport) {
          w.name("lastMonthReport").nullValue()
        }
        if (!hasShowingMonthReport) {
          w.name("showingMonthReport").value(false)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * v5 -> v6 migration:
 * - Updates schemaVersion to 6.
 * - Converts legacy trainingPlan.slots entries from null / "GROUP" strings
 *   to { "type": "REST", "group": null } / { "type": "TRAIN", "group": "GROUP" }.
 * - Adds default Stage 6 fields if missing.
 */
val MigrationV5ToV6: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 5) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(6)
            }
            "trainingPlan" -> {
              w.name("trainingPlan")
              copyTrainingPlanV5ToV6(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("recentMatchRatings" !in present) {
          w.name("recentMatchRatings").beginArray().endArray()
        }
        if ("daysSinceLastMatch" !in present) {
          w.name("daysSinceLastMatch").value(0)
        }
        if ("schoolFractionCarry" !in present) {
          w.name("schoolFractionCarry").value(0.0)
        }
        if ("tournamentsBlockedBySchool" !in present) {
          w.name("tournamentsBlockedBySchool").value(false)
        }
        if ("activeJobId" !in present) {
          w.name("activeJobId").nullValue()
        }
        if ("jobOffers" !in present) {
          w.name("jobOffers").beginArray().endArray()
        }
        if ("tournamentOffers" !in present) {
          w.name("tournamentOffers").beginArray().endArray()
        }
        if ("activeTournament" !in present) {
          w.name("activeTournament").nullValue()
        }
        if ("activeTournamentMatch" !in present) {
          w.name("activeTournamentMatch").nullValue()
        }
        if ("activeMonthRun" !in present) {
          w.name("activeMonthRun").nullValue()
        }
        if ("bigMomentTimerEnabled" !in present) {
          w.name("bigMomentTimerEnabled").value(false)
        }
        if ("offersInitializedForDate" !in present) {
          w.name("offersInitializedForDate").nullValue()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun copyTrainingPlanV5ToV6(reader: JsonReader, writer: JsonWriter) {
  reader.beginObject()
  writer.beginObject()
  while (reader.hasNext()) {
    val fieldName = reader.nextName()
    writer.name(fieldName)
    if (fieldName == "slots" && reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
      reader.beginArray()
      writer.beginArray()
      while (reader.hasNext()) {
        when (reader.peek()) {
          JsonReader.Token.NULL -> {
            reader.nextNull<Unit>()
            writer.beginObject()
            writer.name("type").value("REST")
            writer.name("group").nullValue()
            writer.endObject()
          }
          JsonReader.Token.STRING -> {
            val groupName = reader.nextString()
            writer.beginObject()
            writer.name("type").value("TRAIN")
            writer.name("group").value(groupName)
            writer.endObject()
          }
          else -> copyJsonValue(reader, writer)
        }
      }
      writer.endArray()
      reader.endArray()
    } else {
      copyJsonValue(reader, writer)
    }
  }
  writer.endObject()
  reader.endObject()
}

/**
 * v6 -> v7 migration:
 * - Updates schemaVersion to 7.
 * - Adds default Stage 7 fields if missing. Club ID is backfilled from academyTier on load.
 */
val MigrationV6ToV7: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 6) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(7)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("clubId" !in present) w.name("clubId").nullValue()
        if ("coachTrust" !in present) w.name("coachTrust").value(50)
        if ("teammateHarmony" !in present) w.name("teammateHarmony").value(50)
        if ("academyWarningActive" !in present) w.name("academyWarningActive").value(false)
        if ("lastClubAgeGroup" !in present) w.name("lastClubAgeGroup").nullValue()
        if ("openTrials" !in present) w.name("openTrials").beginArray().endArray()
        if ("trialInvites" !in present) w.name("trialInvites").beginArray().endArray()
        if ("trialCooldowns" !in present) w.name("trialCooldowns").beginObject().endObject()
        if ("academyOffers" !in present) w.name("academyOffers").beginArray().endArray()
        if ("proContractOffer" !in present) w.name("proContractOffer").nullValue()
        if ("proPromiseClubId" !in present) w.name("proPromiseClubId").nullValue()
        if ("foreignWatchlist" !in present) w.name("foreignWatchlist").beginArray().endArray()
        if ("age15OpenTrialGranted" !in present) w.name("age15OpenTrialGranted").value(false)
        if ("activeTrial" !in present) w.name("activeTrial").nullValue()
        if ("signedProContract" !in present) w.name("signedProContract").nullValue()
        if ("totalMatchesPlayed" !in present) w.name("totalMatchesPlayed").value(0)
        if ("totalTrophiesWon" !in present) w.name("totalTrophiesWon").value(0)
        if ("bestMatchRating" !in present) w.name("bestMatchRating").value(0.0)
        if ("scoutNotices" !in present) w.name("scoutNotices").beginArray().endArray()
        if ("lastSeasonYearChecked" !in present) w.name("lastSeasonYearChecked").nullValue()
        if ("offersV7InitializedForDate" !in present) w.name("offersV7InitializedForDate").nullValue()
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * v7 -> v8 migration:
 * - Updates schemaVersion to 8.
 * - Adds default Stage 8 fields if missing (empty seenScenarioIds, empty followUpQueue,
 *   null activeScenario, nextMatchSuccessMod = 0, null scenarioRolledForDate).
 */
val MigrationV7ToV8: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 7) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(8)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("seenScenarioIds" !in present) w.name("seenScenarioIds").beginArray().endArray()
        if ("followUpQueue" !in present) w.name("followUpQueue").beginArray().endArray()
        if ("activeScenario" !in present) w.name("activeScenario").nullValue()
        if ("nextMatchSuccessMod" !in present) w.name("nextMatchSuccessMod").value(0)
        if ("scenarioRolledForDate" !in present) w.name("scenarioRolledForDate").nullValue()
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * v8 -> v9 migration:
 * - Updates schemaVersion to 9.
 * - Splits player.name at the first space into firstName and lastName.
 *   Single-word names migrate to firstName = name, lastName = "".
 */
val MigrationV8ToV9: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 8) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(9)
            }
            "player" -> {
              w.name("player")
              r.beginObject()
              w.beginObject()
              val playerPresent = mutableSetOf<String>()
              var legacyName: String? = null
              while (r.hasNext()) {
                val pKey = r.nextName()
                playerPresent.add(pKey)
                when (pKey) {
                  "name" -> {
                    legacyName = r.nextString()
                  }
                  else -> {
                    w.name(pKey)
                    copyJsonValue(r, w)
                  }
                }
              }
              if (legacyName != null && "firstName" !in playerPresent) {
                val trimmed = legacyName.trim()
                val spaceIdx = trimmed.indexOf(' ')
                val first = if (spaceIdx >= 0) trimmed.substring(0, spaceIdx) else trimmed
                val last = if (spaceIdx >= 0) trimmed.substring(spaceIdx + 1).trim() else ""
                w.name("firstName").value(first)
                if ("lastName" !in playerPresent) {
                  w.name("lastName").value(last)
                }
              } else if ("lastName" !in playerPresent) {
                w.name("lastName").value("")
              }
              w.endObject()
              r.endObject()
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v9 -> v10 (Prompt 11):
 * - Adds player.hometown (random hometown from the player's nation list if missing/blank).
 * - Adds customClub (null), clubWheelOptions ([]), and clubWheelCompleted (= wheelAccepted)
 *   so existing saves keep their current club and skip the club wheel.
 */
internal val MigrationV9ToV10: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 9) { inputJson ->
    val root = Buffer().writeUtf8(inputJson)
    val output = Buffer()
    val topKeys = mutableSetOf<String>()
    var nationalityId: String? = null
    var wheelAccepted = false

    // Pass 1: inspect nationalityId, wheelAccepted, and top-level keys.
    JsonReader.of(root.copy()).use { r ->
      r.beginObject()
      while (r.hasNext()) {
        val name = r.nextName()
        topKeys.add(name)
        when (name) {
          "wheelAccepted" -> wheelAccepted = r.nextBoolean()
          "player" -> {
            r.beginObject()
            while (r.hasNext()) {
              val pKey = r.nextName()
              if (pKey == "nationalityId") {
                nationalityId = r.nextString()
              } else {
                r.skipValue()
              }
            }
            r.endObject()
          }
          else -> r.skipValue()
        }
      }
      r.endObject()
    }

    val hometownChoices = nationalityId?.let { NationHometowns.forNation(it) }.orEmpty()
    val fallbackHometown =
      if (hometownChoices.isNotEmpty()) {
        hometownChoices[kotlin.random.Random.nextInt(hometownChoices.size)]
      } else {
        ""
      }

    // Pass 2: rewrite JSON with schemaVersion 10 and new Prompt 11 fields.
    JsonReader.of(root).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(10)
            }
            "player" -> {
              w.name("player")
              r.beginObject()
              w.beginObject()
              var hasHometown = false
              while (r.hasNext()) {
                val pKey = r.nextName()
                if (pKey == "hometown") {
                  val existing = if (r.peek() == JsonReader.Token.NULL) {
                    r.nextNull<Unit>()
                    ""
                  } else {
                    r.nextString()
                  }
                  if (existing.isNotBlank()) {
                    w.name("hometown").value(existing)
                    hasHometown = true
                  } else {
                    w.name("hometown").value(fallbackHometown)
                    hasHometown = true
                  }
                } else {
                  w.name(pKey)
                  copyJsonValue(r, w)
                }
              }
              if (!hasHometown) {
                w.name("hometown").value(fallbackHometown)
              }
              w.endObject()
              r.endObject()
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("customClub" !in topKeys) {
          w.name("customClub").nullValue()
        }
        if ("clubWheelOptions" !in topKeys) {
          w.name("clubWheelOptions")
          w.beginArray()
          w.endArray()
        }
        if ("clubWheelCompleted" !in topKeys) {
          w.name("clubWheelCompleted").value(wheelAccepted)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v10 -> v11 (Prompt 12):
 * - Updates schemaVersion to 11.
 * - Adds matchFeedSpeed = 1 if missing.
 * - Upgrades any non-null ActiveMatchState objects (activeTournamentMatch, activeTrial.pendingMatch,
 *   activeMonthRun.pendingMatch) so v10 mid-match saves resume seamlessly in LIVE or FINISHED phase.
 */
internal val MigrationV10ToV11: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 10) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val topKeys = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          topKeys.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(11)
            }
            "activeTournamentMatch" -> {
              w.name("activeTournamentMatch")
              copyLegacyMatchIfPresent(r, w)
            }
            "activeTrial" -> {
              w.name("activeTrial")
              copyContainerWithPendingMatch(r, w)
            }
            "activeMonthRun" -> {
              w.name("activeMonthRun")
              copyContainerWithPendingMatch(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("matchFeedSpeed" !in topKeys) {
          w.name("matchFeedSpeed").value(1)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun copyContainerWithPendingMatch(reader: JsonReader, writer: JsonWriter) {
  if (reader.peek() == JsonReader.Token.NULL) {
    reader.nextNull<Unit>()
    writer.nullValue()
    return
  }
  reader.beginObject()
  writer.beginObject()
  while (reader.hasNext()) {
    val key = reader.nextName()
    writer.name(key)
    if (key == "pendingMatch") {
      copyLegacyMatchIfPresent(reader, writer)
    } else {
      copyJsonValue(reader, writer)
    }
  }
  writer.endObject()
  reader.endObject()
}

private fun copyLegacyMatchIfPresent(reader: JsonReader, writer: JsonWriter) {
  if (reader.peek() == JsonReader.Token.NULL) {
    reader.nextNull<Unit>()
    writer.nullValue()
    return
  }
  val present = mutableSetOf<String>()
  var finishedVal = false
  var halfTimeVal = false
  var titleVal = ""
  reader.beginObject()
  writer.beginObject()
  while (reader.hasNext()) {
    val key = reader.nextName()
    present.add(key)
    when (key) {
      "finished" -> {
        finishedVal = reader.nextBoolean()
        writer.name("finished").value(finishedVal)
      }
      "halfTimeAnnounced" -> {
        halfTimeVal = reader.nextBoolean()
        writer.name("halfTimeAnnounced").value(halfTimeVal)
      }
      "title" -> {
        titleVal = reader.nextString()
        writer.name("title").value(titleVal)
      }
      else -> {
        writer.name(key)
        copyJsonValue(reader, writer)
      }
    }
  }
  if ("phase" !in present) {
    writer.name("phase").value(if (finishedVal) "FINISHED" else "LIVE")
  }
  if ("displayMinute" !in present) {
    writer.name("displayMinute").value(if (finishedVal) 90 else if (halfTimeVal) 46 else 1)
  }
  if ("competitionName" !in present) {
    writer.name("competitionName").value(titleVal)
  }
  writer.endObject()
  reader.endObject()
}

/**
 * Migration v11 -> v12 (Prompt 13):
 * - Updates schemaVersion to 12.
 * - Adds proCareer = null if missing. If signedProContract is already present, leaves proCareer
 *   for ProCareerEngine / Stage7Engine initialization or backfills an initial state.
 */
internal val MigrationV11ToV12: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 11) { rawJson ->
    val root = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val topKeys = mutableSetOf<String>()

    var signedClubId: String? = null
    var signedTier: String? = null
    var signedWage = 0L
    var signedDate: String? = null
    var hasSignedContract = false

    // Pass 1: inspect signedProContract and top-level keys.
    JsonReader.of(root.copy()).use { r ->
      r.beginObject()
      while (r.hasNext()) {
        val name = r.nextName()
        topKeys.add(name)
        if (name == "signedProContract" && r.peek() != JsonReader.Token.NULL) {
          hasSignedContract = true
          r.beginObject()
          while (r.hasNext()) {
            when (r.nextName()) {
              "clubId" -> signedClubId = r.nextString()
              "tier" -> signedTier = r.nextString()
              "monthlyWage" -> signedWage = r.nextLong()
              "signedDate" -> signedDate = r.nextString()
              else -> r.skipValue()
            }
          }
          r.endObject()
        } else {
          r.skipValue()
        }
      }
      r.endObject()
    }

    JsonReader.of(root).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(12)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("proCareer" !in topKeys) {
          if (hasSignedContract && signedClubId != null && signedDate != null) {
            val year = signedDate!!.substring(0, 4).toIntOrNull() ?: 2030
            val month = signedDate!!.substring(5, 7).toIntOrNull() ?: 1
            val endYear = if (month <= 5) year + 2 else year + 3
            val startWeek = if (month == 6 || month == 7) 0 else 1
            val level =
              when (signedTier) {
                "A" -> 15
                "B" -> 12
                else -> 8
              }
            w.name("proCareer").beginObject()
            w.name("activeClubId").value(signedClubId)
            w.name("monthlyWage").value(signedWage)
            w.name("contractEndYear").value(endYear)
            w.name("role").value("YOUTH")
            w.name("currentWeek").value(startWeek)
            w.name("introCompleted").value(false)
            w.name("weeklySlots").beginArray()
            repeat(4) {
              w.beginObject()
              w.name("type").value("REST")
              w.name("group").nullValue()
              w.endObject()
            }
            w.endArray()
            w.name("clubsPlayedFor").beginArray().value(signedClubId).endArray()
            if (signedTier != null) {
              w.name("highestTierReached").value(signedTier)
            } else {
              w.name("highestTierReached").nullValue()
            }
            w.name("highestLevelReached").value(level)
            w.endObject()
          } else {
            w.name("proCareer").nullValue()
          }
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v12 -> v13 (Prompt 14):
 * - Updates schemaVersion to 13.
 * - Adds trophies = [] if missing (never invents legacy trophy entries from totalTrophiesWon).
 */
internal val MigrationV12ToV13: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 12) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(13)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("trophies" !in present) {
          w.name("trophies").beginArray().endArray()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v13 -> v14 (Prompts 15–17):
 * - Updates schemaVersion to 14.
 * - Adds leagueSeason = null, lastCompletedLeagueSeason = null,
 *   tournamentHistory = [], and tournamentHistoryTotals defaults.
 */
internal val MigrationV13ToV14: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 13) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(14)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("leagueSeason" !in present) {
          w.name("leagueSeason").nullValue()
        }
        if ("lastCompletedLeagueSeason" !in present) {
          w.name("lastCompletedLeagueSeason").nullValue()
        }
        if ("tournamentHistory" !in present) {
          w.name("tournamentHistory").beginArray().endArray()
        }
        if ("tournamentHistoryTotals" !in present) {
          w.name("tournamentHistoryTotals").beginObject()
          w.name("played").value(0)
          w.name("won").value(0)
          w.name("runnersUp").value(0)
          w.name("totalGoals").value(0)
          w.name("totalAssists").value(0)
          w.endObject()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v14 -> v15 (Reconciling Prompts 15–17 with PlayerTally / SeasonRecord):
 * - Updates schemaVersion to 15.
 * - Idempotently ensures both Prompt 15–17 fields (leagueSeason,
 *   lastCompletedLeagueSeason, tournamentHistory, tournamentHistoryTotals) and
 *   newer tally fields (monthTally, seasonTally, careerTally, seasonHistory)
 *   exist, preserving any existing data from either prior save layout and never
 *   inventing past results.
 */
internal val MigrationV14ToV15: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 14) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()

    fun writeEmptyTally(w: JsonWriter, fieldName: String) {
      w.name(fieldName).beginObject()
      w.name("appearances").value(0)
      w.name("starts").value(0)
      w.name("goals").value(0)
      w.name("assists").value(0)
      w.name("tackles").value(0)
      w.name("saves").value(0)
      w.name("ratingSum").value(0.0)
      w.name("ratingCount").value(0)
      w.endObject()
    }

    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(15)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("leagueSeason" !in present) {
          w.name("leagueSeason").nullValue()
        }
        if ("lastCompletedLeagueSeason" !in present) {
          w.name("lastCompletedLeagueSeason").nullValue()
        }
        if ("tournamentHistory" !in present) {
          w.name("tournamentHistory").beginArray().endArray()
        }
        if ("tournamentHistoryTotals" !in present) {
          w.name("tournamentHistoryTotals").beginObject()
          w.name("played").value(0)
          w.name("won").value(0)
          w.name("runnersUp").value(0)
          w.name("totalGoals").value(0)
          w.name("totalAssists").value(0)
          w.endObject()
        }
        if ("monthTally" !in present) writeEmptyTally(w, "monthTally")
        if ("seasonTally" !in present) writeEmptyTally(w, "seasonTally")
        if ("careerTally" !in present) writeEmptyTally(w, "careerTally")
        if ("seasonHistory" !in present) {
          w.name("seasonHistory").beginArray().endArray()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v15 -> v16 (Prompt 21 — Relationships):
 * - Updates schemaVersion to 16.
 * - Adds empty relationships state with familyRolled = false so old saves
 *   roll their family once on first load/ensure without losing any data.
 */
internal val MigrationV15ToV16: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 15) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()
    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(16)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("relationships" !in present) {
          w.name("relationships").beginObject()
          w.name("familyRolled").value(false)
          w.name("people").beginArray().endArray()
          w.endObject()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v16 -> v17 (Prompt 22 — Inbox):
 * - Updates schemaVersion to 17.
 * - Adds empty inbox state without modifying any existing messages, offers, or relationships.
 */
internal val MigrationV16ToV17: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 16) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()
    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(17)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("inbox" !in present) {
          w.name("inbox").beginObject()
          w.name("messages").beginArray().endArray()
          w.name("freeBootsOffered").value(false)
          w.name("freeBootsAccepted").value(false)
          w.name("nextSequenceNumber").value(1L)
          w.endObject()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private data class Migration18Context(
  val month: Int = 1,
  val clubId: String? = null,
  val hasSignedPro: Boolean = false,
  val hasProCareer: Boolean = false,
  val leagueCompleted: Boolean = false,
)

private fun readMigration18Context(rawJson: String): Migration18Context {
  var month = 1
  var clubId: String? = null
  var hasSignedPro = false
  var hasProCareer = false
  var leagueCompleted = false

  val reader = JsonReader.of(Buffer().writeUtf8(rawJson))
  reader.use { r ->
    r.beginObject()
    while (r.hasNext()) {
      when (r.nextName()) {
        "player" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "gameDate" -> {
                  if (r.peek() == JsonReader.Token.STRING) {
                    val dateStr = r.nextString()
                    month = dateStr.split("-").getOrNull(1)?.toIntOrNull() ?: 1
                  } else {
                    r.skipValue()
                  }
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        "clubId" -> {
          clubId = if (r.peek() == JsonReader.Token.STRING) r.nextString() else { r.skipValue(); null }
        }
        "signedProContract" -> {
          hasSignedPro = r.peek() != JsonReader.Token.NULL
          r.skipValue()
        }
        "proCareer" -> {
          hasProCareer = r.peek() != JsonReader.Token.NULL
          r.skipValue()
        }
        "leagueSeason" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "completed" -> {
                  leagueCompleted = if (r.peek() == JsonReader.Token.BOOLEAN) r.nextBoolean() else { r.skipValue(); false }
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        else -> r.skipValue()
      }
    }
    r.endObject()
  }
  return Migration18Context(
    month = month,
    clubId = clubId,
    hasSignedPro = hasSignedPro,
    hasProCareer = hasProCareer,
    leagueCompleted = leagueCompleted,
  )
}

/**
 * Migration v17 -> v18 (Academy 8-team Aug–May league & Weekly Academy Calendar):
 * - Updates schemaVersion to 18.
 * - Clears any unfinished old leagueSeason so the new 8-team Aug–May schedule begins next August.
 * - Preserves lastCompletedLeagueSeason, seasonHistory, and all trophies intact.
 * - Initializes academyWeeklyState and activeAcademyWeekRun safely.
 */
internal val MigrationV17ToV18: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 17) { rawJson ->
    val ctx = readMigration18Context(rawJson)
    val awaitingNextAugust =
      !ctx.hasProCareer &&
        !ctx.hasSignedPro &&
        !ctx.clubId.isNullOrBlank() &&
        ctx.month !in listOf(6, 7, 8)

    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    fun writeRestSlot(w: JsonWriter, fieldName: String) {
      w.name(fieldName).beginObject()
      w.name("type").value("REST")
      w.name("group").nullValue()
      w.name("targetPersonId").nullValue()
      w.name("targetPersonName").nullValue()
      w.endObject()
    }

    val present = mutableSetOf<String>()
    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(18)
            }
            "leagueSeason" -> {
              if (r.peek() != JsonReader.Token.NULL && !ctx.leagueCompleted) {
                r.skipValue()
                w.name("leagueSeason").nullValue()
              } else {
                w.name("leagueSeason")
                copyJsonValue(r, w)
              }
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("academyWeeklyState" !in present) {
          w.name("academyWeeklyState").beginObject()
          w.name("currentWeek").value(1)
          writeRestSlot(w, "mondaySlot")
          writeRestSlot(w, "wednesdaySlot")
          writeRestSlot(w, "sundaySlot")
          w.name("sitOutTeamTraining").value(false)
          w.name("hasReachedFirstAugust").value(true)
          w.name("awaitingNextAugustLeague").value(awaitingNextAugust)
          w.name("monthAccumulator").nullValue()
          w.endObject()
        }
        if ("activeAcademyWeekRun" !in present) {
          w.name("activeAcademyWeekRun").nullValue()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Migration v18 -> v19 (Shop):
 * - Updates schemaVersion to 19.
 * - Adds default empty shopState if missing.
 */
internal val MigrationV18ToV19: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 18) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    val present = mutableSetOf<String>()
    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          present.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(19)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("shopState" !in present) {
          w.name("shopState").beginObject()
          w.name("ownedBoots").beginArray().endArray()
          w.name("hasBall").value(false)
          w.name("hasConesAndLadder").value(false)
          w.name("hasRecoveryKit").value(false)
          w.name("lastEnergyDrinkPeriodKey").nullValue()
          w.endObject()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private data class Migration20Context(
  val position: Position = Position.ST,
  val age: Int = 12,
  val hasActiveJob: Boolean = false,
  val isProMode: Boolean = false,
  val legacyMonthlySlots: List<PlanSlot> = emptyList(),
  val legacyProSlots: List<PlanSlot> = emptyList(),
  val legacyAcademyOwnSlots: List<PlanSlot> = emptyList(),
  val alreadyHasEffortFields: Boolean = false,
)

private fun readPlanSlotObject(r: JsonReader): PlanSlot {
  var type = SlotActivityType.REST
  var group: AttributeGroup? = null
  var targetId: String? = null
  var targetName: String? = null
  r.beginObject()
  while (r.hasNext()) {
    when (r.nextName()) {
      "type" -> {
        val raw = if (r.peek() == JsonReader.Token.STRING) r.nextString() else { r.skipValue(); "REST" }
        type = runCatching { SlotActivityType.valueOf(raw) }.getOrDefault(SlotActivityType.REST)
      }
      "group" -> {
        if (r.peek() == JsonReader.Token.STRING) {
          group = runCatching { AttributeGroup.valueOf(r.nextString()) }.getOrNull()
        } else {
          r.skipValue()
        }
      }
      "targetPersonId" -> {
        targetId = if (r.peek() == JsonReader.Token.STRING) r.nextString() else { r.skipValue(); null }
      }
      "targetPersonName" -> {
        targetName = if (r.peek() == JsonReader.Token.STRING) r.nextString() else { r.skipValue(); null }
      }
      else -> r.skipValue()
    }
  }
  r.endObject()
  val resolvedGroup = if (type == SlotActivityType.TRAIN) (group ?: AttributeGroup.ATTACKING) else null
  return PlanSlot(
    type = type,
    group = resolvedGroup,
    targetPersonId = targetId,
    targetPersonName = targetName,
  )
}

private fun readMigration20Context(rawJson: String): Migration20Context {
  var position = Position.ST
  var age = 12
  var hasActiveJob = false
  var isProMode = false
  val monthlySlots = mutableListOf<PlanSlot>()
  val proSlots = mutableListOf<PlanSlot>()
  val academyOwnSlots = mutableListOf<PlanSlot>()
  var alreadyHasEffort = false

  val reader = JsonReader.of(Buffer().writeUtf8(rawJson))
  reader.use { r ->
    r.beginObject()
    while (r.hasNext()) {
      when (r.nextName()) {
        "player" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "position" -> {
                  if (r.peek() == JsonReader.Token.STRING) {
                    position = runCatching { Position.valueOf(r.nextString()) }.getOrDefault(Position.ST)
                  } else {
                    r.skipValue()
                  }
                }
                "age" -> {
                  age = if (r.peek() == JsonReader.Token.NUMBER) r.nextInt() else { r.skipValue(); 12 }
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        "activeJobId" -> {
          hasActiveJob = r.peek() != JsonReader.Token.NULL
          r.skipValue()
        }
        "proCareer" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            isProMode = true
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "weeklySlots" -> {
                  if (r.peek() == JsonReader.Token.BEGIN_ARRAY) {
                    r.beginArray()
                    while (r.hasNext()) {
                      if (r.peek() == JsonReader.Token.BEGIN_OBJECT) proSlots.add(readPlanSlotObject(r))
                      else r.skipValue()
                    }
                    r.endArray()
                  } else {
                    r.skipValue()
                  }
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        "academyWeeklyState" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "mondaySlot", "wednesdaySlot", "sundaySlot" -> {
                  if (r.peek() == JsonReader.Token.BEGIN_OBJECT) academyOwnSlots.add(readPlanSlotObject(r))
                  else r.skipValue()
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        "trainingPlan" -> {
          if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
              when (r.nextName()) {
                "drill1Points", "restPoints" -> {
                  alreadyHasEffort = true
                  r.skipValue()
                }
                "slots" -> {
                  if (r.peek() == JsonReader.Token.BEGIN_ARRAY) {
                    r.beginArray()
                    while (r.hasNext()) {
                      if (r.peek() == JsonReader.Token.BEGIN_OBJECT) monthlySlots.add(readPlanSlotObject(r))
                      else r.skipValue()
                    }
                    r.endArray()
                  } else {
                    r.skipValue()
                  }
                }
                else -> r.skipValue()
              }
            }
            r.endObject()
          } else {
            r.skipValue()
          }
        }
        else -> r.skipValue()
      }
    }
    r.endObject()
  }
  return Migration20Context(
    position = position,
    age = age,
    hasActiveJob = hasActiveJob,
    isProMode = isProMode,
    legacyMonthlySlots = monthlySlots,
    legacyProSlots = proSlots,
    legacyAcademyOwnSlots = academyOwnSlots,
    alreadyHasEffortFields = alreadyHasEffort,
  )
}

/**
 * Migration v19 -> v20 (15-effort-point planner replacing 16 slots / pro weekly / academy own slots):
 * - Updates schemaVersion to 20.
 * - Converts legacy slots into the new 15-point MonthlyPlan.
 */
internal val MigrationV19ToV20: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 19) { rawJson ->
    val ctx = readMigration20Context(rawJson)
    val convertedPlan =
      when {
        ctx.isProMode && ctx.legacyProSlots.any { it.type != SlotActivityType.REST } ->
          MonthlyPlan.fromLegacySlots(
            slots = ctx.legacyProSlots,
            position = ctx.position,
            hasActiveJob = false,
            age = ctx.age,
            isProMode = true,
          )
        !ctx.isProMode &&
          ctx.legacyMonthlySlots.all { it.type == SlotActivityType.REST } &&
          ctx.legacyAcademyOwnSlots.any { it.type != SlotActivityType.REST } ->
          MonthlyPlan.fromLegacySlots(
            slots = List(4) { ctx.legacyAcademyOwnSlots }.flatten(),
            position = ctx.position,
            hasActiveJob = ctx.hasActiveJob,
            age = ctx.age,
            isProMode = false,
          )
        else ->
          MonthlyPlan.fromLegacySlots(
            slots = ctx.legacyMonthlySlots,
            position = ctx.position,
            hasActiveJob = ctx.hasActiveJob,
            age = ctx.age,
            isProMode = ctx.isProMode,
          )
      }

    fun writeConvertedPlan(w: JsonWriter, plan: MonthlyPlan) {
      w.beginObject()
      w.name("drill1Points").value(plan.drill1Points)
      w.name("drill2Points").value(plan.drill2Points)
      if (plan.drill1Group != null) w.name("drill1Group").value(plan.drill1Group.name) else w.name("drill1Group").nullValue()
      if (plan.drill2Group != null) w.name("drill2Group").value(plan.drill2Group.name) else w.name("drill2Group").nullValue()
      w.name("restPoints").value(plan.restPoints)
      w.name("friendsAndFamilyPoints").value(plan.friendsAndFamilyPoints)
      w.name("jobPoints").value(plan.jobPoints)
      w.name("streetMatchPoints").value(plan.streetMatchPoints)
      w.name("informalChallengePoints").value(plan.informalChallengePoints)
      w.endObject()
    }

    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    val reader = JsonReader.of(input)
    val writer = JsonWriter.of(output)
    writer.serializeNulls = true

    var wrotePlan = false
    reader.use { r ->
      writer.use { w ->
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(20)
            }
            "trainingPlan" -> {
              wrotePlan = true
              if (ctx.alreadyHasEffortFields) {
                w.name("trainingPlan")
                copyJsonValue(r, w)
              } else {
                r.skipValue()
                w.name("trainingPlan")
                writeConvertedPlan(w, convertedPlan)
              }
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if (!wrotePlan) {
          w.name("trainingPlan")
          writeConvertedPlan(w, convertedPlan)
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

/**
 * Default v20 -> v21 migration:
 * - Updates schemaVersion to 21.
 * - Converts all saved money fields and R<amount> text bodies from rand to euros at R20 = €1.
 * - Adds clubSquad = null, marketValue = 0, marketValueHistory = [], lastMarketValuePeriod = "".
 */
internal val MigrationV20ToV21: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 20) { rawJson ->
    val moneyKeys =
      setOf(
        "money",
        "entryFee",
        "prize",
        "cost",
        "monthlyWage",
        "monthlyPay",
        "sponsorMonthlyPay",
        "moneyDelta",
        "allowanceEarned",
        "jobEarned",
      )
    val textKeys = setOf("body", "lastDaySummary", "replyOutcomeText")

    fun convertObject(r: JsonReader, w: JsonWriter, isRoot: Boolean = false) {
      r.beginObject()
      w.beginObject()
      val seen = mutableSetOf<String>()
      while (r.hasNext()) {
        val name = r.nextName()
        seen.add(name)
        when {
          isRoot && name == "schemaVersion" -> {
            r.skipValue()
            w.name("schemaVersion").value(21)
          }
          name in moneyKeys && r.peek() == JsonReader.Token.NUMBER -> {
            val randVal = r.nextLong()
            w.name(name).value(Currency.randToEuro(randVal))
          }
          name in textKeys && r.peek() == JsonReader.Token.STRING -> {
            val txt = r.nextString()
            w.name(name).value(Currency.rewriteRandTextToEuro(txt))
          }
          name == "notices" || name == "scoutNotices" -> {
            if (r.peek() == JsonReader.Token.BEGIN_ARRAY) {
              w.name(name)
              r.beginArray()
              w.beginArray()
              while (r.hasNext()) {
                if (r.peek() == JsonReader.Token.STRING) {
                  w.value(Currency.rewriteRandTextToEuro(r.nextString()))
                } else {
                  copyJsonValue(r, w)
                }
              }
              w.endArray()
              r.endArray()
            } else {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
          r.peek() == JsonReader.Token.BEGIN_OBJECT -> {
            w.name(name)
            convertObject(r, w, isRoot = false)
          }
          r.peek() == JsonReader.Token.BEGIN_ARRAY -> {
            w.name(name)
            r.beginArray()
            w.beginArray()
            while (r.hasNext()) {
              if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
                convertObject(r, w, isRoot = false)
              } else {
                copyJsonValue(r, w)
              }
            }
            w.endArray()
            r.endArray()
          }
          else -> {
            w.name(name)
            copyJsonValue(r, w)
          }
        }
      }
      if (isRoot) {
        if ("clubSquad" !in seen) w.name("clubSquad").nullValue()
        if ("marketValue" !in seen) w.name("marketValue").value(0L)
        if ("marketValueHistory" !in seen) {
          w.name("marketValueHistory")
          w.beginArray()
          w.endArray()
        }
        if ("lastMarketValuePeriod" !in seen) w.name("lastMarketValuePeriod").value("")
      }
      w.endObject()
      r.endObject()
    }

    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    JsonReader.of(input).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        convertObject(r, w, isRoot = true)
      }
    }
    output.readUtf8()
  }

val MigrationV21ToV22: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 21) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    JsonReader.of(input).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        val seen = mutableSetOf<String>()
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          seen.add(name)
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(22)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if ("worldSeeded" !in seen) w.name("worldSeeded").value(false)
        if ("lastOffSeasonBatchKey" !in seen) w.name("lastOffSeasonBatchKey").value("")
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private fun backfillKeeperHeightInPlayerObject(r: JsonReader, w: JsonWriter) {
  var position = ""
  var firstName = ""
  var lastName = ""
  var id = ""
  var hasHeight = false
  var heightVal = 0
  val fields = mutableListOf<Pair<String, String>>()

  r.beginObject()
  while (r.hasNext()) {
    val key = r.nextName()
    val tmp = Buffer()
    JsonWriter.of(tmp).use { tw ->
      tw.serializeNulls = true
      copyJsonValue(r, tw)
    }
    val rawVal = tmp.readUtf8()
    when (key) {
      "position" -> position = rawVal.trim('"')
      "firstName" -> firstName = rawVal.trim('"')
      "lastName" -> lastName = rawVal.trim('"')
      "id" -> id = rawVal.trim('"')
      "heightCm" -> {
        hasHeight = true
        heightVal = rawVal.toIntOrNull() ?: 0
      }
    }
    if (key != "heightCm") {
      fields.add(key to rawVal)
    }
  }
  r.endObject()

  val resolvedHeight =
    if (hasHeight && heightVal > 0) heightVal
    else if (position == "GK") MatchStrengthEngine.defaultHeightCm(Position.GK, id.ifBlank { "${firstName}_$lastName" })
    else heightVal

  w.beginObject()
  for ((key, rawVal) in fields) {
    w.name(key)
    JsonReader.of(Buffer().writeUtf8(rawVal)).use { vr -> copyJsonValue(vr, w) }
  }
  w.name("heightCm").value(resolvedHeight)
  w.endObject()
}

private fun backfillKeeperHeightInClubSquad(r: JsonReader, w: JsonWriter) {
  if (r.peek() == JsonReader.Token.NULL) {
    r.nextNull<Unit>()
    w.nullValue()
    return
  }
  r.beginObject()
  w.beginObject()
  while (r.hasNext()) {
    val key = r.nextName()
    w.name(key)
    if (key == "players" && r.peek() == JsonReader.Token.BEGIN_ARRAY) {
      r.beginArray()
      w.beginArray()
      while (r.hasNext()) {
        if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
          backfillKeeperHeightInPlayerObject(r, w)
        } else {
          copyJsonValue(r, w)
        }
      }
      w.endArray()
      r.endArray()
    } else {
      copyJsonValue(r, w)
    }
  }
  w.endObject()
  r.endObject()
}

val MigrationV22ToV23: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 22) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    JsonReader.of(input).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        r.beginObject()
        w.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(23)
            }
            "player" -> {
              w.name("player")
              if (r.peek() == JsonReader.Token.BEGIN_OBJECT) {
                backfillKeeperHeightInPlayerObject(r, w)
              } else {
                copyJsonValue(r, w)
              }
            }
            "clubSquad" -> {
              w.name("clubSquad")
              backfillKeeperHeightInClubSquad(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

val MigrationV23ToV24: SaveMigrationStep =
  SaveMigrationStep(fromVersion = 23) { rawJson ->
    val input = Buffer().writeUtf8(rawJson)
    val output = Buffer()
    JsonReader.of(input).use { r ->
      JsonWriter.of(output).use { w ->
        w.serializeNulls = true
        r.beginObject()
        w.beginObject()
        var hasLeagueSeasons = false
        while (r.hasNext()) {
          val name = r.nextName()
          when (name) {
            "schemaVersion" -> {
              r.skipValue()
              w.name("schemaVersion").value(24)
            }
            "leagueSeasons" -> {
              hasLeagueSeasons = true
              w.name("leagueSeasons")
              copyJsonValue(r, w)
            }
            else -> {
              w.name(name)
              copyJsonValue(r, w)
            }
          }
        }
        if (!hasLeagueSeasons) {
          w.name("leagueSeasons").beginObject().endObject()
        }
        w.endObject()
        r.endObject()
      }
    }
    output.readUtf8()
  }

private val ALL_MIGRATION_STEPS: List<SaveMigrationStep> =
  listOf(
    MigrationV1ToV2,
    MigrationV2ToV3,
    MigrationV3ToV4,
    MigrationV4ToV5,
    MigrationV5ToV6,
    MigrationV6ToV7,
    MigrationV7ToV8,
    MigrationV8ToV9,
    MigrationV9ToV10,
    MigrationV10ToV11,
    MigrationV11ToV12,
    MigrationV12ToV13,
    MigrationV13ToV14,
    MigrationV14ToV15,
    MigrationV15ToV16,
    MigrationV16ToV17,
    MigrationV17ToV18,
    MigrationV18ToV19,
    MigrationV19ToV20,
    MigrationV20ToV21,
    MigrationV21ToV22,
    MigrationV22ToV23,
    MigrationV23ToV24,
  )

fun defaultSaveMigrator(): SaveMigrator =
  SaveMigrator(
    targetVersion = CURRENT_SAVE_SCHEMA_VERSION,
    steps = ALL_MIGRATION_STEPS,
  )

class SaveMigrator(
  private val targetVersion: Int = CURRENT_SAVE_SCHEMA_VERSION,
  private val steps: List<SaveMigrationStep> = ALL_MIGRATION_STEPS,
) {
  fun migrateToLatest(rawJson: String): MigrationResult {
    if (rawJson.isBlank()) {
      return MigrationResult.Failed("Save file is empty.")
    }

    val detectedVersion = try {
      readSchemaVersion(rawJson)
    } catch (e: JsonEncodingException) {
      return MigrationResult.Failed("Save file contains invalid JSON.")
    } catch (e: JsonDataException) {
      return MigrationResult.Failed("Save schema version is invalid.")
    } catch (e: Exception) {
      return MigrationResult.Failed("Could not inspect save schema version.")
    }

    if (detectedVersion == null) {
      return MigrationResult.Failed("Save file is missing schemaVersion.")
    }
    if (detectedVersion < 1) {
      return MigrationResult.Failed("Unsupported save version: $detectedVersion.")
    }
    if (detectedVersion > targetVersion) {
      return MigrationResult.Failed(
        "Save version $detectedVersion is newer than supported version $targetVersion."
      )
    }

    var currentJson = rawJson
    var currentVersion = detectedVersion
    val stepMap = steps.associateBy { it.fromVersion }

    while (currentVersion < targetVersion) {
      val step = stepMap[currentVersion]
        ?: return MigrationResult.Failed(
          "No migration available from save version $currentVersion to ${currentVersion + 1}."
        )
      currentJson = try {
        step.migrate(currentJson)
      } catch (e: Exception) {
        return MigrationResult.Failed("Failed while upgrading save from version $currentVersion.")
      }
      currentVersion += 1
    }

    return MigrationResult.Ready(json = currentJson, originalVersion = detectedVersion)
  }

  private fun readSchemaVersion(rawJson: String): Int? {
    val buffer = Buffer().writeUtf8(rawJson)
    val reader = JsonReader.of(buffer)
    reader.use { r ->
      if (r.peek() != JsonReader.Token.BEGIN_OBJECT) {
        throw JsonDataException("Expected root JSON object")
      }
      var version: Int? = null
      r.beginObject()
      while (r.hasNext()) {
        when (r.nextName()) {
          "schemaVersion" -> {
            if (r.peek() != JsonReader.Token.NUMBER) {
              throw JsonDataException("schemaVersion must be an integer")
            }
            version = r.nextInt()
          }
          else -> r.skipValue()
        }
      }
      r.endObject()
      return version
    }
  }
}
