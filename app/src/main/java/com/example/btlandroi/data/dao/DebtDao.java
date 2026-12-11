package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Debt;
import com.example.btlandroi.data.model.DebtWithPaid;

import java.util.List;

/**
 * Sổ vay nợ (v4). Số đã trả = Σ amountVnd của giao dịch có debtId = id và CHIỀU NGƯỢC với giao
 * dịch gốc (cho vay: gốc là chi, trả là thu; đi vay: gốc là thu, trả là chi).
 */
@Dao
public interface DebtDao {

    String WITH_PAID = "SELECT d.*, COALESCE((SELECT SUM(t.amountVnd) FROM transactions t " +
            "WHERE t.debtId = d.id AND t.type = (CASE d.direction WHEN 0 THEN 1 ELSE 0 END)), 0) AS paid " +
            "FROM debts d ";

    @Insert
    long insert(Debt d);

    @Update
    int update(Debt d);

    @Delete
    int delete(Debt d);

    /** Khoản còn nợ lên đầu, hạn gần trước (không có hạn xuống cuối), rồi mới nhất. */
    @Query(WITH_PAID + "ORDER BY (paid >= d.amount), (d.dueDate = 0), d.dueDate, d.createdAt DESC")
    LiveData<List<DebtWithPaid>> getAll();

    @Query(WITH_PAID + "WHERE d.id = :id")
    DebtWithPaid getWithPaidSync(long id);

    /** Khoản chưa trả xong, có hạn và hạn ≤ {@code until} (sắp đến hạn hoặc đã quá hạn). */
    @Query("SELECT * FROM (" + WITH_PAID + ") WHERE paid < amount AND dueDate > 0 AND dueDate <= :until")
    List<DebtWithPaid> dueBySync(long until);

    @Query("SELECT * FROM debts ORDER BY id")
    List<Debt> allSync();

    /** Xóa khoản nợ nhưng giữ giao dịch: bỏ liên kết trước. */
    @Query("UPDATE transactions SET debtId = 0 WHERE debtId = :debtId")
    int unlinkTransactions(long debtId);

    @Query("SELECT id FROM categories WHERE name = :name AND type = :type AND isSystem = 0 LIMIT 1")
    Long categoryIdByName(String name, int type);
}
