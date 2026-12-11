# Quản lý chi tiêu (Android, Java)

Bài tập lớn môn Phát triển ứng dụng trên thiết bị di động. Ứng dụng chạy offline, lưu dữ liệu bằng Room.
Kiến trúc MVVM: `ui → viewmodel → repository → dao → entity`.

## 1. Build và chạy

| Yêu cầu | Phiên bản |
|---|---|
| Android Studio | Bản mới nhất (đã thử với AGP 9.4.0, Gradle 9.6.0) |
| JDK cho Gradle | JBR đi kèm Android Studio (Settings → Build Tools → Gradle → Gradle JDK) |
| Android SDK | Platform 37 (compileSdk), minSdk 24 |

```bash
./gradlew assembleDebug                # build APK debug
./gradlew testDebugUnitTest            # unit test JUnit (không cần emulator)
./gradlew connectedDebugAndroidTest    # test DAO trên Room in-memory (cần emulator)
```

Mở thư mục gốc trong Android Studio (File → Open), chờ Gradle sync, rồi bấm Run.
`local.properties` (đường dẫn SDK) do Android Studio tự tạo, không commit file này.

Bản debug: nhấn giữ chữ "Tổng quan" để sinh 2000 giao dịch mẫu (TV3, T3.10).

## 2. Cấu trúc và người sở hữu

```
app/src/main/java/com/example/btlandroi/
├── ExpenseApp, MainActivity                       TV1
├── data/
│   ├── entity/   Wallet, Category, TransactionEntity, Budget         TV1
│   ├── model/    TransactionDetail (TV1), CategoryTotal, MonthTotal (TV3)
│   ├── dao/      TransactionDao (TV1), CategoryDao, WalletDao (TV2), StatsDao (TV3), BudgetDao (TV4)
│   ├── db/       AppDatabase (TV1), DefaultData (TV2)
│   └── repository/ TransactionRepository (TV1), StatsRepository (TV3)
├── ui/
│   ├── transaction/  TV1        home/, stats/, search/  TV3
│   ├── settings/     TV2        budget/                 TV4
├── notification/ BudgetChecker  TV4
└── util/  Constants, AppExecutors (TV1), CurrencyFormatter (TV4), PeriodUtils, CsvExporter, StatsMath (TV3)
```

Tài nguyên: mỗi người một file `strings_*.xml` và một nav graph con (`nav_transaction` của TV1,
`nav_stats` của TV3, `nav_budget` của TV4, `nav_category_wallet` của TV2). `nav_main.xml` chỉ `<include>` các graph con.

### Tính năng đã hoàn thiện

| Nhóm | Nội dung |
|---|---|
| Giao dịch | Danh sách theo ngày, thêm/sửa/xóa, hoàn tác khi xóa; chuyển khoản (2 giao dịch ghép đôi bằng `transferId`) chỉ xóa được cả cặp; cảnh báo khi khoản chi làm ví âm |
| Danh mục, Ví | CRUD, số dư tính động, chuyển tiền giữa ví (một transaction CSDL) |
| Ngân sách | Hạn mức theo danh mục và tháng; `BudgetChecker` cảnh báo mức 80% và 100% |
| Thông báo | `NotificationHelper` (2 kênh, quyền POST_NOTIFICATIONS), nhắc nhở hằng ngày bằng WorkManager (lệch vài phút là bình thường) |
| Cài đặt | Chế độ tối, hiện ký hiệu tiền, xóa toàn bộ dữ liệu (2 bước), màn Nhắc nhở |
| Định kỳ | Giao dịch lặp (ngày/tuần/tháng): `RecurringProcessor` tạo giao dịch thật, bù các lần bỏ lỡ, chạy khi mở app và mỗi 6 giờ qua WorkManager |
| Mục tiêu | Mục tiêu tiết kiệm có nạp/rút và phần trăm đạt được |
| Lọc | Màn Giao dịch có ô tìm không dấu (ghi chú, danh mục, ví, số tiền) và lọc theo loại/danh mục/ví; ví và danh mục dùng nhiều nhất được xếp lên đầu khi thêm giao dịch |
| Giao diện | Màu theo hình nền (Material You, tùy chọn), thanh điều hướng dọc trên máy tính bảng (sw600dp), hiệu ứng xuất hiện danh sách, biểu tượng trạng thái trống, hướng dẫn 3 bước lần đầu mở app |
| Chất lượng | Giao diện song ngữ (Việt mặc định, `values-en` cho máy đặt tiếng Anh), bản release bật R8 (APK ~2,7 MB, ký bằng khóa debug cho đồ án), CI GitHub Actions (unit test, lint, assembleRelease), test giao diện Espresso |
| Sao lưu | Xuất/nhập toàn bộ dữ liệu ra file JSON (định dạng 2, vẫn đọc được file định dạng 1) (`BackupRepository`), khôi phục trong một transaction nên file hỏng không làm mất dữ liệu cũ |

### Bản 2.0 (CSDL version 4)

| Nhóm | Nội dung |
|---|---|
| Nhập nhanh | Ô số tiền là máy tính: `50k+35k`, `1,5tr`, `2tr-150k`, `(120k+80k)/2`; `k` = nghìn, `tr`/`m` = triệu, `ty`/`b` = tỷ; hiện kết quả tạm tính, tính xong khi rời ô hoặc bấm "=" (`AmountExpression`) |
| Mẫu giao dịch | Lưu form thành mẫu (nút trên thanh tiêu đề); Tổng quan hiện các mẫu, sắp theo số lần dùng quanh giờ hiện tại; chạm một lần là thêm, có hoàn tác; nhấn giữ để xóa mẫu |
| Thẻ | Ô Thẻ (`#du-lịch-đà-lạt`, tối đa 5 thẻ) cạnh danh mục; Cài đặt → Thẻ: tổng chi/thu theo thẻ, chạm để xem giao dịch |
| Đa tiền tệ | Mỗi ví có loại tiền và tỷ giá nhập tay; giao dịch lưu `amountVnd` theo tỷ giá **lúc giao dịch**, nên báo cáo cũ không đổi khi sửa tỷ giá; chuyển tiền giữa hai loại tiền có ô "Số tiền ví nhận được"; ví đã có giao dịch thì khóa loại tiền |
| Sổ vay nợ | Cho vay / đi vay, hạn trả, ghi trả từng phần (tạo giao dịch "Thu nợ"/"Trả nợ" vào ví VND), nhắc trong 24 giờ trước hạn và khi quá hạn |
| Ngân sách | Cộng phần dư tháng trước (rollover, tùy từng ngân sách), ngân sách tổng cả tháng có cảnh báo 80%/100%, dự báo chi cuối tháng và mức chi mỗi ngày còn lại |
| Lịch chi tiêu | Thống kê → "Lịch chi": heatmap theo ngày (5 mức theo tứ phân vị), chạm một ngày để xem giao dịch |
| Báo cáo tháng | Thông báo đầu tháng: "Tháng 11 bạn chi 8,2tr, tăng 12% so với tháng trước, nhiều nhất là Ăn uống"; bật/tắt và xem thử trong Cài đặt |

## 3. Quy ước chung (hợp đồng A.1 – A.4)

- `Constants.TYPE_EXPENSE = 0`, `Constants.TYPE_INCOME = 1`. Tiền là `long` theo đơn vị nhỏ nhất của loại tiền
  của ví (đồng, cent), ngày là `long` (epoch ms).
- `amount` là số tiền gốc của ví (dùng cho số dư từng ví); `amountVnd` là số đã quy đồng lúc ghi. **Mọi tổng hợp**
  (thống kê, ngân sách, tổng tài sản, CSV) dùng `amountVnd`. `TransactionDao.insert/update` tự điền `amountVnd`
  theo tỷ giá ví nếu để 0.
- `Category.isSystem = true` cho danh mục "Chuyển khoản". Truy vấn thống kê và ngân sách phải có `c.isSystem = 0`.
- `colorCode` là `int` ARGB **có alpha** (ví dụ `0xFFFF7043`).
- Số dư ví không lưu, luôn tính động: `initialBalance + Σ thu − Σ chi`.
- Xóa danh mục/ví còn giao dịch bị CSDL từ chối (`onDelete = RESTRICT`).
- Đổi cột Entity sau tag `v0.1-foundation`: tăng `version` trong `AppDatabase`, viết Migration, báo cả nhóm.
  Schema được xuất ra `app/schemas/` và commit cùng code.

## 4. Thêm DAO / Repository mới

1. Viết truy vấn trong DAO **của mình** (được phép đọc bảng của người khác bằng `@Query`).
   Không cần sửa `AppDatabase`: mọi getter DAO đã khai báo sẵn.
2. Hàm đọc trả `LiveData<...>` (Room tự chạy ở luồng nền). Hàm ghi và hàm `*Sync` chỉ gọi trong
   `AppExecutors.diskIO().execute(...)`. Mẫu: `TransactionRepository`.
3. Fragment không gọi DAO trực tiếp: `Fragment → ViewModel → Repository → DAO`.
4. Viết test DAO trong `app/src/androidTest/` với `AppDatabase.inMemory(context)` (mẫu: `TransactionDaoTest`).

Bản debug bật StrictMode: thao tác đĩa trên luồng chính được ghi vào Logcat với thẻ `StrictMode`.

## 5. Quy trình Git

- Mỗi tính năng một nhánh `feature/...`, mở Pull Request, cần 1 người review.
- Commit nhỏ, tiền tố `feat:`, `fix:`, `docs:`, `test:`.
- Chỉ sửa file của mình. Cần sửa file dùng chung (`build.gradle`, `AndroidManifest.xml`, `nav_main.xml`,
  `menu_bottom_nav.xml`, Entity) thì mở PR nhỏ gắn nhãn `shared-file` và báo nhóm trưởng.
