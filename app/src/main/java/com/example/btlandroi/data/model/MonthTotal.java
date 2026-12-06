package com.example.btlandroi.data.model;

/**
 * Tổng thu và tổng chi của một "ô thời gian" trên biểu đồ cột.
 * Chủ sở hữu: TV3.
 *
 * Tên lớp giữ là MonthTotal theo kế hoạch, nhưng trường {@link #period} có thể là
 * "yyyy-MM" (gom theo tháng) hoặc "yyyy-MM-dd" (gom theo ngày).
 */
public class MonthTotal {
    /** Khóa thời gian, ví dụ "2026-11" hoặc "2026-11-30". */
    public String period;
    public long income;
    public long expense;

    public MonthTotal() { }

    public MonthTotal(String period, long income, long expense) {
        this.period = period;
        this.income = income;
        this.expense = expense;
    }
}
