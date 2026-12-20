package com.example.petcare.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.database.UserDAO;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.SessionManager;

import java.util.Locale;

/**
 * Màn hình Đăng ký tài khoản chủ nuôi lưu trực tiếp vào bảng users (SQLite) kèm băm SHA-256.
 */
public class RegisterActivity extends AppCompatActivity {

    private EditText edtFullName, edtUsername, edtPassword, edtConfirm;
    private Button btnSubmit;
    private TextView tvGoToLogin;
    private UserDAO userDAO;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        InsetsHelper.applyRootInsetsWithIme(this, R.id.main, false);

        edtFullName = findViewById(R.id.edtRegFullName);
        edtUsername = findViewById(R.id.edtRegUsername);
        edtPassword = findViewById(R.id.edtRegPassword);
        edtConfirm = findViewById(R.id.edtRegConfirm);
        btnSubmit = findViewById(R.id.btnRegisterSubmit);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);

        userDAO = new UserDAO(this);
        sessionManager = new SessionManager(this);

        btnSubmit.setOnClickListener(v -> handleRegister());
        tvGoToLogin.setOnClickListener(v -> finish());
    }

    private void handleRegister() {
        String fullName = edtFullName.getText().toString().trim();
        String username = edtUsername.getText().toString().trim().toLowerCase(Locale.ROOT);
        String password = edtPassword.getText().toString();
        String confirm = edtConfirm.getText().toString();

        if (fullName.isEmpty()) {
            edtFullName.setError("Vui lòng nhập họ và tên");
            edtFullName.requestFocus();
            return;
        }
        if (username.length() < 3 || !username.matches("^[a-z0-9._-]+$")) {
            edtUsername.setError("Tên đăng nhập tối thiểu 3 ký tự (chữ thường, số, dấu chấm/gạch)");
            edtUsername.requestFocus();
            return;
        }
        if (password.length() < 6) {
            edtPassword.setError("Mật khẩu cần tối thiểu 6 ký tự");
            edtPassword.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            edtConfirm.setError("Mật khẩu nhập lại không khớp");
            edtConfirm.requestFocus();
            return;
        }

        long newUserId = userDAO.registerUser(username, password, fullName);
        if (newUserId == -2L) {
            edtUsername.setError("Tên đăng nhập này đã tồn tại");
            edtUsername.requestFocus();
            return;
        }
        if (newUserId <= 0) {
            Toast.makeText(this, "Không tạo được tài khoản, hãy thử lại", Toast.LENGTH_SHORT).show();
            return;
        }

        sessionManager.saveLoginSession((int) newUserId, username, fullName, true);
        Toast.makeText(this, "Đăng ký thành công! Chào mừng " + fullName, Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
