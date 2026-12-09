package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;

import java.util.List;

/**
 * Thao tác trên bảng wallets (T2.8, T2.9). Chủ sở hữu: TV2.
 * Hàm insert trả về long được DefaultData và StatsDaoTest dùng, giữ nguyên.
 * Hàm không trả LiveData chỉ được gọi ở luồng nền.
 */
@Dao
public interface WalletDao {

    String BALANCE_SELECT = "SELECT w.*, w.initialBalance + COALESCE((" +
            "SELECT SUM(CASE WHEN t.type = 1 THEN t.amount ELSE -t.amount END) " +
            "FROM transactions t WHERE t.walletId = w.id), 0) AS balance " +
            "FROM wallets w ";

    @Insert
    long insert(Wallet w);

    @Update
    int update(Wallet w);

    @Delete
    int delete(Wallet w);

    @Query(BALANCE_SELECT + "ORDER BY w.id")
    LiveData<List<WalletWithBalance>> getAllWithBalance();

    @Query(BALANCE_SELECT + "ORDER BY w.id")
    List<WalletWithBalance> getAllWithBalanceSync();

    @Query(BALANCE_SELECT + "WHERE w.id = :id")
    WalletWithBalance getWithBalanceSync(long id);

    @Query("SELECT * FROM wallets ORDER BY id")
    List<Wallet> getAllSync();

    @Query("SELECT * FROM wallets WHERE id = :id")
    Wallet getByIdSync(long id);

    @Query("SELECT COUNT(*) FROM wallets")
    int count();

    /** Chuyển toàn bộ giao dịch của ví này sang ví khác (trước khi xóa). */
    @Query("UPDATE transactions SET walletId = :toId WHERE walletId = :fromId")
    int moveTransactions(long fromId, long toId);

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId")
    int countTransactions(long walletId);

    /** id danh mục hệ thống "Chuyển khoản" (dùng cho chuyển tiền giữa ví), 0 nếu chưa có. */
    @Query("SELECT COALESCE((SELECT id FROM categories WHERE isSystem = 1 LIMIT 1), 0)")
    long systemCategoryId();
}
