package com.example.btlandroi.data.model;

import androidx.annotation.Nullable;
import androidx.room.Embedded;

import com.example.btlandroi.data.entity.Recurring;

/** Quy tắc định kỳ kèm tên danh mục/ví để hiển thị. */
public class RecurringDetail {

    @Embedded
    public Recurring recurring;

    public String categoryName;
    @Nullable
    public String categoryIcon;
    public int categoryColor;
    public String walletName;
}
