package com.catpet.app

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CatState {
    IDLE_STAND,
    WALK,
    TROT,
    SIT,
    GROOM,
    STRETCH,
    NAP,
    PLAY_SWAT,
    PURR,
    HELD,
    FALL,
    STARTLED,
    TAP_APP,
    ZOOMIES,
    TRIP_FALL,
    ROLL_PLAY,
    DANCE_MUSIC,
    WATCH_SCREEN,
    PUSH_UI,
    HUMAN_WAVE,
    HUMAN_READ
}

data class CatParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    val type: Int // 0 = zzz, 1 = heart, 2 = spark
)

data class YarnBall(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var radius: Float = 16f,
    var rot: Float = 0f,
    var active: Boolean = false
)

/**
 * Dong co trang thai + vat ly chuyen dong cho chu meo sticker.
 * Dung ham noi suy muot damp() tren moi tham so tu the de tranh bi giat cuc hoac cung.
 */
class CatEngine(private val rng: Random = Random(System.currentTimeMillis())) {

    var worldW: Float = 1080f
    var worldH: Float = 2200f
    var unitScale: Float = 2.6f // Quy doi don vi noi bo -> pixel tren man hinh

    // Vi tri mat dat cua meo (center paws)
    var x: Float = 540f
    var y: Float = 1400f
    var vx: Float = 0f
    var vy: Float = 0f
    var altitude: Float = 0f // >0 khi dang nhay hoac roi
    var jumpVel: Float = 0f  // van toc nhay doc lap voi di chuyen Y

    // Muc tieu di chuyen
    var targetX: Float = 540f
    var targetY: Float = 1400f
    var hasExternalTarget: Boolean = false
    var speedMultiplier: Float = 1.0f

    // Trang thai & bo dem thoi gian
    var state: CatState = CatState.SIT
        private set
    var stateTimer: Float = 2.6f
    var totalTime: Float = 0f

    // Cac tham so tu the duoc noi suy muot (khong bao gio nhay coc!)
    var bodyYaw: Float = 0.25f        // -1 quay trai, 0 nhin thang, +1 quay phai
    var targetYaw: Float = 0.25f
    var headYaw: Float = 0.1f
    var headPitch: Float = 0f
    var headTilt: Float = 0f
    var lookX: Float = 0f
    var lookY: Float = 0f

    var sitBlend: Float = 1f
    var napBlend: Float = 0f
    var stretchBlend: Float = 0f
    var groomBlend: Float = 0f
    var heldBlend: Float = 0f
    var swatBlend: Float = 0f
    var purrBlend: Float = 0f
    var startleBlend: Float = 0f
    var tripBlend: Float = 0f
    var rollBlend: Float = 0f
    var zoomiesBlend: Float = 0f
    var tapBlend: Float = 0f
    var danceBlend: Float = 0f
    var backViewBlend: Float = 0f
    var pushBlend: Float = 0f
    var pushPhase: Float = 0f
    var waveBlend: Float = 0f
    var wavePhase: Float = 0f
    var readBlend: Float = 0f
    var isHumanoid: Boolean = false
    private var pendingReadComment: String? = null
    private var pendingReadLookX: Float = 0f
    private var pendingMischief: MischiefTarget? = null
    private var pushStartX: Float = 0f
    private var pushStartY: Float = 0f
    private var pushEndX: Float = 0f
    private var pushEndY: Float = 0f
    private var pushDuration: Float = 0.26f
    private var pushElapsed: Float = 0f
    private var pushGestureFired: Boolean = false
    var onPushGestureTrigger: ((Float, Float, Float, Float, Long) -> Unit)? = null
    var onTapTargetTrigger: ((Float, Float) -> Unit)? = null
    private var pendingTapTarget: ToggleTarget? = null

    // Bong bong loi thoai AI (Cap do 2)
    var speechText: String = ""
    var speechTimer: Float = 0f

    // Tinh nang moi: lac lu theo nhac, pin/sac, thong bao moi, bong bong bieu cam
    var isMusicPlaying: Boolean = false
    private var prevMusicPlaying: Boolean = false
    var calmStayPut: Boolean = false
    var isCharging: Boolean = false
    var isLowBattery: Boolean = false
    var emotesEnabled: Boolean = true
    var emoteText: String = ""
    var emoteTimer: Float = 0f
    private var musicNoteCooldown: Float = 0.6f
    private var dancePhase: Float = 0f

    var squashX: Float = 1f
    var squashY: Float = 1f
    var backArch: Float = 0f
    var gaitPhase: Float = 0f
    var gaitAmp: Float = 0f
    var breathePhase: Float = 0f
    var groomPhase: Float = 0f
    var swatPhase: Float = 0f
    var holdSwing: Float = 0f
    var holdSwingVel: Float = 0f
    private var zoomiesPhase: Float = 0f
    private var zoomiesDir: Float = 1f
    private var tripDir: Float = 1f
    private var tapCooldown: Float = 0.25f

    // Chop mat & tai cu dong doc lap
    var blink: Float = 0f
    private var blinkTimer: Float = 2.4f
    private var blinkClosing: Boolean = false
    private var blinkProgress: Float = 0f
    private var doubleBlinkPending: Boolean = false

    var earTwitchL: Float = 0f
    var earTwitchR: Float = 0f
    private var earTimerL: Float = 1.9f
    private var earTimerR: Float = 3.4f

    var pupilScale: Float = 1f
    var tailMood: Float = 0f // 0 thu gian, 1 vui, -1 ngu/cuon, 2 bi be

    // Chuoi 8 dot duoi dung vat ly lo xo
    val tailX = FloatArray(8)
    val tailY = FloatArray(8)
    val tailVx = FloatArray(8)
    val tailVy = FloatArray(8)
    private var tailInitialized = false

    val particles = ArrayList<CatParticle>()
    private var particleCooldown = 0.6f

    val yarn = YarnBall()
    var yarnEnabled: Boolean = false
    var allowRoamingY: Boolean = true // true trong Overlay/Wallpaper toan man hinh
    var platforms: List<PlatformLedge> = emptyList()
    var activePlatform: PlatformLedge? = null
    var marginX: Float = 96f
    var marginTop: Float = 240f
    var marginBottom: Float = 140f

    fun configureBounds(width: Float, height: Float, density: Float, userScale: Float) {
        worldW = max(100f, width)
        worldH = max(100f, height)
        unitScale = density * 0.92f * userScale
        marginX = 48f * unitScale
        marginTop = max(120f, 88f * unitScale)
        marginBottom = max(48f, 36f * unitScale)
        if (x !in marginX..(worldW - marginX)) x = worldW * 0.5f
        if (y !in marginTop..(worldH - marginBottom)) y = worldH * 0.72f
        if (yarnEnabled && !yarn.active) resetYarn()
    }

    fun resetYarn() {
        yarn.active = true
        yarn.radius = 13.5f * unitScale
        yarn.x = (worldW * 0.25f).coerceIn(marginX, worldW - marginX)
        yarn.y = (worldH * 0.76f).coerceIn(marginTop, worldH - marginBottom)
        yarn.vx = 0f
        yarn.vy = 0f
    }

    fun forceCenterForPreview() {
        allowRoamingY = false
        marginX = 56f * unitScale
        marginTop = 48f * unitScale
        marginBottom = 20f * unitScale
        y = worldH - 22f * unitScale
        x = worldW * 0.5f
    }

    fun tapCat() {
        if (state == CatState.HELD || state == CatState.FALL) return
        if (state == CatState.NAP) {
            setState(CatState.STARTLED, 0.7f)
            jumpVel = 270f * unitScale
            altitude = max(altitude, 1f)
            squashX = 0.82f
            squashY = 1.24f
            spawnSpark()
        } else {
            setState(CatState.PLAY_SWAT, 1.3f)
            swatPhase = 0f
            jumpVel = 185f * unitScale
            altitude = max(altitude, 1f)
            squashX = 0.86f
            squashY = 1.18f
            targetYaw = (if (rng.nextBoolean()) 0.35f else -0.35f)
            spawnSpark()
        }
    }

    fun doubleTapDash() {
        if (state == CatState.HELD || state == CatState.FALL) return
        pickRandomDestination(farAway = true)
        setState(CatState.TROT, rng.nextFloat() * 1.4f + 1.4f)
        spawnSpark()
    }

    fun saySpeech(text: String, duration: Float = 4.6f) {
        if (!emotesEnabled || text.isBlank()) return
        speechText = text.trim().take(72)
        speechTimer = duration
    }

    fun watchScreenWithComment(comment: String) {
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC) return
        saySpeech(comment, 4.8f)
        targetYaw = 0f
        setState(CatState.WATCH_SCREEN, 4.4f)
    }

    fun startApproachMischief(target: MischiefTarget) {
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC || state == CatState.PUSH_UI) return
        pendingMischief = target
        pendingReadComment = null
        activePlatform = null
        hasExternalTarget = true
        targetX = target.startX.coerceIn(marginX, max(marginX, worldW - marginX))
        targetY = target.startY.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        showEmote("👀", 1.5f)
        setState(CatState.TROT, 5.5f)
    }

    /**
     * Danh rieng cho nhan vat Roblox: di bo toi gan doan van ban tren man hinh, dung lai doc & phan ung nhu nguoi binh thuong!
     */
    fun startReadScreenText(textX: Float, textY: Float, comment: String) {
        if (!isHumanoid) return
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC || state == CatState.PUSH_UI) return
        pendingMischief = null
        pendingReadComment = comment
        // Dung lech nhe sang trai/phai de khong che mat dong chu dang doc
        val offset = if (textX > worldW * 0.5f) -64f * unitScale else 64f * unitScale
        pendingReadLookX = if (offset < 0f) 0.85f else -0.85f
        activePlatform = null
        hasExternalTarget = true
        targetX = (textX + offset).coerceIn(marginX, max(marginX, worldW - marginX))
        targetY = (textY + 26f * unitScale).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        showEmote("📖", 1.4f)
        setState(CatState.WALK, 4.2f)
    }

    fun startApproachTapToggle(target: ToggleTarget) {
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC) return
        pendingMischief = null
        pendingReadComment = null
        pendingTapTarget = target
        activePlatform = null
        hasExternalTarget = true
        targetX = target.x.coerceIn(marginX, max(marginX, worldW - marginX))
        targetY = target.y.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        showEmote("🔘", 1.5f)
        setState(CatState.TROT, 4.5f)
    }

    /**
     * Phat vuot man hinh TUC THI khi nguoi dung ra hieu tay (khong doi chay qua man hinh -> phan hoi sieu nhanh!).
     */
    fun instantPushUi(sx: Float, sy: Float, ex: Float, ey: Float) {
        if (state == CatState.HELD || state == CatState.FALL) return
        pendingMischief = null
        pendingReadComment = null
        pendingTapTarget = null
        hasExternalTarget = false
        pushStartX = sx.coerceIn(marginX, max(marginX, worldW - marginX))
        pushStartY = sy.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        pushEndX = ex.coerceIn(marginX, max(marginX, worldW - marginX))
        pushEndY = ey.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        x = pushStartX
        y = pushStartY
        pushDuration = 0.24f
        pushElapsed = 0.18f // Kich hoat dispatchGesture gan nhu tuc thi (~20ms)!
        pushPhase = 0f
        pushGestureFired = false
        val dxM = ex - sx
        targetYaw = if (abs(dxM) > 18f) (if (dxM >= 0f) 0.92f else -0.92f) else (if (bodyYaw >= 0f) 0.75f else -0.75f)
        setState(CatState.PUSH_UI, pushDuration + 0.16f)
    }

    fun sitAndRelax() {
        if (state == CatState.HELD || state == CatState.FALL) return
        pendingMischief = null
        pendingReadComment = null
        pendingTapTarget = null
        hasExternalTarget = false
        vx = 0f
        vy = 0f
        targetYaw = 0f
        showEmote("😌", 2.4f)
        setState(CatState.SIT, 6.5f)
    }

    fun triggerHumanWave() {
        if (!isHumanoid) return
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC) return
        wavePhase = 0f
        targetYaw = 0f
        showEmote("👋", 1.8f)
        setState(CatState.HUMAN_WAVE, 2.3f)
    }

    fun showEmote(symbol: String, duration: Float = 2.4f) {
        if (!emotesEnabled) return
        emoteText = symbol
        emoteTimer = duration
    }

    fun reactToNotification(target: PlatformLedge) {
        if (state == CatState.HELD || state == CatState.FALL) return
        activePlatform = target
        val isBubble = target.width < worldW * 0.35f
        if (isBubble) {
            // Bong bong chat nho: meo dung SAT BEN CANH (ben nao con cho rong hon) thay vi che mat avatar!
            val spaceLeft = target.left
            val spaceRight = worldW - target.right
            val offset = 38f * unitScale
            targetX = if (spaceLeft >= spaceRight) {
                (target.left - offset).coerceIn(marginX, max(marginX, worldW - marginX))
            } else {
                (target.right + offset).coerceIn(marginX, max(marginX, worldW - marginX))
            }
            targetY = (target.top + 40f * unitScale).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
            targetYaw = if (spaceLeft >= spaceRight) 0.75f else -0.75f
        } else {
            // Banner thong bao rong: meo dung nhich len mep tren de KHONG che noi dung tin nhan!
            targetX = (target.left + target.width * 0.5f).coerceIn(marginX, max(marginX, worldW - marginX))
            targetY = (target.top - 4f).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        }
        hasExternalTarget = false
        showEmote("!", 2.2f)
        setState(CatState.TROT, 4.5f)
    }

    fun reactToAppContext(mode: AppContextMode) {
        if (state == CatState.HELD || state == CatState.FALL || state == CatState.DANCE_MUSIC) return
        when (mode) {
            AppContextMode.CAMERA_GALLERY -> {
                showEmote("?", 3.2f)
                targetYaw = 0f
                jumpVel = 210f * unitScale
                altitude = max(altitude, 2f)
                spawnSpark()
                setState(CatState.PLAY_SWAT, 2.8f)
            }
            AppContextMode.MESSAGING -> {
                targetX = (worldW * 0.72f).coerceIn(marginX, max(marginX, worldW - marginX))
                targetY = (worldH - marginBottom - 8f).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
                setState(CatState.WALK, 3.2f)
            }
            AppContextMode.READING_NOTES -> {
                targetX = (worldW * 0.82f).coerceIn(marginX, max(marginX, worldW - marginX))
                targetY = (worldH - marginBottom - 16f).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
                showEmote("z", 2.0f)
                setState(CatState.NAP, 6.5f)
            }
            AppContextMode.CLOCK_CALENDAR -> {
                showEmote("⏰", 2.4f)
                setState(CatState.TAP_APP, 2.2f)
            }
            AppContextMode.GAME -> {
                targetX = (worldW * 0.14f).coerceIn(marginX, max(marginX, worldW - marginX))
                targetY = (worldH * 0.24f).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
                setState(CatState.WALK, 3.0f)
            }
            AppContextMode.MEDIA_VIDEO -> {
                lookY = -0.35f
                setState(CatState.SIT, 3.5f)
            }
            AppContextMode.DEFAULT -> {}
        }
    }

    fun approachPartner(partnerX: Float, partnerY: Float) {
        if (state == CatState.HELD || state == CatState.FALL) return
        val side = if (x <= partnerX) -1f else 1f
        targetX = (partnerX + side * 34f * unitScale).coerceIn(marginX, max(marginX, worldW - marginX))
        targetY = partnerY.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
        hasExternalTarget = true
        setState(CatState.WALK, 5.5f)
    }

    fun patPartner(partnerX: Float) {
        if (state == CatState.HELD || state == CatState.FALL) return
        targetYaw = if (partnerX >= x) 0.55f else -0.55f
        lookX = if (partnerX >= x) 0.6f else -0.6f
        setState(CatState.TAP_APP, 2.4f)
        showEmote("❤", 2.4f)
        spawnHeart()
    }

    fun petCat() {
        if (state == CatState.HELD || state == CatState.FALL) return
        setState(CatState.PURR, 2.2f)
        showEmote("❤", 2.0f)
        spawnHeart()
    }

    fun startHold() {
        setState(CatState.HELD, 999f)
        vx = 0f
        vy = 0f
        altitude = 0f
        jumpVel = 0f
        squashX = 0.90f
        squashY = 1.14f
    }

    fun updateHoldVelocity(dragVx: Float) {
        val targetSwing = (-dragVx / (650f * unitScale)).coerceIn(-0.65f, 0.65f)
        holdSwingVel += (targetSwing - holdSwing) * 28f * 0.016f
    }

    fun releaseHold(throwVx: Float, throwVy: Float) {
        vx = throwVx.coerceIn(-1200f * unitScale, 1200f * unitScale)
        vy = throwVy.coerceIn(-900f * unitScale, 1100f * unitScale)
        if (abs(throwVx) > 80f * unitScale) targetYaw = if (throwVx > 0) 0.9f else -0.9f
        activePlatform = null
        val groundFloor = if (allowRoamingY) {
            max(y, (worldH - marginBottom).coerceAtMost(y + 180f * unitScale))
        } else {
            worldH - 22f * unitScale
        }
        // Neu tha meo phia tren mot thanh thong bao/card, cho meo dap xuong thanh do!
        val catchLedge = if (allowRoamingY) {
            platforms
                .filter { p -> x in (p.left + 14f)..(p.right - 14f) && p.top >= y + 6f && p.top <= groundFloor }
                .minByOrNull { it.top }
        } else null
        val groundTarget = catchLedge?.top ?: groundFloor
        if (y < groundTarget - 6f) {
            targetY = groundTarget
            activePlatform = catchLedge
            setState(CatState.FALL, 5f)
        } else {
            y = groundTarget
            squashX = 1.24f
            squashY = 0.78f
            setState(CatState.SIT, 1.8f)
        }
    }

    fun triggerShake() {
        if (state == CatState.HELD || state == CatState.FALL) return
        // Phản ứng lắc máy mềm mượt, không giật cục mạnh!
        if (isHumanoid) {
            showEmote("😮", 1.4f)
            jumpVel = 120f * unitScale
            altitude = max(altitude, 1f)
            squashX = 0.94f
            squashY = 1.07f
            setState(CatState.IDLE_STAND, 1.0f)
        } else {
            setState(CatState.STARTLED, 0.75f)
            jumpVel = 145f * unitScale
            altitude = max(altitude, 1f)
            squashX = 0.92f
            squashY = 1.09f
            backArch = 0.35f
            spawnSpark()
        }
    }

    fun attractTo(px: Float, py: Float) {
        if (state == CatState.HELD || state == CatState.FALL) return
        val clampedX = px.coerceIn(marginX, worldW - marginX)
        val clampedY = if (allowRoamingY) py.coerceIn(marginTop, worldH - marginBottom) else y
        if (yarnEnabled && yarn.active) {
            val dy = py - yarn.y
            val dx = px - yarn.x
            if (dx * dx + dy * dy < (yarn.radius * 3.4f).pow(2)) {
                yarn.vx = ((yarn.x - x) * 1.4f + rng.nextFloat() * 180f - 90f)
                yarn.vy = -180f * unitScale
                setState(CatState.TROT, 3.0f)
                return
            }
        }
        targetX = clampedX
        targetY = clampedY
        hasExternalTarget = true
        val dist = sqrt((targetX - x).pow(2) + (targetY - y).pow(2))
        setState(if (dist > 280f * unitScale) CatState.TROT else CatState.WALK, 6.0f)
    }

    private fun setState(newState: CatState, duration: Float) {
        state = newState
        stateTimer = duration
        if (newState == CatState.GROOM) groomPhase = 0f
        if (newState == CatState.PLAY_SWAT) swatPhase = 0f
    }

    private fun pickRandomDestination(farAway: Boolean = false) {
        val minDist = if (farAway) worldW * 0.35f else worldW * 0.16f
        // Co 55% co hoi meo chon leo len mot thanh thong bao / the card / nut bam neu co!
        if (allowRoamingY && platforms.isNotEmpty() && rng.nextFloat() < 0.55f) {
            val validLedges = platforms.filter { it.width >= marginX * 0.9f && it.top in marginTop..(worldH - marginBottom) }
            if (validLedges.isNotEmpty()) {
                val notifLedges = validLedges.filter { it.isNotification }
                val pool = if (notifLedges.isNotEmpty() && rng.nextFloat() < 0.70f) notifLedges else validLedges
                val chosen = pool[rng.nextInt(pool.size)]
                val pad = min(marginX * 0.45f, chosen.width * 0.2f)
                val lx = chosen.left + pad + rng.nextFloat() * max(10f, chosen.width - pad * 2f)
                activePlatform = chosen
                targetX = lx.coerceIn(marginX, max(marginX, worldW - marginX))
                targetY = chosen.top
                hasExternalTarget = false
                return
            }
        }
        activePlatform = null
        var nx = x
        var ny = y
        for (i in 0 until 8) {
            nx = marginX + rng.nextFloat() * max(10f, worldW - marginX * 2f)
            ny = if (allowRoamingY) {
                // Uu tien phan nua duoi va mep duoi giong meo di dao tren ban lam viec
                val bias = rng.nextFloat().pow(0.75f)
                marginTop + bias * max(10f, worldH - marginTop - marginBottom)
            } else {
                worldH - 22f * unitScale
            }
            if (abs(nx - x) >= minDist || !farAway) break
        }
        targetX = nx
        targetY = ny
        hasExternalTarget = false
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        totalTime += dt
        breathePhase += dt * (if (state == CatState.NAP) 1.35f else 2.2f)
        if (emoteTimer > 0f) {
            emoteTimer -= dt
            if (emoteTimer <= 0f) emoteText = ""
        }
        if (speechTimer > 0f) {
            speechTimer -= dt
            if (speechTimer <= 0f) speechText = ""
        }

        if (calmStayPut && state in listOf(CatState.WALK, CatState.TROT, CatState.ZOOMIES)) {
            setState(CatState.SIT, 6.0f)
        }

        // Tu dong vao/thoat lac lu NGAY KHI nhac bat hoac tat (khong can cham vao meo!)
        if (isMusicPlaying && !prevMusicPlaying && state != CatState.HELD && state != CatState.FALL) {
            setState(CatState.DANCE_MUSIC, 3.0f)
            showEmote("♪", 1.6f)
        } else if (isMusicPlaying && state in listOf(CatState.IDLE_STAND, CatState.SIT, CatState.PURR)) {
            setState(CatState.DANCE_MUSIC, 3.0f)
        } else if (!isMusicPlaying && state == CatState.DANCE_MUSIC) {
            setState(CatState.SIT, 1.8f)
        }
        prevMusicPlaying = isMusicPlaying

        // Cap nhat cuon len vang neu bat
        if (yarnEnabled && yarn.active) updateYarn(dt)

        // Cap nhat may trang thai tu dong
        stateTimer -= dt
        updateStateBehavior(dt)

        // Cap nhat chuyen dong mat dat & do cao nhay
        updatePhysics(dt)

        // Noi suy muot toan bo tham so hinh dang & bieu cam
        updatePoseBlending(dt)

        // Chop mat & giat tai doc lap
        updateMicroExpressions(dt)

        // Cap nhat duoi lo xo 8 dot
        updateTailChain(dt)

        // Hat hieu ung (zzz / tim / tia vui)
        updateParticles(dt)
    }

    private fun updateYarn(dt: Float) {
        val floor = (worldH - marginBottom).coerceAtLeast(marginTop + 40f)
        yarn.x += yarn.vx * dt
        yarn.y += yarn.vy * dt
        yarn.vy += 520f * unitScale * dt // trong luc nhe
        yarn.rot += yarn.vx * dt / max(8f, yarn.radius)

        if (yarn.x < marginX * 0.6f) {
            yarn.x = marginX * 0.6f
            yarn.vx = abs(yarn.vx) * 0.72f
        } else if (yarn.x > worldW - marginX * 0.6f) {
            yarn.x = worldW - marginX * 0.6f
            yarn.vx = -abs(yarn.vx) * 0.72f
        }
        if (yarn.y > floor) {
            yarn.y = floor
            if (abs(yarn.vy) > 65f * unitScale) {
                yarn.vy = -abs(yarn.vy) * 0.52f
            } else {
                yarn.vy = 0f
                yarn.vx *= (1f - 2.6f * dt).coerceAtLeast(0f)
            }
        }
        if (yarn.y < marginTop) {
            yarn.y = marginTop
            yarn.vy = abs(yarn.vy) * 0.5f
        }
    }

    private fun updateStateBehavior(dt: Float) {
        when (state) {
            CatState.HELD -> {
                targetYaw = 0f
                lookX = damp(lookX, sin(totalTime * 3.1f) * 0.5f, 4f, dt)
                lookY = damp(lookY, -0.35f, 5f, dt)
                holdSwingVel += (-holdSwing * 48f - holdSwingVel * 6.5f) * dt
                holdSwing += holdSwingVel * dt
            }
            CatState.FALL -> {
                val g = 1480f * unitScale
                vy += g * dt
                x += vx * dt
                y += vy * dt
                vx *= (1f - 1.2f * dt).coerceAtLeast(0f)
                if (x < marginX) {
                    x = marginX
                    vx = abs(vx) * 0.5f
                } else if (x > worldW - marginX) {
                    x = worldW - marginX
                    vx = -abs(vx) * 0.5f
                }
                if (y >= targetY) {
                    y = targetY
                    squashX = 1.28f
                    squashY = 0.74f
                    vx *= 0.25f
                    vy = 0f
                    setState(CatState.SIT, 1.4f + rng.nextFloat() * 1.2f)
                }
            }
            CatState.WALK, CatState.TROT -> {
                // Co xac suat nho dang chay nhanh thi bi vap te rat dang yeu! (khong vap khi dang chay toi day man hinh hoac la nhan vat Roblox)
                if (!isHumanoid && state == CatState.TROT && pendingMischief == null && stateTimer > 0.6f && rng.nextFloat() < dt * 0.14f) {
                    tripDir = if (vx >= 0f) 1f else -1f
                    vx = tripDir * 110f * unitScale
                    vy *= 0.3f
                    squashX = 1.28f
                    squashY = 0.72f
                    spawnSpark()
                    setState(CatState.TRIP_FALL, 1.45f)
                    return
                }

                // Neu co cuon len gan, meo doi qua duoi cuon len
                if (yarnEnabled && yarn.active && !hasExternalTarget && stateTimer > 0.4f) {
                    val distYarn = hypot(yarn.x - x, yarn.y - y)
                    if (distYarn < 240f * unitScale && distYarn > 28f * unitScale) {
                        targetX = yarn.x
                        targetY = yarn.y
                    } else if (distYarn <= 36f * unitScale) {
                        // Vo nhe cuon len!
                        val pushDir = if (yarn.x >= x) 1f else -1f
                        yarn.vx = pushDir * (160f + rng.nextFloat() * 180f) * unitScale
                        yarn.vy = -(130f + rng.nextFloat() * 100f) * unitScale
                        setState(CatState.PLAY_SWAT, 0.9f)
                        return
                    }
                }

                val dx = targetX - x
                val dy = if (allowRoamingY) (targetY - y) else 0f
                val dist = sqrt(dx * dx + dy * dy)
                val baseSpeed = (if (state == CatState.TROT) 155f else 72f) * unitScale * speedMultiplier

                val arriveDist = if (pendingMischief != null || pendingTapTarget != null) 28f * unitScale else 14f * unitScale
                if (dist < arriveDist || stateTimer <= 0f) {
                    val tapT = pendingTapTarget
                    if (tapT != null) {
                        pendingTapTarget = null
                        hasExternalTarget = false
                        onTapTargetTrigger?.invoke(tapT.x, tapT.y)
                        showEmote("🔘", 1.6f)
                        setState(CatState.TAP_APP, 1.4f)
                        return
                    }
                    val mischief = pendingMischief
                    if (mischief != null) {
                        pendingMischief = null
                        hasExternalTarget = false
                        val sx = if (dist < 56f * unitScale) mischief.startX else x
                        val sy = if (dist < 56f * unitScale) mischief.startY else y
                        val dxM = mischief.endX - mischief.startX
                        val dyM = mischief.endY - mischief.startY
                        pushStartX = sx.coerceIn(marginX, max(marginX, worldW - marginX))
                        pushStartY = sy.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
                        pushEndX = (pushStartX + dxM).coerceIn(marginX, max(marginX, worldW - marginX))
                        pushEndY = (pushStartY + dyM).coerceIn(marginTop, max(marginTop, worldH - marginBottom))
                        // 250ms de tao van toc fling du manh vuot trang / cuon feed dut khoat!
                        pushDuration = 0.25f
                        pushElapsed = 0f
                        pushPhase = 0f
                        pushGestureFired = false
                        targetYaw = if (abs(dxM) > 18f) (if (dxM >= 0f) 0.92f else -0.92f) else (if (bodyYaw >= 0f) 0.75f else -0.75f)
                        showEmote("💨", 1.1f)
                        setState(CatState.PUSH_UI, pushDuration + 0.28f)
                        return
                    }
                    val readComment = pendingReadComment
                    if (readComment != null) {
                        pendingReadComment = null
                        hasExternalTarget = false
                        targetYaw = pendingReadLookX * 0.55f
                        saySpeech(readComment, 5.2f)
                        setState(CatState.HUMAN_READ, 4.6f)
                        return
                    }
                    val landedOnLedge = activePlatform != null && !hasExternalTarget
                    hasExternalTarget = false
                    if (landedOnLedge && rng.nextFloat() < 0.62f) {
                        // Vua toi app/thanh thong bao -> cham cham, go go vao no!
                        tapCooldown = 0.25f
                        setState(CatState.TAP_APP, 2.2f + rng.nextFloat() * 1.6f)
                    } else {
                        pickNextCalmState()
                    }
                } else {
                    val slowFactor = (dist / (64f * unitScale)).coerceIn(0.35f, 1f)
                    val desiredVx = (dx / dist) * baseSpeed * slowFactor
                    val desiredVy = (dy / dist) * baseSpeed * slowFactor * 0.65f
                    vx = damp(vx, desiredVx, 7.5f, dt)
                    vy = damp(vy, desiredVy, 7.5f, dt)

                    if (abs(vx) > 6f * unitScale) {
                        targetYaw = (vx / baseSpeed).coerceIn(-1f, 1f).let {
                            if (abs(it) < 0.35f) (if (it >= 0) 0.35f else -0.35f) else it
                        }
                    }
                    lookX = damp(lookX, (dx / max(1f, dist)) * 0.6f, 6f, dt)
                    lookY = damp(lookY, (dy / max(1f, dist)) * 0.3f, 6f, dt)
                }
            }
            CatState.TAP_APP -> {
                swatPhase += dt * 13.5f
                tapCooldown -= dt
                lookX = damp(lookX, sin(totalTime * 5f) * 0.35f, 7f, dt)
                lookY = damp(lookY, 0.42f, 6f, dt)
                if (tapCooldown <= 0f) {
                    tapCooldown = 0.48f
                    spawnSpark()
                }
                if (stateTimer <= 0f) pickNextCalmState()
            }
            CatState.ZOOMIES -> {
                zoomiesPhase += dt * 2.5f * speedMultiplier * zoomiesDir
                val cx = worldW * 0.5f
                val cy = marginTop + (worldH - marginTop - marginBottom) * 0.52f
                val rx = max(60f, (worldW - marginX * 2f) * 0.44f)
                val ry = max(80f, (worldH - marginTop - marginBottom) * 0.36f)
                val goalX = cx + cos(zoomiesPhase) * rx
                val goalY = cy + sin(zoomiesPhase * 1.5f) * ry
                val dx = goalX - x
                val dy = goalY - y
                val dist = max(1f, sqrt(dx * dx + dy * dy))
                val zoomSpeed = 245f * unitScale * speedMultiplier
                vx = damp(vx, (dx / dist) * zoomSpeed, 10f, dt)
                vy = damp(vy, (dy / dist) * zoomSpeed, 10f, dt)
                if (abs(vx) > 8f * unitScale) {
                    targetYaw = if (vx > 0f) 0.95f else -0.95f
                }
                lookX = damp(lookX, (dx / dist) * 0.7f, 8f, dt)
                lookY = damp(lookY, (dy / dist) * 0.35f, 8f, dt)

                // Thinh thoang chay nhanh qua nen vap te!
                if (stateTimer in 0.8f..2.6f && rng.nextFloat() < dt * 0.24f) {
                    tripDir = if (vx >= 0f) 1f else -1f
                    vx = tripDir * 125f * unitScale
                    vy *= 0.25f
                    squashX = 1.30f
                    squashY = 0.70f
                    spawnSpark()
                    setState(CatState.TRIP_FALL, 1.55f)
                    return
                }
                if (stateTimer <= 0f) {
                    pickNextCalmState()
                }
            }
            CatState.TRIP_FALL -> {
                vx = damp(vx, 0f, 5.2f, dt)
                vy = damp(vy, 0f, 6.0f, dt)
                lookX = damp(lookX, tripDir * 0.45f, 6f, dt)
                lookY = damp(lookY, 0.5f, 6f, dt)
                backArch = 0.35f
                if (stateTimer <= 0f) {
                    squashX = 0.88f
                    squashY = 1.14f
                    jumpVel = 95f * unitScale
                    altitude = max(altitude, 1f)
                    setState(CatState.IDLE_STAND, 1.1f)
                }
            }
            CatState.ROLL_PLAY -> {
                lookX = damp(lookX, sin(totalTime * 4.5f) * 0.55f, 7f, dt)
                if (stateTimer <= 0f) {
                    setState(CatState.SIT, 1.8f)
                }
            }
            CatState.DANCE_MUSIC -> {
                dancePhase += dt * 7.8f
                lookX = damp(lookX, sin(dancePhase * 0.5f) * 0.65f, 9f, dt)
                lookY = damp(lookY, abs(sin(dancePhase)) * 0.25f - 0.1f, 8f, dt)
                targetYaw = sin(dancePhase * 0.5f) * 0.35f
                musicNoteCooldown -= dt
                if (musicNoteCooldown <= 0f) {
                    musicNoteCooldown = 0.85f
                    showEmote("♪", 1.1f)
                }
                if (!isMusicPlaying && stateTimer <= 0f) {
                    setState(CatState.SIT, 1.8f)
                } else if (isMusicPlaying && stateTimer <= 0f) {
                    stateTimer = 2.5f
                }
            }
            CatState.WATCH_SCREEN -> {
                // Quay lung lai cham chu nhin vao man hinh, thinh thoang nghien dau to mo!
                vx = damp(vx, 0f, 10f, dt)
                vy = damp(vy, 0f, 10f, dt)
                lookX = damp(lookX, sin(totalTime * 2.2f) * 0.35f, 5f, dt)
                lookY = damp(lookY, -0.25f, 5f, dt)
                if (stateTimer <= 0f) {
                    setState(CatState.SIT, 2.0f)
                }
            }
            CatState.PUSH_UI -> {
                // Gong minh day / keo man hinh cung luc voi cu chi Accessibility that!
                pushPhase += dt * 11f
                pushElapsed += dt
                vx = 0f
                vy = 0f
                val braceTime = 0.20f
                if (pushElapsed >= braceTime && !pushGestureFired) {
                    pushGestureFired = true
                    onPushGestureTrigger?.invoke(
                        pushStartX,
                        pushStartY,
                        pushEndX,
                        pushEndY,
                        (pushDuration * 1000f).toLong()
                    )
                    spawnSpark()
                }
                if (pushElapsed >= braceTime) {
                    val t = ((pushElapsed - braceTime) / pushDuration).coerceIn(0f, 1f)
                    val ease = t * t * (3f - 2f * t)
                    x = lerp(pushStartX, pushEndX, ease)
                    y = lerp(pushStartY, pushEndY, ease)
                    gaitPhase += dt * 11.5f
                }
                lookX = damp(lookX, if (targetYaw >= 0f) 0.75f else -0.75f, 9f, dt)
                lookY = damp(lookY, 0.28f, 8f, dt)
                if (stateTimer <= 0f) {
                    jumpVel = 150f * unitScale
                    altitude = max(altitude, 1f)
                    squashX = 0.88f
                    squashY = 1.16f
                    showEmote(if (isHumanoid) "😎" else "😼", 1.8f)
                    setState(if (isHumanoid) CatState.IDLE_STAND else CatState.SIT, 1.8f)
                }
            }
            CatState.HUMAN_WAVE -> {
                wavePhase += dt * 10.5f
                vx = damp(vx, 0f, 10f, dt)
                vy = damp(vy, 0f, 10f, dt)
                lookX = damp(lookX, sin(wavePhase * 0.35f) * 0.25f, 6f, dt)
                lookY = damp(lookY, -0.1f, 6f, dt)
                if (stateTimer <= 0f) {
                    setState(CatState.IDLE_STAND, 1.8f)
                }
            }
            CatState.HUMAN_READ -> {
                vx = damp(vx, 0f, 10f, dt)
                vy = damp(vy, 0f, 10f, dt)
                // Liec mat doc tu trai sang phai nhu nguoi that dang doc chu!
                lookX = damp(lookX, pendingReadLookX * 0.65f + sin(totalTime * 3.8f) * 0.25f, 6f, dt)
                lookY = damp(lookY, -0.15f + sin(totalTime * 1.6f) * 0.12f, 5f, dt)
                if (stateTimer <= 0f) {
                    setState(CatState.IDLE_STAND, 2.0f)
                }
            }
            CatState.PLAY_SWAT -> {
                swatPhase += dt * 11f
                lookX = damp(lookX, sin(totalTime * 6f) * 0.3f, 8f, dt)
                if (stateTimer <= 0f) pickNextCalmState()
            }
            CatState.PURR -> {
                particleCooldown -= dt
                if (particleCooldown <= 0f) {
                    spawnHeart()
                    particleCooldown = 0.72f
                }
                if (stateTimer <= 0f) setState(CatState.SIT, 2.5f)
            }
            CatState.GROOM -> {
                groomPhase += dt * 5.2f
                if (stateTimer <= 0f) pickNextCalmState()
            }
            CatState.STRETCH -> {
                if (stateTimer <= 0f) {
                    pickRandomDestination()
                    setState(CatState.WALK, 3.5f + rng.nextFloat() * 3.0f)
                }
            }
            CatState.NAP -> {
                particleCooldown -= dt
                if (particleCooldown <= 0f) {
                    spawnZzz()
                    particleCooldown = 1.15f
                }
                if (stateTimer <= 0f) {
                    setState(CatState.STRETCH, 1.9f)
                }
            }
            CatState.STARTLED -> {
                if (stateTimer <= 0f) {
                    setState(CatState.SIT, 1.5f)
                }
            }
            CatState.IDLE_STAND, CatState.SIT -> {
                // Thinh thoang nhin quanh tu nhien
                if (rng.nextFloat() < dt * 0.65f) {
                    lookX = (rng.nextFloat() * 2f - 1f) * 0.75f
                    lookY = (rng.nextFloat() * 2f - 1f) * 0.35f
                    if (rng.nextFloat() < 0.45f) {
                        targetYaw = (rng.nextFloat() * 1.4f - 0.7f)
                    }
                }
                if (stateTimer <= 0f) pickNextActivity()
            }
        }
    }

    private fun pickNextCalmState() {
        if (calmStayPut) {
            // Khi dang nhan tin / mo ban phim -> ngoi hoac ngu yen tai 1 cho!
            if (isHumanoid) {
                targetYaw = 0f
                setState(CatState.SIT, 6.0f + rng.nextFloat() * 5.0f)
            } else if (rng.nextFloat() < 0.52f) {
                setState(CatState.NAP, 8.0f + rng.nextFloat() * 8.0f)
            } else {
                targetYaw = (rng.nextFloat() * 0.5f - 0.25f)
                setState(CatState.SIT, 6.0f + rng.nextFloat() * 5.0f)
            }
            return
        }
        if (isHumanoid) {
            // Nhan vat Roblox: chi lam hanh dong giong nguoi binh thuong (dung choi, ngoi nghi, vay tay chao, nhin man hinh)
            val r = rng.nextFloat()
            when {
                r < 0.36f -> {
                    targetYaw = (rng.nextFloat() * 0.6f - 0.3f)
                    setState(CatState.IDLE_STAND, 2.2f + rng.nextFloat() * 2.4f)
                }
                r < 0.64f -> {
                    targetYaw = (rng.nextFloat() * 0.5f - 0.25f)
                    setState(CatState.SIT, 2.8f + rng.nextFloat() * 3.0f)
                }
                r < 0.84f -> triggerHumanWave()
                else -> {
                    targetYaw = 0f
                    setState(CatState.WATCH_SCREEN, 3.0f + rng.nextFloat() * 2.0f)
                }
            }
            return
        }
        val r = rng.nextFloat()
        when {
            r < 0.38f -> {
                targetYaw = (rng.nextFloat() * 0.9f - 0.45f)
                setState(CatState.SIT, 2.6f + rng.nextFloat() * 3.5f)
            }
            r < 0.56f -> setState(CatState.GROOM, 2.4f + rng.nextFloat() * 1.8f)
            r < 0.72f -> {
                targetYaw = if (rng.nextBoolean()) 0.78f else -0.78f
                setState(CatState.STRETCH, 1.9f)
            }
            r < 0.88f -> {
                targetYaw = if (rng.nextBoolean()) 0.45f else -0.45f
                setState(CatState.NAP, 6.0f + rng.nextFloat() * 6.0f)
            }
            else -> setState(CatState.IDLE_STAND, 1.6f + rng.nextFloat() * 1.8f)
        }
    }

    private fun pickNextActivity() {
        if (calmStayPut) {
            // Khi dang nhan tin / lam viec -> khong tu chay lang thang hay zoomies nua!
            pickNextCalmState()
            return
        }
        if (isHumanoid) {
            // Nhan vat Roblox: di bo tu nhien, vay tay, dung chill, khong lam hanh dong thu cung (liem long, lan lon, zoomies...)
            val r = rng.nextFloat()
            when {
                r < 0.52f -> {
                    pickRandomDestination(farAway = false)
                    setState(CatState.WALK, 3.0f + rng.nextFloat() * 2.8f)
                }
                r < 0.68f -> triggerHumanWave()
                r < 0.84f -> {
                    targetYaw = (rng.nextFloat() * 0.5f - 0.25f)
                    setState(CatState.SIT, 3.0f + rng.nextFloat() * 2.8f)
                }
                else -> {
                    targetYaw = 0f
                    setState(CatState.WATCH_SCREEN, 3.2f + rng.nextFloat() * 2.2f)
                }
            }
            return
        }
        val r = rng.nextFloat()
        when {
            yarnEnabled && yarn.active && r < 0.24f -> {
                targetX = yarn.x
                targetY = yarn.y
                setState(CatState.TROT, 3.8f)
            }
            allowRoamingY && r < 0.38f -> {
                // Zoomies: chay vong vong xung quanh man hinh!
                zoomiesDir = if (rng.nextBoolean()) 1f else -1f
                zoomiesPhase = atan2(y - worldH * 0.5f, x - worldW * 0.5f)
                setState(CatState.ZOOMIES, 3.6f + rng.nextFloat() * 1.8f)
            }
            r < 0.50f -> {
                setState(CatState.ROLL_PLAY, 2.2f + rng.nextFloat() * 1.2f)
            }
            r < 0.78f -> {
                pickRandomDestination(farAway = false)
                setState(CatState.WALK, 3.2f + rng.nextFloat() * 3.2f)
            }
            r < 0.90f -> {
                pickRandomDestination(farAway = true)
                setState(CatState.TROT, 2.4f + rng.nextFloat() * 1.6f)
            }
            else -> setState(CatState.NAP, 5.5f + rng.nextFloat() * 5.0f)
        }
    }

    private fun updatePhysics(dt: Float) {
        if (state != CatState.FALL && state != CatState.HELD) {
            if (state == CatState.WALK || state == CatState.TROT || state == CatState.ZOOMIES) {
                x += vx * dt
                y += vy * dt
            } else {
                vx = damp(vx, 0f, 10f, dt)
                vy = damp(vy, 0f, 10f, dt)
                x += vx * dt
                if (allowRoamingY) y += vy * dt
            }
            x = x.coerceIn(marginX, max(marginX, worldW - marginX))
            if (allowRoamingY) {
                y = y.coerceIn(marginTop, max(marginTop, worldH - marginBottom))
            }

            // Vat ly nhay nho (tap / startled) doc lap voi toc do di chuyen Y
            if (altitude > 0f || jumpVel > 0f) {
                altitude += jumpVel * dt
                jumpVel -= 980f * unitScale * dt
                if (altitude <= 0f) {
                    altitude = 0f
                    jumpVel = 0f
                    squashX = 1.18f
                    squashY = 0.84f
                }
            }
        } else {
            altitude = 0f
            jumpVel = 0f
        }
    }

    private fun updatePoseBlending(dt: Float) {
        val walking = state == CatState.WALK || state == CatState.TROT || state == CatState.ZOOMIES
        val speedNorm = (hypot(vx, vy) / max(1f, 95f * unitScale)).coerceIn(0f, 1.8f)

        bodyYaw = damp(bodyYaw, targetYaw, if (walking) 6.5f else 4.2f, dt)
        val desiredHeadYaw = (targetYaw * 0.45f + lookX * 0.55f).coerceIn(-1f, 1f)
        headYaw = damp(headYaw, desiredHeadYaw, 7.5f, dt)
        val desiredHeadPitch = lookY * 0.5f + (if (state == CatState.GROOM) 0.35f else 0f) + (if (state == CatState.NAP) 0.45f else 0f) + (if (state == CatState.TRIP_FALL) 0.55f else 0f)
        headPitch = damp(headPitch, desiredHeadPitch, 6.5f, dt)
        val desiredTilt = when (state) {
            CatState.PLAY_SWAT -> sin(totalTime * 7f) * 0.14f
            CatState.TAP_APP -> sin(totalTime * 8f) * 0.12f + 0.10f * (if (headYaw >= 0) 1f else -1f)
            CatState.PURR -> sin(totalTime * 3.8f) * 0.12f
            CatState.GROOM -> 0.16f + sin(groomPhase) * 0.08f
            CatState.SIT -> lookX * 0.10f
            CatState.HELD -> holdSwing * 0.28f
            CatState.ROLL_PLAY -> sin(totalTime * 4.8f) * 0.24f
            CatState.TRIP_FALL -> tripDir * 0.18f + sin(totalTime * 16f) * 0.06f
            CatState.DANCE_MUSIC -> sin(dancePhase) * 0.30f
            else -> 0f
        }
        headTilt = damp(headTilt, desiredTilt, 6f, dt)

        sitBlend = damp(sitBlend, if (state == CatState.SIT || state == CatState.GROOM || state == CatState.PLAY_SWAT || state == CatState.PURR || state == CatState.TAP_APP || state == CatState.DANCE_MUSIC || state == CatState.WATCH_SCREEN) 1f else 0f, 6.2f, dt)
        napBlend = damp(napBlend, if (state == CatState.NAP) 1f else 0f, 4.0f, dt)
        stretchBlend = damp(stretchBlend, if (state == CatState.STRETCH) 1f else 0f, 4.5f, dt)
        groomBlend = damp(groomBlend, if (state == CatState.GROOM) 1f else 0f, 6.5f, dt)
        heldBlend = damp(heldBlend, if (state == CatState.HELD) 1f else 0f, 9.5f, dt)
        swatBlend = damp(swatBlend, if (state == CatState.PLAY_SWAT) 1f else 0f, 10f, dt)
        purrBlend = damp(purrBlend, if (state == CatState.PURR) 1f else 0f, 6f, dt)
        startleBlend = damp(startleBlend, if (state == CatState.STARTLED) 1f else 0f, 9f, dt)
        tripBlend = damp(tripBlend, if (state == CatState.TRIP_FALL) 1f else 0f, if (state == CatState.TRIP_FALL) 11f else 6.5f, dt)
        rollBlend = damp(rollBlend, if (state == CatState.ROLL_PLAY) 1f else 0f, 6.0f, dt)
        zoomiesBlend = damp(zoomiesBlend, if (state == CatState.ZOOMIES) 1f else 0f, 7.0f, dt)
        tapBlend = damp(tapBlend, if (state == CatState.TAP_APP) 1f else 0f, 8.5f, dt)
        danceBlend = damp(danceBlend, if (state == CatState.DANCE_MUSIC) 1f else 0f, 8.0f, dt)
        backViewBlend = damp(backViewBlend, if (state == CatState.WATCH_SCREEN) 1f else 0f, 8.5f, dt)
        pushBlend = damp(pushBlend, if (state == CatState.PUSH_UI) 1f else 0f, 10.0f, dt)
        waveBlend = damp(waveBlend, if (state == CatState.HUMAN_WAVE) 1f else 0f, 9.0f, dt)
        readBlend = damp(readBlend, if (state == CatState.HUMAN_READ) 1f else 0f, 8.5f, dt)

        val targetArch = when (state) {
            CatState.STARTLED -> 0.85f
            CatState.STRETCH -> -0.65f
            CatState.PURR -> 0.28f
            else -> 0f
        }
        backArch = damp(backArch, targetArch, 6.5f, dt)

        squashX = damp(squashX, 1f, 9f, dt)
        squashY = damp(squashY, 1f, 9f, dt)

        if (walking && speedNorm > 0.08f) {
            val freq = if (state == CatState.ZOOMIES) 14.8f else if (state == CatState.TROT) 11.4f else 6.8f
            gaitPhase += dt * freq * speedNorm.coerceIn(0.6f, 1.3f)
            gaitAmp = damp(gaitAmp, speedNorm.coerceIn(0.4f, 1.2f), 8f, dt)
        } else {
            gaitAmp = damp(gaitAmp, 0f, 8.5f, dt)
        }

        val targetPupil = when (state) {
            CatState.PLAY_SWAT, CatState.TAP_APP, CatState.TROT, CatState.ZOOMIES -> 1.30f
            CatState.STARTLED, CatState.TRIP_FALL -> 0.72f
            CatState.HELD -> 0.82f
            else -> 1.0f
        }
        pupilScale = damp(pupilScale, targetPupil, 7f, dt)

        tailMood = damp(
            tailMood,
            when (state) {
                CatState.NAP, CatState.SIT -> -0.6f
                CatState.TROT, CatState.PLAY_SWAT, CatState.TAP_APP, CatState.PURR, CatState.ZOOMIES, CatState.ROLL_PLAY -> 1.0f
                CatState.HELD -> 2.0f
                CatState.STARTLED, CatState.TRIP_FALL -> 2.5f
                else -> 0f
            },
            5f,
            dt
        )
    }

    private fun updateMicroExpressions(dt: Float) {
        // Chop mat tu nhien (nhanh khi nham, mem khi mo, thinh thoang chop kep)
        if (state == CatState.NAP) {
            blink = damp(blink, 1f, 8f, dt)
        } else if (state == CatState.PURR) {
            blink = damp(blink, 0.92f, 6f, dt)
        } else {
            if (!blinkClosing) {
                blinkTimer -= dt
                if (blinkTimer <= 0f) {
                    blinkClosing = true
                    blinkProgress = 0f
                }
                blink = damp(blink, 0f, 12f, dt)
            } else {
                blinkProgress += dt * 6.8f
                blink = sin(min(blinkProgress, 1f) * Math.PI.toFloat())
                if (blinkProgress >= 1f) {
                    blinkClosing = false
                    if (doubleBlinkPending) {
                        doubleBlinkPending = false
                        blinkTimer = 0.14f
                    } else {
                        blinkTimer = 2.2f + rng.nextFloat() * 3.8f
                        if (rng.nextFloat() < 0.22f) doubleBlinkPending = true
                    }
                }
            }
        }

        // Giat tai doc lap
        earTimerL -= dt
        if (earTimerL <= 0f) {
            earTwitchL = 1f
            earTimerL = 2.5f + rng.nextFloat() * 5.0f
        }
        earTwitchL = damp(earTwitchL, 0f, 11f, dt)

        earTimerR -= dt
        if (earTimerR <= 0f) {
            earTwitchR = 1f
            earTimerR = 2.8f + rng.nextFloat() * 5.5f
        }
        earTwitchR = damp(earTwitchR, 0f, 11f, dt)
    }

    private fun updateTailChain(dt: Float) {
        // Toa do noi bo (chua nhan unitScale), goc (0, 0) la mat dat giua ban chan
        val facingSign = if (bodyYaw >= 0f) 1f else -1f
        val hipX = lerp(-10.8f * bodyYaw, -4.8f * bodyYaw, sitBlend) * (1f - heldBlend)
        var hipY = lerp(-24.8f, -15.2f, sitBlend)
        hipY = lerp(hipY, -16.5f, heldBlend)
        hipY = lerp(hipY, -12.5f, napBlend)
        hipY = lerp(hipY, -29.0f, stretchBlend)
        hipY = lerp(hipY, -27.5f, tripBlend)
        hipY = lerp(hipY, -12.0f, rollBlend)

        val segLen = 6.2f
        if (!tailInitialized) {
            for (i in 0 until 8) {
                tailX[i] = hipX - facingSign * i * segLen * 0.7f
                tailY[i] = hipY - i * 3.2f
            }
            tailInitialized = true
        }

        tailX[0] = hipX
        tailY[0] = hipY

        // Tinh luc quan tinh khi meo di/chay/dung de duoi bay theo tu nhien, KHONG bi do!
        val velLagX = (-vx / max(1f, 80f * unitScale)).coerceIn(-2.8f, 2.8f)
        val velLagY = (-vy / max(1f, 120f * unitScale)).coerceIn(-1.6f, 1.6f)

        for (i in 1 until 8) {
            val t = i / 7f
            val waveSpeed = when {
                state == CatState.HELD -> 6.8f
                state == CatState.STARTLED || state == CatState.TRIP_FALL -> 10.5f
                state == CatState.PLAY_SWAT || state == CatState.TAP_APP -> 5.8f
                state == CatState.ZOOMIES -> 7.2f
                state == CatState.TROT -> 4.6f
                else -> 2.3f
            }
            val waveAmp = when {
                state == CatState.NAP -> 1.8f
                state == CatState.SIT || state == CatState.GROOM -> 4.8f
                state == CatState.HELD -> 6.2f
                state == CatState.ZOOMIES || state == CatState.TROT -> 6.8f
                else -> 5.6f
            }
            // Song hinh chu S mem mai voi 2 tan so lech pha (goc it rung, ngon vay rong)
            val sWave = sin(totalTime * waveSpeed - t * 3.1f) * waveAmp * (0.28f + t * 0.92f)
            val microFlick = sin(totalTime * (waveSpeed * 1.9f) - t * 4.4f) * (waveAmp * 0.24f * t * t)
            val wave = sWave + microFlick

            val targetDx: Float
            val targetDy: Float
            when {
                napBlend > 0.5f -> {
                    val ang = t * 2.45f
                    targetDx = cos(ang) * segLen * (-facingSign) * 0.92f + wave * 0.08f
                    targetDy = sin(ang) * segLen * 0.28f + 1.6f * t
                }
                sitBlend > 0.6f && heldBlend < 0.2f -> {
                    // Ngoi: duoi uon hinh chu S dai ra ben canh va cong dau mut nhe len
                    targetDx = -facingSign * (segLen * 0.88f) + wave * 0.55f
                    targetDy = (if (i < 3) 0.8f else -2.6f * (t - 0.3f)) + wave * 0.22f
                }
                heldBlend > 0.5f -> {
                    targetDx = 4.6f + wave * 0.65f + holdSwing * (4f + t * 4f)
                    targetDy = segLen * (0.34f + (1f - t) * 0.26f)
                }
                startleBlend > 0.4f || tripBlend > 0.35f -> {
                    targetDx = -facingSign * 1.2f + wave * 0.38f
                    targetDy = -segLen * 0.96f
                }
                rollBlend > 0.35f -> {
                    targetDx = -facingSign * (segLen * 0.72f) + wave * 0.65f
                    targetDy = (if (i < 4) -1.2f else 1.5f) + wave * 0.35f
                }
                else -> {
                    // Di / chay: duoi cong dau hoi (?) co do quan tinh trai ve phia sau
                    val moodLift = if (tailMood > 0.4f) 1.22f else 0.78f
                    val sCurl = if (i > 4) facingSign * 0.9f * (t - 0.5f) else 0f
                    targetDx = -facingSign * (segLen * (0.64f - t * 0.30f)) + velLagX * (0.5f + t * 1.2f) + wave * 0.45f + sCurl
                    targetDy = -segLen * (0.56f + t * 0.34f) * moodLift + velLagY * (0.25f + t * 0.6f) + wave * 0.14f
                }
            }

            val goalX = tailX[i - 1] + targetDx
            val goalY = tailY[i - 1] + targetDy
            // Do cung giam dan ve phia chot duoi de ngon duoi vay deo nhu that!
            val stiffness = (if (state == CatState.HELD) 28f else 22f) * (1f - t * 0.48f)
            val damping = 5.4f + (1f - t) * 1.6f

            tailVx[i] += ((goalX - tailX[i]) * stiffness - tailVx[i] * damping) * dt
            tailVy[i] += ((goalY - tailY[i]) * stiffness - tailVy[i] * damping) * dt
            tailX[i] += tailVx[i] * dt
            tailY[i] += tailVy[i] * dt

            // Giu khoang cach dot deu de duoi khong bi keo dan qua dai
            val dx = tailX[i] - tailX[i - 1]
            val dy = tailY[i] - tailY[i - 1]
            val d = max(0.001f, sqrt(dx * dx + dy * dy))
            tailX[i] = tailX[i - 1] + (dx / d) * segLen
            tailY[i] = tailY[i - 1] + (dy / d) * segLen
        }
    }

    private fun spawnZzz() {
        particles.add(
            CatParticle(
                x = 12f * (if (headYaw >= 0) 1f else -1f),
                y = -34f,
                vx = 7f,
                vy = -18f,
                life = 0f,
                maxLife = 1.9f,
                type = 0
            )
        )
    }

    private fun spawnHeart() {
        particles.add(
            CatParticle(
                x = (rng.nextFloat() * 18f - 9f),
                y = -58f,
                vx = (rng.nextFloat() * 12f - 6f),
                vy = -24f - rng.nextFloat() * 8f,
                life = 0f,
                maxLife = 1.35f,
                type = 1
            )
        )
    }

    private fun spawnSpark() {
        for (i in 0 until 4) {
            val a = rng.nextFloat() * Math.PI.toFloat() * 2f
            particles.add(
                CatParticle(
                    x = cos(a) * 14f,
                    y = -38f + sin(a) * 10f,
                    vx = cos(a) * 28f,
                    vy = sin(a) * 28f - 10f,
                    life = 0f,
                    maxLife = 0.48f,
                    type = 2
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.type == 0) p.x += sin(totalTime * 2.5f + p.y * 0.1f) * 6f * dt
            if (p.life >= p.maxLife) it.remove()
        }
    }

    companion object {
        fun damp(current: Float, target: Float, lambda: Float, dt: Float): Float {
            return current + (target - current) * (1f - kotlin.math.exp(-lambda * dt))
        }

        fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        private fun hypot(a: Float, b: Float): Float = sqrt(a * a + b * b)
    }
}
