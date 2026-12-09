package com.example.btlandroi.ui.recurring;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.RecurringDetail;
import com.example.btlandroi.data.repository.RecurringRepository;
import com.example.btlandroi.data.repository.WalletRepository;
import com.example.btlandroi.recurring.RecurringScheduler;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public class RecurringViewModel extends AndroidViewModel {

    private final Application app;
    private final RecurringRepository repo;
    public final LiveData<List<RecurringDetail>> items;

    public RecurringViewModel(@NonNull Application app) {
        super(app);
        this.app = app;
        repo = new RecurringRepository(app);
        items = repo.getAll();
    }

    /** Tải danh mục (thu + chi, không gồm hệ thống) và ví cho hộp thoại; callback ở luồng chính. */
    public void loadOptions(@NonNull BiConsumer<List<Category>, List<Wallet>> cb) {
        AppExecutors.diskIO().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            List<Category> cats = new ArrayList<>(db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE));
            cats.addAll(db.categoryDao().getByTypeSync(Constants.TYPE_INCOME));
            List<Wallet> wallets = db.walletDao().getAllSync();
            AppExecutors.mainThread().execute(() -> cb.accept(cats, wallets));
        });
    }

    public void save(@NonNull Recurring r, @NonNull WalletRepository.Callback cb) {
        repo.save(r, err -> {
            // Quy tắc đã đến hạn (ví dụ bắt đầu hôm nay): tạo giao dịch ngay thay vì chờ lần chạy sau.
            if (err == 0) RecurringScheduler.runNow(app);
            cb.onResult(err);
        });
    }

    public void delete(@NonNull Recurring r, @NonNull Runnable done) { repo.delete(r, done); }

    public void setActive(@NonNull Recurring r, boolean active) { repo.setActive(r, active); }
}
