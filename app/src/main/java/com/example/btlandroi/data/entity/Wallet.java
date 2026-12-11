package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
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

    /** Số dư ban đầu, theo loại tiền của ví, đơn vị nhỏ nhất (đồng, cent). */
    public long initialBalance;

    /** Mã loại tiền ISO 4217 (v4): "VND", "USD"... Ví đã có giao dịch thì không đổi được. */
    @NonNull
    @ColumnInfo(defaultValue = "'VND'")
    public String currency = "VND";

    /** Số chữ số thập phân của loại tiền (VND 0, USD 2), suy ra từ currency (Currencies). (v4) */
    @ColumnInfo(defaultValue = "0")
    public int decimals;

    /** Tỷ giá nhập tay: 1 đơn vị tiền (1 USD) = bao nhiêu VND. Ví VND luôn là 1. (v4) */
    @ColumnInfo(defaultValue = "1")
    public double rateToVnd = 1;

    /** Màu ARGB, BẮT BUỘC có alpha (ví dụ 0xFF4CAF50), nếu không sẽ hiển thị trong suốt. */
    public int colorCode;
}
