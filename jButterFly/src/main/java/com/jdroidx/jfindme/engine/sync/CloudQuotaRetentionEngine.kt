package com.jdroidx.jfindme.engine.sync

import android.content.Context
import androidx.lifecycle.MutableLiveData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.remote.FirebaseComm
import com.jdroidx.jfindme.utils.DeviceIdentityHelper
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * ============================================================================
 * [Variables]            : context, agentId, retentionDays, thresholdPct, monthlyExchangeBytes, estimatedStoredBytes
 * [Constants]            : TAG, PREFS_NAME, MS_PER_DAY
 * [Dependencies]         : FirebaseComm, DatabaseHelper, RegistryManager, DeviceIdentityHelper, SystemLogger
 * [Integration Points]   : FirebaseComm, DatabaseMaintenanceWorker, OfflineSyncManager, SettingsActivity
 * [OOPS MVC Structure]   : Model/Engine SSOT for RTDB Quota Telemetry, Configurable >Threshold Circuit Breaker & Retention Pruner
 * [Valuebase Decoupling] : All caps, thresholds, cadence, and batch limits read dynamically from RegistryManager
 * [Performance Validation]: Bounded limitToFirst(batchLimit) queries + atomic multi-path null-deletes
 * ============================================================================
 */
object CloudQuotaRetentionEngine {

    private const val TAG = "CloudQuotaRetentionEngine"
    private const val PREFS_NAME = "system_registry"
    private const val KEY_MONTH_BUCKET = "rtdb_quota_month_bucket"
    private const val KEY_MONTH_EXCHANGE_BYTES = "rtdb_quota_month_exchange_bytes"
    private const val KEY_ESTIMATED_STORED_BYTES = "rtdb_quota_estimated_stored_bytes"
    private const val KEY_LAST_CLOUD_PRUNE_MS = "rtdb_last_cloud_prune_ms"
    private const val KEY_RETENTION_WARNING_ACTIVE = "rtdb_retention_over_90_warning"

    private const val MS_PER_DAY = 24L * 3600L * 1000L

    data class QuotaStatus(
        val planTier: String,
        val retentionDays: Int,
        val thresholdPct: Int,
        val monthlyExchangeBytes: Long,
        val monthlyExchangeCapBytes: Long,
        val estimatedStoredBytes: Long,
        val storageCapBytes: Long,
        val exchangeUsagePct: Double,
        val storageUsagePct: Double,
        val projectedMonthlyFillPct: Double,
        val isOver90Percent: Boolean,
        val isRetentionOver90Percent: Boolean,
        val recommendedRetentionDays: Int,
        val warningMessage: String?
    )

    val quotaWarningLiveData = MutableLiveData<QuotaStatus?>(null)

    private fun currentMonthBucket(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    @JvmStatic
    fun estimateUpdatesBytes(updates: Map<String, Any?>): Long {
        var total = 0L
        for ((k, v) in updates) {
            total += k.toByteArray(Charsets.UTF_8).size + (v?.toString()?.toByteArray(Charsets.UTF_8)?.size ?: 4) + 8L
        }
        return total
    }

    @JvmStatic
    fun recordBytesExchanged(context: Context, bytes: Long) {
        if (bytes <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bucket = currentMonthBucket()
        val savedBucket = prefs.getString(KEY_MONTH_BUCKET, "")
        val current = if (savedBucket == bucket) prefs.getLong(KEY_MONTH_EXCHANGE_BYTES, 0L) else 0L
        prefs.edit()
            .putString(KEY_MONTH_BUCKET, bucket)
            .putLong(KEY_MONTH_EXCHANGE_BYTES, current + bytes)
            .apply()
    }

    @JvmStatic
    fun estimateAndPersistStoredBytes(context: Context): Long {
        return try {
            val db = DatabaseHelper.getInstance(context)
            val localDbBytes = (db.getDatabaseStorageSizeMb() * 1024.0 * 1024.0).toLong().coerceAtLeast(0L)
            val activeGroup = RegistryManager.getEffectiveActiveGroup(context)
            val groupFleetCount = db.getOfflineRoster()
                .count { node ->
                    val grp = node["active_group"]?.toString() ?: node["group_id"]?.toString() ?: ""
                    activeGroup.isBlank() || grp.equals(activeGroup, ignoreCase = true)
                }
                .coerceAtLeast(1)
            val estimatedCloudBytes = (localDbBytes / 3L) + (groupFleetCount.toLong() * 32768L)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_ESTIMATED_STORED_BYTES, estimatedCloudBytes)
                .apply()
            estimatedCloudBytes
        } catch (_: Exception) {
            0L
        }
    }

    @JvmStatic
    @JvmOverloads
    fun evaluateQuotaStatus(context: Context, overrideRetentionDays: Int = -1): QuotaStatus {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bucket = currentMonthBucket()
        val savedBucket = prefs.getString(KEY_MONTH_BUCKET, "")
        val monthlyExchangeBytes = if (savedBucket == bucket) prefs.getLong(KEY_MONTH_EXCHANGE_BYTES, 0L) else 0L
        val estimatedStoredBytes = prefs.getLong(KEY_ESTIMATED_STORED_BYTES, 0L).let {
            if (it > 0L) it else estimateAndPersistStoredBytes(context)
        }

        val planTier = RegistryManager.getFirebasePlanTier(context)
        val thresholdPct = RegistryManager.getQuotaWarnThresholdPct(context)
        val thresholdDouble = thresholdPct.toDouble()
        val monthlyCapGb = RegistryManager.getSparkMonthlyDownloadGb(context).coerceAtLeast(1)
        val monthlyExchangeCapBytes = monthlyCapGb.toLong() * 1024L * 1024L * 1024L
        val storageCapBytes = RegistryManager.getRtdbStorageCapMb(context).toLong() * 1024L * 1024L

        val retentionDays = if (overrideRetentionDays > 0) {
            overrideRetentionDays.coerceIn(1, 30)
        } else {
            RegistryManager.getStorageRetentionDays(context).coerceIn(1, 30)
        }

        val exchangeUsagePct = (monthlyExchangeBytes.toDouble() / monthlyExchangeCapBytes.toDouble()) * 100.0
        val storageUsagePct = (estimatedStoredBytes.toDouble() / storageCapBytes.toDouble()) * 100.0

        val dayOfMonth = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val dailyExchangeRate = monthlyExchangeBytes.toDouble() / dayOfMonth.toDouble()
        val projectedMonthlyExchangePct = ((dailyExchangeRate * 30.0) / monthlyExchangeCapBytes.toDouble()) * 100.0

        val currentRetentionBase = RegistryManager.getStorageRetentionDays(context).coerceIn(1, 30)
        val scaledStoragePct = storageUsagePct * (retentionDays.toDouble() / currentRetentionBase.toDouble())
        val projectedMonthlyFillPct = maxOf(exchangeUsagePct, projectedMonthlyExchangePct, scaledStoragePct)

        val isOverThreshold = exchangeUsagePct >= thresholdDouble || storageUsagePct >= thresholdDouble
        val isRetentionOverThreshold = projectedMonthlyFillPct > thresholdDouble

        val recommendedDays = when {
            !isRetentionOverThreshold -> retentionDays
            retentionDays > 15 && (projectedMonthlyFillPct * (15.0 / retentionDays)) <= thresholdDouble -> 15
            retentionDays > 7 && (projectedMonthlyFillPct * (7.0 / retentionDays)) <= thresholdDouble -> 7
            retentionDays > 3 && (projectedMonthlyFillPct * (3.0 / retentionDays)) <= thresholdDouble -> 3
            else -> 1
        }

        val warningMsg = if (isOverThreshold || isRetentionOverThreshold) {
            "RTDB quota/retention projection is ${String.format(Locale.US, "%.1f", projectedMonthlyFillPct)}% (>${thresholdPct}% monthly capacity). " +
                "Reduce retention period from $retentionDays days to $recommendedDays days and purge high-volume history."
        } else {
            null
        }

        prefs.edit().putBoolean(KEY_RETENTION_WARNING_ACTIVE, isRetentionOverThreshold || isOverThreshold).apply()

        val status = QuotaStatus(
            planTier = planTier,
            retentionDays = retentionDays,
            thresholdPct = thresholdPct,
            monthlyExchangeBytes = monthlyExchangeBytes,
            monthlyExchangeCapBytes = monthlyExchangeCapBytes,
            estimatedStoredBytes = estimatedStoredBytes,
            storageCapBytes = storageCapBytes,
            exchangeUsagePct = exchangeUsagePct,
            storageUsagePct = storageUsagePct,
            projectedMonthlyFillPct = projectedMonthlyFillPct,
            isOver90Percent = isOverThreshold,
            isRetentionOver90Percent = isRetentionOverThreshold,
            recommendedRetentionDays = recommendedDays,
            warningMessage = warningMsg
        )
        if (warningMsg != null) {
            quotaWarningLiveData.postValue(status)
        }
        return status
    }

    /**
     * Runs quota evaluation + high-volume RTDB retention purge in one coordinated sweep.
     * If storage/exchange >= configured threshold, automatically trims effective retention to recommendedDays.
     */
    @JvmStatic
    @JvmOverloads
    fun runCloudRetentionAndQuotaCheck(
        context: Context,
        forcePurge: Boolean = false,
        onComplete: ((purgedCount: Int, status: QuotaStatus) -> Unit)? = null
    ) {
        estimateAndPersistStoredBytes(context)
        val status = evaluateQuotaStatus(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastPrune = prefs.getLong(KEY_LAST_CLOUD_PRUNE_MS, 0L)
        val pruneIntervalMs = RegistryManager.getCloudPruneIntervalHours(context).toLong() * 3600L * 1000L

        if (!forcePurge && !status.isOver90Percent && (now - lastPrune) < pruneIntervalMs) {
            onComplete?.invoke(0, status)
            return
        }

        val effectiveDays = if (status.isOver90Percent) {
            status.recommendedRetentionDays
        } else {
            status.retentionDays
        }

        val selfId = DeviceIdentityHelper.getOrGenerateAgentId(context)?.trim().orEmpty()
        if (selfId.isBlank() || FirebaseAuth.getInstance().currentUser == null) {
            onComplete?.invoke(0, status)
            return
        }

        prefs.edit().putLong(KEY_LAST_CLOUD_PRUNE_MS, now).apply()
        purgeExpiredCloudData(context, selfId, effectiveDays) { purged ->
            if (status.warningMessage != null) {
                SystemLogger.w(TAG, status.warningMessage)
            }
            onComplete?.invoke(purged, status)
        }
    }

    /**
     * Purges expired high-volume nodes in RTDB using bounded queries (Spark-safe):
     * 1. /History/{agentId}/history
     * 2. /devices/{agentId}/history
     * 3. /devices/{agentId}/Change_Log/{category}
     * 4. /devices/{agentId}/alerts
     * 5. /Version_Update/{agentId} (preserving 'latest' & 'master_release')
     * 6. /relationships/{groupId}/signals (scoped to active & roster groups)
     */
    @JvmStatic
    @JvmOverloads
    fun purgeExpiredCloudData(
        context: Context,
        agentId: String,
        retentionDaysOverride: Int = -1,
        onComplete: ((Int) -> Unit)? = null
    ) {
        if (FirebaseAuth.getInstance().currentUser == null || agentId.isBlank()) {
            onComplete?.invoke(0)
            return
        }

        val cleanId = DeviceIdentityHelper.toCanonicalAgentId(agentId)
        val retentionDays = if (retentionDaysOverride > 0) {
            retentionDaysOverride.coerceIn(1, 30)
        } else {
            RegistryManager.getStorageRetentionDays(context).coerceIn(1, 30)
        }
        val batchLimit = RegistryManager.getCloudPruneBatchLimit(context)
        val cutoffEpoch = System.currentTimeMillis() - (retentionDays.toLong() * MS_PER_DAY)
        val totalPurged = AtomicInteger(0)
        val pendingTasks = AtomicInteger(6)

        fun finishOne() {
            if (pendingTasks.decrementAndGet() <= 0) {
                val purged = totalPurged.get()
                SystemLogger.i(TAG, "Cloud RTDB retention sweep complete (>${retentionDays}d): purged $purged nodes.")
                onComplete?.invoke(purged)
            }
        }

        // 1. /History/{agentId}/history (inverted-key: oldest entries are at the tail)
        pruneByAge(
            FirebaseComm.getDeepHistoryRef(cleanId).child("history"),
            cutoffEpoch,
            batchLimit,
            useTailForInvertedKeys = true,
            totalPurged
        ) { finishOne() }

        // 2. /devices/{agentId}/history (inverted-key: oldest entries are at the tail)
        pruneByAge(
            FirebaseComm.getHistoryRef(cleanId),
            cutoffEpoch,
            batchLimit,
            useTailForInvertedKeys = true,
            totalPurged
        ) { finishOne() }

        // 3. /devices/{agentId}/Change_Log/{category}
        FirebaseComm.getChangeLogRef(cleanId).limitToFirst(batchLimit).addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val updates = mutableMapOf<String, Any?>()
                for (catSnap in snapshot.children) {
                    val catKey = catSnap.key ?: continue
                    for (logSnap in catSnap.children) {
                        val logKey = logSnap.key ?: continue
                        val ts = FirebaseComm.safeLong(logSnap.child("epoch_ms").value)
                            ?: FirebaseComm.safeLong(logSnap.child("timestamp").value)
                            ?: 0L
                        if (ts > 0L && ts < cutoffEpoch) {
                            updates["$catKey/$logKey"] = null
                        }
                    }
                }
                if (updates.isNotEmpty()) {
                    FirebaseComm.getChangeLogRef(cleanId).updateChildren(updates)
                    totalPurged.addAndGet(updates.size)
                }
                finishOne()
            }
            override fun onCancelled(error: DatabaseError) { finishOne() }
        })

        // 4. /devices/{agentId}/alerts (supports both epoch_ms Long and formatted String timestamp)
        pruneByAge(
            FirebaseComm.getAlertsRef(cleanId),
            cutoffEpoch,
            batchLimit,
            useTailForInvertedKeys = false,
            totalPurged
        ) { finishOne() }

        // 5. /Version_Update/{agentId} (preserve 'latest' & 'master_release')
        FirebaseComm.getVersionUpdatesDeviceRef(cleanId).limitToFirst(batchLimit)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val updates = mutableMapOf<String, Any?>()
                    for (child in snapshot.children) {
                        val key = child.key ?: continue
                        if (key == "latest" || key == "master_release") continue
                        val epoch = FirebaseComm.safeLong(child.child("epoch_ms").value)
                            ?: FirebaseComm.safeLong(child.child("timestamp").value) ?: 0L
                        if (epoch > 0L && epoch < cutoffEpoch) {
                            updates[key] = null
                        }
                    }
                    if (updates.isNotEmpty()) {
                        FirebaseComm.getVersionUpdatesDeviceRef(cleanId).updateChildren(updates)
                        totalPurged.addAndGet(updates.size)
                    }
                    finishOne()
                }
                override fun onCancelled(error: DatabaseError) { finishOne() }
            })

        // 6. /relationships/{groupId}/signals (active group + roster groups)
        try {
            val db = DatabaseHelper.getInstance(context)
            val activeGrp = RegistryManager.getEffectiveActiveGroup(context)
            val checkedGroups = db.getOfflineRoster()
                .mapNotNull { it["active_group"]?.toString() ?: it["group_id"]?.toString() }
                .toMutableSet()
            if (activeGrp.isNotBlank()) checkedGroups.add(activeGrp)
            val validGroups = checkedGroups.filter { it.isNotBlank() }.toSet()

            if (validGroups.isEmpty()) {
                finishOne()
            } else {
                val grpPending = AtomicInteger(validGroups.size)
                for (grpId in validGroups) {
                    val signalsRef = FirebaseComm.relationshipsRef.child(grpId).child("signals")
                    signalsRef.limitToFirst(batchLimit)
                        .addListenerForSingleValueEvent(object : ValueEventListener {
                            override fun onDataChange(sigSnap: DataSnapshot) {
                                val updates = mutableMapOf<String, Any?>()
                                for (sigChild in sigSnap.children) {
                                    val key = sigChild.key ?: continue
                                    val sigTs = FirebaseComm.safeLong(sigChild.value) ?: 0L
                                    if (sigTs > 0L && sigTs < cutoffEpoch) {
                                        updates[key] = null
                                    }
                                }
                                if (updates.isNotEmpty()) {
                                    signalsRef.updateChildren(updates)
                                    totalPurged.addAndGet(updates.size)
                                }
                                if (grpPending.decrementAndGet() <= 0) finishOne()
                            }
                            override fun onCancelled(error: DatabaseError) {
                                if (grpPending.decrementAndGet() <= 0) finishOne()
                            }
                        })
                }
            }
        } catch (_: Exception) {
            finishOne()
        }
    }

    private fun resolveNodeEpochMs(child: DataSnapshot): Long {
        val epochMs = FirebaseComm.safeLong(child.child("epoch_ms").value)
        if (epochMs != null && epochMs > 0L) return epochMs

        val rawTs = child.child("timestamp").value
        val numTs = FirebaseComm.safeLong(rawTs)
        if (numTs != null && numTs > 1_000_000_000_000L) return numTs

        if (rawTs is String && rawTs.isNotBlank()) {
            try {
                val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US)
                val parsed = sdf.parse(rawTs.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) { }
        }

        val key = child.key ?: return 0L
        val invertedStr = FirebaseComm.parseTimestampFromInvertedKey(key)
        if (invertedStr.isNotBlank()) {
            try {
                val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US)
                val parsed = sdf.parse(invertedStr)
                if (parsed != null) return parsed.time
            } catch (_: Exception) { }
        }
        return 0L
    }

    private fun pruneByAge(
        ref: DatabaseReference,
        cutoffEpoch: Long,
        batchLimit: Int,
        useTailForInvertedKeys: Boolean,
        counter: AtomicInteger,
        done: () -> Unit
    ) {
        val query = if (useTailForInvertedKeys) ref.limitToLast(batchLimit) else ref.limitToFirst(batchLimit)
        query.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val updates = mutableMapOf<String, Any?>()
                for (child in snapshot.children) {
                    val key = child.key ?: continue
                    val ts = resolveNodeEpochMs(child)
                    if (ts > 0L && ts < cutoffEpoch) {
                        updates[key] = null
                    }
                }
                if (updates.isNotEmpty()) {
                    ref.updateChildren(updates)
                    counter.addAndGet(updates.size)
                }
                done()
            }
            override fun onCancelled(error: DatabaseError) {
                done()
            }
        })
    }
}
