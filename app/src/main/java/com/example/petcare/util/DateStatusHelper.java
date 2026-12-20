package com.example.petcare.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Hỗ trợ phân loại trạng thái lịch chăm sóc: Quá hạn, Hôm nay, Sắp tới, Đã hoàn thành.
 */
public class DateStatusHelper {

    public static final int STATUS_OVERDUE = 0;
    public static final int STATUS_TODAY = 1;
    public static final int STATUS_UPCOMING = 2;
    public static final int STATUS_DONE = 3;

    public static int getStatusCode(String dueDateStr, boolean isDone) {
        if (isDone) {
            return STATUS_DONE;
        }
        long dueDay = startOfDayMillis(parseDateMillis(dueDateStr));
        long today = startOfDayMillis(System.currentTimeMillis());
        if (dueDay < today) {
            return STATUS_OVERDUE;
        } else if (dueDay == today) {
            return STATUS_TODAY;
        } else {
            return STATUS_UPCOMING;
        }
    }

    public static int getSortPriority(String dueDateStr, boolean isDone) {
        return getStatusCode(dueDateStr, isDone);
    }

    public static String getStatusLabel(String dueDateStr, boolean isDone) {
        int code = getStatusCode(dueDateStr, isDone);
        switch (code) {
            case STATUS_OVERDUE:
                return "Quá hạn";
            case STATUS_TODAY:
                return "Hôm nay";
            case STATUS_DONE:
                return "Đã xong";
            default:
                return "Sắp tới";
        }
    }

    public static String todayFormatted() {
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date());
    }

    public static long parseDateMillis(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return System.currentTimeMillis();
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date date = sdf.parse(dateStr.trim());
            return date != null ? date.getTime() : System.currentTimeMillis();
        } catch (ParseException e) {
            return System.currentTimeMillis();
        }
    }

    private static long startOfDayMillis(long timeMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timeMillis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
