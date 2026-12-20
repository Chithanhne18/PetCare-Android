package com.example.petcare.activity;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.petcare.R;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.database.PetDAO;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.model.Pet;
import com.example.petcare.util.DateStatusHelper;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.ScheduleAlarmHelper;
import com.example.petcare.util.SessionManager;

import java.io.File;
import java.util.Calendar;
import java.util.Locale;

/**
 * Màn hình Thêm / Chỉnh sửa toàn bộ thông tin thú cưng:
 * - Chọn ảnh (GetContent) và chụp ảnh Camera (TakePicture + FileProvider + EXIF rotation)
 * - Tuổi theo ngày/tháng/năm hoặc DatePicker ngày sinh, tự tăng theo thời gian thực
 * - Cân nặng nhập trực tiếp hoặc kéo SeekBar đồng bộ 2 chiều
 * - Thanh nút cố định đáy: Hoàn thành chăm sóc hôm nay & Lưu thay đổi
 */
public class AddEditPetActivity extends AppCompatActivity {

    public static final String EXTRA_PET = "extra_pet";
    public static final String EXTRA_PREFILL_SPECIES = "extra_prefill_species";
    public static final String EXTRA_PREFILL_BREED = "extra_prefill_breed";

    private static final String[] DOG_BREEDS = {"Poodle", "Corgi", "Husky", "Golden Retriever", "Phốc sóc", "Shiba Inu"};
    private static final String[] DOG_IMAGES = {"pet_poodle", "pet_corgi", "pet_husky", "pet_golden", "pet_pomeranian", "pet_shiba"};
    private static final String[] CAT_BREEDS = {"Mèo Anh lông ngắn", "Mèo Ba Tư", "Mèo Munchkin", "Mèo Xiêm", "Mèo Tai cụp", "Mèo Maine Coon", "Mèo Sphynx"};
    private static final String[] CAT_IMAGES = {"pet_british_shorthair", "pet_persian", "pet_munchkin", "pet_siamese", "pet_scottish_fold", "pet_maine_coon", "pet_sphynx"};
    private static final String[] AGE_UNITS = {"Ngày", "Tháng", "Năm"};

    private ImageButton btnBack;
    private TextView tvTitle, tvAgeLabel, tvWeightLabel, tvCaredHint;
    private ImageView imgPreview;
    private EditText edtPetName, edtAgeValue, edtWeightKg, edtNextTask, edtPetNote;
    private RadioGroup rgSpecies;
    private RadioButton rbDog, rbCat;
    private Spinner spnBreed, spnAgeUnit;
    private SeekBar sbWeight;
    private Switch swCaredToday;
    private Button btnPickGallery, btnTakePhoto, btnPickBirthDate, btnMarkCareDone, btnSave, btnDelete;

    private PetDAO petDAO;
    private CareScheduleDAO scheduleDAO;
    private SessionManager sessionManager;
    private Pet editingPet;
    private String originalTask = "";
    private String selectedImagePath = "pet_poodle";
    private String selectedBirthDate = DateStatusHelper.birthDateFromAge(12, 1);
    private boolean hasCustomPhoto = false;
    private boolean updatingWeight = false;
    private boolean updatingAgeFromPicker = false;
    private Uri cameraImageUri;

    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_edit_pet);
        InsetsHelper.applyRootInsetsWithIme(this, R.id.main, true);

        registerPhotoLaunchers();
        initViews();
        petDAO = new PetDAO(this);
        scheduleDAO = new CareScheduleDAO(this);
        sessionManager = new SessionManager(this);

        spnAgeUnit.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, AGE_UNITS));
        spnAgeUnit.setSelection(1); // Mặc định Tháng

        btnBack.setOnClickListener(v -> finish());
        btnPickGallery.setOnClickListener(v -> {
            try {
                galleryLauncher.launch("image/*");
            } catch (Exception e) {
                Toast.makeText(this, "Thiết bị không hỗ trợ trình chọn ảnh", Toast.LENGTH_SHORT).show();
            }
        });
        btnTakePhoto.setOnClickListener(v -> checkCameraPermissionAndOpen());
        btnPickBirthDate.setOnClickListener(v -> showBirthDatePicker());

        setupAgeListeners();
        setupWeightSync();

        rgSpecies.setOnCheckedChangeListener((group, checkedId) -> {
            hasCustomPhoto = false;
            setupBreedSpinner(checkedId != R.id.rbCat, null);
        });

        spnBreed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (hasCustomPhoto) return;
                String[] imgs = rbDog.isChecked() ? DOG_IMAGES : CAT_IMAGES;
                if (position >= 0 && position < imgs.length) {
                    selectedImagePath = imgs[position];
                    ImageUtils.bindPetImage(AddEditPetActivity.this, imgPreview, selectedImagePath);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        Object extra = getIntent().getSerializableExtra(EXTRA_PET);
        if (extra instanceof Pet) {
            editingPet = (Pet) extra;
            populateForEdit(editingPet);
        } else {
            updatingAgeFromPicker = true;
            edtAgeValue.setText("12");
            spnAgeUnit.setSelection(1);
            updatingAgeFromPicker = false;
            selectedBirthDate = DateStatusHelper.birthDateFromAge(12, 1);
            updateAgePreview();

            updatingWeight = true;
            edtWeightKg.setText("4.0");
            sbWeight.setProgress(40);
            updatingWeight = false;

            String preSpecies = getIntent().getStringExtra(EXTRA_PREFILL_SPECIES);
            String preBreed = getIntent().getStringExtra(EXTRA_PREFILL_BREED);
            if (preSpecies != null && preSpecies.toLowerCase(Locale.ROOT).contains("mèo")) {
                rbCat.setChecked(true);
                setupBreedSpinner(false, preBreed);
            } else {
                rbDog.setChecked(true);
                setupBreedSpinner(true, preBreed);
            }
        }

        btnMarkCareDone.setOnClickListener(v -> {
            swCaredToday.setChecked(true);
            savePet(true);
        });
        btnSave.setOnClickListener(v -> savePet(false));
        btnDelete.setOnClickListener(v -> confirmDelete());
        swCaredToday.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (tvCaredHint != null) {
                tvCaredHint.setText(isChecked
                        ? "Đã chọn hoàn thành hôm nay. Nhấn Lưu để quay lại."
                        : "Chưa hoàn thành hôm nay. Bật hoặc nhấn Hoàn thành.");
            }
        });
    }

    private void registerPhotoLaunchers() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) openCameraIntent();
                    else Toast.makeText(this, "Cần cấp quyền Camera để chụp ảnh thú cưng", Toast.LENGTH_SHORT).show();
                }
        );

        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (Boolean.TRUE.equals(success) && cameraImageUri != null) {
                        Bitmap bmp = ImageUtils.loadScaledBitmapFromUri(this, cameraImageUri, 700);
                        if (bmp != null) {
                            applyCustomBitmap(bmp);
                        } else {
                            Toast.makeText(this, "Không đọc được ảnh vừa chụp", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        Bitmap bmp = ImageUtils.loadScaledBitmapFromUri(this, uri, 700);
                        if (bmp != null) {
                            applyCustomBitmap(bmp);
                        } else {
                            Toast.makeText(this, "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );
    }

    private void applyCustomBitmap(Bitmap bmp) {
        String savedPath = ImageUtils.savePetAvatarToInternal(this, bmp);
        if (!savedPath.isEmpty()) {
            selectedImagePath = savedPath;
            hasCustomPhoto = true;
            imgPreview.setImageBitmap(bmp);
            Toast.makeText(this, "Đã lưu ảnh đại diện vào bộ nhớ trong", Toast.LENGTH_SHORT).show();
        }
    }

    private void checkCameraPermissionAndOpen() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, "Thiết bị không có Camera", Toast.LENGTH_SHORT).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCameraIntent();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCameraIntent() {
        try {
            File camDir = new File(getCacheDir(), "camera");
            if (!camDir.exists()) camDir.mkdirs();
            File photoFile = new File(camDir, "avatar_" + System.currentTimeMillis() + ".jpg");
            cameraImageUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePictureLauncher.launch(cameraImageUri);
        } catch (Exception e) {
            Toast.makeText(this, "Không mở được Camera trên thiết bị này", Toast.LENGTH_LONG).show();
        }
    }

    private void setupAgeListeners() {
        edtAgeValue.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (updatingAgeFromPicker) return;
                recomputeBirthDateFromInputs();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        spnAgeUnit.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (updatingAgeFromPicker) return;
                recomputeBirthDateFromInputs();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void recomputeBirthDateFromInputs() {
        String raw = edtAgeValue.getText().toString().trim();
        if (raw.isEmpty()) return;
        try {
            int val = Integer.parseInt(raw);
            if (val < 0) val = 0;
            int unit = spnAgeUnit.getSelectedItemPosition();
            selectedBirthDate = DateStatusHelper.birthDateFromAge(val, unit);
            updateAgePreview();
        } catch (NumberFormatException ignored) {
        }
    }

    private void showBirthDatePicker() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(DateStatusHelper.parseDateMillis(selectedBirthDate));
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedBirthDate = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                    updatingAgeFromPicker = true;
                    syncAgeInputFromBirthDate(selectedBirthDate);
                    updatingAgeFromPicker = false;
                    updateAgePreview();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void syncAgeInputFromBirthDate(String birthDate) {
        int months = DateStatusHelper.monthsFromBirthDate(birthDate);
        if (months >= 12 && months % 12 == 0) {
            edtAgeValue.setText(String.valueOf(months / 12));
            spnAgeUnit.setSelection(2); // Năm
        } else if (months >= 1) {
            edtAgeValue.setText(String.valueOf(months));
            spnAgeUnit.setSelection(1); // Tháng
        } else {
            long days = Math.max(0, (DateStatusHelper.todayStartMillis()
                    - DateStatusHelper.startOfDayMillis(DateStatusHelper.parseDateMillis(birthDate))) / 86_400_000L);
            edtAgeValue.setText(String.valueOf(days));
            spnAgeUnit.setSelection(0); // Ngày
        }
    }

    private void updateAgePreview() {
        String formatted = DateStatusHelper.formatRealTimeAge(
                selectedBirthDate, DateStatusHelper.monthsFromBirthDate(selectedBirthDate));
        tvAgeLabel.setText("Tuổi hiện tại: " + formatted + " (ngày sinh: " + selectedBirthDate + ")");
    }

    private void setupWeightSync() {
        sbWeight.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || updatingWeight) return;
                updatingWeight = true;
                double kg = Math.max(1, progress) / 10.0;
                edtWeightKg.setText(String.format(Locale.US, "%.1f", kg));
                updatingWeight = false;
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        edtWeightKg.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (updatingWeight) return;
                String raw = s.toString().trim().replace(",", ".");
                if (raw.isEmpty()) return;
                try {
                    double kg = Double.parseDouble(raw);
                    if (kg >= 0.1 && kg <= 100.0) {
                        updatingWeight = true;
                        int prog = Math.max(1, Math.min(400, (int) Math.round(kg * 10)));
                        sbWeight.setProgress(prog);
                        updatingWeight = false;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBackPet);
        tvTitle = findViewById(R.id.tvAddEditTitle);
        imgPreview = findViewById(R.id.imgPreviewBreed);
        btnPickGallery = findViewById(R.id.btnPickPetGallery);
        btnTakePhoto = findViewById(R.id.btnTakePetPhoto);
        edtPetName = findViewById(R.id.edtPetName);
        rgSpecies = findViewById(R.id.rgSpecies);
        rbDog = findViewById(R.id.rbDog);
        rbCat = findViewById(R.id.rbCat);
        spnBreed = findViewById(R.id.spnBreed);
        edtAgeValue = findViewById(R.id.edtAgeValue);
        spnAgeUnit = findViewById(R.id.spnAgeUnit);
        btnPickBirthDate = findViewById(R.id.btnPickBirthDate);
        tvAgeLabel = findViewById(R.id.tvAgeLabel);
        tvWeightLabel = findViewById(R.id.tvWeightLabel);
        edtWeightKg = findViewById(R.id.edtWeightKg);
        sbWeight = findViewById(R.id.sbWeight);
        edtNextTask = findViewById(R.id.edtNextTask);
        swCaredToday = findViewById(R.id.swCaredToday);
        tvCaredHint = findViewById(R.id.tvCaredHint);
        edtPetNote = findViewById(R.id.edtPetNote);
        btnMarkCareDone = findViewById(R.id.btnMarkCareDone);
        btnSave = findViewById(R.id.btnSavePet);
        btnDelete = findViewById(R.id.btnDeletePet);
    }

    private void setupBreedSpinner(boolean isDog, String selectBreed) {
        String[] breeds = isDog ? DOG_BREEDS : CAT_BREEDS;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, breeds);
        spnBreed.setAdapter(adapter);

        int idx = 0;
        if (selectBreed != null) {
            for (int i = 0; i < breeds.length; i++) {
                if (breeds[i].equalsIgnoreCase(selectBreed)) {
                    idx = i;
                    break;
                }
            }
        }
        spnBreed.setSelection(idx);
        if (!hasCustomPhoto) {
            selectedImagePath = (isDog ? DOG_IMAGES : CAT_IMAGES)[idx];
            ImageUtils.bindPetImage(this, imgPreview, selectedImagePath);
        }
    }

    private void populateForEdit(Pet pet) {
        tvTitle.setText("Chỉnh sửa hồ sơ thú cưng");
        btnDelete.setVisibility(View.VISIBLE);
        btnMarkCareDone.setVisibility(pet.isCaredToday() ? View.GONE : View.VISIBLE);
        btnSave.setText("Lưu thay đổi");

        edtPetName.setText(pet.getName());
        boolean isDog = !"Mèo".equalsIgnoreCase(pet.getSpecies());
        if (isDog) rbDog.setChecked(true);
        else rbCat.setChecked(true);

        if (pet.getImagePath() != null && pet.getImagePath().startsWith("/")) {
            hasCustomPhoto = true;
            selectedImagePath = pet.getImagePath();
        }
        setupBreedSpinner(isDog, pet.getBreed());
        ImageUtils.bindPetImage(this, imgPreview, selectedImagePath);

        selectedBirthDate = (pet.getBirthDate() != null && !pet.getBirthDate().trim().isEmpty())
                ? pet.getBirthDate()
                : DateStatusHelper.birthDateFromAge(pet.getAgeMonths(), 1);
        updatingAgeFromPicker = true;
        syncAgeInputFromBirthDate(selectedBirthDate);
        updatingAgeFromPicker = false;
        updateAgePreview();

        updatingWeight = true;
        edtWeightKg.setText(String.format(Locale.US, "%.1f", pet.getWeightKg()));
        int wProg = Math.max(1, Math.min(400, (int) Math.round(pet.getWeightKg() * 10)));
        sbWeight.setProgress(wProg);
        updatingWeight = false;

        edtNextTask.setText(pet.getNextCareTask());
        originalTask = pet.getNextCareTask() == null ? "" : pet.getNextCareTask().trim();
        swCaredToday.setChecked(pet.isCaredToday());
        edtPetNote.setText(pet.getNote());
    }

    private void savePet(boolean fromCompleteButton) {
        String name = edtPetName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tên thú cưng", Toast.LENGTH_SHORT).show();
            edtPetName.requestFocus();
            return;
        }
        double weightKg = 4.0;
        String rawWeight = edtWeightKg.getText().toString().trim().replace(",", ".");
        try {
            weightKg = Double.parseDouble(rawWeight);
            if (weightKg < 0.1 || weightKg > 150) {
                edtWeightKg.setError("Cân nặng không hợp lệ (0.1 đến 150 kg)");
                edtWeightKg.requestFocus();
                return;
            }
        } catch (NumberFormatException e) {
            edtWeightKg.setError("Vui lòng nhập số cân nặng hợp lệ");
            edtWeightKg.requestFocus();
            return;
        }

        String species = rbDog.isChecked() ? "Chó" : "Mèo";
        String breed = spnBreed.getSelectedItem() == null ? "Khác" : spnBreed.getSelectedItem().toString();
        int ageMonths = DateStatusHelper.monthsFromBirthDate(selectedBirthDate);
        String task = edtNextTask.getText().toString().trim();
        int cared = (fromCompleteButton || swCaredToday.isChecked()) ? 1 : 0;
        String note = edtPetNote.getText().toString().trim();

        if (editingPet == null) {
            int userId = Math.max(1, sessionManager.getUserId());
            long newPetId = petDAO.insertPet(new Pet(0, userId, name, species, breed, ageMonths, selectedBirthDate,
                    weightKg, selectedImagePath, task, cared, cared == 1 ? DateStatusHelper.todayFormatted() : "", note));
            boolean createdAutoSchedule = syncTaskToSchedule((int) newPetId, name, "", task, cared);
            Toast.makeText(this,
                    createdAutoSchedule
                            ? "Đã thêm " + name + " và tự tạo lịch nhắc trong Tab Lịch chăm"
                            : "Đã thêm " + name,
                    Toast.LENGTH_SHORT).show();
        } else {
            editingPet.setName(name);
            editingPet.setSpecies(species);
            editingPet.setBreed(breed);
            editingPet.setAgeMonths(ageMonths);
            editingPet.setBirthDate(selectedBirthDate);
            editingPet.setWeightKg(weightKg);
            editingPet.setImagePath(selectedImagePath);
            editingPet.setNextCareTask(task);
            editingPet.setIsCaredToday(cared);
            editingPet.setLastCaredDate(cared == 1 ? DateStatusHelper.todayFormatted() : "");
            editingPet.setNote(note);
            petDAO.updatePet(editingPet);
            boolean createdAutoSchedule = syncTaskToSchedule(editingPet.getId(), name, originalTask, task, cared);
            Toast.makeText(this,
                    fromCompleteButton
                            ? "Đã hoàn thành chăm sóc cho " + name + " hôm nay!"
                            : (createdAutoSchedule
                                    ? "Đã cập nhật " + name + " và đồng bộ lịch nhắc tự động"
                                    : "Đã cập nhật " + name),
                    Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /**
     * Đồng bộ "Việc chăm sóc sắp tới" sang bảng care_schedules để tự nhắc ở Tab Lịch chăm sóc
     * và cập nhật/xóa lịch tự tạo cũ khi người dùng đổi hoặc xóa việc (không để sót lịch mồ côi).
     */
    private boolean syncTaskToSchedule(int petId, String petName, String prevTask, String task, int cared) {
        if (petId <= 0) return false;
        String cleanTask = task == null ? "" : task.trim();
        String cleanPrev = prevTask == null ? "" : prevTask.trim();

        CareSchedule oldAuto = !cleanPrev.isEmpty()
                ? scheduleDAO.findOpenAutoScheduleForPet(petId, cleanPrev)
                : null;

        if (cared == 1 || cleanTask.isEmpty()) {
            if (oldAuto != null) {
                ScheduleAlarmHelper.cancelAlarm(this, oldAuto.getId());
                if (cared == 1) {
                    scheduleDAO.updateDoneStatus(oldAuto.getId(), true);
                } else {
                    scheduleDAO.deleteSchedule(oldAuto.getId());
                }
            }
            return false;
        }

        // Nếu người dùng đổi nội dung từ A sang B thì cập nhật luôn lịch tự tạo A -> B
        if (oldAuto != null && !cleanPrev.equalsIgnoreCase(cleanTask)) {
            oldAuto.setPetName(petName);
            oldAuto.setTitle(cleanTask);
            oldAuto.setCategory(inferCategory(cleanTask));
            scheduleDAO.updateSchedule(oldAuto);
            ScheduleAlarmHelper.scheduleAlarm(this, oldAuto);
            return true;
        }

        if (scheduleDAO.hasOpenScheduleForPetAndTitle(petId, cleanTask)) {
            return false;
        }
        Calendar cal = Calendar.getInstance();
        if (cal.get(Calendar.HOUR_OF_DAY) >= 20) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
            cal.set(Calendar.HOUR_OF_DAY, 9);
            cal.set(Calendar.MINUTE, 0);
        } else {
            cal.add(Calendar.HOUR_OF_DAY, 2);
            cal.set(Calendar.MINUTE, 0);
        }
        String dueDate = DateStatusHelper.formatDate(cal.getTimeInMillis());
        String dueTime = String.format(Locale.getDefault(), "%02d:%02d",
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
        String category = inferCategory(cleanTask);

        CareSchedule autoSchedule = new CareSchedule(
                0, petId, petName, category, cleanTask, dueDate, dueTime, 0, 0,
                "Tự tạo từ hồ sơ thú cưng"
        );
        long newSchId = scheduleDAO.insertSchedule(autoSchedule);
        autoSchedule.setId((int) newSchId);
        ScheduleAlarmHelper.scheduleAlarm(this, autoSchedule);
        return true;
    }

    private String inferCategory(String task) {
        String lower = task.toLowerCase(Locale.ROOT);
        if (lower.contains("tiêm") || lower.contains("vắc") || lower.contains("vac")) return "Tiêm phòng";
        if (lower.contains("giun")) return "Tẩy giun";
        if (lower.contains("tắm")) return "Tắm rửa";
        if (lower.contains("tai")) return "Vệ sinh tai";
        if (lower.contains("móng")) return "Cắt móng";
        if (lower.contains("cân")) return "Cân nặng";
        if (lower.contains("ăn")) return "Cho ăn";
        return "Chăm sóc";
    }

    private void confirmDelete() {
        if (editingPet == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Xóa hồ sơ của " + editingPet.getName() + " sẽ xóa luôn lịch chăm sóc liên quan. Tiếp tục?")
                .setPositiveButton("Xóa", (d, w) -> {
                    ScheduleAlarmHelper.cancelAlarmsForPet(this, Math.max(1, sessionManager.getUserId()), editingPet.getId());
                    petDAO.deletePet(editingPet.getId());
                    Toast.makeText(this, "Đã xóa " + editingPet.getName(), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
