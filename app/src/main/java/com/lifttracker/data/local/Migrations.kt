package com.lifttracker.data.local

import androidx.room.migration.Migration

/**
 * Migration registry.
 *
 * How to change the schema safely:
 * 1. Edit the entity, bump [LiftDatabase.VERSION] (e.g. to 2).
 * 2. Build once: Room exports app/schemas/com.lifttracker.data.local.LiftDatabase/2.json.
 * 3. Add a Migration below and list it in [ALL]. Example:
 *
 * ```
 * val MIGRATION_1_2 = object : Migration(1, 2) {
 *     override fun migrate(db: SupportSQLiteDatabase) {
 *         db.execSQL("ALTER TABLE workout_sessions ADD COLUMN bodyweight REAL")
 *     }
 * }
 * ```
 * (import androidx.sqlite.db.SupportSQLiteDatabase)
 *
 * 4. Add a MigrationTestHelper test (see androidTest/MigrationTest.kt).
 *
 * Room 2.6 also supports @AutoMigration for simple additive changes:
 * `@Database(..., autoMigrations = [AutoMigration(from = 1, to = 2)])`.
 */
object Migrations {
    val ALL: Array<Migration> = arrayOf(
        // MIGRATION_1_2,
    )
}
