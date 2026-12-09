package com.example.btlandroi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.database.sqlite.SQLiteConstraintException;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.data.dao.TransactionDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.db.DefaultData;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.util.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Kiểm thử TransactionDao (T1.5) trên Room in-memory. Chủ sở hữu: TV1.
 * Chạy trên emulator/máy thật:  ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class TransactionDaoTest {

    private AppDatabase db;
    private TransactionDao dao;
    private long cash, food, salary;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        dao = db.transactionDao();

        Wallet w = new Wallet();
        w.name = "Tiền mặt";
        w.colorCode = 0xFF43A047;
        cash = db.walletDao().insert(w);

        food = category("Ăn uống", Constants.TYPE_EXPENSE, 0xFFFF7043);
        salary = category("Lương", Constants.TYPE_INCOME, 0xFF66BB6A);
    }

    @After
    public void tearDown() {
        db.close();
    }

    private long category(String name, int type, int color) {
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.iconName = "ic_cat_other";
        c.colorCode = color;
        return db.categoryDao().insert(c);
    }

    private TransactionEntity tx(long amount, int type, long cat, long date, String note) {
        TransactionEntity t = new TransactionEntity();
        t.amount = amount;
        t.type = type;
        t.categoryId = cat;
        t.walletId = cash;
        t.date = date;
        t.note = note;
        t.id = dao.insert(t);
        return t;
    }

    // ---------------------------------------------------------------- Tiêu chí T1.5

    @Test
    public void insertThree_queryByRange_returnsDetailsNewestFirst() {
        tx(50_000, Constants.TYPE_EXPENSE, food, 1_000, "Phở");
        tx(10_000_000, Constants.TYPE_INCOME, salary, 3_000, "Lương tháng");
        tx(30_000, Constants.TYPE_EXPENSE, food, 2_000, null);

        List<TransactionDetail> list = dao.getByRangeSync(0, 10_000);

        assertEquals(3, list.size());
        assertEquals(3_000, list.get(0).transaction.date);   // mới nhất trước
        assertEquals(1_000, list.get(2).transaction.date);
        TransactionDetail first = list.get(0);
        assertEquals("Lương", first.categoryName);
        assertEquals("Tiền mặt", first.walletName);
        assertEquals(0xFF66BB6A, first.categoryColor);
        assertEquals("ic_cat_other", first.categoryIcon);
    }

    @Test
    public void range_isClosedOnBothEnds() {
        tx(1, Constants.TYPE_EXPENSE, food, 999, null);
        tx(2, Constants.TYPE_EXPENSE, food, 1_000, null);   // = from → lấy
        tx(3, Constants.TYPE_EXPENSE, food, 2_000, null);   // = to → lấy
        tx(4, Constants.TYPE_EXPENSE, food, 2_001, null);

        assertEquals(2, dao.getByRangeSync(1_000, 2_000).size());
    }

    @Test
    public void sameDate_orderedByIdDesc() {
        TransactionEntity a = tx(1, Constants.TYPE_EXPENSE, food, 5_000, "a");
        TransactionEntity b = tx(2, Constants.TYPE_EXPENSE, food, 5_000, "b");

        List<TransactionDetail> list = dao.getByRangeSync(0, 10_000);
        assertEquals(b.id, list.get(0).transaction.id);
        assertEquals(a.id, list.get(1).transaction.id);
    }

    @Test
    public void update_changesStoredRow() {
        TransactionEntity t = tx(50_000, Constants.TYPE_EXPENSE, food, 1_000, "cũ");
        t.amount = 75_000;
        t.note = "mới";

        assertEquals(1, dao.update(t));
        TransactionEntity saved = dao.getByIdSync(t.id);
        assertEquals(75_000, saved.amount);
        assertEquals("mới", saved.note);
    }

    @Test
    public void delete_thenReinsertCopy_restoresSameRow() {   // nền tảng cho hoàn tác (T1.10)
        TransactionEntity t = tx(50_000, Constants.TYPE_EXPENSE, food, 1_000, "Phở");
        TransactionEntity backup = new TransactionEntity(t);

        assertEquals(1, dao.delete(t));
        assertNull(dao.getByIdSync(t.id));

        dao.insert(backup);
        TransactionEntity restored = dao.getByIdSync(t.id);
        assertEquals(50_000, restored.amount);
        assertEquals("Phở", restored.note);
    }

    // ---------------------------------------------------------------- Ràng buộc khóa ngoại

    @Test
    public void deleteCategoryInUse_isRejected() {
        tx(50_000, Constants.TYPE_EXPENSE, food, 1_000, null);
        assertThrows(SQLiteConstraintException.class, () ->
                db.getOpenHelper().getWritableDatabase()
                        .execSQL("DELETE FROM categories WHERE id = " + food));
    }

    @Test
    public void deleteWalletInUse_isRejected() {
        tx(50_000, Constants.TYPE_EXPENSE, food, 1_000, null);
        assertThrows(SQLiteConstraintException.class, () ->
                db.getOpenHelper().getWritableDatabase()
                        .execSQL("DELETE FROM wallets WHERE id = " + cash));
    }

    @Test
    public void insertWithUnknownCategory_isRejected() {
        TransactionEntity t = new TransactionEntity();
        t.amount = 1;
        t.categoryId = 9_999;
        t.walletId = cash;
        assertThrows(SQLiteConstraintException.class, () -> dao.insert(t));
    }

    // ---------------------------------------------------------------- Dữ liệu mặc định

    @Test
    public void defaultData_seedsCategoriesSystemTransferAndCashWallet() {
        AppDatabase fresh = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        try {
            DefaultData.seed(fresh);
            assertNotEquals(0, fresh.statsDao().categoryIdsSync(Constants.TYPE_EXPENSE).size());
            assertNotEquals(0, fresh.statsDao().categoryIdsSync(Constants.TYPE_INCOME).size());
            assertEquals(1, fresh.statsDao().walletIdsSync().size());
            // "Chuyển khoản" là danh mục hệ thống: không nằm trong danh sách categoryIdsSync (isSystem = 0)
            long total = fresh.getOpenHelper().getReadableDatabase()
                    .compileStatement("SELECT COUNT(*) FROM categories").simpleQueryForLong();
            long system = fresh.getOpenHelper().getReadableDatabase()
                    .compileStatement("SELECT COUNT(*) FROM categories WHERE isSystem = 1").simpleQueryForLong();
            assertEquals(1, system);
            assertEquals(total - 1, fresh.statsDao().categoryIdsSync(Constants.TYPE_EXPENSE).size()
                    + fresh.statsDao().categoryIdsSync(Constants.TYPE_INCOME).size());
        } finally {
            fresh.close();
        }
    }
}
