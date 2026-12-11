package com.example.btlandroi.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Kiểm thử biên cho PeriodUtils (T3.3). Chạy bằng JUnit thường, không cần emulator.
 * Cố định múi giờ Việt Nam để kết quả không phụ thuộc máy chạy test.
 */
public class PeriodUtilsTest {

    private static final TimeZone VN = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    /** Tạo mốc thời gian theo giờ Việt Nam. month tính từ 1. */
    private static long t(int y, int m, int d, int h, int min, int s, int ms) {
        Calendar c = Calendar.getInstance(VN);
        c.clear();
        c.set(y, m - 1, d, h, min, s);
        c.set(Calendar.MILLISECOND, ms);
        return c.getTimeInMillis();
    }

    private static long t(int y, int m, int d) { return t(y, m, d, 0, 0, 0, 0); }

    private static long endOf(int y, int m, int d) { return t(y, m, d, 23, 59, 59, 999); }

    // ------------------------------------------------------------------ Tháng

    @Test public void month_lastMillisecondOfDay31_belongsToSameMonth() {
        long lastMoment = endOf(2026, 12, 31);
        Range r = PeriodUtils.of(PeriodType.MONTH, lastMoment, VN);
        assertEquals(t(2026, 12, 1), r.from);
        assertEquals(endOf(2026, 12, 31), r.to);
        assertTrue(r.contains(lastMoment));
        assertFalse(r.contains(lastMoment + 1)); // 00:00 ngày 1/1 thuộc tháng sau
    }

    @Test public void month_february_leapYear_has29Days() {
        Range r = PeriodUtils.of(PeriodType.MONTH, t(2028, 2, 10), VN);
        assertEquals(endOf(2028, 2, 29), r.to);
        assertEquals(29, PeriodUtils.daysInRange(r, VN));
    }

    @Test public void month_february_normalYear_has28Days() {
        Range r = PeriodUtils.of(PeriodType.MONTH, t(2026, 2, 10), VN);
        assertEquals(28, PeriodUtils.daysInRange(r, VN));
    }

    @Test public void month_previousOfMarch_isFebruary_notSkipped() {
        // Lỗi kinh điển: 31/3 trừ 1 tháng bằng Calendar có thể nhảy lung tung nếu không dịch từ ngày 1.
        Range march = PeriodUtils.of(PeriodType.MONTH, t(2026, 3, 31, 12, 0, 0, 0), VN);
        Range prev = PeriodUtils.previous(PeriodType.MONTH, march, VN);
        assertEquals(t(2026, 2, 1), prev.from);
        assertEquals(endOf(2026, 2, 28), prev.to);
    }

    @Test public void month_nextOfDecember_isJanuaryNextYear() {
        Range dec = PeriodUtils.of(PeriodType.MONTH, t(2026, 12, 15), VN);
        Range next = PeriodUtils.shift(PeriodType.MONTH, dec, 1, VN);
        assertEquals(t(2027, 1, 1), next.from);
        assertEquals(endOf(2027, 1, 31), next.to);
    }

    // ------------------------------------------------------------------ Tuần (bắt đầu thứ Hai)

    @Test public void week_startsOnMonday() {
        // 30/11/2026 là thứ Hai
        Range r = PeriodUtils.of(PeriodType.WEEK, t(2026, 12, 3, 9, 0, 0, 0), VN);
        assertEquals(t(2026, 11, 30), r.from);
        assertEquals(endOf(2026, 12, 6), r.to);
    }

    @Test public void week_sundayBelongsToPreviousMonday() {
        Range r = PeriodUtils.of(PeriodType.WEEK, t(2026, 12, 6, 22, 0, 0, 0), VN); // Chủ nhật
        assertEquals(t(2026, 11, 30), r.from);
    }

    @Test public void week_crossingYear() {
        // 31/12/2026 là thứ Năm → tuần từ T2 28/12/2026 tới CN 03/01/2027
        Range r = PeriodUtils.of(PeriodType.WEEK, t(2026, 12, 31), VN);
        assertEquals(t(2026, 12, 28), r.from);
        assertEquals(endOf(2027, 1, 3), r.to);
        assertEquals(7, PeriodUtils.daysInRange(r, VN));
        assertEquals("28/12/2026 – 03/01/2027", PeriodUtils.label(PeriodType.WEEK, r, VN));
    }

    // ------------------------------------------------------------------ Ngày, năm, tùy chọn

    @Test public void day_rangeIsWholeDay() {
        Range r = PeriodUtils.of(PeriodType.DAY, t(2026, 11, 30, 0, 30, 0, 0), VN);
        assertEquals(t(2026, 11, 30), r.from);
        assertEquals(endOf(2026, 11, 30), r.to);
    }

    @Test public void year_leapYear_has366Days() {
        Range r = PeriodUtils.of(PeriodType.YEAR, t(2028, 7, 1), VN);
        assertEquals(t(2028, 1, 1), r.from);
        assertEquals(endOf(2028, 12, 31), r.to);
        assertEquals(366, PeriodUtils.daysInRange(r, VN));
    }

    @Test public void custom_swapsReversedDates_andCoversWholeDays() {
        Range r = PeriodUtils.custom(t(2026, 11, 20, 15, 0, 0, 0), t(2026, 11, 10, 8, 0, 0, 0), VN);
        assertEquals(t(2026, 11, 10), r.from);
        assertEquals(endOf(2026, 11, 20), r.to);
        assertEquals(11, PeriodUtils.daysInRange(r, VN));
    }

    @Test public void custom_previous_keepsLength() {
        Range r = PeriodUtils.custom(t(2026, 11, 10), t(2026, 11, 20), VN);   // 11 ngày
        Range prev = PeriodUtils.previous(PeriodType.CUSTOM, r, VN);
        assertEquals(t(2026, 10, 30), prev.from);
        assertEquals(endOf(2026, 11, 9), prev.to);
        assertEquals(11, PeriodUtils.daysInRange(prev, VN));
    }

    @Test public void elapsedDays_currentMonth_countsUntilToday() {
        Range nov = PeriodUtils.of(PeriodType.MONTH, t(2026, 11, 1), VN);
        assertEquals(15, PeriodUtils.elapsedDays(nov, t(2026, 11, 15, 10, 0, 0, 0), VN));
        assertEquals(30, PeriodUtils.elapsedDays(nov, t(2026, 12, 5), VN));
        assertEquals(0, PeriodUtils.elapsedDays(nov, t(2026, 10, 5), VN));
    }

    // ------------------------------------------------------------------ Ô thời gian cho biểu đồ

    @Test public void bucketKeys_byDay_coversWholeWeekAcrossYear() {
        Range r = PeriodUtils.of(PeriodType.WEEK, t(2026, 12, 31), VN);
        List<String> keys = PeriodUtils.bucketKeys(r, false, VN);
        assertEquals(Arrays.asList("2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31",
                "2027-01-01", "2027-01-02", "2027-01-03"), keys);
    }

    @Test public void bucketKeys_byMonth_year_has12Keys() {
        Range r = PeriodUtils.of(PeriodType.YEAR, t(2026, 5, 5), VN);
        List<String> keys = PeriodUtils.bucketKeys(r, true, VN);
        assertEquals(12, keys.size());
        assertEquals("2026-01", keys.get(0));
        assertEquals("2026-12", keys.get(11));
    }

    @Test public void groupByMonth_rules() {
        assertTrue(PeriodUtils.groupByMonth(PeriodType.YEAR, PeriodUtils.of(PeriodType.YEAR, t(2026, 1, 1), VN), VN));
        assertFalse(PeriodUtils.groupByMonth(PeriodType.MONTH, PeriodUtils.of(PeriodType.MONTH, t(2026, 1, 1), VN), VN));
        Range long90 = PeriodUtils.custom(t(2026, 1, 1), t(2026, 3, 31), VN);
        assertTrue(PeriodUtils.groupByMonth(PeriodType.CUSTOM, long90, VN));
    }

    @Test public void labels() {
        assertEquals("Tháng 11/2026", PeriodUtils.label(PeriodType.MONTH, PeriodUtils.of(PeriodType.MONTH, t(2026, 11, 5), VN), VN));
        assertEquals("Năm 2026", PeriodUtils.label(PeriodType.YEAR, PeriodUtils.of(PeriodType.YEAR, t(2026, 11, 5), VN), VN));
        assertEquals("30/11/2026", PeriodUtils.label(PeriodType.DAY, PeriodUtils.of(PeriodType.DAY, t(2026, 11, 30), VN), VN));
        assertEquals("T11", PeriodUtils.shortLabel("2026-11"));
        // Mẫu tiếng Anh lấy từ values-en
        assertEquals("Month 11/2026", PeriodUtils.label(PeriodType.MONTH,
                PeriodUtils.of(PeriodType.MONTH, t(2026, 11, 5), VN), VN, "Month %1$d/%2$d", "Year %1$d"));
        assertEquals("Year 2026", PeriodUtils.label(PeriodType.YEAR,
                PeriodUtils.of(PeriodType.YEAR, t(2026, 11, 5), VN), VN, "Month %1$d/%2$d", "Year %1$d"));
        assertEquals("11/26", PeriodUtils.shortLabel("2026-11", "%1$d/%2$02d"));
        assertEquals("01/07", PeriodUtils.shortLabel("2007-01", "%1$02d/%2$02d"));
        assertEquals("05/11", PeriodUtils.shortLabel("2026-11-05"));
        assertEquals("30/11/2026 14:05", PeriodUtils.formatDateTime(t(2026, 11, 30, 14, 5, 0, 0), VN));
    }

    // ------------------------------------------------------------------ Chuyển đổi với MaterialDatePicker

    @Test public void datePickerUtc_roundTrip_keepsCalendarDate() {
        long localMidnight = t(2026, 11, 30);
        long utc = PeriodUtils.localDateToUtc(localMidnight, VN);
        assertEquals(localMidnight, PeriodUtils.utcDateToLocal(utc, VN));
        // Kiểm tra cả múi giờ âm, nơi lỗi lệch một ngày dễ xảy ra nhất
        TimeZone ny = TimeZone.getTimeZone("America/New_York");
        Calendar c = Calendar.getInstance(ny);
        c.clear();
        c.set(2026, Calendar.NOVEMBER, 30);
        long nyMidnight = c.getTimeInMillis();
        assertEquals(nyMidnight, PeriodUtils.utcDateToLocal(PeriodUtils.localDateToUtc(nyMidnight, ny), ny));
    }
}
