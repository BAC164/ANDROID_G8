package com.example.btlandroi.ui.wallet;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.data.repository.WalletRepository;

import java.util.List;

/**
 * ViewModel màn Ví (T2.8). Chủ sở hữu: TV2.
 * Số dư và tổng tài sản đều suy ra từ danh sách ví kèm số dư (truy vấn tính động).
 */
public class WalletViewModel extends AndroidViewModel {

    private final WalletRepository repo;
    public final LiveData<List<WalletWithBalance>> wallets;
    /** Tổng tài sản = Σ số dư các ví. */
    public final LiveData<Long> total;

    public WalletViewModel(@NonNull Application app) {
        super(app);
        repo = new WalletRepository(app);
        wallets = repo.getAllWithBalance();
        total = Transformations.map(wallets, list -> {
            long sum = 0;
            if (list != null) for (WalletWithBalance w : list) sum += w.balance;
            return sum;
        });
    }

    public void save(@NonNull Wallet w, @NonNull WalletRepository.Callback cb) { repo.save(w, cb); }

    public void delete(@NonNull Wallet w, @NonNull WalletRepository.Callback cb) { repo.delete(w, cb); }

    public void countTransactions(long walletId, @NonNull java.util.function.IntConsumer cb) {
        repo.countTransactions(walletId, cb);
    }

    public void delete(@NonNull Wallet w, long moveToId, @NonNull WalletRepository.Callback cb) {
        repo.delete(w, moveToId, cb);
    }

    public void transfer(long fromId, long toId, long amount, long date, String noteOut, String noteIn,
                         @NonNull WalletRepository.Callback cb) {
        repo.transfer(fromId, toId, amount, date, noteOut, noteIn, cb);
    }
}
