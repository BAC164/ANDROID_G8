package com.example.btlandroi.ui.category;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.databinding.DialogCategoryEditBinding;
import com.example.btlandroi.databinding.FragmentCategoryListBinding;
import com.example.btlandroi.ui.common.CategoryIcons;
import com.example.btlandroi.ui.common.ColorPalette;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.util.Constants;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn Danh mục (T2.5 – T2.7). Chủ sở hữu: TV2.
 * Tab Chi/Thu, bấm một dòng để sửa hoặc xóa, FAB để thêm. Xóa danh mục còn giao dịch phải chọn
 * danh mục khác để chuyển giao dịch sang (không để lại giao dịch mồ côi).
 */
public class CategoryListFragment extends Fragment {

    private FragmentCategoryListBinding binding;
    private CategoryViewModel vm;
    private EntityRowAdapter adapter;
    private List<Category> current = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCategoryListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(CategoryViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());

        adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(id -> {
            for (Category c : current) if (c.id == id) { showEditDialog(c); return; }
        });

        int tab = vm.getType() == Constants.TYPE_INCOME ? 1 : 0;
        TabLayout.Tab t = binding.tabs.getTabAt(tab);
        if (t != null) t.select();
        binding.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                vm.setType(tab.getPosition() == 1 ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { }
        });

        vm.categories.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            for (Category c : current) {
                rows.add(new EntityRowAdapter.Row(c.id, c.name,
                        c.isDefault ? getString(R.string.category_default_badge) : null, null, c.colorCode,
                        c.iconName));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });

        binding.fabAdd.setOnClickListener(v -> showEditDialog(null));
    }

    private void toast(@androidx.annotation.StringRes int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------ Thêm / sửa (T2.6)

    private void showEditDialog(@Nullable Category editing) {
        DialogCategoryEditBinding d = DialogCategoryEditBinding.inflate(getLayoutInflater());
        int[] color = {editing != null ? editing.colorCode : ColorPalette.first()};
        if (editing != null) d.etName.setText(editing.name);
        ColorPalette.bind(d.colorRow, color[0], c -> color[0] = c);
        String[] icon = {editing != null && editing.iconName != null ? editing.iconName
                : CategoryIcons.DEFAULT_KEY};
        CategoryIcons.bind(d.iconRow, icon[0], k -> icon[0] = k);

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.category_add : R.string.category_edit)
                .setView(d.getRoot())
                .setPositiveButton(R.string.common_save, null)
                .setNegativeButton(R.string.common_cancel, null);
        if (editing != null) b.setNeutralButton(R.string.common_delete, null);
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(x -> {
            // Nút Lưu/Xóa tự xử lý để giữ hộp thoại mở khi tên không hợp lệ.
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Category c = editing != null ? copyOf(editing) : new Category();
                c.name = NameRules.clean(d.etName.getText());
                c.type = editing != null ? editing.type : vm.getType();
                c.colorCode = color[0];
                c.iconName = icon[0];
                if (editing == null) c.isDefault = false;
                vm.save(c, err -> {
                    if (err == 0) {
                        dialog.dismiss();
                        toast(R.string.category_saved);
                    } else {
                        d.tilName.setError(getString(err));
                    }
                });
            });
            if (editing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    dialog.dismiss();
                    confirmDelete(editing);
                });
            }
        });
        dialog.show();
    }

    private static Category copyOf(Category o) {
        Category c = new Category();
        c.id = o.id;
        c.name = o.name;
        c.type = o.type;
        c.iconName = o.iconName;
        c.colorCode = o.colorCode;
        c.isSystem = o.isSystem;
        c.isDefault = o.isDefault;
        return c;
    }

    // ------------------------------------------------------------------ Xóa (T2.7)

    private void confirmDelete(@NonNull Category c) {
        vm.countTransactions(c.id, n -> {
            if (binding == null) return;
            if (n == 0) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.category_delete_title, c.name))
                        .setMessage(R.string.category_delete_plain)
                        .setPositiveButton(R.string.common_delete, (dlg, w) -> doDelete(c, 0))
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
                return;
            }
            vm.otherCategories(c, others -> {
                if (binding == null) return;
                if (others.isEmpty()) {
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(getString(R.string.category_delete_title, c.name))
                            .setMessage(getString(R.string.category_delete_no_target, n))
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                    return;
                }
                String[] names = new String[others.size()];
                for (int i = 0; i < names.length; i++) names[i] = others.get(i).name;
                int[] picked = {0};
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.category_delete_title, c.name))
                        .setSingleChoiceItems(names, 0, (dlg, which) -> picked[0] = which)
                        .setPositiveButton(R.string.category_delete_move_confirm,
                                (dlg, w) -> doDelete(c, others.get(picked[0]).id))
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
            });
        });
    }

    private void doDelete(@NonNull Category c, long moveTo) {
        vm.delete(c, moveTo, err -> toast(err == 0 ? R.string.category_deleted : err));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
