package com.example.btlandroi.ui.common;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;

import java.util.function.IntConsumer;

/**
 * Bảng màu chọn cho danh mục và ví (T2.6, T2.8). Chủ sở hữu: TV2.
 * Mọi màu có alpha FF (hợp đồng A.1: biểu đồ dùng trực tiếp giá trị này).
 */
public final class ColorPalette {

    public static final int[] COLORS = {
            0xFFFF7043, 0xFFEF5350, 0xFFEC407A, 0xFFAB47BC, 0xFF7E57C2, 0xFF5C6BC0,
            0xFF42A5F5, 0xFF26C6DA, 0xFF26A69A, 0xFF66BB6A, 0xFF9CCC65, 0xFFFFCA28,
            0xFFFFA726, 0xFF8D6E63, 0xFF78909C, 0xFF43A047
    };

    private ColorPalette() { }

    /** Màu mặc định cho mục mới. */
    @ColorInt
    public static int first() { return COLORS[0]; }

    /**
     * Dựng hàng ô màu tròn trong {@code row}; ô đang chọn có viền đậm.
     * Gọi {@code onPick} mỗi khi người dùng chọn màu khác.
     */
    public static void bind(@NonNull LinearLayout row, @ColorInt int selected, @NonNull IntConsumer onPick) {
        Context ctx = row.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int size = (int) (44 * d);
        int margin = (int) (4 * d);
        android.util.TypedValue tv = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnSurface, tv, true);
        int stroke = tv.data;
        row.removeAllViews();
        for (int color : COLORS) {
            View v = new View(ctx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, margin, margin, margin);
            v.setLayoutParams(lp);
            v.setBackground(swatch(color, color == selected, d, stroke));
            v.setContentDescription(String.format("#%06X", color & 0xFFFFFF));
            v.setOnClickListener(x -> {
                onPick.accept(color);
                bind(row, color, onPick);
            });
            row.addView(v);
        }
    }

    private static GradientDrawable swatch(int color, boolean selected, float density, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        if (selected) g.setStroke((int) (3 * density), strokeColor);
        return g;
    }
}
