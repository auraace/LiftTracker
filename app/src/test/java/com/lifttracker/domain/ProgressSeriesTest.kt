package com.lifttracker.domain

import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressSeriesTest {

    private val day = LocalDate.of(2026, 12, 1)

    private fun session(id: Long, daysAgo: Long, vararg sets: Pair<Double, Int>) =
        Session(id, 1, day.minusDays(daysAgo), null, sets.mapIndexed { i, (w, r) -> SetEntry(i + 1, w, r) })

    // Newest first, like the repository returns them.
    private val sessions = listOf(
        session(3, 0, 225.0 to 5, 225.0 to 5, 205.0 to 6), // total 3480, top 1230 (205×6)
        session(2, 7, 250.0 to 3, 200.0 to 8),             // total 2350, top 1600 (200×8)
        session(1, 14, 185.0 to 8),                        // total 1480, top 1480
    )

    @Test
    fun `points are chronological whatever the input order`() {
        val points = ProgressSeries.build(sessions, ProgressMetric.TOTAL_VOLUME)
        assertEquals(listOf(1L, 2L, 3L), points.map { it.sessionId })
    }

    @Test
    fun `total volume sums every set`() {
        val points = ProgressSeries.build(sessions, ProgressMetric.TOTAL_VOLUME)
        assertEquals(listOf(1480.0, 2350.0, 3480.0), points.map { it.value })
        assertEquals(3, points.last().highlightSets.size)
    }

    @Test
    fun `top set picks the single biggest set, not the heaviest weight`() {
        val points = ProgressSeries.build(sessions, ProgressMetric.TOP_SET)
        assertEquals(listOf(1480.0, 1600.0, 1230.0), points.map { it.value })
        assertEquals(SetEntry(2, 200.0, 8), points[1].highlightSets.single())
    }

    @Test
    fun `equal-volume top sets resolve to the heavier weight`() {
        val p = ProgressSeries.build(listOf(session(1, 0, 200.0 to 5, 250.0 to 4)), ProgressMetric.TOP_SET)
        assertEquals(250.0, p.single().highlightSets.single().weight, 0.0)
    }

    @Test
    fun `nice scale encloses the data with round steps`() {
        val s = NiceScale.of(1480.0, 3480.0)
        assertTrue(s.min <= 1480.0 && s.max >= 3480.0)
        assertEquals(listOf(1000.0, 2000.0, 3000.0, 4000.0), s.ticks)
    }

    @Test
    fun `flat series gets padding and never negative ticks`() {
        val s = NiceScale.of(500.0, 500.0)
        assertTrue(s.min < 500.0 && s.max > 500.0)
        val zero = NiceScale.of(0.0, 0.0)
        assertTrue(zero.ticks.all { it >= 0.0 })
    }

    @Test
    fun `compact axis labels`() {
        assertEquals("950", LiftFormat.compact(950.0))
        assertEquals("12.5k", LiftFormat.compact(12_500.0))
        assertEquals("3k", LiftFormat.compact(3_000.0))
    }
}
