package com.catpet.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * Bo nao AI Gemini cho Pets-Care (Cap do 2):
 * - Goi truc tiep Gemini 2.5 Flash REST API khi nguoi dung nhap API key.
 * - Tuyet doi BO QUA cac app ngan hang, vi dien tu, mat khau, cai dat he thong.
 * - Co san cau binh luan offline thong minh khi chua nhap API key hoac mat mang.
 */
object GeminiPetBrain {

    private const val MODEL_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="

    private val rng = Random(System.currentTimeMillis())

    fun isSensitivePackage(pkg: String): Boolean {
        val p = pkg.lowercase()
        val blocked = arrayOf(
            "bank", "momo", "zalopay", "vnpay", "vietcombank", "techcombank", "mbbank",
            "bidv", "tpbank", "vpbank", "acb", "agribank", "sacombank", "vib", "cake",
            "timo", "wallet", "pay", "password", "authenticator", "otp", "keyguard",
            "settings", "biometric", "samsungpass", "knox"
        )
        return blocked.any { p.contains(it) }
    }

    fun generateContextCommentAsync(
        context: Context,
        appName: String,
        mode: AppContextMode,
        snippet: String,
        species: String,
        onResult: (String) -> Unit
    ) {
        val apiKey = CatPrefs.getGeminiApiKey(context)
        if (apiKey.isEmpty()) {
            onResult(offlineComment(mode))
            return
        }

        val speciesVn = when (species) {
            CatPrefs.SPECIES_DOG -> "chú chó con tinh nghịch"
            CatPrefs.SPECIES_BUNNY -> "bé thỏ con dễ thương"
            CatPrefs.SPECIES_BEAN -> "nhân vật Green Bean mặc áo trùm đầu vui tính, hơi lầy kiểu Roblox"
            else -> "chú mèo con thông minh, hơi lầy nhưng rất quan tâm chủ"
        }

        val safeSnippet = snippet.take(90)
        val prompt = "Bạn là một $speciesVn đang sống ngay trên màn hình điện thoại của chủ nhân. " +
            "Chủ nhân vừa mở ứng dụng '$appName' (nhóm: $mode). Tiêu đề hiển thị ngắn: '$safeSnippet'. " +
            "Hãy viết ĐÚNG 1 câu bình luận tiếng Việt tự nhiên, ngắn gọn tối đa 10 từ, dễ thương như người thật đang quay lưng ngó màn hình cùng chủ. " +
            "Không dùng dấu ngoặc kép, không giải thích."

        callGeminiAsync(apiKey, prompt) { reply ->
            onResult(reply ?: offlineComment(mode))
        }
    }

    fun chatWithPetAsync(
        context: Context,
        userMessage: String,
        species: String,
        onResult: (String) -> Unit
    ) {
        val apiKey = CatPrefs.getGeminiApiKey(context)
        if (apiKey.isEmpty()) {
            val fallback = when {
                userMessage.contains("ăn", true) || userMessage.contains("đói", true) -> "Meo~ Cho mình xin thêm cá với sữa đi chủ ơi!"
                userMessage.contains("ngủ", true) -> "Chủ ngủ ngon nha, mình canh màn hình cho!"
                userMessage.contains("nhạc", true) -> "Bật nhạc lên đi, mình đeo tai nghe nhảy cùng chủ liền!"
                else -> "Meo~ Nhập Gemini API Key phía trên để mình trò chuyện thông minh hơn với chủ nha!"
            }
            onResult(fallback)
            return
        }

        val speciesVn = when (species) {
            CatPrefs.SPECIES_DOG -> "chú chó con dễ thương"
            CatPrefs.SPECIES_BUNNY -> "bé thỏ con ngoan ngoãn"
            CatPrefs.SPECIES_BEAN -> "nhân vật Green Bean mặc mũ trùm đầu vui tính kiểu Roblox"
            else -> "chú mèo con thông minh, dễ thương"
        }

        val prompt = "Bạn là một $speciesVn sống trên màn hình điện thoại của chủ nhân (ứng dụng Pets-Care). " +
            "Trả lời ngắn gọn tối đa 2 câu tiếng Việt thân thiện, tự nhiên như người bạn thật. " +
            "Chủ nhân vừa nói: $userMessage"

        callGeminiAsync(apiKey, prompt) { reply ->
            onResult(reply ?: "Mình hơi mất sóng xíu, chủ thử nhắn lại nhé!")
        }
    }

    private fun callGeminiAsync(apiKey: String, prompt: String, callback: (String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread(isDaemon = true) {
            try {
                val payload = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply { put("text", prompt) })
                            })
                        })
                    })
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.85)
                        put("maxOutputTokens", 80)
                    })
                }

                val conn = (URL(MODEL_URL + apiKey).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 7000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val json = JSONObject(body)
                    val text = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text", "")
                        ?.trim()
                        ?.replace("\n", " ")
                        ?.take(95)
                    main.post { callback(if (text.isNullOrEmpty()) null else text) }
                } else {
                    conn.disconnect()
                    main.post { callback(null) }
                }
            } catch (_: Exception) {
                main.post { callback(null) }
            }
        }
    }

    private fun offlineComment(mode: AppContextMode): String {
        val pool = when (mode) {
            AppContextMode.CAMERA_GALLERY -> arrayOf("Chụp mình tấm đẹp đẹp nha!", "Đang xem ảnh gì thế?", "Tạo dáng nè!")
            AppContextMode.MESSAGING -> arrayOf("Nhắn tin với ai thế?", "Có tin mới kìa chủ ơi!", "Mình ngồi hóng cùng nha~")
            AppContextMode.READING_NOTES -> arrayOf("Đọc gì chăm chú thế?", "Mình nằm yên cho chủ học nè", "Cố lên nha chủ ơi!")
            AppContextMode.CLOCK_CALENDAR -> arrayOf("Sắp tới giờ rồi đó!", "Đừng quên lịch hẹn nha!", "Đặt báo thức dậy sớm nào~")
            AppContextMode.MEDIA_VIDEO -> arrayOf("Video gì hay thế cho xem với!", "Lướt thêm chút rồi nghỉ mắt nha!", "Chill ghê ta~")
            AppContextMode.GAME -> arrayOf("Cố lên thắng trận này nha!", "Mình đứng cổ vũ chủ nè!", "Chơi vui nhưng nhớ giữ pin nha!")
            AppContextMode.DEFAULT -> arrayOf("Chủ đang làm gì thế?", "Cho mình xem chung với!", "Hôm nay vui không chủ?")
        }
        return pool[rng.nextInt(pool.size)]
    }
}
