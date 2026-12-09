package com.example.btlandroi.notification;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.btlandroi.util.AppSettings;

/** Việc nền gửi nhắc nhở hằng ngày (T4.9). Chủ sở hữu: TV4. */
public class ReminderWorker extends Worker {

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        // Người dùng đã tắt nhưng work chưa kịp hủy: không nhắc.
        if (AppSettings.isReminderEnabled(ctx)) NotificationHelper.showReminder(ctx);
        return Result.success();
    }
}
