package com.example.btlandroi.ui.transaction;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.databinding.FragmentTransactionListBinding;
import com.google.android.material.snackbar.BaseTransientBottomBar;
import com.example.btlandroi.util.Constants;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Tab "Giao dịch" (T1.8, T1.10). Chủ sở hữu: TV1.
 *
 * - Danh sách nhóm theo ngày, kèm tổng thu/chi từng ngày; chọn kỳ bằng PeriodSelectorView của TV3.
 * - Bấm một giao dịch để sửa, nút "Thêm" để thêm mới.
 * - Vuốt sang trái/phải để xóa, Snackbar "Hoàn tác" chèn lại đúng bản ghi.
 */
public class TransactionListFragment extends Fragment {

    private FragmentTransactionListBinding binding;
    private TransactionViewModel vm;
    private TransactionAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransactionListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(TransactionViewModel.class);

        // --- Chọn kỳ
        binding.periodSelector.setFragmentManager(getChildFragmentManager());
        binding.periodSelector.setOnPeriodChangeListener(vm::setPeriod);
        vm.getPeriod().observe(getViewLifecycleOwner(),
                p -> binding.periodSelector.setState(p.type, p.range));

        // --- Danh sách
        adapter = new TransactionAdapter();
        adapter.setGroupByDay(true);
        adapter.setOnItemClickListener(d -> {
            if (d.categoryIsSystem) {
                // Chuyển khoản gồm 2 giao dịch ghép đôi: sửa/xóa một nửa sẽ làm lệch số dư hai ví,
                // nên chỉ cho xóa CẢ CẶP (sau khi xác nhận).
                if (d.transaction.transferId > 0) {
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.transaction_transfer_delete_title)
                            .setMessage(R.string.transaction_transfer_delete_message)
                            .setPositiveButton(R.string.common_delete, (dlg, w) ->
                                    vm.deleteTransfer(d.transaction.transferId, n -> { }))
                            .setNegativeButton(R.string.common_cancel, null)
                            .show();
                } else {
                    Snackbar.make(binding.getRoot(), R.string.transaction_transfer_locked,
                            Snackbar.LENGTH_SHORT).show();
                }
                return;
            }
            TransactionEditFragment.open(NavHostFragment.findNavController(this), d.transaction.id);
        });
        binding.recycler.setAdapter(adapter);
        new ItemTouchHelper(new SwipeToDelete()).attachToRecyclerView(binding.recycler);

        vm.shown.observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            int n = list == null ? 0 : list.size();
            List<TransactionDetail> all = vm.transactions.getValue();
            int total = all == null ? 0 : all.size();
            binding.tvCount.setText(vm.currentFilter().isActive()
                    ? getString(R.string.filter_active_format, n, total)
                    : getString(R.string.transaction_count, n));
            binding.tvEmpty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        });

        // --- Tìm kiếm và lọc
        binding.etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                vm.setFilter(vm.currentFilter().withQuery(s.toString()));
            }
        });
        binding.btnFilter.setOnClickListener(v -> showFilterDialog());
        updateFilterButton();

        // --- Thêm mới
        binding.fabAdd.setOnClickListener(v ->
                TransactionEditFragment.open(NavHostFragment.findNavController(this), 0));
        // Thu gọn nút khi cuộn xuống để đỡ che danh sách.
        binding.recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 0) binding.fabAdd.shrink();
                else if (dy < 0) binding.fabAdd.extend();
            }
        });
    }

    private void updateFilterButton() {
        boolean on = vm.currentFilter().hasOptions();
        binding.btnFilter.setText(on ? getString(R.string.filter_button) + " •" : getString(R.string.filter_button));
    }

    private void showFilterDialog() {
        vm.loadFilterOptions((cats, wallets) -> {
            if (binding == null) return;
            com.example.btlandroi.databinding.DialogFilterBinding d =
                    com.example.btlandroi.databinding.DialogFilterBinding.inflate(getLayoutInflater());
            TransactionFilter cur = vm.currentFilter();
            int[] type = {cur.type};
            long[] catId = {cur.categoryId};
            long[] walletId = {cur.walletId};

            d.toggleType.check(type[0] == Constants.TYPE_INCOME ? R.id.btnIncome
                    : type[0] == Constants.TYPE_EXPENSE ? R.id.btnExpense : R.id.btnAll);
            d.toggleType.addOnButtonCheckedListener((g, id, checked) -> {
                if (!checked) return;
                type[0] = id == R.id.btnIncome ? Constants.TYPE_INCOME
                        : id == R.id.btnExpense ? Constants.TYPE_EXPENSE : TransactionFilter.ANY_TYPE;
            });

            String[] cNames = new String[cats.size() + 1];
            cNames[0] = getString(R.string.filter_category_all);
            String cCur = cNames[0];
            for (int i = 0; i < cats.size(); i++) {
                cNames[i + 1] = cats.get(i).name;
                if (cats.get(i).id == catId[0]) cCur = cNames[i + 1];
            }
            d.actCategory.setAdapter(new android.widget.ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, cNames));
            d.actCategory.setText(cCur, false);
            d.actCategory.setOnItemClickListener((p, v, pos, id) -> catId[0] = pos == 0 ? 0 : cats.get(pos - 1).id);

            String[] wNames = new String[wallets.size() + 1];
            wNames[0] = getString(R.string.filter_wallet_all);
            String wCur = wNames[0];
            for (int i = 0; i < wallets.size(); i++) {
                wNames[i + 1] = wallets.get(i).name;
                if (wallets.get(i).id == walletId[0]) wCur = wNames[i + 1];
            }
            d.actWallet.setAdapter(new android.widget.ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, wNames));
            d.actWallet.setText(wCur, false);
            d.actWallet.setOnItemClickListener((p, v, pos, id) -> walletId[0] = pos == 0 ? 0 : wallets.get(pos - 1).id);

            new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.filter_title)
                    .setView(d.getRoot())
                    .setPositiveButton(R.string.filter_apply, (dlg, w) -> {
                        vm.setFilter(vm.currentFilter().withOptions(type[0], catId[0], walletId[0]));
                        updateFilterButton();
                    })
                    .setNeutralButton(R.string.filter_clear, (dlg, w) -> {
                        vm.setFilter(vm.currentFilter().withOptions(TransactionFilter.ANY_TYPE, 0, 0));
                        updateFilterButton();
                    })
                    .setNegativeButton(R.string.common_cancel, null)
                    .show();
        });
    }

    // ------------------------------------------------------------------ Xóa và hoàn tác (T1.10)

    private void deleteWithUndo(@NonNull TransactionDetail d) {
        vm.delete(d.transaction);
        Snackbar.make(binding.getRoot(), R.string.transaction_deleted, Snackbar.LENGTH_LONG)
                .setAnchorView(binding.fabAdd)
                .setAction(R.string.transaction_undo, v -> vm.undoDelete())
                .addCallback(new BaseTransientBottomBar.BaseCallback<Snackbar>() {
                    @Override
                    public void onDismissed(Snackbar bar, int event) {
                        // CONSECUTIVE: Snackbar mới (xóa tiếp) thay thế bar này, bản sao đã là của lần xóa mới.
                        if (event != DISMISS_EVENT_ACTION && event != DISMISS_EVENT_CONSECUTIVE) {
                            vm.forgetDeleted();
                        }
                    }
                })
                .show();
    }

    /** Vuốt ngang để xóa; dòng tiêu đề ngày không vuốt được. Vẽ nền đỏ + icon thùng rác khi vuốt. */
    private class SwipeToDelete extends ItemTouchHelper.SimpleCallback {
        private final Paint paint = new Paint();
        private final Drawable icon;

        SwipeToDelete() {
            super(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
            paint.setColor(ContextCompat.getColor(requireContext(), R.color.expense));
            icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_transaction_delete);
            if (icon != null) icon.setTint(0xFFFFFFFF);
        }

        @Override
        public int getSwipeDirs(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
            TransactionDetail d = adapter.getTransactionAt(vh.getBindingAdapterPosition());
            return d == null || d.categoryIsSystem ? 0 : super.getSwipeDirs(rv, vh);
        }

        @Override
        public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder a,
                              @NonNull RecyclerView.ViewHolder b) {
            return false;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
            TransactionDetail d = adapter.getTransactionAt(vh.getBindingAdapterPosition());
            if (d != null) deleteWithUndo(d);
        }

        @Override
        public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv,
                                @NonNull RecyclerView.ViewHolder vh, float dX, float dY,
                                int actionState, boolean active) {
            View item = vh.itemView;
            if (dX != 0) {
                float left = dX > 0 ? item.getLeft() : item.getRight() + dX;
                float right = dX > 0 ? item.getLeft() + dX : item.getRight();
                c.drawRect(left, item.getTop(), right, item.getBottom(), paint);
                if (icon != null) {
                    int size = icon.getIntrinsicWidth();
                    int margin = (item.getHeight() - size) / 2;
                    int top = item.getTop() + margin;
                    int iconLeft = dX > 0 ? item.getLeft() + margin : item.getRight() - margin - size;
                    icon.setBounds(iconLeft, top, iconLeft + size, top + size);
                    icon.draw(c);
                }
            }
            super.onChildDraw(c, rv, vh, dX, dY, actionState, active);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
