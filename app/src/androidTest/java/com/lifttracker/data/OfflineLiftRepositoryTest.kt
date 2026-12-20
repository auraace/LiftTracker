package com.lifttracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifttracker.data.local.LiftDatabase
import com.lifttracker.data.prefs.AppPreferences
import com.lifttracker.data.repository.OfflineLiftRepository
import com.lifttracker.domain.DomainException
import com.lifttracker.domain.SessionConflictException
import com.lifttracker.domain.model.SessionDraft
import com.lifttracker.domain.model.SetEntry
import com.lifttracker.domain.model.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class OfflineLiftRepositoryTest {

    private lateinit var db: LiftDatabase
    private lateinit var repo: OfflineLiftRepository
    private val day = LocalDate.of(2026, 12, 1)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LiftDatabase::class.java).build()
        repo = OfflineLiftRepository(db, AppPreferences(context))
    }

    @After
    fun tearDown() = db.close()

    private fun sets(vararg p: Pair<Double, Int>) = p.mapIndexed { i, (w, r) -> SetEntry(i + 1, w, r) }

    private suspend fun newLift(): Long {
        val cat = repo.addCategory("Push")
        return repo.addLift("Bench Press", cat, WeightUnit.LB)
    }

    @Test
    fun homeShowsBestAndRecentSummaries() = runTest {
        val lift = newLift()
        repo.saveSession(SessionDraft(lift, null, day.minusDays(7), null, sets(225.0 to 5, 225.0 to 5, 205.0 to 6)))
        repo.saveSession(SessionDraft(lift, null, day, null, sets(185.0 to 5)))

        val summary = repo.observeHome().first().single().lifts.single()
        assertEquals(day.minusDays(7), summary.best?.date)
        assertEquals(3, summary.best?.sets?.size)
        assertEquals(day, summary.recent?.date)
        assertEquals(1, summary.recent?.sets?.size)
    }

    @Test
    fun sameDateConflictRequiresExplicitReplace() = runTest {
        val lift = newLift()
        repo.saveSession(SessionDraft(lift, null, day, null, sets(100.0 to 5)))
        try {
            repo.saveSession(SessionDraft(lift, null, day, null, sets(110.0 to 5)))
            fail("Expected conflict")
        } catch (expected: SessionConflictException) {
            // ok
        }
        repo.saveSession(SessionDraft(lift, null, day, null, sets(110.0 to 5)), replaceExisting = true)
        val sessions = repo.getSessions(lift)
        assertEquals(1, sessions.size)
        assertEquals(110.0, sessions.single().sets.single().weight, 0.0)
    }

    @Test
    fun editingReplacesSetsAndRenumbers() = runTest {
        val lift = newLift()
        val id = repo.saveSession(SessionDraft(lift, null, day, null, sets(100.0 to 5, 100.0 to 5, 100.0 to 5)))
        repo.saveSession(SessionDraft(lift, id, day, "  ", sets(120.0 to 3)))
        val s = repo.getSessions(lift).single()
        assertEquals(listOf(1), s.sets.map { it.setNumber })
        assertNull(s.notes) // blank notes stored as null
    }

    @Test
    fun deletingCategoryCascades() = runTest {
        val lift = newLift()
        repo.saveSession(SessionDraft(lift, null, day, null, sets(100.0 to 5)))
        val catId = repo.observeCategories().first().single().id
        repo.deleteCategory(catId)
        assertTrue(repo.getSessions(lift).isEmpty())
        assertTrue(repo.observeHome().first().isEmpty())
    }

    @Test
    fun duplicateNamesAreRejectedCaseInsensitively() = runTest {
        newLift()
        try {
            repo.addCategory("push")
            fail("Expected duplicate category error")
        } catch (expected: DomainException) { }
        val cat = repo.observeCategories().first().single().id
        try {
            repo.addLift("bench press", cat, WeightUnit.KG)
            fail("Expected duplicate lift error")
        } catch (expected: DomainException) { }
    }

    @Test
    fun unitConversionScalesWeights() = runTest {
        val lift = newLift()
        repo.saveSession(SessionDraft(lift, null, day, null, sets(225.0 to 5)))
        val cat = repo.observeCategories().first().single().id
        repo.updateLift(lift, "Bench Press", cat, WeightUnit.KG, convertWeights = true)
        assertEquals(102.06, repo.getSessions(lift).single().sets.single().weight, 0.001)
    }

    @Test
    fun moveCategoryReorders() = runTest {
        val a = repo.addCategory("A")
        val b = repo.addCategory("B")
        repo.moveCategory(b, -1)
        assertEquals(listOf(b, a), repo.observeCategories().first().map { it.id })
    }
}
