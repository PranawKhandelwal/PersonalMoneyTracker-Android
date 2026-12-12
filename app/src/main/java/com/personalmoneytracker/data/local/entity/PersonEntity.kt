package com.personalmoneytracker.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import com.personalmoneytracker.domain.model.Person

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val phone: String? = null,
    val notes: String? = null,
    val isSelf: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val nickname: String? = null,
    val email: String? = null,
    val address: String? = null,
    @ColumnInfo(defaultValue = "''") val tags: String = "",
    val relationship: String? = null,
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
) {
    fun toDomain(): Person = Person(
        id = id,
        name = name,
        phone = phone,
        notes = notes,
        isSelf = isSelf,
        createdAt = createdAt,
        nickname = nickname,
        email = email,
        address = address,
        tags = tags.split('|').filter { it.isNotBlank() },
        relationship = relationship,
        isPinned = isPinned,
        isArchived = isArchived
    )
}
