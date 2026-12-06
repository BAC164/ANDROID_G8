package com.example.btlandroi.data;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.util.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;
import java.util.List;

/**
 * Kiểm thử StatsDao (T3.2) trên Room in-memory. Chạy trên emulator/máy thật:
 *   ./gradlew connectedDebugAndroidTest
 *
 * Dữ liệu mẫu (tính tay được kết quả):
 *   Ví: Tiền mặt (dư đầu 1.000.000), Ngân hàng (dư đầu 5.000.000)
 *   01/11 00:30  Chi  50.000      Ăn uống    "Phở, bún"     ← sát nửa đêm, kiểm tra múi giờ
 *   05/11 09:00  Thu  10.000.000  Lương
 *   15/11 08:00  Chi  30.000      Di chuyển  "Grab 50%"     ← kiểm tra escape ký tự %
 *   31/10 23:59  Chi  200.000     Ăn uống    "Ăn tối"       ← thuộc tháng 10, KHÔNG thuộc tháng 11
 *   10/11 10:00  Chuyển 500.000 từ Ngân hàng sang Tiền mặt  ← phải bị loại khỏi thống kê
 *
 * Lưu ý: các mốc được tạo theo múi giờ của máy chạy test, và SQLite cũng gom theo
 * 'localtime' của máy, nên test đúng ở mọi múi giờ. Nên chạy thêm một lần với emulator đặt UTC+7.
 */
@RunWith(AndroidJUnit4.class)
public class StatsDaoTest {

    private AppDatabase db;
    private StatsDao dao;
    private long cash, bank, food, move, salary, transferOut, transferIn;

    // ---------------------------------------------------------------- Hàm tạo dữ liệu
    // Nếu tên trường Entity của TV1/TV2 khác, chỉ cần sửa 3 hàm dưới đây.

    private long wallet(String name, long initial) {
        Wallet w = new Wallet();
        w.name = name;
        w.initialBalance = initial;
        return db.walletDao().insert(w);
    }

    private long category(String name, int type, boolean system) {
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.iconName = "ic_cat_other";
        c.colorCode = 0xFF888888;
        c.isSystem = system;
        return db.categoryDao().insert(c);
    }

    private void tx(long amount, int type, long cat, long wallet, long date, String note) {
        TransactionEntity t = new TransactionEntity();
        t.amount = amount;
        t.type = type;
        t.categoryId = cat;
        t.walletId = wallet;
        t.date = date;
        t.note = note;
        db.transactionDao().insert(t);
    }

    private static long at(int y, int m, int d, int h, int min) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d, h, min);
        return c.getTimeInMillis();
    }

    private static final long NOV_FROM = at(2026, 11, 1, 0, 0);
    private static final long NOV_TO = at(2026, 12, 1, 0, 0) - 1;

    @Before
    public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase.class).allowMainThreadQueries().build();
        dao = db.statsDao();

        cash = wallet("Tiền mặt", 1_000_000);
        bank = wallet("Ngân hàng", 5_000_000);
        food = category("Ăn uống", Constants.TYPE_EXPENSE, false);
        move = category("Di chuyển", Constants.TYPE_EXPENSE, false);
        salary = category("Lương", Constants.TYPE_INCOME, false);
        transferOut = category("Chuyển khoản", Constants.TYPE_EXPENSE, true);
        transferIn = category("Chuyển khoản", Constants.TYPE_INCOME, true);

        tx(50_000, Constants.TYPE_EXPENSE, food, cash, at(2026, 11, 1, 0, 30), "Phở, bún");
        tx(10_000_000, Constants.TYPE_INCOME, salary, bank, at(2026, 11, 5, 9, 0), "Lương tháng 11");
        tx(30_000, Constants.TYPE_EXPENSE, move, cash, at(2026, 11, 15, 8, 0), "Grab 50%");
        tx(200_000, Constants.TYPE_EXPENSE, food, bank, at(2026, 10, 31, 23, 59), "Ăn tối");
        tx(500_000, Constants.TYPE_EXPENSE, transferOut, bank, at(2026, 11, 10, 10, 0), "Chuyển ví");
        tx(500_000, Constants.TYPE_INCOME, transferIn, cash, at(2026, 11, 10, 10, 0), "Chuyển ví");
    }

    @After
    public void tearDown() { db.close(); }

    // ---------------------------------------------------------------- 1. sumByType

    @Test public void sumByType_excludesTransfers_andOtherMonths() {
        assertEquals(80_000, dao.sumByTypeSync(Constants.TYPE_EXPENSE, NOV_FROM, NOV_TO));
        assertEquals(10_000_000, dao.sumByTypeSync(Constants.TYPE_INCOME, NOV_FROM, NOV_TO));
    }

    @Test public void sumByType_emptyRange_returnsZero_notNull() {
        assertEquals(0, dao.sumByTypeSync(Constants.TYPE_EXPENSE, at(2020, 1, 1, 0, 0), at(2020, 1, 31, 23, 59)));
    }

    // ---------------------------------------------------------------- 2. sumByCategory

    @Test public void sumByCategory_sortedDescending_noSystemCategory() {
        List<CategoryTotal> list = dao.sumByCategorySync(Constants.TYPE_EXPENSE, NOV_FROM, NOV_TO);
        assertEquals(2, list.size());
        assertEquals("Ăn uống", list.get(0).name);
        assertEquals(50_000, list.get(0).total);
        assertEquals("Di chuyển", list.get(1).name);
        assertEquals(30_000, list.get(1).total);
    }

    // ---------------------------------------------------------------- 3 & 4. Theo tháng, theo ngày

    @Test public void sumByMonth_groupsByLocalMonth() {
        List<MonthTotal> list = dao.sumByMonthSync(at(2026, 10, 1, 0, 0), NOV_TO);
        assertEquals(2, list.size());
        assertEquals("2026-10", list.get(0).period);
        assertEquals(200_000, list.get(0).expense);   // 23:59 ngày 31/10 vẫn thuộc tháng 10
        assertEquals("2026-11", list.get(1).period);
        assertEquals(10_000_000, list.get(1).income);
        assertEquals(80_000, list.get(1).expense);
    }

    @Test public void sumByDay_justAfterMidnight_staysOnSameLocalDay() {
        List<MonthTotal> list = dao.sumByDaySync(NOV_FROM, NOV_TO);
        assertEquals(3, list.size());                 // 01/11, 05/11, 15/11 (ngày 10 chỉ có chuyển khoản)
        assertEquals("2026-11-01", list.get(0).period);
        assertEquals(50_000, list.get(0).expense);
    }

    // ---------------------------------------------------------------- 5. Tổng tài sản

    @Test public void totalBalance_transfersCancelOut() {
        // 6.000.000 dư đầu + 10.000.000 thu − 280.000 chi (chuyển khoản tự triệt tiêu)
        assertEquals(15_720_000, dao.totalBalanceSync());
    }

    // ---------------------------------------------------------------- 7. Tìm kiếm

    @Test public void search_noFilter_returnsAll_includingTransfers() {
        assertEquals(6, dao.searchSync(null, null, null, null, null, null, null, null).size());
    }

    @Test public void search_percentInKeyword_isLiteral() {
        // "50\%" là từ khóa đã escape: chỉ khớp đúng chuỗi "50%"
        List<TransactionDetail> r = dao.searchSync("50\\%", null, null, null, null, null, null, null);
        assertEquals(1, r.size());
        assertEquals("Grab 50%", r.get(0).transaction.note);
    }

    @Test public void search_keywordMatchesCategoryName() {
        List<TransactionDetail> r = dao.searchSync("Lương", null, null, null, null, null, null, null);
        assertEquals(1, r.size());
        assertEquals("Lương", r.get(0).categoryName);
    }

    @Test public void search_combinedFilters() {
        // Chi, 40.000 – 300.000 đồng, ví Ngân hàng → chỉ "Ăn tối" 200.000
        List<TransactionDetail> r = dao.searchSync(null, Constants.TYPE_EXPENSE, null, bank,
                40_000L, 300_000L, null, null);
        assertEquals(1, r.size());
        assertEquals(200_000, r.get(0).transaction.amount);
        assertEquals("Ngân hàng", r.get(0).walletName);
    }

    @Test public void search_categoryAndDateRange() {
        List<TransactionDetail> r = dao.searchSync(null, null, food, null, null, null, NOV_FROM, NOV_TO);
        assertEquals(1, r.size());
        assertEquals("Phở, bún", r.get(0).transaction.note);
    }
}
