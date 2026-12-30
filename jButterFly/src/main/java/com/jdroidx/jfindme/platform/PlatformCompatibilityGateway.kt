package com.jdroidx.jfindme.platform

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.jdroidx.jfindme.utils.SystemLogger
import java.util.Locale
import java.util.concurrent.Executors

/**
 * [Variables] appContext, executor, cachedManufacturer, cachedBrand
 * [Constants] TAG = "PlatformCompatGateway", CHANNEL_TRACKING = "tracking_channel_v3"
 * [Dependencies] android.os.Build, android.app.AlarmManager, android.location.Geocoder, androidx.core.content.ContextCompat
 * [Integration Points] TrackingService, SIMTrackingService, WatchdogAlarmReceiver, StealthAlarmSentinelEngine, MapActivity
 *
 * 🌐 PlatformCompatibilityGateway (SSOT Controller)
 * Centralizes and encapsulates 100% of Android OS version differences (Android 8.0 Oreo through Android 16 Baklava)
 * and multi-brand OEM detection. Eliminates scattered raw Build.VERSION.SDK_INT conditionals across the codebase.
 */
object PlatformCompatibilityGateway {

    private const val TAG = "PlatformCompatGateway"
    private val backgroundExecutor = Executors.newSingleThreadExecutor()

    // ─── ANDROID OS API LEVEL FACADES (API 14–36) ───────────────────────────────

    val isIceCreamSandwichOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.ICE_CREAM_SANDWICH // API 14

    val isKitKatOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT // API 19

    val isLollipopOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP // API 21

    val isMarshmallowOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M // API 23

    val isNougatOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N // API 24

    val isOreoOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O // API 26

    val isPieOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P // API 28

    val isQOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q // API 29 (Android 10)

    val isROrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R // API 30 (Android 11)

    val isSnowConeOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S // API 31 (Android 12)

    val isTiramisuOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU // API 33 (Android 13)

    val isUpsideDownCakeOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE // API 34 (Android 14)

    val isVanillaIceCreamOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= 35 // API 35 (Android 15)

    val isBaklavaOrHigher: Boolean
        get() = Build.VERSION.SDK_INT >= 36 // API 36 (Android 16)

    // ─── MULTI-BRAND OEM DETECTION ────────────────────────────────────────────

    val normalizedManufacturer: String by lazy {
        (Build.MANUFACTURER ?: "").lowercase(Locale.ROOT).trim()
    }

    val normalizedBrand: String by lazy {
        (Build.BRAND ?: "").lowercase(Locale.ROOT).trim()
    }

    val isXiaomi: Boolean
        get() = normalizedManufacturer.contains("xiaomi") || normalizedBrand.contains("redmi") || normalizedBrand.contains("poco")

    val isSamsung: Boolean
        get() = normalizedManufacturer.contains("samsung")

    val isVivo: Boolean
        get() = normalizedManufacturer.contains("vivo") || normalizedBrand.contains("iqoo")

    val isOppo: Boolean
        get() = normalizedManufacturer.contains("oppo")

    val isRealme: Boolean
        get() = normalizedManufacturer.contains("realme")

    val isOnePlus: Boolean
        get() = normalizedManufacturer.contains("oneplus")

    val isTranssion: Boolean
        get() = normalizedManufacturer.contains("transsion") || normalizedBrand.contains("infinix") || normalizedBrand.contains("tecno") || normalizedBrand.contains("itel")

    val isHuawei: Boolean
        get() = normalizedManufacturer.contains("huawei")

    val isHonor: Boolean
        get() = normalizedManufacturer.contains("honor") || normalizedBrand.contains("honor")

    val isMotorola: Boolean
        get() = normalizedManufacturer.contains("motorola") || normalizedBrand.contains("moto")

    val isPixel: Boolean
        get() = normalizedManufacturer.contains("google")

    val isSony: Boolean
        get() = normalizedManufacturer.contains("sony")

    val isAsus: Boolean
        get() = normalizedManufacturer.contains("asus")

    val isLenovo: Boolean
        get() = normalizedManufacturer.contains("lenovo")

    val isNokia: Boolean
        get() = normalizedManufacturer.contains("nokia") || normalizedManufacturer.contains("hmd")

    val isMeizu: Boolean
        get() = normalizedManufacturer.contains("meizu") || normalizedBrand.contains("meizu")

    val isZte: Boolean
        get() = normalizedManufacturer.contains("zte") || normalizedBrand.contains("nubia") || normalizedBrand.contains("redmagic")

    val isNothing: Boolean
        get() = normalizedManufacturer.contains("nothing") || normalizedBrand.contains("nothing") || normalizedBrand.contains("cmf")

    /**
     * SSOT aggregate check for OEMs known to enforce proprietary background task killers.
     * Consumed by OEMPowerWhitelistManager so brand detection is never duplicated.
     */
    val isAggressiveOemBrand: Boolean
        get() = isXiaomi || isRealme || isOppo || isOnePlus || isVivo ||
                isHuawei || isHonor || isSamsung || isAsus || isTranssion ||
                isLenovo || isMotorola || isNokia || isSony ||
                isMeizu || isZte || isNothing

    /**
     * Cross-platform check: Returns false on Android runtime, but allows polymorphic routing for remote peer data.
     */
    fun isAppleIOSPeer(platformString: String?): Boolean {
        if (platformString.isNullOrBlank()) return false
        val clean = platformString.lowercase(Locale.ROOT).trim()
        return clean.contains("ios") || clean.contains("apple") || clean.contains("iphone")
    }

    /**
     * Safely registers a BroadcastReceiver across Android versions, enforcing
     * ContextCompat.RECEIVER_NOT_EXPORTED on Android 13+ (API 33+) to prevent SecurityException.
     */
    @JvmStatic
    fun registerReceiverCompat(
        context: Context,
        receiver: android.content.BroadcastReceiver,
        filter: android.content.IntentFilter,
        exported: Boolean = false
    ): Intent? {
        return try {
            val flags = if (exported) ContextCompat.RECEIVER_EXPORTED else ContextCompat.RECEIVER_NOT_EXPORTED
            ContextCompat.registerReceiver(context, receiver, filter, flags)
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to registerReceiverCompat: ${e.message}")
            null
        }
    }

    // ─── FOREGROUND SERVICE POLICY ENFORCEMENT ───────────────────────────────

    /**
     * Safely starts a foreground service respecting Android 8+ requirements
     * and handles Android 12-15 ForegroundServiceStartNotAllowedException via exact alarm fallback.
     */
    @JvmStatic
    fun startForegroundServiceCompat(context: Context, intent: Intent) {
        try {
            if (isOreoOrHigher) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed starting foreground service: ${e.message}", e)
            try {
                val workRequest = androidx.work.OneTimeWorkRequest.Builder(com.jdroidx.jfindme.service.SimForensicWorker::class.java)
                    .build()
                androidx.work.WorkManager.getInstance(context).enqueue(workRequest)
                SystemLogger.i(TAG, "Enqueued WorkManager background fallback.")
            } catch (_: Exception) {}

            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                if (alarmManager != null) {
                    val pFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val restartPending = PendingIntent.getBroadcast(
                        context,
                        9110,
                        Intent(context, com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver::class.java).apply {
                            action = com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver.ACTION_WATCHDOG_HEARTBEAT
                        },
                        pFlags
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        val clockInfo = AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 1500L, restartPending)
                        alarmManager.setAlarmClock(clockInfo, restartPending)
                    } else {
                        scheduleExactAlarmCompat(alarmManager, AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1500L, restartPending, context)
                    }
                    SystemLogger.w(TAG, "FGS start deferred via AlarmClock resurrection pulse (1.5s).")
                }
            } catch (fallbackEx: Exception) {
                SystemLogger.e(TAG, "FGS fallback resurrection failed: ${fallbackEx.message}")
            }
        }
    }

    /**
     * Calls Service.startForeground with foregroundServiceType bitmask on Android 14+ (API 34)
     * to avoid ForegroundServiceStartNotAllowedException / MissingTypeException.
     * Evaluates runtime location permissions so that missing permissions do not crash FGS with location type.
     */
    @JvmStatic
    fun startForegroundCompat(
        service: Service,
        notificationId: Int,
        notification: Notification,
        defaultType: Int = 0
    ) {
        try {
            if (isUpsideDownCakeOrHigher) {
                val hasLocPerm = ContextCompat.checkSelfPermission(
                    service,
                    android.Manifest.permission.ACCESS_FINE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                    service,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                val serviceType = if (defaultType != 0) {
                    defaultType
                } else if (hasLocPerm) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                } else {
                    // Safe fallback for Standby mode when location permission is not yet held
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                }
                service.startForeground(notificationId, notification, serviceType)
                try {
                    service.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("fgs_location_type_degraded", (serviceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) == 0 && hasLocPerm)
                        .apply()
                } catch (_: Exception) {}
            } else {
                service.startForeground(notificationId, notification)
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "startForegroundCompat failure (API ${Build.VERSION.SDK_INT}): ${e.message}", e)
            try {
                if (isUpsideDownCakeOrHigher) {
                    try {
                        service.startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                        service.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean("fgs_location_type_degraded", true)
                            .apply()
                        SystemLogger.w(TAG, "Android 14+ FGS degraded to DATA_SYNC only (LOCATION privilege denied by OS).")
                    } catch (_: Exception) {
                        service.startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST)
                    }
                } else {
                    service.startForeground(notificationId, notification)
                }
            } catch (fallbackEx: Exception) {
                SystemLogger.e(TAG, "Critical startForeground fallback failure: ${fallbackEx.message}", fallbackEx)
            }
        }
    }

    // ─── EXACT ALARM SCHEDULING ENCAPSULATION ─────────────────────────────────

    /**
     * Checks whether the application has permission to schedule exact alarms (Android 12+ API 31).
     */
    @JvmStatic
    fun canScheduleExactAlarmsCompat(context: Context): Boolean {
        if (isSnowConeOrHigher) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            return alarmManager?.canScheduleExactAlarms() ?: true
        }
        return true
    }

    /**
     * Schedules an exact alarm with fallback to inexact windowed alarm if exact alarm permission is revoked.
     */
    @JvmStatic
    fun scheduleExactAlarmCompat(
        alarmManager: AlarmManager,
        alarmType: Int,
        triggerAtMillis: Long,
        operation: PendingIntent,
        context: Context? = null
    ) {
        val canExact = context?.let { canScheduleExactAlarmsCompat(it) } ?: true
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Universal AlarmClock exemption: punches through Doze, App Standby, and OEM background
                // freezers (MIUI/HyperOS, ColorOS/RealmeUI, OxygenOS, OneUI, FuntouchOS, MagicOS, etc.)
                // and grants temporary background FGS-start exemption on Android 12–16+.
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, operation)
                alarmManager.setAlarmClock(clockInfo, operation)
            } else if (canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(alarmType, triggerAtMillis, operation)
            } else if (canExact) {
                alarmManager.setExact(alarmType, triggerAtMillis, operation)
            } else {
                alarmManager.set(alarmType, triggerAtMillis, operation)
            }
        } catch (secEx: Exception) {
            SystemLogger.w(TAG, "AlarmClock scheduling denied. Falling back to exact/standard alarm: ${secEx.message}")
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(alarmType, triggerAtMillis, operation)
                } else {
                    alarmManager.set(alarmType, triggerAtMillis, operation)
                }
            } catch (e: Exception) {
                SystemLogger.e(TAG, "Failed fallback alarm scheduling: ${e.message}", e)
            }
        }
    }

    // ─── NOTIFICATION CHANNEL CREATION ────────────────────────────────────────

    @JvmStatic
    fun createNotificationChannelCompat(
        context: Context,
        channelId: String,
        channelName: String,
        importance: Int = NotificationManager.IMPORTANCE_LOW,
        descriptionText: String? = null
    ) {
        if (isOreoOrHigher) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager != null && notificationManager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(channelId, channelName, importance).apply {
                    description = descriptionText
                    setShowBadge(false)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }

    // ─── ASYNCHRONOUS GEOCODING RESOLUTION ────────────────────────────────────

    @JvmStatic
    fun reverseGeocodeCompat(
        context: Context,
        latitude: Double,
        longitude: Double,
        onResult: (String) -> Unit
    ) {
        resolveAddress(context, latitude, longitude, onResult)
    }

    /**
     * Resolves human-readable address from coordinates with Android 13 (Tiramisu) asynchronous API
     * and backward-compatible thread pool execution for legacy Android versions.
     */
    @JvmStatic
    fun resolveAddress(
        context: Context,
        latitude: Double,
        longitude: Double,
        onResult: (String) -> Unit
    ) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (isTiramisuOrHigher) {
                geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        val formatted = addresses.firstOrNull()?.let { formatAddress(it) } ?: "$latitude, $longitude"
                        onResult(formatted)
                    }

                    override fun onError(errorMessage: String?) {
                        SystemLogger.w(TAG, "Async geocode error: $errorMessage")
                        onResult("$latitude, $longitude")
                    }
                })
            } else {
                backgroundExecutor.execute {
                    try {
                        @Suppress("DEPRECATION")
                        val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                        val formatted = addresses?.firstOrNull()?.let { formatAddress(it) } ?: "$latitude, $longitude"
                        onResult(formatted)
                    } catch (e: Exception) {
                        SystemLogger.w(TAG, "Sync geocode error: ${e.message}")
                        onResult("$latitude, $longitude")
                    }
                }
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Geocoder initialization failure: ${e.message}", e)
            onResult("$latitude, $longitude")
        }
    }

    private fun formatAddress(address: Address): String {
        val sb = StringBuilder()
        for (i in 0..address.maxAddressLineIndex) {
            if (i > 0) sb.append(", ")
            sb.append(address.getAddressLine(i))
        }
        return if (sb.isNotEmpty()) sb.toString() else address.locality ?: "${address.latitude}, ${address.longitude}"
    }

    // ─── NORMALIZED CROSS-PLATFORM PEER SCHEMA ────────────────────────────────

    /**
     * Standardizes device profile across all brands and OS levels.
     */
    @JvmStatic
    fun getNormalizedDeviceInfo(): Map<String, String> {
        return mapOf(
            "manufacturer" to normalizedManufacturer,
            "brand" to normalizedBrand,
            "model" to (Build.MODEL ?: "unknown"),
            "sdk_int" to Build.VERSION.SDK_INT.toString(),
            "os_release" to (Build.VERSION.RELEASE ?: "unknown")
        )
    }

    /**
     * Universal OS-level Location Services check (API 28+ master switch, API <28 provider fallback).
     * Avoids false "GPS off" prompts on Android 12-14 / ColorOS / MIUI when GNSS HAL is dormant or in Battery Saving mode.
     */
    @JvmStatic
    fun isLocationServicesEnabledCompat(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            try {
                lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Standardizes telemetry dictionary across Android and potential iOS/Web peer clients.
     */
    @JvmStatic
    fun normalizePeerPayload(
        platform: String,
        brand: String,
        model: String,
        osVersion: String,
        batteryPct: Int,
        isCharging: Boolean,
        latitude: Double,
        longitude: Double,
        altitude: Double = 0.0,
        speed: Float = 0.0f
    ): Map<String, Any> {
        return mapOf(
            "platform" to platform.lowercase(Locale.ROOT),
            "brand" to brand,
            "device_model" to model,
            "os_version" to osVersion,
            "battery" to batteryPct,
            "charging" to isCharging,
            "latitude" to latitude,
            "longitude" to longitude,
            "altitude" to altitude,
            "speed" to speed,
            "timestamp" to System.currentTimeMillis()
        )
    }
}
