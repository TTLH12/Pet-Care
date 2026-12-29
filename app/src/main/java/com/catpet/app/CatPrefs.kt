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
    const val KEY_EYE_COLOR_2 = "eye_color_2"
    const val KEY_CAT_COLOR_2 = "cat_color_2"
    const val KEY_ACCESSORY_2 = "cat_accessory_2"
    const val KEY_SPECIES_2 = "pet_species_2"
    const val KEY_RBX_SKIN = "rbx_skin"
    const val KEY_RBX_SHIRT = "rbx_shirt"
    const val KEY_RBX_PANTS = "rbx_pants"
    const val KEY_RBX_HAIR = "rbx_hair"
    const val KEY_RBX_FACE = "rbx_face"
    const val KEY_RBX_SKIN_2 = "rbx_skin_2"
    const val KEY_RBX_SHIRT_2 = "rbx_shirt_2"
    const val KEY_RBX_PANTS_2 = "rbx_pants_2"
    const val KEY_RBX_HAIR_2 = "rbx_hair_2"
    const val KEY_RBX_FACE_2 = "rbx_face_2"
    const val KEY_THEME = "wallpaper_theme"
    const val KEY_YARN = "show_yarn"
    const val KEY_OVERLAY_RUNNING = "overlay_running"
    const val KEY_CUSTOM_BG_VERSION = "custom_bg_version"
    const val KEY_PLATFORM_CLIMB = "platform_climb"
    const val KEY_LOCK_PEEK = "lock_peek_enabled"
    const val KEY_LOCK_PEEK_FAST = "lock_peek_fast"
    const val KEY_CARE_ENABLED = "care_enabled"
    const val KEY_REMINDER_ENABLED = "reminder_enabled"
    const val KEY_BATTERY_SYNC = "battery_sync"
    const val KEY_MUSIC_DANCE = "music_dance"
    const val KEY_NOTIF_REACT = "notif_react"
    const val KEY_EMOTES = "show_emotes"
    const val KEY_SCREEN_AWARE = "screen_aware"
    const val KEY_CALM_WHEN_TYPING = "calm_when_typing"
    const val KEY_REAL_MISCHIEF = "real_mischief"
    const val KEY_CAMERA_GESTURE = "camera_gesture"
    const val KEY_AUTO_EXPLORE = "auto_explore"
    const val KEY_PET_COUNT = "pet_count"
    const val KEY_AI_ENABLED = "ai_brain_enabled"
    const val KEY_GEMINI_API_KEY = "gemini_api_key"
    const val KEY_AUTO_UPDATE = "auto_update"
    const val KEY_ACCESSORY = "cat_accessory"
    const val KEY_SPECIES = "pet_species"
    const val KEY_HUNGER = "pet_hunger"
    const val KEY_HAPPINESS = "pet_happiness"
    const val KEY_ENERGY = "pet_energy"
    const val KEY_CARE_DAYS = "pet_care_days"
    const val KEY_LAST_DAY = "pet_last_day"
    const val KEY_LAST_STAT_MS = "pet_last_stat_ms"

    const val CUSTOM_BG_FILENAME = "custom_wallpaper.jpg"

    const val ACC_NONE = "none"
    const val ACC_BEANIE = "beanie"
    const val ACC_BOW = "bow"
    const val ACC_SUNGLASSES = "sunglasses"
    const val ACC_DIAMOND = "diamond"
    const val ACC_COLLAR = "collar"

    const val SPECIES_CAT = "cat"
    const val SPECIES_DOG = "dog"
    const val SPECIES_BUNNY = "bunny"
    const val SPECIES_BEAN = "bean"
    const val SPECIES_ROBLOX_CUSTOM = "roblox_custom"

    fun isRobloxSpecies(species: String): Boolean =
        species == SPECIES_BEAN || species == SPECIES_ROBLOX_CUSTOM

    const val RBX_HAIR_NONE = "none"
    const val RBX_HAIR_BACON = "bacon"
    const val RBX_HAIR_SPIKY = "spiky"
    const val RBX_HAIR_CAP = "cap"
    const val RBX_HAIR_HOODIE = "hoodie"

    const val RBX_FACE_SMILE = "smile"
    const val RBX_FACE_COOL = "cool"
    const val RBX_FACE_WINK = "wink"
    const val RBX_FACE_SILLY = "silly"

    val RBX_SKIN_YELLOW = Color.parseColor("#F5CD30")
    val RBX_SKIN_LIGHT = Color.parseColor("#F2C9A0")
    val RBX_SKIN_TAN = Color.parseColor("#C68642")
    val RBX_SKIN_GREEN = Color.parseColor("#4EA849")
    val RBX_SKIN_BLUE = Color.parseColor("#54A8F7")

    val RBX_SHIRT_BLUE = Color.parseColor("#2B6CB0")
    val RBX_SHIRT_RED = Color.parseColor("#D64045")
    val RBX_SHIRT_BLACK = Color.parseColor("#232834")
    val RBX_SHIRT_GREEN = Color.parseColor("#2F855A")
    val RBX_SHIRT_PURPLE = Color.parseColor("#7C3AED")

    val RBX_PANTS_JEANS = Color.parseColor("#243447")
    val RBX_PANTS_BLACK = Color.parseColor("#181A20")
    val RBX_PANTS_KHAKI = Color.parseColor("#B89B72")
    val RBX_PANTS_NAVY = Color.parseColor("#1E3A5F")
    val RBX_PANTS_OLIVE = Color.parseColor("#3B5249")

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

    fun isCareEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CARE_ENABLED, true)
    fun setCareEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_CARE_ENABLED, v).apply() }

    fun isReminderEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_REMINDER_ENABLED, false)
    fun setReminderEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_REMINDER_ENABLED, v).apply() }

    fun isBatterySyncEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_BATTERY_SYNC, true)
    fun setBatterySyncEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_BATTERY_SYNC, v).apply() }

    fun isMusicDanceEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_MUSIC_DANCE, true)
    fun setMusicDanceEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_MUSIC_DANCE, v).apply() }

    fun isNotifReactEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_NOTIF_REACT, true)
    fun setNotifReactEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_NOTIF_REACT, v).apply() }

    fun isEmotesEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_EMOTES, true)
    fun setEmotesEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_EMOTES, v).apply() }

    fun isScreenAwareEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SCREEN_AWARE, true)
    fun setScreenAwareEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_SCREEN_AWARE, v).apply() }

    fun isCalmWhenTypingEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CALM_WHEN_TYPING, false)
    fun setCalmWhenTypingEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_CALM_WHEN_TYPING, v).apply() }

    fun isRealMischiefEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_REAL_MISCHIEF, true)
    fun setRealMischiefEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_REAL_MISCHIEF, v).apply() }

    fun isCameraGestureEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CAMERA_GESTURE, false)
    fun setCameraGestureEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_CAMERA_GESTURE, v).apply() }

    fun isAutoExploreEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_EXPLORE, false)
    fun setAutoExploreEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_AUTO_EXPLORE, v).apply() }

    fun getPetCount(context: Context): Int = prefs(context).getInt(KEY_PET_COUNT, 1).coerceIn(1, 2)
    fun setPetCount(context: Context, count: Int) { prefs(context).edit().putInt(KEY_PET_COUNT, count.coerceIn(1, 2)).apply() }

    fun getEyeColor2(context: Context): Int = prefs(context).getInt(KEY_EYE_COLOR_2, COLOR_MINT)
    fun setEyeColor2(context: Context, color: Int) { prefs(context).edit().putInt(KEY_EYE_COLOR_2, color).apply() }

    fun getCatColor2(context: Context): Int = prefs(context).getInt(KEY_CAT_COLOR_2, CAT_ORANGE)
    fun setCatColor2(context: Context, color: Int) { prefs(context).edit().putInt(KEY_CAT_COLOR_2, color).apply() }

    fun getAccessory2(context: Context): String = prefs(context).getString(KEY_ACCESSORY_2, ACC_BOW) ?: ACC_BOW
    fun setAccessory2(context: Context, acc: String) { prefs(context).edit().putString(KEY_ACCESSORY_2, acc).apply() }

    fun getSpecies2(context: Context): String = prefs(context).getString(KEY_SPECIES_2, SPECIES_BUNNY) ?: SPECIES_BUNNY
    fun setSpecies2(context: Context, species: String) { prefs(context).edit().putString(KEY_SPECIES_2, species).apply() }

    fun getRbxSkin(context: Context, petIndex: Int): Int =
        if (petIndex == 2) prefs(context).getInt(KEY_RBX_SKIN_2, RBX_SKIN_LIGHT)
        else prefs(context).getInt(KEY_RBX_SKIN, RBX_SKIN_YELLOW)

    fun setRbxSkin(context: Context, petIndex: Int, color: Int) {
        prefs(context).edit().putInt(if (petIndex == 2) KEY_RBX_SKIN_2 else KEY_RBX_SKIN, color).apply()
    }

    fun getRbxShirt(context: Context, petIndex: Int): Int =
        if (petIndex == 2) prefs(context).getInt(KEY_RBX_SHIRT_2, RBX_SHIRT_RED)
        else prefs(context).getInt(KEY_RBX_SHIRT, RBX_SHIRT_BLUE)

    fun setRbxShirt(context: Context, petIndex: Int, color: Int) {
        prefs(context).edit().putInt(if (petIndex == 2) KEY_RBX_SHIRT_2 else KEY_RBX_SHIRT, color).apply()
    }

    fun getRbxPants(context: Context, petIndex: Int): Int =
        if (petIndex == 2) prefs(context).getInt(KEY_RBX_PANTS_2, RBX_PANTS_BLACK)
        else prefs(context).getInt(KEY_RBX_PANTS, RBX_PANTS_JEANS)

    fun setRbxPants(context: Context, petIndex: Int, color: Int) {
        prefs(context).edit().putInt(if (petIndex == 2) KEY_RBX_PANTS_2 else KEY_RBX_PANTS, color).apply()
    }

    fun getRbxHair(context: Context, petIndex: Int): String =
        if (petIndex == 2) (prefs(context).getString(KEY_RBX_HAIR_2, RBX_HAIR_CAP) ?: RBX_HAIR_CAP)
        else (prefs(context).getString(KEY_RBX_HAIR, RBX_HAIR_BACON) ?: RBX_HAIR_BACON)

    fun setRbxHair(context: Context, petIndex: Int, hair: String) {
        prefs(context).edit().putString(if (petIndex == 2) KEY_RBX_HAIR_2 else KEY_RBX_HAIR, hair).apply()
    }

    fun getRbxFace(context: Context, petIndex: Int): String =
        if (petIndex == 2) (prefs(context).getString(KEY_RBX_FACE_2, RBX_FACE_COOL) ?: RBX_FACE_COOL)
        else (prefs(context).getString(KEY_RBX_FACE, RBX_FACE_SMILE) ?: RBX_FACE_SMILE)

    fun setRbxFace(context: Context, petIndex: Int, face: String) {
        prefs(context).edit().putString(if (petIndex == 2) KEY_RBX_FACE_2 else KEY_RBX_FACE, face).apply()
    }

    fun isAiEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AI_ENABLED, true)
    fun setAiEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_AI_ENABLED, v).apply() }

    fun getGeminiApiKey(context: Context): String = prefs(context).getString(KEY_GEMINI_API_KEY, "")?.trim() ?: ""
    fun setGeminiApiKey(context: Context, key: String) { prefs(context).edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply() }

    fun isAutoUpdateEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_UPDATE, false)
    fun setAutoUpdateEnabled(context: Context, v: Boolean) { prefs(context).edit().putBoolean(KEY_AUTO_UPDATE, v).apply() }

    fun getAccessory(context: Context): String = prefs(context).getString(KEY_ACCESSORY, ACC_NONE) ?: ACC_NONE
    fun setAccessory(context: Context, acc: String) { prefs(context).edit().putString(KEY_ACCESSORY, acc).apply() }

    fun getSpecies(context: Context): String = prefs(context).getString(KEY_SPECIES, SPECIES_CAT) ?: SPECIES_CAT
    fun setSpecies(context: Context, species: String) { prefs(context).edit().putString(KEY_SPECIES, species).apply() }

    fun getHunger(context: Context): Int = prefs(context).getInt(KEY_HUNGER, 85).coerceIn(0, 100)
    fun getHappiness(context: Context): Int = prefs(context).getInt(KEY_HAPPINESS, 90).coerceIn(0, 100)
    fun getEnergy(context: Context): Int = prefs(context).getInt(KEY_ENERGY, 90).coerceIn(0, 100)
    fun getCareDays(context: Context): Int = prefs(context).getInt(KEY_CARE_DAYS, 1).coerceAtLeast(1)

    fun saveStats(context: Context, hunger: Int, happiness: Int, energy: Int) {
        val sp = prefs(context)
        val cal = java.util.Calendar.getInstance()
        val today = cal.get(java.util.Calendar.YEAR) * 1000 + cal.get(java.util.Calendar.DAY_OF_YEAR)
        val lastDay = sp.getInt(KEY_LAST_DAY, today)
        val days = if (today > lastDay) getCareDays(context) + 1 else getCareDays(context)
        sp.edit()
            .putInt(KEY_HUNGER, hunger.coerceIn(0, 100))
            .putInt(KEY_HAPPINESS, happiness.coerceIn(0, 100))
            .putInt(KEY_ENERGY, energy.coerceIn(0, 100))
            .putInt(KEY_CARE_DAYS, days)
            .putInt(KEY_LAST_DAY, today)
            .putLong(KEY_LAST_STAT_MS, System.currentTimeMillis())
            .apply()
    }

    fun decayStatsIfNeeded(context: Context) {
        if (!isCareEnabled(context)) return
        val sp = prefs(context)
        val now = System.currentTimeMillis()
        val last = sp.getLong(KEY_LAST_STAT_MS, 0L)
        if (last <= 0L) {
            sp.edit().putLong(KEY_LAST_STAT_MS, now).apply()
            return
        }
        val elapsedMin = ((now - last) / 60_000L).toInt()
        if (elapsedMin >= 15) {
            val steps = (elapsedMin / 15).coerceAtMost(8)
            saveStats(context, getHunger(context) - steps * 3, getHappiness(context) - steps * 2, getEnergy(context) - steps * 2)
        }
    }
}
