package com.example.petcare.adapter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.model.ChatMessage;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.MarkdownFormatter;

import java.util.List;

/**
 * Adapter hiển thị hội thoại AI bằng ListView + BaseAdapter + ViewHolder.
 * Hỗ trợ hiển thị ảnh đính kèm của người dùng và nút Thử lại khi mất mạng/chậm.
 */
public class ChatMessageAdapter extends BaseAdapter {

    public interface OnRetryClickListener {
        void onRetry(ChatMessage errorMessage);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final List<ChatMessage> messages;
    private OnRetryClickListener retryListener;

    public ChatMessageAdapter(Context context, List<ChatMessage> messages) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.messages = messages;
    }

    public void setOnRetryClickListener(OnRetryClickListener listener) {
        this.retryListener = listener;
    }

    @Override
    public int getCount() {
        return messages.size();
    }

    @Override
    public Object getItem(int position) {
        return messages.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 3;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).type;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ChatMessage msg = messages.get(position);
        int type = msg.type;

        if (type == ChatMessage.TYPE_USER) {
            UserHolder holder;
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.item_chat_user, parent, false);
                holder = new UserHolder();
                holder.imgPhoto = convertView.findViewById(R.id.imgUserPhoto);
                holder.tvText = convertView.findViewById(R.id.tvUserMsg);
                holder.tvTime = convertView.findViewById(R.id.tvUserTime);
                convertView.setTag(holder);
            } else {
                holder = (UserHolder) convertView.getTag();
            }

            if (msg.imagePath != null && !msg.imagePath.isEmpty()) {
                holder.imgPhoto.setVisibility(View.VISIBLE);
                ImageUtils.bindPetImage(context, holder.imgPhoto, msg.imagePath);
            } else {
                holder.imgPhoto.setVisibility(View.GONE);
            }
            holder.tvText.setText(msg.text);
            holder.tvTime.setText(msg.time);
            animateIfNew(convertView, msg, true);
            return convertView;
        }

        if (type == ChatMessage.TYPE_TYPING) {
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.item_chat_typing, parent, false);
            }
            return convertView;
        }

        AiHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_chat_ai, parent, false);
            holder = new AiHolder();
            holder.tvBadge = convertView.findViewById(R.id.tvAiBadge);
            holder.tvRetry = convertView.findViewById(R.id.tvAiRetry);
            holder.tvText = convertView.findViewById(R.id.tvAiMsg);
            holder.tvTime = convertView.findViewById(R.id.tvAiTime);
            holder.tvCopy = convertView.findViewById(R.id.tvAiCopy);
            convertView.setTag(holder);
        } else {
            holder = (AiHolder) convertView.getTag();
        }

        if (msg.isError) {
            holder.tvBadge.setText("Lưu ý kết nối");
            holder.tvBadge.setTextColor(ContextCompat.getColor(context, R.color.danger));
            holder.tvText.setText(msg.text);
            boolean canRetry = msg.retryPrompt != null || msg.retryBase64Image != null;
            holder.tvRetry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
            holder.tvRetry.setOnClickListener(v -> {
                if (retryListener != null) {
                    retryListener.onRetry(msg);
                }
            });
        } else {
            holder.tvBadge.setText("PetCare AI · Chó & Mèo");
            holder.tvBadge.setTextColor(ContextCompat.getColor(context, R.color.primary));
            holder.tvRetry.setVisibility(View.GONE);
            holder.tvText.setText(MarkdownFormatter.format(msg.text));
        }
        holder.tvTime.setText(msg.time);

        holder.tvCopy.setOnClickListener(v -> {
            ClipboardManager cb = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cb != null) {
                cb.setPrimaryClip(ClipData.newPlainText("PetCare AI", msg.text));
                Toast.makeText(context, "Đã sao chép câu trả lời", Toast.LENGTH_SHORT).show();
            }
        });

        animateIfNew(convertView, msg, false);
        return convertView;
    }

    private void animateIfNew(View view, ChatMessage msg, boolean fromUser) {
        if (msg.animated) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        msg.animated = true;
        view.setAlpha(0f);
        view.setTranslationY(fromUser ? 14f : 22f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private static class UserHolder {
        ImageView imgPhoto;
        TextView tvText;
        TextView tvTime;
    }

    private static class AiHolder {
        TextView tvBadge;
        TextView tvRetry;
        TextView tvText;
        TextView tvTime;
        TextView tvCopy;
    }
}
