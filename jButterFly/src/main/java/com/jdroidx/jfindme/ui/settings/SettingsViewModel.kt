package com.jdroidx.jfindme.ui.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.jdroidx.jfindme.ui.base.BaseViewModel
import com.jdroidx.jfindme.utils.RegistryManager
import com.jdroidx.jfindme.utils.SystemLogger
import com.jdroidx.jfindme.utils.ValuebaseRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ============================================================================
// [Variables]          : _trackingInterval, _ghostMode, _obfuscationRadius, _syncStatus
// [Constants]          : TAG = "SettingsViewModel"
// [Dependencies]       : RegistryManager, ValuebaseRegistry, BaseViewModel
// [Integration Points] : SettingsActivity, BaseActivityJava
// ============================================================================

/**
 * 🛠️ SettingsViewModel — Centralized Controller for Application Settings
 * Decouples synchronous disk I/O and preference mutations from the UI thread,
 * providing reactive StateFlow/LiveData updates for SettingsActivity and sub-drawers.
 */
class SettingsViewModel(application: Application) : BaseViewModel(application) {

    private val _trackingInterval = MutableLiveData<Long>()
    val trackingInterval: LiveData<Long> get() = _trackingInterval

    private val _ghostMode = MutableLiveData<Boolean>()
    val ghostMode: LiveData<Boolean> get() = _ghostMode

    private val _obfuscationRadius = MutableLiveData<Int>()
    val obfuscationRadius: LiveData<Int> get() = _obfuscationRadius

    private val _syncStatus = MutableLiveData<String>()
    val syncStatus: LiveData<String> get() = _syncStatus

    init {
        loadSettings()
    }

    fun loadSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val interval = ValuebaseRegistry.getGpsFrequencyMs(ctx)
            val ghost = ValuebaseRegistry.isGhostModeEnabled(ctx)
            val radius = ValuebaseRegistry.getObfuscationRadius(ctx)

            _trackingInterval.postValue(interval)
            _ghostMode.postValue(ghost)
            _obfuscationRadius.postValue(radius)
        }
    }

    fun updateTrackingInterval(intervalMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            ValuebaseRegistry.setGpsFrequencyMs(ctx, intervalMs)
            _trackingInterval.postValue(intervalMs)
            SystemLogger.i("SettingsViewModel", "Tracking interval updated to: $intervalMs ms")
        }
    }

    fun setGhostMode(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            ValuebaseRegistry.setGhostModeEnabled(ctx, enabled)
            _ghostMode.postValue(enabled)
            SystemLogger.i("SettingsViewModel", "Ghost mode set to: $enabled")
        }
    }

    fun setObfuscationRadius(radiusMeters: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            ValuebaseRegistry.setObfuscationRadius(ctx, radiusMeters)
            _obfuscationRadius.postValue(radiusMeters)
        }
    }

    fun getDynamicConfigLong(key: String, defaultValue: Long): Long {
        return com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(getApplication())
            .getDynamicConfigLong(key, defaultValue)
    }

    fun setDynamicConfig(key: String, value: String, description: String, updatedBy: Long = 0L) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(getApplication())
                    .setDynamicConfig(key, value, description, updatedBy)
            } catch (_: Exception) {}
        }
    }

    fun updateSelfRoleEntity(selfAgent: String, role: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(getApplication())
                    .updateUnifiedEntity(selfAgent, null, null, role, null)
            } catch (_: Exception) {}
        }
    }
}
