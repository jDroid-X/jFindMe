package com.jdroidx.jfindme.engine.sync

import android.graphics.Bitmap
import android.graphics.Color
import com.google.firebase.database.FirebaseDatabase
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * 🔗 PILLAR 2: PAIRING/GROUP SYSTEM
 * Generates and validates explicit QR Code matrices and 6-Digit Alphanumeric tokens.
 * Binds discrete mobile hardware UUIDs directly into a shared 'Family/Group' security node.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "DevicePairingEngine"
 * [Dependencies]       : Bitmap, Color, FirebaseDatabase
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
object DevicePairingEngine {
    private const val TAG = "DevicePairingEngine"
    
    // [Variables] relationshipsEndpoint, groupsEndpoint | [Constants] TAG | [Dependencies] FirebaseComm | [Integration Points] Circle QR Bootstrap & Join
    private val relationshipsEndpoint = com.jdroidx.jfindme.data.remote.FirebaseComm.relationshipsRef
    private val groupsEndpoint = FirebaseDatabase.getInstance().reference.child("groups") // Legacy read-only fallback

    /**
     * Initializes a brand-new master group tracking instance and generates a QR Bitmap.
     * The Parent creates the group, the Children scan the QR Code to join.
     */
    fun bootstrapNewGroup(groupName: String, onQrGenerated: (Bitmap?, String) -> Unit) {
        val finalHostId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(com.jdroidx.jfindme.JFindMeApplication.getContext())
        com.jdroidx.jfindme.data.remote.FirebaseComm.getIdentityRef(finalHostId).child("active_group").get().addOnSuccessListener { snapshot ->
            val existingGroupId = snapshot.getValue(String::class.java)
            if (!existingGroupId.isNullOrEmpty()) {
                // Parent already has a group! Fetch its persistent invite code from canonical relationships/{groupId}
                relationshipsEndpoint.child(existingGroupId).child("invite_code").get().addOnSuccessListener { codeSnap ->
                    val recycledCode = codeSnap.getValue(String::class.java)
                    if (!recycledCode.isNullOrEmpty()) {
                        SystemLogger.i(TAG, "Reactivating existing Master Group ($existingGroupId). Code: $recycledCode")
                        val qrBitmap = constructQrGraphic(recycledCode)
                        onQrGenerated(qrBitmap, recycledCode)
                    } else {
                        forgeNewPersistentGroup(finalHostId, groupName, onQrGenerated)
                    }
                }
            } else {
                forgeNewPersistentGroup(finalHostId, groupName, onQrGenerated)
            }
        }.addOnFailureListener {
            SystemLogger.e(TAG, "Failed to verify host group legacy status.", it)
            forgeNewPersistentGroup(finalHostId, groupName, onQrGenerated)
        }
    }

    private fun forgeNewPersistentGroup(hostUid: String, groupName: String, onQrGenerated: (Bitmap?, String) -> Unit) {
        val inviteCode = generateSecureToken()
        val groupId = "GRP_${System.currentTimeMillis()}"
        val now = System.currentTimeMillis()

        // Zero-Duplicity SSOT: Write group metadata & reference-based member under relationships/{groupId}
        val payload = mutableMapOf<String, Any>(
            "group_name" to groupName,
            "host" to hostUid,
            "invite_code" to inviteCode,
            "members/$hostUid" to mapOf(
                "device_ref" to "devices/$hostUid",
                "role" to "GUARDIAN",
                "role_family" to "GUARDIAN",
                "role_friend" to "None",
                "joined_at" to now
            ),
            "signals/refresh_roster" to now
        )

        relationshipsEndpoint.child(groupId).updateChildren(payload)
            .addOnSuccessListener {
                com.jdroidx.jfindme.data.remote.FirebaseComm.getIdentityRef(hostUid).child("active_group").setValue(groupId)
                val qrBitmap = constructQrGraphic(inviteCode)
                onQrGenerated(qrBitmap, inviteCode)
                SystemLogger.i(TAG, "Fresh Master Group Forged! Invite Code: $inviteCode")
            }
            .addOnFailureListener {
                SystemLogger.e(TAG, "Failed forging master group logic", it)
                onQrGenerated(null, "")
            }
    }

    /**
     * The Child Device scans the QR Code or types the 6-Digit Text.
     * Authenticates the token against Firebase and binds the device via reference under relationships/{groupId}/members.
     */
    fun joinGroupViaToken(inviteToken: String, onJoinStatus: (Boolean) -> Unit) {
        val cleanToken = inviteToken.trim().uppercase()
        if (!cleanToken.matches(Regex("^[A-Z0-9]{6,8}$")) || com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) {
            onJoinStatus(false)
            return
        }
        val finalChildId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(com.jdroidx.jfindme.JFindMeApplication.getContext())

        fun bindMemberToGroup(groupId: String) {
            val now = System.currentTimeMillis()
            val updates = mapOf<String, Any>(
                "members/$finalChildId" to mapOf(
                    "device_ref" to "devices/$finalChildId",
                    "role" to "CHILD",
                    "role_family" to "DEPENDENT_CHILD",
                    "role_friend" to "None",
                    "joined_at" to now
                ),
                "signals/refresh_roster" to now
            )
            relationshipsEndpoint.child(groupId).updateChildren(updates)
                .addOnSuccessListener {
                    com.jdroidx.jfindme.data.remote.FirebaseComm.getIdentityRef(finalChildId).child("active_group").setValue(groupId)
                    SystemLogger.d(TAG, "Identity bound natively into Group: $groupId")
                    onJoinStatus(true)
                }
                .addOnFailureListener { onJoinStatus(false) }
        }

        relationshipsEndpoint.orderByChild("invite_code").equalTo(cleanToken).get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists() && snapshot.children.iterator().hasNext()) {
                    val groupSnap = snapshot.children.iterator().next()
                    val expiresAt = groupSnap.child("expires_at").getValue(Long::class.java) ?: 0L
                    if (expiresAt > 0L && System.currentTimeMillis() > expiresAt) {
                        onJoinStatus(false)
                        return@addOnSuccessListener
                    }
                    val groupId = groupSnap.key ?: return@addOnSuccessListener
                    bindMemberToGroup(groupId)
                } else {
                    // Legacy fallback for pre-migration groups/ invite codes
                    groupsEndpoint.orderByChild("invite_code").equalTo(cleanToken).get()
                        .addOnSuccessListener { legSnap ->
                            if (legSnap.exists() && legSnap.children.iterator().hasNext()) {
                                val groupId = legSnap.children.iterator().next().key ?: return@addOnSuccessListener
                                bindMemberToGroup(groupId)
                            } else {
                                onJoinStatus(false)
                            }
                        }
                        .addOnFailureListener { onJoinStatus(false) }
                }
            }
            .addOnFailureListener { onJoinStatus(false) }
    }

    private fun generateSecureToken(): String {
        val rng = java.security.SecureRandom()
        val allowedChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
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
        } catch (e: Exception) {
            SystemLogger.e(TAG, "QR Generation crashed locally.", e)
            null
        }
    }
}
