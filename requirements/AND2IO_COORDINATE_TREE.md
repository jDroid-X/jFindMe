# And2Io — APK → IPA Activity Parity & Migration Workbench
## Master Coordinate Tree (`ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB`) Structured Plan & ROCAS Governance Specification

> **System Ecosystem:** `jFindMe` / `jButterFly` (`com.jdroidx.jfindme`) → `<app>.ipa` (`jButterFly.ipa`)  
> **Target OS Span:** **iOS 4.0 (2010)** through **Current iOS (2026)**  
> **Web Interface:** [`tools/and2io/index.html`](../tools/and2io/index.html) (OOPS MVC: `model.js` | `controller.js` | `styles.css` | `index.html`)  
> **Screen Contract:** [`requirement/and2io_activity_parity.txt`](../requirement/and2io_activity_parity.txt)  
> **iOS Distribution Baseline:** [`apk/GitHub/jButterFly_iOS/manifest.plist`](../apk/GitHub/jButterFly_iOS/manifest.plist) | [`apk/GitHub/pwa.html`](../apk/GitHub/pwa.html)  
> **Date:** 2026-12-23 | **Operator:** JEET | **Assistant:** jDroid-X

---

## 1. Pre-Flight 7-Point Declaration (`EMR-02` / `EMR-29`)

```text
[Variables]          : selectedIosEra, androidComponents, col2BlockedItems, col3ReadyItems, dedupeFindings, sopChecklistState, syncHistory, lastLoopChecksum, searchQuery, categoryFilter
[Constants]          : ERA_CATALOG (2010–2026, 6 Tiers), MANIFEST_BASELINE_COUNT=52 (51 manifest + 1 Chaquopy), ROCAS_TAGS, STORAGE_KEYS=("and2io_master_v2", "and2io_submaster_v2", "and2io_tx_v2") via 3-tier And2IoStorageAdapter (migrates legacy and2io_state_v2 / and2io_state_v1 w/ FK cleanup), DEFAULT_SETTINGS (editable Settings tab), PARITY_LOOP_PHASES
[Dependencies]       : tools/and2io/model.js, tools/and2io/controller.js, tools/and2io/styles.css, tools/and2io/index.html, tools/and2io/open_and2io.bat, jButterFly/src/main/AndroidManifest.xml, jButterFly/src/main/java/com/jdroidx/jfindme/utils/SpatialMathUtil.kt, apk/GitHub/jButterFly_iOS/manifest.plist
[Integration Points] : AndroidManifest.xml (source of truth), jButterFly/src/main/python/data_processor.py (Chaquopy), apk/GitHub/pwa.html (iOS PWA fallback), requirement/APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt
[OOPS MVC Structure] : View (index.html + styles.css, passive DOM) | Controller (controller.js, actions/sync/audit/SOP) | Model (model.js, SSOT registry + validation + compatibility rules)
[Valuebase Decoupling]: All iOS era rules, blocker classifications, shim recommendations, and SOP steps stored as declarative data tables in model.js (zero hardcoded logic inside View)
[Performance Validation]: Zero external CDN fetches, O(N) single-pass classification (<5ms for 51–500 nodes), internal column scroll containers, localStorage persistence
```

---

## 2. ROCAS Rule Definition & Application

> **Transparency Note:** No existing file in `jFindMe` or `.kit` formally defined the acronym `ROCAS`. The framework below establishes the explicit, deterministic **ROCAS** rule for APK → IPA migration (2010–2026):

| Letter | Principle | Concrete Enforcement in And2Io |
| :--- | :--- | :--- |
| **R** | **Reuse & Redundancy Elimination** | Flag duplicate/redundant components (`MapActivity2.java`, `org.apache.http.legacy`, dual `ACTIVITY_RECOGNITION`, scoped vs legacy storage) for **non-destructive deprecation/proxying** — never delete earlier code blindly (`Prime Directive 1`). |
| **O** | **OS-Release Compatibility (2010–2026)** | Every Activity, Service, Receiver, Provider, and Native Module is evaluated against **6 iOS release eras** from **iOS 4 (2010)** to **iOS 18–26 (Current)**. |
| **C** | **Closed-Loop Contract (`start → end → start`)** | Enforces deterministic sync cycle: `Sync Android (Col 1)` → `Refresh Blocked (Col 2)` → `Refresh IPA Balance (Col 3)` → `Checksum & Drift Re-Verify back to Col 1`. |
| **A** | **Affordance & Automated Validation** | Every node carries `FR1..FRn` / `BFR1..BFRn` validation checks and Human-in-the-Loop (HITL) SOP gates before promoting to `<app>.ipa`. |
| **S** | **Safe Migration & Security** | Protects privacy entitlements (`PrivacyInfo.xcprivacy`), Keychain/Secure Enclave mapping, App Store Guideline 2.5.4 background limits, and safe fallback shims (PWA / Server-side API) so nothing breaks. |

---

## 3. Master Coordinate Tree (`ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB`) Structured Plan

```text
ROOT: AND2IO — APK TO IPA PARITY & MIGRATION PLATFORM (iOS 2010 → CURRENT 2026)
│
├── 💼 [BR]₁: Android Activity & Component Discovery (Column 1 — Sync Android)
│    ├── 🖱️ [EL]₁․₁: Sync Android Trigger & Manifest Parser Affordance
│    │    ├── 🖥️ [FE]₁․₁․₁: "Sync Android" Primary Button & Manifest Paste/Upload Drawer
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁․₁․₁․₁: Loads canonical jButterFly baseline (35 concrete Activities + CaptureActivity + 4 Services + 10 Receivers + 1 Provider + 1 Chaquopy Python module).
│    │    │    │    ├── FR₁․₁․₁․₂: Accepts raw AndroidManifest.xml paste or file upload; deduplicates by canonical component FQCN.
│    │    │    │    └── FR₁․₁․₁․₃: Visually badges newly discovered components with `NEW` pill and invalidates downstream Col 2 & Col 3 checksums.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Pasting manifest with new `<activity android:name=".ui.demo.NewActivity" />` increments Col 1 count by +1 and sets loop status to `DRIFT_DETECTED`.
│    │    │    │    └── Fail: Malformed XML shows inline validation error without wiping existing Col 1 baseline.
│    │    │    └── ⚙️ [BE]₁․₁․₁․₁: Manifest XML / DOMParser Extractor & Delta Classifier
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁․₁․₁․₁․₁: Extracts `<activity>`, `<service>`, `<receiver>`, `<provider>` tags with `android:name`, `android:exported`, `android:foregroundServiceType`.
│    │    │         │    └── BFR₁․₁․₁․₁․₂: Computes SHA-like FNV-1a checksum over sorted component list for drift detection.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Parses 51+ manifest entries in <5ms with zero duplicate keys.
│    │    │         │    └── Fail: Rejects empty input or non-`<manifest>` XML gracefully.
│    │    │         └── 🗄️ [DB]₁․₁․₁․₁․₁: `and2io_registry.android_components` (Local SSOT / JSON Export)
│    │    └── 🖥️ [FE]₁․₁․₂: Column 1 Filter & Search Bar
│    │         ├── FR₁․₁․₂․₁: Instant O(N) filtering across all 3 columns by name, package, category, ROCAS tag, or status.
│    │         └── ⚙️ [BE]₁․₁․₂․₁: Unified Client Query Filter Engine
│    │              └── 🗄️ [DB]₁․₁․₂․₁․₁: `and2io_ui_state.active_filters` (localStorage)
│
├── 💼 [BR]₂: iOS Applicability & Blocker Verification (Column 2 — Refresh Col 2)
│    ├── 🖱️ [EL]₂․₁: iOS Era Selector (2010 iOS 4 → 2026 Current)
│    │    ├── 🖥️ [FE]₂․₁․₁: Era Dropdown / Matrix Pills (6 Historical Tiers)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₂․₁․₁․₁: Changing era re-evaluates compatibility ceilings (32-bit vs 64-bit, UIWebView vs WKWebView, BackgroundModes, Privacy Manifest).
│    │    │    │    └── FR₂․₁․₁․₂: Displays clear warning badge when iOS 4–10 (32-bit / deprecated TLS 1.0 / dropped Firebase SDK) is selected.
│    │    │    └── ⚙️ [BE]₂․₁․₁․₁: Era Rule Evaluator Engine (`model.js :: evaluateIosCompatibility`)
│    │    │         ├── BFR₂․₁․₁․₁․₁: Flags Android-only OS hooks (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `REQUEST_INSTALL_PACKAGES`, `Chaquopy`, `OEM Power Managers`, `SIMTrackingService`, `WatchdogAlarmReceiver`) as `HARD_BLOCK`.
│    │    │         ├── BFR₂․₁․₁․₁․₂: Flags Era-Gated APIs (e.g., `AcousticSirenActivity` Critical Alerts requires iOS 12+ entitlement; `Live Activities` requires iOS 16.1+).
│    │    │         └── 🗄️ [DB]₂․₁․₁․₁․₁: `and2io_rules.ios_era_matrix` (2010–2026 declarative table)
│    └── 🖱️ [EL]₂․₂: Column 2 Refresh Trigger
│         └── 🖥️ [FE]₂․₂․₁: "Refresh Col 2 (iOS Check)" Button & Blocker Cards
│              ├── FR₂․₂․₁․₁: Processes every newly synced or unclassified component and places blocked/degraded/era-gated items into Column 2.
│              ├── FR₂․₂․₁․₂: Every card displays Root Cause, ROCAS Code, Affected Era, and Required iOS Alternative/Shim.
│              ├── Pass: New `.receiver.CustomBootReceiver` is auto-flagged `HARD_BLOCK` (no `BOOT_COMPLETED` equivalent on iOS).
│              ├── Fail: Unverified item silently skipped without updating telemetry counter.
│              └── ⚙️ [BE]₂․₂․₁․₁: Heuristic + Rule-Table Applicability Classifier
│                   └── 🗄️ [DB]₂․₂․₁․₁․₁: `and2io_registry.col2_blocked_log`
│
├── 💼 [BR]₃: iOS IPA Balance Promotion & Closed-Loop Sync (Column 3 — Refresh Col 3)
│    ├── 🖱️ [EL]₃․₁: Column 3 Refresh Trigger & Parity Promotion
│    │    ├── 🖥️ [FE]₃․₁․₁: "Refresh Col 3 (IPA Balance)" Button & `<app>.ipa` Ready Cards
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₃․₁․₁․₁: Promotes all balance components suitable for iOS (`NATIVE_READY`, `SHIM_READY`, `PWA_FALLBACK`) into Column 3.
│    │    │    │    ├── FR₃․₁․₁․₂: Verifies invariant: `Col 1 Total == (Col 2 Hard-Blocked) + (Col 3 Suitable)` with zero orphaned/unclassified items.
│    │    │    │    └── FR₃․₁․₁․₃: Recomputes closed-loop `start → end → start` sync checksum and updates badge to `SYNCED`.
│    │    │    ├── Pass: Loop status transitions from `DRIFT_DETECTED` to `SYNCED` with `Unclassified = 0`.
│    │    │    ├── Fail: Orphaned activity left unclassified triggers amber blocker banner.
│    │    │    └── ⚙️ [BE]₃․₁․₁․₁: Balance Reconciler & Closed-Loop Checksum Engine
│    │    │         ├── BFR₃․₁․₁․₁․₁: Maps each promoted Activity to exact iOS target (`SwiftUI`/`UIKit`, `MapKit`/`GoogleMaps iOS`, `CoreLocation`, `APNs`, `BGTaskScheduler`, `Keychain`, `AVFoundation`).
│    │    │         └── 🗄️ [DB]₃․₁․₁․₁․₁: `and2io_registry.col3_ipa_ready` + `sync_audit_log`
│    └── 🖱️ [EL]₃․₂: HITL Approval & Export Affordance
│         └── 🖥️ [FE]₃․₂․₁: Per-Item Sign-Off Toggle & JSON/CSV/Plist Export
│              ├── FR₃․₂․₁․₁: Operator can sign off or override items with recorded rationale.
│              └── ⚙️ [BE]₃․₂․₁․₁: Export Serializer (`JSON` parity manifest + `CSV` audit sheet + `Info.plist` permissions hint)
│                   └── 🗄️ [DB]₃․₂․₁․₁․₁: Downloaded artifact file (`and2io-parity-<era>-<date>.json/.csv`)
│
├── 💼 [BR]₄: Deduplication & Redundant Code Audit (Non-Destructive)
│    └── 🖱️ [EL]₄․₁: Dedupe Audit Panel
│         ├── 🖥️ [FE]₄․₁․₁: Duplicate / Legacy / Redundant Code Cards
│         │    ├── FR₄․₁․₁․₁: Flags `MapActivity2.java` (parallel to `MapActivity.java`), `org.apache.http.legacy` (deprecated), duplicate `ACTIVITY_RECOGNITION` permissions, and `READ_EXTERNAL_STORAGE` vs `READ_MEDIA_IMAGES`.
│         │    ├── FR₄․₁․₁․₂: Enforces "DO NOT DELETE — Proxy/Deprecate" safe refactor plan (`Prime Directive 1`).
│         │    └── ⚙️ [BE]₄․₁․₁․₁: Static Dedupe Rule Inspector
│         │         └── 🗄️ [DB]₄․₁․₁․₁․₁: `and2io_audit.dedupe_findings`
│
├── 💼 [BR]₅: Scenario-Based Human-in-the-Loop (HITL) SOP Execution
│    └── 🖱️ [EL]₅․₁: Ordered SOP Stepper & Gate Sign-Off
│         ├── 🖥️ [FE]₅․₁․₁: 8-Step Ordered SOP Checklist (Start → End → Start)
│         │    ├── FR₅․₁․₁․₁: Enforces sequential dependencies (cannot mark IPA Export Sign-Off complete until Sync, Col 2 Check, Col 3 Balance, and Dedupe Audit are verified).
│         │    └── ⚙️ [BE]₅․₁․₁․₁: SOP State Machine & Audit Timestamp Logger
│         │         └── 🗄️ [DB]₅․₁․₁․₁․₁: `and2io_sop.step_completions` (localStorage)
│
└── 💼 [BR]₆: Closed-Loop Telemetry, Watchdog & Export Integrity
     └── 🖱️ [EL]₆․₁: Bottom Telemetry Inspector Bar
          ├── 🖥️ [FE]₆․₁․₁: Live Counters, Sync Hash, Drift Indicator & Action Log
          └── ⚙️ [BE]₆․₁․₁․₁: Telemetry Aggregator & Drift Detector
               └── 🗄️ [DB]₆․₁․₁․₁․₁: `and2io_telemetry.action_history`
```

---

## 4. Ordered Scenario-Based Human-in-the-Loop (HITL) SOP

Follow this exact order to achieve **high speed + zero-breakage quality** when upgrading/porting an APK into `<app>.ipa`:

| Step | Phase | Owner (HITL / Auto) | Action | Gate / Validation Condition | Fallback if Failed |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **1** | **START: Freeze Baseline** | Auto + HITL | Run `Sync Android` to snapshot `AndroidManifest.xml` + `data_processor.py` into Column 1. | Baseline count verified (`>= 51` nodes); FNV-1a checksum locked. | Reject malformed XML; keep prior snapshot. |
| **2** | **Target Era Selection** | HITL | Choose target iOS release window (**2010 iOS 4** → **2026 Current**). | Era ceiling documented (Note: App Store Connect requires **iOS 15–18+ SDK** for new submissions; 2010–2016 requires enterprise/legacy archive). | Default to **iOS 16–17** or **iOS 18–26** for active devices; keep PWA for legacy Safari. |
| **3** | **Col 2 Refresh (Blockers)** | Auto | Run `Refresh Col 2 (iOS Check)` to classify Android-only hooks, Chaquopy Python, OEM power managers, and silent installers. | `Unclassified` drops for all blocked/era-gated items; every card lists root cause + shim. | Manually classify unknown custom receivers via HITL override. |
| **4** | **Dedupe & Prune Audit** | Auto + HITL | Open `Dedupe Audit` tab; review `MapActivity2.java`, `org.apache.http.legacy`, duplicate permissions. | Zero blind deletions; each duplicate marked `PROXY_DEPRECATE` or `CONSOLIDATE`. | Keep both behind adapter flag until E2E parity passes. |
| **5** | **Col 3 Refresh (IPA Balance)** | Auto | Run `Refresh Col 3 (IPA Balance)` to promote all suitable screens/services into `<app>.ipa` target list. | Invariant holds: `Col 1 == Col 2 Hard-Blocked + Col 3 Suitable`; `Unclassified == 0`. | Re-run Steps 3 & 5 after fixing unclassified nodes. |
| **6** | **Entitlements & Privacy Gate** | HITL | Verify `Info.plist` usage descriptions, `PrivacyInfo.xcprivacy` (iOS 17+), APNs/FCM certs, Critical Alerts (if siren), and Apple Developer provisioning. | Every promoted `NATIVE_READY` / `SHIM_READY` item has required capability listed. | Demote blocked item to `PWA_FALLBACK` or `DEGRADED`. |
| **7** | **Build / Package & Sign-Off** | HITL | Export parity JSON/CSV, update `apk/GitHub/jButterFly_iOS/manifest.plist` & Xcode/CI pipeline (note: `.ipa` compilation requires **macOS / Xcode** or cloud macOS runner). | HITL signs off all critical Col 3 items; SHA-256 recorded. | Distribute via `apk/GitHub/pwa.html` while macOS CI builds `.ipa`. |
| **8** | **END → START (Closed Loop)** | Auto + HITL | Whenever Android APK adds/changes an Activity, loop back to **Step 1 (`Sync Android`)** → checksum drift triggers automatic re-verification of Steps 3 & 5. | Loop badge returns to `SYNCED` with zero silent regressions. | Block release until loop returns green. |

---

## 5. Fresh Observation & Deep-Dive Research (QnBS 5-Pillar Analysis)

Applying the **5-Pillar QnBS Standard** (Best Quality → Flexible Variety Features → High Speed Balanced Approach → Performance Optimized Maximized → Low Cost Value):

1. **Best Quality (Realistic APK → IPA Reality Check):**
   - **Cannot "convert" `.apk` bytecode directly into `.ipa`:** Android DEX/Chaquopy/Manifest binaries cannot be mechanically wrapped into an iOS `.ipa`. Apple requires **native/cross-platform compilation signed with macOS Xcode** (or a Flutter/KMP/React Native shared core + Swift shell).
   - **What works natively with parity (~69% of `jButterFly`'s 51 components):** All core UI Activities (Map, Auth, Settings, Profile, Family/Friends, Groups, History, Geofence UI, Inbox, Privacy, Help/About, Health, System Logs, Avatar Editor/Crop, QR Scanner) have clean SwiftUI/UIKit or PWA equivalents.
   - **What is hard-blocked on iOS (~21%):** `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `REQUEST_INSTALL_PACKAGES` / `DownloadCompletedReceiver` / `PackageInstallStatusReceiver`, `OEM Power Managers` (MIUI/ColorOS/Vivo/Samsung), `SIMTrackingService` (dual-SIM IMEI/IMSI telephony lock), `Chaquopy Python` (`data_processor.py` — **verified 144 lines of pure stdlib `math`: Haversine, path total, radius filter, linear prediction, Base32 geohash; port directly to Kotlin/KMP + Swift to eliminate Chaquopy bloat at \$0 server cost**), and unkillable `WatchdogAlarmReceiver` / `StealthAlarmReceiver`.
   - **What is degraded / era-gated (~10%):** Continuous background GPS (`TrackingService`), Geofence limit (iOS caps at **20 simultaneous regions** via `CLLocationManager`), `AcousticSirenActivity` (requires Apple Critical Alerts entitlement, iOS 12+), and `ForegroundService` notifications (Live Activities iOS 16.1+).

2. **Flexible Variety Features (2010 → 2026 Multi-Era Strategy):**
   - **No single `.ipa` can run on both iOS 4 (2010, armv7 32-bit) and iOS 18–26 (2024–2026, arm64e 64-bit):** Apple dropped 32-bit app execution in **iOS 11 (2017)**.
   - **Recommended Dual-Track Strategy:**
     - **Track A (Active Fleet, iOS 15/16 → Current 2026):** Native **SwiftUI / Kotlin Multiplatform (KMP)** or **Flutter** sharing business logic + Firebase + SQLite schema, packaged as signed `jButterFly.ipa` via GitHub Actions `macos-latest` runner.
     - **Track B (Legacy Devices, iOS 4 → iOS 14, 2010–2020):** Maintain the lightweight **PWA (`apk/GitHub/pwa.html`)** with progressive enhancement (no WebAssembly/ES2022 blockers for older Safari where needed).

3. **High Speed Balanced Approach:**
   - Reuse existing `jFindMe` assets (`pwa.html`, `manifest.plist`, `firebase` Realtime DB + FCM, `data/model/*.kt` schemas) rather than building two unrelated backends.
   - Put shared spatial math (`SpatialMathUtil.kt`), validation (`ValidationEngine.kt`), and sync contracts into **KMP (`shared` module)** or **REST/Firebase Cloud Functions** so Android and iOS stay in lockstep.

4. **Performance Optimized Maximized:**
   - And2Io runs 100% locally in any browser with **zero network calls, zero build step, O(N) single-pass classification (<5ms)**.
   - On iOS mobile runtime: replace aggressive Android `WatchdogAlarmReceiver` polling with Apple's battery-efficient **Significant Location Changes (`startMonitoringSignificantLocationChanges`) + `BGAppRefreshTask` + Silent Push (`content-available: 1`)**.

5. **Low Cost Value:**
   - **Zero-cost prototyping & parity tracking:** And2Io web workbench + GitHub Actions free macOS minutes (or local PWA) eliminates paid cross-platform SaaS wrappers.
   - **Single recurring cost for `.ipa` distribution:** Apple Developer Program (\$99/year) is mandatory for TestFlight / Ad-Hoc / App Store / OTA `itms-services://` (`manifest.plist`) signing.
   - **Zero-cost alternative for internal testers:** Keep `apk/GitHub/pwa.html` live for instant zero-fee iOS browser installs.
