package com.example.petcare.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.petcare.R;
import com.example.petcare.model.PetGuide;
import com.example.petcare.util.ImageUtils;

import java.util.List;

/**
 * Custom Adapter cho GridView nâng cao 2 cột ở Tab Cẩm nang (Bài học 3 - GridView).
 */
public class GuideAdapter extends BaseAdapter {

    private final Context context;
    private final List<PetGuide> guideList;
    private final LayoutInflater inflater;

    public GuideAdapter(Context context, List<PetGuide> guideList) {
        this.context = context;
        this.guideList = guideList;
        this.inflater = LayoutInflater.from(context);
    }

    @Override
    public int getCount() {
        return guideList == null ? 0 : guideList.size();
    }

    @Override
    public Object getItem(int position) {
        return guideList.get(position);
    }

    @Override
    public long getItemId(int position) {
        return guideList.get(position).getId();
    }

    static class ViewHolder {
        ImageView imgBreed;
        TextView tvBreedName;
        TextView tvSpecies;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_guide_grid, parent, false);
            holder = new ViewHolder();
            holder.imgBreed = convertView.findViewById(R.id.imgGuideBreed);
            holder.tvBreedName = convertView.findViewById(R.id.tvGuideBreedName);
            holder.tvSpecies = convertView.findViewById(R.id.tvGuideSpecies);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        PetGuide guide = guideList.get(position);
        holder.imgBreed.setImageResource(ImageUtils.resolveDrawableRes(context, guide.getImageRes()));
        holder.tvBreedName.setText(guide.getBreedName());
        holder.tvSpecies.setText(guide.getSpecies());
        return convertView;
    }
}
