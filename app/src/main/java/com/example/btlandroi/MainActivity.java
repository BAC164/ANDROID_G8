package com.example.btlandroi;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.databinding.ActivityMainBinding;
import com.google.android.material.navigation.NavigationBarView;
import com.example.btlandroi.ui.TabNavigator;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Activity duy nhất của app (T1.3). Chủ sở hữu: TV1.
 *
 * Một Activity + nhiều Fragment: NavHostFragment hiển thị các màn hình theo nav_main.xml.
 * id mục menu TRÙNG id destination; bấm tab đi qua TabNavigator (không dùng
 * NavigationUI.setupWithNavController, vì nó không tới được destination nằm trong graph con
 * của thành viên khác: xem giải thích trong TabNavigator).
 * Các màn hình con (Tìm kiếm, Form giao dịch...) ẩn thanh tab cho rộng chỗ.
 */
public class MainActivity extends AppCompatActivity {

    /** Destination chính: hiện thanh tab. Các destination khác ẩn thanh tab. */
    private static final Set<Integer> TOP_LEVEL = new HashSet<>(Arrays.asList(
            R.id.homeFragment, R.id.transactionListFragment, R.id.statsFragment,
            R.id.budgetFragment, R.id.settingsFragment));

    private ActivityMainBinding binding;
    private NavigationBarView nav;
    private boolean rail;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        nav = binding.getRoot().findViewById(R.id.bottomNav);   // BottomNavigationView hoặc NavigationRailView
        rail = getResources().getBoolean(R.bool.nav_rail);
        applyWindowInsets();

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.navHost);
        if (host == null) throw new IllegalStateException("Thiếu NavHostFragment trong activity_main.xml");
        NavController nc = host.getNavController();
        nav.setOnItemSelectedListener(item -> TabNavigator.navigate(nc, item.getItemId()));
        // Bấm lại tab đang mở (ví dụ đang ở Tìm kiếm, bấm "Tổng quan"): quay về màn chính của tab.
        nav.setOnItemReselectedListener(item -> TabNavigator.navigate(nc, item.getItemId()));
        nc.addOnDestinationChangedListener((controller, destination, args) -> onDestination(destination));
        com.example.btlandroi.ui.common.Onboarding.showIfFirstRun(this);
    }

    private void onDestination(NavDestination d) {
        // Tô sáng tab chứa màn hiện tại (màn con như Tìm kiếm giữ nguyên tab đang sáng).
        for (NavDestination x = d; x != null; x = x.getParent()) {
            MenuItem item = nav.getMenu().findItem(x.getId());
            if (item != null) {
                if (!item.isChecked()) item.setChecked(true);
                break;
            }
        }
        boolean show = TOP_LEVEL.contains(d.getId());
        if ((nav.getVisibility() == View.VISIBLE) != show) {
            nav.setVisibility(show ? View.VISIBLE : View.GONE);
            ViewCompat.requestApplyInsets(binding.getRoot());   // tính lại lề dưới
        }
    }

    /**
     * Từ Android 15 app luôn vẽ tràn viền: chừa lề trên cho thanh trạng thái, lề dưới cho
     * thanh điều hướng/bàn phím khi thanh tab bị ẩn (khi hiện, BottomNavigationView tự chừa).
     */
    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean tabsVisible = nav.getVisibility() == View.VISIBLE;
            int bottom = (tabsVisible && !rail) ? 0 : Math.max(bars.bottom, ime.bottom);
            v.setPadding(bars.left, bars.top, bars.right, bottom);
            return insets;
        });
    }
}
