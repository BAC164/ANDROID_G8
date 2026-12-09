package com.example.btlandroi.ui.transaction;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.btlandroi.databinding.FragmentTransactionListBinding;

/**
 * Tab "Giao dịch". Chủ sở hữu: TV1.
 * Sprint 0: khung rỗng. Danh sách thật (RecyclerView nhóm theo ngày, vuốt xóa) làm ở T1.8.
 */
public class TransactionListFragment extends Fragment {

    private FragmentTransactionListBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransactionListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
