package com.catpet.app

import kotlin.math.abs

enum class AppContextMode {
    DEFAULT,
    CAMERA_GALLERY,
    MESSAGING,
    READING_NOTES,
    CLOCK_CALENDAR,
    GAME,
    MEDIA_VIDEO
}

/**
 * Mot mat phang ngang (thanh thong bao, the card, nut bam, thanh tim kiem...) de chu meo leo len va di bo.
 */
data class PlatformLedge(
    val left: Float,
    val right: Float,
    val top: Float,
    val isNotification: Boolean = false
) {
    val width: Float get() = right - left
}

/**
 * Mot muc tieu tuong tac that tren man hinh (vung cuon, thanh truot, bong bong chat...) de thu cung chay toi day/keo.
 */
data class MischiefTarget(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val kind: String // "scroll", "slider", "bubble"
)

/**
 * Mot doan van ban hien thi tren man hinh kem toa do de nhan vat Roblox chay toi doc va phan ung nhu nguoi that.
 */
data class ScreenTextItem(
    val text: String,
    val centerX: Float,
    val centerY: Float
)

data class ToggleTarget(
    val x: Float,
    val y: Float,
    val label: String
)

/**
 * Kho luu nhe cac be mat UI tren man hinh theo thoi gian thuc, chia se giua AccessibilityService va CatOverlayService.
 */
object PlatformStore {
    @Volatile
    var ledges: List<PlatformLedge> = emptyList()

    @Volatile
    var serviceConnected: Boolean = false

    @Volatile
    var lastUpdateMs: Long = 0L

    @Volatile
    var keyboardTopPx: Float = Float.MAX_VALUE

    @Volatile
    var isPeekActivityActive: Boolean = false

    @Volatile
    var onPeekStateChanged: (() -> Unit)? = null

    @Volatile
    var lastNotifArrivedMs: Long = 0L

    @Volatile
    var latestNotifTarget: PlatformLedge? = null

    @Volatile
    var latestChatBubble: PlatformLedge? = null

    // Tham chieu nhe de lop TYPE_ACCESSIBILITY_OVERLAY ve de len TREN thanh thong bao & bong bong chat
    @Volatile
    var sharedEngine: CatEngine? = null

    @Volatile
    var sharedRenderer: CatCanvasRenderer? = null

    @Volatile
    var sharedEngine2: CatEngine? = null

    @Volatile
    var sharedRenderer2: CatCanvasRenderer? = null

    @Volatile
    var overlayServiceActive: Boolean = false

    @Volatile
    var currentAppContext: AppContextMode = AppContextMode.DEFAULT

    @Volatile
    var contextEventMs: Long = 0L

    @Volatile
    var contextEmote: String = ""

    @Volatile
    var contextEmoteMs: Long = 0L

    @Volatile
    var activeScreenSnippet: String = ""

    @Volatile
    var activeAppName: String = ""

    @Volatile
    var activeAppSafeForAi: Boolean = true

    @Volatile
    var activeAppPackage: String = ""

    @Volatile
    var mischiefTargets: List<MischiefTarget> = emptyList()

    @Volatile
    var screenTexts: List<ScreenTextItem> = emptyList()

    @Volatile
    var screenTextUpdatedMs: Long = 0L

    @Volatile
    var isDispatchingGesture: Boolean = false

    @Volatile
    var onDispatchMischiefGesture: ((Float, Float, Float, Float, Long) -> Unit)? = null

    @Volatile
    var onDispatchRealTap: ((Float, Float) -> Unit)? = null

    @Volatile
    var onGlobalAction: ((Int) -> Unit)? = null

    @Volatile
    var onFindNodeByKeywords: ((List<String>) -> ToggleTarget?)? = null

    @Volatile
    var toggleTargets: List<ToggleTarget> = emptyList()

    /**
     * Danh sach app duoc phep de thu cung / Roblox tu y vao kham pha hoac tu dong tuong tac:
     * CHI Messenger, Zalo, Facebook va chinh app Pets-Care!
     */
    val ALLOWED_EXPLORE_PACKAGES = listOf(
        "com.facebook.orca",
        "com.facebook.mlite",
        "com.zing.zalo",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.catpet.app"
    )

    fun isAllowedExplorePackage(pkg: String): Boolean {
        if (pkg.isEmpty()) return false
        val low = pkg.lowercase()
        return ALLOWED_EXPLORE_PACKAGES.any { low == it || low.startsWith("$it.") }
    }

    fun update(newLedges: List<PlatformLedge>) {
        // Loc trung lap gan nhau theo truc Y de tranh chong cheo qua day
        val sorted = newLedges.sortedBy { it.top }
        val filtered = ArrayList<PlatformLedge>(sorted.size.coerceAtMost(14))
        for (l in sorted) {
            val dup = filtered.any { existing ->
                abs(existing.top - l.top) < 36f &&
                    l.left < existing.right && l.right > existing.left &&
                    abs(existing.left - l.left) < 90f
            }
            if (!dup) {
                filtered.add(l)
                if (filtered.size >= 14) break
            }
        }
        ledges = filtered
        lastUpdateMs = System.currentTimeMillis()
    }

    fun clear() {
        ledges = emptyList()
        lastUpdateMs = System.currentTimeMillis()
    }
}
