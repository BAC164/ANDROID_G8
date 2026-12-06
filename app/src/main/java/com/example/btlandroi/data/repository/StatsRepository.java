package com.example.btlandroi.data.repository;

import android.app.Application;

import androidx.lifecycle.LiveData;

import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.ui.search.SearchFilter;
import com.example.btlandroi.util.AppExecutors;

import java.util.List;
import java.util.function.Consumer;

/**
 * Cổng truy cập dữ liệu thống kê cho tầng ViewModel. Chủ sở hữu: TV3.
 *
 * Hai hàm đầu là "điểm giao tiếp bắt buộc" đã chốt ở mục A.4 của kế hoạch:
 *   LiveData<Long> sumByType(int type, long from, long to)
 *   LiveData<List<CategoryTotal>> sumByCategory(int type, long from, long to)
 * TV4 (ngân sách) và các thành viên khác có thể gọi trực tiếp hai hàm này.
 */
public class StatsRepository {

    /** Giới hạn số dòng hiển thị trên màn tìm kiếm (xuất CSV thì không giới hạn). */
    public static final int SEARCH_LIMIT = 500;

    private final StatsDao dao;

    public StatsRepository(Application app) {
        this(AppDatabase.getInstance(app).statsDao());
    }

    /** Dùng trong test: truyền DAO của database in-memory. */
    public StatsRepository(StatsDao dao) {
        this.dao = dao;
    }

    // ------------------------------------------------------------------ Hợp đồng A.4

    public LiveData<Long> sumByType(int type, long from, long to) {
        return dao.sumByType(type, from, to);
    }

    public LiveData<List<CategoryTotal>> sumByCategory(int type, long from, long to) {
        return dao.sumByCategory(type, from, to);
    }

    // ------------------------------------------------------------------ Biểu đồ cột, dashboard

    /** Thu – chi theo tháng hoặc theo ngày. Kết quả CHƯA điền 0 cho ô trống (xem StatsMath.fillBuckets). */
    public LiveData<List<MonthTotal>> series(boolean byMonth, long from, long to) {
        return byMonth ? dao.sumByMonth(from, to) : dao.sumByDay(from, to);
    }

    public LiveData<Long> totalBalance() {
        return dao.totalBalance();
    }

    public LiveData<List<TransactionDetail>> recent(long from, long to, int limit) {
        return dao.recentInRange(from, to, limit);
    }

    // ------------------------------------------------------------------ Tìm kiếm, xuất CSV

    public LiveData<List<TransactionDetail>> search(SearchFilter f) {
        return dao.search(f.likeKeyword(), f.type, f.categoryId, f.walletId,
                f.minAmount, f.maxAmount, f.from, f.to, SEARCH_LIMIT);
    }

    /** Lấy TOÀN BỘ kết quả của bộ lọc ở luồng nền; callback cũng chạy ở luồng nền. */
    public void searchAll(SearchFilter f, Consumer<List<TransactionDetail>> callback) {
        AppExecutors.diskIO().execute(() -> callback.accept(
                dao.searchSync(f.likeKeyword(), f.type, f.categoryId, f.walletId,
                        f.minAmount, f.maxAmount, f.from, f.to)));
    }

    public LiveData<List<StatsDao.Option>> categoryOptions(Integer type) {
        return dao.categoryOptions(type);
    }

    public LiveData<List<StatsDao.Option>> walletOptions() {
        return dao.walletOptions();
    }
}
