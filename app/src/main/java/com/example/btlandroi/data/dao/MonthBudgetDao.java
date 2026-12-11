package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.btlandroi.data.entity.MonthBudget;

import java.util.List;

/** Ngân sách tổng theo tháng (v4). */
@Dao
public interface MonthBudgetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(MonthBudget b);

    @Query("DELETE FROM month_budgets WHERE year = :year AND month = :month")
    int delete(int year, int month);

    @Query("SELECT * FROM month_budgets WHERE year = :year AND month = :month")
    LiveData<MonthBudget> get(int year, int month);

    @Query("SELECT * FROM month_budgets WHERE year = :year AND month = :month")
    MonthBudget getSync(int year, int month);

    @Query("SELECT * FROM month_budgets ORDER BY year, month")
    List<MonthBudget> allSync();
}
