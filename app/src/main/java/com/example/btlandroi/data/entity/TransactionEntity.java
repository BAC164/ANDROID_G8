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
        indices = {@Index("categoryId"), @Index("walletId"), @Index("date"), @Index("debtId")})
public class TransactionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    /**
     * Số tiền theo loại tiền của ví, đơn vị nhỏ nhất (đồng với VND, cent với USD), luôn > 0;
     * chiều thu/chi do trường type quyết định.
     */
    public long amount;

    /**
     * Số tiền quy ra VND theo tỷ giá LÚC GIAO DỊCH (v4). Mọi phép cộng dồn (thống kê, ngân sách,
     * tổng tài sản, báo cáo) dùng cột này. Ví VND: bằng amount. Để 0 khi ghi thì
     * TransactionDao.insert/update tự tính theo tỷ giá hiện tại của ví.
     */
    @ColumnInfo(defaultValue = "0")
    public long amountVnd;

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

    /** Thẻ, dạng chuẩn "#du-lich #da-lat" (xem Tags.normalize); null = không có thẻ. (v4) */
    @Nullable
    public String tags;

    /** Khoản vay/cho vay mà giao dịch này thuộc về (0 = không). Số đã trả tính động từ cột này. (v4) */
    @ColumnInfo(defaultValue = "0")
    public long debtId;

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
        amountVnd = o.amountVnd;
        tags = o.tags;
        debtId = o.debtId;
    }
}
