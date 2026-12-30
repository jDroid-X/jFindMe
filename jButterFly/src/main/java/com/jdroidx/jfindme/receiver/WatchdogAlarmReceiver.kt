package com.jdroidx.jfindme.receiver

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.jdroidx.jfindme.service.TrackingService
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * 🐕 WatchdogAlarmReceiver: Self-Healing Sentinel for TrackingService
 * Prevents silent terminations from OEM battery killers and Doze mode restrictions.
 */
class WatchdogAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "WatchdogAlarmReceiver"
        const val ACTION_WATCHDOG_HEARTBEAT = "com.jdroidx.jfindme.action.WATCHDOG_HEARTBEAT"

        private fun getServiceStaleMs(context: Context): Long {
            return com.jdroidx.jfindme.utils.RegistryManager.getOnlineAckFreshMins(context) * 60_000L
        }

        @JvmStatic
        fun isTrackingServiceRunning(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            @Suppress("DEPRECATION")
            val runningServices = am.getRunningServices(Int.MAX_VALUE)
            for (service in runningServices) {
                if (TrackingService::class.java.name == service.service.className) {
                    return true
                }
            }
            return false
        }

        /**
         * Combines OS service presence check with in-process liveness heartbeat (#13).
         * Returns false if the service is dead OR if its loop/callbacks have been silent > 15m.
         */
        @JvmStatic
        fun isTrackingServiceHealthy(context: Context): Boolean {
            if (!isTrackingServiceRunning(context)) return false
            val lastTick = TrackingService.lastServiceTickEpoch
            // Never assume a service that has not ticked yet is healthy; allow fallback pulses to run.
            if (lastTick <= 0L) return false
            return (System.currentTimeMillis() - lastTick) < getServiceStaleMs(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        SystemLogger.i(TAG, "Watchdog heartbeat check triggered.")
        
        // 🛡️ UNIFIED ELIGIBILITY GATE: Suppress resurrection when decommissioned or master-paused
        try {
            val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(context)
            if (!eligibility.canRunService) {
                SystemLogger.w(TAG, "Watchdog skipping resurrection (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}).")
                return
            }
        } catch (_: Exception) { }

        val pendingResult = goAsync()
        val pendingFinished = java.util.concurrent.atomic.AtomicBoolean(false)
        var asyncPulseDispatched = false
        val finishPending = {
            if (pendingFinished.compareAndSet(false, true)) {
                try { pendingResult.finish() } catch (_: Exception) {}
            }
        }

        val isRunning = isTrackingServiceRunning(context)
        if (!isRunning) {
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val lastAckEpoch = prefs.getLong(com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.PREF_LAST_ONLINE_PING_EPOCH, 0L)
            val ackStaleMs = if (lastAckEpoch <= 0L) Long.MAX_VALUE else (System.currentTimeMillis() - lastAckEpoch)
            val ackFreshMins = com.jdroidx.jfindme.utils.RegistryManager.getOnlineAckFreshMins(context)
            val serviceStaleMs = ackFreshMins * 60_000L
            val fallbackStealthMins = com.jdroidx.jfindme.utils.RegistryManager.getStealthChildPowerSaveMins(context)
            val isAckStale = ackStaleMs >= serviceStaleMs
            if (isAckStale) {
                SystemLogger.w(TAG, "TrackingService DEAD & last online ACK stale (${if (lastAckEpoch <= 0L) "never" else "${ackStaleMs / 60_000L}m"}). Forcing immediate stealth pulse.")
                try {
                    asyncPulseDispatched = true
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.executeStealthPulseWithWakeLock(context) { finishPending() }
                } catch (stealthEx: Exception) {
                    SystemLogger.e(TAG, "Watchdog immediate stealth pulse error: ${stealthEx.message}")
                    finishPending()
                }
            } else {
                SystemLogger.w(TAG, "TrackingService DEAD but ACK fresh (${ackStaleMs / 60_000L}m < ${ackFreshMins}m). Checking stealth catch-up & reviving service...")
                try {
                    asyncPulseDispatched = true
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.triggerCatchUpIfOverdue(context, "WATCHDOG") { finishPending() }
                } catch (stealthEx: Exception) {
                    SystemLogger.e(TAG, "Watchdog stealth pulse fallback error: ${stealthEx.message}")
                    finishPending()
                }
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val serviceIntent = Intent(context, TrackingService::class.java).apply {
                    action = TrackingService.ACTION_START_TRACKING
                }
                try {
                    com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.startForegroundServiceCompat(context, serviceIntent)
                    SystemLogger.i(TAG, "TrackingService successfully revived by Watchdog.")
                } catch (e: Exception) {
                    SystemLogger.e(TAG, "Watchdog failed to revive service: ${e.message}")
                    try {
                        if (!asyncPulseDispatched) {
                            asyncPulseDispatched = true
                            com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.executeStealthPulseWithWakeLock(context) { finishPending() }
                        }
                    } catch (_: Exception) { finishPending() }
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, fallbackStealthMins)
                }
            } else {
                // Android 14+ (API 34+): Do not restart location FGS from background receiver (OS strips location access).
                // Keep configurable recovery StealthAlarmSentinel cadence active instead.
                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, fallbackStealthMins)
            }
        } else if (!isTrackingServiceHealthy(context)) {
            SystemLogger.w(TAG, "TrackingService is running but stale (lastTick=${TrackingService.lastServiceTickEpoch}). Firing catch-up stealth pulse.")
            try {
                asyncPulseDispatched = true
                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.triggerCatchUpIfOverdue(context, "WATCHDOG_STALE") { finishPending() }
            } catch (stealthEx: Exception) {
                SystemLogger.e(TAG, "Watchdog stale pulse fallback error: ${stealthEx.message}")
                finishPending()
            }
        } else {
            SystemLogger.i(TAG, "TrackingService is healthy and active.")
        }

        // [Variables] intervalMins: Long, isWatchdogActive: Boolean | [Constants] PREF_WATCHDOG_INTERVAL, PREF_WATCHDOG_ACTIVE | [Dependencies] SharedPreferences, BackgroundJobManager | [Integration Points] Re-arms autonomous watchdog alarm
        try {
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val isWatchdogActive = prefs.getBoolean(com.jdroidx.jfindme.service.BackgroundJobManager.PREF_WATCHDOG_ACTIVE, true)
            val intervalMins = prefs.getLong(com.jdroidx.jfindme.service.BackgroundJobManager.PREF_WATCHDOG_INTERVAL, com.jdroidx.jfindme.service.BackgroundJobManager.DEFAULT_WATCHDOG_MINS)
            if (isWatchdogActive && intervalMins > 0L) {
                // 🔋 ZERO-CHURN ALARM RE-ARM: Re-arm AlarmManager alarm without churning WorkManager periodic queue
                com.jdroidx.jfindme.service.BackgroundJobManager.scheduleWatchdogAlarm(context, intervalMins)
            }
        } catch (_: Exception) { }

        if (!asyncPulseDispatched) {
            finishPending()
        }
    }
}
