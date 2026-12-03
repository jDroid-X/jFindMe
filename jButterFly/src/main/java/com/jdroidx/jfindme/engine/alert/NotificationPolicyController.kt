package com.jdroidx.jfindme.engine.alert

import android.content.Context
import android.content.SharedPreferences
import com.jdroidx.jfindme.data.model.NotificationPolicyModel

/**
 * 🎮 NotificationPolicyController: Unified OOPS MVC SSOT Controller managing ALL Notification Policies
 * across SettingsActivity (Category 02), NotifActivity, AlertManager, FCMService, ForensicAlertDispatcher, and TrackingService.
 *
 * [Variables]: prefs, policy, key, enabled
 * [Constants]: PREF_ALL_NOTIFICATIONS_OFF, PREF_DEFAULT_NOTIFICATIONS_ENABLED, PREF_NOTIF_*, PREF_ALERT_*, PREF_PERF_*, ACTION_NOTIFICATION_POLICY_CHANGED
 * [Dependencies]: SharedPreferences, NotificationPolicyModel
 * [Integration Points]: SettingsActivity.java, NotifActivity.java, AlertManager.kt, TrackingService.kt, FCMService.kt, ForensicAlertDispatcher.kt
 */
class NotificationPolicyController(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

    companion object {
        // 🎛️ Master Global Controls (Category 02 Root)
        const val PREF_ALL_NOTIFICATIONS_OFF = "pref_all_notifications_off"
        const val PREF_DEFAULT_NOTIFICATIONS_ENABLED = "pref_default_notifications_enabled"
        const val PREF_NOTIF_CUSTOM_OVERRIDE = "pref_notif_custom_override"

        // 🛡️ Sub-02A: Critical Security & Emergency Alerts (4)
        const val PREF_NOTIF_AUTH_SECURITY = "pref_notif_auth_security"
        const val PREF_ALERT_SOS = "alert_sos"
        const val PREF_ALERT_GPS_OFF = "alert_gps_off"
        const val PREF_ALERT_PERMS = "alert_perms"

        // 📍 Sub-02B: Tactical Tracking, Geofence & Battery Alerts (6)
        const val PREF_NOTIF_GEOFENCE = "pref_notif_geofence"
        const val PREF_GEOFENCE_PERSISTENT_HAPTIC = "pref_geofence_persistent_haptic"
        const val PREF_GEOFENCE_LOCAL_NOTIF = "pref_geofence_local_notif_enabled"
        const val PREF_GEOFENCE_FCM_RELAY = "pref_geofence_fcm_relay_enabled"
        const val PREF_NOTIF_BATTERY = "pref_notif_battery"
        const val PREF_NOTIF_SILENT_FOREGROUND = "pref_notif_silent_foreground"
        const val PREF_NOTIF_DRIVING_SAFETY = "pref_notif_driving_safety"

        // 🤝 Sub-02C: Circle, Mesh, Rendezvous & Remote Ring (4)
        const val PREF_NOTIF_DEVICE_SHARING = "pref_notif_device_sharing"
        const val PREF_NOTIF_BUTTERFLY = "pref_notif_butterfly"
        const val PREF_NOTIF_CHECKIN_NOSHOW = "pref_notif_checkin_noshow"
        const val PREF_NOTIF_REMOTE_RING = "pref_notif_remote_ring"

        // 🔍 Sub-02D: Connectivity, Integrity & Performance Alerts (10)
        const val PREF_ALERT_NETWORK = "alert_network"
        const val PREF_ALERT_POWER = "alert_power"
        const val PREF_ALERT_ROOT = "alert_root"
        const val PREF_NOTIF_SIM_AIRPLANE_TAMPER = "pref_notif_sim_airplane_tamper"
        const val PREF_NOTIF_GHOST_MODE = "pref_notif_ghost_mode"
        const val PREF_NOTIF_SYNC_QUOTA = "pref_notif_sync_quota"
        const val PREF_NOTIF_FORENSIC = "pref_notif_forensic"
        const val PREF_NOTIF_SYSTEM_UPDATES = "pref_notif_system_updates"
        const val PREF_PERF_DB_BLOAT = "perf_db_bloat"
        const val PREF_PERF_NET_LAG = "perf_net_lag"
        const val PREF_PERF_THERMAL = "perf_thermal"

        const val ACTION_NOTIFICATION_POLICY_CHANGED = "com.jdroidx.jfindme.ACTION_NOTIFICATION_POLICY_CHANGED"

        @Volatile
        private var instance: NotificationPolicyController? = null

        @JvmStatic
        fun getInstance(context: Context): NotificationPolicyController {
            return instance ?: synchronized(this) {
                instance ?: NotificationPolicyController(context.applicationContext).also { instance = it }
            }
        }
    }

    /**
     * Global Master Gate: True if user turned ON 'All Notification OFF'.
     * When TRUE, absolutely ZERO notifications are permitted to fire.
     */
    fun isAllNotificationsOff(): Boolean = prefs.getBoolean(PREF_ALL_NOTIFICATIONS_OFF, false)

    /**
     * Checks if standard default profile is currently active without custom overrides.
     */
    fun isDefaultNotificationsEnabled(): Boolean {
        if (isAllNotificationsOff()) return false
        val hasCustomOverride = prefs.getBoolean(PREF_NOTIF_CUSTOM_OVERRIDE, false)
        return !hasCustomOverride && prefs.getBoolean(PREF_DEFAULT_NOTIFICATIONS_ENABLED, true)
    }

    /**
     * Toggles the Global Master Hard Kill-Switch ('All Notification OFF').
     * If enabled, silences 100% of app notifications immediately.
     */
    fun setAllNotificationsOff(allOff: Boolean) {
        prefs.edit().apply {
            putBoolean(PREF_ALL_NOTIFICATIONS_OFF, allOff)
            if (allOff) {
                putBoolean(PREF_DEFAULT_NOTIFICATIONS_ENABLED, false)
            }
        }.apply()
        dispatchPolicyChangedBroadcast(PREF_ALL_NOTIFICATIONS_OFF, allOff)
    }

    /**
     * Sets or restores the curated Must-Have Default Notifications profile.
     * When ON, clears All Notification OFF and activates the 12 core must-haves.
     */
    fun setDefaultNotifications(enabled: Boolean) {
        if (enabled) {
            prefs.edit().apply {
                putBoolean(PREF_ALL_NOTIFICATIONS_OFF, false)
                putBoolean(PREF_DEFAULT_NOTIFICATIONS_ENABLED, true)
                putBoolean(PREF_NOTIF_CUSTOM_OVERRIDE, false)

                // 12 Must-Have Defaults: ON
                putBoolean(PREF_NOTIF_AUTH_SECURITY, true)
                putBoolean(PREF_ALERT_SOS, true)
                putBoolean(PREF_ALERT_GPS_OFF, true)
                putBoolean(PREF_ALERT_PERMS, true)
                putBoolean(PREF_ALERT_ROOT, true)
                putBoolean(PREF_NOTIF_SIM_AIRPLANE_TAMPER, true)
                putBoolean(PREF_NOTIF_REMOTE_RING, true)
                putBoolean(PREF_NOTIF_GEOFENCE, true)
                putBoolean(PREF_GEOFENCE_LOCAL_NOTIF, true)
                putBoolean(PREF_GEOFENCE_FCM_RELAY, true)
                putBoolean(PREF_NOTIF_BATTERY, true)
                putBoolean(PREF_NOTIF_SILENT_FOREGROUND, true)

                // 12 Optional Channels: OFF
                putBoolean(PREF_GEOFENCE_PERSISTENT_HAPTIC, false)
                putBoolean(PREF_NOTIF_DRIVING_SAFETY, false)
                putBoolean(PREF_NOTIF_DEVICE_SHARING, false)
                putBoolean(PREF_NOTIF_BUTTERFLY, false)
                putBoolean(PREF_NOTIF_CHECKIN_NOSHOW, false)
                putBoolean(PREF_ALERT_NETWORK, false)
                putBoolean(PREF_ALERT_POWER, false)
                putBoolean(PREF_NOTIF_GHOST_MODE, false)
                putBoolean(PREF_NOTIF_SYNC_QUOTA, false)
                putBoolean(PREF_NOTIF_FORENSIC, false)
                putBoolean(PREF_NOTIF_SYSTEM_UPDATES, false)
                putBoolean(PREF_PERF_DB_BLOAT, false)
                putBoolean(PREF_PERF_NET_LAG, false)
                putBoolean(PREF_PERF_THERMAL, false)
            }.apply()
            dispatchPolicyChangedBroadcast("ALL_POLICIES", true)
        } else {
            // Turning default off marks as custom mode without changing active channel selections
            prefs.edit().apply {
                putBoolean(PREF_DEFAULT_NOTIFICATIONS_ENABLED, false)
                putBoolean(PREF_NOTIF_CUSTOM_OVERRIDE, true)
            }.apply()
            dispatchPolicyChangedBroadcast(PREF_DEFAULT_NOTIFICATIONS_ENABLED, false)
        }
    }

    /**
     * Backward-compatible alias for SettingsModel.resetToDefaults()
     */
    fun resetToDefaults() {
        setDefaultNotifications(true)
    }

    fun loadPolicy(): NotificationPolicyModel {
        val allOff = isAllNotificationsOff()
        return NotificationPolicyModel(
            allNotificationsOff = allOff,
            defaultNotificationsEnabled = isDefaultNotificationsEnabled(),
            customOverrideActive = prefs.getBoolean(PREF_NOTIF_CUSTOM_OVERRIDE, false),
            authSecurityEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_AUTH_SECURITY, true),
            sosOverrideEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_SOS, true),
            gpsDisabledAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_GPS_OFF, true),
            permsRevokedAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_PERMS, true),
            geofenceAlertsEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_GEOFENCE, true),
            geofencePersistentHapticEnabled = if (allOff) false else prefs.getBoolean(PREF_GEOFENCE_PERSISTENT_HAPTIC, false),
            geofenceLocalNotifEnabled = if (allOff) false else prefs.getBoolean(PREF_GEOFENCE_LOCAL_NOTIF, true),
            geofenceFcmRelayEnabled = if (allOff) false else prefs.getBoolean(PREF_GEOFENCE_FCM_RELAY, true),
            batteryAlertsEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_BATTERY, true),
            silentForegroundService = prefs.getBoolean(PREF_NOTIF_SILENT_FOREGROUND, true),
            drivingSafetyAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_DRIVING_SAFETY, false),
            deviceSharingEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_DEVICE_SHARING, false),
            butterflyPointEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_BUTTERFLY, false),
            checkinNoshowAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_CHECKIN_NOSHOW, false),
            remoteRingAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_REMOTE_RING, true),
            networkDropAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_NETWORK, false),
            devicePowerOffAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_POWER, false),
            rootDetectedAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_ALERT_ROOT, true),
            simAirplaneTamperAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_SIM_AIRPLANE_TAMPER, true),
            ghostModeAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_GHOST_MODE, false),
            syncQuotaAlertEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_SYNC_QUOTA, false),
            systemUpdatesEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_SYSTEM_UPDATES, false),
            forensicDiagnosticsEnabled = if (allOff) false else prefs.getBoolean(PREF_NOTIF_FORENSIC, false),
            perfDbBloatEnabled = if (allOff) false else prefs.getBoolean(PREF_PERF_DB_BLOAT, false),
            perfNetLagEnabled = if (allOff) false else prefs.getBoolean(PREF_PERF_NET_LAG, false),
            perfThermalGuardEnabled = if (allOff) false else prefs.getBoolean(PREF_PERF_THERMAL, false)
        )
    }

    fun setSetting(key: String, enabled: Boolean) {
        if (key == PREF_ALL_NOTIFICATIONS_OFF) {
            setAllNotificationsOff(enabled)
            return
        }
        if (key == PREF_DEFAULT_NOTIFICATIONS_ENABLED) {
            setDefaultNotifications(enabled)
            return
        }

        // Toggling any individual channel marks custom override and clears default toggle
        prefs.edit().apply {
            putBoolean(key, enabled)
            putBoolean(PREF_NOTIF_CUSTOM_OVERRIDE, true)
            putBoolean(PREF_DEFAULT_NOTIFICATIONS_ENABLED, false)
            if (enabled && isAllNotificationsOff()) {
                putBoolean(PREF_ALL_NOTIFICATIONS_OFF, false)
            }
        }.apply()
        dispatchPolicyChangedBroadcast(key, enabled)
    }

    fun getSetting(key: String, defaultVal: Boolean): Boolean {
        if (key == PREF_ALL_NOTIFICATIONS_OFF) return isAllNotificationsOff()
        if (key == PREF_DEFAULT_NOTIFICATIONS_ENABLED) return isDefaultNotificationsEnabled()
        if (isAllNotificationsOff()) return false
        return prefs.getBoolean(key, defaultVal)
    }

    private fun dispatchPolicyChangedBroadcast(key: String, enabled: Boolean) {
        try {
            val intent = android.content.Intent(ACTION_NOTIFICATION_POLICY_CHANGED).apply {
                setPackage(context.packageName)
                putExtra("policy_key", key)
                putExtra("policy_value", enabled)
            }
            context.sendBroadcast(intent)
        } catch (_: Exception) {}
    }

    // ─── Direct Granular Safety Gates (SSOT for all Dispatchers) ──────────────

    fun isAuthSecurityAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_AUTH_SECURITY, true)
    fun isSosOverrideAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_SOS, true)
    fun isGpsOffAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_GPS_OFF, true)
    fun isPermsRevokedAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_PERMS, true)

    fun isGeofenceAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_GEOFENCE, true)
    fun isGeofencePersistentHapticEnabled(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_GEOFENCE_PERSISTENT_HAPTIC, false)
    fun isGeofenceLocalNotifEnabled(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_GEOFENCE_LOCAL_NOTIF, true)
    fun isGeofenceFcmRelayEnabled(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_GEOFENCE_FCM_RELAY, true)
    fun isBatteryAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_BATTERY, true)
    fun isSilentForeground(): Boolean = isAllNotificationsOff() || prefs.getBoolean(PREF_NOTIF_SILENT_FOREGROUND, true)
    fun isDrivingSafetyAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_DRIVING_SAFETY, false)

    fun isDeviceSharingAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_DEVICE_SHARING, false)
    fun isButterflyAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_BUTTERFLY, false)
    fun isCheckinNoshowAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_CHECKIN_NOSHOW, false)
    fun isRemoteRingAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_REMOTE_RING, true)

    fun isNetworkDropAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_NETWORK, false)
    fun isDevicePowerAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_POWER, false)
    fun isRootAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_ALERT_ROOT, true)
    fun isSimAirplaneTamperAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_SIM_AIRPLANE_TAMPER, true)
    fun isGhostModeAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_GHOST_MODE, false)
    fun isSyncQuotaAlertAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_SYNC_QUOTA, false)
    fun isForensicAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_FORENSIC, false)
    fun isSystemUpdateAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_NOTIF_SYSTEM_UPDATES, false)
    fun isPerfDbBloatAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_PERF_DB_BLOAT, false)
    fun isPerfNetLagAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_PERF_NET_LAG, false)
    fun isPerfThermalAllowed(): Boolean = !isAllNotificationsOff() && prefs.getBoolean(PREF_PERF_THERMAL, false)

    /**
     * Evaluates dynamic summary string for Settings Level 0 Category Card.
     */
    fun getDynamicSummary(): String {
        if (isAllNotificationsOff()) {
            return "🔕 All Notifications OFF · 0 Channels Active"
        }
        val p = loadPolicy()
        val allFlags = listOf(
            p.authSecurityEnabled, p.sosOverrideEnabled, p.gpsDisabledAlertEnabled, p.permsRevokedAlertEnabled,
            p.geofenceAlertsEnabled, p.geofenceLocalNotifEnabled, p.geofenceFcmRelayEnabled, p.batteryAlertsEnabled,
            p.drivingSafetyAlertEnabled, p.deviceSharingEnabled, p.butterflyPointEnabled, p.checkinNoshowAlertEnabled,
            p.remoteRingAlertEnabled, p.networkDropAlertEnabled, p.devicePowerOffAlertEnabled, p.rootDetectedAlertEnabled,
            p.simAirplaneTamperAlertEnabled, p.ghostModeAlertEnabled, p.syncQuotaAlertEnabled, p.systemUpdatesEnabled,
            p.forensicDiagnosticsEnabled, p.perfDbBloatEnabled, p.perfNetLagEnabled, p.perfThermalGuardEnabled
        )
        val activeCount = allFlags.count { it }
        val mode = if (isDefaultNotificationsEnabled()) "Default Profile" else "Custom Profile"
        return "$mode · $activeCount/24 Active · SOS " + (if (p.sosOverrideEnabled) "ON" else "OFF")
    }
}
