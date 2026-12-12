package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalmoneytracker.domain.model.LedgerTransaction

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromPersonId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["toPersonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["fromPersonId"]),
        Index(value = ["toPersonId"]),
        Index(value = ["dateMillis"]),
        Index(value = ["accountId"]),
        Index(value = ["settlementBatchId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String? = null,
    val category: String? = null,
    val dateMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'TRANSFER'") val transactionType: String = "TRANSFER",
    val notes: String? = null,
    val paymentMethod: String? = null,
    val reference: String? = null,
    @ColumnInfo(defaultValue = "''") val tags: String = "",
    val reminderMillis: Long? = null,
    val accountId: Long? = null,
    val voidedAt: Long? = null,
    val updatedAt: Long? = null,
    val settlementBatchId: Long? = null
) {
    fun toDomain(): LedgerTransaction = LedgerTransaction(
        id = id,
        fromPersonId = fromPersonId,
        toPersonId = toPersonId,
        amountPaise = amountPaise,
        description = description,
        category = category,
        dateMillis = dateMillis,
        createdAt = createdAt,
        transactionType = com.personalmoneytracker.domain.model.TransactionType.fromKey(transactionType),
        notes = notes,
        paymentMethod = paymentMethod,
        reference = reference,
        tags = tags.split('|').filter { it.isNotBlank() },
        reminderMillis = reminderMillis,
        accountId = accountId,
        voidedAt = voidedAt,
        updatedAt = updatedAt,
        settlementBatchId = settlementBatchId
    )
}
