package com.example.btlandroi.insight;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.model.DebtWithPaid;
import com.example.btlandroi.notification.NotificationHelper;

import java.util.Calendar;

/** Nhắc các khoản nợ còn nợ có hạn trong 24 giờ tới hoặc đã quá hạn, mỗi khoản tối đa 1 lần/ngày. */
public final class DebtReminder {

    static final long WINDOW_MS = 24L * 60 * 60 * 1000;

    private DebtReminder() { }

    /** Chạy ở luồng nền. */
    public static void check(@NonNull Context ctx, long now) {
        int today = yyyymmdd(now);
        for (DebtWithPaid d : AppDatabase.getInstance(ctx).debtDao().dueBySync(now + WINDOW_MS)) {
            if (InsightStore.lastDebtReminder(ctx, d.debt.id) == today) continue;
            NotificationHelper.showDebtDue(ctx, d, d.isOverdue(now));
            InsightStore.setDebtReminded(ctx, d.debt.id, today);
        }
    }

    static int yyyymmdd(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }
}
