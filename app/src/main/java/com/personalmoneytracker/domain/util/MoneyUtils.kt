package com.personalmoneytracker.domain.util

import com.personalmoneytracker.domain.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object MoneyUtils {
    private val options = androidx.compose.runtime.mutableStateOf(com.personalmoneytracker.data.preferences.DisplayOptions())
    var display: com.personalmoneytracker.data.preferences.DisplayOptions
        get() = options.value
        set(value) { options.value = value }

    private val hundred = BigDecimal(100)

    /**
     * Parses a user-entered decimal string (e.g., "1000", "450.50") into exact minor units (paise).
     * Rejects negative values, zero, or inputs with more than 2 decimal places if invalid.
     */
    fun parseToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.UNNECESSARY)
            if (bd <= BigDecimal.ZERO) return null
            bd.multiply(hundred).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts minor units (paise) to a plain decimal string for edit fields (e.g., 10050 -> "100.50", 10000 -> "100").
     */
    fun paiseToPlainString(paise: Long): String {
        val absVal = kotlin.math.abs(paise)
        val major = absVal / 100
        val minor = absVal % 100
        val sign = if (paise < 0) "-" else ""
        return if (minor == 0L) {
            "$sign$major"
        } else {
            "$sign$major.${minor.toString().padStart(2, '0')}"
        }
    }

    /**
     * Formats exact minor units (paise) into currency string with Indian grouping (₹1,23,456) or standard grouping.
     */
    fun formatAmount(
        paise: Long,
        currency: CurrencyOption = CurrencyOption.INR,
        showPlusSign: Boolean = false
    ): String {
        val isNegative = paise < 0
        val absPaise = kotlin.math.abs(paise)
        val major = absPaise / 100
        val minor = absPaise % 100

        val formattedMajor = if (display.grouping == 1 || (display.grouping == 0 && currency.useIndianGrouping)) {
            formatIndianInteger(major)
        } else {
            val df = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
            df.format(major)
        }

        val amountText = if (minor == 0L && !display.decimals) {
            "${currency.symbol}$formattedMajor"
        } else {
            "${currency.symbol}$formattedMajor.${minor.toString().padStart(2, '0')}"
        }

        return when {
            isNegative -> "-$amountText"
            showPlusSign && absPaise > 0 -> "+$amountText"
            else -> amountText
        }
    }

    private fun formatIndianInteger(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val remaining = str.dropLast(3)
        val sb = StringBuilder()
        var i = remaining.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, remaining.substring(start, i))
            i -= 2
        }
        return "$sb,$lastThree"
    }
}

object DateUtils {
    private val displayFormats = listOf("dd MMM yyyy","dd/MM/yyyy","MM/dd/yyyy","yyyy-MM-dd").map {
        DateTimeFormatter.ofPattern(it, Locale.ENGLISH)
    }
    private val fileFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun formatDate(millis: Long): String = formatDate(millis, MoneyUtils.display.date)

    fun formatDate(millis: Long, style: Int): String {
        val localDate = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return localDate.format(displayFormats[style])
    }

    fun formatFileDate(millis: Long = System.currentTimeMillis()): String {
        val localDate = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return localDate.format(fileFormatter)
    }

    fun formatTime(millis: Long): String = Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

    fun startOfDayMillis(localDate: LocalDate): Long {
        return localDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun endOfDayMillis(localDate: LocalDate): Long {
        return localDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    }

    fun toLocalDate(millis: Long): LocalDate {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
}
