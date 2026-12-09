package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Goal;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.util.AppExecutors;

import java.util.List;

/** Mục tiêu tiết kiệm. */
public class GoalRepository {

    private static final long MAX_AMOUNT = 999_999_999_999_999L;

    private final AppDatabase db;

    public GoalRepository(@NonNull Application app) { this(AppDatabase.getInstance(app)); }

    public GoalRepository(@NonNull AppDatabase db) { this.db = db; }

    public LiveData<List<Goal>> getAll() { return db.goalDao().getAll(); }

    @StringRes
    public int saveSync(@NonNull Goal g) {
        g.name = NameRules.clean(g.name);
        int err = NameRules.validate(g.name, db.goalDao().namesExcept(g.id));
        if (err != 0) return err;
        if (g.targetAmount <= 0 || g.targetAmount > MAX_AMOUNT) return R.string.goal_error_target;
        if (g.savedAmount < 0 || g.savedAmount > MAX_AMOUNT) return R.string.goal_error_saved;
        if (g.id == 0) g.id = db.goalDao().insert(g);
        else db.goalDao().update(g);
        return 0;
    }

    /** Nạp (delta > 0) hoặc rút (delta < 0) tiền tiết kiệm; không cho xuống dưới 0. */
    @StringRes
    public int contributeSync(long goalId, long delta) {
        if (delta == 0) return R.string.goal_error_delta;
        int[] err = {0};
        db.runInTransaction(() -> {
            Goal g = db.goalDao().getByIdSync(goalId);
            if (g == null) { err[0] = R.string.goal_error_missing; return; }
            long v = g.savedAmount + delta;
            if (v < 0) { err[0] = R.string.goal_error_withdraw; return; }
            if (v > MAX_AMOUNT) { err[0] = R.string.goal_error_saved; return; }
            g.savedAmount = v;
            db.goalDao().update(g);
        });
        return err[0];
    }

    public void save(@NonNull Goal g, @NonNull WalletRepository.Callback cb) {
        run(() -> saveSync(g), cb);
    }

    public void contribute(long goalId, long delta, @NonNull WalletRepository.Callback cb) {
        run(() -> contributeSync(goalId, delta), cb);
    }

    public void delete(@NonNull Goal g, @NonNull Runnable onDone) {
        AppExecutors.diskIO().execute(() -> {
            db.goalDao().delete(g);
            AppExecutors.mainThread().execute(onDone);
        });
    }

    private void run(java.util.function.IntSupplier work, WalletRepository.Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = work.getAsInt();
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }
}
