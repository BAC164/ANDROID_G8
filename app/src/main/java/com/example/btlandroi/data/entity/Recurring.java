package com.example.btlandroi.data.entity;

import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Quy tắc giao dịch định kỳ (tiền nhà, lương...). {@code nextDue} là thời điểm lần phát sinh kế tiếp;
 * RecurringProcessor tạo giao dịch thật cho mọi lần đã đến hạn rồi đẩy nextDue lên.
 * Xóa danh mục hoặc ví thì quy tắc đi kèm bị xóa theo (CASCADE).
 */
@Entity(tableName = "recurring",
        foreignKeys = {
                @ForeignKey(entity = Category.class, parentColumns = "id",
                        childColumns = "categoryId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Wallet.class, parentColumns = "id",
                        childColumns = "walletId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("categoryId"), @Index("walletId")})
public class Recurring {

    public static final int DAILY = 0;
    public static final int WEEKLY = 1;
    public static final int MONTHLY = 2;

    @PrimaryKey(autoGenerate = true)
    public long id;

    /** Đơn vị đồng, > 0. */
    public long amount;

    /** Constants.TYPE_EXPENSE / TYPE_INCOME. */
    public int type;

    public long categoryId;

    public long walletId;

    @Nullable
    public String note;

    /** DAILY / WEEKLY / MONTHLY. */
    public int frequency;

    /** Ngày trong tháng (1–31) dùng cho MONTHLY; 31 vẫn rơi vào ngày cuối của tháng ngắn. */
    public int anchorDay;

    /** Epoch ms của lần phát sinh kế tiếp. */
    public long nextDue;

    public boolean active = true;
}
