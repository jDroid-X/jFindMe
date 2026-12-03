# Settings, Permissions & Notifications Hub — Master Requirement Specification
## Coordinate Tree Architecture: ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB
### Enterprise L4/L5 Android OS Settings Hierarchical Standard (Pre-Flight 7-Stage Checked)

> **Codename:** `jDroid-X` | **Lead Operator:** `JEET`  
> **Canonical Module:** `:jButterFly` (`com.jdroidx.jfindme.ui.settings.SettingsActivity`)  
> **Master Coordinate Tree Specification:** [APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt](../requirement/APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt)  
> **Companion Specs:** [ANDROID_OS_SETTINGS_HIERARCHICAL_REDESIGN_PLAN.md](../docs/design/ANDROID_OS_SETTINGS_HIERARCHICAL_REDESIGN_PLAN.md) | [SETTINGS_DUE_DILIGENCE_AND_GAP_ANALYSIS.md](../docs/design/SETTINGS_DUE_DILIGENCE_AND_GAP_ANALYSIS.md)

---

## 1. Pre-Flight 7-Point Declaration (`EMR-02` / `EMR-29`)

```
[Variables]          : activePageStack, categoryId, subHeadingId, prefKey, currentVal, settingsModel, permissionToggleBindings, notifPolicyState, searchQuery, primeTargetId, circleGroupId, childModeActive, masterAllOffState, defaultNotifState
[Constants]          : PREF_REGISTRY="system_registry", ACTION_NOTIFICATION_POLICY_CHANGED, RC_MANDATORY_BATCH=999, RC_SINGLE_GATE=1201, SCROLL_TO_PERMISSIONS="SCROLL_TO_PERMISSIONS", CATEGORY_PERMISSIONS="permissions", CATEGORY_NOTIFICATIONS="notifications"
[Dependencies]       : RegistryManager.kt, SettingsModel.kt, ProfilePermissionsManager.kt, NotificationPolicyController.kt, OEMPowerWhitelistManager.kt, BackgroundJobManager.kt, BackgroundJobsConfigDialog.java, UiArchitect.java, DatabaseHelper.kt, FirebaseComm.kt
[Integration Points] : BottomNavTable.java (NAV_NOTICE -> NotifActivity), MapActivity.java, PrivacyActivity.java, NotifActivity.java, ProfileActivity.java, GeofenceActivity.java, AcousticSirenActivity.java, TrackingService.kt, FCMService.kt
[Purpose]            : Enforce Android OS Settings 4-level hierarchical navigation (Heading -> Sub-Heading -> Feature Detail -> Terminal Edit/HITL Gate), unify Notifications & Permissions under Settings without breaking NotifActivity Sync Queue or PrivacyActivity deep links, and close all 16 SSOT/sync gaps.
[SSOT Reference]     : .agent/enterprise-22-agents/PROGRAM-MAPPING.md | requirement/settings_permissions_hub.txt | requirement/APPLICATION_MASTER_PLAN_COORDINATE_TREE.txt
[Scope Boundary]     : SettingsActivity, NotifActivity, PrivacyActivity, SettingsModel, RegistryManager, NotificationPolicyController, ProfilePermissionsManager, BackgroundJobsConfigDialog.
```

---

## 2. Complete Coordinate Tree Structured Plan `(ROOT ⊃ BR ⊃ EL ⊃ FE ⊃ BE ⊃ DB)`

```text
ROOT: APPLICATION MASTER PLAN (jFindMe Enterprise Location Tracking Ecosystem)
│
├── 💼 [BR]₁: Operator Authentication & Identity Security
│    ├── 🖱️ [EL]₁․₁: Email Entry Affordance
│    │    ├── 🖥️ [FE]₁․₁․₁: Input Field & Floating Label (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁․₁․₁․₁: Email input must match RFC 5322 regex format (`^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$`).
│    │    │    │    ├── FR₁․₁․₁․₂: Whitespace trimmed in real-time; lowercased on blur before form submission.
│    │    │    │    └── FR₁․₁․₁․₃: Submission button remains disabled until valid syntax and non-empty password are confirmed.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Entering `operator@jfindme.com` enables submit CTA within 50ms; field border turns `#2E7D32`.
│    │    │    │    └── Fail: Entering `operator@` or `test@tempmail.com` displays inline crimson micro-badge (`#D32F2F`) and blocks submission.
│    │    │    └── ⚙️ [BE]₁․₁․₁․₁: Email Normalization & Sanitizer API (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁․₁․₁․₁․₁: Unicode NFKC normalization applied to domain and local part.
│    │    │         │    └── BFR₁․₁․₁․₁․₂: Rate-limit auth attempts to max 5 queries per minute per IP/Device ID.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Valid query returns HTTP 200 / token response within 200ms.
│    │    │         │    └── Fail: Sixth attempt within 60s returns HTTP 429 Too Many Requests with retry-after header.
│    │    │         ├── 🗄️ [DB]₁․₁․₁․₁․₁: `users.normalized_email` Column & Unique Index
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁․₁․₁․₁․₁: `users.normalized_email` Column & Unique Index
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁․₁․₁․₁․₁․₂: `change_log.email_query` Record
│    │    │         │    │    └── 🗄️ [Transaction DB]₁․₁․₁․₁․₁․₁․₂: `audit_log.email_query` Record
│    │    │    └── ⚙️ [BE]₁․₁․₁․₂: Disposable Domain Blocklist Filter (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁․₁․₁․₂․₁: Check domain against 3,200+ known disposable email domains in local SQLite cache.
│    │    │         │    └── BFR₁․₁․₁․₂․₂: Reject disposable MX records with error code `ERR_DISPOSABLE_EMAIL_DOMAIN`.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Standard corporate or public domain (`gmail.com`, `outlook.com`) passes domain filter in < 5ms.
│    │    │         │    └── Fail: Disposable domain (`mailinator.com`, `10minutemail.com`) rejected with status 400.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁․₁․₁․₁․₁: `users.normalized_email` Column & Unique Index
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁․₁․₁․₁․₁․₂: `change_log.domain_check` Record
│    │    │         │    │    └── 🗄️ [Transaction DB]₁․₁․₁․₁․₁․₁․₂: `audit_log.domain_blocklist` Record
│    │    └── 🖥️ [FE]₁․₁․₂: Real-Time Error Micro-Badge (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │         ├── Validation & Conditional Rules:
│    │         │    ├── FR₁․₁․₂․₁: Renders instantly beneath the input field upon regex mismatch without layout shifting.
│    │         │    └── FR₁․₁․₂․₂: Automatically hides when valid text format is restored.
│    │         ├── Testing Pass/Fail Scenarios:
│    │         │    ├── Pass: Shows "Invalid email format" in red font size 12sp on bad syntax; vanishes immediately on syntax fix.
│    │         │    └── Fail: Badge remains visible after user corrects email.
│    │         └── ⚙️ [BE]₁․₁․₂․₁: Inline Syntax Validation Endpoint
│    │              ├── 🗄️ [Master DB [<Online/Offline>]]₁․₁․₂․₁․₁: `users.syntax_validation_cache`
│    │              │    └── 🗄️ [Sub Master/Fact DB]₁․₁․₂․₁․₁․₂: `sys_registry.syntax_rules`
│    │              │         └── 🗄️ [Transaction DB]₁․₁․₂․₁․₁․₁․₂: `audit_log.syntax_checks`
│    └── 🖱️ [EL]₁․₂: Password Entry Affordance
│         └── 🖥️ [FE]₁․₂․₁: Password Field & Visibility Toggle (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₁․₂․₁․₁: Eye icon toggles between `InputType.TYPE_TEXT_VARIATION_PASSWORD` and `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD`.
│              │    └── FR₁․₂․₁․₂: Cursor position preserved at string end during visibility toggle.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Tapping eye icon unmasks password characters while keeping cursor at last character.
│              │    └── Fail: Toggle resets cursor to position 0 or clears entered password.
│              └── ⚙️ [BE]₁․₂․₁․₁: Argon2id Hash Verifier (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₁․₂․₁․₁․₁: Salt minimum 128-bit cryptographically secure pseudo-random bytes.
│                   │    └── BFR₁․₂․₁․₁․₂: Argon2id parameters: memory cost 64MB, time cost 3 iterations, parallelism 4 threads.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Correct password matches hash in < 300ms; issues valid session JWT.
│                   │    └── Fail: Incorrect password rejected with constant-time comparison failure; increments fail counter.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₁․₁․₁․₁․₁: `users.password_hash` Column & Salt
│                   │    └── 🗄️ [Sub Master/Fact DB]₁․₁․₁․₁․₁․₂: `change_log.auth_attempt` Record
│                   │    │    └── 🗄️ [Transaction DB]₁․₁․₁․₁․₁․₁․₂: `audit_log.auth_tokens` Record
│
├── 💼 [BR]₂: Session & Silicon Hardware Anchor Governance
│    ├── 🖱️ [EL]₂․₁: Silicon Device ID Binding Affordance
│    │    ├── 🖥️ [FE]₂․₁․₁: Hardware Anchor Identifier Card (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₂․₁․₁․₁: Displays persistent SHA-256 IMEI/Android ID hash in read-only monospace typeface.
│    │    │    │    └── FR₂․₁․₁․₂: Shows verified green shield icon if silicon signature matches stored hardware token.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Silicon anchor `2C811042` rendered with green lock icon on physical Redmi Note 5 Pro.
│    │    │    │    └── Fail: Empty string or generic fallback displayed on cold boot.
│    │    │    └── ⚙️ [BE]₂․₁․₁․₁: DeviceIdentityHelper & Silicon Anchor Extractor (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₂․₁․₁․₁․₁: Extract Android ID via `Settings.Secure.ANDROID_ID`; hash with SHA-256.
│    │    │         │    └── BFR₂․₁․₁․₁․₂: Cache anchor in encrypted SharedPreferences; fall back to hardware serial on emulator.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Generates reproducible 8-character hex hardware token across app reboots.
│    │    │         │    └── Fail: Generates different ID after app process kill.
│    │    │         ├── 🗄️ [DB]₂․₁․₁․₁․₁: `user_identity.hardware_anchor` Column
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₂․₁․₁․₁․₁: `master_roster.device_id` & `/devices/{agentId}/identity`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₂․₁․₁․₁․₁․₂: `device_vitals.hardware_signatures` Record
│    │    │         │         └── 🗄️ [Transaction DB]₂․₁․₁․₁․₁․₁․₂: `audit_log.device_registration` Record
│    └── 🖱️ [EL]₂․₂: Session Heartbeat & Token Renewal Affordance
│         └── 🖥️ [FE]₂․₂․₁: Background Session Monitor & Expiry Alert Dialog (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₂․₂․₁․₁: When JWT session has < 5 minutes remaining, prompt subtle renewal banner without interrupting map tracking.
│              │    └── FR₂․₂․₁․₂: Silent background token refresh triggered if app is active and user is authenticated.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Session renewed seamlessly without UI flicker or logout.
│              │    └── Fail: Session expires abruptly mid-navigation, throwing unhandled 401.
│              └── ⚙️ [BE]₂․₂․₁․₁: SessionRenewalCoordinator & Cryptographic JWT Rotator (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₂․₂․₁․₁․₁: Exchange refresh token for fresh 60-minute access token via mutual TLS.
│                   │    └── BFR₂․₂․₁․₁․₂: Revoke old refresh token on rotation to prevent replay attacks.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Returns new valid token within 150ms over cellular/Wi-Fi.
│                   │    └── Fail: Network dropped; retry with exponential backoff up to 3 times before prompting user.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₂․₂․₁․₁․₁: `system_registry.session_token`
│                   │    └── 🗄️ [Sub Master/Fact DB]₂․₂․₁․₁․₁․₂: `watchdog_log.session_renewals` Record
│                   │         └── 🗄️ [Transaction DB]₂․₂․₁․₁․₁․₁․₂: `audit_log.session_tokens` Record
│
├── 💼 [BR]₃: Device Permissions & 4-Tier Hardware Gate Interceptors (Settings Category 01)
│    ├── 🖱️ [EL]₃․₁: Live Permissions Status Hero & Batch Grant Affordance
│    │    ├── 🖥️ [FE]₃․₁․₁: Live Gate Counter Hero (`7/7 Mandatory Active · 6/8 Optional · 5/7 ACLs`) with `[GRANT MANDATORY]` & `[OS APP SETTINGS]` Buttons (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₃․₁․₁․₁: Hero badge turns Emerald (`#2E7D32`) when 4/4 Mandatory + 4/4 Background gates are active, Amber (`#D97706`) on partial optional/ACL restriction, Crimson (`#D32F2F`) if any mandatory gate is denied.
│    │    │    │    ├── FR₃․₁․₁․₂: `[GRANT MANDATORY]` button only visible when at least one mandatory permission is missing.
│    │    │    │    └── FR₃․₁․₁․₃: Master Profile Toggle ("Default Permissions") switch controls global baseline; toggling any individual switch turns master toggle OFF and sets `PREF_CUSTOM_PROFILE_OVERRIDE=true`.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Granting missing permissions via OS dialog immediately increments `X/4` on `onRequestPermissionsResult()` & updates Level 0 summary.
│    │    │    │    └── Fail: Counter remains stale until activity restart or requires manual swipe refresh.
│    │    │    └── ⚙️ [BE]₃․₁․₁․₁: `ProfilePermissionsManager.requestMandatoryBatch()` & `openAppDetailsSettings()` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₃․₁․₁․₁․₁: Low-Precision-First batch request ladder: request `ACCESS_COARSE_LOCATION` before requesting `ACCESS_FINE_LOCATION` to prevent OS security crash.
│    │    │         │    └── BFR₃․₁․₁․₁․₂: Query Android `PackageManager` + `PowerManager` for real-time hardware status.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Dispatches standard Android runtime permissions dialog batch without SecurityException.
│    │    │         │    └── Fail: Attempting background location request simultaneously with coarse location on Android 11+ causes silent OS drop.
│    │    │         ├── 🗄️ [DB]₃․₁․₁․₁․₁: `system_registry.pref_custom_profile_override`
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₃․₁․₁․₁․₁: Android `PackageManager` + `PowerManager` OS State
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₃․₁․₁․₁․₁․₂: `sys_registry.permission_snapshots`
│    │    │         │         └── 🗄️ [Transaction DB]₃․₁․₁․₁․₁․₁․₂: `sys_log.permission_batch_audit`
│    ├── 🖱️ [EL]₃․₂: 4-Tier Permission Sub-Headings (Mandatory, Background/OEM, Optional, ACLs)
│    │    ├── 🖥️ [FE]₃․₂․₁: 22 Gate Specification Cards with Tier Badge, Live Status Text, & `SwitchCompat` (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₃․₂․₁․₁: Toggling ON missing OS permission triggers runtime prompt (`requestGate`) or OS special Settings intent (`Battery Doze`, `Exact Alarm`, `DND Override`, `Install Unknown Apps`, `15+ OEM Autostart Wizard`).
│    │    │    │    ├── FR₃․₂․₁․₂: Toggling OFF any `isMandatory == true` gate MUST NOT immediately disable; triggers HITL Confirmation Modal (`PAUSE APP GATE` vs `OS SETTINGS` vs `CANCEL`).
│    │    │    │    ├── FR₃․₂․₁․₃: Cancelling HITL modal reverts `SwitchCompat` in-place via `isRefreshingPermissionToggles` guard (zero recursion).
│    │    │    │    └── FR₃․₂․₁․₄: OEM Whitelist dismiss with "LATER" sets `PREF_PROMPTED=true` and 7-day cooldown (`PREF_DISMISSED_EPOCH`), suppressing repeat dialog spam.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Toggling OFF `Precise GPS Location` prompts HITL modal; clicking `CANCEL` reverts switch to ON with zero state write; clicking `PAUSE APP GATE` sets `pref_service_halted = true`.
│    │    │    │    └── Fail: Toggling OFF mandatory gate silently halts tracking without HITL warning, or infinite `OnCheckedChangeListener` loop occurs.
│    │    │    └── ⚙️ [BE]₃․₂․₁․₁: `ProfilePermissionsManager.isEffectiveGateActive()`, `setSoftGateDisabled()`, `setAclGateState()` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₃․₂․₁․₁․₁: Check OS hardware permission first. If granted by OS, verify local soft-disable flag. Return `false` if soft-disabled.
│    │    │         │    └── BFR₃․₂․₁․₁․₂: Persist ACL mutations to `ProfileAclDossier` and broadcast local intent to notify active services.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Soft-disabling GPS halts location polling in `TrackingService` within 100ms while keeping OS permission granted.
│    │    │         │    └── Fail: `TrackingService` continues querying GPS when soft gate is disabled.
│    │    │         ├── 🗄️ [DB]₃․₂․₁․₁․₁: `system_registry.perm_gate_soft_disabled_*` & `pref_service_halted`
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₃․₂․₁․₁․₁: `ProfileAclDossier` (Local Prefs) ⟷ `/devices/{agentId}/profile` (Firebase RTDB)
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₃․₂․₁․₁․₁․₂: `device_vitals.permission_snapshot`
│    │    │         │         └── 🗄️ [Transaction DB]₃․₂․₁․₁․₁․₁․₂: `audit_log.permission_gate_mutations`
│
├── 💼 [BR]₄: System Notifications, Alert Policies & Persistent Haptics (Settings Category 02)
│    ├── 🖱️ [EL]₄․₁: Master Dual-Switch Notification Head (Master Kill-Switch + Default Profile)
│    │    ├── 🖥️ [FE]₄․₁․₁: Stacked Master Switches (`pref_all_notifications_off` & `pref_default_notifications_enabled`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₄․₁․₁․₁: Toggling `All Notification OFF` = ON immediately silences 100% of app notifications and sets `Set Default Notification` = OFF.
│    │    │    │    ├── FR₄․₁․₁․₂: Toggling `Set Default Notification` = ON clears `All Notification OFF`, activating exactly 12 Must-Have Default Notifications and turning OFF 12 Optional channels.
│    │    │    │    └── FR₄․₁․₁․₃: Changing any individual notification switch marks `pref_notif_custom_override = true` and sets `Set Default Notification` = OFF without reverting.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Toggling `All Notification OFF` = ON turns off all active alerts; background alerts produce 0 sound, banner, or vibration.
│    │    │    │    └── Fail: Sound or toast plays after `All Notification OFF` is enabled.
│    │    │    └── ⚙️ [BE]₄․₁․₁․₁: `NotificationPolicyController.isMasterAllOff()` + `applyDefaultNotifications()` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₄․₁․₁․₁․₁: Master kill-switch check must be $O(1)$ memory lookup before channel post.
│    │    │         │    └── BFR₄․₁․₁․₁․₂: Dispatch `ACTION_NOTIFICATION_POLICY_CHANGED` local broadcast on any state mutation.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Policy changed broadcast received by `AlertManager` and `TrackingService` within 20ms.
│    │    │         │    └── Fail: Notification posted to system drawer while master switch is ON.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₄․₁․₁․₁․₁: `system_registry.pref_all_notifications_off`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₄․₁․₁․₁․₁․₂: `sys_registry.notification_master_state`
│    │    │         │         └── 🗄️ [Transaction DB]₄․₁․₁․₁․₁․₁․₂: `audit_log.notification_master_mutations`
│    ├── 🖱️ [EL]₄․₂: 4 Notification Sub-Headings (Critical, Tactical, Mesh, Diagnostic)
│    │    ├── 🖥️ [FE]₄․₂․₁: 24 Unified Policy Switches + Nested `10-Sec Persistent Haptic Alert` Checkbox (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₄․₂․₁․₁: `Authentication & Security Intercepts` is Mandatory ON unless `All Notification OFF` is active.
│    │    │    │    ├── FR₄․₂․₁․₂: `10-Sec Persistent Haptic Alert` checkbox appears directly nested under `Geofence Perimeter Breaches` and dims when parent is OFF.
│    │    │    │    └── FR₄․₂․₁․₃: Decouples `BUTTERFLY_INVITATION`/`RESPONSE` in `FCMService` from Geofence gating.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Disabling Geofence Breach dims Persistent Haptic switch and disables vibration pulses.
│    │    │    │    └── Fail: Haptic alert triggers when Geofence notifications are turned off.
│    │    │    └── ⚙️ [BE]₄․₂․₁․₁: `NotificationPolicyController.setSetting(key, enabled)` & Policy Changed Broadcast (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₄․₂․₁․₁․₁: Validate key against canonical whitelist of 24 supported keys.
│    │    │         │    └── BFR₄․₂․₁․₁․₂: Synchronize local changes to Firebase cloud node asynchronously.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Setting key persists in SQLite SharedPreferences and broadcasts change.
│    │    │         │    └── Fail: Invalid key throws IllegalArgumentException or corrupts registry.
│    │    │         ├── 🗄️ [DB]₄․₂․₁․₁․₁: `system_registry.pref_notif_*`, `alert_*`, `perf_*`
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₄․₂․₁․₁․₁: `NotificationPolicyModel` ⟷ `/devices/{agentId}/settings/notifications`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₄․₂․₁․₁․₁․₂: `sys_registry.notification_policy_state`
│    │    │         │         └── 🗄️ [Transaction DB]₄․₂․₁․₁․₁․₁․₂: `audit_log.notification_policy_changes`
│    └── 🖱️ [EL]₄․₃: SafeZone Sync Approval Queue (`NotifActivity` Decoupled Subsystem)
│         └── 🖥️ [FE]₄․₃․₁: `NAV_NOTICE` Screen preserving `syncContainer` Approval Cards + `⚙️ Policies` Deep-Link CTA (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₄․₃․₁․₁: `NotifActivity` displays incoming geofence sync approvals; clicking gear icon routes to `SettingsActivity(CATEGORY_NOTIFICATIONS)`.
│              │    └── FR₄․₃․₁․₂: Approving safe zone adds it to local SQLite and updates sync status to `ACCEPTED`.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Tapping gear icon opens Settings Category 02 in Level 1; back press returns to `NotifActivity`.
│              │    └── Fail: Gear icon opens empty screen or crashes due to missing intent extras.
│              └── ⚙️ [BE]₄․₃․₁․₁: `NotifViewModel` + `GeofenceHelper.addGeofence()` + `FirebaseComm` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₄․₃․₁․₁․₁: Validate polygon/circle bounds before inserting into `safe_zones` table.
│                   │    └── BFR₄․₃․₁․₁․₂: Transmit sync confirmation back to requesting guardian via Firebase.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Zone added to SQLite, geofence registered with OS `GeofencingClient`, and sync request purged.
│                   │    └── Fail: Duplicate zone ID inserted, causing UNIQUE constraint violation.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₄․₃․₁․₁․₁: SQLite `safe_zones` & `alerts` ⟷ `/devices/{id}/Identity/geofence_sync_requests`
│                   │    └── 🗄️ [Sub Master/Fact DB]₄․₃․₁․₁․₁․₂: `geofence_events.sync_acceptances`
│                   │         └── 🗄️ [Transaction DB]₄․₃․₁․₁․₁․₁․₂: `sys_log.notif_sync_audit`
│
├── 💼 [BR]₅: Child Protection, Guardian PIN & Circle Anchor Identity (Settings Category 03)
│    ├── 🖱️ [EL]₅․₁: Master Child Mode Lock & Cryptographic PIN Affordance
│    │    ├── 🖥️ [FE]₅․₁․₁: `Child/Ward Mode` Switch, `Guardian Master PIN` Editor, `Master Purge Password` Editor, `Pairing PIN TTL` (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₅․₁․₁․₁: Toggling Child Mode OFF launches PIN prompt; wrong PIN reverts switch in-place.
│    │    │    │    ├── FR₅․₁․₁․₂: Editing `Guardian PIN` requires verifying prior PIN first (zero plaintext pre-fill); new PIN requires `^[0-9]{4,6}$`.
│    │    │    │    └── FR₅․₁․₁․₃: Purge passphrase requires length ≥ 4 and displays masked `●●●●●●●● (Encrypted)`.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Entering correct 4-digit PIN allows disabling Child Mode; wrong PIN displays red error and leaves switch ON.
│    │    │    │    └── Fail: Child Mode can be disabled without entering Guardian PIN.
│    │    │    └── ⚙️ [BE]₅․₁․₁․₁: `RegistryManager.verifyMasterPin()`, `setGuardianPin()` (SHA-256), `setPurgeSafetyPhrase()` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₅․₁․₁․₁․₁: Hash PIN with salt via SHA-256; store only the hash.
│    │    │         │    └── BFR₅․₁․₁․₁․₂: Enforce 30-second lockout after 5 consecutive incorrect PIN attempts.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Hash comparison returns boolean result in < 10ms with zero memory leak.
│    │    │         │    └── Fail: Plaintext PIN stored in SharedPreferences.
│    │    │         ├── 🗄️ [DB]₅․₁․₁․₁․₁: `system_registry.guardian_pin_hash`, `child_ward_mode_active`
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₅․₁․₁․₁․₁: SQLite `app_settings.security_gates` ⟷ `/devices/{agentId}/security`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₅․₁․₁․₁․₁․₂: `security_event.pin_challenges`
│    │    │         │         └── 🗄️ [Transaction DB]₅․₁․₁․₁․₁․₁․₂: `audit_log.security_gate_changes`
│    └── 🖱️ [EL]₅․₂: Circle Anchor Identity & Privacy / Ghost Mode Controls
│         └── 🖥️ [FE]₅․₂․₁: `Primary Target ID/Name`, `Host ID/Name`, `Active Group`, `Local Role`, `Pause Window`, `Ghost Mode`, `2FA`, `Redaction Matrix` (4 toggles) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₅․₂․₁․₁: Ghost Mode toggle requires confirmation dialog explaining telemetry cloaking.
│              │    └── FR₅․₂․₁․₂: Redaction matrix toggles blur exact coordinates to ~500m fuzz radius.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Enabling Ghost Mode hides marker from remote fleet and displays ghost badge in HUD.
│              │    └── Fail: Remote peers continue receiving high-precision GPS when Ghost Mode is active.
│              └── ⚙️ [BE]₅․₂․₁․₁: `RegistryManager` + `FirebaseComm.sanitizeAgentId()` + `DatabaseHelper.updateUnifiedEntity()` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₅․₂․₁․₁․₁: Strip whitespace and special characters from agent ID; clamp to 8 uppercase alphanumeric chars.
│                   │    └── BFR₅․₂․₁․₁․₂: Update local SQLite `devices` table and mirror to Firebase RTDB node `/devices/{agentId}/profile`.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Identity updated in SQLite and cloud in < 300ms.
│                   │    └── Fail: Cloud update fails silently without enqueuing in `pending_sync_queue`.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₅․₂․₁․₁․₁: `user_identity` / `dynamic_config` ⟷ `/devices/{agentId}/profile`
│                   │    └── 🗄️ [Sub Master/Fact DB]₅․₂․₁․₁․₁․₂: `group_members.role_assignment`
│                   │         └── 🗄️ [Transaction DB]₅․₂․₁․₁․₁․₁․₂: `audit_log.circle_identity_updates`
│
├── 💼 [BR]₆: Adaptive GNSS Telemetry Cadence, Motion Co-Processor & Kalman Smoothing (Settings Category 04)
│    ├── 🖱️ [EL]₆․₁: Battery Optimizer & GPS Sampling Cadence
│    │    ├── 🖥️ [FE]₆․₁․₁: Stepper (`10-3600s` + Presets `1/7/15/30/60s`), `Stealth Dormant Cadence` (`15-120m`), `Minimum Displacement` (`0-500m`), `Strict GNSS <10m` (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₆․₁․₁․₁: Selecting interval `< 30s` displays High Battery Drain advisory; `< 15s` requires HITL acknowledgment.
│    │    │    │    └── FR₆․₁․₁․₂: Child items (`Motion Duty Cycles`, `Kalman Sensitivity`) visually dim when parent switch is OFF.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Selecting 7s preset shows battery warning modal; accepting sets cadence to 7s and updates summary text.
│    │    │    │    └── Fail: Setting cadence to 1s causes uncontrolled battery drain without user advisory.
│    │    │    └── ⚙️ [BE]₆․₁․₁․₁: `RegistryManager` + `BackgroundJobManager.updateJobFrequency()` + `OEMPowerWhitelistManager` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₆․₁․₁․₁․₁: Clamp interval between minimum 1s (emergency) and maximum 3600s (sleep).
│    │    │         │    └── BFR₆․₁․₁․₁․₂: Notify `TrackingService` via `updateTrackingParams()` without restarting service.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Tracking cadence updated dynamically in memory without killing ongoing GPS thread.
│    │    │         │    └── Fail: Service restarts, causing 10s gap in GPS tracking.
│    │    │         ├── 🗄️ [DB]₆․₁․₁․₁․₁: `system_registry.pref_tracking_interval`, `pref_stealth_dormant_interval_mins`
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₆․₁․₁․₁․₁: SQLite `stealth_schedule_config` ⟷ `/devices/{agentId}/settings/cadence`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₆․₁․₁․₁․₁․₂: `device_vitals.cadence_history`
│    │    │         │         └── 🗄️ [Transaction DB]₆․₁․₁․₁․₁․₁․₂: `audit_log.tracking_cadence_mutations`
│    ├── 🖱️ [EL]₆․₂: Motion Co-Processor & Hardware Duty Cycles (`SUB_MOTION`)
│    │    └── 🖥️ [FE]₆․₂․₁: `Activity Recognition Switch` (Still/Car/Walk Duty Cycles Configuration) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │         ├── Validation & Conditional Rules:
│    │         │    ├── FR₆․₂․₁․₁: When Activity Recognition is ON, stepping rates auto-throttle GPS to 60s when stationary.
│    │         │    └── FR₆․₂․₁․₂: Duty cycle tile dims to 45% alpha when master motion co-processor is OFF.
│    │         ├── Testing Pass/Fail Scenarios:
│    │         │    ├── Pass: Placing device stationary reduces GPS request rate to 60s after 3 minutes.
│    │         │    └── Fail: Device keeps polling GPS every 5s while stationary on a desk.
│    │         └── ⚙️ [BE]₆․₂․₁․₁: `ActivityRecognitionTransition` & `RegistryManager` motion intervals (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │              ├── Validation & Conditional Rules:
│    │              │    ├── BFR₆․₂․₁․₁․₁: Enforce still cadence >= 300s, vehicle cadence <= 15s, walking cadence <= 60s.
│    │              │    └── BFR₆․₂․₁․₁․₂: Reject negative or zero duty cycle intervals.
│    │              ├── Testing Pass/Fail Scenarios:
│    │              │    ├── Pass: Motion state transitions propagate to `TrackingService` within 500ms.
│    │              │    └── Fail: Still state fails to sleep GPS, leading to 25% battery drain per hour.
│    │              ├── 🗄️ [Master DB [<Online/Offline>]]₆․₂․₁․₁․₁: `system_registry.pref_activity_recognition_enabled`, `pref_motion_*_interval_ms`
│    │              │    └── 🗄️ [Sub Master/Fact DB]₆․₂․₁․₁․₁․₂: `motion_history.state_transitions`
│    │              │         └── 🗄️ [Transaction DB]₆․₂․₁․₁․₁․₁․₂: `audit_log.activity_recognition_events`
│    └── 🖱️ [EL]₆․₃: Road Alignment & 2D Kalman Filter (`SUB_KALMAN`)
│         └── 🖥️ [FE]₆․₃․₁: `Road Smoothing Switch` + `Kalman Sensitivity & Heading EMA Tile` (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₆․₃․₁․₁: Road smoothing switch toggles 2D Kalman filter on marker animation.
│              │    └── FR₆․₃․₁․₂: Kalman sensitivity tile dims to 45% alpha when Road Smoothing is OFF.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Turning Kalman switch ON enables heading EMA smoothing; marker trajectory snaps to road.
│              │    └── Fail: Rapid jittery GPS jumps bypass filter and distort path geometry.
│              └── ⚙️ [BE]₆․₃․₁․₁: `KalmanLatLong` Filter & Exponential Moving Average Calculator (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₆․₃․₁․₁․₁: Kalman process noise Q = 3.0, measurement noise R = 10.0 for pedestrian, R = 25.0 for vehicle.
│                   │    └── BFR₆․₃․₁․₁․₂: Discard fixes with accuracy > 50m when strict GNSS is enabled.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Jittery indoor GPS points smoothed into stable single coordinate.
│                   │    └── Fail: Inaccurate GPS jump (>100m) draws erratic line across map.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₆․₃․₁․₁․₁: `system_registry.pref_road_smoothing_enabled`, `pref_heading_ema_factor`, `pref_kalman_measurement_noise`
│                   │    └── 🗄️ [Sub Master/Fact DB]₆․₃․₁․₁․₁․₂: `device_vitals.kalman_telemetry`
│                   │         └── 🗄️ [Transaction DB]₆․₃․₁․₁․₁․₁․₂: `audit_log.kalman_filter_mutations`
│
├── 💼 [BR]₇: Safe Zones, Geofencing Sentinel & Perimeter Defense (Settings Category 05)
│    ├── 🖱️ [EL]₇․₁: Perimeter Jitter Filter & Dormancy State Latch
│    │    ├── 🖥️ [FE]₇․₁․₁: Jitter Debounce Selector (`0-300s`) + Dormancy State Latch Switch (Anti-Duplicate ENTER/EXIT) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₇․₁․₁․₁: Debounce duration slider ranges from 0 to 300 seconds in 10s increments.
│    │    │    │    └── FR₇․₁․₁․₂: Dormancy state latch switch suppresses repeat transitions within same perimeter until opposite event confirmed.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Walking along fence boundary triggers exactly 1 ENTER notification; suppresses boundary oscillation.
│    │    │    │    └── Fail: Device hovering at boundary sends 10 ENTER/EXIT alerts in 60 seconds.
│    │    │    └── ⚙️ [BE]₇․₁․₁․₁: `GeofenceDebounceFilter` & Dormancy State Sentinel (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₇․₁․₁․₁․₁: Require 2 consecutive GPS fixes inside/outside perimeter before dispatching event.
│    │    │         │    └── BFR₇․₁․₁․₁․₂: Check timestamp difference > `pref_geofence_jitter_debounce_ms`.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Suppresses single-point anomaly from triggering false alarm.
│    │    │         │    └── Fail: Misses legitimate exit due to overly long debounce threshold.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₇․₁․₁․₁․₁: `system_registry.pref_geofence_jitter_debounce_ms`, `pref_geofence_latch_enabled`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₇․₁․₁․₁․₁․₂: `geofence_events.temporal_debounce_log`
│    │    │         │         └── 🗄️ [Transaction DB]₇․₁․₁․₁․₁․₁․₂: `audit_log.perimeter_breaches`
│    └── 🖱️ [EL]₇․₂: Centroid Snapping & Default Radius Standards
│         └── 🖥️ [FE]₇․₂․₁: Centroid Snapping Switch (indoor building drift suppression) + Default Safe Zone Radius Picker (`10-5000m`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₇․₂․₁․₁: Centroid snapping snaps location to registered building centroid when indoor Wi-Fi/BLE beacon matches.
│              │    └── FR₇․₂․₁․₂: Radius picker enforces minimum 10m (home) and maximum 5000m (city district).
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Device inside school building snaps to school center marker instead of drifting across classrooms.
│              │    └── Fail: Radius picker accepts negative or 0m value.
│              └── ⚙️ [BE]₇․₂․₁․₁: `SafeZoneGeometryBuilder` & Centroid Snapping Mutator (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₇․₂․₁․₁․₁: Compute Haversine distance from centroid; snap if distance < building radius.
│                   │    └── BFR₇․₂․₁․₁․₂: Persist default radius in `safe_zones` table for new zone creations.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: New safe zone creation initializes with chosen default radius (e.g. 150m).
│                   │    └── Fail: Database default overrides user-configured preference.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₇․₂․₁․₁․₁: SQLite `safe_zones.default_radius` & `system_registry.pref_geofence_snap_center_enabled`
│                   │    └── 🗄️ [Sub Master/Fact DB]₇․₂․₁․₁․₁․₂: `geofence_transition.centroid_snaps`
│                   │         └── 🗄️ [Transaction DB]₇․₂․₁․₁․₁․₁․₂: `audit_log.geofence_geometry_changes`
│
├── 💼 [BR]₈: RAG Distress Telemetry & Spatial Proximity Thresholds (Settings Category 06)
│    ├── 🖱️ [EL]₈․₁: Battery & Heartbeat Distress Thresholds
│    │    ├── 🖥️ [FE]₈․₁․₁: Low Battery Alert % (`5-50%`), Inactive Stale Amber Window (`1-360m`), Critical Offline Red Window (`1-168h`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₈․₁․₁․₁: Battery threshold slider steps by 5%; displays red warning if threshold set < 10%.
│    │    │    │    ├── FR₈․₁․₁․₂: Stale amber window must be less than critical offline red window (`stale < offline`).
│    │    │    │    └── FR₈․₁․₁․₃: RAG badges on Map left rail update in real-time when thresholds are modified.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Setting battery threshold to 20% marks device at 18% as RED distress immediately.
│    │    │    │    └── Fail: Setting invalid threshold (`stale > offline`) accepted without validation error.
│    │    │    └── ⚙️ [BE]₈․₁․₁․₁: `RegistryManager` RAG Distress Accessors (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₈․₁․₁․₁․₁: Return `GREEN` if heartbeat < stale window, `AMBER` if between stale and offline, `RED` if > offline.
│    │    │         │    └── BFR₈․₁․₁․₁․₂: Return `RED` if battery <= low battery threshold.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Correct RAG status evaluated in < 1ms per device.
│    │    │         │    └── Fail: Status remains GREEN for device inactive for 48 hours.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₈․₁․₁․₁․₁: `system_registry.pref_low_battery_threshold`, `pref_stale_inactive_minutes`, `pref_critical_offline_hours`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₈․₁․₁․₁․₁․₂: `device_vitals.rag_distress_snapshots`
│    │    │         │         └── 🗄️ [Transaction DB]₈․₁․₁․₁․₁․₁․₂: `audit_log.rag_threshold_updates`
│    └── 🖱️ [EL]₈․₂: Spatial Proximity, Radar & Remote Locate Horizon
│         └── 🖥️ [FE]₈․₂․₁: Distant Device HUD Panel Threshold (`500-50000m`), Radar Sky Blue Proximity Radius (`10-5000m`), Remote Locate Max GNSS Timeout (`5-120s`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₈․₂․₁․₁: Devices beyond distant device threshold dock into Map left rail HUD.
│              │    └── FR₈․₂․₁․₂: Radar scan pulse radius bounded by radar proximity setting.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Device 2km away docks in left rail when threshold is 1000m; undocks when threshold increased to 5000m.
│              │    └── Fail: Device marker duplicates on both map canvas and left rail simultaneously.
│              └── ⚙️ [BE]₈․₂․₁․₁: `RegistryManager` Proximity Accessors & FusedLocation Remote Watchdog (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₈․₂․₁․₁․₁: Filter radar candidates by geodesic distance $\le$ proximity radius.
│                   │    └── BFR₈․₂․₁․₁․₂: Abort remote locate request if GNSS fix not received within timeout.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Times out gracefully after 30s with "GPS Lock Failed" message without ANR.
│                   │    └── Fail: App blocks main thread waiting indefinitely for GPS fix.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₈․₂․₁․₁․₁: `system_registry.pref_distant_device_threshold_meters`, `pref_radar_proximity_radius_meters`, `pref_remote_locate_timeout_ms`
│                   │    └── 🗄️ [Sub Master/Fact DB]₈․₂․₁․₁․₁․₂: `device_vitals.radar_proximity_events`
│                   │         └── 🗄️ [Transaction DB]₈․₂․₁․₁․₁․₁․₂: `audit_log.remote_locate_requests`
│
├── 💼 [BR]₉: Butterfly Point Dynamic Rendezvous & Multi-Node Quorum Protocol (Settings Category 07 — 11 Rules)
│    ├── 🖱️ [EL]₉․₁: Spatial Perimeter & Safeguards (4 Rules)
│    │    ├── 🖥️ [FE]₉․₁․₁: Arrival Detection Perimeter (`50-500m`), Hysteresis Deadband (`10-100m`), Distance Safeguard (`10-250km`), Tactical Quorum Radius (`1-25km`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₉․₁․₁․₁: Arrival perimeter must be strictly greater than hysteresis deadband (`perimeter > deadband`).
│    │    │    │    └── FR₉․₁․₁․₂: Quorum radius validates that all participating devices can reach point within safety limits.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Device crossing 100m arrival perimeter triggers "Arrived at Butterfly Point" banner.
│    │    │    │    └── Fail: Deadband equal to perimeter causes rapid toggling of arrival state.
│    │    │    └── ⚙️ [BE]₉․₁․₁․₁: `ButterflyPointManager` Geodesic Engine & Quorum Validator (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₉․₁․₁․₁․₁: Calculate midpoint centroid of all accepted participants.
│    │    │         │    └── BFR₉․₁․₁․₁․₂: Validate centroid distance from each member is $\le$ distance safeguard.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Centroid computed in < 5ms for 10 members; checks passed.
│    │    │         │    └── Fail: Member outside 250km threshold rejected with `ERR_BUTTERFLY_EXCEEDS_SAFEGUARD`.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₉․₁․₁․₁․₁: SQLite `butterfly_point` ⟷ `/butterfly_points/{pointId}/spatial`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₉․₁․₁․₁․₁․₂: `butterfly_point.spatial_safeguards`
│    │    │         │         └── 🗄️ [Transaction DB]₉․₁․₁․₁․₁․₁․₂: `audit_log.butterfly_spatial_mutations`
│    ├── 🖱️ [EL]₉․₂: Temporal Windows & Lifecycle (5 Rules)
│    │    ├── 🖥️ [FE]₉․₂․₁: Rendezvous Expiration Window (`6-72h`), Invitation Timeout (`6-72h`), Overdue Grace Period (`15-180m`), Max Availability (`1-30d`), Approach Monitoring Window (`15-180m`) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₉․₂․₁․₁: Overdue grace period countdown displays warning badge when participant ETA exceeds rendezvous time.
│    │    │    │    └── FR₉․₂․₁․₂: Butterfly point auto-archives when rendezvous expiration window lapses.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Expired rendezvous point transitions to ARCHIVED status; removes marker from live map.
│    │    │    │    └── Fail: Expired rendezvous points accumulate indefinitely on map canvas.
│    │    │    └── ⚙️ [BE]₉․₂․₁․₁: `ButterflyLifecycleWorker` & Temporal Expiry Sentinel (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₉․₂․₁․₁․₁: Periodic WorkManager check scans for points where `now > expires_at`.
│    │    │         │    └── BFR₉․₂․₁․₁․₂: Clean up associated geofences and dispatch expiry broadcast.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Points pruned cleanly from active state and recorded in history.
│    │    │         │    └── Fail: WorkManager worker crashes on null point ID.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₉․₂․₁․₁․₁: SQLite `butterfly_point.temporal_windows` ⟷ `/butterfly_points/{pointId}/lifecycle`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₉․₂․₁․₁․₁․₂: `butterfly_point.lifecycle_transitions`
│    │    │         │         └── 🗄️ [Transaction DB]₉․₂․₁․₁․₁․₁․₂: `audit_log.butterfly_lifecycle_events`
│    └── 🖱️ [EL]₉․₃: Motion Dynamics & Sync Cadence (2 Rules)
│         └── 🖥️ [FE]₉․₃․₁: Foreground Telemetry Interval (`1-30s`), Fallback Nominal Speed (`10-140 km/h` for ETA calculation) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₉․₃․₁․₁: ETA recalculated dynamically every time peer position updates.
│              │    └── FR₉․₃․₁․₂: When peer speed is 0 or unavailable, use fallback nominal speed.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Accurate ETA displayed in hours:minutes format on peer info sheet.
│              │    └── Fail: Zero speed causes division by zero resulting in `Infinity` or `NaN` ETA.
│              └── ⚙️ [BE]₉․₃․₁․₁: `ButterflyETACalculator` & High-Cadence Sync Dispatcher (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₉․₃․₁․₁․₁: Guard ETA formula against zero speed: `etaSeconds = distance / max(currentSpeed, nominalSpeed)`.
│                   │    └── BFR₉․₃․₁․₁․₂: Increase sync rate to 2s when device is within approach monitoring window.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: ETA calculated safely and telemetry cadence increased on approach.
│                   │    └── Fail: ArithmeticException thrown when speed is 0.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₉․₃․₁․₁․₁: `system_registry.butterfly_foreground_sync_interval_sec`, `butterfly_nominal_speed_kmh`
│                   │    └── 🗄️ [Sub Master/Fact DB]₉․₃․₁․₁․₁․₂: `butterfly_point.eta_estimates`
│                   │         └── 🗄️ [Transaction DB]₉․₃․₁․₁․₁․₁․₂: `audit_log.butterfly_sync_cadence`
│
├── 💼 [BR]₁₀: Emergency Acoustic Beacon & Closed-Loop SOS Dispatch (Settings Category 08)
│    ├── 🖱️ [EL]₁₀․₁: Acoustic Siren & Hardware Flash Beacon
│    │    ├── 🖥️ [FE]₁₀․₁․₁: Siren Duration (`5-600s`), Continuous Haptic Vibration Switch, Do-Not-Disturb (DND) Audio Override Switch (100% volume) (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₀․₁․₁․₁: DND override switch requires `ACCESS_NOTIFICATION_POLICY` permission; triggers OS settings if not granted.
│    │    │    │    └── FR₁₀․₁․₁․₂: Siren audio ramps from 20% to 100% over 3 seconds to avoid acoustic shock.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Siren sounds at maximum volume even when device is in silent/vibrate mode.
│    │    │    │    └── Fail: Siren fails to sound when phone is muted.
│    │    │    └── ⚙️ [BE]₁₀․₁․₁․₁: `AcousticSirenEngine` & 5Hz Torch Flashlight Modulator (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁₀․₁․₁․₁․₁: Flash Camera torch at 5Hz (100ms ON / 100ms OFF) using `CameraManager.setTorchMode()`.
│    │    │         │    └── BFR₁₀․₁․₁․₁․₂: Auto-stop siren when configured duration elapses.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Torch flashes and siren plays for exact configured duration (e.g. 30s) and stops.
│    │    │         │    └── Fail: Torch remains permanently on after siren ends, draining battery.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₀․₁․₁․₁․₁: `system_registry.pref_siren_*` ⟷ `/devices/{agentId}/settings/siren`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₀․₁․₁․₁․₁․₂: `alert_history.siren_activations`
│    │    │         │         └── 🗄️ [Transaction DB]₁₀․₁․₁․₁․₁․₁․₂: `audit_log.siren_hardware_events`
│    └── 🖱️ [EL]₁₀․₂: SOS Confirmation, Cooldown & Security Lockout
│         └── 🖥️ [FE]₁₀․₂․₁: Require Confirmation Switch, Countdown Window (`0-30s`), Cooldown Window (`5-600s`), ACK Timeout (`1-180m`), Fan-Out Scope, Require Master PIN to Cancel SOS Switch (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₁₀․₂․₁․₁: Countdown timer offers immediate cancel button before SOS broadcast dispatches.
│              │    └── FR₁₀․₂․₁․₂: Cancelling active SOS requires Guardian Master PIN if security switch is enabled.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Tapping SOS initiates 5s countdown; cancel button aborts without notifying circle.
│              │    └── Fail: SOS broadcast immediately on accidental touch without countdown.
│              └── ⚙️ [BE]₁₀․₂․₁․₁: `ClosedLoopEmergencyStateMachine` & Baseband SMS Failover Dispatcher (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₁₀․₂․₁․₁․₁: Transmit SOS payload via Firebase Cloud Messaging with high priority.
│                   │    └── BFR₁₀․₂․₁․₁․₂: If server ACK not received within ACK timeout, initiate failover to baseband SMS if configured.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Dispatches emergency payload to all circle guardians with exact GPS location.
│                   │    └── Fail: Fails silently when device is offline without attempting failover queue.
│                   ├── 🗄️ [Master DB [<Online/Offline>]]₁₀․₂․₁․₁․₁: SQLite `alert_history` & `system_registry.pref_sos_*` ⟷ `/emergency/{alertId}`
│                   │    └── 🗄️ [Sub Master/Fact DB]₁₀․₂․₁․₁․₁․₂: `alert_history.ack_receipts`
│                   │         └── 🗄️ [Transaction DB]₁₀․₂․₁․₁․₁․₁․₂: `audit_log.sos_transmissions`
│
├── 💼 [BR]₁₁: Offline Data Vault, Multi-Tier Compaction & Firebase Spark Quota (Settings Category 09)
│    ├── 🖱️ [EL]₁₁․₁: Offline Queue Capacity, Wi-Fi Sync & DB Vacuum Retention
│    │    ├── 🖥️ [FE]₁₁․₁․₁: Buffer Capacity (`50-5000 pts`), Wi-Fi Only Sync Switch, Storage Retention Days (`1-90d`) + "🧹 VACUUM NOW", Geocode Cache Capacity (`1k-20k`), 7 Nested DB TTLs (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₁․₁․₁․₁: "🧹 VACUUM NOW" button prompts confirmation; executes SQLite VACUUM and WAL checkpoint in background thread.
│    │    │    │    └── FR₁₁․₁․₁․₂: Buffer capacity slider warns when set > 2000 points about SQLite memory overhead.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Clicking "VACUUM NOW" frees unused SQLite pages; updates DB size badge in real-time.
│    │    │    │    └── Fail: VACUUM executed on main UI thread causing 2-second frame freeze.
│    │    │    └── ⚙️ [BE]₁₁․₁․₁․₁: `DeviceRepository.pruneExpiredData()` + `OfflineSyncManager` (`NetworkType.UNMETERED`) (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁₁․₁․₁․₁․₁: Prune records where `timestamp < (now - retention_days)`.
│    │    │         │    └── BFR₁₁․₁․₁․₁․₂: Restrict bulk outbox sync to unmetered Wi-Fi when switch is active.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Prunes 10,000 old records in background coroutine without locking active reads.
│    │    │         │    └── Fail: Database locked exception thrown during active GPS writes.
│    │    │         ├── 🗄️ [Master DB [Offline]]₁₁․₁․₁․₁․₁: SQLite 17+ tables (`VACUUM` + WAL checkpoint) & `system_registry`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₁․₁․₁․₁․₁․₂: `database_stats.vacuum_ledger`
│    │    │         │         └── 🗄️ [Transaction DB]₁₁․₁․₁․₁․₁․₁․₂: `audit_log.storage_pruning`
│    ├── 🖱️ [EL]₁₁․₂: Firebase Spark Quota, Bandwidth Sentinel & Fleet Maps
│    │    ├── 🖥️ [FE]₁₁․₂․₁: Firebase Plan Selector (`SPARK/BLAZE`), Daily Download Cap (`10-500 MB`), Monthly Cap (`1-50 GB`), Bandwidth Saver Switch, Dead-Reckoning Noise Gate (`1-200m`), 28-Byte Presence Pulse (`30-1800s`), Dynamic Group-By, Fleet Map, Ghost Blacklist, Role Matrix (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₁․₂․₁․₁: When daily bandwidth reaches 90% of cap, Bandwidth Saver automatically engages.
│    │    │    │    └── FR₁₁․₂․₁․₂: Bandwidth Saver switches from full JSON payload to 28-byte binary presence pulse.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Bandwidth Saver reduces daily cellular usage from 45MB to 4.2MB.
│    │    │    │    └── Fail: Quota exceeded crashes app or halts all location recording.
│    │    │    └── ⚙️ [BE]₁₁․₂․₁․₁: `RegistryManager` + `FirebaseComm.updateDeviceGroup()` + `DeadReckoningFilter` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁₁․₂․₁․₁․₁: Suppress cloud write if displacement from last uploaded point is less than dead-reckoning noise gate.
│    │    │         │    └── BFR₁₁․₂․₁․₁․₂: Track daily download bytes in SharedPreferences; reset at midnight UTC.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Suppresses 85% of redundant stationary cloud writes.
│    │    │         │    └── Fail: Moving device fails to upload location due to broken displacement check.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₁․₂․₁․₁․₁: `dynamic_config` ⟷ `/devices/{agentId}/settings/quota_and_fleets`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₁․₂․₁․₁․₁․₂: `outbox_queue.quota_telemetry`
│    │    │         │         └── 🗄️ [Transaction DB]₁₁․₂․₁․₁․₁․₁․₂: `audit_log.spark_quota_events`
│    ├── 🖱️ [EL]₁₁․₃: Telemetry Failover & Closed-Loop Network Gateway
│    │    ├── 🖥️ [FE]₁₁․₃․₁: Server ACK Timeout (`1-60s`), Sharing Timeout (`10-300s`), Pairing Timeout (`1-60m`), Circuit Breaker Max Failures (`1-20`), Baseband SOS SMS Number & Switch, Unified Device ID RTDB Sync Switch (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│    │    │    ├── Validation & Conditional Rules:
│    │    │    │    ├── FR₁₁․₃․₁․₁: Circuit breaker opens after $N$ consecutive failures; halts cloud requests and routes to local cache.
│    │    │    │    └── FR₁₁․₃․₁․₂: Baseband SMS switch enables emergency SMS dispatch when cellular data is unavailable.
│    │    │    ├── Testing Pass/Fail Scenarios:
│    │    │    │    ├── Pass: Network dropped; circuit breaker trips to OPEN; zero socket timeout exceptions in logcat.
│    │    │    │    └── Fail: App makes continuous failing network requests, draining battery in dead-zone.
│    │    │    └── ⚙️ [BE]₁₁․₃․₁․₁: `TelemetryFailoverRouter` & Circuit Breaker Controller (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│    │    │         ├── Validation & Conditional Rules:
│    │    │         │    ├── BFR₁₁․₃․₁․₁․₁: Circuit breaker states: CLOSED (normal), OPEN (failover cache), HALF-OPEN (probe single ping).
│    │    │         │    └── BFR₁₁․₃․₁․₁․₂: Probe server every 60s while in OPEN state.
│    │    │         ├── Testing Pass/Fail Scenarios:
│    │    │         │    ├── Pass: Circuit breaker transitions to HALF-OPEN then CLOSED when internet connectivity is restored.
│    │    │         │    └── Fail: Circuit breaker stuck permanently in OPEN state.
│    │    │         ├── 🗄️ [Master DB [<Online/Offline>]]₁₁․₃․₁․₁․₁: `system_registry.pref_closed_loop_*`, `pref_failover_sms_*`, `pref_unified_device_id_sync`
│    │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₁․₃․₁․₁․₁․₂: `outbox_queue.circuit_breaker_trips`
│    │    │         │         └── 🗄️ [Transaction DB]₁₁․₃․₁․₁․₁․₁․₂: `audit_log.failover_router_events`
│    └── 🖱️ [EL]₁₁․₄: 14 Background Engine Sentinels Console (`BackgroundJobsConfigDialog`)
│         └── 🖥️ [FE]₁₁․₄․₁: 14 Job Cards (`Toggle Switch`, `Frequency Selector`, `⚡ RUN NOW`, `Last Run Badge`) with Close-Sync Callback (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
│              ├── Validation & Conditional Rules:
│              │    ├── FR₁₁․₄․₁․₁: Toggling job switch activates/deactivates specific background sentinel.
│              │    ├── FR₁₁․₄․₁․₂: "⚡ RUN NOW" triggers immediate one-shot execution and displays toast confirmation.
│              │    └── FR₁₁․₄․₁․₃: Dismissing dialog refreshes Level 1 summary badge in `SettingsActivity`.
│              ├── Testing Pass/Fail Scenarios:
│              │    ├── Pass: Tapping "RUN NOW" on Watchdog Job runs heartbeat; badge updates to "Just now".
│              │    └── Fail: Modifying job frequency does not update WorkManager schedule.
│              └── ⚙️ [BE]₁₁․₄․₁․₁: `BackgroundJobManager` 4-Tier Waterfall (`JOB_TRACKING_SERVICE` .. `JOB_STEALTH_ALARM`) (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
│                   ├── Validation & Conditional Rules:
│                   │    ├── BFR₁₁․₄․₁․₁․₁: Enforce non-overlapping WorkManager tags to prevent duplicate instances.
│                   │    └── BFR₁₁․₄․₁․₁․₂: Use `ExistingPeriodicWorkPolicy.UPDATE` when frequency changes.
│                   ├── Testing Pass/Fail Scenarios:
│                   │    ├── Pass: Periodic work re-enqueued with new interval; 0 zombie jobs in WorkManager database.
│                   │    └── Fail: Multiple duplicate jobs scheduled concurrently.
│                   ├── 🗄️ [Master DB [Offline]]₁₁․₄․₁․₁․₁: `system_registry.pref_<jobId>_active` & `pref_<jobId>_interval`
│                   │    └── 🗄️ [Sub Master/Fact DB]₁₁․₄․₁․₁․₁․₂: `watchdog_log.sentinel_health_heartbeat`
│                   │         └── 🗄️ [Transaction DB]₁₁․₄․₁․₁․₁․₁․₂: `audit_log.job_executions`
│
└── 💼 [BR]₁₂: Map Display Aesthetics, Global Themes, OS Sync, Uniform Geometry & 28 Screen Modules (Settings Cat 10 & 11)
     ├── 🖱️ [EL]₁₂․₁: Map Rendering, Global UI Architect, System Default (OS Color Schema) vs Global Aesthetic (Silver Slate Default), Avatars/Icons & Edit Vector
     │    ├── 🖥️ [FE]₁₂․₁․₁: Units Toggle (`METRIC KM/H` / `IMPERIAL MPH`), Smart Avatar Clustering, Render Throttle, Cluster Spacing, Google Maps API Key, `SettingsActivity` (`SUB_MAP_THEME` Segmented Toggle + Palette Chooser), `UiConfigActivity` (Mutually-Exclusive Radio Cards `rbSystemTheme` vs `rbGlobalAesthetic` + 12 Themes `0..11`, Stage Override/Auto, Borders/Shadows, Sliders), `UiGalleryActivity`, Material Pencil `R.drawable.ic_edit` (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
     │    │    ├── Validation & Conditional Rules:
     │    │    │    ├── FR₁₂․₁․₁․₁: **Mutually-Exclusive Theme Arbitration**: Selecting System Default (`ON`) turns Global Aesthetic (`OFF`) and applies live Android OS color schema (`100` OS Light / `101` OS Dark via Monet on API 31+ / `Theme_DeviceDefault` on API 26–30). Selecting Global Aesthetic (`ON`) turns System Default (`OFF`) and selects **Silver Slate (`11`)** by default. Both modes track Android's original Light/Dark setting (`resolveAestheticPair`). (`UiConfigActivity` and `SettingsActivity` synchronize via `ThemeManager` SSOT).
     │    │    │    ├── FR₁₂․₁․₁․₂: **Stage-Invariant Avatars vs Stage-Scaled Icons**: Avatars maintain constant `dpToPx(44dp)` across `LIBERAL <-> ULTRA_SLIM`; UI Icons (`Header`, `Tiles`, `Cards`, `R.drawable.ic_edit`) scale uniformly per stage (`1.40x..0.80x`) using `MobileSizeMatrixTable.reconcileStage(dpWidth)` when Auto.
     │    │    │    ├── FR₁₂․₁․₁․₃: **Unified Typography, Contrast, Cards & Dialogs**: Single typography spec (`17.5/15.0/13.5/11.5/10.0sp`), WCAG contrast (`>=4.5:1` text, `>=3.0:1` icons/pencil), theme-aware `showSlideNotificationBanner`, and lifecycle-safe `BaseActivityJava.showSafeDialog()` across all >115 dialog sites.
     │    │    │    └── FR₁₂․₁․₁․₄: Changing units immediately converts all speeds/distances; Google Maps API key matches `AIza[0-9A-Za-z-_]{35}`; `UiArchitect.applyMapStyle()` reads `ThemeManager.resolveThemeId()`.
     │    │    ├── Testing Pass/Fail Scenarios:
     │    │    │    ├── PASS: Toggling OS Dark Mode hot-syncs open activities via `onConfigurationChanged(uiMode)`; Avatars stay identical size across stages while Icons match stage; Pencil icon crisp in Day/Night; `safeRecreate()` restores scroll position.
     │    │    │    └── FAIL: `cbSystemTheme` reads `theme_id==8`, avatars resize with icons, raw `AlertDialog` throws `BadTokenException` / renders low-contrast text, or `UiArchitect.getStage()` stays hardcoded to `COMPACT`.
     │    │    └── ⚙️ [BE]₁₂․₁․₁․₁: `RegistryManager` + `ThemeManager.resolveThemeId()` + `UiArchitect` + `BaseActivityJava` + `SettingsModel` (Sec 14) (`requirement/ui_config_architect.txt`)
     │    │         ├── Validation & Conditional Rules:
     │    │         │    ├── BFR₁₂․₁․₁․₁․₁: Observe `pref_system_default_theme`, `pref_aesthetic_os_shade_sync`, `theme_id`, `stage_override`, `ui_config_hash` in `BaseActivityJava`; add `uiMode` to `AndroidManifest.xml` `configChanges`; use DayNight base theme (remove `#080C14` day override).
     │    │         │    ├── BFR₁₂․₁․₁․₁․₂: Coalesce `safeRecreate()` with single `300ms` debounce token; consolidate duplicate `showSlideNotification` / dropdown / dialog / validated-input overloads via Call-by-Reference adapters; wire sliders to active engine.
     │    │         │    └── BFR₁₂․₁․₁․₁․₃: Store speeds in SI (`m/s`); decommission quarantined routes (`LiveMapDashboardActivity`, `MapActivity2`, `GroupActivity`) from active Manifest/Settings.
     │    │         ├── Testing Pass/Fail Scenarios:
     │    │         │    ├── PASS: Consecutive Theme+Stage+Border toggles complete single atomic recreate without state loss; 0 unresolved refs; `valuebase_schema.json` & `SettingsModel` synced.
     │    │         │    └── FAIL: `2000ms`/`5000ms` timer clash drops reload, or dead ViewModel keys decouple UI from rendering.
     │    │         ├── 🗄️ [Master DB [Offline]]₁₂․₁․₁․₁․₁: `system_registry.pref_unit_metric`, `pref_map_render_throttle_ms`, `pref_cluster_spacing_dp`, `pref_google_maps_api_key`, `pref_system_default_theme`, `pref_aesthetic_os_shade_sync`, `theme_id`, `stage_override`, `borders_enabled`, `radius_mode`, `ui_config_hash` (`valuebase_schema.json`)
     │    │         │    └── 🗄️ [Sub Master/Fact DB]₁₂․₁․₁․₁․₁․₂: `sys_registry.theme_and_geometry_state`, `SettingsModel` (Section 14)
     │    │         │         └── 🗄️ [Transaction DB]₁₂․₁․₁․₁․₁․₁․₂: `sys_log.ui_and_map_prefs`
     └── 🖱️ [EL]₁₂․₂: 28 Screen Modules Directory (7 Tactical Sub-Domains with Live Async Telemetry Badges)
          └── 🖥️ [FE]₁₂․₂․₁: 7 Module Category Cards navigating to Sub-Pages (Maps/Radar, Mesh/Pairing, Identity/Avatar, Geospatial/SafeZones, Privacy/Health/Alerts, Forensic Vault/Audit, Update/Maintenance) with Live SQLite Roster, Safe Zone, Location Point, Battery, and Version Badges (validation and conditional rules (FR1...FRn) including testing pass/fail scenarios)
               ├── Validation & Conditional Rules:
               │    ├── FR₁₂․₂․₁․₁: Tapping any of the 7 module category cards opens dedicated sub-heading page listing member screens.
               │    ├── FR₁₂․₂․₁․₂: Tapping any screen card dispatches explicit intent via `safeLaunch()`.
               │    └── FR₁₂․₂․₁․₃: Live badges display real-time counts loaded asynchronously via background thread.
               ├── Testing Pass/Fail Scenarios:
               │    ├── Pass: Tapping "Radar Proximity Scanner" opens `RadarActivity` in < 200ms; back button returns to Screen Modules.
               │    └── Fail: Missing activity in `AndroidManifest.xml` causes `ActivityNotFoundException` crash.
               └── ⚙️ [BE]₁₂․₂․₁․₁: `SettingsActivity.loadLiveMetricsForScreens()` + `safeLaunch(Class, IntentCustomizer)` (validation and conditional rules (BFR1...BFRn) including logic for testing pass/fail scenarios)
                    ├── Validation & Conditional Rules:
                    │    ├── BFR₁₂․₂․₁․₁․₁: Wrap `startActivity` in try-catch block; display graceful toast on failure.
                    │    └── BFR₁₂․₂․₁․₁․₂: Execute aggregate queries (`COUNT(*)`) on SQLite background thread with `LIMIT 1`.
                    ├── Testing Pass/Fail Scenarios:
                    │    ├── Pass: Live counts computed in < 25ms and posted to main thread; 0 UI freeze.
                    │    └── Fail: Database query executed on main thread drops frames.
                    ├── 🗄️ [Master DB [Offline]]₁₂․₂․₁․₁․₁: `master_roster`, `safe_zones`, `location_event` (READ counts)
                    │    └── 🗄️ [Sub Master/Fact DB]₁₂․₂․₁․₁․₁․₂: `device_navigation_history`
                    │         └── 🗄️ [Transaction DB]₁₂․₂․₁․₁․₁․₁․₂: `sys_log.screen_module_launch`
```

---

## 3. Acceptance & Closed-Loop Verification Gate

- **Start ➔ End ➔ Start Parity:** Any mutation in Level 2/3, `UiConfigActivity`, `UiGalleryActivity`, OS Night/Day configuration, or `BackgroundJobsConfigDialog` updates SSOT (`RegistryManager` / `ThemeManager` / `NotificationPolicyController` / `ProfilePermissionsManager`) and refreshes parent summaries, map styling, and open screen chrome automatically upon `popPage()` or `onResume()`.
- **Unified UI/Theme Invariants:** Verified against [`requirement/ui_config_architect.txt`](file:///c:/Users/jiten/jAnitGravity/jFindMe/requirement/ui_config_architect.txt) (System Default vs Aesthetic OS Shade Sync precedence, Stage-Invariant 44dp Avatars vs Stage-Scaled Icons, Pencil Vector `R.drawable.ic_edit`, WCAG >=4.5:1 Contrast, Lifecycle-Safe Dialogs).
- **Zero Broken Callers:** `NotifActivity` (`NAV_NOTICE` Sync Approval Queue), `PrivacyActivity` (`SCROLL_TO_PERMISSIONS`), and `MapActivity` deep-links remain 100% functional.
- **Physical Device Proof:** Redmi Note 5 Pro (`whyred`, Android 9 / API 28) verified running live build.
