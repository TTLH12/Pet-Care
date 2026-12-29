package com.catpet.app

import android.content.Context
import kotlin.random.Random

/**
 * Bo nao doc hieu van ban tren man hinh DÀNH RIÊNG CHO NHÂN VẬT ROBLOX (hanh dong & phan ung nhu nguoi binh thuong).
 * Sieu nhe, khong ton pin/CPU, va luon bo qua app ngan hang / mat khau.
 */
object RobloxHumanBrain {

    private val rng = Random(System.currentTimeMillis())

    fun pickInterestingText(items: List<ScreenTextItem>): ScreenTextItem? {
        if (items.isEmpty()) return null
        val filtered = items.filter { it.text.length in 5..70 }
        if (filtered.isEmpty()) return items.firstOrNull()
        return filtered[rng.nextInt(filtered.size)]
    }

    fun generateHumanReaction(context: Context, item: ScreenTextItem, appName: String, onResult: (String) -> Unit) {
        val raw = item.text.trim()
        val low = raw.lowercase()
        val shortQuote = raw.split(Regex("\\s+")).take(5).joinToString(" ").take(28)

        // Neu nguoi dung co bat AI va da nhap Gemini API Key -> dung Gemini de doc va binh luan nhu nguoi that!
        if (CatPrefs.isAiEnabled(context) && CatPrefs.getGeminiApiKey(context).isNotBlank()) {
            GeminiPetBrain.generateContextCommentAsync(
                context,
                appName.ifEmpty { "màn hình" },
                PlatformStore.currentAppContext,
                raw,
                CatPrefs.SPECIES_ROBLOX_CUSTOM
            ) { reply ->
                onResult(reply)
            }
            return
        }

        // Phan tich van ban cuc bo tuc thi (0ms, 0% CPU/pin) - giong nhu mot nguoi ban dang doc chung man hinh!
        val reply = when {
            low.contains("lỗi") || low.contains("error") || low.contains("failed") || low.contains("exception") || low.contains("không thể") ->
                listOf(
                    "Ủa có lỗi kìa: \"$shortQuote\", để xem lại nha!",
                    "Bình tĩnh nào, lỗi này xử lý từ từ là xong thôi!"
                ).random(rng)

            low.contains("giảm giá") || low.contains("mua ngay") || low.contains("giỏ hàng") || low.contains("sale") || low.contains("đồng") || Regex("\\d+[.,]?\\d*\\s*[kđ]").containsMatchIn(low) ->
                listOf(
                    "Nhìn giá ổn phết, nhớ check đánh giá trước khi chốt đơn nhé!",
                    "Chà, đang săn đồ \"$shortQuote\" hả? Cân nhắc kỹ ví tiền nha!"
                ).random(rng)

            low.contains("bài tập") || low.contains("ôn thi") || low.contains("học") || low.contains("tiếng anh") || low.contains("công thức") || low.contains("code") ->
                listOf(
                    "Đoạn \"$shortQuote\" này quan trọng nè, cố lên bạn!",
                    "Chăm học quá ta, đọc kỹ phần này rồi nghỉ chút nha!"
                ).random(rng)

            low.contains("ăn") || low.contains("cơm") || low.contains("trà sữa") || low.contains("cà phê") || low.contains("đói") || low.contains("quán") ->
                listOf(
                    "Đọc thấy \"$shortQuote\" mà mình cũng thấy đói bụng theo luôn!",
                    "Triển ngay thôi, ăn ngon lấy sức làm tiếp!"
                ).random(rng)

            low.contains("mệt") || low.contains("buồn") || low.contains("chán") || low.contains("ngủ") || low.contains("khuya") ->
                listOf(
                    "Nếu mệt rồi thì nghỉ tay một lát đi bạn, sức khỏe là trên hết!",
                    "Thư giãn chút nha, có mình ngồi đây coi chung với bạn nè."
                ).random(rng)

            low.contains("haha") || low.contains("hihi") || low.contains("😂") || low.contains("vui") || low.contains("hài") ->
                listOf(
                    "Haha nghe vui phết đấy!",
                    "Đoạn \"$shortQuote\" này hài thật sự luôn!"
                ).random(rng)

            low.contains("roblox") || low.contains("game") || low.contains("minecraft") ->
                listOf(
                    "Ồ nhắc tới game kìa! Vào làm vài ván giải trí không?",
                    "Mình thích chủ đề \"$shortQuote\" này lắm đó!"
                ).random(rng)

            else ->
                listOf(
                    "Ồ, đang đọc \"$shortQuote\" à? Nghe thú vị đấy!",
                    "Mình thấy dòng \"$shortQuote\" nè, có vẻ đáng chú ý!",
                    "Để mình đọc chung đoạn \"$shortQuote\" với bạn nha!",
                    "Chà, \"$shortQuote\"... bạn thấy nội dung này sao?"
                ).random(rng)
        }
        onResult(reply)
    }
}
