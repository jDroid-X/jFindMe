/* And2Io Model SSOT — jFindMe / jButterFly (com.jdroidx.jfindme) -> <app>.ipa
 * OOPS MVC Layer: MODEL (Single Source of Truth, Valuebase Settings, StorageAdapter, Validation, Checksum)
 * Target OS Span: iOS 4.0 (2010) through Current iOS (2026)
 */
(function (global) {
  "use strict";

  const SCHEMA_VERSION = 2;
  const MASTER_KEY = "and2io_master_v2";
  const SUBMASTER_KEY = "and2io_submaster_v2";
  const TX_KEY = "and2io_tx_v2";
  const STORAGE_KEY = "and2io_state_v2";
  const LEGACY_STORAGE_KEY = "and2io_state_v1";

  // Editable Valuebase Defaults (exposed in UI Settings Screen grouped into 3 sub-groups — zero hardcoded magic values)
  const DEFAULT_SETTINGS = {
    // Group 1: Pipeline & Classification
    defaultTargetEra: "ios_18_26",   // Default iOS era when resetting workspace
    autoRunPipelineOnSync: true,     // If true, Sync Android automatically runs Col 2 -> Col 3 closed-loop
    strictEraMode: false,            // If true, DEGRADED/SHIM items move into Col 2 strictly
    deliveryTrack: "native_ipa",     // "native_ipa" (Track A: iOS 15/16+) | "legacy_pwa" (Track B: iOS 4-14)
    // Group 2: App Identity & Export Templates
    appDisplayName: "jButterFly",
    appVersion: "1.0.0",             // Synced with version.properties (VERSION_MAJOR.MINOR.PATCH)
    appVersionCode: 97,              // Synced with version.properties (VERSION_CODE)
    packageId: "com.jdroidx.jfindme",
    exportPrefix: "and2io-parity",
    iosGeofenceMaxRegions: 20,       // Apple CLCircularRegion simultaneous monitoring cap
    iosOtaBaseUrl: "https://media.githubusercontent.com/media/jDroid-X/jButterfly/main/jButterFly_iOS",
    // Group 3: UI, Telemetry & Notifications
    searchDebounceMs: 120,           // Debounce delay for search filtering
    maxAuditLogs: 120,               // Bounded ring-buffer for audit trail
    toastDurationMs: 3600,           // Bottom-right slide toast auto-dismiss (ms)
    densityMode: "detailed",         // "compact" | "detailed"
    // Live toolbar filter state (persisted, not a static threshold)
    showOnlyNewOrDrift: false
  };

  const FNV_OFFSET_BASIS = 2166136261;
  const FNV_PRIME = 16777619;

  const ERA_CATALOG = [
    {
      id: "ios_4_6",
      rank: 1,
      label: "iOS 4–6 (2010–2012)",
      short: "2010–12 Legacy",
      arch: "32-bit armv7 / Obj-C",
      minIos: 4,
      maxIos: 6,
      warning: "Legacy 32-bit era: dropped by Xcode & App Store in iOS 11 (2017). Requires archival Obj-C toolchain or Track B legacy HTML/PWA fallback. No modern Firebase SDK or TLS 1.3."
    },
    {
      id: "ios_7_10",
      rank: 2,
      label: "iOS 7–10 (2013–2016)",
      short: "2013–16 Transition",
      arch: "32/64-bit / UIKit / Obj-C + Swift 1–3",
      minIos: 7,
      maxIos: 10,
      warning: "Transitional era: UIWebView deprecated, TLS 1.2 introduced, 32-bit dropped after iOS 10. Modern SwiftUI & Firebase v10+ do not compile for this target."
    },
    {
      id: "ios_11_12",
      rank: 3,
      label: "iOS 11–12 (2017–2018)",
      short: "2017–18 64-bit",
      arch: "64-bit arm64 ONLY / CoreML / Critical Alerts",
      minIos: 11,
      maxIos: 12,
      warning: "64-bit mandatory. Critical Alerts introduced in iOS 12 (entitlement required). No SwiftUI or BGTaskScheduler (introduced in iOS 13)."
    },
    {
      id: "ios_13_15",
      rank: 4,
      label: "iOS 13–15 (2019–2021)",
      short: "2019–21 SwiftUI",
      arch: "arm64 / SwiftUI / BGTaskScheduler / SceneDelegate",
      minIos: 13,
      maxIos: 15,
      warning: "First viable modern native track for SwiftUI + BGTaskScheduler + Sign in with Apple. No Live Activities / Dynamic Island."
    },
    {
      id: "ios_16_17",
      rank: 5,
      label: "iOS 16–17 (2022–2023)",
      short: "2022–23 Modern",
      arch: "arm64e / Live Activities / PrivacyInfo.xcprivacy",
      minIos: 16,
      maxIos: 17,
      warning: "Mandatory Privacy Manifest (PrivacyInfo.xcprivacy) enforced by App Store since 2024. Live Activities & Dynamic Island supported."
    },
    {
      id: "ios_18_26",
      rank: 6,
      label: "iOS 18–26 (2024–Current)",
      short: "2024–Current",
      arch: "arm64e / Swift 6 / App Intents / Passkeys",
      minIos: 18,
      maxIos: 26,
      warning: "Current primary target for <app>.ipa submissions. Full SwiftUI, Live Activities, App Intents, Privacy Manifest & Strict Concurrency."
    }
  ];

  // Baseline verified 1:1 against jButterFly/src/main/AndroidManifest.xml (51 entries) + data_processor.py (1) = 52 nodes
  const BASELINE_ANDROID_COMPONENTS = [
    { name: ".ui.base.SplashActivity", type: "Activity", group: "Boot & Auth", exported: true, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "LaunchScreen.storyboard + SwiftUI Splash", note: "Cold-boot splash sentinel & auth router." },
    { name: ".ui.auth.AuthActivity", type: "Activity", group: "Boot & Auth", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "S", iosEquiv: "SwiftUI AuthView + Keychain + Sign in with Apple (iOS 13+)", note: "Email/password & session auth. Apple requires Sign in with Apple if offering 3rd-party SSO." },
    { name: ".ui.map.MapActivity", type: "Activity", group: "Map & GIS", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "MapKit / GoogleMaps iOS SDK (MKMapView / SwiftUI Map)", note: "Primary live tracking map. PiP mode maps to background/Live Activity on iOS." },
    { name: ".ui.map.MapActivity2", type: "Activity", group: "Map & GIS", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "R", iosEquiv: "MERGE into MapActivity (do not port duplicate)", note: "Parallel/duplicate map screen quarantined in APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt. Mark deprecated proxy.", dedupeRef: "DUP-MAP-01" },
    { name: ".ui.map.LiveMapDashboardActivity", type: "Activity", group: "Map & GIS", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "R", iosEquiv: "SwiftUI TacticalDashboardView (verify if still active)", note: "Flagged quarantined in BFR₁₂․₁․₁․₁․₃ yet still declared in AndroidManifest.xml.", dedupeRef: "DUP-QRN-01" },
    { name: ".ui.settings.SettingsActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI Form / NavigationStack SettingsView", note: "4-level hierarchical settings hub." },
    { name: ".ui.settings.UiConfigActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "A", iosEquiv: "SwiftUI ThemeConfigView + UserDefaults", note: "Dynamic UI tokens & compact-fit settings." },
    { name: ".ui.settings.AboutActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI AboutView (CFBundleShortVersionString)", note: "App metadata & version info." },
    { name: ".ui.settings.SystemUpdateActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "DEGRADED", rocas: "S", iosEquiv: "App Store / TestFlight / itms-services:// OTA link", note: "Cannot self-install APK/IPA binaries inside iOS app. Redirect to manifest.plist or App Store." },
    { name: ".ui.settings.HelpSupportActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI HelpView / WKWebView", note: "Support & FAQ screen." },
    { name: ".ui.settings.ProfileActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI ProfileView", note: "Operator profile management." },
    { name: ".ui.settings.OrgActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI OrganizationView", note: "Organization hierarchy & member mapping." },
    { name: ".ui.settings.AvatarEditorActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "PHPickerViewController (iOS 14+) / UIImagePicker", note: "Avatar editor & image selector." },
    { name: ".ui.settings.AvatarCropActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "CoreGraphics / SwiftUI CropOverlayView", note: "Image cropping pipeline." },
    { name: ".ui.settings.UiGalleryActivity", type: "Activity", group: "Settings", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "A", iosEquiv: "SwiftUI ComponentGalleryView", note: "Internal design-token showcase screen." },
    { name: ".ui.group.FamilyFriendsActivity", type: "Activity", group: "Group & Mesh", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI FamilyCircleView", note: "Circle roster & live presence list." },
    { name: ".ui.group.DeviceSharingActivity", type: "Activity", group: "Group & Mesh", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "S", iosEquiv: "SwiftUI DeviceSharingView + Consent Rules", note: "Deny-by-default device sharing permissions." },
    { name: ".ui.group.GroupActivity", type: "Activity", group: "Group & Mesh", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "R", iosEquiv: "SwiftUI GroupManagementView (verify quarantine status)", note: "Flagged quarantined in BFR₁₂․₁․₁․₁․₃ yet still active in AndroidManifest.xml.", dedupeRef: "DUP-QRN-01" },
    { name: ".ui.group.NetworkGatewayActivity", type: "Activity", group: "Group & Mesh", exported: true, minEra: 1, statusHint: "NATIVE_READY", rocas: "S", iosEquiv: "Universal Links (apple-app-site-association) + URL Scheme jfindme://pair", note: "Deep link pairing handler (requires AASA file on jfindme.app for iOS)." },
    { name: ".ui.group.PersonDetailsActivity", type: "Activity", group: "Group & Mesh", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI PersonDetailView", note: "Member telemetry, battery & history summary." },
    { name: ".ui.management.GeofenceNotificationActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "UNNotificationContentExtension + SwiftUI View", note: "Geofence alert details & rules." },
    { name: ".ui.management.HistoryActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI LocationHistoryView + Polyline Map", note: "Breadcrumb playback & timeline." },
    { name: ".ui.management.ButterflyPointActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI ButterflyPointView", note: "Rendezvous waypoint negotiation UI." },
    { name: ".ui.management.ForensicVaultExplorerActivity", type: "Activity", group: "Management", exported: false, minEra: 2, statusHint: "SHIM_READY", rocas: "S", iosEquiv: "SwiftUI VaultExplorer (SQLite / FileManager Sandbox)", note: "App sandbox file & forensic DB explorer (no raw external SD access on iOS)." },
    { name: ".ui.management.GeofenceActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "SHIM_READY", rocas: "O", iosEquiv: "CLCircularRegion (HARD CAP: 20 active regions per app)", note: "iOS caps simultaneous monitored geofences at 20; rotate closest regions dynamically." },
    { name: ".ui.management.PrivacyActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "S", iosEquiv: "SwiftUI PrivacyView + NSLocation*UsageDescription", note: "Links to PrivacyInfo.xcprivacy manifest (mandatory iOS 17+)." },
    { name: ".ui.management.HealthActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "SHIM_READY", rocas: "O", iosEquiv: "DeviceHealthView (UIDevice battery/thermal/network)", note: "Cannot inspect OEM background killers (none exist on iOS)." },
    { name: ".ui.management.NotifActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "UNUserNotificationCenter Settings View", note: "Notification category toggles & alert routing." },
    { name: ".ui.management.InboxActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "SwiftUI InboxListView", note: "In-app messages & alerts inbox." },
    { name: ".ui.management.WatchDogAuditActivity", type: "Activity", group: "Management", exported: false, minEra: 4, statusHint: "DEGRADED", rocas: "O", iosEquiv: "BGTaskScheduler Diagnostic Log Viewer", note: "iOS does not permit aggressive unkillable watchdog loops; shows BGTask history instead." },
    { name: ".ui.management.FactoryResetActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "S", iosEquiv: "Wipe SQLite + Keychain + UserDefaults", note: "Clean local session & cache reset." },
    { name: "com.jdroidx.jfindme.ui.management.DatabaseManagementActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "GRDB / SQLite3 Inspector View", note: "Local SQLite schema health & sync queue viewer." },
    { name: "com.jdroidx.jfindme.ui.management.FirebaseCloudMatrixActivity", type: "Activity", group: "Management", exported: false, minEra: 3, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "FirebaseDatabase Swift SDK Matrix View", note: "Modern Firebase iOS SDK requires iOS 11–13+." },
    { name: ".ui.management.SystemLogActivity", type: "Activity", group: "Management", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "OSLog / Rotating Local Log Viewer", note: "Structured telemetry & crash log viewer." },
    { name: ".ui.alert.AcousticSirenActivity", type: "Activity", group: "Alert & Safety", exported: false, minEra: 3, statusHint: "ERA_GATED", rocas: "S", iosEquiv: "Critical Alerts Entitlement (iOS 12+) + AVAudioPlayer", note: "Bypassing silent/DND switch requires Apple-approved Critical Alerts entitlement; else standard loud push." },
    { name: "com.journeyapps.barcodescanner.CaptureActivity", type: "Activity", group: "Hardware & QR", exported: false, minEra: 2, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "AVFoundation AVCaptureMetadataOutput (QR Scanner)", note: "Built-in native iOS QR scanner — zero 3rd-party dependency needed." },
    // Services (4)
    { name: ".service.TrackingService", type: "Service", group: "Background Services", exported: false, minEra: 1, statusHint: "DEGRADED", rocas: "O", iosEquiv: "CLLocationManager (Always) + Significant Location Changes + Blue Pill", note: "iOS suspends arbitrary foreground services; requires UIBackgroundModes=location & user 'Always' consent." },
    { name: ".service.TrackingRestartJobService", type: "Service", group: "Background Services", exported: false, minEra: 4, statusHint: "DEGRADED", rocas: "O", iosEquiv: "BGAppRefreshTask / BGProcessingTask (iOS 13+)", note: "OS-throttled opportunistic wakeup; cannot guarantee exact restart interval." },
    { name: ".service.SIMTrackingService", type: "Service", group: "Background Services", exported: false, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO iOS EQUIVALENT (Apple Sandbox blocks IMEI/IMSI/Dual-SIM)", note: "CoreTelephony restricts SIM/IMEI identity strictly. Replace with Firebase UID + DeviceCheck/App Attest." },
    { name: ".service.FCMService", type: "Service", group: "Background Services", exported: false, minEra: 1, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "APNs + FirebaseMessaging (UNNotificationServiceExtension)", note: "Requires APNs .p8 Auth Key in Firebase Console." },
    // Receivers (10)
    { name: ".receiver.SecurityReceiver", type: "Receiver", group: "Broadcast Receivers", exported: true, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO BOOT_COMPLETED / AIRPLANE_MODE Broadcasts on iOS", note: "iOS does not wake apps on device boot, shutdown, or airplane mode toggles." },
    { name: ".receiver.GeofenceBroadcastReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 1, statusHint: "SHIM_READY", rocas: "O", iosEquiv: "CLLocationManagerDelegate didEnterRegion / didExitRegion", note: "20-region OS limit applies; iOS relaunches app on boundary crossing." },
    { name: ".receiver.AppUpgradeReceiver", type: "Receiver", group: "Broadcast Receivers", exported: true, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO MY_PACKAGE_REPLACED hook on iOS", note: "Run schema migration check lazily on next app launch in AppDelegate/SceneDelegate." },
    { name: ".receiver.DownloadCompletedReceiver", type: "Receiver", group: "Broadcast Receivers", exported: true, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO APK DownloadManager / Side-load Installer on iOS", note: "iOS prohibits downloading/installing executable packages outside App Store / Enterprise OTA." },
    { name: ".receiver.PackageInstallStatusReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO PackageInstaller API on iOS", note: "Remove from iOS build; handled by App Store / MDM / TestFlight." },
    { name: ".receiver.LocationReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 1, statusHint: "SHIM_READY", rocas: "O", iosEquiv: "CLLocationManagerDelegate didUpdateLocations", note: "Direct delegate callback inside native iOS location manager." },
    { name: ".receiver.WatchdogAlarmReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 99, statusHint: "HARD_BLOCK", rocas: "O", iosEquiv: "NO RTC_WAKEUP / Exact Alarm Watchdog on iOS", note: "Replace with APNs silent push (`content-available: 1`) + Significant Location Changes." },
    { name: ".receiver.StealthAlarmReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 99, statusHint: "HARD_BLOCK", rocas: "S", iosEquiv: "NO Stealth AlarmClock Wakeup on iOS (Guideline 2.5.4)", note: "Prohibited by App Store Review Guidelines; will cause immediate rejection." },
    { name: ".engine.location.ActivityRecognitionSentinel$ActivityTransitionReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 2, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "CoreMotion CMMotionActivityManager (iOS 7+)", note: "Maps stationary/walking/automotive detection cleanly with NSMotionUsageDescription." },
    { name: ".receiver.ButterflyPointActionReceiver", type: "Receiver", group: "Broadcast Receivers", exported: false, minEra: 2, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "UNNotificationAction (ACCEPT / REJECT Category)", note: "Interactive push action buttons supported since iOS 8/10." },
    // Provider & Python (2)
    { name: "androidx.core.content.FileProvider", type: "Provider", group: "System Bridge", exported: false, minEra: 2, statusHint: "NATIVE_READY", rocas: "O", iosEquiv: "UIActivityViewController / App Sandbox URLs", note: "Standard iOS share sheet & sandboxed file sharing." },
    { name: "src/main/python/data_processor.py", type: "Native/Python", group: "Chaquopy Engine", exported: false, minEra: 99, statusHint: "HARD_BLOCK", rocas: "R", iosEquiv: "Consolidate with SpatialMathUtil.kt (already has Haversine!) + Swift/KMP port", note: "144 lines of pure stdlib math duplicating SpatialMathUtil.kt (EARTH_RADIUS_METERS=6371000.0). Porting removes Chaquopy APK bloat at $0 server cost.", dedupeRef: "DUP-PY-01" }
  ];

  const DEDUPE_FINDINGS = [
    {
      id: "DUP-MAP-01",
      severity: "HIGH",
      title: "Parallel Map Activity (MapActivity2.java vs MapActivity.java)",
      location: "jButterFly/src/main/java/com/jdroidx/jfindme/ui/map/",
      action: "PROXY_DEPRECATE",
      detail: "Two map activities exist in AndroidManifest.xml (and MapActivity2 is listed as quarantined in APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt). Do NOT delete blindly (Prime Directive 1); mark deprecated proxy to MapActivity and port ONLY one unified MapView to iOS."
    },
    {
      id: "DUP-QRN-01",
      severity: "MEDIUM",
      title: "Quarantined Legacy Routes Still Active in Manifest (LiveMapDashboardActivity, GroupActivity)",
      location: "jButterFly/src/main/AndroidManifest.xml",
      action: "PROXY_DEPRECATE",
      detail: "APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt (BFR₁₂․₁․₁․₁․₃) flags LiveMapDashboardActivity and GroupActivity as quarantined routes. Verify whether they are still needed before porting them to <app>.ipa."
    },
    {
      id: "DUP-HTTP-01",
      severity: "MEDIUM",
      title: "Legacy Apache HTTP Declaration (org.apache.http.legacy)",
      location: "jButterFly/src/main/AndroidManifest.xml (uses-library)",
      action: "CONSOLIDATE",
      detail: "Legacy HTTP library is unnecessary on modern Android & nonexistent on iOS. Standardize on OkHttp/Retrofit (Android) and URLSession (iOS) with TLS 1.2/1.3."
    },
    {
      id: "DUP-PERM-01",
      severity: "MEDIUM",
      title: "Dual ACTIVITY_RECOGNITION Permission Entries",
      location: "jButterFly/src/main/AndroidManifest.xml",
      action: "CONSOLIDATE",
      detail: "Declares both android.permission.ACTIVITY_RECOGNITION and legacy com.google.android.gms.permission.ACTIVITY_RECOGNITION. On iOS, collapses to a single NSMotionUsageDescription key."
    },
    {
      id: "DUP-STOR-01",
      severity: "LOW",
      title: "Overlapping Storage Flags (Legacy + Scoped Media)",
      location: "jButterFly/src/main/AndroidManifest.xml",
      action: "CONSOLIDATE",
      detail: "Mixes READ_EXTERNAL_STORAGE (maxSdk 32), requestLegacyExternalStorage, preserveLegacyExternalStorage, and READ_MEDIA_IMAGES. On iOS, collapses to PHPickerViewController (zero broad storage permission)."
    },
    {
      id: "DUP-PY-01",
      severity: "HIGH",
      title: "Duplicate Haversine Math: data_processor.py ↔ SpatialMathUtil.kt (Chaquopy Bloat)",
      location: "jButterFly/src/main/python/data_processor.py & utils/SpatialMathUtil.kt",
      action: "EXTRACT_TO_KMP_SWIFT",
      detail: "VERIFIED: SpatialMathUtil.kt already implements Haversine (EARTH_RADIUS_METERS = 6371000.0). data_processor.py is only 144 lines of stdlib `math` (zero ML/NumPy deps). Extend SpatialMathUtil (or KMP shared) + Swift port to eliminate Chaquopy bloat and unlock offline iOS parity at $0 server cost."
    }
  ];

  const HITL_SOP_STEPS = [
    { id: 1, title: "START: Freeze Android Baseline (Sync Android)", owner: "Auto + HITL", gate: "Col 1 synced with FNV-1a checksum (>= 52 nodes)", requiresAction: "sync" },
    { id: 2, title: "Select Target iOS Release Era (2010 → Current 2026)", owner: "HITL", gate: "Era ceiling & 32-bit/64-bit constraints acknowledged", requiresAction: null },
    { id: 3, title: "Verify Col 2 Blockers (Refresh Col 2)", owner: "Auto", gate: "All hard-blocked & era-gated Android hooks flagged with root cause", requiresAction: "col2" },
    { id: 4, title: "Audit Duplicate & Redundant Code (Non-Destructive)", owner: "Auto + HITL", gate: "DUP-MAP-01, DUP-QRN-01, DUP-PY-01 reviewed", requiresAction: "dedupe" },
    { id: 5, title: "Promote Col 3 Balance to <app>.ipa (Refresh Col 3)", owner: "Auto", gate: "Invariant holds: Col 1 == Col 2 + Col 3; Unclassified == 0", requiresAction: "col3" },
    { id: 6, title: "Validate Entitlements, Info.plist & PrivacyInfo.xcprivacy", owner: "HITL", gate: "Location Always, Motion, Camera, APNs, Critical Alerts verified", requiresAction: null },
    { id: 7, title: "Export Parity Package & Trigger macOS Xcode / PWA Release", owner: "HITL", gate: "JSON/CSV/Info.plist exported; manifest.plist or pwa.html updated", requiresAction: "export" },
    { id: 8, title: "END → START: Confirm Closed-Loop Sync", owner: "Auto + HITL", gate: "Loop badge = SYNCED; zero drift against Android baseline", requiresAction: null }
  ];

  /**
   * 3-Tier Normalized LocalStorage Repository Adapter (Master / SubMaster / Transaction)
   * Eliminates flat-blob coupling and raw localStorage sprawl in Controller.
   * Migrates seamlessly from legacy and2io_state_v2 / and2io_state_v1.
   */
  class And2IoStorageAdapter {
    load(fallbackFactory) {
      try {
        const rawMaster = global.localStorage.getItem(MASTER_KEY);
        if (rawMaster) {
          const master = JSON.parse(rawMaster);
          const subRaw = global.localStorage.getItem(SUBMASTER_KEY);
          const txRaw = global.localStorage.getItem(TX_KEY);
          const sub = subRaw ? JSON.parse(subRaw) : {};
          const tx = txRaw ? JSON.parse(txRaw) : {};
          const merged = { ...master, ...sub, ...tx };
          if (merged && Array.isArray(merged.android) && merged.android.length > 0) {
            return this.migrateAndNormalize(merged, fallbackFactory());
          }
        }
        const legacyRaw = global.localStorage.getItem(STORAGE_KEY) || global.localStorage.getItem(LEGACY_STORAGE_KEY);
        if (legacyRaw) {
          const parsed = JSON.parse(legacyRaw);
          if (parsed && Array.isArray(parsed.android) && parsed.android.length > 0) {
            const migrated = this.migrateAndNormalize(parsed, fallbackFactory());
            this.save(migrated);
            return migrated;
          }
        }
      } catch (err) {
        console.warn("And2IoStorageAdapter load fallback:", err);
      }
      return fallbackFactory();
    }

    migrateAndNormalize(parsed, defaults) {
      const validNames = new Set(parsed.android.map(x => x.name));
      const cleanSignoffs = {};
      if (parsed.signoffs && typeof parsed.signoffs === "object") {
        for (const [k, v] of Object.entries(parsed.signoffs)) {
          if (validNames.has(k)) cleanSignoffs[k] = Boolean(v);
        }
      }
      return {
        ...defaults,
        ...parsed,
        schemaVersion: SCHEMA_VERSION,
        settings: { ...DEFAULT_SETTINGS, ...(parsed.settings || {}) },
        signoffs: cleanSignoffs,
        sopDone: parsed.sopDone || {},
        sopOverrides: parsed.sopOverrides || {},
        actionDone: { ...defaults.actionDone, ...(parsed.actionDone || {}) },
        logs: Array.isArray(parsed.logs) ? parsed.logs : defaults.logs
      };
    }

    save(state) {
      try {
        const master = {
          schemaVersion: SCHEMA_VERSION,
          android: state.android,
          lastSyncedHash: state.lastSyncedHash
        };
        const subMaster = {
          schemaVersion: SCHEMA_VERSION,
          settings: state.settings,
          signoffs: state.signoffs,
          activeView: state.activeView,
          selectedEra: state.selectedEra,
          typeFilter: state.typeFilter,
          rocasFilter: state.rocasFilter
        };
        const tx = {
          schemaVersion: SCHEMA_VERSION,
          logs: state.logs,
          sopDone: state.sopDone,
          sopOverrides: state.sopOverrides,
          actionDone: state.actionDone,
          verifiedHash: state.verifiedHash,
          col2: state.col2,
          col3: state.col3
        };
        global.localStorage.setItem(MASTER_KEY, JSON.stringify(master));
        global.localStorage.setItem(SUBMASTER_KEY, JSON.stringify(subMaster));
        global.localStorage.setItem(TX_KEY, JSON.stringify(tx));
        return true;
      } catch (err) {
        console.warn("And2IoStorageAdapter save failed:", err);
        return false;
      }
    }

    clear() {
      try {
        [MASTER_KEY, SUBMASTER_KEY, TX_KEY, STORAGE_KEY, LEGACY_STORAGE_KEY].forEach(k => {
          global.localStorage.removeItem(k);
        });
      } catch (err) {
        console.warn("And2IoStorageAdapter clear failed:", err);
      }
    }
  }

  class And2IoRegistryModel {
    constructor() {
      this.schemaVersion = SCHEMA_VERSION;
      this.defaultSettings = { ...DEFAULT_SETTINGS };
      this.eras = ERA_CATALOG;
      this.dedupeFindings = DEDUPE_FINDINGS;
      this.sopTemplate = HITL_SOP_STEPS;
      this.storage = new And2IoStorageAdapter();
    }

    escapeHtml(str) {
      return String(str == null ? "" : str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
    }

    sanitizeFilename(str, fallback = "export") {
      const cleaned = String(str == null ? "" : str)
        .trim()
        .replace(/[<>:"/\\|?*\x00-\x1F]+/g, "-")
        .replace(/\s+/g, "_")
        .replace(/-+/g, "-");
      return cleaned || fallback;
    }

    toBoundedInt(val, fallback, min, max) {
      if (val === "" || val === null || val === undefined) return fallback;
      const n = Number(val);
      if (!Number.isFinite(n)) return fallback;
      return Math.max(min, Math.min(max, Math.round(n)));
    }

    normalizeComponentName(name, pkgId) {
      const trimmed = String(name || "").trim();
      const prefix = String(pkgId || DEFAULT_SETTINGS.packageId).trim() + ".";
      if (trimmed.startsWith(prefix)) return "." + trimmed.slice(prefix.length);
      return trimmed;
    }

    computeChecksum(items) {
      const str = items
        .map(x => `${x.name}|${x.type}|${x.group}`)
        .sort()
        .join(";");
      let hash = FNV_OFFSET_BASIS;
      for (let i = 0; i < str.length; i++) {
        hash ^= str.charCodeAt(i);
        hash = Math.imul(hash, FNV_PRIME);
      }
      return "FNV-" + (hash >>> 0).toString(16).toUpperCase().padStart(8, "0");
    }

    getBaselineComponents() {
      return BASELINE_ANDROID_COMPONENTS.map(item => ({
        ...item,
        source: "baseline",
        isNew: false,
        syncedAt: new Date().toISOString()
      }));
    }

    getEraById(eraId) {
      return this.eras.find(e => e.id === eraId) || this.eras[this.eras.length - 1];
    }

    /**
     * Single-pass classifier used by BOTH refreshCol2 and refreshCol3 (zero duplication)
     */
    classifyAll(items, eraId, settings) {
      const col2 = [];
      const col3 = [];
      for (const comp of items) {
        const ev = this.evaluateComponent(comp, eraId, settings);
        if (ev.bucket === "col2") col2.push({ ...comp, eval: ev });
        else col3.push({ ...comp, eval: ev });
      }
      return { col2, col3 };
    }

    evaluateComponent(comp, eraId, settings) {
      const era = this.getEraById(eraId);
      const minEra = Number(comp.minEra || 1);
      const strict = Boolean(settings && settings.strictEraMode);
      const isPwaTrack = settings && settings.deliveryTrack === "legacy_pwa";

      if (comp.statusHint === "HARD_BLOCK" || minEra >= 99) {
        return {
          bucket: "col2",
          severity: "HARD_BLOCK",
          reason: comp.note || "Android-only OS API with no iOS equivalent.",
          iosEquiv: comp.iosEquiv || "None — redesign or remove on iOS",
          minEraLabel: "Not Applicable on iOS",
          validationRule: "FR/BFR: Verify fallback or graceful disablement; never crash on iOS."
        };
      }

      if (era.rank < minEra) {
        const reqEra = this.eras.find(e => e.rank === minEra);
        if (isPwaTrack && comp.type === "Activity") {
          return {
            bucket: "col3",
            severity: "SHIM_READY",
            reason: `Track B (PWA Fallback): served via Safari web app on ${era.label}.`,
            iosEquiv: "apk/GitHub/pwa.html (progressive web view)",
            minEraLabel: era.short,
            validationRule: "FR: Verify mobile Safari layout & offline cache."
          };
        }
        return {
          bucket: "col2",
          severity: "ERA_GATED",
          reason: `Requires ${reqEra ? reqEra.label : "newer iOS"} — unavailable in ${era.label}.`,
          iosEquiv: comp.iosEquiv || "Upgrade target iOS or use PWA fallback",
          minEraLabel: reqEra ? reqEra.short : "Newer iOS",
          validationRule: "BFR: Guard behind @available(iOS X, *) check."
        };
      }

      if (comp.statusHint === "DEGRADED") {
        return {
          bucket: "col2",
          severity: "DEGRADED",
          reason: comp.note || "Restricted by iOS background/sandbox rules.",
          iosEquiv: comp.iosEquiv || "Degraded fallback required",
          minEraLabel: this.eras[Math.max(0, minEra - 1)].short,
          validationRule: strict
            ? "Strict Mode: Blocked until approved Apple entitlement / BGTask fallback passes."
            : "BFR: Validate battery-safe fallback (Significant Location / APNs)."
        };
      }

      if (comp.statusHint === "ERA_GATED") {
        return {
          bucket: "col2",
          severity: "ERA_GATED",
          reason: comp.note || "Requires special Apple entitlement approval.",
          iosEquiv: comp.iosEquiv || "Entitlement-gated iOS feature",
          minEraLabel: this.eras[Math.max(0, minEra - 1)].short,
          validationRule: "BFR: Confirm Apple entitlement provisioning before release."
        };
      }

      if (strict && comp.statusHint === "SHIM_READY") {
        return {
          bucket: "col2",
          severity: "DEGRADED",
          reason: `Strict Mode enabled — shim requires manual review: ${comp.note}`,
          iosEquiv: comp.iosEquiv,
          minEraLabel: this.eras[Math.max(0, minEra - 1)].short,
          validationRule: "Strict Mode: Disable switch or approve shim to promote."
        };
      }

      return {
        bucket: "col3",
        severity: comp.statusHint === "SHIM_READY" ? "SHIM_READY" : "NATIVE_READY",
        reason: comp.note || "Suitable for <app>.ipa build.",
        iosEquiv: isPwaTrack ? "PWA View / Responsive Safari" : (comp.iosEquiv || "SwiftUI / UIKit View"),
        minEraLabel: this.eras[Math.max(0, minEra - 1)].short,
        validationRule: "FR/BFR: Pass smoke test & confirm Info.plist usage string."
      };
    }

    inferComponentFromXml(name, type) {
      const lower = name.toLowerCase();
      if (type === "Receiver" && (lower.includes("boot") || lower.includes("alarm") || lower.includes("install") || lower.includes("download") || lower.includes("upgrade") || lower.includes("stealth") || lower.includes("watchdog"))) {
        return {
          name, type, group: "Discovered (Receiver)", exported: false, minEra: 99,
          statusHint: "HARD_BLOCK", rocas: "S",
          iosEquiv: "NO iOS EQUIVALENT (Android broadcast hook)",
          note: "Auto-classified from manifest XML as Android-only background receiver."
        };
      }
      if (type === "Service" && (lower.includes("sim") || lower.includes("telephony"))) {
        return {
          name, type, group: "Discovered (Service)", exported: false, minEra: 99,
          statusHint: "HARD_BLOCK", rocas: "S",
          iosEquiv: "Blocked by iOS CoreTelephony sandbox",
          note: "Auto-classified from manifest XML as restricted telephony service."
        };
      }
      if (type === "Service") {
        return {
          name, type, group: "Discovered (Service)", exported: false, minEra: 4,
          statusHint: "DEGRADED", rocas: "O",
          iosEquiv: "BGTaskScheduler / Significant Location Changes",
          note: "Auto-classified from manifest XML; iOS restricts continuous background services."
        };
      }
      return {
        name, type, group: "Discovered (" + type + ")", exported: false, minEra: 1,
        statusHint: "NATIVE_READY", rocas: "A",
        iosEquiv: "SwiftUI / UIKit equivalent View",
        note: "Newly discovered from AndroidManifest.xml — verify FR/BFR parity & sign off."
      };
    }

    parseManifestXml(xmlText) {
      if (!xmlText || !xmlText.includes("<manifest")) {
        throw new Error("Input must be a valid AndroidManifest.xml containing a <manifest> root element.");
      }
      const parser = new DOMParser();
      const doc = parser.parseFromString(xmlText, "application/xml");
      if (doc.querySelector("parsererror")) {
        throw new Error("XML syntax error in AndroidManifest.xml.");
      }
      const tagMap = [
        { tag: "activity", type: "Activity" },
        { tag: "service", type: "Service" },
        { tag: "receiver", type: "Receiver" },
        { tag: "provider", type: "Provider" }
      ];
      const results = [];
      for (const { tag, type } of tagMap) {
        const nodes = doc.getElementsByTagName(tag);
        for (let i = 0; i < nodes.length; i++) {
          const el = nodes[i];
          const name = el.getAttribute("android:name") || el.getAttributeNS("http://schemas.android.com/apk/res/android", "name");
          if (name) results.push({ name: name.trim(), type });
        }
      }
      return results;
    }

    generateInfoPlistSnippet(col3Items, era, settings) {
      const appName = this.escapeHtml((settings && settings.appDisplayName) || DEFAULT_SETTINGS.appDisplayName);
      const appVersion = this.escapeHtml((settings && settings.appVersion) || DEFAULT_SETTINGS.appVersion);
      const appVersionCode = this.toBoundedInt(settings && settings.appVersionCode, DEFAULT_SETTINGS.appVersionCode, 1, 999999);
      const pkgId = this.escapeHtml((settings && settings.packageId) || DEFAULT_SETTINGS.packageId);
      const eraLabel = this.escapeHtml(era.label);
      const maxRegions = this.toBoundedInt(settings && settings.iosGeofenceMaxRegions, DEFAULT_SETTINGS.iosGeofenceMaxRegions, 1, 100);
      const keys = new Set();
      col3Items.forEach(c => {
        const n = c.name.toLowerCase();
        if (n.includes("map") || n.includes("geofence") || n.includes("location") || n.includes("tracking")) {
          keys.add("NSLocationWhenInUseUsageDescription");
          keys.add("NSLocationAlwaysAndWhenInUseUsageDescription");
        }
        if (n.includes("activityrecognition")) keys.add("NSMotionUsageDescription");
        if (n.includes("captureactivity") || n.includes("avatar")) {
          keys.add("NSCameraUsageDescription");
          keys.add("NSPhotoLibraryUsageDescription");
        }
      });
      const entries = Array.from(keys)
        .map(k => `  <key>${k}</key>\n  <string>Required by ${appName} (${eraLabel}) for core safety &amp; tracking features.</string>`)
        .join("\n");
      return `<!-- Generated Info.plist Permissions Hint for ${appName} v${appVersion} (Build ${appVersionCode}, ${pkgId}) · ${eraLabel} · Max CLCircularRegion=${maxRegions} -->\n<dict>\n  <key>CFBundleShortVersionString</key>\n  <string>${appVersion}</string>\n  <key>CFBundleVersion</key>\n  <string>${appVersionCode}</string>\n${entries}\n  <key>UIBackgroundModes</key>\n  <array>\n    <string>location</string>\n    <string>remote-notification</string>\n    <string>fetch</string>\n  </array>\n</dict>`;
    }

    generateCsvReport(col2, col3) {
      const esc = v => `"${String(v == null ? "" : v).replace(/"/g, '""')}"`;
      const header = ["Column", "Name", "Type", "Group", "ROCAS", "Severity", "iOS Equivalent", "Reason"].join(",");
      const rows = [
        ...col2.map(x => ["Col2_NotWorking", x.name, x.type, x.group, x.rocas, x.eval.severity, x.eval.iosEquiv, x.eval.reason].map(esc).join(",")),
        ...col3.map(x => ["Col3_WorkingIPA", x.name, x.type, x.group, x.rocas, x.eval.severity, x.eval.iosEquiv, x.eval.reason].map(esc).join(","))
      ];
      return [header, ...rows].join("\n");
    }

    generatePrivacyManifest(era, settings) {
      const appName = this.escapeHtml((settings && settings.appDisplayName) || DEFAULT_SETTINGS.appDisplayName);
      const pkgId = this.escapeHtml((settings && settings.packageId) || DEFAULT_SETTINGS.packageId);
      const eraLabel = this.escapeHtml((era && era.label) || "iOS 17+");
      return `<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<!-- PrivacyInfo.xcprivacy skeleton for ${appName} (${pkgId}) · ${eraLabel} -->
<plist version="1.0">
<dict>
  <key>NSPrivacyTracking</key>
  <false/>
  <key>NSPrivacyTrackingDomains</key>
  <array/>
  <key>NSPrivacyCollectedDataTypes</key>
  <array>
    <dict>
      <key>NSPrivacyCollectedDataType</key>
      <string>NSPrivacyCollectedDataTypePreciseLocation</string>
      <key>NSPrivacyCollectedDataTypeLinked</key>
      <true/>
      <key>NSPrivacyCollectedDataTypeTracking</key>
      <false/>
      <key>NSPrivacyCollectedDataTypePurposes</key>
      <array>
        <string>NSPrivacyCollectedDataTypePurposeAppFunctionality</string>
      </array>
    </dict>
  </array>
  <key>NSPrivacyAccessedAPITypes</key>
  <array>
    <dict>
      <key>NSPrivacyAccessedAPIType</key>
      <string>NSPrivacyAccessedAPICategoryUserDefaults</string>
      <key>NSPrivacyAccessedAPITypeReasons</key>
      <array>
        <string>CA92.1</string>
      </array>
    </dict>
  </array>
</dict>
</plist>`;
    }

    generateGitHubActionsIosWorkflow(era, settings) {
      const safeApp = this.sanitizeFilename((settings && settings.appDisplayName) || DEFAULT_SETTINGS.appDisplayName);
      const appVersion = String((settings && settings.appVersion) || DEFAULT_SETTINGS.appVersion).trim();
      const appVersionCode = this.toBoundedInt(settings && settings.appVersionCode, DEFAULT_SETTINGS.appVersionCode, 1, 999999);
      const pkgId = String((settings && settings.packageId) || DEFAULT_SETTINGS.packageId).trim();
      const minIos = Math.max(13, Number((era && era.minIos) || 15));
      return `# Real Free Cloud Build for ${safeApp} v${appVersion} (Build ${appVersionCode}) (.ipa) — GitHub Actions macos-latest
# NOTE: No binary APK -> IPA converter exists. This workflow compiles a native SwiftUI/KMP iosApp/ into a real .ipa.
name: Build iOS IPA (${safeApp})

on:
  workflow_dispatch:
  push:
    branches: [ main ]
    paths: [ "iosApp/**" ]

jobs:
  build-ipa:
    runs-on: macos-latest
    env:
      APP_SCHEME: ${safeApp}
      BUNDLE_ID: ${pkgId}
      MARKETING_VERSION: "${appVersion}"
      CURRENT_PROJECT_VERSION: "${appVersionCode}"
      MIN_IOS: "${minIos}.0"
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Verify iosApp Xcode project exists
        run: |
          if [ ! -d "iosApp" ]; then
            echo "ERROR: Scaffold iosApp/ (SwiftUI or KMP) first before archiving .ipa."
            exit 1
          fi

      - name: Select latest stable Xcode
        run: sudo xcode-select -s /Applications/Xcode.app/Contents/Developer

      - name: Build unsigned archive (swap to signed export when Apple cert secrets are added)
        run: |
          mkdir -p build/ipa/Payload
          xcodebuild \\
            -project "iosApp/\${APP_SCHEME}.xcodeproj" \\
            -scheme "\${APP_SCHEME}" \\
            -configuration Release \\
            -sdk iphoneos \\
            -derivedDataPath build/derived \\
            IPHONEOS_DEPLOYMENT_TARGET="\${MIN_IOS}" \\
            PRODUCT_BUNDLE_IDENTIFIER="\${BUNDLE_ID}" \\
            MARKETING_VERSION="\${MARKETING_VERSION}" \\
            CURRENT_PROJECT_VERSION="\${CURRENT_PROJECT_VERSION}" \\
            CODE_SIGNING_ALLOWED=NO \\
            build
          cp -R "build/derived/Build/Products/Release-iphoneos/\${APP_SCHEME}.app" build/ipa/Payload/
          cd build/ipa && zip -r "../../${safeApp}-v\${MARKETING_VERSION}-b\${CURRENT_PROJECT_VERSION}-unsigned.ipa" Payload

      - name: Upload .ipa artifact
        uses: actions/upload-artifact@v4
        with:
          name: ${safeApp}-ios-ipa-v${appVersion}-b${appVersionCode}
          path: "${safeApp}-v${appVersion}-b${appVersionCode}-unsigned.ipa"
`;
    }

    generateOtaManifestPlist(era, settings) {
      const appName = this.escapeHtml((settings && settings.appDisplayName) || DEFAULT_SETTINGS.appDisplayName);
      const appVersion = this.escapeHtml((settings && settings.appVersion) || DEFAULT_SETTINGS.appVersion);
      const appVersionCode = this.toBoundedInt(settings && settings.appVersionCode, DEFAULT_SETTINGS.appVersionCode, 1, 999999);
      const pkgId = this.escapeHtml((settings && settings.packageId) || DEFAULT_SETTINGS.packageId);
      const safeApp = this.sanitizeFilename((settings && settings.appDisplayName) || DEFAULT_SETTINGS.appDisplayName);
      const baseUrl = String((settings && settings.iosOtaBaseUrl) || DEFAULT_SETTINGS.iosOtaBaseUrl).replace(/\/+$/, "");
      const ipaUrl = this.escapeHtml(`${baseUrl}/${safeApp}.ipa`);
      return `<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<!-- OTA itms-services manifest.plist for ${appName} v${appVersion} (Build ${appVersionCode}, ${pkgId}) — requires HTTPS hosting + signed .ipa -->
<plist version="1.0">
<dict>
  <key>items</key>
  <array>
    <dict>
      <key>assets</key>
      <array>
        <dict>
          <key>kind</key>
          <string>software-package</string>
          <key>url</key>
          <string>${ipaUrl}</string>
        </dict>
      </array>
      <key>metadata</key>
      <dict>
        <key>bundle-identifier</key>
        <string>${pkgId}</string>
        <key>bundle-version</key>
        <string>${appVersion}</string>
        <key>kind</key>
        <string>software</string>
        <key>title</key>
        <string>${appName} v${appVersion} (Build ${appVersionCode})</string>
      </dict>
    </dict>
  </array>
</dict>
</plist>`;
    }
  }

  global.And2IoStorageAdapter = And2IoStorageAdapter;
  global.And2IoRegistryModel = And2IoRegistryModel;
})(window);
