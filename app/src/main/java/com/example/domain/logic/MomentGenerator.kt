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

  private data class Spec(val group: MomentGroup, val phase: Phase, val step: Int, val link: Link, val salt: Long, val scene: String?)

  /** A forward's situation with its own choices. [flows] marks ones that can happen mid-move. */
  private data class Scene(val key: String, val phase: Phase, val flows: Boolean, val text: String, val options: List<Option>)

  private fun pass(label: String, attribute: AttributeKey, risk: com.example.domain.model.ChoiceRisk) = Option(label, attribute, risk, Kind.PASS)

  private fun carry(label: String, attribute: AttributeKey, risk: com.example.domain.model.ChoiceRisk) = Option(label, attribute, risk, Kind.CARRY)

  private fun shot(label: String, attribute: AttributeKey, risk: com.example.domain.model.ChoiceRisk) = Option(label, attribute, risk, Kind.SHOOT)

  private val forwardScenes: List<Scene> =
    listOf(
      // Finishing
      Scene("backpost", Phase.CHANCE, true, "A cross is floating to the back post!",
        listOf(shot("Header", HEADING, M), shot("Volley", SHOOTING, H), pass("Cushion it back", FIRST_TOUCH, L))),
      Scene("nearpost", Phase.CHANCE, true, "A low cross fizzes to the near post!",
        listOf(shot("Flick it goalwards", FLAIR, H), shot("Dive in", ANTICIPATION, M), pass("Leave it for him", DECISIONS, M))),
      Scene("rebound", Phase.CHANCE, true, "The keeper spills a shot six yards out!",
        listOf(shot("Stab it in", ANTICIPATION, L), shot("Lift it over him", COMPOSURE, M), pass("Lay it back", VISION, M))),
      Scene("oneonone", Phase.CHANCE, true, "You're one-on-one with the keeper!",
        listOf(shot("Slot it", COMPOSURE, M), shot("Chip him", FLAIR, H), carry("Go round him", DRIBBLING, H))),
      Scene("edge", Phase.CHANCE, true, "It sits up for you at the edge of the box!",
        listOf(shot("Curl it", FLAIR, H), shot("Drive it low", SHOOTING, M), pass("One-two", TEAMWORK, L))),
      Scene("angle", Phase.CHANCE, true, "You're in on a tight angle!",
        listOf(shot("Beat him near post", SHOOTING, H), shot("Across goal", COMPOSURE, M), pass("Cut it back", PASSING, L))),
      Scene("loose", Phase.CHANCE, true, "A loose ball drops in a crowded box!",
        listOf(shot("Hit it first time", SHOOTING, H), shot("Take a touch and shoot", FIRST_TOUCH, M), shot("Hook it in", AGILITY, M))),
      Scene("offline", Phase.CHANCE, false, "Their keeper is way off his line!",
        listOf(shot("Lob him", FLAIR, H), carry("Run at him", DRIBBLING, M), pass("Square it", VISION, L))),
      Scene("penalty", Phase.CHANCE, false, "Penalty! You grab the ball.",
        listOf(shot("Low corner", PENALTIES, L), shot("Top corner", PENALTIES, H), shot("Down the middle", COMPOSURE, M))),
      Scene("freekick", Phase.CHANCE, false, "Free kick just outside the box.",
        listOf(shot("Over the wall", FREE_KICKS, M), shot("Keeper's side", FREE_KICKS, H), pass("Cross it in", CROSSING, L))),
      Scene("corner", Phase.CHANCE, false, "A corner to your side.",
        listOf(shot("Attack the near post", ANTICIPATION, M), shot("Peel to the back", JUMPING, H), pass("Block for a teammate", STRENGTH, L))),
      // Build-up
      Scene("backtogoal", Phase.BUILD, true, "Back to goal, the centre-half tight on you.",
        listOf(carry("Turn him", STRENGTH, H), pass("Lay it off", FIRST_TOUCH, L), carry("Shield it", BALANCE, M))),
      Scene("longball", Phase.BUILD, false, "A long ball is dropping towards you.",
        listOf(pass("Flick it on", HEADING, M), carry("Chest it down", FIRST_TOUCH, M), carry("Spin in behind", PACE, H))),
      Scene("dropdeep", Phase.BUILD, true, "You drop deep and take it in space.",
        listOf(pass("Spray it wide", PASSING, M), pass("Give and go", TEAMWORK, L), carry("Carry it forward", DRIBBLING, H))),
      Scene("channel", Phase.BUILD, true, "You chase it into the channel.",
        listOf(carry("Cut inside", AGILITY, M), pass("Cross it", CROSSING, H), carry("Hold it up", STRENGTH, L))),
      Scene("counter", Phase.BUILD, false, "Counter-attack! You lead the break.",
        listOf(carry("Drive forward", ACCELERATION, M), pass("Slip a runner in", VISION, H), pass("Find the winger", PASSING, L))),
      Scene("lastman", Phase.BUILD, true, "Only the last defender is in your way.",
        listOf(carry("Knock it past him", PACE, M), carry("Step-over", DRIBBLING, H), pass("Wait for support", DECISIONS, L))),
      Scene("keepertouch", Phase.BUILD, false, "Their keeper takes a heavy touch.",
        listOf(carry("Charge him down", ACCELERATION, H), carry("Block the pass", POSITIONING, L), carry("Force him wide", WORK_RATE, M))),
      Scene("backpass", Phase.BUILD, false, "A defender's back-pass is short.",
        listOf(carry("Sprint for it", PACE, H), carry("Cut off the keeper", ANTICIPATION, M), carry("Press the defender", WORK_RATE, L))),
      Scene("throughball", Phase.BUILD, false, "Your midfielder shapes to play you through.",
        listOf(carry("Run early", ACCELERATION, H), carry("Hold your run", POSITIONING, L), carry("Come short", FIRST_TOUCH, M))),
    )

  private fun pickScene(phase: Phase, rng: Random, midMove: Boolean, used: Set<String>): String {
    val pool = forwardScenes.filter { it.phase == phase && (!midMove || it.flows) }
    val fresh = pool.filter { it.key !in used }.ifEmpty { pool }
    return fresh[rng.nextInt(fresh.size)].key
  }

  private fun optionsFor(spec: Spec): List<Option> =
    forwardScenes.firstOrNull { it.key == spec.scene }?.options ?: options(spec.group, spec.phase)

  data class Next(val id: String, val isBig: Boolean)

  const val MAX_STEPS: Int = 4
  private const val PREFIX = "gen|"

  private fun id(group: MomentGroup, phase: Phase, step: Int, link: Link, salt: Long, scene: String? = null) =
    "$PREFIX${group.name}|${phase.name}|$step|${link.name}|$salt" + (scene?.let { "|$it" } ?: "")

  private fun parse(id: String): Spec? {
    if (!id.startsWith(PREFIX)) return null
    val parts = id.split('|')
    if (parts.size !in 6..7) return null
    return Spec(
      group = MomentGroup.entries.firstOrNull { it.name == parts[1] } ?: return null,
      phase = Phase.entries.firstOrNull { it.name == parts[2] } ?: return null,
      step = parts[3].toIntOrNull() ?: return null,
      link = Link.entries.firstOrNull { it.name == parts[4] } ?: return null,
      salt = parts[5].toLongOrNull() ?: return null,
      scene = parts.getOrNull(6),
    )
  }

  /** Id for the first moment of a new passage of play. */
  fun opening(group: MomentGroup, isBig: Boolean, rng: Random, used: Set<String> = emptySet()): String {
    val phase =
      if (group.isDefensive) {
        if (isBig) Phase.DANGER else Phase.DEFEND
      } else {
        if (isBig) Phase.CHANCE else Phase.BUILD
      }
    val scene = if (group == MomentGroup.ATT) pickScene(phase, rng, midMove = false, used) else null
    return id(group, phase, 0, Link.START, rng.nextLong(), scene)
  }

  /** The situation a moment was built on, so a match can avoid showing it twice. */
  fun sceneOf(momentId: String): String? = parse(momentId)?.scene

  fun moment(momentId: String): MatchMoment? {
    val spec = parse(momentId) ?: return null
    val rng = Random(spec.salt)
    val options = optionsFor(spec).shuffled(rng)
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
      situation = "${linkText(spec.link, rng)}${forwardScenes.firstOrNull { it.key == spec.scene }?.text ?: situation(spec.group, spec.phase, rng)}".trim(),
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
            val passed = optionsFor(spec).any { it.label == choiceLabel && it.kind == Kind.PASS }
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
    val scene =
      if (spec.group == MomentGroup.ATT && (phase == Phase.BUILD || phase == Phase.CHANCE)) {
        pickScene(phase, rng, midMove = true, setOfNotNull(spec.scene))
      } else {
        null
      }
    return Next(id(spec.group, phase, spec.step + 1, link, rng.nextLong(), scene), phase.isBig)
  }

  fun isAssist(momentId: String, choiceLabel: String): Boolean {
    val spec = parse(momentId) ?: return false
    return spec.phase == Phase.CHANCE &&
      optionsFor(spec).any { it.label == choiceLabel && it.kind == Kind.PASS }
  }

  fun isPass(momentId: String, choiceLabel: String): Boolean = kindOf(momentId, choiceLabel) == Kind.PASS

  fun isShot(momentId: String, choiceLabel: String): Boolean = kindOf(momentId, choiceLabel) == Kind.SHOOT

  /** PASS, CARRY, SHOOT or STOP for a generated choice. */
  fun kindName(momentId: String, choiceLabel: String): String? = kindOf(momentId, choiceLabel)?.name

  private fun kindOf(momentId: String, choiceLabel: String): Kind? {
    val spec = parse(momentId) ?: return null
    return optionsFor(spec).firstOrNull { it.label == choiceLabel }?.kind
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
