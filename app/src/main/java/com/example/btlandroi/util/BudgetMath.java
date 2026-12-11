package com.example.btlandroi.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Dự báo chi tiêu, hạn mức mỗi ngày, % thay đổi và số tiền rút gọn ("8,2tr"). Thuần Java. */
public final class BudgetMath {

    public static final long DAY_MS = 24L * 60 * 60 * 1000;
    /** Cần ít nhất chừng này ngày dữ liệu thì mới dự báo (tránh ngày đầu tháng nhân lên quá lớn). */
    public static final int MIN_DAYS_FOR_FORECAST = 3;

    private BudgetMath() { }

    /**
     * Tổng chi dự kiến tới cuối kỳ [from, to] nếu giữ tốc độ chi hiện tại (ngoại suy tuyến tính).
     * Trả -1 khi {@code now} nằm ngoài kỳ hoặc mới qua chưa đủ MIN_DAYS_FOR_FORECAST ngày.
     */
    public static long projected(long spent, long from, long to, long now) {
        if (now < from || now > to) return -1;
        double elapsedDays = (now - from) / (double) DAY_MS;
        if (elapsedDays < MIN_DAYS_FOR_FORECAST) return -1;
        double totalDays = (to - from + 1) / (double) DAY_MS;
        return Math.round(spent * totalDays / elapsedDays);
    }

    /** Số ngày còn lại của kỳ tính cả hôm nay (≥ 1). */
    public static int daysLeft(long now, long to) {
        if (now > to) return 1;
        return (int) Math.max(1, (long) Math.ceil((to - now + 1) / (double) DAY_MS));
    }

    /** Mỗi ngày còn được chi bao nhiêu để không vượt hạn mức; đã vượt thì 0. */
    public static long dailyAllowance(long limit, long spent, long now, long to) {
        long left = limit - spent;
        if (left <= 0) return 0;
        return left / daysLeft(now, to);
    }

    /** % thay đổi làm tròn: (cur − prev) / prev. prev ≤ 0 → null (không so sánh được). */
    @Nullable
    public static Integer changePercent(long current, long previous) {
        if (previous <= 0) return null;
        return (int) Math.round((current - previous) * 100.0 / previous);
    }

    /**
     * Số tiền rút gọn. Tiếng Việt: 8.200.000 → "8,2tr", 350.000 → "350k", 1.250.000.000 → "1,25 tỷ".
     * Tiếng Anh: "8.2M", "350K", "1.25B". Dưới 1.000 thì giữ nguyên số.
     */
    @NonNull
    public static String shortMoney(long amount, boolean vietnamese) {
        long a = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";
        String sep = vietnamese ? "," : ".";
        if (a >= 1_000_000_000L) return sign + decimal(a / 1e9, 2, sep) + (vietnamese ? " tỷ" : "B");
        if (a >= 1_000_000L) return sign + decimal(a / 1e6, 1, sep) + (vietnamese ? "tr" : "M");
        if (a >= 1_000L) return sign + Math.round(a / 1e3) + (vietnamese ? "k" : "K");
        return sign + a;
    }

    /** Làm tròn tới {@code digits} chữ số thập phân, bỏ số 0 thừa ở cuối: 8.20 → "8,2", 3.0 → "3". */
    @NonNull
    static String decimal(double v, int digits, @NonNull String sep) {
        double f = Math.pow(10, digits);
        long scaled = Math.round(v * f);
        long whole = scaled / (long) f;
        long frac = scaled % (long) f;
        if (frac == 0) return Long.toString(whole);
        String fs = String.format(java.util.Locale.ROOT, "%0" + digits + "d", frac);
        while (fs.endsWith("0")) fs = fs.substring(0, fs.length() - 1);
        return whole + sep + fs;
    }
}
