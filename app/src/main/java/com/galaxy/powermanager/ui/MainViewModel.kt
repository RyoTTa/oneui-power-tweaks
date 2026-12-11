package com.galaxy.powermanager.ui

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.galaxy.powermanager.data.AppGraph
import com.galaxy.powermanager.data.AppPreferences
import com.galaxy.powermanager.data.DebugLog
import com.galaxy.powermanager.data.ManagedSetting
import com.galaxy.powermanager.data.OperationResult
import com.galaxy.powermanager.data.PowerProfile
import com.galaxy.powermanager.data.SettingSnapshot
import com.galaxy.powermanager.permission.DeviceInfo
import com.galaxy.powermanager.permission.GrantResult
import com.galaxy.powermanager.permission.ShizukuManager
import com.galaxy.powermanager.permission.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ResultSource { TOGGLE, PROFILE, RESTORE_ALL, RESTORE_ONE }

sealed interface ShizukuMessage {
    data object PermissionGranted : ShizukuMessage
    data object PermissionDenied : ShizukuMessage
    data object WriteSecureSettingsGranted : ShizukuMessage
    data class GrantFailed(val reason: String) : ShizukuMessage
}

data class UiState(
    val loaded: Boolean = false,
    val hasPermission: Boolean = false,
    val snapshots: List<SettingSnapshot> = emptyList(),
    val profile: PowerProfile = PowerProfile.ORIGINAL,
    val autoApplyOnBoot: Boolean = false,
    val lastResults: List<OperationResult> = emptyList(),
    val lastResultSource: ResultSource? = null,
    val shizukuState: ShizukuState = ShizukuState.NOT_INSTALLED,
    val shizukuMessage: ShizukuMessage? = null,
    val busy: Boolean = false,
    val log: List<String> = emptyList(),
    val deviceInfo: DeviceInfo = DeviceInfo.current(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val repository = AppGraph.repository(app)
    private val prefs = AppPreferences(app)
    private val shizuku = ShizukuManager(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** Updates the UI when the values change from outside (adb, system, another app). */
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) = refresh()
    }
    private val removeShizukuListeners: () -> Unit

    init {
        ManagedSetting.entries.forEach {
            app.contentResolver.registerContentObserver(Settings.Global.getUriFor(it.key), false, observer)
        }
        removeShizukuListeners = shizuku.addBinderListeners { refreshShizuku() }
        refresh()
    }

    override fun onCleared() {
        app.contentResolver.unregisterContentObserver(observer)
        removeShizukuListeners()
    }

    fun refresh() {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                val snaps = repository.snapshots()
                Triple(snaps, repository.detectProfile(snaps), DebugLog.read(app))
            }
            _state.update {
                it.copy(
                    loaded = true,
                    hasPermission = repository.hasWritePermission(),
                    snapshots = data.first,
                    profile = data.second,
                    log = data.third,
                    autoApplyOnBoot = prefs.autoApplyOnBoot,
                    shizukuState = shizuku.state(),
                )
            }
        }
    }

    private fun refreshShizuku() {
        _state.update { it.copy(shizukuState = shizuku.state()) }
    }

    fun setEnabled(setting: ManagedSetting, enabled: Boolean) = runOperation(ResultSource.TOGGLE) {
        listOf(if (enabled) repository.enable(setting) else repository.restore(setting))
    }

    fun applyProfile(profile: PowerProfile) = runOperation(ResultSource.PROFILE) {
        repository.applyProfile(profile, prefs.customTargets())
    }

    fun restoreAll() = runOperation(ResultSource.RESTORE_ALL) { repository.restoreAll() }

    fun restoreOne(setting: ManagedSetting) = runOperation(ResultSource.RESTORE_ONE) {
        listOf(repository.restore(setting))
    }

    fun forgetBackup(setting: ManagedSetting) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.forgetBackup(setting) }
            refresh()
        }
    }

    fun setAutoApplyOnBoot(enabled: Boolean) {
        prefs.autoApplyOnBoot = enabled
        DebugLog.add(app, "Auto apply on boot = $enabled")
        refresh()
    }

    fun clearLog() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { DebugLog.clear(app) }
            refresh()
        }
    }

    fun dismissResults() = _state.update { it.copy(lastResults = emptyList(), lastResultSource = null) }

    fun requestShizukuPermission() {
        shizuku.requestPermission { granted ->
            _state.update {
                it.copy(
                    shizukuState = shizuku.state(),
                    shizukuMessage = if (granted) ShizukuMessage.PermissionGranted else ShizukuMessage.PermissionDenied,
                )
            }
        }
    }

    fun grantWithShizuku() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, shizukuMessage = null) }
            val message = when (val result = shizuku.grantWriteSecureSettings()) {
                GrantResult.Granted -> ShizukuMessage.WriteSecureSettingsGranted
                is GrantResult.Failed -> ShizukuMessage.GrantFailed(result.reason)
            }
            withContext(Dispatchers.IO) { DebugLog.add(app, "Shizuku grant: $message") }
            _state.update { it.copy(busy = false, shizukuMessage = message) }
            refresh()
        }
    }

    private fun runOperation(source: ResultSource, block: () -> List<OperationResult>) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val results = withContext(Dispatchers.IO) {
                val r = block()
                // Remember the resulting state for Auto Apply on Boot and the tile.
                val snaps = repository.snapshots()
                val profile = repository.detectProfile(snaps)
                prefs.lastProfile = profile
                if (profile == PowerProfile.CUSTOM) {
                    prefs.setCustomTargets(snaps.associate { it.setting to it.isEnabled })
                }
                r
            }
            _state.update { it.copy(busy = false, lastResults = results, lastResultSource = source) }
            refresh()
        }
    }
}
