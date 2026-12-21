package com.jdroidx.jfindme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.LocationResult
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.repository.LocationRepository
import com.jdroidx.jfindme.engine.location.GeofenceHelper
import com.jdroidx.jfindme.engine.location.GeohashHelper
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.SystemLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * LocationReceiver: OS-Level PendingIntent GPS Handler.
 * [Variables] pendingResult, appContext, repository, targetAgentId, deviceId, prefs, db, ssotAvatar, resolvedAvatarId, resolvedUserName, forensicTs, userLoc
 * [Constants] ACTION_PROCESS_LOCATION, TAG
 * [Dependencies] LocationResult, LocationRepository, GeohashHelper, DeviceIdentityHelper, TelemetryFailoverRouter, OfflineSyncManager, SystemLogger, CoroutineScope, Dispatchers
 * [Integration Points] LocationEngine, TrackingService, TelemetryFailoverRouter, WatchdogAlarmReceiver
 */
class LocationReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PROCESS_LOCATION = "com.jdroidx.jfindme.ACTION_PROCESS_LOCATION"
        private const val TAG = "LocationReceiver"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return

        // 🔋 BATTERY & PERFORMANCE DEDUP: Suppress ONLY when TrackingService is alive AND healthy (not frozen >15m).
        if (WatchdogAlarmReceiver.isTrackingServiceHealthy(context)) {
            SystemLogger.d(TAG, "Suppressed redundant LocationReceiver callback (TrackingService healthy & active).")
            return
        }

        try {
            if (LocationResult.hasResult(intent)) {
                // 🚀 ZERO-ANR ASYNC UNBLOCK: Unblock Android Main Looper immediately via goAsync()
                val pendingResult = goAsync()
                val appContext = context.applicationContext ?: context

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val locationResult = LocationResult.extractResult(intent) ?: return@launch
                        val targetAgentId = DeviceIdentityHelper.getOrGenerateAgentId(appContext)

                        // 🔒 UNIFIED ELIGIBILITY GATE: Respect decommissioned, master-paused, and Ghost Mode (FROZEN)
                        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(appContext)
                        if (!eligibility.canExecutePing) {
                            SystemLogger.d(TAG, "ELIGIBILITY_GATE: LocationReceiver broadcast suppressed for $targetAgentId (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}, ghost=${eligibility.isGhostMode})")
                            return@launch
                        }

                        for (location in locationResult.locations) {
                            if (location == null) continue
                            SystemLogger.d(TAG, "OS_PENDING_INTENT_LOCATION_FIX: Lat=${location.latitude}, Lng=${location.longitude}")

                            try {
                                val userLoc = com.jdroidx.jfindme.data.model.UserLocationFactory.buildFromLocation(
                                    context = appContext,
                                    location = location,
                                    agentId = targetAgentId,
                                    applyPrivacyPerturbation = true
                                )
                                com.jdroidx.jfindme.engine.sync.TelemetryFailoverRouter.dispatchLocationWithFailover(appContext, userLoc)
                            } catch (repoEx: Exception) {
                                SystemLogger.e(TAG, "REPO_UPDATE_PENDING_INTENT_ERROR: ${repoEx.message}", repoEx)
                            }
                        }

                        // Flush offline sync queue
                        try {
                            com.jdroidx.jfindme.data.remote.OfflineSyncManager.getInstance(appContext).triggerBackgroundSync()
                        } catch (e: Exception) {}
                    } catch (fatal: Throwable) {
                        SystemLogger.e(TAG, "LOCATION_RECEIVER_ASYNC_ERROR", fatal)
                    } finally {
                        try {
                            pendingResult.finish()
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (fatal: Throwable) {
            SystemLogger.e(TAG, "LOCATION_RECEIVER_FATAL_ERROR", fatal)
        }
    }
}
