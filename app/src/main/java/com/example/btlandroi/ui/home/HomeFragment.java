package com.example.btlandroi.ui.home;

import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.example.btlandroi.R;
import com.example.btlandroi.databinding.FragmentHomeBinding;
import com.example.btlandroi.ui.transaction.TransactionAdapter;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.DemoDataGenerator;

/**
 * Màn hình Tổng quan (Dashboard, T3.4). Chủ sở hữu: TV3.
 *
 * Hiển thị: tổng tài sản, tổng thu / tổng chi / chênh lệch của tháng đang xem,
 * và 10 giao dịch gần nhất trong tháng (tái sử dụng TransactionAdapter của TV1, cổng G4).
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(HomeViewModel.class);

        // --- Chọn tháng
        binding.btnPrevMonth.setOnClickListener(v -> vm.previousMonth());
        binding.btnNextMonth.setOnClickListener(v -> vm.nextMonth());
        binding.chipThisMonth.setOnClickListener(v -> vm.goToCurrentMonth());
        vm.currentMonth.observe(getViewLifecycleOwner(), range -> {
            binding.tvMonth.setText(com.example.btlandroi.util.PeriodLabels.label(
                    requireContext(), com.example.btlandroi.util.PeriodUtils.PeriodType.MONTH, range));
            binding.chipThisMonth.setVisibility(vm.isCurrentMonth() ? View.GONE : View.VISIBLE);
        });

        // --- Các con số
        vm.totalBalance.observe(getViewLifecycleOwner(), v -> showMoney(binding.tvTotalBalance, v, false));
        vm.income.observe(getViewLifecycleOwner(), v -> showMoney(binding.tvIncome, v, false));
        vm.expense.observe(getViewLifecycleOwner(), v -> showMoney(binding.tvExpense, v, false));
        vm.net.observe(getViewLifecycleOwner(), v -> showMoney(binding.tvNet, v, true));

        // --- Giao dịch gần đây (adapter của TV1)
        TransactionAdapter adapter = new TransactionAdapter();
        binding.recyclerRecent.setAdapter(adapter);
        binding.recyclerRecent.setNestedScrollingEnabled(false);
        vm.recent.observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            binding.tvRecentEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerRecent.setVisibility(empty ? View.GONE : View.VISIBLE);
        });

        // --- Thêm nhanh bằng mẫu (v4)
        vm.templates.observe(getViewLifecycleOwner(), this::renderTemplates);

        // --- Điều hướng
        binding.btnSearch.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_home_to_search));
        binding.btnSeeAll.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_home_to_search));

        // --- Chỉ bản debug: nhấn giữ tiêu đề để sinh dữ liệu demo (T3.10)
        if (isDebuggable()) {
            binding.tvTitle.setOnLongClickListener(v -> {
                confirmGenerateDemoData();
                return true;
            });
        }
    }

    private static final int MAX_QUICK = 8;

    private void renderTemplates(@androidx.annotation.Nullable java.util.List<com.example.btlandroi.data.model.TemplateDetail> list) {
        binding.chipsTemplates.removeAllViews();
        boolean empty = list == null || list.isEmpty();
        binding.scrollTemplates.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.tvQuickEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        for (int i = 0; i < Math.min(MAX_QUICK, list.size()); i++) {
            com.example.btlandroi.data.model.TemplateDetail d = list.get(i);
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(requireContext());
            String glyph = com.example.btlandroi.ui.common.CategoryIcons.glyph(d.categoryIcon, d.categoryName);
            String amount = CurrencyFormatter.format(d.template.amount, d.walletCurrency);
            chip.setText(glyph + " " + d.template.name + " · " + amount);
            chip.setContentDescription(getString(R.string.template_cd, d.template.name, amount, d.walletName));
            chip.setOnClickListener(v -> addFromTemplate(d, amount));
            chip.setOnLongClickListener(v -> {
                confirmDeleteTemplate(d);
                return true;
            });
            binding.chipsTemplates.addView(chip);
        }
    }

    private void addFromTemplate(com.example.btlandroi.data.model.TemplateDetail d, String amount) {
        vm.templateRepo().addFromTemplate(d.template, saved -> {
            if (binding == null) return;
            Snackbar.make(binding.getRoot(), getString(R.string.template_added, d.template.name, amount),
                    Snackbar.LENGTH_LONG)
                    .setAction(R.string.transaction_undo, v -> vm.templateRepo().undoAdd(saved))
                    .show();
        });
    }

    private void confirmDeleteTemplate(com.example.btlandroi.data.model.TemplateDetail d) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(d.template.name)
                .setMessage(R.string.template_delete_message)
                .setPositiveButton(R.string.common_delete, (dlg, w) ->
                        vm.templateRepo().delete(d.template, () -> {
                            if (binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.template_deleted, Snackbar.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void showMoney(TextView tv, Long value, boolean colorBySign) {
        long v = value == null ? 0 : value;
        tv.setText(CurrencyFormatter.format(v));
        if (colorBySign) {
            int color = v >= 0 ? R.color.stats_income : R.color.stats_expense;
            tv.setTextColor(ContextCompat.getColor(requireContext(), color));
        }
    }

    private boolean isDebuggable() {
        return (requireContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    private void confirmGenerateDemoData() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.stats_demo_title)
                .setMessage(R.string.stats_demo_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        DemoDataGenerator.generate(requireActivity().getApplication(),
                                DemoDataGenerator.DEFAULT_COUNT, report -> {
                                    View root = getView();
                                    if (root != null) {
                                        root.post(() -> Snackbar.make(root, report, Snackbar.LENGTH_LONG).show());
                                    }
                                }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
