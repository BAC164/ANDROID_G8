package com.example.btlandroi.ui.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TimeZone;

/**
 * Chia danh sách giao dịch thành các dòng hiển thị: tiêu đề ngày + giao dịch (T1.8). Chủ sở hữu: TV1.
 *
 * Lớp thuần Java (không phụ thuộc Context) nên test được bằng JUnit thường (TransactionGrouperTest).
 * Đầu vào phải ĐÃ sắp xếp theo ngày giảm dần (TransactionDao.getByRange đã làm vậy).
 * Ngày được tính theo GIỜ ĐỊA PHƯƠNG: giao dịch lúc 00:30 thuộc đúng ngày đó, không bị đẩy về hôm trước.
 *
 * Tổng theo ngày cộng MỌI giao dịch của ngày, kể cả "Chuyển khoản" giữa hai ví
 * (một lần chuyển gồm 1 chi + 1 thu cùng số tiền, nên chênh lệch thu − chi của ngày vẫn đúng).
 */
public final class TransactionGrouper {

    private TransactionGrouper() { }

    /** Một dòng của RecyclerView: hoặc tiêu đề ngày, hoặc một giao dịch. */
    public abstract static class Row {
        public static final int TYPE_HEADER = 0;
        public static final int TYPE_ITEM = 1;

        public abstract int viewType();

        /** Khóa ổn định giữa các lần cập nhật, dùng cho DiffUtil. */
        public abstract String key();
    }

    public static final class Header extends Row {
        /** 00:00 giờ địa phương của ngày. */
        public final long dayStart;
        public final long income;
        public final long expense;

        public Header(long dayStart, long income, long expense) {
            this.dayStart = dayStart;
            this.income = income;
            this.expense = expense;
        }

        @Override public int viewType() { return TYPE_HEADER; }

        @Override public String key() { return "d" + dayStart; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Header)) return false;
            Header h = (Header) o;
            return h.dayStart == dayStart && h.income == income && h.expense == expense;
        }

        @Override public int hashCode() { return Objects.hash(dayStart, income, expense); }
    }

    public static final class Item extends Row {
        @NonNull public final TransactionDetail detail;

        public Item(@NonNull TransactionDetail detail) { this.detail = detail; }

        @Override public int viewType() { return TYPE_ITEM; }

        @Override public String key() { return "t" + detail.transaction.id; }
    }

    /** Không nhóm: mỗi giao dịch một dòng (dùng cho Dashboard và Tìm kiếm của TV3). */
    @NonNull
    public static List<Row> flat(@Nullable List<TransactionDetail> list) {
        if (list == null || list.isEmpty()) return Collections.emptyList();
        List<Row> rows = new ArrayList<>(list.size());
        for (TransactionDetail d : list) rows.add(new Item(d));
        return rows;
    }

    /** Nhóm theo ngày: [Header ngày 1, Item, Item, Header ngày 2, Item...]. */
    @NonNull
    public static List<Row> byDay(@Nullable List<TransactionDetail> list, @NonNull TimeZone tz) {
        if (list == null || list.isEmpty()) return Collections.emptyList();
        List<Row> rows = new ArrayList<>(list.size() + 31);
        int i = 0;
        while (i < list.size()) {
            long day = PeriodUtils.startOfDay(list.get(i).transaction.date, tz);
            long income = 0, expense = 0;
            int j = i;
            while (j < list.size() && PeriodUtils.startOfDay(list.get(j).transaction.date, tz) == day) {
                TransactionDetail d = list.get(j);
                // Tổng ngày tính bằng VND (v4: giao dịch ở ví ngoại tệ đã quy đổi sẵn).
                long vnd = d.transaction.amountVnd > 0 ? d.transaction.amountVnd : d.transaction.amount;
                if (d.transaction.type == Constants.TYPE_INCOME) income += vnd;
                else expense += vnd;
                j++;
            }
            rows.add(new Header(day, income, expense));
            for (int k = i; k < j; k++) rows.add(new Item(list.get(k)));
            i = j;
        }
        return rows;
    }
}
