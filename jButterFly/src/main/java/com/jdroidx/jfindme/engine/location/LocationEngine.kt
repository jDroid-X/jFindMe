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
    @Volatile
    private var isScreenOnState = true
    @Volatile
    private var isLowPowerRequested = false
    @Volatile
    private var lastMotionState = ActivityRecognitionSentinel.MotionState.UNKNOWN

    /**
     * Single SSOT policy applier: computes priority & interval exclusively via DualModeCoordinator
     * so lifecycle, screen ON/OFF, motion, battery, and Power Save never overwrite each other.
     */
    private fun applyResolvedPolicy(source: String) {
        val (batteryPct, isCharging) = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getResolvedBatteryAndCharging(context)
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val isPowerSave = pm?.isPowerSaveMode == true
        val ecoAutoThrottle = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .getBoolean(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.PREF_ECO_AUTO_THROTTLE, false)
        val isPowerSaveThrottled = (isPowerSave && RegistryManager.isOsBatterySaverThrottleEnabled(context)) || ecoAutoThrottle
        val isSosActive = RegistryManager.getBoolean(context, "is_sos_active", false)
        val isForeground = com.jdroidx.jfindme.JFindMeApplication.isAppInForeground()
        val hasActivityPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACTIVITY_RECOGNITION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        // Universal fallback: if Activity Recognition is unavailable/denied, do NOT assume the device
        // is permanently STILL (which would force PRIORITY_LOW_POWER in background and miss movement).
        val motionUnknownWithoutSensor = !hasActivityPerm ||
            !RegistryManager.isActivityRecognitionEnabled(context) ||
            lastMotionState == ActivityRecognitionSentinel.MotionState.UNKNOWN
        val motionActive = (RegistryManager.isActivityRecognitionEnabled(context) &&
            lastMotionState != ActivityRecognitionSentinel.MotionState.STILL &&
            lastMotionState != ActivityRecognitionSentinel.MotionState.UNKNOWN) ||
            (!isForeground && motionUnknownWithoutSensor)
        val isVehicleHighFreq = RegistryManager.isActivityRecognitionEnabled(context) &&
            lastMotionState == ActivityRecognitionSentinel.MotionState.IN_VEHICLE &&
            RegistryManager.isInVehicleHighFrequencyEnabled(context)

        val policy = DualModeCoordinator.resolveLocationPolicy(
            isAppInForeground = isForeground,
            isScreenOn = isScreenOnState && !isLowPowerRequested,
            isSosActive = isSosActive,
            isBurstActive = isOnDemandBurstActive,
            nearGeofencePerimeter = isNearGeofencePerimeter,
            isMoving = motionActive,
            isVehicleHighFreq = isVehicleHighFreq,
            batteryPct = batteryPct,
            isCharging = isCharging,
            isPowerSaveThrottled = isPowerSaveThrottled,
            userIntervalMs = RegistryManager.getTrackingInterval(context),
            stillIntervalMs = RegistryManager.getMotionStillIntervalMs(context),
            walkingIntervalMs = RegistryManager.getMotionWalkingIntervalMs(context),
            vehicleIntervalMs = RegistryManager.getMotionVehicleIntervalMs(context)
        )
        trackingPriority = resolveEffectivePriority(policy.priority)
        updateInterval = policy.intervalMs
        updateTrackingParams()
        SystemLogger.i(TAG, "Policy[$source] -> ${policy.reason} (mode=${policy.mode}, priority=$trackingPriority, interval=${updateInterval}ms, bat=$batteryPct%, chg=$isCharging)")
    }

    companion object {
        const val ACTION_REQUEST_PRECISE_DRIVING = "com.jdroidx.jfindme.ACTION_REQUEST_PRECISE_DRIVING"
        const val ACTION_ON_DEMAND_BURST = "com.jdroidx.jfindme.ACTION_ON_DEMAND_BURST"
        private const val DEFAULT_BURST_DURATION_MS = 60_000L
        private const val DEFAULT_BURST_INTERVAL_MS = 5_000L

        @JvmStatic
        @JvmOverloads
        fun requestOnDemandBurst(
            context: Context,
            durationMs: Long = DEFAULT_BURST_DURATION_MS,
            burstIntervalMs: Long = DEFAULT_BURST_INTERVAL_MS
        ) {
            try {
                val intent = Intent(ACTION_ON_DEMAND_BURST).apply {
                    setPackage(context.packageName)
                    putExtra("duration_ms", durationMs)
                    putExtra("burst_interval_ms", burstIntervalMs)
                }
                context.sendBroadcast(intent)
            } catch (_: Exception) {}
        }
    }

    @Volatile
    private var isOnDemandBurstActive = false
    fun isBurstActive(): Boolean = isOnDemandBurstActive
    private val burstHandler = android.os.Handler(Looper.getMainLooper())
    private var burstEndRunnable: Runnable? = null
    private var burstReceiverRegistered = false

    private val burstReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == ACTION_ON_DEMAND_BURST) {
                val dur = intent.getLongExtra("duration_ms", DEFAULT_BURST_DURATION_MS)
                val interval = intent.getLongExtra("burst_interval_ms", DEFAULT_BURST_INTERVAL_MS)
                activateOnDemandBurst(dur, interval)
            }
        }
    }

    private val movementWakeListener: (Location?) -> Unit = { wakeLoc ->
        SystemLogger.i(TAG, "MovementWake exit -> resuming active balanced tracking.")
        if (wakeLoc != null) {
            onLocationChanged(wakeLoc)
        }
        if (!isOnDemandBurstActive) {
            val userChoice = RegistryManager.getTrackingInterval(context)
            trackingPriority = resolveEffectivePriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            updateInterval = minOf(userChoice, 30000L)
            updateTrackingParams()
        }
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
        val ecoAutoThrottle = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .getBoolean(com.jdroidx.jfindme.engine.sync.BatteryDrainWorker.PREF_ECO_AUTO_THROTTLE, false)
        if ((isPowerSave && RegistryManager.isOsBatterySaverThrottleEnabled(context) || ecoAutoThrottle) &&
            !isSosActive && !isNearGeofencePerimeter && !isOnDemandBurstActive) {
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

    private val lifecycleListener = com.jdroidx.jfindme.JFindMeApplication.AppLifecycleListener { _ ->
        applyResolvedPolicy("LIFECYCLE")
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

        // 🛰️ Phase 2: Bind to Application Lifecycle via DualModeCoordinator SSOT (removed cleanly in stopTracking)
        com.jdroidx.jfindme.JFindMeApplication.addLifecycleListener(lifecycleListener)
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
        lastMotionState = motionState
        if (RegistryManager.isActivityRecognitionEnabled(context)) {
            when (motionState) {
                ActivityRecognitionSentinel.MotionState.STILL -> {
                    if (!isOnDemandBurstActive) {
                        MovementWakeEngine.armIfStationary(context)
                    }
                }
                ActivityRecognitionSentinel.MotionState.IN_VEHICLE -> {
                    MovementWakeEngine.disarm(context)
                    if (RegistryManager.isInVehicleHighFrequencyEnabled(context) &&
                        !com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasPreciseLocationPermission(context)) {
                        try {
                            context.sendBroadcast(Intent(ACTION_REQUEST_PRECISE_DRIVING).setPackage(context.packageName))
                        } catch (_: Exception) {}
                    }
                }
                ActivityRecognitionSentinel.MotionState.WALKING,
                ActivityRecognitionSentinel.MotionState.RUNNING,
                ActivityRecognitionSentinel.MotionState.ON_BICYCLE -> {
                    MovementWakeEngine.disarm(context)
                }
                ActivityRecognitionSentinel.MotionState.UNKNOWN -> {}
            }
        }
        applyResolvedPolicy("MOTION_$motionState")
    }

    private var trackingThread: android.os.HandlerThread? = null

    @SuppressLint("MissingPermission")
    fun startTracking() {
        isTrackingStarted = true
        // Re-bind lifecycle listener idempotently in case startTracking() is called after stopTracking()
        com.jdroidx.jfindme.JFindMeApplication.addLifecycleListener(lifecycleListener)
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

        MovementWakeEngine.addWakeListener(movementWakeListener)
        registerOnDemandBurstReceiver()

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
        isLowPowerRequested = enabled
        isScreenOnState = !enabled
        isNearGeofencePerimeter = nearGeofencePerimeter
        applyResolvedPolicy(if (enabled) "LOW_POWER_ON" else "LOW_POWER_OFF")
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

    fun activateOnDemandBurst(durationMs: Long = DEFAULT_BURST_DURATION_MS, burstIntervalMs: Long = DEFAULT_BURST_INTERVAL_MS) {
        if (!isTrackingStarted) return
        isOnDemandBurstActive = true
        MovementWakeEngine.disarm(context)
        trackingPriority = resolveEffectivePriority(PRIORITY_HIGH_ACCURACY)
        updateInterval = burstIntervalMs.coerceIn(3000L, 15000L)
        updateTrackingParams()
        SystemLogger.w(TAG, "⚡ On-Demand Real-Time Burst ACTIVE (${updateInterval}ms for ${durationMs / 1000}s).")

        burstEndRunnable?.let { burstHandler.removeCallbacks(it) }
        val restoreTask = Runnable {
            isOnDemandBurstActive = false
            val userChoice = RegistryManager.getTrackingInterval(context)
            trackingPriority = resolveEffectivePriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            updateInterval = userChoice
            updateTrackingParams()
            SystemLogger.i(TAG, "⚡ On-Demand Burst completed -> restored baseline interval (${userChoice}ms).")
        }
        burstEndRunnable = restoreTask
        burstHandler.postDelayed(restoreTask, durationMs.coerceIn(10_000L, 180_000L))
    }

    private fun registerOnDemandBurstReceiver() {
        if (burstReceiverRegistered) return
        try {
            val filter = android.content.IntentFilter(ACTION_ON_DEMAND_BURST)
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                burstReceiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            burstReceiverRegistered = true
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Burst receiver registration deferred: ${e.message}")
        }
    }

    fun stopTracking() {
        if (!isTrackingStarted) return
        isTrackingStarted = false
        isOnDemandBurstActive = false
        burstEndRunnable?.let { burstHandler.removeCallbacks(it) }
        if (burstReceiverRegistered) {
            try { context.unregisterReceiver(burstReceiver) } catch (_: Exception) {}
            burstReceiverRegistered = false
        }
        MovementWakeEngine.removeWakeListener(movementWakeListener)
        MovementWakeEngine.disarm(context)
        ActivityRecognitionSentinel.removeListener(motionListener)
        ActivityRecognitionSentinel.stopMonitoring(context)
        com.jdroidx.jfindme.JFindMeApplication.removeLifecycleListener(lifecycleListener)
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
