package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Danh mục thu/chi. Chủ sở hữu: TV1.
 *
 * - isSystem = true: danh mục hệ thống "Chuyển khoản" dùng cho chuyển tiền giữa ví (hợp đồng A.1).
 *   Mọi truy vấn thống kê và ngân sách phải loại các giao dịch thuộc danh mục này,
 *   form giao dịch không cho chọn, màn Danh mục không cho sửa/xóa.
 * - isDefault = true: danh mục có sẵn khi cài app (DefaultData), người dùng vẫn sửa được.
 */
@Entity(tableName = "categories", indices = {@Index("type")})
public class Category {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    /** Constants.TYPE_EXPENSE / TYPE_INCOME. */
    public int type;

    /** Tên drawable của icon, ví dụ "ic_cat_food" (TV2 cung cấp bộ icon). */
    @Nullable
    public String iconName;

    /** Màu ARGB, BẮT BUỘC có alpha (ví dụ 0xFFFF7043): biểu đồ tròn dùng trực tiếp giá trị này. */
    public int colorCode;

    public boolean isSystem;

    public boolean isDefault;
}
