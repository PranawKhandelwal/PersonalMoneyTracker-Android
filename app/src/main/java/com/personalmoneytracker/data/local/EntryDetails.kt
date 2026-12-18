package com.personalmoneytracker.data.local

import androidx.room.*
import com.personalmoneytracker.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "entry_details", foreignKeys = [ForeignKey(entity = TransactionEntity::class,
    parentColumns = ["id"], childColumns = ["entryId"], onDelete = ForeignKey.CASCADE)])
data class EntryDetails(@PrimaryKey val entryId: Long, val title: String?, val receipt: String?)

data class EntryLabel(val entryId: Long, val title: String?, val attached: Boolean)

@Dao
interface EntryDetailsDao {
    @Query("SELECT entryId,title,receipt IS NOT NULL AS attached FROM entry_details")
    fun labels(): Flow<List<EntryLabel>>
    @Query("SELECT entryId,title,receipt IS NOT NULL AS attached FROM entry_details")
    suspend fun titles(): List<EntryLabel>
    @Query("SELECT * FROM entry_details WHERE entryId=:id")
    suspend fun find(id: Long): EntryDetails?
    @Query("SELECT * FROM entry_details WHERE entryId=:id")
    fun observe(id: Long): Flow<EntryDetails?>
    @Query("SELECT * FROM entry_details")
    suspend fun all(): List<EntryDetails>
    @Upsert suspend fun save(details: EntryDetails)
}
