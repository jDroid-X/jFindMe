package com.jdroidx.jfindme.data.local.tables

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject

/**
 * ============================================================================
 * [Variables]          : id, senderUid, senderName, messageType, title, body, priority, isRead, targetLat, targetLng, metadataJson, createdAt
 * [Constants]          : TABLE_NAME = "inbox_messages"
 * [Dependencies]       : SQLiteDatabase, ContentValues, JSONObject
 * [Integration Points] : DatabaseHelper, InboxViewModel, InboxActivity
 * ============================================================================
 * 🗄️ Transaction Layer (3-Layer DB): Unified Inbox Messages & Notifications with Metadata
 */
object InboxMessageTable {
    const val TABLE_NAME = "inbox_messages"

    const val COL_ID = "id"
    const val COL_SENDER_UID = "sender_uid"
    const val COL_SENDER_NAME = "sender_name"
    const val COL_MESSAGE_TYPE = "message_type" // MEETING_POINT, SOS, GEOFENCE, SYSTEM
    const val COL_TITLE = "title"
    const val COL_BODY = "body"
    const val COL_PRIORITY = "priority" // HIGH, MEDIUM, LOW
    const val COL_IS_READ = "is_read"
    const val COL_TARGET_LAT = "target_lat"
    const val COL_TARGET_LNG = "target_lng"
    const val COL_METADATA_JSON = "metadata_json"
    const val COL_CREATED_AT = "created_at"

    const val CREATE_TABLE_SQL = """
        CREATE TABLE IF NOT EXISTS $TABLE_NAME (
            $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
            $COL_SENDER_UID TEXT,
            $COL_SENDER_NAME TEXT NOT NULL,
            $COL_MESSAGE_TYPE TEXT NOT NULL,
            $COL_TITLE TEXT NOT NULL,
            $COL_BODY TEXT NOT NULL,
            $COL_PRIORITY TEXT NOT NULL DEFAULT 'MEDIUM',
            $COL_IS_READ INTEGER NOT NULL DEFAULT 0,
            $COL_TARGET_LAT REAL DEFAULT 0.0,
            $COL_TARGET_LNG REAL DEFAULT 0.0,
            $COL_METADATA_JSON TEXT DEFAULT '{}',
            $COL_CREATED_AT INTEGER NOT NULL
        )
    """

    data class InboxMessage(
        val id: Long = 0L,
        val senderUid: String = "",
        val senderName: String = "System",
        val messageType: String = "SYSTEM",
        val title: String = "",
        val body: String = "",
        val priority: String = "MEDIUM",
        val isRead: Boolean = false,
        val targetLat: Double = 0.0,
        val targetLng: Double = 0.0,
        val metadataJson: String = "{}",
        val createdAt: Long = System.currentTimeMillis()
    )

    fun createTable(db: SQLiteDatabase) {
        db.execSQL(CREATE_TABLE_SQL)
    }

    fun insert(db: SQLiteDatabase, msg: InboxMessage): Long {
        createTable(db)
        val cv = ContentValues().apply {
            put(COL_SENDER_UID, msg.senderUid)
            put(COL_SENDER_NAME, msg.senderName)
            put(COL_MESSAGE_TYPE, msg.messageType)
            put(COL_TITLE, msg.title)
            put(COL_BODY, msg.body)
            put(COL_PRIORITY, msg.priority)
            put(COL_IS_READ, if (msg.isRead) 1 else 0)
            put(COL_TARGET_LAT, msg.targetLat)
            put(COL_TARGET_LNG, msg.targetLng)
            put(COL_METADATA_JSON, msg.metadataJson)
            put(COL_CREATED_AT, msg.createdAt)
        }
        return db.insert(TABLE_NAME, null, cv)
    }

    fun getAll(db: SQLiteDatabase, typeFilter: String? = null): List<InboxMessage> {
        createTable(db)
        val list = mutableListOf<InboxMessage>()
        val selection = if (!typeFilter.isNullOrBlank() && typeFilter != "ALL") "$COL_MESSAGE_TYPE = ?" else null
        val selectionArgs = if (selection != null) arrayOf(typeFilter) else null
        db.query(TABLE_NAME, null, selection, selectionArgs, null, null, "$COL_CREATED_AT DESC").use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    InboxMessage(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        senderUid = cursor.getString(cursor.getColumnIndexOrThrow(COL_SENDER_UID)) ?: "",
                        senderName = cursor.getString(cursor.getColumnIndexOrThrow(COL_SENDER_NAME)) ?: "System",
                        messageType = cursor.getString(cursor.getColumnIndexOrThrow(COL_MESSAGE_TYPE)) ?: "SYSTEM",
                        title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)) ?: "",
                        body = cursor.getString(cursor.getColumnIndexOrThrow(COL_BODY)) ?: "",
                        priority = cursor.getString(cursor.getColumnIndexOrThrow(COL_PRIORITY)) ?: "MEDIUM",
                        isRead = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_READ)) == 1,
                        targetLat = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_TARGET_LAT)),
                        targetLng = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_TARGET_LNG)),
                        metadataJson = cursor.getString(cursor.getColumnIndexOrThrow(COL_METADATA_JSON)) ?: "{}",
                        createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT))
                    )
                )
            }
        }
        return list
    }

    fun markAsRead(db: SQLiteDatabase, id: Long): Int {
        val cv = ContentValues().apply { put(COL_IS_READ, 1) }
        return db.update(TABLE_NAME, cv, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun markAllAsRead(db: SQLiteDatabase): Int {
        val cv = ContentValues().apply { put(COL_IS_READ, 1) }
        return db.update(TABLE_NAME, cv, "$COL_IS_READ = 0", null)
    }

    fun deleteById(db: SQLiteDatabase, id: Long): Int {
        return db.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getUnreadCount(db: SQLiteDatabase): Int {
        createTable(db)
        db.rawQuery("SELECT COUNT(*) FROM $TABLE_NAME WHERE $COL_IS_READ = 0", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun seedIfEmpty(db: SQLiteDatabase) {
        createTable(db)
        db.rawQuery("SELECT COUNT(*) FROM $TABLE_NAME", null).use { c ->
            if (c.moveToFirst() && c.getInt(0) > 0) return
        }
        val now = System.currentTimeMillis()
        insert(db, InboxMessage(
            senderUid = "SYSTEM",
            senderName = "jFindMe Guard",
            messageType = "SYSTEM",
            title = "Inbox & 3-Layer DB Active",
            body = "Unified Inbox is monitoring Meeting Points, SOS Alerts, and Geofence events.",
            priority = "LOW",
            isRead = false,
            metadataJson = JSONObject().put("source", "Bootloader").toString(),
            createdAt = now - 60_000L
        ))
    }
}
