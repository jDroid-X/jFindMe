package com.jdroidx.jfindme.engine.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.SmsManager
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.remote.OfflineSyncManager
import com.jdroidx.jfindme.data.repository.LocationRepository
import com.jdroidx.jfindme.engine.location.CellTowerSentinel
import com.jdroidx.jfindme.engine.security.PrivacyEngine
import com.jdroidx.jfindme.engine.security.SimTransportValidator
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * 🔀 TelemetryFailoverRouter (Agent 1 + Agent 2 + Agent 4 + Agent 7 Standard)
 *
 * Implements the Short-Circuit Encapsulation Waterfall (N1 -> N2 -> N3 -> N4):
 * - Level N1: Direct Primary Cloud Socket (99% Fast Path - O(1) Zero-Check Exit)
 * - Level N2: Alternate IP Handover & Diagnostic Audit (Invoked ONLY if N1 Fails)
 * - Level N3: Baseband SMS Beacon (Zero-Data Bearer for SOS / Emergency)
 * - Level N4: Encrypted SQLite FIFO Vault (Offline Buffer + Reactive Flusher)
 *
 * [Variables]
 * - isNetworkOnline: Boolean quick check for active IP capability
 * - cellData: Serving cell metadata extracted via CellTowerSentinel
 *
 * [Constants]
 * - TAG: "TelemetryFailoverRouter"
 *
 * [Dependencies]
 * - com.jdroidx.jfindme.engine.sync.TelemetryClosedLoopSentinel
 * - com.jdroidx.jfindme.engine.security.SimTransportValidator
 * - com.jdroidx.jfindme.engine.location.CellTowerSentinel
 * - com.jdroidx.jfindme.data.repository.LocationRepository
 * - com.jdroidx.jfindme.data.remote.OfflineSyncManager
 *
 * [Integration Points]
 * - SimForensicWorker.kt: Invokes dispatchLocationWithFailover() in background
 * - TrackingService.kt: Invokes dispatchLocationWithFailover() in foreground
 * - TelemetryClosedLoopSentinel: Receives server ACK and triggers trip-wire on failure
 */
object TelemetryFailoverRouter {

    private const val TAG = "TelemetryFailoverRouter"

    data class DispatchResult(
        val success: Boolean,
        val activeRoute: SimTransportValidator.FailoverRoute,
        val routeLabel: String,
        val detailMessage: String
    )

    /**
     * Dispatches location telemetry using the Cascading Encapsulation Waterfall.
     */
    @JvmStatic
    fun dispatchLocationWithFailover(context: Context, location: UserLocation): DispatchResult {
        val appContext = context.applicationContext ?: context
        val agentId = location.userId?.toString()?.takeIf { it.isNotBlank() }
            ?: DeviceIdentityHelper.getOrGenerateAgentId(appContext)
        val now = System.currentTimeMillis()

        // 🔒 ARCHITECTURAL PRIVACY & ELIGIBILITY GATE (Unified SSOT via TrackingEligibilityGuard: checks cloudSyncEnabled, Ghost FROZEN, decommission, master pause, auth)
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(appContext)
        if (!eligibility.canDispatchCloud) {
            SystemLogger.d(
                TAG,
                "PRIVACY_ACL_GATE: Telemetry broadcast suppressed at Router Gateway for $agentId " +
                    "(decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}, " +
                    "ghost=${eligibility.isGhostMode}, cloudSync=${eligibility.isCloudSyncAllowed}, auth=${eligibility.isAuthenticated})"
            )
            return DispatchResult(
                success = false,
                activeRoute = SimTransportValidator.FailoverRoute.TIER_3_SQLITE_BURST,
                routeLabel = when {
                    eligibility.isDecommissioned -> "DECOMMISSIONED_SUPPRESSED"
                    eligibility.isMasterPaused -> "MASTER_PAUSED_SUPPRESSED"
                    eligibility.isGhostMode -> "GHOST_MODE_SUPPRESSED"
                    !eligibility.isCloudSyncAllowed -> "ACL_LOCAL_ONLY_MODE"
                    else -> "AUTH_PENDING_QUEUED"
                },
                detailMessage = "Eligibility gate suppressed cloud dispatch."
            )
        }

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val isNetworkOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isNetworkValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

        // =====================================================================
        // LEVEL N1: Direct Primary Cloud Socket (99% Hot Path - Ultra Fast)
        // Attempts N1 whenever NET_CAPABILITY_INTERNET is present (2G/3G/4G/5G/WiFi)
        // so transient missing NET_CAPABILITY_VALIDATED on mobile data never stalls uploads.
        // Firebase's 5s ACK timeout handles truly dead/captive links safely.
        // =====================================================================
        if (isNetworkOnline) {
            val cellData = CellTowerSentinel.extractServingCellInfo(appContext)
            val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val isSlowLink = isCellular && (cellData.networkType == "GSM_2G" || (caps?.linkUpstreamBandwidthKbps ?: 1000) < 150)
            val route = if (isCellular) SimTransportValidator.FailoverRoute.TIER_1_CELLULAR_DATA else SimTransportValidator.FailoverRoute.TIER_2_WIFI_IP
            val routeTag = if (isSlowLink) "N1_CELLULAR_2G_DEGRADED" else if (isCellular) "N1_CELLULAR_FAST" else "N1_WIFI_FAST"

            val dispatched = executeDirectCloudPush(appContext, location, agentId, now, routeTag, cellData, route, skipGeocode = isSlowLink)
            val effectiveLabel = if (dispatched) routeTag else "${routeTag}_THROTTLED_OR_QUEUED"
            try { DatabaseHelper.getInstance(appContext).updateDeviceActiveRoute(agentId, effectiveLabel) } catch (_: Exception) {}

            return DispatchResult(
                success = dispatched,
                activeRoute = if (dispatched) route else SimTransportValidator.FailoverRoute.TIER_3_SQLITE_BURST,
                routeLabel = effectiveLabel,
                detailMessage = if (!dispatched) "Coordinates throttled or queued offline by OfflineSyncManager." else if (isSlowLink) "Slow 2G/low-bandwidth link: Geocoder skipped, 5s ACK timer armed." else "Direct cloud socket write executed with closed-loop ACK."
            )
        }

        // =====================================================================
        // LEVEL N2: Alternate IP Diagnostics & Handover (Invoked ONLY if N1 Fails)
        // =====================================================================
        val report = SimTransportValidator.auditTransportHealth(appContext)
        val cellData = CellTowerSentinel.extractServingCellInfo(appContext)
        SystemLogger.w(TAG, "Level N1 failed. Cascading to N2 (Diagnosed: ${report.overallStatus})")

        if (report.isWifiActive && !report.canShareViaSim) {
            val dispatched = executeDirectCloudPush(appContext, location, agentId, now, "N2_WIFI_HANDOVER", cellData, SimTransportValidator.FailoverRoute.TIER_2_WIFI_IP)
            val effectiveLabel = if (dispatched) "N2_WIFI_HANDOVER" else "N2_WIFI_THROTTLED_OR_QUEUED"
            try { DatabaseHelper.getInstance(appContext).updateDeviceActiveRoute(agentId, effectiveLabel) } catch (_: Exception) {}
            return DispatchResult(
                success = dispatched,
                activeRoute = if (dispatched) SimTransportValidator.FailoverRoute.TIER_2_WIFI_IP else SimTransportValidator.FailoverRoute.TIER_3_SQLITE_BURST,
                routeLabel = effectiveLabel,
                detailMessage = if (dispatched) "Cellular blocked; routed via Wi-Fi handover." else "Wi-Fi handover throttled or queued offline."
            )
        }

        // =====================================================================
        // LEVEL N3: Baseband SMS Beacon (Zero-Data Bearer if Emergency / SOS or Offline Child)
        // =====================================================================
        val isSmsEnabled = RegistryManager.isFailoverSmsEnabled(appContext)
        val cleanAgentId = DeviceIdentityHelper.toCanonicalAgentId(agentId)
        val primeTarget = DeviceIdentityHelper.toCanonicalAgentId(RegistryManager.getPrimeTargetDeviceId(appContext))
        val isChildDevice = (primeTarget.isNotBlank() && cleanAgentId == primeTarget) ||
                RegistryManager.getRoleFamily(appContext, "").equals("Child", true)

        val shouldAttemptSms = isSmsEnabled && (
                location.isSosActive ||
                isChildDevice ||
                report.recommendedRoute == SimTransportValidator.FailoverRoute.TIER_4_SMS_BEACON
        )

        if (shouldAttemptSms) {
            val smsSent = attemptSmsBeaconDispatch(appContext, location, cellData, agentId)
            if (smsSent) {
                queueOfflineLocation(appContext, location)
                try { DatabaseHelper.getInstance(appContext).updateDeviceActiveRoute(agentId, "N3_SMS_BEACON") } catch (_: Exception) {}
                return DispatchResult(
                    success = true,
                    activeRoute = SimTransportValidator.FailoverRoute.TIER_4_SMS_BEACON,
                    routeLabel = "N3_SMS_BEACON",
                    detailMessage = "Zero-Data SMS Beacon dispatched to Emergency Guardian."
                )
            }
        }

        // =====================================================================
        // LEVEL N4: Encrypted SQLite FIFO Vault + Reactive Network Flusher
        // =====================================================================
        queueOfflineLocation(appContext, location)
        try {
            OfflineSyncManager.getInstance(appContext).triggerBackgroundSync()
        } catch (_: Exception) {}
        try { DatabaseHelper.getInstance(appContext).updateDeviceActiveRoute(agentId, "N4_SQLITE_VAULT") } catch (_: Exception) {}

        return DispatchResult(
            success = true,
            activeRoute = SimTransportValidator.FailoverRoute.TIER_3_SQLITE_BURST,
            routeLabel = "N4_SQLITE_VAULT",
            detailMessage = "Buffered in SQLite Table 3 (location_event); reactive flusher armed."
        )
    }

    private fun executeDirectCloudPush(
        context: Context,
        location: UserLocation,
        agentId: String,
        timestamp: Long,
        routeTag: String,
        cellData: CellTowerSentinel.ServingCellData,
        route: SimTransportValidator.FailoverRoute,
        skipGeocode: Boolean = false
    ): Boolean {
        return try {
            // Push via singleton LocationRepository (prevents per-ping SingleThreadExecutor/coroutine leak)
            val repo = com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context)
            val dispatchedToCloud = repo.updateMyLocationWithStatus(location, skipGeocode = skipGeocode)

            val payload = mutableMapOf<String, Any>(
                "last_heartbeat" to timestamp,
                "active_route" to (if (dispatchedToCloud) routeTag else "${routeTag}_THROTTLED_OR_QUEUED"),
                "cellular_mcc_mnc" to "${cellData.mcc}-${cellData.mnc}",
                "cellular_lac_cid" to "${cellData.lac}-${cellData.cid}",
                "cellular_signal_dbm" to cellData.signalDbm
            )
            // Restore ONLINE presence if a previous brief handoff fired onDisconnect while device is actively pushing
            if (dispatchedToCloud) {
                payload["status"] = FirebaseComm.STATUS_ONLINE
                try { FirebaseComm.getLiveRef(agentId).child("is_online").setValue(true) } catch (_: Exception) {}
            }

            // 🔄 CLOSE THE FEEDBACK LOOP: Verify cloud write with ACK Completion Listener + 5000ms Timeout
            TelemetryClosedLoopSentinel.dispatchWithClosedLoopFeedback(
                context = context,
                location = location,
                agentId = agentId,
                route = route,
                payload = payload,
                onAckReceived = { rttMs ->
                    // Conflict C-3 Resolution: Stamp PREF_LAST_ONLINE_PING_EPOCH ONLY upon confirmed cloud ACK
                    if (dispatchedToCloud) {
                        context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                            .edit()
                            .putLong(com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.PREF_LAST_ONLINE_PING_EPOCH, System.currentTimeMillis())
                            .apply()
                    }
                    SystemLogger.d(TAG, "CLOSED_LOOP_ACK: Latency=${rttMs}ms verified via $routeTag (coordsDispatched=$dispatchedToCloud)")
                },
                onAckFailed = { error ->
                    // triggerEmergencyFailover already buffers offline without Geocoder re-push (no double-write)
                    SystemLogger.w(TAG, "CLOSED_LOOP_ACK_FAILED: $error.")
                }
            )

            FirebaseComm.lookupIndicesRef.child("active_monitors").child(agentId).setValue(timestamp)
            dispatchedToCloud
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Direct cloud push error: ${e.message}. Falling back to SQLite queue.")
            queueOfflineLocation(context, location)
            false
        }
    }

    private fun queueOfflineLocation(context: Context, location: UserLocation) {
        try {
            OfflineSyncManager.getInstance(context).syncLocation(location, dispatchCloud = false)
        } catch (e: Exception) {
            SystemLogger.e(TAG, "SQLite offline queue error: ${e.message}")
        }
    }

    private var lastSmsBeaconTs = 0L
    private var lastSmsBeaconLat = 0.0
    private var lastSmsBeaconLng = 0.0

    private fun attemptSmsBeaconDispatch(
        context: Context,
        location: UserLocation,
        cellData: CellTowerSentinel.ServingCellData,
        agentId: String
    ): Boolean {
        return try {
            if (!RegistryManager.isFailoverSmsEnabled(context)) {
                SystemLogger.d(TAG, "SMS Beacon suppressed: Baseband SMS Failover is disabled in Settings.")
                return false
            }
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val guardianNumber = RegistryManager.getFailoverSmsTarget(context).trim()

            if (guardianNumber.isBlank()) {
                SystemLogger.d(TAG, "No SOS SMS guardian target configured.")
                return false
            }

            val now = System.currentTimeMillis()
            val timeSinceLastSms = now - lastSmsBeaconTs

            // Rate-limiting cadence:
            // SOS active: 30 seconds minimum between SMS beacons
            // Normal movement: 3 minutes minimum (180,000ms), OR > 200m displacement after 60s
            val minInterval = if (location.isSosActive) 30_000L else 180_000L
            val distanceMoved = FloatArray(1)
            if (lastSmsBeaconLat != 0.0 && lastSmsBeaconLng != 0.0) {
                android.location.Location.distanceBetween(
                    lastSmsBeaconLat, lastSmsBeaconLng,
                    location.latitude, location.longitude,
                    distanceMoved
                )
            } else {
                distanceMoved[0] = 9999f
            }

            val isDueForPeriodicSms = timeSinceLastSms >= minInterval
            val isSignificantMove = timeSinceLastSms >= 60_000L && distanceMoved[0] > 200f

            if (!location.isSosActive && !isDueForPeriodicSms && !isSignificantMove) {
                SystemLogger.d(TAG, "SMS Beacon throttled: ${timeSinceLastSms / 1000}s elapsed, moved ${distanceMoved[0]}m")
                return false
            }

            // Compact 140-char telemetry PDU
            // Format: JFM:<AgentId>:<Lat,Lng>:<Spd>:<Bat>:<SOS>:<MCC-MNC-CID>
            val payload = String.format(
                java.util.Locale.US,
                "JFM:%s:%.5f,%.5f:%.0f:%d:%s:%s-%s-%s",
                agentId.take(8),
                location.latitude,
                location.longitude,
                location.speed,
                prefs.getInt("last_known_battery", 100),
                if (location.isSosActive) "SOS" else "NORM",
                cellData.mcc,
                cellData.mnc,
                cellData.cid
            )

            val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager.sendTextMessage(guardianNumber, null, payload, null, null)
            lastSmsBeaconTs = now
            lastSmsBeaconLat = location.latitude
            lastSmsBeaconLng = location.longitude

            SystemLogger.i(TAG, "Cellular SMS Beacon dispatched successfully to $guardianNumber: $payload")
            true
        } catch (smsEx: Exception) {
            SystemLogger.w(TAG, "SMS beacon dispatch error: ${smsEx.message}")
            false
        }
    }
}
