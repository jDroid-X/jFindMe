package com.jdroidx.jfindme.engine.roster

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.engine.security.PrivacyEngine
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.DevicePresentationResolver
import com.jdroidx.jfindme.utils.RegistryManager

/**
 * ConnectedDeviceCatalog — Single Source of Truth (OOPS MVC) for resolving,
 * permission-filtering, and category-grouping connected devices across ALL
 * screens, popups, dialogs, and selectors (Family & Friends, SafeZone,
 * Emergency Siren, History, ButterflyPoint, Map).
 */
data class ConnectedDeviceItem(
    val uid: String,
    val displayName: String,
    val roleTitle: String,
    val avatarId: String,
    val category: String,
    val categoryLabel: String,
    val permissionsMask: Int,
    val isFriend: Boolean,
    val isAdmin: Boolean
)

object ConnectedDeviceCatalog {

    const val CAT_CHILD = "DEPENDENT_CHILD"
    const val CAT_GUARDIAN = "GUARDIAN"
    const val CAT_PARENTS = "PARENTS"
    const val CAT_SPOUSE = "SPOUSE"
    const val CAT_FAMILY_MEMBER = "FAMILY_MEMBER"
    const val CAT_FRIEND = "FRIEND"

    @JvmStatic
    @JvmOverloads
    fun classifyCategory(role: String, isAdmin: Boolean = false, isFriend: Boolean = false): String {
        val upper = role.uppercase()
        return when {
            isFriend || PrivacyEngine.isFriendOrRestrictedRole(role) -> CAT_FRIEND
            upper.contains("SPOUSE") || upper.contains("WIFE") || upper.contains("HUSBAND") || upper.contains("PARTNER") -> CAT_SPOUSE
            upper.contains("CHILD") || upper.contains("WARD") || upper.contains("SON") || upper.contains("DAUGHTER") || upper.contains("DEPENDENT") || upper.contains("KID") -> CAT_CHILD
            upper.contains("FATHER") || upper.contains("MOTHER") || upper.contains("PARENT") -> CAT_PARENTS
            upper.contains("CO_GUARDIAN") || upper.contains("CO-GUARDIAN") || upper.contains("GUARDIAN") || upper.contains("CAREGIVER") || upper.contains("SUPERVISOR") || upper.contains("ADMIN") || isAdmin -> CAT_GUARDIAN
            upper.contains("FAMILY") || upper.contains("RELATIVE") || upper.contains("SIBLING") || upper.contains("BROTHER") || upper.contains("SISTER") -> CAT_FAMILY_MEMBER
            else -> CAT_FRIEND
        }
    }

    @JvmStatic
    fun getCategoryDisplayTitle(category: String): String {
        return when (category) {
            CAT_PARENTS -> "👨‍👩‍👧 PARENTS (FATHER & MOTHER)"
            CAT_SPOUSE -> "💍 SPOUSE (HUSBAND / WIFE)"
            CAT_CHILD -> "🧸 CHILDREN (SON / DAUGHTER)"
            CAT_FAMILY_MEMBER -> "👨‍👩‍👧‍👦 OTHER FAMILY MEMBERS"
            CAT_GUARDIAN -> "🛡️ GUARDIANS & CAREGIVERS"
            else -> "🌐 EXTENDED FRIEND MESH (P2P)"
        }
    }

    @JvmStatic
    fun getCategoryRank(category: String): Int {
        return when (category) {
            CAT_PARENTS -> 1
            CAT_SPOUSE -> 2
            CAT_FAMILY_MEMBER -> 3
            CAT_CHILD -> 4
            CAT_GUARDIAN -> 5
            else -> 6
        }
    }

    /**
     * Returns strictly scoped, non-deleted, non-decommissioned connected devices
     * for the current device, filtered by optional requiredPermissionMask (e.g.
     * PrivacyEngine.PERM_GEOFENCE, PERM_SIREN, PERM_HISTORY) and sorted by
     * canonical hierarchy.
     */
    @JvmStatic
    @JvmOverloads
    fun getScopedConnectedDevices(
        context: Context,
        requiredPermissionMask: Int = 0
    ): List<ConnectedDeviceItem> {
        val repo = DeviceRepository.getInstance(context)
        val selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(context)
        val selfAuthUid = FirebaseAuth.getInstance().uid ?: ""
        val activeGroup = RegistryManager.getEffectiveActiveGroup(context)

        val strictScope = RegistryManager.isStrictRosterScopeEnabled(context)
        val scopedIds = if (strictScope && selfAgentId.isNotBlank()) {
            repo.getConnectedDeviceIds(selfAgentId)
        } else {
            emptySet()
        }
        if (strictScope && scopedIds.isEmpty()) return emptyList()

        // Index offline roster metadata by canonical agent ID for O(1) lookup
        val rosterByUid = mutableMapOf<String, Map<String, Any>>()
        for (row in repo.getOfflineRoster(null)) {
            val u1 = row["uid_1"]?.toString()?.trim().orEmpty()
            val clean = DeviceIdentityHelper.toCanonicalAgentId(u1)
            if (clean.isNotBlank() && !rosterByUid.containsKey(clean)) {
                rosterByUid[clean] = row
            }
        }

        val candidateIds = if (strictScope) scopedIds else rosterByUid.keys
        val items = mutableListOf<ConnectedDeviceItem>()
        val seen = mutableSetOf<String>()

        for (rawId in candidateIds) {
            if (rawId.isBlank() || rawId.startsWith("HW_")) continue
            val cleanId = DeviceIdentityHelper.toCanonicalAgentId(rawId)
            if (cleanId.isBlank() || seen.contains(cleanId)) continue
            if (cleanId.equals(selfAgentId, ignoreCase = true) ||
                (selfAuthUid.isNotBlank() && cleanId.equals(selfAuthUid, ignoreCase = true))
            ) continue
            if (!FirebaseComm.isAgentIdValid(cleanId)) continue
            if (RegistryManager.isAgentIdDecommissioned(context, cleanId) ||
                repo.isDeviceDeleted(cleanId, activeGroup)
            ) continue

            if (requiredPermissionMask != 0 &&
                !PrivacyEngine.isCapabilityAllowedForPeer(context, cleanId, requiredPermissionMask)
            ) continue

            seen.add(cleanId)

            val row = rosterByUid[cleanId]
            val rawName = row?.get("fullName")?.toString()
            val displayName = DevicePresentationResolver.resolveDisplayName(context, cleanId, rawName)
            val ssotRole = DevicePresentationResolver.resolveRoleString(context, cleanId, null, selfAgentId)
            val rawRole = row?.get("role_type")?.toString() ?: "Peer"
            val roleTitle = if (!ssotRole.isNullOrBlank() &&
                !ssotRole.equals("Member", true) &&
                !ssotRole.equals("Device", true) &&
                !ssotRole.equals("Host", true)
            ) ssotRole else rawRole

            val isAdmin = when (val adm = row?.get("is_admin")) {
                is Boolean -> adm
                is Number -> adm.toInt() == 1
                is String -> adm == "1" || adm.equals("true", ignoreCase = true)
                else -> roleTitle.uppercase().let {
                    it.contains("GUARDIAN") || it.contains("ADMIN") || it.contains("MOTHER") || it.contains("FATHER") || it.contains("PARENT")
                }
            }

            val maskStr = row?.get("permissions_mask")?.toString()
            val pMask = PrivacyEngine.parsePermissionsMask(maskStr, roleTitle)
            val isFriend = PrivacyEngine.isFriendOrRestrictedRole(roleTitle) ||
                pMask == PrivacyEngine.PERM_GPS

            val category = classifyCategory(roleTitle, isAdmin, isFriend)
            val avatarId = row?.get("avatar_id")?.toString()?.takeIf { it.isNotBlank() }
                ?: repo.getDeviceCentricAvatar(cleanId).ifBlank { "butterfly" }

            items.add(
                ConnectedDeviceItem(
                    uid = cleanId,
                    displayName = displayName,
                    roleTitle = roleTitle,
                    avatarId = avatarId,
                    category = category,
                    categoryLabel = getCategoryDisplayTitle(category),
                    permissionsMask = pMask,
                    isFriend = isFriend,
                    isAdmin = isAdmin
                )
            )
        }

        return items.sortedWith(
            compareBy<ConnectedDeviceItem> { getCategoryRank(it.category) }
                .thenBy { it.displayName.lowercase() }
        )
    }

    /**
     * Groups a list of ConnectedDeviceItem into canonical ordered category headers.
     */
    @JvmStatic
    fun groupByCategory(items: List<ConnectedDeviceItem>): Map<String, List<ConnectedDeviceItem>> {
        val grouped = LinkedHashMap<String, MutableList<ConnectedDeviceItem>>()
        for (item in items) {
            val label = item.categoryLabel
            grouped.getOrPut(label) { mutableListOf() }.add(item)
        }
        return grouped
    }

    /**
     * Filters raw SQLite getOfflineRoster() Map rows strictly to verified connected
     * peers for the current device, excluding self, deleted, and decommissioned nodes.
     */
    @JvmStatic
    fun filterRosterMapsByScope(
        context: Context,
        rawRoster: List<Map<String, Any>>?
    ): List<Map<String, Any>> {
        if (rawRoster.isNullOrEmpty()) return emptyList()
        val repo = DeviceRepository.getInstance(context)
        val selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(context)
        val selfAuthUid = FirebaseAuth.getInstance().uid ?: ""
        val activeGroup = RegistryManager.getEffectiveActiveGroup(context)
        val strictScope = RegistryManager.isStrictRosterScopeEnabled(context)
        val scopedIds = if (strictScope && selfAgentId.isNotBlank()) repo.getConnectedDeviceIds(selfAgentId) else emptySet()

        return rawRoster.filter { row ->
            val u1 = row["uid_1"]?.toString()?.trim().orEmpty()
            val clean = DeviceIdentityHelper.toCanonicalAgentId(u1)
            if (clean.isBlank()) return@filter false
            if (clean.equals(selfAgentId, ignoreCase = true) ||
                (selfAuthUid.isNotBlank() && clean.equals(selfAuthUid, ignoreCase = true))
            ) return@filter false
            if (RegistryManager.isAgentIdDecommissioned(context, clean) ||
                repo.isDeviceDeleted(clean, activeGroup)
            ) return@filter false
            if (!strictScope) true else (scopedIds.contains(u1) || scopedIds.contains(clean))
        }
    }
}
