# Kiểm thử
1. Java thuần: javac -d out app/src/main/java/com/hachihi/cast/SessionGate.java tests/SessionGateTest.java
   java -cp out com.hachihi.cast.SessionGateTest
2. node --check app/src/main/assets/viewer/app.js
3. npm install --no-save jsdom@26.1.0; node tests/viewer-dom-test.cjs (mock DOM/RTC/server).
4. npm install --no-save playwright; npx playwright install chromium; node tests/browser-test.cjs (WebRTC browser-browser thực, yêu cầu network loopback hợp lệ và binary Chromium).
5. LanOfferTest.java: compile cùng Lan.java và Android SDK android.jar, chỉ chạy phương thức Java thuần với android.jar trong classpath.
6. Thử Android thật theo HANDOFF.md. Không suy diễn từ mock/browser-browser thành Android end-to-end.

7. Offline browser test (Chromium thật, server LAN giả lập và chặn request ngoại): node tests/offline-browser-test.cjs. Đặt CHROME_BIN và PLAYWRIGHT_MODULE nếu cần.
8. QR decode native: javac -cp app/libs/zxing-core-3.5.3.jar -d out app/src/main/java/com/hachihi/cast/LanQr.java tests/LanQrTest.java; java -cp out:app/libs/zxing-core-3.5.3.jar com.hachihi.cast.LanQrTest (Windows dùng ; thay :).
9. Với MATRIX_PATH=qr-matrix.txt khi chạy offline-browser-test.cjs, truyền qr-matrix.txt làm đối số LanQrTest để giải mã chéo QR JS.
10. sha256sum -c tests/VENDORED_SHA256.txt.
