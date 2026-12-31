# jDroid-X-Apk2Ios — 3-Pass RCA & REA Audit, Open-Source Combo Selection & Closed-Loop SOP

> **App Identity:** `jDroid-X-Apk2Ios` (formerly `And2Io`, backward-compatible proxy kept at `tools/and2io/`)  
> **Target Product:** `jButterFly` (`com.jdroidx.jfindme`), Version **`v1.0.0` (`VERSION_CODE=42`)** from `version.properties`  
> **5-Pillar Objective:** Quality Floor → Balanced Speed → Performance → Efficiency → Low Token Cost  
> **Hard Honesty Gate:** Windows cannot compile or Apple-sign a Darwin Mach-O `.ipa` binary. `iosApp/` + `.github/workflows/ios-build.yml` (`macos-latest` + XcodeGen) compiles the real `.ipa`; cryptographic Apple signing requires an Apple Developer Program account ($99/year).

---

## 1. Real Open-Source GitHub Tool Combo Evaluation (Pass 1 — REA)

| Tool (GitHub) | Direction | License | Windows Usable? | Verdict for `jDroid-X-Apk2Ios` |
| :--- | :--- | :--- | :--- | :--- |
| **`yonaskolb/XcodeGen`** | `project.yml` → `.xcodeproj` | MIT | YAML authored on Windows; runs on `macos-latest` CI | **SELECTED (Core)** — Eliminates manual Mac Xcode clicking; CI builds a real `.xcodeproj` from declarative YAML. |
| **`JetBrains/kotlin` (KMP)** | Shared Kotlin → iOS `.framework` | Apache 2.0 | Authoring only; iOS link needs macOS | **SELECTED (Architecture Pattern)** — Shares domain models, sync contracts & geodesic math cleanly. |
| **`lightningkite/khrysalis`** | Kotlin → Swift (+ XML layouts) | MIT | Rule-guided transpilation | **SELECTIVE (Source Pattern)** — Guides `.kt` → `.swift` port without heavy runtime lock-in. |
| **`google/j2objc`** | Java → Obj-C | Apache 2.0 | Non-UI Java only; requires macOS Clang | **REJECTED for Primary Build** — Legacy Obj-C output conflicts with modern SwiftUI (`iOS 15–26`) & Swift Concurrency. |
| **`skiptools/skip`** | SwiftUI → Kotlin/Compose | MIT | Reverse direction | **DEFERRED** — Useful only if SwiftUI becomes master source of truth later. |
| **`swiftlang/swift-android-examples`** | Swift ↔ Kotlin JNI | Apache 2.0 | Bi-directional bridge | **DEFERRED** — Overkill for initial `jButterFly` iOS port. |
| **Fake "Online APK → IPA Converters"** | Claims DEX → Mach-O | N/A | N/A | **HARD REJECTED** — Technically impossible; Android DEX ≠ iOS Mach-O + Apple signature. |

**Winning Combo:** **jDroid-X-Apk2Ios Registry** (`tools/apk2ios/`) + **Direct Kotlin/Python → Swift Port** (`SpatialMathUtil.swift`) + **SwiftUI Native Shell** (`iosApp/jButterFly/`) + **XcodeGen** (`iosApp/project.yml`) + **GitHub Actions `macos-latest`** (`.github/workflows/ios-build.yml`).

---

## 2. Three-Pass RCA & REA Audit

### Pass 1 — Source Reality vs. iOS Parity (`jButterFly/src/main/AndroidManifest.xml` = 51 + `data_processor.py` = 52 Nodes)
- **Duplicate Code Eliminated (`DUP-PY-01`):** `data_processor.py` (144 lines of pure stdlib `math`) duplicated `SpatialMathUtil.kt` (`EARTH_RADIUS_METERS = 6371000.0`). Both are now **unified** in `iosApp/Shared/SpatialMathUtil.swift` — zero Chaquopy bloat on iOS, $0 server cost.
- **Quarantined Routes (`DUP-MAP-01`, `DUP-QRN-01`):** `MapActivity2`, `LiveMapDashboardActivity`, `GroupActivity` remain preserved in Android (Prime Directive 1) and excluded from initial iOS port.
- **Hard-Blocked Android APIs (9 nodes — cannot exist on iOS):**
  - `SIMTrackingService` (CoreTelephony blocks IMEI/IMSI/Dual-SIM)
  - `SecurityReceiver` (`BOOT_COMPLETED`, `AIRPLANE_MODE`)
  - `AppUpgradeReceiver` (`MY_PACKAGE_REPLACED`)
  - `DownloadCompletedReceiver`, `PackageInstallStatusReceiver` (no sideload APK installer)
  - `WatchdogAlarmReceiver` (`RTC_WAKEUP` exact alarm loop)
  - `StealthAlarmReceiver` (App Store Guideline 2.5.4 rejection)
  - `data_processor.py` (Chaquopy runtime — replaced by `SpatialMathUtil.swift`)
- **Degraded / Entitlement-Gated (4 nodes on iOS 18–26):**
  - `TrackingService` → `CLLocationManager` Always + `UIBackgroundModes=location`
  - `TrackingRestartJobService` → `BGAppRefreshTask` / `BGProcessingTask` (OS-throttled)
  - `SystemUpdateActivity` → App Store / TestFlight / `itms-services://`
  - `WatchDogAuditActivity` → `BGTaskScheduler` log viewer
  - `AcousticSirenActivity` → Requires Apple-approved **Critical Alerts** entitlement (iOS 12+)

### Pass 2 — OOPS/MVC & Cross-Tier Conflict Check
| Potential Conflict | Impact | Mitigation Applied |
| :--- | :--- | :--- |
| **`And2Io` → `jDroid-X-Apk2Ios` rename breaking old links** | Bookmarks / `open_and2io.bat` / `jButterflyGithubSync_v2.html` could 404 | Canonical app moved to `tools/apk2ios/`; **`tools/and2io/index.html`** kept as non-destructive redirect proxy (Prime Directive 1). |
| **APK vs. IPA Version Drift** | Users see mismatched build numbers | Single SSOT from `version.properties` (`v1.0.0`, `VERSION_CODE=42`) enforced by `verify_apk2ios.js` (E2E 9). |
| **Settings ↔ Toolbar / Filter Drift** | UI dropdown shows stale era or filter | `btnSettingsSave`, `btnSettingsDefaults`, and `renderAll()` sync `eraSelect`, `typeFilter`, `rocasFilter`. |
| **3-Column Independent Scroll Desync** | Operator cannot inspect all 3 columns side-by-side | Proportional `Sync Scroll` (ON by default) with re-entrancy guard + `↑ Top` / `↓ End` jump buttons. |
| **SOP Step 4 / Step 8 Bypass & Stale Export** | Shipping drifted parity snapshot | Explicit Dedupe confirmation button, Step 8 locked to `loopStatus === SYNCED`, and 3-option Export Drift Guard. |
| **Missing `.xcodeproj` in Windows repo** | CI fails before compiling | `iosApp/project.yml` lets **XcodeGen** synthesize a valid `.xcodeproj` on `macos-latest` CI. |

### Pass 3 — End-to-End Closed-Loop Sequence (Sequential + Parallel DAG)
```
[Stage 1 — Sequential (Windows)]
  Freeze version.properties (v1.0.0 / b42)
    → Sync AndroidManifest.xml (51 entries) + data_processor.py (52 nodes)
    → Run Dedupe Audit (confirm review) & Promote Col 3 (39 ready / 13 blocked)

[Stage 2 — Parallel (Windows)]
  ├── Branch A: Port pure logic → iosApp/Shared/SpatialMathUtil.swift
  ├── Branch B: Scaffold SwiftUI shell → iosApp/jButterFly/* + Info.plist + PrivacyInfo.xcprivacy
  └── Branch C: Author XcodeGen project.yml + .github/workflows/ios-build.yml

[Stage 3 — Sequential (Gate Check on Windows)]
  Run `node tools/apk2ios/verify_apk2ios.js` (DOM + hygiene + manifest + 10 E2E + version SSOT)

[Stage 4 — Manual Intervention Required (Cloud macOS + Apple)]
  1. Commit & push repo to GitHub
  2. GitHub Actions `macos-latest` runs XcodeGen + xcodebuild → `jButterFly-v1.0.0-b42-unsigned.ipa`
  3. (For iPhone install) Add Apple Developer secrets (`IOS_CERTIFICATE_BASE64`, `IOS_CERTIFICATE_PASSWORD`, `IOS_PROVISION_PROFILE_BASE64`) → signed `.ipa`
  4. Place signed `.ipa` at `apk/GitHub/jButterFly_iOS/jButterFly.ipa` (OTA `manifest.plist` already matches!)

[Stage 5 — Closed Loop (END → START)]
  Bump version.properties → Re-run Stage 1 → Confirm `loopStatus === SYNCED`
```

---

## 3. Exact Items Requiring Manual Intervention (Cannot Automate on Windows)
1. **Git Push to GitHub** (triggers `macos-latest` runner).
2. **Apple Developer Program ($99/year)** — required for cryptographic signing (`codesign` / TestFlight / Ad-Hoc / OTA install on non-jailbroken iPhones).
3. **Firebase iOS Config** — download `GoogleService-Info.plist` & APNs `.p8` key from Firebase Console.
4. **Apple Critical Alerts Entitlement** — submit request form for `AcousticSirenActivity` DND bypass.
