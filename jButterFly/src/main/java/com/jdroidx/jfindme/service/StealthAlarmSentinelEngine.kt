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
 * - WAKELOCK_TIMEOUT_MS = 28_000L (covers 10s fresh + 3s cache + network I/O + 2x5s command catch-up)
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
    private const val WAKELOCK_TIMEOUT_MS = 28_000L // Safety cutoff aligned with worst-case acquisition + RTDB catch-up budget
    const val PREF_LAST_ONLINE_PING_EPOCH = "pref_last_online_ping_epoch"

    /**
     * SSOT effective stealth interval resolver:
     * - ChildWardMode or PowerSave -> getStealthChildPowerSaveMins() (default 15m)
     * - TrackingService dead/stale -> caps interval at getStealthChildPowerSaveMins() (15m)
     *   so Android 14+ FGS kills never regress into a 60-minute blind spot.
     * - Otherwise -> configured stealth interval (DB/RegistryManager).
     */
    @JvmStatic
    private fun resolveEffectiveIntervalMins(context: Context): Long {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = pm?.isPowerSaveMode ?: false
        val isChildMode = RegistryManager.isChildWardMode(context)
        val fastGuardMins = RegistryManager.getStealthChildPowerSaveMins(context)
            .takeIf { it > 0L } ?: 15L
        if (isChildMode || isPowerSave) return fastGuardMins

        val configuredMins = RegistryManager.getStealthIntervalMins(context)
            .takeIf { it > 0L } ?: BackgroundJobManager.DEFAULT_STEALTH_DORMANT_MINS
        val isServiceHealthy = com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver.isTrackingServiceHealthy(context)
        return if (!isServiceHealthy) minOf(configuredMins, fastGuardMins) else configuredMins
    }

    /**
     * Checks if the last online telemetry ping is older than the effective stealth interval.
     * If overdue (e.g., device slept 3-4+ hours or days and just woke up with connectivity), fires immediately.
     * Otherwise skips to prevent duplicate wakeups and OEM battery-killer flags.
     */
    @JvmStatic
    @JvmOverloads
    fun triggerCatchUpIfOverdue(context: Context, source: String, onComplete: () -> Unit = {}) {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(appContext)
        if (!eligibility.canExecutePing ||
            !RegistryManager.isWakeupCatchupEnabled(appContext)) {
            onComplete()
            return
        }
        val intervalMins = resolveEffectiveIntervalMins(appContext)
        val intervalMs = intervalMins * 60_000L
        val lastPingEpoch = prefs.getLong(PREF_LAST_ONLINE_PING_EPOCH, 0L)
        val now = System.currentTimeMillis()
        val elapsedMs = now - lastPingEpoch

        if (lastPingEpoch == 0L || elapsedMs >= intervalMs) {
            SystemLogger.i(TAG, "[$source] Catch-Up Ping TRIGGERED (elapsed=${elapsedMs / 60_000L}m >= threshold=${intervalMins}m).")
            executeStealthPulseWithWakeLock(appContext, onComplete)
        } else {
            val remainingMins = ((intervalMs - elapsedMs) / 60_000L).coerceAtLeast(1L)
            SystemLogger.d(TAG, "[$source] Catch-Up Ping SKIPPED (elapsed=${elapsedMs / 60_000L}m < ${intervalMins}m). Next in ~${remainingMins}m.")
            onComplete()
        }
    }

    @JvmStatic
    fun scheduleNextStealthPulse(context: Context, customIntervalMins: Long = 0L) {
        val appContext = context.applicationContext ?: context
        // 🛡️ UNIFIED ELIGIBILITY GATE: Cancel alarms when decommissioned or master-paused
        try {
            val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(appContext)
            if (!eligibility.canRunService) {
                SystemLogger.w(TAG, "Cancelling stealth alarms (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}).")
                cancelStealthAlarms(appContext)
                return
            }
        } catch (_: Exception) { }

        // 🧸 PRIME OBJECTIVE: When app is off/stale or in battery saver mode, cap cadence via SSOT resolver
        val intervalMins = if (customIntervalMins > 0) {
            customIntervalMins
        } else {
            resolveEffectiveIntervalMins(appContext)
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
        val completed = java.util.concurrent.atomic.AtomicBoolean(false)
        val completeOnce = {
            if (completed.compareAndSet(false, true)) {
                onComplete()
            }
        }
        // 🛡️ UNIFIED ELIGIBILITY GATE: Suppress wake lock and pulse when decommissioned, master-paused, or Ghost Mode
        try {
            val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(appContext)
            if (!eligibility.canExecutePing) {
                SystemLogger.w(TAG, "Skipping stealth pulse (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}, ghost=${eligibility.isGhostMode}).")
                if (!eligibility.canRunService) cancelStealthAlarms(appContext)
                completeOnce()
                return
            }
        } catch (_: Exception) { }

        val wakeLockTimeoutMs = RegistryManager.getStealthWakeLockTimeoutMs(appContext)
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG)?.apply {
            setReferenceCounted(false)
            acquire(wakeLockTimeoutMs)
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
                } else {
                    com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.dispatchCellularOnlyHeartbeat(
                        appContext, agentId, cellData, "TIER_3_CELLULAR_TOWER"
                    )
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
                completeOnce()
            }
        }
    }
}
