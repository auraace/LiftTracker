package com.lifttracker.domain

import com.lifttracker.domain.model.SetEntry
import com.lifttracker.domain.model.WeightUnit
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** All user-visible number/date formatting in one place (pure Kotlin, unit-testable). */
object LiftFormat {
    const val TIMES = "×"
    const val SEPARATOR = " · "

    /** 225.0 → "225", 102.5 → "102.5", 1.25 → "1.25". Locale-independent decimal point. */
    fun weight(value: Double): String =
        BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .let { if (it.scale() < 0) it.setScale(0) else it }
            .toPlainString()

    /** "225×5" */
    fun set(set: SetEntry): String = "${weight(set.weight)}$TIMES${set.reps}"

    /** "225×5 · 225×5 · 205×6" — shows only the sets that exist (1–3), no placeholders. */
    fun sets(sets: List<SetEntry>): String =
        sets.sortedBy { it.setNumber }.take(InputValidator.MAX_SETS).joinToString(SEPARATOR) { set(it) }

    /** "3,280 lb" */
    fun volume(value: Double, unit: WeightUnit): String =
        "%,d %s".format(Locale.getDefault(), Math.round(value), unit.label)

    /** Axis labels: 950 → "950", 12500 → "12.5k", 1_200_000 → "1.2M". */
    fun compact(value: Double): String {
        val abs = kotlin.math.abs(value)
        return when {
            abs >= 1_000_000 -> weight(value / 1_000_000).take(5).trimEnd('.') + "M"
            abs >= 1_000 -> BigDecimal.valueOf(value / 1_000)
                .setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
                .let { if (it.scale() < 0) it.setScale(0) else it }
                .toPlainString() + "k"
            else -> weight(Math.round(value).toDouble())
        }
    }

    /** "Dec 12" within [referenceYear], otherwise "Dec '25". */
    fun axisDate(date: LocalDate, referenceYear: Int): String =
        if (date.year == referenceYear) date.format(shortDate) else date.format(monthYear)

    private val monthYear = DateTimeFormatter.ofPattern("MMM ''yy", Locale.getDefault())

    /** For pre-filling edit fields: 225.0 → "225". */
    fun weightInput(value: Double): String = weight(value)

    private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val shortDateWithYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val longDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())

    /** "Today", "Yesterday", "Dec 12", or "Dec 12, 2025" for other years. */
    fun relativeDate(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (date.year == today.year) date.format(shortDate) else date.format(shortDateWithYear)
    }

    /** "Sat, Dec 19, 2026" */
    fun longDate(date: LocalDate): String = date.format(longDate)
}
