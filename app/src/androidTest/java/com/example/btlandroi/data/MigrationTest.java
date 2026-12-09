package com.example.btlandroi.data;

import static org.junit.Assert.assertEquals;

import android.database.Cursor;

import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory;
import androidx.test.core.app.ApplicationProvider;

import com.example.btlandroi.data.db.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Migration v1 → v2: thêm transferId và ghép các cặp chuyển khoản cũ.
 * Dựng bảng v1 bằng SQL thuần (MigrationTestHelper xung đột phiên bản kotlinx-serialization trong
 * dự án này) rồi chạy thẳng MIGRATION_1_2.
 */
public class MigrationTest {

    private SupportSQLiteDatabase db;

    @Before
    public void setUp() {
        SupportSQLiteOpenHelper.Configuration cfg = SupportSQLiteOpenHelper.Configuration
                .builder(ApplicationProvider.getApplicationContext())
                .name(null)   // CSDL tạm trong bộ nhớ
                .callback(new SupportSQLiteOpenHelper.Callback(1) {
                    @Override public void onCreate(SupportSQLiteDatabase d) { }
                    @Override public void onUpgrade(SupportSQLiteDatabase d, int o, int n) { }
                }).build();
        db = new FrameworkSQLiteOpenHelperFactory().create(cfg).getWritableDatabase();
        db.execSQL("CREATE TABLE categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, "
                + "type INTEGER NOT NULL, iconName TEXT, colorCode INTEGER NOT NULL, "
                + "isSystem INTEGER NOT NULL, isDefault INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "amount INTEGER NOT NULL, type INTEGER NOT NULL, categoryId INTEGER NOT NULL, "
                + "walletId INTEGER NOT NULL, date INTEGER NOT NULL, note TEXT)");
    }

    @After
    public void tearDown() throws java.io.IOException { db.close(); }

    @Test
    public void migrate1To2_addsColumnAndPairsExistingTransfers() {
        db.execSQL("INSERT INTO categories (id,name,type,iconName,colorCode,isSystem,isDefault) "
                + "VALUES (1,'Ăn',0,'ic_cat_food',1,0,1),(2,'Chuyển khoản',0,'ic_cat_transfer',1,1,1)");
        // giao dịch thường 10; cặp chuyển khoản 11 (chi, ví 1) + 12 (thu, ví 2); cặp thứ hai 13 + 14
        db.execSQL("INSERT INTO transactions (id,amount,type,categoryId,walletId,date) VALUES "
                + "(10,5,0,1,1,100),(11,30,0,2,1,200),(12,30,1,2,2,200),(13,30,0,2,2,200),(14,30,1,2,1,200)");

        AppDatabase.MIGRATION_1_2.migrate(db);

        try (Cursor c = db.query("SELECT id, transferId FROM transactions ORDER BY id")) {
            c.moveToFirst(); assertEquals(0, c.getLong(1));       // giao dịch thường
            c.moveToNext();  assertEquals(11, c.getLong(1));      // nửa chi: mã = chính id
            c.moveToNext();  assertEquals(11, c.getLong(1));      // nửa thu ghép với 11
            c.moveToNext();  assertEquals(13, c.getLong(1));
            c.moveToNext();  assertEquals(13, c.getLong(1));      // nửa thu ví 1 ghép với 13 (chi ở ví 2)
        }
    }

    @Test
    public void migrate1To2_columnMatchesRoomExpectation() {
        AppDatabase.MIGRATION_1_2.migrate(db);
        try (Cursor c = db.query("PRAGMA table_info(transactions)")) {
            boolean found = false;
            while (c.moveToNext()) {
                if ("transferId".equals(c.getString(c.getColumnIndexOrThrow("name")))) {
                    found = true;
                    assertEquals(1, c.getInt(c.getColumnIndexOrThrow("notnull")));
                    assertEquals("0", c.getString(c.getColumnIndexOrThrow("dflt_value")));
                }
            }
            assertEquals(true, found);
        }
    }

    @Test
    public void migrate2To3_createsRecurringAndGoalsTables() {
        db.execSQL("CREATE TABLE wallets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, "
                + "type INTEGER NOT NULL, initialBalance INTEGER NOT NULL, colorCode INTEGER NOT NULL)");
        AppDatabase.MIGRATION_2_3.migrate(db);
        db.execSQL("INSERT INTO categories (id,name,type,iconName,colorCode,isSystem,isDefault) VALUES (1,'Ăn',0,NULL,1,0,1)");
        db.execSQL("INSERT INTO wallets (id,name,type,initialBalance,colorCode) VALUES (1,'A',0,0,1)");
        db.execSQL("INSERT INTO recurring (amount,type,categoryId,walletId,note,frequency,anchorDay,nextDue,active) "
                + "VALUES (5,0,1,1,NULL,2,5,100,1)");
        db.execSQL("INSERT INTO goals (name,targetAmount,savedAmount) VALUES ('x',10,0)");
        try (Cursor c = db.query("SELECT COUNT(*) FROM recurring")) { c.moveToFirst(); assertEquals(1, c.getInt(0)); }
        try (Cursor c = db.query("SELECT COUNT(*) FROM goals")) { c.moveToFirst(); assertEquals(1, c.getInt(0)); }
    }
}
