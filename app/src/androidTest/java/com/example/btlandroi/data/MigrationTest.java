package com.example.btlandroi.data;

import static org.junit.Assert.assertEquals;

import android.database.Cursor;

import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory;
import androidx.test.core.app.ApplicationProvider;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;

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

    /**
     * Dựng CSDL v3 thật từ schemas/3.json (Room xuất), có dữ liệu, rồi mở bằng Room v4: Room tự chạy
     * MIGRATION_3_4 và KIỂM TRA từng bảng/cột/chỉ mục khớp với entity, lệch là ném lỗi.
     */
    @Test
    public void migrate3To4_roomValidatesSchemaAndKeepsData() throws Exception {
        android.content.Context ctx = ApplicationProvider.getApplicationContext();
        String name = "migration-3-4-test.db";
        ctx.deleteDatabase(name);
        org.json.JSONObject schema;
        try (java.io.InputStream in = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .getContext().getAssets().open("com.example.btlandroi.data.db.AppDatabase/3.json")) {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
            schema = new org.json.JSONObject(buf.toString("UTF-8")).getJSONObject("database");
        }
        org.json.JSONObject finalSchema = schema;
        SupportSQLiteOpenHelper.Configuration cfg = SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(name)
                .callback(new SupportSQLiteOpenHelper.Callback(3) {
                    @Override public void onCreate(SupportSQLiteDatabase d) {
                        try {
                            org.json.JSONArray ents = finalSchema.getJSONArray("entities");
                            for (int i = 0; i < ents.length(); i++) {
                                org.json.JSONObject e = ents.getJSONObject(i);
                                String table = e.getString("tableName");
                                d.execSQL(e.getString("createSql").replace("${TABLE_NAME}", table));
                                org.json.JSONArray idx = e.optJSONArray("indices");
                                for (int k = 0; idx != null && k < idx.length(); k++) {
                                    d.execSQL(idx.getJSONObject(k).getString("createSql").replace("${TABLE_NAME}", table));
                                }
                            }
                            org.json.JSONArray setup = finalSchema.getJSONArray("setupQueries");
                            for (int i = 0; i < setup.length(); i++) d.execSQL(setup.getString(i));
                        } catch (org.json.JSONException ex) {
                            throw new IllegalStateException(ex);
                        }
                    }
                    @Override public void onUpgrade(SupportSQLiteDatabase d, int o, int n) { }
                }).build();
        SupportSQLiteDatabase v3 = new FrameworkSQLiteOpenHelperFactory().create(cfg).getWritableDatabase();
        v3.execSQL("INSERT INTO categories (id,name,type,iconName,colorCode,isSystem,isDefault) VALUES (1,'Ăn',0,NULL,1,0,1)");
        v3.execSQL("INSERT INTO wallets (id,name,type,initialBalance,colorCode) VALUES (1,'Tiền mặt',0,500,1)");
        v3.execSQL("INSERT INTO transactions (id,amount,type,categoryId,walletId,date,note,transferId) "
                + "VALUES (1,35000,0,1,1,100,'cà phê',0)");
        v3.execSQL("INSERT INTO budgets (id,categoryId,amountLimit,month,year) VALUES (1,1,100,12,2026)");
        v3.close();

        AppDatabase room = androidx.room.Room.databaseBuilder(ctx, AppDatabase.class, name)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
                .allowMainThreadQueries()
                .build();
        try {
            TransactionEntity t = room.transactionDao().getByIdSync(1);   // mở CSDL: chạy migration + kiểm tra
            assertEquals(35000, t.amount);
            assertEquals(35000, t.amountVnd);                           // dữ liệu cũ: amountVnd = amount
            assertEquals(0, t.debtId);
            assertEquals(null, t.tags);
            Wallet w = room.walletDao().getByIdSync(1);
            assertEquals("VND", w.currency);
            assertEquals(0, w.decimals);
            assertEquals(1.0, w.rateToVnd, 0.0);
            assertEquals(false, room.budgetDao().getByIdSync(1).rollover);
            assertEquals(0, room.templateDao().allSync().size());
            assertEquals(0, room.debtDao().allSync().size());
            assertEquals(0, room.monthBudgetDao().allSync().size());
        } finally {
            room.close();
            ctx.deleteDatabase(name);
        }
    }
}
