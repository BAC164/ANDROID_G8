package com.example.btlandroi.ui.reminder;

import android.Manifest;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.btlandroi.R;
import com.example.btlandroi.databinding.FragmentReminderBinding;
import com.example.btlandroi.notification.NotificationHelper;
import com.example.btlandroi.notification.ReminderScheduler;
import com.example.btlandroi.util.AppSettings;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

/**
 * Màn Nhắc nhở hằng ngày (T4.9). Chủ sở hữu: TV4.
 * Bật/tắt và chọn giờ. Bật thì xin quyền thông báo (Android 13+); bị từ chối vẫn lưu lịch nhưng báo
 * rõ là thông báo sẽ không hiện, app không crash. Tắt công tắc thì hủy work.
 */
public class ReminderFragment extends Fragment {

    private FragmentReminderBinding binding;
    private int hour, minute;
    private boolean updatingSwitch;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) message(R.string.notif_permission_denied);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReminderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        hour = AppSettings.getReminderHour(requireContext());
        minute = AppSettings.getReminderMinute(requireContext());
        binding.toolbar.setNavigationOnClickListener(v ->
                NavHostFragment.findNavController(this).navigateUp());

        updatingSwitch = true;
        binding.swEnable.setChecked(AppSettings.isReminderEnabled(requireContext()));
        updatingSwitch = false;
        showTime();
        binding.swEnable.setOnCheckedChangeListener((b, checked) -> {
            if (!updatingSwitch) apply(checked);
        });
        binding.rowTime.setOnClickListener(v -> pickTime());
    }

    private void showTime() {
        binding.tvTime.setText(getString(R.string.reminder_time_value, hour, minute));
        binding.rowTime.setAlpha(binding.swEnable.isChecked() ? 1f : 0.5f);
    }

    private void pickTime() {
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(hour)
                .setMinute(minute)
                .setTitleText(R.string.reminder_pick_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            hour = picker.getHour();
            minute = picker.getMinute();
            if (binding.swEnable.isChecked()) apply(true);
            else showTime();
        });
        picker.show(getChildFragmentManager(), "time");
    }

    /** Lưu cài đặt rồi đặt/hủy lịch. */
    private void apply(boolean enabled) {
        AppSettings.setReminder(requireContext(), enabled, hour, minute);
        if (enabled) {
            if (NotificationHelper.needsPermissionRequest(requireContext())) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            ReminderScheduler.schedule(requireContext(), hour, minute);
            message(getString(R.string.reminder_enabled_at, getString(R.string.reminder_time_value, hour, minute)));
        } else {
            ReminderScheduler.cancel(requireContext());
            message(getString(R.string.reminder_disabled));
        }
        showTime();
    }

    private void message(int res) { message(getString(res)); }

    private void message(String text) {
        if (binding != null) Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
