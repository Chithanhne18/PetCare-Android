package com.example.petcare.activity;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.database.PetDAO;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.model.Pet;
import com.example.petcare.receiver.ScheduleAlarmReceiver;
import com.example.petcare.util.DateStatusHelper;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.ScheduleAlarmHelper;
import com.example.petcare.util.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Màn hình Thêm / Chỉnh sửa Lịch chăm sóc định kỳ và Sổ tiêm chủng.
 * Minh họa: DatePickerDialog, TimePickerDialog, ToggleButton, Switch,
 * và Implicit Intent (ACTION_SEND) chia sẻ lịch hẹn sang Zalo/tin nhắn.
 */
public class AddEditScheduleActivity extends AppCompatActivity {

    public static final String EXTRA_SCHEDULE = "extra_schedule";

    private static final String[] CATEGORIES = {
            "Tiêm phòng", "Tẩy giun", "Tắm rửa", "Vệ sinh tai", "Cắt móng", "Cho ăn", "Cân nặng", "Chăm sóc"
    };
    private static final String[] REPEAT_LABELS = {"Không lặp", "Hàng ngày", "Hàng tuần", "Hàng tháng"};
    private static final int[] REPEAT_DAYS = {0, 1, 7, 30};

    private TextView tvTitle, tvOverdueHint;
    private ImageButton btnBack, btnShare;
    private LinearLayout layoutDoneRow, llRingingBanner;
    private Spinner spnPet, spnCategory, spnRepeat;
    private EditText edtTitle, edtNote;
    private Button btnPickDate, btnPickTime, btnSave, btnDelete, btnStopRingingBanner;
    private ToggleButton tbImportant;
    private Switch swDone;

    private PetDAO petDAO;
    private CareScheduleDAO scheduleDAO;
    private List<Pet> petList = new ArrayList<>();
    private CareSchedule editingSchedule;
    private String selectedDate = DateStatusHelper.todayFormatted();
    private String selectedTime = "09:00";
    private String originalDate = "";
    private String originalTime = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_edit_schedule);
        InsetsHelper.applyRootInsets(this, R.id.main, true);

        tvTitle = findViewById(R.id.tvScheduleFormTitle);
        btnBack = findViewById(R.id.btnBackSchedule);
        btnShare = findViewById(R.id.btnShareSchedule);
        spnPet = findViewById(R.id.spnSchPet);
        spnCategory = findViewById(R.id.spnSchCategory);
        spnRepeat = findViewById(R.id.spnSchRepeat);
        edtTitle = findViewById(R.id.edtSchTitle);
        edtNote = findViewById(R.id.edtSchNote);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnPickTime = findViewById(R.id.btnPickTime);
        tbImportant = findViewById(R.id.tbSchImportant);
        layoutDoneRow = findViewById(R.id.layoutDoneRow);
        llRingingBanner = findViewById(R.id.llRingingBanner);
        btnStopRingingBanner = findViewById(R.id.btnStopRingingBanner);
        swDone = findViewById(R.id.swSchDoneForm);
        tvOverdueHint = findViewById(R.id.tvOverdueHint);
        btnSave = findViewById(R.id.btnSaveSchedule);
        btnDelete = findViewById(R.id.btnDeleteSchedule);

        petDAO = new PetDAO(this);
        scheduleDAO = new CareScheduleDAO(this);
        SessionManager sessionManager = new SessionManager(this);

        btnBack.setOnClickListener(v -> finish());
        btnShare.setOnClickListener(v -> shareScheduleText());
        btnPickDate.setOnClickListener(v -> showDatePicker());
        btnPickTime.setOnClickListener(v -> showTimePicker());
        btnSave.setOnClickListener(v -> saveSchedule());
        btnDelete.setOnClickListener(v -> confirmDelete());
        btnStopRingingBanner.setOnClickListener(v -> {
            ScheduleAlarmHelper.stopActiveAlarm(this);
            updateRingingBanner();
            Toast.makeText(this, "Đã tắt chuông báo thức", Toast.LENGTH_SHORT).show();
        });
        swDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && editingSchedule != null && ScheduleAlarmReceiver.isRingingFor(editingSchedule.getId())) {
                ScheduleAlarmReceiver.stopAlarmSound(this, editingSchedule.getId());
                updateRingingBanner();
                Toast.makeText(this, "Đã tắt chuông báo thức", Toast.LENGTH_SHORT).show();
            }
        });

        petList = petDAO.getAllPets(sessionManager.getUserId());
        if (petList.isEmpty()) {
            Toast.makeText(this, "Hãy thêm ít nhất một thú cưng trước khi tạo lịch", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        List<String> petNames = new ArrayList<>();
        for (Pet p : petList) {
            petNames.add(p.getName() + " - " + p.getBreed());
        }
        spnPet.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, petNames));
        spnCategory.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, CATEGORIES));
        spnRepeat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, REPEAT_LABELS));

        // Mặc định giờ hẹn mới luôn ở tương lai (hiện tại + 1 giờ)
        Calendar defaultCal = Calendar.getInstance();
        defaultCal.add(Calendar.HOUR_OF_DAY, 1);
        defaultCal.set(Calendar.MINUTE, 0);
        selectedDate = DateStatusHelper.formatDate(defaultCal.getTimeInMillis());
        selectedTime = String.format(Locale.getDefault(), "%02d:%02d",
                defaultCal.get(Calendar.HOUR_OF_DAY), defaultCal.get(Calendar.MINUTE));

        btnPickDate.setText(selectedDate);
        btnPickTime.setText(selectedTime);

        Object extra = getIntent().getSerializableExtra(EXTRA_SCHEDULE);
        if (extra instanceof CareSchedule) {
            editingSchedule = (CareSchedule) extra;
            populateForEdit(editingSchedule);
        }
        updateRingingBanner();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScheduleAlarmReceiver.setOnRingingChangedListener(this::updateRingingBanner);
        updateRingingBanner();
    }

    @Override
    protected void onPause() {
        super.onPause();
        ScheduleAlarmReceiver.setOnRingingChangedListener(null);
    }

    private void updateRingingBanner() {
        boolean show = editingSchedule != null && ScheduleAlarmReceiver.isRingingFor(editingSchedule.getId());
        if (llRingingBanner != null) {
            llRingingBanner.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private void populateForEdit(CareSchedule s) {
        tvTitle.setText("Chỉnh sửa lịch chăm sóc");
        btnDelete.setVisibility(View.VISIBLE);

        for (int i = 0; i < petList.size(); i++) {
            if (petList.get(i).getId() == s.getPetId()) {
                spnPet.setSelection(i);
                break;
            }
        }
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equalsIgnoreCase(s.getCategory())) {
                spnCategory.setSelection(i);
                break;
            }
        }
        edtTitle.setText(s.getTitle());
        selectedDate = s.getDueDate();
        selectedTime = s.getDueTime();
        originalDate = s.getDueDate();
        originalTime = s.getDueTime();
        btnPickDate.setText(selectedDate);
        btnPickTime.setText(selectedTime);
        for (int i = 0; i < REPEAT_DAYS.length; i++) {
            if (REPEAT_DAYS[i] == s.getRepeatDays()) {
                spnRepeat.setSelection(i);
                break;
            }
        }
        tbImportant.setChecked(s.isImportant());
        swDone.setChecked(s.isDone());
        edtNote.setText(s.getNote());
        updateOverdueLockState();
    }

    private void updateOverdueLockState() {
        boolean originallyDone = editingSchedule != null && editingSchedule.isDone();
        boolean locked = !originallyDone && DateStatusHelper.isDateTimeInPast(selectedDate, selectedTime);
        if (locked) {
            swDone.setChecked(false);
            swDone.setEnabled(false);
            layoutDoneRow.setAlpha(0.55f);
            tvOverdueHint.setVisibility(View.VISIBLE);
            btnSave.setText("Cập nhật / Dời lịch");
        } else {
            swDone.setEnabled(true);
            layoutDoneRow.setAlpha(1.0f);
            tvOverdueHint.setVisibility(View.GONE);
            btnSave.setText("Lưu lịch chăm sóc");
        }
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        long baseMillis = DateStatusHelper.parseDateMillis(selectedDate);
        if (baseMillis < DateStatusHelper.todayStartMillis()) {
            baseMillis = System.currentTimeMillis();
        }
        cal.setTimeInMillis(baseMillis);
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    String candidate = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                    if (DateStatusHelper.isPastDate(candidate)) {
                        Toast.makeText(this, "Không được chọn ngày trong quá khứ", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedDate = candidate;
                    btnPickDate.setText(selectedDate);
                    // Nếu đổi về hôm nay mà giờ cũ đã qua thì tự nhảy lên giờ kế tiếp
                    if (DateStatusHelper.isDateTimeInPast(selectedDate, selectedTime)) {
                        Calendar next = Calendar.getInstance();
                        next.add(Calendar.MINUTE, 30);
                        selectedTime = String.format(Locale.getDefault(), "%02d:%02d",
                                next.get(Calendar.HOUR_OF_DAY), next.get(Calendar.MINUTE));
                        btnPickTime.setText(selectedTime);
                    }
                    updateOverdueLockState();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMinDate(DateStatusHelper.todayStartMillis());
        dialog.show();
    }

    private void showTimePicker() {
        int hour = 9;
        int minute = 0;
        if (selectedTime != null && selectedTime.contains(":")) {
            try {
                String[] parts = selectedTime.split(":");
                hour = Integer.parseInt(parts[0]);
                minute = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {}
        }
        new TimePickerDialog(
                this,
                (view, hourOfDay, minuteOfHour) -> {
                    String candidateTime = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minuteOfHour);
                    if (DateStatusHelper.isDateTimeInPast(selectedDate, candidateTime)) {
                        Toast.makeText(this, "Không được chọn giờ đã qua trong quá khứ", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedTime = candidateTime;
                    btnPickTime.setText(selectedTime);
                    updateOverdueLockState();
                },
                hour,
                minute,
                true
        ).show();
    }

    private void saveSchedule() {
        String title = edtTitle.getText().toString().trim();
        if (title.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tiêu đề lịch hẹn", Toast.LENGTH_SHORT).show();
            edtTitle.requestFocus();
            return;
        }
        boolean unchangedOldSchedule = editingSchedule != null
                && selectedDate.equals(originalDate) && selectedTime.equals(originalTime);
        if (!unchangedOldSchedule && DateStatusHelper.isDateTimeInPast(selectedDate, selectedTime)) {
            Toast.makeText(this, "Thời gian lịch hẹn phải từ hiện tại trở về sau", Toast.LENGTH_LONG).show();
            return;
        }
        boolean originallyDone = editingSchedule != null && editingSchedule.isDone();
        if (!originallyDone && DateStatusHelper.isDateTimeInPast(selectedDate, selectedTime) && swDone.isChecked()) {
            Toast.makeText(this, "Không thể đánh dấu hoàn thành lịch quá hạn. Hãy dời lịch sang ngày giờ mới trước.", Toast.LENGTH_LONG).show();
            return;
        }
        Pet pet = petList.get(spnPet.getSelectedItemPosition());
        String category = CATEGORIES[spnCategory.getSelectedItemPosition()];
        int repeatDays = REPEAT_DAYS[spnRepeat.getSelectedItemPosition()];
        int important = tbImportant.isChecked() ? 1 : 0;
        int done = swDone.isChecked() ? 1 : 0;
        String note = edtNote.getText().toString().trim();

        boolean hasNotifPerm = ScheduleAlarmHelper.canPostNotifications(this);
        if (editingSchedule == null) {
            CareSchedule created = new CareSchedule(
                    0, pet.getId(), pet.getName(), category, title,
                    selectedDate, selectedTime, important, done, repeatDays, note
            );
            long newId = scheduleDAO.insertSchedule(created);
            created.setId((int) newId);
            String toastMsg;
            if (done == 1) {
                toastMsg = "Đã lưu lịch chăm sóc (đã hoàn thành)";
            } else if (hasNotifPerm && !DateStatusHelper.isDateTimeInPast(selectedDate, selectedTime)) {
                ScheduleAlarmHelper.scheduleAlarm(this, created);
                toastMsg = "Đã tạo lịch và đặt chuông báo thức nhắc giờ";
            } else {
                ScheduleAlarmHelper.scheduleAlarm(this, created);
                toastMsg = "Đã tạo lịch (hãy cấp quyền Thông báo để nhận chuông nhắc)";
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();
        } else {
            boolean wasDone = editingSchedule.isDone();
            editingSchedule.setPetId(pet.getId());
            editingSchedule.setPetName(pet.getName());
            editingSchedule.setCategory(category);
            editingSchedule.setTitle(title);
            editingSchedule.setDueDate(selectedDate);
            editingSchedule.setDueTime(selectedTime);
            editingSchedule.setIsImportant(important);
            editingSchedule.setIsDone(done);
            editingSchedule.setRepeatDays(repeatDays);
            editingSchedule.setNote(note);
            scheduleDAO.updateSchedule(editingSchedule);
            String toastMsg;
            if (done == 1) {
                ScheduleAlarmHelper.cancelAlarm(this, editingSchedule.getId());
                String nextDate = (!wasDone && repeatDays > 0) ? createNextRepeat(editingSchedule) : "";
                toastMsg = nextDate.isEmpty()
                        ? "Đã cập nhật lịch (đã hoàn thành)"
                        : "Đã xong · Tự tạo kỳ lặp tiếp: " + nextDate;
            } else {
                ScheduleAlarmHelper.scheduleAlarm(this, editingSchedule);
                toastMsg = hasNotifPerm
                        ? "Đã cập nhật lịch chăm sóc và chuông nhắc"
                        : "Đã cập nhật lịch (hãy bật quyền Thông báo để nhận chuông)";
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();
        }
        // Nếu Android 12+ chưa bật quyền Báo thức chính xác thì nhắc người dùng để chuông không bị trễ
        if (done == 0 && !ScheduleAlarmHelper.canScheduleExactAlarms(this)
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            new AlertDialog.Builder(this)
                    .setTitle("Bật báo thức đúng giờ")
                    .setMessage("Để chuông reo đúng từng phút không bị trễ trên điện thoại, hãy bật quyền \"Báo thức & lời nhắc\" cho PetCare.")
                    .setPositiveButton("Mở cài đặt", (d, w) -> {
                        try {
                            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                            intent.setData(Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        } catch (Exception ignored) {
                        }
                        finish();
                    })
                    .setNegativeButton("Để sau", (d, w) -> finish())
                    .setCancelable(false)
                    .show();
            return;
        }
        finish();
    }

    private String createNextRepeat(CareSchedule completed) {
        if (completed.getRepeatDays() <= 0) return "";
        if (scheduleDAO.hasOpenScheduleForPetAndTitle(completed.getPetId(), completed.getTitle())) {
            return "";
        }
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(DateStatusHelper.parseDateMillis(completed.getDueDate()));
        cal.add(Calendar.DAY_OF_YEAR, completed.getRepeatDays());
        while (DateStatusHelper.isDateTimeInPast(
                DateStatusHelper.formatDate(cal.getTimeInMillis()), completed.getDueTime())) {
            cal.add(Calendar.DAY_OF_YEAR, completed.getRepeatDays());
        }
        String nextDate = DateStatusHelper.formatDate(cal.getTimeInMillis());
        CareSchedule next = new CareSchedule(
                0, completed.getPetId(), completed.getPetName(), completed.getCategory(),
                completed.getTitle(), nextDate, completed.getDueTime(),
                completed.getIsImportant(), 0, completed.getRepeatDays(), completed.getNote()
        );
        long newId = scheduleDAO.insertSchedule(next);
        next.setId((int) newId);
        ScheduleAlarmHelper.scheduleAlarm(this, next);
        return nextDate;
    }

    private void confirmDelete() {
        if (editingSchedule == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Bạn có chắc muốn xóa lịch \"" + editingSchedule.getTitle() + "\"?")
                .setPositiveButton("Xóa", (d, w) -> {
                    ScheduleAlarmHelper.cancelAlarm(this, editingSchedule.getId());
                    scheduleDAO.deleteSchedule(editingSchedule.getId());
                    Toast.makeText(this, "Đã xóa lịch hẹn", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    // Implicit Intent (ACTION_SEND) chia sẻ lịch chăm sóc sang ứng dụng khác
    private void shareScheduleText() {
        Pet pet = petList.get(spnPet.getSelectedItemPosition());
        String title = edtTitle.getText().toString().trim();
        if (title.isEmpty()) title = CATEGORIES[spnCategory.getSelectedItemPosition()];
        String msg = "Nhắc lịch chăm sóc thú cưng - PetCare\n"
                + "Thú cưng: " + pet.getName() + "\n"
                + "Việc cần làm: " + title + "\n"
                + "Loại: " + CATEGORIES[spnCategory.getSelectedItemPosition()] + "\n"
                + "Thời gian: " + selectedDate + " lúc " + selectedTime;
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, msg);
        startActivity(Intent.createChooser(shareIntent, "Chia sẻ lịch chăm sóc qua"));
    }
}
