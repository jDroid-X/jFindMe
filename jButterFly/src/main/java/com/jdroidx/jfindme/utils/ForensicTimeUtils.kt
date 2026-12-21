package com.jdroidx.jfindme.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// [Variables]          : sdf: SimpleDateFormat, d: Date, s: String
// [Constants]          : PATTERNS, FORENSIC_DATE_FORMAT
// [Dependencies]       : java.text.SimpleDateFormat, java.util.Date, java.util.Locale
// [Integration Points] : DatabaseHelper, FirebaseComm, LocationEventTable, SystemLogger
// ============================================================================

/**
 * ⏱️ ForensicTimeUtils — High-Precision Monotonic & Microsecond Timestamp Engine
 * SSOT for forensic database timestamps without remote network coupling.
 */
object ForensicTimeUtils {

    private val PATTERNS = arrayOf(
        "yyyyMMddHHmmssSS",
        "yyyyMMddHHmmss",
        "yyyyMMdd",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss"
    )

    @JvmStatic
    @JvmOverloads
    fun getForensicTimestamp(input: Any? = System.currentTimeMillis()): String {
        if (input == null) return getForensicTimestamp(System.currentTimeMillis())
        if (input is Long) {
            val sdf = SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US)
            return sdf.format(Date(input))
        }
        if (input is Date) {
            val sdf = SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US)
            return sdf.format(input)
        }
        if (input is Number) {
            return getForensicTimestamp(input.toLong())
        }
        if (input is String) {
            val s = input.trim()
            if (s.length == 16 && s.matches(Regex("^\\d{16}$"))) return s
            if (s.matches(Regex("^\\d{13}$"))) {
                val num = s.toLongOrNull()
                if (num != null) return getForensicTimestamp(num)
            }
            if (s.matches(Regex("^\\d{10}$"))) {
                val num = s.toLongOrNull()
                if (num != null) return getForensicTimestamp(num * 1000L)
            }
            for (p in PATTERNS) {
                try {
                    val sdf = SimpleDateFormat(p, Locale.US)
                    val d = sdf.parse(if (s.length > p.length) s.substring(0, p.length) else s)
                    if (d != null) return getForensicTimestamp(d.time)
                } catch (_: Exception) {}
            }
        }
        return SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US).format(Date())
    }

    @JvmStatic
    fun parseForensicTimestampToMillis(ts: String?): Long {
        if (ts.isNullOrBlank()) return 0L
        return try {
            val sdf = SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US)
            sdf.parse(ts)?.time ?: 0L
        } catch (_: Exception) {
            ts.toLongOrNull() ?: 0L
        }
    }

    @JvmStatic
    fun safeLong(v: Any?): Long? {
        if (v == null) return null
        return when (v) {
            is Number -> {
                val num = v.toLong()
                // 16-digit forensic timestamp numeric value (yyyyMMddHHmmssSS) -> convert to epoch ms
                if (num in 1_000_000_000_000_000L..9_999_999_999_999_999L) {
                    val parsed = parseForensicTimestampToMillis(num.toString())
                    if (parsed > 0L) parsed else num
                } else {
                    num
                }
            }
            is String -> {
                val s = v.trim()
                if (s.isEmpty()) return null
                // Check 16-digit forensic string FIRST so toLongOrNull() does not treat it as year 644,087 AD
                if (s.length == 16 && s.all { it.isDigit() }) {
                    val parsed = parseForensicTimestampToMillis(s)
                    if (parsed > 0L) return parsed
                }
                s.toLongOrNull() ?: parseForensicTimestampToMillis(s).takeIf { it > 0L }
            }
            else -> null
        }
    }
}
