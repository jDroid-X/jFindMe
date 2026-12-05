package com.jdroidx.jfindme.ui.management

import android.app.Application
import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.jdroidx.jfindme.data.model.ButterflyPoint
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.engine.map.ButterflyPointEngine
import com.jdroidx.jfindme.ui.base.BaseViewModel
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.DevicePresentationResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 🦋 ButterflyPointViewModel (OOPS MVC Controller)
 * Manages Butterfly Point active rendezvous sessions, archived history,
 * peer roster candidates, and closed-loop dispatch lifecycle.
 *
 * [Variables] _activePoints, _archivedPoints, _peers, _dispatchResult
 * [Constants] None
 * [Dependencies] DeviceRepository, ButterflyPointEngine, DeviceIdentityHelper, DevicePresentationResolver
 * [Integration Points] ButterflyPointActivity, ButterflyPointDialog
 */
class ButterflyPointViewModel(application: Application) : BaseViewModel(application) {

    data class PeerCandidate(
        val uid: String,
        val displayName: String,
        val role: String
    )

    private val _activePoints = MutableLiveData<List<ButterflyPoint>>(emptyList())
    val activePoints: LiveData<List<ButterflyPoint>> get() = _activePoints

    private val _archivedPoints = MutableLiveData<List<ButterflyPoint>>(emptyList())
    val archivedPoints: LiveData<List<ButterflyPoint>> get() = _archivedPoints

    private val _peers = MutableLiveData<List<PeerCandidate>>(emptyList())
    val peers: LiveData<List<PeerCandidate>> get() = _peers

    fun loadAllData(context: Context) {
        _isLoading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val repo = DeviceRepository.getInstance(context)
            val active = repo.getActiveButterflyPoints()
            val archived = repo.getArchivedButterflyPoints()

            val selfId = DeviceIdentityHelper.getOrGenerateAgentId(context)
            val pairedIds = repo.getAllPairedDeviceIds()
            val candidates = mutableListOf<PeerCandidate>()
            for (rawId in pairedIds) {
                val cleanId = DeviceIdentityHelper.toCanonicalAgentId(rawId)
                if (cleanId.isBlank() || cleanId.equals(selfId, ignoreCase = true)) continue
                val name = DevicePresentationResolver.resolveDisplayName(context, cleanId, null)
                val role = repo.getRoleForDevice(cleanId).ifBlank { "Peer" }
                candidates.add(PeerCandidate(cleanId, name, role))
            }

            _activePoints.postValue(active)
            _archivedPoints.postValue(archived)
            _peers.postValue(candidates)
            _isLoading.postValue(false)
        }
    }

    fun respondToInvitation(context: Context, pointId: String, newStatus: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val localDeviceId = DeviceIdentityHelper.getOrGenerateAgentId(context)
            val accept = newStatus.equals("ACCEPTED", ignoreCase = true)
            ButterflyPointEngine.respondToInvitation(
                context = context,
                pointId = pointId,
                deviceId = localDeviceId,
                accept = accept,
                rejectionReason = if (!accept) "Declined by user" else null
            )
            loadAllData(context)
        }
    }

    fun terminatePoint(context: Context, pointId: String) {
        ButterflyPointEngine.archiveButterflyPoint(context, pointId) {
            loadAllData(context)
        }
    }

    fun extendPoint(context: Context, pointId: String, additionalMinutes: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            ButterflyPointEngine.extendRendezvousTime(context, pointId, additionalMinutes)
            loadAllData(context)
        }
    }

    /**
     * Invites additional connected peers to an existing Butterfly Point.
     */
    fun invitePeers(context: Context, pointId: String, newDeviceIds: List<String>) {
        if (newDeviceIds.isEmpty()) return
        val selfId = DeviceIdentityHelper.getOrGenerateAgentId(context)
        ButterflyPointEngine.inviteAdditionalDevices(context, pointId, newDeviceIds, selfId) {
            loadAllData(context)
            Unit
        }
    }

    /**
     * Sends a nudge / poke ping to a peer for an active Butterfly Point.
     */
    fun nudgePeer(context: Context, targetDeviceId: String, pointName: String) {
        ButterflyPointEngine.nudgeParticipant(context, targetDeviceId, pointName)
    }

    /**
     * Revokes a participant's invitation from an active Butterfly Point.
     */
    fun revokePeer(context: Context, pointId: String, targetDeviceId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            ButterflyPointEngine.revokeDeviceInvitation(context, pointId, targetDeviceId)
            loadAllData(context)
        }
    }
}
