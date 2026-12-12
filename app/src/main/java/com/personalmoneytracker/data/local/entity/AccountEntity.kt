package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalmoneytracker.domain.model.Account

@Entity(tableName = "accounts", indices = [Index(value = ["name"], unique = true)])
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String = "OTHER",
    val openingBalancePaise: Long = 0L,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain() = Account(id, name, type, openingBalancePaise, isArchived, createdAt)
}
