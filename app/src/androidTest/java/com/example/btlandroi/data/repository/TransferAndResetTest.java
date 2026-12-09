package com.example.btlandroi.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.util.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Kiểm thử chuyển tiền giữa ví (T2.9) và xóa dữ liệu (T2.10). Chủ sở hữu: TV2. */
@RunWith(AndroidJUnit4.class)
public class TransferAndResetTest {

    private AppDatabase db;
    private WalletRepository wallets;
    private long a, b;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        wallets = new WalletRepository(db);
        Wallet wa = wallet("A", 1_000_000);
        Wallet wb = wallet("B", 200_000);
        wallets.saveSync(wa);
        wallets.saveSync(wb);
        a = wa.id;
        b = wb.id;
    }

    @After
    public void tearDown() { db.close(); }

    private Wallet wallet(String name, long initial) {
        Wallet w = new Wallet();
        w.name = name;
        w.initialBalance = initial;
        w.colorCode = 0xFF43A047;
        return w;
    }

    private long balance(long id) { return db.walletDao().getWithBalanceSync(id).balance; }

    private long total() {
        long s = 0;
        for (WalletWithBalance w : db.walletDao().getAllWithBalanceSync()) s += w.balance;
        return s;
    }

    @Test
    public void transfer_movesMoney_totalUnchanged_createsTwoTransactions() {
        long before = total();
        assertEquals(0, wallets.transferSync(a, b, 300_000, 5_000L, "đi", "đến", null));

        assertEquals(700_000, balance(a));
        assertEquals(500_000, balance(b));
        assertEquals(before, total());
        assertEquals(2, db.transactionDao().countSync());
    }

    @Test
    public void transfer_usesSystemCategory_creatingItIfMissing() {
        wallets.transferSync(a, b, 100, 1L, null, null, null);
        long sys = db.walletDao().systemCategoryId();
        assertTrue(sys > 0);
        Category c = db.categoryDao().getByIdSync(sys);
        assertTrue(c.isSystem);
        // Danh mục hệ thống không xuất hiện trong danh sách người dùng quản lý.
        assertEquals(0, db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE).size());
    }

    @Test
    public void transfer_failureBetweenWrites_leavesNothingBehind() {
        long before = total();
        assertThrows(IllegalStateException.class, () ->
                wallets.transferSync(a, b, 300_000, 5_000L, null, null, () -> {
                    throw new IllegalStateException("giả lập lỗi giữa chừng");
                }));
        assertEquals(0, db.transactionDao().countSync());
        assertEquals(1_000_000, balance(a));
        assertEquals(200_000, balance(b));
        assertEquals(before, total());
    }

    @Test
    public void transfer_validation_rejectsWithoutWriting() {
        assertEquals(R.string.transfer_error_insufficient, wallets.transferSync(a, b, 1_000_001, 1L, null, null, null));
        assertEquals(R.string.transfer_error_same, wallets.transferSync(a, a, 10, 1L, null, null, null));
        assertEquals(R.string.transfer_error_amount, wallets.transferSync(a, b, 0, 1L, null, null, null));
        assertEquals(0, db.transactionDao().countSync());
    }

    @Test
    public void transfer_allBalanceOfSource_leavesZero() {
        assertEquals(0, wallets.transferSync(a, b, 1_000_000, 1L, null, null, null));
        assertEquals(0, balance(a));
        assertEquals(1_200_000, balance(b));
    }

    @Test
    public void resetAll_clearsEverything_thenSeedsDefaults() {
        wallets.transferSync(a, b, 100, 1L, null, null, null);
        TransactionEntity t = new TransactionEntity();
        t.categoryId = db.walletDao().systemCategoryId();
        t.walletId = a;
        t.amount = 5;
        t.date = 1;
        db.transactionDao().insert(t);

        new DataResetRepository(db).resetAllSync();

        assertEquals(0, db.transactionDao().countSync());
        assertEquals(1, db.walletDao().count());                       // ví "Tiền mặt" mặc định
        assertEquals("Tiền mặt", db.walletDao().getAllSync().get(0).name);
        assertTrue(db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE).size() >= 8);
        assertTrue(db.walletDao().systemCategoryId() > 0);
    }
}
