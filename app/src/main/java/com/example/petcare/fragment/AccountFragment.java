package com.example.petcare.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.activity.AiChatActivity;
import com.example.petcare.activity.LoginActivity;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.database.PetDAO;
import com.example.petcare.database.UserDAO;
import com.example.petcare.model.User;
import com.example.petcare.network.GeminiApiClient;
import com.example.petcare.network.WeatherApiClient;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.SessionManager;

import java.io.File;

/**
 * Tab 5: Tài khoản chủ nuôi (email, số điện thoại trong SQLite users),
 * thống kê tách nhóm đồng bộ tức thì (Thú cưng, Đã chăm hôm nay; Lịch đang chờ, Quá hạn, Đã xong)
 * và ghi chú riêng theo từng tài khoản trong bộ nhớ trong.
 */
public class AccountFragment extends Fragment {

    private FrameLayout flOwnerAvatar;
    private ImageView imgOwnerAvatar;
    private TextView tvChangeAvatarHint, tvAccountName, tvAccountUsername, tvAccountEmail, tvAccountPhone;
    private TextView tvStatPets, tvStatCared, tvStatPending, tvStatOverdue, tvStatDone;
    private TextView tvWeatherKeyStatus, tvGeminiKeyStatus, btnEditProfile;
    private EditText edtOwnerMemo;
    private Button btnChangePassword, btnSaveMemo, btnOpenAi, btnLogout, btnExit;

    private SessionManager sessionManager;
    private PetDAO petDAO;
    private CareScheduleDAO scheduleDAO;
    private UserDAO userDAO;

    private Uri cameraAvatarUri;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Uri> takeAvatarLauncher;
    private ActivityResultLauncher<String> galleryAvatarLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) openAvatarCamera();
                    else Toast.makeText(requireContext(), "Cần cấp quyền Camera để chụp ảnh đại diện", Toast.LENGTH_SHORT).show();
                }
        );
        takeAvatarLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (Boolean.TRUE.equals(success) && cameraAvatarUri != null) {
                        savePickedAvatarUri(cameraAvatarUri);
                    }
                }
        );
        galleryAvatarLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        savePickedAvatarUri(uri);
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);

        flOwnerAvatar = view.findViewById(R.id.flOwnerAvatar);
        imgOwnerAvatar = view.findViewById(R.id.imgOwnerAvatar);
        imgOwnerAvatar.setClipToOutline(true);
        tvChangeAvatarHint = view.findViewById(R.id.tvChangeAvatarHint);
        tvAccountName = view.findViewById(R.id.tvAccountName);
        tvAccountUsername = view.findViewById(R.id.tvAccountUsername);
        tvAccountEmail = view.findViewById(R.id.tvAccountEmail);
        tvAccountPhone = view.findViewById(R.id.tvAccountPhone);
        btnEditProfile = view.findViewById(R.id.btnEditProfile);
        btnChangePassword = view.findViewById(R.id.btnChangePassword);
        tvStatPets = view.findViewById(R.id.tvStatPets);
        tvStatCared = view.findViewById(R.id.tvStatCared);
        tvStatPending = view.findViewById(R.id.tvStatPending);
        tvStatOverdue = view.findViewById(R.id.tvStatOverdue);
        tvStatDone = view.findViewById(R.id.tvStatDone);
        tvWeatherKeyStatus = view.findViewById(R.id.tvWeatherKeyStatus);
        tvGeminiKeyStatus = view.findViewById(R.id.tvGeminiKeyStatus);
        edtOwnerMemo = view.findViewById(R.id.edtOwnerMemo);
        btnSaveMemo = view.findViewById(R.id.btnSaveMemo);
        btnOpenAi = view.findViewById(R.id.btnOpenAiFromAccount);
        btnLogout = view.findViewById(R.id.logout_btn);
        btnExit = view.findViewById(R.id.logout_exit);

        sessionManager = new SessionManager(requireContext());
        petDAO = new PetDAO(requireContext());
        scheduleDAO = new CareScheduleDAO(requireContext());
        userDAO = new UserDAO(requireContext());

        bindProfileHeader();
        edtOwnerMemo.setText(ImageUtils.readOwnerMemo(requireContext(), sessionManager.getUserId()));

        flOwnerAvatar.setOnClickListener(v -> showChangeAvatarDialog());
        tvChangeAvatarHint.setOnClickListener(v -> showChangeAvatarDialog());
        btnEditProfile.setOnClickListener(v -> showEditProfileDialog());
        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());

        btnSaveMemo.setOnClickListener(v -> {
            boolean ok = ImageUtils.writeOwnerMemo(
                    requireContext(),
                    sessionManager.getUserId(),
                    edtOwnerMemo.getText().toString().trim()
            );
            Toast.makeText(requireContext(),
                    ok ? "Đã lưu ghi chú riêng vào bộ nhớ trong" : "Không lưu được ghi chú",
                    Toast.LENGTH_SHORT).show();
        });

        btnOpenAi.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AiChatActivity.class)));

        btnLogout.setOnClickListener(v -> {
            sessionManager.clearSession();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        btnExit.setOnClickListener(v -> {
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            startActivity(homeIntent);
            if (getActivity() != null) {
                getActivity().finish();
            }
        });

        return view;
    }

    private void bindProfileHeader() {
        User dbUser = userDAO.getUserById(sessionManager.getUserId());
        String fullName = dbUser != null ? dbUser.getFullName() : sessionManager.getFullName();
        String username = dbUser != null ? dbUser.getUsername() : sessionManager.getUsername();
        String email = dbUser != null ? dbUser.getEmail() : sessionManager.getEmail();
        String phone = dbUser != null ? dbUser.getPhone() : sessionManager.getPhone();
        String avatarPath = dbUser != null ? dbUser.getAvatarPath() : "";

        ImageUtils.bindOwnerAvatar(requireContext(), imgOwnerAvatar, avatarPath);
        tvAccountName.setText(fullName);
        tvAccountUsername.setText("@" + username + " · Chủ nuôi thú cưng");
        tvAccountEmail.setText("Email: " + (email.isEmpty() ? "Chưa cập nhật" : email));
        tvAccountPhone.setText("Số điện thoại: " + (phone.isEmpty() ? "Chưa cập nhật" : phone));
    }

    private void showChangeAvatarDialog() {
        User dbUser = userDAO.getUserById(sessionManager.getUserId());
        boolean hasCustom = dbUser != null && dbUser.getAvatarPath() != null && !dbUser.getAvatarPath().isEmpty();
        String[] options = hasCustom
                ? new String[]{"Chọn ảnh từ thư viện", "Chụp ảnh bằng Camera", "Khôi phục ảnh mặc định"}
                : new String[]{"Chọn ảnh từ thư viện", "Chụp ảnh bằng Camera"};

        new AlertDialog.Builder(requireContext())
                .setTitle("Đổi ảnh đại diện chủ nuôi")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        try {
                            galleryAvatarLauncher.launch("image/*");
                        } catch (Exception e) {
                            Toast.makeText(requireContext(), "Thiết bị không hỗ trợ trình chọn ảnh", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        checkCameraAndCaptureAvatar();
                    } else {
                        int uid = sessionManager.getUserId();
                        userDAO.updateAvatar(uid, "");
                        ImageUtils.deleteOwnerAvatarFile(requireContext(), uid);
                        ImageUtils.bindOwnerAvatar(requireContext(), imgOwnerAvatar, "");
                        Toast.makeText(requireContext(), "Đã khôi phục ảnh đại diện mặc định", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void checkCameraAndCaptureAvatar() {
        if (!requireContext().getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(requireContext(), "Thiết bị không có Camera", Toast.LENGTH_SHORT).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openAvatarCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openAvatarCamera() {
        try {
            File camDir = new File(requireContext().getCacheDir(), "camera");
            if (!camDir.exists()) camDir.mkdirs();
            File photoFile = new File(camDir, "owner_avatar_" + System.currentTimeMillis() + ".jpg");
            cameraAvatarUri = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    photoFile
            );
            takeAvatarLauncher.launch(cameraAvatarUri);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Không mở được Camera trên thiết bị này", Toast.LENGTH_SHORT).show();
        }
    }

    private void savePickedAvatarUri(Uri uri) {
        if (!isAdded()) return;
        Bitmap bmp = ImageUtils.loadScaledBitmapFromUri(requireContext(), uri, 600);
        if (bmp == null) {
            Toast.makeText(requireContext(), "Không đọc được hình ảnh vừa chọn", Toast.LENGTH_SHORT).show();
            return;
        }
        int uid = sessionManager.getUserId();
        String savedPath = ImageUtils.saveOwnerAvatarToInternal(requireContext(), uid, bmp);
        if (!savedPath.isEmpty()) {
            userDAO.updateAvatar(uid, savedPath);
            ImageUtils.bindOwnerAvatar(requireContext(), imgOwnerAvatar, savedPath);
            Toast.makeText(requireContext(), "Đã cập nhật ảnh đại diện chủ nuôi", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(requireContext(), "Không lưu được ảnh đại diện", Toast.LENGTH_SHORT).show();
        }
    }

    private void showEditProfileDialog() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (10 * d), (int) (20 * d), (int) (4 * d));

        EditText edtName = new EditText(requireContext());
        edtName.setHint("Họ và tên");
        edtName.setText(sessionManager.getFullName());

        EditText edtEmail = new EditText(requireContext());
        edtEmail.setHint("Email liên kết");
        edtEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        edtEmail.setText(sessionManager.getEmail());

        EditText edtPhone = new EditText(requireContext());
        edtPhone.setHint("Số điện thoại");
        edtPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        edtPhone.setText(sessionManager.getPhone());

        User dbUser = userDAO.getUserById(sessionManager.getUserId());
        if (dbUser != null) {
            edtName.setText(dbUser.getFullName());
            edtEmail.setText(dbUser.getEmail());
            edtPhone.setText(dbUser.getPhone());
        }

        box.addView(edtName);
        box.addView(edtEmail);
        box.addView(edtPhone);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Cập nhật thông tin tài khoản")
                .setView(box)
                .setPositiveButton("Lưu", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(dInterface -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = edtName.getText().toString().trim();
            String email = edtEmail.getText().toString().trim();
            String phone = edtPhone.getText().toString().trim();
            if (name.isEmpty()) {
                edtName.setError("Họ tên không được để trống");
                edtName.requestFocus();
                return;
            }
            if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                edtEmail.setError("Email không hợp lệ");
                edtEmail.requestFocus();
                return;
            }
            if (!phone.isEmpty() && !phone.matches("^[0-9]{9,11}$")) {
                edtPhone.setError("Số điện thoại gồm 9 đến 11 chữ số");
                edtPhone.requestFocus();
                return;
            }
            userDAO.updateProfile(sessionManager.getUserId(), name, email, phone);
            sessionManager.updateProfileCache(name, email, phone);
            bindProfileHeader();
            dialog.dismiss();
            Toast.makeText(requireContext(), "Đã cập nhật thông tin tài khoản", Toast.LENGTH_SHORT).show();
        }));

        dialog.show();
    }

    private void showChangePasswordDialog() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (10 * d), (int) (20 * d), (int) (4 * d));

        EditText edtOld = new EditText(requireContext());
        edtOld.setHint("Mật khẩu hiện tại (hoặc mật khẩu tạm)");
        edtOld.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        EditText edtNew = new EditText(requireContext());
        edtNew.setHint("Mật khẩu mới (tối thiểu 6 ký tự)");
        edtNew.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        EditText edtConfirm = new EditText(requireContext());
        edtConfirm.setHint("Nhập lại mật khẩu mới");
        edtConfirm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        box.addView(edtOld);
        box.addView(edtNew);
        box.addView(edtConfirm);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Đổi mật khẩu")
                .setView(box)
                .setPositiveButton("Lưu mật khẩu mới", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(dInterface -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String oldPwd = edtOld.getText().toString();
            String newPwd = edtNew.getText().toString();
            String confirmPwd = edtConfirm.getText().toString();

            if (oldPwd.isEmpty() || newPwd.isEmpty() || confirmPwd.isEmpty()) {
                Toast.makeText(requireContext(), "Vui lòng nhập đầy đủ các ô", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPwd.length() < 6) {
                Toast.makeText(requireContext(), "Mật khẩu mới cần tối thiểu 6 ký tự", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!newPwd.equals(confirmPwd)) {
                Toast.makeText(requireContext(), "Mật khẩu mới nhập lại chưa khớp", Toast.LENGTH_SHORT).show();
                return;
            }
            User dbUser = userDAO.getUserById(sessionManager.getUserId());
            if (dbUser == null || userDAO.authenticate(dbUser.getUsername(), oldPwd) == null) {
                Toast.makeText(requireContext(), "Mật khẩu hiện tại chưa đúng", Toast.LENGTH_SHORT).show();
                return;
            }
            userDAO.updatePassword(dbUser.getId(), newPwd);
            dialog.dismiss();
            Toast.makeText(requireContext(), "Đã đổi mật khẩu thành công", Toast.LENGTH_SHORT).show();
        }));

        dialog.show();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshStats();
    }

    public void refreshStats() {
        if (!isAdded() || petDAO == null || scheduleDAO == null || sessionManager == null) return;
        int userId = sessionManager.getUserId();
        bindProfileHeader();
        tvStatPets.setText(String.valueOf(petDAO.countPets(userId)));
        tvStatCared.setText(String.valueOf(petDAO.countCaredPets(userId)));
        int[] counts = scheduleDAO.getScheduleCounts(userId);
        tvStatPending.setText(String.valueOf(counts[0]));
        tvStatOverdue.setText(String.valueOf(counts[1]));
        tvStatDone.setText(String.valueOf(counts[2]));

        boolean hasWeatherKey = new WeatherApiClient(requireContext()).hasApiKey();
        tvWeatherKeyStatus.setText(hasWeatherKey
                ? "OpenWeatherMap API: Đã gắn khóa API"
                : "OpenWeatherMap API: Chưa gắn khóa trong file local.properties");

        boolean hasGeminiKey = new GeminiApiClient(requireContext()).hasApiKey();
        tvGeminiKeyStatus.setText(hasGeminiKey
                ? "Gemini AI API: Đã gắn khóa API"
                : "Gemini AI API: Chưa gắn GEMINI_API_KEY trong local.properties");
    }
}
