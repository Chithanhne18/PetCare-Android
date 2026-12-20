package com.example.petcare.fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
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

import java.util.List;
import java.util.Locale;

/**
 * Tab 4: Tìm kiếm mọi tỉnh/thành/quận qua Geocoding API, xem thời tiết hiện tại
 * và dự báo 24 giờ tới để đề xuất khung giờ đi dạo cụ thể cho chó mèo.
 */
public class WalkWeatherFragment extends Fragment {

    private static final String[][] QUICK_CITIES = {
            {"TP.HCM", "Ho Chi Minh City"},
            {"Hà Nội", "Hanoi"},
            {"Đà Nẵng", "Da Nang"},
            {"Cần Thơ", "Can Tho"},
            {"Đà Lạt", "Da Lat"},
            {"Nha Trang", "Nha Trang"},
            {"Huế", "Hue"},
            {"Hải Phòng", "Hai Phong"},
            {"Biên Hòa", "Bien Hoa"},
            {"Vũng Tàu", "Vung Tau"}
    };

    private EditText edtCityName;
    private Button btnFetchWeather, btnFindVetMap;
    private ProgressBar progressWeather;
    private LinearLayout llCityChips, llForecastList;
    private TextView tvWeatherCity, tvWeatherTemp, tvWeatherDesc;
    private TextView tvWeatherFeels, tvWeatherHumidity, tvWeatherWind;
    private TextView tvWalkBadge, tvBestWindow, tvBackupWindow, tvAvoidWindow, tvWalkAdvice;
    private ImageView imgWeatherIcon;

    private WeatherApiClient weatherApiClient;
    private SessionManager sessionManager;
    private String currentLocationLabel = "Thành phố Hồ Chí Minh";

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
        tvWalkBadge = view.findViewById(R.id.tvWalkBadge);
        tvBestWindow = view.findViewById(R.id.tvBestWindow);
        tvBackupWindow = view.findViewById(R.id.tvBackupWindow);
        tvAvoidWindow = view.findViewById(R.id.tvAvoidWindow);
        tvWalkAdvice = view.findViewById(R.id.tvWalkAdvice);
        imgWeatherIcon = view.findViewById(R.id.imgWeatherIcon);

        weatherApiClient = new WeatherApiClient(requireContext());
        sessionManager = new SessionManager(requireContext());

        setupQuickCityChips();

        currentLocationLabel = sessionManager.getDefaultCity();
        edtCityName.setText(currentLocationLabel);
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
                searchLocation(currentLocationLabel);
            }
        }

        return view;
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
                edtCityName.setText(label);
                searchLocation(query, true);
            });
            llCityChips.addView(chip);
        }
    }

    private void triggerSearch() {
        String query = edtCityName.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập tên tỉnh, thành phố hoặc quận", Toast.LENGTH_SHORT).show();
            return;
        }
        searchLocation(query, false);
    }

    private void searchLocation(String query) {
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
                    edtCityName.setText(loc.displayName);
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
            String base = loc.subtitle.isEmpty() ? loc.displayName : loc.displayName + " (" + loc.subtitle + ")";
            labels[i] = base + String.format(Locale.US, " · %.2f, %.2f", loc.lat, loc.lon);
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Chọn khu vực chính xác")
                .setItems(labels, (dialog, which) -> {
                    WeatherApiClient.LocationItem chosen = locations.get(which);
                    edtCityName.setText(chosen.displayName);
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

                tvWalkBadge.setText(report.walkBadgeText);
                if ("TOT".equals(report.walkLevel)) {
                    tvWalkBadge.setBackgroundResource(R.drawable.badge_green);
                    tvWalkBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.success));
                } else if ("KHONG_NEN".equals(report.walkLevel)) {
                    tvWalkBadge.setBackgroundResource(R.drawable.badge_red);
                    tvWalkBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger));
                } else {
                    tvWalkBadge.setBackgroundResource(R.drawable.badge_amber);
                    tvWalkBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent));
                }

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
                tvStatus.setText("Rất tốt");
                tvStatus.setBackgroundResource(R.drawable.badge_green);
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.success));
            } else if ("KHONG_NEN".equals(slot.level)) {
                tvStatus.setText("Tránh đi");
                tvStatus.setBackgroundResource(R.drawable.badge_red);
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger));
            } else {
                tvStatus.setText("Lưu ý");
                tvStatus.setBackgroundResource(R.drawable.badge_amber);
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent));
            }

            Picasso.get()
                    .load(slot.iconUrl)
                    .placeholder(R.drawable.weather_placeholder)
                    .error(R.drawable.weather_placeholder)
                    .into(imgIcon);

            llForecastList.addView(row);
        }
    }

    private void setLoading(boolean loading) {
        progressWeather.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnFetchWeather.setEnabled(!loading);
    }
}
