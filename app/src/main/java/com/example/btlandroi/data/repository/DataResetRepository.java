package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.db.DefaultData;
import com.example.btlandroi.util.AppExecutors;

/**
 * Xóa toàn bộ dữ liệu người dùng (T2.10). Chủ sở hữu: TV2.
 * Xóa mọi bảng rồi nạp lại dữ liệu mặc định (danh mục, ví "Tiền mặt") để app dùng tiếp được.
 */
public class DataResetRepository {

    private final AppDatabase db;
    @androidx.annotation.Nullable private final Application app;

    public DataResetRepository(@NonNull Application app) {
        this.db = AppDatabase.getInstance(app);
        this.app = app;
    }

    /** Dùng trong test (không có Application nên không xóa cờ cảnh báo). */
    public DataResetRepository(@NonNull AppDatabase db) {
        this.db = db;
        this.app = null;
    }

    /** Chạy ở luồng nền; {@code onDone} được gọi ở luồng chính. */
    public void resetAll(@NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            resetAllSync();
            AppExecutors.mainThread().execute(onDone);
        });
    }

    public void resetAllSync() {
        db.clearAllTables();
        DefaultData.seed(db);
        // Cờ "đã cảnh báo ngân sách" gắn với dữ liệu cũ nên cũng phải xóa.
        if (app != null) {
            com.example.btlandroi.notification.BudgetAlertStore.clearAll(app);
            com.example.btlandroi.insight.InsightStore.clearAll(app);
        }
    }
}
