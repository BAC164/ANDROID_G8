package com.example.btlandroi.ui.transaction;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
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

        // --- Loại thu/chi
        binding.toggleType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            vm.setType(checkedId == R.id.btnIncome ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE);
        });
        vm.getType().observe(getViewLifecycleOwner(), t -> {
            int want = t == Constants.TYPE_INCOME ? R.id.btnIncome : R.id.btnExpense;
            if (binding.toggleType.getCheckedButtonId() != want) binding.toggleType.check(want);
        });

        // --- Số tiền
        // Cho phép ký tự '.' (do Watcher chèn) nhưng vẫn mở BÀN PHÍM SỐ: setRawInputType chỉ đổi
        // loại bàn phím, không thay KeyListener (android:digits trong XML sẽ ép về bàn phím chữ).
        binding.etAmount.setKeyListener(DigitsKeyListener.getInstance("0123456789."));
        binding.etAmount.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        binding.etAmount.addTextChangedListener(new AmountInput.Watcher(binding.etAmount));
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
        });
        binding.actvWallet.setOnItemClickListener((p, v, pos, rowId) -> {
            vm.setWalletId(wallets.get(pos).id);
            binding.tilWallet.setError(null);
        });

        // --- Ngày giờ
        vm.getDate().observe(getViewLifecycleOwner(), this::renderDate);
        binding.btnDate.setOnClickListener(v -> showDatePicker());
        binding.btnTime.setOnClickListener(v -> showTimePicker());
        reattachPickers();

        // --- Chế độ sửa: điền dữ liệu cũ một lần
        vm.getLoaded().observe(getViewLifecycleOwner(), f -> {
            if (f == null) return;
            binding.etAmount.setText(f.amountText);
            binding.etNote.setText(f.note);
            renderCategory();
            renderWallet();
            vm.consumeLoaded();
        });

        // --- Lưu
        binding.btnSave.setOnClickListener(v -> vm.save(
                text(binding.etAmount.getText()), text(binding.etNote.getText())));
        vm.getNegativeWarning().observe(getViewLifecycleOwner(), projected -> {
            if (projected == null) return;
            vm.consumeNegativeWarning();
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.transaction_negative_title)
                    .setMessage(getString(R.string.transaction_negative_message,
                            com.example.btlandroi.util.CurrencyFormatter.format(-projected)))
                    .setPositiveButton(R.string.transaction_negative_confirm, (dlg, w) -> vm.save(
                            text(binding.etAmount.getText()), text(binding.etNote.getText()), true))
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
