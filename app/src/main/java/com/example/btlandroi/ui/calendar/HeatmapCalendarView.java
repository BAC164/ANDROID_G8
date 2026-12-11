package com.example.btlandroi.ui.calendar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.example.btlandroi.R;
import com.example.btlandroi.util.HeatScale;
import com.google.android.material.color.MaterialColors;

import java.util.Calendar;

/**
 * Lịch một tháng tô màu theo số tiền chi mỗi ngày (đậm = chi nhiều). Tuần bắt đầu thứ Hai.
 * Chạm một ngày gọi {@link OnDayClickListener}. Bên dưới vẽ chú thích "Ít ▢▢▢▢▢ Nhiều".
 */
public class HeatmapCalendarView extends View {

    public interface OnDayClickListener { void onDayClick(int day); }

    /** Màu cam đậm dần cho mức 1..4 (mức 0 dùng màu nền ô của theme). */
    private static final int[] HEAT = {0, 0xFFFFE0B2, 0xFFFFB74D, 0xFFF57C00, 0xFFBF360C};

    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int year, month;                 // month 1..12
    private int daysInMonth, firstOffset;    // firstOffset: số ô trống trước ngày 1 (thứ Hai = 0)
    private int[] levels = new int[31];
    private int selectedDay = 0, today = 0;
    private String[] weekdays;
    private String legendLess, legendMore;
    @Nullable private OnDayClickListener listener;

    private float cell, gap, headerH, legendH, radius;
    private final int emptyColor, onSurface, onSurfaceVariant, primary;

    public HeatmapCalendarView(Context c) { this(c, null); }

    public HeatmapCalendarView(Context c, @Nullable AttributeSet attrs) {
        super(c, attrs);
        emptyColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHighest, Color.LTGRAY);
        onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.BLACK);
        onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.DKGRAY);
        primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, Color.BLUE);
        weekdays = c.getResources().getStringArray(R.array.calendar_weekdays);
        legendLess = c.getString(R.string.calendar_less);
        legendMore = c.getString(R.string.calendar_more);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sp(14));
        headPaint.setTextAlign(Paint.Align.CENTER);
        headPaint.setTextSize(sp(12));
        headPaint.setColor(onSurfaceVariant);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(2));
        gap = dp(4);
        radius = dp(8);
        headerH = dp(24);
        legendH = dp(36);
        Calendar now = Calendar.getInstance();
        setMonth(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1);
    }

    public void setOnDayClickListener(@Nullable OnDayClickListener l) { listener = l; }

    public void setMonth(int year, int month) {
        this.year = year;
        this.month = month;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, 1);
        daysInMonth = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        firstOffset = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;     // CN=1 → 6, T2=2 → 0
        Calendar now = Calendar.getInstance();
        today = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) + 1 == month
                ? now.get(Calendar.DAY_OF_MONTH) : 0;
        levels = new int[daysInMonth];
        selectedDay = 0;
        requestLayout();
        invalidate();
    }

    /** Số tiền chi của từng ngày: values[0] = ngày 1. */
    public void setExpenses(@NonNull long[] values) {
        levels = HeatScale.levels(values);
        invalidate();
    }

    public void setSelectedDay(int day) {
        selectedDay = day;
        invalidate();
    }

    private int rows() { return (firstOffset + daysInMonth + 6) / 7; }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        cell = (w - getPaddingLeft() - getPaddingRight() - gap * 6) / 7f;
        int h = (int) (getPaddingTop() + headerH + rows() * (cell + gap) + legendH + getPaddingBottom());
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float left = getPaddingLeft(), top = getPaddingTop();
        for (int i = 0; i < 7; i++) {
            canvas.drawText(weekdays[i], left + i * (cell + gap) + cell / 2, top + headerH * 0.7f, headPaint);
        }
        float textOffset = (textPaint.descent() + textPaint.ascent()) / 2;
        for (int day = 1; day <= daysInMonth; day++) {
            int pos = firstOffset + day - 1;
            float x = left + (pos % 7) * (cell + gap);
            float y = top + headerH + (pos / 7) * (cell + gap);
            rect.set(x, y, x + cell, y + cell);
            int level = day - 1 < levels.length ? levels[day - 1] : 0;
            int fill = level == 0 ? emptyColor : HEAT[level];
            cellPaint.setColor(fill);
            canvas.drawRoundRect(rect, radius, radius, cellPaint);
            if (day == selectedDay || day == today) {
                strokePaint.setColor(day == selectedDay ? onSurface : primary);
                rect.inset(dp(1), dp(1));
                canvas.drawRoundRect(rect, radius, radius, strokePaint);
            }
            textPaint.setColor(level >= 3 ? Color.WHITE : level == 0 ? onSurfaceVariant : 0xDE000000);
            textPaint.setFakeBoldText(day == today);
            canvas.drawText(String.valueOf(day), x + cell / 2, y + cell / 2 - textOffset, textPaint);
        }
        // Chú thích: Ít ▢▢▢▢▢ Nhiều (căn phải)
        float sq = dp(14), sgap = dp(4);
        float ly = top + headerH + rows() * (cell + gap) + dp(12);
        headPaint.setTextAlign(Paint.Align.RIGHT);
        float right = getWidth() - getPaddingRight();
        float moreW = headPaint.measureText(legendMore);
        canvas.drawText(legendMore, right, ly + sq * 0.8f, headPaint);
        float x = right - moreW - sgap - HeatScale.LEVELS * (sq + sgap);
        canvas.drawText(legendLess, x - sgap, ly + sq * 0.8f, headPaint);
        headPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < HeatScale.LEVELS; i++) {
            cellPaint.setColor(i == 0 ? emptyColor : HEAT[i]);
            rect.set(x, ly, x + sq, ly + sq);
            canvas.drawRoundRect(rect, dp(3), dp(3), cellPaint);
            x += sq + sgap;
        }
    }

    @Override
    public boolean onTouchEvent(@NonNull MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        int day = dayAt(e.getX(), e.getY());
        if (day > 0) {
            setSelectedDay(day);
            performClick();
            if (listener != null) listener.onDayClick(day);
        }
        return true;
    }

    @Override
    public boolean performClick() { return super.performClick(); }

    /** Ngày ở tọa độ (x, y), 0 nếu không trúng ô nào. */
    int dayAt(float x, float y) {
        float gx = x - getPaddingLeft(), gy = y - getPaddingTop() - headerH;
        if (gx < 0 || gy < 0) return 0;
        int col = (int) (gx / (cell + gap)), row = (int) (gy / (cell + gap));
        if (col > 6 || row >= rows()) return 0;
        int day = row * 7 + col - firstOffset + 1;
        return day >= 1 && day <= daysInMonth ? day : 0;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    /** Màu nền mức 0 trộn nhẹ để vẫn thấy ô ở chế độ tối. */
    static int blend(int a, int b, float t) { return ColorUtils.blendARGB(a, b, t); }
}
