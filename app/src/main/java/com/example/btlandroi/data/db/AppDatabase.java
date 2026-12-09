package com.example.btlandroi.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.btlandroi.data.dao.BudgetDao;
import com.example.btlandroi.data.dao.CategoryDao;
import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.dao.TransactionDao;
import com.example.btlandroi.data.dao.WalletDao;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.util.Constants;

/**
 * CSDL Room của app (T1.5). Chủ sở hữu: TV1.
 *
 * Mọi DAO đã được khai báo SẴN ở Sprint 0 để sau cổng G2 không ai phải sửa file này nữa
 * (đây là nguồn xung đột merge hay gặp nhất). Đổi cột của Entity → tăng version và viết Migration.
 *
 * Không có Converters: tiền và ngày đều lưu long, boolean Room tự lưu 0/1.
 */
@Database(entities = {Wallet.class, Category.class, TransactionEntity.class, Budget.class},
        version = 1, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    public abstract TransactionDao transactionDao();   // TV1
    public abstract CategoryDao categoryDao();         // TV2
    public abstract WalletDao walletDao();             // TV2
    public abstract StatsDao statsDao();               // TV3
    public abstract BudgetDao budgetDao();             // TV4

    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getInstance(@NonNull Context ctx) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    Context app = ctx.getApplicationContext();
                    INSTANCE = Room.databaseBuilder(app, AppDatabase.class, Constants.DATABASE_NAME)
                            .addCallback(new Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    // Chỉ chạy MỘT lần khi CSDL vừa được tạo (cài mới app).
                                    AppExecutors.diskIO().execute(
                                            () -> DefaultData.seed(getInstance(app)));
                                }
                            })
                            .build();
                }
            }
        }
        return INSTANCE;
    }

    /** CSDL trong bộ nhớ cho test DAO; cho phép truy vấn ở luồng chính để test gọn. */
    @VisibleForTesting
    public static AppDatabase inMemory(@NonNull Context ctx) {
        return Room.inMemoryDatabaseBuilder(ctx, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
    }
}
