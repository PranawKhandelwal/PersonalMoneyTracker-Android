package com.personalmoneytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalmoneytracker.data.local.entity.RecurringTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTemplateDao {
    @Query("SELECT * FROM recurring_templates ORDER BY isActive DESC, nextDueAt ASC")
    fun observeAll(): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecurringTemplateEntity?

    @Query("SELECT * FROM recurring_templates ORDER BY isActive DESC, nextDueAt ASC")
    suspend fun getAll(): List<RecurringTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(template: RecurringTemplateEntity): Long

    @Update
    suspend fun update(template: RecurringTemplateEntity)

    @Query("DELETE FROM recurring_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_templates")
    suspend fun deleteAll()
}
