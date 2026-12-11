package com.example.btlandroi.util;

import androidx.annotation.NonNull;

import java.util.Arrays;

/**
 * Chia số tiền chi mỗi ngày thành 5 mức màu cho lịch heatmap: 0 = không chi, 1..4 theo tứ phân vị
 * của các ngày CÓ chi trong tháng. Dùng tứ phân vị thay vì chia đều theo ngày chi nhiều nhất để
 * một ngày đột biến (trả tiền nhà) không làm mọi ngày khác cùng một màu nhạt.
 */
public final class HeatScale {

    public static final int LEVELS = 5;

    private HeatScale() { }

    @NonNull
    public static int[] levels(@NonNull long[] values) {
        int[] out = new int[values.length];
        long[] positive = Arrays.stream(values).filter(v -> v > 0).sorted().toArray();
        if (positive.length == 0) return out;
        long q1 = quantile(positive, 0.25), q2 = quantile(positive, 0.5), q3 = quantile(positive, 0.75);
        long max = positive[positive.length - 1];
        for (int i = 0; i < values.length; i++) {
            long v = values[i];
            if (v <= 0) out[i] = 0;
            else if (v == max) out[i] = 4;          // ngày chi nhiều nhất luôn đậm nhất
            else if (v <= q1) out[i] = 1;
            else if (v <= q2) out[i] = 2;
            else if (v <= q3) out[i] = 3;
            else out[i] = 4;
        }
        return out;
    }

    /** Phân vị theo chỉ số gần nhất trên mảng đã sắp xếp tăng dần. */
    static long quantile(@NonNull long[] sorted, double q) {
        int idx = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }
}
