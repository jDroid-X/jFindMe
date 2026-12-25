package com.jdroidx.jfindme.ui.management

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.jdroidx.jfindme.data.repository.DeviceRepository
import androidx.lifecycle.viewModelScope
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import android.content.Context
import kotlinx.coroutines.launch

data class GeofenceNotification(
    val id: String = "",
    val avatarName: String = "",
    val status: String = "", // "IN" or "OUT"
    val timestamp: Long = 0,
    val zoneName: String = "",
    val readableTime: String = "",
    val date: String = "",
    val time: String = "",
    val agentId: String = ""
)

/**
 * GeofenceNotificationViewModel: Reactive Logic for Transition Reporting Hub.
 * Hybrid Mode: Prioritizes V42 Forensic Local Database for analytic integrity.
 */
class GeofenceNotificationViewModel(application: Application) : AndroidViewModel(application) {

    // [Variables] db: DeviceRepository | [Constants] None | [Dependencies] DeviceRepository | [Integration Points] OOPS MVC Decoupled Repository
    private val db = DeviceRepository.getInstance(application)
    private val _notifications = MutableLiveData<List<GeofenceNotification>>()
    val notifications: LiveData<List<GeofenceNotification>> = _notifications
    
    private var cloudListener: ValueEventListener? = null
    private val geofencingTreeListeners = mutableMapOf<String, ValueEventListener>()

    init {
        fetchNotifications()
        setupCloudSync()
    }

    private val processedNodeKeys = mutableSetOf<String>()

    private fun setupCloudSync() {
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) return
        // 🛰️ MISSION ARCHITECTURE: Listen to Group Cloud Matrix for Node Transitions
        val prefs = getApplication<Application>().getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val groupId = prefs.getString("active_group", null)
        val cleanGroupId = if (!groupId.isNullOrBlank() && !groupId.startsWith("LOCAL_SANDBOX")) {
            com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(groupId)
        } else {
            ""
        }

        val selfHostCode = prefs.getString("agent_id", null)
            ?: db.resolveAgentIdLocally(com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: "")
            ?: cleanGroupId
        val cleanSelfCode = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(selfHostCode)

        // Stream 1: Relationship Notifications Node (strictly filtered to self, connected PERM_GEOFENCE peers, or locally known SafeZones)
        if (cleanGroupId.isNotEmpty()) {
            val ref = com.jdroidx.jfindme.data.remote.FirebaseComm.relationshipsRef.child(cleanGroupId).child("notifications")
        cloudListener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                viewModelScope.launch {
                    val connectedIds = db.getConnectedDeviceIds(cleanSelfCode)
                    var hasNewLogs = false
                    snapshot.children.forEach { node ->
                        val nodeKey = node.key ?: ""
                        if (nodeKey.isNotEmpty() && !processedNodeKeys.contains(nodeKey)) {
                            processedNodeKeys.add(nodeKey)
                            val avatar = node.child("avatar_name").getValue(String::class.java) ?: "Unknown"
                            val zone = node.child("zone_name").getValue(String::class.java) ?: "Unknown"
                            val zoneId = node.child("zone_id").getValue(String::class.java) ?: zone
                            val status = node.child("status").getValue(String::class.java) ?: "OUT"
                            val time = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(node.child("timestamp")) ?: 0L
                            val uid = node.child("uid").getValue(String::class.java) ?: "REMOTE_NODE"

                            val cleanPeerUid = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(uid)
                            val isSelf = cleanPeerUid.equals(cleanSelfCode, ignoreCase = true)
                            val isConnectedAllowed = connectedIds.any { it.equals(uid, ignoreCase = true) || it.equals(cleanPeerUid, ignoreCase = true) } &&
                                com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(
                                    getApplication(),
                                    cleanPeerUid,
                                    com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_GEOFENCE
                                )
                            val isKnownLocalZone = db.getSafeZoneById(zoneId) != null
                            if (!isSelf && !isConnectedAllowed && !isKnownLocalZone) {
                                return@forEach
                            }

                            // 💾 ANALYTIC ARCHIVAL: Deduplicated safe archival to local SQLite with original timestamp
                            db.saveGeofenceLog(uid, avatar, zoneId, zone, status, 0.0, 0.0, time)
                            hasNewLogs = true
                        }
                    }
                    if (hasNewLogs) fetchNotifications()
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
        }

        // Stream 2: Dedicated /Geofencing/{creatorDeviceCode}/safe_zones/ tree (self + co-guardian creator nodes)
        val hostCodes = linkedSetOf<String>()
        if (selfHostCode.isNotBlank()) hostCodes.add(com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(selfHostCode))
        db.getAllSafeZoneCreatorAgentIds().forEach { creatorId ->
            val cleanCreator = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(creatorId)
            if (cleanCreator.isNotBlank()) hostCodes.add(cleanCreator)
        }
        hostCodes.forEach { cleanHostCode ->
            attachGeofencingTreeListener(cleanHostCode)
        }
    }

    private fun attachGeofencingTreeListener(cleanHostCode: String) {
        if (cleanHostCode.isBlank() || geofencingTreeListeners.containsKey(cleanHostCode)) return
        val geofencingRef = com.jdroidx.jfindme.data.remote.FirebaseComm.getGeofencingSafeZonesRef(cleanHostCode)
        val listener = geofencingRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                viewModelScope.launch {
                    var hasNewLogs = false
                    val selfAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(getApplication())
                    for (zoneSnap in snapshot.children) {
                        val zoneKey = zoneSnap.key ?: ""
                        val targetCsv = zoneSnap.child("target").getValue(String::class.java)
                            ?: zoneSnap.child("assigned_name").getValue(String::class.java) ?: ""
                        val devicesSnap = zoneSnap.child("connected_devices")
                        val hasSelf = selfAgentId.isNotBlank() && devicesSnap.hasChild(com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(selfAgentId))
                        if (!com.jdroidx.jfindme.engine.security.PrivacyEngine.canAccessSafeZoneNode(
                                getApplication(), selfAgentId, cleanHostCode, zoneKey, targetCsv, hasSelf
                            )) {
                            continue
                        }
                        val zoneName = zoneSnap.child("zone_name").getValue(String::class.java) ?: zoneKey.ifEmpty { "Zone" }
                        for (devSnap in devicesSnap.children) {
                            val devUid = devSnap.key ?: "REMOTE"
                            val devName = devSnap.child("device_name").getValue(String::class.java) ?: devUid
                            val notifSnap = devSnap.child("notifications")
                            for (dateSnap in notifSnap.children) {
                                for (evtSnap in dateSnap.children) {
                                    val evtKey = evtSnap.key ?: ""
                                    if (evtKey.isNotEmpty() && !processedNodeKeys.contains(evtKey)) {
                                        processedNodeKeys.add(evtKey)
                                        val transition = evtSnap.child("transition").getValue(String::class.java) ?: "EVENT"
                                        val status = when {
                                            transition.contains("ENTER", ignoreCase = true) || transition.equals("IN", ignoreCase = true) -> "ENTERED"
                                            transition.contains("DWELL", ignoreCase = true) -> "DWELLING"
                                            else -> "EXITED"
                                        }
                                        val rawZone = evtSnap.child("zone_name").getValue(String::class.java) ?: zoneName
                                        val resolvedZoneId = evtSnap.child("zone_id").getValue(String::class.java) ?: zoneKey.ifEmpty { rawZone }
                                        val evtTs = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(evtSnap.child("timestamp")) ?: 0L
                                        db.saveGeofenceLog(devUid, devName, resolvedZoneId, rawZone, status, 0.0, 0.0, evtTs)
                                        hasNewLogs = true
                                    }
                                }
                            }
                        }
                    }
                    if (hasNewLogs) fetchNotifications()
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
        geofencingTreeListeners[cleanHostCode] = listener
    }

    fun fetchNotifications(targetAvatar: String? = null, zoneId: String? = null) {
        val logs = db.getGeofenceLogs(targetAvatar, zoneId)
        val list = logs.map { map ->
            val ts = (map["ts_start"] as? Long) ?: 0L
            val dateStr = map["date"]?.toString() ?: if (ts > 0) java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(ts)) else ""
            val timeStr = map["time"]?.toString() ?: if (ts > 0) java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(ts)) else ""
            GeofenceNotification(
                id = map["log_id"].toString(),
                avatarName = map["fullName"]?.toString() ?: "Unknown",
                status = map["status"]?.toString() ?: "OUT",
                timestamp = ts,
                zoneName = map["zone_name"]?.toString() ?: "Unknown",
                readableTime = map["readable_time"]?.toString() ?: "",
                date = dateStr,
                time = timeStr,
                agentId = map["user_id"]?.toString() ?: map["target_agent_id"]?.toString() ?: ""
            )
        }
        _notifications.postValue(list)
    }

    fun clearAllLogs(targetAvatar: String? = null, zoneId: String? = null) {
        viewModelScope.launch {
            db.clearGeofenceLogs()
            fetchNotifications(targetAvatar, zoneId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        val prefs = getApplication<Application>().getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val groupId = prefs.getString("active_group", null)
        if (!groupId.isNullOrBlank()) {
            val cleanGroupId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(groupId)
            cloudListener?.let {
                com.jdroidx.jfindme.data.remote.FirebaseComm.relationshipsRef.child(cleanGroupId).child("notifications").removeEventListener(it)
            }
        }
        geofencingTreeListeners.forEach { (cleanHostCode, listener) ->
            com.jdroidx.jfindme.data.remote.FirebaseComm.getGeofencingSafeZonesRef(cleanHostCode).removeEventListener(listener)
        }
        geofencingTreeListeners.clear()
    }

    fun dismissAlert(notificationId: String) {
        // Dismiss notification
    }
}
