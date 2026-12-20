package com.lifttracker.domain

import com.lifttracker.domain.model.SessionStats
import kotlin.math.roundToLong

/**
 * The single definition of "Best Session", used by the main screen (from SQL aggregates)
 * and the detail screen (from full sessions), so both always agree.
 *
 * Ranking, highest wins:
 *  1. Total volume  = Σ (weight × reps)
 *  2. Best single-set estimated 1RM (Epley; a 1-rep set counts as its weight)
 *  3. Total reps    (makes bodyweight lifts logged at weight 0 still rank sensibly)
 *  4. Most recent date (re-matching a best moves the badge to the newer session)
 *
 * Values are compared after rounding to 0.01 so SQL vs Kotlin floating-point summation
 * order can never flip a tie between the two screens.
 */
object BestSessionRule {

    const val SHORT_LABEL = "Best = most volume"

    const val DESCRIPTION =
        "Best session = highest total volume (sum of weight × reps across its sets). " +
            "Ties go to the highest estimated 1RM of any single set (Epley), " +
            "then the most total reps, then the most recent date."

    val comparator: Comparator<SessionStats> =
        compareBy<SessionStats> { it.volume.round2() }
            .thenBy { it.bestE1rm.round2() }
            .thenBy { it.totalReps }
            .thenBy { it.date }

    /** Returns the best session, ignoring sessions with no sets; null if none qualify. */
    fun pickBest(sessions: Collection<SessionStats>): SessionStats? =
        sessions.asSequence().filter { it.setCount > 0 }.maxWithOrNull(comparator)

    /** Most recent session with at least one set. */
    fun pickRecent(sessions: Collection<SessionStats>): SessionStats? =
        sessions.asSequence().filter { it.setCount > 0 }.maxByOrNull { it.date }

    private fun Double.round2(): Long = (this * 100).roundToLong()
}
