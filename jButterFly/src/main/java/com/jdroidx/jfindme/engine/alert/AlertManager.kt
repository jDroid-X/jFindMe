package com.jdroidx.jfindme.engine.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.*
import androidx.core.app.NotificationCompat
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * ============================================================================
 * [Variables]          : vibrator, notificationManager, policy
 * [Constants]          : TAG = "AlertManager", CHANNEL_ID = "sos_alerts", NOTIFICATION_ID = 911
 * [Dependencies]       : NotificationPolicyController, SystemLogger, NotificationCompat
 * [Integration Points] : AcousticSirenActivity, FCMService, NotifActivity
 * ============================================================================
 * AlertManager: Handles emergency SOS signaling and notifications.
 * Integration Fix: Ensure singleton object accessibility.
 */
object AlertManager {
    private const val TAG = "AlertManager"
    private const val CHANNEL_ID = "sos_alerts"
    private const val NOTIFICATION_ID = 911

    @JvmStatic
    @JvmOverloads
    fun vibrate(context: Context, durationMs: Long = 300) {
        try {
            val policy = NotificationPolicyController.getInstance(context)
            if (policy.isAllNotificationsOff()) {
                SystemLogger.d(TAG, "Vibrate suppressed by NotificationPolicyController.")
                return
            }

            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val hapticEnabled = prefs.getBoolean("pref_haptic_feedback", true)
            if (!hapticEnabled) return

            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (e: Exception) { }
    }

    @JvmStatic
    fun triggerLocalSOSFeedback(context: Context) {
        try {
            val policy = NotificationPolicyController.getInstance(context)
            if (!policy.isSosOverrideAllowed() || policy.isAllNotificationsOff()) {
                SystemLogger.d(TAG, "Local SOS haptic feedback suppressed by NotificationPolicyController.")
                return
            }

            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val hapticEnabled = prefs.getBoolean("pref_haptic_feedback", true)
            if (!hapticEnabled) return

            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(500)
            }
        } catch (e: Exception) { }
    }

    @JvmStatic
    fun showSosNotification(context: Context, userName: String) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isSosOverrideAllowed()) {
            SystemLogger.d(TAG, "SOS notification suppressed by policy.")
            return
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Emergency SOS", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "High priority emergency alerts"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("EMERGENCY SOS: $userName")
            .setContentText("User has triggered an emergency signal! Check map.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
        SystemLogger.w(TAG, "SOS_NOTIFICATION_POSTED for $userName")
    }

    private const val CHANNEL_BATTERY_ID = "battery_alerts"
    private const val NOTIFICATION_BATTERY_ID = 912
    private val geoNotifIdCounter = java.util.concurrent.atomic.AtomicInteger(9200)
    private var mediaPlayer: android.media.MediaPlayer? = null
    // 🛡️ FIX-2: Use application context to avoid Activity leak; hold as instance field for lifecycle sync
    private var applicationContext: android.content.Context? = null

    @JvmStatic
    @Synchronized
    fun playRingBeaconAlarm(context: Context, durationSeconds: Int = 30) {
        try {
            val policy = NotificationPolicyController.getInstance(context)
            if (!policy.isSosOverrideAllowed() || policy.isAllNotificationsOff()) {
                SystemLogger.d(TAG, "playRingBeaconAlarm suppressed by NotificationPolicyController.")
                return
            }

            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val audioEnabled = prefs.getBoolean("pref_audio_alerts", true)
            if (!audioEnabled) {
                // If audio disabled, only trigger haptic if enabled
                triggerLocalSOSFeedback(context)
                return
            }

            stopRingBeaconAlarm()
            val alertUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            if (alertUri == null) {
                SystemLogger.w(TAG, "No default alarm/ringtone URI available; falling back to haptic only.")
                triggerLocalSOSFeedback(context)
                return
            }

            // 🛡️ FIX-2: Store app context reference for safe MediaPlayer ownership transfer
            val appCtx = applicationContext ?: context.applicationContext
            applicationContext = appCtx

            mediaPlayer = android.media.MediaPlayer().apply {
                setDataSource(appCtx, alertUri)
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                setOnPreparedListener { start() }
                prepareAsync()
            }

            // Vibrate synchronously with pattern
            triggerLocalSOSFeedback(context)

            // Auto stop after duration
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                stopRingBeaconAlarm()
            }, durationSeconds * 1000L)

            SystemLogger.w(TAG, "ACOUSTIC_RING_BEACON_ACTIVE: Playing alarm for ${durationSeconds}s")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Failed to play acoustic beacon", e)
        }
    }

    @JvmStatic
    @Synchronized
    fun stopRingBeaconAlarm() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
            }
            mediaPlayer = null
            applicationContext = null
            SystemLogger.i(TAG, "ACOUSTIC_RING_BEACON_STOPPED")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Error stopping ring beacon", e)
        }
    }

    /** 🛡️ FIX-2: Release MediaPlayer if alarm is playing during app shutdown */
    @JvmStatic
    @Synchronized
    fun releaseMediaPlayer() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
            mediaPlayer = null
            applicationContext = null
            SystemLogger.i(TAG, "ACOUSTIC_MEDIA_PLAYER_RELEASED_SHUTDOWN")
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Error releasing media player", e)
        }
    }

    @JvmStatic
    fun showLowBatteryNotification(context: Context, deviceName: String, batteryPct: Int) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isBatteryAllowed()) {
            SystemLogger.d(TAG, "Low battery notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_BATTERY_ID, "Battery Sentinel", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Monitored device battery level alerts"
                enableLights(true)
                lightColor = android.graphics.Color.YELLOW
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_BATTERY_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
            .setContentTitle("⚠️ Low Battery Alert: $deviceName")
            .setContentText("Device battery has dropped to $batteryPct%. Remind them to charge soon.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_BATTERY_ID, notification)
        SystemLogger.w(TAG, "LOW_BATTERY_ALERT_POSTED for $deviceName ($batteryPct%)")
    }

    @JvmStatic
    fun triggerGeofenceHapticAlert(context: Context) {
        try {
            val policy = NotificationPolicyController.getInstance(context)
            if (!policy.isGeofenceAllowed()) {
                SystemLogger.d(TAG, "Geofence haptic alert suppressed by NotificationPolicyController.")
                return
            }

            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val hapticMaster = prefs.getBoolean("pref_haptic_feedback", true)
            if (!hapticMaster) return

            val is10Sec = prefs.getBoolean("pref_geofence_persistent_haptic", false)
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (is10Sec) {
                // 🚀 Continuous 10-Second Alert Pattern (10 pulses: 800ms buzz + 200ms pause)
                val pattern = LongArray(20)
                for (i in 0 until 10) {
                    pattern[i * 2] = 200L     // pause
                    pattern[i * 2 + 1] = 800L // vibration buzz
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(pattern, -1)
                }
                SystemLogger.w(TAG, "GEOFENCE_10SEC_HAPTIC: 10-second continuous vibration alert triggered.")
            } else {
                // One-time only quick alert (500ms)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(500L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(500L)
                }
            }
        } catch (e: Exception) {
            SystemLogger.e(TAG, "Geofence haptic alert error", e)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun showGeofenceNotification(
        context: Context,
        zoneName: String,
        transitionName: String,
        userName: String,
        eventTimestampMs: Long = System.currentTimeMillis()
    ) {
        val shortTime = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(eventTimestampMs))
        val timeStr = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(eventTimestampMs))
        val dateStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(eventTimestampMs))
        val verb = when {
            transitionName.contains("ALREADY", ignoreCase = true) || transitionName.contains("INITIAL", ignoreCase = true) -> "is already inside"
            transitionName.contains("ENTER", ignoreCase = true) || transitionName.equals("IN", ignoreCase = true) -> "entered"
            transitionName.contains("DWELL", ignoreCase = true) -> "remained inside"
            else -> "exited"
        }
        val title = zoneName
        val summarySentence = "$userName $verb $zoneName at $shortTime"
        val expandedDetails = "$userName $verb $zoneName at $shortTime\nDevice: $userName\nSafe Zone: $zoneName\nStatus: $transitionName\nDate: $dateStr • Time: $timeStr"
        showGeofenceNotificationInternal(context, title, summarySentence, expandedDetails, eventTimestampMs)
    }

    @JvmStatic
    fun showGeofenceNotification(context: Context, payload: String) {
        val now = System.currentTimeMillis()
        val timeStr = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(now))
        val dateStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(now))
        val expanded = if (payload.contains("Date:", ignoreCase = true)) payload else "$payload\n\n🕒 Date: $dateStr | Time: $timeStr"
        showGeofenceNotificationInternal(context, "📍 Safe Zone Alert • $timeStr", payload, expanded, now)
    }

    private fun showGeofenceNotificationInternal(
        context: Context,
        title: String,
        contentText: String,
        expandedText: String,
        now: Long
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isGeofenceAllowed()) {
            SystemLogger.d(TAG, "Geofence notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val geoChannelId = "geofence_sentinel"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 🚀 QA Fix: Elevated to IMPORTANCE_HIGH to mathematically guarantee Heads-Up physical drop-down UI!
            val channel = NotificationChannel(geoChannelId, "Geofence Sentinel", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Dependent perimeter transitions"
                enableLights(true)
                lightColor = android.graphics.Color.BLUE
                enableVibration(true) // Required for Heads-Up trigger!
            }
            notificationManager.createNotificationChannel(channel)
        }

        val timeFormat = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault())
        val dateFormat = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
        val timeStr = timeFormat.format(java.util.Date(now))
        val dateStr = dateFormat.format(java.util.Date(now))

        val tapIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.management.GeofenceNotificationActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = android.app.PendingIntent.getActivity(
            context,
            (now % 10000).toInt(),
            tapIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            else
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, geoChannelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setSubText(dateStr)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setContentIntent(tapPendingIntent)
            .setShowWhen(true)
            .setWhen(now)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(geoNotifIdCounter.getAndIncrement(), notification)
        triggerGeofenceHapticAlert(context)
        try {
            val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).writableDatabase
            com.jdroidx.jfindme.data.local.tables.InboxMessageTable.createTable(db)
            val meta = org.json.JSONObject().apply {
                put("channel", geoChannelId)
                put("date", dateStr)
                put("time", timeStr)
            }.toString()
            com.jdroidx.jfindme.data.local.tables.InboxMessageTable.insert(
                db,
                com.jdroidx.jfindme.data.local.tables.InboxMessageTable.InboxMessage(
                    senderUid = "GEOFENCE_SENTINEL",
                    senderName = "Safe Zone Sentinel",
                    messageType = "GEOFENCE",
                    title = title,
                    body = expandedText,
                    priority = "HIGH",
                    isRead = false,
                    metadataJson = meta,
                    createdAt = now
                )
            )
        } catch (_: Exception) {}
        SystemLogger.i(TAG, "GEOFENCE_UI_ALERT_POSTED: $contentText [$dateStr $timeStr]")
    }

    // [Variables] notificationManager, channelId, notificationId, now, timeStr, dateStr, notification
    // [Constants] None | [Dependencies] NotificationCompat, NotificationManager, SystemLogger
    // [Integration Points] TrackingService, FCMService, DeviceSharingHub
    @JvmStatic
    fun showProfileIncompleteNotification(context: Context, missingFieldsSummary: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "profile_completion_reminder"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Profile Completion Alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminds operator of pending mandatory profile fields after partial save"
            }
            notificationManager.createNotificationChannel(channel)
        }
        val intent = android.content.Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.settings.ProfileActivity")
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            9042,
            intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            else
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("⚠️ Profile Saved (Missing Mandatory Items)")
            .setContentText("Pending: $missingFieldsSummary")
            .setStyle(NotificationCompat.BigTextStyle().bigText("All entered details were saved. Mandatory items not updated yet:\n$missingFieldsSummary"))
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(9042, notification)
    }

    @JvmStatic
    fun showDeviceSharingNotification(context: Context, title: String, message: String) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isDeviceSharingAllowed()) {
            SystemLogger.d(TAG, "Device sharing notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "device_sharing_sync"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Device Sharing & Mesh Sync", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Mutual device pairing and mesh roster synchronization alerts"
                enableLights(true)
                lightColor = android.graphics.Color.CYAN
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val now = System.currentTimeMillis()
        val timeFormat = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault())
        val dateFormat = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
        val timeStr = timeFormat.format(java.util.Date(now))
        val dateStr = dateFormat.format(java.util.Date(now))

        val intent = android.content.Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.group.FamilyFriendsActivity")
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            (now % 10000).toInt(),
            intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            else
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("📱 $title • $timeStr")
            .setSubText(dateStr)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\n🕒 Date: $dateStr | Time: $timeStr"))
            .setContentIntent(pendingIntent)
            .setShowWhen(true)
            .setWhen(now)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(geoNotifIdCounter.getAndIncrement(), notification)
        triggerGeofenceHapticAlert(context)
        try {
            val db = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(context).writableDatabase
            com.jdroidx.jfindme.data.local.tables.AlertHistoryTable.logAlert(
                db,
                agentId = "DEVICE_SHARING",
                alertType = "DEVICE_PAIR_LINK",
                details = "$title: $message",
                timestamp = now,
                severity = "INFO"
            )
        } catch (ignored: Exception) {}
        SystemLogger.i(TAG, "DEVICE_SHARING_NOTIFICATION_POSTED: $title - $message")
    }

    @JvmStatic
    fun showButterflyInvitationNotification(
        context: Context,
        pointId: String,
        pointName: String,
        creatorName: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isButterflyAllowed()) {
            SystemLogger.d(TAG, "Butterfly invitation notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "butterfly_point_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Butterfly Point Rendezvous", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tactical Butterfly Point Rendezvous Invitations"
                enableLights(true)
                lightColor = android.graphics.Color.MAGENTA
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = (System.currentTimeMillis() % 10000).toInt()

        // [Variables] contentIntent, pContentIntent | [Constants] EXTRA_FOCUS_BUTTERFLY_POINT_ID | [Dependencies] Intent, PendingIntent | [Integration Points] MapActivity decoupling
        // Content intent: Opens MapActivity focused on the Butterfly Point (Decoupled component binding)
        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_FOCUS_BUTTERFLY_POINT_ID", pointId)
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        // [Variables] acceptIntent, rejectIntent, pAcceptIntent, pRejectIntent
        // [Constants] ACTION_BUTTERFLY_ACCEPT, ACTION_BUTTERFLY_REJECT
        // [Dependencies] Intent, PendingIntent, ButterflyPointActionReceiver
        // [Integration Points] Butterfly Point rendezvous push notification interactive response buttons
        // Action Intent: ACCEPT (Explicit component target prevents OS implicit broadcast drop on exported=false)
        val acceptIntent = Intent("com.jdroidx.jfindme.ACTION_BUTTERFLY_ACCEPT").apply {
            setClass(context, com.jdroidx.jfindme.receiver.ButterflyPointActionReceiver::class.java)
            setPackage(context.packageName)
            putExtra("point_id", pointId)
            putExtra("notification_id", notificationId)
        }
        val pAcceptIntent = android.app.PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            acceptIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Action Intent: REJECT (Explicit component target prevents OS implicit broadcast drop on exported=false)
        val rejectIntent = Intent("com.jdroidx.jfindme.ACTION_BUTTERFLY_REJECT").apply {
            setClass(context, com.jdroidx.jfindme.receiver.ButterflyPointActionReceiver::class.java)
            setPackage(context.packageName)
            putExtra("point_id", pointId)
            putExtra("notification_id", notificationId)
        }
        val pRejectIntent = android.app.PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            rejectIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("🦋 Butterfly Rendezvous: $pointName")
            .setContentText("Invited by $creatorName. Tap to open tactical map.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Rendezvous invitation for '$pointName' initiated by $creatorName. Select Accept to participate or Reject to decline."))
            .setContentIntent(pContentIntent)
            .addAction(android.R.drawable.checkbox_on_background, "ACCEPT", pAcceptIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "REJECT", pRejectIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "BUTTERFLY_INVITATION_NOTIFICATION_POSTED: id=$pointId by=$creatorName")
    }

    // [Variables] notificationManager, channelId, notificationId, contentIntent, pContentIntent, builder | [Constants] "device_sharing_invitations" | [Dependencies] NotificationCompat, NotificationChannel, PendingIntent, SystemLogger | [Integration Points] TrackingService, Device Sharing Notifications
    @JvmStatic
    fun showDeviceSharingNotification(
        context: Context,
        shareId: String,
        sharerName: String,
        sharerDeviceId: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isDeviceSharingAllowed()) {
            SystemLogger.d(TAG, "Device sharing invitation notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "device_sharing_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Device Sharing Notifications", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Co-Guardian and Device Sharing Invitations"
                enableLights(true)
                lightColor = android.graphics.Color.CYAN
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = (System.currentTimeMillis() % 10000).toInt() + 20000

        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_DEVICE_SHARING_ID", shareId)
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setContentTitle("📲 Device Sharing Active")
            .setContentText("$sharerName ($sharerDeviceId) shared device telemetry with you as Co-Guardian.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$sharerName ($sharerDeviceId) has added you as Co-Guardian. Live telemetry and tracking are now synchronized."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pContentIntent)

        notificationManager.notify(notificationId, builder.build())
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "DEVICE_SHARING_NOTIFICATION_POSTED: id=$shareId from=$sharerName")
    }

    // [Variables] notificationManager: NotificationManager, channelId: String, notificationId: Int, contentIntent: Intent, pContentIntent: PendingIntent, notification: Notification
    // [Constants] None
    // [Dependencies] NotificationCompat, NotificationManager, Intent, PendingIntent, SystemLogger
    // [Integration Points] TrackingService, ButterflyPointEngine, MapActivity
    @JvmStatic
    fun showButterflyArrivalNotification(
        context: Context,
        pointName: String,
        deviceName: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isButterflyAllowed()) {
            SystemLogger.d(TAG, "Butterfly arrival notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "butterfly_point_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Butterfly Point Rendezvous", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tactical Butterfly Point Rendezvous Notifications"
                enableLights(true)
                lightColor = android.graphics.Color.GREEN
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = 88000 + (System.currentTimeMillis() % 1000).toInt()
        // [Variables] contentIntent, pContentIntent | [Constants] FLAGS | [Dependencies] Intent, PendingIntent | [Integration Points] MapActivity decoupling
        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("🎯 Rendezvous Reached: $pointName")
            .setContentText("$deviceName arrived at Butterfly Point '$pointName'.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("🎯 Arrival Confirmed: $deviceName has reached the rendezvous perimeter for '$pointName'."))
            .setContentIntent(pContentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "BUTTERFLY_ARRIVAL_NOTIFICATION_POSTED: $pointName by $deviceName")
    }

    @JvmStatic
    fun showButterflyNudgeNotification(
        context: Context,
        pointName: String,
        message: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isButterflyAllowed()) {
            SystemLogger.d(TAG, "Butterfly nudge notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "butterfly_point_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Butterfly Point Rendezvous", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tactical Butterfly Point Rendezvous Notifications"
                enableLights(true)
                lightColor = android.graphics.Color.YELLOW
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = 89000 + (System.currentTimeMillis() % 1000).toInt()
        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("🦋 Rendezvous Nudge: $pointName")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pContentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "BUTTERFLY_NUDGE_NOTIFICATION_POSTED: $pointName")
    }

    // [Variables] notificationManager, channelId, notificationId, contentIntent, pContentIntent, message, notification
    // [Constants] TAG
    // [Dependencies] NotificationCompat, NotificationManager, PendingIntent, SystemLogger
    // [Integration Points] TrackingService.kt (onChildChanged), MapActivity
    @JvmStatic
    fun showButterflyTimeExtensionNotification(
        context: Context,
        pointName: String,
        newTimeStr: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isButterflyAllowed()) {
            SystemLogger.d(TAG, "Butterfly extension notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "butterfly_point_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Butterfly Point Rendezvous", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tactical Butterfly Point Rendezvous Notifications"
                enableLights(true)
                lightColor = android.graphics.Color.CYAN
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = 89200 + (System.currentTimeMillis() % 1000).toInt()
        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val message = "Meeting time extended to $newTimeStr"
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("⏰ Rendezvous Extended: $pointName")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pContentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "BUTTERFLY_EXTENSION_NOTIFICATION_POSTED: $pointName -> $newTimeStr")
    }

    // [Variables] notificationManager, channelId, notificationId, contentIntent, pContentIntent, message, notification
    // [Constants] TAG
    // [Dependencies] NotificationCompat, NotificationManager, PendingIntent, SystemLogger
    // [Integration Points] ButterflyPointEngine.kt (startActivePointPeerSync), MapActivity
    @JvmStatic
    fun showButterflyQuorumNotification(
        context: Context,
        pointName: String
    ) {
        val policy = NotificationPolicyController.getInstance(context)
        if (!policy.isButterflyAllowed()) {
            SystemLogger.d(TAG, "Butterfly quorum notification suppressed by policy.")
            return
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "butterfly_point_invitations"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Butterfly Point Rendezvous", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tactical Butterfly Point Rendezvous Notifications"
                enableLights(true)
                lightColor = android.graphics.Color.GREEN
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = 89400 + (System.currentTimeMillis() % 1000).toInt()
        val contentIntent = Intent().apply {
            setClassName(context, "com.jdroidx.jfindme.ui.map.MapActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pContentIntent = android.app.PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE else android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val message = "All group members have successfully arrived at $pointName!"
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("🎉 Full Quorum Assembled: $pointName")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pContentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
        triggerGeofenceHapticAlert(context)
        SystemLogger.i(TAG, "BUTTERFLY_QUORUM_NOTIFICATION_POSTED: $pointName")
    }

    @JvmStatic
    fun cancelButterflyNotification(context: Context, notificationId: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(notificationId)
    }
}
