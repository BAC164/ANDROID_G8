package com.example.btlandroi.ui.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.util.Constants;

/**
 * Dữ liệu người dùng nhập trong form giao dịch và luật kiểm tra hợp lệ (T1.9). Chủ sở hữu: TV1.
 * Thuần Java để test bằng JUnit (TransactionFormTest); không giữ tham chiếu tới View.
 */
public class TransactionForm {

    public static final int MAX_NOTE_LENGTH = 200;

    /** Lỗi của từng ô; null = ô đó hợp lệ. Giá trị là mã lỗi, Fragment đổi sang chuỗi hiển thị. */
    public enum Error { REQUIRED, NOT_POSITIVE, TOO_LARGE, TOO_LONG, INVALID }

    public static final class Result {
        @Nullable public final Error amount, category, wallet, date, note;

        Result(@Nullable Error amount, @Nullable Error category, @Nullable Error wallet,
               @Nullable Error date, @Nullable Error note) {
            this.amount = amount; this.category = category; this.wallet = wallet;
            this.date = date; this.note = note;
        }

        public boolean isValid() {
            return amount == null && category == null && wallet == null && date == null && note == null;
        }
    }

    public long id;                    // 0 = thêm mới
    /** Số chữ số thập phân của loại tiền của ví (VND = 0). */
    public int decimals;
    public int type = Constants.TYPE_EXPENSE;
    @Nullable public String amountText;
    @Nullable public Long categoryId;
    @Nullable public Long walletId;
    @Nullable public Long date;
    @Nullable public String note;
    /** Chuỗi thẻ người dùng gõ ("#du-lịch đà-lạt"); lưu ở dạng chuẩn (Tags.normalize). */
    @Nullable public String tags;
    /** Giữ liên kết vay nợ khi sửa giao dịch trả nợ (v4). */
    public long debtId;
    /** Ví ngoại tệ: tỷ giá lúc giao dịch (1 đơn vị = ? VND); 0 = dùng tỷ giá đang lưu của ví. */
    public double rateToVnd;
    /** Chế độ sửa: số tiền gốc (đơn vị nhỏ nhất) và số đã quy VND, để giao diện định dạng theo ví. */
    public long amountMinor = -1;
    public long amountVnd;

    @NonNull
    public Result validate() {
        Error amountErr = null;
        Long amount = AmountInput.parse(amountText, decimals);
        if (amount == null) amountErr = Error.REQUIRED;
        else if (amount == AmountInput.INVALID) amountErr = Error.INVALID;
        else if (amount < 0) amountErr = Error.TOO_LARGE;     // parse trả -1 khi quá 15 chữ số
        else if (amount == 0) amountErr = Error.NOT_POSITIVE;

        Error noteErr = note != null && note.trim().length() > MAX_NOTE_LENGTH ? Error.TOO_LONG : null;

        return new Result(amountErr,
                categoryId == null ? Error.REQUIRED : null,
                walletId == null ? Error.REQUIRED : null,
                date == null ? Error.REQUIRED : null,
                noteErr);
    }

    /** Tạo Entity để lưu. Chỉ gọi khi validate().isValid(). */
    @NonNull
    public TransactionEntity toEntity() {
        Long amount = AmountInput.parse(amountText, decimals);
        if (amount == null || amount <= 0 || categoryId == null || walletId == null || date == null) {
            throw new IllegalStateException("Form chưa hợp lệ");
        }
        TransactionEntity t = new TransactionEntity();
        t.id = id;
        t.type = type;
        t.amount = amount;
        t.categoryId = categoryId;
        t.walletId = walletId;
        t.date = date;
        String n = note == null ? "" : note.trim();
        t.note = n.isEmpty() ? null : n;
        t.tags = com.example.btlandroi.util.Tags.normalize(tags);
        t.debtId = debtId;
        if (rateToVnd > 0) t.amountVnd = com.example.btlandroi.util.Currencies.toVnd(amount, decimals, rateToVnd);
        return t;
    }

    /** Điền form từ giao dịch đã lưu (chế độ sửa). */
    @NonNull
    public static TransactionForm from(@NonNull TransactionEntity t) {
        TransactionForm f = new TransactionForm();
        f.id = t.id;
        f.type = t.type;
        f.amountText = AmountInput.format(t.amount);
        f.categoryId = t.categoryId;
        f.walletId = t.walletId;
        f.date = t.date;
        f.note = t.note;
        f.tags = t.tags;
        f.debtId = t.debtId;
        f.amountMinor = t.amount;
        f.amountVnd = t.amountVnd;
        return f;
    }
}
