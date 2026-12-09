package com.example.btlandroi.ui.transaction;

import androidx.annotation.Nullable;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.util.Constants;

/** Quy tắc thuần (dễ test): số dư ví sau khi lưu một giao dịch. */
public final class BalanceRules {

    private BalanceRules() { }

    private static long signed(int type, long amount) {
        return type == Constants.TYPE_INCOME ? amount : -amount;
    }

    /**
     * @param balance  số dư hiện tại của ví đích (đã gồm giao dịch cũ nếu đang sửa)
     * @param old      giao dịch cũ khi sửa, null khi thêm mới
     * @return số dư dự kiến sau khi lưu
     */
    public static long projected(long balance, @Nullable TransactionEntity old,
                                 long newWalletId, int newType, long newAmount) {
        long base = balance;
        if (old != null && old.walletId == newWalletId) base -= signed(old.type, old.amount);
        return base + signed(newType, newAmount);
    }

    /** Chỉ cảnh báo khi là khoản chi làm số dư ví xuống dưới 0. */
    public static boolean goesNegative(long balance, @Nullable TransactionEntity old,
                                       long newWalletId, int newType, long newAmount) {
        return newType == Constants.TYPE_EXPENSE
                && projected(balance, old, newWalletId, newType, newAmount) < 0;
    }
}
