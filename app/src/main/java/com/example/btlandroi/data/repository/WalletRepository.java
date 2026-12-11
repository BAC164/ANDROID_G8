package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.WalletDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.ui.wallet.TransferRules;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.Currencies;
import com.example.btlandroi.util.AppExecutors;

import java.util.ArrayList;
import java.util.List;

/**
 * Cổng dữ liệu ví (T2.8). Chủ sở hữu: TV2.
 * Mọi hàm ghi chạy trên diskIO; callback luôn ở luồng chính (0 = thành công).
 */
public class WalletRepository {

    public interface Callback {
        void onResult(@StringRes int errorRes);
    }

    private final AppDatabase db;
    private final WalletDao dao;

    public WalletRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public WalletRepository(AppDatabase db) {
        this.db = db;
        this.dao = db.walletDao();
    }

    public LiveData<List<WalletWithBalance>> getAllWithBalance() {
        return dao.getAllWithBalance();
    }

    public void save(@NonNull Wallet w, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = saveSync(w);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    public int saveSync(Wallet w) {
        w.name = NameRules.clean(w.name);
        List<String> others = new ArrayList<>();
        for (Wallet x : dao.getAllSync()) {
            if (x.id != w.id) others.add(x.name);
        }
        int err = NameRules.validate(w.name, others);
        if (err != 0) return err;
        if (w.initialBalance < 0) return R.string.wallet_error_negative;
        // v4: loại tiền và tỷ giá
        if (w.currency == null || w.currency.isEmpty()) w.currency = Currencies.VND;
        w.decimals = Currencies.decimals(w.currency);
        if (Currencies.isVnd(w.currency)) w.rateToVnd = 1;
        else if (!(w.rateToVnd > 0) || w.rateToVnd > 1e9) return R.string.wallet_error_rate;
        if (w.id != 0) {
            Wallet old = dao.getByIdSync(w.id);
            if (old != null && !Currencies.same(old.currency, w.currency) && dao.countTransactions(w.id) > 0) {
                return R.string.wallet_error_currency_locked;
            }
        }
        if (w.id == 0) w.id = dao.insert(w);
        else dao.update(w);
        return 0;
    }

    /** Ví còn giao dịch, hoặc là ví cuối cùng, thì không xóa được. */
    public void delete(@NonNull Wallet w, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = deleteSync(w);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    /** Đếm giao dịch của ví ở luồng nền, trả kết quả về luồng chính. */
    public void countTransactions(long walletId, @NonNull java.util.function.IntConsumer cb) {
        AppExecutors.diskIO().execute(() -> {
            int n = dao.countTransactions(walletId);
            AppExecutors.mainThread().execute(() -> cb.accept(n));
        });
    }

    /** Xóa ví; còn giao dịch thì chuyển sang ví moveToId (> 0, khác chính nó) rồi mới xóa. */
    public void delete(@NonNull Wallet w, long moveToId, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = deleteSync(w, moveToId);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    public int deleteSync(Wallet w, long moveToId) {
        int[] err = {0};
        db.runInTransaction(() -> {
            if (dao.count() <= 1) { err[0] = R.string.wallet_error_last; return; }
            if (dao.countTransactions(w.id) > 0) {
                Wallet dest = moveToId > 0 && moveToId != w.id ? dao.getByIdSync(moveToId) : null;
                if (dest == null) { err[0] = R.string.wallet_error_in_use; return; }
                // Chuyển giao dịch sang ví khác loại tiền sẽ sai số dư: không cho.
                if (!Currencies.same(dest.currency, w.currency)) { err[0] = R.string.wallet_error_currency_mismatch; return; }
                dao.moveTransactions(w.id, dest.id);
                // Số dư ban đầu của ví bị xóa gộp vào ví nhận, để tổng tài sản không bị lệch.
                dest.initialBalance += w.initialBalance;
                dao.update(dest);
            }
            dao.delete(w);
        });
        return err[0];
    }

    public int deleteSync(Wallet w) {
        int[] err = {0};
        db.runInTransaction(() -> {
            if (dao.countTransactions(w.id) > 0) { err[0] = R.string.wallet_error_in_use; return; }
            if (dao.count() <= 1) { err[0] = R.string.wallet_error_last; return; }
            dao.delete(w);
        });
        return err[0];
    }

    // ------------------------------------------------------------------ Chuyển tiền (T2.9)

    /**
     * Chuyển tiền giữa hai ví: ghi HAI giao dịch (chi ở ví nguồn, thu ở ví đích) thuộc danh mục
     * hệ thống "Chuyển khoản", trong MỘT transaction của Room. Lỗi giữa chừng thì cả hai cùng bị
     * hủy, không bao giờ ghi một nửa. Tổng tài sản không đổi; thống kê loại danh mục hệ thống.
     */
    public void transfer(long fromId, long toId, long amount, long date,
                         @Nullable String noteOut, @Nullable String noteIn, @NonNull Callback cb) {
        transfer(fromId, toId, amount, -1, date, noteOut, noteIn, cb);
    }

    /**
     * @param amountIn số tiền ví đích nhận được (đơn vị nhỏ nhất của loại tiền ví đích); chỉ dùng
     *                 khi hai ví khác loại tiền, cùng loại thì bỏ qua (nhận đúng {@code amount}).
     */
    public void transfer(long fromId, long toId, long amount, long amountIn, long date,
                         @Nullable String noteOut, @Nullable String noteIn, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err;
            try {
                err = transferSync(fromId, toId, amount, amountIn, date, noteOut, noteIn, null);
            } catch (RuntimeException e) {
                err = R.string.transfer_error_failed;
            }
            int result = err;
            AppExecutors.mainThread().execute(() -> cb.onResult(result));
        });
    }

    /**
     * @param faultAfterFirstInsert chỉ dùng trong test: chạy giữa hai lần ghi để mô phỏng lỗi.
     */
    @VisibleForTesting
    public int transferSync(long fromId, long toId, long amount, long date,
                            @Nullable String noteOut, @Nullable String noteIn,
                            @Nullable Runnable faultAfterFirstInsert) {
        return transferSync(fromId, toId, amount, -1, date, noteOut, noteIn, faultAfterFirstInsert);
    }

    /**
     * Hai ví khác loại tiền: ví nguồn bớt {@code amount}, ví đích nhận {@code amountIn}; HAI nửa
     * ghi cùng amountVnd (giá trị theo tỷ giá ví nguồn) để tổng tài sản quy VND không đổi.
     */
    @VisibleForTesting
    public int transferSync(long fromId, long toId, long amount, long amountIn, long date,
                            @Nullable String noteOut, @Nullable String noteIn,
                            @Nullable Runnable faultAfterFirstInsert) {
        int[] err = {0};
        db.runInTransaction(() -> {
            WalletWithBalance from = dao.getWithBalanceSync(fromId);
            WalletWithBalance to = dao.getWithBalanceSync(toId);
            if (from == null || to == null) { err[0] = R.string.transfer_error_pick_to; return; }
            err[0] = TransferRules.validate(fromId, toId, amount, from.balance);
            if (err[0] != 0) return;

            boolean same = Currencies.same(from.wallet.currency, to.wallet.currency);
            long received = same ? amount : amountIn;
            if (received <= 0 || received > 999_999_999_999_999L) {
                err[0] = R.string.transfer_error_received;
                return;
            }
            long vnd = Currencies.toVnd(amount, from.wallet.decimals, from.wallet.rateToVnd);

            long categoryId = ensureTransferCategory();
            TransactionEntity out = tx(categoryId, fromId, Constants.TYPE_EXPENSE, amount, date, noteOut);
            out.amountVnd = vnd;
            long outId = db.transactionDao().insert(out);
            out.id = outId;
            out.transferId = outId;       // mã nhóm = id của nửa chi
            db.transactionDao().update(out);
            if (faultAfterFirstInsert != null) faultAfterFirstInsert.run();
            TransactionEntity in = tx(categoryId, toId, Constants.TYPE_INCOME, received, date, noteIn);
            in.amountVnd = vnd;
            in.transferId = outId;
            db.transactionDao().insert(in);
        });
        return err[0];
    }

    private long ensureTransferCategory() {
        long id = dao.systemCategoryId();
        if (id > 0) return id;
        Category c = new Category();
        c.name = "Chuyển khoản";
        c.type = Constants.TYPE_EXPENSE;
        c.iconName = "ic_cat_transfer";
        c.colorCode = 0xFF90A4AE;
        c.isSystem = true;
        c.isDefault = true;
        return db.categoryDao().insert(c);
    }

    private static TransactionEntity tx(long categoryId, long walletId, int type, long amount,
                                        long date, @Nullable String note) {
        TransactionEntity t = new TransactionEntity();
        t.categoryId = categoryId;
        t.walletId = walletId;
        t.type = type;
        t.amount = amount;
        t.date = date;
        t.note = note;
        return t;
    }
}
