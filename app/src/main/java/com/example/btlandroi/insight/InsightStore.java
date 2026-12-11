package com.example.btlandroi.insight;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** Ghi nhớ đã báo gì (để không báo trùng): ngày nhắc của từng khoản nợ, tháng đã gửi báo cáo. */
public final class InsightStore {

    private static final String PREFS = "insights";

    private InsightStore() { }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Ngày (yyyymmdd) đã nhắc khoản nợ; 0 nếu chưa. */
    public static int lastDebtReminder(@NonNull Context ctx, long debtId) {
        return prefs(ctx).getInt("debt_" + debtId, 0);
    }

    public static void setDebtReminded(@NonNull Context ctx, long debtId, int yyyymmdd) {
        prefs(ctx).edit().putInt("debt_" + debtId, yyyymmdd).apply();
    }

    /** Tháng (yyyymm) của báo cáo đã gửi gần nhất. */
    public static int lastReportMonth(@NonNull Context ctx) {
        return prefs(ctx).getInt("report_month", 0);
    }

    public static void setReportSent(@NonNull Context ctx, int yyyymm) {
        prefs(ctx).edit().putInt("report_month", yyyymm).apply();
    }

    public static boolean isReportEnabled(@NonNull Context ctx) {
        return prefs(ctx).getBoolean("report_enabled", true);
    }

    public static void setReportEnabled(@NonNull Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean("report_enabled", on).apply();
    }

    public static void clearAll(@NonNull Context ctx) {
        boolean enabled = isReportEnabled(ctx);
        prefs(ctx).edit().clear().putBoolean("report_enabled", enabled).apply();
    }
}
