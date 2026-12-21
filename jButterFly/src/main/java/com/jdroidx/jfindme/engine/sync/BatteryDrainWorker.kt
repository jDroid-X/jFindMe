package com.jdroidx.jfindme.engine.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * ============================================================================
 * [Variables]          : currentPct, isCharging, lastPct, lastEpoch, drainPerHr
 * [Constants]          : TAG, WORK_NAME, HIGH_DRAIN_THRESHOLD_PCT_PER_HR
 * [Dependencies]       : CoroutineWorker, DeviceIdentityHelper, RegistryManager, SystemLogger
 * [Integration Points] : BackgroundJobManager (JOB_BATTERY_DRAIN_AUDIT), LocationEngine
 * ============================================================================
 * BatteryDrainWorker: Periodic battery-per-hour self-audit & eco auto-throttle sentinel.
 * Measures discharging drain rate across intervals and flags high-drain conditions
 * before Android's App Standby / OEM power managers restrict background execution.
 */
class BatteryDrainWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "BatteryDrainWorker"
        const val WORK_NAME = "BatteryDrainAuditWork"
        const val PREF_LAST_PCT = "pref_bat_audit_last_pct"
        const val PREF_LAST_EPOCH = "pref_bat_audit_last_epoch"
        const val PREF_DRAIN_PER_HR = "pref_bat_audit_drain_per_hr"
        const val PREF_ECO_AUTO_THROTTLE = "pref_eco_auto_throttle"
        private const val HIGH_DRAIN_THRESHOLD_PCT_PER_HR = 12.0f
    }

    override suspend fun doWork(): Result {
        return try {
            val prefs = applicationContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val (currentPct, isCharging) = DeviceIdentityHelper.getResolvedBatteryAndCharging(applicationContext)
            val now = System.currentTimeMillis()
            val lastPct = prefs.getInt(PREF_LAST_PCT, -1)
            val lastEpoch = prefs.getLong(PREF_LAST_EPOCH, 0L)

            val editor = prefs.edit()
                .putLong("pref_last_run_JOB_BATTERY_DRAIN_AUDIT", now)

            if (isCharging) {
                SystemLogger.d(TAG, "Device charging ($currentPct%). Clearing eco auto-throttle.")
                editor.putInt(PREF_LAST_PCT, currentPct)
                    .putLong(PREF_LAST_EPOCH, now)
                    .putFloat(PREF_DRAIN_PER_HR, 0f)
                    .putBoolean(PREF_ECO_AUTO_THROTTLE, false)
            } else if (lastPct !in 1..100 || lastEpoch <= 0L || now <= lastEpoch) {
                editor.putInt(PREF_LAST_PCT, currentPct)
                    .putLong(PREF_LAST_EPOCH, now)
            } else {
                val elapsedHours = (now - lastEpoch) / 3_600_000.0f
                val pctDrop = (lastPct - currentPct).coerceAtLeast(0)
                if (elapsedHours >= 0.25f) {
                    val drainPerHr = pctDrop / elapsedHours
                    val isSos = RegistryManager.getBoolean(applicationContext, "is_sos_active", false)
                    val ecoThrottle = drainPerHr > HIGH_DRAIN_THRESHOLD_PCT_PER_HR && !isSos
                    if (ecoThrottle) {
                        SystemLogger.w(TAG, "High battery drain detected (${String.format("%.1f", drainPerHr)}%/hr). Engaging eco auto-throttle.")
                    } else {
                        SystemLogger.i(TAG, "Battery drain audit normal: ${String.format("%.1f", drainPerHr)}%/hr (level=$currentPct%).")
                    }
                    editor.putInt(PREF_LAST_PCT, currentPct)
                        .putLong(PREF_LAST_EPOCH, now)
                        .putFloat(PREF_DRAIN_PER_HR, drainPerHr)
                        .putBoolean(PREF_ECO_AUTO_THROTTLE, ecoThrottle)
                }
            }
            editor.apply()

            Result.success()
        } catch (e: Exception) {
            SystemLogger.e(TAG, "BatteryDrainWorker error: ${e.message}", e)
            Result.retry()
        }
    }
}
