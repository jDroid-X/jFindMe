package com.jdroidx.jfindme.engine.security

import android.content.Context
import com.jdroidx.jfindme.data.model.ProfileAclDossier
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager

/**
 * ============================================================================
 * [Variables]          : isDecommissioned, isMasterPaused, isFineGpsSoftDisabled,
 *                        isGhostMode, isCloudSyncAllowed, isAuthenticated
 * [Constants]          : PREF_REGISTRY = "system_registry",
 *                        KEY_DECOMMISSIONED = "is_decommissioned_by_admin",
 *                        KEY_SERVICE_HALTED = "pref_service_halted",
 *                        KEY_MASTER_PAUSED = "pref_master_tracking_paused"
 * [Dependencies]       : PrivacyEngine, ProfileAclDossier, ProfilePermissionsManager, FirebaseComm
 * [Integration Points] : TrackingService, LocationReceiver, WatchdogAlarmReceiver,
 *                        LocationWatchdogWorker, SimForensicWorker, StealthAlarmSentinelEngine,
 *                        SecurityReceiver, FCMService, LocationAcquisitionGateway, TelemetryFailoverRouter
 * [OOPS MVC Structure] : Engine/Security SSOT Eligibility Policy (Model/Domain Guard)
 * [Valuebase Decoupling]: Reads runtime SharedPreferences + ACL Dossier dynamically
 * [Performance Validation]: Zero allocations beyond one value-object snapshot; O(1) lookups
 * ============================================================================
 *
 * Unified Pre-Flight Eligibility Contract (Resolves Conflict C-1):
 * - Separates "decommissioned" / "master paused" / "Ghost FROZEN" from "fine GPS soft-disabled".
 * - When only Fine GPS is soft-disabled, coarse / cellular-tower fallback remains eligible
 *   unless masterTrackingPaused, decommissioned, or Ghost Mode is active.
 */
object TrackingEligibilityGuard {

    private const val PREF_REGISTRY = "system_registry"
    const val KEY_DECOMMISSIONED = "is_decommissioned_by_admin"
    const val KEY_SERVICE_HALTED = "pref_service_halted"
    const val KEY_MASTER_PAUSED = "pref_master_tracking_paused"

    data class EligibilityState(
        val isDecommissioned: Boolean,
        val isMasterPaused: Boolean,
        val isFineGpsSoftDisabled: Boolean,
        val isGhostMode: Boolean,
        val isCloudSyncAllowed: Boolean,
        val isAuthenticated: Boolean
    ) {
        /** True if background TrackingService / workers / alarms are allowed to run or resurrect. */
        val canRunService: Boolean
            get() = !isDecommissioned && !isMasterPaused

        /** True if full GPS acquisition is allowed (false if only fine GPS soft-disabled or blocked). */
        val canAcquireFineGps: Boolean
            get() = !isDecommissioned && !isMasterPaused && !isFineGpsSoftDisabled && !isGhostMode

        /** True if cloud location dispatch is allowed (coordinates or heartbeat). */
        val canDispatchCloud: Boolean
            get() = !isDecommissioned && !isMasterPaused && !isGhostMode && isCloudSyncAllowed && isAuthenticated

        /** True if cellular-only heartbeat is allowed (permits fallback when only Fine GPS is disabled). */
        val canDispatchCellularHeartbeat: Boolean
            get() = !isDecommissioned && !isMasterPaused && !isGhostMode && isCloudSyncAllowed && isAuthenticated

        /** True if any background ping wakeup (GPS or cell fallback) should proceed. */
        val canExecutePing: Boolean
            get() = !isDecommissioned && !isMasterPaused && !isGhostMode
    }

    @JvmStatic
    fun evaluate(context: Context): EligibilityState {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences(PREF_REGISTRY, Context.MODE_PRIVATE)
        val isDecommissioned = prefs.getBoolean(KEY_DECOMMISSIONED, false)
        val isFineGpsSoftDisabled = prefs.getBoolean(
            ProfilePermissionsManager.PREF_SOFT_DISABLE_PREFIX + ProfilePermissionsManager.GATE_FINE_LOCATION,
            false
        )
        val legacyHalted = prefs.getBoolean(KEY_SERVICE_HALTED, false)
        val explicitMasterPaused = prefs.getBoolean(KEY_MASTER_PAUSED, false)
        // Conflict C-1 Resolution: If pref_service_halted was set purely by soft-disabling Fine GPS,
        // treat it as fineGpsSoftDisabled rather than a hard master halt so cellular fallback survives.
        val isMasterPaused = explicitMasterPaused || (legacyHalted && !isFineGpsSoftDisabled)

        val privacyTier = PrivacyEngine.getPrivacyTier(appContext)
        val isGhostMode = privacyTier == PrivacyEngine.PrivacyTier.FROZEN ||
            PrivacyEngine.isGhostModeActive(appContext)
        val isCloudSyncAllowed = try {
            ProfileAclDossier.loadFromLocal(appContext).cloudSyncEnabled
        } catch (_: Exception) {
            true
        }
        val isAuthenticated = try {
            FirebaseComm.isAuthenticated()
        } catch (_: Exception) {
            false
        }

        return EligibilityState(
            isDecommissioned = isDecommissioned,
            isMasterPaused = isMasterPaused,
            isFineGpsSoftDisabled = isFineGpsSoftDisabled,
            isGhostMode = isGhostMode,
            isCloudSyncAllowed = isCloudSyncAllowed,
            isAuthenticated = isAuthenticated
        )
    }
}
