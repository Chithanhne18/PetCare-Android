package com.example.petcare.activity;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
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
import com.example.petcare.database.PetDAO;
import com.example.petcare.model.Pet;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.SessionManager;

import java.io.File;
import java.util.Locale;

/**
 * Màn hình Thêm / Chỉnh sửa hồ sơ thú cưng.
 * Minh họa: FrameLayout, RadioGroup/RadioButton, Spinner, SeekBar, Switch,
 * ActivityForResult chọn ảnh từ thư viện / chụp camera (FileProvider) và lưu vào Internal Storage.
 */
public class AddEditPetActivity extends AppCompatActivity {

    public static final String EXTRA_PET = "extra_pet";
    public static final String EXTRA_PREFILL_SPECIES = "extra_prefill_species";
    public static final String EXTRA_PREFILL_BREED = "extra_prefill_breed";

    private static final String[] DOG_BREEDS = {"Poodle", "Corgi", "Husky", "Golden Retriever"};
    private static final String[] DOG_IMAGES = {"pet_poodle", "pet_corgi", "pet_husky", "pet_golden"};
    private static final String[] CAT_BREEDS = {"Mèo Anh lông ngắn", "Mèo Ba Tư", "Mèo Munchkin", "Mèo Ragdoll"};
    private static final String[] CAT_IMAGES = {"pet_british_shorthair", "pet_persian", "pet_munchkin", "pet_ragdoll"};

    private ImageButton btnBack;
    private TextView tvTitle, tvAgeLabel, tvWeightLabel, tvCaredHint;
    private ImageView imgPreview;
    private EditText edtPetName, edtNextTask, edtPetNote;
    private RadioGroup rgSpecies;
    private RadioButton rbDog, rbCat;
    private Spinner spnBreed;
    private SeekBar sbAge, sbWeight;
    private Switch swCaredToday;
    private Button btnPickGallery, btnTakePhoto, btnMarkCareDone, btnSave, btnDelete;

    private PetDAO petDAO;
    private SessionManager sessionManager;
    private Pet editingPet;
    private String selectedImagePath = "pet_poodle";
    private boolean hasCustomPhoto = false;
    private Uri cameraImageUri;

    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<Intent> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_edit_pet);
        InsetsHelper.applyRootInsetsWithIme(this, R.id.main, true);

        registerPhotoLaunchers();
        initViews();
        petDAO = new PetDAO(this);
        sessionManager = new SessionManager(this);

        btnBack.setOnClickListener(v -> finish());
        btnPickGallery.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            intent.setType("image/*");
            galleryLauncher.launch(intent);
        });
        btnTakePhoto.setOnClickListener(v -> checkCameraPermissionAndOpen());

        sbAge.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvAgeLabel.setText("Tuổi: " + Math.max(1, progress) + " tháng");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbWeight.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                double kg = Math.max(5, progress) / 10.0;
                tvWeightLabel.setText(String.format(Locale.getDefault(), "Cân nặng: %.1f kg", kg));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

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
            String preSpecies = getIntent().getStringExtra(EXTRA_PREFILL_SPECIES);
            String preBreed = getIntent().getStringExtra(EXTRA_PREFILL_BREED);
            if (preSpecies != null && preSpecies.toLowerCase().contains("mèo")) {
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
                    else Toast.makeText(this, "Cần cấp quyền Camera để chụp ảnh", Toast.LENGTH_SHORT).show();
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        Bitmap bmp = null;
                        if (cameraImageUri != null) {
                            bmp = ImageUtils.loadScaledBitmapFromUri(this, cameraImageUri, 600);
                        }
                        if (bmp == null && result.getData() != null && result.getData().getExtras() != null) {
                            Object data = result.getData().getExtras().get("data");
                            if (data instanceof Bitmap) bmp = (Bitmap) data;
                        }
                        if (bmp != null) {
                            applyCustomBitmap(bmp);
                        }
                    }
                }
        );

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            Bitmap bmp = ImageUtils.loadScaledBitmapFromUri(this, uri, 600);
                            if (bmp != null) {
                                applyCustomBitmap(bmp);
                            } else {
                                Toast.makeText(this, "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show();
                            }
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
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            cameraLauncher.launch(intent);
        } catch (Exception e) {
            cameraImageUri = null;
            cameraLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        }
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
        tvAgeLabel = findViewById(R.id.tvAgeLabel);
        sbAge = findViewById(R.id.sbAge);
        tvWeightLabel = findViewById(R.id.tvWeightLabel);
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

        int age = Math.max(1, pet.getAgeMonths());
        sbAge.setProgress(age);
        tvAgeLabel.setText("Tuổi: " + age + " tháng");

        int wProg = Math.max(5, Math.min(400, (int) Math.round(pet.getWeightKg() * 10)));
        sbWeight.setProgress(wProg);
        tvWeightLabel.setText(String.format(Locale.getDefault(), "Cân nặng: %.1f kg", pet.getWeightKg()));

        edtNextTask.setText(pet.getNextCareTask());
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
        String species = rbDog.isChecked() ? "Chó" : "Mèo";
        String breed = spnBreed.getSelectedItem() == null ? "Khác" : spnBreed.getSelectedItem().toString();
        int ageMonths = Math.max(1, sbAge.getProgress());
        double weightKg = Math.max(5, sbWeight.getProgress()) / 10.0;
        String task = edtNextTask.getText().toString().trim();
        int cared = (fromCompleteButton || swCaredToday.isChecked()) ? 1 : 0;
        String note = edtPetNote.getText().toString().trim();

        if (editingPet == null) {
            int userId = Math.max(1, sessionManager.getUserId());
            petDAO.insertPet(new Pet(0, userId, name, species, breed, ageMonths, weightKg, selectedImagePath, task, cared, note));
            Toast.makeText(this, "Đã thêm " + name, Toast.LENGTH_SHORT).show();
        } else {
            editingPet.setName(name);
            editingPet.setSpecies(species);
            editingPet.setBreed(breed);
            editingPet.setAgeMonths(ageMonths);
            editingPet.setWeightKg(weightKg);
            editingPet.setImagePath(selectedImagePath);
            editingPet.setNextCareTask(task);
            editingPet.setIsCaredToday(cared);
            editingPet.setNote(note);
            petDAO.updatePet(editingPet);
            Toast.makeText(this,
                    fromCompleteButton
                            ? "Đã hoàn thành chăm sóc cho " + name + " hôm nay!"
                            : "Đã cập nhật " + name,
                    Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private void confirmDelete() {
        if (editingPet == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Xóa hồ sơ của " + editingPet.getName() + " sẽ xóa luôn lịch chăm sóc liên quan. Tiếp tục?")
                .setPositiveButton("Xóa", (d, w) -> {
                    petDAO.deletePet(editingPet.getId());
                    Toast.makeText(this, "Đã xóa " + editingPet.getName(), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
