package com.jdroidx.jfindme.ui.management

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.SystemLogger

class NotifViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "NotifViewModel"
    // [Variables] dbHelper: DeviceRepository | [Constants] TABLE_ALERTS | [Dependencies] DeviceRepository | [Integration Points] OOPS MVC Decoupling
    private val dbHelper = DeviceRepository.getInstance(application)
    private val auth = FirebaseAuth.getInstance()

    private val _alerts = MutableLiveData<List<Map<String, String>>>()
    val alerts: LiveData<List<Map<String, String>>> = _alerts

    private val _pendingRequests = MutableLiveData<List<Map<String, String>>>()
    val pendingRequests: LiveData<List<Map<String, String>>> = _pendingRequests

    private val stream1AlertsList = java.util.concurrent.CopyOnWriteArrayList<Map<String, String>>()
    private val stream2GeoAlertsList = java.util.concurrent.CopyOnWriteArrayList<Map<String, String>>()
    private val geofencingTreeListeners = java.util.concurrent.ConcurrentHashMap<String, Pair<com.google.firebase.database.DatabaseReference, ValueEventListener>>()

    init {
        loadLocalAlerts()
        listenToPendingRequests()
        listenToCloudNotifications()
    }

    fun loadLocalAlerts() {
        val list = dbHelper.getPagedData(DeviceRepository.TABLE_ALERTS, 50, 0, null)
        val mergedCloud = (stream1AlertsList + stream2GeoAlertsList)
            .distinctBy { it["id"]?.ifEmpty { "${it["timestamp"]}_${it["title"]}" } }
            .sortedByDescending { it["timestamp"]?.toLongOrNull() ?: 0L }
        val combined = mutableListOf<Map<String, String>>()
        combined.addAll(mergedCloud)
        combined.addAll(list)
        _alerts.postValue(combined)
    }

    private var activeAgentId: String? = null

    private var pendingRequestsListener: ValueEventListener? = null
    private var pendingRequestsRef: com.google.firebase.database.DatabaseReference? = null
    private var cloudNotificationsListener: ValueEventListener? = null
    private var cloudNotificationsRef: com.google.firebase.database.DatabaseReference? = null

    private fun listenToPendingRequests() {
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) return
        val finalId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(getApplication())
        activeAgentId = finalId
        val ref = FirebaseComm.devicesRef.child(finalId).child("Identity").child("geofence_sync_requests")
        pendingRequestsRef = ref
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Map<String, String>>()
                for (snap in snapshot.children) {
                    val status = snap.child("status").getValue(String::class.java)
                    if ("PENDING_ACCEPTANCE" == status) {
                        val map = mutableMapOf<String, String>()
                        map["id"] = snap.key ?: ""
                        map["zone_id"] = snap.child("zone_id").getValue(String::class.java) ?: snap.key ?: ""
                        map["zone_name"] = snap.child("zone_name").getValue(String::class.java) ?: "Unknown"
                        map["group_id"] = snap.child("group_id").getValue(String::class.java) ?: ""
                        map["lat"] = snap.child("lat").value?.toString() ?: ""
                        map["lng"] = snap.child("lng").value?.toString() ?: ""
                        map["radius"] = snap.child("radius").value?.toString() ?: "100"
                        list.add(map)
                    }
                }
                _pendingRequests.postValue(list)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        pendingRequestsListener = listener
        ref.addValueEventListener(listener)
    }

    /**
     * 🛰️ Real-Time Mesh Notification Stream: Listens to incoming cloud notifications
     */
    private fun listenToCloudNotifications() {
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) return
        val context = getApplication<Application>()
        val groupId = com.jdroidx.jfindme.utils.RegistryManager.getActiveGroup(context).ifEmpty {
            com.jdroidx.jfindme.utils.RegistryManager.getString(context, "current_group_id", "")
        }
        if (groupId.isEmpty()) return
        val cleanGroupId = FirebaseComm.sanitizePathKey(groupId)

        val notifRef = FirebaseComm.relationshipsRef.child(cleanGroupId).child("notifications")
        cloudNotificationsRef = notifRef
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                stream1AlertsList.clear()
                val db = DeviceRepository.getInstance(context)
                val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                for (snap in snapshot.children) {
                    val actorId = snap.child("actor_id").getValue(String::class.java)
                        ?: snap.child("target_id").getValue(String::class.java) ?: ""
                    val zoneId = snap.child("zone_id").getValue(String::class.java) ?: ""
                    val cleanActor = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(actorId)
                    val cleanSelf = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(myAgentId)
                    val isSelf = cleanActor.isNotBlank() && cleanActor == cleanSelf
                    val isConnectedPeer = cleanActor.isNotBlank() &&
                        com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(
                            context, cleanActor, com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_GEOFENCE
                        )
                    val isKnownZone = zoneId.isNotBlank() && db.getSafeZoneById(zoneId) != null
                    if (!isSelf && !isConnectedPeer && !isKnownZone) continue

                    val map = mutableMapOf<String, String>()
                    map["id"] = snap.key ?: ""
                    map["avatar_name"] = snap.child("avatar_name").getValue(String::class.java) ?: snap.child("target_name").getValue(String::class.java) ?: "Device"
                    map["zone_name"] = snap.child("zone_name").getValue(String::class.java) ?: "Safe Zone"
                    map["status"] = snap.child("status").getValue(String::class.java) ?: snap.child("transition").getValue(String::class.java) ?: "ENTERED"
                    map["datetime"] = snap.child("datetime").getValue(String::class.java) ?: snap.child("readable_time").getValue(String::class.java) ?: ""
                    map["time"] = snap.child("time").getValue(String::class.java) ?: ""
                    map["title"] = "${map["avatar_name"]} ${map["status"]?.lowercase()} ${map["zone_name"]}"
                    map["msg"] = "Safe zone perimeter transition detected at ${map["datetime"]}."
                    map["timestamp"] = snap.child("timestamp").value?.toString() ?: ""
                    stream1AlertsList.add(0, map) // Latest first
                }
                loadLocalAlerts()
            }
            override fun onCancelled(error: DatabaseError) {
                SystemLogger.e(TAG, "Cloud notifications stream failed: ${error.message}")
            }
        }
        cloudNotificationsListener = listener
        notifRef.limitToLast(30).addValueEventListener(listener)

        // Stream 2: Dedicated /Geofencing/{creatorDeviceCode}/safe_zones/ tree (self + synced creator nodes)
        val hostCode = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        if (hostCode.isNotBlank()) {
            val cleanHostCode = FirebaseComm.sanitizePathKey(hostCode)
            val db = DeviceRepository.getInstance(context)
            val creatorIds = linkedSetOf(cleanHostCode).apply {
                db.getAllSafeZoneCreatorAgentIds().forEach { id ->
                    if (id.isNotBlank()) add(FirebaseComm.sanitizePathKey(id))
                }
            }
            val geoAlertsByCreator = java.util.concurrent.ConcurrentHashMap<String, List<Map<String, String>>>()
            for (creatorId in creatorIds) {
                if (geofencingTreeListeners.containsKey(creatorId)) continue
                val creatorGeoRef = FirebaseComm.getGeofencingSafeZonesRef(creatorId)
                val geoListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val creatorAlerts = mutableListOf<Map<String, String>>()
                        for (zoneSnap in snapshot.children) {
                            val zoneId = zoneSnap.key ?: continue
                            val targetCsv = zoneSnap.child("target").getValue(String::class.java)
                                ?: zoneSnap.child("assigned_name").getValue(String::class.java) ?: ""
                            val devicesSnap = zoneSnap.child("connected_devices")
                            val hasSelf = devicesSnap.hasChild(cleanHostCode)
                            if (!com.jdroidx.jfindme.engine.security.PrivacyEngine.canAccessSafeZoneNode(
                                    context, cleanHostCode, creatorId, zoneId, targetCsv, hasSelf
                                )) {
                                continue
                            }
                            val fallbackZone = zoneSnap.child("zone_name").getValue(String::class.java) ?: zoneId
                            for (devSnap in devicesSnap.children) {
                                val fallbackDev = devSnap.child("device_name").getValue(String::class.java) ?: devSnap.key ?: "Device"
                                val notifSnap = devSnap.child("notifications")
                                for (dateSnap in notifSnap.children) {
                                    for (evtSnap in dateSnap.children) {
                                        val targetName = evtSnap.child("target_name").getValue(String::class.java) ?: fallbackDev
                                        val zoneName = evtSnap.child("zone_name").getValue(String::class.java) ?: fallbackZone
                                        val transition = evtSnap.child("transition").getValue(String::class.java) ?: "EVENT"
                                        val status = when {
                                            transition.contains("ENTER", ignoreCase = true) || transition.equals("IN", ignoreCase = true) -> "entered"
                                            transition.contains("DWELL", ignoreCase = true) -> "remained inside"
                                            else -> "exited"
                                        }
                                        val dt = evtSnap.child("datetime").getValue(String::class.java) ?: evtSnap.child("readable_time").getValue(String::class.java) ?: ""
                                        val map = mutableMapOf<String, String>()
                                        map["id"] = evtSnap.key ?: ""
                                        map["avatar_name"] = targetName
                                        map["zone_name"] = zoneName
                                        map["status"] = status
                                        map["datetime"] = dt
                                        map["title"] = "$targetName $status '$zoneName'"
                                        map["msg"] = "$targetName has $status the '$zoneName' Safe Zone at $dt."
                                        map["timestamp"] = evtSnap.child("timestamp").value?.toString() ?: "0"
                                        creatorAlerts.add(map)
                                    }
                                }
                            }
                        }
                        geoAlertsByCreator[creatorId] = creatorAlerts
                        val merged = geoAlertsByCreator.values.flatten()
                            .sortedByDescending { it["timestamp"]?.toLongOrNull() ?: 0L }
                            .take(30)
                        stream2GeoAlertsList.clear()
                        stream2GeoAlertsList.addAll(merged)
                        loadLocalAlerts()
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                geofencingTreeListeners[creatorId] = Pair(creatorGeoRef, geoListener)
                creatorGeoRef.addValueEventListener(geoListener)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pendingRequestsListener?.let { l ->
            pendingRequestsRef?.removeEventListener(l)
        }
        cloudNotificationsListener?.let { l ->
            cloudNotificationsRef?.removeEventListener(l)
        }
        geofencingTreeListeners.values.forEach { (ref, l) ->
            ref.removeEventListener(l)
        }
        geofencingTreeListeners.clear()
    }
}
