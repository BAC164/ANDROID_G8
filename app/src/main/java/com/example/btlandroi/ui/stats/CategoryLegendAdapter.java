package com.example.btlandroi.ui.stats;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.databinding.ItemLegendBinding;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.StatsMath;

import java.util.ArrayList;
import java.util.List;

/**
 * Bảng chú giải dưới biểu đồ tròn: chấm màu, tên danh mục, phần trăm, số tiền CHÍNH XÁC (long).
 * Chủ sở hữu: TV3.
 *
 * Không dùng ListAdapter/DiffUtil: phần trăm của MỌI dòng đổi khi một dòng đổi tổng,
 * nên vẽ lại toàn bộ (danh sách chỉ vài chục dòng) là đúng và đơn giản nhất.
 */
public class CategoryLegendAdapter extends RecyclerView.Adapter<CategoryLegendAdapter.Holder> {

    public interface OnItemClickListener {
        void onClick(@NonNull CategoryTotal item);
    }

    private final List<CategoryTotal> items = new ArrayList<>();
    private int[] tenths = new int[0];
    private final OnItemClickListener listener;

    public CategoryLegendAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void submit(List<CategoryTotal> list) {
        items.clear();
        if (list != null) items.addAll(list);
        long[] values = new long[items.size()];
        for (int i = 0; i < values.length; i++) values[i] = items.get(i).total;
        tenths = StatsMath.percentTenths(values); // tổng luôn = 100,0%
        notifyDataSetChanged();
    }

    /** Phần trăm (phần nghìn) của dòng i, dùng chung cho nhãn trên biểu đồ tròn. */
    public int tenthsAt(int i) { return i < tenths.length ? tenths[i] : 0; }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemLegendBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        CategoryTotal c = items.get(position);
        h.b.viewColor.setBackgroundTintList(ColorStateList.valueOf(c.color));
        h.b.tvName.setText(c.name);
        h.b.tvPercent.setText(StatsMath.formatTenths(tenths[position]));
        h.b.tvAmount.setText(CurrencyFormatter.format(c.total));
        h.b.getRoot().setOnClickListener(v -> listener.onClick(c));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemLegendBinding b;

        Holder(ItemLegendBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
