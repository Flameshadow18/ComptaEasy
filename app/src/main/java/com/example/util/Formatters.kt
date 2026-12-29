package com.example.util

import java.text.NumberFormat
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {
    private val frenchLocale = Locale.FRANCE

    private val currencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(frenchLocale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

    private val currencyIntFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(frenchLocale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }

    private val plainDecimalFormat: NumberFormat
        get() = NumberFormat.getNumberInstance(frenchLocale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }

    fun formatEuro(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        return currencyFormat.format(safe)
    }

    fun formatEuroCompact(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        return currencyIntFormat.format(safe)
    }

    fun formatSignedEuro(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        return when {
            safe > 0.0 -> "+${currencyFormat.format(safe)}"
            safe < 0.0 -> currencyFormat.format(safe)
            else -> currencyFormat.format(0.0)
        }
    }

    fun formatPlainDecimal(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        return plainDecimalFormat.format(safe)
    }

    fun formatEuroDot(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        return String.format(Locale.US, "%.2f", safe)
    }

    fun formatQty(qty: Double): String {
        return if (qty == qty.roundToLong().toDouble()) {
            qty.roundToLong().toString()
        } else {
            String.format(frenchLocale, "%.2f", qty)
        }
    }

    fun formatVatRate(rate: Double): String {
        return if (rate == rate.toInt().toDouble()) {
            "${rate.toInt()} %"
        } else {
            String.format(frenchLocale, "%.1f %%", rate)
        }
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy", frenchLocale).format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yy", frenchLocale).format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy à HH:mm", frenchLocale).format(Date(millis))
    }

    fun formatFecDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(millis))
    }

    fun formatYearMonth(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("yyyyMM", Locale.US).format(Date(millis))
    }

    fun formatIsoDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun formatFileTimestamp(millis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd_HH'h'mm", Locale.US).format(Date(millis))
    }

    fun formatMonthLabel(month1Based: Int): String {
        val labels = listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Août", "Sep", "Oct", "Nov", "Déc")
        return labels.getOrElse(month1Based - 1) { "" }
    }

    fun formatMonthFullLabel(month1Based: Int): String {
        val labels = listOf(
            "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
            "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
        )
        return labels.getOrElse(month1Based - 1) { "" }
    }

    fun parseFrenchDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()

        // dd/MM/yyyy, dd-MM-yyyy, dd.MM.yyyy, dd/MM/yy
        val frRegex = Regex("^(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{2,4})$")
        frRegex.matchEntire(s)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            var y = m.groupValues[3].toIntOrNull() ?: return null
            if (y < 100) y += 2000
            return buildValidDateMillis(y, mo, d)
        }

        // yyyy-MM-dd, yyyy/MM/dd
        val isoRegex = Regex("^(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})(?:[T ].*)?$")
        isoRegex.matchEntire(s)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            return buildValidDateMillis(y, mo, d)
        }

        // yyyyMMdd
        val compactRegex = Regex("^(\\d{4})(\\d{2})(\\d{2})$")
        compactRegex.matchEntire(s)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            return buildValidDateMillis(y, mo, d)
        }

        return null
    }

    private fun buildValidDateMillis(year: Int, month1Based: Int, day: Int): Long? {
        if (year !in 1900..2200 || month1Based !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(frenchLocale).apply {
            isLenient = false
            clear()
            set(year, month1Based - 1, day, 12, 0, 0)
        }
        return try {
            val t = cal.timeInMillis
            if (cal.get(Calendar.YEAR) == year &&
                cal.get(Calendar.MONTH) == month1Based - 1 &&
                cal.get(Calendar.DAY_OF_MONTH) == day
            ) t else null
        } catch (_: Exception) {
            null
        }
    }

    fun parseUniversalNumber(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        var s = raw.trim()
            .replace("€", "")
            .replace("$", "")
            .replace("EUR", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace(" ", "")
            .trim()
        if (s.isEmpty()) return 0.0
        s = when {
            s.contains(',') && s.contains('.') -> {
                if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                    s.replace(".", "").replace(",", ".")
                } else {
                    s.replace(",", "")
                }
            }
            s.contains(',') -> s.replace(",", ".")
            else -> s
        }
        return s.toDoubleOrNull() ?: 0.0
    }

    fun parseDoubleInput(input: String): Double {
        return parseUniversalNumber(input)
    }

    fun normalizeAscii(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val nfd = Normalizer.normalize(raw, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun addDaysMillis(baseMillis: Long, days: Int): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, days)
        }
        return cal.timeInMillis
    }

    fun addMonthsMillis(baseMillis: Long, months: Int): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            timeInMillis = baseMillis
            val origDay = get(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, months)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, minOf(origDay, maxDay))
        }
        return cal.timeInMillis
    }

    fun endOfMonthMillis(year: Int, month1Based: Int): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfYearMillis(year: Int): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            clear()
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfYearMillis(year: Int): Long {
        val cal = Calendar.getInstance(frenchLocale).apply {
            clear()
            set(year, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun monthIndexOf(millis: Long): Int {
        val cal = Calendar.getInstance(frenchLocale).apply { timeInMillis = millis }
        return cal.get(Calendar.MONTH) // 0..11
    }

    fun daysDelayFrom(dueDateMillis: Long, referenceMillis: Long = startOfTodayMillis()): Int {
        val due = startOfDayMillis(dueDateMillis)
        val ref = startOfDayMillis(referenceMillis)
        return ((ref - due) / 86_400_000L).toInt()
    }

    fun currentYear(): Int = Calendar.getInstance(frenchLocale).get(Calendar.YEAR)

    fun currentMonth1Based(): Int = Calendar.getInstance(frenchLocale).get(Calendar.MONTH) + 1

    fun sanitizeFileName(raw: String): String {
        val n = normalizeAscii(raw)
        return n.replace(Regex("[^a-z0-9]+"), "_").trim('_').take(50).ifEmpty { "document" }
    }
}

fun formatEuro(amount: Double) = Formatters.formatEuro(amount)
fun formatPlainDecimal(amount: Double) = Formatters.formatPlainDecimal(amount)
fun formatVatRate(rate: Double) = Formatters.formatVatRate(rate)
fun formatDate(millis: Long) = Formatters.formatDate(millis)
fun formatDateTime(millis: Long) = Formatters.formatDateTime(millis)
fun parseDoubleInput(input: String) = Formatters.parseDoubleInput(input)
fun startOfTodayMillis() = Formatters.startOfTodayMillis()
fun daysDelayFrom(dueDateMillis: Long, referenceMillis: Long = Formatters.startOfTodayMillis()) =
    Formatters.daysDelayFrom(dueDateMillis, referenceMillis)
