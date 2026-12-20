package com.lifttracker.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.data.local.LiftDatabase
import com.lifttracker.data.local.Migrations
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Template for migration tests. With only schema v1 this verifies the exported schema
 * opens cleanly. When you add MIGRATION_1_2, extend it like:
 *
 * ```
 * helper.createDatabase(TEST_DB, 1).apply {
 *     execSQL("INSERT INTO categories (id, name, sortOrder) VALUES (1, 'Push', 0)")
 *     close()
 * }
 * helper.runMigrationsAndValidate(TEST_DB, 2, true, *Migrations.ALL)
 * ```
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LiftDatabase::class.java,
    )

    @Test
    fun schemaV1Opens() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, LiftDatabase.VERSION, true, *Migrations.ALL).close()
    }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
