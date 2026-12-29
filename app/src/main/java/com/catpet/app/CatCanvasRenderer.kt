package com.catpet.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ve chu meo den sticker voi vien trang cat be lien mach (dual-pass fill-and-stroke union).
 * Ve 1 lop vien trang day -> de lop den dac cung hinh len tren -> KHONG CO duong noi ben trong,
 * rat muot va cuc nhe pin tren Android Canvas goc.
 */
class CatCanvasRenderer {

    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val earInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F4A4B4")
        style = Paint.Style.FILL
    }
    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 255, 145, 170)
        style = Paint.Style.FILL
    }
    private val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F29EB0")
        style = Paint.Style.FILL
    }

    var accessory: String = CatPrefs.ACC_NONE
    var species: String = CatPrefs.SPECIES_CAT
    var rbxSkinColor: Int = CatPrefs.RBX_SKIN_YELLOW
    var rbxShirtColor: Int = CatPrefs.RBX_SHIRT_BLUE
    var rbxPantsColor: Int = CatPrefs.RBX_PANTS_JEANS
    var rbxHairStyle: String = CatPrefs.RBX_HAIR_BACON
    var rbxFaceStyle: String = CatPrefs.RBX_FACE_SMILE

    private fun shadeColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    var bodyColor: Int = Color.parseColor("#131318")
        set(value) {
            field = value
            blackPaint.color = value
            val lum = (Color.red(value) * 0.299f + Color.green(value) * 0.587f + Color.blue(value) * 0.114f)
            whitePaint.color = if (lum > 195f) Color.parseColor("#2A2A32") else Color.WHITE
        }

    private fun spotColorFor(body: Int): Int = when (body) {
        CatPrefs.CAT_BLACK -> Color.parseColor("#2C2D3A")
        CatPrefs.CAT_ORANGE -> Color.parseColor("#C25A1A")
        CatPrefs.CAT_CREAM -> Color.parseColor("#D49E6A")
        CatPrefs.CAT_GRAY -> Color.parseColor("#474B59")
        CatPrefs.CAT_PINK -> Color.parseColor("#C96F8B")
        else -> Color.argb(70, 255, 255, 255)
    }

    private fun bellyColorFor(body: Int): Int = when (body) {
        CatPrefs.CAT_BLACK -> Color.parseColor("#353647")
        CatPrefs.CAT_ORANGE -> Color.parseColor("#FCE6CE")
        CatPrefs.CAT_CREAM -> Color.parseColor("#FFFDF7")
        CatPrefs.CAT_GRAY -> Color.parseColor("#DCE0EA")
        CatPrefs.CAT_PINK -> Color.parseColor("#FBE4EC")
        else -> Color.argb(55, 255, 255, 255)
    }
    private val stickerWhiteColor = Color.WHITE
    private val shadowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(58, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val rimShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 0, 0, 0)
        style = Paint.Style.FILL_AND_STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stickerWhiteColor
        style = Paint.Style.FILL_AND_STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#131318")
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#101014")
        style = Paint.Style.FILL
    }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFDF2")
        style = Paint.Style.FILL
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
    }
    private val tailStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val tmpPath = Path()
    private val earPath = Path()
    private val tailPath = Path()
    private val tmpRect = RectF()
    private val eyeRect = RectF()

    var eyeColor: Int = CatPrefs.COLOR_GOLD

    fun drawCat(
        canvas: Canvas,
        engine: CatEngine,
        drawOriginX: Float = engine.x,
        drawOriginY: Float = engine.y,
        showGroundShadow: Boolean = true
    ) {
        if (CatPrefs.isRobloxSpecies(species)) {
            drawGreenBeanCharacter(canvas, engine, drawOriginX, drawOriginY, showGroundShadow)
            return
        }

        val u = engine.unitScale
        val outlinePx = 4.3f * u

        // Tinh toan toan bo toa do khop xuong tai day (khong gian noi bo)
        val yaw = engine.bodyYaw
        val facingSign = if (yaw >= 0f) 1f else -1f
        val sit = engine.sitBlend
        val nap = engine.napBlend
        val stretch = engine.stretchBlend
        val held = engine.heldBlend
        val trip = engine.tripBlend
        val roll = engine.rollBlend
        val zoom = engine.zoomiesBlend
        val breathe = sin(engine.breathePhase) * (if (nap > 0.5f) 1.5f else 0.9f)

        val isBunny = species == CatPrefs.SPECIES_BUNNY
        val trotBounce = if (engine.gaitAmp > 0.05f) {
            if (isBunny) abs(sin(engine.gaitPhase * 0.72f)) * 10.5f * engine.gaitAmp
            else abs(sin(engine.gaitPhase)) * ((if (species == CatPrefs.SPECIES_CAT) 4.8f else 3.4f) + zoom * 1.6f) * engine.gaitAmp
        } else 0f
        val danceBob = if (engine.danceBlend > 0.05f) abs(sin(engine.totalTime * 7.8f)) * 8.5f * engine.danceBlend else 0f
        val danceSway = if (engine.danceBlend > 0.05f) sin(engine.totalTime * 3.9f) * 3.0f * engine.danceBlend else 0f
        val push = engine.pushBlend
        val pushShake = if (push > 0.05f) sin(engine.pushPhase * 2.1f) * 1.4f * push else 0f

        // Hong & nguc (dang gon, rieng Tho co tu the cuc bong tron thap dac trung!)
        var hipX = CatEngine.lerp(-10.8f * yaw, -4.8f * yaw, sit) * (1f - held)
        if (isBunny) hipX = CatEngine.lerp(-8.2f * yaw, -3.5f * yaw, sit) * (1f - held)
        hipX += zoom * (-facingSign * 3.8f)
        hipX += trip * (-facingSign * 2.6f)
        hipX += push * (-facingSign * 5.2f) + pushShake * 0.5f

        var hipY = CatEngine.lerp(-24.8f - trotBounce, -15.2f, sit)
        if (isBunny) hipY = CatEngine.lerp(-16.5f - trotBounce, -13.5f, sit)
        hipY = CatEngine.lerp(hipY, -16.5f, held) - danceBob * 0.45f
        hipY = CatEngine.lerp(hipY, -12.8f + breathe * 0.35f, nap)
        hipY = CatEngine.lerp(hipY, -28.0f, stretch)
        hipY = CatEngine.lerp(hipY, -26.8f, trip)
        hipY = CatEngine.lerp(hipY, -12.5f + sin(engine.totalTime * 5f) * 1.4f, roll)
        hipY = CatEngine.lerp(hipY, -20.5f, push)

        var chestX = CatEngine.lerp(10.2f * yaw, 4.2f * yaw, sit) * (1f - held) + stretch * facingSign * 8.5f
        if (isBunny) chestX = CatEngine.lerp(6.8f * yaw, 3.0f * yaw, sit) * (1f - held) + stretch * facingSign * 6.0f
        chestX += zoom * (facingSign * 4.2f)
        chestX += trip * (facingSign * 5.2f) + danceSway
        chestX += push * (facingSign * 7.2f) + pushShake

        var chestY = CatEngine.lerp(-25.8f - trotBounce * 0.8f, -32.2f, sit) + breathe * 0.45f - danceBob * 0.7f
        if (isBunny) chestY = CatEngine.lerp(-21.0f - trotBounce * 0.9f, -22.5f, sit) + breathe * 0.45f - danceBob * 0.7f
        chestY = CatEngine.lerp(chestY, -33.2f, held)
        chestY = CatEngine.lerp(chestY, -12.0f + breathe * 0.65f, nap)
        chestY = CatEngine.lerp(chestY, -14.8f, stretch)
        chestY = CatEngine.lerp(chestY, -11.0f, trip)
        chestY = CatEngine.lerp(chestY, -13.8f + cos(engine.totalTime * 5f) * 1.4f, roll)
        chestY = CatEngine.lerp(chestY, -26.0f + abs(pushShake) * 0.6f, push)

        val speciesHipBonus = when (species) {
            CatPrefs.SPECIES_BUNNY -> 3.0f
            CatPrefs.SPECIES_DOG -> 1.4f
            else -> 0f
        }
        val speciesChestBonus = when (species) {
            CatPrefs.SPECIES_DOG -> 2.2f
            CatPrefs.SPECIES_BUNNY -> -0.6f
            else -> 0f
        }
        val hipRx = CatEngine.lerp(15.2f, 17.8f, max(max(sit, nap), roll)) - held * 1.1f + zoom * 0.8f + speciesHipBonus
        val hipRy = CatEngine.lerp(14.2f, 14.6f, max(sit, nap)) - nap * 1.6f - roll * 1.0f + speciesHipBonus * 0.45f
        val chestRx = CatEngine.lerp(14.0f, 14.6f, sit) + breathe * 0.45f + nap * 1.6f + roll * 1.8f + trip * 1.4f + speciesChestBonus
        val chestRy = CatEngine.lerp(13.2f, 13.8f, sit) + breathe * 0.45f - nap * 0.9f - roll * 0.9f - trip * 1.0f + speciesChestBonus * 0.4f

        // Dau meo (ngoi sat co hon cho dang compact de thuong)
        var headX = chestX + engine.headYaw * 6.0f * (1f - held * 0.6f) + nap * facingSign * 4.2f + stretch * facingSign * 3.2f
        headX += trip * facingSign * 6.5f
        headX += roll * sin(engine.totalTime * 4.2f) * 3.2f
        var headY = (chestY - 17.8f) - trotBounce * 0.3f + breathe * 0.35f - danceBob * 0.55f
        headY = CatEngine.lerp(headY, -47.8f, held)
        headY = CatEngine.lerp(headY, -19.2f + breathe * 0.45f, nap)
        headY = CatEngine.lerp(headY, -24.5f, stretch)
        headY = CatEngine.lerp(headY, -15.2f, trip)
        headY = CatEngine.lerp(headY, -20.0f + abs(sin(engine.totalTime * 4.2f)) * 2.2f, roll)
        headY += zoom * 3.6f

        // Duong duoi Bezier muot
        buildTailPath(engine, tailPath)

        // Hinh 4 chan (khop 2 doan mem mai)
        val stride = 10.5f * engine.gaitAmp
        val lift = 6.2f * engine.gaitAmp

        // 1. Ground shadow duoi chan
        if (showGroundShadow && held < 0.8f) {
            val altFactor = (1f - (engine.altitude / (140f * u)).coerceIn(0f, 0.72f))
            val shadowRx = (26f + abs(yaw) * 6f + nap * 5f + stretch * 9f) * u * altFactor * (1f - held)
            val shadowRy = 6.5f * u * altFactor * (1f - held)
            shadowFill.alpha = (54 * altFactor * (1f - held)).toInt()
            tmpRect.set(
                drawOriginX - shadowRx,
                drawOriginY - shadowRy + 2f * u,
                drawOriginX + shadowRx,
                drawOriginY + shadowRy + 2f * u
            )
            canvas.drawOval(tmpRect, shadowFill)
        }

        // Bat dau transform co ban (KHONG xoay ca model cho te/lan/chay - chi dung khop that!)
        canvas.save()
        canvas.translate(drawOriginX, drawOriginY - engine.altitude)
        if (held > 0.05f) {
            canvas.translate(0f, -48f * u)
            canvas.rotate(Math.toDegrees((engine.holdSwing * 0.75f).toDouble()).toFloat())
            canvas.translate(0f, 48f * u)
        }
        canvas.scale(u * engine.squashX, u * engine.squashY)

        // ---------- PASS 0: BONG NHE PHIA SAU VIEN STICKER ----------
        canvas.save()
        canvas.translate(0f, 2.2f)
        rimShadowPaint.strokeWidth = outlinePx / u * 2f + 1.8f
        drawSilhouetteGeometry(
            canvas, engine, rimShadowPaint, true, 14.2f,
            hipX, hipY, hipRx, hipRy, chestX, chestY, chestRx, chestRy,
            headX, headY, yaw, facingSign, sit, nap, stretch, held, stride, lift
        )
        canvas.restore()

        // ---------- PASS 1: VIEN TRANG CAT BE LIEN MACH ----------
        whitePaint.strokeWidth = (outlinePx / u) * 2f
        drawSilhouetteGeometry(
            canvas, engine, whitePaint, true, (outlinePx / u) * 2f + 6.8f,
            hipX, hipY, hipRx, hipRy, chestX, chestY, chestRx, chestRy,
            headX, headY, yaw, facingSign, sit, nap, stretch, held, stride, lift
        )

        // ---------- PASS 2: THAN DEN DAC (xoa het moi ranh noi ben trong!) ----------
        drawSilhouetteGeometry(
            canvas, engine, blackPaint, false, 6.8f,
            hipX, hipY, hipRx, hipRy, chestX, chestY, chestRx, chestRy,
            headX, headY, yaw, facingSign, sit, nap, stretch, held, stride, lift
        )

        // ---------- PASS 2.5: CHI TIET LONG (tach lop sach se, khong de len nhau) ----------
        drawFurDetails(
            canvas, engine,
            hipX, hipY, hipRx, hipRy, chestX, chestY, chestRx, chestRy,
            headX, headY, yaw, facingSign, sit, nap, held
        )

        // ---------- PASS 3: DOI MAT 3D & BIEU CAM (an khi meo dang quay lung nhin vao man hinh!) ----------
        if (engine.backViewBlend < 0.55f) {
            drawEyes(canvas, engine, headX, headY)
        }

        // ---------- PASS 3.5: PHU KIEN & TAI NGHE KHI PHAT NHAC ----------
        drawAccessories(canvas, engine, headX, headY, chestX, chestY)

        // ---------- PASS 4: HAT ZZZ / TIM / SPARK + BONG BONG BIEU CAM + LOI THOAI AI ----------
        drawParticles(canvas, engine)
        drawEmoteBubble(canvas, engine, headX, headY)
        drawSpeechBubble(canvas, engine, headX, headY)

        canvas.restore()
    }

    /**
     * Ve nhan vat Green Bean (Roblox Hooded Green Guy) GIONG Y NHU HINH:
     * - Ty le Roblox 3D day dan: vai rong, eo hoi thon, tay cong co ban tay mo, chan tru vung co mui giay tron
     * - To khoi 3D xanh la (#59B552 -> #3B8F38 -> #266424)
     * - Mu trum dau reu dam co vien hoa van vang-den det xich xung quanh vom dau & 2 goc co ao gap
     * - Dau xanh dang tru dung + 2 mat den hinh vien thuoc + mieng cuoi chu U co giot nho ben phai
     */
    private fun drawGreenBeanCharacter(
        canvas: Canvas,
        engine: CatEngine,
        drawOriginX: Float,
        drawOriginY: Float,
        showGroundShadow: Boolean
    ) {
        val u = engine.unitScale
        val outlinePx = (2.8f * u).coerceIn(3.6f, 10.5f)
        val yaw = engine.bodyYaw
        val sit = engine.sitBlend
        val nap = engine.napBlend
        val held = engine.heldBlend
        val trip = engine.tripBlend
        val dance = engine.danceBlend
        val breathe = sin(engine.breathePhase) * 0.55f
        val hop = if (engine.gaitAmp > 0.05f) abs(sin(engine.gaitPhase)) * 3.4f * engine.gaitAmp else 0f
        val danceBob = if (dance > 0.05f) abs(sin(engine.totalTime * 7.8f)) * 6.5f * dance else 0f
        val danceSway = if (dance > 0.05f) sin(engine.totalTime * 3.9f) * 3.0f * dance else 0f

        // 1. Bong mat dat
        if (showGroundShadow && held < 0.8f) {
            val altFactor = (1f - (engine.altitude / (140f * u)).coerceIn(0f, 0.72f))
            val shadowRx = (20f + sit * 4f + nap * 6f) * u * altFactor * (1f - held)
            val shadowRy = 5.2f * u * altFactor * (1f - held)
            shadowFill.alpha = (54 * altFactor * (1f - held)).toInt()
            tmpRect.set(
                drawOriginX - shadowRx,
                drawOriginY - shadowRy + 2f * u,
                drawOriginX + shadowRx,
                drawOriginY + shadowRy + 2f * u
            )
            canvas.drawOval(tmpRect, shadowFill)
        }

        canvas.save()
        canvas.translate(drawOriginX, drawOriginY - engine.altitude)
        if (held > 0.05f) {
            canvas.translate(0f, -58f * u)
            canvas.rotate(Math.toDegrees((engine.holdSwing * 0.75f).toDouble()).toFloat())
            canvas.translate(0f, 58f * u)
        }
        canvas.scale(u * engine.squashX, u * engine.squashY)

        val cx = danceSway
        // Gioi han dropY gon gang de khi ngoi/ngu khop hong va chan LUON lien mach, khong bao gio tach roi!
        val dropY = (sit * 9.0f + nap * 11.5f + trip * 9.5f).coerceAtMost(12.0f)
        val pelvisY = -24.5f - hop + dropY - danceBob * 0.45f
        val shoulderY = pelvisY - 25.5f + breathe * 0.4f - danceBob * 0.2f
        val headX = cx + engine.headYaw * 2.2f
        val headCenterY = shoulderY - 13.0f - danceBob * 0.15f

        val phase = engine.gaitPhase
        val stride = 7.0f * engine.gaitAmp * (if (yaw >= 0f) 1f else -1f)
        val lift = 5.0f * engine.gaitAmp

        val isCustomRbx = species == CatPrefs.SPECIES_ROBLOX_CUSTOM
        val skinMid = if (isCustomRbx) rbxSkinColor else Color.parseColor("#3E923B")
        val skinHi = if (isCustomRbx) shadeColor(rbxSkinColor, 1.16f) else Color.parseColor("#5BB854")
        val skinDark = if (isCustomRbx) shadeColor(rbxSkinColor, 0.78f) else Color.parseColor("#276825")
        val shirtMid = if (isCustomRbx) rbxShirtColor else skinMid
        val shirtHi = if (isCustomRbx) shadeColor(rbxShirtColor, 1.18f) else skinHi
        val shirtDark = if (isCustomRbx) shadeColor(rbxShirtColor, 0.74f) else skinDark
        val pantsMid = if (isCustomRbx) rbxPantsColor else skinMid
        val pantsHi = if (isCustomRbx) shadeColor(rbxPantsColor, 1.18f) else skinHi
        val pantsDark = if (isCustomRbx) shadeColor(rbxPantsColor, 0.72f) else skinDark

        val hoodOlive = Color.parseColor("#4C563E")
        val hoodDark = Color.parseColor("#2D3424")
        val hoodRecess = Color.parseColor("#131712")
        val trimGold = Color.parseColor("#E6C838")
        val trimPattern = Color.parseColor("#353C22")

        // Tinh goc/vi tri 2 chan & 2 tay (ho tro them cu chi nguoi that: vay tay chao, doc chu & chi tay!)
        val wave = engine.waveBlend
        val read = engine.readBlend
        val lLegSwing = if (held > 0.1f) sin(engine.totalTime * 5.6f) * 3.0f * held else -cos(phase) * stride
        val rLegSwing = if (held > 0.1f) -sin(engine.totalTime * 5.6f) * 3.0f * held else -cos(phase + Math.PI.toFloat()) * stride
        val lLegLift = if (held > 0.1f) 0f else max(0f, sin(phase)) * lift
        val rLegLift = if (held > 0.1f) 0f else max(0f, sin(phase + Math.PI.toFloat())) * lift

        val lArmRaise = when {
            read > 0.2f -> -16.5f * read // Tay trai dua len cam suy nghi khi doc chu!
            engine.pushBlend > 0.15f -> -13.5f + sin(engine.pushPhase * 2.2f) * 2.5f
            engine.tapBlend > 0.1f || engine.swatBlend > 0.1f -> -16f - sin(engine.swatPhase) * 6f
            dance > 0.2f -> -9f + sin(engine.totalTime * 7.8f) * 5.5f
            held > 0.1f -> -14f + sin(engine.totalTime * 6f) * 3f
            else -> sin(phase) * 5.5f * engine.gaitAmp
        }
        val rArmRaise = when {
            wave > 0.2f -> -32.0f * wave + sin(engine.wavePhase) * 4.0f * wave // Gio cao tay phai vay chao!
            read > 0.2f -> -12.0f * read + sin(engine.totalTime * 3.5f) * 1.6f // Chi tay ve phia van ban!
            engine.pushBlend > 0.15f -> -13.5f - sin(engine.pushPhase * 2.2f) * 2.5f
            dance > 0.2f -> -9f - sin(engine.totalTime * 7.8f) * 5.5f
            held > 0.1f -> -14f - sin(engine.totalTime * 6f) * 3f
            else -> -sin(phase) * 5.5f * engine.gaitAmp
        }
        val rWaveSwingX = if (wave > 0.2f) sin(engine.wavePhase) * 6.5f * wave else 0f

        fun drawSculptedLeg(side: Float, swingX: Float, liftY: Float, paint: Paint, isOutline: Boolean) {
            val sitAmt = max(sit, nap).coerceIn(0f, 1f)
            val topX = cx + side * 6.6f
            val topY = pelvisY - 2.5f
            // Noi suy muot khi ngoi: 2 chan mo nhe ra truoc va cham dat chac chan, KHONG nhay coc hay tach khop!
            val botX = CatEngine.lerp(topX + swingX, topX + side * 4.2f, sitAmt)
            val botY = if (held > 0.1f) pelvisY + 22.0f else CatEngine.lerp(-2.5f - liftY, -3.2f, sitAmt)
            val pad = if (isOutline) (paint.strokeWidth * 0.5f) else 0f

            // Ong chan day dang tru R15 noi chat tu hong xuong giay
            tmpPath.reset()
            tmpPath.moveTo(topX - 5.6f - pad, topY)
            tmpPath.lineTo(topX + 5.6f + pad, topY)
            tmpPath.lineTo(botX + 5.4f + pad, botY - 1.5f)
            tmpPath.lineTo(botX - 5.4f - pad, botY - 1.5f)
            tmpPath.close()
            canvas.drawPath(tmpPath, paint)

            // Ban chan / mui giay tron day dac trung cua Roblox!
            tmpRect.set(botX - 6.2f - pad, botY - 6.4f - pad, botX + 6.2f + pad, botY + 1.8f + pad)
            canvas.drawRoundRect(tmpRect, 4.4f + pad, 4.4f + pad, paint)
        }

        fun drawSculptedArm(side: Float, raiseY: Float, paint: Paint, isOutline: Boolean, sleeveColor: Int? = null, handColor: Int? = null) {
            // Neo sat khop vai ben trong than de tay khong bao gio tach khoi vai khi vay tay / ngoi!
            val shX = cx + side * 11.8f
            val shY = shoulderY + 3.8f
            val extraX = if (side > 0f) rWaveSwingX else 0f
            val elX = cx + side * 18.2f + extraX * 0.45f
            val elY = shoulderY + 13.0f + raiseY * 0.45f
            val haX = cx + side * 20.4f + extraX
            val haY = shoulderY + 22.8f + raiseY
            val pad = if (isOutline) (paint.strokeWidth * 0.5f) else 0f

            // Bap tay cong tu nhien tu vai -> khuyu -> co tay
            tailStrokePaint.color = sleeveColor ?: paint.color
            tailStrokePaint.strokeCap = Paint.Cap.ROUND
            tailStrokePaint.strokeJoin = Paint.Join.ROUND
            tailStrokePaint.strokeWidth = 8.4f + pad * 2f
            tmpPath.reset()
            tmpPath.moveTo(shX, shY)
            tmpPath.quadTo(elX, elY, haX, haY)
            canvas.drawPath(tmpPath, tailStrokePaint)

            // Ban tay Roblox mo cong vao trong (ngon cai + long ban tay)
            tailStrokePaint.color = handColor ?: paint.color
            tailStrokePaint.strokeWidth = 4.8f + pad * 2f
            canvas.drawLine(haX, haY, haX - side * 3.6f, haY + 4.2f, tailStrokePaint)
            canvas.drawLine(haX + side * 0.8f, haY + 0.5f, haX + side * 1.4f, haY + 5.4f, tailStrokePaint)
        }

        fun drawSculptedTorso(paint: Paint, isOutline: Boolean) {
            val pad = if (isOutline) (paint.strokeWidth * 0.5f) else 0f
            // Co noi lien dau va vai -> dau KHONG BAO GIO bi tach roi khoi than!
            tmpRect.set(cx - 4.6f - pad, headCenterY + 6.5f, cx + 4.6f + pad, shoulderY + 4.5f)
            canvas.drawRoundRect(tmpRect, 2.5f, 2.5f, paint)

            tmpPath.reset()
            tmpPath.moveTo(cx - 13.8f - pad, shoulderY - pad)
            tmpPath.lineTo(cx + 13.8f + pad, shoulderY - pad)
            tmpPath.quadTo(cx + 12.2f + pad, (shoulderY + pelvisY) * 0.5f, cx + 12.8f + pad, pelvisY + pad)
            tmpPath.lineTo(cx - 12.8f - pad, pelvisY + pad)
            tmpPath.quadTo(cx - 12.2f - pad, (shoulderY + pelvisY) * 0.5f, cx - 13.8f - pad, shoulderY - pad)
            tmpPath.close()
            canvas.drawPath(tmpPath, paint)

            // Khop hong giua 2 dui
            tmpRect.set(cx - 5.2f - pad, pelvisY - 2.5f, cx + 5.2f + pad, pelvisY + 4.2f + pad)
            canvas.drawRoundRect(tmpRect, 3.0f, 3.0f, paint)
        }

        fun drawHeadSilhouette(paint: Paint, isOutline: Boolean) {
            val pad = if (isOutline) (paint.strokeWidth * 0.5f) else 0f
            if (!isCustomRbx || rbxHairStyle == CatPrefs.RBX_HAIR_HOODIE) {
                tmpRect.set(headX - 15.8f - pad, headCenterY - 15.6f - pad, headX + 15.8f + pad, headCenterY + 13.8f + pad)
                canvas.drawRoundRect(tmpRect, 12.6f + pad, 13.0f + pad, paint)
                tmpRect.set(headX - 15.2f - pad, headCenterY + 6.0f, headX - 5.0f, headCenterY + 14.8f + pad)
                canvas.drawRoundRect(tmpRect, 4.5f, 4.5f, paint)
                tmpRect.set(headX + 5.0f, headCenterY + 6.0f, headX + 15.2f + pad, headCenterY + 14.8f + pad)
                canvas.drawRoundRect(tmpRect, 4.5f, 4.5f, paint)
            } else {
                // Dau Roblox R6/R15 chuan + phom toc/mu
                tmpRect.set(headX - 11.4f - pad, headCenterY - 12.6f - pad, headX + 11.4f + pad, headCenterY + 11.2f + pad)
                canvas.drawRoundRect(tmpRect, 6.8f + pad, 6.8f + pad, paint)
                if (rbxHairStyle == CatPrefs.RBX_HAIR_BACON || rbxHairStyle == CatPrefs.RBX_HAIR_SPIKY) {
                    tmpRect.set(headX - 13.2f - pad, headCenterY - 16.0f - pad, headX + 13.2f + pad, headCenterY - 3.0f)
                    canvas.drawRoundRect(tmpRect, 7.0f + pad, 6.0f + pad, paint)
                } else if (rbxHairStyle == CatPrefs.RBX_HAIR_CAP) {
                    tmpRect.set(headX - 13.0f - pad, headCenterY - 15.8f - pad, headX + 14.8f + pad, headCenterY - 5.5f)
                    canvas.drawRoundRect(tmpRect, 7.2f + pad, 6.0f + pad, paint)
                }
            }
        }

        fun drawAllParts(paint: Paint, isOutline: Boolean) {
            drawSculptedLeg(-1f, lLegSwing, lLegLift, paint, isOutline)
            drawSculptedLeg(1f, rLegSwing, rLegLift, paint, isOutline)
            drawSculptedArm(-1f, lArmRaise, paint, isOutline)
            drawSculptedArm(1f, rArmRaise, paint, isOutline)
            drawSculptedTorso(paint, isOutline)
            drawHeadSilhouette(paint, isOutline)
        }

        // PASS 0: Bong sau vien sticker
        canvas.save()
        canvas.translate(0f, 2.0f)
        rimShadowPaint.strokeWidth = outlinePx / u * 2f + 1.4f
        drawAllParts(rimShadowPaint, true)
        canvas.restore()

        // PASS 1: Vien trang sticker gon sac net
        whitePaint.color = Color.WHITE
        whitePaint.strokeWidth = (outlinePx / u) * 2f
        drawAllParts(whitePaint, true)

        // PASS 2: To mau tung bo phan (Quan, Ao, Tay/Ban tay, Khoi 3D)
        detailPaint.style = Paint.Style.FILL
        detailPaint.alpha = 255
        detailPaint.color = pantsMid
        drawSculptedLeg(-1f, lLegSwing, lLegLift, detailPaint, false)
        drawSculptedLeg(1f, rLegSwing, rLegLift, detailPaint, false)

        detailPaint.color = shirtMid
        drawSculptedArm(-1f, lArmRaise, detailPaint, false, sleeveColor = shirtMid, handColor = skinMid)
        drawSculptedArm(1f, rArmRaise, detailPaint, false, sleeveColor = shirtMid, handColor = skinMid)
        drawSculptedTorso(detailPaint, false)

        // Chi tiet ao & quan (chi ve highlight dui khi dang dung de KHONG bi troi ra ngoai khi ngoi!)
        if (isCustomRbx) {
            detailPaint.color = skinMid
            tmpRect.set(cx - 4.4f, headCenterY + 7.0f, cx + 4.4f, shoulderY + 3.2f)
            canvas.drawRoundRect(tmpRect, 2.2f, 2.2f, detailPaint)
            detailPaint.color = skinDark
            tmpRect.set(cx - 5.0f, shoulderY - 0.6f, cx + 5.0f, shoulderY + 3.6f)
            canvas.drawOval(tmpRect, detailPaint)
            detailPaint.color = pantsDark
            tmpRect.set(cx - 12.6f, pelvisY - 2.6f, cx + 12.6f, pelvisY + 1.4f)
            canvas.drawRoundRect(tmpRect, 2.0f, 2.0f, detailPaint)
            detailPaint.color = shirtHi
            tmpRect.set(cx - 8.0f, shoulderY + 4.0f, cx + 8.0f, shoulderY + 14.2f)
            canvas.drawOval(tmpRect, detailPaint)
            if (sit < 0.35f && nap < 0.35f) {
                detailPaint.color = pantsHi
                tmpRect.set(cx - 8.8f, pelvisY + 3.5f, cx - 4.4f, pelvisY + 13.5f)
                canvas.drawOval(tmpRect, detailPaint)
                tmpRect.set(cx + 4.4f, pelvisY + 3.5f, cx + 8.8f, pelvisY + 13.5f)
                canvas.drawOval(tmpRect, detailPaint)
            }
        } else {
            detailPaint.color = shirtDark
            tmpRect.set(cx - 12.6f, pelvisY - 2.6f, cx + 12.6f, pelvisY + 1.2f)
            canvas.drawRoundRect(tmpRect, 2.0f, 2.0f, detailPaint)
            detailPaint.color = shirtHi
            tmpRect.set(cx - 8.5f, shoulderY + 2.2f, cx + 8.5f, shoulderY + 14.5f)
            canvas.drawOval(tmpRect, detailPaint)
            if (sit < 0.35f && nap < 0.35f) {
                tmpRect.set(cx - 9.0f, pelvisY + 3.5f, cx - 4.4f, pelvisY + 13.5f)
                canvas.drawOval(tmpRect, detailPaint)
                tmpRect.set(cx + 4.4f, pelvisY + 3.5f, cx + 9.0f, pelvisY + 13.5f)
                canvas.drawOval(tmpRect, detailPaint)
            }
        }

        // PASS 3: Dau + Mu/Toc + Khuon mat Roblox
        canvas.save()
        canvas.translate(headX, headCenterY)
        canvas.rotate(Math.toDegrees(engine.headTilt.toDouble()).toFloat())

        if (!isCustomRbx) {
            // === ROBLOX BEAN XANH: Mu trum reu + vien vang det xich ===
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = hoodOlive
            tmpRect.set(-15.6f, -15.4f, 15.6f, 13.6f)
            canvas.drawRoundRect(tmpRect, 12.4f, 12.8f, detailPaint)
            detailPaint.color = hoodDark
            tmpRect.set(-15.6f, -6.0f, -11.5f, 11.5f)
            canvas.drawOval(tmpRect, detailPaint)
            tmpRect.set(11.5f, -6.0f, 15.6f, 11.5f)
            canvas.drawOval(tmpRect, detailPaint)

            detailPaint.style = Paint.Style.STROKE
            detailPaint.strokeWidth = 3.4f
            detailPaint.color = trimGold
            tmpRect.set(-13.4f, -13.2f, 13.4f, 11.8f)
            canvas.drawRoundRect(tmpRect, 10.2f, 10.4f, detailPaint)

            detailPaint.style = Paint.Style.FILL
            detailPaint.color = trimPattern
            for (i in 0 until 16) {
                val ang = (i / 16f) * Math.PI.toFloat() * 2f
                canvas.drawCircle(cos(ang) * 13.4f, sin(ang) * 12.4f - 0.6f, 1.05f, detailPaint)
            }
            detailPaint.color = trimGold
            tmpRect.set(-14.6f, 8.2f, -5.2f, 14.0f)
            canvas.drawRoundRect(tmpRect, 3.2f, 3.2f, detailPaint)
            tmpRect.set(5.2f, 8.2f, 14.6f, 14.0f)
            canvas.drawRoundRect(tmpRect, 3.2f, 3.2f, detailPaint)
            detailPaint.color = trimPattern
            for (k in 0..2) {
                canvas.drawCircle(-12.6f + k * 2.8f, 11.1f, 0.95f, detailPaint)
                canvas.drawCircle(7.2f + k * 2.8f, 11.1f, 0.95f, detailPaint)
            }

            detailPaint.style = Paint.Style.FILL
            detailPaint.color = hoodRecess
            tmpRect.set(-11.4f, -11.2f, 11.4f, 10.2f)
            canvas.drawRoundRect(tmpRect, 8.2f, 8.6f, detailPaint)

            detailPaint.color = skinMid
            tmpRect.set(-8.6f, -9.8f, 8.6f, 9.8f)
            canvas.drawRoundRect(tmpRect, 5.4f, 5.4f, detailPaint)
            detailPaint.color = skinHi
            tmpRect.set(-5.8f, -8.2f, 5.8f, 6.2f)
            canvas.drawOval(tmpRect, detailPaint)
        } else {
            // === ROBLOX CUSTOM: Dau R15 + Toc / Mu tuy chinh ===
            if (rbxHairStyle == CatPrefs.RBX_HAIR_HOODIE) {
                detailPaint.style = Paint.Style.FILL
                detailPaint.color = shirtDark
                tmpRect.set(-15.4f, -15.2f, 15.4f, 13.4f)
                canvas.drawRoundRect(tmpRect, 12.0f, 12.2f, detailPaint)
                detailPaint.color = Color.parseColor("#16181F")
                tmpRect.set(-11.2f, -11.0f, 11.2f, 9.8f)
                canvas.drawRoundRect(tmpRect, 8.0f, 8.4f, detailPaint)
            }

            // Dau tru tron Roblox
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = skinMid
            val hw = if (rbxHairStyle == CatPrefs.RBX_HAIR_HOODIE) 8.8f else 11.0f
            val hh = if (rbxHairStyle == CatPrefs.RBX_HAIR_HOODIE) 9.8f else 11.6f
            tmpRect.set(-hw, -hh, hw, hh)
            canvas.drawRoundRect(tmpRect, 6.2f, 6.2f, detailPaint)
            detailPaint.color = skinHi
            tmpRect.set(-hw * 0.68f, -hh * 0.82f, hw * 0.68f, hh * 0.55f)
            canvas.drawOval(tmpRect, detailPaint)

            // Toc / Mu theo lua chon
            when (rbxHairStyle) {
                CatPrefs.RBX_HAIR_BACON -> {
                    val hairMain = Color.parseColor("#6E4427")
                    val hairHi = Color.parseColor("#8B5A36")
                    detailPaint.color = hairMain
                    tmpRect.set(-12.6f, -15.2f, 12.6f, -4.2f)
                    canvas.drawRoundRect(tmpRect, 6.2f, 5.5f, detailPaint)
                    // 4 soi toc Bacon dac trung!
                    for (i in -1..2) {
                        val bx = i * 5.8f - 2.6f
                        tmpRect.set(bx - 2.6f, -13.2f, bx + 2.6f, -1.5f + (i % 2) * 1.8f)
                        canvas.drawRoundRect(tmpRect, 2.2f, 2.2f, detailPaint)
                    }
                    detailPaint.color = hairHi
                    tmpRect.set(-8.5f, -14.2f, 8.5f, -9.8f)
                    canvas.drawOval(tmpRect, detailPaint)
                }
                CatPrefs.RBX_HAIR_SPIKY -> {
                    detailPaint.color = Color.parseColor("#1D202A")
                    tmpPath.reset()
                    tmpPath.moveTo(-12.0f, -5.0f)
                    tmpPath.lineTo(-10.5f, -14.5f)
                    tmpPath.lineTo(-5.0f, -10.8f)
                    tmpPath.lineTo(0f, -17.0f)
                    tmpPath.lineTo(5.2f, -10.8f)
                    tmpPath.lineTo(10.8f, -14.5f)
                    tmpPath.lineTo(12.0f, -5.0f)
                    tmpPath.close()
                    canvas.drawPath(tmpPath, detailPaint)
                }
                CatPrefs.RBX_HAIR_CAP -> {
                    detailPaint.color = shirtDark
                    tmpRect.set(-12.2f, -15.2f, 12.2f, -5.8f)
                    canvas.drawRoundRect(tmpRect, 7.5f, 7.0f, detailPaint)
                    // Luoi trai mu
                    detailPaint.color = shirtHi
                    tmpRect.set(-8.0f, -9.5f, 15.2f, -5.2f)
                    canvas.drawRoundRect(tmpRect, 2.4f, 2.4f, detailPaint)
                }
            }
        }

        // Luon ve khuon mat Roblox day du & ro net (KHONG bao gio bi mat mat!)
        run {
            val fx = engine.headYaw * 2.4f + engine.lookX * 1.0f
            val fy = engine.headPitch * 1.8f
            val faceMode = if (!isCustomRbx) CatPrefs.RBX_FACE_SILLY else rbxFaceStyle
            detailPaint.color = Color.parseColor("#141618")

            if (faceMode == CatPrefs.RBX_FACE_COOL) {
                detailPaint.style = Paint.Style.FILL
                tmpRect.set(fx - 7.8f, fy - 5.2f, fx - 0.8f, fy - 0.2f)
                canvas.drawRoundRect(tmpRect, 2.0f, 2.0f, detailPaint)
                tmpRect.set(fx + 0.8f, fy - 5.2f, fx + 7.8f, fy - 0.2f)
                canvas.drawRoundRect(tmpRect, 2.0f, 2.0f, detailPaint)
                canvas.drawRect(fx - 1.2f, fy - 3.8f, fx + 1.2f, fy - 2.2f, detailPaint)
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = 1.55f
                tmpPath.reset()
                tmpPath.moveTo(fx - 3.8f, fy + 3.6f)
                tmpPath.quadTo(fx + 1.2f, fy + 6.2f, fx + 5.0f, fy + 2.2f)
                canvas.drawPath(tmpPath, detailPaint)
            } else {
                if (engine.blink > 0.65f || nap > 0.5f) {
                    detailPaint.style = Paint.Style.STROKE
                    detailPaint.strokeWidth = 1.6f
                    canvas.drawLine(fx - 4.4f, fy - 2.6f, fx - 1.4f, fy - 2.6f, detailPaint)
                    canvas.drawLine(fx + 1.4f, fy - 2.6f, fx + 4.4f, fy - 2.6f, detailPaint)
                } else {
                    detailPaint.style = Paint.Style.FILL
                    canvas.drawOval(fx - 3.9f, fy - 5.2f, fx - 1.5f, fy - 0.6f, detailPaint)
                    if (faceMode == CatPrefs.RBX_FACE_WINK) {
                        detailPaint.style = Paint.Style.STROKE
                        detailPaint.strokeWidth = 1.65f
                        canvas.drawLine(fx + 1.4f, fy - 2.8f, fx + 4.4f, fy - 2.8f, detailPaint)
                    } else {
                        canvas.drawOval(fx + 1.5f, fy - 5.2f, fx + 3.9f, fy - 0.6f, detailPaint)
                    }
                }
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = 1.55f
                detailPaint.strokeCap = Paint.Cap.ROUND
                tmpPath.reset()
                tmpPath.moveTo(fx - 4.6f, fy + 1.8f)
                tmpPath.quadTo(fx, fy + 8.4f, fx + 4.6f, fy + 1.8f)
                canvas.drawPath(tmpPath, detailPaint)
                if (faceMode == CatPrefs.RBX_FACE_SILLY) {
                    detailPaint.style = Paint.Style.FILL
                    canvas.drawCircle(fx + 2.3f, fy + 5.8f, 1.35f, detailPaint)
                }
            }
            detailPaint.style = Paint.Style.FILL
        }

        // Tai nghe khi phat nhac
        if (engine.isMusicPlaying && engine.danceBlend > 0.25f) {
            detailPaint.style = Paint.Style.STROKE
            detailPaint.color = Color.parseColor("#63E6BE")
            detailPaint.strokeWidth = 2.4f
            canvas.drawArc(-18.5f, -18.5f, 18.5f, 14.5f, 195f, 150f, false, detailPaint)
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = Color.parseColor("#1D202A")
            tmpRect.set(-20.8f, -5.0f, -15.2f, 5.5f)
            canvas.drawRoundRect(tmpRect, 2.5f, 2.5f, detailPaint)
            tmpRect.set(15.2f, -5.0f, 20.8f, 5.5f)
            canvas.drawRoundRect(tmpRect, 2.5f, 2.5f, detailPaint)
        }

        canvas.restore()

        // PASS 4: Particles + Emote + Speech bubble
        drawParticles(canvas, engine)
        drawEmoteBubble(canvas, engine, headX, headCenterY)
        drawSpeechBubble(canvas, engine, headX, headCenterY)

        canvas.restore()
    }

    private fun buildTailPath(engine: CatEngine, out: Path) {
        out.reset()
        val tx = engine.tailX
        val ty = engine.tailY
        out.moveTo(tx[0], ty[0])
        for (i in 1 until 7) {
            val mx = (tx[i] + tx[i + 1]) * 0.5f
            val my = (ty[i] + ty[i + 1]) * 0.5f
            out.quadTo(tx[i], ty[i], mx, my)
        }
        out.lineTo(tx[7], ty[7])
    }

    private fun drawSilhouetteGeometry(
        canvas: Canvas,
        engine: CatEngine,
        paint: Paint,
        isOutline: Boolean,
        tailWidth: Float,
        hipX: Float, hipY: Float, hipRx: Float, hipRy: Float,
        chestX: Float, chestY: Float, chestRx: Float, chestRy: Float,
        headX: Float, headY: Float,
        yaw: Float, facingSign: Float,
        sit: Float, nap: Float, stretch: Float, held: Float,
        stride: Float, lift: Float
    ) {
        // 1. Duoi theo tung loai:
        //    - Tho: duoi bong tron xop dinh sat hong
        //    - Cho: duoi bong ngan cong tron phia tren mong
        //    - Meo: duoi dai uon luon 8 dot vat ly
        when (species) {
            CatPrefs.SPECIES_BUNNY -> {
                val tx = hipX - facingSign * (hipRx * 0.92f)
                val ty = hipY + 1.5f + sin(engine.totalTime * 6f) * 0.8f * engine.gaitAmp
                canvas.drawCircle(tx, ty, if (isOutline) (tailWidth * 0.5f + 2.8f) else 7.6f, paint)
                if (!isOutline) {
                    detailPaint.style = Paint.Style.FILL
                    detailPaint.color = bellyColorFor(bodyColor)
                    canvas.drawCircle(tx, ty, 6.2f, detailPaint)
                }
            }
            CatPrefs.SPECIES_DOG -> {
                val tx = hipX - facingSign * (hipRx * 0.72f)
                val ty = hipY - hipRy * 0.58f
                val wag = sin(engine.totalTime * (if (engine.gaitAmp > 0.2f || engine.purrBlend > 0.3f) 11f else 5.2f)) * 4.5f
                tailStrokePaint.color = paint.color
                tailStrokePaint.strokeWidth = tailWidth + 1.6f
                tmpPath.reset()
                tmpPath.moveTo(tx, ty + 3.0f)
                tmpPath.quadTo(tx - facingSign * 8.5f + wag * 0.6f, ty - 7.5f, tx - facingSign * 2.5f + wag, ty - 14.5f)
                canvas.drawPath(tmpPath, tailStrokePaint)
                if (!isOutline) {
                    detailPaint.style = Paint.Style.FILL
                    detailPaint.color = bellyColorFor(bodyColor)
                    canvas.drawCircle(tx - facingSign * 2.5f + wag, ty - 14.5f, 3.6f, detailPaint)
                }
            }
            else -> {
                tailStrokePaint.color = paint.color
                tailStrokePaint.strokeWidth = tailWidth
                canvas.drawPath(tailPath, tailStrokePaint)
                if (!isOutline) {
                    detailPaint.style = Paint.Style.FILL
                    detailPaint.color = bellyColorFor(bodyColor)
                    canvas.drawCircle(engine.tailX[7], engine.tailY[7], 3.1f, detailPaint)
                    detailPaint.color = spotColorFor(bodyColor)
                    canvas.drawCircle(engine.tailX[5], engine.tailY[5], 2.7f, detailPaint)
                }
            }
        }

        // 2. 4 chan (khi khong ngu tron)
        if (nap < 0.85f) {
            val legStroke = if (isOutline) (paint.strokeWidth + 6.9f) else 6.9f
            tailStrokePaint.color = paint.color
            tailStrokePaint.strokeWidth = legStroke

            val phase = engine.gaitPhase
            // Back left & right
            val backBaseX = hipX - 2f * yaw
            val backBaseY = hipY + 4f
            drawLeg(canvas, backBaseX - 5f * (1f - abs(yaw) * 0.4f), backBaseY, phase + 1.15f * Math.PI.toFloat(), stride, lift, yaw, sit, held, stretch, false, engine, isOutline = isOutline)
            drawLeg(canvas, backBaseX + 5f * (1f - abs(yaw) * 0.4f), backBaseY, phase + 0.15f * Math.PI.toFloat(), stride, lift, yaw, sit, held, stretch, false, engine, isOutline = isOutline)

            // Front left & right
            val frontBaseX = chestX + 2f * yaw
            val frontBaseY = chestY + 6f
            drawLeg(canvas, frontBaseX - 5.5f * (1f - abs(yaw) * 0.35f), frontBaseY, phase + Math.PI.toFloat(), stride, lift, yaw, sit, held, stretch, true, engine, isNear = false, isOutline = isOutline)
            drawLeg(canvas, frontBaseX + 5.5f * (1f - abs(yaw) * 0.35f), frontBaseY, phase, stride, lift, yaw, sit, held, stretch, true, engine, isNear = true, isOutline = isOutline)
        }

        // 3. Khung than (hong + nguc + bung/lung uon cong)
        tmpRect.set(hipX - hipRx, hipY - hipRy, hipX + hipRx, hipY + hipRy)
        canvas.drawOval(tmpRect, paint)

        tmpRect.set(chestX - chestRx, chestY - chestRy, chestX + chestRx, chestY + chestRy)
        canvas.drawOval(tmpRect, paint)

        // Noi mem lung va bung giua hong & nguc (khi dung thang/bi be thi dung khoi oval tron de KHONG bi xoan lo trang o nguc!)
        if (held > 0.1f || abs(chestX - hipX) < 11f) {
            val midTop = min(chestY - chestRy * 0.5f, hipY - hipRy * 0.5f)
            val midBot = max(chestY + chestRy * 0.5f, hipY + hipRy * 0.5f)
            val bodyW = max(hipRx, chestRx) * 0.96f
            tmpRect.set((hipX + chestX) * 0.5f - bodyW, midTop, (hipX + chestX) * 0.5f + bodyW, midBot)
            canvas.drawRoundRect(tmpRect, bodyW * 0.85f, bodyW * 0.85f, paint)
        } else {
            val midX = (hipX + chestX) * 0.5f
            val topY = (hipY - hipRy + chestY - chestRy) * 0.5f - engine.backArch * 10f
            val botY = (hipY + hipRy + chestY + chestRy) * 0.5f + sit * 3.5f - engine.backArch * 4.5f
            tmpPath.reset()
            tmpPath.moveTo(hipX, hipY - hipRy * 0.85f)
            tmpPath.quadTo(midX, topY, chestX, chestY - chestRy * 0.85f)
            tmpPath.lineTo(chestX, chestY + chestRy * 0.85f)
            tmpPath.quadTo(midX, botY, hipX, hipY + hipRy * 0.85f)
            tmpPath.close()
            canvas.drawPath(tmpPath, paint)
        }

        // Co meo ngan noi nguc & dau
        tmpPath.reset()
        tmpPath.moveTo(chestX - 8.5f, chestY - 2f)
        tmpPath.lineTo(headX - 8.5f, headY + 4f)
        tmpPath.lineTo(headX + 8.5f, headY + 4f)
        tmpPath.lineTo(chestX + 8.5f, chestY - 2f)
        tmpPath.close()
        canvas.drawPath(tmpPath, paint)

        // 4. Dau & doi tai co goc nghieng + giat tai doc lap
        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(Math.toDegrees(engine.headTilt.toDouble()).toFloat())

        // Tai (parallax theo headYaw)
        val hy = engine.headYaw
        val earSpread = 10.6f
        val earBaseY = -9.5f
        val bunnyHopTilt = if (species == CatPrefs.SPECIES_BUNNY && engine.gaitAmp > 0.1f) abs(sin(engine.gaitPhase * 0.72f)) * 0.42f * engine.gaitAmp else 0f
        val flatten = max(max(engine.heldBlend * 0.25f, engine.startleBlend * 0.35f), engine.tripBlend * 0.45f + engine.zoomiesBlend * 0.28f + bunnyHopTilt) + engine.napBlend * 0.18f

        // Tai trai
        val lx = -earSpread * cos(hy * 0.55f) - hy * 2.2f
        val lRot = -18f + engine.earTwitchL * 14f - flatten * 24f - hy * 8f
        drawEar(canvas, lx, earBaseY, lRot, paint, isLeft = true)

        // Tai phai
        val rx = earSpread * cos(hy * 0.55f) - hy * 2.2f
        val rRot = 18f - engine.earTwitchR * 14f + flatten * 24f - hy * 8f
        drawEar(canvas, rx, earBaseY, rRot, paint, isLeft = false)

        // Khuon mat hoi bau binh hai ma (chuan phong cach meo cute)
        val headRx = 18.2f
        val headRy = 15.2f
        tmpRect.set(-headRx, -headRy, headRx, headRy)
        canvas.drawOval(tmpRect, paint)
        tmpRect.set(-headRx * 1.03f, -1.5f, headRx * 1.03f, headRy * 0.96f)
        canvas.drawOval(tmpRect, paint)

        canvas.restore()
    }

    private fun drawEar(canvas: Canvas, cx: Float, cy: Float, angleDeg: Float, paint: Paint, isLeft: Boolean) {
        canvas.save()
        canvas.translate(cx, cy)
        when (species) {
            CatPrefs.SPECIES_BUNNY -> {
                canvas.rotate(angleDeg * 0.55f)
                tmpRect.set(-4.8f, -24.5f, 4.8f, 3.8f)
                canvas.drawOval(tmpRect, paint)
            }
            CatPrefs.SPECIES_DOG -> {
                canvas.rotate(if (isLeft) -38f else 38f)
                tmpRect.set(-5.8f, -2.5f, 5.8f, 15.5f)
                canvas.drawOval(tmpRect, paint)
            }
            else -> {
                canvas.rotate(angleDeg)
                if (isLeft) canvas.scale(-1f, 1f)
                earPath.reset()
                earPath.moveTo(-6.4f, 4.5f)
                earPath.quadTo(-4.8f, -10.5f, 0.8f, -14.2f)
                earPath.quadTo(5.6f, -10.0f, 6.4f, 4.5f)
                earPath.close()
                canvas.drawPath(earPath, paint)
            }
        }
        canvas.restore()
    }

    private fun drawLeg(
        canvas: Canvas,
        hipX: Float, hipY: Float,
        phase: Float,
        stride: Float, lift: Float,
        yaw: Float, sit: Float, held: Float, stretch: Float,
        isFront: Boolean,
        engine: CatEngine,
        isNear: Boolean = false,
        isOutline: Boolean = false
    ) {
        var px = hipX
        var py = -2.2f // cham dat

        if (held > 0.1f) {
            // Chan buong tu nhien & lac nhe de thuong
            val sway = sin(engine.totalTime * 5.8f + phase) * 2.6f * held
            val spread = if (isFront) 1.4f else 2.2f
            val sideSign = if (hipX < 0f) -1f else 1f
            px = hipX + sideSign * spread + sway
            val backLen = if (species == CatPrefs.SPECIES_BUNNY) 9.0f else 15.5f
            py = hipY + (if (isFront) 13f else backLen)
        } else if (species == CatPrefs.SPECIES_BUNNY && engine.tripBlend < 0.15f && engine.rollBlend < 0.15f) {
            // Tho: nhay lo co dong bo 2 chan truoc cung nhau, 2 chan sau ngan dap sau + khi ngoi thu tron gon!
            val dir = if (yaw >= 0f) 1f else -1f
            val hopCycle = sin(engine.gaitPhase * 0.72f)
            val hopping = engine.gaitAmp > 0.08f
            if (!isFront) {
                // Ban chan sau to det, ngan gon hon chan truoc, dap ra sau khi bat nhay
                val kick = if (hopping) max(0f, hopCycle) * 7.5f * engine.gaitAmp else 0f
                val footLift = if (hopping) max(0f, hopCycle) * 6.5f * engine.gaitAmp else 0f
                px = hipX + dir * (2.6f - kick * 0.6f)
                py = -2.6f - footLift
                if (!isOutline) {
                    detailPaint.style = Paint.Style.FILL
                    detailPaint.color = bellyColorFor(bodyColor)
                    canvas.drawOval(px - 4.4f, py - 2.3f, px + 4.4f, py + 2.3f, detailPaint)
                }
            } else {
                // 2 chan truoc nho, xep gon gan nhau duoi cam va cung dua ra truoc khi nhay!
                val reach = if (hopping) -cos(engine.gaitPhase * 0.72f) * 5.2f * engine.gaitAmp else 0f
                val footLift = if (hopping) max(0f, hopCycle) * 7.8f * engine.gaitAmp else 0f
                px = hipX + dir * (2.2f + reach)
                py = -2.2f - footLift
            }
        } else if (engine.tripBlend > 0.15f) {
            // Vap te: 2 chan truoc duoi phang ve truoc, 2 chan sau bat nhe hoi cao
            val dir = if (yaw >= 0) 1f else -1f
            if (isFront) {
                px = hipX + dir * (13f * engine.tripBlend)
                py = -2.0f
            } else {
                px = hipX - dir * (4f * engine.tripBlend)
                py = -3.5f - sin(engine.totalTime * 12f + phase) * 2.5f * engine.tripBlend
            }
        } else if (engine.rollBlend > 0.15f) {
            // Lan choi: 2 chan truoc gio len quay quay nhe trong khong khi!
            val wave = sin(engine.totalTime * 7.5f + phase)
            if (isFront) {
                px = hipX + (if (isNear) 5f else -5f) + wave * 3.5f
                py = hipY - 12.5f * engine.rollBlend + abs(wave) * 3.0f
            } else {
                px = hipX + (if (yaw >= 0) 1f else -1f) * 6f
                py = -3.2f
            }
        } else if (stretch > 0.2f && isFront) {
            px = hipX + (if (yaw >= 0) 1f else -1f) * 14f * stretch
            py = -2.2f
        } else if (sit > 0.5f && !isFront) {
            // Chan sau co lai tron gon vao hong
            px = hipX - (if (yaw >= 0) 1f else -1f) * 4f
            py = -4.2f
        } else {
            val s = sin(phase)
            val c = -cos(phase)
            // Nhan voi facingSign de khi di sang trai chan buoc dung chieu (khong bi di giat lui / moonwalk!)
            val dir = if (yaw >= 0f) 1f else -1f
            val climbingVertical = abs(engine.vy) > abs(engine.vx) * 1.15f && engine.gaitAmp > 0.1f
            val horizScale = when {
                climbingVertical -> 0.38f
                abs(yaw) < 0.25f -> 0.45f
                else -> 1f
            }
            val liftScale = if (climbingVertical) 1.28f else 1f
            px = hipX + c * stride * dir * horizScale
            py = -2.2f - max(0f, s).pow(1.1f) * lift * liftScale
        }

        // Dong tac rua mat (groom), vo nghich (play swat), hoac go go vao app (tapBlend)
        if (isFront && isNear) {
            if (engine.groomBlend > 0.05f) {
                val gWave = sin(engine.groomPhase)
                px = CatEngine.lerp(px, hipX + (if (engine.headYaw >= 0) 1f else -1f) * (8f + gWave * 2f), engine.groomBlend)
                py = CatEngine.lerp(py, -34f + abs(gWave) * 5f, engine.groomBlend)
            }
            if (engine.swatBlend > 0.05f) {
                val sWave = sin(engine.swatPhase)
                px = CatEngine.lerp(px, hipX + (if (engine.headYaw >= 0) 1f else -1f) * (16f + sWave * 6f), engine.swatBlend)
                py = CatEngine.lerp(py, -26f - sWave * 7f, engine.swatBlend)
            }
            if (engine.tapBlend > 0.05f) {
                val tWave = abs(sin(engine.swatPhase))
                val dir = if (engine.headYaw >= 0) 1f else -1f
                px = CatEngine.lerp(px, hipX + dir * (17f + tWave * 3f), engine.tapBlend)
                py = CatEngine.lerp(py, -3.5f - tWave * 11.5f, engine.tapBlend)
            }
        }

        canvas.drawLine(hipX, hipY, px, py, tailStrokePaint)
        if (!isOutline && held < 0.85f) {
            // Tat chan mau sang dong bo voi mang nguc
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = bellyColorFor(bodyColor)
            canvas.drawCircle(px, py, 2.75f, detailPaint)
        }
    }

    private fun drawFurDetails(
        canvas: Canvas,
        engine: CatEngine,
        hipX: Float, hipY: Float, hipRx: Float, hipRy: Float,
        chestX: Float, chestY: Float, chestRx: Float, chestRy: Float,
        headX: Float, headY: Float,
        yaw: Float, facingSign: Float,
        sit: Float, nap: Float, held: Float
    ) {
        val spotColor = spotColorFor(bodyColor)
        val bellyColor = bellyColorFor(bodyColor)

        detailPaint.style = Paint.Style.FILL

        // 1. Mang nguc/bung gon gang (an khi quay lung nhin vao man hinh!)
        if (nap < 0.65f && engine.backViewBlend < 0.5f) {
            val frontAlpha = ((1f - abs(yaw) * 0.65f) * 235).toInt().coerceIn(85, 235)
            detailPaint.color = bellyColor
            detailPaint.alpha = frontAlpha
            val bx = chestX + yaw * 3.8f * (1f - held * 0.8f)
            val by = chestY + 4.8f + sit * 1.4f
            val brx = chestRx * (0.36f + held * 0.14f)
            val bry = chestRy * (0.44f + sit * 0.08f)
            tmpRect.set(bx - brx, by - bry, bx + brx, by + bry)
            canvas.drawOval(tmpRect, detailPaint)
            detailPaint.alpha = 255
        }

        // 2. Dom lung & hong: CHI hien khi nhin nghieng (|yaw| > 0.32) va mo dan khi xoay thang de KHONG bao gio chong len bung!
        val sideVis = ((abs(yaw) - 0.32f) / 0.45f).coerceIn(0f, 1f) * (1f - held)
        if (sideVis > 0.08f && nap < 0.7f) {
            detailPaint.color = spotColor
            detailPaint.alpha = (sideVis * 220).toInt().coerceIn(0, 220)
            val hipSpotX = hipX - facingSign * hipRx * 0.32f
            val hipSpotY = hipY - hipRy * 0.38f
            tmpRect.set(hipSpotX - 4.8f, hipSpotY - 3.4f, hipSpotX + 4.8f, hipSpotY + 3.4f)
            canvas.drawOval(tmpRect, detailPaint)

            val span = abs(chestX - hipX)
            if (span > 16f) {
                val midSpotX = (hipX + chestX) * 0.5f
                val midSpotY = (hipY + chestY) * 0.5f - max(hipRy, chestRy) * 0.48f
                tmpRect.set(midSpotX - 3.8f, midSpotY - 2.7f, midSpotX + 3.8f, midSpotY + 2.7f)
                canvas.drawOval(tmpRect, detailPaint)
            }
            detailPaint.alpha = 255
        }

        // Khi quay lung lai nhin vao man hinh -> ve lung & gay sach se (khong ve mat truoc!)
        if (engine.backViewBlend >= 0.55f) {
            detailPaint.color = spotColor
            detailPaint.alpha = 185
            tmpRect.set(chestX - 6.5f, chestY - 2.0f, chestX + 6.5f, chestY + 6.5f)
            canvas.drawOval(tmpRect, detailPaint)
            detailPaint.alpha = 255
            return
        }

        // 3. Tai trong hong phan + soc tran nho + mui & ma hong (xoay dong bo theo dau)
        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(Math.toDegrees(engine.headTilt.toDouble()).toFloat())

        val hy = engine.headYaw
        val earSpread = 10.6f
        val earBaseY = -9.5f
        val bunnyHopTilt = if (species == CatPrefs.SPECIES_BUNNY && engine.gaitAmp > 0.1f) abs(sin(engine.gaitPhase * 0.72f)) * 0.42f * engine.gaitAmp else 0f
        val flatten = max(max(engine.heldBlend * 0.25f, engine.startleBlend * 0.35f), engine.tripBlend * 0.45f + engine.zoomiesBlend * 0.28f + bunnyHopTilt) + engine.napBlend * 0.18f

        val lx = -earSpread * cos(hy * 0.55f) - hy * 2.2f
        val lRot = -18f + engine.earTwitchL * 14f - flatten * 24f - hy * 8f
        drawEarInner(canvas, lx, earBaseY, lRot, isLeft = true)

        val rx = earSpread * cos(hy * 0.55f) - hy * 2.2f
        val rRot = 18f - engine.earTwitchR * 14f + flatten * 24f - hy * 8f
        drawEarInner(canvas, rx, earBaseY, rRot, isLeft = false)

        // Hoa tiet tran & mom / mui / luoi rieng theo tung loai!
        val faceX = hy * 5.0f + engine.lookX * 1.2f
        when (species) {
            CatPrefs.SPECIES_DOG -> {
                // Cho con: 2 cham long may Shiba + mom tron mau sang + mui den bong + luoi hong cute!
                if (abs(hy) < 0.85f) {
                    detailPaint.color = bellyColor
                    canvas.drawOval(faceX - 7.8f, -8.2f, faceX - 3.6f, -5.2f, detailPaint)
                    canvas.drawOval(faceX + 3.6f, -8.2f, faceX + 7.8f, -5.2f, detailPaint)
                }
                val muzzleY = 7.4f + engine.headPitch * 3.2f
                detailPaint.color = bellyColor
                canvas.drawOval(faceX - 8.8f, muzzleY - 4.8f, faceX + 8.8f, muzzleY + 5.2f, detailPaint)

                // Luoi hong nho khi vui / chay / nhay nhac
                if (engine.purrBlend > 0.25f || engine.gaitAmp > 0.35f || engine.danceBlend > 0.2f || engine.tapBlend > 0.2f) {
                    val pant = sin(engine.totalTime * 11f) * 0.7f
                    detailPaint.color = Color.parseColor("#FF7A94")
                    canvas.drawOval(faceX - 2.6f, muzzleY + 2.2f, faceX + 2.6f, muzzleY + 6.4f + pant, detailPaint)
                }

                // Mui cho den tron to bong
                detailPaint.color = Color.parseColor("#1B1818")
                canvas.drawOval(faceX - 3.6f, muzzleY - 3.6f, faceX + 3.6f, muzzleY + 0.6f, detailPaint)
                detailPaint.color = Color.argb(200, 255, 255, 255)
                canvas.drawCircle(faceX - 1.2f, muzzleY - 2.1f, 0.9f, detailPaint)
            }
            CatPrefs.SPECIES_BUNNY -> {
                // Tho: 2 ma phong tron tron + mui chu Y nho + ma hong
                val noseY = 6.0f + engine.headPitch * 3.2f
                detailPaint.color = bellyColor
                canvas.drawOval(faceX - 9.4f, noseY - 1.8f, faceX - 0.5f, noseY + 4.4f, detailPaint)
                canvas.drawOval(faceX + 0.5f, noseY - 1.8f, faceX + 9.4f, noseY + 4.4f, detailPaint)
                canvas.drawOval(faceX - 11.4f, noseY - 1.2f, faceX - 6.4f, noseY + 2.4f, blushPaint)
                canvas.drawOval(faceX + 6.4f, noseY - 1.2f, faceX + 11.4f, noseY + 2.4f, blushPaint)
                canvas.drawOval(faceX - 2.2f, noseY - 1.4f, faceX + 2.2f, noseY + 1.0f, nosePaint)
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = 1.1f
                detailPaint.color = Color.parseColor("#5C4850")
                canvas.drawLine(faceX, noseY + 0.8f, faceX - 2.2f, noseY + 3.0f, detailPaint)
                canvas.drawLine(faceX, noseY + 0.8f, faceX + 2.2f, noseY + 3.0f, detailPaint)
                detailPaint.style = Paint.Style.FILL
            }
            else -> {
                // Meo: 3 soc tabby nho gon o giua tran + mui hong & ma hong
                if (abs(hy) < 0.78f) {
                    detailPaint.color = spotColor
                    detailPaint.alpha = ((1f - abs(hy) * 0.6f) * 210).toInt().coerceIn(0, 210)
                    val fhX = -hy * 1.4f
                    tmpRect.set(fhX - 1.1f, -13.0f, fhX + 1.1f, -9.2f)
                    canvas.drawRoundRect(tmpRect, 1.1f, 1.1f, detailPaint)
                    tmpRect.set(fhX - 4.2f, -12.0f, fhX - 2.4f, -9.2f)
                    canvas.drawRoundRect(tmpRect, 0.9f, 0.9f, detailPaint)
                    tmpRect.set(fhX + 2.4f, -12.0f, fhX + 4.2f, -9.2f)
                    canvas.drawRoundRect(tmpRect, 0.9f, 0.9f, detailPaint)
                    detailPaint.alpha = 255
                }
                val noseY = 6.2f + engine.headPitch * 3.4f
                canvas.drawOval(faceX - 2.0f, noseY - 1.15f, faceX + 2.0f, noseY + 1.15f, nosePaint)
                canvas.drawOval(faceX - 10.2f, noseY - 0.5f, faceX - 5.8f, noseY + 2.1f, blushPaint)
                canvas.drawOval(faceX + 5.8f, noseY - 0.5f, faceX + 10.2f, noseY + 2.1f, blushPaint)
            }
        }

        canvas.restore()
    }

    private fun drawEarInner(canvas: Canvas, cx: Float, cy: Float, angleDeg: Float, isLeft: Boolean) {
        if (species == CatPrefs.SPECIES_DOG) return
        canvas.save()
        canvas.translate(cx, cy)
        if (species == CatPrefs.SPECIES_BUNNY) {
            canvas.rotate(angleDeg * 0.55f)
            tmpRect.set(-2.3f, -20.5f, 2.3f, 0.5f)
            canvas.drawOval(tmpRect, earInnerPaint)
        } else {
            canvas.rotate(angleDeg)
            if (isLeft) canvas.scale(-1f, 1f)
            earPath.reset()
            earPath.moveTo(-3.4f, 2.8f)
            earPath.quadTo(-2.4f, -6.5f, 0.5f, -9.0f)
            earPath.quadTo(3.2f, -6.2f, 3.4f, 2.8f)
            earPath.close()
            canvas.drawPath(earPath, earInnerPaint)
        }
        canvas.restore()
    }

    private fun drawAccessories(
        canvas: Canvas,
        engine: CatEngine,
        headX: Float, headY: Float,
        chestX: Float, chestY: Float
    ) {
        detailPaint.alpha = 255
        detailPaint.style = Paint.Style.FILL

        // Vong co cong om sat co + chuong vang treo co nhip dung dua that
        if (accessory == CatPrefs.ACC_COLLAR) {
            val neckX = CatEngine.lerp(chestX, headX, 0.36f)
            val neckY = CatEngine.lerp(chestY - 7.5f, headY + 11.2f, 0.48f)
            val collarHalfW = 10.6f + (1f - abs(engine.headYaw)) * 1.6f
            val curveDrop = 4.6f + abs(engine.headYaw) * 0.8f

            // Dai vong co uon cong theo hinh tru cua co
            detailPaint.style = Paint.Style.STROKE
            detailPaint.strokeCap = Paint.Cap.ROUND
            detailPaint.strokeWidth = 3.8f
            detailPaint.color = Color.parseColor("#B02525")
            tmpPath.reset()
            tmpPath.moveTo(neckX - collarHalfW, neckY - 0.8f)
            tmpPath.quadTo(neckX + engine.headYaw * 1.8f, neckY + curveDrop + 1.2f, neckX + collarHalfW, neckY - 0.8f)
            canvas.drawPath(tmpPath, detailPaint)

            detailPaint.strokeWidth = 2.8f
            detailPaint.color = Color.parseColor("#E84040")
            tmpPath.reset()
            tmpPath.moveTo(neckX - collarHalfW, neckY - 1.1f)
            tmpPath.quadTo(neckX + engine.headYaw * 1.8f, neckY + curveDrop, neckX + collarHalfW, neckY - 1.1f)
            canvas.drawPath(tmpPath, detailPaint)

            // Chuong vang treo tren khoen nho & dung dua theo toc do di chuyen
            val swing = (-engine.vx / (95f * engine.unitScale)).coerceIn(-1.4f, 1.4f) * 2.2f +
                sin(engine.gaitPhase) * 1.1f * engine.gaitAmp
            val anchorX = neckX + engine.headYaw * 4.4f
            val anchorY = neckY + curveDrop * 0.58f
            val bellX = anchorX + swing
            val bellY = anchorY + 3.8f

            // Khoen noi nho
            detailPaint.style = Paint.Style.STROKE
            detailPaint.strokeWidth = 1.1f
            detailPaint.color = Color.parseColor("#FFE066")
            canvas.drawCircle(anchorX, anchorY + 1.1f, 1.2f, detailPaint)

            // Than chuong tron 3D + ranh den + diem sang
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = Color.parseColor("#C99600")
            canvas.drawCircle(bellX, bellY + 0.3f, 3.05f, detailPaint)
            detailPaint.color = Color.parseColor("#FFD43B")
            canvas.drawCircle(bellX, bellY, 2.75f, detailPaint)
            detailPaint.color = Color.parseColor("#5C4300")
            canvas.drawCircle(bellX, bellY + 1.1f, 0.8f, detailPaint)
            detailPaint.style = Paint.Style.STROKE
            detailPaint.strokeWidth = 0.85f
            canvas.drawLine(bellX - 1.6f, bellY + 0.9f, bellX + 1.6f, bellY + 0.9f, detailPaint)
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = Color.argb(220, 255, 255, 255)
            canvas.drawCircle(bellX - 0.95f, bellY - 0.95f, 0.72f, detailPaint)
        }

        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(Math.toDegrees(engine.headTilt.toDouble()).toFloat())

        when (accessory) {
            CatPrefs.ACC_BEANIE -> {
                detailPaint.color = Color.parseColor("#E8590C")
                tmpRect.set(-15.5f, -21.5f, 15.5f, -7.2f)
                canvas.drawOval(tmpRect, detailPaint)
                detailPaint.color = Color.parseColor("#FFF4E6")
                tmpRect.set(-16.5f, -12.0f, 16.5f, -6.8f)
                canvas.drawRoundRect(tmpRect, 2.6f, 2.6f, detailPaint)
                canvas.drawCircle(0f, -23.0f, 3.4f, detailPaint)
            }
            CatPrefs.ACC_BOW -> {
                detailPaint.color = Color.parseColor("#FF6B9A")
                val bx = -10.5f
                val by = -14.2f
                canvas.drawOval(bx - 6.8f, by - 3.8f, bx - 0.5f, by + 3.8f, detailPaint)
                canvas.drawOval(bx + 0.5f, by - 3.8f, bx + 6.8f, by + 3.8f, detailPaint)
                detailPaint.color = Color.parseColor("#FFD6E4")
                canvas.drawCircle(bx, by, 2.1f, detailPaint)
            }
            CatPrefs.ACC_SUNGLASSES -> {
                detailPaint.color = Color.parseColor("#181920")
                val gx = engine.headYaw * 5.0f
                val gy = 0.6f + engine.headPitch * 3.6f
                tmpRect.set(gx - 13.5f, gy - 3.8f, gx - 1.5f, gy + 4.4f)
                canvas.drawRoundRect(tmpRect, 2.2f, 2.2f, detailPaint)
                tmpRect.set(gx + 1.5f, gy - 3.8f, gx + 13.5f, gy + 4.4f)
                canvas.drawRoundRect(tmpRect, 2.2f, 2.2f, detailPaint)
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = 2.0f
                canvas.drawLine(gx - 2.0f, gy - 1.0f, gx + 2.0f, gy - 1.0f, detailPaint)
                detailPaint.style = Paint.Style.FILL
            }
            CatPrefs.ACC_DIAMOND -> {
                // Mu kim cuong Minecraft de thuong!
                detailPaint.color = Color.parseColor("#22B8CF")
                tmpRect.set(-16.5f, -20.0f, 16.5f, -8.5f)
                canvas.drawRoundRect(tmpRect, 2.0f, 2.0f, detailPaint)
                detailPaint.color = Color.parseColor("#66D9E8")
                tmpRect.set(-13.5f, -18.5f, -4.0f, -11.0f)
                canvas.drawRect(tmpRect, detailPaint)
                detailPaint.color = Color.parseColor("#0B7285")
                tmpRect.set(-17.2f, -11.5f, 17.2f, -8.2f)
                canvas.drawRect(tmpRect, detailPaint)
            }
        }

        // Tai nghe nho tu dong hien khi meo dang lac lu theo nhac!
        if (engine.isMusicPlaying && engine.danceBlend > 0.25f) {
            detailPaint.style = Paint.Style.STROKE
            detailPaint.color = Color.parseColor("#63E6BE")
            detailPaint.strokeWidth = 2.4f
            canvas.drawArc(-19.5f, -18.5f, 19.5f, 15.5f, 195f, 150f, false, detailPaint)
            detailPaint.style = Paint.Style.FILL
            detailPaint.color = Color.parseColor("#1D202A")
            tmpRect.set(-22.2f, -5.0f, -16.2f, 6.2f)
            canvas.drawRoundRect(tmpRect, 2.8f, 2.8f, detailPaint)
            tmpRect.set(16.2f, -5.0f, 22.2f, 6.2f)
            canvas.drawRoundRect(tmpRect, 2.8f, 2.8f, detailPaint)
        }

        canvas.restore()
    }

    private fun drawEmoteBubble(canvas: Canvas, engine: CatEngine, headX: Float, headY: Float) {
        if (!engine.emotesEnabled || engine.emoteTimer <= 0f || engine.emoteText.isEmpty()) return
        val alpha = (engine.emoteTimer.coerceAtMost(0.6f) / 0.6f * 245).toInt().coerceIn(0, 245)
        val bob = sin(engine.totalTime * 6f) * 2.0f
        val bx = headX + 16f
        val by = headY - 24f + bob
        detailPaint.style = Paint.Style.FILL
        detailPaint.color = Color.argb(alpha, 255, 255, 255)
        canvas.drawCircle(bx, by, 9.2f, detailPaint)
        particlePaint.color = Color.argb(alpha, 30, 32, 42)
        particlePaint.textSize = 10.5f
        particlePaint.textAlign = Paint.Align.CENTER
        canvas.drawText(engine.emoteText, bx, by + 3.8f, particlePaint)
        particlePaint.textAlign = Paint.Align.LEFT
    }

    private fun drawEyes(canvas: Canvas, engine: CatEngine, headX: Float, headY: Float) {
        val hy = engine.headYaw
        val hp = engine.headPitch

        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(Math.toDegrees(engine.headTilt.toDouble()).toFloat())

        eyePaint.color = eyeColor
        val eyeAngles = floatArrayOf(-0.42f, 0.42f)
        val lookAngleOffset = hy * 0.62f + engine.lookX * 0.16f

        for (baseAng in eyeAngles) {
            val theta = baseAng + lookAngleOffset
            // An mat neu xoay khuat qua sau dau
            if (abs(theta) > 1.25f) continue

            val perspective = cos(theta).coerceAtLeast(0.18f)
            val ex = sin(theta) * 14.8f
            val ey = 0.6f + hp * 5.2f + engine.lookY * 2.1f
            val erx = 4.6f * perspective
            val ery = 5.0f

            if (engine.blink > 0.65f) {
                // Mat nham hinh vong cung binh yen (ngu / duoc vuot ve)
                eyePaint.style = Paint.Style.STROKE
                eyePaint.strokeWidth = 1.9f
                val arcDir = if (engine.purrBlend > 0.4f) -1f else 1f // cuoi hay ngu
                tmpPath.reset()
                tmpPath.moveTo(ex - erx * 0.9f, ey)
                tmpPath.quadTo(ex, ey + 2.8f * arcDir, ex + erx * 0.9f, ey)
                canvas.drawPath(tmpPath, eyePaint)
                eyePaint.style = Paint.Style.FILL
            } else {
                val openH = (1f - engine.blink * 0.92f).coerceAtLeast(0.15f)
                eyeRect.set(ex - erx, ey - ery * openH, ex + erx, ey + ery * openH)
                canvas.drawOval(eyeRect, eyePaint)

                // Dong tu co gian theo cam xuc
                val px = ex + engine.lookX * 1.45f * perspective
                val py = ey + engine.lookY * 1.1f
                val prx = (2.15f * engine.pupilScale * perspective).coerceAtLeast(0.8f)
                val pry = (2.85f * engine.pupilScale * openH).coerceAtLeast(0.8f)
                eyeRect.set(px - prx, py - pry, px + prx, py + pry)
                canvas.drawOval(eyeRect, pupilPaint)

                // Cham sang nho cho mat long lanh co hon
                if (openH > 0.45f) {
                    canvas.drawCircle(px - prx * 0.42f, py - pry * 0.42f, 0.95f * perspective, glintPaint)
                }
            }
        }

        canvas.restore()
    }

    private fun drawSpeechBubble(canvas: Canvas, engine: CatEngine, headX: Float, headY: Float) {
        if (!engine.emotesEnabled || engine.speechTimer <= 0f || engine.speechText.isEmpty()) return
        val alpha = (engine.speechTimer.coerceAtMost(0.6f) / 0.6f * 242).toInt().coerceIn(0, 242)
        val txt = engine.speechText
        particlePaint.textSize = 7.4f
        particlePaint.textAlign = Paint.Align.CENTER
        val textW = particlePaint.measureText(txt)
        val padX = 6.5f
        val padY = 4.5f
        val boxW = (textW + padX * 2f).coerceIn(28f, 128f)
        val boxH = 14.5f + padY
        val bob = sin(engine.totalTime * 3.8f) * 1.4f
        val cx = headX
        val cy = headY - 30.5f + bob

        tmpRect.set(cx - boxW * 0.5f, cy - boxH * 0.5f, cx + boxW * 0.5f, cy + boxH * 0.5f)
        detailPaint.style = Paint.Style.FILL
        detailPaint.color = Color.argb(alpha, 24, 27, 38)
        canvas.drawRoundRect(tmpRect, 7.2f, 7.2f, detailPaint)

        detailPaint.style = Paint.Style.STROKE
        detailPaint.strokeWidth = 1.0f
        detailPaint.color = Color.argb(alpha, 99, 230, 190)
        canvas.drawRoundRect(tmpRect, 7.2f, 7.2f, detailPaint)
        detailPaint.style = Paint.Style.FILL

        particlePaint.color = Color.argb(alpha, 245, 247, 252)
        canvas.drawText(txt, cx, cy + 2.6f, particlePaint)
        particlePaint.textAlign = Paint.Align.LEFT
    }

    private fun drawParticles(canvas: Canvas, engine: CatEngine) {
        for (p in engine.particles) {
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = (sin(t * Math.PI.toFloat()) * 230).toInt().coerceIn(0, 255)
            when (p.type) {
                0 -> {
                    particlePaint.color = Color.argb(alpha, 255, 240, 175)
                    particlePaint.textSize = 9f + t * 5f
                    canvas.drawText("z", p.x, p.y, particlePaint)
                }
                1 -> {
                    particlePaint.color = Color.argb(alpha, 255, 118, 138)
                    val s = 3.2f + (1f - t) * 1.5f
                    tmpPath.reset()
                    tmpPath.moveTo(p.x, p.y + s * 0.6f)
                    tmpPath.cubicTo(p.x - s * 1.3f, p.y - s * 0.4f, p.x - s * 0.4f, p.y - s * 1.5f, p.x, p.y - s * 0.5f)
                    tmpPath.cubicTo(p.x + s * 0.4f, p.y - s * 1.5f, p.x + s * 1.3f, p.y - s * 0.4f, p.x, p.y + s * 0.6f)
                    canvas.drawPath(tmpPath, particlePaint)
                }
                2 -> {
                    particlePaint.color = Color.argb(alpha, 255, 224, 102)
                    canvas.drawCircle(p.x, p.y, (2.2f * (1f - t)).coerceAtLeast(0.5f), particlePaint)
                }
            }
        }
    }
}
