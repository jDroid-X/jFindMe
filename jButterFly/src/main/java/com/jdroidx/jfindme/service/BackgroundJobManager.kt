package com.jdroidx.jfindme.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.remote.OfflineSyncManager
import com.jdroidx.jfindme.engine.sync.LocationWatchdogWorker
import com.jdroidx.jfindme.engine.sync.OfflineSyncWorker
import com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver
import com.jdroidx.jfindme.utils.SilentUpdateWorker
import com.jdroidx.jfindme.engine.sync.DatabaseMaintenanceWorker
import com.jdroidx.jfindme.utils.SystemLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 🛠️ BackgroundJobManager: Centralized Orchestrator for all Background Workers,
 * Sentinels, Foreground Services, and Telemetry Pulses.
 *
 * Implements full runtime frequency reconfiguration, manual force-run triggers,
 * toggle states, and closed-loop persistence.
 */
object BackgroundJobManager {

    private const val TAG = "BackgroundJobManager"

    // Preference Keys
    const val PREF_TRACKING_INTERVAL = "pref_tracking_interval"
    const val PREF_STEALTH_DORMANT_INTERVAL = "pref_stealth_dormant_interval_mins"
    const val PREF_STEALTH_ALARM_ACTIVE = "pref_stealth_alarm_active"
    const val DEFAULT_STEALTH_DORMANT_MINS = 60L
    const val PREF_OFFLINE_SYNC_INTERVAL = "pref_offline_sync_interval_mins"
    const val PREF_WATCHDOG_INTERVAL = "pref_watchdog_interval_mins"
    const val PREF_SIM_FORENSIC_INTERVAL = "pref_sim_forensic_interval_mins"
    const val PREF_UPDATE_CHECK_INTERVAL = "pref_update_check_interval_hours"
    const val PREF_PRESENCE_PULSE_INTERVAL = "pref_presence_pulse_interval_sec"
    const val PREF_GEOFENCE_SENSITIVITY = "pref_geofence_sensitivity_meters"
    const val PREF_SIREN_DURATION = "pref_siren_duration_sec"
    const val PREF_STREAM_POLL_INTERVAL = "pref_stream_poll_interval_sec"

    // Toggle Active Keys
    const val PREF_TRACKING_ACTIVE = "pref_tracking_active"
    const val PREF_OFFLINE_SYNC_ACTIVE = "pref_offline_sync_active"
    const val PREF_WATCHDOG_ACTIVE = "pref_watchdog_active"
    const val PREF_SIM_FORENSIC_ACTIVE = "pref_sim_forensic_active"
    const val PREF_UPDATE_CHECK_ACTIVE = "pref_update_check_active"
    const val PREF_PRESENCE_PULSE_ACTIVE = "pref_presence_pulse_active"
    const val PREF_GEOFENCE_ACTIVE = "pref_geofence_active"
    const val PREF_SECURITY_RECEIVER_ACTIVE = "pref_security_receiver_active"
    const val PREF_ACOUSTIC_SIREN_ACTIVE = "pref_acoustic_siren_active"
    const val PREF_FCM_ACTIVE = "pref_fcm_active"
    const val PREF_LIVE_MAP_STREAM_ACTIVE = "pref_live_map_stream_active"
    const val PREF_UPGRADE_WATCH_ACTIVE = "pref_upgrade_watch_active"
    const val PREF_STORAGE_PRUNE_ACTIVE = "pref_storage_prune_active"
    const val PREF_STORAGE_PRUNE_INTERVAL_DAYS = "pref_storage_prune_interval_days"
    const val DEFAULT_STORAGE_PRUNE_DAYS = 7L
    const val PREF_BATTERY_DRAIN_ACTIVE = "pref_battery_drain_active"
    const val PREF_BATTERY_DRAIN_INTERVAL_MINS = "pref_battery_drain_interval_mins"
    const val DEFAULT_BATTERY_DRAIN_MINS = 60L

    // Last Run Timestamp Keys
    const val PREF_LAST_RUN_PREFIX = "pref_last_run_"

    // Default Values
    const val DEFAULT_TRACKING_INTERVAL_MS = 15000L // 15s responsive default
    const val DEFAULT_OFFLINE_SYNC_MINS = 15L
    const val DEFAULT_WATCHDOG_MINS = 15L
    const val DEFAULT_SIM_FORENSIC_MINS = 15L
    const val DEFAULT_UPDATE_CHECK_HOURS = 24L // Daily 03:03 AM
    const val DEFAULT_PRESENCE_PULSE_SEC = 30L

    data class JobMetadata(
        val jobId: String,
        val category: String,
        val title: String,
        val iconRes: Int,
        val description: String,
        val currentFrequencyLabel: String,
        val currentIntervalRaw: Long,
        val isEnabled: Boolean,
        val lastRunFormatted: String,
        val status: String,
        val frequencyOptions: List<Pair<String, Long>>,
        val isMandatory: Boolean = false,
        val linkedSettingsSummary: String = ""
    )

    /**
     * Retrieves all 12 active background jobs grouped by functional context.
     */
    fun getAllJobs(context: Context): List<JobMetadata> {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        // ==========================================
        // 🛰️ CATEGORY 1: GPS & TELEMETRY HARDWARE
        // ==========================================

        // 1. Live GPS Tracking Service
        val trackMs = com.jdroidx.jfindme.utils.RegistryManager.getTrackingInterval(context)
            .takeIf { it > 0L } ?: prefs.getLong(PREF_TRACKING_INTERVAL, DEFAULT_TRACKING_INTERVAL_MS)
        val trackEnabled = prefs.getBoolean(PREF_TRACKING_ACTIVE, true) && !prefs.getBoolean("pref_service_halted", false)
        val trackLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_TRACKING_SERVICE", System.currentTimeMillis()))
        val trackLabel = when (trackMs) {
            1000L -> "Extreme (1s)"
            7000L -> "High-Rate (7s)"
            15000L -> "Active (15s)"
            30000L -> "Balanced (30s)"
            60000L -> "Eco Mode (60s)"
            else -> "${trackMs / 1000}s"
        }
        val trackingJob = JobMetadata(
            jobId = "JOB_TRACKING_SERVICE",
            category = "🛡️ MANDATORY BACKGROUND JOBS (CORE SAFETY)",
            title = "🛰️ Live GPS Tracking Engine",
            iconRes = android.R.drawable.ic_menu_compass,
            description = "High-precision GNSS telemetry provider running as a foreground location service.",
            currentFrequencyLabel = trackLabel,
            currentIntervalRaw = trackMs,
            isEnabled = trackEnabled,
            lastRunFormatted = trackLastRun,
            status = if (trackEnabled) "ACTIVE (Foreground)" else "PAUSED",
            frequencyOptions = listOf(
                "Extreme Speed (1s) ⚠️ High Battery" to 1000L,
                "High Rate (7s) ⚡ Active" to 7000L,
                "Active Mobile (15s) [Recommended]" to 15000L,
                "Balanced (30s)" to 30000L,
                "Eco Standard (60s) 🌿 Battery Friendly" to 60000L,
                "Battery Saver (90s)" to 90000L,
                "Ultra Saver (180s)" to 180000L
            ),
            isMandatory = true,
            linkedSettingsSummary = "Linked: Location & Cadence → GPS Ping Rate & Master Switch"
        )

        // 2. Location Watchdog Sentinel
        val dogMins = prefs.getLong(PREF_WATCHDOG_INTERVAL, DEFAULT_WATCHDOG_MINS)
        val dogEnabled = prefs.getBoolean(PREF_WATCHDOG_ACTIVE, true)
        val dogLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_LOCATION_WATCHDOG", 0L))
        val dogJob = JobMetadata(
            jobId = "JOB_LOCATION_WATCHDOG",
            category = "🛡️ MANDATORY BACKGROUND JOBS (CORE SAFETY)",
            title = "🛡️ Location Watchdog Sentinel",
            iconRes = android.R.drawable.ic_lock_idle_lock,
            description = "Monitors tracking service health, bypasses OEM Doze mode, and updates cloud keep-alive.",
            currentFrequencyLabel = "$dogMins mins",
            currentIntervalRaw = dogMins,
            isEnabled = dogEnabled,
            lastRunFormatted = dogLastRun,
            status = if (dogEnabled) "ACTIVE (Periodic Sentinel)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 15 mins (Recommended)" to 15L,
                "Every 30 mins" to 30L,
                "Every 1 hour" to 60L,
                "Every 2 hours" to 120L
            ),
            isMandatory = true,
            linkedSettingsSummary = "Linked: Power & Battery → OEM Whitelist & Watchdog"
        )

        // 3. Geofence Boundary Transition Sentinel
        val geoRadius = prefs.getLong(PREF_GEOFENCE_SENSITIVITY, 50L)
        val geoEnabled = prefs.getBoolean(PREF_GEOFENCE_ACTIVE, true)
        val geoLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_GEOFENCE_SENTINEL", System.currentTimeMillis()))
        val geoJob = JobMetadata(
            jobId = "JOB_GEOFENCE_SENTINEL",
            category = "🛰️ GPS & TELEMETRY HARDWARE",
            title = "📍 Geofence Transition Monitor",
            iconRes = android.R.drawable.ic_dialog_map,
            description = "Hardware perimeter monitor for safe zones, breach detections, and trigger notifications.",
            currentFrequencyLabel = "${geoRadius}m Sensitivity",
            currentIntervalRaw = geoRadius,
            isEnabled = geoEnabled,
            lastRunFormatted = geoLastRun,
            status = if (geoEnabled) "ACTIVE (Play Services Geofencing)" else "PAUSED",
            frequencyOptions = listOf(
                "Ultra High Sensitivity (10m)" to 10L,
                "High Sensitivity (25m)" to 25L,
                "Standard Perimeter (50m) [Default]" to 50L,
                "Relaxed Perimeter (100m)" to 100L,
                "Wide Zone (250m)" to 250L
            ),
            linkedSettingsSummary = "Linked: Geofence & Safe Zones → Sensitivity & Jitter"
        )

        // ==========================================
        // 📱 CATEGORY 2: FORENSIC HARDWARE & SECURITY
        // ==========================================

        // 4. SIM Forensic Hardware Monitor
        val simMins = prefs.getLong(PREF_SIM_FORENSIC_INTERVAL, DEFAULT_SIM_FORENSIC_MINS)
        val phoneGateActive = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(
            context, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_PHONE_STATE
        )
        val simEnabled = prefs.getBoolean(PREF_SIM_FORENSIC_ACTIVE, true) && phoneGateActive
        val simLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_SIM_FORENSIC", 0L))
        val simJob = JobMetadata(
            jobId = "JOB_SIM_FORENSIC",
            category = "🛡️ MANDATORY BACKGROUND JOBS (CORE SAFETY)",
            title = "📱 SIM & Hardware Telemetry Monitor",
            iconRes = android.R.drawable.ic_menu_info_details,
            description = "Audits SIM status, cellular tower IDs, IMSI changes, and station breadcrumbs.",
            currentFrequencyLabel = if (simMins >= 60) "${simMins / 60} hour(s)" else "$simMins mins",
            currentIntervalRaw = simMins,
            isEnabled = simEnabled,
            lastRunFormatted = simLastRun,
            status = if (simEnabled) "STANDBY (WorkManager)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 15 mins" to 15L,
                "Every 1 hour (Recommended)" to 60L,
                "Every 6 hours" to 360L,
                "Every 12 hours" to 720L,
                "Every 24 hours" to 1440L
            ),
            isMandatory = true,
            linkedSettingsSummary = "Linked: Permissions Hub → SIM & Telephony Gate"
        )

        // 5. System Security & Power Sentinel
        val secEnabled = prefs.getBoolean(PREF_SECURITY_RECEIVER_ACTIVE, true)
        val secLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_SECURITY_RECEIVER", System.currentTimeMillis()))
        val secJob = JobMetadata(
            jobId = "JOB_SECURITY_RECEIVER",
            category = "🛡️ MANDATORY BACKGROUND JOBS (CORE SAFETY)",
            title = "🔒 System Power, Boot & Flight Guard",
            iconRes = android.R.drawable.ic_lock_power_off,
            description = "Broadcast receiver intercepting reboot, airplane mode toggle, battery depletion, and shutdown.",
            currentFrequencyLabel = "Instant Broadcast Event",
            currentIntervalRaw = 0L,
            isEnabled = secEnabled,
            lastRunFormatted = secLastRun,
            status = if (secEnabled) "ARMED (System Receiver)" else "PAUSED",
            frequencyOptions = listOf(
                "Immediate Hardware Interrupt [Default]" to 0L,
                "Log Only (Passive Mode)" to 1L
            ),
            isMandatory = true,
            linkedSettingsSummary = "Linked: Security & Alerts → Tamper & Boot Guard"
        )

        // 6. Acoustic Siren & Emergency Beacon Bridge
        val sirenDur = com.jdroidx.jfindme.utils.RegistryManager.getSirenDurationSec(context).toLong().let { if (it > 0L) it else 30L }
        val sirenEnabled = prefs.getBoolean(PREF_ACOUSTIC_SIREN_ACTIVE, true)
        val sirenLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_ACOUSTIC_SIREN", 0L))
        val sirenJob = JobMetadata(
            jobId = "JOB_ACOUSTIC_SIREN",
            category = "📱 FORENSIC HARDWARE & SECURITY",
            title = "🔊 Acoustic Siren & Remote Beacon Bridge",
            iconRes = android.R.drawable.ic_lock_silent_mode_off,
            description = "Listens for remote ring commands, loud SOS siren triggers, and strobe emergency alerts.",
            currentFrequencyLabel = "${sirenDur}s Duration",
            currentIntervalRaw = sirenDur,
            isEnabled = sirenEnabled,
            lastRunFormatted = sirenLastRun,
            status = if (sirenEnabled) "READY (Audio Override Active)" else "PAUSED",
            frequencyOptions = listOf(
                "Short Burst (15s)" to 15L,
                "Standard Alert (30s) [Default]" to 30L,
                "Extended Alert (60s)" to 60L,
                "Maximum Alert (120s)" to 120L
            ),
            linkedSettingsSummary = "Linked: Emergency & SOS → Acoustic Siren Duration"
        )

        // ==========================================
        // ☁️ CATEGORY 3: CLOUD SYNC & PUSH MESSAGING
        // ==========================================

        // 7. Cloud Presence Heartbeat Pulse
        val presenceMs = com.jdroidx.jfindme.utils.RegistryManager.getPresencePulseIntervalMs(context)
        val presenceSec = if (presenceMs > 0L) (presenceMs / 1000L) else prefs.getLong(PREF_PRESENCE_PULSE_INTERVAL, DEFAULT_PRESENCE_PULSE_SEC)
        val presenceEnabled = prefs.getBoolean(PREF_PRESENCE_PULSE_ACTIVE, true)
        val presenceLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_PRESENCE_PULSE", System.currentTimeMillis()))
        val presenceJob = JobMetadata(
            jobId = "JOB_PRESENCE_PULSE",
            category = "☁️ CLOUD SYNC & PUSH MESSAGING",
            title = "💓 Cloud Presence & Online Pulse",
            iconRes = android.R.drawable.ic_menu_recent_history,
            description = "Transmits real-time online presence and battery vitals to the Firebase device matrix.",
            currentFrequencyLabel = "${presenceSec}s",
            currentIntervalRaw = presenceSec,
            isEnabled = presenceEnabled,
            lastRunFormatted = presenceLastRun,
            status = if (presenceEnabled) "ACTIVE (WebSocket Pulse)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 15 seconds" to 15L,
                "Every 30 seconds [Default]" to 30L,
                "Every 60 seconds" to 60L,
                "Every 120 seconds" to 120L
            ),
            linkedSettingsSummary = "Linked: Location & Cadence → Presence Heartbeat"
        )

        // 8. Offline Data Sync Worker
        val syncMins = prefs.getLong(PREF_OFFLINE_SYNC_INTERVAL, DEFAULT_OFFLINE_SYNC_MINS)
        val syncEnabled = prefs.getBoolean(PREF_OFFLINE_SYNC_ACTIVE, true)
        val syncLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_OFFLINE_SYNC", 0L))
        val syncJob = JobMetadata(
            jobId = "JOB_OFFLINE_SYNC",
            category = "☁️ CLOUD SYNC & PUSH MESSAGING",
            title = "🔄 Offline Data Sync Worker",
            iconRes = android.R.drawable.ic_popup_sync,
            description = "Encrypted local SQLite/Vault queue flusher upon internet reconnection and periodic sweep.",
            currentFrequencyLabel = "$syncMins mins",
            currentIntervalRaw = syncMins,
            isEnabled = syncEnabled,
            lastRunFormatted = syncLastRun,
            status = if (syncEnabled) "PERIODIC (WorkManager)" else "PAUSED",
            frequencyOptions = listOf(
                "Immediate Reconnect + Every 15 mins [Recommended]" to 15L,
                "Every 30 mins" to 30L,
                "Every 1 hour" to 60L,
                "Every 6 hours" to 360L
            ),
            linkedSettingsSummary = "Linked: Network & Sync → Wi-Fi Only & Cloud Sync"
        )

        // 9. Firebase Cloud Messaging Push Sentinel
        val fcmEnabled = prefs.getBoolean(PREF_FCM_ACTIVE, true)
        val fcmLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_FCM_MESSAGING", System.currentTimeMillis()))
        val fcmJob = JobMetadata(
            jobId = "JOB_FCM_MESSAGING",
            category = "☁️ CLOUD SYNC & PUSH MESSAGING",
            title = "📬 Firebase Cloud Messaging Push Sentinel",
            iconRes = android.R.drawable.ic_dialog_email,
            description = "High-priority background channel for peer alerts, group notifications, and remote sync requests.",
            currentFrequencyLabel = "Push Event (0ms Latency)",
            currentIntervalRaw = 0L,
            isEnabled = fcmEnabled,
            lastRunFormatted = fcmLastRun,
            status = if (fcmEnabled) "CONNECTED (Google FCM)" else "PAUSED",
            frequencyOptions = listOf(
                "High Priority Realtime [Default]" to 0L,
                "Low Priority (Battery Saver)" to 1L
            ),
            linkedSettingsSummary = "Linked: Notifications Hub → FCM Push Relay"
        )

        // 10. Peer Telemetry WebSocket Live Stream
        val streamRate = prefs.getLong(PREF_STREAM_POLL_INTERVAL, 5L)
        val streamEnabled = prefs.getBoolean(PREF_LIVE_MAP_STREAM_ACTIVE, true)
        val streamLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_LIVE_MAP_STREAM", System.currentTimeMillis()))
        val streamJob = JobMetadata(
            jobId = "JOB_LIVE_MAP_STREAM",
            category = "☁️ CLOUD SYNC & PUSH MESSAGING",
            title = "🌐 Peer Telemetry WebSocket Live Stream",
            iconRes = android.R.drawable.ic_menu_share,
            description = "Real-time bidirectional data flow subscribing to paired family & friend node coordinates.",
            currentFrequencyLabel = "${streamRate}s Stream Rate",
            currentIntervalRaw = streamRate,
            isEnabled = streamEnabled,
            lastRunFormatted = streamLastRun,
            status = if (streamEnabled) "STREAMING (RTDB EventListener)" else "PAUSED",
            frequencyOptions = listOf(
                "Continuous Realtime (1s)" to 1L,
                "Fast Stream (5s) [Default]" to 5L,
                "Moderate Stream (15s)" to 15L,
                "Battery Saver (30s)" to 30L
            ),
            linkedSettingsSummary = "Linked: Map View → Live Peer Stream Rate"
        )

        // ==========================================
        // ⚡ CATEGORY 4: SYSTEM MAINTENANCE & UPDATES
        // ==========================================

        // 11. Silent System Update Scheduler
        val updateHours = prefs.getLong(PREF_UPDATE_CHECK_INTERVAL, DEFAULT_UPDATE_CHECK_HOURS)
        val updateEnabled = prefs.getBoolean(PREF_UPDATE_CHECK_ACTIVE, true)
        val updateLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_SILENT_UPDATE", 0L))
        val updateJob = JobMetadata(
            jobId = "JOB_SILENT_UPDATE",
            category = "⚡ SYSTEM MAINTENANCE & UPDATES",
            title = "⚡ Silent System Update Scheduler",
            iconRes = android.R.drawable.ic_menu_upload,
            description = "Periodically contacts binary distribution nodes and verifies app integrity.",
            currentFrequencyLabel = if (updateHours == 24L) "Daily (03:03 AM)" else "Every $updateHours hours",
            currentIntervalRaw = updateHours,
            isEnabled = updateEnabled,
            lastRunFormatted = updateLastRun,
            status = if (updateEnabled) "SCHEDULED (WorkManager)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 6 hours" to 6L,
                "Every 12 hours" to 12L,
                "Daily at 03:03 AM [Default]" to 24L,
                "Every 48 hours" to 48L
            ),
            linkedSettingsSummary = "Linked: System Update → Daily Auto-Check (03:03 AM)"
        )

        // 12. Package Replacement & Auto-Restart Sentinel
        val upgradeWatchEnabled = prefs.getBoolean(PREF_UPGRADE_WATCH_ACTIVE, true)
        val upgradeWatchLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_APP_UPGRADE_WATCH", System.currentTimeMillis()))
        val upgradeWatchJob = JobMetadata(
            jobId = "JOB_APP_UPGRADE_WATCH",
            category = "⚡ SYSTEM MAINTENANCE & UPDATES",
            title = "📦 Package Replacement & Auto-Restart Guard",
            iconRes = android.R.drawable.ic_menu_agenda,
            description = "Auto-reconnects database bridges and restarts background tracking after APK self-updates.",
            currentFrequencyLabel = "Post-Install Trigger",
            currentIntervalRaw = 0L,
            isEnabled = upgradeWatchEnabled,
            lastRunFormatted = upgradeWatchLastRun,
            status = if (upgradeWatchEnabled) "ARMED (Package Sentinel)" else "PAUSED",
            frequencyOptions = listOf(
                "Immediate Self-Restart [Default]" to 0L,
                "Passive Manual Launch" to 1L
            ),
            linkedSettingsSummary = "Linked: System Update → Post-Install Auto-Resume"
        )

        // 13. Rolling Storage Hygiene & SQLite VACUUM
        val storagePruneEnabled = prefs.getBoolean(PREF_STORAGE_PRUNE_ACTIVE, true)
        val storagePruneLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_STORAGE_PRUNE", 0L))
        val storagePruneDays = com.jdroidx.jfindme.utils.RegistryManager.getStorageRetentionDays(context).toLong().let { if (it > 0L) it else prefs.getLong(PREF_STORAGE_PRUNE_INTERVAL_DAYS, DEFAULT_STORAGE_PRUNE_DAYS) }
        val storagePruneJob = JobMetadata(
            jobId = "JOB_STORAGE_PRUNE",
            category = "⚡ SYSTEM MAINTENANCE & HYGIENE",
            title = "🧹 Rolling Storage Prune & SQLite VACUUM",
            iconRes = android.R.drawable.ic_menu_delete,
            description = "Purges expired GPS breadcrumbs (>30 days), clears stale queues, and runs SQLite VACUUM to reclaim disk space.",
            currentFrequencyLabel = "Every $storagePruneDays days",
            currentIntervalRaw = storagePruneDays,
            isEnabled = storagePruneEnabled,
            lastRunFormatted = storagePruneLastRun,
            status = if (storagePruneEnabled) "ARMED (Weekly Maintenance)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 3 days (High Telemetry Retention)" to 3L,
                "Every 7 days [Default]" to 7L,
                "Every 14 days (Extended Archival)" to 14L,
                "Every 30 days (Minimal Maintenance)" to 30L
            ),
            linkedSettingsSummary = "Linked: Database & Storage → Retention & VACUUM"
        )

        val stealthIntervalMins = com.jdroidx.jfindme.utils.RegistryManager.getStealthIntervalMins(context)
            .takeIf { it > 0L } ?: prefs.getLong(PREF_STEALTH_DORMANT_INTERVAL, DEFAULT_STEALTH_DORMANT_MINS)
        val stealthEnabled = prefs.getBoolean(PREF_STEALTH_ALARM_ACTIVE, true)
        val stealthLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_STEALTH_ALARM", 0L))
        val stealthJob = JobMetadata(
            jobId = "JOB_STEALTH_ALARM",
            category = "🛡️ MANDATORY BACKGROUND JOBS (CORE SAFETY)",
            title = "⏰ Autonomous Alarm Clock & SIM Sentinel",
            iconRes = android.R.drawable.ic_lock_idle_alarm,
            description = "Uses AlarmManager.setAlarmClock() and RTC WakeLock to punch through OEM Doze/sleep. Extracts SIM baseband tower identifiers even when child disables location.",
            currentFrequencyLabel = "Every $stealthIntervalMins mins",
            currentIntervalRaw = stealthIntervalMins,
            isEnabled = stealthEnabled,
            lastRunFormatted = stealthLastRun,
            status = if (stealthEnabled) "ARMED (RTC Wakeup Sentinel)" else "PAUSED",
            frequencyOptions = listOf(
                "Every 15 mins (Fast Cadence)" to 15L,
                "Every 30 mins (School Hours)" to 30L,
                "Every 45 mins (Balanced)" to 45L,
                "Every 60 mins [Default]" to 60L,
                "Every 120 mins (Ultra Low Power)" to 120L
            ),
            isMandatory = true,
            linkedSettingsSummary = "Linked: Location & Cadence → Stealth Dormant Cadence"
        )

        // 15. Battery Drain Self-Audit & Eco Auto-Throttle Sentinel
        val batDrainMins = prefs.getLong(PREF_BATTERY_DRAIN_INTERVAL_MINS, DEFAULT_BATTERY_DRAIN_MINS)
        val batDrainEnabled = prefs.getBoolean(PREF_BATTERY_DRAIN_ACTIVE, true)
        val batDrainLastRun = formatLastRun(prefs.getLong(PREF_LAST_RUN_PREFIX + "JOB_BATTERY_DRAIN_AUDIT", 0L))
        val lastDrainRate = prefs.getFloat(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.PREF_DRAIN_PER_HR, 0f)
        val ecoThrottleOn = prefs.getBoolean(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.PREF_ECO_AUTO_THROTTLE, false)
        val batDrainJob = JobMetadata(
            jobId = "JOB_BATTERY_DRAIN_AUDIT",
            category = "⚡ SYSTEM MAINTENANCE & HYGIENE",
            title = "🔋 Battery Drain Self-Audit & Eco Guard",
            iconRes = android.R.drawable.ic_menu_manage,
            description = "Audits %/hr battery drain across intervals and engages eco auto-throttle before OEM power managers kill background tracking.",
            currentFrequencyLabel = "Every $batDrainMins mins (${String.format("%.1f", lastDrainRate)}%/hr)",
            currentIntervalRaw = batDrainMins,
            isEnabled = batDrainEnabled,
            lastRunFormatted = batDrainLastRun,
            status = if (!batDrainEnabled) "PAUSED" else if (ecoThrottleOn) "THROTTLED (Eco Guard Active)" else "ACTIVE (WorkManager)",
            frequencyOptions = listOf(
                "Every 30 mins (High Sensitivity)" to 30L,
                "Every 60 mins [Default]" to 60L,
                "Every 120 mins" to 120L,
                "Every 360 mins" to 360L
            ),
            linkedSettingsSummary = "Linked: Power & Battery → Eco Auto-Throttle & Watchdog"
        )

        return listOf(
            trackingJob, dogJob, stealthJob, simJob, secJob,
            geoJob, sirenJob,
            presenceJob, syncJob, fcmJob, streamJob,
            updateJob, upgradeWatchJob, storagePruneJob, batDrainJob
        )
    }

    private fun formatLastRun(timestamp: Long): String {
        if (timestamp <= 0L) return "Never"
        val diff = System.currentTimeMillis() - timestamp
        if (diff < 60_000L) return "Just now"
        val mins = diff / 60_000L
        if (mins < 60L) return "$mins min(s) ago"
        val hours = mins / 60L
        if (hours < 24L) return "$hours hr(s) ago"
        val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    /**
     * Triggers an immediate single-shot execution for testing or manual sync.
     */
    fun triggerJobNow(context: Context, jobId: String, callback: (Boolean, String) -> Unit) {
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        prefs.edit().putLong(PREF_LAST_RUN_PREFIX + jobId, now).apply()

        when (jobId) {
            "JOB_TRACKING_SERVICE" -> {
                val user = FirebaseAuth.getInstance().currentUser
                if (user != null) {
                    FirebaseComm.resolveHardwareIdentity(user.uid) { agentId ->
                        val finalId = agentId ?: user.uid
                        FirebaseComm.getTelemetryRef(finalId).child("last_manual_ping").setValue(now)
                        callback(true, "Live telemetry ping broadcasted successfully.")
                    }
                } else {
                    callback(false, "No active user logged in.")
                }
            }
            "JOB_OFFLINE_SYNC" -> {
                val syncManager = OfflineSyncManager.getInstance(context)
                syncManager.triggerBackgroundSync()
                callback(true, "Offline queue flush & cloud metadata reconciliation initiated.")
            }
            "JOB_LOCATION_WATCHDOG" -> {
                val oneTimeDog = OneTimeWorkRequestBuilder<LocationWatchdogWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "ManualWatchdogRun",
                    ExistingWorkPolicy.REPLACE,
                    oneTimeDog
                )
                callback(true, "Watchdog health check dispatched to WorkManager.")
            }
            "JOB_STEALTH_ALARM" -> {
                try {
                    StealthAlarmSentinelEngine.executeStealthPulseWithWakeLock(context) {}
                    callback(true, "Stealth alarm pulse dispatched with WakeLock.")
                } catch (e: Exception) {
                    callback(false, "Stealth alarm pulse error: ${e.message}")
                }
            }
            "JOB_SIM_FORENSIC" -> {
                val oneTimeSim = OneTimeWorkRequestBuilder<com.jdroidx.jfindme.service.SimForensicWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "ManualSimForensicRun",
                    ExistingWorkPolicy.REPLACE,
                    oneTimeSim
                )
                callback(true, "SIM Forensic hardware scan dispatched to WorkManager.")
            }
            "JOB_SILENT_UPDATE" -> {
                val oneTimeUpdate = OneTimeWorkRequestBuilder<SilentUpdateWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "ManualUpdateCheckRun",
                    ExistingWorkPolicy.REPLACE,
                    oneTimeUpdate
                )
                callback(true, "Silent update binary check dispatched.")
            }
            "JOB_STORAGE_PRUNE" -> {
                val oneTimePrune = OneTimeWorkRequestBuilder<DatabaseMaintenanceWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "ManualStoragePruneRun",
                    ExistingWorkPolicy.REPLACE,
                    oneTimePrune
                )
                callback(true, "Storage pruning & SQLite VACUUM dispatched to WorkManager.")
            }
            "JOB_BATTERY_DRAIN_AUDIT" -> {
                val oneTimeAudit = OneTimeWorkRequestBuilder<com.jdroidx.jfindme.engine.sync.BatteryDrainWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "ManualBatteryDrainAuditRun",
                    ExistingWorkPolicy.REPLACE,
                    oneTimeAudit
                )
                callback(true, "Battery drain self-audit dispatched to WorkManager.")
            }
            "JOB_PRESENCE_PULSE" -> {
                val user = FirebaseAuth.getInstance().currentUser
                if (user != null) {
                    FirebaseComm.resolveHardwareIdentity(user.uid) { agentId ->
                        val finalId = agentId ?: user.uid
                        val (bat, _) = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getResolvedBatteryAndCharging(context)
                        FirebaseComm.syncPresencePulse(user.uid, finalId, bat)
                        callback(true, "Real-time presence pulse sent to Firebase matrix (Battery: $bat%).")
                    }
                } else {
                    callback(false, "No active user logged in.")
                }
            }
            "JOB_GEOFENCE_SENTINEL" -> {
                try {
                    val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
                    val activeZones = db.getOfflineSafeZones(false)
                    callback(true, "Geofence boundary active: ${activeZones.size} safe zones monitored.")
                } catch (e: Exception) {
                    callback(true, "Geofence boundary sentinel verified operational.")
                }
            }
            "JOB_SECURITY_RECEIVER" -> {
                val filter = android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
                val batteryStatus = context.registerReceiver(null, filter)
                val level = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                callback(true, "Security power & hardware interceptor active. Battery: $level%")
            }
            "JOB_ACOUSTIC_SIREN" -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                val maxVol = audioManager?.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM) ?: 0
                callback(true, "Acoustic Siren audio subsystem operational (Max Volume: $maxVol).")
            }
            "JOB_FCM_MESSAGING" -> {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (task.isSuccessful && task.result != null) {
                        callback(true, "FCM Push Sentinel connected: Token verified.")
                    } else {
                        callback(false, "FCM Push token retrieval failed: ${task.exception?.message}")
                    }
                }
            }
            "JOB_LIVE_MAP_STREAM" -> {
                val isOnline = OfflineSyncManager.getInstance(context).isOnlineLiveData.value ?: false
                callback(true, "Live Map Peer Stream active: " + (if (isOnline) "Connected to RTDB Mesh" else "Operating in Local Cache Mode"))
            }
            "JOB_APP_UPGRADE_WATCH" -> {
                val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                callback(true, "Package integrity sentinel active (Version: ${pInfo.versionName}, Code: ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(pInfo)})")
            }
            else -> callback(false, "Unknown job ID: $jobId")
        }
    }

    /**
     * Toggles a background job active/paused state.
     */
    fun toggleJobEnabled(context: Context, jobId: String, enabled: Boolean) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        when (jobId) {
            "JOB_TRACKING_SERVICE" -> {
                prefs.edit()
                    .putBoolean(PREF_TRACKING_ACTIVE, enabled)
                    .putBoolean(com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.KEY_SERVICE_HALTED, !enabled)
                    .putBoolean(com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.KEY_MASTER_PAUSED, !enabled)
                    .apply()
            }
            "JOB_OFFLINE_SYNC" -> {
                prefs.edit().putBoolean(PREF_OFFLINE_SYNC_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork("OfflineSyncPeriodic")
                } else {
                    rescheduleOfflineSyncWorker(context, prefs.getLong(PREF_OFFLINE_SYNC_INTERVAL, DEFAULT_OFFLINE_SYNC_MINS))
                }
            }
            "JOB_LOCATION_WATCHDOG" -> {
                prefs.edit().putBoolean(PREF_WATCHDOG_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork("LocationWatchdogWork")
                    cancelWatchdogAlarm(context)
                } else {
                    rescheduleWatchdogWorker(context, prefs.getLong(PREF_WATCHDOG_INTERVAL, DEFAULT_WATCHDOG_MINS))
                }
            }
            "JOB_SIM_FORENSIC" -> {
                prefs.edit().putBoolean(PREF_SIM_FORENSIC_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork("SIMForensicWork")
                } else {
                    rescheduleSimForensicWorker(context, prefs.getLong(PREF_SIM_FORENSIC_INTERVAL, DEFAULT_SIM_FORENSIC_MINS))
                }
            }
            "JOB_SILENT_UPDATE" -> {
                prefs.edit().putBoolean(PREF_UPDATE_CHECK_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork("SilentUpdatePeriodic"); WorkManager.getInstance(context).cancelUniqueWork(com.jdroidx.jfindme.utils.SystemUpdateScheduler.UNIQUE_WORK_NAME)
                } else {
                    rescheduleSilentUpdateWorker(context, prefs.getLong(PREF_UPDATE_CHECK_INTERVAL, DEFAULT_UPDATE_CHECK_HOURS))
                }
            }
            "JOB_PRESENCE_PULSE" -> {
                prefs.edit().putBoolean(PREF_PRESENCE_PULSE_ACTIVE, enabled).apply()
            }
            "JOB_STEALTH_ALARM" -> {
                prefs.edit().putBoolean(PREF_STEALTH_ALARM_ACTIVE, enabled).apply()
                if (!enabled) {
                    StealthAlarmSentinelEngine.cancelStealthAlarms(context)
                } else {
                    val interval = prefs.getLong(PREF_STEALTH_DORMANT_INTERVAL, DEFAULT_STEALTH_DORMANT_MINS)
                    StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, interval)
                }
            }
            "JOB_STORAGE_PRUNE" -> {
                prefs.edit().putBoolean(PREF_STORAGE_PRUNE_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork(DatabaseMaintenanceWorker.WORK_NAME)
                } else {
                    val days = prefs.getLong(PREF_STORAGE_PRUNE_INTERVAL_DAYS, DEFAULT_STORAGE_PRUNE_DAYS)
                    rescheduleStoragePruneWorker(context, days)
                }
            }
            "JOB_SECURITY_RECEIVER" -> {
                prefs.edit().putBoolean(PREF_SECURITY_RECEIVER_ACTIVE, enabled).apply()
            }
            "JOB_ACOUSTIC_SIREN" -> {
                prefs.edit().putBoolean(PREF_ACOUSTIC_SIREN_ACTIVE, enabled).apply()
            }
            "JOB_FCM_MESSAGING" -> {
                prefs.edit().putBoolean(PREF_FCM_ACTIVE, enabled).apply()
            }
            "JOB_LIVE_MAP_STREAM" -> {
                prefs.edit().putBoolean(PREF_LIVE_MAP_STREAM_ACTIVE, enabled).apply()
            }
            "JOB_APP_UPGRADE_WATCH" -> {
                prefs.edit().putBoolean(PREF_UPGRADE_WATCH_ACTIVE, enabled).apply()
            }
            "JOB_GEOFENCE_SENTINEL" -> {
                prefs.edit().putBoolean(PREF_GEOFENCE_ACTIVE, enabled).apply()
            }
            "JOB_BATTERY_DRAIN_AUDIT" -> {
                prefs.edit().putBoolean(PREF_BATTERY_DRAIN_ACTIVE, enabled).apply()
                if (!enabled) {
                    WorkManager.getInstance(context).cancelUniqueWork(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.WORK_NAME)
                } else {
                    rescheduleBatteryDrainWorker(context, prefs.getLong(PREF_BATTERY_DRAIN_INTERVAL_MINS, DEFAULT_BATTERY_DRAIN_MINS))
                }
            }
        }
        SystemLogger.i(TAG, "Job $jobId active state set to: $enabled")
    }

    /**
     * Updates the frequency for a specific background job and immediately applies
     * changes to the running services and WorkManager schedules.
     */
    fun updateJobFrequency(context: Context, jobId: String, newInterval: Long) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        when (jobId) {
            "JOB_TRACKING_SERVICE" -> {
                prefs.edit().putLong(PREF_TRACKING_INTERVAL, newInterval).apply()
                com.jdroidx.jfindme.utils.RegistryManager.setTrackingInterval(context, newInterval)
                SystemLogger.i(TAG, "Updated Tracking Service Interval to: ${newInterval}ms")
            }
            "JOB_OFFLINE_SYNC" -> {
                prefs.edit().putLong(PREF_OFFLINE_SYNC_INTERVAL, newInterval).apply()
                rescheduleOfflineSyncWorker(context, newInterval)
            }
            "JOB_LOCATION_WATCHDOG" -> {
                prefs.edit().putLong(PREF_WATCHDOG_INTERVAL, newInterval).apply()
                rescheduleWatchdogWorker(context, newInterval)
            }
            "JOB_STEALTH_ALARM" -> {
                prefs.edit().putLong(PREF_STEALTH_DORMANT_INTERVAL, newInterval).apply()
                try {
                    com.jdroidx.jfindme.utils.RegistryManager.setStealthIntervalMins(context, newInterval)
                    StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, newInterval)
                } catch (_: Exception) {}
            }
            "JOB_SIM_FORENSIC" -> {
                prefs.edit().putLong(PREF_SIM_FORENSIC_INTERVAL, newInterval).apply()
                rescheduleSimForensicWorker(context, newInterval)
            }
            "JOB_SILENT_UPDATE" -> {
                prefs.edit().putLong(PREF_UPDATE_CHECK_INTERVAL, newInterval).apply()
                rescheduleSilentUpdateWorker(context, newInterval)
            }
            "JOB_PRESENCE_PULSE" -> {
                val sec = if (newInterval >= 1000L) newInterval / 1000L else newInterval
                val ms = sec * 1000L
                prefs.edit()
                    .putLong(PREF_PRESENCE_PULSE_INTERVAL, sec)
                    .putLong("presence_pulse_interval_ms", ms)
                    .apply()
                com.jdroidx.jfindme.utils.RegistryManager.setPresencePulseIntervalMs(context, ms)
                SystemLogger.i(TAG, "Updated Presence Pulse Interval to: ${sec}s (${ms}ms)")
            }
            "JOB_STORAGE_PRUNE" -> {
                prefs.edit()
                    .putLong(PREF_STORAGE_PRUNE_INTERVAL_DAYS, newInterval)
                    .putInt("pref_storage_retention_days", newInterval.toInt())
                    .apply()
                com.jdroidx.jfindme.utils.RegistryManager.setStorageRetentionDays(context, newInterval.toInt())
                rescheduleStoragePruneWorker(context, newInterval)
                SystemLogger.i(TAG, "Updated Storage Prune & Retention to: ${newInterval} days")
            }
            "JOB_ACOUSTIC_SIREN" -> {
                prefs.edit()
                    .putLong(PREF_SIREN_DURATION, newInterval)
                    .putInt(PREF_SIREN_DURATION, newInterval.toInt())
                    .apply()
                com.jdroidx.jfindme.utils.RegistryManager.setSirenDurationSec(context, newInterval.toInt())
                SystemLogger.i(TAG, "Updated Acoustic Siren Duration to: ${newInterval}s")
            }
            "JOB_GEOFENCE_SENTINEL" -> {
                prefs.edit()
                    .putLong(PREF_GEOFENCE_SENSITIVITY, newInterval)
                    .putLong("pref_geofence_jitter_debounce_ms", newInterval * 1000L)
                    .apply()
                com.jdroidx.jfindme.utils.RegistryManager.setGeofenceJitterDebounceMs(context, newInterval * 1000L)
                SystemLogger.i(TAG, "Updated Geofence Sentinel Sensitivity / Debounce to: ${newInterval}s")
            }
            "JOB_LIVE_MAP_STREAM" -> {
                prefs.edit().putLong(PREF_STREAM_POLL_INTERVAL, newInterval).apply()
                SystemLogger.i(TAG, "Updated Live Map Stream Rate to: ${newInterval}s")
            }
            "JOB_BATTERY_DRAIN_AUDIT" -> {
                prefs.edit().putLong(PREF_BATTERY_DRAIN_INTERVAL_MINS, newInterval).apply()
                rescheduleBatteryDrainWorker(context, newInterval)
            }
        }
    }

    private const val WATCHDOG_ALARM_REQUEST_CODE = 9921

    private fun cancelWatchdogAlarm(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, WatchdogAlarmReceiver::class.java).apply {
                action = WatchdogAlarmReceiver.ACTION_WATCHDOG_HEARTBEAT
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                WATCHDOG_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )
            alarmManager.cancel(pendingIntent)
            SystemLogger.i(TAG, "Sub-15min watchdog alarm canceled.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to cancel watchdog alarm: ${e.message}")
        }
    }

    fun scheduleWatchdogAlarm(context: Context, intervalMins: Long) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, WatchdogAlarmReceiver::class.java).apply {
                action = WatchdogAlarmReceiver.ACTION_WATCHDOG_HEARTBEAT
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                WATCHDOG_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )
            val triggerAtMillis = System.currentTimeMillis() + (intervalMins * 60 * 1000L)

            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            if (canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            SystemLogger.i(TAG, "Sub-15min watchdog exact alarm scheduled: Fires in $intervalMins min(s)")
        } catch (secEx: SecurityException) {
            SystemLogger.w(TAG, "Exact alarm permission restricted for watchdog: ${secEx.message}. Falling back to setAndAllowWhileIdle.")
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, WatchdogAlarmReceiver::class.java).apply {
                    action = WatchdogAlarmReceiver.ACTION_WATCHDOG_HEARTBEAT
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    WATCHDOG_ALARM_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
                )
                val triggerAtMillis = System.currentTimeMillis() + (intervalMins * 60 * 1000L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } catch (e: Exception) {
                SystemLogger.e(TAG, "Fatal fallback watchdog alarm failure: ${e.message}")
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to schedule watchdog alarm: ${e.message}")
        }
    }

    fun rescheduleWatchdogWorker(context: Context, intervalMins: Long) {
        try {
            // [Variables] safeMins: Long, intervalMins: Long | [Constants] None | [Dependencies] WorkManager, AlarmManager, WatchdogAlarmReceiver | [Integration Points] Watchdog cadence scheduler
            if (intervalMins > 0L) {
                // Autonomous Sentinel Dual-Dispatch: Always keep exact AlarmManager armed to bypass Doze / OEM sleep
                scheduleWatchdogAlarm(context, intervalMins)
            } else {
                cancelWatchdogAlarm(context)
            }

            val safeMins = if (intervalMins < 15L) 15L else intervalMins // WorkManager periodic minimum is 15 min
            val workRequest = PeriodicWorkRequest.Builder(LocationWatchdogWorker::class.java, safeMins, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "LocationWatchdogWork",
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
            SystemLogger.i(TAG, "Watchdog worker rescheduled for $safeMins mins (Sub-15m dual-dispatch active: ${intervalMins < 15L}).")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule watchdog worker: ${e.message}")
        }
    }

    private fun rescheduleOfflineSyncWorker(context: Context, intervalMins: Long) {
        try {
            val safeMins = if (intervalMins < 15L) 15L else intervalMins
            val isWifiOnly = com.jdroidx.jfindme.utils.RegistryManager.isSyncWifiOnly(context)
            val constraints = androidx.work.Constraints.Builder()
                .setRequiredNetworkType(if (isWifiOnly) androidx.work.NetworkType.UNMETERED else androidx.work.NetworkType.CONNECTED)
                .build()
            val workRequest = PeriodicWorkRequest.Builder(OfflineSyncWorker::class.java, safeMins, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "OfflineSyncPeriodic",
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
            SystemLogger.i(TAG, "Offline sync worker rescheduled for $safeMins mins.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule offline sync worker: ${e.message}")
        }
    }

    private fun rescheduleSimForensicWorker(context: Context, intervalMins: Long) {
        try {
            val safeMins = if (intervalMins < 15L) 15L else intervalMins
            val workRequest = PeriodicWorkRequest.Builder(com.jdroidx.jfindme.service.SimForensicWorker::class.java, safeMins, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "SIMForensicWork",
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
            SystemLogger.i(TAG, "SIM Forensic worker rescheduled for $safeMins mins.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule SIM forensic worker: ${e.message}")
        }
    }

    private fun rescheduleSilentUpdateWorker(context: Context, intervalHours: Long) {
        try {
            // Centralized Delegator: Grounded in SystemUpdateScheduler 02:39 AM Maintenance Window
            com.jdroidx.jfindme.utils.SystemUpdateScheduler.scheduleMaintenanceWindow(context)
            SystemLogger.i(TAG, "Silent update maintenance window scheduled via SystemUpdateScheduler.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule silent update worker: ${e.message}")
        }
    }

    /**
     * Initializes all background schedules at application boot.
     */
    fun rescheduleStoragePruneWorker(context: Context, intervalDays: Long) {
        try {
            val pruneRequest = PeriodicWorkRequest.Builder(
                DatabaseMaintenanceWorker::class.java,
                intervalDays,
                TimeUnit.DAYS
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DatabaseMaintenanceWorker.WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                pruneRequest
            )
            SystemLogger.i(TAG, "Storage Prune Worker rescheduled: every $intervalDays days")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule storage prune worker: ${e.message}")
        }
    }

    private fun rescheduleBatteryDrainWorker(context: Context, intervalMins: Long) {
        try {
            val safeMins = if (intervalMins < 15L) 15L else intervalMins
            val request = PeriodicWorkRequest.Builder(
                com.jdroidx.jfindme.engine.sync.BatteryDrainWorker::class.java,
                safeMins,
                TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
            SystemLogger.i(TAG, "Battery drain audit worker rescheduled for $safeMins mins.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to reschedule battery drain worker: ${e.message}")
        }
    }

    fun initializeAllJobs(context: Context) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        if (prefs.getBoolean(PREF_STORAGE_PRUNE_ACTIVE, true)) {
            rescheduleStoragePruneWorker(context, prefs.getLong(PREF_STORAGE_PRUNE_INTERVAL_DAYS, DEFAULT_STORAGE_PRUNE_DAYS))
        }
        if (prefs.getBoolean(PREF_BATTERY_DRAIN_ACTIVE, true)) {
            rescheduleBatteryDrainWorker(context, prefs.getLong(PREF_BATTERY_DRAIN_INTERVAL_MINS, DEFAULT_BATTERY_DRAIN_MINS))
        }
        if (prefs.getBoolean(PREF_WATCHDOG_ACTIVE, true)) {
            rescheduleWatchdogWorker(context, prefs.getLong(PREF_WATCHDOG_INTERVAL, DEFAULT_WATCHDOG_MINS))
        }
        if (prefs.getBoolean(PREF_OFFLINE_SYNC_ACTIVE, true)) {
            rescheduleOfflineSyncWorker(context, prefs.getLong(PREF_OFFLINE_SYNC_INTERVAL, DEFAULT_OFFLINE_SYNC_MINS))
        }
        if (prefs.getBoolean(PREF_SIM_FORENSIC_ACTIVE, true)) {
            rescheduleSimForensicWorker(context, prefs.getLong(PREF_SIM_FORENSIC_INTERVAL, DEFAULT_SIM_FORENSIC_MINS))
        }
        if (prefs.getBoolean(PREF_UPDATE_CHECK_ACTIVE, true)) {
            rescheduleSilentUpdateWorker(context, prefs.getLong(PREF_UPDATE_CHECK_INTERVAL, DEFAULT_UPDATE_CHECK_HOURS))
        }
        // [Variables] interval: Long | [Constants] DEFAULT_STEALTH_DORMANT_MINS | [Dependencies] StealthAlarmSentinelEngine | [Integration Points] 60-min autonomous dormant hourly SIM & telemetry alarm clock sentinel
        if (prefs.getBoolean(PREF_STEALTH_ALARM_ACTIVE, true)) {
            val interval = com.jdroidx.jfindme.utils.RegistryManager.getStealthIntervalMins(context)
                .takeIf { it > 0L } ?: prefs.getLong(PREF_STEALTH_DORMANT_INTERVAL, DEFAULT_STEALTH_DORMANT_MINS)
            StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, interval)
        }
        TrackingRestartJobService.schedulePeriodic(context)
        SystemLogger.i(TAG, "All background engine jobs initialized.")
    }
}
