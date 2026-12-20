package com.example.petcare.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Hỗ trợ phân loại trạng thái lịch chăm sóc, chặn ngày/giờ quá khứ
 * và tính tuổi thú cưng theo thời gian thực (ngày / tháng / năm) từ birth_date.
 */
public class DateStatusHelper {

    public static final int STATUS_OVERDUE = 0;
    public static final int STATUS_TODAY = 1;
    public static final int STATUS_UPCOMING = 2;
    public static final int STATUS_DONE = 3;

    public static int getStatusCode(String dueDateStr, boolean isDone) {
        return getStatusCode(dueDateStr, "23:59", isDone);
    }

    public static int getStatusCode(String dueDateStr, String dueTimeStr, boolean isDone) {
        if (isDone) {
            return STATUS_DONE;
        }
        if (isDateTimeInPast(dueDateStr, dueTimeStr)) {
            return STATUS_OVERDUE;
        }
        long dueDay = startOfDayMillis(parseDateMillis(dueDateStr));
        long today = startOfDayMillis(System.currentTimeMillis());
        if (dueDay == today) {
            return STATUS_TODAY;
        }
        return STATUS_UPCOMING;
    }

    public static int getSortPriority(String dueDateStr, boolean isDone) {
        return getStatusCode(dueDateStr, isDone);
    }

    public static int getSortPriority(String dueDateStr, String dueTimeStr, boolean isDone) {
        return getStatusCode(dueDateStr, dueTimeStr, isDone);
    }

    public static String getStatusLabel(String dueDateStr, boolean isDone) {
        return getStatusLabel(dueDateStr, "23:59", isDone);
    }

    public static String getStatusLabel(String dueDateStr, String dueTimeStr, boolean isDone) {
        int code = getStatusCode(dueDateStr, dueTimeStr, isDone);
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
        return formatDate(System.currentTimeMillis());
    }

    public static String formatDate(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(millis));
    }

    public static long todayStartMillis() {
        return startOfDayMillis(System.currentTimeMillis());
    }

    public static boolean isPastDate(String dateStr) {
        return startOfDayMillis(parseDateMillis(dateStr)) < todayStartMillis();
    }

    public static boolean isDateTimeInPast(String dateStr, String timeStr) {
        long dueDay = startOfDayMillis(parseDateMillis(dateStr));
        long today = todayStartMillis();
        if (dueDay < today) {
            return true;
        }
        if (dueDay > today) {
            return false;
        }
        int hour = 0;
        int minute = 0;
        if (timeStr != null && timeStr.contains(":")) {
            try {
                String[] parts = timeStr.trim().split(":");
                hour = Integer.parseInt(parts[0]);
                minute = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        Calendar now = Calendar.getInstance();
        int nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int selectedMinutes = hour * 60 + minute;
        return selectedMinutes < nowMinutes;
    }

    /**
     * Tính ngày sinh ngược từ số tuổi và đơn vị: 0 = Ngày, 1 = Tháng, 2 = Năm.
     */
    public static String birthDateFromAge(int value, int unit) {
        int safeVal = Math.max(0, value);
        Calendar cal = Calendar.getInstance();
        if (unit == 0) {
            cal.add(Calendar.DAY_OF_YEAR, -safeVal);
        } else if (unit == 1) {
            cal.add(Calendar.MONTH, -safeVal);
        } else {
            cal.add(Calendar.YEAR, -safeVal);
        }
        return formatDate(cal.getTimeInMillis());
    }

    /**
     * Tính số tháng tuổi tương đối từ ngày sinh (phục vụ tương thích cột age_months).
     */
    public static int monthsFromBirthDate(String birthDateStr) {
        if (birthDateStr == null || birthDateStr.trim().isEmpty()) {
            return 0;
        }
        Calendar birth = Calendar.getInstance();
        birth.setTimeInMillis(parseDateMillis(birthDateStr));
        Calendar now = Calendar.getInstance();
        if (birth.after(now)) return 0;

        int years = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR);
        int months = now.get(Calendar.MONTH) - birth.get(Calendar.MONTH);
        int total = years * 12 + months;
        if (now.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH)) {
            total--;
        }
        return Math.max(0, total);
    }

    /**
     * Định dạng tuổi theo thời gian thực (ngày / tháng / năm) tự động tăng mỗi ngày.
     */
    public static String formatRealTimeAge(String birthDateStr, int fallbackMonths) {
        if (birthDateStr == null || birthDateStr.trim().isEmpty()) {
            int m = Math.max(0, fallbackMonths);
            if (m >= 12) {
                int y = m / 12;
                int remM = m % 12;
                return remM == 0 ? y + " năm" : y + " năm " + remM + " tháng";
            }
            return m + " tháng";
        }
        Calendar birth = Calendar.getInstance();
        birth.setTimeInMillis(startOfDayMillis(parseDateMillis(birthDateStr)));
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(startOfDayMillis(System.currentTimeMillis()));

        if (birth.after(now)) {
            return "0 ngày";
        }

        int years = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR);
        int months = now.get(Calendar.MONTH) - birth.get(Calendar.MONTH);
        int days = now.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH);

        if (days < 0) {
            months--;
            Calendar prevMonth = (Calendar) now.clone();
            prevMonth.add(Calendar.MONTH, -1);
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH);
        }
        if (months < 0) {
            years--;
            months += 12;
        }

        if (years >= 1) {
            return months > 0 ? years + " năm " + months + " tháng" : years + " năm";
        }
        if (months >= 1) {
            return days > 0 ? months + " tháng " + days + " ngày" : months + " tháng";
        }
        return days + " ngày";
    }

    public static long parseDateMillis(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return System.currentTimeMillis();
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            sdf.setLenient(false);
            Date date = sdf.parse(dateStr.trim());
            return date != null ? date.getTime() : System.currentTimeMillis();
        } catch (ParseException e) {
            return System.currentTimeMillis();
        }
    }

    public static long startOfDayMillis(long timeMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timeMillis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
