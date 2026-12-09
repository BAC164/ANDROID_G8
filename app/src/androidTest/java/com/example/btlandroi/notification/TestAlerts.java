package com.example.btlandroi.notification;

/** Tạo BudgetChecker.Alert cho test (constructor là package-private). */
final class TestAlerts {
    private TestAlerts() { }

    static BudgetChecker.Alert make(int level, long spent) {
        return new BudgetChecker.Alert(7L, "Ăn uống", level, spent, 1_000_000, 12, 2026);
    }
}
