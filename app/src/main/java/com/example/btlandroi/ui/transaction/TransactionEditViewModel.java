package com.example.btlandroi.ui.transaction;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.util.AppExecutors;
import com.example.btlandroi.data.repository.TransactionRepository;
import com.example.btlandroi.notification.BudgetChecker;
import com.example.btlandroi.util.Constants;

import java.util.List;

/**
 * ViewModel form thêm/sửa giao dịch (T1.9, T1.11). Chủ sở hữu: TV1.
 *
 * Giữ các lựa chọn không nằm trong ô nhập chữ (loại, danh mục, ví, ngày giờ) để sống qua
 * xoay màn hình. Ô số tiền và ghi chú là EditText có id nên Android tự giữ nội dung.
 */
public class TransactionEditViewModel extends AndroidViewModel {

    private static final String TAG = "TransactionEdit";

    public enum Status { EDITING, LOADING, NOT_FOUND, SAVING, SAVED }

    private final TransactionRepository repo;

    private final MutableLiveData<Integer> type = new MutableLiveData<>(Constants.TYPE_EXPENSE);
    private final MutableLiveData<Long> date = new MutableLiveData<>(System.currentTimeMillis());
    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.EDITING);
    private final MutableLiveData<TransactionForm.Result> errors = new MutableLiveData<>();
    /** Phát MỘT lần khi tải xong giao dịch cần sửa, để Fragment điền số tiền và ghi chú. */
    private final MutableLiveData<TransactionForm> loaded = new MutableLiveData<>();

    /** Phát số dư dự kiến (âm) khi khoản chi làm ví âm; Fragment hỏi xác nhận rồi gọi save(..., true). */
    private final MutableLiveData<Long> negativeWarning = new MutableLiveData<>();

    public final LiveData<List<Category>> categories;
    public final LiveData<List<Wallet>> wallets;

    private long editingId;
    /** Liên kết vay nợ của giao dịch đang sửa (giữ nguyên khi lưu). */
    private long editingDebtId;
    /** Thẻ gần đây để gợi ý dưới ô Thẻ. */
    private final MutableLiveData<List<String>> recentTags = new MutableLiveData<>();
    private boolean started;
    @Nullable private Long categoryId;
    @Nullable private Long walletId;

    public TransactionEditViewModel(@NonNull Application app) {
        super(app);
        repo = new TransactionRepository(app);
        categories = Transformations.switchMap(type, repo::pickableCategories);
        wallets = repo.pickableWallets();
    }

    /** Gọi trong onViewCreated; chỉ có tác dụng lần đầu (không tải lại khi xoay màn hình). */
    public void start(long transactionId) {
        if (started) return;
        started = true;
        editingId = transactionId;
        if (transactionId <= 0) return;

        status.setValue(Status.LOADING);
        repo.loadById(transactionId, t -> {
            if (t == null) {
                status.postValue(Status.NOT_FOUND);
                return;
            }
            TransactionForm f = TransactionForm.from(t);
            categoryId = f.categoryId;
            walletId = f.walletId;
            editingDebtId = f.debtId;
            type.postValue(f.type);
            date.postValue(f.date);
            loaded.postValue(f);
            status.postValue(Status.EDITING);
        });
    }

    // ------------------------------------------------------------------ Trạng thái cho giao diện

    public boolean isEditMode() { return editingId > 0; }

    public LiveData<Integer> getType() { return type; }

    public LiveData<Long> getDate() { return date; }

    public LiveData<Status> getStatus() { return status; }

    public LiveData<TransactionForm.Result> getErrors() { return errors; }

    public LiveData<TransactionForm> getLoaded() { return loaded; }

    public LiveData<Long> getNegativeWarning() { return negativeWarning; }

    public LiveData<List<String>> getRecentTags() {
        if (recentTags.getValue() == null) {
            repo.loadRecentTags(8, recentTags::postValue);
        }
        return recentTags;
    }

    public void consumeNegativeWarning() { negativeWarning.setValue(null); }

    public void consumeLoaded() { loaded.setValue(null); }

    @Nullable public Long getCategoryId() { return categoryId; }

    @Nullable public Long getWalletId() { return walletId; }

    // ------------------------------------------------------------------ Thao tác của người dùng

    public void setType(int t) {
        Integer cur = type.getValue();
        if (cur != null && cur == t) return;
        categoryId = null;          // danh mục thu không dùng được cho chi và ngược lại
        type.setValue(t);
    }

    public void setCategoryId(@Nullable Long id) { categoryId = id; }

    public void setWalletId(@Nullable Long id) { walletId = id; }

    public void setDate(long millis) { date.setValue(millis); }

    /**
     * Kiểm tra và lưu. Lỗi (nếu có) phát qua getErrors(); lưu xong status = SAVED.
     * Ghi ở luồng nền; sau khi lưu giao dịch CHI thì gọi hook ngân sách của TV4 (T1.11).
     */
    public void save(@Nullable String amountText, @Nullable String note) {
        save(amountText, note, false);
    }

    @Nullable private String tagsText;
    private int decimals;
    private double rateToVnd;
    /** Ví đã điền sẵn tỷ giá (giữ qua xoay màn hình để không ghi đè tỷ giá người dùng sửa). */
    public long rateWalletId = -1;

    /** Số chữ số lẻ của ví đang chọn và tỷ giá (0 = ví VND / dùng tỷ giá của ví). */
    public void setCurrencyInput(int decimals, double rateToVnd) {
        this.decimals = decimals;
        this.rateToVnd = rateToVnd;
    }

    /** Gọi trước save()/saveAsTemplate() để truyền nội dung ô Thẻ. */
    public void setTagsText(@Nullable String tags) { tagsText = tags; }

    /** Form từ trạng thái hiện tại; null-safe cho mọi trường. */
    @NonNull
    TransactionForm buildForm(@Nullable String amountText, @Nullable String note) {
        TransactionForm f = new TransactionForm();
        f.id = editingId;
        Integer t = type.getValue();
        f.type = t == null ? Constants.TYPE_EXPENSE : t;
        f.amountText = amountText;
        f.decimals = decimals;
        f.rateToVnd = rateToVnd;
        f.categoryId = categoryId;
        f.walletId = walletId;
        f.date = date.getValue();
        f.note = note;
        f.tags = tagsText;
        f.debtId = editingDebtId;
        return f;
    }

    /**
     * Lưu nội dung form thành mẫu giao dịch (không lưu giao dịch). Form chưa hợp lệ thì hiện lỗi
     * như khi bấm Lưu và trả false.
     */
    public boolean validateForTemplate(@Nullable String amountText, @Nullable String note) {
        TransactionForm.Result r = buildForm(amountText, note).validate();
        errors.setValue(r);
        return r.isValid();
    }

    public void saveAsTemplate(@NonNull String name, @Nullable String amountText, @Nullable String note,
                               @NonNull java.util.function.Consumer<Integer> cb) {
        TransactionForm f = buildForm(amountText, note);
        if (!f.validate().isValid()) return;
        TransactionEntity e = f.toEntity();
        com.example.btlandroi.data.entity.Template tp = new com.example.btlandroi.data.entity.Template();
        tp.name = name;
        tp.type = e.type;
        tp.amount = e.amount;
        tp.categoryId = e.categoryId;
        tp.walletId = e.walletId;
        tp.note = e.note;
        tp.tags = e.tags;
        new com.example.btlandroi.data.repository.TemplateRepository(getApplication()).save(tp, cb);
    }

    /** @param balanceConfirmed true khi người dùng đã đồng ý lưu dù ví sẽ âm. */
    public void save(@Nullable String amountText, @Nullable String note, boolean balanceConfirmed) {
        if (status.getValue() == Status.SAVING || status.getValue() == Status.SAVED) return;

        TransactionForm f = buildForm(amountText, note);

        TransactionForm.Result r = f.validate();
        errors.setValue(r);
        if (!r.isValid()) return;

        TransactionEntity entity = f.toEntity();
        if (!balanceConfirmed && entity.type == Constants.TYPE_EXPENSE) {
            status.setValue(Status.SAVING);       // khóa nút Lưu trong lúc kiểm tra số dư
            repo.projectedBalanceIfNegative(entity, editingId, projected -> {
                if (projected == null) {
                    AppExecutors.mainThread().execute(() -> {
                        status.setValue(Status.EDITING);
                        persist(entity);
                    });
                } else {
                    status.postValue(Status.EDITING);
                    negativeWarning.postValue(projected);
                }
            });
            return;
        }
        status.setValue(Status.SAVING);
        persist(entity);
    }

    private void persist(@NonNull TransactionEntity entity) {
        status.setValue(Status.SAVING);
        Runnable afterSave = () -> {
            status.postValue(Status.SAVED);   // báo giao diện trước, hook ngân sách chạy sau
            checkBudget(entity);
        };
        if (isEditMode()) repo.update(entity, afterSave);
        else repo.insert(entity, afterSave);
    }

    /** Hook ngân sách (T1.11): chạy ở luồng nền, lỗi trong code của TV4 không làm hỏng việc lưu. */
    private void checkBudget(@NonNull TransactionEntity t) {
        if (t.type != Constants.TYPE_EXPENSE) return;
        try {
            BudgetChecker.checkAfterSave(getApplication(), t);
        } catch (RuntimeException e) {
            Log.e(TAG, "BudgetChecker lỗi, bỏ qua", e);
        }
    }
}
