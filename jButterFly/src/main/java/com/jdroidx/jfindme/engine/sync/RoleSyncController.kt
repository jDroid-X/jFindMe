package com.jdroidx.jfindme.engine.sync

import android.content.Context
import android.content.Intent
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.ui.base.BaseActivityJava
import com.jdroidx.jfindme.ui.base.UiArchitect
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.DevicePresentationResolver
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * [Variables] targetUid, canonicalTargetId, selfId, activeGroupId, roleFamily, roleFriend, isFriend, effectiveRole, myPerspectiveRole, nowEpoch
 * [Constants] TAG, ROLE_UNASSIGN
 * [Dependencies] DatabaseHelper, DeviceRepository, FirebaseComm, RegistryManager, MasterDataSyncSentinel, UiArchitect
 * [Integration Points] FamilyFriendsActivity, PersonDetailsActivity, PersonDetailsViewModel, DeviceSharingOrchestrator, NetworkGatewayActivity
 *
 * Single Source of Truth (SSOT) Controller for all cross-screen Role Mutations,
 * Gate-1 Child/Guardian PIN Authorization, Symmetric RTDB Fan-out, and Immediate UI Convergence.
 */
object RoleSyncController {

    private const val TAG = "RoleSyncController"
    const val ROLE_UNASSIGN = "Member"

    /**
     * Gate-1 Protection: Enforces Child Anti-Tamper and Guardian PIN authorization
     * before modifying a Child/Minor or Parent/Guardian role.
     */
    @JvmStatic
    fun authorizeProtectedRoleChange(
        activity: BaseActivityJava?,
        targetUid: String,
        targetName: String,
        onAuthorized: Runnable
    ) {
        if (activity == null || activity.isFinishing) return

        val selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(activity)
        val repo = DeviceRepository.getInstance(activity)
        val isSelfChild = repo.isChildOrWard(activity, selfAgentId)
        val currentTargetRole = repo.getRoleForDevice(targetUid)
        val isTargetProtectedParent = repo.isGuardianOrParent(activity, targetUid, currentTargetRole)
        val isTargetChild = repo.isChildOrWard(activity, targetUid)

        if (isSelfChild && (isTargetProtectedParent || targetUid.equals(selfAgentId, ignoreCase = true))) {
            UiArchitect.showValidationDialog(
                activity,
                "Action Prohibited",
                "Dependent child accounts cannot change Parent/Guardian or their own child protection role.",
                null
            )
            return
        }

        val storedPin = RegistryManager.getGuardianPin(activity)
        val requiresPin = (isTargetChild || isTargetProtectedParent) &&
            RegistryManager.isUnlinkGuardianPinRequired(activity) &&
            !storedPin.isNullOrBlank()

        if (requiresPin) {
            UiArchitect.showSecurePinPromptDialog(
                activity,
                "🛡️ Guardian PIN Required",
                "Enter PIN to authorize role change for $targetName:"
            ) { enteredPin ->
                if (enteredPin != null && RegistryManager.verifyMasterPin(activity, enteredPin)) {
                    onAuthorized.run()
                } else {
                    UiArchitect.showValidationDialog(
                        activity,
                        "Access Denied",
                        "Incorrect Guardian PIN. Role change cancelled.",
                        null
                    )
                }
            }
            return
        }

        onAuthorized.run()
    }

    /**
     * Resolves what [selfId] is to [targetId] so peer-side ROLE_SYNC stays symmetric.
     */
    @JvmStatic
    fun resolveSelfPerspectiveRole(context: Context, targetEffectiveRole: String): String {
        val upper = targetEffectiveRole.uppercase()
        return when {
            upper.contains("CHILD") || upper.contains("SON") || upper.contains("DAUGHTER") || upper.contains("KID") -> {
                val selfRole = RegistryManager.getRoleFamily(context)
                if (selfRole.contains("Guardian", ignoreCase = true)) selfRole else "Parent"
            }
            upper.contains("PARENT") || upper.contains("FATHER") || upper.contains("MOTHER") || upper.contains("GUARDIAN") -> "Child"
            upper.contains("SPOUSE") || upper.contains("WIFE") || upper.contains("HUSBAND") || upper.contains("PARTNER") -> "Spouse / Partner"
            upper.contains("FRIEND") || upper.contains("COLLEAGUE") || upper.contains("NEIGHBOR") -> "Friend"
            else -> ROLE_UNASSIGN
        }
    }

    /**
     * Sequential Local DB + ts_modified -> Parallel RTDB Fan-out + Symmetric ROLE_SYNC -> Immediate Local Broadcast.
     */
    @JvmStatic
    @JvmOverloads
    fun applyRoleChange(
        context: Context,
        groupId: String?,
        targetUid: String,
        famRole: String,
        frRole: String,
        isFriend: Boolean,
        customTsEpoch: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        val repo = DeviceRepository.getInstance(appCtx)
        val db = DatabaseHelper.getInstance(appCtx)

        val cleanUid = DeviceIdentityHelper.toCanonicalAgentId(targetUid).ifBlank { targetUid }
        val canonicalTargetId = repo.resolveAgentIdLocally(cleanUid)?.takeIf { it.isNotBlank() } ?: cleanUid
        val selfId = DeviceIdentityHelper.getOrGenerateAgentId(appCtx)
        val activeGrp = groupId?.takeIf { it.isNotBlank() } ?: RegistryManager.getEffectiveActiveGroup(appCtx)

        val normalizedFam = famRole.ifBlank { "None" }
        val normalizedFr = frRole.ifBlank { "None" }
        val effectiveRole = when {
            isFriend -> if (!normalizedFr.equals("None", ignoreCase = true)) normalizedFr else "Friend"
            !normalizedFam.equals("None", ignoreCase = true) -> normalizedFam
            else -> ROLE_UNASSIGN
        }
        val isAdminRole = !isFriend && (
            effectiveRole.contains("Guardian", ignoreCase = true) ||
                effectiveRole.contains("Parent", ignoreCase = true) ||
                effectiveRole.contains("Father", ignoreCase = true) ||
                effectiveRole.contains("Mother", ignoreCase = true) ||
                effectiveRole.contains("Admin", ignoreCase = true)
            )
        val myPerspectiveRole = resolveSelfPerspectiveRole(appCtx, effectiveRole)
        val forensicTs = FirebaseComm.getForensicTimestamp(customTsEpoch)

        // ── STEP 1 (Sequential): Local SQLite commit with ts_modified guard ──
        db.updateCitizenRole(canonicalTargetId, normalizedFam, normalizedFr, isFriend, activeGrp, customTsEpoch)
        if (!cleanUid.equals(canonicalTargetId, ignoreCase = true)) {
            db.updateCitizenRole(cleanUid, normalizedFam, normalizedFr, isFriend, activeGrp, customTsEpoch)
        }

        // ── STEP 2 (Parallel): RTDB multi-path fan-out + symmetric ROLE_SYNC ──
        if (FirebaseComm.isAgentIdValid(canonicalTargetId)) {
            val profilePatch = mapOf(
                "role_family" to normalizedFam,
                "role_friend" to normalizedFr,
                "role_title" to effectiveRole,
                "is_friend" to isFriend,
                "is_admin" to if (isAdminRole) "1" else "0",
                "ts_modified" to customTsEpoch,
                "updated_at" to forensicTs
            )
            FirebaseComm.getProfileRef(canonicalTargetId).updateChildren(profilePatch)
        }

        if (!activeGrp.isNullOrBlank()) {
            val memberUpdates = mapOf(
                "role" to effectiveRole,
                "role_family" to normalizedFam,
                "role_friend" to normalizedFr,
                "is_friend" to isFriend,
                "is_admin" to if (isAdminRole) "1" else "0",
                "ts_modified" to customTsEpoch,
                "updated_at" to forensicTs
            )
            val grpRef = FirebaseComm.relationshipsRef.child(activeGrp)
            grpRef.child("members").child(canonicalTargetId).updateChildren(memberUpdates)
            grpRef.child("devices").child(canonicalTargetId).child("membership").updateChildren(memberUpdates)
            grpRef.child("signals").child("refresh_roster").setValue(customTsEpoch)
        }

        if (FirebaseComm.isAgentIdValid(selfId) && FirebaseComm.isAgentIdValid(canonicalTargetId)) {
            FirebaseComm.getDeviceRef(selfId).child("relationships").child(canonicalTargetId).updateChildren(
                mapOf(
                    "role_title" to effectiveRole,
                    "role_family" to normalizedFam,
                    "role_friend" to normalizedFr,
                    "is_friend" to isFriend,
                    "ts_modified" to customTsEpoch,
                    "updated_at" to forensicTs
                )
            )
            FirebaseComm.getDeviceRef(canonicalTargetId).child("relationships").child(selfId).updateChildren(
                mapOf(
                    "target_role" to myPerspectiveRole,
                    "ts_modified" to customTsEpoch,
                    "updated_at" to forensicTs
                )
            )
            FirebaseComm.getDeviceRef(canonicalTargetId).child("commands").child("role_sync_$selfId").setValue(
                mapOf(
                    "action" to "ROLE_SYNC",
                    "peer_id" to selfId,
                    "my_role" to effectiveRole,
                    "peer_role" to myPerspectiveRole,
                    "is_friend" to isFriend,
                    "group_id" to (activeGrp ?: ""),
                    "epoch_ms" to customTsEpoch
                )
            )
        }

        // ── STEP 3 (Immediate Convergence): Bypass 30s sentinel cooldown + refresh local UI ──
        MasterDataSyncSentinel.notifyMasterDataChanged(
            appCtx,
            MasterDataSyncSentinel.CATEGORY_ROSTER,
            MasterDataSyncSentinel.TYPE_UPDATE,
            canonicalTargetId,
            mapOf("role_title" to effectiveRole, "is_friend" to isFriend, "ts_modified" to customTsEpoch),
            true
        )
        appCtx.sendBroadcast(
            Intent(MasterDataSyncSentinel.ACTION_MASTER_DATA_UPDATED).apply {
                setPackage(appCtx.packageName)
                putExtra(MasterDataSyncSentinel.EXTRA_CATEGORY, MasterDataSyncSentinel.CATEGORY_ROSTER)
                putExtra(MasterDataSyncSentinel.EXTRA_CHANGE_TYPE, MasterDataSyncSentinel.TYPE_UPDATE)
                putExtra(MasterDataSyncSentinel.EXTRA_ENTITY_ID, canonicalTargetId)
            }
        )
        SystemLogger.i(TAG, "✅ SSOT RoleSync complete: target=$canonicalTargetId effective=$effectiveRole peer=$myPerspectiveRole ts=$customTsEpoch")
    }
}
