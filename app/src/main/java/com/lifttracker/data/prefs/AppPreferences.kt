package com.lifttracker.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.lifttracker.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Appearance setting, observable so the whole UI re-themes the moment it changes. */
interface ThemeSettings {
    val themeMode: StateFlow<ThemeMode>
    fun setThemeMode(mode: ThemeMode)
}

/** Tiny key-value store for app flags that don't belong in the relational schema. */
class AppPreferences(context: Context) : ThemeSettings {
    private val prefs = context.applicationContext
        .getSharedPreferences("lift_tracker_prefs", Context.MODE_PRIVATE)

    /** Set once the first-launch seed decision has been made (seeded or skipped). */
    var hasSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(value) = prefs.edit { putBoolean(KEY_SEEDED, value) }

    private val _themeMode = MutableStateFlow(readThemeMode())
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME, mode.name) }
        _themeMode.value = mode
    }

    private fun readThemeMode(): ThemeMode =
        prefs.getString(KEY_THEME, null)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM

    private companion object {
        const val KEY_SEEDED = "has_seeded"
        const val KEY_THEME = "theme_mode"
    }
}
