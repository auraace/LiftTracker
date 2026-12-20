package com.lifttracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lifttracker.domain.model.WeightUnit
import java.time.LocalDate

/**
 * A user-orderable group of lifts (e.g. "Push", "Legs").
 * Names are unique, case-insensitively (NOCASE collation on the unique index).
 */
@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val sortOrder: Int,
)

/** A single exercise. All weights logged for it are stored in [unit]. */
@Entity(
    tableName = "lifts",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("categoryId")],
)
data class LiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val unit: WeightUnit,
    val sortOrder: Int,
)

/**
 * One workout of one lift on one calendar day.
 * The unique (liftId, date) index enforces "one session per lift per day";
 * the repository turns a collision into an explicit replace/edit choice.
 * [date] is stored as ISO-8601 text (yyyy-MM-dd), which sorts correctly as a string.
 */
@Entity(
    tableName = "workout_sessions",
    foreignKeys = [
        ForeignKey(
            entity = LiftEntity::class,
            parentColumns = ["id"],
            childColumns = ["liftId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["liftId", "date"], unique = true)],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val liftId: Long,
    val date: LocalDate,
    val notes: String? = null,
)

/** One set within a session. [setNumber] is 1..3 and contiguous (no gaps). */
@Entity(
    tableName = "lift_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId", "setNumber"], unique = true)],
)
data class LiftSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
)
