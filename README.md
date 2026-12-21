# HieuChaoXe

Ứng dụng Android phát thông báo tiếng Việt cho hành khách, độc lập với HieuRecorder.

## Chức năng
- Quản lý từng câu: thêm, sửa, xóa, bật/tắt và bỏ qua.
- Android Text-to-Speech: chọn giọng khả dụng, chỉnh tốc độ/cao độ/âm lượng và nghe thử.
- Điều khiển thủ công và tự động theo vận tốc GPS.
- Nút điều khiển nổi (cần cấp quyền hiển thị trên ứng dụng khác).
- Chống lặp bằng thời gian chờ; dừng đèn đỏ không tự kết thúc chuyến.
- Cài đặt lưu cục bộ trên thiết bị.

## Build APK
GitHub Actions tự chạy khi push lên nhánh main hoặc chọn Actions > Android APK > Run workflow.
Tải APK tại mục Artifacts của lần chạy thành công.

## Quyền
Ứng dụng cần quyền vị trí để tự nhận biết xe di chuyển và quyền hiển thị trên ứng dụng khác nếu bật nút nổi. Không thu âm micro; âm thanh không đủ tin cậy để kết luận dây an toàn đã cài.


## Customization update
The app now includes a dedicated settings screen for speech volume, GPS and acceleration thresholds, and floating-control icon, size, opacity, color, and saved drag position. Announcement order can be changed with per-item up/down controls. Background journey service uses GPS plus acceleration as a corroborating movement signal; microphone-based door/seatbelt sound learning is not implemented in this build.
