package com.example.domain.logic

import com.example.domain.model.Archetype
import com.example.domain.model.AttackingAttributes
import com.example.domain.model.AttributeValue
import com.example.domain.model.BallControlAttributes
import com.example.domain.model.ClubCoach
import com.example.domain.model.ClubDefinition
import com.example.domain.model.ClubPlayer
import com.example.domain.model.ClubPlayerStats
import com.example.domain.model.ClubSquadState
import com.example.domain.model.ClubTier
import com.example.domain.model.DefendingAttributes
import com.example.domain.model.GoalkeeperAttributes
import com.example.domain.model.MarketValueEntry
import com.example.domain.model.MentalityAttributes
import com.example.domain.model.PassingAndSetPiecesAttributes
import com.example.domain.model.PlayerAttributes
import com.example.domain.model.Position
import com.example.domain.model.PowerAndFitnessAttributes
import com.example.domain.model.SaveGame
import com.example.domain.model.SpeedAttributes
import com.example.domain.model.SquadLevel
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Generates and maintains persisted squads for all 6 levels of the player's current club:
 * U13, U15, U16, U19, U21, and First team (18 players each including the user at their level, 1 coach each).
 * Discarded and regenerated once when changing clubs; never rerolled while at the same club.
 */
object ClubSquadEngine {

  /**
   * Ensures [save.clubSquad] exists for [club] (generated once, never rerolled).
   * If [club] is null, discards any saved club squad.
   */
  fun ensureClubSquad(
    save: SaveGame,
    club: ClubDefinition?,
    archetypes: List<Archetype> = emptyList(),
  ): SaveGame {
    if (club == null) {
      val updatedUser = ensureInitialUserValue(save, null)
      return if (updatedUser.clubSquad != null) updatedUser.copy(clubSquad = null) else updatedUser
    }

    val existing = save.clubSquad
    if (existing != null && existing.clubId == club.id && existing.players.isNotEmpty() && existing.coaches.size == SquadLevel.entries.size) {
      return ensureInitialUserValue(save, club)
    }

    val userLevel = SquadLevel.forSave(save)
    val generated = generateForClub(save, club, userLevel, archetypes)
    val withSquad = save.copy(clubSquad = generated)
    return ensureInitialUserValue(withSquad, club)
  }

  /** Generates all 6 club squads (25 for PL/Championship first team, 18 otherwise, including the user at [userLevel], 1 coach each). */
  fun generateForClub(
    save: SaveGame,
    club: ClubDefinition,
    userLevel: SquadLevel,
    archetypes: List<Archetype> = emptyList(),
  ): ClubSquadState {
    val seed = "${save.player.name}:${club.id}:${save.player.gameDate.take(4)}".hashCode().toLong() xor 0x5DEECE66DL
    val rng = Random(seed)
    val usedNames = mutableSetOf(save.player.name)
    val coaches = mutableListOf<ClubCoach>()
    val players = mutableListOf<ClubPlayer>()
    val periodKey = MarketValueEngine.periodKey(save.player.gameDate)

    SquadLevel.entries.forEach { level ->
      val excludeUserPosition = if (level == userLevel) save.player.position else null
      val (coach, squad) =
        WorldPlayerGenerator.generateSquad(
          club = club,
          level = level,
          usedNames = usedNames,
          gameDate = save.player.gameDate,
          archetypes = archetypes,
          rng = rng,
          excludeUserPosition = excludeUserPosition,
        )
      coaches.add(coach)
      players.addAll(squad)
    }

    return ClubSquadState(
      clubId = club.id,
      lastValuedPeriod = periodKey,
      coaches = coaches,
      players = players,
    )
  }

  /**
   * Updates market values for the user and all saved club players when entering January or July.
   * Safe to call repeatedly: guarded by period key ("YYYY-01" / "YYYY-07").
   */
  fun updateMarketValuesIfDue(save: SaveGame, club: ClubDefinition?): SaveGame {
    val isoDate = save.player.gameDate
    if (!MarketValueEngine.isUpdateMonth(isoDate)) return ensureInitialUserValue(save, club)
    val periodKey = MarketValueEngine.periodKey(isoDate)
    val userDue = save.lastMarketValuePeriod != periodKey
    val squad = save.clubSquad
    val squadDue = squad != null && squad.lastValuedPeriod != periodKey
    if (!userDue && !squadDue) return save

    var updated = save
    if (userDue) {
      val userStats = statsFromUserTally(save)
      val userLevel = SquadLevel.forSave(save)
      val newUserValue =
        MarketValueEngine.calculate(
          attributes = save.player.attributes,
          age = save.player.age,
          level = userLevel,
          club = club,
          position = save.player.position,
          stats = userStats,
        )
      updated =
        updated.copy(
          marketValue = newUserValue,
          marketValueHistory = MarketValueEngine.appendHistory(save.marketValueHistory, isoDate, newUserValue, save.marketValue),
          lastMarketValuePeriod = periodKey,
        )
    }

    if (squadDue && squad != null) {
      val updatedPlayers =
        squad.players.map { p ->
          val newValue =
            MarketValueEngine.calculate(
              attributes = p.attributes,
              age = p.age,
              level = p.level,
              club = club,
              position = p.position,
              stats = p.seasonStats,
            )
          p.copy(
            marketValue = newValue,
            marketValueHistory = MarketValueEngine.appendHistory(p.marketValueHistory, isoDate, newValue, p.marketValue),
          )
        }
      updated = updated.copy(clubSquad = squad.copy(lastValuedPeriod = periodKey, players = updatedPlayers))
    }
    return updated
  }

  /** Ages all saved club players and coaches by +1 every January without rerolling anyone. */
  fun ageSquadForNewYear(save: SaveGame): SaveGame {
    val squad = save.clubSquad ?: return save
    return save.copy(
      clubSquad =
        squad.copy(
          coaches = squad.coaches.map { it.copy(age = it.age + 1) },
          players = squad.players.map { it.copy(age = it.age + 1) },
        )
    )
  }

  /** Resets season stats and captures fresh season-start attribute baselines for saved club players. */
  fun startNewSeasonForSquad(save: SaveGame): SaveGame {
    val squad = save.clubSquad ?: return save
    return save.copy(
      clubSquad =
        squad.copy(
          coaches = squad.coaches.map { it.copy(won = 0, drawn = 0, lost = 0) },
          players =
            squad.players.map { p ->
              p.copy(
                seasonStats = ClubPlayerStats(),
                seasonBaseline = buildBaseline(p.position, p.attributes),
              )
            },
        )
    )
  }

  /** Records one played league fixture's stats onto the saved club squad at [level] (never rerolls names). */
  fun recordLeagueMatchStats(
    save: SaveGame,
    level: SquadLevel,
    clubWon: Boolean,
    clubDrawn: Boolean,
    goalsFor: Int,
    goalsAgainst: Int,
    userPlayed: Boolean,
    userGoals: Int = 0,
    userAssists: Int = 0,
    seed: Long = 0L,
  ): SaveGame {
    val squad = save.clubSquad ?: return save
    val rng = Random(seed xor squad.clubId.hashCode().toLong())
    val updatedCoaches =
      squad.coaches.map { coach ->
        if (coach.level != level) coach
        else coach.copy(
          won = coach.won + if (clubWon) 1 else 0,
          drawn = coach.drawn + if (clubDrawn) 1 else 0,
          lost = coach.lost + if (!clubWon && !clubDrawn) 1 else 0,
        )
      }

    val levelIndices = squad.players.indices.filter { squad.players[it].level == level }
    val needCount = if (userPlayed) 10 else 11
    val selected = levelIndices.shuffled(rng).take(needCount.coerceAtMost(levelIndices.size)).toSet()
    val scorerCount = (goalsFor - if (userPlayed) userGoals else 0).coerceAtLeast(0)
    val assistCount = (goalsFor - if (userPlayed) userAssists else 0).coerceAtLeast(0)
    val selectedList = selected.toList()
    val goalMap = mutableMapOf<Int, Int>()
    val assistMap = mutableMapOf<Int, Int>()
    if (selectedList.isNotEmpty()) {
      repeat(scorerCount) {
        val scorer = selectedList.maxByOrNull { scoringWeight(squad.players[it].position) * rng.nextDouble() } ?: return@repeat
        goalMap[scorer] = (goalMap[scorer] ?: 0) + 1
      }
      repeat(assistCount) {
        if (rng.nextDouble() < 0.72) {
          val assister = selectedList.maxByOrNull { assistWeight(squad.players[it].position) * rng.nextDouble() } ?: return@repeat
          assistMap[assister] = (assistMap[assister] ?: 0) + 1
        }
      }
    }
    val cleanSheet = goalsAgainst == 0
    val updatedPlayers =
      squad.players.mapIndexed { idx, p ->
        if (idx !in selected) {
          p
        } else {
          val g = goalMap[idx] ?: 0
          val a = assistMap[idx] ?: 0
          val tackles =
            when (p.position) {
              Position.CB, Position.LB, Position.RB, Position.CDM -> rng.nextInt(1, 5)
              Position.CM, Position.CAM, Position.LM, Position.RM -> rng.nextInt(0, 3)
              else -> rng.nextInt(0, 2)
            }
          val saves = if (p.position == Position.GK) rng.nextInt(1, 6) else 0
          val cs = if (cleanSheet && (p.position == Position.GK || p.position == Position.CB || p.position == Position.LB || p.position == Position.RB)) 1 else 0
          val matchRating =
            (6.5 + (if (clubWon) 0.4 else if (clubDrawn) 0.0 else -0.3) + g * 0.55 + a * 0.35 + rng.nextDouble(-0.5, 0.5))
              .coerceIn(4.5, 9.5)
          val prev = p.seasonStats
          p.copy(
            seasonStats =
              prev.copy(
                appearances = prev.appearances + 1,
                goals = prev.goals + g,
                assists = prev.assists + a,
                tackles = prev.tackles + tackles,
                saves = prev.saves + saves,
                cleanSheets = prev.cleanSheets + cs,
                ratingSum = prev.ratingSum + matchRating,
              )
          )
        }
      }

    return save.copy(clubSquad = squad.copy(coaches = updatedCoaches, players = updatedPlayers))
  }

  /** Builds a fresh season-start baseline map keyed by CoreAttribute.name. */
  fun buildBaseline(position: Position, attributes: PlayerAttributes): Map<String, Double> =
    CoreAttribute.entries
      .filter { position.isGoalkeeper || it.category != "Goalkeeping" }
      .mapNotNull { core -> core.exact(attributes)?.let { core.name to it } }
      .toMap()

  private fun ensureInitialUserValue(save: SaveGame, club: ClubDefinition?): SaveGame {
    if (save.marketValue > 0L && save.marketValueHistory.isNotEmpty() && save.lastMarketValuePeriod.isNotBlank()) {
      return save
    }
    val userStats = statsFromUserTally(save)
    val userLevel = SquadLevel.forSave(save)
    val value =
      MarketValueEngine.calculate(
        attributes = save.player.attributes,
        age = save.player.age,
        level = userLevel,
        club = club,
        position = save.player.position,
        stats = userStats,
      )
    val periodKey = MarketValueEngine.periodKey(save.player.gameDate)
    val history =
      if (save.marketValueHistory.isEmpty()) {
        listOf(MarketValueEntry(save.player.gameDate, MarketValueEngine.periodLabel(save.player.gameDate), value, 0L))
      } else {
        save.marketValueHistory
      }
    return save.copy(
      marketValue = value,
      marketValueHistory = history,
      lastMarketValuePeriod = save.lastMarketValuePeriod.ifBlank { periodKey },
    )
  }

  private fun statsFromUserTally(save: SaveGame): ClubPlayerStats {
    val t = save.seasonTally
    return ClubPlayerStats(
      appearances = t.appearances,
      goals = t.goals,
      assists = t.assists,
      tackles = t.tackles,
      saves = t.saves,
      cleanSheets = 0,
      ratingSum = if (t.appearances > 0) t.averageRating * t.appearances else 0.0,
    )
  }

  private fun scoringWeight(position: Position): Double =
    when (position) {
      Position.ST -> 10.0
      Position.LW, Position.RW -> 6.0
      Position.CAM -> 5.0
      Position.LM, Position.RM, Position.CM -> 3.0
      Position.CB, Position.CDM -> 2.0
      Position.LB, Position.RB -> 1.0
      Position.GK -> 0.0
    }

  private fun assistWeight(position: Position): Double =
    when (position) {
      Position.CAM, Position.LM, Position.RM, Position.LW, Position.RW -> 6.0
      Position.CM -> 5.0
      Position.ST, Position.LB, Position.RB -> 3.0
      Position.CDM -> 2.0
      Position.CB -> 1.0
      Position.GK -> 0.0
    }
}
