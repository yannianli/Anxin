package com.example.myapplication.util

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.myapplication.model.TimerPowerConfig
import java.util.Calendar

/**
 * 定时开关机管理工具类
 * 简化版本：只负责更新数据库，交给Settings系统处理实际的闹钟设置
 * 优点：不需要处理复杂的闹钟逻辑，完全依赖Settings系统
 */
object TimerPowerHelperDirect {

    private const val TAG = "TimerPowerDirect"

    // ContentProvider URI（与Settings系统相同）
    private const val AUTHORITY = "com.android.settings.alarm"
    private val CONTENT_URI = Uri.parse("content://$AUTHORITY/timerpower")

    // 闹钟ID
    const val ALARM_ID_POWER_ON = 1   // 开机闹钟ID (label="on")
    const val ALARM_ID_POWER_OFF = 2 // 关机闹钟ID (label="off")

    // 星期几的位掩码常量（public，供外部访问）
    const val MONDAY = TimerPowerConfig.MONDAY
    const val TUESDAY = TimerPowerConfig.TUESDAY
    const val WEDNESDAY = TimerPowerConfig.WEDNESDAY
    const val THURSDAY = TimerPowerConfig.THURSDAY
    const val FRIDAY = TimerPowerConfig.FRIDAY
    const val SATURDAY = TimerPowerConfig.SATURDAY
    const val SUNDAY = TimerPowerConfig.SUNDAY

    // 常用组合（public，供外部访问）
    const val NO_REPEAT = TimerPowerConfig.NO_REPEAT
    const val WEEKDAYS = TimerPowerConfig.WEEKDAYS
    const val WEEKENDS = TimerPowerConfig.WEEKENDS
    const val EVERY_DAY = TimerPowerConfig.EVERY_DAY

    /**
     * 设置定时开机时间
     * 只更新数据库，由Settings系统自动处理闹钟设置
     *
     * @param context 上下文
     * @param hour 小时 (0-23)
     * @param minute 分钟 (0-59)
     * @param enabled 是否启用
     * @param daysOfWeek 重复的星期（位掩码），0表示不重复
     */
    fun setPowerOnTime(context: Context, hour: Int, minute: Int, enabled: Boolean, daysOfWeek: Int = NO_REPEAT): Boolean {
        return setAlarmTime(context, ALARM_ID_POWER_ON, hour, minute, enabled, daysOfWeek)
    }

    /**
     * 设置定时关机时间
     * 只更新数据库，由Settings系统自动处理闹钟设置
     *
     * @param context 上下文
     * @param hour 小时 (0-23)
     * @param minute 分钟 (0-59)
     * @param enabled 是否启用
     * @param daysOfWeek 重复的星期（位掩码），0表示不重复
     */
    fun setPowerOffTime(context: Context, hour: Int, minute: Int, enabled: Boolean, daysOfWeek: Int = NO_REPEAT): Boolean {
        return setAlarmTime(context, ALARM_ID_POWER_OFF, hour, minute, enabled, daysOfWeek)
    }

    /**
     * 启用/禁用定时开机（不改变时间）
     */
    fun setPowerOnEnabled(context: Context, enabled: Boolean): Boolean {
        val config = getPowerOnConfig(context) ?: return false
        return setPowerOnTime(context, config.hour, config.minute, enabled, config.daysOfWeek)
    }

    /**
     * 启用/禁用定时关机（不改变时间）
     */
    fun setPowerOffEnabled(context: Context, enabled: Boolean): Boolean {
        val config = getPowerOffConfig(context) ?: return false
        return setPowerOffTime(context, config.hour, config.minute, enabled, config.daysOfWeek)
    }

    /**
     * 设置闹钟时间 - 核心方法
     * 只更新数据库，Settings系统的AlarmProvider会自动调用Alarms.setNextAlert()来设置闹钟
     */
    private fun setAlarmTime(
        context: Context,
        alarmId: Int,
        hour: Int,
        minute: Int,
        enabled: Boolean,
        daysOfWeek: Int
    ): Boolean {
        // 参数校验
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            Log.e(TAG, "Invalid time: hour=$hour, minute=$minute")
            return false
        }

        val resolver = context.contentResolver
        val alarmUri = Uri.withAppendedPath(CONTENT_URI, alarmId.toString())

        // 计算下一次触发时间（毫秒）
        val alarmTimeMillis = if (enabled) {
            calculateNextAlarmTime(hour, minute, daysOfWeek)
        } else {
            0L
        }

        // 构建要更新的值
        val values = android.content.ContentValues().apply {
            put("hour", hour)
            put("minutes", minute)
            put("daysofweek", daysOfWeek)
            put("enabled", if (enabled) 1 else 0)
            put("alarmtime", alarmTimeMillis)  // 设置alarmtime字段
        }

        return try {
            val rows = resolver.update(alarmUri, values, null, null)
            if (rows > 0) {
                val repeatDesc = getRepeatDescription(daysOfWeek)
                Log.d(TAG, "Alarm updated: id=$alarmId, time=$hour:$minute, enabled=$enabled, repeat=$repeatDesc")
                true
            } else {
                Log.e(TAG, "Failed to update alarm: id=$alarmId, rows=$rows")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception updating alarm: ${e.message}", e)
            false
        }
    }

    /**
     * 获取重复描述
     */
    private fun getRepeatDescription(daysOfWeek: Int): String {
        return when (daysOfWeek) {
            NO_REPEAT -> "不重复"
            EVERY_DAY -> "每天"
            WEEKDAYS -> "工作日"
            WEEKENDS -> "周末"
            else -> "重复(0x${daysOfWeek.toString(16)})"
        }
    }

    /**
     * 计算下一次闹钟触发时间（毫秒）
     * 与Settings系统的Alarms.calculateAlarm()逻辑保持一致
     */
    private fun calculateNextAlarmTime(hour: Int, minute: Int, daysOfWeek: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = System.currentTimeMillis()

        val nowHour = c.get(Calendar.HOUR_OF_DAY)
        val nowMinute = c.get(Calendar.MINUTE)
        val nowSecond = c.get(Calendar.SECOND)

        // 设置目标时间
        c.set(Calendar.HOUR_OF_DAY, hour)
        c.set(Calendar.MINUTE, minute)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)

        // 如果时间已过，加一天
        // 这里参考Settings系统的逻辑
        if (hour < nowHour || hour == nowHour && minute < nowMinute ||
            hour == nowHour && minute == nowMinute && nowSecond > 30) {
            c.add(Calendar.DAY_OF_YEAR, 1)
        }

        // 如果设置了重复，找到下一个匹配的日期
        if (daysOfWeek != NO_REPEAT) {
            val dayToBitMask = mapOf(
                Calendar.MONDAY to MONDAY,
                Calendar.TUESDAY to TUESDAY,
                Calendar.WEDNESDAY to WEDNESDAY,
                Calendar.THURSDAY to THURSDAY,
                Calendar.FRIDAY to FRIDAY,
                Calendar.SATURDAY to SATURDAY,
                Calendar.SUNDAY to SUNDAY
            )

            val currentDayOfWeek = c.get(Calendar.DAY_OF_WEEK)

            // 检查接下来7天
            for (dayOffset in 0..6) {
                val checkDay = (currentDayOfWeek + dayOffset - 1) % 7 + 1
                val dayBitMask = dayToBitMask[checkDay] ?: 0

                if ((daysOfWeek and dayBitMask) != 0) {
                    if (dayOffset > 0) {
                        c.add(Calendar.DAY_OF_MONTH, dayOffset)
                    }
                    break
                }
            }
        }

        return c.timeInMillis
    }

    /**
     * 获取定时开机配置
     */
    fun getPowerOnConfig(context: Context): TimerPowerConfig? {
        return getAlarmConfig(context, ALARM_ID_POWER_ON)
    }

    /**
     * 获取定时关机配置
     */
    fun getPowerOffConfig(context: Context): TimerPowerConfig? {
        return getAlarmConfig(context, ALARM_ID_POWER_OFF)
    }

    /**
     * 获取闹钟配置
     */
    private fun getAlarmConfig(context: Context, alarmId: Int): TimerPowerConfig? {
        val resolver = context.contentResolver
        val alarmUri = Uri.withAppendedPath(CONTENT_URI, alarmId.toString())

        var cursor: android.database.Cursor? = null
        return try {
            cursor = resolver.query(
                alarmUri,
                arrayOf("_id", "hour", "minutes", "daysofweek", "enabled", "message"),
                null,
                null,
                null
            )

            if (cursor != null && cursor.moveToFirst()) {
                TimerPowerConfig(
                    id = cursor.getInt(0),
                    hour = cursor.getInt(1),
                    minute = cursor.getInt(2),
                    daysOfWeek = cursor.getInt(3),
                    enabled = cursor.getInt(4) == 1,
                    label = cursor.getString(5) ?: ""
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get alarm config: ${e.message}", e)
            null
        } finally {
            cursor?.close()
        }
    }

    /**
     * 获取所有闹钟配置（用于调试）
     */
    fun getAllAlarms(context: Context): List<TimerPowerConfig> {
        val resolver = context.contentResolver
        val alarms = mutableListOf<TimerPowerConfig>()
        var cursor: android.database.Cursor? = null

        return try {
            cursor = resolver.query(
                CONTENT_URI,
                arrayOf("_id", "hour", "minutes", "daysofweek", "enabled", "message"),
                null,
                null,
                null
            )

            cursor?.let {
                if (it.moveToFirst()) {
                    do {
                        alarms.add(TimerPowerConfig(
                            id = it.getInt(0),
                            hour = it.getInt(1),
                            minute = it.getInt(2),
                            daysOfWeek = it.getInt(3),
                            enabled = it.getInt(4) == 1,
                            label = it.getString(5) ?: ""
                        ))
                    } while (it.moveToNext())
                }
            }
            alarms
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get all alarms: ${e.message}", e)
            emptyList()
        } finally {
            cursor?.close()
        }
    }

    /**
     * 格式化时间
     */
    fun formatTime(hour: Int, minute: Int): String {
        return String.format("%02d:%02d", hour, minute)
    }
}
