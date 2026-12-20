package com.example.petcare.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.model.PetGuide;
import com.example.petcare.util.ImageUtils;
import com.example.petcare.util.InsetsHelper;

/**
 * Màn hình xem chi tiết giống chó / mèo (TableLayout + Explicit Intent).
 */
public class GuideDetailActivity extends AppCompatActivity {

    public static final String EXTRA_GUIDE = "extra_guide";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guide_detail);
        InsetsHelper.applyRootInsets(this, R.id.main, true);

        ImageButton btnBack = findViewById(R.id.btnBackGuide);
        ImageView imgBreed = findViewById(R.id.imgDetailBreed);
        TextView tvName = findViewById(R.id.tvDetailBreedName);
        TextView tvSpecies = findViewById(R.id.tvDetailSpecies);
        TextView tvDiet = findViewById(R.id.tvDetailDiet);
        TextView tvGrooming = findViewById(R.id.tvDetailGrooming);
        TextView tvIssues = findViewById(R.id.tvDetailIssues);
        Button btnAddFromGuide = findViewById(R.id.btnAddFromGuide);
        Button btnOpenWebView = findViewById(R.id.btnOpenWebView);

        btnBack.setOnClickListener(v -> finish());

        Object extra = getIntent().getSerializableExtra(EXTRA_GUIDE);
        if (!(extra instanceof PetGuide)) {
            Toast.makeText(this, "Không tìm thấy thông tin cẩm nang", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        PetGuide guide = (PetGuide) extra;
        imgBreed.setImageResource(ImageUtils.resolveDrawableRes(this, guide.getImageRes()));
        tvName.setText(guide.getBreedName());
        tvSpecies.setText(guide.getSpecies());
        tvDiet.setText(guide.getDietGuide());
        tvGrooming.setText(guide.getGroomingGuide());
        tvIssues.setText(guide.getCommonIssues());

        btnAddFromGuide.setOnClickListener(v -> {
            Intent intent = new Intent(GuideDetailActivity.this, AddEditPetActivity.class);
            intent.putExtra(AddEditPetActivity.EXTRA_PREFILL_SPECIES, guide.getSpecies());
            intent.putExtra(AddEditPetActivity.EXTRA_PREFILL_BREED, guide.getBreedName());
            startActivity(intent);
        });

        btnOpenWebView.setOnClickListener(v -> {
            Intent intent = new Intent(GuideDetailActivity.this, GuideWebViewActivity.class);
            intent.putExtra(GuideWebViewActivity.EXTRA_TITLE, guide.getBreedName());
            intent.putExtra(GuideWebViewActivity.EXTRA_URL, guide.getGuideUrl());
            startActivity(intent);
        });
    }
}
