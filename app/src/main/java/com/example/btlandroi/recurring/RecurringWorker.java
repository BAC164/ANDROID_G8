package com.example.btlandroi.recurring;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

/** Việc nền: tạo giao dịch cho các quy tắc định kỳ đã đến hạn. */
public class RecurringWorker extends Worker {

    public RecurringWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        RecurringScheduler.runNowSync(getApplicationContext());
        return Result.success();
    }
}
