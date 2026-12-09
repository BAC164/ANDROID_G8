package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.model.RecurringDetail;

import java.util.List;

@Dao
public interface RecurringDao {

    String DETAIL_SELECT = "SELECT r.*, c.name AS categoryName, c.iconName AS categoryIcon, " +
            "c.colorCode AS categoryColor, w.name AS walletName " +
            "FROM recurring r JOIN categories c ON c.id = r.categoryId " +
            "JOIN wallets w ON w.id = r.walletId ";

    @Insert
    long insert(Recurring r);

    @Update
    int update(Recurring r);

    @Delete
    int delete(Recurring r);

    @Query(DETAIL_SELECT + "ORDER BY r.nextDue, r.id")
    LiveData<List<RecurringDetail>> getAllDetail();

    @Query("SELECT * FROM recurring WHERE id = :id")
    Recurring getByIdSync(long id);

    @Query("SELECT * FROM recurring ORDER BY id")
    List<Recurring> allSync();

    /** Các quy tắc đang bật đã đến hạn tại thời điểm {@code now}. */
    @Query("SELECT * FROM recurring WHERE active = 1 AND nextDue <= :now ORDER BY nextDue, id")
    List<Recurring> dueSync(long now);
}
