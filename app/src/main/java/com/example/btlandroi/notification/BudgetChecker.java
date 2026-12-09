package com.example.btlandroi.notification;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.btlandroi.data.entity.TransactionEntity;

/**
 * STUB do TV1 tạo theo quy tắc "khi bị chặn" (mục F). Chủ sở hữu THẬT: TV4 (cổng G5, task T4.7).
 * TV4 thay phần thân hàm, GIỮ NGUYÊN chữ ký (hợp đồng A.4, đã đổi Transaction → TransactionEntity).
 *
 * TV1 gọi hàm này ở LUỒNG NỀN ngay sau khi lưu một giao dịch CHI (task T1.11).
 */
public final class BudgetChecker {

    private static final String TAG = "BudgetChecker";

    private BudgetChecker() { }

    public static void checkAfterSave(@NonNull Context ctx, @NonNull TransactionEntity t) {
        Log.d(TAG, "checkAfterSave (stub): categoryId=" + t.categoryId + ", amount=" + t.amount);
    }
}
