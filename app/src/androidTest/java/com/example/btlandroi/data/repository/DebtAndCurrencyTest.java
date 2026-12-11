package com.example.btlandroi.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Debt;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.DebtWithPaid;
import com.example.btlandroi.util.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** Sổ vay nợ và quy đổi amountVnd (bản 2.0) trên Room in-memory. */
@RunWith(AndroidJUnit4.class)
public class DebtAndCurrencyTest {

    private static final long NOW = 1_800_000_000_000L;

    private AppDatabase db;
    private DebtRepository repo;
    private long vndWallet, usdWallet;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        repo = new DebtRepository(db);
        vndWallet = wallet("Tiền mặt", "VND", 0, 1, 1_000_000);
        usdWallet = wallet("USD", "USD", 2, 25_000, 10_000);   // 100,00 USD
    }

    @After
    public void tearDown() { db.close(); }

    private long wallet(String name, String currency, int decimals, double rate, long initial) {
        Wallet w = new Wallet();
        w.name = name;
        w.currency = currency;
        w.decimals = decimals;
        w.rateToVnd = rate;
        w.initialBalance = initial;
        w.colorCode = 0xFF43A047;
        return db.walletDao().insert(w);
    }

    private Debt debt(int direction, long amount, long due) {
        Debt d = new Debt();
        d.person = "  An ";
        d.direction = direction;
        d.amount = amount;
        d.dueDate = due;
        return d;
    }

    @Test
    public void lend_createsExpenseInLendCategory_andPaymentsReduceRemaining() {
        Debt d = debt(Debt.LEND, 1_000_000, 0);
        assertEquals(0, repo.createSync(d, vndWallet, NOW));
        assertEquals("An", d.person);

        List<TransactionEntity> txs = db.transactionDao().allSync();
        assertEquals(1, txs.size());
        TransactionEntity origin = txs.get(0);
        assertEquals(Constants.TYPE_EXPENSE, origin.type);
        assertEquals(d.id, origin.debtId);
        assertEquals(1_000_000, origin.amountVnd);
        Category c = db.categoryDao().getByIdSync(origin.categoryId);
        assertEquals("Cho vay", c.name);
        assertEquals(false, c.isSystem);

        // Giao dịch gốc KHÔNG tính là đã trả.
        assertEquals(0, db.debtDao().getWithPaidSync(d.id).paid);

        assertEquals(0, repo.recordPaymentSync(d.id, 300_000, vndWallet, NOW + 1));
        DebtWithPaid p = db.debtDao().getWithPaidSync(d.id);
        assertEquals(300_000, p.paid);
        assertEquals(700_000, p.remaining());

        assertEquals(R.string.debt_error_overpay, repo.recordPaymentSync(d.id, 700_001, vndWallet, NOW + 2));
        assertEquals(R.string.debt_error_amount, repo.recordPaymentSync(d.id, 0, vndWallet, NOW + 2));
        assertEquals(R.string.debt_error_wallet, repo.recordPaymentSync(d.id, 1, usdWallet, NOW + 2));

        assertEquals(0, repo.recordPaymentSync(d.id, 700_000, vndWallet, NOW + 3));
        assertEquals(true, db.debtDao().getWithPaidSync(d.id).isSettled());

        // Lần thứ hai dùng lại danh mục "Thu nợ" đã tạo, không tạo trùng.
        TransactionEntity last = db.transactionDao().getByIdSync(3);
        TransactionEntity prev = db.transactionDao().getByIdSync(2);
        assertEquals(Constants.TYPE_INCOME, last.type);
        assertEquals(prev.categoryId, last.categoryId);
    }

    @Test
    public void borrow_withoutWallet_createsNoTransaction_repayIsExpense() {
        Debt d = debt(Debt.BORROW, 500_000, NOW + 3_600_000);
        assertEquals(0, repo.createSync(d, 0, NOW));
        assertEquals(0, db.transactionDao().allSync().size());

        assertEquals(0, repo.recordPaymentSync(d.id, 200_000, vndWallet, NOW));
        TransactionEntity t = db.transactionDao().allSync().get(0);
        assertEquals(Constants.TYPE_EXPENSE, t.type);
        assertEquals("Trả nợ", db.categoryDao().getByIdSync(t.categoryId).name);
        assertEquals(200_000, db.debtDao().getWithPaidSync(d.id).paid);
    }

    @Test
    public void dueBy_returnsOnlyOpenDebtsWithDueDate() {
        Debt soon = debt(Debt.LEND, 100, NOW + 1000);
        Debt late = debt(Debt.LEND, 100, NOW + 10 * 86_400_000L);
        Debt none = debt(Debt.LEND, 100, 0);
        Debt paid = debt(Debt.BORROW, 100, NOW - 1000);
        repo.createSync(soon, 0, NOW);
        repo.createSync(late, 0, NOW);
        repo.createSync(none, 0, NOW);
        repo.createSync(paid, 0, NOW);
        repo.recordPaymentSync(paid.id, 100, vndWallet, NOW);

        List<DebtWithPaid> due = db.debtDao().dueBySync(NOW + 86_400_000L);
        assertEquals(1, due.size());
        assertEquals(soon.id, due.get(0).debt.id);
    }

    @Test
    public void deleteDebt_keepsTransactionsButUnlinks() {
        Debt d = debt(Debt.LEND, 1_000, 0);
        repo.createSync(d, vndWallet, NOW);
        db.debtDao().unlinkTransactions(d.id);
        db.debtDao().delete(d);
        assertNull(db.debtDao().getWithPaidSync(d.id));
        TransactionEntity t = db.transactionDao().allSync().get(0);
        assertEquals(0, t.debtId);
    }

    @Test
    public void validation() {
        Debt d = debt(Debt.LEND, 1_000, 0);
        d.person = "   ";
        assertEquals(R.string.debt_error_person, repo.createSync(d, 0, NOW));
        Debt e = debt(Debt.LEND, 0, 0);
        assertEquals(R.string.debt_error_amount, repo.createSync(e, 0, NOW));
        Debt f = debt(Debt.LEND, 1_000, 0);
        assertEquals(R.string.debt_error_wallet, repo.createSync(f, usdWallet, NOW));
    }

    @Test
    public void amountVnd_filledFromWalletRate_whenNotGiven() {
        long food = db.categoryDao().insert(cat());
        TransactionEntity t = new TransactionEntity();
        t.amount = 1_050;            // 10,50 USD
        t.type = Constants.TYPE_EXPENSE;
        t.categoryId = food;
        t.walletId = usdWallet;
        t.date = NOW;
        t.id = db.transactionDao().insert(t);
        assertEquals(262_500, db.transactionDao().getByIdSync(t.id).amountVnd);

        // Đã có amountVnd (tỷ giá lúc giao dịch do người dùng nhập) thì giữ nguyên.
        TransactionEntity u = new TransactionEntity(t);
        u.id = 0;
        u.amountVnd = 270_000;
        u.id = db.transactionDao().insert(u);
        assertEquals(270_000, db.transactionDao().getByIdSync(u.id).amountVnd);

        // Tổng tài sản: 1.000.000 (VND) + 100 USD × 25.000 − 262.500 − 270.000.
        assertEquals(1_000_000 + 2_500_000 - 262_500 - 270_000, db.statsDao().totalBalanceSync());
        // Số dư ví USD vẫn tính bằng USD (cent): 10.000 − 1.050 − 1.050.
        assertEquals(7_900, db.walletDao().getWithBalanceSync(usdWallet).balance);
    }

    private static Category cat() {
        Category c = new Category();
        c.name = "Ăn";
        c.type = Constants.TYPE_EXPENSE;
        c.colorCode = 1;
        return c;
    }

    // ------------------------------------------------------------------ Ví ngoại tệ

    @Test
    public void transferAcrossCurrencies_bothHalvesSameVnd_totalUnchanged() {
        WalletRepository wr = new WalletRepository(db);
        long before = db.statsDao().totalBalanceSync();
        // Chuyển 20,00 USD (= 500.000 ₫ theo tỷ giá ví) sang ví VND, thực nhận 498.000 ₫.
        assertEquals(0, wr.transferSync(usdWallet, vndWallet, 2_000, 498_000, NOW, "out", "in", null));
        List<TransactionEntity> txs = db.transactionDao().allSync();
        assertEquals(2, txs.size());
        for (TransactionEntity t : txs) assertEquals(500_000, t.amountVnd);
        assertEquals(8_000, db.walletDao().getWithBalanceSync(usdWallet).balance);
        assertEquals(1_498_000, db.walletDao().getWithBalanceSync(vndWallet).balance);
        assertEquals(before, db.statsDao().totalBalanceSync());

        // Khác loại tiền mà không có số tiền nhận: lỗi, không ghi gì.
        assertEquals(R.string.transfer_error_received,
                wr.transferSync(usdWallet, vndWallet, 100, -1, NOW, null, null, null));
        assertEquals(2, db.transactionDao().allSync().size());

        // Cùng loại tiền: bỏ qua amountIn.
        long vnd2 = wallet("Ngân hàng", "VND", 0, 1, 0);
        assertEquals(0, wr.transferSync(vndWallet, vnd2, 100_000, 5, NOW, null, null, null));
        assertEquals(100_000, db.walletDao().getWithBalanceSync(vnd2).balance);
    }

    @Test
    public void walletCurrency_lockedOnceUsed_andDeleteMovesOnlyToSameCurrency() {
        WalletRepository wr = new WalletRepository(db);
        Wallet usd = db.walletDao().getByIdSync(usdWallet);
        usd.rateToVnd = 26_000;
        assertEquals(0, wr.saveSync(usd));                 // chưa có giao dịch: đổi tỷ giá được
        usd.currency = "EUR";
        assertEquals(0, wr.saveSync(usd));                 // và đổi loại tiền được
        assertEquals(2, db.walletDao().getByIdSync(usdWallet).decimals);

        wr.transferSync(usdWallet, vndWallet, 100, 2_600, NOW, null, null, null);
        Wallet eur = db.walletDao().getByIdSync(usdWallet);
        eur.currency = "USD";
        assertEquals(R.string.wallet_error_currency_locked, wr.saveSync(eur));
        eur.currency = "EUR";
        eur.rateToVnd = 0;
        assertEquals(R.string.wallet_error_rate, wr.saveSync(eur));

        // Ví VND đổi tỷ giá bị bỏ qua (luôn 1).
        Wallet vnd = db.walletDao().getByIdSync(vndWallet);
        vnd.rateToVnd = 5;
        assertEquals(0, wr.saveSync(vnd));
        assertEquals(1.0, db.walletDao().getByIdSync(vndWallet).rateToVnd, 0);

        assertEquals(R.string.wallet_error_currency_mismatch,
                wr.deleteSync(db.walletDao().getByIdSync(usdWallet), vndWallet));
        assertNotNull(db.walletDao().getByIdSync(usdWallet));
    }
}
