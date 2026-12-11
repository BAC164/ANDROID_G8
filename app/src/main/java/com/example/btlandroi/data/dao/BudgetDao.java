package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.model.BudgetWithSpent;

import java.util.List;

/**
 * Thao tác trên bảng budgets (T4.5). Chủ sở hữu: TV4.
 * Hàm insert trả về long được test khác dùng, giữ nguyên.
 * Hàm không trả LiveData chỉ được gọi ở luồng nền.
 */
@Dao
public interface BudgetDao {

    /** Số đã chi = Σ giao dịch CHI (type = 0) của danh mục trong khoảng đóng [from, to]. */
    String SPENT_SUBQUERY = "COALESCE((SELECT SUM(t.amountVnd) FROM transactions t " +
            "WHERE t.categoryId = b.categoryId AND t.type = 0 AND t.date BETWEEN :from AND :to), 0)";

    /**
     * Phần dư tháng trước (v4): nếu ngân sách bật rollover và tháng trước có ngân sách cùng danh mục
     * thì = max(0, hạn mức tháng trước − đã chi tháng trước). Chỉ tính MỘT tháng, không cộng dồn.
     */
    String CARRY = "CASE WHEN b.rollover = 1 THEN MAX(0, COALESCE((SELECT pb.amountLimit - " +
            "COALESCE((SELECT SUM(t2.amountVnd) FROM transactions t2 WHERE t2.categoryId = pb.categoryId " +
            "AND t2.type = 0 AND t2.date BETWEEN :prevFrom AND :prevTo), 0) " +
            "FROM budgets pb WHERE pb.categoryId = b.categoryId AND pb.month = :prevMonth AND pb.year = :prevYear), 0)) " +
            "ELSE 0 END";

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent, " + CARRY + " AS carry " +
            "FROM budgets b JOIN categories c ON c.id = b.categoryId " +
            "WHERE b.month = :month AND b.year = :year ORDER BY c.name")
    LiveData<List<BudgetWithSpent>> getWithSpentAndCarry(int month, int year, long from, long to,
                                                         int prevMonth, int prevYear, long prevFrom, long prevTo);

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent, " + CARRY + " AS carry " +
            "FROM budgets b JOIN categories c ON c.id = b.categoryId " +
            "WHERE b.month = :month AND b.year = :year ORDER BY c.name")
    List<BudgetWithSpent> getWithSpentAndCarrySync(int month, int year, long from, long to,
                                                  int prevMonth, int prevYear, long prevFrom, long prevTo);

    @Insert
    long insert(Budget b);

    @Update
    int update(Budget b);

    @Delete
    int delete(Budget b);

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent, 0 AS carry " +
            "FROM budgets b JOIN categories c ON c.id = b.categoryId " +
            "WHERE b.month = :month AND b.year = :year ORDER BY c.name")
    LiveData<List<BudgetWithSpent>> getWithSpent(int month, int year, long from, long to);

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent, 0 AS carry " +
            "FROM budgets b JOIN categories c ON c.id = b.categoryId " +
            "WHERE b.month = :month AND b.year = :year ORDER BY c.name")
    List<BudgetWithSpent> getWithSpentSync(int month, int year, long from, long to);

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND month = :month AND year = :year")
    Budget findSync(long categoryId, int month, int year);

    @Query("SELECT * FROM budgets ORDER BY id")
    List<Budget> allSync();

    @Query("SELECT * FROM budgets WHERE id = :id")
    Budget getByIdSync(long id);

    /** Tổng chi của một danh mục trong khoảng [from, to] (dùng cho BudgetChecker). */
    @Query("SELECT COALESCE(SUM(amountVnd), 0) FROM transactions " +
            "WHERE categoryId = :categoryId AND type = 0 AND date BETWEEN :from AND :to")
    long spentSync(long categoryId, long from, long to);
}
