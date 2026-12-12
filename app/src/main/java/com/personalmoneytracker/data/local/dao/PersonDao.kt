package com.personalmoneytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalmoneytracker.data.local.entity.PersonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query("SELECT * FROM people ORDER BY isSelf DESC, isArchived ASC, isPinned DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY isSelf DESC, isArchived ASC, isPinned DESC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE isSelf = 1 LIMIT 1")
    suspend fun getSelf(): PersonEntity?

    @Query("SELECT * FROM people WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(person: PersonEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(people: List<PersonEntity>): List<Long>

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun delete(person: PersonEntity)

    @Query("DELETE FROM people WHERE isSelf = 0")
    suspend fun deleteAllNonSelf()

    @Query("DELETE FROM people")
    suspend fun deleteAll()
}
