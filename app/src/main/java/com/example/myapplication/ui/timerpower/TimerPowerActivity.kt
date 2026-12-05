package com.example.myapplication.ui.timerpower

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.R
import com.example.myapplication.databinding.ActivityTimerPowerBinding
import com.example.myapplication.util.TimerPowerHelperDirect
import com.example.myapplication.viewmodel.TimerPowerViewModel
import com.example.myapplication.viewmodel.TimerPowerUiState
import kotlinx.coroutines.launch

class TimerPowerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTimerPowerBinding
    private lateinit var viewModel: TimerPowerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityTimerPowerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 初始化 ViewModel
        viewModel = ViewModelProvider(this)[TimerPowerViewModel::class.java]

        // 设置返回按钮
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        initViews()
        observeViewModel()
    }

    private fun initViews() {
        // 设置点击监听
        binding.powerOnSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setPowerOnEnabled(isChecked)
        }

        binding.powerOffSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setPowerOffEnabled(isChecked)
        }

        binding.powerOnTimeButton.setOnClickListener {
            showTimePicker(true)
        }

        binding.powerOffTimeButton.setOnClickListener {
            showTimePicker(false)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collect { uiState ->
                updateUI(uiState)
            }
        }
    }

    private fun updateUI(uiState: TimerPowerUiState) {
        // 显示/隐藏加载中
        binding.loadingOverlay.visibility = if (uiState.isLoading) android.view.View.VISIBLE else android.view.View.GONE

        // 更新定时开机状态
        uiState.powerOnConfig?.let { config ->
            binding.powerOnSwitch.isChecked = config.enabled
            val repeatDesc = config.getRepeatDaysDescription()
            val timeText = TimerPowerHelperDirect.formatTime(config.hour, config.minute)
            binding.powerOnStatus.text = if (config.enabled) {
                getString(R.string.timer_power_enabled) + " · " + timeText + " · " + repeatDesc
            } else {
                getString(R.string.timer_power_disabled)
            }
        }

        // 更新定时关机状态
        uiState.powerOffConfig?.let { config ->
            binding.powerOffSwitch.isChecked = config.enabled
            val repeatDesc = config.getRepeatDaysDescription()
            val timeText = TimerPowerHelperDirect.formatTime(config.hour, config.minute)
            binding.powerOffStatus.text = if (config.enabled) {
                getString(R.string.timer_power_enabled) + " · " + timeText + " · " + repeatDesc
            } else {
                getString(R.string.timer_power_disabled)
            }
        }

        // 更新配置详情
        if (uiState.powerOnConfig != null || uiState.powerOffConfig != null) {
            binding.configCard.visibility = android.view.View.VISIBLE

            uiState.powerOnConfig?.let { config ->
                val repeatDesc = config.getRepeatDaysDescription()
                val timeText = TimerPowerHelperDirect.formatTime(config.hour, config.minute)
                val status = if (config.enabled) getString(R.string.timer_power_enabled) else getString(R.string.timer_power_disabled)
                binding.powerOnConfigDetail.text = "开机: $timeText ($repeatDesc) · $status"
            }

            uiState.powerOffConfig?.let { config ->
                val repeatDesc = config.getRepeatDaysDescription()
                val timeText = TimerPowerHelperDirect.formatTime(config.hour, config.minute)
                val status = if (config.enabled) getString(R.string.timer_power_enabled) else getString(R.string.timer_power_disabled)
                binding.powerOffConfigDetail.text = "关机: $timeText ($repeatDesc) · $status"
            }
        }
    }

    //Android SDK 自带的原生控件
    private fun showTimePicker(isPowerOn: Boolean) {
        val config = if (isPowerOn) {
            viewModel.getPowerOnConfig()
        } else {
            viewModel.getPowerOffConfig()
        }

        config ?: return

        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                // 选择时间后显示星期选择对话框
                showDayPickerDialog(isPowerOn, hourOfDay, minute)
            },
            config.hour,
            config.minute,
            android.text.format.DateFormat.is24HourFormat(this)
        ).show()
    }

    private fun showDayPickerDialog(isPowerOn: Boolean, hour: Int, minute: Int) {
        val config = if (isPowerOn) {
            viewModel.getPowerOnConfig()
        } else {
            viewModel.getPowerOffConfig()
        }

        val currentDaysOfWeek = config?.daysOfWeek ?: 0

        // 创建星期选择对话框
        val weekDays = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val dayValues = intArrayOf(
            TimerPowerHelperDirect.MONDAY,
            TimerPowerHelperDirect.TUESDAY,
            TimerPowerHelperDirect.WEDNESDAY,
            TimerPowerHelperDirect.THURSDAY,
            TimerPowerHelperDirect.FRIDAY,
            TimerPowerHelperDirect.SATURDAY,
            TimerPowerHelperDirect.SUNDAY
        )

        val checkedItems = BooleanArray(7) { i ->
            (currentDaysOfWeek and dayValues[i]) != 0
        }

        AlertDialog.Builder(this)
            .setTitle("选择重复")
            .setMultiChoiceItems(weekDays, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
            }
            .setPositiveButton("确认") { _, _ ->
                var selectedDays = 0
                for (i in checkedItems.indices) {
                    if (checkedItems[i]) {
                        selectedDays = selectedDays or dayValues[i]
                    }
                }

                if (isPowerOn) {
                    viewModel.setPowerOnTime(hour, minute, selectedDays)
                } else {
                    viewModel.setPowerOffTime(hour, minute, selectedDays)
                }

                val repeatDesc = when (selectedDays) {
                    0 -> "不重复"
                    TimerPowerHelperDirect.EVERY_DAY -> "每天"
                    TimerPowerHelperDirect.WEEKDAYS -> "工作日"
                    TimerPowerHelperDirect.WEEKENDS -> "周末"
                    else -> "重复"
                }

                Toast.makeText(
                    this,
                    "${if (isPowerOn) "开机" else "关机"}时间已设置为 ${String.format("%02d:%02d", hour, minute)} ($repeatDesc)",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
