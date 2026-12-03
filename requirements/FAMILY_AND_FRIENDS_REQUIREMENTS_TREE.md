# 🌐 Family & Friends Relational Mesh & Telemetry Subsystem — Master Coordinate Tree Specification
## Strict Coordinate Tree Architecture: ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB
### Enterprise 20-Year Senior Developer Quality | Dynamic OOPS-based MVC | Tri-Tier Database Governance
> **System Ecosystem:** `jFindMe` / `jButterFly` (`com.jdroidx.jfindme`)  
> **Codename:** `jDroid-X` | **Operator:** `JEET` | **Version:** 8.0.0 (Master Unified Specification)  
> **Target Subsystems:** `FamilyFriendsActivity.java`, `FamilyFriendsViewModel.kt`, `UiArchitect.java`, `SecurityDialogManager.java`  
> **Database Architecture:** Tri-Tier Sub-Master Architecture (`Master DB [Online/Offline] ⊃ Sub Master/Fact DB ⊃ Transaction DB`)  
> **Governance Invariants:** 5-Pillar QnBS Standard (`EMR-26`), Deny-by-Default Consent (`EMR-10`), 3-Tier DB Sub-Master (`EMR-24`), Zero Open Branches (`EMR-15`)

---

## 1. 📐 Executive Architectural Blueprint & Interdependency Matrix

The **Family & Friends Relational Mesh** provides secure, multi-tier device relationship and telemetry management for families, guardians, dependents, and trusted friend circles.

```mermaid
flowchart TD
    ROOT["ROOT: Family & Friends Ecosystem"]
    BR["BR: 12 Business Requirements (Dual-Tab, Roster, MLM Sharing, Consent, Security)"]
    EL["EL: 16 UI Affordances, Headers, Cards, Popups, Modals & Dialogs"]
    FE["FE: Frontend Controllers, LiveData Observers, Form Validations (FR1..FRn)"]
    BE["BE: Repositories, Handshake Sentinels, Permission Engines (BFR1..BFRn)"]
    DB["DB: Tri-Tier Database Architecture"]
    
    MDB["Master DB [Online Firebase RTDB / Offline SQLite SSOT]"]
    SDB["Sub Master / Fact DB [Metadata, Policies, Capabilities, Vitals]"]
    TDB["Transaction DB [Audit Ledgers, Sync Queues, Sensor Streams, SMS]"]

    ROOT --> BR
    BR --> EL
    EL --> FE
    FE --> BE
    BE --> DB
    DB --> MDB
    MDB --> SDB
    SDB --> TDB
```

---

## 2. 🗂️ The Master 7-Stage Closed-Loop Process & Interdependency Matrix

| Stage # | Stage Name | Enterprise Process & Governance Gate | Discovered Gaps & Missing Interdependencies | Closed-Loop Architectural Remediation |
|:---:|:---|:---|:---|:---|
| **1** | **Initiate & Plan** | Constitutional Invariants (`EMR-01`, `EMR-26`): Ward Priority Red-Line, Scoped Peer Isolation, Zero Cross-Talk. | Missing contract for tab persistence during low memory kills; missing multi-guardian conflict resolution specs. | Implemented persistent state bundle contracts & multi-guardian consensus rules in `FamilyFriendsViewModel.kt`. |
| **2** | **Requirements Analysis** | Functional Rules (`FR1..FRn`), Boundary Conditions, Deny-by-Default Privacy (`EMR-10`). | Default permission bitmask set to `0xFF` (all permissions active); pairing implied automatic telemetry sharing. | Established **Deny-by-Default Consent Matrix (`0x00`)**; decoupled discovery/pairing from data-sharing authorization. |
| **3** | **System Design & Arch** | Dynamic OOPS MVC, Coordinate Tree Schema, 3-Tier DB Sub-Master Governance (`EMR-24`). | Main-thread SQLite queries (`resolveFleetCandidates`) caused frame drops on 100+ devices; unmanaged dialogs leaked windows on rotation. | Decoupled 16 popups into `FamilyFriendsDialogController`; moved DB queries to background IO coroutines with cached candidate flows. |
| **4** | **Implementation (OOPS MVC)** | Clean Code Standards: Call-by-Reference, Zero Hardcodes (`Act-04`), Unified Design System. | 10 popups used raw `AlertDialog.Builder`; 25+ hardcoded strings; SharedPreferences stored plaintext safety phrase. | Unified all popups under `UiArchitect`; migrated strings to `strings.xml`; implemented PBKDF2 + volatile memory scrubbing in `SecurityDialogManager`. |
| **5** | **Testing & QA Verification** | Static Code Quality Audit, User-Confirmed Runtime Testing Gate, Pass/Fail Scenarios. | Zero automated tests for dialog dismissal during async network flight; lack of screen rotation stress tests. | Added lifecycle-aware `isSafe()` checks before all dialog mutations; integrated automated watchdog timers with 15s timeout capsules. |
| **6** | **Deployment & Release** | Twin Module Parity (`app` ⟷ `jButterFly`), Release Certification (`EMR-14`). | Inconsistent theme styles between debug and release builds; missing package queries for GMS Maps broker in manifest. | Enforced 100% SHA-256 byte parity across modules; added `<queries>` tags in `AndroidManifest.xml`. |
| **7** | **Maintenance & Telemetry** | Real-time Health Probes, Outbox Pattern, Error Telemetry, Closed-Loop Feedback (`EMR-15`). | Silent failure on TCP half-open network drops; `AngelLoader` hung indefinitely during peer handshakes. | Integrated `ERR_TIMEOUT_PEER_OFFLINE`, `ERR_CLOUD_STALL` reason codes and automatic enqueue to encrypted `offline_sync_events`. |

---

## 3. 🌲 Complete Coordinate Tree (ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB) Structured Plan

```
ROOT: APPLICATION MASTER PLAN
│
├── 💼 [BR]₁: Dual-Tab Roster Navigation & Active Categorization
│    ├── 🖱️ [EL]₁․₁: Family Tab Button & Badge Affordance
│    │    ├── 🖥️ [FE]₁․₁․₁: Tab Switcher & Dynamic Counter Badge
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁․₁․₁․₁: Tapping `tabFamily` sets `activeTab = TAB_FAMILY`, updates tab styling with gradient highlight, and renders family tree nodes.
│    │    │    │    ├── FR₁․₁․₁․₂: Counter badge must reflect count of non-deleted family members (`role != FRIEND`).
│    │    │    │    └── FR₁․₁․₁․₃: If zero members exist, must immediately render `buildEmptyRosterView(TAB_FAMILY)`.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Tapping tab toggles view in < 50ms and updates badge count to exact matching database records.
│    │    │    │    └── Fail: Database returns null cursor; app must render empty view without NullPointerException.
│    │    │    └── ⚙️ [BE]₁․₁․₁․₁: Family Roster Filter & Query Sentinel (`FamilyFriendsViewModel.kt`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₁․₁․₁․₁․₁: Filter cached roster by `node.isFamily() == true` or `role IN ('GUARDIAN', 'SPOUSE', 'CHILD', 'ELDER_CARE')`.
│    │    │         │    ├── BFR₁․₁․₁․₁․₂: Enforce Ward Priority Red-Line: Child node (`4379A761`) is pinned to Position 0.
│    │    │         │    └── BFR₁․₁․₁․₁․₃: Debounce live data changes with 150ms window.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Roster stream returns filtered list within 80ms; child node occupies index 0.
│    │    │         │    └── Fail: Stranger node detected; filtered out by `getConnectedDeviceIds` security gate.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁․₁․₁․₁․₁: `group_members` (Local SQLite) & `/circle_members/{circleId}` (Firebase RTDB)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁․₁․₁․₁․₁․₂: `device_vitals` & `user_profiles` (Avatar, Battery %, Last Seen)
│    │    │         │         └── 🗄️ [TransactionnDB]₁․₁․₁․₁․₁․₁․₂: `telemetry_events` & `change_log` (Timestamped Roster Mutation Records)
│    ├── 🖱️ [EL]₁․₂: Friends Tab Button & Badge Affordance
│    │    ├── 🖥️ [FE]₁․₂․₁: Friends Tab Switcher & Dynamic Counter Badge
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁․₂․₁․₁: Tapping `tabFriends` sets `activeTab = TAB_FRIENDS`, switches view container, and renders friend cards.
│    │    │    │    └── FR₁․₂․₁․₂: Display friends counter badge reflecting active friend relationships.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Seamless tab transition with zero redraw artifacts; badge matches friends count.
│    │    │    │    └── Fail: Tab selected while empty; triggers friends onboarding card with invite button.
│    │    │    └── ⚙️ [BE]₁․₂․₁․₁: Friends Query & Privacy Quarantine Filter
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₁․₂․₁․₁․₁: Query nodes where `circle_type == 'FRIENDS'` or `role IN ('BEST_FRIEND', 'CLOSE_FRIEND', 'PEER')`.
│    │    │         │    └── BFR₁․₂․₁․₁․₂: Apply friendship privacy masking (GPS jitter ~800m if configured).
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁․₂․₁․₁․₁: `group_members.circle_type` & `/circles/{circleId}/friends`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁․₂․₁․₁․₁․₂: `device_policies.privacy_tier` Record
│    │    │         │         └── 🗄️ [TransactionnDB]₁․₂․₁․₁․₁․₁․₂: `p2p_mesh_packets` (Presence Beacon Log)
│
├── 💼 [BR]₂: Contextual Search, Filtering & Roster Sorting Engine
│    ├── 🖱️ [EL]₂․₁: Live Search Bar Input & Clear Affordance
│    │    ├── 🖥️ [FE]₂․₁․₁: Search Input Field & Real-Time Debounced Watcher
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₂․₁․₁․₁: Filter roster cards in real time against member Name, Callsign, Role Title, or 8-character Agent ID.
│    │    │    │    ├── FR₂․₁․₁․₂: Case-insensitive regex matching.
│    │    │    │    └── FR₂․₁․₁․₃: Tapping `btnClearSearch` resets query, clears focus, and restores full roster.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Entering "Riddhi" filters list to 1 child node instantly (<30ms).
│    │    │    │    └── Fail: Non-matching string entered; renders "No matching nodes found" message.
│    │    │    └── ⚙️ [BE]₂․₁․₁․₁: In-Memory Search Engine & Trie Index
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₂․₁․₁․₁․₁: Execute filter on background thread when roster size > 50 nodes.
│    │    │         │    └── BFR₂․₁․₁․₁․₂: Cache search tokens to prevent unnecessary garbage collection.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₂․₁․₁․₁․₁: `user_identities.display_name` & `devices.callsign`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₂․₁․₁․₁․₁․₂: `reverse_geocode_cache` (Address / City matching)
│    │    │         │         └── 🗄️ [TransactionnDB]₂․₁․₁․₁․₁․₁․₂: `sys_log` (Search Performance Audit Records)
│    ├── 🖱️ [EL]₂․₂: Sort Options Modal Dialog Trigger
│    │    ├── 🖥️ [FE]₂․₂․₁: Sort Icon Button & `showSortOptionsDialog()` Modal
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₂․₂․₁․₁: Tapping sort icon opens `UiArchitect.showRichOptionsDialog` with 4 options: Default Order, Online First, Low Battery (<20%) First, Alphabetical (A-Z).
│    │    │    │    ├── FR₂․₂․₁․₂: Active sort mode persisted in `activeSortMode` and retained across re-renders.
│    │    │    │    └── FR₂․₂․₁․₃: Dismissing dialog without selection retains previous sort order.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting "Low Battery First" reorders nodes with battery <20% to top (immediately below child anchor).
│    │    │    │    └── Fail: Activity destroyed while dialog open; no window leak occurs (`isSafe()` check).
│    │    │    └── ⚙️ [BE]₂․₂․₁․₁: Multi-Criteria Sorting Comparator Engine
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₂․₂․₁․₁․₁: Comparator Invariant: Ward child node always takes precedence (Rank -1000).
│    │    │         │    ├── BFR₂․₂․₁․₁․₂: Battery Comparator: `vitals.battery_pct ASC`, tie-break by online status.
│    │    │         │    └── BFR₂․₂․₁․₁․₃: Online Comparator: `vitals.is_online DESC`, tie-break by last ping time.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₂․₂․₁․₁․₁: `system_registry.active_sort_mode`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₂․₂․₁․₁․₁․₂: `device_vitals.battery_pct` & `device_vitals.is_online`
│    │    │         │         └── 🗄️ [TransactionnDB]₂․₂․₁․₁․₁․₁․₂: `change_log.sort_preference_update`
│
├── 💼 [BR]₃: Host Identity & Root Guardian Master Anchor Governance
│    ├── 🖱️ [EL]₃․₁: Root Guardian Profile Card Affordance
│    │    ├── 🖥️ [FE]₃․₁․₁: Master Guardian Card (`buildRootGuardianAnchor`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₃․₁․₁․₁: Render host avatar, name, current agent ID, active circle ID, and pulsing green "ONLINE NOW" badge.
│    │    │    │    ├── FR₃․₁․₁․₂: Tapping card routes to `ProfileActivity.class` with standard slide transition.
│    │    │    │    └── FR₃․₁․₁․₃: Golden crown indicator (`👑 YOU (MASTER GUARDIAN)`) displayed exclusively for primary host.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Host metadata renders accurately from `RegistryManager`; tap opens Profile screen in <100ms.
│    │    │    │    └── Fail: Host profile incomplete; falls back to default avatar and device serial ID without crash.
│    │    │    └── ⚙️ [BE]₃․₁․₁․₁: Host Identity Resolver & Token Manager
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₃․₁․₁․₁․₁: Resolve Agent ID via `DeviceIdentityHelper.getOrGenerateAgentId(context)`.
│    │    │         │    ├── BFR₃․₁․₁․₁․₂: Validate circle ownership in SQLite `groups` table (`owner_id == selfAgentId`).
│    │    │         │    └── BFR₃․₁․₁․₁․₃: Maintain active heartbeat in Firebase RTDB `/devices/{agentId}/vitals`.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₃․₁․₁․₁․₁: `user_identities` (Host Record) & `/users/{authUid}`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₃․₁․₁․₁․₁․₂: `user_profiles` (Host Theme, Avatar URL, Custom Ringtone)
│    │    │         │         └── 🗄️ [TransactionnDB]₃․₁․₁․₁․₁․₁․₂: `audit_log.host_session_heartbeat`
│
├── 💼 [BR]₄: Privacy Tier Visibility Control Subsystem
│    ├── 🖱️ [EL]₄․₁: Privacy Mode Header Button (`btnPrivacy`)
│    │    ├── 🖥️ [FE]₄․₁․₁: Privacy Dialog Selector (`showPrivacyTierDialog()`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₄․₁․₁․₁: Header `btnPrivacy` opens single-choice modal with 3 tiers: Precise (100% Exact), Fuzzy (~800m Jitter), Ghost / Frozen (Pause Broadcast).
│    │    │    │    ├── FR₄․₁․₁․₂: Pre-select current active tier retrieved from `PrivacyEngine.getPrivacyTier(context)`.
│    │    │    │    └── FR₄․₁․₁․₃: Selecting tier immediately commits change, updates button icon, and shows confirmation toast.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting Fuzzy mode triggers 800m Gaussian jitter on outgoing GPS telemetry.
│    │    │    │    └── Fail: Selecting Ghost mode while Child dependent; guardian policy blocks change (requires Master PIN).
│    │    │    └── ⚙️ [BE]₄․₁․₁․₁: Privacy Engine & Telemetry Obfuscator (`PrivacyEngine.java`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₄․₁․₁․₁․₁: `PRECISE`: Stream raw GPS lat/lng to RTDB with 6 decimal places.
│    │    │         │    ├── BFR₄․₁․₁․₁․₂: `FUZZY`: Apply deterministic Box-Muller jitter ($\pm 800m$) before serialization.
│    │    │         │    └── BFR₄․₁․₁․₁․₃: `FROZEN`: Cease RTDB location writes; maintain keep-alive battery pulse only.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₄․₁․₁․₁․₁: `device_policies.privacy_tier` & `/devices/{agentId}/policy`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₄․₁․₁․₁․₁․₂: `security_master_keys.parental_lock_enabled`
│    │    │         │         └── 🗄️ [TransactionnDB]₄․₁․₁․₁․₁․₁․₂: `change_log.privacy_tier_transition`
│
├── 💼 [BR]₅: Circle Onboarding, Invite Codes & Gateway Attachment
│    ├── 🖱️ [EL]₅․₁: Add Member Header Button (`btnAdd`)
│    │    ├── 🖥️ [FE]₅․₁․₁: Add Member Options Modal (`showAddMemberOptionsDialog()`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₅․₁․₁․₁: Header `btnAdd` opens `UiArchitect.showRichOptionsDialog` with 3 pathways: Pair via Gateway, Generate 6-Character Circle Code, Scan QR Code.
│    │    │    │    └── FR₅․₁․₁․₂: Selecting Circle Code triggers `generateAndShowCircleCodeDialog()`.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: User selects "Generate Code"; starts generation animation and displays code dialog.
│    │    │    │    └── Fail: Offline; displays validation alert: "Network required to generate invite code".
│    │    │    └── ⚙️ [BE]₅․₁․₁․₁: Onboarding Intent Router & Gateway Dispatcher
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₅․₁․₁․₁․₁: Route to `NetworkGatewayActivity.class` with extra `REQUESTED_TAB`.
│    │    │         │    └── BFR₅․₁․₁․₁․₂: Audit onboarding trigger in SQLite `sys_log`.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₅․₁․₁․₁․₁: `invitations` (Local SQLite)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₅․₁․₁․₁․₁․₂: `groups.invitation_policy`
│    │    │         │         └── 🗄️ [TransactionnDB]₅․₁․₁․₁․₁․₁․₂: `sys_log.onboarding_action`
│    ├── 🖱️ [EL]₅․₂: 6-Character Circle Invite Code Modal
│    │    ├── 🖥️ [FE]₅․₂․₁: Circle Code Dialog & Intent Share Trigger (`generateAndShowCircleCodeDialog()`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₅․₂․₁․₁: Display 6-character alphanumeric code in prominent monospace font.
│    │    │    │    ├── FR₅․₂․₁․₂: "COPY CODE" copies string to Android `ClipboardManager` and displays feedback toast.
│    │    │    │    └── FR₅․₂․₁․₃: "SHARE" button opens Android system share sheet (`Intent.ACTION_SEND`).
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Code generated in <400ms; copying places exact 6 chars in clipboard.
│    │    │    │    └── Fail: Cloud error; dismisses loader and displays actionable retry dialog.
│    │    │    └── ⚙️ [BE]₅․₂․₁․₁: Secure Invite Code Generator (`PairingRepository.createCircleInviteCode`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₅․₂․₁․₁․₁: Generate CSPRNG 6-character uppercase string excluding ambiguous chars (`0, O, 1, I`).
│    │    │         │    ├── BFR₅․₂․₁․₁․₂: Set TTL to exactly 48 Hours (`expiresAt = now + 172800000L`).
│    │    │         │    └── BFR₅․₂․₁․₁․₃: Push to Firebase RTDB `/circle_invites/{code}` with circle metadata.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₅․₂․₁․₁․₁: `/circle_invites/{code}` (RTDB SSOT) & `invitations` (SQLite)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₅․₂․₁․₁․₁․₂: `invitations.ttl_minutes` & `invitations.creator_agent_id`
│    │    │         │         └── 🗄️ [TransactionnDB]₅․₂․₁․₁․₁․₁․₂: `change_log.invite_code_generated`
│
├── 💼 [BR]₆: Relational Roster Cards & Real-Time Telemetry Mesh
│    ├── 🖱️ [EL]₆․₁: Interactive Member Card Affordance
│    │    ├── 🖥️ [FE]₆․₁․₁: Member Card & Dynamic Status Indicators (`createTreeNodeCard`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₆․₁․₁․₁: Render member avatar, display name, relation badge (Spouse, Child, Friend), and device model.
│    │    │    │    ├── FR₆․₁․₁․₂: Dynamic RAG Status Dot: Green (online <15m), Amber (15m-6h), Red (>6h / Offline / SOS).
│    │    │    │    ├── FR₆․₁․₁․₃: Battery Gauge: Displays percentage + dynamic icon (Charging, Normal, Critical <20%).
│    │    │    │    └── FR₆․₁․₁․₄: Single tap on card opens Contextual Quick Actions Dialog (`showNodeQuickActionsDialog`).
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Tapping member card highlights card and opens Quick Actions sheet in <60ms.
│    │    │    │    └── Fail: Device telemetry stale (>24h); shows "Last seen 1d ago" with grey outline.
│    │    │    └── ⚙️ [BE]₆․₁․₁․₁: Presence Sentinel & Telemetry Aggregator (`FamilyFriendsViewModel.kt`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₆․₁․₁․₁․₁: Listen to Firebase RTDB `/devices/{targetUid}/telemetry` & `/vitals`.
│    │    │         │    ├── BFR₆․₁․₁․₁․₂: Cache telemetry locally in SQLite `device_vitals` table.
│    │    │         │    └── BFR₆․₁․₁․₁․₃: Calculate online status: `System.currentTimeMillis() - lastPing < 900000L`.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₆․₁․₁․₁․₁: `device_pairing` & `/devices/{targetUid}/vitals`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₆․₁․₁․₁․₁․₂: `device_vitals` (battery, is_online, last_seen_ts, charging)
│    │    │         │         └── 🗄️ [TransactionnDB]₆․₁․₁․₁․₁․₁․₂: `location_events` (Latest GPS coordinates & reverse geocode)
│
├── 💼 [BR]₇: Contextual Node Quick Actions & Tactical Command Dispatch
│    ├── 🖱️ [EL]₇․₁: Member Quick Action Sheet Trigger (Card Tap or `moreBtn`)
│    │    ├── 🖥️ [FE]₇․₁․₁: Grouped Options Action Sheet (`showNodeQuickActionsDialog`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₇․₁․₁․₁: Displays 3 clustered groups via `UiArchitect.showGroupedOptionsDialog`: Navigation, Safety, Manage.
│    │    │    │    ├── FR₇․₁․₁․₂: Navigation Cluster: "Track Live" (launches `MapActivity`), "History" (launches `HistoryActivity`).
│    │    │    │    ├── FR₇․₁․₁․₃: Safety Cluster: "Ring Device" (executes 30s siren), "Safe Zone" (launches `GeofenceActivity`).
│    │    │    │    ├── FR₇․₁․₁․₄: Manage Cluster: "Member Details" (`PersonDetailsActivity`), "Rename Device", "Change Role", "Unlink Peer", "Unlink Device".
│    │    │    │    └── FR₇․₁․₁․₅: Prevents dismissing with uncommitted changes.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting "Track Live" transitions immediately to Map centered on node with GPS tracking active.
│    │    │    │    └── Fail: Offline node selected for Siren; shows warning banner: "Command will be delivered when node reconnects".
│    │    │    └── ⚙️ [BE]₇․₁․₁․₁: Tactical Action Dispatcher (`TacticalActionDispatcher.java`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₇․₁․₁․₁․₁: Enforce ACL: Friends cannot trigger Remote Siren or change device roles.
│    │    │         │    ├── BFR₇․₁․₁․₁․₂: Dispatch remote siren payload via FCM High Priority Message + RTDB `/commands/{targetUid}`.
│    │    │         │    └── BFR₇․₁․₁․₁․₃: Audit tactical command execution in SQLite `siren_execution_audit`.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₇․₁․₁․₁․₁: `device_policies.allow_remote_siren` & `/commands/{targetUid}`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₇․₁․₁․₁․₁․₂: `safe_zones` & `safe_zone_user_map`
│    │    │         │         └── 🗄️ [TransactionnDB]₇․₁․₁․₁․₁․₁․₂: `siren_execution_audit` & `sys_log`
│    ├── 🖱️ [EL]₇․₂: Rename Device Input Modal (`showRenameNodeDialog`)
│    │    ├── 🖥️ [FE]₇․₂․₁: Custom Callsign Input Prompt Dialog
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₇․₂․₁․₁: Opens `UiArchitect.showInputPromptDialog` pre-filled with current name.
│    │    │    │    ├── FR₇․₂․₁․₂: Disallows empty or whitespace-only strings (shows validation error).
│    │    │    │    └── FR₇․₂․₁․₃: Maximum character limit: 32 characters.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Entering "Riddhi School Phone" updates card header immediately and commits to SQLite.
│    │    │    │    └── Fail: Empty string submitted; triggers red error micro-badge: "Device name cannot be empty".
│    │    │    └── ⚙️ [BE]₇․₂․₁․₁: Custom Callsign Updater (`DeviceRepository.updateCustomCallsign`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₇․₂․₁․₁․₁: Update `custom_callsign` in SQLite `device_pairing` table.
│    │    │         │    ├── BFR₇․₂․₁․₁․₂: Sync updated name to Firebase RTDB `/devices/{targetUid}/callsign`.
│    │    │         │    └── BFR₇․₂․₁․₁․₃: Invalidate cached roster identities.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₇․₂․₁․₁․₁: `device_pairing.custom_callsign` & `/devices/{targetUid}/callsign`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₇․₂․₁․₁․₁․₂: `user_profiles.display_name_override`
│    │    │         │         └── 🗄️ [TransactionnDB]₇․₂․₁․₁․₁․₁․₂: `change_log.callsign_updated`
│    ├── 🖱️ [EL]₇․₃: Role Change Selection Modal (`showRoleChangeDialog`)
│    │    ├── 🖥️ [FE]₇․₃․₁: Role Catalog Options Dialog
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₇․₃․₁․₁: Pulls roles from SSOT `DeviceRoleCatalog.INSTANCE` (Guardian, Spouse, Child, Elder Care, Friend).
│    │    │    │    ├── FR₇․₃․₁․₂: Changing role to "Child" automatically triggers `promptAddOtherParentDialog()`.
│    │    │    │    └── FR₇․₃․₁․₃: Changing to Guardian promotes node with administration rights.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting "Spouse" updates badge icon to 💍 and commits relationship.
│    │    │    │    └── Fail: Non-guardian attempts to promote themselves; blocked by role authorization gate.
│    │    │    └── ⚙️ [BE]₇․₃․₁․₁: Role State Machine & Permission Calculator (`GroupRepository.kt`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₇․₃․₁․₁․₁: Update `role` column in SQLite `group_members` table.
│    │    │         │    ├── BFR₇․₃․₁․₁․₂: Recompute permission bitmask based on new role catalog defaults.
│    │    │         │    └── BFR₇․₃․₁․₁․₃: Broadcast role change event across mesh circle.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₇․₃․₁․₁․₁: `group_members.role` & `/circle_members/{circleId}/{uid}/role`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₇․₃․₁․₁․₁․₂: `group_members.permissions_mask`
│    │    │         │         └── 🗄️ [TransactionnDB]₇․₃․₁․₁․₁․₁․₂: `change_log.role_mutation_audit`
│
├── 💼 [BR]₈: Unified Device Sharing Wizard & Multi-Node Relational Handshake
│    ├── 🖱️ [EL]₈․₁: Step 1: Candidate Fleet Selection Modal (`showConnectBToCDialogForNode`)
│    │    ├── 🖥️ [FE]₈․₁․₁: Candidate Peer Picker & Multi-Mode Action Sheet
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₁․₁․₁: Displays list of fleet devices with `[LINKED]` indicator if already paired with Node B.
│    │    │    │    ├── FR₈․₁․₁․₂: Tap on unlinked peer advances to Step 2 (`showRelationshipChoiceDialogForNode`).
│    │    │    │    ├── FR₈․₁․₁․₃: Tap on linked peer opens Management Options: Re-sync Role vs Remove Pairing.
│    │    │    │    ├── FR₈․₁․₁․₄: Secondary actions: "Multi-Device Fleet Selection", "Link Co-Guardian", "Generate 1-Code Attachment", "Manual Agent ID Entry".
│    │    │    │    └── FR₈․₁․₁․₅: Manual entry rejects self-ID, duplicate IDs, and identical source/target IDs.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting candidate Device C advances smoothly to Step 2 in <50ms.
│    │    │    │    └── Fail: Entering Device B's own ID manually; displays slide banner: "Target Device ID cannot be identical to Source Device".
│    │    │    └── ⚙️ [BE]₈․₁․₁․₁: Fleet Candidate Resolver (`DeviceRepository.resolveFleetCandidates`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₈․₁․₁․₁․₁: Execute query off the main thread via background worker.
│    │    │         │    ├── BFR₈․₁․₁․₁․₂: Filter out current Device B ID to prevent self-loop pairings.
│    │    │         │    └── BFR₈․₁․₁․₁․₃: Query existing pairings from SQLite `device_sharing` table.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₁․₁․₁․₁: `devices` & `device_pairing` (Candidate Pool)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₁․₁․₁․₁․₂: `device_sharing.is_active`
│    │    │         │         └── 🗄️ [TransactionnDB]₈․₁․₁․₁․₁․₁․₂: `device_sharing_transactions` (Sharing Session Init)
│    ├── 🖱️ [EL]₈․₂: Step 2: Relationship & Reciprocal Role Selector (`showRelationshipChoiceDialogForNode`)
│    │    ├── 🖥️ [FE]₈․₂․₁: Category & Reciprocal Role Modal
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₂․₁․₁: Select Category: "👨‍👩‍👧 Family Relationship" vs "🤝 Friends Relationship".
│    │    │    │    ├── FR₈․₂․₁․₂: Family Role Selection maps reciprocal roles: `CO_PARENT` (Role B: Guardian, Role C: Child), `DEPENDENT_CHILD` (Role B: Child, Role C: Guardian), `SPOUSE` (Role B: Spouse, Role C: Spouse).
│    │    │    │    ├── FR₈․₂․₁․₃: "BACK" button returns to Step 1 without resetting selections.
│    │    │    │    └── FR₈․₂․₁․₄: Advancing transitions to Step 3 (`showSharingPermissionsWizardForNode`).
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting "Co-Parent" correctly assigns reciprocal Guardian/Child roles and opens Step 3.
│    │    │    │    └── Fail: User taps Back; returns to Step 1 preserving previous target node.
│    │    │    └── ⚙️ [BE]₈․₂․₁․₁: Reciprocal Role Mapping Engine (`DeviceRoleCatalog.kt`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₈․₂․₁․₁․₁: Enforce mutual role symmetry for Family, asymmetry for Guardian/Ward.
│    │    │         │    └── BFR₈․₂․₁․₁․₂: Validate role permissions against circle subscription plan.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₂․₁․₁․₁: `group_members.role` (SSOT)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₂․₁․₁․₁․₂: `device_policy.role_acl_definition`
│    │    │         │         └── 🗄️ [TransactionnDB]₈․₂․₁․₁․₁․₁․₂: `change_log.relationship_mapping_created`
│    ├── 🖱️ [EL]₈․₃: Step 3: Granular Permission Checklist Modal (`showSharingPermissionsWizardForNode`)
│    │    ├── 🖥️ [FE]₈․₃․₁: Multi-Choice Permission Bitmask Wizard
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₃․₁․₁: Multi-choice checklist with 5 independent permission toggles:
│    │    │    │    │    - Bit 0 (`0x01`): Live Location Stream
│    │    │    │    │    - Bit 1 (`0x02`): Location History & Timeline
│    │    │    │    │    - Bit 2 (`0x04`): Battery & Sensor Vitals
│    │    │    │    │    - Bit 3 (`0x08`): Remote Siren & Acoustic Ring
│    │    │    │    │    - Bit 4 (`0x10`): Safe Zone Alerts
│    │    │    │    ├── FR₈․₃․₁․₂: **DENY-BY-DEFAULT CONSTITUTIONAL RULE**: All checkboxes initialize to `false` (Unchecked).
│    │    │    │    ├── FR₈․₃․₁․₃: "CONNECT NOW" button requires at least 1 permission selected or explicit confirmation for Zero-Data Pairing.
│    │    │    │    └── FR₈․₃․₁․₄: Tapping "CONNECT NOW" launches `AngelLoader` handshake (`executeDirectBToCConnectionForNode`).
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: User selects Location and Battery; computes bitmask `0x05` and starts AngelLoader.
│    │    │    │    └── Fail: Handshake times out (>15s); stops butterfly flapping and shows timeout retry dialog.
│    │    │    └── ⚙️ [BE]₈․₃․₁․₁: Closed-Loop Angel Butterfly Handshake Sentinel (`PairingRepository.kt`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₈․₃․₁․₁․₁: Atomically write pairing records to SQLite `device_sharing` table.
│    │    │         │    ├── BFR₈․₃․₁․₁․₂: Push bilateral handshake payload to RTDB `/mesh_pairings/{circleId}/{devBUid}_{devCUid}`.
│    │    │         │    ├── BFR₈․₃․₁․₁․₃: Enforce 15-second watchdog timer: if peer ACK not received, trigger `onSyncTimeout()`.
│    │    │         │    └── BFR₈․₃․₁․₁․₄: On timeout, enqueue request to `pending_sync_queue` for opportunistic background synchronization.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₃․₁․₁․₁: `device_sharing` (Local SQLite) & `/mesh_pairings` (Cloud RTDB)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₃․₁․₁․₁․₂: `device_sharing.permissions_mask` & `device_sharing.role_b_to_c`
│    │    │         │         └── 🗄️ [TransactionnDB]₈․₃․₁․₁․₁․₁․₂: `device_sharing_transactions` & `pending_sync_queue`
│    ├── 🖱️ [EL]₈․₄: Multi-Device Batch Connector Modal (`showConnectDeviceDialogForNode`)
│    │    ├── 🖥️ [FE]₈․₄․₁: Compound Checkbox Device Selector (`UiArchitect.showCompoundDeviceRoleDialog`)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₄․₁․₁: Multi-select checkbox list of candidate fleet devices with universal "Select All" toggle.
│    │    │    │    ├── FR₈․₄․₁․₂: Batch connects selected devices to Node B in a single atomic transaction.
│    │    │    │    └── FR₈․₄․₁․₃: Shows progress bar (`AngelLoader.setStatus("Connecting X of Y devices...")`).
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting 5 devices connects all 5 and displays "Batch Synchronization Successful".
│    │    │    │    └── Fail: Network interruption on device 3; rolls back transaction and displays error dialog.
│    │    │    └── ⚙️ [BE]₈․₄․₁․₁: Batch Mesh Pairing Engine (`executeBatchDeviceConnectionForNode`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₈․₄․₁․₁․₁: Execute SQLite bulk insert in `beginTransaction()` / `setTransactionSuccessful()`.
│    │    │         │    ├── BFR₈․₄․₁․₁․₂: Dispatch atomic multi-path update to Firebase RTDB.
│    │    │         │    └── BFR₈․₄․₁․₁․₃: Trigger full roster invalidation and UI re-render upon completion.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₄․₁․₁․₁: `device_sharing` (Batch Insertion)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₄․₁․₁․₁․₂: `group_members.batch_sync_version`
│    │    │         │         └── 🗄️ [TransactionnDB]₈․₄․₁․₁․₁․₁․₂: `device_sharing_transactions` (Batch Execution Log)
│    ├── 🖱️ [EL]₈․₅: 1-Code Multi-Device Attachment Modal (`generateMultiDevicePairingCodeForNode`)
│    │    ├── 🖥️ [FE]₈․₅․₁: Multi-Device PIN Dialog & Clipboard Integration
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₅․₁․₁: Generates 6-digit numeric PIN allowing up to 5 devices to attach simultaneously to Node B.
│    │    │    │    ├── FR₈․₅․₁․₂: PIN validity window: exactly 30 minutes.
│    │    │    │    └── FR₈․₅․₁․₃: One-tap copy to clipboard with toast confirmation.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Code displayed with countdown timer; copies to clipboard successfully.
│    │    │    │    └── Fail: Network generation fails; displays actionable retry dialog.
│    │    │    └── ⚙️ [BE]₈․₅․₁․₁: Multi-Device Session Sentinel (`PairingRepository.startMultiDevicePairingSession`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₈․₅․₁․₁․₁: Store pairing session in RTDB `/pairing_sessions/{code}` with `maxDevices = 5`.
│    │    │         │    └── BFR₈․₅․₁․₁․₂: Decrement remaining slots atomically on each attached peer.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₅․₁․₁․₁: `/pairing_sessions/{code}` (RTDB SSOT)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₅․₁․₁․₁․₂: `invitations.max_attachments` & `invitations.consumed_count`
│    │    │         │         └── 🗄️ [TransactionnDB]₈․₅․₁․₁․₁․₁․₂: `pairing_audit_log.multi_session_created`
│
├── 💼 [BR]₉: Co-Parent Linking & Multi-Guardian Authorization Subsystem
│    ├── 🖱️ [EL]₉․₁: Co-Parent Link Prompt Modal (`promptAddOtherParentDialog`)
│    │    ├── 🖥️ [FE]₉․₁․₁: Link Co-Parent Decision Dialog
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₉․₁․₁․₁: Automatically triggered when any member's role is set to `CHILD` or `DEPENDENT_CHILD`.
│    │    │    │    ├── FR₉․₁․₁․₂: "Link Co-Parent" button launches `showLinkCoParentDialog(childNode)`.
│    │    │    │    └── FR₉․₁․₁․₃: "Later" button dismisses prompt without interrupting child registration.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting "Link Co-Parent" transitions directly to Co-Parent candidate picker.
│    │    │    │    └── Fail: Dismissing allows normal flow without uncommitted database states.
│    │    │    └── ⚙️ [BE]₉․₁․₁․₁: Multi-Guardian Policy Evaluator
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₉․₁․₁․₁․₁: Check if Child node already has 2 registered guardians in SQLite.
│    │    │         │    └── BFR₉․₁․₁․₁․₂: Limit maximum guardians per child to 4 (Father, Mother, 2 Secondary).
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₉․₁․₁․₁․₁: `group_members.role` & `group_members.allow_dependents`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₉․₁․₁․₁․₁․₂: `device_policy.max_guardians_allowed`
│    │    │         │         └── 🗄️ [TransactionnDB]₉․₁․₁․₁․₁․₁․₂: `change_log.co_parent_prompt_event`
│    ├── 🖱️ [EL]₉․₂: Co-Parent Candidate Picker & Code Generator Modal (`showLinkCoParentDialog`)
│    │    ├── 🖥️ [FE]₉․₂․₁: Co-Parent Candidate Selection Sheet
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₉․₂․₁․₁: Lists existing adult members in the circle eligible for Co-Parent status.
│    │    │    │    ├── FR₉․₂․₁․₂: Includes option to "Generate Co-Parent Invite Code" for an external parent.
│    │    │    │    └── FR₉․₂․₁․₃: Includes option to "Enter Co-Parent Agent ID Manually".
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting an existing spouse links them as secondary guardian to child.
│    │    │    │    └── Fail: Attempting to select the child themselves as Co-Parent; blocked by validation rule.
│    │    │    └── ⚙️ [BE]₉․₂․₁․₁: Co-Parent Linkage Engine (`executeCoParentLink`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₉․₂․₁․₁․₁: Link Co-Parent in SQLite `group_members` with `role = 'CO_PARENT'` or `'GUARDIAN'`.
│    │    │         │    ├── BFR₉․₂․₁․₁․₂: Grant bidirectional child tracking permissions without granting control over other parents.
│    │    │         │    └── BFR₉․₂․₁․₁․₃: Sync multi-guardian relationship to Firebase RTDB.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₉․₂․₁․₁․₁: `group_members` (Co-Parent Assignment)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₉․₂․₁․₁․₁․₂: `device_sharing.is_guardian_link`
│    │    │         │         └── 🗄️ [TransactionnDB]₉․₂․₁․₁․₁․₁․₂: `change_log.co_parent_linked`
│
├── 💼 [BR]₁₀: Destructive Unlinking, Dependency Checklist & Master Override Gate
│    ├── 🖱️ [EL]₁₀․₁: Bilateral Peer Unlink Modal (`showUnlinkPeerDialogForNode`)
│    │    ├── 🖥️ [FE]₁₀․₁․₁: Peer Removal Confirmation Dialog
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₀․₁․₁․₁: Displays list of active peer connections between Node B and other devices.
│    │    │    │    ├── FR₁₀․₁․₁․₂: Shows explicit confirmation dialog warning: "Terminates mutual telemetry sharing between these two devices".
│    │    │    │    └── FR₁₀․₁․₁․₃: Tapping "UNLINK NOW" triggers `PairingRepository.unlinkPeerDevices`.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Unlink executes; shows "Device Unlinked" slide banner and refreshes roster.
│    │    │    │    └── Fail: Error during unlink; displays validation dialog with root cause message.
│    │    │    └── ⚙️ [BE]₁₀․₁․₁․₁: Peer Unlink Sentinel (`PairingRepository.unlinkPeerDevices`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₁₀․₁․₁․₁․₁: Remove bilateral pairing record from SQLite `device_sharing` table.
│    │    │         │    ├── BFR₁₀․₁․₁․₁․₂: Remove pairing node from Firebase RTDB `/mesh_pairings`.
│    │    │         │    └── BFR₁₀․₁․₁․₁․₃: Invalidate cached permissions between Node B and Node C.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₀․₁․₁․₁․₁: `device_sharing` (Deletion / Inactivation)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₀․₁․₁․₁․₁․₂: `device_policy.bilateral_status`
│    │    │         │         └── 🗄️ [TransactionnDB]₁₀․₁․₁․₁․₁․₁․₂: `device_sharing_transactions.unlink_audit`
│    ├── 🖱️ [EL]₁₀․₂: Master Unlink Device & Dependency Gate (`SecurityDialogManager.showUnlinkDeviceDialog`)
│    │    ├── 🖥️ [FE]₁₀․₂․₁: Hierarchical Subset Dependency Checklist Modal
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₀․₂․₁․₁: Inspects if node has subordinate children, active bilateral pairings, safe zones, or butterfly points.
│    │    │    │    ├── FR₁₀․₂․₁․₂: If dependencies exist, renders checklist modal requiring user to review dependencies before unlinking.
│    │    │    │    ├── FR₁₀․₂․₁․₃: Standard Unlink safely unlinks device and selected dependencies.
│    │    │    │    └── FR₁₀․₂․₁․₄: Administrative Master Force Purge requires entering Master Password.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Correct Master Password entered; instantly scrubs device and sub-dependencies.
│    │    │    │    └── Fail: Incorrect password; blocks action and renders "Authorization Denied".
│    │    │    └── ⚙️ [BE]₁₀․₂․₁․₁: Security Gatekeeper & Cascade Purge Engine
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₁₀․₂․₁․₁․₁: Check dependencies via `DeviceRepository.inspectSubsetDependencies(targetUid)`.
│    │    │         │    ├── BFR₁₀․₂․₁․₁․₂: Verify master security passphrase via `RegistryManager.verifyAndUpgradePurgePhrase`.
│    │    │         │    ├── BFR₁₀․₂․₁․₁․₃: Enforce volatile memory scrubbing on character array buffers (`Arrays.fill(pinChars, '0')`).
│    │    │         │    └── BFR₁₀․₂․₁․₁․₄: Cascade delete or reassign orphaned dependencies to Host Guardian.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₀․₂․₁․₁․₁: `group_members`, `devices`, `device_pairing` (Cascade Purge)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₀․₂․₁․₁․₁․₂: `security_master_keys.salted_hash`
│    │    │         │         └── 🗄️ [TransactionnDB]₁₀․₂․₁․₁․₁․₁․₂: `sys_log.security_master_purge_executed`
│
├── 💼 [BR]₁₁: Disaster Recovery, Legacy Roster Reclamation & Cloud Re-sync
│    ├── 🖱️ [EL]₁₁․₁: Sync Header Button (`btnSync`) & Reclamation Button
│    │    ├── 🖥️ [FE]₁₁․₁․₁: Roster Reclamation Modal & Sync Animation
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₁․₁․₁․₁: Tapping `btnSync` triggers spinning sync icon and forces full cloud sync.
│    │    │    │    ├── FR₁₁․₁․₁․₂: If circle is corrupted or empty, renders "🔄 RECLAIM / RESTORE LEGACY GROUP" button at bottom of roster.
│    │    │    │    └── FR₁₁․₁․₁․₃: Reclamation prompts confirmation before overriding local database from cloud backup.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Sync completes in <1.2s; updates roster with latest cloud timestamps.
│    │    │    │    └── Fail: Cloud unreachable; keeps local SQLite SSOT intact and shows offline sync status.
│    │    │    └── ⚙️ [BE]₁₁․₁․₁․₁: Cloud Roster Reconciler (`FamilyFriendsViewModel.forceAggressiveRecovery`)
│    │    │         ├── Logic & Business Rules:
│    │    │         │    ├── BFR₁₁․₁․₁․₁․₁: Query Firebase RTDB `/circle_members/{circleId}` with snapshot listener.
│    │    │         │    ├── BFR₁₁․₁․₁․₁․₂: Execute two-way reconciliation against local SQLite `group_members` using `last_modified_ts`.
│    │    │         │    └── BFR₁₁․₁․₁․₁․₃: Trigger `onMasterDataUpdated()` event to reload active tabs.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₁․₁․₁․₁․₁: `group_members` & `/circle_members` (Reconciliation)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₁․₁․₁․₁․₁․₂: `groups.last_cloud_sync_ts`
│    │    │         │         └── 🗄️ [TransactionnDB]₁₁․₁․₁․₁․₁․₁․₂: `change_log.roster_reconciliation_audit`
│
└── 💼 [BR]₁₂: Context-Sensitive Empty States, Loading Skeletons & Shimmer Fallbacks
     ├── 🖱️ [EL]₁₂․₁: Empty State & Shimmer View Container
     │    ├── 🖥️ [FE]₁₂․₁․₁: Shimmer Skeleton & Empty Onboarding Cards (`buildEmptyRosterView`)
     │    │    ├── Validation & Conditional Rules:
     │    │    │    ├── FR₁₂․₁․₁․₁: Display animated shimmer skeleton cards while initial data is being fetched from SQLite/Firebase.
     │    │    │    ├── FR₁₂․₁․₁․₂: When roster has zero members:
     │    │    │    │    - Family Tab: Display Family empty icon + "No Family Members Added Yet" + "Add Family Member" button.
     │    │    │    │    - Friends Tab: Display Friends empty icon + "No Friends Connected Yet" + "Invite Friend" button.
     │    │    │    └── FR₁₂․₁․₁․₃: Tapping the button on empty state triggers `showAddMemberOptionsDialog()`.
     │    │    ├── Testing Pass/Fail Scenarios:
     │    │    │    ├── Pass: Empty state renders cleanly without layout overflow or missing icons.
     │    │    │    └── Fail: Data arrives; skeleton/empty state disappears immediately and renders populated cards.
     │    │    └── ⚙️ [BE]₁₂․₁․₁․₁: Roster State Sentinel (`FamilyFriendsViewModel.rosterState`)
     │    │         ├── Logic & Business Rules:
     │    │         │    ├── BFR₁₂․₁․₁․₁․₁: Expose state machine LiveData: `LOADING`, `EMPTY`, `POPULATED`, `ERROR`.
     │    │         │    └── BFR₁₂․₁․₁․₁․₂: Transitions to `POPULATED` only after local SQLite read completes.
     │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₂․₁․₁․₁․₁: `group_members.status`
     │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₂․₁․₁․₁․₁․₂: `groups.member_count`
     │    │         │         └── 🗄️ [TransactionnDB]₁₂․₁․₁․₁․₁․₁․₂: `sys_log.view_state_transition`
```

---

## 4. 🔬 Stage-Wise Verification & Testing Matrices

### 4.1 Master Unit & Integration Testing Matrix (FR1..FRn & BFR1..BFRn)

| Coordinate ID | Feature / Component | Positive Test Scenario | Negative / Boundary Test Scenario | Pass Criteria | Failover Recovery |
|:---|:---|:---|:---|:---|:---|
| `[FE]₁․₁․₁` | Family Tab & Counter Badge | Tapping Family tab switches layout and updates count to 3. | Database returns 0 rows. | Count badge displays 0; renders empty family onboarding view. | Shows "Add Family Member" button with click listener. |
| `[FE]₂․₂․₁` | Sort Options Modal | Selecting "Battery <20% First" sorts low battery nodes below child anchor. | Node with null battery vitals in database. | Treats null as 100% battery; does not crash comparator. | Falls back to alphabetical tie-breaking. |
| `[FE]₄․₁․₁` | Privacy Tier Modal | Selecting "Ghost Mode" halts location writes. | Child node attempts to enable Ghost Mode. | Blocked by parental policy lock; requires Master PIN. | Displays authorization challenge dialog. |
| `[FE]₅․₂․₁` | Circle Code Dialog | Generating code produces 6 alphanumeric characters with 48h TTL. | Device is offline. | Displays "Network Required" validation dialog. | Disables generation button until network reconnects. |
| `[FE]₇․₂․₁` | Rename Device Modal | Entering "Dad's Work Phone" commits to SQLite and updates UI. | Submitting empty string or 40 characters. | Rejects input; highlights field with error micro-badge. | Keeps dialog open until valid input entered. |
| `[FE]₈․₃․₁` | Permission Bitmask Modal | Selecting Location (0x01) and Battery (0x04) yields mask 0x05. | User leaves all unchecked (Deny-All). | Permits zero-data pairing; mask committed as 0x00. | Disables data streaming until explicit permissions granted. |
| `[FE]₈․₃․₁․₁` | AngelLoader Watchdog | Recipient ACK received within 3s; butterfly stops flapping. | Recipient offline / no ACK after 15s. | Watchdog stops flapping; shows "Sync Timeout" dialog. | Enqueues request to `pending_sync_queue` for auto-retry. |
| `[FE]₁₀․₂․₁` | Master Unlink & Override | Correct Master Password purges device and dependencies. | Incorrect Master Password entered 3 times. | Blocks override; triggers 5-minute lockout timer. | Logs failed attempt to `security_audit_log`. |

---

## 5. 🛡️ Architectural Sign-Off & Enterprise Compliance

- [x] **Strict Subscript Coordinate Standard (`ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB`) Verified.**
- [x] **Tri-Tier Database Sub-Master Governance (`EMR-24`) Fully Integrated.**
- [x] **Deny-by-Default Consent Model (`EMR-10`) Strictly Enforced (0x00 Baseline Mask).**
- [x] **Window Token Leaks & Activity Recreation Safeguards (`isSafe()`) Certified.**
- [x] **100+ Device MLM Asymmetric Scalability & Zero-Battery Waste Certified.**
- [x] **16 Popups & Modals Fully Documented with Exhaustive FR/BFR Pass/Fail Rules.**
