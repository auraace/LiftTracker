package com.lifttracker.data.repository

import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.CategoryWithLifts
import com.lifttracker.domain.model.Lift
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SessionDraft
import com.lifttracker.domain.model.WeightUnit
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for the UI. All writes validate input and throw
 * [com.lifttracker.domain.DomainException] with a user-presentable message on failure.
 */
interface LiftRepository {

    // ---- Reads ----
    /** Categories in user order, each with its lifts and their Best / Most Recent summaries. */
    fun observeHome(): Flow<List<CategoryWithLifts>>

    fun observeCategories(): Flow<List<Category>>

    fun observeLift(liftId: Long): Flow<Lift?>

    /** Sessions for a lift, newest first, sets sorted by set number. */
    fun observeSessions(liftId: Long): Flow<List<Session>>

    suspend fun getSessions(liftId: Long): List<Session>

    // ---- Categories ----
    suspend fun addCategory(name: String): Long
    suspend fun renameCategory(categoryId: Long, name: String)
    suspend fun deleteCategory(categoryId: Long)
    /** Moves a category by [delta] positions (-1 = up, +1 = down) and renormalizes sortOrder. */
    suspend fun moveCategory(categoryId: Long, delta: Int)

    // ---- Lifts ----
    suspend fun addLift(name: String, categoryId: Long, unit: WeightUnit): Long

    /**
     * Updates a lift. When [unit] changes and [convertWeights] is true, every logged weight
     * is converted (rounded to 0.01); otherwise numbers are kept and only the label changes.
     */
    suspend fun updateLift(liftId: Long, name: String, categoryId: Long, unit: WeightUnit, convertWeights: Boolean)
    suspend fun deleteLift(liftId: Long)
    suspend fun moveLift(liftId: Long, delta: Int)

    // ---- Sessions ----
    /**
     * Inserts or updates a session and replaces its sets atomically.
     * If another session of the same lift already exists on [SessionDraft.date]:
     *  - [replaceExisting] = false → throws [com.lifttracker.domain.SessionConflictException]
     *  - [replaceExisting] = true  → the other session is deleted in the same transaction.
     * @return the saved session id.
     */
    suspend fun saveSession(draft: SessionDraft, replaceExisting: Boolean = false): Long

    /** Deletes a session and returns what was deleted (for Undo), or null if it was already gone. */
    suspend fun deleteSession(sessionId: Long): Session?

    // ---- Data management ----
    suspend fun seedIfFirstLaunch()
    /** Adds starter categories/lifts, skipping names that already exist. */
    suspend fun loadStarterData()
    /** Wipes everything; starter data is not re-added automatically. */
    suspend fun clearAllData()
}
