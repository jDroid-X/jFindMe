package com.jdroidx.jfindme.engine.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Tasks
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.engine.security.PrivacyEngine
import com.jdroidx.jfindme.engine.security.SimTransportValidator
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.concurrent.TimeUnit

/**
 * [Variables] resolvedLoc, cellData, safeLat, safeLng
 * [Constants] TAG = "LocationAcqGateway"
 * [Dependencies] LocationServices, Tasks, CellTowerSentinel, DualModeCoordinator, RegistryManager, FirebaseComm
 * [Integration Points] TrackingService, SimForensicWorker, LocationWatchdogWorker, StealthAlarmSentinelEngine, FCMService
 *
 * Unified OOPS/MVC Location Acquisition & Cellular-Only Heartbeat Gateway.
 * Eliminates duplicate Tier 1 -> Tier 2 -> Tier 3 fallback blocks across services and workers.
 */
object LocationAcquisitionGateway {

    private const val TAG = "LocationAcqGateway"

    data class AcquisitionResult(
        val location: Location?,
        val cellData: CellTowerSentinel.ServingCellData,
        val sourceTier: String
    )

    @JvmStatic
    @JvmOverloads
    fun acquireWithFallback(
        context: Context,
        priority: Int = Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        freshTimeoutSec: Long = 7L,
        cacheTimeoutSec: Long = 3L
    ): AcquisitionResult {
        val appContext = context.applicationContext ?: context
        val cellData = CellTowerSentinel.extractServingCellInfo(appContext)
        val hasFine = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        var resolvedLoc: Location? = null
        var sourceTier = "NONE"

        val auditReport = SimTransportValidator.auditTransportHealth(appContext)
        val hasNoNet = auditReport.evaluatedConditions.any { it.code == "NO_NETWORK_CONNECTIVITY" && it.isBlocked }
        val hasNoLocService = auditReport.evaluatedConditions.any { it.code == "LOCATION_SERVICES_DISABLED" && it.isBlocked }
        val shouldShortCircuitTier1 = hasNoNet && hasNoLocService

        if ((hasFine || hasCoarse) && !shouldShortCircuitTier1) {
            val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
            // Tier 1: Fresh Fused Location
            try {
                val cts = CancellationTokenSource()
                val task = fusedClient.getCurrentLocation(priority, cts.token)
                val loc = Tasks.await(task, freshTimeoutSec, TimeUnit.SECONDS)
                if (loc != null && (loc.latitude != 0.0 || loc.longitude != 0.0)) {
                    resolvedLoc = loc
                    sourceTier = "TIER_1_FUSED_FRESH"
                }
            } catch (e: Exception) {
                SystemLogger.d(TAG, "Tier 1 fresh location timeout/skip: ${e.message}")
            }

            // Tier 2: Fused Cached Last Location
            if (resolvedLoc == null) {
                try {
                    val lastLoc = Tasks.await(fusedClient.lastLocation, cacheTimeoutSec, TimeUnit.SECONDS)
                    if (lastLoc != null && (lastLoc.latitude != 0.0 || lastLoc.longitude != 0.0)) {
                        resolvedLoc = lastLoc
                        sourceTier = "TIER_2_FUSED_CACHE"
                    }
                } catch (e: Exception) {
                    SystemLogger.d(TAG, "Tier 2 lastLocation fallback error: ${e.message}")
                }
            }
        }

        // Tier 3: DualModeCoordinator SSOT Anchor + CellTowerSentinel
        if (resolvedLoc == null) {
            val (safeLat, safeLng) = DualModeCoordinator.resolveSimCoordinates(
                0.0, 0.0,
                RegistryManager.getLastKnownLatitude(appContext),
                RegistryManager.getLastKnownLongitude(appContext)
            )
            if (safeLat != 0.0 || safeLng != 0.0) {
                resolvedLoc = Location(DualModeCoordinator.PROVIDER_CELL_TOWER).apply {
                    latitude = safeLat
                    longitude = safeLng
                    accuracy = DualModeCoordinator.ACCURACY_CELL_TOWER_METERS
                    time = System.currentTimeMillis()
                }
                sourceTier = "TIER_3_CELL_ANCHOR"
            }
        }

        return AcquisitionResult(resolvedLoc, cellData, sourceTier)
    }

    @JvmStatic
    fun dispatchCellularOnlyHeartbeat(
        context: Context,
        agentId: String,
        cellData: CellTowerSentinel.ServingCellData,
        sourceTag: String = "TIER_3_CELLULAR_TOWER"
    ) {
        val appContext = context.applicationContext ?: context
        val tier = PrivacyEngine.getPrivacyTier(appContext)
        if (tier == PrivacyEngine.PrivacyTier.FROZEN || PrivacyEngine.isGhostModeActive(appContext)) {
            SystemLogger.w(TAG, "Ghost Mode [FROZEN] active: Cellular-only heartbeat suppressed.")
            return
        }

        val now = System.currentTimeMillis()
        val forensicTs = FirebaseComm.getForensicTimestamp(now)
        val (resolvedBat, _) = DeviceIdentityHelper.getResolvedBatteryAndCharging(appContext)

        val fallbackPayload = mutableMapOf<String, Any>(
            "last_heartbeat" to forensicTs,
            "last_seen" to forensicTs,
            "updated_at" to forensicTs,
            "status" to "ONLINE",
            "battery" to resolvedBat,
            "battery_pct" to resolvedBat,
            "active_route" to sourceTag,
            "cellular_mcc_mnc" to "${cellData.mcc}-${cellData.mnc}",
            "cellular_lac_cid" to "${cellData.lac}-${cellData.cid}",
            "cellular_signal_dbm" to cellData.signalDbm,
            "cellular_operator" to cellData.operator,
            "cellular_network" to cellData.networkType,
            "location_status" to "GPS_REVOKED_CELL_TOWER_FALLBACK"
        )

        try {
            FirebaseComm.getTelemetryRef(agentId).updateChildren(fallbackPayload)
            FirebaseComm.getLiveRef(agentId).updateChildren(
                mapOf(
                    "updated_at" to forensicTs,
                    "location_status" to "CELL_TOWER_ONLY"
                )
            )
            SystemLogger.i(TAG, "Dispatched cellular-only heartbeat ($sourceTag): ${cellData.mcc}-${cellData.mnc} ${cellData.lac}-${cellData.cid}")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Cellular-only heartbeat push failed: ${e.message}")
        }
    }
}
