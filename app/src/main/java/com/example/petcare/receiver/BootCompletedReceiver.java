package com.example.petcare.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.petcare.util.ScheduleAlarmHelper;

/**
 * BroadcastReceiver khôi phục toàn bộ báo thức nhắc lịch chăm sóc khi điện thoại khởi động lại.
 */
public class BootCompletedReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            ScheduleAlarmHelper.syncAllUpcomingAlarmsAllUsers(context.getApplicationContext());
        }
    }
}
