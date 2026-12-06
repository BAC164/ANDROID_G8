package com.example.btlandroi.ui.search;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Bộ lọc tìm kiếm giao dịch. Chủ sở hữu: TV3.
 * Mọi trường null nghĩa là "không lọc theo tiêu chí này". Lớp bất biến về mặt sử dụng:
 * muốn đổi thì tạo bản sao bằng copy() rồi gán lại cho LiveData để Transformations nhận ra thay đổi.
 */
public class SearchFilter {

    // Khóa Bundle dùng khi màn Thống kê mở màn Tìm kiếm (bấm vào một lát biểu đồ tròn).
    public static final String ARG_TYPE = "arg_type";
    public static final String ARG_CATEGORY_ID = "arg_category_id";
    public static final String ARG_CATEGORY_NAME = "arg_category_name";
    public static final String ARG_FROM = "arg_from";
    public static final String ARG_TO = "arg_to";

    @Nullable public String keyword;
    @Nullable public Integer type;
    @Nullable public Long categoryId;
    @Nullable public String categoryName;   // chỉ để hiển thị chip, không dùng trong truy vấn
    @Nullable public Long walletId;
    @Nullable public String walletName;     // chỉ để hiển thị chip
    @Nullable public Long minAmount;
    @Nullable public Long maxAmount;
    @Nullable public Long from;
    @Nullable public Long to;

    public SearchFilter copy() {
        SearchFilter f = new SearchFilter();
        f.keyword = keyword; f.type = type;
        f.categoryId = categoryId; f.categoryName = categoryName;
        f.walletId = walletId; f.walletName = walletName;
        f.minAmount = minAmount; f.maxAmount = maxAmount;
        f.from = from; f.to = to;
        return f;
    }

    /** Có bộ lọc nào ngoài từ khóa đang bật không (để hiện chấm báo trên nút lọc). */
    public boolean hasExtraFilters() {
        return type != null || categoryId != null || walletId != null
                || minAmount != null || maxAmount != null || from != null || to != null;
    }

    /** Khoảng tiền hợp lệ: không âm và min ≤ max. */
    public boolean isAmountRangeValid() {
        if (minAmount != null && minAmount < 0) return false;
        if (maxAmount != null && maxAmount < 0) return false;
        return minAmount == null || maxAmount == null || minAmount <= maxAmount;
    }

    /** Từ khóa đưa vào LIKE: đã cắt khoảng trắng và escape; null nếu rỗng. */
    @Nullable
    public String likeKeyword() {
        if (keyword == null) return null;
        String k = keyword.trim();
        return k.isEmpty() ? null : escapeLike(k);
    }

    /**
     * Escape ký tự đặc biệt của LIKE (ESCAPE '\'): người dùng gõ "50%" phải tìm đúng chuỗi "50%",
     * không phải "50 rồi bất kỳ ký tự nào".
     */
    @NonNull
    public static String escapeLike(@NonNull String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static SearchFilter fromArgs(@Nullable Bundle args) {
        SearchFilter f = new SearchFilter();
        if (args == null) return f;
        if (args.containsKey(ARG_TYPE)) f.type = args.getInt(ARG_TYPE);
        if (args.containsKey(ARG_CATEGORY_ID)) f.categoryId = args.getLong(ARG_CATEGORY_ID);
        f.categoryName = args.getString(ARG_CATEGORY_NAME);
        if (args.containsKey(ARG_FROM)) f.from = args.getLong(ARG_FROM);
        if (args.containsKey(ARG_TO)) f.to = args.getLong(ARG_TO);
        return f;
    }
}
