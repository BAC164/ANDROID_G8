package com.example.btlandroi.ui.budget;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.model.BudgetWithSpent;
import com.example.btlandroi.databinding.DialogBudgetEditBinding;
import com.example.btlandroi.databinding.FragmentBudgetBinding;
import com.example.btlandroi.notification.NotificationHelper;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.CurrencyFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn Ngân sách (T4.6). Chủ sở hữu: TV4.
 * Chọn tháng, danh sách ngân sách có thanh tiến độ (xanh/cam/đỏ), thêm/sửa/xóa bằng hộp thoại.
 * Mỗi danh mục chỉ có một ngân sách trong một tháng: tạo trùng sẽ báo lỗi.
 */
public class BudgetFragment extends Fragment {

    private FragmentBudgetBinding binding;
    private BudgetViewModel vm;
    private BudgetAdapter adapter;
    private List<BudgetWithSpent> current = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();

    /** Cảnh báo ngân sách cần quyền thông báo (Android 13+); bị từ chối thì app vẫn chạy bình thường. */
    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBudgetBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(BudgetViewModel.class);
        adapter = new BudgetAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnClickListener(this::showEditDialog);

        binding.btnPrev.setOnClickListener(v -> vm.shiftMonth(-1));
        binding.btnNext.setOnClickListener(v -> vm.shiftMonth(1));
        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));

        vm.getMonth().observe(getViewLifecycleOwner(), m -> {
            binding.tvMonth.setText(getString(R.string.budget_month_label, m.month, m.year));
            com.example.btlandroi.util.PeriodUtils.Range r = vm.range();
            long now = System.currentTimeMillis();
            adapter.setForecastRange(r.contains(now) ? r : null);
        });

        // --- Ngân sách tổng (v4)
        vm.monthBudget.observe(getViewLifecycleOwner(), mb -> renderTotal());
        vm.monthSpent.observe(getViewLifecycleOwner(), s -> renderTotal());
        binding.cardTotal.setOnClickListener(v -> showTotalDialog());
        vm.categories.observe(getViewLifecycleOwner(),
                list -> categories = list == null ? new ArrayList<>() : list);
        vm.budgets.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            adapter.submitList(current);
            binding.tvEmpty.setVisibility(current.isEmpty() ? View.VISIBLE : View.GONE);
            long spent = 0, limit = 0;
            for (BudgetWithSpent b : current) { spent += b.spent; limit += b.budget.amountLimit; }
            binding.tvSummary.setText(current.isEmpty() ? "" : getString(R.string.budget_summary,
                    CurrencyFormatter.format(spent), CurrencyFormatter.format(limit)));
        });
    }

    /** Thẻ ngân sách tổng: đã chi / hạn mức, thanh tiến độ, dự báo và hạn mức mỗi ngày. */
    private void renderTotal() {
        if (binding == null) return;
        com.example.btlandroi.data.entity.MonthBudget mb = vm.monthBudget.getValue();
        Long s = vm.monthSpent.getValue();
        long spent = s == null ? 0 : s;
        if (mb == null) {
            binding.tvTotalPercent.setText("");
            binding.tvTotalAmounts.setText(getString(R.string.budget_total_none, CurrencyFormatter.format(spent)));
            binding.progressTotal.setVisibility(View.GONE);
            binding.tvTotalForecast.setText(R.string.budget_total_set_hint);
            binding.tvTotalForecast.setTextColor(binding.tvTotalAmounts.getCurrentTextColor());
            return;
        }
        long limit = mb.amountLimit;
        int pct = limit <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, spent * 100 / limit);
        int level = com.example.btlandroi.notification.BudgetThreshold.levelOf(spent, limit);
        int color = androidx.core.content.ContextCompat.getColor(requireContext(), BudgetAdapter.colorFor(level));
        binding.tvTotalPercent.setText(getString(R.string.budget_percent, pct));
        binding.tvTotalPercent.setTextColor(color);
        binding.tvTotalAmounts.setText(getString(R.string.budget_spent_of,
                CurrencyFormatter.format(spent), CurrencyFormatter.format(limit)));
        binding.progressTotal.setVisibility(View.VISIBLE);
        binding.progressTotal.setProgress(Math.min(100, pct));
        binding.progressTotal.setIndicatorColor(color);

        com.example.btlandroi.util.PeriodUtils.Range r = vm.range();
        long now = System.currentTimeMillis();
        StringBuilder b = new StringBuilder();
        if (r.contains(now)) {
            long daily = com.example.btlandroi.util.BudgetMath.dailyAllowance(limit, spent, now, r.to);
            int days = com.example.btlandroi.util.BudgetMath.daysLeft(now, r.to);
            b.append(spent >= limit ? getString(R.string.budget_total_over, CurrencyFormatter.format(spent - limit))
                    : getString(R.string.budget_daily_allowance, CurrencyFormatter.format(daily), days));
            long proj = com.example.btlandroi.util.BudgetMath.projected(spent, r.from, r.to, now);
            if (proj >= 0) {
                b.append('\n').append(getString(proj > limit ? R.string.budget_forecast_over_by
                        : R.string.budget_forecast_ok, CurrencyFormatter.format(proj),
                        CurrencyFormatter.format(Math.max(0, proj - limit))));
            }
        } else if (spent > limit) {
            b.append(getString(R.string.budget_total_over, CurrencyFormatter.format(spent - limit)));
        }
        binding.tvTotalForecast.setText(b);
        binding.tvTotalForecast.setTextColor(color);
    }

    private void showTotalDialog() {
        com.example.btlandroi.databinding.DialogAmountBinding d =
                com.example.btlandroi.databinding.DialogAmountBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etAmount);
        d.tilAmount.setHint(R.string.budget_limit);
        com.example.btlandroi.data.entity.MonthBudget mb = vm.monthBudget.getValue();
        if (mb != null) AmountInput.setAmount(d.etAmount, mb.amountLimit, 0);
        BudgetViewModel.Month m = vm.month();
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.budget_total_dialog, m.month, m.year))
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null);
        if (mb != null) b.setNeutralButton(R.string.common_delete, null);
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(x -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Long limit = AmountInput.parse(d.etAmount.getText());
                if (limit == null || limit <= 0) {
                    d.tilAmount.setError(getString(limit != null && limit == AmountInput.INVALID
                            ? R.string.calc_error_invalid : R.string.budget_error_amount));
                    return;
                }
                vm.saveMonthBudget(limit, () -> {
                    dialog.dismiss();
                    toast(R.string.budget_saved);
                });
            });
            if (mb != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        vm.saveMonthBudget(0, () -> {
                            dialog.dismiss();
                            toast(R.string.budget_deleted);
                        }));
            }
        });
        dialog.show();
    }

    private void toast(@StringRes int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    /** {@code editing == null}: thêm mới; ngược lại sửa hạn mức (danh mục cố định) hoặc xóa. */
    private void showEditDialog(@Nullable BudgetWithSpent editing) {
        if (editing == null && categories.isEmpty()) {
            toast(R.string.budget_no_category);
            return;
        }
        DialogBudgetEditBinding d = DialogBudgetEditBinding.inflate(getLayoutInflater());
        AmountInput.attach(d.etLimit);
        long[] categoryId = {editing != null ? editing.budget.categoryId : 0};

        if (editing != null) {
            d.actCategory.setText(editing.categoryName, false);
            d.tilCategory.setEnabled(false);
            AmountInput.setAmount(d.etLimit, editing.budget.amountLimit, 0);
            d.cbRollover.setChecked(editing.budget.rollover);
        } else {
            String[] names = new String[categories.size()];
            for (int i = 0; i < names.length; i++) names[i] = categories.get(i).name;
            d.actCategory.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
            d.actCategory.setOnItemClickListener((p, v, pos, id) -> {
                categoryId[0] = categories.get(pos).id;
                d.tilCategory.setError(null);
            });
        }

        BudgetViewModel.Month m = vm.month();
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.budget_add : R.string.budget_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null);
        if (editing != null) b.setNeutralButton(R.string.common_delete, null);
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(x -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Budget bud = new Budget();
                if (editing != null) bud.id = editing.budget.id;
                bud.categoryId = categoryId[0];
                Long limit = AmountInput.parse(d.etLimit.getText());
                bud.amountLimit = limit == null ? 0 : limit;
                bud.month = editing != null ? editing.budget.month : m.month;
                bud.year = editing != null ? editing.budget.year : m.year;
                bud.rollover = d.cbRollover.isChecked();
                d.tilCategory.setError(null);
                d.tilLimit.setError(null);
                vm.save(bud, err -> {
                    if (err == 0) {
                        dialog.dismiss();
                        toast(R.string.budget_saved);
                        if (NotificationHelper.needsPermissionRequest(requireContext())) {
                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                        }
                    } else if (err == R.string.budget_error_amount) {
                        d.tilLimit.setError(getString(err));
                    } else {
                        d.tilCategory.setError(getString(err));
                    }
                });
            });
            if (editing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    dialog.dismiss();
                    vm.delete(editing.budget, () -> toast(R.string.budget_deleted));
                });
            }
        });
        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
