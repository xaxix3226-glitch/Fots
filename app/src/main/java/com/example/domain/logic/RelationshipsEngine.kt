package com.example.domain.logic

import com.example.domain.model.AgeGroup
import com.example.domain.model.BondStatus
import com.example.domain.model.FRIENDS_SLOT_BOND_GAIN
import com.example.domain.model.FormLevel
import com.example.domain.model.RIVAL_FIRST_NAMES
import com.example.domain.model.RIVAL_LAST_NAMES
import com.example.domain.model.REST_SLOT_FAMILY_BOND_GAIN
import com.example.domain.model.RelationshipPerson
import com.example.domain.model.RelationshipRole
import com.example.domain.model.RelationshipState
import com.example.domain.model.SPEND_TIME_BOND_GAIN
import com.example.domain.model.SaveGame
import kotlin.random.Random

/**
 * Pure Kotlin engine for Prompt 21 (Relationships):
 * - Family roll odds: 55% Mom & Dad, 25% one parent (50/50), 10% Grandparent (50/50),
 *   8% Aunt or Uncle (50/50), 2% Guardian. Relatives show by role only, starting at 60.
 * - Other named contacts use Prompt 15's 16x16 name pools.
 * - Starting bonds: family/friends/head coach = 60; new club coaches/teammates = 50.
 * - Best friend persists and keeps bond across club switches.
 */
object RelationshipsEngine {

  const val ID_MOM = "rel_family_mom"
  const val ID_DAD = "rel_family_dad"
  const val ID_GRANNY = "rel_family_granny"
  const val ID_GRANDPA = "rel_family_grandpa"
  const val ID_AUNT = "rel_family_aunt"
  const val ID_UNCLE = "rel_family_uncle"
  const val ID_GUARDIAN = "rel_family_guardian"
  const val ID_BEST_FRIEND = "rel_best_friend"
  const val ID_SCHOOL_FRIEND = "rel_school_friend"
  const val ID_PARTNER = "rel_partner"
  const val ID_ACADEMY_COACH = "rel_academy_coach"
  const val ID_HEAD_COACH = "rel_head_coach"
  const val ID_MENTOR = "rel_teammate_mentor"
  const val ID_RIVAL = "rel_position_rival"
  const val ID_AGENT = "rel_agent"

  fun randomName(rng: Random): String {
    val first = RIVAL_FIRST_NAMES[rng.nextInt(RIVAL_FIRST_NAMES.size)]
    val last = RIVAL_LAST_NAMES[rng.nextInt(RIVAL_LAST_NAMES.size)]
    return "$first $last"
  }

  /**
   * Rolls the player's family using exact Prompt 21 odds:
   * - Mom & Dad: 55% [0.00, 0.55)
   * - One parent (50/50 Mom/Dad): 25% [0.55, 0.80)
   * - Grandparent (50/50 Granny/Grandpa): 10% [0.80, 0.90)
   * - Aunt or Uncle (50/50): 8% [0.90, 0.98)
   * - Guardian: 2% [0.98, 1.00)
   */
  fun rollFamily(rng: Random): Pair<List<RelationshipPerson>, String> {
    val roll = rng.nextDouble()
    return when {
      roll < 0.55 -> listOf(
        RelationshipPerson(ID_MOM, "Mom", RelationshipRole.FAMILY, "Mom", 60, detailNote = "Always checks in on how you're coping."),
        RelationshipPerson(ID_DAD, "Dad", RelationshipRole.FAMILY, "Dad", 60, detailNote = "Watches every match he can make."),
      ) to "Mom & Dad"
      roll < 0.80 -> {
        if (rng.nextBoolean()) {
          listOf(RelationshipPerson(ID_MOM, "Mom", RelationshipRole.FAMILY, "Mom", 60, detailNote = "Your biggest supporter at home.")) to "Mom"
        } else {
          listOf(RelationshipPerson(ID_DAD, "Dad", RelationshipRole.FAMILY, "Dad", 60, detailNote = "Your biggest supporter at home.")) to "Dad"
        }
      }
      roll < 0.90 -> {
        if (rng.nextBoolean()) {
          listOf(RelationshipPerson(ID_GRANNY, "Granny", RelationshipRole.FAMILY, "Granny", 60, detailNote = "Keeps every clipping of your matches.")) to "Granny"
        } else {
          listOf(RelationshipPerson(ID_GRANDPA, "Grandpa", RelationshipRole.FAMILY, "Grandpa", 60, detailNote = "Shares old football stories with you.")) to "Grandpa"
        }
      }
      roll < 0.98 -> {
        if (rng.nextBoolean()) {
          listOf(RelationshipPerson(ID_AUNT, "Aunt", RelationshipRole.FAMILY, "Aunt", 60, detailNote = "Encourages you on and off the pitch.")) to "Aunt"
        } else {
          listOf(RelationshipPerson(ID_UNCLE, "Uncle", RelationshipRole.FAMILY, "Uncle", 60, detailNote = "Gives honest advice after tough games.")) to "Uncle"
        }
      }
      else -> listOf(
        RelationshipPerson(ID_GUARDIAN, "Guardian", RelationshipRole.FAMILY, "Guardian", 60, detailNote = "Looks after you and backs your dream.")
      ) to "Guardian"
    }
  }

  fun ensureRelationships(
    save: SaveGame,
    rng: Random = Random(save.player.name.hashCode().toLong() xor save.savedAtIso.hashCode().toLong()),
  ): SaveGame {
    val isPro = save.signedProContract != null || save.proCareer != null
    val clubId = save.proCareer?.activeClubId ?: save.clubId
    val age = save.player.age
    val current = save.relationships

    val people = current.people.toMutableList()
    var familyRolled = current.familyRolled
    var familySummary = current.familySummary
    var hcNoticed = current.headCoachNoticed
    var hcMsgSent = current.headCoachNoticedMessageSent
    var hcFirstTeam = current.headCoachFirstTeamTraining
    var hcBench = current.headCoachBenchFlavor
    var hcClubId = current.headCoachClubId

    // 1. Roll family once for new or legacy saves.
    if (!familyRolled || people.none { it.isFamily }) {
      val (fam, summary) = rollFamily(rng)
      people.removeAll { it.isFamily }
      people.addAll(0, fam)
      familyRolled = true
      familySummary = summary
    }

    // 2. Best friend always exists (starts at 60) and stays across club switches.
    if (people.none { it.role == RelationshipRole.BEST_FRIEND }) {
      people.add(
        RelationshipPerson(
          id = ID_BEST_FRIEND,
          name = randomName(rng),
          role = RelationshipRole.BEST_FRIEND,
          roleLabel = "Best friend",
          bond = 60,
          detailNote = "Grew up kicking a ball together. Stays with you wherever you play.",
        )
      )
    }

    // 3. School friend (under 18 only; leaves at 18+).
    if (age < 18) {
      if (people.none { it.role == RelationshipRole.SCHOOL_FRIEND }) {
        people.add(
          RelationshipPerson(
            id = ID_SCHOOL_FRIEND,
            name = randomName(rng),
            role = RelationshipRole.SCHOOL_FRIEND,
            roleLabel = "School friend",
            bond = 60,
            detailNote = "Helps you keep up with classes and laughs between lessons.",
          )
        )
      }
    } else {
      people.removeAll { it.role == RelationshipRole.SCHOOL_FRIEND }
    }

    // 4. Club-specific people:
    if (clubId == null) {
      people.removeAll {
        it.role == RelationshipRole.ACADEMY_COACH ||
          it.role == RelationshipRole.HEAD_COACH ||
          it.role == RelationshipRole.TEAMMATE_MENTOR ||
          it.role == RelationshipRole.POSITION_RIVAL
      }
      hcNoticed = false
      hcMsgSent = false
      hcFirstTeam = false
      hcBench = false
      hcClubId = null
    } else {
      // Academy coach (youth only; bond IS coachTrust)
      if (!isPro) {
        val existingCoach = people.firstOrNull { it.role == RelationshipRole.ACADEMY_COACH }
        if (existingCoach == null || existingCoach.clubId != clubId) {
          people.removeAll { it.role == RelationshipRole.ACADEMY_COACH }
          people.add(
            RelationshipPerson(
              id = ID_ACADEMY_COACH,
              name = randomName(rng),
              role = RelationshipRole.ACADEMY_COACH,
              roleLabel = "Academy coach",
              bond = save.coachTrust.coerceIn(0, 100),
              clubId = clubId,
              detailNote = "Synced directly with your Coach Trust meter.",
            )
          )
        } else if (existingCoach.bond != save.coachTrust) {
          val idx = people.indexOfFirst { it.id == existingCoach.id }
          people[idx] = existingCoach.copy(bond = save.coachTrust.coerceIn(0, 100))
        }
      } else {
        // In pro, academy coach leaves (replaced by Head Coach / Manager synced with coachTrust).
        people.removeAll { it.role == RelationshipRole.ACADEMY_COACH }
      }

      // Teammate mentor (starts at 50 at new club; Close -> +10% mentality gains)
      val existingMentor = people.firstOrNull { it.role == RelationshipRole.TEAMMATE_MENTOR }
      if (existingMentor == null || existingMentor.clubId != clubId) {
        people.removeAll { it.role == RelationshipRole.TEAMMATE_MENTOR }
        people.add(
          RelationshipPerson(
            id = ID_MENTOR,
            name = randomName(rng),
            role = RelationshipRole.TEAMMATE_MENTOR,
            roleLabel = "Teammate mentor",
            bond = 50,
            clubId = clubId,
            detailNote = "Close bond gives +10% mentality training gains.",
          )
        )
      }

      // Position rival (starts at 50 at new club)
      val existingRival = people.firstOrNull { it.role == RelationshipRole.POSITION_RIVAL }
      if (existingRival == null || existingRival.clubId != clubId) {
        people.removeAll { it.role == RelationshipRole.POSITION_RIVAL }
        people.add(
          RelationshipPerson(
            id = ID_RIVAL,
            name = randomName(rng),
            role = RelationshipRole.POSITION_RIVAL,
            roleLabel = "Position rival",
            bond = 50,
            clubId = clubId,
            detailNote = "Competing with you for the same spot in the XI.",
          )
        )
      }

      // Head coach: appears from age 15 (or always in pro), starts at 60.
      if (age >= 15 || isPro) {
        val existingHc = people.firstOrNull { it.role == RelationshipRole.HEAD_COACH }
        if (existingHc == null || existingHc.clubId != clubId) {
          people.removeAll { it.role == RelationshipRole.HEAD_COACH }
          val startBond = if (isPro) save.coachTrust.coerceIn(0, 100) else 60
          people.add(
            RelationshipPerson(
              id = ID_HEAD_COACH,
              name = randomName(rng),
              role = RelationshipRole.HEAD_COACH,
              roleLabel = if (isPro) "Manager" else "Head coach",
              bond = startBond,
              clubId = clubId,
              detailNote =
                if (isPro) "First-team manager. Synced with your trust meter."
                else "Starts at 60. At 50+ you join first-team training (+5% gains). No senior appearances before pro.",
            )
          )
          if (!isPro) {
            hcNoticed = false
            hcMsgSent = false
            hcFirstTeam = false
            hcBench = false
          }
          hcClubId = clubId
        } else if (isPro) {
          val idx = people.indexOfFirst { it.id == existingHc.id }
          people[idx] = existingHc.copy(bond = save.coachTrust.coerceIn(0, 100), roleLabel = "Manager")
        }
      } else {
        people.removeAll { it.role == RelationshipRole.HEAD_COACH }
      }
    }

    // 5. Partner removed if under 18 (safety invariant)
    if (age < 18) {
      people.removeAll { it.role == RelationshipRole.PARTNER }
    }

    // 6. Agent removed if not pro
    if (!isPro) {
      people.removeAll { it.role == RelationshipRole.AGENT }
    }

    val nextState =
      current.copy(
        familyRolled = familyRolled,
        people = people,
        familySummary = familySummary,
        headCoachNoticed = hcNoticed,
        headCoachNoticedMessageSent = hcMsgSent,
        headCoachFirstTeamTraining = hcFirstTeam,
        headCoachBenchFlavor = hcBench,
        headCoachClubId = hcClubId,
      )
    return if (nextState == current) save else save.copy(relationships = nextState)
  }

  /** Updates a specific person's bond by [delta], syncing `coachTrust` when appropriate. */
  fun adjustBond(save: SaveGame, personId: String, delta: Int): SaveGame {
    val people = save.relationships.people.toMutableList()
    val idx = people.indexOfFirst { it.id == personId }
    if (idx < 0) return save
    val target = people[idx]
    val nextBond = (target.bond + delta).coerceIn(0, 100)
    people[idx] = target.copy(bond = nextBond)
    val isPro = save.signedProContract != null || save.proCareer != null
    val nextTrust =
      when {
        !isPro && target.role == RelationshipRole.ACADEMY_COACH -> nextBond
        isPro && target.role == RelationshipRole.HEAD_COACH -> nextBond
        else -> save.coachTrust
      }
    val hcEligible =
      !isPro &&
        target.role == RelationshipRole.HEAD_COACH &&
        save.relationships.headCoachNoticed &&
        nextBond >= 50 &&
        meetsFirstTeamTrainingGamesAndGroup(save)
    val nextHcFirstTeam =
      if (!isPro && target.role == RelationshipRole.HEAD_COACH && save.relationships.headCoachNoticed) {
        hcEligible
      } else {
        save.relationships.headCoachFirstTeamTraining
      }
    val nextHcBench =
      if (!isPro && target.role == RelationshipRole.HEAD_COACH && save.relationships.headCoachNoticed && save.player.age >= 16) {
        hcEligible
      } else {
        save.relationships.headCoachBenchFlavor
      }
    return save.copy(
      coachTrust = nextTrust,
      relationships =
        save.relationships.copy(
          people = people,
          headCoachFirstTeamTraining = nextHcFirstTeam,
          headCoachBenchFlavor = nextHcBench,
        ),
    )
  }

  fun applySpendTime(save: SaveGame, targetPersonId: String?): SaveGame {
    if (targetPersonId == null) return save
    return adjustBond(save, targetPersonId, SPEND_TIME_BOND_GAIN)
  }

  fun applyFriendsSlot(save: SaveGame): SaveGame {
    var updated = save
    for (p in save.relationships.people) {
      if (p.role == RelationshipRole.BEST_FRIEND || p.role == RelationshipRole.SCHOOL_FRIEND) {
        updated = adjustBond(updated, p.id, FRIENDS_SLOT_BOND_GAIN)
      }
    }
    return updated
  }

  fun applyRestSlot(save: SaveGame): SaveGame {
    var updated = save
    for (p in save.relationships.people) {
      if (p.role == RelationshipRole.FAMILY) {
        updated = adjustBond(updated, p.id, REST_SLOT_FAMILY_BOND_GAIN)
      }
    }
    return updated
  }

  /**
   * Friends & family effort: raises all active personal bonds (family, best friend,
   * school friend, partner) together by EFFORT_FRIENDS_BOND_PER_POINT per effort point.
   */
  fun applyFriendsAndFamilyEffort(save: SaveGame, points: Int): SaveGame {
    if (points <= 0) return save
    val delta = points * com.example.domain.model.EFFORT_FRIENDS_BOND_PER_POINT
    var updated = save
    for (p in save.relationships.people) {
      if (p.role == RelationshipRole.FAMILY ||
        p.role == RelationshipRole.BEST_FRIEND ||
        p.role == RelationshipRole.SCHOOL_FRIEND ||
        p.role == RelationshipRole.PARTNER
      ) {
        updated = adjustBond(updated, p.id, delta)
      }
    }
    return updated
  }

  /**
   * Under-18 family block chance on a club switch or transfer:
   * - 5% if Close (avg >= 70)
   * - 15% if Good / Neutral (avg 30..69)
   * - 50% if Strained (avg < 30)
   * Removes THAT offer only.
   */
  fun familyBlocksUnder18Move(save: SaveGame, rng: Random): Boolean {
    if (save.player.age >= 18) return false
    val chance =
      when (save.relationships.familyStatus) {
        BondStatus.CLOSE -> 0.05
        BondStatus.GOOD, BondStatus.NEUTRAL -> 0.15
        BondStatus.STRAINED -> 0.50
      }
    return rng.nextDouble() < chance
  }

  /** Wage offer multiplier from Agent relationship (+5% if Close) stacked with signed Agent bonus (+5%). */
  fun agentWageBonusFraction(save: SaveGame): Double {
    val hasSignedAgent = save.relationships.agent != null
    val agentClose = save.relationships.agent?.status == BondStatus.CLOSE
    var bonus = 0.0
    if (hasSignedAgent) bonus += 0.05
    if (agentClose) bonus += 0.05
    return bonus.coerceAtMost(0.10)
  }

  /**
   * Applies monthly relationship decay, partner roll/breakup, family tournament-fee roll,
   * partner happiness bonus, and head coach notice/bond update.
   */
  fun applyMonthlyDecayAndChecks(
    save: SaveGame,
    hadRest: Boolean,
    hadFriends: Boolean,
    spentTimeIds: Set<String>,
    lastMonthForm: FormLevel,
    keyAttributeAverage: Double,
    clubLevelNeeded: Double,
    rng: Random,
  ): Pair<SaveGame, List<String>> {
    var updated = ensureRelationships(save, rng)
    val notices = mutableListOf<String>()
    val famIds = updated.relationships.familyMembers.map { it.id }.toSet()
    val spentWithFamily = spentTimeIds.any { it in famIds }

    // 1. Decay rules:
    // - Family: -1 if no Rest slot AND no Spend time with family.
    if (!hadRest && !spentWithFamily) {
      for (id in famIds) {
        updated = adjustBond(updated, id, -1)
      }
    }
    // - Friends: -2 if no Friends slot AND no Spend time with them.
    for (p in updated.relationships.people.filter { it.role == RelationshipRole.BEST_FRIEND || it.role == RelationshipRole.SCHOOL_FRIEND }) {
      if (!hadFriends && p.id !in spentTimeIds) {
        updated = adjustBond(updated, p.id, -2)
      }
    }
    // - Partner: -3 if no Friends slot AND no Spend time with them. Below 15 -> leaves.
    val partnerBefore = updated.relationships.partner
    if (partnerBefore != null) {
      if (!hadFriends && partnerBefore.id !in spentTimeIds) {
        updated = adjustBond(updated, partnerBefore.id, -3)
      }
      val partnerAfter = updated.relationships.partner
      if (partnerAfter != null && partnerAfter.bond < 15) {
        updated = updated.copy(
          relationships = updated.relationships.copy(
            people = updated.relationships.people.filterNot { it.id == partnerAfter.id }
          )
        )
        notices.add("${partnerAfter.name} ended the relationship.")
      }
    }

    // 2. Partner monthly roll (18+, rep 20+, 10% chance, starts at 60).
    if (updated.player.age >= 18 && updated.player.reputation >= 20 && updated.relationships.partner == null) {
      if (rng.nextDouble() < 0.10) {
        val partnerName = randomName(rng)
        val newPartner =
          RelationshipPerson(
            id = ID_PARTNER,
            name = partnerName,
            role = RelationshipRole.PARTNER,
            roleLabel = "Partner",
            bond = 60,
            detailNote = "Supports you away from the pitch. Close bond gives +2 happiness/month.",
          )
        updated = updated.copy(
          relationships = updated.relationships.copy(people = updated.relationships.people + newPartner)
        )
        notices.add("You started seeing $partnerName.")
      }
    }

    // 3. Family Close: 10% monthly chance family pays a tournament fee.
    val familyPays = updated.relationships.familyStatus == BondStatus.CLOSE && rng.nextDouble() < 0.10

    // 4. Partner Close: +2 happiness/month. Family Strained: -2 happiness/month.
    var happiness = updated.player.happiness
    if (updated.relationships.partner?.status == BondStatus.CLOSE) {
      happiness = (happiness + 2).coerceIn(0, 100)
    }
    if (updated.relationships.familyStatus == BondStatus.STRAINED) {
      happiness = (happiness - 2).coerceIn(0, 100)
    }

    // 5. Head coach notice & monthly bond updates (youth only, age 15+, at a club).
    val isPro = updated.signedProContract != null || updated.proCareer != null
    var hcNoticed = updated.relationships.headCoachNoticed
    var hcFirstTeam = updated.relationships.headCoachFirstTeamTraining
    var hcBench = updated.relationships.headCoachBenchFlavor
    val headCoach = updated.relationships.headCoach
    if (!isPro && updated.player.age >= 15 && updated.clubId != null && headCoach != null) {
      val qualifiesGroupAndGames = meetsFirstTeamTrainingGamesAndGroup(updated)
      val meetsAttrLevel = keyAttributeAverage >= clubLevelNeeded
      if (!hcNoticed) {
        if (qualifiesGroupAndGames && meetsAttrLevel && headCoach.bond >= 50) {
          hcNoticed = true
          notices.add("Head coach ${headCoach.name} noticed your form!")
        }
      } else {
        when (lastMonthForm) {
          FormLevel.GOOD, FormLevel.EXCELLENT -> updated = adjustBond(updated, headCoach.id, 3)
          FormLevel.POOR -> updated = adjustBond(updated, headCoach.id, -3)
          FormLevel.AVERAGE -> Unit
        }
      }
      val updatedHc = updated.relationships.headCoach
      val qualifiesNow =
        hcNoticed &&
          updatedHc != null &&
          updatedHc.bond >= 50 &&
          qualifiesGroupAndGames &&
          meetsAttrLevel
      if (qualifiesNow) {
        if (!hcFirstTeam) {
          notices.add("Invited to train with the first team (+5% training gains).")
        }
        hcFirstTeam = true
        if (updated.player.age >= 16) hcBench = true
      } else {
        hcFirstTeam = false
        hcBench = false
      }
    }

    updated = updated.copy(
      player = updated.player.copy(happiness = happiness),
      relationships = updated.relationships.copy(
        familyPaysTournamentFeeThisMonth = familyPays,
        headCoachNoticed = hcNoticed,
        headCoachFirstTeamTraining = hcFirstTeam,
        headCoachBenchFlavor = hcBench,
      ),
    )
    return updated to notices
  }

  /**
   * When signing a pro contract: if signing for the same club as the youth head coach,
   * his bond becomes the new manager trust (`coachTrust`).
   */
  fun onSignProContract(save: SaveGame, signedClubId: String): SaveGame {
    val hc = save.relationships.headCoach
    val transferredTrust =
      when {
        hc != null && save.relationships.headCoachClubId == signedClubId -> hc.bond.coerceIn(0, 100)
        hc != null && save.relationships.headCoachClubId != null && save.relationships.headCoachClubId != signedClubId -> 50
        else -> save.coachTrust.coerceIn(0, 100)
      }
    val updated =
      save.copy(
        coachTrust = transferredTrust,
        relationships = save.relationships.copy(
          people = save.relationships.people.filterNot { it.role == RelationshipRole.ACADEMY_COACH },
          headCoachNoticed = false,
          headCoachFirstTeamTraining = false,
          headCoachBenchFlavor = false,
        ),
      )
    return ensureRelationships(updated)
  }

  fun signAgent(save: SaveGame, agentName: String): SaveGame {
    val filtered = save.relationships.people.filterNot { it.role == RelationshipRole.AGENT }
    val agent =
      RelationshipPerson(
        id = ID_AGENT,
        name = agentName,
        role = RelationshipRole.AGENT,
        roleLabel = "Agent",
        bond = 50,
        detailNote = "Takes 5% of wages; boosts offers +5% (+10% total when Close).",
      )
    return save.copy(relationships = save.relationships.copy(people = filtered + agent))
  }

  fun dismissAgent(save: SaveGame): SaveGame =
    save.copy(
      relationships = save.relationships.copy(
        people = save.relationships.people.filterNot { it.role == RelationshipRole.AGENT }
      )
    )

  /**
   * Prompt 5 rule 2: age 15+, playing U19 or U21, and average rating 7.5+ over the last 10 games.
   */
  fun meetsFirstTeamTrainingGamesAndGroup(save: SaveGame): Boolean {
    if (save.player.age < 15) return false
    val group = save.effectivePlayingAgeGroup
    if (group != AgeGroup.U19 && group != AgeGroup.U21) return false
    val last10 = save.recentAcademyGames.takeLast(10)
    return last10.size >= 10 && last10.map { it.rating }.average() >= 7.5 - 1e-9
  }
}
