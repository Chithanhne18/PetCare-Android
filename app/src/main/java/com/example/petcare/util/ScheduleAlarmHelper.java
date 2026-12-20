package com.example.petcare.util;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.example.petcare.activity.MainActivity;
import com.example.petcare.database.CareScheduleDAO;
import com.example.petcare.model.CareSchedule;
import com.example.petcare.receiver.ScheduleAlarmReceiver;

import java.util.Calendar;
import java.util.List;

/**
 * Tiện ích đặt và hủy thông báo nhắc lịch chăm sóc có chuông báo thức thật (AlarmManager + NotificationChannel).
 */
public class ScheduleAlarmHelper {

    public static final String CHANNEL_ID = "petcare_schedule_alarm_v1";
    public static final String ACTION_TRIGGER_ALARM = "com.example.petcare.ACTION_TRIGGER_ALARM";
    public static final String ACTION_STOP_ALARM = "com.example.petcare.ACTION_STOP_ALARM";

    public static final String EXTRA_SCHEDULE_ID = "extra_schedule_id";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_BODY = "extra_body";
    public static final String EXTRA_OPEN_SCHEDULE_ID = "extra_open_schedule_id";
    public static final int TEST_ALARM_ID = 99999;

    public static Uri getAlarmSoundUri() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) {
            uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        }
        if (uri == null) {
            uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        }
        return uri;
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Báo thức lịch chăm sóc thú cưng",
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("Phát chuông báo thức và rung khi đến giờ chăm sóc hoặc tiêm phòng");
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 900});
        channel.enableLights(true);
        channel.setBypassDnd(true);

        // Để MediaPlayer trong ScheduleAlarmReceiver phát duy nhất 1 luồng chuông báo thức lặp lại
        // tránh bị chồng 2 tiếng chuông và giúp nút "Tắt chuông" dừng âm thanh ngay lập tức.
        channel.setSound(null, null);
        manager.createNotificationChannel(channel);
    }

    public static void scheduleAlarm(Context context, CareSchedule schedule) {
        if (schedule == null || schedule.getId() <= 0) return;
        if (schedule.isDone()) {
            cancelAlarm(context, schedule.getId());
            return;
        }
        long triggerMillis = parseDateTimeMillis(schedule.getDueDate(), schedule.getDueTime());
        if (triggerMillis <= System.currentTimeMillis() + 1000L) {
            return;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        ensureChannel(context);
        PendingIntent pendingIntent = buildTriggerPendingIntent(
                context,
                schedule.getId(),
                "Đến giờ: " + schedule.getTitle(),
                schedule.getPetName() + " · " + schedule.getCategory() + " lúc " + schedule.getDueTime()
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    Intent showIntent = new Intent(context, MainActivity.class);
                    PendingIntent showPi = PendingIntent.getActivity(
                            context, 0, showIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    alarmManager.setAlarmClock(
                            new AlarmManager.AlarmClockInfo(triggerMillis, showPi),
                            pendingIntent
                    );
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
            }
        } catch (SecurityException e) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
        }
    }

    public static void cancelAlarm(Context context, int scheduleId) {
        if (scheduleId <= 0) return;
        // Dừng ngay tiếng chuông đang phát nếu lịch vừa hoàn thành/xóa đang đổ chuông
        if (ScheduleAlarmReceiver.isRinging()) {
            int activeId = ScheduleAlarmReceiver.getActiveScheduleId();
            if (activeId == scheduleId || activeId == TEST_ALARM_ID) {
                ScheduleAlarmReceiver.stopAlarmSound(context, activeId);
            } else {
                ScheduleAlarmReceiver.stopAlarmSound();
            }
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            PendingIntent pi = buildTriggerPendingIntent(context, scheduleId, "", "");
            alarmManager.cancel(pi);
            pi.cancel();
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(scheduleId);
        }
    }

    public static void stopActiveAlarm(Context context) {
        int activeId = ScheduleAlarmReceiver.getActiveScheduleId();
        ScheduleAlarmReceiver.stopAlarmSound(context, activeId > 0 ? activeId : TEST_ALARM_ID);
    }

    public static void cancelAlarmsForPet(Context context, int userId, int petId) {
        CareScheduleDAO dao = new CareScheduleDAO(context);
        List<CareSchedule> list = dao.getSchedules(userId, CareScheduleDAO.FILTER_ALL);
        for (CareSchedule s : list) {
            if (s.getPetId() == petId) {
                cancelAlarm(context, s.getId());
            }
        }
    }

    public static boolean canPostNotifications(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void syncAllUpcomingAlarms(Context context, int userId) {
        if (userId <= 0) return;
        ensureChannel(context);
        CareScheduleDAO dao = new CareScheduleDAO(context);
        List<CareSchedule> list = dao.getSchedules(userId, CareScheduleDAO.FILTER_ALL);
        for (CareSchedule s : list) {
            if (!s.isDone()) {
                scheduleAlarm(context, s);
            }
        }
    }

    public static void syncAllUpcomingAlarmsAllUsers(Context context) {
        ensureChannel(context);
        CareScheduleDAO dao = new CareScheduleDAO(context);
        List<CareSchedule> list = dao.getAllOpenSchedulesAllUsers();
        for (CareSchedule s : list) {
            scheduleAlarm(context, s);
        }
    }

    public static boolean canScheduleExactAlarms(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    public static void testAlarmNow(Context context) {
        // Gọi trực tiếp để chuông kêu tức thì (0ms), không bị trễ qua hàng đợi broadcast
        ScheduleAlarmReceiver.triggerAlarmNow(
                context,
                TEST_ALARM_ID,
                "Báo thức thử nghiệm - PetCare",
                "Chạm để mở Tab Lịch chăm hoặc bấm \"Tắt chuông\" để dừng."
        );
    }

    public static long parseDateTimeMillis(String dateStr, String timeStr) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(DateStatusHelper.parseDateMillis(dateStr));
        int hour = 9;
        int minute = 0;
        if (timeStr != null && timeStr.contains(":")) {
            try {
                String[] parts = timeStr.trim().split(":");
                hour = Integer.parseInt(parts[0]);
                minute = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private static PendingIntent buildTriggerPendingIntent(Context context, int scheduleId, String title, String body) {
        Intent intent = new Intent(context, ScheduleAlarmReceiver.class);
        intent.setAction(ACTION_TRIGGER_ALARM);
        intent.putExtra(EXTRA_SCHEDULE_ID, scheduleId);
        intent.putExtra(EXTRA_TITLE, title);
        intent.putExtra(EXTRA_BODY, body);
        return PendingIntent.getBroadcast(
                context,
                scheduleId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
