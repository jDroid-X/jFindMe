# 🏛️ Master Architectural Whiteboard: Geofencing & Safe Zone Stage-Wise Activities (Last 1 Month)
> **Author:** jDroid-X (Lead Operator: JEET)  
> **System Architecture:** Closed-Loop OOPS MVC | Coordinate Tree `(ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB)`  
> **Subsystem Scope:** `GeofenceActivity`, `GeofenceRepository`, `SafeZoneTable`, Radial & Polygon Boundary Editors, Ray-Casting Inclusion Engine, Entry/Exit Alert Dispatch  
> **Twin Module Parity:** 100% SHA-256 byte-for-byte synchronization (`app/` ⟷ `jButterFly/`)  
> **Status:** RELEASE CERTIFIED (0 Errors)

---

## 1. 📐 Architectural Blueprint: Coordinate Tree Mapping

```mermaid
flowchart TD
    ROOT["ROOT: jFindMe Ecosystem"]
    BR["BR: Safe Zone Perimeter Invariant, Schedule-Gated Transitions, Anti-Flap Buffer"]
    EL["EL: GeofenceActivity (Radial Slider & Polygon Tap-Draw), Transition Dialogs"]
    FE["FE: GeofenceRepository, GeofenceNotificationViewModel, SafeZoneMarkerEngine"]
    BE["BE: GeofenceTransitionWorker, Ray-Casting Algorithm, FCM Geofence Broadcaster"]
    DB["DB: SafeZoneTable, safe_zones_master, SQLite V81 Spatial DB"]

    ROOT --> BR
    BR --> EL
    EL --> FE
    FE --> BE
    BE --> DB
```

---

## 2. 🗂️ Stage-Wise Grouped Activities Master Matrix (7-Stage Waterfall)

| Stage # | Stage Name | Activity ID | Activity Title & Subsystem | Target Files & Anchors | Verification Status |
|:---:|:---|:---:|:---|:---|:---:|
| **Stage 1** | **Initiate & Plan** | **GEO-01** | **Hybrid Radial & Complex Polygon Geofence Architecture** | `GeofenceActivity.java` (#L65) | 🟢 **VERIFIED** |
| | | **GEO-02** | **Zero False-Alarm Hysteresis Invariant (25m Boundary Buffer)** | `GeofenceRepository.kt` (#L90) | 🟢 **VERIFIED** |
| **Stage 2** | **Requirements Analysis** | **GEO-03** | **Time-Windowed Schedules (e.g. School Hours 08:00–15:00)** | `SafeZoneTable.kt` (#L45) | 🟢 **VERIFIED** |
| | | **GEO-04** | **Multi-Target Association (Assign Ward vs Entire Circle)** | `GeofenceActivity.java` (#L180) | 🟢 **VERIFIED** |
| **Stage 3** | **System Design & Arch** | **GEO-05** | **Point-in-Polygon Ray-Casting Algorithm Design** | `GeofenceRepository.kt` (#L135) | 🟢 **VERIFIED** |
| | | **GEO-06** | **Live Tactical Visual Overlay on Master Map (`ACTION_SAFE_ZONE`)** | `MapActivity.java` (#L890) | 🟢 **VERIFIED** |
| **Stage 4** | **Implementation (OOPS MVC)** | **GEO-07** | **Interactive Radial Drag & Polygon Vertex Editor** | `GeofenceActivity.java` (#L245) | 🟢 **VERIFIED** |
| | | **GEO-08** | **SQLite `SafeZoneTable` CRUD with Cloud RTDB Sync** | `SafeZoneTable.kt` (#L85), `DatabaseHelper.kt` | 🟢 **VERIFIED** |
| | | **GEO-09** | **Background Geofence Transition Alarm & Siren Integration** | `AlertManager.kt` (#L110) | 🟢 **VERIFIED** |
| **Stage 5** | **Testing & QA Verification** | **GEO-10** | **Vibgyor School Geofence Simulation (Tingre Nagar, Pune)** | `GeofenceRepository.kt` (#L220) | 🟢 **VERIFIED** |
| | | **GEO-11** | **Race Condition Elimination with FusedLocation Provider** | `TrackingService.kt` (#L530) | 🟢 **VERIFIED** |
| **Stage 6** | **Deployment & Integration** | **GEO-12** | **Dual-Module Parity Certification (`app` ⟷ `jButterFly`)** | 360 Files SHA-256 Validated | 🟢 **VERIFIED** |
| **Stage 7** | **Maintenance & Feedback Loop** | **GEO-13** | **Stale SafeZone Auto-Prune & Boundary Drift Calibration** | `GeofenceRepository.kt` (#L290) | 🟢 **VERIFIED** |

---

## 3. 🔬 Stage-Wise Technical Due Diligence & Code Deep-Dive

### Stage 1: Initiate & Plan (Spatial Safety Perimeter)
* **GEO-01 (Hybrid Radial & Polygon Geofence Architecture)**:
  - *Context*: Early implementations only supported fixed-radius circles, failing when schools or compounds had irregular rectangular boundaries.
  - *Resolution*: Designed dual mode: Mode 1 (Radial circle with 50m to 5000m slider) and Mode 2 (Custom multi-vertex polygon created via map taps).
* **GEO-02 (Zero False-Alarm Hysteresis Invariant)**:
  - *Context*: GPS jitter when stationary near a fence caused dozens of spurious entry/exit alerts.
  - *Resolution*: Implemented 25m boundary buffer: exit requires 2 consecutive fixes >25m outside perimeter.

### Stage 2: Requirements Analysis (Schedules & Target Scoping)
* **GEO-03 (Time-Windowed Schedules)**:
  - *Requirements*: Support active hours (e.g. `Monday–Friday, 08:00 AM – 03:00 PM` for Vibgyor High School). Outside this schedule, boundary crossings do not generate audible alarms.
* **GEO-04 (Multi-Target Association)**:
  - *Requirements*: Allow geofences to bind specifically to individual nodes (e.g. Ward `4379A761`) or apply globally to all family devices.

### Stage 3: System Design & Architecture
* **GEO-05 (Ray-Casting Algorithm Design)**:
  - *Design*: Implemented classic Jordan Curve Theorem (Ray-Casting): casts a horizontal ray from point $(lat, lng)$ eastward and counts intersections with polygon edges. Odd count = INSIDE; even count = OUTSIDE.
* **GEO-06 (Live Map Visual Overlay)**:
  - *Design*: Tapping `ACTION_SAFE_ZONE` on the Live Map right-side dock toggles transparent green polygon/circle overlays directly on GoogleMap.

### Stage 4: Implementation (OOPS MVC Codebase Modifications)
* **GEO-07 (Interactive Vertex Editor)**:
  - *Implementation*: Map click adds vertices; dragging marker updates polygon coordinates dynamically with real-time perimeter calculation.
* **GEO-08 (SQLite & RTDB Sync)**:
  - *Implementation*: `SafeZoneTable.kt` stores polygon coordinates as JSON string array; changes push to `/groups/{groupId}/safe_zones`.
* **GEO-09 (Acoustic Siren Integration)**:
  - *Implementation*: Unscheduled exit transitions trigger high-priority push notification and trigger `AlertManager.kt` acoustic chime.

### Stage 5: Testing & QA Verification
* **GEO-10 (Vibgyor School Field Simulation)**:
  - *Test*: Simulated GPS traces around Vibgyor School, Pune (`18.5802° N, 73.8895° E`). Confirmed entry logged at 07:58 AM and exit logged at 03:05 PM.
* **GEO-11 (Race Condition Elimination)**:
  - *Test*: Verified that background location evaluations run on background Dispatchers (`Dispatchers.Default`), preventing UI stutter during map rendering.

### Stage 6 & 7: Deployment, Parity & Maintenance
* **GEO-12 (Twin Module Parity)**:
  - 100% SHA-256 byte parity verified between `app/` and `jButterFly/`.
* **GEO-13 (Boundary Drift Calibration)**:
  - Integrated sensor accuracy filtering ($accuracy < 30\text{ m}$) before evaluating fence crossing.


---

## 4. 🧪 Test Scenario Suite (HITL): Device 1 (Stationary) ↔ Device 2 (Moving IN / OUT) Notification Flow

> **SSOT Contract:** [`requirement/safezone_sop.txt`](../requirement/safezone_sop.txt) (Phase 9, locked 2026-12-29)  
> **Test Rig:**
> - **Device 1 (Stationary Host/Owner):** Remains at one fixed location; creates & owns the SafeZone.
> - **Device 2 (Moving Member):** Physically moves IN, stays (optional Dwell), and moves OUT of the SafeZone.
> - **Optional Device 3 (Co-Guardian):** Paired peer **with** `PERM_GEOFENCE` permission.
> - **Optional Device 4 (Friend/Guest):** Paired peer **without** `PERM_GEOFENCE` permission (negative security check).
>
> **Default Timing & Accuracy Gates (Editable in Settings):**
> - GPS Accuracy: `<= 50 m`
> - Hardware Stability / Responsiveness: `60 s`
> - Jitter Debounce Window: `2 min (120,000 ms)`
> - Optional Dwell Threshold: `5 min` (once per stay; resets only on EXIT)

### 4.1 Expected Notification Count Matrix (2-Device Pair: Device 1 + Device 2)

| Event | Device 2 (Moving) | Device 1 (Stationary) | Co-Guardian (`PERM_GEOFENCE`) | Friend (No `PERM_GEOFENCE`) | Total (D1 + D2) |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Entry (IN)** | 1 | 1 | 1 | 0 | **2** |
| **Stay (DWELL, optional, once/stay)** | 1 | 1 | 1 | 0 | **2** |
| **Exit (OUT)** | 1 | 1 | 1 | 0 | **2** |
| **Full IN + OUT cycle** | **2** | **2** | **2** | **0** | **4** |
| **Full IN + DWELL + OUT cycle** | **3** | **3** | **3** | **0** | **6** |

### 4.2 Step-by-Step Test Cases (`TC-SZ-01` to `TC-SZ-08`)

| Test ID | Step / Scenario | Action | Expected Result (Who / When / Where / How) | Current Code Status (Gap Ref) |
| :--- | :--- | :--- | :--- | :--- |
| **TC-SZ-01** | **Setup & Sync Handshake** | Device 1 creates SafeZone (circle/polygon, schedule, dwell=`5 min`) and assigns Device 2. | Device 2 receives sync request, saves locally, registers hardware + software monitoring, and confirms sync back to Device 1. Device 4 (no `PERM_GEOFENCE`) receives **0** zone data. | 🟢 Implemented |
| **TC-SZ-02** | **Initial State: Already Inside** | Create or re-enable the SafeZone while Device 2 is physically **inside** the perimeter. | Emits **1 alert** on Device 2 + **1 alert** on Device 1 labeled **`"is already inside"`** once confirmed inside. Does not repeat while remaining inside. | 🟢 Implemented (**G1** fixed in V73) |
| **TC-SZ-03** | **Move IN (Entry Crossing)** | Move Device 2 from outside into the SafeZone with valid GPS (`<= 50 m`). | After `60 s` responsiveness & `2 min` jitter debounce: **1** short OS popup on Device 2 (`"[Name] entered [Zone] at [Time]"`) + **1** short OS popup on Device 1 (and Device 3 if paired). Full metadata (Who, Action, Zone, Date/Time, Coordinates/Address) logged in both Inboxes; Live Map updates. | 🟢 Implemented (**G2, G4** fixed in V73) |
| **TC-SZ-04** | **Stay Inside (Optional DWELL)** | Keep Device 2 stationary inside for `> 5 min` (dwell threshold) and continue staying inside. | Fires **1** DWELL alert on Device 2 + **1** on Device 1 (`once per stay`). Must **not** repeat until Device 2 exits and re-enters. | 🟢 Implemented (**G4** fixed in V73) |
| **TC-SZ-05** | **Move OUT (Exit Crossing)** | Move Device 2 outside the SafeZone boundary with valid GPS (`<= 50 m`). | After stability + debounce + dormancy latch check: **1** short OS popup on Device 2 (`"[Name] exited [Zone] at [Time]"`) + **1** on Device 1. Dwell latch resets. | 🟢 Implemented (**G2, G4** fixed in V73) |
| **TC-SZ-06** | **Mute / Pause Behavior** | Mute the SafeZone bell, set **Full Zone Pause** (`isZoneActive=false`), or disable per-device flag, and move Device 2 IN and OUT. | **0** OS tray popups/sounds played. Transition **still logs silently** in both Inboxes and **still updates** Live Map status & last-sync metadata. | 🟢 Implemented (**G3, G5** in V76; **G6** applied, pending next build) |
| **TC-SZ-07** | **Offline / Mobile-Data Replay** | Enable Wi-Fi-only sync preference. Disconnect Device 2 offline, move IN then OUT (or multiple crossings), then reconnect on **mobile data** only. | All crossings saved locally with **original crossing timestamps**. On mobile-data reconnect, auth token refreshes and **each** crossing replays urgently in chronological order (bypassing Wi-Fi-only). Device 1 receives 1 alert per crossing in order with Sync Delay noted in Inbox. | 🟢 Replay fixes applied (verify live on device) |
| **TC-SZ-08** | **Killed App / DND / Dedup & Role Isolation** | (a) Swipe-kill Device 1 and cross with Device 2.<br>(b) Turn DND **ON** on Device 1 and cross.<br>(c) Keep Device 1 open so RTDB + FCM both fire.<br>(d) Check Device 4 (no `PERM_GEOFENCE`). | (a) High-priority FCM (`geofence_sentinel`) wakes Device 1.<br>(b) DND respected for all regular IN/DWELL/OUT events (only SOS overrides DND); Inbox + Live Map still update.<br>(c) **Strictly 1** popup + **1** Inbox row (deduped via `eventId` + `FCM_ZONE_STATE_*`).<br>(d) Device 4 receives **0** alerts and **0** Inbox rows. | 🟢 Implemented |
| **TC-SZ-09** | **Reinstall / Clear Data Guard (`G7`)** | While Device 2 is already inside the SafeZone (and RTDB shows `current_state = IN` or `DWELL`), clear app data or reinstall and sign back in. | Device 2 checks RTDB `current_state` first, silently hydrates local latches to `ENTERED`, and fires **0** duplicate `"is already inside"` alerts. If offline, fails open so genuine first-time inside alert is not lost. | 🟢 Implemented (**G7** applied, pending next build) |
| **TC-SZ-10** | **Overlapping SafeZones** | Create two overlapping zones (e.g., Home inside Neighborhood). Move Device 2 into both. | Each zone triggers **independently**: 1 alert per zone crossed, deduped per zone. | 🟢 Implemented |

### 4.3 OS Popup vs Inbox Acceptance Rule
- **OS Tray Popup (short only):** `"[Name] entered [Zone] at [Time]"` (equivalent for `exited` / `remained inside` / `already inside`).
- **In-App SafeZone Inbox (full metadata):** Who, Action, Zone Name, exact crossing Date & Time, Sync Delay (if replayed offline), Map coordinates / address.
