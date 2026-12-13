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

                for (geofence in triggeringGeofences) {
                    val transitionName = when (geofenceTransition) {
                        Geofence.GEOFENCE_TRANSITION_ENTER -> "ENTERED"
                        Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELLING"
                        else -> "EXITED"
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
                    
                    // 🛑 CRITICAL SECURITY FILTER: Multi-Point Identity Handshake (V50.0)
                    val matchesIdentity = assignedTo == "ALL CONNECTED DEVICES" || 
                                          assignedTo.equals(myUid, ignoreCase = true) || 
                                          assignedTo.equals(myAgentId, ignoreCase = true) || 
                                          assignedTo.equals(myHardwareUid, ignoreCase = true) || 
                                          assignedTo.equals(myRawAndroidId, ignoreCase = true) || 
                                          assignedTo.equals(userName, ignoreCase = true)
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

                    // 🛑 ZERO-DUPLICATE DORMANCY STATE LATCH: 
                    // Once an 'IN' or 'OUT' notification is emitted for a given zone, it enters a dormant state.
                    // No further notifications will be emitted until the device transitions to the opposite state.
                    // 🧬 SSOT Latch Key: Bound to permanent hardware Agent ID rather than transient Firebase Auth token
                    val stateKey = "GEOFENCE_LATCH_STATE_${rawZoneId}_${myAgentId}"
                    val stateTimeKey = "GEOFENCE_LATCH_TIME_${rawZoneId}_${myAgentId}"
                    var lastState = prefs.getString(stateKey, null)
                    var lastTime = prefs.getLong(stateTimeKey, 0L)
                    val now = System.currentTimeMillis()

                    // Fallback to SQLite SafeZoneUserMapTable SSOT if SharedPreferences latch is missing
                    if (lastState == null) {
                        try {
                            db.readableDatabase.rawQuery(
                                "SELECT ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_CURRENT_STATE}, " +
                                "${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_LAST_TRANSITION_TS} " +
                                "FROM ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME} " +
                                "WHERE ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ? " +
                                "ORDER BY CASE WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 0 " +
                                "WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 1 ELSE 2 END LIMIT 1",
                                arrayOf(rawZoneId, myAgentId, myUid)
                            ).use { cursor ->
                                if (cursor.moveToFirst()) {
                                    val dbState = cursor.getString(0)
                                    lastState = when (dbState) {
                                        "IN" -> "ENTERED"
                                        "OUT" -> "EXITED"
                                        "DWELL" -> "DWELLING"
                                        else -> null
                                    }
                                    lastTime = cursor.getLong(1)
                                }
                            }
                        } catch (e: Exception) {
                            SystemLogger.w(TAG, "SafeZoneUserMapTable latch read skipped: ${e.message}")
                        }
                    }

                    val isLatchEnabled = RegistryManager.isGeofenceLatchEnabled(context)
                    if (isLatchEnabled && geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT && isPolygonZone && lastState == null) {
                        SystemLogger.i(TAG, "GEOFENCE_POLYGON_EXIT_SUPPRESSED: Bounding-circle EXIT ignored for polygon '$zoneName' because prior ENTER was never latched.")
                        continue
                    }
                    if (isLatchEnabled && lastState != null && lastState.equals(transitionName, ignoreCase = true)) {
                        SystemLogger.i(TAG, "GEOFENCE_DORMANT_STATE: Zone '$zoneName' is already latched as '$transitionName'. Alert dormant until opposite perimeter transition occurs.")
                        continue
                    }

                    // Debounce rapid hardware boundary jitter (Dynamic threshold: 5s Min, 15s Mid, 60s Max)
                    val jitterDebounceMs = RegistryManager.getGeofenceJitterDebounceMs(context)
                    if (jitterDebounceMs > 0L && (now - lastTime < jitterDebounceMs)) {
                        SystemLogger.i(TAG, "GEOFENCE_JITTER_SUPPRESSED: Rapid perimeter flutter suppressed (${now - lastTime}ms < ${jitterDebounceMs}ms threshold).")
                        continue
                    }

                    // State transition verified: update dormancy latch (SharedPreferences + SQLite SSOT)
                    prefs.edit()
                        .putString(stateKey, transitionName)
                        .putLong(stateTimeKey, now)
                        .apply()
                    try {
                        val latchTag = when (geofenceTransition) {
                            Geofence.GEOFENCE_TRANSITION_ENTER -> "IN"
                            Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELL"
                            else -> "OUT"
                        }
                        val cv = android.content.ContentValues().apply {
                            put(com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_CURRENT_STATE, latchTag)
                            put(com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_LAST_TRANSITION_TS, now)
                        }
                        val updatedRows = db.writableDatabase.update(
                            com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME,
                            cv,
                            "${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ? AND (${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ?)",
                            arrayOf(rawZoneId, myAgentId, myUid)
                        )
                        if (updatedRows == 0) {
                            db.writableDatabase.update(
                                com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME,
                                cv,
                                "${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ?",
                                arrayOf(rawZoneId)
                            )
                        }
                    } catch (e: Exception) {
                        SystemLogger.w(TAG, "SafeZoneUserMapTable latch sync skipped: ${e.message}")
                    }

                    SystemLogger.i(TAG, "GEOFENCE_TRANSITION_EMITTED: $transitionName $zoneName for TARGET $userName (New State: $transitionName)")
                
                // 🚀 QA Kill-Switch: Does the Parent want background notifications for this specific Safe Zone?
                val alertsEnabled = db.isGeofenceAlertEnabled(rawZoneId)

                if (!alertsEnabled) {
                    SystemLogger.i(TAG, "GEOFENCE_EVENT_MUTED: Bell Indicator is GREY for Zone [$zoneName] - Muting payload!")
                    continue
                }

                // 🛡️ PER-DEVICE ALERT FLAG ENFORCEMENT (SafeZoneUserMapTable SSOT)
                val alertFlagCol = when (geofenceTransition) {
                    Geofence.GEOFENCE_TRANSITION_ENTER -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_ENTRY
                    Geofence.GEOFENCE_TRANSITION_DWELL -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_DWELL
                    else -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_EXIT
                }
                var userAlertEnabled = true
                try {
                    db.readableDatabase.rawQuery(
                        "SELECT $alertFlagCol FROM ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME} WHERE ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ? ORDER BY CASE WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 0 WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 1 ELSE 2 END LIMIT 1",
                        arrayOf(rawZoneId, myAgentId, myUid)
                    ).use { c ->
                        if (c.moveToFirst() && !c.isNull(0)) {
                            userAlertEnabled = c.getInt(0) == 1
                        }
                    }
                } catch (e: Exception) {
                    SystemLogger.w(TAG, "SafeZoneUserMapTable alert flag check fallback: ${e.message}")
                }
                if (!userAlertEnabled) {
                    SystemLogger.i(TAG, "GEOFENCE_EVENT_MUTED_BY_DEVICE_FLAG: $alertFlagCol=0 for Zone [$zoneName]")
                    continue
                }

                var groupId = prefs.getString("active_group", null)
                if (groupId.isNullOrBlank() || groupId.startsWith("LOCAL_SANDBOX")) {
                    groupId = "GRP_$myAgentId"
                }

                // 🚀 REMOTE MISSION MONITORING: Push to Cloud Matrix (V50.0)
                if (!groupId.isNullOrBlank() && !groupId.startsWith("LOCAL_SANDBOX")) {
                    try {
                        val cleanGroupId = FirebaseComm.sanitizePathKey(groupId)
                        val now = System.currentTimeMillis()
                        val dateFormatted = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val timeFormatted = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val dateTimeFormatted = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val shortDateTime = java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val cloudPacket = mapOf(
                            "avatar_name" to userName,
                            "zone_name" to zoneName,
                            "status" to transitionName,
                            "timestamp" to now,
                            "date" to dateFormatted,
                            "time" to timeFormatted,
                            "datetime" to dateTimeFormatted,
                            "readable_time" to shortDateTime,
                            "uid" to myUid
                        )

                        val transitionTag = when (geofenceTransition) {
                            Geofence.GEOFENCE_TRANSITION_ENTER -> "IN"
                            Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELL"
                            else -> "OUT"
                        }
                        val rawCleanZone = if (geofence.requestId.contains("___")) geofence.requestId.split("___")[0] else geofence.requestId
                        val cleanZoneId = FirebaseComm.sanitizePathKey(rawCleanZone)

                        // 🌳 GEOFENCING TREE DISPATCH: Creator -> SafeZone -> Target Device -> Notifications (Group by Date)
                        val creatorFromDb = db.getSafeZoneCreatorAgentId(cleanZoneId)
                        val hostDeviceCode = creatorFromDb
                            ?: prefs.getString("agent_id", null)
                            ?: com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                            ?: db.resolveAgentIdLocally(myUid)
                            ?: FirebaseComm.sanitizePathKey(groupId)
                        val cleanHostCode = FirebaseComm.sanitizePathKey(hostDeviceCode)
                        val targetDeviceCode = prefs.getString("agent_id", null)
                            ?: com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                            ?: db.resolveAgentIdLocally(myUid) 
                            ?: myUid
                        val cleanTargetCode = FirebaseComm.sanitizePathKey(targetDeviceCode)

                        val eventId = "EVT_${now}_${cleanTargetCode.takeLast(4)}"

                        val avatarId = prefs.getString("user_avatar_id", "butterfly") ?: "butterfly"

                        val treeNotificationPacket = mapOf(
                            "event_id" to eventId,
                            "transition" to transitionTag,
                            "event_type" to when (transitionTag) {
                                "IN" -> "ENTER"
                                "DWELL" -> "DWELL"
                                else -> "EXIT"
                            },
                            "timestamp" to now,
                            "date" to dateFormatted,
                            "time" to timeFormatted,
                            "datetime" to dateTimeFormatted,
                            "readable_time" to shortDateTime,
                            "state_latch" to transitionTag,
                            "target_uid" to cleanTargetCode,
                            "target_name" to userName,
                            "avatar_id" to avatarId,
                            "zone_id" to cleanZoneId,
                            "zone_name" to zoneName,
                            "creator_uid" to cleanHostCode
                        )
                        
                        // 📜 GEOFENCING NODE (REGULAR HISTORY & NOTIFICATIONS)
                        val targetDeviceRef = FirebaseComm.getGeofencingTargetDeviceRef(cleanHostCode, cleanZoneId, cleanTargetCode)
                        targetDeviceRef.child("notifications").child(dateFormatted).child(eventId).setValue(treeNotificationPacket)
                        targetDeviceRef.updateChildren(mapOf(
                            "device_id" to cleanTargetCode,
                            "device_name" to userName,
                            "avatar_id" to avatarId,
                            "current_state" to transitionTag,
                            "last_transition_ts" to now,
                            "last_transition_readable" to shortDateTime
                        ))

                        // 📱 DEVICE NODE (LATEST FINAL DATA & STATE SNAPSHOT — Zero-Duplicity: no userName/avatar_id)
                        val liveUpdateMap = mutableMapOf<String, Any>(
                            "current_safe_zone_id" to cleanZoneId,
                            "current_safe_zone_name" to zoneName,
                            "current_safe_zone_state" to transitionTag,
                            "last_geofence_transition_ts" to now,
                            "last_geofence_transition_readable" to shortDateTime
                        )

                        // If ENTERING safe zone, optionally query zone coordinate from SQLite and update live GPS
                        if (transitionTag == "IN" && RegistryManager.isGeofenceSnapCenterEnabled(context)) {
                            try {
                                val zoneModel = db.getSafeZoneById(cleanZoneId)
                                if (zoneModel != null && zoneModel.lat != 0.0 && zoneModel.lng != 0.0) {
                                    liveUpdateMap["latitude"] = zoneModel.lat
                                    liveUpdateMap["longitude"] = zoneModel.lng
                                    liveUpdateMap["address"] = "Inside $zoneName Safe Perimeter"
                                }
                            } catch (e: Exception) {}
                        }

                        val targetDeviceLiveRef = FirebaseComm.getDeviceRef(cleanTargetCode)
                        targetDeviceLiveRef.child("device").child("live").updateChildren(liveUpdateMap)

                        // 🛰️ SINGLE CANONICAL DISPATCH (1-IN / 1-OUT):
                        // Structured history is already written to `targetDeviceRef.child("notifications")` above.
                        // Push notification is queued once via `fcm_queue` (if enabled), eliminating duplicate
                        // `relationshipsRef/.../notifications` & `history` writes that caused multiple parent alerts.
                        val fcmPayload = buildGeofenceFcmPayload(
                            cleanGroupId = cleanGroupId,
                            transitionName = transitionName,
                            zoneId = cleanZoneId,
                            zoneName = zoneName,
                            userName = userName,
                            now = now,
                            dateFormatted = dateFormatted,
                            timeFormatted = timeFormatted,
                            dateTimeFormatted = dateTimeFormatted
                        )
                        if (RegistryManager.isGeofenceFcmRelayEnabled(context)) {
                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                .collection("fcm_queue").add(fcmPayload)
                                .addOnSuccessListener {
                                    SystemLogger.i(TAG, "FCM Push Event Queued for: $zoneName ($transitionName) at $dateTimeFormatted")
                                }
                                .addOnFailureListener { err ->
                                    SystemLogger.w(TAG, "FCM queue offline/failed (${err.message}); persisting to PendingSyncQueueTable")
                                    enqueueGeofenceAlertFallback(context, db, cleanZoneId, cleanTargetCode, transitionTag, fcmPayload)
                                }
                        }
                    } catch (e: Exception) {
                        SystemLogger.e(TAG, "GEOFENCE_CLOUD_DISPATCH_ERR", e)
                        val fallbackZoneId = FirebaseComm.sanitizePathKey(
                            if (geofence.requestId.contains("___")) geofence.requestId.split("___")[0] else geofence.requestId
                        )
                        val now = System.currentTimeMillis()
                        val dateFormatted = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val timeFormatted = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val dateTimeFormatted = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(now))
                        val fallbackPayload = buildGeofenceFcmPayload(
                            cleanGroupId = FirebaseComm.sanitizePathKey(groupId),
                            transitionName = transitionName,
                            zoneId = fallbackZoneId,
                            zoneName = zoneName,
                            userName = userName,
                            now = now,
                            dateFormatted = dateFormatted,
                            timeFormatted = timeFormatted,
                            dateTimeFormatted = dateTimeFormatted
                        )
                        enqueueGeofenceAlertFallback(context, db, fallbackZoneId, myAgentId, transitionName, fallbackPayload)
                    }
                }

                // 🔔 UX ALERT: Natively pop local OS notification for the Subject with explicit date & time
                if (RegistryManager.isGeofenceLocalNotifEnabled(context)) {
                    val nowTime = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date())
                    val nowDate = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())
                    val notificationMessage = "$userName has $transitionName the '$zoneName' Safe Zone.\nDate: $nowDate • Time: $nowTime"
                    AlertManager.showGeofenceNotification(context, notificationMessage)
                }

                // 🚀 MASTER-CHILD CLUSTER SYNC: Local Analytic Archival (V50.0)
                val fallbackOwner = RegistryManager.getOwnerAgentId(context)
                val activeUid = prefs.getString("user_uid", fallbackOwner) ?: fallbackOwner
                
                db.saveGeofenceLog(activeUid, userName, geofence.requestId, zoneName, transitionName)
            }
        } else {
            SystemLogger.e(TAG, "Invalid Geofence Transition: $geofenceTransition")
        }
    } catch (fatal: Exception) {
        SystemLogger.e(TAG, "GEOFENCE_RECEIVE_FATAL_ERROR", fatal)
    }
}

    /** Single canonical FCM payload builder (zero-duplication OOPS helper). */
    private fun buildGeofenceFcmPayload(
        cleanGroupId: String,
        transitionName: String,
        zoneId: String,
        zoneName: String,
        userName: String,
        now: Long,
        dateFormatted: String,
        timeFormatted: String,
        dateTimeFormatted: String
    ): Map<String, Any> = mapOf(
        "targetGroupId" to cleanGroupId,
        "title" to "Safe Zone $transitionName • $timeFormatted",
        "body" to "$userName has $transitionName the $zoneName Safe Zone on $dateFormatted at $timeFormatted.",
        "type" to when (transitionName) {
            "EXITED" -> "GEOFENCE_EXIT"
            "DWELLING" -> "GEOFENCE_DWELL"
            else -> "GEOFENCE_ENTER"
        },
        "zone_id" to zoneId,
        "zone_name" to zoneName,
        "avatar_name" to userName,
        "timestamp" to now,
        "date" to dateFormatted,
        "time" to timeFormatted,
        "datetime" to dateTimeFormatted
    )

    /** Single offline backup queue fallback helper for failed/offline cloud dispatches. */
    private fun enqueueGeofenceAlertFallback(
        context: Context,
        db: DatabaseHelper,
        zoneId: String,
        targetCode: String,
        motionTag: String,
        payload: Map<String, Any>
    ) {
        try {
            val zoneModel = db.getSafeZoneById(zoneId)
            com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context).enqueuePendingSync(
                "GEOFENCE_ALERT",
                targetCode,
                zoneModel?.lat ?: 0.0,
                zoneModel?.lng ?: 0.0,
                0f, 0f, -1, false,
                org.json.JSONObject(payload).toString(),
                0f, 0.0, motionTag
            )
        } catch (ex: Exception) {
            SystemLogger.e(TAG, "PendingSync fallback failed: ${ex.message}")
        }
    }
}

