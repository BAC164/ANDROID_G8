package com.example.btlandroi.ui.common;

import android.app.Activity;

import androidx.annotation.NonNull;

import com.example.btlandroi.R;
import com.example.btlandroi.util.AppSettings;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Hướng dẫn 3 bước ở lần mở app đầu tiên. Bỏ qua khi chạy dưới Espresso để không chặn test. */
public final class Onboarding {

    private static final int[] TITLES = {R.string.onboard_1_title, R.string.onboard_2_title, R.string.onboard_3_title};
    private static final int[] BODIES = {R.string.onboard_1_body, R.string.onboard_2_body, R.string.onboard_3_body};

    private Onboarding() { }

    public static void showIfFirstRun(@NonNull Activity activity) {
        if (AppSettings.isOnboarded(activity) || underInstrumentation()) return;
        show(activity, 0);
    }

    static void show(Activity activity, int step) {
        boolean last = step == TITLES.length - 1;
        new MaterialAlertDialogBuilder(activity)
                .setTitle(TITLES[step])
                .setMessage(BODIES[step])
                .setCancelable(false)
                .setPositiveButton(last ? R.string.onboard_done : R.string.onboard_next, (d, w) -> {
                    if (last) AppSettings.setOnboarded(activity); else show(activity, step + 1);
                })
                .setNegativeButton(last ? null : activity.getString(R.string.onboard_skip),
                        (d, w) -> AppSettings.setOnboarded(activity))
                .show();
    }

    private static boolean underInstrumentation() {
        try {
            Class.forName("androidx.test.espresso.Espresso");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
