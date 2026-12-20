package com.lifttracker.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lifttracker.LiftTrackerApp
import com.lifttracker.ui.detail.LiftDetailViewModel
import com.lifttracker.ui.home.HomeViewModel

/** One factory for every ViewModel; resolves dependencies from [com.lifttracker.AppContainer]. */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(
                repository = liftTrackerApp().container.repository,
                themeSettings = liftTrackerApp().container.themeSettings,
            )
        }
        initializer {
            LiftDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = liftTrackerApp().container.repository,
            )
        }
    }
}

private fun CreationExtras.liftTrackerApp(): LiftTrackerApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LiftTrackerApp
