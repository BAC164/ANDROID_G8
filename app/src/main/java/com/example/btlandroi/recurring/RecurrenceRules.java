package com.example.btlandroi.recurring;

import com.example.btlandroi.data.entity.Recurring;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Quy tắc thuần (dễ test) tính lần phát sinh kế tiếp của giao dịch định kỳ. */
public final class RecurrenceRules {

    private RecurrenceRules() { }

    /** Ngày trong tháng của {@code millis}, dùng làm anchorDay cho quy tắc hằng tháng. */
    public static int dayOfMonth(long millis, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(millis);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    /**
     * Thời điểm phát sinh sau {@code due}, giữ nguyên giờ trong ngày.
     * Hằng tháng bám anchorDay: 31/01 → 28/02 → 31/03 (không "trôi" xuống 28 mãi).
     */
    public static long next(long due, int frequency, int anchorDay, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(due);
        switch (frequency) {
            case Recurring.DAILY:
                c.add(Calendar.DAY_OF_MONTH, 1);
                break;
            case Recurring.WEEKLY:
                c.add(Calendar.DAY_OF_MONTH, 7);
                break;
            default:
                c.set(Calendar.DAY_OF_MONTH, 1);
                c.add(Calendar.MONTH, 1);
                c.set(Calendar.DAY_OF_MONTH,
                        Math.min(Math.max(anchorDay, 1), c.getActualMaximum(Calendar.DAY_OF_MONTH)));
                break;
        }
        return c.getTimeInMillis();
    }
}
