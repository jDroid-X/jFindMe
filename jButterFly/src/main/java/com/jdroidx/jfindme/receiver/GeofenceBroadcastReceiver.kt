package com.jdroidx.jfindme.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.jdroidx.jfindme.engine.alert.AlertManager
import com.jdroidx.jfindme.utils.SystemLogger
import com.jdroidx.jfindme.utils.RegistryManager
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.remote.FirebaseComm

/**
 * GeofenceBroadcastReceiver: Handles background geofencing events.
 * Part of Production Hardening (L5).
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "GeofenceBroadcastReceiver"
 * [Dependencies]       : BroadcastReceiver, Context, Intent
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {
    private val TAG = "GeofenceReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return

            if (geofencingEvent.hasError()) {
                SystemLogger.e(TAG, "Geofencing Error: ${geofencingEvent.errorCode}")
                return
            }

            val geofenceTransition = geofencingEvent.geofenceTransition

            if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER ||
                geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT ||
                geofenceTransition == Geofence.GEOFENCE_TRANSITION_DWELL) {

                val triggeringGeofences = geofencingEvent.triggeringGeofences ?: emptyList()
                val pendingResult = goAsync()
                val pendingFinished = java.util.concurrent.atomic.AtomicBoolean(false)
                val remainingCallbacks = java.util.concurrent.atomic.AtomicInteger(1) // sentinel holds receiver until loop exits
                val finishPending = {
                    if (pendingFinished.compareAndSet(false, true)) {
                        try { pendingResult.finish() } catch (_: Exception) {}
                    }
                }
                // ANR safety cutoff: release BroadcastReceiver under Android's 10s limit even if RTDB stalls offline
                val safetyHandler = android.os.Handler(android.os.Looper.getMainLooper())
                val safetyTimeout = Runnable { finishPending() }
                safetyHandler.postDelayed(safetyTimeout, 8_500L)

                try {
                for (geofence in triggeringGeofences) {
                    if (geofence.requestId == com.jdroidx.jfindme.engine.location.MovementWakeEngine.MOVEMENT_WAKE_GEOFENCE_ID) {
                        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) {
                            com.jdroidx.jfindme.engine.location.MovementWakeEngine.onMovementWakeExit(
                                context,
                                geofencingEvent.triggeringLocation
                            )
                        }
                        continue
                    }

                    val transitionName = when (geofenceTransition) {
                        Geofence.GEOFENCE_TRANSITION_ENTER -> "ENTERED"
                        Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELLING"
                        else -> "EXITED"
                    }
                    
                    val triggerLocForValidation = geofencingEvent.triggeringLocation
                    if (triggerLocForValidation != null &&
                        !com.jdroidx.jfindme.engine.location.GeofenceHelper.isLocationValidForGeofence(
                            context,
                            triggerLocForValidation.latitude,
                            triggerLocForValidation.longitude,
                            if (triggerLocForValidation.hasAccuracy()) triggerLocForValidation.accuracy else null
                        )
                    ) {
                        SystemLogger.i(TAG, "GEOFENCE_LOW_ACCURACY_OR_INVALID: Suppressed hardware trigger for '${geofence.requestId}' (acc=${triggerLocForValidation.accuracy}m)")
                        continue
                    }

                    // 🚀 QA Edge-Computing Split: Extract the Targeted Device Name physically from the Android Hardware Object
                    val parts = geofence.requestId.split("___")
                    val rawZoneId = parts[0]
                    val assignedTo = if (parts.size > 1) parts[1] else "ALL CONNECTED DEVICES"

                    val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
                    val zoneName = db.getSafeZoneDisplayName(rawZoneId)

                    // 🚀 mission-critical identity retrieval: sync with global L7 registry
                    val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    val userName = prefs.getString("user_nickname", "Agent") ?: "Agent"
                    val myUid = FirebaseAuth.getInstance().uid ?: "NULL_IDENTITY"
                    val myAgentId = prefs.getString("agent_id", null) ?: com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                    val myHardwareUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
                    val myRawAndroidId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getRawAndroidId(context)
                    
                    // 🛑 CRITICAL SECURITY FILTER: Multi-Point Identity Handshake (V50.0, supports comma-separated targets)
                    val targetTokens = assignedTo.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val matchesIdentity = targetTokens.any { token ->
                        com.jdroidx.jfindme.engine.security.PrivacyEngine.isWildcardSafeZoneTarget(token) ||
                        token.equals(myUid, ignoreCase = true) ||
                        token.equals(myAgentId, ignoreCase = true) ||
                        token.equals(myHardwareUid, ignoreCase = true) ||
                        token.equals(myRawAndroidId, ignoreCase = true) ||
                        token.equals(userName, ignoreCase = true)
                    }
                    if (!matchesIdentity) {
                        SystemLogger.i(TAG, "GEOFENCE_SUPPRESSED: Device '$userName' ($myUid / $myAgentId) intersected zone but is NOT the targeted Subject ($assignedTo)!")
                        continue
                    }

                    // 🕒 TEMPORAL SENTINEL: Active Schedule Window & Day-Fencing Verification
                    val inSchedule = db.isSafeZoneInSchedule(rawZoneId)
                    if (!inSchedule) {
                        SystemLogger.i(TAG, "GEOFENCE_OUT_OF_SCHEDULE: Event suppressed because Zone '$zoneName' is outside configured active hours/days.")
                        continue
                    }

                    // 🔷 POLYGON GEOMETRY GUARD: Verify exact ray-casting boundary for polygon SafeZones
                    var isPolygonZone = false
                    try {
                        val zoneGeoModel = db.getSafeZoneById(rawZoneId)
                        isPolygonZone = zoneGeoModel?.isPolygon == true
                        val triggerLoc = geofencingEvent.triggeringLocation
                        if (zoneGeoModel != null && isPolygonZone && triggerLoc != null &&
                            (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER || geofenceTransition == Geofence.GEOFENCE_TRANSITION_DWELL)) {
                            val vertices = com.jdroidx.jfindme.engine.location.PolygonGeofenceHelper.parseVertices(zoneGeoModel.polygonPointsJson)
                            if (vertices.size >= com.jdroidx.jfindme.engine.location.PolygonGeofenceHelper.MIN_POLYGON_VERTICES &&
                                !com.jdroidx.jfindme.engine.location.PolygonGeofenceHelper.isPointInPolygon(triggerLoc.latitude, triggerLoc.longitude, vertices)) {
                                SystemLogger.i(TAG, "GEOFENCE_POLYGON_OUTSIDE: Bounding circle triggered for '$zoneName', but point is outside polygon vertices — suppressed.")
                                continue
                            }
                        }
                    } catch (e: Exception) {
                        SystemLogger.w(TAG, "Polygon guard skipped: ${e.message}")
                    }

                    // 🚀 G3/G6 Mute & Pause Rule: Silence OS popup/sound ONLY; still acquire latch & dispatch silently to Inbox + Live Map
                    val alertsEnabled = db.isGeofenceAlertEnabled(rawZoneId)
                    val isZonePaused = try {
                        db.getSafeZoneById(rawZoneId)?.isZoneActive == false
                    } catch (_: Exception) {
                        false
                    }
                    if (!alertsEnabled || isZonePaused) {
                        SystemLogger.i(TAG, "GEOFENCE_EVENT_MUTED_SILENT_INBOX: Zone [$zoneName] alertsEnabled=$alertsEnabled paused=$isZonePaused - suppressing OS popup, keeping Inbox & Live Map sync.")
                    }

                    // 🧭 G1 Initial-State Check: Detect first-ever latch entry so popup labels "is already inside"
                    val hadPriorLatch = com.jdroidx.jfindme.engine.alert.GeofenceTransitionDispatcher.hasLatchState(
                        context = context,
                        rawZoneId = rawZoneId,
                        myAgentId = myAgentId,
                        myUid = myUid
                    )
                    val isInitialInside = !hadPriorLatch && geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER

                    val acquired = com.jdroidx.jfindme.engine.alert.GeofenceTransitionDispatcher.tryAcquireTransitionLatch(
                        context = context,
                        rawZoneId = rawZoneId,
                        myAgentId = myAgentId,
                        myUid = myUid,
                        geofenceTransition = geofenceTransition,
                        isPolygonZone = isPolygonZone
                    )
                    if (!acquired) {
                        continue
                    }

                    // 🛡️ G5 PER-DEVICE ALERT FLAG: Silence OS popup/sound ONLY; still log silently in Inbox & Live Map
                    val deviceAlertEnabled = com.jdroidx.jfindme.engine.alert.GeofenceTransitionDispatcher.isDeviceTransitionAlertEnabled(
                        context = context,
                        rawZoneId = rawZoneId,
                        myAgentId = myAgentId,
                        myUid = myUid,
                        geofenceTransition = geofenceTransition
                    )
                    if (!deviceAlertEnabled) {
                        SystemLogger.i(TAG, "GEOFENCE_EVENT_MUTED_BY_DEVICE_FLAG_SILENT_INBOX: Transition=$transitionName muted for Zone [$zoneName] - suppressing OS popup, keeping Inbox sync.")
                    }
                    val suppressOsPopup = !alertsEnabled || isZonePaused || !deviceAlertEnabled

                    SystemLogger.i(TAG, "GEOFENCE_TRANSITION_EMITTED: $transitionName $zoneName for TARGET $userName (initial=$isInitialInside, silent=$suppressOsPopup)")

                    val triggerLoc = geofencingEvent.triggeringLocation
                    remainingCallbacks.incrementAndGet()
                    com.jdroidx.jfindme.engine.alert.GeofenceTransitionDispatcher.dispatchTransition(
                        context = context,
                        rawZoneId = rawZoneId,
                        rawRequestId = geofence.requestId,
                        zoneName = zoneName,
                        geofenceTransition = geofenceTransition,
                        triggerLat = triggerLoc?.latitude,
                        triggerLng = triggerLoc?.longitude,
                        suppressOsPopup = suppressOsPopup,
                        isInitialInside = isInitialInside,
                        onComplete = {
                            if (remainingCallbacks.decrementAndGet() <= 0) {
                                safetyHandler.removeCallbacks(safetyTimeout)
                                finishPending()
                            }
                        }
                    )
                }
                } finally {
                    if (remainingCallbacks.decrementAndGet() <= 0) {
                        safetyHandler.removeCallbacks(safetyTimeout)
                        finishPending()
                    }
                }
            } else {
            SystemLogger.e(TAG, "Invalid Geofence Transition: $geofenceTransition")
        }
    } catch (fatal: Exception) {
        SystemLogger.e(TAG, "GEOFENCE_RECEIVE_FATAL_ERROR", fatal)
    }
}
}

