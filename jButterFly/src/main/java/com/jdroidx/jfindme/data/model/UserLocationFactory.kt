package com.jdroidx.jfindme.data.model

import android.content.Context
import android.location.Location
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.data.repository.DeviceRepository
import com.jdroidx.jfindme.engine.location.GeohashHelper
import com.jdroidx.jfindme.engine.security.PrivacyEngine
import com.jdroidx.jfindme.utils.AvatarLoader
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager

/**
 * [Variables] resolvedAvatarId, resolvedUserName, effectiveLat, effectiveLng, curBattery, isCharging
 * [Constants] None
 * [Dependencies] DeviceRepository, DeviceIdentityHelper, AvatarLoader, GeohashHelper, PrivacyEngine, RegistryManager
 * [Integration Points] TrackingService, SimForensicWorker, LocationWatchdogWorker, StealthAlarmSentinelEngine, LocationReceiver, FCMService
 *
 * Unified OOPS/MVC UserLocation Factory.
 * Centralizes avatar resolution, privacy perturbation, geohash encoding, and UserLocation assembly.
 */
object UserLocationFactory {

    @JvmStatic
    @JvmOverloads
    fun buildFromLocation(
        context: Context,
        location: Location,
        agentId: String = DeviceIdentityHelper.getOrGenerateAgentId(context.applicationContext ?: context),
        applyPrivacyPerturbation: Boolean = true,
        timestampMs: Long = System.currentTimeMillis()
    ): UserLocation {
        val appContext = context.applicationContext ?: context
        val prefs = appContext.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val repo = DeviceRepository.getInstance(appContext)
        val deviceId = DeviceIdentityHelper.getHardwareUid(appContext)

        val ssotAvatar = repo.getDeviceCentricAvatar(agentId)
        val ssotName = repo.getDeviceCentricName(agentId)
        val rawBaseId = prefs.getInt("equipped_avatar_id", 1)
        val dynamicIdx = AvatarLoader.getResolvedAvatarIndex(rawBaseId)
        val photoSeq = prefs.getInt("custom_avatar_seq", 1)
        val customAvatarTag = String.format(java.util.Locale.US, "AV_%s_%02d", agentId, photoSeq)

        val resolvedAvatarId = when {
            ssotAvatar.isNotEmpty() && ssotAvatar != "butterfly" && ssotAvatar != "1" -> ssotAvatar
            dynamicIdx == -1 -> customAvatarTag
            dynamicIdx > 0 -> "avatar_custom_$dynamicIdx"
            else -> "butterfly"
        }

        val resolvedUserName = if (ssotName.isNotEmpty() &&
            !ssotName.startsWith("Agent_", true) &&
            !ssotName.equals("Active Tracker", true)
        ) {
            ssotName
        } else {
            RegistryManager.getUserNickname(appContext)
        }

        val tier = PrivacyEngine.getPrivacyTier(appContext)
        val (effectiveLat, effectiveLng) = if (applyPrivacyPerturbation && tier == PrivacyEngine.PrivacyTier.FUZZY) {
            PrivacyEngine.applyFuzzyPerturbation(location.latitude, location.longitude)
        } else {
            Pair(location.latitude, location.longitude)
        }

        val (curBattery, isCharging) = DeviceIdentityHelper.getResolvedBatteryAndCharging(appContext)
        val isSos = prefs.getBoolean("is_sos_active", false)

        return UserLocation(
            userId = agentId,
            deviceId = deviceId,
            latitude = effectiveLat,
            longitude = effectiveLng,
            geohash = GeohashHelper.encode(effectiveLat, effectiveLng),
            bearing = location.bearing,
            speed = location.speed,
            accuracy = location.accuracy,
            altitude = location.altitude,
            batteryLevel = curBattery,
            isSosActive = isSos,
            timestamp = FirebaseComm.getForensicTimestamp(timestampMs),
            allowDependents = prefs.getBoolean("allow_dependents", true),
            active_group = prefs.getString("active_group", "") ?: "",
            isForensicAudit = true,
            userName = resolvedUserName,
            avatar_id = resolvedAvatarId
        ).apply {
            this.isCharging = isCharging
        }
    }
}
