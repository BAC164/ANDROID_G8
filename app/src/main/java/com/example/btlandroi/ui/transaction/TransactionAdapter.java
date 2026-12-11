package com.example.btlandroi.ui.transaction;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.AsyncListDiffer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.databinding.ItemTransactionHeaderBinding;
import com.example.btlandroi.databinding.ItemTransactionRowBinding;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Header;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Item;
import com.example.btlandroi.ui.transaction.TransactionGrouper.Row;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;

import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Danh sách giao dịch dùng chung (cổng G4, T1.8). Chủ sở hữu: TV1.
 * Dùng bởi: TransactionListFragment (TV1), HomeFragment và SearchFragment (TV3).
 *
 * Hợp đồng với TV3, KHÔNG đổi: constructor không tham số + submitList(List<TransactionDetail>).
 * Mặc định mỗi giao dịch một dòng. setGroupByDay(true) chèn tiêu đề ngày kèm tổng thu/chi của ngày
 * (màn danh sách giao dịch dùng chế độ này).
 *
 * DiffUtil chạy ở luồng nền (AsyncListDiffer) nên danh sách vài nghìn dòng vẫn mượt.
 */
public class TransactionAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnItemClickListener {
        void onClick(@NonNull TransactionDetail item);
    }

    private final AsyncListDiffer<Row> differ = new AsyncListDiffer<>(this, DIFF);
    private boolean groupByDay;
    @Nullable private List<TransactionDetail> source;
    @Nullable private OnItemClickListener clickListener;

    public TransactionAdapter() { }

    // ------------------------------------------------------------------ API công khai

    public void submitList(@Nullable List<TransactionDetail> list) {
        submitList(list, null);
    }

    /** @param onCommitted chạy ở luồng chính sau khi danh sách mới đã hiển thị (ví dụ để cuộn lên đầu). */
    public void submitList(@Nullable List<TransactionDetail> list, @Nullable Runnable onCommitted) {
        source = list;
        List<Row> rows = groupByDay ? TransactionGrouper.byDay(list, TimeZone.getDefault())
                                    : TransactionGrouper.flat(list);
        differ.submitList(rows, onCommitted);
    }

    /** Bật/tắt tiêu đề theo ngày. Gọi trước submitList, hoặc gọi sau thì danh sách tự dựng lại. */
    public void setGroupByDay(boolean enabled) {
        if (groupByDay == enabled) return;
        groupByDay = enabled;
        if (source != null) submitList(source);
    }

    public void setOnItemClickListener(@Nullable OnItemClickListener l) {
        this.clickListener = l;
        notifyItemRangeChanged(0, getItemCount());
    }

    /** Giao dịch ở vị trí {@code position}; null nếu là dòng tiêu đề ngày hoặc vị trí không hợp lệ. */
    @Nullable
    public TransactionDetail getTransactionAt(int position) {
        List<Row> rows = differ.getCurrentList();
        if (position < 0 || position >= rows.size()) return null;
        Row r = rows.get(position);
        return r instanceof Item ? ((Item) r).detail : null;
    }

    /** Số giao dịch đang hiển thị (không tính dòng tiêu đề). */
    public int getTransactionCount() {
        return source == null ? 0 : source.size();
    }

    // ------------------------------------------------------------------ RecyclerView.Adapter

    @Override
    public int getItemCount() { return differ.getCurrentList().size(); }

    @Override
    public int getItemViewType(int position) {
        return differ.getCurrentList().get(position).viewType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == Row.TYPE_HEADER) {
            return new HeaderHolder(ItemTransactionHeaderBinding.inflate(inf, parent, false));
        }
        return new ItemHolder(ItemTransactionRowBinding.inflate(inf, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = differ.getCurrentList().get(position);
        if (holder instanceof HeaderHolder) {
            bindHeader(((HeaderHolder) holder).b, (Header) row);
        } else {
            bindItem((ItemHolder) holder, ((Item) row).detail);
        }
    }

    private void bindHeader(ItemTransactionHeaderBinding b, Header h) {
        Context ctx = b.getRoot().getContext();
        b.tvDay.setText(dayLabel(ctx, h.dayStart, System.currentTimeMillis(), TimeZone.getDefault()));
        b.tvDayIncome.setVisibility(h.income > 0 ? View.VISIBLE : View.GONE);
        b.tvDayIncome.setText("+" + CurrencyFormatter.format(h.income));
        b.tvDayExpense.setVisibility(h.expense > 0 ? View.VISIBLE : View.GONE);
        b.tvDayExpense.setText("-" + CurrencyFormatter.format(h.expense));
    }

    private void bindItem(ItemHolder h, TransactionDetail d) {
        Context ctx = h.itemView.getContext();
        boolean income = d.transaction.type == Constants.TYPE_INCOME;

        String name = d.categoryName == null ? "" : d.categoryName;
        h.b.tvIcon.setText(com.example.btlandroi.ui.common.CategoryIcons.glyph(d.categoryIcon, name));
        h.b.tvIcon.setBackgroundTintList(ColorStateList.valueOf(d.categoryColor));
        h.b.tvCategory.setText(name);

        // Khi đã có tiêu đề ngày thì dòng con chỉ cần giờ; khi không nhóm thì hiện đủ ngày giờ.
        TimeZone tz = TimeZone.getDefault();
        String when = groupByDay ? timeOnly(d.transaction.date, tz)
                                 : PeriodUtils.formatDateTime(d.transaction.date, tz);
        String note = d.transaction.note == null ? "" : d.transaction.note.trim();
        StringBuilder sub = new StringBuilder(when);
        if (d.walletName != null) sub.append(" · ").append(d.walletName);
        if (!note.isEmpty()) sub.append(" · ").append(note);
        if (d.transaction.tags != null && !d.transaction.tags.isEmpty()) sub.append(" · ").append(d.transaction.tags);
        h.b.tvSubtitle.setText(sub);

        String amount = CurrencyFormatter.format(d.transaction.amount, d.walletCurrency);
        h.b.tvAmount.setText(income ? "+" + amount : "-" + amount);
        h.b.tvAmount.setTextColor(ContextCompat.getColor(ctx, income ? R.color.income : R.color.expense));

        h.itemView.setContentDescription(ctx.getString(
                income ? R.string.transaction_cd_income : R.string.transaction_cd_expense,
                name, amount, when));
        if (clickListener != null) {
            h.itemView.setOnClickListener(v -> clickListener.onClick(d));
        } else {
            h.itemView.setOnClickListener(null);
            h.itemView.setClickable(false);
        }
    }

    // ------------------------------------------------------------------ Định dạng ngày

    /** "Hôm nay", "Hôm qua", hoặc "Thứ Hai, 07/12/2026". */
    static String dayLabel(Context ctx, long dayStart, long now, TimeZone tz) {
        long today = PeriodUtils.startOfDay(now, tz);
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(today);
        c.add(Calendar.DAY_OF_MONTH, -1);
        String date = String.format(Locale.ROOT, "%02d/%02d/%d", dayOf(dayStart, tz, Calendar.DAY_OF_MONTH),
                dayOf(dayStart, tz, Calendar.MONTH) + 1, dayOf(dayStart, tz, Calendar.YEAR));
        if (dayStart == today) return ctx.getString(R.string.transaction_today, date);
        if (dayStart == c.getTimeInMillis()) return ctx.getString(R.string.transaction_yesterday, date);
        String[] weekdays = ctx.getResources().getStringArray(R.array.transaction_weekdays); // CN, T2..T7
        String weekday = weekdays[dayOf(dayStart, tz, Calendar.DAY_OF_WEEK) - 1];
        return weekday + ", " + date;
    }

    private static int dayOf(long t, TimeZone tz, int field) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(t);
        return c.get(field);
    }

    private static String timeOnly(long t, TimeZone tz) {
        return String.format(Locale.ROOT, "%02d:%02d",
                dayOf(t, tz, Calendar.HOUR_OF_DAY), dayOf(t, tz, Calendar.MINUTE));
    }

    // ------------------------------------------------------------------ ViewHolder, DiffUtil

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final ItemTransactionHeaderBinding b;

        HeaderHolder(ItemTransactionHeaderBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    static class ItemHolder extends RecyclerView.ViewHolder {
        final ItemTransactionRowBinding b;

        ItemHolder(ItemTransactionRowBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    private static final DiffUtil.ItemCallback<Row> DIFF = new DiffUtil.ItemCallback<Row>() {
        @Override
        public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) {
            return a.key().equals(b.key());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
            if (a instanceof Header) return a.equals(b);
            return ((Item) a).detail.sameContentAs(((Item) b).detail);
        }
    };

    /** Danh sách hiện tại (chỉ đọc), dùng trong test giao diện. */
    List<Row> currentRows() { return Collections.unmodifiableList(differ.getCurrentList()); }
}
