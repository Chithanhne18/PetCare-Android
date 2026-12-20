package com.example.petcare.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.petcare.R;
import com.example.petcare.activity.AiChatActivity;
import com.example.petcare.activity.GuideDetailActivity;
import com.example.petcare.adapter.GuideAdapter;
import com.example.petcare.database.PetDAO;
import com.example.petcare.model.PetGuide;

import java.util.List;

/**
 * Tab 3: Cẩm nang 13 giống chó mèo (6 chó, 7 mèo) bằng GridView nâng cao 2 cột.
 */
public class GuideFragment extends Fragment {

    private List<PetGuide> guideList;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guide, container, false);
        GridView gvGuides = view.findViewById(R.id.gvGuides);
        Button btnOpenAi = view.findViewById(R.id.btnOpenAiFromGuide);
        btnOpenAi.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AiChatActivity.class)));

        PetDAO petDAO = new PetDAO(requireContext());
        guideList = petDAO.getAllGuides();
        gvGuides.setAdapter(new GuideAdapter(requireContext(), guideList));

        gvGuides.setOnItemClickListener((parent, itemView, position, id) -> {
            PetGuide guide = guideList.get(position);
            Intent intent = new Intent(requireContext(), GuideDetailActivity.class);
            intent.putExtra(GuideDetailActivity.EXTRA_GUIDE, guide);
            startActivity(intent);
        });

        return view;
    }
}
