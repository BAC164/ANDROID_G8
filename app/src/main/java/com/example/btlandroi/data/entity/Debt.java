package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Một khoản vay hoặc cho vay (v4). Số đã trả KHÔNG lưu ở đây: tính động từ các giao dịch có
 * debtId = id (DebtDao), nên xóa một giao dịch trả nợ thì số còn nợ tự đúng lại.
 */
@Entity(tableName = "debts")
public class Debt {

    /** Mình cho người khác vay: họ nợ mình. Giao dịch gốc là CHI, trả lại là THU. */
    public static final int LEND = 0;
    /** Mình đi vay: mình nợ họ. Giao dịch gốc là THU, trả lại là CHI. */
    public static final int BORROW = 1;

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String person = "";

    /** LEND hoặc BORROW. */
    public int direction;

    /** Số tiền gốc, đơn vị đồng. */
    public long amount;

    /** Hạn trả (epoch ms); 0 = không có hạn. */
    public long dueDate;

    @Nullable
    public String note;

    public long createdAt;
}
