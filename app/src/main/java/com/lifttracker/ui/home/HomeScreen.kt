package com.lifttracker.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lifttracker.domain.BestSessionRule
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.ThemeMode
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.AppViewModelProvider
import com.lifttracker.ui.components.ConfirmDialog
import com.lifttracker.ui.components.InfoDialog
import com.lifttracker.ui.components.LiftFormDialog
import com.lifttracker.ui.components.NameDialog
import com.lifttracker.ui.components.ThemeDialog
import com.lifttracker.ui.preview.PreviewData
import com.lifttracker.ui.theme.LiftTrackerTheme

/** Callbacks for [HomeScreen]; defaults are no-ops so previews stay one-liners. */
data class HomeActions(
    val onLiftClick: (Long) -> Unit = {},
    val onShowAddLift: (categoryId: Long?) -> Unit = {},
    val onShowAddCategory: () -> Unit = {},
    val onShowRenameCategory: (Category) -> Unit = {},
    val onShowDeleteCategory: (Category) -> Unit = {},
    val onShowBestInfo: () -> Unit = {},
    val onShowClearAll: () -> Unit = {},
    val onShowTheme: () -> Unit = {},
    val onSetTheme: (ThemeMode) -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onAddCategory: (String) -> Unit = {},
    val onRenameCategory: (Category, String) -> Unit = { _, _ -> },
    val onDeleteCategory: (Category) -> Unit = {},
    val onAddLift: (String, Long, WeightUnit) -> Unit = { _, _, _ -> },
    val onToggleReorder: () -> Unit = {},
    val onMoveCategory: (Long, Int) -> Unit = { _, _ -> },
    val onMoveLift: (Long, Int) -> Unit = { _, _ -> },
    val onClearAll: () -> Unit = {},
    val onLoadStarter: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

@Composable
fun HomeRoute(
    onOpenLift: (Long) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.navigateToLiftId) {
        state.navigateToLiftId?.let {
            viewModel.onNavigated()
            onOpenLift(it)
        }
    }

    val actions = remember(viewModel) {
        HomeActions(
            onLiftClick = onOpenLift,
            onShowAddLift = viewModel::showAddLift,
            onShowAddCategory = viewModel::showAddCategory,
            onShowRenameCategory = viewModel::showRenameCategory,
            onShowDeleteCategory = viewModel::showDeleteCategory,
            onShowBestInfo = viewModel::showBestInfo,
            onShowClearAll = viewModel::showClearAll,
            onShowTheme = viewModel::showThemePicker,
            onSetTheme = viewModel::setThemeMode,
            onDismissDialog = viewModel::dismissDialog,
            onAddCategory = viewModel::addCategory,
            onRenameCategory = viewModel::renameCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onAddLift = viewModel::addLift,
            onToggleReorder = viewModel::toggleReorderMode,
            onMoveCategory = viewModel::moveCategory,
            onMoveLift = viewModel::moveLift,
            onClearAll = viewModel::clearAllData,
            onLoadStarter = viewModel::loadStarterData,
            onMessageShown = viewModel::onMessageShown,
        )
    }
    HomeScreen(state = state, actions = actions)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            actions.onMessageShown()
        }
    }

    // Collapsed category ids survive rotation / process death; not persisted to disk.
    val collapsed: SnapshotStateList<Long> = rememberSaveable(
        saver = listSaver<SnapshotStateList<Long>, Long>(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        ),
    ) { mutableStateListOf<Long>() }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            HomeTopBar(
                reorderMode = state.reorderMode,
                hasCategories = state.sections.isNotEmpty(),
                themeMode = state.themeMode,
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (!state.reorderMode && state.sections.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { actions.onShowAddLift(null) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Lift") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            state.isEmpty -> EmptyHome(
                onAddCategory = actions.onShowAddCategory,
                onLoadStarter = actions.onLoadStarter,
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 96.dp, // clear the FAB
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                state.sections.forEachIndexed { sectionIndex, section ->
                    val categoryId = section.category.id
                    val isCollapsed = categoryId in collapsed && !state.reorderMode

                    stickyHeader(key = "cat-$categoryId", contentType = "header") {
                        CategoryHeader(
                            category = section.category,
                            liftCount = section.lifts.size,
                            collapsed = isCollapsed,
                            reorderMode = state.reorderMode,
                            canMoveUp = sectionIndex > 0,
                            canMoveDown = sectionIndex < state.sections.lastIndex,
                            onToggleCollapsed = {
                                if (categoryId in collapsed) collapsed.remove(categoryId) else collapsed.add(categoryId)
                            },
                            onAddLift = { actions.onShowAddLift(categoryId) },
                            onRename = { actions.onShowRenameCategory(section.category) },
                            onDelete = { actions.onShowDeleteCategory(section.category) },
                            onMoveUp = { actions.onMoveCategory(categoryId, -1) },
                            onMoveDown = { actions.onMoveCategory(categoryId, +1) },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    if (!isCollapsed) {
                        if (section.lifts.isEmpty()) {
                            item(key = "empty-$categoryId", contentType = "empty") {
                                EmptyCategoryRow(
                                    onAddLift = { actions.onShowAddLift(categoryId) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                        itemsIndexed(
                            items = section.lifts,
                            key = { _, summary -> "lift-${summary.lift.id}" },
                            contentType = { _, _ -> "lift" },
                        ) { index, summary ->
                            LiftCard(
                                summary = summary,
                                today = state.today,
                                reorderMode = state.reorderMode,
                                canMoveUp = index > 0,
                                canMoveDown = index < section.lifts.lastIndex,
                                onClick = { actions.onLiftClick(summary.lift.id) },
                                onMoveUp = { actions.onMoveLift(summary.lift.id, -1) },
                                onMoveDown = { actions.onMoveLift(summary.lift.id, +1) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    HomeDialogs(state = state, actions = actions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    reorderMode: Boolean,
    hasCategories: Boolean,
    themeMode: ThemeMode,
    actions: HomeActions,
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
) {
    TopAppBar(
        title = { Text(if (reorderMode) "Reorder" else "Lifts") },
        scrollBehavior = scrollBehavior,
        actions = {
            if (reorderMode) {
                TextButton(onClick = actions.onToggleReorder) { Text("Done") }
            } else {
                IconButton(onClick = actions.onShowAddCategory) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New category")
                }
                if (hasCategories) {
                    IconButton(onClick = actions.onToggleReorder) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Reorder categories and lifts")
                    }
                }
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Theme: ${themeMode.label}") },
                            leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                            onClick = { menuOpen = false; actions.onShowTheme() },
                        )
                        DropdownMenuItem(
                            text = { Text("How “Best” is chosen") },
                            onClick = { menuOpen = false; actions.onShowBestInfo() },
                        )
                        DropdownMenuItem(
                            text = { Text("Add starter lifts") },
                            onClick = { menuOpen = false; actions.onLoadStarter() },
                        )
                        DropdownMenuItem(
                            text = { Text("Clear all data…", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; actions.onShowClearAll() },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun EmptyHome(onAddCategory: () -> Unit, onLoadStarter: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Default.FitnessCenter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        Text("Nothing logged yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Create a category (like Push or Legs), then add lifts to it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAddCategory, modifier = Modifier.height(52.dp)) { Text("New category") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onLoadStarter, modifier = Modifier.height(52.dp)) { Text("Add starter lifts") }
    }
}

@Composable
private fun HomeDialogs(state: HomeUiState, actions: HomeActions) {
    when (val dialog = state.dialog) {
        HomeDialog.None -> Unit
        HomeDialog.BestInfo -> InfoDialog(
            title = "How “Best” is chosen",
            message = BestSessionRule.DESCRIPTION,
            onDismiss = actions.onDismissDialog,
        )
        HomeDialog.ChooseTheme -> ThemeDialog(
            selected = state.themeMode,
            onSelect = actions.onSetTheme,
            onDismiss = actions.onDismissDialog,
        )
        HomeDialog.ConfirmClearAll -> ConfirmDialog(
            title = "Clear all data?",
            message = "Deletes every category, lift and logged session. This can't be undone. " +
                "You can re-add the starter lifts from the menu afterwards.",
            confirmLabel = "Clear everything",
            destructive = true,
            onConfirm = actions.onClearAll,
            onDismiss = actions.onDismissDialog,
        )
        is HomeDialog.AddCategory -> NameDialog(
            title = "New category",
            label = "Category name",
            confirmLabel = "Add",
            error = dialog.error,
            onConfirm = actions.onAddCategory,
            onDismiss = actions.onDismissDialog,
        )
        is HomeDialog.RenameCategory -> NameDialog(
            title = "Rename category",
            label = "Category name",
            confirmLabel = "Save",
            error = dialog.error,
            initialValue = dialog.category.name,
            onConfirm = { actions.onRenameCategory(dialog.category, it) },
            onDismiss = actions.onDismissDialog,
        )
        is HomeDialog.DeleteCategory -> ConfirmDialog(
            title = "Delete “${dialog.category.name}”?",
            message = if (dialog.liftCount == 0) {
                "This category is empty."
            } else {
                "This also deletes its ${dialog.liftCount} lift(s) and all their logged sessions. This can't be undone."
            },
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { actions.onDeleteCategory(dialog.category) },
            onDismiss = actions.onDismissDialog,
        )
        is HomeDialog.AddLift -> LiftFormDialog(
            title = "New lift",
            confirmLabel = "Add",
            categories = state.categories,
            error = dialog.error,
            initialCategoryId = dialog.preselectedCategoryId,
            onConfirm = { name, categoryId, unit, _ -> actions.onAddLift(name, categoryId, unit) },
            onDismiss = actions.onDismissDialog,
        )
    }
}

// ------------------------------------------------------------------------- previews

@Preview(showSystemUi = true, name = "Home – dark")
@Composable
private fun HomeScreenDarkPreview() {
    LiftTrackerTheme(darkTheme = true) { HomeScreen(PreviewData.homeState, HomeActions()) }
}

@Preview(showSystemUi = true, name = "Home – light, reorder mode")
@Composable
private fun HomeScreenReorderPreview() {
    LiftTrackerTheme(darkTheme = false) {
        HomeScreen(PreviewData.homeState.copy(reorderMode = true), HomeActions())
    }
}

@Preview(showSystemUi = true, name = "Home – empty")
@Composable
private fun HomeScreenEmptyPreview() {
    LiftTrackerTheme(darkTheme = true) {
        HomeScreen(HomeUiState(isLoading = false), HomeActions())
    }
}

@Preview(showSystemUi = true, name = "Home – true black (OLED)")
@Composable
private fun HomeScreenBlackPreview() {
    LiftTrackerTheme(darkTheme = true, pureBlack = true) {
        HomeScreen(PreviewData.homeState.copy(themeMode = ThemeMode.BLACK), HomeActions())
    }
}
