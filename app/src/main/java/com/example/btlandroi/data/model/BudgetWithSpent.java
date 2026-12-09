package com.example.btlandroi.data.model;

import androidx.room.Embedded;

import com.example.btlandroi.data.entity.Budget;

/**
 * Ngân sách kèm số đã chi trong tháng và thông tin danh mục (T4.5). Chủ sở hữu: TV4.
 * spent = tổng giao dịch CHI của danh mục trong tháng của ngân sách.
 */
public class BudgetWithSpent {

    @Embedded
    public Budget budget;

    public String categoryName;

    public int categoryColor;
    @androidx.annotation.Nullable
    public String categoryIcon;

    public long spent;

    /** Phần trăm đã dùng, làm tròn xuống: hạn mức 1.000.000, chi 850.000 → 85. Hạn mức ≤ 0 → 0. */
    public int percent() {
        if (budget == null || budget.amountLimit <= 0) return 0;
        long p = spent * 100 / budget.amountLimit;
        return (int) Math.min(p, Integer.MAX_VALUE);
    }

    /** Số còn lại, âm nếu đã vượt hạn mức. */
    public long remaining() {
        return budget == null ? 0 : budget.amountLimit - spent;
    }
}
