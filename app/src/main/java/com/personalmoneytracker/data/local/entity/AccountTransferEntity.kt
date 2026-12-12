package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "account_transfers",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["fromAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index(value = ["fromAccountId"]), Index(value = ["toAccountId"]), Index(value = ["dateMillis"])]
)
data class AccountTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountPaise: Long,
    val dateMillis: Long,
    val description: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val voidedAt: Long? = null
)
