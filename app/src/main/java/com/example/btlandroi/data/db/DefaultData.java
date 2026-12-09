package com.example.btlandroi.data.db;

import androidx.annotation.NonNull;

import com.example.btlandroi.data.entity.Category;
import com.example.btlandroi.data.entity.Wallet;
import com.example.btlandroi.util.Constants;

/**
 * STUB do TV1 tạo theo quy tắc "khi bị chặn" (mục F). Chủ sở hữu THẬT: TV2 (task T2.4).
 * TV2 thay danh sách đầy đủ (~12 danh mục chi, ~4 thu, bộ icon), GIỮ NGUYÊN chữ ký seed(AppDatabase).
 *
 * Được AppDatabase gọi MỘT lần ở luồng nền khi CSDL vừa được tạo.
 * Màu luôn có alpha FF; danh mục hệ thống "Chuyển khoản" có isSystem = true (hợp đồng A.1).
 */
public final class DefaultData {

    private DefaultData() { }

    public static void seed(@NonNull AppDatabase db) {
        db.runInTransaction(() -> {
            // Chi
            category(db, "Ăn uống", Constants.TYPE_EXPENSE, "ic_cat_food", 0xFFFF7043, false);
            category(db, "Di chuyển", Constants.TYPE_EXPENSE, "ic_cat_transport", 0xFF42A5F5, false);
            category(db, "Học tập", Constants.TYPE_EXPENSE, "ic_cat_education", 0xFF7E57C2, false);
            category(db, "Giải trí", Constants.TYPE_EXPENSE, "ic_cat_entertainment", 0xFFEC407A, false);
            category(db, "Mua sắm", Constants.TYPE_EXPENSE, "ic_cat_shopping", 0xFFFFA726, false);
            category(db, "Hóa đơn", Constants.TYPE_EXPENSE, "ic_cat_bill", 0xFF26A69A, false);
            category(db, "Sức khỏe", Constants.TYPE_EXPENSE, "ic_cat_health", 0xFFEF5350, false);
            category(db, "Chi khác", Constants.TYPE_EXPENSE, "ic_cat_other", 0xFF8D6E63, false);
            // Thu
            category(db, "Lương", Constants.TYPE_INCOME, "ic_cat_salary", 0xFF66BB6A, false);
            category(db, "Thưởng", Constants.TYPE_INCOME, "ic_cat_bonus", 0xFF9CCC65, false);
            category(db, "Thu khác", Constants.TYPE_INCOME, "ic_cat_other", 0xFF78909C, false);
            // Hệ thống: dùng cho chuyển tiền giữa ví, bị loại khỏi thống kê và ngân sách
            category(db, "Chuyển khoản", Constants.TYPE_EXPENSE, "ic_cat_transfer", 0xFF90A4AE, true);

            Wallet cash = new Wallet();
            cash.name = "Tiền mặt";
            cash.type = Constants.WALLET_CASH;
            cash.initialBalance = 0;
            cash.colorCode = 0xFF43A047;
            db.walletDao().insert(cash);
        });
    }

    private static void category(AppDatabase db, String name, int type, String icon, int color, boolean system) {
        Category c = new Category();
        c.name = name;
        c.type = type;
        c.iconName = icon;
        c.colorCode = color;
        c.isSystem = system;
        c.isDefault = true;
        db.categoryDao().insert(c);
    }
}
