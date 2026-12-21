package com.jdroidx.jfindme.engine.location

import org.json.JSONArray
import org.json.JSONObject

/**
 * 📐 PolygonGeofenceHelper: Multi-Polygon Safe-Zone Architect & Ray-Casting Sentinel.
 * Determines deterministic Point-in-Polygon (PIP) containment using Jordan Curve Theorem ray-casting.
 *
 * [Variables]: pointLat, pointLng, vertices, i, j, intersect
 * [Constants]: MIN_POLYGON_VERTICES = 3
 * [Dependencies]: org.json.JSONArray, org.json.JSONObject
 * [Integration Points]: GeofenceActivity.java, GeofenceHelper.kt, SafeZoneModel.kt, EnterpriseUnitTestSuite.kt
 */
object PolygonGeofenceHelper {

    const val MIN_POLYGON_VERTICES = 3

    data class LatLngPoint(val latitude: Double, val longitude: Double)

    /**
     * Parse polygon points from JSON format: `[{"lat": 18.52, "lng": 73.85}, ...]`
     */
    fun parseVertices(polygonJson: String?): List<LatLngPoint> {
        if (polygonJson.isNullOrBlank()) return emptyList()
        val list = mutableListOf<LatLngPoint>()
        try {
            val array = JSONArray(polygonJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val lat = obj.optDouble("lat", obj.optDouble("latitude", 0.0))
                val lng = obj.optDouble("lng", obj.optDouble("longitude", 0.0))
                list.add(LatLngPoint(lat, lng))
            }
        } catch (e: Exception) {
            // fallback for malformed JSON
        }
        return list
    }

    /**
     * Ray-Casting Algorithm: Determines if (lat, lng) is inside the polygon.
     */
    fun isPointInPolygon(pointLat: Double, pointLng: Double, vertices: List<LatLngPoint>): Boolean {
        if (vertices.size < MIN_POLYGON_VERTICES) return false

        var inside = false
        var j = vertices.size - 1

        for (i in vertices.indices) {
            val xi = vertices[i].longitude
            val yi = vertices[i].latitude
            val xj = vertices[j].longitude
            val yj = vertices[j].latitude

            val intersect = ((yi > pointLat) != (yj > pointLat)) &&
                    (pointLng < (xj - xi) * (pointLat - yi) / (yj - yi) + xi)

            if (intersect) {
                inside = !inside
            }
            j = i
        }

        return inside
    }

    // [Variables] pointLat, pointLng, vertices, minDist, results, j | [Constants] MIN_POLYGON_VERTICES | [Dependencies] Location.distanceBetween | [Integration Points] TrackingService, GisSpatialEngine
    /**
     * Compute approximate minimum distance in meters from (pointLat, pointLng) to the polygon boundary vertices/edges.
     * Used by Safe-Zone Dwell Battery Relaxation to determine proximity to boundary perimeter.
     */
    fun minDistanceToEdgesMeters(pointLat: Double, pointLng: Double, vertices: List<LatLngPoint>): Double {
        if (vertices.size < MIN_POLYGON_VERTICES) return Double.MAX_VALUE
        var minDist = Double.MAX_VALUE
        val results = FloatArray(1)
        val cosLat = kotlin.math.cos(Math.toRadians(pointLat)).coerceAtLeast(0.01)
        val metersPerDegLat = 111_320.0
        val metersPerDegLng = 111_320.0 * cosLat
        var j = vertices.size - 1
        for (i in vertices.indices) {
            val a = vertices[j]
            val b = vertices[i]
            val ax = (a.longitude - pointLng) * metersPerDegLng
            val ay = (a.latitude - pointLat) * metersPerDegLat
            val bx = (b.longitude - pointLng) * metersPerDegLng
            val by = (b.latitude - pointLat) * metersPerDegLat
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq > 1e-9) (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0) else 0.0
            val projLat = a.latitude + t * (b.latitude - a.latitude)
            val projLng = a.longitude + t * (b.longitude - a.longitude)
            android.location.Location.distanceBetween(pointLat, pointLng, projLat, projLng, results)
            if (results[0] < minDist) {
                minDist = results[0].toDouble()
            }
            j = i
        }
        return minDist
    }

    /**
     * Serialize vertices to compact JSON.
     */
    fun serializeVertices(points: List<LatLngPoint>): String {
        val array = JSONArray()
        for (p in points) {
            val obj = JSONObject()
            obj.put("lat", p.latitude)
            obj.put("lng", p.longitude)
            array.put(obj)
        }
        return array.toString()
    }
}

