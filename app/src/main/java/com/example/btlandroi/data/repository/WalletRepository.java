package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.WalletDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.ui.common.NameRules;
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

    public int deleteSync(Wallet w) {
        int[] err = {0};
        db.runInTransaction(() -> {
            if (dao.countTransactions(w.id) > 0) { err[0] = R.string.wallet_error_in_use; return; }
            if (dao.count() <= 1) { err[0] = R.string.wallet_error_last; return; }
            dao.delete(w);
        });
        return err[0];
    }
}
