package com.example.btlandroi.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;

import com.example.btlandroi.data.entity.Category;

/**
 * DAO KHUNG do TV1 khai báo ở Sprint 0 để AppDatabase không phải sửa về sau.
 * Chủ sở hữu THẬT: TV2 (T2.5 – T2.7): thêm các truy vấn getByType, update, delete,
 * countTransactions... vào file này. GIỮ NGUYÊN hàm insert trả về long
 * (DefaultData và StatsDaoTest đang dùng).
 */
@Dao
public interface CategoryDao {

    @Insert
    long insert(Category c);
}
