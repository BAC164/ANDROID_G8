package com.example.btlandroi.ui.transaction;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.databinding.ItemTransactionRowBinding;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;

import java.util.TimeZone;

/**
 * Danh sách giao dịch dùng chung (cổng G4). Chủ sở hữu: TV1.
 * Dùng bởi: TransactionListFragment (TV1), HomeFragment và SearchFragment (TV3).
 *
 * Hợp đồng với TV3, KHÔNG đổi: constructor không tham số + submitList(List<TransactionDetail>).
 * Bản Sprint 0: mỗi dòng một giao dịch. Giai đoạn B (T1.8) sẽ thêm tiêu đề theo ngày.
 */
public class TransactionAdapter extends ListAdapter<TransactionDetail, TransactionAdapter.Holder> {

    public interface OnItemClickListener {
        void onClick(@NonNull TransactionDetail item);
    }

    @Nullable private OnItemClickListener clickListener;

    public TransactionAdapter() {
        super(DIFF);
    }

    public void setOnItemClickListener(@Nullable OnItemClickListener l) {
        this.clickListener = l;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemTransactionRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        TransactionDetail d = getItem(position);
        boolean income = d.transaction.type == Constants.TYPE_INCOME;

        String name = d.categoryName == null ? "" : d.categoryName;
        h.b.tvIcon.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        h.b.tvIcon.setBackgroundTintList(ColorStateList.valueOf(d.categoryColor));
        h.b.tvCategory.setText(name);

        String note = d.transaction.note;
        String sub = PeriodUtils.formatDateTime(d.transaction.date, TimeZone.getDefault())
                + " · " + d.walletName
                + (note == null || note.trim().isEmpty() ? "" : " · " + note.trim());
        h.b.tvSubtitle.setText(sub);

        String amount = CurrencyFormatter.format(d.transaction.amount);
        h.b.tvAmount.setText(income ? "+" + amount : "-" + amount);
        h.b.tvAmount.setTextColor(ContextCompat.getColor(h.itemView.getContext(),
                income ? R.color.income : R.color.expense));

        h.itemView.setOnClickListener(clickListener == null ? null
                : v -> clickListener.onClick(d));
        h.itemView.setClickable(clickListener != null);
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemTransactionRowBinding b;

        Holder(ItemTransactionRowBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    private static final DiffUtil.ItemCallback<TransactionDetail> DIFF =
            new DiffUtil.ItemCallback<TransactionDetail>() {
                @Override
                public boolean areItemsTheSame(@NonNull TransactionDetail a, @NonNull TransactionDetail b) {
                    return a.transaction.id == b.transaction.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull TransactionDetail a, @NonNull TransactionDetail b) {
                    return a.sameContentAs(b);
                }
            };
}
