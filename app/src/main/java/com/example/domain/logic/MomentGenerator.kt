package com.example.domain.logic

import com.example.domain.model.AttributeKey
import com.example.domain.model.AttributeKey.*
import com.example.domain.model.ChoiceRisk.H
import com.example.domain.model.ChoiceRisk.L
import com.example.domain.model.ChoiceRisk.M
import com.example.domain.model.MatchMoment
import com.example.domain.model.MomentChoice
import com.example.domain.model.MomentGroup
import com.example.domain.model.MomentSize
import kotlin.random.Random

/**
 * Randomly generated moments that flow into each other.
 *
 * A moment is fully described by its id (`gen|group|phase|step|link|salt`), so it can be rebuilt
 * after the app is closed without adding anything to the save file.
 */
object MomentGenerator {
  enum class Phase(val isBig: Boolean) {
    /** Your team has the ball and is building a move. */
    BUILD(false),
    /** A goal is on. */
    CHANCE(true),
    /** The opponents have the ball. */
    DEFEND(false),
    /** The opponents are about to score. */
    DANGER(true),
    /** A defender or keeper has just won the ball. */
    COUNTER(false),
  }

  /** How the previous decision led here. */
  enum class Link { START, PASSED, CARRIED, WON, LOST }

  private enum class Kind { PASS, CARRY, SHOOT, STOP }

  private data class Option(val label: String, val attribute: AttributeKey, val risk: com.example.domain.model.ChoiceRisk, val kind: Kind)

  private data class Spec(val group: MomentGroup, val phase: Phase, val step: Int, val link: Link, val salt: Long)

  data class Next(val id: String, val isBig: Boolean)

  const val MAX_STEPS: Int = 4
  private const val PREFIX = "gen|"

  private fun id(group: MomentGroup, phase: Phase, step: Int, link: Link, salt: Long) =
    "$PREFIX${group.name}|${phase.name}|$step|${link.name}|$salt"

  private fun parse(id: String): Spec? {
    if (!id.startsWith(PREFIX)) return null
    val parts = id.split('|')
    if (parts.size != 6) return null
    return Spec(
      group = MomentGroup.entries.firstOrNull { it.name == parts[1] } ?: return null,
      phase = Phase.entries.firstOrNull { it.name == parts[2] } ?: return null,
      step = parts[3].toIntOrNull() ?: return null,
      link = Link.entries.firstOrNull { it.name == parts[4] } ?: return null,
      salt = parts[5].toLongOrNull() ?: return null,
    )
  }

  /** Id for the first moment of a new passage of play. */
  fun opening(group: MomentGroup, isBig: Boolean, rng: Random): String {
    val phase =
      if (group.isDefensive) {
        if (isBig) Phase.DANGER else Phase.DEFEND
      } else {
        if (isBig) Phase.CHANCE else Phase.BUILD
      }
    return id(group, phase, 0, Link.START, rng.nextLong())
  }

  fun moment(momentId: String): MatchMoment? {
    val spec = parse(momentId) ?: return null
    val rng = Random(spec.salt)
    val options = options(spec.group, spec.phase).shuffled(rng)
    // Always offer at least two different kinds of action where the phase has them.
    val first = options.first()
    val second = options.firstOrNull { it.kind != first.kind } ?: options[1]
    val picked = mutableListOf(first, second)
    if (rng.nextBoolean()) options.firstOrNull { it !in picked }?.let { picked.add(it) }

    val (success, failure) = outcomes(spec.group, spec.phase)
    return MatchMoment(
      id = momentId,
      group = spec.group,
      size = if (spec.phase.isBig) MomentSize.B else MomentSize.S,
      situation = "${linkText(spec.link, rng)}${situation(spec.group, spec.phase, rng)}".trim(),
      choices = picked.map { MomentChoice(it.label, it.attribute, it.risk) },
      successText = success,
      failureText = failure,
    )
  }

  /** Where play goes after a decision, or null when the passage of play is over. */
  fun followUp(momentId: String, choiceLabel: String, succeeded: Boolean, rng: Random): Next? {
    val spec = parse(momentId) ?: return null
    if (spec.phase.isBig || spec.step + 1 >= MAX_STEPS) return null
    val roll = rng.nextDouble()
    val (phase, link) =
      when (spec.phase) {
        Phase.BUILD, Phase.COUNTER -> {
          if (succeeded) {
            val passed = options(spec.group, spec.phase).any { it.label == choiceLabel && it.kind == Kind.PASS }
            val link = if (passed) Link.PASSED else Link.CARRIED
            when {
              spec.phase == Phase.COUNTER -> if (roll < 0.40) Phase.COUNTER to link else return null
              roll < 0.29 -> Phase.CHANCE to link
              roll < 0.65 -> Phase.BUILD to link
              else -> return null
            }
          } else if (spec.phase == Phase.COUNTER && roll < 0.25) {
            Phase.DANGER to Link.LOST
          } else {
            return null
          }
        }
        Phase.DEFEND ->
          when {
            !succeeded && roll < 0.28 -> Phase.DANGER to Link.LOST
            succeeded && roll < 0.45 -> Phase.COUNTER to Link.WON
            else -> return null
          }
        Phase.CHANCE, Phase.DANGER -> return null
      }
    return Next(id(spec.group, phase, spec.step + 1, link, rng.nextLong()), phase.isBig)
  }

  fun isAssist(momentId: String, choiceLabel: String): Boolean {
    val spec = parse(momentId) ?: return false
    return spec.phase == Phase.CHANCE &&
      options(spec.group, spec.phase).any { it.label == choiceLabel && it.kind == Kind.PASS }
  }

  /** True when winning this moment stops the opponents (a tackle, or a save for a keeper). */
  fun isStop(momentId: String): Boolean {
    val phase = parse(momentId)?.phase ?: return false
    return phase == Phase.DEFEND || phase == Phase.DANGER
  }

  private fun <T> Random.pick(vararg items: T): T = items[nextInt(items.size)]

  private fun linkText(link: Link, rng: Random): String =
    when (link) {
      Link.START -> ""
      Link.PASSED ->
        rng.pick(
          "Your pass finds him, he draws a man and gives it straight back. ",
          "He takes your pass, switches it wide and it comes back to you. ",
          "He holds it up and slips you through. ",
          "He carries it forward and picks you out again. ",
        )
      Link.CARRIED -> rng.pick("You keep it and drive on. ", "You've made yourself a yard. ", "The move is still alive. ")
      Link.WON -> rng.pick("You've won it back! ", "The ball is yours. ")
      Link.LOST -> rng.pick("They break from that! ", "They punish the loose ball. ")
    }

  private fun situation(group: MomentGroup, phase: Phase, rng: Random): String {
    val pressure = rng.pick(
        "A marker is tight.", "Two of them close in.", "You have a yard of space.", "A defender rushes you.",
        "He's backing off.", "A runner goes beyond you.", "Your teammate calls for it.", "You feel him behind you.",
        "The pass lane is open.", "They're out of shape.",
      )
    return when (phase) {
      Phase.BUILD -> {
        val where =
          when (group) {
            MomentGroup.ATT -> rng.pick("Back to goal near their box.", "You drop off the front line.", "You peel off the centre-half.", "You chase it into the channel.", "A long ball drops to you.", "You pull wide of the box.", "You are on the last shoulder.")
            MomentGroup.WIDE -> rng.pick("On the ball by the touchline.", "Wide in their half.", "Cutting in off the wing.", "You collect a switch of play.", "Near the corner flag.", "Your full-back overlaps.", "You drift inside.")
            else -> rng.pick("On the ball in midfield.", "In the centre circle.", "Between their lines.", "You pick up a loose ball.", "You receive from your defence.", "Just outside their third.", "You turn in space near halfway.")
          }
        "$where $pressure"
      }
      Phase.CHANCE -> {
        val where =
          when (group) {
            MomentGroup.ATT -> rng.pick("You're in the box!", "One-on-one with the keeper!", "It drops to you at the penalty spot!")
            MomentGroup.WIDE -> rng.pick("You're at the edge of the box!", "You've got to the byline!", "You're through on the angle!")
            else -> rng.pick("A shooting chance at the edge of the box!", "You burst into the area!", "Their defence is wide open!")
          }
        "$where " + rng.pick("A teammate is screaming for it.", "The keeper comes out.", "A defender is sliding in.")
      }
      Phase.DEFEND ->
        if (group == MomentGroup.GK) {
          rng.pick("A cross is swinging in.", "A through ball races towards your box.", "Their winger is shaping to cross.", "A long ball drops behind your defence.")
        } else {
          rng.pick("Their winger runs at you.", "Their striker has his back to you.", "A runner goes in behind you.", "A cross is coming into your box.", "Their midfielder looks for a pass past you.")
        }
      Phase.DANGER ->
        if (group == MomentGroup.GK) {
          rng.pick("Their striker is one-on-one with you!", "A shot is flying towards the corner!", "A free header from six yards!")
        } else {
          rng.pick("Their striker is through, only you can stop him!", "A two-on-one and you're the last man!", "He pulls the trigger inside your box!", "A free man at the back post!")
        }
      Phase.COUNTER ->
        if (group == MomentGroup.GK) {
          "The ball is in your hands. " + rng.pick("Their forwards are pushing up.", "Your winger is already running.", "Your defenders want it short.")
        } else {
          rng.pick("You're deep in your own half.", "You step out from the back.", "You have the ball by your box.") + " $pressure"
        }
    }
  }

  private fun outcomes(group: MomentGroup, phase: Phase): Pair<String, String> =
    when (phase) {
      Phase.BUILD, Phase.COUNTER -> "It comes off." to "You lose the ball."
      Phase.CHANCE -> "It's in the net!" to "The chance is gone."
      Phase.DEFEND -> "You deal with it." to "He gets the better of you."
      Phase.DANGER ->
        (if (group == MomentGroup.GK) "A huge save!" else "A brilliant block!") to "They score."
    }

  private fun options(group: MomentGroup, phase: Phase): List<Option> =
    when (phase) {
      Phase.BUILD ->
        listOf(
          Option("Simple pass", PASSING, L, Kind.PASS),
          Option("Through ball", VISION, H, Kind.PASS),
          Option("Switch play", PASSING, M, Kind.PASS),
          Option("Play a one-two", TEAMWORK, M, Kind.PASS),
          Option("Take him on", DRIBBLING, H, Kind.CARRY),
          Option("Shield it", STRENGTH, L, Kind.CARRY),
          Option("Turn and drive", AGILITY, M, Kind.CARRY),
          Option("Knock it past him", PACE, M, Kind.CARRY),
        )
      Phase.CHANCE ->
        listOf(
          Option("Shoot low", SHOOTING, M, Kind.SHOOT),
          Option("Curl it", FLAIR, H, Kind.SHOOT),
          Option("Place it", COMPOSURE, L, Kind.SHOOT),
          Option("Go round the keeper", DRIBBLING, H, Kind.CARRY),
          Option("Square it", VISION, L, Kind.PASS),
          if (group == MomentGroup.WIDE) Option("Whip it in", CROSSING, M, Kind.PASS) else Option("Slide him in", PASSING, M, Kind.PASS),
        )
      Phase.DEFEND ->
        if (group == MomentGroup.GK) {
          listOf(
            Option("Come and claim", HANDLING, M, Kind.STOP),
            Option("Punch clear", JUMPING, L, Kind.STOP),
            Option("Sweep it up", ANTICIPATION, H, Kind.STOP),
            Option("Hold your line", CONCENTRATION, L, Kind.STOP),
          )
        } else {
          listOf(
            Option("Tackle", TACKLING, H, Kind.STOP),
            Option("Jockey him", POSITIONING, L, Kind.STOP),
            Option("Intercept", ANTICIPATION, M, Kind.STOP),
            Option("Get tight", MARKING, M, Kind.STOP),
            Option("Use your body", STRENGTH, M, Kind.STOP),
          )
        }
      Phase.DANGER ->
        if (group == MomentGroup.GK) {
          listOf(
            Option("Dive", REFLEXES, M, Kind.STOP),
            Option("Rush him", ONE_ON_ONES, H, Kind.STOP),
            Option("Stay big", POSITIONING, L, Kind.STOP),
            Option("Read the shot", ANTICIPATION, M, Kind.STOP),
          )
        } else {
          listOf(
            Option("Sliding tackle", TACKLING, H, Kind.STOP),
            Option("Block the shot", POSITIONING, M, Kind.STOP),
            Option("Recovery sprint", PACE, M, Kind.STOP),
            Option("Force him wide", DECISIONS, L, Kind.STOP),
          )
        }
      Phase.COUNTER ->
        if (group == MomentGroup.GK) {
          listOf(
            Option("Roll it short", DISTRIBUTION, L, Kind.PASS),
            Option("Long kick", DISTRIBUTION, H, Kind.PASS),
            Option("Throw it wide", DECISIONS, M, Kind.PASS),
          )
        } else {
          listOf(
            Option("Pass it out", PASSING, L, Kind.PASS),
            Option("Long ball", VISION, H, Kind.PASS),
            Option("Carry it out", DRIBBLING, M, Kind.CARRY),
            Option("Clear it", COMPOSURE, L, Kind.CARRY),
          )
        }
    }
}
