package com.example.myapplication

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast

class FaceAuthResultReceiver : BroadcastReceiver() {

    // 添加回调接口
    interface FaceAuthListener {
        fun onFaceAuthResult(success: Boolean, userId: Int, isStrong: Boolean, timestamp: Long,
                           errMsgId: Int, errString: String?)
    }

    companion object {
        private const val TAG = "FaceAuthResult"
        const val ACTION = "com.android.systemui.face_auth.FACE_AUTH_RESULT"
        var listener: FaceAuthListener? = null
    }


    override fun onReceive(context: Context, intent: Intent) {
        // 首先打印最基础的日志，确认 onReceive 被调用
        Log.e(TAG, "============ onReceive CALLED ============")
        Log.e(TAG, "Action: ${intent?.action}")

        if (intent == null) {
            Log.e(TAG, "Intent is NULL!")
            return
        }

        if (ACTION != intent.action) {
            Log.e(TAG, "Wrong action! Expected: $ACTION, Got: ${intent.action}")
            return
        }

        val success = intent.getBooleanExtra("face_auth_success", false)
        val userId = intent.getIntExtra("face_auth_user_id", -1)
        val isStrong = intent.getBooleanExtra("face_auth_is_strong", false)
        val timestamp = intent.getLongExtra("face_auth_timestamp", 0)
        val errMsgId = intent.getIntExtra("face_auth_error_msg_id", 0)      // 新增
        val errString = intent.getStringExtra("face_auth_error_string")

        Log.e(TAG, "========================================")
        Log.e(TAG, "收到人脸识别广播:")
        Log.e(TAG, "  结果: " + (if (success) "成功 ✅" else "失败 ❌"))
        Log.e(TAG, "  用户ID: $userId")
        Log.e(TAG, "  强生物识别: $isStrong")
        Log.e(TAG, "  时间戳: $timestamp")
        Log.e(TAG, "  错误消息ID: $errMsgId")
        Log.e(TAG, "  错误消息字符串: $errString")
        Log.e(TAG, "========================================")

        // 显示 Toast 作为额外验证
        try {
            Toast.makeText(context, "人脸识别${if (success) "成功" else "失败"}", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "Toast failed: ${e.message}")
        }

        // 通知监听器
        listener?.onFaceAuthResult(success, userId, isStrong, timestamp, errMsgId, errString)

        if (success) {
            handleFaceAuthSuccess(context)
        } else {
            handleFaceAuthFailed(context, errMsgId, errString)
        }
    }

    private fun handleFaceAuthSuccess(context: Context) {
        Log.e(TAG, "人脸识别成功，执行后续操作...")
    }

    private fun handleFaceAuthFailed(context: Context, errMsgId: Int, errString: String?) {
        Log.e(TAG, "人脸识别失败，启动错误提示Activity并拍照: errMsgId=$errMsgId, errString=$errString")

        // 启动相机拍照服务
        try {
            val timestamp = System.currentTimeMillis()
            val errorMsg = "Error ID: $errMsgId, Message: $errString"
            CaptureService.startCapture(context, timestamp, errorMsg)
            Log.e(TAG, "相机拍照服务已启动")
        } catch (e: Exception) {
            Log.e(TAG, "启动相机拍照服务失败: ${e.message}", e)
        }

        // 启动Activity显示错误提示
        try {
            val activityIntent = Intent(context, FaceAuthErrorActivity::class.java).apply {
                putExtra(FaceAuthErrorActivity.EXTRA_ERR_MSG_ID, errMsgId)
                putExtra(FaceAuthErrorActivity.EXTRA_ERR_STRING, errString)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(activityIntent)
            Log.e(TAG, "错误提示Activity已启动")
        } catch (e: Exception) {
            Log.e(TAG, "启动错误提示Activity失败: ${e.message}", e)
        }
    }
}