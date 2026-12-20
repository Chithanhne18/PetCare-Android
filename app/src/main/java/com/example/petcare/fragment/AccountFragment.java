package com.example.petcare.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.activity.AiChatActivity;
import com.example.petcare.activity.LoginActivity;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.database.PetDAO;
import com.example.petcare.network.GeminiApiClient;
import com.example.petcare.network.WeatherApiClient;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.SessionManager;

/**
 * Tab 5: Tài khoản chủ nuôi (SharedPreferences + SQLite users), thống kê riêng theo tài khoản,
 * ghi chú nhanh riêng trên bộ nhớ trong (Internal Storage: openFileOutput / openFileInput).
 */
public class AccountFragment extends Fragment {

    private TextView tvAccountName, tvAccountUsername, tvStatPets, tvStatPending, tvStatDone;
    private TextView tvWeatherKeyStatus, tvGeminiKeyStatus;
    private EditText edtOwnerMemo;
    private Button btnSaveMemo, btnOpenAi, btnLogout, btnExit;

    private SessionManager sessionManager;
    private PetDAO petDAO;
    private CareScheduleDAO scheduleDAO;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);

        tvAccountName = view.findViewById(R.id.tvAccountName);
        tvAccountUsername = view.findViewById(R.id.tvAccountUsername);
        tvStatPets = view.findViewById(R.id.tvStatPets);
        tvStatPending = view.findViewById(R.id.tvStatPending);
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

        int userId = sessionManager.getUserId();
        tvAccountName.setText(sessionManager.getFullName());
        tvAccountUsername.setText("@" + sessionManager.getUsername() + " · Chủ nuôi thú cưng");
        edtOwnerMemo.setText(ImageUtils.readOwnerMemo(requireContext(), userId));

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

    @Override
    public void onResume() {
        super.onResume();
        refreshStats();
    }

    public void refreshStats() {
        if (!isAdded() || petDAO == null || scheduleDAO == null || sessionManager == null) return;
        int userId = sessionManager.getUserId();
        tvStatPets.setText(String.valueOf(petDAO.countPets(userId)));
        tvStatPending.setText(String.valueOf(scheduleDAO.countPendingSchedules(userId)));
        tvStatDone.setText(String.valueOf(scheduleDAO.countDoneSchedules(userId)));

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
