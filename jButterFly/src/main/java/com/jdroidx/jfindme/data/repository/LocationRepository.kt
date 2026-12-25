package com.jdroidx.jfindme.data.repository

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.*
import android.location.Geocoder
import android.os.Handler
import android.os.Looper
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.remote.OfflineSyncManager
import android.content.SharedPreferences
import java.lang.StringBuilder
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.google.android.gms.tasks.Tasks

/**
 * ============================================================================
 * [Variables]          : latestLocations, _userLocations, activeListeners
 * [Constants]          : TAG, STALE_THRESHOLD_MS
 * [Dependencies]       : OfflineSyncManager, DatabaseHelper, UserLocation
 * [Integration Points] : MapActivity, LiveLocationActivity, GeofenceEngine
 * ============================================================================
 * LocationRepository manages real-time location data flow, offline synchronization,
 * and historical route fetching for the Replay Engine.
 */
class LocationRepository private constructor(internal val context: Context) {

    private val offlineSyncManager = OfflineSyncManager.getInstance(context)
    private val _userLocations = MutableLiveData<List<UserLocation>>()
    val userLocations: LiveData<List<UserLocation>> get() = _userLocations

    private val activeListeners = HashMap<com.google.firebase.database.DatabaseReference, ValueEventListener>()
    private val userLocationListeners = HashMap<String, ValueEventListener>()
    private val profileListeners = HashMap<String, ValueEventListener>()
    private val telemetryListeners = HashMap<String, ValueEventListener>()
    private val latestLocations = java.util.concurrent.ConcurrentHashMap<String, UserLocation>()
    private val telemetryExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val avatarHashCache = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val postHandler = Handler(Looper.getMainLooper())
    private val postLock = Any()
    private var pendingPostRunnable: Runnable? = null

    private fun postLocationsCoalesced(immediate: Boolean = false) {
        if (immediate) {
            synchronized(postLock) {
                pendingPostRunnable?.let { postHandler.removeCallbacks(it) }
                pendingPostRunnable = null
            }
            val snap = synchronized(latestLocations) {
                latestLocations.values.sortedWith(
                    compareByDescending<UserLocation> { it.isSosActive }
                        .thenByDescending { it.getLongTimestamp() }
                )
            }
            _userLocations.postValue(snap)
            return
        }
        synchronized(postLock) {
            if (pendingPostRunnable != null) return
            val task = Runnable {
                synchronized(postLock) { pendingPostRunnable = null }
                val snap = synchronized(latestLocations) {
                    latestLocations.values.sortedWith(
                        compareByDescending<UserLocation> { it.isSosActive }
                            .thenByDescending { it.getLongTimestamp() }
                    )
                }
                _userLocations.postValue(snap)
            }
            pendingPostRunnable = task
            postHandler.postDelayed(task, 90L)
        }
    }

    init {
        // 🚀 Asynchronous Zero-Latency Seeding: Offload disk I/O to Dispatchers.IO to protect UI thread
        CoroutineScope(Dispatchers.IO).launch {
            seedInitialLocationsFromLocalDb()
        }
    }

    // [Variables] db, myAgentId, myAuthUid, canonicalSelfId, lastLat, lastLng, selfLoc, offlineNodes, pId, cleanP, hist, lat, lng, peerName, peerAvatar, peerLoc | [Constants] None | [Dependencies] DatabaseHelper, DeviceIdentityHelper, RegistryManager, SystemLogger | [Integration Points] LocationRepository.init, MultiMarkerEngine
    fun seedInitialLocationsFromLocalDb() {
        try {
            val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
            val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val myAuthUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
            val canonicalSelfId = myAgentId

            val lastLat = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLatitude(context)
            val lastLng = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLongitude(context)
            if (lastLat != 0.0 && lastLng != 0.0) {
                val selfLoc = UserLocation(
                    userId = myAgentId,
                    userName = "You",
                    latitude = lastLat,
                    longitude = lastLng,
                    timestamp = System.currentTimeMillis()
                )
                processIncomingLocation(myAgentId, selfLoc, postUpdate = false)
                SystemLogger.i("LocationRepository", "Seeded Host location from local registry: $lastLat, $lastLng")
            }

            val scopedIds = db.getConnectedDeviceIds(myAgentId)
            val allPeerIds = mutableSetOf<String>()
            for (s in scopedIds) {
                if (s != canonicalSelfId && s != myAgentId &&
                    !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, s) &&
                    !db.isDeviceDeleted(s)) {
                    allPeerIds.add(s)
                }
            }
            val circleHost = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostDeviceId(context)
            if (circleHost.isNotBlank() && circleHost != canonicalSelfId && circleHost != myAgentId &&
                (scopedIds.contains(circleHost) || db.isDevicePairedWith(myAgentId, circleHost)) &&
                !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, circleHost) &&
                !db.isDeviceDeleted(circleHost)) {
                allPeerIds.add(circleHost)
            }
            val primeTarget = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context)
            if ((scopedIds.contains(primeTarget) || db.isDevicePairedWith(myAgentId, primeTarget)) &&
                primeTarget.isNotBlank() && primeTarget != canonicalSelfId && primeTarget != myAgentId &&
                !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, primeTarget) &&
                !db.isDeviceDeleted(primeTarget)) {
                allPeerIds.add(primeTarget)
            }

            for (pId in allPeerIds) {
                val cleanP = pId.removePrefix("HW_")
                // ⚡ Single Indexed Seek: getLatestHistoricalLocation internally resolves canonical and HW_ prefixes
                val hist = db.getLatestHistoricalLocation(pId)
                val lat = (hist?.get("lat") as? Double) ?: 0.0
                val lng = (hist?.get("lng") as? Double) ?: 0.0
                val ts = (hist?.get("timestamp") as? Long) ?: 0L
                // [Variables] peerName | [Constants] None | [Dependencies] DevicePresentationResolver | [Integration Points] LocationRepository seed location user name
                val peerName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, pId)
                val peerAvatar = db.getDeviceCentricAvatar(pId).takeIf { it.isNotBlank() } ?: "1"

                val peerLoc = UserLocation(
                    userId = cleanP,
                    userName = peerName,
                    avatar_id = peerAvatar,
                    latitude = lat,
                    longitude = lng,
                    timestamp = ts
                )
                processIncomingLocation(cleanP, peerLoc, postUpdate = false)
            }
            // Emit single consolidated batch after seeding all initial local nodes
            _userLocations.postValue(latestLocations.values.sortedWith(
                compareByDescending<UserLocation> { it.isSosActive }
                    .thenByDescending { it.getLongTimestamp() }
            ))
        } catch (e: Exception) {
            SystemLogger.w("LocationRepository", "Seeding initial local locations note: " + e.message)
        }
    }

    /**
     * 🛰️ Enterprise Matrix Sync: High-speed, low-cost batch pull across all paired & roster nodes.
     * Re-seeds local SQLite cache and fetches latest live cursors with single-shot parallel requests.
     */
    fun forceBatchSyncAllNodes(onComplete: (() -> Unit)? = null) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                seedInitialLocationsFromLocalDb()
                val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                val myUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
                val focalAgentId = if (myAgentId.isNotBlank()) myAgentId else (myUid ?: "")
                val scopedIds = if (focalAgentId.isNotBlank()) db.getConnectedDeviceIds(focalAgentId) else emptySet()
                val allTargetIds = mutableSetOf<String>()
                for (s in scopedIds) {
                    val clean = FirebaseComm.sanitizeAgentId(s)
                    if (clean.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, clean) && !db.isDeviceDeleted(clean)) {
                        allTargetIds.add(clean)
                    }
                }
                val circleHost = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostDeviceId(context)
                if (circleHost.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, circleHost) && !db.isDeviceDeleted(circleHost)) {
                    allTargetIds.add(FirebaseComm.sanitizeAgentId(circleHost))
                }
                val primeTarget = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context)
                if (primeTarget.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, primeTarget) && !db.isDeviceDeleted(primeTarget)) {
                    allTargetIds.add(FirebaseComm.sanitizeAgentId(primeTarget))
                }

                allTargetIds.remove(myAgentId)
                allTargetIds.remove(myAgentId.removePrefix("HW_"))
                allTargetIds.remove("HW_${myAgentId.removePrefix("HW_")}")
                if (!myUid.isNullOrEmpty()) allTargetIds.remove(myUid)

                // [Variables] db, pairedIds, offlineNodes, allTargetIds, myAgentId, myUid, deferredList | [Constants] None | [Dependencies] CoroutineScope, Dispatchers, async, awaitAll, Tasks, FirebaseComm | [Integration Points] MapViewModel, Matrix Refresh
                val deferredList = allTargetIds.map { targetId ->
                    async {
                        try {
                            val cleanId = targetId.removePrefix("HW_")
                            // ⚡ 2G/3G PARALLEL FETCH: Fetch live, telemetry, and profile concurrently instead of serial Tasks.await() stalls
                            val liveDeferred = async {
                                var s = try {
                                    Tasks.await(FirebaseComm.devicesRef.child(cleanId).child("device").child("live").get(), 3, java.util.concurrent.TimeUnit.SECONDS)
                                } catch (_: Exception) { null }
                                if (s == null || !s.exists()) {
                                    s = try {
                                        Tasks.await(FirebaseComm.devicesRef.child("HW_$cleanId").child("device").child("live").get(), 2, java.util.concurrent.TimeUnit.SECONDS)
                                    } catch (_: Exception) { null }
                                }
                                s
                            }
                            val teleDeferred = async {
                                try {
                                    Tasks.await(FirebaseComm.devicesRef.child(cleanId).child("telemetry").get(), 2, java.util.concurrent.TimeUnit.SECONDS)
                                } catch (_: Exception) { null }
                            }
                            val profDeferred = async {
                                try {
                                    Tasks.await(FirebaseComm.devicesRef.child(cleanId).child("profile").get(), 2, java.util.concurrent.TimeUnit.SECONDS)
                                } catch (_: Exception) { null }
                            }
                            val snap = liveDeferred.await()

                            if (snap != null && snap.exists()) {
                                val loc = snap.getValue(UserLocation::class.java)
                                if (loc != null) {
                                    var explicitAvatar = snap.child("avatar_id").getValue(String::class.java)
                                    var explicitName = snap.child("userName").getValue(String::class.java) 
                                        ?: snap.child("name").getValue(String::class.java)
                                    val explicitRole = snap.child("role").getValue(String::class.java)
                                        ?: snap.child("role_family").getValue(String::class.java)
                                    var explicitBattery = FirebaseComm.safeInt(snap.child("battery"))
                                        ?: FirebaseComm.safeInt(snap.child("battery_pct"))
                                    var explicitTs = FirebaseComm.safeLong(snap.child("last_heartbeat"))
                                        ?: FirebaseComm.safeLong(snap.child("timestamp"))
                                        ?: loc.getLongTimestamp()
                                    var explicitSos = snap.child("is_sos").getValue(Boolean::class.java)
                                        ?: snap.child("isSosActive").getValue(Boolean::class.java)
                                    var explicitCharging = snap.child("is_charging").getValue(Boolean::class.java)
                                        ?: loc.isCharging

                                    // SSOT Reference Join: Consume parallel-fetched telemetry node
                                    if (explicitBattery == null || explicitSos == null || explicitTs <= 0L) {
                                        try {
                                            val tSnap = teleDeferred.await()
                                            if (tSnap != null && tSnap.exists()) {
                                                if (explicitBattery == null) {
                                                    explicitBattery = FirebaseComm.safeInt(tSnap.child("battery_pct"))
                                                        ?: FirebaseComm.safeInt(tSnap.child("battery"))
                                                }
                                                val tHb = FirebaseComm.safeLong(tSnap.child("last_heartbeat"))
                                                    ?: FirebaseComm.safeLong(tSnap.child("last_seen"))
                                                if (tHb != null && tHb > explicitTs) explicitTs = tHb
                                                if (explicitSos == null) {
                                                    explicitSos = tSnap.child("is_sos").getValue(Boolean::class.java)
                                                }
                                                tSnap.child("is_charging").getValue(Boolean::class.java)?.let { explicitCharging = it }
                                            }
                                        } catch (_: Exception) {}
                                    }
                                    val resolvedBattery = explicitBattery ?: loc.batteryLevel
                                    loc.batteryLevel = resolvedBattery
                                    loc.isCharging = explicitCharging
                                    if (explicitSos != null) loc.isSosActive = explicitSos

                                    // Reinstall Cross-Connection Guard: Consume parallel-fetched profile node
                                    var isReinstalledUnpaired = false
                                    try {
                                        val pSnap = profDeferred.await()
                                        if (pSnap != null && pSnap.exists()) {
                                            val peerGrp = pSnap.child("active_group").getValue(String::class.java) ?: ""
                                            val myGrp = com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                                            if (peerGrp == "GRP_$cleanId" && myGrp.isNotBlank() && myGrp != peerGrp) {
                                                val relBack = try {
                                                    Tasks.await(FirebaseComm.devicesRef.child(cleanId).child("relationships").child(myAgentId).get(), 2, java.util.concurrent.TimeUnit.SECONDS)
                                                } catch (_: Exception) { null }
                                                if (relBack == null || !relBack.exists()) {
                                                    SystemLogger.w("LocationRepository", "Blocked asymmetric tracking for reinstalled unpaired peer: $cleanId (peerGrp=$peerGrp, myGrp=$myGrp)")
                                                    isReinstalledUnpaired = true
                                                }
                                            }
                                            if (explicitName.isNullOrBlank()) {
                                                explicitName = pSnap.child("full_name").getValue(String::class.java)
                                                    ?: pSnap.child("name").getValue(String::class.java)
                                            }
                                            if (explicitAvatar.isNullOrBlank() || explicitAvatar == "butterfly") {
                                                explicitAvatar = pSnap.child("avatar_id").getValue(String::class.java)
                                                    ?: pSnap.child("equipped_avatar_id").getValue(String::class.java)
                                            }
                                            // 🛡️ Latest-Data-Wins Role Sync: Sync profile role changes from connected peer into loc & SQLite
                                            val pRoleTitle = pSnap.child("role_title").getValue(String::class.java) ?: ""
                                            val pRoleFam = pSnap.child("role_family").getValue(String::class.java) ?: "None"
                                            val pRoleFri = pSnap.child("role_friend").getValue(String::class.java) ?: "None"
                                            val pIsFriend = pSnap.child("is_friend").getValue(Boolean::class.java)
                                                ?: (pRoleFri != "None" && pRoleFri.isNotBlank())
                                            val resolvedPRole = pRoleTitle.takeIf { it.isNotBlank() && !it.equals("Member", true) && !it.equals("None", true) }
                                                ?: pRoleFam.takeIf { it.isNotBlank() && !it.equals("None", true) }
                                                ?: pRoleFri.takeIf { it.isNotBlank() && !it.equals("None", true) }
                                            if (!resolvedPRole.isNullOrBlank()) {
                                                loc.role_family = if (pIsFriend) "None" else resolvedPRole
                                                loc.role_friend = if (pIsFriend) resolvedPRole else "None"
                                                val pTsModified = FirebaseComm.safeLong(pSnap.child("ts_modified")) ?: System.currentTimeMillis()
                                                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).updateCitizenRole(cleanId, loc.role_family, loc.role_friend, pIsFriend, peerGrp.ifBlank { myGrp }, pTsModified)
                                            }
                                        }
                                    } catch (_: Exception) {}
                                    if (isReinstalledUnpaired) {
                                        return@async
                                    }

                                    if (!explicitAvatar.isNullOrBlank()) loc.avatar_id = explicitAvatar
                                    if (!explicitName.isNullOrBlank()) loc.userName = explicitName

                                    // Auto-update SQLite local metadata (inbound sync: notifyCloud=false)
                                    if (!explicitName.isNullOrBlank() || !explicitAvatar.isNullOrBlank()) {
                                        db.updateDeviceIdentityAndAvatar(
                                            cleanId,
                                            explicitName ?: "Device $cleanId",
                                            explicitAvatar ?: "butterfly",
                                            notifyCloud = false
                                        )
                                    }
                                    if (resolvedBattery in 0..100 && explicitTs > 0L) {
                                        db.updateDeviceVitalsTelemetry(cleanId, resolvedBattery, explicitTs, explicitCharging)
                                    }

                                    processIncomingLocation(targetId, loc)
                                }
                            }
                        } catch (e: Exception) {
                            SystemLogger.w("LocationRepository", "Batch sync fetch for $targetId note: ${e.message}")
                        }
                    }
                }
                deferredList.awaitAll()
            } catch (e: Exception) {
                SystemLogger.e("LocationRepository", "Batch sync failed: ${e.message}", e)
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete?.invoke()
                }
            }
        }
    }

    fun getLatestLocationFor(userId: String): UserLocation? {
        if (userId.isBlank()) return null
        val cleanId = userId.removePrefix("HW_")
        val prefixedId = "HW_$cleanId"
        synchronized(latestLocations) {
            return latestLocations[userId] ?: latestLocations[cleanId] ?: latestLocations[prefixedId]
        }
    }

    private var lastGeocodeTime: Long = 0
    private var lastGeocodedLocation: android.location.Location? = null
    private var cachedHumanAddress: String? = null

    @JvmOverloads
    fun processIncomingLocation(resolvedId: String, loc: UserLocation, postUpdate: Boolean = true) {
        val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
        val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val myHardwareUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
        val myRawAndroidId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getRawAndroidId(context)
        val myUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        val isSelf = resolvedId == myAgentId || 
                     resolvedId == myHardwareUid || 
                     resolvedId == myRawAndroidId || 
                     (myUid != null && resolvedId == myUid) ||
                     (myUid != null && resolvedId.equals(myUid, ignoreCase = true)) ||
                     resolvedId.equals("You", ignoreCase = true) ||
                     resolvedId == "SELF_USER"
        
        // 🛡️ MLM ASYMMETRIC HIERARCHY ACCESS CONTROL GATE:
        // All verified circle and roster members are permitted bidirectionally so connected devices are always visible.
        // No node suppression on dependent devices.

        // [Variables] cleanId: String, primeTarget: String, isProtectedChild: Boolean, latLog: String, lngLog: String | [Constants] "[MASKED - CHILD PROTECTION]" | [Dependencies] RegistryManager, SystemLogger, DeviceIdentityHelper, DatabaseHelper | [Integration Points] Gate 1 Child Protection & Decommissioned/Unlinked Node Ingestion Gate
        // Dynamic Decommissioned & Unlinked Node Filter: Purges any decommissioned or unlinked ghost nodes
        val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(resolvedId)
        if (cleanId.startsWith("HW_")) {
            SystemLogger.d("LocationRepository", "Ignoring HW_ synthetic telemetry packet: $cleanId")
            return
        }
        val isDecom = com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, resolvedId) ||
            com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanId)
        if (isDecom) {
            SystemLogger.w("LocationRepository", "Dropping telemetry packet for decommissioned peer: $cleanId")
            latestLocations.remove(cleanId)
            latestLocations.remove(resolvedId)
            _userLocations.postValue(latestLocations.values.sortedWith(
                compareByDescending<UserLocation> { it.isSosActive }
                    .thenByDescending { it.getLongTimestamp() }
            ))
            return
        }
        if (!isSelf && (db.isDeviceDeleted(resolvedId) || db.isDeviceDeleted(cleanId))) {
            SystemLogger.w("LocationRepository", "Dropping telemetry packet for unlinked peer: $cleanId")
            latestLocations.remove(cleanId)
            latestLocations.remove(resolvedId)
            _userLocations.postValue(latestLocations.values.sortedWith(
                compareByDescending<UserLocation> { it.isSosActive }
                    .thenByDescending { it.getLongTimestamp() }
            ))
            return
        }
        if (!isSelf && !com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(context, cleanId, com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_GPS)) {
            SystemLogger.w("LocationRepository", "Dropping telemetry packet for unauthorized/role-restricted peer: $cleanId")
            latestLocations.remove(cleanId)
            latestLocations.remove(resolvedId)
            _userLocations.postValue(latestLocations.values.sortedWith(
                compareByDescending<UserLocation> { it.isSosActive }
                    .thenByDescending { it.getLongTimestamp() }
            ))
            return
        }

        // 🛡️ GATE 1 MINOR PROTECTION: Mask raw GPS coordinates in logging for dynamic prime child target
        val primeTarget = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context))
        val isProtectedChild = primeTarget.isNotBlank() && (cleanId == primeTarget || cleanId.equals(primeTarget, ignoreCase = true))
        val latLog = if (isProtectedChild) "[MASKED - CHILD PROTECTION]" else loc.latitude.toString()
        val lngLog = if (isProtectedChild) "[MASKED - CHILD PROTECTION]" else loc.longitude.toString()

        // 🚀 REMOTE PEER INGESTION: Process all authorized incoming telemetry for local and remote devices
        SystemLogger.i("LocationRepository", "Ingesting location for Node: $resolvedId (Lat: $latLog, Lng: $lngLog)")

        var profile: Map<String, String>? = null
        try {
            profile = db.getLocalDossier(resolvedId)
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("LocationRepository", "Forensic Cache Access Blocked", e)
        }
        
        val cloudName = loc.userName.trim()
        val ssotName = db.getDeviceCentricName(resolvedId)
        
        if (profile != null) {
            loc.role_family = profile["role_family"] ?: "None"
            loc.role_friend = profile["role_friend"] ?: "None"
        }
        
        if (cloudName.isNotEmpty() && !cloudName.equals("null", true) && !cloudName.startsWith("Agent_", true)) {
            loc.userName = cloudName
        } else if (ssotName.isNotEmpty() && !ssotName.startsWith("Agent_", true)) {
            loc.userName = ssotName
        } else if (cloudName.isNotEmpty()) {
            loc.userName = cloudName
        } else {
            loc.userName = resolvedId
        }

        // [Variables] liveAvatar, ssotAvatar, isLiveCustom, isSsotCustom, finalAvatar | [Constants] "butterfly", "1" | [Dependencies] DatabaseHelper, AvatarLoader | [Integration Points] MapActivity, LocationRepository
        // 🚀 STABLE UNIFIED AVATAR RESOLUTION & BIDIRECTIONAL LOCAL DB SYNC
        val liveAvatar = loc.avatar_id
        val ssotAvatar = db.getDeviceCentricAvatar(resolvedId)

        val isLiveCustom = !liveAvatar.isNullOrBlank() && liveAvatar != "butterfly" && liveAvatar != "1"
        val isSsotCustom = ssotAvatar.isNotBlank() && ssotAvatar != "butterfly" && ssotAvatar != "1"

        val finalAvatar = when {
            isLiveCustom -> liveAvatar
            isSsotCustom -> ssotAvatar
            !liveAvatar.isNullOrBlank() -> liveAvatar
            ssotAvatar.isNotBlank() -> ssotAvatar
            else -> "butterfly"
        }
        loc.avatar_id = finalAvatar

        // 🔄 Compare online device avatar with local DB: update local DB when online has updated avatar (inbound: notifyCloud=false)
        if (isLiveCustom && liveAvatar != ssotAvatar && !isSelf) {
            try {
                db.updateDeviceIdentityAndAvatar(resolvedId, cloudName.takeIf { it.isNotBlank() }, liveAvatar, notifyCloud = false)
                db.commitAnalyticalDossier(resolvedId, mapOf("avatar_id" to liveAvatar, "equipped_avatar_id" to liveAvatar))
                com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(resolvedId)
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("LocationRepository", "Avatar SSOT Local DB Update Failed for $resolvedId", e)
            }
        }
        
        val existingName = profile?.get("id_full_name")?.takeIf { it.isNotBlank() }
            ?: profile?.get("full_name")?.takeIf { it.isNotBlank() }
            ?: profile?.get("name")?.takeIf { it.isNotBlank() }
            ?: ssotName
        if (cloudName.isNotEmpty() && cloudName != existingName && !isSelf && !db.isDeviceDeleted(resolvedId) && !db.isDeviceDeleted(cleanId)) {
            try {
                // Update identity and avatar without overwriting existing SSOT role or circle (inbound: notifyCloud=false)
                db.updateDeviceIdentityAndAvatar(resolvedId, cloudName, loc.avatar_id, notifyCloud = false)
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("LocationRepository", "Forensic Backfill Blocked", e)
            }
        }

        if (loc.userName.trim().isEmpty() || loc.userName.trim().equals("null", ignoreCase = true)) {
            loc.userName = if (isSelf) "You" else ("Agent_" + resolvedId)
        }

        // [Variables] canonicalStoreId: String, effTs: Long, rawBatt: Int, prevBatt: Int, resolvedBatt: Int | [Constants] None | [Dependencies] DatabaseHelper, UserLocation | [Integration Points] DeviceVitalsTable, LocationRepository
        // GAP-08: Anchor storage strictly to canonical Agent ID (eliminate orphan Auth UID write)
        val canonicalStoreId = if (isSelf) myAgentId else cleanId
        val normalizedLoc = if (loc.userId != canonicalStoreId) loc.copy(userId = canonicalStoreId) else loc
        if (isSelf) {
            // 🚀 Strict Self Deduplication: Purge any redundant representation of self
            if (!myUid.isNullOrEmpty()) latestLocations.remove(myUid)
            if (myAgentId.isNotEmpty()) latestLocations.remove(myAgentId)
            if (myHardwareUid.isNotEmpty()) latestLocations.remove(myHardwareUid)
            if (myRawAndroidId.isNotEmpty()) latestLocations.remove(myRawAndroidId)
            latestLocations.remove("SELF_USER")
            latestLocations.remove("You")
        }

        // 🛡️ LWW (Last-Write-Wins) Monotonic Timestamp Guard:
        // Priority Rule: Always prefer valid coordinates; never let a zero-coordinate seed block real GPS telemetry
        val existing = latestLocations[canonicalStoreId]
        val hasRealCoords = (normalizedLoc.latitude != 0.0 || normalizedLoc.longitude != 0.0)
        val existingHasCoords = existing != null && (existing.latitude != 0.0 || existing.longitude != 0.0)

        val effectiveLoc = if (existing != null && existingHasCoords && !hasRealCoords) {
            // Keep existing valid coordinates, only update telemetry fields
            normalizedLoc.copy(
                latitude = existing.latitude,
                longitude = existing.longitude,
                accuracy = existing.accuracy,
                bearing = existing.bearing,
                speed = existing.speed
            )
        } else {
            normalizedLoc
        }

        if (existing != null && existingHasCoords && hasRealCoords) {
            val isSameTimestamp = effectiveLoc.getLongTimestamp() == existing.getLongTimestamp()
            val isSameCoords = kotlin.math.abs(effectiveLoc.latitude - existing.latitude) < 0.000001 &&
                               kotlin.math.abs(effectiveLoc.longitude - existing.longitude) < 0.000001
            if (isSameTimestamp && isSameCoords && effectiveLoc.isSosActive == existing.isSosActive) {
                // 🔋 ECHO SUPPRESSION: Identical echo from Firebase socket or duplicate broadcast -> Drop immediately
                return
            }

            if (effectiveLoc.getLongTimestamp() < existing.getLongTimestamp()) {
                // If stale telemetry carries active SOS, propagate SOS state to newer position without rewinding coordinates
                if (effectiveLoc.isSosActive && !existing.isSosActive) {
                    existing.isSosActive = true
                    _userLocations.postValue(latestLocations.values.sortedWith(
                        compareByDescending<UserLocation> { it.isSosActive }
                            .thenByDescending { it.getLongTimestamp() }
                    ))
                }
                return
            }
        }

        latestLocations[canonicalStoreId] = effectiveLoc
        if (postUpdate) {
            postLocationsCoalesced(immediate = latestLocations.size <= 1)
        }

        // 🛰️ Historical SSOT Persistence: Instantly persist valid peer coordinates into LocationEventTable
        if (hasRealCoords && !isSelf) {
            try {
                val forensicTs = com.jdroidx.jfindme.data.remote.FirebaseComm.getForensicTimestamp(effectiveLoc.getLongTimestamp())
                db.saveHistoryPoint(
                    uid1 = canonicalStoreId,
                    deviceId = canonicalStoreId,
                    lat = effectiveLoc.latitude,
                    lng = effectiveLoc.longitude,
                    speed = effectiveLoc.speed,
                    battery = effectiveLoc.batteryLevel,
                    sos = effectiveLoc.isSosActive,
                    source = "PEER_TELEMETRY",
                    ts = forensicTs,
                    accuracy = effectiveLoc.accuracy,
                    bearing = effectiveLoc.bearing,
                    altitude = effectiveLoc.altitude,
                    motionState = effectiveLoc.motion_state
                )
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.w("LocationRepository", "Peer historical location persistence note: ${e.message}")
            }
        }

        // 🚀 Telemetry SSOT Backfill: Instantly synchronize DeviceVitalsTable in SQLite
        try {
            val effTs = effectiveLoc.getLongTimestamp()
            val rawBatt = effectiveLoc.batteryLevel
            // GAP-01 & Directive 3: Avoid forcing 100% when battery is non-positive; query latest known vitals first
            val resolvedBatt = when {
                rawBatt in 0..100 -> rawBatt
                else -> {
                    val prevBatt = db.getLatestBatteryLevel(canonicalStoreId)
                    if (prevBatt in 0..100) prevBatt else rawBatt
                }
            }
            if (effTs > 0L) {
                // GAP-08: Key vitals strictly by canonical Agent ID (no orphan Auth UID write)
                db.updateDeviceVitalsTelemetry(canonicalStoreId, resolvedBatt, effTs, effectiveLoc.isCharging)
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("LocationRepository", "DeviceVitals telemetry backfill note: ${e.message}")
        }
    }

    // [Variables] clean, rawClean, targets, listener, profListener, ref, profRef | [Constants] None | [Dependencies] DeviceIdentityHelper, FirebaseComm | [Integration Points] DatabaseHelper, SecurityDialogManager, FamilyFriendsViewModel, TrackingService
    fun removeTarget(deviceId: String) {
        if (deviceId.isBlank()) return
        val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
        val rawClean = clean.removePrefix("HW_")
        val targets = listOf(deviceId, clean, rawClean, "HW_$rawClean").distinct()

        for (t in targets) {
            latestLocations.remove(t)
            val listener = userLocationListeners.remove(t)
            if (listener != null) {
                val ref = FirebaseComm.devicesRef.child(t).child("device").child("live")
                ref.removeEventListener(listener)
                try { ref.keepSynced(false) } catch (_: Exception) {}
                activeListeners.remove(ref)
            }
            val profListener = profileListeners.remove(t)
            if (profListener != null) {
                val profRef = FirebaseComm.devicesRef.child(t).child("profile")
                profRef.removeEventListener(profListener)
                try { profRef.keepSynced(false) } catch (_: Exception) {}
                activeListeners.remove(profRef)
            }
            val teleListener = telemetryListeners.remove(t)
            if (teleListener != null) {
                val teleRef = FirebaseComm.devicesRef.child(t).child("telemetry")
                teleRef.removeEventListener(teleListener)
                try { teleRef.keepSynced(false) } catch (_: Exception) {}
                activeListeners.remove(teleRef)
            }
        }
        _userLocations.postValue(latestLocations.values.sortedWith(
            compareByDescending<UserLocation> { it.isSosActive }
                .thenByDescending { it.getLongTimestamp() }
        ))
    }

    private fun updateTargetListeners() {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val validUids = prefs.getString("linked_devices_csv", "") ?: ""
        val friendUids = prefs.getString("friend_matrix_csv", "") ?: ""
        val myUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
        val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        
        // 🚀 REMOTE PEERS ONLY: targetUids represents remote devices to track in Firebase Realtime Database
        val targetUids = mutableSetOf<String>()

        // 🚀 CRITICAL FIX: Pull ONLY verified handshaked devices from SQLite Roster & Scoped Topology
        try {
            val localDb = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
            val focalAgentId = if (myAgentId.isNotBlank()) myAgentId else (myUid ?: "")
            val isHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, focalAgentId)

            val addTarget = { raw: String? ->
                if (!raw.isNullOrBlank()) {
                    val clean = FirebaseComm.sanitizeAgentId(raw)
                    val isSelf = clean == myAgentId || clean == "HW_$myAgentId" || (myUid != null && clean == myUid)
                    if (!isSelf && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, clean) &&
                        !localDb.isDeviceDeleted(clean) &&
                        (FirebaseComm.isAgentIdValid(clean) || (clean.length in 6..40 && clean.matches(Regex("^[a-zA-Z0-9_-]+$"))))) {
                        targetUids.add(clean)
                    }
                }
            }

            // 🛡️ Scoped Connected Devices: Enforce strict respective connected devices isolation (no isHost offlineRoster bypass)
            val scopedIds = if (focalAgentId.isNotBlank()) localDb.getConnectedDeviceIds(focalAgentId) else emptySet()
            for (s in scopedIds) {
                addTarget(s)
            }

            // 🧸 PRIME OBJECTIVE: Dynamically anchor Child / Protected Ward target ONLY if explicitly paired
            val primeTarget = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context)
            if (primeTarget.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, primeTarget) &&
                (scopedIds.contains(primeTarget) || localDb.isDevicePairedWith(focalAgentId, primeTarget))) {
                addTarget(primeTarget)
            }
            val circleHost = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostDeviceId(context)
            if (circleHost.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, circleHost) &&
                (scopedIds.contains(circleHost) || localDb.isDevicePairedWith(focalAgentId, circleHost))) {
                addTarget(circleHost)
            }

            // 🛡️ Ensure self and authUid are never in remote peer target listeners
            targetUids.remove(myAgentId)
            targetUids.remove("HW_$myAgentId")
            if (!myUid.isNullOrEmpty()) targetUids.remove(myUid)

            // 🛡️ SOFT-DELETE & DECOMMISSIONED GHOST PURGE: Dynamically evict any target marked as DELETED or decommissioned
            val decommissionedGhostNodes = com.jdroidx.jfindme.utils.RegistryManager.getDecommissionedAgentIds(context)
            targetUids.removeAll { uid ->
                val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid)
                decommissionedGhostNodes.contains(cleanUid) ||
                decommissionedGhostNodes.contains(uid) ||
                com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, uid) ||
                com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanUid) ||
                localDb.isDeviceDeleted(uid) || localDb.isDeviceDeleted(cleanUid)
            }

            // 🛡️ Synchronize latestLocations cache: Evict stale, ghost, or auth UID nodes immediately
            synchronized(latestLocations) {
                val toRemove = latestLocations.keys.filter { locKey ->
                    val cleanKey = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(locKey)
                    (!targetUids.contains(locKey) && !targetUids.contains(cleanKey) && locKey != myAgentId && cleanKey != myAgentId) ||
                    (myUid != null && (locKey == myUid || cleanKey == myUid))
                }
                if (toRemove.isNotEmpty()) {
                    for (k in toRemove) {
                        latestLocations.remove(k)
                    }
                    _userLocations.postValue(latestLocations.values.sortedWith(
                        compareByDescending<UserLocation> { it.isSosActive }
                            .thenByDescending { it.getLongTimestamp() }
                    ))
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("LocationRepository", "Failed reading offline roster for targets", e)
        }
        
        SystemLogger.i("LocationRepository", "updateTargetListeners: Active targetUids count=${targetUids.size}, targets=${targetUids.joinToString(",")}")
        
        val iter = userLocationListeners.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (!targetUids.contains(entry.key)) {
                val ref = FirebaseComm.devicesRef.child(entry.key).child("device").child("live")
                ref.removeEventListener(entry.value)
                try { ref.keepSynced(false) } catch (_: Exception) {}
                activeListeners.remove(ref)
                iter.remove()
                
                val profRef = FirebaseComm.devicesRef.child(entry.key).child("profile")
                profileListeners[entry.key]?.let {
                    profRef.removeEventListener(it)
                    try { profRef.keepSynced(false) } catch (_: Exception) {}
                    activeListeners.remove(profRef)
                }
                profileListeners.remove(entry.key)

                val teleRef = FirebaseComm.devicesRef.child(entry.key).child("telemetry")
                telemetryListeners[entry.key]?.let {
                    teleRef.removeEventListener(it)
                    try { teleRef.keepSynced(false) } catch (_: Exception) {}
                    activeListeners.remove(teleRef)
                }
                telemetryListeners.remove(entry.key)
                latestLocations.remove(entry.key)
            }
        }
        
        for (uid in targetUids) {
            if (!userLocationListeners.containsKey(uid)) {
                // [Variables] ref, listener | [Constants] None | [Dependencies] FirebaseComm, ValueEventListener | [Integration Points] Map realtime cursor
                val ref = FirebaseComm.devicesRef.child(uid).child("device").child("live")
                // 🛡️ MEMORY & DISK SENTINEL: Do not keepSynced() hot telemetry coordinates to disk persistence
                // ValueEventListener already guarantees live realtime WebSocket updates with 0 disk CursorWindow bloat
                val listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        // ⚡ Offload heavy JSON parsing, base64 avatar decoding, disk file I/O, and SQLite seeks off UI thread
                        telemetryExecutor.execute {
                            try {
                                var rawLoc = snapshot.getValue(UserLocation::class.java)
                                val explicitAvatar = snapshot.child("avatar_id").getValue(String::class.java)
                                val explicitName = snapshot.child("userName").getValue(String::class.java) 
                                    ?: snapshot.child("name").getValue(String::class.java)
                                    ?: snapshot.child("fullName").getValue(String::class.java)
                                    ?: snapshot.child("displayName").getValue(String::class.java)
                                    ?: snapshot.child("nickname").getValue(String::class.java)
                                    ?: snapshot.child("nickName").getValue(String::class.java)
                                    ?: snapshot.child("owner_name").getValue(String::class.java)
                                    ?: snapshot.child("device_name").getValue(String::class.java)
                                    ?: snapshot.child("model").getValue(String::class.java)
                                val zoneName = snapshot.child("current_safe_zone_name").getValue(String::class.java)
                                val zoneState = snapshot.child("current_safe_zone_state").getValue(String::class.java)
                                val zoneId = snapshot.child("current_safe_zone_id").getValue(String::class.java)

                                // 🎨 Live Telemetry Custom Avatar Decode & Multi-Alias File Persistence (Deduplicated with Hash Cache)
                                val liveAvatarData = snapshot.child("avatar_data").value?.toString()
                                val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid)
                                val rawClean = cleanUid.removePrefix("HW_")
                                val hwClean = if (cleanUid.startsWith("HW_")) cleanUid else "HW_$cleanUid"

                                if (!liveAvatarData.isNullOrEmpty()) {
                                    val h = liveAvatarData.hashCode()
                                    if (avatarHashCache[cleanUid] != h) {
                                        avatarHashCache[cleanUid] = h
                                        try {
                                            val cleanB64 = if (liveAvatarData.contains(",")) liveAvatarData.substringAfter(",") else liveAvatarData
                                            val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                            val dir = java.io.File(context.filesDir, "avatars")
                                            if (!dir.exists()) dir.mkdirs()
                                            for (fname in listOf(uid, cleanUid, rawClean, hwClean).distinct()) {
                                                try { java.io.File(dir, "${fname}_custom.png").writeBytes(bytes) } catch (_: Exception) {}
                                            }
                                        } catch (_: Exception) {}
                                    }
                                }

                                val resolvedExplicitAvatar = explicitAvatar ?: (if (!liveAvatarData.isNullOrEmpty()) "AV_${cleanUid}_01" else null)

                                if (rawLoc == null) {
                                    val lat = snapshot.child("latitude").getValue(Double::class.java) ?: 0.0
                                    val lng = snapshot.child("longitude").getValue(Double::class.java) ?: 0.0
                                    val acc = snapshot.child("accuracy").getValue(Double::class.java)?.toFloat()
                                        ?: FirebaseComm.safeLong(snapshot.child("accuracy"))?.toFloat() ?: 0f
                                    val alt = snapshot.child("altitude").getValue(Double::class.java) ?: 0.0
                                    val motion = snapshot.child("motion_state").getValue(String::class.java) ?: "UNKNOWN"
                                    val spd = snapshot.child("speed").getValue(Double::class.java)?.toFloat()
                                        ?: FirebaseComm.safeLong(snapshot.child("speed"))?.toFloat() ?: 0f
                                    val brg = snapshot.child("bearing").getValue(Double::class.java)?.toFloat()
                                        ?: FirebaseComm.safeLong(snapshot.child("bearing"))?.toFloat() ?: 0f
                                    val allowDep = snapshot.child("allowDependents").getValue(Boolean::class.java)
                                        ?: snapshot.child("allow_dependents").getValue(Boolean::class.java) ?: true
                                    rawLoc = UserLocation(
                                        userId = uid,
                                        latitude = lat,
                                        longitude = lng,
                                        accuracy = acc,
                                        altitude = alt,
                                        motion_state = motion,
                                        speed = spd,
                                        bearing = brg,
                                        allowDependents = allowDep
                                    )
                                }

                                // Cross-Platform iOS Peer Normalization (gated by RegistryManager SSOT)
                                val peerPlatform = snapshot.child("platform").getValue(String::class.java)
                                    ?: snapshot.child("device_os").getValue(String::class.java)
                                    ?: snapshot.child("os").getValue(String::class.java)
                                if (com.jdroidx.jfindme.utils.RegistryManager.isCrossPlatformIosSyncEnabled(context) &&
                                    com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.isAppleIOSPeer(peerPlatform)) {
                                    val normalized = com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.normalizePeerPayload(
                                        platform = peerPlatform ?: "ios",
                                        brand = snapshot.child("brand").getValue(String::class.java) ?: "Apple",
                                        model = snapshot.child("device_model").getValue(String::class.java)
                                            ?: snapshot.child("model").getValue(String::class.java) ?: "iPhone",
                                        osVersion = snapshot.child("os_version").getValue(String::class.java) ?: "iOS",
                                        batteryPct = FirebaseComm.safeInt(snapshot.child("battery")) ?: rawLoc.batteryLevel,
                                        isCharging = snapshot.child("charging").getValue(Boolean::class.java)
                                            ?: snapshot.child("is_charging").getValue(Boolean::class.java) ?: rawLoc.isCharging,
                                        latitude = rawLoc.latitude,
                                        longitude = rawLoc.longitude,
                                        altitude = rawLoc.altitude,
                                        speed = rawLoc.speed
                                    )
                                    rawLoc = rawLoc.copy(
                                        batteryLevel = (normalized["battery"] as? Int) ?: rawLoc.batteryLevel
                                    ).apply {
                                        isCharging = (normalized["charging"] as? Boolean) ?: rawLoc.isCharging
                                    }
                                }

                                // If coordinates missing but currently inside safe zone, fallback to safe zone coordinates
                                if ((rawLoc.latitude == 0.0 && rawLoc.longitude == 0.0) && zoneState == "IN" && !zoneId.isNullOrEmpty()) {
                                    try {
                                        val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                                        val zoneModel = db.getSafeZoneById(zoneId)
                                        if (zoneModel != null && zoneModel.lat != 0.0 && zoneModel.lng != 0.0) {
                                            rawLoc = rawLoc.copy(latitude = zoneModel.lat, longitude = zoneModel.lng)
                                        }
                                    } catch (e: Exception) {}
                                }

                                // [Variables] snapTs, snapHb, snapUpAt, effectiveTs, effectiveUpAt, snapBattery, snapSos, loc | [Constants] None | [Dependencies] snapshot, rawLoc, UserLocation | [Integration Points] MapViewModel, LiveData, MultiMarkerEngine
                                // Multi-field timestamp & telemetry normalization from primary cloud snapshot
                                val snapTs = snapshot.child("timestamp").getValue()
                                val snapHb = snapshot.child("last_heartbeat").getValue()
                                val snapUpAt = snapshot.child("updated_at").getValue()
                                val effectiveTs = snapTs ?: snapHb ?: snapUpAt ?: rawLoc.timestamp
                                val effectiveUpAt = snapUpAt ?: snapTs ?: snapHb ?: rawLoc.updated_at
                                val snapBattery = FirebaseComm.safeInt(snapshot.child("battery"))
                                    ?: FirebaseComm.safeInt(snapshot.child("batteryLevel"))
                                    ?: rawLoc.batteryLevel
                                val snapSos = snapshot.child("sos").getValue(Boolean::class.java)
                                    ?: snapshot.child("isSosActive").getValue(Boolean::class.java)
                                    ?: rawLoc.isSosActive

                                val loc = rawLoc.copy(
                                    userId = uid,
                                    avatar_id = resolvedExplicitAvatar ?: rawLoc.avatar_id,
                                    userName = explicitName ?: rawLoc.userName,
                                    timestamp = effectiveTs,
                                    batteryLevel = snapBattery,
                                    isSosActive = snapSos
                                ).apply {
                                    this.updated_at = effectiveUpAt
                                }
                                processIncomingLocation(uid, loc)
                            } catch (e: Exception) {
                                SystemLogger.e("LocationRepository", "Error processing location snapshot for $uid: ${e.message}")
                            }
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {
                        SystemLogger.e("LocationRepository", "Cloud Stream Aborted for $uid: ${error.message}")
                    }
                }
                ref.addValueEventListener(listener)
                userLocationListeners[uid] = listener
                activeListeners[ref] = listener
            }

            // 🚀 LIVE PROFILE SYNCHRONIZATION: Listen directly to Profile changes for real-time avatar updates
            if (!profileListeners.containsKey(uid)) {
                // [Variables] profRef, profListener | [Constants] None | [Dependencies] FirebaseComm, ValueEventListener | [Integration Points] Profile avatar live sync
                val profRef = FirebaseComm.devicesRef.child(uid).child("profile")
                // 🛡️ MEMORY SENTINEL: Do not keepSynced() large Base64 avatar payloads to offline persistence SQLite DB
                val profListener = object : ValueEventListener {
                    // [Variables] profAvatar, profName, avatarData, cleanUid, rawClean, hwClean, effectiveAvatar, db, targetLocKey, cur, equippedId, nestedAvatar, rawProfAvatar | [Constants] None | [Dependencies] DatabaseHelper, AvatarLoader, SystemLogger, DeviceIdentityHelper | [Integration Points] MapActivity, LocationRepository
                    override fun onDataChange(snapshot: DataSnapshot) {
                        telemetryExecutor.execute {
                            try {
                                val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid)
                                val rawClean = cleanUid.removePrefix("HW_")
                                val hwClean = if (cleanUid.startsWith("HW_")) cleanUid else "HW_$cleanUid"

                                val equippedId = snapshot.child("equipped_avatar_id").getValue(Int::class.java)
                                    ?: FirebaseComm.safeInt(snapshot.child("equipped_avatar_id"))
                                val nestedAvatar = snapshot.child(cleanUid).child("avatar_id").value?.toString()
                                val rawProfAvatar = snapshot.child("avatar_id").value?.toString()

                                val profAvatar = when {
                                    !nestedAvatar.isNullOrEmpty() && nestedAvatar.startsWith("AV_") -> nestedAvatar
                                    equippedId == -1 -> "AV_${cleanUid}_01"
                                    !rawProfAvatar.isNullOrEmpty() && rawProfAvatar.startsWith("AV_") -> rawProfAvatar
                                    !rawProfAvatar.isNullOrEmpty() && rawProfAvatar != "1" && rawProfAvatar != "avatar_custom_1" -> rawProfAvatar
                                    equippedId != null && equippedId > 0 -> "avatar_custom_$equippedId"
                                    !rawProfAvatar.isNullOrEmpty() -> rawProfAvatar
                                    else -> snapshot.child("appearance").child("avatar_id").value?.toString()
                                }

                                val profName = snapshot.child("name").value?.toString()
                                    ?: snapshot.child("fullName").value?.toString()
                                    ?: snapshot.child("userName").value?.toString()
                                    ?: snapshot.child("displayName").value?.toString()
                                    ?: snapshot.child("nickname").value?.toString()
                                    ?: snapshot.child("nickName").value?.toString()
                                    ?: snapshot.child("owner_name").value?.toString()
                                    ?: snapshot.child("device_name").value?.toString()
                                    ?: snapshot.child("model").value?.toString()

                                val avatarData = snapshot.child("avatar_data").value?.toString()
                                    ?: snapshot.child(cleanUid).child("avatar_data").value?.toString()

                                if (!avatarData.isNullOrEmpty()) {
                                    val h = avatarData.hashCode()
                                    if (avatarHashCache[cleanUid] != h) {
                                        avatarHashCache[cleanUid] = h
                                        try {
                                            val cleanB64 = if (avatarData.contains(",")) avatarData.substringAfter(",") else avatarData
                                            val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                            val dir = java.io.File(context.filesDir, "avatars")
                                            if (!dir.exists()) dir.mkdirs()
                                            for (fname in listOf(uid, cleanUid, rawClean, hwClean).distinct()) {
                                                try { java.io.File(dir, "${fname}_custom.png").writeBytes(bytes) } catch (_: Exception) {}
                                            }
                                        } catch (_: Exception) {}
                                    }
                                }

                                val effectiveAvatar = profAvatar ?: (if (!avatarData.isNullOrEmpty()) "AV_${cleanUid}_01" else null)

                                val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                                val currentAv = db.getDeviceCentricAvatar(cleanUid)
                                val currentName = db.getDeviceCentricName(cleanUid)
                                val isCustomAvatar = !effectiveAvatar.isNullOrEmpty() && effectiveAvatar != "butterfly" && effectiveAvatar != "1"
                                val avatarChanged = isCustomAvatar && currentAv != effectiveAvatar
                                val isProfNameValid = !profName.isNullOrEmpty() && !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(profName, false)
                                val nameChanged = isProfNameValid && currentName != profName

                                if (avatarChanged || nameChanged) {
                                    val avToPersist = if (avatarChanged) effectiveAvatar else currentAv
                                    val nameToPersist = if (nameChanged) profName else currentName
                                    for (idToUpdate in listOf(cleanUid, uid, rawClean, hwClean).distinct()) {
                                        db.updateDeviceIdentityAndAvatar(idToUpdate, nameToPersist, avToPersist, notifyCloud = false)
                                        if (avatarChanged) {
                                            db.commitAnalyticalDossier(idToUpdate, mapOf("avatar_id" to effectiveAvatar!!, "equipped_avatar_id" to effectiveAvatar))
                                            com.jdroidx.jfindme.utils.AvatarLoader.evictDevice(idToUpdate)
                                        }
                                    }
                                }
                                
                                val targetLocKey = listOf(cleanUid, uid, rawClean, hwClean)
                                    .firstOrNull { latestLocations.containsKey(it) }
                                if (targetLocKey != null) {
                                    val cur = latestLocations[targetLocKey]
                                    var locChanged = false
                                    if (cur != null) {
                                        if (isCustomAvatar && cur.avatar_id != effectiveAvatar) {
                                            cur.avatar_id = effectiveAvatar
                                            locChanged = true
                                        }
                                        if (isProfNameValid && cur.userName != profName) {
                                            cur.userName = profName
                                            locChanged = true
                                        }
                                    }
                                    if (locChanged) {
                                        _userLocations.postValue(latestLocations.values.sortedWith(
                                            compareByDescending<UserLocation> { it.isSosActive }
                                                .thenByDescending { it.getLongTimestamp() }
                                        ))
                                    }
                                }
                            } catch (e: Exception) {
                                SystemLogger.e("LocationRepository", "Profile Avatar/Name Sync Failed for $uid", e)
                            }
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                profRef.addValueEventListener(profListener)
                profileListeners[uid] = profListener
                activeListeners[profRef] = profListener
            }

            // 🔋 LIVE TELEMETRY JOIN: Listen to devices/{uid}/telemetry for battery_pct, is_charging, is_sos, last_heartbeat
            if (!telemetryListeners.containsKey(uid)) {
                val teleRef = FirebaseComm.devicesRef.child(uid).child("telemetry")
                val teleListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        telemetryExecutor.execute {
                            try {
                                val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid)
                                val rawClean = cleanUid.removePrefix("HW_")
                                val hwClean = if (cleanUid.startsWith("HW_")) cleanUid else "HW_$cleanUid"

                                val teleBattery = FirebaseComm.safeInt(snapshot.child("battery_pct"))
                                    ?: FirebaseComm.safeInt(snapshot.child("battery"))
                                val teleCharging = snapshot.child("is_charging").getValue(Boolean::class.java)
                                val teleSos = snapshot.child("is_sos").getValue(Boolean::class.java)
                                val teleHb = FirebaseComm.safeLong(snapshot.child("last_heartbeat"))
                                    ?: FirebaseComm.safeLong(snapshot.child("last_seen"))

                                if (teleBattery != null && teleBattery in 0..100 && (teleHb ?: 0L) > 0L) {
                                    com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                                        .updateDeviceVitalsTelemetry(cleanUid, teleBattery, teleHb!!, teleCharging ?: false)
                                }

                                val targetLocKey = listOf(cleanUid, uid, rawClean, hwClean)
                                    .firstOrNull { latestLocations.containsKey(it) }
                                if (targetLocKey != null) {
                                    val cur = latestLocations[targetLocKey]
                                    var changed = false
                                    if (cur != null) {
                                        if (teleBattery != null && teleBattery in 0..100 && cur.batteryLevel != teleBattery) {
                                            cur.batteryLevel = teleBattery
                                            changed = true
                                        }
                                        if (teleCharging != null && cur.isCharging != teleCharging) {
                                            cur.isCharging = teleCharging
                                            changed = true
                                        }
                                        if (teleSos != null && cur.isSosActive != teleSos) {
                                            cur.isSosActive = teleSos
                                            changed = true
                                        }
                                        if (teleHb != null && teleHb > cur.getLongTimestamp()) {
                                            cur.timestamp = teleHb
                                            changed = true
                                        }
                                    }
                                    if (changed) {
                                        postLocationsCoalesced()
                                    }
                                }
                            } catch (e: Exception) {
                                SystemLogger.e("LocationRepository", "Telemetry Join Sync Failed for $uid: ${e.message}")
                            }
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                teleRef.addValueEventListener(teleListener)
                telemetryListeners[uid] = teleListener
                activeListeners[teleRef] = teleListener
            }
        }
        _userLocations.postValue(latestLocations.values.sortedWith(
            compareByDescending<UserLocation> { it.isSosActive }
                .thenByDescending { it.getLongTimestamp() }
        ))
    }

    private fun loadCachedOfflineLocations() {
        try {
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val lastLat = prefs.getFloat("last_known_lat", 0f).toDouble()
            val lastLng = prefs.getFloat("last_known_lng", 0f).toDouble()
            val myUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: ""
            val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val myHwUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
            val myRawId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getRawAndroidId(context)
            val selfCanon = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(myAgentId)
            // 🛡️ SSOT Anchor: Always anchor self to canonical myAgentId (matches saveLocation canonicalStoreId)
            val selfStoreId = if (selfCanon.isNotEmpty()) selfCanon else (if (myUid.isNotEmpty()) myUid else "SELF_USER")

            if (lastLat != 0.0 && lastLng != 0.0) {
                if (myUid.isNotEmpty()) latestLocations.remove(myUid)
                latestLocations.remove("SELF_USER")
                latestLocations.remove("You")
                val selfLoc = UserLocation(
                    userId = selfStoreId,
                    userName = "You",
                    latitude = lastLat,
                    longitude = lastLng,
                    timestamp = System.currentTimeMillis()
                )
                latestLocations[selfStoreId] = selfLoc
            }

            val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
            val roster = db.getOfflineRoster()
            for (node in roster) {
                val peerId = (node["uid_1"] ?: node["uid_2"] ?: node["connected_id"])?.toString() ?: continue
                val peerCanon = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(peerId)
                val isSelfRoster = peerId.isEmpty() ||
                    peerId.equals(selfStoreId, ignoreCase = true) ||
                    peerId.equals(myAgentId, ignoreCase = true) ||
                    (selfCanon.isNotEmpty() && peerCanon.equals(selfCanon, ignoreCase = true)) ||
                    (myUid.isNotEmpty() && peerId.equals(myUid, ignoreCase = true)) ||
                    peerId.equals(myHwUid, ignoreCase = true) ||
                    peerId.equals(myRawId, ignoreCase = true) ||
                    peerId.equals("SELF_USER", ignoreCase = true) ||
                    peerId.equals("You", ignoreCase = true)
                if (isSelfRoster) continue
                val hist = db.getLatestHistoricalLocation(peerId)
                if (hist != null) {
                    val lat = hist["lat"] as? Double ?: 0.0
                    val lng = hist["lng"] as? Double ?: 0.0
                    val ts = hist["timestamp"] as? Long ?: 0L
                    val acc = (hist["accuracy"] as? Number)?.toFloat() ?: 0f
                    val brg = (hist["bearing"] as? Number)?.toFloat() ?: 0f
                    val alt = (hist["altitude"] as? Number)?.toDouble() ?: 0.0
                    val motion = hist["motion_state"] as? String ?: "UNKNOWN"
                    if (lat != 0.0 && lng != 0.0 && !latestLocations.containsKey(peerId)) {
                        val peerName = db.getDeviceCentricName(peerId)
                        val peerAvatar = db.getDeviceCentricAvatar(peerId)
                        latestLocations[peerId] = UserLocation(
                            userId = peerId,
                            userName = if (peerName.isNotBlank() && !peerName.startsWith("Agent_")) peerName else "Peer Node",
                            avatar_id = peerAvatar,
                            latitude = lat,
                            longitude = lng,
                            timestamp = ts,
                            accuracy = acc,
                            bearing = brg,
                            altitude = alt,
                            motion_state = motion
                        )
                    }
                }
            }

            if (latestLocations.isNotEmpty()) {
                _userLocations.postValue(latestLocations.values.sortedWith(
                    compareByDescending<UserLocation> { it.isSosActive }
                        .thenByDescending { it.getLongTimestamp() }
                ))
            }
        } catch (e: Exception) {
            SystemLogger.e("LocationRepository", "Error loading cached offline locations", e)
        }
    }

    fun startListening() {
        // 🚀 INSTANT STASH PAINT: Dispatch cached SQLite & registry fixes in <50ms
        loadCachedOfflineLocations()
        // 🚀 SYNCHRONOUS BOOTSTRAP: Listen immediately for local SQLite verified devices without waiting for cloud auth
        updateTargetListeners()

        val myAuthUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)

        if (myAuthUid.isNullOrEmpty()) {
            SystemLogger.w("LocationRepository", "Cloud auth not ready on startListening; local mesh listeners active.")
            return
        }

        FirebaseComm.resolveHardwareIdentity(myAuthUid) { agentId ->
            val finalId = agentId ?: "LEGACY_NODE"
            
            updateTargetListeners()
            
            val groupRef = FirebaseComm.devicesRef.child(finalId).child("profile").child("active_group")
            val groupListener = object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val rawGroup = snap.getValue(String::class.java) ?: ""
                    val myGroup = if (rawGroup.isNotEmpty() && rawGroup != "DEFAULT_GROUP") {
                        rawGroup
                    } else {
                        com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                    }
                    com.jdroidx.jfindme.utils.RegistryManager.setActiveGroup(context, myGroup)
                    
                    val relRef = FirebaseComm.relationshipsRef.child(myGroup)
                    val signalRef = relRef.child("signals").child("refresh_roster")
                    val processSnapshot: (DataSnapshot) -> Unit = { relSnap ->
                        telemetryExecutor.execute {
                            try {
                                val localDb = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                                // [Variables] csv: StringBuilder, unifiedPairs: DataSnapshot, directPairs: DataSnapshot, approvals: DataSnapshot, membersSnap: DataSnapshot, devicesSnap: DataSnapshot, cleanPairKey: String, cleanTargetId: String, cleanMId: String, cleanDId: String | [Constants] None | [Dependencies] FirebaseComm, RegistryManager, SharedPreferences, DeviceIdentityHelper | [Integration Points] linked_devices_csv, updateTargetListeners
                                val csv = StringBuilder(finalId).append(",")
                                
                                // 1. Unified `devices/$finalId/paired_with`
                                val unifiedPairs = relSnap.child("devices").child(finalId).child("paired_with")
                                unifiedPairs.children.forEach { pair ->
                                    val pairKey = pair.key
                                    val cleanPairKey = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(pairKey)
                                    if (cleanPairKey.isNotEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPairKey) && !localDb.isDeviceDeleted(cleanPairKey) && !localDb.isDeviceDeleted(pairKey ?: "") && pair.getValue(Boolean::class.java) == true && pair.key != null) {
                                        if (!csv.contains("${pair.key},")) {
                                            csv.append(pair.key).append(",")
                                        }
                                    }
                                }

                                // 2. Legacy `direct_pairs/$finalId` for backwards compatibility
                                val directPairs = relSnap.child("direct_pairs").child(finalId)
                                directPairs.children.forEach { pair ->
                                    val pairKey = pair.key
                                    val cleanPairKey = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(pairKey)
                                    if (cleanPairKey.isNotEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPairKey) && !localDb.isDeviceDeleted(cleanPairKey) && !localDb.isDeviceDeleted(pairKey ?: "") && pair.getValue(Boolean::class.java) == true && pair.key != null) {
                                        if (!csv.contains("${pair.key},")) {
                                            csv.append(pair.key).append(",")
                                        }
                                    }
                                }
                                
                                val approvals = relSnap.child("sharing_approvals")
                                approvals.children.forEach { targetSnap ->
                                    val targetId = targetSnap.key
                                    val cleanTargetId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(targetId)
                                    if (!targetId.isNullOrEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanTargetId) && !localDb.isDeviceDeleted(cleanTargetId) && !localDb.isDeviceDeleted(targetId) && targetSnap.child(finalId).getValue(Boolean::class.java) == true) {
                                        if (!csv.contains("$targetId,")) {
                                            csv.append(targetId).append(",")
                                        }
                                    }
                                }

                                // 2b. 🪦 Process incoming circle tombstones: evict unlinked/purged nodes dynamically without re-broadcasting
                                val tombstonesSnap = relSnap.child("tombstones")
                                tombstonesSnap.children.forEach { tSnap ->
                                    val tId = (tSnap.child("agentId").getValue(String::class.java) ?: tSnap.key ?: "").trim()
                                    val cleanTId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(tId)
                                    if (cleanTId.isNotBlank() && cleanTId != finalId) {
                                        if (!com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanTId)) {
                                            com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, cleanTId)
                                            localDb.deleteRosterNode(cleanTId, myGroup, pushToCloud = false)
                                            removeTarget(cleanTId)
                                        }
                                    }
                                }

                                // 3. 🚀 CIRCLE MEMBERS & DEVICES SSOT: Host sees non-restricted circle members; non-host peers ONLY see directly paired devices
                                val isHostNode = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, finalId)
                                val membersSnap = relSnap.child("members")
                                membersSnap.children.forEach { mSnap ->
                                    val mId = mSnap.key
                                    val cleanMId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(mId)
                                    val mScope = mSnap.child("scope").getValue(String::class.java) ?: ""
                                    val mRole = mSnap.child("role").getValue(String::class.java) ?: ""
                                    val isRestrictedPeer = mScope.equals("DIRECT_PAIR_ONLY", true) ||
                                        com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(mRole)
                                    val isDirectlyPaired = (!isRestrictedPeer && isHostNode) ||
                                        relSnap.child("devices").child(finalId).child("paired_with").hasChild(mId ?: "") ||
                                        relSnap.child("direct_pairs").child(finalId).child(mId ?: "").getValue(Boolean::class.java) == true ||
                                        localDb.isDevicePairedWith(finalId, cleanMId)
                                    if (isDirectlyPaired && !mId.isNullOrEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanMId) && !localDb.isDeviceDeleted(cleanMId) && !localDb.isDeviceDeleted(mId) && !csv.contains("$mId,")) {
                                        csv.append(mId).append(",")
                                    }
                                }
                                val devicesSnap = relSnap.child("devices")
                                devicesSnap.children.forEach { dSnap ->
                                    val dId = dSnap.key
                                    val cleanDId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(dId)
                                    val dScope = dSnap.child("membership").child("scope").getValue(String::class.java) ?: ""
                                    val dRole = dSnap.child("membership").child("role").getValue(String::class.java) ?: ""
                                    val isRestrictedPeer = dScope.equals("DIRECT_PAIR_ONLY", true) ||
                                        com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(dRole)
                                    val isDirectlyPaired = (!isRestrictedPeer && isHostNode) ||
                                        dSnap.child("paired_with").hasChild(finalId) ||
                                        relSnap.child("direct_pairs").child(finalId).child(dId ?: "").getValue(Boolean::class.java) == true ||
                                        localDb.isDevicePairedWith(finalId, cleanDId)
                                    if (isDirectlyPaired && !dId.isNullOrEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanDId) && !localDb.isDeviceDeleted(cleanDId) && !localDb.isDeviceDeleted(dId) && !csv.contains("$dId,")) {
                                        csv.append(dId).append(",")
                                    }
                                }
                                
                                val oldCsv = prefs.getString("linked_devices_csv", "") ?: ""
                                val newCsv = csv.toString()
                                if (oldCsv != newCsv) {
                                    prefs.edit().putString("linked_devices_csv", newCsv).apply()
                                    updateTargetListeners()
                                }
                            } catch (e: Exception) {
                                SystemLogger.e("LocationRepository", "Error resolving active group devices: ${e.message}")
                            }
                        }
                    }

                    // 🛡️ SCALE GUARD: Listen ONLY to the 8-byte refresh_roster signal instead of the entire /relationships/$myGroup tree
                    val signalListener = object : ValueEventListener {
                        override fun onDataChange(sigSnap: DataSnapshot) {
                            relRef.get().addOnSuccessListener { relSnap ->
                                processSnapshot(relSnap)
                            }.addOnFailureListener { err ->
                                SystemLogger.w("LocationRepository", "Group roster fetch failed: ${err.message}")
                            }
                        }
                        override fun onCancelled(err: DatabaseError) {
                            SystemLogger.e("LocationRepository", "Active Group Signal Sync Failed: ${err.message}")
                        }
                    }
                    activeListeners.remove(signalRef)?.let { try { signalRef.removeEventListener(it) } catch (_: Exception) {} }
                    signalRef.addValueEventListener(signalListener)
                    activeListeners[signalRef] = signalListener
                }
                override fun onCancelled(err: DatabaseError) {
                    SystemLogger.e("LocationRepository", "Group Lookup Failed: ${err.message}")
                }
            }
            activeListeners.remove(groupRef)?.let { try { groupRef.removeEventListener(it) } catch (_: Exception) {} }
            groupRef.addValueEventListener(groupListener)
            activeListeners[groupRef] = groupListener
                
            val friendRef = FirebaseComm.devicesRef.child(finalId).child("profile").child("friend_matrix")
            val friendListener = object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    telemetryExecutor.execute {
                        try {
                            val localDb = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                            val csv = StringBuilder()
                            snap.children.forEach { childSnap -> 
                                val fId = childSnap.key
                                val cleanFId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(fId)
                                if (!fId.isNullOrEmpty() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanFId) && !localDb.isDeviceDeleted(cleanFId) && !localDb.isDeviceDeleted(fId)) {
                                    csv.append(fId).append(",") 
                                }
                            }
                            val oldFriendCsv = prefs.getString("friend_matrix_csv", "") ?: ""
                            val newFriendCsv = csv.toString()
                            if (oldFriendCsv != newFriendCsv) {
                                prefs.edit().putString("friend_matrix_csv", newFriendCsv).apply()
                                updateTargetListeners()
                            }
                        } catch (e: Exception) {
                            SystemLogger.e("LocationRepository", "Error processing friend matrix: ${e.message}")
                        }
                    }
                }
                override fun onCancelled(err: DatabaseError) {
                    SystemLogger.e("LocationRepository", "Friend Matrix Sync Failed: ${err.message}")
                }
            }
            activeListeners.remove(friendRef)?.let { try { friendRef.removeEventListener(it) } catch (_: Exception) {} }
            friendRef.addValueEventListener(friendListener)
            activeListeners[friendRef] = friendListener

            // 🚀 RELATIONSHIP MESH LISTENER: Listen to self device's direct relationships node
            // When another device pairs Device B to this device or updates roles, sync directly to local SQLite
            val selfRelRef = FirebaseComm.devicesRef.child(finalId).child("relationships")
            val selfRelListener = object : ValueEventListener {
                // [Variables] selfRelSnap, peerId, cleanPeerId, role, group, localDb, changed | [Constants] None | [Dependencies] DatabaseHelper, RegistryManager, SystemLogger, DeviceIdentityHelper | [Integration Points] LocationRepository, MapActivity, FamilyFriendsActivity
                override fun onDataChange(selfRelSnap: DataSnapshot) {
                    telemetryExecutor.execute {
                        try {
                            val localDb = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
                            var changed = false
                            for (relChild in selfRelSnap.children) {
                                val peerId = relChild.key ?: continue
                                if (peerId.isBlank()) continue
                                val cleanPeerId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(peerId)
                                if (com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPeerId) || localDb.isDeviceDeleted(cleanPeerId) || localDb.isDeviceDeleted(peerId)) continue
                                val role = relChild.child("role").value?.toString()
                                val targetRole = relChild.child("target_role").value?.toString()
                                val group = relChild.child("group").value?.toString() ?: ("GRP_" + finalId)
                                val relTsModified = FirebaseComm.safeLong(relChild.child("ts_modified")) ?: System.currentTimeMillis()
                                if (!role.isNullOrBlank()) {
                                    val isFriend = relChild.child("is_friend").getValue(Boolean::class.java)
                                        ?: (role.contains("Friend", ignoreCase = true) || role.contains("Peer", ignoreCase = true) || role.contains("Colleague", ignoreCase = true))
                                    val famRole = if (isFriend) "None" else role
                                    val frRole = if (isFriend) role else "None"

                                    com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).updateCitizenRole(peerId, famRole, frRole, isFriend, group, relTsModified)
                                    val rName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, peerId)
                                    localDb.saveRosterNode(peerId, rName, role, "LIVE", false, isFriend)
                                    changed = true
                                }
                                if (!targetRole.isNullOrBlank()) {
                                    val selfIsFriend = relChild.child("is_friend").getValue(Boolean::class.java)
                                        ?: com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(targetRole)
                                    com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).updateCitizenRole(finalId, if (selfIsFriend) "None" else targetRole, if (selfIsFriend) targetRole else "None", selfIsFriend, group, relTsModified)
                                    if (selfIsFriend) com.jdroidx.jfindme.utils.RegistryManager.setRoleFriend(context, targetRole)
                                    else com.jdroidx.jfindme.utils.RegistryManager.setRoleFamily(context, targetRole)
                                    changed = true
                                }
                            }
                            if (changed) {
                                updateTargetListeners()
                                val refreshIntent = android.content.Intent("com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED").apply {
                                    setPackage(context.packageName)
                                    putExtra("category", "ROSTER")
                                    putExtra("EXTRA_CATEGORY", "ROSTER")
                                }
                                context.sendBroadcast(refreshIntent)
                            }
                        } catch (e: Exception) {
                            SystemLogger.e("LocationRepository", "Self relationships sync failed", e)
                        }
                    }
                }
                override fun onCancelled(err: DatabaseError) {
                    SystemLogger.e("LocationRepository", "Self relationships listener cancelled: ${err.message}")
                }
            }
            selfRelRef.addValueEventListener(selfRelListener)
            activeListeners[selfRelRef] = selfRelListener
        }
    }

    fun stopListening() {
        activeListeners.forEach { (ref, listener) ->
            ref.removeEventListener(listener)
        }
        activeListeners.clear()
        userLocationListeners.clear()
        profileListeners.clear()
        telemetryListeners.clear()
        latestLocations.clear()
    }

    @JvmOverloads
    fun updateMyLocation(userLocation: UserLocation, skipGeocode: Boolean = false) {
        updateMyLocationWithStatus(userLocation, skipGeocode)
    }

    /**
     * Same as updateMyLocation, returning true ONLY if coordinates were actually dispatched to cloud.
     */
    @JvmOverloads
    fun updateMyLocationWithStatus(userLocation: UserLocation, skipGeocode: Boolean = false): Boolean {
        if (skipGeocode) {
            val fallbackAddr = cachedHumanAddress ?: String.format(
                Locale.US, "%.5f° %s, %.5f° %s",
                kotlin.math.abs(userLocation.latitude), if (userLocation.latitude >= 0) "N" else "S",
                kotlin.math.abs(userLocation.longitude), if (userLocation.longitude >= 0) "E" else "W"
            )
            return finalizeLocationPush(userLocation, fallbackAddr)
        }
        val currentTime = System.currentTimeMillis()
        val currentLocation = android.location.Location("").apply {
            latitude = userLocation.latitude
            longitude = userLocation.longitude
        }

        val timeElapsed = currentTime - lastGeocodeTime
        val distanceMoved = lastGeocodedLocation?.distanceTo(currentLocation) ?: Float.MAX_VALUE

        if (timeElapsed < 60000 && distanceMoved < 50f) {
            return finalizeLocationPush(userLocation, cachedHumanAddress)
        }

        lastGeocodeTime = currentTime
        lastGeocodedLocation = currentLocation

        // ⚡ ZERO-BLOCK HOST REFRESH: Push live coordinates immediately using cached/fallback address;
        // refresh Geocoder asynchronously in background so 2G/3G Geocoder timeouts never stall host device updates.
        val immediateAddr = cachedHumanAddress ?: String.format(
            Locale.US, "%.5f° %s, %.5f° %s",
            kotlin.math.abs(userLocation.latitude), if (userLocation.latitude >= 0) "N" else "S",
            kotlin.math.abs(userLocation.longitude), if (userLocation.longitude >= 0) "E" else "W"
        )
        val dispatched = finalizeLocationPush(userLocation, immediateAddr)

        val geocoder = Geocoder(context, Locale.getDefault())
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(userLocation.latitude, userLocation.longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    cachedHumanAddress = addresses[0].getAddressLine(0)
                }
            } catch (e: Exception) {
                SystemLogger.d("LocationRepository", "Background Geocoding skipped/timed out: ${e.message}")
            }
        }
        return dispatched
    }

    // [Variables] enrichedLocation, rId | [Constants] None | [Dependencies] offlineSyncManager, processIncomingLocation | [Integration Points] Immediate Host Marker Loopback
    private fun finalizeLocationPush(userLocation: UserLocation, finalAddress: String?): Boolean {
        val enrichedLocation = userLocation.copy(address = finalAddress)
        // 🔋 Spark Quota & Cellular Radio Sentinel: Single authoritative cloud upload with spatial dead-reckoning & heartbeat throttle
        val dispatched = offlineSyncManager.syncLocationWithStatus(enrichedLocation, true)
        // 🚀 CRITICAL FIX: Loopback Self GNSS fix immediately into local in-memory repository (Zero radio cost)
        val rId = enrichedLocation.getResolvedUserId()
        if (rId.isNotEmpty()) {
            processIncomingLocation(rId, enrichedLocation)
        }
        return dispatched
    }

    fun updateUserLocation(userLocation: UserLocation) {
        val rId = userLocation.getResolvedUserId()
        if (rId.isNotEmpty()) {
            val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: ""
            val epochId = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                .getString("install_epoch_id", "") ?: ""
            if (authUid.isNotEmpty()) {
                FirebaseComm.syncPartitionedLocationTrace(authUid, rId, epochId, userLocation)
            } else {
                SystemLogger.d("LocationRepository", "Standby fix: Cached in secure offline vault while awaiting authentication.")
            }
        }
    }

    fun fetchHistory(userId: String, startTs: Long, endTs: Long, callback: (List<UserLocation>) -> Unit) {
        val repo = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
        val selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val cleanTargetId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(userId)
        if (cleanTargetId != selfId && !com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(context, cleanTargetId, com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_HISTORY)) {
            SystemLogger.w("LocationRepository", "Blocked history access for peer without PERM_HISTORY: $cleanTargetId")
            Handler(Looper.getMainLooper()).post { callback(emptyList()) }
            return
        }
        val localPoints = repo.getRawHistoryPoints(userId, startTs, endTs)

        if (!FirebaseComm.isAuthenticated()) {
            // 🛡️ Offline / Zero-Trust Sentinel: Provide instant local SQLite ledger history (Latest first)
            val sortedLocal = localPoints.sortedByDescending { it.getLongTimestamp() }
            Handler(Looper.getMainLooper()).post {
                callback?.invoke(sortedLocal)
            }
            return
        }

        val startKey = FirebaseComm.getInvertedForensicKey(endTs)
        val endKey = FirebaseComm.getInvertedForensicKey(startTs)

        FirebaseComm.getDeepHistoryRef(userId)
            .orderByKey()
            .startAt(startKey)
            .endAt(endKey)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val points = mutableListOf<UserLocation>()
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        snapshot.children.forEach { child ->
                            child.getValue(UserLocation::class.java)?.let { point ->
                                val effectiveTs = if (point.getLongTimestamp() <= 0L || point.timestamp == "" || point.timestamp == null) {
                                    val childKey = child.key ?: ""
                                    FirebaseComm.parseTimestampFromInvertedKey(childKey)
                                } else {
                                    point.getResolvedTimestamp()
                                }
                                point.timestamp = effectiveTs
                                val childSos = child.child("sos").getValue(Boolean::class.java) 
                                    ?: child.child("isSosActive").getValue(Boolean::class.java) 
                                    ?: point.isSosActive
                                val childBattery = FirebaseComm.safeInt(child.child("battery"))
                                    ?: FirebaseComm.safeInt(child.child("batteryLevel"))
                                    ?: point.batteryLevel
                                point.isSosActive = childSos
                                point.batteryLevel = childBattery
                                points.add(point)
                                
                                repo.saveHistoryPoint(
                                    userId,
                                    point.getResolvedDeviceId(),
                                    point.latitude,
                                    point.longitude,
                                    point.speed,
                                    point.batteryLevel.toInt(),
                                    point.isSosActive,
                                    point.address,
                                    effectiveTs,
                                    point.accuracy,
                                    point.bearing,
                                    point.altitude,
                                    point.motion_state
                                )
                            }
                        }
                        val finalResult = (if (points.isNotEmpty()) points else localPoints).sortedByDescending { it.getLongTimestamp() }
                        Handler(Looper.getMainLooper()).post {
                            callback?.invoke(finalResult)
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    // 🛡️ Closed-Loop Fault Tolerance: Return local SQLite points on cloud abort (Latest first)
                    val sortedLocal = localPoints.sortedByDescending { it.getLongTimestamp() }
                    Handler(Looper.getMainLooper()).post {
                        callback?.invoke(sortedLocal)
                    }
                }
            })
    }

    companion object {
        @Volatile
        private var INSTANCE: LocationRepository? = null

        @JvmStatic
        fun getInstance(context: Context): LocationRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocationRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
