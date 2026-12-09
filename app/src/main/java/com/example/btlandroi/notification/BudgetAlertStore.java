package com.example.btlandroi.notification;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Nhớ mức cảnh báo đã gửi cho từng (danh mục, tháng, năm) trong SharedPreferences (T4.7).
 * Chủ sở hữu: TV4. Nhờ đó chi tiếp sau khi đã cảnh báo không bị thông báo lặp.
 */
public final class BudgetAlertStore {

    private static final String PREFS = "budget_alerts";

    private BudgetAlertStore() { }

    private static SharedPreferences prefs(@NonNull Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String key(long categoryId, int month, int year) {
        return categoryId + "_" + year + "_" + month;
    }

    public static int getLevel(@NonNull Context ctx, long categoryId, int month, int year) {
        return prefs(ctx).getInt(key(categoryId, month, year), BudgetThreshold.OK);
    }

    public static void setLevel(@NonNull Context ctx, long categoryId, int month, int year, int level) {
        prefs(ctx).edit().putInt(key(categoryId, month, year), level).apply();
    }

    public static void reset(@NonNull Context ctx, long categoryId, int month, int year) {
        prefs(ctx).edit().remove(key(categoryId, month, year)).apply();
    }

    /** Xóa toàn bộ (dùng khi xóa dữ liệu). */
    public static void clearAll(@NonNull Context ctx) {
        prefs(ctx).edit().clear().apply();
    }
}
