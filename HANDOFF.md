# Bàn giao HACHIHI Cast 1.0.1 (25/12/2026)

## Quyết định
Tách POC nhận màn hình khỏi HACHIHI Connect hiện tại. Android chủ động host viewer nội bộ thay vì phụ thuộc Internet để tạo QR/signal, giảm chi phí và quyền riêng tư. Không dùng ảnh JPEG/base64. Dùng SDK Android Java WebRTC + MediaProjection, đàm phán SDP offer/answer không trickle (đợi ICE complete) nhằm giảm lỗi race ở bản đầu. Điều này có thể kéo dài lúc bắt đầu; đo trước khi tối ưu.

## Thay đổi 1.0.1
- Vendor QR JS và ZXing Core; cùng origin, không CDN. Cả Android và PC có nút QR URL LAN.
- Frontend feedback cục bộ; mở form online chỉ sau xác nhận.
- Kiểm tra Chromium thực bằng route LAN giả lập, không có request ngoài; QR web giải mã độc lập bằng ZXing, QR native decode thành công.
- APK ký kiểm thử bằng khóa mới; chưa có key release, bản cũ có thể cần gỡ.

## Mốc kiểm thử (không chọn "đạt" khi chưa chạy)
- Compile native Java bằng ECJ + Android SDK 36; D8 dex, AAPT2, ký kiểm thử và kiểm tra APK bằng apksigner + zipalign.
- Nhóm assert SessionGate: PIN, 1 viewer, token, rate limit, heartbeat.
- Mock DOM controller (jsdom): sai PIN, input, kết nối giả lập, ngôn ngữ, dark mode, help, disconnect.
- Cú pháp JS kiểm tra Node; test lọc ICE candidate IPv4 LAN và mDNS PASS.
- Browser UI test chạy Chromium thực và pass không request ngoài; WebRTC browser-browser riêng đã chạy nhưng timeout khi chờ thông báo PIN sai. Chưa xác minh video thật. Test: tests/offline-browser-test.cjs và tests/browser-test.cjs.
- Android thiết bị thật, tốc độ, chuyển hướng, màn hình khóa, UDP discovery Windows, build Gradle CI: CHƯA XÁC MINH.

## Checklist nghiệm thu
| ID | Kịch bản | Kỳ vọng |
|---|---|---|
| T01 | Samsung Android 13 ARM64 + Win11 Chrome, LAN Wi-Fi/Ethernet | Kết nối PIN, thấy Home & chuyển app |
| T02 | Android 14/15/16, toàn màn hình và app đơn | Hệ thống cấp quyền, không reuse token |
| T03 | Tắt Internet WAN giữ LAN | Video vẫn hoạt động |
| T04 | Xoay ngang/dọc 5 lần | Không crash, đúng tỷ lệ, không yêu cầu cấp lại quyền khi resize |
| T05 | F5 viewer và ngắt/kết nối lại | Cũ release hoặc hết lease ≤35s; nhập PIN lại |
| T06 | 2 PC cùng nhập PIN | PC thứ 2 từ chối; không có media |
| T07 | PIN sai 5 lần | Khóa thử trong cửa sổ 60s |
| T08 | Dừng Android, tắt Wi-Fi, hệ thống dừng projection | Giải phóng capture, HTTP, SDP và UDP |
| T09 | Không có máy xem 2 phút | Tự dừng foreground service |
| T10 | Quick Settings tile | Yêu cầu quyền mới ngay sau khi chạm |
| T11 | Find-HACHIHI-Cast.cmd | Tự mở đúng URL hoặc chọn nhiều điện thoại; fallback URL |
| T12 | Wi-Fi khách có isolation / khác subnet | Không kết nối, UI giải thích |
| T13 | 3 chất lượng chạy 10 phút | Đo FPS/bitrate và nhiệt, không giả lập số |
| T14 | Trang HDR/DRM/FLAG_SECURE | Tôn trọng bảo vệ hệ điều hành |
| T15 | Chrome & Edge PC, màn 390px/1440px | Theme/ngôn ngữ/fullscreen và không tràn |
| T16 | Ẩn màn Android / app khác | Không phát ngoài quyền được chọn |
| T17 | Android 16 KB memory page, x86/ARM nếu cần | Cài bản phù hợp và mở thư viện native |
| T18 | Ngắt WAN, giữ LAN, dùng QR native/web và giao diện | Tất cả tài nguyên tải nội bộ; QR đúng URL không PIN |
| T19 | Góp ý offline | Tải file hoặc sao chép; không tự gửi ra ngoài |

## V1.1 và tích hợp HACHIHI Connect (chỉ sau T01–T15)
1. Tạo discovery adapter C# trong HACHIHI Connect: UDP 8766 discovery giống Windows script, gọi browser URL trên thiết bị tìm thấy, không sửa PC→mobile WebRTC cũ.
2. Tích hợp PC receiver trong ứng dụng bằng WebView2 nếu thử nghiệm WebRTC browser qua LAN tốt; vẫn giữ chế độ không cài PC.
3. Android playback audio 10+ theo quyền Android và nguồn được phép. Bật/tắt tùy chọn, đo AV sync, echo và thiết bị OEM.
4. QR ghép nối ngược từ PC (khác QR URL LAN của V1.0.1) là chế độ optional (PC companion local hoặc HTTPS signaling server). Không mặc định dùng Cloudflare; chỉ triển khai khi có yêu cầu Internet/no-IP mode.
5. Secure pairing: mã ngắn hiển thị 2 bên, xác thực peer-key/fingerprint, TLS/pinning hoặc PAKE theo threat model. Không lưu PIN lâu dài trong browser.
6. Nâng cấp signaling trickle ICE, auto reconnect có backoff, người dùng thấy trạng thái rõ; không bao giờ bypass consent.
7. iOS theo AirPlay receiver hoặc ReplayKit Broadcast Extension, module riêng.
8. Audit license, chọn release signing, kiểm tra dependency CVE, build reproducible, thử mạng không đáng tin trước khi phát hành.

## Báo lỗi gửi đội dev
Android model, Android version, app version, PC browser version, IPv4/subnet đã che phần nhạy cảm, Android diagnostic state, browser trạng thái (waiting/connecting/failed), quality, FPS/bitrate/jitter nếu đã có video. Không gửi PIN, SDP đầy đủ hoặc nội dung màn hình nhạy cảm.
