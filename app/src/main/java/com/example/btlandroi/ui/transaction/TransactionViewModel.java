package com.example.btlandroi.ui.transaction;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.data.repository.TransactionRepository;
import com.example.btlandroi.util.PeriodUtils;
import com.example.btlandroi.util.PeriodUtils.PeriodType;
import com.example.btlandroi.util.PeriodUtils.Range;

import java.util.List;

/**
 * ViewModel màn danh sách giao dịch (T1.8, T1.10). Chủ sở hữu: TV1.
 *
 * Trạng thái gốc chỉ là kỳ đang xem; danh sách suy ra bằng switchMap nên đổi kỳ là tự truy vấn lại,
 * và thêm/sửa/xóa ở bất kỳ đâu cũng tự cập nhật (Room phát lại LiveData khi bảng đổi).
 */
public class TransactionViewModel extends AndroidViewModel {

    /** Kỳ đang xem: loại kỳ + khoảng thời gian (dùng với PeriodSelectorView của TV3). */
    public static final class Period {
        @NonNull public final PeriodType type;
        @NonNull public final Range range;

        public Period(@NonNull PeriodType type, @NonNull Range range) {
            this.type = type;
            this.range = range;
        }
    }

    private final TransactionRepository repo;
    private final MutableLiveData<Period> period = new MutableLiveData<>();
    /** Toàn bộ giao dịch trong kỳ (chưa lọc). */
    public final LiveData<List<TransactionDetail>> transactions;
    private final MutableLiveData<TransactionFilter> filter = new MutableLiveData<>(TransactionFilter.NONE);
    /** Giao dịch trong kỳ sau khi áp bộ lọc: màn hình hiển thị danh sách này. */
    public final androidx.lifecycle.MediatorLiveData<List<TransactionDetail>> shown =
            new androidx.lifecycle.MediatorLiveData<>();

    /** Bản sao giao dịch vừa xóa, giữ trong bộ nhớ để hoàn tác (T1.10). */
    @Nullable private TransactionEntity lastDeleted;

    public TransactionViewModel(@NonNull Application app) {
        super(app);
        repo = new TransactionRepository(app);
        period.setValue(new Period(PeriodType.MONTH,
                PeriodUtils.of(PeriodType.MONTH, System.currentTimeMillis())));
        transactions = Transformations.switchMap(period,
                p -> repo.getByRange(p.range.from, p.range.to));
        shown.addSource(transactions, list -> shown.setValue(currentFilter().apply(list)));
        shown.addSource(filter, f -> shown.setValue(f.apply(transactions.getValue())));
    }

    @NonNull
    public TransactionFilter currentFilter() {
        TransactionFilter f = filter.getValue();
        return f == null ? TransactionFilter.NONE : f;
    }

    public void setFilter(@NonNull TransactionFilter f) { filter.setValue(f); }

    /** Danh mục (không gồm hệ thống) và ví để chọn trong hộp thoại lọc; callback ở luồng chính. */
    public void loadFilterOptions(@NonNull java.util.function.BiConsumer<
            List<com.example.btlandroi.data.entity.Category>,
            List<com.example.btlandroi.data.entity.Wallet>> cb) {
        repo.loadFilterOptions(cb);
    }

    public LiveData<Period> getPeriod() { return period; }

    public void setPeriod(@NonNull PeriodType type, @NonNull Range range) {
        period.setValue(new Period(type, range));
    }

    // ------------------------------------------------------------------ Xóa và hoàn tác (T1.10)

    public void delete(@NonNull TransactionEntity t) {
        lastDeleted = new TransactionEntity(t);
        repo.delete(t, null);
    }

    /** Chèn lại đúng bản ghi vừa xóa (giữ nguyên id). Gọi nhiều lần cũng chỉ chèn một lần. */
    public void undoDelete() {
        TransactionEntity copy = lastDeleted;
        lastDeleted = null;
        if (copy != null) repo.insert(copy, null);
    }

    /** Snackbar đã đóng mà không bấm hoàn tác: bỏ bản sao. */
    /** Xóa cả cặp chuyển khoản; callback chạy ở luồng nền. */
    public void deleteTransfer(long transferId, java.util.function.Consumer<Integer> done) {
        repo.deleteTransfer(transferId, done);
    }

    public void forgetDeleted() {
        lastDeleted = null;
    }
}
