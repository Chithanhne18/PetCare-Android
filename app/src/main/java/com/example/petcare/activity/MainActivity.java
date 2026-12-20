package com.example.petcare.activity;

import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentStatePagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.example.petcare.R;
import com.example.petcare.adapter.ViewPagerAdapter;
import com.example.petcare.fragment.AccountFragment;
import com.example.petcare.fragment.CareScheduleFragment;
import com.example.petcare.fragment.PetsFragment;
import com.example.petcare.receiver.NetworkChangeReceiver;
import com.example.petcare.util.InsetsHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Màn hình chính gồm 5 Fragment điều phối qua ViewPager và BottomNavigationView.
 * Cài đặt interface OnDataChangedListener để các Fragment trao đổi cập nhật qua Activity.
 * Ghi log vòng đời (onCreate, onResume, onPause) với tag LIFECYCLE để minh họa khi vấn đáp.
 */
public class MainActivity extends AppCompatActivity implements PetsFragment.OnDataChangedListener {

    private static final String LIFECYCLE_TAG = "LIFECYCLE";

    private ViewPager viewPager;
    private BottomNavigationView bottomNavigationView;
    private NetworkChangeReceiver networkReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        InsetsHelper.applyRootInsets(this, R.id.main, true);

        Log.d(LIFECYCLE_TAG, "MainActivity: onCreate()");

        viewPager = findViewById(R.id.view_pager);
        bottomNavigationView = findViewById(R.id.bottom_navigation);

        ViewPagerAdapter adapter = new ViewPagerAdapter(
                getSupportFragmentManager(),
                FragmentStatePagerAdapter.BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT
        );
        viewPager.setAdapter(adapter);
        viewPager.setOffscreenPageLimit(4);
        viewPager.setCurrentItem(0);

        viewPager.addOnPageChangeListener(new ViewPager.OnPageChangeListener() {
            @Override public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {}

            @Override
            public void onPageSelected(int position) {
                switch (position) {
                    case 0: bottomNavigationView.getMenu().findItem(R.id.nav_pets).setChecked(true); break;
                    case 1: bottomNavigationView.getMenu().findItem(R.id.nav_schedule).setChecked(true); break;
                    case 2: bottomNavigationView.getMenu().findItem(R.id.nav_guide).setChecked(true); break;
                    case 3: bottomNavigationView.getMenu().findItem(R.id.nav_weather).setChecked(true); break;
                    case 4: bottomNavigationView.getMenu().findItem(R.id.nav_account).setChecked(true); break;
                }
            }

            @Override public void onPageScrollStateChanged(int state) {}
        });

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_pets) { viewPager.setCurrentItem(0); return true; }
            if (id == R.id.nav_schedule) { viewPager.setCurrentItem(1); return true; }
            if (id == R.id.nav_guide) { viewPager.setCurrentItem(2); return true; }
            if (id == R.id.nav_weather) { viewPager.setCurrentItem(3); return true; }
            if (id == R.id.nav_account) { viewPager.setCurrentItem(4); return true; }
            return false;
        });

        networkReceiver = new NetworkChangeReceiver();
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(networkReceiver, filter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(LIFECYCLE_TAG, "MainActivity: onResume()");
    }

    @Override
    protected void onPause() {
        super.onPause();
        Log.d(LIFECYCLE_TAG, "MainActivity: onPause()");
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            unregisterReceiver(networkReceiver);
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    public void onPetOrScheduleChanged() {
        for (Fragment f : getSupportFragmentManager().getFragments()) {
            if (f instanceof CareScheduleFragment) {
                ((CareScheduleFragment) f).refreshData();
            } else if (f instanceof AccountFragment) {
                ((AccountFragment) f).refreshStats();
            }
        }
    }
}
