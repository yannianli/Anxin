package com.example.myapplication.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.model.TimerPowerConfig
import com.example.myapplication.util.TimerPowerHelperDirect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 定时开关机 ViewModel
 * 负责管理定时开关机的业务逻辑和状态
 */
class TimerPowerViewModel(application: Application) : AndroidViewModel(application) {

    private val TAG = "TimerPowerViewModel"

    // UI 状态
    private val _uiState = MutableStateFlow(TimerPowerUiState())
    val uiState: StateFlow<TimerPowerUiState> = _uiState.asStateFlow()

    init {
        loadConfigs()
    }

    /**
     * 加载配置数据
     */
    private fun loadConfigs() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            val powerOnConfig = TimerPowerHelperDirect.getPowerOnConfig(getApplication())
            val powerOffConfig = TimerPowerHelperDirect.getPowerOffConfig(getApplication())

            _uiState.value = TimerPowerUiState(
                powerOnConfig = powerOnConfig,
                powerOffConfig = powerOffConfig,
                isLoading = false
            )

            Log.d(TAG, "Configs loaded: powerOn=$powerOnConfig, powerOff=$powerOffConfig")
        }
    }

    /**
     * 刷新配置数据
     */
    fun refresh() {
        loadConfigs()
    }

    /**
     * 设置定时开机启用状态
     */
    fun setPowerOnEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val result = TimerPowerHelperDirect.setPowerOnEnabled(getApplication(), enabled)
            if (result) {
                val updatedConfig = _uiState.value.powerOnConfig?.copy(enabled = enabled)
                _uiState.value = _uiState.value.copy(powerOnConfig = updatedConfig)
                Log.d(TAG, "Power on enabled: $enabled")
            } else {
                Log.e(TAG, "Failed to set power on enabled: $enabled")
            }
        }
    }

    /**
     * 设置定时关机启用状态
     */
    fun setPowerOffEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val result = TimerPowerHelperDirect.setPowerOffEnabled(getApplication(), enabled)
            if (result) {
                val updatedConfig = _uiState.value.powerOffConfig?.copy(enabled = enabled)
                _uiState.value = _uiState.value.copy(powerOffConfig = updatedConfig)
                Log.d(TAG, "Power off enabled: $enabled")
            } else {
                Log.e(TAG, "Failed to set power off enabled: $enabled")
            }
        }
    }

    /**
     * 设置定时开机时间
     */
    fun setPowerOnTime(hour: Int, minute: Int, daysOfWeek: Int) {
        viewModelScope.launch {
            val enabled = _uiState.value.powerOnConfig?.enabled ?: true
            val result = TimerPowerHelperDirect.setPowerOnTime(
                getApplication(),
                hour,
                minute,
                enabled,
                daysOfWeek
            )
            if (result) {
                val updatedConfig = _uiState.value.powerOnConfig?.copy(
                    hour = hour,
                    minute = minute,
                    daysOfWeek = daysOfWeek
                )
                _uiState.value = _uiState.value.copy(powerOnConfig = updatedConfig)
                Log.d(TAG, "Power on time set: $hour:$minute, days=$daysOfWeek")
            } else {
                Log.e(TAG, "Failed to set power on time: $hour:$minute")
            }
        }
    }

    /**
     * 设置定时关机时间
     */
    fun setPowerOffTime(hour: Int, minute: Int, daysOfWeek: Int) {
        viewModelScope.launch {
            val enabled = _uiState.value.powerOffConfig?.enabled ?: true
            val result = TimerPowerHelperDirect.setPowerOffTime(
                getApplication(),
                hour,
                minute,
                enabled,
                daysOfWeek
            )
            if (result) {
                val updatedConfig = _uiState.value.powerOffConfig?.copy(
                    hour = hour,
                    minute = minute,
                    daysOfWeek = daysOfWeek
                )
                _uiState.value = _uiState.value.copy(powerOffConfig = updatedConfig)
                Log.d(TAG, "Power off time set: $hour:$minute, days=$daysOfWeek")
            } else {
                Log.e(TAG, "Failed to set power off time: $hour:$minute")
            }
        }
    }

    /**
     * 获取当前开机配置（用于时间选择器初始值）
     */
    fun getPowerOnConfig(): TimerPowerConfig? {
        return _uiState.value.powerOnConfig
    }

    /**
     * 获取当前关机配置（用于时间选择器初始值）
     */
    fun getPowerOffConfig(): TimerPowerConfig? {
        return _uiState.value.powerOffConfig
    }
}

/**
 * UI 状态数据类
 */
data class TimerPowerUiState(
    val powerOnConfig: TimerPowerConfig? = null,
    val powerOffConfig: TimerPowerConfig? = null,
    val isLoading: Boolean = true
)
