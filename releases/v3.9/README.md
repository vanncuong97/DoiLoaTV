# Audio Switch 3.9

[APK đã ký](AudioSwitch-3.9.apk) · [SHA-256](SHA256SUMS.txt) · [Hướng dẫn](../../README.md)

Giữ tên gói `vn.cuong.doiloa`, chữ ký phát hành và các quyền của bản 3.8. Cài đè để giữ dữ liệu. Phiên bản cài đặt tăng từ 3 lên 4.

## Đã kiểm tra

- Trên Google TV ảo Android 14, đối chiếu mã khóa trên màn hình Audio Switch với hộp thoại hệ thống bằng remote ảo. Thử hủy, cấp quyền một lần và lưu quyền. Sau khi hủy, app trở về trạng thái có thể thử lại. Trường hợp cấp quyền một lần hiện **Chưa lưu khóa**. Khi lưu quyền, mở lại app vẫn kết nối.
- Cài đè 3.9 lên APK 3.8 đã phát hành. Mã khóa ADB của ứng dụng giữ nguyên, kết nối thành công khi mở lại. SHA-256 của APK đã cài khớp tệp phát hành.
- Máy ảo thiếu dữ liệu phần cứng âm thanh của Xiaomi. App hiện mã 34, không báo đã đổi loa và giải thích điều kiện còn thiếu khi chọn Trợ năng.
- 11 nhóm kiểm thử trên Windows đã đạt. Các bài mô phỏng bao gồm kết nối ADB bị gián đoạn hơn hai phút, phản hồi lệnh đổi loa bị mất, dịch vụ bị ngắt và yêu cầu cấp quyền bị từ chối. Các kiểm thử mô phỏng không thay đổi cài đặt của TV.

## Chưa kiểm tra trên bản 3.9

- Chuyển loa qua lại, phím đã gán và micro Google trong lúc xem phim trên TV Xiaomi thật.
- Cài mới qua Downloader trên TV của khách, trạng thái Play Protect và kích hoạt Trợ năng trên từng bản phần mềm TV. Bản 3.9 không bổ sung quyền hệ thống và không bảo đảm vượt qua cảnh báo cài đặt.
