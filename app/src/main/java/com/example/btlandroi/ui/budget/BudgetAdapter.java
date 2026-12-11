package com.example.btlandroi.ui.budget;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.AsyncListDiffer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.model.BudgetWithSpent;
import com.example.btlandroi.databinding.ItemBudgetRowBinding;
import com.example.btlandroi.notification.BudgetThreshold;
import com.example.btlandroi.util.CurrencyFormatter;

import java.util.List;
import java.util.Locale;

/** Danh sách ngân sách có thanh tiến độ màu theo ngưỡng (T4.6). Chủ sở hữu: TV4. */
public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.Holder> {

    public interface OnClick {
        void onClick(@NonNull BudgetWithSpent item);
    }

    private static final DiffUtil.ItemCallback<BudgetWithSpent> DIFF = new DiffUtil.ItemCallback<BudgetWithSpent>() {
        @Override public boolean areItemsTheSame(@NonNull BudgetWithSpent a, @NonNull BudgetWithSpent b) {
            return a.budget.id == b.budget.id;
        }
        @Override public boolean areContentsTheSame(@NonNull BudgetWithSpent a, @NonNull BudgetWithSpent b) {
            return a.spent == b.spent && a.budget.amountLimit == b.budget.amountLimit
                    && a.carry == b.carry && a.budget.rollover == b.budget.rollover
                    && a.categoryColor == b.categoryColor
                    && java.util.Objects.equals(a.categoryIcon, b.categoryIcon)
                    && String.valueOf(a.categoryName).equals(String.valueOf(b.categoryName));
        }
    };

    private final AsyncListDiffer<BudgetWithSpent> differ = new AsyncListDiffer<>(this, DIFF);
    @Nullable private OnClick listener;

    public void submitList(@Nullable List<BudgetWithSpent> list) { differ.submitList(list); }

    /** Kỳ đang xem để dự báo; null = không dự báo (không phải tháng hiện tại). */
    @Nullable private com.example.btlandroi.util.PeriodUtils.Range range;

    public void setForecastRange(@Nullable com.example.btlandroi.util.PeriodUtils.Range r) {
        range = r;
        notifyDataSetChanged();
    }

    public void setOnClickListener(@Nullable OnClick l) { listener = l; }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemBudgetRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        BudgetWithSpent it = differ.getCurrentList().get(position);
        String name = it.categoryName == null ? "" : it.categoryName;
        h.b.tvIcon.setText(com.example.btlandroi.ui.common.CategoryIcons.glyph(it.categoryIcon, name));
        h.b.tvIcon.setBackgroundTintList(ColorStateList.valueOf(it.categoryColor));
        h.b.tvName.setText(name);
        h.b.tvAmounts.setText(h.itemView.getContext().getString(R.string.budget_spent_of,
                CurrencyFormatter.format(it.spent), CurrencyFormatter.format(it.effectiveLimit())));

        int level = BudgetThreshold.levelOf(it.spent, it.effectiveLimit());
        @ColorInt int color = ContextCompat.getColor(h.itemView.getContext(), colorFor(level));
        h.b.tvPercent.setText(h.itemView.getContext().getString(R.string.budget_percent, it.percent()));
        h.b.tvPercent.setTextColor(color);
        h.b.progress.setProgress(Math.min(100, it.percent()));
        h.b.progress.setIndicatorColor(color);
        long rem = it.remaining();
        h.b.tvRemaining.setText(rem >= 0
                ? h.itemView.getContext().getString(R.string.budget_remaining, CurrencyFormatter.format(rem))
                : h.itemView.getContext().getString(R.string.budget_over_by, CurrencyFormatter.format(-rem)));
        h.b.tvRemaining.setTextColor(color);

        // v4: phần dư tháng trước + dự báo cuối tháng (chỉ tháng hiện tại)
        android.content.Context ctx = h.itemView.getContext();
        StringBuilder extra = new StringBuilder();
        if (it.carry > 0) extra.append(ctx.getString(R.string.budget_carry, CurrencyFormatter.format(it.carry)));
        if (range != null) {
            long now = System.currentTimeMillis();
            long proj = com.example.btlandroi.util.BudgetMath.projected(it.spent, range.from, range.to, now);
            if (proj >= 0) {
                if (extra.length() > 0) extra.append(" · ");
                extra.append(ctx.getString(proj > it.effectiveLimit() ? R.string.budget_forecast_over
                        : R.string.budget_forecast_ok, CurrencyFormatter.format(proj)));
            }
        }
        h.b.tvExtra.setVisibility(extra.length() > 0 ? android.view.View.VISIBLE : android.view.View.GONE);
        h.b.tvExtra.setText(extra);
        h.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onClick(it);
        });
    }

    static int colorFor(int level) {
        switch (level) {
            case BudgetThreshold.EXCEEDED: return R.color.budget_exceeded;
            case BudgetThreshold.WARNING: return R.color.budget_warning;
            default: return R.color.budget_ok;
        }
    }

    @Override
    public int getItemCount() { return differ.getCurrentList().size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemBudgetRowBinding b;
        Holder(ItemBudgetRowBinding b) { super(b.getRoot()); this.b = b; }
    }
}
