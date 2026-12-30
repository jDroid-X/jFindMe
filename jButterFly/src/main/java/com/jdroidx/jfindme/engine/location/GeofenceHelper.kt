package com.jdroidx.jfindme.engine.location

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.jdroidx.jfindme.receiver.GeofenceBroadcastReceiver
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * GeofenceHelper: Orchestrates Google Geofencing API registrations.
 * Level 4: Spatial Interaction Engine.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "GeofenceHelper"
 * [Dependencies]       : PendingIntent, Context, Intent
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
class GeofenceHelper(private val context: Context) {
    private val TAG = "GeofenceHelper"
    private val geofencingClient = LocationServices.getGeofencingClient(context)

    data class ReadinessReport(
        val hasFineLocation: Boolean,
        val hasBackgroundLocation: Boolean,
        val hasNotifications: Boolean,
        val isBatteryOptimizationIgnored: Boolean,
        val pendingSyncCount: Int
    ) {
        val isFullyReady: Boolean
            get() = hasFineLocation && hasBackgroundLocation && hasNotifications && isBatteryOptimizationIgnored

        fun buildSummary(): String {
            val missing = mutableListOf<String>()
            if (!hasFineLocation) missing.add("Precise Location")
            if (!hasBackgroundLocation) missing.add("Background Location (Allow all the time)")
            if (!hasNotifications) missing.add("Notifications")
            if (!isBatteryOptimizationIgnored) missing.add("Unrestricted Battery")
            return if (missing.isEmpty()) {
                "All SafeZone gates ready (Pending queue: $pendingSyncCount)"
            } else {
                "Action recommended: ${missing.joinToString(" · ")}"
            }
        }
    }

    companion object {
        @Volatile private var warnedBgLocation = false
        private const val PREF_REGISTERED_GEOFENCE_IDS = "pref_registered_geofence_ids"
        private const val NULL_ISLAND_EPSILON = 0.0001

        /**
         * SSOT hardware request ID builder: keeps zoneId___identity consistent across all callers.
         */
        @JvmStatic
        fun buildHardwareRequestId(zoneId: String, identity: String?): String {
            val cleanZone = zoneId.trim()
            val cleanId = identity?.trim().orEmpty()
            return if (cleanId.isNotEmpty() && !cleanId.equals("ALL CONNECTED DEVICES", ignoreCase = true)) {
                "${cleanZone}___${cleanId}"
            } else {
                cleanZone
            }
        }

        /**
         * SSOT coordinate & accuracy gate for both hardware and software geofence evaluation.
         * Rejects NaN/Infinite, Null-Island (0,0), and fixes coarser than RegistryManager threshold.
         */
        @JvmStatic
        fun isLocationValidForGeofence(
            context: Context,
            lat: Double,
            lng: Double,
            accuracyMeters: Float?
        ): Boolean {
            if (lat.isNaN() || lng.isNaN() || lat.isInfinite() || lng.isInfinite()) return false
            if (kotlin.math.abs(lat) < NULL_ISLAND_EPSILON && kotlin.math.abs(lng) < NULL_ISLAND_EPSILON) return false
            if (accuracyMeters != null && accuracyMeters > 0f) {
                val maxAcc = com.jdroidx.jfindme.utils.RegistryManager.getGeofenceMaxAccuracyMeters(context)
                if (accuracyMeters > maxAcc) return false
            }
            return true
        }

        @JvmStatic
        fun evaluatePreFlightReadiness(context: Context): ReadinessReport {
            val hasFine = ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val hasBg = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else true
            val hasNotif = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else true
            val batIgnored = com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager
                .isBatteryOptimizationIgnored(context)
            val pending = try {
                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).getPendingSyncCount()
            } catch (_: Exception) { 0 }
            return ReadinessReport(hasFine, hasBg, hasNotif, batIgnored, pending)
        }
    }

    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    /**
     * [Variables]          : id, lat, lng, radius, dwellMinutes, effectiveRadius, geofence, request
     * [Constants]          : TAG, MIN_RADIUS_METERS = 50f, DEFAULT_RADIUS_METERS = 100f, BATTERY_RESPONSIVENESS_MS = 60_000
     * [Dependencies]       : Geofence, GeofencingRequest, LocationServices
     * [Integration Points] : GeofenceBroadcastReceiver, SafeZoneTable
     */
    @JvmOverloads
    fun addGeofence(id: String, lat: Double, lng: Double, radius: Float, dwellMinutes: Int = 0, initialTriggerEnter: Boolean = true) {
        // Permission check before registration — show feedback to user
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasFineLocation) {
            SystemLogger.w(TAG, "addGeofence: ACCESS_FINE_LOCATION not granted, skipping $id")
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(
                    context.applicationContext,
                    "Location permission required to set geofence",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val hasBgLocation = ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasBgLocation) {
                SystemLogger.w(TAG, "addGeofence: ACCESS_BACKGROUND_LOCATION not granted ('Allow all the time' required on Android 10+) for $id")
                if (!warnedBgLocation) {
                    warnedBgLocation = true
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        android.widget.Toast.makeText(
                            context.applicationContext,
                            "Enable 'Allow all the time' Location for background Safe Zone alerts",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val hasNotifPerm = ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasNotifPerm) {
                SystemLogger.w(TAG, "addGeofence: POST_NOTIFICATIONS not granted on Android 13+; OS alerts may be hidden")
            }
        }
        val minRadius = com.jdroidx.jfindme.utils.RegistryManager.getMinGeofenceRadius(context)
        val defaultRadius = com.jdroidx.jfindme.utils.RegistryManager.getDefaultSafeZoneRadiusMeters(context).toFloat()
        val effectiveRadius = if (radius >= minRadius) radius else defaultRadius
        val responsivenessMs = com.jdroidx.jfindme.utils.RegistryManager.getGeofenceResponsivenessMs(context).toInt()
        val transitionTypes = if (dwellMinutes > 0) {
            Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT or Geofence.GEOFENCE_TRANSITION_DWELL
        } else {
            Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT
        }
        val geofenceBuilder = Geofence.Builder()
            .setRequestId(id)
            .setCircularRegion(lat, lng, effectiveRadius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(transitionTypes)
            .setNotificationResponsiveness(responsivenessMs) // Dynamic OS batching window from Settings
        if (dwellMinutes > 0) {
            geofenceBuilder.setLoiteringDelay(dwellMinutes * 60_000)
        }
        val geofence = geofenceBuilder.build()

        val requestBuilder = GeofencingRequest.Builder()
            .setInitialTrigger(if (initialTriggerEnter) GeofencingRequest.INITIAL_TRIGGER_ENTER else 0)
            .addGeofence(geofence)
        val request = requestBuilder.build()

        try {
            geofencingClient.addGeofences(request, geofencePendingIntent).run {
                addOnSuccessListener {
                    SystemLogger.i(TAG, "Geofence Added: $id at $lat, $lng")
                }
                addOnFailureListener {
                    SystemLogger.e(TAG, "Failed to add geofence: $id", it)
                }
            }
        } catch (e: SecurityException) {
            SystemLogger.e(TAG, "Permission missing for Geofencing", e)
        }
    }

    fun removeGeofence(id: String) {
        try {
            geofencingClient.removeGeofences(listOf(id)).run {
                addOnSuccessListener { SystemLogger.i(TAG, "Geofence Removed: $id") }
                addOnFailureListener { SystemLogger.w(TAG, "Failed to remove geofence: $id") }
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "removeGeofence exception: ${e.message}")
        }
    }

    /**
     * Closed-loop Start -> End -> Start reconciler:
     * Diffs currently desired hardware geofences against locally tracked IDs,
     * unregisters orphaned/paused/archived/unassigned zones, and registers active ones.
     */
    fun syncRegisteredGeofences(
        activeZones: List<com.jdroidx.jfindme.data.model.SafeZoneModel>,
        identity: String?,
        initialTriggerEnter: Boolean = true
    ) {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val prevIds = prefs.getStringSet(PREF_REGISTERED_GEOFENCE_IDS, emptySet())?.toSet() ?: emptySet()
        val desiredIds = mutableSetOf<String>()

        for (zone in activeZones) {
            if (!zone.isZoneActive) {
                SystemLogger.i(TAG, "syncRegisteredGeofences: Zone ${zone.zoneId} paused (isZoneActive=false) — registering for silent Inbox/Live Map logging (G6).")
            }
            if (!isLocationValidForGeofence(context, zone.lat, zone.lng, null)) {
                SystemLogger.w(TAG, "syncRegisteredGeofences: Skipping invalid zone coordinates for ${zone.zoneId} (${zone.lat}, ${zone.lng})")
                continue
            }
            val reqId = buildHardwareRequestId(zone.zoneId, identity)
            desiredIds.add(reqId)
            addGeofence(reqId, zone.lat, zone.lng, zone.radius.toFloat(), zone.dwellThresholdMinutes, initialTriggerEnter)
        }

        val toRemove = prevIds.filter { it !in desiredIds }
        if (toRemove.isNotEmpty()) {
            try {
                geofencingClient.removeGeofences(toRemove).run {
                    addOnSuccessListener { SystemLogger.i(TAG, "Closed-loop removed ${toRemove.size} stale geofences") }
                    addOnFailureListener { SystemLogger.w(TAG, "Failed batch geofence removal: ${it.message}") }
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "syncRegisteredGeofences remove exception: ${e.message}")
            }
        }
        prefs.edit().putStringSet(PREF_REGISTERED_GEOFENCE_IDS, desiredIds).apply()
    }
}
