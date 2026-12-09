package com.example.btlandroi.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.NotificationManager;
import android.app.NotificationChannel;
import android.content.Context;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.example.btlandroi.util.AppSettings;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** Kiểm thử hạ tầng thông báo (T4.8) và lịch nhắc nhở (T4.9). Chủ sở hữu: TV4. */
@RunWith(AndroidJUnit4.class)
public class NotificationAndReminderTest {

    private Context ctx;
    private NotificationManager nm;

    @Before
    public void setUp() {
        ctx = ApplicationProvider.getApplicationContext();
        nm = ctx.getSystemService(NotificationManager.class);
        nm.cancelAll();
        NotificationHelper.createChannels(ctx);
    }

    @After
    public void tearDown() {
        nm.cancelAll();
        ReminderScheduler.cancel(ctx);
        AppSettings.setReminder(ctx, false, 20, 0);
    }

    /** Chỉ cấp quyền (không thu hồi: thu hồi quyền khiến hệ thống tắt tiến trình đang chạy test). */
    private void grantPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation()
                    .grantRuntimePermission(ctx.getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private BudgetChecker.Alert alert(int level, long spent) {
        return TestAlerts.make(level, spent);
    }

    // ------------------------------------------------------------------ Kênh

    @Test
    public void twoChannelsExist() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel r = nm.getNotificationChannel(NotificationHelper.CHANNEL_REMINDER);
        NotificationChannel b = nm.getNotificationChannel(NotificationHelper.CHANNEL_BUDGET);
        assertNotNull(r);
        assertNotNull(b);
        assertTrue(b.getImportance() >= NotificationManager.IMPORTANCE_HIGH);
    }

    // ------------------------------------------------------------------ Hiển thị / quyền

    /**
     * Cài mới thì chưa có quyền POST_NOTIFICATIONS (Android 13+): không hiện gì và không crash;
     * sau khi cấp quyền thì nhắc nhở và cảnh báo ngân sách hiện ra.
     */
    @Test
    public void permissionFlow_silentWithoutPermission_thenNotificationsAppear() {
        if (Build.VERSION.SDK_INT >= 33 && !NotificationHelper.canPost(ctx)) {
            assertTrue(NotificationHelper.needsPermissionRequest(ctx));
            NotificationHelper.showReminder(ctx);
            NotificationHelper.showBudgetAlert(ctx, alert(BudgetThreshold.EXCEEDED, 2_000_000));
            assertEquals(0, nm.getActiveNotifications().length);
        }

        grantPermission();
        assertTrue(NotificationHelper.canPost(ctx));
        assertFalse(NotificationHelper.needsPermissionRequest(ctx));
        NotificationHelper.showReminder(ctx);
        NotificationHelper.showBudgetAlert(ctx, alert(BudgetThreshold.WARNING, 850_000));
        NotificationHelper.showBudgetAlert(ctx, alert(BudgetThreshold.EXCEEDED, 1_150_000));

        StatusBarNotification[] active = nm.getActiveNotifications();
        assertEquals(2, active.length);          // hai cảnh báo cùng danh mục thay thế nhau
        boolean hasReminder = false;
        for (StatusBarNotification n : active) {
            if (n.getId() == NotificationHelper.ID_REMINDER) hasReminder = true;
        }
        assertTrue(hasReminder);
    }

    // ------------------------------------------------------------------ Lịch nhắc nhở

    private WorkInfo.State state() throws Exception {
        List<WorkInfo> infos = WorkManager.getInstance(ctx)
                .getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get();
        if (infos.isEmpty()) return null;
        return infos.get(0).getState();
    }

    @Test
    public void schedule_enqueuesOneWork_cancelRemovesIt() throws Exception {
        ReminderScheduler.schedule(ctx, 20, 0);
        assertEquals(WorkInfo.State.ENQUEUED, state());

        ReminderScheduler.schedule(ctx, 7, 30);                      // đổi giờ: vẫn chỉ một work
        List<WorkInfo> infos = WorkManager.getInstance(ctx)
                .getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get();
        long active = 0;
        for (WorkInfo i : infos) if (!i.getState().isFinished()) active++;
        assertEquals(1, active);

        ReminderScheduler.cancel(ctx);
        WorkInfo.State s = state();
        assertTrue(s == null || s == WorkInfo.State.CANCELLED);
    }

    @Test
    public void ensureScheduled_onlyWhenEnabled() throws Exception {
        AppSettings.setReminder(ctx, false, 20, 0);
        ReminderScheduler.cancel(ctx);
        ReminderScheduler.ensureScheduled(ctx);
        WorkInfo.State off = state();
        assertTrue(off == null || off == WorkInfo.State.CANCELLED);

        AppSettings.setReminder(ctx, true, 20, 0);
        ReminderScheduler.ensureScheduled(ctx);
        assertEquals(WorkInfo.State.ENQUEUED, state());
    }

    @Test
    public void reminderSettings_roundTrip() {
        AppSettings.setReminder(ctx, true, 6, 45);
        assertTrue(AppSettings.isReminderEnabled(ctx));
        assertEquals(6, AppSettings.getReminderHour(ctx));
        assertEquals(45, AppSettings.getReminderMinute(ctx));
    }
}
