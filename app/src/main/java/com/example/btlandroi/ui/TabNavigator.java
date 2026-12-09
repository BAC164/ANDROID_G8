package com.example.btlandroi.ui;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.NavOptions;

/**
 * Điều hướng giữa các tab khi mỗi thành viên có một nav graph con riêng. Chủ sở hữu: TV1.
 *
 * Vì sao cần: nav_main.xml chỉ {@code <include>} các graph con. NavController CHỈ tìm thấy
 * destination nằm trong graph hiện tại, graph cha, hoặc là con trực tiếp của graph gốc; nó KHÔNG
 * tìm vào graph con của thành viên khác. Vì vậy từ "Tổng quan" (nav_stats của TV3) gọi
 * navigate(R.id.budgetFragment) sẽ ném IllegalArgumentException (NavigationUI nuốt lỗi này,
 * nên trước đây bấm tab không có tác dụng gì).
 *
 * Cách làm: nếu graph chứa destination đích chưa nằm trong ngăn xếp hiện tại thì điều hướng vào
 * graph đó trước (graph con là con trực tiếp của graph gốc nên luôn tìm thấy), rồi mới tới đích.
 * Hỗ trợ cấu trúc hai tầng hiện có: graph gốc → graph con → destination.
 */
public final class TabNavigator {

    private TabNavigator() { }

    /** @return false nếu không có destination nào mang id này. */
    public static boolean navigate(@NonNull NavController nav, @IdRes int destId) {
        NavGraph root = nav.getGraph();
        NavDestination target = find(root, destId);
        if (target == null || target.getParent() == null) return false;
        NavGraph parent = target.getParent();

        // Giống NavigationUI: về màn mở đầu của app rồi mới mở tab, để nút Back luôn về "Tổng quan".
        NavOptions toTab = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(NavGraph.findStartDestination(root).getId(), false)
                .build();

        NavDestination cur = nav.getCurrentDestination();
        if (parent == root || (cur != null && inHierarchy(cur, parent.getId()))) {
            nav.navigate(destId, null, toTab);
        } else {
            nav.navigate(parent.getId(), null, toTab);   // vào graph con: tới màn đầu của graph
            if (parent.getStartDestinationId() != destId) {
                nav.navigate(destId, null, new NavOptions.Builder().setLaunchSingleTop(true).build());
            }
        }
        return true;
    }

    /** destination có thuộc graph {@code graphId} (trực tiếp hoặc gián tiếp) không. */
    public static boolean inHierarchy(@NonNull NavDestination d, @IdRes int graphId) {
        for (NavDestination x = d; x != null; x = x.getParent()) {
            if (x.getId() == graphId) return true;
        }
        return false;
    }

    /** Tìm destination theo id trong toàn bộ cây graph (kể cả graph con). */
    @Nullable
    public static NavDestination find(@NonNull NavGraph graph, @IdRes int id) {
        if (graph.getId() == id) return graph;
        for (NavDestination d : graph) {
            if (d.getId() == id) return d;
            if (d instanceof NavGraph) {
                NavDestination r = find((NavGraph) d, id);
                if (r != null) return r;
            }
        }
        return null;
    }
}
