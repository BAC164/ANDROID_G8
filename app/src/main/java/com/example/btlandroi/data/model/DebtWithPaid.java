package com.example.btlandroi.data.model;

import androidx.room.Embedded;

import com.example.btlandroi.data.entity.Debt;

/** Khoản vay/cho vay kèm số đã trả (tính động, đơn vị đồng). */
public class DebtWithPaid {

    @Embedded
    public Debt debt;

    public long paid;

    public long remaining() { return Math.max(0, debt.amount - paid); }

    public boolean isSettled() { return paid >= debt.amount; }

    /** Quá hạn: còn nợ, có hạn và hạn đã qua so với {@code now}. */
    public boolean isOverdue(long now) {
        return !isSettled() && debt.dueDate > 0 && debt.dueDate < now;
    }
}
