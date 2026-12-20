package com.example.petcare.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.petcare.R;
import com.example.petcare.model.Pet;
import com.example.petcare.util.DateStatusHelper;
import com.example.petcare.util.ImageUtils;

import java.util.List;
import java.util.Locale;

/**
 * Custom Adapter cho ListView nâng cao ở Tab Thú cưng (Bài học 3 - DemoListViewNangCao).
 * Sử dụng ListView + BaseAdapter + ViewHolder đúng như giảng viên hướng dẫn.
 */
public class PetAdapter extends BaseAdapter {

    public interface OnStatusToggleListener {
        void onToggleCareStatus(Pet pet);
    }

    private final Context context;
    private List<Pet> petList;
    private final LayoutInflater inflater;
    private OnStatusToggleListener statusToggleListener;

    public PetAdapter(Context context, List<Pet> petList) {
        this.context = context;
        this.petList = petList;
        this.inflater = LayoutInflater.from(context);
    }

    public void setOnStatusToggleListener(OnStatusToggleListener listener) {
        this.statusToggleListener = listener;
    }

    public void updateData(List<Pet> newList) {
        this.petList = newList;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return petList == null ? 0 : petList.size();
    }

    @Override
    public Object getItem(int position) {
        return petList.get(position);
    }

    @Override
    public long getItemId(int position) {
        return petList.get(position).getId();
    }

    static class ViewHolder {
        ImageView imgPet;
        TextView tvName;
        TextView tvMeta;
        TextView tvTask;
        TextView tvStatus;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_pet, parent, false);
            holder = new ViewHolder();
            holder.imgPet = convertView.findViewById(R.id.imgPetAvatar);
            holder.tvName = convertView.findViewById(R.id.tvPetName);
            holder.tvMeta = convertView.findViewById(R.id.tvPetMeta);
            holder.tvTask = convertView.findViewById(R.id.tvPetTask);
            holder.tvStatus = convertView.findViewById(R.id.tvPetStatus);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        Pet pet = petList.get(position);
        ImageUtils.bindPetImage(context, holder.imgPet, pet.getImagePath());
        holder.tvName.setText(pet.getName());
        String ageText = DateStatusHelper.formatRealTimeAge(pet.getBirthDate(), pet.getAgeMonths());
        holder.tvMeta.setText(String.format(Locale.getDefault(),
                "%s · %s · %s · %.1f kg",
                pet.getSpecies(), pet.getBreed(), ageText, pet.getWeightKg()));

        String task = pet.getNextCareTask();
        holder.tvTask.setText((task == null || task.trim().isEmpty())
                ? "Chưa có ghi chú chăm sóc"
                : "Việc tiếp: " + task);

        if (pet.isCaredToday()) {
            holder.tvStatus.setText("✓ Đã chăm sóc");
            holder.tvStatus.setBackgroundResource(R.drawable.badge_green);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.success));
        } else {
            holder.tvStatus.setText("Cần chăm sóc");
            holder.tvStatus.setBackgroundResource(R.drawable.badge_amber);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.accent));
        }
        holder.tvStatus.setOnClickListener(v -> {
            if (statusToggleListener != null) {
                statusToggleListener.onToggleCareStatus(pet);
            }
        });
        return convertView;
    }
}
