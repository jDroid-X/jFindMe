package com.jdroidx.jfindme.utils

// ============================================================================
// [Variables]          : clean: String, prev: String, stripped: Boolean
// [Constants]          : PREFIXES (GRP_, DEV_, HW_)
// [Dependencies]       : Kotlin Stdlib
// [Integration Points] : DatabaseHelper, FirebaseComm, DeviceRepository, RosterEngine
// ============================================================================

/**
 * 🆔 IdSanitizer — Master Hardware & Agent Identifier Sanitization Engine
 * Decoupled OOPS MVC Model utility eliminating circular dependencies between
 * DatabaseHelper and Remote Firebase layers.
 */
object IdSanitizer {

    private val PREFIXES = arrayOf("GRP_", "DEV_", "HW_")

    @JvmStatic
    fun sanitizeAgentId(id: String?): String {
        if (id.isNullOrBlank()) return ""
        var clean = id.trim().uppercase()
        if (clean.startsWith("UNKNOWN")) return ""

        var stripped = true
        while (stripped) {
            val prev = clean
            for (p in PREFIXES) {
                if (clean.startsWith(p)) {
                    clean = clean.removePrefix(p)
                }
            }
            stripped = (clean != prev)
        }

        clean = clean.filter { it.isLetterOrDigit() }
        if (clean.startsWith("UNKNOWN")) return ""

        // Silicon derivation compression: If raw silicon serial > 8 characters, compress first 4 + last 4
        if (clean.length > 8) {
            clean = clean.take(4) + clean.takeLast(4)
        }
        // SSOT Invariant: Only return valid 8-character hardware keys. Never pad with artificial zeroes into phantom nodes.
        return if (clean.length == 8) clean else ""
    }

    @JvmStatic
    fun isAgentIdValid(id: String): Boolean {
        if (id.isEmpty()) return false
        val clean = if (id.startsWith("HW_", ignoreCase = true)) id.substring(3).trim().uppercase() else id.trim().uppercase()
        if (clean.length == 8 && clean.matches(Regex("^[A-Z0-9]+$"))) return true
        if (id.length in 20..40 && id.matches(Regex("^[a-zA-Z0-9_-]+$"))) return true
        return clean.length in 6..12 && clean.matches(Regex("^[A-Z0-9_-]+$"))
    }

    @JvmStatic
    fun cleanPrefix(id: String?): String {
        return sanitizeAgentId(id)
    }
}
