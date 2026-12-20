package com.example.petcare.activity;

import android.Manifest;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentStatePagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.example.petcare.R;
import com.example.petcare.adapter.ViewPagerAdapter;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.fragment.AccountFragment;
import com.example.petcare.fragment.CareScheduleFragment;
import com.example.petcare.fragment.PetsFragment;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.receiver.NetworkChangeReceiver;
import com.example.petcare.util.InsetsHelper;
import com.example.petcare.util.ScheduleAlarmHelper;
import com.example.petcare.util.SessionManager;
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
    private ActivityResultLauncher<String> notificationPermissionLauncher;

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
                refreshVisibleTabs();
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

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        ScheduleAlarmHelper.syncAllUpcomingAlarms(this, new SessionManager(this).getUserId());
                    }
                }
        );
        ScheduleAlarmHelper.ensureChannel(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            ScheduleAlarmHelper.syncAllUpcomingAlarms(this, new SessionManager(this).getUserId());
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(networkReceiver, filter);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openScheduleFromAlarmNotification(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(LIFECYCLE_TAG, "MainActivity: onResume()");
        openScheduleFromAlarmNotification(getIntent());
    }

    private void openScheduleFromAlarmNotification(Intent intent) {
        if (intent == null) return;
        int scheduleId = intent.getIntExtra(ScheduleAlarmHelper.EXTRA_OPEN_SCHEDULE_ID, -1);
        if (scheduleId <= 0) return;
        intent.removeExtra(ScheduleAlarmHelper.EXTRA_OPEN_SCHEDULE_ID);
        if (viewPager != null) {
            viewPager.setCurrentItem(1, false);
        }
        // Nếu là lịch thật trong SQLite thì mở thẳng đúng lịch đang reo chuông
        if (scheduleId != ScheduleAlarmHelper.TEST_ALARM_ID) {
            CareSchedule target = new CareScheduleDAO(this).getScheduleById(scheduleId);
            if (target != null) {
                Intent editIntent = new Intent(this, AddEditScheduleActivity.class);
                editIntent.putExtra(AddEditScheduleActivity.EXTRA_SCHEDULE, target);
                startActivity(editIntent);
            }
        }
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
        refreshVisibleTabs();
    }

    private void refreshVisibleTabs() {
        for (Fragment f : getSupportFragmentManager().getFragments()) {
            if (f instanceof CareScheduleFragment) {
                ((CareScheduleFragment) f).refreshData();
            } else if (f instanceof AccountFragment) {
                ((AccountFragment) f).refreshStats();
            }
        }
    }
}
