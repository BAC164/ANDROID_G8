package com.example.btlandroi.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Danh sách loại tiền hỗ trợ và quy đổi sang VND (v4). Thuần Java (CurrenciesTest).
 * Số tiền luôn là long theo đơn vị nhỏ nhất: đồng (VND, 0 chữ số thập phân), cent (USD, 2 chữ số).
 */
public final class Currencies {

    public static final String VND = "VND";

    /** Thứ tự hiện trong ô chọn loại tiền. */
    public static final String[] CODES = {"VND", "USD", "EUR", "JPY", "KRW", "CNY", "THB", "SGD", "GBP", "AUD"};

    private Currencies() { }

    public static boolean isVnd(@Nullable String code) {
        return code == null || VND.equals(code);
    }

    /** Số chữ số thập phân: VND, JPY, KRW không có xu; các loại còn lại 2. */
    public static int decimals(@Nullable String code) {
        if (code == null) return 0;
        switch (code) {
            case "VND": case "JPY": case "KRW": return 0;
            default: return 2;
        }
    }

    @NonNull
    public static String symbol(@Nullable String code) {
        if (code == null) return "₫";
        switch (code) {
            case "VND": return "₫";
            case "USD": return "$";
            case "EUR": return "€";
            case "JPY": case "CNY": return "¥";
            case "KRW": return "₩";
            case "THB": return "฿";
            case "SGD": return "S$";
            case "GBP": return "£";
            case "AUD": return "A$";
            default: return code;
        }
    }

    /** Tỷ giá gợi ý ban đầu khi tạo ví (người dùng tự sửa): 1 đơn vị = ? VND. */
    public static double defaultRate(@Nullable String code) {
        if (code == null) return 1;
        switch (code) {
            case "USD": return 25_400;
            case "EUR": return 27_500;
            case "JPY": return 170;
            case "KRW": return 18;
            case "CNY": return 3_500;
            case "THB": return 720;
            case "SGD": return 19_000;
            case "GBP": return 32_000;
            case "AUD": return 16_500;
            default: return 1;
        }
    }

    public static boolean same(@Nullable String a, @Nullable String b) {
        return (a == null ? VND : a).equals(b == null ? VND : b);
    }

    /**
     * Đọc tỷ giá người dùng gõ: "25400", "25.400", "25 400", "0,0072", "25400.5".
     * Dấu ',' là dấu thập phân; '.' là phân cách nghìn nếu đứng trước đúng 3 chữ số, ngược lại là
     * dấu thập phân. Trả -1 nếu không hợp lệ hoặc không dương.
     */
    public static double parseRate(@Nullable CharSequence raw) {
        if (raw == null) return -1;
        String s = raw.toString().replace(" ", "").replace("\u00a0", "");
        if (s.isEmpty()) return -1;
        if (s.indexOf(',') >= 0) {
            s = s.replace(".", "").replace(',', '.');
        } else if (s.matches("\\d{1,3}(\\.\\d{3})+")) {
            s = s.replace(".", "");
        }
        if (!s.matches("\\d+(\\.\\d+)?")) return -1;
        try {
            double v = Double.parseDouble(s);
            return v > 0 && v <= 1e9 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Hiện tỷ giá để sửa: 25400 → "25400", 0.0072 → "0,0072" (tối đa 6 chữ số lẻ). */
    @NonNull
    public static String formatRate(double rate) {
        java.math.BigDecimal b = java.math.BigDecimal.valueOf(rate)
                .setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return b.toPlainString().replace('.', ',');
    }

    /** Tỷ giá suy ra từ một giao dịch đã lưu (1 đơn vị = ? VND). amount ≤ 0 → 0. */
    public static double impliedRate(long amount, long amountVnd, int decimals) {
        if (amount <= 0) return 0;
        return amountVnd * Math.pow(10, decimals) / amount;
    }

    /**
     * Quy {@code minor} (đơn vị nhỏ nhất của loại tiền có {@code decimals} chữ số thập phân) ra đồng
     * theo tỷ giá {@code rate} (1 đơn vị = rate VND), làm tròn tới đồng.
     */
    public static long toVnd(long minor, int decimals, double rate) {
        if (decimals <= 0 && rate == 1) return minor;
        double factor = Math.pow(10, decimals);
        return Math.round(minor * rate / factor);
    }
}
