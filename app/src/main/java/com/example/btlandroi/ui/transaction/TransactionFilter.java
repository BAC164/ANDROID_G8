package com.example.btlandroi.ui.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.data.model.TransactionDetail;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bộ lọc danh sách giao dịch (thuần, dễ test). Bất biến.
 * Từ khóa khớp không phân biệt hoa thường và không dấu: "an uong" tìm thấy "Ăn uống".
 */
public final class TransactionFilter {

    public static final int ANY_TYPE = -1;

    public static final TransactionFilter NONE = new TransactionFilter("", ANY_TYPE, 0, 0);

    @NonNull public final String query;
    /** ANY_TYPE, Constants.TYPE_EXPENSE hoặc Constants.TYPE_INCOME. */
    public final int type;
    /** 0 = mọi danh mục. */
    public final long categoryId;
    /** 0 = mọi ví. */
    public final long walletId;

    public TransactionFilter(@Nullable String query, int type, long categoryId, long walletId) {
        this.query = query == null ? "" : query.trim();
        this.type = type;
        this.categoryId = categoryId;
        this.walletId = walletId;
    }

    public TransactionFilter withQuery(@Nullable String q) {
        return new TransactionFilter(q, type, categoryId, walletId);
    }

    public TransactionFilter withOptions(int type, long categoryId, long walletId) {
        return new TransactionFilter(query, type, categoryId, walletId);
    }

    public boolean isActive() {
        return !query.isEmpty() || type != ANY_TYPE || categoryId != 0 || walletId != 0;
    }

    /** Có đang lọc theo loại/danh mục/ví (không tính ô tìm kiếm). */
    public boolean hasOptions() { return type != ANY_TYPE || categoryId != 0 || walletId != 0; }

    public boolean matches(@NonNull TransactionDetail d) {
        if (type != ANY_TYPE && d.transaction.type != type) return false;
        if (categoryId != 0 && d.transaction.categoryId != categoryId) return false;
        if (walletId != 0 && d.transaction.walletId != walletId) return false;
        if (query.isEmpty()) return true;
        String q = fold(query);
        return fold(d.transaction.note).contains(q)
                || fold(d.categoryName).contains(q)
                || fold(d.walletName).contains(q)
                || String.valueOf(d.transaction.amount).contains(q.replace(".", ""));
    }

    @NonNull
    public List<TransactionDetail> apply(@Nullable List<TransactionDetail> list) {
        List<TransactionDetail> out = new ArrayList<>();
        if (list == null) return out;
        if (!isActive()) return list;
        for (TransactionDetail d : list) if (matches(d)) out.add(d);
        return out;
    }

    /** Chữ thường, bỏ dấu tiếng Việt (kể cả đ → d). */
    @NonNull
    static String fold(@Nullable String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").replace('đ', 'd');
    }
}
