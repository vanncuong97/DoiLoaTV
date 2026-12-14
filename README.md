<p align="center"><img src="res/drawable-nodpi/banner.png" alt="Đổi loa trên Xiaomi Google TV" width="460"></p>

# Đổi loa 3.1

Chuyển giữa loa tích hợp và cổng quang S/PDIF khi đang xem TV. Dùng phím remote, nút micro Google hoặc mở ứng dụng. Lệnh chuyển loa chạy nền, không mở Cài đặt và không gửi lệnh tạm dừng video.

**Thiết bị hỗ trợ** — Xiaomi MiTV-MOEU0 (`ladybird`), Google TV dựa trên Android 14, API 34. Ứng dụng kiểm tra đúng mẫu TV và phiên bản hệ thống trước khi điều khiển. Các máy khác có thể xem mẫu giao diện.

[**Tải APK 3.1 đã ký**](releases/v3.1/DoiLoaTV-3.1.apk) · [Đối chiếu SHA-256](releases/v3.1/SHA256SUMS.txt)

## Cài đặt và nâng cấp

1. Khi nâng cấp từ bản 2.9 hoặc 3.0 cùng chữ ký, cài đè để giữ phím, giọng đọc và khóa ADB. Không gỡ bản cũ. Với ADB, chọn đúng TV bằng `adb devices -l`, sau đó chạy `adb -s SERIAL install -r releases/v3.1/DoiLoaTV-3.1.apk` với SERIAL của TV.
2. Mở **Đổi loa**. Nếu chưa kết nối, TV cần hỗ trợ ADB có xác thực trên cổng 5555. Chọn **Kết nối ADB** và đối chiếu mã khóa trước khi cho phép. Chỉ duy trì ADB trên mạng tin cậy. Không cần máy tính sau khi kết nối thành công.
3. Vào **Trợ năng → Đổi loa**. Từ bản 3.0, ứng dụng chỉ đăng ký một dịch vụ cho phím tắt, thông báo và lệnh nói. Nếu Android giữ quyền của dịch vụ giọng nói cũ thì không cần bật lại. Nếu nâng cấp từ bản chỉ bật dịch vụ phím, hãy kiểm tra mục này.
4. **Phím remote** có ba dòng. Chọn một dòng rồi nhấn nút muốn gán. Nhấn OK lần nữa để bỏ gán, hoặc Quay lại để hủy. App sẽ hỏi trước khi chuyển một phím đã dùng sang tác vụ khác.

## Sử dụng

| Tác vụ | Lệnh mẫu bằng nút micro Google |
| --- | --- |
| Chọn loa TV | “Loa TV”, “Chuyển qua loa TV” |
| Chọn cổng quang | “Loa ngoài”, “Đổi sang loa ngoài” |
| Đảo đầu ra | “Đổi loa” |

- **Xem mẫu** minh họa hai thông báo luân phiên, có nhãn MẪU và giữ nguyên âm thanh.
- **Thông báo** cho phép bật tắt hình, âm báo và giọng đọc độc lập. Dùng trái/phải để chọn giọng Google, tốc độ và âm lượng. **Nghe thử giọng** chỉ phát câu mẫu. Giọng trực tuyến cần mạng.
- Thông báo trượt lên ở giữa màn hình, cách đáy khoảng 13%. Bản 3.1 dùng nền xám bán trong suốt, chữ trắng có bóng nhẹ và chiều cao tối thiểu 40 dp. Dấu tích chỉ hiện sau khi xác minh tuyến mới. Nếu loa đã đúng, app báo “Đang dùng loa TV” hoặc “Đang dùng loa ngoài”. Lệnh mới thay nội dung cũ. Khi Trợ năng chưa chạy, Android có thể hiển thị thông báo ngắn mặc định.
- **Giọng nói → Tắt lệnh nói** ngừng nhận lệnh từ Google, giữ phím và thông báo. Có thể bật lại trong cùng mục.

## Cách hoạt động và giới hạn

Ứng dụng tạo khóa riêng trên TV và kết nối ADB với chính TV tại `127.0.0.1:5555`. Quyền ADB có phạm vi hệ thống. App chỉ cho phép các thao tác được định nghĩa sẵn. Có thể xóa khóa nội bộ trong phần kết nối. Không cấp quyền root hay WRITE_SECURE_SETTINGS. App không thay đổi trợ lý hoặc launcher mặc định.

Đầu ra quang được điều khiển qua dịch vụ âm thanh Android trên firmware này. App kiểm tra thiết bị thực tế, luồng nhạc, đường phát khi hoạt động hoặc chính sách phát tiếp theo khi nghỉ. Nếu không xác minh được sau khi chuyển, app cố gắng khôi phục đầu ra ban đầu. TV không kiểm tra được dây quang, bộ giải mã và loa ở đầu bên kia. Hãy nghe trực tiếp khi kiểm tra phần đó.

Nút micro vẫn thuộc Google. Đổi loa không tự thu âm, không lưu câu nói. Dịch vụ Trợ năng chỉ đăng ký sự kiện cửa sổ của Google trên TV. Chế độ **Xác nhận bằng ADB nội bộ** kiểm tra một kết quả cuối trong nhật ký của Google trên TV khi thấy lệnh phù hợp. Câu nhận dạng và chữ trên đúng cửa sổ Google đang hoạt động phải khớp. App yêu cầu Android dừng ứng dụng Google cho lượt đó và điều khiển loa. Micro có thể cần vài giây để sẵn sàng trở lại. Google đôi khi vẫn có thể xử lý câu lệnh. Bản cập nhật Google hoặc firmware có thể làm thay đổi khả năng nhận lệnh.

Trong **Giọng nói → Chế độ**, hai phương án dự phòng là **Đóng bảng Google sớm** và **Không đóng Google**. Hai chế độ này dựa vào chữ trên màn hình và không đọc nhật ký. Google có thể tìm kiếm hoặc trả lời cùng lúc.

## Dựng từ mã nguồn

Dùng Windows, PowerShell 7, JDK 17 trở lên, Android SDK Platform 35 và Build Tools 35.0.0. Đặt `ANDROID_HOME` hoặc dùng SDK mặc định trong `%LOCALAPPDATA%\Android\Sdk`.

```powershell
.\Build-Portable.ps1
Get-ChildItem .\tests\Test-*.ps1 | ForEach-Object { & $_.FullName }
```

Bản dựng thử nằm ở `build\portable\DoiLoaTV-debug.apk`, dùng khóa thử cục bộ. Bản này chỉ dùng để cài mới trên máy thử. Các bài kiểm thử Android trên máy tính dùng SDK 35 tại đường dẫn mặc định. Kiểm thử không kết nối TV thật. Có thể tạo lại biểu tượng và ảnh bìa bằng `java tools/Build-Brand.java`.

Để ký cập nhật, dùng khóa gốc với `-KeyStorePath` và `-KeyAlias`. Truyền mật khẩu bằng biến môi trường `DOILOA_KEYSTORE_PASSWORD` và `DOILOA_KEY_PASSWORD` nếu khác nhau. Khóa ký, thông tin ADB của TV, mật khẩu và thư mục dựng không nằm trong kho. APK 3.1 giữ versionCode 3 để cài đè qua ADB và có thể quay lại [bản 3.0](releases/v3.0/DoiLoaTV-3.0.apk) cùng chữ ký.

## Kiểm tra trước khi phát hành

- Chạy bộ kiểm thử nhận lệnh, thời gian, kết quả cuối, giao thức nội bộ, tuyến âm thanh, âm báo, phản hồi và cấu trúc APK.
- Trên TV, kiểm tra phím đảo đầu ra, hai lệnh chọn đích, lặp lệnh khi đã ở đúng loa, vị trí thông báo và câu hỏi Google thông thường.
- So sánh SHA-256 của tệp phát hành với APK cài trên TV. Sau khi nâng cấp, kiểm tra còn đúng một dịch vụ Đổi loa và các phím đã gán vẫn được giữ.
