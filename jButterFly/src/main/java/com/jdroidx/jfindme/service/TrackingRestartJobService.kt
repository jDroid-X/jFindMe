package com.jdroidx.jfindme.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.jdroidx.jfindme.platform.PlatformCompatibilityGateway
import com.jdroidx.jfindme.receiver.WatchdogAlarmReceiver
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * ============================================================================
 * [Variables]          : scheduler, jobInfo, isDecommissioned, isHalted
 * [Constants]          : TAG, JOB_ID_PERIODIC, JOB_ID_IMMEDIATE, PERIODIC_INTERVAL_MS
 * [Dependencies]       : JobService, JobScheduler, PlatformCompatibilityGateway, TrackingService
 * [Integration Points] : AndroidManifest (BIND_JOB_SERVICE), BackgroundJobManager, TrackingService
 * ============================================================================
 * TrackingRestartJobService: OS-level JobScheduler resurrection sentinel
 * (Life360 EventControllerRestartJobService pattern). Persists across reboots
 * and resurrects TrackingService if killed by OEM standby or task removal.
 */
class TrackingRestartJobService : JobService() {

    companion object {
        private const val TAG = "TrackingRestartJob"
        private const val JOB_ID_PERIODIC = 7401
        private const val JOB_ID_IMMEDIATE = 7402
        private const val PERIODIC_INTERVAL_MS = 15L * 60L * 1000L

        @JvmStatic
        fun schedulePeriodic(context: Context) {
            try {
                val appContext = context.applicationContext ?: context
                val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val component = ComponentName(appContext, TrackingRestartJobService::class.java)
                val info = JobInfo.Builder(JOB_ID_PERIODIC, component)
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .build()
                scheduler.schedule(info)
                SystemLogger.d(TAG, "Periodic TrackingRestartJobService scheduled (15m, persisted=true).")
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Failed scheduling periodic restart job: ${e.message}")
            }
        }

        @JvmStatic
        fun scheduleImmediateResurrection(context: Context, delayMs: Long = 5_000L) {
            try {
                val appContext = context.applicationContext ?: context
                val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val component = ComponentName(appContext, TrackingRestartJobService::class.java)
                val info = JobInfo.Builder(JOB_ID_IMMEDIATE, component)
                    .setMinimumLatency(delayMs.coerceAtLeast(1_000L))
                    .setOverrideDeadline((delayMs + 10_000L).coerceAtLeast(15_000L))
                    .setPersisted(true)
                    .build()
                scheduler.schedule(info)
                SystemLogger.i(TAG, "Immediate TrackingRestartJobService armed (delay=${delayMs}ms).")
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Failed scheduling immediate restart job: ${e.message}")
            }
        }
    }

    override fun onStartJob(params: JobParameters?): Boolean {
        val eligibility = com.jdroidx.jfindme.engine.security.TrackingEligibilityGuard.evaluate(applicationContext)
        if (!eligibility.canRunService) {
            SystemLogger.d(TAG, "Restart job skipped (decom=${eligibility.isDecommissioned}, paused=${eligibility.isMasterPaused}).")
            return false
        }

        if (RegistryManager.isLiveTrackingGranted(applicationContext) &&
            !WatchdogAlarmReceiver.isTrackingServiceRunning(applicationContext)) {
            SystemLogger.w(TAG, "TrackingService down -> resurrecting via JobScheduler sentinel.")
            try {
                val intent = Intent(applicationContext, TrackingService::class.java)
                PlatformCompatibilityGateway.startForegroundServiceCompat(applicationContext, intent)
            } catch (e: Exception) {
                SystemLogger.e(TAG, "JobScheduler TrackingService resurrection failed: ${e.message}")
            }
        }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
