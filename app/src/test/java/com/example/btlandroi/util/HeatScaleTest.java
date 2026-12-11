package com.example.btlandroi.util;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class HeatScaleTest {

    @Test public void zeroDaysStayZero_quartilesSpreadTheRest() {
        long[] v = {0, 100, 200, 300, 400, 0, 10_000_000, 500, 600, 700};
        // 8 ngày có chi: q1=200, q2=400, q3=600
        assertArrayEquals(new int[]{0, 1, 1, 2, 2, 0, 4, 3, 3, 4}, HeatScale.levels(v));
    }

    @Test public void allZeroOrSingleDay() {
        assertArrayEquals(new int[]{0, 0, 0}, HeatScale.levels(new long[]{0, 0, 0}));
        assertArrayEquals(new int[]{0, 4, 0}, HeatScale.levels(new long[]{0, 50, 0}));
        assertArrayEquals(new int[]{}, HeatScale.levels(new long[]{}));
    }
}
