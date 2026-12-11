package com.example.btlandroi;

import android.app.Application;
import android.os.StrictMode;

/**
 * Lớp Application của app. Chủ sở hữu: TV1.
 * TV2 được thêm 1 dòng áp dụng chế độ sáng/tối khi khởi động (T2.10) qua PR nhỏ.
 */
public class ExpenseApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        com.example.btlandroi.util.AppSettings.applyAtStartup(this);
        if (com.example.btlandroi.util.AppSettings.isDynamicColor(this)) {
            com.google.android.material.color.DynamicColors.applyToActivitiesIfAvailable(this);
        }
        // TV4: kênh thông báo, cảnh báo ngân sách và nhắc nhở hằng ngày.
        com.example.btlandroi.notification.NotificationHelper.createChannels(this);
        com.example.btlandroi.notification.BudgetChecker.setNotifier(
                com.example.btlandroi.notification.NotificationHelper::showBudgetAlert);
        com.example.btlandroi.notification.ReminderScheduler.ensureScheduled(this);
        com.example.btlandroi.recurring.RecurringScheduler.ensureScheduled(this);
        com.example.btlandroi.recurring.RecurringScheduler.runNow(this);
        // Bản 2.0: nhắc hạn trả nợ, báo cáo cuối tháng.
        com.example.btlandroi.insight.InsightScheduler.ensureScheduled(this);
        com.example.btlandroi.insight.InsightScheduler.runNow(this);
        if (BuildConfig.DEBUG) enableStrictMode();
    }

    /**
     * Bản debug: ghi log (Logcat, thẻ "StrictMode") mỗi khi có thao tác đĩa/mạng trên luồng chính.
     * Dùng để kiểm tra tiêu chí T1.6 "không ghi CSDL trên main thread".
     */
    private void enableStrictMode() {
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build());
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects()
                .penaltyLog()
                .build());
    }
}
