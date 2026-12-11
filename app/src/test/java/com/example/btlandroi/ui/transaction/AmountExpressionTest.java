package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.ui.transaction.AmountExpression.Status;

import org.junit.Test;

/** Máy tính trong ô số tiền. */
public class AmountExpressionTest {

    private static long vnd(String s) {
        AmountExpression.Result r = AmountExpression.eval(s, 0);
        assertEquals(s, Status.OK, r.status);
        return r.value;
    }

    private static Status status(String s) { return AmountExpression.eval(s, 0).status; }

    @Test public void plainNumbers() {
        assertEquals(1_250_000, vnd("1.250.000"));
        assertEquals(50_000, vnd("50000"));
        assertEquals(15_000, vnd(" 15.000 "));
    }

    @Test public void suffixes() {
        assertEquals(50_000, vnd("50k"));
        assertEquals(50_000, vnd("50K"));
        assertEquals(2_000_000, vnd("2tr"));
        assertEquals(2_000_000, vnd("2 tr"));
        assertEquals(3_000_000, vnd("3m"));
        assertEquals(1_000_000_000, vnd("1ty"));
        assertEquals(1_000_000_000, vnd("1tỷ"));
        assertEquals(2_000_000_000L, vnd("2b"));
    }

    @Test public void decimalsWithCommaOrSingleDot() {
        assertEquals(1_500_000, vnd("1,5tr"));
        assertEquals(1_500_000, vnd("1.5tr"));
        assertEquals(2_250_000, vnd("2.25tr"));
        assertEquals(1_500, vnd("1.500"));         // dấu chấm + đúng 3 chữ số = phân cách nghìn
        assertEquals(2, vnd("1,5"));               // VND làm tròn nửa lên
    }

    @Test public void arithmetic() {
        assertEquals(85_000, vnd("50k+35k"));
        assertEquals(85_000, vnd("50.000+35.000"));
        assertEquals(15_000, vnd("50k-35k"));
        assertEquals(15_000, vnd("50k−35k"));
        assertEquals(150_000, vnd("3*50k"));
        assertEquals(150_000, vnd("3x50k"));
        assertEquals(150_000, vnd("3×50k"));
        assertEquals(1_000_000, vnd("3tr/3"));
        assertEquals(1_000_000, vnd("3tr÷3"));
        assertEquals(1_000_000, vnd("3tr:3"));
        assertEquals(130_000, vnd("50k+40k*2"));   // nhân chia trước
        assertEquals(180_000, vnd("(50k+40k)*2"));
        assertEquals(333_333, vnd("1tr/3"));
        assertEquals(90_000, vnd("(50+40)k"));
    }

    @Test public void errors() {
        assertEquals(Status.EMPTY, status(""));
        assertEquals(Status.EMPTY, status("   "));
        assertEquals(Status.EMPTY, AmountExpression.eval(null, 0).status);
        assertEquals(Status.INVALID, status("5++"));
        assertEquals(Status.INVALID, status("5+"));
        assertEquals(Status.INVALID, status("(5+3"));
        assertEquals(Status.INVALID, status("5/0"));
        assertEquals(Status.INVALID, status("abc"));
        assertEquals(Status.INVALID, status("1,2,3"));
        assertEquals(Status.INVALID, status("1.23.4"));
        assertEquals(Status.NOT_POSITIVE, status("0"));
        assertEquals(Status.NOT_POSITIVE, status("35k-50k"));
        assertEquals(Status.TOO_LARGE, status("1000000ty"));
    }

    @Test public void twoDecimalCurrency() {
        assertEquals(1250, AmountExpression.eval("12,5", 2).value);
        assertEquals(1250, AmountExpression.eval("12.50", 2).value);
        assertEquals(1_250_00, AmountExpression.eval("1.250", 2).value);   // 1.250 USD
        assertEquals(3333, AmountExpression.eval("100/3", 2).value);
    }

    @Test public void isExpression() {
        assertFalse(AmountExpression.isExpression("1.250.000"));
        assertFalse(AmountExpression.isExpression("12,5"));
        assertFalse(AmountExpression.isExpression(null));
        assertTrue(AmountExpression.isExpression("50k"));
        assertTrue(AmountExpression.isExpression("5+3"));
    }

    @Test public void amountInputWrappers() {
        assertEquals(Long.valueOf(85_000), AmountInput.parse("50k+35k"));
        assertEquals(Long.valueOf(AmountInput.INVALID), AmountInput.parse("5++"));
        assertNull(AmountInput.parse(""));
        assertEquals("12,50", AmountInput.format(1250, 2));
        assertEquals("0,05", AmountInput.format(5, 2));
        assertEquals("1.250,00", AmountInput.format(125000, 2));
        assertEquals(Long.valueOf(125000), AmountInput.parse(AmountInput.format(125000, 2), 2));
    }

    @Test public void reformatPlain() {
        assertEquals("1.250.000", AmountInput.reformatPlain("1250000", 0));
        assertNull(AmountInput.reformatPlain("50k", 0));
        assertNull(AmountInput.reformatPlain("1,5", 0));          // đang gõ "1,5tr"
        assertEquals("1.250,5", AmountInput.reformatPlain("1250,5", 2));
        assertEquals("12,34", AmountInput.reformatPlain("12,345", 2));
        assertEquals("0,", AmountInput.reformatPlain(",", 2));
    }
}
