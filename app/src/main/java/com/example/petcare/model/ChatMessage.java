package com.example.petcare.model;

/**
 * Một tin nhắn trong màn hình Trợ lý AI chăm sóc chó mèo.
 */
public class ChatMessage {
    public static final int TYPE_USER = 0;
    public static final int TYPE_AI = 1;
    public static final int TYPE_TYPING = 2;

    public final int type;
    public final String text;
    public final String time;
    public final boolean isError;
    public final String imagePath;
    public String retryPrompt;
    public final String retryBase64Image;
    public String retryImagePath;
    public boolean animated;
    public boolean isWelcome;

    public ChatMessage(int type, String text, String time, boolean isError) {
        this(type, text, time, isError, null, null, null, null);
    }

    public ChatMessage(int type, String text, String time, boolean isError, String imagePath) {
        this(type, text, time, isError, imagePath, null, null, null);
    }

    public ChatMessage(int type, String text, String time, boolean isError,
                       String imagePath, String retryPrompt, String retryBase64Image, String retryImagePath) {
        this.type = type;
        this.text = text;
        this.time = time;
        this.isError = isError;
        this.imagePath = imagePath;
        this.retryPrompt = retryPrompt;
        this.retryBase64Image = retryBase64Image;
        this.retryImagePath = retryImagePath;
        this.animated = false;
        this.isWelcome = false;
    }

    public static ChatMessage typingPlaceholder() {
        return new ChatMessage(TYPE_TYPING, "Đang suy nghĩ", "", false);
    }
}
