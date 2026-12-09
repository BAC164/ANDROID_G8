package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.TransactionEntity;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.data.model.TransactionDetail;

import java.util.List;

/**
 * Thao tác trên bảng transactions. Chủ sở hữu: TV1.
 *
 * Hàm trả LiveData: Room tự chạy ở luồng nền. Hàm còn lại (insert/update/delete, *Sync):
 * CHỈ gọi từ luồng nền (AppExecutors.diskIO()) hoặc trong test, gọi ở luồng chính Room sẽ ném lỗi.
 */
@Dao
public interface TransactionDao {

    String DETAIL_SELECT = "SELECT t.*, c.name AS categoryName, c.iconName AS categoryIcon, " +
            "c.colorCode AS categoryColor, c.isSystem AS categoryIsSystem, w.name AS walletName " +
            "FROM transactions t " +
            "JOIN categories c ON t.categoryId = c.id " +
            "JOIN wallets w ON t.walletId = w.id ";

    @Insert
    long insert(TransactionEntity t);

    @Update
    int update(TransactionEntity t);

    @Delete
    int delete(TransactionEntity t);

    @Query("SELECT * FROM transactions WHERE id = :id")
    LiveData<TransactionEntity> getById(long id);

    @Query("SELECT * FROM transactions WHERE id = :id")
    TransactionEntity getByIdSync(long id);

    /** Xóa cả hai nửa của một cặp chuyển khoản; transferId <= 0 thì không xóa gì. */
    @Query("DELETE FROM transactions WHERE transferId = :transferId AND :transferId > 0")
    int deleteTransferPair(long transferId);

    /** Giao dịch trong khoảng đóng [from, to], mới nhất trước (hợp đồng A.4). */
    @Query(DETAIL_SELECT +
            "WHERE t.date BETWEEN :from AND :to " +
            "ORDER BY t.date DESC, t.id DESC")
    LiveData<List<TransactionDetail>> getByRange(long from, long to);

    @Query(DETAIL_SELECT +
            "WHERE t.date BETWEEN :from AND :to " +
            "ORDER BY t.date DESC, t.id DESC")
    List<TransactionDetail> getByRangeSync(long from, long to);

    @Query("SELECT COUNT(*) FROM transactions")
    int countSync();

    @Query("SELECT * FROM transactions ORDER BY id")
    List<TransactionEntity> allSync();

    // ------------------------------------------------------------------ Dữ liệu cho form (T1.9)
    // Đọc bảng của TV2 ngay trong DAO của TV1 (được phép theo quy ước "DAO đọc bảng người khác"),
    // để form không phải chờ cổng G3. Khi TV2 bàn giao CategoryRepository.getByType() và
    // WalletRepository.getAll(), có thể chuyển sang dùng hàm của TV2.

    /** Danh mục người dùng được chọn khi nhập giao dịch: đúng loại, KHÔNG gồm danh mục hệ thống. */
    @Query("SELECT c.* FROM categories c WHERE c.type = :type AND c.isSystem = 0 " +
           "ORDER BY (SELECT COUNT(*) FROM transactions t WHERE t.categoryId = c.id) DESC, c.id")
    LiveData<List<Category>> pickableCategories(int type);

    /** Ví dùng nhiều nhất lên đầu (form thêm mới chọn sẵn ví đầu tiên). */
    @Query("SELECT w.* FROM wallets w " +
           "ORDER BY (SELECT COUNT(*) FROM transactions t WHERE t.walletId = w.id) DESC, w.id")
    LiveData<List<Wallet>> pickableWallets();

    @Query("SELECT c.* FROM categories c WHERE c.type = :type AND c.isSystem = 0 " +
           "ORDER BY (SELECT COUNT(*) FROM transactions t WHERE t.categoryId = c.id) DESC, c.id")
    List<Category> pickableCategoriesSync(int type);

    @Query("SELECT w.* FROM wallets w " +
           "ORDER BY (SELECT COUNT(*) FROM transactions t WHERE t.walletId = w.id) DESC, w.id")
    List<Wallet> pickableWalletsSync();
}
