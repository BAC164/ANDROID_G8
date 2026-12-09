package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.model.RecurringDetail;
import com.example.btlandroi.util.AppExecutors;

import java.util.List;

/** Giao dịch định kỳ: ghi ở luồng nền, callback về luồng chính (0 = thành công). */
public class RecurringRepository {

    private final AppDatabase db;

    public RecurringRepository(@NonNull Application app) { this(AppDatabase.getInstance(app)); }

    public RecurringRepository(@NonNull AppDatabase db) { this.db = db; }

    public LiveData<List<RecurringDetail>> getAll() { return db.recurringDao().getAllDetail(); }

    /** @return 0 nếu lưu được, ngược lại mã chuỗi lỗi. */
    @StringRes
    public int saveSync(@NonNull Recurring r) {
        if (r.amount <= 0) return R.string.recurring_error_amount;
        if (r.amount > 999_999_999_999_999L) return R.string.recurring_error_amount;
        if (r.categoryId <= 0 || r.walletId <= 0) return R.string.recurring_error_pick;
        if (r.frequency < Recurring.DAILY || r.frequency > Recurring.MONTHLY) return R.string.recurring_error_pick;
        if (r.nextDue <= 0) return R.string.recurring_error_date;
        if (r.id == 0) r.id = db.recurringDao().insert(r);
        else db.recurringDao().update(r);
        return 0;
    }

    public void save(@NonNull Recurring r, @NonNull WalletRepository.Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err;
            try {
                err = saveSync(r);
            } catch (RuntimeException e) {          // ví/danh mục vừa bị xóa (vi phạm khóa ngoại)
                err = R.string.recurring_error_pick;
            }
            int result = err;
            AppExecutors.mainThread().execute(() -> cb.onResult(result));
        });
    }

    public void delete(@NonNull Recurring r, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            db.recurringDao().delete(r);
            AppExecutors.mainThread().execute(onDone);
        });
    }

    public void setActive(@NonNull Recurring r, boolean active) {
        AppExecutors.diskIO().execute(() -> {
            r.active = active;
            db.recurringDao().update(r);
        });
    }
}
