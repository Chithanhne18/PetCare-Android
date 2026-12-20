# PetCare - Đề tài 13: Ứng dụng quản lý và chăm sóc thú cưng tại nhà

Ứng dụng Android (Java + XML) phục vụ môn Phát triển ứng dụng cho các thiết bị di động (PTIT).

## Thành viên nhóm 13
1. **Trương Chí Thanh** - `N23DCAT064`
2. **Bùi Công Dũng** - `N23DCCN148`

## Tính năng chính
- **Đăng nhập & Đăng ký bằng SQLite (`users`)**: mật khẩu băm SHA-256 kèm salt ngẫu nhiên, giữ phiên qua `SharedPreferences`, tách riêng dữ liệu thú cưng/lịch/ghi chú theo từng tài khoản. Tài khoản mẫu: `demo` / `123456`.
- **Quản lý hồ sơ chó & mèo (`ListView` + `BaseAdapter` + `ViewHolder`)**: thêm/sửa/xóa, tìm kiếm tức thì, chụp ảnh Camera (`FileProvider`) hoặc chọn từ thư viện lưu vào bộ nhớ trong (`Internal Storage`).
- **Lịch chăm sóc định kỳ & Sổ tiêm chủng**: 7 nhóm việc, `DatePickerDialog`/`TimePickerDialog`, lọc `Tất cả / Hôm nay / Quá hạn / Đã xong`, khóa ngoại `ON DELETE CASCADE`, chia sẻ lịch (`ACTION_SEND`).
- **Cẩm nang 8 giống chó mèo (`GridView` 2 cột) & `WebView`**: Poodle, Corgi, Husky, Golden Retriever, Mèo Anh lông ngắn, Mèo Ba Tư, Mèo Munchkin, Mèo Ragdoll.
- **Trợ lý AI chăm sóc chó mèo (`Volley POST`)**: gọi Gemini REST API (`JsonObjectRequest`), định dạng câu trả lời rõ ràng bằng `Spannable`, câu hỏi gợi ý nhanh và nút sao chép.
- **Thời tiết & Khung giờ đi dạo 24 giờ (`Volley GET` + `JSON` + `Picasso`)**: tìm mọi tỉnh/thành/quận qua OpenWeatherMap Geocoding API, dự báo 8 mốc 3 giờ để gợi ý khung giờ đi dạo tối ưu và tìm phòng khám thú y gần đây (`geo:` Intent).

## Cách chạy dự án sau khi clone
1. Mở thư mục `PetCare` bằng Android Studio.
2. Tạo file `local.properties` theo mẫu `local.properties.example` và điền:
   - `OPENWEATHER_API_KEY` (lấy miễn phí tại OpenWeatherMap)
   - `GEMINI_API_KEY` (lấy miễn phí tại Google AI Studio)
3. Nhấn **Sync Project with Gradle Files** → **Run**.

> Lưu ý: Không bao giờ commit file `local.properties` lên GitHub. File `.gitignore` đã loại trừ sẵn tệp này.
