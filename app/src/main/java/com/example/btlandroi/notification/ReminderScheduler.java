package com.example.btlandroi.notification;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.btlandroi.util.AppSettings;

import java.util.concurrent.TimeUnit;

/**
 * Lập lịch nhắc nhở hằng ngày bằng WorkManager (T4.9). Chủ sở hữu: TV4.
 *
 * PeriodicWorkRequest chu kỳ 24 giờ, độ trễ ban đầu tính theo giờ người dùng chọn. WorkManager
 * KHÔNG chính xác tuyệt đối (hệ thống có thể gom việc để tiết kiệm pin), nên giờ nhắc có thể lệch
 * vài phút. Đây là đánh đổi có chủ ý, ghi trong báo cáo.
 */
public final class ReminderScheduler {

    public static final String WORK_NAME = "daily_reminder";

    private ReminderScheduler() { }

    /** Đặt (hoặc đặt lại) lịch nhắc lúc {@code hour:minute}. Thay thế lịch cũ nếu có. */
    public static void schedule(@NonNull Context ctx, int hour, int minute) {
        enqueue(ctx, hour, minute, ExistingPeriodicWorkPolicy.UPDATE);
    }

    /** Hủy nhắc nhở: tắt công tắc thì không còn work nào. */
    public static void cancel(@NonNull Context ctx) {
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME);
    }

    /** Gọi khi app khởi động: giữ lịch hiện có nếu đang bật (không đặt lại giờ). */
    public static void ensureScheduled(@NonNull Context ctx) {
        if (AppSettings.isReminderEnabled(ctx)) {
            enqueue(ctx, AppSettings.getReminderHour(ctx), AppSettings.getReminderMinute(ctx),
                    ExistingPeriodicWorkPolicy.KEEP);
        }
    }

    private static void enqueue(Context ctx, int hour, int minute, ExistingPeriodicWorkPolicy policy) {
        long delay = ReminderTime.initialDelayMs(System.currentTimeMillis(), hour, minute);
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(ReminderWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK_NAME, policy, req);
    }
}
