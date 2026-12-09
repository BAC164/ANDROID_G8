package com.example.btlandroi.ui.category;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.repository.CategoryRepository;
import com.example.btlandroi.util.Constants;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * ViewModel màn Danh mục (T2.5). Chủ sở hữu: TV2.
 * Trạng thái gốc là loại đang xem (Chi/Thu); danh sách suy ra bằng switchMap nên chuyển tab là
 * truy vấn lại, thêm/sửa/xóa tự cập nhật.
 */
public class CategoryViewModel extends AndroidViewModel {

    private final CategoryRepository repo;
    private final MutableLiveData<Integer> type = new MutableLiveData<>(Constants.TYPE_EXPENSE);
    public final LiveData<List<Category>> categories;

    public CategoryViewModel(@NonNull Application app) {
        super(app);
        repo = new CategoryRepository(app);
        categories = Transformations.switchMap(type, repo::getByType);
    }

    public int getType() {
        Integer t = type.getValue();
        return t == null ? Constants.TYPE_EXPENSE : t;
    }

    public void setType(int t) {
        if (t != getType()) type.setValue(t);
    }

    public void save(@NonNull Category c, @NonNull CategoryRepository.Callback cb) { repo.save(c, cb); }

    public void delete(@NonNull Category c, long moveTo, @NonNull CategoryRepository.Callback cb) {
        repo.delete(c, moveTo, cb);
    }

    public void countTransactions(long id, @NonNull IntConsumer cb) { repo.countTransactions(id, cb); }

    public void otherCategories(@NonNull Category c, @NonNull Consumer<List<Category>> cb) {
        repo.otherCategories(c, cb);
    }
}
