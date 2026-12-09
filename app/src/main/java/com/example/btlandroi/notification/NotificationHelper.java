package com.example.btlandroi.notification;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.btlandroi.MainActivity;
import com.example.btlandroi.R;
import com.example.btlandroi.util.CurrencyFormatter;

/**
 * Hạ tầng thông báo (T4.8). Chủ sở hữu: TV4.
 * Hai kênh: nhắc nhở và ngân sách. Android 13+ cần quyền POST_NOTIFICATIONS lúc chạy: chưa được
 * cấp thì các hàm show* bỏ qua im lặng (không crash). PendingIntent dùng FLAG_IMMUTABLE.
 */
public final class NotificationHelper {

    public static final String CHANNEL_REMINDER = "reminder";
    public static final String CHANNEL_BUDGET = "budget";

    public static final int ID_REMINDER = 1;
    /** Thông báo ngân sách: 1000 + id danh mục để mỗi danh mục có thông báo riêng. */
    private static final int ID_BUDGET_BASE = 1000;

    private NotificationHelper() { }

    /** Tạo hai kênh (Android 8+); gọi nhiều lần vẫn an toàn. Gọi ở Application.onCreate. */
    public static void createChannels(@NonNull Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel reminder = new NotificationChannel(CHANNEL_REMINDER,
                ctx.getString(R.string.channel_reminder_name), NotificationManager.IMPORTANCE_DEFAULT);
        reminder.setDescription(ctx.getString(R.string.channel_reminder_desc));
        NotificationChannel budget = new NotificationChannel(CHANNEL_BUDGET,
                ctx.getString(R.string.channel_budget_name), NotificationManager.IMPORTANCE_HIGH);
        budget.setDescription(ctx.getString(R.string.channel_budget_desc));
        nm.createNotificationChannel(reminder);
        nm.createNotificationChannel(budget);
    }

    /** App có được phép đăng thông báo không (quyền runtime từ Android 13 và cài đặt hệ thống). */
    public static boolean canPost(@NonNull Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled();
    }

    /** Cần hiện hộp thoại xin quyền không (chỉ Android 13+ khi chưa cấp). */
    public static boolean needsPermissionRequest(@NonNull Context ctx) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
    }

    private static PendingIntent openApp(Context ctx) {
        Intent i = new Intent(ctx, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void post(Context ctx, int id, String channel, String title, String text) {
        if (!canPost(ctx)) return;
        createChannels(ctx);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_nav_budget)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openApp(ctx))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(ctx).notify(id, b.build());
        } catch (SecurityException ignored) {
            // Quyền bị thu hồi giữa chừng: bỏ qua, không làm hỏng luồng lưu giao dịch.
        }
    }

    public static void showReminder(@NonNull Context ctx) {
        post(ctx, ID_REMINDER, CHANNEL_REMINDER,
                ctx.getString(R.string.notif_reminder_title), ctx.getString(R.string.notif_reminder_text));
    }

    public static void showBudgetAlert(@NonNull Context ctx, @NonNull BudgetChecker.Alert a) {
        String title, text;
        if (a.level == BudgetThreshold.EXCEEDED) {
            title = ctx.getString(R.string.notif_budget_exceeded_title, a.categoryName);
            text = ctx.getString(R.string.notif_budget_exceeded_text,
                    CurrencyFormatter.format(a.spent - a.limit),
                    CurrencyFormatter.format(a.spent), CurrencyFormatter.format(a.limit));
        } else {
            int percent = a.limit <= 0 ? 0 : (int) (a.spent * 100 / a.limit);
            title = ctx.getString(R.string.notif_budget_warning_title, a.categoryName);
            text = ctx.getString(R.string.notif_budget_warning_text, percent,
                    CurrencyFormatter.format(a.spent), CurrencyFormatter.format(a.limit));
        }
        post(ctx, ID_BUDGET_BASE + (int) a.categoryId, CHANNEL_BUDGET, title, text);
    }
}
