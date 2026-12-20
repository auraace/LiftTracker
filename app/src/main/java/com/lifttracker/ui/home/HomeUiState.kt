package com.lifttracker.ui.home

import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.CategoryWithLifts
import com.lifttracker.domain.model.ThemeMode
import java.time.LocalDate

data class HomeUiState(
    val isLoading: Boolean = true,
    val sections: List<CategoryWithLifts> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val reorderMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dialog: HomeDialog = HomeDialog.None,
    val message: String? = null,
    /** One-shot: navigate to this lift (e.g. right after creating it). */
    val navigateToLiftId: Long? = null,
) {
    val categories: List<Category> get() = sections.map { it.category }
    val isEmpty: Boolean get() = !isLoading && sections.isEmpty()
}

sealed interface HomeDialog {
    data object None : HomeDialog
    data object BestInfo : HomeDialog
    data object ConfirmClearAll : HomeDialog
    data object ChooseTheme : HomeDialog
    data class AddCategory(val error: String? = null) : HomeDialog
    data class RenameCategory(val category: Category, val error: String? = null) : HomeDialog
    data class DeleteCategory(val category: Category, val liftCount: Int) : HomeDialog
    data class AddLift(val preselectedCategoryId: Long?, val error: String? = null) : HomeDialog
}
