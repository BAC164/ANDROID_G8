package com.example.btlandroi.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.databinding.FragmentSettingsBinding;

/**
 * Màn Cài đặt (T2.10). Chủ sở hữu: TV2.
 * Giai đoạn D: lối vào Danh mục và Ví. Giao diện sáng/tối, xóa dữ liệu, giới thiệu, nhắc nhở
 * được thêm ở các giai đoạn sau.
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
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.rowCategories.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_settings_to_categories));
        binding.rowWallets.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_settings_to_wallets));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
