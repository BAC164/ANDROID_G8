package com.example.btlandroi.ui.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.util.Constants;

import org.junit.Test;

public class BalanceRulesTest {

    private static TransactionEntity old(int type, long amount, long walletId) {
        TransactionEntity t = new TransactionEntity();
        t.type = type; t.amount = amount; t.walletId = walletId;
        return t;
    }

    @Test public void newExpenseWithinBalanceIsFine() {
        assertFalse(BalanceRules.goesNegative(100, null, 1, Constants.TYPE_EXPENSE, 100));
        assertEquals(0, BalanceRules.projected(100, null, 1, Constants.TYPE_EXPENSE, 100));
    }

    @Test public void newExpenseOverBalanceWarns() {
        assertTrue(BalanceRules.goesNegative(100, null, 1, Constants.TYPE_EXPENSE, 101));
        assertEquals(-1, BalanceRules.projected(100, null, 1, Constants.TYPE_EXPENSE, 101));
    }

    @Test public void incomeNeverWarns() {
        assertFalse(BalanceRules.goesNegative(-50, null, 1, Constants.TYPE_INCOME, 10));
    }

    @Test public void editingExpenseDoesNotDoubleCount() {
        // Ví còn 20 sau khi đã chi 80; sửa khoản chi đó thành 100 → số dư dự kiến 0, không âm.
        TransactionEntity o = old(Constants.TYPE_EXPENSE, 80, 1);
        assertEquals(0, BalanceRules.projected(20, o, 1, Constants.TYPE_EXPENSE, 100));
        assertFalse(BalanceRules.goesNegative(20, o, 1, Constants.TYPE_EXPENSE, 100));
        assertTrue(BalanceRules.goesNegative(20, o, 1, Constants.TYPE_EXPENSE, 101));
    }

    @Test public void editingIncomeIntoExpenseRemovesOldIncome() {
        TransactionEntity o = old(Constants.TYPE_INCOME, 50, 1);   // ví 60 đang gồm +50
        assertEquals(-40, BalanceRules.projected(60, o, 1, Constants.TYPE_EXPENSE, 50));
        assertTrue(BalanceRules.goesNegative(60, o, 1, Constants.TYPE_EXPENSE, 50));
    }

    @Test public void movingToAnotherWalletIgnoresOldEffect() {
        TransactionEntity o = old(Constants.TYPE_EXPENSE, 80, 1);
        assertEquals(10, BalanceRules.projected(100, o, 2, Constants.TYPE_EXPENSE, 90));
    }
}
