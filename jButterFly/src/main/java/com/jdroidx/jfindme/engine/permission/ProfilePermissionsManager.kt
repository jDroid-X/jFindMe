package com.jdroidx.jfindme.engine.permission

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.jdroidx.jfindme.data.model.AclPermissionState
import com.jdroidx.jfindme.data.model.ProfileAclDossier
import com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager

/**
 * [Variables] context, activity, missingPerms, powerManager, notifManager, alarmManager, dossier, spec
 * [Constants] RC_MANDATORY_BATCH = 999, RC_CAMERA = 1003, RC_BACKGROUND_LOC = 1004, RC_SINGLE_GATE = 1201, PREF_REGISTRY = "system_registry"
 * [Dependencies] ContextCompat, ActivityCompat, PowerManager, NotificationManager, AlarmManager, ProfileAclDossier, OEMPowerWhitelistManager
 * [Integration Points] SettingsActivity.java, ProfileActivity.java, PersonDetailsActivity.java, MapActivity.java, PrivacyActivity.java, ProfileViewModel.kt, TrackingService.kt
 *
 * 🛡️ Enterprise Profile Permissions & Access Control Manager (SSOT)
 * Coordinates ALL Android OS runtime permissions, special system gates (Doze bypass, Exact Alarms, DND override, Unknown Sources),
 * OEM background shields across 15+ brands, and 7 in-app Profile ACLs across Android 8 through Android 15+.
 */
object ProfilePermissionsManager {

    const val RC_MANDATORY_BATCH = 999
    const val RC_CAMERA = 1003
    const val RC_BACKGROUND_LOC = 1004
    const val RC_SINGLE_GATE = 1201
    private const val PREF_REGISTRY = "system_registry"
    const val PREF_SOFT_DISABLE_PREFIX = "perm_gate_soft_disabled_"
    private const val PREF_OPTIONAL_FEATURE_PREFIX = "perm_opt_enabled_"
    const val PREF_CUSTOM_PROFILE_OVERRIDE = "pref_custom_permission_override"

    // Canonical Gate Identifiers
    const val GATE_FINE_LOCATION = "gate_fine_location"
    const val GATE_COARSE_LOCATION = "gate_coarse_location"
    const val GATE_PHONE_STATE = "gate_phone_state"
    const val GATE_NOTIFICATIONS = "gate_notifications"
    const val GATE_BACKGROUND_LOCATION = "gate_background_location"
    const val GATE_BATTERY_DOZE = "gate_battery_doze"
    const val GATE_EXACT_ALARM = "gate_exact_alarm"
    const val GATE_OEM_AUTOSTART = "gate_oem_autostart"
    const val GATE_ACTIVITY_RECOGNITION = "gate_activity_recognition"
    const val GATE_CAMERA = "gate_camera"
    const val GATE_MEDIA_STORAGE = "gate_media_storage"
    const val GATE_BLUETOOTH_MESH = "gate_bluetooth_mesh"
    const val GATE_DND_OVERRIDE = "gate_dnd_override"
    const val GATE_INSTALL_PACKAGES = "gate_install_packages"
    const val GATE_BIOMETRIC_HW = "gate_biometric_hw"

    // ACL Gate Identifiers (Synced 1:1 with ProfileAclDossier SSOT)
    const val ACL_LIVE_TRACKING = "acl_live_tracking"
    const val ACL_HISTORY_AUDIT = "acl_history_audit"
    const val ACL_GEOFENCE = "acl_geofence"
    const val ACL_ADMIN = "acl_admin"
    const val ACL_GHOST_OVERRIDE = "acl_ghost_override"
    const val ACL_BIOMETRICS = "acl_biometrics"
    const val ACL_CLOUD_SYNC = "cloud_sync_enabled"

    enum class PermissionTier {
        MANDATORY,
        BACKGROUND_OEM,
        OPTIONAL,
        IN_APP_ACL
    }

    enum class UserFacingTier {
        ESSENTIAL_MANDATORY,       // 🔒 Must Stay ON (Cannot be turned off in-app)
        BACKGROUND_PROTECTION,     // 🛡️ Background Tracking (Can turn off with warning)
        SAFETY_RECOMMENDED,        // ⭐ Recommended Safety (ON by default)
        EXTRA_FEATURES             // ✨ Extra Features (Turn ON when you need them)
    }

    data class PermissionGateSpec(
        val key: String,
        val title: String,
        val badge: String,
        val description: String,
        val tier: PermissionTier,
        val isMandatory: Boolean
    )

    private val ALL_SPECS: List<PermissionGateSpec> = listOf(
        // Tier 1: Essential App Requirements (Must stay ON for basic app operation)
        PermissionGateSpec(
            GATE_COARSE_LOCATION,
            "Approximate Location",
            "ESSENTIAL",
            "Shows your general area on the map without draining your battery",
            PermissionTier.MANDATORY,
            true
        ),
        PermissionGateSpec(
            GATE_PHONE_STATE,
            "Phone & Mobile Network",
            "ESSENTIAL",
            "Helps find your phone using cell towers when GPS is off",
            PermissionTier.MANDATORY,
            true
        ),

        // Tier 2: 24/7 Background Protection (Keep ON so app works when phone is locked)
        PermissionGateSpec(
            GATE_NOTIFICATIONS,
            "Stay-Alive Notifications",
            "BACKGROUND",
            "Keeps jFindMe running in the background so your location updates",
            PermissionTier.MANDATORY,
            true
        ),
        PermissionGateSpec(
            GATE_BACKGROUND_LOCATION,
            "Always-On Location",
            "BACKGROUND",
            "Lets your family find you even when your screen is locked or app is closed",
            PermissionTier.BACKGROUND_OEM,
            true
        ),
        PermissionGateSpec(
            GATE_BATTERY_DOZE,
            "Battery Saver Exemption",
            "BACKGROUND",
            "Stops your phone from putting jFindMe to sleep when battery is low",
            PermissionTier.BACKGROUND_OEM,
            true
        ),
        PermissionGateSpec(
            GATE_EXACT_ALARM,
            "Timely Location Alarms",
            "BACKGROUND",
            "Wakes up the app on time to send regular location updates",
            PermissionTier.BACKGROUND_OEM,
            true
        ),
        PermissionGateSpec(
            GATE_OEM_AUTOSTART,
            "Clean-Up App Protection",
            "BACKGROUND",
            "Prevents Xiaomi, Samsung, and other phone cleaner apps from closing jFindMe",
            PermissionTier.BACKGROUND_OEM,
            true
        ),

        // Tier 3: Recommended Safety Features (ON by default in recommended profile)
        PermissionGateSpec(
            ACL_LIVE_TRACKING,
            "Live Location Sharing",
            "RECOMMENDED",
            "Lets your family and trusted friends see where you are right now",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            ACL_HISTORY_AUDIT,
            "Travel & Place History",
            "RECOMMENDED",
            "Saves places you visited so you can view your past travel routes",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            ACL_GEOFENCE,
            "Safe Zone Alerts",
            "RECOMMENDED",
            "Notifies your family when you arrive at or leave home, school, or work",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            ACL_GHOST_OVERRIDE,
            "Emergency SOS Sharing",
            "RECOMMENDED",
            "Shares your location during an emergency SOS even if sharing was turned off",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            ACL_CLOUD_SYNC,
            "Cloud Backup & Sync",
            "RECOMMENDED",
            "Safely backs up your places and alerts so you never lose them",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            GATE_ACTIVITY_RECOGNITION,
            "Movement & Activity Sensor",
            "RECOMMENDED",
            "Knows when you are walking, in a car, or resting to save battery",
            PermissionTier.OPTIONAL,
            false
        ),

        // Tier 4: Extra Features (Turn ON when you need them)
        PermissionGateSpec(
            GATE_FINE_LOCATION,
            "High-Accuracy GPS (Driving)",
            "OPTIONAL",
            "Pinpoints your exact spot on the road while driving in a vehicle",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_BLUETOOTH_MESH,
            "Nearby Friends (Bluetooth)",
            "OPTIONAL",
            "Finds friends nearby even when you don't have an internet connection",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_CAMERA,
            "Camera",
            "OPTIONAL",
            "Take profile pictures and scan friend QR codes to connect easily",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_MEDIA_STORAGE,
            "Photos & Media Gallery",
            "OPTIONAL",
            "Choose your profile picture from your phone's photo album",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_DND_OVERRIDE,
            "Emergency Siren Sound",
            "OPTIONAL",
            "Plays a loud sound to find your lost phone even if on Silent (${Manifest.permission.ACCESS_NOTIFICATION_POLICY})",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_INSTALL_PACKAGES,
            "Automatic App Updates",
            "OPTIONAL",
            "Installs new security updates smoothly without extra steps",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            GATE_BIOMETRIC_HW,
            "Fingerprint & Face Unlock",
            "OPTIONAL",
            "Locks the app with your fingerprint or face for extra privacy",
            PermissionTier.OPTIONAL,
            false
        ),
        PermissionGateSpec(
            ACL_BIOMETRICS,
            "Lock Settings with Fingerprint",
            "OPTIONAL",
            "Requires your fingerprint before anyone can change your security settings",
            PermissionTier.IN_APP_ACL,
            false
        ),
        PermissionGateSpec(
            ACL_ADMIN,
            "Family Group Admin",
            "OPTIONAL",
            "Lets you manage group members and ring their phones during an emergency",
            PermissionTier.IN_APP_ACL,
            false
        )
    )

    @JvmStatic
    fun getAllPermissionSpecs(): List<PermissionGateSpec> = ALL_SPECS

    @JvmStatic
    fun getSpecsByTier(tier: PermissionTier): List<PermissionGateSpec> = ALL_SPECS.filter { it.tier == tier }

    @JvmStatic
    fun getUserFacingTier(gateKey: String): UserFacingTier {
        return when {
            isLockMandatory(gateKey) -> UserFacingTier.ESSENTIAL_MANDATORY
            isConfigurableMandatory(gateKey) -> UserFacingTier.BACKGROUND_PROTECTION
            isGoodToHaveDefaultOn(gateKey) -> UserFacingTier.SAFETY_RECOMMENDED
            else -> UserFacingTier.EXTRA_FEATURES
        }
    }

    @JvmStatic
    fun getSpecsByUserFacingTier(tier: UserFacingTier): List<PermissionGateSpec> {
        return ALL_SPECS.filter { getUserFacingTier(it.key) == tier }
    }

    @JvmStatic
    fun hasAnyLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    @JvmStatic
    fun hasPreciseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    @JvmStatic
    fun getMandatoryBatchPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    @JvmStatic
    fun getOnboardingBatchPermissions(): Array<String> {
        val list = getMandatoryBatchPermissions().toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            list.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        return list.toTypedArray()
    }

    @JvmStatic
    fun hasMandatoryPermissions(context: Context): Boolean {
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        // Accepts Approximate (Low Precision) OR Precise GPS as fulfilling the mandatory location gate
        return hasAnyLocationPermission(context) && hasNotif
    }

    @JvmStatic
    fun requestMandatoryBatch(activity: Activity, requestCode: Int = RC_MANDATORY_BATCH) {
        val missing = mutableListOf<String>()
        // Only request Location if NEITHER Coarse nor Fine is granted (never push Fine when Coarse is already granted!)
        if (!hasAnyLocationPermission(activity)) {
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION)
            missing.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, missing.toTypedArray(), requestCode)
        }
    }

    @JvmStatic
    fun requestPreciseLocationForDriving(activity: Activity, requestCode: Int = RC_SINGLE_GATE) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (hasPreciseLocationPermission(activity)) return

        val prefs = activity.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        val lastDrivingPrompt = prefs.getLong("pref_driving_precise_prompt_epoch", 0L)
        val cooldownMs = 30L * 60L * 1000L // 30-min cooldown between driving prompts
        if (lastDrivingPrompt > 0L && (System.currentTimeMillis() - lastDrivingPrompt) < cooldownMs) return

        prefs.edit().putLong("pref_driving_precise_prompt_epoch", System.currentTimeMillis()).apply()
        com.jdroidx.jfindme.ui.base.BaseActivityJava.showSafeAlert(
            activity,
            android.app.AlertDialog.Builder(activity)
                .setTitle("🚗 Driving Mode Detected")
                .setMessage("High-speed travel detected. Enable Precise Location for accurate road turn-by-turn & ETA tracking? Low-precision will still work if declined.")
                .setPositiveButton("ENABLE PRECISE") { d, _ ->
                    d.dismiss()
                    ActivityCompat.requestPermissions(
                        activity,
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                        requestCode
                    )
                }
                .setNegativeButton("KEEP LOW PRECISION", null)
        )
    }

    @JvmStatic
    fun isBackgroundLocationGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @JvmStatic
    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        return com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager.isBatteryOptimizationIgnored(context)
    }

    @JvmStatic
    fun isExactAlarmGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.canScheduleExactAlarms() == true
        } else {
            true
        }
    }

    @JvmStatic
    fun isDndOverrideGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.isNotificationPolicyAccessGranted == true
        } else {
            true
        }
    }

    @JvmStatic
    fun isInstallPackagesGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    @JvmStatic
    fun getRuntimePermissionsForGate(gateKey: String): List<String> {
        return when (gateKey) {
            GATE_FINE_LOCATION -> listOf(Manifest.permission.ACCESS_FINE_LOCATION)
            GATE_COARSE_LOCATION -> listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
            GATE_PHONE_STATE -> listOf(Manifest.permission.READ_PHONE_STATE)
            GATE_NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
            GATE_BACKGROUND_LOCATION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION) else emptyList()
            GATE_ACTIVITY_RECOGNITION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()
            GATE_CAMERA -> listOf(Manifest.permission.CAMERA)
            GATE_MEDIA_STORAGE -> when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> listOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                )
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(Manifest.permission.READ_MEDIA_IMAGES)
                else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            GATE_BLUETOOTH_MESH -> {
                val list = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    list.add(Manifest.permission.BLUETOOTH_SCAN)
                    list.add(Manifest.permission.BLUETOOTH_CONNECT)
                    list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
                }
                if (list.isEmpty()) list.add(Manifest.permission.ACCESS_FINE_LOCATION)
                list
            }
            GATE_BIOMETRIC_HW -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) listOf(Manifest.permission.USE_BIOMETRIC) else emptyList()
            else -> emptyList()
        }
    }

    @JvmStatic
    fun isOsGateGranted(context: Context, gateKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        return when (gateKey) {
            GATE_FINE_LOCATION -> ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            GATE_COARSE_LOCATION -> ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            GATE_PHONE_STATE -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
            GATE_NOTIFICATIONS -> Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            GATE_BACKGROUND_LOCATION -> isBackgroundLocationGranted(context)
            GATE_BATTERY_DOZE -> isBatteryOptimizationIgnored(context)
            GATE_EXACT_ALARM -> isExactAlarmGranted(context)
            GATE_OEM_AUTOSTART -> isBatteryOptimizationIgnored(context) &&
                OEMPowerWhitelistManager.isAutoRevokeWhitelisted(context) &&
                (prefs.getBoolean(OEMPowerWhitelistManager.PREF_PROMPTED, false) || !OEMPowerWhitelistManager.isAggressiveOem())
            GATE_ACTIVITY_RECOGNITION -> Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
            GATE_CAMERA -> ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            GATE_MEDIA_STORAGE -> getRuntimePermissionsForGate(GATE_MEDIA_STORAGE).any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            GATE_BLUETOOTH_MESH -> getRuntimePermissionsForGate(GATE_BLUETOOTH_MESH).all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            GATE_DND_OVERRIDE -> isDndOverrideGranted(context)
            GATE_INSTALL_PACKAGES -> isInstallPackagesGranted(context)
            GATE_BIOMETRIC_HW -> Build.VERSION.SDK_INT < Build.VERSION_CODES.P || ContextCompat.checkSelfPermission(context, Manifest.permission.USE_BIOMETRIC) == PackageManager.PERMISSION_GRANTED
            ACL_LIVE_TRACKING -> ProfileAclDossier.loadFromLocal(context).liveTrackingEnabled
            ACL_HISTORY_AUDIT -> ProfileAclDossier.loadFromLocal(context).historyAuditEnabled
            ACL_GEOFENCE -> ProfileAclDossier.loadFromLocal(context).geofenceAlertsEnabled
            ACL_ADMIN -> ProfileAclDossier.loadFromLocal(context).isAdminOverride
            ACL_GHOST_OVERRIDE -> ProfileAclDossier.loadFromLocal(context).ghostModeAllowed
            ACL_BIOMETRICS -> ProfileAclDossier.loadFromLocal(context).biometricAuthRequired
            ACL_CLOUD_SYNC -> ProfileAclDossier.loadFromLocal(context).cloudSyncEnabled
            else -> false
        }
    }

    @JvmStatic
    fun isEffectiveGateActive(context: Context, gateKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        if (gateKey.startsWith("acl_") || gateKey == ACL_CLOUD_SYNC) {
            return isOsGateGranted(context, gateKey)
        }
        val osGranted = isOsGateGranted(context, gateKey)
        val softDisabled = prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + gateKey, false)
        val serviceHalted = (gateKey == GATE_FINE_LOCATION && prefs.getBoolean("pref_service_halted", false))
        return osGranted && !softDisabled && !serviceHalted
    }

    @JvmStatic
    fun setSoftGateDisabled(context: Context, gateKey: String, disabled: Boolean) {
        val editor = context.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE).edit()
        editor.putBoolean(PREF_SOFT_DISABLE_PREFIX + gateKey, disabled)
        if (gateKey == GATE_FINE_LOCATION) {
            editor.putBoolean("pref_service_halted", disabled)
        }
        // Any manual toggle customization sets the custom override flag
        editor.putBoolean(PREF_CUSTOM_PROFILE_OVERRIDE, true)
        editor.apply()

        try {
            val dossier = ProfileAclDossier.loadFromLocal(context)
            val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            if (dossier.cloudSyncEnabled && agentId.isNotBlank() && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                com.jdroidx.jfindme.data.remote.FirebaseComm.syncDeviceAccessPermissions(context, agentId)
            }
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun setAclGateState(context: Context, aclKey: String, enabled: Boolean) {
        setCustomProfileOverride(context, true)
        val dossier = ProfileAclDossier.loadFromLocal(context).copy()
        val targetState = if (enabled) AclPermissionState.GRANTED else AclPermissionState.DENIED
        when (aclKey) {
            ACL_LIVE_TRACKING -> dossier.liveTracking = targetState
            ACL_HISTORY_AUDIT -> dossier.historyAudit = targetState
            ACL_GEOFENCE -> dossier.geofenceBreach = targetState
            ACL_ADMIN -> dossier.adminOverride = targetState
            ACL_GHOST_OVERRIDE -> dossier.ghostOverride = targetState
            ACL_BIOMETRICS -> dossier.biometricLock = targetState
            ACL_CLOUD_SYNC -> dossier.cloudSyncEnabled = enabled
        }
        ProfileAclDossier.saveToLocal(context, dossier)

        // Sync ACL delta to Firebase RTDB only if Cloud Sync is allowed (or explicitly propagating revocation flag when toggling ACL_CLOUD_SYNC)
        try {
            val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            if (agentId.isNotBlank() && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                if (dossier.cloudSyncEnabled) {
                    com.jdroidx.jfindme.data.remote.FirebaseComm.getDeviceRef(agentId)
                        .child("profile")
                        .updateChildren(dossier.toPayloadMap())
                    com.jdroidx.jfindme.data.remote.FirebaseComm.syncDeviceAccessPermissions(context, agentId)
                } else if (aclKey == ACL_CLOUD_SYNC) {
                    // Record final offline-only revocation state on profile node without pushing telemetry
                    com.jdroidx.jfindme.data.remote.FirebaseComm.getDeviceRef(agentId)
                        .child("profile")
                        .child("cloud_sync_enabled")
                        .setValue("FALSE")
                }
            }
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun requestGate(activity: Activity, gateKey: String, requestCode: Int = RC_SINGLE_GATE) {
        setSoftGateDisabled(activity, gateKey, false)
        when (gateKey) {
            GATE_BATTERY_DOZE -> requestBatteryOptimizationExemption(activity)
            GATE_OEM_AUTOSTART -> OEMPowerWhitelistManager.showOemGuidanceDialog(activity)
            GATE_EXACT_ALARM -> requestExactAlarmPermission(activity)
            GATE_DND_OVERRIDE -> requestDndOverride(activity)
            GATE_INSTALL_PACKAGES -> requestInstallPackagesPermission(activity)
            GATE_BACKGROUND_LOCATION -> {
                if (!hasAnyLocationPermission(activity)) {
                    requestMandatoryBatch(activity, requestCode)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val bgCode = if (requestCode == RC_SINGLE_GATE) RC_BACKGROUND_LOC else requestCode
                    val prefs = activity.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
                    val shouldFallbackToSettings = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_BACKGROUND_LOCATION) &&
                        (prefs.getBoolean("pref_bg_loc_was_granted", false) || prefs.getBoolean("pref_bg_loc_requested_once", false))
                    if (shouldFallbackToSettings) {
                        openAppDetailsSettings(activity)
                    } else {
                        prefs.edit().putBoolean("pref_bg_loc_requested_once", true).apply()
                        ActivityCompat.requestPermissions(
                            activity,
                            arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                            bgCode
                        )
                    }
                }
            }
            else -> {
                val perms = getRuntimePermissionsForGate(gateKey).filter {
                    ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED
                }
                if (perms.isNotEmpty()) {
                    ActivityCompat.requestPermissions(activity, perms.toTypedArray(), requestCode)
                } else if (!isOsGateGranted(activity, gateKey)) {
                    openAppDetailsSettings(activity)
                }
            }
        }
    }

    @JvmStatic
    fun requestBatteryOptimizationExemption(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                openAppDetailsSettings(context)
            }
        }
    }

    @JvmStatic
    fun requestExactAlarmPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                openAppDetailsSettings(context)
            }
        }
    }

    @JvmStatic
    fun requestDndOverride(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                openAppDetailsSettings(context)
            }
        }
    }

    @JvmStatic
    fun requestInstallPackagesPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                openAppDetailsSettings(context)
            }
        }
    }

    @JvmStatic
    fun openAppDetailsSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun snapshotDossierPermissions(context: Context, existingDossier: ProfileAclDossier? = null): ProfileAclDossier {
        val dossier = existingDossier ?: ProfileAclDossier.loadFromLocal(context)
        dossier.hasFineLocation = isOsGateGranted(context, GATE_FINE_LOCATION)
        dossier.hasCoarseLocation = isOsGateGranted(context, GATE_COARSE_LOCATION)
        dossier.hasBackgroundLocation = isOsGateGranted(context, GATE_BACKGROUND_LOCATION)
        dossier.hasNotifications = isOsGateGranted(context, GATE_NOTIFICATIONS)
        dossier.hasPhoneState = isOsGateGranted(context, GATE_PHONE_STATE)
        dossier.hasActivityRecognition = isOsGateGranted(context, GATE_ACTIVITY_RECOGNITION)
        dossier.hasCamera = isOsGateGranted(context, GATE_CAMERA)
        dossier.hasMediaStorage = isOsGateGranted(context, GATE_MEDIA_STORAGE)
        dossier.hasBluetoothMesh = isOsGateGranted(context, GATE_BLUETOOTH_MESH)
        dossier.hasDndOverride = isOsGateGranted(context, GATE_DND_OVERRIDE)
        dossier.isBatteryOptimizationIgnored = isOsGateGranted(context, GATE_BATTERY_DOZE)
        dossier.canScheduleExactAlarms = isOsGateGranted(context, GATE_EXACT_ALARM)
        dossier.canRequestInstallPackages = isOsGateGranted(context, GATE_INSTALL_PACKAGES)
        return dossier
    }

    /**
     * Evaluates active gate counts across Mandatory, Optional/OEM, and In-App ACLs (SSOT for Level 0/1 summaries).
     */
    @JvmStatic
    fun getDynamicSummary(context: Context): String {
        var mandatoryActive = 0
        var mandatoryTotal = 0
        var optionalActive = 0
        var optionalTotal = 0
        var aclActive = 0
        var aclTotal = 0
        for (spec in ALL_SPECS) {
            val active = isEffectiveGateActive(context, spec.key)
            if (spec.tier == PermissionTier.IN_APP_ACL) {
                aclTotal++
                if (active) aclActive++
            } else if (spec.isMandatory) {
                mandatoryTotal++
                if (active) mandatoryActive++
            } else {
                optionalTotal++
                if (active) optionalActive++
            }
        }
        return "Mandatory: $mandatoryActive/$mandatoryTotal Active · Optional: $optionalActive/$optionalTotal · ACLs: $aclActive/$aclTotal"
    }

    /**
     * Unified Human-in-the-Loop (HITL) toggle handler shared between SettingsActivity and PrivacyActivity (GAP-16 Closure).
     */
    @JvmStatic
    fun isLockMandatory(gateKey: String): Boolean {
        return gateKey == GATE_COARSE_LOCATION || gateKey == GATE_PHONE_STATE
    }

    @JvmStatic
    fun isConfigurableMandatory(gateKey: String): Boolean {
        return gateKey == GATE_NOTIFICATIONS ||
               gateKey == GATE_BACKGROUND_LOCATION ||
               gateKey == GATE_BATTERY_DOZE ||
               gateKey == GATE_EXACT_ALARM ||
               gateKey == GATE_OEM_AUTOSTART
    }

    @JvmStatic
    fun isGoodToHaveDefaultOn(gateKey: String): Boolean {
        return gateKey == ACL_LIVE_TRACKING ||
               gateKey == ACL_HISTORY_AUDIT ||
               gateKey == ACL_GEOFENCE ||
               gateKey == ACL_GHOST_OVERRIDE ||
               gateKey == ACL_CLOUD_SYNC ||
               gateKey == GATE_ACTIVITY_RECOGNITION
    }

    @JvmStatic
    fun isBestToHaveAdvanced(gateKey: String): Boolean {
        return gateKey == GATE_FINE_LOCATION ||
               gateKey == GATE_BLUETOOTH_MESH ||
               gateKey == GATE_DND_OVERRIDE ||
               gateKey == GATE_CAMERA ||
               gateKey == GATE_MEDIA_STORAGE ||
               gateKey == GATE_INSTALL_PACKAGES ||
               gateKey == GATE_BIOMETRIC_HW ||
               gateKey == ACL_BIOMETRICS ||
               gateKey == ACL_ADMIN
    }

    /**
     * Unified Human-in-the-Loop (HITL) toggle handler supporting:
     * - Tier 1: Mandatory Locked (Cannot be turned off in-app)
     * - Tier 2: Mandatory Configurable (Warning dialog: "System May Behave Improperly")
     * - Tier 3: Good to Have (Default ON in profile; free toggle)
     * - Tier 4: Best to Have (Advanced tracing & hardware controls)
     */
    @JvmStatic
    fun handleGateToggleWithConfirmation(
        activity: Activity,
        gateKey: String,
        targetChecked: Boolean,
        onStateRefreshed: Runnable?
    ) {
        val spec = ALL_SPECS.firstOrNull { it.key == gateKey } ?: return
        if (spec.tier == PermissionTier.IN_APP_ACL) {
            setAclGateState(activity, spec.key, targetChecked)
            onStateRefreshed?.run()
            return
        }

        val osGranted = isOsGateGranted(activity, spec.key)
        if (targetChecked) {
            setCustomProfileOverride(activity, true)
            if (!osGranted) {
                requestGate(activity, spec.key, RC_SINGLE_GATE)
            } else {
                setSoftGateDisabled(activity, spec.key, false)
            }
            onStateRefreshed?.run()
            return
        }

        // Toggling OFF:
        // Case 1: Minimum Absolute Core -> Locked in-app
        if (isLockMandatory(spec.key)) {
            com.jdroidx.jfindme.ui.base.BaseActivityJava.showSafeAlert(
                activity,
                androidx.appcompat.app.AlertDialog.Builder(activity)
                    .setTitle("🔒 Core Minimum Requirement")
                    .setMessage("${spec.title} is the minimum absolute requirement for jFindMe to operate. It cannot be disabled inside the app.\n\nTo fully revoke access, use Android OS Settings.")
                    .setPositiveButton("OK") { _, _ -> onStateRefreshed?.run() }
                    .setNeutralButton("OS SETTINGS") { _, _ ->
                        onStateRefreshed?.run()
                        openAppDetailsSettings(activity)
                    }
                    .setOnCancelListener { onStateRefreshed?.run() }
            )
            onStateRefreshed?.run()
            return
        }

        // Case 2: Configurable Mandatory -> Warning dialog
        if (isConfigurableMandatory(spec.key) || spec.isMandatory) {
            com.jdroidx.jfindme.ui.base.BaseActivityJava.showSafeAlert(
                activity,
                androidx.appcompat.app.AlertDialog.Builder(activity)
                    .setTitle("⚠️ Warning: System May Behave Improperly")
                    .setMessage("${spec.title} is required for reliable 24/7 background tracking.\n\nIf paused, tracking may freeze when your phone locks, and you may not receive live telemetry or emergency alerts.\n\nDo you want to pause this gate?")
                    .setPositiveButton("PAUSE GATE") { _, _ ->
                        setSoftGateDisabled(activity, spec.key, true)
                        onStateRefreshed?.run()
                    }
                    .setNeutralButton("OS SETTINGS") { _, _ ->
                        onStateRefreshed?.run()
                        openAppDetailsSettings(activity)
                    }
                    .setNegativeButton("CANCEL") { _, _ -> onStateRefreshed?.run() }
                    .setOnCancelListener { onStateRefreshed?.run() }
            )
            return
        }

        // Case 3: Good to Have or Best to Have -> Soft-disable without warning
        setSoftGateDisabled(activity, spec.key, true)
        onStateRefreshed?.run()
    }

    /**
     * Checks whether the current device permissions & ACLs match the enterprise recommended default profile.
     */
    @JvmStatic
    fun isDefaultPermissionsActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        if (prefs.getBoolean(PREF_CUSTOM_PROFILE_OVERRIDE, false)) return false

        // 1. Mandatory gates must not be soft-disabled
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_COARSE_LOCATION, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_PHONE_STATE, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_NOTIFICATIONS, false)) return false

        // 2. Background & motion gates must not be soft-disabled
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_BACKGROUND_LOCATION, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_BATTERY_DOZE, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_EXACT_ALARM, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_OEM_AUTOSTART, false)) return false
        if (prefs.getBoolean(PREF_SOFT_DISABLE_PREFIX + GATE_ACTIVITY_RECOGNITION, false)) return false

        // 3. Service halted flag must be false
        if (prefs.getBoolean("pref_service_halted", false)) return false

        // 4. In-App ACLs must match recommended defaults
        val acl = ProfileAclDossier.loadFromLocal(context)
        if (!acl.liveTrackingEnabled) return false
        if (!acl.historyAuditEnabled) return false
        if (!acl.geofenceAlertsEnabled) return false
        if (!acl.ghostModeAllowed) return false
        if (!acl.cloudSyncEnabled) return false
        if (acl.isAdminOverride) return false
        if (acl.biometricAuthRequired) return false

        return true
    }

    @JvmStatic
    fun setCustomProfileOverride(context: Context, overridden: Boolean) {
        context.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_CUSTOM_PROFILE_OVERRIDE, overridden)
            .apply()
    }

    /**
     * Enforces the enterprise recommended default profile across all permission gates & ACLs.
     */
    @JvmStatic
    fun applyDefaultPermissions(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        
        // Tier 1 (Mandatory Core), Tier 2 (Background Protection), Tier 3 (Recommended Safety):
        // Active by default -> clear soft-disable flags
        val defaultOnGates = setOf(
            GATE_COARSE_LOCATION,
            GATE_NOTIFICATIONS,
            GATE_BACKGROUND_LOCATION,
            GATE_BATTERY_DOZE,
            GATE_EXACT_ALARM,
            GATE_OEM_AUTOSTART,
            GATE_ACTIVITY_RECOGNITION
        )
        for (gate in defaultOnGates) {
            editor.remove(PREF_SOFT_DISABLE_PREFIX + gate)
        }

        // Tier 4 (Extra Features & On-Demand Sensors):
        // Kept cleanly OFF until the user explicitly needs them
        val defaultOffGates = setOf(
            GATE_PHONE_STATE,
            GATE_FINE_LOCATION,
            GATE_CAMERA,
            GATE_MEDIA_STORAGE,
            GATE_BLUETOOTH_MESH,
            GATE_DND_OVERRIDE,
            GATE_INSTALL_PACKAGES,
            GATE_BIOMETRIC_HW
        )
        for (gate in defaultOffGates) {
            editor.putBoolean(PREF_SOFT_DISABLE_PREFIX + gate, true)
        }

        editor.putBoolean(PREF_CUSTOM_PROFILE_OVERRIDE, false)
        editor.putBoolean("pref_service_halted", false)
        editor.putBoolean(com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.KEY_MASTER_PAUSED, false)
        editor.putBoolean(OEMPowerWhitelistManager.PREF_PROMPTED, true)
        editor.apply()

        // Reset Profile ACL dossier to recommended defaults (Tier 3 ON, Tier 4 Admin/Biometrics OFF)
        val defaultAcl = ProfileAclDossier(
            liveTracking = AclPermissionState.GRANTED,
            historyAudit = AclPermissionState.GRANTED,
            geofenceBreach = AclPermissionState.GRANTED,
            ghostOverride = AclPermissionState.GRANTED,
            cloudSyncEnabled = true,
            adminOverride = AclPermissionState.DENIED,
            biometricLock = AclPermissionState.DENIED
        )
        ProfileAclDossier.saveToLocal(activity, defaultAcl)
        
        // Sync to cloud if authenticated
        try {
            val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(activity)
            if (agentId.isNotBlank() && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                com.jdroidx.jfindme.data.remote.FirebaseComm.getDeviceRef(agentId)
                    .child("profile")
                    .updateChildren(defaultAcl.toPayloadMap())
            }
        } catch (_: Exception) {}

        // Request mandatory batch if not granted by OS
        if (!hasMandatoryPermissions(activity)) {
            requestMandatoryBatch(activity, RC_MANDATORY_BATCH)
        }
    }
}
