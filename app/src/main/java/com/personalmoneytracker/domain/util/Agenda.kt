package com.personalmoneytracker.domain.util

import com.personalmoneytracker.domain.model.*
import java.time.*

fun RecurringTransactionTemplate.occurrences(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
    if (!isActive) return emptyList()
    val first = Instant.ofEpochMilli(nextDueAt).atZone(zone)
    val anchor = Instant.ofEpochMilli(startAt).atZone(zone)
    val stop = endAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val lower = maxOf(first.toLocalDate(), month.atDay(1))
    val upper = minOf(stop ?: month.atEndOfMonth(), month.atEndOfMonth())
    if (lower > upper) return emptyList()
    val interval = when (frequency) {
        RecurringFrequency.DAILY -> 1
        RecurringFrequency.WEEKLY -> 7
        RecurringFrequency.CUSTOM -> intervalCount.coerceAtLeast(1)
        else -> 0
    }
    if (interval == 0) {
        if (frequency == RecurringFrequency.YEARLY && first.month != month.month) return emptyList()
        val day = if (month == YearMonth.from(first)) first.toLocalDate()
            else month.atDay(minOf(anchor.dayOfMonth, month.lengthOfMonth()))
        return listOf(day).filter { it in lower..upper }
    }
    return (lower.dayOfMonth..upper.dayOfMonth).map { month.atDay(it) }.filter {
        (it.toEpochDay() - first.toLocalDate().toEpochDay()) % interval == 0L
    }
}
