package com.example.btlandroi.data.model;

import androidx.room.Embedded;

import com.example.btlandroi.data.entity.Wallet;

/**
 * Ví kèm số dư hiện tại (T2.8). Chủ sở hữu: TV2.
 * balance = initialBalance + Σ thu − Σ chi của ví, tính động bằng truy vấn nên sửa/xóa giao dịch
 * không bao giờ làm lệch số dư.
 */
public class WalletWithBalance {

    @Embedded
    public Wallet wallet;

    public long balance;
}
