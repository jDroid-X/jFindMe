package com.jdroidx.jfindme.worker

import android.content.Context
import androidx.work.WorkerParameters
import com.jdroidx.jfindme.engine.sync.DatabaseMaintenanceWorker as EngineDatabaseMaintenanceWorker

/**
 * Legacy compatibility bridge for DatabaseMaintenanceWorker in worker package.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "DatabaseMaintenanceWorker"
 * [Dependencies]       : Context, WorkerParameters, DatabaseMaintenanceWorker
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
class DatabaseMaintenanceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : EngineDatabaseMaintenanceWorker(appContext, workerParams)
