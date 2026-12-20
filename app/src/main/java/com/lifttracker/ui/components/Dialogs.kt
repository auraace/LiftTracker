package com.lifttracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.lifttracker.domain.model.ThemeMode
import com.lifttracker.domain.InputValidator
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.theme.LiftTrackerTheme

/** Single text-field dialog (add / rename category). [error] comes from the ViewModel. */
@Composable
fun NameDialog(
    title: String,
    label: String,
    confirmLabel: String,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = "",
) {
    var text by rememberSaveable { mutableStateOf(initialValue) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= InputValidator.MAX_NAME_LENGTH) text = it },
                label = { Text(label) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun InfoDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
    )
}

/**
 * Add / edit a lift: name, category (chips — big tap targets, no dropdown fiddling),
 * unit toggle, and — when editing a lift that has history — whether to convert weights.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LiftFormDialog(
    title: String,
    confirmLabel: String,
    categories: List<Category>,
    error: String?,
    onConfirm: (name: String, categoryId: Long, unit: WeightUnit, convertWeights: Boolean) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialCategoryId: Long? = null,
    initialUnit: WeightUnit = WeightUnit.LB,
    hasHistory: Boolean = false,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var categoryId by rememberSaveable {
        mutableLongStateOf(initialCategoryId ?: categories.firstOrNull()?.id ?: -1L)
    }
    var unit by rememberSaveable { mutableStateOf(initialUnit) }
    var convert by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialName.isEmpty()) focusRequester.requestFocus() }

    val unitChanged = unit != initialUnit
    val canSave = name.isNotBlank() && categories.any { it.id == categoryId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= InputValidator.MAX_NAME_LENGTH) name = it },
                    label = { Text("Lift name") },
                    placeholder = { Text("e.g. Bench Press") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )

                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { category ->
                        FilterChip(
                            selected = category.id == categoryId,
                            onClick = { categoryId = category.id },
                            label = { Text(category.name) },
                        )
                    }
                }

                Text("Unit", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    WeightUnit.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = unit == option,
                            onClick = { unit = option },
                            shape = SegmentedButtonDefaults.itemShape(index, WeightUnit.entries.size),
                        ) { Text(option.label) }
                    }
                }

                if (hasHistory && unitChanged) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = convert, onCheckedChange = { convert = it })
                        Text(
                            text = if (convert) {
                                "Convert logged weights to ${unit.label} (rounded to 0.01)"
                            } else {
                                "Keep numbers, just relabel as ${unit.label}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, categoryId, unit, hasHistory && unitChanged && convert) },
                enabled = canSave,
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Appearance picker: one large row per [ThemeMode], with a mini swatch of each palette. */
@Composable
fun ThemeDialog(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme") },
        text = {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(
                                selected = mode == selected,
                                onClick = { onSelect(mode) },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = 4.dp),
                    ) {
                        RadioButton(selected = mode == selected, onClick = null)
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ThemeSwatch(mode)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** Tiny background + card + accent preview of a palette (hard-coded so it doesn't follow the current theme). */
@Composable
private fun ThemeSwatch(mode: ThemeMode) {
    val (bg, card, accent) = when (mode) {
        ThemeMode.LIGHT -> Triple(Color(0xFFFCFAF8), Color(0xFFEAE7E4), Color(0xFF8A4B00))
        ThemeMode.DARK -> Triple(Color(0xFF111214), Color(0xFF24262A), Color(0xFFFFB45C))
        ThemeMode.BLACK -> Triple(Color.Black, Color(0xFF1A1B1E), Color(0xFFFFB45C))
        ThemeMode.SYSTEM -> Triple(Color(0xFF8E8E93), Color(0xFF24262A), Color(0xFFFFB45C))
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (mode == ThemeMode.SYSTEM) {
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        0.5f to Color(0xFFFCFAF8),
                        0.5f to Color(0xFF111214),
                    )
                } else {
                    androidx.compose.ui.graphics.SolidColor(bg)
                },
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(card),
        ) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .size(width = 10.dp, height = 3.dp)
                    .background(accent),
            )
        }
    }
}

@Preview
@Composable
private fun ThemeDialogPreview() {
    LiftTrackerTheme(darkTheme = true, pureBlack = true) {
        ThemeDialog(selected = ThemeMode.BLACK, onSelect = {}, onDismiss = {})
    }
}

@Preview
@Composable
private fun LiftFormDialogPreview() {
    LiftTrackerTheme {
        LiftFormDialog(
            title = "Edit lift",
            confirmLabel = "Save",
            categories = listOf(Category(1, "Push", 0), Category(2, "Pull", 1), Category(3, "Legs", 2)),
            error = null,
            onConfirm = { _, _, _, _ -> },
            onDismiss = {},
            initialName = "Bench Press",
            initialCategoryId = 1,
            initialUnit = WeightUnit.KG,
            hasHistory = true,
        )
    }
}
