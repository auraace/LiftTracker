package com.lifttracker

import android.content.Context
import com.lifttracker.data.local.LiftDatabase
import com.lifttracker.data.prefs.AppPreferences
import com.lifttracker.data.prefs.ThemeSettings
import com.lifttracker.data.repository.LiftRepository
import com.lifttracker.data.repository.OfflineLiftRepository

/**
 * Manual dependency container (no DI framework needed for an app this size).
 * Swap for Hilt later by binding [LiftRepository] to [OfflineLiftRepository].
 */
class AppContainer(context: Context) {
    private val database: LiftDatabase by lazy { LiftDatabase.build(context) }
    private val preferences: AppPreferences by lazy { AppPreferences(context) }

    val repository: LiftRepository by lazy { OfflineLiftRepository(database, preferences) }
    val themeSettings: ThemeSettings get() = preferences
}
