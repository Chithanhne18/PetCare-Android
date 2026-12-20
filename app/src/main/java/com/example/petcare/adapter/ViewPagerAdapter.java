package com.example.petcare.adapter;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapter;

import com.example.petcare.fragment.AccountFragment;
import com.example.petcare.fragment.CareScheduleFragment;
import com.example.petcare.fragment.GuideFragment;
import com.example.petcare.fragment.PetsFragment;
import com.example.petcare.fragment.WalkWeatherFragment;

/**
 * Điều phối 5 Fragment chính cho ViewPager (Bài học 4 - DemoViewerPaperNNavigation).
 */
public class ViewPagerAdapter extends FragmentStatePagerAdapter {

    public ViewPagerAdapter(@NonNull FragmentManager fm, int behavior) {
        super(fm, behavior);
    }

    @NonNull
    @Override
    public Fragment getItem(int position) {
        switch (position) {
            case 0:
                return new PetsFragment();
            case 1:
                return new CareScheduleFragment();
            case 2:
                return new GuideFragment();
            case 3:
                return new WalkWeatherFragment();
            case 4:
                return new AccountFragment();
            default:
                return new PetsFragment();
        }
    }

    @Override
    public int getCount() {
        return 5;
    }
}
