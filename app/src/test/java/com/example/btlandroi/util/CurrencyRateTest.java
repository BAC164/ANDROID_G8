package com.example.btlandroi.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CurrencyRateTest {

    @Test public void parseRate() {
        assertEquals(25_400, Currencies.parseRate("25400"), 0);
        assertEquals(25_400, Currencies.parseRate("25.400"), 0);
        assertEquals(25_400, Currencies.parseRate("25 400"), 0);
        assertEquals(1_250_000, Currencies.parseRate("1.250.000"), 0);
        assertEquals(0.0072, Currencies.parseRate("0,0072"), 1e-12);
        assertEquals(25_400.5, Currencies.parseRate("25.400,5"), 1e-9);
        assertEquals(170.25, Currencies.parseRate("170.25"), 1e-9);
        assertEquals(-1, Currencies.parseRate(""), 0);
        assertEquals(-1, Currencies.parseRate("0"), 0);
        assertEquals(-1, Currencies.parseRate("abc"), 0);
        assertEquals(-1, Currencies.parseRate("1,2,3"), 0);
        assertEquals(-1, Currencies.parseRate(null), 0);
    }

    @Test public void formatRateRoundTrips() {
        assertEquals("25400", Currencies.formatRate(25_400));
        assertEquals("0,0072", Currencies.formatRate(0.0072));
        assertEquals("25400,5", Currencies.formatRate(25_400.5));
        assertEquals(0.0072, Currencies.parseRate(Currencies.formatRate(0.0072)), 1e-12);
    }

    @Test public void impliedRate() {
        // 10,50 USD ghi thành 262.500 ₫ → 25.000
        assertEquals(25_000, Currencies.impliedRate(1_050, 262_500, 2), 1e-9);
        assertEquals(0, Currencies.impliedRate(0, 100, 2), 0);
        assertEquals(true, Currencies.same(null, "VND"));
        assertEquals(false, Currencies.same("USD", "VND"));
    }
}
