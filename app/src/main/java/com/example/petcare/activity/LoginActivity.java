package com.example.petcare.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.database.UserDAO;
import com.example.petcare.model.User;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.SessionManager;

/**
 * Màn hình Đăng nhập xác thực trực tiếp qua SQLite (bảng users, mật khẩu băm SHA-256)
 * kết hợp ghi nhớ phiên bằng SharedPreferences.
 */
public class LoginActivity extends AppCompatActivity {

    private EditText usernameInput, passwordInput;
    private CheckBox rememberMe;
    private Button loginBtn;
    private TextView tvGoToRegister;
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
                        rememberMe.isChecked()
                );
                Toast.makeText(this, "Xin chào " + authenticated.getFullName() + "!", Toast.LENGTH_SHORT).show();
                goToMain();
            } else {
                Toast.makeText(this, "Sai tài khoản hoặc mật khẩu. Dùng demo / 123456 hoặc đăng ký mới", Toast.LENGTH_LONG).show();
            }
        });

        tvGoToRegister.setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));
    }

    private void goToMain() {
        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        finish();
    }
}
