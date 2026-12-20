package com.lifttracker.domain

import com.lifttracker.domain.model.SetEntry
import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class LiftFormatTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun setLocale() = Locale.setDefault(Locale.US)
    }

    @Test
    fun `weights drop trailing zeros`() {
        assertEquals("225", LiftFormat.weight(225.0))
        assertEquals("102.5", LiftFormat.weight(102.5))
        assertEquals("1.25", LiftFormat.weight(1.25))
        assertEquals("0", LiftFormat.weight(0.0))
        assertEquals("100", LiftFormat.weight(100.0))
    }

    @Test
    fun `sets render only what exists`() {
        val three = listOf(SetEntry(1, 225.0, 5), SetEntry(2, 225.0, 5), SetEntry(3, 205.0, 6))
        assertEquals("225×5 · 225×5 · 205×6", LiftFormat.sets(three))
        assertEquals("150×3", LiftFormat.sets(listOf(SetEntry(1, 150.0, 3))))
        assertEquals("142.5×5 · 142.5×5", LiftFormat.sets(three.take(0) + listOf(SetEntry(2, 142.5, 5), SetEntry(1, 142.5, 5))))
    }

    @Test
    fun `relative dates`() {
        val today = LocalDate.of(2026, 12, 19)
        assertEquals("Today", LiftFormat.relativeDate(today, today))
        assertEquals("Yesterday", LiftFormat.relativeDate(today.minusDays(1), today))
        assertEquals("Dec 12", LiftFormat.relativeDate(LocalDate.of(2026, 12, 12), today))
        assertEquals("Dec 12, 2025", LiftFormat.relativeDate(LocalDate.of(2025, 12, 12), today))
    }
}
