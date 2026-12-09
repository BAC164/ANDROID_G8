package com.example.btlandroi.notification;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Kiểm thử logic ngưỡng ngân sách (T4.6, T4.7). */
public class BudgetThresholdTest {

    private static final long LIMIT = 1_000_000;

    @Test
    public void levels_atBoundaries() {
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelOf(0, LIMIT));
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelOf(799_999, LIMIT));
        assertEquals(BudgetThreshold.WARNING, BudgetThreshold.levelOf(800_000, LIMIT));
        assertEquals(BudgetThreshold.WARNING, BudgetThreshold.levelOf(1_000_000, LIMIT));   // đúng 100% vẫn cam
        assertEquals(BudgetThreshold.EXCEEDED, BudgetThreshold.levelOf(1_000_001, LIMIT));
    }

    @Test
    public void noLimit_isAlwaysOk() {
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelOf(5_000_000, 0));
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelOf(5_000_000, -1));
    }

    @Test
    public void largeAmounts_doNotOverflow() {
        long limit = 999_999_999_999_999L;           // 15 chữ số, giới hạn của ô nhập
        assertEquals(BudgetThreshold.WARNING, BudgetThreshold.levelOf(limit, limit));
        assertEquals(BudgetThreshold.EXCEEDED, BudgetThreshold.levelOf(limit + 1, limit));
    }

    @Test
    public void notify_onlyWhenLevelRisesAboveLastNotified() {
        assertEquals(BudgetThreshold.WARNING, BudgetThreshold.levelToNotify(BudgetThreshold.WARNING, BudgetThreshold.OK));
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelToNotify(BudgetThreshold.WARNING, BudgetThreshold.WARNING));
        assertEquals(BudgetThreshold.EXCEEDED, BudgetThreshold.levelToNotify(BudgetThreshold.EXCEEDED, BudgetThreshold.WARNING));
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelToNotify(BudgetThreshold.EXCEEDED, BudgetThreshold.EXCEEDED));
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelToNotify(BudgetThreshold.OK, BudgetThreshold.OK));
    }

    @Test
    public void notify_skippingWarning_goesStraightToExceeded() {
        assertEquals(BudgetThreshold.EXCEEDED, BudgetThreshold.levelToNotify(BudgetThreshold.EXCEEDED, BudgetThreshold.OK));
    }

    @Test
    public void notify_afterSpendingDrops_doesNotRepeat() {
        // Đã báo EXCEEDED, sau đó xóa bớt giao dịch xuống WARNING: không báo lại.
        assertEquals(BudgetThreshold.OK, BudgetThreshold.levelToNotify(BudgetThreshold.WARNING, BudgetThreshold.EXCEEDED));
    }
}
