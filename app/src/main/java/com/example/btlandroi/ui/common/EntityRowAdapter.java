package com.example.btlandroi.ui.common;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.AsyncListDiffer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.databinding.ItemEntityRowBinding;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Adapter dùng chung cho danh sách danh mục và ví (T2.5, T2.8). Chủ sở hữu: TV2.
 * Mỗi dòng: chữ cái đầu trong ô tròn màu, tiêu đề, dòng phụ, giá trị bên phải.
 */
public class EntityRowAdapter extends RecyclerView.Adapter<EntityRowAdapter.Holder> {

    public static final class Row {
        public final long id;
        @NonNull public final String title;
        @Nullable public final String subtitle;
        @Nullable public final String trailing;
        @ColorInt public final int color;
        @Nullable public final String icon;

        public Row(long id, @NonNull String title, @Nullable String subtitle,
                   @Nullable String trailing, @ColorInt int color) {
            this(id, title, subtitle, trailing, color, null);
        }

        public Row(long id, @NonNull String title, @Nullable String subtitle,
                   @Nullable String trailing, @ColorInt int color, @Nullable String icon) {
            this.icon = icon;
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.trailing = trailing;
            this.color = color;
        }

        boolean sameContent(Row o) {
            return title.equals(o.title) && Objects.equals(subtitle, o.subtitle)
                    && Objects.equals(trailing, o.trailing) && color == o.color
                    && Objects.equals(icon, o.icon);
        }
    }

    public interface OnRowClick {
        void onClick(long id);
    }

    private static final DiffUtil.ItemCallback<Row> DIFF = new DiffUtil.ItemCallback<Row>() {
        @Override public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) { return a.id == b.id; }
        @Override public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) { return a.sameContent(b); }
    };

    private final AsyncListDiffer<Row> differ = new AsyncListDiffer<>(this, DIFF);
    @Nullable private OnRowClick clickListener;

    public void submitList(@Nullable List<Row> rows) { differ.submitList(rows); }

    public void setOnRowClickListener(@Nullable OnRowClick l) { clickListener = l; }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemEntityRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Row r = differ.getCurrentList().get(position);
        h.b.tvIcon.setText(CategoryIcons.glyph(r.icon, r.title));
        h.b.tvIcon.setBackgroundTintList(ColorStateList.valueOf(r.color));
        h.b.tvTitle.setText(r.title);
        h.b.tvSubtitle.setText(r.subtitle);
        h.b.tvSubtitle.setVisibility(r.subtitle == null ? View.GONE : View.VISIBLE);
        h.b.tvTrailing.setText(r.trailing);
        h.b.tvTrailing.setVisibility(r.trailing == null ? View.GONE : View.VISIBLE);
        h.b.getRoot().setOnClickListener(v -> {
            if (clickListener != null) clickListener.onClick(r.id);
        });
    }

    @Override
    public int getItemCount() { return differ.getCurrentList().size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemEntityRowBinding b;
        Holder(ItemEntityRowBinding b) { super(b.getRoot()); this.b = b; }
    }
}
