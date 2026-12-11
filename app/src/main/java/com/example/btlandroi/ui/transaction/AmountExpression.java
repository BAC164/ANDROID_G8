package com.example.btlandroi.ui.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Máy tính trong ô số tiền. Thuần Java (AmountExpressionTest).
 *
 * Cú pháp:
 *  - Phép tính: + − × ÷ (gõ được + - * x / :), có ngoặc ( ).
 *  - Hậu tố: k = nghìn, tr hoặc m = triệu, ty/tỷ hoặc b = tỷ. Ví dụ 50k+35k, 1,5tr, 2tr/3.
 *  - Dấu ',' là dấu thập phân. Dấu '.' là phân cách hàng nghìn khi theo sau là đúng 3 chữ số
 *    (1.500.000), ngược lại là dấu thập phân (1.5tr).
 *
 * Kết quả là số nguyên theo đơn vị nhỏ nhất của loại tiền: {@code decimals} = 0 với VND (đồng),
 * 2 với USD (cent). Làm tròn nửa lên.
 */
public final class AmountExpression {

    public enum Status { EMPTY, OK, INVALID, NOT_POSITIVE, TOO_LARGE }

    /** Giới hạn như ô nhập cũ: 15 chữ số, không bao giờ tràn kiểu long. */
    public static final long MAX = 999_999_999_999_999L;

    public static final class Result {
        @NonNull public final Status status;
        /** Chỉ có nghĩa khi status = OK. */
        public final long value;

        Result(@NonNull Status status, long value) {
            this.status = status;
            this.value = value;
        }

        public boolean ok() { return status == Status.OK; }
    }

    private AmountExpression() { }

    /** Chuỗi có phép tính hoặc hậu tố (k, tr...) không, tức là không chỉ là một con số. */
    public static boolean isExpression(@Nullable CharSequence s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= '0' && c <= '9') && c != '.' && c != ',' && c != ' ') return true;
        }
        return false;
    }

    @NonNull
    public static Result eval(@Nullable CharSequence input, int decimals) {
        if (input == null || input.toString().trim().isEmpty()) return new Result(Status.EMPTY, 0);
        Parser p = new Parser(input.toString().toLowerCase(Locale.ROOT));
        BigDecimal v;
        try {
            v = p.expr();
            p.skipSpaces();
            if (!p.atEnd()) return new Result(Status.INVALID, 0);
        } catch (IllegalArgumentException | ArithmeticException e) {
            return new Result(Status.INVALID, 0);
        }
        BigDecimal scaled = v.movePointRight(decimals).setScale(0, RoundingMode.HALF_UP);
        if (scaled.signum() <= 0) return new Result(Status.NOT_POSITIVE, 0);
        if (scaled.compareTo(BigDecimal.valueOf(MAX)) > 0) return new Result(Status.TOO_LARGE, 0);
        return new Result(Status.OK, scaled.longValueExact());
    }

    /** Bộ phân tích đệ quy: expr = term {(+|-) term}; term = factor {(*|/) factor}; factor = số [hậu tố] | (expr). */
    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) { this.s = s; }

        boolean atEnd() { return i >= s.length(); }

        void skipSpaces() { while (i < s.length() && s.charAt(i) == ' ') i++; }

        BigDecimal expr() {
            BigDecimal v = term();
            while (true) {
                skipSpaces();
                if (atEnd()) return v;
                char c = s.charAt(i);
                if (c == '+') { i++; v = v.add(term()); }
                else if (c == '-' || c == '−') { i++; v = v.subtract(term()); }
                else return v;
            }
        }

        BigDecimal term() {
            BigDecimal v = factor();
            while (true) {
                skipSpaces();
                if (atEnd()) return v;
                char c = s.charAt(i);
                if (c == '*' || c == 'x' || c == '×') { i++; v = v.multiply(factor()); }
                else if (c == '/' || c == ':' || c == '÷') {
                    i++;
                    BigDecimal d = factor();
                    if (d.signum() == 0) throw new ArithmeticException("chia cho 0");
                    v = v.divide(d, MathContext.DECIMAL64);
                } else return v;
            }
        }

        BigDecimal factor() {
            skipSpaces();
            if (atEnd()) throw new IllegalArgumentException("thiếu số");
            char c = s.charAt(i);
            if (c == '(') {
                i++;
                BigDecimal v = expr();
                skipSpaces();
                if (atEnd() || s.charAt(i) != ')') throw new IllegalArgumentException("thiếu )");
                i++;
                return v.multiply(suffix());
            }
            int start = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == ',')) i++;
            if (start == i) throw new IllegalArgumentException("không phải số");
            return number(s.substring(start, i)).multiply(suffix());
        }

        /** Hậu tố nhân: k, tr, m, ty, tỷ, b. Không có thì nhân 1. */
        BigDecimal suffix() {
            skipSpaces();
            if (s.startsWith("tr", i)) { i += 2; return BigDecimal.valueOf(1_000_000); }
            if (s.startsWith("tỷ", i) || s.startsWith("ty", i)) { i += 2; return BigDecimal.valueOf(1_000_000_000); }
            if (atEnd()) return BigDecimal.ONE;
            char c = s.charAt(i);
            if (c == 'k') { i++; return BigDecimal.valueOf(1_000); }
            if (c == 'm') { i++; return BigDecimal.valueOf(1_000_000); }
            if (c == 'b') { i++; return BigDecimal.valueOf(1_000_000_000); }
            return BigDecimal.ONE;
        }
    }

    /** "1.500.000" → 1500000, "1,5" → 1.5, "1.5" → 1.5, "2.25" → 2.25. */
    @NonNull
    static BigDecimal number(@NonNull String raw) {
        String n;
        if (raw.indexOf(',') >= 0) {
            if (raw.indexOf(',') != raw.lastIndexOf(',')) throw new IllegalArgumentException("hai dấu phẩy");
            n = raw.replace(".", "").replace(',', '.');
        } else if (raw.indexOf('.') >= 0) {
            String[] parts = raw.split("\\.", -1);
            boolean grouping = parts[0].length() > 0;
            for (int k = 1; k < parts.length; k++) if (parts[k].length() != 3) grouping = false;
            if (grouping) n = raw.replace(".", "");
            else if (parts.length == 2) n = raw;
            else throw new IllegalArgumentException("dấu chấm sai chỗ");
        } else {
            n = raw;
        }
        if (n.startsWith(".")) n = "0" + n;
        if (n.endsWith(".")) n = n + "0";
        return new BigDecimal(n);
    }
}
