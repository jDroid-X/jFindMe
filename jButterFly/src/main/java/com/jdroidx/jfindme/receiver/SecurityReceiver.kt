package com.jdroidx.jfindme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jdroidx.jfindme.engine.security.SecurityEngine
import com.jdroidx.jfindme.service.TrackingService
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * SecurityReceiver: Monitors system-level security events.
 * Rule 5: Heartbeat and Reboot detection.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "SecurityReceiver"
 * [Dependencies]       : BroadcastReceiver, Context, Intent
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
class SecurityReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        
        SystemLogger.i(TAG, "Security Event Received: $action")

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON" -> {
                SystemLogger.w(TAG, "DEVICE_REBOOTED_ALERT ($action): Restarting Tracking Service & Re-registering Geofences")
                startTrackingService(context)
                restoreHardwareGeofences(context)
                com.jdroidx.jfindme.utils.SystemUpdateScheduler.scheduleMaintenanceWindow(context)
                // 🌅 Morning Catch-Up: If device was powered off overnight past 02:39 AM, trigger 26h balance sync
                com.jdroidx.jfindme.utils.SystemUpdateScheduler.checkDeferredMaintenanceOnUserPresent(context)
                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context)
                com.jdroidx.jfindme.service.BackgroundJobManager.initializeAllJobs(context)
            }
            Intent.ACTION_USER_PRESENT -> {
                SystemLogger.i(TAG, "USER_PRESENT_ALERT: Screen active / Device unlocked. Checking 60-min catch-up gate.")
                dispatchCatchUpAsync(context, "USER_PRESENT")
                // Check if early morning maintenance window was missed while device was unpowered overnight
                com.jdroidx.jfindme.utils.SystemUpdateScheduler.checkDeferredMaintenanceOnUserPresent(context)
                // On Android 14+ (API 34+), avoid starting a location FGS from background receivers (OS strips location access).
                // Overdue pings are handled by StealthAlarmSentinelEngine + WorkManager cleanly.
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    com.jdroidx.jfindme.utils.RegistryManager.isLiveTrackingGranted(context)) {
                    startTrackingService(context)
                }
            }
            android.telephony.TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                val callState = intent.getStringExtra(android.telephony.TelephonyManager.EXTRA_STATE)
                if (callState == android.telephony.TelephonyManager.EXTRA_STATE_OFFHOOK ||
                    callState == android.telephony.TelephonyManager.EXTRA_STATE_IDLE) {
                    SystemLogger.i(TAG, "PHONE_STATE_ACTIVE ($callState): Screen/device active via call. Checking 60-min catch-up gate.")
                    dispatchCatchUpAsync(context, "SIM_CALL_$callState")
                    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                        com.jdroidx.jfindme.utils.RegistryManager.isLiveTrackingGranted(context) &&
                        !WatchdogAlarmReceiver.isTrackingServiceRunning(context)) {
                        startTrackingService(context)
                    }
                }
            }
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                val isOn = SecurityEngine.isAirplaneModeOn(context)
                if (isOn) {
                    SystemLogger.e(TAG, "OFFLINE_ALERT: Airplane Mode Enabled. Tracking impacted.")
                    com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.dispatchAlert(
                        context,
                        com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.TYPE_AIRPLANE_MODE,
                        "Airplane Mode was enabled. Network connection lost.",
                        "HIGH"
                    )
                } else {
                    SystemLogger.i(TAG, "ONLINE_RESTORED: Airplane Mode Disabled. Triggering overdue catch-up ping & re-arming stealth alarm.")
                    dispatchCatchUpAsync(context, "AIRPLANE_OFF")
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context)
                }
            }
            Intent.ACTION_SHUTDOWN -> {
                SystemLogger.w(TAG, "DEVICE_SHUTDOWN: Last-gasp alert dispatching.")
                com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.dispatchAlert(
                    context,
                    com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.TYPE_DEVICE_SHUTDOWN,
                    "Device is powering off / shutting down.",
                    "HIGH"
                )
            }
            android.location.LocationManager.PROVIDERS_CHANGED_ACTION -> {
                val isGpsEnabled = com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.isLocationServicesEnabledCompat(context)
                if (!isGpsEnabled) {
                    val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                    val batteryPct = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getResolvedBatteryAndCharging(context).first
                    val isChild = com.jdroidx.jfindme.utils.RegistryManager.getString(context, "role_family", "").uppercase().contains("CHILD") ||
                                  com.jdroidx.jfindme.utils.RegistryManager.getString(context, "role_family", "").uppercase().contains("WARD")

                    SystemLogger.e(TAG, "GPS_DISABLED_ALERT: Location service was disabled. (Child: $isChild, Agent: $agentId)")

                    val extra = mapOf(
                        "is_child_device" to isChild,
                        "battery_pct" to batteryPct,
                        "fallback_engine" to "CELL_TOWER_SIM",
                        "tamper_detected" to isChild
                    )
                    com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.dispatchAlert(
                        context,
                        "alert_gps_off",
                        if (isChild) "⚠️ UNAUTHORIZED: Child disabled GPS in Quick Settings! Switched to SIM Tower Tracking."
                        else "Location / GPS was disabled on this device. Switched to SIM Tower Tracking.",
                        "CRITICAL",
                        extra
                    )
                    // 🛡️ Trigger fast 1-min Stealth SIM failover pulse
                    try {
                        com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context, 1L)
                    } catch (_: Exception) {}
                }
            }
            Intent.ACTION_BATTERY_LOW -> {
                SystemLogger.w(TAG, "BATTERY_LOW_ALERT: Battery level dropped below threshold.")
                com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.dispatchAlert(
                    context,
                    com.jdroidx.jfindme.engine.alert.ForensicAlertDispatcher.TYPE_BATTERY_CRITICAL,
                    "Device battery level is critically low (<15%).",
                    "MEDIUM"
                )
            }
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_OKAY -> {
                SystemLogger.i(TAG, "POWER_HEALTH_WAKEUP ($action): Checking tracking resurrection & clearing eco throttle if charging.")
                if (action == Intent.ACTION_POWER_CONNECTED || action == Intent.ACTION_BATTERY_OKAY) {
                    context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.PREF_ECO_AUTO_THROTTLE, false)
                        .apply()
                }
                dispatchCatchUpAsync(context, "POWER_EVENT")
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    com.jdroidx.jfindme.utils.RegistryManager.isLiveTrackingGranted(context) &&
                    !WatchdogAlarmReceiver.isTrackingServiceRunning(context)) {
                    startTrackingService(context)
                }
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                SystemLogger.i(TAG, "CLOCK_SHIFT_WAKEUP ($action): Re-arming StealthAlarm & JobScheduler sentinels.")
                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(context)
                com.jdroidx.jfindme.service.TrackingRestartJobService.schedulePeriodic(context)
            }
        }
    }

    private fun dispatchCatchUpAsync(context: Context, source: String) {
        val pendingResult = goAsync()
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val finishOnce = {
            if (finished.compareAndSet(false, true)) {
                try { pendingResult.finish() } catch (_: Exception) {}
            }
        }
        try {
            com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.triggerCatchUpIfOverdue(context, source, finishOnce)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Catch-up dispatch error ($source): ${e.message}")
            finishOnce()
        }
    }

    private fun startTrackingService(context: Context) {
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(context)
        if (!eligibility.canRunService) {
            SystemLogger.w(TAG, "Skipping TrackingService start (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}).")
            return
        }
        try {
            val serviceIntent = Intent(context, TrackingService::class.java)
            com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.startForegroundServiceCompat(context, serviceIntent)
        } catch (e: Exception) {
            SystemLogger.e(TAG, "FAILED_TO_START_TRACKING_SERVICE_ON_BOOT", e)
        }
    }

    private fun restoreHardwareGeofences(context: Context) {
        try {
            val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
            val zones = db.getOfflineSafeZones()
            val helper = com.jdroidx.jfindme.engine.location.GeofenceHelper(context)
            var count = 0
            for (zone in zones) {
                val isActive = (zone["flag_b"] as? Int ?: 1) == 1
                if (isActive) {
                    val zoneId = zone["zone_id"] as? String ?: continue
                    val lat = zone["lat"] as? Double ?: continue
                    val lng = zone["lng"] as? Double ?: continue
                    val radius = zone["radius"] as? Double ?: 100.0
                    val identity = com.google.firebase.auth.FirebaseAuth.getInstance().uid
                        ?: com.jdroidx.jfindme.utils.RegistryManager.getAgentId(context)
                    val reqId = com.jdroidx.jfindme.engine.location.GeofenceHelper.buildHardwareRequestId(zoneId, identity)
                    helper.addGeofence(reqId, lat, lng, radius.toFloat(), 0, false)
                    count++
                }
            }
            SystemLogger.i(TAG, "BOOT_GEOFENCES_RESTORED: Successfully re-registered $count active safe zones.")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "BOOT_GEOFENCES_RESTORE_ERROR", e)
        }
    }

    companion object {
        private const val TAG = "SecurityReceiver"
    }
}
