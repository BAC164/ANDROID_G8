package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Kiểm thử xử lý chuỗi của ô nhập số tiền (T1.9). Chủ sở hữu: TV1. */
public class AmountInputTest {

    @Test
    public void digitsOnly_dropsSeparatorsAndLeadingZeros() {
        assertEquals("1250000", AmountInput.digitsOnly("1.250.000"));
        assertEquals("12000", AmountInput.digitsOnly("0012.000"));
        assertEquals("", AmountInput.digitsOnly("000"));
        assertEquals("", AmountInput.digitsOnly(null));
        assertEquals("15", AmountInput.digitsOnly("1a5 ₫"));
    }

    @Test
    public void group_insertsDotEveryThreeDigitsFromRight() {
        assertEquals("", AmountInput.group(""));
        assertEquals("5", AmountInput.group("5"));
        assertEquals("999", AmountInput.group("999"));
        assertEquals("1.000", AmountInput.group("1000"));
        assertEquals("12.345.678", AmountInput.group("12345678"));
        assertEquals("999.999.999.999.999", AmountInput.group("999999999999999"));
    }

    @Test
    public void parse_handlesEmptyZeroNormalAndTooLarge() {
        assertNull(AmountInput.parse(""));
        assertNull(AmountInput.parse(null));
        assertEquals(Long.valueOf(0), AmountInput.parse("0"));
        assertEquals(Long.valueOf(1_250_000), AmountInput.parse("1.250.000"));
        assertEquals(Long.valueOf(999_999_999_999_999L), AmountInput.parse("999.999.999.999.999"));
        assertEquals(Long.valueOf(-1), AmountInput.parse("1.000.000.000.000.000"));      // 16 chữ số
        assertEquals(Long.valueOf(-1), AmountInput.parse("99999999999999999999999"));    // quá cả long
    }

    @Test
    public void format_isInverseOfParse() {
        assertEquals("", AmountInput.format(0));
        assertEquals("50.000", AmountInput.format(50_000));
        assertEquals(Long.valueOf(50_000), AmountInput.parse(AmountInput.format(50_000)));
    }

    @Test
    public void cursorAfterDigits_skipsSeparators() {
        assertEquals(0, AmountInput.cursorAfterDigits("1.234", 0));
        assertEquals(1, AmountInput.cursorAfterDigits("1.234", 1));
        assertEquals(3, AmountInput.cursorAfterDigits("1.234", 2));   // sau "1.2"
        assertEquals(5, AmountInput.cursorAfterDigits("1.234", 4));
        assertEquals(5, AmountInput.cursorAfterDigits("1.234", 9));   // quá số chữ số → cuối chuỗi
    }
}
