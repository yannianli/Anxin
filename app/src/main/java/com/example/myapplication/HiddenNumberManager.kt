package com.example.myapplication

import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * 隐藏号码管理工具类
 * 用于动态设置需要隐藏的电话号码
 * Dialer会根据这里设置的号码在通话界面显示为星号
 */
object HiddenNumberManager {

    private const val TAG = "HiddenNumberManager"

    // ========== 必须与Dialer保持一致 ==========
    const val HIDDEN_NUMBERS_KEY = "hidden_phone_numbers"
    private const val NUMBERS_SEPARATOR = ","

    /**
     * 设置需要隐藏的号码列表
     * @param context 上下文
     * @param numbers 号码数组，如 arrayOf("13800138000", "13900139000", "13700137000")
     * @return 是否设置成功
     */
    fun setHiddenNumbers(context: Context, numbers: Array<String>): Boolean {
        if (numbers.isEmpty()) {
            Log.d(TAG, "Clearing all hidden numbers")
            // 清空号码列表
            return Settings.System.putString(
                context.contentResolver,
                HIDDEN_NUMBERS_KEY,
                ""
            )
        }

        // 将号码数组拼接成字符串，用逗号分隔
        val sb = StringBuilder()
        for (i in numbers.indices) {
            sb.append(numbers[i])
            if (i < numbers.size - 1) {
                sb.append(NUMBERS_SEPARATOR)
            }
        }

        Log.d(TAG, "Setting hidden numbers: $sb")

        // 写入Settings
        return Settings.System.putString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY,
            sb.toString()
        )
    }

    /**
     * 添加一个隐藏号码
     * @param context 上下文
     * @param number 要添加的号码
     * @return 是否添加成功
     */
    fun addHiddenNumber(context: Context, number: String): Boolean {
        if (number.isEmpty()) {
            return false
        }

        val current = Settings.System.getString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY
        )

        return if (current.isNullOrEmpty()) {
            Log.d(TAG, "Adding first hidden number: $number")
            Settings.System.putString(
                context.contentResolver,
                HIDDEN_NUMBERS_KEY,
                number
            )
        } else {
            // 检查是否已存在
            val existing = current.split(NUMBERS_SEPARATOR)
            for (n in existing) {
                if (n == number) {
                    Log.d(TAG, "Number already exists: $number")
                    return true // 已存在
                }
            }

            val updated = "$current$NUMBERS_SEPARATOR$number"
            Log.d(TAG, "Adding hidden number: $number")
            Settings.System.putString(
                context.contentResolver,
                HIDDEN_NUMBERS_KEY,
                updated
            )
        }
    }

    /**
     * 移除一个隐藏号码
     * @param context 上下文
     * @param number 要移除的号码
     * @return 是否移除成功
     */
    fun removeHiddenNumber(context: Context, number: String): Boolean {
        if (number.isEmpty()) {
            return false
        }

        val current = Settings.System.getString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY
        )

        if (current.isNullOrEmpty()) {
            return true
        }

        val numbers = current.split(NUMBERS_SEPARATOR)
        val sb = StringBuilder()
        var removed = false

        for (n in numbers) {
            if (n != number) {
                if (sb.isNotEmpty()) {
                    sb.append(NUMBERS_SEPARATOR)
                }
                sb.append(n)
            } else {
                removed = true
            }
        }

        if (removed) {
            Log.d(TAG, "Removing hidden number: $number")
        }

        return Settings.System.putString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY,
            sb.toString()
        )
    }

    /**
     * 获取当前的隐藏号码列表
     * @param context 上下文
     * @return 当前隐藏的号码数组
     */
    fun getHiddenNumbers(context: Context): Array<String> {
        val data = Settings.System.getString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY
        )

        return if (data.isNullOrEmpty()) {
            emptyArray()
        } else {
            data.split(NUMBERS_SEPARATOR).toTypedArray()
        }
    }

    /**
     * 清空所有隐藏号码
     * @param context 上下文
     * @return 是否清空成功
     */
    fun clearHiddenNumbers(context: Context): Boolean {
        Log.d(TAG, "Clearing all hidden numbers")
        return Settings.System.putString(
            context.contentResolver,
            HIDDEN_NUMBERS_KEY,
            ""
        )
    }

    /**
     * 检查Settings系统是否允许写入
     * @param context 上下文
     * @return true表示可以写入
     */
    fun canWriteSettings(context: Context): Boolean {
        return Settings.System.canWrite(context)
    }
}
