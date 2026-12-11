package com.example.btlandroi.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.data.repository.StatsRepository;
import com.example.btlandroi.util.Constants;
import com.example.btlandroi.util.PeriodUtils;
import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;

import java.util.List;

/**
 * ViewModel của Dashboard (T3.4). Chủ sở hữu: TV3.
 *
 * Luồng dữ liệu: month (khoảng tháng đang xem) → switchMap → các truy vấn của StatsRepository.
 * Đổi tháng chỉ cần setValue(month mới), mọi con số và danh sách tự cập nhật.
 * Thêm/sửa/xóa giao dịch ở màn khác cũng tự cập nhật vì Room phát lại LiveData khi bảng đổi.
 */
public class HomeViewModel extends AndroidViewModel {

    public static final int RECENT_LIMIT = 10;

    private final StatsRepository repo;
    private final MutableLiveData<Range> month = new MutableLiveData<>();

    /** Tháng đang xem. Fragment tự định dạng nhãn để nhãn theo ngôn ngữ hiện tại. */
    public final LiveData<Range> currentMonth;
    /** Mẫu giao dịch, sắp theo thói quen quanh giờ hiện tại (v4). */
    public final LiveData<List<com.example.btlandroi.data.model.TemplateDetail>> templates;
    private final com.example.btlandroi.data.repository.TemplateRepository templateRepo;
    public final LiveData<Long> income;
    public final LiveData<Long> expense;
    /** Chênh lệch thu − chi của tháng đang xem (có thể âm). */
    public final MediatorLiveData<Long> net = new MediatorLiveData<>();
    /** Tổng số dư mọi ví tại thời điểm hiện tại (không phụ thuộc tháng). */
    public final LiveData<Long> totalBalance;
    public final LiveData<List<TransactionDetail>> recent;

    public HomeViewModel(@NonNull Application app) {
        this(app, new StatsRepository(app));
    }

    HomeViewModel(@NonNull Application app, StatsRepository repo) {
        super(app);
        this.repo = repo;
        month.setValue(PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis()));

        currentMonth = month;
        templateRepo = new com.example.btlandroi.data.repository.TemplateRepository(app);
        templates = templateRepo.suggestedNow();
        income = Transformations.switchMap(month,
                r -> repo.sumByType(Constants.TYPE_INCOME, r.from, r.to));
        expense = Transformations.switchMap(month,
                r -> repo.sumByType(Constants.TYPE_EXPENSE, r.from, r.to));
        recent = Transformations.switchMap(month, r -> repo.recent(r.from, r.to, RECENT_LIMIT));
        totalBalance = repo.totalBalance();

        net.addSource(income, v -> recomputeNet());
        net.addSource(expense, v -> recomputeNet());
    }

    private void recomputeNet() {
        Long i = income.getValue(), e = expense.getValue();
        // Chỉ phát khi cả hai đã có giá trị, tránh hiển thị số sai trong tích tắc.
        if (i != null && e != null) net.setValue(i - e);
    }

    public void previousMonth() { shift(-1); }

    public void nextMonth() { shift(+1); }

    public void goToCurrentMonth() {
        month.setValue(PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis()));
    }

    private void shift(int delta) {
        Range r = month.getValue();
        if (r != null) month.setValue(PeriodUtils.shift(PeriodType.MONTH, r, delta));
    }

    /** Đang xem tháng hiện tại hay không (để ẩn nút "Về tháng này"). */
    public boolean isCurrentMonth() {
        Range r = month.getValue();
        return r != null && r.contains(System.currentTimeMillis());
    }

    public com.example.btlandroi.data.repository.TemplateRepository templateRepo() { return templateRepo; }

    public Range currentRange() {
        return month.getValue();
    }
}
