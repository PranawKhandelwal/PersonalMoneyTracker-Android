package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.*
import com.personalmoneytracker.data.local.Plan
import java.time.*

data class Outstanding(val entry: LedgerTransaction, val remaining: Long)
data class AlertCounts(val payments: Int, val schedules: Int, val budgets: Int)

object Obligations {
    // Keep original records immutable. Replaying in date order also handles edits and voids.
    fun open(self: Long, rows: List<LedgerTransaction>, now: Long): List<Outstanding> {
        val balances = mutableMapOf<Long, ArrayDeque<Outstanding>>()
        val ordered = FinancialCalculator.debtEntries(rows).filter {
            it.dateMillis <= now && (it.fromPersonId == self || it.toPersonId == self)
        }.sortedWith(compareBy({ it.dateMillis }, { it.createdAt }, { it.id }))
        for (row in ordered) {
            val other = if (row.fromPersonId == self) row.toPersonId else row.fromPersonId
            val queue = balances.getOrPut(other) { ArrayDeque() }
            var amount = row.amountPaise
            while (amount > 0 && queue.isNotEmpty() && queue.first().entry.fromPersonId != row.fromPersonId) {
                val oldest = queue.removeFirst()
                val applied = minOf(oldest.remaining, amount)
                if (oldest.remaining > applied) queue.addFirst(oldest.copy(remaining = oldest.remaining - applied))
                amount -= applied
            }
            if (amount > 0) queue.addLast(Outstanding(row, amount))
        }
        return balances.values.flatten()
    }

    fun alerts(self: Long, rows: List<LedgerTransaction>, schedules: List<RecurringTransactionTemplate>,
        plans: List<Plan>, now: Long, lead: Int, zone: ZoneId = ZoneId.systemDefault()): AlertCounts {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val cutoff = today.plusDays(lead.toLong()+1).atStartOfDay(zone).toInstant().toEpochMilli()
        val pending = open(self, rows, now).count { (it.entry.reminderMillis ?: Long.MAX_VALUE) < cutoff }
        val upcoming = schedules.count { it.isActive && it.nextDueAt < cutoff && (it.endAt == null || it.nextDueAt <= it.endAt) }
        val posted = rows.filter { it.dateMillis <= now }
        val budgets = plans.count { !it.goal && today.toEpochDay() in it.startDay..it.endDay &&
            it.progress(self, posted, zone).toBigDecimal() >= it.target.toBigDecimal() * "0.8".toBigDecimal() }
        return AlertCounts(pending, upcoming, budgets)
    }
}
