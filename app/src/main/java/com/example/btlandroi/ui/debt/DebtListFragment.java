package com.example.btlandroi.ui.debt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Debt;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.DebtWithPaid;
import com.example.btlandroi.data.repository.DebtRepository;
import com.example.btlandroi.databinding.DialogDebtEditBinding;
import com.example.btlandroi.databinding.DialogDebtPaymentBinding;
import com.example.btlandroi.databinding.FragmentSimpleListBinding;
import com.example.btlandroi.notification.NotificationHelper;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * Sổ vay nợ (v4): ai nợ ai, còn bao nhiêu, hạn trả. Khoản còn nợ lên đầu, quá hạn tô đỏ.
 * Chạm một khoản để ghi trả, sửa hoặc xóa; nút + để thêm.
 */
public class DebtListFragment extends Fragment {

    private static final int COLOR_LEND = 0xFF00897B;
    private static final int COLOR_BORROW = 0xFF8E24AA;
    private static final int COLOR_DONE = 0xFF9E9E9E;
    private static final String TAG_DUE = "debt_due_picker";

    private FragmentSimpleListBinding binding;
    private DebtRepository repo;
    private List<DebtWithPaid> current = new ArrayList<>();
    private List<Wallet> wallets = new ArrayList<>();

    private final androidx.activity.result.ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .RequestPermission(), granted -> { });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSimpleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = new DebtRepository(requireActivity().getApplication());
        binding.toolbar.setTitle(R.string.debt_title);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.tvEmpty.setText(R.string.debt_empty);
        binding.fabAdd.setContentDescription(getString(R.string.debt_add));
        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));

        repo.loadVndWallets(list -> wallets = list);

        EntityRowAdapter adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(id -> {
            for (DebtWithPaid d : current) if (d.debt.id == id) { showActions(d); return; }
        });

        repo.getAll().observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            long now = System.currentTimeMillis();
            long owedToMe = 0, iOwe = 0;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            for (DebtWithPaid d : current) {
                boolean lend = d.debt.direction == Debt.LEND;
                if (lend) owedToMe += d.remaining(); else iOwe += d.remaining();
                rows.add(new EntityRowAdapter.Row(d.debt.id, d.debt.person, subtitle(d, now),
                        d.isSettled() ? getString(R.string.debt_settled) : CurrencyFormatter.format(d.remaining()),
                        d.isSettled() ? COLOR_DONE : lend ? COLOR_LEND : COLOR_BORROW, "ic_cat_debt"));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            binding.toolbar.setSubtitle(rows.isEmpty() ? null : getString(R.string.debt_summary,
                    CurrencyFormatter.format(owedToMe), CurrencyFormatter.format(iOwe)));
        });
    }

    /** "Cho vay · hạn 20/12/2026 (quá hạn) · đã trả 200.000 / 1.000.000 ₫". */
    @NonNull
    private String subtitle(@NonNull DebtWithPaid d, long now) {
        StringBuilder b = new StringBuilder(getString(d.debt.direction == Debt.LEND
                ? R.string.debt_they_owe : R.string.debt_i_owe));
        if (d.debt.dueDate > 0) {
            b.append(" · ").append(getString(R.string.debt_due_short, dateText(d.debt.dueDate)));
            if (d.isOverdue(now)) b.append(" ").append(getString(R.string.debt_overdue));
        }
        if (d.paid > 0) {
            b.append(" · ").append(getString(R.string.debt_paid_of,
                    CurrencyFormatter.format(d.paid), CurrencyFormatter.format(d.debt.amount)));
        }
        return b.toString();
    }

    private static String dateText(long millis) {
        return PeriodUtils.formatDateTime(millis, TimeZone.getDefault()).substring(0, 10);
    }

    private void showActions(@NonNull DebtWithPaid d) {
        boolean lend = d.debt.direction == Debt.LEND;
        List<String> items = new ArrayList<>();
        if (!d.isSettled()) items.add(getString(lend ? R.string.debt_collect : R.string.debt_repay));
        items.add(getString(R.string.debt_edit_action));
        items.add(getString(R.string.common_delete));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(d.debt.person)
                .setItems(items.toArray(new String[0]), (dlg, which) -> {
                    int i = d.isSettled() ? which + 1 : which;
                    if (i == 0) showPaymentDialog(d);
                    else if (i == 1) showEditDialog(d);
                    else confirmDelete(d);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    // ------------------------------------------------------------------ Thêm / sửa

    private void showEditDialog(@Nullable DebtWithPaid editing) {
        DialogDebtEditBinding d = DialogDebtEditBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etAmount);
        long[] due = {0};
        long[] walletId = {wallets.isEmpty() ? 0 : wallets.get(0).id};
        bindWallets(d.actWallet, walletId);

        if (editing != null) {
            Debt e = editing.debt;
            d.toggleDirection.check(e.direction == Debt.LEND ? R.id.btnLend : R.id.btnBorrow);
            d.btnLend.setEnabled(false);
            d.btnBorrow.setEnabled(false);
            d.etPerson.setText(e.person);
            AmountInput.setAmount(d.etAmount, e.amount, 0);
            d.etNote.setText(e.note);
            due[0] = e.dueDate;
            // Sửa không tạo giao dịch mới.
            d.tilWallet.setVisibility(View.GONE);
            d.cbRecord.setVisibility(View.GONE);
        } else {
            d.toggleDirection.check(R.id.btnLend);
        }
        renderDue(d, due[0]);
        d.cbRecord.setOnCheckedChangeListener((b, checked) -> d.tilWallet.setEnabled(checked));
        d.btnDue.setOnClickListener(v -> pickDue(d, due));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.debt_add : R.string.debt_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Debt debt = editing != null ? editing.debt : new Debt();
            debt.direction = d.toggleDirection.getCheckedButtonId() == R.id.btnBorrow ? Debt.BORROW : Debt.LEND;
            debt.person = String.valueOf(d.etPerson.getText());
            Long amount = AmountInput.parse(d.etAmount.getText());
            if (amount != null && amount == AmountInput.INVALID) {
                d.tilAmount.setError(getString(R.string.calc_error_invalid));
                return;
            }
            debt.amount = amount == null ? 0 : amount;
            debt.dueDate = due[0];
            String note = String.valueOf(d.etNote.getText()).trim();
            debt.note = note.isEmpty() ? null : note;
            d.tilPerson.setError(null);
            d.tilAmount.setError(null);
            java.util.function.IntConsumer done = err -> {
                if (err == 0) {
                    dialog.dismiss();
                    toast(R.string.debt_saved);
                    if (debt.dueDate > 0 && NotificationHelper.needsPermissionRequest(requireContext())) {
                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                    }
                } else if (err == R.string.debt_error_person) {
                    d.tilPerson.setError(getString(err));
                } else if (err == R.string.debt_error_amount) {
                    d.tilAmount.setError(getString(err));
                } else {
                    toast(err);
                }
            };
            if (editing != null) repo.update(debt, done);
            else repo.create(debt, d.cbRecord.isChecked() ? walletId[0] : 0, done);
        }));
        dialog.show();
    }

    private void renderDue(@NonNull DialogDebtEditBinding d, long due) {
        d.btnDue.setText(due > 0 ? getString(R.string.debt_due_full, dateText(due)) : getString(R.string.debt_no_due));
    }

    private void pickDue(@NonNull DialogDebtEditBinding d, long[] due) {
        if (getChildFragmentManager().findFragmentByTag(TAG_DUE) != null) return;
        TimeZone tz = TimeZone.getDefault();
        long base = due[0] > 0 ? due[0] : System.currentTimeMillis() + 7L * 24 * 3600 * 1000;
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.debt_pick_due)
                .setSelection(PeriodUtils.localDateToUtc(base, tz))
                .setNegativeButtonText(R.string.debt_clear_due)
                .build();
        picker.addOnPositiveButtonClickListener(utc -> {
            if (utc == null) return;
            // Hạn = 9 giờ sáng ngày đã chọn (giờ nhắc).
            java.util.Calendar c = java.util.Calendar.getInstance(tz);
            c.setTimeInMillis(PeriodUtils.utcDateToLocal(utc, tz));
            c.set(java.util.Calendar.HOUR_OF_DAY, 9);
            due[0] = c.getTimeInMillis();
            renderDue(d, due[0]);
        });
        picker.addOnNegativeButtonClickListener(v -> {
            due[0] = 0;
            renderDue(d, 0);
        });
        picker.show(getChildFragmentManager(), TAG_DUE);
    }

    private void bindWallets(@NonNull android.widget.AutoCompleteTextView view, long[] walletId) {
        List<String> names = new ArrayList<>();
        for (Wallet w : wallets) names.add(w.name);
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        if (!wallets.isEmpty()) view.setText(wallets.get(0).name, false);
        view.setOnItemClickListener((p, v, pos, id) -> walletId[0] = wallets.get(pos).id);
    }

    // ------------------------------------------------------------------ Trả nợ

    private void showPaymentDialog(@NonNull DebtWithPaid debt) {
        DialogDebtPaymentBinding d = DialogDebtPaymentBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etAmount);
        AmountInput.setAmount(d.etAmount, debt.remaining(), 0);
        d.tilAmount.setHelperText(getString(R.string.debt_remaining, CurrencyFormatter.format(debt.remaining())));
        long[] walletId = {wallets.isEmpty() ? 0 : wallets.get(0).id};
        bindWallets(d.actWallet, walletId);
        boolean lend = debt.debt.direction == Debt.LEND;
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(lend ? R.string.debt_collect_from : R.string.debt_repay_to, debt.debt.person))
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Long amount = AmountInput.parse(d.etAmount.getText());
            if (amount != null && amount == AmountInput.INVALID) {
                d.tilAmount.setError(getString(R.string.calc_error_invalid));
                return;
            }
            repo.recordPayment(debt.debt.id, amount == null ? 0 : amount, walletId[0], err -> {
                if (err == 0) {
                    dialog.dismiss();
                    toast(lend ? R.string.debt_collected : R.string.debt_repaid);
                } else if (err == R.string.debt_error_wallet) {
                    d.tilWallet.setError(getString(err));
                } else {
                    d.tilAmount.setError(getString(err));
                }
            });
        }));
        dialog.show();
    }

    private void confirmDelete(@NonNull DebtWithPaid d) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(d.debt.person)
                .setMessage(R.string.debt_delete_message)
                .setPositiveButton(R.string.common_delete, (dlg, w) -> repo.delete(d.debt, () -> toast(R.string.debt_deleted)))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void toast(@StringRes int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
