# HACHIHI Cast 1.0.1 — Offline Assets Edition (POC)
**Miễn phí • Không quảng cáo • Không tài khoản • Không chuyển dữ liệu qua cloud**

## Mục đích
Truyền màn hình Android sang Chrome/Edge của máy tính, không cài ứng dụng PC, không USB Debugging, không cần Internet *khi sử dụng*. Android cài APK một lần. Đây là dự án độc lập, không sửa HACHIHI Connect/ScreenShare hiện có.

## Cài và thử ngay
1. Cài `HACHIHI_Cast_V1.0.1_Offline_ARM_Test.apk` trên Android 8 trở lên, CPU ARM/ARM64. APK ký kiểm thử, không phải bản Google Play. Nếu Android yêu cầu, chỉ cho phép cài từ nguồn đã tải APK này; không tắt bảo vệ thiết bị.
2. Điện thoại và PC cùng LAN IPv4 (PC có thể cắm Ethernet cùng subnet). Tránh Wi-Fi khách hoặc tính năng AP/client isolation. Không cần WAN.
3. Mở HACHIHI Cast, chọn Cân bằng, nhấn **Bắt đầu chia sẻ**. Xác nhận hộp thoại Android, chọn toàn màn hình nếu được hỏi.
4. Bấm **Hiển thị QR địa chỉ LAN** nếu thiết bị xem có camera; hoặc trên PC mở URL hiện trên điện thoại, ví dụ `http://192.168.1.25:8765` (chỉ là ví dụ). Nhập PIN 6 số và nhấn Kết nối. Chrome/Edge phiên bản mới được ưu tiên.
5. Nhấn Toàn màn hình hoặc Vừa khung/Lấp đầy trên trang PC. Hình ảnh tự điều chỉnh theo khung. Nhấn **Dừng chia sẻ** trên điện thoại/notification để tắt hẳn. Ngắt trên PC chỉ kết thúc viewer, điện thoại có thể cấp một viewer mới trong cùng phiên; nếu 2 phút không có máy xem, tự dừng.
6. Thêm ô HACHIHI Cast bằng chức năng sửa Quick Settings. Chạm ô lần sau để mở app và yêu cầu quyền chia sẻ ngay. Android 14+ bắt buộc xác nhận lại mỗi phiên.

## Tìm nhanh không gõ IP
Trên Windows, giải nén source ZIP, mở `windows/Find-HACHIHI-Cast.cmd` sau khi Android đã bật chia sẻ. Công cụ dùng UDP broadcast để tìm HACHIHI Cast cùng subnet; nếu chỉ tìm thấy một thiết bị, mở URL trong trình duyệt mặc định. Nếu nhiều thiết bị, chọn một. Vẫn phải nhập PIN.
Nếu chính sách PowerShell hoặc router chặn broadcast, dùng cách gõ URL. Không cần mở cổng trên router, không chạy quyền admin. Công cụ không lưu PIN.

## Tài nguyên offline V1.0.1
- APK nhúng index.html, style.css, app.js, icon.svg, vendor/qrcode.js (qrcode-generator 1.4.4, MIT). Không tải CDN, font web, script, CSS, icon hoặc dịch vụ QR từ ngoài.
- Android nhúng ZXing Core 3.5.3 JAR. QR native và QR viewer chứa URL HTTP LAN, không chứa PIN, token hay SDP. QR phía PC chia sẻ địa chỉ receiver cho thiết bị xem khác; không phải cơ chế điện thoại quét QR PC để bắt đầu capture.
- HTTP server chỉ phục vụ danh sách tài nguyên nội bộ; CSP script/style/font/img/connect tự thân, không CDN/third-party frames. WebRTC dùng danh sách ICE server trống. Không có endpoint telemetry.
- Góp ý ngoại tuyến: trình duyệt tải file .txt; Android sao chép nội dung. Chỉ mở Google Form bên ngoài nếu người dùng bấm nút online rồi xác nhận. Không tự đính kèm dữ liệu nhạy cảm; form online cần Internet.
- Trình duyệt / OS có thể có hoạt động nền riêng ngoài phạm vi app. Không cần Internet cho tài nguyên và luồng kết nối LAN. Không phải PWA cài ngoại tuyến: trang cần APK đang mở máy chủ.
- Lần build Gradle đầu vẫn cần tải SDK, AGP, WebRTC và NanoHTTPD; đây không phải bộ công cụ build hoàn toàn offline. Hai thư viện QR đã vendor vào source và đóng gói APK.

## Tính năng V1.0.1
- Máy chủ trên điện thoại: HTTP cùng subnet + WebRTC trực tiếp, không STUN/TURN ngoài.
- Chỉ một viewer tại một thời điểm, PIN phiên ngẫu nhiên 6 số, token 192-bit, giới hạn sai PIN 5 lần/60 giây và lease 35 giây.
- Nút chạy/dừng, thông báo foreground; tự dừng khi mất Wi-Fi/IP hoặc 2 phút không viewer.
- Web viewer có thống kê độ phân giải/FPS/bitrate/jitter thực từ RTCStats, không phải độ trễ đầu-cuối; full-screen, dark/light, VI/EN, hướng dẫn, giới thiệu, điều khoản, góp ý.
- Chất lượng mục tiêu: Tiết kiệm cạnh dài tối đa 960px/20fps/1.5 Mbps; Cân bằng 1280px/30fps/3 Mbps; Cao 1920px/30fps/5 Mbps. Tự giảm theo kích thước màn hình/adaptation; các số là **trần mục tiêu**, chưa phải benchmark thực tế.

## Cấu trúc
```
app/src/main/java/com/hachihi/cast/
  MainActivity.java    giao diện Android & xin quyền
  CastService.java    foreground service, vòng đời, dừng
  PeerEngine.java     MediaProjection + WebRTC video
  CastServer.java     HTTP viewer, signaling, guard
  SessionGate.java    PIN, token, lease
  Lan.java            IPv4 LAN và lọc host ICE
  Discovery.java      UDP discovery (tùy chọn)
  CastTile.java       Quick Settings
  LanQr.java          QR URL LAN offline
app/src/main/assets/viewer/   giao diện HTML/CSS/JS/icon/vendor QR
app/libs/                     ZXing Core 3.5.3 vendored
app/src/main/assets/licenses/ thông báo bản quyền thư viện
windows/                      tìm điện thoại trong LAN
tests/                        unit test, mock DOM, browser E2E test
.github/workflows/android.yml build CI
BUILD.bat                     build trên Windows
```

## Build source trên Windows
- JDK 17+ (Android Studio bundled JDK hoặc Temurin), Android SDK Platform 36 và Build Tools 36.0.0, kết nối Internet khi tải dependency lần đầu.
- Mở thư mục gốc dự án trong Android Studio và để Gradle sync. Hoặc đặt JAVA_HOME/ANDROID_HOME đúng SDK rồi chạy BUILD.bat.
- Gradle wrapper 8.13, AGP 8.13.2, WebRTC SDK 150.7871.10, NanoHTTPD 2.3.1.
- APK debug ở app/build/outputs/apk/debug/app-debug.apk. Gradle source không kèm cache dependency.
- GitHub Actions build test APK khi push main/chạy workflow thủ công; chưa chạy workflow thực tế tại thời điểm bàn giao.
- APK nghiệm thu gửi kèm được build trực tiếp bằng ECJ, Android SDK aapt2/D8/zipalign/apksigner do môi trường không có JDK javac. Cùng Java source, resource và ba dependency như Gradle, API 26/36. APK ARM có hai ABI; Gradle build mặc định tạo universal.
- **Signing:** APK được ký bằng khóa thử nghiệm riêng, không cung cấp khóa riêng. APK 1.0.1 ký bằng khóa kiểm thử mới, khác 1.0.0; gỡ bản 1.0.0 rồi cài nếu Android báo không tương thích chữ ký. Khi chuyển qua khóa phát hành của anh cũng cần giữ nguyên khóa trong các bản sau. Không dùng khóa test để phát hành public. Giữ keystore release riêng cho các bản nâng cấp chính thức.

## An toàn & giới hạn
- Chỉ dùng Wi-Fi/LAN tin cậy. Media WebRTC dùng DTLS-SRTP, nhưng HTTP signaling/PIN chưa có TLS và có thể bị nghe lén hoặc thay đổi bởi người trên mạng. PIN **không** thay cho xác thực mã hóa. Không dùng mạng công cộng, không NAT forward, không dùng VPN/cross-subnet ở V1. Không tự xuất bản lên Internet.
- Không xin RECORD_AUDIO, không có âm thanh hệ thống/mic, không điều khiển Android từ PC, không iPhone. Không lưu ảnh/video, không tích hợp analytics/quảng cáo. Nội dung DRM/FLAG_SECURE có thể đen do hệ điều hành.
- QR có trên Android và viewer, dùng để mở URL LAN trên thiết bị xem; không phải QR ghép nối ngược, không bỏ PIN. Trình duyệt web không được cài như PWA offline vì origin HTTP LAN không phải secure context; nguồn web luôn được phục vụ khi APK đang hoạt động.
- Tùy thiết bị, firmware, card Wi-Fi, chính sách browser, mDNS và codec hardware, kết nối có thể không thành công. Chưa có kết quả đo độ trễ/FPS trên điện thoại thật.
- Chỉ mở góp ý Google Form khi người dùng chọn chức năng online và xác nhận; góp ý cục bộ không cần Internet.
- Trước khi public: xác minh NOTICE toàn bộ native dependency WebRTC và nghĩa vụ giấy phép, đánh giá TLS/pairing xác thực hai chiều, resource limits, kiểm tra Android mới.
- Không triển khai audio bằng cách lách quyền. Âm thanh playback cần AudioPlaybackCapture API Android 10+, quyền phù hợp và ứng dụng nguồn cho phép; làm ở phiên bản sau.

## Không cài APK trên điện thoại
Bản 1.0.1 vẫn cần APK do Android cấp quyền MediaProjection cho app. Muốn không APK: Samsung Smart View/Miracast tới Windows Wireless Display (PC cần phần cứng/driver hỗ trợ); iPhone AirPlay cần bộ nhận phù hợp. Các chế độ đó là module độc lập, **chưa tích hợp** trong APK này.

## Tài liệu tham chiếu
- Android MediaProjection: https://developer.android.com/media/grow/media-projection
- Android 14: https://developer.android.com/about/versions/14/behavior-changes-14
- Android Gradle plugin: https://developer.android.com/build/releases/gradle-plugin
- WebRTC Android SDK: https://github.com/webrtc-sdk/android
- WebRTC upstream: https://webrtc.googlesource.com/src/
- NanoHTTPD: https://github.com/NanoHttpd/nanohttpd
- Browser RTC: https://developer.mozilla.org/en-US/docs/Web/API/RTCPeerConnection

- qrcode-generator: https://github.com/kazuhikoarase/qrcode-generator
- ZXing: https://github.com/zxing/zxing
