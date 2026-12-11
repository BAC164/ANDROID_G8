package com.example.btlandroi.data.entity;

import androidx.room.Entity;

/**
 * Ngân sách TỔNG cho mọi khoản chi của một tháng (v4), bên cạnh ngân sách từng danh mục.
 * Khóa chính (year, month): mỗi tháng tối đa một dòng.
 */
@Entity(tableName = "month_budgets", primaryKeys = {"year", "month"})
public class MonthBudget {

    public int year;

    /** 1 – 12. */
    public int month;

    /** Hạn mức, đơn vị đồng. */
    public long amountLimit;
}
