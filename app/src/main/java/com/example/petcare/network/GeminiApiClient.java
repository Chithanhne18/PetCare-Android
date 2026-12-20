package com.example.petcare.network;

import android.content.Context;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.example.petcare.BuildConfig;
import com.example.petcare.model.ChatMessage;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kết nối Gemini API bằng Volley HTTP POST (JsonObjectRequest) để trả lời câu hỏi chăm sóc chó mèo.
 * Khác với OpenWeatherMap dùng HTTP GET, lời gọi này dùng HTTP POST gửi JSON body và header x-goog-api-key.
 */
public class GeminiApiClient {

    private static final String REQUEST_TAG = "GEMINI_CHAT_REQUEST";
    private static final String PRIMARY_MODEL = "gemini-flash-latest";
    private static final String FALLBACK_MODEL = "gemini-3.5-flash-lite";

    private static final String SYSTEM_PROMPT =
            "Bạn là PetCare AI, trợ lý chăm sóc chó và mèo tại nhà bằng tiếng Việt. "
            + "Chỉ tư vấn trong phạm vi nuôi dưỡng, dinh dưỡng, vệ sinh, tiêm phòng và đi dạo cho chó mèo. "
            + "Nếu người dùng hỏi chủ đề khác, hãy từ chối lịch sự và gợi ý hỏi về chó mèo. "
            + "Yêu cầu trình bày rõ ràng, dễ đọc trên điện thoại: "
            + "mở đầu bằng 1 câu ngắn gọn; "
            + "chia thành 2 đến 3 mục ngắn có tiêu đề in đậm ví dụ **Nguyên nhân có thể:**, **Cách chăm sóc tại nhà:**, **Khi nào cần đi thú y:**; "
            + "dùng gạch đầu dòng ngắn gọn và cách 1 dòng trống giữa các mục; "
            + "tuyệt đối không viết một đoạn văn dài liền mạch; "
            + "độ dài tối đa khoảng 180 từ để trả lời nhanh và dễ quét mắt; "
            + "không tự kê đơn liều thuốc điều trị.";

    public interface Callback {
        void onSuccess(String replyText);
        void onError(String message, boolean missingApiKey);
    }

    private final RequestQueue requestQueue;

    public GeminiApiClient(Context context) {
        this.requestQueue = Volley.newRequestQueue(context.getApplicationContext());
    }

    public boolean hasApiKey() {
        String key = BuildConfig.GEMINI_API_KEY;
        return key != null && !key.trim().isEmpty() && !key.contains("DAN_KEY");
    }

    public void sendMessage(List<ChatMessage> history, Callback callback) {
        if (!hasApiKey()) {
            callback.onError("Chưa gắn GEMINI_API_KEY trong file local.properties.\nHãy thêm dòng:\nGEMINI_API_KEY=khóa_của_bạn\nrồi đồng bộ Gradle và chạy lại ứng dụng.", true);
            return;
        }
        callModel(PRIMARY_MODEL, history, false, callback);
    }

    private void callModel(String modelName, List<ChatMessage> history, boolean isFallback, Callback callback) {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent";
        String apiKey = BuildConfig.GEMINI_API_KEY.trim();

        JSONObject body;
        try {
            body = buildRequestBody(history);
        } catch (JSONException e) {
            callback.onError("Không đóng gói được dữ liệu câu hỏi JSON.", false);
            return;
        }

        JsonObjectRequest request = new JsonObjectRequest(
                Request.Method.POST,
                url,
                body,
                response -> parseResponse(response, callback),
                error -> {
                    int statusCode = error.networkResponse != null ? error.networkResponse.statusCode : -1;
                    if (statusCode == 404 && !isFallback) {
                        callModel(FALLBACK_MODEL, history, true, callback);
                        return;
                    }
                    if (statusCode == 400 || statusCode == 401 || statusCode == 403) {
                        callback.onError("Khóa GEMINI_API_KEY chưa hợp lệ hoặc chưa được cấp quyền. Hãy kiểm tra lại trong local.properties.", false);
                    } else if (statusCode == 429) {
                        callback.onError("API đang chạm giới hạn lượt hỏi miễn phí. Hãy chờ khoảng 30 giây rồi thử lại.", false);
                    } else if (error.networkResponse == null) {
                        callback.onError("Không kết nối được tới Gemini AI hoặc phản hồi quá thời gian. Hãy kiểm tra mạng Internet.", false);
                    } else {
                        String detail = "";
                        try {
                            String raw = new String(error.networkResponse.data, StandardCharsets.UTF_8);
                            JSONObject errJson = new JSONObject(raw);
                            detail = errJson.optJSONObject("error") != null
                                    ? errJson.optJSONObject("error").optString("message", "")
                                    : "";
                        } catch (Exception ignored) {
                        }
                        callback.onError(detail.isEmpty()
                                ? "Dịch vụ AI tạm lỗi (mã " + statusCode + "). Hãy thử lại sau."
                                : "Lỗi dịch vụ AI: " + detail, false);
                    }
                }
        ) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "application/json; charset=UTF-8");
                headers.put("x-goog-api-key", apiKey);
                return headers;
            }
        };

        request.setTag(REQUEST_TAG);
        request.setShouldCache(false);
        request.setRetryPolicy(new DefaultRetryPolicy(25000, 0, 1.0f));
        requestQueue.add(request);
    }

    private JSONObject buildRequestBody(List<ChatMessage> history) throws JSONException {
        JSONObject root = new JSONObject();

        JSONObject sysPart = new JSONObject().put("text", SYSTEM_PROMPT);
        JSONObject sysInstruction = new JSONObject().put("parts", new JSONArray().put(sysPart));
        root.put("systemInstruction", sysInstruction);

        JSONArray contents = new JSONArray();
        int start = Math.max(0, history.size() - 6);
        for (int i = start; i < history.size(); i++) {
            ChatMessage msg = history.get(i);
            if (msg.type == ChatMessage.TYPE_TYPING || msg.isError) continue;
            String role = (msg.type == ChatMessage.TYPE_USER) ? "user" : "model";
            JSONObject part = new JSONObject().put("text", msg.text);
            JSONObject content = new JSONObject()
                    .put("role", role)
                    .put("parts", new JSONArray().put(part));
            contents.put(content);
        }
        root.put("contents", contents);

        JSONObject generationConfig = new JSONObject();
        generationConfig.put("temperature", 0.5);
        generationConfig.put("maxOutputTokens", 700);
        root.put("generationConfig", generationConfig);

        return root;
    }

    private void parseResponse(JSONObject response, Callback callback) {
        try {
            JSONArray candidates = response.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                callback.onError("AI không trả về nội dung phù hợp cho câu hỏi này. Hãy thử diễn đạt lại rõ hơn.", false);
                return;
            }
            JSONObject first = candidates.getJSONObject(0);
            JSONObject content = first.optJSONObject("content");
            if (content == null) {
                callback.onError("Phản hồi từ AI bị trống. Hãy thử hỏi lại câu khác.", false);
                return;
            }
            JSONArray parts = content.optJSONArray("parts");
            if (parts == null || parts.length() == 0) {
                callback.onError("Không đọc được nội dung câu trả lời.", false);
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                String chunk = parts.getJSONObject(i).optString("text", "");
                if (!chunk.isEmpty()) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(chunk);
                }
            }
            String result = sb.toString().trim();
            if (result.isEmpty()) {
                callback.onError("AI trả về chuỗi rỗng. Hãy thử gửi lại câu hỏi.", false);
                return;
            }
            callback.onSuccess(result);
        } catch (JSONException e) {
            callback.onError("Không phân tích được phản hồi JSON từ Gemini AI.", false);
        }
    }

    public void cancelAll() {
        requestQueue.cancelAll(REQUEST_TAG);
    }
}
