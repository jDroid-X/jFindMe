package com.jdroidx.jfindme.ui.navigation

import android.content.Context
import android.content.Intent
import com.jdroidx.jfindme.ui.alert.AcousticSirenActivity
import com.jdroidx.jfindme.ui.group.FamilyFriendsActivity
import com.jdroidx.jfindme.ui.group.NetworkGatewayActivity
import com.jdroidx.jfindme.ui.group.PersonDetailsActivity
import com.jdroidx.jfindme.ui.management.ButterflyPointActivity
import com.jdroidx.jfindme.ui.management.ForensicVaultExplorerActivity
import com.jdroidx.jfindme.ui.management.GeofenceActivity
import com.jdroidx.jfindme.ui.management.HealthActivity
import com.jdroidx.jfindme.ui.management.HistoryActivity
import com.jdroidx.jfindme.ui.map.MapActivity
import com.jdroidx.jfindme.ui.settings.AboutActivity
import com.jdroidx.jfindme.ui.settings.ProfileActivity
import com.jdroidx.jfindme.ui.settings.SettingsActivity
import com.jdroidx.jfindme.ui.settings.SystemUpdateActivity

// ============================================================================
// [Variables]          : None (Stateless Factory)
// [Constants]          : EXTRA_TARGET_UID, EXTRA_TARGET_NAME, EXTRA_TARGET_ROLE, etc.
// [Dependencies]       : Android Context, Android Intent, UI Activities
// [Integration Points] : MapActivity, PersonDetailsActivity, HistoryActivity, SettingsActivity
// ============================================================================

/**
 * 🧭 Master Centralized Navigation & Intent Contract Hub
 * Single-Source-of-Truth for inter-screen data passing, extras validation,
 * and dual-casing backward compatibility across all 34 screens.
 */
object NavigationContracts {

    // --- SHARED MASTER EXTRA KEYS ---
    const val EXTRA_TARGET_UID = "TARGET_UID"
    const val EXTRA_LEGACY_TARGET_UID = "target_uid"
    const val EXTRA_TARGET_NAME = "TARGET_NAME"
    const val EXTRA_LEGACY_TARGET_NAME = "target_name"
    const val EXTRA_TARGET_ROLE = "TARGET_ROLE"
    const val EXTRA_LEGACY_TARGET_ROLE = "target_role"
    const val EXTRA_AGENT_ID = "EXTRA_AGENT_ID"
    const val EXTRA_LEGACY_AGENT_ID = "target_agent_id"
    const val EXTRA_MEMBER_NAME = "EXTRA_MEMBER_NAME"

    // --- COORDINATE & SPATIAL KEYS ---
    const val EXTRA_TARGET_LAT = "TARGET_LAT"
    const val EXTRA_TARGET_LNG = "TARGET_LNG"
    const val EXTRA_ESTABLISH_DOMAIN_NAME = "ESTABLISH_DOMAIN_NAME"
    const val EXTRA_ESTABLISH_DOMAIN_ADDRESS = "ESTABLISH_DOMAIN_ADDRESS"

    // --- ALERT & SIREN KEYS ---
    const val EXTRA_DURATION_SEC = "DURATION_SEC"
    const val EXTRA_INITIATOR_NAME = "INITIATOR_NAME"

    // --- DIAGNOSTIC & VAULT KEYS ---
    const val EXTRA_TABLE_NAME = "TABLE_NAME"
    const val EXTRA_TABLE_LABEL = "TABLE_LABEL"
    const val EXTRA_VIEW_MODE = "VIEW_MODE"
    const val EXTRA_TAB = "EXTRA_TAB"
    const val EXTRA_SELECT_TAB = "SELECT_TAB"
    const val EXTRA_LAUNCH_MODE = "LAUNCH_MODE"
    const val EXTRA_FROM_SPLASH = "EXTRA_FROM_SPLASH"
    const val EXTRA_TRIGGER_FULL_APK = "EXTRA_TRIGGER_FULL_APK"

    // ============================================================================
    // TYPED INTENT FACTORY BUILDERS
    // ============================================================================

    @JvmStatic
    fun createMapIntent(context: Context, fromSplash: Boolean = false): Intent {
        return Intent(context, MapActivity::class.java).apply {
            putExtra(EXTRA_FROM_SPLASH, fromSplash)
        }
    }

    @JvmStatic
    fun createLiveMapDashboardIntent(context: Context): Intent {
        return Intent(context, MapActivity::class.java).apply {
            putExtra("LAUNCH_PANEL", "RADAR")
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createPersonDetailsIntent(
        context: Context,
        targetUid: String?,
        targetRole: String? = null
    ): Intent {
        return Intent(context, PersonDetailsActivity::class.java).apply {
            if (!targetUid.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_UID, targetUid)
                putExtra(EXTRA_LEGACY_TARGET_UID, targetUid)
            }
            if (!targetRole.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_ROLE, targetRole)
                putExtra(EXTRA_LEGACY_TARGET_ROLE, targetRole)
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createHistoryIntent(
        context: Context,
        targetUid: String?,
        targetName: String? = null
    ): Intent {
        return Intent(context, HistoryActivity::class.java).apply {
            if (!targetUid.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_UID, targetUid)
                putExtra(EXTRA_LEGACY_TARGET_UID, targetUid)
            }
            if (!targetName.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_NAME, targetName)
                putExtra(EXTRA_LEGACY_TARGET_NAME, targetName)
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createGeofenceIntent(
        context: Context,
        targetUid: String? = null,
        targetName: String? = null,
        targetLat: Double? = null,
        targetLng: Double? = null
    ): Intent {
        return Intent(context, GeofenceActivity::class.java).apply {
            if (!targetUid.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_UID, targetUid)
                putExtra(EXTRA_LEGACY_TARGET_UID, targetUid)
            }
            if (!targetName.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_NAME, targetName)
                putExtra(EXTRA_LEGACY_TARGET_NAME, targetName)
            }
            if (targetLat != null) putExtra(EXTRA_TARGET_LAT, targetLat)
            if (targetLng != null) putExtra(EXTRA_TARGET_LNG, targetLng)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createHealthIntent(
        context: Context,
        agentId: String?,
        memberName: String? = null
    ): Intent {
        return Intent(context, HealthActivity::class.java).apply {
            if (!agentId.isNullOrBlank()) {
                putExtra(EXTRA_AGENT_ID, agentId)
                putExtra(EXTRA_LEGACY_AGENT_ID, agentId)
            }
            if (!memberName.isNullOrBlank()) {
                putExtra(EXTRA_MEMBER_NAME, memberName)
                putExtra(EXTRA_TARGET_NAME, memberName)
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createAcousticSirenIntent(
        context: Context,
        durationSec: Int = 30,
        initiatorName: String = "Guardian"
    ): Intent {
        return Intent(context, AcousticSirenActivity::class.java).apply {
            putExtra(EXTRA_DURATION_SEC, durationSec)
            putExtra(EXTRA_INITIATOR_NAME, initiatorName)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createSettingsIntent(context: Context, selectTab: String? = null): Intent {
        return Intent(context, SettingsActivity::class.java).apply {
            if (!selectTab.isNullOrBlank()) {
                putExtra(EXTRA_SELECT_TAB, selectTab)
            }
        }
    }

    @JvmStatic
    fun createProfileIntent(context: Context): Intent {
        return Intent(context, ProfileActivity::class.java)
    }

    @JvmStatic
    fun createFamilyFriendsIntent(context: Context): Intent {
        return Intent(context, FamilyFriendsActivity::class.java)
    }

    @JvmStatic
    fun createButterflyPointIntent(context: Context): Intent {
        return Intent(context, ButterflyPointActivity::class.java)
    }

    @JvmStatic
    fun createAboutIntent(context: Context): Intent {
        return Intent(context, AboutActivity::class.java)
    }

    @JvmStatic
    @JvmOverloads
    fun createVaultExplorerIntent(
        context: Context,
        tableName: String,
        tableLabel: String,
        viewMode: String = "DEFAULT"
    ): Intent {
        return Intent(context, ForensicVaultExplorerActivity::class.java).apply {
            putExtra(EXTRA_TABLE_NAME, tableName)
            putExtra(EXTRA_TABLE_LABEL, tableLabel)
            putExtra(EXTRA_VIEW_MODE, viewMode)
        }
    }

    // ============================================================================
    // EXTRACTION & SANITIZATION HELPERS (Safe Null-Coalescing)
    // ============================================================================

    @JvmStatic
    fun extractTargetUid(intent: Intent?): String? {
        if (intent == null) return null
        return intent.getStringExtra(EXTRA_TARGET_UID)
            ?: intent.getStringExtra(EXTRA_LEGACY_TARGET_UID)
    }

    @JvmStatic
    fun extractTargetName(intent: Intent?): String? {
        if (intent == null) return null
        return intent.getStringExtra(EXTRA_TARGET_NAME)
            ?: intent.getStringExtra(EXTRA_LEGACY_TARGET_NAME)
    }

    @JvmStatic
    fun extractTargetRole(intent: Intent?): String? {
        if (intent == null) return null
        return intent.getStringExtra(EXTRA_TARGET_ROLE)
            ?: intent.getStringExtra(EXTRA_LEGACY_TARGET_ROLE)
    }
}
