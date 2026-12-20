package com.example.petcare.receiver;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.example.petcare.R;
import com.example.petcare.activity.MainActivity;
import com.example.petcare.util.ScheduleAlarmHelper;

/**
 * BroadcastReceiver nhận báo thức nhắc lịch chăm sóc thú cưng,
 * hiển thị thông báo ưu tiên cao kèm nút "Tắt chuông" và phát chuông báo thức lặp lại tối đa 25 giây.
 */
public class ScheduleAlarmReceiver extends BroadcastReceiver {

    private static final String TAG = "PetCareAlarm";
    private static final long AUTO_STOP_MS = 25_000L;
    private static final Object LOCK = new Object();
    private static MediaPlayer activePlayer;
    private static int activeScheduleId = -1;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable stopRunnable;
    private static Runnable ringingListener;

    public static void setOnRingingChangedListener(Runnable listener) {
        ringingListener = listener;
    }

    public static boolean isRinging() {
        synchronized (LOCK) {
            return activePlayer != null;
        }
    }

    public static boolean isRingingFor(int scheduleId) {
        synchronized (LOCK) {
            return activePlayer != null && activeScheduleId == scheduleId;
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        int scheduleId = intent.getIntExtra(ScheduleAlarmHelper.EXTRA_SCHEDULE_ID, ScheduleAlarmHelper.TEST_ALARM_ID);

        if (ScheduleAlarmHelper.ACTION_STOP_ALARM.equals(action)) {
            stopAlarmSound(context, scheduleId);
            return;
        }

        String title = intent.getStringExtra(ScheduleAlarmHelper.EXTRA_TITLE);
        String body = intent.getStringExtra(ScheduleAlarmHelper.EXTRA_BODY);
        triggerAlarmNow(context, scheduleId, title, body);
    }

    /**
     * Hiển thị thông báo có nút "Tắt chuông" và phát chuông ngay lập tức (không delay qua broadcast).
     */
    public static void triggerAlarmNow(Context context, int scheduleId, String title, String body) {
        if (context == null) return;
        ScheduleAlarmHelper.ensureChannel(context);

        if (title == null || title.isEmpty()) title = "Đến giờ chăm sóc thú cưng!";
        if (body == null || body.isEmpty()) body = "Chạm để mở đúng lịch đang báo thức hoặc bấm Tắt chuông.";

        // Chạm vào thông báo sẽ nhảy thẳng vào đúng lịch đang reo (KHÔNG tự tắt trước khi người dùng chọn)
        Intent openAppIntent = new Intent(context, MainActivity.class);
        openAppIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        openAppIntent.putExtra(ScheduleAlarmHelper.EXTRA_OPEN_SCHEDULE_ID, scheduleId);
        PendingIntent openAppPi = PendingIntent.getActivity(
                context,
                scheduleId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(context, ScheduleAlarmReceiver.class);
        stopIntent.setAction(ScheduleAlarmHelper.ACTION_STOP_ALARM);
        stopIntent.putExtra(ScheduleAlarmHelper.EXTRA_SCHEDULE_ID, scheduleId);
        PendingIntent stopPi = PendingIntent.getBroadcast(
                context,
                scheduleId + 100000,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, ScheduleAlarmHelper.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setVibrate(new long[]{0, 600, 300, 600, 300, 900})
                .setContentIntent(openAppPi)
                .setDeleteIntent(stopPi)
                .addAction(android.R.drawable.ic_lock_silent_mode_off, "Tắt chuông", stopPi);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(scheduleId, builder.build());
            } catch (SecurityException e) {
                Log.w(TAG, "Thiếu quyền POST_NOTIFICATIONS", e);
            }
        }

        startAlarmSound(context.getApplicationContext(), scheduleId);
    }

    public static boolean isAlarmVolumeZero(Context context) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.getStreamVolume(AudioManager.STREAM_ALARM) == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void startAlarmSound(Context appContext, int scheduleId) {
        stopAlarmSound();
        Uri alarmUri = ScheduleAlarmHelper.getAlarmSoundUri();
        if (alarmUri == null) return;
        synchronized (LOCK) {
            try {
                MediaPlayer player = new MediaPlayer();
                player.setDataSource(appContext, alarmUri);
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                player.setLooping(true);
                player.prepare();
                player.start();
                activePlayer = player;
                activeScheduleId = scheduleId;

                stopRunnable = () -> stopAlarmSound(appContext, scheduleId);
                MAIN_HANDLER.postDelayed(stopRunnable, AUTO_STOP_MS);
            } catch (Exception e) {
                Log.e(TAG, "Không phát được chuông báo thức", e);
                activePlayer = null;
                activeScheduleId = -1;
            }
        }
        notifyRingingChanged();
    }

    public static void stopAlarmSound(Context context, int scheduleId) {
        stopAlarmSound();
        if (context != null) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                if (scheduleId > 0) nm.cancel(scheduleId);
                nm.cancel(ScheduleAlarmHelper.TEST_ALARM_ID);
            }
        }
    }

    public static void stopAlarmSound() {
        synchronized (LOCK) {
            if (stopRunnable != null) {
                MAIN_HANDLER.removeCallbacks(stopRunnable);
                stopRunnable = null;
            }
            if (activePlayer != null) {
                try {
                    if (activePlayer.isPlaying()) {
                        activePlayer.stop();
                    }
                } catch (Exception ignored) {
                }
                try {
                    activePlayer.reset();
                    activePlayer.release();
                } catch (Exception ignored) {
                }
                activePlayer = null;
                activeScheduleId = -1;
            }
        }
        notifyRingingChanged();
    }

    public static int getActiveScheduleId() {
        synchronized (LOCK) {
            return activeScheduleId;
        }
    }

    private static void notifyRingingChanged() {
        Runnable l = ringingListener;
        if (l != null) {
            MAIN_HANDLER.post(l);
        }
    }
}
