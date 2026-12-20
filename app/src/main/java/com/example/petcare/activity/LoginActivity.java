package com.example.petcare.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.database.UserDAO;
import com.example.petcare.model.User;
import com.example.petcare.network.SmtpEmailSender;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.SessionManager;

import java.security.SecureRandom;

/**
 * Màn hình Đăng nhập xác thực trực tiếp qua SQLite (bảng users, mật khẩu băm SHA-256)
 * kết hợp ghi nhớ phiên bằng SharedPreferences.
 */
public class LoginActivity extends AppCompatActivity {

    private EditText usernameInput, passwordInput;
    private CheckBox rememberMe;
    private Button loginBtn;
    private TextView tvForgotPassword, tvGoToRegister;
    private SessionManager sessionManager;
    private UserDAO userDAO;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        InsetsHelper.applyRootInsetsWithIme(this, R.id.main, false);

        sessionManager = new SessionManager(this);
        userDAO = new UserDAO(this);

        if (sessionManager.isLoggedInRemembered() && userDAO.getUserById(sessionManager.getUserId()) != null) {
            goToMain();
            return;
        }

        usernameInput = findViewById(R.id.username_input);
        passwordInput = findViewById(R.id.password_input);
        rememberMe = findViewById(R.id.rememberMe);
        loginBtn = findViewById(R.id.login_btn);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvGoToRegister = findViewById(R.id.tvGoToRegister);

        loginBtn.setOnClickListener(v -> {
            String user = usernameInput.getText().toString().trim();
            String pass = passwordInput.getText().toString();

            if (user.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu", Toast.LENGTH_SHORT).show();
                return;
            }
            User authenticated = userDAO.authenticate(user, pass);
            if (authenticated != null) {
                sessionManager.saveLoginSession(
                        authenticated.getId(),
                        authenticated.getUsername(),
                        authenticated.getFullName(),
                        authenticated.getEmail(),
                        authenticated.getPhone(),
                        rememberMe.isChecked()
                );
                Toast.makeText(this, "Xin chào " + authenticated.getFullName() + "!", Toast.LENGTH_SHORT).show();
                goToMain();
            } else {
                Toast.makeText(this, "Sai tài khoản hoặc mật khẩu. Vui lòng kiểm tra lại hoặc đăng ký mới", Toast.LENGTH_LONG).show();
            }
        });

        tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        tvGoToRegister.setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));
    }

    private void showForgotPasswordDialog() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (10 * d), (int) (20 * d), (int) (4 * d));

        TextView guide = new TextView(this);
        guide.setText("Nhập tên đăng nhập và email đã đăng ký. Hệ thống sẽ gửi mật khẩu tạm mới trực tiếp về hộp thư email của bạn.");
        guide.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        guide.setTextSize(13f);
        guide.setPadding(0, 0, 0, (int) (10 * d));

        EditText edtUser = new EditText(this);
        edtUser.setHint("Tên đăng nhập");
        edtUser.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        String typedUser = usernameInput.getText().toString().trim();
        if (!typedUser.isEmpty()) {
            edtUser.setText(typedUser);
        }

        EditText edtEmail = new EditText(this);
        edtEmail.setHint("Email đã đăng ký (VD: ten@gmail.com)");
        edtEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        box.addView(guide);
        box.addView(edtUser);
        box.addView(edtEmail);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Quên mật khẩu")
                .setView(box)
                .setPositiveButton("Gửi mật khẩu tạm", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(dInterface -> {
            Button btnSend = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSend.setOnClickListener(v -> {
                String user = edtUser.getText().toString().trim();
                String email = edtEmail.getText().toString().trim();
                if (user.isEmpty()) {
                    edtUser.setError("Vui lòng nhập tên đăng nhập");
                    edtUser.requestFocus();
                    return;
                }
                if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    edtEmail.setError("Vui lòng nhập email hợp lệ");
                    edtEmail.requestFocus();
                    return;
                }
                User matched = userDAO.verifyRecoveryEmail(user, email);
                if (matched == null) {
                    Toast.makeText(this, "Tên đăng nhập và email chưa khớp với tài khoản nào", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!SmtpEmailSender.isConfigured()) {
                    Toast.makeText(this, "Chưa cấu hình SMTP_USER và SMTP_PASS trong local.properties để gửi email", Toast.LENGTH_LONG).show();
                    return;
                }

                String tempPassword = generateTempPassword();
                btnSend.setEnabled(false);
                btnSend.setText("Đang gửi...");
                SmtpEmailSender.sendTempPasswordEmail(
                        matched.getEmail(),
                        matched.getFullName(),
                        matched.getUsername(),
                        tempPassword,
                        new SmtpEmailSender.Callback() {
                            @Override
                            public void onSuccess() {
                                if (isFinishing() || isDestroyed()) return;
                                // Chỉ ghi đè mật khẩu trong SQLite SAU KHI gửi email thành công để tránh khóa tài khoản nếu lỗi mạng
                                userDAO.updatePassword(matched.getId(), tempPassword);
                                dialog.dismiss();
                                usernameInput.setText(matched.getUsername());
                                passwordInput.setText("");
                                passwordInput.requestFocus();
                                new AlertDialog.Builder(LoginActivity.this)
                                        .setTitle("Đã gửi mật khẩu tạm")
                                        .setMessage("Mật khẩu tạm mới đã được gửi về email " + maskEmail(matched.getEmail())
                                                + ".\n\nHãy mở hộp thư (hoặc mục Thư rác/Spam), đăng nhập bằng mật khẩu tạm rồi vào Tab Tài khoản -> Đổi mật khẩu để đặt mật khẩu riêng.")
                                        .setPositiveButton("Đã hiểu", null)
                                        .show();
                            }

                            @Override
                            public void onError(String message) {
                                if (isFinishing() || isDestroyed()) return;
                                btnSend.setEnabled(true);
                                btnSend.setText("Gửi mật khẩu tạm");
                                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                            }
                        }
                );
            });
        });

        dialog.show();
    }

    private String generateTempPassword() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "";
        int at = email.indexOf('@');
        if (at <= 2) return "***" + email.substring(at);
        return email.substring(0, 2) + "***" + email.substring(at);
    }

    private void goToMain() {
        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        finish();
    }
}
