package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.BudgetDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.model.BudgetWithSpent;
import com.example.btlandroi.notification.BudgetAlertStore;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;

import java.util.Calendar;
import java.util.List;

/**
 * Cổng dữ liệu ngân sách (T4.5). Chủ sở hữu: TV4.
 * Mỗi (danh mục, tháng, năm) chỉ có một ngân sách; chỉ danh mục CHI, không phải danh mục hệ thống.
 * Hàm ghi chạy trên diskIO, callback ở luồng chính (0 = thành công).
 */
public class BudgetRepository {

    public interface Callback {
        void onResult(@StringRes int errorRes);
    }

    private final Application app;
    private final AppDatabase db;
    private final BudgetDao dao;

    public BudgetRepository(@NonNull Application app) {
        this.app = app;
        this.db = AppDatabase.getInstance(app);
        this.dao = db.budgetDao();
    }

    /** Dùng trong test. */
    public BudgetRepository(@NonNull AppDatabase db) {
        this.app = null;
        this.db = db;
        this.dao = db.budgetDao();
    }

    /** Khoảng thời gian của tháng {@code month} (1–12) năm {@code year}, theo giờ địa phương. */
    @NonNull
    public static PeriodUtils.Range monthRange(int month, int year) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, 1, 12, 0, 0);
        return PeriodUtils.of(PeriodUtils.PeriodType.MONTH, c.getTimeInMillis());
    }

    /** Ngân sách của tháng kèm đã chi và phần dư tháng trước (nếu bật rollover). */
    public LiveData<List<BudgetWithSpent>> getWithSpent(int month, int year) {
        PeriodUtils.Range r = monthRange(month, year);
        int pm = month == 1 ? 12 : month - 1, py = month == 1 ? year - 1 : year;
        PeriodUtils.Range p = monthRange(pm, py);
        return dao.getWithSpentAndCarry(month, year, r.from, r.to, pm, py, p.from, p.to);
    }

    /** Phần dư tháng trước của một ngân sách (0 nếu không bật rollover). Luồng nền. */
    public static long carrySync(@NonNull AppDatabase db, @NonNull Budget b) {
        if (!b.rollover) return 0;
        int pm = b.month == 1 ? 12 : b.month - 1, py = b.month == 1 ? b.year - 1 : b.year;
        PeriodUtils.Range r = monthRange(b.month, b.year);
        PeriodUtils.Range p = monthRange(pm, py);
        for (BudgetWithSpent x : db.budgetDao().getWithSpentAndCarrySync(b.month, b.year, r.from, r.to,
                pm, py, p.from, p.to)) {
            if (x.budget.id == b.id) return x.carry;
        }
        return 0;
    }

    // ------------------------------------------------------------------ Ngân sách tổng (v4)

    public LiveData<com.example.btlandroi.data.entity.MonthBudget> monthBudget(int month, int year) {
        return db.monthBudgetDao().get(year, month);
    }

    /** Tổng chi (không gồm chuyển khoản) của tháng, dùng cho ngân sách tổng. */
    public LiveData<Long> monthSpent(int month, int year) {
        PeriodUtils.Range r = monthRange(month, year);
        return db.statsDao().sumByType(Constants.TYPE_EXPENSE, r.from, r.to);
    }

    /** limit ≤ 0: xóa ngân sách tổng của tháng. */
    public void saveMonthBudget(int month, int year, long limit, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            if (limit <= 0) {
                db.monthBudgetDao().delete(year, month);
            } else {
                com.example.btlandroi.data.entity.MonthBudget m = new com.example.btlandroi.data.entity.MonthBudget();
                m.year = year;
                m.month = month;
                m.amountLimit = limit;
                db.monthBudgetDao().upsert(m);
            }
            if (app != null) BudgetAlertStore.reset(app, BudgetChecker.TOTAL_KEY, month, year);
            AppExecutors.mainThread().execute(onDone);
        });
    }

    /** Danh mục chi người dùng chọn được khi tạo ngân sách. */
    public LiveData<List<Category>> expenseCategories() {
        return db.categoryDao().getByType(Constants.TYPE_EXPENSE);
    }

    public void save(@NonNull Budget b, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = saveSync(b);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    public int saveSync(@NonNull Budget b) {
        if (b.categoryId <= 0) return R.string.budget_error_category;
        if (b.amountLimit <= 0) return R.string.budget_error_amount;
        if (b.month < 1 || b.month > 12 || b.year < 2000) return R.string.budget_error_month;
        Category c = db.categoryDao().getByIdSync(b.categoryId);
        if (c == null || c.isSystem || c.type != Constants.TYPE_EXPENSE) return R.string.budget_error_category;
        Budget existing = dao.findSync(b.categoryId, b.month, b.year);
        if (existing != null && existing.id != b.id) return R.string.budget_error_duplicate;
        if (b.id == 0) b.id = dao.insert(b);
        else dao.update(b);
        // Đổi hạn mức thì cho phép cảnh báo lại từ đầu.
        if (app != null) BudgetAlertStore.reset(app, b.categoryId, b.month, b.year);
        return 0;
    }

    public void delete(@NonNull Budget b, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            dao.delete(b);
            if (app != null) BudgetAlertStore.reset(app, b.categoryId, b.month, b.year);
            AppExecutors.mainThread().execute(onDone);
        });
    }
}
