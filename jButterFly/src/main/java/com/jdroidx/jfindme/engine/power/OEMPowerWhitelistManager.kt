package com.jdroidx.jfindme.engine.power

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * [Variables] manufacturer, brand, pkg, intents, pm, dialog
 * [Constants] TAG = "OEMPowerWhitelist", PREF_OEM_WHITELIST_CHECKED = "pref_oem_whitelist_prompted"
 * [Dependencies] android.content.Intent, android.content.ComponentName, android.os.Build, PowerManager, RegistryManager
 * [Integration Points] SplashActivity, ProfileActivity, SettingsActivity, TrackingService, DeviceIdentityHelper
 *
 * 🔋 Cross-OEM Background Power & Autostart Whitelist Manager (SSOT)
 * Defeats proprietary aggressive background task killers across the top 15-20 Android OEMs:
 * Samsung, Xiaomi/Redmi/Poco, Realme, Oppo, OnePlus, Vivo, iQOO, Huawei, Honor,
 * Motorola, Pixel, Nothing, Asus, Transsion (Tecno/Infinix/Itel), Sony, Lenovo, Nokia.
 */
object OEMPowerWhitelistManager {

    private const val TAG = "OEMPowerWhitelist"
    const val PREF_PROMPTED = "pref_oem_whitelist_prompted_v3"
    private const val PREF_DISMISSED_EPOCH = "pref_oem_whitelist_dismissed_epoch_v1"
    private const val DISMISS_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L // 7 days

    @Volatile
    private var promptedThisProcessSession: Boolean = false
    private var activeDialogRef: java.lang.ref.WeakReference<AlertDialog>? = null

    @JvmStatic
    fun getNormalizedManufacturer(): String {
        return com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.normalizedManufacturer
    }

    @JvmStatic
    fun getNormalizedBrand(): String {
        return com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.normalizedBrand
    }

    @JvmStatic
    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            return pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }
        return true
    }

    @JvmStatic
    fun isAutoRevokeWhitelisted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return try {
                context.packageManager.isAutoRevokeWhitelisted
            } catch (_: Throwable) {
                true
            }
        }
        return true
    }

    @JvmStatic
    fun openAutoRevokeSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(fallback)
            } catch (_: Throwable) { }
        }
    }

    @JvmStatic
    fun checkAndPromptWhitelist(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (promptedThisProcessSession) return
        if (activeDialogRef?.get()?.isShowing == true) return

        val prefs = activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val hasBgLoc = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isBackgroundLocationGranted(activity)
        if (hasBgLoc) {
            prefs.edit().putBoolean("pref_bg_loc_was_granted", true).apply()
        }
        val wasBgGranted = prefs.getBoolean("pref_bg_loc_was_granted", false)
        val isIgnored = isBatteryOptimizationIgnored(activity)
        val isAutoRevokeOk = isAutoRevokeWhitelisted(activity)
        if (isAutoRevokeOk) {
            prefs.edit().putBoolean("pref_auto_revoke_was_granted", true).apply()
        }
        val wasAutoRevokeGranted = prefs.getBoolean("pref_auto_revoke_was_granted", false)

        // Only clear latches / bypass cooldown when a shield that WAS previously granted gets revoked by the OS.
        // Never wipe the user's 7-day "MAYBE LATER" cooldown for auto_revoke on sideloaded APKs where it was never granted.
        val criticalRevoked = (wasBgGranted && !hasBgLoc) || (wasAutoRevokeGranted && !isAutoRevokeOk)
        val bgOrBatLost = wasBgGranted && (!hasBgLoc || !isIgnored)
        if (criticalRevoked || bgOrBatLost) {
            prefs.edit().putBoolean(PREF_PROMPTED, false).apply()
            if (criticalRevoked) {
                prefs.edit().remove(PREF_DISMISSED_EPOCH).apply()
            }
        } else if (prefs.getBoolean(PREF_PROMPTED, false)) {
            return
        }

        val dismissedAt = prefs.getLong(PREF_DISMISSED_EPOCH, 0L)
        if (dismissedAt > 0L && (System.currentTimeMillis() - dismissedAt) < DISMISS_COOLDOWN_MS) {
            return
        }

        // Check if soft-disabled or if battery optimization is already ignored
        val softDisabled = prefs.getBoolean("perm_gate_soft_disabled_gate_oem_autostart", false)
        if (softDisabled) return

        // If all critical OS shields are already granted, persist latch and never nag again (universal across all OEMs)
        if (hasBgLoc && isIgnored && isAutoRevokeOk) {
            prefs.edit().putBoolean(PREF_PROMPTED, true).apply()
            return
        }
        if (isIgnored && isAutoRevokeOk && !isAggressiveOem()) return

        // Respect human-in-the-loop choice: if user only granted foreground location ("while using app")
        // and never granted background location or battery exemption before, do not block their map.
        // If battery exemption survived an OEM data_cleared wipe, still allow recovery guidance.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBgLoc && !wasBgGranted && !isIgnored) {
            return
        }

        // Fix for Redmi 5 / Android 8.1 (Android < Q): Suppress intrusive popups during foreground map usage
        // Foreground location display on map never requires background autostart setup
        if (activity is com.jdroidx.jfindme.ui.map.MapActivity) {
            val bgGateActive = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(
                activity, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_BACKGROUND_LOCATION
            )
            val softDisabledBg = prefs.getBoolean("perm_gate_soft_disabled_gate_background_location", false)
            if (!bgGateActive || softDisabledBg) return
        }

        val activeVerify = RegistryManager.isOemActiveVerificationEnabled(activity)
        if (activeVerify || isAggressiveOem()) {
            showOemGuidanceDialog(activity)
        }
    }

    @JvmStatic
    fun isAggressiveOem(): Boolean {
        val m = getNormalizedManufacturer()
        val b = getNormalizedBrand()
        return m.contains("xiaomi") || b.contains("redmi") || b.contains("poco") ||
               m.contains("realme") || m.contains("oppo") || m.contains("oneplus") ||
               m.contains("vivo") || b.contains("iqoo") ||
               m.contains("huawei") || b.contains("honor") ||
               m.contains("samsung") || m.contains("asus") ||
               m.contains("transsion") || b.contains("infinix") || b.contains("tecno") || b.contains("itel") ||
               m.contains("lenovo") || m.contains("motorola") || b.contains("moto") ||
               m.contains("hmd") || b.contains("nokia") || m.contains("sony") ||
               m.contains("meizu") || m.contains("zte") || m.contains("nothing")
    }

    @JvmStatic
    fun showOemGuidanceDialog(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (activeDialogRef?.get()?.isShowing == true) return

        promptedThisProcessSession = true
        val instructions = getBrandInstructions()

        val dialog = AlertDialog.Builder(activity)
            .setTitle("🛡️ Keep jFindMe Running in Background")
            .setMessage(
                "To keep your family updated even when your screen is locked or phone is in your pocket, your device requires two quick settings:\n\n" +
                instructions + "\n\n" +
                "You can set this up now, or anytime later in Settings."
            )
            .setPositiveButton("SET UP NOW") { d, _ ->
                d.dismiss()
                activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_PROMPTED, true)
                    .putLong(PREF_DISMISSED_EPOCH, System.currentTimeMillis())
                    .apply()
                launchOemAutostartSettings(activity)
            }
            .setNeutralButton("KEEP PERMISSIONS ON") { d, _ ->
                d.dismiss()
                activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_PROMPTED, true)
                    .putLong(PREF_DISMISSED_EPOCH, System.currentTimeMillis())
                    .apply()
                if (!isAutoRevokeWhitelisted(activity)) {
                    openAutoRevokeSettings(activity)
                } else {
                    launchStandardBatterySettings(activity)
                }
            }
            .setNegativeButton("MAYBE LATER") { d, _ ->
                d.dismiss()
                activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_PROMPTED, true)
                    .putLong(PREF_DISMISSED_EPOCH, System.currentTimeMillis())
                    .apply()
            }
            .setOnCancelListener {
                activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_PROMPTED, true)
                    .putLong(PREF_DISMISSED_EPOCH, System.currentTimeMillis())
                    .apply()
            }
            .setOnDismissListener {
                promptedThisProcessSession = true
                activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_PROMPTED, true)
                    .putLong(PREF_DISMISSED_EPOCH, System.currentTimeMillis())
                    .apply()
            }
            .create()
        if (activity is com.jdroidx.jfindme.ui.base.BaseActivityJava) {
            activity.showSafeDialog(dialog)
        } else if (!activity.isFinishing && !activity.isDestroyed) {
            dialog.show()
        }
        activeDialogRef = java.lang.ref.WeakReference(dialog)
    }

    @JvmStatic
    fun getBrandInstructions(): String {
        val m = getNormalizedManufacturer()
        val b = getNormalizedBrand()
        return when {
            m.contains("xiaomi") || b.contains("redmi") || b.contains("poco") ->
                "1. Turn ON 'Autostart' for jFindMe in Security.\n2. Set Battery Saver to 'No restrictions'.\n3. Turn OFF 'Pause app activity if unused' & Lock app in Recents."
            m.contains("realme") || m.contains("oppo") || m.contains("oneplus") ->
                "1. Turn ON 'Allow auto-launch' for jFindMe.\n2. Set Battery usage to 'Allow background activity'.\n3. Turn OFF 'Pause app activity if unused' & Lock app in Recents."
            m.contains("vivo") || b.contains("iqoo") ->
                "1. Turn ON 'High background power' for jFindMe.\n2. Add jFindMe to Autostart list.\n3. Turn OFF 'Pause app activity if unused' & Lock app in Recents."
            m.contains("samsung") ->
                "1. Add jFindMe to 'Never sleeping apps'.\n2. Set Battery usage to 'Unrestricted'.\n3. Turn OFF 'Pause app activity if unused'."
            m.contains("huawei") || b.contains("honor") ->
                "1. Set App Launch to 'Manage manually' (Enable Auto-launch & Run in background).\n2. Turn OFF 'Pause app activity if unused'."
            m.contains("asus") ->
                "1. Open Mobile Manager -> Turn ON Auto-Start for jFindMe."
            m.contains("transsion") || b.contains("infinix") || b.contains("tecno") || b.contains("itel") ->
                "1. In Phone Master -> Turn ON 'Auto-run' in Power Marathon."
            m.contains("lenovo") || m.contains("motorola") || b.contains("moto") ->
                "1. Set Battery usage to 'Unrestricted'.\n2. Enable Background / Auto-start in Battery optimization."
            m.contains("hmd") || b.contains("nokia") ->
                "1. Disable Evenwell Power Saver / Background activity manager for jFindMe.\n2. Set Battery to 'Unrestricted'."
            m.contains("sony") ->
                "1. Exclude jFindMe from Sony STAMINA mode.\n2. Set Battery usage to 'Unrestricted'."
            m.contains("meizu") || m.contains("zte") || m.contains("nothing") ->
                "1. Allow Background Running & Auto-launch in Security/Battery.\n2. Set Battery usage to 'Unrestricted'."
            else ->
                "1. Set Battery Usage to 'Unrestricted'.\n2. Turn OFF battery saver restrictions for jFindMe."
        }
    }

    @JvmStatic
    fun launchOemAutostartSettings(context: Context): Boolean {
        val oemIntents = getBrandTargetIntents(context)

        for (intent in oemIntents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    SystemLogger.i(TAG, "Launched OEM settings: ${intent.component?.flattenToShortString()}")
                    return true
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Failed launching intent: ${e.message}")
            }
        }

        // Fallback to standard battery exemption
        return launchStandardBatterySettings(context)
    }

    private fun getBrandTargetIntents(context: Context): List<Intent> {
        val intents = mutableListOf<Intent>(
            // Xiaomi / Redmi / POCO (MIUI / HyperOS)
            Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
            Intent("miui.intent.action.OP_AUTO_START"),
            Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")),
            
            // Realme / Oppo / OnePlus (ColorOS / RealmeUI / OxygenOS)
            Intent().setComponent(ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.oplus.battery", "com.oplus.battery.settings.AppBatterySettingsActivity")),
            Intent().setComponent(ComponentName("com.coloros.oppoguardelf", "com.coloros.oppoguardelf.PowerUsageDetailActivity")),
            Intent().setComponent(ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")),
            
            // Vivo / iQOO (FuntouchOS / OriginOS)
            Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
            Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")),
            Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity")),
            
            // Samsung (OneUI Device Care)
            Intent().setComponent(ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")),
            Intent().setComponent(ComponentName("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity")),
            Intent("com.samsung.android.sm.ACTION_APP_SLEEP_SETTINGS"),
            
            // Huawei / Honor (EMUI / MagicOS)
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            Intent().setComponent(ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.bootstart.BootStartActivity")),
            
            // Asus Mobile Manager
            Intent().setComponent(ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity")),
            
            // Transsion / Infinix / Tecno (HiOS / XOS)
            Intent().setComponent(ComponentName("com.transsion.phonemanager", "com.transsion.phonemanager.settings.AutoRunActivity")),
            Intent().setComponent(ComponentName("com.transsion.phonemanager", "com.transsion.phonemanager.view.AutoRunListActivity")),
            Intent().setComponent(ComponentName("com.transsion.phonecleaner", "com.transsion.phonecleaner.AutoRunActivity")),
            
            // Lenovo ZUI
            Intent().setComponent(ComponentName("com.lenovo.safecenter", "com.lenovo.safecenter.permission.startup.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.lenovo.security", "com.lenovo.security.purebackground.PureBackgroundActivity")),

            // Nokia / Evenwell
            Intent().setComponent(ComponentName("com.evenwell.powersaving.g3", "com.evenwell.powersaving.g3.PowerSavingMainActivity")),

            // Sony STAMINA Mode
            Intent().setComponent(ComponentName("com.sonymobile.superstamina", "com.sonymobile.superstamina.xperiax_stamina.StaminaActivity"))
        )

        // Dynamically inject custom configured OEM intents from RegistryManager (Zero Hardcode Standard)
        try {
            val customIntentsStr = RegistryManager.getCustomOemIntents(context)
            if (customIntentsStr.isNotBlank()) {
                val entries = customIntentsStr.split(";")
                for (entry in entries) {
                    val parts = entry.trim().split(":")
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        intents.add(Intent().setComponent(ComponentName(parts[0].trim(), parts[1].trim())))
                    }
                }
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Failed parsing custom OEM intents: ${e.message}")
        }

        return intents
    }

    @JvmStatic
    fun launchStandardBatterySettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Standard direct battery optimization request failed: ${e.message}")
            }

            try {
                val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (listIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(listIntent)
                    return true
                }
            } catch (listEx: Exception) {
                SystemLogger.w(TAG, "Battery optimization list launch failed: ${listEx.message}")
            }
        }
        return launchAppDetails(context)
    }

    @JvmStatic
    fun launchAppDetails(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
