package com.catpet.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Dich vu Tro nang (AccessibilityService):
 * 1. Doc toa do khung cac thanh thong bao / nut bam / the card de meo leo len di dao.
 * 2. Hien thi meo bang TYPE_ACCESSIBILITY_OVERLAY NGAY TREN MAN HINH KHOA (giai phap cho Samsung One UI 4.1
 *    khong cho dat Live Wallpaper ben thu 3 rieng cho man hinh khoa).
 * KHONG doc hay gui du lieu ca nhan ra ngoai.
 */
class CatPlatformAccessibilityService : AccessibilityService(), Choreographer.FrameCallback {

    private val handler = Handler(Looper.getMainLooper())
    private var scanPending = false

    private var windowManager: WindowManager? = null
    private var keyguardManager: KeyguardManager? = null
    private var powerManager: PowerManager? = null
    private var lockView: LockCatView? = null
    private var touchCatcherView: View? = null
    private var touchCatcherLp: WindowManager.LayoutParams? = null
    private var touchCatcherView2: View? = null
    private var touchCatcherLp2: WindowManager.LayoutParams? = null
    private val lockEngine = CatEngine()
    private val lockRenderer = CatCanvasRenderer()
    private val lockEngine2 = CatEngine()
    private val lockRenderer2 = CatCanvasRenderer()
    private var lockPetCount = 1
    private var isScreenOn = true
    private var lastFrameNs = 0L
    private var lockOverlayShowing = false
    private var lastScanDoneMs = 0L
    private var lastLockDrawNs = 0L
    private var cachedLockFallback: List<PlatformLedge> = emptyList()
    private var lastKeywordEmoteMs = 0L
    private var lastAppPkg = ""

    private val scanRunnable = Runnable {
        scanPending = false
        scanScreenPlatforms()
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    updateLockOverlayVisibility()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    scheduleScan(220L)
                    updateLockOverlayVisibility()
                }
                Intent.ACTION_USER_PRESENT -> {
                    updateLockOverlayVisibility()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        PlatformStore.serviceConnected = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }

        scheduleScan(120L)
        PlatformStore.onPeekStateChanged = {
            handler.post { updateLockOverlayVisibility() }
        }
        PlatformStore.onDispatchMischiefGesture = { sx, sy, ex, ey, durMs ->
            handler.post { dispatchRealGesture(sx, sy, ex, ey, durMs) }
        }
        PlatformStore.onDispatchRealTap = { tx, ty ->
            handler.post { dispatchRealTap(tx, ty) }
        }
        PlatformStore.onGlobalAction = { actionId ->
            handler.post {
                try {
                    performGlobalAction(actionId)
                } catch (_: Exception) {
                }
            }
        }
        PlatformStore.onFindNodeByKeywords = { keywords ->
            findNodeByKeywords(keywords)
        }
        updateLockOverlayVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            if (event.packageName?.toString() != packageName && CatPrefs.isNotifReactEnabled(this)) {
                // Doi 320ms de banner/bong bong Messenger truot xong len man hinh roi moi quet dung toa do!
                handler.postDelayed({
                    scanScreenPlatforms()
                    PlatformStore.lastNotifArrivedMs = System.currentTimeMillis()
                }, 320L)
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val evPkg = event.packageName?.toString().orEmpty()
            if (evPkg.isNotEmpty() &&
                !evPkg.contains("systemui", true) &&
                !evPkg.contains("cocktailbar", true) &&
                !evPkg.contains("honeyboard", true) &&
                !evPkg.contains("inputmethod", true)
            ) {
                PlatformStore.activeAppPackage = evPkg
                if (evPkg != packageName) {
                    val safe = !GeminiPetBrain.isSensitivePackage(evPkg)
                    PlatformStore.activeAppSafeForAi = safe
                    if (CatPrefs.isScreenAwareEnabled(this) && evPkg != lastAppPkg) {
                        lastAppPkg = evPkg
                        PlatformStore.activeAppName = if (safe) evPkg.substringAfterLast('.') else ""
                        val mode = if (safe) classifyApp(evPkg) else AppContextMode.DEFAULT
                        PlatformStore.currentAppContext = mode
                        PlatformStore.contextEventMs = System.currentTimeMillis()
                    }
                }
            }
            scheduleScan(260L)
            updateLockOverlayVisibility()
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            scheduleScan(450L)
            updateLockOverlayVisibility()
        } else if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            if (!lockOverlayShowing && keyguardManager?.isKeyguardLocked == true) {
                updateLockOverlayVisibility()
            }
            // Tranh bao su kien Binder khi nguoi dung cuon/chuyen hieu ung -> luon debounce & gioi han tan suat
            scheduleScan(650L)
        }
    }

    override fun onInterrupt() {
        hideLockOverlay()
        PlatformStore.clear()
    }

    override fun onDestroy() {
        PlatformStore.onPeekStateChanged = null
        PlatformStore.onDispatchMischiefGesture = null
        PlatformStore.onDispatchRealTap = null
        PlatformStore.onGlobalAction = null
        PlatformStore.onFindNodeByKeywords = null
        PlatformStore.isDispatchingGesture = false
        handler.removeCallbacks(scanRunnable)
        hideLockOverlay()
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        PlatformStore.serviceConnected = false
        PlatformStore.clear()
        super.onDestroy()
    }

    private fun updateLockOverlayVisibility() {
        // Giu lop TYPE_ACCESSIBILITY_OVERLAY luon bat khi:
        // - May dang khoa (sang hoac toi/AOD), HOAC
        // - CatOverlayService dang chay (de meo LUON hien o TRUOC thanh thong bao & bong bong chat!)
        val locked = keyguardManager?.isKeyguardLocked == true
        val overlayOn = PlatformStore.overlayServiceActive
        val shouldShow = (locked || overlayOn) && !PlatformStore.isPeekActivityActive
        isScreenOn = powerManager?.isInteractive == true
        if (shouldShow && !lockOverlayShowing) {
            showLockOverlay()
        } else if (!shouldShow && lockOverlayShowing) {
            hideLockOverlay()
        }
    }

    private fun showLockOverlay() {
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        lockPetCount = CatPrefs.getPetCount(this)
        lockRenderer.eyeColor = CatPrefs.getEyeColor(this)
        lockRenderer.bodyColor = CatPrefs.getCatColor(this)
        lockRenderer.accessory = CatPrefs.getAccessory(this)
        lockRenderer.species = CatPrefs.getSpecies(this)
        lockRenderer.rbxSkinColor = CatPrefs.getRbxSkin(this, 1)
        lockRenderer.rbxShirtColor = CatPrefs.getRbxShirt(this, 1)
        lockRenderer.rbxPantsColor = CatPrefs.getRbxPants(this, 1)
        lockRenderer.rbxHairStyle = CatPrefs.getRbxHair(this, 1)
        lockRenderer.rbxFaceStyle = CatPrefs.getRbxFace(this, 1)
        lockEngine.isHumanoid = CatPrefs.isRobloxSpecies(lockRenderer.species)
        lockEngine.emotesEnabled = CatPrefs.isEmotesEnabled(this)
        lockEngine.speedMultiplier = CatPrefs.getSpeed(this)
        lockEngine.allowRoamingY = true
        lockEngine.yarnEnabled = false
        lockEngine.configureBounds(
            dm.widthPixels.toFloat(),
            dm.heightPixels.toFloat(),
            dm.density,
            CatPrefs.getScale(this)
        )
        lockEngine.x = dm.widthPixels * 0.35f
        lockEngine.y = dm.heightPixels * 0.48f

        lockRenderer2.eyeColor = CatPrefs.getEyeColor2(this)
        lockRenderer2.bodyColor = CatPrefs.getCatColor2(this)
        lockRenderer2.accessory = CatPrefs.getAccessory2(this)
        lockRenderer2.species = CatPrefs.getSpecies2(this)
        lockRenderer2.rbxSkinColor = CatPrefs.getRbxSkin(this, 2)
        lockRenderer2.rbxShirtColor = CatPrefs.getRbxShirt(this, 2)
        lockRenderer2.rbxPantsColor = CatPrefs.getRbxPants(this, 2)
        lockRenderer2.rbxHairStyle = CatPrefs.getRbxHair(this, 2)
        lockRenderer2.rbxFaceStyle = CatPrefs.getRbxFace(this, 2)
        lockEngine2.isHumanoid = CatPrefs.isRobloxSpecies(lockRenderer2.species)
        lockEngine2.emotesEnabled = CatPrefs.isEmotesEnabled(this)
        lockEngine2.speedMultiplier = CatPrefs.getSpeed(this) * 0.94f
        lockEngine2.allowRoamingY = true
        lockEngine2.yarnEnabled = false
        lockEngine2.configureBounds(
            dm.widthPixels.toFloat(),
            dm.heightPixels.toFloat(),
            dm.density,
            CatPrefs.getScale(this) * 0.94f
        )
        lockEngine2.x = dm.widthPixels * 0.68f
        lockEngine2.y = dm.heightPixels * 0.54f

        val view = LockCatView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            wm.addView(view, lp)
            lockView = view
            lockOverlayShowing = true
            lastFrameNs = 0L
            Choreographer.getInstance().postFrameCallback(this)
            ensureTouchCatcher()
        } catch (_: Exception) {
            lockView = null
            lockOverlayShowing = false
        }
    }

    private fun makeTouchCatcher(engineProvider: () -> CatEngine?): View {
        return object : View(this) {
            private var vt: VelocityTracker? = null
            private var downX = 0f
            private var downY = 0f
            private var startX = 0f
            private var startY = 0f
            private var downTime = 0L
            private var lastTapMs = 0L
            private var dragging = false

            override fun onTouchEvent(event: MotionEvent): Boolean {
                val eng = engineProvider() ?: return false
                if (!CatPrefs.isInteractive(this@CatPlatformAccessibilityService)) return false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startX = eng.x
                        startY = eng.y
                        downTime = SystemClock.uptimeMillis()
                        dragging = false
                        vt?.recycle()
                        vt = VelocityTracker.obtain().apply { addMovement(event) }
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        vt?.addMovement(event)
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        if (!dragging && kotlin.math.abs(dx) + kotlin.math.abs(dy) > 20f) {
                            dragging = true
                            eng.startHold()
                        }
                        if (dragging) {
                            vt?.computeCurrentVelocity(1000)
                            eng.x = (startX + dx).coerceIn(eng.marginX, eng.worldW - eng.marginX)
                            eng.y = (startY + dy).coerceIn(eng.marginTop, eng.worldH - eng.marginBottom)
                            eng.updateHoldVelocity(vt?.xVelocity ?: 0f)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        vt?.computeCurrentVelocity(1000)
                        if (dragging) {
                            eng.releaseHold(vt?.xVelocity ?: 0f, vt?.yVelocity ?: 0f)
                        } else {
                            val now = SystemClock.uptimeMillis()
                            if (now - downTime > 360L) eng.petCat()
                            else if (now - lastTapMs < 320L) eng.doubleTapDash()
                            else eng.tapCat()
                            lastTapMs = now
                        }
                        vt?.recycle()
                        vt = null
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }
    }

    private fun ensureTouchCatcher() {
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        val size = (86f * density).toInt().coerceIn(170, 300)
        if (touchCatcherView == null) {
            val lp = WindowManager.LayoutParams(
                size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = -900
                y = -900
            }
            val catcher = makeTouchCatcher { PlatformStore.sharedEngine }
            try {
                wm.addView(catcher, lp)
                touchCatcherView = catcher
                touchCatcherLp = lp
            } catch (_: Exception) {
            }
        }
        if (touchCatcherView2 == null) {
            val lp2 = WindowManager.LayoutParams(
                size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = -900
                y = -900
            }
            val catcher2 = makeTouchCatcher { PlatformStore.sharedEngine2 }
            try {
                wm.addView(catcher2, lp2)
                touchCatcherView2 = catcher2
                touchCatcherLp2 = lp2
            } catch (_: Exception) {
            }
        }
    }

    private fun removeTouchCatcher() {
        touchCatcherView?.let { v ->
            try {
                if (v.isAttachedToWindow) windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        touchCatcherView2?.let { v ->
            try {
                if (v.isAttachedToWindow) windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        touchCatcherView = null
        touchCatcherLp = null
        touchCatcherView2 = null
        touchCatcherLp2 = null
    }

    private fun hideLockOverlay() {
        lockOverlayShowing = false
        Choreographer.getInstance().removeFrameCallback(this)
        lockView?.let { v ->
            try {
                if (v.isAttachedToWindow) windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        lockView = null
        removeTouchCatcher()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!lockOverlayShowing) return
        val locked = keyguardManager?.isKeyguardLocked == true
        val overlayOn = PlatformStore.overlayServiceActive
        if ((!locked && !overlayOn) || PlatformStore.isPeekActivityActive) {
            hideLockOverlay()
            return
        }
        val interactive = powerManager?.isInteractive == true
        isScreenOn = interactive
        // Man hinh sang: chay full VSync 60fps muot tuyet doi! Man hinh toi/AOD: ~30fps deu (chia het 60Hz, khong giat)
        if (!interactive && lastLockDrawNs != 0L && (frameTimeNanos - lastLockDrawNs) < 31_000_000L) {
            Choreographer.getInstance().postFrameCallback(this)
            return
        }
        val dt = if (lastFrameNs == 0L) 0.028f else (frameTimeNanos - lastFrameNs) / 1_000_000_000f
        lastFrameNs = frameTimeNanos
        lastLockDrawNs = frameTimeNanos

        // Khi mo khoa va CatOverlayService dang chay -> ve dung sharedEngine (khong step trung!)
        // Khi khoa may -> dung lockEngine rieng cho man hinh khoa / AOD
        if (locked) {
            lockPetCount = CatPrefs.getPetCount(this)
            if (CatPrefs.isPlatformClimbEnabled(this)) {
                val detected = PlatformStore.ledges
                lockEngine.platforms = if (detected.isNotEmpty()) {
                    detected
                } else {
                    if (cachedLockFallback.isEmpty()) {
                        val w = lockEngine.worldW
                        val h = lockEngine.worldH
                        cachedLockFallback = listOf(
                            PlatformLedge(w * 0.05f, w * 0.95f, h * 0.34f, isNotification = true),
                            PlatformLedge(w * 0.05f, w * 0.95f, h * 0.43f, isNotification = true),
                            PlatformLedge(w * 0.14f, w * 0.86f, h * 0.83f, isNotification = false)
                        )
                    }
                    cachedLockFallback
                }
            } else {
                lockEngine.platforms = emptyList()
            }
            lockEngine.step(dt)
            if (lockPetCount >= 2) {
                lockRenderer2.bodyColor = CatPrefs.getCatColor2(this)
                lockRenderer2.eyeColor = CatPrefs.getEyeColor2(this)
                lockRenderer2.species = CatPrefs.getSpecies2(this)
                lockRenderer2.accessory = CatPrefs.getAccessory2(this)
                lockEngine2.platforms = lockEngine.platforms
                lockEngine2.step(dt)
            }
        }
        // Dong bo vi tri ca 2 o bat cham TYPE_ACCESSIBILITY_OVERLAY bam sat Be 1 va Be 2!
        // Khi dang phong cu chi that (dispatchGesture) -> tam ne o bat cham de cu chi di xuyen xuong app ben duoi!
        val catchActive = !locked && PlatformStore.overlayServiceActive && CatPrefs.isInteractive(this) && !PlatformStore.isDispatchingGesture
        syncTouchCatcher(touchCatcherView, touchCatcherLp, PlatformStore.sharedEngine, catchActive)
        syncTouchCatcher(touchCatcherView2, touchCatcherLp2, PlatformStore.sharedEngine2, catchActive)

        lockView?.invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun syncTouchCatcher(tView: View?, tLp: WindowManager.LayoutParams?, se: CatEngine?, active: Boolean) {
        if (tView == null || tLp == null) return
        val nx = if (active && se != null) (se.x - tLp.width * 0.5f).toInt() else -900
        val ny = if (active && se != null) (se.y - se.altitude - tLp.height * 0.85f).toInt() else -900
        if (kotlin.math.abs(nx - tLp.x) >= 4 || kotlin.math.abs(ny - tLp.y) >= 4) {
            tLp.x = nx
            tLp.y = ny
            try {
                if (tView.isAttachedToWindow) windowManager?.updateViewLayout(tView, tLp)
            } catch (_: Exception) {
            }
        }
    }

    private inner class LockCatView(context: Context) : View(context) {
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val locked = keyguardManager?.isKeyguardLocked == true
            if (!locked && PlatformStore.overlayServiceActive) {
                val se = PlatformStore.sharedEngine
                val sr = PlatformStore.sharedRenderer
                val se2 = PlatformStore.sharedEngine2
                val sr2 = PlatformStore.sharedRenderer2
                if (se != null && sr != null) {
                    if (se2 != null && sr2 != null) {
                        // Sap xep theo truc Y de be o thap hon hien phia truoc tu nhien
                        if (se.y <= se2.y) {
                            sr.drawCat(canvas, se, se.x, se.y, showGroundShadow = true)
                            sr2.drawCat(canvas, se2, se2.x, se2.y, showGroundShadow = true)
                        } else {
                            sr2.drawCat(canvas, se2, se2.x, se2.y, showGroundShadow = true)
                            sr.drawCat(canvas, se, se.x, se.y, showGroundShadow = true)
                        }
                    } else {
                        sr.drawCat(canvas, se, se.x, se.y, showGroundShadow = true)
                    }
                    return
                }
            }
            if (lockPetCount >= 2) {
                if (lockEngine.y <= lockEngine2.y) {
                    lockRenderer.drawCat(canvas, lockEngine, lockEngine.x, lockEngine.y, showGroundShadow = true)
                    lockRenderer2.drawCat(canvas, lockEngine2, lockEngine2.x, lockEngine2.y, showGroundShadow = true)
                } else {
                    lockRenderer2.drawCat(canvas, lockEngine2, lockEngine2.x, lockEngine2.y, showGroundShadow = true)
                    lockRenderer.drawCat(canvas, lockEngine, lockEngine.x, lockEngine.y, showGroundShadow = true)
                }
            } else {
                lockRenderer.drawCat(canvas, lockEngine, lockEngine.x, lockEngine.y, showGroundShadow = true)
            }
        }
    }

    private fun scheduleScan(delayMs: Long) {
        if (!isScreenOn || scanPending) return
        val elapsed = System.currentTimeMillis() - lastScanDoneMs
        val wait = if (elapsed < 1000L) (1000L - elapsed).coerceAtLeast(delayMs) else delayMs
        scanPending = true
        handler.postDelayed(scanRunnable, wait)
    }

    private fun scanScreenPlatforms() {
        lastScanDoneMs = System.currentTimeMillis()
        if (!isScreenOn) return
        val climbOn = CatPrefs.isPlatformClimbEnabled(this)
        val mischiefOn = CatPrefs.isRealMischiefEnabled(this)
        if (!climbOn && !mischiefOn) {
            PlatformStore.clear()
            return
        }

        val dm = resources.displayMetrics
        val sw = dm.widthPixels.toFloat()
        val sh = dm.heightPixels.toFloat()
        val minW = (48f * dm.density).coerceAtLeast(110f)
        val minTop = sh * 0.08f
        val maxTop = sh * 0.90f
        val minH = (26f * dm.density).coerceAtLeast(42f)
        val maxH = sh * 0.34f

        val found = ArrayList<PlatformLedge>(16)
        val mischiefFound = ArrayList<MischiefTarget>(8)
        val textFound = ArrayList<ScreenTextItem>(8)
        val toggleFound = ArrayList<ToggleTarget>(10)
        val rect = Rect()

        var imeTop = Float.MAX_VALUE
        var bubbleFound: PlatformLedge? = null
        val roots = ArrayList<AccessibilityNodeInfo>()
        try {
            windows?.forEach { win ->
                val wType = win.type
                if (wType == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    val b = Rect()
                    win.getBoundsInScreen(b)
                    if (b.height() > 120 && b.top > sh * 0.25f) {
                        imeTop = b.top.toFloat()
                    }
                } else {
                    val r = win.root
                    if (r != null) {
                        val pkg = r.packageName?.toString().orEmpty()
                        if (pkg != packageName) {
                            // Nhan dien bong bong chat (Messenger / Zalo / chat bubble noi)
                            val wb = Rect()
                            win.getBoundsInScreen(wb)
                            val ww = wb.width().toFloat()
                            val wh = wb.height().toFloat()
                            val isFloatingBubble = (wType == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION ||
                                pkg.contains("orca", true) || pkg.contains("messenger", true) || pkg.contains("zalo", true)) &&
                                ww in (38f * dm.density)..(115f * dm.density) &&
                                wh in (38f * dm.density)..(115f * dm.density) &&
                                wb.top in 0..(sh * 0.85f).toInt()
                            if (isFloatingBubble) {
                                bubbleFound = PlatformLedge(wb.left.toFloat(), wb.right.toFloat(), wb.top.toFloat(), isNotification = true)
                                val bx = wb.exactCenterX()
                                val by = wb.exactCenterY()
                                val pushDy = if (by < sh * 0.5f) 180f else -180f
                                mischiefFound.add(
                                    MischiefTarget(
                                        startX = bx,
                                        startY = by,
                                        endX = bx,
                                        endY = (by + pushDy).coerceIn(sh * 0.14f, sh * 0.78f),
                                        kind = "bubble"
                                    )
                                )
                            }
                            roots.add(r)
                        }
                    }
                }
            }
            if (roots.isEmpty()) {
                rootInActiveWindow?.let { roots.add(it) }
            }
        } catch (_: Exception) {
        }
        PlatformStore.keyboardTopPx = imeTop
        PlatformStore.latestChatBubble = bubbleFound

        var bestBanner: PlatformLedge? = null
        var activePkg = try {
            rootInActiveWindow?.packageName?.toString().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (activePkg == packageName || activePkg.contains("systemui", true) || activePkg.contains("cocktailbar", true)) {
            activePkg = ""
        }
        var keywordHit = ""
        val screenAwareOn = CatPrefs.isScreenAwareEnabled(this)
        val canKeyword = screenAwareOn && (System.currentTimeMillis() - lastKeywordEmoteMs > 25_000L)
        for (root in roots) {
            val pkg = root.packageName?.toString().orEmpty()
            if (pkg == packageName) continue
            val isSystemUi = pkg.contains("systemui", ignoreCase = true)
            val isSidePanel = pkg.contains("cocktailbar", ignoreCase = true)
            if (!isSystemUi && !isSidePanel && activePkg.isEmpty() && pkg.isNotEmpty()) {
                activePkg = pkg
            }
            collectLedges(root, rect, sw, minW, minTop, maxTop, minH, maxH, isSystemUi, depth = 0, out = found)
            if (!isSystemUi && !isSidePanel && CatPrefs.isRealMischiefEnabled(this)) {
                collectMischiefTargets(root, rect, sw, sh, depth = 0, out = mischiefFound)
            }
            if (canKeyword && keywordHit.isEmpty() && !isSystemUi && !isSidePanel) {
                keywordHit = detectFunKeyword(root, depth = 0)
            }
        }
        if (activePkg.isNotEmpty()) {
            PlatformStore.activeAppPackage = activePkg
        }
        if (screenAwareOn && activePkg.isNotEmpty() && activePkg != lastAppPkg) {
            lastAppPkg = activePkg
            val safe = !GeminiPetBrain.isSensitivePackage(activePkg)
            PlatformStore.activeAppSafeForAi = safe
            PlatformStore.activeAppName = if (safe) activePkg.substringAfterLast('.') else ""
            val mode = if (safe) classifyApp(activePkg) else AppContextMode.DEFAULT
            if (mode != PlatformStore.currentAppContext) {
                PlatformStore.currentAppContext = mode
                PlatformStore.contextEventMs = System.currentTimeMillis()
            }
        } else if (!screenAwareOn) {
            PlatformStore.currentAppContext = AppContextMode.DEFAULT
        }
        if (screenAwareOn && PlatformStore.activeAppSafeForAi) {
            val activeRoot = try { rootInActiveWindow } catch (_: Exception) { null }
            PlatformStore.activeScreenSnippet = extractShortSnippet(activeRoot)
            // Quet cac doan van ban hien thi kem toa do de nhan vat Roblox doc & phan ung nhu nguoi that!
            if (activeRoot != null && activePkg != packageName) {
                collectScreenTexts(activeRoot, rect, sw, sh, depth = 0, out = textFound)
            }
            PlatformStore.screenTexts = textFound
            if (textFound.isNotEmpty()) PlatformStore.screenTextUpdatedMs = System.currentTimeMillis()
        } else {
            PlatformStore.activeScreenSnippet = ""
            PlatformStore.screenTexts = emptyList()
        }
        if (keywordHit.isNotEmpty()) {
            lastKeywordEmoteMs = System.currentTimeMillis()
            PlatformStore.contextEmote = keywordHit
            PlatformStore.contextEmoteMs = lastKeywordEmoteMs
        }
        // Uu tien banner thong bao noi o nua tren man hinh (left..right rong, top thap)
        bestBanner = found
            .filter { it.isNotification && it.width >= sw * 0.45f && it.top <= sh * 0.32f }
            .minByOrNull { it.top }
        // Quet cac nut bat/tat (Switch, CheckBox, ToggleButton) tren man hinh hien tai de cu chi camera co the bat/tat!
        if (PlatformStore.activeAppSafeForAi) {
            val activeRoot = try { rootInActiveWindow } catch (_: Exception) { null }
            if (activeRoot != null) {
                collectToggleTargets(activeRoot, rect, sw, sh, depth = 0, out = toggleFound)
            }
        }
        PlatformStore.toggleTargets = toggleFound
        PlatformStore.latestNotifTarget = bestBanner
        PlatformStore.mischiefTargets = mischiefFound

        if (climbOn) PlatformStore.update(found) else PlatformStore.clear()
    }

    private fun dispatchRealGesture(sx: Float, sy: Float, ex: Float, ey: Float, durationMs: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (!isScreenOn || keyguardManager?.isKeyguardLocked == true) {
            android.util.Log.d("PetMischief", "Skip gesture: screenOff or locked")
            return
        }
        if (!CatPrefs.isRealMischiefEnabled(this) && !CatPrefs.isCameraGestureEnabled(this)) return
        if (!PlatformStore.activeAppSafeForAi) {
            android.util.Log.d("PetMischief", "Skip gesture: sensitive app ${PlatformStore.activeAppPackage}")
            return
        }

        val dm = resources.displayMetrics
        val x1 = sx.coerceIn(32f, dm.widthPixels - 32f)
        val y1 = sy.coerceIn(dm.heightPixels * 0.14f, dm.heightPixels * 0.84f)
        val x2 = ex.coerceIn(32f, dm.widthPixels - 32f)
        val y2 = ey.coerceIn(dm.heightPixels * 0.14f, dm.heightPixels * 0.84f)
        val dur = durationMs.coerceIn(190L, 420L)

        // Buoc 1: Day 2 o bat cham ra ngoai man hinh & doi 85ms cho InputDispatcher cap nhat truoc khi dispatchGesture!
        PlatformStore.isDispatchingGesture = true
        syncTouchCatcher(touchCatcherView, touchCatcherLp, null, false)
        syncTouchCatcher(touchCatcherView2, touchCatcherLp2, null, false)

        val releaseRunnable = Runnable { PlatformStore.isDispatchingGesture = false }
        handler.postDelayed(releaseRunnable, dur + 380L)

        handler.postDelayed({
            val path = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, dur)
            val desc = GestureDescription.Builder().addStroke(stroke).build()
            android.util.Log.d("PetMischief", "dispatchGesture (${x1.toInt()},${y1.toInt()}) -> (${x2.toInt()},${y2.toInt()}) dur=${dur}ms pkg=${PlatformStore.activeAppPackage}")
            try {
                val ok = dispatchGesture(desc, object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        android.util.Log.d("PetMischief", "dispatchGesture COMPLETED")
                        handler.removeCallbacks(releaseRunnable)
                        PlatformStore.isDispatchingGesture = false
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        android.util.Log.d("PetMischief", "dispatchGesture CANCELLED")
                        handler.removeCallbacks(releaseRunnable)
                        PlatformStore.isDispatchingGesture = false
                    }
                }, null)
                if (!ok) {
                    android.util.Log.w("PetMischief", "dispatchGesture returned FALSE")
                    handler.removeCallbacks(releaseRunnable)
                    PlatformStore.isDispatchingGesture = false
                }
            } catch (e: Exception) {
                android.util.Log.e("PetMischief", "dispatchGesture exception", e)
                handler.removeCallbacks(releaseRunnable)
                PlatformStore.isDispatchingGesture = false
            }
        }, 85L)
    }

    private fun dispatchRealTap(tx: Float, ty: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (!isScreenOn || keyguardManager?.isKeyguardLocked == true) return
        if (!PlatformStore.activeAppSafeForAi) return

        val dm = resources.displayMetrics
        val x = tx.coerceIn(24f, dm.widthPixels - 24f)
        val y = ty.coerceIn(dm.heightPixels * 0.08f, dm.heightPixels * 0.90f)

        PlatformStore.isDispatchingGesture = true
        syncTouchCatcher(touchCatcherView, touchCatcherLp, null, false)
        syncTouchCatcher(touchCatcherView2, touchCatcherLp2, null, false)

        val releaseRunnable = Runnable { PlatformStore.isDispatchingGesture = false }
        handler.postDelayed(releaseRunnable, 350L)

        handler.postDelayed({
            val path = Path().apply { moveTo(x, y); lineTo(x + 1f, y + 1f) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
            val desc = GestureDescription.Builder().addStroke(stroke).build()
            android.util.Log.d("PetMischief", "dispatchRealTap (${x.toInt()},${y.toInt()}) pkg=${PlatformStore.activeAppPackage}")
            try {
                val ok = dispatchGesture(desc, object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        handler.removeCallbacks(releaseRunnable)
                        PlatformStore.isDispatchingGesture = false
                    }
                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        handler.removeCallbacks(releaseRunnable)
                        PlatformStore.isDispatchingGesture = false
                    }
                }, null)
                if (!ok) {
                    handler.removeCallbacks(releaseRunnable)
                    PlatformStore.isDispatchingGesture = false
                }
            } catch (_: Exception) {
                handler.removeCallbacks(releaseRunnable)
                PlatformStore.isDispatchingGesture = false
            }
        }, 80L)
    }

    private fun findNodeByKeywords(keywords: List<String>): ToggleTarget? {
        val root = try { rootInActiveWindow } catch (_: Exception) { null } ?: return null
        val dm = resources.displayMetrics
        val sw = dm.widthPixels.toFloat()
        val sh = dm.heightPixels.toFloat()
        val rect = Rect()
        val lowerKeys = keywords.map { it.lowercase() }
        return searchNodeRecursive(root, lowerKeys, rect, sw, sh, depth = 0)
    }

    private fun searchNodeRecursive(
        node: AccessibilityNodeInfo?,
        lowerKeys: List<String>,
        rect: Rect,
        sw: Float,
        sh: Float,
        depth: Int
    ): ToggleTarget? {
        if (node == null || depth > 8) return null
        if (!node.isVisibleToUser) return null

        val txt = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val combined = "$txt $desc".lowercase()
        if (combined.isNotBlank() && lowerKeys.any { combined.contains(it) }) {
            node.getBoundsInScreen(rect)
            if (rect.width() >= 28 && rect.height() >= 28 && rect.top > sh * 0.05f && rect.bottom < sh * 0.94f) {
                val label = txt.ifEmpty { desc }.take(24)
                return ToggleTarget(
                    rect.exactCenterX().coerceIn(36f, sw - 36f),
                    rect.exactCenterY().coerceIn(sh * 0.08f, sh * 0.90f),
                    label
                )
            }
        }

        val limit = node.childCount.coerceAtMost(24)
        for (i in 0 until limit) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            val hit = searchNodeRecursive(child, lowerKeys, rect, sw, sh, depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun collectToggleTargets(
        node: AccessibilityNodeInfo?,
        rect: Rect,
        sw: Float,
        sh: Float,
        depth: Int,
        out: MutableList<ToggleTarget>
    ) {
        if (node == null || depth > 6 || out.size >= 10) return
        if (!node.isVisibleToUser || node.isPassword) return

        val cls = node.className?.toString().orEmpty()
        val isToggle = node.isCheckable ||
            cls.contains("Switch", true) ||
            cls.contains("CheckBox", true) ||
            cls.contains("ToggleButton", true) ||
            cls.contains("CompoundButton", true)

        if (isToggle && node.isClickable) {
            node.getBoundsInScreen(rect)
            if (rect.width() >= 24 && rect.height() >= 24 && rect.top > sh * 0.08f && rect.bottom < sh * 0.88f) {
                val lbl = node.text?.toString()?.take(24).orEmpty()
                out.add(ToggleTarget(rect.exactCenterX().coerceIn(30f, sw - 30f), rect.exactCenterY().coerceIn(sh * 0.10f, sh * 0.86f), lbl))
            }
        }
        val limit = node.childCount.coerceAtMost(12)
        for (i in 0 until limit) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            if (child != null) collectToggleTargets(child, rect, sw, sh, depth + 1, out)
        }
    }

    private fun collectMischiefTargets(
        node: AccessibilityNodeInfo?,
        rect: Rect,
        sw: Float,
        sh: Float,
        depth: Int,
        out: MutableList<MischiefTarget>
    ) {
        if (node == null || depth > 5 || out.size >= 8) return
        if (!node.isVisibleToUser) return

        node.getBoundsInScreen(rect)
        val w = rect.width().toFloat()
        val h = rect.height().toFloat()
        val cls = node.className?.toString().orEmpty()

        // 1. Thanh truot (SeekBar / Slider) -> be chay toi keo nhe qua lai!
        if ((cls.contains("SeekBar", true) || cls.contains("Slider", true)) &&
            w >= sw * 0.25f && rect.top > sh * 0.14f && rect.bottom < sh * 0.86f
        ) {
            val cy = rect.exactCenterY()
            val sx = rect.exactCenterX()
            val delta = (w * 0.24f).coerceIn(70f, 160f)
            val ex = if (sx + delta < rect.right - 20f) sx + delta else (sx - delta).coerceAtLeast(rect.left + 20f)
            out.add(MischiefTarget(sx, cy, ex, cy, "slider"))
        }
        // 2. Vung cuon (RecyclerView, ScrollView, ListView, WebView, ViewPager...) -> be chay toi vuot/day nhe!
        else if (node.isScrollable && w >= sw * 0.45f && h >= sh * 0.24f) {
            val cx = rect.exactCenterX().coerceIn(sw * 0.28f, sw * 0.72f)
            val cy = rect.exactCenterY().coerceIn(sh * 0.28f, sh * 0.68f)
            val isHorizontal = cls.contains("ViewPager", true) || cls.contains("Horizontal", true)
            if (isHorizontal) {
                val dx = (sw * 0.28f).coerceIn(180f, 320f)
                out.add(MischiefTarget(cx + dx * 0.4f, cy, cx - dx * 0.6f, cy, "scroll"))
            } else {
                val dy = (sh * 0.15f).coerceIn(200f, 340f)
                out.add(MischiefTarget(cx, cy + dy * 0.45f, cx, cy - dy * 0.55f, "scroll"))
            }
        }

        val limit = node.childCount.coerceAtMost(10)
        for (i in 0 until limit) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            if (child != null) {
                collectMischiefTargets(child, rect, sw, sh, depth + 1, out)
            }
        }
    }

    private fun collectLedges(
        node: AccessibilityNodeInfo?,
        rect: Rect,
        sw: Float,
        minW: Float,
        minTop: Float,
        maxTop: Float,
        minH: Float,
        maxH: Float,
        isSystemUi: Boolean,
        depth: Int,
        out: MutableList<PlatformLedge>
    ) {
        if (node == null || depth > 6 || out.size >= 24) return
        if (!node.isVisibleToUser) return

        node.getBoundsInScreen(rect)
        val w = rect.width().toFloat()
        val h = rect.height().toFloat()
        val top = rect.top.toFloat()

        val cls = node.className?.toString().orEmpty()
        val looksLikeCardOrButton =
            node.isClickable ||
                cls.contains("Button", ignoreCase = true) ||
                cls.contains("Card", ignoreCase = true) ||
                cls.contains("EditText", ignoreCase = true) ||
                (isSystemUi && (cls.contains("FrameLayout", ignoreCase = true) || cls.contains("ViewGroup", ignoreCase = true)))

        if (looksLikeCardOrButton &&
            w >= minW &&
            w <= sw * 0.99f &&
            h >= minH &&
            h <= maxH &&
            top >= minTop &&
            top <= maxTop
        ) {
            val left = rect.left.toFloat().coerceAtLeast(10f)
            val right = rect.right.toFloat().coerceAtMost(sw - 10f)
            if (right - left >= minW) {
                out.add(PlatformLedge(left = left, right = right, top = top, isNotification = isSystemUi))
            }
        }

        val count = node.childCount
        for (i in 0 until count) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            }
            if (child != null) {
                collectLedges(child, rect, sw, minW, minTop, maxTop, minH, maxH, isSystemUi, depth + 1, out)
            }
        }
    }

    private fun classifyApp(pkg: String): AppContextMode {
        val p = pkg.lowercase()
        return when {
            p.contains("camera") || p.contains("gallery") || p.contains("photos") || p.contains("media3d") -> AppContextMode.CAMERA_GALLERY
            p.contains("orca") || p.contains("messenger") || p.contains("zalo") || p.contains("telegram") || p.contains("whatsapp") || p.contains("mms") || p.contains("messaging") -> AppContextMode.MESSAGING
            p.contains("notes") || p.contains("memo") || p.contains("docs") || p.contains("kindle") || p.contains("reader") || p.contains("pdf") || p.contains("notion") -> AppContextMode.READING_NOTES
            p.contains("clock") || p.contains("alarm") || p.contains("calendar") || p.contains("reminder") || p.contains("tasks") -> AppContextMode.CLOCK_CALENDAR
            p.contains("youtube") || p.contains("tiktok") || p.contains("netflix") || p.contains("spotify") || p.contains("mochy") || p.contains("nct") || p.contains("zingmp3") -> AppContextMode.MEDIA_VIDEO
            p.contains("game") || p.contains("roblox") || p.contains("minecraft") || p.contains("freefire") || p.contains("pubg") || p.contains("garena") || p.contains("unity") -> AppContextMode.GAME
            else -> AppContextMode.DEFAULT
        }
    }

    private fun detectFunKeyword(node: AccessibilityNodeInfo?, depth: Int): String {
        if (node == null || depth > 4) return ""
        val txt = node.text?.toString()?.lowercase().orEmpty()
        if (txt.length in 2..60) {
            when {
                txt.contains("cá") || txt.contains("ăn") || txt.contains("cơm") || txt.contains("sữa") || txt.contains("snack") || txt.contains("thịt") -> return "🐟"
                txt.contains("mèo") || txt.contains("thú cưng") || txt.contains("cute") || txt.contains("đáng yêu") || txt.contains("pet") -> return "❤"
                txt.contains("ngủ") || txt.contains("khuya") || txt.contains("buồn ngủ") -> return "z"
                txt.contains("bài tập") || txt.contains("thi ") || txt.contains("học ") -> return "📚"
            }
        }
        val limit = node.childCount.coerceAtMost(8)
        for (i in 0 until limit) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            }
            if (child != null) {
                val hit = detectFunKeyword(child, depth + 1)
                if (hit.isNotEmpty()) return hit
            }
        }
        return ""
    }

    private fun collectScreenTexts(
        node: AccessibilityNodeInfo?,
        rect: Rect,
        sw: Float,
        sh: Float,
        depth: Int,
        out: MutableList<ScreenTextItem>
    ) {
        if (node == null || depth > 5 || out.size >= 8) return
        if (!node.isVisibleToUser || node.isPassword) return

        val txt = node.text?.toString()?.trim().orEmpty()
        if (txt.length in 5..75 && !txt.any { it.isDigit() && txt.count(Char::isDigit) >= 8 }) {
            node.getBoundsInScreen(rect)
            if (rect.width() > 40 && rect.height() > 16 && rect.top > sh * 0.08f && rect.bottom < sh * 0.88f) {
                if (out.none { it.text == txt }) {
                    out.add(ScreenTextItem(txt, rect.exactCenterX().coerceIn(40f, sw - 40f), rect.exactCenterY().coerceIn(sh * 0.12f, sh * 0.82f)))
                }
            }
        }
        val limit = node.childCount.coerceAtMost(8)
        for (i in 0 until limit) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            if (child != null) collectScreenTexts(child, rect, sw, sh, depth + 1, out)
        }
    }

    private fun extractShortSnippet(node: AccessibilityNodeInfo?, depth: Int = 0): String {
        if (node == null || depth > 3) return ""
        val txt = node.text?.toString()?.trim().orEmpty()
        if (txt.length in 4..48 && !txt.any { it.isDigit() && txt.length >= 8 }) {
            return txt
        }
        val limit = node.childCount.coerceAtMost(6)
        for (i in 0 until limit) {
            val child = try { node.getChild(i) } catch (_: Exception) { null }
            val hit = extractShortSnippet(child, depth + 1)
            if (hit.isNotEmpty()) return hit
        }
        return ""
    }

    companion object {
        fun isEnabledInSettings(context: Context): Boolean {
            val expected = ComponentName(context, CatPlatformAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
