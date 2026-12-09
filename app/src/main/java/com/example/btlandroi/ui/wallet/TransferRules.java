package com.example.btlandroi.ui.wallet;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.btlandroi.R;

/**
 * Luật chuyển tiền giữa ví (T2.9). Chủ sở hữu: TV2. Hàm thuần, có unit test.
 * Ví nguồn ≠ ví đích, số tiền > 0 và ≤ số dư ví nguồn.
 */
public final class TransferRules {

    private TransferRules() { }

    /** @return 0 nếu hợp lệ, ngược lại là id chuỗi báo lỗi. */
    @StringRes
    public static int validate(long fromId, long toId, @Nullable Long amount, long fromBalance) {
        if (fromId <= 0) return R.string.transfer_error_pick_from;
        if (toId <= 0) return R.string.transfer_error_pick_to;
        if (fromId == toId) return R.string.transfer_error_same;
        if (amount == null || amount <= 0) return R.string.transfer_error_amount;
        if (amount > fromBalance) return R.string.transfer_error_insufficient;
        return 0;
    }
}
