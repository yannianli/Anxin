package com.example.myapplication

import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.example.myapplication.databinding.ActivityMainBinding
import com.example.myapplication.ui.timerpower.TimerPowerActivity

class MainActivity : AppCompatActivity(), FaceAuthResultReceiver.FaceAuthListener {

    private val faceAuthReceiver = FaceAuthResultReceiver()

    // 音频播放管理器
    private lateinit var audioPlayManager: AudioPlayManager

    // ViewBinding
    private lateinit var binding: ActivityMainBinding

    // 播放状态
    private var isPlaying = false
    private var lastResult: FaceAuthData? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化 ViewBinding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 初始化音频播放管理器
        audioPlayManager = AudioPlayManager(this)

        // 设置监听器
        FaceAuthResultReceiver.listener = this

        val filter = IntentFilter(FaceAuthResultReceiver.ACTION)
        registerReceiver(faceAuthReceiver, filter, RECEIVER_NOT_EXPORTED)

        setupClickListeners()
    }

    private fun setupClickListeners() {
        // 查看照片按钮
        binding.btnViewPhotos.setOnClickListener {
            startActivity(Intent(this, PhotoListActivity::class.java))
        }

        // 定时开关机按钮
        binding.btnTimerPower.setOnClickListener {
            startActivity(Intent(this, TimerPowerActivity::class.java))
        }

        // 播放音频按钮
        binding.btnPlayAudio.setOnClickListener {
            if (!isPlaying) {
                audioPlayManager.startPlayback { error ->
                    runOnUiThread {
                        isPlaying = false
                        binding.btnPlayAudio.text = "播放音频"
                        if (error != null) {
                            Toast.makeText(this, "错误: $error", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                isPlaying = true
                binding.btnPlayAudio.text = "停止播放音频"
            } else {
                audioPlayManager.stopPlayback()
                isPlaying = false
                binding.btnPlayAudio.text = "播放音频"
            }
        }

        // 清空历史记录按钮
        binding.btnClearHistory.setOnClickListener {
            lastResult = null
            binding.tvLatestResult.text = "等待人脸识别结果..."
            binding.llHistory.removeAllViews()
            binding.tvNoHistory.visibility = View.VISIBLE
            binding.tvHistoryTitle.text = "历史记录"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 清理监听器
        FaceAuthResultReceiver.listener = null
        // 取消注册广播接收器
        unregisterReceiver(faceAuthReceiver)
        // 释放音频播放管理器
        audioPlayManager.release()
    }

    // 实现FaceAuthListener接口
    override fun onFaceAuthResult(success: Boolean, userId: Int, isStrong: Boolean, timestamp: Long,
                                   errMsgId: Int, errString: String?) {
        runOnUiThread {
            val authData = FaceAuthData(
                success = success,
                userId = userId,
                isStrong = isStrong,
                timestamp = timestamp,
                receiveTime = System.currentTimeMillis(),
                errMsgId = errMsgId,
                errString = errString
            )

            lastResult = authData

            // 更新最新结果
            updateLatestResult(authData)

            // 添加到历史记录
            addToHistory(authData)
        }
    }

    private fun updateLatestResult(result: FaceAuthData) {
        val statusText = if (result.success) "成功" else "失败"

        val sdf = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault())
        val authTime = sdf.format(java.util.Date(result.timestamp))

        val sb = StringBuilder()
        sb.append("状态: $statusText\n")
        sb.append("用户ID: ${result.userId}\n")
        sb.append("强生物识别: ${if (result.isStrong) "是" else "否"}\n")
        sb.append("识别时间: $authTime")

        if (!result.success && result.errMsgId != 0) {
            sb.append("\n错误码: ${result.errMsgId}")
            result.errString?.let { sb.append("\n错误信息: $it") }
        }

        binding.tvLatestResult.text = sb.toString()
    }

    private fun addToHistory(result: FaceAuthData) {
        binding.tvNoHistory.visibility = View.GONE

        val statusText = if (result.success) "成功" else "失败"
        val statusColor = if (result.success) "#4CAF50" else "#F44336"

        val sdf = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault())
        val authTime = sdf.format(java.util.Date(result.timestamp))

        // 创建历史记录卡片
        val cardView = CardView(this).apply {
            radius = 8f
            cardElevation = 2f
            setContentPadding(12, 12, 12, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 8
            }
        }

        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // 状态行
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        // 状态指示点
        val statusDot = View(this).apply {
            setBackgroundColor(android.graphics.Color.parseColor(statusColor))
        }
        val dotParams = LinearLayout.LayoutParams(12, 12)
        statusDot.layoutParams = dotParams

        statusRow.addView(statusDot)

        val statusTextView = TextView(this).apply {
            text = " $statusText"
            textSize = 16f
            setTextColor(android.graphics.Color.parseColor(statusColor))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        statusRow.addView(statusTextView)

        statusRow.addView(View(this)) // spacer

        val userIdText = TextView(this).apply {
            text = "用户ID: ${result.userId}"
            textSize = 14f
            setTextColor(android.graphics.Color.GRAY)
        }
        statusRow.addView(userIdText)

        contentLayout.addView(statusRow)

        // 详情
        val detailText = TextView(this).apply {
            text = "强生物识别: ${if (result.isStrong) "是" else "否"}  识别时间: $authTime"
            textSize = 12f
            setTextColor(android.graphics.Color.GRAY)
            setPadding(0, 8, 0, 0)
        }
        contentLayout.addView(detailText)

        // 错误信息
        if (!result.success && result.errMsgId != 0) {
            val errorText = TextView(this).apply {
                text = "错误码: ${result.errMsgId}"
                textSize = 12f
                setTextColor(android.graphics.Color.parseColor("#D32F2F"))
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(0, 8, 0, 0)
            }
            contentLayout.addView(errorText)

            result.errString?.let {
                val errorDetailText = TextView(this).apply {
                    text = "错误信息: $it"
                    textSize = 12f
                    setTextColor(android.graphics.Color.parseColor("#D32F2F"))
                }
                contentLayout.addView(errorDetailText)
            }
        }

        cardView.addView(contentLayout)

        // 添加到列表最前面
        binding.llHistory.addView(cardView, 0)

        // 更新标题
        val count = binding.llHistory.childCount
        binding.tvHistoryTitle.text = "历史记录 ($count)"
    }

    // 数据类存储人脸识别结果
    data class FaceAuthData(
        val success: Boolean,
        val userId: Int,
        val isStrong: Boolean,
        val timestamp: Long,
        val receiveTime: Long,
        val errMsgId: Int = 0,
        val errString: String? = null
    )
}
