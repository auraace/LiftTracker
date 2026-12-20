package com.lifttracker.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lifttracker.domain.LiftFormat
import com.lifttracker.domain.SetInput
import com.lifttracker.domain.SetRowError
import com.lifttracker.domain.model.SetEntry
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.theme.LiftTrackerTheme
import com.lifttracker.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Callbacks for the editor; no-op defaults for previews. */
data class EditorActions(
    val onDateChange: (LocalDate) -> Unit = {},
    val onWeightChange: (Int, String) -> Unit = { _, _ -> },
    val onRepsChange: (Int, String) -> Unit = { _, _ -> },
    val onCopyFromAbove: (Int) -> Unit = {},
    val onFillFromLast: () -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onEditConflicting: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditorSheet(
    state: SessionEditorState,
    unit: WeightUnit,
    today: LocalDate,
    actions: EditorActions,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Keep the screen awake while logging between sets.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    ModalBottomSheet(onDismissRequest = actions.onDismiss, sheetState = sheetState) {
        SessionEditorContent(state = state, unit = unit, today = today, actions = actions)
    }
}

@Composable
fun SessionEditorContent(
    state: SessionEditorState,
    unit: WeightUnit,
    today: LocalDate,
    actions: EditorActions,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (state.isNew) "Log session" else "Edit session",
            style = MaterialTheme.typography.titleLarge,
        )

        // ---- Date (defaults to today) ----
        OutlinedButton(
            onClick = { showDatePicker = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Icon(Icons.Default.CalendarToday, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(
                text = LiftFormat.longDate(state.date) +
                    if (state.date == today) "  (Today)" else "",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text("Change", style = MaterialTheme.typography.labelLarge)
        }

        if (state.conflictingSessionId != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Text(
                        "There's already a session on this date. Saving will ask to replace it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = actions.onEditConflicting) { Text("Edit that one") }
                }
            }
        }

        // ---- Sets ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(32.dp))
            Text("Weight (${unit.label})", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(24.dp))
            Text("Reps", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(0.75f))
            Spacer(Modifier.width(48.dp))
        }

        state.sets.forEachIndexed { index, input ->
            SetInputRow(
                index = index,
                input = input,
                error = state.rowErrors.getOrNull(index),
                hint = state.lastSessionSets.getOrNull(index),
                isLast = index == state.sets.lastIndex,
                onWeightChange = { actions.onWeightChange(index, it) },
                onRepsChange = { actions.onRepsChange(index, it) },
                onCopyFromAbove = { actions.onCopyFromAbove(index) },
                onDone = { focusManager.clearFocus() },
            )
        }

        Text(
            "Leave a row empty if you did fewer than 3 sets.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.lastSessionSets.isNotEmpty()) {
            TextButton(onClick = actions.onFillFromLast) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Fill from last: ${LiftFormat.sets(state.lastSessionSets)}")
            }
        }

        OutlinedTextField(
            value = state.notes,
            onValueChange = actions.onNotesChange,
            label = { Text("Notes (optional)") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        state.formError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        // ---- Actions ----
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!state.isNew) {
                OutlinedButton(
                    onClick = actions.onDelete,
                    modifier = Modifier.height(56.dp),
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
            Button(
                onClick = actions.onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text(if (state.isNew) "Save session" else "Save changes", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (showDatePicker) {
        SessionDatePickerDialog(
            initial = state.date,
            maxDate = today,
            onConfirm = {
                showDatePicker = false
                actions.onDateChange(it)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun SetInputRow(
    index: Int,
    input: SetInput,
    error: SetRowError?,
    hint: SetEntry?,
    isLast: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onCopyFromAbove: () -> Unit,
    onDone: () -> Unit,
) {
    val numberStyle = MaterialTheme.typography.titleLarge.tabular()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(32.dp),
            )
            OutlinedTextField(
                value = input.weight,
                onValueChange = onWeightChange,
                textStyle = numberStyle,
                placeholder = hint?.let { { Text(LiftFormat.weight(it.weight), style = numberStyle) } },
                singleLine = true,
                isError = error?.weight != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
            )
            Text(
                LiftFormat.TIMES,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(24.dp),
            )
            OutlinedTextField(
                value = input.reps,
                onValueChange = onRepsChange,
                textStyle = numberStyle,
                placeholder = hint?.let { { Text(it.reps.toString(), style = numberStyle) } },
                singleLine = true,
                isError = error?.reps != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.weight(0.75f),
            )
            if (index > 0) {
                IconButton(onClick = onCopyFromAbove) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy set $index into set ${index + 1}")
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
        }
        if (error != null) {
            Text(
                text = listOfNotNull(error.weight, error.reps).joinToString(" · "),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 32.dp, top = 2.dp),
            )
        }
    }
}

/**
 * Material3's DatePicker works in **UTC** epoch millis. Converting through the local zone
 * would shift the date by a day for users west/east of UTC, so we convert via UTC explicitly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDatePickerDialog(
    initial: LocalDate,
    maxDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val maxMillis = maxDate.toUtcMillis()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxMillis
            override fun isSelectableYear(year: Int): Boolean = year <= maxDate.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let { onConfirm(it.utcMillisToLocalDate()) } },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.utcMillisToLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

// -------------------------------------------------------------------------- previews

@Preview(showBackground = true, name = "Editor – new, with hints")
@Composable
private fun EditorNewPreview() {
    LiftTrackerTheme(darkTheme = true) {
        Surface {
            SessionEditorContent(
                state = SessionEditorState(
                    date = LocalDate.of(2026, 12, 19),
                    sets = listOf(SetInput("225", "5"), SetInput(), SetInput()),
                    lastSessionSets = listOf(SetEntry(1, 215.0, 5), SetEntry(2, 215.0, 5), SetEntry(3, 215.0, 4)),
                ),
                unit = WeightUnit.LB,
                today = LocalDate.of(2026, 12, 19),
                actions = EditorActions(),
            )
        }
    }
}

@Preview(showBackground = true, name = "Editor – edit, errors + conflict")
@Composable
private fun EditorErrorPreview() {
    LiftTrackerTheme {
        Surface {
            SessionEditorContent(
                state = SessionEditorState(
                    sessionId = 4,
                    date = LocalDate.of(2026, 12, 12),
                    sets = listOf(SetInput("100", ""), SetInput("abc", "5"), SetInput()),
                    rowErrors = listOf(SetRowError(reps = "Enter reps"), SetRowError(weight = "0–2000, max 2 decimals"), null),
                    conflictingSessionId = 9,
                ),
                unit = WeightUnit.KG,
                today = LocalDate.of(2026, 12, 19),
                actions = EditorActions(),
            )
        }
    }
}

@Preview(showBackground = true, name = "Editor – true black (OLED)")
@Composable
private fun EditorBlackPreview() {
    LiftTrackerTheme(darkTheme = true, pureBlack = true) {
        Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow) {
            SessionEditorContent(
                state = SessionEditorState(
                    date = LocalDate.of(2026, 12, 19),
                    sets = listOf(SetInput("225", "5"), SetInput("225", "5"), SetInput()),
                    lastSessionSets = listOf(SetEntry(1, 215.0, 5), SetEntry(2, 215.0, 5), SetEntry(3, 215.0, 4)),
                ),
                unit = WeightUnit.LB,
                today = LocalDate.of(2026, 12, 19),
                actions = EditorActions(),
            )
        }
    }
}
