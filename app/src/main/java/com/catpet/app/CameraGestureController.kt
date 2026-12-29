package com.catpet.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs

enum class AirGesture {
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    WAVE_HELLO,
    HOLD_STOP
}

/**
 * Bo nhan dien cu chi tay qua Camera truoc (Camera2 + luoi do sang 32x24 sieu nhe ~11 FPS).
 * - Khong dung thu vien ngoai, khong gui anh ra mang, cuc mat may va tiet kiem pin.
 * - Nhan dien: Phat tay LEN / XUONG / TRAI / PHAI, vay tay chao, va che gan camera de dung.
 */
class CameraGestureController(
    private val context: Context,
    private val onGesture: (AirGesture) -> Unit
) {
    companion object {
        private const val TAG = "CamGesture"
        private const val GRID_W = 32
        private const val GRID_H = 24
        private const val MIN_FRAME_INTERVAL_MS = 85L
        private const val GESTURE_COOLDOWN_MS = 1100L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var sensorOrientation = 270
    private var running = false

    private val prevGrid = IntArray(GRID_W * GRID_H)
    private var hasPrev = false
    private var lastProcessMs = 0L
    private var lastTriggerMs = 0L

    // Theo doi quy dao tay trong 5 frame gan nhat
    private val histX = FloatArray(6)
    private val histY = FloatArray(6)
    private var histCount = 0
    private var darkFrames = 0
    private var lastHorizDir = 0
    private var lastHorizTimeMs = 0L

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "No CAMERA permission")
            return
        }
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val frontId = findFrontCamera(cm) ?: return

        running = true
        hasPrev = false
        histCount = 0
        darkFrames = 0

        bgThread = HandlerThread("PetCamGesture").also { it.start() }
        bgHandler = Handler(bgThread!!.looper)

        try {
            val chars = cm.getCameraCharacteristics(frontId)
            sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888)
            // Chon do phan giai nho nhat >= 160x120 de cuc ky mat may & it ton pin!
            val chosen = sizes
                ?.filter { it.width >= 160 && it.height >= 120 }
                ?.minByOrNull { it.width * it.height }
                ?: sizes?.minByOrNull { it.width * it.height }
                ?: android.util.Size(320, 240)

            val reader = ImageReader.newInstance(chosen.width, chosen.height, ImageFormat.YUV_420_888, 2)
            reader.setOnImageAvailableListener({ r ->
                val img = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
                try {
                    processImage(img)
                } finally {
                    img.close()
                }
            }, bgHandler)
            imageReader = reader

            cm.openCamera(frontId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (!running) {
                        camera.close()
                        return
                    }
                    cameraDevice = camera
                    startPreviewSession(camera, reader)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Camera error: $error")
                    camera.close()
                    cameraDevice = null
                    running = false
                }
            }, bgHandler)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start camera gesture", e)
            stop()
        }
    }

    @Suppress("DEPRECATION")
    private fun startPreviewSession(camera: CameraDevice, reader: ImageReader) {
        try {
            val surface = reader.surface
            camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (!running) return
                    captureSession = session
                    try {
                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(surface)
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        }
                        session.setRepeatingRequest(req.build(), null, bgHandler)
                        Log.d(TAG, "Camera gesture session active (sensorOrientation=$sensorOrientation)")
                    } catch (e: Exception) {
                        Log.e(TAG, "Repeating request failed", e)
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Log.e(TAG, "Session configure failed")
                }
            }, bgHandler)
        } catch (e: Exception) {
            Log.e(TAG, "createCaptureSession failed", e)
        }
    }

    fun stop() {
        running = false
        try { captureSession?.close() } catch (_: Exception) {}
        captureSession = null
        try { cameraDevice?.close() } catch (_: Exception) {}
        cameraDevice = null
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { bgThread?.quitSafely() } catch (_: Exception) {}
        bgThread = null
        bgHandler = null
        hasPrev = false
        histCount = 0
    }

    private fun findFrontCamera(cm: CameraManager): String? {
        return try {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_FRONT
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun processImage(img: android.media.Image) {
        val now = SystemClock.uptimeMillis()
        if (now - lastProcessMs < MIN_FRAME_INTERVAL_MS) return
        lastProcessMs = now

        val yPlane = img.planes[0]
        val buf = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val w = img.width
        val h = img.height

        var totalLuma = 0L
        var activeCells = 0
        var sumX = 0f
        var sumY = 0f
        var sumW = 0f

        for (gy in 0 until GRID_H) {
            val sy = (gy * h) / GRID_H
            val rowOff = sy * rowStride
            for (gx in 0 until GRID_W) {
                val sx = (gx * w) / GRID_W
                val idx = rowOff + sx * pixelStride
                if (idx >= buf.limit()) continue
                val luma = buf.get(idx).toInt() and 0xFF
                totalLuma += luma

                val cellIdx = gy * GRID_W + gx
                if (hasPrev) {
                    val diff = abs(luma - prevGrid[cellIdx])
                    if (diff > 24) {
                        activeCells++
                        val nx = gx.toFloat() / GRID_W
                        val ny = gy.toFloat() / GRID_H
                        // Quy doi toa do cam bien truoc sang toa do mat nguoi dung (portrait mirror)
                        val ux: Float
                        val uy: Float
                        when (sensorOrientation) {
                            270 -> {
                                ux = 1f - ny
                                uy = 1f - nx
                            }
                            90 -> {
                                ux = ny
                                uy = nx
                            }
                            else -> {
                                ux = 1f - nx
                                uy = ny
                            }
                        }
                        val weight = diff.toFloat()
                        sumX += ux * weight
                        sumY += uy * weight
                        sumW += weight
                    }
                }
                prevGrid[cellIdx] = luma
            }
        }
        hasPrev = true

        if (now - lastTriggerMs < GESTURE_COOLDOWN_MS) {
            histCount = 0
            return
        }

        // 1. Che gan camera bang long ban tay (man hinh toi han trong ~0.45s) -> HOLD_STOP!
        val avgLuma = totalLuma / (GRID_W * GRID_H)
        if (avgLuma < 24) {
            darkFrames++
            if (darkFrames >= 5) {
                darkFrames = 0
                histCount = 0
                emitGesture(AirGesture.HOLD_STOP, now)
            }
            return
        } else {
            darkFrames = 0
        }

        // 2. Theo doi chuyen dong ban tay du manh (bo qua nhieu nho cua mat/moi)
        if (activeCells >= 26 && sumW > 0f) {
            val cx = sumX / sumW
            val cy = sumY / sumW
            if (histCount < histX.size) {
                histX[histCount] = cx
                histY[histCount] = cy
                histCount++
            } else {
                for (i in 0 until histX.size - 1) {
                    histX[i] = histX[i + 1]
                    histY[i] = histY[i + 1]
                }
                histX[histX.size - 1] = cx
                histY[histY.size - 1] = cy
            }

            if (histCount >= 3) {
                val dx = histX[histCount - 1] - histX[0]
                val dy = histY[histCount - 1] - histY[0]
                val adx = abs(dx)
                val ady = abs(dy)

                if (adx > 0.24f && adx > ady * 1.25f) {
                    val dir = if (dx > 0f) 1 else -1
                    // Neu vay nguoc chieu lien tiep trong < 950ms -> WAVE_HELLO!
                    if (lastHorizDir != 0 && lastHorizDir != dir && (now - lastHorizTimeMs) < 950L) {
                        lastHorizDir = 0
                        histCount = 0
                        emitGesture(AirGesture.WAVE_HELLO, now)
                    } else {
                        lastHorizDir = dir
                        lastHorizTimeMs = now
                        histCount = 0
                        emitGesture(if (dir > 0) AirGesture.SWIPE_RIGHT else AirGesture.SWIPE_LEFT, now)
                    }
                } else if (ady > 0.22f && ady > adx * 1.25f) {
                    histCount = 0
                    lastHorizDir = 0
                    emitGesture(if (dy < 0f) AirGesture.SWIPE_UP else AirGesture.SWIPE_DOWN, now)
                }
            }
        } else {
            histCount = 0
        }
    }

    private fun emitGesture(g: AirGesture, nowMs: Long) {
        lastTriggerMs = nowMs
        Log.d(TAG, "Detected AirGesture: $g")
        mainHandler.post { onGesture(g) }
    }
}
