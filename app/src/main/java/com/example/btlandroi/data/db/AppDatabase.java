package com.example.btlandroi.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.btlandroi.data.dao.BudgetDao;
import com.example.btlandroi.data.dao.CategoryDao;
import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.dao.TransactionDao;
import com.example.btlandroi.data.dao.WalletDao;
import com.example.btlandroi.data.dao.GoalDao;
import com.example.btlandroi.data.dao.RecurringDao;
import com.example.btlandroi.data.dao.DebtDao;
import com.example.btlandroi.data.dao.MonthBudgetDao;
import com.example.btlandroi.data.dao.TemplateDao;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Debt;
import com.example.btlandroi.data.entity.MonthBudget;
import com.example.btlandroi.data.entity.Template;
import com.example.btlandroi.data.entity.Goal;
import com.example.btlandroi.data.entity.Recurring;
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
@Database(entities = {Wallet.class, Category.class, TransactionEntity.class, Budget.class,
        Recurring.class, Goal.class, Template.class, Debt.class, MonthBudget.class},
        version = 4, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    public abstract TransactionDao transactionDao();   // TV1
    public abstract CategoryDao categoryDao();         // TV2
    public abstract WalletDao walletDao();             // TV2
    public abstract StatsDao statsDao();               // TV3
    public abstract BudgetDao budgetDao();             // TV4
    public abstract RecurringDao recurringDao();
    public abstract GoalDao goalDao();
    public abstract TemplateDao templateDao();
    public abstract DebtDao debtDao();
    public abstract MonthBudgetDao monthBudgetDao();

    /** v1 → v2: thêm transferId và ghép các cặp chuyển khoản đã có (cùng danh mục hệ thống, ngày, số tiền). */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN transferId INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE transactions SET transferId = id WHERE type = 0 AND categoryId IN "
                    + "(SELECT id FROM categories WHERE isSystem = 1)");
            db.execSQL("UPDATE transactions SET transferId = COALESCE((SELECT e.id FROM transactions e "
                    + "WHERE e.type = 0 AND e.categoryId = transactions.categoryId "
                    + "AND e.amount = transactions.amount AND e.date = transactions.date "
                    + "AND e.walletId <> transactions.walletId ORDER BY e.id LIMIT 1), 0) "
                    + "WHERE type = 1 AND categoryId IN (SELECT id FROM categories WHERE isSystem = 1)");
        }
    };

    /** v2 → v3: thêm bảng recurring (giao dịch định kỳ) và goals (mục tiêu tiết kiệm). */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`amount` INTEGER NOT NULL, `type` INTEGER NOT NULL, `categoryId` INTEGER NOT NULL, "
                    + "`walletId` INTEGER NOT NULL, `note` TEXT, `frequency` INTEGER NOT NULL, "
                    + "`anchorDay` INTEGER NOT NULL, `nextDue` INTEGER NOT NULL, `active` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , "
                    + "FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_categoryId` ON `recurring` (`categoryId`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_walletId` ON `recurring` (`walletId`)");
            db.execSQL("CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT, `targetAmount` INTEGER NOT NULL, `savedAmount` INTEGER NOT NULL)");
        }
    };

    /**
     * v3 → v4 (bản 2.0): thẻ, số tiền quy ra VND, liên kết vay nợ trên giao dịch; loại tiền và tỷ giá
     * của ví; chuyển phần dư ngân sách; bảng mẫu giao dịch, sổ vay nợ, ngân sách tổng theo tháng.
     * Dữ liệu cũ toàn là VND nên amountVnd = amount.
     */
    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN amountVnd INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE transactions ADD COLUMN tags TEXT");
            db.execSQL("ALTER TABLE transactions ADD COLUMN debtId INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE transactions SET amountVnd = amount");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtId` ON `transactions` (`debtId`)");

            db.execSQL("ALTER TABLE wallets ADD COLUMN currency TEXT NOT NULL DEFAULT 'VND'");
            db.execSQL("ALTER TABLE wallets ADD COLUMN decimals INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE wallets ADD COLUMN rateToVnd REAL NOT NULL DEFAULT 1");

            db.execSQL("ALTER TABLE budgets ADD COLUMN rollover INTEGER NOT NULL DEFAULT 0");

            db.execSQL("CREATE TABLE IF NOT EXISTS `templates` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, `type` INTEGER NOT NULL, `amount` INTEGER NOT NULL, "
                    + "`categoryId` INTEGER NOT NULL, `walletId` INTEGER NOT NULL, `note` TEXT, `tags` TEXT, "
                    + "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , "
                    + "FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_templates_categoryId` ON `templates` (`categoryId`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_templates_walletId` ON `templates` (`walletId`)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`person` TEXT NOT NULL, `direction` INTEGER NOT NULL, `amount` INTEGER NOT NULL, "
                    + "`dueDate` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `month_budgets` (`year` INTEGER NOT NULL, "
                    + "`month` INTEGER NOT NULL, `amountLimit` INTEGER NOT NULL, PRIMARY KEY(`year`, `month`))");
        }
    };

    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getInstance(@NonNull Context ctx) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    Context app = ctx.getApplicationContext();
                    INSTANCE = Room.databaseBuilder(app, AppDatabase.class, Constants.DATABASE_NAME)
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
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
