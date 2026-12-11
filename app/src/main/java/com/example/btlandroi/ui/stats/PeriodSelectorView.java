package com.example.btlandroi.ui.stats;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.example.btlandroi.R;
import com.example.btlandroi.databinding.ViewPeriodSelectorBinding;
import com.example.btlandroi.util.PeriodUtils;
import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;

import java.util.TimeZone;

/**
 * Bộ chọn kỳ dùng chung (T3.3): [ < ]  [Loại kỳ ▾]  Tháng 11/2026  [ > ]. Chủ sở hữu: TV3.
 *
 * - Bấm nút loại kỳ: chọn Ngày / Tuần / Tháng / Năm / Tùy chọn.
 * - Tùy chọn: mở MaterialDatePicker chọn khoảng ngày.
 * - Mũi tên: lùi/tiến một kỳ (với Tùy chọn: dịch đúng bằng độ dài khoảng).
 *
 * View KHÔNG giữ trạng thái lâu dài: ViewModel giữ (type, range) để sống qua xoay màn hình,
 * Fragment gọi setState() mỗi khi LiveData đổi, và nhận thay đổi qua OnPeriodChangeListener.
 */
public class PeriodSelectorView extends LinearLayout {

    public interface OnPeriodChangeListener {
        void onPeriodChanged(@NonNull PeriodType type, @NonNull Range range);
    }

    private static final String PICKER_TAG = "period_range_picker";

    private final ViewPeriodSelectorBinding binding;
    private PeriodType type = PeriodType.MONTH;
    private Range range = PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis());
    @Nullable private OnPeriodChangeListener listener;
    @Nullable private FragmentManager fragmentManager;

    public PeriodSelectorView(Context context) { this(context, null); }

    public PeriodSelectorView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewPeriodSelectorBinding.inflate(LayoutInflater.from(context), this);
        binding.btnPrev.setOnClickListener(v -> shiftBy(-1));
        binding.btnNext.setOnClickListener(v -> shiftBy(+1));
        binding.btnType.setOnClickListener(v -> showTypeMenu());
        binding.tvRange.setOnClickListener(v -> { if (type == PeriodType.CUSTOM) showRangePicker(); });
        render();
    }

    /** Bắt buộc gọi nếu muốn dùng kỳ Tùy chọn (MaterialDatePicker cần FragmentManager). */
    public void setFragmentManager(@Nullable FragmentManager fm) { this.fragmentManager = fm; }

    public void setOnPeriodChangeListener(@Nullable OnPeriodChangeListener l) { this.listener = l; }

    /** Cập nhật hiển thị theo trạng thái từ ViewModel, KHÔNG gọi lại listener. */
    public void setState(@NonNull PeriodType type, @NonNull Range range) {
        this.type = type;
        this.range = range;
        render();
    }

    public PeriodType getType() { return type; }

    public Range getRange() { return range; }

    private void shiftBy(int delta) {
        update(type, PeriodUtils.shift(type, range, delta));
    }

    private void update(PeriodType newType, Range newRange) {
        setState(newType, newRange);
        if (listener != null) listener.onPeriodChanged(newType, newRange);
    }

    private void render() {
        binding.btnType.setText(typeLabel(type));
        binding.tvRange.setText(com.example.btlandroi.util.PeriodLabels.label(getContext(), type, range));
    }

    private int typeLabel(PeriodType t) {
        switch (t) {
            case DAY:    return R.string.stats_period_day;
            case WEEK:   return R.string.stats_period_week;
            case YEAR:   return R.string.stats_period_year;
            case CUSTOM: return R.string.stats_period_custom;
            case MONTH:
            default:     return R.string.stats_period_month;
        }
    }

    private void showTypeMenu() {
        PopupMenu menu = new PopupMenu(getContext(), binding.btnType);
        PeriodType[] all = PeriodType.values();
        for (int i = 0; i < all.length; i++) {
            menu.getMenu().add(0, i, i, typeLabel(all[i]));
        }
        menu.setOnMenuItemClickListener(item -> {
            PeriodType picked = all[item.getItemId()];
            if (picked == PeriodType.CUSTOM) {
                showRangePicker();
            } else {
                // Giữ "điểm neo" là đầu kỳ hiện tại: đang xem tháng 3 mà chọn Năm → năm chứa tháng 3.
                update(picked, PeriodUtils.of(picked, anchorForSwitch()));
            }
            return true;
        });
        menu.show();
    }

    /** Khi đổi loại kỳ: nếu kỳ đang xem chứa hôm nay thì neo vào hôm nay, nếu không neo vào đầu kỳ. */
    private long anchorForSwitch() {
        long now = System.currentTimeMillis();
        return range.contains(now) ? now : range.from;
    }

    private void showRangePicker() {
        if (fragmentManager == null || fragmentManager.findFragmentByTag(PICKER_TAG) != null) return;
        TimeZone tz = TimeZone.getDefault();
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.stats_pick_range)
                .setSelection(new Pair<>(PeriodUtils.localDateToUtc(range.from, tz),
                                         PeriodUtils.localDateToUtc(range.to, tz)))
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null || sel.first == null || sel.second == null) return;
            // Picker trả 00:00 UTC → đổi sang ngày lịch địa phương trước khi tính khoảng.
            long a = PeriodUtils.utcDateToLocal(sel.first, tz);
            long b = PeriodUtils.utcDateToLocal(sel.second, tz);
            update(PeriodType.CUSTOM, PeriodUtils.custom(a, b, tz));
        });
        picker.show(fragmentManager, PICKER_TAG);
    }
}
