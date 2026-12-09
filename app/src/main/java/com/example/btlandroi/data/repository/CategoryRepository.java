package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;

import com.example.btlandroi.R;
import com.example.btlandroi.data.dao.CategoryDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.ui.common.NameRules;
import com.example.btlandroi.util.AppExecutors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Cổng dữ liệu danh mục (T2.5 – T2.7). Chủ sở hữu: TV2.
 * Mọi hàm ghi chạy trên diskIO; callback luôn được gọi ở luồng chính (0 = thành công,
 * khác 0 = id chuỗi báo lỗi).
 */
public class CategoryRepository {

    public interface Callback {
        void onResult(@StringRes int errorRes);
    }

    private final AppDatabase db;
    private final CategoryDao dao;

    public CategoryRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public CategoryRepository(AppDatabase db) {
        this.db = db;
        this.dao = db.categoryDao();
    }

    public LiveData<List<Category>> getByType(int type) {
        return dao.getByType(type);
    }

    /** Thêm (id = 0) hoặc sửa. Loại danh mục không đổi được khi sửa. */
    public void save(@NonNull Category c, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = saveSync(c);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    public int saveSync(Category c) {
        c.name = NameRules.clean(c.name);
        List<String> others = new ArrayList<>();
        for (Category x : dao.getByTypeSync(c.type)) {
            if (x.id != c.id) others.add(x.name);
        }
        int err = NameRules.validate(c.name, others);
        if (err != 0) return err;
        if (c.id == 0) {
            c.id = dao.insert(c);
        } else {
            Category old = dao.getByIdSync(c.id);
            if (old == null) return R.string.category_error_not_found;
            if (old.isSystem) return R.string.category_error_system;
            c.type = old.type;
            c.isSystem = false;
            dao.update(c);
        }
        return 0;
    }

    /** Số giao dịch đang dùng danh mục (để hỏi người dùng trước khi xóa). */
    public void countTransactions(long id, @NonNull IntConsumer cb) {
        AppExecutors.diskIO().execute(() -> {
            int n = dao.countTransactions(id);
            AppExecutors.mainThread().execute(() -> cb.accept(n));
        });
    }

    /** Danh mục cùng loại, trừ chính nó: đích để chuyển giao dịch sang. */
    public void otherCategories(@NonNull Category c, @NonNull java.util.function.Consumer<List<Category>> cb) {
        AppExecutors.diskIO().execute(() -> {
            List<Category> list = new ArrayList<>();
            for (Category x : dao.getByTypeSync(c.type)) if (x.id != c.id) list.add(x);
            AppExecutors.mainThread().execute(() -> cb.accept(list));
        });
    }

    /**
     * Xóa danh mục. Còn giao dịch thì BẮT BUỘC có moveToId (> 0) để chuyển chúng đi trước;
     * không có thì từ chối. Toàn bộ nằm trong một transaction của Room: lỗi giữa chừng không để
     * lại dữ liệu lệch.
     */
    public void delete(@NonNull Category c, long moveToId, @NonNull Callback cb) {
        AppExecutors.diskIO().execute(() -> {
            int err = deleteSync(c, moveToId);
            AppExecutors.mainThread().execute(() -> cb.onResult(err));
        });
    }

    public int deleteSync(Category c, long moveToId) {
        int[] err = {0};
        db.runInTransaction(() -> {
            Category cur = dao.getByIdSync(c.id);
            if (cur == null) { err[0] = R.string.category_error_not_found; return; }
            if (cur.isSystem) { err[0] = R.string.category_error_system; return; }
            if (dao.countTransactions(cur.id) > 0) {
                Category dest = moveToId > 0 ? dao.getByIdSync(moveToId) : null;
                if (dest == null || dest.isSystem || dest.type != cur.type || dest.id == cur.id) {
                    err[0] = R.string.category_error_in_use;
                    return;
                }
                dao.moveTransactions(cur.id, dest.id);
            }
            dao.deleteBudgetsOf(cur.id);
            dao.delete(cur);
        });
        return err[0];
    }
}
