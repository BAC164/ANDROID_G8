package com.example.btlandroi.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.btlandroi.databinding.FragmentSettingsBinding;

/**
 * KHUNG RỖNG do TV1 tạo ở Sprint 0 (T1.3). Chủ sở hữu THẬT: TV2 (T2.10).
 * Màn Cài đặt cũng là lối vào màn Danh mục, Ví (TV2) và Nhắc nhở (TV4).
 */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
