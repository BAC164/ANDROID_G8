package com.example.btlandroi.ui.search;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.databinding.BottomsheetFilterBinding;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * Bảng lọc nâng cao (T3.8): loại, danh mục, ví, khoảng tiền, khoảng ngày. Chủ sở hữu: TV3.
 *
 * Mở bằng getChildFragmentManager() của SearchFragment, nên requireParentFragment()
 * là SearchFragment và hai bên dùng CHUNG một SearchViewModel.
 * Chỉ ghi vào ViewModel khi bấm "Áp dụng"; bấm ra ngoài là hủy.
 */
public class FilterBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "filter_sheet";
    private static final String DATE_PICKER_TAG = "filter_date_picker";

    private BottomsheetFilterBinding binding;
    private SearchViewModel vm;
    /** Bản nháp người dùng đang sửa. */
    private SearchFilter draft;
    private final List<StatsDao.Option> categories = new ArrayList<>();
    private final List<StatsDao.Option> wallets = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomsheetFilterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireParentFragment()).get(SearchViewModel.class);
        draft = vm.currentFilter().copy();

        // --- Loại giao dịch
        if (draft.type == null) binding.chipTypeAll.setChecked(true);
        else if (draft.type == Constants.TYPE_INCOME) binding.chipTypeIncome.setChecked(true);
        else binding.chipTypeExpense.setChecked(true);

        // --- Danh mục và ví (mục đầu "Tất cả" có id = -1)
        vm.categoryOptions(null).observe(getViewLifecycleOwner(), list ->
                fillDropdown(list, categories, binding.dropdownCategory, draft.categoryId));
        vm.walletOptions().observe(getViewLifecycleOwner(), list ->
                fillDropdown(list, wallets, binding.dropdownWallet, draft.walletId));

        // --- Khoảng tiền
        if (draft.minAmount != null) binding.etMinAmount.setText(String.valueOf(draft.minAmount));
        if (draft.maxAmount != null) binding.etMaxAmount.setText(String.valueOf(draft.maxAmount));

        // --- Khoảng ngày
        renderDateRange();
        binding.btnDateRange.setOnClickListener(v -> showDatePicker());
        binding.btnClearDate.setOnClickListener(v -> { draft.from = null; draft.to = null; renderDateRange(); });

        binding.btnReset.setOnClickListener(v -> { vm.clearFilters(); dismiss(); });
        binding.btnApply.setOnClickListener(v -> apply());
    }

    private void fillDropdown(List<StatsDao.Option> src, List<StatsDao.Option> target,
                              android.widget.AutoCompleteTextView view, @Nullable Long selectedId) {
        target.clear();
        StatsDao.Option all = new StatsDao.Option();
        all.id = -1;
        all.name = getString(R.string.stats_filter_all);
        target.add(all);
        if (src != null) target.addAll(src);
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, target));
        StatsDao.Option sel = all;
        for (StatsDao.Option o : target) if (selectedId != null && o.id == selectedId) sel = o;
        view.setText(sel.name, false); // false = không lọc lại danh sách gợi ý
    }

    @Nullable
    private StatsDao.Option selected(List<StatsDao.Option> list, String text) {
        for (StatsDao.Option o : list) if (o.id != -1 && TextUtils.equals(o.name, text)) return o;
        return null;
    }

    private void renderDateRange() {
        boolean has = draft.from != null && draft.to != null;
        binding.btnDateRange.setText(has
                ? PeriodUtils.label(PeriodUtils.PeriodType.CUSTOM, new PeriodUtils.Range(draft.from, draft.to))
                : getString(R.string.stats_filter_any_date));
        binding.btnClearDate.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void showDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG) != null) return;
        TimeZone tz = TimeZone.getDefault();
        MaterialDatePicker.Builder<Pair<Long, Long>> b = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.stats_pick_range);
        if (draft.from != null && draft.to != null) {
            b.setSelection(new Pair<>(PeriodUtils.localDateToUtc(draft.from, tz),
                                      PeriodUtils.localDateToUtc(draft.to, tz)));
        }
        MaterialDatePicker<Pair<Long, Long>> picker = b.build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null || sel.first == null || sel.second == null) return;
            PeriodUtils.Range r = PeriodUtils.custom(PeriodUtils.utcDateToLocal(sel.first, tz),
                                                     PeriodUtils.utcDateToLocal(sel.second, tz), tz);
            draft.from = r.from;
            draft.to = r.to;
            renderDateRange();
        });
        picker.show(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    private void apply() {
        // Loại
        int checked = binding.chipGroupType.getCheckedChipId();
        draft.type = checked == R.id.chipTypeIncome ? Integer.valueOf(Constants.TYPE_INCOME)
                   : checked == R.id.chipTypeExpense ? Integer.valueOf(Constants.TYPE_EXPENSE) : null;

        // Danh mục, ví
        StatsDao.Option cat = selected(categories, binding.dropdownCategory.getText().toString());
        draft.categoryId = cat == null ? null : cat.id;
        draft.categoryName = cat == null ? null : cat.name;
        StatsDao.Option wal = selected(wallets, binding.dropdownWallet.getText().toString());
        draft.walletId = wal == null ? null : wal.id;
        draft.walletName = wal == null ? null : wal.name;

        // Khoảng tiền: validate trước khi áp dụng
        binding.tilMinAmount.setError(null);
        binding.tilMaxAmount.setError(null);
        try {
            draft.minAmount = parseAmount(binding.etMinAmount.getText());
        } catch (NumberFormatException e) {
            binding.tilMinAmount.setError(getString(R.string.stats_filter_amount_invalid));
            return;
        }
        try {
            draft.maxAmount = parseAmount(binding.etMaxAmount.getText());
        } catch (NumberFormatException e) {
            binding.tilMaxAmount.setError(getString(R.string.stats_filter_amount_invalid));
            return;
        }
        if (!draft.isAmountRangeValid()) {
            binding.tilMaxAmount.setError(getString(R.string.stats_filter_amount_range));
            return;
        }

        vm.applyFilters(draft);
        dismiss();
    }

    /** "1.500.000" hoặc "1500000" → 1500000; rỗng → null; quá giới hạn long hoặc sai → NumberFormatException. */
    @Nullable
    static Long parseAmount(@Nullable CharSequence s) {
        if (s == null) return null;
        String digits = s.toString().replace(".", "").replace(",", "").replace(" ", "").trim();
        if (digits.isEmpty()) return null;
        return Long.parseLong(digits);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
