package com.example.btlandroi.ui.transaction;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Ô nhập số tiền có dấu chấm phân cách hàng nghìn khi gõ (T1.9). Chủ sở hữu: TV1.
 *
 * Phần xử lý chuỗi là hàm tĩnh thuần Java (AmountInputTest). Watcher tự định dạng lại ô nhập
 * và dùng cờ {@code selfChange} để không rơi vào vòng lặp vô hạn
 * (setText bên trong afterTextChanged lại kích hoạt afterTextChanged).
 *
 * Giới hạn 15 chữ số (tối đa 999.999.999.999.999 đồng) nên không bao giờ tràn kiểu long.
 */
public final class AmountInput {

    public static final int MAX_DIGITS = 15;

    private AmountInput() { }

    /** Chỉ giữ chữ số, bỏ số 0 ở đầu ("0012.000" → "12000"). */
    @NonNull
    public static String digitsOnly(@Nullable CharSequence s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                if (b.length() == 0 && c == '0') continue;
                b.append(c);
            }
        }
        return b.toString();
    }

    /** "1234567" → "1.234.567". Chuỗi rỗng giữ nguyên. */
    @NonNull
    public static String group(@NonNull String digits) {
        StringBuilder b = new StringBuilder(digits.length() + digits.length() / 3);
        int n = digits.length();
        for (int i = 0; i < n; i++) {
            if (i > 0 && (n - i) % 3 == 0) b.append('.');
            b.append(digits.charAt(i));
        }
        return b.toString();
    }

    /** "1.250.000" → 1250000; rỗng → null; quá MAX_DIGITS chữ số → -1 (không hợp lệ). */
    @Nullable
    public static Long parse(@Nullable CharSequence s) {
        String d = digitsOnly(s);
        if (d.isEmpty()) {
            // Người dùng gõ toàn số 0: coi là 0 để báo lỗi "phải lớn hơn 0" thay vì "bắt buộc nhập".
            return s != null && s.toString().indexOf('0') >= 0 ? 0L : null;
        }
        if (d.length() > MAX_DIGITS) return -1L;
        return Long.parseLong(d);
    }

    /** Số tiền → chuỗi hiển thị trong ô nhập (không có ký hiệu ₫). */
    @NonNull
    public static String format(long amount) {
        return amount <= 0 ? "" : group(Long.toString(amount));
    }

    /** Vị trí con trỏ sau khi định dạng: đứng sau đúng {@code digitsBefore} chữ số. */
    static int cursorAfterDigits(@NonNull String formatted, int digitsBefore) {
        if (digitsBefore <= 0) return 0;
        int seen = 0;
        for (int i = 0; i < formatted.length(); i++) {
            if (Character.isDigit(formatted.charAt(i)) && ++seen == digitsBefore) return i + 1;
        }
        return formatted.length();
    }

    /**
     * Cấu hình một ô nhập tiền: bàn phím số, cho phép dấu '.' do Watcher chèn, tự định dạng 1.250.000.
     * (android:inputType="number" trong XML sẽ chặn dấu '.', nên phải gọi hàm này thay vì chỉ gắn Watcher.)
     */
    public static void attach(@NonNull EditText editText) {
        editText.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));
        editText.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        editText.addTextChangedListener(new Watcher(editText));
    }

    /** Gắn vào ô nhập: {@code editText.addTextChangedListener(new AmountInput.Watcher(editText))}. */
    public static final class Watcher implements TextWatcher {
        private final EditText editText;
        private boolean selfChange;
        /** Vị trí dấu chấm vừa bị xóa bằng phím xóa lùi; -1 nếu không có. */
        private int deletedSeparatorAt = -1;

        public Watcher(@NonNull EditText editText) { this.editText = editText; }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            // Xóa lùi đúng vào dấu chấm: nếu không xử lý, định dạng lại sẽ chèn dấu chấm về chỗ cũ
            // và người dùng thấy như phím xóa không có tác dụng.
            deletedSeparatorAt = (!selfChange && count == 1 && after == 0 && start < s.length()
                    && s.charAt(start) == '.') ? start : -1;
        }

        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

        @Override
        public void afterTextChanged(Editable s) {
            if (selfChange) return;
            String raw = s.toString();
            int cursor = editText.getSelectionEnd();
            if (cursor < 0) cursor = raw.length();
            if (deletedSeparatorAt > 0 && deletedSeparatorAt <= raw.length()) {
                // Xóa luôn chữ số đứng trước dấu chấm vừa bị xóa.
                raw = raw.substring(0, deletedSeparatorAt - 1) + raw.substring(deletedSeparatorAt);
                cursor = deletedSeparatorAt - 1;
            }
            deletedSeparatorAt = -1;
            // Số chữ số có nghĩa đứng trước con trỏ (bỏ số 0 ở đầu giống digitsOnly).
            String digitsBeforeCursor = digitsOnly(raw.substring(0, Math.min(cursor, raw.length())));

            String digits = digitsOnly(raw);
            if (digits.length() > MAX_DIGITS) digits = digits.substring(0, MAX_DIGITS);
            String formatted = group(digits);
            if (formatted.contentEquals(s)) return;

            selfChange = true;
            s.replace(0, s.length(), formatted);
            selfChange = false;
            int pos = cursorAfterDigits(formatted, Math.min(digitsBeforeCursor.length(), digits.length()));
            editText.setSelection(Math.min(pos, editText.length()));
        }
    }
}
