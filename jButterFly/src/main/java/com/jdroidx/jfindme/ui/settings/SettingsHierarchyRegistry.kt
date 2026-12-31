package com.jdroidx.jfindme.ui.settings

import android.content.Context
import com.jdroidx.jfindme.BuildConfig
import com.jdroidx.jfindme.R
import com.jdroidx.jfindme.engine.alert.NotificationPolicyController
import com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager
import com.jdroidx.jfindme.service.BackgroundJobManager
import com.jdroidx.jfindme.utils.RegistryManager

/**
 * 🗂️ SettingsHierarchyRegistry: Single Source of Truth (SSOT) Catalog for the 11-Category
 * Android OS Settings Hierarchy, Live Dynamic Summary Evaluators, and Global Search Index.
 *
 * [Variables] categories, searchEntries, ctx, prefs
 * [Constants] CATEGORY_* IDs (11 canonical categories)
 * [Dependencies] RegistryManager, ProfilePermissionsManager, NotificationPolicyController, BackgroundJobManager
 * [Integration Points] SettingsActivity.java, SettingsPageNavigator.java, NotifActivity.java, PrivacyActivity.java
 */
object SettingsHierarchyRegistry {

    const val CATEGORY_PERMISSIONS = "CATEGORY_PERMISSIONS"
    const val CATEGORY_NOTIFICATIONS = "CATEGORY_NOTIFICATIONS"
    const val CATEGORY_SECURITY_IDENTITY = "CATEGORY_SECURITY_IDENTITY"
    const val CATEGORY_LOCATION_CADENCE = "CATEGORY_LOCATION_CADENCE"
    const val CATEGORY_GEOFENCING = "CATEGORY_GEOFENCING"
    const val CATEGORY_RAG_THRESHOLDS = "CATEGORY_RAG_THRESHOLDS"
    const val CATEGORY_BUTTERFLY_POINT = "CATEGORY_BUTTERFLY_POINT"
    const val CATEGORY_EMERGENCY_SOS = "CATEGORY_EMERGENCY_SOS"
    const val CATEGORY_VAULT_SPARK_FAILOVER = "CATEGORY_VAULT_SPARK_FAILOVER"
    const val CATEGORY_MAP_AESTHETICS = "CATEGORY_MAP_AESTHETICS"
    const val CATEGORY_SCREEN_MODULES = "CATEGORY_SCREEN_MODULES"

    data class CategorySpec(
        val id: String,
        val title: String,
        val iconRes: Int,
        val searchKeywords: String,
        val summaryEvaluator: (Context) -> String,
        val badgeEvaluator: (Context) -> String?
    )

    data class SearchEntry(
        val categoryId: String,
        val subHeadingId: String?,
        val title: String,
        val subtitle: String,
        val keywords: String
    )

    @JvmStatic
    fun getCategories(): List<CategorySpec> = listOf(
        CategorySpec(
            id = CATEGORY_PERMISSIONS,
            title = "Device Permissions & Access Control",
            iconRes = R.drawable.ic_privacy_lock,
            searchKeywords = "permissions mandatory optional background oem autostart acl location camera bluetooth biometric dnd",
            summaryEvaluator = { ctx -> ProfilePermissionsManager.getDynamicSummary(ctx) },
            badgeEvaluator = { ctx ->
                val specs = ProfilePermissionsManager.getAllPermissionSpecs()
                val mandTotal = specs.count { it.isMandatory }
                val mandActive = specs.count { it.isMandatory && ProfilePermissionsManager.isEffectiveGateActive(ctx, it.key) }
                "$mandActive/$mandTotal MANDATORY"
            }
        ),
        CategorySpec(
            id = CATEGORY_NOTIFICATIONS,
            title = "System Notifications & Alert Policies",
            iconRes = R.drawable.ic_nav_notice,
            searchKeywords = "notifications alerts sos dnd bypass geofence haptic battery sharing butterfly updates forensic thermal",
            summaryEvaluator = { ctx -> NotificationPolicyController.getInstance(ctx).getDynamicSummary() },
            badgeEvaluator = { ctx ->
                val ctrl = NotificationPolicyController.getInstance(ctx)
                if (ctrl.isSosOverrideAllowed()) "SOS ON" else "MUTED"
            }
        ),
        CategorySpec(
            id = CATEGORY_SECURITY_IDENTITY,
            title = "Child Protection, Circle Identity & Privacy",
            iconRes = R.drawable.ic_privacy_lock,
            searchKeywords = "child ward protection guardian pin master purge phrase circle host prime target group role ghost mode 2fa redaction",
            summaryEvaluator = { ctx ->
                val child = if (RegistryManager.isChildWardMode(ctx)) "Child Lock ON" else "Standard Mode"
                val pin = if (RegistryManager.getGuardianPin(ctx).isNotBlank()) "PIN Set" else "No PIN"
                val grp = RegistryManager.getEffectiveActiveGroup(ctx)
                "$child · $pin · Circle: $grp"
            },
            badgeEvaluator = { ctx ->
                if (RegistryManager.isChildWardMode(ctx)) "LOCKED" else null
            }
        ),
        CategorySpec(
            id = CATEGORY_LOCATION_CADENCE,
            title = "Location Tracking, Cadence & Kalman",
            iconRes = android.R.drawable.ic_menu_myplaces,
            searchKeywords = "gps cadence ping battery optimizer stepper motion coprocessor duty cycle still vehicle walking displacement stealth dormant kalman smoothing ema os battery saver throttle",
            summaryEvaluator = { ctx ->
                val pingSec = RegistryManager.getTrackingInterval(ctx) / 1000L
                val stealthMins = RegistryManager.getStealthIntervalMins(ctx)
                val kalman = if (RegistryManager.isRoadSmoothingEnabled(ctx)) "Kalman ON" else "Raw GNSS"
                "${pingSec}s Ping · Stealth ${stealthMins}m · $kalman"
            },
            badgeEvaluator = { ctx ->
                val pingSec = RegistryManager.getTrackingInterval(ctx) / 1000L
                if (pingSec < 30L) "HIGH RATE" else "${pingSec}S"
            }
        ),
        CategorySpec(
            id = CATEGORY_GEOFENCING,
            title = "Safe Zones & Geofencing Sentinel",
            iconRes = R.drawable.ic_safe_zone,
            searchKeywords = "geofence safe zone jitter filter debounce latch centroid snap radius perimeter",
            summaryEvaluator = { ctx ->
                val rad = RegistryManager.getDefaultSafeZoneRadiusMeters(ctx)
                val jit = RegistryManager.getGeofenceJitterDebounceMs(ctx) / 1000L
                val latch = if (RegistryManager.isGeofenceLatchEnabled(ctx)) "Latch ON" else "Latch OFF"
                "Radius ${rad}m · Debounce ${jit}s · $latch"
            },
            badgeEvaluator = { ctx -> "${RegistryManager.getDefaultSafeZoneRadiusMeters(ctx)}M" }
        ),
        CategorySpec(
            id = CATEGORY_RAG_THRESHOLDS,
            title = "RAG Telemetry & Proximity Thresholds",
            iconRes = R.drawable.ic_device_health,
            searchKeywords = "rag low battery stale inactive amber critical offline red distant panel threshold radar proximity remote locate timeout",
            summaryEvaluator = { ctx ->
                val bat = RegistryManager.getLowBatteryThreshold(ctx)
                val stale = RegistryManager.getStaleInactiveMinutes(ctx)
                val dist = RegistryManager.getDistantDeviceThresholdMeters(ctx)
                "Bat <$bat% · Stale ${stale}m · Distant ${dist}m"
            },
            badgeEvaluator = { null }
        ),
        CategorySpec(
            id = CATEGORY_BUTTERFLY_POINT,
            title = "Butterfly Point Rendezvous Hub",
            iconRes = R.drawable.ic_butterfly_point,
            searchKeywords = "butterfly rendezvous meeting point arrival radius expiry hysteresis distance safeguard invitation timeout overdue grace sync availability speed approach tactical quorum",
            summaryEvaluator = { ctx ->
                val arr = RegistryManager.getButterflyArrivalRadius(ctx).toInt()
                val exp = RegistryManager.getButterflyExpiryHours(ctx)
                val days = RegistryManager.getButterflyMaxAvailabilityDays(ctx)
                val tac = RegistryManager.getButterflyTacticalRadiusKm(ctx).toInt()
                "${arr}m Arrival · ${exp}h Expiry · ${days}d Window · ${tac}km Quorum"
            },
            badgeEvaluator = { "11 RULES" }
        ),
        CategorySpec(
            id = CATEGORY_EMERGENCY_SOS,
            title = "Emergency Acoustic Siren & Panic SOS",
            iconRes = android.R.drawable.ic_lock_idle_alarm,
            searchKeywords = "siren acoustic horn vibration dnd bypass sos confirmation countdown cooldown ack timeout fanout scope cancel pin",
            summaryEvaluator = { ctx ->
                val siren = RegistryManager.getSirenDurationSec(ctx)
                val cd = RegistryManager.getSosCountdownSec(ctx)
                val scope = RegistryManager.getSosFanoutScope(ctx).uppercase()
                "Siren ${siren}s · Countdown ${cd}s · $scope"
            },
            badgeEvaluator = { ctx ->
                if (RegistryManager.isSirenDndBypassEnabled(ctx)) "DND BYPASS" else null
            }
        ),
        CategorySpec(
            id = CATEGORY_VAULT_SPARK_FAILOVER,
            title = "Offline Vault, Spark Cloud, Failover & Jobs",
            iconRes = R.drawable.ic_system_audit,
            searchKeywords = "offline queue wifi sync database vacuum retention geocode cache ttl spark quota storage cap threshold prune cadence batch bandwidth saver dead reckoning presence pulse device group fleet map ghost nodes roles failover ack sharing pairing circuit breaker sms unified id background jobs ios cross platform peer",
            summaryEvaluator = { ctx ->
                val tier = RegistryManager.getFirebasePlanTier(ctx)
                val cap = RegistryManager.getSparkDailyDownloadMb(ctx)
                val ret = RegistryManager.getStorageRetentionDays(ctx)
                val jobs = BackgroundJobManager.getAllJobs(ctx).count { it.isEnabled }
                "$tier (${cap}MB/d) · ${ret}d Vault · $jobs/14 Jobs Active"
            },
            badgeEvaluator = { ctx -> RegistryManager.getFirebasePlanTier(ctx) }
        ),
        CategorySpec(
            id = CATEGORY_MAP_AESTHETICS,
            title = "Map Display, Theme & Global Aesthetics",
            iconRes = R.drawable.ic_nav_map,
            searchKeywords = "metric imperial units clustering map render throttle cluster spacing google maps api key theme system default dark light os shade sync ui architect gallery borders radius stage",
            summaryEvaluator = { ctx ->
                val unit = if (RegistryManager.isUnitMetric(ctx)) "Metric (km/h)" else "Imperial (mph)"
                val thr = RegistryManager.getMapRenderThrottleMs(ctx)
                val themeMode = if (RegistryManager.isSystemDefaultThemeEnabled(ctx)) "OS Default"
                    else if (RegistryManager.isAestheticOsShadeSyncEnabled(ctx)) "Aesthetic+OS"
                    else "Manual Theme"
                "$unit · ${thr}ms · $themeMode"
            },
            badgeEvaluator = { ctx ->
                if (RegistryManager.isSystemDefaultThemeEnabled(ctx)) "OS SYNC" else null
            }
        ),
        CategorySpec(
            id = CATEGORY_SCREEN_MODULES,
            title = "Screen Modules & Forensic Consoles",
            iconRes = R.drawable.ic_settings_gears,
            searchKeywords = "screens modules map radar pairing sharing family friends dossier profile 3d vrm avatar crop org butterfly safezone history privacy health alerts siren vault watchdog database firebase logs update factory reset help about",
            summaryEvaluator = { "28 Operational Screens across 7 Tactical Domains" },
            badgeEvaluator = { "V${BuildConfig.VERSION_NAME}" }
        )
    )

    @JvmStatic
    fun getCategoryById(id: String?): CategorySpec? = getCategories().firstOrNull { it.id == id }

    data class ScreenFilterSpec(
        val screenClassName: String,
        val screenLabel: String,
        val categoryIds: List<String>
    )

    @JvmStatic
    fun getScreenFilterSpec(screenClassName: String?): ScreenFilterSpec? {
        if (screenClassName.isNullOrBlank()) return null
        return when (screenClassName) {
            "MapActivity", "MapActivity2", "LiveMapDashboardActivity" -> ScreenFilterSpec(
                screenClassName, "Live Map & Radar",
                listOf(CATEGORY_MAP_AESTHETICS, CATEGORY_LOCATION_CADENCE, CATEGORY_RAG_THRESHOLDS, CATEGORY_EMERGENCY_SOS, CATEGORY_GEOFENCING, CATEGORY_BUTTERFLY_POINT)
            )
            "GeofenceActivity", "GeofenceNotificationActivity" -> ScreenFilterSpec(
                screenClassName, "Safe Zones & Geofences",
                listOf(CATEGORY_GEOFENCING, CATEGORY_NOTIFICATIONS, CATEGORY_PERMISSIONS)
            )
            "ButterflyPointActivity" -> ScreenFilterSpec(
                screenClassName, "Butterfly Point Rendezvous",
                listOf(CATEGORY_BUTTERFLY_POINT, CATEGORY_NOTIFICATIONS, CATEGORY_LOCATION_CADENCE)
            )
            "PrivacyActivity" -> ScreenFilterSpec(
                screenClassName, "Privacy & Identity Security",
                listOf(CATEGORY_SECURITY_IDENTITY, CATEGORY_PERMISSIONS, CATEGORY_NOTIFICATIONS)
            )
            "FamilyFriendsActivity", "PersonDetailsActivity", "GroupActivity", "DeviceSharingActivity", "NetworkGatewayActivity" -> ScreenFilterSpec(
                screenClassName, "Circle Mesh & Sharing",
                listOf(CATEGORY_SECURITY_IDENTITY, CATEGORY_PERMISSIONS, CATEGORY_VAULT_SPARK_FAILOVER, CATEGORY_NOTIFICATIONS)
            )
            "ProfileActivity", "AvatarEditorActivity", "AvatarCropActivity", "OrgActivity", "AuthActivity" -> ScreenFilterSpec(
                screenClassName, "Identity & Profile",
                listOf(CATEGORY_SECURITY_IDENTITY, CATEGORY_PERMISSIONS, CATEGORY_MAP_AESTHETICS)
            )
            "HealthActivity", "HistoryActivity" -> ScreenFilterSpec(
                screenClassName, "Health, Vitals & Location History",
                listOf(CATEGORY_RAG_THRESHOLDS, CATEGORY_LOCATION_CADENCE, CATEGORY_VAULT_SPARK_FAILOVER)
            )
            "NotifActivity", "InboxActivity", "AcousticSirenActivity" -> ScreenFilterSpec(
                screenClassName, "Notifications & Acoustic Siren",
                listOf(CATEGORY_NOTIFICATIONS, CATEGORY_EMERGENCY_SOS, CATEGORY_PERMISSIONS)
            )
            "ForensicVaultExplorerActivity", "WatchDogAuditActivity", "DatabaseManagementActivity", "FirebaseCloudMatrixActivity", "SystemLogActivity", "SystemUpdateActivity", "FactoryResetActivity" -> ScreenFilterSpec(
                screenClassName, "Vault, Diagnostics & Maintenance",
                listOf(CATEGORY_VAULT_SPARK_FAILOVER, CATEGORY_SCREEN_MODULES, CATEGORY_SECURITY_IDENTITY)
            )
            "UiConfigActivity", "UiGalleryActivity", "AboutActivity", "HelpSupportActivity" -> ScreenFilterSpec(
                screenClassName, "Theme, UI & App Info",
                listOf(CATEGORY_MAP_AESTHETICS, CATEGORY_SCREEN_MODULES)
            )
            else -> ScreenFilterSpec(
                screenClassName, screenClassName.removeSuffix("Activity"),
                listOf(CATEGORY_PERMISSIONS, CATEGORY_NOTIFICATIONS, CATEGORY_MAP_AESTHETICS)
            )
        }
    }

    @JvmStatic
    fun getGlobalSearchEntries(): List<SearchEntry> = listOf(
        SearchEntry(CATEGORY_PERMISSIONS, "SUB_MANDATORY", "Essential App Requirements", "Approximate Location & Phone Network", "gps location phone notifications essential mandatory permission"),
        SearchEntry(CATEGORY_PERMISSIONS, "SUB_OEM", "24/7 Background Protection", "Always-on location, Battery saver bypass & clean-up protection", "background location battery doze exact alarm autostart xiaomi samsung oppo vivo"),
        SearchEntry(CATEGORY_PERMISSIONS, "SUB_OPTIONAL", "Extra Features & Sensors", "Driving GPS, Camera, Photos, Bluetooth, Emergency Siren", "camera media bluetooth mesh dnd siren install biometric optional"),
        SearchEntry(CATEGORY_PERMISSIONS, "SUB_ACL", "Recommended Safety Sharing", "Live sharing, Travel history, Safe zones, Cloud backup", "sharing live tracking history geofence admin ghost cloud backup"),

        SearchEntry(CATEGORY_NOTIFICATIONS, "SUB_CRITICAL", "Critical Security & SOS Alerts", "Auth & Security (Mandatory), Panic SOS Override, GPS Off, Perm Revoked", "auth security sos panic gps off permissions revoked"),
        SearchEntry(CATEGORY_NOTIFICATIONS, "SUB_TACTICAL", "Geofence, Haptic & Battery Alerts", "Perimeter Breach, 10s Persistent Haptic, Local Banner, Cloud FCM, Battery, Silent Sentinel", "geofence haptic 10s vibration sound banner fcm battery silent sentinel"),
        SearchEntry(CATEGORY_NOTIFICATIONS, "SUB_MESH", "Circle, Mesh & Rendezvous Alerts", "Device Sharing Sync, Butterfly Rendezvous & Quorum", "device sharing mesh butterfly rendezvous quorum"),
        SearchEntry(CATEGORY_NOTIFICATIONS, "SUB_DIAGNOSTIC", "Connectivity & Performance Notices", "Network Timeout, Power Off, Root/Jailbreak, Updates, Forensic, DB Bloat, Latency, Thermal", "network power root jailbreak update db bloat latency thermal"),

        SearchEntry(CATEGORY_SECURITY_IDENTITY, "SUB_LOCK", "Child Protection & Master Guardian PIN", "Child/Ward Mode, Guardian PIN, Purge Safety Password, Pairing PIN TTL, Role Keywords, Unlink Protection", "child ward pin purge password pairing ttl guardian role keywords unlink protection anti-tamper"),
        SearchEntry(CATEGORY_SECURITY_IDENTITY, "SUB_CIRCLE", "Circle Identity, Anchors & Sharing Defaults", "Primary Target ID/Name, Circle Host ID/Name, Active Circle, Local Role, Friends Default Permission Mask, Block Transitive Friend Sharing, Strict Roster Isolation", "target host circle group role guardian sharing default gps sos deny friend permission mask transitive roster isolation KEY_FRIEND_DEFAULT_PERM_MASK"),
        SearchEntry(CATEGORY_SECURITY_IDENTITY, "SUB_PRIVACY", "Privacy, Ghost Mode & Redaction", "Ghost Mode, Pause Window, 2FA, Redaction Matrix, Hardware Diagnostic Sweep", "ghost mode 2fa strict redaction root diagnostic privacy"),

        SearchEntry(CATEGORY_LOCATION_CADENCE, "SUB_CADENCE", "GPS Cadence, Battery & Stealth", "Ping Stepper/Presets, OEM Shield, Stealth Dormant Cadence, Wake-Up Catch-Up Ping, GPS Prompt Cooldown, GNSS Resume Grace, Online ACK Freshness, Displacement, Strict GNSS", "ping interval cadence stepper battery optimizer stealth wakeup catchup unlock network gps prompt cooldown grace online ack freshness watchdog liveness displacement accuracy"),
        SearchEntry(CATEGORY_LOCATION_CADENCE, "SUB_MOTION", "Motion Co-Processor & Duty Cycles", "Activity recognition hardware co-processor, still/car/walk duty cycles, high-frequency driving mode toggle", "motion coprocessor still vehicle walking duty cycle activity recognition driving high frequency"),
        SearchEntry(CATEGORY_LOCATION_CADENCE, "SUB_KALMAN", "Road Alignment & 2D Kalman Filtering", "Road alignment drift smoothing, 2D Kalman filter, heading EMA factor, measurement noise R", "kalman road alignment smoothing heading ema noise r drift"),

        // Category 05: Safe Zones & Geofencing Sentinel
        SearchEntry(CATEGORY_GEOFENCING, "SUB_GEO_JITTER", "Perimeter Jitter & Temporal Debounce", "Boundary anti-flutter, debounce duration (5s..60s)", "geofence jitter filter debounce flutter"),
        SearchEntry(CATEGORY_GEOFENCING, "SUB_GEO_LATCH", "Boundary Transitions, Latch & Dwell Relaxation", "Dormancy state latch, safe-zone dwell duration (5m), silent pause (G6), RTDB V2 pipeline, 30-day TTL, Family Only (PERM_GEOFENCE)", "geofence latch dormancy duplicate trigger transition dwell duration silent pause retention ttl v2 pipeline family only perm_geofence"),
        SearchEntry(CATEGORY_GEOFENCING, "SUB_GEO_CENTROID", "Centroid Snapping & Drift Suppression", "Snap GPS fixes to safe zone centroid when inside boundary", "geofence snap centroid indoor drift suppression"),
        SearchEntry(CATEGORY_GEOFENCING, "SUB_GEO_RADIUS", "Default Zone Geometry & Radius Standards", "Base safe zone perimeter radius (50m..1000m)", "geofence default radius safe zone circle geometry"),

        // Category 06: RAG Telemetry & Proximity Thresholds
        SearchEntry(CATEGORY_RAG_THRESHOLDS, "SUB_RAG_BATTERY_HEARTBEAT", "Battery & Heartbeat Distress Thresholds", "Low battery alert % (10..25%), stale inactive amber, critical offline red", "rag low battery threshold stale inactive amber critical offline red"),
        SearchEntry(CATEGORY_RAG_THRESHOLDS, "SUB_RAG_SPATIAL_PROXIMITY", "Spatial Proximity, Radar & Floating HUD", "Distant device panel (25m..1000m, default 50m), radar sky blue radius, remote locate timeout", "rag distant device hud panel radar proximity radius remote locate timeout"),

        // Category 07: Butterfly Point Rendezvous Hub (11 Rules)
        SearchEntry(CATEGORY_BUTTERFLY_POINT, "SUB_BF_SPATIAL", "Spatial Perimeter & Safeguards (4 Rules)", "Arrival detection (50m..200m), hysteresis deadband, max distance safeguard, tactical quorum", "butterfly spatial arrival radius hysteresis deadband distance safeguard tactical quorum"),
        SearchEntry(CATEGORY_BUTTERFLY_POINT, "SUB_BF_TEMPORAL", "Temporal Windows & Lifecycle (5 Rules)", "Rendezvous lifespan (6h..48h), invitation timeout, overdue grace, availability window, approach monitor", "butterfly temporal expiry lifespan invitation timeout overdue grace availability approach"),
        SearchEntry(CATEGORY_BUTTERFLY_POINT, "SUB_BF_MOTION", "Motion Dynamics & Sync Cadence (2 Rules)", "Foreground telemetry interval (3s..10s), nominal travel speed (km/h) for ETA estimation", "butterfly motion cadence sync interval nominal travel speed eta"),

        // Category 08: Emergency Acoustic Siren & Panic SOS
        SearchEntry(CATEGORY_EMERGENCY_SOS, "SUB_SOS_BEACON", "Acoustic Siren & Hardware Flash Beacon", "Auto-silence duration, continuous haptic vibration, DND audio 100% override", "siren acoustic horn duration vibration dnd bypass audio override"),
        SearchEntry(CATEGORY_EMERGENCY_SOS, "SUB_SOS_DISPATCH", "SOS Confirmation, Cooldown & Security Lock", "Confirmation countdown abort, cooldown lockout, ACK timeout, fan-out scope, Siren Dispatch Scope Family Only, Guardian PIN disarm", "sos confirmation countdown cooldown lockout ack timeout fanout broadcast pin cancel disarm siren family only perm_siren"),

        // Category 09: Offline Vault, Spark Cloud, Failover & Jobs
        SearchEntry(CATEGORY_VAULT_SPARK_FAILOVER, "SUB_VAULT", "Offline Vault, Retention & 7 DB TTLs", "Queue Capacity, Wi-Fi Sync, Storage Retention & Vacuum, Geocode Cache, DB Engine TTLs, RTDB Cache Ceiling, Sync Batch & Timeout", "offline queue wifi vacuum retention geocode cache ttl sync syslog p2p watchdog alert page limit rtdb cache mb batch size timeout"),
        SearchEntry(CATEGORY_VAULT_SPARK_FAILOVER, "SUB_SPARK", "Firebase Spark Quota & Fleet Maps", "Spark/Blaze Tier, Daily/Monthly Caps, Bandwidth Saver, Dead Reckoning, Presence Pulse, Anti-Jump Speed/Accuracy/Radius/Window, Fleet Map, Ghost Blacklist, Role Matrix", "firebase spark blaze quota bandwidth dead reckoning presence pulse anti jump speed accuracy radius window group fleet map ghost blacklist roles"),
        SearchEntry(CATEGORY_VAULT_SPARK_FAILOVER, "SUB_FAILOVER", "Telemetry Failover & Closed-Loop", "Server ACK Timeout, Sharing Timeout, Pairing Timeout, Node Auth Cooldown, Circuit Breaker, SMS Beacon, Unified ID Sync", "failover ack sharing pairing node auth cooldown retry circuit breaker sms unified device id"),
        SearchEntry(CATEGORY_VAULT_SPARK_FAILOVER, "SUB_JOBS", "14 Background Jobs & Sentinels", "Configure Intervals, Pause/Activate, & RUN NOW across all 14 Workers", "background jobs workers sentinel tracking watchdog geofence sim forensic siren presence offline fcm stream update vacuum stealth"),

        // Category 10: Map Display, Theme & Global Aesthetics
        SearchEntry(CATEGORY_MAP_AESTHETICS, "SUB_MAP_RENDER", "Map Rendering, Clustering & Anti-Overlap", "Smart avatar clustering (10m), render throttle window (50ms..250ms), cluster spacing (dp), heatmap thermal radius & opacity", "map smart avatar clustering render throttle cluster spacing anti-overlap heatmap thermal radius opacity"),
        SearchEntry(CATEGORY_MAP_AESTHETICS, "SUB_MAP_CREDS", "Map Credentials & Measurement Units", "Metric (km/h) / Imperial (mph) toggle, Google Cloud Maps API key configuration", "map units metric imperial kmh mph google maps api key credentials"),
        SearchEntry(CATEGORY_MAP_AESTHETICS, "SUB_MAP_THEME", "Visual Theme & UI Gallery Consoles", "System Default (Android OS Theme) vs Global Aesthetic (Silver Slate Default), Stage Density, Borders vs Shadows, Corner Radius, UI Architect & Gallery", "theme system default dark light os color schema wallpaper silver slate global aesthetic shade sync stage density borders shadows radius ui architect gallery design tokens icons style"),

        // Category 11: Screen Modules & Forensic Consoles
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_MAPS", "Tactical Live Maps & Radar", "Primary Live Map, Tactical Dual-Pane Radar HUD", "map live vector marker radar hud tactical telemetry"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_MESH", "Circle Mesh & Pairing Gateways", "Network Pairing Gateway, Device Sharing Delegation, Family Roster, Member Dossier ACL", "pairing qr code pin sharing mesh family friends roster member dossier acl"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_IDENTITY", "User Identity, 3D Avatar & Governance", "Pupil Identity Profile, 3D VRM Avatar Editor, Biometric Crop, Enterprise Organization", "profile identity 3d vrm avatar editor crop enterprise org tenant"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_GEOSPATIAL", "Geospatial & Safe Zone Cluster", "Butterfly Rendezvous Hub, Safe Zone Manager, Transition Audit Ledger, Location Logs Replay", "butterfly rendezvous safe zone geofence transition audit location replay"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_PRIVACY", "Device Privacy, Health & Alerts", "Permissions Hub, Identity Security, Device Health & Vitals, Sync Inbox, Acoustic Siren", "permissions privacy health battery vitals notifications alerts acoustic siren"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_VAULT", "Forensic Vault, Audit & Diagnostics", "Encrypted Forensic Vault, Watchdog Sentinel, 17 SQLite Tables Mgmt, Firebase Cloud Matrix, System Logs", "forensic vault watchdog sqlite database vacuum firebase cloud matrix system logs"),
        SearchEntry(CATEGORY_SCREEN_MODULES, "SUB_MOD_MAINTENANCE", "System Update, Purge & Maintenance", "Silent Update, Factory Reset Purge, Help & Support Center, About Manifest & Licensing", "update factory reset purge wipe help support about manifest")
    )
}
