package com.example.btlandroi.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Cài đặt người dùng lưu trong SharedPreferences (T2.10). Chủ sở hữu: TV2.
 * Chế độ sáng/tối áp dụng ở Application.onCreate nên khởi động lại app vẫn giữ nguyên.
 */
public final class AppSettings {

    private static final String PREFS = "settings";
    private static final String KEY_NIGHT_MODE = "night_mode";
    private static final String KEY_DYNAMIC = "dynamic_color";
    private static final String KEY_ONBOARDED = "onboarded";
    private static final String KEY_SHOW_SYMBOL = "show_currency_symbol";
    private static final String KEY_REMINDER_ON = "reminder_enabled";
    private static final String KEY_REMINDER_HOUR = "reminder_hour";
    private static final String KEY_REMINDER_MINUTE = "reminder_minute";

    private AppSettings() { }

    private static SharedPreferences prefs(@NonNull Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Gọi ở Application.onCreate: áp dụng chế độ sáng/tối và kiểu hiển thị tiền đã lưu. */
    public static void applyAtStartup(@NonNull Context ctx) {
        AppCompatDelegate.setDefaultNightMode(getNightMode(ctx));
        CurrencyFormatter.setShowSymbol(isShowCurrencySymbol(ctx));
    }

    /** Material You: lấy màu theo hình nền (Android 12+). Mặc định tắt để giữ màu thương hiệu. */
    public static boolean isDynamicColor(@NonNull Context ctx) {
        return prefs(ctx).getBoolean(KEY_DYNAMIC, false);
    }

    public static void setDynamicColor(@NonNull Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean(KEY_DYNAMIC, on).apply();
    }

    public static boolean isOnboarded(@NonNull Context ctx) {
        return prefs(ctx).getBoolean(KEY_ONBOARDED, false);
    }

    public static void setOnboarded(@NonNull Context ctx) {
        prefs(ctx).edit().putBoolean(KEY_ONBOARDED, true).apply();
    }

    /** MODE_NIGHT_FOLLOW_SYSTEM nếu người dùng chưa chọn. */
    public static int getNightMode(@NonNull Context ctx) {
        return prefs(ctx).getInt(KEY_NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void setNightMode(@NonNull Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_NIGHT_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static boolean isShowCurrencySymbol(@NonNull Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_SYMBOL, true);
    }

    public static void setShowCurrencySymbol(@NonNull Context ctx, boolean show) {
        prefs(ctx).edit().putBoolean(KEY_SHOW_SYMBOL, show).apply();
        CurrencyFormatter.setShowSymbol(show);
    }

    // ------------------------------------------------------------------ Nhắc nhở (TV4, T4.9)

    public static boolean isReminderEnabled(@NonNull Context ctx) {
        return prefs(ctx).getBoolean(KEY_REMINDER_ON, false);
    }

    /** Giờ nhắc mặc định 20:00. */
    public static int getReminderHour(@NonNull Context ctx) {
        return prefs(ctx).getInt(KEY_REMINDER_HOUR, 20);
    }

    public static int getReminderMinute(@NonNull Context ctx) {
        return prefs(ctx).getInt(KEY_REMINDER_MINUTE, 0);
    }

    public static void setReminder(@NonNull Context ctx, boolean enabled, int hour, int minute) {
        prefs(ctx).edit().putBoolean(KEY_REMINDER_ON, enabled)
                .putInt(KEY_REMINDER_HOUR, hour).putInt(KEY_REMINDER_MINUTE, minute).apply();
    }
}
