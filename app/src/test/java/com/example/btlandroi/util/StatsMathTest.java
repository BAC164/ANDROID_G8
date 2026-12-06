package com.example.btlandroi.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.example.btlandroi.data.model.MonthTotal;

import org.junit.Test;

import java.io.StringWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Kiểm thử các phép tính thuần của màn thống kê và phần escape CSV. */
public class StatsMathTest {

    private static int sum(int[] a) {
        int s = 0;
        for (int v : a) s += v;
        return s;
    }

    // ------------------------------------------------------------------ Phần trăm

    @Test public void percents_threeEqualParts_sumTo100() {
        int[] p = StatsMath.percentTenths(new long[]{1, 1, 1});
        assertEquals(1000, sum(p));                    // làm tròn riêng sẽ ra 33,3 × 3 = 99,9%
        assertArrayEquals(new int[]{334, 333, 333}, p);
    }

    @Test public void percents_manyUnevenParts_alwaysSumTo100() {
        long[] values = {1_250_000, 830_000, 415_500, 99_000, 12_345, 7};
        assertEquals(1000, sum(StatsMath.percentTenths(values)));
    }

    @Test public void percents_singlePart_is100() {
        assertArrayEquals(new int[]{1000}, StatsMath.percentTenths(new long[]{5_000}));
    }

    @Test public void percents_emptyOrZero_noCrash() {
        assertArrayEquals(new int[0], StatsMath.percentTenths(new long[0]));
        assertArrayEquals(new int[]{0, 0}, StatsMath.percentTenths(new long[]{0, 0}));
    }

    @Test public void percents_largeAmounts_noOverflow() {
        long big = 9_000_000_000_000L; // 9 nghìn tỷ đồng
        assertEquals(1000, sum(StatsMath.percentTenths(new long[]{big, big, 1})));
    }

    @Test public void formatTenths() {
        assertEquals("25,3%", StatsMath.formatTenths(253));
        assertEquals("100,0%", StatsMath.formatTenths(1000));
        assertEquals("0,7%", StatsMath.formatTenths(7));
    }

    // ------------------------------------------------------------------ So sánh, trung bình

    @Test public void percentChange_previousZero_returnsNull() {
        assertNull(StatsMath.percentChange(500_000, 0));   // không chia cho 0
    }

    @Test public void percentChange_values() {
        assertEquals(Long.valueOf(25), StatsMath.percentChange(1_250_000, 1_000_000));
        assertEquals(Long.valueOf(-40), StatsMath.percentChange(600_000, 1_000_000));
        assertEquals(Long.valueOf(0), StatsMath.percentChange(1_000, 1_000));
    }

    @Test public void averagePerDay() {
        assertEquals(333_333, StatsMath.averagePerDay(1_000_000, 3));
        assertEquals(0, StatsMath.averagePerDay(1_000_000, 0));
    }

    // ------------------------------------------------------------------ Điền 0 cho ô trống

    @Test public void fillBuckets_insertsZeros_keepsOrder() {
        List<String> keys = Arrays.asList("2026-01", "2026-02", "2026-03");
        List<MonthTotal> rows = Collections.singletonList(new MonthTotal("2026-02", 100, 50));
        List<MonthTotal> out = StatsMath.fillBuckets(keys, rows);
        assertEquals(3, out.size());
        assertEquals("2026-01", out.get(0).period);
        assertEquals(0, out.get(0).income);
        assertEquals(100, out.get(1).income);
        assertEquals(50, out.get(1).expense);
        assertEquals(0, out.get(2).expense);
    }

    @Test public void fillBuckets_nullRows_allZero() {
        List<MonthTotal> out = StatsMath.fillBuckets(Arrays.asList("a", "b"), null);
        assertEquals(2, out.size());
        assertEquals(0, out.get(1).income);
    }

    // ------------------------------------------------------------------ CSV

    @Test public void csv_escape_rfc4180() {
        assertEquals("Ăn sáng", CsvExporter.escape("Ăn sáng"));
        assertEquals("\"Phở, bún\"", CsvExporter.escape("Phở, bún"));
        assertEquals("\"Quán \"\"Ngon\"\"\"", CsvExporter.escape("Quán \"Ngon\""));
        assertEquals("\"dòng 1\ndòng 2\"", CsvExporter.escape("dòng 1\ndòng 2"));
        assertEquals("", CsvExporter.escape(null));
    }

    @Test public void csv_text_blocksFormulaInjection() {
        assertEquals("'=SUM(A1:A9)", CsvExporter.text("=SUM(A1:A9)"));
        assertEquals("'-50k tiền thừa", CsvExporter.text("-50k tiền thừa"));
        assertEquals("Cà phê", CsvExporter.text("Cà phê"));
    }

    @Test public void csv_writeLine_usesCrlf() throws Exception {
        StringWriter w = new StringWriter();
        CsvExporter.writeLine(w, new String[]{"a", "b,c", "1250000"});
        assertEquals("a,\"b,c\",1250000\r\n", w.toString());
    }
}
