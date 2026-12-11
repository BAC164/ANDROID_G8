package com.example.btlandroi.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Ngân sách chi của một danh mục trong một tháng. Chủ sở hữu file: TV1 (logic ngân sách: TV4).
 *
 * Mỗi (danh mục, tháng, năm) chỉ có tối đa một ngân sách: ràng buộc unique bên dưới.
 */
@Entity(tableName = "budgets",
        foreignKeys = @ForeignKey(entity = Category.class, parentColumns = "id",
                childColumns = "categoryId", onDelete = ForeignKey.RESTRICT),
        indices = {@Index(value = {"categoryId", "month", "year"}, unique = true)})
public class Budget {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long categoryId;

    /** Hạn mức, đơn vị đồng. */
    public long amountLimit;

    /** 1 – 12. */
    public int month;

    public int year;

    /** Cộng phần còn dư của ngân sách tháng trước (cùng danh mục) vào hạn mức tháng này. (v4) */
    @ColumnInfo(defaultValue = "0")
    public boolean rollover;
}
