package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.util.Constants;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TransactionFilterTest {

    private static TransactionDetail d(int type, long amount, long cat, long wallet,
                                       String note, String catName, String walletName) {
        TransactionDetail t = new TransactionDetail();
        t.transaction = new TransactionEntity();
        t.transaction.type = type;
        t.transaction.amount = amount;
        t.transaction.categoryId = cat;
        t.transaction.walletId = wallet;
        t.transaction.note = note;
        t.categoryName = catName;
        t.walletName = walletName;
        return t;
    }

    private final TransactionDetail food = d(Constants.TYPE_EXPENSE, 50_000, 1, 1, "Phở bò", "Ăn uống", "Tiền mặt");
    private final TransactionDetail salary = d(Constants.TYPE_INCOME, 2_000_000, 9, 2, null, "Lương", "Ngân hàng");
    private final List<TransactionDetail> all = Arrays.asList(food, salary);

    @Test public void noneKeepsEverythingAndIsInactive() {
        assertFalse(TransactionFilter.NONE.isActive());
        assertSame(all, TransactionFilter.NONE.apply(all));
    }

    @Test public void queryIgnoresCaseAndDiacritics() {
        assertTrue(TransactionFilter.NONE.withQuery("an uong").matches(food));
        assertTrue(TransactionFilter.NONE.withQuery("PHO").matches(food));
        assertFalse(TransactionFilter.NONE.withQuery("an uong").matches(salary));
        assertTrue(TransactionFilter.NONE.withQuery("luong").matches(salary));
        assertTrue(TransactionFilter.NONE.withQuery("ngan hang").matches(salary));
    }

    @Test public void queryMatchesAmountDigits() {
        assertTrue(TransactionFilter.NONE.withQuery("50000").matches(food));
        assertTrue(TransactionFilter.NONE.withQuery("2.000.000").matches(salary));
        assertFalse(TransactionFilter.NONE.withQuery("999").matches(food));
    }

    @Test public void dStrokeIsFolded() {
        TransactionDetail x = d(0, 1, 1, 1, "Đi đò", "Di chuyển", "Ví");
        assertTrue(TransactionFilter.NONE.withQuery("di do").matches(x));
    }

    @Test public void filtersByTypeCategoryWallet() {
        assertEquals(Arrays.asList(salary),
                TransactionFilter.NONE.withOptions(Constants.TYPE_INCOME, 0, 0).apply(all));
        assertEquals(Arrays.asList(food), TransactionFilter.NONE.withOptions(-1, 1, 0).apply(all));
        assertEquals(Arrays.asList(salary), TransactionFilter.NONE.withOptions(-1, 0, 2).apply(all));
        assertEquals(0, TransactionFilter.NONE.withOptions(Constants.TYPE_INCOME, 1, 0).apply(all).size());
    }

    @Test public void combinesQueryAndOptions() {
        TransactionFilter f = TransactionFilter.NONE.withQuery("pho").withOptions(Constants.TYPE_EXPENSE, 0, 0);
        assertEquals(Arrays.asList(food), f.apply(all));
        assertTrue(f.isActive());
        assertTrue(f.hasOptions());
        assertFalse(TransactionFilter.NONE.withQuery("x").hasOptions());
    }

    @Test public void nullListGivesEmpty() {
        assertEquals(0, TransactionFilter.NONE.withQuery("x").apply(null).size());
    }
}
