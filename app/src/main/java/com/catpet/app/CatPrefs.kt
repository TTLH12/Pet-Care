package com.catpet.app

import android.content.Context
import android.graphics.Color

enum class WallpaperTheme(val key: String) {
    NIGHT("night"),
    OLED("oled"),
    CREAM("cream"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): WallpaperTheme =
            entries.firstOrNull { it.key == key } ?: NIGHT
    }
}

object CatPrefs {
    private const val PREF_NAME = "cat_pet_prefs"

    const val KEY_INTERACTIVE = "interactive"
    const val KEY_SIZE = "cat_size"
    const val KEY_SPEED = "cat_speed"
    const val KEY_EYE_COLOR = "eye_color"
    const val KEY_CAT_COLOR = "cat_color"
    const val KEY_THEME = "wallpaper_theme"
    const val KEY_YARN = "show_yarn"
    const val KEY_OVERLAY_RUNNING = "overlay_running"
    const val KEY_CUSTOM_BG_VERSION = "custom_bg_version"
    const val KEY_PLATFORM_CLIMB = "platform_climb"
    const val KEY_LOCK_PEEK = "lock_peek_enabled"
    const val KEY_LOCK_PEEK_FAST = "lock_peek_fast"

    const val CUSTOM_BG_FILENAME = "custom_wallpaper.jpg"

    val COLOR_GOLD = Color.parseColor("#FFD43B")
    val COLOR_MINT = Color.parseColor("#63E6BE")
    val COLOR_AMBER = Color.parseColor("#FFA94D")
    val COLOR_BLUE = Color.parseColor("#74C0FC")

    val CAT_BLACK = Color.parseColor("#131318")
    val CAT_ORANGE = Color.parseColor("#E8833A")
    val CAT_CREAM = Color.parseColor("#ECE4D6")
    val CAT_GRAY = Color.parseColor("#6E7382")
    val CAT_BROWN = Color.parseColor("#6B4A38")
    val CAT_PINK = Color.parseColor("#E598AE")

    fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isInteractive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_INTERACTIVE, true)

    fun setInteractive(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_INTERACTIVE, value).apply()
    }

    fun getScale(context: Context): Float =
        prefs(context).getFloat(KEY_SIZE, 1.0f).coerceIn(0.6f, 1.6f)

    fun setScale(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_SIZE, value.coerceIn(0.6f, 1.6f)).apply()
    }

    fun getSpeed(context: Context): Float =
        prefs(context).getFloat(KEY_SPEED, 1.0f).coerceIn(0.4f, 1.8f)

    fun setSpeed(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_SPEED, value.coerceIn(0.4f, 1.8f)).apply()
    }

    fun getEyeColor(context: Context): Int =
        prefs(context).getInt(KEY_EYE_COLOR, COLOR_GOLD)

    fun setEyeColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_EYE_COLOR, color).apply()
    }

    fun getCatColor(context: Context): Int =
        prefs(context).getInt(KEY_CAT_COLOR, CAT_BLACK)

    fun setCatColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_CAT_COLOR, color).apply()
    }

    fun getTheme(context: Context): WallpaperTheme =
        WallpaperTheme.fromKey(prefs(context).getString(KEY_THEME, WallpaperTheme.NIGHT.key))

    fun setTheme(context: Context, theme: WallpaperTheme) {
        prefs(context).edit().putString(KEY_THEME, theme.key).apply()
    }

    fun showYarn(context: Context): Boolean =
        prefs(context).getBoolean(KEY_YARN, true)

    fun setShowYarn(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_YARN, value).apply()
    }

    fun isOverlayRunning(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERLAY_RUNNING, false)

    fun setOverlayRunning(context: Context, running: Boolean) {
        prefs(context).edit().putBoolean(KEY_OVERLAY_RUNNING, running).apply()
    }

    fun getCustomBgFile(context: Context): java.io.File =
        java.io.File(context.applicationContext.filesDir, CUSTOM_BG_FILENAME)

    fun hasCustomBg(context: Context): Boolean = getCustomBgFile(context).exists()

    fun bumpCustomBgVersion(context: Context) {
        val next = prefs(context).getInt(KEY_CUSTOM_BG_VERSION, 0) + 1
        prefs(context).edit().putInt(KEY_CUSTOM_BG_VERSION, next).apply()
    }

    fun isPlatformClimbEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PLATFORM_CLIMB, true)

    fun setPlatformClimbEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PLATFORM_CLIMB, enabled).apply()
    }

    fun isLockPeekEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOCK_PEEK, false)

    fun setLockPeekEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCK_PEEK, enabled).apply()
    }

    fun isLockPeekFast(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOCK_PEEK_FAST, false)

    fun setLockPeekFast(context: Context, fast: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCK_PEEK_FAST, fast).apply()
    }
}
