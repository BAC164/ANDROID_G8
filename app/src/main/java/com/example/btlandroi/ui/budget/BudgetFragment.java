package com.example.btlandroi.ui.budget;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.btlandroi.databinding.FragmentBudgetBinding;

/**
 * KHUNG RỖNG do TV1 tạo ở Sprint 0 (T1.3). Chủ sở hữu THẬT: TV4 (T4.6).
 * TV4 viết tiếp trong file này và layout fragment_budget.xml.
 */
public class BudgetFragment extends Fragment {

    private FragmentBudgetBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBudgetBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
