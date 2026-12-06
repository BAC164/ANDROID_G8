package com.example.btlandroi.data.model;

/**
 * Kết quả truy vấn tổng tiền theo danh mục (dùng cho biểu đồ tròn và bảng chú giải).
 * Chủ sở hữu: TV3.
 *
 * Room ánh xạ theo TÊN CỘT, nên câu truy vấn trong StatsDao phải đặt alias đúng
 * tên các trường bên dưới (categoryId, name, iconName, color, total).
 */
public class CategoryTotal {
    public long categoryId;
    public String name;
    public String iconName;
    public int color;
    /** Tổng tiền, đơn vị đồng. */
    public long total;

    public CategoryTotal() { }

    public CategoryTotal(long categoryId, String name, String iconName, int color, long total) {
        this.categoryId = categoryId;
        this.name = name;
        this.iconName = iconName;
        this.color = color;
        this.total = total;
    }
}
