package com.lifttracker.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.domain.ChartPoint
import com.lifttracker.domain.LiftFormat
import com.lifttracker.domain.NiceScale
import com.lifttracker.domain.ProgressMetric
import com.lifttracker.domain.ProgressSeries
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.preview.PreviewData
import com.lifttracker.ui.theme.LiftTrackerTheme
import com.lifttracker.ui.theme.chartLineColor
import com.lifttracker.ui.theme.tabular
import java.time.LocalDate
import kotlin.math.abs

/** Above this many sessions only the active point gets a marker, so the line stays readable. */
private const val MAX_MARKERS = 24

/**
 * Progress over time for one lift, switchable between total volume and top-set volume.
 *
 * Anatomy: metric toggle → readout (value leads, then date, sets and change vs previous)
 * → single-series line with a labelled y-axis and first/last dates. Tap or drag horizontally
 * to move the crosshair; the readout follows. With nothing selected it shows the latest session.
 * Every value is also in the history list below, which acts as the chart's table view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressChartCard(
    points: List<ChartPoint>,
    metric: ProgressMetric,
    unit: WeightUnit,
    today: LocalDate,
    onMetricChange: (ProgressMetric) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "PROGRESS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ProgressMetric.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == metric,
                        onClick = { onMetricChange(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, ProgressMetric.entries.size),
                    ) { Text(option.shortLabel) }
                }
            }

            if (points.size < 2) {
                Text(
                    text = if (points.isEmpty()) {
                        "Log sessions to see your progress here."
                    } else {
                        "Log one more session to see a trend line."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                ProgressChart(points = points, metric = metric, unit = unit, today = today)
            }
        }
    }
}

@Composable
private fun ProgressChart(
    points: List<ChartPoint>,
    metric: ProgressMetric,
    unit: WeightUnit,
    today: LocalDate,
) {
    // Selection resets whenever the data or metric changes.
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val activeIndex = selectedIndex ?: points.lastIndex

    ChartReadout(
        point = points[activeIndex],
        previous = points.getOrNull(activeIndex - 1),
        isLatest = selectedIndex == null,
        metric = metric,
        unit = unit,
        today = today,
    )

    val lineColor = chartLineColor()
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    ).tabular()
    val textMeasurer = rememberTextMeasurer()

    val scale = remember(points) { NiceScale.of(points.minOf { it.value }, points.maxOf { it.value }) }
    // x is proportional to the calendar date, so gaps in training show as gaps.
    val xFractions = remember(points) {
        val first = points.first().date.toEpochDay()
        val span = (points.last().date.toEpochDay() - first).coerceAtLeast(1)
        points.map { (it.date.toEpochDay() - first).toFloat() / span }
    }
    val description = remember(points, metric, unit) { chartDescription(points, metric, unit) }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures { offset ->
                    val g = ChartGeometry(size.width.toFloat(), size.height.toFloat(), this)
                    selectedIndex = g.nearestIndex(offset.x, xFractions)
                }
            }
            .pointerInput(points) {
                // Horizontal only, so vertical swipes still scroll the screen.
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val g = ChartGeometry(size.width.toFloat(), size.height.toFloat(), this)
                        selectedIndex = g.nearestIndex(offset.x, xFractions)
                    },
                ) { change, _ ->
                    change.consume()
                    val g = ChartGeometry(size.width.toFloat(), size.height.toFloat(), this)
                    selectedIndex = g.nearestIndex(change.position.x, xFractions)
                }
            },
    ) {
        val g = ChartGeometry(size.width, size.height, this)

        // Recessive grid + y labels.
        scale.ticks.forEach { tick ->
            val y = g.y(scale.fraction(tick))
            drawLine(gridColor, Offset(g.left, y), Offset(g.right, y), strokeWidth = 1.dp.toPx())
            val label = textMeasurer.measure(LiftFormat.compact(tick), labelStyle)
            drawText(
                label,
                topLeft = Offset(g.left - 8.dp.toPx() - label.size.width, y - label.size.height / 2f),
            )
        }

        val offsets = points.mapIndexed { i, p -> Offset(g.x(xFractions[i]), g.y(scale.fraction(p.value))) }

        // 2dp line, rounded joins.
        val path = Path().apply {
            moveTo(offsets[0].x, offsets[0].y)
            for (i in 1..offsets.lastIndex) lineTo(offsets[i].x, offsets[i].y)
        }
        drawPath(
            path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Crosshair on the active session (only when the user picked one).
        if (selectedIndex != null) {
            val x = offsets[activeIndex].x
            drawLine(
                crosshairColor.copy(alpha = 0.6f),
                Offset(x, g.top),
                Offset(x, g.bottom),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // 8dp markers with a 2dp surface ring; the active one is larger.
        offsets.forEachIndexed { i, o ->
            val active = i == activeIndex
            if (points.size <= MAX_MARKERS || active) {
                val r = if (active) 6.dp.toPx() else 4.dp.toPx()
                drawCircle(surfaceColor, radius = r + 2.dp.toPx(), center = o)
                drawCircle(lineColor, radius = r, center = o)
            }
        }

        // First / last dates under the plot.
        val year = today.year
        val firstLabel = textMeasurer.measure(LiftFormat.axisDate(points.first().date, year), labelStyle)
        val lastLabel = textMeasurer.measure(LiftFormat.axisDate(points.last().date, year), labelStyle)
        val labelY = g.bottom + 6.dp.toPx()
        drawText(firstLabel, topLeft = Offset(g.left, labelY))
        if (g.right - lastLabel.size.width > g.left + firstLabel.size.width + 8.dp.toPx()) {
            drawText(lastLabel, topLeft = Offset(g.right - lastLabel.size.width, labelY))
        }
    }

    Text(
        text = "${metric.description}. Tap or drag the chart to inspect a session.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Value first (the reader already knows the metric), then context. */
@Composable
private fun ChartReadout(
    point: ChartPoint,
    previous: ChartPoint?,
    isLatest: Boolean,
    metric: ProgressMetric,
    unit: WeightUnit,
    today: LocalDate,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                LiftFormat.volume(point.value, unit),
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    previous == null -> "first session"
                    else -> deltaText(point.value - previous.value, unit)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        val dateText = if (isLatest) {
            "Latest · ${LiftFormat.relativeDate(point.date, today)}"
        } else {
            LiftFormat.longDate(point.date)
        }
        val setsText = when (metric) {
            ProgressMetric.TOTAL_VOLUME -> LiftFormat.sets(point.highlightSets)
            ProgressMetric.TOP_SET -> "top set " + LiftFormat.sets(point.highlightSets)
        }
        Text(
            "$dateText · $setsText",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun deltaText(delta: Double, unit: WeightUnit): String = when {
    abs(delta) < 0.5 -> "same as previous"
    delta > 0 -> "▲ ${LiftFormat.volume(delta, unit)} vs previous"
    else -> "▼ ${LiftFormat.volume(-delta, unit)} vs previous"
}

private fun chartDescription(points: List<ChartPoint>, metric: ProgressMetric, unit: WeightUnit): String {
    val best = points.maxBy { it.value }
    val latest = points.last()
    return "${metric.label} chart, ${points.size} sessions from ${LiftFormat.longDate(points.first().date)} " +
        "to ${LiftFormat.longDate(latest.date)}. Latest ${LiftFormat.volume(latest.value, unit)}. " +
        "Highest ${LiftFormat.volume(best.value, unit)} on ${LiftFormat.longDate(best.date)}. " +
        "Every session is also listed in the history below."
}

/** Plot area inside the canvas: room on the left for y labels, below for dates. */
private class ChartGeometry(width: Float, height: Float, density: Density) {
    val left: Float = with(density) { 44.dp.toPx() }
    val right: Float = width - with(density) { 10.dp.toPx() }
    val top: Float = with(density) { 10.dp.toPx() }
    val bottom: Float = height - with(density) { 24.dp.toPx() }

    fun x(fraction: Float): Float = left + fraction * (right - left)
    fun y(fraction: Float): Float = bottom - fraction * (bottom - top)

    /** Snaps to the session nearest the pointer's x, so readers aim at a date, not a 2dp line. */
    fun nearestIndex(pointerX: Float, xFractions: List<Float>): Int =
        xFractions.indices.minBy { abs(x(xFractions[it]) - pointerX) }
}

// -------------------------------------------------------------------------- previews

@Composable
private fun PreviewCard(metric: ProgressMetric) {
    ProgressChartCard(
        points = ProgressSeries.build(PreviewData.trendSessions, metric),
        metric = metric,
        unit = WeightUnit.LB,
        today = PreviewData.today,
        onMetricChange = {},
        modifier = Modifier.padding(12.dp),
    )
}

@Preview(name = "Chart – total volume, dark")
@Composable
private fun ChartTotalDarkPreview() {
    LiftTrackerTheme(darkTheme = true) { Surface { PreviewCard(ProgressMetric.TOTAL_VOLUME) } }
}

@Preview(name = "Chart – top set, true black")
@Composable
private fun ChartTopSetBlackPreview() {
    LiftTrackerTheme(darkTheme = true, pureBlack = true) { Surface { PreviewCard(ProgressMetric.TOP_SET) } }
}

@Preview(name = "Chart – total volume, light")
@Composable
private fun ChartTotalLightPreview() {
    LiftTrackerTheme(darkTheme = false) { Surface { PreviewCard(ProgressMetric.TOTAL_VOLUME) } }
}

@Preview(name = "Chart – one session")
@Composable
private fun ChartOnePointPreview() {
    LiftTrackerTheme(darkTheme = true) {
        Surface {
            ProgressChartCard(
                points = ProgressSeries.build(PreviewData.trendSessions.take(1), ProgressMetric.TOTAL_VOLUME),
                metric = ProgressMetric.TOTAL_VOLUME,
                unit = WeightUnit.LB,
                today = PreviewData.today,
                onMetricChange = {},
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}
