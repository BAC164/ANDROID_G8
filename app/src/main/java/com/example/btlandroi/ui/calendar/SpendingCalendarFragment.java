package com.example.btlandroi.ui.calendar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.data.repository.BudgetRepository;
import com.example.btlandroi.databinding.FragmentSpendingCalendarBinding;
import com.example.btlandroi.ui.transaction.TransactionAdapter;
import com.example.btlandroi.ui.transaction.TransactionEditFragment;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.Calendar;
import java.util.List;

/** Lịch chi tiêu (v4): ô càng đậm là ngày chi càng nhiều; chạm một ngày để xem giao dịch. */
public class SpendingCalendarFragment extends Fragment {

    private static final String STATE_YM = "ym";

    private FragmentSpendingCalendarBinding binding;
    private StatsDao dao;
    private int year, month;
    @Nullable private LiveData<List<MonthTotal>> source;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSpendingCalendarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        dao = AppDatabase.getInstance(requireActivity().getApplication()).statsDao();
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        Calendar now = Calendar.getInstance();
        int ym = state != null ? state.getInt(STATE_YM, 0) : 0;
        year = ym > 0 ? ym / 100 : now.get(Calendar.YEAR);
        month = ym > 0 ? ym % 100 : now.get(Calendar.MONTH) + 1;
        binding.btnPrev.setOnClickListener(v -> shift(-1));
        binding.btnNext.setOnClickListener(v -> shift(1));
        binding.calendar.setOnDayClickListener(this::showDay);
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(STATE_YM, year * 100 + month);
    }

    private void shift(int delta) {
        month += delta;
        if (month < 1) { month = 12; year--; }
        if (month > 12) { month = 1; year++; }
        load();
    }

    private void load() {
        binding.tvMonth.setText(getString(R.string.period_month_label, month, year));
        binding.calendar.setMonth(year, month);
        binding.calendar.setContentDescription(getString(R.string.calendar_title) + " "
                + getString(R.string.period_month_label, month, year));
        if (source != null) source.removeObservers(getViewLifecycleOwner());
        PeriodUtils.Range r = BudgetRepository.monthRange(month, year);
        source = dao.sumByDay(r.from, r.to);
        source.observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@Nullable List<MonthTotal> rows) {
        if (binding == null) return;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, 1);
        int days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        long[] values = new long[days];
        if (rows != null) {
            for (MonthTotal m : rows) {
                // period = "yyyy-MM-dd"
                int d = Integer.parseInt(m.period.substring(8, 10));
                if (d >= 1 && d <= days) values[d - 1] = m.expense;
            }
        }
        binding.calendar.setExpenses(values);

        long total = 0, max = 0;
        int maxDay = 0, spendDays = 0;
        for (int i = 0; i < days; i++) {
            total += values[i];
            if (values[i] > 0) spendDays++;
            if (values[i] > max) { max = values[i]; maxDay = i + 1; }
        }
        if (total == 0) {
            binding.tvSummary.setText(R.string.calendar_no_expense);
            return;
        }
        binding.tvSummary.setText(getString(R.string.calendar_summary,
                CurrencyFormatter.format(total), spendDays, days - spendDays,
                maxDay, month, CurrencyFormatter.format(max),
                CurrencyFormatter.format(total / Math.max(1, spendDays))));
    }

    private void showDay(int day) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, day, 0, 0, 0);
        long from = c.getTimeInMillis();
        c.add(Calendar.DAY_OF_MONTH, 1);
        long to = c.getTimeInMillis() - 1;

        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.sheet_transaction_list, null);
        TextView title = content.findViewById(R.id.tvSheetTitle);
        TextView sub = content.findViewById(R.id.tvSheetSubtitle);
        TextView empty = content.findViewById(R.id.tvSheetEmpty);
        RecyclerView list = content.findViewById(R.id.recyclerSheet);
        title.setText(getString(R.string.calendar_day_title, day, month, year));
        empty.setText(R.string.calendar_day_empty);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        TransactionAdapter adapter = new TransactionAdapter();
        adapter.setOnItemClickListener(d -> {
            sheet.dismiss();
            TransactionEditFragment.open(NavHostFragment.findNavController(this), d.transaction.id);
        });
        list.setAdapter(adapter);
        LiveData<List<TransactionDetail>> data = dao.recentInRange(from, to, 500);
        data.observe(getViewLifecycleOwner(), items -> {
            adapter.submitList(items);
            long exp = 0, inc = 0;
            if (items != null) for (TransactionDetail d : items) {
                if (d.categoryIsSystem) continue;
                if (d.transaction.type == 0) exp += d.transaction.amountVnd; else inc += d.transaction.amountVnd;
            }
            boolean none = items == null || items.isEmpty();
            empty.setVisibility(none ? View.VISIBLE : View.GONE);
            sub.setText(getString(R.string.calendar_day_summary, CurrencyFormatter.format(exp), CurrencyFormatter.format(inc)));
        });
        sheet.setOnDismissListener(d -> {
            data.removeObservers(getViewLifecycleOwner());
            if (binding != null) binding.calendar.setSelectedDay(0);
        });
        sheet.setContentView(content);
        sheet.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        source = null;
        binding = null;
    }
}
