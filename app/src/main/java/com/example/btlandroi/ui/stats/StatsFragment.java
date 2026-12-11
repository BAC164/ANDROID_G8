package com.example.btlandroi.ui.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.AxisBase;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.tabs.TabLayout;
import com.example.btlandroi.R;
import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.databinding.FragmentStatsBinding;
import com.example.btlandroi.ui.search.SearchFilter;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodLabels;
import com.example.btlandroi.util.PeriodUtils;
import com.example.btlandroi.util.StatsMath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Màn Thống kê (T3.5 – T3.7). Chủ sở hữu: TV3.
 *
 * Lưu ý về độ chính xác: MPAndroidChart chỉ nhận float (chính xác tới ~16,7 triệu).
 * Vì vậy float CHỈ dùng để VẼ; mọi con số hiển thị cho người dùng (chú giải, tổng ở giữa
 * biểu đồ tròn, chi tiết khi chạm cột) đều lấy từ giá trị long gốc.
 */
public class StatsFragment extends Fragment {

    private static final float GROUP_SPACE = 0.3f;
    private static final float BAR_SPACE = 0.05f;
    private static final float BAR_WIDTH = 0.3f;   // (0.3 + 0.05) * 2 + 0.3 = 1.0 đơn vị mỗi nhóm

    private FragmentStatsBinding binding;
    private StatsViewModel vm;
    private CategoryLegendAdapter legendAdapter;
    private List<CategoryTotal> currentPie = Collections.emptyList();
    private List<MonthTotal> currentBars = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(StatsViewModel.class);
        binding.btnCalendar.setOnClickListener(v -> androidx.navigation.Navigation.findNavController(v)
                .navigate(R.id.action_stats_to_calendar));

        // --- Bộ chọn kỳ
        binding.periodSelector.setFragmentManager(getChildFragmentManager());
        binding.periodSelector.setOnPeriodChangeListener((type, range) -> vm.setPeriod(type, range));
        vm.getPeriod().observe(getViewLifecycleOwner(),
                p -> binding.periodSelector.setState(p.type, p.range));

        // --- Tổng thu / chi của kỳ
        vm.income.observe(getViewLifecycleOwner(),
                v -> binding.tvIncome.setText(CurrencyFormatter.format(v == null ? 0 : v)));
        vm.expense.observe(getViewLifecycleOwner(),
                v -> binding.tvExpense.setText(CurrencyFormatter.format(v == null ? 0 : v)));

        // --- Biểu đồ tròn + chú giải
        setupPieChart(binding.pieChart);
        legendAdapter = new CategoryLegendAdapter(this::openTransactionsOf);
        binding.recyclerLegend.setAdapter(legendAdapter);
        binding.recyclerLegend.setNestedScrollingEnabled(false);

        binding.tabPieType.selectTab(binding.tabPieType.getTabAt(
                vm.getPieType() == Constants.TYPE_INCOME ? 1 : 0));
        binding.tabPieType.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                vm.setPieType(tab.getPosition() == 1 ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { }
        });
        vm.pieData.observe(getViewLifecycleOwner(), this::renderPie);

        // --- Biểu đồ cột
        setupBarChart(binding.barChart);
        vm.series.observe(getViewLifecycleOwner(), this::renderBars);

        // --- Nhận xét nhanh
        vm.insights.observe(getViewLifecycleOwner(), this::renderInsights);
    }

    // ================================================================== Biểu đồ tròn

    private void setupPieChart(PieChart pie) {
        pie.getDescription().setEnabled(false);
        pie.getLegend().setEnabled(false);         // dùng RecyclerView chú giải thay thế
        pie.setDrawEntryLabels(false);
        pie.setUsePercentValues(false);
        pie.setHoleRadius(58f);
        pie.setTransparentCircleRadius(62f);
        pie.setHoleColor(android.graphics.Color.TRANSPARENT);
        pie.setCenterTextColor(textColor());
        pie.setNoDataText(getString(R.string.stats_no_data));
        pie.setNoDataTextColor(textColor());
        pie.setRotationEnabled(false);
        pie.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override public void onValueSelected(Entry e, Highlight h) {
                Object idx = e.getData();
                if (idx instanceof Integer && (Integer) idx < currentPie.size()) {
                    openTransactionsOf(currentPie.get((Integer) idx));
                }
                binding.pieChart.highlightValues(null);
            }
            @Override public void onNothingSelected() { }
        });
    }

    private void renderPie(List<CategoryTotal> list) {
        currentPie = list == null ? Collections.emptyList() : list;
        legendAdapter.submit(currentPie);
        boolean empty = currentPie.isEmpty();
        binding.tvPieEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.pieChart.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            binding.pieChart.clear();
            return;
        }

        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        long sum = 0;
        for (int i = 0; i < currentPie.size(); i++) {
            CategoryTotal c = currentPie.get(i);
            entries.add(new PieEntry((float) c.total, c.name, (Object) i)); // data = chỉ số dòng
            colors.add(c.color);
            sum += c.total;
        }
        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(colors);
        set.setSliceSpace(2f);
        set.setValueTextSize(11f);
        set.setValueTextColor(android.graphics.Color.WHITE);
        set.setValueFormatter(new ValueFormatter() {
            @Override public String getPieLabel(float value, PieEntry entry) {
                int i = (Integer) entry.getData();
                int t = legendAdapter.tenthsAt(i);
                return t >= 50 ? StatsMath.formatTenths(t) : ""; // lát < 5% không ghi nhãn cho đỡ rối
            }
        });
        binding.pieChart.setData(new PieData(set));
        binding.pieChart.setCenterText(getString(R.string.stats_total) + "\n" + CurrencyFormatter.format(sum));
        binding.pieChart.animateY(500);
        binding.pieChart.invalidate();
    }

    /** Bấm lát hoặc dòng chú giải → mở Tìm kiếm đã lọc sẵn theo danh mục + kỳ + loại. */
    private void openTransactionsOf(@NonNull CategoryTotal c) {
        StatsViewModel.Period p = vm.getPeriod().getValue();
        if (p == null || getView() == null) return;
        Bundle args = new Bundle();
        args.putInt(SearchFilter.ARG_TYPE, vm.getPieType());
        args.putLong(SearchFilter.ARG_CATEGORY_ID, c.categoryId);
        args.putString(SearchFilter.ARG_CATEGORY_NAME, c.name);
        args.putLong(SearchFilter.ARG_FROM, p.range.from);
        args.putLong(SearchFilter.ARG_TO, p.range.to);
        Navigation.findNavController(getView()).navigate(R.id.action_stats_to_search, args);
    }

    // ================================================================== Biểu đồ cột

    private void setupBarChart(BarChart bar) {
        bar.getDescription().setEnabled(false);
        bar.setNoDataText(getString(R.string.stats_no_data));
        bar.setNoDataTextColor(textColor());
        bar.setPinchZoom(false);
        bar.setDoubleTapToZoomEnabled(false);
        bar.setScaleEnabled(false);
        bar.getAxisRight().setEnabled(false);

        Legend legend = bar.getLegend();
        legend.setTextColor(textColor());
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.TOP);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.RIGHT);

        XAxis x = bar.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setCenterAxisLabels(true);
        x.setTextColor(textColor());
        x.setValueFormatter(new ValueFormatter() {
            @Override public String getAxisLabel(float value, AxisBase axis) {
                int i = (int) Math.floor(value);
                if (i < 0 || i >= currentBars.size()) return "";
                return PeriodLabels.shortLabel(requireContext(), currentBars.get(i).period);
            }
        });

        bar.getAxisLeft().setAxisMinimum(0f);
        bar.getAxisLeft().setTextColor(textColor());
        bar.getAxisLeft().setValueFormatter(new ValueFormatter() {
            @Override public String getFormattedValue(float value) { return compact(value); }
        });

        bar.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override public void onValueSelected(Entry e, Highlight h) {
                Object idx = e.getData();
                if (idx instanceof Integer && (Integer) idx < currentBars.size()) {
                    MonthTotal m = currentBars.get((Integer) idx);
                    binding.tvBarDetail.setText(getString(R.string.stats_bar_detail,
                            PeriodLabels.shortLabel(requireContext(), m.period),
                            CurrencyFormatter.format(m.income), CurrencyFormatter.format(m.expense)));
                }
            }
            @Override public void onNothingSelected() { binding.tvBarDetail.setText(R.string.stats_bar_hint); }
        });
    }

    private void renderBars(StatsViewModel.Series s) {
        currentBars = s.buckets;
        binding.tvBarTitle.setText(s.byMonth ? R.string.stats_bar_title_month : R.string.stats_bar_title_day);
        binding.tvBarDetail.setText(R.string.stats_bar_hint);

        boolean allZero = true;
        List<BarEntry> inc = new ArrayList<>(), exp = new ArrayList<>();
        for (int i = 0; i < currentBars.size(); i++) {
            MonthTotal m = currentBars.get(i);
            inc.add(new BarEntry(i, (float) m.income, (Object) i));
            exp.add(new BarEntry(i, (float) m.expense, (Object) i));
            if (m.income != 0 || m.expense != 0) allZero = false;
        }
        if (allZero) {
            binding.barChart.clear();   // hiện "Chưa có dữ liệu" thay vì trục rỗng
            return;
        }

        BarDataSet incSet = new BarDataSet(inc, getString(R.string.stats_income));
        incSet.setColor(ContextCompat.getColor(requireContext(), R.color.stats_income));
        BarDataSet expSet = new BarDataSet(exp, getString(R.string.stats_expense));
        expSet.setColor(ContextCompat.getColor(requireContext(), R.color.stats_expense));
        BarData data = new BarData(incSet, expSet);
        data.setDrawValues(false);
        data.setBarWidth(BAR_WIDTH);

        BarChart chart = binding.barChart;
        chart.setData(data);
        int n = currentBars.size();
        chart.getXAxis().setAxisMinimum(0f);
        chart.getXAxis().setAxisMaximum(data.getGroupWidth(GROUP_SPACE, BAR_SPACE) * n);
        chart.getXAxis().setLabelRotationAngle(n > 12 ? -45f : 0f);
        chart.getXAxis().setLabelCount(Math.min(n, 12));
        chart.groupBars(0f, GROUP_SPACE, BAR_SPACE);
        chart.animateY(400);
        chart.invalidate();
    }

    /** Nhãn trục Y gọn: 850k, 1,2tr, 3,5 tỷ. */
    static String compact(float v) {
        if (v >= 1e9f) return trim(v / 1e9f) + " tỷ";
        if (v >= 1e6f) return trim(v / 1e6f) + "tr";
        if (v >= 1e3f) return trim(v / 1e3f) + "k";
        return String.valueOf((int) v);
    }

    private static String trim(float v) {
        float r = Math.round(v * 10f) / 10f;
        return (r == (int) r ? String.valueOf((int) r) : String.valueOf(r)).replace('.', ',');
    }

    // ================================================================== Nhận xét nhanh

    private void renderInsights(StatsViewModel.Insights in) {
        if (in.topCategory == null) {
            binding.tvInsightTop.setText(R.string.stats_insight_no_expense);
        } else {
            binding.tvInsightTop.setText(getString(R.string.stats_insight_top, in.topCategory.name,
                    CurrencyFormatter.format(in.topCategory.total), StatsMath.formatTenths(in.topCategoryTenths)));
        }
        binding.tvInsightAvg.setText(getString(R.string.stats_insight_avg, CurrencyFormatter.format(in.averagePerDay)));

        if (in.changePercent == null) {
            binding.tvInsightCompare.setText(R.string.stats_insight_no_previous);
            binding.tvInsightCompare.setTextColor(textColor());
        } else {
            long c = in.changePercent;
            int textRes = c > 0 ? R.string.stats_insight_more : (c < 0 ? R.string.stats_insight_less
                                                                         : R.string.stats_insight_same);
            binding.tvInsightCompare.setText(getString(textRes, Math.abs(c)));
            // Chi nhiều hơn kỳ trước là tín hiệu xấu → màu chi; ít hơn → màu thu.
            int color = c > 0 ? ContextCompat.getColor(requireContext(), R.color.stats_expense)
                      : c < 0 ? ContextCompat.getColor(requireContext(), R.color.stats_income) : textColor();
            binding.tvInsightCompare.setTextColor(color);
        }
    }

    private int textColor() {
        return MaterialColors.getColor(requireView(), com.google.android.material.R.attr.colorOnSurface);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
