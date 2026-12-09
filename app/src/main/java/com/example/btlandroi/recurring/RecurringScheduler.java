package com.example.btlandroi.recurring;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;

import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/** Lập lịch kiểm tra giao dịch định kỳ: mỗi 6 giờ bằng WorkManager và mỗi lần app mở. */
public final class RecurringScheduler {

    public static final String WORK_NAME = "recurring_transactions";

    private RecurringScheduler() { }

    public static void ensureScheduled(@NonNull Context ctx) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(RecurringWorker.class, 6, TimeUnit.HOURS)
                .build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req);
    }

    /** Chạy ở luồng nền ngay (khi mở app hoặc vừa lưu quy tắc mới đã đến hạn). */
    public static void runNow(@NonNull Context ctx) {
        AppExecutors.diskIO().execute(() -> runNowSync(ctx));
    }

    /** Phải gọi ở luồng nền. */
    public static void runNowSync(@NonNull Context ctx) {
        Context app = ctx.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(app);
        List<TransactionEntity> created = RecurringProcessor.processSync(
                db, System.currentTimeMillis(), TimeZone.getDefault());
        for (TransactionEntity t : created) {
            if (t.type != Constants.TYPE_EXPENSE) continue;
            try {
                BudgetChecker.checkAfterSave(app, t);
            } catch (RuntimeException e) {
                Log.e("Recurring", "BudgetChecker lỗi, bỏ qua", e);
            }
        }
    }
}
