package com.jdroidx.jfindme.engine.location

import com.google.android.gms.maps.model.LatLng
import com.jdroidx.jfindme.data.model.SafeZoneModel
import org.json.JSONArray
import java.util.Calendar
import kotlin.math.*

/**
 * 🗺️ GisSpatialEngine: High-Precision Spatial Math, Geofencing & Telemetry Throttler
 * Governs Agent 6 & 7 spatial and performance operations.
 */
object GisSpatialEngine {

    private const val EARTH_RADIUS_METERS = 6371000.0

    /**
     * Calculates great-circle distance between two coordinates in meters (Haversine formula).
     * Delegated to SpatialMathUtil for enterprise OOPS deduplication.
     */
    @JvmStatic
    fun computeHaversineDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        return com.jdroidx.jfindme.utils.SpatialMathUtil.computeDistanceBetween(lat1, lon1, lat2, lon2)
    }

    /**
     * Calculates initial compass bearing in degrees (0° - 360°) from point A to point B.
     */
    @JvmStatic
    fun computeBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val lambdaDiff = Math.toRadians(lon2 - lon1)

        val y = sin(lambdaDiff) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(lambdaDiff)
        val theta = atan2(y, x)
        val bearing = (Math.toDegrees(theta) + 360) % 360
        return bearing.toFloat()
    }

    /**
     * Normalizes polygon vertex order to counter-clockwise (CCW) for consistent ray-casting.
     * Ensures correct point-in-polygon detection regardless of drawing direction.
     */
    @JvmStatic
    fun normalizePolygonOrientation(polygon: List<LatLng>): List<LatLng> {
        if (polygon.size < 3) return polygon
        
        // Calculate signed area using shoelace formula
        var area = 0.0
        val n = polygon.size
        for (i in 0 until n) {
            val current = polygon[i]
            val next = polygon[(i + 1) % n]
            area += (next.longitude - current.longitude) * (next.latitude + current.latitude)
        }
        
        // If area is negative, polygon is clockwise - reverse it
        return if (area < 0) {
            polygon.reversed()
        } else {
            polygon
        }
    }

    /**
     * Ray-Casting algorithm to determine if a point is inside a polygon boundary.
     * Automatically normalizes polygon orientation for consistent results.
     */
    @JvmStatic
    fun isPointInPolygon(point: LatLng, polygon: List<LatLng>): Boolean {
        if (polygon.size < 3) return false
        
        // Normalize to ensure consistent winding order
        val normalized = normalizePolygonOrientation(polygon)
        
        var inside = false
        val n = normalized.size
        var j = n - 1

        for (i in 0 until n) {
            val pi = normalized[i]
            val pj = normalized[j]

            if ((pi.longitude > point.longitude) != (pj.longitude > point.longitude) &&
                (point.latitude < (pj.latitude - pi.latitude) * (point.longitude - pi.longitude) / (pj.longitude - pi.longitude) + pi.latitude)
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    /**
     * Parses JSON string into a list of LatLng vertices.
     */
    @JvmStatic
    fun parsePolygonJson(jsonString: String?): List<LatLng> {
        val list = mutableListOf<LatLng>()
        if (jsonString.isNullOrBlank()) return list
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val lat = obj.optDouble("lat", obj.optDouble("latitude", 0.0))
                val lng = obj.optDouble("lng", obj.optDouble("longitude", 0.0))
                if (lat != 0.0 || lng != 0.0) {
                    list.add(LatLng(lat, lng))
                }
            }
        } catch (e: Exception) { }
        return list
    }

    /**
     * Checks if a SafeZone is currently active based on its time-window schedule.
     */
    @JvmStatic
    fun isSafeZoneInSchedule(safeZone: SafeZoneModel, calendar: Calendar = Calendar.getInstance()): Boolean {
        if (!safeZone.isZoneActive) return false

        // Check Active Days (supports 0-indexed Monday: 0=Mon..6=Sun, 0-indexed Sunday: 0=Sun..6=Sat, and 1-indexed Calendar: 1=Sun..7=Sat)
        val daysStr = safeZone.activeDays.trim()
        if (daysStr.isNotEmpty() && daysStr != "ALL" && !daysStr.contains("1,2,3,4,5,6,0") && !daysStr.contains("0,1,2,3,4,5,6")) {
            val calDay = calendar.get(Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon... 7=Sat
            val dayIdx0 = (calDay + 5) % 7 // 0=Mon, 1=Tue... 6=Sun (GeofenceActivity standard)
            val dayIdxSunday0 = calDay - 1 // 0=Sun, 1=Mon... 6=Sat
            val activeDaysList = daysStr.split(",").mapNotNull { it.trim().toIntOrNull() }
            val isDayActive = activeDaysList.contains(calDay) ||
                              activeDaysList.contains(dayIdx0) ||
                              activeDaysList.contains(dayIdxSunday0)
            if (!isDayActive) {
                return false
            }
        }

        // Check Time Window (startTime / endTime format e.g. 800 for 08:00 AM, 1500 for 03:00 PM)
        val currentHourMinute = calendar.get(Calendar.HOUR_OF_DAY) * 100 + calendar.get(Calendar.MINUTE)
        if (safeZone.startTime != 0 || safeZone.endTime != 2359) {
            if (safeZone.startTime <= safeZone.endTime) {
                // Standard daytime window (e.g. 0800 to 1800)
                if (currentHourMinute < safeZone.startTime || currentHourMinute > safeZone.endTime) {
                    return false
                }
            } else {
                // 🌙 Overnight midnight crossover window (e.g. 2200 to 0600)
                if (currentHourMinute < safeZone.startTime && currentHourMinute > safeZone.endTime) {
                    return false
                }
            }
        }

        return true
    }

    /**
     * Determines whether the node is currently inside the SafeZone (circular or polygon).
     */
    @JvmStatic
    fun isLocationInsideSafeZone(lat: Double, lng: Double, safeZone: SafeZoneModel): Boolean {
        if (safeZone.isPolygon) {
            val polygon = parsePolygonJson(safeZone.polygonPointsJson)
            if (polygon.size >= 3) {
                return isPointInPolygon(LatLng(lat, lng), polygon)
            }
        }
        // Fallback to circular radius
        val dist = computeHaversineDistance(lat, lng, safeZone.lat, safeZone.lng)
        return dist <= safeZone.radius
    }

    /**
     * [Variables] context, isSosActive, speedMps, batteryPct, isCharging, isStationary, vehicleInterval, walkingInterval, stillInterval, lowBatThreshold, baseInterval | [Constants] None | [Dependencies] RegistryManager | [Integration Points] TrackingService, SettingsActivity
     * Computes the adaptive telemetry polling interval in milliseconds using configured user and system settings.
     */
    @JvmStatic
    @JvmOverloads
    fun computeAdaptivePollingInterval(
        isSosActive: Boolean,
        speedMps: Float,
        batteryPct: Int,
        isCharging: Boolean,
        isStationary: Boolean,
        context: android.content.Context? = null,
        isSafeZoneDwell: Boolean = false
    ): Long {
        if (isSosActive) return 1000L // 1 sec emergency stream
        
        val ctx = context ?: com.jdroidx.jfindme.JFindMeApplication.getContext()
        val lowBatThreshold = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.getLowBatteryThreshold(ctx) else 20
        val vehicleInterval = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.getMotionVehicleIntervalMs(ctx) else 10000L
        val walkingInterval = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.getMotionWalkingIntervalMs(ctx) else 20000L
        val stillInterval = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.getMotionStillIntervalMs(ctx) else 300000L
        val baseInterval = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.getTrackingInterval(ctx) else 15000L

        // 🔋 Critical Battery Preservation Guardrail (<10% & Not Charging): Extends to 15-min emergency guard
        if (batteryPct in 1..9 && !isCharging) {
            return maxOf(stillInterval, 900000L)
        }

        // 🔋 Dynamic Battery Guardrail: Disables aggressive GPS when battery falls below configured threshold
        if (batteryPct in 1..lowBatThreshold && !isCharging) {
            return maxOf(stillInterval, 600000L) // Minimum 10 min low-battery guard
        }

        // 🔋 Pre-critical Battery Guardrail (Low battery threshold + 10%) OR OS Battery Saver Mode
        val isOsPowerSave = try {
            (ctx?.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode == true
        } catch (_: Exception) { false }
        if ((isOsPowerSave || batteryPct in (lowBatThreshold + 1)..(lowBatThreshold + 10)) && !isCharging) {
            return maxOf(walkingInterval * 2, 60000L) // 60s conservative power mode
        }

        // 🛡️ Safe-Zone Dwell Relaxation: When resting deep inside a safe zone (>150m from border), relax to 300s
        if (isSafeZoneDwell && !isSosActive) {
            val dwellRelaxEnabled = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.isSafeZoneDwellRelaxationEnabled(ctx) else true
            if (dwellRelaxEnabled) {
                return stillInterval
            }
        }

        if (isStationary && speedMps < 0.5f) return stillInterval
        if (speedMps > 5.5f) {
            // [Variables] highFreqEnabled | [Constants] KEY_IN_VEHICLE_HIGH_FREQUENCY | [Dependencies] RegistryManager | [Integration Points] LocationEngine, TrackingService, SettingsActivity
            val highFreqEnabled = if (ctx != null) com.jdroidx.jfindme.utils.RegistryManager.isInVehicleHighFrequencyEnabled(ctx) else false
            return if (highFreqEnabled) vehicleInterval else maxOf(stillInterval, baseInterval)
        }
        if (speedMps > 1.2f) return walkingInterval // Pedestrian motion (approx 4.3 km/h - 20 km/h)
        return baseInterval
    }
}
