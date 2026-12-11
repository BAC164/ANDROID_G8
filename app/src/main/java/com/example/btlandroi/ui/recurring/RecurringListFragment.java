package com.example.btlandroi.ui.recurring;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.RecurringDetail;
import com.example.btlandroi.databinding.DialogRecurringEditBinding;
import com.example.btlandroi.databinding.FragmentSimpleListBinding;
import com.example.btlandroi.recurring.RecurrenceRules;
import com.example.btlandroi.ui.common.CategoryIcons;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.transaction.AmountInput;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.PeriodUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Màn Giao dịch định kỳ: danh sách, thêm/sửa/xóa, tạm dừng. */
public class RecurringListFragment extends Fragment {

    private FragmentSimpleListBinding binding;
    private RecurringViewModel vm;
    private EntityRowAdapter adapter;
    private List<RecurringDetail> current = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSimpleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(RecurringViewModel.class);
        binding.toolbar.setTitle(R.string.recurring_title);
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());
        binding.tvEmpty.setText(R.string.recurring_empty);
        binding.fabAdd.setContentDescription(getString(R.string.recurring_add));

        adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(id -> {
            for (RecurringDetail d : current) if (d.recurring.id == id) { showEditDialog(d.recurring); return; }
        });

        vm.items.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            TimeZone tz = TimeZone.getDefault();
            for (RecurringDetail d : current) {
                Recurring r = d.recurring;
                String sub = freqLabel(r.frequency) + " · " + d.walletName + " · "
                        + (r.active ? getString(R.string.recurring_next_format,
                                PeriodUtils.formatDateTime(r.nextDue, tz))
                                : getString(R.string.recurring_paused));
                String amount = (r.type == Constants.TYPE_INCOME ? "+" : "-") + CurrencyFormatter.format(r.amount);
                rows.add(new EntityRowAdapter.Row(r.id, d.categoryName, sub, amount,
                        d.categoryColor, d.categoryIcon));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));
    }

    private String freqLabel(int f) {
        return getString(f == Recurring.DAILY ? R.string.recurring_daily
                : f == Recurring.WEEKLY ? R.string.recurring_weekly : R.string.recurring_monthly);
    }

    private void showEditDialog(@Nullable Recurring editing) {
        vm.loadOptions((cats, wallets) -> {
            if (binding == null) return;
            if (cats.isEmpty() || wallets.isEmpty()) { toast(R.string.recurring_error_pick); return; }
            open(editing, cats, wallets);
        });
    }

    private void open(@Nullable Recurring editing, List<Category> allCats, List<Wallet> wallets) {
        DialogRecurringEditBinding d = DialogRecurringEditBinding.inflate(getLayoutInflater());
        TimeZone tz = TimeZone.getDefault();

        int[] type = {editing != null ? editing.type : Constants.TYPE_EXPENSE};
        long[] catId = {editing != null ? editing.categoryId : 0};
        long[] walletId = {editing != null ? editing.walletId : wallets.get(0).id};
        int[] freq = {editing != null ? editing.frequency : Recurring.MONTHLY};
        long[] due = {editing != null ? editing.nextDue : System.currentTimeMillis()};

        // --- Loại thu/chi và danh mục theo loại
        List<Category> cats = new ArrayList<>();
        Runnable reloadCats = () -> {
            cats.clear();
            for (Category c : allCats) if (c.type == type[0]) cats.add(c);
            String[] names = new String[cats.size()];
            boolean has = false;
            for (int i = 0; i < names.length; i++) {
                names[i] = cats.get(i).name;
                if (cats.get(i).id == catId[0]) has = true;
            }
            if (!has) catId[0] = cats.isEmpty() ? 0 : cats.get(0).id;
            d.actCategory.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
            String cur = "";
            for (Category c : cats) if (c.id == catId[0]) cur = c.name;
            d.actCategory.setText(cur, false);
        };
        d.toggleType.check(type[0] == Constants.TYPE_INCOME ? R.id.btnIncome : R.id.btnExpense);
        d.toggleType.addOnButtonCheckedListener((g, id, checked) -> {
            if (!checked) return;
            type[0] = id == R.id.btnIncome ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
            reloadCats.run();
        });
        reloadCats.run();
        d.actCategory.setOnItemClickListener((p, v, pos, id) -> catId[0] = cats.get(pos).id);

        // --- Ví
        String[] wNames = new String[wallets.size()];
        String wCur = "";
        for (int i = 0; i < wNames.length; i++) {
            wNames[i] = wallets.get(i).name;
            if (wallets.get(i).id == walletId[0]) wCur = wNames[i];
        }
        d.actWallet.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, wNames));
        d.actWallet.setText(wCur, false);
        AmountInput.Watcher amountWatcher = AmountInput.attach(d.etAmount);
        int[] decimals = {0};
        Runnable applyCurrency = () -> {
            for (Wallet w : wallets) if (w.id == walletId[0]) {
                decimals[0] = w.decimals;
                amountWatcher.setDecimals(w.decimals);
                d.tilAmount.setSuffixText(com.example.btlandroi.util.Currencies.symbol(w.currency));
            }
        };
        applyCurrency.run();
        d.actWallet.setOnItemClickListener((p, v, pos, id) -> {
            walletId[0] = wallets.get(pos).id;
            applyCurrency.run();
        });

        // --- Tần suất
        int[] fIds = {Recurring.DAILY, Recurring.WEEKLY, Recurring.MONTHLY};
        String[] fNames = new String[fIds.length];
        for (int i = 0; i < fIds.length; i++) fNames[i] = freqLabel(fIds[i]);
        d.actFrequency.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, fNames));
        d.actFrequency.setText(fNames[freq[0]], false);
        d.actFrequency.setOnItemClickListener((p, v, pos, id) -> freq[0] = fIds[pos]);

        // --- Ngày
        Runnable showDate = () -> d.etDate.setText(PeriodUtils.formatDateTime(due[0], tz));
        showDate.run();
        d.etDate.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.recurring_next_date)
                    .setSelection(utcMidnightOf(due[0], tz)).build();
            picker.addOnPositiveButtonClickListener(sel -> {
                due[0] = combine(sel, due[0], tz);
                showDate.run();
            });
            picker.show(getChildFragmentManager(), "recurring_date");
        });

        if (editing != null) {
            AmountInput.setAmount(d.etAmount, editing.amount, decimals[0]);
            d.etNote.setText(editing.note);
        }

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.recurring_add : R.string.recurring_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null);
        if (editing != null) {
            b.setNeutralButton(R.string.recurring_more, null);
        }
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(x -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Long amount = AmountInput.parse(d.etAmount.getText(), decimals[0]);
                if (amount == null || amount <= 0) {
                    d.tilAmount.setError(getString(amount != null && amount == AmountInput.INVALID
                            ? R.string.calc_error_invalid : R.string.recurring_error_amount));
                    return;
                }
                Recurring r = new Recurring();
                if (editing != null) { r.id = editing.id; r.active = editing.active; }
                r.amount = amount;
                r.type = type[0];
                r.categoryId = catId[0];
                r.walletId = walletId[0];
                String note = d.etNote.getText() == null ? "" : d.etNote.getText().toString().trim();
                r.note = note.isEmpty() ? null : note;
                r.frequency = freq[0];
                r.nextDue = due[0];
                r.anchorDay = RecurrenceRules.dayOfMonth(due[0], tz);
                vm.save(r, err -> {
                    if (err == 0) {
                        dialog.dismiss();
                        toast(R.string.recurring_saved);
                    } else {
                        d.tilAmount.setError(err == R.string.recurring_error_amount ? getString(err) : null);
                        if (err != R.string.recurring_error_amount) toast(err);
                    }
                });
            });
            if (editing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    dialog.dismiss();
                    confirmDeleteOrPause(editing);
                });
            }
        });
        dialog.show();
    }

    /** Chọn Xóa hoặc Tạm dừng/Tiếp tục cho một quy tắc có sẵn. */
    private void confirmDeleteOrPause(@NonNull Recurring r) {
        String[] items = {getString(r.active ? R.string.recurring_pause : R.string.recurring_resume),
                getString(R.string.common_delete)};
        new MaterialAlertDialogBuilder(requireContext())
                .setItems(items, (dlg, which) -> {
                    if (which == 0) {
                        vm.setActive(r, !r.active);
                    } else {
                        vm.delete(r, () -> toast(R.string.recurring_deleted));
                    }
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    // ------------------------------------------------------------------ Ngày giờ

    /** MaterialDatePicker dùng UTC: đổi ngày địa phương của millis thành 00:00 UTC cùng ngày. */
    static long utcMidnightOf(long millis, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(millis);
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        u.clear();
        u.set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        return u.getTimeInMillis();
    }

    /** Lấy ngày từ lựa chọn UTC của picker, giữ giờ phút của {@code oldMillis}. */
    static long combine(long utcDay, long oldMillis, TimeZone tz) {
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        u.setTimeInMillis(utcDay);
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(oldMillis);
        c.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH));
        return c.getTimeInMillis();
    }

    private void toast(int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
