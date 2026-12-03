package com.jdroidx.jfindme.data.model

/**
 * 🔔 NotificationPolicyModel: Single Source of Truth (SSOT) Model for ALL Notification Categories,
 * Master Kill-Switches, Alert Triggers, Haptic Overrides & Performance Diagnostic Preferences.
 *
 * [Variables]: allNotificationsOff, defaultNotificationsEnabled, customOverrideActive, authSecurityEnabled..perfThermalGuardEnabled
 * [Constants]: None
 * [Dependencies]: None
 * [Integration Points]: NotificationPolicyController.kt, SettingsActivity.java, NotifActivity.java, AlertManager.kt, TrackingService.kt
 */
data class NotificationPolicyModel(
    // 🎛️ Master Global Controls (Category 02 Root)
    var allNotificationsOff: Boolean = false,
    var defaultNotificationsEnabled: Boolean = true,
    var customOverrideActive: Boolean = false,

    // 🛡️ Sub-02A: Critical Security & Emergency Alerts (4)
    var authSecurityEnabled: Boolean = true,
    var sosOverrideEnabled: Boolean = true,
    var gpsDisabledAlertEnabled: Boolean = true,
    var permsRevokedAlertEnabled: Boolean = true,

    // 📍 Sub-02B: Tactical Tracking, Geofence & Battery Alerts (6)
    var geofenceAlertsEnabled: Boolean = true,
    var geofencePersistentHapticEnabled: Boolean = false,
    var geofenceLocalNotifEnabled: Boolean = true,
    var geofenceFcmRelayEnabled: Boolean = true,
    var batteryAlertsEnabled: Boolean = true,
    var silentForegroundService: Boolean = true,
    var drivingSafetyAlertEnabled: Boolean = false,

    // 🤝 Sub-02C: Circle, Mesh, Rendezvous & Remote Ring (4)
    var deviceSharingEnabled: Boolean = false,
    var butterflyPointEnabled: Boolean = false,
    var checkinNoshowAlertEnabled: Boolean = false,
    var remoteRingAlertEnabled: Boolean = true,

    // 🔍 Sub-02D: Connectivity, Integrity & Performance Alerts (10)
    var networkDropAlertEnabled: Boolean = false,
    var devicePowerOffAlertEnabled: Boolean = false,
    var rootDetectedAlertEnabled: Boolean = true,
    var simAirplaneTamperAlertEnabled: Boolean = true,
    var ghostModeAlertEnabled: Boolean = false,
    var syncQuotaAlertEnabled: Boolean = false,
    var forensicDiagnosticsEnabled: Boolean = false,
    var systemUpdatesEnabled: Boolean = false,
    var perfDbBloatEnabled: Boolean = false,
    var perfNetLagEnabled: Boolean = false,
    var perfThermalGuardEnabled: Boolean = false
)
