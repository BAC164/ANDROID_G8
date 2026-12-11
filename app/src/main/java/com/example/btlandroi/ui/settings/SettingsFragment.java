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
import com.example.btlandroi.data.repository.BackupRepository;
import com.example.btlandroi.data.repository.DataResetRepository;
import com.example.btlandroi.util.AppExecutors;
import android.app.Application;
import com.example.btlandroi.databinding.FragmentSettingsBinding;
import com.example.btlandroi.util.AppSettings;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Màn Cài đặt (T2.10). Chủ sở hữu: TV2.
 * Giao diện (chế độ tối, kiểu hiển thị tiền, ngôn ngữ), lối vào Danh mục / Ví / Chuyển tiền, Giới thiệu và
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
        boolean dynOk = com.google.android.material.color.DynamicColors.isDynamicColorAvailable();
        binding.swDynamic.setEnabled(dynOk);
        binding.swDynamic.setChecked(dynOk && AppSettings.isDynamicColor(requireContext()));
        binding.swDynamic.setOnCheckedChangeListener((b, checked) -> {
            AppSettings.setDynamicColor(requireContext(), checked);
            android.widget.Toast.makeText(requireContext(), R.string.settings_dynamic_restart,
                    android.widget.Toast.LENGTH_LONG).show();
        });
        binding.swSymbol.setOnCheckedChangeListener((b, checked) ->
                AppSettings.setShowCurrencySymbol(requireContext(), checked));
        binding.tvLanguageValue.setText(LANGUAGE_LABELS[currentLanguageIndex()]);
        binding.rowLanguage.setOnClickListener(v -> chooseLanguage());

        // --- Điều hướng
        binding.rowCategories.setOnClickListener(v -> go(R.id.action_settings_to_categories));
        binding.rowWallets.setOnClickListener(v -> go(R.id.action_settings_to_wallets));
        binding.rowTransfer.setOnClickListener(v -> go(R.id.action_settings_to_transfer));
        binding.rowReminder.setOnClickListener(v -> go(R.id.action_settings_to_reminder));
        binding.rowRecurring.setOnClickListener(v -> go(R.id.action_settings_to_recurring));
        binding.rowGoals.setOnClickListener(v -> go(R.id.action_settings_to_goals));
        binding.rowTags.setOnClickListener(v -> go(R.id.action_settings_to_tags));
        binding.rowDebts.setOnClickListener(v -> go(R.id.action_settings_to_debts));

        // --- Báo cáo đầu tháng (v4): công tắc bật/tắt, chạm dòng để xem thử báo cáo tháng trước
        binding.swReport.setChecked(com.example.btlandroi.insight.InsightStore.isReportEnabled(requireContext()));
        binding.swReport.setOnCheckedChangeListener((b, checked) ->
                com.example.btlandroi.insight.InsightStore.setReportEnabled(requireContext(), checked));
        binding.rowReport.setOnClickListener(v -> previewReport());

        // --- Khác
        binding.rowAbout.setOnClickListener(v -> showAbout());
        binding.rowReset.setOnClickListener(v -> confirmReset());
        binding.rowBackup.setOnClickListener(v -> createBackup.launch("quan-ly-chi-tieu.json"));
        binding.rowRestore.setOnClickListener(v -> pickBackup.launch(new String[]{"application/json", "*/*"}));
    }

    // ------------------------------------------------------------------ Ngôn ngữ

    /** Thẻ ngôn ngữ cho từng lựa chọn; chuỗi rỗng = theo ngôn ngữ hệ thống. */
    private static final String[] LANGUAGE_TAGS = {"", "vi", "en"};
    private static final int[] LANGUAGE_LABELS = {
            R.string.settings_language_system, R.string.settings_language_vi, R.string.settings_language_en};

    private int currentLanguageIndex() {
        androidx.core.os.LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (locales.isEmpty() || locales.get(0) == null) return 0;
        String lang = locales.get(0).getLanguage();
        for (int i = 1; i < LANGUAGE_TAGS.length; i++) {
            if (LANGUAGE_TAGS[i].equals(lang)) return i;
        }
        return 0;
    }

    private void chooseLanguage() {
        String[] items = new String[LANGUAGE_LABELS.length];
        for (int i = 0; i < items.length; i++) items[i] = getString(LANGUAGE_LABELS[i]);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_language)
                .setSingleChoiceItems(items, currentLanguageIndex(), (d, which) -> {
                    d.dismiss();
                    if (which == currentLanguageIndex()) return;
                    // AppCompat lưu lựa chọn và tạo lại Activity với ngôn ngữ mới.
                    AppCompatDelegate.setApplicationLocales(
                            androidx.core.os.LocaleListCompat.forLanguageTags(LANGUAGE_TAGS[which]));
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void previewReport() {
        android.content.Context app = requireContext().getApplicationContext();
        AppExecutors.diskIO().execute(() -> {
            com.example.btlandroi.insight.MonthlyReport.Report r =
                    com.example.btlandroi.insight.MonthlyReport.previousMonth(app, System.currentTimeMillis());
            AppExecutors.mainThread().execute(() -> {
                if (binding == null) return;
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(com.example.btlandroi.insight.MonthlyReport.title(requireContext(), r))
                        .setMessage(com.example.btlandroi.insight.MonthlyReport.text(requireContext(), r))
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            });
        });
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

    // ------------------------------------------------------------------ Sao lưu / khôi phục

    private final androidx.activity.result.ActivityResultLauncher<String> createBackup =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                new BackupRepository(requireActivity().getApplication()).export(json -> {
                    try (java.io.OutputStream out = requireContext().getContentResolver().openOutputStream(uri)) {
                        if (out == null) throw new java.io.IOException("no stream");
                        out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        say(R.string.backup_done);
                    } catch (java.io.IOException | RuntimeException e) {
                        say(R.string.backup_failed);
                    }
                });
            });

    private final androidx.activity.result.ActivityResultLauncher<String[]> pickBackup =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .OpenDocument(), uri -> {
                if (uri == null) return;
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.backup_restore_title)
                        .setMessage(R.string.backup_restore_message)
                        .setPositiveButton(R.string.backup_restore_confirm, (d, w) -> restoreFrom(uri))
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
            });

    private void restoreFrom(@NonNull android.net.Uri uri) {
        Application app = requireActivity().getApplication();
        AppExecutors.diskIO().execute(() -> {
            String json = null;
            try (java.io.InputStream in = app.getContentResolver().openInputStream(uri)) {
                if (in != null) {
                    java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[8192];
                    for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);   // readAllBytes cần API 33
                    json = buf.toString("UTF-8");
                }
            } catch (java.io.IOException | RuntimeException ignored) { }
            new BackupRepository(app).restore(json,
                    err -> say(err == 0 ? R.string.backup_restored : err));
        });
    }

    private void say(int res) {
        if (binding != null) Snackbar.make(binding.getRoot(), res, Snackbar.LENGTH_LONG).show();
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
