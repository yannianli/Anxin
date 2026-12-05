package com.example.myapplication

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.*
import java.lang.reflect.Method

/**
 * 音频播放管理器
 * 功能：播放音频、强制最大音量、禁用物理音量按键
 */
class AudioPlayManager(private val context: Context) {

    @SuppressLint("PrivateApi")
    companion object {
        private const val TAG = "AudioPlayManager"
        private const val CHECK_VOLUME_INTERVAL = 500L  // 音量检测间隔（毫秒）
        private const val PROP_BLOCK_KEYS = "sys.block_keys"  // 系统属性：是否拦截按键
        private const val AUDIO_RES_NAME = "one_two_three"  // raw 资源名称（不含扩展名）

        // 反射缓存
        private var systemPropertiesSetMethod: Method? = null
        private var systemPropertiesGetClass: Class<*>? = null

        init {
            try {
                // 通过反射获取 SystemProperties 类
                val spClass = Class.forName("android.os.SystemProperties")
                systemPropertiesGetClass = spClass
                systemPropertiesSetMethod = spClass.getMethod("set", String::class.java, String::class.java)
                Log.d(TAG, "SystemProperties reflection initialized successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize SystemProperties reflection", e)
            }
        }

        /**
         * 设置系统属性
         */
        private fun setSystemProperty(key: String, value: String): Boolean {
            return try {
                systemPropertiesSetMethod?.invoke(null, key, value)
                Log.d(TAG, "SystemProperty set: $key = $value")
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set system property: $key = $value", e)
                false
            }
        }

        /**
         * 获取 raw 资源的 AssetFileDescriptor
         */
        fun getAudioAssetDescriptor(context: Context): AssetFileDescriptor {
            val resId = context.resources.getIdentifier(
                AUDIO_RES_NAME,
                "raw",
                context.packageName
            )

            if (resId == 0) {
                throw IllegalArgumentException("Raw resource not found: $AUDIO_RES_NAME")
            }

            return context.resources.openRawResourceFd(resId)
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var volumeCheckJob: Job? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // 播放状态
    var isPlaying: Boolean = false
        private set

    // 音量锁定状态
    var isVolumeLocked: Boolean = false
        private set

    /**
     * 开始播放音频
     */
    fun startPlayback(onError: ((String) -> Unit)? = null) {
        if (isPlaying) {
            Log.w(TAG, "Already playing, ignoring start request")
            return
        }

        var afd: AssetFileDescriptor? = null

        try {
            // 获取 raw 资源的 AssetFileDescriptor
            afd = getAudioAssetDescriptor(context)

            Log.d(TAG, "Starting playback from raw resource: one_two_three")

            // 设置系统属性，通知系统拦截音量键和电源键
            setSystemProperty(PROP_BLOCK_KEYS, "1")

            // 设置最大音量
            setMaxVolume()

            // 创建 MediaPlayer
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                prepareAsync()

                setOnPreparedListener {
                    Log.d(TAG, "MediaPlayer prepared, starting playback")
                    start()
                    this@AudioPlayManager.isPlaying = true
                    isLooping = true  // 循环播放
                    // 开始音量锁定
                    this@AudioPlayManager.startVolumeLock()
                }

                setOnErrorListener { _, what, extra ->
                    val errorMsg = "播放错误: what=$what, extra=$extra"
                    Log.e(TAG, errorMsg)
                    this@AudioPlayManager.stopPlayback()
                    onError?.invoke(errorMsg)
                    true
                }

                setOnCompletionListener {
                    Log.d(TAG, "Playback completed, looping...")
                    // 由于设置了 looping，这里不会真正调用
                }
            }

        } catch (e: Exception) {
            val errorMsg = "启动播放失败: ${e.message}"
            Log.e(TAG, errorMsg, e)
            afd?.close()
            stopPlayback()
            onError?.invoke(errorMsg)
        }
    }

    /**
     * 停止播放
     */
    fun stopPlayback() {
        Log.d(TAG, "Stopping playback")
        isPlaying = false

        // 清除系统属性，恢复按键功能
        setSystemProperty(PROP_BLOCK_KEYS, "0")

        // 停止音量锁定
        stopVolumeLock()

        // 释放 MediaPlayer
        mediaPlayer?.apply {
            if (isPlaying) {
                stop()
            }
            reset()
            release()
        }
        mediaPlayer = null
    }

    /**
     * 设置最大音量
     */
    private fun setMaxVolume() {
        val streamType = AudioManager.STREAM_MUSIC
        val maxVolume = audioManager.getStreamMaxVolume(streamType)
        audioManager.setStreamVolume(streamType, maxVolume, 0)
        Log.d(TAG, "Volume set to max: $maxVolume")
    }

    /**
     * 开始音量锁定（定时检测并恢复最大音量）
     */
    private fun startVolumeLock() {
        if (isVolumeLocked) {
            Log.w(TAG, "Volume lock already active")
            return
        }

        isVolumeLocked = true
        val streamType = AudioManager.STREAM_MUSIC
        val maxVolume = audioManager.getStreamMaxVolume(streamType)

        Log.d(TAG, "Starting volume lock at: $maxVolume")

        volumeCheckJob = scope.launch {
            while (isActive && isPlaying) {
                delay(CHECK_VOLUME_INTERVAL)

                val currentVolume = audioManager.getStreamVolume(streamType)
                if (currentVolume != maxVolume) {
                    Log.d(TAG, "Volume changed from max ($maxVolume) to $currentVolume, restoring...")
                    audioManager.setStreamVolume(streamType, maxVolume, 0)
                }
            }
        }
    }

    /**
     * 停止音量锁定
     */
    private fun stopVolumeLock() {
        if (!isVolumeLocked) {
            return
        }

        Log.d(TAG, "Stopping volume lock")
        isVolumeLocked = false
        volumeCheckJob?.cancel()
        volumeCheckJob = null
    }

    /**
     * 释放资源
     */
    fun release() {
        Log.d(TAG, "Releasing AudioPlayManager")
        stopPlayback()
        scope.cancel()
    }
}
