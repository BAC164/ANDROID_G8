package com.example.btlandroi.ui.goal;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.data.entity.Goal;
import com.example.btlandroi.data.repository.GoalRepository;
import com.example.btlandroi.data.repository.WalletRepository;

import java.util.List;

public class GoalViewModel extends AndroidViewModel {

    private final GoalRepository repo;
    public final LiveData<List<Goal>> goals;

    public GoalViewModel(@NonNull Application app) {
        super(app);
        repo = new GoalRepository(app);
        goals = repo.getAll();
    }

    public void save(@NonNull Goal g, @NonNull WalletRepository.Callback cb) { repo.save(g, cb); }

    public void contribute(long id, long delta, @NonNull WalletRepository.Callback cb) {
        repo.contribute(id, delta, cb);
    }

    public void delete(@NonNull Goal g, @NonNull Runnable done) { repo.delete(g, done); }
}
