package com.example.petcare.network;

import android.content.Context;
import android.net.Uri;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.example.petcare.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Kết nối OpenWeatherMap API bằng Volley (HTTP GET) + JSONObject/JSONArray:
 * 1. Geocoding API tìm bất kỳ tỉnh/thành phố/quận/huyện tại Việt Nam và quốc tế.
 * 2. Current Weather API lấy thời tiết tức thời.
 * 3. Forecast API (24 giờ tới, mỗi 3 giờ) để tính khung giờ đi dạo tối ưu cho chó mèo.
 */
public class WeatherApiClient {

    public static class LocationItem {
        public final String displayName;
        public final String subtitle;
        public final double lat;
        public final double lon;

        public LocationItem(String displayName, String subtitle, double lat, double lon) {
            this.displayName = displayName;
            this.subtitle = subtitle;
            this.lat = lat;
            this.lon = lon;
        }
    }

    public static class ForecastSlot {
        public final long dtMillis;
        public final String timeLabel;
        public final String dayLabel;
        public final int hourOfDay;
        public final double tempC;
        public final double feelsLikeC;
        public final int humidity;
        public final double windMs;
        public final int popPercent;
        public final String description;
        public final String iconUrl;
        public final boolean isRaining;
        public final int score;
        public final String level; // TOT, CANH_BAO, KHONG_NEN
        public boolean isBestWindow;

        public ForecastSlot(long dtMillis, String timeLabel, String dayLabel, int hourOfDay,
                            double tempC, double feelsLikeC, int humidity, double windMs,
                            int popPercent, String description, String iconUrl, boolean isRaining,
                            int score, String level) {
            this.dtMillis = dtMillis;
            this.timeLabel = timeLabel;
            this.dayLabel = dayLabel;
            this.hourOfDay = hourOfDay;
            this.tempC = tempC;
            this.feelsLikeC = feelsLikeC;
            this.humidity = humidity;
            this.windMs = windMs;
            this.popPercent = popPercent;
            this.description = description;
            this.iconUrl = iconUrl;
            this.isRaining = isRaining;
            this.score = score;
            this.level = level;
        }
    }

    public static class WeatherReport {
        public String cityName;
        public double currentTempC;
        public double currentFeelsLikeC;
        public int currentHumidity;
        public double currentWindMs;
        public String currentDescription;
        public String currentIconUrl;

        public String walkLevel = "TOT";
        public String walkBadgeText = "Khung giờ đi dạo tối ưu";
        public String bestWindowTitle = "";
        public String backupWindowText = "";
        public String avoidWindowText = "";
        public String careChecklist = "";
        public final List<ForecastSlot> forecastSlots = new ArrayList<>();
    }

    public interface LocationCallback {
        void onFound(List<LocationItem> locations);
        void onError(String message, boolean missingApiKey);
    }

    public interface ReportCallback {
        void onSuccess(WeatherReport report);
        void onError(String message);
    }

    private final RequestQueue requestQueue;

    public WeatherApiClient(Context context) {
        this.requestQueue = Volley.newRequestQueue(context.getApplicationContext());
    }

    public boolean hasApiKey() {
        String key = BuildConfig.OPENWEATHER_API_KEY;
        return key != null && !key.trim().isEmpty() && !key.contains("DAN_KEY");
    }

    public void searchLocations(String rawQuery, LocationCallback callback) {
        if (!hasApiKey()) {
            callback.onError("Chưa gắn OPENWEATHER_API_KEY trong file local.properties", true);
            return;
        }
        String normalized = normalizeAlias(rawQuery.trim());
        boolean hasComma = normalized.contains(",");
        String vnQuery = hasComma ? normalized : normalized + ",VN";
        queryGeoEndpoint(vnQuery, normalized, !hasComma, callback);
    }

    private void queryGeoEndpoint(String query, String originalQuery, boolean allowGlobalFallback,
                                  LocationCallback callback) {
        String apiKey = BuildConfig.OPENWEATHER_API_KEY.trim();
        String url = "https://api.openweathermap.org/geo/1.0/direct?q="
                + Uri.encode(query) + "&limit=5&appid=" + apiKey;

        StringRequest request = new StringRequest(
                Request.Method.GET,
                url,
                response -> {
                    try {
                        List<LocationItem> items = parseLocations(new JSONArray(response));
                        if (items.isEmpty() && allowGlobalFallback) {
                            queryGeoEndpoint(originalQuery, originalQuery, false, callback);
                            return;
                        }
                        if (items.isEmpty()) {
                            callback.onError("Không tìm thấy khu vực \"" + originalQuery
                                    + "\". Hãy thử nhập tên tỉnh/thành phố hoặc quận khác (ví dụ: Đà Nẵng, Cần Thơ, Thủ Đức, Biên Hòa, Đà Lạt).", false);
                            return;
                        }
                        callback.onFound(items);
                    } catch (JSONException e) {
                        callback.onError("Không đọc được dữ liệu tìm kiếm địa điểm.", false);
                    }
                },
                error -> {
                    if (error.networkResponse != null && error.networkResponse.statusCode == 401) {
                        callback.onError("Khóa OPENWEATHER_API_KEY chưa hợp lệ hoặc chưa kích hoạt.", false);
                    } else {
                        callback.onError("Không kết nối được dịch vụ thời tiết. Hãy kiểm tra mạng Internet.", false);
                    }
                }
        );
        requestQueue.add(request);
    }

    private List<LocationItem> parseLocations(JSONArray arr) throws JSONException {
        List<LocationItem> list = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            double lat = obj.getDouble("lat");
            double lon = obj.getDouble("lon");

            String name = obj.optString("name", "");
            JSONObject localNames = obj.optJSONObject("local_names");
            if (localNames != null) {
                String viName = localNames.optString("vi", "").trim();
                if (!viName.isEmpty()) {
                    name = viName;
                }
            }
            String state = obj.optString("state", "").trim();
            String country = obj.optString("country", "").trim();
            StringBuilder sub = new StringBuilder();
            if (!state.isEmpty() && !state.equalsIgnoreCase(name)) {
                sub.append(state);
            }
            if (!country.isEmpty()) {
                if (sub.length() > 0) sub.append(", ");
                sub.append("VN".equalsIgnoreCase(country) ? "Việt Nam" : country);
            }
            String subtitle = sub.toString();

            if (isDuplicateLocation(list, name, subtitle, lat, lon)) continue;
            list.add(new LocationItem(name, subtitle, lat, lon));
        }
        return list;
    }

    private boolean isDuplicateLocation(List<LocationItem> existing, String name,
                                        String subtitle, double lat, double lon) {
        String normName = simplifyPlaceName(name);
        for (LocationItem item : existing) {
            boolean near = Math.abs(item.lat - lat) < 0.25 && Math.abs(item.lon - lon) < 0.25;
            boolean sameLabel = simplifyPlaceName(item.displayName).equals(normName)
                    && item.subtitle.equalsIgnoreCase(subtitle);
            if (near || sameLabel) {
                return true;
            }
        }
        return false;
    }

    private String simplifyPlaceName(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace("thành phố ", "")
                .replace("tỉnh ", "")
                .replace("tp. ", "")
                .replace("tp.", "")
                .replace(" city", "")
                .trim();
    }

    public void fetchWeatherReport(double lat, double lon, String displayName, ReportCallback callback) {
        if (!hasApiKey()) {
            callback.onError("Chưa gắn OPENWEATHER_API_KEY trong file local.properties");
            return;
        }
        String apiKey = BuildConfig.OPENWEATHER_API_KEY.trim();
        String currentUrl = "https://api.openweathermap.org/data/2.5/weather?lat=" + lat
                + "&lon=" + lon + "&appid=" + apiKey + "&units=metric&lang=vi";
        String forecastUrl = "https://api.openweathermap.org/data/2.5/forecast?lat=" + lat
                + "&lon=" + lon + "&appid=" + apiKey + "&units=metric&lang=vi&cnt=8";

        WeatherReport report = new WeatherReport();
        report.cityName = displayName;
        final boolean[] doneFlags = {false, false}; // [current, forecast]
        final boolean[] failed = {false};

        StringRequest currentReq = new StringRequest(
                Request.Method.GET,
                currentUrl,
                response -> {
                    try {
                        parseCurrent(response, report);
                        doneFlags[0] = true;
                        finishIfBothReady(doneFlags, failed, report, callback);
                    } catch (JSONException e) {
                        if (!failed[0]) {
                            failed[0] = true;
                            callback.onError("Không đọc được dữ liệu thời tiết hiện tại.");
                        }
                    }
                },
                error -> {
                    if (!failed[0]) {
                        failed[0] = true;
                        callback.onError("Không tải được thời tiết hiện tại. Kiểm tra mạng Internet.");
                    }
                }
        );

        StringRequest forecastReq = new StringRequest(
                Request.Method.GET,
                forecastUrl,
                response -> {
                    try {
                        parseForecast(response, report);
                        buildForecastRecommendation(report);
                        doneFlags[1] = true;
                        finishIfBothReady(doneFlags, failed, report, callback);
                    } catch (JSONException e) {
                        if (!failed[0]) {
                            failed[0] = true;
                            callback.onError("Không đọc được dữ liệu dự báo 24 giờ.");
                        }
                    }
                },
                error -> {
                    if (!failed[0]) {
                        failed[0] = true;
                        callback.onError("Không tải được dự báo khung giờ đi dạo.");
                    }
                }
        );

        requestQueue.add(currentReq);
        requestQueue.add(forecastReq);
    }

    private void finishIfBothReady(boolean[] flags, boolean[] failed,
                                   WeatherReport report, ReportCallback callback) {
        if (!failed[0] && flags[0] && flags[1]) {
            callback.onSuccess(report);
        }
    }

    private void parseCurrent(String jsonString, WeatherReport report) throws JSONException {
        JSONObject root = new JSONObject(jsonString);
        if (report.cityName == null || report.cityName.trim().isEmpty()) {
            report.cityName = root.optString("name", "Khu vực");
        }
        JSONObject main = root.getJSONObject("main");
        report.currentTempC = main.getDouble("temp");
        report.currentFeelsLikeC = main.optDouble("feels_like", report.currentTempC);
        report.currentHumidity = main.getInt("humidity");
        report.currentWindMs = root.has("wind") ? root.getJSONObject("wind").optDouble("speed", 0) : 0;

        JSONObject w0 = root.getJSONArray("weather").getJSONObject(0);
        report.currentDescription = capitalizeFirst(w0.optString("description", "Ổn định"));
        report.currentIconUrl = "https://openweathermap.org/img/wn/" + w0.optString("icon", "01d") + "@2x.png";
    }

    private void parseForecast(String jsonString, WeatherReport report) throws JSONException {
        JSONObject root = new JSONObject(jsonString);
        JSONArray list = root.getJSONArray("list");

        Calendar todayCal = Calendar.getInstance();
        int todayDay = todayCal.get(Calendar.DAY_OF_YEAR);
        int todayYear = todayCal.get(Calendar.YEAR);
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM", Locale.getDefault());

        report.forecastSlots.clear();
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            long dtMillis = item.getLong("dt") * 1000L;
            Calendar slotCal = Calendar.getInstance();
            slotCal.setTimeInMillis(dtMillis);

            int slotDay = slotCal.get(Calendar.DAY_OF_YEAR);
            int slotYear = slotCal.get(Calendar.YEAR);
            String dayLabel;
            if (slotYear == todayYear && slotDay == todayDay) {
                dayLabel = "Hôm nay";
            } else if (slotYear == todayYear && slotDay == todayDay + 1) {
                dayLabel = "Ngày mai";
            } else {
                dayLabel = dateFmt.format(new Date(dtMillis));
            }
            String timeLabel = timeFmt.format(new Date(dtMillis));
            int hour = slotCal.get(Calendar.HOUR_OF_DAY);

            JSONObject main = item.getJSONObject("main");
            double temp = main.getDouble("temp");
            double feelsLike = main.optDouble("feels_like", temp);
            int humidity = main.getInt("humidity");
            double wind = item.has("wind") ? item.getJSONObject("wind").optDouble("speed", 0) : 0;
            int popPercent = (int) Math.round(item.optDouble("pop", 0) * 100);

            JSONObject w0 = item.getJSONArray("weather").getJSONObject(0);
            String mainGroup = w0.optString("main", "");
            String desc = capitalizeFirst(w0.optString("description", "Ổn định"));
            String iconUrl = "https://openweathermap.org/img/wn/" + w0.optString("icon", "01d") + "@2x.png";

            boolean isRaining = isRainCondition(mainGroup, desc);
            int score = computeWalkScore(temp, feelsLike, humidity, wind, popPercent, isRaining);
            String level = score >= 75 ? "TOT" : (score >= 45 ? "CANH_BAO" : "KHONG_NEN");

            report.forecastSlots.add(new ForecastSlot(
                    dtMillis, timeLabel, dayLabel, hour,
                    temp, feelsLike, humidity, wind, popPercent,
                    desc, iconUrl, isRaining, score, level
            ));
        }
    }

    private boolean isRainCondition(String mainGroup, String desc) {
        String g = mainGroup.toLowerCase(Locale.ROOT);
        String d = desc.toLowerCase(Locale.ROOT);
        return g.contains("rain") || g.contains("drizzle") || g.contains("thunderstorm")
                || d.contains("mưa") || d.contains("giông");
    }

    private int computeWalkScore(double temp, double feelsLike, int humidity,
                                 double wind, int popPercent, boolean isRaining) {
        int score = 100;
        double effectiveTemp = Math.max(temp, feelsLike);

        if (isRaining && popPercent >= 60) {
            score -= 60;
        } else if (isRaining || popPercent >= 50) {
            score -= 40;
        } else if (popPercent >= 30) {
            score -= 20;
        } else if (popPercent >= 15) {
            score -= 8;
        }

        if (effectiveTemp >= 36) {
            score -= 55;
        } else if (effectiveTemp >= 33) {
            score -= 40;
        } else if (effectiveTemp >= 30) {
            score -= 20;
        } else if (temp < 11) {
            score -= 40;
        } else if (temp < 16) {
            score -= 20;
        }

        if (humidity >= 90) {
            score -= 18;
        } else if (humidity >= 80) {
            score -= 8;
        }

        if (wind >= 10) {
            score -= 25;
        } else if (wind >= 7) {
            score -= 10;
        }

        return Math.max(0, Math.min(100, score));
    }

    private void buildForecastRecommendation(WeatherReport report) {
        List<ForecastSlot> slots = report.forecastSlots;
        if (slots.isEmpty()) return;

        // Ưu tiên chọn khung giờ thực tế để dắt đi dạo (05:00 đến 22:59)
        ForecastSlot best = null;
        for (ForecastSlot s : slots) {
            boolean practicalHour = s.hourOfDay >= 5 && s.hourOfDay <= 22;
            if (!practicalHour) continue;
            if (best == null || compareSlots(s, best) > 0) {
                best = s;
            }
        }
        if (best == null) {
            for (ForecastSlot s : slots) {
                if (best == null || s.score > best.score) best = s;
            }
        }
        best.isBestWindow = true;

        // Tìm khung giờ dự phòng (khác khung tốt nhất)
        ForecastSlot backup = null;
        for (ForecastSlot s : slots) {
            if (s == best) continue;
            boolean practicalHour = s.hourOfDay >= 5 && s.hourOfDay <= 22;
            if (!practicalHour) continue;
            if (backup == null || compareSlots(s, backup) > 0) {
                backup = s;
            }
        }

        // Tìm khung giờ xấu nhất nên tránh
        ForecastSlot worst = null;
        for (ForecastSlot s : slots) {
            if (worst == null || s.score < worst.score) {
                worst = s;
            }
        }

        String bestEnd = addMinutesLabel(best.dtMillis, 90);
        report.walkLevel = best.level;
        if ("TOT".equals(best.level)) {
            report.walkBadgeText = "Có khung giờ lý tưởng để đi dạo";
        } else if ("CANH_BAO".equals(best.level)) {
            report.walkBadgeText = "Có thể đi dạo ngắn nhưng cần lưu ý";
        } else {
            report.walkBadgeText = "24h tới thời tiết xấu, ưu tiên chơi trong nhà";
        }

        report.bestWindowTitle = best.timeLabel + " - " + bestEnd + " (" + best.dayLabel + ")\n"
                + String.format(Locale.getDefault(),
                "Dự báo %.0f °C (cảm giác %.0f °C) · %s · Mưa %d%% · Độ ẩm %d%%",
                best.tempC, best.feelsLikeC, best.description, best.popPercent, best.humidity);

        if (backup != null) {
            String backupEnd = addMinutesLabel(backup.dtMillis, 90);
            report.backupWindowText = backup.timeLabel + " - " + backupEnd + " (" + backup.dayLabel + "): "
                    + String.format(Locale.getDefault(), "%.0f °C, %s, mưa %d%%",
                    backup.tempC, backup.description.toLowerCase(Locale.ROOT), backup.popPercent);
        } else {
            report.backupWindowText = "Chưa có khung giờ dự phòng phù hợp trong 24 giờ tới.";
        }

        if (worst != null && worst != best) {
            String reason;
            if (worst.isRaining || worst.popPercent >= 50) {
                reason = "mưa " + worst.popPercent + "%";
            } else if (Math.max(worst.tempC, worst.feelsLikeC) >= 32) {
                reason = String.format(Locale.getDefault(), "nóng gắt cảm giác %.0f °C", worst.feelsLikeC);
            } else if (worst.tempC < 15) {
                reason = String.format(Locale.getDefault(), "lạnh %.0f °C", worst.tempC);
            } else {
                reason = "độ ẩm cao " + worst.humidity + "%";
            }
            report.avoidWindowText = worst.timeLabel + " (" + worst.dayLabel + ") · " + reason
                    + " (" + worst.description.toLowerCase(Locale.ROOT) + ")";
        } else {
            report.avoidWindowText = "Không có khung giờ quá xấu trong 24 giờ tới.";
        }

        // Lời khuyên chăm sóc cụ thể theo đúng thông số dự báo của khung tốt nhất
        StringBuilder tips = new StringBuilder();
        if ("TOT".equals(best.level)) {
            tips.append("• Thời lượng gợi ý: 20 đến 30 phút ở công viên hoặc lối đi râm mát.\n");
        } else if ("CANH_BAO".equals(best.level)) {
            tips.append("• Thời lượng gợi ý: 10 đến 15 phút gần nhà, quan sát nhịp thở của thú cưng.\n");
        } else {
            tips.append("• Ưu tiên cho chó mèo vận động nhẹ trong nhà; chỉ ra ngoài nhanh để đi vệ sinh.\n");
        }

        if (Math.max(best.tempC, best.feelsLikeC) >= 30) {
            tips.append("• Chạm mu bàn tay xuống mặt đường 5 giây để kiểm tra độ nóng tránh bỏng đệm chân; luôn mang nước mát.\n");
            tips.append("• Giống lông dày (Husky, Golden, Mèo Ba Tư) nên đi chậm và nghỉ trong bóng râm mỗi 10 phút.\n");
        } else if (best.tempC < 17) {
            tips.append("• Trời lạnh: mặc áo mỏng giữ ấm cho chó mèo nhỏ, giống lông ngắn hoặc thú cưng lớn tuổi.\n");
        } else {
            tips.append("• Nhiệt độ dễ chịu: phù hợp đi dạo thông thường, mang dây dắt an toàn và túi vệ sinh.\n");
        }

        if (best.isRaining || best.popPercent >= 35 || best.humidity >= 85) {
            tips.append("• Độ ẩm hoặc khả năng mưa cao: tránh bãi cỏ ẩm, lau khô kỹ lông, tai và kẽ chân ngay khi về để ngừa nấm da.");
        } else {
            tips.append("• Nhớ cho uống nước sạch sau khi về và kiểm tra kẽ chân nếu đi qua khu vực nhiều bụi.");
        }

        report.careChecklist = tips.toString().trim();
    }

    private int compareSlots(ForecastSlot a, ForecastSlot b) {
        if (a.score != b.score) {
            return Integer.compare(a.score, b.score);
        }
        // Hòa điểm thì ưu tiên khung giờ đẹp 6-8h hoặc 17-19h
        boolean aGolden = (a.hourOfDay >= 6 && a.hourOfDay <= 8) || (a.hourOfDay >= 17 && a.hourOfDay <= 19);
        boolean bGolden = (b.hourOfDay >= 6 && b.hourOfDay <= 8) || (b.hourOfDay >= 17 && b.hourOfDay <= 19);
        if (aGolden != bGolden) {
            return aGolden ? 1 : -1;
        }
        return Long.compare(b.dtMillis, a.dtMillis); // ưu tiên khung sớm hơn
    }

    private String addMinutesLabel(long dtMillis, int minutes) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(new Date(dtMillis + minutes * 60_000L));
    }

    private String normalizeAlias(String input) {
        String lower = input.toLowerCase(Locale.ROOT)
                .replace("tp.", "")
                .replace("tp ", "")
                .trim();
        if (lower.equals("hcm") || lower.equals("tphcm") || lower.equals("sai gon") || lower.equals("sài gòn")) {
            return "Ho Chi Minh City";
        }
        if (lower.equals("hn")) {
            return "Hanoi";
        }
        if (lower.equals("đà nẵng") || lower.equals("da nang")) {
            return "Da Nang";
        }
        return input;
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.getDefault()) + text.substring(1);
    }
}
