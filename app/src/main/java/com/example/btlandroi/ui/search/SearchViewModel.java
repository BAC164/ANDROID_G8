package com.example.btlandroi.ui.search;

import android.app.Application;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.model.TransactionDetail;
import com.example.btlandroi.data.repository.StatsRepository;
import com.example.btlandroi.util.CsvExporter;

import java.io.OutputStream;
import java.util.List;
import java.util.Objects;
import java.util.TimeZone;

/**
 * ViewModel màn Tìm kiếm và lọc (T3.8) + Xuất CSV (T3.9). Chủ sở hữu: TV3.
 *
 * - Gõ từ khóa được "debounce" 300 ms: chỉ truy vấn khi người dùng ngừng gõ,
 *   tránh chạy một truy vấn cho mỗi ký tự.
 * - Kết quả cùng kiểu TransactionDetail với màn danh sách của TV1, nên dùng lại được adapter.
 */
public class SearchViewModel extends AndroidViewModel {

    public static final long DEBOUNCE_MS = 300;

    /** Kết quả xuất CSV, dùng một lần (đọc xong thì gọi consumeExportResult). */
    public static final class ExportResult {
        public final boolean success;
        public final int rowCount;
        @Nullable public final Uri uri;

        ExportResult(boolean success, int rowCount, @Nullable Uri uri) {
            this.success = success; this.rowCount = rowCount; this.uri = uri;
        }
    }

    private final StatsRepository repo;
    private final MutableLiveData<SearchFilter> filter = new MutableLiveData<>(new SearchFilter());
    private final MutableLiveData<ExportResult> exportResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> exporting = new MutableLiveData<>(false);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingKeyword;
    private boolean initialized;

    public final LiveData<List<TransactionDetail>> results;

    public SearchViewModel(@NonNull Application app) {
        super(app);
        repo = new StatsRepository(app);
        results = Transformations.switchMap(filter, repo::search);
    }

    /** Nhận bộ lọc ban đầu từ màn Thống kê. Chỉ áp dụng lần đầu, không ghi đè khi xoay màn hình. */
    public void initFromArgs(@Nullable Bundle args) {
        if (initialized) return;
        initialized = true;
        if (args != null && !args.isEmpty()) filter.setValue(SearchFilter.fromArgs(args));
    }

    public LiveData<SearchFilter> getFilter() { return filter; }

    public SearchFilter currentFilter() {
        SearchFilter f = filter.getValue();
        return f == null ? new SearchFilter() : f;
    }

    /** Gọi mỗi khi chữ trong ô tìm kiếm đổi; truy vấn chạy sau 300 ms không gõ thêm. */
    public void setKeywordDebounced(@Nullable String keyword) {
        if (pendingKeyword != null) handler.removeCallbacks(pendingKeyword);
        pendingKeyword = () -> setKeywordNow(keyword);
        handler.postDelayed(pendingKeyword, DEBOUNCE_MS);
    }

    /** Bấm "Tìm" trên bàn phím: chạy ngay, bỏ qua debounce. */
    public void setKeywordNow(@Nullable String keyword) {
        if (pendingKeyword != null) handler.removeCallbacks(pendingKeyword);
        SearchFilter cur = currentFilter();
        if (Objects.equals(cur.keyword, keyword)) return;
        SearchFilter f = cur.copy();
        f.keyword = keyword;
        filter.setValue(f);
    }

    /** Áp dụng bộ lọc từ FilterBottomSheet (giữ nguyên từ khóa đang gõ). */
    public void applyFilters(@NonNull SearchFilter fromSheet) {
        SearchFilter f = fromSheet.copy();
        f.keyword = currentFilter().keyword;
        filter.setValue(f);
    }

    public void clearFilters() {
        SearchFilter f = new SearchFilter();
        f.keyword = currentFilter().keyword;
        filter.setValue(f);
    }

    public LiveData<List<StatsDao.Option>> categoryOptions(@Nullable Integer type) {
        return repo.categoryOptions(type);
    }

    public LiveData<List<StatsDao.Option>> walletOptions() {
        return repo.walletOptions();
    }

    // ------------------------------------------------------------------ Xuất CSV

    public LiveData<ExportResult> getExportResult() { return exportResult; }

    public LiveData<Boolean> isExporting() { return exporting; }

    public void consumeExportResult() { exportResult.setValue(null); }

    /**
     * Xuất TOÀN BỘ kết quả của bộ lọc hiện tại (không bị giới hạn 500 dòng như màn hình)
     * vào file người dùng vừa chọn qua Storage Access Framework. Chạy ở luồng nền.
     */
    public void exportCsv(@NonNull Uri uri) {
        exporting.setValue(true);
        repo.searchAll(currentFilter(), rows -> {
            boolean ok;
            try (OutputStream os = getApplication().getContentResolver().openOutputStream(uri, "wt")) {
                if (os == null) throw new java.io.IOException("Không mở được file");
                CsvExporter.write(os, rows, TimeZone.getDefault());
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            exporting.postValue(false);
            exportResult.postValue(new ExportResult(ok, rows.size(), ok ? uri : null));
        });
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacksAndMessages(null);
    }
}
