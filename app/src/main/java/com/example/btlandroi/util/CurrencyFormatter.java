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

    public static String format(long amount) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", sym);
        return df.format(amount) + " ₫";
    }
}
