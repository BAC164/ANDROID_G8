package com.example.btlandroi.util;

/**
 * Hằng số dùng chung toàn app (hợp đồng A.1). Chủ sở hữu: TV1.
 * Không đổi giá trị các hằng số TYPE_* vì chúng được lưu thẳng vào CSDL
 * và được viết cứng trong các câu SQL (StatsDao dùng "t.type = 1" cho thu).
 */
public final class Constants {

    private Constants() { }

    // ---------------------------------------------------------------- Loại giao dịch / danh mục
    public static final int TYPE_EXPENSE = 0;
    public static final int TYPE_INCOME = 1;

    // ---------------------------------------------------------------- Loại ví
    public static final int WALLET_CASH = 0;
    public static final int WALLET_BANK = 1;
    public static final int WALLET_EWALLET = 2;

    // ---------------------------------------------------------------- Khóa arguments điều hướng
    /** id giao dịch cần sửa; không có hoặc 0 = thêm mới. */
    public static final String ARG_TRANSACTION_ID = "arg_transaction_id";

    // ---------------------------------------------------------------- CSDL
    public static final String DATABASE_NAME = "expense.db";
}
