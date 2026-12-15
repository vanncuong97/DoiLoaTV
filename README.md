<p align="center"><img src="res/drawable-nodpi/banner.png" alt="Audio Switch trên Xiaomi Google TV" width="460"></p>

# Audio Switch 3.6

Chuyển giữa loa tích hợp và cổng quang S/PDIF khi đang xem TV. Dùng phím remote, nút micro Google hoặc mở ứng dụng. Lệnh chuyển loa chạy nền, không mở Cài đặt và không gửi lệnh tạm dừng video.

**Yêu cầu** — Android TV hoặc Google TV từ Android 14 (API 34), có ADB yêu cầu xác thực tại `127.0.0.1:5555`. Từ bản 3.5, ứng dụng cho phép kết nối ADB trên các mẫu TV khác và kiểm tra riêng khả năng điều khiển âm thanh. Đã thử tính năng chuyển loa trên Xiaomi MiTV-MOEU0 (`ladybird`) chạy Android 14.

[**Tải APK 3.6 đã ký**](releases/v3.6/AudioSwitch-3.6.apk) · [Đối chiếu SHA-256](releases/v3.6/SHA256SUMS.txt)

Từ bản 3.4, **Đổi loa** có tên mới là **Audio Switch** trên màn hình chính và trong mục Trợ năng. Ứng dụng giữ nguyên tên gói `vn.cuong.doiloa`, biểu tượng [Loa hai chiều](tools/DoiLoa-01.svg) và các lệnh tiếng Việt, kể cả “Đổi loa”.

## Cài đặt và nâng cấp

1. Khi nâng cấp từ bản 2.9, 3.0, 3.1, 3.2, 3.3, 3.4 hoặc 3.5 cùng chữ ký, cài đè để giữ phím, trạng thái bật tắt và khóa ADB. Không gỡ bản cũ. Với ADB, chọn đúng TV bằng `adb devices -l`, sau đó chạy `adb -s SERIAL install -r releases/v3.6/AudioSwitch-3.6.apk` với SERIAL của TV.
2. Mở **Audio Switch**. Nếu chưa kết nối, TV cần hỗ trợ ADB có xác thực trên cổng 5555. Chọn **Kết nối ADB** rồi đối chiếu mã khóa hiện trên TV với mã mà Audio Switch vừa hiển thị. Nếu thấy trùng và tin tưởng ứng dụng, chọn **Luôn cho phép** để kết nối được ở các lần sau. Chỉ duy trì ADB trên mạng tin cậy. Không cần máy tính sau khi kết nối thành công.
3. Vào **Trợ năng → Audio Switch**. Từ bản 3.0, ứng dụng chỉ đăng ký một dịch vụ cho phím tắt, thông báo và lệnh nói. Nếu Android giữ quyền của dịch vụ giọng nói cũ thì không cần bật lại. Nếu nâng cấp từ bản chỉ bật dịch vụ phím, hãy kiểm tra mục này.
4. **Phím remote** có ba dòng. Chọn một dòng rồi nhấn nút muốn gán. Nhấn OK lần nữa để bỏ gán, hoặc Quay lại để hủy. App sẽ hỏi trước khi chuyển một phím đã dùng sang tác vụ khác.

## Kiểm tra TV khác

1. Chọn **ADB nội bộ → Thông tin TV** để xem mẫu máy, phiên bản Android, trạng thái và mã kiểm tra. Nếu cần hỗ trợ, chỉ gửi những thông tin này. Không gửi mã khóa ADB.
2. Nếu **Cần cấp quyền**, xác nhận khóa của ứng dụng trên chính TV. Nếu **Chưa kết nối**, kiểm tra TV có hỗ trợ ADB xác thực ở cổng 5555 hay không. Chế độ gỡ lỗi Wi-Fi chỉ dùng mã ghép đôi và cổng động chưa được hỗ trợ.
3. Sau khi kết nối, app kiểm tra đầu ra hiện tại mà không tự chuyển loa. Trên mẫu chưa thử, nếu app đã nhận ra một đầu ra, hãy chọn đầu ra còn thiếu (Loa TV hoặc S/PDIF) trong cài đặt âm thanh của TV rồi quay lại app. Mã 32 cần xác minh loa TV, mã 33 cần xác minh S/PDIF. App ghi nhớ kết quả trên TV và kiểm tra lại khi hệ thống đổi bản dựng.
4. Nếu gặp mã 30, hệ thống thiếu hoặc từ chối giao diện điều khiển. Mã 31 là chưa xác minh được đường âm thanh. Mã 34 là không đọc được đầu ra từ trình điều khiển. Thử lại trên Loa TV hoặc S/PDIF, có tiếng, rồi chọn **Thông tin TV → Kiểm tra lại**. Một số TV không cung cấp dữ liệu cần thiết. **Đã kết nối** chỉ xác nhận ADB. Phím tắt và lệnh Google chỉ hoạt động khi đã xác minh được đầu ra.

## Sử dụng

| Tác vụ | Lệnh mẫu bằng nút micro Google |
| --- | --- |
| Chọn loa TV | “Loa TV”, “Chuyển qua loa TV” |
| Chọn cổng quang | “Loa ngoài”, “Đổi sang loa ngoài” |
| Đảo đầu ra | “Đổi loa” |

- **Giọng nói** là công tắc bật hoặc tắt lệnh đổi loa từ nút micro Google. Chọn ô này và bấm OK. Phím remote và phần đọc thông báo hoạt động độc lập.
- **Thông báo** có ba công tắc cho **Hiển thị trên màn hình**, **Âm báo** và **Đọc thông báo**. Dùng lên/xuống để chọn, OK để đổi trạng thái, trái để tắt hoặc phải để bật. Các thay đổi được lưu ngay.
- **Đọc thông báo** phát câu tiếng Việt lưu sẵn trong APK. Phần đọc hoạt động ngoại tuyến và độc lập với bộ đọc Google trên TV. Nhận lệnh bằng nút micro vẫn dùng trợ lý Google.
- Khi chuyển thành công, app đọc “Đã chuyển qua loa TV” hoặc “Đã chuyển ra loa ngoài”. Nếu loa đang dùng đã khớp lệnh, app đọc “Đang sử dụng loa TV” hoặc “Đang sử dụng loa ngoài”. Không phát câu xác nhận nếu chưa xác minh được đầu ra. Khi TV tắt tiếng, app giữ nguyên chế độ im lặng.
- Thông báo trượt lên ở giữa màn hình, cách đáy khoảng 13%. Ứng dụng dùng nền xám bán trong suốt, chữ trắng có bóng nhẹ và chiều cao tối thiểu 40 dp. Dấu tích chỉ hiện sau khi xác minh tuyến mới. Nếu loa đã đúng, app báo “Đang sử dụng loa TV” hoặc “Đang sử dụng loa ngoài”. Lệnh mới thay nội dung cũ. Khi Trợ năng chưa chạy, Android có thể hiển thị thông báo ngắn mặc định.

## Trạng thái trên màn hình chính

- **Trợ năng** hiển thị “Hoạt động” khi dịch vụ của Audio Switch đã sẵn sàng, “Chưa bật” nếu chưa bật trong hệ thống hoặc “Đang kết nối” trong lúc chờ. Nếu sau 6 giây vẫn chưa sẵn sàng, app báo “Mất kết nối”. Chọn ô này để mở cài đặt Trợ năng.
- **ADB nội bộ** hiển thị “Đang kết nối” trong lúc kiểm tra, “Đã kết nối” khi xác nhận thành công, hoặc tình trạng cụ thể khi cần cấp quyền, chờ xác nhận, mất kết nối hay lỗi khóa. Chọn ô này để quản lý kết nối.
- ADB kết nối theo từng lần sử dụng. Trạng thái cho biết kết quả kiểm tra gần nhất. Khi màn hình chính đang mở và có tiêu điểm, app định kỳ xác thực lại mà không chạy lệnh đổi loa hoặc hiện yêu cầu cấp quyền. Kiểm tra định kỳ dừng khi rời app.

## Cách hoạt động và giới hạn

Ứng dụng tạo khóa riêng trên TV và kết nối ADB với chính TV tại `127.0.0.1:5555`. Quyền ADB có phạm vi hệ thống. App chỉ cho phép các thao tác được định nghĩa sẵn. Có thể xóa khóa nội bộ trong phần kết nối. Không cấp quyền root hay WRITE_SECURE_SETTINGS. App không thay đổi trợ lý hoặc launcher mặc định.

Đầu ra quang được điều khiển qua dịch vụ âm thanh Android trên firmware này. App kiểm tra thiết bị thực tế, luồng nhạc, đường phát khi hoạt động hoặc chính sách phát tiếp theo khi nghỉ. Nếu không xác minh được sau khi chuyển, app cố gắng khôi phục đầu ra ban đầu. Trên bản hệ thống MiTV-MOEU0 đã thử, Xiaomi có thể chuyển đường phát xong nhưng Android từ chối lưu một cài đặt liên quan. Khi nhận đúng lỗi này và thiết bị đã đổi, app xác minh lại đường phát hai lần, không thử ghi cài đặt bị từ chối. Lựa chọn có thể không giữ sau khi khởi động lại. TV không kiểm tra được dây quang, bộ giải mã và loa ở đầu bên kia. Hãy nghe trực tiếp khi kiểm tra phần đó.

Nút micro vẫn thuộc Google. Audio Switch không tự thu âm, không lưu câu nói. Dịch vụ Trợ năng chỉ đăng ký sự kiện cửa sổ của Google trên TV. Audio Switch dùng ADB nội bộ để kiểm tra một kết quả cuối trong nhật ký của Google trên TV khi thấy lệnh phù hợp. Câu nhận dạng và chữ trên đúng cửa sổ Google đang hoạt động phải khớp. App yêu cầu Android dừng ứng dụng Google cho lượt đó và điều khiển loa. Micro có thể cần vài giây để sẵn sàng trở lại. Google đôi khi vẫn có thể xử lý câu lệnh. Bản cập nhật Google hoặc firmware có thể làm thay đổi khả năng nhận lệnh.

## Âm thanh thông báo

Bốn tệp Ogg Vorbis trong [res/raw](res/raw) có một kênh, tần số 24 kHz. Giọng nữ Quỳnh Anh được tổng hợp trên máy tính bằng [TinyVoca-Vi v0.2.2](https://huggingface.co/datmt24/tiny-voca-vi) của datmt24, dựa trên các giọng mẫu [VieNeu-TTS v3 Turbo](https://huggingface.co/pnnbao-ump/VieNeu-TTS-v3-Turbo). APK chỉ chứa các câu đọc đã tạo. Không cần cài mô hình, tải dữ liệu giọng hay cấp quyền micro. Giấy phép mô hình [Apache 2.0](https://huggingface.co/datmt24/tiny-voca-vi/blob/main/LICENSE).

## Dựng từ mã nguồn

Dùng Windows, PowerShell 7, JDK 17 trở lên, Android SDK Platform 35 và Build Tools 35.0.0. Đặt `ANDROID_HOME` hoặc dùng SDK mặc định trong `%LOCALAPPDATA%\Android\Sdk`.

```powershell
.\Build-Portable.ps1
Get-ChildItem .\tests\Test-*.ps1 | ForEach-Object { & $_.FullName }
```

Bản dựng thử nằm ở `build\portable\DoiLoaTV-debug.apk`, dùng khóa thử cục bộ. Bản này chỉ dùng để cài mới trên máy thử. Các bài kiểm thử Android trên máy tính dùng SDK 35 tại đường dẫn mặc định. Kiểm thử không kết nối TV thật. Để tạo lại biểu tượng từ tệp SVG, chạy `.\tools\Build-Icon.ps1` trong PowerShell 7 trên Windows. Sau đó chạy `java tools/Build-Brand.java` để dựng ảnh bìa từ biểu tượng mới và phông Segoe UI.

Để ký cập nhật, dùng khóa gốc với `-KeyStorePath` và `-KeyAlias`. Truyền mật khẩu bằng biến môi trường `DOILOA_KEYSTORE_PASSWORD` và `DOILOA_KEY_PASSWORD` nếu khác nhau. Khóa ký, thông tin ADB của TV, mật khẩu và thư mục dựng không nằm trong kho. APK 3.6 giữ versionCode 3 để cài đè qua ADB và có thể quay lại [bản 3.5](releases/v3.5/AudioSwitch-3.5.apk) cùng chữ ký.

## Kiểm tra trước khi phát hành

- Chạy bộ kiểm thử nhận lệnh, thời gian, kết quả cuối, giao thức nội bộ, tuyến âm thanh, âm báo, phản hồi, trạng thái kết nối và cấu trúc ứng dụng.
- Trên TV, kiểm tra phím đảo đầu ra, hai lệnh chọn đích, lặp lệnh khi đã ở đúng loa, vị trí thông báo và câu hỏi Google thông thường.
- So sánh SHA-256 của tệp phát hành với APK cài trên TV. Sau khi nâng cấp, kiểm tra còn đúng một dịch vụ Audio Switch và các phím đã gán vẫn được giữ.
