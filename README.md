<p align="center"><img src="res/drawable-nodpi/banner.png" alt="Audio Switch trên Xiaomi Google TV" width="460"></p>

# Audio Switch 4.0 Preview 3

Chuyển giữa loa tích hợp và cổng quang S/PDIF khi đang xem TV. Dùng phím remote, nút micro Google hoặc mở ứng dụng. Lệnh chuyển loa chạy nền, không mở Cài đặt và không gửi lệnh tạm dừng video.

**Mã Downloader của bản 4.0 Preview 3** · [**3528560**](https://aftv.news/3528560)

Mở Downloader trên TV, nhập `3528560` vào ô địa chỉ rồi chọn **Go** để tải `AudioSwitch-4.0-preview3.apk`.

[**Tải APK 4.0 Preview 3**](https://raw.githubusercontent.com/vanncuong97/DoiLoaTV/main/releases/v4.0-preview3/AudioSwitch-4.0-preview3.apk) · [SHA-256](releases/v4.0-preview3/SHA256SUMS.txt) · [Kết quả kiểm thử](releases/v4.0-preview3/README.md) · [Bản 3.9](releases/v3.9/README.md)

Đây là **bản thử nghiệm** cho Android TV và Google TV từ Android 9 (API 28). Audio Switch kiểm tra khả năng kết nối ADB và đầu ra âm thanh trên từng TV. Khi mở ứng dụng, ô **ADB nội bộ** hiển thị “Đang kiểm tra” trước khi báo kết quả.

**Cài đặt** — APK dùng cùng tên gói, chữ ký và mã phiên bản với bản 3.9. Có thể cài đè để giữ thiết lập nếu TV cho phép. Play Protect hoặc Android có thể giới hạn cài đặt và Trợ năng đối với ứng dụng tải ngoài. Hãy giữ các cơ chế bảo vệ của TV.

## Khả năng tương thích

- **Android 9 trở lên** có thể cài app. Đổi loa trong ứng dụng, gán phím remote và đọc câu báo tiếng Việt cần TV hỗ trợ đường âm thanh tương ứng. Để nhận phím khi đang xem phim, hãy bật Trợ năng cho Audio Switch.
- **Android 9 đến 12L** dùng phím remote thay cho lệnh micro. Mục Giọng nói ghi “Cần Android 13+”. Đọc thông báo vẫn là tùy chọn riêng trong mục Thông báo.
- **Android 13 trở lên** có thêm tùy chọn nhận lệnh từ Google nếu ứng dụng Google và hệ thống có các chức năng cần thiết.
- **Trợ năng** được bật trong Cài đặt của TV. Riêng hồ sơ chính trên Android 14 có thêm lựa chọn kích hoạt trong app sau khi người dùng xác nhận.

## Kiểm tra TV Xiaomi

Ứng dụng dùng cùng điều kiện kiểm tra cho mọi model. Tên máy và mã thiết bị chỉ xuất hiện trên màn hình Thông tin TV. Để sử dụng cần Android TV hoặc Google TV từ Android 9 (API 28), có ADB xác thực trên 127.0.0.1 cổng 5555 và giao diện điều khiển âm thanh phù hợp. Chưa có ghép đôi ADB bằng mã Wi-Fi và cổng động.

1. Mở Audio Switch và chọn **Kết nối ADB** nếu cần. Chỉ cho phép khi tin tưởng app và mã khóa trong hai hộp thoại trùng nhau. ADB có quyền điều khiển hệ thống. Dùng trên mạng tin cậy.
2. Chọn **Thông tin TV** để xem riêng trạng thái ADB, âm thanh và Trợ năng. Chỉ cần ghi tên model, phiên bản Android và mã kiểm tra, không chia sẻ mã khóa.
3. Khi đã xác minh loa hiện tại và hệ thống khai báo hỗ trợ cả loa TV lẫn S/PDIF trên cùng mô-đun đầu ra, app cho phép thử đổi loa. Nếu chưa đủ dữ liệu, chọn đầu ra còn thiếu một lần trong cài đặt âm thanh của TV rồi quay lại app. Mã 32 cần thử loa TV. Mã 33 cần thử S/PDIF nếu có. Dữ liệu đã quan sát được lưu theo bản hệ thống của từng TV.
4. Mã 21 hoặc 28 cho biết kết nối ADB chưa phù hợp. Mã 23, 24, 26, 27 liên quan đến khóa hoặc xác nhận. Mã 29, 30, 31, 34 liên quan đến lệnh âm thanh hoặc dữ liệu đầu ra. Không thay đổi thiết lập bảo mật của TV để xử lý các mã này.
5. Có thể đổi loa trong app trước. Trên Android 14, việc kích hoạt Trợ năng ngay trong app cần hồ sơ chính, kết nối và đầu ra đã được xác minh. Dịch vụ nhận phím đã gán, hiển thị thông báo và có thể đọc lệnh trên giao diện Google khi bật tính năng giọng nói. Khi chọn **Đồng ý kích hoạt**, app dùng ADB nội bộ để cho phép cài đặt bị hạn chế riêng cho chính nó nếu cần và bật dịch vụ. Có thể tắt trong cài đặt Trợ năng của TV.
6. Khi thử với phim, kiểm tra loa TV, S/PDIF, rồi quay lại loa ban đầu. Xác nhận âm thanh bằng tai, hình ảnh không bị gián đoạn và mỗi lệnh chỉ có một thông báo. Nếu dùng HDMI ARC, Bluetooth hoặc nhiều đầu ra cùng lúc, app có thể từ chối thao tác để tránh đổi nhầm.

## Sử dụng

| Tác vụ | Lệnh mẫu bằng nút micro Google |
| --- | --- |
| Chọn loa TV | “Loa TV”, “Chuyển qua loa TV” |
| Chọn cổng quang | “Loa ngoài”, “Đổi sang loa ngoài” |
| Đảo đầu ra | “Đổi loa” |

- **Giọng nói** trên Android 13 trở lên là công tắc bật hoặc tắt lệnh đổi loa từ nút micro Google. Chọn ô này và bấm OK. Phím remote và phần đọc thông báo hoạt động độc lập.
- **Thông báo** có ba công tắc cho **Hiển thị trên màn hình**, **Âm báo** và **Đọc thông báo**. Dùng lên/xuống để chọn, OK để đổi trạng thái, trái để tắt hoặc phải để bật. Các thay đổi được lưu ngay.
- **Đọc thông báo** phát câu tiếng Việt lưu sẵn trong APK. Phần đọc hoạt động ngoại tuyến và độc lập với bộ đọc Google trên TV. Nhận lệnh bằng nút micro vẫn dùng trợ lý Google.
- Khi chuyển thành công, app đọc “Đã chuyển qua loa TV” hoặc “Đã chuyển ra loa ngoài”. Nếu loa đang dùng đã khớp lệnh, app đọc “Đang sử dụng loa TV” hoặc “Đang sử dụng loa ngoài”. Không phát câu xác nhận nếu chưa xác minh được đầu ra. Khi TV tắt tiếng, app giữ nguyên chế độ im lặng.
- Thông báo trượt lên ở giữa màn hình, cách đáy khoảng 13%. Ứng dụng dùng nền xám bán trong suốt, chữ trắng có bóng nhẹ và chiều cao tối thiểu 40 dp. Dấu tích chỉ hiện sau khi xác minh tuyến mới. Nếu loa đã đúng, app báo “Đang sử dụng loa TV” hoặc “Đang sử dụng loa ngoài”. Lệnh mới thay nội dung cũ. Khi Trợ năng chưa chạy, Android có thể hiển thị thông báo ngắn mặc định.

## Trạng thái trên màn hình chính

- **Trợ năng** hiển thị “Hoạt động” khi dịch vụ của Audio Switch đã sẵn sàng, “Chưa bật” nếu chưa bật trong hệ thống hoặc “Đang kết nối” trong lúc chờ. Nếu sau 6 giây vẫn chưa sẵn sàng, app báo “Mất kết nối”. Khi đã hoạt động, chọn ô này để quản lý dịch vụ trong Cài đặt.
- **ADB nội bộ** hiển thị “Đang kiểm tra” khi mở lại app hoặc kiểm tra đầu ra. Xác thực thành công sẽ hiện “Đã kết nối”. Nếu chưa có khóa, app báo “Cần cấp quyền”. Khi bạn bấm Kết nối để xin quyền, app hiện “Chờ xác nhận”. Việc kiểm tra tự động không yêu cầu cấp lại quyền và không đổi loa.
- ADB kết nối theo từng lần sử dụng. Trạng thái cho biết kết quả kiểm tra gần nhất. Khi màn hình chính đang mở và có tiêu điểm, app định kỳ xác thực lại mà không chạy lệnh đổi loa hoặc hiện yêu cầu cấp quyền. Việc kiểm tra của màn hình này dừng khi rời app. Khi Trợ năng hoạt động, dịch vụ kiểm tra lúc bắt đầu và có thể thử lại sau lỗi tạm thời với khoảng chờ tăng dần, tối đa một lần mỗi phút khi đã đạt giới hạn chờ. Việc này dừng khi trạng thái đã được xác minh, cần cấp quyền hoặc dịch vụ bị ngắt.

## Cách hoạt động và giới hạn

Ứng dụng tạo khóa riêng trên TV và kết nối ADB với chính TV tại `127.0.0.1:5555`. Quyền ADB có phạm vi hệ thống. App chỉ cho phép các thao tác được định nghĩa sẵn. Có thể xóa khóa nội bộ trong phần kết nối. Không cấp quyền root hay WRITE_SECURE_SETTINGS. App không thay đổi trợ lý hoặc launcher mặc định.

App chọn cách gọi dịch vụ âm thanh phù hợp với bản hệ thống. Trên Android 9–12, app đối chiếu mã đầu ra, thiết bị phát, trạng thái hoạt động và luồng nhạc. Khi có nhiều đầu ra mà app chưa phân biệt được, app dừng kiểm tra để tránh đổi nhầm. App kiểm tra thiết bị thực tế, luồng nhạc, đường phát khi hoạt động hoặc chính sách phát tiếp theo khi nghỉ. Nếu không xác minh được sau khi chuyển, app cố gắng khôi phục đầu ra ban đầu. Trên bản hệ thống MiTV-MOEU0 đã thử, Xiaomi có thể chuyển đường phát xong nhưng Android từ chối lưu một cài đặt liên quan. Khi nhận đúng lỗi này và thiết bị đã đổi, app xác minh lại đường phát hai lần, không thử ghi cài đặt bị từ chối. Lựa chọn có thể không giữ sau khi khởi động lại. TV không kiểm tra được dây quang, bộ giải mã và loa ở đầu bên kia. Hãy nghe trực tiếp khi kiểm tra phần đó.

Nút micro vẫn thuộc Google. Audio Switch không tự thu âm, không lưu câu nói. Dịch vụ Trợ năng chỉ đăng ký sự kiện cửa sổ của Google trên TV. Audio Switch dùng ADB nội bộ để kiểm tra một kết quả cuối trong nhật ký của Google trên TV khi thấy lệnh phù hợp. Câu nhận dạng và chữ trên đúng cửa sổ Google đang hoạt động phải khớp. App yêu cầu Android dừng ứng dụng Google cho lượt đó và điều khiển loa. Micro có thể cần vài giây để sẵn sàng trở lại. Google đôi khi vẫn có thể xử lý câu lệnh. Bản cập nhật Google hoặc firmware có thể làm thay đổi khả năng nhận lệnh.

## Âm thanh thông báo

Bốn câu tiếng Việt trong [res/raw](res/raw) được xuất trực tiếp từ bộ đọc Google trên Android bằng giọng `vi-vn-x-gft-network` đã dùng ở bản 3.5. Từ bản 3.7, app lưu âm thanh Ogg Vorbis một kênh ở 48 kHz và thêm khoảng lặng ngắn ở đầu để loa quang có thời gian nhận tín hiệu. Ứng dụng phát tệp cục bộ, không gọi dịch vụ đọc của Google. Công tắc **Đọc thông báo** hoạt động độc lập với **Giọng nói** dùng cho lệnh từ micro.

## Dựng từ mã nguồn

Dùng Windows, PowerShell 7, JDK 17 trở lên, Android SDK Platform 35 và Build Tools 35.0.0. Đặt `ANDROID_HOME` hoặc dùng SDK mặc định trong `%LOCALAPPDATA%\Android\Sdk`.

```powershell
.\Build-Portable.ps1
Get-ChildItem .\tests\Test-*.ps1 | ForEach-Object { & $_.FullName }
```

Bản dựng thử nằm ở `build\portable\DoiLoaTV-debug.apk`, dùng khóa thử cục bộ. Bản này chỉ dùng để cài mới trên máy thử. Các bài kiểm thử Android trên máy tính dùng SDK 35 tại đường dẫn mặc định. Kiểm thử không kết nối TV thật. Để tạo lại biểu tượng từ tệp SVG, chạy `.\tools\Build-Icon.ps1` trong PowerShell 7 trên Windows. Sau đó chạy `java tools/Build-Brand.java` để dựng ảnh bìa từ biểu tượng mới và phông Segoe UI.

Để ký cập nhật, dùng khóa gốc với `-KeyStorePath` và `-KeyAlias`. Truyền mật khẩu bằng biến môi trường `DOILOA_KEYSTORE_PASSWORD` và `DOILOA_KEY_PASSWORD` nếu khác nhau. Khóa ký, thông tin ADB của TV, mật khẩu và thư mục dựng không nằm trong kho. Bản thử dùng versionCode 4 cùng với bản 3.9 để hỗ trợ thử nghiệm. Cần tăng mã phiên bản khi phát hành bản ổn định tiếp theo.
