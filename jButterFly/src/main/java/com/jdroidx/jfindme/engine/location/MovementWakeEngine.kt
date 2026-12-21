package com.jdroidx.jfindme.engine.location

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager
import com.jdroidx.jfindme.receiver.GeofenceBroadcastReceiver
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ============================================================================
 * [Variables]          : isArmed, listeners
 * [Constants]          : TAG, MOVEMENT_WAKE_GEOFENCE_ID, MOVEMENT_WAKE_RADIUS_METERS
 * [Dependencies]       : LocationServices, GeofenceBroadcastReceiver, RegistryManager, ProfilePermissionsManager
 * [Integration Points] : LocationEngine, GeofenceBroadcastReceiver
 * ============================================================================
 * MovementWakeEngine: Stationary Geofence-Wake Controller (Life360 v26.47.0 pattern).
 * Arms a lightweight Play Services exit geofence when the device becomes STILL,
 * allowing GPS polling to sleep without losing instant wake-on-movement.
 */
object MovementWakeEngine {

    private const val TAG = "MovementWakeEngine"
    const val MOVEMENT_WAKE_GEOFENCE_ID = "__JFINDME_MOVEMENT_WAKE__"
    private const val MOVEMENT_WAKE_RADIUS_METERS = 75f
    private const val REQUEST_CODE = 8842

    @Volatile
    private var isArmed = false
    private val listeners = CopyOnWriteArrayList<(Location?) -> Unit>()

    fun addWakeListener(listener: (Location?) -> Unit) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun removeWakeListener(listener: (Location?) -> Unit) {
        listeners.remove(listener)
    }

    fun isMovementWakeArmed(): Boolean = isArmed

    private fun getGeofencePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
    }

    @SuppressLint("MissingPermission")
    fun armIfStationary(context: Context) {
        val appContext = context.applicationContext ?: context
        if (isArmed) return
        if (!TacticalSensorEngine.checkGmsAvailability(appContext)) return
        if (!ProfilePermissionsManager.hasPreciseLocationPermission(appContext) ||
            !ProfilePermissionsManager.isBackgroundLocationGranted(appContext)) return

        val lat = RegistryManager.getLastKnownLatitude(appContext)
        val lng = RegistryManager.getLastKnownLongitude(appContext)
        if (lat == 0.0 && lng == 0.0) return

        try {
            val geofence = Geofence.Builder()
                .setRequestId(MOVEMENT_WAKE_GEOFENCE_ID)
                .setCircularRegion(lat, lng, MOVEMENT_WAKE_RADIUS_METERS)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_EXIT)
                .build()

            val request = GeofencingRequest.Builder()
                .setInitialTrigger(0)
                .addGeofence(geofence)
                .build()

            LocationServices.getGeofencingClient(appContext)
                .addGeofences(request, getGeofencePendingIntent(appContext))
                .addOnSuccessListener {
                    isArmed = true
                    SystemLogger.i(TAG, "Stationary MovementWake geofence armed (${MOVEMENT_WAKE_RADIUS_METERS}m at $lat,$lng).")
                }
                .addOnFailureListener { e ->
                    SystemLogger.w(TAG, "MovementWake arm deferred: ${e.message}")
                }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "MovementWake arm error: ${e.message}")
        }
    }

    fun disarm(context: Context) {
        val appContext = context.applicationContext ?: context
        if (!isArmed) return
        try {
            LocationServices.getGeofencingClient(appContext)
                .removeGeofences(listOf(MOVEMENT_WAKE_GEOFENCE_ID))
                .addOnCompleteListener {
                    isArmed = false
                    SystemLogger.d(TAG, "MovementWake geofence disarmed.")
                }
        } catch (e: Exception) {
            isArmed = false
            SystemLogger.w(TAG, "MovementWake disarm error: ${e.message}")
        }
    }

    fun onMovementWakeExit(context: Context, triggeringLocation: Location?) {
        SystemLogger.i(TAG, "MovementWake EXIT triggered! Waking active location tracking.")
        disarm(context)
        listeners.forEach { listener ->
            try {
                listener(triggeringLocation)
            } catch (e: Exception) {
                SystemLogger.e(TAG, "MovementWake listener error: ${e.message}")
            }
        }
    }
}
