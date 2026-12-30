# SafeZone Notification Architecture — ADR & Master Blueprint

> **Status:** Accepted (Design Alignment Complete — No Kotlin/Cloud Code Modified Yet)  
> **Date:** 2026-12-29  
> **Scope:** Long-run, multi-device, low-cost, flexible notification pipeline between **Device 1 (stationary Host)**, **Device 2 (moving Member)**, **Co-Guardians (`PERM_GEOFENCE`)**, and **Friends/Unassigned (blocked)**.  
> **Linked Functional SSOT:** [safezone_sop.txt](file:///c:/Users/jiten/jAnitGravity/jFindMe/requirement/safezone_sop.txt) (Phase 9)  
> **Linked Test Scenarios:** [Geofencing-Safe-Zone-Stagewise-activities.md](file:///c:/Users/jiten/jAnitGravity/jFindMe/docs/Geofencing-Safe-Zone-Stagewise-activities.md) (`TC-SZ-01` to `TC-SZ-10`)

---

## 1. Locked Architectural Decisions

| Axis | Locked Decision | Rationale |
| :--- | :--- | :--- |
| **Transport & Push (A1)** | **Primary Recommendation:** **Option A** — RTDB-only event log + single Cloud Function fan-out (evolvable to **Option C** relay adapter) | Single source of truth, eliminates duplicate Firestore `fcm_queue` writes/reads, centralizes retries, and supports both FCM (Android) and APNs (iOS). |
| **Multi-Device Fan-Out (A2)** | **Primary Recommendation:** **Server-side ACL fan-out by `PERM_GEOFENCE`** (with optional **Hybrid Topic** only for high-count public/group zones if needed later) | Enforces least-privilege centrally on the server; scales cleanly to 10–100+ devices without moving Device 2 knowing every recipient token. |
| **Cross-Platform Parity (A3)** | **Server owns `eventId` dedup, payload wording, and mute flags**; Android (FCM) & iOS (APNs) act as thin renderers | Guarantees identical wording, timing, silent-mute behavior, and deduplication across both OS platforms with one codebase for business rules. |
| **Storage & Cost (A4)** | **Local SQLite Inbox forever + RTDB rolling TTL (30 days)** for hot sync | Caps cloud storage and egress flat over time while preserving unlimited personal history on each user's device. |
| **Config & Flexibility (R2-A1)** | **Config-driven via Settings UI + RTDB remote override** | Debounce (`2 min`), dwell (`5 min`), GPS accuracy (`<= 50 m`), silent-pause behavior, and RTDB TTL (`30 days`) stay editable per zone/device without app rebuilds. |
| **Observability (R2-A2)** | **Lightweight `eventId` idempotency key + client `received_at` ack timestamp** | Enables real Success / Fail / Latency audit reports across devices with minimal extra write overhead. |

---

## 2. Option Matrix (20-Year Architect Evaluation)

### 2.1 Transport Options (A1)

| Option | Architecture | Multi-Device Scale | Cost Profile | Flexibility / Lock-In | Verdict |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Option A (Recommended Primary)** | **RTDB-only event log** (`zone_events/{zoneId}/{eventId}`) → **1 Cloud Function (`onCreate`)** → FCM / APNs | High (async server fan-out, retries, dead-letter logging) | **Lowest steady-state Firebase cost** (drops Firestore `fcm_queue` document writes/reads/TTL fees completely) | High (all formatting, ACL, dedup, mute logic in one place) | **Best long-run default** for Android + iOS. |
| **Option B (Current Baseline)** | **Hybrid:** RTDB live listener + Firestore `fcm_queue` → Cloud Function/relay → FCM | Medium (dual write paths increase drift & partial-failure risk) | Higher (pays for **both** RTDB and Firestore writes/reads/listeners) | Medium (rules duplicated in Kotlin, Swift, and Firestore queue) | Keep only during transition from V76; do not expand to iOS. |
| **Option C (Zero Lock-In Evolution)** | **Option A + Pluggable Push Relay Interface** (e.g., Cloudflare Worker or self-hosted Node worker for push dispatch) | Very High (decouples push dispatch & multi-provider failover) | Lowest at large scale or when adding webhook/SMS/WhatsApp channels | **Highest** (swap push/notification providers without touching mobile apps) | **Best future evolution** once Option A contract is live. |

### 2.2 Multi-Device Fan-Out Options (A2)

| Option | Mechanism | Security (`PERM_GEOFENCE`) | Per-Device Mute & Ack | Verdict |
| :--- | :--- | :--- | :--- | :--- |
| **Server-Side ACL Fan-Out (Recommended Primary)** | Cloud Function reads zone ACL (`owner` + `PERM_GEOFENCE` guardians) & per-device prefs, sends targeted FCM/APNs per token, writes per-recipient status | **Strict** (zero token exposure to moving Device 2; zero data sent to friends) | **Exact** (each device gets its own `muted_silent` flag and `received_at` ack) | **Best default** for family/team SafeZones (2–100+ devices). |
| **Client-Side Fan-Out** | Moving Device 2 writes directly to each recipient's queue/token | Weak (requires Device 2 to read guardian metadata & enforce ACL on client) | Hard to keep consistent across app versions | **Avoid** for long-run multi-device products. |
| **Hybrid FCM Topic per Zone** | Subscribe authorized devices to `zone_{zoneId}` + direct token for owner/SOS | Medium (topic revocation lags when a guardian is removed) | Weak (all subscribers receive same payload; hard to track per-device acks) | Reserve only if a single zone ever needs **1,000+ passive viewers**. |

---

## 3. Target System Architecture (Option A — Ready for Option C)

```mermaid
flowchart LR
    subgraph D2["Device 2 (Moving Member — Android / iOS)"]
        GPS["GPS / Hardware Geofence\n(<=50m, 60s, 2m debounce)"]
        OFF["Local SQLite Queue\n(Offline + Original TS)"]
        D2UI["Thin Renderer:\nShort OS Popup + Local Inbox"]
    end

    subgraph FB["Firebase Backend (Single Source of Truth)"]
        RTDB["RTDB Hot Log\n/zone_events/{zoneId}/{eventId}\n(30-day rolling TTL)"]
        CFG["RTDB Config & ACL\n/zones/{zoneId}/config & /acl"]
        CF["Single Cloud Function\n(onCreate: dedup, ACL,\nwording, mute, ack, prune)"]
        PUSH["Push Gateway\nFCM (Android) / APNs (iOS)\n(Adapter slot for Option C)"]
    end

    subgraph D1["Device 1 (Stationary Host) & Co-Guardians"]
        D1FG["Foreground: RTDB Live Listener\n(dedup by eventId)"]
        D1BG["Background/Killed: High-Priority Push\n(geofence_sentinel)"]
        D1DB["Local SQLite Inbox (Forever)\n+ Live Map Last-Sync"]
        ACK["Delivery Ack:\n/event_acks/{eventId}/{deviceId}"]
    end

    BLOCK["Friend / Unassigned\n(No PERM_GEOFENCE)\n0 Alerts, 0 Data"]

    GPS -->|"Valid Crossing"| OFF
    OFF -->|"Write once\n(auth refreshed,\ncellular allowed)"| RTDB
    RTDB -->|"onCreate trigger"| CF
    CFG --> CF
    CF -->|"Self-confirm flag\n& muted_silent"| D2UI
    CF -->|"Authorized tokens only"| PUSH
    PUSH --> D1BG
    RTDB -->|"Scoped stream"| D1FG
    D1FG --> D1DB
    D1BG --> D1DB
    D1DB -->|"received_at"| ACK
    CF -.->|"Blocked by ACL"| BLOCK
```

---

## 4. Step-by-Step Notification Process (Device 1 ↔ Device 2)

| Step | What Happens | Who | When | Where | How |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Detect** | Device 2 evaluates hardware/software geofence transition (`ENTER`, `DWELL`, `EXIT`, or initial `ALREADY_INSIDE`). | Device 2 | Immediately after `<= 50 m` GPS accuracy, `60 s` responsiveness, `2 min (120,000 ms)` jitter debounce, schedule window & polygon check. | On Device 2 | Local OS geofence + software fallback. If local latch is empty after reinstall, checks RTDB `current_state` (**G7**) to avoid duplicate `ALREADY_INSIDE`. |
| **2. Persist First** | Crossing is saved locally with **original crossing timestamp** and deterministic `eventId`. | Device 2 | Before any network call (guarantees zero lost crossings if offline). | Device 2 SQLite | Local transaction. Offline crossings replay urgently on Wi-Fi **or** mobile data (bypasses Wi-Fi-only rule) in chronological order. |
| **3. Publish Event** | Device 2 writes one event record to RTDB `zone_events/{zoneId}/{eventId}` (refreshing auth token if stale). | Device 2 → Cloud | Real-time when online; immediately upon reconnect when offline. | Firebase RTDB | Single write (no duplicate Firestore `fcm_queue` write in Option A). |
| **4. Server Gate & Format** | Cloud Function validates `eventId` idempotency, checks `PERM_GEOFENCE` ACL, applies Bell Mute / Per-Device Flag / Full Zone Pause (**G3/G5/G6**), and formats **short OS wording** + **full Inbox metadata**. | Cloud Function | Sub-second on `onCreate`. | Server (single source of truth) | Reads `/zones/{zoneId}/acl` and `/config`. Friends/unassigned without `PERM_GEOFENCE` are dropped (0 alerts, 0 data). |
| **5. Fan-Out** | Server sends targeted high-priority push (`FCM` for Android, `APNs` for iOS) to Device 1 + authorized Co-Guardians, and marks `muted_silent` if muted/paused. | Cloud → D1, D2, Co-Guardians | Immediately after Step 4. | `geofence_sentinel` channel | Background/killed: woken by high-priority push. Foreground: RTDB live listener delivers instantaneously. Both deduplicate on `eventId`. |
| **6. Render & Store** | Each authorized device updates Live Map pin & last-sync metadata, writes **full metadata** to its **local SQLite Inbox (forever)**, and shows **short OS popup** only if not muted/paused/DND. | D2 (self), D1 (host), Co-Guardians | On arrival. | 1) OS tray popup<br>2) SafeZone Inbox<br>3) Live Map | **OS Popup:** `"[Name] [verb] [Zone] at [hh:mm a]"`<br>**Inbox:** Who, Action, Zone, exact crossing Date/Time, Sync Delay, coords/address. |
| **7. Acknowledge** | Receiving device writes lightweight `received_at` timestamp + delivery path (`RTDB` or `PUSH`) to `/event_acks/{eventId}/{deviceId}`. | D1, D2, Co-Guardians | Once saved to local SQLite Inbox. | RTDB `/event_acks` (30-day TTL) | Powers real Success / Fail / Latency reports without polling or duplicating inbox tables. |
| **8. Prune** | Scheduled daily cleanup removes RTDB events & acks older than **`retention_days` (default `30`)**. | Scheduled Cloud Function | Daily (off-peak). | Firebase RTDB | Keeps cloud bill flat; local SQLite Inbox remains permanently on each device. |

### Expected Alert Counts (2-Device Pair: Device 1 + Device 2)

| Scenario | Device 2 (Moving) | Device 1 (Stationary Host) | Friend (No `PERM_GEOFENCE`) | Total |
| :--- | :---: | :---: | :---: | :---: |
| **1 Entry (`ENTER` or `ALREADY_INSIDE`)** | 1 | 1 | 0 | **2** |
| **1 Stay (`DWELL`, once per stay, resets on `EXIT`)** | 1 | 1 | 0 | **2** |
| **1 Exit (`EXIT`)** | 1 | 1 | 0 | **2** |
| **Full `IN + OUT` (no Dwell)** | 2 | 2 | 0 | **4** |
| **Full `IN + DWELL + OUT`** | 3 | 3 | 0 | **6** |

> **Edge Cases Enforced Consistently:**
> - **Bell Mute (G3), Per-Device Flag Mute (G5), Full Zone Pause (G6):** Silence OS popup/sound **only**; silent Inbox entry + Live Map update still happen.
> - **DND / Silent Mode:** Respected for all regular `IN` / `DWELL` / `OUT` events (only SOS overrides DND).
> - **Overlapping SafeZones:** Each zone triggers independently (1 alert per zone crossed).
> - **Reinstall / Clear Data (G7):** Checks RTDB `current_state` before emitting `ALREADY_INSIDE` (fails open offline so real alerts are never dropped).

---

## 5. Minimal Shared Data Contract (RTDB)

```json
{
  "zone_events": {
    "{zoneId}": {
      "{eventId}": {
        "schema_version": 1,
        "zone_id": "{zoneId}",
        "zone_name": "Home",
        "actor_device_id": "dev_2",
        "actor_name": "Member Name",
        "transition": "ENTER | DWELL | EXIT | ALREADY_INSIDE",
        "event_ts_ms": 1766990000000,
        "ingested_ts_ms": 1766990002400,
        "offline_replay": false,
        "lat": 0.0,
        "lng": 0.0,
        "accuracy_m": 18.5,
        "source": "HARDWARE_GEOFENCE | SOFTWARE_FALLBACK | REPLAY",
        "short_title": "Home",
        "short_body": "Member Name entered Home at 10:15 AM"
      }
    }
  },
  "event_acks": {
    "{eventId}": {
      "{recipientDeviceId}": {
        "received_at_ms": 1766990003100,
        "channel": "RTDB_LIVE | FCM | APNS",
        "muted_silent": false
      }
    }
  },
  "zone_config": {
    "{zoneId}": {
      "debounce_ms": 120000,
      "dwell_ms": 300000,
      "max_accuracy_m": 50,
      "silent_when_paused": true,
      "retention_days": 30
    }
  }
}
```

### Deterministic `eventId` Formula
```text
eventId = sha256(actor_device_id + "|" + zone_id + "|" + transition + "|" + bucket(event_ts_ms, debounce_ms))
```
- Prevents duplicates across retries, offline replays, hardware + software dual triggers, and Android/iOS listener races.

---

## 6. Cost & Flexibility Guardrails (No Unbounded Growth)

| Cost Driver | Guardrail | Effect |
| :--- | :--- | :--- |
| **Dual Databases** | Consolidate onto **RTDB-only** (drop Firestore `fcm_queue` in Phase 1) | Eliminates double writes, double reads, and split debugging. |
| **Storage Growth** | **30-day rolling TTL** on `/zone_events` and `/event_acks`; **SQLite forever** on device | Keeps RTDB storage size proportional to 30 days of active traffic, not lifetime history. |
| **Wasted Bandwidth** | Thin push payloads (short title/body + `eventId` + `zone_id`); fetch full details only if missing | Minimal egress per crossing. |
| **Vendor Lock-In** | Wrap push dispatch behind a single `PushAdapter` interface (Option C ready) | Allows swapping FCM/APNs direct calls for a Cloudflare Worker or self-hosted relay later without changing Android/iOS clients. |
| **App Rebuild Overhead** | Expose `debounce_ms`, `dwell_ms`, `max_accuracy_m`, `silent_when_paused`, `retention_days` in **Settings UI + RTDB `zone_config`** | Tune behavior live per zone or device. |

---

## 7. Phased Zero-Downtime Migration Path

1. **Phase 0 — Current Working Tree (Immediate, Zero Architecture Risk):**
   - `jButterFly-release.apk` (`versionCode: 76`) already carries **G1–G5**.
   - **G6 & G7** are implemented in Kotlin and waiting for your next explicit `"build"`.
2. **Phase 1 — Unified RTDB Event Log & Single Cloud Function (Option A):**
   - Introduce `/zone_events/{zoneId}/{eventId}` + `/event_acks/{eventId}/{deviceId}` + `/zone_config/{zoneId}`.
   - Deploy 1 Cloud Function (`onCreate` for ACL fan-out, wording, mute, push) + 1 daily prune function (30-day TTL).
   - Dual-run safely behind a remote feature flag (`use_rtdb_v2_pipeline`) before retiring Firestore `fcm_queue`.
3. **Phase 2 — Thin iOS Renderer & Settings Parity:**
   - Wire `iosApp/` to the exact same `zone_events` / `event_acks` / APNs contract (zero duplicated business rules).
   - Expose the 5 editable timing/retention fields in Settings UI synced to `zone_config`.
4. **Phase 3 — Optional Provider-Agnostic Relay (Option C):**
   - Only when scale, compliance, or extra channels (SMS/WhatsApp/Webhook) justify it, plug a Cloudflare Worker or self-hosted relay behind `PushAdapter`.

---

## 8. Verification Status & Open Items

- **Completed:** Architect alignment (Rounds 1 & 2), Option Matrix, Who/When/Where/How flow, data contract, cost guardrails, and phased migration path documented here.
- **Not Executed (By Agreement):**
  - No Kotlin, Swift, or Cloud Function code was modified in this alignment pass.
  - No Gradle compile or APK build was executed (**G6 & G7** remain unbuilt until you explicitly say `"build"`).
  - Live 2-device field validation (`TC-SZ-01`–`TC-SZ-10`) remains pending after the next build.
