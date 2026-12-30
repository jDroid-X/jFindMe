package com.jdroidx.jfindme.engine.sync

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.local.tables.SyncQueueTable
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.SystemLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 🛰️ MasterDataSyncSentinel: Real-Time Master Data & Multi-Device Fan-Out Sentinel
 *
 * Enterprise Closed-Loop Architecture:
 * 1. Monitors and intercepts local master data mutations (Profile, Safe Zones, Roster, Settings).
 * 2. Instantly pushes metadata & payload to Firebase Realtime Database.
 * 3. Simultaneously fans out change alerts to all connected peer/guardian devices via `/inbox/master_sync`.
 * 4. Listens for incoming peer sync updates in background, reconciles local SQLite caches, and fires ACTION_MASTER_DATA_UPDATED.
 * 5. Queues changes in offline mode and flushes immediately upon network restoration.
 */
object MasterDataSyncSentinel {

    private const val TAG = "MasterDataSyncSentinel"

    // Action Constants
    const val ACTION_MASTER_DATA_UPDATED = "com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED"
    const val EXTRA_CATEGORY = "EXTRA_CATEGORY"
    const val EXTRA_CHANGE_TYPE = "EXTRA_CHANGE_TYPE"
    const val EXTRA_ENTITY_ID = "EXTRA_ENTITY_ID"
    const val EXTRA_SENDER_ID = "EXTRA_SENDER_ID"

    // Category Constants
    const val CATEGORY_PROFILE = "PROFILE"
    const val CATEGORY_SAFE_ZONE = "SAFE_ZONE"
    const val CATEGORY_SETTINGS = "SETTINGS"
    const val CATEGORY_ROSTER = "ROSTER"
    const val CATEGORY_DEVICE_VITALS = "DEVICE_VITALS"

    // Change Types
    const val TYPE_UPSERT = "UPSERT"
    const val TYPE_DELETE = "DELETE"
    const val TYPE_UPDATE = "UPDATE"

    // Active Child Listeners
    private val activeListeners = ConcurrentHashMap<String, ChildEventListener>()
    // 🛡️ Loop & Storm Breaker: Throttles redundant identical master data mutations (<30s cooldown)
    private val recentDispatches = ConcurrentHashMap<String, Long>()
    // 🛡️ Broadcast Storm Breaker: Throttles ACTION_MASTER_DATA_UPDATED broadcasts to max 1 per 2 seconds per category
    private val lastBroadcastMap = ConcurrentHashMap<String, Long>()

    /**
     * Checks if physical internet connectivity is active.
     */
    fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 🚀 Master Dispatch: Intercepts local mutation and broadcasts to Cloud + All Connected Devices.
     * [Variables] appContext, localAgentId, nowEpoch, forensicTs, dispatchKey, lastDispatch, db, metaRef, metadataPacket, entityRef, pairedIds, mutablePayload, peerPacket, sentCount, jobs
     * [Constants] TAG, CATEGORY_PROFILE, CATEGORY_SAFE_ZONE, CATEGORY_SETTINGS, CATEGORY_ROSTER, TYPE_UPSERT, TYPE_DELETE
     * [Dependencies] DatabaseHelper, SyncQueueTable, FirebaseComm, DeviceIdentityHelper, SystemLogger, CoroutineScope, Dispatchers.IO
     * [Integration Points] OfflineSyncManager, ProfileActivity, SettingsActivity, SafeZoneEngine
     */
    @JvmStatic
    @JvmOverloads
    fun notifyMasterDataChanged(
        context: Context,
        category: String,
        changeType: String,
        entityId: String,
        payload: Map<String, Any?> = emptyMap(),
        forceDispatch: Boolean = false
    ) {
        val appContext = context.applicationContext
        val localAgentId = DeviceIdentityHelper.getOrGenerateAgentId(appContext)
        val nowEpoch = System.currentTimeMillis()
        val forensicTs = FirebaseComm.getForensicTimestamp(nowEpoch)

        // 🛡️ DEDUPLICATION & ECHO STORM BREAKER: Cooldown 30s per unique mutation signature (bypassed if forceDispatch=true)
        val dispatchKey = "$category:$changeType:$entityId"
        val lastDispatch = recentDispatches[dispatchKey] ?: 0L
        if (!forceDispatch && nowEpoch - lastDispatch < 30000L) {
            return
        }
        recentDispatches[dispatchKey] = nowEpoch

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = DatabaseHelper.getInstance(appContext)

                // 1. If Offline -> Enqueue into local SQLite SyncQueueTable
                if (!isNetworkAvailable(appContext) || !FirebaseComm.isAuthenticated()) {
                    SystemLogger.w(TAG, "Device offline or unauthenticated. Enqueuing master mutation: $category:$entityId")
                    try {
                        SyncQueueTable.queueItem(db.writableDatabase, "MASTER_$category", entityId)
                    } catch (e: Exception) {
                        SystemLogger.e(TAG, "Failed to enqueue master sync mutation", e)
                    }
                    return@launch
                }

                // 2. Online Mode -> Immediate Cloud Update
                val metaRef = FirebaseComm.devicesRef
                    .child(localAgentId)
                    .child("metadata")
                    .child("master_sync")

                val metadataPacket = mapOf(
                    "last_updated_ts" to nowEpoch,
                    "last_updated_forensic" to forensicTs,
                    "last_updated_server_epoch" to com.google.firebase.database.ServerValue.TIMESTAMP,
                    "category" to category,
                    "change_type" to changeType,
                    "entity_id" to entityId,
                    "source_agent_id" to localAgentId
                )
                metaRef.updateChildren(metadataPacket)

                // If payload is present, mirror to entity node under device
                if (payload.isNotEmpty()) {
                    val entityRef = FirebaseComm.devicesRef
                        .child(localAgentId)
                        .child(category.lowercase())
                        .child(entityId)
                    entityRef.updateChildren(payload)
                }

                SystemLogger.i(TAG, "Local master data pushed to Cloud: $category [$changeType] -> $entityId")

                // 🛡️ ANTI-STORM GUARD: Never fan-out ROSTER DELETE mutations to peer inboxes!
                // Circle tombstones and membership already propagate roster deletions to all devices without flooding inboxes.
                if (category == CATEGORY_ROSTER && changeType == TYPE_DELETE) {
                    return@launch
                }

                // 3. Simultaneous Peer Fan-out: Send to all connected/paired devices in parallel
                val pairedIds = db.getAllPairedDeviceIds()
                if (pairedIds.isNotEmpty()) {
                    val mutablePayload = payload.toMutableMap()
                    if (category == CATEGORY_PROFILE && !mutablePayload.containsKey("avatar_data")) {
                        try {
                            val dir = java.io.File(appContext.filesDir, "avatars")
                            val selfFile = java.io.File(dir, "${localAgentId}_custom.png")
                            val legacyFile = java.io.File(dir, "custom_photo.png")
                            val photo = if (selfFile.exists() && selfFile.length() > 0) selfFile else legacyFile
                            if (photo.exists() && photo.length() > 0) {
                                val bmp = android.graphics.BitmapFactory.decodeFile(photo.absolutePath)
                                if (bmp != null) {
                                    val baos = java.io.ByteArrayOutputStream()
                                    val thumb = android.graphics.Bitmap.createScaledBitmap(bmp, 180, 180, true)
                                    thumb.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, baos)
                                    val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
                                    mutablePayload["avatar_data"] = b64
                                }
                            }
                        } catch (_: Exception) {}
                    }

                    val peerPacket = mapOf(
                        "sender_agent_id" to localAgentId,
                        "category" to category,
                        "change_type" to changeType,
                        "entity_id" to entityId,
                        "timestamp" to nowEpoch,
                        "forensic_time" to forensicTs,
                        "payload" to mutablePayload
                    )

                    // [Variables] pairedIds, peerPacket, sentCount, cleanPeerId, inboxRef | [Constants] TAG | [Dependencies] CoroutineScope, Dispatchers.IO, AtomicInteger, FirebaseComm | [Integration Points] Realtime peer inbox push
                    val sentCount = java.util.concurrent.atomic.AtomicInteger(0)
                    val jobs = pairedIds.map { peerId ->
                        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                            val cleanPeerId = FirebaseComm.sanitizeAgentId(peerId)
                            if (FirebaseComm.isAgentIdValid(cleanPeerId) && cleanPeerId != localAgentId) {
                                try {
                                    val inboxRef = FirebaseComm.devicesRef
                                        .child(cleanPeerId)
                                        .child("inbox")
                                        .child("master_sync")
                                        .push()
                                    inboxRef.setValue(peerPacket)
                                    sentCount.incrementAndGet()
                                } catch (e: Exception) {
                                    SystemLogger.w(TAG, "Failed to fan-out to peer $cleanPeerId: ${e.message}")
                                }
                            }
                        }
                    }
                    SystemLogger.i(TAG, "Simultaneously dispatched parallel master data fan-out to ${pairedIds.size} connected peer targets.")
                }

            } catch (e: Exception) {
                SystemLogger.e(TAG, "Master data sync error: ${e.message}", e)
            }
        }
    }

    /**
     * 📥 Attaches real-time listener to receive master mutations from connected peer devices.
     */
    @JvmStatic
    fun startRealtimePeerSyncListener(context: Context, localAgentId: String) {
        if (!FirebaseComm.isAuthenticated() || !FirebaseComm.isAgentIdValid(localAgentId)) return
        if (activeListeners.containsKey(localAgentId)) return

        val appContext = context.applicationContext
        val inboxRef = FirebaseComm.devicesRef
            .child(localAgentId)
            .child("inbox")
            .child("master_sync")

        // Prune only excess oldest backlog items (>10) without wiping unread messages
        inboxRef.orderByKey().get().addOnSuccessListener { snapshot ->
            if (snapshot.childrenCount > 10) {
                val excess = (snapshot.childrenCount - 5).toInt()
                snapshot.children.take(excess).forEach { it.ref.removeValue() }
            }
        }

        // Limit listener strictly to latest 5 messages
        val inboxQuery = inboxRef.limitToLast(5)

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                // ⚡ Immediately offload inbox processing to IO dispatcher to shield UI thread
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val senderId = snapshot.child("sender_agent_id").getValue(String::class.java) ?: ""
                        val category = snapshot.child("category").getValue(String::class.java) ?: ""
                        val changeType = snapshot.child("change_type").getValue(String::class.java) ?: ""
                        val entityId = snapshot.child("entity_id").getValue(String::class.java) ?: ""

                        if (senderId.isBlank() || entityId.isBlank()) {
                            snapshot.ref.removeValue()
                            return@launch
                        }
                        // Drop redundant roster delete messages from inbox
                        if (category == CATEGORY_ROSTER && changeType == TYPE_DELETE) {
                            snapshot.ref.removeValue()
                            return@launch
                        }

                        SystemLogger.i(TAG, "Incoming master data change from peer $senderId: $category [$changeType] -> $entityId")

                        // Reconcile peer updates in local database cache
                        val db = DatabaseHelper.getInstance(appContext)
                        if (category == CATEGORY_PROFILE && senderId.isNotEmpty()) {
                            val cleanSender = DeviceIdentityHelper.toCanonicalAgentId(senderId)
                            if (db.isDeviceDeleted(cleanSender) || db.isDeviceDeleted(senderId)) return@launch
                            if (!com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(appContext, cleanSender, com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_GPS)) {
                                SystemLogger.w(TAG, "Blocked inbox profile mutation from unpaired/unauthorized sender: $cleanSender")
                                return@launch
                            }
                            val payloadSnap = snapshot.child("payload")

                            // 1. Direct Payload Extraction (Immediate Zero-Latency Decode)
                            val directAvData = payloadSnap.child("avatar_data").value?.toString()
                            val directAvId = payloadSnap.child("avatar_id").value?.toString() ?: "AV_${cleanSender}_01"
                            val directName = payloadSnap.child("name").value?.toString()
                            if (!directAvData.isNullOrEmpty()) {
                                try {
                                    val cleanB64 = if (directAvData.contains(",")) directAvData.substringAfter(",") else directAvData
                                    val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                    val dir = java.io.File(appContext.filesDir, "avatars")
                                    if (!dir.exists()) dir.mkdirs()
                                    for (fname in listOf(senderId, cleanSender, cleanSender.removePrefix("HW_"), "HW_$cleanSender").distinct()) {
                                        java.io.File(dir, "${fname}_custom.png").writeBytes(bytes)
                                    }
                                    val existingRole = db.getRoleForDevice(cleanSender)?.takeIf { it.isNotBlank() && !it.equals("None", ignoreCase = true) } ?: "Member"
                                    val isFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(existingRole)
                                    db.saveRosterNode(cleanSender, directName ?: existingRole, existingRole, "ACTIVE", false, isFriend, qrCode = directAvId, avatarId = directAvId, notifyPeers = false)
                                    db.updateDeviceIdentityAndAvatar(cleanSender, directName, directAvId, notifyCloud = false)
                                    db.commitAnalyticalDossier(cleanSender, mapOf("avatar_id" to directAvId))
                                    snapshot.ref.removeValue()
                                    com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(cleanSender)
                                    com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(senderId)
                                } catch (_: Exception) {}
                            }

                            // 2. Fallback Deep Refresh from Cloud Profile Node (Offloaded to IO thread)
                            FirebaseComm.devicesRef.child(senderId).child("profile").get().addOnSuccessListener { profSnap ->
                                if (!profSnap.exists()) return@addOnSuccessListener
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val name = profSnap.child("name").getValue(String::class.java)
                                            ?: profSnap.child("fullName").getValue(String::class.java) ?: "Member"
                                        val equippedId = profSnap.child("equipped_avatar_id").getValue(Int::class.java)
                                            ?: FirebaseComm.safeInt(profSnap.child("equipped_avatar_id"))
                                        val nestedAv = profSnap.child(cleanSender).child("avatar_id").value?.toString()
                                        val rawAv = profSnap.child("avatar_id").value?.toString()

                                        val resolvedAv = when {
                                            !nestedAv.isNullOrEmpty() && nestedAv.startsWith("AV_") -> nestedAv
                                            equippedId == -1 -> "AV_${cleanSender}_01"
                                            !rawAv.isNullOrEmpty() && rawAv.startsWith("AV_") -> rawAv
                                            !rawAv.isNullOrEmpty() && rawAv != "1" && rawAv != "avatar_custom_1" -> rawAv
                                            equippedId != null && equippedId > 0 -> "avatar_custom_$equippedId"
                                            !rawAv.isNullOrEmpty() -> rawAv
                                            else -> "avatar_custom_1"
                                        }

                                        val avData = profSnap.child("avatar_data").value?.toString()
                                        if (!avData.isNullOrEmpty()) {
                                            try {
                                                val cleanB64 = if (avData.contains(",")) avData.substringAfter(",") else avData
                                                val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                                val dir = java.io.File(appContext.filesDir, "avatars")
                                                if (!dir.exists()) dir.mkdirs()
                                                for (fname in listOf(senderId, cleanSender, cleanSender.removePrefix("HW_"), "HW_$cleanSender").distinct()) {
                                                    java.io.File(dir, "${fname}_custom.png").writeBytes(bytes)
                                                }
                                            } catch (_: Exception) {}
                                        }

                                        val existingRole = db.getRoleForDevice(cleanSender)?.takeIf { it.isNotBlank() && !it.equals("None", ignoreCase = true) } ?: "Member"
                                        val isFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(existingRole)
                                        db.saveRosterNode(cleanSender, name, existingRole, "ACTIVE", false, isFriend, qrCode = resolvedAv, avatarId = resolvedAv, notifyPeers = false)
                                        snapshot.ref.removeValue()
                                        db.updateDeviceIdentityAndAvatar(cleanSender, name, resolvedAv, notifyCloud = false)
                                        db.commitAnalyticalDossier(cleanSender, mapOf("avatar_id" to resolvedAv, "equipped_avatar_id" to (equippedId ?: 1).toString()))
                                        com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(cleanSender)
                                        com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(senderId)
                                    } catch (e: Exception) {
                                        SystemLogger.w(TAG, "Profile deep refresh IO note for $senderId: ${e.message}")
                                    }
                                }
                            }
                        }

                        // Broadcast event to UI components with 2s debounce per category
                        val nowEpoch = System.currentTimeMillis()
                        val bcastKey = "$category:$changeType"
                        val lastBcast = lastBroadcastMap[bcastKey] ?: 0L
                        if (nowEpoch - lastBcast >= 2000L) {
                            lastBroadcastMap[bcastKey] = nowEpoch
                            val intent = Intent(ACTION_MASTER_DATA_UPDATED).apply {
                                putExtra(EXTRA_CATEGORY, category)
                                putExtra(EXTRA_CHANGE_TYPE, changeType)
                                putExtra(EXTRA_ENTITY_ID, entityId)
                                putExtra(EXTRA_SENDER_ID, senderId)
                                setPackage(appContext.packageName)
                            }
                            appContext.sendBroadcast(intent)
                        }
                    } catch (e: Exception) {
                        SystemLogger.e(TAG, "Failed to process incoming peer master sync", e)
                    }
                }
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                SystemLogger.w(TAG, "Peer sync inbox listener cancelled: ${error.message}")
            }
        }

        inboxQuery.addChildEventListener(listener)
        activeListeners[localAgentId] = listener
        SystemLogger.i(TAG, "Real-time master sync inbox listener registered for $localAgentId")
    }

    /**
     * 🛑 Detaches real-time listener when service stops.
     */
    @JvmStatic
    fun stopRealtimePeerSyncListener(localAgentId: String) {
        val listener = activeListeners.remove(localAgentId) ?: return
        try {
            FirebaseComm.devicesRef
                .child(localAgentId)
                .child("inbox")
                .child("master_sync")
                .removeEventListener(listener)
            SystemLogger.i(TAG, "Real-time master sync inbox listener detached for $localAgentId")
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Error detaching peer sync listener: ${e.message}")
        }
    }

    private val isAuthRetryScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
    private var authListener: com.google.firebase.auth.FirebaseAuth.AuthStateListener? = null
    private val authRetryHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var authRetryRunnable: Runnable? = null

    private fun cancelPendingAuthRetry() {
        authRetryRunnable?.let {
            authRetryHandler.removeCallbacks(it)
            authRetryRunnable = null
        }
        try {
            authListener?.let { com.google.firebase.auth.FirebaseAuth.getInstance().removeAuthStateListener(it) }
            authListener = null
        } catch (_: Exception) {}
        isAuthRetryScheduled.set(false)
    }

    /**
     * [Variables] appContext, auth, authListener, retryDelayMs | [Constants] TAG | [Dependencies] FirebaseAuth, Handler, Looper, RegistryManager | [Integration Points] MasterDataSyncSentinel, OfflineSyncManager
     * GAP-06: Schedules Auth retry listener & configurable backoff timer to ensure queued mutations are never stalled when network arrives before Auth token.
     */
    private fun scheduleAuthRetry(appContext: Context) {
        if (!isAuthRetryScheduled.compareAndSet(false, true)) return

        try {
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            authListener = object : com.google.firebase.auth.FirebaseAuth.AuthStateListener {
                override fun onAuthStateChanged(fbAuth: com.google.firebase.auth.FirebaseAuth) {
                    if (fbAuth.currentUser != null) {
                        cancelPendingAuthRetry()
                        SystemLogger.i(TAG, "Firebase Auth established via listener! Retrying flushPendingMasterSyncQueue.")
                        flushPendingMasterSyncQueue(appContext)
                    }
                }
            }
            auth.addAuthStateListener(authListener!!)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Failed to attach AuthStateListener: ${e.message}")
        }

        // Self-healing node re-auth (single-flight + cooldown inside FirebasePairingManager)
        try {
            com.jdroidx.jfindme.engine.sync.FirebasePairingManager.ensureNodeAuthReady(appContext) { authed ->
                if (authed) {
                    cancelPendingAuthRetry()
                    SystemLogger.i(TAG, "Self-healing node FirebaseAuth succeeded! Flushing master sync queue.")
                    flushPendingMasterSyncQueue(appContext)
                }
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Self-healing node auth trigger error: ${e.message}")
        }

        val retryDelayMs = com.jdroidx.jfindme.utils.RegistryManager.getNodeAuthCooldownSec(appContext) * 1000L
        authRetryRunnable?.let { authRetryHandler.removeCallbacks(it) }
        val runnable = Runnable {
            cancelPendingAuthRetry()
            if (isNetworkAvailable(appContext)) {
                flushPendingMasterSyncQueue(appContext)
            }
        }
        authRetryRunnable = runnable
        authRetryHandler.postDelayed(runnable, retryDelayMs)
    }

    /**
     * 🔄 Drains pending master data mutations queued in SQLite SyncQueueTable while device was offline.
     */
    @JvmStatic
    fun flushPendingMasterSyncQueue(context: Context) {
        val appContext = context.applicationContext
        if (!isNetworkAvailable(appContext)) return
        if (!FirebaseComm.isAuthenticated()) {
            SystemLogger.w(TAG, "Firebase Auth not ready during flushPendingMasterSyncQueue. Scheduling auth listener & retry.")
            scheduleAuthRetry(appContext)
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = DatabaseHelper.getInstance(appContext)
                val sqliteDb = db.readableDatabase
                val pendingList = mutableListOf<Triple<Int, String, String>>()

                sqliteDb.rawQuery(
                    "SELECT ${SyncQueueTable.COL_SYNC_ID}, ${SyncQueueTable.COL_ENTITY_TYPE}, ${SyncQueueTable.COL_ENTITY_ID} FROM ${SyncQueueTable.TABLE_NAME} WHERE ${SyncQueueTable.COL_STATUS} = 'PENDING' AND ${SyncQueueTable.COL_ENTITY_TYPE} LIKE 'MASTER_%' LIMIT 50",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val syncId = cursor.getInt(0)
                        val entityType = cursor.getString(1)
                        val entityId = cursor.getString(2)
                        pendingList.add(Triple(syncId, entityType, entityId))
                    }
                }

                if (pendingList.isEmpty()) return@launch

                SystemLogger.i(TAG, "Draining ${pendingList.size} pending master sync mutations from offline queue.")

                for ((syncId, entityType, entityId) in pendingList) {
                    val category = entityType.removePrefix("MASTER_")
                    val payload = mutableMapOf<String, Any?>()

                    if (category == CATEGORY_PROFILE) {
                        try {
                            val targetInternalId = db.resolveInternalId(entityId)
                            val profCursor = if (targetInternalId != -1L) {
                                sqliteDb.query(
                                    com.jdroidx.jfindme.data.local.tables.UserProfileTable.TABLE_NAME,
                                    null,
                                    "${com.jdroidx.jfindme.data.local.tables.UserProfileTable.COL_IDENTITY_ID} = ?",
                                    arrayOf(targetInternalId.toString()),
                                    null, null, null, "1"
                                )
                            } else null
                            profCursor?.use { c ->
                                if (c.moveToFirst()) {
                                    for (colName in c.columnNames) {
                                        payload[colName] = c.getString(c.getColumnIndexOrThrow(colName)) ?: ""
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            SystemLogger.w(TAG, "Profile payload lookup note: ${e.message}")
                        }
                    } else if (category == CATEGORY_SAFE_ZONE) {
                        try {
                            val zoneCursor = sqliteDb.query(
                                com.jdroidx.jfindme.data.local.tables.SafeZoneTable.TABLE_NAME,
                                null,
                                "${com.jdroidx.jfindme.data.local.tables.SafeZoneTable.COL_ZONE_ID} = ?",
                                arrayOf(entityId),
                                null, null, null
                            )
                            zoneCursor.use { c ->
                                if (c.moveToFirst()) {
                                    for (colName in c.columnNames) {
                                        val idx = c.getColumnIndexOrThrow(colName)
                                        if (c.getType(idx) == android.database.Cursor.FIELD_TYPE_FLOAT) {
                                            payload[colName] = c.getDouble(idx)
                                        } else if (c.getType(idx) == android.database.Cursor.FIELD_TYPE_INTEGER) {
                                            payload[colName] = c.getLong(idx)
                                        } else {
                                            payload[colName] = c.getString(idx) ?: ""
                                        }
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            SystemLogger.w(TAG, "Safe zone payload lookup note: ${e.message}")
                        }
                    } else if (category == CATEGORY_SETTINGS || category == "POLICY") {
                        try {
                            val policyCursor = sqliteDb.query(
                                com.jdroidx.jfindme.data.local.tables.DevicePolicyTable.TABLE_NAME,
                                null, null, null, null, null, null, "1"
                            )
                            policyCursor.use { c ->
                                if (c.moveToFirst()) {
                                    for (colName in c.columnNames) {
                                        payload[colName] = c.getString(c.getColumnIndexOrThrow(colName)) ?: ""
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            SystemLogger.w(TAG, "Policy payload lookup note: ${e.message}")
                        }
                    }

                    // 🛡️ Force dispatch to bypass 30s deduplication cooldown when draining offline queue
                    notifyMasterDataChanged(appContext, category, TYPE_UPSERT, entityId, payload, forceDispatch = true)
                    SyncQueueTable.markSuccess(db.writableDatabase, syncId)
                }
            } catch (e: Exception) {
                SystemLogger.e(TAG, "Error draining pending master sync queue: ${e.message}", e)
            }
        }
    }
}
