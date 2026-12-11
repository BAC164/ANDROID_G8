package com.example.btlandroi.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * STUB do TV1 tạo theo quy tắc "khi bị chặn" (mục F). Chủ sở hữu THẬT: TV4 (task T4.3).
 * TV4 thay toàn bộ nội dung file này, nhưng GIỮ NGUYÊN chữ ký format(long),
 * vì TV1 và TV3 đang gọi hàm này.
 *
 * Định dạng: 1250000 → "1.250.000 ₫", -50000 → "-50.000 ₫".
 */
public final class CurrencyFormatter {

    private CurrencyFormatter() { }

    /** Kiểu hiển thị tiền (T2.10): có hoặc không có ký hiệu ₫. Mặc định có. */
    private static volatile boolean showSymbol = true;

    public static void setShowSymbol(boolean show) { showSymbol = show; }

    public static String format(long amount) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", sym);
        return showSymbol ? df.format(amount) + " ₫" : df.format(amount);
    }

    /**
     * Số tiền theo loại tiền của ví (v4). {@code amount} theo đơn vị nhỏ nhất:
     * (1250, "USD") → "12,50 $"; (1250000, "VND") → giống {@link #format(long)}.
     * Loại tiền khác VND luôn hiện ký hiệu để không nhầm với đồng.
     */
    public static String format(long amount, @androidx.annotation.Nullable String currency) {
        if (Currencies.isVnd(currency)) return format(amount);
        int decimals = Currencies.decimals(currency);
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator('.');
        sym.setDecimalSeparator(',');
        StringBuilder pattern = new StringBuilder("#,##0");
        if (decimals > 0) {
            pattern.append('.');
            for (int i = 0; i < decimals; i++) pattern.append('0');
        }
        DecimalFormat df = new DecimalFormat(pattern.toString(), sym);
        double value = amount / Math.pow(10, decimals);
        return df.format(value) + " " + Currencies.symbol(currency);
    }
}
