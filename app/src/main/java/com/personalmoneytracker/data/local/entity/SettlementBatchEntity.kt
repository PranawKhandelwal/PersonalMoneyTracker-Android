package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "settlement_batches")
data class SettlementBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAt: Long,
    val totalAmountPaise: Long,
    val transferCount: Int,
    val strategy: String = "MINIMUM_TRANSFERS",
    val reversedAt: Long? = null
)

@Entity(
    tableName = "settlement_audit_events",
    foreignKeys = [ForeignKey(entity = SettlementBatchEntity::class, parentColumns = ["id"], childColumns = ["batchId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["batchId"])]
)
data class SettlementAuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val batchId: Long,
    val eventType: String,
    val happenedAt: Long,
    val details: String
)
