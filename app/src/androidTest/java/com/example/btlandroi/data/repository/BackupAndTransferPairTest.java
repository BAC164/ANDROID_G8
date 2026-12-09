package com.example.btlandroi.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.db.DefaultData;
import com.example.btlandroi.data.entity.Budget;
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

/** Cặp chuyển khoản (transferId), chuyển giao dịch khi xóa ví, sao lưu/khôi phục JSON. */
@RunWith(AndroidJUnit4.class)
public class BackupAndTransferPairTest {

    private AppDatabase db;
    private WalletRepository wallets;
    private long a, b;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        DefaultData.seed(db);
        wallets = new WalletRepository(db);
        Wallet wa = db.walletDao().getAllSync().get(0);
        wa.initialBalance = 1_000_000;
        db.walletDao().update(wa);
        a = wa.id;
        Wallet wb = new Wallet();
        wb.name = "B"; wb.initialBalance = 100_000; wb.colorCode = 0xFF43A047;
        wallets.saveSync(wb);
        b = wb.id;
    }

    @After
    public void tearDown() { db.close(); }

    private long balance(long id) { return db.walletDao().getWithBalanceSync(id).balance; }

    private TransactionEntity expense(long walletId, long amount) {
        Category c = db.categoryDao().getByTypeSync(Constants.TYPE_EXPENSE).get(0);
        TransactionEntity t = new TransactionEntity();
        t.type = Constants.TYPE_EXPENSE; t.amount = amount; t.walletId = walletId;
        t.categoryId = c.id; t.date = 1000L; t.note = "ghi chú";
        t.id = db.transactionDao().insert(t);
        return t;
    }

    // ------------------------------------------------------------------ Cặp chuyển khoản

    @Test
    public void transfer_linksBothHalves_andDeletingPairRestoresBalances() {
        long a0 = balance(a), b0 = balance(b);
        assertEquals(0, wallets.transferSync(a, b, 30_000, 5_000L, "đi", "đến", null));
        List<TransactionDetail> list = db.transactionDao().getByRangeSync(0, 10_000);
        assertEquals(2, list.size());
        long id = list.get(0).transaction.transferId;
        assertTrue(id > 0);
        assertEquals(id, list.get(1).transaction.transferId);
        assertTrue(list.get(0).categoryIsSystem && list.get(1).categoryIsSystem);

        assertEquals(2, db.transactionDao().deleteTransferPair(id));
        assertEquals(0, db.transactionDao().countSync());
        assertEquals(a0, balance(a));
        assertEquals(b0, balance(b));
    }

    @Test
    public void deleteTransferPair_ignoresZeroAndLeavesOrdinaryTransactions() {
        TransactionEntity t = expense(a, 1_000);
        assertEquals(0, db.transactionDao().deleteTransferPair(0));
        assertEquals(1, db.transactionDao().countSync());
        assertEquals(0, t.transferId);
    }

    // ------------------------------------------------------------------ Xóa ví và chuyển giao dịch

    @Test
    public void deleteWalletWithTransactions_movesThemAndKeepsTotal() {
        expense(a, 40_000);
        long total = balance(a) + balance(b);
        Wallet wa = db.walletDao().getByIdSync(a);

        assertEquals(R.string.wallet_error_in_use, wallets.deleteSync(wa, 0));
        assertEquals(R.string.wallet_error_in_use, wallets.deleteSync(wa, a));
        assertEquals(0, wallets.deleteSync(wa, b));

        assertEquals(1, db.walletDao().count());
        assertEquals(1, db.transactionDao().countSync());
        assertEquals(total, balance(b));
    }

    // ------------------------------------------------------------------ Sao lưu / khôi phục

    @Test
    public void backup_roundTrip_restoresEverything() {
        TransactionEntity t = expense(a, 25_000);
        wallets.transferSync(a, b, 10_000, 2_000L, null, "x", null);
        Budget bud = new Budget();
        bud.categoryId = t.categoryId; bud.amountLimit = 500_000; bud.month = 12; bud.year = 2026;
        db.budgetDao().insert(bud);

        BackupRepository repo = new BackupRepository(db);
        String json = repo.exportSync();
        int txs = db.transactionDao().countSync();
        long balA = balance(a), balB = balance(b);

        db.clearAllTables();
        assertEquals(0, db.transactionDao().countSync());
        assertEquals(0, repo.restoreSync(json));

        assertEquals(txs, db.transactionDao().countSync());
        assertEquals(balA, balance(a));
        assertEquals(balB, balance(b));
        assertEquals(1, db.budgetDao().allSync().size());
        // transferId còn nguyên nên vẫn xóa được cả cặp sau khi khôi phục
        long pair = 0;
        for (TransactionEntity x : db.transactionDao().allSync()) if (x.transferId > 0) pair = x.transferId;
        assertEquals(2, db.transactionDao().deleteTransferPair(pair));
    }

    @Test
    public void restore_invalidInput_keepsExistingData() {
        expense(a, 5_000);
        BackupRepository repo = new BackupRepository(db);
        assertEquals(R.string.backup_error_invalid, repo.restoreSync(null));
        assertEquals(R.string.backup_error_invalid, repo.restoreSync("không phải json"));
        assertEquals(R.string.backup_error_invalid, repo.restoreSync("{\"format\":\"khac\"}"));
        assertEquals(R.string.backup_error_newer,
                repo.restoreSync("{\"format\":\"expense-backup\",\"version\":99}"));
        assertEquals(1, db.transactionDao().countSync());
    }

    @Test
    public void restore_brokenForeignKey_rollsBackAndKeepsData() {
        expense(a, 5_000);
        BackupRepository repo = new BackupRepository(db);
        String good = repo.exportSync();
        // giao dịch trỏ tới ví không tồn tại (id 9999) → vi phạm khóa ngoại
        String bad = good.replaceFirst("\"walletId\":\\d+", "\"walletId\":9999");
        assertNotEquals(good, bad);
        assertEquals(R.string.backup_error_invalid, repo.restoreSync(bad));
        assertEquals(1, db.transactionDao().countSync());
        assertEquals(2, db.walletDao().count());
    }
}
