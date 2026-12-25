package com.jdroidx.jfindme.engine.security

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * CORE RESPONSIBILITY: (🔐 10. PRIVACY CONTROLS)
 * Overrides the Multiplayer Visibility Query Engine physically blocking other users
 * from rendering the device's avatar based on strict Ghost-Mode and Friends-Only algorithms.
 */
object PrivacyEngine {
    
    private const val TAG = "AvatarPrivacyEngine"
    private const val PREF_NAME = "JFindMe_Privacy_Matrix"
    
    // Privacy Data Models
    enum class VisibilityMode {
        PUBLIC,         // Everyone in a 300m radius gets GPS packets
        FRIENDS_ONLY,   // Only users in your pre-approved FriendsList sub-collection
        GHOST_MODE      // Total invisibility to everything including APIs
    }

    enum class PrivacyTier {
        PRECISE,        // Exact GPS pinpoint (Guardians)
        FUZZY,          // Algorithmic neighborhood jitter (~500-1200m)
        FROZEN          // Ghost mode - locks to last known fixed location
    }

    /**
     * Apply circular mathematical perturbation to latitude and longitude.
     * Offset is deterministic within a 30-minute window to avoid wild jumping while concealing exact residential address.
     */
    @JvmStatic
    fun applyFuzzyPerturbation(lat: Double, lng: Double, radiusMeters: Double = 800.0): Pair<Double, Double> {
        val timeBucket = System.currentTimeMillis() / (1000 * 60 * 30) // 30-minute steady bucket
        val seed = ((lat * 10000).toLong() xor (lng * 10000).toLong() xor timeBucket)
        val rng = java.util.Random(seed)
        
        val angle = rng.nextDouble() * 2.0 * Math.PI
        val distanceMeters = 250.0 + rng.nextDouble() * (radiusMeters - 250.0)
        
        val deltaLat = (distanceMeters * Math.cos(angle)) / 111320.0
        val deltaLng = (distanceMeters * Math.sin(angle)) / (111320.0 * Math.cos(Math.toRadians(lat)))
        
        return Pair(lat + deltaLat, lng + deltaLng)
    }

    @JvmStatic
    fun getPrivacyTier(context: Context): PrivacyTier {
        // [Variables] acl, prefs, tierStr | [Constants] PREF_NAME | [Dependencies] ProfileAclDossier | [Integration Points] TrackingService, LocationEngine
        val acl = com.jdroidx.jfindme.data.model.ProfileAclDossier.loadFromLocal(context)
        if (!acl.liveTrackingEnabled && !acl.isAdminOverride) {
            return PrivacyTier.FROZEN
        }

        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val tierStr = prefs.getString("privacy_tier", PrivacyTier.PRECISE.name) ?: PrivacyTier.PRECISE.name
        return try {
            PrivacyTier.valueOf(tierStr)
        } catch (e: Exception) {
            PrivacyTier.PRECISE
        }
    }

    @JvmStatic
    fun setPrivacyTier(context: Context, tier: PrivacyTier) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("privacy_tier", tier.name).apply()
        SystemLogger.i(TAG, "Privacy Tier changed to: ${tier.name}")
    }
    
    // Network Hook
    private val liveStateEndpoint = FirebaseDatabase.getInstance().reference.child("live_state")

    /**
     * Toggles physical DB rules mapping Android natively to Firebase's Live Sync Broadcasts.
     * Use Case: User wants to walk around the Map tracking their kids, but doesn't want strangers seeing their 3D Avatar!
     */
    fun updateVisibilityMatrix(context: Context, newMode: VisibilityMode) {
        val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        
        // Save locally so the app boots instantly recalling your preference
        prefs.edit().putString("current_visibility", newMode.name).apply()
        
        SystemLogger.i(TAG, "Privacy Override Activated. Shifting Live Sync to: ${newMode.name}")
        
        // 🔐 Lock the Backend System Immediately
        val userID = FirebaseAuth.getInstance().currentUser?.uid ?: run {
            SystemLogger.w(TAG, "Skipping cloud visibility sync: unauthenticated session.")
            return
        }
        val securityPayload = mutableMapOf<String, Any?>()
        
        when (newMode) {
            VisibilityMode.PUBLIC -> {
                securityPayload["visibility_flag"] = "ALL"
            }
            VisibilityMode.FRIENDS_ONLY -> {
                securityPayload["visibility_flag"] = "FRIENDS"
            }
            VisibilityMode.GHOST_MODE -> {
                // Instantly zero out your GPS vector from the live map!
                // Unity will immediately Despawn () you on every other phone watching you.
                securityPayload["visibility_flag"] = "HIDDEN"
                securityPayload["position"] = null 
                securityPayload["animation_state"] = null
            }
        }
        
        // Execute Partial Lock!
        liveStateEndpoint.child(userID).updateChildren(securityPayload)
            .addOnSuccessListener {
                SystemLogger.d(TAG, "Multiplayer Grid updated with new Privacy Handshake.")
            }
            .addOnFailureListener {
                SystemLogger.e(TAG, "Failed locking Privacy Map on Firebase Server!", it)
            }
    }

    /**
     * Synchronous Local Memory Read mapping User Permissions.
     */
    fun isGhostModeActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString("current_visibility", VisibilityMode.PUBLIC.name)
        return mode == VisibilityMode.GHOST_MODE.name
    }

    // 🛡️ SSOT Pairwise Role-Option Permission Bitmask Constants (0x01=GPS, 0x02=History, 0x04=Siren, 0x08=Geofence)
    const val PERM_GPS = 0x01
    const val PERM_HISTORY = 0x02
    const val PERM_SIREN = 0x04
    const val PERM_GEOFENCE = 0x08
    const val PERM_ALL_FAMILY = PERM_GPS or PERM_HISTORY or PERM_SIREN or PERM_GEOFENCE
    const val PERM_ADMIN = 0xFF

    /**
     * [Variables] roleNorm | [Constants] PERM_GPS, PERM_GEOFENCE, PERM_ALL_FAMILY | [Dependencies] None | [Integration Points] FirebasePairingManager, PairingRepository, LocalPairingManager, LocationRepository
     * SSOT Role-to-Permission-Mask resolver: enforces least-privilege sharing based on the chosen pairing option.
     */
    @JvmStatic
    @JvmOverloads
    fun resolveDefaultPermissionsMaskForRole(role: String?, context: Context? = null): Int {
        val roleNorm = role?.trim()?.lowercase(java.util.Locale.US) ?: ""
        return when {
            roleNorm.contains("close friend") -> PERM_GPS or PERM_HISTORY
            roleNorm.contains("friend") || roleNorm.contains("guest") || roleNorm.contains("temp") ||
                roleNorm.contains("colleague") || roleNorm.contains("peer") || roleNorm.contains("neighbor") -> {
                if (context != null) {
                    val configured = com.jdroidx.jfindme.utils.RegistryManager.getFriendDefaultPermMask(context)
                    parsePermissionsMask(configured, role)
                } else PERM_GPS
            }
            roleNorm.contains("child") || roleNorm.contains("kid") || roleNorm.contains("dependent") -> PERM_GPS or PERM_GEOFENCE
            roleNorm.contains("spouse") || roleNorm.contains("partner") || roleNorm.contains("guardian") ||
                roleNorm.contains("parent") || roleNorm.contains("owner") || roleNorm.contains("admin") ||
                roleNorm.contains("family") || roleNorm.contains("elder") -> PERM_ALL_FAMILY
            else -> PERM_GPS
        }
    }

    @JvmStatic
    fun isFriendOrRestrictedRole(role: String?): Boolean {
        val roleNorm = role?.trim()?.lowercase(java.util.Locale.US) ?: ""
        return roleNorm.contains("friend") ||
            roleNorm.contains("guest") ||
            roleNorm.contains("temp") ||
            roleNorm.contains("colleague") ||
            roleNorm.contains("peer") ||
            roleNorm.contains("neighbor") ||
            roleNorm.contains("acquaintance")
    }

    @JvmStatic
    fun formatPermissionsMask(mask: Int): String = String.format(java.util.Locale.US, "0x%02X", mask)

    @JvmStatic
    @JvmOverloads
    fun parsePermissionsMask(raw: Any?, fallbackRole: String? = null, context: Context? = null): Int {
        val str = raw?.toString()?.trim()
        if (!str.isNullOrEmpty()) {
            try {
                return if (str.startsWith("0x", ignoreCase = true)) {
                    str.substring(2).toInt(16)
                } else {
                    str.toInt()
                }
            } catch (_: Exception) {}
        }
        return resolveDefaultPermissionsMaskForRole(fallbackRole, context)
    }

    /**
     * [Variables] cleanPeerId, selfId, db, members, match, effectiveMask | [Constants] PERM_GPS | [Dependencies] DeviceIdentityHelper, RegistryManager, DeviceRepository | [Integration Points] LocationRepository, MasterDataSyncSentinel
     * Verifies both active pairwise membership AND that the peer's granted permissions_mask permits the requested capability bit.
     */
    @JvmStatic
    fun isCapabilityAllowedForPeer(context: Context, peerAgentId: String?, requiredBit: Int): Boolean {
        if (peerAgentId.isNullOrBlank()) return false
        val cleanPeerId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(peerAgentId)
        val selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        if (cleanPeerId == selfId) return true
        if (com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPeerId)) return false

        val db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context)
        if (db.isDeviceDeleted(cleanPeerId) || db.isDeviceDeleted(peerAgentId)) return false

        val activeGroup = com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
        val strictScope = com.jdroidx.jfindme.utils.RegistryManager.isStrictRosterScopeEnabled(context)
        val groupRoster = db.getOfflineRoster(activeGroup)
        val roster = if (groupRoster.isNotEmpty() || strictScope) groupRoster else db.getOfflineRoster(null)
        val findPeerInRoster: (List<Map<String, Any>>) -> Map<String, Any>? = { rows ->
            rows.firstOrNull { row ->
                val rowU1 = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(row["uid_1"]?.toString())
                val rowU2 = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(row["uid_2"]?.toString())
                val rowConn = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(row["connected_id"]?.toString())
                rowU1 == cleanPeerId || rowU2 == cleanPeerId || rowConn == cleanPeerId
            }
        }
        val match = findPeerInRoster(roster) ?: run {
            val isDirectlyConnected = !strictScope || (selfId.isNotBlank() && db.getConnectedDeviceIds(selfId).any {
                com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(it) == cleanPeerId
            })
            if (isDirectlyConnected) findPeerInRoster(db.getOfflineRoster(null)) else null
        } ?: return false

        val status = match["status"]?.toString() ?: ""
        if (status.equals("DELETED", true) || status.equals("UNLINKED", true) || status.equals("ARCHIVED_GHOST", true)) return false

        val role = match["role_type"]?.toString() ?: match["role"]?.toString()
        val effectiveMask = parsePermissionsMask(match["permissions_mask"], role)
        return (effectiveMask and requiredBit) == requiredBit
    }

    /**
     * [Variables] roleNorm | [Constants] None | [Dependencies] None | [Integration Points] TrackingService, GeofenceNotificationViewModel, NotifViewModel
     * SSOT check for Guardian/Host/Admin/Parent role privileges.
     */
    @JvmStatic
    fun isGuardianOrHostRole(role: String?): Boolean {
        val roleNorm = role?.trim()?.lowercase(java.util.Locale.US) ?: ""
        return roleNorm.contains("guardian") ||
            roleNorm.contains("parent") ||
            roleNorm.contains("owner") ||
            roleNorm.contains("admin") ||
            roleNorm.contains("host") ||
            roleNorm.contains("spouse") ||
            roleNorm.contains("partner") ||
            roleNorm.contains("elder")
    }

    /**
     * [Variables] norm | [Constants] None | [Dependencies] None | [Integration Points] GeofenceViewModel, TrackingService, GeofenceBroadcastReceiver, GeofenceActivity, PrivacyEngine
     * SSOT check for wildcard SafeZone assignment labels.
     */
    @JvmStatic
    fun isWildcardSafeZoneTarget(raw: String?): Boolean {
        val norm = raw?.trim()?.uppercase(java.util.Locale.US) ?: ""
        return norm == "*" ||
            norm == "ALL CONNECTED DEVICES" ||
            norm == "ALL FAMILY SAFEZONE DEVICES" ||
            norm == "ALL PAIRED DEVICES"
    }

    /**
     * [Variables] cleanSelf, cleanCreator, cleanZoneId, isWildcard, isDirectTarget | [Constants] PERM_GEOFENCE | [Dependencies] DeviceIdentityHelper, DeviceRepository | [Integration Points] TrackingService, GeofenceNotificationViewModel, NotifViewModel, MapViewModel
     * SSOT Role & SafeZone Scope Gate: enforces Strict Role Mask + explicit SafeZone connection isolation.
     */
    @JvmStatic
    fun canAccessSafeZoneNode(
        context: Context,
        selfAgentId: String,
        creatorAgentId: String,
        zoneId: String,
        targetCsv: String,
        hasSelfInConnectedDevices: Boolean
    ): Boolean {
        val cleanSelf = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(selfAgentId)
        val cleanCreator = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(creatorAgentId)
        if (cleanSelf.isBlank()) return false
        if (cleanCreator == cleanSelf) return true
        if (hasSelfInConnectedDevices && isCapabilityAllowedForPeer(context, cleanCreator, PERM_GEOFENCE)) return true

        val trimmedTarget = targetCsv.trim()
        val tokens = trimmedTarget.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val isDirectTarget = tokens
            .map { com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(it) }
            .any { it.isNotBlank() && it == cleanSelf }
        if (isDirectTarget) return true

        val isWildcard = isWildcardSafeZoneTarget(trimmedTarget) || tokens.any { isWildcardSafeZoneTarget(it) }
        if (isWildcard) {
            return isCapabilityAllowedForPeer(context, cleanCreator, PERM_GEOFENCE)
        }

        // Only fall back to local cache when cloud targetCsv was omitted; if targetCsv explicitly named others, revoke access
        if (trimmedTarget.isBlank() && zoneId.isNotBlank() && isCapabilityAllowedForPeer(context, cleanCreator, PERM_GEOFENCE)) {
            val localZone = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(context).getSafeZoneById(zoneId)
            if (localZone != null) return true
        }
        return false
    }
}
