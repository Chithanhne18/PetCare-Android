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
    public boolean animated;

    public ChatMessage(int type, String text, String time, boolean isError) {
        this.type = type;
        this.text = text;
        this.time = time;
        this.isError = isError;
        this.animated = false;
    }

    public static ChatMessage typingPlaceholder() {
        return new ChatMessage(TYPE_TYPING, "Đang suy nghĩ", "", false);
    }
}
