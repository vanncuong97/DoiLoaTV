# Audio Switch 4.0 Preview 3

**Mã Downloader của bản 4.0 Preview 3** · [**3528560**](https://aftv.news/3528560)

Mở Downloader trên TV, nhập `3528560` vào ô địa chỉ rồi chọn **Go** để tải `AudioSwitch-4.0-preview3.apk`.

[APK đã ký](AudioSwitch-4.0-preview3.apk) · [Mã kiểm tra SHA-256](SHA256SUMS.txt) · [Hướng dẫn](../../README.md)

Bản thử nghiệm cho Android TV và Google TV từ Android 9. Giữ gói `vn.cuong.doiloa` và mã phiên bản 4. Nút micro Google cần Android 13 trở lên và còn phụ thuộc phiên bản ứng dụng Google. Điều khiển bằng phím remote và đọc thông báo có thể dùng độc lập với micro.

## Thay đổi so với 3.9

- Kiểm tra giao diện âm thanh và cách TV báo đầu ra trên nhiều phiên bản Android. Nếu chưa đủ dữ liệu, ứng dụng hướng dẫn xác minh từng đầu ra.
- Phân biệt tình trạng ADB, Trợ năng và khả năng đổi loa. “Đang kiểm tra” xuất hiện khi ứng dụng tự kiểm tra lại kết nối. “Chờ xác nhận” dành cho lúc người dùng yêu cầu cấp quyền.
- Giữ nguyên yêu cầu ADB nội bộ có xác thực trên cổng 5555. Sự hiện diện của cổng quang trên TV chưa đảm bảo hệ thống cho phép đổi loa.

## Kiểm thử

### Preview 3

Cả 11 nhóm kiểm thử đều đạt, gồm 106 kiểm tra trạng thái. Trên máy ảo Google TV 14 có khóa đã lưu, ô ADB hiện “Đang kiểm tra” khi quay lại app, sau đó hiện “Đã kết nối”. Trên máy ảo Android TV 9 cài mới, app hiện “Cần cấp quyền”. Khi cài đè trên TV Xiaomi Android 14, ADB nội bộ, Trợ năng và phím đã gán vẫn sẵn sàng. Lần kiểm tra này giữ nguyên đầu ra âm thanh và không thử chuyển loa.

### Kết quả từ Preview 2

Đã chạy 11 nhóm kiểm thử trên Windows, gồm 124 kiểm tra tuyến âm thanh. Các định dạng Android 10–12 được kiểm tra bằng dữ liệu mô phỏng. Chưa thử trên thiết bị chạy Android 10–13.

| Máy ảo | Kết quả |
| --- | --- |
| Android TV 9 | Cài và mở được app, điều hướng tới Kết nối và Trợ năng. Máy ảo không cung cấp ADB nội bộ phù hợp, app báo mã 21. Chạy riêng phép kiểm tra chỉ đọc từ ADB của máy tính nhận đúng loa TV (mã 0). |
| Google TV 14 | Cài đè bản 4.0 Preview, kết nối ADB nội bộ và nhận diện loa TV. Máy ảo không khai báo S/PDIF, app báo mã 33 và giữ nguyên đầu ra. |

Chưa thử chuyển loa hai chiều bằng Preview 3 trên TV Xiaomi có cổng quang. Cần nghe trực tiếp ở cả hai đầu ra và kiểm tra hình ảnh, phím tắt, thông báo cùng độ ổn định sau khi TV khởi động lại.
