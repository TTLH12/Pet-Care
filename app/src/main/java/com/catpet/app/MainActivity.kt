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

    companion object {
        private const val REQ_PICK_BG = 301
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
                CatPrefs.setEyeColor(this, color)
                catPreview.refreshSettings()
                highlightSelections()
            }
        }

        catColorButtons.forEach { (btn, color) ->
            btn.setOnClickListener {
                CatPrefs.setCatColor(this, color)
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

        highlightSelections()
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
        val currentEye = CatPrefs.getEyeColor(this)
        eyeButtons.forEach { (btn, color) ->
            btn.setBackgroundResource(if (color == currentEye) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        val currentCat = CatPrefs.getCatColor(this)
        catColorButtons.forEach { (btn, color) ->
            btn.setBackgroundResource(if (color == currentCat) R.drawable.bg_chip_active else R.drawable.bg_chip)
        }
        val currentTheme = CatPrefs.getTheme(this)
        themeButtons.forEach { (btn, theme) ->
            btn.setBackgroundResource(if (theme == currentTheme) R.drawable.bg_chip_active else R.drawable.bg_chip)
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
