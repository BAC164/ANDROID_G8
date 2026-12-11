package com.example.btlandroi.ui.budget;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.entity.Budget;
import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.model.BudgetWithSpent;
import com.example.btlandroi.data.repository.BudgetRepository;

import java.util.Calendar;
import java.util.List;

/**
 * ViewModel màn Ngân sách (T4.6). Chủ sở hữu: TV4.
 * Trạng thái gốc là tháng đang xem; danh sách suy ra bằng switchMap, và "đã chi" tự cập nhật khi
 * thêm/sửa/xóa giao dịch ở bất kỳ đâu (Room phát lại LiveData khi bảng đổi).
 */
public class BudgetViewModel extends AndroidViewModel {

    /** Tháng đang xem: month 1–12. */
    public static final class Month {
        public final int month;
        public final int year;
        Month(int month, int year) { this.month = month; this.year = year; }
    }

    private final BudgetRepository repo;
    private final MutableLiveData<Month> current = new MutableLiveData<>();
    public final LiveData<List<BudgetWithSpent>> budgets;
    public final LiveData<List<Category>> categories;
    /** Ngân sách tổng và tổng chi của tháng đang xem (v4). */
    public final LiveData<com.example.btlandroi.data.entity.MonthBudget> monthBudget;
    public final LiveData<Long> monthSpent;

    public BudgetViewModel(@NonNull Application app) {
        super(app);
        repo = new BudgetRepository(app);
        Calendar c = Calendar.getInstance();
        current.setValue(new Month(c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)));
        budgets = Transformations.switchMap(current, m -> repo.getWithSpent(m.month, m.year));
        categories = repo.expenseCategories();
        monthBudget = Transformations.switchMap(current, m -> repo.monthBudget(m.month, m.year));
        monthSpent = Transformations.switchMap(current, m -> repo.monthSpent(m.month, m.year));
    }

    public LiveData<Month> getMonth() { return current; }

    public Month month() { return current.getValue(); }

    /** Chuyển tháng; delta = -1 (trước) hoặc +1 (sau). */
    public void shiftMonth(int delta) {
        Month m = month();
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(m.year, m.month - 1, 1);
        c.add(Calendar.MONTH, delta);
        current.setValue(new Month(c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)));
    }

    public void save(@NonNull Budget b, @NonNull BudgetRepository.Callback cb) { repo.save(b, cb); }

    public void delete(@NonNull Budget b, @NonNull Runnable onDone) { repo.delete(b, onDone); }

    public void saveMonthBudget(long limit, @NonNull Runnable onDone) {
        Month m = month();
        repo.saveMonthBudget(m.month, m.year, limit, onDone);
    }

    /** Khoảng thời gian của tháng đang xem. */
    public com.example.btlandroi.util.PeriodUtils.Range range() {
        Month m = month();
        return BudgetRepository.monthRange(m.month, m.year);
    }
}
