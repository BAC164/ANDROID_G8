package com.example.btlandroi.recurring;

import static org.junit.Assert.assertEquals;

import com.example.btlandroi.data.entity.Recurring;

import org.junit.Test;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class RecurrenceRulesTest {

    private static final TimeZone TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static long at(int y, int m, int d, int h, int min) {
        Calendar c = Calendar.getInstance(TZ, Locale.ROOT);
        c.clear();
        c.set(y, m - 1, d, h, min, 0);
        return c.getTimeInMillis();
    }

    @Test public void daily_addsOneDayKeepingTime() {
        assertEquals(at(2026, 12, 10, 9, 30),
                RecurrenceRules.next(at(2026, 12, 9, 9, 30), Recurring.DAILY, 9, TZ));
    }

    @Test public void daily_crossesMonthAndYear() {
        assertEquals(at(2027, 1, 1, 8, 0),
                RecurrenceRules.next(at(2026, 12, 31, 8, 0), Recurring.DAILY, 31, TZ));
    }

    @Test public void weekly_addsSevenDays() {
        assertEquals(at(2026, 12, 16, 7, 0),
                RecurrenceRules.next(at(2026, 12, 9, 7, 0), Recurring.WEEKLY, 9, TZ));
    }

    @Test public void monthly_sameDayNextMonth() {
        assertEquals(at(2026, 2, 15, 6, 0),
                RecurrenceRules.next(at(2026, 1, 15, 6, 0), Recurring.MONTHLY, 15, TZ));
    }

    @Test public void monthly_clampsToShortMonthThenRecovers() {
        long jan31 = at(2026, 1, 31, 10, 0);
        long feb = RecurrenceRules.next(jan31, Recurring.MONTHLY, 31, TZ);
        assertEquals(at(2026, 2, 28, 10, 0), feb);
        assertEquals(at(2026, 3, 31, 10, 0), RecurrenceRules.next(feb, Recurring.MONTHLY, 31, TZ));
    }

    @Test public void monthly_leapYearFebruary() {
        assertEquals(at(2028, 2, 29, 10, 0),
                RecurrenceRules.next(at(2028, 1, 31, 10, 0), Recurring.MONTHLY, 31, TZ));
    }

    @Test public void monthly_decemberToJanuary() {
        assertEquals(at(2027, 1, 5, 12, 0),
                RecurrenceRules.next(at(2026, 12, 5, 12, 0), Recurring.MONTHLY, 5, TZ));
    }

    @Test public void dayOfMonth_readsLocalDay() {
        assertEquals(31, RecurrenceRules.dayOfMonth(at(2026, 1, 31, 23, 59), TZ));
    }
}
