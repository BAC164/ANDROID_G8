package com.example.btlandroi.insight;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.btlandroi.util.AppExecutors;

import java.util.concurrent.TimeUnit;

/**
 * Việc nền của bản 2.0, chạy mỗi 12 giờ và mỗi lần mở app: nhắc hạn trả nợ, báo cáo cuối tháng.
 * Mỗi việc tự nhớ đã báo chưa (InsightStore) nên chạy nhiều lần không báo trùng.
 */
public final class InsightScheduler {

    public static final String WORK_NAME = "insight_checks";

    private InsightScheduler() { }

    public static void ensureScheduled(@NonNull Context ctx) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(InsightWorker.class, 12, TimeUnit.HOURS).build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void runNow(@NonNull Context ctx) {
        Context app = ctx.getApplicationContext();
        AppExecutors.diskIO().execute(() -> runNowSync(app));
    }

    /** Chạy ở luồng nền. */
    public static void runNowSync(@NonNull Context ctx) {
        long now = System.currentTimeMillis();
        DebtReminder.check(ctx, now);
        MonthlyReport.check(ctx, now);
    }

    public static class InsightWorker extends Worker {
        public InsightWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            runNowSync(getApplicationContext());
            return Result.success();
        }
    }
}
