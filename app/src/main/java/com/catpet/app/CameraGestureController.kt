package com.catpet.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlin.math.abs
import kotlin.math.hypot

enum class AirGesture {
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    WAVE_HELLO,
    POINT_UP_NOTIF,
    POINT_DOWN_RELAX,
    PINCH_TOGGLE,
    FIST_BACK,
    BACK_HAND_HOME,
    FINGER_1_ZALO,
    FINGER_2_FACEBOOK,
    FINGER_3_MESSENGER,
    FINGER_4_PETSCARE
}

/**
 * Bo nhan dien 21 khop ban tay bang MediaPipe Hand Landmarker (on-device, offline, ~15 FPS, sieu nhanh & mat may).
 * - Nhan dien chinh xac 1/2/3/4 ngon mo app (Zalo / Facebook / Messenger / Pets-Care).
 * - Phat tay phai/trai/len/xuong -> vuot man hinh tuc thi!
 * - Chup 2 ngon -> bat/tat nut gan nhat.
 * - Chia 1 ngon len troi -> keo thanh thong bao. Chi xuong dat -> ngoi thu gian.
 * - Nam tay gan -> Back. Lung ban tay -> Home. Vay tay -> chao lai.
 */
class CameraGestureController(
    private val context: Context,
    private val onGesture: (AirGesture) -> Unit
) {
    companion object {
        private const val TAG = "CamGesture"
        private const val MODEL_ASSET = "hand_landmarker.task"
        private const val MIN_FRAME_INTERVAL_MS = 65L // ~15 FPS cuc nhay nhung van mat may!
        private const val SWIPE_COOLDOWN_MS = 600L
        private const val POSE_COOLDOWN_MS = 1600L
        private const val OUT_W = 240
        private const val OUT_H = 320
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var handLandmarker: HandLandmarker? = null
    private var sensorOrientation = 270
    private var running = false

    private var rgbBitmap: Bitmap? = null
    private var rgbPixels: IntArray? = null
    private var lastProcessMs = 0L
    private var lastTriggerMs = 0L

    // Theo doi quy dao ban tay de nhan dien phat tay / vay tay sieu nhay!
    private val histX = FloatArray(5)
    private val histY = FloatArray(5)
    private var histCount = 0
    private var lastHorizDir = 0
    private var lastHorizTimeMs = 0L

    // On dinh tu the tinh (chi can giu ~3 frame ~180ms de phan hoi nhanh ma khong bam nham!)
    private var candidatePose: AirGesture? = null
    private var candidateFrames = 0
    private var lastDebugLogMs = 0L
    private var frameCounter = 0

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
        histCount = 0
        candidatePose = null
        candidateFrames = 0

        bgThread = HandlerThread("PetCamGesture").also { it.start() }
        bgHandler = Handler(bgThread!!.looper)

        bgHandler?.post {
            if (!initLandmarker()) {
                running = false
                return@post
            }
            openFrontCamera(cm, frontId)
        }
    }

    private fun initLandmarker(): Boolean {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET)
                .build()
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.58f)
                .setMinHandPresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.50f)
                .build()
            handLandmarker = HandLandmarker.createFromOptions(context, options)
            rgbBitmap = Bitmap.createBitmap(OUT_W, OUT_H, Bitmap.Config.ARGB_8888)
            rgbPixels = IntArray(OUT_W * OUT_H)
            Log.d(TAG, "MediaPipe HandLandmarker initialized")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to init HandLandmarker", e)
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun openFrontCamera(cm: CameraManager, frontId: String) {
        try {
            val chars = cm.getCameraCharacteristics(frontId)
            sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888)
            val chosen = sizes
                ?.filter { it.width >= 240 && it.height >= 180 }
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
            Log.e(TAG, "Failed to open front camera", e)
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
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        }
                        session.setRepeatingRequest(req.build(), null, bgHandler)
                        Log.d(TAG, "MediaPipe camera session active (rot=$sensorOrientation)")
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
        try { handLandmarker?.close() } catch (_: Exception) {}
        handLandmarker = null
        try { rgbBitmap?.recycle() } catch (_: Exception) {}
        rgbBitmap = null
        rgbPixels = null
        try { bgThread?.quitSafely() } catch (_: Exception) {}
        bgThread = null
        bgHandler = null
        histCount = 0
        candidatePose = null
        candidateFrames = 0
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

        val landmarker = handLandmarker ?: return
        val bmp = rgbBitmap ?: return
        val pix = rgbPixels ?: return

        // Chuyen YUV -> Bitmap RGB (240x320) xoay dung chieu guong camera truoc -> MediaPipe chay cuc nhanh!
        yuvToPortraitMirrorBitmap(img, bmp, pix)
        frameCounter++
        val mpImage = BitmapImageBuilder(bmp).build()
        val result = try {
            landmarker.detect(mpImage)
        } catch (e: Exception) {
            Log.e(TAG, "detect() failed", e)
            return
        }

        val hands = result.landmarks()
        if (hands.isEmpty()) {
            if (now - lastDebugLogMs > 2000L) {
                lastDebugLogMs = now
                Log.d(TAG, "No hand in frame (frames=$frameCounter, img=${img.width}x${img.height})")
            }
            histCount = 0
            candidatePose = null
            candidateFrames = 0
            return
        }

        val lm = hands[0]
        val handedness = result.handednesses().firstOrNull()?.firstOrNull()?.categoryName() ?: "Right"

        val wrist = lm[0]
        val thumbTip = lm[4]
        val indexMcp = lm[5]
        val indexPip = lm[6]
        val indexTip = lm[8]
        val middleMcp = lm[9]
        val middlePip = lm[10]
        val middleTip = lm[12]
        val ringPip = lm[14]
        val ringTip = lm[16]
        val pinkyMcp = lm[17]
        val pinkyPip = lm[18]
        val pinkyTip = lm[20]

        val handScale = hypot(middleMcp.x() - wrist.x(), middleMcp.y() - wrist.y()).coerceAtLeast(0.06f)

        // Kiem tra trang thai tung ngon tay bang ty le khoang cach tu co tay (chuan ke ca khi tay nghieng!)
        fun isExtended(tipIdx: Int, pipIdx: Int): Boolean {
            val dTip = hypot(lm[tipIdx].x() - wrist.x(), lm[tipIdx].y() - wrist.y())
            val dPip = hypot(lm[pipIdx].x() - wrist.x(), lm[pipIdx].y() - wrist.y())
            return dTip > dPip * 1.08f
        }

        val indexUp = isExtended(8, 6)
        val middleUp = isExtended(12, 10)
        val ringUp = isExtended(16, 14)
        val pinkyUp = isExtended(20, 18)
        val thumbOut = hypot(thumbTip.x() - pinkyMcp.x(), thumbTip.y() - pinkyMcp.y()) > handScale * 1.15f

        val fingersUpCount = (if (indexUp) 1 else 0) + (if (middleUp) 1 else 0) + (if (ringUp) 1 else 0) + (if (pinkyUp) 1 else 0)

        // 1. KIEM TRA TOC DO DI CHUYEN BAN TAY -> TACH RACH ROI PHAY TAY (DONG) vs TU THE TINH (1-4 NGON, BACK, HOME)!
        val cx = middleMcp.x()
        val cy = middleMcp.y()
        val prevCx = if (histCount > 0) histX[histCount - 1] else cx
        val prevCy = if (histCount > 0) histY[histCount - 1] else cy
        val stepMove = hypot(cx - prevCx, cy - prevCy)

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

        // Phay tay nhanh (chi can >= 3 frame ~190ms) -> vuot tuc thi!
        if (histCount >= 3 && fingersUpCount >= 2 && (now - lastTriggerMs) >= SWIPE_COOLDOWN_MS) {
            val dx = histX[histCount - 1] - histX[0]
            val dy = histY[histCount - 1] - histY[0]
            val adx = abs(dx)
            val ady = abs(dy)

            if (adx > 0.17f && adx > ady * 1.30f) {
                val dir = if (dx > 0f) 1 else -1
                if (fingersUpCount >= 3 && lastHorizDir != 0 && lastHorizDir != dir && (now - lastHorizTimeMs) < 850L) {
                    lastHorizDir = 0
                    histCount = 0
                    candidatePose = null
                    candidateFrames = 0
                    emitGesture(AirGesture.WAVE_HELLO, now)
                    return
                }
                lastHorizDir = dir
                lastHorizTimeMs = now
                histCount = 0
                candidatePose = null
                candidateFrames = 0
                emitGesture(if (dir > 0) AirGesture.SWIPE_RIGHT else AirGesture.SWIPE_LEFT, now)
                return
            } else if (ady > 0.16f && ady > adx * 1.30f) {
                histCount = 0
                lastHorizDir = 0
                candidatePose = null
                candidateFrames = 0
                emitGesture(if (dy < 0f) AirGesture.SWIPE_UP else AirGesture.SWIPE_DOWN, now)
                return
            }
        }

        // Bo qua ban tay qua nho o xa / tay cam dien thoai o sat mep duoi -> het bao nham mo Pets-Care!
        if (handScale < 0.16f || middleMcp.y() > 0.78f) {
            candidatePose = null
            candidateFrames = 0
            return
        }

        // Neu tay DANG DI CHUYEN -> tuyet doi KHONG nhan dien tu the tinh (tranh mo nham Pets-Care / Zalo luc dang phay tay!)
        if (stepMove > 0.042f) {
            candidatePose = null
            candidateFrames = 0
            return
        }

        if ((now - lastTriggerMs) < POSE_COOLDOWN_MS) {
            candidatePose = null
            candidateFrames = 0
            return
        }

        // 2. KIEM TRA TU THE BAN TAY TINH (PINCH, CHI XUONG, CHI LEN TROI, NAM TAY, LUNG BAN TAY, 1-2-3-4 NGON)
        // Chi tinh Pinch khi ngon cai chup vao ngon tro/giua dang DUA LEN (tranh nham khi ngon giua dang gap xuong luc gio 1 ngon!)
        val pinchIndex = hypot(thumbTip.x() - indexTip.x(), thumbTip.y() - indexTip.y()) < handScale * 0.34f &&
            indexTip.y() < indexMcp.y() + 0.02f
        val pinchMiddle = hypot(thumbTip.x() - middleTip.x(), thumbTip.y() - middleTip.y()) < handScale * 0.34f &&
            middleTip.y() < middleMcp.y() + 0.02f && indexUp
        val isPinch = (pinchIndex || pinchMiddle) && (fingersUpCount >= 1)

        // Chi ngon tro xuong dat (dau ngon tro thap hon khop goc & co tay)
        val indexPointingDown = (indexTip.y() > indexMcp.y() + handScale * 0.45f) &&
            (indexTip.y() > indexPip.y() + 0.02f) &&
            !middleUp && !ringUp && !pinkyUp

        // Nam tay lai gan (0 ngon gio, ban tay du to)
        val isFist = fingersUpCount == 0 && !thumbOut && !indexPointingDown && handScale > 0.12f

        // Lung ban tay (5 ngon mo, chieu Index-Pinky dao nguoc so voi long ban tay!)
        val isBackOfHand = fingersUpCount == 4 && thumbOut && (
            if (handedness.equals("Right", true)) indexMcp.x() > pinkyMcp.x()
            else indexMcp.x() < pinkyMcp.x()
        )

        val detectedPose: AirGesture? = when {
            isPinch -> AirGesture.PINCH_TOGGLE
            indexPointingDown -> AirGesture.POINT_DOWN_RELAX
            isFist -> AirGesture.FIST_BACK
            isBackOfHand -> AirGesture.BACK_HAND_HOME
            // 1 ngon: chia len cao phia tren khung hinh -> keo thanh thong bao; de tam giua -> mo Zalo!
            indexUp && !middleUp && !ringUp && !pinkyUp ->
                if (indexTip.y() < 0.34f) AirGesture.POINT_UP_NOTIF else AirGesture.FINGER_1_ZALO
            // 2 ngon -> Facebook
            indexUp && middleUp && !ringUp && !pinkyUp -> AirGesture.FINGER_2_FACEBOOK
            // 3 ngon -> Messenger
            indexUp && middleUp && ringUp && !pinkyUp -> AirGesture.FINGER_3_MESSENGER
            // 4 ngon (khep ngon cai) -> Pets-Care
            fingersUpCount == 4 && !thumbOut -> AirGesture.FINGER_4_PETSCARE
            else -> null
        }

        if (now - lastDebugLogMs > 900L) {
            lastDebugLogMs = now
            Log.d(TAG, "HAND seen! up=$fingersUpCount (I=$indexUp M=$middleUp R=$ringUp P=$pinkyUp T=$thumbOut) hand=$handedness idxY=${"%.2f".format(indexTip.y())} scale=${"%.2f".format(handScale)} pose=$detectedPose")
        }

        if (detectedPose != null) {
            if (detectedPose == candidatePose) {
                candidateFrames++
                // Mo app (1-4 ngon) & Home can giu tay yen ~5 frame (~0.32s) de khong bao gio kich hoat nham khi phay tay!
                val needed = when (detectedPose) {
                    AirGesture.FINGER_1_ZALO,
                    AirGesture.FINGER_2_FACEBOOK,
                    AirGesture.FINGER_3_MESSENGER,
                    AirGesture.FINGER_4_PETSCARE,
                    AirGesture.BACK_HAND_HOME -> 5
                    else -> 3
                }
                if (candidateFrames >= needed) {
                    candidatePose = null
                    candidateFrames = 0
                    emitGesture(detectedPose, now)
                }
            } else {
                candidatePose = detectedPose
                candidateFrames = 1
            }
        } else {
            candidatePose = null
            candidateFrames = 0
        }
    }

    private fun yuvToPortraitMirrorBitmap(img: android.media.Image, outBmp: Bitmap, outPix: IntArray) {
        val yPlane = img.planes[0]
        val uPlane = img.planes[1]
        val vPlane = img.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride
        val w = img.width
        val h = img.height

        for (oy in 0 until OUT_H) {
            val ny = oy.toFloat() / OUT_H
            for (ox in 0 until OUT_W) {
                val nx = ox.toFloat() / OUT_W
                val sx: Int
                val sy: Int
                when (sensorOrientation) {
                    270 -> {
                        sx = ((1f - ny) * (w - 1)).toInt().coerceIn(0, w - 1)
                        sy = ((1f - nx) * (h - 1)).toInt().coerceIn(0, h - 1)
                    }
                    90 -> {
                        sx = (ny * (w - 1)).toInt().coerceIn(0, w - 1)
                        sy = (nx * (h - 1)).toInt().coerceIn(0, h - 1)
                    }
                    else -> {
                        sx = ((1f - nx) * (w - 1)).toInt().coerceIn(0, w - 1)
                        sy = (ny * (h - 1)).toInt().coerceIn(0, h - 1)
                    }
                }
                val yIdx = sy * yRowStride + sx * yPixStride
                val uvIdxU = (sy shr 1) * uRowStride + (sx shr 1) * uPixStride
                val uvIdxV = (sy shr 1) * vRowStride + (sx shr 1) * vPixStride
                val yVal = if (yIdx < yBuf.limit()) (yBuf.get(yIdx).toInt() and 0xFF) else 128
                val uVal = if (uvIdxU < uBuf.limit()) ((uBuf.get(uvIdxU).toInt() and 0xFF) - 128) else 0
                val vVal = if (uvIdxV < vBuf.limit()) ((vBuf.get(uvIdxV).toInt() and 0xFF) - 128) else 0

                val r = (yVal + (1.370705f * vVal).toInt()).coerceIn(0, 255)
                val g = (yVal - (0.337633f * uVal).toInt() - (0.698001f * vVal).toInt()).coerceIn(0, 255)
                val b = (yVal + (1.732446f * uVal).toInt()).coerceIn(0, 255)
                outPix[oy * OUT_W + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        outBmp.setPixels(outPix, 0, OUT_W, 0, 0, OUT_W, OUT_H)
    }

    private fun emitGesture(g: AirGesture, nowMs: Long) {
        lastTriggerMs = nowMs
        Log.d(TAG, "Detected AirGesture: $g")
        mainHandler.post { onGesture(g) }
    }
}
