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

    /** Phần dư tháng trước được cộng thêm (v4, chỉ khi bật rollover); 0 nếu không có. */
    public long carry;

    /** Hạn mức thực tế tháng này = hạn mức + phần dư tháng trước. */
    public long effectiveLimit() {
        return budget == null ? 0 : budget.amountLimit + Math.max(0, carry);
    }

    /** Phần trăm đã dùng, làm tròn xuống: hạn mức 1.000.000, chi 850.000 → 85. Hạn mức ≤ 0 → 0. */
    public int percent() {
        long limit = effectiveLimit();
        if (limit <= 0) return 0;
        long p = spent * 100 / limit;
        return (int) Math.min(p, Integer.MAX_VALUE);
    }

    /** Số còn lại, âm nếu đã vượt hạn mức. */
    public long remaining() {
        return budget == null ? 0 : effectiveLimit() - spent;
    }
}
