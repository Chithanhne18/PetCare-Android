package com.example.petcare.fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.network.WeatherApiClient;
import com.example.petcare.util.SessionManager;
import com.squareup.picasso.Picasso;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tab 4: Tìm kiếm thông minh gợi ý tự động như Google Maps (đường/phường/quận/tỉnh),
 * đánh giá trực tiếp THỜI ĐIỂM HIỆN TẠI và dự báo khung giờ đi dạo 24 giờ tới.
 */
public class WalkWeatherFragment extends Fragment {

    private static final String[][] QUICK_CITIES = {
            {"TP.HCM", "Thành phố Hồ Chí Minh"},
            {"Hà Nội", "Hà Nội"},
            {"Đà Nẵng", "Đà Nẵng"},
            {"Cần Thơ", "Cần Thơ"},
            {"Đà Lạt", "Đà Lạt"},
            {"Nha Trang", "Nha Trang"},
            {"Huế", "Huế"},
            {"Hải Phòng", "Hải Phòng"},
            {"Biên Hòa", "Biên Hòa"},
            {"Vũng Tàu", "Vũng Tàu"}
    };

    private AutoCompleteTextView edtCityName;
    private Button btnFetchWeather, btnFindVetMap;
    private ProgressBar progressWeather;
    private LinearLayout llCityChips, llForecastList;
    private TextView tvWeatherCity, tvWeatherTemp, tvWeatherDesc;
    private TextView tvWeatherFeels, tvWeatherHumidity, tvWeatherWind;
    private TextView tvNowBadge, tvNowReason;
    private TextView tvWalkBadge, tvBestWindow, tvBackupWindow, tvAvoidWindow, tvWalkAdvice;
    private ImageView imgWeatherIcon;

    private WeatherApiClient weatherApiClient;
    private SessionManager sessionManager;
    private String currentLocationLabel = "Thành phố Hồ Chí Minh";

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSuggestRunnable;
    private List<WeatherApiClient.LocationItem> lastSuggestions = new ArrayList<>();
    private ArrayAdapter<String> suggestAdapter;
    private boolean suppressSuggest = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_walk_weather, container, false);

        edtCityName = view.findViewById(R.id.edtCityName);
        btnFetchWeather = view.findViewById(R.id.btnFetchWeather);
        btnFindVetMap = view.findViewById(R.id.btnFindVetMap);
        progressWeather = view.findViewById(R.id.progressWeather);
        llCityChips = view.findViewById(R.id.llCityChips);
        llForecastList = view.findViewById(R.id.llForecastList);
        tvWeatherCity = view.findViewById(R.id.tvWeatherCity);
        tvWeatherTemp = view.findViewById(R.id.tvWeatherTemp);
        tvWeatherDesc = view.findViewById(R.id.tvWeatherDesc);
        tvWeatherFeels = view.findViewById(R.id.tvWeatherFeels);
        tvWeatherHumidity = view.findViewById(R.id.tvWeatherHumidity);
        tvWeatherWind = view.findViewById(R.id.tvWeatherWind);
        tvNowBadge = view.findViewById(R.id.tvNowBadge);
        tvNowReason = view.findViewById(R.id.tvNowReason);
        tvWalkBadge = view.findViewById(R.id.tvWalkBadge);
        tvBestWindow = view.findViewById(R.id.tvBestWindow);
        tvBackupWindow = view.findViewById(R.id.tvBackupWindow);
        tvAvoidWindow = view.findViewById(R.id.tvAvoidWindow);
        tvWalkAdvice = view.findViewById(R.id.tvWalkAdvice);
        imgWeatherIcon = view.findViewById(R.id.imgWeatherIcon);

        weatherApiClient = new WeatherApiClient(requireContext());
        sessionManager = new SessionManager(requireContext());

        setupAutocomplete();
        setupQuickCityChips();

        currentLocationLabel = sessionManager.getDefaultCity();
        setSearchTextSilently(currentLocationLabel);
        tvWeatherCity.setText(currentLocationLabel);

        btnFetchWeather.setOnClickListener(v -> triggerSearch());
        edtCityName.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch();
                return true;
            }
            return false;
        });

        btnFindVetMap.setOnClickListener(v -> {
            String query = "phòng khám thú y gần " + currentLocationLabel;
            Uri geoUri = Uri.parse("geo:0,0?q=" + Uri.encode(query));
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
            try {
                startActivity(mapIntent);
            } catch (Exception e) {
                Uri webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query));
                startActivity(new Intent(Intent.ACTION_VIEW, webUri));
            }
        });

        if (weatherApiClient.hasApiKey()) {
            if (sessionManager.hasSavedCoordinates()) {
                loadReport(sessionManager.getDefaultLat(), sessionManager.getDefaultLon(), currentLocationLabel);
            } else {
                searchLocation(currentLocationLabel, true);
            }
        }

        return view;
    }

    private void setupAutocomplete() {
        suggestAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        edtCityName.setAdapter(suggestAdapter);

        edtCityName.setOnItemClickListener((parent, itemView, position, id) -> {
            if (position >= 0 && position < lastSuggestions.size()) {
                WeatherApiClient.LocationItem chosen = lastSuggestions.get(position);
                setSearchTextSilently(chosen.displayName);
                edtCityName.dismissDropDown();
                hideKeyboard();
                loadReport(chosen.lat, chosen.lon, chosen.displayName);
            }
        });

        edtCityName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressSuggest) return;
                if (pendingSuggestRunnable != null) {
                    searchHandler.removeCallbacks(pendingSuggestRunnable);
                }
                String query = s.toString().trim();
                if (query.length() < 2) {
                    lastSuggestions.clear();
                    suggestAdapter.clear();
                    return;
                }
                pendingSuggestRunnable = () -> weatherApiClient.suggestLocations(query,
                        new WeatherApiClient.LocationCallback() {
                            @Override
                            public void onFound(List<WeatherApiClient.LocationItem> locations) {
                                if (!isAdded() || suppressSuggest) return;
                                lastSuggestions = locations;
                                List<String> labels = new ArrayList<>();
                                for (WeatherApiClient.LocationItem loc : locations) {
                                    labels.add(loc.fullLabel());
                                }
                                suggestAdapter = new ArrayAdapter<>(requireContext(),
                                        android.R.layout.simple_dropdown_item_1line, labels);
                                edtCityName.setAdapter(suggestAdapter);
                                if (!labels.isEmpty() && edtCityName.hasFocus()) {
                                    edtCityName.showDropDown();
                                }
                            }

                            @Override
                            public void onError(String message, boolean missingApiKey) {
                                // Bỏ qua lỗi gợi ý tạm khi đang gõ
                            }
                        });
                searchHandler.postDelayed(pendingSuggestRunnable, 550);
            }
        });
    }

    private void setSearchTextSilently(String text) {
        suppressSuggest = true;
        edtCityName.setText(text);
        edtCityName.setSelection(text.length());
        suppressSuggest = false;
    }

    private void setupQuickCityChips() {
        llCityChips.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < QUICK_CITIES.length; i++) {
            String label = QUICK_CITIES[i][0];
            String query = QUICK_CITIES[i][1];
            TextView chip = new TextView(requireContext());
            chip.setText(label);
            chip.setTextSize(12.5f);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_dark));
            chip.setBackgroundResource(R.drawable.badge_teal);
            int padH = (int) (11 * density);
            int padV = (int) (6 * density);
            chip.setPadding(padH, padV, padH, padV);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart((int) (8 * density));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                hideKeyboard();
                edtCityName.dismissDropDown();
                setSearchTextSilently(label);
                searchLocation(query, true);
            });
            llCityChips.addView(chip);
        }
    }

    private void triggerSearch() {
        String query = edtCityName.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập tên đường, phường, quận hoặc tỉnh", Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        edtCityName.dismissDropDown();
        searchLocation(query, false);
    }

    private void searchLocation(String query, boolean autoPickFirst) {
        setLoading(true);
        weatherApiClient.searchLocations(query, new WeatherApiClient.LocationCallback() {
            @Override
            public void onFound(List<WeatherApiClient.LocationItem> locations) {
                if (!isAdded()) return;
                if (locations.size() == 1 || autoPickFirst) {
                    WeatherApiClient.LocationItem loc = locations.get(0);
                    setSearchTextSilently(loc.displayName);
                    loadReport(loc.lat, loc.lon, loc.displayName);
                } else {
                    setLoading(false);
                    showLocationPicker(locations);
                }
            }

            @Override
            public void onError(String message, boolean missingApiKey) {
                if (!isAdded()) return;
                setLoading(false);
                tvBestWindow.setText("Không tìm thấy dữ liệu");
                tvWalkAdvice.setText(message);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showLocationPicker(List<WeatherApiClient.LocationItem> locations) {
        String[] labels = new String[locations.size()];
        for (int i = 0; i < locations.size(); i++) {
            WeatherApiClient.LocationItem loc = locations.get(i);
            labels[i] = loc.fullLabel() + String.format(Locale.US, " · %.2f, %.2f", loc.lat, loc.lon);
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Chọn khu vực chính xác")
                .setItems(labels, (dialog, which) -> {
                    WeatherApiClient.LocationItem chosen = locations.get(which);
                    setSearchTextSilently(chosen.displayName);
                    loadReport(chosen.lat, chosen.lon, chosen.displayName);
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void loadReport(double lat, double lon, String displayName) {
        setLoading(true);
        weatherApiClient.fetchWeatherReport(lat, lon, displayName, new WeatherApiClient.ReportCallback() {
            @Override
            public void onSuccess(WeatherApiClient.WeatherReport report) {
                if (!isAdded()) return;
                setLoading(false);
                currentLocationLabel = report.cityName;
                sessionManager.saveDefaultLocation(report.cityName, lat, lon);

                tvWeatherCity.setText(report.cityName);
                tvWeatherTemp.setText(String.format(Locale.getDefault(), "%.0f °C", report.currentTempC));
                tvWeatherDesc.setText(report.currentDescription);
                tvWeatherFeels.setText(String.format(Locale.getDefault(), "Cảm giác: %.0f °C", report.currentFeelsLikeC));
                tvWeatherHumidity.setText("Ẩm: " + report.currentHumidity + " %");
                tvWeatherWind.setText(String.format(Locale.getDefault(), "Gió: %.1f m/s", report.currentWindMs));

                Picasso.get()
                        .load(report.currentIconUrl)
                        .placeholder(R.drawable.weather_placeholder)
                        .error(R.drawable.weather_placeholder)
                        .into(imgWeatherIcon);

                // Cập nhật đánh giá THỜI ĐIỂM HIỆN TẠI
                applyStatusBadge(tvNowBadge, report.nowLevel, report.nowBadgeText);
                tvNowReason.setText(report.nowReasonText);

                // Cập nhật khung giờ dự báo 24H
                applyStatusBadge(tvWalkBadge, report.walkLevel, report.walkBadgeText);
                tvBestWindow.setText(report.bestWindowTitle);
                tvBackupWindow.setText("Lựa chọn phụ: " + report.backupWindowText);
                tvAvoidWindow.setText("Khung giờ nên tránh: " + report.avoidWindowText);
                tvWalkAdvice.setText(report.careChecklist);

                renderForecastList(report.forecastSlots);
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                setLoading(false);
                tvWalkAdvice.setText(message);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyStatusBadge(TextView badge, String level, String text) {
        badge.setText(text);
        if ("TOT".equals(level)) {
            badge.setBackgroundResource(R.drawable.badge_green);
            badge.setTextColor(ContextCompat.getColor(requireContext(), R.color.success));
        } else if ("KHONG_NEN".equals(level)) {
            badge.setBackgroundResource(R.drawable.badge_red);
            badge.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger));
        } else {
            badge.setBackgroundResource(R.drawable.badge_amber);
            badge.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent));
        }
    }

    private void renderForecastList(List<WeatherApiClient.ForecastSlot> slots) {
        llForecastList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (WeatherApiClient.ForecastSlot slot : slots) {
            View row = inflater.inflate(R.layout.item_forecast_slot, llForecastList, false);
            LinearLayout container = row.findViewById(R.id.slotContainer);
            TextView tvTime = row.findViewById(R.id.tvSlotTime);
            TextView tvDay = row.findViewById(R.id.tvSlotDay);
            ImageView imgIcon = row.findViewById(R.id.imgSlotIcon);
            TextView tvDesc = row.findViewById(R.id.tvSlotDesc);
            TextView tvMeta = row.findViewById(R.id.tvSlotMeta);
            TextView tvTemp = row.findViewById(R.id.tvSlotTemp);
            TextView tvStatus = row.findViewById(R.id.tvSlotStatus);

            tvTime.setText(slot.timeLabel);
            tvDay.setText(slot.isBestWindow ? slot.dayLabel + " · Đẹp nhất" : slot.dayLabel);
            tvDesc.setText(slot.description);
            tvMeta.setText(String.format(Locale.getDefault(),
                    "Mưa %d%% · Ẩm %d%% · Gió %.1f m/s", slot.popPercent, slot.humidity, slot.windMs));
            tvTemp.setText(String.format(Locale.getDefault(), "%.0f °C", slot.tempC));

            if (slot.isBestWindow) {
                container.setBackgroundResource(R.drawable.card_highlight_teal);
            }

            if ("TOT".equals(slot.level)) {
                applyStatusBadge(tvStatus, "TOT", "Rất tốt");
            } else if ("KHONG_NEN".equals(slot.level)) {
                applyStatusBadge(tvStatus, "KHONG_NEN", "Tránh đi");
            } else {
                applyStatusBadge(tvStatus, "CANH_BAO", "Lưu ý");
            }

            Picasso.get()
                    .load(slot.iconUrl)
                    .placeholder(R.drawable.weather_placeholder)
                    .error(R.drawable.weather_placeholder)
                    .into(imgIcon);

            llForecastList.addView(row);
        }
    }

    private void hideKeyboard() {
        if (!isAdded() || getActivity() == null) return;
        InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        View focus = getActivity().getCurrentFocus();
        if (imm != null && focus != null) {
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private void setLoading(boolean loading) {
        progressWeather.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnFetchWeather.setEnabled(!loading);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSuggestRunnable != null) {
            searchHandler.removeCallbacks(pendingSuggestRunnable);
        }
        if (weatherApiClient != null) {
            weatherApiClient.cancelPendingSuggestions();
        }
    }
}
