package com.example.petcare.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.util.DateStatusHelper;

import java.util.List;

/**
 * Custom Adapter cho ListView nâng cao ở Tab Lịch chăm sóc và Sổ tiêm chủng.
 */
public class CareScheduleAdapter extends BaseAdapter {

    public interface OnScheduleActionListener {
        void onToggleDone(CareSchedule schedule, boolean isDone);
        void onResolveOverdue(CareSchedule schedule);
    }

    private final Context context;
    private List<CareSchedule> schedules;
    private final LayoutInflater inflater;
    private final OnScheduleActionListener listener;

    public CareScheduleAdapter(Context context, List<CareSchedule> schedules, OnScheduleActionListener listener) {
        this.context = context;
        this.schedules = schedules;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    public void updateData(List<CareSchedule> newList) {
        this.schedules = newList;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return schedules == null ? 0 : schedules.size();
    }

    @Override
    public Object getItem(int position) {
        return schedules.get(position);
    }

    @Override
    public long getItemId(int position) {
        return schedules.get(position).getId();
    }

    static class ViewHolder {
        TextView tvTitle;
        TextView tvMeta;
        TextView tvStatus;
        TextView tvNote;
        TextView tvImportant;
        Switch swDone;
        TextView btnResolve;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_schedule, parent, false);
            holder = new ViewHolder();
            holder.tvTitle = convertView.findViewById(R.id.tvSchTitle);
            holder.tvMeta = convertView.findViewById(R.id.tvSchMeta);
            holder.tvStatus = convertView.findViewById(R.id.tvSchStatus);
            holder.tvNote = convertView.findViewById(R.id.tvSchNote);
            holder.tvImportant = convertView.findViewById(R.id.tvSchImportant);
            holder.swDone = convertView.findViewById(R.id.swSchDone);
            holder.btnResolve = convertView.findViewById(R.id.btnSchResolve);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        CareSchedule item = schedules.get(position);
        holder.tvTitle.setText(item.getTitle());
        String repeatLabel = item.getRepeatLabel();
        String meta = item.getPetName() + " · " + item.getCategory() + " · " + item.getDueDate() + " " + item.getDueTime();
        if (!repeatLabel.isEmpty()) {
            meta += " · Lặp " + repeatLabel.toLowerCase(java.util.Locale.ROOT);
        }
        holder.tvMeta.setText(meta);

        if (item.getNote() == null || item.getNote().trim().isEmpty()) {
            holder.tvNote.setVisibility(View.GONE);
        } else {
            holder.tvNote.setVisibility(View.VISIBLE);
            holder.tvNote.setText(item.getNote());
        }

        holder.tvImportant.setVisibility(item.isImportant() ? View.VISIBLE : View.GONE);

        int code = DateStatusHelper.getStatusCode(item.getDueDate(), item.getDueTime(), item.isDone());
        holder.tvStatus.setText(DateStatusHelper.getStatusLabel(item.getDueDate(), item.getDueTime(), item.isDone()));
        if (code == DateStatusHelper.STATUS_OVERDUE) {
            holder.tvStatus.setBackgroundResource(R.drawable.badge_red);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.danger));
        } else if (code == DateStatusHelper.STATUS_TODAY) {
            holder.tvStatus.setBackgroundResource(R.drawable.badge_amber);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.accent));
        } else if (code == DateStatusHelper.STATUS_DONE) {
            holder.tvStatus.setBackgroundResource(R.drawable.badge_green);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.success));
        } else {
            holder.tvStatus.setBackgroundResource(R.drawable.badge_teal);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.primary));
        }

        // Lịch quá hạn không cho gạt thẳng sang Hoàn thành, thay bằng nút Xử lý (Dời lịch / Xóa)
        holder.swDone.setOnCheckedChangeListener(null);
        holder.btnResolve.setOnClickListener(null);
        if (code == DateStatusHelper.STATUS_OVERDUE) {
            holder.swDone.setVisibility(View.GONE);
            holder.btnResolve.setVisibility(View.VISIBLE);
            holder.btnResolve.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onResolveOverdue(item);
                }
            });
        } else {
            holder.btnResolve.setVisibility(View.GONE);
            holder.swDone.setVisibility(View.VISIBLE);
            holder.swDone.setChecked(item.isDone());
            holder.swDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (listener != null) {
                    listener.onToggleDone(item, isChecked);
                }
            });
        }

        return convertView;
    }
}
