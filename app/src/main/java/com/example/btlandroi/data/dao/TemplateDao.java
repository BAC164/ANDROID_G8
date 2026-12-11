package com.example.btlandroi.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.btlandroi.data.entity.Template;
import com.example.btlandroi.data.model.TemplateDetail;

import java.util.List;

/** Mẫu giao dịch (v4). Hàm không trả LiveData chỉ gọi ở luồng nền. */
@Dao
public interface TemplateDao {

    @Insert
    long insert(Template t);

    @Update
    int update(Template t);

    @Delete
    int delete(Template t);

    /**
     * Mẫu kèm điểm gợi ý theo giờ: số giao dịch cùng danh mục và ví kể từ {@code since}, có giờ
     * trong ngày cách {@code hour} không quá 1 giờ (tính vòng: 23 giờ và 0 giờ cách nhau 1).
     * Mẫu hay dùng vào giờ này lên đầu.
     */
    @Query("SELECT tp.*, c.name AS categoryName, c.iconName AS categoryIcon, c.colorCode AS categoryColor, " +
           "w.name AS walletName, w.currency AS walletCurrency, " +
           "(SELECT COUNT(*) FROM transactions t WHERE t.categoryId = tp.categoryId " +
           "  AND t.walletId = tp.walletId AND t.date >= :since " +
           "  AND min(abs(CAST(strftime('%H', t.date / 1000, 'unixepoch', 'localtime') AS INTEGER) - :hour), " +
           "          24 - abs(CAST(strftime('%H', t.date / 1000, 'unixepoch', 'localtime') AS INTEGER) - :hour)) <= 1" +
           ") AS score " +
           "FROM templates tp JOIN categories c ON c.id = tp.categoryId JOIN wallets w ON w.id = tp.walletId " +
           "ORDER BY score DESC, tp.id DESC")
    LiveData<List<TemplateDetail>> suggested(int hour, long since);

    @Query("SELECT * FROM templates ORDER BY id")
    List<Template> allSync();

    @Query("SELECT * FROM templates WHERE id = :id")
    Template getByIdSync(long id);
}
