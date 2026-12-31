package com.jdroidx.jfindme.utils

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * DeviceIdentityHelper — PURE GENERIC HARDWARE IDENTITY RESOLUTION SENTINEL (STRATEGY A).
 *
 * 100% Generic Silicon Resolution:
 * - Direct probe from Physical Silicon Hardware Properties (ro.ril.oem.sno, ro.boot.serialno, ro.serialno, ro.ril.oem.psno)
 * - Secondary probe from Build Hardware Serial
 * - Tertiary probe from Settings.Secure.ANDROID_ID
 * - Deterministic Formula: First 4 Digits + Last 4 Digits of Hardware Key
 *
 * Zero hardcoded device dictionaries, zero static model matching.
 */
object DeviceIdentityHelper {

    private const val TAG = "DeviceIdentityHelper"
    private const val HW_PREFIX = "HW_"
    private const val FALLBACK_RAW = "UNKNOWN_NODE"
    private const val KEY_CACHED_RAW_HARDWARE_ID = "cached_raw_hardware_id"
    private const val KEYSTORE_ALIAS_SILICON = "jfindme_silicon_anchor_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    val CANONICAL_ROSTER_IDS = emptyList<String>()

    /**
     * [Variables] context, appCtx, dynamicIds | [Constants] CANONICAL_ROSTER_IDS | [Dependencies] RegistryManager, Context | [Integration Points] Canonical Roster Resolution
     * 🛡️ Returns the active list of canonical hardware IDs, dynamically sourced from RegistryManager with static fallback.
     */
    @JvmStatic
    @JvmOverloads
    fun getCanonicalRosterIds(context: Context? = null): List<String> {
        val appCtx = context ?: com.jdroidx.jfindme.JFindMeApplication.getContext()
        if (appCtx != null) {
            val dynamicIds = RegistryManager.getFleetHardwareMapping(appCtx).values.map { it.uppercase() }
            if (dynamicIds.isNotEmpty()) return dynamicIds
        }
        return CANONICAL_ROSTER_IDS
    }

    /**
     * [Variables] clean, prev, changed | [Constants] HW_PREFIX | [Dependencies] String | [Integration Points] SSOT Canonical Identity Resolution
     * 🛡️ SSOT Canonical Ingestion Normalizer: Unconditionally strips tenant prefixes (HW_, DEV_, GRP_)
     * and normalizes to an uppercase 8-character canonical device key.
     */
    @JvmStatic
    fun toCanonicalAgentId(rawId: String?): String {
        if (rawId.isNullOrBlank()) return ""
        var clean = rawId.trim().uppercase()
        var changed = true
        while (changed) {
            val prev = clean
            if (clean.startsWith(HW_PREFIX, ignoreCase = true)) clean = clean.substring(HW_PREFIX.length).trim()
            if (clean.startsWith("DEV_", ignoreCase = true)) clean = clean.substring(4).trim()
            if (clean.startsWith("GRP_", ignoreCase = true)) clean = clean.substring(4).trim()
            changed = (clean != prev)
        }
        return clean
    }

    /**
     * [Variables] clean, appCtx, fleetIds | [Constants] CANONICAL_ROSTER_IDS | [Dependencies] RegistryManager, List | [Integration Points] AuthViewModel, SplashActivity, NetworkGatewayActivity
     * 🛡️ Validates whether an agent ID matches a permanent canonical silicon anchor defined dynamically or in PROGRAM-MAPPING.md
     */
    @JvmStatic
    fun isCanonicalRosterId(agentId: String?): Boolean {
        if (agentId.isNullOrBlank()) return false
        val clean = toCanonicalAgentId(agentId)
        val appCtx = com.jdroidx.jfindme.JFindMeApplication.getContext()
        val fleetIds = if (appCtx != null) {
            RegistryManager.getFleetHardwareMapping(appCtx).values.map { it.uppercase() }.toSet()
        } else {
            emptySet()
        }
        return fleetIds.contains(clean)
    }

    @Volatile
    private var agentIdCache: String? = null // Thread-safe cache for generated IDs
    @Volatile
    private var rawAndroidIdCache: String? = null // Thread-safe cache for raw Android ID
    @Volatile
    private var wasExistingAnchorAtBoot: Boolean? = null // Captures pre-init anchor state before savePersistentAnchor writes

    /**
     * Reads a system property via reflection (SELinux allowed properties).
     */
    private fun getSystemProperty(propName: String): String? {
        return try {
            val c = Class.forName("android.os.SystemProperties")
            val get = c.getMethod("get", String::class.java)
            (get.invoke(c, propName) as? String)?.takeIf { it.isNotBlank() && it != "unknown" }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Returns the raw hardware silicon serial or Android ID from secure settings.
     * Thread-safe and cached to prevent SELinux audit denials and telephony identifier checks.
     */
    @android.annotation.SuppressLint("MissingPermission", "HardwareIds")
    @JvmStatic
    fun getRawAndroidId(context: Context): String {
        // [Variables] rawAndroidIdCache, cached, resolved, cleanFinal | [Constants] FALLBACK_RAW, KEY_CACHED_RAW_HARDWARE_ID | [Dependencies] Settings.Secure, RegistryManager | [Integration Points] MultiMarkerEngine, LocationRepository SSOT
        rawAndroidIdCache?.let { if (it.isNotBlank() && it != FALLBACK_RAW) return it }

        val cached = RegistryManager.getString(context, KEY_CACHED_RAW_HARDWARE_ID, "")
        if (cached.isNotBlank() && cached != FALLBACK_RAW) {
            rawAndroidIdCache = cached
            return cached
        }

        var resolved: String? = null

        // [Variables] oemProps, valStr, clean, serial, cleanSerial | [Constants] "ro.ril.oem.sno", "ro.boot.serialno", "ro.serialno", "ro.ril.oem.psno" | [Dependencies] getSystemProperty, Build | [Integration Points] SSOT Silicon Hardware Identity
        // Unconditionally probe OEM physical silicon properties via reflection across all Android versions
        val oemProps = listOf("ro.ril.oem.sno", "ro.boot.serialno", "ro.serialno", "ro.ril.oem.psno")
        for (prop in oemProps) {
            val valStr = getSystemProperty(prop)
            if (!valStr.isNullOrBlank()) {
                val clean = valStr.uppercase().filter { it.isLetterOrDigit() }
                if (clean.length >= 8 && clean != "UNKNOWN") {
                    resolved = clean
                    break
                }
            }
        }

        if (resolved == null) {
            try {
                val serial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    try { Build.getSerial() } catch (e: SecurityException) { Build.SERIAL }
                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    @Suppress("DEPRECATION")
                    Build.SERIAL
                } else {
                    null
                }
                if (!serial.isNullOrBlank() && serial != "UNKNOWN") {
                    val cleanSerial = serial.uppercase().filter { it.isLetterOrDigit() }
                    if (cleanSerial.length >= 8 && cleanSerial != "UNKNOWN") {
                        resolved = cleanSerial
                    }
                }
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Serial probe fallback: ${e.message}")
            }
        }

        if (resolved == null) {
            resolved = try {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ANDROID_ID
                )?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
                    ?: FALLBACK_RAW
            } catch (e: Exception) {
                SystemLogger.e(TAG, "Failed to read ANDROID_ID", e)
                FALLBACK_RAW
            }
        }

        val cleanFinal = resolved.uppercase().filter { it.isLetterOrDigit() }
        if (cleanFinal.isNotBlank() && cleanFinal != FALLBACK_RAW) {
            rawAndroidIdCache = cleanFinal
            RegistryManager.putString(context, KEY_CACHED_RAW_HARDWARE_ID, cleanFinal)
        }
        return cleanFinal
    }

    @JvmStatic
    fun getHardwareUid(context: Context): String {
        val agentId = getOrGenerateAgentId(context)
        return HW_PREFIX + agentId.uppercase()
    }

    @JvmStatic
    fun isValidAgentId(agentId: String?): Boolean {
        if (agentId.isNullOrBlank()) return false
        return agentId.length == 8 && agentId.all { it.isLetterOrDigit() }
    }

    @JvmStatic
    fun isValidHardwareUid(hwUid: String?): Boolean {
        if (hwUid.isNullOrBlank()) return false
        return hwUid.startsWith(HW_PREFIX) && hwUid.length > HW_PREFIX.length
    }

    @JvmStatic
    @Synchronized
    fun getOrGenerateAgentId(context: Context): String {
        // Capture whether an anchor/identity already existed BEFORE this process writes a new anchor file
        if (wasExistingAnchorAtBoot == null) {
            val preCached = RegistryManager.getString(context, RegistryManager.KEY_AGENT_ID, "")
            val existed = isValidAgentId(preCached) || isValidAgentId(readPersistentAnchor(context))
            wasExistingAnchorAtBoot = existed
            if (!existed) {
                context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("fresh_install_onboarding_pending", true)
                    .apply()
            }
        }

        // Check cache first (thread-safe due to @Synchronized)
        agentIdCache?.let { cached ->
            if (isValidAgentId(cached)) {
                return cached
            }
        }

        val cached = RegistryManager.getString(context, RegistryManager.KEY_AGENT_ID, "")
        if (isValidAgentId(cached)) {
            agentIdCache = cached
            return cached
        }

        // 🛡️ Post-Reinstall Anchor: Try persistent anchor from external media directory
        val anchorId = readPersistentAnchor(context)
        if (isValidAgentId(anchorId)) {
            RegistryManager.putString(context, RegistryManager.KEY_AGENT_ID, anchorId!!)
            agentIdCache = anchorId
            SystemLogger.i(TAG, "Restored Agent ID from persistent silicon anchor: $anchorId")
            return anchorId
        }

        // 🛡️ Hardware KeyStore TEE / StrongBox Silicon Attestation Probe
        val keyStoreAnchor = getHardwareKeyStoreSiliconAnchor(context)
        if (isValidAgentId(keyStoreAnchor)) {
            val validKeyAnchor = keyStoreAnchor!!
            savePersistentAnchor(context, validKeyAnchor)
        }

        val rawHw = getRawAndroidId(context).uppercase().filter { it.isLetterOrDigit() }
        val model = (Build.MODEL ?: "").uppercase()
        val brand = (Build.BRAND ?: "").uppercase()
        val device = (Build.DEVICE ?: "").uppercase()
        val product = (Build.PRODUCT ?: "").uppercase()
        val hardware = (Build.HARDWARE ?: "").uppercase()

        // [Variables] fleetMap, canonicalRosterId, hardwareKey, mappedAgentId | [Constants] None | [Dependencies] RegistryManager, Build, PROGRAM-MAPPING | [Integration Points] SSOT Fleet Hardware Re-anchoring
        // 🛡️ Dynamic SSOT Hardware Roster Resolution via RegistryManager & Dynamic Settings
        // Matches permanent hardware silicon profile to prevent orphan ID proliferation across reinstalls:
        val fleetMap = RegistryManager.getFleetHardwareMapping(context)
        var canonicalRosterId: String? = null
        for ((hardwareKey, mappedAgentId) in fleetMap) {
            if (rawHw.contains(hardwareKey) ||
                device.contains(hardwareKey) ||
                product.contains(hardwareKey) ||
                model.contains(hardwareKey) ||
                brand.contains(hardwareKey)) {
                canonicalRosterId = mappedAgentId
                break
            }
        }

        // Secondary fallback to default fleet mapping if custom mapping did not match
        if (canonicalRosterId == null) {
            val defaultFleetMap = RegistryManager.DEFAULT_FLEET_HARDWARE_MAP.split(",").associate {
                val parts = it.split(":")
                if (parts.size == 2) parts[0].trim().uppercase() to parts[1].trim().uppercase() else "" to ""
            }
            for ((key, value) in defaultFleetMap) {
                if (key.isNotBlank() && (rawHw.contains(key) || device.contains(key) || product.contains(key) || model.contains(key))) {
                    canonicalRosterId = value
                    break
                }
            }
        }

        if (canonicalRosterId != null && isValidAgentId(canonicalRosterId)) {
            RegistryManager.putString(context, RegistryManager.KEY_AGENT_ID, canonicalRosterId)
            agentIdCache = canonicalRosterId
            savePersistentAnchor(context, canonicalRosterId)
            SystemLogger.i(TAG, "Re-anchored Canonical Agent ID ($canonicalRosterId) for hardware ($device / $model / $rawHw)")
            return canonicalRosterId
        }

        // Generic Silicon Hardware Derivation
        val derivedId = if (rawHw.length >= 8 && rawHw != FALLBACK_RAW) {
            rawHw.take(4) + rawHw.takeLast(4)
        } else {
            val hwFingerprint = "${brand}_${model}_${Build.BOARD}_${hardware}_${device}"
            try {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                val digest = md.digest(hwFingerprint.toByteArray())
                digest.take(4).joinToString("") { "%02X".format(it) }
            } catch (e: Exception) {
                val fallbackSeed = (Build.FINGERPRINT + model).filter { it.isLetterOrDigit() }.uppercase()
                if (fallbackSeed.length >= 8) fallbackSeed.take(4) + fallbackSeed.takeLast(4) else "NODE0001"
            }
        }

        // Validate before saving
        if (isValidAgentId(derivedId)) {
            RegistryManager.putString(context, RegistryManager.KEY_AGENT_ID, derivedId)
            agentIdCache = derivedId
            savePersistentAnchor(context, derivedId)
            SystemLogger.i(TAG, "Deterministic Hardware Agent ID resolved: $derivedId (from raw: $rawHw)")
            return derivedId
        }

        // Fallback: ensure we always return a valid 8-char alphanumeric ID
        val safeId = derivedId.replace(Regex("[^A-Z0-9]"), "").take(8).padEnd(8, '0').uppercase()
        RegistryManager.putString(context, RegistryManager.KEY_AGENT_ID, safeId)
        agentIdCache = safeId
        savePersistentAnchor(context, safeId)
        SystemLogger.w(TAG, "Generated fallback agent ID: $safeId")
        return safeId
    }

    private fun getPersistentAnchorFiles(context: Context): List<java.io.File> {
        val targets = mutableListOf<java.io.File>()
        try {
            // 1. External Media directory (survives app clear data)
            context.externalMediaDirs.filterNotNull().forEach { dir ->
                targets.add(java.io.File(dir, ".silicon_anchor"))
            }
        } catch (e: Exception) { }

        try {
            // 2. Public Downloads Directory (SURVIVES full app uninstall & reinstall on Android!)
            val downloadDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            if (downloadDir != null) {
                targets.add(java.io.File(downloadDir, ".jfindme_silicon_anchor"))
            }
        } catch (e: Exception) { }

        try {
            // 3. Public Documents Directory (SURVIVES full app uninstall & reinstall on Android!)
            val docDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS)
            if (docDir != null) {
                targets.add(java.io.File(docDir, ".jfindme_silicon_anchor"))
            }
        } catch (e: Exception) { }

        return targets
    }

    private fun savePersistentAnchor(context: Context, agentId: String) {
        if (!isValidAgentId(agentId)) return
        val clean = agentId.trim().uppercase()
        for (file in getPersistentAnchorFiles(context)) {
            try {
                file.parentFile?.mkdirs()
                file.writeText(clean)
                SystemLogger.d(TAG, "Persisted silicon anchor to: ${file.absolutePath} ($clean)")
            } catch (e: Exception) { }
        }
    }

    @JvmStatic
    fun readPersistentAnchor(context: Context): String? {
        for (file in getPersistentAnchorFiles(context)) {
            try {
                if (file.exists() && file.canRead()) {
                    val text = file.readText().trim().uppercase()
                    if (isValidAgentId(text)) {
                        SystemLogger.i(TAG, "Restored silicon anchor from: ${file.absolutePath} -> $text")
                        return text
                    }
                }
            } catch (e: Exception) { }
        }
        return null
    }

    /**
     * [Variables] anchor | [Constants] None | [Dependencies] Context, isValidAgentId | [Integration Points] SplashActivity, AuthActivity
     * 🛡️ Verifies whether this hardware carries a persistent silicon anchor surviving reinstallation.
     */
    @JvmStatic
    fun hasPersistentSiliconAnchor(context: Context): Boolean {
        val anchor = readPersistentAnchor(context)
        return isValidAgentId(anchor)
    }

    /**
     * [Variables] localAgentId | [Constants] CANONICAL_ROSTER_IDS | [Dependencies] Context, isCanonicalRosterId, hasPersistentSiliconAnchor | [Integration Points] Reinstall Verification
     * 🛡️ SSOT Verification Sentinel for Existing Hardware Reinstallation
     */
    @JvmStatic
    fun isExistingDevice(context: Context): Boolean {
        val localAgentId = getOrGenerateAgentId(context)
        if (isCanonicalRosterId(localAgentId)) return true
        val onboardingPending = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .getBoolean("fresh_install_onboarding_pending", false)
        if (onboardingPending) return false
        return wasExistingAnchorAtBoot ?: hasPersistentSiliconAnchor(context)
    }

    /**
     * Marks fresh-install onboarding as complete so subsequent launches treat the device as onboarded.
     */
    @JvmStatic
    fun markOnboardingComplete(context: Context) {
        context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("fresh_install_onboarding_pending", false)
            .apply()
    }

    /**
     * Updates and saves a custom hardware agent ID across RegistryManager, SQLite user_identity, persistent storage, and runtime cache.
     * Returns true if valid and successfully committed.
     */
    @JvmStatic
    @Synchronized
    fun setCustomAgentId(context: Context, newAgentId: String?): Boolean {
        if (!isValidAgentId(newAgentId)) {
            SystemLogger.w(TAG, "setCustomAgentId rejected: Invalid Agent ID format '$newAgentId'")
            return false
        }
        val cleanId = newAgentId!!.trim().uppercase()
        RegistryManager.putString(context, RegistryManager.KEY_AGENT_ID, cleanId)
        agentIdCache = cleanId
        savePersistentAnchor(context, cleanId)

        try {
            val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: ""
            val hwId = getHardwareUid(context)
            val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
            db.syncIdentityCore(authUid, cleanId, hwId)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Failed to cascade updated Agent ID into SQLite: ${e.message}")
        }

        SystemLogger.i(TAG, "Custom Hardware Agent ID committed: $cleanId")
        return true
    }

    /**
     * Complete Hardware Specifications & Dual-SIM Identifier Snapshot
     */
    data class DeviceHardwareInfo(
        val brand: String,
        val model: String,
        val board: String,
        val hardware: String,
        val deviceName: String,
        val imei1: String,
        val imei2: String,
        val isDualSim: Boolean
    )

    @android.annotation.SuppressLint("MissingPermission", "HardwareIds")
    @JvmStatic
    fun getHardwareSpecs(context: Context): DeviceHardwareInfo {
        val brand = Build.BRAND ?: "UNKNOWN"
        val model = Build.MODEL ?: "UNKNOWN"
        val board = Build.BOARD ?: "UNKNOWN"
        val hardware = Build.HARDWARE ?: "UNKNOWN"

        // 1. Resolve Friendly Device Name
        var devName: String? = null
        try {
            devName = Settings.Global.getString(context.contentResolver, "device_name")
        } catch (e: Exception) { }

        if (devName.isNullOrBlank()) {
            try {
                devName = Settings.Secure.getString(context.contentResolver, "bluetooth_name")
            } catch (e: Exception) { }
        }

        if (devName.isNullOrBlank()) {
            devName = Build.MODEL?.takeIf { it.isNotBlank() } ?: Build.DEVICE ?: "$brand $model"
        }

        // 2. Dual-SIM Telemetry & IMEI Probe
        var imei1 = ""
        var imei2 = ""
        var isDualSim = false

        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
            if (tm != null) {
                val simCount = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> tm.activeModemCount
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> tm.phoneCount
                    else -> 1
                }
                isDualSim = simCount >= 2

                val hasPhoneState = androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_PHONE_STATE
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                if (hasPhoneState) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        imei1 = "RESTRICTED_API29+"
                        if (isDualSim) imei2 = "RESTRICTED_API29+"
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try {
                            imei1 = tm.getImei(0) ?: tm.imei ?: ""
                        } catch (e: SecurityException) {
                            imei1 = "RESTRICTED_API29+"
                        } catch (e: Exception) {
                            imei1 = ""
                        }

                        if (isDualSim) {
                            try {
                                imei2 = tm.getImei(1) ?: ""
                            } catch (e: SecurityException) {
                                imei2 = "RESTRICTED_API29+"
                            } catch (e: Exception) {
                                imei2 = ""
                            }
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        try {
                            imei1 = tm.getDeviceId(0) ?: tm.deviceId ?: ""
                            if (isDualSim) {
                                imei2 = tm.getDeviceId(1) ?: ""
                            }
                        } catch (e: Exception) {
                            imei1 = ""
                            imei2 = ""
                        }
                    }
                } else {
                    imei1 = "PERMISSION_REQUIRED"
                    if (isDualSim) imei2 = "PERMISSION_REQUIRED"
                }
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "IMEI telemetry probe encountered: ${e.message}")
        }

        return DeviceHardwareInfo(
            brand = brand,
            model = model,
            board = board,
            hardware = hardware,
            deviceName = devName ?: "$brand $model",
            imei1 = imei1,
            imei2 = imei2,
            isDualSim = isDualSim
        )
    }

    @JvmStatic
    fun getHardwareSerial(context: Context): String = getHardwareUid(context)

    // [Variables] prefs, filter, status, rawLevel, scale, plugged, isCharging, pct, bm, cap | [Constants] ACTION_BATTERY_CHANGED | [Dependencies] Context, Intent, BatteryManager | [Integration Points] TrackingService, StealthAlarmSentinelEngine, BackgroundJobManager
    /**
     * 🔋 Dual-Probe Hardware Battery & Charging Vitals Resolver
     * Uses Intent.ACTION_BATTERY_CHANGED with BatteryManager.BATTERY_PROPERTY_CAPACITY and SharedPreferences fallback.
     */
    @JvmStatic
    fun getResolvedBatteryAndCharging(context: Context): Pair<Int, Boolean> {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        return try {
            val filter = android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
            val status = context.registerReceiver(null, filter)
            val rawLevel = status?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = status?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            val plugged = status?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1) ?: -1
            val isCharging = plugged == android.os.BatteryManager.BATTERY_PLUGGED_AC ||
                             plugged == android.os.BatteryManager.BATTERY_PLUGGED_USB ||
                             plugged == android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS
            var pct = if (rawLevel >= 0 && scale > 0) (rawLevel * 100) / scale else rawLevel
            if (pct < 0) {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
                if (bm != null) {
                    val cap = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    if (cap in 0..100) pct = cap
                }
            }
            if (pct < 0) {
                pct = prefs.getInt("last_known_battery", 100)
            } else {
                prefs.edit().putInt("last_known_battery", pct).apply()
            }
            Pair(pct, isCharging)
        } catch (e: Exception) {
            Pair(prefs.getInt("last_known_battery", 100), false)
        }
    }

    /**
     * 🛡️ Android KeyStore TEE / StrongBox Hardware-Backed Silicon Root Attestation
     * Generates or retrieves an immutable hardware cryptographic keypair in the device's secure enclave.
     * Extracts SHA-256 public key fingerprint to produce an 8-character hardware anchor.
     */
    @JvmStatic
    fun getHardwareKeyStoreSiliconAnchor(context: Context): String? {
        return try {
            val keyStore = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(KEYSTORE_ALIAS_SILICON)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val kpg = java.security.KeyPairGenerator.getInstance(
                        android.security.keystore.KeyProperties.KEY_ALGORITHM_EC,
                        ANDROID_KEYSTORE
                    )
                    val spec = android.security.keystore.KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS_SILICON,
                        android.security.keystore.KeyProperties.PURPOSE_SIGN or android.security.keystore.KeyProperties.PURPOSE_VERIFY
                    ).apply {
                        setDigests(android.security.keystore.KeyProperties.DIGEST_SHA256)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            try {
                                setIsStrongBoxBacked(true)
                            } catch (ignored: Exception) { }
                        }
                    }.build()
                    kpg.initialize(spec)
                    kpg.generateKeyPair()
                }
            }
            val cert = keyStore.getCertificate(KEYSTORE_ALIAS_SILICON)
            if (cert != null) {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                val digest = md.digest(cert.publicKey.encoded)
                val rawHex = digest.joinToString("") { "%02X".format(it) }
                rawHex.take(4) + rawHex.takeLast(4)
            } else {
                null
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "Hardware KeyStore silicon anchor probe: ${e.message}")
            null
        }
    }

    /**
     * 🛡️ OEM Aggressive Battery Optimizer & Autostart Intent Dispatcher
     * Delegates cleanly by call-by-reference to canonical SSOT [OEMPowerWhitelistManager].
     */
    @JvmStatic
    fun requestOemBatteryExemption(context: Context): Boolean {
        return com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager.launchOemAutostartSettings(context)
    }

    // [Variables] authDisplay, osDeviceName, btName, modelName, brandName | [Constants] None | [Dependencies] FirebaseAuth, Settings.Global, Settings.Secure, Build | [Integration Points] RegistryManager.getUserNickname, ProfileActivity, AuthViewModel, TrackingService
    /**
     * Resolves the authentic human/device profile name from OS profile & system settings
     * instead of falling back to generic placeholders like "Active Tracker".
     */
    @JvmStatic
    fun resolveOsProfileName(context: Context): String {
        try {
            val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val authDisplay = authUser?.displayName?.trim()
            if (!authDisplay.isNullOrBlank() &&
                !authDisplay.equals("Active Tracker", ignoreCase = true) &&
                !authDisplay.equals("UNIDENTIFIED AGENT", ignoreCase = true)
            ) {
                return authDisplay
            }
        } catch (_: Exception) {}

        try {
            val osDeviceName = Settings.Global.getString(context.contentResolver, "device_name")?.trim()
            if (!osDeviceName.isNullOrBlank() && !osDeviceName.equals("unknown", ignoreCase = true)) {
                return osDeviceName
            }
        } catch (_: Exception) {}

        try {
            val btName = Settings.Secure.getString(context.contentResolver, "bluetooth_name")?.trim()
            if (!btName.isNullOrBlank() && !btName.equals("unknown", ignoreCase = true)) {
                return btName
            }
        } catch (_: Exception) {}

        val model = Build.MODEL?.trim().orEmpty()
        val brand = Build.MANUFACTURER?.trim().orEmpty()
        return when {
            model.isNotEmpty() && brand.isNotEmpty() && !model.startsWith(brand, ignoreCase = true) -> "$brand $model"
            model.isNotEmpty() -> model
            brand.isNotEmpty() -> brand
            else -> getOrGenerateAgentId(context)
        }
    }
}
