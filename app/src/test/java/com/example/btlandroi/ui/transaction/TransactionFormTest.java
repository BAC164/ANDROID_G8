package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.ui.transaction.TransactionForm.Error;
import com.example.btlandroi.util.Constants;

import org.junit.Test;

/** Kiểm thử luật hợp lệ của form giao dịch (T1.9). Chủ sở hữu: TV1. */
public class TransactionFormTest {

    private static TransactionForm valid() {
        TransactionForm f = new TransactionForm();
        f.type = Constants.TYPE_EXPENSE;
        f.amountText = "50.000";
        f.categoryId = 1L;
        f.walletId = 2L;
        f.date = 1_700_000_000_000L;
        f.note = "  Phở bò  ";
        return f;
    }

    @Test
    public void validForm_hasNoErrors_andBuildsTrimmedEntity() {
        TransactionForm f = valid();
        assertTrue(f.validate().isValid());

        TransactionEntity t = f.toEntity();
        assertEquals(50_000, t.amount);
        assertEquals(Constants.TYPE_EXPENSE, t.type);
        assertEquals(1, t.categoryId);
        assertEquals(2, t.walletId);
        assertEquals("Phở bò", t.note);
        assertEquals(0, t.id);
    }

    @Test
    public void blankNote_isStoredAsNull() {
        TransactionForm f = valid();
        f.note = "   ";
        assertNull(f.toEntity().note);
    }

    @Test
    public void amount_requiredPositiveAndBounded() {
        TransactionForm f = valid();
        f.amountText = "";
        assertEquals(Error.REQUIRED, f.validate().amount);
        f.amountText = "0";
        assertEquals(Error.NOT_POSITIVE, f.validate().amount);
        f.amountText = "000.000";
        assertEquals(Error.NOT_POSITIVE, f.validate().amount);
        f.amountText = "1.000.000.000.000.000";
        assertEquals(Error.TOO_LARGE, f.validate().amount);
        f.amountText = "1";
        assertNull(f.validate().amount);
    }

    @Test
    public void missingCategoryWalletDate_eachReportedOnItsOwnField() {
        TransactionForm f = valid();
        f.categoryId = null;
        f.walletId = null;
        f.date = null;
        TransactionForm.Result r = f.validate();
        assertFalse(r.isValid());
        assertNull(r.amount);
        assertEquals(Error.REQUIRED, r.category);
        assertEquals(Error.REQUIRED, r.wallet);
        assertEquals(Error.REQUIRED, r.date);
    }

    @Test
    public void noteOver200Chars_isRejected() {
        TransactionForm f = valid();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 201; i++) b.append('a');
        f.note = b.toString();
        assertEquals(Error.TOO_LONG, f.validate().note);
    }

    @Test
    public void toEntity_onInvalidForm_throws() {
        TransactionForm f = valid();
        f.categoryId = null;
        assertThrows(IllegalStateException.class, f::toEntity);
    }

    @Test
    public void from_roundTripsAnExistingTransaction() {
        TransactionEntity t = new TransactionEntity();
        t.id = 7;
        t.type = Constants.TYPE_INCOME;
        t.amount = 10_000_000;
        t.categoryId = 3;
        t.walletId = 4;
        t.date = 123;
        t.note = "Lương";

        TransactionForm f = TransactionForm.from(t);
        assertEquals("10.000.000", f.amountText);
        TransactionEntity back = f.toEntity();
        assertEquals(7, back.id);
        assertEquals(Constants.TYPE_INCOME, back.type);
        assertEquals(10_000_000, back.amount);
        assertEquals("Lương", back.note);
    }
}
