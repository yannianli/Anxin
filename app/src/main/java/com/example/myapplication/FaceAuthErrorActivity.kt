package com.example.myapplication

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telephony.TelephonyManager
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import com.example.myapplication.databinding.ActivityFaceErrorBinding

class FaceAuthErrorActivity : Activity() {

    companion object {
        private const val TAG = "FaceAuthErrorActivity"
        const val EXTRA_ERR_MSG_ID = "errMsgId"
        const val EXTRA_ERR_STRING = "errString"
    }

    // 紧急联系人数据
    data class Contact(val name: String, val phone: String)

    private val emergencyContacts = listOf(
        Contact("紧急联系人1", "17375629995"),
        Contact("紧急联系人2", "19188614490"),
        Contact("紧急联系人3", "13378654694")
    )

    private lateinit var binding: ActivityFaceErrorBinding
    private var isCallActive = false
    private var callStateReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "Activity created")

        // 设置在锁屏上显示
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        // 使用 ViewBinding
        binding = ActivityFaceErrorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 获取错误信息
        val errMsgId = intent.getIntExtra(EXTRA_ERR_MSG_ID, 0)
        val errString = intent.getStringExtra(EXTRA_ERR_STRING)

        val message = getErrorMessage(errMsgId, errString)
        binding.errorMessage.text = message

        // 设置紧急联系人
        setupContacts()

        // 注册通话状态监听
        registerCallStateReceiver()

        Log.d(TAG, "Showing error: $message")
    }

    private fun setupContacts() {
        // 联系人1
        binding.contact1Name.text = emergencyContacts[0].name
        binding.contact1Phone.text = emergencyContacts[0].phone
        binding.contact1Call.setOnClickListener {
            makeCall(emergencyContacts[0].phone)
        }

        // 联系人2
        binding.contact2Name.text = emergencyContacts[1].name
        binding.contact2Phone.text = emergencyContacts[1].phone
        binding.contact2Call.setOnClickListener {
            makeCall(emergencyContacts[1].phone)
        }

        // 联系人3
        binding.contact3Name.text = emergencyContacts[2].name
        binding.contact3Phone.text = emergencyContacts[2].phone
        binding.contact3Call.setOnClickListener {
            makeCall(emergencyContacts[2].phone)
        }
    }

    private fun registerCallStateReceiver() {
        callStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
                    val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                    Log.d(TAG, "通话状态变化: $state")

                    when (state) {
                        TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                            // 通话中
                            isCallActive = true
                            Log.d(TAG, "通话开始，隐藏 Activity")
                        }
                        TelephonyManager.EXTRA_STATE_IDLE -> {
                            // 通话结束
                            if (isCallActive) {
                                Log.d(TAG, "通话结束，重新显示 Activity")
                                isCallActive = false
                                // 延迟一下，确保电话界面完全关闭
                                binding.root.postDelayed({
                                    reshowActivity()
                                }, 300)
                            }
                        }
                    }
                }
            }
        }

        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        registerReceiver(callStateReceiver, filter)
        Log.d(TAG, "已注册通话状态监听")
    }

    private fun reshowActivity() {
        // 恢复锁屏显示标志
        restoreLockScreenFlags()
        Log.d(TAG, "Activity 已重新显示")
    }

    private fun restoreLockScreenFlags() {
        // 重新显示在锁屏上
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun makeCall(phoneNumber: String) {
        try {
            // 暂时移除锁屏显示标志，让电话界面能正常显示
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(false)
                setTurnScreenOn(false)
            } else {
                @Suppress("DEPRECATION")
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }

            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$phoneNumber")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            Log.d(TAG, "拨打电话: $phoneNumber")
        } catch (e: Exception) {
            Log.e(TAG, "拨打电话失败: ${e.message}", e)
            Toast.makeText(this, "拨打电话失败", Toast.LENGTH_SHORT).show()
            // 失败时恢复锁屏显示标志
            restoreLockScreenFlags()
        }
    }

    private fun getErrorMessage(errMsgId: Int, errString: String?): String {
        return when {
            !errString.isNullOrEmpty() -> errString
            errMsgId == 1006 -> "识别人脸失败，请重新尝试"
            else -> "人脸识别失败"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callStateReceiver?.let { unregisterReceiver(it) }
        Log.d(TAG, "Activity destroyed")
    }
}
