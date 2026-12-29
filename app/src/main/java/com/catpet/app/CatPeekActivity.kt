package com.catpet.app

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.sin

/**
 * Man hinh den thuan (OLED) danh thuc nhe trong vai giay khi man hinh dang tat:
 * chu meo sticker ngoi len tu mep duoi, nhin qua nhin lai, chop mat, giat tai, roi tut xuong di ngu lai.
 */
class CatPeekActivity : Activity(), Choreographer.FrameCallback {

    private val engine = CatEngine()
    private val renderer = CatCanvasRenderer()
    private val engine2 = CatEngine()
    private val renderer2 = CatCanvasRenderer()
    private var petCount = 1
    private lateinit var peekView: PeekView
    private var lastNs = 0L
    private var elapsed = 0f
    private var finished = false
    private var wakeLock: PowerManager.WakeLock? = null

    private val totalDuration = 5.4f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlatformStore.isPeekActivityActive = true
        PlatformStore.onPeekStateChanged?.invoke()

        // Hien thi tren man hinh khoa va tu bat sang nhe (chi nen den thuan)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.setBackgroundColor(Color.BLACK)

        // Danh thuc man hinh nhe trong toi da 7 giay
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "CatPet:PeekWake"
            ).apply {
                acquire(7000L)
            }
        } catch (_: Exception) {
        }

        petCount = CatPrefs.getPetCount(this)
        renderer.eyeColor = CatPrefs.getEyeColor(this)
        renderer.bodyColor = CatPrefs.getCatColor(this)
        renderer.species = CatPrefs.getSpecies(this)
        renderer.accessory = CatPrefs.getAccessory(this)
        renderer.rbxSkinColor = CatPrefs.getRbxSkin(this, 1)
        renderer.rbxShirtColor = CatPrefs.getRbxShirt(this, 1)
        renderer.rbxPantsColor = CatPrefs.getRbxPants(this, 1)
        renderer.rbxHairStyle = CatPrefs.getRbxHair(this, 1)
        renderer.rbxFaceStyle = CatPrefs.getRbxFace(this, 1)
        engine.isHumanoid = CatPrefs.isRobloxSpecies(renderer.species)
        engine.allowRoamingY = false
        engine.yarnEnabled = false

        renderer2.eyeColor = CatPrefs.getEyeColor2(this)
        renderer2.bodyColor = CatPrefs.getCatColor2(this)
        renderer2.species = CatPrefs.getSpecies2(this)
        renderer2.accessory = CatPrefs.getAccessory2(this)
        renderer2.rbxSkinColor = CatPrefs.getRbxSkin(this, 2)
        renderer2.rbxShirtColor = CatPrefs.getRbxShirt(this, 2)
        renderer2.rbxPantsColor = CatPrefs.getRbxPants(this, 2)
        renderer2.rbxHairStyle = CatPrefs.getRbxHair(this, 2)
        renderer2.rbxFaceStyle = CatPrefs.getRbxFace(this, 2)
        engine2.isHumanoid = CatPrefs.isRobloxSpecies(renderer2.species)
        engine2.allowRoamingY = false
        engine2.yarnEnabled = false

        peekView = PeekView(this)
        setContentView(peekView)

        val dm = resources.displayMetrics
        engine.configureBounds(dm.widthPixels.toFloat(), dm.heightPixels.toFloat(), dm.density, CatPrefs.getScale(this) * 1.15f)
        engine.x = dm.widthPixels * (if (petCount >= 2) 0.34f else 0.5f)
        engine.y = dm.heightPixels.toFloat()

        engine2.configureBounds(dm.widthPixels.toFloat(), dm.heightPixels.toFloat(), dm.density, CatPrefs.getScale(this) * 1.08f)
        engine2.x = dm.widthPixels * 0.66f
        engine2.y = dm.heightPixels.toFloat()

        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (finished) return
        val dt = if (lastNs == 0L) 0.016f else ((frameTimeNanos - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNs = frameTimeNanos
        elapsed += dt

        // Dieu khien hanh dong dang yeu khi ngoi len
        when {
            elapsed < 1.2f -> {
                engine.lookX = -0.7f
                engine.targetYaw = -0.2f
            }
            elapsed < 2.6f -> {
                engine.lookX = 0.75f
                engine.targetYaw = 0.25f
                if (elapsed in 1.75f..1.80f) engine.tapCat()
            }
            elapsed < 3.9f -> {
                engine.lookX = sin(elapsed * 4f) * 0.45f
                engine.targetYaw = 0f
                if (elapsed in 3.05f..3.10f) engine.petCat()
            }
            else -> {
                engine.lookX = 0f
                engine.targetYaw = 0f
            }
        }

        engine.step(dt)
        if (petCount >= 2) {
            engine2.lookX = -engine.lookX
            engine2.targetYaw = -engine.targetYaw
            engine2.step(dt)
        }
        peekView.invalidate()

        if (elapsed >= totalDuration) {
            closePeek()
            return
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun closePeek() {
        if (finished) return
        finished = true
        PlatformStore.isPeekActivityActive = false
        PlatformStore.onPeekStateChanged?.invoke()
        Choreographer.getInstance().removeFrameCallback(this)
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        finished = true
        PlatformStore.isPeekActivityActive = false
        PlatformStore.onPeekStateChanged?.invoke()
        Choreographer.getInstance().removeFrameCallback(this)
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private inner class PeekView(context: Context) : View(context) {
        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.BLACK)

            // Tinh tien trinh ngoi len (0 = an duoi mep, 1 = ngoi len nhin quanh)
            val rise = when {
                elapsed < 0.85f -> easeOutCubic(elapsed / 0.85f)
                elapsed > totalDuration - 0.85f -> easeOutCubic(((totalDuration - elapsed) / 0.85f).coerceIn(0f, 1f))
                else -> 1f
            }

            val hideOffset = engine.unitScale * 76f
            val peekY = height.toFloat() + (1f - rise) * hideOffset - rise * (engine.unitScale * 18f)
            if (petCount >= 2) {
                renderer.drawCat(canvas, engine, width * 0.34f, peekY, showGroundShadow = false)
                renderer2.drawCat(canvas, engine2, width * 0.66f, peekY + engine.unitScale * 3f, showGroundShadow = false)
            } else {
                renderer.drawCat(canvas, engine, width * 0.5f, peekY, showGroundShadow = false)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                closePeek()
                return true
            }
            return super.onTouchEvent(event)
        }

        private fun easeOutCubic(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            val f = 1f - c
            return 1f - f * f * f
        }
    }
}
