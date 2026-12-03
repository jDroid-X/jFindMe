package com.jdroidx.jfindme.engine.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * [Variables] context, fusedClient, nativeLocationManager, activeCallback, isGmsAvailable
 * [Constants] TAG = "TacticalSensorEngine", DEFAULT_INTERVAL_MS = 15000L
 * [Dependencies] com.google.android.gms.location, android.location.LocationManager, CellTowerSentinel
 * [Integration Points] TrackingService, SIMTrackingService, MapActivity, StealthAlarmSentinelEngine
 *
 * 🛰️ TacticalSensorEngine (SSOT Sensor Acquisition & Failover Controller)
 * Decouples Google Play Services (GMS) from Android Native Location primitives.
 * Provides seamless 3-Tier Multi-Brand Failover:
 * Tier 1: FusedLocationProviderClient (GMS High Precision)
 * Tier 2: Android LocationManager GPS & Network Providers (Non-GMS / Huawei / AOSP fallback)
 * Tier 3: CellTowerSentinel Baseband Harvest (When GPS is disabled / revoked)
 */
object TacticalSensorEngine {

    private const val TAG = "TacticalSensorEngine"

    private var fusedClient: FusedLocationProviderClient? = null
    private var nativeLocationManager: LocationManager? = null
    private var isGmsAvailable: Boolean? = null

    private var activeLocationListener: LocationListener? = null
    private var activeLocationCallback: LocationCallback? = null

    @JvmStatic
    fun checkGmsAvailability(context: Context): Boolean {
        if (isGmsAvailable == null) {
            val availability = GoogleApiAvailability.getInstance()
            val resultCode = availability.isGooglePlayServicesAvailable(context)
            isGmsAvailable = (resultCode == ConnectionResult.SUCCESS)
            SystemLogger.i(TAG, "GMS Availability Status: $isGmsAvailable (code=$resultCode)")
        }
        return isGmsAvailable ?: false
    }

    @SuppressLint("MissingPermission")
    @JvmStatic
    fun startContinuousLocationUpdates(
        context: Context,
        intervalMs: Long,
        minDisplacementMeters: Float,
        onLocationReceived: (UserLocation) -> Unit
    ) {
        val hasGms = checkGmsAvailability(context)

        if (hasGms) {
            try {
                if (fusedClient == null) {
                    fusedClient = LocationServices.getFusedLocationProviderClient(context)
                }

                val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
                    .setMinUpdateDistanceMeters(minDisplacementMeters)
                    .setMinUpdateIntervalMillis(intervalMs / 2)
                    .build()

                activeLocationCallback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.lastLocation?.let { loc ->
                            val userLoc = toUserLocation(loc, "GMS_FUSED")
                            onLocationReceived(userLoc)
                        }
                    }
                }

                fusedClient?.requestLocationUpdates(
                    locationRequest,
                    activeLocationCallback!!,
                    Looper.getMainLooper()
                )
                SystemLogger.i(TAG, "Registered GMS FusedLocationProviderClient (interval=${intervalMs}ms)")
                return
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Failed initiating GMS location. Falling back to native LocationManager: ${e.message}")
            }
        }

        // Tier 2: Native Android LocationManager (Huawei / Non-GMS / AOSP fallback)
        try {
            if (nativeLocationManager == null) {
                nativeLocationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            }

            activeLocationListener = object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                    val userLoc = toUserLocation(loc, "NATIVE_${loc.provider?.uppercase() ?: "GPS"}")
                    onLocationReceived(userLoc)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            val mgr = nativeLocationManager
            var registeredAny = false
            if (mgr != null) {
                if (mgr.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    mgr.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        intervalMs,
                        minDisplacementMeters,
                        activeLocationListener!!,
                        Looper.getMainLooper()
                    )
                    registeredAny = true
                }
                if (mgr.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    mgr.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        intervalMs,
                        minDisplacementMeters,
                        activeLocationListener!!,
                        Looper.getMainLooper()
                    )
                    registeredAny = true
                }
                if (registeredAny) {
                    SystemLogger.i(TAG, "Registered Native Android LocationManager updates")
                    return
                }
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Native LocationManager registration failed: ${e.message}", e)
        }

        // 📶 Tier 3: CellTowerSentinel Baseband Harvest (When GPS & Network are disabled / denied / blind)
        try {
            val cellData = CellTowerSentinel.extractServingCellInfo(context)
            val cachedLat = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLatitude(context)
            val cachedLng = com.jdroidx.jfindme.utils.RegistryManager.getLastKnownLongitude(context)
            val (resolvedLat, resolvedLng) = DualModeCoordinator.resolveSimCoordinates(0.0, 0.0, cachedLat, cachedLng)
            if (resolvedLat != 0.0 && resolvedLng != 0.0) {
                val cellLoc = UserLocation(
                    userId = "",
                    latitude = resolvedLat,
                    longitude = resolvedLng,
                    bearing = 0.0f,
                    speed = 0.0f,
                    accuracy = DualModeCoordinator.ACCURACY_CELL_TOWER_METERS,
                    altitude = 0.0,
                    motion_state = "CELL_TOWER_FALLBACK",
                    timestamp = System.currentTimeMillis().toString()
                )
                onLocationReceived(cellLoc)
                SystemLogger.i(TAG, "Tier 3 CellTower fallback emitted location anchor (${cellData.operator}, LAC=${cellData.lac}, CID=${cellData.cid})")
            }
        } catch (cellEx: Exception) {
            SystemLogger.e(TAG, "Tier 3 CellTower fallback failed: ${cellEx.message}", cellEx)
        }
    }

    @JvmStatic
    fun stopLocationUpdates() {
        try {
            activeLocationCallback?.let {
                fusedClient?.removeLocationUpdates(it)
                activeLocationCallback = null
            }
            activeLocationListener?.let {
                nativeLocationManager?.removeUpdates(it)
                activeLocationListener = null
            }
            SystemLogger.i(TAG, "Stopped all active location listeners")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Error stopping location updates: ${e.message}", e)
        }
    }

    private fun toUserLocation(loc: Location, providerTag: String): UserLocation {
        return UserLocation(
            userId = "",
            latitude = loc.latitude,
            longitude = loc.longitude,
            bearing = loc.bearing,
            speed = loc.speed,
            accuracy = loc.accuracy,
            altitude = loc.altitude,
            motion_state = providerTag,
            timestamp = loc.time.toString()
        )
    }
}
