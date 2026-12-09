package com.example.btlandroi.data.model;

import static org.junit.Assert.assertEquals;

import com.example.btlandroi.data.entity.Budget;

import org.junit.Test;

/** Kiểm thử phần trăm và số còn lại của ngân sách (T4.5). */
public class BudgetWithSpentTest {

    private BudgetWithSpent of(long limit, long spent) {
        BudgetWithSpent b = new BudgetWithSpent();
        b.budget = new Budget();
        b.budget.amountLimit = limit;
        b.spent = spent;
        return b;
    }

    @Test
    public void percent_spec_example() {
        assertEquals(85, of(1_000_000, 850_000).percent());
    }

    @Test
    public void percent_roundsDown_andCanExceed100() {
        assertEquals(33, of(3, 1).percent());
        assertEquals(150, of(1_000, 1_500).percent());
    }

    @Test
    public void percent_zeroLimit_isZero() {
        assertEquals(0, of(0, 500).percent());
    }

    @Test
    public void remaining_negativeWhenOver() {
        assertEquals(150_000, of(1_000_000, 850_000).remaining());
        assertEquals(-500, of(1_000, 1_500).remaining());
    }
}
