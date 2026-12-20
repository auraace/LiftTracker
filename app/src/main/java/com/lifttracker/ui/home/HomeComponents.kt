package com.lifttracker.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lifttracker.domain.LiftFormat
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.LiftSummary
import com.lifttracker.domain.model.SessionSummary
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.preview.PreviewData
import com.lifttracker.ui.theme.LiftTrackerTheme
import com.lifttracker.ui.theme.tabular
import java.time.LocalDate

// ---------------------------------------------------------------- category header

@Composable
fun CategoryHeader(
    category: Category,
    liftCount: Int,
    collapsed: Boolean,
    reorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleCollapsed: () -> Unit,
    onAddLift: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevronRotation by animateFloatAsState(if (collapsed) -90f else 0f, label = "chevron")
    // Opaque background so the sticky header covers cards scrolling beneath it.
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .clickable(enabled = !reorderMode, onClick = onToggleCollapsed)
                .padding(start = 4.dp),
        ) {
            if (!reorderMode) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = if (collapsed) "Expand ${category.name}" else "Collapse ${category.name}",
                    modifier = Modifier.rotate(chevronRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = category.name.uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = "  $liftCount",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))

            if (reorderMode) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${category.name} up")
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${category.name} down")
                }
            } else {
                IconButton(onClick = onAddLift) {
                    Icon(Icons.Default.Add, contentDescription = "Add lift to ${category.name}")
                }
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "${category.name} options")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- lift card

@Composable
fun LiftCard(
    summary: LiftSummary,
    today: LocalDate,
    reorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        enabled = !reorderMode,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = summary.lift.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    UnitTag(summary.lift.unit)
                }

                if (!summary.hasSessions) {
                    Text(
                        text = if (reorderMode) "No sessions yet" else "No sessions yet · tap to log",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SummaryLine(
                        label = "BEST",
                        labelColor = MaterialTheme.colorScheme.primary,
                        session = summary.best,
                        trailing = null,
                    )
                    SummaryLine(
                        label = "LAST",
                        labelColor = MaterialTheme.colorScheme.secondary,
                        session = summary.recent,
                        trailing = summary.recent?.let { LiftFormat.relativeDate(it.date, today) },
                        showTrophy = summary.recentIsBest,
                    )
                }
            }
            if (reorderMode) {
                Column {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${summary.lift.name} up")
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${summary.lift.name} down")
                    }
                }
            }
        }
    }
}

/** "BEST  225×5 · 225×5 · 205×6" — renders only the sets that exist (1–3). */
@Composable
private fun SummaryLine(
    label: String,
    labelColor: Color,
    session: SessionSummary?,
    trailing: String?,
    showTrophy: Boolean = false,
) {
    val setsText = session?.let { LiftFormat.sets(it.sets) } ?: "—"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "$label: ${setsText.replace(LiftFormat.TIMES, " by ")}" +
                (trailing?.let { ", $it" } ?: "") + if (showTrophy) ", best session" else ""
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier.width(40.dp),
        )
        Text(
            text = setsText,
            style = MaterialTheme.typography.bodyLarge.tabular(),
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (showTrophy) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(16.dp),
            )
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
fun UnitTag(unit: WeightUnit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier,
    ) {
        Text(
            text = unit.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun EmptyCategoryRow(onAddLift: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp),
    ) {
        Text(
            "No lifts in this category",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAddLift) { Text("Add lift") }
    }
}

// --------------------------------------------------------------------- previews

@Preview(name = "Lift card – 3 sets, recent = best")
@Composable
private fun LiftCardFullPreview() {
    LiftTrackerTheme(darkTheme = true) {
        LiftCard(PreviewData.benchSummary, PreviewData.today, false, true, true, {}, {}, {})
    }
}

@Preview(name = "Lift card – 1 and 2 sets")
@Composable
private fun LiftCardPartialPreview() {
    LiftTrackerTheme(darkTheme = true) {
        LiftCard(PreviewData.squatSummary, PreviewData.today, false, true, true, {}, {}, {})
    }
}

@Preview(name = "Lift card – no sessions")
@Composable
private fun LiftCardEmptyPreview() {
    LiftTrackerTheme {
        LiftCard(PreviewData.emptySummary, PreviewData.today, false, true, true, {}, {}, {})
    }
}

@Preview(name = "Lift card – reorder mode")
@Composable
private fun LiftCardReorderPreview() {
    LiftTrackerTheme(darkTheme = true) {
        LiftCard(PreviewData.benchSummary, PreviewData.today, true, false, true, {}, {}, {})
    }
}
