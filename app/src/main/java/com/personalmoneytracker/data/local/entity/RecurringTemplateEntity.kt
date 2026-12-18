package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recurring_templates",
    foreignKeys = [
        ForeignKey(entity = PersonEntity::class, parentColumns = ["id"], childColumns = ["fromPersonId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = PersonEntity::class, parentColumns = ["id"], childColumns = ["toPersonId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index(value = ["fromPersonId"]), Index(value = ["toPersonId"]), Index(value = ["nextDueAt"])]
)
data class RecurringTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String? = null,
    val category: String? = null,
    val paymentMethod: String? = null,
    val frequency: String,
    @androidx.room.ColumnInfo(defaultValue = "'TRANSFER'") val transactionType: String = "TRANSFER",
    val intervalCount: Int = 1,
    val startAt: Long,
    val endAt: Long? = null,
    val nextDueAt: Long,
    val reminderMillis: Long? = null,
    val accountId: Long? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
