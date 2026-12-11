package com.example.btlandroi.data.repository;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Debt;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.DebtWithPaid;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.Currencies;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Sổ vay nợ (v4). Mọi thao tác ghi chạy trên diskIO, trong MỘT transaction của Room: khoản nợ và
 * giao dịch đi kèm luôn được lưu cùng nhau. Callback ở luồng chính (0 = thành công).
 *
 * Giao dịch tạo ra thuộc các danh mục thường (không phải danh mục hệ thống) "Cho vay", "Đi vay",
 * "Thu nợ", "Trả nợ"; thiếu thì tự tạo. Chỉ ví VND được dùng (khoản nợ tính bằng đồng).
 */
public class DebtRepository {

    /** Tên danh mục tự tạo; giữ cố định để lần sau tìm lại đúng danh mục. */
    static final String CAT_LEND = "Cho vay";
    static final String CAT_BORROW = "Đi vay";
    static final String CAT_COLLECT = "Thu nợ";
    static final String CAT_REPAY = "Trả nợ";

    @Nullable private final Application app;
    private final AppDatabase db;

    public DebtRepository(@NonNull Application app) {
        this.app = app;
        this.db = AppDatabase.getInstance(app);
    }

    @VisibleForTesting
    public DebtRepository(@NonNull AppDatabase db) {
        this.app = null;
        this.db = db;
    }

    public LiveData<List<DebtWithPaid>> getAll() {
        return db.debtDao().getAll();
    }

    /** Ví dùng được cho vay nợ: chỉ ví VND. Đọc ở luồng nền, trả về luồng chính. */
    public void loadVndWallets(@NonNull java.util.function.Consumer<List<Wallet>> cb) {
        AppExecutors.diskIO().execute(() -> {
            List<Wallet> out = new ArrayList<>();
            for (Wallet w : db.walletDao().getAllSync()) if (Currencies.isVnd(w.currency)) out.add(w);
            AppExecutors.mainThread().execute(() -> cb.accept(out));
        });
    }

    // ------------------------------------------------------------------ Tạo, sửa, xóa

    /**
     * Tạo khoản nợ. {@code walletId} > 0: ghi luôn giao dịch gốc vào ví (cho vay = chi, đi vay = thu).
     */
    public void create(@NonNull Debt d, long walletId, @NonNull IntConsumer cb) {
        AppExecutors.diskIO().execute(() -> post(cb, createSync(d, walletId, System.currentTimeMillis())));
    }

    @StringRes
    public int createSync(@NonNull Debt d, long walletId, long now) {
        int err = validate(d);
        if (err != 0) return err;
        int[] out = {0};
        db.runInTransaction(() -> {
            if (walletId > 0 && !isVndWallet(walletId)) { out[0] = R.string.debt_error_wallet; return; }
            d.createdAt = now;
            d.id = db.debtDao().insert(d);
            if (walletId > 0) {
                boolean lend = d.direction == Debt.LEND;
                insertTx(d, walletId, d.amount,
                        lend ? Constants.TYPE_EXPENSE : Constants.TYPE_INCOME,
                        lend ? CAT_LEND : CAT_BORROW, now);
            }
        });
        return out[0];
    }

    /** Sửa người, số tiền gốc, hạn, ghi chú (không đổi chiều vay/cho vay). */
    public void update(@NonNull Debt d, @NonNull IntConsumer cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = validate(d);
            if (err == 0) db.debtDao().update(d);
            post(cb, err);
        });
    }

    /** Xóa khoản nợ, GIỮ các giao dịch đã ghi (chỉ bỏ liên kết) để số dư ví không đổi. */
    public void delete(@NonNull Debt d, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            db.runInTransaction(() -> {
                db.debtDao().unlinkTransactions(d.id);
                db.debtDao().delete(d);
            });
            AppExecutors.mainThread().execute(onDone);
        });
    }

    // ------------------------------------------------------------------ Trả nợ

    /**
     * Ghi một lần trả: người ta trả mình (cho vay → THU "Thu nợ") hoặc mình trả người ta
     * (đi vay → CHI "Trả nợ"). Không cho trả quá số còn nợ.
     */
    public void recordPayment(long debtId, long amount, long walletId, @NonNull IntConsumer cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = recordPaymentSync(debtId, amount, walletId, System.currentTimeMillis());
            post(cb, err);
        });
    }

    @StringRes
    public int recordPaymentSync(long debtId, long amount, long walletId, long now) {
        int[] out = {0};
        TransactionEntity[] created = {null};
        db.runInTransaction(() -> {
            DebtWithPaid d = db.debtDao().getWithPaidSync(debtId);
            if (d == null) { out[0] = R.string.debt_error_missing; return; }
            if (amount <= 0) { out[0] = R.string.debt_error_amount; return; }
            if (amount > d.remaining()) { out[0] = R.string.debt_error_overpay; return; }
            if (walletId <= 0 || !isVndWallet(walletId)) { out[0] = R.string.debt_error_wallet; return; }
            boolean lend = d.debt.direction == Debt.LEND;
            created[0] = insertTx(d.debt, walletId, amount,
                    lend ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE,
                    lend ? CAT_COLLECT : CAT_REPAY, now);
        });
        // Trả nợ là khoản chi: kiểm tra ngân sách như mọi khoản chi khác.
        if (out[0] == 0 && app != null && created[0] != null && created[0].type == Constants.TYPE_EXPENSE) {
            try {
                BudgetChecker.checkAfterSave(app, created[0]);
            } catch (RuntimeException e) {
                Log.e("Debt", "BudgetChecker lỗi, bỏ qua", e);
            }
        }
        return out[0];
    }

    // ------------------------------------------------------------------ Nội bộ

    @StringRes
    static int validate(@NonNull Debt d) {
        d.person = NameRules.clean(d.person);
        if (d.person.isEmpty()) return R.string.debt_error_person;
        if (d.person.length() > 40) return R.string.debt_error_person;
        if (d.amount <= 0 || d.amount > 999_999_999_999_999L) return R.string.debt_error_amount;
        if (d.direction != Debt.LEND && d.direction != Debt.BORROW) return R.string.debt_error_amount;
        return 0;
    }

    private boolean isVndWallet(long walletId) {
        Wallet w = db.walletDao().getByIdSync(walletId);
        return w != null && Currencies.isVnd(w.currency);
    }

    private TransactionEntity insertTx(@NonNull Debt d, long walletId, long amount, int type,
                                       @NonNull String categoryName, long date) {
        TransactionEntity t = new TransactionEntity();
        t.amount = amount;
        t.amountVnd = amount;
        t.type = type;
        t.categoryId = ensureCategory(categoryName, type);
        t.walletId = walletId;
        t.date = date;
        t.note = d.person;
        t.debtId = d.id;
        t.id = db.transactionDao().insert(t);
        return t;
    }

    private long ensureCategory(@NonNull String name, int type) {
        Long id = db.debtDao().categoryIdByName(name, type);
        if (id != null) return id;
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.iconName = "ic_cat_debt";
        c.colorCode = type == Constants.TYPE_EXPENSE ? 0xFF8E24AA : 0xFF00897B;
        c.isSystem = false;
        c.isDefault = false;
        return db.categoryDao().insert(c);
    }

    private static void post(@NonNull IntConsumer cb, int err) {
        AppExecutors.mainThread().execute(() -> cb.accept(err));
    }
}
