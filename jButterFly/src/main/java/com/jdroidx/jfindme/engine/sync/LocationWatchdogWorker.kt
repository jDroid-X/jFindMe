package com.jdroidx.jfindme.engine.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * PENDING Architecture Fix: Background Service Watchdog (Implemented)
 * Throttles Global WebSocket Location Pings while the app is backgrounded to preserve battery life.
 * Periodically reports Last Known Location natively.
 */
class LocationWatchdogWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val TAG = "WatchdogWorker"

    override suspend fun doWork(): Result {
        SystemLogger.i(TAG, "Watchdog executing background location sync & service resurrection check.")

        // 🛡️ UNIFIED ELIGIBILITY GATE: Respect decommission, master-pause, Ghost Mode, and cloud ACL
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(applicationContext)
        if (!eligibility.canRunService) {
            SystemLogger.w(TAG, "Watchdog worker aborting (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}).")
            return Result.success()
        }

        // 1. Resurrect TrackingService if not running via PlatformCompatibilityGateway (Android 12+ AlarmClock fallback)
        try {
            val serviceIntent = android.content.Intent(applicationContext, com.jdroidx.jfindme.service.TrackingService::class.java)
            com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.startForegroundServiceCompat(applicationContext, serviceIntent)
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Watchdog service resurrection error", e)
        }

        if (!eligibility.canDispatchCloud) {
            SystemLogger.i(TAG, "Watchdog skipping cloud heartbeat (ghost=${eligibility.isGhostMode}, cloudSync=${eligibility.isCloudSyncAllowed}, auth=${eligibility.isAuthenticated}).")
            return Result.success()
        }

        // [Variables] user, localAgentId, finalId, timestamp, cts, locTask, loc, repository, prefs, rawBaseId, dynamicIdx, photoSeq, customAvatarTag, resolvedAvatarId, deviceId, userLoc | [Constants] TAG | [Dependencies] FirebaseAuth, FirebaseComm, DeviceIdentityHelper, LocationServices, LocationRepository, GeohashHelper | [Integration Points] Background location sync, Firebase RTDB, SQLite
        val user = FirebaseAuth.getInstance().currentUser
        val localAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(applicationContext)
        val finalId = if (localAgentId.isNotBlank()) localAgentId else (user?.uid ?: "")
        if (finalId.isBlank()) {
            SystemLogger.w(TAG, "No valid device identity. Watchdog aborting cloud push.")
            return Result.success()
        }

        return try {
            val timestamp = System.currentTimeMillis()
            // ACK-gated SSOT: Do NOT write last_heartbeat/active_monitors prematurely before
            // location acquisition or cloud ACK succeeds (TelemetryFailoverRouter stamps on ACK).

            // 2. Unified Location Acquisition + TelemetryFailoverRouter Dispatch
            try {
                val acq = com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.acquireWithFallback(
                    context = applicationContext,
                    priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    freshTimeoutSec = 10L,
                    cacheTimeoutSec = 3L
                )
                val loc = acq.location
                if (loc != null && (loc.latitude != 0.0 || loc.longitude != 0.0)) {
                    val userLoc = com.jdroidx.jfindme.data.model.UserLocationFactory.buildFromLocation(
                        context = applicationContext,
                        location = loc,
                        agentId = finalId,
                        applyPrivacyPerturbation = true,
                        timestampMs = timestamp
                    )
                    TelemetryFailoverRouter.dispatchLocationWithFailover(applicationContext, userLoc)
                    SystemLogger.i(TAG, "Watchdog dispatched background location via Router (${acq.sourceTier}): ${loc.latitude}, ${loc.longitude}")
                } else {
                    com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.dispatchCellularOnlyHeartbeat(
                        applicationContext, finalId, acq.cellData, "WATCHDOG_CELL_ONLY"
                    )
                }
            } catch (e: Exception) {
                SystemLogger.e(TAG, "Watchdog GPS fetch error", e)
            }

            SystemLogger.i(TAG, "Watchdog successful. Background heartbeat recorded.")
            Result.success()
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Watchdog failed to ping Firebase cluster.", e)
            Result.retry()
        }
    }
}
