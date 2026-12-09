package com.example.btlandroi.notification;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Tính thời điểm nhắc kế tiếp (T4.9). Chủ sở hữu: TV4. Hàm thuần, có unit test.
 */
public final class ReminderTime {

    private ReminderTime() { }

    /**
     * Độ trễ (ms) từ {@code now} đến lần nhắc kế tiếp lúc {@code hour:minute} theo múi giờ {@code tz}.
     * Nếu giờ đó hôm nay đã qua (hoặc đúng bằng bây giờ) thì tính sang ngày mai. Luôn > 0.
     */
    public static long initialDelayMs(long now, int hour, int minute, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis() - now;
    }

    public static long initialDelayMs(long now, int hour, int minute) {
        return initialDelayMs(now, hour, minute, TimeZone.getDefault());
    }
}
