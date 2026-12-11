package com.example.btlandroi.notification;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.data.dao.BudgetDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.repository.BudgetRepository;
import com.example.btlandroi.util.PeriodUtils;

import java.util.Calendar;

/**
 * Kiểm tra ngân sách sau khi lưu một giao dịch CHI (T4.7). Chủ sở hữu: TV4.
 * Giữ nguyên chữ ký checkAfterSave (hợp đồng A.4); TV1 gọi ở LUỒNG NỀN.
 *
 * Quy trình: tìm ngân sách của danh mục trong THÁNG CỦA GIAO DỊCH → tính số đã chi → xác định mức
 * (BudgetThreshold) → chỉ khi mức cao hơn mức đã báo trong tháng mới tạo cảnh báo.
 * Giai đoạn F tạo và ghi nhớ cảnh báo; hiển thị thông báo hệ thống do NotificationHelper (giai đoạn G).
 */
public final class BudgetChecker {

    private static final String TAG = "BudgetChecker";

    /** Cảnh báo cần hiển thị. */
    public static final class Alert {
        public final long categoryId;
        public final String categoryName;
        public final int level;          // BudgetThreshold.WARNING hoặc EXCEEDED
        public final long spent;
        public final long limit;
        public final int month;
        public final int year;

        Alert(long categoryId, String categoryName, int level, long spent, long limit, int month, int year) {
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.level = level;
            this.spent = spent;
            this.limit = limit;
            this.month = month;
            this.year = year;
        }
    }

    /** Nơi nhận cảnh báo; giai đoạn G gắn NotificationHelper vào đây. */
    public interface Notifier {
        void notifyBudget(@NonNull Context ctx, @NonNull Alert alert);
    }

    private static volatile Notifier notifier = (ctx, a) ->
            Log.d(TAG, "Cảnh báo ngân sách (chưa có thông báo hệ thống): " + a.categoryName
                    + " mức " + a.level + " " + a.spent + "/" + a.limit);

    /** Khóa "danh mục" của ngân sách tổng trong BudgetAlertStore (id danh mục thật luôn > 0). */
    public static final long TOTAL_KEY = 0;

    private BudgetChecker() { }

    public static void setNotifier(@NonNull Notifier n) { notifier = n; }

    public static void checkAfterSave(@NonNull Context ctx, @NonNull TransactionEntity t) {
        Context app = ctx.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(app);
        Levels levels = new PrefsLevels(app);
        Alert alert = evaluate(db, levels, t);
        if (alert != null) notifier.notifyBudget(app, alert);
        Alert total = evaluateTotal(db, levels, t, app.getString(com.example.btlandroi.R.string.budget_total_name));
        if (total != null) notifier.notifyBudget(app, total);
    }

    /** Ngân sách tổng của tháng (v4): như evaluate() nhưng tính trên mọi khoản chi. */
    @Nullable
    public static Alert evaluateTotal(@NonNull AppDatabase db, @NonNull Levels levels,
                                      @NonNull TransactionEntity t, @NonNull String name) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t.date);
        int month = c.get(Calendar.MONTH) + 1;
        int year = c.get(Calendar.YEAR);
        com.example.btlandroi.data.entity.MonthBudget mb = db.monthBudgetDao().getSync(year, month);
        if (mb == null) return null;
        PeriodUtils.Range r = BudgetRepository.monthRange(month, year);
        long spent = db.statsDao().sumByTypeSync(com.example.btlandroi.util.Constants.TYPE_EXPENSE, r.from, r.to);
        int toNotify = BudgetThreshold.levelToNotify(BudgetThreshold.levelOf(spent, mb.amountLimit),
                levels.get(TOTAL_KEY, month, year));
        if (toNotify == BudgetThreshold.OK) return null;
        levels.set(TOTAL_KEY, month, year, toNotify);
        return new Alert(TOTAL_KEY, name, toNotify, spent, mb.amountLimit, month, year);
    }

    /** Nơi lưu mức đã báo; tách ra để test không cần Context. */
    public interface Levels {
        int get(long categoryId, int month, int year);
        void set(long categoryId, int month, int year, int level);
    }

    private static final class PrefsLevels implements Levels {
        private final Context ctx;
        PrefsLevels(Context ctx) { this.ctx = ctx; }
        @Override public int get(long c, int m, int y) { return BudgetAlertStore.getLevel(ctx, c, m, y); }
        @Override public void set(long c, int m, int y, int l) { BudgetAlertStore.setLevel(ctx, c, m, y, l); }
    }

    /**
     * Phần lõi, kiểm thử được: trả cảnh báo mới (và ghi nhớ mức) hoặc null nếu không cần báo.
     * Chỉ chạy ở luồng nền / trong test.
     */
    @Nullable
    public static Alert evaluate(@NonNull AppDatabase db, @NonNull Levels levels, @NonNull TransactionEntity t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t.date);
        int month = c.get(Calendar.MONTH) + 1;
        int year = c.get(Calendar.YEAR);

        BudgetDao dao = db.budgetDao();
        Budget b = dao.findSync(t.categoryId, month, year);
        if (b == null) return null;

        PeriodUtils.Range r = BudgetRepository.monthRange(month, year);
        long spent = dao.spentSync(t.categoryId, r.from, r.to);
        long limit = b.amountLimit + BudgetRepository.carrySync(db, b);   // v4: cộng phần dư tháng trước
        int current = BudgetThreshold.levelOf(spent, limit);
        int last = levels.get(t.categoryId, month, year);
        int toNotify = BudgetThreshold.levelToNotify(current, last);
        if (toNotify == BudgetThreshold.OK) return null;

        levels.set(t.categoryId, month, year, toNotify);
        com.example.btlandroi.data.entity.Category cat = db.categoryDao().getByIdSync(t.categoryId);
        return new Alert(t.categoryId, cat == null ? "" : cat.name, toNotify, spent, limit, month, year);
    }
}
