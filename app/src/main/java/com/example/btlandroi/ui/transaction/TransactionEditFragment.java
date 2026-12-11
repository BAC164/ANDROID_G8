package com.example.btlandroi.ui.transaction;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.databinding.FragmentTransactionEditBinding;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Form thêm/sửa giao dịch (T1.9). Chủ sở hữu: TV1.
 *
 * Mở bằng {@link #open(NavController, long)} từ bất kỳ màn hình nào (id = 0 là thêm mới).
 * Lỗi nhập liệu hiện ngay tại ô sai; lưu xong tự quay lại màn trước.
 */
public class TransactionEditFragment extends Fragment {

    private static final String TAG_DATE = "tx_date_picker";
    private static final String TAG_TIME = "tx_time_picker";

    private FragmentTransactionEditBinding binding;
    private TransactionEditViewModel vm;
    private List<Category> categories = Collections.emptyList();
    private List<Wallet> wallets = Collections.emptyList();
    private AmountInput.Watcher amountWatcher;

    /** Điểm vào duy nhất cho mọi màn hình (TV3 dùng ở Tổng quan và Tìm kiếm). id = 0: thêm mới. */
    public static void open(@NonNull NavController nav, long transactionId) {
        Bundle args = new Bundle();
        args.putLong(Constants.ARG_TRANSACTION_ID, transactionId);
        nav.navigate(R.id.action_global_transactionEdit, args);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransactionEditBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(TransactionEditViewModel.class);
        long id = getArguments() == null ? 0 : getArguments().getLong(Constants.ARG_TRANSACTION_ID, 0);
        vm.start(id);

        binding.toolbar.setTitle(vm.isEditMode() ? R.string.transaction_title_edit : R.string.transaction_title_add);
        binding.toolbar.setNavigationOnClickListener(v -> navigateUp());
        binding.toolbar.inflateMenu(R.menu.menu_transaction_edit);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_save_template) {
                askTemplateName();
                return true;
            }
            return false;
        });

        // --- Thẻ: gợi ý các thẻ dùng gần đây, chạm để thêm
        vm.getRecentTags().observe(getViewLifecycleOwner(), this::renderTagSuggestions);

        // --- Loại thu/chi
        binding.toggleType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            vm.setType(checkedId == R.id.btnIncome ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE);
        });
        vm.getType().observe(getViewLifecycleOwner(), t -> {
            int want = t == Constants.TYPE_INCOME ? R.id.btnIncome : R.id.btnExpense;
            if (binding.toggleType.getCheckedButtonId() != want) binding.toggleType.check(want);
        });

        // --- Số tiền: máy tính (50k+35k, 1,5tr), hàng phím tắt và kết quả tạm tính dưới ô
        amountWatcher = AmountInput.attach(binding.etAmount);
        AmountInput.showPreview(binding.tilAmount, amountWatcher, getString(R.string.calc_hint));
        binding.tilAmount.setHelperText(getString(R.string.calc_hint));
        setupCalcKeys();
        binding.etAmount.addTextChangedListener(clearErrorOnEdit(binding.tilAmount));
        binding.etNote.addTextChangedListener(clearErrorOnEdit(binding.tilNote));

        // --- Danh mục, ví
        vm.categories.observe(getViewLifecycleOwner(), list -> {
            categories = list == null ? Collections.emptyList() : list;
            List<String> names = new ArrayList<>();
            for (Category c : categories) names.add(c.name);
            binding.actvCategory.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, names));
            renderCategory();
            binding.tilCategory.setHelperText(categories.isEmpty() ? getString(R.string.transaction_no_category) : null);
        });
        binding.actvCategory.setOnItemClickListener((p, v, pos, rowId) -> {
            vm.setCategoryId(categories.get(pos).id);
            binding.tilCategory.setError(null);
        });

        vm.wallets.observe(getViewLifecycleOwner(), list -> {
            wallets = list == null ? Collections.emptyList() : list;
            List<String> names = new ArrayList<>();
            for (Wallet w : wallets) names.add(w.name);
            binding.actvWallet.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, names));
            // Thêm mới: chọn sẵn ví đầu tiên = ví dùng nhiều nhất, cho nhanh.
            if (!vm.isEditMode() && vm.getWalletId() == null && !wallets.isEmpty()) {
                vm.setWalletId(wallets.get(0).id);
            }
            renderWallet();
            binding.tilWallet.setHelperText(wallets.isEmpty() ? getString(R.string.transaction_no_wallet) : null);
            applyCurrency();
        });
        binding.actvWallet.setOnItemClickListener((p, v, pos, rowId) -> {
            vm.setWalletId(wallets.get(pos).id);
            binding.tilWallet.setError(null);
            applyCurrency();
        });
        android.text.TextWatcher rateHint = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) { updateRateHelper(); }
        };
        binding.etRate.addTextChangedListener(rateHint);
        binding.etAmount.addTextChangedListener(rateHint);

        // --- Ngày giờ
        vm.getDate().observe(getViewLifecycleOwner(), this::renderDate);
        binding.btnDate.setOnClickListener(v -> showDatePicker());
        binding.btnTime.setOnClickListener(v -> showTimePicker());
        reattachPickers();

        // --- Chế độ sửa: điền dữ liệu cũ một lần
        vm.getLoaded().observe(getViewLifecycleOwner(), f -> {
            if (f == null) return;
            pendingAmount = f.amountMinor;
            pendingAmountVnd = f.amountVnd;
            applyCurrency();
            binding.etNote.setText(f.note);
            binding.etTags.setText(f.tags == null ? "" : f.tags + " ");
            renderCategory();
            renderWallet();
            vm.consumeLoaded();
        });

        // --- Lưu
        binding.btnSave.setOnClickListener(v -> {
            if (!prepareCurrency(true)) return;
            vm.setTagsText(text(binding.etTags.getText()));
            vm.save(text(binding.etAmount.getText()), text(binding.etNote.getText()));
        });
        vm.getNegativeWarning().observe(getViewLifecycleOwner(), projected -> {
            if (projected == null) return;
            vm.consumeNegativeWarning();
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.transaction_negative_title)
                    .setMessage(getString(R.string.transaction_negative_message,
                            com.example.btlandroi.util.CurrencyFormatter.format(-projected,
                                    selectedWallet() == null ? null : selectedWallet().currency)))
                    .setPositiveButton(R.string.transaction_negative_confirm, (dlg, w) -> {
                        if (!prepareCurrency(true)) return;
                        vm.setTagsText(text(binding.etTags.getText()));
                        vm.save(text(binding.etAmount.getText()), text(binding.etNote.getText()), true);
                    })
                    .setNegativeButton(R.string.common_cancel, null)
                    .show();
        });
        vm.getErrors().observe(getViewLifecycleOwner(), this::renderErrors);
        vm.getStatus().observe(getViewLifecycleOwner(), this::renderStatus);
    }

    // ------------------------------------------------------------------ Hiển thị

    private void renderCategory() {
        Long id = vm.getCategoryId();
        String name = "";
        for (Category c : categories) if (id != null && c.id == id) name = c.name;
        binding.actvCategory.setText(name, false);
    }

    // ------------------------------------------------------------------ Loại tiền (v4)

    /** Chế độ sửa: số tiền cũ chờ biết ví (để định dạng đúng số chữ số lẻ); -1 = không chờ. */
    private long pendingAmount = -1, pendingAmountVnd;

    @Nullable
    private Wallet selectedWallet() {
        Long id = vm.getWalletId();
        if (id == null) return null;
        for (Wallet w : wallets) if (w.id == id) return w;
        return null;
    }

    /** Theo ví đang chọn: số chữ số lẻ, ký hiệu tiền, ô tỷ giá (chỉ ví ngoại tệ). */
    private void applyCurrency() {
        if (binding == null || amountWatcher == null) return;
        Wallet w = selectedWallet();
        if (w == null) return;
        boolean foreign = !com.example.btlandroi.util.Currencies.isVnd(w.currency);
        amountWatcher.setDecimals(w.decimals);
        binding.tilAmount.setSuffixText(com.example.btlandroi.util.Currencies.symbol(w.currency));
        binding.tilRate.setVisibility(foreign ? View.VISIBLE : View.GONE);
        binding.tilRate.setPrefixText("1 " + w.currency + " =");
        if (pendingAmount >= 0) {
            AmountInput.setAmount(binding.etAmount, pendingAmount, w.decimals);
            if (foreign) {
                binding.etRate.setText(com.example.btlandroi.util.Currencies.formatRate(
                        com.example.btlandroi.util.Currencies.impliedRate(pendingAmount, pendingAmountVnd, w.decimals)));
            }
            pendingAmount = -1;
            vm.rateWalletId = w.id;
        } else if (vm.rateWalletId != w.id && !(vm.isEditMode() && vm.rateWalletId == -1)) {
            vm.rateWalletId = w.id;
            if (foreign) binding.etRate.setText(com.example.btlandroi.util.Currencies.formatRate(w.rateToVnd));
        }
        updateRateHelper();
    }

    /** "≈ 262.500 ₫" dưới ô tỷ giá. */
    private void updateRateHelper() {
        if (binding == null || binding.tilRate.getVisibility() != View.VISIBLE) return;
        Wallet w = selectedWallet();
        if (w == null) return;
        double rate = com.example.btlandroi.util.Currencies.parseRate(binding.etRate.getText());
        Long amount = AmountInput.parse(binding.etAmount.getText(), w.decimals);
        binding.tilRate.setError(null);
        binding.tilRate.setHelperText(rate > 0 && amount != null && amount > 0
                ? getString(R.string.transaction_rate_preview, com.example.btlandroi.util.CurrencyFormatter.format(
                        com.example.btlandroi.util.Currencies.toVnd(amount, w.decimals, rate)))
                : getString(R.string.transaction_rate_helper));
    }

    /** Chuyển số chữ số lẻ và tỷ giá cho ViewModel; tỷ giá sai thì báo lỗi và trả false. */
    private boolean prepareCurrency(boolean requireRate) {
        Wallet w = selectedWallet();
        int dec = w == null ? 0 : w.decimals;
        double rate = 0;
        if (w != null && !com.example.btlandroi.util.Currencies.isVnd(w.currency)) {
            rate = com.example.btlandroi.util.Currencies.parseRate(binding.etRate.getText());
            if (rate <= 0) {
                if (requireRate) {
                    binding.tilRate.setError(getString(R.string.wallet_error_rate));
                    return false;
                }
                rate = 0;
            }
        }
        vm.setCurrencyInput(dec, rate);
        return true;
    }

    private void renderWallet() {
        Long id = vm.getWalletId();
        String name = "";
        for (Wallet w : wallets) if (id != null && w.id == id) name = w.name;
        binding.actvWallet.setText(name, false);
    }

    private void renderDate(@Nullable Long millis) {
        if (millis == null) return;
        Calendar c = Calendar.getInstance(TimeZone.getDefault(), Locale.ROOT);
        c.setTimeInMillis(millis);
        binding.btnDate.setText(String.format(Locale.ROOT, "%02d/%02d/%d",
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)));
        binding.btnTime.setText(String.format(Locale.ROOT, "%02d:%02d",
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
    }

    private void renderErrors(@Nullable TransactionForm.Result r) {
        if (r == null) return;
        setError(binding.tilAmount, r.amount == null ? 0
                : r.amount == TransactionForm.Error.REQUIRED ? R.string.transaction_error_amount_required
                : r.amount == TransactionForm.Error.TOO_LARGE ? R.string.transaction_error_amount_too_large
                : r.amount == TransactionForm.Error.INVALID ? R.string.calc_error_invalid
                : R.string.transaction_error_amount_positive);
        setError(binding.tilCategory, r.category == null ? 0 : R.string.transaction_error_category_required);
        setError(binding.tilWallet, r.wallet == null ? 0 : R.string.transaction_error_wallet_required);
        setError(binding.tilNote, r.note == null ? 0 : R.string.transaction_error_note_too_long);
        if (r.date != null) {
            Snackbar.make(binding.getRoot(), R.string.transaction_error_date_required, Snackbar.LENGTH_SHORT).show();
        }
        // Đưa con trỏ tới ô sai đầu tiên.
        if (r.amount != null) binding.etAmount.requestFocus();
    }

    private static void setError(TextInputLayout til, int res) {
        til.setError(res == 0 ? null : til.getContext().getString(res));
    }

    private void renderStatus(TransactionEditViewModel.Status s) {
        boolean busy = s == TransactionEditViewModel.Status.LOADING
                || s == TransactionEditViewModel.Status.SAVING;
        binding.btnSave.setEnabled(!busy && s != TransactionEditViewModel.Status.NOT_FOUND);
        binding.btnSave.setText(s == TransactionEditViewModel.Status.SAVING
                ? R.string.transaction_saving : R.string.transaction_save);
        if (s == TransactionEditViewModel.Status.SAVED) {
            navigateUp();
        } else if (s == TransactionEditViewModel.Status.NOT_FOUND) {
            Snackbar.make(binding.getRoot(), R.string.transaction_not_found, Snackbar.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------ Chọn ngày, giờ

    private void showDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(TAG_DATE) != null) return;
        Long cur = vm.getDate().getValue();
        TimeZone tz = TimeZone.getDefault();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.transaction_pick_date)
                .setSelection(PeriodUtils.localDateToUtc(cur == null ? System.currentTimeMillis() : cur, tz))
                .build();
        picker.show(getChildFragmentManager(), TAG_DATE);
        attachDateListener(picker);
    }

    private void showTimePicker() {
        if (getChildFragmentManager().findFragmentByTag(TAG_TIME) != null) return;
        Calendar c = Calendar.getInstance(TimeZone.getDefault(), Locale.ROOT);
        Long cur = vm.getDate().getValue();
        c.setTimeInMillis(cur == null ? System.currentTimeMillis() : cur);
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(c.get(Calendar.HOUR_OF_DAY))
                .setMinute(c.get(Calendar.MINUTE))
                .setTitleText(R.string.transaction_pick_time)
                .build();
        picker.show(getChildFragmentManager(), TAG_TIME);
        attachTimeListener(picker);
    }

    /** Sau khi xoay màn hình, picker được hệ thống mở lại nhưng mất listener: gắn lại ở đây. */
    @SuppressWarnings("unchecked")
    private void reattachPickers() {
        Fragment d = getChildFragmentManager().findFragmentByTag(TAG_DATE);
        if (d instanceof MaterialDatePicker) attachDateListener((MaterialDatePicker<Long>) d);
        Fragment t = getChildFragmentManager().findFragmentByTag(TAG_TIME);
        if (t instanceof MaterialTimePicker) attachTimeListener((MaterialTimePicker) t);
    }

    private void attachDateListener(MaterialDatePicker<Long> picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(utcMidnight -> {
            if (utcMidnight == null) return;
            TimeZone tz = TimeZone.getDefault();
            // Đổi ngày nhưng GIỮ giờ phút đang chọn.
            Calendar day = Calendar.getInstance(tz, Locale.ROOT);
            day.setTimeInMillis(PeriodUtils.utcDateToLocal(utcMidnight, tz));
            Calendar cur = Calendar.getInstance(tz, Locale.ROOT);
            Long v = vm.getDate().getValue();
            cur.setTimeInMillis(v == null ? System.currentTimeMillis() : v);
            cur.set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH));
            vm.setDate(cur.getTimeInMillis());
        });
    }

    private void attachTimeListener(MaterialTimePicker picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(v -> {
            Calendar cur = Calendar.getInstance(TimeZone.getDefault(), Locale.ROOT);
            Long d = vm.getDate().getValue();
            cur.setTimeInMillis(d == null ? System.currentTimeMillis() : d);
            cur.set(Calendar.HOUR_OF_DAY, picker.getHour());
            cur.set(Calendar.MINUTE, picker.getMinute());
            cur.set(Calendar.SECOND, 0);
            cur.set(Calendar.MILLISECOND, 0);
            vm.setDate(cur.getTimeInMillis());
        });
    }

    // ------------------------------------------------------------------ Thẻ, mẫu giao dịch

    private void renderTagSuggestions(@Nullable List<String> tags) {
        binding.chipsTags.removeAllViews();
        boolean any = tags != null && !tags.isEmpty();
        binding.scrollTags.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;
        for (String t : tags) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(requireContext());
            chip.setText("#" + t);
            chip.setOnClickListener(v -> {
                String s = com.example.btlandroi.util.Tags.append(text(binding.etTags.getText()), t);
                binding.etTags.setText(s);
                binding.etTags.setSelection(s.length());
            });
            binding.chipsTags.addView(chip);
        }
    }

    /** Hỏi tên mẫu (mặc định: ghi chú hoặc tên danh mục) rồi lưu nội dung form thành mẫu. */
    private void askTemplateName() {
        amountWatcher.evaluateNow();
        prepareCurrency(false);
        vm.setTagsText(text(binding.etTags.getText()));
        String amount = text(binding.etAmount.getText());
        String note = text(binding.etNote.getText());
        if (!vm.validateForTemplate(amount, note)) return;
        String suggestion = note != null && !note.trim().isEmpty()
                ? note.trim() : binding.actvCategory.getText().toString();
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setText(suggestion);
        input.setSelectAllOnFocus(true);
        input.setSingleLine(true);
        android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.template_save_title)
                .setMessage(R.string.template_save_message)
                .setView(box)
                .setPositiveButton(R.string.common_save, (d, w) -> vm.saveAsTemplate(
                        input.getText().toString(), amount, note, err -> {
                            if (binding == null) return;
                            Snackbar.make(binding.getRoot(), err == 0 ? R.string.template_saved : err,
                                    Snackbar.LENGTH_SHORT).show();
                        }))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    // ------------------------------------------------------------------ Phím tắt máy tính

    /** Mỗi chip chèn một phép tính/hậu tố vào vị trí con trỏ; "=" tính ra kết quả ngay. */
    private void setupCalcKeys() {
        int[] ids = {R.id.keyPlus, R.id.keyMinus, R.id.keyTimes, R.id.keyDivide,
                R.id.keyThousand, R.id.keyK, R.id.keyTr};
        String[] inserts = {"+", "-", "×", "÷", "000", "k", "tr"};
        for (int i = 0; i < ids.length; i++) {
            String ins = inserts[i];
            binding.getRoot().findViewById(ids[i]).setOnClickListener(v -> insertAtCursor(ins));
        }
        binding.keyEquals.setOnClickListener(v -> amountWatcher.evaluateNow());
    }

    private void insertAtCursor(@NonNull String text) {
        android.text.Editable e = binding.etAmount.getText();
        if (e == null) return;
        int start = Math.max(0, binding.etAmount.getSelectionStart());
        int end = Math.max(0, binding.etAmount.getSelectionEnd());
        e.replace(Math.min(start, end), Math.max(start, end), text);
        binding.etAmount.requestFocus();
    }

    // ------------------------------------------------------------------ Tiện ích

    private void navigateUp() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    /** Người dùng sửa ô nào thì ẩn lỗi của ô đó. */
    private static TextWatcher clearErrorOnEdit(TextInputLayout til) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (til.getError() != null) til.setError(null);
            }
        };
    }

    @Nullable
    private static String text(@Nullable CharSequence s) {
        return s == null ? null : s.toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
