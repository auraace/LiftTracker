package com.lifttracker.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifttracker.data.repository.LiftRepository
import com.lifttracker.domain.BestSessionRule
import com.lifttracker.domain.DomainException
import com.lifttracker.domain.InputValidator
import com.lifttracker.domain.LiftFormat
import com.lifttracker.domain.ProgressMetric
import com.lifttracker.domain.ProgressSeries
import com.lifttracker.domain.SessionConflictException
import com.lifttracker.domain.SetInput
import com.lifttracker.domain.SetRowError
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SessionDraft
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.navigation.Destinations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class LiftDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: LiftRepository,
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val liftId: Long = checkNotNull(savedStateHandle[Destinations.LIFT_ID_ARG])

    private data class Controls(
        val newestFirst: Boolean = true,
        val chartMetric: ProgressMetric = ProgressMetric.TOTAL_VOLUME,
        val editor: SessionEditorState? = null,
        val dialog: DetailDialog = DetailDialog.None,
        val message: UserMessage? = null,
        val liftDeletedHere: Boolean = false,
    )

    private val controls = MutableStateFlow(Controls())

    /** Kept hot so editor actions can read the latest sessions synchronously. */
    private val sessions: StateFlow<List<Session>?> = repository.observeSessions(liftId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Last deleted session, kept for Undo. */
    private var lastDeleted: Session? = null

    val uiState: StateFlow<LiftDetailUiState> = combine(
        repository.observeLift(liftId),
        sessions,
        repository.observeCategories(),
        controls,
    ) { lift, sessionList, categories, c ->
        val list = sessionList.orEmpty()
        LiftDetailUiState(
            isLoading = sessionList == null,
            lift = lift,
            categoryName = categories.firstOrNull { it.id == lift?.categoryId }?.name.orEmpty(),
            categories = categories,
            sessions = if (c.newestFirst) list else list.asReversed(),
            bestSessionId = BestSessionRule.pickBest(list.map { it.stats() })?.sessionId,
            newestFirst = c.newestFirst,
            chartMetric = c.chartMetric,
            chartPoints = ProgressSeries.build(list, c.chartMetric),
            today = today(),
            editor = c.editor,
            dialog = c.dialog,
            message = c.message,
            liftGone = c.liftDeletedHere || (sessionList != null && lift == null),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiftDetailUiState())

    // ------------------------------------------------------------- list actions

    fun toggleSortOrder() = controls.update { it.copy(newestFirst = !it.newestFirst) }
    fun setChartMetric(metric: ProgressMetric) = controls.update { it.copy(chartMetric = metric) }
    fun showBestInfo() = setDialog(DetailDialog.BestInfo)
    fun dismissDialog() = setDialog(DetailDialog.None)
    fun onMessageShown() = controls.update { it.copy(message = null) }

    // ------------------------------------------------------------------ editor

    /**
     * "Log session": opens today's session for editing if one exists (so coming back
     * later to add set 3 just works), otherwise a blank session dated today.
     */
    fun openNewSession() {
        val date = today()
        val existing = currentSessions().firstOrNull { it.date == date }
        if (existing != null) {
            openEditSession(existing.id)
        } else {
            controls.update {
                it.copy(editor = SessionEditorState(date = date, lastSessionSets = lastSetsExcluding(null)))
            }
        }
    }

    fun openEditSession(sessionId: Long) {
        val session = currentSessions().firstOrNull { it.id == sessionId } ?: return
        val inputs = List(InputValidator.MAX_SETS) { index ->
            session.sets.getOrNull(index)?.let {
                SetInput(weight = LiftFormat.weightInput(it.weight), reps = it.reps.toString())
            } ?: SetInput()
        }
        controls.update {
            it.copy(
                editor = SessionEditorState(
                    sessionId = session.id,
                    date = session.date,
                    sets = inputs,
                    notes = session.notes.orEmpty(),
                    lastSessionSets = lastSetsExcluding(session.id),
                ),
            )
        }
    }

    fun dismissEditor() = controls.update { it.copy(editor = null) }

    fun onDateChange(date: LocalDate) = updateEditor { editor ->
        editor.copy(
            date = date,
            conflictingSessionId = currentSessions()
                .firstOrNull { it.date == date && it.id != editor.sessionId }?.id,
            formError = null,
        )
    }

    /** From the conflict banner: abandon this draft and edit the existing session on that date. */
    fun editConflictingSession() {
        val id = controls.value.editor?.conflictingSessionId ?: return
        openEditSession(id)
    }

    fun onWeightChange(index: Int, raw: String) = updateEditor { editor ->
        val sets = editor.sets.toMutableList()
        sets[index] = sets[index].copy(weight = InputValidator.filterWeightInput(raw))
        editor.copy(sets = sets, rowErrors = editor.rowErrors.clearAt(index) { it.copy(weight = null) }, formError = null)
    }

    fun onRepsChange(index: Int, raw: String) = updateEditor { editor ->
        val sets = editor.sets.toMutableList()
        sets[index] = sets[index].copy(reps = InputValidator.filterRepsInput(raw))
        editor.copy(sets = sets, rowErrors = editor.rowErrors.clearAt(index) { it.copy(reps = null) }, formError = null)
    }

    /** "Same as above" — the most common gym entry pattern (straight sets). */
    fun copySetFromAbove(index: Int) = updateEditor { editor ->
        if (index <= 0) return@updateEditor editor
        val sets = editor.sets.toMutableList()
        sets[index] = sets[index - 1]
        editor.copy(sets = sets, rowErrors = editor.rowErrors.clearAt(index) { null }, formError = null)
    }

    fun fillFromLastSession() = updateEditor { editor ->
        val inputs = List(InputValidator.MAX_SETS) { index ->
            editor.lastSessionSets.getOrNull(index)?.let {
                SetInput(LiftFormat.weightInput(it.weight), it.reps.toString())
            } ?: SetInput()
        }
        editor.copy(sets = inputs, rowErrors = List(InputValidator.MAX_SETS) { null }, formError = null)
    }

    fun onNotesChange(notes: String) = updateEditor {
        it.copy(notes = notes.take(InputValidator.MAX_NOTES_LENGTH))
    }

    /**
     * Validates and saves. If the date collides with another session the repository throws
     * [SessionConflictException]; we then ask the user to confirm replacing it.
     */
    fun saveSession(replaceExisting: Boolean = false) {
        val editor = controls.value.editor ?: return
        if (editor.isSaving) return

        val validation = InputValidator.validateSession(editor.sets)
        if (!validation.isValid) {
            updateEditor { it.copy(rowErrors = validation.rowErrors, formError = validation.formError) }
            return
        }
        if (editor.date.isAfter(today())) {
            updateEditor { it.copy(formError = "Date can't be in the future") }
            return
        }

        val bestBefore = BestSessionRule.pickBest(currentSessions().map { it.stats() })
        updateEditor { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val savedId = repository.saveSession(
                    SessionDraft(
                        liftId = liftId,
                        sessionId = editor.sessionId,
                        date = editor.date,
                        notes = editor.notes,
                        sets = validation.sets,
                    ),
                    replaceExisting = replaceExisting,
                )
                // Re-read to evaluate the Best rule against fresh data (covers editing an
                // older session into a new best, or demoting the current best).
                val bestAfter = BestSessionRule.pickBest(repository.getSessions(liftId).map { it.stats() })
                val message = when {
                    bestAfter?.sessionId == savedId && bestBefore?.sessionId != savedId ->
                        UserMessage("New best session \uD83C\uDFC6")
                    bestBefore?.sessionId == savedId && bestAfter?.sessionId != savedId ->
                        UserMessage("Saved — best session is now ${bestAfter?.date?.let(LiftFormat::longDate) ?: "none"}")
                    editor.isNew -> UserMessage("Session logged")
                    else -> UserMessage("Session updated")
                }
                controls.update { it.copy(editor = null, dialog = DetailDialog.None, message = message) }
            } catch (e: SessionConflictException) {
                controls.update {
                    it.copy(
                        editor = it.editor?.copy(isSaving = false, conflictingSessionId = e.conflictingSessionId),
                        dialog = DetailDialog.ConfirmReplace(editor.date),
                    )
                }
            } catch (e: DomainException) {
                updateEditor { it.copy(isSaving = false, formError = e.message) }
            }
        }
    }

    fun confirmReplace() {
        setDialog(DetailDialog.None)
        saveSession(replaceExisting = true)
    }

    fun deleteEditingSession() {
        val id = controls.value.editor?.sessionId ?: return
        controls.update { it.copy(editor = null) }
        viewModelScope.launch {
            lastDeleted = repository.deleteSession(id)
            if (lastDeleted != null) {
                controls.update { it.copy(message = UserMessage("Session deleted", actionLabel = "Undo")) }
            }
        }
    }

    fun undoDelete() {
        val session = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            try {
                repository.saveSession(
                    SessionDraft(liftId, sessionId = null, date = session.date, notes = session.notes, sets = session.sets),
                    replaceExisting = false,
                )
            } catch (e: DomainException) {
                // e.g. user already logged a new session on that date in the meantime
                controls.update { it.copy(message = UserMessage("Couldn't restore: a session already exists on that date")) }
            }
        }
    }

    // -------------------------------------------------------------- lift edits

    fun showEditLift() = setDialog(DetailDialog.EditLift())
    fun showDeleteLift() = setDialog(DetailDialog.ConfirmDeleteLift)

    fun updateLift(name: String, categoryId: Long, unit: WeightUnit, convertWeights: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateLift(liftId, name, categoryId, unit, convertWeights)
                controls.update { it.copy(dialog = DetailDialog.None, message = UserMessage("Lift updated")) }
            } catch (e: DomainException) {
                setDialog(DetailDialog.EditLift(e.message))
            }
        }
    }

    fun deleteLift() {
        viewModelScope.launch {
            repository.deleteLift(liftId)
            controls.update { it.copy(dialog = DetailDialog.None, liftDeletedHere = true) }
        }
    }

    // ----------------------------------------------------------------- helpers

    private fun currentSessions(): List<Session> = sessions.value.orEmpty() // newest first

    private fun lastSetsExcluding(sessionId: Long?) =
        currentSessions().firstOrNull { it.id != sessionId }?.sets.orEmpty()

    private fun setDialog(dialog: DetailDialog) = controls.update { it.copy(dialog = dialog) }

    private fun updateEditor(transform: (SessionEditorState) -> SessionEditorState) =
        controls.update { c -> c.editor?.let { c.copy(editor = transform(it)) } ?: c }

    private fun List<SetRowError?>.clearAt(index: Int, clear: (SetRowError) -> SetRowError?): List<SetRowError?> =
        toMutableList().also { list ->
            list[index] = list[index]?.let(clear)?.takeIf { it.hasError }
        }
}
