package com.example

import com.example.domain.logic.MomentGenerator
import com.example.domain.model.MomentGroup
import com.example.domain.model.MomentSize
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MomentGeneratorTest {
  @Test
  fun `moments are rebuilt identically from their id`() {
    MomentGroup.entries.forEach { group ->
      val id = MomentGenerator.opening(group, false, Random(1))
      assertEquals(MomentGenerator.moment(id), MomentGenerator.moment(id))
    }
  }

  @Test
  fun `every passage of play ends and every moment is well formed`() {
    val rng = Random(7)
    var chained = 0
    MomentGroup.entries.forEach { group ->
      repeat(2000) {
        var id: String? = MomentGenerator.opening(group, rng.nextInt(5) == 0, rng)
        var length = 0
        while (id != null) {
          val moment = MomentGenerator.moment(id)
          assertNotNull(moment)
          val labels = moment!!.choices.map { it.label }
          assertTrue(labels.size in 2..3)
          assertEquals(labels.size, labels.distinct().size)
          assertTrue(moment.situation.isNotBlank())
          length++
          val next = MomentGenerator.followUp(id, labels.random(rng), rng.nextBoolean(), rng)
          if (next != null) {
            chained++
            assertEquals(next.isBig, MomentGenerator.moment(next.id)!!.size == MomentSize.B)
          }
          id = next?.id
        }
        assertTrue(length <= MomentGenerator.MAX_STEPS)
      }
    }
    assertTrue(chained > 0)
  }
}
