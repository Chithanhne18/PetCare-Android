package com.example.petcare.network;

import android.content.Context;
import android.net.Uri;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.example.petcare.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Kết nối dịch vụ thời tiết và tìm kiếm địa điểm thông minh:
 * 1. OpenStreetMap Nominatim (tìm phường/xã, quận/huyện, tuyến đường, tỉnh/thành kiểu Google Maps)
 *    kèm dự phòng OpenWeatherMap Geocoding API.
 * 2. Current Weather API đánh giá rõ THỜI ĐIỂM HIỆN TẠI có thích hợp dắt đi dạo hay không.
 * 3. Forecast API (24 giờ tới, mỗi 3 giờ) đề xuất khung giờ đi dạo tối ưu.
 */
public class WeatherApiClient {

    private static final String SUGGEST_TAG = "GEO_SUGGEST_REQUEST";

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

        public String fullLabel() {
            return subtitle.isEmpty() ? displayName : displayName + ", " + subtitle;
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
        public int timezoneOffsetSeconds; // Múi giờ địa phương từ OpenWeatherMap (giây lệch UTC)
        public double currentTempC;
        public double currentFeelsLikeC;
        public int currentHumidity;
        public double currentWindMs;
        public String currentDescription;
        public String currentMainGroup = "";
        public String currentIconUrl;

        // Đánh giá THỜI ĐIỂM HIỆN TẠI
        public String nowLevel = "TOT";
        public String nowBadgeText = "Hiện tại: Phù hợp đi dạo";
        public String nowReasonText = "";

        // Đánh giá KHUNG GIỜ DỰ BÁO 24H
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

    public void cancelPendingSuggestions() {
        requestQueue.cancelAll(SUGGEST_TAG);
    }

    /**
     * Gợi ý tự động khi người dùng đang gõ (giống Google Maps): dùng Nominatim OSM trước.
     */
    public void suggestLocations(String rawQuery, LocationCallback callback) {
        String q = normalizeAlias(rawQuery.trim());
        if (q.length() < 2) {
            callback.onFound(new ArrayList<>());
            return;
        }
        cancelPendingSuggestions();

        String url = "https://nominatim.openstreetmap.org/search?q="
                + Uri.encode(q)
                + "&format=json&addressdetails=1&countrycodes=vn&limit=6&accept-language=vi";

        StringRequest req = new StringRequest(
                Request.Method.GET,
                url,
                response -> {
                    try {
                        String utf8 = new String(response.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
                        List<LocationItem> items = parseNominatim(new JSONArray(utf8));
                        if (!items.isEmpty()) {
                            callback.onFound(items);
                        } else if (hasApiKey()) {
                            queryOwmGeo(q + ",VN", q, false, true, callback);
                        } else {
                            callback.onFound(new ArrayList<>());
                        }
                    } catch (Exception e) {
                        if (hasApiKey()) {
                            queryOwmGeo(q + ",VN", q, false, true, callback);
                        } else {
                            callback.onFound(new ArrayList<>());
                        }
                    }
                },
                error -> {
                    if (hasApiKey()) {
                        queryOwmGeo(q + ",VN", q, false, true, callback);
                    } else {
                        callback.onFound(new ArrayList<>());
                    }
                }
        ) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> h = new HashMap<>();
                h.put("User-Agent", "PetCareAndroid/1.2 (PTIT Student Project)");
                return h;
            }
        };
        req.setTag(SUGGEST_TAG);
        req.setRetryPolicy(new DefaultRetryPolicy(6000, 0, 1.0f));
        requestQueue.add(req);
    }

    /**
     * Tìm kiếm khi bấm nút Tìm / Enter: ưu tiên Nominatim Việt Nam, dự phòng OpenWeatherMap.
     */
    public void searchLocations(String rawQuery, LocationCallback callback) {
        if (!hasApiKey()) {
            callback.onError("Chưa gắn OPENWEATHER_API_KEY trong file local.properties", true);
            return;
        }
        String normalized = normalizeAlias(rawQuery.trim());
        String url = "https://nominatim.openstreetmap.org/search?q="
                + Uri.encode(normalized)
                + "&format=json&addressdetails=1&limit=6&accept-language=vi";

        StringRequest req = new StringRequest(
                Request.Method.GET,
                url,
                response -> {
                    try {
                        String utf8 = new String(response.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
                        List<LocationItem> items = parseNominatim(new JSONArray(utf8));
                        if (!items.isEmpty()) {
                            callback.onFound(items);
                        } else {
                            boolean hasComma = normalized.contains(",");
                            queryOwmGeo(hasComma ? normalized : normalized + ",VN", normalized, !hasComma, false, callback);
                        }
                    } catch (Exception e) {
                        boolean hasComma = normalized.contains(",");
                        queryOwmGeo(hasComma ? normalized : normalized + ",VN", normalized, !hasComma, false, callback);
                    }
                },
                error -> {
                    boolean hasComma = normalized.contains(",");
                    queryOwmGeo(hasComma ? normalized : normalized + ",VN", normalized, !hasComma, false, callback);
                }
        ) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> h = new HashMap<>();
                h.put("User-Agent", "PetCareAndroid/1.2 (PTIT Student Project)");
                return h;
            }
        };
        req.setRetryPolicy(new DefaultRetryPolicy(8000, 0, 1.0f));
        requestQueue.add(req);
    }

    private List<LocationItem> parseNominatim(JSONArray arr) throws JSONException {
        List<LocationItem> list = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            double lat = obj.optDouble("lat", Double.NaN);
            double lon = obj.optDouble("lon", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lon)) continue;

            String rawName = obj.optString("name", "").trim();
            JSONObject addr = obj.optJSONObject("address");
            String displayName = rawName;
            String subtitle = "";

            if (addr != null) {
                String primary = firstNonEmpty(
                        rawName,
                        addr.optString("suburb"),
                        addr.optString("quarter"),
                        addr.optString("city_district"),
                        addr.optString("town"),
                        addr.optString("county"),
                        addr.optString("city"),
                        addr.optString("state")
                );
                if (!primary.isEmpty()) displayName = primary;

                String district = firstNonEmpty(
                        addr.optString("city_district"),
                        addr.optString("county"),
                        addr.optString("town")
                );
                String city = firstNonEmpty(addr.optString("city"), addr.optString("state"));
                String country = addr.optString("country", "").trim();

                List<String> parts = new ArrayList<>();
                if (!district.isEmpty() && !sameSimplified(district, displayName)) parts.add(district);
                if (!city.isEmpty() && !sameSimplified(city, displayName) && !sameSimplified(city, district)) parts.add(city);
                if (!country.isEmpty() && !country.equalsIgnoreCase("Việt Nam")) parts.add(country);
                else if (parts.isEmpty() && !country.isEmpty()) parts.add(country);
                subtitle = joinStrings(parts, ", ");
            } else {
                String full = obj.optString("display_name", "");
                String[] sp = full.split(",");
                if (sp.length > 0 && displayName.isEmpty()) displayName = sp[0].trim();
                if (sp.length > 1) subtitle = sp[1].trim();
            }

            if (displayName.isEmpty()) continue;
            if (isDuplicateLocation(list, displayName, subtitle, lat, lon, 0.08)) continue;
            list.add(new LocationItem(displayName, subtitle, lat, lon));
        }
        return list;
    }

    private void queryOwmGeo(String query, String originalQuery, boolean allowGlobalFallback,
                             boolean isSuggestion, LocationCallback callback) {
        String apiKey = BuildConfig.OPENWEATHER_API_KEY.trim();
        String url = "https://api.openweathermap.org/geo/1.0/direct?q="
                + Uri.encode(query) + "&limit=5&appid=" + apiKey;

        StringRequest request = new StringRequest(
                Request.Method.GET,
                url,
                response -> {
                    try {
                        List<LocationItem> items = parseOwmLocations(new JSONArray(response));
                        if (items.isEmpty() && allowGlobalFallback) {
                            queryOwmGeo(originalQuery, originalQuery, false, isSuggestion, callback);
                            return;
                        }
                        if (items.isEmpty() && !isSuggestion) {
                            callback.onError("Không tìm thấy khu vực \"" + originalQuery
                                    + "\". Thử gõ tên phường, quận, tỉnh hoặc chọn nhanh bên trên.", false);
                            return;
                        }
                        callback.onFound(items);
                    } catch (JSONException e) {
                        if (isSuggestion) callback.onFound(new ArrayList<>());
                        else callback.onError("Không đọc được dữ liệu tìm kiếm địa điểm.", false);
                    }
                },
                error -> {
                    if (isSuggestion) {
                        callback.onFound(new ArrayList<>());
                        return;
                    }
                    if (error.networkResponse != null && error.networkResponse.statusCode == 401) {
                        callback.onError("Khóa OPENWEATHER_API_KEY chưa hợp lệ hoặc chưa kích hoạt.", false);
                    } else {
                        callback.onError("Không kết nối được dịch vụ thời tiết. Hãy kiểm tra mạng Internet.", false);
                    }
                }
        );
        if (isSuggestion) request.setTag(SUGGEST_TAG);
        requestQueue.add(request);
    }

    private List<LocationItem> parseOwmLocations(JSONArray arr) throws JSONException {
        List<LocationItem> list = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            double lat = obj.getDouble("lat");
            double lon = obj.getDouble("lon");

            String name = obj.optString("name", "");
            JSONObject localNames = obj.optJSONObject("local_names");
            if (localNames != null) {
                String viName = localNames.optString("vi", "").trim();
                if (!viName.isEmpty()) name = viName;
            }
            String state = obj.optString("state", "").trim();
            String country = obj.optString("country", "").trim();
            StringBuilder sub = new StringBuilder();
            if (!state.isEmpty() && !state.equalsIgnoreCase(name)) sub.append(state);
            if (!country.isEmpty()) {
                if (sub.length() > 0) sub.append(", ");
                sub.append("VN".equalsIgnoreCase(country) ? "Việt Nam" : country);
            }
            String subtitle = sub.toString();

            if (isDuplicateLocation(list, name, subtitle, lat, lon, 0.25)) continue;
            list.add(new LocationItem(name, subtitle, lat, lon));
        }
        return list;
    }

    private boolean isDuplicateLocation(List<LocationItem> existing, String name,
                                        String subtitle, double lat, double lon, double degThreshold) {
        String normName = simplifyPlaceName(name);
        for (LocationItem item : existing) {
            boolean near = Math.abs(item.lat - lat) < degThreshold && Math.abs(item.lon - lon) < degThreshold;
            boolean sameLabel = simplifyPlaceName(item.displayName).equals(normName)
                    && item.subtitle.equalsIgnoreCase(subtitle);
            if (near || sameLabel) return true;
        }
        return false;
    }

    private boolean sameSimplified(String a, String b) {
        if (a == null || b == null) return false;
        return simplifyPlaceName(a).equals(simplifyPlaceName(b));
    }

    private String simplifyPlaceName(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace("thành phố ", "")
                .replace("tỉnh ", "")
                .replace("quận ", "")
                .replace("huyện ", "")
                .replace("phường ", "")
                .replace("tp. ", "")
                .replace("tp.", "")
                .replace(" city", "")
                .trim();
    }

    private String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private String joinStrings(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i));
        }
        return sb.toString();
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
        final boolean[] doneFlags = {false, false};
        final boolean[] failed = {false};

        StringRequest currentReq = new StringRequest(
                Request.Method.GET,
                currentUrl,
                response -> {
                    try {
                        parseCurrent(response, report);
                        evaluateCurrentMoment(report);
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
        if (root.has("timezone")) {
            report.timezoneOffsetSeconds = root.optInt("timezone", 0);
        }
        JSONObject main = root.getJSONObject("main");
        report.currentTempC = main.getDouble("temp");
        report.currentFeelsLikeC = main.optDouble("feels_like", report.currentTempC);
        report.currentHumidity = main.getInt("humidity");
        report.currentWindMs = root.has("wind") ? root.getJSONObject("wind").optDouble("speed", 0) : 0;

        JSONObject w0 = root.getJSONArray("weather").getJSONObject(0);
        report.currentMainGroup = w0.optString("main", "");
        report.currentDescription = capitalizeFirst(w0.optString("description", "Ổn định"));
        report.currentIconUrl = "https://openweathermap.org/img/wn/" + w0.optString("icon", "01d") + "@2x.png";
    }

    /**
     * Đánh giá rõ ràng NGAY LÚC NÀY có thích hợp dắt thú cưng đi dạo hay không.
     */
    private void evaluateCurrentMoment(WeatherReport report) {
        boolean isRaining = isRainCondition(report.currentMainGroup, report.currentDescription);
        double effectiveTemp = Math.max(report.currentTempC, report.currentFeelsLikeC);
        Calendar cityNow = Calendar.getInstance(buildCityTimeZone(report.timezoneOffsetSeconds));
        int hour = cityNow.get(Calendar.HOUR_OF_DAY);
        boolean isMidday = hour >= 10 && hour <= 15;

        if (isRaining) {
            report.nowLevel = "KHONG_NEN";
            report.nowBadgeText = "Hiện tại: Không nên ra ngoài";
            report.nowReasonText = String.format(Locale.getDefault(),
                    "Đang có %s (%.0f °C). Nên giữ thú cưng chơi trong nhà để tránh ướt lông và nhiễm lạnh; nếu đi vệ sinh nhanh hãy lau khô chân ngay khi về.",
                    report.currentDescription.toLowerCase(Locale.ROOT), report.currentTempC);
        } else if (effectiveTemp >= 33) {
            report.nowLevel = "KHONG_NEN";
            report.nowBadgeText = "Hiện tại: Quá nóng, chưa nên đi dạo";
            report.nowReasonText = String.format(Locale.getDefault(),
                    "Nhiệt độ %.0f °C (cảm giác %.0f °C)%s. Mặt đường nóng dễ bỏng đệm chân và gây sốc nhiệt; hãy chờ khung giờ mát hơn bên dưới.",
                    report.currentTempC, report.currentFeelsLikeC, isMidday ? " giữa trưa nắng gắt" : "");
        } else if (effectiveTemp >= 30 || report.currentHumidity >= 85 || report.currentTempC < 16 || report.currentWindMs >= 8) {
            report.nowLevel = "CANH_BAO";
            report.nowBadgeText = "Hiện tại: Đi ngắn 10–15 phút và lưu ý";
            StringBuilder reason = new StringBuilder();
            reason.append(String.format(Locale.getDefault(),
                    "Thời tiết lúc này %.0f °C (cảm giác %.0f °C), %s. ",
                    report.currentTempC, report.currentFeelsLikeC, report.currentDescription.toLowerCase(Locale.ROOT)));
            if (effectiveTemp >= 30) reason.append("Hơi oi nóng, đi bóng râm và mang nước mát.");
            else if (report.currentTempC < 16) reason.append("Trời khá lạnh, mặc áo mỏng cho giống lông ngắn hoặc bé nhỏ.");
            else if (report.currentWindMs >= 8) reason.append("Gió khá mạnh, giữ chặt dây dắt.");
            else reason.append("Độ ẩm cao, tránh bãi cỏ ướt và lau khô lông khi về.");
            report.nowReasonText = reason.toString();
        } else {
            report.nowLevel = "TOT";
            report.nowBadgeText = "Hiện tại: Rất thích hợp để đi dạo ngay";
            report.nowReasonText = String.format(Locale.getDefault(),
                    "Nhiệt độ %.0f °C (cảm giác %.0f °C), %s, ẩm %d%%. Không khí dễ chịu để dắt đi dạo khoảng 20 đến 30 phút.",
                    report.currentTempC, report.currentFeelsLikeC,
                    report.currentDescription.toLowerCase(Locale.ROOT), report.currentHumidity);
        }
    }

    private void parseForecast(String jsonString, WeatherReport report) throws JSONException {
        JSONObject root = new JSONObject(jsonString);
        if (root.has("city")) {
            report.timezoneOffsetSeconds = root.getJSONObject("city")
                    .optInt("timezone", report.timezoneOffsetSeconds);
        }
        JSONArray list = root.getJSONArray("list");

        TimeZone cityTz = buildCityTimeZone(report.timezoneOffsetSeconds);
        Calendar todayCal = Calendar.getInstance(cityTz);
        int todayDay = todayCal.get(Calendar.DAY_OF_YEAR);
        int todayYear = todayCal.get(Calendar.YEAR);
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        timeFmt.setTimeZone(cityTz);
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM", Locale.getDefault());
        dateFmt.setTimeZone(cityTz);

        report.forecastSlots.clear();
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            long dtMillis = item.getLong("dt") * 1000L;
            Calendar slotCal = Calendar.getInstance(cityTz);
            slotCal.setTimeInMillis(dtMillis);

            int slotDay = slotCal.get(Calendar.DAY_OF_YEAR);
            int slotYear = slotCal.get(Calendar.YEAR);
            String dayLabel;
            if (slotYear == todayYear && slotDay == todayDay) dayLabel = "Hôm nay";
            else if (slotYear == todayYear && slotDay == todayDay + 1) dayLabel = "Ngày mai";
            else dayLabel = dateFmt.format(new Date(dtMillis));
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

        if (isRaining && popPercent >= 60) score -= 60;
        else if (isRaining || popPercent >= 50) score -= 40;
        else if (popPercent >= 30) score -= 20;
        else if (popPercent >= 15) score -= 8;

        if (effectiveTemp >= 36) score -= 55;
        else if (effectiveTemp >= 33) score -= 40;
        else if (effectiveTemp >= 30) score -= 20;
        else if (temp < 11) score -= 40;
        else if (temp < 16) score -= 20;

        if (humidity >= 90) score -= 18;
        else if (humidity >= 80) score -= 8;

        if (wind >= 10) score -= 25;
        else if (wind >= 7) score -= 10;

        return Math.max(0, Math.min(100, score));
    }

    private void buildForecastRecommendation(WeatherReport report) {
        List<ForecastSlot> slots = report.forecastSlots;
        if (slots.isEmpty()) return;

        ForecastSlot best = null;
        for (ForecastSlot s : slots) {
            if (s.hourOfDay < 5 || s.hourOfDay > 22) continue;
            if (best == null || compareSlots(s, best) > 0) best = s;
        }
        if (best == null) {
            for (ForecastSlot s : slots) {
                if (best == null || s.score > best.score) best = s;
            }
        }
        best.isBestWindow = true;

        ForecastSlot backup = null;
        for (ForecastSlot s : slots) {
            if (s == best || s.hourOfDay < 5 || s.hourOfDay > 22) continue;
            if (backup == null || compareSlots(s, backup) > 0) backup = s;
        }

        ForecastSlot worst = null;
        for (ForecastSlot s : slots) {
            if (worst == null || s.score < worst.score) worst = s;
        }

        String bestEnd = addMinutesLabel(best.dtMillis, 90, report.timezoneOffsetSeconds);
        report.walkLevel = best.level;
        if ("TOT".equals(best.level)) {
            report.walkBadgeText = "24h tới có khung giờ lý tưởng";
            best.isBestWindow = true;
            report.bestWindowTitle = best.timeLabel + " - " + bestEnd + " (" + best.dayLabel + ")\n"
                    + String.format(Locale.getDefault(),
                    "Dự báo %.0f °C (cảm giác %.0f °C) · %s · Mưa %d%% · Độ ẩm %d%%",
                    best.tempC, best.feelsLikeC, best.description, best.popPercent, best.humidity);
        } else if ("CANH_BAO".equals(best.level)) {
            report.walkBadgeText = "24h tới có thể đi ngắn cần lưu ý";
            best.isBestWindow = true;
            report.bestWindowTitle = best.timeLabel + " - " + bestEnd + " (" + best.dayLabel + ")\n"
                    + String.format(Locale.getDefault(),
                    "Dự báo %.0f °C (cảm giác %.0f °C) · %s · Mưa %d%% · Độ ẩm %d%%",
                    best.tempC, best.feelsLikeC, best.description, best.popPercent, best.humidity);
        } else {
            // Tất cả khung giờ đều xấu: không gắn nhãn "tốt nhất" gây hiểu nhầm an toàn
            best.isBestWindow = false;
            report.walkBadgeText = "24h tới thời tiết xấu - hạn chế đi dạo";
            report.bestWindowTitle = "Không có khung giờ lý tưởng (nên ưu tiên chơi trong nhà)\n"
                    + "Ít bất lợi nhất: " + best.timeLabel + " - " + bestEnd + " (" + best.dayLabel + ") · "
                    + String.format(Locale.getDefault(),
                    "%.0f °C · %s · Mưa %d%%", best.tempC, best.description, best.popPercent);
        }

        if (backup != null) {
            String backupEnd = addMinutesLabel(backup.dtMillis, 90, report.timezoneOffsetSeconds);
            report.backupWindowText = backup.timeLabel + " - " + backupEnd + " (" + backup.dayLabel + "): "
                    + String.format(Locale.getDefault(), "%.0f °C, %s, mưa %d%%",
                    backup.tempC, backup.description.toLowerCase(Locale.ROOT), backup.popPercent);
        } else {
            report.backupWindowText = "Chưa có khung giờ dự phòng phù hợp trong 24 giờ tới.";
        }

        if (worst != null && worst != best) {
            String reason;
            if (worst.isRaining || worst.popPercent >= 50) reason = "mưa " + worst.popPercent + "%";
            else if (Math.max(worst.tempC, worst.feelsLikeC) >= 32)
                reason = String.format(Locale.getDefault(), "nóng gắt cảm giác %.0f °C", worst.feelsLikeC);
            else if (worst.tempC < 15)
                reason = String.format(Locale.getDefault(), "lạnh %.0f °C", worst.tempC);
            else reason = "độ ẩm cao " + worst.humidity + "%";
            report.avoidWindowText = worst.timeLabel + " (" + worst.dayLabel + ") · " + reason
                    + " (" + worst.description.toLowerCase(Locale.ROOT) + ")";
        } else {
            report.avoidWindowText = "Không có khung giờ quá xấu trong 24 giờ tới.";
        }

        StringBuilder tips = new StringBuilder();
        if ("TOT".equals(best.level)) tips.append("• Thời lượng gợi ý: 20 đến 30 phút ở công viên hoặc lối đi râm mát.\n");
        else if ("CANH_BAO".equals(best.level)) tips.append("• Thời lượng gợi ý: 10 đến 15 phút gần nhà, theo dõi nhịp thở.\n");
        else tips.append("• Ưu tiên chơi trong nhà; chỉ ra ngoài nhanh để đi vệ sinh.\n");

        if (Math.max(best.tempC, best.feelsLikeC) >= 30) {
            tips.append("• Kiểm tra mặt đường 5 giây bằng mu bàn tay tránh bỏng đệm chân; luôn mang nước mát.\n");
            tips.append("• Giống lông dày (Husky, Golden, Mèo Ba Tư) nên đi chậm và nghỉ trong bóng râm.\n");
        } else if (best.tempC < 17) {
            tips.append("• Trời lạnh: mặc áo mỏng giữ ấm cho bé nhỏ, giống lông ngắn hoặc thú lớn tuổi.\n");
        } else {
            tips.append("• Nhiệt độ dễ chịu: mang dây dắt an toàn và túi vệ sinh.\n");
        }

        if (best.isRaining || best.popPercent >= 35 || best.humidity >= 85) {
            tips.append("• Độ ẩm/mưa cao: tránh bãi cỏ ẩm, lau khô lông, tai và kẽ chân ngay khi về.");
        } else {
            tips.append("• Cho uống nước sạch sau khi về và kiểm tra kẽ chân.");
        }
        report.careChecklist = tips.toString().trim();
    }

    private int compareSlots(ForecastSlot a, ForecastSlot b) {
        if (a.score != b.score) return Integer.compare(a.score, b.score);
        boolean aGolden = (a.hourOfDay >= 6 && a.hourOfDay <= 8) || (a.hourOfDay >= 17 && a.hourOfDay <= 19);
        boolean bGolden = (b.hourOfDay >= 6 && b.hourOfDay <= 8) || (b.hourOfDay >= 17 && b.hourOfDay <= 19);
        if (aGolden != bGolden) return aGolden ? 1 : -1;
        return Long.compare(b.dtMillis, a.dtMillis);
    }

    private TimeZone buildCityTimeZone(int offsetSeconds) {
        int totalMinutes = offsetSeconds / 60;
        String sign = totalMinutes >= 0 ? "+" : "-";
        int absMin = Math.abs(totalMinutes);
        return TimeZone.getTimeZone(String.format(Locale.US, "GMT%s%02d:%02d", sign, absMin / 60, absMin % 60));
    }

    private String addMinutesLabel(long dtMillis, int minutes, int offsetSeconds) {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        sdf.setTimeZone(buildCityTimeZone(offsetSeconds));
        return sdf.format(new Date(dtMillis + minutes * 60_000L));
    }

    private String normalizeAlias(String input) {
        String lower = input.toLowerCase(Locale.ROOT)
                .replace("tp.", "")
                .replace("tp ", "")
                .trim();
        if (lower.equals("hcm") || lower.equals("tphcm") || lower.equals("sai gon") || lower.equals("sài gòn")) {
            return "Ho Chi Minh City";
        }
        if (lower.equals("hn")) return "Hanoi";
        return input;
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.getDefault()) + text.substring(1);
    }
}
