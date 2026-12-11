package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Mẫu giao dịch (v4), ví dụ "Cà phê 35k ở Ví tiền mặt": một chạm là thêm giao dịch.
 * Xóa danh mục hoặc ví thì mẫu dùng chúng cũng bị xóa (CASCADE).
 */
@Entity(tableName = "templates",
        foreignKeys = {
                @ForeignKey(entity = Category.class, parentColumns = "id",
                        childColumns = "categoryId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Wallet.class, parentColumns = "id",
                        childColumns = "walletId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("categoryId"), @Index("walletId")})
public class Template {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    /** Constants.TYPE_EXPENSE / TYPE_INCOME. */
    public int type;

    /** Theo loại tiền của ví, đơn vị nhỏ nhất. */
    public long amount;

    public long categoryId;

    public long walletId;

    @Nullable
    public String note;

    @Nullable
    public String tags;
}
