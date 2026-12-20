package com.lifttracker.domain

import com.lifttracker.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `system follows the phone, explicit modes override it`() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemInDarkTheme = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemInDarkTheme = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemInDarkTheme = true))
        assertTrue(ThemeMode.DARK.isDark(systemInDarkTheme = false))
        assertTrue(ThemeMode.BLACK.isDark(systemInDarkTheme = false))
    }

    @Test
    fun `only true black uses the OLED palette`() {
        assertEquals(listOf(ThemeMode.BLACK), ThemeMode.entries.filter { it.isPureBlack })
    }
}
