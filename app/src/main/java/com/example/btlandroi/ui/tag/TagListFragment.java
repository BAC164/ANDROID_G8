package com.example.btlandroi.ui.tag;

import android.app.Application;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.databinding.FragmentSimpleListBinding;
import com.example.btlandroi.ui.common.EntityRowAdapter;
import com.example.btlandroi.ui.transaction.TransactionAdapter;
import com.example.btlandroi.ui.transaction.TransactionEditFragment;
import com.example.btlandroi.util.CurrencyFormatter;
import com.example.btlandroi.util.TagStats;
import com.example.btlandroi.util.Tags;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * Thẻ (v4): mỗi thẻ một dòng với tổng chi, tổng thu và số giao dịch, để xem chi tiêu theo từng
 * chuyến đi hoặc sự kiện. Chạm một thẻ để xem các giao dịch của thẻ đó.
 */
public class TagListFragment extends Fragment {

    private static final int COLOR = 0xFF7E57C2;

    private FragmentSimpleListBinding binding;
    private List<TagStats.Total> current = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSimpleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.toolbar.setTitle(R.string.tag_title);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.tvEmpty.setText(R.string.tag_empty);
        binding.fabAdd.setVisibility(View.GONE);

        EntityRowAdapter adapter = new EntityRowAdapter();
        binding.recycler.setAdapter(adapter);
        adapter.setOnRowClickListener(index -> {
            if (index >= 0 && index < current.size()) showTag(current.get((int) index));
        });

        Application app = requireActivity().getApplication();
        LiveData<List<TagStats.Total>> totals = Transformations.map(
                AppDatabase.getInstance(app).transactionDao().tagRows(), TagStats::aggregate);
        totals.observe(getViewLifecycleOwner(), list -> {
            current = list == null ? new ArrayList<>() : list;
            List<EntityRowAdapter.Row> rows = new ArrayList<>();
            for (int i = 0; i < current.size(); i++) {
                TagStats.Total t = current.get(i);
                String sub = t.income > 0
                        ? getString(R.string.tag_row_sub_income, t.count, CurrencyFormatter.format(t.income))
                        : getString(R.string.tag_row_sub, t.count);
                // id = vị trí trong danh sách (thẻ không có id trong CSDL)
                rows.add(new EntityRowAdapter.Row(i, "#" + t.tag, sub,
                        "-" + CurrencyFormatter.format(t.expense), COLOR, null));
            }
            adapter.submitList(rows);
            binding.tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    /** Danh sách giao dịch của một thẻ trong bảng trượt từ dưới lên; chạm một dòng để sửa. */
    private void showTag(@NonNull TagStats.Total t) {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.sheet_transaction_list, null);
        android.widget.TextView title = content.findViewById(R.id.tvSheetTitle);
        android.widget.TextView sub = content.findViewById(R.id.tvSheetSubtitle);
        RecyclerView list = content.findViewById(R.id.recyclerSheet);
        title.setText("#" + t.tag);
        sub.setText(getString(R.string.tag_sheet_summary, t.count,
                CurrencyFormatter.format(t.expense), CurrencyFormatter.format(t.income)));
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        TransactionAdapter adapter = new TransactionAdapter();
        adapter.setOnItemClickListener(d -> {
            sheet.dismiss();
            TransactionEditFragment.open(NavHostFragment.findNavController(this), d.transaction.id);
        });
        list.setAdapter(adapter);
        LiveData<List<TransactionDetail>> data = AppDatabase.getInstance(requireActivity().getApplication())
                .transactionDao().byTag(Tags.likePattern(t.tag));
        data.observe(getViewLifecycleOwner(), adapter::submitList);
        sheet.setOnDismissListener(d -> data.removeObservers(getViewLifecycleOwner()));
        sheet.setContentView(content);
        sheet.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
