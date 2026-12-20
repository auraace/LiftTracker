package com.lifttracker.domain.model

/** User-selectable appearance. Persisted by name, so don't rename entries. */
enum class ThemeMode(val label: String, val description: String) {
    SYSTEM("System default", "Follow your phone's light/dark setting"),
    LIGHT("Light", "Bright surfaces for well-lit gyms"),
    DARK("Dark", "Dark grey, easy on the eyes"),
    BLACK("True black", "Pure black for OLED screens; saves battery");

    fun isDark(systemInDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> systemInDarkTheme
        LIGHT -> false
        DARK, BLACK -> true
    }

    val isPureBlack: Boolean get() = this == BLACK
}
