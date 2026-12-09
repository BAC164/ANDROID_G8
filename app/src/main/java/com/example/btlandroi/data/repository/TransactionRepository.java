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

    public TransactionRepository(Application app) {
        this(AppDatabase.getInstance(app).transactionDao());
    }

    /** Dùng trong test: truyền DAO của CSDL in-memory. */
    public TransactionRepository(TransactionDao dao) {
        this.dao = dao;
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
