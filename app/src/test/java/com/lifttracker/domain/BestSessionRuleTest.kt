package com.lifttracker.domain

import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BestSessionRuleTest {

    private val d = LocalDate.of(2026, 12, 1)

    private fun session(id: Long, daysAgo: Long, vararg sets: Pair<Double, Int>) = Session(
        id = id,
        liftId = 1,
        date = d.minusDays(daysAgo),
        notes = null,
        sets = sets.mapIndexed { i, (w, r) -> SetEntry(i + 1, w, r) },
    )

    private fun best(vararg s: Session) = BestSessionRule.pickBest(s.map { it.stats() })?.sessionId

    @Test
    fun `highest volume wins`() {
        val a = session(1, 10, 225.0 to 5, 225.0 to 5, 205.0 to 6) // 3480
        val b = session(2, 5, 235.0 to 3, 235.0 to 3)              // 1410
        assertEquals(1L, best(a, b))
    }

    @Test
    fun `volume tie broken by best single-set e1RM`() {
        val a = session(1, 10, 100.0 to 10)              // vol 1000, e1RM 133.3
        val b = session(2, 5, 200.0 to 5)                // vol 1000, e1RM 233.3
        assertEquals(2L, best(a, b))
    }

    @Test
    fun `full tie goes to most recent date`() {
        val older = session(1, 10, 100.0 to 5)
        val newer = session(2, 2, 100.0 to 5)
        assertEquals(2L, best(older, newer))
    }

    @Test
    fun `bodyweight lifts at zero weight rank by total reps`() {
        val a = session(1, 3, 0.0 to 10, 0.0 to 8)
        val b = session(2, 1, 0.0 to 12, 0.0 to 10, 0.0 to 9)
        assertEquals(2L, best(a, b))
    }

    @Test
    fun `floating point noise does not break ties`() {
        // 0.1 + 0.2 style drift: both are "the same" volume after rounding to 0.01.
        val a = session(1, 5, 102.5 to 3, 0.1 to 1, 0.2 to 1)
        val b = session(2, 1, 102.5 to 3, 0.3 to 1)
        // Equal volume; equal e1RM; equal reps? a has 5 reps, b has 4 → a wins on reps.
        assertEquals(1L, best(a, b))
    }

    @Test
    fun `editing an older session can make it the new best`() {
        val old = session(1, 30, 200.0 to 5)
        val recent = session(2, 1, 210.0 to 5)
        assertEquals(2L, best(old, recent))
        val oldEdited = old.copy(sets = listOf(SetEntry(1, 200.0, 5), SetEntry(2, 200.0, 5)))
        assertEquals(1L, best(oldEdited, recent))
    }

    @Test
    fun `empty input and empty sessions return null`() {
        assertNull(BestSessionRule.pickBest(emptyList()))
        val empty = Session(9, 1, d, null, emptyList())
        assertNull(best(empty))
    }

    @Test
    fun `single rep e1RM equals weight`() {
        assertEquals(300.0, SetEntry(1, 300.0, 1).estimatedOneRepMax, 0.0001)
        assertEquals(116.6667, SetEntry(1, 100.0, 5).estimatedOneRepMax, 0.001)
    }
}
