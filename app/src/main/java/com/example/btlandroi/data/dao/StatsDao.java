package com.example.btlandroi.data.dao;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import com.example.btlandroi.data.model.CategoryTotal;
import com.example.btlandroi.data.model.MonthTotal;
import com.example.btlandroi.data.model.TransactionDetail;

import java.util.List;

/**
 * Truy vấn tổng hợp (SUM, GROUP BY) và tìm kiếm/lọc giao dịch. Chủ sở hữu: TV3.
 *
 * Quy ước chung cho mọi truy vấn trong file này:
 *  - Tiền là long (đồng), ngày là long (epoch milliseconds).
 *  - Khoảng thời gian [from, to] là KHOẢNG ĐÓNG: to = 23:59:59.999 của ngày cuối (xem PeriodUtils).
 *  - Truy vấn THỐNG KÊ luôn loại giao dịch thuộc danh mục hệ thống (c.isSystem = 0),
 *    tức các giao dịch "Chuyển khoản" giữa hai ví (hợp đồng A.1 trong kế hoạch).
 *  - Truy vấn TÌM KIẾM thì KHÔNG loại, vì người dùng vẫn cần tìm thấy giao dịch chuyển ví.
 *  - Gom theo ngày/tháng dùng 'localtime' để khớp giờ Việt Nam (UTC+7) trên máy;
 *    nếu không có 'localtime', giao dịch lúc 00:30 sẽ bị tính vào ngày hôm trước.
 *
 * Mọi hàm trả LiveData được Room tự chạy ở luồng nền và tự phát lại khi bảng thay đổi.
 * Các hàm *Sync chỉ được gọi từ luồng nền (AppExecutors.diskIO()) hoặc trong test.
 */
@Dao
public interface StatsDao {

    /** Lựa chọn đơn giản (id, tên) cho các ô chọn trong bộ lọc. */
    class Option {
        public long id;
        public String name;

        @Override public String toString() { return name; } // để ArrayAdapter hiển thị tên
    }

    // ------------------------------------------------------------------ 1. Tổng theo loại

    @Query("SELECT COALESCE(SUM(t.amountVnd), 0) FROM transactions t " +
           "JOIN categories c ON t.categoryId = c.id " +
           "WHERE t.type = :type AND c.isSystem = 0 AND t.date BETWEEN :from AND :to")
    LiveData<Long> sumByType(int type, long from, long to);

    @Query("SELECT COALESCE(SUM(t.amountVnd), 0) FROM transactions t " +
           "JOIN categories c ON t.categoryId = c.id " +
           "WHERE t.type = :type AND c.isSystem = 0 AND t.date BETWEEN :from AND :to")
    long sumByTypeSync(int type, long from, long to);

    // ------------------------------------------------------------------ 2. Tổng theo danh mục

    @Query("SELECT c.id AS categoryId, c.name AS name, c.iconName AS iconName, " +
           "c.colorCode AS color, SUM(t.amountVnd) AS total " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE t.type = :type AND c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY c.id ORDER BY total DESC, c.name ASC")
    LiveData<List<CategoryTotal>> sumByCategory(int type, long from, long to);

    @Query("SELECT c.id AS categoryId, c.name AS name, c.iconName AS iconName, " +
           "c.colorCode AS color, SUM(t.amountVnd) AS total " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE t.type = :type AND c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY c.id ORDER BY total DESC, c.name ASC")
    List<CategoryTotal> sumByCategorySync(int type, long from, long to);

    // ------------------------------------------------------------------ 3. Thu – chi theo tháng

    @Query("SELECT strftime('%Y-%m', t.date / 1000, 'unixepoch', 'localtime') AS period, " +
           "SUM(CASE WHEN t.type = 1 THEN t.amountVnd ELSE 0 END) AS income, " +
           "SUM(CASE WHEN t.type = 0 THEN t.amountVnd ELSE 0 END) AS expense " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY period ORDER BY period")
    LiveData<List<MonthTotal>> sumByMonth(long from, long to);

    @Query("SELECT strftime('%Y-%m', t.date / 1000, 'unixepoch', 'localtime') AS period, " +
           "SUM(CASE WHEN t.type = 1 THEN t.amountVnd ELSE 0 END) AS income, " +
           "SUM(CASE WHEN t.type = 0 THEN t.amountVnd ELSE 0 END) AS expense " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY period ORDER BY period")
    List<MonthTotal> sumByMonthSync(long from, long to);

    // ------------------------------------------------------------------ 4. Thu – chi theo ngày

    @Query("SELECT strftime('%Y-%m-%d', t.date / 1000, 'unixepoch', 'localtime') AS period, " +
           "SUM(CASE WHEN t.type = 1 THEN t.amountVnd ELSE 0 END) AS income, " +
           "SUM(CASE WHEN t.type = 0 THEN t.amountVnd ELSE 0 END) AS expense " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY period ORDER BY period")
    LiveData<List<MonthTotal>> sumByDay(long from, long to);

    @Query("SELECT strftime('%Y-%m-%d', t.date / 1000, 'unixepoch', 'localtime') AS period, " +
           "SUM(CASE WHEN t.type = 1 THEN t.amountVnd ELSE 0 END) AS income, " +
           "SUM(CASE WHEN t.type = 0 THEN t.amountVnd ELSE 0 END) AS expense " +
           "FROM transactions t JOIN categories c ON t.categoryId = c.id " +
           "WHERE c.isSystem = 0 AND t.date BETWEEN :from AND :to " +
           "GROUP BY period ORDER BY period")
    List<MonthTotal> sumByDaySync(long from, long to);

    // ------------------------------------------------------------------ 5. Tổng tài sản

    /**
     * Tổng số dư mọi ví = Σ số dư ban đầu + Σ thu − Σ chi (tính động, không lưu cột balance).
     * Ở đây KHÔNG loại "Chuyển khoản": một lần chuyển gồm 1 chi + 1 thu cùng số tiền nên tự triệt tiêu.
     */
    /**
     * Số dư ban đầu của ví quy ra VND theo tỷ giá hiện tại của ví; giao dịch thì theo amountVnd
     * (tỷ giá lúc giao dịch). Chuyển khoản giữa hai ví khác loại tiền ghi cùng amountVnd cho
     * hai nửa nên vẫn triệt tiêu.
     */
    String TOTAL_BALANCE = "SELECT (SELECT COALESCE(SUM(CAST(ROUND(initialBalance * rateToVnd / " +
           "(CASE decimals WHEN 0 THEN 1.0 WHEN 1 THEN 10.0 WHEN 2 THEN 100.0 ELSE 1000.0 END)) AS INTEGER)), 0) FROM wallets) + " +
           "(SELECT COALESCE(SUM(CASE WHEN type = 1 THEN amountVnd ELSE -amountVnd END), 0) FROM transactions)";

    @Query(TOTAL_BALANCE)
    LiveData<Long> totalBalance();

    @Query(TOTAL_BALANCE)
    long totalBalanceSync();

    // ------------------------------------------------------------------ 6. Giao dịch gần nhất

    @Query("SELECT t.*, c.name AS categoryName, c.iconName AS categoryIcon, " +
           "c.colorCode AS categoryColor, c.isSystem AS categoryIsSystem, w.name AS walletName, " +
           "w.currency AS walletCurrency " +
           "FROM transactions t " +
           "JOIN categories c ON t.categoryId = c.id " +
           "JOIN wallets w ON t.walletId = w.id " +
           "WHERE t.date BETWEEN :from AND :to " +
           "ORDER BY t.date DESC, t.id DESC LIMIT :limit")
    LiveData<List<TransactionDetail>> recentInRange(long from, long to, int limit);

    // ------------------------------------------------------------------ 7. Tìm kiếm và lọc

    /**
     * Một câu truy vấn duy nhất cho mọi tổ hợp bộ lọc: tham số nào null thì điều kiện đó
     * luôn đúng (":x IS NULL OR ..."). Cách này an toàn với SQL injection vì Room bind
     * tham số, không ghép chuỗi SQL.
     *
     * @param kw từ khóa ĐÃ escape ký tự % _ \ (SearchFilter.escapeLike), tìm trong ghi chú
     *           và tên danh mục. LIKE của SQLite chỉ không phân biệt hoa/thường với chữ ASCII.
     */
    @Query("SELECT t.*, c.name AS categoryName, c.iconName AS categoryIcon, " +
           "c.colorCode AS categoryColor, c.isSystem AS categoryIsSystem, w.name AS walletName, " +
           "w.currency AS walletCurrency " +
           "FROM transactions t " +
           "JOIN categories c ON t.categoryId = c.id " +
           "JOIN wallets w ON t.walletId = w.id " +
           "WHERE (:kw IS NULL OR t.note LIKE '%' || :kw || '%' ESCAPE '\\' " +
           "                 OR c.name LIKE '%' || :kw || '%' ESCAPE '\\' " +
           "                 OR t.tags LIKE '%' || :kw || '%' ESCAPE '\\') " +
           "AND (:type IS NULL OR t.type = :type) " +
           "AND (:categoryId IS NULL OR t.categoryId = :categoryId) " +
           "AND (:walletId IS NULL OR t.walletId = :walletId) " +
           "AND (:minAmount IS NULL OR t.amountVnd >= :minAmount) " +
           "AND (:maxAmount IS NULL OR t.amountVnd <= :maxAmount) " +
           "AND (:from IS NULL OR t.date >= :from) " +
           "AND (:to IS NULL OR t.date <= :to) " +
           "ORDER BY t.date DESC, t.id DESC LIMIT :limit")
    LiveData<List<TransactionDetail>> search(@Nullable String kw, @Nullable Integer type,
                                             @Nullable Long categoryId, @Nullable Long walletId,
                                             @Nullable Long minAmount, @Nullable Long maxAmount,
                                             @Nullable Long from, @Nullable Long to, int limit);

    /** Giống search() nhưng đồng bộ và không giới hạn số dòng: dùng khi xuất CSV. */
    @Query("SELECT t.*, c.name AS categoryName, c.iconName AS categoryIcon, " +
           "c.colorCode AS categoryColor, c.isSystem AS categoryIsSystem, w.name AS walletName, " +
           "w.currency AS walletCurrency " +
           "FROM transactions t " +
           "JOIN categories c ON t.categoryId = c.id " +
           "JOIN wallets w ON t.walletId = w.id " +
           "WHERE (:kw IS NULL OR t.note LIKE '%' || :kw || '%' ESCAPE '\\' " +
           "                 OR c.name LIKE '%' || :kw || '%' ESCAPE '\\' " +
           "                 OR t.tags LIKE '%' || :kw || '%' ESCAPE '\\') " +
           "AND (:type IS NULL OR t.type = :type) " +
           "AND (:categoryId IS NULL OR t.categoryId = :categoryId) " +
           "AND (:walletId IS NULL OR t.walletId = :walletId) " +
           "AND (:minAmount IS NULL OR t.amountVnd >= :minAmount) " +
           "AND (:maxAmount IS NULL OR t.amountVnd <= :maxAmount) " +
           "AND (:from IS NULL OR t.date >= :from) " +
           "AND (:to IS NULL OR t.date <= :to) " +
           "ORDER BY t.date DESC, t.id DESC")
    List<TransactionDetail> searchSync(@Nullable String kw, @Nullable Integer type,
                                       @Nullable Long categoryId, @Nullable Long walletId,
                                       @Nullable Long minAmount, @Nullable Long maxAmount,
                                       @Nullable Long from, @Nullable Long to);

    // ------------------------------------------------------------------ 8. Dữ liệu cho bộ lọc

    /** Danh mục người dùng chọn được trong bộ lọc; type null = mọi loại. */
    @Query("SELECT id, name FROM categories WHERE (:type IS NULL OR type = :type) " +
           "ORDER BY type, name")
    LiveData<List<Option>> categoryOptions(@Nullable Integer type);

    @Query("SELECT id, name FROM wallets ORDER BY name")
    LiveData<List<Option>> walletOptions();

    // ------------------------------------------------------------------ 9. Dùng cho dữ liệu demo

    @Query("SELECT id FROM categories WHERE type = :type AND isSystem = 0")
    List<Long> categoryIdsSync(int type);

    @Query("SELECT id FROM wallets")
    List<Long> walletIdsSync();

    @Query("SELECT COUNT(*) FROM transactions")
    int countTransactionsSync();
}
