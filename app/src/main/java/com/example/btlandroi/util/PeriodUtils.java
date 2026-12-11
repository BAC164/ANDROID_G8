package com.example.btlandroi.util;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Tính khoảng thời gian (ngày, tuần, tháng, năm, tùy chọn) theo GIỜ ĐỊA PHƯƠNG.
 * Chủ sở hữu: TV3. Dùng chung cho Dashboard, Thống kê và Tìm kiếm.
 *
 * Quy ước:
 *  - Khoảng là [from, to] ĐÓNG: from = 00:00:00.000 ngày đầu, to = 23:59:59.999 ngày cuối.
 *    Khớp với "t.date BETWEEN :from AND :to" trong StatsDao.
 *  - Tuần bắt đầu từ THỨ HAI (thói quen ở Việt Nam), không phụ thuộc Locale của máy.
 *  - Dùng java.util.Calendar vì minSdk 24 (java.time cần API 26 hoặc bật desugaring).
 *  - Lớp thuần Java, không phụ thuộc Android, nên test được bằng JUnit thường.
 *  - Mọi hàm đều có bản nhận TimeZone để test ổn định; bản không có dùng TimeZone.getDefault().
 */
public final class PeriodUtils {

    public enum PeriodType { DAY, WEEK, MONTH, YEAR, CUSTOM }

    /** Khoảng thời gian đóng [from, to], đơn vị epoch milliseconds. Bất biến. */
    public static final class Range {
        public final long from;
        public final long to;

        public Range(long from, long to) {
            if (to < from) throw new IllegalArgumentException("to < from");
            this.from = from;
            this.to = to;
        }

        public boolean contains(long t) { return t >= from && t <= to; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Range)) return false;
            Range r = (Range) o;
            return r.from == from && r.to == to;
        }

        @Override public int hashCode() { return Long.hashCode(from) * 31 + Long.hashCode(to); }

        @Override public String toString() { return "Range[" + from + ", " + to + "]"; }
    }

    private PeriodUtils() { }

    // ------------------------------------------------------------------ Mốc đầu/cuối

    private static Calendar cal(long t, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(t);
        return c;
    }

    private static void clearTime(Calendar c) {
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
    }

    public static long startOfDay(long t, TimeZone tz) {
        Calendar c = cal(t, tz);
        clearTime(c);
        return c.getTimeInMillis();
    }

    public static long endOfDay(long t, TimeZone tz) {
        Calendar c = cal(startOfDay(t, tz), tz);
        c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis() - 1;
    }

    /** Thứ Hai đầu tuần chứa t, lúc 00:00. */
    public static long startOfWeek(long t, TimeZone tz) {
        Calendar c = cal(startOfDay(t, tz), tz);
        int dow = c.get(Calendar.DAY_OF_WEEK);      // CN = 1, T2 = 2, ..., T7 = 7
        int daysSinceMonday = (dow + 5) % 7;        // T2 -> 0, ..., CN -> 6
        c.add(Calendar.DAY_OF_MONTH, -daysSinceMonday);
        return c.getTimeInMillis();
    }

    public static long startOfMonth(long t, TimeZone tz) {
        Calendar c = cal(t, tz);
        c.set(Calendar.DAY_OF_MONTH, 1);
        clearTime(c);
        return c.getTimeInMillis();
    }

    public static long startOfYear(long t, TimeZone tz) {
        Calendar c = cal(t, tz);
        c.set(Calendar.DAY_OF_YEAR, 1);
        clearTime(c);
        return c.getTimeInMillis();
    }

    // ------------------------------------------------------------------ Khoảng theo loại kỳ

    /** Khoảng của kỳ {@code type} chứa thời điểm {@code anchor}. Không dùng cho CUSTOM. */
    public static Range of(PeriodType type, long anchor, TimeZone tz) {
        Calendar c;
        switch (type) {
            case DAY:
                return new Range(startOfDay(anchor, tz), endOfDay(anchor, tz));
            case WEEK:
                c = cal(startOfWeek(anchor, tz), tz);
                long ws = c.getTimeInMillis();
                c.add(Calendar.DAY_OF_MONTH, 7);
                return new Range(ws, c.getTimeInMillis() - 1);
            case MONTH:
                c = cal(startOfMonth(anchor, tz), tz);
                long ms = c.getTimeInMillis();
                c.add(Calendar.MONTH, 1);
                return new Range(ms, c.getTimeInMillis() - 1);
            case YEAR:
                c = cal(startOfYear(anchor, tz), tz);
                long ys = c.getTimeInMillis();
                c.add(Calendar.YEAR, 1);
                return new Range(ys, c.getTimeInMillis() - 1);
            default:
                throw new IllegalArgumentException("Dùng custom() cho kỳ tùy chọn");
        }
    }

    public static Range of(PeriodType type, long anchor) {
        return of(type, anchor, TimeZone.getDefault());
    }

    /** Khoảng tùy chọn từ đầu ngày chứa {@code fromDay} tới cuối ngày chứa {@code toDay}. */
    public static Range custom(long fromDay, long toDay, TimeZone tz) {
        long a = Math.min(fromDay, toDay), b = Math.max(fromDay, toDay);
        return new Range(startOfDay(a, tz), endOfDay(b, tz));
    }

    public static Range custom(long fromDay, long toDay) {
        return custom(fromDay, toDay, TimeZone.getDefault());
    }

    /**
     * Dịch kỳ đi {@code delta} đơn vị (−1 = kỳ trước, +1 = kỳ sau).
     * Luôn dịch từ r.from (ngày 1 của tháng), nên không gặp lỗi "31/3 lùi 1 tháng".
     * Với CUSTOM: dịch đúng bằng số ngày của khoảng, giữ nguyên độ dài.
     */
    public static Range shift(PeriodType type, Range r, int delta, TimeZone tz) {
        Calendar c = cal(r.from, tz);
        switch (type) {
            case DAY:   c.add(Calendar.DAY_OF_MONTH, delta);     break;
            case WEEK:  c.add(Calendar.DAY_OF_MONTH, 7 * delta); break;
            case MONTH: c.add(Calendar.MONTH, delta);            break;
            case YEAR:  c.add(Calendar.YEAR, delta);             break;
            case CUSTOM: {
                int days = daysInRange(r, tz);
                c.add(Calendar.DAY_OF_MONTH, days * delta);
                long start = c.getTimeInMillis();
                c.add(Calendar.DAY_OF_MONTH, days - 1);
                return new Range(start, endOfDay(c.getTimeInMillis(), tz));
            }
        }
        return of(type, c.getTimeInMillis(), tz);
    }

    public static Range shift(PeriodType type, Range r, int delta) {
        return shift(type, r, delta, TimeZone.getDefault());
    }

    public static Range previous(PeriodType type, Range r, TimeZone tz) { return shift(type, r, -1, tz); }

    public static Range previous(PeriodType type, Range r) { return shift(type, r, -1); }

    /** Số ngày lịch trong khoảng (tính cả hai đầu). Không chia mili-giây để tránh lệch khi có DST. */
    public static int daysInRange(Range r, TimeZone tz) {
        Calendar c = cal(startOfDay(r.from, tz), tz);
        long last = startOfDay(r.to, tz);
        int n = 0;
        while (c.getTimeInMillis() <= last) {
            n++;
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        return n;
    }

    public static int daysInRange(Range r) { return daysInRange(r, TimeZone.getDefault()); }

    /**
     * Số ngày đã trôi qua của kỳ tính tới {@code now} (dùng để tính trung bình chi/ngày):
     * kỳ đã qua → cả kỳ; kỳ đang diễn ra → từ đầu kỳ tới hôm nay; kỳ tương lai → 0.
     */
    public static int elapsedDays(Range r, long now, TimeZone tz) {
        if (now < r.from) return 0;
        if (now > r.to) return daysInRange(r, tz);
        return daysInRange(new Range(r.from, endOfDay(now, tz)), tz);
    }

    // ------------------------------------------------------------------ Ô thời gian cho biểu đồ cột

    /** Gom theo tháng khi kỳ là NĂM hoặc dài hơn 62 ngày; còn lại gom theo ngày. */
    public static boolean groupByMonth(PeriodType type, Range r, TimeZone tz) {
        return type == PeriodType.YEAR || daysInRange(r, tz) > 62;
    }

    /**
     * Danh sách khóa liên tục phủ cả khoảng ("yyyy-MM" hoặc "yyyy-MM-dd"), cùng định dạng với
     * strftime trong StatsDao. Dùng để chèn số 0 cho ô không có giao dịch, tránh lệch trục X.
     */
    public static List<String> bucketKeys(Range r, boolean byMonth, TimeZone tz) {
        List<String> keys = new ArrayList<>();
        Calendar c = cal(byMonth ? startOfMonth(r.from, tz) : startOfDay(r.from, tz), tz);
        while (c.getTimeInMillis() <= r.to) {
            int y = c.get(Calendar.YEAR), m = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH);
            keys.add(byMonth ? String.format(Locale.ROOT, "%04d-%02d", y, m)
                             : String.format(Locale.ROOT, "%04d-%02d-%02d", y, m, d));
            c.add(byMonth ? Calendar.MONTH : Calendar.DAY_OF_MONTH, 1);
        }
        return keys;
    }

    /** Nhãn ngắn cho trục X: "2026-11" → "T11", "2026-11-30" → "30/11". */
    public static String shortLabel(String key) { return shortLabel(key, "T%1$d"); }

    /**
     * Như {@link #shortLabel(String)}, với mẫu nhãn tháng lấy từ strings.xml để dịch được.
     * Đối số của mẫu: %1$d = tháng, %2$d = hai số cuối của năm.
     */
    public static String shortLabel(String key, String monthFormat) {
        String[] p = key.split("-");
        if (p.length == 2) {
            return String.format(Locale.ROOT, monthFormat, Integer.parseInt(p[1]), Integer.parseInt(p[0]) % 100);
        }
        return p[2] + "/" + p[1];
    }

    // ------------------------------------------------------------------ Nhãn hiển thị

    /** Nhãn tiếng Việt của kỳ, ví dụ "Tháng 11/2026", "23/11 – 29/11/2026". */
    public static String label(PeriodType type, Range r, TimeZone tz) {
        return label(type, r, tz, "Tháng %1$d/%2$d", "Năm %1$d");
    }

    /**
     * Như {@link #label(PeriodType, Range, TimeZone)}, với mẫu nhãn tháng và năm lấy từ strings.xml
     * để dịch được. monthFormat: %1$d = tháng, %2$d = năm. yearFormat: %1$d = năm.
     */
    public static String label(PeriodType type, Range r, TimeZone tz, String monthFormat, String yearFormat) {
        Calendar a = cal(r.from, tz), b = cal(r.to, tz);
        switch (type) {
            case DAY:
                return dmy(a);
            case MONTH:
                return String.format(Locale.ROOT, monthFormat, a.get(Calendar.MONTH) + 1, a.get(Calendar.YEAR));
            case YEAR:
                return String.format(Locale.ROOT, yearFormat, a.get(Calendar.YEAR));
            case WEEK:
            case CUSTOM:
            default:
                if (a.get(Calendar.YEAR) == b.get(Calendar.YEAR)) {
                    return dm(a) + " – " + dmy(b);
                }
                return dmy(a) + " – " + dmy(b);
        }
    }

    public static String label(PeriodType type, Range r) { return label(type, r, TimeZone.getDefault()); }

    private static String dm(Calendar c) {
        return String.format(Locale.ROOT, "%02d/%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1);
    }

    private static String dmy(Calendar c) {
        return dm(c) + "/" + c.get(Calendar.YEAR);
    }

    /** Định dạng ngày giờ cho CSV: "30/11/2026 14:05". */
    public static String formatDateTime(long t, TimeZone tz) {
        Calendar c = cal(t, tz);
        return String.format(Locale.ROOT, "%s %02d:%02d", dmy(c),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /**
     * MaterialDatePicker trả về 00:00 UTC của ngày được chọn. Đổi sang 00:00 giờ địa phương
     * của CÙNG ngày lịch, nếu không ở UTC+7 vẫn đúng, nhưng ở múi giờ âm sẽ lùi một ngày.
     */
    public static long utcDateToLocal(long utcMidnight, TimeZone tz) {
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        u.setTimeInMillis(utcMidnight);
        Calendar l = Calendar.getInstance(tz, Locale.ROOT);
        l.clear();
        l.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        return l.getTimeInMillis();
    }

    /** Ngược lại với utcDateToLocal: dùng để đặt lựa chọn sẵn cho MaterialDatePicker. */
    public static long localDateToUtc(long local, TimeZone tz) {
        Calendar l = cal(local, tz);
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        u.clear();
        u.set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        return u.getTimeInMillis();
    }
}
