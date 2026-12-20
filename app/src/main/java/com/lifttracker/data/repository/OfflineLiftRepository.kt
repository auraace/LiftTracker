package com.lifttracker.data.repository

import androidx.room.withTransaction
import com.lifttracker.data.local.LiftDatabase
import com.lifttracker.data.local.SeedData
import com.lifttracker.data.local.entity.CategoryEntity
import com.lifttracker.data.local.entity.LiftEntity
import com.lifttracker.data.local.entity.LiftSetEntity
import com.lifttracker.data.local.entity.WorkoutSessionEntity
import com.lifttracker.data.local.relation.SessionAggregate
import com.lifttracker.data.prefs.AppPreferences
import com.lifttracker.domain.BestSessionRule
import com.lifttracker.domain.DomainException
import com.lifttracker.domain.InputValidator
import com.lifttracker.domain.NameValidation
import com.lifttracker.domain.SessionConflictException
import com.lifttracker.domain.model.Category
import com.lifttracker.domain.model.CategoryWithLifts
import com.lifttracker.domain.model.Lift
import com.lifttracker.domain.model.LiftSummary
import com.lifttracker.domain.model.Session
import com.lifttracker.domain.model.SessionDraft
import com.lifttracker.domain.model.SessionSummary
import com.lifttracker.domain.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class OfflineLiftRepository(
    private val db: LiftDatabase,
    private val prefs: AppPreferences,
) : LiftRepository {

    private val categoryDao = db.categoryDao()
    private val liftDao = db.liftDao()
    private val sessionDao = db.sessionDao()

    // ------------------------------------------------------------------ reads

    private data class HomeSnapshot(
        val categories: List<CategoryEntity>,
        val lifts: List<LiftEntity>,
        val aggregates: List<SessionAggregate>,
    )

    private data class FeaturedIds(val bestId: Long?, val recentId: Long?)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeHome(): Flow<List<CategoryWithLifts>> =
        combine(
            categoryDao.observeAll(),
            liftDao.observeAll(),
            sessionDao.observeAggregates(),
        ) { categories, lifts, aggregates -> HomeSnapshot(categories, lifts, aggregates) }
            .distinctUntilChanged()
            .flatMapLatest { snapshot ->
                // 1) Pick Best + Most Recent per lift from cheap per-session aggregates.
                val featured: Map<Long, FeaturedIds> = snapshot.aggregates
                    .groupBy { it.liftId }
                    .mapValues { (_, aggs) ->
                        val stats = aggs.map { it.toStats() }
                        FeaturedIds(
                            bestId = BestSessionRule.pickBest(stats)?.sessionId,
                            recentId = BestSessionRule.pickRecent(stats)?.sessionId,
                        )
                    }
                val ids = featured.values.flatMap { listOfNotNull(it.bestId, it.recentId) }.distinct()

                // 2) Load sets only for those sessions (≤ 2 per lift).
                val setsFlow: Flow<List<LiftSetEntity>> = when {
                    ids.isEmpty() -> flowOf(emptyList())
                    ids.size > MAX_SQL_ARGS -> sessionDao.observeAllSets()
                    else -> sessionDao.observeSetsFor(ids)
                }
                setsFlow.map { sets -> buildHome(snapshot, featured, sets.groupBy { it.sessionId }) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private fun buildHome(
        snapshot: HomeSnapshot,
        featured: Map<Long, FeaturedIds>,
        setsBySession: Map<Long, List<LiftSetEntity>>,
    ): List<CategoryWithLifts> {
        val aggregatesById = snapshot.aggregates.associateBy { it.sessionId }
        val liftsByCategory = snapshot.lifts.groupBy { it.categoryId }

        fun summary(sessionId: Long?): SessionSummary? {
            val agg = sessionId?.let(aggregatesById::get) ?: return null
            val sets = setsBySession[sessionId].orEmpty().sortedBy { it.setNumber }.map { it.toDomain() }
            if (sets.isEmpty()) return null
            return SessionSummary(id = agg.sessionId, date = agg.date, sets = sets)
        }

        return snapshot.categories.map { category ->
            CategoryWithLifts(
                category = category.toDomain(),
                lifts = liftsByCategory[category.id].orEmpty().map { lift ->
                    val ids = featured[lift.id]
                    LiftSummary(
                        lift = lift.toDomain(),
                        best = summary(ids?.bestId),
                        recent = summary(ids?.recentId),
                    )
                },
            )
        }
    }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeLift(liftId: Long): Flow<Lift?> =
        liftDao.observeById(liftId).map { it?.toDomain() }

    override fun observeSessions(liftId: Long): Flow<List<Session>> =
        sessionDao.observeForLift(liftId)
            .map { list -> list.map { it.session.toDomain(it.sets) } }
            .flowOn(Dispatchers.Default)

    override suspend fun getSessions(liftId: Long): List<Session> =
        sessionDao.getForLift(liftId).map { it.session.toDomain(it.sets) }

    // ------------------------------------------------------------ categories

    override suspend fun addCategory(name: String): Long = db.withTransaction {
        val clean = requireName(name, "Category name")
        if (categoryDao.findByName(clean) != null) {
            throw DomainException("A category named “$clean” already exists")
        }
        categoryDao.insert(CategoryEntity(name = clean, sortOrder = categoryDao.maxSortOrder() + 1))
    }

    override suspend fun renameCategory(categoryId: Long, name: String) = db.withTransaction {
        val clean = requireName(name, "Category name")
        val existing = categoryDao.findByName(clean)
        if (existing != null && existing.id != categoryId) {
            throw DomainException("A category named “$clean” already exists")
        }
        categoryDao.rename(categoryId, clean)
    }

    override suspend fun deleteCategory(categoryId: Long) = categoryDao.delete(categoryId)

    override suspend fun moveCategory(categoryId: Long, delta: Int) = db.withTransaction {
        val reordered = categoryDao.getAll().moved({ it.id == categoryId }, delta)
            ?: return@withTransaction
        reordered.forEachIndexed { index, c ->
            if (c.sortOrder != index) categoryDao.updateSortOrder(c.id, index)
        }
    }

    // ------------------------------------------------------------------ lifts

    override suspend fun addLift(name: String, categoryId: Long, unit: WeightUnit): Long =
        db.withTransaction {
            val clean = requireName(name, "Lift name")
            categoryDao.getById(categoryId) ?: throw DomainException("Choose a category")
            if (liftDao.findByName(clean) != null) {
                throw DomainException("A lift named “$clean” already exists")
            }
            liftDao.insert(
                LiftEntity(
                    categoryId = categoryId,
                    name = clean,
                    unit = unit,
                    sortOrder = liftDao.maxSortOrder(categoryId) + 1,
                ),
            )
        }

    override suspend fun updateLift(
        liftId: Long,
        name: String,
        categoryId: Long,
        unit: WeightUnit,
        convertWeights: Boolean,
    ) = db.withTransaction {
        val current = liftDao.getById(liftId) ?: throw DomainException("Lift no longer exists")
        val clean = requireName(name, "Lift name")
        val duplicate = liftDao.findByName(clean)
        if (duplicate != null && duplicate.id != liftId) {
            throw DomainException("A lift named “$clean” already exists")
        }
        categoryDao.getById(categoryId) ?: throw DomainException("Choose a category")

        val sortOrder = if (categoryId != current.categoryId) {
            liftDao.maxSortOrder(categoryId) + 1 // moved: append to the end of the new category
        } else {
            current.sortOrder
        }
        if (unit != current.unit && convertWeights) {
            sessionDao.scaleWeightsForLift(liftId, current.unit.factorTo(unit))
        }
        liftDao.update(current.copy(name = clean, categoryId = categoryId, unit = unit, sortOrder = sortOrder))
    }

    override suspend fun deleteLift(liftId: Long) = liftDao.delete(liftId)

    override suspend fun moveLift(liftId: Long, delta: Int) = db.withTransaction {
        val lift = liftDao.getById(liftId) ?: return@withTransaction
        val reordered = liftDao.getForCategory(lift.categoryId).moved({ it.id == liftId }, delta)
            ?: return@withTransaction
        reordered.forEachIndexed { index, l ->
            if (l.sortOrder != index) liftDao.updateSortOrder(l.id, index)
        }
    }

    // --------------------------------------------------------------- sessions

    override suspend fun saveSession(draft: SessionDraft, replaceExisting: Boolean): Long =
        db.withTransaction {
            InputValidator.requireValidSets(draft.sets)
            liftDao.getById(draft.liftId) ?: throw DomainException("Lift no longer exists")
            val notes = draft.notes?.trim()?.take(InputValidator.MAX_NOTES_LENGTH)?.ifBlank { null }

            val conflictId = sessionDao.findIdByDate(draft.liftId, draft.date)
            if (conflictId != null && conflictId != draft.sessionId) {
                if (!replaceExisting) throw SessionConflictException(conflictId)
                sessionDao.deleteSession(conflictId) // cascades its sets
            }

            val entity = WorkoutSessionEntity(
                id = draft.sessionId ?: 0,
                liftId = draft.liftId,
                date = draft.date,
                notes = notes,
            )
            val sessionId = if (draft.sessionId == null) {
                sessionDao.insertSession(entity)
            } else if (sessionDao.updateSession(entity) == 0) {
                // Edited session was deleted elsewhere in the meantime: save it as new.
                sessionDao.insertSession(entity.copy(id = 0))
            } else {
                draft.sessionId
            }

            sessionDao.deleteSetsFor(sessionId)
            sessionDao.insertSets(
                draft.sets.mapIndexed { index, set ->
                    LiftSetEntity(
                        sessionId = sessionId,
                        setNumber = index + 1, // contiguous 1..n
                        weight = set.weight,
                        reps = set.reps,
                    )
                },
            )
            sessionId
        }

    override suspend fun deleteSession(sessionId: Long): Session? = db.withTransaction {
        val existing = sessionDao.getWithSets(sessionId) ?: return@withTransaction null
        sessionDao.deleteSession(sessionId)
        existing.session.toDomain(existing.sets)
    }

    // -------------------------------------------------------- data management

    override suspend fun seedIfFirstLaunch() {
        if (prefs.hasSeeded) return
        if (categoryDao.count() == 0) insertStarterData()
        prefs.hasSeeded = true
    }

    override suspend fun loadStarterData() = insertStarterData()

    private suspend fun insertStarterData() = db.withTransaction {
        for (seed in SeedData.categories) {
            val categoryId = categoryDao.findByName(seed.name)?.id
                ?: categoryDao.insert(CategoryEntity(name = seed.name, sortOrder = categoryDao.maxSortOrder() + 1))
            for (liftName in seed.lifts) {
                if (liftDao.findByName(liftName) == null) {
                    liftDao.insert(
                        LiftEntity(
                            categoryId = categoryId,
                            name = liftName,
                            unit = WeightUnit.LB,
                            sortOrder = liftDao.maxSortOrder(categoryId) + 1,
                        ),
                    )
                }
            }
        }
    }

    override suspend fun clearAllData() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        prefs.hasSeeded = true // stay blank; user can re-add starter lifts from the menu
    }

    // ---------------------------------------------------------------- helpers

    private fun requireName(raw: String, what: String): String =
        when (val result = InputValidator.validateName(raw, what)) {
            is NameValidation.Valid -> result.name
            is NameValidation.Invalid -> throw DomainException(result.message)
        }

    /** Returns a copy with the matching element moved by [delta], or null if nothing changes. */
    private fun <T> List<T>.moved(predicate: (T) -> Boolean, delta: Int): List<T>? {
        val from = indexOfFirst(predicate)
        if (from < 0) return null
        val to = (from + delta).coerceIn(0, lastIndex)
        if (to == from) return null
        return toMutableList().apply { add(to, removeAt(from)) }
    }

    private companion object {
        /** SQLite's default bound-parameter limit is 999 on older Android versions. */
        const val MAX_SQL_ARGS = 900
    }
}

// ------------------------------------------------------------------- mappers

internal fun CategoryEntity.toDomain() = Category(id = id, name = name, sortOrder = sortOrder)

internal fun LiftEntity.toDomain() =
    Lift(id = id, categoryId = categoryId, name = name, unit = unit, sortOrder = sortOrder)

internal fun LiftSetEntity.toDomain() =
    com.lifttracker.domain.model.SetEntry(setNumber = setNumber, weight = weight, reps = reps)

internal fun WorkoutSessionEntity.toDomain(sets: List<LiftSetEntity>) = Session(
    id = id,
    liftId = liftId,
    date = date,
    notes = notes,
    sets = sets.sortedBy { it.setNumber }.map { it.toDomain() },
)

internal fun SessionAggregate.toStats() = com.lifttracker.domain.model.SessionStats(
    sessionId = sessionId,
    date = date,
    volume = volume,
    bestE1rm = bestE1rm,
    totalReps = totalReps,
    setCount = setCount,
)
