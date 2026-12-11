package com.example.btlandroi.data.model;

import androidx.annotation.Nullable;
import androidx.room.Embedded;

import com.example.btlandroi.data.entity.TransactionEntity;

import java.util.Objects;

/**
 * Giao dịch kèm thông tin hiển thị lấy bằng JOIN (hợp đồng A.2). Chủ sở hữu: TV1.
 * Dùng bởi: danh sách giao dịch (TV1), Dashboard và Tìm kiếm (TV3).
 *
 * Câu SQL trả về lớp này phải chọn "t.*" và đặt alias đúng tên các trường bên dưới.
 */
public class TransactionDetail {

    @Embedded
    public TransactionEntity transaction;

    public String categoryName;
    @Nullable
    public String categoryIcon;
    public int categoryColor;
    /** true: giao dịch chuyển khoản giữa ví (danh mục hệ thống), không sửa/xóa trực tiếp được. */
    public boolean categoryIsSystem;
    public String walletName;
    /** Loại tiền của ví (v4); câu SQL cũ không chọn cột này thì mặc định VND. */
    @Nullable
    public String walletCurrency;

    /** So sánh nội dung, dùng cho DiffUtil của TransactionAdapter. */
    public boolean sameContentAs(TransactionDetail o) {
        if (o == null) return false;
        TransactionEntity a = transaction, b = o.transaction;
        return a.id == b.id && a.amount == b.amount && a.type == b.type
                && a.categoryId == b.categoryId && a.walletId == b.walletId && a.date == b.date
                && Objects.equals(a.note, b.note)
                && Objects.equals(categoryName, o.categoryName)
                && Objects.equals(categoryIcon, o.categoryIcon)
                && categoryColor == o.categoryColor
                && categoryIsSystem == o.categoryIsSystem
                && Objects.equals(walletName, o.walletName)
                && a.amountVnd == b.amountVnd && Objects.equals(a.tags, b.tags)
                && Objects.equals(walletCurrency, o.walletCurrency);
    }
}
