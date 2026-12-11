package com.example.btlandroi.data.model;

import androidx.annotation.Nullable;
import androidx.room.Embedded;

import com.example.btlandroi.data.entity.Template;

/** Mẫu giao dịch kèm thông tin hiển thị và điểm gợi ý theo giờ (TemplateDao.suggested). */
public class TemplateDetail {

    @Embedded
    public Template template;

    public String categoryName;
    @Nullable
    public String categoryIcon;
    public int categoryColor;
    public String walletName;
    @Nullable
    public String walletCurrency;
    public int score;
}
