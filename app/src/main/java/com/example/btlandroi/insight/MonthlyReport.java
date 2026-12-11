package com.example.btlandroi.insight;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.repository.BudgetRepository;
import com.example.btlandroi.notification.NotificationHelper;
import com.example.btlandroi.util.BudgetMath;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;

import java.util.Calendar;
import java.util.List;

/**
 * Báo cáo cuối tháng (v4): đầu mỗi tháng gửi một thông báo tóm tắt tháng trước, ví dụ
 * "Tháng 11 bạn chi 8,2tr, tăng 12% so với tháng trước, nhiều nhất là Ăn uống (3,1tr)."
 *
 * Gửi trong 7 ngày đầu tháng (việc nền chạy mỗi 12 giờ nên thường là ngày 1), mỗi tháng một lần,
 * và chỉ khi tháng trước có khoản chi.
 */
public final class MonthlyReport {

    static final int SEND_WITHIN_DAYS = 7;

    /** Nội dung báo cáo của một tháng. */
    public static final class Report {
        public final int month, year;
        public final long expense, previousExpense, income;
        @Nullable public final String topCategory;
        public final long topAmount;

        Report(int month, int year, long expense, long previousExpense, long income,
               @Nullable String topCategory, long topAmount) {
            this.month = month; this.year = year; this.expense = expense;
            this.previousExpense = previousExpense; this.income = income;
            this.topCategory = topCategory; this.topAmount = topAmount;
        }
    }

    private MonthlyReport() { }

    /** Chạy ở luồng nền. */
    public static void check(@NonNull Context ctx, long now) {
        if (!InsightStore.isReportEnabled(ctx)) return;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        if (c.get(Calendar.DAY_OF_MONTH) > SEND_WITHIN_DAYS) return;
        c.add(Calendar.MONTH, -1);
        int month = c.get(Calendar.MONTH) + 1, year = c.get(Calendar.YEAR);
        int ym = year * 100 + month;
        if (InsightStore.lastReportMonth(ctx) >= ym) return;
        Report r = build(AppDatabase.getInstance(ctx), month, year);
        InsightStore.setReportSent(ctx, ym);
        if (r.expense <= 0) return;
        NotificationHelper.showMonthlyReport(ctx, title(ctx, r), text(ctx, r));
    }

    /** Báo cáo của tháng trước so với {@code now} (để xem thử trong Cài đặt). Luồng nền. */
    @NonNull
    public static Report previousMonth(@NonNull Context ctx, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.add(Calendar.MONTH, -1);
        return build(AppDatabase.getInstance(ctx), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR));
    }

    @NonNull
    static Report build(@NonNull AppDatabase db, int month, int year) {
        StatsDao dao = db.statsDao();
        PeriodUtils.Range r = BudgetRepository.monthRange(month, year);
        int pm = month == 1 ? 12 : month - 1, py = month == 1 ? year - 1 : year;
        PeriodUtils.Range p = BudgetRepository.monthRange(pm, py);
        long expense = dao.sumByTypeSync(Constants.TYPE_EXPENSE, r.from, r.to);
        long income = dao.sumByTypeSync(Constants.TYPE_INCOME, r.from, r.to);
        long prev = dao.sumByTypeSync(Constants.TYPE_EXPENSE, p.from, p.to);
        List<CategoryTotal> cats = dao.sumByCategorySync(Constants.TYPE_EXPENSE, r.from, r.to);
        CategoryTotal top = cats.isEmpty() ? null : cats.get(0);
        return new Report(month, year, expense, prev, income, top == null ? null : top.name,
                top == null ? 0 : top.total);
    }

    @NonNull
    public static String title(@NonNull Context ctx, @NonNull Report r) {
        return ctx.getString(R.string.report_title, r.month, r.year);
    }

    /** "Tháng 11 bạn chi 8,2tr, tăng 12% so với tháng trước, nhiều nhất là Ăn uống (3,1tr)." */
    @NonNull
    public static String text(@NonNull Context ctx, @NonNull Report r) {
        boolean vi = "vi".equals(ctx.getString(R.string.short_money_style));
        if (r.expense <= 0) return ctx.getString(R.string.report_no_expense, r.month);
        StringBuilder b = new StringBuilder(ctx.getString(R.string.report_spent, r.month,
                BudgetMath.shortMoney(r.expense, vi)));
        Integer change = BudgetMath.changePercent(r.expense, r.previousExpense);
        if (change != null) {
            if (change > 0) b.append(ctx.getString(R.string.report_up, change));
            else if (change < 0) b.append(ctx.getString(R.string.report_down, -change));
            else b.append(ctx.getString(R.string.report_same));
        }
        if (r.topCategory != null) {
            b.append(ctx.getString(R.string.report_top, r.topCategory, BudgetMath.shortMoney(r.topAmount, vi)));
        }
        b.append('.');
        if (r.income > 0) {
            b.append(' ').append(ctx.getString(R.string.report_income, BudgetMath.shortMoney(r.income, vi),
                    BudgetMath.shortMoney(r.income - r.expense, vi)));
        }
        return b.toString();
    }
}
