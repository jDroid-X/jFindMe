# Permanent Background Location Permission & Online Ping Architecture (15-Year Cross-OS Master Matrix)

> **Scope:** 2011–2026 (Last 15 years) across Android, iOS/iPadOS, macOS, Linux (Desktop & Mobile), ChromeOS, HarmonyOS, and legacy platforms.  
> **Primary Delivery Channel (Confirmed):** Sideloaded APK / Direct Enterprise Install (`jButterFly`), with comparative notes for Play Store, App Store, and MDM / Device Owner.  
> **Cadence Policy (Confirmed):** Role-based — **Dependent Child:** `15m` stealth guard / `60m` deep-sleep floor · **Adult / Host:** battery-adaptive `30–60m` (dynamically configurable via Settings / `RegistryManager`).  
> **Prime Objective Alignment:** Quality Floor (QnBS) >> 3–5% Marginal ROI >> Balanced Speed >> Performance >> Efficiency >> Low Token Cost.

---

## 1. Honest Architectural Reality Check (Zero Fabrication)

**No stock consumer OS (Android, iOS, or Linux) allows a third-party sideloaded app to lock background location permission as mathematically unrevocable forever.**

| OS Layer / Hard Stop | Can a Sideloaded App Override It? | Real Mitigation |
| :--- | :---: | :--- |
| **User manually toggles Location OFF or Force-Stops app** | ❌ No (kernel enforced) | Detect on next launch/wake; send honest `location_status` + battery + SIM heartbeat |
| **OS Auto-Revoke ("Pause app activity if unused", Android 11+)** | ❌ No silently | Guide user to `ACTION_AUTO_REVOKE_PERMISSIONS` (`OEMPowerWhitelistManager.openAutoRevokeSettings`) |
| **Android 14+ (API 34+) background location-FGS restart ban** | ❌ No | `WatchdogAlarmReceiver` uses `StealthAlarmSentinelEngine` (`setAlarmClock`) instead of restarting location FGS |
| **iOS swipe-kill from App Switcher** | ❌ Standard updates stop | `startMonitoringSignificantLocationChanges()` + `startMonitoringVisits()` relaunch the app on cell/Wi-Fi shift |
| **True OS-locked unrevocable permission** | ✅ Only with **MDM / Device Owner / Supervised iOS** | Out of scope for consumer sideloaded APK; supported as optional enterprise deployment tier |

---

## 2. Complete 15-Year OS Version Matrix (2011–2026)

### A. Android (API 14 → API 36)

| Years | Android Version (API) | Background Location & Wake Constraint | jFindMe / `jButterFly` Mitigation |
| :--- | :--- | :--- | :--- |
| 2011–2012 | 4.0–4.3 ICS / JB (API 14–18) | Install-time permissions; unrestricted `Service` & `AlarmManager` | Direct `startService` + `AlarmManager.set` fallback |
| 2013–2014 | 4.4 KitKat (API 19–20) | Inexact alarm batching introduced | `AlarmManager.setExact()` (`PlatformCompatibilityGateway`) |
| 2014–2015 | 5.0–5.1 Lollipop (API 21–22) | `JobScheduler` added; OEM killers emerge | `AlarmManager.setAlarmClock()` exemption begins |
| 2015–2017 | 6.0–7.1 Marshmallow / Nougat (API 23–25) | Runtime permissions + **Doze Mode** + App Standby | `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + `setAlarmClock()` |
| 2017–2018 | 8.0–8.1 Oreo (API 26–27) | Background execution limits; **Foreground Service** required | `startForegroundServiceCompat()` + persistent low-importance channel |
| 2018–2019 | 9.0 Pie (API 28) | App Standby Buckets; `isLocationEnabled` master switch | `isLocationServicesEnabledCompat()` checks master switch first |
| 2019–2020 | 10 Q (API 29) | `ACCESS_BACKGROUND_LOCATION` split from foreground | 2-stage prompt (`WhenInUse` → `Always`) |
| 2020–2021 | 11 R (API 30) | **No in-app "Allow all the time" dialog**; Auto-Revoke; `<queries>` visibility | Settings redirect + `isAutoRevokeWhitelisted` + `<queries>` manifest |
| 2021–2022 | 12/12L S (API 31–32) | Background FGS launch ban; `SCHEDULE_EXACT_ALARM` | `setAlarmClock()` FGS-start exemption + `canScheduleExactAlarmsCompat()` |
| 2022–2023 | 13 Tiramisu (API 33) | `POST_NOTIFICATIONS` runtime gate; exported receiver flag | Mandatory batch requests notification; `registerReceiverCompat()` |
| 2023–2024 | 14 Upside Down Cake (API 34) | Strict `foregroundServiceType="location"`; background FGS restart throws `SecurityException` | `startForegroundCompat()` degrades safely to `DATA_SYNC`; `WatchdogAlarmReceiver` uses `StealthAlarmSentinelEngine` |
| 2024–2026 | 15 Vanilla Ice Cream / 16 Baklava (API 35–36) | Tighter `dataSync` FGS timeouts; stricter thermal/background throttling | Keep `location` FGS lightweight; rely on `StealthAlarmSentinelEngine` (`28s` WakeLock cap) for overdue catch-up |

### B. iOS & iPadOS (iOS 5 → iOS 26)

| Years | iOS Version | Constraint | `LocationPermissionEngine.swift` Mitigation |
| :--- | :--- | :--- | :--- |
| 2011–2013 | iOS 5–7 | Single location prompt; `UIBackgroundModes: location` | Base CoreLocation background mode |
| 2014–2016 | iOS 8–10 | `WhenInUse` vs `Always` split; Visits API | Progressive escalation + `startMonitoringVisits()` |
| 2017–2019 | iOS 11–12 | Blue background indicator bar; periodic "Still using?" prompt | Clear `NSLocationAlwaysAndWhenInUseUsageDescription` |
| 2019–2020 | iOS 13–14 | Provisional Always; **Approximate vs Precise** toggle; 20-region geofence cap | `NSLocationTemporaryUsageDescriptionDictionary` + 20-region cap |
| 2021–2026 | iOS 15–26 | Strict privacy dashboard; Focus/Low Power throttling | `startMonitoringSignificantLocationChanges()` + Visits + role-based `distanceFilter` |

### C. Linux, Desktop & Alternative OS (2011–2026)

| Platform | Background Location Primitive | Persistence / Wake Strategy | Real Limit |
| :--- | :--- | :--- | :--- |
| **Desktop Linux** (Ubuntu/Fedora/Debian/Arch) | `GeoClue2` D-Bus + `NetworkManager` / Wi-Fi BSSID | `systemd --user` timer (`15m`/`60m`, `Persistent=true`) | Requires `polkit`/agent authorization; laptops sleep with no wake-on-radio |
| **Mobile Linux** (Ubuntu Touch / PostmarketOS / SailfishOS) | `GeoClue2` / ModemManager + cell tower | `systemd` timer + ModemManager cell query | Hardware GNSS varies widely by SoC |
| **macOS** (10.7 → macOS 16) | `CoreLocation` + `launchd` `StartInterval` | `launchd` agent with Wi-Fi triangulation | User-controlled Privacy & Security toggle |
| **ChromeOS / ARC++** | Android container + Chrome Geolocation API | Same as Android 9–13 container rules | Container sleeps when lid closes |
| **HarmonyOS / HarmonyOS NEXT** | `ohos.permission.LOCATION_IN_BACKGROUND` + Continuous Task | Background task + cell fallback | Strict Huawei power manager whitelist |
| **Legacy (2011–2019)** (Windows Phone, BlackBerry 10, KaiOS) | OS background location agent (historical / EOL) | Best-effort HTTP/REST telemetry only | Platforms deprecated / EOL |

---

## 3. All-Brands OEM Background Kill-Switch Matrix (`OEMPowerWhitelistManager.kt`)

| OEM / Brand | OS Skin | Hidden Kill Switch | Code Coverage Status |
| :--- | :--- | :--- | :--- |
| **Xiaomi / Redmi / POCO** | MIUI / HyperOS | Autostart + No Restrictions + Lock in Recents | ✅ `com.miui.securitycenter` + `<queries>` |
| **Realme / Oppo / OnePlus** | ColorOS / RealmeUI / OxygenOS | Allow auto-launch + Allow background activity + Freeze exemption | ✅ `com.oplus.safecenter`, `com.coloros.safecenter`, `com.oplus.battery`, `com.oneplus.security` + `<queries>` |
| **Vivo / iQOO** | FuntouchOS / OriginOS | High background power + Autostart | ✅ `com.vivo.permissionmanager`, `com.iqoo.secure` + `<queries>` |
| **Samsung** | OneUI | Never sleeping apps + Unrestricted battery | ✅ `com.samsung.android.lool`, `com.samsung.android.sm` + `<queries>` |
| **Huawei / Honor** | EMUI / MagicOS | App Launch → Manage manually | ✅ `com.huawei.systemmanager`, `com.hihonor.systemmanager` + `<queries>` |
| **Transsion (Tecno/Infinix/Itel)** | HiOS / XOS | Phone Master Auto-run / Power Marathon | ✅ `com.transsion.phonemanager`, `com.transsion.phonecleaner` + `<queries>` |
| **Asus** | ZenUI / ROG UI | Mobile Manager Auto-Start | ✅ `com.asus.mobilemanager` + `<queries>` |
| **Lenovo / Motorola** | ZUI / MyUX | Startup / PureBackground / Unrestricted battery | ✅ `com.lenovo.safecenter`, `com.lenovo.security` + `<queries>` |
| **Nokia / HMD** | Android One / Evenwell | Evenwell Power Saver whitelist | ✅ `com.evenwell.powersaving.g3` + `<queries>` |
| **Sony** | Xperia UI | STAMINA mode exclusion | ✅ `com.sonymobile.superstamina` + `<queries>` |
| **Meizu** | Flyme | Flyme Security SmartBG / AppSec | ✅ **Added** `com.meizu.safe` + `<queries>` |
| **ZTE / Nubia / RedMagic** | MyOS / RedMagic OS | HeartyService ClearApp whitelist | ✅ **Added** `com.zte.heartyservice` + `<queries>` |
| **Nothing** | Nothing OS | SmartCenter background settings | ✅ **Added** `com.nothing.smartcenter` + `<queries>` |
| **Pixel / AOSP / Fairphone / LineageOS / GrapheneOS** | AOSP / Stock | Standard Doze + Auto-Revoke (no OEM cleaner) | ✅ Standard `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + `ACTION_AUTO_REVOKE_PERMISSIONS` |
| **Legacy (LG / HTC / Sharp / Fujitsu / BlackBerry)** | Legacy skins | Standard battery exemption / App Details fallback | ✅ Safe fallback to `launchStandardBatterySettings()` |

---

## 4. 4-Quadrant State Machine (Screen ON/OFF × App ON/OFF)

| Quadrant | Device State | Step-by-Step Execution Flow | Active Engine | Target Cadence |
| :---: | :--- | :--- | :--- | :--- |
| **Q1** | **Screen ON · App ON** | 1. Foreground UI renders live map.<br>2. `TrackingService` streams high-accuracy/balanced updates.<br>3. Anti-jump filter validates speed/radius/confirm window.<br>4. Writes SQLite + Firebase RTDB live node.<br>5. Updates `PREF_LAST_ONLINE_PING_EPOCH` on ACK. | `TrackingService` + `MapActivity` | Live / movement-based |
| **Q2** | **Screen ON · App OFF (background/killed)** | 1. If `TrackingService` alive & ticking (`< online_ack_fresh_mins`) → suppresses redundant alarm.<br>2. If dead/stale (Android 14+ kill or swipe-kill) → `StealthAlarmReceiver` / `WatchdogAlarmReceiver` fires via `setAlarmClock()`.<br>3. Acquires `PARTIAL_WAKE_LOCK` (`28s` cap), runs Tier 1→2→3 acquisition, pushes RTDB + catches up pending `commands`, releases WakeLock.<br>4. On iOS: `SignificantLocationChanges` / `Visits` relaunches in background. | `StealthAlarmSentinelEngine` / `LocationPermissionEngine` | Child: `15m` · Host: `30–60m` |
| **Q3** | **Screen OFF · App ON (locked in background)** | 1. Doze enters after idle window.<br>2. `TrackingService` holds FGS notification; if OEM throttles GPS, `WatchdogAlarmReceiver` detects stale `lastTick`.<br>3. `StealthAlarmSentinelEngine` wakes via `setAlarmClock()` (punches Doze + ColorOS/MIUI/OneUI freezer).<br>4. On network loss: persists to SQLite offline vault; flushes immediately on reconnect. | `TrackingService` + `WatchdogAlarmReceiver` + `StealthAlarmSentinelEngine` | Child: `15m` · Host: `30–60m` |
| **Q4** | **Screen OFF · App OFF (deep sleep / reboot)** | 1. **Reboot:** `SecurityReceiver` (`BOOT_COMPLETED`) re-arms `StealthAlarmSentinelEngine` + `WatchdogAlarmReceiver`.<br>2. **Deep Sleep:** `setAlarmClock()` fires at `15m` (Child/PowerSave/stale) or `30–60m` (Host healthy).<br>3. **No Internet:** Logs cell tower (`MCC/MNC/LAC/CID`) into SQLite (`sim_transaction_log`), marks overdue.<br>4. **Screen/Network returns:** `triggerCatchUpIfOverdue()` fires immediately if `elapsed >= effectiveInterval`. | `StealthAlarmSentinelEngine` + `CellTowerSentinel` + SQLite Vault | Child: `15m` guard / `60m` deep-sleep floor · Host: `30–60m` |

### Location Acquisition Fallback Ladder (Always Lowest Cost That Succeeds)
1. **Tier 1 — Fresh GNSS/Fused Fix** (`10s` timeout, `PRIORITY_BALANCED_POWER_ACCURACY` for stealth).
2. **Tier 2 — Cached OS/Fused Last Location** (`3s` timeout, anti-jump validated).
3. **Tier 3 — Serving Cell Tower Telemetry** (`CellTowerSentinel`: MCC/MNC/LAC/CID — works even when GPS is OFF).
4. **Tier 4 — Offline SQLite Vault** (zero data loss; auto-flushed on next connectivity catch-up).
5. **Tier 5 — Remote Command Catch-Up** (reads `/devices/{agentId}/commands` & `/device/remote_command` during stealth WakeLock window even if `TrackingService` was killed).

---

## 5. 5W1H Matrix — When, Where, What, How, Why

| Question | Answer |
| :--- | :--- |
| **WHEN** does an online ping fire? | On live movement (Q1), on `StealthAlarm` tick (`15m` Child/PowerSave/stale or `30–60m` Host healthy), on `Watchdog` stale detection (`>= online_ack_fresh_mins`, default `15m`), on wake/unlock/network recovery when `elapsed >= interval`, or on remote `DEVICE_SYNC` command catch-up. |
| **WHERE** is telemetry written? | Primary: Firebase RTDB `/devices/{agentId}/telemetry` & `/devices/{agentId}/device/live`. Offline buffer: local SQLite (`sim_transaction_log`, location history, `security_audit_log`). Config SSOT: `system_registry` SharedPreferences + SQLite `dynamic_config`. |
| **WHAT** payload is sent? | Sanitized `UserLocation` (timestamp, accuracy, source tier, speed, heading, geohash, battery %, charging state, SOS flag, route label) — or cellular-only heartbeat when GPS is off/denied. *(No raw PII logged for minor profiles.)* |
| **HOW** does it survive OS killers? | Android: `AlarmManager.setAlarmClock()` + `PARTIAL_WAKE_LOCK (28s)` + `goAsync()` + `DATA_SYNC` FGS fallback + OEM whitelist + `<queries>` visibility + Auto-Revoke redirect. iOS: `UIBackgroundModes: location` + `SignificantLocationChanges` + `Visits` + 20-region `CLCircularRegion` cap. |
| **WHY** is this layered instead of one always-on GPS loop? | **Prime Objective (QnBS):** Always-on GNSS drains battery in hours, triggers OEM thermal/battery kills (making tracking *worse*), and inflates data/RTDB cost. Layered FGS → AlarmClock → Catch-Up → Cell Fallback maximizes real-world online uptime at minimal battery and token/bandwidth cost. |

---

## 6. 4-Quadrant State Machine & Fallback Flow (Mermaid)

```mermaid
flowchart TD
    A["Device Event: Movement / Alarm / Wake / Airplane OFF"] --> B{"Eligibility Guard: Active & Not Paused?"}
    B -- "No" --> Z["Cancel Alarms / Suppress Ping"]
    B -- "Yes" --> C{"TrackingService Alive & ACK Fresh?"}
    C -- "Yes (Q1/Q3 Healthy)" --> D["Suppress Redundant Alarm (Save Battery)"]
    C -- "No (Q2/Q4 Stale or Killed)" --> E["AlarmManager.setAlarmClock + PARTIAL_WAKE_LOCK (28s)"]
    E --> F["Tier 1: Fresh GNSS/Fused Fix (10s)"]
    F -- "Timeout / GPS Off" --> G["Tier 2: Cached OS Last Location (3s)"]
    G -- "Unavailable" --> H["Tier 3: Cell Tower MCC/MNC/LAC/CID"]
    F -- "OK" --> I["Anti-Jump Filter & TelemetryFailoverRouter"]
    G -- "OK" --> I
    H --> I
    I -- "Online" --> J["Write Firebase RTDB + Update PREF_LAST_ONLINE_PING_EPOCH"]
    I -- "Offline" --> K["Tier 4: SQLite / iOS Ring Buffer (200 cap)"]
    J --> L["Tier 5: Catch Up Pending Remote Commands"]
    K --> M["Flush on Next Connectivity / Airplane OFF / Unlock"]
```

---

## 7. Enterprise Unrevocable Tier — MDM / Device Owner / Supervised iOS Blueprint

For deployments where **true OS-locked, unrevocable background location** is legally authorized and required (corporate fleet or managed family device), sideloaded consumer APKs are insufficient. Use the platform-native managed tier:

| Platform | Enrollment Mode | Controls Locked by OS Kernel |
| :--- | :--- | :--- |
| **Android 8–16** | **Device Owner (DPC)** via QR / Zero-Touch (`adb shell dpm set-device-owner` on factory-reset device) | `setPermissionGrantState(ACCESS_BACKGROUND_LOCATION, PERMISSION_GRANT_STATE_GRANTED)`, `DISALLOW_CONFIG_LOCATION`, `setAutoRevokeWhitelisted`, disable force-stop / uninstall, exempt from Doze |
| **iOS 15–26** | **Supervised Mode** (Apple Configurator 2 / Apple Business Manager + MDM profile) | Prevent app removal, lock Location Services via MDM payload restrictions, auto-configure `jfindme_telemetry_endpoint_url` via Managed App Config (`UserDefaults`) |
| **Linux (Fleet)** | **Root `systemd` unit + locked `polkit` rule** | `GeoClue2` allowlist rule in `/etc/geoclue/geoclue.conf` + `Restart=always` + `systemd` `Persistent=true` timer |

---

## 8. Prime Objective Alignment (QnBS Scorecard)

- **Quality Floor:** Zero false "100% unrevocable" claims; all 15+ OEMs have explicit intents & `<queries>` entries; `OEMPowerWhitelistManager` now consumes `PlatformCompatibilityGateway` as its single source of truth; iOS now has a real `LocationPermissionEngine.swift` + zero-dependency `TelemetryPingQueue`.
- **3–5% Marginal ROI:** Fixed 3 missing Android 11+ `<queries>` + OEM intents (`meizu`, `zte`, `nothing`), removed duplicated brand checks, closed the `AIRPLANE_MODE_CHANGED` (`ONLINE_RESTORED`) catch-up gap in `SecurityReceiver.kt`, and wired the iOS offline queue + HTTPS uploader.
- **Balanced Speed & Performance:** `28s` WakeLock safety cap + zero-redundancy ACK suppression prevents duplicate wakeups when `TrackingService` is already healthy.
- **Efficiency & Low Cost:** Role-based cadence (`15m` Child / `30–60m` Host) cuts idle wakeups by up to 75% on adult devices while preserving child-safety latency; iOS uses pure `URLSession` stdlib (zero Firebase SDK bloat).

---

## 9. Real Code Audit Log (No-Build Verification Pass)

| # | File | Gap Found | Fix Applied |
| :-: | :--- | :--- | :--- |
| 1 | `PlatformCompatibilityGateway.kt` | No aggregate SSOT property for aggressive OEM brands | Added `isAggressiveOemBrand` |
| 2 | `OEMPowerWhitelistManager.kt` | `isAggressiveOem()` and `getBrandInstructions()` duplicated 20+ raw `contains()` checks | Refactored both to consume `PlatformCompatibilityGateway` flags |
| 3 | `SecurityReceiver.kt` | `ACTION_AIRPLANE_MODE_CHANGED` (`isOn == false`) only logged `ONLINE_RESTORED` without triggering catch-up ping or re-arming stealth alarm | Added `dispatchCatchUpAsync(context, "AIRPLANE_OFF")` + `StealthAlarmSentinelEngine.scheduleNextStealthPulse(context)` |
| 4 | `LocationPermissionEngine.swift` + `ContentView.swift` | In-memory location updates only; no HTTPS upload, cadence throttle, or offline ring buffer | Added zero-dependency `TelemetryPingQueue` (200-item persistent cap, dynamic endpoint via `UserDefaults`, role-based cadence gate) + passive SwiftUI status rows |
| 5 | `StealthAlarmReceiver.kt` / `WatchdogAlarmReceiver.kt` / `StealthAlarmSentinelEngine.kt` | Checked `PREF_LAST_ONLINE_PING_EPOCH` writers (`TelemetryFailoverRouter`, `LocationAcquisitionGateway`, `SimForensicWorker`) | Verified healthy — **no speculative edit made** |
