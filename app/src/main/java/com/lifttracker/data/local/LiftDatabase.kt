package com.lifttracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.lifttracker.data.local.dao.CategoryDao
import com.lifttracker.data.local.dao.LiftDao
import com.lifttracker.data.local.dao.SessionDao
import com.lifttracker.data.local.entity.CategoryEntity
import com.lifttracker.data.local.entity.LiftEntity
import com.lifttracker.data.local.entity.LiftSetEntity
import com.lifttracker.data.local.entity.WorkoutSessionEntity

@Database(
    entities = [
        CategoryEntity::class,
        LiftEntity::class,
        WorkoutSessionEntity::class,
        LiftSetEntity::class,
    ],
    version = LiftDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LiftDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun liftDao(): LiftDao
    abstract fun sessionDao(): SessionDao

    companion object {
        const val VERSION = 1
        const val NAME = "lift_tracker.db"

        fun build(context: Context): LiftDatabase =
            Room.databaseBuilder(context.applicationContext, LiftDatabase::class.java, NAME)
                .addMigrations(*Migrations.ALL)
                // Never silently wipe user data on upgrade; only on a downgrade (dev builds).
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
