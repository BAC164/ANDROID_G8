package com.example.btlandroi.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.BudgetWithSpent;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.notification.BudgetThreshold;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Kiểm thử logic ngân sách (T4.5) và BudgetChecker (T4.7) trên Room in-memory. Chủ sở hữu: TV4. */
@RunWith(AndroidJUnit4.class)
public class BudgetRepositoryTest {

    private static final int MONTH = 12, YEAR = 2026;

    private AppDatabase db;
    private BudgetRepository repo;
    private long food, transport, walletId;

    /** Bộ nhớ trong thay SharedPreferences. */
    private final Map<String, Integer> levelMap = new HashMap<>();
    private final BudgetChecker.Levels levels = new BudgetChecker.Levels() {
        @Override public int get(long c, int m, int y) {
            Integer v = levelMap.get(c + "_" + y + "_" + m);
            return v == null ? 0 : v;
        }
        @Override public void set(long c, int m, int y, int l) { levelMap.put(c + "_" + y + "_" + m, l); }
    };

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        repo = new BudgetRepository(db);
        Wallet w = new Wallet();
        w.name = "Ví";
        w.colorCode = 0xFF43A047;
        walletId = db.walletDao().insert(w);
        food = category("Ăn uống", Constants.TYPE_EXPENSE, false);
        transport = category("Di chuyển", Constants.TYPE_EXPENSE, false);
    }

    @After
    public void tearDown() { db.close(); }

    private long category(String name, int type, boolean system) {
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.colorCode = 0xFFFF7043;
        c.isSystem = system;
        return db.categoryDao().insert(c);
    }

    private static long at(int month, int year, int day, int hour) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, day, hour, 0, 0);
        return c.getTimeInMillis();
    }

    private TransactionEntity spend(long categoryId, long amount, long date, int type) {
        TransactionEntity t = new TransactionEntity();
        t.categoryId = categoryId;
        t.walletId = walletId;
        t.type = type;
        t.amount = amount;
        t.date = date;
        t.id = db.transactionDao().insert(t);
        return t;
    }

    private Budget budget(long categoryId, long limit) {
        Budget b = new Budget();
        b.categoryId = categoryId;
        b.amountLimit = limit;
        b.month = MONTH;
        b.year = YEAR;
        return b;
    }

    private BudgetWithSpent row(long categoryId) {
        PeriodUtils.Range r = BudgetRepository.monthRange(MONTH, YEAR);
        List<BudgetWithSpent> list = db.budgetDao().getWithSpentSync(MONTH, YEAR, r.from, r.to);
        for (BudgetWithSpent b : list) if (b.budget.categoryId == categoryId) return b;
        return null;
    }

    // ------------------------------------------------------------------ BudgetWithSpent (T4.5)

    @Test
    public void spent_percentExample_850kOf1m_is85() {
        assertEquals(0, repo.saveSync(budget(food, 1_000_000)));
        spend(food, 850_000, at(MONTH, YEAR, 10, 9), Constants.TYPE_EXPENSE);
        BudgetWithSpent r = row(food);
        assertEquals(850_000, r.spent);
        assertEquals(85, r.percent());
    }

    @Test
    public void spent_countsOnlyExpenses_ofThatCategory_inThatMonth() {
        repo.saveSync(budget(food, 1_000_000));
        spend(food, 100_000, at(MONTH, YEAR, 1, 0), Constants.TYPE_EXPENSE);            // đầu tháng, 00:00
        spend(food, 200_000, at(MONTH, YEAR, 31, 23), Constants.TYPE_EXPENSE);           // cuối tháng
        spend(food, 999_000, at(MONTH, YEAR, 15, 9), Constants.TYPE_INCOME);             // thu: không tính
        spend(food, 888_000, at(11, YEAR, 30, 23), Constants.TYPE_EXPENSE);              // tháng trước
        spend(food, 777_000, at(1, YEAR + 1, 1, 0), Constants.TYPE_EXPENSE);             // tháng sau
        spend(transport, 50_000, at(MONTH, YEAR, 5, 9), Constants.TYPE_EXPENSE);        // danh mục khác
        assertEquals(300_000, row(food).spent);
    }

    @Test
    public void budgetWithoutTransactions_hasZeroSpent() {
        repo.saveSync(budget(transport, 500_000));
        assertEquals(0, row(transport).spent);
        assertEquals(0, row(transport).percent());
    }

    // ------------------------------------------------------------------ Kiểm tra khi lưu

    @Test
    public void duplicateBudget_sameCategoryAndMonth_isRejected() {
        assertEquals(0, repo.saveSync(budget(food, 1_000_000)));
        assertEquals(R.string.budget_error_duplicate, repo.saveSync(budget(food, 2_000_000)));
        Budget other = budget(food, 1);
        other.month = MONTH - 1;     // tháng khác thì được
        assertEquals(0, repo.saveSync(other));
    }

    @Test
    public void editBudget_ofItself_isNotDuplicate() {
        Budget b = budget(food, 1_000_000);
        repo.saveSync(b);
        b.amountLimit = 1_500_000;
        assertEquals(0, repo.saveSync(b));
        assertEquals(1_500_000, db.budgetDao().getByIdSync(b.id).amountLimit);
    }

    @Test
    public void invalidBudgets_areRejected() {
        assertEquals(R.string.budget_error_amount, repo.saveSync(budget(food, 0)));
        assertEquals(R.string.budget_error_category, repo.saveSync(budget(0, 100)));
        long income = category("Lương", Constants.TYPE_INCOME, false);
        assertEquals(R.string.budget_error_category, repo.saveSync(budget(income, 100)));
        long sys = category("Chuyển khoản", Constants.TYPE_EXPENSE, true);
        assertEquals(R.string.budget_error_category, repo.saveSync(budget(sys, 100)));
        Budget badMonth = budget(food, 100);
        badMonth.month = 13;
        assertEquals(R.string.budget_error_month, repo.saveSync(badMonth));
    }

    // ------------------------------------------------------------------ BudgetChecker (T4.7)

    @Test
    public void checker_noBudget_noAlert() {
        TransactionEntity t = spend(food, 5_000_000, at(MONTH, YEAR, 10, 9), Constants.TYPE_EXPENSE);
        assertNull(BudgetChecker.evaluate(db, levels, t));
    }

    @Test
    public void checker_80ThenOver100_givesExactlyTwoAlerts_andNoMore() {
        repo.saveSync(budget(food, 1_000_000));

        TransactionEntity t1 = spend(food, 500_000, at(MONTH, YEAR, 3, 9), Constants.TYPE_EXPENSE);
        assertNull("50% chưa báo", BudgetChecker.evaluate(db, levels, t1));

        TransactionEntity t2 = spend(food, 350_000, at(MONTH, YEAR, 4, 9), Constants.TYPE_EXPENSE);
        BudgetChecker.Alert a1 = BudgetChecker.evaluate(db, levels, t2);          // 85%
        assertNotNull(a1);
        assertEquals(BudgetThreshold.WARNING, a1.level);
        assertEquals(850_000, a1.spent);

        TransactionEntity t3 = spend(food, 50_000, at(MONTH, YEAR, 5, 9), Constants.TYPE_EXPENSE);
        assertNull("90% vẫn trong mức cam, không báo lại", BudgetChecker.evaluate(db, levels, t3));

        TransactionEntity t4 = spend(food, 200_000, at(MONTH, YEAR, 6, 9), Constants.TYPE_EXPENSE);
        BudgetChecker.Alert a2 = BudgetChecker.evaluate(db, levels, t4);          // 110%
        assertNotNull(a2);
        assertEquals(BudgetThreshold.EXCEEDED, a2.level);

        TransactionEntity t5 = spend(food, 100_000, at(MONTH, YEAR, 7, 9), Constants.TYPE_EXPENSE);
        assertNull("chi tiếp sau khi vượt không báo thêm", BudgetChecker.evaluate(db, levels, t5));
    }

    @Test
    public void checker_jumpStraightPast100_givesOneExceededAlert() {
        repo.saveSync(budget(food, 1_000_000));
        TransactionEntity t = spend(food, 1_200_000, at(MONTH, YEAR, 3, 9), Constants.TYPE_EXPENSE);
        BudgetChecker.Alert a = BudgetChecker.evaluate(db, levels, t);
        assertEquals(BudgetThreshold.EXCEEDED, a.level);
        assertEquals("Ăn uống", a.categoryName);
        assertNull(BudgetChecker.evaluate(db, levels, t));
    }

    @Test
    public void checker_usesTheMonthOfTheTransaction_notToday() {
        repo.saveSync(budget(food, 1_000_000));                     // ngân sách tháng 12/2026
        TransactionEntity old = spend(food, 5_000_000, at(MONTH - 1, YEAR, 10, 9), Constants.TYPE_EXPENSE);
        assertNull("giao dịch tháng 11 không ảnh hưởng ngân sách tháng 12", BudgetChecker.evaluate(db, levels, old));
    }

    @Test
    public void checker_otherCategory_doesNotTrigger() {
        repo.saveSync(budget(food, 1_000_000));
        TransactionEntity t = spend(transport, 5_000_000, at(MONTH, YEAR, 3, 9), Constants.TYPE_EXPENSE);
        assertNull(BudgetChecker.evaluate(db, levels, t));
    }

    @Test
    public void deleteBudget_thenRecreate_startsFresh() {
        Budget b = budget(food, 1_000_000);
        repo.saveSync(b);
        db.budgetDao().delete(b);
        assertNull(db.budgetDao().findSync(food, MONTH, YEAR));
        assertEquals(0, repo.saveSync(budget(food, 2_000_000)));
    }

    // ------------------------------------------------------------------ v4: rollover, ngân sách tổng

    @Test
    public void rollover_addsPositiveLeftoverOfPreviousMonthOnly() {
        Budget nov = budget(food, 1_000_000);
        nov.month = 11;
        db.budgetDao().insert(nov);
        spend(food, 700_000, at(11, YEAR, 10, 12), Constants.TYPE_EXPENSE);   // dư 300.000

        Budget dec = budget(food, 2_000_000);
        dec.rollover = true;
        dec.id = db.budgetDao().insert(dec);
        spend(food, 2_100_000, at(MONTH, YEAR, 5, 12), Constants.TYPE_EXPENSE);

        assertEquals(300_000, BudgetRepository.carrySync(db, dec));
        PeriodUtils.Range r = BudgetRepository.monthRange(MONTH, YEAR);
        PeriodUtils.Range p = BudgetRepository.monthRange(11, YEAR);
        BudgetWithSpent row = db.budgetDao().getWithSpentAndCarrySync(MONTH, YEAR, r.from, r.to,
                11, YEAR, p.from, p.to).get(0);
        assertEquals(2_300_000, row.effectiveLimit());
        assertEquals(200_000, row.remaining());

        // Tắt rollover: không cộng.
        dec.rollover = false;
        assertEquals(0, BudgetRepository.carrySync(db, dec));

        // Tháng trước chi vượt: không trừ sang tháng này.
        spend(food, 1_000_000, at(11, YEAR, 11, 12), Constants.TYPE_EXPENSE);
        dec.rollover = true;
        assertEquals(0, BudgetRepository.carrySync(db, dec));
    }

    @Test
    public void totalBudget_notifiesOncePerLevel() {
        com.example.btlandroi.data.entity.MonthBudget mb = new com.example.btlandroi.data.entity.MonthBudget();
        mb.year = YEAR; mb.month = MONTH; mb.amountLimit = 1_000_000;
        db.monthBudgetDao().upsert(mb);
        TransactionEntity a = spend(food, 500_000, at(MONTH, YEAR, 3, 12), Constants.TYPE_EXPENSE);
        assertNull(BudgetChecker.evaluateTotal(db, levels, a, "Tổng"));
        TransactionEntity b = spend(transport, 350_000, at(MONTH, YEAR, 4, 12), Constants.TYPE_EXPENSE);
        BudgetChecker.Alert warn = BudgetChecker.evaluateTotal(db, levels, b, "Tổng");
        assertNotNull(warn);
        assertEquals(BudgetThreshold.WARNING, warn.level);
        assertNull(BudgetChecker.evaluateTotal(db, levels, b, "Tổng"));
        TransactionEntity c = spend(food, 200_000, at(MONTH, YEAR, 5, 12), Constants.TYPE_EXPENSE);
        assertEquals(BudgetThreshold.EXCEEDED, BudgetChecker.evaluateTotal(db, levels, c, "Tổng").level);
    }
}
