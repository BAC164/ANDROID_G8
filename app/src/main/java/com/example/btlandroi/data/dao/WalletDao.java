package com.example.btlandroi.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;

import com.example.btlandroi.data.entity.Wallet;

/**
 * DAO KHUNG do TV1 khai báo ở Sprint 0. Chủ sở hữu THẬT: TV2 (T2.8, T2.9):
 * thêm truy vấn WalletWithBalance, update, delete... GIỮ NGUYÊN hàm insert trả về long
 * (DefaultData và StatsDaoTest đang dùng).
 */
@Dao
public interface WalletDao {

    @Insert
    long insert(Wallet w);
}
