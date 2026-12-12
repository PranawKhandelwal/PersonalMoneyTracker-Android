package com.personalmoneytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalmoneytracker.data.local.entity.AccountTransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountTransferDao {
    @Query("SELECT * FROM account_transfers ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<AccountTransferEntity>>

    @Query("SELECT * FROM account_transfers ORDER BY dateMillis DESC, createdAt DESC")
    suspend fun getAll(): List<AccountTransferEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transfer: AccountTransferEntity): Long

    @Query("DELETE FROM account_transfers")
    suspend fun deleteAll()
}
