package com.lifttracker.domain.model

import java.time.LocalDate

enum class WeightUnit(val label: String) {
    LB("lb"),
    KG("kg");

    /** Multiply a weight in this unit by this factor to express it in [target]. */
    fun factorTo(target: WeightUnit): Double = when {
        this == target -> 1.0
        this == LB -> LB_TO_KG
        else -> 1.0 / LB_TO_KG
    }

    companion object {
        const val LB_TO_KG = 0.45359237
    }
}

data class Category(
    val id: Long,
    val name: String,
    val sortOrder: Int,
)

data class Lift(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val unit: WeightUnit,
    val sortOrder: Int,
)

data class SetEntry(
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
) {
    val volume: Double get() = weight * reps
    val estimatedOneRepMax: Double get() = OneRepMax.epley(weight, reps)
}

object OneRepMax {
    /** Epley formula. A single rep is the weight itself (avoids inflating true singles by 3%). */
    fun epley(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1 + reps / 30.0)
}

/** The numbers the Best Session rule compares; built from either full sessions or SQL aggregates. */
data class SessionStats(
    val sessionId: Long,
    val date: LocalDate,
    val volume: Double,
    val bestE1rm: Double,
    val totalReps: Int,
    val setCount: Int,
)

data class Session(
    val id: Long,
    val liftId: Long,
    val date: LocalDate,
    val notes: String?,
    val sets: List<SetEntry>, // sorted by setNumber, size 1..3
) {
    val volume: Double get() = sets.sumOf { it.volume }
    val bestE1rm: Double get() = sets.maxOfOrNull { it.estimatedOneRepMax } ?: 0.0
    val totalReps: Int get() = sets.sumOf { it.reps }

    fun stats() = SessionStats(id, date, volume, bestE1rm, totalReps, sets.size)
}

/** Compact session used on the main screen (no notes). */
data class SessionSummary(
    val id: Long,
    val date: LocalDate,
    val sets: List<SetEntry>,
) {
    val volume: Double get() = sets.sumOf { it.volume }
}

data class LiftSummary(
    val lift: Lift,
    val best: SessionSummary?,
    val recent: SessionSummary?,
) {
    val hasSessions: Boolean get() = recent != null
    val recentIsBest: Boolean get() = best != null && best.id == recent?.id
}

data class CategoryWithLifts(
    val category: Category,
    val lifts: List<LiftSummary>,
)

/** Input to [com.lifttracker.data.repository.LiftRepository.saveSession]. */
data class SessionDraft(
    val liftId: Long,
    val sessionId: Long?, // null = new session
    val date: LocalDate,
    val notes: String?,
    val sets: List<SetEntry>,
)
