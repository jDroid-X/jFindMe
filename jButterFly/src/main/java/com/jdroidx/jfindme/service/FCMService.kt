package com.jdroidx.jfindme.service

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.auth.FirebaseAuth
import com.jdroidx.jfindme.engine.alert.AlertManager
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.SystemLogger
import kotlinx.coroutines.launch

/**
 * ============================================================================
 * [Variables]          : TAG = "FCMService", data, remoteMessage
 * [Constants]          : CHANNEL_CRITICAL_GEOFENCE, CHANNEL_ALERTS
 * [Dependencies]       : FirebaseMessagingService, AlertManager, DatabaseHelper
 * [Integration Points] : AndroidManifest, AcousticSirenActivity, AlertHistoryTable
 * ============================================================================
 * FCMService: Background Push Sentinel for Geofence Breaches & Cloud Commands.
 * Wakes up dormant / backgrounded devices on perimeter violations.
 */
class FCMService : FirebaseMessagingService() {

    private val TAG = "FCMService"

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        try {
            SystemLogger.i(TAG, "FCM_MESSAGE_RECEIVED from: ${remoteMessage.from}")

            // 1. Process Data Payload
            if (remoteMessage.data.isNotEmpty()) {
                val data = remoteMessage.data
                val type = data["type"] ?: "GENERAL"
                val title = data["title"] ?: "Security Sentinel Alert"
                val body = data["body"] ?: data["msg"] ?: "Perimeter transition detected."
                val zoneName = data["zone_name"] ?: ""
                val avatarName = data["avatar_name"] ?: ""

                SystemLogger.w(TAG, "FCM_DATA_PAYLOAD: Type=$type | Title=$title | Body=$body")

                // [Integration Points] Persist background FCM push notification to SQLite alert_history (GAP-06 Remediation)
                persistAlertNotification(type, avatarName, body, zoneName)

                when (type) {
                    "GEOFENCE_EXIT", "GEOFENCE_ENTER", "GEOFENCE_DWELL", "GEOFENCE_ALERT" -> {
                        // 🛑 FCM DORMANCY CHECK & ROLE ISOLATION: Keyed by sanitized target_uid + zone_id matching TrackingService & Dispatcher
                        val prefs = getSharedPreferences("system_registry", MODE_PRIVATE)
                        val rawTarget = data["target_uid"]?.takeIf { it.isNotBlank() } ?: avatarName
                        val rawZoneId = data["zone_id"]?.takeIf { it.isNotBlank() } ?: zoneName
                        val targetKey = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(rawTarget)
                        val zoneIdKey = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(rawZoneId)
                        val selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(applicationContext)
                        val isSelfPush = targetKey.equals(com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(selfId), ignoreCase = true)
                        if (!isSelfPush && rawTarget != avatarName &&
                            !com.jdroidx.jfindme.engine.security.PrivacyEngine.isCapabilityAllowedForPeer(
                                applicationContext, targetKey, com.jdroidx.jfindme.engine.security.PrivacyEngine.PERM_GEOFENCE
                            )) {
                            SystemLogger.w(TAG, "FCM_GEOFENCE_BLOCKED: $targetKey lacks PERM_GEOFENCE.")
                            return
                        }
                        val fcmKey = "FCM_ZONE_STATE_${targetKey}_${zoneIdKey}"
                        val lastFcmState = prefs.getString(fcmKey, null)
                        val currentFcmState = when (type) {
                            "GEOFENCE_ENTER" -> "ENTERED"
                            "GEOFENCE_DWELL" -> "DWELLING"
                            "GEOFENCE_EXIT" -> "EXITED"
                            else -> {
                                val upperBody = body.uppercase()
                                when {
                                    upperBody.contains("ENTER") -> "ENTERED"
                                    upperBody.contains("DWELL") -> "DWELLING"
                                    upperBody.contains("EXIT") -> "EXITED"
                                    else -> type
                                }
                            }
                        }

                        val isInitialEvt = data["is_initial"]?.equals("true", ignoreCase = true) == true
                        val isMutedSilent = data["muted_silent"]?.equals("true", ignoreCase = true) == true
                        val eventId = data["event_id"]?.trim().orEmpty()
                        val displayState = if (isInitialEvt && currentFcmState == "ENTERED") "ALREADY_INSIDE" else currentFcmState
                        val normalizedLatch = if (displayState == "ALREADY_INSIDE") "ENTERED" else currentFcmState
                        val evtTs = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()
                        val lastSeenEventId = if (eventId.isNotBlank()) prefs.getString("FCM_LAST_EVENT_ID_${targetKey}_${zoneIdKey}", null) else null
                        if (eventId.isNotBlank() && eventId == lastSeenEventId) {
                            SystemLogger.i(TAG, "FCM_GEOFENCE_DUP_EVENT_ID: '$eventId' already processed. Skipping.")
                        } else if (lastFcmState != null && lastFcmState.equals(normalizedLatch, ignoreCase = true)) {
                            SystemLogger.i(TAG, "FCM_GEOFENCE_DORMANT: Zone '$zoneName' already in state '$normalizedLatch'. Muting notification.")
                        } else {
                            val editor = prefs.edit().putString(fcmKey, normalizedLatch)
                            if (eventId.isNotBlank()) {
                                editor.putString("FCM_LAST_EVENT_ID_${targetKey}_${zoneIdKey}", eventId)
                            }
                            editor.apply()
                            if (!isMutedSilent) {
                                if (zoneName.isNotBlank() && avatarName.isNotBlank()) {
                                    AlertManager.showGeofenceNotification(applicationContext, zoneName, displayState, avatarName, evtTs)
                                } else {
                                    AlertManager.showGeofenceNotification(applicationContext, body)
                                }
                            }
                            com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(applicationContext)
                                .saveGeofenceLog(rawTarget, avatarName.ifBlank { rawTarget }, rawZoneId, zoneName.ifBlank { rawZoneId }, displayState, 0.0, 0.0, evtTs)
                            if (eventId.isNotBlank() && selfId.isNotBlank()) {
                                try {
                                    FirebaseComm.getEventAckRef(eventId, selfId).setValue(
                                        mapOf(
                                            "received_at_ms" to System.currentTimeMillis(),
                                            "channel" to "FCM",
                                            "muted_silent" to isMutedSilent
                                        )
                                    )
                                } catch (ackErr: Exception) {
                                    SystemLogger.w(TAG, "EVENT_ACK_WRITE_SKIPPED: ${ackErr.message}")
                                }
                            }
                        }
                    }
                    "GEOFENCE_ASSIGNMENT" -> {
                        AlertManager.showGeofenceNotification(
                            applicationContext,
                            "New Safe Zone Assigned: $zoneName. Protection active."
                        )
                    }
                    "SOS_ALERT" -> {
                        AlertManager.showSosNotification(applicationContext, avatarName.ifEmpty { "Connected Node" })
                        AlertManager.playRingBeaconAlarm(applicationContext, 20)
                    }
                    "RING_DEVICE" -> {
                        val policy = com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(applicationContext)
                        if (policy.isRemoteRingAllowed()) {
                            val duration = data["duration_sec"]?.toIntOrNull() ?: 30
                            AlertManager.playRingBeaconAlarm(applicationContext, duration)
                        } else {
                            SystemLogger.d(TAG, "RING_DEVICE suppressed by policy.")
                        }
                    }
                    "STOP_RING" -> {
                        AlertManager.stopRingBeaconAlarm()
                    }
                    "BATTERY_LOW" -> {
                        val pct = data["battery_pct"]?.toIntOrNull() ?: 15
                        AlertManager.showLowBatteryNotification(applicationContext, avatarName.ifEmpty { "Monitored Device" }, pct)
                    }
                    "SYSTEM_UPDATE_AVAILABLE", "DOWNLOAD_APK" -> {
                        // [Variables] ver, bld, bldCode, dlUrl, isDownloadOnly, prefs, lastPushBld, lastPushEpoch, now, prompt
                        // [Constants] None
                        // [Dependencies] BuildConfig, ApkInstallerHelper, AlertManager, SystemLogger
                        // [Integration Points] Cloud FCM OTA Push Update Pipeline with 10-Minute Dormancy Deduplication
                        val ver = data["version_name"] ?: (com.jdroidx.jfindme.BuildConfig.VERSION_NAME)
                        val bld = data["version_code"] ?: (com.jdroidx.jfindme.BuildConfig.VERSION_CODE + 1).toString()
                        val bldCode = bld.toIntOrNull() ?: 0
                        val dlUrl = data["download_url"] ?: ""
                        val isDownloadOnly = (data["type"] == "DOWNLOAD_APK" || data["action"] == "DOWNLOAD_ONLY" || data["auto_install"] == "false")

                        // 🛑 FCM DEDUPLICATION GATE: Mute repeated pushes for the same build within 10 minutes
                        val prefs = getSharedPreferences("system_registry", MODE_PRIVATE)
                        val lastPushBld = prefs.getInt("last_fcm_ota_build", -1)
                        val lastPushEpoch = prefs.getLong("last_fcm_ota_epoch", 0L)
                        val now = System.currentTimeMillis()
                        if (bldCode > 0 && bldCode == lastPushBld && (now - lastPushEpoch) < 600_000L) {
                            SystemLogger.w(TAG, "FCM_UPDATE_DORMANT: Build $bldCode notification already pushed recently. Muting duplicate.")
                            return
                        }
                        prefs.edit().putInt("last_fcm_ota_build", bldCode).putLong("last_fcm_ota_epoch", now).apply()

                        // Single authoritative progress notification: Display ONLY if OS did not already render root notification block
                        if (remoteMessage.notification == null) {
                            com.jdroidx.jfindme.utils.ApkInstallerHelper.showUpdateProgressNotification(
                                applicationContext,
                                "jButterFly V$ver (Build $bld)",
                                if (isDownloadOnly) "Downloading update to /sdcard/Download/..." else "System update available. Tap to review."
                            )
                        }

                        val parsedUri = android.net.Uri.parse(dlUrl)
                        val allowedHosts = setOf("github.com", "objects.githubusercontent.com", "firebasestorage.googleapis.com", "jfindme.app")
                        val isTrustedUrl = dlUrl.isNotBlank() && parsedUri.scheme.equals("https", ignoreCase = true) && (parsedUri.host?.lowercase() in allowedHosts)
                        if (isTrustedUrl) {
                            if (isDownloadOnly) {
                                com.jdroidx.jfindme.utils.ApkInstallerHelper.enqueueSystemDownload(
                                    context = applicationContext,
                                    downloadUrl = dlUrl,
                                    fileName = "jButterFly_V${bld}.apk",
                                    title = "jButterFly V$ver Update"
                                )
                            } else {
                                com.jdroidx.jfindme.utils.ApkInstallerHelper.downloadApkInBackground(applicationContext, dlUrl) { success, apkFile ->
                                    if (success && apkFile != null) {
                                        com.jdroidx.jfindme.utils.ApkInstallerHelper.installSilentlyOrPrompt(
                                            context = applicationContext,
                                            apkFile = apkFile,
                                            versionName = ver
                                        )
                                    }
                                }
                            }
                        } else {
                            com.jdroidx.jfindme.utils.SystemUpdateScheduler.triggerImmediateMaintenance(applicationContext)
                        }
                    }
                    "PING_LOCATION", "POKE_DEVICE", "REQUEST_LOCATION", "REMOTE_WAKEUP", "SMART_REAL_TIME_BURST", "ON_DEMAND_BURST" -> {
                        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(applicationContext)
                        if (!eligibility.canExecutePing) {
                            SystemLogger.w(TAG, "REMOTE_LOCATION_WAKEUP ($type) suppressed by EligibilityGuard (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}, ghost=${eligibility.isGhostMode}).")
                            return
                        }
                        val burstDur = data["burst_duration_ms"]?.toLongOrNull() ?: 60_000L
                        val burstInterval = data["burst_interval_ms"]?.toLongOrNull() ?: 5_000L
                        SystemLogger.w(TAG, "REMOTE_LOCATION_WAKEUP ($type): High-priority burst (${burstInterval}ms for ${burstDur / 1000}s) + immediate fix.")
                        if (com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver.isTrackingServiceRunning(applicationContext)) {
                            com.jdroidx.jfindme.engine.location.LocationEngine.requestOnDemandBurst(
                                applicationContext,
                                burstDur,
                                burstInterval
                            )
                        } else {
                            // Persist burst window so TrackingService picks it up on wakeup (fixes #4 dropped broadcast)
                            getSharedPreferences("system_registry", MODE_PRIVATE).edit()
                                .putLong("pref_pending_burst_until", System.currentTimeMillis() + burstDur.coerceIn(10_000L, 180_000L))
                                .putLong("pref_pending_burst_interval_ms", burstInterval.coerceIn(3_000L, 15_000L))
                                .apply()
                            try {
                                val svcIntent = android.content.Intent(applicationContext, TrackingService::class.java).apply {
                                    action = TrackingService.ACTION_START_TRACKING
                                }
                                com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.startForegroundServiceCompat(applicationContext, svcIntent)
                            } catch (_: Exception) {}
                        }
                        requestImmediateLocationAndBroadcast()
                    }
                    "UNLINK_REQUEST" -> {
                        AlertManager.showDeviceSharingNotification(
                            applicationContext,
                            "Unlink Request",
                            body.ifEmpty { "Connection unlink request received. Tap to review in Network Gateway." }
                        )
                    }
                    "UNLINK_CANCELLED" -> {
                        AlertManager.showDeviceSharingNotification(
                            applicationContext,
                            "Unlink Cancelled",
                            body.ifEmpty { "Unlink request was cancelled. Connection restored." }
                        )
                    }
                    "DEVICE_SYNC", "DEVICE_SHARING_SYNC" -> {
                        val epochMs = data["epoch_ms"]?.toLongOrNull() ?: System.currentTimeMillis()
                        val expiresAt = data["expires_at"]?.toLongOrNull() ?: (epochMs + 86400000L)
                        val syncSessionId = data["sync_session_id"] ?: ""
                        val selfId = com.jdroidx.jfindme.utils.RegistryManager.getAgentId(applicationContext)
                        val peerId = data["peer_id"] ?: ""
                        if (!com.jdroidx.jfindme.utils.IdSanitizer.isAgentIdValid(peerId)) {
                            SystemLogger.w(TAG, "FCM DEVICE_SYNC rejected: invalid peerId='$peerId'")
                            return
                        }
                        val peerName = data["peer_name"] ?: peerId
                        val peerRole = data["peer_role"] ?: data["role"] ?: "Member"
                        val myRole = data["my_role"] ?: if (peerRole.contains("Child", ignoreCase = true)) "Parent / Guardian"
                                       else if (peerRole.contains("Guardian", ignoreCase = true) || peerRole.contains("Parent", ignoreCase = true)) "Child"
                                       else "Member"
                        val groupId = data["group_id"] ?: ""

                        // ⏱️ 24-Hour Expiration Sentinel: Reject and auto-revoke stale sharing commands via Push
                        if (System.currentTimeMillis() > expiresAt) {
                            SystemLogger.w(TAG, "⏱️ FCM DEVICE_SYNC command expired (>24h). Discarding.")
                            if (selfId.isNotBlank()) {
                                com.jdroidx.jfindme.data.remote.FirebaseComm.getDeviceRef(selfId).child("commands_ack").child("device_sync").setValue(mapOf(
                                    "status" to "EXPIRED",
                                    "sync_session_id" to syncSessionId,
                                    "peer_id" to peerId,
                                    "role" to peerRole,
                                    "reason" to "Push sync request exceeded 24-hour acceptance window",
                                    "timestamp" to System.currentTimeMillis()
                                ))
                            }
                            return
                        }

                        if (peerId.isNotBlank()) {
                            val powerManager = getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
                            val syncWakeLock = powerManager?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "jFindMe::FcmDeviceSyncWakeLock")
                            try {
                                syncWakeLock?.acquire(10000L) // 10-second Doze bypass window
                                val sLocalDb = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(applicationContext)
                                val pairId = "PAIR_${selfId}_${peerId}"
                                com.jdroidx.jfindme.data.local.tables.DevicePairingTable.logPairingWithRoles(
                                    sLocalDb.writableDatabase,
                                    pairId,
                                    selfId,
                                    peerId,
                                    myRole,
                                    peerRole,
                                    null,
                                    "PAIRED"
                                )
                                val isFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(peerRole)
                                val selfName = com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(applicationContext).ifBlank { selfId }
                                sLocalDb.saveRosterNode(peerId, peerName, peerRole, "ACTIVE", false, isFriend, activeGroupId = groupId)
                                sLocalDb.saveRosterNode(selfId, selfName, myRole, "ACTIVE", false, false, activeGroupId = groupId)
                                sLocalDb.appendValidLinkedAgent(selfId, peerId)
                                sLocalDb.appendValidLinkedAgent(peerId, selfId)
                                sLocalDb.updateCitizenRole(peerId, if (isFriend) "None" else peerRole, if (isFriend) peerRole else "None", isFriend, groupId)

                                val refreshIntent = android.content.Intent("com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED").apply {
                                    setPackage(applicationContext.packageName)
                                    putExtra("category", "ROSTER")
                                    putExtra("EXTRA_CATEGORY", "ROSTER")
                                }
                                applicationContext.sendBroadcast(refreshIntent)

                                AlertManager.showDeviceSharingNotification(
                                    applicationContext,
                                    "Device Synchronized",
                                    "$peerName is now synced with your device as [$peerRole] in circle $groupId."
                                )

                                com.jdroidx.jfindme.data.remote.FirebaseComm.getDeviceRef(selfId).child("commands_ack").child("device_sync").setValue(mapOf(
                                    "status" to "ACKNOWLEDGED",
                                    "sync_session_id" to syncSessionId,
                                    "peer_id" to peerId,
                                    "role" to peerRole,
                                    "my_role" to myRole,
                                    "timestamp" to System.currentTimeMillis()
                                ))
                            } catch (e: Exception) {
                                SystemLogger.e(TAG, "FCM DEVICE_SYNC error: ${e.message}")
                            } finally {
                                if (syncWakeLock?.isHeld == true) syncWakeLock.release()
                            }
                        }
                    }
                    "BUTTERFLY_INVITATION" -> {
                        val ptName = data["point_name"] ?: body
                        val ptId = data["point_id"] ?: ""
                        AlertManager.showButterflyInvitationNotification(
                            context = applicationContext,
                            pointId = ptId,
                            pointName = ptName,
                            creatorName = avatarName.ifEmpty { "Host" }
                        )
                        val refreshIntent = android.content.Intent("com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED").apply {
                            setPackage(applicationContext.packageName)
                            putExtra("category", "BUTTERFLY_POINT")
                            putExtra("EXTRA_CATEGORY", "BUTTERFLY_POINT")
                        }
                        applicationContext.sendBroadcast(refreshIntent)
                    }
                    "BUTTERFLY_RESPONSE" -> {
                        val ptName = data["point_name"] ?: "Butterfly Point"
                        val updateMsg = body.ifEmpty { "Member responded to rendezvous." }
                        AlertManager.showButterflyNudgeNotification(
                            context = applicationContext,
                            pointName = ptName,
                            message = updateMsg
                        )
                        val refreshIntent = android.content.Intent("com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED").apply {
                            setPackage(applicationContext.packageName)
                            putExtra("category", "BUTTERFLY_POINT")
                            putExtra("EXTRA_CATEGORY", "BUTTERFLY_POINT")
                        }
                        applicationContext.sendBroadcast(refreshIntent)
                    }
                    else -> {
                        AlertManager.showGeofenceNotification(applicationContext, body)
                    }
                }
            }

            // [Variables] title, body | [Constants] None | [Dependencies] AlertManager, persistAlertNotification | [Integration Points] AlertHistoryTable, SQLite
            // 2. Process Standard Notification Payload (GAP-11: Persist background FCM push notification to SQLite alert_history)
            remoteMessage.notification?.let {
                val title = it.title ?: "Mission Sentinel"
                val body = it.body ?: "Perimeter alert received."
                persistAlertNotification("PUSH_NOTIFICATION", "", "$title: $body")
                AlertManager.showGeofenceNotification(applicationContext, "$title: $body")
            }
        } catch (fatal: Exception) {
            SystemLogger.e(TAG, "FCM_PROCESS_FATAL_ERROR", fatal)
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        SystemLogger.i(TAG, "FCM_TOKEN_REFRESHED: $token")

        // Persist token in system registry
        val prefs = getSharedPreferences("system_registry", MODE_PRIVATE)
        prefs.edit().putString("fcm_token", token).apply()

        // Sync token to Cloud Matrix for targeted messaging
        val myUid = FirebaseAuth.getInstance().uid
        if (myUid != null) {
            FirebaseComm.resolveHardwareIdentity(myUid) { agentId ->
                val finalId = agentId ?: myUid
                FirebaseComm.devicesRef.child(finalId).child("Identity").child("fcm_token").setValue(token)
            }
        }
    }

    /**
     * 🛰️ Silent High-Priority Location Wakeup ("Find My Phone" style)
     * Obtains immediate high-accuracy GPS fix even when the app is backgrounded or screen is locked.
     */
    @android.annotation.SuppressLint("MissingPermission")
    private fun requestImmediateLocationAndBroadcast() {
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(applicationContext)
        if (!eligibility.canDispatchCloud) {
            SystemLogger.w(TAG, "Immediate FCM location fetch suppressed by EligibilityGuard (cloudSync=${eligibility.isCloudSyncAllowed}, auth=${eligibility.isAuthenticated}, ghost=${eligibility.isGhostMode}).")
            return
        }
        val powerManager = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
        val wakeLock = powerManager.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "jFindMe::FcmLocationWakeLock")
        try {
            wakeLock.acquire(15000L) // 15-second burst
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(applicationContext)
                    val acq = com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.acquireWithFallback(
                        context = applicationContext,
                        priority = com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        freshTimeoutSec = 8L,
                        cacheTimeoutSec = 2L
                    )
                    val loc = acq.location
                    if (loc != null && (loc.latitude != 0.0 || loc.longitude != 0.0)) {
                        SystemLogger.i(TAG, "IMMEDIATE_FCM_FIX (${acq.sourceTier}): Lat=${loc.latitude}, Lng=${loc.longitude}")
                        val userLoc = com.jdroidx.jfindme.data.model.UserLocationFactory.buildFromLocation(
                            context = applicationContext,
                            location = loc,
                            agentId = agentId,
                            applyPrivacyPerturbation = true
                        )
                        com.jdroidx.jfindme.engine.sync.TelemetryFailoverRouter.dispatchLocationWithFailover(applicationContext, userLoc)
                    } else {
                        com.jdroidx.jfindme.engine.location.LocationAcquisitionGateway.dispatchCellularOnlyHeartbeat(
                            applicationContext, agentId, acq.cellData, "FCM_WAKEUP_CELL_ONLY"
                        )
                    }
                } catch (inner: Exception) {
                    SystemLogger.e(TAG, "Immediate location fetch failed", inner)
                } finally {
                    if (wakeLock.isHeld) wakeLock.release()
                }
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Immediate location wakeLock failed", e)
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    /**
     * [Variables] db: SQLiteDatabase, severity: String
     * [Constants] None
     * [Dependencies] AlertHistoryTable, DatabaseHelper, SystemLogger
     * [Integration Points] FCMService -> AlertHistoryTable (GAP-06 Remediation)
     */
    private fun persistAlertNotification(type: String, agentId: String, details: String, zoneId: String = "") {
        try {
            val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(applicationContext).writableDatabase
            val severity = when (type) {
                "SOS_ALERT" -> "CRITICAL"
                "GEOFENCE_EXIT", "BATTERY_LOW" -> "HIGH"
                "GEOFENCE_ENTER", "BUTTERFLY_INVITATION" -> "MEDIUM"
                else -> "INFO"
            }
            com.jdroidx.jfindme.data.local.tables.AlertHistoryTable.logAlert(
                db = db,
                agentId = agentId.ifBlank { "Cloud Sentinel" },
                alertType = type,
                details = details,
                timestamp = System.currentTimeMillis(),
                zoneId = zoneId,
                severity = severity
            )
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to persist alert to SQLite: ${e.message}")
        }
    }
}
