package com.personalmoneytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalmoneytracker.data.local.entity.SettlementAuditEventEntity
import com.personalmoneytracker.data.local.entity.SettlementBatchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettlementDao {
    @Query("SELECT * FROM settlement_batches ORDER BY createdAt DESC")
    fun observeBatches(): Flow<List<SettlementBatchEntity>>

    @Query("SELECT * FROM settlement_batches ORDER BY createdAt DESC")
    suspend fun getBatches(): List<SettlementBatchEntity>

    @Query("SELECT * FROM settlement_audit_events ORDER BY happenedAt ASC")
    suspend fun getEvents(): List<SettlementAuditEventEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBatch(batch: SettlementBatchEntity): Long

    @Update
    suspend fun updateBatch(batch: SettlementBatchEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: SettlementAuditEventEntity)

    @Query("DELETE FROM settlement_audit_events")
    suspend fun deleteEvents()

    @Query("DELETE FROM settlement_batches")
    suspend fun deleteBatches()

    @Query("DELETE FROM transaction_revisions")
    suspend fun deleteRevisions()
}
