package com.jdroidx.jfindme.engine.sync

import android.graphics.Bitmap
import android.graphics.Color
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.jdroidx.jfindme.utils.SystemLogger
import com.google.firebase.database.DatabaseReference
import com.jdroidx.jfindme.data.remote.FirebaseComm

/**
 * 📡 OPTION A — Firebase Pairing (Remote)
 * Strict Distributed Systems implementation bridging 'pairing_requests' -> 'groups' -> 'locations'
 * Integrates Mandatory Handshake Approval stopping rogue devices from secretly tracking groups.
 */
object FirebasePairingManager {
    private const val TAG = "FirebasePairingManager"

    private val identitiesEndpoint = FirebaseComm.devicesRef
    private val profilesEndpoint = FirebaseComm.devicesRef
    private val devicesEndpoint = FirebaseComm.devicesRef
    private val groupsEndpoint = FirebaseComm.groupsRef           // Tier 3: Communities
    private val relationshipsEndpoint = FirebaseComm.relationshipsRef // Tier 3: P2P Links
    private val pairingRequestsEndpoint = FirebaseComm.pairingRef // Handshake bridge

    // The Active Host Listeners keyed by inviteCode
    private val activeHostListeners = java.util.concurrent.ConcurrentHashMap<String, ValueEventListener>()
    var activePairingCode: String? = null
    @Volatile
    private var approvingInviteCode: String? = null

    // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // Persistent SharedPreferences Brute-Force Lockout (survives process kills and app restarts)
    private const val PREFS_PIN_LOCKOUT = "pin_lockout_registry"
    private const val MAX_PIN_FAILURES = 5
    private const val PIN_LOCKOUT_MS = 15 * 60 * 1000L // 15 minutes lockout

    // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // Dual Monotonic + Wall Clock Protection against Local Date/Time Tampering
    private fun getLockoutRecord(context: android.content.Context, code: String): Pair<Int, Long> {
        val prefs = context.getSharedPreferences(PREFS_PIN_LOCKOUT, android.content.Context.MODE_PRIVATE)
        val count = prefs.getInt("fail_count_$code", 0)
        val ts = prefs.getLong("fail_ts_$code", 0L)
        val mono = prefs.getLong("fail_mono_$code", 0L)
        val now = System.currentTimeMillis()
        val nowMono = android.os.SystemClock.elapsedRealtime()

        if (count >= MAX_PIN_FAILURES) {
            if (mono > 0 && nowMono >= mono && (nowMono - mono < PIN_LOCKOUT_MS)) {
                return Pair(count, ts)
            }
        }

        if (count > 0 && ts > 0 && (now - ts >= PIN_LOCKOUT_MS)) {
            clearPinFailure(context, code)
            return Pair(0, 0L)
        }
        return Pair(count, ts)
    }

    private fun recordPinFailure(context: android.content.Context, code: String) {
        val prefs = context.getSharedPreferences(PREFS_PIN_LOCKOUT, android.content.Context.MODE_PRIVATE)
        val current = getLockoutRecord(context, code)
        prefs.edit()
            .putInt("fail_count_$code", current.first + 1)
            .putLong("fail_ts_$code", System.currentTimeMillis())
            .putLong("fail_mono_$code", android.os.SystemClock.elapsedRealtime())
            .apply()
    }

    private fun clearPinFailure(context: android.content.Context, code: String) {
        val prefs = context.getSharedPreferences(PREFS_PIN_LOCKOUT, android.content.Context.MODE_PRIVATE)
        prefs.edit().remove("fail_count_$code").remove("fail_ts_$code").remove("fail_mono_$code").apply()
    }



    // [Variables] context, hardwareId, domain | [Constants] None | [Dependencies] RegistryManager | [Integration Points] ensureNodeAuthReady, AuthActivity.performAutoSetup
    @JvmStatic
    fun buildNodeEmail(context: android.content.Context, hardwareId: String): String {
        val domain = com.jdroidx.jfindme.utils.RegistryManager.getEnterpriseDomain(context)
        return "node_${hardwareId.lowercase()}@$domain"
    }

    // Single-flight guard + cooldown (configurable in Settings -> SUB_FAILOVER) to prevent duplicate FirebaseAuth storms across Splash/Sentinel/Pairing
    private val isNodeAuthInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var lastNodeAuthAttemptMs: Long = 0L

    /**
     * Legacy deterministic password used by accounts created prior to commit 5ede486 (2026-12-22).
     * Used strictly as a one-time sign-in migration fallback so existing devices are NEVER locked out.
     */
    private fun buildLegacyNodePassword(hardwareId: String): String {
        return "PassCode${hardwareId.lowercase()}!"
    }

    @JvmStatic
    fun buildNodePassword(context: android.content.Context, hardwareId: String): String {
        val vaultKey = "node_auth_secret_${hardwareId.lowercase()}"
        val vaultPrefs = com.jdroidx.jfindme.utils.SecureVault.getEncryptedPrefs(context)
        val existing = vaultPrefs.getString(vaultKey, null)
        if (!existing.isNullOrBlank()) return existing
        val bytes = ByteArray(24)
        java.security.SecureRandom().nextBytes(bytes)
        val generated = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP) + "!"
        vaultPrefs.edit().putString(vaultKey, generated).apply()
        return generated
    }

    @Deprecated("Use buildNodePassword(context, hardwareId) for CSPRNG vault-backed credentials")
    @JvmStatic
    fun buildNodePassword(hardwareId: String): String {
        val ctx = com.jdroidx.jfindme.JFindMeApplication.getContext()
        return if (ctx != null) buildNodePassword(ctx, hardwareId) else ""
    }

    // [Variables] auth, localHardwareId, email, vaultPass, legacyPass, onReady | [Constants] NODE_AUTH_COOLDOWN_MS | [Dependencies] FirebaseAuth, DeviceIdentityHelper, SecureVault, SystemLogger | [Integration Points] startHostPairingSession, requestJoinGroup, SplashActivity, MasterDataSyncSentinel, ProfileActivity
    @JvmStatic
    fun ensureNodeAuthReady(context: android.content.Context, onReady: (Boolean) -> Unit) {
        val auth = FirebaseAuth.getInstance()
        val existingUser = auth.currentUser
        if (existingUser != null && !existingUser.isAnonymous) {
            onReady(true)
            return
        }
        val now = System.currentTimeMillis()
        if (!isNodeAuthInFlight.compareAndSet(false, true)) {
            onReady(existingUser != null)
            return
        }
        val cooldownMs = com.jdroidx.jfindme.utils.RegistryManager.getNodeAuthCooldownSec(context) * 1000L
        if (now - lastNodeAuthAttemptMs < cooldownMs) {
            isNodeAuthInFlight.set(false)
            onReady(existingUser != null)
            return
        }
        lastNodeAuthAttemptMs = now

        val appContext = context.applicationContext
        val localHardwareId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(appContext)
        val email = buildNodeEmail(appContext, localHardwareId)
        val vaultKey = "node_auth_secret_${localHardwareId.lowercase()}"
        val vaultPrefs = com.jdroidx.jfindme.utils.SecureVault.getEncryptedPrefs(appContext)
        val vaultPass = buildNodePassword(appContext, localHardwareId)
        val legacyPass = buildLegacyNodePassword(localHardwareId)

        fun finish(ok: Boolean) {
            isNodeAuthInFlight.set(false)
            onReady(ok)
        }

        // Step 1: Attempt primary CSPRNG vault-backed credential
        auth.signInWithEmailAndPassword(email, vaultPass)
            .addOnSuccessListener {
                lastNodeAuthAttemptMs = 0L
                SystemLogger.i(TAG, "Node FirebaseAuth signed in via vault secret ($email)")
                finish(true)
            }
            .addOnFailureListener { vaultErr ->
                // Step 2: Seamless migration fallback for pre-5ede486 accounts still using legacy password
                attemptLegacyNodeSignInAndUpgrade(appContext, email, vaultPass, localHardwareId) { legacyOk, legacyErrMsg ->
                    if (legacyOk) {
                        lastNodeAuthAttemptMs = 0L
                        finish(true)
                    } else {
                        // Step 3: Only create account if genuinely new (neither vault nor legacy password worked)
                        auth.createUserWithEmailAndPassword(email, vaultPass)
                            .addOnSuccessListener {
                                lastNodeAuthAttemptMs = 0L
                                SystemLogger.i(TAG, "Node FirebaseAuth created new account ($email)")
                                finish(true)
                            }
                            .addOnFailureListener { createEx ->
                                SystemLogger.e(TAG, "Node FirebaseAuth failed ($email) [vault=${vaultErr.message} | legacy=$legacyErrMsg | create=${createEx.message}]")
                                finish(auth.currentUser != null)
                            }
                    }
                }
            }
    }

    /**
     * [Variables] auth, legacyPass, vaultKey, vaultPrefs | [Constants] None | [Dependencies] FirebaseAuth, SecureVault | [Integration Points] ensureNodeAuthReady, AuthViewModel.login
     * Shared SSOT legacy-password sign-in and CSPRNG vault upgrade helper (eliminates duplicate migration logic).
     */
    @JvmStatic
    fun attemptLegacyNodeSignInAndUpgrade(
        context: android.content.Context,
        email: String,
        targetPass: String,
        hardwareId: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val legacyPass = buildLegacyNodePassword(hardwareId)
        if (legacyPass == targetPass) {
            onComplete(false, "Legacy password matches target")
            return
        }
        val auth = FirebaseAuth.getInstance()
        val vaultKey = "node_auth_secret_${hardwareId.lowercase()}"
        val vaultPrefs = com.jdroidx.jfindme.utils.SecureVault.getEncryptedPrefs(context.applicationContext)

        auth.signInWithEmailAndPassword(email, legacyPass)
            .addOnSuccessListener { result ->
                SystemLogger.i(TAG, "Node FirebaseAuth recovered via legacy migration ($email). Upgrading password to vault secret...")
                val user = result.user
                if (user != null) {
                    user.updatePassword(targetPass)
                        .addOnSuccessListener {
                            vaultPrefs.edit().putString(vaultKey, targetPass).apply()
                            SystemLogger.i(TAG, "Node FirebaseAuth password upgraded to CSPRNG vault secret ($email)")
                        }
                        .addOnFailureListener { upgradeErr ->
                            vaultPrefs.edit().putString(vaultKey, legacyPass).apply()
                            SystemLogger.w(TAG, "Password upgrade deferred (keeping legacy in vault): ${upgradeErr.message}")
                        }
                }
                onComplete(true, null)
            }
            .addOnFailureListener { legacyErr ->
                onComplete(false, legacyErr.message)
            }
    }

    /**
     * 🔗 FIX #1: Removed 'assignedRoles' parameter — the role is negotiated AFTER the child knocks,
     * not at token-generation time. The old "AWAITING_ROLE" dead-write has been eliminated.
     * 🔗 FIX #4: Host listener now performs a fresh .get() server fetch when child knocks,
     * eliminating the Firebase local-cache race condition that caused child_role_preliminary to
     * arrive as null (defaulting to "Friends") before the write fully propagated.
     */
    fun startHostPairingSession(context: android.content.Context, onCodeGenerated: (Bitmap?, String) -> Unit, onChildRequestReceived: (String, String, String) -> Unit) {
        ensureNodeAuthReady(context) { authed ->
            if (!authed) {
                onCodeGenerated(null, "")
                return@ensureNodeAuthReady
            }
            val finalHostId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val inviteCode = generateSecureToken()
            activePairingCode = inviteCode

            val dbHelper = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
            val myDos = dbHelper.getLocalDossier(finalHostId)
            val dosName = myDos?.get("fullName")?.trim()
            val hostName = if (!dosName.isNullOrBlank() && !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(dosName, false)) {
                dosName
            } else {
                com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(context)
            }

            val payload = mapOf(
                "parentDeviceId" to finalHostId,
                "host_name"      to hostName,
                "childDeviceId"  to "",
                "status"         to "waiting"
            )

            var lastPendingChildId: String? = null
            pairingRequestsEndpoint.child(inviteCode).setValue(payload).addOnSuccessListener {
                val qr = constructQrGraphic(inviteCode)
                onCodeGenerated(qr, inviteCode)

                val hostListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val status  = snapshot.child("status").getValue(String::class.java)
                        val childId = snapshot.child("childDeviceId").getValue(String::class.java)

                        if (status == "pending" && !childId.isNullOrEmpty() && childId != lastPendingChildId) {
                            lastPendingChildId = childId
                            pairingRequestsEndpoint.child(inviteCode).get().addOnSuccessListener { freshSnap ->
                                val freshChildId   = freshSnap.child("childDeviceId").getValue(String::class.java) ?: ""
                                val childName      = freshSnap.child("child_name").getValue(String::class.java) ?: "Target"
                                val childRoleRaw   = freshSnap.child("child_role_preliminary").getValue(String::class.java)
                                val childRole      = if (!childRoleRaw.isNullOrBlank()) childRoleRaw else "Member"

                                if (freshChildId.isNotEmpty()) {
                                    SystemLogger.i(TAG, "Child Knock (Server-Fresh): $freshChildId ($childName) as $childRole")
                                    onChildRequestReceived(freshChildId, childName, childRole)
                                }
                            }.addOnFailureListener { ex ->
                                lastPendingChildId = null
                                SystemLogger.e(TAG, "Fresh fetch failed for knock: ${ex.message}")
                            }
                        } else if (status == "waiting") {
                            lastPendingChildId = null
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {
                        SystemLogger.e(TAG, "Host listener collapsed", error.toException())
                    }
                }
                activeHostListeners.put(inviteCode, hostListener)?.let { old ->
                    pairingRequestsEndpoint.child(inviteCode).removeEventListener(old)
                }
                pairingRequestsEndpoint.child(inviteCode).addValueEventListener(hostListener)
            }.addOnFailureListener {
                onCodeGenerated(null, "")
            }
        }
    }

    fun requestJoinGroup(context: android.content.Context, inviteCode: String, selectedRole: String, onStatusUpdate: (Boolean, String) -> Unit) {
        val now = System.currentTimeMillis()
        val failureRecord = getLockoutRecord(context, inviteCode)
        if (failureRecord.first >= MAX_PIN_FAILURES && (now - failureRecord.second) < PIN_LOCKOUT_MS) {
            val remainingMins = ((PIN_LOCKOUT_MS - (now - failureRecord.second)) / 60000L).coerceAtLeast(1)
            onStatusUpdate(false, "PIN temporarily locked due to failed attempts. Retry in $remainingMins mins.")
            return
        }

        ensureNodeAuthReady(context) { authed ->
            if (!authed) {
                onStatusUpdate(false, "Authentication required for cloud pairing. Please check network.")
                return@ensureNodeAuthReady
            }
            val finalChildId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val dbHelper = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
            val myDos = dbHelper.getLocalDossier(finalChildId)
            val dosChildName = myDos?.get("fullName")?.trim()
            val childName = if (!dosChildName.isNullOrBlank() && !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(dosChildName, false)) {
                dosChildName
            } else {
                com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(context)
            }

            pairingRequestsEndpoint.child(inviteCode).get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    clearPinFailure(context, inviteCode) // 🛡️ Reset attempt counter on authentic PIN entry
                    val status = snapshot.child("status").getValue(String::class.java)
                    val assignedChild = snapshot.child("childDeviceId").getValue(String::class.java) ?: ""

                    if (status == "waiting") {
                        pairingRequestsEndpoint.child(inviteCode).updateChildren(
                            mapOf(
                                "childDeviceId" to finalChildId,
                                "child_name" to childName,
                                "child_role_preliminary" to selectedRole,
                                "status" to "pending",
                                "qr_code" to inviteCode
                            )
                        ).addOnFailureListener { ex ->
                            SystemLogger.e(TAG, "Knock write failed for $inviteCode: ${ex.message}")
                            onStatusUpdate(false, "Handshake knock failed: ${ex.message ?: "Network/Permission error"}")
                        }
                    } else if (assignedChild != finalChildId && status != "waiting") {
                        onStatusUpdate(false, "Host is currently approving another device. Please retry in a moment.")
                        return@addOnSuccessListener
                    }

                    listenForAcceptance(context, inviteCode, finalChildId, onStatusUpdate)
                } else {
                    recordPinFailure(context, inviteCode)
                    val (curCount, _) = getLockoutRecord(context, inviteCode)
                    if (curCount >= MAX_PIN_FAILURES) {
                        onStatusUpdate(false, "Too many failed attempts ($curCount/$MAX_PIN_FAILURES). PIN locked for 15 mins.")
                    } else {
                        onStatusUpdate(false, "Invalid Code ($curCount/$MAX_PIN_FAILURES attempts).")
                    }
                }
            }.addOnFailureListener {
                onStatusUpdate(false, "Network Frame Error.")
            }
        }
    }

    fun approveHandshake(context: android.content.Context, inviteCode: String, childId: String, hostRole: String, childRole: String, onComplete: (Boolean) -> Unit) {
        if (inviteCode.isBlank() || approvingInviteCode == inviteCode) {
            return
        }
        approvingInviteCode = inviteCode
        val finalHostId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        val finalChildId = childId
        val dbHelper = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
        
        (context as? android.app.Activity)?.let {
            com.jdroidx.jfindme.utils.AngelLoader.show(it)
            com.jdroidx.jfindme.utils.AngelLoader.setStatus(it, "Finalizing Analytical Handshake...")
        }

        pairingRequestsEndpoint.child(inviteCode).get().addOnSuccessListener { handshakeSnap ->
            val rawChildName = handshakeSnap.child("child_name").getValue(String::class.java)
            val childName = if (!rawChildName.isNullOrBlank() && !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(rawChildName, false)) {
                rawChildName.trim()
            } else {
                rawChildName?.takeIf { it.isNotBlank() } ?: finalChildId
            }
            val rawHostName = handshakeSnap.child("host_name").getValue(String::class.java)
            val hostName = if (!rawHostName.isNullOrBlank() && !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(rawHostName, false)) {
                rawHostName.trim()
            } else {
                com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(context)
            }
            
            identitiesEndpoint.child(finalHostId).child("Identity").get().addOnSuccessListener { hostIdentitySnap ->
                val hostGroup = hostIdentitySnap.child("active_group").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: "GRP_$finalHostId"
                val now = System.currentTimeMillis()
                val cleanHostGroup = FirebaseComm.sanitizePathKey(hostGroup)
                val cleanHostId = FirebaseComm.sanitizePathKey(finalHostId)
                val cleanChildId = FirebaseComm.sanitizePathKey(finalChildId)
                val cleanInviteCode = FirebaseComm.sanitizePathKey(inviteCode)

                // 🛡️ SSOT Role-Option Data Isolation: Compute least-privilege bitmask from chosen roles
                val hostToChildMask = com.jdroidx.jfindme.engine.security.PrivacyEngine.resolveDefaultPermissionsMaskForRole(childRole, context)
                val childToHostMask = com.jdroidx.jfindme.engine.security.PrivacyEngine.resolveDefaultPermissionsMaskForRole(hostRole, context)
                val hostToChildMaskHex = com.jdroidx.jfindme.engine.security.PrivacyEngine.formatPermissionsMask(hostToChildMask)
                val childToHostMaskHex = com.jdroidx.jfindme.engine.security.PrivacyEngine.formatPermissionsMask(childToHostMask)
                val isFriendLink = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(childRole) ||
                    com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(hostRole)
                val scopeLabel = if (isFriendLink) "DIRECT_PAIR_ONLY" else "CIRCLE"

                val updates = mutableMapOf<String, Any?>()

                // 1. TIER 3: Relationship Bridge - Unified `devices/` Structure + Host Pointer
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/group_info/host_device_id"] = cleanHostId
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/group_info/group_name"] = "Primary Circle"
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/group_info/created_at"] = now

                // Host Unified Device Node
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/identity/name"] = hostName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/identity/full_name"] = hostName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/membership/role"] = hostRole
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/membership/permissions_mask"] = childToHostMaskHex
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/membership/scope"] = scopeLabel
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/membership/status"] = "Active"
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/membership/ts_updated"] = now
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanHostId/paired_with/$cleanChildId"] = true

                // Child Unified Device Node
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/identity/name"] = childName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/identity/full_name"] = childName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/membership/role"] = childRole
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/membership/permissions_mask"] = hostToChildMaskHex
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/membership/scope"] = scopeLabel
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/membership/status"] = "Active"
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/membership/ts_joined"] = now
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/devices/$cleanChildId/paired_with/$cleanHostId"] = true

                // Legacy Redundancy for backwards compatibility (include names & permissions_mask)
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanHostId/role"] = hostRole
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanHostId/permissions_mask"] = childToHostMaskHex
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanHostId/name"] = hostName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanHostId/display_name"] = hostName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanHostId/ts_updated"] = now
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/role"] = childRole
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/permissions_mask"] = hostToChildMaskHex
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/scope"] = scopeLabel
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/name"] = childName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/display_name"] = childName
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/members/$cleanChildId/ts_joined"] = now

                // Reciprocal P2P Direct Pairing authorization
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/direct_pairs/$cleanHostId/$cleanChildId"] = true
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/direct_pairs/$cleanChildId/$cleanHostId"] = true

                // 🧬 V68.0 Device-Centric Relationships Sub-Group Mesh (Host own node in coreUpdates; Child node in bestEffortUpdates)
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/relationships/$cleanChildId"] = mapOf(
                    "role" to childRole,
                    "name" to childName,
                    "group" to cleanHostGroup,
                    "permissions_mask" to hostToChildMaskHex,
                    "scope" to scopeLabel,
                    "linked_at" to FirebaseComm.getForensicTimestamp(now)
                )

                // Redundancy: Update Host Profile Node
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/profile/role_title"] = hostRole
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/profile/name"] = hostName
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/profile/fullName"] = hostName
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/profile/userName"] = hostName
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/last_sync"] = FirebaseComm.getForensicTimestamp(now)

                // 3. TIER 1: Host Identity Alignment
                val existingHostCsv = hostIdentitySnap.child("valid_linked_agents").getValue(String::class.java) ?: ""
                val hostLinkedSet = existingHostCsv.split(",", ";", "|").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toMutableSet()
                hostLinkedSet.add(cleanChildId)
                try { hostLinkedSet.addAll(dbHelper.getConnectedDeviceIds(cleanHostId)) } catch (_: Exception) {}
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/Identity/valid_linked_agents"] = hostLinkedSet.joinToString(",")
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/Identity/active_group"] = cleanHostGroup
                updates["${FirebaseComm.NODE_DEVICES}/$cleanHostId/profile/active_group"] = cleanHostGroup

                // 4. Release Handshake Lock
                updates["${FirebaseComm.NODE_PAIRING}/$cleanInviteCode/status"] = "approved"
                updates["${FirebaseComm.NODE_PAIRING}/$cleanInviteCode/host_id"] = cleanHostId
                updates["${FirebaseComm.NODE_PAIRING}/$cleanInviteCode/final_host_role"] = hostRole
                updates["${FirebaseComm.NODE_PAIRING}/$cleanInviteCode/final_child_role"] = childRole
                updates["${FirebaseComm.NODE_PAIRING}/$cleanInviteCode/active_group"] = cleanHostGroup
                // 5. Trigger Real-time Roster Signal
                updates["${FirebaseComm.NODE_RELATIONSHIPS}/$cleanHostGroup/signals/refresh_roster"] = now

                FirebaseComm.database.reference.updateChildren(updates).addOnSuccessListener {
                    // Best-effort cross-device / inverse index writes (non-blocking so strict per-uid rules never abort handshake)
                    val childLinkedSet = mutableSetOf(cleanHostId)
                    try { childLinkedSet.addAll(dbHelper.getConnectedDeviceIds(cleanChildId)) } catch (_: Exception) {}
                    val crossUpdates = mutableMapOf<String, Any?>(
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/relationships/$cleanHostId" to mapOf(
                            "role" to hostRole,
                            "name" to hostName,
                            "group" to cleanHostGroup,
                            "permissions_mask" to childToHostMaskHex,
                            "scope" to scopeLabel,
                            "linked_at" to FirebaseComm.getForensicTimestamp(now)
                        ),
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/Identity/valid_linked_agents" to childLinkedSet.joinToString(","),
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/profile/name" to childName,
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/profile/fullName" to childName,
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/profile/userName" to childName,
                        "${FirebaseComm.NODE_DEVICES}/$cleanChildId/last_sync" to FirebaseComm.getForensicTimestamp(now),
                        "users/$cleanHostId/joined_circles/$cleanHostGroup" to true
                    )
                    if (!isFriendLink) {
                        crossUpdates["${FirebaseComm.NODE_DEVICES}/$cleanChildId/Identity/active_group"] = cleanHostGroup
                        crossUpdates["${FirebaseComm.NODE_DEVICES}/$cleanChildId/profile/active_group"] = cleanHostGroup
                        crossUpdates["users/$cleanChildId/joined_circles/$cleanHostGroup"] = true
                    }
                    FirebaseComm.database.reference.updateChildren(crossUpdates).addOnFailureListener { crossEx ->
                        SystemLogger.w(TAG, "Non-fatal cross-device mirror deferred to child self-sync: ${crossEx.message}")
                    }
                    approvingInviteCode = null
                    try {
                        // 🛡️ Revive previously unlinked/decommissioned node before saveRosterNode (Anti-Zombie bypass for explicit re-pair)
                        dbHelper.reviveRosterNode(finalChildId, cleanHostGroup)
                        dbHelper.appendValidLinkedAgent(finalHostId, finalChildId)
                        dbHelper.appendValidLinkedAgent(finalChildId, finalHostId)
                        com.jdroidx.jfindme.utils.RegistryManager.upsertRelativeRole(context, finalHostId, finalChildId, childRole)

                        val isChildFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(childRole)
                        val vRoster = android.content.ContentValues().apply {
                            put(com.jdroidx.jfindme.data.local.DatabaseHelper.COL_UID_1, finalChildId)
                            put("fullName", childName)
                            put("role_type", childRole)
                            put("st_session_state", "Analytical Sync Success")
                            put("is_admin", 0)
                            put("is_friend", if (isChildFriend) 1 else 0)
                            put("owner_name", hostName)
                            put("qr_code_ref", inviteCode)
                            put("group_id", cleanHostGroup)
                            put(com.jdroidx.jfindme.data.local.DatabaseHelper.COL_PERMISSIONS_MASK, hostToChildMaskHex)
                        }
                        dbHelper.saveRosterNode(vRoster)
                        dbHelper.logDevicePairing(finalHostId, hostName, null, finalChildId, childName, null, childRole, cleanHostGroup)
                    } catch (ex: Exception) {
                        SystemLogger.w(TAG, "approveHandshake local DB post-sync warning: ${ex.message}")
                    }

                    activeHostListeners.remove(inviteCode)?.let { listener ->
                        pairingRequestsEndpoint.child(inviteCode).removeEventListener(listener)
                    }
                    activeHostListeners.remove(cleanInviteCode)?.let { listener ->
                        pairingRequestsEndpoint.child(cleanInviteCode).removeEventListener(listener)
                    }
                    (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                    onComplete(true)
                    // 🛡️ Multi-Device Fleet Attachment (BR6): Reset knock state only for non-Friend Circle sessions;
                    // Friends (DIRECT_PAIR_ONLY) close the session cleanly so the host never re-enters an approval loop.
                    if (!isFriendLink) {
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            if (activePairingCode == inviteCode) {
                                val resetPayload = mapOf(
                                    "status" to "waiting",
                                    "childDeviceId" to "",
                                    "child_name" to "",
                                    "child_role_preliminary" to ""
                                )
                                pairingRequestsEndpoint.child(inviteCode).updateChildren(resetPayload)
                            }
                        }, 8000L)
                    }
                }.addOnFailureListener { ex ->
                    approvingInviteCode = null
                    SystemLogger.e(TAG, "approveHandshake Firebase updateChildren failed: ${ex.message}")
                    (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                    onComplete(false) 
                }
            }.addOnFailureListener { ex ->
                approvingInviteCode = null
                SystemLogger.e(TAG, "approveHandshake Identity fetch failed: ${ex.message}")
                (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                onComplete(false)
            }
        }.addOnFailureListener { ex ->
            approvingInviteCode = null
            SystemLogger.e(TAG, "approveHandshake pairing_requests fetch failed: ${ex.message}")
            (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
            onComplete(false)
        }
    }

    fun rejectHandshake(inviteCode: String) {
        pairingRequestsEndpoint.child(inviteCode).child("status").setValue("rejected")
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (activePairingCode == inviteCode) {
                val resetPayload = mapOf(
                    "status" to "waiting",
                    "childDeviceId" to "",
                    "child_name" to "",
                    "child_role_preliminary" to ""
                )
                pairingRequestsEndpoint.child(inviteCode).updateChildren(resetPayload)
            }
        }, 2000)
    }

    private fun listenForAcceptance(context: android.content.Context, inviteCode: String, finalChildId: String, onStatusUpdate: (Boolean, String) -> Unit) {
        var lastNotifiedStatus: String? = null
        val timeoutHandler = android.os.Handler(android.os.Looper.getMainLooper())
        lateinit var acceptanceListener: ValueEventListener
        val timeoutRunnable = Runnable {
            pairingRequestsEndpoint.child(inviteCode).removeEventListener(acceptanceListener)
            (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
            onStatusUpdate(false, "Handshake timed out waiting for Host approval.")
        }
        timeoutHandler.postDelayed(timeoutRunnable, 45000L)

        acceptanceListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    onStatusUpdate(false, "Handshake Session Expired.")
                    pairingRequestsEndpoint.child(inviteCode).removeEventListener(this)
                    return
                }

                val status = snapshot.child("status").getValue(String::class.java)
                val assignedChild = snapshot.child("childDeviceId").getValue(String::class.java) ?: ""

                if (assignedChild.isNotEmpty() && assignedChild != finalChildId) return 
                if (status == lastNotifiedStatus) return
                lastNotifiedStatus = status

                when (status) {
                    "pending" -> onStatusUpdate(true, "PENDING_HANDSHAKE")
                    "approved" -> {
                        (context as? android.app.Activity)?.let {
                            com.jdroidx.jfindme.utils.AngelLoader.show(it)
                            com.jdroidx.jfindme.utils.AngelLoader.setStatus(it, "Receiving Forensic Metadata...")
                        }

                        val hostId        = snapshot.child("host_id").getValue(String::class.java) ?: ""
                        val hostName      = snapshot.child("host_name").getValue(String::class.java) ?: "Admin"
                        val qrCode        = snapshot.child("qr_code").getValue(String::class.java) ?: inviteCode
                        val finalChildRole = snapshot.child("final_child_role").getValue(String::class.java) ?: "Member"
                        val finalHostRole  = snapshot.child("final_host_role").getValue(String::class.java) ?: "Guardian"
                        val activeGroup    = snapshot.child("active_group").getValue(String::class.java) ?: ""

                        // 🔗 FIX #3: Device B evaluates isFriend from its OWN role (finalChildRole) via PrivacyEngine SSOT
                        val isFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalChildRole)

                        if (hostId.isNotEmpty()) {
                            val isHostFriend = finalHostRole.equals("Friends", ignoreCase = true) || finalHostRole.equals("Friend", ignoreCase = true)
                            val effectiveGroup = if (activeGroup.isNotEmpty() && activeGroup != "DEFAULT_GROUP") {
                                activeGroup
                            } else {
                                com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                            }
                            val localDb = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context)
                            // 🛡️ Revive previously unlinked/decommissioned host & self nodes before saveRosterNode
                            localDb.reviveRosterNode(hostId, effectiveGroup)
                            localDb.reviveRosterNode(finalChildId, effectiveGroup)
                            localDb.appendValidLinkedAgent(finalChildId, hostId)
                            com.jdroidx.jfindme.utils.RegistryManager.upsertRelativeRole(context, finalChildId, hostId, finalHostRole)

                            val childToHostMaskHex = com.jdroidx.jfindme.engine.security.PrivacyEngine.formatPermissionsMask(
                                com.jdroidx.jfindme.engine.security.PrivacyEngine.resolveDefaultPermissionsMaskForRole(finalHostRole, context)
                            )
                            val scopeLabel = if (com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalChildRole) ||
                                com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalHostRole)) "DIRECT_PAIR_ONLY" else "CIRCLE"

                            val vRoster = android.content.ContentValues().apply {
                                put(com.jdroidx.jfindme.data.local.DatabaseHelper.COL_UID_1, hostId)
                                put("fullName", hostName)
                                put("role_type", finalHostRole)
                                put("st_session_state", "P2P SYNC COMPLETED")
                                put("is_admin", if (isHostFriend) 0 else 1)
                                put("is_friend", if (isHostFriend) 1 else 0)
                                put("owner_name", hostName)
                                put("qr_code_ref", qrCode)
                                put("group_id", effectiveGroup)
                                put(com.jdroidx.jfindme.data.local.DatabaseHelper.COL_PERMISSIONS_MASK, childToHostMaskHex)
                            }
                            localDb.saveRosterNode(vRoster)
                            
                            val myChildName = snapshot.child("child_name").getValue(String::class.java) ?: "Target"
                            localDb.logDevicePairing(
                                hostId, hostName, null, finalChildId, myChildName, null, finalHostRole, effectiveGroup
                            )

                            val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                            val selfUid = prefs.getString("agent_id", null)?.takeIf { it.isNotBlank() } ?: finalChildId

                            if (selfUid.isNotEmpty()) {
                                val isFriendSelfRole = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalChildRole)
                                localDb.updateCitizenRole(
                                    selfUid,
                                    if (isFriendSelfRole) "None" else finalChildRole,
                                    if (isFriendSelfRole) finalChildRole else "None",
                                    isFriendSelfRole,
                                    effectiveGroup
                                )
                            }

                            val isFriendSelf = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalChildRole) ||
                                com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(finalHostRole)
                            if (effectiveGroup.isNotEmpty()) {
                                if (!isFriendSelf) {
                                    com.jdroidx.jfindme.utils.RegistryManager.setActiveGroup(context, effectiveGroup)
                                }
                                // Child self-syncs its own Firebase Identity, profile, and relationship nodes
                                val cleanChild = FirebaseComm.sanitizePathKey(finalChildId)
                                val cleanHost = FirebaseComm.sanitizePathKey(hostId)
                                val cleanGrp = FirebaseComm.sanitizePathKey(effectiveGroup)
                                val ownGrp = FirebaseComm.sanitizePathKey(com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context))
                                val linkedSet = mutableSetOf(cleanHost)
                                try { linkedSet.addAll(localDb.getConnectedDeviceIds(cleanChild)) } catch (_: Exception) {}
                                val selfSync = mutableMapOf<String, Any?>(
                                    "${FirebaseComm.NODE_DEVICES}/$cleanChild/Identity/valid_linked_agents" to linkedSet.joinToString(","),
                                    "${FirebaseComm.NODE_DEVICES}/$cleanChild/profile/role_title" to finalChildRole,
                                    "${FirebaseComm.NODE_DEVICES}/$cleanChild/relationships/$cleanHost" to mapOf(
                                        "role" to finalHostRole,
                                        "name" to hostName,
                                        "group" to cleanGrp,
                                        "permissions_mask" to childToHostMaskHex,
                                        "scope" to scopeLabel,
                                        "linked_at" to FirebaseComm.getForensicTimestamp(System.currentTimeMillis())
                                    )
                                )
                                if (!isFriendSelf) {
                                    selfSync["${FirebaseComm.NODE_DEVICES}/$cleanChild/Identity/active_group"] = cleanGrp
                                    selfSync["${FirebaseComm.NODE_DEVICES}/$cleanChild/profile/active_group"] = cleanGrp
                                } else if (ownGrp.isNotEmpty()) {
                                    selfSync["${FirebaseComm.NODE_DEVICES}/$cleanChild/Identity/active_group"] = ownGrp
                                    selfSync["${FirebaseComm.NODE_DEVICES}/$cleanChild/profile/active_group"] = ownGrp
                                }
                                FirebaseComm.database.reference.updateChildren(selfSync)
                            }
                        }
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                        onStatusUpdate(true, "FULLY_SYNCED")
                        pairingRequestsEndpoint.child(inviteCode).removeEventListener(this)
                    }
                    "rejected" -> {
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                        onStatusUpdate(false, "Parent Rejected Link.")
                        pairingRequestsEndpoint.child(inviteCode).removeEventListener(this)
                    }
                }
            }
            override fun onCancelled(error: DatabaseError) {
                timeoutHandler.removeCallbacks(timeoutRunnable)
                (context as? android.app.Activity)?.let { com.jdroidx.jfindme.utils.AngelLoader.hide(it) }
                onStatusUpdate(false, "Cloud Hub collapsed: ${error.message}")
            }
        }
        pairingRequestsEndpoint.child(inviteCode).addValueEventListener(acceptanceListener)
    }

    fun cancelActiveSession() {
        val code = activePairingCode
        if (code != null) {
            clearSession(code)
        }
    }

    private fun clearSession(code: String) {
        activeHostListeners.remove(code)?.let { listener ->
            pairingRequestsEndpoint.child(code).removeEventListener(listener)
        }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            pairingRequestsEndpoint.child(code).removeValue()
        }, 3500)
        if (activePairingCode == code) activePairingCode = null
    }

    fun getDeviceId(context: android.content.Context): String {
        return com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
    }

    private fun generateSecureToken(): String {
        val allowedChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = java.security.SecureRandom()
        return (1..6).map { allowedChars[rng.nextInt(allowedChars.length)] }.joinToString("")
    }

    private fun constructQrGraphic(payloadText: String): Bitmap? {
        return try {
            val size = 512
            val bitMatrix = QRCodeWriter().encode(payloadText, BarcodeFormat.QR_CODE, size, size)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
            for (x in 0 until size) {
                for (y in 0 until size) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) { null }
    }
}
