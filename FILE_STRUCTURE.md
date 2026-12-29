# HACHIHI Cast — Danh sách file và chức năng

Tài liệu liệt kê toàn bộ file trong dự án **HACHIHI Cast** (`com.hachihi.cast`, `versionName = 1.0.1`, `versionCode = 101`) kèm vai trò và các chức năng chính của từng file.

---

## 1. Mã nguồn Android (`app/src/main/java/com/hachihi/cast/`)

| File | Chức năng chính |
|---|---|
| `MainActivity.java` | Màn hình chính của ứng dụng: quản lý thanh tiêu đề (logo, đổi ngôn ngữ `EN/VI`, nút **Palette** chọn 6 chế độ giao diện, nút toàn màn hình), **Bottom Navigation Bar** 2 tab (*Chia sẻ* / *Giới thiệu*), hiển thị trạng thái kết nối, URL LAN, mã PIN (có nút mắt ẩn/hiện), các nút hành động (*Sao chép URL*, *Chia sẻ URL*, *Hiển thị QR*), dropdown chất lượng hình ảnh có viền, nút CTA gộp **Bắt đầu / Dừng chia sẻ**, dialog QR/Wi-Fi/xác nhận mở Google Form, xử lý quyền `MediaProjection`, Quick Settings tile intent, edge-to-edge `WindowInsets`, giữ nguyên trạng thái khi đổi theme/ngôn ngữ (không nháy trắng), lưu `SharedPreferences`, và tối ưu điều hướng D-pad cho Android TV / TV Box. |
| `AboutTabBuilder.java` | Dựng giao diện tab **Giới thiệu & Hướng dẫn** gồm 4 card: (1) Tổng quan & 3 bước kết nối + mẹo khắc phục nhanh (Wi-Fi cùng mạng, tắt AP Isolation/VPN); (2) Thông tin phiên bản đọc động từ `BuildConfig`, đơn vị phát triển (`Phòng kỹ thuật hachihi.vn`), hotline & support (bấm gọi qua `ACTION_DIAL` trên điện thoại, tự chuyển thành dòng thông tin tĩnh trên Android TV); (3) Phản hồi / Báo lỗi qua Google Form (có fallback sao chép link) và nút sao chép thông tin chẩn đoán; (4) Accordion *Điều khoản sử dụng* xem ngoại tuyến. |
| `UiTheme.java` | Hệ thống màu và thành phần UI dùng chung: 4 bảng màu đạt tương phản ≥ 4.5:1 (**Ban ngày**, **Ban đêm**, **Bình minh**, **Hoàng hôn**), tự nhận diện chế độ TV qua `UiModeManager`, nạp chuỗi song ngữ VI/EN động qua `createConfigurationContext`, tạo drawable bo góc / Material ripple kèm **viền focus `2.5dp`** cho remote D-pad, builder cho Card / Header button / Outlined button / Filled button / Step row / Dialog đồng bộ theme, và popup **Theme Selector 6 mục** có mẫu màu + dấu tick. |
| `ThemeMode.java` | Enum định nghĩa 6 chế độ giao diện (`DAY`, `NIGHT`, `DAWN`, `DUSK`, `AUTO_TIME`, `SYSTEM`), chuyển đổi từ khóa lưu trong `SharedPreferences` (tương thích ngược với khóa `dark` cũ), và tự phân giải chế độ `AUTO_TIME` theo khung giờ (`06–11h` Bình minh, `11–17h` Ban ngày, `17–20h` Hoàng hôn, `20–06h` Ban đêm) cùng `SYSTEM` theo Light/Dark của OS. |
| `CastService.java` | Foreground service (`mediaProjection`) quản lý toàn bộ vòng đời phiên chia sẻ: tạo thông báo thường trực có nút *Dừng*, khởi tạo `Lan`, `PeerEngine`, `CastServer`, `Discovery`; xóa tham chiếu `Intent` cấp quyền sau khi dùng; theo dõi mạng mỗi giây (tự dừng nếu đổi IP/mất Wi-Fi); xử lý tự dừng sau 2 phút không có thiết bị xem (`IDLE_TIMEOUT`); gọi `CastServer.tick()` để dọn lease rớt mạng; dùng `stopForeground(STOP_FOREGROUND_REMOVE)` và đồng bộ trạng thái Quick Settings tile qua `requestListeningState`. |
| `PeerEngine.java` | Lõi quay màn hình và truyền video WebRTC (`ScreenCapturerAndroid` + `PeerConnectionFactory`): ép kích thước/FPS/bitrate theo 3 mức chất lượng (`960px/20fps/1.5Mbps`, `1280px/30fps/3Mbps`, `1920px/30fps/5Mbps`), đặt `DegradationPreference.BALANCED` và `minBitrateBps` để tự hạ tải khi nghẽn, lọc ứng viên LAN IPv4 cục bộ, rút ngắn chờ ICE non-trickle khi đã có ứng viên IPv4 hợp lệ, theo dõi trạng thái `FAILED`/`CLOSED`/`DISCONNECTED` (`staleOwner`) để giải phóng phiên nhanh, hỗ trợ resize khi xoay màn hình và giải phóng tài nguyên an toàn khi đóng. |
| `CastServer.java` | Máy chủ HTTP nội bộ (`NanoHTTPD`, cổng `8765`, bind theo IPv4 LAN): chỉ cho phép truy cập từ cùng subnet LAN và đúng `Host`/`Origin`; phục vụ tài nguyên web viewer đã đóng gói offline kèm CSP chặt (`no CDN`); cung cấp API `/api/status` (phiên bản lấy từ `BuildConfig.VERSION_NAME`), `/api/offer`, `/api/heartbeat`, `/api/leave`; đồng bộ `SessionGate` với `PeerEngine` trong `tick()` để tự giải phóng token khi viewer rớt mạng/F5. |
| `SessionGate.java` | Quản lý phiên 1 viewer: sinh PIN ngẫu nhiên 6 số và token 192-bit, so sánh hằng thời gian (`MessageDigest.isEqual`) cho PIN và token, giới hạn sai PIN 5 lần/60 giây (tự reset khi ghép nối đúng), lease heartbeat 35 giây, và khóa `synchronized` an toàn giữa luồng HTTP và luồng `tick()`. |
| `Lan.java` | Quét địa chỉ IPv4 LAN từ `ConnectivityManager`: ưu tiên mạng Wi-Fi/Ethernet đang active và địa chỉ nội bộ RFC1918 (`10.x`, `172.16–31.x`, `192.168.x`), kiểm tra subnet (`contains`), và lọc SDP offer (`localOffer`) để chỉ giữ ứng viên `host` cùng subnet hoặc mDNS `.local`. |
| `LanQr.java` | Xác thực URL HTTP IPv4 LAN thuần (chặn userinfo, query, fragment, giao thức ngoài HTTP) và tạo ma trận mã QR bằng ZXing Core offline — đảm bảo **không bao giờ chứa PIN hay token**. |
| `Discovery.java` | Máy chủ UDP cổng `8766` tùy chọn hỗ trợ công cụ dò LAN trên Windows: nhận gói `HACHIHI_CAST_DISCOVER_V1` trong cùng subnet và chỉ phản hồi IP:cổng HTTP (`HACHIHI_CAST_V1 <ip>:<port>`), không gửi PIN hay video. |
| `CastTile.java` | Quick Settings Tile (`TileService`): hiển thị trạng thái đang phát/tắt trên thanh công cụ nhanh Android và mở thẳng `MainActivity` kèm cờ `tile=true` để yêu cầu quyền chia sẻ nhanh (tương thích Android 14+ qua `PendingIntent`). |

---

## 2. Cấu hình & Tài nguyên Android (`app/src/main/`)

| File | Chức năng chính |
|---|---|
| `AndroidManifest.xml` | Khai báo quyền tối thiểu (`INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `POST_NOTIFICATIONS`), khai báo hỗ trợ Android TV (`LEANBACK_LAUNCHER`, `tv_banner`, `touchscreen`/`leanback` `required="false"`), cấu hình `uiMode` trong `configChanges` để đổi theme hệ thống không nháy trắng, đăng ký `MainActivity`, `CastService`, `CastTile`. |
| `res/values/strings.xml` | Toàn bộ chuỗi giao diện tiếng Việt (mặc định): tab, header, nút bấm, trạng thái, hướng dẫn, thông tin hỗ trợ, phản hồi, điều khoản, 6 nhãn Theme Selector, `contentDescription`. |
| `res/values-en/strings.xml` | Toàn bộ chuỗi giao diện tiếng Anh tương ứng với `values/strings.xml` cho chuyển đổi song ngữ nóng VI/EN. |
| `res/values/styles.xml` | Theme gốc chế độ sáng (`#F1F5F9` nền, `#0369A1` accent, icon thanh trạng thái/điều hướng tối). |
| `res/values-night/styles.xml` | Theme gốc chế độ tối (`#0F172A` nền, `#38BDF8` accent, icon thanh trạng thái/điều hướng sáng) giúp tránh chớp trắng lúc mở app. |
| `res/drawable/ic_cast.xml` | Biểu tượng ứng dụng launcher HACHIHI Cast. |
| `res/drawable/tv_banner.xml` | Banner ngang `320×180dp` hiển thị trên màn hình chính Android TV / TV Box. |
| `res/drawable/ic_nav_cast.xml` | Icon tab *Chia sẻ* và nút *Bắt đầu chia sẻ*. |
| `res/drawable/ic_nav_info.xml` | Icon tab *Giới thiệu*. |
| `res/drawable/ic_palette.xml` | Icon *Palette* trên header mở menu chọn 6 chế độ giao diện. |
| `res/drawable/ic_check.xml` | Icon dấu tick cho mục theme đang chọn trong DropdownMenu. |
| `res/drawable/ic_sun.xml` | Icon mặt trời (giao diện sáng). |
| `res/drawable/ic_moon.xml` | Icon mặt trăng (giao diện tối). |
| `res/drawable/ic_fullscreen.xml` | Icon phóng toàn màn hình (thay ký tự Unicode bị ô vuông). |
| `res/drawable/ic_fullscreen_exit.xml` | Icon thoát toàn màn hình. |
| `res/drawable/ic_copy.xml` | Icon *Sao chép URL* / *Sao chép thông tin chẩn đoán*. |
| `res/drawable/ic_share.xml` | Icon *Chia sẻ URL*. |
| `res/drawable/ic_qr_code.xml` | Icon *Hiển thị QR địa chỉ LAN*. |
| `res/drawable/ic_eye.xml` | Icon *Hiện mã PIN*. |
| `res/drawable/ic_eye_off.xml` | Icon *Ẩn mã PIN*. |
| `res/drawable/ic_stop.xml` | Icon nút *Dừng chia sẻ*. |
| `res/drawable/ic_chevron_down.xml` | Icon mũi tên cho dropdown Chất lượng và accordion Điều khoản. |
| `res/drawable/ic_phone.xml` | Icon gọi điện trên dòng hotline và support (điện thoại). |
| `res/drawable/ic_open_external.xml` | Icon mở Google Form phản hồi ở trình duyệt ngoài. |
| `res/drawable/ic_shield.xml` | Icon khiên bảo mật ở card *Điều khoản sử dụng*. |
| `res/drawable/ic_help_tip.xml` | Icon bóng đèn ở khung *Mẹo khắc phục nhanh*. |

---

## 3. Trình xem Web trên PC/TV (nhúng offline trong `app/src/main/assets/viewer/`)

| File | Chức năng chính |
|---|---|
| `index.html` | Giao diện trang nhận màn hình trên trình duyệt PC/TV: khung phát video trực tiếp, thống kê (`Độ phân giải`, `FPS`, `Bitrate`, `Jitter`), form nhập PIN 6 số, nút kết nối/ngắt, QR URL LAN, hộp thoại hướng dẫn/giới thiệu/điều khoản và góp ý. |
| `style.css` | CSS responsive hỗ trợ Dark/Light mode, layout 2 cột desktop / 1 cột mobile, styling cho khung video, bảng thông số, dialog và vùng trắng quiet-zone cho mã QR. |
| `app.js` | Bộ điều khiển trình xem web: kết nối WebRTC (`recvonly`, không STUN/TURN ngoài), gọi `/api/status`, `/api/offer`, `/api/heartbeat`, `/api/leave`, đọc thống kê `RTCStats`, hỗ trợ toàn màn hình, Fit/Fill, đổi VI/EN, Light/Dark, sinh QR URL LAN bằng `qrcode.js`, tải báo cáo góp ý `.txt` offline hoặc mở Google Form khi xác nhận. |
| `icon.svg` | Biểu tượng/favicon SVG nhúng nội bộ cho trang viewer. |
| `vendor/qrcode.js` | Thư viện `qrcode-generator` 1.4.4 (MIT) đóng gói offline để vẽ QR trên trình duyệt không cần CDN. |

---

## 4. Thư viện & Giấy phép mã nguồn mở

| File | Chức năng chính |
|---|---|
| `app/libs/zxing-core-3.5.3.jar` | Thư viện ZXing Core 3.5.3 đóng gói nội bộ để sinh mã QR native trên Android. |
| `app/src/main/assets/licenses/NOTICE.txt` | Tổng hợp thông báo bản quyền bên thứ ba. |
| `app/src/main/assets/licenses/NanoHTTPD.txt` | Giấy phép BSD của NanoHTTPD. |
| `app/src/main/assets/licenses/QRCodeGenerator.txt` | Giấy phép MIT của `qrcode-generator`. |
| `app/src/main/assets/licenses/WebRTC.txt` | Giấy phép BSD của WebRTC. |
| `app/src/main/assets/licenses/WebRTC-PATENTS.txt` | Thông báo bằng sáng chế WebRTC. |
| `app/src/main/assets/licenses/ZXing-Apache-2.0.txt` | Giấy phép Apache 2.0 của ZXing Core. |

---

## 5. Cấu hình Build, Ký APK & CI/CD

| File | Chức năng chính |
|---|---|
| `build.gradle` | Cấu hình plugin Android Gradle (`com.android.application` 8.13.2) cấp project. |
| `app/build.gradle` | Cấu hình module `:app`: `applicationId`/`namespace` `com.hachihi.cast`, `minSdk 26`, `targetSdk 36`, `versionCode 101`, `versionName '1.0.1'`, bật `buildConfig`, `useLegacyPackaging = false` (chuẩn 16 KB), `signingConfigs.debugConfig` trỏ `${rootDir}/debug.keystore`, và 3 dependency (`webrtc-sdk`, `nanohttpd`, `zxing-core`). |
| `settings.gradle` | Khai báo kho Maven (`google`, `mavenCentral`, `gradlePluginPortal`), tên project và include `:app`. |
| `gradle.properties` | Cấu hình bộ nhớ JVM Gradle, UTF-8, `android.useAndroidX=true` và `nonTransitiveRClass=true`. |
| `gradlew`, `gradlew.bat` | Gradle Wrapper chạy lệnh build trên Linux/macOS và Windows. |
| `gradle/wrapper/gradle-wrapper.properties`, `gradle-wrapper.jar` | Ghim phiên bản Gradle 8.13 và mã kiểm tra SHA-256. |
| `BUILD.bat` | Menu build nhanh trên Windows (`[1]` Debug `HachihiCast.apk`, `[2]` Release APK, `[3]` AAB + APK Release, `[4]` tự động tải JDK 21 + Android SDK 36 qua `build.ps1`), tự tìm JDK/SDK và tự mở thư mục chứa file xuất. |
| `build.ps1` | Script PowerShell tự động tải/cache JDK 21 + Android SDK 36 vào `C:\hachihi-build`, build Debug/Release, căn chỉnh `zipalign` 16 KB, ký APK `v2/v3` bằng `apksigner` và AAB bằng `jarsigner` từ `keystore.properties`, in SHA-256, và cài thẳng qua USB `adb` kèm thông báo lỗi tiếng Việt. |
| `make-keystore.bat` | Script tạo khóa phát hành `release.keystore` và file cấu hình `keystore.properties` (không ghi đè nếu đã tồn tại). |
| `.github/workflows/android.yml` | Workflow GitHub Actions (`setup-android@v4` với `platform-tools`, cài `platforms;android-36` & `build-tools;36.0.0`, tự tạo `debug.keystore` nếu thiếu, chạy `:app:assembleDebug`, unit test, kiểm tra JS/SHA-256 và upload artifact APK). |
| `.gitignore` | Loại trừ thư mục build, cache Gradle, `local.properties`, `*.jks`, `*.keystore`, `*.apk`, `*.log`, `.idea/`, `keystore.properties`, `release/`. |
| `debug.keystore`, `debug.keystore.base64` | Khóa ký debug phục vụ build/cài thử trên môi trường phát triển. |

---

## 6. Công cụ dò tìm LAN trên Windows (`windows/`)

| File | Chức năng chính |
|---|---|
| `windows/Find-HACHIHI-Cast.cmd` | File chạy nhanh bằng double-click để kích hoạt script PowerShell dò điện thoại trong LAN. |
| `windows/Find-HACHIHI-Cast.ps1` | Gửi UDP broadcast `HACHIHI_CAST_DISCOVER_V1` cổng `8766` để tìm thiết bị HACHIHI Cast cùng subnet và tự mở URL trên trình duyệt (hoặc cho chọn nếu có nhiều thiết bị). |

---

## 7. Kiểm thử & Tài liệu (`tests/` và thư mục gốc)

| File | Chức năng chính |
|---|---|
| `tests/SessionGateTest.java` | Kiểm thử đơn vị `SessionGate`: PIN 6 số, từ chối PIN sai, token 192-bit, 1 viewer duy nhất, heartbeat lease, hết hạn, rate limit 5 lần/60s. |
| `tests/LanOfferTest.java` | Kiểm thử lọc subnet LAN và lọc ứng viên SDP ICE trong `Lan.localOffer`. |
| `tests/LanQrTest.java` | Kiểm thử giải mã QR native bằng ZXing và xác thực URL chặn query/fragment/credentials. |
| `tests/viewer-dom-test.cjs` | Kiểm thử DOM/controller của trình xem web (nhập PIN, lọc ký tự, kết nối/ngắt mock, đổi ngôn ngữ, theme, dialog). |
| `tests/browser-test.cjs` | Kiểm thử E2E trên trình duyệt (WebRTC). |
| `tests/offline-browser-test.cjs` | Kiểm thử xác nhận trang viewer chạy ngoại tuyến không tải tài nguyên ngoài. |
| `tests/VENDORED_SHA256.txt` | Mã băm SHA-256 đối chiếu tính toàn vẹn của `qrcode.js` và `zxing-core-3.5.3.jar`. |
| `tests/APK_VERIFY.txt` | Biên bản/ghi chú kiểm tra APK. |
| `tests/TEST_RESULTS.md` | Báo cáo kết quả kiểm thử của bản gốc. |
| `tests/README.md` | Hướng dẫn chạy các bài kiểm thử. |
| `README.md` | Tài liệu tổng quan dự án, cách cài đặt, sử dụng, kiến trúc và giới hạn an toàn. |
| `HANDOFF.md` | Tài liệu bàn giao kỹ thuật của dự án gốc. |
| `VERSION.txt` | Ghi nhận phiên bản phát hành hiện tại. |
| `FILE_STRUCTURE.md` | Tài liệu này — liệt kê chức năng toàn bộ các file trong dự án. |
