package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import com.example.petcare.util.PasswordUtils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Quản lý cơ sở dữ liệu SQLite PetCare.db (phiên bản 2).
 * Thể hiện đúng 3 phương thức trọng tâm: onCreate(), onUpgrade(), onOpen()
 * và sử dụng Transaction đảm bảo chuẩn ACID khi khởi tạo dữ liệu mẫu.
 */
public class PetDatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = "PetCareDB";
    public static final String DB_NAME = "PetCare.db";
    public static final int DB_VERSION = 2;

    // Bảng 1: users (một vai trò duy nhất là chủ nuôi thú cưng)
    public static final String TABLE_USERS = "users";
    public static final String COL_USER_ID = "id";
    public static final String COL_USER_USERNAME = "username";
    public static final String COL_USER_PASSWORD_HASH = "password_hash";
    public static final String COL_USER_FULL_NAME = "full_name";
    public static final String COL_USER_CREATED_AT = "created_at";

    // Bảng 2: pets (gắn user_id để tách riêng dữ liệu từng tài khoản)
    public static final String TABLE_PETS = "pets";
    public static final String COL_PET_ID = "id";
    public static final String COL_PET_USER_ID = "user_id";
    public static final String COL_PET_NAME = "name";
    public static final String COL_PET_SPECIES = "species";
    public static final String COL_PET_BREED = "breed";
    public static final String COL_PET_AGE = "age_months";
    public static final String COL_PET_WEIGHT = "weight_kg";
    public static final String COL_PET_IMAGE = "image_path";
    public static final String COL_PET_TASK = "next_care_task";
    public static final String COL_PET_CARED = "is_cared_today";
    public static final String COL_PET_NOTE = "note";

    // Bảng 2: care_schedules (có khóa ngoại liên kết tới pets)
    public static final String TABLE_SCHEDULES = "care_schedules";
    public static final String COL_SCH_ID = "id";
    public static final String COL_SCH_PET_ID = "pet_id";
    public static final String COL_SCH_PET_NAME = "pet_name";
    public static final String COL_SCH_CATEGORY = "category";
    public static final String COL_SCH_TITLE = "title";
    public static final String COL_SCH_DATE = "due_date";
    public static final String COL_SCH_TIME = "due_time";
    public static final String COL_SCH_IMPORTANT = "is_important";
    public static final String COL_SCH_DONE = "is_done";
    public static final String COL_SCH_NOTE = "note";

    // Bảng 3: pet_guides
    public static final String TABLE_GUIDES = "pet_guides";
    public static final String COL_GUIDE_ID = "id";
    public static final String COL_GUIDE_BREED = "breed_name";
    public static final String COL_GUIDE_SPECIES = "species";
    public static final String COL_GUIDE_IMAGE = "image_res";
    public static final String COL_GUIDE_DIET = "diet_guide";
    public static final String COL_GUIDE_GROOMING = "grooming_guide";
    public static final String COL_GUIDE_ISSUES = "common_issues";
    public static final String COL_GUIDE_URL = "guide_url";

    public PetDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    /**
     * Được gọi mỗi khi mở kết nối cơ sở dữ liệu.
     * Bật kiểm tra khóa ngoại để khi xóa 1 thú cưng thì các lịch chăm sóc liên quan tự động xóa theo.
     */
    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (!db.isReadOnly()) {
            db.setForeignKeyConstraintsEnabled(true);
        }
        Log.d(TAG, "onOpen: Đã mở PetCare.db và bật khóa ngoại");
    }

    /**
     * Được gọi duy nhất lần đầu khi cơ sở dữ liệu chưa tồn tại trên thiết bị.
     * Sử dụng Transaction để đảm bảo chuẩn ACID: tất cả bảng và dữ liệu mẫu thành công cùng lúc.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            String createUsersSql = buildCreateUsersSql();
            String createPetsSql = "CREATE TABLE " + TABLE_PETS + " ("
                    + COL_PET_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_PET_USER_ID + " INTEGER NOT NULL DEFAULT 1, "
                    + COL_PET_NAME + " TEXT NOT NULL, "
                    + COL_PET_SPECIES + " TEXT NOT NULL, "
                    + COL_PET_BREED + " TEXT NOT NULL, "
                    + COL_PET_AGE + " INTEGER DEFAULT 6, "
                    + COL_PET_WEIGHT + " REAL DEFAULT 2.0, "
                    + COL_PET_IMAGE + " TEXT NOT NULL, "
                    + COL_PET_TASK + " TEXT, "
                    + COL_PET_CARED + " INTEGER DEFAULT 0, "
                    + COL_PET_NOTE + " TEXT, "
                    + "FOREIGN KEY (" + COL_PET_USER_ID + ") REFERENCES "
                    + TABLE_USERS + "(" + COL_USER_ID + ") ON DELETE CASCADE)";

            String createSchedulesSql = "CREATE TABLE " + TABLE_SCHEDULES + " ("
                    + COL_SCH_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_SCH_PET_ID + " INTEGER NOT NULL, "
                    + COL_SCH_PET_NAME + " TEXT NOT NULL, "
                    + COL_SCH_CATEGORY + " TEXT NOT NULL, "
                    + COL_SCH_TITLE + " TEXT NOT NULL, "
                    + COL_SCH_DATE + " TEXT NOT NULL, "
                    + COL_SCH_TIME + " TEXT NOT NULL, "
                    + COL_SCH_IMPORTANT + " INTEGER DEFAULT 0, "
                    + COL_SCH_DONE + " INTEGER DEFAULT 0, "
                    + COL_SCH_NOTE + " TEXT, "
                    + "FOREIGN KEY (" + COL_SCH_PET_ID + ") REFERENCES "
                    + TABLE_PETS + "(" + COL_PET_ID + ") ON DELETE CASCADE)";

            String createGuidesSql = "CREATE TABLE " + TABLE_GUIDES + " ("
                    + COL_GUIDE_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_GUIDE_BREED + " TEXT NOT NULL, "
                    + COL_GUIDE_SPECIES + " TEXT NOT NULL, "
                    + COL_GUIDE_IMAGE + " TEXT NOT NULL, "
                    + COL_GUIDE_DIET + " TEXT NOT NULL, "
                    + COL_GUIDE_GROOMING + " TEXT NOT NULL, "
                    + COL_GUIDE_ISSUES + " TEXT NOT NULL, "
                    + COL_GUIDE_URL + " TEXT)";

            db.execSQL(createUsersSql);
            db.execSQL(createPetsSql);
            db.execSQL(createSchedulesSql);
            db.execSQL(createGuidesSql);

            long demoUserId = ensureDemoUser(db);
            seedPetGuides(db);
            long idBong = insertPetSample(db, demoUserId, "Bông", "Chó", "Poodle", 14, 4.2, "pet_poodle",
                    "Vệ sinh tai và chải lông", 0, "Dị ứng nhẹ với thịt bò.");
            long idMilo = insertPetSample(db, demoUserId, "Milo", "Chó", "Corgi", 18, 10.5, "pet_corgi",
                    "Dắt đi dạo lúc trời mát", 0, "Cần kiểm soát khẩu phần ăn.");
            long idMiu = insertPetSample(db, demoUserId, "Miu", "Mèo", "Mèo Anh lông ngắn", 10, 3.8, "pet_british_shorthair",
                    "Đã cho ăn pate sáng", 1, "Thích nằm gần cửa sổ.");

            seedInitialSchedules(db, idBong, idMilo, idMiu);

            db.setTransactionSuccessful();
            Log.d(TAG, "onCreate: Khởi tạo PetCare.db v2 thành công với Transaction ACID");
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Được gọi khi tăng DB_VERSION: bảo toàn dữ liệu thú cưng/lịch cũ từ bản 1 sang bản 2.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        Log.d(TAG, "onUpgrade: " + oldVersion + " -> " + newVersion);
        if (oldVersion < 2) {
            db.execSQL(buildCreateUsersSql());
            long demoUserId = ensureDemoUser(db);
            if (!hasColumn(db, TABLE_PETS, COL_PET_USER_ID)) {
                db.execSQL("ALTER TABLE " + TABLE_PETS
                        + " ADD COLUMN " + COL_PET_USER_ID + " INTEGER NOT NULL DEFAULT " + demoUserId);
            }
            ContentValues ownerValues = new ContentValues();
            ownerValues.put(COL_PET_USER_ID, demoUserId);
            db.update(TABLE_PETS, ownerValues, COL_PET_USER_ID + " IS NULL OR " + COL_PET_USER_ID + " <= 0", null);
        }
    }

    private String buildCreateUsersSql() {
        return "CREATE TABLE IF NOT EXISTS " + TABLE_USERS + " ("
                + COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_USER_USERNAME + " TEXT NOT NULL UNIQUE, "
                + COL_USER_PASSWORD_HASH + " TEXT NOT NULL, "
                + COL_USER_FULL_NAME + " TEXT NOT NULL, "
                + COL_USER_CREATED_AT + " TEXT NOT NULL)";
    }

    private long ensureDemoUser(SQLiteDatabase db) {
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT " + COL_USER_ID + " FROM " + TABLE_USERS
                            + " WHERE " + COL_USER_USERNAME + "='demo' LIMIT 1",
                    null
            );
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        ContentValues userValues = new ContentValues();
        userValues.put(COL_USER_USERNAME, "demo");
        userValues.put(COL_USER_PASSWORD_HASH, PasswordUtils.hashPassword("123456"));
        userValues.put(COL_USER_FULL_NAME, "Chủ nuôi mẫu");
        userValues.put(COL_USER_CREATED_AT,
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date()));
        return db.insert(TABLE_USERS, null, userValues);
    }

    private boolean hasColumn(SQLiteDatabase db, String tableName, String columnName) {
        Cursor cursor = null;
        try {
            cursor = db.rawQuery("PRAGMA table_info(" + tableName + ")", null);
            while (cursor.moveToNext()) {
                String name = cursor.getString(cursor.getColumnIndexOrThrow("name"));
                if (columnName.equalsIgnoreCase(name)) {
                    return true;
                }
            }
            return false;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private void seedPetGuides(SQLiteDatabase db) {
        insertGuide(db, "Poodle", "Chó cảnh", "pet_poodle",
                "Chia 2 đến 3 bữa mỗi ngày với hạt giàu protein, bổ sung thịt gà luộc và rau củ nghiền, tránh socola và hành tỏi.",
                "Chải lông mỗi ngày để tránh rối, cắt tỉa mỗi 4 đến 6 tuần và vệ sinh tai định kỳ hàng tuần.",
                "Dễ bị viêm tai ngoài do lông mọc trong tai, bệnh răng miệng và chảy nước mắt.",
                "https://vi.wikipedia.org/wiki/Poodle");
        insertGuide(db, "Corgi", "Chó cảnh", "pet_corgi",
                "Kiểm soát khẩu phần chặt vì Corgi rất dễ béo phì, ưu tiên thức ăn giàu chất xơ và canxi bảo vệ khớp.",
                "Tắm 2 tuần một lần, chải lông thường xuyên vào mùa thay lông và dắt đi bộ nhẹ nhàng 30 phút mỗi ngày.",
                "Thoát vị đĩa đệm, đau khớp hông và các vấn đề viêm da khi ẩm ướt.",
                "https://vi.wikipedia.org/wiki/Welsh_Corgi");
        insertGuide(db, "Husky", "Chó cảnh", "pet_husky",
                "Cần năng lượng cao cho vận động, bổ sung omega 3 giúp mượt bộ lông kép và luôn có nước mát sạch.",
                "Không cạo sát lông vì lông bảo vệ da khỏi tia UV, chải lông 3 lần mỗi tuần và giữ phòng thoáng mát.",
                "Dễ bị sốc nhiệt khi trời nắng nóng trên 32 độ C, viêm da dị ứng và đục thủy tinh thể.",
                "https://vi.wikipedia.org/wiki/Husky_Siberi");
        insertGuide(db, "Golden Retriever", "Chó cảnh", "pet_golden",
                "Thức ăn giàu đạm, glucosamine hỗ trợ xương khớp và chia đều 2 bữa cố định trong ngày.",
                "Chải lông 3 đến 4 lần mỗi tuần, lau khô tai sau khi tắm và vận động ngoài trời vào sáng sớm hoặc chiều mát.",
                "Loạn sản xương hông, viêm tai, dị ứng ngoài da và thừa cân.",
                "https://vi.wikipedia.org/wiki/Golden_Retriever");
        insertGuide(db, "Mèo Anh lông ngắn", "Mèo cảnh", "pet_british_shorthair",
                "Hạt ít tinh bột kết hợp pate cấp ẩm để giảm nguy cơ sỏi tiết niệu, đặt bát nước sạch cách xa bát ăn.",
                "Chải lông 2 lần mỗi tuần, lau mắt bằng nước muối sinh lý và cắt móng định kỳ 2 tuần một lần.",
                "Béo phì, bệnh thận hoặc tiết niệu và nấm da ở vùng cổ và tai.",
                "https://vi.wikipedia.org/wiki/M%C3%A8o_Anh_l%C3%B4ng_ng%E1%BA%AFn");
        insertGuide(db, "Mèo Ba Tư", "Mèo cảnh", "pet_persian",
                "Ưu tiên hạt chuyên dụng giúp tiêu búi lông, bổ sung thức ăn ướt mỗi ngày để cung cấp đủ nước.",
                "Chải bộ lông dài mỗi ngày để tránh vón cục và lau sạch vệt nước mắt quanh hốc mắt mỗi sáng.",
                "Chảy nước mắt kéo dài, khó thở nhẹ khi trời nóng ẩm và nấm da do lông dày ẩm.",
                "https://vi.wikipedia.org/wiki/M%C3%A8o_Ba_T%C6%B0");
        insertGuide(db, "Mèo Munchkin", "Mèo cảnh", "pet_munchkin",
                "Dinh dưỡng cân bằng tránh tăng cân quá mức gây áp lực lên cột sống và bốn chân ngắn.",
                "Bố trí bậc thấp giúp mèo leo trèo an toàn, giữ khay vệ sinh khô sạch và chải lông đều đặn.",
                "Đau lưng hoặc khớp, nhiễm rận tai và kích ứng da bụng do gần mặt đất.",
                "https://vi.wikipedia.org/wiki/M%C3%A8o_Munchkin");
        insertGuide(db, "Mèo Ragdoll", "Mèo cảnh", "pet_ragdoll",
                "Bổ sung protein động vật và omega 3 duy trì bộ lông bán dài mềm mượt, kiểm soát búi lông đường ruột.",
                "Chải lông nhẹ nhàng 3 lần mỗi tuần, kiểm tra da dưới nách và tai định kỳ để sớm phát hiện mẩn đỏ.",
                "Bệnh cơ tim phì đại, rối loạn búi lông và viêm lợi nhẹ.",
                "https://vi.wikipedia.org/wiki/M%C3%A8o_Ragdoll");
    }

    private void seedInitialSchedules(SQLiteDatabase db, long idBong, long idMilo, long idMiu) {
        insertScheduleSample(db, idBong, "Bông", "Tẩy giun", "Tẩy giun định kỳ tháng này",
                offsetDate(-1), "08:30", 1, 0, "Mua viên tẩy giun đúng cân nặng 4.2 kg.");
        insertScheduleSample(db, idMilo, "Milo", "Tiêm phòng", "Tiêm nhắc vắc xin 7 bệnh mũi 3",
                offsetDate(0), "16:00", 1, 0, "Phòng khám thú y gần nhà, nhớ mang sổ tiêm.");
        insertScheduleSample(db, idBong, "Bông", "Tắm rửa", "Tắm sấy và vệ sinh tai",
                offsetDate(2), "09:00", 0, 0, "Dùng sữa tắm dịu nhẹ cho da nhạy cảm.");
        insertScheduleSample(db, idMiu, "Miu", "Cắt móng", "Cắt móng định kỳ hai tuần",
                offsetDate(-2), "19:00", 0, 1, "Đã cắt xong nhẹ nhàng.");
        insertScheduleSample(db, idMiu, "Miu", "Cân nặng", "Cân kiểm tra định kỳ cuối tháng",
                offsetDate(5), "18:00", 0, 0, "Mục tiêu giữ quanh mức 3.8 đến 4.0 kg.");
    }

    private String offsetDate(int daysOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, daysOffset);
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(cal.getTime());
    }

    private void insertGuide(SQLiteDatabase db, String breed, String species, String imageRes,
                             String diet, String grooming, String issues, String url) {
        ContentValues values = new ContentValues();
        values.put(COL_GUIDE_BREED, breed);
        values.put(COL_GUIDE_SPECIES, species);
        values.put(COL_GUIDE_IMAGE, imageRes);
        values.put(COL_GUIDE_DIET, diet);
        values.put(COL_GUIDE_GROOMING, grooming);
        values.put(COL_GUIDE_ISSUES, issues);
        values.put(COL_GUIDE_URL, url);
        db.insert(TABLE_GUIDES, null, values);
    }

    private long insertPetSample(SQLiteDatabase db, long userId, String name, String species, String breed,
                                 int age, double weight, String imagePath, String task, int cared, String note) {
        ContentValues values = new ContentValues();
        values.put(COL_PET_USER_ID, userId);
        values.put(COL_PET_NAME, name);
        values.put(COL_PET_SPECIES, species);
        values.put(COL_PET_BREED, breed);
        values.put(COL_PET_AGE, age);
        values.put(COL_PET_WEIGHT, weight);
        values.put(COL_PET_IMAGE, imagePath);
        values.put(COL_PET_TASK, task);
        values.put(COL_PET_CARED, cared);
        values.put(COL_PET_NOTE, note);
        return db.insert(TABLE_PETS, null, values);
    }

    private void insertScheduleSample(SQLiteDatabase db, long petId, String petName, String category,
                                      String title, String date, String time, int important, int done, String note) {
        ContentValues values = new ContentValues();
        values.put(COL_SCH_PET_ID, petId);
        values.put(COL_SCH_PET_NAME, petName);
        values.put(COL_SCH_CATEGORY, category);
        values.put(COL_SCH_TITLE, title);
        values.put(COL_SCH_DATE, date);
        values.put(COL_SCH_TIME, time);
        values.put(COL_SCH_IMPORTANT, important);
        values.put(COL_SCH_DONE, done);
        values.put(COL_SCH_NOTE, note);
        db.insert(TABLE_SCHEDULES, null, values);
    }
}
