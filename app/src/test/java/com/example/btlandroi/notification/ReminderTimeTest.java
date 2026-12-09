package com.example.btlandroi.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** Kiểm thử tính độ trễ nhắc nhở (T4.9). */
public class ReminderTimeTest {

    private static final TimeZone VN = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    private static long at(int y, int mo, int d, int h, int mi, int s) {
        Calendar c = Calendar.getInstance(VN);
        c.clear();
        c.set(y, mo - 1, d, h, mi, s);
        return c.getTimeInMillis();
    }

    @Test
    public void laterToday_delayIsTheGap() {
        long now = at(2026, 12, 9, 10, 0, 0);
        assertEquals(10 * HOUR, ReminderTime.initialDelayMs(now, 20, 0, VN));
    }

    @Test
    public void threeMinutesAhead() {
        long now = at(2026, 12, 9, 10, 0, 0);
        assertEquals(3 * MIN, ReminderTime.initialDelayMs(now, 10, 3, VN));
    }

    @Test
    public void alreadyPassedToday_goesToTomorrow() {
        long now = at(2026, 12, 9, 21, 0, 0);
        assertEquals(23 * HOUR, ReminderTime.initialDelayMs(now, 20, 0, VN));
    }

    @Test
    public void exactlyNow_goesToTomorrow_neverZero() {
        long now = at(2026, 12, 9, 20, 0, 0);
        assertEquals(DAY, ReminderTime.initialDelayMs(now, 20, 0, VN));
    }

    @Test
    public void secondsAreIgnored_soJustPastTheMinuteIsTomorrow() {
        long now = at(2026, 12, 9, 20, 0, 30);          // 20:00:30, giờ nhắc 20:00
        assertEquals(DAY - 30_000L, ReminderTime.initialDelayMs(now, 20, 0, VN));
    }

    @Test
    public void midnightAndEndOfMonth() {
        long now = at(2026, 12, 31, 23, 59, 0);
        assertEquals(MIN, ReminderTime.initialDelayMs(now, 0, 0, VN));       // sang ngày 1/1
        assertTrue(ReminderTime.initialDelayMs(now, 23, 59, VN) > 0);
    }

    @Test
    public void delayIsAlwaysWithinOneDay() {
        long now = at(2026, 2, 28, 13, 37, 12);
        for (int h = 0; h < 24; h++) {
            long d = ReminderTime.initialDelayMs(now, h, 15, VN);
            assertTrue(d > 0 && d <= DAY);
        }
    }
}
