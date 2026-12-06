package com.example.btlandroi.ui.stats;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.data.repository.StatsRepository;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;
import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;
import com.example.btlandroi.util.StatsMath;

import java.util.List;
import java.util.TimeZone;

/**
 * ViewModel màn Thống kê (T3.5 – T3.7). Chủ sở hữu: TV3.
 *
 * Trạng thái gốc chỉ có 2 thứ: kỳ đang xem (period) và tab biểu đồ tròn (pieType).
 * Mọi dữ liệu khác được suy ra bằng switchMap, nên đổi kỳ/tab là đủ để cả màn hình cập nhật,
 * và ViewModel giữ trạng thái khi xoay màn hình.
 */
public class StatsViewModel extends AndroidViewModel {

    /** Kỳ đang xem: loại kỳ + khoảng thời gian. */
    public static final class Period {
        public final PeriodType type;
        public final Range range;

        Period(PeriodType type, Range range) { this.type = type; this.range = range; }
    }

    /** Dữ liệu cho biểu đồ cột: danh sách ô đã điền 0 + cách gom. */
    public static final class Series {
        public final boolean byMonth;
        public final List<MonthTotal> buckets;

        Series(boolean byMonth, List<MonthTotal> buckets) { this.byMonth = byMonth; this.buckets = buckets; }
    }

    /** Nhận xét nhanh (T3.7). */
    public static final class Insights {
        @Nullable public final CategoryTotal topCategory;
        public final int topCategoryTenths;   // phần nghìn của danh mục chi nhiều nhất
        public final long averagePerDay;
        public final long expense;
        public final long previousExpense;
        @Nullable public final Long changePercent; // null khi kỳ trước = 0

        Insights(@Nullable CategoryTotal top, int topTenths, long avg, long expense,
                 long prevExpense, @Nullable Long change) {
            this.topCategory = top; this.topCategoryTenths = topTenths; this.averagePerDay = avg;
            this.expense = expense; this.previousExpense = prevExpense; this.changePercent = change;
        }
    }

    private final StatsRepository repo;
    private final MutableLiveData<Period> period = new MutableLiveData<>();
    private final MutableLiveData<Integer> pieType = new MutableLiveData<>(Constants.TYPE_EXPENSE);

    public final LiveData<List<CategoryTotal>> pieData;
    public final LiveData<Series> series;
    public final LiveData<Long> income;
    public final LiveData<Long> expense;
    public final MediatorLiveData<Insights> insights = new MediatorLiveData<>();

    private final LiveData<Long> previousExpense;
    private final LiveData<List<CategoryTotal>> expenseByCategory;

    public StatsViewModel(@NonNull Application app) {
        super(app);
        repo = new StatsRepository(app);
        period.setValue(new Period(PeriodType.MONTH,
                PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis())));

        // Biểu đồ tròn phụ thuộc cả kỳ lẫn tab Thu/Chi → gộp hai nguồn thành một trigger.
        MediatorLiveData<Object> pieTrigger = new MediatorLiveData<>();
        pieTrigger.addSource(period, p -> pieTrigger.setValue(p));
        pieTrigger.addSource(pieType, t -> pieTrigger.setValue(t));
        pieData = Transformations.switchMap(pieTrigger, ignored -> {
            Period p = period.getValue();
            Integer t = pieType.getValue();
            return repo.sumByCategory(t == null ? Constants.TYPE_EXPENSE : t, p.range.from, p.range.to);
        });

        // Biểu đồ cột: gom theo tháng hay ngày tùy độ dài kỳ, rồi điền 0 cho ô trống.
        series = Transformations.switchMap(period, p -> {
            TimeZone tz = TimeZone.getDefault();
            boolean byMonth = PeriodUtils.groupByMonth(p.type, p.range, tz);
            List<String> keys = PeriodUtils.bucketKeys(p.range, byMonth, tz);
            return Transformations.map(repo.series(byMonth, p.range.from, p.range.to),
                    rows -> new Series(byMonth, StatsMath.fillBuckets(keys, rows)));
        });

        income = Transformations.switchMap(period,
                p -> repo.sumByType(Constants.TYPE_INCOME, p.range.from, p.range.to));
        expense = Transformations.switchMap(period,
                p -> repo.sumByType(Constants.TYPE_EXPENSE, p.range.from, p.range.to));
        previousExpense = Transformations.switchMap(period, p -> {
            Range prev = PeriodUtils.previous(p.type, p.range);
            return repo.sumByType(Constants.TYPE_EXPENSE, prev.from, prev.to);
        });
        // Nhận xét luôn dựa trên CHI, độc lập với tab đang chọn ở biểu đồ tròn.
        expenseByCategory = Transformations.switchMap(period,
                p -> repo.sumByCategory(Constants.TYPE_EXPENSE, p.range.from, p.range.to));

        insights.addSource(expense, v -> recomputeInsights());
        insights.addSource(previousExpense, v -> recomputeInsights());
        insights.addSource(expenseByCategory, v -> recomputeInsights());
    }

    private void recomputeInsights() {
        Long exp = expense.getValue(), prev = previousExpense.getValue();
        List<CategoryTotal> cats = expenseByCategory.getValue();
        Period p = period.getValue();
        if (exp == null || prev == null || cats == null || p == null) return;

        CategoryTotal top = cats.isEmpty() ? null : cats.get(0); // DAO đã sắp xếp giảm dần
        int topTenths = 0;
        if (top != null) {
            long[] values = new long[cats.size()];
            for (int i = 0; i < values.length; i++) values[i] = cats.get(i).total;
            topTenths = StatsMath.percentTenths(values)[0];
        }
        int days = PeriodUtils.elapsedDays(p.range, System.currentTimeMillis(), TimeZone.getDefault());
        insights.setValue(new Insights(top, topTenths, StatsMath.averagePerDay(exp, days),
                exp, prev, StatsMath.percentChange(exp, prev)));
    }

    // ------------------------------------------------------------------ Hành động từ giao diện

    public void setPeriod(PeriodType type, Range range) {
        period.setValue(new Period(type, range));
    }

    public void setPieType(int type) {
        Integer cur = pieType.getValue();
        if (cur == null || cur != type) pieType.setValue(type);
    }

    public LiveData<Period> getPeriod() { return period; }

    public int getPieType() {
        Integer t = pieType.getValue();
        return t == null ? Constants.TYPE_EXPENSE : t;
    }
}
