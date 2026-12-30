package com.jdroidx.jfindme.engine.alert

import android.content.Context
import com.google.android.gms.location.Geofence
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ============================================================================
 * [Variables]          : context, zoneId, rawRequestId, zoneName, transitionType, triggerLat, triggerLng
 * [Constants]          : TAG = "GeofenceDispatcher"
 * [Dependencies]       : DatabaseHelper, FirebaseComm, AlertManager, RegistryManager, DeviceRepository, FirebaseFirestore
 * [Integration Points] : GeofenceBroadcastReceiver, TrackingService (evaluateSoftwareGeofences)
 * ============================================================================
 * GeofenceTransitionDispatcher: Single canonical OOPS Controller for SafeZone transition dispatch.
 * Unifies hardware GeofenceBroadcastReceiver and software polygon evaluation onto one cloud + local + offline-queue pipeline.
 */
object GeofenceTransitionDispatcher {

    private const val TAG = "GeofenceDispatcher"
    private val latchLock = Any()

    /**
     * Thread-safe, atomic Dormancy Latch + Jitter Debounce gate shared by both
     * GeofenceBroadcastReceiver (hardware) and TrackingService.evaluateSoftwareGeofences (software).
     * Returns true if this transition is newly acquired and should be dispatched.
     */
    @JvmStatic
    fun tryAcquireTransitionLatch(
        context: Context,
        rawZoneId: String,
        myAgentId: String,
        myUid: String,
        geofenceTransition: Int,
        isPolygonZone: Boolean,
        silentBaselineIfOutsideOnFirstFix: Boolean = false
    ): Boolean = synchronized(latchLock) {
        val appContext = context.applicationContext
        val db = DatabaseHelper.getInstance(appContext)
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        val transitionName = when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> "ENTERED"
            Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELLING"
            else -> "EXITED"
        }
        val latchTag = when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> "IN"
            Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELL"
            else -> "OUT"
        }

        val stateKey = "GEOFENCE_LATCH_STATE_${rawZoneId}_${myAgentId}"
        val timeKey = "GEOFENCE_LATCH_TIME_${rawZoneId}_${myAgentId}"
        var lastState = prefs.getString(stateKey, null)
        var lastTime = prefs.getLong(timeKey, 0L)
        val now = System.currentTimeMillis()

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

        val isLatchEnabled = RegistryManager.isGeofenceLatchEnabled(appContext)
        if (isLatchEnabled && geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT && isPolygonZone && lastState == null) {
            SystemLogger.i(TAG, "GEOFENCE_POLYGON_EXIT_SUPPRESSED: EXIT ignored for polygon '$rawZoneId' because prior ENTER was never latched.")
            return false
        }
        if (silentBaselineIfOutsideOnFirstFix && lastState == null && geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) {
            prefs.edit().putString(stateKey, transitionName).putLong(timeKey, now).apply()
            return false
        }
        if (isLatchEnabled && lastState != null && lastState.equals(transitionName, ignoreCase = true)) {
            SystemLogger.i(TAG, "GEOFENCE_DORMANT_STATE: Zone '$rawZoneId' already latched as '$transitionName'.")
            return false
        }

        val jitterDebounceMs = RegistryManager.getGeofenceJitterDebounceMs(appContext)
        if (jitterDebounceMs > 0L && (now - lastTime < jitterDebounceMs)) {
            SystemLogger.i(TAG, "GEOFENCE_JITTER_SUPPRESSED: Rapid flutter suppressed (${now - lastTime}ms < ${jitterDebounceMs}ms).")
            return false
        }

        prefs.edit()
            .putString(stateKey, transitionName)
            .putLong(timeKey, now)
            .apply()
        try {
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
                SystemLogger.d(TAG, "SafeZoneUserMapTable latch row not found for zone=$rawZoneId, agent=$myAgentId; skipping cross-user fallback update.")
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "SafeZoneUserMapTable latch sync skipped: ${e.message}")
        }
        return true
    }

    @JvmStatic
    fun isDeviceTransitionAlertEnabled(
        context: Context,
        rawZoneId: String,
        myAgentId: String,
        myUid: String,
        geofenceTransition: Int
    ): Boolean {
        val alertFlagCol = when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_ENTRY
            Geofence.GEOFENCE_TRANSITION_DWELL -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_DWELL
            else -> com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ALERT_ON_EXIT
        }
        return try {
            val db = DatabaseHelper.getInstance(context.applicationContext)
            var enabled = true
            db.readableDatabase.rawQuery(
                "SELECT $alertFlagCol FROM ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME} " +
                "WHERE ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ? " +
                "ORDER BY CASE WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 0 " +
                "WHEN ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? THEN 1 ELSE 2 END LIMIT 1",
                arrayOf(rawZoneId, myAgentId, myUid)
            ).use { c ->
                if (c.moveToFirst() && !c.isNull(0)) {
                    enabled = c.getInt(0) == 1
                }
            }
            enabled
        } catch (e: Exception) {
            SystemLogger.w(TAG, "SafeZoneUserMapTable alert flag check fallback: ${e.message}")
            true
        }
    }

    @JvmStatic
    fun hasLatchState(
        context: Context,
        rawZoneId: String,
        myAgentId: String,
        myUid: String
    ): Boolean {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        if (prefs.getString("GEOFENCE_LATCH_STATE_${rawZoneId}_${myAgentId}", null) != null) return true
        return try {
            val db = DatabaseHelper.getInstance(appContext)
            db.readableDatabase.rawQuery(
                "SELECT ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_CURRENT_STATE} " +
                "FROM ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.TABLE_NAME} " +
                "WHERE ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_ZONE_ID} = ? " +
                "AND (${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.SafeZoneUserMapTable.COL_IDENTITY_ID} = ?) " +
                "LIMIT 1",
                arrayOf(rawZoneId, myAgentId, myUid)
            ).use { c ->
                c.moveToFirst() && !c.isNull(0) && c.getString(0).isNotBlank()
            }
        } catch (_: Exception) {
            false
        }
    }

    @JvmOverloads
    @JvmStatic
    fun dispatchTransition(
        context: Context,
        rawZoneId: String,
        rawRequestId: String,
        zoneName: String,
        geofenceTransition: Int,
        triggerLat: Double? = null,
        triggerLng: Double? = null,
        suppressOsPopup: Boolean = false,
        isInitialInside: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        val db = DatabaseHelper.getInstance(appContext)
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        val userName = prefs.getString("user_nickname", "Agent") ?: "Agent"
        val myUid = FirebaseAuth.getInstance().uid ?: "NULL_IDENTITY"
        val myAgentId = prefs.getString("agent_id", null)
            ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)

        val transitionName = when {
            isInitialInside && geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER -> "ALREADY_INSIDE"
            geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER -> "ENTERED"
            geofenceTransition == Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELLING"
            else -> "EXITED"
        }
        val transitionTag = when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> "IN"
            Geofence.GEOFENCE_TRANSITION_DWELL -> "DWELL"
            else -> "OUT"
        }

        var groupId = prefs.getString("active_group", null)
        if (groupId.isNullOrBlank() || groupId.startsWith("LOCAL_SANDBOX")) {
            groupId = "GRP_$myAgentId"
        }

        val cleanZoneId = FirebaseComm.sanitizePathKey(rawZoneId)
        val cleanHostCodeForCheck = FirebaseComm.sanitizePathKey(
            db.getSafeZoneCreatorAgentId(cleanZoneId)
                ?: prefs.getString("agent_id", null)
                ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)
                ?: db.resolveAgentIdLocally(myUid)
                ?: groupId
        )
        val cleanTargetCodeForCheck = FirebaseComm.sanitizePathKey(
            prefs.getString("agent_id", null)
                ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)
                ?: db.resolveAgentIdLocally(myUid)
                ?: myUid
        )

        // 🛡️ G7 REINSTALL / CLEAR-DATA GUARD: Check RTDB last known state before firing ALREADY_INSIDE
        if (isInitialInside && geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER && !groupId.startsWith("LOCAL_SANDBOX")) {
            FirebaseComm.getGeofencingTargetDeviceRef(cleanHostCodeForCheck, cleanZoneId, cleanTargetCodeForCheck)
                .child("current_state")
                .get()
                .addOnSuccessListener { snap ->
                    val remoteState = snap.getValue(String::class.java)?.trim()?.uppercase(Locale.ROOT).orEmpty()
                    if (remoteState == "IN" || remoteState == "DWELL" || remoteState == "ENTERED" || remoteState == "ALREADY_INSIDE") {
                        val cleanSelfKey = FirebaseComm.sanitizePathKey(myAgentId)
                        prefs.edit()
                            .putString("GEOFENCE_LATCH_STATE_${rawZoneId}_${myAgentId}", "ENTERED")
                            .putString("FCM_ZONE_STATE_${cleanSelfKey}_${cleanZoneId}", "ENTERED")
                            .apply()
                        SystemLogger.i(TAG, "GEOFENCE_G7_ALREADY_IN_CLOUD: Suppressed duplicate ALREADY_INSIDE for [$zoneName] (remoteState=$remoteState).")
                        onComplete?.invoke()
                    } else {
                        performDispatchTransition(
                            appContext = appContext,
                            db = db,
                            prefs = prefs,
                            rawZoneId = rawZoneId,
                            rawRequestId = rawRequestId,
                            zoneName = zoneName,
                            geofenceTransition = geofenceTransition,
                            triggerLat = triggerLat,
                            triggerLng = triggerLng,
                            suppressOsPopup = suppressOsPopup,
                            isInitialInside = true,
                            userName = userName,
                            myUid = myUid,
                            myAgentId = myAgentId,
                            transitionName = transitionName,
                            transitionTag = transitionTag,
                            groupId = groupId,
                            cleanZoneId = cleanZoneId
                        )
                        onComplete?.invoke()
                    }
                }
                .addOnFailureListener {
                    // Fail-open when offline so a genuine first-time inside alert is not dropped
                    performDispatchTransition(
                        appContext = appContext,
                        db = db,
                        prefs = prefs,
                        rawZoneId = rawZoneId,
                        rawRequestId = rawRequestId,
                        zoneName = zoneName,
                        geofenceTransition = geofenceTransition,
                        triggerLat = triggerLat,
                        triggerLng = triggerLng,
                        suppressOsPopup = suppressOsPopup,
                        isInitialInside = true,
                        userName = userName,
                        myUid = myUid,
                        myAgentId = myAgentId,
                        transitionName = transitionName,
                        transitionTag = transitionTag,
                        groupId = groupId,
                        cleanZoneId = cleanZoneId
                    )
                    onComplete?.invoke()
                }
            return
        }

        performDispatchTransition(
            appContext = appContext,
            db = db,
            prefs = prefs,
            rawZoneId = rawZoneId,
            rawRequestId = rawRequestId,
            zoneName = zoneName,
            geofenceTransition = geofenceTransition,
            triggerLat = triggerLat,
            triggerLng = triggerLng,
            suppressOsPopup = suppressOsPopup,
            isInitialInside = isInitialInside,
            userName = userName,
            myUid = myUid,
            myAgentId = myAgentId,
            transitionName = transitionName,
            transitionTag = transitionTag,
            groupId = groupId,
            cleanZoneId = cleanZoneId
        )
        onComplete?.invoke()
    }

    private fun performDispatchTransition(
        appContext: Context,
        db: DatabaseHelper,
        prefs: android.content.SharedPreferences,
        rawZoneId: String,
        rawRequestId: String,
        zoneName: String,
        geofenceTransition: Int,
        triggerLat: Double?,
        triggerLng: Double?,
        suppressOsPopup: Boolean,
        isInitialInside: Boolean,
        userName: String,
        myUid: String,
        myAgentId: String,
        transitionName: String,
        transitionTag: String,
        groupId: String,
        cleanZoneId: String
    ) {
        val now = System.currentTimeMillis()
        val dateFormatted = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
        val timeFormatted = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(now))
        val dateTimeFormatted = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(now))
        val shortDateTime = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(now))

        // 🌳 GEOFENCING TREE DISPATCH: Creator -> SafeZone -> Target Device -> Notifications (Group by Date)
        if (!groupId.startsWith("LOCAL_SANDBOX")) {
            try {
                val cleanGroupId = FirebaseComm.sanitizePathKey(groupId)
                val creatorFromDb = db.getSafeZoneCreatorAgentId(cleanZoneId)
                val hostDeviceCode = creatorFromDb
                    ?: prefs.getString("agent_id", null)
                    ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)
                    ?: db.resolveAgentIdLocally(myUid)
                    ?: cleanGroupId
                val cleanHostCode = FirebaseComm.sanitizePathKey(hostDeviceCode)
                val targetDeviceCode = prefs.getString("agent_id", null)
                    ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)
                    ?: db.resolveAgentIdLocally(myUid)
                    ?: myUid
                val cleanTargetCode = FirebaseComm.sanitizePathKey(targetDeviceCode)

                val eventId = "EVT_${now}_${cleanTargetCode.takeLast(4)}"
                val avatarId = prefs.getString("avatar_id", null)
                    ?: prefs.getString("user_avatar_id", null)
                    ?: "butterfly"

                var snapLat: Double? = null
                var snapLng: Double? = null
                if (transitionTag == "IN" && RegistryManager.isGeofenceSnapCenterEnabled(appContext)) {
                    try {
                        val zoneModel = db.getSafeZoneById(cleanZoneId)
                        if (zoneModel != null && zoneModel.lat != 0.0 && zoneModel.lng != 0.0) {
                            snapLat = zoneModel.lat
                            snapLng = zoneModel.lng
                        }
                    } catch (_: Exception) {}
                }

                writeRtdbTransitionSnapshot(
                    cleanGroupId = cleanGroupId,
                    cleanHostCode = cleanHostCode,
                    cleanTargetCode = cleanTargetCode,
                    cleanZoneId = cleanZoneId,
                    zoneName = zoneName,
                    userName = userName,
                    avatarId = avatarId,
                    transitionTag = transitionTag,
                    eventId = eventId,
                    now = now,
                    dateFormatted = dateFormatted,
                    timeFormatted = timeFormatted,
                    dateTimeFormatted = dateTimeFormatted,
                    shortDateTime = shortDateTime,
                    snapLat = snapLat,
                    snapLng = snapLng,
                    mutedSilent = suppressOsPopup,
                    isInitialInside = isInitialInside
                )

                // ⚡ OPTION A V2 DUAL-RUN: Emit deterministic event to /zone_events/{zoneId}/{eventId} when flag is enabled
                if (RegistryManager.isRtdbV2PipelineEnabled(appContext)) {
                    val v2Transition = when {
                        isInitialInside && transitionTag == "IN" -> "ALREADY_INSIDE"
                        transitionTag == "IN" -> "ENTER"
                        transitionTag == "DWELL" -> "DWELL"
                        else -> "EXIT"
                    }
                    val debounceMs = RegistryManager.getGeofenceJitterDebounceMs(appContext)
                    val deterministicEventId = computeDeterministicEventId(cleanTargetCode, cleanZoneId, v2Transition, now, debounceMs)
                    writeRtdbZoneEventV2(
                        zoneId = cleanZoneId,
                        eventId = deterministicEventId,
                        zoneName = zoneName,
                        actorDeviceId = cleanTargetCode,
                        actorName = userName,
                        creatorUid = cleanHostCode,
                        groupId = cleanGroupId,
                        transition = v2Transition,
                        eventTsMs = now,
                        lat = snapLat ?: triggerLat ?: 0.0,
                        lng = snapLng ?: triggerLng ?: 0.0,
                        mutedSilent = suppressOsPopup,
                        isInitialInside = isInitialInside
                    )
                }

                // 🛰️ SINGLE CANONICAL DISPATCH (1-IN / 1-OUT): Queue FCM push if enabled
                val fcmPayload = buildGeofenceFcmPayload(
                    cleanGroupId = cleanGroupId,
                    cleanHostCode = cleanHostCode,
                    cleanTargetCode = cleanTargetCode,
                    transitionName = transitionName,
                    zoneId = cleanZoneId,
                    zoneName = zoneName,
                    userName = userName,
                    now = now,
                    dateFormatted = dateFormatted,
                    timeFormatted = timeFormatted,
                    dateTimeFormatted = dateTimeFormatted,
                    mutedSilent = suppressOsPopup
                )
                if (RegistryManager.isGeofenceFcmRelayEnabled(appContext)) {
                    FirebaseFirestore.getInstance()
                        .collection("fcm_queue").add(fcmPayload)
                        .addOnSuccessListener {
                            SystemLogger.i(TAG, "FCM Push Event Queued for: $zoneName ($transitionName) at $dateTimeFormatted")
                        }
                        .addOnFailureListener { err ->
                            SystemLogger.w(TAG, "FCM queue offline/failed (${err.message}); persisting to PendingSyncQueueTable")
                            enqueueGeofenceAlertFallback(appContext, db, cleanZoneId, cleanTargetCode, transitionTag, fcmPayload, triggerLat, triggerLng)
                        }
                }
            } catch (e: Exception) {
                SystemLogger.e(TAG, "GEOFENCE_CLOUD_DISPATCH_ERR", e)
                val fallbackPayload = buildGeofenceFcmPayload(
                    cleanGroupId = FirebaseComm.sanitizePathKey(groupId),
                    cleanHostCode = myAgentId,
                    cleanTargetCode = myAgentId,
                    transitionName = transitionName,
                    zoneId = cleanZoneId,
                    zoneName = zoneName,
                    userName = userName,
                    now = now,
                    dateFormatted = dateFormatted,
                    timeFormatted = timeFormatted,
                    dateTimeFormatted = dateTimeFormatted,
                    mutedSilent = suppressOsPopup
                )
                enqueueGeofenceAlertFallback(appContext, db, cleanZoneId, myAgentId, transitionName, fallbackPayload, triggerLat, triggerLng)
            }
        }

        // 🔔 UX ALERT: Natively pop short OS notification for the Subject (silent Inbox-only when muted/paused)
        if (!suppressOsPopup && RegistryManager.isGeofenceLocalNotifEnabled(appContext)) {
            AlertManager.showGeofenceNotification(appContext, zoneName, transitionName, userName, now)
        }

        // Sync FCM_ZONE_STATE so RTDB/FCM listeners never duplicate this self-transition (ALREADY_INSIDE latches as ENTERED)
        val cleanSelfKey = FirebaseComm.sanitizePathKey(myAgentId)
        val cleanZoneKey = FirebaseComm.sanitizePathKey(cleanZoneId)
        val normalizedLatch = if (transitionName == "ALREADY_INSIDE") "ENTERED" else transitionName
        appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .edit().putString("FCM_ZONE_STATE_${cleanSelfKey}_${cleanZoneKey}", normalizedLatch).apply()

        // 🚀 MASTER-CHILD CLUSTER SYNC: Local Analytic Archival (V50.0)
        val fallbackOwner = RegistryManager.getOwnerAgentId(appContext)
        val activeUid = prefs.getString("user_uid", fallbackOwner) ?: fallbackOwner
        db.saveGeofenceLog(activeUid, userName, rawRequestId, zoneName, transitionName)
    }

    /**
     * Option A deterministic eventId: sha256(actor_device_id|zone_id|transition|bucket(ts, debounce_ms)).
     * Guarantees idempotency across retries, offline replays, and hardware/software dual triggers.
     */
    @JvmStatic
    fun computeDeterministicEventId(
        actorDeviceId: String,
        zoneId: String,
        transition: String,
        eventTsMs: Long,
        debounceMs: Long
    ): String {
        val safeBucketSize = if (debounceMs > 0L) debounceMs else RegistryManager.DEFAULT_GEOFENCE_JITTER_DEBOUNCE_MS
        val bucket = eventTsMs / safeBucketSize
        val raw = "${actorDeviceId.trim()}|${zoneId.trim()}|${transition.trim().uppercase(Locale.ROOT)}|$bucket"
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }.take(32)
        } catch (_: Exception) {
            "EVT_${bucket}_${actorDeviceId.takeLast(4)}"
        }
    }

    /**
     * Option A V2 publisher: writes one canonical event to /zone_events/{zoneId}/{eventId}.
     */
    @JvmStatic
    fun writeRtdbZoneEventV2(
        zoneId: String,
        eventId: String,
        zoneName: String,
        actorDeviceId: String,
        actorName: String,
        creatorUid: String,
        groupId: String,
        transition: String,
        eventTsMs: Long,
        lat: Double,
        lng: Double,
        mutedSilent: Boolean,
        isInitialInside: Boolean,
        source: String = "DEVICE_TRANSITION"
    ) {
        val shortTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(eventTsMs))
        val verb = when (transition.uppercase(Locale.ROOT)) {
            "EXIT", "EXITED" -> "exited"
            "DWELL", "DWELLING" -> "remained inside"
            "ALREADY_INSIDE" -> "is already inside"
            else -> "entered"
        }
        val packet = mapOf<String, Any>(
            "schema_version" to 1,
            "zone_id" to zoneId,
            "zone_name" to zoneName,
            "actor_device_id" to actorDeviceId,
            "actor_name" to actorName,
            "creator_uid" to creatorUid,
            "group_id" to groupId,
            "transition" to transition.uppercase(Locale.ROOT),
            "event_ts_ms" to eventTsMs,
            "ingested_ts_ms" to System.currentTimeMillis(),
            "lat" to lat,
            "lng" to lng,
            "muted_silent" to mutedSilent,
            "is_initial" to isInitialInside,
            "source" to source,
            "short_title" to zoneName,
            "short_body" to "$actorName $verb $zoneName at $shortTime",
            "time_zone" to java.util.TimeZone.getDefault().id
        )
        FirebaseComm.getZoneEventRef(zoneId, eventId).setValue(packet)
            .addOnSuccessListener {
                SystemLogger.i(TAG, "RTDB_V2_EVENT_WRITTEN: zone=$zoneId eventId=$eventId transition=$transition")
            }
            .addOnFailureListener { err ->
                SystemLogger.w(TAG, "RTDB_V2_EVENT_WRITE_FAILED: ${err.message}")
            }
    }

    @JvmOverloads
    @JvmStatic
    fun replayRtdbTransitionFromPayload(alertMap: Map<String, Any>, onComplete: ((Boolean) -> Unit)? = null) {
        try {
            val rawGroupId = (alertMap["targetGroupId"] as? String).orEmpty()
            val cleanGroupId = if (rawGroupId.isNotBlank() && !rawGroupId.startsWith("LOCAL_SANDBOX")) {
                FirebaseComm.sanitizePathKey(rawGroupId)
            } else ""
            val cleanHostCode = FirebaseComm.sanitizePathKey((alertMap["creator_uid"] as? String).orEmpty())
            val cleanTargetCode = FirebaseComm.sanitizePathKey((alertMap["target_uid"] as? String).orEmpty())
            val cleanZoneId = FirebaseComm.sanitizePathKey((alertMap["zone_id"] as? String).orEmpty())
            if (cleanHostCode.isBlank() || cleanTargetCode.isBlank() || cleanZoneId.isBlank()) {
                onComplete?.invoke(false)
                return
            }

            val zoneName = (alertMap["zone_name"] as? String) ?: cleanZoneId
            val userName = (alertMap["avatar_name"] as? String) ?: cleanTargetCode
            val type = (alertMap["type"] as? String) ?: "GEOFENCE_ENTER"
            val transitionTag = when (type) {
                "GEOFENCE_EXIT" -> "OUT"
                "GEOFENCE_DWELL" -> "DWELL"
                else -> "IN"
            }
            val now = (alertMap["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val dateFormatted = (alertMap["date"] as? String)
                ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
            val timeFormatted = (alertMap["time"] as? String)
                ?: SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(now))
            val dateTimeFormatted = (alertMap["datetime"] as? String)
                ?: SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(now))
            val shortDateTime = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(now))
            val eventId = "EVT_${now}_${cleanTargetCode.takeLast(4)}"

            writeRtdbTransitionSnapshot(
                cleanGroupId = cleanGroupId,
                cleanHostCode = cleanHostCode,
                cleanTargetCode = cleanTargetCode,
                cleanZoneId = cleanZoneId,
                zoneName = zoneName,
                userName = userName,
                avatarId = (alertMap["avatar_id"] as? String) ?: "butterfly",
                transitionTag = transitionTag,
                eventId = eventId,
                now = now,
                dateFormatted = dateFormatted,
                timeFormatted = timeFormatted,
                dateTimeFormatted = dateTimeFormatted,
                shortDateTime = shortDateTime,
                onComplete = onComplete
            )
        } catch (ex: Exception) {
            SystemLogger.w(TAG, "RTDB replay skipped: ${ex.message}")
            onComplete?.invoke(false)
        }
    }

    private fun writeRtdbTransitionSnapshot(
        cleanGroupId: String = "",
        cleanHostCode: String,
        cleanTargetCode: String,
        cleanZoneId: String,
        zoneName: String,
        userName: String,
        avatarId: String,
        transitionTag: String,
        eventId: String,
        now: Long,
        dateFormatted: String,
        timeFormatted: String,
        dateTimeFormatted: String,
        shortDateTime: String,
        snapLat: Double? = null,
        snapLng: Double? = null,
        onComplete: ((Boolean) -> Unit)? = null,
        mutedSilent: Boolean = false,
        isInitialInside: Boolean = false
    ) {
        val treeNotificationPacket = mapOf(
            "event_id" to eventId,
            "transition" to transitionTag,
            "event_type" to when {
                isInitialInside && transitionTag == "IN" -> "ALREADY_INSIDE"
                transitionTag == "IN" -> "ENTER"
                transitionTag == "DWELL" -> "DWELL"
                else -> "EXIT"
            },
            "muted_silent" to mutedSilent,
            "is_initial" to isInitialInside,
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
        val historyTask = targetDeviceRef.child("notifications").child(dateFormatted).child(eventId).setValue(treeNotificationPacket)
        if (onComplete != null) {
            historyTask
                .addOnSuccessListener { onComplete.invoke(true) }
                .addOnFailureListener { onComplete.invoke(false) }
        }
        if (cleanGroupId.isNotBlank() && !cleanGroupId.startsWith("LOCAL_SANDBOX")) {
            FirebaseComm.relationshipsRef.child(cleanGroupId).child("notifications").child(eventId).setValue(
                mapOf(
                    "uid" to cleanTargetCode,
                    "avatar_name" to userName,
                    "zone_id" to cleanZoneId,
                    "zone_name" to zoneName,
                    "status" to transitionTag,
                    "timestamp" to now
                )
            )
        }
        targetDeviceRef.updateChildren(mapOf(
            "device_id" to cleanTargetCode,
            "device_name" to userName,
            "avatar_id" to avatarId,
            "current_state" to transitionTag,
            "last_transition_ts" to now,
            "last_transition_readable" to shortDateTime
        ))

        // 📱 DEVICE NODE (LATEST FINAL DATA & STATE SNAPSHOT)
        val liveUpdateMap = mutableMapOf<String, Any>(
            "current_safe_zone_id" to cleanZoneId,
            "current_safe_zone_name" to zoneName,
            "current_safe_zone_state" to transitionTag,
            "last_geofence_transition_ts" to now,
            "last_geofence_transition_readable" to shortDateTime
        )
        if (snapLat != null && snapLng != null) {
            liveUpdateMap["latitude"] = snapLat
            liveUpdateMap["longitude"] = snapLng
            liveUpdateMap["address"] = "Inside $zoneName Safe Perimeter"
        }
        FirebaseComm.getDeviceRef(cleanTargetCode).child("device").child("live").updateChildren(liveUpdateMap)
    }

    private fun buildGeofenceFcmPayload(
        cleanGroupId: String,
        cleanHostCode: String,
        cleanTargetCode: String,
        transitionName: String,
        zoneId: String,
        zoneName: String,
        userName: String,
        now: Long,
        dateFormatted: String,
        timeFormatted: String,
        dateTimeFormatted: String,
        mutedSilent: Boolean = false
    ): Map<String, Any> {
        val shortTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(now))
        val verb = when (transitionName) {
            "ALREADY_INSIDE" -> "is already inside"
            "EXITED" -> "exited"
            "DWELLING" -> "remained inside"
            else -> "entered"
        }
        return mapOf(
            "targetGroupId" to cleanGroupId,
            "creator_uid" to cleanHostCode,
            "target_uid" to cleanTargetCode,
            "title" to zoneName,
            "body" to "$userName $verb $zoneName at $shortTime",
            "type" to when (transitionName) {
                "EXITED" -> "GEOFENCE_EXIT"
                "DWELLING" -> "GEOFENCE_DWELL"
                else -> "GEOFENCE_ENTER"
            },
            "is_initial" to (transitionName == "ALREADY_INSIDE").toString(),
            "muted_silent" to mutedSilent.toString(),
            "zone_id" to zoneId,
            "zone_name" to zoneName,
            "avatar_name" to userName,
            "timestamp" to now,
            "date" to dateFormatted,
            "time" to timeFormatted,
            "datetime" to dateTimeFormatted
        )
    }

    private fun enqueueGeofenceAlertFallback(
        context: Context,
        db: DatabaseHelper,
        zoneId: String,
        targetCode: String,
        motionTag: String,
        payload: Map<String, Any>,
        triggerLat: Double?,
        triggerLng: Double?
    ) {
        try {
            val zoneModel = db.getSafeZoneById(zoneId)
            DeviceRepository.getInstance(context).enqueuePendingSync(
                "GEOFENCE_ALERT",
                targetCode,
                triggerLat ?: zoneModel?.lat ?: 0.0,
                triggerLng ?: zoneModel?.lng ?: 0.0,
                0f, 0f, -1, false,
                JSONObject(payload).toString(),
                0f, 0.0, motionTag
            )
        } catch (ex: Exception) {
            SystemLogger.e(TAG, "PendingSync fallback failed: ${ex.message}")
        }
    }
}
