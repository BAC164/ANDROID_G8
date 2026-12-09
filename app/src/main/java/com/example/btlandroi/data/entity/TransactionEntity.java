package com.example.btlandroi.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Một giao dịch thu hoặc chi. Chủ sở hữu: TV1.
 *
 * Đặt tên TransactionEntity (không phải Transaction) để không trùng annotation
 * androidx.room.Transaction. onDelete = RESTRICT: CSDL từ chối xóa danh mục/ví còn giao dịch
 * (ném SQLiteConstraintException), là lớp bảo vệ cuối cho quy tắc xóa ở T2.7.
 */
@Entity(tableName = "transactions",
        foreignKeys = {
                @ForeignKey(entity = Category.class, parentColumns = "id",
                        childColumns = "categoryId", onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = Wallet.class, parentColumns = "id",
                        childColumns = "walletId", onDelete = ForeignKey.RESTRICT)},
        indices = {@Index("categoryId"), @Index("walletId"), @Index("date")})
public class TransactionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    /** Đơn vị đồng, luôn > 0; chiều thu/chi do trường type quyết định. */
    public long amount;

    /** Constants.TYPE_EXPENSE / TYPE_INCOME. */
    public int type;

    public long categoryId;

    public long walletId;

    /** Epoch milliseconds. */
    public long date;

    @Nullable
    public String note;

    /**
     * Mã nhóm của cặp giao dịch chuyển khoản (bằng id của giao dịch chi). 0 = giao dịch thường.
     * Nhờ mã này xóa được cả hai nửa cùng lúc, tránh làm lệch số dư hai ví.
     */
    @ColumnInfo(defaultValue = "0")
    public long transferId;

    public TransactionEntity() { }

    /** Bản sao đầy đủ (kể cả id): dùng để hoàn tác sau khi xóa (T1.10). */
    @Ignore
    public TransactionEntity(@NonNull TransactionEntity o) {
        id = o.id;
        amount = o.amount;
        type = o.type;
        categoryId = o.categoryId;
        walletId = o.walletId;
        date = o.date;
        note = o.note;
        transferId = o.transferId;
    }
}
