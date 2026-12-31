package com.jdroidx.jfindme.engine.alert

import android.content.Context
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * ============================================================================
 * [Variables]          : activeQueries, activeListeners, sessionStartMs
 * [Constants]          : TAG, PREFS_NAME, PREF_LAST_PRUNE_MS, PRUNE_INTERVAL_MS,
 *                        CHANNEL_RTDB_F1, PRUNE_BATCH_LIMIT
 * [Dependencies]       : FirebaseComm, DatabaseHelper, AlertManager,
 *                        RegistryManager, DeviceIdentityHelper, SystemLogger
 * [Integration Points] : TrackingService (onCreate/onDestroy), FCMService (shared dedup keys)
 * [OOPS MVC Structure] : Controller (Remote RTDB stream -> Model SQLite Inbox -> View AlertManager)
 * [Valuebase Decoupling]: Gated by RegistryManager.isRtdbV2PipelineEnabled & getZoneRetentionDays
 * [Performance]        : Queries startAt(sessionStartMs) (zero history download on Spark free tier);
 *                        prunes expired records at most once per 24h (limitToFirst(100)).
 * ============================================================================
 *
 * F1 (Spark $0 Testing Mode): Pure RTDB live listener on `/zone_events/{zoneId}`
 * with shared `event_id` deduplication, delivery ack to `/event_acks/{eventId}/{selfId}`,
 * and on-device rolling retention pruning (zero Blaze / Cloud Functions required).
 */
object ZoneEventRtdbListener {
    private const val TAG = "ZoneEventRtdbListener"
    private const val PREFS_NAME = "system_registry"
    private const val PREF_LAST_PRUNE_MS = "pref_zone_events_last_prune_ms"
    private const val PRUNE_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val PRUNE_BATCH_LIMIT = 100
    private const val CHANNEL_RTDB_F1 = "RTDB_F1"

    private val activeQueries = ConcurrentHashMap<String, Query>()
    private val activeListeners = ConcurrentHashMap<String, ChildEventListener>()
    @Volatile
    private var sessionStartMs: Long = 0L

    /**
     * Synchronizes live `/zone_events/{zoneId}` listeners with the device's non-archived
     * SafeZones (including paused zones per G6). Completely idle when V2 toggle is off.
     */
    @JvmStatic
    fun syncListeners(context: Context) {
        val appContext = context.applicationContext
        if (!RegistryManager.isRtdbV2PipelineEnabled(appContext)) {
            if (activeListeners.isNotEmpty()) {
                SystemLogger.i(TAG, "V2 pipeline toggle is OFF — detaching F1 RTDB listeners.")
                stopAll()
            }
            return
        }
        if (!FirebaseComm.isAuthenticated()) {
            SystemLogger.w(TAG, "F1 listener deferred — user not authenticated.")
            return
        }

        if (sessionStartMs == 0L) {
            // Allow small clock-skew tolerance (60s) without downloading historical backlog
            sessionStartMs = System.currentTimeMillis() - 60_000L
        }

        val zones = try {
            DatabaseHelper.getInstance(appContext).getActiveSafeZones(includePaused = true)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Failed to load active SafeZones for F1: ${e.message}")
            return
        }

        val desiredZoneIds = zones
            .map { FirebaseComm.sanitizePathKey(it.zoneId) }
            .filter { it.isNotBlank() }
            .toSet()

        // Detach removed/archived zones
        for (existingZoneId in activeListeners.keys.toList()) {
            if (!desiredZoneIds.contains(existingZoneId)) {
                detachZone(existingZoneId)
            }
        }

        // Attach newly added zones
        for (zoneId in desiredZoneIds) {
            if (!activeListeners.containsKey(zoneId)) {
                attachZone(appContext, zoneId)
            }
        }

        maybePruneExpiredEvents(appContext, desiredZoneIds)
    }

    @JvmStatic
    fun stopAll() {
        for (zoneId in activeListeners.keys.toList()) {
            detachZone(zoneId)
        }
        sessionStartMs = 0L
    }

    private fun detachZone(zoneId: String) {
        val listener = activeListeners.remove(zoneId)
        val query = activeQueries.remove(zoneId)
        if (listener != null && query != null) {
            try {
                query.removeEventListener(listener)
            } catch (_: Exception) {}
        }
    }

    private fun attachZone(appContext: Context, zoneId: String) {
        val query = FirebaseComm.zoneEventsRef
            .child(zoneId)
            .orderByChild("event_ts_ms")
            .startAt(sessionStartMs.toDouble())

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                handleIncomingZoneEvent(appContext, zoneId, snapshot)
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                // Immutable event log: ignore updates
            }

            override fun onChildRemoved(snapshot: DataSnapshot) {
                // Pruned by TTL
            }

            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}

            override fun onCancelled(error: DatabaseError) {
                SystemLogger.w(TAG, "F1 listener cancelled for zone '$zoneId': ${error.message}")
                detachZone(zoneId)
            }
        }

        activeQueries[zoneId] = query
        activeListeners[zoneId] = listener
        query.addChildEventListener(listener)
        SystemLogger.i(TAG, "F1 RTDB listener attached for zone '$zoneId' (startAt=$sessionStartMs).")
    }

    /**
     * Shares the exact same `FCM_LAST_EVENT_ID_*` and `FCM_LAST_GEOFENCE_STATE_*` keys
     * with `FCMService.kt` so an event delivered via both FCM and RTDB is processed ONCE.
     */
    internal fun handleIncomingZoneEvent(appContext: Context, zoneId: String, snapshot: DataSnapshot) {
        try {
            val eventId = snapshot.key?.trim().orEmpty()
            if (eventId.isBlank()) return

            val actorId = snapshot.child("actor_device_id").getValue(String::class.java)?.trim().orEmpty()
            val selfId = DeviceIdentityHelper.getOrGenerateAgentId(appContext)?.trim().orEmpty()
            if (actorId.isBlank() || selfId.isBlank()) return

            // Skip self-echo: the moving device already logs its own local transition immediately
            if (actorId.equals(selfId, ignoreCase = true)) {
                return
            }

            val zoneName = snapshot.child("zone_name").getValue(String::class.java)?.trim().orEmpty()
                .ifBlank { zoneId }
            val actorName = snapshot.child("actor_name").getValue(String::class.java)?.trim().orEmpty()
                .ifBlank { actorId }
            val rawTransition = snapshot.child("transition").getValue(String::class.java)?.trim().orEmpty()
                .uppercase(Locale.ROOT)
            val isInitial = snapshot.child("is_initial").getValue(Boolean::class.java) == true
            val isMutedSilent = snapshot.child("muted_silent").getValue(Boolean::class.java) == true
            val evtTs = snapshot.child("event_ts_ms").getValue(Long::class.java) ?: System.currentTimeMillis()
            val lat = snapshot.child("lat").getValue(Double::class.java) ?: 0.0
            val lng = snapshot.child("lng").getValue(Double::class.java) ?: 0.0

            val normalizedTransition = when (rawTransition) {
                "IN", "ENTER", "ENTERED" -> "ENTERED"
                "OUT", "EXIT", "EXITED" -> "EXITED"
                "DWELL", "DWELLING" -> "DWELLING"
                "ALREADY_INSIDE" -> "ALREADY_INSIDE"
                else -> rawTransition.ifBlank { "ENTERED" }
            }
            val displayState = if (isInitial && normalizedTransition == "ENTERED") "ALREADY_INSIDE" else normalizedTransition
            val normalizedLatch = if (displayState == "ALREADY_INSIDE") "ENTERED" else normalizedTransition

            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val targetKey = actorId.uppercase(Locale.ROOT)
            val zoneIdKey = zoneId.uppercase(Locale.ROOT)
            val stateKey = "FCM_LAST_GEOFENCE_STATE_${targetKey}_${zoneIdKey}"
            val eventIdKey = "FCM_LAST_EVENT_ID_${targetKey}_${zoneIdKey}"

            val lastSeenEventId = prefs.getString(eventIdKey, null)
            val lastState = prefs.getString(stateKey, null)
            if (eventId == lastSeenEventId) {
                return
            }
            if (lastState != null && lastState.equals(normalizedLatch, ignoreCase = true)) {
                SystemLogger.i(TAG, "F1_GEOFENCE_DORMANT: '$zoneId' already '$normalizedLatch' for '$actorId'. Muting.")
                return
            }

            prefs.edit()
                .putString(stateKey, normalizedLatch)
                .putString(eventIdKey, eventId)
                .apply()

            if (!isMutedSilent) {
                AlertManager.showGeofenceNotification(appContext, zoneName, displayState, actorName, evtTs)
            }

            DatabaseHelper.getInstance(appContext)
                .saveGeofenceLog(actorId, actorName, zoneId, zoneName, displayState, lat, lng, evtTs)

            writeDeliveryAck(eventId, selfId, isMutedSilent)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "F1 handleIncomingZoneEvent error: ${e.message}")
        }
    }

    private fun writeDeliveryAck(eventId: String, selfId: String, isMutedSilent: Boolean) {
        try {
            FirebaseComm.getEventAckRef(eventId, selfId).setValue(
                mapOf(
                    "received_at_ms" to System.currentTimeMillis(),
                    "channel" to CHANNEL_RTDB_F1,
                    "muted_silent" to isMutedSilent
                )
            )
        } catch (e: Exception) {
            SystemLogger.w(TAG, "F1_ACK_SKIPPED: ${e.message}")
        }
    }

    /**
     * Spark-safe on-device rolling pruner (replaces Blaze `onSchedule("every 24 hours")`).
     * Deletes only events older than `retention_days` (default 30) created by this device.
     */
    private fun maybePruneExpiredEvents(appContext: Context, zoneIds: Set<String>) {
        if (zoneIds.isEmpty()) return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastPrune = prefs.getLong(PREF_LAST_PRUNE_MS, 0L)
        if (now - lastPrune < PRUNE_INTERVAL_MS) return

        val selfId = DeviceIdentityHelper.getOrGenerateAgentId(appContext)?.trim().orEmpty()
        if (selfId.isBlank()) return

        val retentionDays = RegistryManager.getZoneRetentionDays(appContext).coerceIn(1, 365)
        val cutoffMs = now - (retentionDays * 24L * 60L * 60L * 1000L)
        prefs.edit().putLong(PREF_LAST_PRUNE_MS, now).apply()

        for (zoneId in zoneIds) {
            val pruneQuery = FirebaseComm.zoneEventsRef
                .child(zoneId)
                .orderByChild("event_ts_ms")
                .endAt(cutoffMs.toDouble())
                .limitToFirst(PRUNE_BATCH_LIMIT)

            pruneQuery.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var pruned = 0
                    for (child in snapshot.children) {
                        val actor = child.child("actor_device_id").getValue(String::class.java).orEmpty()
                        val creator = child.child("creator_uid").getValue(String::class.java).orEmpty()
                        if (actor.equals(selfId, ignoreCase = true) || creator.equals(selfId, ignoreCase = true)) {
                            child.ref.removeValue()
                            pruned++
                        }
                    }
                    if (pruned > 0) {
                        SystemLogger.i(TAG, "F1_TTL_PRUNE: Removed $pruned expired events (>${retentionDays}d) in zone '$zoneId'.")
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    SystemLogger.w(TAG, "F1_TTL_PRUNE_CANCELLED for '$zoneId': ${error.message}")
                }
            })
        }
    }
}
