package com.lifttracker.ui.detail

import com.lifttracker.domain.ChartPoint
import com.lifttracker.domain.InputValidator
import com.lifttracker.domain.ProgressMetric
import com.lifttracker.domain.SetInput
import com.lifttracker.domain.SetRowError
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.Lift
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SetEntry
import java.time.LocalDate

data class LiftDetailUiState(
    val isLoading: Boolean = true,
    val lift: Lift? = null,
    val categoryName: String = "",
    val categories: List<Category> = emptyList(),
    /** Already ordered per [newestFirst]. */
    val sessions: List<Session> = emptyList(),
    val bestSessionId: Long? = null,
    val newestFirst: Boolean = true,
    /** Which measure the progress chart plots. */
    val chartMetric: ProgressMetric = ProgressMetric.TOTAL_VOLUME,
    /** Chronological points for [chartMetric] (independent of the list's sort order). */
    val chartPoints: List<ChartPoint> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val editor: SessionEditorState? = null,
    val dialog: DetailDialog = DetailDialog.None,
    val message: UserMessage? = null,
    /** True once the lift is gone (deleted here or elsewhere) — screen should pop. */
    val liftGone: Boolean = false,
) {
    val bestSession: Session? get() = sessions.firstOrNull { it.id == bestSessionId }
}

/** State of the add/edit session bottom sheet. Survives rotation because it lives in the ViewModel. */
data class SessionEditorState(
    val sessionId: Long? = null, // null = new session
    val date: LocalDate,
    val sets: List<SetInput> = List(InputValidator.MAX_SETS) { SetInput() },
    val notes: String = "",
    val rowErrors: List<SetRowError?> = List(InputValidator.MAX_SETS) { null },
    val formError: String? = null,
    /** Another session of this lift already exists on [date] (and it isn't the one being edited). */
    val conflictingSessionId: Long? = null,
    /** Most recent other session's sets — shown as placeholders + "Fill from last". */
    val lastSessionSets: List<SetEntry> = emptyList(),
    val isSaving: Boolean = false,
) {
    val isNew: Boolean get() = sessionId == null
}

sealed interface DetailDialog {
    data object None : DetailDialog
    data object BestInfo : DetailDialog
    data class EditLift(val error: String? = null) : DetailDialog
    data object ConfirmDeleteLift : DetailDialog
    data class ConfirmReplace(val date: LocalDate) : DetailDialog
}

data class UserMessage(
    val text: String,
    val actionLabel: String? = null,
    val id: Long = System.nanoTime(), // re-trigger snackbar for identical text
)
