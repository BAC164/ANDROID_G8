package com.example.btlandroi.util;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Luồng chạy dùng chung (T1.6). Chủ sở hữu: TV1.
 *
 * - diskIO(): MỘT luồng nền duy nhất cho mọi thao tác GHI CSDL. Chạy tuần tự nên hai lần ghi
 *   không bao giờ chen nhau (ví dụ: xóa rồi hoàn tác luôn đúng thứ tự).
 * - mainThread(): đưa kết quả về luồng giao diện.
 *
 * Truy vấn trả LiveData KHÔNG cần đi qua đây: Room tự chạy chúng ở luồng nền.
 */
public final class AppExecutors {

    private static final ExecutorService DISK_IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "disk-io");
        t.setDaemon(true);
        return t;
    });

    private static final Executor MAIN = new Executor() {
        private final Handler handler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(@NonNull Runnable command) {
            handler.post(command);
        }
    };

    private AppExecutors() { }

    public static Executor diskIO() { return DISK_IO; }

    public static Executor mainThread() { return MAIN; }
}
