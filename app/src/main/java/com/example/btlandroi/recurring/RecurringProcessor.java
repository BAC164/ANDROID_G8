package com.example.btlandroi.recurring;

import androidx.annotation.NonNull;

import com.example.btlandroi.data.db.AppDatabase;
import com.example.btlandroi.data.entity.Recurring;
import com.example.btlandroi.data.entity.TransactionEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * Tạo giao dịch thật cho các quy tắc định kỳ đã đến hạn (kể cả những lần bỏ lỡ khi app không chạy).
 * Mỗi quy tắc xử lý trong MỘT transaction CSDL: không bao giờ tạo giao dịch mà quên đẩy nextDue
 * (gây trùng lặp ở lần chạy sau) hay ngược lại.
 */
public final class RecurringProcessor {

    /** Chặn vòng lặp vô hạn khi nextDue quá xa trong quá khứ (một quy tắc hằng ngày ~ 1 năm). */
    static final int MAX_CATCH_UP = 366;

    private RecurringProcessor() { }

    /** @return các giao dịch vừa tạo (để gọi kiểm tra ngân sách cho khoản chi). */
    @NonNull
    public static List<TransactionEntity> processSync(@NonNull AppDatabase db, long now, @NonNull TimeZone tz) {
        List<TransactionEntity> created = new ArrayList<>();
        for (Recurring due : db.recurringDao().dueSync(now)) {
            db.runInTransaction(() -> {
                Recurring r = db.recurringDao().getByIdSync(due.id);   // đọc lại trong transaction
                if (r == null || !r.active) return;
                int n = 0;
                while (r.nextDue <= now && n++ < MAX_CATCH_UP) {
                    TransactionEntity t = new TransactionEntity();
                    t.amount = r.amount;
                    t.type = r.type;
                    t.categoryId = r.categoryId;
                    t.walletId = r.walletId;
                    t.date = r.nextDue;
                    t.note = r.note;
                    t.id = db.transactionDao().insert(t);
                    created.add(t);
                    r.nextDue = RecurrenceRules.next(r.nextDue, r.frequency, r.anchorDay, tz);
                }
                if (r.nextDue <= now) {          // quá MAX_CATCH_UP: nhảy thẳng tới tương lai
                    while (r.nextDue <= now) {
                        r.nextDue = RecurrenceRules.next(r.nextDue, r.frequency, r.anchorDay, tz);
                    }
                }
                db.recurringDao().update(r);
            });
        }
        return created;
    }
}
