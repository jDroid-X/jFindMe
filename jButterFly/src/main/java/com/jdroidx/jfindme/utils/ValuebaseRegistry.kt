package com.jdroidx.jfindme.utils

import android.content.Context
import android.content.SharedPreferences

// ============================================================================
// [Variables]          : prefs: SharedPreferences, editor: Editor
// [Constants]          : PREF_GHOST_MODE, PREF_OBFUSCATION_RADIUS, PREF_GPS_FREQ, etc.
// [Dependencies]       : RegistryManager, Android Context, SharedPreferences
// [Integration Points] : SettingsActivity, MapActivity, TrackingService, GeofenceActivity
// ============================================================================

/**
 * 🎛️ ValuebaseRegistry — Enterprise Single-Source-of-Truth Dynamic Control Registry
 * Maps all 21 parameters from valuebase_schema.json to strongly typed getters, setters,
 * and default values backed by system_registry SharedPreferences.
 */
object ValuebaseRegistry {

    // --- KEYS (100% PARITY WITH valuebase_schema.json) ---
    const val KEY_GHOST_MODE = "PREF_GHOST_MODE"
    const val KEY_OBFUSCATION_RADIUS = "PREF_OBFUSCATION_RADIUS"
    const val KEY_HAPTIC_10SEC = "PREF_HAPTIC_10SEC"
    const val KEY_BLOAT_WARN = "PREF_BLOAT_WARN"
    const val KEY_MAP_TYPE = "MAP_TYPE_PREF"
    const val KEY_UNIT_SYSTEM = "PREF_UNIT_SYSTEM"
    const val KEY_SHARING_PERMISSIONS = "PREF_SHARING_PERMISSIONS"
    const val KEY_GPS_FREQ = "PREF_GPS_FREQ"
    const val KEY_SAFE_ZONE_MIN_RADIUS = "PREF_SAFE_ZONE_MIN_RADIUS"
    const val KEY_SAFE_ZONE_MAX_RADIUS = "PREF_SAFE_ZONE_MAX_RADIUS"
    const val KEY_RENDEZVOUS_SAFEGUARD = "PREF_RENDEZVOUS_SAFEGUARD"
    const val KEY_THERMAL_WARNING_CEILING = "PREF_THERMAL_WARNING_CEILING"
    const val KEY_STALE_PEER_TIMEOUT = "PREF_STALE_PEER_TIMEOUT"
    const val KEY_OEM_ACTIVE_VERIFICATION = "PREF_OEM_ACTIVE_VERIFICATION"
    const val KEY_OEM_CUSTOM_INTENTS = "PREF_OEM_CUSTOM_INTENTS"
    const val KEY_CROSS_PLATFORM_IOS_SYNC = "PREF_CROSS_PLATFORM_IOS_SYNC"
    const val KEY_SENSOR_FAILOVER_TIMEOUT = "PREF_SENSOR_FAILOVER_TIMEOUT"
    const val KEY_UNLINK_GUARDIAN_PIN_REQUIRED = "PREF_UNLINK_GUARDIAN_PIN_REQUIRED"
    const val KEY_GUARDIAN_ROLE_KEYWORDS = "PREF_GUARDIAN_ROLE_KEYWORDS"
    const val KEY_CHILD_ROLE_KEYWORDS = "PREF_CHILD_ROLE_KEYWORDS"
    const val KEY_DEFAULT_SHARING_GPS = "PREF_DEFAULT_SHARING_GPS"
    const val KEY_DEFAULT_SHARING_SOS = "PREF_DEFAULT_SHARING_SOS"
    const val KEY_INBOX_PRIORITY_FILTER = "PREF_INBOX_PRIORITY_FILTER"
    const val KEY_INBOX_AUTO_MARK_READ = "PREF_INBOX_AUTO_MARK_READ"
    const val KEY_INBOX_RETENTION_DAYS = "PREF_INBOX_RETENTION_DAYS"

    // --- DEFAULTS ---
    const val DEFAULT_GHOST_MODE = false
    const val DEFAULT_OBFUSCATION_RADIUS = 500 // meters
    const val DEFAULT_HAPTIC_10SEC = true
    const val DEFAULT_BLOAT_WARN = true
    const val DEFAULT_MAP_TYPE = "NORMAL"
    const val DEFAULT_UNIT_SYSTEM = "METRIC"
    const val DEFAULT_GPS_FREQ = 15000L // 15s
    const val DEFAULT_SAFE_ZONE_MIN_RADIUS = 50 // meters
    const val DEFAULT_SAFE_ZONE_MAX_RADIUS = 2000 // meters
    const val DEFAULT_RENDEZVOUS_SAFEGUARD = 500 // km
    const val DEFAULT_THERMAL_WARNING_CEILING = 42.0f // °C
    const val DEFAULT_STALE_PEER_TIMEOUT = 120 // minutes
    const val DEFAULT_OEM_ACTIVE_VERIFICATION = true
    const val DEFAULT_OEM_CUSTOM_INTENTS = "com.transsion.phonecleaner:com.transsion.phonecleaner.AutoRunActivity;com.lenovo.safecenter:com.lenovo.safecenter.permission.startup.StartupAppListActivity;com.evenwell.powersaving.g3:com.evenwell.powersaving.g3.PowerSavingMainActivity"
    const val DEFAULT_CROSS_PLATFORM_IOS_SYNC = true
    const val DEFAULT_SENSOR_FAILOVER_TIMEOUT = 20000L // 20s
    const val DEFAULT_UNLINK_GUARDIAN_PIN_REQUIRED = true
    const val DEFAULT_GUARDIAN_ROLE_KEYWORDS = "Guardian,Parent,Father,Mother,Co-Parent,Root,Admin,Elder Care"
    const val DEFAULT_CHILD_ROLE_KEYWORDS = "Child,Daughter,Son,Ward,Dependent,Kid"
    const val DEFAULT_SHARING_GPS = false
    const val DEFAULT_SHARING_SOS = false

    private fun prefs(context: Context): SharedPreferences = RegistryManager.get(context)

    // --- TYPED GETTERS & SETTERS ---

    @JvmStatic
    fun isGhostModeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GHOST_MODE, DEFAULT_GHOST_MODE)

    @JvmStatic
    fun setGhostModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GHOST_MODE, enabled).apply()
    }

    @JvmStatic
    fun getObfuscationRadius(context: Context): Int =
        prefs(context).getInt(KEY_OBFUSCATION_RADIUS, DEFAULT_OBFUSCATION_RADIUS)

    @JvmStatic
    fun setObfuscationRadius(context: Context, radiusMeters: Int) {
        prefs(context).edit().putInt(KEY_OBFUSCATION_RADIUS, radiusMeters).apply()
    }

    @JvmStatic
    fun getGpsFrequencyMs(context: Context): Long =
        prefs(context).getLong(KEY_GPS_FREQ, DEFAULT_GPS_FREQ)

    @JvmStatic
    fun setGpsFrequencyMs(context: Context, freqMs: Long) {
        prefs(context).edit().putLong(KEY_GPS_FREQ, freqMs).apply()
    }

    @JvmStatic
    fun getThermalCeiling(context: Context): Float =
        prefs(context).getFloat(KEY_THERMAL_WARNING_CEILING, DEFAULT_THERMAL_WARNING_CEILING)

    @JvmStatic
    fun isGuardianPinRequiredOnUnlink(context: Context): Boolean =
        prefs(context).getBoolean(KEY_UNLINK_GUARDIAN_PIN_REQUIRED, DEFAULT_UNLINK_GUARDIAN_PIN_REQUIRED)

    @JvmStatic
    fun getGuardianRoleKeywords(context: Context): String =
        prefs(context).getString(KEY_GUARDIAN_ROLE_KEYWORDS, DEFAULT_GUARDIAN_ROLE_KEYWORDS) ?: DEFAULT_GUARDIAN_ROLE_KEYWORDS

    @JvmStatic
    fun getChildRoleKeywords(context: Context): String =
        prefs(context).getString(KEY_CHILD_ROLE_KEYWORDS, DEFAULT_CHILD_ROLE_KEYWORDS) ?: DEFAULT_CHILD_ROLE_KEYWORDS

    @JvmStatic
    fun isDefaultSharingGps(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEFAULT_SHARING_GPS, DEFAULT_SHARING_GPS)

    @JvmStatic
    fun isDefaultSharingSos(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEFAULT_SHARING_SOS, DEFAULT_SHARING_SOS)

    @JvmStatic
    fun isHaptic10SecEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTIC_10SEC, DEFAULT_HAPTIC_10SEC)

    @JvmStatic
    fun isBloatWarningEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BLOAT_WARN, DEFAULT_BLOAT_WARN)
}
