package com.catpet.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Foreground Service hien thi chu meo di tu do tren man hinh khi dien thoai dang mo khoa.
 * Ho tro 2 che do:
 * - Xuyen cham (fullscreen): khong chan bat ky thao tac nao tren app khac / game.
 * - Tuong tac (compact window bam theo meo): cham de vo, giu de vuot ve, keo & tha roi trong luc!
 */
class CatOverlayService : Service(), SensorEventListener, Choreographer.FrameCallback {

    companion object {
        const val ACTION_STOP = "com.catpet.app.ACTION_STOP_OVERLAY"
        private const val CHANNEL_ID = "cat_overlay_channel"
        private const val NOTIF_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: SharedPreferences
    private var sensorManager: SensorManager? = null

    private val engine = CatEngine()
    private val renderer = CatCanvasRenderer()
    private val engine2 = CatEngine()
    private val renderer2 = CatCanvasRenderer()
    private var petCount = 1
    private var musicMonitor: MusicMonitor? = null
    private var cameraGesture: CameraGestureController? = null
    private var isCharging = false
    private var batteryPct = 100
    private var lastReminderMs = SystemClock.uptimeMillis()
    private var lastSeenNotifMs = 0L
    private var lastSeenContextMs = 0L
    private var lastSeenContextEmoteMs = 0L
    private var lastMusicCheckMs = 0L
    private var lastCareTickMs = 0L
    private var nextSocialMs = 0L
    private var socialInitiator = 0 // 0 = none, 1 = pet1 -> pet2, 2 = pet2 -> pet1
    private var socialStartedMs = 0L
    private var lastAiCommentMs = 0L
    private var nextMischiefMs = 0L
    private var nextRobloxReadMs = 0L
    private var nextAutoExploreMs = 0L
    private var isOpeningAppSequence = false

    private var overlayView: OverlayCatView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isInteractiveMode = true
    private var isScreenOn = true
    private var lastFrameNs = 0L
    private var lastTapMs = 0L
    private var lastShakeMs = 0L
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val peekRng = kotlin.random.Random(System.currentTimeMillis())

    private val peekRunnable = Runnable {
        if (!isScreenOn && CatPrefs.isLockPeekEnabled(this)) {
            try {
                val intent = Intent(this, CatPeekActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                }
                startActivity(intent)
            } catch (_: Exception) {
            }
            scheduleNextPeek()
        }
    }

    private fun scheduleNextPeek() {
        mainHandler.removeCallbacks(peekRunnable)
        if (!CatPrefs.isLockPeekEnabled(this)) return
        val delayMs = if (CatPrefs.isLockPeekFast(this)) {
            peekRng.nextLong(22_000L, 55_000L)
        } else {
            peekRng.nextLong(65_000L, 180_000L)
        }
        mainHandler.postDelayed(peekRunnable, delayMs)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    if (level >= 0) batteryPct = level * 100 / scale
                    val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
                    isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == android.os.BatteryManager.BATTERY_STATUS_FULL
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    cameraGesture?.stop()
                    Choreographer.getInstance().removeFrameCallback(this@CatOverlayService)
                    scheduleNextPeek()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    mainHandler.removeCallbacks(peekRunnable)
                    syncCameraGesture()
                    lastFrameNs = 0L
                    Choreographer.getInstance().postFrameCallback(this@CatOverlayService)
                }
            }
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            CatPrefs.KEY_EYE_COLOR -> renderer.eyeColor = CatPrefs.getEyeColor(this)
            CatPrefs.KEY_CAT_COLOR -> renderer.bodyColor = CatPrefs.getCatColor(this)
            CatPrefs.KEY_ACCESSORY -> renderer.accessory = CatPrefs.getAccessory(this)
            CatPrefs.KEY_SPECIES -> {
                renderer.species = CatPrefs.getSpecies(this)
                engine.isHumanoid = CatPrefs.isRobloxSpecies(renderer.species)
            }
            CatPrefs.KEY_RBX_SKIN, CatPrefs.KEY_RBX_SHIRT, CatPrefs.KEY_RBX_PANTS, CatPrefs.KEY_RBX_HAIR, CatPrefs.KEY_RBX_FACE -> applyPet1RobloxAppearance()
            CatPrefs.KEY_EMOTES -> {
                val em = CatPrefs.isEmotesEnabled(this)
                engine.emotesEnabled = em
                engine2.emotesEnabled = em
            }
            CatPrefs.KEY_SPEED -> {
                val sp = CatPrefs.getSpeed(this)
                engine.speedMultiplier = sp
                engine2.speedMultiplier = sp
            }
            CatPrefs.KEY_PET_COUNT -> syncPetCount()
            CatPrefs.KEY_CAMERA_GESTURE -> syncCameraGesture()
            CatPrefs.KEY_EYE_COLOR_2, CatPrefs.KEY_CAT_COLOR_2, CatPrefs.KEY_SPECIES_2, CatPrefs.KEY_ACCESSORY_2,
            CatPrefs.KEY_RBX_SKIN_2, CatPrefs.KEY_RBX_SHIRT_2, CatPrefs.KEY_RBX_PANTS_2, CatPrefs.KEY_RBX_HAIR_2, CatPrefs.KEY_RBX_FACE_2 -> applyPartnerAppearance()
            CatPrefs.KEY_SIZE, CatPrefs.KEY_INTERACTIVE -> rebuildOverlayWindow()
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = CatPrefs.prefs(this)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)

        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { accel ->
            sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }

        createNotificationChannel()
        startForegroundSafe()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        CatPrefs.setOverlayRunning(this, true)
        renderer.eyeColor = CatPrefs.getEyeColor(this)
        renderer.bodyColor = CatPrefs.getCatColor(this)
        renderer.accessory = CatPrefs.getAccessory(this)
        renderer.species = CatPrefs.getSpecies(this)
        engine.isHumanoid = CatPrefs.isRobloxSpecies(renderer.species)
        applyPet1RobloxAppearance()
        engine.emotesEnabled = CatPrefs.isEmotesEnabled(this)
        engine.speedMultiplier = CatPrefs.getSpeed(this)
        engine.yarnEnabled = false
        engine.onPushGestureTrigger = { sx, sy, ex, ey, durMs ->
            PlatformStore.onDispatchMischiefGesture?.invoke(sx, sy, ex, ey, durMs)
        }
        engine2.onPushGestureTrigger = { sx, sy, ex, ey, durMs ->
            PlatformStore.onDispatchMischiefGesture?.invoke(sx, sy, ex, ey, durMs)
        }
        engine.onTapTargetTrigger = { tx, ty ->
            PlatformStore.onDispatchRealTap?.invoke(tx, ty)
        }
        engine2.onTapTargetTrigger = { tx, ty ->
            PlatformStore.onDispatchRealTap?.invoke(tx, ty)
        }
        PlatformStore.sharedEngine = engine
        PlatformStore.sharedRenderer = renderer
        syncPetCount()
        PlatformStore.overlayServiceActive = true
        PlatformStore.onPeekStateChanged?.invoke()
        musicMonitor = MusicMonitor(this).also { it.start() }
        syncCameraGesture()
        rebuildOverlayWindow()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(channel)
    }

    private fun startForegroundSafe() {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, CatOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cat)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, getString(R.string.notif_action_stop), stopIntent).build())
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasCam = checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val fgsType = if (hasCam) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(NOTIF_ID, notification, fgsType)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun getScreenMetrics(): Pair<Int, Int> {
        val dm = resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    private fun compactBoxWidthPx(): Int {
        // Du rong de khong bao gio bi cat cut duoi hay chan duoi ngang
        return (148f * engine.unitScale).toInt().coerceIn(280, 680)
    }

    private fun compactBoxHeightPx(): Int {
        // Du cao cho tai va cu nhay nhe
        return (126f * engine.unitScale).toInt().coerceIn(240, 560)
    }

    private var wasImeOpen = false

    private fun rebuildOverlayWindow() {
        removeOverlayWindow()
        if (!Settings.canDrawOverlays(this)) return

        val (sw, sh) = getScreenMetrics()
        val density = resources.displayMetrics.density
        isInteractiveMode = CatPrefs.isInteractive(this)
        engine.allowRoamingY = true
        engine.configureBounds(sw.toFloat(), sh.toFloat(), density, CatPrefs.getScale(this))
        engine2.allowRoamingY = true
        engine2.configureBounds(sw.toFloat(), sh.toFloat(), density, CatPrefs.getScale(this) * 0.94f)
        if (kotlin.math.abs(engine2.x - engine.x) < 120f) {
            engine2.x = (sw * 0.72f).coerceIn(engine2.marginX, (sw - engine2.marginX).coerceAtLeast(engine2.marginX))
            engine2.y = (sh * 0.62f).coerceIn(engine2.marginTop, (sh - engine2.marginBottom).coerceAtLeast(engine2.marginTop))
        }
        applyPartnerAppearance()

        val boxW = compactBoxWidthPx()
        val boxH = compactBoxHeightPx()
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val params = if (isInteractiveMode) {
            WindowManager.LayoutParams(
                boxW,
                boxH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                baseFlags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (engine.x - boxW * 0.5f).toInt()
                y = (engine.y - boxH * 0.78f).toInt()
            }
        } else {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        }

        val view = OverlayCatView(this)
        layoutParams = params
        overlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun removeOverlayWindow() {
        overlayView?.let { v ->
            try {
                if (v.isAttachedToWindow) windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        layoutParams = null
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!isScreenOn) return
        val dt = if (lastFrameNs == 0L) 0.016f else (frameTimeNanos - lastFrameNs) / 1_000_000_000f
        lastFrameNs = frameTimeNanos

        val nowUp = SystemClock.uptimeMillis()
        // Doc trang thai nhac tu callback bat dong bo (KHONG goi IPC AudioService moi 0.8s gay giat frame!)
        engine.isMusicPlaying = CatPrefs.isMusicDanceEnabled(this) && (musicMonitor?.isMusicPlaying == true)
        if (nowUp - lastMusicCheckMs > 3000L) {
            lastMusicCheckMs = nowUp
        }

        // Dong bo pin & sac cho ca Be 1 va Be 2
        if (CatPrefs.isBatterySyncEnabled(this)) {
            engine.isCharging = isCharging
            engine.isLowBattery = !isCharging && batteryPct <= 20
            engine2.isCharging = engine.isCharging
            engine2.isLowBattery = engine.isLowBattery
            if (isCharging && nowUp - lastCareTickMs > 25_000L) {
                engine.showEmote("⚡", 1.8f)
                if (petCount >= 2) engine2.showEmote("⚡", 1.8f)
            } else if (!isCharging && batteryPct <= 20 && nowUp - lastCareTickMs > 25_000L) {
                engine.showEmote("z", 2.0f)
                if (petCount >= 2) engine2.showEmote("z", 2.0f)
            }
        } else {
            engine.isCharging = false
            engine.isLowBattery = false
            engine2.isCharging = false
            engine2.isLowBattery = false
        }

        // Phan ung NGAY KHI co thong bao moi gui den (ca Be 1 va Be 2 cung chay toi!)
        val notifArrived = PlatformStore.lastNotifArrivedMs
        if (CatPrefs.isNotifReactEnabled(this) && notifArrived > lastSeenNotifMs) {
            lastSeenNotifMs = notifArrived
            val target = PlatformStore.latestChatBubble
                ?: PlatformStore.latestNotifTarget
                ?: PlatformStore.ledges.firstOrNull { it.isNotification }
                ?: PlatformLedge(engine.worldW * 0.14f, engine.worldW * 0.86f, engine.worldH * 0.14f, isNotification = true)
            engine.reactToNotification(target)
            if (petCount >= 2) {
                val target2 = PlatformLedge(
                    (target.left + 44f).coerceAtMost(engine2.worldW - 60f),
                    (target.right + 44f).coerceAtMost(engine2.worldW - 10f),
                    target.top,
                    isNotification = true
                )
                engine2.reactToNotification(target2)
            }
        } else if (notifArrived > lastSeenNotifMs) {
            lastSeenNotifMs = notifArrived
        }

        // Phan ung theo ngu canh app dang mo & tu khoa vui cuc bo + Bo nao AI Gemini (Cap do 2)!
        if (CatPrefs.isScreenAwareEnabled(this)) {
            val ctxMs = PlatformStore.contextEventMs
            if (ctxMs > lastSeenContextMs) {
                lastSeenContextMs = ctxMs
                val mode = PlatformStore.currentAppContext
                engine.reactToAppContext(mode)
                if (petCount >= 2) engine2.reactToAppContext(mode)

                // Quay lung nhin man hinh va binh luan thong minh bang Gemini AI (chi khi KHONG phai app ngan hang!)
                if (CatPrefs.isAiEnabled(this) &&
                    PlatformStore.activeAppSafeForAi &&
                    nowUp - lastAiCommentMs > 30_000L
                ) {
                    lastAiCommentMs = nowUp
                    val appLabel = PlatformStore.activeAppName.ifEmpty { mode.name }
                    val snippet = PlatformStore.activeScreenSnippet
                    GeminiPetBrain.generateContextCommentAsync(
                        this,
                        appLabel,
                        mode,
                        snippet,
                        CatPrefs.getSpecies(this)
                    ) { comment ->
                        engine.watchScreenWithComment(comment)
                    }
                }
            }
            val emMs = PlatformStore.contextEmoteMs
            if (emMs > lastSeenContextEmoteMs) {
                lastSeenContextEmoteMs = emMs
                val em = PlatformStore.contextEmote
                if (em.isNotEmpty()) {
                    engine.showEmote(em, 2.8f)
                    if (petCount >= 2) engine2.showEmote(em, 2.8f)
                }
            }
        }

        // Nhac uong nuoc / nghi mat moi 45 phut (ca 2 be)
        if (CatPrefs.isReminderEnabled(this) && nowUp - lastReminderMs > 45 * 60_000L) {
            lastReminderMs = nowUp
            engine.showEmote("💧", 4.0f)
            if (petCount >= 2) engine2.showEmote("💧", 4.0f)
        }

        // Cap nhat chi so cham soc thu cung moi 30s
        if (nowUp - lastCareTickMs > 30_000L) {
            lastCareTickMs = nowUp
            CatPrefs.decayStatsIfNeeded(this)
            if (CatPrefs.isCareEnabled(this) && CatPrefs.getHunger(this) < 35) {
                engine.showEmote("🐟", 2.6f)
                if (petCount >= 2) engine2.showEmote("🐟", 2.6f)
            }
        }

        engine.platforms = if (CatPrefs.isPlatformClimbEnabled(this)) PlatformStore.ledges else emptyList()
        // Tu dong ne ban phim (dung o mep TREN ban phim) va LUON giu tuong tac cham/keo duoc ca khi ban phim dang mo!
        val defaultBottom = (resources.displayMetrics.density * 62f).coerceAtLeast(110f)
        val imeTop = PlatformStore.keyboardTopPx
        val imeOpen = imeTop < engine.worldH - defaultBottom
        engine.marginBottom = if (imeOpen) {
            (engine.worldH - imeTop + 18f).coerceIn(defaultBottom, engine.worldH * 0.62f)
        } else {
            defaultBottom
        }
        // Khi dang mo ban phim hoac o app nhan tin/doc ghi chu -> ngoi hoac ngu yen 1 cho de khong lam phien!
        val calmContext = imeOpen || (CatPrefs.isScreenAwareEnabled(this) &&
            (PlatformStore.currentAppContext == AppContextMode.READING_NOTES))
        engine.calmStayPut = CatPrefs.isCalmWhenTypingEnabled(this) && calmContext
        if (engine.calmStayPut && engine.state in listOf(CatState.WALK, CatState.TROT, CatState.ZOOMIES)) {
            engine.y = engine.y.coerceAtMost(engine.worldH - engine.marginBottom)
        }
        engine.step(dt)

        // Danh rieng cho nhan vat Roblox: doc van ban dang hien thi tren man hinh va phan ung nhu nguoi binh thuong!
        // Thu cung (Meo / Cho / Tho) KHONG chay khoi nay -> giu nguyen 100% ban nang dong vat!
        val hasRobloxPet = engine.isHumanoid || (petCount >= 2 && engine2.isHumanoid)
        if (hasRobloxPet &&
            CatPrefs.isScreenAwareEnabled(this) &&
            PlatformStore.serviceConnected &&
            PlatformStore.activeAppSafeForAi &&
            !imeOpen &&
            PlatformStore.activeAppPackage != packageName
        ) {
            if (nextRobloxReadMs == 0L) {
                nextRobloxReadMs = nowUp + peekRng.nextLong(9_000L, 16_000L)
            }
            if (nowUp >= nextRobloxReadMs && socialInitiator == 0 && !PlatformStore.isDispatchingGesture) {
                val rbxList = ArrayList<CatEngine>(2).apply {
                    if (engine.isHumanoid) add(engine)
                    if (petCount >= 2 && engine2.isHumanoid) add(engine2)
                }
                val chosenRbx = rbxList[peekRng.nextInt(rbxList.size)]
                val busy = chosenRbx.state in listOf(CatState.HELD, CatState.FALL, CatState.DANCE_MUSIC, CatState.PUSH_UI, CatState.HUMAN_READ)
                val textItem = RobloxHumanBrain.pickInterestingText(PlatformStore.screenTexts)
                if (!busy && textItem != null) {
                    RobloxHumanBrain.generateHumanReaction(this, textItem, PlatformStore.activeAppName) { reply ->
                        chosenRbx.startReadScreenText(textItem.centerX, textItem.centerY, reply)
                    }
                    nextRobloxReadMs = nowUp + peekRng.nextLong(20_000L, 42_000L)
                } else {
                    nextRobloxReadMs = nowUp + 7_000L
                }
            }
        }

        // Huong A: Thu cung tu chay toi day / vuot man hinh that bang Accessibility dispatchGesture
        // CHI duoc phep tu y tuong tac trong 4 app duoc phep: Messenger, Zalo, Facebook va chinh Pets-Care!
        val inAllowedApp = PlatformStore.isAllowedExplorePackage(PlatformStore.activeAppPackage) &&
            !(CatPrefs.isCameraGestureEnabled(this) && PlatformStore.activeAppPackage == packageName)
        if (CatPrefs.isRealMischiefEnabled(this) &&
            PlatformStore.serviceConnected &&
            PlatformStore.activeAppSafeForAi &&
            !imeOpen &&
            inAllowedApp
        ) {
            if (nextMischiefMs == 0L) {
                nextMischiefMs = nowUp + peekRng.nextLong(6_000L, 12_000L)
            }
            if (nowUp >= nextMischiefMs && socialInitiator == 0 && !PlatformStore.isDispatchingGesture) {
                val chosen = if (petCount >= 2 && peekRng.nextBoolean()) engine2 else engine
                val busy = chosen.state in listOf(CatState.HELD, CatState.FALL, CatState.DANCE_MUSIC, CatState.PUSH_UI, CatState.STARTLED)
                if (!busy) {
                    val targets = PlatformStore.mischiefTargets
                    val target = if (targets.isNotEmpty()) {
                        targets[peekRng.nextInt(targets.size)]
                    } else {
                        val cx = chosen.worldW * (0.38f + peekRng.nextFloat() * 0.24f)
                        val cy = chosen.worldH * (0.48f + peekRng.nextFloat() * 0.10f)
                        val dy = (chosen.worldH * 0.28f).coerceIn(360f, 560f)
                        val dir = if (peekRng.nextBoolean()) -1f else 1f
                        MischiefTarget(cx, cy, cx, (cy + dy * dir).coerceIn(chosen.worldH * 0.16f, chosen.worldH * 0.82f), "scroll")
                    }
                    android.util.Log.d("PetMischief", "Triggering mischief ${target.kind} pkg=${PlatformStore.activeAppPackage}")
                    chosen.startApproachMischief(target)
                    nextMischiefMs = nowUp + peekRng.nextLong(18_000L, 38_000L)
                } else {
                    nextMischiefMs = nowUp + 5_000L
                }
            }
        } else if (nextMischiefMs < nowUp + 5_000L) {
            nextMischiefMs = nowUp + 5_000L
        }

        // Khong tu y mo ung dung! Khi bat kham pha -> be tu leo len cac bieu tuong app / the card tren man hinh de ngo nghien xem xet
        if (CatPrefs.isAutoExploreEnabled(this) &&
            PlatformStore.serviceConnected &&
            !imeOpen &&
            PlatformStore.ledges.isNotEmpty()
        ) {
            if (nextAutoExploreMs == 0L) {
                nextAutoExploreMs = nowUp + peekRng.nextLong(14_000L, 28_000L)
            }
            if (nowUp >= nextAutoExploreMs && socialInitiator == 0 && !PlatformStore.isDispatchingGesture) {
                nextAutoExploreMs = nowUp + peekRng.nextLong(22_000L, 45_000L)
                val chosen = if (petCount >= 2 && peekRng.nextBoolean()) engine2 else engine
                if (chosen.state in listOf(CatState.IDLE_STAND, CatState.SIT, CatState.WALK)) {
                    val ledge = PlatformStore.ledges[peekRng.nextInt(PlatformStore.ledges.size)]
                    chosen.reactToNotification(ledge)
                    if (chosen.isHumanoid) chosen.showEmote("🔍", 2.0f)
                }
            }
        }
        if (petCount >= 2) {
            engine2.isMusicPlaying = engine.isMusicPlaying
            engine2.platforms = engine.platforms
            engine2.marginBottom = engine.marginBottom
            engine2.calmStayPut = engine.calmStayPut
            engine2.step(dt)

            // Tuong tac ngau nhien giua 2 be (random 25s..115s, khong qua 2 phut): 1 be chay lai xoa dau be kia!
            if (nextSocialMs == 0L) {
                nextSocialMs = nowUp + peekRng.nextLong(20_000L, 65_000L)
            }
            if (socialInitiator == 0 && nowUp >= nextSocialMs) {
                val busy = engine.state in listOf(CatState.HELD, CatState.FALL, CatState.DANCE_MUSIC) ||
                    engine2.state in listOf(CatState.HELD, CatState.FALL, CatState.DANCE_MUSIC)
                if (!busy) {
                    socialInitiator = if (peekRng.nextBoolean()) 1 else 2
                    socialStartedMs = nowUp
                    if (socialInitiator == 1) {
                        engine.approachPartner(engine2.x, engine2.y)
                    } else {
                        engine2.approachPartner(engine.x, engine.y)
                    }
                } else {
                    nextSocialMs = nowUp + 12_000L
                }
            } else if (socialInitiator != 0) {
                val dxS = engine2.x - engine.x
                val dyS = engine2.y - engine.y
                val distS = sqrt(dxS * dxS + dyS * dyS)
                if (distS <= 52f * engine.unitScale) {
                    if (socialInitiator == 1) {
                        engine.patPartner(engine2.x)
                        engine2.petCat()
                    } else {
                        engine2.patPartner(engine.x)
                        engine.petCat()
                    }
                    socialInitiator = 0
                    nextSocialMs = nowUp + peekRng.nextLong(25_000L, 115_000L)
                } else if (nowUp - socialStartedMs > 7000L) {
                    socialInitiator = 0
                    nextSocialMs = nowUp + peekRng.nextLong(25_000L, 115_000L)
                }
            }

            // Giu khoang cach nhe de 2 be khong dung chong len nhau (tam noi long khi dang tien lai xoa dau!)
            val dx = engine2.x - engine.x
            val dy = engine2.y - engine.y
            val distSq = dx * dx + dy * dy
            val minGap = (if (socialInitiator != 0) 28f else 54f) * engine.unitScale
            if (distSq < minGap * minGap && engine.state != CatState.HELD && engine2.state != CatState.HELD) {
                val dist = sqrt(distSq).coerceAtLeast(1f)
                val push = (minGap - dist) * 0.08f
                val nx = dx / dist
                engine2.x = (engine2.x + nx * push).coerceIn(engine2.marginX, (engine2.worldW - engine2.marginX).coerceAtLeast(engine2.marginX))
            }
        }

        val v = overlayView
        val lp = layoutParams
        if (v != null && lp != null) {
            if (isInteractiveMode) {
                var needsLayout = false
                // Neu AccessibilityService dang bat -> de lop TYPE_ACCESSIBILITY_OVERLAY bat cham (tren ca bong bong chat & ban phim!)
                val shouldPassThrough = PlatformStore.serviceConnected
                val currentlyPassThrough = (lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
                if (shouldPassThrough != currentlyPassThrough) {
                    lp.flags = if (shouldPassThrough) {
                        lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    } else {
                        lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    }
                    needsLayout = true
                }
                val nx = (engine.x - lp.width * 0.5f).toInt()
                val ny = (engine.y - engine.altitude - lp.height * 0.78f).toInt()
                if (needsLayout || nx != lp.x || ny != lp.y) {
                    lp.x = nx
                    lp.y = ny
                    try {
                        if (v.isAttachedToWindow) windowManager.updateViewLayout(v, lp)
                    } catch (_: Exception) {
                    }
                }
            }
            v.invalidate()
        }

        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val ax = event.values[0]
        val ay = event.values[1]
        val az = event.values[2]
        val mag = sqrt(ax * ax + ay * ay + az * az)
        val now = SystemClock.uptimeMillis()
        if (mag > 22.5f && now - lastShakeMs > 1800L) {
            lastShakeMs = now
            engine.triggerShake()
            if (petCount >= 2) engine2.triggerShake()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun syncCameraGesture() {
        val want = isScreenOn && CatPrefs.isCameraGestureEnabled(this)
        if (want) {
            if (cameraGesture == null) {
                cameraGesture = CameraGestureController(this) { gesture ->
                    handleAirGesture(gesture)
                }
            }
            cameraGesture?.start()
        } else {
            cameraGesture?.stop()
        }
    }

    private fun handleAirGesture(gesture: AirGesture) {
        if (!isScreenOn) return
        val w = engine.worldW
        val h = engine.worldH
        when (gesture) {
            AirGesture.SWIPE_UP -> {
                engine.showEmote("⬆️", 1.1f)
                engine.instantPushUi(w * 0.52f, h * 0.74f, w * 0.52f, h * 0.20f)
            }
            AirGesture.SWIPE_DOWN -> {
                engine.showEmote("⬇️", 1.1f)
                engine.instantPushUi(w * 0.52f, h * 0.22f, w * 0.52f, h * 0.76f)
            }
            AirGesture.SWIPE_LEFT -> {
                engine.showEmote("⬅️", 1.1f)
                engine.instantPushUi(w * 0.84f, h * 0.50f, w * 0.16f, h * 0.50f)
            }
            AirGesture.SWIPE_RIGHT -> {
                engine.showEmote("➡️", 1.1f)
                engine.instantPushUi(w * 0.16f, h * 0.50f, w * 0.84f, h * 0.50f)
            }
            AirGesture.WAVE_HELLO -> {
                if (engine.isHumanoid) {
                    engine.triggerHumanWave()
                    engine.saySpeech("Chào bạn nha! 👋", 3.0f)
                } else {
                    engine.tapCat()
                    engine.showEmote("❤", 2.0f)
                }
                if (petCount >= 2) {
                    if (engine2.isHumanoid) engine2.triggerHumanWave() else engine2.tapCat()
                }
            }
            AirGesture.POINT_UP_NOTIF -> {
                engine.showEmote("🔔", 1.8f)
                if (engine.isHumanoid) engine.saySpeech("Kéo thông báo xuống cho bạn nè!", 2.6f)
                PlatformStore.onGlobalAction?.invoke(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            }
            AirGesture.POINT_DOWN_RELAX -> {
                engine.sitAndRelax()
                if (engine.isHumanoid) engine.saySpeech("Ngồi nghỉ chút thôi 😌", 2.8f)
                if (petCount >= 2) engine2.sitAndRelax()
            }
            AirGesture.PINCH_TOGGLE -> {
                val toggles = PlatformStore.toggleTargets
                if (toggles.isNotEmpty() && PlatformStore.activeAppSafeForAi) {
                    val nearest = toggles.minByOrNull { t ->
                        val dx = t.x - engine.x
                        val dy = t.y - engine.y
                        dx * dx + dy * dy
                    }!!
                    if (engine.isHumanoid) engine.saySpeech("Bấm nút này nha! 🔘", 2.4f)
                    engine.startApproachTapToggle(nearest)
                } else {
                    engine.showEmote("🤏", 1.5f)
                }
            }
            AirGesture.FIST_BACK -> {
                engine.showEmote("↩️", 1.4f)
                if (engine.isHumanoid) engine.saySpeech("Quay lại nè!", 2.0f)
                PlatformStore.onGlobalAction?.invoke(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            }
            AirGesture.BACK_HAND_HOME -> {
                engine.showEmote("🏠", 1.6f)
                if (engine.isHumanoid) engine.saySpeech("Về màn hình chính!", 2.2f)
                PlatformStore.onGlobalAction?.invoke(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            }
            AirGesture.FINGER_1_ZALO -> animatedOpenApp(
                appNames = listOf("zalo"),
                folderHints = listOf("societies", "social", "mạng xã hội", "chat", "nhắn tin"),
                fallbackPackages = listOf("com.zing.zalo"),
                displayLabel = "Zalo"
            )
            AirGesture.FINGER_2_FACEBOOK -> animatedOpenApp(
                appNames = listOf("facebook", "fb lite"),
                folderHints = listOf("societies", "social", "mạng xã hội"),
                fallbackPackages = listOf("com.facebook.katana", "com.facebook.lite"),
                displayLabel = "Facebook"
            )
            AirGesture.FINGER_3_MESSENGER -> animatedOpenApp(
                appNames = listOf("messenger"),
                folderHints = listOf("societies", "social", "mạng xã hội", "chat", "nhắn tin"),
                fallbackPackages = listOf("com.facebook.orca", "com.facebook.mlite"),
                displayLabel = "Messenger"
            )
            AirGesture.FINGER_4_PETSCARE -> animatedOpenApp(
                appNames = listOf("pets-care", "mèo sticker"),
                folderHints = emptyList(),
                fallbackPackages = listOf(packageName),
                displayLabel = "Pets-Care"
            )
        }
    }

    /**
     * Chuoi hoat canh mo app nhu nguoi that:
     * Ve Home -> Vuot len mo Menu App -> Tim & bam thu muc (vd Societies) -> Tim & bam icon app!
     */
    private fun animatedOpenApp(
        appNames: List<String>,
        folderHints: List<String>,
        fallbackPackages: List<String>,
        displayLabel: String
    ) {
        if (isOpeningAppSequence) return
        isOpeningAppSequence = true
        val w = engine.worldW
        val h = engine.worldH
        engine.showEmote("🚀", 1.8f)
        if (engine.isHumanoid) engine.saySpeech("Đi mở $displayLabel nha!", 2.8f)

        // Buoc 1: Ve man hinh chinh (neu chua o Launcher)
        val onLauncher = PlatformStore.activeAppPackage.contains("launcher", true)
        if (!onLauncher) {
            PlatformStore.onGlobalAction?.invoke(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        }

        // Buoc 2: Vuot len de mo Menu ung dung (App Drawer)
        val step2Delay = if (onLauncher) 120L else 550L
        mainHandler.postDelayed({
            engine.instantPushUi(w * 0.50f, h * 0.78f, w * 0.50f, h * 0.24f)

            // Buoc 3: Tim icon app truc tiep hoac tim thu muc chua app (vd: Societies)
            mainHandler.postDelayed({
                val directIcon = PlatformStore.onFindNodeByKeywords?.invoke(appNames)
                if (directIcon != null) {
                    engine.startApproachTapToggle(directIcon)
                    mainHandler.postDelayed({ isOpeningAppSequence = false }, 1800L)
                    return@postDelayed
                }

                val folderNode = if (folderHints.isNotEmpty()) {
                    PlatformStore.onFindNodeByKeywords?.invoke(folderHints)
                } else null

                if (folderNode != null) {
                    if (engine.isHumanoid) engine.saySpeech("Vào thư mục ${folderNode.label} nè!", 2.4f)
                    engine.startApproachTapToggle(folderNode)
                    // Buoc 4: Sau khi bam mo thu muc -> tim va bam icon app ben trong thu muc!
                    mainHandler.postDelayed({
                        val innerIcon = PlatformStore.onFindNodeByKeywords?.invoke(appNames)
                        if (innerIcon != null) {
                            engine.startApproachTapToggle(innerIcon)
                            mainHandler.postDelayed({ isOpeningAppSequence = false }, 1800L)
                        } else {
                            fallbackLaunchApp(fallbackPackages)
                            isOpeningAppSequence = false
                        }
                    }, 1750L)
                } else {
                    // Thu vuot sang trang 2 cua Menu App de tim icon!
                    engine.instantPushUi(w * 0.84f, h * 0.50f, w * 0.16f, h * 0.50f)
                    mainHandler.postDelayed({
                        val page2Icon = PlatformStore.onFindNodeByKeywords?.invoke(appNames)
                        if (page2Icon != null) {
                            engine.startApproachTapToggle(page2Icon)
                            mainHandler.postDelayed({ isOpeningAppSequence = false }, 1800L)
                        } else {
                            fallbackLaunchApp(fallbackPackages)
                            isOpeningAppSequence = false
                        }
                    }, 1050L)
                }
            }, 850L)
        }, step2Delay)
    }

    private fun fallbackLaunchApp(packages: List<String>) {
        for (pkg in packages) {
            val intent = try { packageManager.getLaunchIntentForPackage(pkg) } catch (_: Exception) { null }
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                }
                return
            }
        }
    }

    private fun syncPetCount() {
        petCount = CatPrefs.getPetCount(this)
        if (petCount >= 2) {
            applyPartnerAppearance()
            PlatformStore.sharedEngine2 = engine2
            PlatformStore.sharedRenderer2 = renderer2
        } else {
            PlatformStore.sharedEngine2 = null
            PlatformStore.sharedRenderer2 = null
        }
    }

    private fun applyPet1RobloxAppearance() {
        renderer.rbxSkinColor = CatPrefs.getRbxSkin(this, 1)
        renderer.rbxShirtColor = CatPrefs.getRbxShirt(this, 1)
        renderer.rbxPantsColor = CatPrefs.getRbxPants(this, 1)
        renderer.rbxHairStyle = CatPrefs.getRbxHair(this, 1)
        renderer.rbxFaceStyle = CatPrefs.getRbxFace(this, 1)
    }

    private fun applyPartnerAppearance() {
        renderer2.bodyColor = CatPrefs.getCatColor2(this)
        renderer2.eyeColor = CatPrefs.getEyeColor2(this)
        renderer2.species = CatPrefs.getSpecies2(this)
        renderer2.accessory = CatPrefs.getAccessory2(this)
        renderer2.rbxSkinColor = CatPrefs.getRbxSkin(this, 2)
        renderer2.rbxShirtColor = CatPrefs.getRbxShirt(this, 2)
        renderer2.rbxPantsColor = CatPrefs.getRbxPants(this, 2)
        renderer2.rbxHairStyle = CatPrefs.getRbxHair(this, 2)
        renderer2.rbxFaceStyle = CatPrefs.getRbxFace(this, 2)
        engine2.isHumanoid = CatPrefs.isRobloxSpecies(renderer2.species)
        engine2.emotesEnabled = CatPrefs.isEmotesEnabled(this)
        engine2.speedMultiplier = CatPrefs.getSpeed(this) * 0.94f
    }

    override fun onDestroy() {
        CatPrefs.setOverlayRunning(this, false)
        PlatformStore.overlayServiceActive = false
        PlatformStore.sharedEngine = null
        PlatformStore.sharedRenderer = null
        PlatformStore.sharedEngine2 = null
        PlatformStore.sharedRenderer2 = null
        PlatformStore.onPeekStateChanged?.invoke()
        mainHandler.removeCallbacks(peekRunnable)
        musicMonitor?.stop()
        musicMonitor = null
        cameraGesture?.stop()
        cameraGesture = null
        Choreographer.getInstance().removeFrameCallback(this)
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        sensorManager?.unregisterListener(this)
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        removeOverlayWindow()
        super.onDestroy()
    }

    private inner class OverlayCatView(context: Context) : View(context) {
        private var velocityTracker: VelocityTracker? = null
        private var downRawX = 0f
        private var downRawY = 0f
        private var startCatX = 0f
        private var startCatY = 0f
        private var downTime = 0L
        private var dragging = false

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // Neu dich vu Tro nang dang bat thi lop TYPE_ACCESSIBILITY_OVERLAY da ve meo o TREN CUNG
            // (de len ca thanh thong bao & bong bong chat) -> tranh ve trung 2 con!
            if (PlatformStore.serviceConnected) return
            if (isInteractiveMode) {
                val drawX = width * 0.5f
                val drawY = height * 0.78f + engine.altitude
                renderer.drawCat(canvas, engine, drawX, drawY, showGroundShadow = true)
            } else {
                renderer.drawCat(canvas, engine, engine.x, engine.y, showGroundShadow = true)
                if (petCount >= 2) renderer2.drawCat(canvas, engine2, engine2.x, engine2.y, showGroundShadow = true)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!isInteractiveMode) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startCatX = engine.x
                    startCatY = engine.y
                    downTime = SystemClock.uptimeMillis()
                    dragging = false
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) + abs(dy) > 20f)) {
                        dragging = true
                        engine.startHold()
                    }
                    if (dragging) {
                        velocityTracker?.computeCurrentVelocity(1000)
                        engine.x = (startCatX + dx).coerceIn(engine.marginX, engine.worldW - engine.marginX)
                        engine.y = (startCatY + dy).coerceIn(engine.marginTop, engine.worldH - engine.marginBottom)
                        engine.updateHoldVelocity(velocityTracker?.xVelocity ?: 0f)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    velocityTracker?.computeCurrentVelocity(1000)
                    if (dragging) {
                        engine.releaseHold(velocityTracker?.xVelocity ?: 0f, velocityTracker?.yVelocity ?: 0f)
                    } else {
                        val now = SystemClock.uptimeMillis()
                        if (now - downTime > 360L) {
                            engine.petCat()
                        } else if (now - lastTapMs < 320L) {
                            engine.doubleTapDash()
                        } else {
                            engine.tapCat()
                        }
                        lastTapMs = now
                    }
                    velocityTracker?.recycle()
                    velocityTracker = null
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
