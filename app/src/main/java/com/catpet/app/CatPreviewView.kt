package com.catpet.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import kotlin.math.abs

/**
 * Khung xem truoc tuong tac truc tiep ngay ben trong MainActivity.
 */
class CatPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    val engine = CatEngine()
    val renderer = CatCanvasRenderer()

    private var lastFrameNs = 0L
    private var velocityTracker: VelocityTracker? = null
    private var downTime = 0L
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    private val ticker = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtimeNanos()
            val dt = if (lastFrameNs == 0L) 0.016f else (now - lastFrameNs) / 1_000_000_000f
            lastFrameNs = now
            engine.step(dt)
            invalidate()
            if (isAttachedToWindow && visibility == VISIBLE) {
                postOnAnimation(this)
            }
        }
    }

    init {
        refreshSettings()
    }

    var editingPetIndex: Int = 1

    fun refreshSettings() {
        val density = resources.displayMetrics.density
        if (editingPetIndex == 2) {
            renderer.eyeColor = CatPrefs.getEyeColor2(context)
            renderer.bodyColor = CatPrefs.getCatColor2(context)
            renderer.accessory = CatPrefs.getAccessory2(context)
            renderer.species = CatPrefs.getSpecies2(context)
        } else {
            renderer.eyeColor = CatPrefs.getEyeColor(context)
            renderer.bodyColor = CatPrefs.getCatColor(context)
            renderer.accessory = CatPrefs.getAccessory(context)
            renderer.species = CatPrefs.getSpecies(context)
        }
        renderer.rbxSkinColor = CatPrefs.getRbxSkin(context, editingPetIndex)
        renderer.rbxShirtColor = CatPrefs.getRbxShirt(context, editingPetIndex)
        renderer.rbxPantsColor = CatPrefs.getRbxPants(context, editingPetIndex)
        renderer.rbxHairStyle = CatPrefs.getRbxHair(context, editingPetIndex)
        renderer.rbxFaceStyle = CatPrefs.getRbxFace(context, editingPetIndex)
        engine.isHumanoid = CatPrefs.isRobloxSpecies(renderer.species)
        engine.emotesEnabled = CatPrefs.isEmotesEnabled(context)
        engine.speedMultiplier = CatPrefs.getSpeed(context)
        engine.configureBounds(width.coerceAtLeast(300).toFloat(), height.coerceAtLeast(220).toFloat(), density, CatPrefs.getScale(context) * 1.15f)
        engine.forceCenterForPreview()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshSettings()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameNs = 0L
        postOnAnimation(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderer.drawCat(canvas, engine, showGroundShadow = true)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTime = SystemClock.uptimeMillis()
                downX = event.x
                downY = event.y
                isDragging = false
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val dist = abs(event.x - downX) + abs(event.y - downY)
                if (!isDragging && dist > 22f) {
                    isDragging = true
                    engine.startHold()
                }
                if (isDragging) {
                    velocityTracker?.computeCurrentVelocity(1000)
                    engine.x = event.x.coerceIn(engine.marginX, width - engine.marginX)
                    engine.y = event.y.coerceIn(engine.marginTop + 40f, height - 16f)
                    engine.updateHoldVelocity(velocityTracker?.xVelocity ?: 0f)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.computeCurrentVelocity(1000)
                if (isDragging) {
                    engine.releaseHold(velocityTracker?.xVelocity ?: 0f, velocityTracker?.yVelocity ?: 0f)
                } else {
                    val elapsed = SystemClock.uptimeMillis() - downTime
                    if (elapsed > 360L) engine.petCat() else engine.tapCat()
                }
                velocityTracker?.recycle()
                velocityTracker = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
