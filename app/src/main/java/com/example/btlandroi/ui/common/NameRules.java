package com.example.btlandroi.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.example.btlandroi.R;

import java.util.List;
import java.util.Locale;

/**
 * Luật tên danh mục / ví (T2.6, T2.8). Chủ sở hữu: TV2. Hàm thuần, có unit test.
 * Tên: không rỗng sau khi cắt khoảng trắng, tối đa 30 ký tự, không trùng (không phân biệt hoa thường).
 */
public final class NameRules {

    public static final int MAX_LENGTH = 30;

    private NameRules() { }

    /** Cắt khoảng trắng hai đầu, gộp khoảng trắng liên tiếp. */
    @NonNull
    public static String clean(CharSequence raw) {
        return raw == null ? "" : raw.toString().trim().replaceAll("\\s+", " ");
    }

    /**
     * @param name        tên đã qua {@link #clean}
     * @param otherNames  tên của các mục KHÁC (cùng loại) đang có, không gồm chính mục đang sửa
     * @return 0 nếu hợp lệ, ngược lại là id chuỗi báo lỗi
     */
    @StringRes
    public static int validate(@NonNull String name, @NonNull List<String> otherNames) {
        if (name.isEmpty()) return R.string.name_error_empty;
        if (name.length() > MAX_LENGTH) return R.string.name_error_too_long;
        String key = name.toLowerCase(Locale.ROOT);
        for (String other : otherNames) {
            if (other != null && other.trim().toLowerCase(Locale.ROOT).equals(key)) {
                return R.string.name_error_duplicate;
            }
        }
        return 0;
    }
}
