package com.example.btlandroi.ui.transaction;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputLayout;

/**
 * Ô nhập số tiền có dấu chấm phân cách hàng nghìn khi gõ (T1.9) và máy tính (50k+35k, 1,5tr).
 * Chủ sở hữu: TV1.
 *
 * Phần xử lý chuỗi là hàm tĩnh thuần Java (AmountInputTest, AmountExpressionTest). Watcher tự định
 * dạng lại ô nhập khi nội dung chỉ là một con số; khi có phép tính hoặc hậu tố thì để nguyên cho
 * người dùng gõ tiếp, và tính ra kết quả khi rời ô (hoặc bấm "=").
 * Cờ {@code selfChange} tránh vòng lặp vô hạn (setText trong afterTextChanged lại gọi afterTextChanged).
 *
 * {@code decimals}: số chữ số thập phân của loại tiền (VND = 0, USD = 2). Số tiền luôn là long theo
 * đơn vị nhỏ nhất (đồng, cent). Giới hạn 15 chữ số nên không bao giờ tràn kiểu long.
 */
public final class AmountInput {

    public static final int MAX_DIGITS = 15;

    /** parse() trả giá trị này khi biểu thức sai cú pháp (ví dụ "5++"). */
    public static final long INVALID = -2L;

    /** Ký tự gõ được: chữ số, dấu tách, phép tính, ngoặc và chữ của hậu tố k/tr/m/ty/b. */
    private static final String ACCEPTED = "0123456789.,+-−*/x×÷:() kKmMtTrRyYbB";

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

    /** Tiền VND: xem {@link #parse(CharSequence, int)}. */
    @Nullable
    public static Long parse(@Nullable CharSequence s) {
        return parse(s, 0);
    }

    /**
     * Số hoặc biểu thức → số tiền theo đơn vị nhỏ nhất.
     * Rỗng → null; ≤ 0 → 0; quá 15 chữ số → -1; sai cú pháp → {@link #INVALID}.
     */
    @Nullable
    public static Long parse(@Nullable CharSequence s, int decimals) {
        AmountExpression.Result r = AmountExpression.eval(s, decimals);
        switch (r.status) {
            case EMPTY: return null;
            case OK: return r.value;
            case NOT_POSITIVE: return 0L;
            case TOO_LARGE: return -1L;
            default: return INVALID;
        }
    }

    /** Số tiền VND → chuỗi hiển thị trong ô nhập (không có ký hiệu ₫). */
    @NonNull
    public static String format(long amount) {
        return format(amount, 0);
    }

    /** 1250 với decimals = 2 → "12,50"; 1250000 với decimals = 0 → "1.250.000"; ≤ 0 → "". */
    @NonNull
    public static String format(long amount, int decimals) {
        if (amount <= 0) return "";
        if (decimals <= 0) return group(Long.toString(amount));
        long factor = pow10(decimals);
        long whole = amount / factor, frac = amount % factor;
        String fracText = String.format(java.util.Locale.ROOT, "%0" + decimals + "d", frac);
        return (whole == 0 ? "0" : group(Long.toString(whole))) + "," + fracText;
    }

    static long pow10(int n) {
        long f = 1;
        for (int i = 0; i < n; i++) f *= 10;
        return f;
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
     * Định dạng lại một con số đang gõ: "1250000" → "1.250.000", với decimals = 2: "1250,5" → "1.250,5".
     * Trả null nếu chuỗi không chỉ là một con số (đang gõ biểu thức): khi đó giữ nguyên.
     */
    @Nullable
    static String reformatPlain(@NonNull String raw, int decimals) {
        if (AmountExpression.isExpression(raw)) return null;
        int comma = raw.indexOf(',');
        if (comma >= 0 && decimals <= 0) return null;          // "1,5" trước khi gõ "tr": để nguyên
        if (comma >= 0 && comma != raw.lastIndexOf(',')) return null;
        String intPart = comma >= 0 ? raw.substring(0, comma) : raw;
        String digits = digitsOnly(intPart);
        if (digits.length() > MAX_DIGITS) digits = digits.substring(0, MAX_DIGITS);
        if (comma < 0) return group(digits);
        String frac = raw.substring(comma + 1).replace(".", "");
        if (frac.length() > decimals) frac = frac.substring(0, decimals);
        return (digits.isEmpty() ? "0" : group(digits)) + "," + frac;
    }

    /** Điền sẵn số tiền vào ô và đặt con trỏ ở CUỐI (để xóa lùi hoặc gõ tiếp được ngay). */
    public static void setAmount(@NonNull EditText editText, long amount, int decimals) {
        String text = format(amount, decimals);
        editText.setText(text);
        editText.setSelection(text.length());
    }

    /** Ô tiền VND. */
    @NonNull
    public static Watcher attach(@NonNull EditText editText) {
        return attach(editText, 0);
    }

    /**
     * Cấu hình một ô nhập tiền: bàn phím điện thoại (có sẵn số, + - * / ( ) , .), tự định dạng,
     * và tính kết quả khi rời ô. Gọi hàm này thay vì đặt android:inputType="number" trong XML
     * (inputType number chặn dấu '.' và các phép tính).
     */
    @NonNull
    public static Watcher attach(@NonNull EditText editText, int decimals) {
        editText.setKeyListener(android.text.method.DigitsKeyListener.getInstance(ACCEPTED));
        editText.setRawInputType(android.text.InputType.TYPE_CLASS_PHONE);
        Watcher w = new Watcher(editText);
        w.setDecimals(decimals);
        editText.addTextChangedListener(w);
        editText.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) w.evaluateNow();
        });
        return w;
    }

    /**
     * Hiện kết quả tạm tính dưới ô ("= 85.000") khi đang gõ biểu thức. Ô đã có helperText cố định
     * thì truyền nó vào {@code defaultHelper} để hiện lại khi không có biểu thức.
     */
    public static void showPreview(@NonNull TextInputLayout til, @NonNull Watcher w,
                                   @Nullable CharSequence defaultHelper) {
        w.preview = (text, result) -> {
            if (result.ok() && !format(result.value, w.decimals).contentEquals(text)) {
                til.setHelperText("= " + format(result.value, w.decimals));
            } else {
                til.setHelperText(defaultHelper);
            }
        };
    }

    interface Preview {
        void show(@NonNull CharSequence text, @NonNull AmountExpression.Result result);
    }

    /** Gắn vào ô nhập: thường dùng qua {@link #attach(EditText, int)}. */
    public static final class Watcher implements TextWatcher {
        private final EditText editText;
        private boolean selfChange;
        private int decimals;
        @Nullable Preview preview;
        /** Vị trí dấu chấm vừa bị xóa bằng phím xóa lùi; -1 nếu không có. */
        private int deletedSeparatorAt = -1;
        /**
         * Người dùng TỰ gõ dấu '.' (ví dụ "1.5" để gõ tiếp "tr"): không định dạng lại nữa, nếu không
         * "1.5" sẽ thành "15". Dấu chấm do Watcher chèn (phân cách nghìn) không bật cờ này.
         */
        private boolean userDot;

        public Watcher(@NonNull EditText editText) { this.editText = editText; }

        public void setDecimals(int decimals) { this.decimals = Math.max(0, decimals); }

        public int getDecimals() { return decimals; }

        /** Thay biểu thức bằng kết quả (khi rời ô hoặc bấm "="). Sai cú pháp thì để nguyên. */
        public void evaluateNow() {
            CharSequence s = editText.getText();
            AmountExpression.Result r = AmountExpression.eval(s, decimals);
            if (!r.ok()) return;
            String text = format(r.value, decimals);
            if (text.contentEquals(s)) return;
            userDot = false;
            editText.setText(text);
            editText.setSelection(text.length());
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            // Xóa lùi đúng vào dấu chấm: nếu không xử lý, định dạng lại sẽ chèn dấu chấm về chỗ cũ
            // và người dùng thấy như phím xóa không có tác dụng.
            deletedSeparatorAt = (!selfChange && count == 1 && after == 0 && start < s.length()
                    && s.charAt(start) == '.' && !userDot && !AmountExpression.isExpression(s)) ? start : -1;
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            if (selfChange) return;
            if (count == 1 && before == 0 && start < s.length() && s.charAt(start) == '.') userDot = true;
        }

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

            if (raw.indexOf('.') < 0) userDot = false;
            String formatted = userDot ? null : reformatPlain(raw, decimals);
            if (formatted != null && !formatted.contentEquals(s)) {
                // Số chữ số đứng trước con trỏ (bỏ số 0 ở đầu giống digitsOnly).
                String before = raw.substring(0, Math.min(cursor, raw.length()));
                int digitsBefore = digitsOnly(before).length();
                boolean afterComma = before.indexOf(',') >= 0;
                selfChange = true;
                s.replace(0, s.length(), formatted);
                selfChange = false;
                int pos = afterComma
                        ? Math.min(formatted.length(), formatted.indexOf(',') + 1 + (before.length() - before.indexOf(',') - 1))
                        : cursorAfterDigits(formatted, digitsBefore);
                editText.setSelection(Math.max(0, Math.min(pos, editText.length())));
            }
            if (preview != null) preview.show(s, AmountExpression.eval(s, decimals));
        }
    }
}
