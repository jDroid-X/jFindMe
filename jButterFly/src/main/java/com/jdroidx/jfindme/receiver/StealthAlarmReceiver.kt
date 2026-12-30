package com.jdroidx.jfindme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jdroidx.jfindme.service.StealthAlarmSentinelEngine
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * ⏰ StealthAlarmReceiver: System-Level BroadcastReceiver for Scheduled Alarm Clock Pulses
 *
 * Catches ACTION_STEALTH_PULSE fired by AlarmManager.setAlarmClock() and executes
 * the autonomous 90-second background telemetry pulse.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "StealthAlarmReceiver"
 * [Dependencies]       : BroadcastReceiver, Context, Intent
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
class StealthAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_STEALTH_PULSE = "com.jdroidx.jfindme.ACTION_STEALTH_PULSE"
        private const val TAG = "StealthAlarmReceiver"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return

        when (intent.action) {
            ACTION_STEALTH_PULSE -> {
                // 🔋 ZERO-REDUNDANCY BATTERY GUARD: Suppress ONLY when TrackingService is alive, ticking (<15m),
                // AND a real online telemetry ACK landed within 15m (prevents silent blind spots on flaky cellular).
                val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                val lastOnlineAck = prefs.getLong(StealthAlarmSentinelEngine.PREF_LAST_ONLINE_PING_EPOCH, 0L)
                val ackFreshWindowMs = com.jdroidx.jfindme.utils.RegistryManager.getOnlineAckFreshMins(context) * 60_000L
                val ackFresh = lastOnlineAck > 0L && (System.currentTimeMillis() - lastOnlineAck) < ackFreshWindowMs
                if (WatchdogAlarmReceiver.isTrackingServiceHealthy(context) && ackFresh) {
                    SystemLogger.d(TAG, "Suppressed redundant StealthAlarm pulse (TrackingService healthy & online ACK fresh).")
                    StealthAlarmSentinelEngine.scheduleNextStealthPulse(context)
                    return
                }
                SystemLogger.i(TAG, "⏰ ACTION_STEALTH_PULSE received! Initiating stealth telemetry cycle.")
                val pendingResult = goAsync()
                val finished = java.util.concurrent.atomic.AtomicBoolean(false)
                StealthAlarmSentinelEngine.executeStealthPulseWithWakeLock(context) {
                    if (finished.compareAndSet(false, true)) {
                        try {
                            pendingResult.finish()
                        } catch (e: Exception) {
                            SystemLogger.w(TAG, "Error finishing async broadcast: ${e.message}")
                        }
                    }
                }
            }
            "com.jdroidx.jfindme.action.MAINTENANCE_WAKEUP" -> {
                SystemLogger.i(TAG, "⏰ MAINTENANCE_WAKEUP received! Punching Doze for 02:39 AM maintenance window.")
                com.jdroidx.jfindme.utils.SystemUpdateScheduler.triggerImmediateMaintenance(context)
            }
        }
    }
}

