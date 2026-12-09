package com.example.btlandroi.ui.settings;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.data.repository.DataResetRepository;
import com.example.btlandroi.databinding.FragmentSettingsBinding;
import com.example.btlandroi.util.AppSettings;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Màn Cài đặt (T2.10). Chủ sở hữu: TV2.
 * Giao diện (chế độ tối, kiểu hiển thị tiền), lối vào Danh mục / Ví / Chuyển tiền, Giới thiệu và
 * Xóa toàn bộ dữ liệu (xác nhận 2 bước). Mục Nhắc nhở của TV4 thêm ở giai đoạn sau.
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
        // --- Giao diện
        binding.swDark.setChecked(isDarkNow());
        binding.swDark.setOnCheckedChangeListener((b, checked) -> AppSettings.setNightMode(requireContext(),
                checked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO));
        binding.swSymbol.setChecked(AppSettings.isShowCurrencySymbol(requireContext()));
        binding.swSymbol.setOnCheckedChangeListener((b, checked) ->
                AppSettings.setShowCurrencySymbol(requireContext(), checked));

        // --- Điều hướng
        binding.rowCategories.setOnClickListener(v -> go(R.id.action_settings_to_categories));
        binding.rowWallets.setOnClickListener(v -> go(R.id.action_settings_to_wallets));
        binding.rowTransfer.setOnClickListener(v -> go(R.id.action_settings_to_transfer));
        binding.rowReminder.setOnClickListener(v -> go(R.id.action_settings_to_reminder));

        // --- Khác
        binding.rowAbout.setOnClickListener(v -> showAbout());
        binding.rowReset.setOnClickListener(v -> confirmReset());
    }

    private void go(int action) {
        NavHostFragment.findNavController(this).navigate(action);
    }

    /** Trạng thái công tắc: theo lựa chọn đã lưu; chưa chọn thì theo chế độ hệ thống đang áp dụng. */
    private boolean isDarkNow() {
        int mode = AppSettings.getNightMode(requireContext());
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) return true;
        if (mode == AppCompatDelegate.MODE_NIGHT_NO) return false;
        int ui = getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return ui == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private void showAbout() {
        String version = "";
        try {
            version = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) { }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.about_title)
                .setMessage(getString(R.string.about_message, version))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    // ------------------------------------------------------------------ Xóa dữ liệu: 2 bước

    private void confirmReset() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reset_step1_title)
                .setMessage(R.string.reset_step1_message)
                .setPositiveButton(R.string.reset_step1_continue, (d, w) -> confirmResetFinal())
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void confirmResetFinal() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reset_step2_title)
                .setMessage(R.string.reset_step2_message)
                .setPositiveButton(R.string.reset_step2_confirm, (d, w) ->
                        new DataResetRepository(requireActivity().getApplication()).resetAll(() -> {
                            if (binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.reset_done, Snackbar.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
