# TỔNG HỢP DỰ ÁN PETCARE & ĐỐI CHIẾU ĐẦY ĐỦ "NOTE NHỮNG GÌ THẦY NÓI"

- **Tên đề tài:** Xây dựng ứng dụng Android quản lý chăm sóc thú cưng tại nhà, lịch tiêm chủng và gợi ý đi dạo theo thời tiết
- **Tên ứng dụng:** `PetCare` (bản mới gọn nhẹ, **đã bỏ hoàn toàn phần AI chẩn đoán bệnh** để kịp tiến độ)
- **Môn học:** Phát triển ứng dụng cho các thiết bị di động — PTIT Cơ sở TP.HCM
- **Giảng viên hướng dẫn:** ThS. Nguyễn Trung Hiếu
- **Nhóm thực hiện:**
  1. **Trương Chí Thanh** — `N23DCAT064` — Trưởng nhóm
  2. **Bùi Công Dũng** — `N23DCCN148` — Thành viên
- **Tài khoản mẫu trong app:** `admin` / `123456`

---

## 1. Đối chiếu 100% từng mục trong `note những gì thầy nói.txt`

| Nội dung thầy dặn trong note | Đã làm trong app `PetCare` ở đâu? | Cách giải thích ngắn gọn khi thầy hỏi vấn đáp |
| :--- | :--- | :--- |
| **Dùng Java + XML** (không dùng Kotlin) | Toàn bộ source code là `.java` và giao diện `.xml` | Đúng yêu cầu môn học, tách rõ phần vẽ giao diện (XML) và phần xử lý logic (Java). |
| **Activity & vòng đời (`onCreate`, `onResume`, `onPause`)** | 6 Activity; `MainActivity` ghi Logcat tag `LIFECYCLE` | `onCreate` tạo màn hình & ánh xạ view; `onResume` nạp lại dữ liệu mới nhất khi quay lại màn hình; `onPause` chạy khi rời màn hình. Task quản lý theo ngăn xếp (Stack - vào sau ra trước). |
| **Fragment (ánh xạ trong `onCreateView`, trao đổi qua Activity/interface)** | 5 Fragment (`Pets`, `CareSchedule`, `Guide`, `WalkWeather`, `Account`) + interface `PetsFragment.OnDataChangedListener` | Fragment là 1 phần màn hình có thể tái sử dụng. Phải ánh xạ trong `onCreateView()`. Trong app, `PetsFragment` và `CareScheduleFragment` báo ngược cho `MainActivity` để cập nhật số liệu bên `AccountFragment`. |
| **BroadcastReceiver** | `NetworkChangeReceiver.java` (đăng ký trong `MainActivity`) | Lắng nghe sự kiện hệ thống (mất/có mạng Internet) để hiện Toast thông báo cho người dùng. |
| **ContentProvider** | `FileProvider` trong `AndroidManifest.xml` + `res/xml/file_paths.xml` | Chia sẻ đường dẫn ảnh tạm chụp từ camera cho ứng dụng Camera hệ thống một cách an toàn trên Android đời mới. |
| **Context** | `requireContext()`, `getApplicationContext()`, `this` | Cầu nối truy cập tài nguyên (`res`), cơ sở dữ liệu SQLite, `SharedPreferences`, `Toast` và dịch vụ hệ thống. |
| **Intent (Explicit & Implicit)** | **Explicit:** chuyển giữa các Activity kèm `Serializable` (`Pet`, `CareSchedule`, `PetGuide`). **Implicit:** mở Thư viện ảnh (`ACTION_PICK`), Camera (`ACTION_IMAGE_CAPTURE`), Chia sẻ lịch hẹn (`ACTION_SEND`), Mở bản đồ tìm thú y (`ACTION_VIEW` + `geo:`). | Explicit chỉ rõ tên lớp màn hình đích trong cùng app. Implicit chỉ nêu hành động muốn làm để hệ điều hành tự chọn app phù hợp (Gallery, Maps, Zalo...). |
| **5 loại Layout (đủ cả 5!)** | `RelativeLayout` (`activity_login`, `activity_main`, `fragment_pets`, `fragment_schedule`), `LinearLayout` (form & card, tránh lồng sâu ≥ 5 cấp), `FrameLayout` (khung ảnh đại diện trong `activity_add_edit_pet`), `TableLayout` (bảng thống kê 3 cột trong `fragment_account` & thông tin giống trong `activity_guide_detail`), `ConstraintLayout` (`item_pet.xml` — phẳng, mỗi view đủ neo X & Y). | Trình bày đúng ưu điểm từng layout đúng như note thầy; dùng `ConstraintLayout` ở `item_pet.xml` để hạn chế lồng layout. |
| **`ImageView` (`scaleType`)** | `centerCrop` (ảnh thú cưng), `fitCenter` (logo, avatar, icon thời tiết), `centerInside` (icon tìm kiếm) | `centerCrop` lấp đầy khung giữ tỷ lệ (có thể cắt mép); `fitCenter` hiển thị trọn ảnh ở giữa khung; `centerInside` thu nhỏ khi ảnh lớn hơn khung, không phóng to ảnh nhỏ. |
| **4 loại `CompoundButton`** | `CheckBox` (Ghi nhớ đăng nhập), `RadioButton` + `RadioGroup` (Chó cảnh / Mèo cảnh), `Switch` (Đã chăm sóc / Đã xong), `ToggleButton` (Quan trọng / Bình thường trong `AddEditScheduleActivity`) | Cả 4 đều kế thừa lớp trừu tượng `CompoundButton` (có `isChecked()`, `setOnCheckedChangeListener()`). |
| **Widgets khác & 3 cách bắt sự kiện Click** | `TextView`, `EditText`, `Button`, `ImageButton`, `SeekBar`, `Spinner`, `DatePickerDialog`, `TimePickerDialog`, `Toast`, `AlertDialog`, `WebView`. Dùng cả lambda `setOnClickListener` và `implements View.OnClickListener` (`CareScheduleFragment`). | Nêu đủ 3 cách bắt sự kiện click thầy dạy: `setOnClickListener(...)`, thuộc tính `android:onClick` trong XML, và `implements View.OnClickListener`. |
| **`ListView` nâng cao & `GridView` nâng cao** (không dùng RecyclerView) | `ListView` + `BaseAdapter` + `ViewHolder` (`PetAdapter`, `CareScheduleAdapter`); `GridView` 2 cột (`GuideAdapter`). | Giữ đúng `ListView` + `GridView` thầy dạy (không bị hỏi vặn vì sao dùng RecyclerView). `ViewHolder` + `convertView` giúp tái sử dụng view khi cuộn cho mượt. |
| **Lưu trữ: `SharedPreferences`, Internal Storage, Cache, SQLite, Network** | **SharedPreferences:** `SessionManager` (`login_check`). **Internal Storage:** ảnh đại diện thú cưng (`getFilesDir()/pet_avatars/`) + ghi chú nhanh chủ nuôi dùng `openFileOutput()` / `openFileInput()` (`owner_care_memo.txt`). **Cache:** ảnh tạm camera (`getCacheDir()/camera/`). **SQLite:** `PetCare.db`. **Network:** OpenWeatherMap API. | Phân biệt rõ: dữ liệu nhỏ cặp key-value → `SharedPreferences`; file riêng tư tự xóa khi gỡ app → `Internal Storage` (`openFileOutput`/`openFileInput`); file tạm → `Cache`; dữ liệu bảng có truy vấn → `SQLite`; dữ liệu trực tuyến → `Network`. |
| **SQLite (`onCreate`, `onUpgrade`, `onOpen`), Transaction ACID, DAO, `Cursor`** | `PetDatabaseHelper.java` cài đủ **`onCreate()`, `onUpgrade()`, `onOpen()`** (bật khóa ngoại `ON DELETE CASCADE`) + **Transaction ACID** (`beginTransaction` / `setTransactionSuccessful` / `endTransaction`) + `PetDAO`, `CareScheduleDAO` + đóng `Cursor` trong `finally`. | SQLite lưu trong 1 file duy nhất, không cần server riêng, không có user/pass. Transaction ACID đảm bảo mọi lệnh cùng thành công hoặc rollback hết. `onCreate` chạy lần đầu, `onUpgrade` chạy khi tăng `DB_VERSION`, `onOpen` chạy mỗi lần mở DB. `Cursor` trỏ đọc trực tiếp kết quả nhanh. |
| **JSON, Volley, Picasso, phân biệt GET & POST** | `WeatherApiClient.java` dùng `Volley` (`StringRequest` **GET**) gọi OpenWeatherMap API → tách `JSONObject` (`main`) và `JSONArray` (`weather`) → `Picasso` tải icon thời tiết. | `GET` gắn tham số trên URL (dễ thấy, hợp lấy dữ liệu công khai như thời tiết); `POST` gửi ngầm trong thân request (kín đáo hơn, hợp đăng nhập/gửi dữ liệu). `JSONObject` dùng `{}` key-value, `JSONArray` dùng `[]` danh sách. Volley tự lập lịch request chạy nền không đứng giao diện. |

*(Ghi chú nhỏ về **Service**: App này không cần nhạc nền/chạy ngầm nặng nên không ép thêm Service; nếu thầy hỏi lý thuyết thì trả lời đủ 3 loại thầy dạy: Foreground Service, Background Service, Bound Service.)*

---

## 2. Cách mở & chạy dự án (gửi cho Dũng)

1. Giải nén file zip vào thư mục không có dấu (ví dụ `D:\PetCare`).
2. Mở **Android Studio** -> **Open** -> chọn thư mục `PetCare`.
3. Chờ Gradle Sync xong (mở `local.properties`, giữ nguyên `sdk.dir=...` và thêm 1 dòng **duy nhất** này nếu muốn xem thời tiết thật):
   ```properties
   OPENWEATHER_API_KEY=dan_key_openweather_cua_ban_vao_day
   ```
   *(Lấy miễn phí tại https://home.openweathermap.org/api_keys — không cần Gemini API key nữa! Nếu chưa gắn key thì mọi phần Thú cưng, Lịch chăm sóc, Cẩm nang, Ghi chú bộ nhớ trong, Chia sẻ lịch, Mở bản đồ thú y vẫn chạy bình thường 100%.)*
4. Chọn máy ảo **API 33 / 34** hoặc điện thoại thật -> bấm **Run ▶**.
5. Đăng nhập: **`admin`** / **`123456`**.

*(File `PetCare-debug.apk` đi kèm ở ngoài gói zip có thể cài thẳng lên điện thoại Android để test giao diện ngay.)*

---

## 3. Gợi ý việc Dũng cần làm thêm để hoàn thiện nộp thầy

1. Mở file báo cáo `13-Ứng dụng quản lý và chăm sóc thú cưng tại nhà.docx` (Thanh gửi riêng sau khi kiểm tra xong), bấm chuột phải vào **MỤC LỤC** → **Update Field** → **Update entire table**.
2. Chạy app trên máy ảo hoặc điện thoại thật (sau khi dán `OPENWEATHER_API_KEY`), chụp ảnh màn hình thật của 6 màn hình (**Đăng nhập, Thú cưng, Lịch chăm sóc, Cẩm nang, Đi dạo, Tài khoản**) + cây thư mục project chèn vào các khung hình trong báo cáo Word.
3. Vẽ nhanh các sơ đồ đơn giản (Use Case, Luồng màn hình, Kiến trúc 3 tầng) chèn vào Hình 1 đến Hình 5.
4. Test đủ 8 kịch bản trong Bảng 8 của báo cáo (nhất là thêm/sửa/xóa thú cưng, tạo lịch tiêm phòng, gạt nút hoàn thành, chọn ảnh đại diện, lưu ghi chú bộ nhớ trong, chia sẻ lịch, mở bản đồ thú y và xem thời tiết).
