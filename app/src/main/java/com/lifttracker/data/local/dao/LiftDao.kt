package com.lifttracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.lifttracker.data.local.entity.LiftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiftDao {
    @Query("SELECT * FROM lifts ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<LiftEntity>>

    @Query("SELECT * FROM lifts WHERE id = :id")
    fun observeById(id: Long): Flow<LiftEntity?>

    @Query("SELECT * FROM lifts WHERE id = :id")
    suspend fun getById(id: Long): LiftEntity?

    @Query("SELECT * FROM lifts WHERE categoryId = :categoryId ORDER BY sortOrder, id")
    suspend fun getForCategory(categoryId: Long): List<LiftEntity>

    @Query("SELECT * FROM lifts WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): LiftEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM lifts WHERE categoryId = :categoryId")
    suspend fun maxSortOrder(categoryId: Long): Int

    @Insert
    suspend fun insert(lift: LiftEntity): Long

    @Update
    suspend fun update(lift: LiftEntity)

    @Query("UPDATE lifts SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    /** Cascades to sessions → sets. */
    @Query("DELETE FROM lifts WHERE id = :id")
    suspend fun delete(id: Long)
}
