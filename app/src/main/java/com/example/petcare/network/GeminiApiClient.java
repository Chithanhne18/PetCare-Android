package com.example.petcare.network;

import android.content.Context;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NoConnectionError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.TimeoutError;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.example.petcare.BuildConfig;
import com.example.petcare.model.ChatMessage;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kết nối Gemini API bằng Volley HTTP POST (JsonObjectRequest) hỗ trợ cả văn bản và hình ảnh đính kèm.
 * Tự động chuyển sang mô hình dự phòng khi gặp lỗi 404/500/503 để tăng độ ổn định.
 */
public class GeminiApiClient {

    private static final String REQUEST_TAG = "GEMINI_CHAT_REQUEST";
    private static final String PRIMARY_MODEL = "gemini-2.5-flash";
    private static final String FALLBACK_MODEL = "gemini-3.5-flash-lite";

    private static final String SYSTEM_PROMPT =
            "Bạn là PetCare AI, trợ lý chăm sóc chó và mèo tại nhà bằng tiếng Việt thông minh và nhớ kỹ ngữ cảnh. "
            + "Luôn đọc kỹ toàn bộ lịch sử trò chuyện phía trên để nhớ tên, giống, tuổi, cân nặng, tình trạng và câu hỏi người dùng vừa nói; "
            + "khi người dùng nói tắt như 'bé đó', 'nó', 'câu trên', 'nhắc lại', phải trả lời đúng dựa trên cuộc trò chuyện trước đó. "
            + "Chỉ tư vấn trong phạm vi nuôi dưỡng, dinh dưỡng, vệ sinh, tiêm phòng, đi dạo cho chó mèo. "
            + "Nếu người dùng gửi kèm ảnh thú cưng, hãy mô tả những dấu hiệu quan sát được bên ngoài (lông, da, tư thế, vệ sinh) "
            + "và gợi ý cách chăm sóc an toàn tại nhà; không khẳng định chẩn đoán bệnh y khoa và luôn khuyên đi thú y nếu có dấu hiệu bất thường. "
            + "Yêu cầu trình bày rõ ràng, dễ đọc trên điện thoại: "
            + "mở đầu 1 câu ngắn gọn; "
            + "chia thành 2 đến 3 mục có tiêu đề in đậm như **Trả lời / Nhận xét:**, **Cách chăm sóc tại nhà:**, **Khi nào cần đi thú y:**; "
            + "dùng gạch đầu dòng ngắn và cách 1 dòng trống giữa các mục; "
            + "không viết đoạn văn dài liền mạch; tối đa khoảng 200 từ; không kê đơn liều thuốc.";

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

    public void sendMessage(List<ChatMessage> history, String latestPrompt, String latestBase64Jpeg, Callback callback) {
        if (!hasApiKey()) {
            callback.onError("Chưa gắn GEMINI_API_KEY trong file local.properties.\nHãy thêm dòng:\nGEMINI_API_KEY=khóa_của_bạn\nrồi đồng bộ Gradle và chạy lại.", true);
            return;
        }
        callModel(PRIMARY_MODEL, history, latestPrompt, latestBase64Jpeg, false, callback);
    }

    private void callModel(String modelName, List<ChatMessage> history, String latestPrompt,
                           String latestBase64Jpeg, boolean isFallback, Callback callback) {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent";
        String apiKey = BuildConfig.GEMINI_API_KEY.trim();

        JSONObject body;
        try {
            body = buildRequestBody(history, latestPrompt, latestBase64Jpeg);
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
                    if (!isFallback && (error instanceof TimeoutError
                            || statusCode == 404 || statusCode == 429
                            || statusCode == 500 || statusCode == 503)) {
                        callModel(FALLBACK_MODEL, history, latestPrompt, latestBase64Jpeg, true, callback);
                        return;
                    }
                    if (error instanceof NoConnectionError) {
                        callback.onError("Không có kết nối Internet. Vui lòng kiểm tra Wi-Fi hoặc dữ liệu di động rồi nhấn Thử lại.", false);
                    } else if (error instanceof TimeoutError) {
                        callback.onError("Máy chủ AI phản hồi chậm hơn dự kiến. Vui lòng nhấn Thử lại sau vài giây.", false);
                    } else if (statusCode == 400 || statusCode == 401 || statusCode == 403) {
                        callback.onError("Khóa GEMINI_API_KEY chưa hợp lệ hoặc chưa được cấp quyền. Hãy kiểm tra lại trong local.properties.", false);
                    } else if (statusCode == 429) {
                        callback.onError("API đang chạm giới hạn lượt hỏi miễn phí. Chờ khoảng 30 giây rồi nhấn Thử lại.", false);
                    } else if (error.networkResponse == null) {
                        callback.onError("Kết nối tới Gemini AI bị gián đoạn. Vui lòng nhấn Thử lại.", false);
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
                                ? "Dịch vụ AI tạm lỗi (mã " + statusCode + "). Hãy nhấn Thử lại."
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
        request.setRetryPolicy(new DefaultRetryPolicy(20000, 0, 1.0f));
        requestQueue.add(request);
    }

    private JSONObject buildRequestBody(List<ChatMessage> history, String latestPrompt,
                                        String latestBase64Jpeg) throws JSONException {
        JSONObject root = new JSONObject();

        JSONObject sysPart = new JSONObject().put("text", SYSTEM_PROMPT);
        root.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(sysPart)));

        JSONArray contents = new JSONArray();
        // Gửi tới 20 tin nhắn gần nhất để AI nhớ xuyên suốt đoạn chat.
        // Đảm bảo bỏ tin chào/lỗi, bắt đầu bằng role=user và xen kẽ đúng user -> model -> user.
        int endExclusive = Math.max(0, history.size() - 1);
        List<ChatMessage> cleanHistory = new ArrayList<>();
        for (int i = 0; i < endExclusive; i++) {
            ChatMessage msg = history.get(i);
            if (msg.type == ChatMessage.TYPE_TYPING || msg.isError || msg.isWelcome) continue;
            if (msg.text == null || msg.text.trim().isEmpty()) continue;
            cleanHistory.add(msg);
        }
        int start = Math.max(0, cleanHistory.size() - 20);
        // Gemini multi-turn phải bắt đầu bằng role = "user"
        while (start < cleanHistory.size() && cleanHistory.get(start).type != ChatMessage.TYPE_USER) {
            start++;
        }

        String lastRole = "";
        JSONArray lastParts = null;
        for (int i = start; i < cleanHistory.size(); i++) {
            ChatMessage msg = cleanHistory.get(i);
            String role = (msg.type == ChatMessage.TYPE_USER) ? "user" : "model";
            String textWithNote = msg.imagePath != null && !msg.imagePath.isEmpty()
                    ? "[Người dùng đã gửi kèm ảnh thú cưng] " + msg.text
                    : msg.text;
            if (role.equals(lastRole) && lastParts != null) {
                lastParts.put(new JSONObject().put("text", textWithNote));
            } else {
                JSONArray parts = new JSONArray().put(new JSONObject().put("text", textWithNote));
                contents.put(new JSONObject().put("role", role).put("parts", parts));
                lastRole = role;
                lastParts = parts;
            }
        }

        // Lượt câu hỏi mới nhất (có thể kèm ảnh Base64)
        JSONArray latestParts = new JSONArray();
        if (latestBase64Jpeg != null && !latestBase64Jpeg.isEmpty()) {
            JSONObject inlineData = new JSONObject()
                    .put("mime_type", "image/jpeg")
                    .put("data", latestBase64Jpeg);
            latestParts.put(new JSONObject().put("inline_data", inlineData));
        }
        String textToSend = (latestPrompt == null || latestPrompt.trim().isEmpty())
                ? "Hãy quan sát ảnh thú cưng này và gợi ý cách chăm sóc an toàn tại nhà."
                : latestPrompt.trim();
        latestParts.put(new JSONObject().put("text", textToSend));

        if ("user".equals(lastRole) && lastParts != null) {
            for (int k = 0; k < latestParts.length(); k++) {
                lastParts.put(latestParts.get(k));
            }
        } else {
            contents.put(new JSONObject().put("role", "user").put("parts", latestParts));
        }

        root.put("contents", contents);

        JSONObject generationConfig = new JSONObject();
        generationConfig.put("temperature", 0.4);
        generationConfig.put("maxOutputTokens", 1024);
        root.put("generationConfig", generationConfig);

        return root;
    }

    private void parseResponse(JSONObject response, Callback callback) {
        try {
            JSONArray candidates = response.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                callback.onError("AI chưa trả về nội dung phù hợp cho câu hỏi này. Hãy diễn đạt rõ hơn hoặc nhấn Thử lại.", false);
                return;
            }
            JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
            JSONArray parts = content != null ? content.optJSONArray("parts") : null;
            if (parts == null || parts.length() == 0) {
                callback.onError("Phản hồi từ AI bị trống. Vui lòng nhấn Thử lại.", false);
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
                callback.onError("AI trả về nội dung rỗng. Vui lòng nhấn Thử lại.", false);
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
