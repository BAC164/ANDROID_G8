# Phân công nhiệm vụ – Bản cập nhật 2.0

- **Dự án:** Quản lý chi tiêu (Android, Java), repo `BAC164/ANDROID_G8`
- **Bản:** 2.0, commit `d7d96f5` trên `main` (cơ sở dữ liệu version 4)
- **Tài liệu đi kèm:** [`docs/CAP_NHAT_BAN_2.0.md`](CAP_NHAT_BAN_2.0.md) (mô tả chi tiết các tính năng)

Phân công theo đúng mảng mỗi người đang phụ trách ở bản 1.0:
- **TV2:** danh mục, ví, cài đặt
- **TV3:** thống kê, tổng quan, tìm kiếm
- **TV4:** ngân sách, thông báo

Code bản 2.0 đã chạy và đã có test. Việc của mỗi người là **nhận quyền sở hữu phần code đó**: đọc hiểu, tự thử lại, viết thêm test, sửa các giới hạn còn lại và trình bày được khi bảo vệ.

---

## TV1 (nhóm trưởng): phần lõi và tích hợp

- **Máy tính trong ô số tiền:** `AmountExpression`, `AmountInput`, hàng phím tắt.
- **Form giao dịch:** ô Thẻ, ô tỷ giá lúc giao dịch, nút "Lưu làm mẫu".
- **Tầng dữ liệu:** `MIGRATION_3_4`, `amountVnd` trong `TransactionDao` (tự điền), entity `Template`.
- **Việc mở:** ẩn phím `000/k/tr` khi ví là ngoại tệ.
- Duyệt pull request của 3 thành viên và giữ quy ước "mọi tổng hợp dùng `amountVnd`".

---

## TV2: Ví đa tiền tệ, Sổ vay nợ, Thẻ, Sao lưu

| Việc | File chính |
|---|---|
| Ví có loại tiền và tỷ giá; khóa loại tiền khi ví đã có giao dịch; xóa ví chỉ chuyển giao dịch sang ví cùng loại tiền | `WalletListFragment`, `WalletRepository`, `dialog_wallet_edit.xml`, `Currencies` |
| Chuyển tiền giữa hai loại tiền (ô "Số tiền ví nhận được") | `TransferFragment`, `fragment_transfer.xml` |
| Sổ vay nợ: thêm, sửa, ghi trả từng phần, xóa | `Debt`, `DebtDao`, `DebtRepository`, `DebtListFragment`, `dialog_debt_edit.xml`, `dialog_debt_payment.xml` |
| Màn Thẻ trong Cài đặt | `Tags`, `TagStats`, `TagListFragment` |
| Sao lưu JSON định dạng 2 (vẫn đọc được file định dạng 1) | `BackupRepository` |

**Việc mở:**
- [ ] Danh sách giao dịch định kỳ đang hiện ₫ cho cả ví ngoại tệ.
- [ ] Tùy chọn: cho sổ vay nợ dùng được ví ngoại tệ.

**Test cần chạy:** `DebtAndCurrencyTest`, `CurrencyRateTest`, `TagsTest`.

**Test cần viết thêm:**
- [ ] Sao lưu rồi khôi phục dữ liệu có ví USD và khoản nợ.

---

## TV3: Tổng quan, Thống kê, Lịch chi tiêu

| Việc | File chính |
|---|---|
| Hàng "Thêm nhanh" (mẫu) trên Tổng quan: gợi ý theo giờ, hoàn tác, nhấn giữ để xóa | `HomeFragment`, `HomeViewModel`, `TemplateDao.suggested`, `TemplateRepository` |
| Lịch chi tiêu heatmap, bảng giao dịch theo ngày | `HeatmapCalendarView`, `SpendingCalendarFragment`, `HeatScale` |
| Thống kê, tìm kiếm, CSV dùng `amountVnd`; tìm theo thẻ; cột "Thẻ" trong CSV | `StatsDao`, `CsvExporter`, `TransactionAdapter` |

**Việc mở:**
- [ ] Lịch chưa có mô tả từng ngày cho trình đọc màn hình (TalkBack).
- [ ] Kiểm tra màu heatmap ở chế độ tối.

**Test cần chạy:** `HeatScaleTest`.

**Test cần viết thêm:**
- [ ] `TemplateDao.suggested`: kiểm tra thứ tự xếp theo giờ.

---

## TV4: Ngân sách thông minh, Thông báo, Báo cáo tháng

| Việc | File chính |
|---|---|
| Cộng phần dư tháng trước (rollover), ngân sách tổng, dự báo cuối tháng, mức chi mỗi ngày | `BudgetDao` (phần `CARRY`), `BudgetRepository`, `BudgetFragment`, `BudgetAdapter`, `BudgetMath`, `MonthBudget` |
| Cảnh báo 80%/100% cho ngân sách tổng | `BudgetChecker.evaluateTotal` |
| Việc nền chạy mỗi 12 giờ: nhắc hạn nợ, báo cáo đầu tháng, kênh thông báo "Vay nợ và báo cáo" | `insight/InsightScheduler`, `DebtReminder`, `MonthlyReport`, `InsightStore`, `NotificationHelper` |
| Công tắc và xem thử báo cáo trong Cài đặt | `SettingsFragment` (dòng `rowReport`) |

**Việc mở:**
- [ ] Thử báo cáo tháng bằng cách đổi ngày máy ảo về ngày 1.
- [ ] Thử nhắc hạn nợ khi tắt app.

**Test cần chạy:** `BudgetMathTest`, 2 test mới trong `BudgetRepositoryTest`.

**Test cần viết thêm:**
- [ ] Unit test cho phần chữ của `MonthlyReport` (tăng, giảm, không có tháng trước).

---

## Việc chung của cả 3 thành viên

1. `git pull`. Trên máy có dữ liệu bản 1.0, chạy app một lần để kiểm tra việc nâng cấp cơ sở dữ liệu lên version 4.
2. Tự thử tay phần của mình theo mục 1 của [`docs/CAP_NHAT_BAN_2.0.md`](CAP_NHAT_BAN_2.0.md), ghi lỗi vào GitHub Issues.
3. Sửa lỗi trên nhánh riêng (`tv2/...`, `tv3/...`, `tv4/...`) rồi gửi pull request cho TV1 duyệt.
4. **Không chạy `connectedDebugAndroidTest`** trên máy có dữ liệu thật, vì lệnh này gỡ app và xóa dữ liệu. Cách chạy an toàn:
   ```
   ./gradlew installDebug installDebugAndroidTest
   adb shell am instrument -w -e package com.example.btlandroi.data com.example.btlandroi.test/androidx.test.runner.AndroidJUnitRunner
   ```
5. Mỗi người chuẩn bị 2–3 phút trình bày phần mình khi bảo vệ.

---

## Quy ước cần nhớ

- `amount` là số tiền gốc theo loại tiền của ví, dùng cho số dư từng ví.
- `amountVnd` là số đã quy ra đồng. **Mọi truy vấn tổng hợp** (thống kê, ngân sách, tổng tài sản, CSV) phải dùng `amountVnd`.
- Chuỗi mới của bản 2.0 nằm trong `res/values/strings_v2.xml` (tiếng Việt). Bản tiếng Anh nằm cuối `res/values-en/strings.xml`; thêm chuỗi nào phải thêm cả hai.
- Đổi cột trong entity thì phải tăng `version` của cơ sở dữ liệu, viết Migration và báo cả nhóm.
