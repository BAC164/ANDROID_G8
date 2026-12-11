package com.example.btlandroi.data.repository;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Template;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.model.TemplateDetail;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;

import java.util.Calendar;
import java.util.List;
import java.util.function.Consumer;

/** Mẫu giao dịch (v4): lưu, xóa, gợi ý theo giờ và thêm giao dịch bằng một chạm. */
public class TemplateRepository {

    /** Gợi ý dựa trên lịch sử 60 ngày gần nhất. */
    static final long HISTORY_MS = 60L * 24 * 60 * 60 * 1000;

    private final Application app;
    private final AppDatabase db;

    public TemplateRepository(@NonNull Application app) {
        this.app = app;
        this.db = AppDatabase.getInstance(app);
    }

    /** Mẫu sắp theo mức hay dùng quanh giờ hiện tại. */
    public LiveData<List<TemplateDetail>> suggestedNow() {
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return db.templateDao().suggested(hour, now - HISTORY_MS);
    }

    /** Lưu mẫu ở luồng nền; callback ở luồng chính (0 = thành công). */
    public void save(@NonNull Template t, @NonNull Consumer<Integer> cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = 0;
            t.name = t.name.trim();
            if (t.name.isEmpty()) err = R.string.template_error_name;
            else if (t.amount <= 0 || t.categoryId <= 0 || t.walletId <= 0) err = R.string.template_error_incomplete;
            else if (t.id == 0) t.id = db.templateDao().insert(t);
            else db.templateDao().update(t);
            int result = err;
            AppExecutors.mainThread().execute(() -> cb.accept(result));
        });
    }

    public void delete(@NonNull Template t, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            db.templateDao().delete(t);
            AppExecutors.mainThread().execute(onDone);
        });
    }

    /**
     * Thêm giao dịch từ mẫu, thời điểm = bây giờ. Callback ở luồng chính nhận giao dịch đã lưu (để
     * hoàn tác). Khoản chi thì kiểm tra ngân sách như khi lưu bằng form.
     */
    public void addFromTemplate(@NonNull Template tp, @NonNull Consumer<TransactionEntity> cb) {
        AppExecutors.diskIO().execute(() -> {
            TransactionEntity t = new TransactionEntity();
            t.type = tp.type;
            t.amount = tp.amount;
            t.categoryId = tp.categoryId;
            t.walletId = tp.walletId;
            t.note = tp.note;
            t.tags = tp.tags;
            t.date = System.currentTimeMillis();
            t.id = db.transactionDao().insert(t);
            if (t.type == Constants.TYPE_EXPENSE) {
                try {
                    BudgetChecker.checkAfterSave(app, t);
                } catch (RuntimeException e) {
                    Log.e("Template", "BudgetChecker lỗi, bỏ qua", e);
                }
            }
            AppExecutors.mainThread().execute(() -> cb.accept(t));
        });
    }

    public void undoAdd(@NonNull TransactionEntity t) {
        AppExecutors.diskIO().execute(() -> db.transactionDao().delete(t));
    }

    /** @return mã chuỗi lỗi hoặc 0. */
    @StringRes
    public static int validateName(@NonNull String name) {
        return name.trim().isEmpty() ? R.string.template_error_name : 0;
    }
}
