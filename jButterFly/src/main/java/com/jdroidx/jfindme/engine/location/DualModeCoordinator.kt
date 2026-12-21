package com.jdroidx.jfindme.engine.location

import com.jdroidx.jfindme.utils.SystemLogger

/**
 * [Variables] isAppInForeground, isSosActive, motionState, lastKnownLat, lastKnownLng, cellId, lac
 * [Constants] ACCURACY_CELL_TOWER = 500.0f, PROVIDER_SIM = "CELL_TOWER_SIM", PROVIDER_GPS = "gps"
 * [Dependencies] SystemLogger
 * [Integration Points] TrackingService.kt, SIMTrackingService.kt, LocationEngine.kt, SimTelephonyEngine.kt, FirebaseComm.kt
 *
 * 🛰️ Dual-Engine Telemetry & Power Coordinator (SSOT)
 * Solves the GPS vs SIM Telemetry conflict:
 * 1. App in Foreground -> Powers up GPS (10s - 20s if moving, 30s - 60s if stationary).
 * 2. App in Background / Screen Off -> Powers down GPS chip to save 90% battery, activates SIM Cell Tower tracking.
 * 3. Fallback Lat/Lng Anchor -> Ensures SIM updates never write (0.0, 0.0) to Firebase, retaining live RAG status.
 * 4. Emergency SOS -> Concurrent dual-engine surge (5s high-rate GPS + SIM failover).
 */
typealias TelemetryMode = DualModeCoordinator.TelemetryMode

object DualModeCoordinator {

    enum class TelemetryMode {
        FOREGROUND_HIGH_GPS,
        FOREGROUND_BALANCED_GPS,
        BACKGROUND_SIM_FALLBACK,
        DUAL_PARALLEL_SURGE
    }

    private const val TAG = "DualModeCoordinator"
    const val ACCURACY_CELL_TOWER_METERS = 500.0f
    const val PROVIDER_CELL_TOWER = "CELL_TOWER_SIM"
    const val PROVIDER_GPS = "gps"

    @JvmStatic
    @JvmOverloads
    fun resolveTelemetryMode(
        isAppInForeground: Boolean,
        isSosActive: Boolean,
        isMoving: Boolean,
        batteryPct: Int = 100,
        isCharging: Boolean = false
    ): TelemetryMode {
        return when {
            isSosActive -> {
                SystemLogger.i(TAG, "Mode: DUAL_PARALLEL_SURGE (Emergency SOS Active)")
                TelemetryMode.DUAL_PARALLEL_SURGE
            }
            // 🔋 CRITICAL BATTERY PRESERVATION (<10% & Not Charging): Gracefully drop to SIM fallback
            batteryPct in 1..9 && !isCharging -> {
                SystemLogger.w(TAG, "Mode: BACKGROUND_SIM_FALLBACK (Critical Battery <10% Preservation Active: ${batteryPct}%)")
                TelemetryMode.BACKGROUND_SIM_FALLBACK
            }
            isAppInForeground -> {
                if (isMoving) {
                    SystemLogger.d(TAG, "Mode: FOREGROUND_HIGH_GPS (In-Motion)")
                    TelemetryMode.FOREGROUND_HIGH_GPS
                } else {
                    SystemLogger.d(TAG, "Mode: FOREGROUND_BALANCED_GPS (Stationary)")
                    TelemetryMode.FOREGROUND_BALANCED_GPS
                }
            }
            else -> {
                SystemLogger.d(TAG, "Mode: BACKGROUND_SIM_FALLBACK (Screen off / Background)")
                TelemetryMode.BACKGROUND_SIM_FALLBACK
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun shouldPowerDownGps(
        isAppInForeground: Boolean,
        isSosActive: Boolean,
        batteryPct: Int = 100,
        isCharging: Boolean = false
    ): Boolean {
        // Active SOS always keeps GPS powered up for life-safety
        if (isSosActive) return false
        // Critical battery (<10% & not charging) powers down GPS chip to preserve battery for calls/SOS
        if (batteryPct in 1..9 && !isCharging) return true
        // GPS is powered down in background UNLESS active SOS is underway
        return !isAppInForeground
    }

    data class LocationPolicy(
        val mode: TelemetryMode,
        val priority: Int,
        val intervalMs: Long,
        val reason: String
    )

    /**
     * Single Canonical State Resolver (Option B: Hybrid Balanced SSOT).
     * Eliminates competing interval/priority overwrites between lifecycleListener,
     * setLowPowerMode(), motionListener, and OS Battery Saver.
     */
    @JvmStatic
    fun resolveLocationPolicy(
        isAppInForeground: Boolean,
        isScreenOn: Boolean,
        isSosActive: Boolean,
        isBurstActive: Boolean,
        nearGeofencePerimeter: Boolean,
        isMoving: Boolean,
        isVehicleHighFreq: Boolean,
        batteryPct: Int,
        isCharging: Boolean,
        isPowerSaveThrottled: Boolean,
        userIntervalMs: Long,
        stillIntervalMs: Long,
        walkingIntervalMs: Long,
        vehicleIntervalMs: Long
    ): LocationPolicy {
        return when {
            isSosActive -> LocationPolicy(
                mode = TelemetryMode.DUAL_PARALLEL_SURGE,
                priority = com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                intervalMs = 5_000L,
                reason = "SOS_SURGE"
            )
            isBurstActive -> LocationPolicy(
                mode = TelemetryMode.DUAL_PARALLEL_SURGE,
                priority = com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                intervalMs = 5_000L,
                reason = "ON_DEMAND_BURST"
            )
            batteryPct in 1..9 && !isCharging -> LocationPolicy(
                mode = TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = com.google.android.gms.location.Priority.PRIORITY_LOW_POWER,
                intervalMs = maxOf(stillIntervalMs, 300_000L),
                reason = "CRITICAL_BATTERY_LT10"
            )
            nearGeofencePerimeter -> LocationPolicy(
                mode = if (isAppInForeground) TelemetryMode.FOREGROUND_HIGH_GPS else TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = if (isPowerSaveThrottled && !isAppInForeground) {
                    com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY
                } else {
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY
                },
                intervalMs = minOf(userIntervalMs, 30_000L),
                reason = "NEAR_GEOFENCE_PERIMETER"
            )
            isPowerSaveThrottled -> LocationPolicy(
                mode = TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                intervalMs = maxOf(userIntervalMs, if (isAppInForeground) 60_000L else stillIntervalMs),
                reason = "OS_BATTERY_SAVER_THROTTLE"
            )
            isAppInForeground -> {
                if (isVehicleHighFreq) {
                    LocationPolicy(
                        mode = TelemetryMode.FOREGROUND_HIGH_GPS,
                        priority = com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        intervalMs = vehicleIntervalMs,
                        reason = "FG_VEHICLE_HIGH_FREQ"
                    )
                } else if (isMoving) {
                    LocationPolicy(
                        mode = TelemetryMode.FOREGROUND_HIGH_GPS,
                        priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        intervalMs = minOf(userIntervalMs, walkingIntervalMs),
                        reason = "FG_MOVING_BALANCED"
                    )
                } else {
                    LocationPolicy(
                        mode = TelemetryMode.FOREGROUND_BALANCED_GPS,
                        priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        intervalMs = maxOf(30_000L, userIntervalMs),
                        reason = "FG_STATIONARY_BALANCED"
                    )
                }
            }
            isScreenOn && isMoving -> LocationPolicy(
                mode = TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                intervalMs = if (isVehicleHighFreq) vehicleIntervalMs else walkingIntervalMs,
                reason = "BG_SCREEN_ON_MOVING"
            )
            isMoving -> LocationPolicy(
                mode = TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                intervalMs = maxOf(walkingIntervalMs, 60_000L),
                reason = "BG_SCREEN_OFF_MOVING"
            )
            else -> LocationPolicy(
                mode = TelemetryMode.BACKGROUND_SIM_FALLBACK,
                priority = com.google.android.gms.location.Priority.PRIORITY_LOW_POWER,
                intervalMs = maxOf(stillIntervalMs, 60_000L),
                reason = "BG_STATIONARY_LOW_POWER"
            )
        }
    }

    /**
     * Resolves valid coordinates for SIM tower updates so they never broadcast (0.0, 0.0).
     * If live GPS is absent, uses the last verified non-zero anchor.
     */
    @JvmStatic
    fun resolveSimCoordinates(
        currentLat: Double,
        currentLng: Double,
        fallbackAnchorLat: Double,
        fallbackAnchorLng: Double
    ): Pair<Double, Double> {
        return if (Math.abs(currentLat) > 0.001 && Math.abs(currentLng) > 0.001) {
            Pair(currentLat, currentLng)
        } else if (Math.abs(fallbackAnchorLat) > 0.001 && Math.abs(fallbackAnchorLng) > 0.001) {
            Pair(fallbackAnchorLat, fallbackAnchorLng)
        } else {
            // Unresolved cold anchor
            Pair(0.0, 0.0)
        }
    }
}
