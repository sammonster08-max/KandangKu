package id.kandangku.pro.domain

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Aturan bisnis murni (tanpa Android) sehingga bisa diuji. */
object Rules {
    private val ID = Locale("id", "ID")
    const val DEFAULT_CYCLE_DAYS = 21
    const val DEFAULT_GESTATION_DAYS = 283

    fun parseDate(s: String?): LocalDate? =
        if (s.isNullOrBlank()) null else runCatching { LocalDate.parse(s) }.getOrNull()

    fun addDays(date: String, days: Int): String = parseDate(date)?.plusDays(days.toLong())?.toString() ?: ""

    fun formatDate(s: String?, pattern: String): String =
        parseDate(s)?.format(DateTimeFormatter.ofPattern(pattern, ID)) ?: "-"

    fun rupiah(value: Long): String {
        val text = NumberFormat.getIntegerInstance(ID).format(value)
        return if (value < 0) "-Rp" + text.removePrefix("-") else "Rp$text"
    }

    /** Menerima "12,5" atau "12.5". */
    fun parseDecimal(s: String): Double? =
        s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Menerima "1500000" atau "1.500.000". Nilai negatif ditolak. */
    fun parseMoney(s: String): Long? {
        val t = s.trim()
        if (!t.matches(Regex("\\d+|\\d{1,3}(\\.\\d{3})+"))) return null
        return t.replace(".", "").toLongOrNull()
    }

    fun number(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value).trimEnd('0')

    fun csvCell(raw: String): String {
        val safe = if (raw.isNotEmpty() && raw[0] in "=+@\t\r") "'$raw" else raw
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    fun csv(rows: List<List<String>>): String =
        rows.joinToString("\r\n") { row -> row.joinToString(",") { csvCell(it) } }

    fun inRange(date: String, from: String, to: String): Boolean =
        (from.isBlank() || date >= from) && (to.isBlank() || date <= to)
}
