package com.example.btlandroi.ui;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static org.hamcrest.Matchers.anything;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.btlandroi.MainActivity;
import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.db.DefaultData;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Luồng giao diện thật: mở app, thêm một giao dịch, thấy nó trong danh sách, lọc và tìm không dấu. */
@RunWith(AndroidJUnit4.class)
public class AddTransactionFlowTest {

    @Before
    public void resetDatabase() {
        AppDatabase db = AppDatabase.getInstance(ApplicationProvider.getApplicationContext());
        db.clearAllTables();
        DefaultData.seed(db);
        // Ví có sẵn tiền để khoản chi không bật cảnh báo số dư âm.
        db.getOpenHelper().getWritableDatabase().execSQL("UPDATE wallets SET initialBalance = 100000000");
    }

    private void addExpense(String amount, String note) {
        onView(withId(R.id.fabAdd)).perform(click());
        onView(withId(R.id.etAmount)).perform(replaceText(amount));
        onView(withId(R.id.etNote)).perform(replaceText(note));
        pickFirst(R.id.actvCategory);
        pickFirst(R.id.actvWallet);
        onView(withId(R.id.btnSave)).perform(click());
    }

    private void pickFirst(int dropdownId) {
        onView(withId(dropdownId)).perform(click());
        onData(anything()).inRoot(isPlatformPopup()).atPosition(0).perform(click());
    }

    @Test
    public void addTransaction_showsUpInList() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.transactionListFragment)).perform(click());
            addExpense("50000", "Pho bo");
            onView(withId(R.id.recycler)).check(matches(hasDescendant(withText(containsString("50.000")))));
        }
    }

    @Test
    public void searchBox_hidesNonMatchingRows() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.transactionListFragment)).perform(click());
            addExpense("50000", "Pho bo");
            addExpense("120000", "Xang xe");
            onView(withId(R.id.etSearch)).perform(replaceText("xang"));
            onView(withId(R.id.tvCount)).check(matches(withText(containsString("1 / 2"))));
        }
    }

    @Test
    public void settingsRows_openTheirScreens() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.settingsFragment)).perform(click());
            onView(withId(R.id.rowRecurring)).perform(click());
            onView(withId(R.id.fabAdd)).check(matches(isDisplayed()));
        }
    }
}
