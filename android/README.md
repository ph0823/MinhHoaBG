# Ứng dụng Android cho tv.html

Ứng dụng đóng gói `tv.html`, `xemphim.html`, `music.html`, `docPdf.html` (lấy từ thư mục
gốc của repo mỗi lần build) và HLS.js 1.6.13. Cần Android 8.0 trở lên.

## Build bằng Android Studio
1. **File → Open**, chọn thư mục `android` (không chọn thư mục gốc của repo), chờ Sync xong.
2. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
3. APK nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

Dòng lệnh (cần JDK 17+ và biến `ANDROID_HOME`): `./gradlew assembleDebug`

## Khi cập nhật
- Đổi kênh: sửa `tv.html` ở thư mục gốc, tăng `versionCode` trong `app/build.gradle`, build lại.
- Thêm liên kết ra trang ngoài trong `tv.html`: thêm tên miền vào `TV_LINKS` trong `MainActivity.java`.
- Đổi phiên bản HLS.js trong `tv.html`: cập nhật `HLS_URL`, `HLS_ASSET` và tệp trong `app/src/main/assets/lib`.
- Bản mới chỉ cài đè được bản cũ khi ký cùng một khóa. Muốn phát hành lâu dài, dùng
  **Build → Generate Signed App Bundle / APK** và giữ kỹ tệp khóa (không commit lên GitHub).
