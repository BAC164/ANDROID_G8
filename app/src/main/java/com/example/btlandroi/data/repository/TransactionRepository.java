package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.data.dao.TransactionDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.util.AppExecutors;

import java.util.List;
import java.util.function.Consumer;

/**
 * Cổng truy cập dữ liệu giao dịch cho tầng ViewModel (T1.6). Chủ sở hữu: TV1.
 *
 * Quy tắc luồng:
 *  - Đọc: trả LiveData, Room tự chạy ở luồng nền và tự phát lại khi bảng đổi.
 *  - Ghi: LUÔN chạy trên AppExecutors.diskIO(). Callback onDone cũng chạy ở luồng nền:
 *    muốn cập nhật giao diện thì dùng postValue() hoặc AppExecutors.mainThread().
 */
public class TransactionRepository {

    private final TransactionDao dao;

    @Nullable private final AppDatabase db;

    public TransactionRepository(Application app) {
        this.db = AppDatabase.getInstance(app);
        this.dao = db.transactionDao();
    }

    /** Dùng trong test: truyền DAO của CSDL in-memory. */
    public TransactionRepository(TransactionDao dao) {
        this.db = null;
        this.dao = dao;
    }

    /** Xóa cả cặp chuyển khoản (luồng nền); callback nhận số dòng đã xóa (2 nếu đủ cặp). */
    public void deleteTransfer(long transferId, Consumer<Integer> callback) {
        AppExecutors.diskIO().execute(() -> callback.accept(dao.deleteTransferPair(transferId)));
    }

    /**
     * Luồng nền: nếu lưu khoản chi này làm số dư ví âm thì trả số dư dự kiến (âm), ngược lại null.
     * Cần AppDatabase nên chỉ có khi tạo repository bằng Application.
     */
    public void projectedBalanceIfNegative(TransactionEntity t, long editingId,
                                           Consumer<Long> callback) {
        AppExecutors.diskIO().execute(() -> {
            Long result = null;
            if (db != null) {
                com.example.btlandroi.data.model.WalletWithBalance w =
                        db.walletDao().getWithBalanceSync(t.walletId);
                TransactionEntity old = editingId > 0 ? dao.getByIdSync(editingId) : null;
                if (w != null && com.example.btlandroi.ui.transaction.BalanceRules.goesNegative(
                        w.balance, old, t.walletId, t.type, t.amount)) {
                    result = com.example.btlandroi.ui.transaction.BalanceRules.projected(
                            w.balance, old, t.walletId, t.type, t.amount);
                }
            }
            callback.accept(result);
        });
    }

    /** Danh mục thu + chi (không gồm hệ thống) và ví, đọc ở luồng nền, trả về luồng chính. */
    public void loadFilterOptions(java.util.function.BiConsumer<List<Category>, List<Wallet>> cb) {
        AppExecutors.diskIO().execute(() -> {
            List<Category> cats = new java.util.ArrayList<>(dao.pickableCategoriesSync(com.example.btlandroi.util.Constants.TYPE_EXPENSE));
            cats.addAll(dao.pickableCategoriesSync(com.example.btlandroi.util.Constants.TYPE_INCOME));
            List<Wallet> wallets = dao.pickableWalletsSync();
            AppExecutors.mainThread().execute(() -> cb.accept(cats, wallets));
        });
    }

    /** Thẻ dùng nhiều gần đây (tối đa {@code limit}), đọc ở luồng nền; callback ở luồng nền. */
    public void loadRecentTags(int limit, Consumer<List<String>> cb) {
        AppExecutors.diskIO().execute(() -> {
            List<String> out = new java.util.ArrayList<>();
            for (com.example.btlandroi.util.TagStats.Total t
                    : com.example.btlandroi.util.TagStats.aggregate(dao.recentTagRowsSync())) {
                if (out.size() >= limit) break;
                out.add(t.tag);
            }
            cb.accept(out);
        });
    }

    // ------------------------------------------------------------------ Đọc

    /** Hợp đồng A.4. */
    public LiveData<List<TransactionDetail>> getByRange(long from, long to) {
        return dao.getByRange(from, to);
    }

    public LiveData<TransactionEntity> getById(long id) {
        return dao.getById(id);
    }

    /** Đọc một giao dịch ở luồng nền; callback chạy ở luồng nền, nhận null nếu không tồn tại. */
    public void loadById(long id, Consumer<TransactionEntity> callback) {
        AppExecutors.diskIO().execute(() -> callback.accept(dao.getByIdSync(id)));
    }

    /** Danh mục chọn được trong form (không gồm danh mục hệ thống "Chuyển khoản"). */
    public LiveData<List<Category>> pickableCategories(int type) {
        return dao.pickableCategories(type);
    }

    public LiveData<List<Wallet>> pickableWallets() {
        return dao.pickableWallets();
    }

    // ------------------------------------------------------------------ Ghi

    /** Hợp đồng A.4 (đã đổi Transaction → TransactionEntity). */
    public void insert(TransactionEntity t, @Nullable Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            t.id = dao.insert(t);
            if (onDone != null) onDone.run();
        });
    }

    public void update(TransactionEntity t, @Nullable Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            dao.update(t);
            if (onDone != null) onDone.run();
        });
    }

    public void delete(TransactionEntity t, @Nullable Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            dao.delete(t);
            if (onDone != null) onDone.run();
        });
    }
}
