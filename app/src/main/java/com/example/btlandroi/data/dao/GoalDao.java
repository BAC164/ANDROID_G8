package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Goal;

import java.util.List;

@Dao
public interface GoalDao {

    @Insert
    long insert(Goal g);

    @Update
    int update(Goal g);

    @Delete
    int delete(Goal g);

    @Query("SELECT * FROM goals ORDER BY id")
    LiveData<List<Goal>> getAll();

    @Query("SELECT * FROM goals ORDER BY id")
    List<Goal> allSync();

    @Query("SELECT * FROM goals WHERE id = :id")
    Goal getByIdSync(long id);

    @Query("SELECT name FROM goals WHERE id <> :excludeId")
    List<String> namesExcept(long excludeId);
}
