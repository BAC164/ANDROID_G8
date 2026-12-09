package com.example.btlandroi.recurring;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.db.DefaultData;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Goal;
import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.repository.BackupRepository;
import com.example.btlandroi.data.repository.GoalRepository;
import com.example.btlandroi.data.repository.RecurringRepository;
import com.example.btlandroi.util.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

@RunWith(AndroidJUnit4.class)
public class RecurringAndGoalTest {

    private static final TimeZone TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private AppDatabase db;
    private RecurringRepository recs;
    private GoalRepository goals;
    private long walletId, catId;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        DefaultData.seed(db);
        recs = new RecurringRepository(db);
        goals = new GoalRepository(db);
        walletId = db.walletDao().getAllSync().get(0).id;
        catId = db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE).get(0).id;
    }

    @After
    public void tearDown() { db.close(); }

    private static long at(int y, int m, int d, int h) {
        Calendar c = Calendar.getInstance(TZ, Locale.ROOT);
        c.clear();
        c.set(y, m - 1, d, h, 0, 0);
        return c.getTimeInMillis();
    }

    private Recurring rule(int freq, long nextDue) {
        Recurring r = new Recurring();
        r.amount = 100_000;
        r.type = Constants.TYPE_EXPENSE;
        r.categoryId = catId;
        r.walletId = walletId;
        r.frequency = freq;
        r.nextDue = nextDue;
        r.anchorDay = RecurrenceRules.dayOfMonth(nextDue, TZ);
        return r;
    }

    // ------------------------------------------------------------------ Giao dịch định kỳ

    @Test
    public void notDueYet_createsNothing() {
        assertEquals(0, recs.saveSync(rule(Recurring.MONTHLY, at(2026, 12, 20, 8))));
        assertEquals(0, RecurringProcessor.processSync(db, at(2026, 12, 10, 8), TZ).size());
        assertEquals(0, db.transactionDao().countSync());
    }

    @Test
    public void monthlyRule_catchesUpMissedMonths_andAdvancesNextDue() {
        Recurring r = rule(Recurring.MONTHLY, at(2026, 10, 5, 8));
        assertEquals(0, recs.saveSync(r));
        List<TransactionEntity> made = RecurringProcessor.processSync(db, at(2026, 12, 10, 9), TZ);

        assertEquals(3, made.size());                       // 05/10, 05/11, 05/12
        assertEquals(3, db.transactionDao().countSync());
        assertEquals(at(2026, 10, 5, 8), made.get(0).date);
        assertEquals(at(2026, 12, 5, 8), made.get(2).date);
        assertEquals(at(2027, 1, 5, 8), db.recurringDao().getByIdSync(r.id).nextDue);
        assertEquals(100_000, made.get(0).amount);
    }

    @Test
    public void runningTwice_doesNotDuplicate() {
        assertEquals(0, recs.saveSync(rule(Recurring.DAILY, at(2026, 12, 8, 8))));
        long now = at(2026, 12, 10, 12);
        assertEquals(3, RecurringProcessor.processSync(db, now, TZ).size());   // 8, 9, 10
        assertEquals(0, RecurringProcessor.processSync(db, now, TZ).size());
        assertEquals(3, db.transactionDao().countSync());
    }

    @Test
    public void pausedRule_isSkipped() {
        Recurring r = rule(Recurring.DAILY, at(2026, 12, 8, 8));
        r.active = false;
        assertEquals(0, recs.saveSync(r));
        assertEquals(0, RecurringProcessor.processSync(db, at(2026, 12, 10, 12), TZ).size());
    }

    @Test
    public void veryOldRule_isCappedAndJumpsToFuture() {
        Recurring r = rule(Recurring.DAILY, at(2020, 1, 1, 8));
        assertEquals(0, recs.saveSync(r));
        long now = at(2026, 12, 10, 12);
        List<TransactionEntity> made = RecurringProcessor.processSync(db, now, TZ);
        assertEquals(RecurringProcessor.MAX_CATCH_UP, made.size());
        assertTrue(db.recurringDao().getByIdSync(r.id).nextDue > now);
        assertEquals(0, RecurringProcessor.processSync(db, now, TZ).size());
    }

    @Test
    public void saveValidation() {
        Recurring r = rule(Recurring.DAILY, at(2026, 12, 8, 8));
        r.amount = 0;
        assertEquals(R.string.recurring_error_amount, recs.saveSync(r));
        r = rule(Recurring.DAILY, at(2026, 12, 8, 8));
        r.walletId = 0;
        assertEquals(R.string.recurring_error_pick, recs.saveSync(r));
        r = rule(Recurring.DAILY, 0);
        assertEquals(R.string.recurring_error_date, recs.saveSync(r));
    }

    @Test
    public void deletingCategory_removesItsRules() {
        Recurring r = rule(Recurring.DAILY, at(2026, 12, 8, 8));
        assertEquals(0, recs.saveSync(r));
        Category c = db.categoryDao().getByIdSync(catId);
        db.categoryDao().delete(c);
        assertEquals(0, db.recurringDao().allSync().size());
    }

    // ------------------------------------------------------------------ Mục tiêu

    private Goal goal(String name, long target) {
        Goal g = new Goal();
        g.name = name;
        g.targetAmount = target;
        return g;
    }

    @Test
    public void goal_validation_andDuplicateName() {
        assertEquals(R.string.name_error_empty, goals.saveSync(goal("  ", 100)));
        assertEquals(R.string.goal_error_target, goals.saveSync(goal("Xe máy", 0)));
        assertEquals(0, goals.saveSync(goal("Xe máy", 30_000_000)));
        assertEquals(R.string.name_error_duplicate, goals.saveSync(goal("xe máy", 1_000)));
    }

    @Test
    public void goal_contributeAndWithdraw() {
        Goal g = goal("Du lịch", 10_000_000);
        assertEquals(0, goals.saveSync(g));
        assertEquals(0, goals.contributeSync(g.id, 4_000_000));
        assertEquals(4_000_000, db.goalDao().getByIdSync(g.id).savedAmount);
        assertEquals(0, goals.contributeSync(g.id, -1_000_000));
        assertEquals(3_000_000, db.goalDao().getByIdSync(g.id).savedAmount);
        assertEquals(R.string.goal_error_withdraw, goals.contributeSync(g.id, -3_000_001));
        assertEquals(R.string.goal_error_delta, goals.contributeSync(g.id, 0));
        assertEquals(R.string.goal_error_missing, goals.contributeSync(9999, 5));
        assertEquals(3_000_000, db.goalDao().getByIdSync(g.id).savedAmount);
    }

    // ------------------------------------------------------------------ Gợi ý trong form

    @Test
    public void pickableLists_putMostUsedFirst() {
        List<Category> cats = db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE);
        Category rare = cats.get(0), often = cats.get(3);
        Wallet w2 = new Wallet();
        w2.name = "B"; w2.colorCode = 1;
        w2.id = db.walletDao().insert(w2);
        for (int i = 0; i < 3; i++) {
            TransactionEntity t = new TransactionEntity();
            t.type = Constants.TYPE_EXPENSE; t.amount = 1; t.date = 1;
            t.categoryId = often.id; t.walletId = w2.id;
            db.transactionDao().insert(t);
        }
        assertEquals(often.id, db.transactionDao().pickableCategoriesSync(Constants.TYPE_EXPENSE).get(0).id);
        assertEquals(w2.id, db.transactionDao().pickableWalletsSync().get(0).id);
        assertFalse(db.transactionDao().pickableCategoriesSync(Constants.TYPE_EXPENSE).get(0).id == rare.id);
    }

    // ------------------------------------------------------------------ Sao lưu

    @Test
    public void backup_includesRecurringAndGoals() {
        Recurring r = rule(Recurring.WEEKLY, at(2026, 12, 20, 8));
        r.note = "Tiền nhà";
        assertEquals(0, recs.saveSync(r));
        Goal g = goal("Laptop", 20_000_000);
        g.savedAmount = 5_000_000;
        assertEquals(0, goals.saveSync(g));

        BackupRepository repo = new BackupRepository(db);
        String json = repo.exportSync();
        db.clearAllTables();
        assertEquals(0, repo.restoreSync(json));

        assertEquals(1, db.recurringDao().allSync().size());
        assertEquals("Tiền nhà", db.recurringDao().allSync().get(0).note);
        assertEquals(Recurring.WEEKLY, db.recurringDao().allSync().get(0).frequency);
        assertEquals(5_000_000, db.goalDao().allSync().get(0).savedAmount);
    }
}
