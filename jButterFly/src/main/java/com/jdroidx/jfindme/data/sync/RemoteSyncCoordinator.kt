package com.jdroidx.jfindme.data.sync

import android.content.Context
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.IdSanitizer
import com.jdroidx.jfindme.utils.SystemLogger

// ============================================================================
// [Variables]          : curGroupId, cleanId, tombstonePayload, isHost
// [Constants]          : TAG = "RemoteSyncCoordinator"
// [Dependencies]       : FirebaseComm, IdSanitizer, SystemLogger
// [Integration Points] : DatabaseHelper, DeviceRepository, LocationRepository
// ============================================================================

/**
 * 🔄 RemoteSyncCoordinator — Decoupled OOPS MVC Network Orchestrator
 * Isolates all Remote RTDB mutating calls away from the local SQLite persistence layer.
 * Ensures offline resilience and prevents ANR/crashes during offline database updates.
 */
object RemoteSyncCoordinator {

    private const val TAG = "RemoteSyncCoordinator"

    @JvmStatic
    fun broadcastDeviceDecommission(
        context: Context,
        cleanId: String,
        uid1: String?,
        groupId: String?,
        myAgentId: String,
        isHost: Boolean
    ) {
        val targetCleanId = IdSanitizer.sanitizeAgentId(cleanId)
        if (targetCleanId.isBlank()) return

        val curGroupId = groupId ?: context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            .getString("active_group", null)

        try {
            if (!curGroupId.isNullOrBlank()) {
                FirebaseComm.relationshipsRef.child(curGroupId).child("devices").child(targetCleanId).removeValue()

                if (isHost) {
                    FirebaseComm.relationshipsRef.child(curGroupId).child("devices").child(targetCleanId).removeValue()
                    if (!uid1.isNullOrBlank()) {
                        FirebaseComm.relationshipsRef.child(curGroupId).child("devices").child(uid1).removeValue()
                        FirebaseComm.relationshipsRef.child(curGroupId).child("members").child(uid1).removeValue()
                    }
                    FirebaseComm.relationshipsRef.child(curGroupId).child("members").child(targetCleanId).removeValue()
                    FirebaseComm.relationshipsRef.child(curGroupId).child("citizen_dossiers").child(targetCleanId).removeValue()
                    FirebaseComm.relationshipsRef.child(curGroupId).child("direct_pairs").child(targetCleanId).removeValue()

                    val tombstonePayload = mapOf(
                        "action" to "DEVICE_DECOMMISSIONED",
                        "agentId" to targetCleanId,
                        "timestamp" to System.currentTimeMillis()
                    )
                    FirebaseComm.relationshipsRef.child(curGroupId).child("tombstones").child(targetCleanId).setValue(tombstonePayload)
                }

                if (myAgentId.isNotBlank()) {
                    FirebaseComm.relationshipsRef.child(curGroupId).child("devices").child(myAgentId).child("paired_with").child(targetCleanId).removeValue()
                    FirebaseComm.relationshipsRef.child(curGroupId).child("devices").child(targetCleanId).child("paired_with").child(myAgentId).removeValue()
                }
                FirebaseComm.relationshipsRef.child(curGroupId).child("signals").child("refresh_roster").setValue(System.currentTimeMillis())
            }

            // Direct peer relationships
            if (myAgentId.isNotBlank() && targetCleanId.isNotBlank()) {
                FirebaseComm.getRelationshipsRef(myAgentId).child(targetCleanId).removeValue()
                FirebaseComm.getRelationshipsRef(targetCleanId).child(myAgentId).removeValue()
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "broadcastDeviceDecommission failed (safe offline ignored): ${e.message}")
        }
    }

    @JvmStatic
    fun updateRosterMembership(
        actGrp: String,
        fId: String,
        memberMap: Map<String, Any?>,
        decomPattern: String?
    ) {
        if (actGrp.isBlank() || fId.isBlank()) return
        try {
            val canonicalMap = memberMap.toMutableMap().apply {
                put("device_ref", "${FirebaseComm.NODE_DEVICES}/$fId")
            }
            FirebaseComm.relationshipsRef.child(actGrp).child("tombstones").child(fId).removeValue()
            FirebaseComm.relationshipsRef.child(actGrp).child("members").child(fId).updateChildren(canonicalMap)

            if (!decomPattern.isNullOrBlank()) {
                FirebaseComm.relationshipsRef.child(actGrp).child("members").child(decomPattern).removeValue()
                FirebaseComm.relationshipsRef.child(actGrp).child("devices").child(decomPattern).removeValue()
                FirebaseComm.groupsRef.child(actGrp).child("members").child(decomPattern).removeValue()
                FirebaseComm.groupsRef.child(actGrp).child("devices").child(decomPattern).removeValue()
            }
            FirebaseComm.relationshipsRef.child(actGrp).child("signals").child("refresh_roster").setValue(System.currentTimeMillis())
        } catch (e: Exception) {
            SystemLogger.w(TAG, "updateRosterMembership failed (safe offline ignored): ${e.message}")
        }
    }

    @JvmStatic
    fun removeGroupTombstone(grp: String, cleanUid: String) {
        if (grp.isBlank() || cleanUid.isBlank()) return
        try {
            FirebaseComm.relationshipsRef.child(grp).child("tombstones").child(cleanUid).removeValue()
        } catch (e: Exception) {
            SystemLogger.w(TAG, "removeGroupTombstone failed: ${e.message}")
        }
    }

    @JvmStatic
    fun purgeStaleLookupIndex(authUid: String, cleanUid: String) {
        try {
            FirebaseComm.purgeStaleLookupIndex(authUid, cleanUid)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "purgeStaleLookupIndex failed: ${e.message}")
        }
    }

    @JvmStatic
    fun purgeDeviceRemote(
        context: Context,
        cleanId: String,
        myAgentId: String,
        authUid: String?
    ) {
        val target = IdSanitizer.sanitizeAgentId(cleanId)
        if (target.isBlank()) return

        try {
            if (target == myAgentId) {
                FirebaseComm.devicesRef.child(target).removeValue()
                if (!authUid.isNullOrBlank()) {
                    FirebaseComm.deleteDeviceRemote(target, authUid)
                }
            } else {
                val curGroupId = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .getString("active_group", null)
                val isHost = if (!curGroupId.isNullOrBlank()) com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, myAgentId, curGroupId) else false
                broadcastDeviceDecommission(context, target, null, curGroupId, myAgentId, isHost)
                try {
                    FirebaseComm.getRelationshipsRef(myAgentId).child(target).removeValue()
                    FirebaseComm.getRelationshipsRef(target).child(myAgentId).removeValue()
                    FirebaseComm.relationshipsRef.child("GRP_$target").removeValue()
                    FirebaseComm.relationshipsRef.child("GRP_HW_$target").removeValue()
                    FirebaseComm.devicesRef.child(target).removeValue()
                    FirebaseComm.devicesRef.child("HW_$target").removeValue()
                    com.google.firebase.database.FirebaseDatabase.getInstance().getReference("History").child(target).removeValue()
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            SystemLogger.w(TAG, "purgeDeviceRemote offline ignored: ${e.message}")
        }
    }

    @JvmStatic
    fun archiveButterflyInvitation(cleanId: String, pointId: String) {
        val target = IdSanitizer.sanitizeAgentId(cleanId)
        if (target.isBlank() || pointId.isBlank()) return
        try {
            FirebaseComm.getDeviceRef(target)
                .child("butterfly_invitations").child(pointId)
                .updateChildren(mapOf("is_active" to false, "is_archived" to true))
        } catch (e: Exception) {
            SystemLogger.w(TAG, "archiveButterflyInvitation offline ignored: ${e.message}")
        }
    }

    @JvmStatic
    fun extendButterflyInvitation(cleanId: String, pointId: String, addMs: Long) {
        val target = IdSanitizer.sanitizeAgentId(cleanId)
        if (target.isBlank() || pointId.isBlank()) return
        try {
            val inboxRef = FirebaseComm.getDeviceRef(target)
                .child("butterfly_invitations").child(pointId)
            inboxRef.child("rendezvous_timestamp").runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    val curr = com.jdroidx.jfindme.utils.ForensicTimeUtils.safeLong(currentData.value)
                        ?: return com.google.firebase.database.Transaction.success(currentData)
                    currentData.value = curr + addMs
                    return com.google.firebase.database.Transaction.success(currentData)
                }
                override fun onComplete(error: com.google.firebase.database.DatabaseError?, committed: Boolean, currentData: com.google.firebase.database.DataSnapshot?) {}
            })
            inboxRef.child("expiry_timestamp").runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    val curr = com.jdroidx.jfindme.utils.ForensicTimeUtils.safeLong(currentData.value)
                        ?: return com.google.firebase.database.Transaction.success(currentData)
                    currentData.value = curr + addMs
                    return com.google.firebase.database.Transaction.success(currentData)
                }
                override fun onComplete(error: com.google.firebase.database.DatabaseError?, committed: Boolean, currentData: com.google.firebase.database.DataSnapshot?) {}
            })
        } catch (e: Exception) {
            SystemLogger.w(TAG, "extendButterflyInvitation offline ignored: ${e.message}")
        }
    }

    @JvmStatic
    fun dispatchDeviceCommand(cleanId: String, cmdPayload: Map<String, Any?>) {
        val target = IdSanitizer.sanitizeAgentId(cleanId)
        if (target.isBlank()) return
        try {
            FirebaseComm.getDeviceRef(target).child("commands").setValue(cmdPayload)
            FirebaseComm.getDeviceRef(target).child("device").child("remote_command").setValue(cmdPayload)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "dispatchDeviceCommand offline ignored: ${e.message}")
        }
    }

    @JvmStatic
    fun syncHeartbeat(authUid: String, agentId: String, hardwareId: String, payload: Map<String, Any>) {
        try {
            FirebaseComm.syncForensicHeartbeat(authUid, agentId, hardwareId, payload)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "syncHeartbeat failed (safe offline ignored): ${e.message}")
        }
    }

    @JvmStatic
    fun enforceCloudRetention(context: Context, agentId: String) {
        try {
            FirebaseComm.enforce7DayCloudRetention(context, agentId)
        } catch (e: Exception) {
            SystemLogger.w(TAG, "enforceCloudRetention safe fallback: ${e.message}")
        }
    }
}
