package com.personalmoneytracker.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.settlement.FinancialCalculator

@Entity(tableName = "plans")
data class Plan(
    @PrimaryKey val id: String,
    val name: String,
    val goal: Boolean,
    val category: String,
    val target: Long,
    val saved: Long,
    val startDay: Long,
    val endDay: Long
) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && target > 0 && saved >= 0)
        require(startDay <= endDay && startDay >= 0 && endDay <= 2932896)
    }

    fun progress(self: Long, rows: List<LedgerTransaction>, zone: ZoneId = ZoneId.systemDefault()): Long {
        if (goal) return saved
        val start = LocalDate.ofEpochDay(startDay).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.ofEpochDay(endDay + 1).atStartOfDay(zone).toInstant().toEpochMilli()
        return FinancialCalculator.earnings(self, rows.filter {
            it.dateMillis in start until end && (category.isBlank() || category.equals(it.category?.trim(), true))
        }).spending
    }
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY endDay, name") fun observe(): Flow<List<Plan>>
    @Query("SELECT * FROM plans") suspend fun all(): List<Plan>
    @Upsert suspend fun save(plan: Plan)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun merge(plans: List<Plan>)
    @Delete suspend fun remove(plan: Plan)
    @Query("DELETE FROM plans") suspend fun clear()
}
