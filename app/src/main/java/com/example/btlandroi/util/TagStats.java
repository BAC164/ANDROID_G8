package com.example.btlandroi.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cộng dồn thu/chi theo từng thẻ (một giao dịch có nhiều thẻ thì tính cho mọi thẻ). Thuần Java. */
public final class TagStats {

    /** Một dòng đọc từ CSDL (TransactionDao.tagRows). */
    public static class Row {
        public int type;
        public long amountVnd;
        @Nullable public String tags;

        public Row() { }

        @androidx.room.Ignore
        public Row(int type, long amountVnd, @Nullable String tags) {
            this.type = type;
            this.amountVnd = amountVnd;
            this.tags = tags;
        }
    }

    public static final class Total {
        @NonNull public final String tag;
        public int count;
        public long income;
        public long expense;

        Total(@NonNull String tag) { this.tag = tag; }
    }

    private TagStats() { }

    /** Sắp theo tổng chi giảm dần, rồi số giao dịch, rồi tên. */
    @NonNull
    public static List<Total> aggregate(@Nullable Collection<? extends Row> rows) {
        Map<String, Total> map = new LinkedHashMap<>();
        if (rows != null) {
            for (Row r : rows) {
                for (String tag : Tags.parse(r.tags)) {
                    Total t = map.get(tag);
                    if (t == null) { t = new Total(tag); map.put(tag, t); }
                    t.count++;
                    if (r.type == Constants.TYPE_INCOME) t.income += r.amountVnd;
                    else t.expense += r.amountVnd;
                }
            }
        }
        List<Total> out = new ArrayList<>(map.values());
        out.sort((a, b) -> {
            if (a.expense != b.expense) return Long.compare(b.expense, a.expense);
            if (a.count != b.count) return Integer.compare(b.count, a.count);
            return a.tag.compareTo(b.tag);
        });
        return out;
    }
}
