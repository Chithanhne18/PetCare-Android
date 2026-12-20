package com.example.petcare.activity;

import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.adapter.ChatMessageAdapter;
import com.example.petcare.model.ChatMessage;
import com.example.petcare.network.GeminiApiClient;
import com.example.petcare.util.InsetsHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Màn hình Trợ lý AI chăm sóc chó mèo bằng Gemini API (Volley HTTP POST).
 * Trình bày phản hồi có cấu trúc rõ ràng qua MarkdownFormatter và cuộn mượt.
 */
public class AiChatActivity extends AppCompatActivity {

    private ListView lvChat;
    private EditText edtChatInput;
    private Button btnSendChat, btnClearChat;
    private ImageButton btnBackAi;

    private final List<ChatMessage> messages = new ArrayList<>();
    private ChatMessageAdapter adapter;
    private GeminiApiClient geminiClient;
    private boolean isSending = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ai_chat);
        InsetsHelper.applyRootInsets(this, R.id.main, true);

        lvChat = findViewById(R.id.lvChat);
        edtChatInput = findViewById(R.id.edtChatInput);
        btnSendChat = findViewById(R.id.btnSendChat);
        btnClearChat = findViewById(R.id.btnClearChat);
        btnBackAi = findViewById(R.id.btnBackAi);

        geminiClient = new GeminiApiClient(this);
        adapter = new ChatMessageAdapter(this, messages);
        lvChat.setAdapter(adapter);

        addWelcomeMessage();

        btnBackAi.setOnClickListener(v -> finish());
        btnClearChat.setOnClickListener(v -> confirmClearChat());
        btnSendChat.setOnClickListener(v -> sendCurrentInput());

        edtChatInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentInput();
                return true;
            }
            return false;
        });

        bindChip(R.id.chipQ1);
        bindChip(R.id.chipQ2);
        bindChip(R.id.chipQ3);
        bindChip(R.id.chipQ4);
    }

    private void bindChip(int id) {
        TextView chip = findViewById(id);
        chip.setOnClickListener(v -> {
            if (isSending) return;
            submitQuestion(chip.getText().toString().trim());
        });
    }

    private void addWelcomeMessage() {
        String welcome = "Xin chào! Mình là **PetCare AI**, sẵn sàng giải đáp nhanh về chăm sóc chó và mèo.\n\n"
                + "**Bạn có thể hỏi về:**\n"
                + "- Dinh dưỡng, khẩu phần và thực phẩm cần tránh.\n"
                + "- Tắm rửa, chải lông, vệ sinh tai và cắt móng.\n"
                + "- Lịch tiêm phòng, tẩy giun và lưu ý khi dắt đi dạo.\n\n"
                + "Hãy gõ câu hỏi bên dưới hoặc chạm vào một gợi ý có sẵn.";
        ChatMessage msg = new ChatMessage(ChatMessage.TYPE_AI, welcome, nowTime(), false);
        msg.animated = true;
        messages.add(msg);
        adapter.notifyDataSetChanged();
    }

    private void sendCurrentInput() {
        String question = edtChatInput.getText().toString().trim();
        if (question.isEmpty()) {
            Toast.makeText(this, "Hãy nhập câu hỏi trước khi gửi", Toast.LENGTH_SHORT).show();
            return;
        }
        edtChatInput.setText("");
        hideKeyboard();
        submitQuestion(question);
    }

    private void submitQuestion(String question) {
        if (isSending) return;
        isSending = true;
        btnSendChat.setEnabled(false);
        btnSendChat.setText("...");

        messages.add(new ChatMessage(ChatMessage.TYPE_USER, question, nowTime(), false));
        List<ChatMessage> requestHistory = new ArrayList<>(messages);
        messages.add(ChatMessage.typingPlaceholder());
        adapter.notifyDataSetChanged();
        smoothScrollToBottom();

        geminiClient.sendMessage(requestHistory, new GeminiApiClient.Callback() {
            @Override
            public void onSuccess(String replyText) {
                if (isFinishing() || isDestroyed()) return;
                removeTypingPlaceholder();
                messages.add(new ChatMessage(ChatMessage.TYPE_AI, replyText, nowTime(), false));
                adapter.notifyDataSetChanged();
                smoothScrollToBottom();
                finishSending();
            }

            @Override
            public void onError(String message, boolean missingApiKey) {
                if (isFinishing() || isDestroyed()) return;
                removeTypingPlaceholder();
                messages.add(new ChatMessage(ChatMessage.TYPE_AI, message, nowTime(), true));
                adapter.notifyDataSetChanged();
                smoothScrollToBottom();
                finishSending();
            }
        });
    }

    private void removeTypingPlaceholder() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).type == ChatMessage.TYPE_TYPING) {
                messages.remove(i);
            }
        }
    }

    private void finishSending() {
        isSending = false;
        btnSendChat.setEnabled(true);
        btnSendChat.setText("Gửi");
    }

    private void smoothScrollToBottom() {
        lvChat.post(() -> {
            int last = adapter.getCount() - 1;
            if (last >= 0) {
                lvChat.smoothScrollToPosition(last);
            }
        });
    }

    private void confirmClearChat() {
        new AlertDialog.Builder(this)
                .setTitle("Làm mới cuộc trò chuyện")
                .setMessage("Xóa toàn bộ câu hỏi hiện tại và bắt đầu lại?")
                .setPositiveButton("Làm mới", (d, w) -> {
                    geminiClient.cancelAll();
                    messages.clear();
                    finishSending();
                    addWelcomeMessage();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    private String nowTime() {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (geminiClient != null) {
            geminiClient.cancelAll();
        }
    }
}
