package com.catpet.app

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hinh nen dong (Live Wallpaper) cho phep chu meo xuat hien ngay phia sau Man hinh khoa & Man hinh chinh.
 * Dung Android Canvas thuan nen cuc ky tiet kiem pin, tu tam dung khi tat man hinh hoac mo app khac.
 */
class CatWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = CatWallpaperEngine()

    inner class CatWallpaperEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {

        private val handler = Handler(Looper.getMainLooper())
        private val catEngine = CatEngine()
        private val renderer = CatCanvasRenderer()
        private val catEngine2 = CatEngine()
        private val renderer2 = CatCanvasRenderer()
        private var wallPetCount = 1
        private val prefs = CatPrefs.prefs(this@CatWallpaperService)

        private var visible = false
        private var lastFrameNs = 0L
        private var theme = WallpaperTheme.NIGHT
        private var customBitmap: Bitmap? = null
        private var customBitmapVersion = -1
        private val customMatrix = Matrix()
        private var lastBgW = 0f
        private var lastBgH = 0f
        private var cachedWallFallback: List<PlatformLedge> = emptyList()

        private var starsX = FloatArray(38)
        private var starsY = FloatArray(38)
        private var starsR = FloatArray(38)
        private var starsPhase = FloatArray(38)

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF0B8") }
        private val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val yarnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val yarnLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        private val drawRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                drawFrame()
                handler.postDelayed(this, 30L)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            val rng = Random(42)
            for (i in starsX.indices) {
                starsX[i] = rng.nextFloat()
                starsY[i] = rng.nextFloat() * 0.62f
                starsR[i] = 1.4f + rng.nextFloat() * 2.8f
                starsPhase[i] = rng.nextFloat() * 6.28f
            }
            prefs.registerOnSharedPreferenceChangeListener(this)
            applyPrefs()
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            applyPrefs()
        }

        private fun applyPrefs() {
            theme = CatPrefs.getTheme(this@CatWallpaperService)
            wallPetCount = CatPrefs.getPetCount(this@CatWallpaperService)
            renderer.eyeColor = CatPrefs.getEyeColor(this@CatWallpaperService)
            renderer.bodyColor = CatPrefs.getCatColor(this@CatWallpaperService)
            renderer.accessory = CatPrefs.getAccessory(this@CatWallpaperService)
            renderer.species = CatPrefs.getSpecies(this@CatWallpaperService)
            catEngine.emotesEnabled = CatPrefs.isEmotesEnabled(this@CatWallpaperService)
            catEngine.speedMultiplier = CatPrefs.getSpeed(this@CatWallpaperService)
            catEngine.yarnEnabled = CatPrefs.showYarn(this@CatWallpaperService)

            renderer2.eyeColor = CatPrefs.getEyeColor2(this@CatWallpaperService)
            renderer2.bodyColor = CatPrefs.getCatColor2(this@CatWallpaperService)
            renderer2.accessory = CatPrefs.getAccessory2(this@CatWallpaperService)
            renderer2.species = CatPrefs.getSpecies2(this@CatWallpaperService)
            catEngine2.emotesEnabled = catEngine.emotesEnabled
            catEngine2.speedMultiplier = catEngine.speedMultiplier * 0.94f
            catEngine2.yarnEnabled = false

            loadCustomBgIfNeeded()
            val density = resources.displayMetrics.density
            if (catEngine.worldW > 100f) {
                catEngine.configureBounds(catEngine.worldW, catEngine.worldH, density, CatPrefs.getScale(this@CatWallpaperService))
                catEngine2.configureBounds(catEngine.worldW, catEngine.worldH, density, CatPrefs.getScale(this@CatWallpaperService) * 0.94f)
                if (catEngine.yarnEnabled && !catEngine.yarn.active) catEngine.resetYarn()
                updateBackgroundShader(catEngine.worldH)
            }
        }

        private fun loadCustomBgIfNeeded() {
            if (theme != WallpaperTheme.CUSTOM) {
                return
            }
            val ver = prefs.getInt(CatPrefs.KEY_CUSTOM_BG_VERSION, 0)
            if (customBitmap != null && ver == customBitmapVersion) return
            val file = CatPrefs.getCustomBgFile(this@CatWallpaperService)
            if (!file.exists()) {
                customBitmap = null
                return
            }
            try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var sample = 1
                val maxDim = 2200
                while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                customBitmap?.recycle()
                customBitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                customBitmapVersion = ver
                lastBgW = 0f
                lastBgH = 0f
            } catch (_: Exception) {
                customBitmap = null
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            val density = resources.displayMetrics.density
            catEngine.allowRoamingY = true
            catEngine.yarnEnabled = CatPrefs.showYarn(this@CatWallpaperService)
            catEngine.configureBounds(width.toFloat(), height.toFloat(), density, CatPrefs.getScale(this@CatWallpaperService))
            catEngine.y = height * 0.78f
            catEngine2.allowRoamingY = true
            catEngine2.configureBounds(width.toFloat(), height.toFloat(), density, CatPrefs.getScale(this@CatWallpaperService) * 0.94f)
            catEngine2.x = width * 0.68f
            catEngine2.y = height * 0.74f
            if (catEngine.yarnEnabled) catEngine.resetYarn()
            updateBackgroundShader(height.toFloat())
        }

        private fun updateBackgroundShader(h: Float) {
            bgPaint.shader = when (theme) {
                WallpaperTheme.NIGHT -> LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#0D1224"),
                        Color.parseColor("#18213B"),
                        Color.parseColor("#212742")
                    ),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
                WallpaperTheme.OLED -> null
                WallpaperTheme.CREAM -> LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#F5F1E8"),
                        Color.parseColor("#EFE9DB")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                WallpaperTheme.CUSTOM -> null
            }
        }

        private fun updateCustomMatrix(bmp: Bitmap, w: Float, h: Float) {
            if (w == lastBgW && h == lastBgH) return
            lastBgW = w
            lastBgH = h
            val bw = bmp.width.toFloat().coerceAtLeast(1f)
            val bh = bmp.height.toFloat().coerceAtLeast(1f)
            val scale = maxOf(w / bw, h / bh)
            val dx = (w - bw * scale) * 0.5f
            val dy = (h - bh * scale) * 0.5f
            customMatrix.reset()
            customMatrix.setScale(scale, scale)
            customMatrix.postTranslate(dx, dy)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(drawRunnable)
            if (visible) {
                lastFrameNs = 0L
                handler.post(drawRunnable)
            }
        }

        override fun onTouchEvent(event: MotionEvent?) {
            if (event?.actionMasked == MotionEvent.ACTION_DOWN) {
                catEngine.attractTo(event.x, event.y)
            }
            super.onTouchEvent(event)
        }

        private fun drawFrame() {
            val now = SystemClock.elapsedRealtimeNanos()
            val dt = if (lastFrameNs == 0L) 0.016f else (now - lastFrameNs) / 1_000_000_000f
            lastFrameNs = now
            // Dung toa do thanh thong bao thuc neu AccessibilityService dang bat, nguoc lai dung moc vung dong ho & thong bao
            if (CatPrefs.isPlatformClimbEnabled(this@CatWallpaperService)) {
                val detected = PlatformStore.ledges
                catEngine.platforms = if (detected.isNotEmpty()) {
                    detected
                } else {
                    if (cachedWallFallback.isEmpty()) {
                        val w = catEngine.worldW
                        val h = catEngine.worldH
                        cachedWallFallback = listOf(
                            PlatformLedge(w * 0.06f, w * 0.94f, h * 0.34f, isNotification = true),
                            PlatformLedge(w * 0.06f, w * 0.94f, h * 0.43f, isNotification = true),
                            PlatformLedge(w * 0.14f, w * 0.86f, h * 0.83f, isNotification = false)
                        )
                    }
                    cachedWallFallback
                }
            } else {
                catEngine.platforms = emptyList()
            }
            catEngine.step(dt)
            if (wallPetCount >= 2) {
                catEngine2.platforms = catEngine.platforms
                catEngine2.step(dt)
            }

            val holder = surfaceHolder ?: return
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()
                    drawSceneBackground(canvas, w, h)
                    if (catEngine.yarnEnabled && catEngine.yarn.active) {
                        drawYarnBall(canvas, catEngine.yarn)
                    }
                    if (wallPetCount >= 2) {
                        if (catEngine.y <= catEngine2.y) {
                            renderer.drawCat(canvas, catEngine, showGroundShadow = true)
                            renderer2.drawCat(canvas, catEngine2, showGroundShadow = true)
                        } else {
                            renderer2.drawCat(canvas, catEngine2, showGroundShadow = true)
                            renderer.drawCat(canvas, catEngine, showGroundShadow = true)
                        }
                    } else {
                        renderer.drawCat(canvas, catEngine, showGroundShadow = true)
                    }
                }
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {
                    }
                }
            }
        }

        private fun drawSceneBackground(canvas: Canvas, w: Float, h: Float) {
            when (theme) {
                WallpaperTheme.OLED -> {
                    bgPaint.shader = null
                    bgPaint.color = Color.BLACK
                    canvas.drawRect(0f, 0f, w, h, bgPaint)
                }
                WallpaperTheme.NIGHT -> {
                    if (bgPaint.shader == null) updateBackgroundShader(h)
                    canvas.drawRect(0f, 0f, w, h, bgPaint)

                    // Trang nho nhe nhang
                    moonPaint.color = Color.argb(40, 255, 240, 184)
                    canvas.drawCircle(w * 0.78f, h * 0.19f, w * 0.11f, moonPaint)
                    moonPaint.color = Color.parseColor("#FFF0B8")
                    canvas.drawCircle(w * 0.78f, h * 0.19f, w * 0.055f, moonPaint)

                    // Sao lap lanh em diu
                    for (i in starsX.indices) {
                        val tw = (sin(catEngine.totalTime * 1.4f + starsPhase[i]) * 0.5f + 0.5f)
                        starPaint.alpha = (85 + tw * 160).toInt()
                        canvas.drawCircle(starsX[i] * w, starsY[i] * h, starsR[i] * (0.7f + tw * 0.45f), starPaint)
                    }

                    // Nen dat doi mem mai
                    hillPaint.color = Color.parseColor("#131727")
                    canvas.drawOval(-w * 0.25f, h * 0.68f, w * 1.25f, h * 1.22f, hillPaint)
                }
                WallpaperTheme.CREAM -> {
                    if (bgPaint.shader == null) updateBackgroundShader(h)
                    canvas.drawRect(0f, 0f, w, h, bgPaint)
                    hillPaint.color = Color.parseColor("#E5DEC9")
                    canvas.drawOval(-w * 0.2f, h * 0.72f, w * 1.2f, h * 1.24f, hillPaint)
                }
                WallpaperTheme.CUSTOM -> {
                    val bmp = customBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        updateCustomMatrix(bmp, w, h)
                        canvas.drawColor(Color.BLACK)
                        canvas.drawBitmap(bmp, customMatrix, null)
                    } else {
                        canvas.drawColor(Color.parseColor("#0D1224"))
                    }
                }
            }
        }

        private fun drawYarnBall(canvas: Canvas, ball: YarnBall) {
            canvas.save()
            canvas.translate(ball.x, ball.y - ball.radius * 0.85f)
            canvas.rotate(Math.toDegrees(ball.rot.toDouble()).toFloat())

            yarnPaint.color = Color.WHITE
            canvas.drawCircle(0f, 0f, ball.radius + 3.8f, yarnPaint)
            yarnPaint.color = Color.parseColor("#FFD43B")
            canvas.drawCircle(0f, 0f, ball.radius, yarnPaint)

            yarnLinePaint.color = Color.parseColor("#C99600")
            yarnLinePaint.strokeWidth = 2.6f
            val r = ball.radius
            canvas.drawArc(-r * 0.85f, -r * 0.65f, r * 0.85f, r * 0.65f, 15f, 155f, false, yarnLinePaint)
            canvas.drawArc(-r * 0.6f, -r * 0.9f, r * 0.6f, r * 0.9f, 200f, 150f, false, yarnLinePaint)
            canvas.drawLine(-r * 0.7f, -r * 0.1f, r * 0.75f, r * 0.2f, yarnLinePaint)
            canvas.restore()

            // Soi len nho bay nhe phia sau
            yarnLinePaint.color = Color.parseColor("#E6B800")
            yarnLinePaint.strokeWidth = 3.0f
            val sx = ball.x - ball.radius * 0.8f
            val sy = ball.y - 3f
            canvas.drawLine(sx, sy, sx - 18f, sy + sin(catEngine.totalTime * 2f) * 3f + 2f, yarnLinePaint)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawRunnable)
            prefs.unregisterOnSharedPreferenceChangeListener(this)
            customBitmap?.recycle()
            customBitmap = null
            super.onDestroy()
        }
    }
}
