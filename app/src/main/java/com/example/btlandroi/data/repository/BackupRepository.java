package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlandroi.R;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.notification.BudgetAlertStore;
import com.example.btlandroi.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Sao lưu / khôi phục toàn bộ dữ liệu dạng JSON (giữ nguyên id nên các liên kết không đổi).
 * Khôi phục chạy trong MỘT transaction: file hỏng hoặc sai định dạng thì dữ liệu cũ còn nguyên.
 */
public class BackupRepository {

    public static final String FORMAT = "expense-backup";
    public static final int VERSION = 1;

    public interface Callback { void onResult(int errorRes); }

    private final AppDatabase db;
    @Nullable private final Application app;

    public BackupRepository(@NonNull Application app) {
        this.db = AppDatabase.getInstance(app);
        this.app = app;
    }

    @androidx.annotation.VisibleForTesting
    public BackupRepository(@NonNull AppDatabase db) {
        this.db = db;
        this.app = null;
    }

    // ------------------------------------------------------------------ Xuất

    public String exportSync() {
        try {
            JSONObject root = new JSONObject();
            root.put("format", FORMAT);
            root.put("version", VERSION);
            root.put("exportedAt", System.currentTimeMillis());

            JSONArray cats = new JSONArray();
            for (Category c : db.categoryDao().allSync()) {
                cats.put(new JSONObject().put("id", c.id).put("name", c.name).put("type", c.type)
                        .put("iconName", c.iconName == null ? JSONObject.NULL : c.iconName)
                        .put("colorCode", c.colorCode).put("isSystem", c.isSystem)
                        .put("isDefault", c.isDefault));
            }
            JSONArray wallets = new JSONArray();
            for (Wallet w : db.walletDao().getAllSync()) {
                wallets.put(new JSONObject().put("id", w.id).put("name", w.name).put("type", w.type)
                        .put("initialBalance", w.initialBalance).put("colorCode", w.colorCode));
            }
            JSONArray txs = new JSONArray();
            for (TransactionEntity t : db.transactionDao().allSync()) {
                txs.put(new JSONObject().put("id", t.id).put("amount", t.amount).put("type", t.type)
                        .put("categoryId", t.categoryId).put("walletId", t.walletId).put("date", t.date)
                        .put("note", t.note == null ? JSONObject.NULL : t.note)
                        .put("transferId", t.transferId));
            }
            JSONArray budgets = new JSONArray();
            for (Budget b : db.budgetDao().allSync()) {
                budgets.put(new JSONObject().put("id", b.id).put("categoryId", b.categoryId)
                        .put("amountLimit", b.amountLimit).put("month", b.month).put("year", b.year));
            }
            JSONArray recs = new JSONArray();
            for (com.example.btlandroi.data.entity.Recurring r : db.recurringDao().allSync()) {
                recs.put(new JSONObject().put("id", r.id).put("amount", r.amount).put("type", r.type)
                        .put("categoryId", r.categoryId).put("walletId", r.walletId)
                        .put("note", r.note == null ? JSONObject.NULL : r.note)
                        .put("frequency", r.frequency).put("anchorDay", r.anchorDay)
                        .put("nextDue", r.nextDue).put("active", r.active));
            }
            JSONArray goals = new JSONArray();
            for (com.example.btlandroi.data.entity.Goal g : db.goalDao().allSync()) {
                goals.put(new JSONObject().put("id", g.id).put("name", g.name)
                        .put("targetAmount", g.targetAmount).put("savedAmount", g.savedAmount));
            }
            root.put("recurring", recs).put("goals", goals);
            root.put("categories", cats).put("wallets", wallets)
                    .put("transactions", txs).put("budgets", budgets);
            return root.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);   // chỉ xảy ra khi khóa/giá trị không hợp lệ: lỗi lập trình
        }
    }

    // ------------------------------------------------------------------ Nhập

    /** @return 0 nếu thành công, ngược lại mã chuỗi lỗi; dữ liệu cũ không đổi khi có lỗi. */
    public int restoreSync(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) return R.string.backup_error_invalid;
        final List<Category> cats = new ArrayList<>();
        final List<Wallet> wallets = new ArrayList<>();
        final List<TransactionEntity> txs = new ArrayList<>();
        final List<Budget> budgets = new ArrayList<>();
        final List<com.example.btlandroi.data.entity.Recurring> recs = new ArrayList<>();
        final List<com.example.btlandroi.data.entity.Goal> goals = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            if (!FORMAT.equals(root.optString("format"))) return R.string.backup_error_invalid;
            if (root.optInt("version", 0) > VERSION) return R.string.backup_error_newer;

            JSONArray a = root.getJSONArray("categories");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Category c = new Category();
                c.id = o.getLong("id");
                c.name = o.getString("name");
                c.type = o.getInt("type");
                c.iconName = o.isNull("iconName") ? null : o.getString("iconName");
                c.colorCode = o.getInt("colorCode");
                c.isSystem = o.getBoolean("isSystem");
                c.isDefault = o.getBoolean("isDefault");
                cats.add(c);
            }
            a = root.getJSONArray("wallets");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Wallet w = new Wallet();
                w.id = o.getLong("id");
                w.name = o.getString("name");
                w.type = o.getInt("type");
                w.initialBalance = o.getLong("initialBalance");
                w.colorCode = o.getInt("colorCode");
                wallets.add(w);
            }
            a = root.getJSONArray("transactions");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                TransactionEntity t = new TransactionEntity();
                t.id = o.getLong("id");
                t.amount = o.getLong("amount");
                t.type = o.getInt("type");
                t.categoryId = o.getLong("categoryId");
                t.walletId = o.getLong("walletId");
                t.date = o.getLong("date");
                t.note = o.isNull("note") ? null : o.getString("note");
                t.transferId = o.optLong("transferId", 0);
                txs.add(t);
            }
            a = root.getJSONArray("budgets");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Budget b = new Budget();
                b.id = o.getLong("id");
                b.categoryId = o.getLong("categoryId");
                b.amountLimit = o.getLong("amountLimit");
                b.month = o.getInt("month");
                b.year = o.getInt("year");
                budgets.add(b);
            }
            // Hai mảng dưới có từ phiên bản 3 của CSDL; file sao lưu cũ không có thì bỏ qua.
            a = root.optJSONArray("recurring");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                com.example.btlandroi.data.entity.Recurring r = new com.example.btlandroi.data.entity.Recurring();
                r.id = o.getLong("id");
                r.amount = o.getLong("amount");
                r.type = o.getInt("type");
                r.categoryId = o.getLong("categoryId");
                r.walletId = o.getLong("walletId");
                r.note = o.isNull("note") ? null : o.getString("note");
                r.frequency = o.getInt("frequency");
                r.anchorDay = o.getInt("anchorDay");
                r.nextDue = o.getLong("nextDue");
                r.active = o.getBoolean("active");
                recs.add(r);
            }
            a = root.optJSONArray("goals");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                com.example.btlandroi.data.entity.Goal g = new com.example.btlandroi.data.entity.Goal();
                g.id = o.getLong("id");
                g.name = o.getString("name");
                g.targetAmount = o.getLong("targetAmount");
                g.savedAmount = o.getLong("savedAmount");
                goals.add(g);
            }
        } catch (JSONException e) {
            return R.string.backup_error_invalid;
        }
        if (wallets.isEmpty()) return R.string.backup_error_invalid;   // app cần ít nhất một ví

        try {
            db.runInTransaction(() -> {
                db.clearAllTables();
                for (Category c : cats) db.categoryDao().insert(c);
                for (Wallet w : wallets) db.walletDao().insert(w);
                for (TransactionEntity t : txs) db.transactionDao().insert(t);
                for (Budget b : budgets) db.budgetDao().insert(b);
                for (com.example.btlandroi.data.entity.Recurring r : recs) db.recurringDao().insert(r);
                for (com.example.btlandroi.data.entity.Goal g : goals) db.goalDao().insert(g);
            });
        } catch (RuntimeException e) {
            return R.string.backup_error_invalid;   // vi phạm khóa ngoại/trùng: transaction đã tự hủy
        }
        if (app != null) BudgetAlertStore.clearAll(app);
        return 0;
    }

    // ------------------------------------------------------------------ Luồng nền

    public void export(@NonNull java.util.function.Consumer<String> onDone) {
        AppExecutors.diskIO().execute(() -> {
            String s = exportSync();
            AppExecutors.mainThread().execute(() -> onDone.accept(s));
        });
    }

    public void restore(@Nullable String json, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = restoreSync(json);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }
}
