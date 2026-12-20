package com.lifttracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.lifttracker.data.local.entity.LiftSetEntity
import com.lifttracker.data.local.entity.WorkoutSessionEntity
import com.lifttracker.data.local.relation.SessionAggregate
import com.lifttracker.data.local.relation.SessionWithSets
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface SessionDao {

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE liftId = :liftId ORDER BY date DESC")
    fun observeForLift(liftId: Long): Flow<List<SessionWithSets>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE liftId = :liftId ORDER BY date DESC")
    suspend fun getForLift(liftId: Long): List<SessionWithSets>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getWithSets(id: Long): SessionWithSets?

    @Query("SELECT id FROM workout_sessions WHERE liftId = :liftId AND date = :date LIMIT 1")
    suspend fun findIdByDate(liftId: Long, date: LocalDate): Long?

    /**
     * One row per session with SQL-side aggregates.
     * e1RM uses Epley (w × (1 + reps/30)), except a single rep counts as the weight itself.
     * Must stay in sync with Session.volume / SetEntry.estimatedOneRepMax.
     */
    @Query(
        """
        SELECT s.id AS sessionId,
               s.liftId AS liftId,
               s.date AS date,
               COALESCE(SUM(st.weight * st.reps), 0) AS volume,
               COALESCE(MAX(CASE WHEN st.reps <= 1 THEN st.weight
                                 ELSE st.weight * (1 + st.reps / 30.0) END), 0) AS bestE1rm,
               COALESCE(SUM(st.reps), 0) AS totalReps,
               COUNT(st.id) AS setCount
        FROM workout_sessions s
        LEFT JOIN lift_sets st ON st.sessionId = s.id
        GROUP BY s.id
        """,
    )
    fun observeAggregates(): Flow<List<SessionAggregate>>

    @Query("SELECT * FROM lift_sets WHERE sessionId IN (:sessionIds) ORDER BY sessionId, setNumber")
    fun observeSetsFor(sessionIds: List<Long>): Flow<List<LiftSetEntity>>

    /** Fallback when the featured-session list would exceed SQLite's bound-variable limit. */
    @Query("SELECT * FROM lift_sets ORDER BY sessionId, setNumber")
    fun observeAllSets(): Flow<List<LiftSetEntity>>

    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    /** Returns rows updated (0 if the session was deleted concurrently). */
    @Update
    suspend fun updateSession(session: WorkoutSessionEntity): Int

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Insert
    suspend fun insertSets(sets: List<LiftSetEntity>)

    @Query("DELETE FROM lift_sets WHERE sessionId = :sessionId")
    suspend fun deleteSetsFor(sessionId: Long)

    /** Converts every logged weight for a lift (used when switching lb ⇄ kg with conversion). */
    @Query(
        """
        UPDATE lift_sets SET weight = ROUND(weight * :factor, 2)
        WHERE sessionId IN (SELECT id FROM workout_sessions WHERE liftId = :liftId)
        """,
    )
    suspend fun scaleWeightsForLift(liftId: Long, factor: Double)

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE liftId = :liftId")
    suspend fun countForLift(liftId: Long): Int
}
