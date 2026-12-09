package com.example.btlandroi.notification;

/**
 * Logic ngưỡng ngân sách (T4.6, T4.7). Chủ sở hữu: TV4. Toàn hàm thuần, có unit test.
 *
 * Mức: dưới 80% = OK (xanh); từ 80% đến hết 100% = WARNING (cam); vượt quá 100% = EXCEEDED (đỏ).
 * So sánh bằng phép nhân (không chia) để không bị sai số làm tròn.
 */
public final class BudgetThreshold {

    public static final int OK = 0;
    public static final int WARNING = 1;
    public static final int EXCEEDED = 2;

    private BudgetThreshold() { }

    /** Mức hiện tại của (đã chi, hạn mức). Hạn mức ≤ 0 coi như không có ngân sách → OK. */
    public static int levelOf(long spent, long limit) {
        if (limit <= 0) return OK;
        if (spent > limit) return EXCEEDED;
        if (spent * 100 >= limit * 80) return WARNING;
        return OK;
    }

    /**
     * Mức cần thông báo bây giờ, hoặc {@link #OK} nếu không thông báo.
     * Chỉ thông báo khi mức hiện tại CAO HƠN mức đã thông báo trong tháng (không lặp, không spam).
     */
    public static int levelToNotify(int currentLevel, int lastNotifiedLevel) {
        return currentLevel > lastNotifiedLevel ? currentLevel : OK;
    }
}
