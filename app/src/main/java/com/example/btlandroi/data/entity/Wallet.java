package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Ví / tài khoản (Tiền mặt, Ngân hàng, Ví điện tử). Chủ sở hữu: TV1.
 *
 * KHÔNG có cột balance: số dư được tính động = initialBalance + Σ thu − Σ chi
 * (WalletWithBalance của TV2), để sửa/xóa giao dịch không bao giờ làm lệch số dư.
 * Sau cổng G2, muốn đổi cột phải tăng version CSDL và báo cả nhóm.
 */
@Entity(tableName = "wallets")
public class Wallet {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    /** Constants.WALLET_CASH / WALLET_BANK / WALLET_EWALLET. */
    public int type;

    /** Số dư ban đầu, đơn vị đồng. */
    public long initialBalance;

    /** Màu ARGB, BẮT BUỘC có alpha (ví dụ 0xFF4CAF50), nếu không sẽ hiển thị trong suốt. */
    public int colorCode;
}
