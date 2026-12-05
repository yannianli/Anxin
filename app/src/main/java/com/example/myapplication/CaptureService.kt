package com.example.myapplication

import android.app.Service
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class CaptureService : Service() {

    companion object {
        private const val TAG = "CaptureService"
        const val EXTRA_TIMESTAMP = "extra_timestamp"
        const val EXTRA_ERROR_MSG = "extra_error_msg"
        private const val CAMERA_ID = "1" // 前置摄像头（用于拍摄人脸）

        fun startCapture(context: android.content.Context, timestamp: Long, errorMsg: String?) {
            val intent = Intent(context, CaptureService::class.java).apply {
                putExtra(EXTRA_TIMESTAMP, timestamp)
                putExtra(EXTRA_ERROR_MSG, errorMsg)
            }
            context.startService(intent)
        }
    }

    private var cameraDevice: CameraDevice? = null
    private var imageReader: ImageReader? = null
    private var captureSession: CameraCaptureSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private val isCapturing = AtomicBoolean(false)
    private var timestamp: Long = 0
    private var errorMsg: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        timestamp = intent?.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis()) ?: System.currentTimeMillis()
        errorMsg = intent?.getStringExtra(EXTRA_ERROR_MSG)

        Log.e(TAG, "CaptureService started, timestamp: $timestamp, error: $errorMsg")

        // 创建前台服务通知
        createNotificationChannel()
        val notification = createNotification()
        startForeground(1, notification)

        Log.d(TAG, "Foreground service started")

        // 打开相机并拍照
        openCameraAndCapture()

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                "face_auth_capture",
                "Face Auth Capture",
                android.app.NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "人脸识别失败拍照服务"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): android.app.Notification {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = android.app.PendingIntent.getActivity(
            this, 0, notificationIntent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        return androidx.core.app.NotificationCompat.Builder(this, "face_auth_capture")
            .setContentTitle("人脸识别拍照")
            .setContentText("正在拍摄照片...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun openCameraAndCapture() {
        val cameraManager = getSystemService(android.content.Context.CAMERA_SERVICE) as CameraManager

        try {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.CAMERA
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                Log.e(TAG, "Camera permission not granted!")
                stopSelf()
                return
            }

            cameraManager.openCamera(CAMERA_ID, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    Log.d(TAG, "Camera opened successfully")
                    cameraDevice = camera
                    createCaptureSession()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    Log.e(TAG, "Camera disconnected")
                    camera.close()
                    stopSelf()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Camera error: $error")
                    camera.close()
                    stopSelf()
                }
            }, handler)
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to open camera", e)
            stopSelf()
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception - permission denied", e)
            stopSelf()
        }
    }

    private fun createCaptureSession() {
        val camera = cameraDevice ?: run {
            Log.e(TAG, "Camera device is null")
            stopSelf()
            return
        }

        try {
            // 创建 ImageReader
            imageReader = ImageReader.newInstance(1920, 1080, android.graphics.ImageFormat.JPEG, 1)
            imageReader?.setOnImageAvailableListener({ reader ->
                Log.d(TAG, "Image available callback triggered")
                try {
                    val image = reader.acquireNextImage()
                    if (image != null) {
                        Log.d(TAG, "Image acquired successfully, format: ${image.format}, width: ${image.width}, height: ${image.height}")
                        saveImage(image)
                        reader.close()
                    } else {
                        Log.e(TAG, "Failed to acquire image - acquireNextImage returned null")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error acquiring image", e)
                }
            }, handler)

            camera.createCaptureSession(
                listOf(imageReader?.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        Log.d(TAG, "Capture session configured")
                        captureSession = session
                        capturePhoto()
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Failed to configure capture session")
                        stopSelf()
                    }
                },
                handler
            )
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to create capture session", e)
            stopSelf()
        }
    }

    private fun capturePhoto() {
        val session = captureSession ?: run {
            Log.e(TAG, "Capture session is null")
            stopSelf()
            return
        }

        if (!isCapturing.compareAndSet(false, true)) {
            Log.w(TAG, "Already capturing")
            return
        }

        try {
            val captureRequest = session.device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(imageReader?.surface!!)
                set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                set(CaptureRequest.JPEG_ORIENTATION, 0) // 根据需要调整方向
            }

            session.capture(
                captureRequest.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: android.hardware.camera2.TotalCaptureResult
                    ) {
                        Log.d(TAG, "Photo captured successfully")
                        handler.postDelayed({
                            releaseResources()
                            stopSelf()
                        }, 1000)
                    }

                    override fun onCaptureFailed(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        failure: android.hardware.camera2.CaptureFailure
                    ) {
                        Log.e(TAG, "Photo capture failed: ${failure.reason}")
                        releaseResources()
                        stopSelf()
                    }
                },
                handler
            )
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to capture photo", e)
            isCapturing.set(false)
            releaseResources()
            stopSelf()
        }
    }

    private fun saveImage(image: android.media.Image) {
        var file: File? = null
        try {
            Log.d(TAG, "Saving image...")

            val saveDir = File(filesDir, "face_auth_failures")
            Log.d(TAG, "Save directory: ${saveDir.absolutePath}")

            if (!saveDir.exists()) {
                val created = saveDir.mkdirs()
                Log.d(TAG, "Directory created: $created")
                if (!created) {
                    Log.e(TAG, "Failed to create directory: ${saveDir.absolutePath}")
                }
            }

            // 检查目录是否可写
            if (!saveDir.canWrite()) {
                Log.e(TAG, "Directory is not writable: ${saveDir.absolutePath}")
                return
            }

            // 生成文件名
            val fileName = "face_auth_failure_${timestamp}.jpg"
            file = File(saveDir, fileName)
            Log.d(TAG, "Target file: ${file.absolutePath}")

            // 获取图像数据
            val buffer = image.planes[0].buffer
            val bufferSize = buffer.remaining()
            Log.d(TAG, "Image buffer size: $bufferSize bytes")

            val bytes = ByteArray(bufferSize)
            buffer.get(bytes)
            Log.d(TAG, "Image data copied to byte array, size: ${bytes.size}")

            // 写入文件
            FileOutputStream(file).use { output ->
                output.write(bytes)
                output.flush() // 确保数据写入磁盘
                output.getFD().sync() // 强制同步到文件系统
                Log.d(TAG, "Bytes written to file: ${bytes.size}")
            }

            // 验证文件是否存在
            if (file.exists()) {
                val fileSize = file.length()
                Log.d(TAG, "✓✓✓ Image saved successfully: ${file.absolutePath}, size: $fileSize bytes")

                // 验证文件可读
                if (file.canRead()) {
                    Log.d(TAG, "✓ File is readable")
                } else {
                    Log.e(TAG, "✗ File is not readable")
                }
            } else {
                Log.e(TAG, "✗✗✗ File does not exist after write: ${file.absolutePath}")

                // 尝试列出目录内容
                val files = saveDir.listFiles()
                Log.d(TAG, "Directory contents count: ${files?.size ?: 0}")
                files?.forEach { f ->
                    Log.d(TAG, "  - ${f.name}: ${f.length()} bytes, exists=${f.exists()}")
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "✗✗✗ Failed to save image", e)
            e.printStackTrace()
        } finally {
            image.close()
            Log.d(TAG, "Image closed")
        }
    }

    private fun releaseResources() {
        captureSession?.close()
        captureSession = null
        cameraDevice?.close()
        cameraDevice = null
        imageReader?.close()
        imageReader = null
        isCapturing.set(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "CaptureService destroyed")
        releaseResources()
    }
}
