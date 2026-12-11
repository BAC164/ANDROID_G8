package com.example.btlandroi.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class BudgetMathTest {

    private static final long D = BudgetMath.DAY_MS;
    private static final long FROM = 1_000_000_000_000L;
    private static final long TO = FROM + 30 * D - 1;      // tháng 30 ngày

    @Test public void projected_linearExtrapolation() {
        assertEquals(3_000_000, BudgetMath.projected(1_000_000, FROM, TO, FROM + 10 * D));
        assertEquals(1_000_000, BudgetMath.projected(1_000_000, FROM, TO, TO));
    }

    @Test public void projected_needsEnoughDaysAndInsidePeriod() {
        assertEquals(-1, BudgetMath.projected(500_000, FROM, TO, FROM + 2 * D));
        assertEquals(-1, BudgetMath.projected(500_000, FROM, TO, FROM - 1));
        assertEquals(-1, BudgetMath.projected(500_000, FROM, TO, TO + 1));
    }

    @Test public void dailyAllowance() {
        // còn 20 ngày (tính cả hôm nay), còn 2.000.000 → 100.000/ngày
        assertEquals(20, BudgetMath.daysLeft(FROM + 10 * D, TO));
        assertEquals(100_000, BudgetMath.dailyAllowance(3_000_000, 1_000_000, FROM + 10 * D, TO));
        assertEquals(0, BudgetMath.dailyAllowance(1_000_000, 1_200_000, FROM + 10 * D, TO));
        assertEquals(1, BudgetMath.daysLeft(TO, TO));
    }

    @Test public void changePercent() {
        assertEquals(Integer.valueOf(12), BudgetMath.changePercent(8_960_000, 8_000_000));
        assertEquals(Integer.valueOf(-25), BudgetMath.changePercent(750, 1_000));
        assertEquals(Integer.valueOf(0), BudgetMath.changePercent(1_000, 1_000));
        assertNull(BudgetMath.changePercent(1_000, 0));
    }

    @Test public void shortMoney() {
        assertEquals("8,2tr", BudgetMath.shortMoney(8_200_000, true));
        assertEquals("8.2M", BudgetMath.shortMoney(8_200_000, false));
        assertEquals("3tr", BudgetMath.shortMoney(3_040_000, true));
        assertEquals("3,1tr", BudgetMath.shortMoney(3_050_000, true));
        assertEquals("350k", BudgetMath.shortMoney(350_000, true));
        assertEquals("1,25 tỷ", BudgetMath.shortMoney(1_250_000_000L, true));
        assertEquals("999", BudgetMath.shortMoney(999, true));
        assertEquals("-2,5tr", BudgetMath.shortMoney(-2_500_000, true));
    }
}
