package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "transaction_revisions", indices = [Index(value = ["transactionId"]), Index(value = ["changedAt"])])
data class TransactionRevisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionId: Long,
    val action: String,
    val changedAt: Long,
    val beforeJson: String?,
    val afterJson: String?
)
