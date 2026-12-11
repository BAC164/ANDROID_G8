package com.example.btlandroi.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Thẻ (tag) của giao dịch, ví dụ #du-lịch-đà-lạt. Thuần Java (TagsTest).
 *
 * Dạng lưu trong CSDL: các thẻ cách nhau một dấu cách, mỗi thẻ có '#' ở đầu, chữ thường:
 * "#du-lịch #đà-lạt". Nhờ vậy tìm đúng một thẻ bằng
 * {@code (' ' || tags || ' ') LIKE '% #đà-lạt %'} mà không khớp nhầm "#đà-lạt-2".
 */
public final class Tags {

    public static final int MAX_TAGS = 5;
    public static final int MAX_LENGTH = 30;

    private Tags() { }

    /**
     * Chuỗi người dùng gõ → dạng lưu. Tách bằng dấu cách hoặc dấu phẩy, bỏ '#' thừa, chữ thường,
     * bỏ trùng (giữ thứ tự), tối đa MAX_TAGS thẻ, mỗi thẻ tối đa MAX_LENGTH ký tự.
     * Không còn thẻ nào → null.
     */
    @Nullable
    public static String normalize(@Nullable String input) {
        List<String> list = parse(input);
        if (list.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (String t : list) {
            if (b.length() > 0) b.append(' ');
            b.append('#').append(t);
        }
        return b.toString();
    }

    /** Dạng lưu hoặc chuỗi người dùng gõ → danh sách thẻ KHÔNG có '#'. */
    @NonNull
    public static List<String> parse(@Nullable String input) {
        Set<String> out = new LinkedHashSet<>();
        if (input == null) return new ArrayList<>();
        for (String raw : input.split("[\\s,;]+")) {
            String t = raw.trim();
            while (t.startsWith("#")) t = t.substring(1);
            t = t.toLowerCase(Locale.ROOT);
            // Giữ chữ (kể cả tiếng Việt có dấu), số, '-' và '_'; ký tự khác bỏ đi.
            StringBuilder clean = new StringBuilder();
            for (int i = 0; i < t.length(); i++) {
                char c = t.charAt(i);
                if (Character.isLetterOrDigit(c) || c == '-' || c == '_') clean.append(c);
            }
            t = clean.toString();
            if (t.isEmpty()) continue;
            if (t.length() > MAX_LENGTH) t = t.substring(0, MAX_LENGTH);
            out.add(t);
            if (out.size() >= MAX_TAGS) break;
        }
        return new ArrayList<>(out);
    }

    /** Mẫu LIKE tìm đúng một thẻ (đã escape % _ \\); dùng với ESCAPE '\\'. */
    @NonNull
    public static String likePattern(@NonNull String tag) {
        String t = tag.startsWith("#") ? tag.substring(1) : tag;
        t = t.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "% #" + t + " %";
    }

    /** Thêm một thẻ vào cuối chuỗi người dùng đang gõ (không thêm trùng). */
    @NonNull
    public static String append(@Nullable String current, @NonNull String tag) {
        List<String> list = parse(current);
        String t = tag.startsWith("#") ? tag.substring(1) : tag;
        if (!list.contains(t)) list.add(t);
        StringBuilder b = new StringBuilder();
        for (String x : list) b.append('#').append(x).append(' ');
        return b.toString();
    }
}
