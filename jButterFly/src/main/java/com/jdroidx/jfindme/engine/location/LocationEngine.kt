package com.jdroidx.jfindme.engine.location

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.Looper
import com.google.android.gms.location.*
import com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY
import com.jdroidx.jfindme.engine.EngineRegistry
import com.jdroidx.jfindme.receiver.LocationReceiver
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * ============================================================================
 * [Variables]          : fusedLocationProviderClient, trackingPriority, updateInterval
 * [Constants]          : TAG = "LocationEngine", ACTION_REQUEST_PRECISE_DRIVING
 * [Dependencies]       : FusedLocationProviderClient, LocationServices, RegistryManager
 * [Integration Points] : MapActivity, TrackingService, LocationReceiver
 * ============================================================================
 * LocationEngine - Adaptive GPS tracking with Dual Foreground Callback + OS PendingIntent Sentinel.
 */
class LocationEngine(private val context: Context, private val onLocationChanged: (Location) -> Unit) {

    private val TAG = "LocationEngine"

    private val fusedLocationProviderClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    private var trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
    private var updateInterval = 60000L
    @Volatile
    private var isNearGeofencePerimeter = false

    companion object {
        const val ACTION_REQUEST_PRECISE_DRIVING = "com.jdroidx.jfindme.ACTION_REQUEST_PRECISE_DRIVING"
    }

    private fun resolveEffectivePriority(desired: Int): Int {
        val hasPrecise = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasPreciseLocationPermission(context)
        if (!hasPrecise) {
            return if (desired == Priority.PRIORITY_LOW_POWER) Priority.PRIORITY_LOW_POWER
            else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val isSosActive = RegistryManager.getBoolean(context, "is_sos_active", false)
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val isPowerSave = pm?.isPowerSaveMode == true
        if (isPowerSave && RegistryManager.isOsBatterySaverThrottleEnabled(context) && !isSosActive && !isNearGeofencePerimeter) {
            return if (desired == Priority.PRIORITY_LOW_POWER) Priority.PRIORITY_LOW_POWER
            else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        return desired
    }

    private val HEARTBEAT_INTERVAL_MS = EngineRegistry.getHeartbeatInterval(EngineRegistry.ENGINE_LOCATION)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, LocationReceiver::class.java).apply {
            action = LocationReceiver.ACTION_PROCESS_LOCATION
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context, 1001, intent, flags)
    }

    private var isTrackingStarted = false
    private var nativeLocationManager: android.location.LocationManager? = null
    private var nativeLocationListener: android.location.LocationListener? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            val loc = locationResult.lastLocation ?: locationResult.locations.lastOrNull()
            loc?.let {
                // Backup driving detector: if speed >= 5.5 m/s (~20 km/h) and precise GPS is missing, notify UI
                if (it.hasSpeed() && it.speed >= 5.5f &&
                    !com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasPreciseLocationPermission(context)) {
                    try {
                        context.sendBroadcast(Intent(ACTION_REQUEST_PRECISE_DRIVING).setPackage(context.packageName))
                    } catch (_: Exception) {}
                }
                onLocationChanged(it)
            }
        }
    }

    init {
        updateInterval = RegistryManager.getTrackingInterval(context)

        EngineRegistry.observeMode(EngineRegistry.ENGINE_LOCATION) { mode ->
            when (mode) {
                EngineRegistry.EngineMode.ACTIVE -> {
                    updateInterval = RegistryManager.getTrackingInterval(context)
                    // 🛡️ FORENSIC FIX: Default to BALANCED_POWER_ACCURACY to prevent Android system from repeatedly
                    // displaying the "Searching for GPS" pulsing notification in the status bar.
                    // Precise GPS (PRIORITY_HIGH_ACCURACY) is engaged only during explicit navigation/driving requests.
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateTrackingParams()
                    SystemLogger.d(TAG, "Mode -> ACTIVE  (interval: " + updateInterval + "ms)")
                }
                EngineRegistry.EngineMode.HEARTBEAT -> {
                    updateInterval = HEARTBEAT_INTERVAL_MS
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateTrackingParams()
                    SystemLogger.d(TAG, "Mode -> HEARTBEAT  (interval: " + HEARTBEAT_INTERVAL_MS + "ms)")
                }
                EngineRegistry.EngineMode.DORMANT -> {
                    stopTracking()
                    SystemLogger.d(TAG, "Mode -> DORMANT (tracking stopped)")
                }
            }
        }

        // 🛰️ Phase 2: Bind to Application Lifecycle via DualModeCoordinator SSOT
        com.jdroidx.jfindme.JFindMeApplication.addLifecycleListener { isForeground ->
            val isSosActive = RegistryManager.getBoolean(context, "is_sos_active", false)
            val mode = DualModeCoordinator.resolveTelemetryMode(
                isAppInForeground = isForeground,
                isSosActive = isSosActive,
                isMoving = trackingPriority == PRIORITY_HIGH_ACCURACY
            )
            when (mode) {
                TelemetryMode.FOREGROUND_HIGH_GPS -> {
                    updateInterval = RegistryManager.getTrackingInterval(context)
                    trackingPriority = resolveEffectivePriority(PRIORITY_HIGH_ACCURACY)
                    updateTrackingParams()
                    SystemLogger.i(TAG, "Lifecycle -> Foreground High GPS ($updateInterval ms, priority=$trackingPriority)")
                }
                TelemetryMode.FOREGROUND_BALANCED_GPS -> {
                    updateInterval = maxOf(30000L, RegistryManager.getTrackingInterval(context))
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateTrackingParams()
                    SystemLogger.i(TAG, "Lifecycle -> Foreground Balanced GPS ($updateInterval ms)")
                }
                TelemetryMode.BACKGROUND_SIM_FALLBACK -> {
                    updateInterval = HEARTBEAT_INTERVAL_MS
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateTrackingParams()
                    SystemLogger.i(TAG, "Lifecycle -> Background SIM Fallback (GPS throttled, interval $updateInterval ms)")
                }
                TelemetryMode.DUAL_PARALLEL_SURGE -> {
                    updateInterval = 5000L
                    trackingPriority = PRIORITY_HIGH_ACCURACY
                    updateTrackingParams()
                    SystemLogger.w(TAG, "Lifecycle -> Emergency SOS Surge (5000 ms)")
                }
            }
        }
    }


    private fun buildLocationRequest(): LocationRequest {
        val configuredDisplacement = RegistryManager.getMinDisplacementMeters(context)
        val effectivePriority = resolveEffectivePriority(trackingPriority)
        val isLowPrecision = effectivePriority != PRIORITY_HIGH_ACCURACY
        // 🔋 In low-precision/balanced mode, enforce at least 25m displacement to conserve battery
        val minDisplacement = if (isLowPrecision) maxOf(25.0f, configuredDisplacement) else configuredDisplacement
        val waitAccurate = if (isLowPrecision) false else RegistryManager.isStrictAccuracyWait(context)

        val maxDelay = if (isLowPrecision) {
            updateInterval * 2
        } else {
            // 🔋 Hardware Sensor Hub FIFO Batching: buffer fixes up to 60s when moving to eliminate frequent CPU wakeups
            if (updateInterval <= 15000L) 60000L else updateInterval
        }

        return LocationRequest.Builder(effectivePriority, updateInterval).apply {
            setMinUpdateIntervalMillis(maxOf(5000L, updateInterval / 2))
            setMinUpdateDistanceMeters(minDisplacement)
            setMaxUpdateDelayMillis(maxDelay)
            setWaitForAccurateLocation(waitAccurate)
        }.build()
    }

    private val motionListener: (ActivityRecognitionSentinel.MotionState) -> Unit = { motionState ->
        SystemLogger.i(TAG, "Hardware Activity Recognition update in LocationEngine: $motionState")
        if (!RegistryManager.isActivityRecognitionEnabled(context)) {
            val userChoice = RegistryManager.getTrackingInterval(context)
            trackingPriority = resolveEffectivePriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            updateInterval = userChoice
            updateTrackingParams()
        } else {
            when (motionState) {
                ActivityRecognitionSentinel.MotionState.STILL -> {
                    // 🔋 ZERO GPS SATELLITE DRAIN: Device is stationary, enter low-power heartbeat
                    val stillInterval = RegistryManager.getMotionStillIntervalMs(context)
                    trackingPriority = Priority.PRIORITY_LOW_POWER
                    updateInterval = stillInterval
                    updateTrackingParams()
                    SystemLogger.i(TAG, "🔋 STILL detected: Low-power heartbeat enabled (${stillInterval / 1000}s / 25m).")
                }
                ActivityRecognitionSentinel.MotionState.IN_VEHICLE -> {
                    // [Variables] highFreqEnabled, stillInterval, vehicleInterval | [Constants] KEY_IN_VEHICLE_HIGH_FREQUENCY | [Dependencies] RegistryManager, ProfilePermissionsManager | [Integration Points] GisSpatialEngine, SettingsActivity
                    val highFreqEnabled = RegistryManager.isInVehicleHighFrequencyEnabled(context)
                    if (!highFreqEnabled) {
                        // 🔋 BATTERY OPTIMIZED (DEFAULT): Follows 300s resting cadence, low-power balanced accuracy
                        val stillInterval = RegistryManager.getMotionStillIntervalMs(context)
                        trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                        updateInterval = stillInterval
                        updateTrackingParams()
                        SystemLogger.i(TAG, "🚗 IN_VEHICLE detected (Battery-Optimized Mode Default): High-frequency driving tracking is OFF. Following relaxed cadence (${stillInterval / 1000}s).")
                    } else {
                        // 🚗 DRIVING MODE: Request Precise GPS ONLY if driving and not yet granted
                        if (!com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasPreciseLocationPermission(context)) {
                            try {
                                context.sendBroadcast(Intent(ACTION_REQUEST_PRECISE_DRIVING).setPackage(context.packageName))
                            } catch (_: Exception) {}
                        }
                        val vehicleInterval = RegistryManager.getMotionVehicleIntervalMs(context)
                        trackingPriority = resolveEffectivePriority(PRIORITY_HIGH_ACCURACY)
                        updateInterval = vehicleInterval
                        updateTrackingParams()
                        SystemLogger.i(TAG, "🚗 IN_VEHICLE detected (High-Frequency Opt-In Active): Driving road tracking enabled (${vehicleInterval / 1000}s / priority=$trackingPriority).")
                    }
                }
                ActivityRecognitionSentinel.MotionState.WALKING,
                ActivityRecognitionSentinel.MotionState.RUNNING,
                ActivityRecognitionSentinel.MotionState.ON_BICYCLE -> {
                    // 🚶 PEDESTRIAN MOTION: Low-precision balanced tracking works cleanly
                    val walkingInterval = RegistryManager.getMotionWalkingIntervalMs(context)
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateInterval = walkingInterval
                    updateTrackingParams()
                    SystemLogger.i(TAG, "🚶 MOTION detected ($motionState): Low-precision balanced tracking enabled (${walkingInterval / 1000}s).")
                }
                ActivityRecognitionSentinel.MotionState.UNKNOWN -> {
                    // Default fallback uses low-precision balanced accuracy
                    val userChoice = RegistryManager.getTrackingInterval(context)
                    trackingPriority = Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    updateInterval = userChoice
                    updateTrackingParams()
                }
            }
        }
    }

    private var trackingThread: android.os.HandlerThread? = null

    @SuppressLint("MissingPermission")
    fun startTracking() {
        isTrackingStarted = true
        val hasGms = TacticalSensorEngine.checkGmsAvailability(context)

        if (hasGms) {
            if (trackingThread == null) {
                trackingThread = android.os.HandlerThread("JFindMeGpsHardwareThread")
                trackingThread?.start()
            }
            try {
                fusedLocationProviderClient.requestLocationUpdates(
                    buildLocationRequest(),
                    locationCallback,
                    trackingThread?.looper ?: Looper.getMainLooper()
                )
                try {
                    fusedLocationProviderClient.requestLocationUpdates(
                        buildLocationRequest(),
                        pendingIntent
                    )
                } catch (e: Exception) {
                    SystemLogger.w(TAG, "PendingIntent GPS registration fallback: " + e.message)
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "GMS requestLocationUpdates failed; falling back to native LocationManager: ${e.message}")
                startNativeLocationTracking()
            }
        } else {
            SystemLogger.i(TAG, "GMS unavailable. Activating Native Android LocationManager (Huawei/AOSP mode)")
            startNativeLocationTracking()
        }

        // 🏃 Initialize Hardware Motion Sentinel if enabled
        if (RegistryManager.isActivityRecognitionEnabled(context)) {
            try {
                ActivityRecognitionSentinel.addListener(motionListener)
                ActivityRecognitionSentinel.startMonitoring(context)
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Could not start ActivityRecognition: ${e.message}")
            }
        }

        val currentMode = EngineRegistry.getMode(EngineRegistry.ENGINE_LOCATION)
        if (currentMode == EngineRegistry.EngineMode.DORMANT) {
            EngineRegistry.heartbeat(EngineRegistry.ENGINE_LOCATION)
        }
        SystemLogger.i(TAG, "Tracking started (interval: " + updateInterval + "ms, priority: " + trackingPriority + ")")
    }

    @SuppressLint("MissingPermission")
    private fun startNativeLocationTracking() {
        try {
            if (nativeLocationManager == null) {
                nativeLocationManager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            }
            if (nativeLocationListener == null) {
                nativeLocationListener = object : android.location.LocationListener {
                    override fun onLocationChanged(loc: Location) {
                        onLocationChanged(loc)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
            }
            val mgr = nativeLocationManager ?: return
            val minTime = updateInterval
            val minDistance = RegistryManager.getMinDisplacementMeters(context)
            val hasPrecise = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasPreciseLocationPermission(context)
            if (hasPrecise && mgr.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                mgr.requestLocationUpdates(
                    android.location.LocationManager.GPS_PROVIDER,
                    minTime,
                    minDistance,
                    nativeLocationListener!!,
                    Looper.getMainLooper()
                )
            }
            if (mgr.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                mgr.requestLocationUpdates(
                    android.location.LocationManager.NETWORK_PROVIDER,
                    minTime,
                    minDistance,
                    nativeLocationListener!!,
                    Looper.getMainLooper()
                )
            }
            SystemLogger.i(TAG, "Native LocationManager active for GPS & Network providers")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "startNativeLocationTracking error: ${e.message}")
        }
    }

    fun enterHeartbeatMode() {
        EngineRegistry.heartbeat(EngineRegistry.ENGINE_LOCATION)
    }

    fun setLowPowerMode(enabled: Boolean, nearGeofencePerimeter: Boolean = false) {
        isNearGeofencePerimeter = nearGeofencePerimeter
        val userChoice = RegistryManager.getTrackingInterval(context)
        val desired = if (enabled && !nearGeofencePerimeter) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_HIGH_ACCURACY
        trackingPriority = resolveEffectivePriority(desired)
        // If near a geofence perimeter (within 150m), hold cadence at max 30s to detect breaches promptly
        updateInterval = if (nearGeofencePerimeter) {
            minOf(userChoice, 30000L)
        } else if (enabled) {
            maxOf(userChoice, 60000L) // Capped at 60s instead of 300s
        } else {
            userChoice
        }
        updateTrackingParams()
        SystemLogger.i(TAG, "LowPowerMode=$enabled, NearGeofence=$nearGeofencePerimeter -> interval=${updateInterval}ms")
    }

    @SuppressLint("MissingPermission")
    private fun updateTrackingParams() {
        if (!isTrackingStarted) return
        if (!TacticalSensorEngine.checkGmsAvailability(context)) {
            try {
                nativeLocationListener?.let { nativeLocationManager?.removeUpdates(it) }
                startNativeLocationTracking()
            } catch (_: Exception) {}
            return
        }
        try {
            fusedLocationProviderClient.removeLocationUpdates(locationCallback).addOnCompleteListener {
                if (isTrackingStarted && EngineRegistry.getMode(EngineRegistry.ENGINE_LOCATION) != EngineRegistry.EngineMode.DORMANT) {
                    if (trackingThread == null) {
                        trackingThread = android.os.HandlerThread("JFindMeGpsHardwareThread")
                        trackingThread?.start()
                    }
                    fusedLocationProviderClient.requestLocationUpdates(
                        buildLocationRequest(),
                        locationCallback,
                        trackingThread?.looper ?: Looper.getMainLooper()
                    )
                    try {
                        fusedLocationProviderClient.requestLocationUpdates(
                            buildLocationRequest(),
                            pendingIntent
                        )
                    } catch (e: Exception) {
                        SystemLogger.w(TAG, "Failed updating PendingIntent location request: " + e.message)
                    }
                }
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Exception in updateTrackingParams: ${e.message}")
        }
    }

    fun stopTracking() {
        if (!isTrackingStarted) return
        isTrackingStarted = false
        ActivityRecognitionSentinel.removeListener(motionListener)
        ActivityRecognitionSentinel.stopMonitoring(context)
        try {
            fusedLocationProviderClient.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {}
        try {
            fusedLocationProviderClient.removeLocationUpdates(pendingIntent)
        } catch (e: Exception) {}
        try {
            nativeLocationListener?.let { nativeLocationManager?.removeUpdates(it) }
        } catch (_: Exception) {}
        nativeLocationListener = null
        try {
            TacticalSensorEngine.stopLocationUpdates()
        } catch (_: Exception) {}
        trackingThread?.quitSafely()
        trackingThread = null
        EngineRegistry.deactivate(EngineRegistry.ENGINE_LOCATION)
        SystemLogger.i(TAG, "Tracking stopped.")
    }
}
