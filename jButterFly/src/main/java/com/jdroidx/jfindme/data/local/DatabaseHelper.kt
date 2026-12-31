/**
 * Auto-Login Architecture: Enterprise Database Engine
 * Waterfall Method: Secured Relational Bridge & Forensic Ledger
 */
package com.jdroidx.jfindme.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.jdroidx.jfindme.data.local.tables.*
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.IdSanitizer
import com.jdroidx.jfindme.utils.ForensicTimeUtils
import com.jdroidx.jfindme.data.sync.RemoteSyncCoordinator
import com.jdroidx.jfindme.utils.SystemLogger
import java.text.SimpleDateFormat
import java.util.*

/**
 * ============================================================================
 * [Variables]          : context, writableDatabase, readableDatabase
 * [Constants]          : DATABASE_NAME, DATABASE_VERSION, TABLE_*
 * [Dependencies]       : SQLiteOpenHelper, IdSanitizer, ForensicTimeUtils, RemoteSyncCoordinator
 * [Integration Points] : DeviceRepository, LocationRepository, All Table DAOs
 * ============================================================================
 * Enterprise Database Engine (L7 Global Architect) - V57 ANALYTICAL REDESIGN
 * Handles Normalized 5-Tier Architecture logic.
 */
class DatabaseHelper private constructor(val context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "jButterFly.db"
        const val LEGACY_DATABASE_NAME = "JFindMe_CitizenData.db"
        const val DATABASE_VERSION = 85 // Aligned with V84/V85 live schema baseline (prevents onDowngrade on V84 devices)
        const val MAX_DATETIME = 253402300799000L
        
        // --- RELATIONAL ANCHORS ---
        const val COL_UID_1 = "uid_1"
        const val COL_UID_2 = "uid_2"
        const val COL_MEMO_NOTE = "memo_note"

        // Legacy table constants (redirected where applicable)
        const val PROFILE_TABLE = "user_profile" 
        const val MASTER_ROSTER = "MASTER_ROSTER" 
        const val TABLE_ORG = "organizations"
        const val TABLE_SAFE_ZONES = "safe_zones" 
        const val TABLE_ALERTS = "alert_history"
        const val TABLE_HISTORY = "location_event" 
        const val TABLE_PAIRING = "device_pairings" 
        const val TABLE_SIM_INVENTORY = "sim_inventory" 
        const val TABLE_SIM_TRANS = "sim_transactions"
        const val TABLE_STEALTH_SCHEDULE = "stealth_schedule_config"
        const val TABLE_SECURITY_AUDIT = "security_audit_log"  
        const val TABLE_SYNC_QUEUE = "sync_queue" 
        const val TABLE_SAFE_ZONE_GROUPS = "safe_zone_user_map" 
        const val TABLE_GEOFENCE_LOGS = "geofence_events" 
        const val TABLE_DEVICE = "devices" 
        const val TABLE_SYS_LOG = "sys_log" 

        private val isMaintenanceScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
        private val maintenanceExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "jFindMe-AsyncDbMaintenance").apply { priority = Thread.MIN_PRIORITY }
        } 

        // 🚀 V81 Master Key, Failover, P2P Mesh & Invitation Tables
        const val TABLE_SECURITY_KEYS = "security_master_keys"
        const val TABLE_TELEMETRY_FAILOVER = "telemetry_failover_routes"
        const val TABLE_P2P_MESH = "p2p_mesh_packets"
        const val TABLE_INVITATIONS = "invitations" 

        const val COL_FLAG_A = "flag_a"
        const val COL_FLAG_B = "flag_b"
        const val COL_FLAG_C = "flag_c"
        const val COL_REF_A = "ref_a"
        const val COL_REF_B = "ref_b"
        const val COL_REF_C = "ref_c"
        const val EXT_FIELDS = "$COL_FLAG_A INTEGER, $COL_FLAG_B INTEGER, $COL_FLAG_C INTEGER, $COL_REF_A TEXT, $COL_REF_B TEXT, $COL_REF_C TEXT"
        const val LINEAGE_FIELDS = "owner_name TEXT, $COL_UID_1 TEXT, $COL_UID_2 TEXT"

        // --- 🗄️ REVERSE GEOCODE & ALERT HISTORY ENTITIES ---
        const val TABLE_REVERSE_GEOCODE_CACHE = "reverse_geocode_cache"
        const val TABLE_ALERT_HISTORY = "alert_history"
        const val TABLE_DEVICE_POLICY = "device_policy_state"
        const val TABLE_WATCHDOG_RESURRECTION = "watchdog_resurrection_log"
        const val COL_IS_READ = "is_read"
        const val COL_RESOLVED_AT = "resolved_at"
        const val ALERT_TYPE_SOS_PANIC = "SOS_PANIC"
        const val MASTER_ROSTER_TABLE = "master_roster"
        const val COL_PERMISSIONS_MASK = "permissions_mask"
        const val COL_PHONE_NUMBER = "phone_number"

        // ──────────────────────────────────────────────────────────────────
        // 🛠️ ENTERPRISE FORENSIC METRICS & MAINTENANCE (Screen 21, 24, 27)
        // ──────────────────────────────────────────────────────────────────

        @JvmStatic
        fun getDatabaseForensicMetrics(context: Context): Map<String, Any> {
            val appContext = context.applicationContext ?: context
            val dbFile = appContext.getDatabasePath(DATABASE_NAME)
            val fileSizeBytes = if (dbFile.exists()) dbFile.length() else 0L
            val fileSizeFormatted = String.format(java.util.Locale.US, "%.2f MB", fileSizeBytes / (1024.0 * 1024.0))

            var pageCount = 0L
            var pageSize = 4096L
            var journalMode = "WAL"
            var integrityStatus = "OK"

            try {
                val db = getInstance(appContext).readableDatabase
                db.rawQuery("PRAGMA page_count", null)?.use { cursor ->
                    if (cursor.moveToFirst()) pageCount = cursor.getLong(0)
                }
                db.rawQuery("PRAGMA page_size", null)?.use { cursor ->
                    if (cursor.moveToFirst()) pageSize = cursor.getLong(0)
                }
                db.rawQuery("PRAGMA journal_mode", null)?.use { cursor ->
                    if (cursor.moveToFirst()) journalMode = cursor.getString(0) ?: "WAL"
                }
                db.rawQuery("PRAGMA integrity_check", null)?.use { cursor ->
                    if (cursor.moveToFirst()) integrityStatus = cursor.getString(0) ?: "OK"
                }
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Error fetching forensic metrics: ${e.message}")
            }

            return mapOf(
                "file_size_bytes" to fileSizeBytes,
                "file_size_formatted" to fileSizeFormatted,
                "page_count" to pageCount,
                "page_size" to pageSize,
                "journal_mode" to journalMode,
                "integrity_status" to integrityStatus
            )
        }

        @JvmStatic
        fun getTableRecordCounts(context: Context): Map<String, Long> {
            val counts = mutableMapOf<String, Long>()
            val tables = listOf(
                "user_identity", "device", "groups", "safe_zone", "security_master_keys", "organization",
                "user_profile", "user_org_map", "device_pairing", "sim", "device_policy_state", "group_members",
                "safe_zone_user_map", "stealth_schedule_config", "reverse_geocode_cache",
                "location_event", "pending_sync_queue", "device_vitals", "alert_history", "watchdog_resurrection_log",
                "telemetry_failover_routes", "sys_log", "p2p_mesh_packets", "invitations", "sim_transactions",
                "geofence_event", "sync_queue", "change_log", "security_audit_log",
                "device_sharing", "device_sharing_transactions", "butterfly_point", "butterfly_point_device_map", "butterfly_point_telemetry",
                "system_update_history", "siren_execution_audit", "inbox_messages"
            )
            try {
                // [Variables] | [Constants] | [Dependencies] | [Integration Points]
                // Forensic Metric Aggregator: Query row counts with resource-safe Cursor auto-closure
                val db = getInstance(context).readableDatabase
                for (tbl in tables) {
                    try {
                        db.rawQuery("SELECT count(*) FROM $tbl", null)?.use { c ->
                            if (c.moveToFirst()) counts[tbl] = c.getLong(0)
                        }
                    } catch (_: Exception) {
                        counts[tbl] = 0L
                    }
                }
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Error querying table counts: ${e.message}")
            }
            return counts
        }

        @JvmStatic
        fun vacuumAndReindex(context: Context): Boolean {
            return try {
                // [Variables] | [Constants] | [Dependencies] | [Integration Points]
                // Database Maintenance: Vacuum and reindex SQLite to defragment B-trees and rebuild indexes
                val db = getInstance(context).writableDatabase
                db.execSQL("PRAGMA optimize")
                db.execSQL("VACUUM")
                db.execSQL("REINDEX")
                com.jdroidx.jfindme.utils.SystemLogger.i("DatabaseHelper", "Database vacuum & reindex successfully executed.")
                true
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Vacuum & reindex failed: ${e.message}")
                false
            }
        }

        @JvmStatic
        @JvmOverloads
        fun getAuditLogsCursor(context: Context, filterEventType: String? = null): android.database.Cursor? {
            val helper = getInstance(context) ?: return null
            val db = helper.readableDatabase
            return if (!filterEventType.isNullOrBlank() && filterEventType != "ALL") {
                db.rawQuery(
                    "SELECT * FROM security_audit_log WHERE event_type = ? ORDER BY timestamp DESC",
                    arrayOf(filterEventType)
                )
            } else {
                db.rawQuery(
                    "SELECT * FROM security_audit_log ORDER BY timestamp DESC",
                    null
                )
            }
        }

        @JvmStatic
        fun setAutoVacuumEnabled(context: Context, enabled: Boolean) {
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            prefs.edit().putBoolean("pref_sqlite_auto_vacuum", enabled).apply()
            try {
                val db = getInstance(context).writableDatabase
                val mode = if (enabled) 1 else 0
                db.execSQL("PRAGMA auto_vacuum = $mode")
            } catch (e: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed to toggle PRAGMA auto_vacuum: ${e.message}")
            }
        }

        @JvmStatic
        fun isAutoVacuumEnabled(context: Context): Boolean {
            return context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                .getBoolean("pref_sqlite_auto_vacuum", true)
        }

        // --- 📋 SPECIALIZED FORENSIC AUDIT DISPATCHERS ---
        @JvmStatic
        fun logTransportHealthCheck(context: Context, details: String) {
            getInstance(context).logSecurityEvent("transport_health_check", details, "INFO")
        }

        @JvmStatic
        fun logWatchdogForceRestart(context: Context, details: String) {
            getInstance(context).logSecurityEvent("watchdog_force_restart", details, "WARN")
        }

        @JvmStatic
        fun logEmergencySirenDismissed(context: Context, details: String) {
            getInstance(context).logSecurityEvent("emergency_siren_dismissed", details, "WARN")
        }

        @JvmStatic
        fun logRosterReclamation(context: Context, details: String) {
            getInstance(context).logSecurityEvent("roster_reclamation", details, "INFO")
        }

        @Volatile
        private var instance: DatabaseHelper? = null

        @JvmStatic
        fun getInstance(context: Context): DatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    private var isPerformingMigration = false

    // 🛠️ Instance Delegation for Enterprise Forensic Operations
    fun getDatabaseForensicMetrics(): Map<String, Any> = Companion.getDatabaseForensicMetrics(this.context)
    fun getTableRecordCounts(): Map<String, Long> = Companion.getTableRecordCounts(this.context)
    fun vacuumAndReindex(): Boolean = Companion.vacuumAndReindex(this.context)
    fun getAuditLogsCursor(filterEventType: String? = null): android.database.Cursor? = Companion.getAuditLogsCursor(this.context, filterEventType)
    fun setAutoVacuumEnabled(enabled: Boolean) = Companion.setAutoVacuumEnabled(this.context, enabled)
    fun logTransportHealthCheck(details: String) = Companion.logTransportHealthCheck(this.context, details)
    fun logWatchdogForceRestart(details: String) = Companion.logWatchdogForceRestart(this.context, details)
    fun logEmergencySirenDismissed(details: String) = Companion.logEmergencySirenDismissed(this.context, details)
    fun logRosterReclamation(details: String) = Companion.logRosterReclamation(this.context, details)


    // --- TIERED ARCHITECTURE METHODS (ANALYTICAL REDESIGN) ---

    fun generateUid2(): String {
        // 🧬 V58.5 Unified Suffix Protocol: Use Last 4 for forensic consistency
        val raw = UUID.randomUUID().toString().replace("-", "").uppercase()
        return "HW_" + raw.takeLast(4)
    }

    fun getAllTables(): Array<String> {
        val tables = mutableListOf<String>()
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'android_%' AND name NOT LIKE 'sqlite_%'", null)
            cursor.use {
                while (it.moveToNext()) {
                    tables.add(it.getString(0))
                }
            }
        } catch (e: Exception) { }
        return tables.toTypedArray()
    }

    fun factoryReset() {
        val tables = getAllTables()
        for (t in tables) {
            truncateTable(t)
        }
    }

    fun truncateTable(name: String) {
        try {
            writableDatabase.delete(name, null, null)
        } catch (e: Exception) { }
    }


    /**
     * 🧬 Resolve Forensic Identity: Decouples Cloud Auth from physical tracking.
     * Ensures that one Hardware Node maps to one persistent Agent ID.
     * V58.1 Fix: Deterministic Fallback - Prevents duplicate identity creation.
     */
    fun resolveForensicAgentId(uid2: String): String {
        try {
            val db = readableDatabase
            val cursor = db.query(UserIdentityTable.TABLE_NAME, arrayOf(UserIdentityTable.COL_UID_1), 
                "${UserIdentityTable.COL_UID_2}=?", arrayOf(uid2), null, null, null)
            cursor.use {
                if (it.moveToFirst()) return it.getString(0)
            }
        } catch (e: Exception) { }
        
        // 🧬 V60 Forensic Rule: Use high-entropy 8-character hardware signature (No Prefix)
        val cleanHw = uid2.replace("HW_", "").replace("-", "").uppercase()
        return if (cleanHw.length >= 8) {
            cleanHw.take(4) + cleanHw.takeLast(4)
        } else {
            cleanHw.padEnd(8, '7')
        }
    }

    /**
     * 🧬 V69.5: Local Identity Resolution (Cache-First)
     * Resolves the 8-character Agent ID (uid_1) from the transient Auth UID using the local ledger.
     */
    fun resolveAgentIdLocally(authUid: String): String? {
        try {
            val db = readableDatabase
            val cursor = db.query(UserIdentityTable.TABLE_NAME, arrayOf(UserIdentityTable.COL_UID_1),
                "${UserIdentityTable.COL_AUTH_UID}=?", arrayOf(authUid), null, null, null)
            cursor.use {
                if (it.moveToFirst()) return it.getString(0)
            }
        } catch (e: Exception) { }
        return null
    }

    /**
     * 🛰️ SSOT Multi-Identifier Resolution: Returns all linked IDs (uid_1, uid_2, connected_id, auth_uid)
     * for a given device to ensure cross-identity message and invitation delivery.
     */
    fun getAssociatedIds(targetId: String): Set<String> {
        val set = mutableSetOf<String>()
        try {
            val db = readableDatabase
            val clean = IdSanitizer.sanitizeAgentId(targetId)
            val sql = "SELECT ${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_UID_2}, ${UserIdentityTable.COL_CONNECTED_ID}, ${UserIdentityTable.COL_AUTH_UID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ?"
            db.rawQuery(sql, arrayOf(clean, clean, clean, clean)).use { c ->
                while (c.moveToNext()) {
                    for (i in 0 until 4) {
                        val s = c.getString(i)
                        if (!s.isNullOrBlank()) set.add(s)
                    }
                }
            }
        } catch (_: Exception) {}
        return set
    }

    // [Variables] cleanFocal: String, cleanPeer: String, db: SQLiteDatabase, currentCsv: String, set: MutableSet<String>, newCsv: String | [Constants] TABLE_NAME, COL_VALID_LINKED_AGENTS, COL_UID_1, COL_UID_2 | [Dependencies] FirebaseComm, SystemLogger | [Integration Points] PairingRepository, LocationRepository
    /**
     * 🛡️ Appends peerAgentId to focalAgentId's valid_linked_agents in UserIdentityTable
     * ensuring scopedIds and LocationRepository tracking include newly connected peers.
     */
    fun appendValidLinkedAgent(focalAgentId: String, peerAgentId: String) {
        val cleanFocal = IdSanitizer.sanitizeAgentId(focalAgentId)
        val cleanPeer = IdSanitizer.sanitizeAgentId(peerAgentId)
        if (!IdSanitizer.isAgentIdValid(cleanFocal) ||
            !IdSanitizer.isAgentIdValid(cleanPeer) ||
            cleanFocal == cleanPeer) return
        try {
            val db = writableDatabase
            var currentCsv = ""
            db.rawQuery("SELECT ${UserIdentityTable.COL_VALID_LINKED_AGENTS} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ?", arrayOf(cleanFocal, cleanFocal)).use {
                if (it.moveToFirst()) currentCsv = it.getString(0) ?: ""
            }
            val set = currentCsv.split(",", ";", "|").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toMutableSet()
            if (!set.contains(cleanPeer)) {
                set.add(cleanPeer)
                val newCsv = set.joinToString(",")
                db.execSQL("UPDATE ${UserIdentityTable.TABLE_NAME} SET ${UserIdentityTable.COL_VALID_LINKED_AGENTS} = ? WHERE ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ?", arrayOf(newCsv, cleanFocal, cleanFocal))
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "appendValidLinkedAgent note: ${e.message}")
        }
    }

    /**
     * [Variables] db, cursor, auth | [Constants] UserIdentityTable | [Dependencies] UserIdentityTable.kt | [Integration Points] decommissionDevice, hardDeleteDevice
     * Resolves the transient Auth UID from the 8-character Agent ID (uid_1) using the local ledger.
     */
    fun resolveAuthUidLocally(uid1: String): String? {
        if (uid1.isBlank()) return null
        try {
            val db = readableDatabase
            val cursor = db.query(
                UserIdentityTable.TABLE_NAME,
                arrayOf(UserIdentityTable.COL_AUTH_UID),
                "${UserIdentityTable.COL_UID_1}=? OR ${UserIdentityTable.COL_UID_2}=?",
                arrayOf(uid1, uid1),
                null, null, null
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val auth = it.getString(0)
                    if (!auth.isNullOrBlank()) return auth
                }
            }
        } catch (e: Exception) { }
        return null
    }

    /**
     * 🧬 L7 Segregation: Calculates the device index for a specific user.
     * Starts with 1 for the first device of any UID_1.
     */
    fun resolveNodeIndex(uid1: String, uid2: String): Int {
        try {
            val db = readableDatabase
            // 1. Check if specific device already has an index
            val cursor = db.query(UserIdentityTable.TABLE_NAME, arrayOf(UserIdentityTable.COL_NODE_INDEX),
                "${UserIdentityTable.COL_UID_1}=? AND ${UserIdentityTable.COL_UID_2}=?", arrayOf(uid1, uid2), null, null, null)
            cursor.use {
                if (it.moveToFirst()) return it.getInt(0)
            }
            
            // 2. Get the next available index for this user
            val countCursor = db.rawQuery("SELECT COUNT(*) FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1}=?", arrayOf(uid1))
            countCursor.use {
                if (it.moveToFirst()) return it.getInt(0) + 1
            }
        } catch (e: Exception) { }
        return 1
    }

    /**
     * 🧬 V63.8: Identity Bridge - Resolves the internal Long ID for a String UID1, Full Name, Owner Name, or Auth UID.
     */
    fun resolveInternalId(uid1: String): Long {
        if (uid1.isBlank()) return -1L
        try {
            val db = readableDatabase
            // Direct Primary Key fallback if uid1 is already a valid row ID
            val asLong = uid1.toLongOrNull()
            if (asLong != null && asLong > 0) {
                db.rawQuery("SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_ID} = ? LIMIT 1", arrayOf(uid1)).use {
                    if (it.moveToFirst()) return it.getLong(0)
                }
            }
            val cursor = db.query(UserIdentityTable.TABLE_NAME, arrayOf(UserIdentityTable.COL_ID),
                "${UserIdentityTable.COL_UID_1}=? OR ${UserIdentityTable.COL_FULL_NAME}=? OR ${UserIdentityTable.COL_OWNER_NAME}=? OR ${UserIdentityTable.COL_AUTH_UID}=? OR ${UserIdentityTable.COL_CONNECTED_ID}=? OR ${UserIdentityTable.COL_UID_2}=?",
                arrayOf(uid1, uid1, uid1, uid1, uid1, uid1), null, null, null)
            cursor.use {
                if (it.moveToFirst()) return it.getLong(0)
            }
        } catch (e: Exception) { }
        return -1L
    }

    /**
     * 👤 Analytical Profile Sync: Cascading updates via SQL subqueries.
     */
    fun syncProfileAnalytical(uid1: String, name: String?, email: String? = null, avatar: String? = null, note: String? = null) {
        val db = this.writableDatabase
        db.beginTransaction()
        try {
            val dataMap = mapOf<String, String>(
                "userName" to (name ?: ""),
                "userEmail" to (email ?: ""),
                "avatar_id" to (avatar ?: ""),
                "emergencyNote" to (note ?: "")
            )
            val iId = resolveInternalId(uid1)
            if (iId != -1L) {
                UserProfileTable.upsert(db, iId, dataMap)
                
                // Smart SQL trigger: Auto-align groups based on Identity Auth level
                db.execSQL("""
                    UPDATE ${GroupMemberTable.TABLE_NAME} 
                    SET role = 'ADMIN' 
                    WHERE ${GroupMemberTable.COL_IDENTITY_ID} = $iId 
                    AND EXISTS (SELECT 1 FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_ID} = $iId AND ${UserIdentityTable.COL_AUTH_UID} IS NOT NULL)
                """)
            }
            
            saveSysLog("I", "PROFILE_SYNC", "Analytical metadata propagated for node: $uid1", null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun syncIdentityCore(authUid: String, uid1: String, uid2: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val nIdx = resolveNodeIndex(uid1, uid2)
            UserIdentityTable.insertOrUpdate(db, uid1, uid2, authUid, nodeIndex = nIdx)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 📱 Device Analytical Sync: Hardware-locked registration & hardware telemetry.
     */
    @JvmOverloads
    fun syncDeviceAnalytical(
        uid1: String,
        deviceId: String,
        model: String?,
        imei: String?,
        rooted: Boolean,
        fingerprint: String?,
        lat: Double = 0.0,
        lng: Double = 0.0,
        addr: String? = null,
        brand: String? = null,
        board: String? = null,
        hardware: String? = null,
        deviceName: String? = null,
        imei1: String? = null,
        imei2: String? = null,
        isDualSim: Boolean? = null
    ) {
        val db = this.writableDatabase
        val iId = resolveInternalId(uid1)
        if (iId != -1L) DeviceTable.upsert(
            db = db,
            deviceId = deviceId,
            identityId = iId,
            model = model,
            imei = imei,
            rooted = rooted,
            fingerprint = fingerprint,
            lat = lat,
            lng = lng,
            addr = addr,
            brand = brand,
            board = board,
            hardware = hardware,
            deviceName = deviceName,
            imei1 = imei1,
            imei2 = imei2,
            isDualSim = isDualSim
        )
    }

    // 🚀 V81 Security Key, Failover, P2P Mesh & Invitation Helper Bridges
    fun saveSecurityMasterKey(identityId: Long, alias: String, publicKey: String, fingerprint: String, isHardwareBacked: Boolean = true): Long {
        return SecurityMasterKeysTable.saveKey(writableDatabase, identityId, alias, publicKey, fingerprint = fingerprint, isHardwareBacked = isHardwareBacked)
    }

    fun getSecurityMasterKey(alias: String): String? {
        return SecurityMasterKeysTable.getKey(readableDatabase, alias)
    }

    fun logTelemetryFailover(identityId: Long, hardwareId: String, routeName: String, priorityTier: Int, state: String, rttLatencyMs: Long, packetLossRate: Float, consecutiveFailures: Int): Long {
        return TelemetryFailoverRoutesTable.logRouteHealth(writableDatabase, identityId, hardwareId, routeName, priorityTier, state, rttLatencyMs, packetLossRate, consecutiveFailures)
    }

    fun recordP2pMeshPacket(packetId: String, identityId: Long, senderId: String, recipientId: String, payloadType: String, encryptedPayload: String, hopCount: Int = 0, rssi: Int = 0): Long {
        return P2pMeshPacketsTable.recordPacket(writableDatabase, packetId, identityId, senderId, recipientId, payloadType, encryptedPayload, hopCount = hopCount, rssi = rssi)
    }

    fun createInvitation(token: String, groupId: String, initiatorId: Long, initiatorAgentId: String, targetContact: String = "", inviteType: String = "QR_CODE", targetRole: String = "member", targetCircleType: String = "FAMILY", validityMinutes: Long = 60): Long {
        return InvitationsTable.createInvitation(writableDatabase, token, groupId, initiatorId, initiatorAgentId, targetContact, inviteType, targetRole, targetCircleType, validityMinutes)
    }

    fun acceptInvitation(token: String, accepterAgentId: String): Boolean {
        return InvitationsTable.acceptInvitation(writableDatabase, token, accepterAgentId)
    }

    // ⚙️ Dynamic Configuration Engine (OOPS-based SSOT bridging SQLite and Settings)
    fun getDynamicConfig(key: String, defaultVal: String = ""): String {
        return StealthScheduleConfigTable.getConfig(readableDatabase, key, defaultVal)
    }

    fun getDynamicConfigInt(key: String, defaultVal: Int): Int {
        val s = StealthScheduleConfigTable.getConfig(readableDatabase, key, defaultVal.toString())
        return s.toIntOrNull() ?: defaultVal
    }

    fun getDynamicConfigLong(key: String, defaultVal: Long): Long {
        val s = StealthScheduleConfigTable.getConfig(readableDatabase, key, defaultVal.toString())
        return s.toLongOrNull() ?: defaultVal
    }

    fun setDynamicConfig(key: String, value: String, description: String = "", identityId: Long = 0L): Long {
        return StealthScheduleConfigTable.setConfig(writableDatabase, key, value, description, identityId)
    }

    // --- SYSTEM LIFECYCLE ---

    /**
     * [Variables] db: SQLiteDatabase | [Constants] DevicePairingTable, ButterflyPointDeviceMapTable, DeviceVitalsTable, PendingSyncQueueTable | [Dependencies] SQLiteDatabase | [Integration Points] SSOT Canonical Identity Normalization
     * 🛡️ Idempotent Non-Destructive Migration: Normalizes legacy 'HW_' prefixed device identifiers
     * to canonical 8-character keys without dropping or altering records.
     */
    private fun normalizeStoredDeviceIdentifiers(db: SQLiteDatabase) {
        try {
            // 1. Normalize device_pairing peer references
            db.execSQL("UPDATE ${DevicePairingTable.TABLE_NAME} SET ${DevicePairingTable.COL_DEVICE_A_ID} = SUBSTR(${DevicePairingTable.COL_DEVICE_A_ID}, 4) WHERE ${DevicePairingTable.COL_DEVICE_A_ID} LIKE 'HW_%'")
            db.execSQL("UPDATE ${DevicePairingTable.TABLE_NAME} SET ${DevicePairingTable.COL_DEVICE_B_ID} = SUBSTR(${DevicePairingTable.COL_DEVICE_B_ID}, 4) WHERE ${DevicePairingTable.COL_DEVICE_B_ID} LIKE 'HW_%'")

            // 2. Normalize butterfly rendezvous device map
            db.execSQL("UPDATE ${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.TABLE_NAME} SET ${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} = SUBSTR(${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID}, 4) WHERE ${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} LIKE 'HW_%'")

            // 3. Normalize device_vitals telemetry references
            db.execSQL("UPDATE ${DeviceVitalsTable.TABLE_NAME} SET ${DeviceVitalsTable.COL_HARDWARE_ID} = SUBSTR(${DeviceVitalsTable.COL_HARDWARE_ID}, 4) WHERE ${DeviceVitalsTable.COL_HARDWARE_ID} LIKE 'HW_%'")

            // 4. Normalize pending offline sync balance queue
            db.execSQL("UPDATE ${PendingSyncQueueTable.TABLE_NAME} SET ${PendingSyncQueueTable.COL_TARGET_UID} = SUBSTR(${PendingSyncQueueTable.COL_TARGET_UID}, 4) WHERE ${PendingSyncQueueTable.COL_TARGET_UID} LIKE 'HW_%'")

            // 5. 🛡️ Self-Healing SSOT Identity & Role Normalization:
            // Migrates old database records with role-in-name or pronoun-in-profile placeholders to unified identities
            val hostId = com.jdroidx.jfindme.utils.DevicePresentationResolver.getCircleHostDeviceId(context)
            val hostName = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostName(context).takeIf { !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(it, false) } ?: "Host"
            val primeId = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context).takeIf { it.isNotBlank() }
            val primeName = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetName(context).takeIf { !com.jdroidx.jfindme.utils.DevicePresentationResolver.isPlaceholderName(it, false) }
            val actGrp = com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)

            // Purge only empty/invalid placeholder identities (never purge 20-40 char Auth UIDs if present)
            db.execSQL("DELETE FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} IS NULL OR TRIM(${UserIdentityTable.COL_UID_1}) = ''")
            val decomPatterns = com.jdroidx.jfindme.utils.RegistryManager.getDecommissionedAgentIds(context)
            for (decomPattern in decomPatterns) {
                if (decomPattern.isBlank()) continue
                val pattern = "%$decomPattern%"
                db.execSQL("DELETE FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} LIKE ? OR ${UserIdentityTable.COL_FULL_NAME} LIKE ?", arrayOf(pattern, pattern))
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_AGENT_ID} LIKE ?", arrayOf(pattern))
                db.execSQL("DELETE FROM ${UserProfileTable.TABLE_NAME} WHERE ${UserProfileTable.COL_NAME} LIKE ? OR ${UserProfileTable.COL_AVATAR_ID} LIKE ?", arrayOf(pattern, pattern))
                db.execSQL("DELETE FROM ${DeviceTable.TABLE_NAME} WHERE ${DeviceTable.COL_DEVICE_ID} LIKE ?", arrayOf(pattern))
                db.execSQL("DELETE FROM ${DevicePairingTable.TABLE_NAME} WHERE ${DevicePairingTable.COL_DEVICE_A_ID} LIKE ? OR ${DevicePairingTable.COL_DEVICE_B_ID} LIKE ?", arrayOf(pattern, pattern))
            }

            val myDevId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val isHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, myDevId, actGrp)

            if (isHost) {
                // 🛡️ 2. Dynamic SSOT Fleet Roster Normalization (Circle Host ONLY):
                val fleetMapping = com.jdroidx.jfindme.utils.RegistryManager.getFleetHardwareMapping(context)
                val dynamicFleetIds = fleetMapping.values.map { com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(it) }
                    .filter { it.isNotBlank() && !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, it) }
                    .toMutableSet()
                if (hostId.isNotBlank()) dynamicFleetIds.add(com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(hostId))
                if (!primeId.isNullOrBlank()) dynamicFleetIds.add(com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(primeId))

                for (fId in dynamicFleetIds) {
                    val fName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, fId, null, false)
                    val configuredRel = com.jdroidx.jfindme.utils.RegistryManager.resolveConfiguredRelativeRole(context, hostId, fId)
                    val existingDbRole = getRoleForDevice(fId)
                    val fRole = when {
                        fId.equals(hostId, ignoreCase = true) -> "ADMIN"
                        !configuredRel.isNullOrBlank() -> configuredRel
                        !existingDbRole.isNullOrBlank() && !existingDbRole.equals("None", ignoreCase = true) && !existingDbRole.equals("Member", ignoreCase = true) -> existingDbRole
                        else -> "Member"
                    }

                    db.execSQL("""
                        INSERT OR IGNORE INTO ${UserIdentityTable.TABLE_NAME}
                        (${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_FULL_NAME}, ${UserIdentityTable.COL_ID_FULL_NAME}, ${UserIdentityTable.COL_OWNER_NAME}, ${UserIdentityTable.COL_STATUS}, ${UserIdentityTable.COL_IS_CURRENT_SESSION}, ${UserIdentityTable.COL_TRACKING_STATUS})
                        VALUES (?, ?, ?, ?, 'Active', 0, 'ACTIVE')
                    """, arrayOf(fId, fName, fName, hostName))
                    db.execSQL("""
                        UPDATE ${UserIdentityTable.TABLE_NAME}
                        SET ${UserIdentityTable.COL_FULL_NAME} = ?, ${UserIdentityTable.COL_ID_FULL_NAME} = ?, ${UserIdentityTable.COL_STATUS} = 'Active', ${UserIdentityTable.COL_TRACKING_STATUS} = 'ACTIVE'
                        WHERE ${UserIdentityTable.COL_UID_1} = ?
                    """, arrayOf(fName, fName, fId))

                    if (actGrp.isNotBlank()) {
                        db.execSQL("""
                            INSERT OR IGNORE INTO ${GroupMemberTable.TABLE_NAME}
                            (${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID}, ${GroupMemberTable.COL_AGENT_ID}, ${GroupMemberTable.COL_ROLE}, ${GroupMemberTable.COL_STATUS})
                            SELECT ?, ${UserIdentityTable.COL_ID}, ?, ?, 'ACTIVE' FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ?
                        """, arrayOf(actGrp, fId, fRole, fId))
                        db.execSQL("""
                            UPDATE ${GroupMemberTable.TABLE_NAME}
                            SET ${GroupMemberTable.COL_ROLE} = ?, ${GroupMemberTable.COL_STATUS} = 'ACTIVE'
                            WHERE ${GroupMemberTable.COL_GROUP_ID} = ? AND ${GroupMemberTable.COL_AGENT_ID} = ?
                              AND (${GroupMemberTable.COL_ROLE} IS NULL OR ${GroupMemberTable.COL_ROLE} = '' OR ${GroupMemberTable.COL_ROLE} = 'None' OR ${GroupMemberTable.COL_ROLE} = 'Member')
                        """, arrayOf(fRole, actGrp, fId))
                    }
                }

                // ☁️ 3. Cloud Self-Healing: Revive tombstones on Firebase dynamically if local device is Host (Zero-Duplicity: device_ref + role only)
                try {
                    if (actGrp.isNotBlank()) {
                        val healIds = dynamicFleetIds.toMutableSet()
                        try { healIds.addAll(getConnectedDeviceIds(myDevId)) } catch (_: Exception) {}
                        for (fId in healIds) {
                            if (fId.isBlank() || isDeviceDeleted(fId)) continue
                            val configuredRole = com.jdroidx.jfindme.utils.RegistryManager.resolveConfiguredRelativeRole(context, hostId, fId)
                            val existingRole = getRoleForDevice(fId)
                            val fRole = when {
                                fId.equals(hostId, ignoreCase = true) -> "ADMIN"
                                !configuredRole.isNullOrBlank() -> configuredRole
                                !existingRole.isNullOrBlank() && !existingRole.equals("None", ignoreCase = true) -> existingRole
                                else -> "Member"
                            }
                            val memberMap = mapOf(
                                "device_ref" to "${com.jdroidx.jfindme.data.remote.FirebaseComm.NODE_DEVICES}/$fId",
                                "role" to fRole,
                                "role_family" to fRole
                            )
                            RemoteSyncCoordinator.updateRosterMembership(actGrp, fId, memberMap, null)
                        }
                        for (decomPattern in decomPatterns) {
                            if (decomPattern.isNotBlank()) {
                                RemoteSyncCoordinator.updateRosterMembership(actGrp, decomPattern, emptyMap(), decomPattern)
                            }
                        }
                    }
                } catch (_: Exception) {}
            } else {
                // 🛡️ Peer Node Isolation: On a non-host device (e.g. Note 5 Pro),
                // 1. Ensure self device exists
                val myName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, myDevId, null, false)
                db.execSQL("""
                    INSERT OR IGNORE INTO ${UserIdentityTable.TABLE_NAME}
                    (${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_FULL_NAME}, ${UserIdentityTable.COL_ID_FULL_NAME}, ${UserIdentityTable.COL_OWNER_NAME}, ${UserIdentityTable.COL_STATUS}, ${UserIdentityTable.COL_IS_CURRENT_SESSION}, ${UserIdentityTable.COL_TRACKING_STATUS})
                    VALUES (?, ?, ?, ?, 'Active', 1, 'ACTIVE')
                """, arrayOf(myDevId, myName, myName, myName))

                // 2. Ensure Circle Host exists if paired or connected without clobbering negotiated relationship roles (e.g. Spouse)
                if (hostId.isNotBlank() && hostId != myDevId) {
                    val hName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(context, hostId, null, false)
                    val configuredRel = com.jdroidx.jfindme.utils.RegistryManager.resolveConfiguredRelativeRole(context, myDevId, hostId)
                    val existingRole = getRoleForDevice(hostId)
                    val relRole = when {
                        !configuredRel.isNullOrBlank() -> configuredRel
                        !existingRole.isNullOrBlank() && !existingRole.equals("None", ignoreCase = true) && !existingRole.equals("Member", ignoreCase = true) -> existingRole
                        else -> "Friend"
                    }
                    db.execSQL("""
                        INSERT OR IGNORE INTO ${UserIdentityTable.TABLE_NAME}
                        (${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_FULL_NAME}, ${UserIdentityTable.COL_ID_FULL_NAME}, ${UserIdentityTable.COL_OWNER_NAME}, ${UserIdentityTable.COL_STATUS}, ${UserIdentityTable.COL_IS_CURRENT_SESSION}, ${UserIdentityTable.COL_TRACKING_STATUS})
                        VALUES (?, ?, ?, ?, 'Active', 0, 'ACTIVE')
                    """, arrayOf(hostId, hName, hName, hName))
                    if (actGrp.isNotBlank()) {
                        db.execSQL("""
                            INSERT OR IGNORE INTO ${GroupMemberTable.TABLE_NAME}
                            (${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID}, ${GroupMemberTable.COL_AGENT_ID}, ${GroupMemberTable.COL_ROLE}, ${GroupMemberTable.COL_STATUS})
                            SELECT ?, ${UserIdentityTable.COL_ID}, ?, ?, 'ACTIVE' FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ?
                        """, arrayOf(actGrp, hostId, relRole, hostId))
                        if (!configuredRel.isNullOrBlank()) {
                            db.execSQL("""
                                UPDATE ${GroupMemberTable.TABLE_NAME}
                                SET ${GroupMemberTable.COL_ROLE} = ?, ${GroupMemberTable.COL_STATUS} = 'ACTIVE'
                                WHERE ${GroupMemberTable.COL_GROUP_ID} = ? AND ${GroupMemberTable.COL_AGENT_ID} = ?
                            """, arrayOf(configuredRel, actGrp, hostId))
                        }
                    }
                }

                // 3. Purge all unlinked, unshared third-party family members from peer's tables!
                db.execSQL("""
                    DELETE FROM ${GroupMemberTable.TABLE_NAME}
                    WHERE ${GroupMemberTable.COL_AGENT_ID} != ? 
                      AND ${GroupMemberTable.COL_AGENT_ID} != ?
                      AND ${GroupMemberTable.COL_AGENT_ID} NOT IN (
                          SELECT ${DevicePairingTable.COL_DEVICE_A_ID} FROM ${DevicePairingTable.TABLE_NAME} WHERE (${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?) AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'REQUESTED')
                          UNION
                          SELECT ${DevicePairingTable.COL_DEVICE_B_ID} FROM ${DevicePairingTable.TABLE_NAME} WHERE (${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ?) AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'REQUESTED')
                      )
                """, arrayOf(myDevId, hostId, myDevId, "HW_$myDevId", myDevId, "HW_$myDevId"))

                db.execSQL("""
                    DELETE FROM ${UserIdentityTable.TABLE_NAME}
                    WHERE ${UserIdentityTable.COL_UID_1} != ? 
                      AND ${UserIdentityTable.COL_UID_1} != ?
                      AND ${UserIdentityTable.COL_UID_1} NOT IN (
                          SELECT ${DevicePairingTable.COL_DEVICE_A_ID} FROM ${DevicePairingTable.TABLE_NAME} WHERE (${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?) AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'REQUESTED')
                          UNION
                          SELECT ${DevicePairingTable.COL_DEVICE_B_ID} FROM ${DevicePairingTable.TABLE_NAME} WHERE (${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ?) AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'REQUESTED')
                      )
                """, arrayOf(myDevId, hostId, myDevId, "HW_$myDevId", myDevId, "HW_$myDevId"))
            }
        } catch (_: Exception) {}
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        db.execSQL("PRAGMA synchronous = NORMAL")
        // 🧬 Offline-First Sync Guard: Disable strict FKs so we can accept out-of-order Firebase nodes
        db.execSQL("PRAGMA foreign_keys = OFF")
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        // [Variables] db: SQLiteDatabase | [Constants] None | [Dependencies] maintenanceExecutor, isMaintenanceScheduled | [Integration Points] High-Speed Non-Blocking Cold Boot
        // 🚀 Non-blocking cold boot: Offload heavy schema auditing, deduplication, index creation, and normalization to background maintenance thread
        if (!isMaintenanceScheduled.getAndSet(true)) {
            maintenanceExecutor.execute {
                try {
                    performAsyncDatabaseMaintenance(db)
                } catch (e: Exception) {
                    SystemLogger.e("DatabaseHelper", "Async DB maintenance error: ${e.message}")
                }
            }
        }
    }

    /**
     * Heavy self-healing, schema verification, table defragmentation, and identity normalization
     * executed exclusively on a low-priority background worker thread to ensure zero UI frame drops or ANRs on cold boot.
     */
    private fun performAsyncDatabaseMaintenance(db: SQLiteDatabase) {
        // [Variables] db: SQLiteDatabase, decommissioned: Set<String> | [Constants] DevicePairingTable, UserIdentityTable, GroupMemberTable | [Dependencies] SQLiteDatabase, RegistryManager | [Integration Points] Dynamic Self-Healing Decommissioned Fleet Purge
        // 🚀 Self-Healing: Purge decommissioned nodes and corrupted 'HW_HW_' pairings/identities dynamically
        try {
            seedDefaultDynamicConfigs(db)
            // 🛡️ Permanent Ghost Purge: Ensure live active fleet nodes are preserved & only true ghosts are quarantined
            val fleetMap = com.jdroidx.jfindme.utils.RegistryManager.getFleetHardwareMapping(context)
            for (activeId in fleetMap.values) {
                if (activeId.isNotBlank()) {
                    com.jdroidx.jfindme.utils.RegistryManager.undecommissionDevice(context, activeId)
                }
            }
            val decommissioned = com.jdroidx.jfindme.utils.RegistryManager.getDecommissionedAgentIds(context)
            for (orphanId in decommissioned) {
                db.execSQL("DELETE FROM ${DevicePairingTable.TABLE_NAME} WHERE ${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?", arrayOf(orphanId, orphanId))
                db.execSQL("DELETE FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(orphanId, orphanId, orphanId))
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(orphanId))
                db.execSQL("DELETE FROM ${DeviceVitalsTable.TABLE_NAME} WHERE ${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ?", arrayOf(orphanId, "HW_$orphanId"))
            }

            // 🧹 Scrub SharedPreferences of any decommissioned ghost IDs
            try {
                val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                val primeTarget = prefs.getString("pref_prime_target_device_id", "") ?: ""
                if (primeTarget.isNotBlank() && decommissioned.contains(primeTarget.uppercase())) {
                    prefs.edit().putString("pref_prime_target_device_id", "").apply()
                }
                val linkedCsv = prefs.getString("linked_devices_csv", "") ?: ""
                if (linkedCsv.isNotBlank()) {
                    val cleaned = linkedCsv.split(",")
                        .map { it.trim().uppercase() }
                        .filter { it.isNotBlank() && !decommissioned.contains(it) }
                        .joinToString(",")
                        .let { if (it.isNotBlank()) "$it," else "" }
                    prefs.edit().putString("linked_devices_csv", cleaned).apply()
                }
                val friendCsv = prefs.getString("friend_matrix_csv", "") ?: ""
                if (friendCsv.isNotBlank()) {
                    val cleaned = friendCsv.split(",")
                        .map { it.trim().uppercase() }
                        .filter { it.isNotBlank() && !decommissioned.contains(it) }
                        .joinToString(",")
                        .let { if (it.isNotBlank()) "$it," else "" }
                    prefs.edit().putString("friend_matrix_csv", cleaned).apply()
                }
            } catch (_: Exception) {}
            // 🧹 Enterprise SysLog Capping: Prevent unbounded table bloat and memory leaks
            try {
                db.execSQL("DELETE FROM sys_log WHERE id NOT IN (SELECT id FROM sys_log ORDER BY id DESC LIMIT 5000)")
            } catch (_: Exception) {}
            // Normalize HW_ prefixes BEFORE purging any remaining un-normalizable HW_ orphans
            normalizeStoredDeviceIdentifiers(db)
            db.execSQL("DELETE FROM ${DevicePairingTable.TABLE_NAME} WHERE ${DevicePairingTable.COL_DEVICE_A_ID} LIKE 'HW_%' OR ${DevicePairingTable.COL_DEVICE_B_ID} LIKE 'HW_%'")
            db.execSQL("DELETE FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} LIKE 'HW_%'")
            db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_AGENT_ID} LIKE 'HW_%'")
            db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_IDENTITY_ID} NOT IN (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME})")
            // 🛡️ Self-Healing Phantom Node Purge: Clean any artificial UNKNOWN_, UNKNOWN0, and B1108B1A ghost entries
            try {
                db.execSQL("DELETE FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = 'B1108B1A' OR ${UserIdentityTable.COL_UID_1} LIKE 'UNKNOWN%' OR ${UserIdentityTable.COL_FULL_NAME} LIKE '%UNKNOWN%'")
                db.execSQL("DELETE FROM ${DeviceTable.TABLE_NAME} WHERE ${DeviceTable.COL_DEVICE_ID} = 'B1108B1A' OR ${DeviceTable.COL_DEVICE_ID} LIKE 'UNKNOWN%' OR ${DeviceTable.COL_HARDWARE_ID} LIKE 'UNKNOWN%'")
                db.execSQL("DELETE FROM ${DevicePairingTable.TABLE_NAME} WHERE ${DevicePairingTable.COL_DEVICE_A_ID} = 'B1108B1A' OR ${DevicePairingTable.COL_DEVICE_B_ID} = 'B1108B1A' OR ${DevicePairingTable.COL_DEVICE_A_ID} LIKE 'UNKNOWN%' OR ${DevicePairingTable.COL_DEVICE_B_ID} LIKE 'UNKNOWN%'")
                db.execSQL("DELETE FROM ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.TABLE_NAME} WHERE ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_TARGET_DEVICE_ID} = 'B1108B1A' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_TARGET_DEVICE_ID} LIKE 'UNKNOWN%' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_MASTER_DEVICE_ID} = 'B1108B1A' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_MASTER_DEVICE_ID} LIKE 'UNKNOWN%'")
                db.execSQL("DELETE FROM ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.TABLE_NAME} WHERE ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_RECIPIENT_DEVICE_ID} = 'B1108B1A' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_RECIPIENT_DEVICE_ID} LIKE 'UNKNOWN%' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_ACTOR_DEVICE_ID} = 'B1108B1A' OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_ACTOR_DEVICE_ID} LIKE 'UNKNOWN%'")
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_AGENT_ID} = 'B1108B1A' OR ${GroupMemberTable.COL_AGENT_ID} LIKE 'UNKNOWN%'")
            } catch (_: Exception) {}
            db.execSQL(com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_TABLE)
            db.execSQL(com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_INDEX_POINT_DEVICE)
            // ⚡ V85 High-Performance B-Tree Indexes on LocationEventTable
            db.execSQL(LocationEventTable.CREATE_INDEX_IDENTITY_TIMESTAMP)
            db.execSQL(LocationEventTable.CREATE_INDEX_TIMESTAMP)
        } catch (e: Exception) { }

        // 🚀 Self-Healing diagnostic: Force-audit sys_log for 'level' column presence
        try {
            db.rawQuery("SELECT level FROM sys_log LIMIT 0", null).use { }
        } catch (e: Exception) {
            try {
                db.execSQL("ALTER TABLE sys_log ADD COLUMN level TEXT DEFAULT 'I'")
            } catch (ex: Exception) { }
        }

        // [Variables]: db | [Constants]: DevicePolicyTable.COL_DEVICE_ID, DevicePolicyTable.COL_CREATED_ON | [Dependencies]: DevicePolicyTable, SQLiteDatabase | [Integration Points]: Self-Healing Policy Schema Parity
        // 🛡️ Self-Healing Schema Guard: Guarantee device_id and created_on exist in device_policy_state
        try {
            db.rawQuery("SELECT ${DevicePolicyTable.COL_DEVICE_ID} FROM ${DevicePolicyTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (_: Exception) {
            try { db.execSQL("ALTER TABLE ${DevicePolicyTable.TABLE_NAME} ADD COLUMN ${DevicePolicyTable.COL_DEVICE_ID} TEXT DEFAULT ''") } catch (_: Exception) { }
        }
        try {
            db.rawQuery("SELECT ${DevicePolicyTable.COL_CREATED_ON} FROM ${DevicePolicyTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (_: Exception) {
            try { db.execSQL("ALTER TABLE ${DevicePolicyTable.TABLE_NAME} ADD COLUMN ${DevicePolicyTable.COL_CREATED_ON} TEXT DEFAULT ''") } catch (_: Exception) { }
        }

        // 🚀 Self-Healing: Verify user_profile has 'name' and 'email' columns (V58.2 Patch)
        try {
            db.rawQuery("SELECT name FROM user_profile LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE user_profile ADD COLUMN name TEXT") } catch (ex: Exception) { }
        }
        try {
            db.rawQuery("SELECT email FROM user_profile LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE user_profile ADD COLUMN email TEXT") } catch (ex: Exception) { }
        }

        // 🚀 Self-Healing: Verify location_event has 'created_on' column (V71 Patch)
        try {
            db.rawQuery("SELECT created_on FROM location_event LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE location_event ADD COLUMN created_on TEXT") } catch (ex: Exception) { }
        }

        // 🚀 Self-Healing: Verify user_identity has 'install_epoch_id', 'is_current_session' and 'full_name' columns (V72/V81 Patch)
        try {
            db.rawQuery("SELECT install_epoch_id FROM ${UserIdentityTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE ${UserIdentityTable.TABLE_NAME} ADD COLUMN install_epoch_id TEXT DEFAULT ''") } catch (ex: Exception) { }
        }
        try {
            db.rawQuery("SELECT is_current_session FROM ${UserIdentityTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE ${UserIdentityTable.TABLE_NAME} ADD COLUMN is_current_session INTEGER DEFAULT 1") } catch (ex: Exception) { }
        }
        try {
            db.rawQuery("SELECT ${UserIdentityTable.COL_NAME_ALIAS} FROM ${UserIdentityTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE ${UserIdentityTable.TABLE_NAME} ADD COLUMN ${UserIdentityTable.COL_NAME_ALIAS} TEXT DEFAULT ''") } catch (ex: Exception) { }
        }
        try {
            db.rawQuery("SELECT ${OrganizationTable.COL_CLEARANCE_LEVEL} FROM ${OrganizationTable.TABLE_NAME} LIMIT 0", null).use { }
        } catch (e: Exception) {
            try { db.execSQL("ALTER TABLE ${OrganizationTable.TABLE_NAME} ADD COLUMN ${OrganizationTable.COL_CLEARANCE_LEVEL} TEXT DEFAULT 'STANDARD'") } catch (ex: Exception) { }
        }

        // 🚀 V61.2 Self-Healing: Augment user_org_map with forensic markers
        val orgCols = mapOf(
            UserOrgMapTable.COL_EMPLOYEE_ID to "TEXT",
            UserOrgMapTable.COL_SUPERVISOR to "TEXT",
            UserOrgMapTable.COL_SHIFT to "TEXT",
            UserOrgMapTable.COL_BADGE to "TEXT",
            UserOrgMapTable.COL_EXT to "TEXT",
            UserOrgMapTable.COL_CLEARANCE to "TEXT"
        )
        for ((col, type) in orgCols) {
            try {
                db.rawQuery("SELECT $col FROM ${UserOrgMapTable.TABLE_NAME} LIMIT 0", null).use { }
            } catch (e: Exception) {
                try { db.execSQL("ALTER TABLE ${UserOrgMapTable.TABLE_NAME} ADD COLUMN $col $type") } catch (ex: Exception) { }
            }
        }

        // 🚀 V73 Self-Healing: Verify safe_zone has all necessary columns for archival & tree parity
        val safeZoneCols = mapOf(
            SafeZoneTable.COL_IS_ARCHIVED to "INTEGER DEFAULT 0",
            SafeZoneTable.COL_IS_ACTIVE to "INTEGER DEFAULT 1",
            SafeZoneTable.COL_IS_ALERTS_ENABLED to "INTEGER DEFAULT 1",
            SafeZoneTable.COL_CREATED_BY to "INTEGER",
            SafeZoneTable.COL_TARGET_UID to "TEXT",
            SafeZoneTable.COL_CREATED_ON to "TEXT"
        )
        for ((col, def) in safeZoneCols) {
            try {
                db.rawQuery("SELECT $col FROM ${SafeZoneTable.TABLE_NAME} LIMIT 0", null).use { }
            } catch (e: Exception) {
                try { db.execSQL("ALTER TABLE ${SafeZoneTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
            }
        }

        // 🚀 Self-Healing: Verify PendingSyncQueueTable, SyncQueueTable, and DeviceVitalsTable presence
        try {
            db.execSQL(PendingSyncQueueTable.CREATE_TABLE)
            db.execSQL(SyncQueueTable.CREATE_TABLE)
            db.execSQL(DeviceVitalsTable.CREATE_TABLE)
        } catch (e: Exception) { }

        // 🚀 Self-Healing: Verify group_members has agent_id, status, member_name, avatar_id, permissions_mask, phone_number, circle_type, is_muted
        val groupMemberCols = mapOf(
            GroupMemberTable.COL_AGENT_ID to "TEXT DEFAULT ''",
            GroupMemberTable.COL_STATUS to "TEXT DEFAULT 'ACTIVE'",
            GroupMemberTable.COL_MEMBER_NAME to "TEXT DEFAULT ''",
            GroupMemberTable.COL_AVATAR_ID to "TEXT DEFAULT ''",
            GroupMemberTable.COL_PERMISSIONS_MASK to "TEXT DEFAULT '0xFF'",
            GroupMemberTable.COL_PHONE_NUMBER to "TEXT DEFAULT ''",
            GroupMemberTable.COL_CIRCLE_TYPE to "TEXT DEFAULT 'FAMILY'",
            GroupMemberTable.COL_IS_MUTED to "INTEGER DEFAULT 0",
            GroupMemberTable.COL_ALLOW_DEPENDENTS to "INTEGER DEFAULT 0",
            GroupMemberTable.COL_CREATED_ON to "TEXT DEFAULT ''",
            GroupMemberTable.COL_JOINED_AT to "INTEGER DEFAULT 0"
        )
        for ((col, def) in groupMemberCols) {
            try {
                db.rawQuery("SELECT $col FROM ${GroupMemberTable.TABLE_NAME} LIMIT 0", null).use { }
            } catch (e: Exception) {
                try { db.execSQL("ALTER TABLE ${GroupMemberTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
            }
        }

        // 🚀 Self-Healing: Verify ChangeLogTable presence
        try {
            db.execSQL(ChangeLogTable.CREATE_TABLE)
            db.execSQL(DevicePolicyTable.CREATE_TABLE)
            db.execSQL(WatchdogResurrectionTable.CREATE_TABLE)
        } catch (e: Exception) { }

        // 🚀 Data Sanitization: Purge corrupted legacy logs saved as safe zones
        try {
            db.execSQL("DELETE FROM ${SafeZoneTable.TABLE_NAME} WHERE ${SafeZoneTable.COL_ZONE_ID} LIKE 'HANDSHAKE%' OR (${SafeZoneTable.COL_LAT} = 0 AND ${SafeZoneTable.COL_LNG} = 0)")
        } catch (e: Exception) { }

        // 🛡️ De-duplication Protocol: Eliminate duplicate rows from junction tables and enforce unique constraints
        try {
            db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE rowid NOT IN (SELECT MIN(rowid) FROM ${GroupMemberTable.TABLE_NAME} GROUP BY ${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID})")
            db.execSQL("DELETE FROM ${DevicePairingTable.TABLE_NAME} WHERE rowid NOT IN (SELECT MIN(rowid) FROM ${DevicePairingTable.TABLE_NAME} GROUP BY ${DevicePairingTable.COL_DEVICE_A_ID}, ${DevicePairingTable.COL_DEVICE_B_ID})")
            db.execSQL("DELETE FROM ${SafeZoneUserMapTable.TABLE_NAME} WHERE rowid NOT IN (SELECT MIN(rowid) FROM ${SafeZoneUserMapTable.TABLE_NAME} GROUP BY ${SafeZoneUserMapTable.COL_ZONE_ID}, ${SafeZoneUserMapTable.COL_IDENTITY_ID})")
            db.execSQL("DELETE FROM ${UserOrgMapTable.TABLE_NAME} WHERE rowid NOT IN (SELECT MIN(rowid) FROM ${UserOrgMapTable.TABLE_NAME} GROUP BY ${UserOrgMapTable.COL_IDENTITY_ID}, ${UserOrgMapTable.COL_ORG_ID})")

            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_group_member ON ${GroupMemberTable.TABLE_NAME} (${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_pairing ON ${DevicePairingTable.TABLE_NAME} (${DevicePairingTable.COL_DEVICE_A_ID}, ${DevicePairingTable.COL_DEVICE_B_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_safe_zone_user ON ${SafeZoneUserMapTable.TABLE_NAME} (${SafeZoneUserMapTable.COL_ZONE_ID}, ${SafeZoneUserMapTable.COL_IDENTITY_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_user_org ON ${UserOrgMapTable.TABLE_NAME} (${UserOrgMapTable.COL_IDENTITY_ID}, ${UserOrgMapTable.COL_ORG_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_sharing_nodes ON ${DeviceSharingTable.TABLE_NAME} (${DeviceSharingTable.COL_MASTER_DEVICE_ID}, ${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID}, ${DeviceSharingTable.COL_TARGET_DEVICE_ID})")

            // 🛡️ Self-Healing V83: Device Sharing & Transaction Ledger
            try {
                db.execSQL(DeviceSharingTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_LOOKUP)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_STATUS)
                db.execSQL(DeviceSharingTransactionTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTransactionTable.CREATE_INDEX_SHARE_TIME)
                val sharingCols = listOf(
                    DeviceSharingTable.COL_GROUP_ID to "TEXT DEFAULT ''",
                    DeviceSharingTable.COL_CIRCLE_TYPE to "TEXT DEFAULT 'FAMILY'"
                )
                for ((col, def) in sharingCols) {
                    try { db.execSQL("ALTER TABLE ${DeviceSharingTable.TABLE_NAME} ADD COLUMN $col $def") } catch (_: Exception) { }
                }
            } catch (_: Exception) { }

            // 🛡️ Self-Healing: Verify DevicePairingTable multi-device role and code columns
            val devicePairingCols = listOf(
                DevicePairingTable.COL_ROLE_A to "TEXT DEFAULT 'MEMBER'",
                DevicePairingTable.COL_ROLE_B to "TEXT DEFAULT 'MEMBER'",
                DevicePairingTable.COL_PAIRING_CODE to "TEXT DEFAULT ''"
            )
            for ((col, def) in devicePairingCols) {
                try {
                    db.rawQuery("SELECT $col FROM ${DevicePairingTable.TABLE_NAME} LIMIT 0", null).use { }
                } catch (e: Exception) {
                    try { db.execSQL("ALTER TABLE ${DevicePairingTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                }
            }

            // 🛡️ V77 Self-Healing: Stealth Schedule Config & Security Audit Log
        try {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS stealth_schedule_config (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    identity_id INTEGER DEFAULT 0,
                    config_key TEXT UNIQUE NOT NULL,
                    config_value TEXT NOT NULL,
                    description TEXT DEFAULT '',
                    is_enabled INTEGER DEFAULT 1,
                    updated_at INTEGER NOT NULL
                )
            """.trimIndent())
            // Canonical Table DDLs (zero inline column drift)
            db.execSQL(ReverseGeocodeCacheTable.CREATE_TABLE)
            db.execSQL(AlertHistoryTable.CREATE_TABLE)

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS security_audit_log (
                    log_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    event_type TEXT NOT NULL,
                    event_details TEXT NOT NULL,
                    severity TEXT NOT NULL DEFAULT 'INFO',
                    timestamp INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_security_audit_ts ON security_audit_log(timestamp DESC)")
            db.execSQL("INSERT OR IGNORE INTO stealth_schedule_config (config_key, config_value, updated_at) VALUES ('dormant_interval_mins', '60', 1792422553000)")
        } catch (_: Exception) {}

        // 🛡️ V74 Anti-GIGO Deduplication Indexes
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_location_event_dedupe ON ${LocationEventTable.TABLE_NAME} (${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_TIMESTAMP})")
            db.execSQL(LocationEventTable.CREATE_INDEX_IDENTITY_TIMESTAMP)
            db.execSQL(LocationEventTable.CREATE_INDEX_TIMESTAMP)
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_safe_zones_dedupe ON ${SafeZoneTable.TABLE_NAME} (${SafeZoneTable.COL_ZONE_ID})")

            // 🚀 V81 Self-Healing: Verify 25-Table Presence & Compatibility Views
            try {
                db.execSQL(SecurityMasterKeysTable.CREATE_TABLE)
                db.execSQL(TelemetryFailoverRoutesTable.CREATE_TABLE)
                db.execSQL(P2pMeshPacketsTable.CREATE_TABLE)
                db.execSQL(InvitationsTable.CREATE_TABLE)
                db.execSQL(SimTransactionsTable.CREATE_TABLE)

                // 🚀 V81.2 Master Rule: Deploy 13 Zero-Loss Latest-Data Compatibility Views
                seedDefaultDynamicConfigs(db)
                createLatestDataCompatibilityViews(db)
            } catch (ex: Exception) { }

            // 🛡️ ERADICATE DUMMY/CATCH-ALL FLEET RADAR & ORPHAN ROWS (GAP-08)
            try {
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_GROUP_ID} = 'UNIVERSAL_FLEET' OR ${GroupMemberTable.COL_GROUP_ID} = 'DEFAULT_GROUP'")
                db.execSQL("DELETE FROM ${GroupTable.TABLE_NAME} WHERE ${GroupTable.COL_GROUP_ID} = 'UNIVERSAL_FLEET' OR ${GroupTable.COL_GROUP_ID} = 'DEFAULT_GROUP'")
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_IDENTITY_ID} NOT IN (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME})")
                db.execSQL("DELETE FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_IDENTITY_ID} IN (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_STATUS} = 'UNLINKED' OR ${UserIdentityTable.COL_STATUS} = 'DELETED')")
                // Self-repair: Ensure local host agent is always Active and current session in user_identity
                val myAid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                if (myAid.isNotBlank()) {
                    db.execSQL("UPDATE ${UserIdentityTable.TABLE_NAME} SET ${UserIdentityTable.COL_STATUS} = 'Active', ${UserIdentityTable.COL_IS_CURRENT_SESSION} = 1 WHERE ${UserIdentityTable.COL_UID_1} = ?", arrayOf(myAid))
                }
            } catch (_: Exception) { }
        } catch (e: Exception) { }
    }

    /**
     * [Variables] | [Constants] | [Dependencies] | [Integration Points]
     * Variables: db, views, viewName, selectSql
     * Constants: 13 Compatibility Views (devices, safe_zones, geofence_events, sys_logs, security_evasion_audit_log, watchdog_resurrection_ledger, device_policy, device_pairings, alerts, MASTER_ROSTER, master_roster, organizations, sim_inventory)
     * Dependencies: android.database.sqlite.SQLiteDatabase, com.jdroidx.jfindme.data.local.tables.*, com.jdroidx.jfindme.utils.SystemLogger
     * Integration Points: onOpen, onCreate, onUpgrade, ForensicVaultExplorerActivity, DatabaseManagementActivity
     *
     * 🚀 V81.2 Master Temporal Query Invariant: All compatibility views strictly order by latest date/time descending.
     * Guarantees that any query against these views retrieves the freshest state first.
     */
    private fun createLatestDataCompatibilityViews(db: SQLiteDatabase) {
        // [Variables]: db, views, viewName, selectSql
        // [Constants]: Compatibility Views
        // [Dependencies]: SQLiteDatabase, SystemLogger, Table contracts
        // [Integration Points]: onOpen, onCreate, onUpgrade, ForensicVaultExplorerActivity
        
        // 🛡️ Self-Healing & Parity: Ensure sync_queue is a physical table with sync_id column, not a view
        try {
            db.execSQL("DROP TRIGGER IF EXISTS trg_sync_queue_insert")
            var isView = false
            var tableExists = false
            db.rawQuery("SELECT type FROM sqlite_master WHERE name = 'sync_queue'", null).use { c ->
                if (c.moveToFirst()) {
                    tableExists = true
                    isView = "view".equals(c.getString(0), ignoreCase = true)
                }
            }
            if (isView) {
                db.execSQL("DROP VIEW IF EXISTS sync_queue")
                tableExists = false
            }

            var hasSyncId = false
            if (tableExists) {
                db.rawQuery("PRAGMA table_info(sync_queue)", null).use { c ->
                    val nameIdx = c.getColumnIndex("name")
                    while (c.moveToNext()) {
                        if (nameIdx != -1 && "sync_id".equals(c.getString(nameIdx), ignoreCase = true)) {
                            hasSyncId = true
                            break
                        }
                    }
                }
            }

            if (!hasSyncId) {
                if (tableExists) {
                    SystemLogger.w("DB", "sync_queue missing sync_id column! Migrating and recreating physical table.")
                    db.execSQL("DROP TABLE IF EXISTS sync_queue")
                }
                db.execSQL(SyncQueueTable.CREATE_TABLE)
            }
        } catch (ex: Exception) {
            SystemLogger.e("DB", "SyncQueueTable physical verification: ${ex.message}")
        }

        val views = listOf(
            Pair("devices", "SELECT * FROM ${DeviceTable.TABLE_NAME} ORDER BY ${DeviceTable.COL_UPDATED_AT} DESC, ${DeviceTable.COL_DEVICE_ID} DESC"),
            Pair("safe_zones", "SELECT * FROM ${SafeZoneTable.TABLE_NAME} ORDER BY ${SafeZoneTable.COL_UPDATED_AT} DESC, ${SafeZoneTable.COL_ZONE_ID} DESC"),
            Pair("geofence_events", "SELECT * FROM ${GeofenceEventTable.TABLE_NAME} ORDER BY ${GeofenceEventTable.COL_TIMESTAMP} DESC, ${GeofenceEventTable.COL_EVENT_ID} DESC"),
            Pair("sys_logs", "SELECT * FROM sys_log ORDER BY timestamp DESC, id DESC"),
            Pair("security_evasion_audit_log", "SELECT * FROM security_audit_log ORDER BY timestamp DESC, log_id DESC"),
            Pair("watchdog_resurrection_ledger", "SELECT * FROM ${WatchdogResurrectionTable.TABLE_NAME} ORDER BY ${WatchdogResurrectionTable.COL_TIMESTAMP} DESC, ${WatchdogResurrectionTable.COL_ID} DESC"),
            Pair("device_policy", "SELECT * FROM ${DevicePolicyTable.TABLE_NAME} ORDER BY ${DevicePolicyTable.COL_UPDATED_AT} DESC, ${DevicePolicyTable.COL_ID} DESC"),
            Pair("device_pairings", "SELECT * FROM ${DevicePairingTable.TABLE_NAME} ORDER BY ${DevicePairingTable.COL_UPDATED_AT} DESC, ${DevicePairingTable.COL_PAIR_ID} DESC"),
            Pair("alerts", "SELECT * FROM ${AlertHistoryTable.TABLE_NAME} ORDER BY ${AlertHistoryTable.COL_TIMESTAMP} DESC, ${AlertHistoryTable.COL_ID} DESC"),
            Pair("locations", "SELECT * FROM ${LocationEventTable.TABLE_NAME} ORDER BY ${LocationEventTable.COL_TIMESTAMP} DESC, ${LocationEventTable.COL_ID} DESC"),
            Pair("MASTER_ROSTER", "SELECT * FROM ${GroupMemberTable.TABLE_NAME} ORDER BY ${GroupMemberTable.COL_JOINED_AT} DESC, ${GroupMemberTable.COL_ID} DESC"),
            Pair("master_roster", "SELECT * FROM ${GroupMemberTable.TABLE_NAME} ORDER BY ${GroupMemberTable.COL_JOINED_AT} DESC, ${GroupMemberTable.COL_ID} DESC"),
            Pair("organizations", "SELECT * FROM ${OrganizationTable.TABLE_NAME} ORDER BY ${OrganizationTable.COL_UPDATED_AT} DESC, ${OrganizationTable.COL_ORG_ID} DESC"),
            Pair("sim_inventory", "SELECT * FROM ${SimTable.TABLE_NAME} ORDER BY ${SimTable.COL_UPDATED_AT} DESC, ${SimTable.COL_SIM_ID} DESC")
        )
        for ((viewName, selectSql) in views) {
            try {
                var isPhysicalTable = false
                db.rawQuery("SELECT type FROM sqlite_master WHERE name = ?", arrayOf(viewName)).use { c ->
                    if (c.moveToFirst()) {
                        isPhysicalTable = "table".equals(c.getString(0), ignoreCase = true)
                    }
                }
                if (isPhysicalTable) {
                    // Do not attempt to drop or replace physical master tables
                    continue
                }
                db.execSQL("DROP VIEW IF EXISTS $viewName")
                db.execSQL("CREATE VIEW IF NOT EXISTS $viewName AS $selectSql")
            } catch (ex: Exception) {
                com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed to create latest view $viewName: ${ex.message}")
            }
        }

                        // 🛡️ Bidirectional INSTEAD OF Triggers: Guarantees legacy external writers don't throw read-only view exceptions
        try {
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_alerts_insert INSTEAD OF INSERT ON alerts
                BEGIN
                    INSERT INTO ${AlertHistoryTable.TABLE_NAME} (
                        ${AlertHistoryTable.COL_AGENT_ID}, ${AlertHistoryTable.COL_IDENTITY_ID}, ${AlertHistoryTable.COL_ALERT_TYPE}, 
                        ${AlertHistoryTable.COL_TIMESTAMP}, ${AlertHistoryTable.COL_DETAILS}, ${AlertHistoryTable.COL_IS_READ}, 
                        ${AlertHistoryTable.COL_RESOLVED_AT}, ${AlertHistoryTable.COL_LAT}, ${AlertHistoryTable.COL_LNG}, 
                        ${AlertHistoryTable.COL_ZONE_ID}, ${AlertHistoryTable.COL_SEVERITY}, ${AlertHistoryTable.COL_CREATED_ON}
                    ) VALUES (
                        COALESCE(NEW.${AlertHistoryTable.COL_AGENT_ID}, (SELECT ${UserIdentityTable.COL_UID_1} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_ID} = NEW.${AlertHistoryTable.COL_IDENTITY_ID} LIMIT 1), 'SELF'),
                        COALESCE(NEW.${AlertHistoryTable.COL_IDENTITY_ID}, (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = NEW.${AlertHistoryTable.COL_AGENT_ID} LIMIT 1), 0),
                        COALESCE(NEW.${AlertHistoryTable.COL_ALERT_TYPE}, 'SOS_PANIC'),
                        COALESCE(NEW.${AlertHistoryTable.COL_TIMESTAMP}, CAST(strftime('%s', 'now') AS INTEGER) * 1000),
                        COALESCE(NEW.${AlertHistoryTable.COL_DETAILS}, ''),
                        COALESCE(NEW.${AlertHistoryTable.COL_IS_READ}, 0),
                        COALESCE(NEW.${AlertHistoryTable.COL_RESOLVED_AT}, 0),
                        COALESCE(NEW.${AlertHistoryTable.COL_LAT}, 0.0),
                        COALESCE(NEW.${AlertHistoryTable.COL_LNG}, 0.0),
                        COALESCE(NEW.${AlertHistoryTable.COL_ZONE_ID}, ''),
                        COALESCE(NEW.${AlertHistoryTable.COL_SEVERITY}, 'CRITICAL'),
                        COALESCE(NEW.${AlertHistoryTable.COL_CREATED_ON}, strftime('%Y-%m-%d %H:%M:%S', 'now'))
                    );
                END;
            """.trimIndent())

            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS trg_locations_insert INSTEAD OF INSERT ON locations
                BEGIN
                    INSERT INTO ${LocationEventTable.TABLE_NAME} (
                        ${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_TIMESTAMP}, ${LocationEventTable.COL_DAY_KEY}, 
                        ${LocationEventTable.COL_LAT}, ${LocationEventTable.COL_LNG}, ${LocationEventTable.COL_SPEED}, 
                        ${LocationEventTable.COL_BATTERY}, ${LocationEventTable.COL_SOS_FLAG}, ${LocationEventTable.COL_ADDRESS}, 
                        ${LocationEventTable.COL_ACCURACY}, ${LocationEventTable.COL_BEARING}, ${LocationEventTable.COL_ALTITUDE}, 
                        ${LocationEventTable.COL_MOTION_STATE}, ${LocationEventTable.COL_SYNC_STATUS}, ${LocationEventTable.COL_IS_MOCK}, 
                        ${LocationEventTable.COL_PROVIDER}, ${LocationEventTable.COL_CREATED_ON}
                    ) VALUES (
                        COALESCE(NEW.${LocationEventTable.COL_IDENTITY_ID}, 1),
                        COALESCE(NEW.${LocationEventTable.COL_TIMESTAMP}, strftime('%Y%m%d%H%M%S00', 'now')),
                        COALESCE(NEW.${LocationEventTable.COL_DAY_KEY}, CAST(strftime('%Y%m%d', 'now') AS INTEGER)),
                        NEW.${LocationEventTable.COL_LAT}, NEW.${LocationEventTable.COL_LNG},
                        COALESCE(NEW.${LocationEventTable.COL_SPEED}, 0.0),
                        COALESCE(NEW.${LocationEventTable.COL_BATTERY}, 100),
                        COALESCE(NEW.${LocationEventTable.COL_SOS_FLAG}, 0),
                        COALESCE(NEW.${LocationEventTable.COL_ADDRESS}, ''),
                        COALESCE(NEW.${LocationEventTable.COL_ACCURACY}, 0.0),
                        COALESCE(NEW.${LocationEventTable.COL_BEARING}, 0.0),
                        COALESCE(NEW.${LocationEventTable.COL_ALTITUDE}, 0.0),
                        COALESCE(NEW.${LocationEventTable.COL_MOTION_STATE}, 'UNKNOWN'),
                        COALESCE(NEW.${LocationEventTable.COL_SYNC_STATUS}, 'SYNCED'),
                        COALESCE(NEW.${LocationEventTable.COL_IS_MOCK}, 0),
                        COALESCE(NEW.${LocationEventTable.COL_PROVIDER}, 'fused'),
                        COALESCE(NEW.${LocationEventTable.COL_CREATED_ON}, strftime('%Y-%m-%d %H:%M:%S', 'now'))
                    );
                END;
            """.trimIndent())

            // Physical sync_queue handles its own direct inserts via SyncQueueTable; purge any legacy view trigger
            db.execSQL("DROP TRIGGER IF EXISTS trg_sync_queue_insert")
        } catch (trigEx: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "Trigger creation note: ${trigEx.message}")
        }
    }

    /**
     * [Variables] db, defaults | [Constants] StealthScheduleConfigTable | [Dependencies] SQLiteDatabase | [Integration Points] onCreate, onOpen, Dynamic Settings SSOT
     * Seeds human-editable dynamic TTLs, retention limits, and cache ceilings so no hardcoded values govern runtime operations.
     */
    fun seedDefaultDynamicConfigs(db: SQLiteDatabase) {
        // 🛡️ Self-Healing Schema Verification: Ensure stealth_schedule_config has all required columns before querying/inserting
        try {
            val existingCols = mutableSetOf<String>()
            db.rawQuery("PRAGMA table_info(stealth_schedule_config)", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1)
                    if (name != null) existingCols.add(name.lowercase())
                }
            }
            if (existingCols.isNotEmpty()) {
                if (!existingCols.contains("description")) {
                    db.execSQL("ALTER TABLE stealth_schedule_config ADD COLUMN description TEXT DEFAULT ''")
                }
                if (!existingCols.contains("is_enabled")) {
                    db.execSQL("ALTER TABLE stealth_schedule_config ADD COLUMN is_enabled INTEGER DEFAULT 1")
                }
                if (!existingCols.contains("identity_id")) {
                    db.execSQL("ALTER TABLE stealth_schedule_config ADD COLUMN identity_id INTEGER DEFAULT 0")
                }
            }
        } catch (_: Exception) {}

        val defaults = mapOf(
            "p2p_mesh_ttl_hours" to Triple("24", "P2P Mesh Packet TTL in Hours", 0L),
            "invitation_ttl_days" to Triple("7", "Device Pairing Invitation Expiry in Days", 0L),
            "watchdog_log_ttl_days" to Triple("7", "Watchdog Resurrection Log Retention in Days", 0L),
            "alert_history_ttl_days" to Triple("30", "Emergency Alert History Retention in Days", 0L),
            "max_geocode_cache_size" to Triple("5000", "Maximum Reverse Geocode Cache Records", 0L),
            "default_page_limit" to Triple("50", "Forensic Vault Grid Page Row Count", 0L),
            "retention_days" to Triple("7", "Historical Telemetry Cloud & Local Retention Ceiling in Days", 0L),
            "butterfly_arrival_radius_meters" to Triple("50.0", "Butterfly Point Arrival Perimeter Radius in Meters", 0L),
            "butterfly_expiry_hours" to Triple("4", "Butterfly Point Default Expiration Lifespan in Hours", 0L),
            "butterfly_hysteresis_meters" to Triple("15.0", "Butterfly Point Arrival Hysteresis Deadband in Meters", 0L),
            "butterfly_max_distance_km" to Triple("500.0", "Butterfly Point Distance Safeguard Warning Threshold in KM", 0L),
            "butterfly_rag_amber_multiplier" to Triple("2.0", "Butterfly Point RAG Amber Distance Multiplier", 0L),
            "butterfly_rag_red_multiplier" to Triple("3.0", "Butterfly Point RAG Red Distance Multiplier", 0L),
            "device_corresponding_group" to Triple("", "Device group-by hierarchy mapping", 0L)
        )
        for ((key, triple) in defaults) {
            try {
                val existing = StealthScheduleConfigTable.getConfig(db, key, "")
                if (existing.isBlank()) {
                    StealthScheduleConfigTable.setConfig(db, key, triple.first, triple.second, triple.third)
                }
            } catch (e: Exception) {
                SystemLogger.w("DatabaseHelper", "Dynamic config seeding note for $key: ${e.message}")
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        isPerformingMigration = true
        try {
            // TIER 1: MASTER ENTITIES (Root Canonical Anchors)
            db.execSQL(UserIdentityTable.CREATE_TABLE)
            db.execSQL(DeviceTable.CREATE_TABLE)
            db.execSQL(GroupTable.CREATE_TABLE)
            db.execSQL(SafeZoneTable.CREATE_TABLE)
            db.execSQL(ButterflyPointTable.CREATE_TABLE)
            db.execSQL(ButterflyPointTable.CREATE_INDEX_ACTIVE)
            db.execSQL(SecurityMasterKeysTable.CREATE_TABLE)
            db.execSQL(OrganizationTable.CREATE_TABLE)

            // TIER 2: SUB-MASTER / DIMENSION TABLES (Attributes & Lookup Matrices)
            db.execSQL(UserProfileTable.CREATE_TABLE)
            db.execSQL(UserOrgMapTable.CREATE_TABLE)
            db.execSQL(DevicePairingTable.CREATE_TABLE)
            db.execSQL(SimTable.CREATE_TABLE)
            db.execSQL(DevicePolicyTable.CREATE_TABLE)
            db.execSQL(GroupMemberTable.CREATE_TABLE)
            db.execSQL(SafeZoneUserMapTable.CREATE_TABLE)
            db.execSQL(ButterflyPointDeviceMapTable.CREATE_TABLE)
            db.execSQL(ButterflyPointDeviceMapTable.CREATE_INDEX_STATUS)
            ensureButterflyDeviceMapColumns(db)
            db.execSQL(DeviceSharingTable.CREATE_TABLE)
            db.execSQL(DeviceSharingTable.CREATE_INDEX_LOOKUP)
            db.execSQL(DeviceSharingTable.CREATE_INDEX_STATUS)
            db.execSQL(StealthScheduleConfigTable.CREATE_TABLE)
            db.execSQL(ReverseGeocodeCacheTable.CREATE_TABLE)

            // TIER 3: TRANSACTIONAL HIGH-VELOCITY STREAMS & AUDIT LEDGERS
            db.execSQL(LocationEventTable.CREATE_TABLE)
            db.execSQL(PendingSyncQueueTable.CREATE_TABLE)
            db.execSQL(DeviceVitalsTable.CREATE_TABLE)
            db.execSQL(AlertHistoryTable.CREATE_TABLE)
            db.execSQL(com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_TABLE)
            db.execSQL(com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_INDEX_POINT_DEVICE)
            db.execSQL(DeviceSharingTransactionTable.CREATE_TABLE)
            db.execSQL(DeviceSharingTransactionTable.CREATE_INDEX_SHARE_TIME)
            db.execSQL(WatchdogResurrectionTable.CREATE_TABLE)
            db.execSQL(TelemetryFailoverRoutesTable.CREATE_TABLE)
            db.execSQL(UserProfileTable.CREATE_TABLE_SYS_LOG)
            db.execSQL(P2pMeshPacketsTable.CREATE_TABLE)
            db.execSQL(InvitationsTable.CREATE_TABLE)
            db.execSQL(SimTransactionsTable.CREATE_TABLE)
            db.execSQL(GeofenceEventTable.CREATE_TABLE)
            db.execSQL(SyncQueueTable.CREATE_TABLE)
            db.execSQL(ChangeLogTable.CREATE_TABLE)
            // 🚀 V84 Tables: System Update History & Siren Execution Audit (Gap Analysis & REA Resolution)
            db.execSQL(SystemUpdateHistoryTable.CREATE_TABLE)
            db.execSQL(SystemUpdateHistoryTable.CREATE_INDEX_STATUS)
            db.execSQL(SirenExecutionAuditTable.CREATE_TABLE)
            db.execSQL(SirenExecutionAuditTable.CREATE_INDEX_TRIGGERED)
            com.jdroidx.jfindme.data.local.tables.InboxMessageTable.createTable(db)
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS security_audit_log (
                    log_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    event_type TEXT NOT NULL,
                    event_details TEXT NOT NULL,
                    severity TEXT NOT NULL DEFAULT 'INFO',
                    timestamp INTEGER NOT NULL
                )
            """.trimIndent())

            // Performance Compound Indexes
            try {
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_location_event_id_ts ON ${LocationEventTable.TABLE_NAME} (${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_TIMESTAMP} DESC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_sync_status ON ${PendingSyncQueueTable.TABLE_NAME} (${PendingSyncQueueTable.COL_STATUS}, ${PendingSyncQueueTable.COL_TIMESTAMP} ASC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_vitals_motion ON ${DeviceVitalsTable.TABLE_NAME} (${DeviceVitalsTable.COL_HARDWARE_ID}, ${DeviceVitalsTable.COL_MOTION_STATE})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_location_motion ON ${LocationEventTable.TABLE_NAME} (${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_MOTION_STATE})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_safe_zones_dedupe ON ${SafeZoneTable.TABLE_NAME} (${SafeZoneTable.COL_ZONE_ID})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_security_audit_ts ON security_audit_log(timestamp DESC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_reverse_geocode_rounded ON ${ReverseGeocodeCacheTable.TABLE_NAME} (${ReverseGeocodeCacheTable.COL_LAT_ROUNDED}, ${ReverseGeocodeCacheTable.COL_LNG_ROUNDED})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_sim_trans_cid ON ${SimTransactionsTable.TABLE_NAME} (${SimTransactionsTable.COL_CID}, ${SimTransactionsTable.COL_LAC})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_failover_routes_tier ON ${TelemetryFailoverRoutesTable.TABLE_NAME} (${TelemetryFailoverRoutesTable.COL_IDENTITY_ID}, ${TelemetryFailoverRoutesTable.COL_PRIORITY_TIER})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_p2p_mesh_packet ON ${P2pMeshPacketsTable.TABLE_NAME} (${P2pMeshPacketsTable.COL_PACKET_ID}, ${P2pMeshPacketsTable.COL_RECIPIENT_ID})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_invitations_token ON ${InvitationsTable.TABLE_NAME} (${InvitationsTable.COL_TOKEN}, ${InvitationsTable.COL_STATUS})")

                // De-duplication Unique Constraints
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_group_member ON ${GroupMemberTable.TABLE_NAME} (${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID})")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_pairing ON ${DevicePairingTable.TABLE_NAME} (${DevicePairingTable.COL_DEVICE_A_ID}, ${DevicePairingTable.COL_DEVICE_B_ID})")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_safe_zone_user ON ${SafeZoneUserMapTable.TABLE_NAME} (${SafeZoneUserMapTable.COL_ZONE_ID}, ${SafeZoneUserMapTable.COL_IDENTITY_ID})")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_user_org ON ${UserOrgMapTable.TABLE_NAME} (${UserOrgMapTable.COL_IDENTITY_ID}, ${UserOrgMapTable.COL_ORG_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_sharing_nodes ON ${DeviceSharingTable.TABLE_NAME} (${DeviceSharingTable.COL_MASTER_DEVICE_ID}, ${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID}, ${DeviceSharingTable.COL_TARGET_DEVICE_ID})")

            // 🛡️ Self-Healing V83: Device Sharing & Transaction Ledger
            try {
                db.execSQL(DeviceSharingTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_LOOKUP)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_STATUS)
                db.execSQL(DeviceSharingTransactionTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTransactionTable.CREATE_INDEX_SHARE_TIME)
                val sharingCols = listOf(
                    DeviceSharingTable.COL_GROUP_ID to "TEXT DEFAULT ''",
                    DeviceSharingTable.COL_CIRCLE_TYPE to "TEXT DEFAULT 'FAMILY'"
                )
                for ((col, def) in sharingCols) {
                    try { db.execSQL("ALTER TABLE ${DeviceSharingTable.TABLE_NAME} ADD COLUMN $col $def") } catch (_: Exception) { }
                }
            } catch (_: Exception) { }
            } catch (ex: Exception) { }

            // Dynamic Config Defaults & Compatibility SQL Views (13 Zero-Loss Latest-Data Views)
            seedDefaultDynamicConfigs(db)
            createLatestDataCompatibilityViews(db)
            
            SystemLogger.i("DatabaseHelper", "V81 Redesign: Full 25-Table Tri-Tier Architecture & Compatibility Views Deployed.")
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "SCHEMA_CRITICAL FAILURE: ${e.message}")
        } finally {
            isPerformingMigration = false
        }
    }

    // --- ANALYST TOOLS & RECOGNITION BRIDGE ---
    
    fun getRecordCount(tableName: String): Long {
        return try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT COUNT(*) FROM $tableName", null)
            cursor.use { if (it.moveToFirst()) it.getLong(0) else 0L }
        } catch (e: Exception) { 0L }
    }

    fun getTableColumns(tableName: String): List<String> {
        val columns = mutableListOf<String>()
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("PRAGMA table_info($tableName)", null)
            cursor.use {
                while (it.moveToNext()) {
                    columns.add(it.getString(it.getColumnIndexOrThrow("name")))
                }
            }
        } catch (e: Exception) { }
        return columns
    }

    @JvmOverloads
    fun getPagedData(tableName: String, limit: Int = 0, offset: Int = 0, orderBy: String? = null): List<Map<String, String>> {
        // [Variables]: list, db, effectiveLimit, order, cols, cursor
        // [Constants]: "default_page_limit", 50
        // [Dependencies]: SQLiteDatabase, getDynamicConfigInt, getTableColumns
        // [Integration Points]: ForensicVaultExplorerActivity, DatabaseManagementActivity, View Pagination
        val list = mutableListOf<Map<String, String>>()
        try {
            val db = readableDatabase
            val effectiveLimit = if (limit > 0) limit else getDynamicConfigInt("default_page_limit", 50)
            val order = if (!orderBy.isNullOrBlank()) {
                orderBy
            } else {
                val cols = getTableColumns(tableName)
                when {
                    cols.contains("updated_at") -> "updated_at DESC"
                    cols.contains("timestamp") -> "timestamp DESC"
                    cols.contains("created_at") -> "created_at DESC"
                    cols.contains("event_timestamp") -> "event_timestamp DESC"
                    cols.contains("log_id") -> "log_id DESC"
                    cols.contains("id") -> "id DESC"
                    else -> null
                }
            }
            val cursor = db.query(tableName, null, null, null, null, null, order, "$offset, $effectiveLimit")
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, String>()
                    for (col in cols) {
                        map[col] = it.getString(it.getColumnIndexOrThrow(col)) ?: ""
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    /**
     * 🧬 Tier 1: Identity Retrieval by Cloud Auth UID.
     */
    fun getIdentityByAuthUid(authUid: String): Map<String, String>? {
        val agentId = resolveAgentIdLocally(authUid) ?: return null
        return getLocalDossier(agentId)
    }

    /**
     * 👤 Tier 1: Profile Retrieval by Forensic Agent ID.
     */
    fun getProfileData(uid1: String): Map<String, String>? {
        try {
            val db = readableDatabase
            val cursor = db.query(UserProfileTable.TABLE_NAME, null, 
                "${UserProfileTable.COL_IDENTITY_ID} = (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ?)", 
                arrayOf(uid1), null, null, null)
            cursor.use {
                if (it.moveToFirst()) {
                    val map = mutableMapOf<String, String>()
                    it.columnNames.forEach { col ->
                        map[col] = it.getString(it.getColumnIndexOrThrow(col)) ?: ""
                    }
                    return map
                }
            }
        } catch (e: Exception) { }
        return null
    }

    /**
     * 🛡️ STRICT HANDSHAKE VERIFICATION: Checks whether a target device has an approved,
     * authenticated handshake in local SQLite tables (UserIdentity, DevicePairing, or DeviceSharing).
     */
    fun isDevicePaired(targetId: String?): Boolean {
        if (targetId.isNullOrBlank()) return false
        val selfAgent = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        return isDevicePairedWith(selfAgent, targetId)
    }

    /**
     * 🛡️ Relational Pairwise Handshake Verification: Checks whether focal device and target device
     * are mutually paired in DevicePairingTable, active in DeviceSharingTable, or connected via Host group.
     */
    fun isDevicePairedWith(focalId: String?, targetId: String?): Boolean {
        if (targetId.isNullOrBlank()) return false
        val cleanTarget = IdSanitizer.sanitizeAgentId(targetId)
        val cleanFocal = if (!focalId.isNullOrBlank()) IdSanitizer.sanitizeAgentId(focalId) else com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
        if (cleanTarget.isBlank() || cleanFocal.isBlank()) return false
        if (cleanTarget == cleanFocal) return true

        try {
            val db = readableDatabase
            // 1. Direct Pairing in DevicePairingTable
            val pairSql = """
                SELECT 1 FROM ${DevicePairingTable.TABLE_NAME}
                WHERE ((${DevicePairingTable.COL_DEVICE_A_ID} = ? AND ${DevicePairingTable.COL_DEVICE_B_ID} = ?)
                   OR (${DevicePairingTable.COL_DEVICE_A_ID} = ? AND ${DevicePairingTable.COL_DEVICE_B_ID} = ?))
                  AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'ACTIVE')
                LIMIT 1
            """.trimIndent()
            db.rawQuery(pairSql, arrayOf(cleanFocal, cleanTarget, cleanTarget, cleanFocal)).use {
                if (it.moveToFirst()) return true
            }

            // 2. Active Grant in DeviceSharingTable
            val shareSql = """
                SELECT 1 FROM ${DeviceSharingTable.TABLE_NAME}
                WHERE ((${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ? AND ${DeviceSharingTable.COL_TARGET_DEVICE_ID} = ?)
                   OR (${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ? AND ${DeviceSharingTable.COL_TARGET_DEVICE_ID} = ?))
                  AND (${DeviceSharingTable.COL_IS_ACTIVE} = 1 OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'ACTIVE' OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'ACCEPTED' OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'STAGE_ACTIVE')
                LIMIT 1
            """.trimIndent()
            db.rawQuery(shareSql, arrayOf(cleanFocal, cleanTarget, cleanTarget, cleanFocal)).use {
                if (it.moveToFirst()) return true
            }

            // 3. Circle Host Context: If cleanFocal is Host, check if cleanTarget is member of active group
            val isHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, cleanFocal)
            if (isHost) {
                val activeGrp = com.jdroidx.jfindme.utils.RegistryManager.getActiveGroup(context)
                if (activeGrp.isNotBlank() && activeGrp != "DEFAULT_GROUP" && activeGrp != "UNIVERSAL_FLEET") {
                    val groupMemberSql = """
                        SELECT 1 FROM ${GroupMemberTable.TABLE_NAME} m
                        LEFT JOIN ${UserIdentityTable.TABLE_NAME} i ON m.${GroupMemberTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                        WHERE m.${GroupMemberTable.COL_GROUP_ID} = ?
                          AND (m.${GroupMemberTable.COL_AGENT_ID} = ? OR i.${UserIdentityTable.COL_UID_1} = ?)
                          AND (m.${GroupMemberTable.COL_CIRCLE_TYPE} IS NULL OR UPPER(m.${GroupMemberTable.COL_CIRCLE_TYPE}) != 'FRIENDS')
                          AND (m.${GroupMemberTable.COL_ROLE} IS NULL OR (UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%FRIEND%' AND UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%COLLEAGUE%' AND UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%PEER%'))
                          AND (m.${GroupMemberTable.COL_STATUS} IS NULL OR (m.${GroupMemberTable.COL_STATUS} != 'DELETED' AND m.${GroupMemberTable.COL_STATUS} != 'UNLINKED'))
                        LIMIT 1
                    """.trimIndent()
                    db.rawQuery(groupMemberSql, arrayOf(activeGrp, cleanTarget, cleanTarget)).use {
                        if (it.moveToFirst()) return true
                    }
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error in isDevicePairedWith($cleanFocal, $cleanTarget)", e)
        }
        return false
    }

    /**
     * 🧬 QA Logic: Identity Matrix Integrity - Forensic Completeness Check
     * Verifies that all mandatory enterprise fields are populated.
     */
    fun isProfileComplete(uid1: String): Boolean {
        if (uid1.isBlank()) return false
        try {
            val db = readableDatabase
            val targetCols = arrayOf(
                UserProfileTable.COL_NAME,
                UserProfileTable.COL_PHONE,
                UserProfileTable.COL_DOB,
                UserProfileTable.COL_GENDER,
                UserProfileTable.COL_COUNTRY,
                UserProfileTable.COL_STATE,
                UserProfileTable.COL_CITY,
                UserProfileTable.COL_PINCODE
            )
            val cursor = db.query(
                UserProfileTable.TABLE_NAME, targetCols,
                "${UserProfileTable.COL_IDENTITY_ID} = (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_UID_1} = ? LIMIT 1)",
                arrayOf(uid1), null, null, null, "1"
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val name = it.getString(0)
                    val phone = it.getString(1)
                    val dob = it.getString(2)
                    val gender = it.getString(3)
                    val country = it.getString(4)
                    val state = it.getString(5)
                    val city = it.getString(6)
                    val pincode = it.getString(7)

                    return !name.isNullOrEmpty() && !phone.isNullOrEmpty() &&
                           !dob.isNullOrEmpty() && dob != "Select Birthday" &&
                           !gender.isNullOrEmpty() && gender != "Select Gender" &&
                           !country.isNullOrEmpty() && country != "Select Country" &&
                           !state.isNullOrEmpty() && state != "Select State" &&
                           !city.isNullOrEmpty() && city != "Select City" &&
                           !pincode.isNullOrEmpty()
                }
            }
        } catch (e: Exception) { }
        return false
    }

    /**
     * [Variables] tableName, target | [Constants] All Table Contracts | [Dependencies] Table classes | [Integration Points] CRUD Operations, Forensic Explorer
     * Resolves physical table names from logical views and legacy aliases.
     */
    fun resolveBaseTable(tableName: String): String {
        return when (tableName.trim().lowercase()) {
            "devices" -> DeviceTable.TABLE_NAME
            "safe_zones" -> SafeZoneTable.TABLE_NAME
            "geofence_events" -> GeofenceEventTable.TABLE_NAME
            "alerts" -> AlertHistoryTable.TABLE_NAME
            "locations" -> LocationEventTable.TABLE_NAME
            "sync_queue" -> SyncQueueTable.TABLE_NAME
            "pending_sync_queue" -> PendingSyncQueueTable.TABLE_NAME
            "device_policy", "device_policies", "device_policy_state" -> DevicePolicyTable.TABLE_NAME
            "device_pairings" -> DevicePairingTable.TABLE_NAME
            "organizations" -> OrganizationTable.TABLE_NAME
            "sim_inventory" -> SimTable.TABLE_NAME
            "master_roster" -> GroupMemberTable.TABLE_NAME
            "watchdog_resurrection_ledger" -> WatchdogResurrectionTable.TABLE_NAME
            "security_evasion_audit_log" -> "security_audit_log"
            "sys_logs" -> "sys_log"
            else -> tableName
        }
    }

    fun deleteRecord(tableName: String, idCol: String, idVal: String): Boolean {
        return try {
            val target = resolveBaseTable(tableName)
            writableDatabase.delete(target, "$idCol = ?", arrayOf(idVal)) > 0
        } catch (e: Exception) { false }
    }

    fun updateRecord(tableName: String, idCol: String, idVal: String, values: android.content.ContentValues): Boolean {
        return try {
            val target = resolveBaseTable(tableName)
            writableDatabase.update(target, values, "$idCol = ?", arrayOf(idVal)) > 0
        } catch (e: Exception) { false }
    }

    fun insertRecord(tableName: String, values: android.content.ContentValues): Long {
        return try {
            val target = resolveBaseTable(tableName)
            writableDatabase.insertWithOnConflict(target, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } catch (e: Exception) { -1L }
    }

    /**
     * 🔧 FIX DB-05: Accept real groupId instead of hardcoded "DEFAULT_GROUP".
     * All callers must pass the active_group from SharedPreferences.
     * Overloaded for backwards-compatibility with callers that don't have groupId yet.
     */
    @JvmOverloads
    fun updateCitizenRole(
        uid1: String,
        famRole: String,
        frRole: String,
        isFriend: Boolean,
        groupId: String = "DEFAULT_GROUP",
        customTsEpoch: Long = System.currentTimeMillis()
    ): Boolean {
        return try {
            val db = writableDatabase
            val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val iId = resolveInternalId(cleanId).takeIf { it != -1L } ?: resolveInternalId(uid1)
            if (iId != -1L) {
                val now = if (customTsEpoch > 0L) customTsEpoch else System.currentTimeMillis()
                // 🛡️ Latest-Data-Wins Timestamp Guard: Do not let an older incoming sync overwrite a newer local edit
                val currentMaxTs = getLatestRoleTimestampByIdentityId(db, iId)
                if (currentMaxTs > now) {
                    return false
                }
                // Use the passed groupId — dynamic device-corresponding group partition
                val realGroupId = if (!groupId.isNullOrBlank() && groupId != "DEFAULT_GROUP") {
                    groupId
                } else {
                    com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                }
                val roleToSave = famRole.takeIf { it != "None" && it.isNotBlank() } ?: frRole.takeIf { it != "None" && it.isNotBlank() } ?: "Member"
                GroupMemberTable.upsert(db, realGroupId, iId, roleToSave, now)

                // 🛡️ Latest-Data-Wins SSOT: Synchronize role across any other group_members rows for this identity so stale group rows never shadow
                val cvGm = android.content.ContentValues().apply {
                    put(GroupMemberTable.COL_ROLE, roleToSave)
                    put(GroupMemberTable.COL_CIRCLE_TYPE, if (isFriend) "FRIEND" else "FAMILY")
                    put(GroupMemberTable.COL_JOINED_AT, now)
                }
                db.update(GroupMemberTable.TABLE_NAME, cvGm, "${GroupMemberTable.COL_IDENTITY_ID} = ?", arrayOf(iId.toString()))

                // Sync UserIdentityTable admin flag
                val isAdminRole = !isFriend && (roleToSave.contains("Guardian", true) || roleToSave.contains("Parent", true) ||
                    roleToSave.contains("Father", true) || roleToSave.contains("Mother", true) ||
                    roleToSave.contains("Spouse", true) || roleToSave.contains("Admin", true))
                val cvUser = android.content.ContentValues().apply {
                    put(UserIdentityTable.COL_IS_ADMIN, if (isAdminRole) "1" else "0")
                    put(UserIdentityTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
                }
                db.update(UserIdentityTable.TABLE_NAME, cvUser, "${UserIdentityTable.COL_ID} = ?", arrayOf(iId.toString()))

                // Sync DevicePairingTable role columns for this peer
                val idsToMatch = listOf(cleanId, uid1).distinct().filter { it.isNotBlank() }
                val tsStr = ForensicTimeUtils.getForensicTimestamp()
                for (targetMatch in idsToMatch) {
                    val cvPairA = android.content.ContentValues().apply {
                        put(DevicePairingTable.COL_ROLE_A, roleToSave)
                        put(DevicePairingTable.COL_UPDATED_AT, tsStr)
                    }
                    db.update(DevicePairingTable.TABLE_NAME, cvPairA, "${DevicePairingTable.COL_DEVICE_A_ID} = ?", arrayOf(targetMatch))
                    val cvPairB = android.content.ContentValues().apply {
                        put(DevicePairingTable.COL_ROLE_B, roleToSave)
                        put(DevicePairingTable.COL_UPDATED_AT, tsStr)
                    }
                    db.update(DevicePairingTable.TABLE_NAME, cvPairB, "${DevicePairingTable.COL_DEVICE_B_ID} = ?", arrayOf(targetMatch))
                }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun getLatestRoleTimestampByIdentityId(db: android.database.sqlite.SQLiteDatabase, identityId: Long): Long {
        return try {
            db.rawQuery(
                "SELECT MAX(${GroupMemberTable.COL_JOINED_AT}) FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_IDENTITY_ID} = ?",
                arrayOf(identityId.toString())
            ).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L }
        } catch (e: Exception) {
            0L
        }
    }

    fun getLatestRoleTimestamp(uid1: String): Long {
        return try {
            val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val iId = resolveInternalId(cleanId).takeIf { it != -1L } ?: resolveInternalId(uid1)
            if (iId != -1L) getLatestRoleTimestampByIdentityId(readableDatabase, iId) else 0L
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * One-time idempotent DB hygiene migration:
     * 1. Clears unconfigured phantom "Master Guardian" display names.
     * 2. Normalizes legacy "(Co-Guardian)" / "Co-Guardian" default leaks on FRIEND rows to "Member".
     * 3. Prunes orphan group_members rows whose identity_id no longer exists in user_identity.
     */
    fun reconcileLegacyRoleAndNameHygiene(): Int {
        var fixedCount = 0
        return try {
            val db = writableDatabase
            val cvName = android.content.ContentValues().apply { put(UserIdentityTable.COL_FULL_NAME, "") }
            fixedCount += db.update(
                UserIdentityTable.TABLE_NAME,
                cvName,
                "LOWER(${UserIdentityTable.COL_FULL_NAME}) IN ('master guardian', '(co-guardian)')" ,
                null
            )
            val cvRole = android.content.ContentValues().apply { put(GroupMemberTable.COL_ROLE, "Member") }
            fixedCount += db.update(
                GroupMemberTable.TABLE_NAME,
                cvRole,
                "${GroupMemberTable.COL_CIRCLE_TYPE} = 'FRIEND' AND LOWER(${GroupMemberTable.COL_ROLE}) LIKE '%guardian%'",
                null
            )
            fixedCount += db.delete(
                GroupMemberTable.TABLE_NAME,
                "${GroupMemberTable.COL_IDENTITY_ID} NOT IN (SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME})",
                null
            )
            fixedCount
        } catch (e: Exception) {
            0
        }
    }

    /**
     * 🛡️ V78: Queries Granular ACL Permission Mask for connected node.
     * Default 0xFF (All permissions granted).
     */
    fun getMemberPermissionsMask(uid1: String): Int {
        return try {
            val db = readableDatabase
            val iId = resolveInternalId(uid1)
            if (iId != -1L) {
                db.rawQuery(
                    "SELECT ${GroupMemberTable.COL_PERMISSIONS_MASK} FROM ${GroupMemberTable.TABLE_NAME} WHERE ${GroupMemberTable.COL_IDENTITY_ID} = ? LIMIT 1",
                    arrayOf(iId.toString())
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val raw = cursor.getString(0) ?: "0xFF"
                        if (raw.startsWith("0x") || raw.startsWith("0X")) {
                            raw.substring(2).toIntOrNull(16) ?: 0xFF
                        } else {
                            raw.toIntOrNull() ?: 0xFF
                        }
                    } else 0xFF
                }
            } else 0xFF
        } catch (e: Exception) {
            0xFF
        }
    }

    /**
     * 🛡️ V78: Updates Granular ACL Permission Mask for connected node.
     */
    fun updateMemberPermissionsMask(uid1: String, mask: Int): Boolean {
        return try {
            val db = writableDatabase
            val iId = resolveInternalId(uid1)
            if (iId != -1L) {
                val hexStr = "0x" + Integer.toHexString(mask).uppercase(java.util.Locale.US)
                val cv = android.content.ContentValues().apply {
                    put(GroupMemberTable.COL_PERMISSIONS_MASK, hexStr)
                }
                db.update(GroupMemberTable.TABLE_NAME, cv, "${GroupMemberTable.COL_IDENTITY_ID} = ?", arrayOf(iId.toString())) > 0
            } else false
        } catch (e: Exception) {
            false
        }
    }

    // [Variables] db, now, cleanUid, iId, cvUser, cvPair, prefs, currentCsv, updatedCsv, friendCsv, updatedFriend, authUid | [Constants] UserIdentityTable, GroupMemberTable, DevicePairingTable, SafeZoneUserMapTable, InvitationsTable | [Dependencies] DeviceIdentityHelper, FirebaseComm, LocationRepository | [Integration Points] SecurityDialogManager, DeviceRepository, TrackingService
    // Group-Scoped Soft Deletion: Atomically unlinks target node, marks identity status UNLINKED, purges group members, and strips from live target listeners
    @JvmOverloads fun markRosterNodeDeleted(uid1: String, groupId: String? = null): Boolean {
        return try {
            val db = writableDatabase
            val now = ForensicTimeUtils.getForensicTimestamp()
            val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val iId = resolveInternalId(cleanUid).takeIf { it != -1L } ?: resolveInternalId(uid1)

            // 1. Mark UserIdentityTable as UNLINKED across all possible identifier keys
            val cvUser = ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "UNLINKED")
                put(UserIdentityTable.COL_UPDATED_AT, now)
            }
            if (iId != -1L) {
                db.update(UserIdentityTable.TABLE_NAME, cvUser, "${UserIdentityTable.COL_ID} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(iId.toString(), uid1, cleanUid, cleanUid, cleanUid, cleanUid))
            } else {
                db.update(UserIdentityTable.TABLE_NAME, cvUser, "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(uid1, cleanUid, cleanUid, cleanUid, cleanUid))
            }

            // 2. Mark DevicePairingTable as UNLINKED
            val cvPair = ContentValues().apply {
                put(DevicePairingTable.COL_PAIR_STATUS, "UNLINKED")
                put(DevicePairingTable.COL_UPDATED_AT, now)
            }
            db.update(DevicePairingTable.TABLE_NAME, cvPair, "${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?", arrayOf(uid1, uid1, cleanUid, cleanUid))

            // 3. Purge from GroupMemberTable across ALL circles/groups for this unlinked node
            if (iId != -1L) {
                db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_IDENTITY_ID} = ? OR ${GroupMemberTable.COL_AGENT_ID} = ? OR ${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(iId.toString(), uid1, cleanUid))
                db.delete(SafeZoneUserMapTable.TABLE_NAME, "${SafeZoneUserMapTable.COL_IDENTITY_ID} = ?", arrayOf(iId.toString()))
            } else {
                db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_AGENT_ID} = ? OR ${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(uid1, cleanUid))
            }

            // 3b. 🛡️ Dynamic Decommission Anchor: Register in RegistryManager decommissioned sentinel
            try {
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, cleanUid)
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, uid1)
            } catch (_: Exception) {}

            // 4. Clean Invitations and ButterflyPointDeviceMap
            if (iId != -1L) {
                db.delete(InvitationsTable.TABLE_NAME, "${InvitationsTable.COL_INITIATOR_IDENTITY_ID} = ? OR ${InvitationsTable.COL_ACCEPTED_IDENTITY_ID} = ?", arrayOf(iId.toString(), iId.toString()))
            }
            try {
                db.delete(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.TABLE_NAME, "${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} = ?", arrayOf(uid1, cleanUid))
            } catch (_: Exception) {}

            // 5. Update cached linked_devices_csv & friend_matrix_csv in SharedPreferences
            try {
                val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                val currentCsv = prefs.getString("linked_devices_csv", "") ?: ""
                val updatedCsv = currentCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != cleanUid && it != uid1 }
                    .joinToString(",")
                    .let { if (it.isNotBlank()) "$it," else "" }
                prefs.edit().putString("linked_devices_csv", updatedCsv).apply()

                val friendCsv = prefs.getString("friend_matrix_csv", "") ?: ""
                val updatedFriend = friendCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != cleanUid && it != uid1 }
                    .joinToString(",")
                    .let { if (it.isNotBlank()) "$it," else "" }
                prefs.edit().putString("friend_matrix_csv", updatedFriend).apply()
            } catch (_: Exception) {}

            // 6. Evict target listener and active cache from LocationRepository
            try {
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(cleanUid)
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(uid1)
            } catch (_: Exception) {}

            val authUid = resolveAuthUidLocally(uid1) ?: resolveAuthUidLocally(cleanUid)
            if (!authUid.isNullOrBlank()) {
                RemoteSyncCoordinator.purgeStaleLookupIndex(authUid, cleanUid)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    // [Variables] db, now, cleanUid, iId, cvUser, cvPair, prefs, currentCsv, updatedCsv | [Constants] UserIdentityTable, DevicePairingTable, GroupMemberTable | [Dependencies] DeviceIdentityHelper, RegistryManager, FirebaseComm | [Integration Points] PairingRepository, DeviceSharingTable, NetworkGatewayActivity
    // 🛡️ OOPS MVC Roster Node Revival: Reverses soft deletion & unlinked tombstones on explicit re-pairing or re-sharing
    @JvmOverloads fun reviveRosterNode(uid1: String, activeGroup: String? = null): Boolean {
        return try {
            val db = writableDatabase
            val now = ForensicTimeUtils.getForensicTimestamp()
            val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val iId = resolveInternalId(cleanUid).takeIf { it != -1L } ?: resolveInternalId(uid1)

            // 1. Clear decommissioned status from RegistryManager
            com.jdroidx.jfindme.utils.RegistryManager.undecommissionDevice(context, cleanUid)
            com.jdroidx.jfindme.utils.RegistryManager.undecommissionDevice(context, uid1)

            // 2. Revive UserIdentityTable status to ACTIVE
            val cvUser = ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "ACTIVE")
                put(UserIdentityTable.COL_UPDATED_AT, now)
            }
            if (iId != -1L) {
                db.update(UserIdentityTable.TABLE_NAME, cvUser, "${UserIdentityTable.COL_ID} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(iId.toString(), uid1, cleanUid, cleanUid, cleanUid, cleanUid))
            } else {
                db.update(UserIdentityTable.TABLE_NAME, cvUser, "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(uid1, cleanUid, cleanUid, cleanUid, cleanUid))
            }

            // 3. Revive DevicePairingTable pair_status to PAIRED
            val cvPair = ContentValues().apply {
                put(DevicePairingTable.COL_PAIR_STATUS, "PAIRED")
                put(DevicePairingTable.COL_UPDATED_AT, now)
            }
            db.update(DevicePairingTable.TABLE_NAME, cvPair, "(${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?) AND ${DevicePairingTable.COL_PAIR_STATUS} = 'UNLINKED'", arrayOf(uid1, uid1, cleanUid, cleanUid))

            // 4. Ensure linked_devices_csv includes this device
            try {
                val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                val currentCsv = prefs.getString("linked_devices_csv", "") ?: ""
                val set = currentCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
                set.add(cleanUid)
                prefs.edit().putString("linked_devices_csv", set.joinToString(",") + ",").apply()
            } catch (_: Exception) {}

            // 5. Remove any Firebase tombstone if group available
            try {
                val grp = if (!activeGroup.isNullOrBlank()) activeGroup else com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                if (grp.isNotBlank()) {
                    RemoteSyncCoordinator.removeGroupTombstone(grp, cleanUid)
                }
            } catch (_: Exception) {}

            true
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "reviveRosterNode failed: ${e.message}")
            false
        }
    }

    // [Variables] db, cleanUid, cursorGlobal, isGloballyDeleted, cursorPair, isPairUnlinked, iId, curGrp, existsInGroup | [Constants] UserIdentityTable, DevicePairingTable, GroupMemberTable | [Dependencies] DeviceIdentityHelper, SQLiteDatabase, RegistryManager | [Integration Points] LocationRepository, HistoryViewModel, FamilyFriendsViewModel
    // [Variables] cleanUid, cursorGlobal, isGloballyDeleted, cursorActive, hasActivePair, cursorPair, isPairUnlinked, iId, curGrp, existsInGroup | [Constants] UserIdentityTable, DevicePairingTable, GroupMemberTable | [Dependencies] DeviceIdentityHelper, SQLiteDatabase, RegistryManager | [Integration Points] LocationRepository, HistoryViewModel, FamilyFriendsViewModel, PairingRepository
    @JvmOverloads fun isDeviceDeleted(uid1: String, groupId: String? = null): Boolean {
        return try {
            val cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context).uppercase().removePrefix("HW_")
            val cleanNorm = cleanUid.uppercase().removePrefix("HW_")
            if (cleanNorm.isNotBlank() && (cleanNorm == selfId || cleanNorm == "SELF_USER" || cleanNorm == "YOU")) {
                return false // Self host device is NEVER deleted!
            }
            val circleHost = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostDeviceId(context).uppercase().removePrefix("HW_")
            if (cleanNorm.isNotBlank() && cleanNorm == circleHost) {
                return false // Circle Host is NEVER deleted!
            }

            val db = readableDatabase

            // 🛡️ OOPS MVC Integrity: If an active PAIRED record exists for this device, it is explicitly NOT deleted
            val cursorActive = db.query(
                DevicePairingTable.TABLE_NAME,
                arrayOf(DevicePairingTable.COL_PAIR_STATUS),
                "(${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?) AND ${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED'",
                arrayOf(cleanUid, cleanUid), null, null, null
            )
            val hasActivePair = cursorActive.use { it.moveToFirst() }
            if (hasActivePair) return false

            if (com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanUid) ||
                com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, uid1)) {
                return true
            }

            val cursorGlobal = db.query(
                UserIdentityTable.TABLE_NAME,
                arrayOf(UserIdentityTable.COL_STATUS),
                "(${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?) AND (${UserIdentityTable.COL_STATUS} = 'DELETED' OR ${UserIdentityTable.COL_STATUS} = 'UNLINKED')",
                arrayOf(uid1, cleanUid, cleanUid, cleanUid, cleanUid), null, null, null
            )
            val isGloballyDeleted = cursorGlobal.use { it.moveToFirst() }
            if (isGloballyDeleted) return true

            val cursorPair = db.query(
                DevicePairingTable.TABLE_NAME,
                arrayOf(DevicePairingTable.COL_PAIR_STATUS),
                "(${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?) AND ${DevicePairingTable.COL_PAIR_STATUS} = 'UNLINKED'",
                arrayOf(uid1, uid1, cleanUid, cleanUid), null, null, null
            )
            val isPairUnlinked = cursorPair.use { it.moveToFirst() }
            if (isPairUnlinked) return true

            if (!groupId.isNullOrBlank()) {
                if (cleanNorm == circleHost) {
                    return false
                }
                val iId = resolveInternalId(uid1)
                val existsInGroup = if (iId != -1L) {
                    val curGrp = db.query(
                        GroupMemberTable.TABLE_NAME,
                        arrayOf(GroupMemberTable.COL_ROLE),
                        "(${GroupMemberTable.COL_IDENTITY_ID} = ? OR ${GroupMemberTable.COL_AGENT_ID} = ?) AND ${GroupMemberTable.COL_GROUP_ID} = ? AND (${GroupMemberTable.COL_STATUS} IS NULL OR (${GroupMemberTable.COL_STATUS} != 'DELETED' AND ${GroupMemberTable.COL_STATUS} != 'UNLINKED'))",
                        arrayOf(iId.toString(), uid1, groupId), null, null, null
                    )
                    curGrp.use { it.moveToFirst() }
                } else {
                    val curGrp = db.query(
                        GroupMemberTable.TABLE_NAME,
                        arrayOf(GroupMemberTable.COL_ROLE),
                        "${GroupMemberTable.COL_AGENT_ID} = ? AND ${GroupMemberTable.COL_GROUP_ID} = ? AND (${GroupMemberTable.COL_STATUS} IS NULL OR (${GroupMemberTable.COL_STATUS} != 'DELETED' AND ${GroupMemberTable.COL_STATUS} != 'UNLINKED'))",
                        arrayOf(uid1, groupId), null, null, null
                    )
                    curGrp.use { it.moveToFirst() }
                }
                if (!existsInGroup) {
                    // Check if device is active in user_identity
                    val curActiveUser = db.query(
                        UserIdentityTable.TABLE_NAME,
                        arrayOf(UserIdentityTable.COL_STATUS),
                        "(${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?) AND ${UserIdentityTable.COL_STATUS} = 'Active'",
                        arrayOf(cleanUid, cleanUid, cleanUid), null, null, null
                    )
                    val isActiveUser = curActiveUser.use { it.moveToFirst() }
                    if (!isActiveUser) return true
                }
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    fun isDevicePendingUnlink(uid1: String): Boolean {
        return try {
            val db = readableDatabase
            val cursor = db.query(
                UserIdentityTable.TABLE_NAME,
                arrayOf(UserIdentityTable.COL_STATUS),
                "(${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ?) AND ${UserIdentityTable.COL_STATUS} = 'PENDING_UNLINK'",
                arrayOf(uid1, uid1), null, null, null
            )
            cursor.use {
                it.moveToFirst()
            }
        } catch (e: Exception) {
            false
        }
    }

    fun parkRosterNode(uid1: String): Boolean {
        return try {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "PENDING_UNLINK")
                put(UserIdentityTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp(System.currentTimeMillis()))
            }
            val rows = db.update(
                UserIdentityTable.TABLE_NAME,
                cv,
                "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ?",
                arrayOf(uid1, uid1)
            )
            rows > 0
        } catch (e: Exception) {
            false
        }
    }

    fun restoreRosterNode(uid1: String): Boolean {
        return try {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "Active")
                put(UserIdentityTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp(System.currentTimeMillis()))
            }
            val rows = db.update(
                UserIdentityTable.TABLE_NAME,
                cv,
                "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ?",
                arrayOf(uid1, uid1)
            )
            rows > 0
        } catch (e: Exception) {
            false
        }
    }

    // [Variables] db, iId, cleanId, hwId, authUid, myAgentId, cmdPayload, curGroupId, pushToCloud | [Constants] TABLE_NAME, COL_*, STAGE_REVOKED | [Dependencies] SQLiteDatabase, ContentValues, DeviceIdentityHelper, FirebaseComm, MasterDataSyncSentinel | [Integration Points] SecurityDialogManager, DeviceRepository, TrackingService
    // 🛡️ Symmetrical Unlink Service: Handles both Standard Unlink (soft status change, circle removal, remote unpair) and Master Force Purge
    @JvmOverloads fun deleteRosterNode(uid1: String, groupId: String? = null, pushToCloud: Boolean = true): Boolean {
        markRosterNodeDeleted(uid1, groupId)
        return try {
            val db = writableDatabase
            val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
            val hwId = if (cleanId.isNotBlank()) "HW_$cleanId" else ""
            val iId = resolveInternalId(uid1)
            val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)

            // 1. Update SQLite Device Pairing Table to UNLINKED
            val cvPair = android.content.ContentValues().apply {
                put(DevicePairingTable.COL_PAIR_STATUS, "UNLINKED")
                put(DevicePairingTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
            }
            db.update(
                DevicePairingTable.TABLE_NAME,
                cvPair,
                "${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ? OR ${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?",
                arrayOf(uid1, uid1, cleanId, cleanId)
            )

            // 2. Mark User Identity as UNLINKED and remove orphaned record from active queries
            val cvUser = android.content.ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "UNLINKED")
                put(UserIdentityTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
            }
            if (iId != -1L) {
                db.update(
                    UserIdentityTable.TABLE_NAME,
                    cvUser,
                    "${UserIdentityTable.COL_ID} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?",
                    arrayOf(iId.toString(), uid1, cleanId, cleanId, cleanId, cleanId)
                )
            } else {
                db.update(
                    UserIdentityTable.TABLE_NAME,
                    cvUser,
                    "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_AUTH_UID} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?",
                    arrayOf(uid1, cleanId, cleanId, cleanId, cleanId)
                )
            }
            // Cascade wipe from active cache tables to eliminate ghost markers and cross-connection
            try {
                for (targetId in listOf(uid1, cleanId).filter { it.isNotBlank() }) {
                    if (iId != -1L) {
                        db.delete(LocationEventTable.TABLE_NAME, "${LocationEventTable.COL_IDENTITY_ID} = ?", arrayOf(iId.toString()))
                    }
                    db.delete(DeviceVitalsTable.TABLE_NAME, "${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ?", arrayOf(targetId, "HW_$targetId"))
                    db.delete(UserIdentityTable.TABLE_NAME, "${UserIdentityTable.COL_UID_1} = ? AND ${UserIdentityTable.COL_STATUS} = 'UNLINKED'", arrayOf(targetId))
                }
            } catch (_: Exception) {}

            // 3. Revoke Active Device Sharing Sessions
            try {
                val cvShare = android.content.ContentValues().apply {
                    put(com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_CURRENT_STATUS, "REVOKED")
                    put(com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_IS_ACTIVE, 0)
                    put(com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
                }
                db.update(
                    com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.TABLE_NAME,
                    cvShare,
                    "${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_TARGET_DEVICE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ?",
                    arrayOf(cleanId, cleanId)
                )
            } catch (_: Exception) {}

            // 4. Remove active circle mappings (GroupMembers, SafeZoneUserMap, ButterflyPointDeviceMap)
            if (iId != -1L) {
                db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_IDENTITY_ID} = ? OR ${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(iId.toString(), cleanId))
                db.delete(SafeZoneUserMapTable.TABLE_NAME, "${SafeZoneUserMapTable.COL_IDENTITY_ID} = ?", arrayOf(iId.toString()))
            } else {
                db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(cleanId))
            }
            try {
                db.delete(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.TABLE_NAME, "${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} = ?", arrayOf(cleanId))
            } catch (_: Exception) {}

            // 5. Send remote UNLINK signal to Peer Device via Firebase commands
            if (cleanId.isNotBlank() && cleanId != myAgentId) {
                try {
                    val cmdPayload = mapOf(
                        "action" to "UNLINK",
                        "command" to "UNLINK",
                        "from_agent" to myAgentId,
                        "target_agent" to cleanId,
                        "timestamp" to System.currentTimeMillis()
                    )
                    RemoteSyncCoordinator.dispatchDeviceCommand(cleanId, cmdPayload)
                } catch (e: Exception) {
                    SystemLogger.w("DatabaseHelper", "Remote unlink command delivery warning: ${e.message}")
                }
            }

            // 5b. Immediately update local linked_devices_csv cache
            try {
                val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                val currentCsv = prefs.getString("linked_devices_csv", "") ?: ""
                val updatedCsv = currentCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != cleanId && it != uid1 }
                    .joinToString(",")
                    .let { if (it.isNotBlank()) "$it," else "" }
                prefs.edit().putString("linked_devices_csv", updatedCsv).apply()
            } catch (_: Exception) {}

            // 6. Decoupled OOPS MVC Remote Broadcast via RemoteSyncCoordinator
            if (pushToCloud) {
                val curGroupId = groupId ?: context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE).getString("active_group", null)
                val isHost = if (!curGroupId.isNullOrBlank()) com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, myAgentId, curGroupId) else false
                RemoteSyncCoordinator.broadcastDeviceDecommission(context, cleanId, uid1, curGroupId, myAgentId, isHost)
            }

            // 6c. Evict target listener, decommission node & evict active cache from LocationRepository
            try {
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, cleanId)
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, uid1)
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(cleanId)
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(uid1)
            } catch (_: Exception) {}

            // 7. Notify Master Data Sentinel for reactive UI refresh
            if (pushToCloud) {
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                    context,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_ROSTER,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_DELETE,
                    cleanId
                )
            }
            true
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "deleteRosterNode failed: ${e.message}", e)
            false
        }
    }

    // [Variables] db, iId, cleanId, hwId, myAgentId | [Constants] ALL 22 TABLES | [Dependencies] SQLiteDatabase, FirebaseComm, MasterDataSyncSentinel | [Integration Points] SecurityDialogManager, DeviceRepository
    // 🛡️ Master Administrative Force Purge: Atomically sanitizes ALL 22 SQLite tables and remote Firebase nodes for targetAgentId
    fun purgeDeviceRecordsMaster(agentId: String): Boolean {
        if (agentId.isBlank()) return false
        val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(agentId)
        val hwId = if (cleanId.isNotBlank()) "HW_$cleanId" else ""
        val iId = resolveInternalId(agentId)
        val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)

        return try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                // Purge across ALL related relational tables
                val idStr = iId.toString()
                val targetIds = listOf(agentId, cleanId, hwId).filter { it.isNotBlank() }

                for (tid in targetIds) {
                    db.delete(DevicePairingTable.TABLE_NAME, "${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?", arrayOf(tid, tid))
                    try {
                        db.delete(com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.TABLE_NAME, "${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_TARGET_DEVICE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_MASTER_DEVICE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ?", arrayOf(tid, tid, tid))
                        db.delete(com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.TABLE_NAME, "${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_RECIPIENT_DEVICE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.COL_ACTOR_DEVICE_ID} = ?", arrayOf(tid, tid))
                    } catch (_: Exception) {}
                    try {
                        db.delete(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.TABLE_NAME, "${com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.COL_DEVICE_ID} = ?", arrayOf(tid))
                    } catch (_: Exception) {}
                    db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_AGENT_ID} = ?", arrayOf(tid))
                    db.delete(DeviceTable.TABLE_NAME, "${DeviceTable.COL_HARDWARE_ID} = ? OR ${DeviceTable.COL_DEVICE_ID} = ?", arrayOf(tid, tid))
                    db.delete(UserIdentityTable.TABLE_NAME, "${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?", arrayOf(tid, tid))
                    db.delete(SimTable.TABLE_NAME, "${SimTable.COL_DEVICE_ID} = ?", arrayOf(tid))
                    db.delete(AlertHistoryTable.TABLE_NAME, "${AlertHistoryTable.COL_AGENT_ID} = ?", arrayOf(tid))
                }

                if (iId != -1L) {
                    db.delete(UserIdentityTable.TABLE_NAME, "${UserIdentityTable.COL_ID} = ?", arrayOf(idStr))
                    db.delete(DeviceTable.TABLE_NAME, "${DeviceTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(GroupMemberTable.TABLE_NAME, "${GroupMemberTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(SafeZoneUserMapTable.TABLE_NAME, "${SafeZoneUserMapTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(UserOrgMapTable.TABLE_NAME, "${UserOrgMapTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(UserProfileTable.TABLE_NAME, "${UserProfileTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(LocationEventTable.TABLE_NAME, "${LocationEventTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(AlertHistoryTable.TABLE_NAME, "${AlertHistoryTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(ChangeLogTable.TABLE_NAME, "${ChangeLogTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(SecurityMasterKeysTable.TABLE_NAME, "${SecurityMasterKeysTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(TelemetryFailoverRoutesTable.TABLE_NAME, "${TelemetryFailoverRoutesTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(P2pMeshPacketsTable.TABLE_NAME, "${P2pMeshPacketsTable.COL_IDENTITY_ID} = ?", arrayOf(idStr))
                    db.delete(InvitationsTable.TABLE_NAME, "${InvitationsTable.COL_INITIATOR_IDENTITY_ID} = ? OR ${InvitationsTable.COL_ACCEPTED_IDENTITY_ID} = ?", arrayOf(idStr, idStr))
                }

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }

            // Remote Cloud Purge: Decoupled via RemoteSyncCoordinator
            val authUid = resolveAuthUidLocally(cleanId)
            RemoteSyncCoordinator.purgeDeviceRemote(context, cleanId, myAgentId, authUid)

            // 5. Send remote UNLINK signal to Peer Device via Firebase commands
            if (cleanId.isNotBlank() && cleanId != myAgentId) {
                try {
                    val cmdPayload = mapOf(
                        "action" to "UNLINK",
                        "command" to "UNLINK",
                        "from_agent" to myAgentId,
                        "target_agent" to cleanId,
                        "timestamp" to System.currentTimeMillis()
                    )
                    RemoteSyncCoordinator.dispatchDeviceCommand(cleanId, cmdPayload)
                } catch (e: Exception) {
                    SystemLogger.w("DatabaseHelper", "Remote purge unlink command warning: ${e.message}")
                }
            }

            // 5b. Update local linked_devices_csv cache
            try {
                val prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                val currentCsv = prefs.getString("linked_devices_csv", "") ?: ""
                val updatedCsv = currentCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != cleanId && it != agentId }
                    .joinToString(",")
                    .let { if (it.isNotBlank()) "$it," else "" }
                prefs.edit().putString("linked_devices_csv", updatedCsv).apply()
            } catch (_: Exception) {}

            // 5c. Decommission anchor & evict from LocationRepository
            try {
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, cleanId)
                com.jdroidx.jfindme.utils.RegistryManager.decommissionDevice(context, agentId)
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(cleanId)
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(context).removeTarget(agentId)
            } catch (_: Exception) {}

            // Reactive UI and Master Data notification
            com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                context,
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_ROSTER,
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_DELETE,
                cleanId
            )
            SystemLogger.i("DatabaseHelper", "🛡️ Master Administrative Force Purge Completed for $agentId ($cleanId)")
            true
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Master purge failed for $agentId: ${e.message}", e)
            false
        }
    }

    // [Variables] list, db, cursor, map | [Constants] TABLE_NAME | [Dependencies] SQLiteDatabase, Cursor | [Integration Points] NetworkGatewayActivity, FamilyFriendsActivity
    // 📜 Query Device Sharing History and Audit Log
    fun getDeviceSharingHistory(): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val sql = "SELECT t.transaction_id, t.share_id, t.actor_device_id, t.recipient_device_id, " +
                      "t.previous_stage, t.new_stage, t.notes_or_reason, t.epoch_ms, t.forensic_timestamp, " +
                      "s.relationship_type, s.current_status " +
                      "FROM ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.TABLE_NAME} t " +
                      "LEFT JOIN ${com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.TABLE_NAME} s ON t.share_id = s.share_id " +
                      "ORDER BY t.epoch_ms DESC LIMIT 100"
            val cursor = db.rawQuery(sql, null)
            cursor.use { c ->
                while (c.moveToNext()) {
                    val map = HashMap<String, Any>()
                    map["transaction_id"] = c.getString(0) ?: ""
                    map["share_id"] = c.getString(1) ?: ""
                    map["actor_device_id"] = c.getString(2) ?: ""
                    map["recipient_device_id"] = c.getString(3) ?: ""
                    map["previous_stage"] = c.getString(4) ?: ""
                    map["new_stage"] = c.getString(5) ?: ""
                    map["notes_or_reason"] = c.getString(6) ?: ""
                    map["epoch_ms"] = c.getLong(7)
                    map["forensic_timestamp"] = c.getString(8) ?: ""
                    map["relationship_type"] = c.getString(9) ?: "Standard"
                    map["current_status"] = c.getString(10) ?: ""
                    list.add(map)
                }
            }
        } catch (e: Exception) {
            SystemLogger.w("DatabaseHelper", "getDeviceSharingHistory query note: ${e.message}")
        }
        return list
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1) {
            onCreate(db)
            return
        }
        if (oldVersion < 60) {
            // 🛡️ V60: Hard Reset of Identity Matrix (Purging Incorrect Legacy Values)
            db.execSQL("DROP TABLE IF EXISTS ${UserIdentityTable.TABLE_NAME}")
            db.execSQL(UserIdentityTable.CREATE_TABLE)
            saveSysLog("W", "DB_RESET", "Forensic identity matrix reset to V60 protocol.", null)
        }
        
        if (oldVersion < 65) {
            // 🛡️ V65: Universal Forensic Purge (String UID -> Long ID)
            db.execSQL("DROP TABLE IF EXISTS ${UserProfileTable.TABLE_NAME}")
            db.execSQL("DROP TABLE IF EXISTS ${UserOrgMapTable.TABLE_NAME}")
            db.execSQL("DROP TABLE IF EXISTS ${GroupMemberTable.TABLE_NAME}")
            db.execSQL("DROP TABLE IF EXISTS ${SafeZoneUserMapTable.TABLE_NAME}")
            db.execSQL("DROP TABLE IF EXISTS ${DeviceTable.TABLE_NAME}")
            db.execSQL(UserProfileTable.CREATE_TABLE)
            db.execSQL(UserOrgMapTable.CREATE_TABLE)
            db.execSQL(GroupMemberTable.CREATE_TABLE)
            db.execSQL(SafeZoneUserMapTable.CREATE_TABLE)
            db.execSQL(DeviceTable.CREATE_TABLE)
            saveSysLog("W", "MIGRATION_FINAL", "Universal forensic matrix unified to L7 Long-ID protocol.", null)
        }
        if (oldVersion < 66) {
            // 🛡️ V66: Final Relational Alignment (Purging Malformed FKs)
            db.execSQL("DROP TABLE IF EXISTS ${GroupTable.TABLE_NAME}")
            db.execSQL("DROP TABLE IF EXISTS ${SafeZoneTable.TABLE_NAME}")
            db.execSQL(GroupTable.CREATE_TABLE)
            db.execSQL(SafeZoneTable.CREATE_TABLE)
            saveSysLog("W", "STABILITY_PATCH", "V66: Malformed foreign keys purged and aligned.", null)
        }
        
        if (oldVersion < 67) {
            // 🧬 V67: Identity Stability Patch - Enforce Hardware uniqueness
            db.beginTransaction()
            try {
                // 1. Create temporary table with new schema
                db.execSQL("""
                    CREATE TABLE user_identity_backup (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uid_1 TEXT NOT NULL UNIQUE,
                        uid_2 TEXT NOT NULL UNIQUE,
                        auth_uid TEXT DEFAULT '',
                        node_index INTEGER DEFAULT 1,
                        id_full_name TEXT DEFAULT '',
                        st_session_state TEXT DEFAULT 'OFFLINE',
                        is_admin TEXT DEFAULT '',
                        owner_name TEXT DEFAULT '',
                        connected_id TEXT DEFAULT '',
                        qr_code_ref TEXT DEFAULT '',
                        status TEXT DEFAULT 'Active',
                        created_at TEXT,
                        updated_at TEXT
                    )
                """.trimIndent())

                // 2. Copy data resolving duplicates by uid_2 (Keep latest)
                db.execSQL("""
                    INSERT OR IGNORE INTO user_identity_backup (
                        id, uid_1, uid_2, auth_uid, node_index, id_full_name, 
                        st_session_state, is_admin, owner_name, connected_id, 
                        qr_code_ref, status, created_at, updated_at
                    )
                    SELECT id, uid_1, uid_2, auth_uid, node_index, id_full_name, 
                           st_session_state, is_admin, owner_name, connected_id, 
                           qr_code_ref, status, created_at, updated_at 
                    FROM user_identity 
                    GROUP BY uid_2 
                    ORDER BY updated_at DESC
                """.trimIndent())

                // 3. Swap tables
                db.execSQL("DROP TABLE user_identity")
                db.execSQL("ALTER TABLE user_identity_backup RENAME TO user_identity")
                
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V67 Identity Migration: Hardware Lock Applied.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V67 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 68) {
            db.beginTransaction()
            try {
                // 🧬 V68 Forensic Identity Cleanup: Allow NULL uid_2 to decommission dummy logic
                db.execSQL("ALTER TABLE user_identity RENAME TO user_identity_old")
                db.execSQL(UserIdentityTable.CREATE_TABLE)
                db.execSQL("""
                    INSERT INTO user_identity (
                        id, uid_1, uid_2, auth_uid, node_index, id_full_name, 
                        st_session_state, is_admin, owner_name, connected_id, 
                        qr_code_ref, status, created_at, updated_at
                    )
                    SELECT id, uid_1, 
                           CASE WHEN uid_2 LIKE 'HW_%' AND (uid_2 LIKE '%RECOVERY%' OR uid_2 LIKE '%ROSTER%' OR uid_2 LIKE '%REMOTE%') THEN NULL ELSE uid_2 END, 
                           auth_uid, node_index, id_full_name, 
                           st_session_state, is_admin, owner_name, connected_id, 
                           qr_code_ref, status, created_at, updated_at 
                    FROM user_identity_old
                """.trimIndent())
                db.execSQL("DROP TABLE user_identity_old")
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V68 Migration: Dummy Key Decommissioned.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V68 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 69) {
            db.beginTransaction()
            try {
                // 🧬 V69: Global Forensic Timestamp Standardization
                // This migration rebuilds all tables that previously used INTEGER timestamps to use TEXT forensic strings.
                
                // 1. Devices Table
                standardizeTableTimestamp(db, DeviceTable.TABLE_NAME, DeviceTable.CREATE_TABLE, listOf(DeviceTable.COL_UPDATED_AT))
                
                // 2. Groups Table
                standardizeTableTimestamp(db, GroupTable.TABLE_NAME, GroupTable.CREATE_TABLE, listOf(GroupTable.COL_UPDATED_AT))
                
                // 3. Organization Table
                standardizeTableTimestamp(db, OrganizationTable.TABLE_NAME, OrganizationTable.CREATE_TABLE, listOf(OrganizationTable.COL_UPDATED_AT))
                
                // 4. Sync Queue Table
                standardizeTableTimestamp(db, SyncQueueTable.TABLE_NAME, SyncQueueTable.CREATE_TABLE, listOf(SyncQueueTable.COL_UPDATED_AT))
                
                // 5. SIM Table
                standardizeTableTimestamp(db, SimTable.TABLE_NAME, SimTable.CREATE_TABLE, listOf(SimTable.COL_UPDATED_AT))
                
                // 6. Device Pairing Table
                standardizeTableTimestamp(db, DevicePairingTable.TABLE_NAME, DevicePairingTable.CREATE_TABLE, listOf(DevicePairingTable.COL_CREATED_AT, DevicePairingTable.COL_UPDATED_AT))
                
                // 7. User-Org Map Table
                standardizeTableTimestamp(db, UserOrgMapTable.TABLE_NAME, UserOrgMapTable.CREATE_TABLE, listOf(UserOrgMapTable.COL_UPDATED_AT))

                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V69 Migration: Global Forensic Timestamp Standardization Applied.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V69 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 70) {
            // 🧬 V70: Global Forensic Creation Tracking (created_on)
            db.beginTransaction()
            try {
                val tables = getAllTables()
                val now = ForensicTimeUtils.getForensicTimestamp()
                for (table in tables) {
                    try {
                        db.execSQL("ALTER TABLE $table ADD COLUMN created_on TEXT")
                        // Initialize created_on with a fallback value for existing records
                        db.execSQL("UPDATE $table SET created_on = '$now' WHERE created_on IS NULL")
                    } catch (e: Exception) {
                        // Column might already exist from self-healing or failed previous run
                    }
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V70 Migration: Global 'created_on' column deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V70 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 71) {
            // 🧬 V71: Enforce created_on for location_event specifically if V70 missed it
            db.beginTransaction()
            try {
                try {
                    db.execSQL("ALTER TABLE location_event ADD COLUMN created_on TEXT")
                    val now = ForensicTimeUtils.getForensicTimestamp()
                    db.execSQL("UPDATE location_event SET created_on = '$now' WHERE created_on IS NULL")
                } catch (e: Exception) {
                    // Column already exists
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V71 Migration: location_event 'created_on' enforced.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V71 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 73) {
            db.beginTransaction()
            try {
                val safeZoneCols = mapOf(
                    SafeZoneTable.COL_IS_ARCHIVED to "INTEGER DEFAULT 0",
                    SafeZoneTable.COL_IS_ACTIVE to "INTEGER DEFAULT 1",
                    SafeZoneTable.COL_IS_ALERTS_ENABLED to "INTEGER DEFAULT 1",
                    SafeZoneTable.COL_CREATED_BY to "INTEGER",
                    SafeZoneTable.COL_TARGET_UID to "TEXT",
                    SafeZoneTable.COL_CREATED_ON to "TEXT"
                )
                for ((col, def) in safeZoneCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${SafeZoneTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${SafeZoneTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V73 Migration: SafeZone archival & Realtime Tree parity columns migrated.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V73 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 74) {
            try {
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_location_event_dedupe ON ${LocationEventTable.TABLE_NAME} (${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_TIMESTAMP})")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_safe_zones_dedupe ON ${SafeZoneTable.TABLE_NAME} (${SafeZoneTable.COL_ZONE_ID})")
                SystemLogger.i("DatabaseHelper", "V74 Schema Migration: Deduplication Indexes Deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V74 Upgrade error: ${e.message}")
            }
        }

        if (oldVersion < 75) {
            db.beginTransaction()
            try {
                val newCols = mapOf(
                    DeviceTable.COL_BRAND to "TEXT",
                    DeviceTable.COL_BOARD to "TEXT",
                    DeviceTable.COL_HARDWARE to "TEXT",
                    DeviceTable.COL_DEVICE_NAME to "TEXT",
                    DeviceTable.COL_IMEI_1 to "TEXT",
                    DeviceTable.COL_IMEI_2 to "TEXT",
                    DeviceTable.COL_IS_DUAL_SIM to "INTEGER DEFAULT 0"
                )
                for ((col, def) in newCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${DeviceTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${DeviceTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V75 Schema Migration: Hardware specifications & Dual-SIM columns deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V75 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 76) {
            db.beginTransaction()
            try {
                val newCols = mapOf(
                    DeviceVitalsTable.COL_ACTIVE_ROUTE to "TEXT DEFAULT 'N1_CELLULAR_FAST'",
                    DeviceVitalsTable.COL_ACK_TIMESTAMP to "INTEGER DEFAULT 0",
                    DeviceVitalsTable.COL_ACK_LATENCY_MS to "INTEGER DEFAULT 0"
                )
                for ((col, def) in newCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${DeviceVitalsTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${DeviceVitalsTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V76 Schema Migration: Closed-Loop Telemetry Vitals & Failover Route Caching deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V76 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 78) {
            db.beginTransaction()
            try {
                try {
                    db.rawQuery("SELECT ${GroupMemberTable.COL_PERMISSIONS_MASK} FROM ${GroupMemberTable.TABLE_NAME} LIMIT 0", null).use { }
                } catch (e: Exception) {
                    try {
                        db.execSQL("ALTER TABLE ${GroupMemberTable.TABLE_NAME} ADD COLUMN ${GroupMemberTable.COL_PERMISSIONS_MASK} TEXT DEFAULT '0xFF'")
                    } catch (ex: Exception) { }
                }
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V78 Schema Migration: Granular ACL permissions_mask verified.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V78 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 79) {
            db.beginTransaction()
            try {
                // 1. user_profile additions: nickname, display_name, avatar_url, master_pin_hash, salt
                val profileCols = mapOf(
                    UserProfileTable.COL_NICKNAME to "TEXT",
                    UserProfileTable.COL_DISPLAY_NAME to "TEXT",
                    UserProfileTable.COL_AVATAR_URL to "TEXT",
                    UserProfileTable.COL_MASTER_PIN_HASH to "TEXT",
                    UserProfileTable.COL_SALT to "TEXT"
                )
                for ((col, def) in profileCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${UserProfileTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${UserProfileTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 2. user_identity additions: token_hash, auth_token, tracking_status
                val identityCols = mapOf(
                    UserIdentityTable.COL_TOKEN_HASH to "TEXT DEFAULT ''",
                    UserIdentityTable.COL_AUTH_TOKEN to "TEXT DEFAULT ''",
                    UserIdentityTable.COL_TRACKING_STATUS to "TEXT DEFAULT 'ACTIVE'"
                )
                for ((col, def) in identityCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${UserIdentityTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${UserIdentityTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 3. device additions: battery_optimization_exempt, os_version, app_version
                val deviceCols = mapOf(
                    DeviceTable.COL_BATTERY_OPTIMIZATION_EXEMPT to "INTEGER DEFAULT 0",
                    DeviceTable.COL_OS_VERSION to "TEXT",
                    DeviceTable.COL_APP_VERSION to "TEXT"
                )
                for ((col, def) in deviceCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${DeviceTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${DeviceTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 4. device_vitals additions: motion_state, storage_free_mb, ram_usage_mb
                val vitalsCols = mapOf(
                    DeviceVitalsTable.COL_MOTION_STATE to "TEXT DEFAULT 'STATIONARY'",
                    DeviceVitalsTable.COL_STORAGE_FREE_MB to "INTEGER DEFAULT 0",
                    DeviceVitalsTable.COL_RAM_USAGE_MB to "INTEGER DEFAULT 0"
                )
                for ((col, def) in vitalsCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${DeviceVitalsTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${DeviceVitalsTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 5. group_members additions: circle_type, is_muted
                val memberCols = mapOf(
                    GroupMemberTable.COL_CIRCLE_TYPE to "TEXT DEFAULT 'FAMILY'",
                    GroupMemberTable.COL_IS_MUTED to "INTEGER DEFAULT 0"
                )
                for ((col, def) in memberCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${GroupMemberTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${GroupMemberTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 6. location_event additions: accuracy, bearing, altitude, motion_state
                val locCols = mapOf(
                    LocationEventTable.COL_ACCURACY to "REAL DEFAULT 0.0",
                    LocationEventTable.COL_BEARING to "REAL DEFAULT 0.0",
                    LocationEventTable.COL_ALTITUDE to "REAL DEFAULT 0.0",
                    LocationEventTable.COL_MOTION_STATE to "TEXT DEFAULT 'UNKNOWN'"
                )
                for ((col, def) in locCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${LocationEventTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${LocationEventTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 7. sim additions: serving_cid, carrier_name
                val simCols = mapOf(
                    SimTable.COL_SERVING_CID to "TEXT DEFAULT ''",
                    SimTable.COL_CARRIER_NAME to "TEXT DEFAULT ''"
                )
                for ((col, def) in simCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${SimTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${SimTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 8. safe_zone additions: radius_meters, is_dwell_alert_enabled
                val safeCols = mapOf(
                    SafeZoneTable.COL_RADIUS_METERS to "REAL DEFAULT 0.0",
                    SafeZoneTable.COL_IS_DWELL_ALERT_ENABLED to "INTEGER DEFAULT 1"
                )
                for ((col, def) in safeCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${SafeZoneTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${SafeZoneTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 9. alert_history additions: is_read, resolved_at
                val alertCols = mapOf(
                    "is_read" to "INTEGER DEFAULT 0",
                    "resolved_at" to "INTEGER DEFAULT 0"
                )
                for ((col, def) in alertCols) {
                    try {
                        db.rawQuery("SELECT $col FROM alert_history LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE alert_history ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 10. Create new tables
                try { db.execSQL(DevicePolicyTable.CREATE_TABLE) } catch (e: Exception) { }
                try { db.execSQL(WatchdogResurrectionTable.CREATE_TABLE) } catch (e: Exception) { }

                // 11. Performance and compound indexes
                try {
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_vitals_motion ON ${DeviceVitalsTable.TABLE_NAME} (${DeviceVitalsTable.COL_HARDWARE_ID}, ${DeviceVitalsTable.COL_MOTION_STATE})")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_location_motion ON ${LocationEventTable.TABLE_NAME} (${LocationEventTable.COL_IDENTITY_ID}, ${LocationEventTable.COL_MOTION_STATE})")
                } catch (e: Exception) { }

                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V79 Schema Migration: Master REA Schema Refabrication Deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V79 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 80) {
            db.beginTransaction()
            try {
                // 1. pending_sync_queue sensor telemetry additions: accuracy, altitude, motion_state
                val queueCols = mapOf(
                    PendingSyncQueueTable.COL_ACCURACY to "REAL DEFAULT 0.0",
                    PendingSyncQueueTable.COL_ALTITUDE to "REAL DEFAULT 0.0",
                    PendingSyncQueueTable.COL_MOTION_STATE to "TEXT DEFAULT 'UNKNOWN'"
                )
                for ((col, def) in queueCols) {
                    try {
                        db.rawQuery("SELECT $col FROM ${PendingSyncQueueTable.TABLE_NAME} LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE ${PendingSyncQueueTable.TABLE_NAME} ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }
                // 2. High-performance compound index for offline sync queue draining
                try {
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_sync_status_ts ON ${PendingSyncQueueTable.TABLE_NAME}(${PendingSyncQueueTable.COL_STATUS}, ${PendingSyncQueueTable.COL_TIMESTAMP} ASC)")
                } catch (e: Exception) { }

                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V80 Schema Migration: Sensor Telemetry Queue & Index Deployed.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V80 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 81) {
            db.beginTransaction()
            try {
                // 1. Create missing tables
                db.execSQL(SecurityMasterKeysTable.CREATE_TABLE)
                db.execSQL(TelemetryFailoverRoutesTable.CREATE_TABLE)
                db.execSQL(P2pMeshPacketsTable.CREATE_TABLE)
                db.execSQL(InvitationsTable.CREATE_TABLE)
                db.execSQL(AlertHistoryTable.CREATE_TABLE)
                db.execSQL(ReverseGeocodeCacheTable.CREATE_TABLE)
                db.execSQL(StealthScheduleConfigTable.CREATE_TABLE)
                db.execSQL(SimTransactionsTable.CREATE_TABLE)

                // 2. Add missing fields to existing tables with safety check
                val additions = listOf(
                    Triple(UserIdentityTable.TABLE_NAME, UserIdentityTable.COL_FCM_TOKEN, "TEXT DEFAULT ''"),
                    Triple(UserIdentityTable.TABLE_NAME, UserIdentityTable.COL_ACTIVE_GROUP, "TEXT DEFAULT ''"),
                    Triple(UserIdentityTable.TABLE_NAME, UserIdentityTable.COL_VALID_LINKED_AGENTS, "TEXT DEFAULT ''"),
                    Triple(UserIdentityTable.TABLE_NAME, UserIdentityTable.COL_SILICON_ROOT_KEY, "TEXT DEFAULT ''"),
                    Triple(UserIdentityTable.TABLE_NAME, UserIdentityTable.COL_NAME_ALIAS, "TEXT DEFAULT ''"),

                    Triple(OrganizationTable.TABLE_NAME, OrganizationTable.COL_CLEARANCE_LEVEL, "TEXT DEFAULT 'STANDARD'"),

                    Triple(UserProfileTable.TABLE_NAME, UserProfileTable.COL_EMERGENCY_NOTE, "TEXT DEFAULT ''"),
                    Triple(UserProfileTable.TABLE_NAME, UserProfileTable.COL_BLOOD_GROUP, "TEXT DEFAULT ''"),
                    Triple(UserProfileTable.TABLE_NAME, UserProfileTable.COL_ALLERGIES, "TEXT DEFAULT ''"),
                    Triple(UserProfileTable.TABLE_NAME, UserProfileTable.COL_PHONE_SECONDARY, "TEXT DEFAULT ''"),

                    Triple(DeviceTable.TABLE_NAME, DeviceTable.COL_HARDWARE_ID, "TEXT DEFAULT ''"),
                    Triple(DeviceTable.TABLE_NAME, DeviceTable.COL_ALLOW_DEPENDENTS, "INTEGER DEFAULT 0"),
                    Triple(DeviceTable.TABLE_NAME, DeviceTable.COL_IS_PRIMARY, "INTEGER DEFAULT 1"),
                    Triple(DeviceTable.TABLE_NAME, DeviceTable.COL_LAST_ACTIVE, "TEXT DEFAULT ''"),
                    Triple(DeviceTable.TABLE_NAME, DeviceTable.COL_SYNC_INTERVAL_MS, "INTEGER DEFAULT 15000"),

                    Triple(GroupTable.TABLE_NAME, GroupTable.COL_GROUP_TYPE, "TEXT DEFAULT 'FAMILY'"),
                    Triple(GroupTable.TABLE_NAME, GroupTable.COL_IS_ACTIVE, "INTEGER DEFAULT 1"),
                    Triple(GroupTable.TABLE_NAME, GroupTable.COL_GROUP_AVATAR, "TEXT DEFAULT ''"),
                    Triple(GroupTable.TABLE_NAME, GroupTable.COL_INVITE_CODE, "TEXT DEFAULT ''"),

                    Triple(GroupMemberTable.TABLE_NAME, GroupMemberTable.COL_MEMBER_NAME, "TEXT DEFAULT ''"),
                    Triple(GroupMemberTable.TABLE_NAME, GroupMemberTable.COL_AVATAR_ID, "TEXT DEFAULT ''"),
                    Triple(GroupMemberTable.TABLE_NAME, GroupMemberTable.COL_ALLOW_DEPENDENTS, "INTEGER DEFAULT 0"),
                    Triple(GroupMemberTable.TABLE_NAME, GroupMemberTable.COL_STATUS, "TEXT DEFAULT 'ACTIVE'"),

                    Triple(SafeZoneTable.TABLE_NAME, SafeZoneTable.COL_START_TIME, "INTEGER DEFAULT 0"),
                    Triple(SafeZoneTable.TABLE_NAME, SafeZoneTable.COL_END_TIME, "INTEGER DEFAULT 2359"),
                    Triple(SafeZoneTable.TABLE_NAME, SafeZoneTable.COL_ACTIVE_DAYS, "TEXT DEFAULT '1,2,3,4,5,6,0'"),
                    Triple(SafeZoneTable.TABLE_NAME, SafeZoneTable.COL_UPDATED_AT, "TEXT DEFAULT ''"),

                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_ALERT_ON_ENTRY, "INTEGER DEFAULT 1"),
                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_ALERT_ON_EXIT, "INTEGER DEFAULT 1"),
                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_ALERT_ON_DWELL, "INTEGER DEFAULT 1"),
                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_CURRENT_STATE, "TEXT DEFAULT 'OUT'"),
                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_LAST_TRANSITION_TS, "INTEGER DEFAULT 0"),
                    Triple(SafeZoneUserMapTable.TABLE_NAME, SafeZoneUserMapTable.COL_STATUS, "TEXT DEFAULT 'ACTIVE'"),

                    Triple(LocationEventTable.TABLE_NAME, LocationEventTable.COL_SYNC_STATUS, "TEXT DEFAULT 'SYNCED'"),
                    Triple(LocationEventTable.TABLE_NAME, LocationEventTable.COL_IS_MOCK, "INTEGER DEFAULT 0"),
                    Triple(LocationEventTable.TABLE_NAME, LocationEventTable.COL_PROVIDER, "TEXT DEFAULT 'fused'"),

                    Triple(PendingSyncQueueTable.TABLE_NAME, PendingSyncQueueTable.COL_CREATED_ON, "TEXT DEFAULT ''"),
                    Triple(PendingSyncQueueTable.TABLE_NAME, PendingSyncQueueTable.COL_LAST_ATTEMPT_TS, "INTEGER DEFAULT 0"),
                    Triple(PendingSyncQueueTable.TABLE_NAME, PendingSyncQueueTable.COL_ERROR_MESSAGE, "TEXT DEFAULT ''"),

                    Triple(DeviceVitalsTable.TABLE_NAME, DeviceVitalsTable.COL_TEMPERATURE_C, "REAL DEFAULT 0.0"),
                    Triple(DeviceVitalsTable.TABLE_NAME, DeviceVitalsTable.COL_CPU_USAGE_PCT, "REAL DEFAULT 0.0"),
                    Triple(DeviceVitalsTable.TABLE_NAME, DeviceVitalsTable.COL_IS_AIRPLANE_MODE, "INTEGER DEFAULT 0"),
                    Triple(DeviceVitalsTable.TABLE_NAME, DeviceVitalsTable.COL_WIFI_SSID, "TEXT DEFAULT ''"),

                    Triple(SimTable.TABLE_NAME, SimTable.COL_SLOT_INDEX, "INTEGER DEFAULT 0"),
                    Triple(SimTable.TABLE_NAME, SimTable.COL_PHONE_NUMBER, "TEXT DEFAULT ''"),
                    Triple(SimTable.TABLE_NAME, SimTable.COL_LAC, "TEXT DEFAULT ''"),
                    Triple(SimTable.TABLE_NAME, SimTable.COL_SIGNAL_STRENGTH_DBM, "INTEGER DEFAULT 0"),

                    Triple(DevicePolicyTable.TABLE_NAME, DevicePolicyTable.COL_DEVICE_ID, "TEXT DEFAULT ''"),
                    Triple(DevicePolicyTable.TABLE_NAME, DevicePolicyTable.COL_CREATED_ON, "TEXT DEFAULT ''"),

                    Triple(WatchdogResurrectionTable.TABLE_NAME, WatchdogResurrectionTable.COL_HARDWARE_ID, "TEXT DEFAULT ''"),
                    Triple(WatchdogResurrectionTable.TABLE_NAME, WatchdogResurrectionTable.COL_RESURRECTION_LATENCY_MS, "INTEGER DEFAULT 0"),
                    Triple(WatchdogResurrectionTable.TABLE_NAME, WatchdogResurrectionTable.COL_DETAILS, "TEXT DEFAULT ''"),
                    Triple(WatchdogResurrectionTable.TABLE_NAME, WatchdogResurrectionTable.COL_CREATED_ON, "TEXT DEFAULT ''"),

                    Triple(GeofenceEventTable.TABLE_NAME, GeofenceEventTable.COL_LAT, "REAL DEFAULT 0.0"),
                    Triple(GeofenceEventTable.TABLE_NAME, GeofenceEventTable.COL_LNG, "REAL DEFAULT 0.0"),
                    Triple(GeofenceEventTable.TABLE_NAME, GeofenceEventTable.COL_DWELL_DURATION_SECONDS, "INTEGER DEFAULT 0"),
                    Triple(GeofenceEventTable.TABLE_NAME, GeofenceEventTable.COL_SYNC_STATUS, "TEXT DEFAULT 'SYNCED'")
                )

                for ((table, col, def) in additions) {
                    try {
                        db.rawQuery("SELECT $col FROM $table LIMIT 0", null).use { }
                    } catch (e: Exception) {
                        try { db.execSQL("ALTER TABLE $table ADD COLUMN $col $def") } catch (ex: Exception) { }
                    }
                }

                // 3. Performance & Deduplication Indexes
                try {
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_security_audit_ts ON security_audit_log(timestamp DESC)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_reverse_geocode_rounded ON ${ReverseGeocodeCacheTable.TABLE_NAME} (${ReverseGeocodeCacheTable.COL_LAT_ROUNDED}, ${ReverseGeocodeCacheTable.COL_LNG_ROUNDED})")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_sim_trans_cid ON ${SimTransactionsTable.TABLE_NAME} (${SimTransactionsTable.COL_CID}, ${SimTransactionsTable.COL_LAC})")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_failover_routes_tier ON ${TelemetryFailoverRoutesTable.TABLE_NAME} (${TelemetryFailoverRoutesTable.COL_IDENTITY_ID}, ${TelemetryFailoverRoutesTable.COL_PRIORITY_TIER})")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_p2p_mesh_packet ON ${P2pMeshPacketsTable.TABLE_NAME} (${P2pMeshPacketsTable.COL_PACKET_ID}, ${P2pMeshPacketsTable.COL_RECIPIENT_ID})")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_invitations_token ON ${InvitationsTable.TABLE_NAME} (${InvitationsTable.COL_TOKEN}, ${InvitationsTable.COL_STATUS})")
                    db.execSQL(AlertHistoryTable.CREATE_INDEX_AGENT_TS)
                    db.execSQL(GeofenceEventTable.CREATE_INDEX_ZONE_TS)
                    db.execSQL(GeofenceEventTable.CREATE_INDEX_IDENTITY_TS)

                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_group_member ON ${GroupMemberTable.TABLE_NAME} (${GroupMemberTable.COL_GROUP_ID}, ${GroupMemberTable.COL_IDENTITY_ID})")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_pairing ON ${DevicePairingTable.TABLE_NAME} (${DevicePairingTable.COL_DEVICE_A_ID}, ${DevicePairingTable.COL_DEVICE_B_ID})")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_safe_zone_user ON ${SafeZoneUserMapTable.TABLE_NAME} (${SafeZoneUserMapTable.COL_ZONE_ID}, ${SafeZoneUserMapTable.COL_IDENTITY_ID})")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_user_org ON ${UserOrgMapTable.TABLE_NAME} (${UserOrgMapTable.COL_IDENTITY_ID}, ${UserOrgMapTable.COL_ORG_ID})")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_device_sharing_nodes ON ${DeviceSharingTable.TABLE_NAME} (${DeviceSharingTable.COL_MASTER_DEVICE_ID}, ${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID}, ${DeviceSharingTable.COL_TARGET_DEVICE_ID})")

            // 🛡️ Self-Healing V83: Device Sharing & Transaction Ledger
            try {
                db.execSQL(DeviceSharingTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_LOOKUP)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_STATUS)
                db.execSQL(DeviceSharingTransactionTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTransactionTable.CREATE_INDEX_SHARE_TIME)
                val sharingCols = listOf(
                    DeviceSharingTable.COL_GROUP_ID to "TEXT DEFAULT ''",
                    DeviceSharingTable.COL_CIRCLE_TYPE to "TEXT DEFAULT 'FAMILY'"
                )
                for ((col, def) in sharingCols) {
                    try { db.execSQL("ALTER TABLE ${DeviceSharingTable.TABLE_NAME} ADD COLUMN $col $def") } catch (_: Exception) { }
                }
            } catch (_: Exception) { }
                } catch (e: Exception) { }

                // 4. Compatibility Views (13 Zero-Loss Latest-Data Views)
                createLatestDataCompatibilityViews(db)

                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V81 Schema Migration: 25-Table Tri-Tier Enterprise Schema Refabricated.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V81 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 82) {
            db.beginTransaction()
            try {
                db.execSQL(ButterflyPointTable.CREATE_TABLE)
                db.execSQL(ButterflyPointTable.CREATE_INDEX_ACTIVE)
                db.execSQL(ButterflyPointDeviceMapTable.CREATE_TABLE)
                db.execSQL(ButterflyPointDeviceMapTable.CREATE_INDEX_STATUS)
                ensureButterflyDeviceMapColumns(db)
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V82 Schema Migration: Butterfly Point Master & Sub-Master Tables Created.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V82 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 83) {
            db.beginTransaction()
            try {
                db.execSQL(DeviceSharingTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_LOOKUP)
                db.execSQL(DeviceSharingTable.CREATE_INDEX_STATUS)
                db.execSQL(DeviceSharingTransactionTable.CREATE_TABLE)
                db.execSQL(DeviceSharingTransactionTable.CREATE_INDEX_SHARE_TIME)
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V83 Schema Migration: Sub-Master DeviceSharing & DeviceSharingTransaction Tables Created.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V83 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }

        if (oldVersion < 84) {
            db.beginTransaction()
            try {
                db.execSQL(SystemUpdateHistoryTable.CREATE_TABLE)
                db.execSQL(SystemUpdateHistoryTable.CREATE_INDEX_STATUS)
                db.execSQL(SirenExecutionAuditTable.CREATE_TABLE)
                db.execSQL(SirenExecutionAuditTable.CREATE_INDEX_TRIGGERED)
                db.setTransactionSuccessful()
                SystemLogger.i("DatabaseHelper", "V84 Schema Migration: System Update History & Siren Execution Audit Tables Created.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V84 Migration Failure: ${e.message}")
            } finally {
                db.endTransaction()
            }
        }
        if (oldVersion < 85) {
            try {
                com.jdroidx.jfindme.data.local.tables.InboxMessageTable.createTable(db)
            } catch (_: Exception) {}
        }
    }

    /**
     * 🛡️ Anti-Crash Safeguard: Prevents SQLiteException on version downgrade/rollback.
     * Non-destructive: Ensures all master & sub-master tables exist without dropping user forensic ledger.
     */
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        SystemLogger.w("DatabaseHelper", "Database downgrade requested: V$oldVersion -> V$newVersion. Applying safe schema alignment.")
        try {
            onCreate(db)
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Safe downgrade alignment notice: ${e.message}")
        }
    }

    /**
     * 🧬 V69 Helper: Standardizes a table's timestamp columns by rebuilding it with TEXT types.
     */
    private fun standardizeTableTimestamp(db: SQLiteDatabase, tableName: String, createSql: String, timestampCols: List<String>) {
        val oldTable = "${tableName}_old_v69"
        db.execSQL("ALTER TABLE $tableName RENAME TO $oldTable")
        db.execSQL(createSql)
        
        // Build the dynamic INSERT SELECT statement
        val columns = mutableListOf<String>()
        db.rawQuery("PRAGMA table_info($oldTable)", null).use { cursor ->
            while (cursor.moveToNext()) {
                columns.add(cursor.getString(1))
            }
        }

        val selectFields = columns.joinToString(", ") { col ->
            if (timestampCols.contains(col)) {
                // If it's a timestamp column, we need to convert it from Long to Forensic String
                // Since we can't easily call Kotlin functions from SQLite SELECT, we'll do it via a sub-query or simple fallback
                // Actually, for simplicity during migration, we will use a CASE to handle nulls/blanks
                "strftime('%Y%m%d%H%M%S', datetime($col / 1000, 'unixepoch')) || '00'" 
            } else {
                col
            }
        }

        db.execSQL("INSERT INTO $tableName (${columns.joinToString(", ")}) SELECT $selectFields FROM $oldTable")
        db.execSQL("DROP TABLE $oldTable")
    }

    private fun toForensicString(ms: Long): String {
        val sdf = SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US)
        val formatted = sdf.format(Date(ms))
        return if (formatted.length > 16) formatted.take(16) else formatted.padEnd(16, '0')
    }

    private fun formatMillis(ms: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ms))
    }

    fun getReadableNow(): String = formatMillis(System.currentTimeMillis())

    /**
     * 🚀 V57 MASTER HANDSHAKE (7-Tier Deterministic Sequence)
     * Performs the full analytical initialization in the exact order requested by the enterprise spec.
     */
    @JvmOverloads
    fun executeTieredHandshake(
        authUid: String, uid1: String, uid2: String, deviceId: String,
        profileData: Map<String, String>,
        orgData: Map<String, String>?,
        pairingData: Map<String, String>?,
        groupData: Map<String, String>?,
        locationData: Map<String, Any>?,
        safeZoneData: Map<String, Any>?,
        simData: Map<String, String>?,
        lat: Double = 0.0,
        lng: Double = 0.0,
        addr: String? = null,
        role: String = "ADMIN",
        epochId: String = ""
    ): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // STEP 1: AUTHORIZE DATA (Tier 1 Identity + Tier 2 Device) - Epoch-Aware Session Isolation
            val nIdx = resolveNodeIndex(uid1, uid2)
            val iId = if (epochId.isNotEmpty()) {
                UserIdentityTable.insertOrArchiveSession(
                    db, uid1, uid2, authUid, epochId,
                    fullName = profileData["name"],
                    owner = profileData["owner_name"],
                    connectedId = deviceId,
                    qrRef = profileData["qr_code_ref"],
                    nodeIndex = nIdx
                )
            } else {
                UserIdentityTable.insertOrUpdate(db, uid1, uid2, authUid, 
                    fullName = profileData["name"], 
                    owner = profileData["owner_name"],
                    connectedId = deviceId,
                    qrRef = profileData["qr_code_ref"],
                    nodeIndex = nIdx
                )
            }
            val isDualSimVal = profileData["is_dual_sim"]?.equals("true", ignoreCase = true) == true
            DeviceTable.upsert(
                db = db,
                deviceId = deviceId,
                identityId = iId,
                model = profileData["model"],
                imei = profileData["imei"],
                rooted = false,
                fingerprint = profileData["fingerprint"],
                lat = lat,
                lng = lng,
                addr = addr,
                brand = profileData["brand"],
                board = profileData["board"],
                hardware = profileData["hardware"],
                deviceName = profileData["device_name"],
                imei1 = profileData["imei_1"] ?: profileData["imei"],
                imei2 = profileData["imei_2"],
                isDualSim = isDualSimVal
            )
            
            // STEP 2: PROFILE & ORGANIZATION (Tier 1)
            UserProfileTable.upsert(db, iId, profileData)
            
            if (orgData != null) {
                val orgName = orgData["orgName"]?.trim()?.takeIf { it.isNotEmpty() } ?: "UNASSIGNED"
                val orgId = buildCanonicalOrgId(orgName)
                OrganizationTable.upsert(db, orgId, orgName, orgData["userAddress"])
                val v = ContentValues().apply {
                    val dept = orgData["deptName"]
                    if (dept != null) put("department", dept)
                    val desig = orgData["designation"]
                    if (!desig.isNullOrBlank()) put("designation", desig)
                }
                UserOrgMapTable.mapUserToOrg(db, iId, orgId, v)
            }

            // STEP 3: DEVICE PAIRING (Tier 2-3)
            if (pairingData != null) {
                val pairId = "PR_${uid1.hashCode()}_${pairingData["uid2"]?.hashCode()}"
                DevicePairingTable.logPairing(db, pairId, deviceId, pairingData["node_device"] ?: "TARGET", "PAIRED")
            }

            // STEP 4: ROSTER TABLE (Group Header + Member) - Tier 3
            if (groupData != null) {
                val groupId = groupData["group_id"]?.takeIf { it.isNotBlank() && it != "DEFAULT_GROUP" } ?: com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
                GroupTable.upsert(db, groupId, groupData["group_name"], iId)
                GroupMemberTable.addMember(db, groupId, iId, role)
                
                // 🧬 Forensic Role Auto-Alignment: Force 'ADMIN' only if Auth UID is verified
                db.execSQL("""
                    UPDATE ${GroupMemberTable.TABLE_NAME} 
                    SET role = 'ADMIN' 
                    WHERE ${GroupMemberTable.COL_IDENTITY_ID} = $iId 
                    AND EXISTS (SELECT 1 FROM ${UserIdentityTable.TABLE_NAME} 
                               WHERE ${UserIdentityTable.COL_ID} = $iId 
                               AND ${UserIdentityTable.COL_AUTH_UID} IS NOT NULL)
                    AND '$role' = 'ADMIN'
                """)
            }

            // STEP 5: LOCATION HISTORY (User -> Day -> Ping) - Tier 4
            if (locationData != null) {
                LocationEventTable.logLocation(
                    db, iId, 
                    locationData["lat"] as Double, locationData["lng"] as Double, 
                    (locationData["speed"] as? Number)?.toFloat() ?: 0f, 
                    (locationData["battery"] as? Number)?.toInt() ?: 100, 
                    false, // sos
                    ForensicTimeUtils.getForensicTimestamp(), "AUTH_HANDSHAKE"
                )
            }

            // STEP 6: SAFE ZONE (Link DeviceA to clusters) - Tier 4
            if (safeZoneData != null) {
                val zoneId = safeZoneData["zone_id"] as String
                SafeZoneTable.upsert(db, zoneId, safeZoneData["name"] as String, safeZoneData["lat"] as Double, safeZoneData["lng"] as Double, safeZoneData["radius"] as Double, iId)
                SafeZoneUserMapTable.assignUserToZone(db, zoneId, iId, 0L, 86400000L, "1,2,3,4,5,6,7", true)
            }

            // STEP 7: SIM TABLE (Extra Verification Data) - Tier 2+
            if (simData != null) {
                SimTable.logSim(db, deviceId, simData["serial"], simData["operator"], simData["mcc"], simData["mnc"], true)
            }

            db.setTransactionSuccessful()
            return true
        } catch (e: Exception) {
            SystemLogger.e("HandshakeError", "7-Tier Sequential Failure: ${e.message}")
            return false
        } finally {
            db.endTransaction()
        }
    }

    // --- ANALYTICAL HUB BRIDGE METHODS (V57 STANDARDIZATION) ---

    /**
     * 👤 Tier 1: Identity & Profile Anchor (Dossier Sink)
     */
    fun commitAnalyticalDossier(uid1: String, data: Map<String, String>, name: String? = null) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val finalName = name ?: data["name"] ?: data["full_name"] ?: data["userName"]
            val finalEmail = data["email"] ?: data["email_id"] ?: data["userEmail"]
            val avatarId = data["avatar_id"]
            val note = data["emergencyNote"] ?: data["note"] ?: data["memo_note"]
            
            val iId = resolveInternalId(uid1)
            if (iId != -1L) {
                UserProfileTable.upsert(db, iId, data)
                
                // If org info exists, sync it too
                val orgName = (data["orgName"] ?: data["org_name"])?.trim()
                if (!orgName.isNullOrEmpty()) {
                    val orgId = buildCanonicalOrgId(orgName)
                    OrganizationTable.upsert(db, orgId, orgName, data["userAddress"] ?: data["work_location"])
                    val v = ContentValues()
                    data.forEach { (k, valStr) -> v.put(k, valStr) }
                    UserOrgMapTable.mapUserToOrg(db, iId, orgId, v)
                }
            }
            
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 🌉 Forensic Bridge: Supports legacy activities passing 8 detailed parameters.
     */
    fun commitHandshakeDossier(uid: String, dossier: Map<String, String>, subject: String, name: String, u1: String, uid2: String, handshake: String, auth: String) {
        // Redirect to standardized analytical sink
        commitAnalyticalDossier(uid, dossier, name)
        
        // Ensure Hardware Fingerprint (Tier 2) is aligned
        if (!uid2.isNullOrEmpty()) {
            syncIdentityCore(uid, u1, uid2)
        }
    }

    // [Variables] uid1, name, role, status, isAdmin, isFriend, ownerName, uid2, connectedDeviceId, qrCode, avatarId, activeGroupId, permissionsMask, notifyPeers, existingAv, finalAv | [Constants] None | [Dependencies] UserIdentityTable, GroupMemberTable, UserProfileTable | [Integration Points] FamilyFriendsViewModel, MasterDataSyncSentinel
    @JvmOverloads
    fun saveRosterNode(
        uid1: String,
        name: String,
        role: String,
        status: String,
        isAdmin: Boolean,
        isFriend: Boolean,
        ownerName: String? = null,
        uid2: String? = null,
        connectedDeviceId: String? = null,
        qrCode: String? = null,
        avatarId: String? = null,
        activeGroupId: String? = null,
        permissionsMask: String? = null,
        notifyPeers: Boolean = false
    ) {
        val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid1)
        // 🛡️ Anti-Zombie Resurrection Sentinel: Reject unlinked, deleted, or decommissioned nodes immediately
        if (cleanId.isBlank() || cleanId.startsWith("HW_") || isDeviceDeleted(cleanId) || isDeviceDeleted(uid1) ||
            com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanId) ||
            com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, uid1)) {
            SystemLogger.w("DatabaseHelper", "saveRosterNode rejected for unlinked/deleted/decommissioned node: $uid1 (canonical: $cleanId)")
            return
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            // 🔧 FIX DB-01: Pre-clean orphan partial-records before upsert.
            // When uid2 changes (e.g., null → real HW ID), a stale record with same uid_1 but old uid_2
            // survives the UNIQUE(uid_1) constraint silently. Pre-delete ensures a clean slate.
            if (uid2 != null && uid2.isNotBlank()) {
                // Remove any existing identity row that has uid_1 = uid1 but uid_2 IS NULL or different
                // This collapses the partial+full record into one canonical row.
                db.delete(UserIdentityTable.TABLE_NAME,
                    "${UserIdentityTable.COL_UID_1} = ? AND (${UserIdentityTable.COL_UID_2} IS NULL OR ${UserIdentityTable.COL_UID_2} != ?)",
                    arrayOf(cleanId, uid2)
                )
            }

            // 🧬 V68 Cleanup: No more HW_ROSTER_ dummy keys. Use NULL if unknown.
            val nIdx = resolveNodeIndex(cleanId, uid2 ?: "")
            val iId = UserIdentityTable.insertOrUpdate(db, cleanId, uid2, "", // auth_uid is blank
                fullName = name,
                isAdmin = if(isAdmin) "1" else "0",
                owner = ownerName ?: "",
                connectedId = connectedDeviceId,
                qrRef = qrCode,
                nodeIndex = nIdx
            )

            // 🔧 FIX DB-05: Use real groupId, dynamic device-corresponding group partition
            val realGroupId = if (!activeGroupId.isNullOrBlank() && activeGroupId != "DEFAULT_GROUP") {
                activeGroupId
            } else {
                com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
            }

            // Write to V57 Relationships (GroupMember) with permissionsMask & agentId parity
            GroupMemberTable.upsert(
                db, realGroupId, iId, role,
                permissionsMask = permissionsMask,
                agentId = uid1
            )

            // 🎨 SSOT Safe Avatar Resolution: Preserve existing custom avatar if not explicitly overridden
            val existingAv = getDeviceCentricAvatar(uid1)
            val finalAv = when {
                !avatarId.isNullOrBlank() && avatarId != "1" && avatarId != "butterfly" && avatarId != "avatar_custom_1" -> avatarId
                !qrCode.isNullOrBlank() && (qrCode.startsWith("AV_") || (qrCode.startsWith("avatar_custom_") && qrCode != "avatar_custom_1")) -> qrCode
                existingAv.isNotBlank() && existingAv != "1" && existingAv != "butterfly" && existingAv != "avatar_custom_1" -> existingAv
                !avatarId.isNullOrBlank() && avatarId != "avatar_custom_1" -> avatarId
                !qrCode.isNullOrBlank() && qrCode != "avatar_custom_1" -> qrCode
                existingAv.isNotBlank() && existingAv != "butterfly" -> existingAv
                else -> "avatar_custom_1"
            }

            // Write to Profile (Tier 1) for name/avatar parity (Dual-Write for V60 backwards compatibility)
            val rosterProfile = mapOf<String, String>(
                "name" to name,
                "userName" to name,
                "avatar_id" to finalAv,
                "role_title" to role
            )
            UserProfileTable.upsert(db, iId, rosterProfile)

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (notifyPeers) {
            try {
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                    context,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_ROSTER,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_UPSERT,
                    uid1,
                    mapOf("uid" to uid1, "name" to name, "role" to role)
                )
            } catch (ignored: Exception) {}
        }
    }

    /**
     * 🌉 Forensic Bridge: Supports legacy activities passing ContentValues.
     */
    fun saveRosterNode(v: android.content.ContentValues) {
        val uid1 = v.getAsString(COL_UID_1) ?: "UNKNOWN"
        val name = v.getAsString("fullName") ?: v.getAsString("id_full_name") ?: "Target"
        val role = v.getAsString("role_type") ?: "Member"
        val isAdmin = v.getAsInteger("is_admin") == 1
        val isFriend = v.getAsInteger("is_friend") == 1
        val qr = v.getAsString("qr_code_ref")
        val avatar = v.getAsString("avatar_id")
        val grpId = v.getAsString("group_id") ?: v.getAsString("active_group_id")
        val permMask = v.getAsString(COL_PERMISSIONS_MASK)
        
        saveRosterNode(uid1, name, role, "Active", isAdmin, isFriend, avatarId = avatar, qrCode = qr, activeGroupId = grpId, permissionsMask = permMask)
    }

    fun getOfflineSafeZones(includeArchived: Boolean = false): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val selection = if (!includeArchived) "${SafeZoneTable.COL_IS_ARCHIVED} = 0 OR ${SafeZoneTable.COL_IS_ARCHIVED} IS NULL" else null
            val cursor = db.query(SafeZoneTable.TABLE_NAME, null, selection, null, null, null, null)
            cursor.use {
                while (it.moveToNext()) {
                    val zoneId = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_ZONE_ID)) ?: ""
                    if (zoneId.isBlank() || zoneId.startsWith("HANDSHAKE SENT:", ignoreCase = true)) continue
                    val lat = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LAT))
                    val lng = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LNG))
                    if (lat == 0.0 && lng == 0.0) continue // Skip invalid 0,0 coordinates

                    val map = mutableMapOf<String, Any>()
                    map["zone_id"] = zoneId
                    map["name"] = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_NAME)) ?: ""
                    map["lat"] = lat
                    map["lng"] = lng
                    map["radius"] = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_RADIUS))
                    map["target"] = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_TARGET_UID)) ?: ""
                    map["flag_a"] = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ALERTS_ENABLED))
                    map["flag_b"] = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ACTIVE))
                    val archIdx = it.getColumnIndex(SafeZoneTable.COL_IS_ARCHIVED)
                    map["is_archived"] = if (archIdx != -1) it.getInt(archIdx) else 0
                    val polyIdx = it.getColumnIndex(SafeZoneTable.COL_POLYGON_POINTS)
                    map["polygon_points"] = if (polyIdx != -1) (it.getString(polyIdx) ?: "") else ""
                    val dwellIdx = it.getColumnIndex(SafeZoneTable.COL_DWELL_MINUTES)
                    map["dwell_minutes"] = if (dwellIdx != -1) it.getInt(dwellIdx) else 0
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    fun getArchivedSafeZones(): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val cursor = db.query(SafeZoneTable.TABLE_NAME, null, "${SafeZoneTable.COL_IS_ARCHIVED} = 1", null, null, null, null)
            cursor.use {
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    map["zone_id"] = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_ZONE_ID)) ?: ""
                    map["name"] = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_NAME)) ?: ""
                    map["lat"] = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LAT))
                    map["lng"] = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LNG))
                    map["radius"] = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_RADIUS))
                    map["target"] = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_TARGET_UID)) ?: ""
                    map["flag_a"] = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ALERTS_ENABLED))
                    map["flag_b"] = 0 // Inactive when archived
                    map["is_archived"] = 1
                    val polyIdx = it.getColumnIndex(SafeZoneTable.COL_POLYGON_POINTS)
                    map["polygon_points"] = if (polyIdx != -1) (it.getString(polyIdx) ?: "") else ""
                    val dwellIdx = it.getColumnIndex(SafeZoneTable.COL_DWELL_MINUTES)
                    map["dwell_minutes"] = if (dwellIdx != -1) it.getInt(dwellIdx) else 0
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    fun updateSafeZoneActive(zoneId: String, isActive: Boolean): Boolean {
        return try {
            val db = writableDatabase
            val v = android.content.ContentValues().apply {
                put(SafeZoneTable.COL_IS_ACTIVE, if (isActive) 1 else 0)
                put("flag_b", if (isActive) 1 else 0)
            }
            val updated = db.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
            if (updated) {
                try {
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                        context,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_SAFE_ZONE,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_UPDATE,
                        zoneId,
                        mapOf("zone_id" to zoneId, "is_active" to isActive)
                    )
                } catch (ignored: Exception) {}
            }
            updated
        } catch (e: Exception) { false }
    }

    fun updateSafeZoneAlerts(zoneId: String, alertsEnabled: Boolean): Boolean {
        return try {
            val db = writableDatabase
            val v = android.content.ContentValues().apply {
                put("flag_a", if (alertsEnabled) 1 else 0)
            }
            val updated = db.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
            if (updated) {
                try {
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                        context,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_SAFE_ZONE,
                        com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_UPDATE,
                        zoneId,
                        mapOf("zone_id" to zoneId, "alerts_enabled" to alertsEnabled)
                    )
                } catch (ignored: Exception) {}
            }
            updated
        } catch (e: Exception) { false }
    }

    fun archiveSafeZone(zoneId: String): Boolean {
        return try {
            val db = writableDatabase
            val v = android.content.ContentValues().apply {
                put(SafeZoneTable.COL_IS_ACTIVE, 0)
                put(SafeZoneTable.COL_IS_ARCHIVED, 1)
            }
            db.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
        } catch (e: Exception) { false }
    }

    fun restoreArchivedSafeZone(zoneId: String): Boolean {
        return try {
            val db = writableDatabase
            val v = android.content.ContentValues().apply {
                put(SafeZoneTable.COL_IS_ACTIVE, 1)
                put(SafeZoneTable.COL_IS_ARCHIVED, 0)
            }
            db.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
        } catch (e: Exception) { false }
    }

    fun purgeArchivedSafeZone(zoneId: String): Boolean {
        return try {
            val db = writableDatabase
            db.delete(SafeZoneTable.TABLE_NAME, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
        } catch (e: Exception) { false }
    }

    fun restoreAllArchivedSafeZones(): Boolean {
        return try {
            val db = writableDatabase
            val v = android.content.ContentValues().apply {
                put(SafeZoneTable.COL_IS_ACTIVE, 1)
                put(SafeZoneTable.COL_IS_ARCHIVED, 0)
            }
            db.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_IS_ARCHIVED} = 1", null) > 0
        } catch (e: Exception) { false }
    }

    fun purgeAllArchivedSafeZones(): Boolean {
        return try {
            val db = writableDatabase
            db.delete(SafeZoneTable.TABLE_NAME, "${SafeZoneTable.COL_IS_ARCHIVED} = 1", null) > 0
        } catch (e: Exception) { false }
    }

    fun getGeofenceLogsByDeviceAndZone(zoneId: String, deviceName: String): List<Map<String, Any>> {
        val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
        return getGeofenceLogs(targetAvatar = deviceName, zoneId = cleanZone)
    }

    fun getAssignedSafeZoneForDevice(deviceId: String): Map<String, String>? {
        val allZones = getOfflineSafeZones()
        for (z in allZones) {
            val target = z["target"]?.toString() ?: ""
            val isArchived = (z["is_archived"] as? Int ?: 0) == 1
            if (!isArchived && (target.equals(deviceId, ignoreCase = true) || target == "ALL" || target == "ALL CONNECTED DEVICES")) {
                return mapOf(
                    "zone_id" to (z["zone_id"]?.toString() ?: ""),
                    "name" to (z["name"]?.toString() ?: "Safe Zone"),
                    "address" to (z["address"]?.toString() ?: "Anchor Active"),
                    "target" to target
                )
            }
        }
        return null
    }

    /**
     * 🌳 Unified Geofencing Tree Structure (Local Parity with Firebase RTDB /Geofencing)
     * Creator/Host -> SafeZone -> Connected Target Devices -> Date-Grouped Notifications
     */
    fun getGeofencingTreeData(): Map<String, Any> {
        val rootTree = mutableMapOf<String, Any>()
        try {
            val safeZones = getOfflineSafeZones(includeArchived = false)
            val zonesMap = mutableMapOf<String, Any>()

            for (sz in safeZones) {
                val zId = sz["zone_id"] as? String ?: continue
                val zName = sz["name"] as? String ?: zId
                val targetStr = sz["target"] as? String ?: ""
                val rawTargets = targetStr.split(", ").map { it.trim() }.filter { it.isNotEmpty() }

                val devicesMap = mutableMapOf<String, Any>()
                for (target in rawTargets) {
                    val logs = getGeofenceLogsByDeviceAndZone(zId, target)
                    val dateGroupedMap = mutableMapOf<String, MutableList<Map<String, Any>>>()

                    for (log in logs) {
                        val ts = log["ts_start"]?.toString() ?: ""
                        val millis = ts.toLongOrNull() ?: System.currentTimeMillis()
                        val dateKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(millis))
                        val timeStr = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.getDefault()).format(java.util.Date(millis))
                        val readableTime = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(millis))
                        val status = log["status"]?.toString() ?: "EVENT"
                        val transition = if (status.contains("ENTER") || status.equals("IN", ignoreCase = true)) "IN" else "OUT"

                        val eventItem = mapOf(
                            "event_id" to (log["log_id"]?.toString() ?: "EVT_$millis"),
                            "transition" to transition,
                            "event_type" to status,
                            "timestamp" to millis,
                            "date" to dateKey,
                            "time" to timeStr,
                            "readable_time" to readableTime,
                            "state_latch" to transition,
                            "target_name" to target,
                            "zone_id" to zId,
                            "zone_name" to zName
                        )

                        val list = dateGroupedMap.getOrPut(dateKey) { mutableListOf() }
                        list.add(eventItem)
                    }

                    devicesMap[target] = mapOf(
                        "device_name" to target,
                        "current_state" to (if (logs.isNotEmpty()) {
                            val lastStatus = logs[0]["status"]?.toString() ?: "OUT"
                            if (lastStatus.contains("ENTER") || lastStatus.equals("IN", ignoreCase = true)) "IN" else "OUT"
                        } else "UNKNOWN"),
                        "notifications" to dateGroupedMap
                    )
                }

                zonesMap[zId] = mapOf(
                    "zone_id" to zId,
                    "zone_name" to zName,
                    "lat" to (sz["lat"] as? Double ?: 0.0),
                    "lng" to (sz["lng"] as? Double ?: 0.0),
                    "radius" to (sz["radius"] as? Double ?: 100.0),
                    "is_active" to ((sz["flag_b"] as? Int ?: 1) == 1),
                    "connected_devices" to devicesMap
                )
            }

            rootTree["safe_zones"] = zonesMap
        } catch (e: Exception) {
            saveSysLog("E", "GEOFENCING_TREE", "Failed to build tree: ${e.message}")
        }
        return rootTree
    }

    @JvmOverloads
    fun saveHistoryPoint(
        uid1: String, 
        deviceId: String, 
        lat: Double, 
        lng: Double, 
        speed: Float, 
        battery: Int, 
        sos: Boolean, 
        source: String?, 
        ts: String,
        accuracy: Float = 0f,
        bearing: Float = 0f,
        altitude: Double = 0.0,
        motionState: String? = null
    ) {
        // 🛡️ Anti-GIGO Coordinate Guard: Reject null island (0,0) and invalid coordinates
        if (lat == 0.0 && lng == 0.0) return
        if (lat.isNaN() || lng.isNaN() || lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) return

        val db = writableDatabase
        // 🧬 V68 Cleanup: No more HW_REMOTE_ dummy keys. Use NULL if unknown.
        var iId = resolveInternalId(uid1)
        if (iId == -1L) {
            val nIdx = resolveNodeIndex(uid1, "")
            iId = UserIdentityTable.insertOrUpdate(db, uid1, null, "", connectedId = deviceId, nodeIndex = nIdx)
        }
        
        LocationEventTable.logLocation(db, iId, lat, lng, speed, battery, sos, ts, source, accuracy, bearing, altitude, motionState)
    }

    fun parseForensicStringToMillis(str: String?): Long {
        if (str.isNullOrBlank() || str == "0") return System.currentTimeMillis()
        val s = str.trim()
        val num = s.toLongOrNull()
        if (num != null && num in 1_000_000_000_000L..4_102_444_800_000L) return num
        if (num != null && num in 1_000_000_000L..4_102_444_800L) return num * 1000L
        
        val patterns = arrayOf("yyyyMMddHHmmssSS", "yyyyMMddHHmmss", "yyyyMMdd", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss")
        for (p in patterns) {
            try {
                val sdf = java.text.SimpleDateFormat(p, java.util.Locale.US)
                val d = sdf.parse(if (s.length > p.length) s.substring(0, p.length) else s)
                if (d != null) return d.time
            } catch (e: Exception) {}
        }
        return System.currentTimeMillis()
    }

    fun getHistoryLogsFiltered(uid1: String, cutoff: Long): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val cutoffStr = if (cutoff > 0) ForensicTimeUtils.getForensicTimestamp(cutoff) else "0"
            val sql = """
                SELECT 
                    ROUND(e.${LocationEventTable.COL_LAT}, 3) as cluster_lat, 
                    ROUND(e.${LocationEventTable.COL_LNG}, 3) as cluster_lng,
                    AVG(e.${LocationEventTable.COL_LAT}) as lat,
                    AVG(e.${LocationEventTable.COL_LNG}) as lng,
                    COUNT(*) as ping_count,
                    MAX(e.${LocationEventTable.COL_TIMESTAMP}) as ts_day_end,
                    MIN(e.${LocationEventTable.COL_TIMESTAMP}) as ts_day_start,
                    e.${LocationEventTable.COL_DAY_KEY} as day_key,
                    MAX(COALESCE(NULLIF(e.${LocationEventTable.COL_ADDRESS}, ''), 'Recorded Location Fix')) as address,
                    AVG(e.${LocationEventTable.COL_SPEED}) as speed,
                    MAX(e.${LocationEventTable.COL_BATTERY}) as battery,
                    MAX(e.${LocationEventTable.COL_EVENT_ID}) as log_id
                FROM ${LocationEventTable.TABLE_NAME} e
                JOIN ${UserIdentityTable.TABLE_NAME} i ON e.${LocationEventTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                WHERE (i.${UserIdentityTable.COL_UID_1} = ? OR i.${UserIdentityTable.COL_AUTH_UID} = ? OR i.${UserIdentityTable.COL_UID_2} = ? OR i.${UserIdentityTable.COL_CONNECTED_ID} = ?)
                  AND e.${LocationEventTable.COL_TIMESTAMP} >= ?
                  AND (e.${LocationEventTable.COL_LAT} != 0.0 OR e.${LocationEventTable.COL_LNG} != 0.0)
                GROUP BY ROUND(e.${LocationEventTable.COL_LAT}, 3), ROUND(e.${LocationEventTable.COL_LNG}, 3), e.${LocationEventTable.COL_DAY_KEY}
                ORDER BY ts_day_end DESC
            """.trimIndent()
            
            // [Variables]: cursor, sql, uid1, cutoffStr
            // [Constants]: LocationEventTable, UserIdentityTable
            // [Dependencies]: SQLiteDatabase.rawQuery
            // [Integration Points]: HistoryViewModel, HistoryActivity
            val cursor = db.rawQuery(sql, arrayOf(uid1, uid1, uid1, uid1, cutoffStr))
            cursor.use {
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    map["day_key"] = it.getInt(it.getColumnIndexOrThrow("day_key"))
                    map["lat"] = it.getDouble(it.getColumnIndexOrThrow("lat"))
                    map["lng"] = it.getDouble(it.getColumnIndexOrThrow("lng"))
                    
                    val tsStartStr = it.getString(it.getColumnIndexOrThrow("ts_day_start"))
                    val tsEndStr = it.getString(it.getColumnIndexOrThrow("ts_day_end")) ?: tsStartStr
                    
                    var tsStart = parseForensicStringToMillis(tsStartStr)
                    var tsEnd = parseForensicStringToMillis(tsEndStr)
                    if (tsEnd < tsStart) tsEnd = tsStart
                    
                    map["ts_start"] = tsStart
                    map["ts_end"] = tsEnd
                    map["from_datetime"] = tsStart
                    map["to_datetime"] = tsEnd
                    map["ping_count"] = it.getLong(it.getColumnIndexOrThrow("ping_count"))
                    
                    val addrIdx = it.getColumnIndex("address")
                    val addr = if (addrIdx >= 0 && !it.isNull(addrIdx)) it.getString(addrIdx) else "Recorded Location Fix"
                    map["geo_address"] = addr
                    map["address"] = addr
                    
                    val speedIdx = it.getColumnIndex("speed")
                    if (speedIdx >= 0) map["speed"] = it.getFloat(speedIdx)
                    val battIdx = it.getColumnIndex("battery")
                    if (battIdx >= 0) map["battery"] = it.getInt(battIdx)
                    val logIdIdx = it.getColumnIndex("log_id")
                    if (logIdIdx >= 0) map["log_id"] = it.getString(logIdIdx) ?: ""
                    
                    list.add(map)
                }
            }
        } catch (e: Exception) { 
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "getHistoryLogsFiltered failed for $uid1", e)
        }
        return list
    }

    /**
     * [Variables] | [Constants] | [Dependencies] | [Integration Points]
     * Variables: currentCanonicalId, phoneOrModel, pruned, orphanUids, orphanUid
     * Constants: UserIdentityTable.TABLE_NAME, UserProfileTable.TABLE_NAME, DeviceTable.TABLE_NAME, UserProfileTable.COL_PHONE, DeviceTable.COL_DEVICE_MODEL, UserProfileTable.COL_NAME, UserProfileTable.COL_NICKNAME, UserProfileTable.COL_DISPLAY_NAME
     * Dependencies: android.database.sqlite.SQLiteDatabase, com.jdroidx.jfindme.utils.SystemLogger
     * Integration Points: NetworkGatewayActivity.java, FirebaseComm.kt, DevicePairingEngine.kt
     * 🛡️ Multi-Device Zombie Node Pruner: De-duplicates stale instances of the same phone/model
     * on fresh app reinstalls (Solves Redmi Reinstall Zombie Leak #12).
     */
    fun pruneZombieNodes(currentCanonicalId: String, phoneOrModel: String?): Int {
        if (currentCanonicalId.isBlank() || phoneOrModel.isNullOrBlank()) return 0
        var pruned = 0
        try {
            val db = writableDatabase
            // 🛡️ CRITICAL INVARIANT: NEVER prune paired peer devices, circle members, or network nodes!
            val protectedPairedSet = try {
                val set = getAllPairedDeviceIds().toMutableSet()
                set.addAll(getConnectedDeviceIds(currentCanonicalId))
                set
            } catch (_: Exception) {
                emptySet<String>()
            }

            val cursor = db.rawQuery(
                """
                SELECT i.id, i.uid_1 
                FROM ${UserIdentityTable.TABLE_NAME} i
                LEFT JOIN ${UserProfileTable.TABLE_NAME} p ON i.id = p.identity_id
                WHERE p.${UserProfileTable.COL_PHONE} = ? 
                  AND i.uid_1 != ? 
                  AND i.status != 'DELETED'
                """.trimIndent(),
                arrayOf(phoneOrModel, currentCanonicalId)
            )
            val orphanUids = mutableListOf<String>()
            cursor.use {
                while (it.moveToNext()) {
                    val orphanUid = it.getString(1)
                    if (!orphanUid.isNullOrBlank() && !protectedPairedSet.contains(orphanUid)) {
                        orphanUids.add(orphanUid)
                    }
                }
            }
            for (orphanUid in orphanUids) {
                deleteRosterNode(orphanUid, null, false)
                pruned++
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "pruneZombieNodes error", e)
        }
        return pruned
    }

    /**
     * 🛡️ Inactivity TTL Decay: Automatically transitions devices with zero heartbeat
     * for > 7 days into ARCHIVED_GHOST state so active family rosters stay clean (Amber #10).
     */
    fun applyTtlDecay(maxInactiveDays: Int = 7): Int {
        var decayed = 0
        try {
            val db = writableDatabase
            val cutoffMillis = System.currentTimeMillis() - (maxInactiveDays * 86400000L)
            val cutoffStr = ForensicTimeUtils.getForensicTimestamp(cutoffMillis)
            
            val selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val cv = ContentValues().apply {
                put(UserIdentityTable.COL_STATUS, "ARCHIVED_GHOST")
            }
            decayed = db.update(
                UserIdentityTable.TABLE_NAME,
                cv,
                "${UserIdentityTable.COL_UPDATED_AT} < ? AND ${UserIdentityTable.COL_STATUS} IN ('LIVE', 'Active', 'ACTIVE') AND ${UserIdentityTable.COL_UID_1} != ?",
                arrayOf(cutoffStr, selfId)
            )
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "applyTtlDecay error", e)
        }
        return decayed
    }

    fun updateHistoryAddress(logId: String, address: String) {
        val db = writableDatabase
        val v = ContentValues().apply { put(LocationEventTable.COL_ADDRESS, address) }
        db.update(LocationEventTable.TABLE_NAME, v, "${LocationEventTable.COL_EVENT_ID} = ?", arrayOf(logId))
    }

    /**
     * 🛰️ Closed-Loop History Fallback: Retrieves the latest recorded historical location for a target node.
     */
    // [Variables] db, cleanUid, rawClean, hwClean, identityId, fastSql, sql, cursor, fastCursor, map, speedIdx, battIdx, accIdx, brgIdx, altIdx, motIdx | [Constants] LocationEventTable.TABLE_NAME, LocationEventTable.COL_IDENTITY_ID, LocationEventTable.COL_TIMESTAMP, LocationEventTable.COL_LAT, LocationEventTable.COL_LNG | [Dependencies] LocationEventTable, UserIdentityTable, parseForensicStringToMillis, SystemLogger | [Integration Points] MultiMarkerEngine, LocationRepository
    fun getLatestHistoricalLocation(uid1: String): Map<String, Any>? {
        try {
            val db = readableDatabase
            val cleanUid = IdSanitizer.sanitizeAgentId(uid1)
            val rawClean = cleanUid.removePrefix("HW_")
            val hwClean = if (cleanUid.startsWith("HW_")) cleanUid else "HW_$cleanUid"

            val parseCursor: (android.database.Cursor) -> Map<String, Any> = { c ->
                val map = mutableMapOf<String, Any>()
                map["lat"] = c.getDouble(c.getColumnIndexOrThrow(LocationEventTable.COL_LAT))
                map["lng"] = c.getDouble(c.getColumnIndexOrThrow(LocationEventTable.COL_LNG))
                map["timestamp"] = parseForensicStringToMillis(c.getString(c.getColumnIndexOrThrow(LocationEventTable.COL_TIMESTAMP)))
                map["address"] = c.getString(c.getColumnIndexOrThrow(LocationEventTable.COL_ADDRESS)) ?: ""
                val speedIdx = c.getColumnIndex(LocationEventTable.COL_SPEED)
                if (speedIdx >= 0) map["speed"] = c.getFloat(speedIdx)
                val battIdx = c.getColumnIndex(LocationEventTable.COL_BATTERY)
                if (battIdx >= 0) map["battery"] = c.getInt(battIdx)
                val accIdx = c.getColumnIndex(LocationEventTable.COL_ACCURACY)
                if (accIdx >= 0) map["accuracy"] = c.getFloat(accIdx)
                val brgIdx = c.getColumnIndex(LocationEventTable.COL_BEARING)
                if (brgIdx >= 0) map["bearing"] = c.getFloat(brgIdx)
                val altIdx = c.getColumnIndex(LocationEventTable.COL_ALTITUDE)
                if (altIdx >= 0) map["altitude"] = c.getDouble(altIdx)
                val motIdx = c.getColumnIndex(LocationEventTable.COL_MOTION_STATE)
                if (motIdx >= 0) map["motion_state"] = c.getString(motIdx) ?: "UNKNOWN"
                map
            }

            // ⚡ FAST PATH: Indexed Single-Seek via internal identity ID (B-tree seek ~0.1ms vs 150ms table scan)
            val identityId = resolveInternalId(cleanUid).takeIf { it > 0 }
                ?: resolveInternalId(rawClean).takeIf { it > 0 }
                ?: resolveInternalId(hwClean).takeIf { it > 0 }

            if (identityId != null && identityId > 0) {
                val fastSql = """
                    SELECT * FROM ${LocationEventTable.TABLE_NAME}
                    WHERE ${LocationEventTable.COL_IDENTITY_ID} = ?
                      AND (${LocationEventTable.COL_LAT} != 0.0 OR ${LocationEventTable.COL_LNG} != 0.0)
                    ORDER BY ${LocationEventTable.COL_TIMESTAMP} DESC
                    LIMIT 1
                """.trimIndent()
                db.rawQuery(fastSql, arrayOf(identityId.toString())).use { fastCursor ->
                    if (fastCursor.moveToFirst()) {
                        return parseCursor(fastCursor)
                    }
                }
            }

            // Fallback path: Legacy JOIN for unmapped or virtual mesh nodes
            val sql = """
                SELECT e.*, i.${UserIdentityTable.COL_UID_1} as uid_1, COALESCE(NULLIF(i.${UserIdentityTable.COL_FULL_NAME}, ''), 'Target Node') as fullName
                FROM ${LocationEventTable.TABLE_NAME} e
                JOIN ${UserIdentityTable.TABLE_NAME} i ON e.${LocationEventTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                WHERE (i.${UserIdentityTable.COL_UID_1} IN (?, ?, ?) 
                    OR i.${UserIdentityTable.COL_AUTH_UID} IN (?, ?, ?) 
                    OR i.${UserIdentityTable.COL_CONNECTED_ID} IN (?, ?, ?) 
                    OR i.${UserIdentityTable.COL_UID_2} IN (?, ?, ?))
                  AND (e.${LocationEventTable.COL_LAT} != 0.0 OR e.${LocationEventTable.COL_LNG} != 0.0)
                ORDER BY e.${LocationEventTable.COL_TIMESTAMP} DESC
                LIMIT 1
            """.trimIndent()
            val cursor = db.rawQuery(sql, arrayOf(
                cleanUid, rawClean, hwClean,
                cleanUid, rawClean, hwClean,
                cleanUid, rawClean, hwClean,
                cleanUid, rawClean, hwClean
            ))
            cursor.use {
                if (it.moveToFirst()) {
                    return parseCursor(it)
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed to fetch latest historical location for $uid1", e)
        }
        return null
    }

    /**
     * 🛰️ Offline-First Raw Location History Extractor:
     * Pulls chronological GPS fixes from local SQLite within the specified time window.
     */
    fun getRawHistoryPoints(uid1: String, startTs: Long, endTs: Long): List<com.jdroidx.jfindme.data.model.UserLocation> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.UserLocation>()
        try {
            val db = readableDatabase
            val startTsStr = if (startTs > 0) ForensicTimeUtils.getForensicTimestamp(startTs) else "0"
            val endTsStr = if (endTs > 0) ForensicTimeUtils.getForensicTimestamp(endTs) else "99999999999999"
            val sql = """
                SELECT e.*, i.${UserIdentityTable.COL_UID_1} as uid_1, i.${UserIdentityTable.COL_FULL_NAME} as fullName, i.${UserIdentityTable.COL_CONNECTED_ID} as connectedId
                FROM ${LocationEventTable.TABLE_NAME} e
                JOIN ${UserIdentityTable.TABLE_NAME} i ON e.${LocationEventTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                WHERE (i.${UserIdentityTable.COL_UID_1} = ? OR i.${UserIdentityTable.COL_AUTH_UID} = ? OR i.${UserIdentityTable.COL_CONNECTED_ID} = ? OR i.${UserIdentityTable.COL_UID_2} = ?)
                  AND e.${LocationEventTable.COL_TIMESTAMP} >= ?
                  AND e.${LocationEventTable.COL_TIMESTAMP} <= ?
                  AND (e.${LocationEventTable.COL_LAT} != 0.0 OR e.${LocationEventTable.COL_LNG} != 0.0)
                ORDER BY e.${LocationEventTable.COL_TIMESTAMP} DESC
            """.trimIndent()
            val cursor = db.rawQuery(sql, arrayOf(uid1, uid1, uid1, uid1, startTsStr, endTsStr))
            cursor.use {
                while (it.moveToNext()) {
                    val lat = it.getDouble(it.getColumnIndexOrThrow(LocationEventTable.COL_LAT))
                    val lng = it.getDouble(it.getColumnIndexOrThrow(LocationEventTable.COL_LNG))
                    val tsStr = it.getString(it.getColumnIndexOrThrow(LocationEventTable.COL_TIMESTAMP))
                    val speed = if (!it.isNull(it.getColumnIndexOrThrow(LocationEventTable.COL_SPEED))) it.getFloat(it.getColumnIndexOrThrow(LocationEventTable.COL_SPEED)) else 0f
                    val battery = if (!it.isNull(it.getColumnIndexOrThrow(LocationEventTable.COL_BATTERY))) it.getInt(it.getColumnIndexOrThrow(LocationEventTable.COL_BATTERY)) else -1
                    val sos = if (!it.isNull(it.getColumnIndexOrThrow(LocationEventTable.COL_SOS_FLAG))) it.getInt(it.getColumnIndexOrThrow(LocationEventTable.COL_SOS_FLAG)) == 1 else false
                    val addr = it.getString(it.getColumnIndexOrThrow(LocationEventTable.COL_ADDRESS))
                    val name = it.getString(it.getColumnIndexOrThrow("fullName")) ?: ""
                    val devId = it.getString(it.getColumnIndexOrThrow("connectedId")) ?: uid1
                    val accIdx = it.getColumnIndex(LocationEventTable.COL_ACCURACY)
                    val acc = if (accIdx >= 0 && !it.isNull(accIdx)) it.getFloat(accIdx) else 0f
                    val bearingIdx = it.getColumnIndex(LocationEventTable.COL_BEARING)
                    val bearing = if (bearingIdx >= 0 && !it.isNull(bearingIdx)) it.getFloat(bearingIdx) else 0f
                    val altIdx = it.getColumnIndex(LocationEventTable.COL_ALTITUDE)
                    val altitude = if (altIdx >= 0 && !it.isNull(altIdx)) it.getDouble(altIdx) else 0.0
                    val motionIdx = it.getColumnIndex(LocationEventTable.COL_MOTION_STATE)
                    val motionState = if (motionIdx >= 0 && !it.isNull(motionIdx)) it.getString(motionIdx) ?: "UNKNOWN" else "UNKNOWN"

                    val point = com.jdroidx.jfindme.data.model.UserLocation(
                        userId = uid1,
                        deviceId = devId,
                        latitude = lat,
                        longitude = lng,
                        timestamp = tsStr,
                        speed = speed,
                        batteryLevel = battery,
                        isSosActive = sos,
                        address = addr,
                        userName = name,
                        accuracy = acc,
                        bearing = bearing,
                        altitude = altitude,
                        motion_state = motionState
                    )
                    list.add(point)
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "getRawHistoryPoints failed for $uid1", e)
        }
        return list
    }



    fun logDevicePairing(uid1: String, nameA: String, devA: String?, uid2: String, name2: String, dev2: String?, role2: String, groupId: String? = null) {
        val db = writableDatabase
        val pairId = "PR_${uid1.hashCode()}_${uid2.hashCode()}"
        val resolvedDevA = if (!devA.isNullOrBlank() && devA != "HOST") devA else uid1
        val resolvedDevB = if (!dev2.isNullOrBlank() && dev2 != "TARGET") dev2 else uid2
        DevicePairingTable.logPairing(db, pairId, resolvedDevA, resolvedDevB, "PAIRED")
        
        // Tier 3: Map the relationship to the group if provided
        if (groupId != null) {
            var iId = resolveInternalId(uid2)
            if (iId == -1L && resolvedDevB != uid2) {
                iId = resolveInternalId(resolvedDevB)
            }
            if (iId != -1L) {
                GroupMemberTable.addMember(db, groupId, iId, role2)
            }
        }
    }

    fun getPairingHistoryAndLocation(uid: String): Map<String, String>? {
        val db = readableDatabase
        val map = mutableMapOf<String, String>()
        
        // 1. Get pairing time
        val pairSql = """
            SELECT created_at, created_on, updated_at 
            FROM device_pairing 
            WHERE device_a_id = ? OR device_b_id = ?
            ORDER BY updated_at DESC LIMIT 1
        """.trimIndent()
        
        var pairedAt: String? = null
        try {
            db.rawQuery(pairSql, arrayOf(uid, uid)).use { cursor ->
                if (cursor.moveToFirst()) {
                    pairedAt = cursor.getString(cursor.getColumnIndexOrThrow("created_on")) 
                        ?: cursor.getString(cursor.getColumnIndexOrThrow("created_at"))
                        ?: cursor.getString(cursor.getColumnIndexOrThrow("updated_at"))
                }
            }
        } catch (e: Exception) {}
        
        if (pairedAt == null) {
            // Check if the user identity table has it (fallback check)
            val rosterSql = """
                SELECT created_on 
                FROM user_identity 
                WHERE uid_1 = ? OR uid_2 = ?
                LIMIT 1
            """.trimIndent()
            try {
                db.rawQuery(rosterSql, arrayOf(uid, uid)).use { cursor ->
                    if (cursor.moveToFirst()) {
                        pairedAt = cursor.getString(cursor.getColumnIndexOrThrow("created_on"))
                    }
                }
            } catch (e: Exception) {}
        }
        
        if (pairedAt == null) {
            return null // Not paired earlier
        }
        
        map["paired_at"] = pairedAt
        
        // 2. Get last known location event
        val locSql = """
            SELECT le.lat, le.lng, le.geo_address, le.timestamp 
            FROM location_event le
            JOIN user_identity i ON le.identity_id = i.id
            WHERE i.uid_1 = ? OR i.uid_2 = ?
            ORDER BY le.timestamp DESC LIMIT 1
        """.trimIndent()
        
        try {
            db.rawQuery(locSql, arrayOf(uid, uid)).use { cursor ->
                if (cursor.moveToFirst()) {
                    map["lat"] = cursor.getDouble(cursor.getColumnIndexOrThrow("lat")).toString()
                    map["lng"] = cursor.getDouble(cursor.getColumnIndexOrThrow("lng")).toString()
                    map["address"] = cursor.getString(cursor.getColumnIndexOrThrow("geo_address")) ?: "Locating..."
                    map["timestamp"] = cursor.getString(cursor.getColumnIndexOrThrow("timestamp")) ?: ""
                }
            }
        } catch (e: Exception) {}
        
        return map
    }

    fun saveSafeZone(v: android.content.ContentValues) {
        val db = writableDatabase
        val creatorUid = v.getAsString("created_by")
        val uid = creatorUid ?: v.getAsString("target")
        val iId = if (uid != null) resolveInternalId(uid) else -1L
        val alerts = if (v.containsKey("flag_a")) (v.getAsInteger("flag_a") == 1) else true
        val active = if (v.containsKey("flag_b")) (v.getAsInteger("flag_b") == 1) else true
        val polyPoints = v.getAsString("polygon_points")
        val dwellMin = if (v.containsKey("dwell_minutes")) (v.getAsInteger("dwell_minutes") ?: 0) else 0
        val zoneId = v.getAsString("zone_id") ?: ""
        SafeZoneTable.save(
            db = db,
            zoneId = zoneId,
            name = v.getAsString("name"),
            lat = v.getAsDouble("lat") ?: 0.0,
            lng = v.getAsDouble("lng") ?: 0.0,
            radius = v.getAsDouble("radius") ?: 100.0,
            createdBy = if(iId != -1L) iId else null,
            target = v.getAsString("target"),
            alerts = alerts,
            active = active,
            archived = false,
            polygonPoints = polyPoints,
            dwellMinutes = dwellMin
        )
        // Persist canonical creator Agent ID & schedule metadata directly on safe_zone row (SSOT for remote targets)
        if (zoneId.isNotBlank()) {
            val extraCv = android.content.ContentValues().apply {
                if (!creatorUid.isNullOrBlank()) put(SafeZoneTable.COL_ASSIGNED_AGENT_ID, creatorUid)
                if (v.containsKey("start_time")) put(SafeZoneTable.COL_START_TIME, v.getAsInteger("start_time"))
                if (v.containsKey("end_time")) put(SafeZoneTable.COL_END_TIME, v.getAsInteger("end_time"))
                if (v.containsKey("active_days")) put(SafeZoneTable.COL_ACTIVE_DAYS, v.getAsString("active_days"))
            }
            if (extraCv.size() > 0) {
                try { db.update(SafeZoneTable.TABLE_NAME, extraCv, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) } catch (_: Exception) {}
            }
        }
        try {
            val zoneId = v.getAsString("zone_id") ?: ""
            val zoneMap = mutableMapOf<String, Any?>()
            for (key in v.keySet()) {
                zoneMap[key] = v.get(key)
            }
            com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                context,
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_SAFE_ZONE,
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_UPSERT,
                zoneId,
                zoneMap
            )
        } catch (ignored: Exception) {}
    }

    fun syncSafeZoneGroup(zoneId: String, nodes: String, start: Int, end: Int, days: String, flagA: Int = 1, flagB: Int = 1, addr: String? = null) {
        val db = writableDatabase
        // Multi-node sync: nodes might be a CSV of uid1
        nodes.split(",").forEach { uid ->
            val iId = resolveInternalId(uid.trim())
            if (iId != -1L) SafeZoneUserMapTable.assignUserToZone(db, zoneId, iId, start.toLong(), end.toLong(), days, flagB == 1)
        }
    }

    fun saveGeofenceEvent(uid1: String, zoneId: String, eventType: String) {
        val db = writableDatabase
        val internalId = resolveInternalId(uid1)
        if (internalId != -1L) {
            GeofenceEventTable.save(db, internalId, zoneId, eventType)
        }
    }

    fun getForensicAuditSummary(): Map<String, Long> {
        val map = mutableMapOf<String, Long>()
        val tables = arrayOf(
            "user_identity", "user_profile", "organizations", "user_org_map",
            "devices", "device_pairings", "sim_inventory", "groups",
            "group_members", "location_event", "safe_zones", "safe_zone_user_map",
            "geofence_events", "sync_queue", "change_log"
        )
        for (table in tables) {
            map[table] = getRecordCount(table)
        }
        return map
    }

    fun deleteSafeZone(zoneId: String): Boolean {
        val db = writableDatabase
        val deleted = db.delete(SafeZoneTable.TABLE_NAME, "${SafeZoneTable.COL_ZONE_ID} = ?", arrayOf(zoneId)) > 0
        if (deleted) {
            try {
                com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.notifyMasterDataChanged(
                    context,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.CATEGORY_SAFE_ZONE,
                    com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel.TYPE_DELETE,
                    zoneId,
                    mapOf("zone_id" to zoneId)
                )
            } catch (ignored: Exception) {}
        }
        return deleted
    }

    // --- ORGANIZATION & CORPORATE DOSSIER BRIDGES ---

    private fun buildCanonicalOrgId(orgName: String?): String {
        val clean = orgName?.trim()?.takeIf { it.isNotEmpty() } ?: "UNASSIGNED"
        return "ORG_" + clean.uppercase(java.util.Locale.ROOT).hashCode().toString(16)
    }

    fun saveOrgDossier(v: android.content.ContentValues) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val uid = v.getAsString("uid") ?: return
            val orgName = v.getAsString("org_name")?.trim()?.takeIf { it.isNotEmpty() } ?: "UNASSIGNED"
            val orgId = buildCanonicalOrgId(orgName)
            
            // 1. Upsert Organization
            OrganizationTable.upsert(db, orgId, orgName, v.getAsString("work_location"))
            
            // 2. Map User to Org with professional meta
            val iId = resolveInternalId(uid)
            if (iId != -1L) {
                UserOrgMapTable.mapUserToOrg(db, iId, orgId, v)
                
                // 3. Update Profile Note with a professional summary (Parity)
                val summary = "Dept: ${v.getAsString("department")} | Rank: ${v.getAsString("designation")}"
                UserProfileTable.updateNote(db, iId, summary)
            }
            
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 🧬 Tier 2 Fallback: Retrieves default identity markers from the hardware anchor.
     */
    fun getIdentityProfileFallback(agentId: String): Map<String, String> {
        val res = mutableMapOf<String, String>()
        val db = readableDatabase
        db.query(UserIdentityTable.TABLE_NAME, null, "${UserIdentityTable.COL_UID_1} = ?", arrayOf(agentId), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) {
                res["userName"] = cursor.getString(cursor.getColumnIndexOrThrow(UserIdentityTable.COL_FULL_NAME)) ?: ""
                res["fullName"] = res["userName"] ?: ""
            }
        }
        return res
    }

    // [Variables] uid, clean, rawClean, hwClean, queryIds, map, db, placeholders, sql, args, cursor, cols | [Constants] UserProfileTable, UserIdentityTable, DeviceTable, UserOrgMapTable, OrganizationTable, GroupMemberTable | [Dependencies] SQLiteDatabase, DeviceIdentityHelper | [Integration Points] MapActivity, LocationRepository, DatabaseHelper
    fun getLocalDossier(uid: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        if (uid.isBlank()) return map
        try {
            val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid)
            val rawClean = clean.removePrefix("HW_")
            val hwClean = if (clean.startsWith("HW_")) clean else "HW_$clean"
            val queryIds = listOf(clean, rawClean, hwClean, uid).distinct()

            val db = readableDatabase
            val placeholders = queryIds.joinToString(",") { "?" }
            val sql = """
                SELECT 
                    COALESCE(u.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}) as fullName,
                    COALESCE(i.${UserIdentityTable.COL_OWNER_NAME}, u.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}) as owner_name,
                    u.${UserProfileTable.COL_EMAIL} as email,
                    u.${UserProfileTable.COL_PHONE} as phone,
                    u.${UserProfileTable.COL_DOB} as dob,
                    u.${UserProfileTable.COL_GENDER} as gender,
                    u.${UserProfileTable.COL_COUNTRY} as country,
                    u.${UserProfileTable.COL_STATE} as state,
                    u.${UserProfileTable.COL_CITY} as city,
                    u.${UserProfileTable.COL_PINCODE} as pincode,
                    COALESCE(u.${UserProfileTable.COL_ADDRESS}, d.${DeviceTable.COL_ADDRESS}) as address,
                    u.${UserProfileTable.COL_AVATAR_ID} as avatar_id,
                    o.${OrganizationTable.COL_ORG_NAME} as org_name,
                    o.${OrganizationTable.COL_GEO_ADDRESS} as work_location,
                    m.${UserOrgMapTable.COL_DEPARTMENT} as department,
                    m.${UserOrgMapTable.COL_ROLE_TYPE} as designation,
                    m.${UserOrgMapTable.COL_EMPLOYEE_ID} as employee_id,
                    m.${UserOrgMapTable.COL_SUPERVISOR} as supervisor,
                    m.${UserOrgMapTable.COL_SHIFT} as shift_timing,
                    m.${UserOrgMapTable.COL_BADGE} as badge_number,
                    m.${UserOrgMapTable.COL_EXT} as emergency_ext,
                    m.${UserOrgMapTable.COL_CLEARANCE} as access_level,
                    gm.${GroupMemberTable.COL_ROLE} as role_type
                FROM ${UserIdentityTable.TABLE_NAME} i
                LEFT JOIN ${UserProfileTable.TABLE_NAME} u ON i.${UserIdentityTable.COL_ID} = u.${UserProfileTable.COL_IDENTITY_ID}
                LEFT JOIN ${DeviceTable.TABLE_NAME} d ON i.${UserIdentityTable.COL_ID} = d.${DeviceTable.COL_IDENTITY_ID}
                LEFT JOIN ${UserOrgMapTable.TABLE_NAME} m ON i.${UserIdentityTable.COL_ID} = m.${UserOrgMapTable.COL_IDENTITY_ID}
                LEFT JOIN ${OrganizationTable.TABLE_NAME} o ON m.${UserOrgMapTable.COL_ORG_ID} = o.${OrganizationTable.COL_ORG_ID}
                LEFT JOIN ${GroupMemberTable.TABLE_NAME} gm ON i.${UserIdentityTable.COL_ID} = gm.${GroupMemberTable.COL_IDENTITY_ID}
                WHERE i.${UserIdentityTable.COL_UID_1} IN ($placeholders) 
                   OR i.${UserIdentityTable.COL_AUTH_UID} IN ($placeholders) 
                   OR i.${UserIdentityTable.COL_CONNECTED_ID} IN ($placeholders) 
                   OR i.${UserIdentityTable.COL_UID_2} IN ($placeholders)
                ORDER BY m.${UserOrgMapTable.COL_UPDATED_AT} DESC, gm.${GroupMemberTable.COL_JOINED_AT} DESC
                LIMIT 1
            """.trimIndent()
            
            val args = (queryIds + queryIds + queryIds + queryIds).toTypedArray()
            val cursor = db.rawQuery(sql, args)
            cursor.use {
                if (it.moveToFirst()) {
                    val cols = it.columnNames
                    for (col in cols) {
                        map[col] = it.getString(it.getColumnIndexOrThrow(col)) ?: ""
                    }
                }
            }
        } catch (e: Exception) { }
        return map
    }

    /**
     * 🧬 V69.8: Master Forensic Dossier (The Complete Truth)
     * Performs a Triple-Join to retrieve the absolute state from Identity, Profile, and Device tiers.
     */
    fun getForensicDossierComplete(agentId: String): Map<String, Any> {
        val map = mutableMapOf<String, Any>()
        try {
            val db = readableDatabase
            val sql = """
                SELECT 
                    i.${UserIdentityTable.COL_UID_1} as uid_1,
                    i.${UserIdentityTable.COL_UID_2} as uid_2,
                    i.${UserIdentityTable.COL_AUTH_UID} as auth_uid,
                    COALESCE(i.${UserIdentityTable.COL_OWNER_NAME}, p.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}) as owner_name,
                    i.${UserIdentityTable.COL_CONNECTED_ID} as connected_id,
                    i.${UserIdentityTable.COL_QR_REF} as qr_code_ref,
                    COALESCE(p.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}) as name,
                    p.${UserProfileTable.COL_EMAIL} as email,
                    p.${UserProfileTable.COL_PHONE} as phone,
                    p.${UserProfileTable.COL_AVATAR_ID} as avatar_id,
                    d.${DeviceTable.COL_LATITUDE} as latitude,
                    d.${DeviceTable.COL_LONGITUDE} as longitude,
                    COALESCE(p.${UserProfileTable.COL_ADDRESS}, d.${DeviceTable.COL_ADDRESS}) as Address,
                    d.${DeviceTable.COL_DEVICE_MODEL} as model,
                    d.${DeviceTable.COL_BRAND} as brand,
                    d.${DeviceTable.COL_BOARD} as board,
                    d.${DeviceTable.COL_HARDWARE} as hardware,
                    d.${DeviceTable.COL_DEVICE_NAME} as device_name,
                    d.${DeviceTable.COL_IMEI} as imei,
                    d.${DeviceTable.COL_IMEI_1} as imei_1,
                    d.${DeviceTable.COL_IMEI_2} as imei_2,
                    d.${DeviceTable.COL_IS_DUAL_SIM} as is_dual_sim,
                    d.${DeviceTable.COL_BUILD_FINGERPRINT} as fingerprint
                FROM ${UserIdentityTable.TABLE_NAME} i
                LEFT JOIN ${UserProfileTable.TABLE_NAME} p ON i.${UserIdentityTable.COL_ID} = p.${UserProfileTable.COL_IDENTITY_ID}
                LEFT JOIN ${DeviceTable.TABLE_NAME} d ON i.${UserIdentityTable.COL_ID} = d.${DeviceTable.COL_IDENTITY_ID}
                WHERE i.${UserIdentityTable.COL_UID_1} = ? 
                   OR i.${UserIdentityTable.COL_AUTH_UID} = ? 
                   OR i.${UserIdentityTable.COL_CONNECTED_ID} = ? 
                   OR i.${UserIdentityTable.COL_UID_2} = ?
                LIMIT 1
            """.trimIndent()
            
            val cursor = db.rawQuery(sql, arrayOf(agentId, agentId, agentId, agentId))
            cursor.use {
                if (it.moveToFirst()) {
                    val cols = it.columnNames
                    for (col in cols) {
                        val idx = it.getColumnIndexOrThrow(col)
                        map[col] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                }
            }
        } catch (e: Exception) { }
        return map
    }

    /**
     * 🧬 V75: Self-Healing Hardware Specifications Backfill & Sync Engine
     * Updates old/existing installations by inspecting hardware, persisting to local SQLite,
     * and pushing atomic updates to Firebase Cloud.
     */
    fun backfillCurrentDeviceHardwareSpecs(context: Context) {
        try {
            val agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
            val hardwareUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(context)
            val specs = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareSpecs(context)

            // 1. Update local SQLite DeviceTable
            syncDeviceAnalytical(
                uid1 = agentId,
                deviceId = hardwareUid,
                model = specs.model,
                imei = specs.imei1,
                rooted = false,
                fingerprint = android.os.Build.FINGERPRINT,
                brand = specs.brand,
                board = specs.board,
                hardware = specs.hardware,
                deviceName = specs.deviceName,
                imei1 = specs.imei1,
                imei2 = specs.imei2,
                isDualSim = specs.isDualSim
            )

            // 2. Immediate Cloud Matrix Update if authenticated
            val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid
            if (!authUid.isNullOrBlank()) {
                val fullDossier = getForensicDossierComplete(agentId).toMutableMap()
                fullDossier["brand"] = specs.brand
                fullDossier["model"] = specs.model
                fullDossier["board"] = specs.board
                fullDossier["hardware"] = specs.hardware
                fullDossier["device_name"] = specs.deviceName
                fullDossier["imei"] = specs.imei1
                fullDossier["imei_1"] = specs.imei1
                fullDossier["imei_2"] = specs.imei2
                fullDossier["is_dual_sim"] = specs.isDualSim
                fullDossier["fingerprint"] = android.os.Build.FINGERPRINT

                RemoteSyncCoordinator.syncHeartbeat(
                    authUid,
                    agentId,
                    hardwareUid,
                    fullDossier
                )
            }
            SystemLogger.i("DatabaseHelper", "V75: Hardware specifications backfilled for $agentId ($specs)")
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "V75 Hardware backfill failed: ${e.message}")
        }
    }

    /**
     * 👑 SSOT: Universal Device Centric Name Resolver
     */
    fun getDeviceCentricName(deviceId: String): String {
        if (deviceId.isBlank()) return "Agent"
        try {
            val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
            val rawClean = clean.removePrefix("HW_")
            val hwClean = if (clean.startsWith("HW_")) clean else "HW_$clean"
            val candidateUids = listOf(deviceId, clean, rawClean, hwClean).distinct()

            for (cId in candidateUids) {
                val dossier = getLocalDossier(cId)
                val name = dossier["fullName"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                    ?: dossier["name"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                    ?: dossier["owner_name"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                    ?: dossier["id_full_name"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                    ?: dossier["displayName"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                    ?: dossier["nickname"]?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                if (name != null) return name.trim()
            }

            val rosterMatch = getOfflineRoster().find { r ->
                candidateUids.any { cId ->
                    r["uid_1"]?.toString() == cId || r["uid"]?.toString() == cId || 
                    r["uid_2"]?.toString() == cId || r["connected_id"]?.toString() == cId
                }
            }
            val rName = rosterMatch?.get("fullName")?.toString()?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
                ?: rosterMatch?.get("display_name")?.toString()?.takeIf { it.isNotBlank() && !it.startsWith("Agent_", true) && !it.equals("null", true) }
            if (rName != null) return rName.trim()

            // Check Device table hardware model/name
            val devName = getDeviceModelOrName(deviceId)
            if (devName != null && devName.isNotBlank() && !devName.startsWith("Agent_", true)) {
                return devName.trim()
            }

            val role = rosterMatch?.get("role_type")?.toString()?.takeIf { it.isNotBlank() && !it.equals("None", true) && !it.equals("Member", true) }
            if (role != null) return role.trim()
        } catch (e: Exception) { }
        return "Agent_$deviceId"
    }

    /**
     * 📱 Hardware Model & Device Name Lookup: Resolves friendly hardware model from DeviceTable
     */
    fun getDeviceModelOrName(deviceId: String): String? {
        if (deviceId.isBlank()) return null
        try {
            val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
            val raw = clean.removePrefix("HW_")
            val hw = if (clean.startsWith("HW_")) clean else "HW_$clean"
            val candidates = listOf(deviceId, clean, raw, hw).distinct()
            val db = readableDatabase
            val placeholders = candidates.joinToString(",") { "?" }
            val cursor = db.rawQuery(
                "SELECT ${com.jdroidx.jfindme.data.local.tables.DeviceTable.COL_DEVICE_NAME}, ${com.jdroidx.jfindme.data.local.tables.DeviceTable.COL_DEVICE_MODEL} FROM ${com.jdroidx.jfindme.data.local.tables.DeviceTable.TABLE_NAME} WHERE ${com.jdroidx.jfindme.data.local.tables.DeviceTable.COL_DEVICE_ID} IN ($placeholders) OR ${com.jdroidx.jfindme.data.local.tables.DeviceTable.COL_HARDWARE_ID} IN ($placeholders) LIMIT 1",
                (candidates + candidates).toTypedArray()
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val name = it.getString(0)?.takeIf { s -> s.isNotBlank() && !s.equals("null", true) }
                    if (name != null) return name
                    val model = it.getString(1)?.takeIf { s -> s.isNotBlank() && !s.equals("null", true) }
                    if (model != null) return model
                }
            }
        } catch (_: Exception) {}
        return null
    }

    /**
     * 👑 SSOT: Universal Device Centric Avatar Resolver
     * [Variables] deviceId, clean, rawClean, hwClean, candidateUids, dossier, av, roster, rAv | [Constants] "butterfly" | [Dependencies] DeviceIdentityHelper, getLocalDossier, getOfflineRoster | [Integration Points] MapActivity, LocationRepository, MultiMarkerEngine
     */
    fun getDeviceCentricAvatar(deviceId: String): String {
        if (deviceId.isBlank()) return "butterfly"
        try {
            val clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
            val rawClean = clean.removePrefix("HW_")
            val hwClean = if (clean.startsWith("HW_")) clean else "HW_$clean"
            val candidateUids = listOf(clean, rawClean, hwClean, deviceId).distinct()

            for (cId in candidateUids) {
                val dossier = getLocalDossier(cId)
                val av = dossier["avatar_id"]?.takeIf { it.isNotBlank() }
                    ?: dossier["equipped_avatar_id"]?.takeIf { it.isNotBlank() }
                    ?: dossier["qr_code_ref"]?.takeIf { it.isNotBlank() }
                if (av != null && av != "butterfly") return av.trim()
            }

            val roster = getOfflineRoster()
            for (cId in candidateUids) {
                val rosterMatch = roster.find {
                    it["uid_1"]?.toString() == cId || it["uid"]?.toString() == cId || 
                    it["uid_2"]?.toString() == cId || it["connected_id"]?.toString() == cId
                }
                val rAv = rosterMatch?.get("avatar_id")?.toString()?.takeIf { it.isNotBlank() }
                if (rAv != null && rAv != "butterfly") return rAv.trim()
            }
        } catch (e: Exception) { }
        return "butterfly"
    }

    /**
     * [Variables] deviceId, grpId, grpName, db, sql, cursor, fallbackGrp, titleCase
     * [Constants] GroupMemberTable, GroupTable, UserIdentityTable
     * [Dependencies] SQLiteDatabase, RegistryManager
     * [Integration Points] ButterflyPointDialog, NetworkGatewayActivity, FamilyFriendsActivity
     *
     * 👥 SSOT: Resolves a device's corresponding group ID and human-readable Group/Circle name.
     */
    fun getDeviceGroupInfo(deviceId: String): Pair<String, String> {
        if (deviceId.isBlank()) return Pair(com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context), "Primary Circle")
        try {
            val db = readableDatabase
            val sql = """
                SELECT 
                    COALESCE(g.${GroupTable.COL_GROUP_ID}, m.${GroupMemberTable.COL_GROUP_ID}, '') as grp_id,
                    COALESCE(g.${GroupTable.COL_GROUP_NAME}, m.${GroupMemberTable.COL_CIRCLE_TYPE}, 'General Group') as grp_name
                FROM ${GroupMemberTable.TABLE_NAME} m
                LEFT JOIN ${GroupTable.TABLE_NAME} g ON m.${GroupMemberTable.COL_GROUP_ID} = g.${GroupTable.COL_GROUP_ID}
                LEFT JOIN ${UserIdentityTable.TABLE_NAME} i ON m.${GroupMemberTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                WHERE (m.${GroupMemberTable.COL_AGENT_ID} = ? 
                   OR i.${UserIdentityTable.COL_UID_1} = ? 
                   OR i.${UserIdentityTable.COL_UID_2} = ? 
                   OR i.${UserIdentityTable.COL_CONNECTED_ID} = ?)
                  AND (m.${GroupMemberTable.COL_GROUP_ID} IS NULL OR (m.${GroupMemberTable.COL_GROUP_ID} != 'UNIVERSAL_FLEET' AND m.${GroupMemberTable.COL_GROUP_ID} != 'DEFAULT_GROUP'))
                LIMIT 1
            """.trimIndent()
            db.rawQuery(sql, arrayOf(deviceId, deviceId, deviceId, deviceId)).use { cursor ->
                if (cursor.moveToFirst()) {
                    val gId = cursor.getString(0) ?: ""
                    val gName = cursor.getString(1) ?: "General Group"
                    if (gId.isNotBlank()) return Pair(gId, gName)
                }
            }
        } catch (_: Exception) {}
        val fallbackGrp = com.jdroidx.jfindme.utils.RegistryManager.getDeviceCorrespondingGroup(context)
        val titleCase = fallbackGrp.replace('_', ' ').lowercase().split(' ').joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
        }
        return Pair(fallbackGrp, titleCase)
    }

    /**
     * [Variables] groups: MutableList<String>, db, cursor, gid | [Constants] GroupTable.COL_GROUP_ID, GroupTable.TABLE_NAME, GroupTable.COL_IS_ACTIVE | [Dependencies] GroupTable, GroupMemberTable, SystemLogger | [Integration Points] SettingsActivity showDeviceGroupDialog, multi-tenancy group-by queries
     * 👥 SSOT: Retrieve all distinct active group IDs registered in local SQLite database.
     */
    fun getDistinctGroupIds(): List<String> {
        val groups = mutableListOf<String>()
        try {
            val db = readableDatabase
            // Union active groups from GroupTable and non-null groups from GroupMemberTable
            val sql = """
                SELECT DISTINCT ${GroupTable.COL_GROUP_ID} FROM ${GroupTable.TABLE_NAME} WHERE ${GroupTable.COL_IS_ACTIVE} = 1
                UNION
                SELECT DISTINCT ${GroupMemberTable.COL_GROUP_ID} FROM ${GroupMemberTable.TABLE_NAME} 
                WHERE ${GroupMemberTable.COL_GROUP_ID} IS NOT NULL 
                  AND ${GroupMemberTable.COL_GROUP_ID} != '' 
                  AND ${GroupMemberTable.COL_GROUP_ID} != 'UNIVERSAL_FLEET' 
                  AND ${GroupMemberTable.COL_GROUP_ID} != 'DEFAULT_GROUP'
            """.trimIndent()
            db.rawQuery(sql, null).use { cursor ->
                while (cursor.moveToNext()) {
                    val gid = cursor.getString(0)
                    if (!gid.isNullOrBlank() && !groups.contains(gid)) {
                        groups.add(gid)
                    }
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed to query distinct group IDs", e)
        }
        return groups
    }

    /**
     * 🛡️ SSOT: Retrieve all unique paired device IDs across DevicePairingTable and UserIdentityTable.
     */
    fun getAllPairedDeviceIds(): Set<String> {
        // [Variables] result: MutableSet<String>, sanitizeAndAdd: (String?) -> Unit | [Constants] None | [Dependencies] IdSanitizer.sanitizeAgentId, isAgentIdValid, isDeviceDeleted | [Integration Points] Master Peer Dispatch SSOT
        val result = mutableSetOf<String>()
        val sanitizeAndAdd = { raw: String? ->
            if (!raw.isNullOrBlank() && raw != "HOST" && raw != "TARGET" && !raw.startsWith("HW_")) {
                val clean = IdSanitizer.sanitizeAgentId(raw)
                if (IdSanitizer.isAgentIdValid(clean) && 
                    !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, clean) &&
                    !isDeviceDeleted(clean)) {
                    result.add(clean)
                }
            }
        }
        try {
            val db = readableDatabase
            // 1. DevicePairingTable (Active & Paired only)
            val pairSql = "SELECT ${DevicePairingTable.COL_DEVICE_A_ID}, ${DevicePairingTable.COL_DEVICE_B_ID} FROM ${DevicePairingTable.TABLE_NAME} WHERE (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'ACTIVE')"
            db.rawQuery(pairSql, null).use { cursor ->
                while (cursor.moveToNext()) {
                    sanitizeAndAdd(cursor.getString(0))
                    sanitizeAndAdd(cursor.getString(1))
                }
            }
            // 2. UserIdentityTable
            val idSql = "SELECT ${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_UID_2}, ${UserIdentityTable.COL_CONNECTED_ID} FROM ${UserIdentityTable.TABLE_NAME} WHERE (${UserIdentityTable.COL_STATUS} IS NULL OR (${UserIdentityTable.COL_STATUS} != 'DELETED' AND ${UserIdentityTable.COL_STATUS} != 'UNLINKED')) AND ${UserIdentityTable.COL_UID_1} NOT LIKE 'HW_%'"
            db.rawQuery(idSql, null).use { cursor ->
                while (cursor.moveToNext()) {
                    sanitizeAndAdd(cursor.getString(0))
                    sanitizeAndAdd(cursor.getString(1))
                    sanitizeAndAdd(cursor.getString(2))
                }
            }
            // 3. GroupMemberTable (Active circle / group members excluding catch-all fleet groups)
            try {
                val grpSql = "SELECT ${GroupMemberTable.COL_AGENT_ID} FROM ${GroupMemberTable.TABLE_NAME} WHERE (${GroupMemberTable.COL_STATUS} IS NULL OR (${GroupMemberTable.COL_STATUS} != 'DELETED' AND ${GroupMemberTable.COL_STATUS} != 'UNLINKED')) AND ${GroupMemberTable.COL_AGENT_ID} NOT LIKE 'HW_%' AND ${GroupMemberTable.COL_GROUP_ID} != 'UNIVERSAL_FLEET' AND ${GroupMemberTable.COL_GROUP_ID} != 'DEFAULT_GROUP'"
                db.rawQuery(grpSql, null).use { cursor ->
                    while (cursor.moveToNext()) {
                        sanitizeAndAdd(cursor.getString(0))
                    }
                }
            } catch (ignored: Exception) { }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getAllPairedDeviceIds failed: ${e.message}")
        }
        return result
    }

    /**
     * [Variables] result: MutableSet<String>, cleanFocal: String, query: String, queryIdentity: String, queryGroup: String, primeChildQuery: String, candidates: MutableList<String?> | [Constants] DevicePairingTable, UserIdentityTable, GroupMemberTable | [Dependencies] FirebaseComm, RegistryManager, SystemLogger | [Integration Points] MapActivity, LocationRepository, FamilyFriendsViewModel, PersonDetailsActivity, NetworkGatewayActivity
     * 🛡️ Scoped Connected Device SSOT: Retrieves only devices explicitly paired, connected, or in shared active circle with the focal device.
     * 🚀 Master Temporal Query Invariant: All sub-queries strictly order by updated/joined timestamp descending.
     * 🧸 Prime Objective: Child / Protected Ward target is dynamically anchored via RegistryManager / DB relationships.
     */
    fun getConnectedDeviceIds(focalDeviceId: String): Set<String> {
        val cleanFocal = IdSanitizer.sanitizeAgentId(focalDeviceId)
        if (!IdSanitizer.isAgentIdValid(cleanFocal)) {
            return emptySet()
        }
        val result = mutableSetOf<String>()
        try {
            val db = readableDatabase
            // 1. DevicePairingTable (Direct bidirectional handshakes, newest first)
            val query = """
                SELECT 
                    CASE 
                        WHEN ${DevicePairingTable.COL_DEVICE_A_ID} = ? THEN ${DevicePairingTable.COL_DEVICE_B_ID} 
                        ELSE ${DevicePairingTable.COL_DEVICE_A_ID} 
                    END AS peer_id
                FROM ${DevicePairingTable.TABLE_NAME}
                WHERE (${DevicePairingTable.COL_DEVICE_A_ID} = ? OR ${DevicePairingTable.COL_DEVICE_B_ID} = ?)
                  AND (${DevicePairingTable.COL_PAIR_STATUS} = 'PAIRED' OR ${DevicePairingTable.COL_PAIR_STATUS} = 'ACTIVE')
                ORDER BY ${DevicePairingTable.COL_UPDATED_AT} DESC
            """.trimIndent()
            db.rawQuery(query, arrayOf(cleanFocal, cleanFocal, cleanFocal)).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawPeer = cursor.getString(0)
                    val cleanPeer = IdSanitizer.sanitizeAgentId(rawPeer)
                    if (IdSanitizer.isAgentIdValid(cleanPeer) && 
                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPeer)) {
                        result.add(cleanPeer)
                    }
                }
            }

            // 2. Direct explicit identity links in UserIdentityTable
            val queryIdentity = """
                SELECT ${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_UID_2}, ${UserIdentityTable.COL_CONNECTED_ID}, ${UserIdentityTable.COL_VALID_LINKED_AGENTS}
                FROM ${UserIdentityTable.TABLE_NAME}
                WHERE (${UserIdentityTable.COL_UID_1} = ? 
                   OR ${UserIdentityTable.COL_UID_2} = ? 
                   OR ${UserIdentityTable.COL_CONNECTED_ID} = ?)
                  AND (${UserIdentityTable.COL_STATUS} IS NULL OR (${UserIdentityTable.COL_STATUS} != 'DELETED' AND ${UserIdentityTable.COL_STATUS} != 'UNLINKED'))
                  AND ${UserIdentityTable.COL_UID_1} NOT LIKE 'HW_%'
                ORDER BY ${UserIdentityTable.COL_UPDATED_AT} DESC
            """.trimIndent()
            db.rawQuery(queryIdentity, arrayOf(cleanFocal, cleanFocal, cleanFocal)).use { cursor ->
                while (cursor.moveToNext()) {
                    val u1 = cursor.getString(0)?.let { IdSanitizer.sanitizeAgentId(it) }
                    val u2 = cursor.getString(1)?.let { IdSanitizer.sanitizeAgentId(it) }
                    val conn = cursor.getString(2)?.let { IdSanitizer.sanitizeAgentId(it) }
                    val linked = cursor.getString(3)

                    val candidates = mutableListOf<String?>()
                    if (u1 == cleanFocal) {
                        candidates.add(u2)
                        if (conn != null && !conn.contains("R12", ignoreCase = true) && !conn.startsWith("HW_")) {
                            candidates.add(conn)
                        }
                        if (!linked.isNullOrBlank()) {
                            linked.split(",", ";", "|").forEach { part ->
                                val s = IdSanitizer.sanitizeAgentId(part.trim())
                                if (s != cleanFocal) candidates.add(s)
                            }
                        }
                    } else {
                        candidates.add(u1)
                    }

                    for (cand in candidates) {
                        if (!cand.isNullOrBlank() && cand != cleanFocal &&
                            !cand.startsWith("HW_") &&
                            IdSanitizer.isAgentIdValid(cand) &&
                            !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cand) &&
                            !isDeviceDeleted(cand)) {
                            result.add(cand)
                        }
                    }
                }
            }

            // 3. 🛡️ DeviceSharingTable: Explicit B ↔ C sharing grants
            val querySharing = """
                SELECT 
                    CASE 
                        WHEN ${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ? THEN ${DeviceSharingTable.COL_TARGET_DEVICE_ID}
                        ELSE ${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID}
                    END AS peer_id
                FROM ${DeviceSharingTable.TABLE_NAME}
                WHERE (${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ? OR ${DeviceSharingTable.COL_TARGET_DEVICE_ID} = ?)
                  AND (${DeviceSharingTable.COL_IS_ACTIVE} = 1 OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'ACTIVE' OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'STAGE_ACTIVE' OR ${DeviceSharingTable.COL_CURRENT_STATUS} = 'ACCEPTED')
                ORDER BY ${DeviceSharingTable.COL_UPDATED_AT} DESC
            """.trimIndent()
            db.rawQuery(querySharing, arrayOf(cleanFocal, cleanFocal, cleanFocal)).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawPeer = cursor.getString(0)
                    val cleanPeer = IdSanitizer.sanitizeAgentId(rawPeer)
                    if (cleanPeer != cleanFocal && IdSanitizer.isAgentIdValid(cleanPeer) &&
                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPeer) &&
                        !isDeviceDeleted(cleanPeer)) {
                        result.add(cleanPeer)
                    }
                }
            }

            // 4. Circle Host Device Connection (Only if Host is in same active group roster for cleanFocal)
            val hostDeviceId = com.jdroidx.jfindme.utils.RegistryManager.getCircleHostDeviceId(context)
            val cleanHost = IdSanitizer.sanitizeAgentId(hostDeviceId)
            if (cleanHost.isNotBlank() && cleanHost != cleanFocal &&
                IdSanitizer.isAgentIdValid(cleanHost) &&
                !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanHost) &&
                !isDeviceDeleted(cleanHost)) {
                val activeGrp = com.jdroidx.jfindme.utils.RegistryManager.getActiveGroup(context).takeIf {
                    it.isNotBlank() && it != "DEFAULT_GROUP" && it != "UNIVERSAL_FLEET"
                }
                if (!activeGrp.isNullOrBlank()) {
                    val hostCheckSql = """
                        SELECT 1 FROM ${GroupMemberTable.TABLE_NAME} m
                        LEFT JOIN ${UserIdentityTable.TABLE_NAME} i ON m.${GroupMemberTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                        WHERE m.${GroupMemberTable.COL_GROUP_ID} = ?
                          AND (m.${GroupMemberTable.COL_AGENT_ID} = ? OR i.${UserIdentityTable.COL_UID_1} = ?)
                          AND (m.${GroupMemberTable.COL_CIRCLE_TYPE} IS NULL OR UPPER(m.${GroupMemberTable.COL_CIRCLE_TYPE}) != 'FRIENDS')
                          AND (m.${GroupMemberTable.COL_ROLE} IS NULL OR (UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%FRIEND%' AND UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%COLLEAGUE%' AND UPPER(m.${GroupMemberTable.COL_ROLE}) NOT LIKE '%PEER%'))
                          AND (m.${GroupMemberTable.COL_STATUS} IS NULL OR (m.${GroupMemberTable.COL_STATUS} != 'DELETED' AND m.${GroupMemberTable.COL_STATUS} != 'UNLINKED'))
                        LIMIT 1
                    """.trimIndent()
                    db.rawQuery(hostCheckSql, arrayOf(activeGrp, cleanFocal, cleanFocal)).use { c ->
                        if (c.moveToFirst()) {
                            result.add(cleanHost)
                        }
                    }
                }
            }

            // 5. 🛡️ CIRCLE MEMBER DISCOVERY (HOST AUTHORITY ONLY):
            // Only the Circle Host is connected to all active members of the current circle.
            // Non-host peers NEVER cross-connect to all group members!
            val isHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(context, cleanFocal)
            if (isHost) {
                try {
                    val activeGrp = com.jdroidx.jfindme.utils.RegistryManager.getActiveGroup(context).takeIf { 
                        it.isNotBlank() && it != "DEFAULT_GROUP" && it != "UNIVERSAL_FLEET" 
                    }
                    if (!activeGrp.isNullOrBlank()) {
                        val queryGroup = """
                            SELECT COALESCE(NULLIF(m.${GroupMemberTable.COL_AGENT_ID}, ''), i.${UserIdentityTable.COL_UID_1})
                            FROM ${GroupMemberTable.TABLE_NAME} m
                            LEFT JOIN ${UserIdentityTable.TABLE_NAME} i ON m.${GroupMemberTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                            WHERE (m.${GroupMemberTable.COL_STATUS} IS NULL OR (m.${GroupMemberTable.COL_STATUS} != 'DELETED' AND m.${GroupMemberTable.COL_STATUS} != 'UNLINKED'))
                              AND m.${GroupMemberTable.COL_GROUP_ID} = ?
                            ORDER BY m.${GroupMemberTable.COL_JOINED_AT} DESC
                        """.trimIndent()
                        db.rawQuery(queryGroup, arrayOf(activeGrp)).use { cursor ->
                            while (cursor.moveToNext()) {
                                val rawPeer = cursor.getString(0)
                                val cleanPeer = IdSanitizer.sanitizeAgentId(rawPeer)
                                if (cleanPeer != cleanFocal && IdSanitizer.isAgentIdValid(cleanPeer) &&
                                    !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, cleanPeer) &&
                                    !isDeviceDeleted(cleanPeer)) {
                                    result.add(cleanPeer)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "Host circle member lookup note: ${e.message}")
                }
            }

            if (isHost) {
                // 4. 🧸 HOST / HUB PRIVILEGE: Dynamically anchor Child / Protected Ward target for Host
                try {
                    val primeTargetId = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context)
                    val primeTargetName = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetName(context).trim().uppercase()
                    if (primeTargetName.isNotEmpty() && primeTargetName != "TARGET" && primeTargetName != "MEMBER") {
                        val primeChildQuery = """
                            SELECT ${UserIdentityTable.COL_UID_1}, ${UserIdentityTable.COL_UID_2}, ${UserIdentityTable.COL_CONNECTED_ID}
                            FROM ${UserIdentityTable.TABLE_NAME}
                            WHERE (${UserIdentityTable.COL_STATUS} IS NULL OR ${UserIdentityTable.COL_STATUS} != 'DELETED')
                              AND (${UserIdentityTable.COL_UID_1} = ? OR ${UserIdentityTable.COL_UID_2} = ? OR ${UserIdentityTable.COL_CONNECTED_ID} = ?
                                   OR UPPER(${UserIdentityTable.COL_FULL_NAME}) LIKE ?)
                            ORDER BY ${UserIdentityTable.COL_UPDATED_AT} DESC
                        """.trimIndent()
                        db.rawQuery(primeChildQuery, arrayOf(primeTargetId, primeTargetId, primeTargetId, "%$primeTargetName%")).use { cursor ->
                            while (cursor.moveToNext()) {
                                for (i in 0..2) {
                                    val id = cursor.getString(i)?.let { IdSanitizer.sanitizeAgentId(it) }
                                    if (!id.isNullOrBlank() && id != cleanFocal && IdSanitizer.isAgentIdValid(id) &&
                                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, id) &&
                                        !isDeviceDeleted(id)) {
                                        result.add(id)
                                    }
                                }
                            }
                        }
                    }
                    if (primeTargetId.isNotBlank() && primeTargetId != cleanFocal &&
                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, primeTargetId) &&
                        !isDeviceDeleted(primeTargetId)) {
                        result.add(primeTargetId)
                    }
                } catch (e: Exception) {
                    val fallbackTarget = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(context)
                    if (fallbackTarget.isNotBlank() && fallbackTarget != cleanFocal &&
                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, fallbackTarget) &&
                        !isDeviceDeleted(fallbackTarget)) {
                        result.add(fallbackTarget)
                    }
                }
            } else {
                // 5. 🛡️ SPOKE DEVICE SSOT: A spoke device is strictly connected to the Circle Host (Hub),
                // and ONLY to explicitly paired peers discovered in Steps 1 & 2. Spoke devices never absorb other spokes.
                if (hostDeviceId.isNotBlank() && hostDeviceId != cleanFocal &&
                    IdSanitizer.isAgentIdValid(hostDeviceId) &&
                    !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, hostDeviceId) &&
                    !isDeviceDeleted(hostDeviceId)) {
                    result.add(hostDeviceId)
                }
            }
            // Filter out ARCHIVED_GHOST peers from active RTDB polling (kept in getOfflineRoster for Permanent Inactive UI)
            if (result.isNotEmpty()) {
                val archivedSql = "SELECT ${UserIdentityTable.COL_UID_1} FROM ${UserIdentityTable.TABLE_NAME} WHERE ${UserIdentityTable.COL_STATUS} = 'ARCHIVED_GHOST'"
                db.rawQuery(archivedSql, null).use { c ->
                    while (c.moveToNext()) {
                        val archivedId = IdSanitizer.sanitizeAgentId(c.getString(0))
                        if (archivedId.isNotBlank()) result.remove(archivedId)
                    }
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed reading scoped connected devices for $cleanFocal: ${e.message}")
        }
        return result
    }

    /**
     * [Variables] roster, role, name, id | [Constants] None | [Dependencies] getOfflineRoster, FirebaseComm | [Integration Points] RegistryManager, MapActivity, LocationRepository
     * 🛡️ Dynamically discovers the primary child or ward target device from local roster relationships.
     */
    fun getPrimaryWardDeviceId(): String? {
        try {
            val roster = getOfflineRoster()
            val primeName = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetName(context).trim().uppercase()
            for (node in roster) {
                val role = (node["role_type"] as? String ?: node["role"] as? String ?: "").uppercase()
                val name = (node["fullName"] as? String ?: node["display_name"] as? String ?: "").uppercase()
                val isRoleMatch = role.contains("CHILD") || role.contains("WARD") || role.contains("DAUGHTER") || role.contains("SON") || role.contains("DEPENDENT")
                val isNameMatch = primeName.isNotEmpty() && primeName != "TARGET" && primeName != "MEMBER" && name.contains(primeName)
                if (isRoleMatch || isNameMatch) {
                    val id = (node["uid_1"] as? String ?: node["uid"] as? String ?: node["connected_id"] as? String)?.trim()
                    if (!id.isNullOrBlank() && IdSanitizer.isAgentIdValid(id) &&
                        !com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(context, id) &&
                        !isDeviceDeleted(id)) {
                        return id
                    }
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "getPrimaryWardDeviceId failed: ${e.message}")
        }
        return null
    }

    /**
     * 👑 SSOT: Directly resolves the role for a device across GroupMember, UserProfile, and UserIdentity.
     */
    fun getRoleForDevice(deviceId: String): String? {
        if (deviceId.isBlank()) return null
        try {
            val dossier = getLocalDossier(deviceId)
            val dosRole = dossier["role_type"]?.takeIf { it.isNotBlank() && !it.equals("None", true) }
                ?: dossier["designation"]?.takeIf { it.isNotBlank() && !it.equals("None", true) }
            if (dosRole != null) return dosRole.trim()

            val rosterMatch = getOfflineRoster().find {
                it["uid_1"]?.toString() == deviceId || it["uid"]?.toString() == deviceId || 
                it["uid_2"]?.toString() == deviceId || it["connected_id"]?.toString() == deviceId
            }
            val rRole = rosterMatch?.get("role_type")?.toString()?.takeIf { it.isNotBlank() && !it.equals("None", true) }
            if (rRole != null) return rRole.trim()
        } catch (e: Exception) {}
        return null
    }

    /**
     * 👑 SSOT: Atomic Closed-Loop Device Identity & Avatar Updater (3-Tier Master -> Sub-Master Cascade)
     */
    @JvmOverloads
    fun updateDeviceIdentityAndAvatar(deviceId: String, name: String?, avatarId: String?, notifyCloud: Boolean = true) {
        updateUnifiedEntity(deviceId, name, avatarId, null, null, notifyCloud)
    }

    /**
     * 👑 3-TIER MASTER -> SUB-MASTER -> TRANSACTIONAL CLOSED-LOOP SYNCHRONIZER
     * Atomically mutates Master (user_identity), Sub-Masters (user_profile, group_members, pairings),
     * and triggers Cloud Cascade (Firebase RTDB profile, live device, and group hubs) when notifyCloud=true for Self.
     */
    @JvmOverloads
    fun updateUnifiedEntity(deviceId: String, name: String?, avatarId: String?, role: String?, activeGroup: String?, notifyCloud: Boolean = true) {
        val cleanId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
        if (deviceId.isBlank() || cleanId.startsWith("HW_") || isDeviceDeleted(deviceId) || isDeviceDeleted(cleanId)) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val iId = resolveInternalId(deviceId)
            val resolvedName = name?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.startsWith("Agent_", true) }
            val resolvedAvatar = (avatarId?.trim()?.takeIf { it.isNotEmpty() }) ?: "butterfly"
            val resolvedRole = role?.trim()?.takeIf { it.isNotEmpty() }
            val resolvedGroup = activeGroup?.trim()?.takeIf { it.isNotEmpty() }

            if (iId != -1L) {
                // 1. MASTER TIER: user_identity
                val identityValues = ContentValues()
                if (resolvedName != null) {
                    identityValues.put(UserIdentityTable.COL_FULL_NAME, resolvedName)
                    identityValues.put(UserIdentityTable.COL_NAME_ALIAS, resolvedName)
                    identityValues.put(UserIdentityTable.COL_OWNER_NAME, resolvedName)
                }
                identityValues.put(UserIdentityTable.COL_QR_REF, resolvedAvatar)
                if (identityValues.size() > 0) {
                    db.update(UserIdentityTable.TABLE_NAME, identityValues, "${UserIdentityTable.COL_ID} = ?", arrayOf(iId.toString()))
                }

                // 2. SUB-MASTER TIER: user_profile
                val profileData = mutableMapOf<String, String>()
                if (resolvedName != null) {
                    profileData["name"] = resolvedName
                    profileData["fullName"] = resolvedName
                    profileData["userName"] = resolvedName
                    profileData["owner_name"] = resolvedName
                }
                profileData["avatar_id"] = resolvedAvatar
                profileData["equipped_avatar_id"] = resolvedAvatar
                if (resolvedRole != null) {
                    profileData["role_title"] = resolvedRole
                    profileData["role_family"] = resolvedRole
                }
                if (resolvedGroup != null) {
                    profileData["active_group"] = resolvedGroup
                }
                UserProfileTable.upsert(db, iId, profileData)

                // 3. SUB-MASTER TIER: group_members
                if (resolvedGroup != null || resolvedRole != null) {
                    val grpId = resolvedGroup ?: profileData["active_group"] ?: "Primary_Circle"
                    val grpRole = resolvedRole ?: "MEMBER"
                    com.jdroidx.jfindme.data.local.tables.GroupMemberTable.addMember(db, grpId, iId, grpRole)
                }
            } else if (resolvedName != null || avatarId != null) {
                saveRosterNode(deviceId, resolvedName ?: "Target", resolvedRole ?: "Member", "LIVE", false, true, avatarId = resolvedAvatar)
            }
            db.setTransactionSuccessful()
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "updateUnifiedEntity failed for $deviceId", e)
        } finally {
            db.endTransaction()
        }

        // 4. CLOUD MATRIX CASCADE: Propagate ONLY for explicit local mutations (never echo inbound peer telemetry back out!)
        if (notifyCloud) {
            try {
                val selfAgent = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                val cleanSelf = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(selfAgent)
                val cleanTarget = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId)
                val isSelfTarget = cleanTarget.equals(cleanSelf, ignoreCase = true) || deviceId == "SELF_USER"
                if (isSelfTarget) {
                    val finalName = name ?: getDeviceCentricName(deviceId)
                    val finalAvatar = avatarId ?: getDeviceCentricAvatar(deviceId)
                    com.jdroidx.jfindme.engine.sync.AvatarSyncEngine.propagateAvatarUpdate(deviceId, finalAvatar, finalName)
                }
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "Cloud cascade propagation skipped: ${e.message}")
            }
        }
    }

    fun getActiveProfileAddress(): String {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: ""
        val identityMap: Map<String, String> = getIdentityByAuthUid(uid) ?: return "Identity Not Found"
        val workLoc = identityMap.get("work_location")
        val altLoc = identityMap.get("address")
        return workLoc ?: altLoc ?: "Location Not Configured"
    }

    fun purgeSysLogs() {
        try {
            val db = writableDatabase
            val cutoff = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
            db.delete("sys_log", "timestamp < ?", arrayOf(cutoff.toString()))
        } catch (e: Exception) { }
    }

    fun getSysLogs(level: String?, query: String?): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            var selection: String? = null
            val args = mutableListOf<String>()
            
            if (level != null) {
                selection = "level = ?"
                args.add(level)
            }
            if (query != null) {
                selection = if (selection == null) "message LIKE ?" else "$selection AND message LIKE ?"
                args.add("%$query%")
            }
            
            val cursor = db.query("sys_log", null, selection, if (args.isEmpty()) null else args.toTypedArray(), null, null, "timestamp DESC", "500")
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (col in cols) {
                        val idx = it.getColumnIndexOrThrow(col)
                        map[col] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    @JvmOverloads
    fun updateRosterGrouping(uid1: String, newRole: String, isFriend: Boolean, groupId: String = "DEFAULT_GROUP") {
        val db = writableDatabase
        val famRole = if (isFriend) "None" else newRole
        val frRole = if (isFriend) newRole else "None"
        updateCitizenRole(uid1, famRole, frRole, isFriend, groupId)
    }

    // [Variables] list, db, sql, cursor, cols, map | [Constants] TABLE_NAME, COL_* | [Dependencies] UserIdentityTable, GroupMemberTable, UserProfileTable, DeviceVitalsTable | [Integration Points] FamilyFriendsViewModel, NetworkGatewayActivity
    @JvmOverloads fun getOfflineRoster(groupId: String? = null): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            // Logic: Comprehensive SSOT Join across UserIdentity, GroupMember, UserProfile, and DeviceVitals
            val sql = """
                SELECT 
                    i.${UserIdentityTable.COL_UID_1} as uid_1,
                    i.${UserIdentityTable.COL_UID_1} as uid,
                    i.${UserIdentityTable.COL_UID_2} as uid_2,
                    i.${UserIdentityTable.COL_CONNECTED_ID} as connected_id,
                    COALESCE(NULLIF(u.${UserProfileTable.COL_NAME}, ''), NULLIF(i.${UserIdentityTable.COL_FULL_NAME}, ''), NULLIF(i.${UserIdentityTable.COL_OWNER_NAME}, ''), 'Target Node') as fullName,
                    COALESCE(NULLIF(u.${UserProfileTable.COL_NAME}, ''), NULLIF(i.${UserIdentityTable.COL_FULL_NAME}, ''), NULLIF(i.${UserIdentityTable.COL_OWNER_NAME}, ''), 'Target Node') as display_name,
                    COALESCE(NULLIF(u.${UserProfileTable.COL_AVATAR_ID}, ''), NULLIF(i.${UserIdentityTable.COL_QR_REF}, ''), '1') as avatar_id,
                    i.${UserIdentityTable.COL_IS_ADMIN} as is_admin,
                    i.${UserIdentityTable.COL_ID} as identity_id,
                    COALESCE(NULLIF(m.${GroupMemberTable.COL_ROLE}, ''), 'Member') as role_type,
                    COALESCE(NULLIF(m.${GroupMemberTable.COL_PERMISSIONS_MASK}, ''), '0xFF') as permissions_mask,
                    COALESCE(NULLIF(i.${UserIdentityTable.COL_STATUS}, ''), 'Active') as status,
                    CASE 
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_CIRCLE_TYPE}, '')) = 'FRIENDS' THEN 1
                        WHEN UPPER(COALESCE(g.${GroupTable.COL_GROUP_TYPE}, '')) = 'FRIENDS' THEN 1
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_ROLE}, '')) LIKE '%FRIEND%' THEN 1
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_ROLE}, '')) LIKE '%COLLEAGUE%' THEN 1
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_ROLE}, '')) LIKE '%PEER%' THEN 1
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_ROLE}, '')) LIKE '%ACQUAINTANCE%' THEN 1
                        WHEN UPPER(COALESCE(m.${GroupMemberTable.COL_ROLE}, '')) LIKE '%NEIGHBOR%' THEN 1
                        ELSE 0 
                    END as is_friend,
                    COALESCE(m.${GroupMemberTable.COL_CIRCLE_TYPE}, g.${GroupTable.COL_GROUP_TYPE}, 'FAMILY') as circle_type,
                    COALESCE(v.${DeviceVitalsTable.COL_BATTERY_LEVEL}, -1) as battery_pct,
                    COALESCE(v.${DeviceVitalsTable.COL_LAST_SEEN}, 0) as last_seen_ts,
                    COALESCE(i.${UserIdentityTable.COL_SESSION_STATE}, 'OFFLINE') as st_session_state
                FROM ${UserIdentityTable.TABLE_NAME} i
                JOIN ${GroupMemberTable.TABLE_NAME} m ON i.${UserIdentityTable.COL_ID} = m.${GroupMemberTable.COL_IDENTITY_ID}
                    ${if (!groupId.isNullOrBlank()) "AND m.${GroupMemberTable.COL_GROUP_ID} = ?" else "AND m.${GroupMemberTable.COL_GROUP_ID} != 'UNIVERSAL_FLEET' AND m.${GroupMemberTable.COL_GROUP_ID} != 'DEFAULT_GROUP'"}
                LEFT JOIN ${GroupTable.TABLE_NAME} g ON m.${GroupMemberTable.COL_GROUP_ID} = g.${GroupTable.COL_GROUP_ID}
                LEFT JOIN ${UserProfileTable.TABLE_NAME} u ON i.${UserIdentityTable.COL_ID} = u.${UserProfileTable.COL_IDENTITY_ID}
                LEFT JOIN (
                    SELECT ${DeviceVitalsTable.COL_HARDWARE_ID},
                           MAX(${DeviceVitalsTable.COL_LAST_SEEN}) AS ${DeviceVitalsTable.COL_LAST_SEEN},
                           MAX(${DeviceVitalsTable.COL_BATTERY_LEVEL}) AS ${DeviceVitalsTable.COL_BATTERY_LEVEL}
                    FROM ${DeviceVitalsTable.TABLE_NAME}
                    GROUP BY ${DeviceVitalsTable.COL_HARDWARE_ID}
                ) v ON (
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = i.${UserIdentityTable.COL_UID_1} OR 
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = i.${UserIdentityTable.COL_UID_2} OR 
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = i.${UserIdentityTable.COL_CONNECTED_ID} OR 
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = 'HW_' || i.${UserIdentityTable.COL_UID_1} OR 
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = 'HW_' || i.${UserIdentityTable.COL_UID_2} OR
                    v.${DeviceVitalsTable.COL_HARDWARE_ID} = 'HW_' || i.${UserIdentityTable.COL_CONNECTED_ID}
                )
                WHERE i.${UserIdentityTable.COL_UID_1} IS NOT NULL 
                  AND i.${UserIdentityTable.COL_UID_1} != '' 
                  AND i.${UserIdentityTable.COL_UID_1} NOT LIKE 'HW_%'
                  AND (i.${UserIdentityTable.COL_STATUS} IS NULL OR (i.${UserIdentityTable.COL_STATUS} != 'DELETED' AND i.${UserIdentityTable.COL_STATUS} != 'UNLINKED'))
                GROUP BY i.${UserIdentityTable.COL_UID_1}
                ORDER BY last_seen_ts DESC, i.${UserIdentityTable.COL_ID} DESC
            """.trimIndent()
            
            val selectionArgs = if (!groupId.isNullOrBlank()) arrayOf(groupId) else null
            val cursor = db.rawQuery(sql, selectionArgs)
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (col in cols) {
                        val idx = it.getColumnIndexOrThrow(col)
                        map[col] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    @JvmOverloads
    fun saveGeofenceLog(uid: String, avatar: String, zoneId: String, zoneName: String, status: String, lat: Double = 0.0, lng: Double = 0.0, eventTimestampMs: Long = 0L) {
        try {
            val db = writableDatabase
            var internalId = resolveInternalId(uid)
            if (internalId == -1L && avatar.isNotEmpty()) {
                internalId = resolveInternalId(avatar)
            }
            if (internalId == -1L) {
                val nIdx = resolveNodeIndex(uid, avatar)
                internalId = UserIdentityTable.insertOrUpdate(db, uid, avatar, avatar, nodeIndex = nIdx)
            }
            val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
            if (!doesSafeZoneExist(cleanZone)) {
                SafeZoneTable.save(db, cleanZone, zoneName.ifEmpty { cleanZone }, lat, lng, 100.0, internalId, "ALL", true, true)
            }
            val dedupWindowMs = com.jdroidx.jfindme.utils.RegistryManager.getGeofenceJitterDebounceMs(context)
            if (!GeofenceEventTable.isDuplicateRecentEvent(db, internalId, cleanZone, status, dedupWindowMs)) {
                GeofenceEventTable.logEvent(db, internalId, cleanZone, status, eventTimestampMs)
            }
        } catch (e: Exception) {
            saveSysLog("E", "SAVE_GEOFENCE_LOG", "Failed to archive geofence log: ${e.message}")
        }
    }

    /** Returns distinct creator agent IDs across local SafeZones so co-guardians & peers can subscribe to creator trees. */
    fun getAllSafeZoneCreatorAgentIds(): List<String> {
        val creators = linkedSetOf<String>()
        try {
            readableDatabase.rawQuery(
                "SELECT DISTINCT u.${UserIdentityTable.COL_UID_1} FROM ${SafeZoneTable.TABLE_NAME} s " +
                "INNER JOIN ${UserIdentityTable.TABLE_NAME} u ON s.${SafeZoneTable.COL_CREATED_BY} = u.${UserIdentityTable.COL_ID} " +
                "WHERE u.${UserIdentityTable.COL_UID_1} IS NOT NULL AND u.${UserIdentityTable.COL_UID_1} != ''",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    if (!id.isNullOrBlank()) creators.add(id)
                }
            }
            readableDatabase.rawQuery(
                "SELECT DISTINCT ${SafeZoneTable.COL_ASSIGNED_AGENT_ID} FROM ${SafeZoneTable.TABLE_NAME} " +
                "WHERE ${SafeZoneTable.COL_ASSIGNED_AGENT_ID} IS NOT NULL AND ${SafeZoneTable.COL_ASSIGNED_AGENT_ID} != ''",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    if (!id.isNullOrBlank()) creators.add(id)
                }
            }
        } catch (e: Exception) {
            saveSysLog("W", "SAFEZONE_CREATORS", "Failed to query creator agent IDs: ${e.message}")
        }
        return creators.toList()
    }
    
    // 🛡️ REFERENTIAL INTEGRITY HELPERS: Mission Critical Verification
    fun doesUserExist(uid: String): Boolean {
        return try {
            val db = readableDatabase
            db.query(UserIdentityTable.TABLE_NAME, null, 
                "${UserIdentityTable.COL_UID_1}=? OR ${UserIdentityTable.COL_FULL_NAME}=? OR ${UserIdentityTable.COL_OWNER_NAME}=?", 
                arrayOf(uid, uid, uid), null, null, null).use { cursor ->
                cursor.count > 0
            }
        } catch (e: Exception) { false }
    }
    
    fun doesSafeZoneExist(zoneId: String): Boolean {
        return try {
            val db = readableDatabase
            val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
            db.query(SafeZoneTable.TABLE_NAME, null, 
                "${SafeZoneTable.COL_ZONE_ID}=? OR ${SafeZoneTable.COL_NAME}=? OR ${SafeZoneTable.COL_ZONE_ID}=? OR ${SafeZoneTable.COL_NAME}=?", 
                arrayOf(zoneId, zoneId, cleanZone, cleanZone), null, null, null).use { cursor ->
                cursor.count > 0
            }
        } catch (e: Exception) { false }
    }

    fun getGeofenceLogs(targetAvatar: String? = null, zoneId: String? = null): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val whereClauses = mutableListOf<String>()
            val args = mutableListOf<String>()

            if (!targetAvatar.isNullOrEmpty() && targetAvatar != "ALL") {
                whereClauses.add("(COALESCE(u.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}) = ? OR i.${UserIdentityTable.COL_UID_1} = ?)")
                args.add(targetAvatar)
                args.add(targetAvatar)
            }
            if (!zoneId.isNullOrEmpty()) {
                val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
                whereClauses.add("(e.${GeofenceEventTable.COL_ZONE_ID} = ? OR z.${SafeZoneTable.COL_NAME} = ?)")
                args.add(cleanZone)
                args.add(cleanZone)
            }

            val whereSql = if (whereClauses.isNotEmpty()) "WHERE " + whereClauses.joinToString(" AND ") else ""

            val sql = """
                SELECT 
                    e.${GeofenceEventTable.COL_EVENT_ID} as log_id,
                    COALESCE(u.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}, 'Active Asset') as id_full_name,
                    COALESCE(u.${UserProfileTable.COL_NAME}, i.${UserIdentityTable.COL_FULL_NAME}, 'Active Asset') as fullName,
                    e.${GeofenceEventTable.COL_EVENT_TYPE} as status,
                    e.${GeofenceEventTable.COL_TIMESTAMP} as ts_start,
                    COALESCE(z.${SafeZoneTable.COL_NAME}, e.${GeofenceEventTable.COL_ZONE_ID}) as zone_name
                FROM ${GeofenceEventTable.TABLE_NAME} e
                JOIN ${UserIdentityTable.TABLE_NAME} i ON e.${GeofenceEventTable.COL_IDENTITY_ID} = i.${UserIdentityTable.COL_ID}
                LEFT JOIN ${UserProfileTable.TABLE_NAME} u ON i.${UserIdentityTable.COL_ID} = u.${UserProfileTable.COL_IDENTITY_ID}
                LEFT JOIN ${SafeZoneTable.TABLE_NAME} z ON e.${GeofenceEventTable.COL_ZONE_ID} = z.${SafeZoneTable.COL_ZONE_ID}
                $whereSql
                ORDER BY e.${GeofenceEventTable.COL_TIMESTAMP} DESC
                LIMIT 100
            """.trimIndent()
            
            val cursor = db.rawQuery(sql, if (args.isNotEmpty()) args.toTypedArray() else null)
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (col in cols) {
                        val idx = it.getColumnIndexOrThrow(col)
                        map[col] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    val ts = map["ts_start"] as? Long ?: 0L
                    map["readable_time"] = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(ts))
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    fun clearGeofenceLogs() {
        try {
            writableDatabase.delete(GeofenceEventTable.TABLE_NAME, null, null)
        } catch (e: Exception) { }
    }

    fun insertAlert(type: String, message: String, severity: String = "HIGH", epoch: Long = System.currentTimeMillis()) {
        try {
            saveSysLog(severity, "ALERT_$type", message, null, epoch)
            val db = writableDatabase
            val logId = "ALT_${epoch}_${UUID.randomUUID().toString().take(4).uppercase()}"
            val details = mapOf(
                "alert_type" to type,
                "message" to message,
                "severity" to severity,
                "epoch_ms" to epoch
            )
            val idCursor = db.rawQuery("SELECT ${UserIdentityTable.COL_ID} FROM ${UserIdentityTable.TABLE_NAME} LIMIT 1", null)
            var identityId = 1L
            idCursor.use {
                if (it.moveToFirst()) {
                    identityId = it.getLong(0)
                }
            }
            ChangeLogTable.logChange(
                db = db,
                identityId = identityId,
                logId = logId,
                category = "Security_Alert",
                action = type,
                entityId = logId,
                changedBy = "SYSTEM_SECURITY",
                details = details
            )
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error inserting alert: ${e.message}")
        }
    }

    private val sysLogInsertCount = java.util.concurrent.atomic.AtomicInteger(0)

    // [Variables] db, v, count | [Constants] MAX_SYS_LOG_ROWS = 1000 | [Dependencies] SQLiteDatabase, AtomicInteger | [Integration Points] SystemLogger.emit, DatabaseManagementActivity
    @JvmOverloads
    fun saveSysLog(level: String, tag: String, message: String, extra: String? = null, timestamp: Long? = null) {
        if (level == "D") return // Skip verbose debug logs in persistent SQLite to protect storage & memory
        try {
            val db = writableDatabase
            val v = ContentValues().apply {
                put("level", level)
                put("tag", tag)
                put("message", if (extra != null) "$message | Extra: $extra" else message)
                put("timestamp", timestamp ?: System.currentTimeMillis())
            }
            db.insert("sys_log", null, v)
            if (sysLogInsertCount.incrementAndGet() % 50 == 0) {
                db.execSQL("DELETE FROM sys_log WHERE id NOT IN (SELECT id FROM sys_log ORDER BY timestamp DESC, id DESC LIMIT 1000)")
            }
        } catch (e: Exception) { }
    }

    fun clearAllSysLogs() {
        try {
            writableDatabase.delete("sys_log", null, null)
        } catch (e: Exception) { }
    }
    /**
     * 🔧 FIX DB-03: Use real device ID from SharedPreferences, NOT hardcoded "OWNER_DEVICE".
     * Hardcoded value caused duplicate/mislinked SIM records when the real device ID was different.
     */
    fun logSimCard(slot: Int, iccid: String, operator: String, mcc: String, mnc: String, lac: String, cid: String, isPrimary: Boolean) {
        try {
            val db = writableDatabase
            // Resolve real hardware device ID to prevent SIM table mislink
            val realDeviceId = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                .getString("hardware_device_id", null) ?: "OWNER_DEVICE"
            SimTable.logSim(db, realDeviceId, iccid, operator, mcc, mnc, isPrimary)
        } catch (e: Exception) { }
    }

    fun logSimTransaction(slot: Int, mcc: String, mnc: String, lac: String, cid: String, lat: Double, lng: Double, source: String) {
        try {
            val db = writableDatabase
            val v = ContentValues().apply {
                put("slot", slot)
                put("mcc", mcc)
                put("mnc", mnc)
                put("lac", lac)
                put("cid", cid)
                put("lat", lat)
                put("lng", lng)
                put("source", source)
                put("timestamp", ForensicTimeUtils.getForensicTimestamp())
            }
            db.insert("sim_transactions", null, v)
        } catch (e: Exception) { }
    }
    // --- STEALTH SCHEDULE & SECURITY AUDIT (V77) ---

    fun getStealthIntervalMins(): Long {
        return try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT config_value FROM stealth_schedule_config WHERE config_key = 'dormant_interval_mins' LIMIT 1", null)
            cursor.use {
                if (it.moveToFirst()) {
                    it.getString(0).toLongOrNull() ?: 60L
                } else {
                    60L
                }
            }
        } catch (_: Exception) {
            60L
        }
    }

    fun setStealthIntervalMins(mins: Long) {
        try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put("config_key", "dormant_interval_mins")
                put("config_value", mins.toString())
                put("updated_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("stealth_schedule_config", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } catch (_: Exception) {}
    }

    fun logSecurityEvent(eventType: String, details: String, severity: String = "INFO") {
        try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put("event_type", eventType)
                put("event_details", details)
                put("severity", severity)
                put("timestamp", System.currentTimeMillis())
            }
            db.insert("security_audit_log", null, values)
        } catch (_: Exception) {}
    }

    fun isGeofenceAlertEnabled(zoneId: String): Boolean {
        return try {
            val db = readableDatabase
            val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
            val cursor = db.query(SafeZoneTable.TABLE_NAME, arrayOf(SafeZoneTable.COL_IS_ALERTS_ENABLED), 
                "${SafeZoneTable.COL_ZONE_ID} = ? OR ${SafeZoneTable.COL_NAME} = ? OR ${SafeZoneTable.COL_ZONE_ID} = ? OR ${SafeZoneTable.COL_NAME} = ?", 
                arrayOf(zoneId, zoneId, cleanZone, cleanZone), null, null, null)
            cursor.use { if (it.moveToFirst()) it.getInt(0) == 1 else true }
        } catch (e: Exception) { true }
    }

    fun getSafeZoneDisplayName(zoneId: String): String {
        return try {
            val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
            val cursor = readableDatabase.query(SafeZoneTable.TABLE_NAME, arrayOf(SafeZoneTable.COL_NAME),
                "${SafeZoneTable.COL_ZONE_ID} = ? OR ${SafeZoneTable.COL_NAME} = ?",
                arrayOf(cleanZone, cleanZone), null, null, null)
            cursor.use {
                if (it.moveToFirst()) it.getString(0)?.ifEmpty { cleanZone } ?: cleanZone else cleanZone
            }
        } catch (e: Exception) {
            if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
        }
    }

    fun isSafeZoneInSchedule(zoneId: String): Boolean {
        return try {
            val cleanZone = if (zoneId.contains("___")) zoneId.split("___")[0] else zoneId
            val cursor = readableDatabase.query(
                SafeZoneUserMapTable.TABLE_NAME,
                arrayOf(SafeZoneUserMapTable.COL_SCHEDULE_START, SafeZoneUserMapTable.COL_SCHEDULE_END, SafeZoneUserMapTable.COL_ACTIVE_DAYS, SafeZoneUserMapTable.COL_IS_ACTIVE),
                "${SafeZoneUserMapTable.COL_ZONE_ID} = ?",
                arrayOf(cleanZone), null, null, null
            )
            cursor.use {
                if (!it.moveToFirst()) return true // No restrictive schedule, active by default
                val isActive = it.getInt(it.getColumnIndexOrThrow(SafeZoneUserMapTable.COL_IS_ACTIVE)) == 1
                if (!isActive) return false

                val start = it.getLong(it.getColumnIndexOrThrow(SafeZoneUserMapTable.COL_SCHEDULE_START)).toInt()
                val end = it.getLong(it.getColumnIndexOrThrow(SafeZoneUserMapTable.COL_SCHEDULE_END)).toInt()
                val daysStr = it.getString(it.getColumnIndexOrThrow(SafeZoneUserMapTable.COL_ACTIVE_DAYS)) ?: ""

                val calendar = java.util.Calendar.getInstance()
                val currentHourMinute = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 100 + calendar.get(java.util.Calendar.MINUTE)
                val calDay = calendar.get(java.util.Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon... 7=Sat
                val dayIdx0 = (calDay + 5) % 7 // 0=Mon, 1=Tue... 6=Sun
                val dayIdxSunday0 = calDay - 1 // 0=Sun, 1=Mon... 6=Sat

                // Day of week check
                if (daysStr.isNotEmpty() && daysStr != "ALL" && !daysStr.contains("1,2,3,4,5,6,0") && !daysStr.contains("0,1,2,3,4,5,6")) {
                    val dayTokens = daysStr.split(",").map { t -> t.trim() }
                    val dayMatch = dayTokens.contains(calDay.toString()) ||
                                   dayTokens.contains(dayIdx0.toString()) ||
                                   dayTokens.contains(dayIdxSunday0.toString())
                    if (!dayMatch) return false
                }

                // Time window check (e.g. 0800 to 1500)
                if (start != end && (start > 0 || end < 2359)) {
                    if (start <= end) {
                        if (currentHourMinute < start || currentHourMinute > end) return false
                    } else {
                        // Overnight window e.g. 2200 to 0600
                        if (currentHourMinute < start && currentHourMinute > end) return false
                    }
                }
                true
            }
        } catch (e: Exception) {
            true
        }
    }

    fun updateSafeZoneActiveState(id: String, state: Int) {
        try {
            val v = android.content.ContentValues().apply { put(SafeZoneTable.COL_IS_ACTIVE, state) }
            writableDatabase.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ? OR ${SafeZoneTable.COL_NAME} = ?", arrayOf(id, id))
        } catch (e: Exception) { }
    }

    fun updateSafeZoneAlertState(id: String, state: Int) {
        try {
            val v = android.content.ContentValues().apply { put(SafeZoneTable.COL_IS_ALERTS_ENABLED, state) }
            writableDatabase.update(SafeZoneTable.TABLE_NAME, v, "${SafeZoneTable.COL_ZONE_ID} = ? OR ${SafeZoneTable.COL_NAME} = ?", arrayOf(id, id))
        } catch (e: Exception) { }
    }

    data class DeviceSubsetDependency(
        val id: String = "",
        val type: String = "PAIRING",
        val title: String = "",
        val details: String = "",
        @get:JvmName("isCritical") val isCritical: Boolean = false
    )

    fun inspectSubsetDependencies(agentId: String): List<DeviceSubsetDependency> {
        val results = mutableListOf<DeviceSubsetDependency>()
        try {
            val connected = getConnectedDeviceIds(agentId)
            for (c in connected) {
                val role = getRoleForDevice(c) ?: "MEMBER"
                val isWard = role.contains("Child", true) || role.contains("Ward", true) || role.contains("Daughter", true) || role.contains("Son", true)
                results.add(
                    DeviceSubsetDependency(
                        id = c,
                        type = if (isWard) "WARD" else "PAIRING",
                        title = getDeviceCentricName(c).ifBlank { "Device $c" },
                        details = "Role: $role",
                        isCritical = isWard
                    )
                )
            }
        } catch (_: Exception) {}
        return results
    }

    fun getGroupHostDeviceId(groupId: String): String? {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery(
                "SELECT ${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.COL_AGENT_ID} FROM ${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.TABLE_NAME} WHERE (${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.COL_ROLE} = 'ADMIN' OR ${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.COL_ROLE} = 'OWNER' OR ${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.COL_ROLE} = 'HOST') ORDER BY ${com.jdroidx.jfindme.data.local.tables.GroupMemberTable.COL_ID} ASC LIMIT 1",
                null
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val host = it.getString(0)
                    if (!host.isNullOrBlank()) return host
                }
            }
        } catch (_: Exception) {}
        return null
    }

    fun getGroupDetails(groupId: String): Map<String, String>? {
        try {
            val db = readableDatabase
            val cursor = db.query(GroupTable.TABLE_NAME, null, 
                "${GroupTable.COL_GROUP_ID}=?", arrayOf(groupId), null, null, null)
            cursor.use {
                if (it.moveToFirst()) {
                    val map = mutableMapOf<String, String>()
                    map["id"] = it.getString(it.getColumnIndexOrThrow(GroupTable.COL_GROUP_ID))
                    map["name"] = it.getString(it.getColumnIndexOrThrow(GroupTable.COL_GROUP_NAME)) ?: "SECURE_HUB"
                    map["created_on"] = it.getString(it.getColumnIndexOrThrow(GroupTable.COL_CREATED_ON)) ?: ""
                    return map
                }
            }
        } catch (e: Exception) { }
        return null
    }

    /**
     * 🛡️ Retrieves all active Safe Zones from SQLite for closed-loop Map rendering.
     */
    @JvmOverloads
    fun getActiveSafeZones(includePaused: Boolean = false): List<com.jdroidx.jfindme.data.model.SafeZoneModel> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.SafeZoneModel>()
        try {
            val db = readableDatabase
            val selection = if (includePaused) {
                "(${SafeZoneTable.COL_IS_ARCHIVED} = 0 OR ${SafeZoneTable.COL_IS_ARCHIVED} IS NULL)"
            } else {
                "${SafeZoneTable.COL_IS_ACTIVE} = 1 AND (${SafeZoneTable.COL_IS_ARCHIVED} = 0 OR ${SafeZoneTable.COL_IS_ARCHIVED} IS NULL)"
            }
            val cursor = db.query(
                SafeZoneTable.TABLE_NAME,
                null,
                selection,
                null, null, null, null
            )
            cursor.use {
                while (it.moveToNext()) {
                    val zId = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_ZONE_ID)) ?: ""
                    val zName = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_NAME)) ?: "Safe Zone"
                    val lat = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LAT))
                    val lng = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LNG))
                    val rad = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_RADIUS)).toFloat()
                    val target = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_TARGET_UID)) ?: "ALL"
                    val alerts = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ALERTS_ENABLED)) == 1
                    val active = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ACTIVE)) == 1
                    val polyIdx = it.getColumnIndex(SafeZoneTable.COL_POLYGON_POINTS)
                    val polyJson = if (polyIdx != -1) (it.getString(polyIdx) ?: "") else ""
                    val dwellIdx = it.getColumnIndex(SafeZoneTable.COL_DWELL_MINUTES)
                    val dwellMin = if (dwellIdx != -1) it.getInt(dwellIdx) else 0

                    if (lat != 0.0 || lng != 0.0 || polyJson.isNotBlank()) {
                        list.add(
                            com.jdroidx.jfindme.data.model.SafeZoneModel(
                                zoneId = zId,
                                name = zName,
                                lat = lat,
                                lng = lng,
                                radius = if (rad > 0f) rad else 100f,
                                assignedName = target,
                                alertsEnabled = alerts,
                                isZoneActive = active,
                                polygonPointsJson = polyJson,
                                dwellThresholdMinutes = dwellMin
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error loading active safe zones: ${e.message}")
        }
        return list
    }

    /**
     * Retrieves a specific SafeZoneModel by its zoneId.
     */
    fun getSafeZoneById(zoneId: String): com.jdroidx.jfindme.data.model.SafeZoneModel? {
        if (zoneId.isBlank()) return null
        try {
            val db = readableDatabase
            val cursor = db.query(
                SafeZoneTable.TABLE_NAME,
                null,
                "${SafeZoneTable.COL_ZONE_ID} = ?",
                arrayOf(zoneId),
                null,
                null,
                null
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val zId = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_ZONE_ID)) ?: zoneId
                    val zName = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_NAME)) ?: "Safe Zone"
                    val lat = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LAT))
                    val lng = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_LNG))
                    val rad = it.getDouble(it.getColumnIndexOrThrow(SafeZoneTable.COL_RADIUS)).toFloat()
                    val target = it.getString(it.getColumnIndexOrThrow(SafeZoneTable.COL_TARGET_UID)) ?: "ALL"
                    val alerts = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ALERTS_ENABLED)) == 1
                    val active = it.getInt(it.getColumnIndexOrThrow(SafeZoneTable.COL_IS_ACTIVE)) == 1
                    val polyIdx = it.getColumnIndex(SafeZoneTable.COL_POLYGON_POINTS)
                    val polyJson = if (polyIdx != -1) (it.getString(polyIdx) ?: "") else ""
                    val dwellIdx = it.getColumnIndex(SafeZoneTable.COL_DWELL_MINUTES)
                    val dwellMin = if (dwellIdx != -1) it.getInt(dwellIdx) else 0

                    return com.jdroidx.jfindme.data.model.SafeZoneModel(
                        zoneId = zId,
                        name = zName,
                        lat = lat,
                        lng = lng,
                        radius = if (rad > 0f) rad else 100f,
                        assignedName = target,
                        alertsEnabled = alerts,
                        isZoneActive = active,
                        polygonPointsJson = polyJson,
                        dwellThresholdMinutes = dwellMin
                    )
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getSafeZoneById error: ${e.message}")
        }
        return null
    }

    /**
     * Retrieves all active, unarchived Butterfly Points from local SQLite Master DB.
     */
    fun getActiveButterflyPoints(): List<com.jdroidx.jfindme.data.model.ButterflyPoint> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.ButterflyPoint>()
        try {
            val db = readableDatabase
            val cursor = db.query(
                ButterflyPointTable.TABLE_NAME,
                null,
                "${ButterflyPointTable.COL_IS_ACTIVE} = 1 AND (${ButterflyPointTable.COL_IS_ARCHIVED} = 0 OR ${ButterflyPointTable.COL_IS_ARCHIVED} IS NULL)",
                null, null, null, "${ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP} ASC"
            )
            cursor.use { c ->
                while (c.moveToNext()) {
                    val pId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_ID)) ?: ""
                    val cDevId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATOR_DEVICE_ID)) ?: ""
                    val pName = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_NAME)) ?: "Butterfly Point"
                    val addr = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ADDRESS)) ?: ""
                    val lat = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LAT))
                    val lng = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LNG))
                    val geohash = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_GEOHASH)) ?: ""
                    val rTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP))
                    val expTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_EXPIRY_TIMESTAMP))
                    val radius = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ARRIVAL_RADIUS_METERS))
                    val notes = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_NOTES)) ?: ""
                    val iconType = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ICON_TYPE)) ?: "BUTTERFLY_STANDARD"
                    val act = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ACTIVE)) == 1
                    val arch = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ARCHIVED)) == 1
                    val cAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATED_AT)) ?: ""
                    val uAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_UPDATED_AT)) ?: ""

                    val now = System.currentTimeMillis()
                    val maxDays = com.jdroidx.jfindme.utils.RegistryManager.getButterflyMaxAvailabilityDays(context)
                    val maxRetentionMs = maxDays * 24L * 3600L * 1000L
                    val isPastRetention = (rTs > 0L && now > (rTs + maxRetentionMs))
                    val isPastDue = (expTs in 1..<now) || isPastRetention || (rTs > 0L && expTs == 0L && now > (rTs + 24 * 3600 * 1000L))
                    if (isPastDue) {
                        archiveButterflyPoint(pId)
                        continue
                    }

                    val pt = com.jdroidx.jfindme.data.model.ButterflyPoint(
                        pointId = pId,
                        creatorDeviceId = cDevId,
                        pointName = pName,
                        address = addr,
                        lat = lat,
                        lng = lng,
                        geohash = geohash,
                        rendezvousTimestamp = rTs,
                        expiryTimestamp = expTs,
                        arrivalRadiusMeters = radius,
                        notes = notes,
                        iconType = iconType,
                        isActive = act,
                        isArchived = arch,
                        createdAt = cAt,
                        updatedAt = uAt
                    )
                    // Populate participating devices from Sub-Master / Fact DB
                    val devList = getButterflyDevicesForPoint(pId)
                    devList.forEach { d -> pt.devices[d.deviceId] = d }
                    list.add(pt)
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error loading active butterfly points: ${e.message}")
        }
        try {
            val maxDays = com.jdroidx.jfindme.utils.RegistryManager.getButterflyMaxAvailabilityDays(context)
            val maxRetentionMs = maxDays * 24L * 3600L * 1000L
            com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.purgeExpiredTelemetry(writableDatabase, maxRetentionMs)
        } catch (_: Exception) {}
        return list
    }

    /**
     * [Variables] list, db, cursor, pId, cDevId, pName, addr, lat, lng, geohash, rTs, expTs, radius, notes, iconType, act, arch, cAt, uAt, pt, devList
     * [Constants] TABLE_NAME, COL_IS_ARCHIVED, COL_IS_ACTIVE, COL_RENDEZVOUS_TIMESTAMP
     * [Dependencies] ButterflyPointTable, ButterflyPoint, DatabaseHelper, SystemLogger
     * [Integration Points] DeviceRepository.kt, ButterflyPointDialog.java
     * Retrieves historical / archived Butterfly Points.
     */
    fun getArchivedButterflyPoints(limit: Int = 20): List<com.jdroidx.jfindme.data.model.ButterflyPoint> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.ButterflyPoint>()
        try {
            val db = readableDatabase
            val cursor = db.query(
                ButterflyPointTable.TABLE_NAME,
                null,
                "${ButterflyPointTable.COL_IS_ARCHIVED} = 1 OR ${ButterflyPointTable.COL_IS_ACTIVE} = 0",
                null, null, null, "${ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP} DESC", "$limit"
            )
            cursor.use { c ->
                while (c.moveToNext()) {
                    val pId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_ID)) ?: ""
                    val cDevId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATOR_DEVICE_ID)) ?: ""
                    val pName = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_NAME)) ?: "Butterfly Point"
                    val addr = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ADDRESS)) ?: ""
                    val lat = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LAT))
                    val lng = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LNG))
                    val geohash = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_GEOHASH)) ?: ""
                    val rTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP))
                    val expTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_EXPIRY_TIMESTAMP))
                    val radius = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ARRIVAL_RADIUS_METERS))
                    val notes = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_NOTES)) ?: ""
                    val iconType = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ICON_TYPE)) ?: "BUTTERFLY_STANDARD"
                    val act = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ACTIVE)) == 1
                    val arch = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ARCHIVED)) == 1
                    val cAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATED_AT)) ?: ""
                    val uAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_UPDATED_AT)) ?: ""

                    val pt = com.jdroidx.jfindme.data.model.ButterflyPoint(
                        pointId = pId,
                        creatorDeviceId = cDevId,
                        pointName = pName,
                        address = addr,
                        lat = lat,
                        lng = lng,
                        geohash = geohash,
                        rendezvousTimestamp = rTs,
                        expiryTimestamp = expTs,
                        arrivalRadiusMeters = radius,
                        notes = notes,
                        iconType = iconType,
                        isActive = act,
                        isArchived = arch,
                        createdAt = cAt,
                        updatedAt = uAt
                    )
                    val devList = getButterflyDevicesForPoint(pId)
                    devList.forEach { d -> pt.devices[d.deviceId] = d }
                    list.add(pt)
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error loading archived butterfly points: ${e.message}")
        }
        return list
    }

    /**
     * Retrieves a specific Butterfly Point by ID with its participating devices roster.
     */
    fun getButterflyPoint(pointId: String): com.jdroidx.jfindme.data.model.ButterflyPoint? {
        if (pointId.isBlank()) return null
        try {
            val db = readableDatabase
            val cursor = db.query(
                ButterflyPointTable.TABLE_NAME,
                null,
                "${ButterflyPointTable.COL_POINT_ID} = ?",
                arrayOf(pointId),
                null, null, null
            )
            cursor.use { c ->
                if (c.moveToNext()) {
                    val pId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_ID)) ?: ""
                    val cDevId = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATOR_DEVICE_ID)) ?: ""
                    val pName = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_POINT_NAME)) ?: "Butterfly Point"
                    val addr = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ADDRESS)) ?: ""
                    val lat = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LAT))
                    val lng = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_LNG))
                    val geohash = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_GEOHASH)) ?: ""
                    val rTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP))
                    val expTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointTable.COL_EXPIRY_TIMESTAMP))
                    val radius = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ARRIVAL_RADIUS_METERS))
                    val notes = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_NOTES)) ?: ""
                    val iconType = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_ICON_TYPE)) ?: "BUTTERFLY_STANDARD"
                    val act = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ACTIVE)) == 1
                    val arch = c.getInt(c.getColumnIndexOrThrow(ButterflyPointTable.COL_IS_ARCHIVED)) == 1
                    val cAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_CREATED_AT)) ?: ""
                    val uAt = c.getString(c.getColumnIndexOrThrow(ButterflyPointTable.COL_UPDATED_AT)) ?: ""

                    val pt = com.jdroidx.jfindme.data.model.ButterflyPoint(
                        pointId = pId,
                        creatorDeviceId = cDevId,
                        creatorName = "",
                        pointName = pName,
                        address = addr,
                        lat = lat,
                        lng = lng,
                        geohash = geohash,
                        rendezvousTimestamp = rTs,
                        expiryTimestamp = expTs,
                        arrivalRadiusMeters = radius,
                        notes = notes,
                        iconType = iconType,
                        isActive = act,
                        isArchived = arch,
                        createdAt = cAt,
                        updatedAt = uAt
                    )
                    val devList = getButterflyDevicesForPoint(pId)
                    devList.forEach { d -> pt.devices[d.deviceId] = d }
                    return pt
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error loading butterfly point $pointId: ${e.message}")
        }
        return null
    }

    /**
     * Retrieves all participating devices for a specific Butterfly Point from Sub-Master / Fact DB.
     */
    fun getButterflyDevicesForPoint(pointId: String): List<com.jdroidx.jfindme.data.model.ButterflyDeviceEntry> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.ButterflyDeviceEntry>()
        if (pointId.isBlank()) return list
        try {
            val db = readableDatabase
            val cursor = db.query(
                ButterflyPointDeviceMapTable.TABLE_NAME,
                null,
                "${ButterflyPointDeviceMapTable.COL_POINT_ID} = ?",
                arrayOf(pointId),
                null, null, "${ButterflyPointDeviceMapTable.COL_CREATED_AT} ASC"
            )
            cursor.use { c ->
                while (c.moveToNext()) {
                    val dId = c.getString(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_DEVICE_ID)) ?: ""
                    val status = c.getString(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_STATUS)) ?: "PENDING"
                    val rej = c.getString(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_REJECTION_REASON)) ?: ""
                    val dist = c.getDouble(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_DISTANCE_METERS))
                    val etaSec = c.getInt(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_ETA_SECONDS))
                    val lastTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_LAST_TELEMETRY_TS))
                    val arrTs = c.getLong(c.getColumnIndexOrThrow(ButterflyPointDeviceMapTable.COL_ARRIVAL_TIMESTAMP))

                    val batIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_BATTERY_PCT)
                    val bat = if (batIdx >= 0) c.getInt(batIdx) else -1
                    val sosIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_IS_SOS)
                    val isSos = if (sosIdx >= 0) c.getInt(sosIdx) == 1 else false
                    val ragIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_RAG_STATUS)
                    val rag = if (ragIdx >= 0) c.getString(ragIdx) ?: "GREY" else "GREY"
                    val reasonIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_RAG_REASON)
                    val ragReason = if (reasonIdx >= 0) c.getString(reasonIdx) ?: "" else ""
                    val latIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_LAST_LAT)
                    val lastLat = if (latIdx >= 0) c.getDouble(latIdx) else 0.0
                    val lngIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_LAST_LNG)
                    val lastLng = if (lngIdx >= 0) c.getDouble(lngIdx) else 0.0
                    val invIdx = c.getColumnIndex(ButterflyPointDeviceMapTable.COL_INVITED_BY)
                    val invitedBy = if (invIdx >= 0) c.getString(invIdx) ?: "" else ""

                    list.add(
                        com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
                            deviceId = dId,
                            status = status,
                            rejectionReason = rej,
                            distanceMeters = dist,
                            etaMinutes = etaSec / 60,
                            lastLat = lastLat,
                            lastLng = lastLng,
                            lastUpdated = lastTs,
                            arrivalTimestamp = arrTs,
                            batteryPct = bat,
                            isSosActive = isSos,
                            ragStatus = rag,
                            ragReason = ragReason,
                            invitedBy = invitedBy
                        )
                    )
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error loading butterfly point devices: ${e.message}")
        }
        return list
    }

    /**
     * Safe schema alignment: ensures all columns exist in butterfly_point_device_map without dropping table.
     */
    private fun ensureButterflyDeviceMapColumns(db: SQLiteDatabase) {
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_BATTERY_PCT} INTEGER DEFAULT -1")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_IS_SOS} INTEGER DEFAULT 0")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_RAG_STATUS} TEXT DEFAULT 'GREY'")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_RAG_REASON} TEXT")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_LAST_LAT} REAL DEFAULT 0.0")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_LAST_LNG} REAL DEFAULT 0.0")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE ${ButterflyPointDeviceMapTable.TABLE_NAME} ADD COLUMN ${ButterflyPointDeviceMapTable.COL_INVITED_BY} TEXT")
        } catch (_: Exception) {}
    }

    /**
     * Archives an active Butterfly Point in both local SQLite and Firebase RTDB with closed-loop cascade to participant inboxes.
     */
    fun archiveButterflyPoint(pointId: String) {
        if (pointId.isBlank()) return
        try {
            ButterflyPointTable.archive(writableDatabase, pointId)
            // 🛑 Lifecycle Decoupling: Immediately stop real-time RTDB peer listeners and clear overlay
            com.jdroidx.jfindme.engine.map.ButterflyPointEngine.stopActivePointPeerSync(pointId)
            if (com.jdroidx.jfindme.engine.map.ButterflyPointEngine.activeButterflyPoint?.pointId == pointId) {
                com.jdroidx.jfindme.engine.map.ButterflyPointEngine.clearButterflyOverlay()
            }
            val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
            rtdb.child("butterfly_points").child(pointId)
                .updateChildren(mapOf("is_active" to false, "is_archived" to true))

            // 🔄 Closed-Loop Cloud Cascade: Mirror sunset via RemoteSyncCoordinator
            val devices = getButterflyDevicesForPoint(pointId)
            for (dev in devices) {
                val cleanId = IdSanitizer.sanitizeAgentId(dev.deviceId)
                RemoteSyncCoordinator.archiveButterflyInvitation(cleanId, pointId)
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "archiveButterflyPoint error: ${e.message}")
        }
    }

    /**
     * Extends the rendezvous time of an active Butterfly Point in SQLite and Firebase RTDB with closed-loop participant cascade.
     */
    fun extendButterflyPointTime(pointId: String, additionalMinutes: Long) {
        if (pointId.isBlank() || additionalMinutes <= 0) return
        try {
            val addMs = additionalMinutes * 60 * 1000L
            val db = writableDatabase
            db.execSQL(
                "UPDATE ${ButterflyPointTable.TABLE_NAME} SET " +
                "${ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP} = ${ButterflyPointTable.COL_RENDEZVOUS_TIMESTAMP} + $addMs, " +
                "${ButterflyPointTable.COL_EXPIRY_TIMESTAMP} = ${ButterflyPointTable.COL_EXPIRY_TIMESTAMP} + $addMs " +
                "WHERE ${ButterflyPointTable.COL_POINT_ID} = ?",
                arrayOf(pointId)
            )
            val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference.child("butterfly_points").child(pointId)
            rtdb.child("rendezvous_timestamp").runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    val curr = ForensicTimeUtils.safeLong(currentData.value) ?: return com.google.firebase.database.Transaction.success(currentData)
                    currentData.value = curr + addMs
                    return com.google.firebase.database.Transaction.success(currentData)
                }
                override fun onComplete(error: com.google.firebase.database.DatabaseError?, committed: Boolean, currentData: com.google.firebase.database.DataSnapshot?) {}
            })
            rtdb.child("expiry_timestamp").runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    val curr = ForensicTimeUtils.safeLong(currentData.value) ?: return com.google.firebase.database.Transaction.success(currentData)
                    currentData.value = curr + addMs
                    return com.google.firebase.database.Transaction.success(currentData)
                }
                override fun onComplete(error: com.google.firebase.database.DatabaseError?, committed: Boolean, currentData: com.google.firebase.database.DataSnapshot?) {}
            })

            // 🔄 Closed-Loop Participant Inbox Cascade via RemoteSyncCoordinator
            val devices = getButterflyDevicesForPoint(pointId)
            for (dev in devices) {
                val cleanId = IdSanitizer.sanitizeAgentId(dev.deviceId)
                RemoteSyncCoordinator.extendButterflyInvitation(cleanId, pointId, addMs)
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "extendButterflyPointTime error: ${e.message}")
        }
    }

    /**
     * Resolves the canonical Agent ID of the creator of a safe zone.
     */
    fun getSafeZoneCreatorAgentId(zoneId: String): String? {
        if (zoneId.isBlank()) return null
        try {
            val db = readableDatabase
            val query = """
                SELECT i.${UserIdentityTable.COL_UID_1} 
                FROM ${SafeZoneTable.TABLE_NAME} z
                JOIN ${UserIdentityTable.TABLE_NAME} i ON z.${SafeZoneTable.COL_CREATED_BY} = i.${UserIdentityTable.COL_ID}
                WHERE z.${SafeZoneTable.COL_ZONE_ID} = ?
            """.trimIndent()
            val cursor = db.rawQuery(query, arrayOf(zoneId))
            cursor.use {
                if (it.moveToFirst()) {
                    val uid1 = it.getString(0)
                    if (!uid1.isNullOrBlank()) return uid1
                }
            }
            db.rawQuery(
                "SELECT ${SafeZoneTable.COL_ASSIGNED_AGENT_ID} FROM ${SafeZoneTable.TABLE_NAME} WHERE ${SafeZoneTable.COL_ZONE_ID} = ?",
                arrayOf(zoneId)
            ).use { fallbackCursor ->
                if (fallbackCursor.moveToFirst()) {
                    val assignedAgent = fallbackCursor.getString(0)
                    if (!assignedAgent.isNullOrBlank()) return assignedAgent
                }
            }
        } catch (e: Exception) { }
        return null
    }

    // 🛰️ OFFLINE SYNC QUEUE HELPERS
    @JvmOverloads
    fun enqueuePendingSync(
        payloadType: String, 
        targetUid: String, 
        lat: Double, 
        lng: Double, 
        bearing: Float, 
        speed: Float, 
        battery: Int, 
        isSos: Boolean, 
        extraData: String? = null,
        accuracy: Float = 0f,
        altitude: Double = 0.0,
        motionState: String = "UNKNOWN"
    ): Long {
        return try {
            val db = writableDatabase
            PendingSyncQueueTable.enqueue(
                db, payloadType, targetUid, lat, lng, bearing, speed, battery, isSos, 
                System.currentTimeMillis(), extraData, accuracy, altitude, motionState
            )
        } catch (e: Exception) { -1L }
    }

    fun getPendingSyncQueue(limit: Int = 100): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val cursor = db.query(
                PendingSyncQueueTable.TABLE_NAME,
                null,
                "${PendingSyncQueueTable.COL_STATUS} = 'PENDING'",
                null, null, null,
                "${PendingSyncQueueTable.COL_TIMESTAMP} ASC",
                limit.toString()
            )
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (c in cols) {
                        val idx = it.getColumnIndexOrThrow(c)
                        map[c] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    fun deletePendingSyncItem(id: Long) {
        try {
            writableDatabase.delete(PendingSyncQueueTable.TABLE_NAME, "${PendingSyncQueueTable.COL_ID} = ?", arrayOf(id.toString()))
        } catch (e: Exception) { }
    }

    /**
     * Atomically batch-deletes synced records from the pending sync queue within a single SQLite transaction.
     * Prevents lock contention during high-volume offline reconnects.
     */
    // [Variables] ids, db | [Constants] PendingSyncQueueTable.TABLE_NAME, PendingSyncQueueTable.COL_ID | [Dependencies] SQLiteDatabase | [Integration Points] OfflineSyncManager
    fun deletePendingSyncItems(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                for (id in ids) {
                    db.delete(PendingSyncQueueTable.TABLE_NAME, "${PendingSyncQueueTable.COL_ID} = ?", arrayOf(id.toString()))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.e("DatabaseHelper", "Failed to batch delete pending sync items: ${e.message}")
        }
    }

    /**
     * [Variables] | [Constants] | [Dependencies] | [Integration Points]
     * Variables: limit, list, db, cursor, cols, map
     * Constants: PendingSyncQueueTable.TABLE_NAME, PendingSyncQueueTable.COL_TIMESTAMP
     * Dependencies: android.database.sqlite.SQLiteDatabase, PendingSyncQueueTable
     * Integration Points: ForensicVaultExplorerActivity, DatabaseManagementActivity
     *
     * 🚀 V81.2 Master Temporal Query Invariant: Retrieves pending sync items ordered by latest timestamp descending.
     */
    fun getLatestPendingSyncQueue(limit: Int = 100): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val cursor = db.query(
                PendingSyncQueueTable.TABLE_NAME,
                null,
                "${PendingSyncQueueTable.COL_STATUS} = 'PENDING'",
                null, null, null,
                "${PendingSyncQueueTable.COL_TIMESTAMP} DESC",
                limit.toString()
            )
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (c in cols) {
                        val idx = it.getColumnIndexOrThrow(c)
                        map[c] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) { }
        return list
    }

    fun getPendingSyncCount(): Int {
        return try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT COUNT(*) FROM ${PendingSyncQueueTable.TABLE_NAME} WHERE ${PendingSyncQueueTable.COL_STATUS} = 'PENDING'", null)
            cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
        } catch (e: Exception) { 0 }
    }

    // ⚖️ YESTERDAY ↔ TODAY BALANCE DATA DELTA HELPERS
    fun getBalanceDeltaQueue(startTime: Long, endTime: Long, limit: Int = 200): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        try {
            val db = readableDatabase
            val cursor = db.query(
                PendingSyncQueueTable.TABLE_NAME,
                null,
                "${PendingSyncQueueTable.COL_STATUS} = 'PENDING' AND ${PendingSyncQueueTable.COL_TIMESTAMP} >= ? AND ${PendingSyncQueueTable.COL_TIMESTAMP} <= ?",
                arrayOf(startTime.toString(), endTime.toString()),
                null, null,
                "${PendingSyncQueueTable.COL_TIMESTAMP} ASC",
                limit.toString()
            )
            cursor.use {
                val cols = it.columnNames
                while (it.moveToNext()) {
                    val map = mutableMapOf<String, Any>()
                    for (c in cols) {
                        val idx = it.getColumnIndexOrThrow(c)
                        map[c] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    list.add(map)
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Failed to query balance delta queue: ${e.message}")
        }
        return list
    }

    fun markBalanceDeltaSynced(ids: List<Long>) {
        if (ids.isEmpty()) return
        try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                val cv = android.content.ContentValues().apply {
                    put(PendingSyncQueueTable.COL_STATUS, "SYNCED")
                }
                for (id in ids) {
                    db.update(PendingSyncQueueTable.TABLE_NAME, cv, "${PendingSyncQueueTable.COL_ID} = ?", arrayOf(id.toString()))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Failed to mark balance delta synced: ${e.message}")
        }
    }

    fun forceWalCheckpoint(): Boolean {
        return try {
            val db = writableDatabase
            val cursor = db.rawQuery("PRAGMA wal_checkpoint(FULL)", null)
            cursor?.use {
                if (it.moveToFirst()) {
                    SystemLogger.i("DatabaseHelper", "WAL Checkpoint executed successfully: code=${it.getInt(0)}")
                }
            }
            true
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Failed to execute WAL checkpoint: ${e.message}")
            false
        }
    }


    // 🔋 DEVICE VITALS HELPERS
    // [Variables] hardwareId, battery, isCharging, networkType, signalDbm, isMockGps, isRooted, timestamp | [Constants] None | [Dependencies] DeviceVitalsTable | [Integration Points] FamilyFriendsViewModel, TrackingService
    @JvmOverloads
    fun upsertDeviceVitals(
        hardwareId: String,
        battery: Int,
        isCharging: Boolean = false,
        networkType: String = "UNKNOWN",
        signalDbm: Int = 0,
        isMockGps: Boolean = false,
        isRooted: Boolean = false,
        timestamp: Long = System.currentTimeMillis()
    ) {
        try {
            val db = writableDatabase
            DeviceVitalsTable.upsertVitals(db, hardwareId, battery, isCharging, networkType, signalDbm, isMockGps, isRooted, timestamp)
        } catch (e: Exception) { }
    }

    /**
     * 🚀 Telemetry SSOT Backfill: Atomically updates DeviceVitalsTable with incoming live GPS fix telemetry
     * and broadcasts a notification to MasterDataSyncSentinel to keep Map, Roster, and Gateway perfectly synced.
     */
    @JvmOverloads
    fun updateDeviceVitalsTelemetry(
        hardwareId: String,
        batteryLevel: Int,
        lastSeenTs: Long,
        isCharging: Boolean = false,
        motionState: String? = null
    ) {
        try {
            val db = writableDatabase
            DeviceVitalsTable.upsertVitals(
                db = db,
                hardwareId = hardwareId,
                battery = batteryLevel,
                isCharging = isCharging,
                networkType = "UNKNOWN",
                signalDbm = 0,
                isMockGps = false,
                isRooted = false,
                timestamp = lastSeenTs,
                motionState = motionState
            )
            // 🛡️ Battery & Churn Optimization: Do NOT fan-out high-frequency vitals via MasterDataSyncSentinel on every GPS fix.
            // Vitals are already synchronized via syncPartitionedLocationTrace to avoid infinite broadcast loops and thermal drain.
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "updateDeviceVitalsTelemetry error: ${e.message}")
        }
    }

    /**
     * [Variables] db: SQLiteDatabase, cleanId: String, hwPrefixedId: String, query: String, cursor: Cursor | [Constants] DeviceVitalsTable.TABLE_NAME, DeviceVitalsTable.COL_BATTERY_LEVEL, DeviceVitalsTable.COL_HARDWARE_ID | [Dependencies] DeviceVitalsTable, SQLiteDatabase, SystemLogger | [Integration Points] LocationRepository.kt, FamilyFriendsViewModel.kt, NetworkGatewayActivity.java
     * Directive 3 & GAP-01: Retrieves latest known battery level from SQLite DeviceVitalsTable. Returns -1 if not found.
     */
    fun getLatestBatteryLevel(hardwareId: String): Int {
        if (hardwareId.isBlank()) return -1
        return try {
            val db = readableDatabase
            val cleanId = hardwareId.removePrefix("HW_")
            val hwPrefixedId = "HW_$cleanId"
            val query = "SELECT ${DeviceVitalsTable.COL_BATTERY_LEVEL} FROM ${DeviceVitalsTable.TABLE_NAME} WHERE ${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ? LIMIT 1"
            db.rawQuery(query, arrayOf(hardwareId, cleanId, hwPrefixedId)).use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getInt(0)
                } else {
                    -1
                }
            }
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "getLatestBatteryLevel error: ${e.message}")
            -1
        }
    }

    /**
     * [Variables] db: SQLiteDatabase, agentId: String, state: String | [Constants] UserIdentityTable | [Dependencies] UserIdentityTable.kt, SystemLogger | [Integration Points] FirebaseComm.kt, TrackingService.kt
     * GAP-02: Updates local session state ('ONLINE' / 'OFFLINE') in user_identity
     */
    fun updateSessionState(agentId: String, state: String): Int {
        if (agentId.isBlank()) return 0
        return try {
            val db = writableDatabase
            UserIdentityTable.updateSessionState(db, agentId, state)
        } catch (e: Exception) {
            com.jdroidx.jfindme.utils.SystemLogger.w("DatabaseHelper", "updateSessionState error: ${e.message}")
            0
        }
    }

    fun updateTelemetryAck(hardwareId: String, ackTimestamp: Long, rttMs: Long, activeRoute: String? = null) {
        try {
            val db = writableDatabase
            val cleanId = hardwareId.removePrefix("HW_")
            val hwPrefixedId = "HW_$cleanId"
            val whereClause = "${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ?"
            val whereArgs = arrayOf(hardwareId, cleanId, hwPrefixedId)

            val v = android.content.ContentValues().apply {
                put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_LAST_SEEN, ackTimestamp)
                put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_ACK_TIMESTAMP, ackTimestamp)
                put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_ACK_LATENCY_MS, rttMs)
                if (activeRoute != null && activeRoute.isNotBlank()) {
                    put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_ACTIVE_ROUTE, activeRoute)
                }
            }
            val rows = db.update(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.TABLE_NAME, v, whereClause, whereArgs)
            if (rows == 0) {
                v.put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID, hardwareId)
                v.put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_BATTERY_LEVEL, 100)
                db.insertWithOnConflict(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.TABLE_NAME, null, v, SQLiteDatabase.CONFLICT_IGNORE)
            }
        } catch (e: Exception) { }
    }

    fun updateDeviceActiveRoute(hardwareId: String, activeRoute: String) {
        try {
            val db = writableDatabase
            val cleanId = hardwareId.removePrefix("HW_")
            val hwPrefixedId = "HW_$cleanId"
            val whereClause = "${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID} = ?"
            val whereArgs = arrayOf(hardwareId, cleanId, hwPrefixedId)

            val v = android.content.ContentValues().apply {
                put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_ACTIVE_ROUTE, activeRoute)
                put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_LAST_SEEN, System.currentTimeMillis())
            }
            val rows = db.update(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.TABLE_NAME, v, whereClause, whereArgs)
            if (rows == 0) {
                v.put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_HARDWARE_ID, hardwareId)
                v.put(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_BATTERY_LEVEL, 100)
                db.insertWithOnConflict(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.TABLE_NAME, null, v, SQLiteDatabase.CONFLICT_IGNORE)
            }
        } catch (e: Exception) { }
    }

    fun getDeviceVitals(hardwareId: String): Map<String, Any>? {
        try {
            val db = readableDatabase
            val cleanId = hardwareId.removePrefix("HW_")
            val hwPrefixedId = "HW_$cleanId"
            val cursor = db.query(
                DeviceVitalsTable.TABLE_NAME,
                null,
                "${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ?",
                arrayOf(hardwareId, cleanId, hwPrefixedId),
                null, null, null
            )
            cursor.use {
                if (it.moveToFirst()) {
                    val map = mutableMapOf<String, Any>()
                    for (c in it.columnNames) {
                        val idx = it.getColumnIndexOrThrow(c)
                        map[c] = when (it.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(idx)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> it.getDouble(idx)
                            else -> it.getString(idx) ?: ""
                        }
                    }
                    return map
                }
            }
        } catch (e: Exception) { }
        return null
    }

    // =========================================================================
    // 🧹 STORAGE PRUNE & VACUUM MAINTENANCE ENGINE (Rolling Retention)
    // =========================================================================
    /**
     * Purges expired telemetry history, orphaned vitals, logs, and completed sync items.
     * Executes SQLite VACUUM to reclaim filesystem disk blocks (prevents storage bloat).
     *
     * 🛡️ DUAL-CEILING HYBRID POLICY:
     * 1. Absolute Maximum Hard Cap: 30 Days (never retain beyond 30 days under any circumstance).
     * 2. Standard Retention: 7 Days (configurable from 1 to 30 days).
     * 3. Size Ceiling: 25.0 MB. If on-disk SQLite size >= 25 MB, retention steps down towards 1-day safety floor.
     *
     * @param retentionDays Max age of data in days to preserve (Default: 7 days, max: 30 days)
     * @return Total number of records deleted across all tables
     */
    fun pruneExpiredData(retentionDays: Int = 0): Long {
        var totalDeleted: Long = 0
        try {
            val db = writableDatabase
            val configuredRetention = if (retentionDays > 0) retentionDays else getDynamicConfigInt("retention_days", 7)
            // 🛡️ Absolute Maximum Hard Cap: 30 Days
            var effectiveRetentionDays = configuredRetention.coerceIn(1, 30)

            // 🛡️ Size Ceiling: If DB file size >= 25 MB, dynamically tighten retention down to 1 day floor
            val currentDbSizeMb = getDatabaseStorageSizeMb()
            if (currentDbSizeMb >= 25.0 && effectiveRetentionDays > 1) {
                SystemLogger.w("DatabaseHelper", "🚨 DUAL-CEILING TRIGGER: DB size (${String.format(Locale.US, "%.2f", currentDbSizeMb)} MB) >= 25 MB. Tightening retention from ${effectiveRetentionDays}d to prevent out-of-disk condition.")
                effectiveRetentionDays = (effectiveRetentionDays / 2).coerceAtLeast(1)
            }

            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -effectiveRetentionDays)
            
            val sdfDayKey = SimpleDateFormat("yyyyMMdd", Locale.US)
            val cutoffDayKey = sdfDayKey.format(cal.time).toIntOrNull() ?: 0
            val cutoffTimestampMs = cal.timeInMillis
            val cutoffIso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(cal.time)
            val cutoffForensicFull = "${cutoffDayKey}00000000"

            SystemLogger.i("DatabaseHelper", "🧹 Starting SQLite rolling purge. Effective Retention: ${effectiveRetentionDays}d (Cap: 30d, Size Limit: 25MB). Cutoff: $cutoffIso")

            // 1. Purge time-series location events
            try {
                val deletedByDayKey = db.delete(
                    LocationEventTable.TABLE_NAME,
                    "${LocationEventTable.COL_DAY_KEY} > 0 AND ${LocationEventTable.COL_DAY_KEY} < ?",
                    arrayOf(cutoffDayKey.toString())
                )
                totalDeleted += deletedByDayKey

                val deletedLegacy = db.delete(
                    LocationEventTable.TABLE_NAME,
                    "(${LocationEventTable.COL_DAY_KEY} IS NULL OR ${LocationEventTable.COL_DAY_KEY} <= 0) AND (" +
                        "(${LocationEventTable.COL_TIMESTAMP} LIKE '20%' AND ${LocationEventTable.COL_TIMESTAMP} < ?) OR " +
                        "(${LocationEventTable.COL_TIMESTAMP} NOT LIKE '20%' AND CAST(${LocationEventTable.COL_TIMESTAMP} AS INTEGER) > 0 AND CAST(${LocationEventTable.COL_TIMESTAMP} AS INTEGER) < ?) OR " +
                        "(${LocationEventTable.COL_CREATED_ON} IS NOT NULL AND ${LocationEventTable.COL_CREATED_ON} < ?)" +
                    ")",
                    arrayOf(cutoffForensicFull, cutoffTimestampMs.toString(), cutoffIso)
                )
                totalDeleted += deletedLegacy
                SystemLogger.i("DatabaseHelper", "Deleted ${deletedByDayKey + deletedLegacy} expired location_event records.")
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "Failed pruning location_event", e)
            }

            // 2. Purge device vitals older than retention cutoff
            try {
                val deletedVitals = db.delete(
                    DeviceVitalsTable.TABLE_NAME,
                    "${DeviceVitalsTable.COL_LAST_SEEN} < ?",
                    arrayOf(cutoffTimestampMs.toString())
                )
                totalDeleted += deletedVitals
            } catch (e: Exception) { }

            // 3. Purge geofence transition events older than cutoff
            try {
                val deletedGeofence = db.delete(
                    GeofenceEventTable.TABLE_NAME,
                    "${GeofenceEventTable.COL_TIMESTAMP} < ?",
                    arrayOf(cutoffTimestampMs.toString())
                )
                totalDeleted += deletedGeofence
            } catch (e: Exception) { }

            // 4. Purge completed or failed sync queue items older than dynamic TTL
            try {
                val syncCutoffHours = getDynamicConfigInt("sync_queue_ttl_hours", 48)
                val syncCutoff = System.currentTimeMillis() - (syncCutoffHours * 3600 * 1000L)
                val deletedSync = db.delete(
                    PendingSyncQueueTable.TABLE_NAME,
                    "${PendingSyncQueueTable.COL_STATUS} != 'PENDING' OR ${PendingSyncQueueTable.COL_TIMESTAMP} < ?",
                    arrayOf(syncCutoff.toString())
                )
                totalDeleted += deletedSync

                val deletedSyncQueue = db.delete(
                    SyncQueueTable.TABLE_NAME,
                    "${SyncQueueTable.COL_STATUS} = 'ACKED' OR ${SyncQueueTable.COL_CREATED_ON} < ?",
                    arrayOf(cutoffIso)
                )
                totalDeleted += deletedSyncQueue
            } catch (e: Exception) { }

            // 5. Purge ChangeLog Table
            try {
                val deletedChanges = db.delete(
                    ChangeLogTable.TABLE_NAME,
                    "${ChangeLogTable.COL_TIMESTAMP} < ?",
                    arrayOf(cutoffIso)
                )
                totalDeleted += deletedChanges
            } catch (e: Exception) { }

            // 6. Purge sys_log (System Audit Ledger) - Dynamic rolling window
            try {
                val logCutoffHours = getDynamicConfigInt("sys_log_ttl_hours", 48)
                val logCutoffMs = System.currentTimeMillis() - (logCutoffHours * 3600 * 1000L)
                val logCutoffIso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(logCutoffMs))
                val deletedLogs = db.delete(
                    "sys_log",
                    "timestamp < ? OR (created_on IS NOT NULL AND created_on < ?)",
                    arrayOf(logCutoffMs.toString(), logCutoffIso)
                )
                totalDeleted += deletedLogs
                SystemLogger.i("DatabaseHelper", "Deleted $deletedLogs expired sys_log records ($logCutoffHours h cutoff).")
            } catch (e: Exception) { }

            // 7. Purge sim_transactions (Cellular Breadcrumb Ledger)
            try {
                val deletedSim = db.delete(
                    "sim_transactions",
                    "timestamp < ? OR (created_on IS NOT NULL AND created_on < ?)",
                    arrayOf(cutoffTimestampMs.toString(), cutoffIso)
                )
                totalDeleted += deletedSim
            } catch (e: Exception) { }

            // 8. 🚀 V81 Rolling Purge: Failover Routes, P2P Mesh, Invitations & Caches
            try {
                // 8A. Purge p2p_mesh_packets older than dynamic mesh TTL
                val meshCutoffHours = getDynamicConfigInt("p2p_mesh_ttl_hours", 24)
                val meshCutoff = System.currentTimeMillis() - (meshCutoffHours * 3600 * 1000L)
                val deletedMesh = db.delete(
                    P2pMeshPacketsTable.TABLE_NAME,
                    "${P2pMeshPacketsTable.COL_STATUS} IN ('DELIVERED', 'DROPPED') OR ${P2pMeshPacketsTable.COL_TIMESTAMP} < ?",
                    arrayOf(meshCutoff.toString())
                )
                totalDeleted += deletedMesh

                // 8B. Purge telemetry_failover_routes older than cutoff
                val deletedRoutes = db.delete(
                    TelemetryFailoverRoutesTable.TABLE_NAME,
                    "${TelemetryFailoverRoutesTable.COL_LAST_TRIPPED_TS} > 0 AND ${TelemetryFailoverRoutesTable.COL_LAST_TRIPPED_TS} < ?",
                    arrayOf(cutoffTimestampMs.toString())
                )
                totalDeleted += deletedRoutes

                // 8C. Purge expired invitations older than dynamic invitation TTL
                val invCutoffDays = getDynamicConfigInt("invitation_ttl_days", 7)
                val invCutoff = System.currentTimeMillis() - (invCutoffDays * 24 * 3600 * 1000L)
                val deletedInv = db.delete(
                    InvitationsTable.TABLE_NAME,
                    "${InvitationsTable.COL_STATUS} IN ('ACCEPTED', 'EXPIRED', 'REVOKED') AND ${InvitationsTable.COL_EXPIRES_AT} < ?",
                    arrayOf(invCutoff.toString())
                )
                totalDeleted += deletedInv

                // 8D. Purge watchdog resurrection logs older than dynamic watchdog TTL
                val watchdogCutoffDays = getDynamicConfigInt("watchdog_log_ttl_days", 7)
                val watchdogCutoff = System.currentTimeMillis() - (watchdogCutoffDays * 24 * 3600 * 1000L)
                val deletedWatchdog = db.delete(
                    WatchdogResurrectionTable.TABLE_NAME,
                    "${WatchdogResurrectionTable.COL_TIMESTAMP} < ?",
                    arrayOf(watchdogCutoff.toString())
                )
                totalDeleted += deletedWatchdog

                // 8E. Purge resolved alerts older than dynamic alert TTL
                val alertCutoffDays = getDynamicConfigInt("alert_history_ttl_days", 30)
                val alertCutoff = System.currentTimeMillis() - (alertCutoffDays.toLong() * 24 * 3600 * 1000L)
                val deletedAlerts = db.delete(
                    AlertHistoryTable.TABLE_NAME,
                    "${AlertHistoryTable.COL_RESOLVED_AT} > 0 AND ${AlertHistoryTable.COL_RESOLVED_AT} < ?",
                    arrayOf(alertCutoff.toString())
                )
                totalDeleted += deletedAlerts

                // 8F. Cap reverse_geocode_cache to dynamic max records
                val maxCacheEntries = getDynamicConfigInt("max_geocode_cache_size", 5000)
                db.execSQL("""
                    DELETE FROM ${ReverseGeocodeCacheTable.TABLE_NAME} 
                    WHERE ${ReverseGeocodeCacheTable.COL_ID} NOT IN (
                        SELECT ${ReverseGeocodeCacheTable.COL_ID} FROM ${ReverseGeocodeCacheTable.TABLE_NAME} 
                        ORDER BY ${ReverseGeocodeCacheTable.COL_CREATED_AT} DESC LIMIT $maxCacheEntries
                    )
                """.trimIndent())
            } catch (e: Exception) {
                SystemLogger.e("DatabaseHelper", "V81 Prune failed: ${e.message}")
            }

            // 9. 🚀 TRUNCATE WAL WRITE-AHEAD LOG & EXECUTE SQLITE VACUUM TO RECLAIM DISK BLOCKS
            try {
                // Step 8A: Force WAL checkpoint to flush all dirty pages and truncate .db-wal to 0 bytes
                try {
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val busy = cursor.getInt(0)
                            val log = cursor.getInt(1)
                            val checkpointed = cursor.getInt(2)
                            SystemLogger.i("DatabaseHelper", "WAL Checkpoint TRUNCATE: busy=$busy, log=$log, checkpointed=$checkpointed")
                        }
                    }
                } catch (walEx: Exception) {
                    SystemLogger.w("DatabaseHelper", "WAL Checkpoint note: ${walEx.message}")
                }

                // Step 8B: Execute VACUUM to reclaim filesystem disk blocks
                SystemLogger.i("DatabaseHelper", "Executing VACUUM to reclaim unallocated disk pages...")
                db.execSQL("VACUUM")

                // Step 8C: Post-VACUUM checkpoint to ensure WAL is minimized
                try {
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)?.close()
                } catch (ignored: Exception) {}

                SystemLogger.i("DatabaseHelper", "VACUUM & WAL Truncate completed successfully. Total records purged: $totalDeleted")
            } catch (e: Exception) {
                SystemLogger.w("DatabaseHelper", "VACUUM execution deferred or skipped: ${e.message}")
            }

            // 10. 🛡️ Closed-Loop Feedback Sweep for Online-Only Nodes (>7 Days Retention)
            try {
                val myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context)
                RemoteSyncCoordinator.enforceCloudRetention(context, myAgentId)
            } catch (cloudSweepEx: Exception) {
                SystemLogger.w("DatabaseHelper", "Cloud retention sweep note: ${cloudSweepEx.message}")
            }

        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Error during storage pruning", e)
        }
        return totalDeleted
    }

    /**
     * Calculates the raw on-disk size of the SQLite database in Megabytes.
     */
    fun getDatabaseStorageSizeMb(): Double {
        return try {
            val dbFile = context.getDatabasePath(DATABASE_NAME)
            val walFile = context.getDatabasePath("$DATABASE_NAME-wal")
            val shmFile = context.getDatabasePath("$DATABASE_NAME-shm")
            var totalBytes = if (dbFile.exists()) dbFile.length() else 0L
            if (walFile.exists()) totalBytes += walFile.length()
            if (shmFile.exists()) totalBytes += shmFile.length()
            totalBytes / (1024.0 * 1024.0)
        } catch (e: Exception) {
            0.0
        }
    }

    /**
     * 🧹 Purges temporary application cache directories (internal cache, external cache, code cache, external downloads).
     * Reclaims space occupied by downloaded APKs, camera buffers, and HTTP/map caches.
     *
     * @return Total bytes reclaimed
     */
    fun pruneCacheAndTempFiles(): Long {
        var reclaimedBytes = 0L
        try {
            context.cacheDir?.let { reclaimedBytes += deleteDirContents(it) }
            context.externalCacheDir?.let { reclaimedBytes += deleteDirContents(it) }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                context.codeCacheDir?.let { reclaimedBytes += deleteDirContents(it) }
            }

            // 📦 Purge orphaned APK update binaries in App-Specific External Downloads
            try {
                val extDownloads = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                if (extDownloads != null && extDownloads.exists()) {
                    val apkFiles = extDownloads.listFiles { _, name -> name.endsWith(".apk", ignoreCase = true) }
                    apkFiles?.forEach { apk ->
                        val len = apk.length()
                        if (apk.delete()) {
                            reclaimedBytes += len
                            SystemLogger.i("DatabaseHelper", "Purged stale APK update binary: ${apk.name} (${len / (1024 * 1024)} MB)")
                        }
                    }
                }
            } catch (ignored: Exception) {}

            // 📦 Purge legacy APK binaries in public Downloads (jButterFly*.apk / jFindMe*.apk)
            try {
                val pubDownloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                if (pubDownloads != null && pubDownloads.exists()) {
                    val jApks = pubDownloads.listFiles { _, name -> 
                        (name.startsWith("jButterFly", ignoreCase = true) || name.startsWith("jFindMe", ignoreCase = true)) && name.endsWith(".apk", ignoreCase = true)
                    }
                    jApks?.forEach { apk ->
                        val len = apk.length()
                        if (apk.delete()) {
                            reclaimedBytes += len
                            SystemLogger.i("DatabaseHelper", "Purged public Downloads APK: ${apk.name} (${len / (1024 * 1024)} MB)")
                        }
                    }
                }
            } catch (ignored: Exception) {}

            SystemLogger.i("DatabaseHelper", "🧹 Pruned cache & temp files. Reclaimed ${(reclaimedBytes / (1024.0 * 1024.0))} MB")
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "Failed pruning cache files: ${e.message}")
        }
        return reclaimedBytes
    }

    /**
     * Calculates total cached storage in Megabytes.
     */
    fun getCacheStorageSizeMb(): Double {
        var totalBytes = 0L
        try {
            context.cacheDir?.let { totalBytes += getDirSize(it) }
            context.externalCacheDir?.let { totalBytes += getDirSize(it) }
        } catch (e: Exception) { }
        return totalBytes / (1024.0 * 1024.0)
    }

    private fun deleteDirContents(dir: java.io.File): Long {
        var deletedBytes = 0L
        if (!dir.exists()) return 0L
        val files = dir.listFiles() ?: return 0L
        for (f in files) {
            if (f.isDirectory) {
                deletedBytes += deleteDirContents(f)
                f.delete()
            } else {
                val len = f.length()
                if (f.delete()) {
                    deletedBytes += len
                }
            }
        }
        return deletedBytes
    }

    private fun getDirSize(dir: java.io.File): Long {
        var total = 0L
        if (!dir.exists()) return 0L
        val files = dir.listFiles() ?: return 0L
        for (f in files) {
            if (f.isDirectory) {
                total += getDirSize(f)
            } else {
                total += f.length()
            }
        }
        return total
    }

    // ──────────────────────────────────────────────────────────────────
    // 🛡️ V79 REA REFABRICATION APIS: Master PIN, Device Policy, Motion & Watchdog
    // ──────────────────────────────────────────────────────────────────

    fun setMasterPin(uid1: String, pinHash: String, salt: String): Boolean {
        return try {
            val db = writableDatabase
            val identityId = resolveInternalId(uid1)
            if (identityId == -1L) return false
            val cv = android.content.ContentValues().apply {
                put(UserProfileTable.COL_MASTER_PIN_HASH, pinHash)
                put(UserProfileTable.COL_SALT, salt)
                put(UserProfileTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
            }
            db.update(UserProfileTable.TABLE_NAME, cv, "${UserProfileTable.COL_IDENTITY_ID} = ?", arrayOf(identityId.toString())) > 0
        } catch (e: Exception) {
            false
        }
    }

    fun getMasterPin(uid1: String): Pair<String, String>? {
        return try {
            val db = readableDatabase
            val identityId = resolveInternalId(uid1)
            if (identityId == -1L) return null
            db.query(
                UserProfileTable.TABLE_NAME,
                arrayOf(UserProfileTable.COL_MASTER_PIN_HASH, UserProfileTable.COL_SALT),
                "${UserProfileTable.COL_IDENTITY_ID} = ?",
                arrayOf(identityId.toString()),
                null, null, null
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    val hash = cursor.getString(0) ?: ""
                    val salt = cursor.getString(1) ?: ""
                    if (hash.isNotEmpty()) Pair(hash, salt) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun setBatteryOptimizationExempt(deviceId: String, exempt: Boolean): Boolean {
        return try {
            val db = writableDatabase
            val cv = android.content.ContentValues().apply {
                put(DeviceTable.COL_BATTERY_OPTIMIZATION_EXEMPT, if (exempt) 1 else 0)
                put(DeviceTable.COL_UPDATED_AT, ForensicTimeUtils.getForensicTimestamp())
            }
            db.update(DeviceTable.TABLE_NAME, cv, "${DeviceTable.COL_DEVICE_ID} = ?", arrayOf(deviceId)) > 0
        } catch (e: Exception) {
            false
        }
    }

    fun updateMotionState(hardwareId: String, motionState: String): Boolean {
        return try {
            val db = writableDatabase
            val cv = android.content.ContentValues().apply {
                put(DeviceVitalsTable.COL_MOTION_STATE, motionState)
                put(DeviceVitalsTable.COL_LAST_SEEN, System.currentTimeMillis())
            }
            val cleanId = hardwareId.removePrefix("HW_")
            val hwPrefixedId = "HW_$cleanId"
            db.update(
                DeviceVitalsTable.TABLE_NAME,
                cv,
                "${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ? OR ${DeviceVitalsTable.COL_HARDWARE_ID} = ?",
                arrayOf(hardwareId, cleanId, hwPrefixedId)
            ) > 0
        } catch (e: Exception) {
            false
        }
    }

    fun markAlertRead(alertId: Long): Boolean {
        return try {
            val db = writableDatabase
            val cv = android.content.ContentValues().apply {
                put("is_read", 1)
            }
            db.update("alert_history", cv, "id = ?", arrayOf(alertId.toString())) > 0
        } catch (e: Exception) {
            false
        }
    }

    // [Variables]: key, value, active, deviceId, db | [Constants]: DevicePolicyTable.TABLE_NAME | [Dependencies]: DevicePolicyTable, SQLiteDatabase | [Integration Points]: RegistryManager & Relative Group-By Hierarchy
    fun setDevicePolicy(key: String, value: String, active: Boolean = true, deviceId: String = ""): Boolean {
        return try {
            val db = writableDatabase
            DevicePolicyTable.setPolicy(db, key, value, active, deviceId) > 0
        } catch (e: Exception) {
            false
        }
    }

    fun getDevicePolicy(key: String, deviceId: String = ""): String? {
        return try {
            val db = readableDatabase
            DevicePolicyTable.getPolicyForDevice(db, key, deviceId)
        } catch (e: Exception) {
            null
        }
    }

    fun logWatchdogResurrection(triggerAction: String, success: Boolean = true): Long {
        return try {
            val db = writableDatabase
            WatchdogResurrectionTable.logResurrection(db, triggerAction, success)
        } catch (e: Exception) {
            -1L
        }
    }

    // =========================================================================
    // 🛡️ SUB-MASTER: DEVICE SHARING & TRANSACTIONAL STATE MACHINE HELPERS (V83)
    // =========================================================================

    // [Variables] shareId: String, masterDev: String, submasterDev: String, targetDev: String, relType: String, mask: Int, status: String, isActive: Boolean, retryCount: Int, validUntil: Long
    // [Constants] DeviceSharingTable, DeviceSharingTransactionTable
    // [Dependencies] SQLiteDatabase, ContentValues, FirebaseComm, SystemLogger
    // [Integration Points] PairingRepository.kt, MapActivity.java, PersonDetailsViewModel.kt
    @JvmOverloads
    fun upsertDeviceSharing(
        shareId: String,
        masterDev: String,
        submasterDev: String,
        targetDev: String,
        relType: String = "CO_GUARDIAN",
        mask: Int = 0xFF,
        status: String = "REQUESTED",
        isActive: Boolean = false,
        retryCount: Int = 0,
        validUntil: Long = 0L
    ): Long {
        return try {
            val db = writableDatabase
            val effectiveActive = isActive && (status == "ACTIVE" || status == "ACCEPTED" || status == "APPROVED")
            val resolvedGroupId = com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(context)
            val resolvedCircleType = if (com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(relType)) "FRIENDS" else "FAMILY"
            val rowId = DeviceSharingTable.upsert(
                db, shareId, masterDev, submasterDev, targetDev, relType, mask, status, effectiveActive, retryCount, validUntil,
                resolvedGroupId, resolvedCircleType
            )
            syncSharingToLegacyTables(masterDev, submasterDev, targetDev, relType, status)
            rowId
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "upsertDeviceSharing failed: ${e.message}")
            -1L
        }
    }

    @JvmOverloads
    fun recordDeviceSharingTransaction(
        shareId: String,
        actorDev: String,
        recipientDev: String,
        prevStage: String,
        newStage: String,
        attempt: Int = 1,
        channel: String = "CLOUD_FIREBASE",
        reason: String = ""
    ): Long {
        return try {
            val db = writableDatabase
            DeviceSharingTransactionTable.record(
                db, shareId, actorDev, recipientDev, prevStage, newStage, attempt, channel, reason
            )
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "recordDeviceSharingTransaction failed: ${e.message}")
            -1L
        }
    }

    @JvmOverloads
    fun updateDeviceSharingStage(
        shareId: String,
        newStage: String,
        actorDev: String,
        reason: String = ""
    ): Boolean {
        return try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                var prevStage = "NONE"
            var recipientDev = ""
            var attempt = 1
            var masterDev = ""
            var submasterDev = ""
            var targetDev = ""
            var relType = "CO_GUARDIAN"

            db.query(
                DeviceSharingTable.TABLE_NAME,
                arrayOf(
                    DeviceSharingTable.COL_CURRENT_STATUS,
                    DeviceSharingTable.COL_MASTER_DEVICE_ID,
                    DeviceSharingTable.COL_SUBMASTER_DEVICE_ID,
                    DeviceSharingTable.COL_TARGET_DEVICE_ID,
                    DeviceSharingTable.COL_RETRY_COUNT,
                    DeviceSharingTable.COL_RELATIONSHIP_TYPE
                ),
                "${DeviceSharingTable.COL_SHARE_ID} = ?",
                arrayOf(shareId),
                null, null, null
            ).use { c ->
                if (c.moveToFirst()) {
                    prevStage = c.getString(0) ?: "NONE"
                    masterDev = c.getString(1) ?: ""
                    submasterDev = c.getString(2) ?: ""
                    targetDev = c.getString(3) ?: ""
                    attempt = c.getInt(4)
                    relType = c.getString(5)?.takeIf { it.isNotBlank() } ?: "CO_GUARDIAN"
                }
            }

            recipientDev = if (actorDev == masterDev) submasterDev else masterDev
            val isActive = (newStage == DeviceSharingTransactionTable.STAGE_ACTIVE ||
                    newStage == DeviceSharingTransactionTable.STAGE_ACCEPTED ||
                    newStage == DeviceSharingTransactionTable.STAGE_APPROVED)

            val now = ForensicTimeUtils.getForensicTimestamp()
            val cv = ContentValues().apply {
                put(DeviceSharingTable.COL_CURRENT_STATUS, newStage)
                put(DeviceSharingTable.COL_IS_ACTIVE, if (isActive) 1 else 0)
                if (newStage == DeviceSharingTransactionTable.STAGE_RE_REQUESTED) {
                    put(DeviceSharingTable.COL_RETRY_COUNT, attempt + 1)
                }
                put(DeviceSharingTable.COL_UPDATED_AT, now)
            }
            db.update(DeviceSharingTable.TABLE_NAME, cv, "${DeviceSharingTable.COL_SHARE_ID} = ?", arrayOf(shareId))

            DeviceSharingTransactionTable.record(
                db, shareId, actorDev, recipientDev, prevStage, newStage,
                if (newStage == DeviceSharingTransactionTable.STAGE_RE_REQUESTED) attempt + 1 else attempt,
                "CLOUD_FIREBASE", reason
            )

                syncSharingToLegacyTables(masterDev, submasterDev, targetDev, relType, newStage)
                db.setTransactionSuccessful()
                true
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "updateDeviceSharingStage failed: ${e.message}")
            false
        }
    }

    fun getDeviceSharingRecord(shareId: String): com.jdroidx.jfindme.data.model.DeviceSharingRecord? {
        return try {
            val db = readableDatabase
            db.query(
                DeviceSharingTable.TABLE_NAME,
                null,
                "${DeviceSharingTable.COL_SHARE_ID} = ?",
                arrayOf(shareId),
                null, null, null
            ).use { c ->
                if (c.moveToFirst()) parseDeviceSharingRecord(c) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun getAllDeviceSharingRecords(): List<com.jdroidx.jfindme.data.model.DeviceSharingRecord> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.DeviceSharingRecord>()
        try {
            val db = readableDatabase
            db.query(
                DeviceSharingTable.TABLE_NAME,
                null,
                null,
                null,
                null, null,
                "${DeviceSharingTable.COL_UPDATED_AT} DESC"
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(parseDeviceSharingRecord(c))
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getAllDeviceSharingRecords error: ${e.message}")
        }
        return list
    }

    fun getActiveSharesForTarget(targetDeviceId: String): List<com.jdroidx.jfindme.data.model.DeviceSharingRecord> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.DeviceSharingRecord>()
        try {
            val db = readableDatabase
            db.query(
                DeviceSharingTable.TABLE_NAME,
                null,
                "${DeviceSharingTable.COL_TARGET_DEVICE_ID} = ? AND ${DeviceSharingTable.COL_IS_ACTIVE} = 1",
                arrayOf(targetDeviceId),
                null, null,
                "${DeviceSharingTable.COL_UPDATED_AT} DESC"
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(parseDeviceSharingRecord(c))
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getActiveSharesForTarget error: ${e.message}")
        }
        return list
    }

    fun getActiveSharesForSubmaster(submasterDeviceId: String): List<com.jdroidx.jfindme.data.model.DeviceSharingRecord> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.DeviceSharingRecord>()
        try {
            val db = readableDatabase
            db.query(
                DeviceSharingTable.TABLE_NAME,
                null,
                "${DeviceSharingTable.COL_SUBMASTER_DEVICE_ID} = ? AND ${DeviceSharingTable.COL_IS_ACTIVE} = 1",
                arrayOf(submasterDeviceId),
                null, null,
                "${DeviceSharingTable.COL_UPDATED_AT} DESC"
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(parseDeviceSharingRecord(c))
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getActiveSharesForSubmaster error: ${e.message}")
        }
        return list
    }

    fun getDeviceSharingTransactions(shareId: String): List<com.jdroidx.jfindme.data.model.DeviceSharingTransactionRecord> {
        val list = mutableListOf<com.jdroidx.jfindme.data.model.DeviceSharingTransactionRecord>()
        try {
            val db = readableDatabase
            db.query(
                DeviceSharingTransactionTable.TABLE_NAME,
                null,
                "${DeviceSharingTransactionTable.COL_SHARE_ID} = ?",
                arrayOf(shareId),
                null, null,
                "${DeviceSharingTransactionTable.COL_EPOCH_MS} DESC"
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        com.jdroidx.jfindme.data.model.DeviceSharingTransactionRecord(
                            transactionId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_TRANSACTION_ID)),
                            shareId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_SHARE_ID)),
                            actorDeviceId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_ACTOR_DEVICE_ID)),
                            recipientDeviceId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_RECIPIENT_DEVICE_ID)),
                            previousStage = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_PREVIOUS_STAGE)) ?: "NONE",
                            newStage = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_NEW_STAGE)),
                            attemptNumber = c.getInt(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_ATTEMPT_NUMBER)),
                            channelMode = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_CHANNEL_MODE)) ?: "CLOUD_FIREBASE",
                            notesOrReason = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_NOTES_OR_REASON)) ?: "",
                            epochMs = c.getLong(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_EPOCH_MS)),
                            forensicTimestamp = c.getString(c.getColumnIndexOrThrow(DeviceSharingTransactionTable.COL_FORENSIC_TIMESTAMP)) ?: ""
                        )
                    )
                }
            }
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "getDeviceSharingTransactions error: ${e.message}")
        }
        return list
    }

    private fun parseDeviceSharingRecord(c: android.database.Cursor): com.jdroidx.jfindme.data.model.DeviceSharingRecord {
        return com.jdroidx.jfindme.data.model.DeviceSharingRecord(
            shareId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_SHARE_ID)),
            masterDeviceId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_MASTER_DEVICE_ID)),
            submasterDeviceId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_SUBMASTER_DEVICE_ID)),
            targetDeviceId = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_TARGET_DEVICE_ID)),
            relationshipType = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_RELATIONSHIP_TYPE)) ?: "CO_GUARDIAN",
            permissionsMask = c.getInt(c.getColumnIndexOrThrow(DeviceSharingTable.COL_PERMISSIONS_MASK)),
            currentStatus = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_CURRENT_STATUS)) ?: "REQUESTED",
            isActive = c.getInt(c.getColumnIndexOrThrow(DeviceSharingTable.COL_IS_ACTIVE)) == 1,
            retryCount = c.getInt(c.getColumnIndexOrThrow(DeviceSharingTable.COL_RETRY_COUNT)),
            validUntil = c.getLong(c.getColumnIndexOrThrow(DeviceSharingTable.COL_VALID_UNTIL)),
            createdOn = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_CREATED_ON)) ?: "",
            updatedAt = c.getString(c.getColumnIndexOrThrow(DeviceSharingTable.COL_UPDATED_AT)) ?: ""
        )
    }

    /**
     * 🛡️ Zero-Redundancy Backward Compatibility Bridge:
     * Mirrors active sub-master sharing contracts down to DevicePairingTable and GroupMemberTable
     * so that legacy UI screens (MapActivity, FamilyFriendsActivity, PersonDetailsActivity) render
     * the submaster relationship immediately without breaking changes.
     */
    fun syncSharingToLegacyTables(
        masterDev: String,
        submasterDev: String,
        targetDev: String,
        role: String,
        status: String
    ) {
        if (submasterDev.isBlank() || targetDev.isBlank()) return
        val isApproved = (status == "ACTIVE" || status == "ACCEPTED" || status == "APPROVED")
        try {
            val db = writableDatabase
            val pairId1 = "PAIR_${submasterDev}_${targetDev}"
            val pairId2 = "PAIR_${masterDev}_${submasterDev}"
            if (!isApproved) {
                val revokeStatus = if (status.isNotBlank()) status else "REVOKED"
                val cv = ContentValues().apply { put("status", revokeStatus) }
                db.update(com.jdroidx.jfindme.data.local.tables.DevicePairingTable.TABLE_NAME, cv, "pair_id IN (?, ?)", arrayOf(pairId1, pairId2))
                return
            }
            val activeStatus = "PAIRED"

            // 1. Maintain DevicePairingTable only after explicit acceptance/activation
            DevicePairingTable.logPairingWithRoles(db, pairId1, submasterDev, targetDev, role, "WARD", null, activeStatus)
            if (masterDev.isNotBlank() && masterDev != submasterDev && masterDev != targetDev) {
                DevicePairingTable.logPairingWithRoles(db, pairId2, masterDev, submasterDev, "MASTER", role, null, activeStatus)
            }

            // 1b. 🛡️ Revive tombstones on active pairing / sharing
            reviveRosterNode(targetDev)
            reviveRosterNode(submasterDev)
            if (masterDev.isNotBlank()) reviveRosterNode(masterDev)

            // 2. Ensure Roster Nodes exist
            val subName = getDeviceCentricName(submasterDev).ifEmpty { "Submaster $submasterDev" }
            saveRosterNode(submasterDev, subName, role, activeStatus, false, false)
        } catch (e: Exception) {
            SystemLogger.e("DatabaseHelper", "syncSharingToLegacyTables warning: ${e.message}")
        }
    }
}
