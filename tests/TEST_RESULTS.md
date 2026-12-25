# Kiểm thử HACHIHI Cast 1.0.1 Offline — 25/12/2026
| Bài kiểm tra | Kết quả |
|---|---|
| Java compile ECJ + Android API 36 | PASS |
| AAPT2 resource/link + D8 dex | PASS |
| APK ARM64/ARMv7 zipalign 16 KiB và apksigner v2/v3 | PASS |
| Đọc manifest APK: versionName 1.0.1, code 101, min 26/target 36 | PASS |
| Kiểm tra APK thực chứa HTML/CSS/JS/icon/vendor/qrcode.js | PASS |
| Native ZXing QR encode/decode, loại PIN/token/query/fragment | PASS |
| QR JS độc lập: matrix từ browser giải mã bằng ZXing | PASS |
| Chromium 131 chạy viewer với LAN giả lập và CSP từ CastServer.java, chặn & kiểm tra request ngoài | PASS — chỉ có /, /api/status, /app.js, /icon.svg, /style.css, /vendor/qrcode.js |
| QR light/dark, EN/VI, report TXT local, hủy mở form online, mobile responsive | PASS trong Chromium |
| SessionGate: PIN, token, rate limit, lease | PASS |
| Node syntax, SHA256 vendor | PASS |
| Browser-browser WebRTC video (test khác) | CHƯA XÁC MINH — phát hiện RTCPeerConnection, sau đó timeout chờ thông báo PIN sai, chưa tới nhận video |
| Truyền màn hình Android thực, ngắt WAN thực trên điện thoại, Windows LAN finder | CHƯA KIỂM THỬ |
| Gradle build CI | CHƯA CHẠY — APK được build trực tiếp bằng công cụ SDK |
