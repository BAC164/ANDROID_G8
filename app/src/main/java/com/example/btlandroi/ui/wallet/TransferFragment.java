package com.example.btlandroi.ui.wallet;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.model.WalletWithBalance;
import com.example.btlandroi.databinding.FragmentTransferBinding;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.CurrencyFormatter;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn chuyển tiền giữa ví (T2.9). Chủ sở hữu: TV2.
 * Kiểm tra bằng {@link TransferRules}; ghi hai giao dịch trong một transaction của Room
 * (WalletRepository.transfer).
 */
public class TransferFragment extends Fragment {

    private FragmentTransferBinding binding;
    private WalletViewModel vm;
    private List<WalletWithBalance> wallets = new ArrayList<>();
    /** Lưu theo id (không theo vị trí) để đổi danh sách ví hoặc xoay màn hình không chọn nhầm. */
    private long fromId, toId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(WalletViewModel.class);
        if (savedInstanceState != null) {
            fromId = savedInstanceState.getLong("fromId");
            toId = savedInstanceState.getLong("toId");
        }
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());
        binding.etAmount.addTextChangedListener(new AmountInput.Watcher(binding.etAmount));
        binding.etAmount.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) { binding.tilAmount.setError(null); }
        });

        vm.wallets.observe(getViewLifecycleOwner(), list -> {
            wallets = list == null ? new ArrayList<>() : list;
            bindWallets();
        });
        binding.btnTransfer.setOnClickListener(v -> submit());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("fromId", fromId);
        out.putLong("toId", toId);
    }

    private void bindWallets() {
        binding.tvNeedTwo.setVisibility(wallets.size() < 2 ? View.VISIBLE : View.GONE);
        binding.btnTransfer.setEnabled(wallets.size() >= 2);

        String[] names = new String[wallets.size()];
        for (int i = 0; i < names.length; i++) names[i] = wallets.get(i).wallet.name;
        binding.actFrom.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        binding.actTo.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        binding.actFrom.setOnItemClickListener((p, v, pos, id) -> {
            fromId = wallets.get(pos).wallet.id;
            binding.tilFrom.setError(null);
            showAvailable();
        });
        binding.actTo.setOnItemClickListener((p, v, pos, id) -> {
            toId = wallets.get(pos).wallet.id;
            binding.tilTo.setError(null);
        });

        // Giữ lựa chọn cũ nếu ví còn tồn tại.
        WalletWithBalance f = find(fromId), t = find(toId);
        if (f == null) fromId = 0;
        if (t == null) toId = 0;
        binding.actFrom.setText(f == null ? "" : f.wallet.name, false);
        binding.actTo.setText(t == null ? "" : t.wallet.name, false);
        showAvailable();
    }

    @Nullable
    private WalletWithBalance find(long id) {
        for (WalletWithBalance w : wallets) if (w.wallet.id == id) return w;
        return null;
    }

    private void showAvailable() {
        WalletWithBalance f = find(fromId);
        binding.tvAvailable.setText(f == null ? "" :
                getString(R.string.transfer_available, CurrencyFormatter.format(f.balance)));
    }

    private void submit() {
        WalletWithBalance from = find(fromId), to = find(toId);
        Long amount = AmountInput.parse(binding.etAmount.getText());
        int err = TransferRules.validate(fromId, toId, amount, from == null ? 0 : from.balance);
        binding.tilFrom.setError(null);
        binding.tilTo.setError(null);
        binding.tilAmount.setError(null);
        if (err != 0) {
            if (err == R.string.transfer_error_pick_from) binding.tilFrom.setError(getString(err));
            else if (err == R.string.transfer_error_pick_to || err == R.string.transfer_error_same)
                binding.tilTo.setError(getString(err));
            else binding.tilAmount.setError(getString(err));
            return;
        }
        binding.btnTransfer.setEnabled(false);
        String fromName = from.wallet.name, toName = to.wallet.name;
        vm.transfer(fromId, toId, amount, System.currentTimeMillis(),
                getString(R.string.transfer_note_out, toName), getString(R.string.transfer_note_in, fromName),
                result -> {
                    if (binding == null) return;
                    if (result == 0) {
                        Snackbar.make(binding.getRoot(), getString(R.string.transfer_done,
                                CurrencyFormatter.format(amount), fromName, toName), Snackbar.LENGTH_SHORT).show();
                        binding.etAmount.setText("");
                    } else {
                        binding.tilAmount.setError(getString(result));
                    }
                    binding.btnTransfer.setEnabled(true);
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
