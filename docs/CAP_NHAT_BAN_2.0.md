# Quản lý chi tiêu – Bản cập nhật 2.0

- **Commit:** `d7d96f5` trên nhánh `main` (repo `BAC164/ANDROID_G8`)
- **Ngày:** 11/12/2026
- **Quy mô:** 90 file, thêm 5.926 dòng, bớt 153 dòng
- **Cơ sở dữ liệu:** version 3 → **4** (có migration, không mất dữ liệu cũ)

---

## 1. Tính năng mới

### 1.1. Máy tính ngay trong ô số tiền
- Gõ được phép tính: `50k+35k`, `2tr-150k`, `(120k+80k)/2`, `35k*3`.
- Gõ tắt: `k` = nghìn, `tr` hoặc `m` = triệu, `ty`/`tỷ` hoặc `b` = tỷ. Ví dụ `1,5tr` = 1.500.000.
- Dấu `,` là dấu thập phân; dấu `.` là phân cách hàng nghìn.
- Đang gõ phép tính thì dưới ô hiện kết quả tạm tính (`= 85.000`). Khi rời ô hoặc bấm `=`, ô được thay bằng kết quả.
- Hàng 8 phím tắt dưới ô: `+ − × ÷ 000 k tr =`.
- Mọi ô nhập tiền khác (ví, ngân sách, định kỳ, chuyển tiền, vay nợ) đều dùng chung cách nhập này.

### 1.2. Mẫu giao dịch (thêm một chạm)
- Nút **Lưu làm mẫu** trên thanh tiêu đề màn thêm/sửa giao dịch (ví dụ "Cà phê 35k ở Ví tiền mặt").
- Màn **Tổng quan** có hàng **Thêm nhanh** hiện tối đa 8 mẫu.
- Mẫu được xếp theo số lần bạn ghi cùng danh mục và ví trong khoảng ±1 giờ quanh giờ hiện tại (dữ liệu 60 ngày gần nhất). Vì vậy buổi sáng hiện "Cà phê", buổi trưa hiện "Ăn trưa".
- Chạm một mẫu là thêm giao dịch ngay, có nút **Hoàn tác**. Nhấn giữ để xóa mẫu.

### 1.3. Thẻ (tag)
- Ô **Thẻ** trong form giao dịch, đặt cạnh danh mục, ví dụ `#du-lịch-đà-lạt #công-tác`. Tối đa 5 thẻ, mỗi thẻ 30 ký tự.
- Có gợi ý các thẻ đã dùng gần đây.
- **Cài đặt → Thẻ**: tổng chi và thu theo từng thẻ (từng chuyến đi, từng sự kiện). Chạm một thẻ để xem danh sách giao dịch của thẻ đó.
- Ô tìm kiếm giao dịch cũng tìm theo thẻ. File CSV xuất ra có thêm cột "Thẻ".

### 1.4. Nhiều loại tiền
- Mỗi ví có **loại tiền** (VND, USD, EUR, JPY, KRW, CNY, THB, SGD, GBP, AUD) và **tỷ giá nhập tay** (1 đơn vị = ? ₫).
- Số tiền vẫn lưu kiểu `long`, theo đơn vị nhỏ nhất của loại tiền: VND tính bằng đồng, USD tính bằng cent.
- Mỗi giao dịch lưu thêm `amountVnd`, là số tiền đã quy ra đồng **theo tỷ giá lúc giao dịch**. Sửa tỷ giá của ví về sau không làm thay đổi báo cáo cũ.
- Form giao dịch của ví ngoại tệ có ô **Tỷ giá lúc giao dịch**, điền sẵn tỷ giá của ví và sửa được. Dưới ô hiện số quy đổi (`≈ 262.500 ₫`).
- Chuyển tiền giữa hai ví khác loại tiền có thêm ô **Số tiền ví nhận được**, kèm gợi ý theo tỷ giá đã lưu. Hai nửa giao dịch ghi cùng `amountVnd`, nên tổng tài sản không đổi.
- Thống kê, ngân sách, tổng tài sản và file CSV đều tính bằng VND đã quy đổi. Số dư từng ví hiện theo loại tiền của ví đó (ví dụ `90,00 $`).
- Các quy tắc an toàn:
  - Ví đã có giao dịch thì không đổi được loại tiền.
  - Khi xóa ví, giao dịch chỉ được chuyển sang ví cùng loại tiền.

### 1.5. Sổ vay và cho vay
- **Cài đặt → Sổ vay nợ**: ghi **Cho vay** hoặc **Đi vay**, với người vay, số tiền, hạn trả (không bắt buộc) và ghi chú.
- Tùy chọn **Ghi giao dịch vào ví**:
  - Cho vay ghi một khoản chi thuộc danh mục "Cho vay".
  - Đi vay ghi một khoản thu thuộc danh mục "Đi vay".
- **Ghi trả** từng phần:
  - Khoản cho vay được trả tạo khoản thu "Thu nợ".
  - Khoản đi vay được trả tạo khoản chi "Trả nợ".
  - Không cho trả quá số còn nợ.
- Danh sách hiện đã trả/tổng và số còn nợ; khoản quá hạn được đánh dấu. Thanh tiêu đề tóm tắt "Người khác nợ bạn … · Bạn nợ …".
- **Nhắc nhở**: thông báo khi còn dưới 24 giờ đến hạn và khi đã quá hạn, mỗi khoản tối đa một lần mỗi ngày.
- Xóa khoản nợ thì vẫn giữ các giao dịch đã ghi, nên số dư ví không đổi.
- Các danh mục "Cho vay", "Đi vay", "Thu nợ", "Trả nợ" được tạo tự động khi cần, với biểu tượng 🤝.
- Hiện chỉ dùng được với ví VND.

### 1.6. Ngân sách thông minh hơn
- **Cộng phần dư tháng trước (rollover):** tùy chọn cho từng ngân sách. Tháng trước còn dư thì hạn mức tháng này được cộng thêm; tháng trước chi vượt thì không bị trừ.
- **Ngân sách tổng cả tháng:** thẻ ở đầu màn Ngân sách, áp cho mọi khoản chi. Có cảnh báo ở mức 80% và 100% như ngân sách theo danh mục.
- **Dự báo:**
  - "Còn được chi khoảng X/ngày trong N ngày tới."
  - "Theo tốc độ hiện tại, cuối tháng sẽ chi X, vượt Y."
  - Chỉ dự báo khi tháng đã qua ít nhất 3 ngày.

### 1.7. Lịch chi tiêu (heatmap theo ngày)
- **Thống kê → Lịch chi**: lịch tháng, ô càng đậm là ngày chi càng nhiều. Có 5 mức màu chia theo tứ phân vị; ngày chi nhiều nhất luôn đậm nhất.
- Có nút chuyển tháng, chú thích "Ít ▢▢▢▢▢ Nhiều" và phần tóm tắt: tổng chi, số ngày không chi, ngày chi nhiều nhất, trung bình mỗi ngày có chi.
- Chạm một ngày để mở bảng danh sách giao dịch của ngày đó. Chạm một giao dịch trong bảng để sửa.

### 1.8. Báo cáo cuối tháng
- Thông báo đầu mỗi tháng, ví dụ: *"Tháng 11 bạn chi 8,2tr, tăng 12% so với tháng trước, nhiều nhất là Ăn uống (3,1tr). Thu 15tr, chênh lệch 6,8tr."*
- Gửi trong 7 ngày đầu tháng, mỗi tháng một lần. Tháng không có khoản chi thì không gửi.
- **Cài đặt → Báo cáo đầu tháng**: công tắc bật/tắt; chạm vào dòng để xem thử báo cáo tháng trước.
- Dùng kênh thông báo mới **"Vay nợ và báo cáo"**.

---

## 2. Thay đổi cơ sở dữ liệu (version 4)

| Bảng | Thay đổi |
|---|---|
| `transactions` | Thêm `amountVnd` (giá trị cũ được gán bằng `amount`), `tags`, `debtId` (có index) |
| `wallets` | Thêm `currency` (mặc định `'VND'`), `decimals` (0), `rateToVnd` (1) |
| `budgets` | Thêm `rollover` (0) |
| `templates` | **Mới**: mẫu giao dịch |
| `debts` | **Mới**: khoản vay, cho vay |
| `month_budgets` | **Mới**: ngân sách tổng theo tháng |

- `MIGRATION_3_4` nâng cấp dữ liệu cũ, đã thử trên dữ liệu thật và có test `MigrationTest`.
- Schema được xuất ra `app/schemas/.../4.json`.
- **Sao lưu JSON** chuyển lên định dạng 2, gồm cả các trường và bảng mới. File định dạng 1 vẫn khôi phục được.

### Quy ước mới cho cả nhóm
- `amount` là số tiền gốc theo loại tiền của ví, dùng cho số dư từng ví.
- `amountVnd` là số đã quy ra đồng. **Mọi truy vấn tổng hợp** (thống kê, ngân sách, tổng tài sản, CSV) phải dùng `amountVnd`.
- `TransactionDao.insert` và `TransactionDao.update` tự điền `amountVnd` theo tỷ giá của ví nếu trường này bằng 0.

---

## 3. File mới chính

| Nhóm | File |
|---|---|
| Nhập tiền | `ui/transaction/AmountExpression.java` |
| Mẫu | `data/entity/Template.java`, `data/dao/TemplateDao.java`, `data/model/TemplateDetail.java`, `data/repository/TemplateRepository.java` |
| Thẻ | `util/Tags.java`, `util/TagStats.java`, `ui/tag/TagListFragment.java` |
| Tiền tệ | `util/Currencies.java` |
| Vay nợ | `data/entity/Debt.java`, `data/dao/DebtDao.java`, `data/model/DebtWithPaid.java`, `data/repository/DebtRepository.java`, `ui/debt/DebtListFragment.java` |
| Ngân sách | `data/entity/MonthBudget.java`, `data/dao/MonthBudgetDao.java`, `util/BudgetMath.java` |
| Lịch chi | `util/HeatScale.java`, `ui/calendar/HeatmapCalendarView.java`, `ui/calendar/SpendingCalendarFragment.java` |
| Việc nền | `insight/InsightScheduler.java` (chạy mỗi 12 giờ và khi mở app), `insight/DebtReminder.java`, `insight/MonthlyReport.java`, `insight/InsightStore.java` |
| Giao diện | `dialog_debt_edit.xml`, `dialog_debt_payment.xml`, `fragment_spending_calendar.xml`, `sheet_transaction_list.xml`, `menu_transaction_edit.xml`, `ic_bookmark_add.xml` |
| Chuỗi | `res/values/strings_v2.xml` (tiếng Việt), phần tiếng Anh nằm cuối `res/values-en/strings.xml` |

---

## 4. Lỗi đã sửa trong quá trình làm

- Màn **Ví** từng cộng thẳng số dư của ví USD với ví VND, nên tổng tài sản bị sai. Giờ màn này dùng cùng công thức quy đổi với màn Tổng quan.
- Khi sửa một ví, loại tiền và tỷ giá có thể bị đặt lại về VND. Giờ hai trường này được giữ nguyên.
- Ô số tiền điền sẵn (ví dụ khi ghi trả nợ) đặt con trỏ ở đầu, nên gõ tiếp bị chèn sai chỗ. Giờ con trỏ nằm ở cuối.

---

## 5. Kiểm thử

| Loại | Kết quả |
|---|---|
| Unit test | Toàn bộ đều qua. Mới có `AmountExpressionTest`, `TagsTest`, `BudgetMathTest`, `HeatScaleTest`, `CurrencyRateTest` |
| Test trên máy ảo (gói data, recurring, notification) | **86/86 qua**. Mới có `DebtAndCurrencyTest`, `migrate3To4_...`, các test rollover và ngân sách tổng trong `BudgetRepositoryTest` |
| Lint | 0 lỗi |
| Bản release (R8) | Build thành công, APK khoảng 2,9 MB |
| Thử tay trên máy ảo | Vay nợ, nhắc hạn, ngân sách tổng, xem thử báo cáo, lịch heatmap, ví USD, giao dịch USD có tỷ giá, chuyển tiền khác loại tiền (hiện ô số tiền nhận) |

> Lưu ý khi chạy test trên máy ảo: **không dùng `connectedDebugAndroidTest`**, vì lệnh này gỡ app và xóa dữ liệu.
> Thay vào đó chạy `installDebug installDebugAndroidTest`, rồi
> `adb shell am instrument -w -e package com.example.btlandroi.data com.example.btlandroi.test/androidx.test.runner.AndroidJUnitRunner`.

---

## 6. Giới hạn còn lại

- Sổ vay nợ chỉ dùng được với ví VND.
- Danh sách giao dịch định kỳ vẫn hiện số tiền với ký hiệu ₫, kể cả khi ví là ngoại tệ (chỉ sai phần hiển thị; số tiền lưu đúng).
- Tỷ giá do người dùng tự nhập; app không tự cập nhật tỷ giá từ Internet.
- Phím tắt `000`, `k`, `tr` vẫn hiện với ví ngoại tệ (`k` vẫn nghĩa là nghìn).
