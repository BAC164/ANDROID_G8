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
    String SPENT_SUBQUERY = "COALESCE((SELECT SUM(t.amount) FROM transactions t " +
            "WHERE t.categoryId = b.categoryId AND t.type = 0 AND t.date BETWEEN :from AND :to), 0)";

    @Insert
    long insert(Budget b);

    @Update
    int update(Budget b);

    @Delete
    int delete(Budget b);

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent " +
            "FROM budgets b JOIN categories c ON c.id = b.categoryId " +
            "WHERE b.month = :month AND b.year = :year ORDER BY c.name")
    LiveData<List<BudgetWithSpent>> getWithSpent(int month, int year, long from, long to);

    @Query("SELECT b.*, c.name AS categoryName, c.colorCode AS categoryColor, c.iconName AS categoryIcon, " +
            SPENT_SUBQUERY + " AS spent " +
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
    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions " +
            "WHERE categoryId = :categoryId AND type = 0 AND date BETWEEN :from AND :to")
    long spentSync(long categoryId, long from, long to);
}
