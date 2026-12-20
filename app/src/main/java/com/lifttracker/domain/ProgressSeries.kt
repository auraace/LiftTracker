package com.lifttracker.domain

import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SetEntry
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** What the progress chart plots per session. */
enum class ProgressMetric(val label: String, val shortLabel: String, val description: String) {
    TOTAL_VOLUME(
        label = "Total volume",
        shortLabel = "Total volume",
        description = "Sum of weight × reps across every set in the session",
    ),
    TOP_SET(
        label = "Top set volume",
        shortLabel = "Top set",
        description = "Weight × reps of the session's single biggest set",
    ),
}

/** One plotted session. [highlightSets] are the sets that produced [value] (all sets, or just the top set). */
data class ChartPoint(
    val sessionId: Long,
    val date: LocalDate,
    val value: Double,
    val highlightSets: List<SetEntry>,
)

object ProgressSeries {

    /** Chronological (oldest → newest) points for [metric]; sessions with no sets are skipped. */
    fun build(sessions: List<Session>, metric: ProgressMetric): List<ChartPoint> =
        sessions
            .filter { it.sets.isNotEmpty() }
            .sortedBy { it.date }
            .map { session ->
                when (metric) {
                    ProgressMetric.TOTAL_VOLUME -> ChartPoint(
                        sessionId = session.id,
                        date = session.date,
                        value = session.volume,
                        highlightSets = session.sets,
                    )
                    ProgressMetric.TOP_SET -> {
                        // Equal-volume sets (200×5 vs 250×4) resolve to the heavier one.
                        val top = session.sets.maxWith(compareBy<SetEntry> { it.volume }.thenBy { it.weight })
                        ChartPoint(
                            sessionId = session.id,
                            date = session.date,
                            value = top.volume,
                            highlightSets = listOf(top),
                        )
                    }
                }
            }
}

/**
 * "Nice" y-axis bounds and ticks (1, 2, 2.5, 5 × 10ⁿ steps) that enclose [min]..[max].
 * The axis does not force zero: volume trends are small relative to their size, and a
 * zero baseline would flatten every line. Each tick is labelled, so the scale is explicit.
 */
data class NiceScale(val min: Double, val max: Double, val step: Double) {
    val ticks: List<Double>
        get() {
            val count = ((max - min) / step).roundToInt()
            return (0..count).map { min + it * step }
        }

    /** 0f at [min], 1f at [max]. */
    fun fraction(value: Double): Float = if (max == min) 0.5f else ((value - min) / (max - min)).toFloat()

    companion object {
        fun of(dataMin: Double, dataMax: Double, targetTicks: Int = 4): NiceScale {
            require(targetTicks >= 2)
            var lo = dataMin
            var hi = dataMax
            if (hi - lo < 1e-9) {
                // Flat series: give it room above and below so the line sits mid-chart.
                val pad = if (abs(hi) < 1e-9) 10.0 else abs(hi) * 0.1
                lo -= pad
                hi += pad
            }
            val rawStep = (hi - lo) / (targetTicks - 1)
            val step = niceStep(rawStep)
            val niceMin = floor(lo / step) * step
            val niceMax = ceil(hi / step) * step
            // Volume is never negative; don't show negative ticks.
            val clampedMin = if (dataMin >= 0 && niceMin < 0) 0.0 else niceMin
            return NiceScale(clampedMin, niceMax, step)
        }

        private fun niceStep(raw: Double): Double {
            val exponent = floor(log10(raw))
            val base = 10.0.pow(exponent)
            val fraction = raw / base
            val nice = when {
                fraction <= 1.0 -> 1.0
                fraction <= 2.0 -> 2.0
                fraction <= 2.5 -> 2.5
                fraction <= 5.0 -> 5.0
                else -> 10.0
            }
            return nice * base
        }
    }
}
