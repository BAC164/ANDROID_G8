package com.example.btlandroi.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;

import com.example.btlandroi.data.entity.Budget;

/**
 * DAO KHUNG do TV1 khai báo ở Sprint 0. Chủ sở hữu THẬT: TV4 (T4.5):
 * thêm truy vấn BudgetWithSpent, update, delete...
 */
@Dao
public interface BudgetDao {

    @Insert
    long insert(Budget b);
}
