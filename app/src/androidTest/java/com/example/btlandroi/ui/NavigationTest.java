package com.example.btlandroi.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;

import androidx.navigation.testing.TestNavHostController;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.btlandroi.R;
import com.example.btlandroi.ui.transaction.TransactionEditFragment;
import com.example.btlandroi.util.Constants;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Kiểm thử nav_main.xml (T1.3, T1.9). Chủ sở hữu: TV1.
 * Đảm bảo mọi tab tới được và form giao dịch mở được từ graph của người khác (TV3).
 */
@RunWith(AndroidJUnit4.class)
public class NavigationTest {

    private TestNavHostController nav;

    @Before
    public void setUp() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            nav = new TestNavHostController(ApplicationProvider.getApplicationContext());
            nav.setGraph(R.navigation.nav_main);
        });
    }

    private void run(Runnable r) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(r);
    }

    @Test
    public void startDestination_isHome() {
        assertEquals(R.id.homeFragment, nav.getCurrentDestination().getId());
    }

    private static final int[] TABS = {R.id.homeFragment, R.id.transactionListFragment,
            R.id.statsFragment, R.id.budgetFragment, R.id.settingsFragment};

    /** Từ MỌI tab sang MỌI tab (25 cặp), kể cả khi hai tab nằm ở graph con của hai người khác nhau. */
    @Test
    public void everyTab_reachesEveryOtherTab() {
        for (int from : TABS) {
            for (int to : TABS) {
                run(() -> {
                    assertTrue(TabNavigator.navigate(nav, from));
                    assertTrue(TabNavigator.navigate(nav, to));
                });
                assertEquals("từ " + from + " sang " + to, to, nav.getCurrentDestination().getId());
            }
        }
    }

    @Test
    public void backFromAnyTab_returnsToHome() {
        run(() -> TabNavigator.navigate(nav, R.id.budgetFragment));
        run(() -> TabNavigator.navigate(nav, R.id.statsFragment));
        run(() -> nav.popBackStack());
        assertEquals(R.id.homeFragment, nav.getCurrentDestination().getId());
    }

    @Test
    public void unknownId_returnsFalse() {
        run(() -> assertFalse(TabNavigator.navigate(nav, R.id.recycler)));
    }

    @Test
    public void editor_opensFromSearchScreenOfTv3() {
        run(() -> {
            TabNavigator.navigate(nav, R.id.statsFragment);
            nav.navigate(R.id.searchFragment);
            TransactionEditFragment.open(nav, 5L);
        });
        assertEquals(R.id.transactionEditFragment, nav.getCurrentDestination().getId());
        run(() -> nav.popBackStack());
        assertEquals(R.id.searchFragment, nav.getCurrentDestination().getId());
    }

    @Test
    public void globalAction_opensEditorFromHome_withId() {
        Bundle args = new Bundle();
        args.putLong(Constants.ARG_TRANSACTION_ID, 42L);
        run(() -> nav.navigate(R.id.action_global_transactionEdit, args));

        assertEquals(R.id.transactionEditFragment, nav.getCurrentDestination().getId());
        assertEquals(42L, nav.getBackStackEntry(R.id.transactionEditFragment)
                .getArguments().getLong(Constants.ARG_TRANSACTION_ID));
    }

    @Test
    public void globalAction_withoutId_defaultsToAddMode() {
        run(() -> nav.navigate(R.id.action_global_transactionEdit));
        assertEquals(0L, nav.getBackStackEntry(R.id.transactionEditFragment)
                .getArguments().getLong(Constants.ARG_TRANSACTION_ID));
    }
}
