package com.jdroidx.jfindme.utils

import android.content.Context
import android.util.Log
import com.jdroidx.jfindme.data.local.DatabaseHelper
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * SystemLogger: Enterprise-grade logging with standardized tagging and color-coded simulation.
 * ASYNC PROTOCOL: All IO is offloaded to a background thread pool to protect MainLooper stability.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "SystemLogger"
 * [Dependencies]       : Context, Log, DatabaseHelper
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
object SystemLogger {
    private const val GLOBAL_TAG = "jFindMe_SysLog"
    private const val MAX_LOG_AGE_DAYS = 7L
    private var appContext: Context? = null
    
    // 🚀 ASYNC ENGINE: Single thread ensures sequential processing without UI deadlocks
    private val logExecutor = Executors.newSingleThreadExecutor()

    @JvmStatic
    fun init(context: Context) {
        val wasNull = appContext == null
        appContext = context.applicationContext
        if (wasNull) {
            writeDiagnosticLine("SystemLogger", "Logger natively initialized. File Appender Online.")
        }
    }

    private fun writeDiagnosticLine(level: String, msg: String, throwable: Throwable? = null) {
        val ctx = appContext ?: return
        try {
            val logDir = File(ctx.getExternalFilesDir(null), "PlayStoreLogs")
            if (!logDir.exists()) logDir.mkdirs()
            val dfDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
            val time = dfDate.format(Date())
            val targetFile = File(logDir, "jfindme_playstore_debug.txt")
            
            // GAP-009: Log rotation to preserve historical forensic data (max 5 files of 2MB each)
            if (targetFile.exists() && targetFile.length() > 2 * 1024 * 1024) {
                for (i in 4 downTo 1) {
                    val src = File(logDir, "jfindme_playstore_debug_$i.txt")
                    val dst = File(logDir, "jfindme_playstore_debug_${i+1}.txt")
                    if (src.exists()) {
                        src.renameTo(dst)
                    }
                }
                val dst1 = File(logDir, "jfindme_playstore_debug_1.txt")
                targetFile.renameTo(dst1)
            }
            
            val writer = FileWriter(targetFile, true)
            writer.append("[$time] [$level] $msg\n")
            if (throwable != null) {
                writer.append(android.util.Log.getStackTraceString(throwable))
                writer.append("\n")
            }
            writer.flush()
            writer.close()
        } catch (e: Exception) {
            // Failsafe empty catch so app logic doesn't crash if Storage is fully blocked natively!
        }
    }

    // [Variables] rateLimitMap, suppressedCountMap | [Constants] RATE_LIMIT_WINDOW_MS, MAX_RATE_CACHE_SIZE | [Dependencies] ConcurrentHashMap | [Integration Points] SystemLogger.emit
    private const val RATE_LIMIT_WINDOW_MS = 10_000L
    private const val MAX_RATE_CACHE_SIZE = 128
    private val lastLogTimestamps = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val suppressedCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private fun isLogcatEnabled(): Boolean {
        val ctx = appContext ?: return com.jdroidx.jfindme.BuildConfig.DEBUG
        return com.jdroidx.jfindme.BuildConfig.DEBUG || ctx.getSharedPreferences("system_registry", Context.MODE_PRIVATE).getBoolean("developer_logging_enabled", false)
    }

    private fun shouldEmit(level: String, tag: String, msg: String): String? {
        val key = "$level|$tag|${msg.take(120)}"
        val now = System.currentTimeMillis()
        val prev = lastLogTimestamps[key]
        if (prev != null && (now - prev) < RATE_LIMIT_WINDOW_MS) {
            suppressedCounts[key] = (suppressedCounts[key] ?: 0) + 1
            return null
        }
        if (lastLogTimestamps.size >= MAX_RATE_CACHE_SIZE) {
            lastLogTimestamps.clear()
            suppressedCounts.clear()
        }
        lastLogTimestamps[key] = now
        val dropped = suppressedCounts.remove(key) ?: 0
        return if (dropped > 0) "$msg (suppressed $dropped repeats in ${RATE_LIMIT_WINDOW_MS / 1000}s)" else msg
    }

    private fun emit(level: String, tag: String, msg: String, throwable: Throwable? = null) {
        val finalMsg = shouldEmit(level, tag, msg) ?: return
        val logcatActive = isLogcatEnabled()
        val isPersistentLevel = (level == "W" || level == "E")

        if (logcatActive || isPersistentLevel) {
            logExecutor.execute {
                writeDiagnosticLine("$level/$GLOBAL_TAG:$tag", finalMsg, throwable)
                // Avoid recursive writableDatabase access when logging from DB schema/table callbacks
                if (tag != "DatabaseHelper" && tag != "SafeZoneTable") {
                    val dbMsg = if (throwable != null) "$finalMsg \n ${Log.getStackTraceString(throwable)}" else finalMsg
                    appContext?.let { DatabaseHelper.getInstance(it).saveSysLog(level, tag, dbMsg) }
                }
            }
        }
        if (logcatActive) {
            val fullTag = "$GLOBAL_TAG:$tag"
            when (level) {
                "D" -> Log.d(fullTag, finalMsg)
                "I" -> Log.i(fullTag, finalMsg)
                "W" -> Log.w(fullTag, finalMsg)
                "E" -> Log.e(fullTag, finalMsg, throwable)
            }
        }
    }

    @JvmStatic fun d(tag: String, msg: String) = emit("D", tag, msg)
    @JvmStatic fun i(tag: String, msg: String) = emit("I", tag, msg)
    @JvmStatic fun w(tag: String, msg: String) = emit("W", tag, msg)

    @JvmStatic
    @JvmOverloads
    fun e(tag: String, msg: String, throwable: Throwable? = null) = emit("E", tag, msg, throwable)

    // --- 🚀 PHASE 5: ENTERPRISE PHYSICAL TEXT FILE PROTOCOL ---
    
    @JvmStatic
    @JvmOverloads
    fun writeAuditDiagnostic(context: Context?, header: String, content: String, isRedAlert: Boolean = false) {
        val ctx = context ?: appContext ?: return
        logExecutor.execute {
            try {
                val logDir = File(ctx.getExternalFilesDir(null), "AuditLogs_7DayMatrix")
                if (!logDir.exists()) logDir.mkdirs()
                purgeLegacyLogs(logDir)

                val dfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val dfTime = SimpleDateFormat("HH:mm:ss", Locale.US)
                val now = Date()

                val fileName = "AuditLog_${dfDate.format(now)}.html"
                val targetFile = File(logDir, fileName)
                
                val colorHex = if (isRedAlert) "#FF5252" else "#4CAF50"
                val statusHtml = if (isRedAlert) "<b><font color=\"$colorHex\">[FATAL ALERT DETECTED]</font></b>" else "<b><font color=\"$colorHex\">[SYSTEM SECURE]</font></b>"
                
                val safeContent = content.replace("\n", "<br>")
                
                val htmlEntry = """
                    <div style="margin-bottom: 30px;">
                       <small><font color="#AAAAAA">[LOG TIMESTAMP: ${dfDate.format(now)} ${dfTime.format(now)}]</font></small><br>
                       <b><u>[DIAGNOSTIC CATEGORY: $header]</u></b><br>
                       ${statusHtml}<br><br>
                       <font color="$colorHex">$safeContent</font><br><br>
                       <hr color="#555555" size="1">
                    </div>
                """.trimIndent() + "\n"

                val writer = FileWriter(targetFile, true)
                writer.append(htmlEntry)
                writer.flush()
                writer.close()
                
                if (isLogcatEnabled()) {
                    Log.i("DiskLogger", "Secured Trace to Archive: $fileName")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    @JvmStatic
    fun readConsolidatedAuditLogs(context: Context): String {
        val externalDir = context.getExternalFilesDir(null)
        if (externalDir == null) return "<b><font color='#FF5252'>[ERROR] External Storage Unmounted or Restricted.</font></b>"
        
        val logDir = File(externalDir, "AuditLogs_7DayMatrix")
        if (!logDir.exists()) {
            logDir.mkdirs() // Ensure directory exists for future audits
            return "<b><font color='#AAAAAA'>[ARCHIVE EMPTY] No Enterprise Logs Generated.</font></b>"
        }
        
        val files = logDir.listFiles()?.filter { it.name.startsWith("AuditLog_") && it.name.endsWith(".html") }?.sortedByDescending { it.name }
        if (files.isNullOrEmpty()) return "<b><font color='#AAAAAA'>[ARCHIVE EMPTY] No Enterprise Logs Generated.</font></b>"

        val masterBuilder = StringBuilder()
        for (f in files) {
            try {
                masterBuilder.append("<h3><font color='#FFFFFF'>FILE SIGNATURE: ${f.name}</font></h3><br>")
                masterBuilder.append(f.readText())
            } catch (e: Exception) {}
        }
        return masterBuilder.toString()
    }

    private fun purgeLegacyLogs(logDir: File) {
        appContext?.let { ctx -> DatabaseHelper.getInstance(ctx).purgeSysLogs() }
        val files = logDir.listFiles() ?: return
        val cutoffTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(MAX_LOG_AGE_DAYS)
        for (file in files) {
            if (file.lastModified() < cutoffTime) {
                file.delete()
                if (isLogcatEnabled()) {
                    Log.w("DiskLogger", "Purged expired 7-Day Asset: ${file.name}")
                }
            }
        }
    }
}
