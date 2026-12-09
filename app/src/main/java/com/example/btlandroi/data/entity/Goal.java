package com.example.btlandroi.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Mục tiêu tiết kiệm: người dùng tự nạp thêm vào {@code savedAmount} cho tới khi đạt targetAmount. */
@Entity(tableName = "goals")
public class Goal {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name = "";

    /** Đơn vị đồng, > 0. */
    public long targetAmount;

    /** Đã tiết kiệm, >= 0 (có thể vượt target). */
    public long savedAmount;
}
