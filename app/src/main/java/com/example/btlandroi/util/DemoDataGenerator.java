package com.example.btlandroi.util;

import android.app.Application;
import android.os.SystemClock;
import android.util.Log;

import com.example.btlandroi.data.dao.StatsDao;
import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.TransactionEntity;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Sinh dữ liệu giao dịch mẫu và đo thời gian truy vấn (T3.10). Chủ sở hữu: TV3.
 *
 * CHỈ dùng trong bản debug: HomeFragment chỉ gắn lối vào (nhấn giữ tiêu đề) khi app có cờ
 * FLAG_DEBUGGABLE, nên bản release không bao giờ gọi tới lớp này.
 *
 * Dữ liệu sinh ra trải đều 12 tháng gần nhất, ~85% là chi, số tiền làm tròn nghìn đồng,
 * chỉ dùng danh mục KHÔNG phải hệ thống, nên khớp với cách app thật được dùng.
 */
public final class DemoDataGenerator {

    public static final int DEFAULT_COUNT = 2000;
    private static final String TAG = "DemoData";
    private static final String[] NOTES = {
            "Ăn sáng", "Cà phê", "Đổ xăng", "Mua sách", "Tiền điện", "Đi chợ",
            "Xem phim", "Grab", "Trà sữa", "Lương", "Thưởng", "Học phí", null, null
    };

    private DemoDataGenerator() { }

    /** Chạy ở luồng nền; {@code onDone} nhận chuỗi báo cáo và cũng chạy ở luồng nền. */
    public static void generate(Application app, int count, Consumer<String> onDone) {
        AppExecutors.diskIO().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            StatsDao stats = db.statsDao();
            List<Long> expenseCats = stats.categoryIdsSync(Constants.TYPE_EXPENSE);
            List<Long> incomeCats = stats.categoryIdsSync(Constants.TYPE_INCOME);
            List<Long> wallets = stats.walletIdsSync();
            if (expenseCats.isEmpty() || incomeCats.isEmpty() || wallets.isEmpty()) {
                onDone.accept("Chưa có danh mục/ví mặc định, không sinh được dữ liệu.");
                return;
            }

            Random rnd = new Random(42); // cố định seed để demo lặp lại được
            long now = System.currentTimeMillis();
            long yearMs = 365L * 24 * 60 * 60 * 1000;

            long t0 = SystemClock.elapsedRealtime();
            db.runInTransaction(() -> {
                for (int i = 0; i < count; i++) {
                    TransactionEntity t = new TransactionEntity();
                    boolean income = rnd.nextInt(100) < 15;
                    t.type = income ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
                    t.categoryId = pick(income ? incomeCats : expenseCats, rnd);
                    t.walletId = pick(wallets, rnd);
                    t.amount = income ? (1_000 + rnd.nextInt(15_000)) * 1_000L
                                      : (10 + rnd.nextInt(990)) * 1_000L;
                    t.date = now - (long) (rnd.nextDouble() * yearMs);
                    t.note = NOTES[rnd.nextInt(NOTES.length)];
                    db.transactionDao().insert(t);
                }
            });
            long insertMs = SystemClock.elapsedRealtime() - t0;

            String report = benchmark(stats, now) + String.format(Locale.ROOT,
                    " | chèn %d bản ghi: %d ms", count, insertMs);
            Log.i(TAG, report);
            onDone.accept(report);
        });
    }

    /** Đo thời gian các truy vấn nặng nhất của màn Thống kê trên dữ liệu hiện có. */
    public static String benchmark(StatsDao stats, long now) {
        PeriodUtils.Range year = PeriodUtils.of(PeriodUtils.PeriodType.YEAR, now);
        PeriodUtils.Range month = PeriodUtils.of(PeriodUtils.PeriodType.MONTH, now);

        long t0 = SystemClock.elapsedRealtime();
        stats.sumByMonthSync(year.from, year.to);
        long t1 = SystemClock.elapsedRealtime();
        stats.sumByCategorySync(Constants.TYPE_EXPENSE, year.from, year.to);
        long t2 = SystemClock.elapsedRealtime();
        stats.sumByDaySync(month.from, month.to);
        stats.sumByTypeSync(Constants.TYPE_EXPENSE, month.from, month.to);
        long t3 = SystemClock.elapsedRealtime();
        stats.searchSync(null, null, null, null, null, null, null, null);
        long t4 = SystemClock.elapsedRealtime();

        return String.format(Locale.ROOT,
                "%d giao dịch | theo tháng %d ms, theo danh mục %d ms, tháng này %d ms, tìm tất cả %d ms",
                stats.countTransactionsSync(), t1 - t0, t2 - t1, t3 - t2, t4 - t3);
    }

    private static long pick(List<Long> ids, Random rnd) {
        return ids.get(rnd.nextInt(ids.size()));
    }
}
