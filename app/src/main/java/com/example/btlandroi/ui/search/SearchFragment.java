package com.example.btlandroi.ui.search;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.example.btlandroi.R;
import com.example.btlandroi.databinding.FragmentSearchBinding;
import com.example.btlandroi.ui.transaction.TransactionAdapter;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CsvExporter;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;

import java.util.TimeZone;

/**
 * Màn Tìm kiếm và lọc (T3.8) + nút Xuất CSV (T3.9). Chủ sở hữu: TV3.
 *
 * Mỗi bộ lọc đang bật hiện thành một chip có nút ✕ để gỡ riêng từng điều kiện.
 * Xuất CSV xuất đúng những gì đang lọc; không lọc gì thì xuất toàn bộ giao dịch.
 */
public class SearchFragment extends Fragment {

    private FragmentSearchBinding binding;
    private SearchViewModel vm;

    /**
     * Storage Access Framework: người dùng tự chọn nơi lưu, app không cần quyền
     * WRITE_EXTERNAL_STORAGE (vốn bị hạn chế từ Android 10). Phải đăng ký trước onStart.
     */
    private final ActivityResultLauncher<String> createCsv =
            registerForActivityResult(new ActivityResultContracts.CreateDocument(CsvExporter.MIME_TYPE),
                    uri -> { if (uri != null) vm.exportCsv(uri); });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(SearchViewModel.class);
        vm.initFromArgs(getArguments());

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        // --- Ô tìm kiếm
        String kw = vm.currentFilter().keyword;
        if (kw != null) binding.searchView.setQuery(kw, false);
        binding.searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String query) {
                vm.setKeywordNow(query);
                binding.searchView.clearFocus();
                return true;
            }
            @Override public boolean onQueryTextChange(String newText) {
                vm.setKeywordDebounced(newText);
                return true;
            }
        });

        // --- Bộ lọc
        binding.btnFilter.setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag(FilterBottomSheet.TAG) == null) {
                new FilterBottomSheet().show(getChildFragmentManager(), FilterBottomSheet.TAG);
            }
        });
        vm.getFilter().observe(getViewLifecycleOwner(), this::renderChips);

        // --- Kết quả (adapter của TV1)
        TransactionAdapter adapter = new TransactionAdapter();
        binding.recyclerResults.setAdapter(adapter);
        vm.results.observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            int n = list == null ? 0 : list.size();
            binding.tvCount.setText(getString(R.string.stats_search_count, n));
            binding.tvEmpty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
            binding.recyclerResults.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
        });

        // --- Xuất CSV
        binding.btnExport.setOnClickListener(v ->
                createCsv.launch(CsvExporter.suggestedFileName(System.currentTimeMillis(), TimeZone.getDefault())));
        vm.isExporting().observe(getViewLifecycleOwner(), busy -> {
            binding.progressExport.setVisibility(Boolean.TRUE.equals(busy) ? View.VISIBLE : View.GONE);
            binding.btnExport.setEnabled(!Boolean.TRUE.equals(busy));
        });
        vm.getExportResult().observe(getViewLifecycleOwner(), r -> {
            if (r == null) return;
            vm.consumeExportResult();
            if (!r.success) {
                Snackbar.make(binding.getRoot(), R.string.stats_export_failed, Snackbar.LENGTH_LONG).show();
                return;
            }
            Snackbar.make(binding.getRoot(), getString(R.string.stats_export_done, r.rowCount), Snackbar.LENGTH_LONG)
                    .setAction(R.string.stats_share, a -> share(r.uri))
                    .show();
        });
    }

    /** Chia sẻ file vừa xuất qua Intent (Gmail, Zalo, Drive...). */
    private void share(@Nullable Uri uri) {
        if (uri == null) return;
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType(CsvExporter.MIME_TYPE)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, getString(R.string.stats_share)));
    }

    private void renderChips(SearchFilter f) {
        binding.chipGroupFilters.removeAllViews();
        if (f.type != null) {
            addChip(getString(f.type == Constants.TYPE_INCOME ? R.string.stats_income : R.string.stats_expense),
                    c -> c.type = null);
        }
        if (f.categoryId != null) {
            addChip(f.categoryName != null ? f.categoryName : getString(R.string.stats_filter_category),
                    c -> { c.categoryId = null; c.categoryName = null; });
        }
        if (f.walletId != null) {
            addChip(f.walletName != null ? f.walletName : getString(R.string.stats_filter_wallet),
                    c -> { c.walletId = null; c.walletName = null; });
        }
        if (f.minAmount != null || f.maxAmount != null) {
            String a = f.minAmount == null ? "0" : CurrencyFormatter.format(f.minAmount);
            String b = f.maxAmount == null ? "∞" : CurrencyFormatter.format(f.maxAmount);
            addChip(a + " – " + b, c -> { c.minAmount = null; c.maxAmount = null; });
        }
        if (f.from != null || f.to != null) {
            long from = f.from != null ? f.from : 0;
            long to = f.to != null ? f.to : System.currentTimeMillis();
            addChip(PeriodUtils.label(PeriodUtils.PeriodType.CUSTOM, new PeriodUtils.Range(from, Math.max(from, to))),
                    c -> { c.from = null; c.to = null; });
        }
        binding.chipGroupFilters.setVisibility(f.hasExtraFilters() ? View.VISIBLE : View.GONE);
        binding.filterBadge.setVisibility(f.hasExtraFilters() ? View.VISIBLE : View.GONE);
    }

    private interface FilterEdit { void apply(SearchFilter f); }

    private void addChip(String text, FilterEdit remove) {
        Chip chip = new Chip(requireContext());
        chip.setText(text);
        chip.setCloseIconVisible(true);
        chip.setOnCloseIconClickListener(v -> {
            SearchFilter f = vm.currentFilter().copy();
            remove.apply(f);
            vm.applyFilters(f);
        });
        binding.chipGroupFilters.addView(chip);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
