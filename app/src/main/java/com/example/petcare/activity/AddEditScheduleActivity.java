package com.example.petcare.activity;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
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
import com.example.petcare.util.DateStatusHelper;
import com.example.petcare.util.InsetsHelper;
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
            "Tiêm phòng", "Tẩy giun", "Tắm rửa", "Vệ sinh tai", "Cắt móng", "Cho ăn", "Cân nặng"
    };

    private TextView tvTitle;
    private ImageButton btnBack, btnShare;
    private Spinner spnPet, spnCategory;
    private EditText edtTitle, edtNote;
    private Button btnPickDate, btnPickTime, btnSave, btnDelete;
    private ToggleButton tbImportant;
    private Switch swDone;

    private PetDAO petDAO;
    private CareScheduleDAO scheduleDAO;
    private List<Pet> petList = new ArrayList<>();
    private CareSchedule editingSchedule;
    private String selectedDate = DateStatusHelper.todayFormatted();
    private String selectedTime = "09:00";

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
        edtTitle = findViewById(R.id.edtSchTitle);
        edtNote = findViewById(R.id.edtSchNote);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnPickTime = findViewById(R.id.btnPickTime);
        tbImportant = findViewById(R.id.tbSchImportant);
        swDone = findViewById(R.id.swSchDoneForm);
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

        btnPickDate.setText(selectedDate);
        btnPickTime.setText(selectedTime);

        Object extra = getIntent().getSerializableExtra(EXTRA_SCHEDULE);
        if (extra instanceof CareSchedule) {
            editingSchedule = (CareSchedule) extra;
            populateForEdit(editingSchedule);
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
        btnPickDate.setText(selectedDate);
        btnPickTime.setText(selectedTime);
        tbImportant.setChecked(s.isImportant());
        swDone.setChecked(s.isDone());
        edtNote.setText(s.getNote());
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(DateStatusHelper.parseDateMillis(selectedDate));
        new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                    btnPickDate.setText(selectedDate);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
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
                    selectedTime = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minuteOfHour);
                    btnPickTime.setText(selectedTime);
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
        Pet pet = petList.get(spnPet.getSelectedItemPosition());
        String category = CATEGORIES[spnCategory.getSelectedItemPosition()];
        int important = tbImportant.isChecked() ? 1 : 0;
        int done = swDone.isChecked() ? 1 : 0;
        String note = edtNote.getText().toString().trim();

        if (editingSchedule == null) {
            scheduleDAO.insertSchedule(new CareSchedule(
                    0, pet.getId(), pet.getName(), category, title,
                    selectedDate, selectedTime, important, done, note
            ));
            Toast.makeText(this, "Đã tạo lịch chăm sóc mới", Toast.LENGTH_SHORT).show();
        } else {
            editingSchedule.setPetId(pet.getId());
            editingSchedule.setPetName(pet.getName());
            editingSchedule.setCategory(category);
            editingSchedule.setTitle(title);
            editingSchedule.setDueDate(selectedDate);
            editingSchedule.setDueTime(selectedTime);
            editingSchedule.setIsImportant(important);
            editingSchedule.setIsDone(done);
            editingSchedule.setNote(note);
            scheduleDAO.updateSchedule(editingSchedule);
            Toast.makeText(this, "Đã cập nhật lịch chăm sóc", Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private void confirmDelete() {
        if (editingSchedule == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Bạn có chắc muốn xóa lịch \"" + editingSchedule.getTitle() + "\"?")
                .setPositiveButton("Xóa", (d, w) -> {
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
