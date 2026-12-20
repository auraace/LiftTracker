package com.lifttracker.ui.preview

import com.lifttracker.domain.BestSessionRule
import com.lifttracker.domain.ProgressMetric
import com.lifttracker.domain.ProgressSeries
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.CategoryWithLifts
import com.lifttracker.domain.model.Lift
import com.lifttracker.domain.model.LiftSummary
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SessionSummary
import com.lifttracker.domain.model.SetEntry
import com.lifttracker.domain.model.WeightUnit
import com.lifttracker.ui.detail.LiftDetailUiState
import com.lifttracker.ui.home.HomeUiState
import java.time.LocalDate

/** Static sample data for @Preview functions only. */
object PreviewData {
    val today: LocalDate = LocalDate.of(2026, 12, 19)

    private fun sets(vararg pairs: Pair<Double, Int>) =
        pairs.mapIndexed { i, (w, r) -> SetEntry(i + 1, w, r) }

    val push = Category(1, "Push", 0)
    val legs = Category(2, "Legs", 1)
    val pull = Category(3, "Pull", 2)

    val bench = Lift(1, push.id, "Bench Press", WeightUnit.LB, 0)
    val ohp = Lift(2, push.id, "Overhead Press", WeightUnit.LB, 1)
    val squat = Lift(3, legs.id, "Back Squat", WeightUnit.KG, 0)

    val benchSummary = LiftSummary(
        lift = bench,
        best = SessionSummary(10, today, sets(225.0 to 5, 225.0 to 5, 205.0 to 6)),
        recent = SessionSummary(10, today, sets(225.0 to 5, 225.0 to 5, 205.0 to 6)),
    )
    val squatSummary = LiftSummary(
        lift = squat,
        best = SessionSummary(20, today.minusDays(9), sets(142.5 to 5, 142.5 to 5)),
        recent = SessionSummary(21, today.minusDays(1), sets(150.0 to 3)),
    )
    val emptySummary = LiftSummary(lift = ohp, best = null, recent = null)

    val homeState = HomeUiState(
        isLoading = false,
        today = today,
        sections = listOf(
            CategoryWithLifts(push, listOf(benchSummary, emptySummary)),
            CategoryWithLifts(legs, listOf(squatSummary)),
            CategoryWithLifts(pull, emptyList()),
        ),
    )

    val benchSessions: List<Session> = listOf(
        Session(10, bench.id, today, "Felt strong, paused reps", sets(225.0 to 5, 225.0 to 5, 205.0 to 6)),
        Session(11, bench.id, today.minusDays(4), null, sets(215.0 to 5, 215.0 to 5, 215.0 to 4)),
        Session(12, bench.id, today.minusDays(8), null, sets(205.0 to 8, 205.0 to 7)),
        Session(13, bench.id, today.minusDays(40), null, sets(185.0 to 10)),
    )

    /** ~10 weeks of bench sessions with a realistic, uneven upward trend. */
    val trendSessions: List<Session> = listOf(
        Triple(70L, 185.0, listOf(8, 8, 7)),
        Triple(63L, 190.0, listOf(8, 7, 7)),
        Triple(56L, 195.0, listOf(6, 6, 6)),
        Triple(52L, 195.0, listOf(8, 7, 6)),
        Triple(42L, 205.0, listOf(5, 5, 5)),
        Triple(35L, 205.0, listOf(6, 6, 5)),
        Triple(31L, 200.0, listOf(5, 5)),
        Triple(21L, 215.0, listOf(5, 5, 4)),
        Triple(14L, 215.0, listOf(5, 5, 5)),
        Triple(4L, 225.0, listOf(5, 5, 4)),
        Triple(0L, 225.0, listOf(5, 5, 6)),
    ).mapIndexed { i, (daysAgo, weight, reps) ->
        Session(
            id = 100L + i,
            liftId = bench.id,
            date = today.minusDays(daysAgo),
            notes = null,
            sets = reps.mapIndexed { n, r -> SetEntry(n + 1, weight, r) },
        )
    }.reversed()

    val detailState = LiftDetailUiState(
        isLoading = false,
        lift = bench,
        categoryName = push.name,
        categories = listOf(push, legs, pull),
        sessions = trendSessions,
        bestSessionId = BestSessionRule.pickBest(trendSessions.map { it.stats() })?.sessionId,
        chartPoints = ProgressSeries.build(trendSessions, ProgressMetric.TOTAL_VOLUME),
        today = today,
    )
}
