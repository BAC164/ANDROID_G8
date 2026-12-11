package com.example.btlandroi.ui.wallet;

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
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.databinding.DialogWalletEditBinding;
import com.example.btlandroi.databinding.FragmentWalletListBinding;
import com.example.btlandroi.ui.common.CategoryIcons;
import com.example.btlandroi.ui.common.ColorPalette;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CurrencyFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn Ví (T2.8). Chủ sở hữu: TV2.
 * Mỗi dòng hiện số dư hiện tại (tính động), đầu trang là tổng tài sản. Ví còn giao dịch hoặc là
 * ví cuối cùng thì không xóa được.
 */
public class WalletListFragment extends Fragment {

    private FragmentWalletListBinding binding;
    private WalletViewModel vm;
    private EntityRowAdapter adapter;
    private List<WalletWithBalance> current = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWalletListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(WalletViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());

        adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(id -> {
            for (WalletWithBalance w : current) if (w.wallet.id == id) { showEditDialog(w.wallet); return; }
        });

        vm.wallets.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            for (WalletWithBalance w : current) {
                String sub = getString(typeLabel(w.wallet.type));
                if (!com.example.btlandroi.util.Currencies.isVnd(w.wallet.currency)) {
                    sub += " · " + w.wallet.currency + " · " + getString(R.string.wallet_rate_short,
                            com.example.btlandroi.util.Currencies.formatRate(w.wallet.rateToVnd), w.wallet.currency);
                }
                rows.add(new EntityRowAdapter.Row(w.wallet.id, w.wallet.name,
                        sub, CurrencyFormatter.format(w.balance, w.wallet.currency),
                        w.wallet.colorCode, CategoryIcons.walletKey(w.wallet.type)));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
        vm.total.observe(getViewLifecycleOwner(),
                t -> binding.tvTotal.setText(CurrencyFormatter.format(t == null ? 0 : t)));

        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));
    }

    @StringRes
    private static int typeLabel(int type) {
        switch (type) {
            case Constants.WALLET_BANK: return R.string.wallet_type_bank;
            case Constants.WALLET_EWALLET: return R.string.wallet_type_ewallet;
            default: return R.string.wallet_type_cash;
        }
    }

    private void toast(@StringRes int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    private void showEditDialog(@Nullable Wallet editing) {
        DialogWalletEditBinding d = DialogWalletEditBinding.inflate(getLayoutInflater());
        int[] type = {editing != null ? editing.type : Constants.WALLET_CASH};
        int[] color = {editing != null ? editing.colorCode : ColorPalette.COLORS[9]};

        int[] typeIds = {Constants.WALLET_CASH, Constants.WALLET_BANK, Constants.WALLET_EWALLET};
        String[] typeNames = new String[typeIds.length];
        for (int i = 0; i < typeIds.length; i++) typeNames[i] = getString(typeLabel(typeIds[i]));
        d.actType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, typeNames));
        d.actType.setText(typeNames[type[0]], false);
        d.actType.setOnItemClickListener((p, v, pos, id) -> type[0] = typeIds[pos]);

        // --- Loại tiền (v4): đổi loại tiền thì đổi số chữ số lẻ, ký hiệu, hiện ô tỷ giá
        String[] currency = {editing != null && editing.currency != null ? editing.currency
                : com.example.btlandroi.util.Currencies.VND};
        AmountInput.Watcher balanceWatcher = AmountInput.attach(d.etBalance);
        String[] codes = com.example.btlandroi.util.Currencies.CODES;
        d.actCurrency.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, codes));
        d.actCurrency.setText(currency[0], false);
        Runnable applyCurrency = () -> {
            String c = currency[0];
            boolean vnd = com.example.btlandroi.util.Currencies.isVnd(c);
            balanceWatcher.setDecimals(com.example.btlandroi.util.Currencies.decimals(c));
            d.tilBalance.setSuffixText(com.example.btlandroi.util.Currencies.symbol(c));
            d.tilRate.setVisibility(vnd ? View.GONE : View.VISIBLE);
            d.tilRate.setPrefixText("1 " + c + " =");
        };
        d.actCurrency.setOnItemClickListener((p, v, pos, id) -> {
            if (codes[pos].equals(currency[0])) return;
            currency[0] = codes[pos];
            d.etBalance.setText("");
            d.etRate.setText(com.example.btlandroi.util.Currencies.formatRate(
                    com.example.btlandroi.util.Currencies.defaultRate(codes[pos])));
            d.tilRate.setError(null);
            applyCurrency.run();
        });
        applyCurrency.run();
        if (editing != null) {
            d.etName.setText(editing.name);
            AmountInput.setAmount(d.etBalance, editing.initialBalance, editing.decimals);
            d.etRate.setText(com.example.btlandroi.util.Currencies.formatRate(editing.rateToVnd));
            // Ví đã có giao dịch thì khóa loại tiền (đổi sẽ làm sai mọi số tiền cũ).
            vm.countTransactions(editing.id, n -> {
                if (n > 0) {
                    d.tilCurrency.setEnabled(false);
                    d.tilCurrency.setHelperText(getString(R.string.wallet_currency_locked));
                }
            });
        }
        ColorPalette.bind(d.colorRow, color[0], c -> color[0] = c);

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.wallet_add : R.string.wallet_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null);
        if (editing != null) b.setNeutralButton(R.string.common_delete, null);
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(x -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Wallet w = new Wallet();
                if (editing != null) w.id = editing.id;
                w.name = NameRules.clean(d.etName.getText());
                w.type = type[0];
                int dec = com.example.btlandroi.util.Currencies.decimals(currency[0]);
                Long bal = AmountInput.parse(d.etBalance.getText(), dec);
                if (bal != null && bal == AmountInput.INVALID) {
                    d.tilBalance.setError(getString(R.string.calc_error_invalid));
                    return;
                }
                w.initialBalance = bal == null ? 0 : bal;
                w.colorCode = color[0];
                w.currency = currency[0];
                w.decimals = dec;
                if (!com.example.btlandroi.util.Currencies.isVnd(currency[0])) {
                    w.rateToVnd = com.example.btlandroi.util.Currencies.parseRate(d.etRate.getText());
                    if (w.rateToVnd <= 0) {
                        d.tilRate.setError(getString(R.string.wallet_error_rate));
                        return;
                    }
                }
                d.tilRate.setError(null);
                vm.save(w, err -> {
                    if (err == 0) {
                        dialog.dismiss();
                        toast(R.string.wallet_saved);
                    } else if (err == R.string.wallet_error_negative) {
                        d.tilBalance.setError(getString(err));
                    } else if (err == R.string.wallet_error_rate) {
                        d.tilRate.setError(getString(err));
                    } else if (err == R.string.wallet_error_currency_locked) {
                        d.tilCurrency.setError(getString(err));
                    } else {
                        d.tilName.setError(getString(err));
                    }
                });
            });
            if (editing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    dialog.dismiss();
                    confirmDelete(editing);
                });
            }
        });
        dialog.show();
    }

    private void confirmDelete(@NonNull Wallet w) {
        List<WalletWithBalance> others = new ArrayList<>();
        // Chỉ chuyển giao dịch sang ví CÙNG loại tiền.
        for (WalletWithBalance x : current) {
            if (x.wallet.id != w.id && com.example.btlandroi.util.Currencies.same(x.wallet.currency, w.currency)) others.add(x);
        }
        vm.countTransactions(w.id, n -> {
            if (binding == null) return;
            // Ví còn giao dịch: cho chọn ví nhận lại các giao dịch rồi mới xóa (tổng tài sản không đổi).
            if (n > 0 && !others.isEmpty()) {
                String[] names = new String[others.size()];
                for (int i = 0; i < names.length; i++) names[i] = others.get(i).wallet.name;
                int[] picked = {0};
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.wallet_delete_title, w.name))
                        .setMessage(getString(R.string.wallet_delete_move_message, n))
                        .setSingleChoiceItems(names, 0, (dlg, which) -> picked[0] = which)
                        .setPositiveButton(R.string.category_delete_move_confirm, (dlg, which) ->
                                vm.delete(w, others.get(picked[0]).wallet.id,
                                        err -> toast(err == 0 ? R.string.wallet_deleted : err)))
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
                return;
            }
            showPlainDelete(w);
        });
    }

    private void showPlainDelete(@NonNull Wallet w) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.wallet_delete_title, w.name))
                .setMessage(R.string.wallet_delete_message)
                .setPositiveButton(R.string.common_delete, (dlg, which) ->
                        vm.delete(w, err -> toast(err == 0 ? R.string.wallet_deleted : err)))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
