package com.jdroidx.jfindme.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Tasks
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.engine.location.CellTowerSentinel
import com.jdroidx.jfindme.engine.location.GeohashHelper
import com.jdroidx.jfindme.engine.sync.TelemetryFailoverRouter
import com.jdroidx.jfindme.receiver.StealthAlarmReceiver
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * ⏰ StealthAlarmSentinelEngine (20-Year Enterprise Architecture)
 *
 * Implements the "Alarm Buzz" autonomous background wake pattern.
 * Uses AlarmManager.setAlarmClock() to break through aggressive OEM task killers
 * (Samsung OneUI, Xiaomi HyperOS, Vivo OriginOS, Oppo ColorOS) with minimal battery footprint.
 *
 * [Variables]
 * - intervalMins: Active dormant schedule cadence (Default: 60 mins)
 * - wakeLock: PowerManager.PARTIAL_WAKE_LOCK with strict 120s safety cutoff
 * - resolvedLat, resolvedLng: Spatial coordinates (fused or SQLite fallback)
 * - fallbackPayload: Map containing cellular baseband telemetry when GPS is denied
 *
 * [Constants]
 * - TAG = "StealthAlarmSentinel"
 * - STEALTH_ALARM_REQ_CODE = 8801
 * - WAKELOCK_TAG = "jFindMe:StealthAlarmSentinelWakeLock"
 * - WAKELOCK_TIMEOUT_MS = 120_000L
 *
 * [Dependencies]
 * - android.app.AlarmManager
 * - com.jdroidx.jfindme.engine.location.CellTowerSentinel
 * - com.jdroidx.jfindme.engine.sync.TelemetryFailoverRouter
 * - com.jdroidx.jfindme.data.remote.FirebaseComm
 *
 * [Integration Points]
 * - StealthAlarmReceiver.kt: Receives ACTION_STEALTH_PULSE
 * - DatabaseHelper.kt: stealth_schedule_config table & security_audit_log
 * - SecurityReceiver.kt: Re-arms on boot/unlock and fast-fails on GPS toggle
 * - Firebase RTDB: /devices/{agentId}/telemetry & /devices/{agentId}/device/live
 */
object StealthAlarmSentinelEngine {

    private const val TAG = "StealthAlarmSentinel"
    private const val STEALTH_ALARM_REQ_CODE = 8801
    private const val WAKELOCK_TAG = "jFindMe:StealthAlarmSentinelWakeLock"
    private const val WAKELOCK_TIMEOUT_MS = 15_000L // 15s safety cutoff to prevent phantom battery drain
    const val PREF_LAST_ONLINE_PING_EPOCH = "pref_last_online_ping_epoch"

    /**
     * Checks if the last online telemetry ping is older than the configured stealth interval (default 60 min).
     * If overdue (e.g., device slept 3-4+ hours or days and just woke up with connectivity), fires immediately.
     * Otherwise skips to prevent duplicate wakeups and OEM battery-killer flags.
     */
    @JvmStatic
    fun triggerCatchUpIfOverdue(context: Context, source: String) {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_decommissioned_by_admin", false) ||
            prefs.getBoolean("pref_service_halted", false) ||
            !RegistryManager.isWakeupCatchupEnabled(appContext)) {
            return
        }
        val intervalMins = RegistryManager.getStealthIntervalMins(appContext)
            .takeIf { it > 0 } ?: BackgroundJobManager.DEFAULT_STEALTH_DORMANT_MINS
        val intervalMs = intervalMins * 60_000L
        val lastPingEpoch = prefs.getLong(PREF_LAST_ONLINE_PING_EPOCH, 0L)
        val now = System.currentTimeMillis()
        val elapsedMs = now - lastPingEpoch

        if (lastPingEpoch == 0L || elapsedMs >= intervalMs) {
            SystemLogger.i(TAG, "[$source] Catch-Up Ping TRIGGERED (elapsed=${elapsedMs / 60_000L}m >= threshold=${intervalMins}m).")
            executeStealthPulseWithWakeLock(appContext) {}
        } else {
            val remainingMins = ((intervalMs - elapsedMs) / 60_000L).coerceAtLeast(1L)
            SystemLogger.d(TAG, "[$source] Catch-Up Ping SKIPPED (elapsed=${elapsedMs / 60_000L}m < ${intervalMins}m). Next in ~${remainingMins}m.")
        }
    }

    @JvmStatic
    fun scheduleNextStealthPulse(context: Context, customIntervalMins: Long = 0L) {
        val appContext = context.applicationContext ?: context
        // 🛡️ DECOMMISSION GATE: If device was decommissioned by admin, cancel alarms and abort
        try {
            val regPrefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            if (regPrefs.getBoolean("is_decommissioned_by_admin", false)) {
                SystemLogger.w(TAG, "Device marked as DECOMMISSIONED by Admin. Cancelling stealth alarms.")
                cancelStealthAlarms(appContext)
                return
            }
        } catch (_: Exception) { }

        val repo = DeviceRepository.getInstance(appContext)
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = pm?.isPowerSaveMode ?: false
        val isChildMode = RegistryManager.isChildWardMode(appContext)

        // 🧸 PRIME OBJECTIVE: When app is off or in battery saver mode, guarantee 15-minute stealth cadence for child protection
        val intervalMins = if (customIntervalMins > 0) {
            customIntervalMins
        } else if (isChildMode || isPowerSave) {
            RegistryManager.getStealthChildPowerSaveMins(appContext)
        } else {
            repo.getStealthIntervalMins().takeIf { it > 0 } ?: BackgroundJobManager.DEFAULT_STEALTH_DORMANT_MINS
        }

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return

        val intent = Intent(appContext, StealthAlarmReceiver::class.java).apply {
            action = StealthAlarmReceiver.ACTION_STEALTH_PULSE
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            STEALTH_ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAtMillis = System.currentTimeMillis() + (intervalMins * 60 * 1000L)

        try {
            com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.scheduleExactAlarmCompat(
                alarmManager,
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
                appContext
            )

            appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                .edit()
                .putLong("pref_next_stealth_alarm_epoch", triggerAtMillis)
                .apply()
        } catch (secEx: Exception) {
            SystemLogger.e(TAG, "Alarm scheduling fallback: ${secEx.message}")
        }
    }

    @JvmStatic
    fun cancelStealthAlarms(context: Context) {
        try {
            val appContext = context.applicationContext ?: context
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(appContext, StealthAlarmReceiver::class.java).apply {
                action = StealthAlarmReceiver.ACTION_STEALTH_PULSE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                STEALTH_ALARM_REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
            SystemLogger.i(TAG, "Stealth alarm pulse canceled successfully.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to cancel stealth alarm: ${e.message}")
        }
    }

    @JvmStatic
    fun executeStealthPulseWithWakeLock(context: Context, onComplete: () -> Unit) {
        val appContext = context.applicationContext ?: context
        // 🛡️ DECOMMISSION GATE: If device was decommissioned by admin, suppress wake lock and pulse
        try {
            val regPrefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            if (regPrefs.getBoolean("is_decommissioned_by_admin", false)) {
                SystemLogger.w(TAG, "Device marked as DECOMMISSIONED by Admin. Skipping stealth pulse.")
                cancelStealthAlarms(appContext)
                onComplete()
                return
            }
        } catch (_: Exception) { }

        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG)?.apply {
            setReferenceCounted(false)
            acquire(WAKELOCK_TIMEOUT_MS)
        }

        SystemLogger.i(TAG, "WakeLock acquired. Executing autonomous cellular/telemetry pulse...")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = DeviceRepository.getInstance(appContext)
                val hwId = DeviceIdentityHelper.getHardwareUid(appContext)
                val agentId = DeviceIdentityHelper.getOrGenerateAgentId(appContext)
                val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val forensicTs = FirebaseComm.getForensicTimestamp(now)

                // 1. Proactively extract cellular tower hardware info (even if GPS is disabled by kid)
                val cellData = CellTowerSentinel.extractServingCellInfo(appContext)
                SystemLogger.d(TAG, "Stealth SIM Harvest: op=${cellData.operator}, mcc=${cellData.mcc}, mnc=${cellData.mnc}, lac=${cellData.lac}, cid=${cellData.cid}")

                repo.logSimTransaction(
                    cellData.slot,
                    cellData.mcc,
                    cellData.mnc,
                    cellData.lac,
                    cellData.cid,
                    0.0,
                    0.0,
                    "STEALTH_ALARM_PULSE"
                )

                // 2. Unified Location Acquisition (10s Tier 1 -> 3s Tier 2 -> Tier 3 Cell Anchor)
                val acq = com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.acquireWithFallback(
                    context = appContext,
                    priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    freshTimeoutSec = 10L,
                    cacheTimeoutSec = 3L
                )
                val resolvedLoc = acq.location
                val resolvedLat = resolvedLoc?.latitude ?: 0.0
                val resolvedLng = resolvedLoc?.longitude ?: 0.0

                if (resolvedLoc != null && (resolvedLat != 0.0 || resolvedLng != 0.0)) {
                    val userLoc = com.jdroidx.jfindme.data.model.UserLocationFactory.buildFromLocation(
                        context = appContext,
                        location = resolvedLoc,
                        agentId = agentId,
                        applyPrivacyPerturbation = true,
                        timestampMs = now
                    )
                    val result = TelemetryFailoverRouter.dispatchLocationWithFailover(appContext, userLoc)
                    SystemLogger.i(TAG, "Stealth Telemetry Dispatched (${acq.sourceTier}): [${result.routeLabel}] - ${result.detailMessage}")
                    prefs.edit().putLong(PREF_LAST_ONLINE_PING_EPOCH, System.currentTimeMillis()).apply()
                } else {
                    com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.dispatchCellularOnlyHeartbeat(
                        appContext, agentId, cellData, "TIER_3_CELLULAR_TOWER"
                    )
                    prefs.edit().putLong(PREF_LAST_ONLINE_PING_EPOCH, System.currentTimeMillis()).apply()
                }

                repo.logSecurityEvent("STEALTH_PULSE_SUCCESS", "Alarm pulse executed successfully. Route: ${cellData.operator}", "INFO")

                // 🛡️ Schedule On/Off Catch-Up: Check pending DEVICE_SYNC commands even if TrackingService was killed
                try {
                    if (agentId.isNotBlank() && FirebaseComm.isAuthenticated()) {
                        val cmdSnap = Tasks.await(FirebaseComm.getDeviceRef(agentId).child("commands").get(), 5, TimeUnit.SECONDS)
                        TrackingService.processIncomingDeviceSyncSnapshot(appContext, agentId, cmdSnap)
                        val remoteCmdSnap = Tasks.await(FirebaseComm.getDeviceRef(agentId).child("device").child("remote_command").get(), 5, TimeUnit.SECONDS)
                        TrackingService.processIncomingDeviceSyncSnapshot(appContext, agentId, remoteCmdSnap)
                    }
                } catch (_: Exception) {}

            } catch (e: Exception) {
                SystemLogger.e(TAG, "Error during stealth pulse: ${e.message}", e)
            } finally {
                if (wakeLock?.isHeld == true) {
                    try {
                        wakeLock.release()
                        SystemLogger.i(TAG, "WakeLock released cleanly. Device returning to sleep.")
                    } catch (_: Exception) {}
                }
                // Schedule next exact alarm
                scheduleNextStealthPulse(appContext)
                onComplete()
            }
        }
    }
}
