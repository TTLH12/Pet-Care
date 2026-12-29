package com.catpet.app

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var catPreview: CatPreviewView
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var btnToggleOverlay: Button
    private lateinit var btnSetWallpaper: Button
    private lateinit var swInteractive: Switch
    private lateinit var swYarn: Switch
    private lateinit var tvSizeLabel: TextView
    private lateinit var sbSize: SeekBar
    private lateinit var tvSpeedLabel: TextView
    private lateinit var sbSpeed: SeekBar

    private lateinit var eyeButtons: List<Pair<Button, Int>>
    private lateinit var catColorButtons: List<Pair<Button, Int>>
    private lateinit var themeButtons: List<Pair<Button, WallpaperTheme>>
    private lateinit var btnPickBg: Button
    private lateinit var swPlatformClimb: Switch
    private lateinit var tvAccessibilityStatus: TextView
    private lateinit var btnGrantAccessibility: Button
    private lateinit var swLockPeek: Switch
    private lateinit var swLockPeekFast: Switch
    private lateinit var btnTestPeek: Button
    private lateinit var tvCareHeader: TextView
    private lateinit var tvCareStats: TextView
    private lateinit var btnFeedFish: Button
    private lateinit var btnGiveMilk: Button
    private lateinit var btnPetNow: Button
    private lateinit var btnCountOne: Button
    private lateinit var btnCountTwo: Button
    private lateinit var btnEditPet1: Button
    private lateinit var btnEditPet2: Button
    private var editingPet = 1
    private lateinit var speciesButtons: List<Pair<Button, String>>
    private lateinit var layoutRobloxCustomizer: android.view.View
    private lateinit var rbxSkinButtons: List<Pair<Button, Int>>
    private lateinit var rbxShirtButtons: List<Pair<Button, Int>>
    private lateinit var rbxPantsButtons: List<Pair<Button, Int>>
    private lateinit var rbxHairButtons: List<Pair<Button, String>>
    private lateinit var rbxFaceButtons: List<Pair<Button, String>>
    private lateinit var accButtons: List<Pair<Button, String>>
    private lateinit var swMusicDance: Switch
    private lateinit var swCareEnabled: Switch
    private lateinit var swNotifReact: Switch
    private lateinit var swBatterySync: Switch
    private lateinit var swReminder: Switch
    private lateinit var swEmotes: Switch
    private lateinit var swScreenAware: Switch
    private lateinit var swCalmTyping: Switch
    private lateinit var swRealMischief: Switch
    private lateinit var btnTestMischief: Button
    private lateinit var swCameraGesture: Switch
    private lateinit var swAutoExplore: Switch
    private lateinit var swAutoUpdate: Switch
    private lateinit var btnCheckUpdate: Button
    private lateinit var btnToggleAi: Button
    private lateinit var layoutAiControls: android.view.View
    private lateinit var etGeminiKey: EditText
    private lateinit var btnSaveKey: Button
    private lateinit var etChatInput: EditText
    private lateinit var btnSendChat: Button
    private lateinit var tvChatReply: TextView

    companion object {
        private const val REQ_PICK_BG = 301
        private const val REQ_CAMERA = 302
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        catPreview = findViewById(R.id.catPreview)
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        btnToggleOverlay = findViewById(R.id.btnToggleOverlay)
        btnSetWallpaper = findViewById(R.id.btnSetWallpaper)
        swInteractive = findViewById(R.id.swInteractive)
        swYarn = findViewById(R.id.swYarn)
        tvSizeLabel = findViewById(R.id.tvSizeLabel)
        sbSize = findViewById(R.id.sbSize)
        tvSpeedLabel = findViewById(R.id.tvSpeedLabel)
        sbSpeed = findViewById(R.id.sbSpeed)

        eyeButtons = listOf(
            findViewById<Button>(R.id.btnEyeGold) to CatPrefs.COLOR_GOLD,
            findViewById<Button>(R.id.btnEyeMint) to CatPrefs.COLOR_MINT,
            findViewById<Button>(R.id.btnEyeAmber) to CatPrefs.COLOR_AMBER,
            findViewById<Button>(R.id.btnEyeBlue) to CatPrefs.COLOR_BLUE
        )

        catColorButtons = listOf(
            findViewById<Button>(R.id.btnCatBlack) to CatPrefs.CAT_BLACK,
            findViewById<Button>(R.id.btnCatOrange) to CatPrefs.CAT_ORANGE,
            findViewById<Button>(R.id.btnCatCream) to CatPrefs.CAT_CREAM,
            findViewById<Button>(R.id.btnCatGray) to CatPrefs.CAT_GRAY,
            findViewById<Button>(R.id.btnCatPink) to CatPrefs.CAT_PINK
        )

        themeButtons = listOf(
            findViewById<Button>(R.id.btnThemeNight) to WallpaperTheme.NIGHT,
            findViewById<Button>(R.id.btnThemeOled) to WallpaperTheme.OLED,
            findViewById<Button>(R.id.btnThemeCream) to WallpaperTheme.CREAM,
            findViewById<Button>(R.id.btnThemeCustom) to WallpaperTheme.CUSTOM
        )
        btnPickBg = findViewById(R.id.btnPickBg)
        swPlatformClimb = findViewById(R.id.swPlatformClimb)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        btnGrantAccessibility = findViewById(R.id.btnGrantAccessibility)
        swLockPeek = findViewById(R.id.swLockPeek)
        swLockPeekFast = findViewById(R.id.swLockPeekFast)
        btnTestPeek = findViewById(R.id.btnTestPeek)
        tvCareHeader = findViewById(R.id.tvCareHeader)
        tvCareStats = findViewById(R.id.tvCareStats)
        btnFeedFish = findViewById(R.id.btnFeedFish)
        btnGiveMilk = findViewById(R.id.btnGiveMilk)
        btnPetNow = findViewById(R.id.btnPetNow)
        btnCountOne = findViewById(R.id.btnCountOne)
        btnCountTwo = findViewById(R.id.btnCountTwo)
        btnEditPet1 = findViewById(R.id.btnEditPet1)
        btnEditPet2 = findViewById(R.id.btnEditPet2)
        speciesButtons = listOf(
            findViewById<Button>(R.id.btnSpeciesCat) to CatPrefs.SPECIES_CAT,
            findViewById<Button>(R.id.btnSpeciesDog) to CatPrefs.SPECIES_DOG,
            findViewById<Button>(R.id.btnSpeciesBunny) to CatPrefs.SPECIES_BUNNY,
            findViewById<Button>(R.id.btnSpeciesBean) to CatPrefs.SPECIES_BEAN,
            findViewById<Button>(R.id.btnSpeciesRobloxCustom) to CatPrefs.SPECIES_ROBLOX_CUSTOM
        )
        layoutRobloxCustomizer = findViewById(R.id.layoutRobloxCustomizer)
        rbxSkinButtons = listOf(
            findViewById<Button>(R.id.btnRbxSkinYellow) to CatPrefs.RBX_SKIN_YELLOW,
            findViewById<Button>(R.id.btnRbxSkinLight) to CatPrefs.RBX_SKIN_LIGHT,
            findViewById<Button>(R.id.btnRbxSkinTan) to CatPrefs.RBX_SKIN_TAN,
            findViewById<Button>(R.id.btnRbxSkinGreen) to CatPrefs.RBX_SKIN_GREEN,
            findViewById<Button>(R.id.btnRbxSkinBlue) to CatPrefs.RBX_SKIN_BLUE
        )
        rbxShirtButtons = listOf(
            findViewById<Button>(R.id.btnRbxShirtBlue) to CatPrefs.RBX_SHIRT_BLUE,
            findViewById<Button>(R.id.btnRbxShirtRed) to CatPrefs.RBX_SHIRT_RED,
            findViewById<Button>(R.id.btnRbxShirtBlack) to CatPrefs.RBX_SHIRT_BLACK,
            findViewById<Button>(R.id.btnRbxShirtGreen) to CatPrefs.RBX_SHIRT_GREEN,
            findViewById<Button>(R.id.btnRbxShirtPurple) to CatPrefs.RBX_SHIRT_PURPLE
        )
        rbxPantsButtons = listOf(
            findViewById<Button>(R.id.btnRbxPantsJeans) to CatPrefs.RBX_PANTS_JEANS,
            findViewById<Button>(R.id.btnRbxPantsBlack) to CatPrefs.RBX_PANTS_BLACK,
            findViewById<Button>(R.id.btnRbxPantsKhaki) to CatPrefs.RBX_PANTS_KHAKI,
            findViewById<Button>(R.id.btnRbxPantsNavy) to CatPrefs.RBX_PANTS_NAVY,
            findViewById<Button>(R.id.btnRbxPantsOlive) to CatPrefs.RBX_PANTS_OLIVE
        )
        rbxHairButtons = listOf(
            findViewById<Button>(R.id.btnRbxHairNone) to CatPrefs.RBX_HAIR_NONE,
            findViewById<Button>(R.id.btnRbxHairBacon) to CatPrefs.RBX_HAIR_BACON,
            findViewById<Button>(R.id.btnRbxHairSpiky) to CatPrefs.RBX_HAIR_SPIKY,
            findViewById<Button>(R.id.btnRbxHairCap) to CatPrefs.RBX_HAIR_CAP,
            findViewById<Button>(R.id.btnRbxHairHoodie) to CatPrefs.RBX_HAIR_HOODIE
        )
        rbxFaceButtons = listOf(
            findViewById<Button>(R.id.btnRbxFaceSmile) to CatPrefs.RBX_FACE_SMILE,
            findViewById<Button>(R.id.btnRbxFaceCool) to CatPrefs.RBX_FACE_COOL,
            findViewById<Button>(R.id.btnRbxFaceWink) to CatPrefs.RBX_FACE_WINK,
            findViewById<Button>(R.id.btnRbxFaceSilly) to CatPrefs.RBX_FACE_SILLY
        )
        accButtons = listOf(
            findViewById<Button>(R.id.btnAccNone) to CatPrefs.ACC_NONE,
            findViewById<Button>(R.id.btnAccBeanie) to CatPrefs.ACC_BEANIE,
            findViewById<Button>(R.id.btnAccBow) to CatPrefs.ACC_BOW,
            findViewById<Button>(R.id.btnAccGlasses) to CatPrefs.ACC_SUNGLASSES,
            findViewById<Button>(R.id.btnAccDiamond) to CatPrefs.ACC_DIAMOND,
            findViewById<Button>(R.id.btnAccCollar) to CatPrefs.ACC_COLLAR
        )
        swMusicDance = findViewById(R.id.swMusicDance)
        swCareEnabled = findViewById(R.id.swCareEnabled)
        swNotifReact = findViewById(R.id.swNotifReact)
        swBatterySync = findViewById(R.id.swBatterySync)
        swReminder = findViewById(R.id.swReminder)
        swEmotes = findViewById(R.id.swEmotes)
        swScreenAware = findViewById(R.id.swScreenAware)
        swCalmTyping = findViewById(R.id.swCalmTyping)
        swRealMischief = findViewById(R.id.swRealMischief)
        btnTestMischief = findViewById(R.id.btnTestMischief)
        swCameraGesture = findViewById(R.id.swCameraGesture)
        swAutoExplore = findViewById(R.id.swAutoExplore)
        swAutoUpdate = findViewById(R.id.swAutoUpdate)
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate)
        btnToggleAi = findViewById(R.id.btnToggleAi)
        layoutAiControls = findViewById(R.id.layoutAiControls)
        etGeminiKey = findViewById(R.id.etGeminiKey)
        btnSaveKey = findViewById(R.id.btnSaveKey)
        etChatInput = findViewById(R.id.etChatInput)
        btnSendChat = findViewById(R.id.btnSendChat)
        tvChatReply = findViewById(R.id.tvChatReply)

        setupControls()
    }

    override fun onResume() {
        super.onResume()
        refreshUiStatus()
        catPreview.refreshSettings()
    }

    private fun setupControls() {
        btnGrantPermission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Đã cấp quyền hiển thị trên ứng dụng khác!", Toast.LENGTH_SHORT).show()
            }
        }

        btnToggleOverlay.setOnClickListener {
            if (CatPrefs.isOverlayRunning(this)) {
                stopService(Intent(this, CatOverlayService::class.java).apply { action = CatOverlayService.ACTION_STOP })
                CatPrefs.setOverlayRunning(this, false)
                refreshUiStatus()
                return@setOnClickListener
            }

            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Hãy cấp quyền hiển thị trên app khác trước nhé!", Toast.LENGTH_LONG).show()
                btnGrantPermission.performClick()
                return@setOnClickListener
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 200)
            }

            startOverlayService()
        }

        btnSetWallpaper.setOnClickListener {
            val component = ComponentName(this, CatWallpaperService::class.java)
            try {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
                }
                startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                try {
                    startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                } catch (_: Exception) {
                    Toast.makeText(this, "Máy này không mở nhanh được trình chọn Hình nền động. Vào Cài đặt → Hình nền để chọn Mèo Sticker.", Toast.LENGTH_LONG).show()
                }
            }
        }

        swInteractive.isChecked = CatPrefs.isInteractive(this)
        swInteractive.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setInteractive(this, isChecked)
        }

        swYarn.isChecked = CatPrefs.showYarn(this)
        swYarn.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setShowYarn(this, isChecked)
        }

        val scalePct = (CatPrefs.getScale(this) * 100f).toInt()
        sbSize.progress = (scalePct - 60).coerceIn(0, 100)
        tvSizeLabel.text = "Kích thước mèo: $scalePct%"
        sbSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = 60 + progress
                tvSizeLabel.text = "Kích thước mèo: $pct%"
                CatPrefs.setScale(this@MainActivity, pct / 100f)
                catPreview.refreshSettings()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val speedPct = (CatPrefs.getSpeed(this) * 100f).toInt()
        sbSpeed.progress = ((speedPct - 40) * 100 / 140).coerceIn(0, 100)
        tvSpeedLabel.text = "Tốc độ lang thang: $speedPct%"
        sbSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = 40 + (progress * 140 / 100)
                tvSpeedLabel.text = "Tốc độ lang thang: $pct%"
                CatPrefs.setSpeed(this@MainActivity, pct / 100f)
                catPreview.refreshSettings()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        eyeButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                if (editingPet == 2) CatPrefs.setEyeColor2(this, color) else CatPrefs.setEyeColor(this, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }

        catColorButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                if (editingPet == 2) CatPrefs.setCatColor2(this, color) else CatPrefs.setCatColor(this, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }

        themeButtons.forEach { (btn, theme) ->
            btn.setOnClickListener {
                if (theme == WallpaperTheme.CUSTOM && !CatPrefs.hasCustomBg(this)) {
                    openImagePicker()
                    return@setOnClickListener
                }
                CatPrefs.setTheme(this, theme)
                highlightSelections()
            }
        }

        btnPickBg.setOnClickListener { openImagePicker() }

        swPlatformClimb.isChecked = CatPrefs.isPlatformClimbEnabled(this)
        swPlatformClimb.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setPlatformClimbEnabled(this, isChecked)
            if (!isChecked) PlatformStore.clear()
        }

        btnGrantAccessibility.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Vào Cài đặt → Trợ năng → Ứng dụng đã cài → Mèo Sticker.", Toast.LENGTH_LONG).show()
            }
        }

        swLockPeek.isChecked = CatPrefs.isLockPeekEnabled(this)
        swLockPeek.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setLockPeekEnabled(this, isChecked)
        }

        swLockPeekFast.isChecked = CatPrefs.isLockPeekFast(this)
        swLockPeekFast.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setLockPeekFast(this, isChecked)
        }

        btnTestPeek.setOnClickListener {
            startActivity(Intent(this, CatPeekActivity::class.java))
        }

        btnFeedFish.setOnClickListener {
            CatPrefs.saveStats(this, CatPrefs.getHunger(this) + 25, CatPrefs.getHappiness(this) + 10, CatPrefs.getEnergy(this) + 5)
            catPreview.engine.showEmote("🐟", 2.0f)
            catPreview.engine.tapCat()
            refreshCareUi()
            CatMoodWidget.refreshAll(this)
        }
        btnGiveMilk.setOnClickListener {
            CatPrefs.saveStats(this, CatPrefs.getHunger(this) + 15, CatPrefs.getHappiness(this) + 8, CatPrefs.getEnergy(this) + 20)
            catPreview.engine.showEmote("🥛", 2.0f)
            catPreview.engine.petCat()
            refreshCareUi()
            CatMoodWidget.refreshAll(this)
        }
        btnPetNow.setOnClickListener {
            CatPrefs.saveStats(this, CatPrefs.getHunger(this), CatPrefs.getHappiness(this) + 18, CatPrefs.getEnergy(this) + 5)
            catPreview.engine.petCat()
            refreshCareUi()
            CatMoodWidget.refreshAll(this)
        }

        btnCountOne.setOnClickListener {
            CatPrefs.setPetCount(this, 1)
            highlightSelections()
        }
        btnCountTwo.setOnClickListener {
            CatPrefs.setPetCount(this, 2)
            highlightSelections()
        }

        btnCountOne.setOnClickListener {
            CatPrefs.setPetCount(this, 1)
            highlightSelections()
        }
        btnCountTwo.setOnClickListener {
            CatPrefs.setPetCount(this, 2)
            highlightSelections()
        }
        btnEditPet1.setOnClickListener {
            editingPet = 1
            catPreview.editingPetIndex = 1
            catPreview.refreshSettings()
            highlightSelections()
        }
        btnEditPet2.setOnClickListener {
            editingPet = 2
            catPreview.editingPetIndex = 2
            catPreview.refreshSettings()
            highlightSelections()
        }

        speciesButtons.forEach { (btn, sp) ->
            btn.setOnClickListener {
                if (editingPet == 2) CatPrefs.setSpecies2(this, sp) else CatPrefs.setSpecies(this, sp)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        rbxSkinButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                CatPrefs.setRbxSkin(this, editingPet, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        rbxShirtButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                CatPrefs.setRbxShirt(this, editingPet, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        rbxPantsButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                CatPrefs.setRbxPants(this, editingPet, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        rbxHairButtons.forEach { (btn, hair) ->
            btn.setOnClickListener {
                CatPrefs.setRbxHair(this, editingPet, hair)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        rbxFaceButtons.forEach { (btn, face) ->
            btn.setOnClickListener {
                CatPrefs.setRbxFace(this, editingPet, face)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }
        accButtons.forEach { (btn, acc) ->
            btn.setOnClickListener {
                if (editingPet == 2) CatPrefs.setAccessory2(this, acc) else CatPrefs.setAccessory(this, acc)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }

        swMusicDance.isChecked = CatPrefs.isMusicDanceEnabled(this)
        swMusicDance.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setMusicDanceEnabled(this, isChecked) }
        swCareEnabled.isChecked = CatPrefs.isCareEnabled(this)
        swCareEnabled.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setCareEnabled(this, isChecked) }
        swNotifReact.isChecked = CatPrefs.isNotifReactEnabled(this)
        swNotifReact.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setNotifReactEnabled(this, isChecked) }
        swBatterySync.isChecked = CatPrefs.isBatterySyncEnabled(this)
        swBatterySync.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setBatterySyncEnabled(this, isChecked) }
        swReminder.isChecked = CatPrefs.isReminderEnabled(this)
        swReminder.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setReminderEnabled(this, isChecked) }
        swEmotes.isChecked = CatPrefs.isEmotesEnabled(this)
        swEmotes.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setEmotesEnabled(this, isChecked)
            catPreview.refreshSettings()
        }
        swScreenAware.isChecked = CatPrefs.isScreenAwareEnabled(this)
        swScreenAware.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setScreenAwareEnabled(this, isChecked)
        }
        swCalmTyping.isChecked = CatPrefs.isCalmWhenTypingEnabled(this)
        swCalmTyping.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setCalmWhenTypingEnabled(this, isChecked)
        }
        swRealMischief.isChecked = CatPrefs.isRealMischiefEnabled(this)
        swRealMischief.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setRealMischiefEnabled(this, isChecked)
            if (isChecked) {
                Toast.makeText(this, "Đã bật Phá bĩnh thật! Nhớ bật lại Trợ năng nếu hệ thống yêu cầu quyền cử chỉ.", Toast.LENGTH_LONG).show()
            }
        }
        btnTestMischief.setOnClickListener {
            if (!PlatformStore.serviceConnected) {
                Toast.makeText(this, "Hãy bật Trợ năng cho Pets-Care trước nhé!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val eng = PlatformStore.sharedEngine
            if (eng == null) {
                Toast.makeText(this, "Hãy bật mèo trên màn hình trước nhé!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            CatPrefs.setRealMischiefEnabled(this, true)
            swRealMischief.isChecked = true
            // Ve man hinh chinh roi 2 giay sau cho be chay ra day man hinh that luon!
            val home = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(home)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val w = eng.worldW
                val h = eng.worldH
                val target = MischiefTarget(w * 0.78f, h * 0.52f, w * 0.24f, h * 0.52f, "scroll")
                eng.startApproachMischief(target)
            }, 1800L)
        }
        swCameraGesture.isChecked = CatPrefs.isCameraGestureEnabled(this)
        swCameraGesture.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    swCameraGesture.isChecked = false
                    requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
                    return@setOnCheckedChangeListener
                }
                CatPrefs.setCameraGestureEnabled(this, true)
                Toast.makeText(this, "Đã bật điều khiển bằng cử chỉ Camera! Hãy phất tay lên/xuống/trái/phải trước camera trước.", Toast.LENGTH_LONG).show()
            } else {
                CatPrefs.setCameraGestureEnabled(this, false)
            }
        }
        swAutoExplore.isChecked = CatPrefs.isAutoExploreEnabled(this)
        swAutoExplore.setOnCheckedChangeListener { _, isChecked ->
            CatPrefs.setAutoExploreEnabled(this, isChecked)
            if (isChecked) {
                Toast.makeText(this, "Bé sẽ tự leo lên biểu tượng & khám phá trên màn hình (không tự ý mở app)!", Toast.LENGTH_LONG).show()
            }
        }
        swAutoUpdate.isChecked = CatPrefs.isAutoUpdateEnabled(this)
        swAutoUpdate.setOnCheckedChangeListener { _, isChecked -> CatPrefs.setAutoUpdateEnabled(this, isChecked) }
        btnCheckUpdate.setOnClickListener { checkForUpdates(silent = false) }

        btnToggleAi.setOnClickListener {
            val next = !CatPrefs.isAiEnabled(this)
            CatPrefs.setAiEnabled(this, next)
            if (!next) {
                PlatformStore.sharedEngine?.speechTimer = 0f
                PlatformStore.sharedEngine2?.speechTimer = 0f
            }
            refreshAiUi()
        }
        refreshAiUi()

        etGeminiKey.setText(CatPrefs.getGeminiApiKey(this))
        btnSaveKey.setOnClickListener {
            CatPrefs.setGeminiApiKey(this, etGeminiKey.text.toString())
            Toast.makeText(this, "Đã lưu Gemini API Key!", Toast.LENGTH_SHORT).show()
        }

        btnSendChat.setOnClickListener {
            val msg = etChatInput.text.toString().trim()
            if (msg.isEmpty()) return@setOnClickListener
            etChatInput.setText("")
            tvChatReply.text = "Bé đang suy nghĩ..."
            val sp = if (editingPet == 2) CatPrefs.getSpecies2(this) else CatPrefs.getSpecies(this)
            GeminiPetBrain.chatWithPetAsync(this, msg, sp) { reply ->
                tvChatReply.text = reply
                catPreview.engine.saySpeech(reply, 4.8f)
                catPreview.engine.petCat()
                PlatformStore.sharedEngine?.saySpeech(reply, 4.8f)
            }
        }

        if (CatPrefs.isAutoUpdateEnabled(this)) {
            checkForUpdates(silent = true)
        }

        refreshCareUi()
        highlightSelections()
    }

    private fun refreshAiUi() {
        val on = CatPrefs.isAiEnabled(this)
        layoutAiControls.visibility = if (on) android.view.View.VISIBLE else android.view.View.GONE
        if (on) {
            btnToggleAi.text = "AI đang BẬT — Bấm để tắt"
            btnToggleAi.setBackgroundResource(R.drawable.bg_btn_primary)
            btnToggleAi.setTextColor(0xFF121318.toInt())
        } else {
            btnToggleAi.text = "AI đang TẮT — Bấm để bật"
            btnToggleAi.setBackgroundResource(R.drawable.bg_btn_secondary)
            btnToggleAi.setTextColor(0xFFFFFFFF.toInt())
        }
    }

    private fun refreshCareUi() {
        CatPrefs.decayStatsIfNeeded(this)
        tvCareHeader.text = "Chăm sóc thú cưng • Ngày ${CatPrefs.getCareDays(this)}"
        tvCareStats.text = "No: ${CatPrefs.getHunger(this)}%  •  Vui: ${CatPrefs.getHappiness(this)}%  •  Năng lượng: ${CatPrefs.getEnergy(this)}%"
    }

    private fun checkForUpdates(silent: Boolean) {
        if (!silent) Toast.makeText(this, "Đang kiểm tra cập nhật...", Toast.LENGTH_SHORT).show()
        val curVer = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        UpdateChecker.checkAsync(curVer) { res ->
            if (res.hasUpdate) {
                Toast.makeText(this, "Có bản mới ${res.latestTag}! Đang mở GitHub Releases...", Toast.LENGTH_LONG).show()
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.url)))
                } catch (_: Exception) {
                }
            } else if (!silent) {
                val msg = if (res.error != null) "Chưa kiểm tra được: ${res.error}" else "Bạn đang dùng bản mới nhất ($curVer)!"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_PICK_BG)
        } catch (_: Exception) {
            Toast.makeText(this, "Không mở được bộ chọn ảnh trên máy này.", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_BG && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val outFile = CatPrefs.getCustomBgFile(this)
                contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                CatPrefs.bumpCustomBgVersion(this)
                CatPrefs.setTheme(this, WallpaperTheme.CUSTOM)
                highlightSelections()
                Toast.makeText(this, "Đã lưu ảnh nền riêng! Hãy đặt lại Hình nền động nếu chưa đặt.", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Không lưu được ảnh này, thử ảnh khác nhé!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 200 && Settings.canDrawOverlays(this) && !CatPrefs.isOverlayRunning(this)) {
            startOverlayService()
        } else if (requestCode == REQ_CAMERA) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                CatPrefs.setCameraGestureEnabled(this, true)
                swCameraGesture.isChecked = true
                Toast.makeText(this, "Đã cấp quyền Camera & bật điều khiển bằng cử chỉ tay!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Cần cấp quyền Camera trước để nhận diện cử chỉ tay.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startOverlayService() {
        val intent = Intent(this, CatOverlayService::class.java)
        startForegroundService(intent)
        CatPrefs.setOverlayRunning(this, true)
        refreshUiStatus()
        Toast.makeText(this, "Đã thả mèo lên màn hình!", Toast.LENGTH_SHORT).show()
    }

    private fun highlightSelections() {
        btnEditPet1.setBackgroundResource(if (editingPet == 1) R.drawable.bg_chip_active else R.drawable.bg_chip)
        btnEditPet2.setBackgroundResource(if (editingPet == 2) R.drawable.bg_chip_active else R.drawable.bg_chip)
        val currentEye = if (editingPet == 2) CatPrefs.getEyeColor2(this) else CatPrefs.getEyeColor(this)
        eyeButtons.forEach { (btn, color) ->
            btn.setBackgroundResource(if (color == currentEye) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        val currentCat = if (editingPet == 2) CatPrefs.getCatColor2(this) else CatPrefs.getCatColor(this)
        catColorButtons.forEach { (btn, color) ->
            btn.setBackgroundResource(if (color == currentCat) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        val currentTheme = CatPrefs.getTheme(this)
        themeButtons.forEach { (btn, theme) ->
            btn.setBackgroundResource(if (theme == currentTheme) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        val currentCount = CatPrefs.getPetCount(this)
        btnCountOne.setBackgroundResource(if (currentCount == 1) R.drawable.bg_chip_active else R.drawable.bg_chip)
        btnCountTwo.setBackgroundResource(if (currentCount == 2) R.drawable.bg_chip_active else R.drawable.bg_chip)
        val currentSpecies = if (editingPet == 2) CatPrefs.getSpecies2(this) else CatPrefs.getSpecies(this)
        speciesButtons.forEach { (btn, sp) ->
            btn.setBackgroundResource(if (sp == currentSpecies) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        layoutRobloxCustomizer.visibility = if (currentSpecies == CatPrefs.SPECIES_ROBLOX_CUSTOM) android.view.View.VISIBLE else android.view.View.GONE
        val curSkin = CatPrefs.getRbxSkin(this, editingPet)
        rbxSkinButtons.forEach { (btn, c) -> btn.setBackgroundResource(if (c == curSkin) R.drawable.bg_chip_active else R.drawable.bg_chip) }
        val curShirt = CatPrefs.getRbxShirt(this, editingPet)
        rbxShirtButtons.forEach { (btn, c) -> btn.setBackgroundResource(if (c == curShirt) R.drawable.bg_chip_active else R.drawable.bg_chip) }
        val curPants = CatPrefs.getRbxPants(this, editingPet)
        rbxPantsButtons.forEach { (btn, c) -> btn.setBackgroundResource(if (c == curPants) R.drawable.bg_chip_active else R.drawable.bg_chip) }
        val curHair = CatPrefs.getRbxHair(this, editingPet)
        rbxHairButtons.forEach { (btn, h) -> btn.setBackgroundResource(if (h == curHair) R.drawable.bg_chip_active else R.drawable.bg_chip) }
        val curFace = CatPrefs.getRbxFace(this, editingPet)
        rbxFaceButtons.forEach { (btn, f) -> btn.setBackgroundResource(if (f == curFace) R.drawable.bg_chip_active else R.drawable.bg_chip) }
        val currentAcc = if (editingPet == 2) CatPrefs.getAccessory2(this) else CatPrefs.getAccessory(this)
        accButtons.forEach { (btn, acc) ->
            btn.setBackgroundResource(if (acc == currentAcc) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
    }

    private fun refreshUiStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        if (hasOverlay) {
            tvPermissionStatus.text = "Quyền hiển thị trên app khác: Đã sẵn sàng"
            tvPermissionStatus.setTextColor(CatPrefs.COLOR_MINT)
            btnGrantPermission.alpha = 0.65f
        } else {
            tvPermissionStatus.text = "Quyền hiển thị trên app khác: Chưa cấp"
            tvPermissionStatus.setTextColor(CatPrefs.COLOR_GOLD)
            btnGrantPermission.alpha = 1f
        }

        val running = CatPrefs.isOverlayRunning(this)
        if (running) {
            btnToggleOverlay.text = "Tắt mèo trên màn hình"
            btnToggleOverlay.setBackgroundResource(R.drawable.bg_btn_danger)
            btnToggleOverlay.setTextColor(0xFFFFB4BE.toInt())
        } else {
            btnToggleOverlay.text = "2. Bật mèo đi tự do trên màn hình"
            btnToggleOverlay.setBackgroundResource(R.drawable.bg_btn_primary)
            btnToggleOverlay.setTextColor(0xFF121318.toInt())
        }

        val accOn = CatPlatformAccessibilityService.isEnabledInSettings(this)
        if (accOn) {
            tvAccessibilityStatus.text = "Trợ năng: Đã bật (đang nhận diện thông báo)"
            tvAccessibilityStatus.setTextColor(CatPrefs.COLOR_MINT)
            btnGrantAccessibility.alpha = 0.65f
        } else {
            tvAccessibilityStatus.text = "Trợ năng: Chưa bật"
            tvAccessibilityStatus.setTextColor(CatPrefs.COLOR_GOLD)
            btnGrantAccessibility.alpha = 1f
        }
    }
}
