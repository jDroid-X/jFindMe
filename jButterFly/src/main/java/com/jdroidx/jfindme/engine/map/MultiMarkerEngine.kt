package com.jdroidx.jfindme.engine.map

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Point
import android.view.animation.LinearInterpolator
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.*
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.AvatarCalloutGenerator
import com.jdroidx.jfindme.utils.AvatarLoader
import com.jdroidx.jfindme.utils.SystemLogger
import kotlin.math.*

/**
 * 🗺️ ENTERPRISE ANTI-OVERLAP MULTI-MARKER ENGINE (50dp Center-to-Center Standard)
 * Implements Google Maps & Apple Find My benchmarks:
 * 1. 50dp Center-to-Center Strict Spacing: Exact 50dp separation across co-located avatars.
 * 2. Apple Find My Spiderweb Anchor Lines: Subtle connecting polylines from dispersed avatars to the true centroid.
 * 3. Directional Heading & Motion Badges: Heading chevrons, driving speed (km/h), walking & battery status.
 * 4. Zoom-Adaptive Dynamic Re-Projection: Continuous collision recalculation on camera movement.
 * 5. Ghost Mode Persistence: 50% opacity preservation for offline family members.
 */
object MultiMarkerEngine {

    private const val TAG = "MultiMarkerEngine"

    const val DEFAULT_SPACING_DP = 64.0
    const val MIN_SPACING_DP = 50.0
    const val MAX_SPACING_DP = 100.0

    var configuredSpacingDp: Double = DEFAULT_SPACING_DP

    @JvmStatic
    fun calculateDispersionRadius(targetDistanceDp: Double, clusterSize: Int): Double {
        val count = clusterSize.coerceAtLeast(2)
        val sinVal = kotlin.math.sin(Math.PI / count)
        val halfD = targetDistanceDp / 2.0
        return halfD / (if (sinVal > 0.01) sinVal else 1.0)
    }

    @JvmStatic
    fun calculateAuraBoundingRadius(targetDistanceDp: Double, clusterSize: Int, avatarIconRadiusDp: Double = 24.0): Double {
        return calculateDispersionRadius(targetDistanceDp, clusterSize) + avatarIconRadiusDp
    }

    @JvmStatic
    fun calculateCircumference(targetDistanceDp: Double, clusterSize: Int): Double {
        return 2.0 * Math.PI * calculateDispersionRadius(targetDistanceDp, clusterSize)
    }

    private val activeDeviceMarkerMap = java.util.concurrent.ConcurrentHashMap<String, Marker>()
    private val activeAnimators = java.util.concurrent.ConcurrentHashMap<String, ValueAnimator>()
    private val activeSpiderLines = mutableListOf<Polyline>()
    private val activeCentroidMarkers = mutableListOf<Marker>()
    
    private val userRoleCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val iconCache = java.util.concurrent.ConcurrentHashMap<String, BitmapDescriptor>()
    private val lastRenderedMeta = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var activeGridMap: java.lang.ref.WeakReference<GoogleMap>? = null

    // 🚀 POKÉMON GO TWO-PASS ASYNC POOL: Decodes & synthesizes callout bitmaps across 3 parallel worker threads
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val calloutPrewarmExecutor = java.util.concurrent.Executors.newFixedThreadPool(3)
    private val prewarmedCalloutBitmaps = java.util.concurrent.ConcurrentHashMap<String, Triple<String, Long, android.graphics.Bitmap>>()
    private val pendingPrewarmKeys = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    private val placeholderCache = android.util.LruCache<String, BitmapDescriptor>(60)
    private val prewarmLock = Any()
    private val globalIconEpoch = java.util.concurrent.atomic.AtomicLong(1L)
    private val deviceIconEpochs = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong>()
    @Volatile private var prewarmNotifyRunnable: Runnable? = null

    private fun currentEpochFor(deviceId: String): Long {
        val devEpoch = deviceIconEpochs.getOrPut(deviceId) { java.util.concurrent.atomic.AtomicLong(1L) }.get()
        return (globalIconEpoch.get() * 100000L) + devEpoch
    }

    // 🚀 IN-MEMORY HIGH-SPEED CACHES: Eliminates main-thread SQLite queries during live map frames
    private var lastRosterFetchEpoch: Long = 0L
    private var memCachedOfflineRoster: List<Map<String, Any>> = emptyList()
    private var lastScopedFetchEpoch: Long = 0L
    private var memCachedScopedIds: Set<String> = emptySet()
    private val deletedDevicesMemCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private val ssotNameMemCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()
    private val pendingUnlinkMemCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private val latestCandidatesById = java.util.concurrent.ConcurrentHashMap<String, SpatialCandidate>()

    private data class SpatialCandidate(
        val deviceId: String,
        val rawLatLng: LatLng,
        val name: String,
        val avatarId: String?,
        val speedMps: Float = 0f,
        val bearing: Float = 0f,
        val batteryLevel: Int = -1,
        val isSos: Boolean = false,
        val timestamp: Long = 0L,
        var screenPoint: Point = Point(0, 0),
        var dispersedLatLng: LatLng = rawLatLng,
        var centroidLatLng: LatLng = rawLatLng,
        var stackIndex: Int = 0,
        var stackTotal: Int = 1
    )

    /**
     * [Variables] context, mapCore, locations, suppressDeviceIds, focusedDeviceId, isSpatialSeparation, isSuppressed | [Constants] None | [Dependencies] GoogleMap, UserLocation, RegistryManager | [Integration Points] MapActivity, MultiMarkerEngine
     * 🚀 MVVM PRIME DIRECTIVE: Strict Unidirectional Waterfall execution.
     * Supports SOP-5 Spatial Separation: excludes markers currently active in the Left Floating Rail unless focused.
     */
    @JvmStatic
    @JvmOverloads
    fun processViewModelLocations(
        context: Context,
        mapCore: GoogleMap,
        locations: List<UserLocation>,
        suppressDeviceIds: Set<String> = emptySet(),
        focusedDeviceId: String? = null
    ) {
        if (activeGridMap?.get() != mapCore) {
            resetEngineState()
            activeGridMap = java.lang.ref.WeakReference(mapCore)
        }

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val selfAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val selfHwUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
        val selfRawAndroidId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getRawAndroidId(context)
        val canonicalSelfId = if (myUid.isNotEmpty()) myUid else (if (selfAgentId.isNotEmpty()) selfAgentId else "SELF_USER")

        val candidates = mutableListOf<SpatialCandidate>()
        val allowedUUIDs = mutableListOf<String>()
        val seenDeviceIds = mutableSetOf<String>()
        var selfIncluded = false

        // 🛡️ Scoped Connected Devices SSOT: Enforce Star Topology Hub-and-Spoke isolation on map markers (TTL Cached)
        val deviceRepo = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
        val db = deviceRepo
        val now = System.currentTimeMillis()
        val strictScope = com.jdroidx.jfindme.utils.RegistryManager.isStrictRosterScopeEnabled(context)
        if (strictScope && (now - lastScopedFetchEpoch > 10000L || memCachedScopedIds.isEmpty())) {
            memCachedScopedIds = try {
                val focalId = if (selfAgentId.isNotBlank()) selfAgentId else (myUid.ifBlank { "" })
                if (focalId.isNotBlank()) db.getConnectedDeviceIds(focalId) else emptySet()
            } catch (e: Exception) {
                emptySet()
            }
            lastScopedFetchEpoch = now
        }
        val scopedIds = if (strictScope) memCachedScopedIds else emptySet()
        val isHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, selfAgentId)
        if (now - lastRosterFetchEpoch > 10000L || memCachedOfflineRoster.isEmpty()) {
            memCachedOfflineRoster = deviceRepo.getOfflineRoster()
            lastRosterFetchEpoch = now
        }
        val cachedOfflineRoster = memCachedOfflineRoster

        val isDeletedCached: (String) -> Boolean = { dId ->
            val entry = deletedDevicesMemCache[dId]
            if (entry != null && (now - entry.second < 10000L)) {
                entry.first
            } else {
                val del = deviceRepo.isDeviceDeleted(dId)
                deletedDevicesMemCache[dId] = Pair(del, now)
                del
            }
        }

        val sortedLocations = locations.filter { loc ->
            val dId = loc.getResolvedUserId()
            !isDeletedCached(dId)
        }.sortedWith(
            compareByDescending<UserLocation> { it.isSosActive }
                .thenByDescending { it.getLongTimestamp() }
        )

        // 1. Gather all active candidate targets (Strictly deduplicated by canonical identity)
        // [Variables] rawDeviceId, isMe, deviceId, candidateLat, candidateLng, hist, visibleBounds, isFarOffScreen, smoothed, rawLatLng | [Constants] 100, 10f | [Dependencies] RoadSmoothingEngine, DatabaseHelper, LatLngBounds | [Integration Points] processViewModelLocations, MapActivity
        for (ul in sortedLocations) {
            val rawDeviceId = ul.getResolvedUserId()
            if (rawDeviceId.isEmpty()) continue

            val canonRaw = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(rawDeviceId)
            val canonSelf = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(selfAgentId)
            val isMe = (rawDeviceId == selfAgentId || 
                        rawDeviceId == selfHwUid || 
                        rawDeviceId == selfRawAndroidId || 
                        rawDeviceId == myUid || 
                        rawDeviceId == "SELF_USER" || 
                        rawDeviceId.equals("You", ignoreCase = true) || 
                        (canonSelf.isNotEmpty() && canonRaw.equals(canonSelf, ignoreCase = true)) ||
                        (myUid.isNotEmpty() && rawDeviceId.equals(myUid, ignoreCase = true)) ||
                        (selfAgentId.isNotEmpty() && rawDeviceId.equals(selfAgentId, ignoreCase = true)))
            val deviceId = if (isMe) canonicalSelfId else canonRaw

            // 🛡️ Defense-in-Depth Scoped Isolation: Spoke devices strictly only render Self and Host
            if (!isMe && !isHost && !scopedIds.contains(deviceId) && !scopedIds.contains(rawDeviceId)) {
                continue
            }

            var candidateLat = ul.latitude
            var candidateLng = ul.longitude
            var candidateTs = ul.getLongTimestamp()
            if (candidateLat == 0.0 && candidateLng == 0.0) {
                if (isMe) {
                    val savedLat = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLatitude(context)
                    val savedLng = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLongitude(context)
                    if (savedLat != 0.0 || savedLng != 0.0) {
                        candidateLat = savedLat
                        candidateLng = savedLng
                    } else {
                        val hist = db.getLatestHistoricalLocation(deviceId) ?: db.getLatestHistoricalLocation(selfAgentId)
                        if (hist != null) {
                            candidateLat = (hist["lat"] as? Double) ?: 0.0
                            candidateLng = (hist["lng"] as? Double) ?: 0.0
                        }
                    }
                } else {
                    val cleanRaw = rawDeviceId.replace("HW_", "").trim()
                    val hist = db.getLatestHistoricalLocation(rawDeviceId) 
                        ?: db.getLatestHistoricalLocation(cleanRaw)
                        ?: db.getLatestHistoricalLocation("HW_$cleanRaw")
                        ?: db.getLatestHistoricalLocation(deviceId)
                    if (hist != null) {
                        candidateLat = (hist["lat"] as? Double) ?: 0.0
                        candidateLng = (hist["lng"] as? Double) ?: 0.0
                        if (candidateTs <= 0L) {
                            candidateTs = (hist["timestamp"] as? Long) ?: candidateTs
                        }
                    }
                }
            }
            if (candidateLat == 0.0 && candidateLng == 0.0) continue

            if (isMe) {
                if (selfIncluded) continue // Reject duplicate Self node!
                selfIncluded = true
            } else {
                if (seenDeviceIds.contains(deviceId)) continue // Reject duplicate Peer node!
                seenDeviceIds.add(deviceId)
            }

            // 🚀 Spatial Viewport Culling: Exclude distant off-screen nodes (>16km buffer) when managing dense networks
            val visibleBounds = try { mapCore.projection?.visibleRegion?.latLngBounds } catch (e: Exception) { null }
            val isFarOffScreen = if (visibleBounds != null && sortedLocations.size > 20 && !isMe && !ul.isSosActive) {
                val paddedSouth = visibleBounds.southwest.latitude - 0.15
                val paddedNorth = visibleBounds.northeast.latitude + 0.15
                val paddedWest = visibleBounds.southwest.longitude - 0.15
                val paddedEast = visibleBounds.northeast.longitude + 0.15
                candidateLat < paddedSouth || candidateLat > paddedNorth || candidateLng < paddedWest || candidateLng > paddedEast
            } else {
                false
            }
            if (isFarOffScreen) continue

            // 🛰️ SOP-5 Spatial Separation Gate: If node is currently docked in Left Floating Rail, suppress map marker unless focused
            val isSpatialSeparation = com.jdroidx.jfindme.utils.RegistryManager.getBoolean(context, "pref_spatial_topology_separation", true)
            val isSuppressedByFloatingRail = !isMe && !ul.isSosActive && isSpatialSeparation && suppressDeviceIds.isNotEmpty() &&
                (suppressDeviceIds.contains(deviceId) || suppressDeviceIds.contains(rawDeviceId)) &&
                (focusedDeviceId == null || (!focusedDeviceId.equals(deviceId, ignoreCase = true) && !focusedDeviceId.equals(rawDeviceId, ignoreCase = true)))
            if (isSuppressedByFloatingRail) continue

            allowedUUIDs.add(deviceId)
            if (candidates.size >= 100) break // Stress limit: 100 concurrent nodes

            // 🛣️ Filter GPS coordinates through 2D Kalman Filter & calculate road-aligned heading azimuth
            val smoothed = RoadSmoothingEngine.processLocation(
                deviceId = deviceId,
                rawLat = candidateLat,
                rawLng = candidateLng,
                accuracyMeters = 10f,
                rawSpeedMps = ul.speed,
                rawBearing = ul.bearing,
                timestamp = ul.getLongTimestamp(),
                context = context
            )

            val rawLatLng = smoothed.smoothedLatLng

            // 🚀 Human-Readable Name Resolution: Never show raw ID numbers!
            val isGenericCloudName = ul.userName.isBlank() || 
                                     ul.userName.equals("null", ignoreCase = true) || 
                                     ul.userName.startsWith("Agent_", ignoreCase = true) ||
                                     ul.userName.equals("Active Tracker", ignoreCase = true) ||
                                     ul.userName.equals("Target Node", ignoreCase = true) ||
                                     ul.userName.equals("Target", ignoreCase = true) ||
                                     ul.userName.equals("User Identity", ignoreCase = true)

            val cachedNameEntry = ssotNameMemCache[deviceId]
            val ssotName = if (cachedNameEntry != null && (now - cachedNameEntry.second < 10000L)) {
                cachedNameEntry.first
            } else {
                val fetched = db.getDeviceCentricName(deviceId)
                ssotNameMemCache[deviceId] = Pair(fetched, now)
                fetched
            }
            val hasValidSsotName = ssotName.isNotBlank() && 
                                   !ssotName.startsWith("Agent_", true) && 
                                   !ssotName.equals("Target Node", true) &&
                                   !ssotName.equals("Active Tracker", true)

            // [Variables] | [Constants] | [Dependencies] | [Integration Points]
            // Roster Match Resolution: Scoped at device-level for name resolution and ACL permission evaluation
            val rosterMatch = cachedOfflineRoster.find { 
                (it["uid_1"]?.toString() == deviceId) || (it["uid"]?.toString() == deviceId) || 
                (it["uid_2"]?.toString() == deviceId) || (it["connected_id"]?.toString() == deviceId)
            }

            val cleanName = if (isMe) {
                com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, deviceId, fallbackName = ul.userName, allowPronoun = true)
            } else if (hasValidSsotName) {
                ssotName
            } else if (!isGenericCloudName) {
                ul.userName.trim()
            } else {
                val rName = rosterMatch?.get("fullName")?.toString() ?: rosterMatch?.get("display_name")?.toString()
                if (!rName.isNullOrBlank() && !rName.startsWith("Agent_", true) && !rName.equals("Target Node", true) && !rName.equals("Active Tracker", true)) {
                    rName.trim()
                } else {
                    val dossier = db.getLocalDossier(deviceId)
                    val dossierName = (dossier["fullName"] ?: dossier["name"] ?: dossier["id_full_name"] ?: dossier["full_name"] ?: dossier["owner_name"])?.toString()
                    if (!dossierName.isNullOrBlank() && !dossierName.startsWith("Agent_", ignoreCase = true) && !dossierName.equals("Target Node", true) && !dossierName.equals("Active Tracker", true)) {
                        dossierName.trim()
                    } else {
                        val role = rosterMatch?.get("role_type")?.toString()
                        if (!role.isNullOrBlank() && !role.equals("None", ignoreCase = true) && !role.equals("Member", ignoreCase = true) && !role.equals("Active Tracker", ignoreCase = true)) {
                            role.trim()
                        } else {
                            "Target Node"
                        }
                    }
                }
            }

            // [Variables] | [Constants] | [Dependencies] | [Integration Points]
            // Enterprise ACL Gate: Verify Live Tracking permission (0x01). SOS emergencies override privacy locks.
            val permMaskStr = rosterMatch?.get("permissions_mask")?.toString() ?: "0xFF"
            val permMask = try {
                if (permMaskStr.startsWith("0x", ignoreCase = true)) {
                    permMaskStr.substring(2).toInt(16)
                } else {
                    permMaskStr.toInt()
                }
            } catch (e: Exception) { 0xFF }

            // [Variables] primeTarget, primeName, cleanDevId, isPrime | [Constants] None | [Dependencies] RegistryManager, DeviceIdentityHelper | [Integration Points] MultiMarkerEngine ACL Bypass
            val primeTarget = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context))
            val primeName = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetName(context)
            val cleanDevId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
            val isPrime = (cleanDevId.equals(primeTarget, true) ||
                          (primeName.isNotBlank() && cleanName.contains(primeName, true)))
            val isLiveTrackingAllowed = isPrime || permMaskStr.isBlank() || permMaskStr == "0xFF" || permMaskStr == "255" || (permMask and 0x01) != 0
            if (!isMe && !ul.isSosActive && !isLiveTrackingAllowed) {
                // Tracking is explicitly paused via Person Details ACL for this node
                continue
            }

            val modelIcon = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveAvatarId(context, deviceId, ul.avatar_id)

            candidates.add(
                SpatialCandidate(
                    deviceId = deviceId,
                    rawLatLng = rawLatLng,
                    name = cleanName,
                    avatarId = modelIcon,
                    speedMps = smoothed.smoothedSpeedMps,
                    bearing = smoothed.filteredHeading,
                    batteryLevel = ul.batteryLevel,
                    isSos = ul.isSosActive,
                    timestamp = candidateTs
                )
            )
        }

        // 2. Perform Screen-Space Collision Detection & 50dp Spiderfication Dispersion
        resolveCollisionsAndDisperse(context, mapCore, candidates)

        // 3. Render or smoothly animate markers to their dispersed coordinates
        for (candidate in candidates) {
            updateOrRenderMarker(
                context = context,
                candidate = candidate
            )
        }

        // 4. Render Apple Find My Style Spiderweb Anchor Lines (Only when explicitly toggled ON)
        renderSpiderwebAnchors(context, mapCore, candidates)

        // 5. Ghost Mode / Clean up removed devices & purge duplicate legacy self markers
        cleanupDisconnectedDevices(context, allowedUUIDs)
    }

    /**
     * 🛡️ Anti-Collision Screen Projection Algorithm (50dp Center-to-Center Spacing)
     */
    private fun resolveCollisionsAndDisperse(context: Context, mapCore: GoogleMap, candidates: MutableList<SpatialCandidate>) {
        if (candidates.isEmpty()) return

        val projection = try {
            mapCore.projection
        } catch (e: Exception) {
            null
        }

        val density = context.resources.displayMetrics.density
        // 🚀 Target: Configurable Center-to-Center Collision Trigger (50dp - 90dp Standard from Dynamic Settings SSOT)
        val targetSpacingDp = com.jdroidx.jfindme.utils.RegistryManager.getClusterSpacingDp(context)
        val collisionThresholdPx = targetSpacingDp.toFloat() * density * 1.30f

        // [Variables] projection, density, targetSpacingDp, collisionThresholdPx, displayMetrics, screenW, screenH, validPt, pt | [Constants] MIN_SPACING_DP, MAX_SPACING_DP | [Dependencies] GoogleMap, Point, Context | [Integration Points] MapActivity, MultiMarkerEngine
        val displayMetrics = context.resources.displayMetrics
        val screenW = displayMetrics.widthPixels
        val screenH = displayMetrics.heightPixels

        for (c in candidates) {
            var validPt: Point? = null
            if (projection != null) {
                try {
                    val pt = projection.toScreenLocation(c.rawLatLng)
                    if (!(pt.x == 0 && pt.y == 0) && pt.x > -1000 && pt.x < screenW + 1000 && pt.y > -1000 && pt.y < screenH + 1000) {
                        validPt = pt
                    }
                } catch (ignored: Exception) {}
            }
            c.screenPoint = validPt ?: Point(Int.MIN_VALUE, Int.MIN_VALUE)
        }

        // 🛡️ Transitive Connected Component Clustering (BFS - guarantees 3-node Triangle and 4-node Square)
        val clusters = mutableListOf<MutableList<SpatialCandidate>>()
        val visited = mutableSetOf<String>()

        for (i in candidates.indices) {
            val root = candidates[i]
            if (visited.contains(root.deviceId)) continue

            val currentCluster = mutableListOf<SpatialCandidate>()
            val queue = java.util.ArrayDeque<SpatialCandidate>()
            queue.add(root)
            visited.add(root.deviceId)

            while (!queue.isEmpty()) {
                val curr = queue.poll() ?: break
                currentCluster.add(curr)

                for (neighbor in candidates) {
                    if (visited.contains(neighbor.deviceId)) continue

                    val isColliding = if (curr.screenPoint.x != Int.MIN_VALUE && neighbor.screenPoint.x != Int.MIN_VALUE) {
                        val dx = (curr.screenPoint.x - neighbor.screenPoint.x).toDouble()
                        val dy = (curr.screenPoint.y - neighbor.screenPoint.y).toDouble()
                        val distPx = sqrt(dx * dx + dy * dy)
                        distPx < collisionThresholdPx
                    } else {
                        com.jdroidx.jfindme.utils.SpatialMathUtil.isWithinDistance(
                            curr.rawLatLng.latitude, curr.rawLatLng.longitude,
                            neighbor.rawLatLng.latitude, neighbor.rawLatLng.longitude,
                            50.0f
                        )
                    }

                    if (isColliding) {
                        visited.add(neighbor.deviceId)
                        queue.add(neighbor)
                    }
                }
            }
            clusters.add(currentCluster)
        }

        // Apply radial equidistant dispersion: Center-to-Center distance = exactly configured targetSpacingDp
        for (cluster in clusters) {
            val count = cluster.size
            if (count == 1) {
                cluster[0].dispersedLatLng = cluster[0].rawLatLng
                cluster[0].centroidLatLng = cluster[0].rawLatLng
                cluster[0].stackIndex = 0
                cluster[0].stackTotal = 1
                continue
            }

            val hasValidScreenCluster = cluster.all { it.screenPoint.x != Int.MIN_VALUE }
            val centroidX = if (hasValidScreenCluster) cluster.map { it.screenPoint.x }.average() else 0.0
            val centroidY = if (hasValidScreenCluster) cluster.map { it.screenPoint.y }.average() else 0.0
            val avgLat = cluster.map { it.rawLatLng.latitude }.average()
            val avgLng = cluster.map { it.rawLatLng.longitude }.average()
            val trueCentroid = LatLng(avgLat, avgLng)

            val dispersionRadiusPx = (calculateDispersionRadius(targetSpacingDp, count) * density).toFloat()

            val baseAngle = when (count) {
                2 -> -Math.toRadians(15.0) // 15° diagonal tilt: right-side node 15° UP, left-side node 15° DOWN
                3 -> -PI / 2.0 // Equilateral Triangle with top apex (Δ)
                4 -> -PI / 2.0 // 💎 Diamond Formation (Rhombus: Top 12 o'clock, Right 3 o'clock, Bottom 6 o'clock, Left 9 o'clock) (◇)
                else -> -PI / 2.0 // Regular N-gon starting at 12 o'clock converging into Circle
            }

            // Deterministic ordering so 2-device left/right tilt never flips between renders
            cluster.sortBy { it.deviceId }

            for (idx in cluster.indices) {
                val node = cluster[idx]
                node.stackIndex = idx
                node.stackTotal = count
                node.centroidLatLng = trueCentroid

                val angle = baseAngle + (2.0 * PI * idx / count)

                if (hasValidScreenCluster && projection != null && centroidX > 0 && centroidX < screenW && centroidY > 0 && centroidY < screenH) {
                    val rawOffsetX = (centroidX + dispersionRadiusPx * cos(angle)).toInt()
                    val rawOffsetY = (centroidY + dispersionRadiusPx * sin(angle)).toInt()
                    val marginInsetPx = (28f * density).toInt()
                    val clampedX = rawOffsetX.coerceIn(marginInsetPx, screenW - marginInsetPx)
                    val clampedY = rawOffsetY.coerceIn(marginInsetPx, screenH - marginInsetPx)
                    try {
                        val dispersedLatLng = projection.fromScreenLocation(Point(clampedX, clampedY))
                        node.dispersedLatLng = dispersedLatLng ?: applyGeoOffsetFallback(trueCentroid, angle, dispersionRadiusPx, density)
                    } catch (e: Exception) {
                        node.dispersedLatLng = applyGeoOffsetFallback(trueCentroid, angle, dispersionRadiusPx, density)
                    }
                } else {
                    node.dispersedLatLng = applyGeoOffsetFallback(trueCentroid, angle, dispersionRadiusPx, density)
                }
            }
        }
    }

    private fun applyGeoOffsetFallback(center: LatLng, angle: Double, radiusPx: Float, density: Float): LatLng {
        val meters = radiusPx / density * 0.7
        // Screen-space angles have -Y as UP (North), so negate sin(angle) for latitude
        val deltaLat = (meters / 111111.0) * (-sin(angle))
        val deltaLng = (meters / (111111.0 * cos(Math.toRadians(center.latitude)))) * cos(angle)
        return LatLng(center.latitude + deltaLat, center.longitude + deltaLng)
    }

    private var lastSpiderSignature: String = ""
    private val SPIDER_LINK_PATTERN = listOf(Dash(16f), Gap(10f))
    private val CLUSTER_RADIAL_PATTERN = listOf(Dash(8f), Gap(6f))
    private val CLUSTER_PERIMETER_PATTERN = listOf(Dash(14f), Gap(8f))

    /**
     * 🕸️ Geometric Polygon & Spiderweb Anchor Lines:
     * - 2 Devices: Straight Line
     * - 3 Devices: Equilateral Triangle
     * - 4 Devices: Square
     * - 5 Devices: Pentagon
     * - 6 Devices: Hexagon
     * - 8+ Devices: Regular Octagon -> Circle
     */
    // [Variables] activeSpiderLines, activeCentroidMarkers, prefs, showSpiderLines, hostCandidate, hostPos, clustersByCentroid, spiderLine, sortedNodes, polyPoints, geomPoly, linePoly, centerMarker | [Constants] DEFAULT_SPIDERWEB_ENABLED = true | [Dependencies] GoogleMap, SpatialCandidate, LatLng, PolylineOptions, Dash, Gap, MarkerOptions, BitmapDescriptorFactory, AvatarCalloutGenerator, RegistryManager | [Integration Points] processViewModelLocations, MapActivity Situational Awareness Spiderweb
    private fun renderSpiderwebAnchors(context: Context, map: GoogleMap, candidates: List<SpatialCandidate>) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val showSpiderLines = prefs.getBoolean("show_cluster_spiderweb", true) // 🚀 SSOT Default: ON (Host Situational Awareness Spiderweb)
        if (!showSpiderLines) {
            if (activeSpiderLines.isNotEmpty() || activeCentroidMarkers.isNotEmpty()) {
                for (line in activeSpiderLines) { try { line.remove() } catch (ignored: Exception) {} }
                activeSpiderLines.clear()
                for (marker in activeCentroidMarkers) { try { marker.remove() } catch (ignored: Exception) {} }
                activeCentroidMarkers.clear()
                lastSpiderSignature = ""
            }
            return
        }

        val sigBuilder = StringBuilder(candidates.size * 32)
        for (c in candidates) {
            sigBuilder.append(c.deviceId).append(':')
                .append(Math.round(c.dispersedLatLng.latitude * 1e6)).append(',')
                .append(Math.round(c.dispersedLatLng.longitude * 1e6)).append(':')
                .append(c.stackTotal).append('|')
        }
        val currentSig = sigBuilder.toString()
        if (currentSig == lastSpiderSignature && activeSpiderLines.isNotEmpty()) {
            return
        }
        lastSpiderSignature = currentSig

        // Clear previous spider lines and centroids only when geometry actually changed
        for (line in activeSpiderLines) {
            try { line.remove() } catch (ignored: Exception) {}
        }
        activeSpiderLines.clear()

        for (marker in activeCentroidMarkers) {
            try { marker.remove() } catch (ignored: Exception) {}
        }
        activeCentroidMarkers.clear()

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val selfAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val selfCanon = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(selfAgentId)

        // 1. Identify Host anchor candidate (The user holding this device)
        val hostCandidate = candidates.find { c ->
            c.deviceId == myUid || c.deviceId == selfAgentId || c.deviceId == selfCanon || 
            c.deviceId == "SELF_USER" || c.name.equals("You", ignoreCase = true) ||
            com.jdroidx.jfindme.utils.DevicePresentationResolver.isSelfDevice(context, c.deviceId)
        }

        val hostPos: LatLng? = if (hostCandidate != null && (Math.abs(hostCandidate.dispersedLatLng.latitude) > 0.001 || Math.abs(hostCandidate.dispersedLatLng.longitude) > 0.001)) {
            hostCandidate.dispersedLatLng
        } else {
            val savedLat = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLatitude(context)
            val savedLng = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLongitude(context)
            if (Math.abs(savedLat) > 0.001 || Math.abs(savedLng) > 0.001) {
                LatLng(savedLat, savedLng)
            } else {
                null
            }
        }

        // 2. 🕸️ Anchor Spiderweb directly to Host's actual location: Radiate vectors to connected peer nodes within visible/tactical range
        if (hostPos != null) {
            val visibleBounds = try { map.projection?.visibleRegion?.latLngBounds } catch (e: Exception) { null }
            for (peer in candidates) {
                if (peer == hostCandidate) continue
                if (peer.deviceId == myUid || peer.deviceId == selfAgentId || peer.deviceId == "SELF_USER" || peer.name.equals("You", ignoreCase = true)) continue
                if (Math.abs(peer.dispersedLatLng.latitude) < 0.001 && Math.abs(peer.dispersedLatLng.longitude) < 0.001) continue

                // 🛰️ Viewport Culling & Tactical Range Gate: Prevent drawing infinite polylines across the continent
                if (visibleBounds != null) {
                    val pLat = peer.dispersedLatLng.latitude
                    val pLng = peer.dispersedLatLng.longitude
                    val pad = 0.05 // ~5.5km padding
                    val isNearViewport = (pLat >= visibleBounds.southwest.latitude - pad &&
                                          pLat <= visibleBounds.northeast.latitude + pad &&
                                          pLng >= visibleBounds.southwest.longitude - pad &&
                                          pLng <= visibleBounds.northeast.longitude + pad)
                    if (!isNearViewport && !peer.isSos) continue
                }

                val roleColor = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleColor(context, peer.deviceId)
                val spiderLine = map.addPolyline(
                    PolylineOptions()
                        .add(hostPos, peer.dispersedLatLng)
                        .color(Color.argb(180, Color.red(roleColor), Color.green(roleColor), Color.blue(roleColor)))
                        .width(3.0f)
                        .geodesic(true)
                        .pattern(SPIDER_LINK_PATTERN)
                )
                activeSpiderLines.add(spiderLine)
            }
        }

        // 3. Cluster Geometric Polygon: Outline co-located dispersed groups
        val clustersByCentroid = mutableMapOf<String, MutableList<SpatialCandidate>>()
        for (c in candidates) {
            if (c.stackTotal > 1) {
                val centerKey = "${c.centroidLatLng.latitude}_${c.centroidLatLng.longitude}"
                clustersByCentroid.getOrPut(centerKey) { mutableListOf() }.add(c)
            }
        }

        for ((_, cluster) in clustersByCentroid) {
            if (cluster.isEmpty()) continue
            val trueCentroid = cluster[0].centroidLatLng

            // Draw glowing anchor dot at true cluster centroid
            val centerMarker = map.addMarker(
                MarkerOptions()
                    .position(trueCentroid)
                    .anchor(0.5f, 0.5f)
                    .flat(true)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                    .alpha(0.6f)
            )
            if (centerMarker != null) activeCentroidMarkers.add(centerMarker)

            // Draw radial dashed anchor lines to centroid
            for (node in cluster) {
                val spiderLine = map.addPolyline(
                    PolylineOptions()
                        .add(node.dispersedLatLng, trueCentroid)
                        .color(Color.argb(140, 0, 229, 255))
                        .width(2.0f)
                        .geodesic(true)
                        .pattern(CLUSTER_RADIAL_PATTERN)
                )
                activeSpiderLines.add(spiderLine)
            }

            // Draw Geometric Perimeter Outline (Line for 2, Triangle for 3, Square for 4, Polygon -> Circle)
            val sortedNodes = cluster.sortedBy { it.stackIndex }
            if (sortedNodes.size == 2) {
                val linePoly = map.addPolyline(
                    PolylineOptions()
                        .add(sortedNodes[0].dispersedLatLng, sortedNodes[1].dispersedLatLng)
                        .color(Color.argb(200, 0, 230, 118))
                        .width(2.5f)
                        .geodesic(true)
                        .pattern(CLUSTER_PERIMETER_PATTERN)
                )
                activeSpiderLines.add(linePoly)
            } else if (sortedNodes.size >= 3) {
                val polyPoints = mutableListOf<LatLng>()
                for (n in sortedNodes) polyPoints.add(n.dispersedLatLng)
                polyPoints.add(sortedNodes[0].dispersedLatLng) // Close loop

                val geomPoly = map.addPolyline(
                    PolylineOptions()
                        .addAll(polyPoints)
                        .color(Color.argb(200, 0, 230, 118))
                        .width(2.5f)
                        .geodesic(true)
                        .pattern(CLUSTER_PERIMETER_PATTERN)
                )
                activeSpiderLines.add(geomPoly)
            }
        }
    }

    private fun normalizeRoleBucket(rawTitle: String?): String {
        if (rawTitle.isNullOrBlank()) return "MEMBER"
        val up = rawTitle.uppercase()
        return when {
            up.contains("SPOUSE") || up.contains("PARTNER") || up.contains("WIFE") || up.contains("HUSBAND") -> "SPOUSE"
            up.contains("MOTHER") || up.contains("FATHER") || up.contains("GUARDIAN") || up.contains("PARENT") || up.contains("ADMIN") || up.contains("COMMANDER") || up.contains("HOST") -> "GUARDIAN"
            up.contains("FRIEND") || up.contains("PEER") || up.contains("COLLEAGUE") -> "FRIEND"
            up.contains("CHILD") || up.contains("SON") || up.contains("DAUGHTER") || up.contains("DEPENDENT") || up.contains("KID") || up.contains("WARD") -> "CHILD"
            up.contains("FAMILY") || up.contains("BROTHER") || up.contains("SISTER") || up.contains("RELATIVE") || up.contains("SIBLING") -> "FAMILY"
            else -> "MEMBER"
        }
    }

    private fun schedulePass2IconUpgrade(context: Context, candidate: SpatialCandidate, isSelf: Boolean, roleStr: String, showName: Boolean, expectedMeta: String) {
        val deviceId = candidate.deviceId
        val startEpoch = currentEpochFor(deviceId)
        val taskKey = "$deviceId|$expectedMeta|$startEpoch"
        if (!pendingPrewarmKeys.add(taskKey)) return

        val appCtx = context.applicationContext
        calloutPrewarmExecutor.execute {
            try {
                if (currentEpochFor(deviceId) != startEpoch) return@execute
                val targetSize = 96
                val originalBitmap = if (isSelf) {
                    AvatarLoader.getCurrentUserAvatarBitmap(appCtx, targetSize)
                } else {
                    AvatarLoader.getRemoteAvatarBitmap(appCtx, deviceId, candidate.avatarId, targetSize)
                }
                if (currentEpochFor(deviceId) != startEpoch) return@execute

                val calloutBmp = AvatarCalloutGenerator.generateRawBitmap(
                    context = appCtx,
                    name = candidate.name,
                    avatarBmp = originalBitmap,
                    showName = showName,
                    isSelf = isSelf,
                    stackCount = if (candidate.stackTotal > 1) candidate.stackTotal else 0,
                    roleStr = roleStr,
                    speedMps = candidate.speedMps,
                    bearing = candidate.bearing,
                    batteryLevel = candidate.batteryLevel,
                    isSos = candidate.isSos,
                    timestamp = candidate.timestamp
                )
                if (currentEpochFor(deviceId) != startEpoch) return@execute
                prewarmedCalloutBitmaps[deviceId] = Triple(expectedMeta, startEpoch, calloutBmp)

                // Coalesce UI thread marker upgrade atomically without losing concurrent worker bitmaps
                synchronized(prewarmLock) {
                    if (prewarmNotifyRunnable == null) {
                        val notifier = Runnable {
                            synchronized(prewarmLock) {
                                prewarmNotifyRunnable = null
                            }
                            if (activeGridMap?.get() == null || prewarmedCalloutBitmaps.isEmpty()) return@Runnable
                            val readyKeys = prewarmedCalloutBitmaps.keys.toList()
                            for (devId in readyKeys) {
                                val triple = prewarmedCalloutBitmaps.remove(devId) ?: continue
                                val marker = activeDeviceMarkerMap[devId] ?: continue
                                val (meta, bmpEpoch, bmp) = triple
                                if (bmp.isRecycled || currentEpochFor(devId) != bmpEpoch) continue
                                try {
                                    val desc = BitmapDescriptorFactory.fromBitmap(bmp)
                                    iconCache[devId] = desc
                                    lastRenderedMeta[devId] = meta
                                    marker.setIcon(desc)
                                } catch (ignored: Exception) {}
                            }
                        }
                        prewarmNotifyRunnable = notifier
                        mainHandler.postDelayed(notifier, 35L)
                    }
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Async Pass-2 callout warm note for $deviceId: ${e.message}")
            } finally {
                pendingPrewarmKeys.remove(taskKey)
            }
        }
    }

    private fun getInstantPlaceholderDescriptor(
        context: Context,
        name: String,
        roleStr: String,
        isSelf: Boolean,
        isSos: Boolean,
        ragStatusName: String
    ): BitmapDescriptor {
        val pKey = "PH|${name}|${roleStr}|${isSelf}|${isSos}|${ragStatusName}"
        placeholderCache.get(pKey)?.let { return it }
        val bmp = AvatarCalloutGenerator.generateRawBitmap(
            context = context,
            name = name,
            avatarBmp = null,
            showName = true,
            isSelf = isSelf,
            stackCount = 0,
            roleStr = roleStr,
            speedMps = 0f,
            bearing = 0f,
            batteryLevel = -1,
            isSos = isSos,
            timestamp = if (ragStatusName == "GREEN") System.currentTimeMillis() else 0L
        )
        val desc = BitmapDescriptorFactory.fromBitmap(bmp)
        placeholderCache.put(pKey, desc)
        return desc
    }

    private fun updateOrRenderMarker(
        context: Context,
        candidate: SpatialCandidate
    ) {
        val map = activeGridMap?.get() ?: return
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val selfAgentId = prefs.getString("agent_id", "") ?: ""
        val deviceId = candidate.deviceId
        val isSelf = (deviceId == myUid || deviceId == selfAgentId || deviceId == "SELF_USER")
        val showName = true // Always show user names prominently on the map
        latestCandidatesById[deviceId] = candidate

        var calculatedRole = userRoleCache[deviceId]
        if (calculatedRole == null) {
            val myDevId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val ssotRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(context, deviceId, null, myDevId)
            var matchedTitle: String? = ssotRole.takeIf {
                it.isNotBlank() && !it.equals("None", ignoreCase = true) && !it.equals("Member", ignoreCase = true)
            }

            // 1. Check direct nullable DatabaseHelper role if still generic "Member"
            if (matchedTitle == null) {
                val localDb = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
                val directRole = localDb.getRoleForDevice(deviceId)
                if (!directRole.isNullOrBlank() && !directRole.equals("None", ignoreCase = true) && !directRole.equals("Member", ignoreCase = true)) {
                    matchedTitle = directRole
                }
            }

            // 2. Check RAM-cached offline roster across all UID permutations (Zero extra SQLite scan)
            if (matchedTitle == null) {
                for (node in memCachedOfflineRoster) {
                    if (node["uid_1"]?.toString() == deviceId ||
                        node["uid"]?.toString() == deviceId ||
                        node["uid_2"]?.toString() == deviceId ||
                        node["connected_id"]?.toString() == deviceId) {
                        val rType = node["role_type"]?.toString()
                        if (!rType.isNullOrBlank() && !rType.equals("None", ignoreCase = true) && !rType.equals("Member", ignoreCase = true)) {
                            matchedTitle = rType
                            break
                        }
                    }
                }
            }

            calculatedRole = normalizeRoleBucket(matchedTitle)
            userRoleCache[deviceId] = calculatedRole
        }

        val ragEval = if (isSelf) {
            com.jdroidx.jfindme.utils.DeviceRagEngine.evaluate(context, System.currentTimeMillis(), candidate.batteryLevel, candidate.isSos)
        } else {
            com.jdroidx.jfindme.utils.DeviceRagEngine.evaluate(context, candidate.timestamp, candidate.batteryLevel, candidate.isSos)
        }
        val hideAzimuth = prefs.getBoolean("filter_hide_azimuth", true)
        val showChevronPref = prefs.getBoolean("show_heading_chevron", false)
        val showChevron = !hideAzimuth && showChevronPref && candidate.speedMps > 1.2f

        val speedKmh = (candidate.speedMps * 3.6f).toInt()
        val batBucket = if (candidate.batteryLevel >= 0) (candidate.batteryLevel / 20) * 20 else -1
        val spdBucket = if (speedKmh >= 20) (speedKmh / 15) * 15 else (if (speedKmh >= 5) 10 else 0)
        val brgBucket = if (showChevron) ((candidate.bearing / 45f).toInt() * 45) else 0
        val currentMeta = "${candidate.name}|${candidate.avatarId}|${candidate.stackTotal}|$calculatedRole|$showName|${candidate.isSos}|$batBucket|$spdBucket|$brgBucket|${ragEval.status.name}|$showChevron"
        var customIconConfig = iconCache[deviceId]
        var iconChanged = false

        if (customIconConfig == null || lastRenderedMeta[deviceId] != currentMeta) {
            val targetSize = 96
            val expectedEpoch = currentEpochFor(deviceId)
            // Tier 1: Check pre-warmed off-thread Bitmap first (must match current epoch & meta)
            val prewarmed = prewarmedCalloutBitmaps.remove(deviceId)
            if (prewarmed != null && prewarmed.first == currentMeta && prewarmed.second == expectedEpoch && !prewarmed.third.isRecycled) {
                customIconConfig = BitmapDescriptorFactory.fromBitmap(prewarmed.third)
                iconCache[deviceId] = customIconConfig
                lastRenderedMeta[deviceId] = currentMeta
                iconChanged = true
            } else {
                // Tier 2: Check O(1) RAM cache (Zero disk I/O / Zero decode on UI thread)
                val ramAvatar = AvatarLoader.getCachedAvatarBitmapIfPresent(context, isSelf, deviceId, candidate.avatarId, targetSize)
                if (ramAvatar != null) {
                    customIconConfig = AvatarCalloutGenerator.generate(
                        context = context,
                        name = candidate.name,
                        avatarBmp = ramAvatar,
                        showName = showName,
                        isSelf = isSelf,
                        stackCount = if (candidate.stackTotal > 1) candidate.stackTotal else 0,
                        roleStr = calculatedRole,
                        speedMps = candidate.speedMps,
                        bearing = candidate.bearing,
                        batteryLevel = candidate.batteryLevel,
                        isSos = candidate.isSos,
                        timestamp = candidate.timestamp,
                        deviceId = deviceId
                    )
                    iconCache[deviceId] = customIconConfig
                    lastRenderedMeta[deviceId] = currentMeta
                    iconChanged = true
                } else {
                    // Tier 3 (Pokémon GO Pass 1): Render instant role placeholder (<0.5ms) & decode HD icon off-thread!
                    val placeholderDesc = getInstantPlaceholderDescriptor(
                        context, candidate.name, calculatedRole, isSelf, candidate.isSos, ragEval.status.name
                    )
                    if (customIconConfig == null) {
                        customIconConfig = placeholderDesc
                        iconChanged = true
                    }
                    schedulePass2IconUpgrade(context, candidate, isSelf, calculatedRole, showName, currentMeta)
                }
            }
        }

        val nowMs = System.currentTimeMillis()
        val unlinkEntry = pendingUnlinkMemCache[deviceId]
        val isPendingUnlink = if (unlinkEntry != null && (nowMs - unlinkEntry.second < 10000L)) {
            unlinkEntry.first
        } else {
            val pending = try {
                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).isDevicePendingUnlink(deviceId)
            } catch (e: Exception) { false }
            pendingUnlinkMemCache[deviceId] = Pair(pending, nowMs)
            pending
        }

        val isStale = candidate.timestamp > 0L && 
            (System.currentTimeMillis() - candidate.timestamp > 6 * 3600 * 1000L) && 
            !candidate.isSos
        val targetAlpha = when {
            isPendingUnlink -> 0.55f
            isStale -> 0.65f
            else -> 1.0f
        }
        val markerTitle = if (isPendingUnlink) "${candidate.name} [PENDING UNLINK]" else candidate.name

        if (activeDeviceMarkerMap.containsKey(deviceId)) {
            val targetMarker = activeDeviceMarkerMap[deviceId]!!
            if (targetMarker.tag != deviceId) targetMarker.tag = deviceId
            if (targetMarker.title != markerTitle) targetMarker.title = markerTitle
            if (abs(targetMarker.alpha - targetAlpha) > 0.01f) targetMarker.alpha = targetAlpha
            if (iconChanged) {
                targetMarker.setIcon(customIconConfig)
            }
            animateMarkerToLocation(deviceId, targetMarker, targetMarker.position, candidate.dispersedLatLng)
        } else {
            val newMarker = map.addMarker(
                MarkerOptions()
                    .position(candidate.dispersedLatLng)
                    .title(markerTitle)
                    .icon(customIconConfig)
                    .anchor(0.5f, 0.5f)
                    .alpha(targetAlpha)
                    .flat(false)
            )

            if (newMarker != null) {
                newMarker.tag = deviceId
                activeDeviceMarkerMap[deviceId] = newMarker
            }
        }
    }

    private fun animateMarkerToLocation(deviceId: String, marker: Marker, startPosition: LatLng, endPosition: LatLng) {
        val dx = abs(startPosition.latitude - endPosition.latitude)
        val dy = abs(startPosition.longitude - endPosition.longitude)
        if (dx < 0.000001 && dy < 0.000001) return

        activeAnimators.remove(deviceId)?.cancel()
        val valueAnimator = ValueAnimator.ofFloat(0f, 1f)
        valueAnimator.duration = 600
        valueAnimator.interpolator = LinearInterpolator()

        valueAnimator.addUpdateListener { animation ->
            val v = animation.animatedFraction
            val lngInt = v * endPosition.longitude + (1 - v) * startPosition.longitude
            val latInt = v * endPosition.latitude + (1 - v) * startPosition.latitude
            marker.position = LatLng(latInt, lngInt)
        }
        activeAnimators[deviceId] = valueAnimator
        valueAnimator.start()
    }

    private fun cleanupDisconnectedDevices(context: Context, allowedUUIDs: List<String>) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val ghostModePersistent = prefs.getBoolean("pref_ghost_mode_persistent", false)
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val selfAgentId = prefs.getString("agent_id", "") ?: ""

        val iterator = activeDeviceMarkerMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val deviceId = entry.key
            val marker = entry.value

            val isSelfMarker = (deviceId == myUid || deviceId == selfAgentId || deviceId == "SELF_USER")

            if (!allowedUUIDs.contains(deviceId)) {
                if (isSelfMarker || !ghostModePersistent) {
                    activeAnimators.remove(deviceId)?.cancel()
                    try { marker.remove() } catch (ignored: Exception) {}
                    iterator.remove()
                    iconCache.remove(deviceId)
                    lastRenderedMeta.remove(deviceId)
                    RoadSmoothingEngine.resetDevice(deviceId)
                } else {
                    marker.alpha = 0.5f
                    val currentTitle = marker.title ?: "Friend"
                    if (!currentTitle.contains(" [OFFLINE]")) {
                        marker.title = "$currentTitle [OFFLINE]"
                        marker.showInfoWindow()
                    }
                }
            } else {
                val currentTitle = marker.title ?: "Friend"
                if (currentTitle.contains(" [OFFLINE]")) {
                    marker.title = currentTitle.replace(" [OFFLINE]", "")
                }
            }
        }
    }

    fun resetEngineState() {
        SystemLogger.w(TAG, "Map Instance Shift Detected. Liquidating Stale Marker Collections.")
        for (anim in activeAnimators.values) anim.cancel()
        activeAnimators.clear()
        activeDeviceMarkerMap.clear()
        for (line in activeSpiderLines) line.remove()
        activeSpiderLines.clear()
        for (m in activeCentroidMarkers) m.remove()
        activeCentroidMarkers.clear()
        lastSpiderSignature = ""
        invalidateAllIconsOnly()
        userRoleCache.clear()
        ssotNameMemCache.clear()
        pendingUnlinkMemCache.clear()
        deletedDevicesMemCache.clear()
        latestCandidatesById.clear()
        lastRosterFetchEpoch = 0L
        lastScopedFetchEpoch = 0L
        RoadSmoothingEngine.clearAll()
        AvatarLoader.clearBitmapOnlyCache()
        AvatarCalloutGenerator.clearCache()
    }

    @JvmStatic
    fun invalidateRoleAndNameCaches() {
        userRoleCache.clear()
        ssotNameMemCache.clear()
        pendingUnlinkMemCache.clear()
        deletedDevicesMemCache.clear()
        lastRosterFetchEpoch = 0L
        lastScopedFetchEpoch = 0L
        invalidateAllIconsOnly()
    }

    @JvmStatic
    fun invalidateAllIconsOnly() {
        globalIconEpoch.incrementAndGet()
        iconCache.clear()
        lastRenderedMeta.clear()
        prewarmedCalloutBitmaps.clear()
        pendingPrewarmKeys.clear()
    }

    @JvmStatic
    fun invalidateSelfMarkers() {
        val selfKeys = listOf("SELF_USER", "You", FirebaseAuth.getInstance().currentUser?.uid ?: "")
            .filter { it.isNotBlank() }
        for (k in selfKeys) invalidateDevice(k)
        // Also clear any agent-id-keyed self candidate currently tracked
        for ((k, c) in latestCandidatesById) {
            if (c.name.equals("You", true) || k == "SELF_USER") {
                invalidateDevice(k)
            }
        }
    }

    @JvmStatic
    fun invalidateDevice(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
        val rawClean = clean.removePrefix("HW_")
        val keys = listOf(deviceId, clean, rawClean, "HW_$rawClean").distinct()
        for (k in keys) {
            deviceIconEpochs.getOrPut(k) { java.util.concurrent.atomic.AtomicLong(1L) }.incrementAndGet()
            iconCache.remove(k)
            lastRenderedMeta.remove(k)
            userRoleCache.remove(k)
            ssotNameMemCache.remove(k)
            pendingUnlinkMemCache.remove(k)
            deletedDevicesMemCache.remove(k)
            prewarmedCalloutBitmaps.remove(k)
        }
        pendingPrewarmKeys.removeAll { key -> keys.any { k -> key.startsWith("$k|") } }
    }

    @JvmStatic
    fun hasActiveMarkers(): Boolean = activeDeviceMarkerMap.isNotEmpty()
}
