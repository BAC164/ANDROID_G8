package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Category;

import java.util.List;

/**
 * Thao tác trên bảng categories (T2.5 – T2.7). Chủ sở hữu: TV2.
 * Hàm insert trả về long được DefaultData và StatsDaoTest dùng, giữ nguyên.
 * Hàm không trả LiveData chỉ được gọi ở luồng nền.
 */
@Dao
public interface CategoryDao {

    @Insert
    long insert(Category c);

    @Update
    int update(Category c);

    @Delete
    int delete(Category c);

    /** Danh mục người dùng quản lý: đúng loại, KHÔNG gồm danh mục hệ thống. */
    @Query("SELECT * FROM categories WHERE type = :type AND isSystem = 0 ORDER BY id")
    LiveData<List<Category>> getByType(int type);

    @Query("SELECT * FROM categories WHERE type = :type AND isSystem = 0 ORDER BY id")
    List<Category> getByTypeSync(int type);

    @Query("SELECT * FROM categories ORDER BY id")
    List<Category> allSync();

    @Query("SELECT * FROM categories WHERE id = :id")
    Category getByIdSync(long id);

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    int countTransactions(long categoryId);

    /** Chuyển toàn bộ giao dịch của danh mục này sang danh mục khác (trước khi xóa). */
    @Query("UPDATE transactions SET categoryId = :toId WHERE categoryId = :fromId")
    int moveTransactions(long fromId, long toId);

    /** Ngân sách chỉ là hạn mức suy ra từ danh mục, xóa cùng danh mục (khóa ngoại RESTRICT). */
    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    int deleteBudgetsOf(long categoryId);
}
