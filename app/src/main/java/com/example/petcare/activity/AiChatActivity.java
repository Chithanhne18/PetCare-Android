package com.example.petcare.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.petcare.R;
import com.example.petcare.adapter.ChatMessageAdapter;
import com.example.petcare.database.ChatMessageDAO;
import com.example.petcare.model.ChatMessage;
import com.example.petcare.network.GeminiApiClient;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.SessionManager;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Màn hình Trợ lý AI chăm sóc chó mèo bằng Gemini API (Volley HTTP POST):
 * hỗ trợ văn bản, chọn ảnh thư viện, chụp ảnh Camera trực tiếp và nút Thử lại.
 */
public class AiChatActivity extends AppCompatActivity {

    private ListView lvChat;
    private EditText edtChatInput;
    private Button btnSendChat, btnClearChat;
    private ImageButton btnBackAi, btnChatCamera, btnChatGallery;
    private LinearLayout llAttachmentPreview;
    private ImageView imgAttachmentThumb;
    private TextView btnRemoveAttachment;

    private final List<ChatMessage> messages = new ArrayList<>();
    private ChatMessageAdapter adapter;
    private GeminiApiClient geminiClient;
    private ChatMessageDAO chatDAO;
    private int currentUserId = 1;
    private boolean isSending = false;

    private String pendingBase64Image = null;
    private String pendingImagePath = null;
    private Uri cameraImageUri = null;

    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ai_chat);
        InsetsHelper.applyRootInsetsWithIme(this, R.id.main, true);

        registerMediaLaunchers();

        lvChat = findViewById(R.id.lvChat);
        edtChatInput = findViewById(R.id.edtChatInput);
        btnSendChat = findViewById(R.id.btnSendChat);
        btnClearChat = findViewById(R.id.btnClearChat);
        btnBackAi = findViewById(R.id.btnBackAi);
        btnChatCamera = findViewById(R.id.btnChatCamera);
        btnChatGallery = findViewById(R.id.btnChatGallery);
        llAttachmentPreview = findViewById(R.id.llAttachmentPreview);
        imgAttachmentThumb = findViewById(R.id.imgAttachmentThumb);
        btnRemoveAttachment = findViewById(R.id.btnRemoveAttachment);

        geminiClient = new GeminiApiClient(this);
        chatDAO = new ChatMessageDAO(this);
        currentUserId = Math.max(1, new SessionManager(this).getUserId());
        adapter = new ChatMessageAdapter(this, messages);
        adapter.setOnRetryClickListener(this::retryMessage);
        lvChat.setAdapter(adapter);

        // Nạp lại toàn bộ lịch sử trò chuyện đã lưu trong SQLite (không bị mất khi thoát/mở Camera)
        List<ChatMessage> saved = chatDAO.getMessagesForUser(currentUserId);
        if (saved.isEmpty()) {
            addWelcomeMessage();
        } else {
            // Khôi phục lại dữ liệu thử lại cho các bong bóng lỗi được lưu từ phiên trước
            for (int i = 0; i < saved.size(); i++) {
                ChatMessage m = saved.get(i);
                if (m.isError) {
                    for (int j = i - 1; j >= 0; j--) {
                        if (saved.get(j).type == ChatMessage.TYPE_USER) {
                            m.retryPrompt = saved.get(j).text;
                            m.retryImagePath = saved.get(j).imagePath;
                            break;
                        }
                    }
                }
            }
            messages.addAll(saved);
            adapter.notifyDataSetChanged();
            lvChat.post(() -> lvChat.setSelection(Math.max(0, adapter.getCount() - 1)));
        }

        btnBackAi.setOnClickListener(v -> finish());
        btnClearChat.setOnClickListener(v -> confirmClearChat());
        btnSendChat.setOnClickListener(v -> sendCurrentInput());
        btnChatCamera.setOnClickListener(v -> checkCameraAndCapture());
        btnChatGallery.setOnClickListener(v -> {
            try {
                galleryLauncher.launch("image/*");
            } catch (Exception e) {
                Toast.makeText(this, "Thiết bị không hỗ trợ trình chọn ảnh", Toast.LENGTH_SHORT).show();
            }
        });
        btnRemoveAttachment.setOnClickListener(v -> clearPendingAttachment());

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

    private void registerMediaLaunchers() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) openCamera();
                    else Toast.makeText(this, "Cần cấp quyền Camera để chụp ảnh gửi AI", Toast.LENGTH_SHORT).show();
                }
        );

        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (Boolean.TRUE.equals(success) && cameraImageUri != null) {
                        handleAttachedUri(cameraImageUri);
                    }
                }
        );

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        handleAttachedUri(uri);
                    }
                }
        );
    }

    private void checkCameraAndCapture() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, "Thiết bị không có Camera", Toast.LENGTH_SHORT).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCamera() {
        try {
            File camDir = new File(getCacheDir(), "camera");
            if (!camDir.exists()) camDir.mkdirs();
            File photoFile = new File(camDir, "chat_" + System.currentTimeMillis() + ".jpg");
            cameraImageUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePictureLauncher.launch(cameraImageUri);
        } catch (Exception e) {
            Toast.makeText(this, "Không mở được Camera trên thiết bị này", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleAttachedUri(Uri uri) {
        Bitmap bmp = ImageUtils.loadScaledBitmapFromUri(this, uri, 800);
        if (bmp == null) {
            Toast.makeText(this, "Không đọc được hình ảnh vừa chọn", Toast.LENGTH_SHORT).show();
            return;
        }
        String savedPath = saveChatTempImage(bmp);
        pendingBase64Image = ImageUtils.bitmapToBase64Jpeg(bmp, 800, 75);
        pendingImagePath = savedPath;
        imgAttachmentThumb.setImageBitmap(bmp);
        llAttachmentPreview.setVisibility(View.VISIBLE);
    }

    private String saveChatTempImage(Bitmap bmp) {
        try {
            // Lưu trong getFilesDir() để ảnh đính kèm trong lịch sử SQLite không bị hệ điều hành dọn mất
            File dir = new File(getFilesDir(), "chat_images");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, "chat_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 78, fos);
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }

    private void clearPendingAttachment() {
        pendingBase64Image = null;
        pendingImagePath = null;
        llAttachmentPreview.setVisibility(View.GONE);
    }

    private void bindChip(int id) {
        TextView chip = findViewById(id);
        chip.setOnClickListener(v -> {
            if (isSending) return;
            submitQuestion(chip.getText().toString().trim(), null, null, true);
        });
    }

    private void addWelcomeMessage() {
        String welcome = "Xin chào! Mình là **PetCare AI**, sẵn sàng hỗ trợ chăm sóc chó và mèo.\n\n"
                + "**Bạn có thể hỏi bằng 2 cách:**\n"
                + "- Gõ câu hỏi hoặc bấm gợi ý bên dưới.\n"
                + "- Chạm biểu tượng ảnh hoặc máy ảnh để gửi kèm hình thú cưng.\n\n"
                + "Lưu ý: Phản hồi chỉ mang tính tham khảo chăm sóc tại nhà.";
        ChatMessage msg = new ChatMessage(ChatMessage.TYPE_AI, welcome, nowTime(), false);
        msg.animated = true;
        msg.isWelcome = true;
        messages.add(msg);
        adapter.notifyDataSetChanged();
    }

    private void sendCurrentInput() {
        String question = edtChatInput.getText().toString().trim();
        if (question.isEmpty() && pendingBase64Image == null) {
            Toast.makeText(this, "Hãy nhập câu hỏi hoặc đính kèm ảnh", Toast.LENGTH_SHORT).show();
            return;
        }
        String displayQuestion = question.isEmpty()
                ? "Nhờ AI xem ảnh thú cưng này và gợi ý cách chăm sóc an toàn tại nhà."
                : question;
        String base64 = pendingBase64Image;
        String imgPath = pendingImagePath;
        edtChatInput.setText("");
        clearPendingAttachment();
        hideKeyboard();
        submitQuestion(displayQuestion, base64, imgPath, true);
    }

    private void retryMessage(ChatMessage errorMessage) {
        if (isSending || errorMessage.retryPrompt == null || errorMessage.retryPrompt.isEmpty()) return;
        messages.remove(errorMessage);
        chatDAO.deleteLastErrorForUser(currentUserId);
        String b64 = errorMessage.retryBase64Image;
        if ((b64 == null || b64.isEmpty()) && errorMessage.retryImagePath != null && !errorMessage.retryImagePath.isEmpty()) {
            File f = new File(errorMessage.retryImagePath);
            if (f.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    b64 = ImageUtils.bitmapToBase64Jpeg(bmp, 800, 75);
                }
            }
        }
        submitQuestion(errorMessage.retryPrompt, b64, errorMessage.retryImagePath, false);
    }

    private void submitQuestion(String question, String base64Image, String imagePath, boolean appendUserBubble) {
        if (isSending) return;
        isSending = true;
        btnSendChat.setEnabled(false);
        btnSendChat.setText("...");

        if (appendUserBubble) {
            ChatMessage userMsg = new ChatMessage(ChatMessage.TYPE_USER, question, nowTime(), false, imagePath);
            messages.add(userMsg);
            chatDAO.insertMessage(currentUserId, userMsg);
        }
        List<ChatMessage> requestHistory = new ArrayList<>(messages);
        messages.add(ChatMessage.typingPlaceholder());
        adapter.notifyDataSetChanged();
        smoothScrollToBottom();

        geminiClient.sendMessage(requestHistory, question, base64Image, new GeminiApiClient.Callback() {
            @Override
            public void onSuccess(String replyText) {
                if (isFinishing() || isDestroyed()) return;
                removeTypingPlaceholder();
                ChatMessage aiMsg = new ChatMessage(ChatMessage.TYPE_AI, replyText, nowTime(), false);
                messages.add(aiMsg);
                chatDAO.insertMessage(currentUserId, aiMsg);
                adapter.notifyDataSetChanged();
                smoothScrollToBottom();
                finishSending();
            }

            @Override
            public void onError(String message, boolean missingApiKey) {
                if (isFinishing() || isDestroyed()) return;
                removeTypingPlaceholder();
                ChatMessage errMsg = new ChatMessage(
                        ChatMessage.TYPE_AI, message, nowTime(), true,
                        null, missingApiKey ? null : question, base64Image, imagePath
                );
                messages.add(errMsg);
                chatDAO.insertMessage(currentUserId, errMsg);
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
                    clearPendingAttachment();
                    chatDAO.clearMessagesForUser(currentUserId);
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
