package com.example.btlandroi.ui.wallet;

import static org.junit.Assert.assertEquals;

import com.example.btlandroi.R;

import org.junit.Test;

/** Kiểm thử luật chuyển tiền (T2.9). */
public class TransferRulesTest {

    @Test
    public void valid_transfer() {
        assertEquals(0, TransferRules.validate(1, 2, 500L, 1000));
    }

    @Test
    public void amount_equalToBalance_isAllowed() {
        assertEquals(0, TransferRules.validate(1, 2, 1000L, 1000));
    }

    @Test
    public void amount_overBalance_rejected() {
        assertEquals(R.string.transfer_error_insufficient, TransferRules.validate(1, 2, 1001L, 1000));
    }

    @Test
    public void sameWallet_rejected() {
        assertEquals(R.string.transfer_error_same, TransferRules.validate(3, 3, 10L, 1000));
    }

    @Test
    public void missingWallets_rejected() {
        assertEquals(R.string.transfer_error_pick_from, TransferRules.validate(0, 2, 10L, 0));
        assertEquals(R.string.transfer_error_pick_to, TransferRules.validate(1, 0, 10L, 1000));
    }

    @Test
    public void zeroOrMissingAmount_rejected() {
        assertEquals(R.string.transfer_error_amount, TransferRules.validate(1, 2, 0L, 1000));
        assertEquals(R.string.transfer_error_amount, TransferRules.validate(1, 2, null, 1000));
        assertEquals(R.string.transfer_error_amount, TransferRules.validate(1, 2, -5L, 1000));
    }
}
