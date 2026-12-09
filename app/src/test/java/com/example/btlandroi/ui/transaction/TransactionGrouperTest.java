package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Header;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Item;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Row;
import com.example.btlandroi.util.Constants;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Kiểm thử nhóm giao dịch theo ngày (T1.8). Chủ sở hữu: TV1. */
public class TransactionGrouperTest {

    private static final TimeZone VN = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private long nextId = 1;

    private static long at(int y, int m, int d, int h, int min) {
        Calendar c = Calendar.getInstance(VN);
        c.clear();
        c.set(y, m - 1, d, h, min, 0);
        return c.getTimeInMillis();
    }

    private TransactionDetail tx(long date, int type, long amount) {
        TransactionDetail d = new TransactionDetail();
        d.transaction = new TransactionEntity();
        d.transaction.id = nextId++;
        d.transaction.date = date;
        d.transaction.type = type;
        d.transaction.amount = amount;
        d.categoryName = "Ăn uống";
        d.walletName = "Tiền mặt";
        return d;
    }

    @Test
    public void emptyOrNull_givesNoRows() {
        assertTrue(TransactionGrouper.byDay(null, VN).isEmpty());
        assertTrue(TransactionGrouper.byDay(new ArrayList<>(), VN).isEmpty());
        assertTrue(TransactionGrouper.flat(null).isEmpty());
    }

    @Test
    public void flat_hasOneItemPerTransactionAndNoHeaders() {
        List<Row> rows = TransactionGrouper.flat(Arrays.asList(
                tx(at(2026, 12, 9, 10, 0), Constants.TYPE_EXPENSE, 1),
                tx(at(2026, 12, 8, 10, 0), Constants.TYPE_EXPENSE, 2)));
        assertEquals(2, rows.size());
        for (Row r : rows) assertEquals(Row.TYPE_ITEM, r.viewType());
    }

    @Test
    public void byDay_insertsHeaderBeforeEachDayWithTotals() {
        List<TransactionDetail> list = Arrays.asList(
                tx(at(2026, 12, 9, 20, 0), Constants.TYPE_EXPENSE, 50_000),
                tx(at(2026, 12, 9, 8, 0), Constants.TYPE_INCOME, 1_000_000),
                tx(at(2026, 12, 9, 7, 0), Constants.TYPE_EXPENSE, 30_000),
                tx(at(2026, 12, 7, 12, 0), Constants.TYPE_EXPENSE, 200_000));

        List<Row> rows = TransactionGrouper.byDay(list, VN);

        // [H 9/12, I, I, I, H 7/12, I]
        assertEquals(6, rows.size());
        Header h1 = (Header) rows.get(0);
        assertEquals(at(2026, 12, 9, 0, 0), h1.dayStart);
        assertEquals(1_000_000, h1.income);
        assertEquals(80_000, h1.expense);
        assertEquals(Row.TYPE_ITEM, rows.get(3).viewType());
        Header h2 = (Header) rows.get(4);
        assertEquals(at(2026, 12, 7, 0, 0), h2.dayStart);
        assertEquals(0, h2.income);
        assertEquals(200_000, h2.expense);
        assertEquals(list.get(3), ((Item) rows.get(5)).detail);
    }

    @Test
    public void byDay_usesLocalMidnight_notUtc() {
        // 00:30 ngày 1/12 giờ VN = 17:30 ngày 30/11 giờ UTC: phải thuộc ngày 1/12.
        List<Row> rows = TransactionGrouper.byDay(Arrays.asList(
                tx(at(2026, 12, 1, 0, 30), Constants.TYPE_EXPENSE, 1),
                tx(at(2026, 11, 30, 23, 59), Constants.TYPE_EXPENSE, 2)), VN);
        assertEquals(4, rows.size());
        assertEquals(at(2026, 12, 1, 0, 0), ((Header) rows.get(0)).dayStart);
        assertEquals(at(2026, 11, 30, 0, 0), ((Header) rows.get(2)).dayStart);
    }

    @Test
    public void keys_areUniqueAndStable() {
        TransactionDetail a = tx(at(2026, 12, 9, 10, 0), Constants.TYPE_EXPENSE, 1);
        List<Row> first = TransactionGrouper.byDay(Arrays.asList(a), VN);
        a.transaction.amount = 99;   // đổi nội dung, khóa không đổi
        List<Row> second = TransactionGrouper.byDay(Arrays.asList(a), VN);

        assertEquals(first.get(0).key(), second.get(0).key());
        assertEquals(first.get(1).key(), second.get(1).key());
        assertTrue(!first.get(0).key().equals(first.get(1).key()));
    }

    @Test
    public void headerEquality_dependsOnTotals() {
        assertEquals(new Header(1, 2, 3), new Header(1, 2, 3));
        assertTrue(!new Header(1, 2, 3).equals(new Header(1, 2, 4)));
    }
}
