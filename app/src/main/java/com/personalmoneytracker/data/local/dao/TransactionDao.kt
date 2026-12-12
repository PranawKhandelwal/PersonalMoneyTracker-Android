package com.personalmoneytracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalmoneytracker.data.local.entity.TransactionEntity
import com.personalmoneytracker.data.local.entity.TransactionRevisionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, createdAt DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE voidedAt IS NULL AND (fromPersonId = :personId OR toPersonId = :personId)")
    suspend fun countForPerson(personId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("UPDATE transactions SET voidedAt = :atMillis, updatedAt = :atMillis WHERE id = :id AND voidedAt IS NULL")
    suspend fun voidById(id: Long, atMillis: Long): Int

    @Query("UPDATE transactions SET voidedAt = NULL, updatedAt = :atMillis WHERE id = :id")
    suspend fun restoreById(id: Long, atMillis: Long): Int

    @Query("UPDATE transactions SET voidedAt = :atMillis, updatedAt = :atMillis WHERE settlementBatchId = :batchId AND voidedAt IS NULL")
    suspend fun voidSettlementBatch(batchId: Long, atMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRevision(revision: TransactionRevisionEntity)

    @Query("SELECT * FROM transaction_revisions WHERE transactionId = :transactionId ORDER BY changedAt DESC")
    suspend fun getRevisions(transactionId: Long): List<TransactionRevisionEntity>

    @Query("SELECT * FROM transaction_revisions ORDER BY changedAt ASC")
    suspend fun getAllRevisions(): List<TransactionRevisionEntity>

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("DELETE FROM transaction_revisions")
    suspend fun deleteAllRevisions()
}
