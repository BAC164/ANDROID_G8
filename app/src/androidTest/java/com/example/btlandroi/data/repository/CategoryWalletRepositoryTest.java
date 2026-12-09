package com.example.btlandroi.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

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

/** Kiểm thử quy tắc danh mục và ví (T2.6 – T2.8) trên Room in-memory. Chủ sở hữu: TV2. */
@RunWith(AndroidJUnit4.class)
public class CategoryWalletRepositoryTest {

    private AppDatabase db;
    private CategoryRepository cats;
    private WalletRepository wallets;

    @Before
    public void setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext());
        cats = new CategoryRepository(db);
        wallets = new WalletRepository(db);
    }

    @After
    public void tearDown() { db.close(); }

    private Category category(String name, int type) {
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.colorCode = 0xFFFF7043;
        return c;
    }

    private Wallet wallet(String name, long initial) {
        Wallet w = new Wallet();
        w.name = name;
        w.initialBalance = initial;
        w.colorCode = 0xFF43A047;
        return w;
    }

    private long addTx(long catId, long walletId, int type, long amount) {
        TransactionEntity t = new TransactionEntity();
        t.categoryId = catId;
        t.walletId = walletId;
        t.type = type;
        t.amount = amount;
        t.date = 1_000L;
        return db.transactionDao().insert(t);
    }

    // ------------------------------------------------------------------ Danh mục

    @Test
    public void duplicateName_sameType_rejected_butAllowedAcrossTypes() {
        assertEquals(0, cats.saveSync(category("Khác", Constants.TYPE_EXPENSE)));
        assertEquals(R.string.name_error_duplicate, cats.saveSync(category("  khác ", Constants.TYPE_EXPENSE)));
        assertEquals(0, cats.saveSync(category("Khác", Constants.TYPE_INCOME)));
    }

    @Test
    public void renameToOwnName_isNotDuplicate() {
        Category c = category("Ăn uống", Constants.TYPE_EXPENSE);
        assertEquals(0, cats.saveSync(c));
        c.colorCode = 0xFF42A5F5;
        assertEquals(0, cats.saveSync(c));
        assertEquals(0xFF42A5F5, db.categoryDao().getByIdSync(c.id).colorCode);
    }

    @Test
    public void deleteCategory_withTransactions_requiresTarget_thenMovesThem() {
        Category a = category("A", Constants.TYPE_EXPENSE);
        Category b = category("B", Constants.TYPE_EXPENSE);
        cats.saveSync(a);
        cats.saveSync(b);
        Wallet w = wallet("Ví", 0);
        wallets.saveSync(w);
        long tx = addTx(a.id, w.id, Constants.TYPE_EXPENSE, 100);

        assertEquals(R.string.category_error_in_use, cats.deleteSync(a, 0));
        assertNotNull(db.categoryDao().getByIdSync(a.id));

        assertEquals(0, cats.deleteSync(a, b.id));
        assertNull(db.categoryDao().getByIdSync(a.id));
        assertEquals(b.id, db.transactionDao().getByIdSync(tx).categoryId);
    }

    @Test
    public void deleteCategory_cannotMoveToOtherTypeOrSelf() {
        Category exp = category("Chi", Constants.TYPE_EXPENSE);
        Category inc = category("Thu", Constants.TYPE_INCOME);
        cats.saveSync(exp);
        cats.saveSync(inc);
        Wallet w = wallet("Ví", 0);
        wallets.saveSync(w);
        addTx(exp.id, w.id, Constants.TYPE_EXPENSE, 100);

        assertEquals(R.string.category_error_in_use, cats.deleteSync(exp, inc.id));
        assertEquals(R.string.category_error_in_use, cats.deleteSync(exp, exp.id));
        assertNotNull(db.categoryDao().getByIdSync(exp.id));
    }

    @Test
    public void deleteCategory_withBudget_removesBudgetToo() {
        Category c = category("Có ngân sách", Constants.TYPE_EXPENSE);
        cats.saveSync(c);
        com.example.btlandroi.data.entity.Budget bu = new com.example.btlandroi.data.entity.Budget();
        bu.categoryId = c.id;
        bu.amountLimit = 1_000_000;
        bu.month = 12;
        bu.year = 2026;
        db.budgetDao().insert(bu);

        assertEquals(0, cats.deleteSync(c, 0));
        assertNull(db.categoryDao().getByIdSync(c.id));
    }

    @Test
    public void systemCategory_cannotBeEditedOrDeleted() {
        Category sys = category("Chuyển khoản", Constants.TYPE_EXPENSE);
        sys.isSystem = true;
        sys.id = db.categoryDao().insert(sys);
        assertEquals(R.string.category_error_system, cats.deleteSync(sys, 0));
        sys.name = "Đổi tên";
        assertEquals(R.string.category_error_system, cats.saveSync(sys));
    }

    @Test
    public void editCategory_cannotChangeType() {
        Category c = category("Lương", Constants.TYPE_INCOME);
        cats.saveSync(c);
        c.type = Constants.TYPE_EXPENSE;
        assertEquals(0, cats.saveSync(c));
        assertEquals(Constants.TYPE_INCOME, db.categoryDao().getByIdSync(c.id).type);
    }

    // ------------------------------------------------------------------ Ví

    @Test
    public void walletBalance_followsTransactions_andEditsDeletes() {
        Wallet w = wallet("Ngân hàng", 1_000_000);
        wallets.saveSync(w);
        Category c = category("C", Constants.TYPE_EXPENSE);
        cats.saveSync(c);

        addTx(c.id, w.id, Constants.TYPE_INCOME, 500_000);
        long expense = addTx(c.id, w.id, Constants.TYPE_EXPENSE, 200_000);
        assertEquals(1_300_000, db.walletDao().getWithBalanceSync(w.id).balance);

        TransactionEntity t = db.transactionDao().getByIdSync(expense);
        t.amount = 300_000;
        db.transactionDao().update(t);
        assertEquals(1_200_000, db.walletDao().getWithBalanceSync(w.id).balance);

        db.transactionDao().delete(t);
        assertEquals(1_500_000, db.walletDao().getWithBalanceSync(w.id).balance);
    }

    @Test
    public void walletTotal_isSumOfBalances() {
        wallets.saveSync(wallet("A", 100));
        wallets.saveSync(wallet("B", 250));
        long sum = 0;
        for (WalletWithBalance x : db.walletDao().getAllWithBalanceSync()) sum += x.balance;
        assertEquals(350, sum);
    }

    @Test
    public void walletWithTransactions_cannotBeDeleted() {
        Wallet a = wallet("A", 0);
        Wallet b = wallet("B", 0);
        wallets.saveSync(a);
        wallets.saveSync(b);
        Category c = category("C", Constants.TYPE_EXPENSE);
        cats.saveSync(c);
        addTx(c.id, a.id, Constants.TYPE_EXPENSE, 10);

        assertEquals(R.string.wallet_error_in_use, wallets.deleteSync(a));
        assertEquals(0, wallets.deleteSync(b));
    }

    @Test
    public void lastWallet_cannotBeDeleted() {
        Wallet only = wallet("Duy nhất", 0);
        wallets.saveSync(only);
        assertEquals(R.string.wallet_error_last, wallets.deleteSync(only));
    }

    @Test
    public void wallet_validation() {
        assertEquals(R.string.name_error_empty, wallets.saveSync(wallet("   ", 0)));
        assertEquals(R.string.wallet_error_negative, wallets.saveSync(wallet("Ví", -1)));
        assertEquals(0, wallets.saveSync(wallet("Ví", 0)));
        assertEquals(R.string.name_error_duplicate, wallets.saveSync(wallet("ví", 0)));
    }
}
