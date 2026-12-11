package com.example.btlandroi.util;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.btlandroi.R;
import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;

import java.util.TimeZone;

/**
 * Nhãn kỳ theo ngôn ngữ đang dùng: lấy mẫu từ strings.xml rồi gọi PeriodUtils.
 * Truyền Context của Activity/Fragment để nhãn đổi theo ngôn ngữ chọn trong Cài đặt.
 */
public final class PeriodLabels {

    private PeriodLabels() { }

    public static String label(@NonNull Context ctx, PeriodType type, Range r) {
        return PeriodUtils.label(type, r, TimeZone.getDefault(),
                ctx.getString(R.string.period_month_label), ctx.getString(R.string.period_year_label));
    }

    public static String shortLabel(@NonNull Context ctx, String key) {
        return PeriodUtils.shortLabel(key, ctx.getString(R.string.period_month_short));
    }
}
