package com.lifttracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifttracker.data.prefs.ThemeSettings
import com.lifttracker.data.repository.LiftRepository
import com.lifttracker.domain.DomainException
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.ThemeMode
import com.lifttracker.domain.model.WeightUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val repository: LiftRepository,
    private val themeSettings: ThemeSettings,
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    /** UI-only state that isn't stored in the database. */
    private data class Controls(
        val reorderMode: Boolean = false,
        val dialog: HomeDialog = HomeDialog.None,
        val message: String? = null,
        val navigateToLiftId: Long? = null,
    )

    private val controls = MutableStateFlow(Controls())

    val uiState: StateFlow<HomeUiState> =
        combine(repository.observeHome(), controls, themeSettings.themeMode) { sections, c, themeMode ->
            HomeUiState(
                isLoading = false,
                sections = sections,
                today = today(),
                reorderMode = c.reorderMode,
                themeMode = themeMode,
                dialog = c.dialog,
                message = c.message,
                navigateToLiftId = c.navigateToLiftId,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    // ---------------------------------------------------------------- dialogs
    fun showAddCategory() = setDialog(HomeDialog.AddCategory())
    fun showAddLift(categoryId: Long?) {
        if (uiState.value.sections.isEmpty()) {
            controls.update { it.copy(message = "Add a category first", dialog = HomeDialog.AddCategory()) }
        } else {
            setDialog(HomeDialog.AddLift(categoryId))
        }
    }
    fun showRenameCategory(category: Category) = setDialog(HomeDialog.RenameCategory(category))
    fun showDeleteCategory(category: Category) {
        val count = uiState.value.sections.firstOrNull { it.category.id == category.id }?.lifts?.size ?: 0
        setDialog(HomeDialog.DeleteCategory(category, count))
    }
    fun showBestInfo() = setDialog(HomeDialog.BestInfo)
    fun showClearAll() = setDialog(HomeDialog.ConfirmClearAll)
    fun showThemePicker() = setDialog(HomeDialog.ChooseTheme)

    /** Applies instantly app-wide (MainActivity observes the same flow) and is persisted. */
    fun setThemeMode(mode: ThemeMode) {
        themeSettings.setThemeMode(mode)
        setDialog(HomeDialog.None)
    }
    fun dismissDialog() = setDialog(HomeDialog.None)

    // ---------------------------------------------------------------- actions
    fun addCategory(name: String) = launchForDialog(
        onError = { HomeDialog.AddCategory(it) },
    ) { repository.addCategory(name) }

    fun renameCategory(category: Category, name: String) = launchForDialog(
        onError = { HomeDialog.RenameCategory(category, it) },
    ) { repository.renameCategory(category.id, name) }

    fun deleteCategory(category: Category) = launchForDialog(
        onError = { HomeDialog.None },
        successMessage = "Deleted “${category.name}”",
    ) { repository.deleteCategory(category.id) }

    fun addLift(name: String, categoryId: Long, unit: WeightUnit) {
        viewModelScope.launch {
            try {
                val id = repository.addLift(name, categoryId, unit)
                controls.update { it.copy(dialog = HomeDialog.None, navigateToLiftId = id) }
            } catch (e: DomainException) {
                controls.update { it.copy(dialog = HomeDialog.AddLift(categoryId, e.message)) }
            }
        }
    }

    fun toggleReorderMode() = controls.update { it.copy(reorderMode = !it.reorderMode) }

    fun moveCategory(categoryId: Long, delta: Int) {
        viewModelScope.launch { repository.moveCategory(categoryId, delta) }
    }

    fun moveLift(liftId: Long, delta: Int) {
        viewModelScope.launch { repository.moveLift(liftId, delta) }
    }

    fun clearAllData() = launchForDialog(
        onError = { HomeDialog.None },
        successMessage = "All data cleared",
    ) { repository.clearAllData() }

    fun loadStarterData() {
        viewModelScope.launch {
            repository.loadStarterData()
            controls.update { it.copy(message = "Starter lifts added") }
        }
    }

    fun onMessageShown() = controls.update { it.copy(message = null) }
    fun onNavigated() = controls.update { it.copy(navigateToLiftId = null) }

    // ---------------------------------------------------------------- helpers
    private fun setDialog(dialog: HomeDialog) = controls.update { it.copy(dialog = dialog) }

    private fun launchForDialog(
        onError: (String?) -> HomeDialog,
        successMessage: String? = null,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
                controls.update { it.copy(dialog = HomeDialog.None, message = successMessage ?: it.message) }
            } catch (e: DomainException) {
                val next = onError(e.message)
                controls.update {
                    it.copy(dialog = next, message = if (next == HomeDialog.None) e.message else it.message)
                }
            }
        }
    }
}
