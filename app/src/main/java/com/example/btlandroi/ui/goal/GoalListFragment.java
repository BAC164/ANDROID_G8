package com.example.btlandroi.ui.goal;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Goal;
import com.example.btlandroi.databinding.DialogAmountBinding;
import com.example.btlandroi.databinding.DialogGoalEditBinding;
import com.example.btlandroi.databinding.FragmentSimpleListBinding;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.CurrencyFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/** Mục tiêu tiết kiệm: tạo mục tiêu, nạp/rút tiền, theo dõi phần trăm đạt được. */
public class GoalListFragment extends Fragment {

    static final int COLOR = 0xFF26A69A;

    private FragmentSimpleListBinding binding;
    private GoalViewModel vm;
    private EntityRowAdapter adapter;
    private List<Goal> current = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSimpleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** Phần trăm đã đạt, làm tròn xuống, không vượt 100 khi hiển thị nhãn "Đã đạt". */
    static int percent(long saved, long target) {
        if (target <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE, saved * 100 / target);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(GoalViewModel.class);
        binding.toolbar.setTitle(R.string.goal_title);
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());
        binding.tvEmpty.setText(R.string.goal_empty);
        binding.fabAdd.setContentDescription(getString(R.string.goal_add));

        adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(id -> {
            for (Goal g : current) if (g.id == id) { showActions(g); return; }
        });

        vm.goals.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            for (Goal g : current) {
                int pct = percent(g.savedAmount, g.targetAmount);
                String sub = getString(R.string.goal_progress_format,
                        CurrencyFormatter.format(g.savedAmount), CurrencyFormatter.format(g.targetAmount));
                String trailing = g.savedAmount >= g.targetAmount ? getString(R.string.goal_reached) : pct + "%";
                rows.add(new EntityRowAdapter.Row(g.id, g.name, sub, trailing, COLOR, "goal"));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));
    }

    private void showActions(@NonNull Goal g) {
        String[] items = {getString(R.string.goal_deposit), getString(R.string.goal_withdraw),
                getString(R.string.goal_edit), getString(R.string.common_delete)};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(g.name)
                .setItems(items, (dlg, which) -> {
                    if (which == 0) askAmount(g, R.string.goal_deposit, 1);
                    else if (which == 1) askAmount(g, R.string.goal_withdraw, -1);
                    else if (which == 2) showEditDialog(g);
                    else vm.delete(g, () -> toast(R.string.goal_deleted));
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void askAmount(@NonNull Goal g, int titleRes, int sign) {
        DialogAmountBinding d = DialogAmountBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etAmount);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Long amount = AmountInput.parse(d.etAmount.getText());
            if (amount == null || amount <= 0) {
                d.tilAmount.setError(getString(R.string.goal_error_delta));
                return;
            }
            vm.contribute(g.id, sign * amount, err -> {
                if (err == 0) {
                    dialog.dismiss();
                    toast(R.string.goal_saved);
                } else {
                    d.tilAmount.setError(getString(err));
                }
            });
        }));
        dialog.show();
    }

    private void showEditDialog(@Nullable Goal editing) {
        DialogGoalEditBinding d = DialogGoalEditBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etTarget);
        if (editing != null) {
            d.etName.setText(editing.name);
            d.etTarget.setText(AmountInput.format(editing.targetAmount));
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.goal_add : R.string.goal_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Goal g = new Goal();
            if (editing != null) { g.id = editing.id; g.savedAmount = editing.savedAmount; }
            g.name = NameRules.clean(d.etName.getText());
            Long target = AmountInput.parse(d.etTarget.getText());
            g.targetAmount = target == null ? 0 : target;
            d.tilName.setError(null);
            d.tilTarget.setError(null);
            vm.save(g, err -> {
                if (err == 0) {
                    dialog.dismiss();
                    toast(R.string.goal_saved);
                } else if (err == R.string.goal_error_target || err == R.string.goal_error_saved) {
                    d.tilTarget.setError(getString(err));
                } else {
                    d.tilName.setError(getString(err));
                }
            });
        }));
        dialog.show();
    }

    private void toast(int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
