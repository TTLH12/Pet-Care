# Pets-Care

Ứng dụng thú cưng ảo Android (**Pets-Care**) hiển thị chú mèo sticker tự do đi lại, leo thanh thông báo, tương tác icon ứng dụng, chơi đùa trên màn hình chính và màn hình khóa.

## Tính năng nổi bật
- **Di chuyển & hoạt ảnh tách khớp:** Đi bộ, chạy nhỏ, chạy vòng vòng (zoomies), vấp té, lăn chơi, ngồi rửa mặt, ngủ, giật mình, bế lên và thả rơi có trọng lực.
- **Đuôi vật lý mềm dẻo:** Sóng chữ S hai tần số có độ quán tính theo tốc độ di chuyển.
- **Leo thanh thông báo & gõ ứng dụng:** Dùng `AccessibilityService` đọc tọa độ khung nút bấm/thẻ thông báo để mèo leo lên đi dạo và gõ vào icon (không đọc hay gửi dữ liệu cá nhân).
- **Hỗ trợ màn hình khóa & tắt màn hình:** `TYPE_ACCESSIBILITY_OVERLAY` trên màn hình khóa (kể cả Samsung One UI), Live Wallpaper (hỗ trợ chọn ảnh nền riêng), và chế độ ngoi lên nhìn quanh trên nền đen OLED khi tắt màn hình.
- **Tự né bàn phím ảo:** Tự đứng trên mép bàn phím và tạm bật xuyên chạm 100% khi đang nhắn tin.
- **Tùy chỉnh:** 5 màu lông (Đen, Cam, Kem, Xám, Hồng) kèm họa tiết tai hồng, mảng bụng, đốm lưng/hông, sọc trán, tất chân, 4 màu mắt, kích thước và tốc độ.

## Yêu cầu build
- JDK 21, Gradle 8.9, Android SDK 35.
- Tạo file `local.properties` trỏ `sdk.dir=<đường dẫn Android SDK>`.
- Chạy `gradle assembleDebug --no-daemon`.
