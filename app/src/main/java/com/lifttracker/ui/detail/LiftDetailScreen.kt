package com.lifttracker.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lifttracker.domain.BestSessionRule
import com.lifttracker.domain.InputValidator
import com.lifttracker.domain.LiftFormat
import com.lifttracker.domain.ProgressMetric
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.AppViewModelProvider
import com.lifttracker.ui.components.ConfirmDialog
import com.lifttracker.ui.components.InfoDialog
import com.lifttracker.ui.components.LiftFormDialog
import com.lifttracker.ui.preview.PreviewData
import com.lifttracker.ui.theme.LiftTrackerTheme
import com.lifttracker.ui.theme.tabular
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DetailActions(
    val onBack: () -> Unit = {},
    val onToggleSort: () -> Unit = {},
    val onChartMetricChange: (ProgressMetric) -> Unit = {},
    val onLogSession: () -> Unit = {},
    val onEditSession: (Long) -> Unit = {},
    val onShowBestInfo: () -> Unit = {},
    val onShowEditLift: () -> Unit = {},
    val onShowDeleteLift: () -> Unit = {},
    val onUpdateLift: (String, Long, WeightUnit, Boolean) -> Unit = { _, _, _, _ -> },
    val onDeleteLift: () -> Unit = {},
    val onConfirmReplace: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onUndoDelete: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val editor: EditorActions = EditorActions(),
)

@Composable
fun LiftDetailRoute(
    onBack: () -> Unit,
    viewModel: LiftDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.liftGone) { if (state.liftGone) onBack() }

    val actions = remember(viewModel) {
        DetailActions(
            onBack = onBack,
            onToggleSort = viewModel::toggleSortOrder,
            onChartMetricChange = viewModel::setChartMetric,
            onLogSession = viewModel::openNewSession,
            onEditSession = viewModel::openEditSession,
            onShowBestInfo = viewModel::showBestInfo,
            onShowEditLift = viewModel::showEditLift,
            onShowDeleteLift = viewModel::showDeleteLift,
            onUpdateLift = viewModel::updateLift,
            onDeleteLift = viewModel::deleteLift,
            onConfirmReplace = viewModel::confirmReplace,
            onDismissDialog = viewModel::dismissDialog,
            onUndoDelete = viewModel::undoDelete,
            onMessageShown = viewModel::onMessageShown,
            editor = EditorActions(
                onDateChange = viewModel::onDateChange,
                onWeightChange = viewModel::onWeightChange,
                onRepsChange = viewModel::onRepsChange,
                onCopyFromAbove = viewModel::copySetFromAbove,
                onFillFromLast = viewModel::fillFromLastSession,
                onNotesChange = viewModel::onNotesChange,
                onEditConflicting = viewModel::editConflictingSession,
                onSave = { viewModel.saveSession() },
                onDelete = viewModel::deleteEditingSession,
                onDismiss = viewModel::dismissEditor,
            ),
        )
    }
    LiftDetailScreen(state = state, actions = actions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiftDetailScreen(state: LiftDetailUiState, actions: DetailActions) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message.text,
            actionLabel = message.actionLabel,
            duration = if (message.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) actions.onUndoDelete()
        actions.onMessageShown()
    }

    val lift = state.lift

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(lift?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (lift != null) {
                            Text(
                                "${state.categoryName} · ${lift.unit.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = actions.onToggleSort) {
                        Icon(
                            Icons.Default.SwapVert,
                            contentDescription = if (state.newestFirst) "Show oldest first" else "Show newest first",
                        )
                    }
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Lift options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit lift") },
                                onClick = { menuOpen = false; actions.onShowEditLift() },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete lift", color = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; actions.onShowDeleteLift() },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (lift != null) {
                ExtendedFloatingActionButton(
                    onClick = actions.onLogSession,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Log session") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            lift == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text("This lift no longer exists.")
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "best") {
                    BestSummaryCard(best = state.bestSession, unit = lift.unit, onInfo = actions.onShowBestInfo)
                }
                if (state.sessions.isNotEmpty()) {
                    item(key = "chart") {
                        ProgressChartCard(
                            points = state.chartPoints,
                            metric = state.chartMetric,
                            unit = lift.unit,
                            today = state.today,
                            onMetricChange = actions.onChartMetricChange,
                        )
                    }
                }
                item(key = "history-header") {
                    Text(
                        text = "History · ${state.sessions.size} session${if (state.sessions.size == 1) "" else "s"}" +
                            if (state.sessions.size > 1) (if (state.newestFirst) " · newest first" else " · oldest first") else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
                if (state.sessions.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "No sessions logged yet. Tap “Log session” to record today's sets.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(4.dp),
                        )
                    }
                }
                items(state.sessions, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        unit = lift.unit,
                        isBest = session.id == state.bestSessionId,
                        today = state.today,
                        onClick = { actions.onEditSession(session.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    state.editor?.let { editor ->
        if (lift != null) {
            SessionEditorSheet(state = editor, unit = lift.unit, today = state.today, actions = actions.editor)
        }
    }

    DetailDialogs(state = state, actions = actions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BestSummaryCard(best: Session?, unit: WeightUnit, onInfo: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "BEST SESSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                // Long-press shows the rule inline; tap opens the full explanation.
                val scope = rememberCoroutineScope()
                val tooltipState = rememberTooltipState(isPersistent = true)
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(BestSessionRule.SHORT_LABEL + " (Σ weight × reps)") } },
                    state = tooltipState,
                ) {
                    IconButton(onClick = { scope.launch { tooltipState.dismiss() }; onInfo() }) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "How the best session is chosen",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            if (best == null) {
                Text(
                    "Log a session to set your first best.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Text(
                    LiftFormat.sets(best.sets),
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    "${LiftFormat.longDate(best.date)} · ${LiftFormat.volume(best.volume, unit)} volume",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SessionCard(
    session: Session,
    unit: WeightUnit,
    isBest: Boolean,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(LiftFormat.longDate(session.date), style = MaterialTheme.typography.titleSmall)
                val relative = LiftFormat.relativeDate(session.date, today)
                if (relative == "Today" || relative == "Yesterday") {
                    Text(
                        "  $relative",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (isBest) BestBadge()
            }

            // Fixed 3 columns so set values line up from card to card; missing sets stay blank.
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until InputValidator.MAX_SETS) {
                    val set = session.sets.getOrNull(i)
                    Column(Modifier.weight(1f)) {
                        if (set != null) {
                            Text(
                                "SET ${set.setNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                LiftFormat.set(set),
                                style = MaterialTheme.typography.titleLarge.tabular(),
                            )
                        }
                    }
                }
            }

            Text(
                "Volume ${LiftFormat.volume(session.volume, unit)} · est. 1RM ${LiftFormat.weight(Math.round(session.bestE1rm).toDouble())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            session.notes?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BestBadge() {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("Best", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun DetailDialogs(state: LiftDetailUiState, actions: DetailActions) {
    val lift = state.lift ?: return
    when (val dialog = state.dialog) {
        DetailDialog.None -> Unit
        DetailDialog.BestInfo -> InfoDialog(
            title = "How “Best” is chosen",
            message = BestSessionRule.DESCRIPTION,
            onDismiss = actions.onDismissDialog,
        )
        is DetailDialog.EditLift -> LiftFormDialog(
            title = "Edit lift",
            confirmLabel = "Save",
            categories = state.categories,
            error = dialog.error,
            initialName = lift.name,
            initialCategoryId = lift.categoryId,
            initialUnit = lift.unit,
            hasHistory = state.sessions.isNotEmpty(),
            onConfirm = actions.onUpdateLift,
            onDismiss = actions.onDismissDialog,
        )
        DetailDialog.ConfirmDeleteLift -> ConfirmDialog(
            title = "Delete “${lift.name}”?",
            message = "This deletes the lift and all ${state.sessions.size} logged session(s). This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = actions.onDeleteLift,
            onDismiss = actions.onDismissDialog,
        )
        is DetailDialog.ConfirmReplace -> ConfirmDialog(
            title = "Replace session?",
            message = "You already logged ${lift.name} on ${LiftFormat.longDate(dialog.date)}. " +
                "Replacing deletes those sets and keeps the ones you just entered.",
            confirmLabel = "Replace",
            destructive = true,
            onConfirm = actions.onConfirmReplace,
            onDismiss = actions.onDismissDialog,
        )
    }
}

// -------------------------------------------------------------------------- previews

@Preview(showSystemUi = true, name = "Detail – dark")
@Composable
private fun LiftDetailDarkPreview() {
    LiftTrackerTheme(darkTheme = true) { LiftDetailScreen(PreviewData.detailState, DetailActions()) }
}

@Preview(showSystemUi = true, name = "Detail – no sessions")
@Composable
private fun LiftDetailEmptyPreview() {
    LiftTrackerTheme {
        LiftDetailScreen(
            PreviewData.detailState.copy(sessions = emptyList(), bestSessionId = null),
            DetailActions(),
        )
    }
}

@Preview(showSystemUi = true, name = "Detail – true black (OLED)")
@Composable
private fun LiftDetailBlackPreview() {
    LiftTrackerTheme(darkTheme = true, pureBlack = true) { LiftDetailScreen(PreviewData.detailState, DetailActions()) }
}
