package com.example.btlandroi.ui.common;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Bộ icon danh mục: khóa lưu trong Category.iconName, hiển thị bằng emoji (không cần file ảnh).
 * Thiếu khóa hoặc khóa lạ thì rơi về chữ cái đầu của tên.
 */
public final class CategoryIcons {

    public static final String DEFAULT_KEY = "ic_cat_other";

    /** Cặp {khóa, biểu tượng}, theo thứ tự hiện trong bộ chọn. */
    public static final String[][] ALL = {
            {"ic_cat_food", "🍜"}, {"ic_cat_transport", "🚌"}, {"ic_cat_education", "📚"},
            {"ic_cat_entertainment", "🎮"}, {"ic_cat_shopping", "🛍"}, {"ic_cat_bill", "🧾"},
            {"ic_cat_health", "💊"}, {"ic_cat_salary", "💰"}, {"ic_cat_bonus", "🎁"},
            {"ic_cat_home", "🏠"}, {"ic_cat_phone", "📱"}, {"ic_cat_gift", "🎀"},
            {"ic_cat_travel", "✈"}, {"ic_cat_pet", "🐾"}, {"ic_cat_sport", "⚽"},
            {"ic_cat_coffee", "☕"}, {"ic_cat_transfer", "🔁"}, {"ic_cat_debt", "🤝"}, {"ic_cat_other", "📌"},
    };

    /** Icon ví theo loại (Constants.WALLET_*), dùng khóa riêng để hiển thị qua {@link #glyph}. */
    public static final String[][] WALLET = {
            {"wallet_0", "💵"}, {"wallet_1", "🏦"}, {"wallet_2", "📱"}, {"goal", "🎯"},
    };

    public static String walletKey(int type) { return "wallet_" + type; }

    private CategoryIcons() { }

    /** Biểu tượng cho khóa, hoặc null nếu không có. */
    @Nullable
    public static String emojiFor(@Nullable String key) {
        if (key == null) return null;
        for (String[] p : ALL) if (p[0].equals(key)) return p[1];
        for (String[] p : WALLET) if (p[0].equals(key)) return p[1];
        return null;
    }

    /** Nội dung vòng tròn icon: emoji nếu có, không thì chữ cái đầu của tên. */
    @NonNull
    public static String glyph(@Nullable String key, @Nullable String name) {
        String e = emojiFor(key);
        if (e != null) return e;
        return name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    /** Dựng hàng chọn icon; mục đang chọn được tô nền. */
    public static void bind(@NonNull LinearLayout row, @Nullable String selected,
                            @NonNull Consumer<String> onPick) {
        Context ctx = row.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int size = (int) (48 * d);
        row.removeAllViews();
        for (String[] p : ALL) {
            TextView v = new TextView(ctx);
            v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            v.setGravity(android.view.Gravity.CENTER);
            v.setTextSize(22);
            v.setText(p[1]);
            v.setContentDescription(p[0].replace("ic_cat_", ""));
            boolean sel = p[0].equals(selected);
            if (sel) {
                android.util.TypedValue tv = new android.util.TypedValue();
                ctx.getTheme().resolveAttribute(
                        com.google.android.material.R.attr.colorSecondaryContainer, tv, true);
                v.setBackgroundColor(tv.data);
            }
            v.setOnClickListener((View x) -> {
                onPick.accept(p[0]);
                bind(row, p[0], onPick);
            });
            row.addView(v);
            if (sel) {
                // Cuộn tới icon đang chọn để người dùng thấy ngay mục hiện tại.
                final int left = row.getChildCount() == 0 ? 0 : (row.getChildCount() - 1) * size;
                row.post(() -> {
                    if (row.getParent() instanceof android.widget.HorizontalScrollView) {
                        ((android.widget.HorizontalScrollView) row.getParent())
                                .scrollTo(Math.max(0, left - size), 0);
                    }
                });
            }
        }
    }
}
