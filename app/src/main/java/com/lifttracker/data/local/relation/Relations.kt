package com.lifttracker.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.lifttracker.data.local.entity.LiftSetEntity
import com.lifttracker.data.local.entity.WorkoutSessionEntity
import java.time.LocalDate

/** A session together with its sets (Room does not guarantee set order; sort in mapping). */
data class SessionWithSets(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val sets: List<LiftSetEntity>,
)

/**
 * Per-session aggregates computed in SQL so the main screen can pick each lift's
 * Best and Most Recent session without loading every set ever logged.
 * Formulas mirror [com.lifttracker.domain.model.Session] exactly.
 */
data class SessionAggregate(
    val sessionId: Long,
    val liftId: Long,
    val date: LocalDate,
    val volume: Double,
    val bestE1rm: Double,
    val totalReps: Int,
    val setCount: Int,
)
