package com.example.btlandroi.util;

import com.example.btlandroi.data.model.MonthTotal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Các phép tính thuần cho màn hình thống kê. Chủ sở hữu: TV3.
 * Không phụ thuộc Android nên kiểm thử được bằng JUnit thường (StatsMathTest).
 */
public final class StatsMath {

    private StatsMath() { }

    /**
     * Phần trăm của từng phần, đơn vị PHẦN NGHÌN (1 chữ số thập phân: 253 = 25,3%),
     * làm tròn theo phương pháp "phần dư lớn nhất" để tổng LUÔN bằng 1000 (100,0%).
     * Làm tròn từng phần riêng lẻ có thể cho tổng 99,9% hoặc 100,1%.
     *
     * @return mảng cùng độ dài; toàn 0 nếu tổng bằng 0.
     */
    public static int[] percentTenths(long[] values) {
        int n = values.length;
        int[] result = new int[n];
        long sum = 0;
        for (long v : values) sum += v;
        if (sum <= 0) return result;

        double[] remainders = new double[n];
        int allocated = 0;
        for (int i = 0; i < n; i++) {
            double exact = values[i] * 1000.0 / sum;
            result[i] = (int) Math.floor(exact);
            remainders[i] = exact - result[i];
            allocated += result[i];
        }
        // Chia phần còn thiếu cho các phần có phần dư lớn nhất (cùng phần dư thì ưu tiên phần đứng trước).
        int left = 1000 - allocated;
        boolean[] used = new boolean[n];
        while (left > 0) {
            int best = -1;
            for (int i = 0; i < n; i++) {
                if (!used[i] && (best < 0 || remainders[i] > remainders[best])) best = i;
            }
            result[best]++;
            used[best] = true;
            left--;
        }
        return result;
    }

    /** "25,3%" từ 253 phần nghìn. */
    public static String formatTenths(int tenths) {
        return (tenths / 10) + "," + (tenths % 10) + "%";
    }

    /**
     * % thay đổi so với kỳ trước, làm tròn tới số nguyên.
     * @return null nếu kỳ trước bằng 0 (không chia cho 0; giao diện hiển thị câu riêng).
     */
    public static Long percentChange(long current, long previous) {
        if (previous == 0) return null;
        return Math.round((current - previous) * 100.0 / previous);
    }

    /** Trung bình mỗi ngày, làm tròn tới đồng; 0 nếu chưa có ngày nào. */
    public static long averagePerDay(long total, int days) {
        if (days <= 0) return 0;
        return Math.round((double) total / days);
    }

    /**
     * Ghép kết quả GROUP BY (chỉ có các ô có giao dịch) vào danh sách khóa đầy đủ,
     * ô thiếu được điền 0. Nhờ vậy cột thứ i trên biểu đồ luôn ứng với khóa thứ i.
     */
    public static List<MonthTotal> fillBuckets(List<String> keys, List<MonthTotal> rows) {
        Map<String, MonthTotal> byKey = new HashMap<>();
        if (rows != null) {
            for (MonthTotal m : rows) byKey.put(m.period, m);
        }
        List<MonthTotal> out = new ArrayList<>(keys.size());
        for (String k : keys) {
            MonthTotal m = byKey.get(k);
            out.add(m != null ? m : new MonthTotal(k, 0, 0));
        }
        return out;
    }
}
